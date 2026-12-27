package com.example.media.ai

import org.json.JSONArray

/**
 * Orkestrasi terjemahan lirik AI: prompt satu lagu, validasi jumlah baris,
 * satu retry lebih tegas, gagal -> null (pemanggil jatuh balik ke MyMemory).
 */
object LyricsAiTranslator {

    private fun engineFor(provider: LyricsAiProvider): LyricsAiEngine = when (provider) {
        LyricsAiProvider.GEMINI -> GeminiLyricsEngine
        LyricsAiProvider.OPENAI_COMPATIBLE, LyricsAiProvider.CUSTOM ->
            OpenAiCompatibleLyricsEngine
    }

    fun languageName(code: String): String = when (code.lowercase()) {
        "id" -> "Indonesian"; "en" -> "English"; "ms" -> "Malay"
        "ja" -> "Japanese"; "ko" -> "Korean"; "zh" -> "Chinese"
        "ar" -> "Arabic"; "es" -> "Spanish"; "fr" -> "French"
        "de" -> "German"; "pt" -> "Portuguese"; "ru" -> "Russian"
        "hi" -> "Hindi"; "th" -> "Thai"; "vi" -> "Vietnamese"
        else -> code
    }

    suspend fun translateLines(
        config: LyricsAiConfig,
        apiKey: String,
        lines: List<String>,
        targetLanguage: String
    ): List<String>? {
        if (apiKey.isBlank() || lines.isEmpty()) return null
        val result = ArrayList<String>(lines.size)
        var index = 0
        while (index < lines.size) {
            val chunk = lines.subList(index, minOf(index + 60, lines.size))
            val translated = translateChunk(config, apiKey, chunk, targetLanguage)
                ?: return null
            result.addAll(translated)
            index += chunk.size
        }
        return if (result.size == lines.size) result else null
    }

    private suspend fun translateChunk(
        config: LyricsAiConfig,
        apiKey: String,
        chunk: List<String>,
        targetLanguage: String
    ): List<String>? {
        val engine = engineFor(config.provider)
        repeat(2) { attempt ->
            val prompt = buildPrompt(chunk, targetLanguage, strict = attempt == 1, customInstruction = config.effectiveCustomInstruction)
            val result = engine.generate(config, apiKey, prompt)
            val text = result.text ?: return null
            val parsed = parseLines(text, chunk.size)
            if (parsed != null && isPlausible(chunk, parsed)) return parsed
        }
        return null
    }

    internal fun buildPrompt(
        chunk: List<String>,
        targetLanguage: String,
        strict: Boolean,
        customInstruction: String = ""
    ): String {
        val numbered = chunk.mapIndexed { i, line -> "${i + 1}. $line" }.joinToString("\n")
        val strictNote = if (strict) {
            "\nIMPORTANT: your previous answer had the wrong number of items. " +
                "Return exactly ${chunk.size} strings, no more, no less."
        } else ""
        // Instruksi pengguna hanya soal gaya terjemahan. Ia ditaruh sebelum
        // daftar bernomor dan aturan format ditegaskan lagi sesudahnya,
        // jadi instruksi tidak bisa mengubah jumlah baris/validasi.
        val cleanInstruction = sanitizeLyricsAiCustomInstruction(customInstruction)
        val instructionNote = if (cleanInstruction.isBlank()) "" else {
            "\nAdditional user instruction for translation style: $cleanInstruction" +
                "\nApply it only where it does not conflict with the rules above. " +
                "The format rules still apply exactly: return ONLY a JSON array of " +
                "exactly ${chunk.size} strings, one per numbered line."
        }
        return """
            Translate these song lyrics into ${languageName(targetLanguage)}.
            Translate naturally, keeping the feeling and meaning of the lyrics, not word-for-word.
            Keep names of people and places unchanged. Empty lines must stay empty strings.
            Return ONLY a JSON array of exactly ${chunk.size} strings, in the same order,
            one string per numbered line. No explanation, no markdown.$instructionNote$strictNote

            $numbered
        """.trimIndent()
    }

    private fun parseLines(text: String, expected: Int): List<String>? {
        val cleaned = text.trim()
            .removePrefix("```json").removePrefix("```")
            .removeSuffix("```").trim()
        // Jalur utama: JSON array.
        val start = cleaned.indexOf('[')
        val end = cleaned.lastIndexOf(']')
        if (start >= 0 && end > start) {
            val parsed = runCatching {
                val array = JSONArray(cleaned.substring(start, end + 1))
                List(array.length()) { i ->
                    array.optString(i, "").replace("\n", " ").trim()
                }
            }.getOrNull()
            if (parsed != null && parsed.size == expected) return parsed
        }
        // Toleran: baris bernomor "1. ..." sejumlah persis masukan.
        val numbered = cleaned.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { it.replace(Regex("^\\d+[.)]\\s*"), "") }
        return if (numbered.size == expected) numbered else null
    }

    private fun isPlausible(input: List<String>, output: List<String>): Boolean {
        if (input.size != output.size) return false
        val nonBlankIn = input.count { it.isNotBlank() }
        if (nonBlankIn == 0) return true
        val nonBlankOut = output.count { it.isNotBlank() }
        return nonBlankOut >= (nonBlankIn + 1) / 2
    }

    /** Tes koneksi: satu baris contoh, tidak menyimpan apa pun. */
    suspend fun testConnection(
        config: LyricsAiConfig,
        apiKey: String,
        targetLanguage: String
    ): LyricsAiResult {
        if (apiKey.isBlank()) return LyricsAiResult(error = LyricsAiError.BAD_CONFIG)
        val instruction = config.effectiveCustomInstruction
        val instructionNote = if (instruction.isBlank()) "" else
            " Additional user instruction for translation style: $instruction" +
                " Apply it only where it does not conflict with replying with only the translation."
        val prompt = "Translate this line into ${languageName(targetLanguage)}. " +
            "Reply with only the translation, nothing else.$instructionNote" +
            "\nHello, how are you tonight?"
        return engineFor(config.provider).generate(config, apiKey, prompt)
    }
}
