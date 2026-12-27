package com.example

import com.example.media.LyricsTranslator
import com.example.media.ai.LYRICS_AI_MASKED_KEY
import com.example.media.ai.lyricsAiKeyInputFromEdit
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class MusicCacheAndMaskedKeyTest {
    @Test
    fun `music cache size and clear only touch given directory`() {
        val root = Files.createTempDirectory("keepbox-music-cache").toFile()
        try {
            val cache = File(root, "lyrics_translation").apply { mkdirs() }
            File(cache, "a.txt").writeText("12345")
            File(File(cache, "sub").apply { mkdirs() }, "b.txt").writeText("123")
            val keep = File(root, "song.mp3").apply { writeText("lagu") }

            assertEquals(8L, LyricsTranslator.directorySizeBytes(cache))
            val (count, bytes) = LyricsTranslator.clearDirectory(cache)
            assertEquals(2, count)
            assertEquals(8L, bytes)
            assertEquals(0L, LyricsTranslator.directorySizeBytes(cache))
            assertEquals("lagu", keep.readText())
            assertEquals(0 to 0L, LyricsTranslator.clearDirectory(File(root, "tidak-ada")))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `split caches clear independently`() {
        val root = Files.createTempDirectory("keepbox-split-cache").toFile()
        try {
            val translations = File(root, "lyrics_translation").apply { mkdirs() }
            val covers = File(root, "collection_covers").apply { mkdirs() }
            File(translations, "t.txt").writeText("12345")
            File(covers, "cover.jpg").writeText("1234567")
            // Hapus terjemahan: sampul/thumbnail tetap utuh.
            LyricsTranslator.clearDirectory(translations)
            assertEquals(0L, LyricsTranslator.directorySizeBytes(translations))
            assertEquals(7L, LyricsTranslator.directorySizeBytes(covers))
            // Hapus sampul: tidak menyentuh folder lain.
            File(translations, "t2.txt").writeText("abc")
            LyricsTranslator.clearDirectory(covers)
            assertEquals(0L, LyricsTranslator.directorySizeBytes(covers))
            assertEquals(3L, LyricsTranslator.directorySizeBytes(translations))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `translation settings key changes with instruction and source`() {
        val base = LyricsTranslator.translationSettingsKey(
            "ai", "gemini", "", "", 0.3f, "", "id"
        )
        assertEquals(base, LyricsTranslator.translationSettingsKey(
            "ai", "gemini", "", "", 0.3f, "", "id"
        ))
        org.junit.Assert.assertNotEquals(base, LyricsTranslator.translationSettingsKey(
            "ai", "gemini", "", "", 0.3f, "puitis", "id"
        ))
        org.junit.Assert.assertNotEquals(base, LyricsTranslator.translationSettingsKey(
            "mymemory", "gemini", "", "", 0.3f, "", "id"
        ))
        val before = LyricsTranslator.invalidationGeneration.value
        LyricsTranslator.invalidateInMemoryTranslations()
        assertEquals(before + 1L, LyricsTranslator.invalidationGeneration.value)
    }

    @Test
    fun `masked api key is never treated as a real key`() {
        assertEquals("", lyricsAiKeyInputFromEdit(LYRICS_AI_MASKED_KEY))
        assertEquals("x", lyricsAiKeyInputFromEdit(LYRICS_AI_MASKED_KEY + "x"))
        assertEquals("kunci-baru", lyricsAiKeyInputFromEdit("kunci-baru"))
        assertFalse(LYRICS_AI_MASKED_KEY.any { it.isLetterOrDigit() })
    }
}
