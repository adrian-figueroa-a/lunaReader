package com.lector.epubcomics.core.files

import android.content.Context
import android.net.Uri
import com.lector.epubcomics.core.database.BookDao
import com.lector.epubcomics.core.database.BookEntity
import com.lector.epubcomics.core.database.BookmarkDao
import com.lector.epubcomics.core.database.BookmarkEntity
import com.lector.epubcomics.core.database.HighlightDao
import com.lector.epubcomics.core.database.HighlightEntity
import com.lector.epubcomics.core.model.BookFormat
import com.lector.epubcomics.core.model.ContentCategory
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LibraryBackupManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val bookDao: BookDao,
    private val bookmarkDao: BookmarkDao,
    private val highlightDao: HighlightDao
) {
    private val safeIdRegex = Regex("^[a-zA-Z0-9_-]{8,64}$")

    suspend fun exportToUri(uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val books = bookDao.observeAllBooks().first()
            val bookmarks = bookmarkDao.getAll()
            val highlights = highlightDao.getAll()

            val root = JSONObject().apply {
                put("version", 1)
                put("exportedAt", System.currentTimeMillis())
                put("books", JSONArray().apply {
                    books.forEach { b ->
                        put(JSONObject().apply {
                            put("id", b.id)
                            put("uri", b.uri)
                            put("title", b.title)
                            put("author", b.author ?: JSONObject.NULL)
                            put("format", b.format.name)
                            put("category", b.category.name)
                            put("coverPath", b.coverPath ?: JSONObject.NULL)
                            put("folderName", b.folderName ?: JSONObject.NULL)
                            put("series", b.series ?: JSONObject.NULL)
                            put("rating", b.rating)
                            put("progressPercent", b.progressPercent.toDouble())
                            put("currentPage", b.currentPage)
                            put("totalPages", b.totalPages)
                            put("locatorJson", b.locatorJson ?: JSONObject.NULL)
                            put("lastReadAt", b.lastReadAt ?: JSONObject.NULL)
                            put("addedAt", b.addedAt)
                        })
                    }
                })
                put("bookmarks", JSONArray().apply {
                    bookmarks.forEach { bm ->
                        put(JSONObject().apply {
                            put("bookId", bm.bookId)
                            put("label", bm.label)
                            put("pageNumber", bm.pageNumber ?: JSONObject.NULL)
                            put("locatorJson", bm.locatorJson ?: JSONObject.NULL)
                            put("createdAt", bm.createdAt)
                        })
                    }
                })
                put("highlights", JSONArray().apply {
                    highlights.forEach { hl ->
                        put(JSONObject().apply {
                            put("bookId", hl.bookId)
                            put("selectedText", hl.selectedText)
                            put("note", hl.note ?: JSONObject.NULL)
                            put("colorArgb", hl.colorArgb)
                            put("locatorJson", hl.locatorJson)
                            put("createdAt", hl.createdAt)
                        })
                    }
                })
            }

            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(root.toString(2).toByteArray(Charsets.UTF_8))
            } ?: error("No se pudo escribir el archivo de respaldo")

            books.size
        }
    }

    suspend fun importFromUri(uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val content = readBoundedText(uri, MAX_BACKUP_BYTES)
                ?: error("El archivo de respaldo no se pudo leer o supera el límite permitido (10 MB)")
            val root = JSONObject(content)
            val coversDirCanonical = File(context.filesDir, "covers").canonicalPath + File.separator
            val booksArr = root.optJSONArray("books") ?: JSONArray()
            var importedCount = 0

            for (i in 0 until booksArr.length()) {
                val obj = booksArr.optJSONObject(i) ?: continue
                val id = obj.optString("id").takeIf { safeIdRegex.matches(it) } ?: continue
                val fileUri = obj.optString("uri").takeIf { it.startsWith("content://") } ?: continue
                val title = obj.optString("title").trim().take(500).takeIf { it.isNotBlank() } ?: continue
                val format = runCatching { BookFormat.valueOf(obj.optString("format")) }.getOrNull() ?: continue
                val category = runCatching { ContentCategory.valueOf(obj.optString("category")) }
                    .getOrDefault(ContentCategory.BOOK)

                // Validar que coverPath permanezca estrictamente dentro de filesDir/covers
                val safeCoverPath = obj.optStringOrNull("coverPath")?.let { rawPath ->
                    runCatching {
                        val f = File(rawPath)
                        if (f.canonicalPath.startsWith(coversDirCanonical) && f.exists()) f.absolutePath else null
                    }.getOrNull()
                }

                val entity = BookEntity(
                    id = id,
                    uri = fileUri,
                    title = title,
                    author = obj.optStringOrNull("author")?.take(300),
                    format = format,
                    category = category,
                    coverPath = safeCoverPath,
                    folderName = obj.optStringOrNull("folderName")?.take(300),
                    series = obj.optStringOrNull("series")?.take(300),
                    rating = obj.optInt("rating", 0).coerceIn(0, 5),
                    progressPercent = obj.optDouble("progressPercent", 0.0).toFloat().coerceIn(0f, 1f),
                    currentPage = obj.optInt("currentPage", 0).coerceAtLeast(0),
                    totalPages = obj.optInt("totalPages", 0).coerceAtLeast(0),
                    locatorJson = obj.optStringOrNull("locatorJson"),
                    lastReadAt = if (obj.isNull("lastReadAt")) null else obj.optLong("lastReadAt"),
                    addedAt = obj.optLong("addedAt", System.currentTimeMillis())
                )
                bookDao.upsert(entity)
                importedCount++
            }

            val bookmarksArr = root.optJSONArray("bookmarks") ?: JSONArray()
            for (i in 0 until bookmarksArr.length()) {
                val obj = bookmarksArr.optJSONObject(i) ?: continue
                val bookId = obj.optString("bookId").takeIf { safeIdRegex.matches(it) } ?: continue
                if (bookDao.getById(bookId) == null) continue
                bookmarkDao.insert(
                    BookmarkEntity(
                        bookId = bookId,
                        label = obj.optString("label", "Marcador").take(200),
                        pageNumber = if (obj.isNull("pageNumber")) null else obj.optInt("pageNumber").coerceAtLeast(0),
                        locatorJson = obj.optStringOrNull("locatorJson"),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }

            val highlightsArr = root.optJSONArray("highlights") ?: JSONArray()
            for (i in 0 until highlightsArr.length()) {
                val obj = highlightsArr.optJSONObject(i) ?: continue
                val bookId = obj.optString("bookId").takeIf { safeIdRegex.matches(it) } ?: continue
                if (bookDao.getById(bookId) == null) continue
                val locJson = obj.optString("locatorJson").takeIf { it.isNotBlank() } ?: continue
                highlightDao.insert(
                    HighlightEntity(
                        bookId = bookId,
                        selectedText = obj.optString("selectedText", "").take(2000),
                        note = obj.optStringOrNull("note")?.take(2000),
                        colorArgb = obj.optInt("colorArgb", 0xFFFFEB3B.toInt()),
                        locatorJson = locJson,
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }

            importedCount
        }
    }

    suspend fun exportHighlightsToMarkdown(uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val booksById = bookDao.observeAllBooks().first().associateBy { it.id }
            val highlights = highlightDao.getAll()
            val sb = StringBuilder()
            sb.appendLine("# Frases destacadas y notas — lunaReader")
            sb.appendLine()
            if (highlights.isEmpty()) {
                sb.appendLine("_Aún no tienes frases destacadas guardadas._")
            } else {
                val grouped = highlights.groupBy { it.bookId }
                for ((bookId, list) in grouped) {
                    val book = booksById[bookId]
                    val title = book?.title ?: "Libro"
                    val author = book?.author?.takeIf { it.isNotBlank() }?.let { " — $it" }.orEmpty()
                    sb.appendLine("## $title$author")
                    sb.appendLine()
                    for (hl in list) {
                        sb.appendLine("> ${hl.selectedText.trim().replace("\n", "\n> ")}")
                        if (!hl.note.isNullOrBlank()) {
                            sb.appendLine()
                            sb.appendLine("- **Nota:** ${hl.note.trim()}")
                        }
                        sb.appendLine()
                    }
                }
            }
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(sb.toString().toByteArray(Charsets.UTF_8))
            } ?: error("No se pudo escribir el archivo Markdown")
            highlights.size
        }
    }

    private fun readBoundedText(uri: Uri, maxBytes: Long): String? {
        val baos = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0L
        context.contentResolver.openInputStream(uri)?.use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                total += read
                if (total > maxBytes) return null
                baos.write(buffer, 0, read)
            }
        } ?: return null
        return baos.toString(Charsets.UTF_8.name())
    }

    private fun JSONObject.optStringOrNull(key: String): String? {
        if (isNull(key)) return null
        return optString(key).takeIf { it.isNotBlank() }
    }

    companion object {
        private const val MAX_BACKUP_BYTES = 10L * 1024 * 1024 // 10 MB
    }
}
