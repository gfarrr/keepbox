package com.example.media.ai

import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Provider AI untuk terjemahan lirik. Custom = varian OpenAI-compatible. */
enum class LyricsAiProvider(val id: String, val defaultModel: String, val defaultBaseUrl: String) {
    GEMINI("gemini", "gemini-2.5-flash", "https://generativelanguage.googleapis.com"),
    OPENAI_COMPATIBLE("openai", "gpt-4o-mini", "https://api.openai.com/v1"),
    CUSTOM("custom", "", "");

    companion object {
        fun fromId(id: String): LyricsAiProvider =
            entries.firstOrNull { it.id == id } ?: GEMINI
    }
}

const val LYRICS_AI_CUSTOM_INSTRUCTION_MAX_CHARS = 500

/** Tampilan kunci API tersimpan sebelum mata ditekan. Bukan kunci asli. */
const val LYRICS_AI_MASKED_KEY = "••••••••••••"

/**
 * Hasil edit kolom kunci saat tampilan masih bertopeng: ketikan pengguna
 * sesudah topeng adalah kunci baru, topengnya sendiri tidak pernah
 * dianggap kunci (tidak boleh tersimpan/terkirim/log).
 */
fun lyricsAiKeyInputFromEdit(newValue: String): String =
    if (newValue == LYRICS_AI_MASKED_KEY) ""
    else newValue.removePrefix(LYRICS_AI_MASKED_KEY)

/**
 * Bersihkan instruksi tambahan pengguna sebelum masuk prompt: semua
 * whitespace (termasuk baris baru) diruntuhkan jadi satu spasi agar
 * instruksi tidak bisa menyisipkan baris bernomor palsu atau memecah
 * struktur prompt, karakter kontrol dibuang, panjang dibatasi.
 */
fun sanitizeLyricsAiCustomInstruction(raw: String): String =
    raw.filter { !it.isISOControl() || it.isWhitespace() }
        .replace(Regex("\\s+"), " ")
        .trim()
        .take(LYRICS_AI_CUSTOM_INSTRUCTION_MAX_CHARS)
        .trim()

data class LyricsAiConfig(
    val provider: LyricsAiProvider = LyricsAiProvider.GEMINI,
    val model: String = "",
    val baseUrl: String = "",
    val temperature: Float = 0.3f,
    val customInstruction: String = ""
) {
    val effectiveModel: String get() = model.trim().ifBlank { provider.defaultModel }
    // Base URL tersimpan hanya untuk OpenAI-compatible/Custom; Gemini selalu
    // endpoint resmi agar kunci tidak terkirim ke host provider lain.
    val effectiveBaseUrl: String
        get() = if (provider == LyricsAiProvider.GEMINI) provider.defaultBaseUrl
            else baseUrl.trim().trimEnd('/').ifBlank { provider.defaultBaseUrl }
    val effectiveTemperature: Float get() = temperature.coerceIn(0f, 2f)
    val effectiveCustomInstruction: String
        get() = sanitizeLyricsAiCustomInstruction(customInstruction)
}

enum class LyricsAiError {
    INVALID_KEY, QUOTA, RATE_LIMIT, TIMEOUT, NETWORK, REGION,
    BAD_CONFIG, BAD_RESPONSE, SERVER, UNKNOWN
}

data class LyricsAiResult(
    val text: String? = null,
    val error: LyricsAiError? = null,
    val httpCode: Int = 0
) {
    val isSuccess: Boolean get() = !text.isNullOrBlank() && error == null
}

interface LyricsAiEngine {
    suspend fun generate(config: LyricsAiConfig, apiKey: String, prompt: String): LyricsAiResult
}

internal object LyricsAiHttp {
    val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    /** Eksekusi cancellable; body error tidak pernah diteruskan ke pemanggil/log. */
    suspend fun postJson(request: Request): Pair<Int, String> =
        suspendCancellableCoroutine { cont ->
            val call = client.newCall(request)
            cont.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (cont.isActive) cont.resumeWithException(e)
                }
                override fun onResponse(call: Call, response: Response) {
                    response.use {
                        val body = runCatching { it.body?.string() }.getOrNull() ?: ""
                        if (cont.isActive) cont.resume(it.code to body)
                    }
                }
            })
        }

    fun jsonBody(json: String) = json.toRequestBody(jsonMediaType)

    fun mapHttpError(code: Int, body: String): LyricsAiError = when {
        code == 401 || code == 403 -> LyricsAiError.INVALID_KEY
        code == 429 -> LyricsAiError.QUOTA
        code == 408 || code == 504 -> LyricsAiError.TIMEOUT
        code == 400 && body.contains("API key", ignoreCase = true) -> LyricsAiError.INVALID_KEY
        code == 400 && (body.contains("location", ignoreCase = true) ||
            body.contains("region", ignoreCase = true) ||
            body.contains("not supported", ignoreCase = true)) -> LyricsAiError.REGION
        code in 500..599 -> LyricsAiError.SERVER
        code == 400 || code == 404 || code == 422 -> LyricsAiError.BAD_CONFIG
        else -> LyricsAiError.UNKNOWN
    }

    fun mapException(e: Throwable): LyricsAiError = when {
        e is java.net.SocketTimeoutException -> LyricsAiError.TIMEOUT
        e is IOException -> LyricsAiError.NETWORK
        else -> LyricsAiError.UNKNOWN
    }
}
