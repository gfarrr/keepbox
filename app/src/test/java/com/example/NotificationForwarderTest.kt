package com.example

import com.example.notification.NotificationForwarder
import com.example.security.BotConfigStatus
import com.example.security.VerifiedBotConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.4.1-beta.1: gerbang kirim, pacing, backoff, dan klasifikasi error
 * antrean notifikasi. Regresi yang dijaga: error transien (429/jaringan)
 * tidak boleh mengunci pengiriman sampai verifikasi manual.
 */
class NotificationForwarderTest {

    private fun config(
        status: BotConfigStatus = BotConfigStatus.BERHASIL,
        verifiedAt: Long = 1_700_000_000_000L,
        lastCheckOk: Boolean = true,
        chatId: Long = -1001234567890L
    ) = VerifiedBotConfig(
        token = "123456789:AAEtesttokenfortestonly0000000000",
        botId = 123456789L,
        botUsername = "notif_bot",
        botFirstName = "Notif",
        verifiedChatId = chatId,
        verifiedChatTitle = "Grup",
        verifiedUserId = 42L,
        verifiedAt = verifiedAt,
        lastCheckedAt = verifiedAt,
        lastCheckOk = lastCheckOk,
        lastErrorMessage = if (lastCheckOk) null else "Too Many Requests: retry after 38",
        verificationStatus = status.name
    )

    @Test
    fun dispatchReady_statusGagalAkibatErrorTransienTetapBolehKirim() {
        // Kondisi persis di perangkat: badge GAGAL + 429, tetapi tujuan
        // pernah terverifikasi. Drain tidak boleh menolak jalan.
        val poisoned = config(
            status = BotConfigStatus.GAGAL,
            lastCheckOk = false
        )
        assertFalse(poisoned.isReadyForDispatch)
        assertTrue(NotificationForwarder.isDispatchReady(poisoned))
    }

    @Test
    fun dispatchReady_belumPernahDiverifikasiTidakBolehKirim() {
        assertFalse(
            NotificationForwarder.isDispatchReady(
                config(status = BotConfigStatus.BELUM_DIVERIFIKASI, verifiedAt = 0L)
            )
        )
        assertFalse(NotificationForwarder.isDispatchReady(null))
        assertFalse(
            NotificationForwarder.isDispatchReady(config(chatId = 0L))
        )
    }

    @Test
    fun sendGap_grupLebihLambatDariChatPribadi() {
        assertEquals(3_100L, NotificationForwarder.sendGapMs(-1001234567890L))
        assertEquals(3_100L, NotificationForwarder.sendGapMs(-987654321L))
        assertEquals(1_100L, NotificationForwarder.sendGapMs(123456789L))
    }

    @Test
    fun backoff_digandakanDanDibatasi() {
        assertEquals(15_000L, NotificationForwarder.backoffMs(1))
        assertEquals(30_000L, NotificationForwarder.backoffMs(2))
        assertEquals(60_000L, NotificationForwarder.backoffMs(3))
        assertEquals(120_000L, NotificationForwarder.backoffMs(4))
        assertEquals(15L * 60 * 1000, NotificationForwarder.backoffMs(20))
    }

    @Test
    fun permanentConfigError_hanyaTokenDanTujuan() {
        assertTrue(NotificationForwarder.isPermanentConfigError(401, "Unauthorized"))
        assertTrue(NotificationForwarder.isPermanentConfigError(403, "Forbidden: bot was blocked"))
        assertTrue(
            NotificationForwarder.isPermanentConfigError(
                400, "Bad Request: chat not found"
            )
        )
        assertFalse(
            NotificationForwarder.isPermanentConfigError(
                429, "Too Many Requests: retry after 38"
            )
        )
        assertFalse(NotificationForwarder.isPermanentConfigError(500, "Internal Server Error"))
        assertFalse(NotificationForwarder.isPermanentConfigError(-1, "network timeout"))
        assertFalse(
            NotificationForwarder.isPermanentConfigError(
                400, "Bad Request: message text is empty"
            )
        )
    }
}
