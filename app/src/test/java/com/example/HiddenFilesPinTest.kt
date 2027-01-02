package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.network.BaseTelegramBotClient
import com.example.network.TelegramApiResult
import com.example.security.BotConfigStatus
import com.example.security.HiddenFilesPinManager
import com.example.security.SecureTokenStore
import com.example.security.VerifiedBotConfig
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * v1.9.5-beta.3: PIN opsional File Tersembunyi + OTP lupa PIN.
 * Yang dijaga: PIN benar/salah, lockout persisten bertingkat, OTP
 * sekali pakai dengan batas percobaan, kode baru membatalkan kode lama,
 * cooldown/batas kirim, bot belum siap tidak mengirim, dan PIN/kode
 * tidak pernah tersimpan plaintext di vault.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HiddenFilesPinTest {

    private class FakeBotClient : BaseTelegramBotClient() {
        var failSend = false
        var deleteDelayMs = 0L
        val sentTexts = mutableListOf<String>()
        val deletedMessageIds = mutableListOf<Long>()
        private var nextMessageId = 100L

        override suspend fun sendMessage(
            token: String,
            chatId: Long,
            text: String
        ): TelegramApiResult<Long> {
            if (failSend) {
                return TelegramApiResult.Error(0, -1, "offline", true)
            }
            sentTexts += text
            return TelegramApiResult.Success(nextMessageId++)
        }

        override suspend fun deleteMessage(
            token: String,
            chatId: Long,
            messageId: Long
        ): TelegramApiResult<Boolean> {
            if (deleteDelayMs > 0L) kotlinx.coroutines.delay(deleteDelayMs)
            deletedMessageIds += messageId
            return TelegramApiResult.Success(true)
        }

        fun lastCode(): String =
            Regex("""\d{6}""").find(sentTexts.last())!!.value
    }

    private fun readyConfig() = VerifiedBotConfig(
        token = "123456789:AAEfake-token-for-test-only-1234567890",
        botId = 123456789L,
        botUsername = "fakebot",
        botFirstName = "Fake",
        verifiedChatId = 555L,
        verifiedChatTitle = "Tujuan",
        verifiedUserId = 555L,
        verifiedAt = 1L,
        lastCheckedAt = 1L,
        lastCheckOk = true,
        verificationStatus = BotConfigStatus.BERHASIL.name
    )

    private fun manager(
        bot: FakeBotClient = FakeBotClient(),
        withBot: Boolean = true,
        clock: () -> Long = { System.currentTimeMillis() }
    ): Triple<HiddenFilesPinManager, SecureTokenStore, FakeBotClient> {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = SecureTokenStore(context)
        store.putVaultSlot("hidden_files_pin", "")
        if (withBot) store.saveBackupBotConfig(readyConfig())
        else store.clearBackupBotConfig()
        return Triple(HiddenFilesPinManager(store, bot, clock), store, bot)
    }

    @Test
    fun pinFormatAndLockoutCurve() {
        assertTrue(HiddenFilesPinManager.isValidPinFormat("1234"))
        assertTrue(HiddenFilesPinManager.isValidPinFormat("123456"))
        assertFalse(HiddenFilesPinManager.isValidPinFormat("123"))
        assertFalse(HiddenFilesPinManager.isValidPinFormat("1234567"))
        assertFalse(HiddenFilesPinManager.isValidPinFormat("12a4"))
        assertEquals(0L, HiddenFilesPinManager.lockoutDurationMs(4))
        assertEquals(30_000L, HiddenFilesPinManager.lockoutDurationMs(5))
        assertEquals(60_000L, HiddenFilesPinManager.lockoutDurationMs(6))
        assertEquals(30 * 60_000L, HiddenFilesPinManager.lockoutDurationMs(50))
    }

    @Test
    fun pinSetVerifyWrongLockoutAndDisable() = runBlocking {
        val (manager, store, _) = manager()
        assertFalse(manager.isPinEnabled())
        assertEquals(
            HiddenFilesPinManager.PinResult.NoPin,
            manager.verifyPin("1234")
        )
        manager.setPin("2468")
        assertTrue(manager.isPinEnabled())
        // PIN tidak plaintext di vault.
        val slot = store.getVaultSlot("hidden_files_pin")!!
        assertFalse(slot.contains("2468"))
        assertEquals(
            HiddenFilesPinManager.PinResult.Success,
            manager.verifyPin("2468")
        )
        repeat(4) {
            val wrong = manager.verifyPin("0000")
            assertTrue(wrong is HiddenFilesPinManager.PinResult.Wrong)
        }
        val locked = manager.verifyPin("0000")
        assertTrue(locked is HiddenFilesPinManager.PinResult.Locked)
        // PIN benar pun ditolak selama lockout.
        assertTrue(
            manager.verifyPin("2468") is HiddenFilesPinManager.PinResult.Locked
        )
        assertTrue(manager.lockoutRemainingMs() > 0L)
        manager.disablePin()
        assertFalse(manager.isPinEnabled())
        assertEquals(0L, manager.lockoutRemainingMs())
    }

    @Test
    fun otpSendVerifyOnceDeleteAndBurn() = runBlocking {
        val (manager, store, bot) = manager()
        manager.setPin("1357")
        assertEquals(
            HiddenFilesPinManager.OtpSendResult.Sent,
            manager.sendOtp()
        )
        val code = bot.lastCode()
        // Kode tidak plaintext di vault.
        assertFalse(store.getVaultSlot("hidden_files_pin")!!.contains(code))
        // Cooldown kirim ulang + sisa waktu untuk hitungan mundur UI.
        assertTrue(manager.otpRemainingMs() in 1L..HiddenFilesPinManager.OTP_TTL_MS)
        assertTrue(manager.otpResendRemainingMs() in 1L..60_000L)
        assertEquals(0L, manager.otpHourlyLimitRemainingMs())
        assertTrue(manager.sendOtp() is HiddenFilesPinManager.OtpSendResult.Cooldown)
        val wrongCode = if (code == "000000") "111111" else "000000"
        val wrong = manager.verifyOtp(wrongCode)
        assertTrue(wrong is HiddenFilesPinManager.OtpVerifyResult.Wrong)
        assertEquals(
            HiddenFilesPinManager.OtpVerifyResult.Success,
            manager.verifyOtp(code)
        )
        assertEquals(0L, manager.otpRemainingMs())
        // Sekali pakai + pesan kode dihapus dari chat.
        assertEquals(
            HiddenFilesPinManager.OtpVerifyResult.ExpiredOrNone,
            manager.verifyOtp(code)
        )
        // Penghapusan pesan kini fire-and-forget: tunggu sebentar.
        val deadline = System.currentTimeMillis() + 2_000L
        while (bot.deletedMessageIds.isEmpty() &&
            System.currentTimeMillis() < deadline
        ) {
            kotlinx.coroutines.delay(10L)
        }
        assertEquals(listOf(100L), bot.deletedMessageIds)
    }

    @Test
    fun otpVerifyDoesNotWaitForSlowDelete() = runBlocking {
        val (manager, _, bot) = manager()
        manager.setPin("1357")
        assertEquals(
            HiddenFilesPinManager.OtpSendResult.Sent,
            manager.sendOtp()
        )
        bot.deleteDelayMs = 5_000L
        val started = System.currentTimeMillis()
        assertEquals(
            HiddenFilesPinManager.OtpVerifyResult.Success,
            manager.verifyOtp(bot.lastCode())
        )
        // Verify kembali jauh sebelum hapus pesan (5 dtk) selesai.
        assertTrue(System.currentTimeMillis() - started < 2_500L)
        assertTrue(bot.deletedMessageIds.isEmpty())
    }

    @Test
    fun otpBurnsAfterFiveWrongAndBotNotReady() = runBlocking {
        val (manager, _, bot) = manager()
        manager.setPin("1357")
        assertEquals(HiddenFilesPinManager.OtpSendResult.Sent, manager.sendOtp())
        val code = bot.lastCode()
        val wrongCode = if (code == "000000") "111111" else "000000"
        repeat(4) {
            assertTrue(
                manager.verifyOtp(wrongCode)
                    is HiddenFilesPinManager.OtpVerifyResult.Wrong
            )
        }
        assertEquals(
            HiddenFilesPinManager.OtpVerifyResult.Burned,
            manager.verifyOtp(wrongCode)
        )
        assertEquals(
            HiddenFilesPinManager.OtpVerifyResult.ExpiredOrNone,
            manager.verifyOtp(code)
        )

        val (noBotManager, _, noBot) = manager(withBot = false)
        assertEquals(
            HiddenFilesPinManager.OtpSendResult.BotNotReady,
            noBotManager.sendOtp()
        )
        assertTrue(noBot.sentTexts.isEmpty())
    }

    @Test
    fun otpSecondCycleAndResendAfterWrong() = runBlocking {
        // Reproduksi laporan beta.4: lupa PIN pertama berhasil, siklus
        // kedua kode terkirim tetapi ditolak, kirim ulang tetap ditolak.
        var now = 1_700_000_000_000L
        val (manager, _, bot) = manager(clock = { now })
        manager.setPin("1357")
        assertEquals(HiddenFilesPinManager.OtpSendResult.Sent, manager.sendOtp())
        assertEquals(
            HiddenFilesPinManager.OtpVerifyResult.Success,
            manager.verifyOtp(bot.lastCode())
        )
        // Pengguna membuat PIN baru setelah reset pertama.
        manager.setPin("2468")
        now += 61_000L
        assertEquals(HiddenFilesPinManager.OtpSendResult.Sent, manager.sendOtp())
        val secondCode = bot.lastCode()
        val wrongCode = if (secondCode == "000000") "111111" else "000000"
        assertTrue(
            manager.verifyOtp(wrongCode)
                is HiddenFilesPinManager.OtpVerifyResult.Wrong
        )
        // Minta kode lagi: kode lama mati, kode baru harus diterima.
        now += 61_000L
        assertEquals(HiddenFilesPinManager.OtpSendResult.Sent, manager.sendOtp())
        val resentCode = bot.lastCode()
        if (resentCode != secondCode) {
            assertTrue(
                manager.verifyOtp(secondCode)
                    is HiddenFilesPinManager.OtpVerifyResult.Wrong
            )
        }
        assertEquals(
            HiddenFilesPinManager.OtpVerifyResult.Success,
            manager.verifyOtp(resentCode)
        )
        // Tiga kirim dalam sejam: UI menampilkan sisa batas per jam.
        assertTrue(manager.otpHourlyLimitRemainingMs() > 0L)
        // Kode baru yang masih aktif terdeteksi untuk mempertahankan
        // layar pemulihan; lewat 10 menit tidak lagi aktif.
        now += 60 * 60_000L
        assertEquals(HiddenFilesPinManager.OtpSendResult.Sent, manager.sendOtp())
        assertTrue(manager.otpRemainingMs() > 0L)
        now += HiddenFilesPinManager.OTP_TTL_MS + 1L
        assertEquals(0L, manager.otpRemainingMs())
    }

    @Test
    fun otpNetworkFailureLeavesNoActiveCode() = runBlocking {
        val bot = FakeBotClient().apply { failSend = true }
        val (manager, _, _) = manager(bot)
        manager.setPin("1357")
        assertEquals(
            HiddenFilesPinManager.OtpSendResult.NetworkFailed,
            manager.sendOtp()
        )
        assertEquals(
            HiddenFilesPinManager.OtpVerifyResult.ExpiredOrNone,
            manager.verifyOtp("123456")
        )
    }

    @Test
    fun pinLengthMetadataForBoxes() = runBlocking {
        val (manager, _, _) = manager()
        assertNull(manager.pinLength())
        manager.setPin("135790")
        assertEquals(6, manager.pinLength())
        manager.setPin("1357")
        assertEquals(4, manager.pinLength())
        // Siklus kedua: salah lalu benar tetap membuka dan panjang utuh.
        assertTrue(manager.verifyPin("9999") is HiddenFilesPinManager.PinResult.Wrong)
        assertEquals(
            HiddenFilesPinManager.PinResult.Success,
            manager.verifyPin("1357")
        )
        assertEquals(4, manager.pinLength())
        manager.disablePin()
        assertNull(manager.pinLength())
    }

    @Test
    fun legacyPinLearnsLengthOnFirstVerify() = runBlocking {
        val (manager, store, _) = manager()
        manager.setPin("13579")
        // PIN lama: metadata panjang belum ada di vault.
        val slot = org.json.JSONObject(store.getVaultSlot("hidden_files_pin")!!)
        slot.remove("pinLength")
        store.putVaultSlot("hidden_files_pin", slot.toString())
        assertNull(manager.pinLength())
        assertEquals(
            HiddenFilesPinManager.PinResult.Success,
            manager.verifyPin("13579")
        )
        assertEquals(5, manager.pinLength())
    }
}
