package com.example

import com.example.ui.screens.HiddenVaultTab
import com.example.ui.screens.hiddenVaultTabOf
import org.junit.Assert.assertEquals
import org.junit.Test

class HiddenVaultTabsTest {

    @Test
    fun `hidden vault tabs classify photo video music file`() {
        assertEquals(HiddenVaultTab.PHOTO, hiddenVaultTabOf("PHOTO", "a.jpg", "image/jpeg"))
        assertEquals(HiddenVaultTab.VIDEO, hiddenVaultTabOf("VIDEO", "a.mp4", "video/mp4"))
        assertEquals(HiddenVaultTab.MUSIC, hiddenVaultTabOf("MUSIC", "a.flac", "audio/flac"))
        assertEquals(HiddenVaultTab.FILE, hiddenVaultTabOf("FILE", "a.pdf", "application/pdf"))
    }

    @Test
    fun `hidden vault tabs fall back to format family when category is file`() {
        // File media yang tersimpan sebagai FILE tetap masuk tab medianya,
        // sama seperti sel grid dan aturan pemutaran.
        assertEquals(HiddenVaultTab.PHOTO, hiddenVaultTabOf("FILE", "foto.png", null))
        assertEquals(HiddenVaultTab.VIDEO, hiddenVaultTabOf("FILE", "klip.mkv", null))
        assertEquals(HiddenVaultTab.MUSIC, hiddenVaultTabOf("FILE", "lagu.mp3", null))
        assertEquals(HiddenVaultTab.FILE, hiddenVaultTabOf("FILE", "arsip.zip", null))
    }
}
