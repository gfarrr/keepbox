package com.example.notification

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.example.ServiceLocator
import com.example.data.db.NotificationDedupEntity
import com.example.data.db.QueuedNotificationEntity
import com.example.logging.BackgroundEventLog
import com.example.network.TelegramApiResult
import com.example.security.BotRole
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.delay

/**
 * Beta.14: meneruskan notifikasi HANYA dari aplikasi yang dipilih pengguna
 * ke Bot Notifikasi ketiga. Pola filter + anti-duplikat diadaptasi dari
 * Far Message Bridge (terbukti di Android 11-16); tanpa SMS, tanpa FGS baru.
 *
 * Privasi: fungsi ini hanya dipanggil setelah paket lolos daftar pilihan;
 * pemicu backup di listener berjalan tanpa membaca isi notifikasi.
 */
object NotificationForwarder {

    const val WORK_NOTIFICATION_QUEUE = "gfar_telegram_notification_queue"
    private const val MAX_QUEUED = 200
    private const val QUEUE_TTL_MS = 24L * 60 * 60 * 1000
    private const val DEDUP_TTL_MS = 15L * 60 * 1000
    private const val DEDUP_BUCKET_MS = 10L * 60 * 1000
    private const val MAX_RETRIES = 5
    private const val SEND_GAP_MS = 350L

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
     * Saring, dedup, antrekan. Mengembalikan true bila masuk antrean.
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
        enqueueDrain(appCtx)
        return true
    }

    fun enqueueDrain(context: Context, initialDelayMs: Long = 0L) {
        runCatching {
            val builder = OneTimeWorkRequestBuilder<NotificationQueueWorker>()
                .setConstraints(
                    Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
                )
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .addTag(WORK_NOTIFICATION_QUEUE)
            if (initialDelayMs > 0L) builder.setInitialDelay(initialDelayMs, TimeUnit.MILLISECONDS)
            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                WORK_NOTIFICATION_QUEUE,
                ExistingWorkPolicy.KEEP,
                builder.build()
            )
        }
    }

    fun cancelDrain(context: Context) {
        runCatching {
            WorkManager.getInstance(context.applicationContext)
                .cancelUniqueWork(WORK_NOTIFICATION_QUEUE)
        }
    }

    /**
     * Kirim antrean berurutan ke Bot Notifikasi. Mengembalikan true bila
     * masih ada sisa yang layak dicoba ulang (worker menjadwalkan lagi).
     */
    suspend fun drain(context: Context): Boolean {
        val appCtx = context.applicationContext
        val locator = ServiceLocator.getInstance(appCtx)
        val snap = locator.preferences.getSnapshot()
        if (!snap.notificationForwardingEnabled || snap.notificationEmergencyStopped) return false
        val config = locator.tokenStore.getNotificationBotConfig()
        if (config == null || !config.isReadyForDispatch) return false

        val dao = locator.dao
        val now = System.currentTimeMillis()
        dao.purgeExpiredQueuedNotifications(now)
        val batch = dao.getQueuedNotifications(now, limit = 20)
        if (batch.isEmpty()) return false

        var retryLater = false
        for ((index, item) in batch.withIndex()) {
            if (index > 0) delay(SEND_GAP_MS)
            when (val res = locator.notificationClient.sendNotificationMessage(
                config.token, config.verifiedChatId, item.payload
            )) {
                is TelegramApiResult.Success -> {
                    dao.deleteQueuedNotification(item.id)
                    locator.tokenStore.updateBotHealthStatus(BotRole.NOTIFICATION, isOk = true)
                }
                is TelegramApiResult.Error -> {
                    locator.tokenStore.updateBotHealthStatus(
                        BotRole.NOTIFICATION, isOk = false, errorMessage = res.description
                    )
                    val nextRetry = item.retryCount + 1
                    if (!res.isRetryable || nextRetry >= MAX_RETRIES) {
                        dao.markQueuedNotificationFailed(item.id, res.description)
                    } else {
                        dao.incrementQueuedNotificationRetry(item.id, res.description)
                        retryLater = true
                    }
                    // Rate-limit: berhenti, hormati retry_after di worker.
                    if (res.errorCode == 429) {
                        val waitMs = ((res.retryAfterSeconds ?: 30).coerceIn(5, 600)) * 1000L
                        enqueueDrain(appCtx, initialDelayMs = waitMs)
                        return false
                    }
                }
            }
        }
        return retryLater || dao.countQueuedNotifications() > 0
    }

    /** Berhenti darurat / hapus konfigurasi: kosongkan antrean + dedup. */
    suspend fun clearQueue(context: Context) {
        val appCtx = context.applicationContext
        val dao = ServiceLocator.getInstance(appCtx).dao
        dao.clearQueuedNotifications()
        dao.clearNotificationDedup()
        cancelDrain(appCtx)
    }
}
