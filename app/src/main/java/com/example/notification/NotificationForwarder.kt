package com.example.notification

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.ServiceLocator
import com.example.data.db.NotificationDedupEntity
import com.example.data.db.QueuedNotificationEntity
import com.example.logging.BackgroundEventLog
import com.example.network.TelegramApiResult
import com.example.security.BotRole
import com.example.security.VerifiedBotConfig
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex

/**
 * Beta.14: meneruskan notifikasi HANYA dari aplikasi yang dipilih pengguna
 * ke Bot Notifikasi ketiga. Pola filter + anti-duplikat diadaptasi dari
 * Far Message Bridge (terbukti di Android 11-16); tanpa SMS, tanpa FGS baru.
 *
 * Privasi: fungsi ini hanya dipanggil setelah paket lolos daftar pilihan;
 * pemicu backup di listener berjalan tanpa membaca isi notifikasi.
 *
 * v1.4.1-beta.1: antrean dikuras langsung saat notifikasi masuk (pola
 * Bridge), WorkManager expedited + berkala 15 menit hanya jaring pengaman.
 * Error transien (429/jaringan/5xx) tidak lagi mengunci konfigurasi jadi
 * GAGAL; hanya error konfigurasi permanen (401/403/chat tidak ditemukan)
 * yang boleh menyetel status GAGAL. Jalur backup tidak disentuh sama sekali.
 */
object NotificationForwarder {

    const val WORK_NOTIFICATION_QUEUE = "gfar_telegram_notification_queue"
    const val WORK_NOTIFICATION_PERIODIC = "gfar_telegram_notification_periodic"
    private const val MAX_QUEUED = 200
    private const val QUEUE_TTL_MS = 24L * 60 * 60 * 1000
    private const val DEDUP_TTL_MS = 15L * 60 * 1000
    private const val DEDUP_BUCKET_MS = 10L * 60 * 1000
    private const val MAX_RETRIES = 5
    private const val BATCH_SIZE = 20
    private const val INLINE_BATCH_SIZE = 10
    private const val PERIODIC_INTERVAL_MINUTES = 15L
    private const val STATE_PREFS = "notification_forwarder_state"
    private const val KEY_LAST_SENT_AT = "last_sent_at_ms"

    /** Satu drain pada satu waktu, berapa pun pemicunya (pola Mutex Bridge). */
    private val drainMutex = Mutex()

    enum class DrainOutcome {
        EMPTY,
        DRAINED,
        CONTINUATION_SCHEDULED,
        DEFERRED,
        BLOCKED_DISABLED,
        BLOCKED_CONFIG,
        BUSY
    }

    /**
     * Jeda antar pesan sesuai batas Telegram: grup/supergroup/kanal
     * (chat ID negatif) ±20 pesan/menit, chat pribadi ±1 pesan/detik.
     */
    fun sendGapMs(chatId: Long): Long = if (chatId < 0L) 3_100L else 1_100L

    /** Backoff per item Bridge: 15 detik digandakan, dibatasi 15 menit. */
    fun backoffMs(retryCountAfterIncrement: Int): Long {
        val shift = (retryCountAfterIncrement - 1).coerceIn(0, 6)
        return (15_000L shl shift).coerceAtMost(15L * 60 * 1000)
    }

    /**
     * Hanya error ini yang boleh menyetel status bot jadi GAGAL.
     * 429, 5xx, dan kegagalan jaringan adalah transien dan tidak boleh
     * mengunci pengiriman sampai verifikasi manual.
     */
    fun isPermanentConfigError(errorCode: Int, description: String): Boolean =
        errorCode == 401 || errorCode == 403 ||
            description.contains("chat not found", ignoreCase = true)

    /**
     * Gerbang kirim notifikasi: token ada, tujuan ada, dan tujuan pernah
     * terverifikasi. Status kesehatan terakhir (termasuk GAGAL akibat
     * error transien lama) sengaja tidak ikut menentukan.
     */
    fun isDispatchReady(config: VerifiedBotConfig?): Boolean =
        config != null &&
            config.token.isNotBlank() &&
            config.effectiveBotId != 0L &&
            config.verifiedChatId != 0L &&
            config.verifiedAt > 0L

    /** Sidik jari DuplicateGuard Bridge: paket + isi ternormalisasi + bucket 10 menit. */
    fun computeFingerprint(
        packageName: String,
        title: String,
        body: String,
        timestampMillis: Long
    ): String {
        val canonical = "$title $body".trim().lowercase()
            .replace(Regex("\\s+"), " ")
        val bucket = timestampMillis / DEDUP_BUCKET_MS
        val raw = "APP_NOTIFICATION|${packageName.trim().lowercase()}|$canonical|$bucket"
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(raw.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(32)
    }

    fun parseKeywords(raw: String): List<String> =
        raw.split(',', '\n', ';').map { it.trim().lowercase() }.filter { it.isNotBlank() }

    /** Inti FilterEngine Bridge jalur APP_NOTIFICATION: pilihan paket + kata kunci. */
    fun passesFilter(
        selectedPackages: Set<String>,
        packageName: String,
        title: String,
        body: String,
        includeKeywordsRaw: String,
        excludeKeywordsRaw: String
    ): Boolean {
        if (packageName !in selectedPackages) return false
        if (body.isBlank() && title.isBlank()) return false
        val haystack = "$title $body".lowercase()
        if (parseKeywords(excludeKeywordsRaw).any { it in haystack }) return false
        val includes = parseKeywords(includeKeywordsRaw)
        if (includes.isNotEmpty() && includes.none { it in haystack || it in packageName.lowercase() }) {
            return false
        }
        return true
    }

    fun formatMessage(
        appLabel: String,
        packageName: String,
        title: String,
        body: String,
        timestampMillis: Long
    ): String {
        val time = SimpleDateFormat("dd MMM yyyy HH:mm", Locale("id", "ID"))
            .format(Date(timestampMillis))
        return buildString {
            appendLine("🔔 $appLabel")
            if (title.isNotBlank()) appendLine(title)
            if (body.isNotBlank() && body != title) appendLine(body)
            append("— $packageName • $time")
        }.take(3900)
    }

    /**
     * Saring, dedup, antrekan, lalu kuras langsung di proses yang sedang
     * bangun ini (pola Bridge). Mengembalikan true bila masuk antrean.
     * Dedup dicatat setelah antrean berhasil agar kegagalan konfigurasi
     * tidak menekan notifikasi yang sama selama TTL.
     */
    suspend fun handle(
        context: Context,
        packageName: String,
        appLabel: String,
        title: String,
        body: String,
        timestampMillis: Long
    ): Boolean {
        val appCtx = context.applicationContext
        val locator = ServiceLocator.getInstance(appCtx)
        val snap = locator.preferences.getSnapshot()
        if (!snap.notificationForwardingEnabled || snap.notificationEmergencyStopped) return false
        if (!passesFilter(
                snap.notificationSelectedPackages, packageName, title, body,
                snap.notificationIncludeKeywords, snap.notificationExcludeKeywords
            )
        ) return false

        val now = System.currentTimeMillis()
        val dao = locator.dao
        dao.purgeExpiredNotificationDedup(now)
        dao.purgeExpiredQueuedNotifications(now)
        val fingerprint = computeFingerprint(packageName, title, body, timestampMillis)
        if (dao.findValidNotificationDedup(fingerprint, now) != null) return false
        if (dao.countQueuedNotifications() >= MAX_QUEUED) {
            BackgroundEventLog.append(
                appCtx, "NOTIFICATION_FORWARD", "NotificationForwarder",
                "QUEUE_FULL", "package=$packageName"
            )
            return false
        }
        val insertedId = dao.insertQueuedNotification(
            QueuedNotificationEntity(
                fingerprint = fingerprint,
                packageName = packageName,
                appLabel = appLabel,
                payload = formatMessage(appLabel, packageName, title, body, timestampMillis),
                createdAt = now,
                expiresAt = now + QUEUE_TTL_MS
            )
        )
        if (insertedId <= 0L) return false
        dao.insertNotificationDedup(
            NotificationDedupEntity(
                fingerprint = fingerprint,
                createdAt = now,
                expiresAt = now + DEDUP_TTL_MS
            )
        )
        ensurePeriodicDrain(appCtx)
        // Kuras langsung; sisa antrean dijadwalkan drain sendiri. Bila
        // drain lain sedang berjalan, worker cadangan memastikan item ini
        // tidak tertinggal di belakang batch yang sudah terambil.
        if (drain(appCtx, maxItems = INLINE_BATCH_SIZE) == DrainOutcome.BUSY) {
            enqueueDrain(appCtx)
        }
        return true
    }

    /**
     * Jadwalkan drain one-time. Policy APPEND_OR_REPLACE (bukan KEEP)
     * agar jadwal retry dari dalam worker yang sedang berjalan tidak
     * dibuang diam-diam. Expedited hanya tanpa initial delay.
     */
    fun enqueueDrain(
        context: Context,
        initialDelayMs: Long = 0L,
        policy: ExistingWorkPolicy = ExistingWorkPolicy.APPEND_OR_REPLACE
    ) {
        val appCtx = context.applicationContext
        ensurePeriodicDrain(appCtx)
        runCatching {
            val builder = OneTimeWorkRequestBuilder<NotificationQueueWorker>()
                .setConstraints(
                    Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
                )
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .addTag(WORK_NOTIFICATION_QUEUE)
            if (initialDelayMs > 0L) {
                builder.setInitialDelay(initialDelayMs, TimeUnit.MILLISECONDS)
            } else {
                builder.setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            }
            WorkManager.getInstance(appCtx).enqueueUniqueWork(
                WORK_NOTIFICATION_QUEUE,
                policy,
                builder.build()
            )
        }
    }

    /**
     * Jaring pengaman berkala khusus notifikasi: menguras sisa antrean
     * walau tidak ada notifikasi baru dan proses sempat dibunuh OEM.
     * Hanya didaftarkan bila penerusan aktif; KEEP agar tidak menumpuk.
     */
    fun ensurePeriodicDrain(context: Context) {
        val appCtx = context.applicationContext
        runCatching {
            val snap = ServiceLocator.getInstance(appCtx).preferences.getCachedSnapshot()
            if (!snap.notificationForwardingEnabled || snap.notificationEmergencyStopped) return
            val request = PeriodicWorkRequestBuilder<NotificationQueueWorker>(
                PERIODIC_INTERVAL_MINUTES, TimeUnit.MINUTES
            )
                .setConstraints(
                    Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
                )
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .addTag(WORK_NOTIFICATION_PERIODIC)
                .build()
            WorkManager.getInstance(appCtx).enqueueUniquePeriodicWork(
                WORK_NOTIFICATION_PERIODIC,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }

    fun cancelDrain(context: Context) {
        runCatching {
            val wm = WorkManager.getInstance(context.applicationContext)
            wm.cancelUniqueWork(WORK_NOTIFICATION_QUEUE)
            wm.cancelUniqueWork(WORK_NOTIFICATION_PERIODIC)
        }
    }

    /**
     * Kirim antrean berurutan ke Bot Notifikasi, maksimal [maxItems] item
     * jatuh tempo per panggilan. Sisa, deferral 429/backoff, dan item
     * belum jatuh tempo dijadwalkan ulang secara eksplisit di sini;
     * terhalang konfigurasi ditutup jaring pengaman berkala 15 menit.
     */
    suspend fun drain(context: Context, maxItems: Int = BATCH_SIZE): DrainOutcome {
        if (!drainMutex.tryLock()) {
            BackgroundEventLog.append(
                context.applicationContext, "NOTIFICATION_FORWARD",
                "NotificationForwarder", "DRAIN_BUSY", "another_drain_running"
            )
            return DrainOutcome.BUSY
        }
        try {
            return drainLocked(context.applicationContext, maxItems)
        } finally {
            drainMutex.unlock()
        }
    }

    private suspend fun drainLocked(appCtx: Context, maxItems: Int): DrainOutcome {
        val locator = ServiceLocator.getInstance(appCtx)
        val dao = locator.dao
        dao.purgeExpiredQueuedNotifications(System.currentTimeMillis())
        if (dao.countQueuedNotifications() == 0) return DrainOutcome.EMPTY

        val snap = locator.preferences.getSnapshot()
        if (!snap.notificationForwardingEnabled || snap.notificationEmergencyStopped) {
            logDrain(appCtx, "DRAIN_BLOCKED", "reason=disabled_or_emergency_stop")
            return DrainOutcome.BLOCKED_DISABLED
        }
        ensurePeriodicDrain(appCtx)

        val config = locator.tokenStore.getNotificationBotConfig()
        if (!isDispatchReady(config)) {
            logDrain(appCtx, "DRAIN_BLOCKED", "reason=config_not_verified")
            return DrainOutcome.BLOCKED_CONFIG
        }
        val readyConfig = config!!

        val now = System.currentTimeMillis()
        val batch = dao.getQueuedNotifications(now, limit = maxItems.coerceAtLeast(1))
        if (batch.isEmpty()) {
            // Semua item belum jatuh tempo (backoff/429): jadwalkan tepat
            // pada jatuh tempo terdekat, bukan sukses diam-diam.
            val earliest = dao.earliestQueuedNextRetryAt()
            if (earliest == null) return DrainOutcome.EMPTY
            val waitMs = (earliest - now).coerceIn(1_000L, QUEUE_TTL_MS)
            logDrain(appCtx, "DRAIN_DEFERRED", "reason=not_due wait_s=${waitMs / 1000}")
            enqueueDrain(appCtx, initialDelayMs = waitMs)
            return DrainOutcome.DEFERRED
        }

        if (!hasInternet(appCtx)) {
            // Offline bukan kesalahan pesan: jangan bakar jatah retry.
            // Worker ber-constraint CONNECTED berjalan saat jaringan kembali.
            logDrain(appCtx, "DRAIN_BLOCKED", "reason=offline batch=${batch.size}")
            enqueueDrain(appCtx, policy = ExistingWorkPolicy.KEEP)
            return DrainOutcome.DEFERRED
        }

        val gapMs = sendGapMs(readyConfig.verifiedChatId)
        logDrain(appCtx, "DRAIN_START", "batch=${batch.size} gap_ms=$gapMs")
        var sent = 0
        var failed = 0
        for (item in batch) {
            awaitPacing(appCtx, gapMs)
            val res = locator.notificationClient.sendNotificationMessage(
                readyConfig.token, readyConfig.verifiedChatId, item.payload
            )
            recordSentAt(appCtx)
            when (res) {
                is TelegramApiResult.Success -> {
                    dao.deleteQueuedNotification(item.id)
                    sent++
                    locator.tokenStore.updateBotHealthStatus(BotRole.NOTIFICATION, isOk = true)
                }
                is TelegramApiResult.Error -> when {
                    res.errorCode == 429 -> {
                        // Rate-limit per chat: tunda seluruh antrean tanpa
                        // membakar retryCount item mana pun.
                        val waitMs = ((res.retryAfterSeconds ?: 30).coerceIn(5, 600)) * 1000L
                        dao.deferAllQueuedNotifications(
                            System.currentTimeMillis() + waitMs, res.description
                        )
                        logDrain(
                            appCtx, "RATE_LIMITED",
                            "retry_after_s=${waitMs / 1000} sent=$sent"
                        )
                        enqueueDrain(appCtx, initialDelayMs = waitMs)
                        return DrainOutcome.DEFERRED
                    }
                    isPermanentConfigError(res.errorCode, res.description) -> {
                        // Token/tujuan bermasalah: berhenti, item tetap
                        // antre sampai konfigurasi diperbaiki + diverifikasi.
                        locator.tokenStore.updateBotHealthStatus(
                            BotRole.NOTIFICATION, isOk = false,
                            errorMessage = res.description
                        )
                        logDrain(
                            appCtx, "DRAIN_BLOCKED",
                            "reason=permanent_config_error code=${res.errorCode} sent=$sent"
                        )
                        return DrainOutcome.BLOCKED_CONFIG
                    }
                    res.isRetryable -> {
                        val nextRetry = item.retryCount + 1
                        if (nextRetry >= MAX_RETRIES) {
                            dao.markQueuedNotificationFailed(item.id, res.description)
                            failed++
                            logDrain(
                                appCtx, "ITEM_FAILED",
                                "code=${res.errorCode} retries=$nextRetry"
                            )
                            // Item mati tidak boleh memblokir item berikutnya.
                            continue
                        }
                        val backoff = backoffMs(nextRetry)
                        dao.incrementQueuedNotificationRetry(
                            item.id, res.description,
                            System.currentTimeMillis() + backoff
                        )
                        logDrain(
                            appCtx, "TRANSIENT_ERROR",
                            "code=${res.errorCode} retry=$nextRetry " +
                                "next_retry_in_s=${backoff / 1000} sent=$sent"
                        )
                        // Berhenti: gangguan jaringan/server kemungkinan
                        // menimpa item berikutnya juga dan membakar retry-nya.
                        enqueueDrain(appCtx, initialDelayMs = backoff)
                        return DrainOutcome.DEFERRED
                    }
                    else -> {
                        // Error permanen per pesan (mis. payload ditolak):
                        // tandai gagal, lanjut ke item berikutnya.
                        dao.markQueuedNotificationFailed(item.id, res.description)
                        failed++
                        logDrain(
                            appCtx, "ITEM_FAILED",
                            "code=${res.errorCode} retries=${item.retryCount}"
                        )
                    }
                }
            }
        }

        val remaining = dao.countQueuedNotifications()
        logDrain(appCtx, "DRAIN_DONE", "sent=$sent failed=$failed remaining=$remaining")
        if (remaining == 0) return DrainOutcome.DRAINED

        val dueNow = dao.getQueuedNotifications(
            System.currentTimeMillis(), limit = 1
        ).isNotEmpty()
        if (dueNow) {
            // Sisa > batch: lanjut segera, jeda satu gap menjaga pacing
            // antar batch. APPEND_OR_REPLACE tidak dibuang worker berjalan.
            enqueueDrain(appCtx, initialDelayMs = gapMs)
            return DrainOutcome.CONTINUATION_SCHEDULED
        }
        val earliest = dao.earliestQueuedNextRetryAt()
        if (earliest != null) {
            val waitMs = (earliest - System.currentTimeMillis())
                .coerceIn(1_000L, QUEUE_TTL_MS)
            enqueueDrain(appCtx, initialDelayMs = waitMs)
        }
        return DrainOutcome.DEFERRED
    }

    private fun logDrain(context: Context, status: String, details: String) {
        BackgroundEventLog.append(
            context, "NOTIFICATION_FORWARD", "NotificationForwarder", status, details
        )
    }

    /** Tunggu sampai jeda pacing sejak percobaan kirim terakhir terpenuhi. */
    private suspend fun awaitPacing(context: Context, gapMs: Long) {
        val lastSentAt = runCatching {
            context.getSharedPreferences(STATE_PREFS, Context.MODE_PRIVATE)
                .getLong(KEY_LAST_SENT_AT, 0L)
        }.getOrDefault(0L)
        if (lastSentAt <= 0L) return
        val waitMs = (lastSentAt + gapMs - System.currentTimeMillis())
            .coerceIn(0L, gapMs)
        if (waitMs > 0L) delay(waitMs)
    }

    private fun recordSentAt(context: Context) {
        runCatching {
            context.getSharedPreferences(STATE_PREFS, Context.MODE_PRIVATE)
                .edit()
                .putLong(KEY_LAST_SENT_AT, System.currentTimeMillis())
                .apply()
        }
    }

    private fun hasInternet(context: Context): Boolean = runCatching {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE)
            as? ConnectivityManager ?: return@runCatching true
        val network = cm.activeNetwork ?: return@runCatching false
        val caps = cm.getNetworkCapabilities(network) ?: return@runCatching false
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }.getOrDefault(true)

    /** Berhenti darurat / hapus konfigurasi: kosongkan antrean + dedup. */
    suspend fun clearQueue(context: Context) {
        val appCtx = context.applicationContext
        val dao = ServiceLocator.getInstance(appCtx).dao
        dao.clearQueuedNotifications()
        dao.clearNotificationDedup()
        cancelDrain(appCtx)
    }
}
