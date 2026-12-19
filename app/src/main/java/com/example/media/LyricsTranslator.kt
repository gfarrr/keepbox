package com.example.media

import android.content.Context
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Terjemahan lirik dari internet (MyMemory, gratis tanpa kunci).
 * Hasil hanya disimpan di cacheDir (bisa dibersihkan sistem/pengguna),
 * dibatasi ukuran, tidak permanen di database.
 */
object LyricsTranslator {
    private const val MAX_CACHE_BYTES = 2L * 1024 * 1024

    suspend fun translateLines(context: Context, lines: List<String>, targetLanguage: String = "id"): List<String>? =
        withContext(Dispatchers.IO) {
            val clean = lines.map { it.trim() }
            if (clean.all { it.isBlank() }) return@withContext null
            val cacheDir = File(context.cacheDir, "lyrics_translation").apply { mkdirs() }
            val key = MessageDigest.getInstance("SHA-256")
                .digest((targetLanguage + "\n" + clean.joinToString("\n")).toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
            val cacheFile = File(cacheDir, "$key.txt")
            if (cacheFile.exists()) {
                val cached = runCatching {
                    val raw = cacheFile.readText()
                    val sep = raw.indexOf('\n')
                    val count = raw.substring(0, sep).toIntOrNull()
                    val bodyLines = raw.substring(sep + 1).split("\n")
                    if (count == clean.size && bodyLines.size >= count) bodyLines.take(count) else null
                }.getOrNull()
                if (cached != null) return@withContext cached
            }
            val result = ArrayList<String>(clean.size)
            var index = 0
            while (index < clean.size) {
                // Gabung beberapa baris per permintaan (batas q ~500 karakter).
                val chunk = ArrayList<String>()
                var length = 0
                while (index < clean.size && length + clean[index].toByteArray(Charsets.UTF_8).size + 1 <= 450) {
                    chunk.add(clean[index]); length += clean[index].toByteArray(Charsets.UTF_8).size + 1; index++
                }
                if (chunk.isEmpty()) { // satu baris sangat panjang
                    chunk.add(clean[index].take(450)); index++
                }
                val translated = translateChunk(chunk, targetLanguage) ?: return@withContext null
                result.addAll(translated)
            }
            if (result.size != clean.size) return@withContext null
            runCatching {
                cacheFile.writeText(result.size.toString() + "\n" + result.joinToString("\n"))
                pruneCache(cacheDir)
            }
            result
        }

    private fun translateChunk(chunk: List<String>, targetLanguage: String): List<String>? {
        val query = URLEncoder.encode(chunk.joinToString("\n"), "UTF-8")
        val url = URL("https://api.mymemory.translated.net/get?q=$query&langpair=Autodetect|$targetLanguage")
        val connection = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 15_000
            setRequestProperty("User-Agent", "Keepbox")
        }
        return try {
            if (connection.responseCode !in 200..299) return null
            val body = connection.inputStream.bufferedReader().readText()
            val json = JSONObject(body)
            if (json.optInt("responseStatus", 200) != 200) return null
            if (json.optBoolean("quotaFinished", false)) return null
            val text = json.optJSONObject("responseData")
                ?.optString("translatedText")?.takeIf { it.isNotBlank() } ?: return null
            val parts = text.split("\n").map { it.trim() }
            when {
                parts.size == chunk.size -> parts
                chunk.size == 1 -> listOf(text.trim())
                else -> {
                    // Jumlah baris hasil tidak sama: terjemahkan satu-satu.
                    chunk.map { line ->
                        if (line.isBlank()) "" else translateChunk(listOf(line), targetLanguage)?.firstOrNull() ?: return null
                    }
                }
            }
        } catch (_: Exception) {
            null
        } finally {
            connection.disconnect()
        }
    }

    private fun pruneCache(dir: File) {
        val files = dir.listFiles()?.sortedBy { it.lastModified() } ?: return
        var total = files.sumOf { it.length() }
        for (file in files) {
            if (total <= MAX_CACHE_BYTES) break
            total -= file.length()
            file.delete()
        }
    }
}
