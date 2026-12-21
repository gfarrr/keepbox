package com.example.media.ai

import org.json.JSONArray
import org.json.JSONObject

/** Gemini REST, pola diadaptasi dari AutoResponder WA Far (dirampingkan). */
object GeminiLyricsEngine : LyricsAiEngine {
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
        val model = config.effectiveModel.removePrefix("models/")
        if (model.isBlank() || apiKey.isBlank() ||
            !(config.effectiveBaseUrl.startsWith("https://") ||
                config.effectiveBaseUrl.startsWith("http://"))
        ) {
            return LyricsAiResult(error = LyricsAiError.BAD_CONFIG)
        }
        val base = config.effectiveBaseUrl
        val url = if (base.contains(":generateContent")) base
            else "$base/v1beta/models/$model:generateContent"
        val body = JSONObject().apply {
            put("contents", JSONArray().put(JSONObject().apply {
                put("role", "user")
                put("parts", JSONArray().put(JSONObject().put("text", prompt)))
            }))
            put("generationConfig", JSONObject().apply {
                put("temperature", config.effectiveTemperature.toDouble())
                put("maxOutputTokens", 8192)
            })
        }
        val request = okhttp3.Request.Builder()
            .url(url)
            .addHeader("x-goog-api-key", apiKey.trim())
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
        val candidates = JSONObject(body).optJSONArray("candidates") ?: return null
        if (candidates.length() == 0) return null
        val parts = candidates.getJSONObject(0)
            .optJSONObject("content")?.optJSONArray("parts") ?: return null
        buildString {
            for (i in 0 until parts.length()) {
                append(parts.getJSONObject(i).optString("text", ""))
            }
        }.trim().takeIf { it.isNotBlank() }
    }.getOrNull()
}
