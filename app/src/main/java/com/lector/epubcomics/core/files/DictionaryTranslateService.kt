package com.lector.epubcomics.core.files

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class DictionaryResult(
    val word: String,
    val phonetic: String? = null,
    val meanings: List<String> = emptyList(),
    val source: String = ""
)

object DictionaryTranslateService {
    private const val MAX_RESPONSE_BYTES = 512 * 1024

    suspend fun define(rawText: String): DictionaryResult? = withContext(Dispatchers.IO) {
        val word = rawText.trim()
            .split(Regex("\\s+"))
            .firstOrNull()
            ?.trim { !it.isLetterOrDigit() && it != '-' }
            ?.lowercase()
            .orEmpty()
        if (word.isBlank()) return@withContext null

        val encoded = URLEncoder.encode(word, "UTF-8")

        // 1) Intentar Wiktionary ES (extracto limpio) y Free Dictionary API EN
        val esWikt = fetchWiktionaryExtract(encoded, "es")
        if (esWikt != null && esWikt.meanings.isNotEmpty()) return@withContext esWikt

        val enDict = fetchFreeDictionaryEn(encoded)
        if (enDict != null && enDict.meanings.isNotEmpty()) return@withContext enDict

        val enWikt = fetchWiktionaryExtract(encoded, "en")
        if (enWikt != null && enWikt.meanings.isNotEmpty()) return@withContext enWikt

        null
    }

    suspend fun translate(text: String, fromLang: String, toLang: String): String? = withContext(Dispatchers.IO) {
        val cleaned = text.trim().take(450)
        if (cleaned.isBlank()) return@withContext null
        val encoded = URLEncoder.encode(cleaned, "UTF-8")
        val langPair = URLEncoder.encode("$fromLang|$toLang", "UTF-8")
        val json = httpGet("https://api.mymemory.translated.net/get?q=$encoded&langpair=$langPair")
            ?: return@withContext null
        runCatching {
            val root = JSONObject(json)
            val translated = root.optJSONObject("responseData")?.optString("translatedText")?.trim()
            translated?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    private fun fetchFreeDictionaryEn(encodedWord: String): DictionaryResult? {
        val json = httpGet("https://api.dictionaryapi.dev/api/v2/entries/en/$encodedWord")
            ?: return null
        return runCatching {
            val arr = JSONArray(json)
            if (arr.length() == 0) return null
            val first = arr.getJSONObject(0)
            val word = first.optString("word", encodedWord)
            val phonetic = first.optString("phonetic").takeIf { it.isNotBlank() }
            val meanings = mutableListOf<String>()
            val meaningsArr = first.optJSONArray("meanings")
            if (meaningsArr != null) {
                for (i in 0 until meaningsArr.length().coerceAtMost(3)) {
                    val m = meaningsArr.getJSONObject(i)
                    val pos = m.optString("partOfSpeech")
                    val defs = m.optJSONArray("definitions")
                    if (defs != null) {
                        for (j in 0 until defs.length().coerceAtMost(2)) {
                            val def = defs.getJSONObject(j).optString("definition").trim()
                            if (def.isNotBlank()) {
                                meanings += if (pos.isNotBlank()) "($pos) $def" else def
                            }
                        }
                    }
                }
            }
            DictionaryResult(word = word, phonetic = phonetic, meanings = meanings, source = "Dictionary API (EN)")
        }.getOrNull()
    }

    private fun fetchWiktionaryExtract(encodedWord: String, lang: String): DictionaryResult? {
        val url = "https://$lang.wiktionary.org/w/api.php?action=query&titles=$encodedWord&prop=extracts&explaintext=1&exchars=700&format=json&redirects=1"
        val json = httpGet(url) ?: return null
        return runCatching {
            val root = JSONObject(json)
            val pages = root.optJSONObject("query")?.optJSONObject("pages") ?: return null
            val keys = pages.keys()
            if (!keys.hasNext()) return null
            val page = pages.getJSONObject(keys.next())
            if (page.has("missing")) return null
            val title = page.optString("title", encodedWord)
            val extract = page.optString("extract").trim()
            if (extract.isBlank()) return null
            val lines = extract.lines()
                .map { it.trim() }
                .filter { it.isNotBlank() && !it.startsWith("==") }
                .take(5)
            if (lines.isEmpty()) return null
            DictionaryResult(
                word = title,
                meanings = lines,
                source = "Wikcionario (${lang.uppercase()})"
            )
        }.getOrNull()
    }

    private fun httpGet(urlStr: String): String? {
        return runCatching {
            val url = URL(urlStr)
            if (url.protocol != "https") return null
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 6_000
                readTimeout = 6_000
                setRequestProperty("User-Agent", "lunaReader/0.1.0 (Android)")
            }
            try {
                if (conn.responseCode !in 200..299) return null
                conn.inputStream.use { input ->
                    val buffer = ByteArray(8192)
                    val out = java.io.ByteArrayOutputStream()
                    var total = 0
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        total += read
                        if (total > MAX_RESPONSE_BYTES) break
                        out.write(buffer, 0, read)
                    }
                    out.toString("UTF-8")
                }
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }
}
