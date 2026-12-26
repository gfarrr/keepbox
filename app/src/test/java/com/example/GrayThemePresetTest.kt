package com.example

import com.example.ui.theme.LiquidColorPreset
import org.junit.Assert.assertEquals
import org.junit.Test

class GrayThemePresetTest {
    @Test
    fun `abu preset resolves and default stays senja cyan`() {
        assertEquals(LiquidColorPreset.ABU, LiquidColorPreset.fromNameOrDefault("ABU"))
        assertEquals(LiquidColorPreset.ABU, LiquidColorPreset.fromNameOrDefault("abu"))
        assertEquals(LiquidColorPreset.SENJA_CYAN, LiquidColorPreset.fromNameOrDefault(null))
        assertEquals(LiquidColorPreset.SENJA_CYAN, LiquidColorPreset.fromNameOrDefault("tidak-ada"))
        assertEquals("Abu", LiquidColorPreset.ABU.displayName)
    }
}
