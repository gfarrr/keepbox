package com.example.security

import android.util.Base64
import com.example.network.BaseTelegramBotClient
import com.example.network.TelegramApiResult
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * PIN opsional File Tersembunyi + pemulihan lupa PIN lewat OTP Telegram.
 *
 * Keamanan:
 * - PIN tidak pernah disimpan plaintext: PBKDF2-HmacSHA256, salt acak
 *   16 byte per PIN, iterasi disimpan, banding constant-time. Seluruh
 *   state tinggal di slot vault terenkripsi SecureTokenStore.
 * - Percobaan PIN salah dihitung persisten dengan lockout bertingkat,
 *   jadi restart aplikasi tidak meresetnya.
 * - Kode OTP acak SecureRandom 6 digit, hanya hash-nya yang disimpan,
 *   berlaku 10 menit, sekali pakai, maksimal 5 percobaan, kode baru
 *   membatalkan kode lama, cooldown kirim ulang 60 detik, maksimal
 *   3 kirim per jam (persisten).
 * - OTP hanya dikirim lewat Backup Bot ke tujuan terverifikasi yang
 *   siap kirim (isReadyForDispatch). Kode yang gagal terkirim tidak
 *   pernah dianggap aktif. Setelah berhasil dipakai, pesan kode
 *   dihapus best-effort dari chat.
 * - PIN dan kode OTP tidak pernah masuk log, indeks JSON, atau snapshot.
 */
class HiddenFilesPinManager(
    private val tokenStore: SecureTokenStore,
    private val backupClient: BaseTelegramBotClient,
    private val clock: () -> Long = { System.currentTimeMillis() }
) {
    companion object {
        private const val VAULT_SLOT = "hidden_files_pin"
        const val PIN_ITERATIONS = 100_000
        private const val OTP_ITERATIONS = 20_000
        private const val SALT_BYTES = 16
        const val OTP_TTL_MS = 10 * 60_000L
        const val OTP_MAX_ATTEMPTS = 5
        const val OTP_RESEND_COOLDOWN_MS = 60_000L
        const val OTP_MAX_SENDS_PER_HOUR = 3
        const val LOCKOUT_THRESHOLD = 5

        /** Lockout bertingkat: 30 dtk, 1 mnt, 2 mnt, ... maks 30 mnt. */
        fun lockoutDurationMs(failCount: Int): Long {
            if (failCount < LOCKOUT_THRESHOLD) return 0L
            val steps = (failCount - LOCKOUT_THRESHOLD).coerceAtMost(6)
            return (30_000L shl steps).coerceAtMost(30 * 60_000L)
        }

        fun isValidPinFormat(pin: String): Boolean =
            pin.length in 4..6 && pin.all { it.isDigit() }

        internal fun pbkdf2(secret: String, salt: ByteArray, iterations: Int): ByteArray {
            val spec = PBEKeySpec(secret.toCharArray(), salt, iterations, 256)
            return try {
                SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(spec).encoded
            } finally {
                spec.clearPassword()
            }
        }

        internal fun constantTimeEquals(a: ByteArray, b: ByteArray): Boolean =
            MessageDigest.isEqual(a, b)
    }

    sealed class PinResult {
        object Success : PinResult()
        data class Wrong(val attemptsLeftBeforeLockout: Int) : PinResult()
        data class Locked(val remainingMs: Long) : PinResult()
        object NoPin : PinResult()
    }

    sealed class OtpSendResult {
        object Sent : OtpSendResult()
        object BotNotReady : OtpSendResult()
        data class Cooldown(val remainingMs: Long) : OtpSendResult()
        object HourlyLimit : OtpSendResult()
        object NetworkFailed : OtpSendResult()
    }

    sealed class OtpVerifyResult {
        object Success : OtpVerifyResult()
        data class Wrong(val attemptsLeft: Int) : OtpVerifyResult()
        object ExpiredOrNone : OtpVerifyResult()
        object Burned : OtpVerifyResult()
    }

    private val random = SecureRandom()

    private fun loadState(): JSONObject {
        val raw = tokenStore.getVaultSlot(VAULT_SLOT) ?: return JSONObject()
        return runCatching { JSONObject(raw) }.getOrDefault(JSONObject())
    }

    private fun saveState(state: JSONObject) {
        tokenStore.putVaultSlot(VAULT_SLOT, state.toString())
    }

    fun isPinEnabled(): Boolean = loadState().optString("pinHash").isNotBlank()

    /**
     * Panjang PIN (4-6) untuk jumlah kotak di layar buka kunci, atau
     * null bila PIN dibuat sebelum metadata ini ada. Hanya angka
     * panjang, tinggal di slot vault terenkripsi yang sama dengan
     * hash; PIN-nya sendiri tidak pernah disimpan. PIN lama belajar
     * panjangnya sendiri saat pertama kali berhasil diverifikasi.
     */
    fun pinLength(): Int? =
        loadState().optInt("pinLength", 0).takeIf { it in 4..6 }

    /** Tujuan backup berupa grup/supergrup/channel (chat id negatif). */
    fun backupTargetIsGroup(): Boolean =
        (tokenStore.getBackupBotConfig()?.verifiedChatId ?: 0L) < 0L

    fun backupBotReady(): Boolean =
        tokenStore.getBackupBotConfig()?.isReadyForDispatch == true

    suspend fun setPin(pin: String) = withContext(Dispatchers.IO) {
        require(isValidPinFormat(pin))
        val salt = ByteArray(SALT_BYTES).also { random.nextBytes(it) }
        val hash = pbkdf2(pin, salt, PIN_ITERATIONS)
        val state = loadState()
        state.put("pinSalt", Base64.encodeToString(salt, Base64.NO_WRAP))
        state.put("pinHash", Base64.encodeToString(hash, Base64.NO_WRAP))
        state.put("pinIterations", PIN_ITERATIONS)
        state.put("pinLength", pin.length)
        state.put("failCount", 0)
        state.put("lockUntilWall", 0L)
        clearOtp(state)
        saveState(state)
    }

    suspend fun disablePin() = withContext(Dispatchers.IO) {
        val state = loadState()
        state.remove("pinSalt")
        state.remove("pinHash")
        state.remove("pinIterations")
        state.remove("pinLength")
        state.put("failCount", 0)
        state.put("lockUntilWall", 0L)
        clearOtp(state)
        saveState(state)
    }

    fun lockoutRemainingMs(nowWall: Long = System.currentTimeMillis()): Long {
        val until = loadState().optLong("lockUntilWall", 0L)
        return (until - nowWall).coerceAtLeast(0L)
    }

    /**
     * Sisa masa berlaku kode OTP aktif (0 = tidak ada/kedaluwarsa/hangus).
     * Dipakai UI untuk mempertahankan layar pemulihan saat pengguna
     * pindah ke Telegram membaca kode, tanpa membuka brankas.
     */
    fun otpRemainingMs(nowWall: Long = clock()): Long {
        val state = loadState()
        if (state.optString("otpHash").isBlank()) return 0L
        if (state.optInt("otpAttempts", 0) >= OTP_MAX_ATTEMPTS) return 0L
        return (state.optLong("otpExpiresWall", 0L) - nowWall).coerceAtLeast(0L)
    }

    /** Sisa jeda kirim ulang OTP untuk hitungan mundur UI (0 = boleh). */
    fun otpResendRemainingMs(nowWall: Long = clock()): Long {
        val lastSend = loadState().optLong("otpLastSendWall", 0L)
        if (lastSend <= 0L) return 0L
        return (OTP_RESEND_COOLDOWN_MS - (nowWall - lastSend)).coerceAtLeast(0L)
    }

    /** Sisa batas 3 kode/jam untuk UI (0 = belum kena batas). */
    fun otpHourlyLimitRemainingMs(nowWall: Long = clock()): Long {
        val sends = loadState().optJSONArray("otpSendWalls") ?: return 0L
        val recent = (0 until sends.length())
            .map { sends.optLong(it) }
            .filter { nowWall - it < 60 * 60_000L }
            .sorted()
        if (recent.size < OTP_MAX_SENDS_PER_HOUR) return 0L
        return (recent.first() + 60 * 60_000L - nowWall).coerceAtLeast(0L)
    }

    suspend fun verifyPin(pin: String): PinResult = withContext(Dispatchers.IO) {
        val state = loadState()
        val hashB64 = state.optString("pinHash")
        if (hashB64.isBlank()) return@withContext PinResult.NoPin
        val now = clock()
        val lockRemaining = state.optLong("lockUntilWall", 0L) - now
        if (lockRemaining > 0L) return@withContext PinResult.Locked(lockRemaining)
        val salt = runCatching {
            Base64.decode(state.optString("pinSalt"), Base64.NO_WRAP)
        }.getOrNull() ?: return@withContext PinResult.NoPin
        val expected = runCatching { Base64.decode(hashB64, Base64.NO_WRAP) }.getOrNull()
            ?: return@withContext PinResult.NoPin
        val iterations = state.optInt("pinIterations", PIN_ITERATIONS).coerceAtLeast(1)
        val actual = pbkdf2(pin, salt, iterations)
        if (constantTimeEquals(actual, expected)) {
            // PIN terbukti benar: catat panjangnya saja agar layar
            // berikutnya tahu jumlah kotak (PIN lama belum punya).
            state.put("pinLength", pin.length)
            state.put("failCount", 0)
            state.put("lockUntilWall", 0L)
            saveState(state)
            PinResult.Success
        } else {
            val fails = state.optInt("failCount", 0) + 1
            state.put("failCount", fails)
            val lockMs = lockoutDurationMs(fails)
            if (lockMs > 0L) {
                state.put("lockUntilWall", now + lockMs)
                saveState(state)
                PinResult.Locked(lockMs)
            } else {
                saveState(state)
                PinResult.Wrong(LOCKOUT_THRESHOLD - fails)
            }
        }
    }

    private fun clearOtp(state: JSONObject) {
        state.remove("otpSalt")
        state.remove("otpHash")
        state.remove("otpExpiresWall")
        state.remove("otpAttempts")
        state.remove("otpMessageId")
        state.remove("otpChatId")
    }

    suspend fun sendOtp(): OtpSendResult = withContext(Dispatchers.IO) {
        val config = tokenStore.getBackupBotConfig()
        if (config == null || !config.isReadyForDispatch) {
            return@withContext OtpSendResult.BotNotReady
        }
        val now = clock()
        val state = loadState()
        val lastSend = state.optLong("otpLastSendWall", 0L)
        val cooldownLeft = OTP_RESEND_COOLDOWN_MS - (now - lastSend)
        if (lastSend > 0L && cooldownLeft > 0L) {
            return@withContext OtpSendResult.Cooldown(cooldownLeft)
        }
        val sends = state.optJSONArray("otpSendWalls") ?: JSONArray()
        val recent = (0 until sends.length())
            .map { sends.optLong(it) }
            .filter { now - it < 60 * 60_000L }
        if (recent.size >= OTP_MAX_SENDS_PER_HOUR) {
            return@withContext OtpSendResult.HourlyLimit
        }
        val code = "%06d".format(random.nextInt(1_000_000))
        val text = "Kode reset PIN File Tersembunyi Keepbox: $code. " +
            "Berlaku 10 menit, sekali pakai. Abaikan bila bukan kamu."
        when (val result = backupClient.sendMessage(config.token, config.verifiedChatId, text)) {
            is TelegramApiResult.Success -> {
                // Hanya setelah terkirim kode dianggap aktif; kode baru
                // membatalkan kode lama.
                val salt = ByteArray(SALT_BYTES).also { random.nextBytes(it) }
                val hash = pbkdf2(code, salt, OTP_ITERATIONS)
                // Muat ulang state terbaru: selama kirim jaringan berjalan,
                // state lama tidak boleh menimpa perubahan lain di slot.
                val state = loadState()
                val freshSends = state.optJSONArray("otpSendWalls") ?: JSONArray()
                val recent = (0 until freshSends.length())
                    .map { freshSends.optLong(it) }
                    .filter { now - it < 60 * 60_000L }
                state.put("otpSalt", Base64.encodeToString(salt, Base64.NO_WRAP))
                state.put("otpHash", Base64.encodeToString(hash, Base64.NO_WRAP))
                state.put("otpExpiresWall", now + OTP_TTL_MS)
                state.put("otpAttempts", 0)
                state.put("otpMessageId", result.data)
                state.put("otpChatId", config.verifiedChatId)
                state.put("otpLastSendWall", now)
                state.put("otpSendWalls", JSONArray(recent + now))
                saveState(state)
                OtpSendResult.Sent
            }
            is TelegramApiResult.Error -> OtpSendResult.NetworkFailed
        }
    }

    suspend fun verifyOtp(code: String): OtpVerifyResult = withContext(Dispatchers.IO) {
        val state = loadState()
        val hashB64 = state.optString("otpHash")
        val now = clock()
        if (hashB64.isBlank() || now > state.optLong("otpExpiresWall", 0L)) {
            if (hashB64.isNotBlank()) {
                clearOtp(state)
                saveState(state)
            }
            return@withContext OtpVerifyResult.ExpiredOrNone
        }
        val attempts = state.optInt("otpAttempts", 0)
        if (attempts >= OTP_MAX_ATTEMPTS) {
            clearOtp(state)
            saveState(state)
            return@withContext OtpVerifyResult.Burned
        }
        val salt = runCatching {
            Base64.decode(state.optString("otpSalt"), Base64.NO_WRAP)
        }.getOrNull() ?: return@withContext OtpVerifyResult.ExpiredOrNone
        val expected = runCatching { Base64.decode(hashB64, Base64.NO_WRAP) }.getOrNull()
            ?: return@withContext OtpVerifyResult.ExpiredOrNone
        val actual = pbkdf2(code.trim(), salt, OTP_ITERATIONS)
        if (constantTimeEquals(actual, expected)) {
            val messageId = state.optLong("otpMessageId", 0L)
            val chatId = state.optLong("otpChatId", 0L)
            clearOtp(state)
            // Reset lewat OTP juga membuka lockout PIN.
            state.put("failCount", 0)
            state.put("lockUntilWall", 0L)
            saveState(state)
            // Best-effort: hapus pesan kode dari chat agar tidak mengendap.
            // Kode sudah hangus di atas, jadi penghapusan tidak ditunggu:
            // layar berikutnya tidak perlu menunggu jaringan.
            val config = tokenStore.getBackupBotConfig()
            if (config != null && messageId > 0L && chatId != 0L) {
                CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                    runCatching { backupClient.deleteMessage(config.token, chatId, messageId) }
                }
            }
            OtpVerifyResult.Success
        } else {
            val nextAttempts = attempts + 1
            state.put("otpAttempts", nextAttempts)
            if (nextAttempts >= OTP_MAX_ATTEMPTS) {
                clearOtp(state)
                saveState(state)
                OtpVerifyResult.Burned
            } else {
                saveState(state)
                OtpVerifyResult.Wrong(OTP_MAX_ATTEMPTS - nextAttempts)
            }
        }
    }
}
