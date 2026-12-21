package com.lector.epubcomics.core.files

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import javax.inject.Inject
import javax.inject.Singleton

data class OnlineMetadataCandidate(
    val title: String,
    val author: String?,
    val coverUrl: String?
)

@Singleton
class OnlineMetadataService @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val allowedCoverHosts = setOf(
        "books.google.com",
        "books.googleusercontent.com",
        "lh3.googleusercontent.com",
        "covers.openlibrary.org"
    )
    private val safeIdRegex = Regex("^[a-zA-Z0-9_-]{1,64}$")

    suspend fun searchMetadata(query: String): List<OnlineMetadataCandidate> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()
        val encoded = URLEncoder.encode(query.trim().take(200), "UTF-8")

        // 1) Intentar Google Books API (sin clave necesaria para búsquedas básicas)
        val googleResults = runCatching {
            val url = URL("https://www.googleapis.com/books/v1/volumes?q=$encoded&maxResults=8")
            val body = fetchHttpsText(url, MAX_API_RESPONSE_BYTES) ?: return@runCatching emptyList()
            val root = JSONObject(body)
            val items = root.optJSONArray("items") ?: return@runCatching emptyList()
            buildList {
                for (i in 0 until items.length()) {
                    val info = items.optJSONObject(i)?.optJSONObject("volumeInfo") ?: continue
                    val title = info.optString("title").takeIf { it.isNotBlank() } ?: continue
                    val authorsArray = info.optJSONArray("authors")
                    val author = if (authorsArray != null && authorsArray.length() > 0) {
                        (0 until authorsArray.length())
                            .mapNotNull { authorsArray.optString(it).takeIf { s -> s.isNotBlank() } }
                            .joinToString(", ")
                    } else null
                    val thumb = info.optJSONObject("imageLinks")?.optString("thumbnail")
                        ?.replace("http://", "https://")
                        ?.takeIf { isAllowedCoverUrl(it) }
                    add(OnlineMetadataCandidate(title = title, author = author, coverUrl = thumb))
                }
            }
        }.getOrDefault(emptyList())

        if (googleResults.isNotEmpty()) return@withContext googleResults

        // 2) Fallback: Open Library API
        runCatching {
            val url = URL("https://openlibrary.org/search.json?q=$encoded&limit=8")
            val body = fetchHttpsText(url, MAX_API_RESPONSE_BYTES) ?: return@runCatching emptyList()
            val docs = JSONObject(body).optJSONArray("docs") ?: return@runCatching emptyList()
            buildList {
                for (i in 0 until docs.length()) {
                    val doc = docs.optJSONObject(i) ?: continue
                    val title = doc.optString("title").takeIf { it.isNotBlank() } ?: continue
                    val authorArr = doc.optJSONArray("author_name")
                    val author = authorArr?.optString(0)?.takeIf { it.isNotBlank() }
                    val coverId = doc.optInt("cover_i", -1)
                    val coverUrl = if (coverId > 0) "https://covers.openlibrary.org/b/id/$coverId-M.jpg" else null
                    add(OnlineMetadataCandidate(title = title, author = author, coverUrl = coverUrl))
                }
            }
        }.getOrDefault(emptyList())
    }

    suspend fun downloadCover(coverUrl: String, bookId: String): String? = withContext(Dispatchers.IO) {
        if (!isAllowedCoverUrl(coverUrl)) return@withContext null
        if (!safeIdRegex.matches(bookId)) return@withContext null

        runCatching {
            val coversDir = File(context.filesDir, "covers").apply { mkdirs() }
            val outFile = File(coversDir, "${bookId}_online.jpg")
            if (!outFile.canonicalPath.startsWith(coversDir.canonicalPath + File.separator)) {
                return@runCatching null
            }

            val conn = (URL(coverUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 8000
                requestMethod = "GET"
                instanceFollowRedirects = true
            }
            try {
                if (conn.responseCode !in 200..299) return@runCatching null
                // Verificar destino final tras posibles redirecciones
                val finalUrl = conn.url
                if (!isAllowedCoverUrl(finalUrl.toString())) return@runCatching null
                val contentType = conn.contentType?.lowercase().orEmpty()
                if (contentType.isNotBlank() && !contentType.startsWith("image/")) {
                    return@runCatching null
                }

                val written = conn.inputStream.use { input ->
                    outFile.outputStream().use { out ->
                        copyWithLimit(input, out, MAX_COVER_BYTES)
                    }
                }
                if (written in 1L..MAX_COVER_BYTES) {
                    outFile.absolutePath
                } else {
                    outFile.delete()
                    null
                }
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    private fun isAllowedCoverUrl(rawUrl: String): Boolean {
        val parsed = runCatching { URL(rawUrl) }.getOrNull() ?: return false
        if (!parsed.protocol.equals("https", ignoreCase = true)) return false
        val host = parsed.host.lowercase()
        return host in allowedCoverHosts
    }

    private fun fetchHttpsText(url: URL, maxBytes: Long): String? {
        if (!url.protocol.equals("https", ignoreCase = true)) return null
        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 8000
            readTimeout = 8000
            requestMethod = "GET"
        }
        return try {
            if (conn.responseCode !in 200..299) return null
            val baos = ByteArrayOutputStream()
            val written = conn.inputStream.use { input -> copyWithLimit(input, baos, maxBytes) }
            if (written < 0L) null else baos.toString(Charsets.UTF_8.name())
        } finally {
            conn.disconnect()
        }
    }

    private fun copyWithLimit(input: InputStream, output: OutputStream, maxBytes: Long): Long {
        val buffer = ByteArray(8192)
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

    companion object {
        private const val MAX_API_RESPONSE_BYTES = 2L * 1024 * 1024 // 2 MB
        private const val MAX_COVER_BYTES = 5L * 1024 * 1024        // 5 MB
    }
}
