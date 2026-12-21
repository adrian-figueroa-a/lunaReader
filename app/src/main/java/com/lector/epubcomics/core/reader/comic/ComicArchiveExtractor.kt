package com.lector.epubcomics.core.reader.comic

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.Xml
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.zhanghai.android.libarchive.Archive
import me.zhanghai.android.libarchive.ArchiveEntry
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.nio.charset.Charset
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream
import javax.inject.Inject
import javax.inject.Singleton

data class ComicArchiveMetadata(
    val title: String? = null,
    val series: String? = null,
    val number: String? = null,
    val writer: String? = null,
    val coverPath: String? = null
)

@Singleton
class ComicArchiveExtractor @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val imageExtensions = setOf(
        "jpg", "jpeg", "jfif", "png", "webp", "gif", "bmp", "avif", "heic", "heif"
    )
    private val safeIdRegex = Regex("^[a-zA-Z0-9_-]{1,64}$")

    suspend fun extractAllPages(uri: Uri, bookId: String): List<File> = withContext(Dispatchers.IO) {
        val safeId = sanitizeId(bookId)
        val comicsCacheRoot = File(context.cacheDir, "comics").apply { mkdirs() }
        val targetDir = File(comicsCacheRoot, safeId).apply { mkdirs() }
        val completeMarker = File(targetDir, ".complete")
        val existing = targetDir.listFiles()
            ?.filter { it.isFile && !it.name.startsWith(".") && it.length() > 0L }
            ?.sortedWith(compareBy(NaturalOrderComparator) { it.name })
            .orEmpty()
        if (completeMarker.exists() && existing.isNotEmpty()) {
            targetDir.setLastModified(System.currentTimeMillis())
            return@withContext existing
        }

        // Si había una caché incompleta o sin marcador .complete, limpiarla antes de re-extraer
        clearDir(targetDir)
        pruneComicCacheIfNeeded(comicsCacheRoot, excludeDirName = safeId)

        try {
            val isZip = isZipArchive(uri)
            var extracted: List<Pair<String, File>> = emptyList()

            // 1. Para archivos ZIP/CBZ (o CBR que internamente son ZIP), usar extractor ZIP nativo primero
            if (isZip) {
                extracted = extractAllViaZipStream(uri, targetDir, Charsets.UTF_8)
                if (extracted.isEmpty()) {
                    clearDir(targetDir)
                    extracted = extractAllViaZipStream(uri, targetDir, Charsets.ISO_8859_1)
                }
                if (extracted.isEmpty()) {
                    clearDir(targetDir)
                    extracted = extractAllViaTempZipFile(uri, targetDir)
                }
            }

            // 2. Fallback a libarchive por FileDescriptor (RAR4, RAR5, 7z o ZIP especiales)
            if (extracted.isEmpty()) {
                clearDir(targetDir)
                extracted = extractAllViaLibArchiveFd(uri, targetDir)
            }

            // 3. Último recurso: copiar a archivo temporal local (seekable) y abrir con libarchive
            if (extracted.isEmpty()) {
                clearDir(targetDir)
                extracted = extractAllViaTempLibArchive(uri, targetDir)
            }

            if (extracted.isEmpty()) {
                clearDir(targetDir)
                return@withContext emptyList()
            }

            // Renombrar en orden natural para que las cargas futuras desde caché ya estén ordenadas
            val sorted = extracted.sortedWith(compareBy(NaturalOrderComparator) { it.first })
            val orderedFiles = sorted.mapIndexed { idx, (_, file) ->
                val ext = file.extension.ifBlank { "jpg" }
                val orderedFile = File(targetDir, "page_%05d.%s".format(idx, ext))
                if (file.absolutePath != orderedFile.absolutePath) {
                    file.renameTo(orderedFile)
                    orderedFile
                } else {
                    file
                }
            }
            // Marcar como completo solo cuando todas las páginas se extrajeron y renombraron
            runCatching { completeMarker.writeText(orderedFiles.size.toString()) }
            orderedFiles
        } catch (e: CancellationException) {
            clearDir(targetDir)
            throw e
        }
    }

    /**
     * Encuentra la portada real (primera imagen en orden natural) y extrae metadatos
     * de ComicInfo.xml si el archivo CBR/CBZ los incluye.
     */
    suspend fun extractMetadataAndCover(uri: Uri, bookId: String): ComicArchiveMetadata = withContext(Dispatchers.IO) {
        val safeId = sanitizeId(bookId)
        val coversDir = File(context.filesDir, "covers").apply { mkdirs() }
        if (isZipArchive(uri)) {
            val zipMeta = extractMetadataViaZip(uri, safeId, coversDir, Charsets.UTF_8)
                ?: extractMetadataViaZip(uri, safeId, coversDir, Charsets.ISO_8859_1)
            if (zipMeta != null && zipMeta.coverPath != null) {
                return@withContext zipMeta
            }
        }
        val fdMeta = extractMetadataViaLibArchiveFd(uri, safeId, coversDir)
        if (fdMeta.coverPath != null) {
            return@withContext fdMeta
        }
        val tempMeta = extractMetadataViaLibArchiveTemp(uri, safeId, coversDir)
        if (tempMeta.coverPath != null || tempMeta.title != null || tempMeta.series != null) {
            tempMeta
        } else {
            fdMeta
        }
    }

    suspend fun saveCoverFromPageFile(bookId: String, sourcePageFile: File): String? = withContext(Dispatchers.IO) {
        runCatching {
            if (!sourcePageFile.exists() || sourcePageFile.length() !in 1L..MAX_SINGLE_IMAGE_BYTES) {
                return@runCatching null
            }
            val coversDir = File(context.filesDir, "covers").apply { mkdirs() }
            val outFile = File(coversDir, "${sanitizeId(bookId)}.jpg")
            if (!isInsideDir(outFile, coversDir)) return@runCatching null
            compressCoverImage(sourcePageFile, outFile)
        }.getOrNull()
    }

    private fun isZipArchive(uri: Uri): Boolean {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val header = ByteArray(4)
                val read = input.read(header)
                read >= 2 && header[0] == 0x50.toByte() && header[1] == 0x4B.toByte()
            } ?: false
        }.getOrDefault(false)
    }

    private fun extractAllViaZipStream(
        uri: Uri,
        targetDir: File,
        charset: Charset
    ): List<Pair<String, File>> {
        val extracted = mutableListOf<Pair<String, File>>()
        var totalBytes = 0L
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                ZipInputStream(input, charset).use { zip ->
                    var index = 0
                    var entry: ZipEntry? = zip.nextEntry
                    while (entry != null && extracted.size < MAX_PAGES && totalBytes < MAX_TOTAL_EXTRACT_BYTES) {
                        val normalized = entry.name.replace('\\', '/')
                        if (!entry.isDirectory && isValidImageEntry(normalized)) {
                            val outFile = buildTempImageFile(targetDir, index++, normalized)
                            if (isInsideDir(outFile, targetDir)) {
                                val remaining = (MAX_TOTAL_EXTRACT_BYTES - totalBytes).coerceAtMost(MAX_SINGLE_IMAGE_BYTES)
                                val written = outFile.outputStream().use { out ->
                                    copyWithLimit(zip, out, remaining)
                                }
                                if (written > 0L) {
                                    totalBytes += written
                                    extracted.add(normalized to outFile)
                                } else {
                                    outFile.delete()
                                }
                            }
                        }
                        zip.closeEntry()
                        entry = zip.nextEntry
                    }
                }
            }
        }
        return extracted
    }

    private fun extractAllViaTempZipFile(
        uri: Uri,
        targetDir: File
    ): List<Pair<String, File>> {
        val tempFile = copyUriToTempFile(uri) ?: return emptyList()
        val extracted = mutableListOf<Pair<String, File>>()
        var totalBytes = 0L
        try {
            runCatching {
                ZipFile(tempFile).use { zip ->
                    var index = 0
                    val entries = zip.entries()
                    while (entries.hasMoreElements() && extracted.size < MAX_PAGES && totalBytes < MAX_TOTAL_EXTRACT_BYTES) {
                        val entry = entries.nextElement()
                        val normalized = entry.name.replace('\\', '/')
                        if (!entry.isDirectory && isValidImageEntry(normalized)) {
                            val outFile = buildTempImageFile(targetDir, index++, normalized)
                            if (isInsideDir(outFile, targetDir)) {
                                val remaining = (MAX_TOTAL_EXTRACT_BYTES - totalBytes).coerceAtMost(MAX_SINGLE_IMAGE_BYTES)
                                val written = zip.getInputStream(entry).use { input ->
                                    outFile.outputStream().use { out -> copyWithLimit(input, out, remaining) }
                                }
                                if (written > 0L) {
                                    totalBytes += written
                                    extracted.add(normalized to outFile)
                                } else {
                                    outFile.delete()
                                }
                            }
                        }
                    }
                }
            }
        } finally {
            tempFile.delete()
        }
        return extracted
    }

    private fun extractAllViaLibArchiveFd(
        uri: Uri,
        targetDir: File
    ): List<Pair<String, File>> {
        val extracted = mutableListOf<Pair<String, File>>()
        runCatching {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                val archive = Archive.readNew()
                try {
                    Archive.readSupportFilterAll(archive)
                    Archive.readSupportFormatAll(archive)
                    Archive.readOpenFd(archive, pfd.fd, 65536L)
                    readAllFromLibArchive(archive, targetDir, extracted)
                } finally {
                    runCatching { Archive.readFree(archive) }
                }
            }
        }
        return extracted
    }

    private fun extractAllViaTempLibArchive(
        uri: Uri,
        targetDir: File
    ): List<Pair<String, File>> {
        val tempFile = copyUriToTempFile(uri) ?: return emptyList()
        val extracted = mutableListOf<Pair<String, File>>()
        try {
            runCatching {
                ParcelFileDescriptor.open(tempFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    val archive = Archive.readNew()
                    try {
                        Archive.readSupportFilterAll(archive)
                        Archive.readSupportFormatAll(archive)
                        Archive.readOpenFd(archive, pfd.fd, 65536L)
                        readAllFromLibArchive(archive, targetDir, extracted)
                    } finally {
                        runCatching { Archive.readFree(archive) }
                    }
                }
            }
        } finally {
            tempFile.delete()
        }
        return extracted
    }

    private fun readAllFromLibArchive(
        archive: Long,
        targetDir: File,
        extracted: MutableList<Pair<String, File>>
    ) {
        var index = 0
        var totalBytes = 0L
        while (extracted.size < MAX_PAGES && totalBytes < MAX_TOTAL_EXTRACT_BYTES) {
            val entry = Archive.readNextHeader(archive)
            if (entry == 0L) break

            val rawPath = (ArchiveEntry.pathnameUtf8(entry)
                ?: ArchiveEntry.pathname(entry)?.decodeToString()
                ?: "").replace('\\', '/')

            if (isValidImageEntry(rawPath)) {
                val outFile = buildTempImageFile(targetDir, index++, rawPath)
                if (isInsideDir(outFile, targetDir)) {
                    ParcelFileDescriptor.open(
                        outFile,
                        ParcelFileDescriptor.MODE_CREATE or ParcelFileDescriptor.MODE_TRUNCATE or ParcelFileDescriptor.MODE_WRITE_ONLY
                    ).use { outPfd ->
                        Archive.readDataIntoFd(archive, outPfd.fd)
                    }
                    val size = outFile.length()
                    if (size in 1L..MAX_SINGLE_IMAGE_BYTES && totalBytes + size <= MAX_TOTAL_EXTRACT_BYTES) {
                        totalBytes += size
                        extracted.add(rawPath to outFile)
                    } else {
                        outFile.delete()
                    }
                } else {
                    Archive.readDataSkip(archive)
                }
            } else {
                Archive.readDataSkip(archive)
            }
        }
    }

    private fun extractMetadataViaZip(
        uri: Uri,
        bookId: String,
        coversDir: File,
        charset: Charset
    ): ComicArchiveMetadata? {
        return runCatching {
            val imagePaths = mutableListOf<String>()
            var comicInfoPath: String? = null

            context.contentResolver.openInputStream(uri)?.use { input ->
                ZipInputStream(input, charset).use { zip ->
                    var entry = zip.nextEntry
                    while (entry != null) {
                        val normalized = entry.name.replace('\\', '/')
                        if (!entry.isDirectory) {
                            if (normalized.substringAfterLast('/').equals("ComicInfo.xml", ignoreCase = true)) {
                                comicInfoPath = normalized
                            } else if (isValidImageEntry(normalized)) {
                                imagePaths.add(normalized)
                            }
                        }
                        zip.closeEntry()
                        entry = zip.nextEntry
                    }
                }
            }

            val firstCoverPath = imagePaths.minWithOrNull(NaturalOrderComparator)
            var savedCoverPath: String? = null
            var title: String? = null
            var series: String? = null
            var number: String? = null
            var writer: String? = null

            if (firstCoverPath != null || comicInfoPath != null) {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    ZipInputStream(input, charset).use { zip ->
                        var entry = zip.nextEntry
                        while (entry != null) {
                            val normalized = entry.name.replace('\\', '/')
                            when (normalized) {
                                firstCoverPath -> {
                                    val ext = sanitizeImageExt(normalized.substringAfterLast('.', "jpg"))
                                    val outFile = File(coversDir, "$bookId.$ext")
                                    if (isInsideDir(outFile, coversDir)) {
                                        val written = outFile.outputStream().use { out ->
                                            copyWithLimit(zip, out, MAX_SINGLE_IMAGE_BYTES)
                                        }
                                        if (written > 0L) {
                                            savedCoverPath = outFile.absolutePath
                                        } else {
                                            outFile.delete()
                                        }
                                    }
                                }
                                comicInfoPath -> {
                                    val xmlFile = File(context.cacheDir, "comicinfo_$bookId.xml")
                                    val written = xmlFile.outputStream().use { out ->
                                        copyWithLimit(zip, out, MAX_XML_BYTES)
                                    }
                                    if (written > 0L) {
                                        val parsed = parseComicInfoXml(xmlFile)
                                        title = parsed.title
                                        series = parsed.series
                                        number = parsed.number
                                        writer = parsed.writer
                                    }
                                    xmlFile.delete()
                                }
                            }
                            zip.closeEntry()
                            if (savedCoverPath != null && (comicInfoPath == null || series != null || title != null)) {
                                break
                            }
                            entry = zip.nextEntry
                        }
                    }
                }
            }

            ComicArchiveMetadata(
                title = title,
                series = series,
                number = number,
                writer = writer,
                coverPath = savedCoverPath
            )
        }.getOrNull()
    }

    private fun extractMetadataViaLibArchiveFd(
        uri: Uri,
        bookId: String,
        coversDir: File
    ): ComicArchiveMetadata {
        return runCatching {
            val imagePaths = mutableListOf<String>()
            var comicInfoPath: String? = null

            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                val archive = Archive.readNew()
                try {
                    Archive.readSupportFilterAll(archive)
                    Archive.readSupportFormatAll(archive)
                    Archive.readOpenFd(archive, pfd.fd, 65536L)
                    scanMetadataHeaders(archive, imagePaths) { comicInfoPath = it }
                } finally {
                    runCatching { Archive.readFree(archive) }
                }
            }

            val firstCoverPath = imagePaths.minWithOrNull(NaturalOrderComparator)
            if (firstCoverPath == null && comicInfoPath == null) {
                return ComicArchiveMetadata()
            }

            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                val archive = Archive.readNew()
                try {
                    Archive.readSupportFilterAll(archive)
                    Archive.readSupportFormatAll(archive)
                    Archive.readOpenFd(archive, pfd.fd, 65536L)
                    extractSelectedMetadataEntries(archive, bookId, coversDir, firstCoverPath, comicInfoPath)
                } finally {
                    runCatching { Archive.readFree(archive) }
                }
            } ?: ComicArchiveMetadata()
        }.getOrDefault(ComicArchiveMetadata())
    }

    private fun extractMetadataViaLibArchiveTemp(
        uri: Uri,
        bookId: String,
        coversDir: File
    ): ComicArchiveMetadata {
        val tempFile = copyUriToTempFile(uri) ?: return ComicArchiveMetadata()
        return try {
            runCatching {
                val imagePaths = mutableListOf<String>()
                var comicInfoPath: String? = null

                ParcelFileDescriptor.open(tempFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    val scanArchive = Archive.readNew()
                    try {
                        Archive.readSupportFilterAll(scanArchive)
                        Archive.readSupportFormatAll(scanArchive)
                        Archive.readOpenFd(scanArchive, pfd.fd, 65536L)
                        scanMetadataHeaders(scanArchive, imagePaths) { comicInfoPath = it }
                    } finally {
                        runCatching { Archive.readFree(scanArchive) }
                    }
                }

                val firstCoverPath = imagePaths.minWithOrNull(NaturalOrderComparator)
                if (firstCoverPath == null && comicInfoPath == null) {
                    return@runCatching ComicArchiveMetadata()
                }

                ParcelFileDescriptor.open(tempFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    val extractArchive = Archive.readNew()
                    try {
                        Archive.readSupportFilterAll(extractArchive)
                        Archive.readSupportFormatAll(extractArchive)
                        Archive.readOpenFd(extractArchive, pfd.fd, 65536L)
                        extractSelectedMetadataEntries(extractArchive, bookId, coversDir, firstCoverPath, comicInfoPath)
                    } finally {
                        runCatching { Archive.readFree(extractArchive) }
                    }
                }
            }.getOrDefault(ComicArchiveMetadata())
        } finally {
            tempFile.delete()
        }
    }

    private fun scanMetadataHeaders(
        archive: Long,
        imagePaths: MutableList<String>,
        onComicInfoFound: (String) -> Unit
    ) {
        while (true) {
            val entry = Archive.readNextHeader(archive)
            if (entry == 0L) break
            val rawPath = (ArchiveEntry.pathnameUtf8(entry)
                ?: ArchiveEntry.pathname(entry)?.decodeToString()
                ?: "").replace('\\', '/')
            if (rawPath.substringAfterLast('/').equals("ComicInfo.xml", ignoreCase = true)) {
                onComicInfoFound(rawPath)
            } else if (isValidImageEntry(rawPath)) {
                imagePaths.add(rawPath)
            }
            Archive.readDataSkip(archive)
        }
    }

    private fun extractSelectedMetadataEntries(
        archive: Long,
        bookId: String,
        coversDir: File,
        firstCoverPath: String?,
        comicInfoPath: String?
    ): ComicArchiveMetadata {
        var savedCoverPath: String? = null
        var title: String? = null
        var series: String? = null
        var number: String? = null
        var writer: String? = null

        while (true) {
            val entry = Archive.readNextHeader(archive)
            if (entry == 0L) break
            val rawPath = (ArchiveEntry.pathnameUtf8(entry)
                ?: ArchiveEntry.pathname(entry)?.decodeToString()
                ?: "").replace('\\', '/')

            when (rawPath) {
                firstCoverPath -> {
                    val ext = rawPath.substringAfterLast('.', "jpg").lowercase()
                    val outFile = File(coversDir, "$bookId.$ext")
                    ParcelFileDescriptor.open(
                        outFile,
                        ParcelFileDescriptor.MODE_CREATE or ParcelFileDescriptor.MODE_TRUNCATE or ParcelFileDescriptor.MODE_WRITE_ONLY
                    ).use { outPfd ->
                        Archive.readDataIntoFd(archive, outPfd.fd)
                    }
                    if (outFile.length() > 0L) {
                        savedCoverPath = outFile.absolutePath
                    } else {
                        outFile.delete()
                    }
                }
                comicInfoPath -> {
                    val xmlFile = File(context.cacheDir, "comicinfo_$bookId.xml")
                    ParcelFileDescriptor.open(
                        xmlFile,
                        ParcelFileDescriptor.MODE_CREATE or ParcelFileDescriptor.MODE_TRUNCATE or ParcelFileDescriptor.MODE_WRITE_ONLY
                    ).use { outPfd ->
                        Archive.readDataIntoFd(archive, outPfd.fd)
                    }
                    val parsed = parseComicInfoXml(xmlFile)
                    title = parsed.title
                    series = parsed.series
                    number = parsed.number
                    writer = parsed.writer
                    xmlFile.delete()
                }
                else -> Archive.readDataSkip(archive)
            }
            if (savedCoverPath != null && (comicInfoPath == null || series != null || title != null)) {
                break
            }
        }

        return ComicArchiveMetadata(
            title = title,
            series = series,
            number = number,
            writer = writer,
            coverPath = savedCoverPath
        )
    }

    private fun buildTempImageFile(targetDir: File, index: Int, normalizedPath: String): File {
        val ext = normalizedPath.substringAfterLast('.', "jpg").lowercase()
        val safeBase = normalizedPath.substringAfterLast('/').replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val tempName = "%05d_%s".format(index, safeBase)
        return File(targetDir, if (tempName.endsWith(".$ext", true)) tempName else "$tempName.$ext")
    }

    private fun copyUriToTempFile(uri: Uri): File? {
        return runCatching {
            val temp = File.createTempFile("comic_archive_", ".tmp", context.cacheDir)
            val written = context.contentResolver.openInputStream(uri)?.use { input ->
                temp.outputStream().use { out -> copyWithLimit(input, out, MAX_TEMP_ARCHIVE_BYTES) }
            } ?: -1L
            if (written > 0L) temp else {
                temp.delete()
                null
            }
        }.getOrNull()
    }

    private fun copyWithLimit(input: InputStream, output: OutputStream, maxBytes: Long): Long {
        if (maxBytes <= 0L) return -1L
        val buffer = ByteArray(16384)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read == -1) break
            total += read
            if (total > maxBytes) return -1L
            output.write(buffer, 0, read)
        }
        return total
    }

    private fun sanitizeId(rawId: String): String {
        return if (safeIdRegex.matches(rawId)) rawId else rawId.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(64).ifBlank { "item" }
    }

    private fun sanitizeImageExt(rawExt: String): String {
        val clean = rawExt.lowercase().trim()
        return if (clean in imageExtensions) clean else "jpg"
    }

    private fun isInsideDir(file: File, dir: File): Boolean {
        return runCatching {
            file.canonicalPath.startsWith(dir.canonicalPath + File.separator)
        }.getOrDefault(false)
    }

    private fun clearDir(dir: File) {
        dir.listFiles()?.forEach { it.delete() }
    }

    /**
     * Comprime y escala una portada a máx. 480 px de ancho en JPEG (RGB_565)
     * para ahorrar almacenamiento y RAM en e-readers.
     */
    private fun compressCoverImage(source: File, destJpg: File): String? {
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(source.absolutePath, bounds)
            val srcW = bounds.outWidth
            val srcH = bounds.outHeight
            if (srcW <= 0 || srcH <= 0) {
                source.copyTo(destJpg, overwrite = true)
                return@runCatching if (destJpg.length() > 0L) destJpg.absolutePath else null
            }
            var sampleSize = 1
            while (srcW / (sampleSize * 2) >= 480) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            val bitmap = BitmapFactory.decodeFile(source.absolutePath, decodeOpts)
                ?: return@runCatching null
            try {
                destJpg.outputStream().use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 82, out)
                }
            } finally {
                bitmap.recycle()
            }
            if (destJpg.length() > 0L) destJpg.absolutePath else null
        }.getOrNull()
    }

    private fun pruneComicCacheIfNeeded(cacheRoot: File, excludeDirName: String) {
        runCatching {
            val dirs = cacheRoot.listFiles()?.filter { it.isDirectory } ?: return
            var totalBytes = dirs.sumOf { d -> d.walkTopDown().filter { it.isFile }.sumOf { it.length() } }
            if (totalBytes <= MAX_DISK_CACHE_BYTES) return
            val ordered = dirs
                .filter { it.name != excludeDirName }
                .sortedBy { it.lastModified() }
            for (dir in ordered) {
                if (totalBytes <= MAX_DISK_CACHE_BYTES * 0.7) break
                val size = dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
                dir.deleteRecursively()
                totalBytes -= size
            }
        }
    }

    private fun parseComicInfoXml(file: File): ComicArchiveMetadata {
        if (!file.exists() || file.length() > MAX_XML_BYTES) return ComicArchiveMetadata()
        return runCatching {
            var title: String? = null
            var series: String? = null
            var number: String? = null
            var writer: String? = null
            file.inputStream().use { input ->
                val parser = Xml.newPullParser().apply {
                    setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
                    runCatching { setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false) }
                    setInput(input, null)
                }
                var event = parser.eventType
                while (event != XmlPullParser.END_DOCUMENT) {
                    if (event == XmlPullParser.START_TAG) {
                        when (parser.name) {
                            "Title" -> title = parser.nextText().trim().ifBlank { null }
                            "Series" -> series = parser.nextText().trim().ifBlank { null }
                            "Number" -> number = parser.nextText().trim().ifBlank { null }
                            "Writer" -> writer = parser.nextText().trim().ifBlank { null }
                        }
                    }
                    event = parser.next()
                }
            }
            ComicArchiveMetadata(title = title, series = series, number = number, writer = writer)
        }.getOrDefault(ComicArchiveMetadata())
    }

    private fun isValidImageEntry(path: String): Boolean {
        if (path.isBlank() || path.endsWith("/")) return false
        if (path.contains("__MACOSX", ignoreCase = true)) return false
        val name = path.substringAfterLast('/')
        if (name.startsWith(".")) return false
        val ext = name.substringAfterLast('.', "").lowercase()
        return ext in imageExtensions
    }

    companion object {
        private const val MAX_PAGES = 3000
        private const val MAX_SINGLE_IMAGE_BYTES = 40L * 1024 * 1024         // 40 MB
        private const val MAX_TOTAL_EXTRACT_BYTES = 2L * 1024 * 1024 * 1024  // 2 GB (ómnibus grandes)
        private const val MAX_TEMP_ARCHIVE_BYTES = 2L * 1024 * 1024 * 1024   // 2 GB
        private const val MAX_XML_BYTES = 1L * 1024 * 1024                   // 1 MB
        private const val MAX_DISK_CACHE_BYTES = 250L * 1024 * 1024          // 250 MB caché LRU
    }
}

private object NaturalOrderComparator : Comparator<String> {
    private val chunkRegex = Regex("(\\d+|\\D+)")

    override fun compare(a: String, b: String): Int {
        val partsA = chunkRegex.findAll(a.lowercase()).map { it.value }.toList()
        val partsB = chunkRegex.findAll(b.lowercase()).map { it.value }.toList()
        val minLen = minOf(partsA.size, partsB.size)
        for (i in 0 until minLen) {
            val pa = partsA[i]
            val pb = partsB[i]
            if (pa != pb) {
                val na = pa.toBigIntegerOrNull()
                val nb = pb.toBigIntegerOrNull()
                return if (na != null && nb != null) {
                    na.compareTo(nb)
                } else {
                    pa.compareTo(pb)
                }
            }
        }
        return partsA.size.compareTo(partsB.size)
    }
}
