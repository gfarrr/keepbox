package com.example

import com.example.widget.KeepboxWidgetState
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
    fun `judul kosong berarti belum ada lagu`() {
        assertFalse(KeepboxWidgetState(songTitle = "  ").hasSong)
        assertFalse(KeepboxWidgetState(songTitle = null).hasSong)
    }
}
