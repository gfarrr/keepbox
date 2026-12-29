package com.example

import com.example.widget.KeepboxWidgetState
import com.example.widget.widgetContrastWithWhite
import com.example.ui.theme.widgetThemePalette
import com.example.widget.widgetLuminance
import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KeepboxWidgetTest {

    @Test
    fun `status dan ringkasan bahasa Indonesia`() {
        val state = KeepboxWidgetState(
            standby = true,
            completedCount = 1240,
            totalBytes = 12L * 1024L * 1024L * 1024L
        )
        assertEquals("Siaga", state.statusText)
        assertTrue(state.summaryText.startsWith("1.240 file aman"))
        assertTrue(state.summaryText.contains("GB"))
        assertFalse(state.hasSong)
    }

    @Test
    fun `jeda dan bahasa Inggris`() {
        val state = KeepboxWidgetState(
            standby = false,
            completedCount = 3,
            totalBytes = 2048L,
            songTitle = "Lagu",
            english = true
        )
        assertEquals("Paused", state.statusText)
        assertTrue(state.summaryText.startsWith("3 files safe"))
        assertTrue(state.hasSong)
    }

    @Test
    fun `widget 2x2 jumlah dan ukuran terpisah`() {
        val state = KeepboxWidgetState(
            completedCount = 1240,
            totalBytes = 12L * 1024L * 1024L * 1024L
        )
        assertEquals("1.240 file aman", state.countText)
        assertTrue(state.sizeText.contains("GB"))
        assertEquals("${'$'}{state.countText} • ${'$'}{state.sizeText}", state.summaryText)
    }

    @Test
    fun `warna adaptif sampul terang tetap kontras untuk teks putih`() {
        // Sampul kuning terang + putih: latar efektif harus cukup gelap.
        val state = KeepboxWidgetState(
            songTitle = "Lagu",
            coverTopArgb = 0xFFFFEB3B.toInt(),
            coverBottomArgb = 0xFFFFFFFF.toInt(),
            coverAccentArgb = 0xFF212121.toInt(),
            adaptiveColor = true
        )
        assertTrue(widgetContrastWithWhite(state.effectiveBgTopArgb) >= 4.5)
        assertTrue(widgetContrastWithWhite(state.effectiveBgBottomArgb) >= 4.5)
        // Aksen gelap diterangkan sampai terbaca di latar gelap.
        assertTrue(widgetLuminance(state.effectiveAccentArgb) >= 0.30)
    }

    @Test
    fun `widget 2x2 mengikuti tema app dan teks tetap kontras`() {
        val abu = widgetThemePalette("ABU")
        val senja = widgetThemePalette("SENJA_CYAN")
        assertTrue(abu.bgTop != senja.bgTop || abu.accentCyan != senja.accentCyan)
        // Nama tak dikenal jatuh ke Senja Cyan.
        assertEquals(senja.bgTop, widgetThemePalette("tidak-ada").bgTop)
        val state = KeepboxWidgetState(
            themeName = "ABU",
            themeTopArgb = abu.bgTop.toArgb(),
            themeBottomArgb = abu.glassSurfaceElevated.toArgb(),
            themeAccentArgb = abu.accentCyan.toArgb()
        )
        assertTrue(widgetContrastWithWhite(state.effectiveThemeTopArgb) >= 4.5)
        assertTrue(widgetContrastWithWhite(state.effectiveThemeBottomArgb) >= 4.5)
        assertTrue(widgetLuminance(state.effectiveThemeAccentArgb) >= 0.30)
        // Ganti tema = state beda, widget ikut render ulang.
        assertTrue(state != state.copy(themeName = "AURORA"))
    }

    @Test
    fun `widget 4x2 tanpa musik mengikuti tema app`() {
        val abu = widgetThemePalette("ABU")
        val noSong = KeepboxWidgetState(
            songTitle = null,
            adaptiveColor = false,
            themeName = "ABU",
            themeTopArgb = abu.bgTop.toArgb(),
            themeBottomArgb = abu.glassSurfaceElevated.toArgb(),
            themeAccentArgb = abu.accentCyan.toArgb()
        )
        assertEquals(noSong.effectiveThemeTopArgb, noSong.musicWidgetTopArgb)
        assertEquals(noSong.effectiveThemeBottomArgb, noSong.musicWidgetBottomArgb)
        assertEquals(noSong.effectiveThemeAccentArgb, noSong.musicWidgetAccentArgb)
        assertTrue(widgetContrastWithWhite(noSong.musicWidgetTopArgb) >= 4.5)
        // Lagu ada tapi palet bukan dari sampul: tetap tema app.
        val noCover = noSong.copy(songTitle = "Lagu", adaptiveColor = false)
        assertEquals(noCover.effectiveThemeTopArgb, noCover.musicWidgetTopArgb)
        // Sampul asli aktif: warna sampul yang menang.
        val withCover = noSong.copy(
            songTitle = "Lagu",
            adaptiveColor = true,
            coverTopArgb = 0xFFFF0000.toInt(),
            coverBottomArgb = 0xFF880000.toInt(),
            coverAccentArgb = 0xFFFF6666.toInt()
        )
        assertEquals(withCover.effectiveBgTopArgb, withCover.musicWidgetTopArgb)
        assertEquals(withCover.effectiveAccentArgb, withCover.musicWidgetAccentArgb)
    }

    @Test
    fun `judul kosong berarti belum ada lagu`() {
        assertFalse(KeepboxWidgetState(songTitle = "  ").hasSong)
        assertFalse(KeepboxWidgetState(songTitle = null).hasSong)
    }
}
