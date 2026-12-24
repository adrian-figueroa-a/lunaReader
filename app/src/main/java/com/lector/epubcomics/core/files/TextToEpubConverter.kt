package com.lector.epubcomics.core.files

import android.content.Context
import android.net.Uri
import android.util.Xml
import com.lector.epubcomics.core.model.BookFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Convierte archivos de texto plano (.txt), FictionBook (.fb2) y HTML (.html/.htm)
 * en un EPUB ligero en caché para que se abran con todas las funciones del lector EPUB
 * (temas, fuentes, subrayados, marcadores, TTS, diccionario y estimación de tiempo).
 */
object TextToEpubConverter {
    private const val MAX_INPUT_BYTES = 20 * 1024 * 1024 // 20 MB

    data class SimpleMeta(val title: String?, val author: String?)

    fun extractMetadata(context: Context, uri: Uri, format: BookFormat): SimpleMeta {
        return runCatching {
            val raw = readTextBounded(context, uri, 256 * 1024) ?: return SimpleMeta(null, null)
            when (format) {
                BookFormat.FB2 -> parseFb2Meta(raw)
                BookFormat.HTML -> {
                    val title = Regex("<title[^>]*>(.*?)</title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                        .find(raw)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }
                    SimpleMeta(title = title, author = null)
                }
                else -> SimpleMeta(null, null)
            }
        }.getOrDefault(SimpleMeta(null, null))
    }

    suspend fun getOrCreateEpub(
        context: Context,
        uri: Uri,
        bookId: String,
        format: BookFormat,
        title: String,
        author: String?
    ): File? = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "converted_epubs").apply { mkdirs() }
        val outFile = File(dir, "$bookId.epub")
        if (outFile.exists() && outFile.length() > 100L) return@withContext outFile

        val rawText = readTextBounded(context, uri, MAX_INPUT_BYTES) ?: return@withContext null
        val bodyHtml = when (format) {
            BookFormat.TXT -> txtToXhtmlBody(rawText)
            BookFormat.FB2 -> fb2ToXhtmlBody(rawText)
            BookFormat.HTML -> htmlToXhtmlBody(rawText)
            else -> return@withContext null
        }

        val tmpFile = File(dir, "$bookId.epub.tmp")
        val ok = runCatching {
            writeMinimalEpub(
                outFile = tmpFile,
                bookId = bookId,
                title = title,
                author = author ?: "Autor desconocido",
                bodyHtml = bodyHtml
            )
            true
        }.getOrDefault(false)

        if (!ok) {
            tmpFile.delete()
            return@withContext null
        }
        if (outFile.exists()) outFile.delete()
        tmpFile.renameTo(outFile)
        outFile
    }

    private fun readTextBounded(context: Context, uri: Uri, limitBytes: Int): String? {
        return context.contentResolver.openInputStream(uri)?.use { input ->
            val buf = ByteArray(8192)
            val out = java.io.ByteArrayOutputStream()
            var total = 0
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                val toWrite = minOf(read, limitBytes - total)
                if (toWrite > 0) {
                    out.write(buf, 0, toWrite)
                    total += toWrite
                }
                if (total >= limitBytes) break
            }
            out.toString(StandardCharsets.UTF_8.name())
        }
    }

    private fun parseFb2Meta(xml: String): SimpleMeta {
        var title: String? = null
        var firstName: String? = null
        var lastName: String? = null
        runCatching {
            val parser = Xml.newPullParser().apply {
                setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
                runCatching { setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false) }
                setInput(xml.reader())
            }
            var event = parser.eventType
            var inTitleInfo = false
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> when (parser.name) {
                        "title-info" -> inTitleInfo = true
                        "book-title" -> if (inTitleInfo && title == null) title = parser.nextText().trim()
                        "first-name" -> if (inTitleInfo && firstName == null) firstName = parser.nextText().trim()
                        "last-name" -> if (inTitleInfo && lastName == null) lastName = parser.nextText().trim()
                    }
                    XmlPullParser.END_TAG -> if (parser.name == "title-info") break
                }
                event = parser.next()
            }
        }
        val author = listOfNotNull(firstName, lastName).joinToString(" ").trim().takeIf { it.isNotBlank() }
        return SimpleMeta(title = title?.takeIf { it.isNotBlank() }, author = author)
    }

    private fun txtToXhtmlBody(raw: String): String {
        val sb = StringBuilder()
        val normalized = raw.replace("\r\n", "\n").replace('\r', '\n')
        normalized.split(Regex("\n{2,}")).forEach { para ->
            val clean = para.trim()
            if (clean.isNotEmpty()) {
                sb.append("<p>")
                sb.append(escapeXml(clean).replace("\n", "<br/>"))
                sb.append("</p>\n")
            }
        }
        if (sb.isEmpty()) sb.append("<p></p>")
        return sb.toString()
    }

    private fun fb2ToXhtmlBody(xml: String): String {
        val sb = StringBuilder()
        runCatching {
            val parser = Xml.newPullParser().apply {
                setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
                runCatching { setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false) }
                setInput(xml.reader())
            }
            var event = parser.eventType
            var inBody = false
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> when (parser.name) {
                        "body" -> inBody = true
                        "title" -> if (inBody) sb.append("<h2>")
                        "subtitle" -> if (inBody) sb.append("<h3>")
                        "p" -> if (inBody) sb.append("<p>")
                        "empty-line" -> if (inBody) sb.append("<br/>")
                    }
                    XmlPullParser.TEXT -> {
                        if (inBody) {
                            val t = parser.text
                            if (!t.isNullOrBlank()) sb.append(escapeXml(t))
                        }
                    }
                    XmlPullParser.END_TAG -> when (parser.name) {
                        "body" -> inBody = false
                        "title" -> if (inBody) sb.append("</h2>\n")
                        "subtitle" -> if (inBody) sb.append("</h3>\n")
                        "p" -> if (inBody) sb.append("</p>\n")
                    }
                }
                event = parser.next()
            }
        }
        if (sb.isEmpty()) return txtToXhtmlBody(xml.replace(Regex("<[^>]+>"), " "))
        return sb.toString()
    }

    private fun htmlToXhtmlBody(raw: String): String {
        val bodyMatch = Regex("<body[^>]*>(.*?)</body>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .find(raw)
        val content = (bodyMatch?.groupValues?.getOrNull(1) ?: raw)
            .replace(Regex("<script[^>]*>.*?</script>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), "")
            .replace(Regex("<style[^>]*>.*?</style>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), "")
        // Extraer párrafos de forma segura como XHTML válido
        val textBlocks = content
            .replace(Regex("</?(p|div|br|h[1-6]|li|tr|blockquote)[^>]*>", RegexOption.IGNORE_CASE), "\n\n")
            .replace(Regex("<[^>]+>"), "")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
        return txtToXhtmlBody(textBlocks)
    }

    private fun escapeXml(s: String): String = buildString(s.length) {
        for (ch in s) {
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                else -> append(ch)
            }
        }
    }

    private fun writeMinimalEpub(
        outFile: File,
        bookId: String,
        title: String,
        author: String,
        bodyHtml: String
    ) {
        val safeTitle = escapeXml(title)
        val safeAuthor = escapeXml(author)
        val safeId = escapeXml(bookId)

        ZipOutputStream(BufferedOutputStream(FileOutputStream(outFile))).use { zip ->
            // 1) mimetype sin compresión (requisito del estándar EPUB)
            val mimeBytes = "application/epub+zip".toByteArray(StandardCharsets.US_ASCII)
            val crc = CRC32().apply { update(mimeBytes) }
            val mimeEntry = ZipEntry("mimetype").apply {
                method = ZipEntry.STORED
                size = mimeBytes.size.toLong()
                compressedSize = mimeBytes.size.toLong()
                this.crc = crc.value
            }
            zip.putNextEntry(mimeEntry)
            zip.write(mimeBytes)
            zip.closeEntry()

            // 2) META-INF/container.xml
            writeEntry(
                zip,
                "META-INF/container.xml",
                """<?xml version="1.0" encoding="UTF-8"?>
<container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container">
  <rootfiles>
    <rootfile full-path="OEBPS/content.opf" media-type="application/oebps-package+xml"/>
  </rootfiles>
</container>"""
            )

            // 3) OEBPS/content.opf
            writeEntry(
                zip,
                "OEBPS/content.opf",
                """<?xml version="1.0" encoding="UTF-8"?>
<package xmlns="http://www.idpf.org/2007/opf" unique-identifier="bookid" version="3.0">
  <metadata xmlns:dc="http://purl.org/dc/elements/1.1/">
    <dc:identifier id="bookid">$safeId</dc:identifier>
    <dc:title>$safeTitle</dc:title>
    <dc:creator>$safeAuthor</dc:creator>
    <dc:language>es</dc:language>
    <meta property="dcterms:modified">2026-01-01T00:00:00Z</meta>
  </metadata>
  <manifest>
    <item id="nav" href="nav.xhtml" media-type="application/xhtml+xml" properties="nav"/>
    <item id="content" href="content.xhtml" media-type="application/xhtml+xml"/>
  </manifest>
  <spine>
    <itemref idref="content"/>
  </spine>
</package>"""
            )

            // 4) OEBPS/nav.xhtml
            writeEntry(
                zip,
                "OEBPS/nav.xhtml",
                """<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE html>
<html xmlns="http://www.w3.org/1999/xhtml" xmlns:epub="http://www.idpf.org/2007/ops">
<head><title>$safeTitle</title></head>
<body>
  <nav epub:type="toc">
    <ol><li><a href="content.xhtml">$safeTitle</a></li></ol>
  </nav>
</body>
</html>"""
            )

            // 5) OEBPS/content.xhtml
            writeEntry(
                zip,
                "OEBPS/content.xhtml",
                """<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE html>
<html xmlns="http://www.w3.org/1999/xhtml">
<head>
  <title>$safeTitle</title>
  <meta charset="UTF-8"/>
</head>
<body>
  <h1>$safeTitle</h1>
  $bodyHtml
</body>
</html>"""
            )
        }
    }

    private fun writeEntry(zip: ZipOutputStream, name: String, content: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(content.toByteArray(StandardCharsets.UTF_8))
        zip.closeEntry()
    }
}
