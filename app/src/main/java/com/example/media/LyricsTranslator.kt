package com.example.media

import android.content.Context
import com.example.data.prefs.AppPreferencesRepository
import com.example.media.ai.LyricsAiConfig
import com.example.media.ai.LyricsAiProvider
import com.example.media.ai.LyricsAiTranslator
import com.example.security.SecureTokenStore
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Fasad terjemahan lirik: cache -> AI (bila dipilih pengguna + kunci ada)
 * -> MyMemory (gratis tanpa kunci, bawaan). Hasil hanya di cacheDir,
 * dibatasi ukuran, tidak permanen di database. Kunci cache membedakan
 * sumber/provider/model/bucket temperatur agar hasil tidak tertukar.
 */
object LyricsTranslator {
    private const val MAX_CACHE_BYTES = 2L * 1024 * 1024

    /** Sumber hasil terjemahan yang benar-benar tampil (jujur soal fallback). */
    enum class Source { AI, MYMEMORY, MYMEMORY_AI_FAILED, MYMEMORY_AI_NO_KEY }

    data class Result(val lines: List<String>, val source: Source)

    /**
     * Generasi invalidasi terjemahan di memori player. Naik setiap cache
     * terjemahan dihapus; player mengamatinya dan membuang hasil lama
     * tanpa perlu ganti lagu.
     */
    private val _invalidationGeneration = kotlinx.coroutines.flow.MutableStateFlow(0L)
    val invalidationGeneration: kotlinx.coroutines.flow.StateFlow<Long> =
        _invalidationGeneration

    fun invalidateInMemoryTranslations() {
        _invalidationGeneration.value += 1L
    }

    /**
     * Kunci setelan terjemahan untuk invalidasi player: berubah bila
     * sumber/provider/model/base URL/temperatur/instruksi/bahasa berubah.
     */
    internal fun translationSettingsKey(
        source: String,
        provider: String,
        model: String,
        baseUrl: String,
        temperature: Float,
        customInstruction: String,
        targetLanguage: String
    ): String = listOf(
        source, provider, model, baseUrl, temperature.toString(),
        customInstruction, targetLanguage
    ).joinToString("|")

    const val CACHE_DIR_NAME = "lyrics_translation"

    fun cacheDir(context: Context): File = File(context.cacheDir, CACHE_DIR_NAME)

    /** Ukuran cache terjemahan lirik tersimpan (AI + MyMemory). */
    fun cacheSizeBytes(context: Context): Long = directorySizeBytes(cacheDir(context))

    /** Hapus cache terjemahan saja (sampul tidak disentuh). */
    fun clearCache(context: Context): Pair<Int, Long> {
        val result = clearDirectory(cacheDir(context))
        invalidateInMemoryTranslations()
        return result
    }

    internal fun directorySizeBytes(dir: File): Long =
        if (!dir.exists()) 0L
        else runCatching { dir.walkTopDown().filter { it.isFile }.sumOf { it.length() } }
            .getOrDefault(0L)

    internal fun clearDirectory(dir: File): Pair<Int, Long> {
        if (!dir.exists()) return 0 to 0L
        var count = 0
        var bytes = 0L
        runCatching {
            dir.walkTopDown().filter { it.isFile }.forEach { count++; bytes += it.length() }
            dir.deleteRecursively()
            dir.mkdirs()
        }
        return count to bytes
    }

    suspend fun translateLines(context: Context, lines: List<String>, targetLanguage: String = "id"): List<String>? =
        translateLinesDetailed(context, lines, targetLanguage)?.lines

    suspend fun translateLinesDetailed(
        context: Context,
        lines: List<String>,
        targetLanguage: String = "id"
    ): Result? =
        withContext(Dispatchers.IO) {
            val clean = lines.map { it.trim() }
            if (clean.all { it.isBlank() }) return@withContext null
            val cacheDir = cacheDir(context).apply { mkdirs() }

            val settings = try {
                AppPreferencesRepository(context.applicationContext).getSnapshot()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Throwable) {
                null
            }
            var fallbackSource = Source.MYMEMORY
            if (settings?.lyricsTranslationSource == "ai") {
                fallbackSource = Source.MYMEMORY_AI_NO_KEY
                val apiKey = runCatching {
                    SecureTokenStore(context.applicationContext)
                        .getLyricsAiApiKey(settings.lyricsAiProvider)
                }.getOrNull()
                if (!apiKey.isNullOrBlank()) {
                    val provider = LyricsAiProvider.fromId(settings.lyricsAiProvider)
                    val config = LyricsAiConfig(
                        provider = provider,
                        model = settings.lyricsAiModel,
                        baseUrl = settings.lyricsAiBaseUrl,
                        temperature = settings.lyricsAiTemperature,
                        customInstruction = settings.lyricsAiCustomInstruction
                    )
                    val tempBucket = when {
                        config.effectiveTemperature <= 0.5f -> "rendah"
                        config.effectiveTemperature <= 1.0f -> "sedang"
                        else -> "tinggi"
                    }
                    val aiCacheFile = File(
                        cacheDir,
                        cacheKey(
                            aiCacheKeyMaterial(
                                providerId = provider.id,
                                baseUrl = config.effectiveBaseUrl,
                                model = config.effectiveModel,
                                tempBucket = tempBucket,
                                customInstruction = config.effectiveCustomInstruction,
                                targetLanguage = targetLanguage,
                                lines = clean
                            )
                        ) + ".txt"
                    )
                    readCache(aiCacheFile, clean.size)?.let {
                        return@withContext Result(it, Source.AI)
                    }
                    val aiResult = try {
                        LyricsAiTranslator.translateLines(config, apiKey, clean, targetLanguage)
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (_: Throwable) {
                        null
                    }
                    if (aiResult != null && aiResult.size == clean.size) {
                        writeCache(cacheDir, aiCacheFile, aiResult)
                        return@withContext Result(aiResult, Source.AI)
                    }
                    // AI gagal: jatuh balik ke MyMemory, tapi sumbernya
                    // dilaporkan jujur ke player (tidak lagi diam-diam).
                    fallbackSource = Source.MYMEMORY_AI_FAILED
                }
            }

            val cacheFile = File(
                cacheDir,
                // Kunci lama dipertahankan agar cache MyMemory lama tetap terbaca.
                cacheKey("$targetLanguage\n" + clean.joinToString("\n")) + ".txt"
            )
            readCache(cacheFile, clean.size)?.let {
                return@withContext Result(it, fallbackSource)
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
            writeCache(cacheDir, cacheFile, result)
            Result(result, fallbackSource)
        }

    /**
     * Bahan kunci cache AI. Instruksi tambahan ikut membedakan hasil;
     * instruksi kosong mempertahankan format kunci lama agar cache yang
     * sudah ada tetap terbaca.
     */
    internal fun aiCacheKeyMaterial(
        providerId: String,
        baseUrl: String,
        model: String,
        tempBucket: String,
        customInstruction: String,
        targetLanguage: String,
        lines: List<String>
    ): String {
        val instructionSegment =
            if (customInstruction.isBlank()) "" else "instr:$customInstruction|"
        return "ai|$providerId|$baseUrl|$model|$tempBucket|" +
            instructionSegment + "$targetLanguage\n" + lines.joinToString("\n")
    }

    private fun cacheKey(raw: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(raw.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    private fun readCache(cacheFile: File, expectedCount: Int): List<String>? {
        if (!cacheFile.exists()) return null
        return runCatching {
            val raw = cacheFile.readText()
            val sep = raw.indexOf('\n')
            val count = raw.substring(0, sep).toIntOrNull()
            val bodyLines = raw.substring(sep + 1).split("\n")
            if (count == expectedCount && bodyLines.size >= count) bodyLines.take(count) else null
        }.getOrNull()
    }

    private fun writeCache(cacheDir: File, cacheFile: File, result: List<String>) {
        runCatching {
            cacheFile.writeText(result.size.toString() + "\n" + result.joinToString("\n"))
            pruneCache(cacheDir)
        }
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
