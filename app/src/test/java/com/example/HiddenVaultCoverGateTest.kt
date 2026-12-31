package com.example

import com.example.ui.screens.HiddenVaultCoverGate
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HiddenVaultCoverGateTest {

    @Test
    fun memoryCacheHitBypassesGateEvenWhenPermitsExhausted() = runBlocking {
        val gate = HiddenVaultCoverGate(permits = 1, staggerMs = 5_000L)
        val first = async { gate.allow("1", hasMemoryCacheHit = false) {} }
        delay(50L) // izin satu-satunya sedang ditahan jeda gilir

        var allowed = false
        withTimeout(1_000L) {
            gate.allow("2", hasMemoryCacheHit = true) { allowed = true }
        }
        assertTrue(allowed)
        first.cancel()
    }

    @Test
    fun previouslyAllowedIdBypassesGateOnScrollBack() = runBlocking {
        val gate = HiddenVaultCoverGate(permits = 1, staggerMs = 0L)
        gate.allow("7", hasMemoryCacheHit = false) {}

        assertTrue(gate.isBypassed("7", hasMemoryCacheHit = false))
        assertFalse(gate.isBypassed("8", hasMemoryCacheHit = false))
    }

    @Test
    fun staggerReleasesPermitQuicklyAndAllowsCellBeforeDelayEnds() = runBlocking {
        val gate = HiddenVaultCoverGate(permits = 1, staggerMs = 40L)
        val order = mutableListOf<String>()

        val first = async {
            gate.allow("1", hasMemoryCacheHit = false) { order += "first-allowed" }
            order += "first-returned"
        }
        delay(10L)
        // Sel pertama sudah diizinkan memuat walau jeda gilir belum habis.
        assertEquals(listOf("first-allowed"), order)

        withTimeout(1_000L) {
            gate.allow("2", hasMemoryCacheHit = false) { order += "second-allowed" }
        }
        first.await()
        assertEquals(
            listOf("first-allowed", "first-returned", "second-allowed"),
            order
        )
    }
}
