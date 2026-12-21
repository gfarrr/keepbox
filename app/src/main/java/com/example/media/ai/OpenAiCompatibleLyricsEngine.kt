package com.example.media.ai

import org.json.JSONArray
import org.json.JSONObject

/**
 * OpenAI-compatible /chat/completions, pola diadaptasi dari AutoResponder WA Far.
 * Provider Custom memakai engine yang sama dengan base URL + model bebas.
 */
object OpenAiCompatibleLyricsEngine : LyricsAiEngine {
    override suspend fun generate(
        config: LyricsAiConfig,
        apiKey: String,
        prompt: String
    ): LyricsAiResult = try {
        generateInternal(config, apiKey, prompt)
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: IllegalArgumentException) {
        // URL/header tidak valid dari isian pengguna: bukan crash.
        LyricsAiResult(error = LyricsAiError.BAD_CONFIG)
    } catch (e: Throwable) {
        LyricsAiResult(error = LyricsAiHttp.mapException(e))
    }

    private suspend fun generateInternal(
        config: LyricsAiConfig,
        apiKey: String,
        prompt: String
    ): LyricsAiResult {
        val model = config.effectiveModel
        val base = config.effectiveBaseUrl
        if (model.isBlank() || apiKey.isBlank() ||
            !(base.startsWith("https://") || base.startsWith("http://"))
        ) {
            return LyricsAiResult(error = LyricsAiError.BAD_CONFIG)
        }
        val url = if (base.endsWith("/chat/completions")) base else "$base/chat/completions"
        val body = JSONObject().apply {
            put("model", model)
            put("temperature", config.effectiveTemperature.toDouble())
            put("max_tokens", 8192)
            put("messages", JSONArray().put(JSONObject().apply {
                put("role", "user")
                put("content", prompt)
            }))
        }
        val request = okhttp3.Request.Builder()
            .url(url)
            .addHeader("Authorization", "Bearer ${apiKey.trim()}")
            .post(LyricsAiHttp.jsonBody(body.toString()))
            .build()
        return try {
            val (code, responseBody) = LyricsAiHttp.postJson(request)
            if (code !in 200..299) {
                LyricsAiResult(error = LyricsAiHttp.mapHttpError(code, responseBody), httpCode = code)
            } else {
                val text = parseText(responseBody)
                if (text.isNullOrBlank()) {
                    LyricsAiResult(error = LyricsAiError.BAD_RESPONSE, httpCode = code)
                } else LyricsAiResult(text = text, httpCode = code)
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Throwable) {
            LyricsAiResult(error = LyricsAiHttp.mapException(e))
        }
    }

    private fun parseText(body: String): String? = runCatching {
        val choices = JSONObject(body).optJSONArray("choices") ?: return null
        if (choices.length() == 0) return null
        val content = choices.getJSONObject(0).optJSONObject("message")?.opt("content")
        when (content) {
            is String -> content.trim().takeIf { it.isNotBlank() }
            is JSONArray -> buildString {
                for (i in 0 until content.length()) {
                    append(content.getJSONObject(i).optString("text", ""))
                }
            }.trim().takeIf { it.isNotBlank() }
            else -> null
        }
    }.getOrNull()
}
