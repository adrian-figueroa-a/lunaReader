package com.lector.epubcomics.core.files

import android.content.Context
import android.net.Uri
import android.util.Xml
import com.lector.epubcomics.core.database.BookDao
import com.lector.epubcomics.core.database.BookEntity
import com.lector.epubcomics.core.model.BookFormat
import com.lector.epubcomics.core.model.ContentCategory
import com.lector.epubcomics.core.reader.comic.ComicArchiveExtractor
import com.lector.epubcomics.core.reader.comic.PdfPageRenderer
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipInputStream
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BookImporter @Inject constructor(
    @ApplicationContext private val context: Context,
    private val safFileRepository: SafFileRepository,
    private val bookDao: BookDao,
    private val comicArchiveExtractor: ComicArchiveExtractor,
    private val pdfPageRenderer: PdfPageRenderer
) {
    suspend fun importFromUri(
        uri: Uri,
        fileNameHint: String? = null,
        formatHint: BookFormat? = null,
        categoryHint: ContentCategory? = null,
        folderNameHint: String? = null
    ): BookEntity? = withContext(Dispatchers.IO) {
        safFileRepository.persistFileReadPermission(uri)

        val displayName = fileNameHint ?: safFileRepository.queryDisplayName(uri) ?: "Archivo"
        val mimeType = context.contentResolver.getType(uri)
        val format = formatHint ?: SafFileRepository.detectBookFormat(displayName, mimeType)
            ?: return@withContext null

        val bookId = sha256(uri.toString())
        val existing = bookDao.getById(bookId)
        if (existing != null) {
            var updated = existing
            // Actualizar el nombre de carpeta si difiere al re-escanear
            if (updated.folderName != folderNameHint) {
                bookDao.updateFolderName(bookId, folderNameHint)
                updated = updated.copy(folderName = folderNameHint)
            }
            // Re-extraer portada si faltaba o el archivo ya no existe
            val hasValidCover = !updated.coverPath.isNullOrBlank() && File(updated.coverPath!!).exists()
            if (!hasValidCover) {
                val recoveredCover = when (updated.format) {
                    BookFormat.EPUB -> extractEpubMetadata(uri, bookId).coverPath
                    BookFormat.PDF -> pdfPageRenderer.extractCover(uri, bookId)
                    BookFormat.CBR, BookFormat.CBZ -> comicArchiveExtractor.extractMetadataAndCover(uri, bookId).coverPath
                    BookFormat.TXT, BookFormat.FB2, BookFormat.HTML -> null
                }
                if (!recoveredCover.isNullOrBlank()) {
                    bookDao.updateCoverPath(bookId, recoveredCover)
                    updated = updated.copy(coverPath = recoveredCover)
                }
            }
            return@withContext updated
        }

        val fallbackTitle = cleanComicTitle(displayName)
        val category = categoryHint ?: inferCategory(format, displayName, uri.toString())
        val folderName = folderNameHint?.takeIf { it.isNotBlank() }

        var seriesName: String? = null
        val (title, author, coverPath) = when (format) {
            BookFormat.EPUB -> {
                val meta = extractEpubMetadata(uri, bookId)
                Triple(
                    meta.title?.takeIf { it.isNotBlank() } ?: fallbackTitle,
                    meta.author?.takeIf { it.isNotBlank() },
                    meta.coverPath
                )
            }
            BookFormat.PDF -> {
                val cover = pdfPageRenderer.extractCover(uri, bookId)
                Triple(fallbackTitle, null, cover)
            }
            BookFormat.CBR, BookFormat.CBZ -> {
                val meta = comicArchiveExtractor.extractMetadataAndCover(uri, bookId)
                seriesName = meta.series
                val resolvedTitle = when {
                    !meta.series.isNullOrBlank() && !meta.number.isNullOrBlank() -> "${meta.series} #${meta.number}"
                    !meta.title.isNullOrBlank() -> meta.title
                    else -> fallbackTitle
                }
                Triple(resolvedTitle, meta.writer, meta.coverPath)
            }
            BookFormat.TXT, BookFormat.FB2, BookFormat.HTML -> {
                val meta = TextToEpubConverter.extractMetadata(context, uri, format)
                Triple(
                    meta.title?.takeIf { it.isNotBlank() } ?: fallbackTitle,
                    meta.author?.takeIf { it.isNotBlank() },
                    null
                )
            }
        }

        val entity = BookEntity(
            id = bookId,
            uri = uri.toString(),
            title = title,
            author = author,
            format = format,
            category = category,
            coverPath = coverPath,
            folderName = folderName,
            series = seriesName,
            addedAt = System.currentTimeMillis()
        )
        bookDao.upsert(entity)
        entity
    }

    private fun cleanComicTitle(fileName: String): String {
        val base = fileName.substringBeforeLast('.').ifBlank { fileName }
        return base.replace('_', ' ').replace(Regex("\\s+"), " ").trim()
    }

    private fun inferCategory(format: BookFormat, fileName: String, uriText: String): ContentCategory {
        val hintText = "$fileName $uriText".lowercase()
        val isMangaHint = hintText.contains("manga") ||
            hintText.contains("manhwa") ||
            hintText.contains("tomo") ||
            hintText.contains("tankobon")
        return when (format) {
            BookFormat.EPUB, BookFormat.TXT, BookFormat.FB2, BookFormat.HTML -> ContentCategory.BOOK
            BookFormat.PDF -> if (isMangaHint) ContentCategory.MANGA else ContentCategory.BOOK
            BookFormat.CBR, BookFormat.CBZ -> if (isMangaHint) ContentCategory.MANGA else ContentCategory.COMIC
        }
    }

    private data class EpubMetadata(
        val title: String?,
        val author: String?,
        val coverPath: String?
    )

    private fun extractEpubMetadata(uri: Uri, bookId: String): EpubMetadata {
        return runCatching {
            val opfPath = findOpfPath(uri) ?: return EpubMetadata(null, null, null)
            val opfDir = opfPath.substringBeforeLast('/', "")

            var title: String? = null
            var author: String? = null
            var coverId: String? = null
            var coverHref: String? = null
            val manifest = mutableMapOf<String, String>()

            context.contentResolver.openInputStream(uri)?.use { input ->
                ZipInputStream(input).use { zip ->
                    var entry = zip.nextEntry
                    while (entry != null) {
                        if (entry.name == opfPath) {
                            val parser = Xml.newPullParser().apply {
                                setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
                                runCatching { setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false) }
                                setInput(zip, null)
                            }
                            var event = parser.eventType
                            while (event != XmlPullParser.END_DOCUMENT) {
                                if (event == XmlPullParser.START_TAG) {
                                    when (parser.name) {
                                        "title" -> if (title == null) title = parser.nextText().trim()
                                        "creator" -> if (author == null) author = parser.nextText().trim()
                                        "meta" -> {
                                            if (parser.getAttributeValue(null, "name") == "cover") {
                                                coverId = parser.getAttributeValue(null, "content")
                                            }
                                        }
                                        "item" -> {
                                            val id = parser.getAttributeValue(null, "id")
                                            val href = parser.getAttributeValue(null, "href")
                                            val props = parser.getAttributeValue(null, "properties")
                                            if (id != null && href != null) {
                                                manifest[id] = href
                                                if (props?.contains("cover-image") == true) {
                                                    coverHref = href
                                                }
                                            }
                                        }
                                    }
                                }
                                event = parser.next()
                            }
                            break
                        }
                        entry = zip.nextEntry
                    }
                }
            }

            val resolvedCoverHref = coverHref ?: coverId?.let { manifest[it] }
            val fullCoverEntry = resolvedCoverHref?.let { href ->
                if (opfDir.isEmpty()) href else "$opfDir/$href"
            }
            val savedCoverPath = fullCoverEntry?.let { extractCoverFile(uri, it, bookId) }

            EpubMetadata(title = title, author = author, coverPath = savedCoverPath)
        }.getOrDefault(EpubMetadata(null, null, null))
    }

    private fun findOpfPath(uri: Uri): String? {
        context.contentResolver.openInputStream(uri)?.use { input ->
            ZipInputStream(input).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (entry.name == "META-INF/container.xml") {
                        val parser = Xml.newPullParser().apply {
                            setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
                            runCatching { setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false) }
                            setInput(zip, null)
                        }
                        var event = parser.eventType
                        while (event != XmlPullParser.END_DOCUMENT) {
                            if (event == XmlPullParser.START_TAG && parser.name == "rootfile") {
                                return parser.getAttributeValue(null, "full-path")
                            }
                            event = parser.next()
                        }
                    }
                    entry = zip.nextEntry
                }
            }
        }
        return null
    }

    private fun extractCoverFile(uri: Uri, coverEntryPath: String, bookId: String): String? {
        val coversDir = File(context.filesDir, "covers").apply { mkdirs() }
        val allowedExts = setOf("jpg", "jpeg", "png", "webp", "gif")
        val rawExt = coverEntryPath.substringAfterLast('.', "jpg").lowercase()
        val ext = if (rawExt in allowedExts) rawExt else "jpg"
        val targetFile = File(coversDir, "$bookId.$ext")
        if (!runCatching { targetFile.canonicalPath.startsWith(coversDir.canonicalPath + File.separator) }.getOrDefault(false)) {
            return null
        }

        context.contentResolver.openInputStream(uri)?.use { input ->
            ZipInputStream(input).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (entry.name == coverEntryPath) {
                        val buffer = ByteArray(16384)
                        var total = 0L
                        val maxCoverBytes = 15L * 1024 * 1024
                        targetFile.outputStream().use { out ->
                            while (true) {
                                val read = zip.read(buffer)
                                if (read == -1) break
                                total += read
                                if (total > maxCoverBytes) {
                                    targetFile.delete()
                                    return null
                                }
                                out.write(buffer, 0, read)
                            }
                        }
                        return if (total > 0L) targetFile.absolutePath else {
                            targetFile.delete()
                            null
                        }
                    }
                    entry = zip.nextEntry
                }
            }
        }
        return null
    }

    private fun sha256(value: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(value.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }.take(24)
    }
}
