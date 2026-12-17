package com.example.logging

import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import androidx.core.os.UserManagerCompat
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

/**
 * Log event latar belakang append-only yang bertahan melewati kematian proses.
 *
 * Disimpan di device-protected storage agar receiver Direct Boot tetap bisa
 * menulis sebelum user unlock. File di-ring pada 512 KB (sisakan 256 KB
 * terakhir) dan semua detail disanitasi: token, chat id, dan URI pribadi
 * tidak pernah ditulis apa adanya.
 */
object BackgroundEventLog {
    const val MAX_LOG_BYTES = 512 * 1024
    const val KEEP_LOG_BYTES = 256 * 1024
    private const val MAX_DETAIL_CHARS = 600
    private val lock = Any()

    // Beta.15 pengaman ANR: penulisan log non-kritis tidak boleh menyentuh
    // disk di main thread (Application.onCreate, startup). Satu thread
    // daemon menjaga urutan baris.
    private val asyncExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "bg-event-log").apply { isDaemon = true }
    }

    /** Versi asinkron [append] untuk jalur startup/main thread. */
    fun appendAsync(
        context: Context,
        eventType: String,
        component: String,
        status: String,
        details: String
    ) {
        if (!shouldLogEvent(eventType)) return
        val appCtx = context.applicationContext
        runCatching {
            asyncExecutor.execute { append(appCtx, eventType, component, status, details) }
        }
    }

    /** Event bising yang tidak masuk log file (tetap ada di diagnostik in-memory). */
    private val noisyEventTypes = setOf(
        "PERFORMANCE",
        "MEMORY_USAGE",
        "OBSERVER_EVENT_RECEIVED",
        "FILE_DISCOVERED",
        "FILE_SKIPPED",
        "FILE_ENQUEUED",
        "SCAN_CONCURRENCY",
        "ACTIVE_CONCURRENCY",
        "SCHEDULER_DUPLICATE_PREVENTED"
    )

    fun shouldLogEvent(eventType: String): Boolean =
        eventType.uppercase() !in noisyEventTypes

    fun sanitize(raw: String): String {
        var text = raw.replace('\n', ' ').replace('\r', ' ')
        // Token bot Telegram: <angka>:<35 karakter>
        text = text.replace(Regex("""\b\d{6,}:[A-Za-z0-9_-]{20,}\b"""), "[TOKEN]")
        // URI pribadi (SAF/MediaStore/file) -> hash pendek
        text = text.replace(Regex("""(content|file)://[^\s|]+""")) { match ->
            val uri = match.value
            "${match.groupValues[1]}://[uri#${Integer.toHexString(uri.hashCode())}]"
        }
        // chat_id / token=... / password=...
        text = text.replace(
            Regex("""(?i)\b(chat_id|token|password|secret)\s*[:=]\s*[^\s|,]+"""),
            "$1=[REDACTED]"
        )
        return text.take(MAX_DETAIL_CHARS)
    }

    /** Potong isi log ke ekor [keepBytes] pada batas baris. Murni, untuk test. */
    fun trimToRing(content: String, keepBytes: Int = KEEP_LOG_BYTES): String {
        val bytes = content.toByteArray(Charsets.UTF_8)
        if (bytes.size <= keepBytes) return content
        var start = bytes.size - keepBytes
        while (start < bytes.size && bytes[start] != '\n'.code.toByte()) start++
        if (start < bytes.size) start++ // lewati newline
        return String(bytes, start, bytes.size - start, Charsets.UTF_8)
    }

    private fun logFile(context: Context): File {
        val base = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            context.applicationContext.createDeviceProtectedStorageContext()
        } else {
            context.applicationContext
        }
        val dir = File(base.filesDir, "diagnostics")
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "bg-events.log")
    }

    fun append(
        context: Context,
        eventType: String,
        component: String,
        status: String,
        details: String
    ) {
        if (!shouldLogEvent(eventType)) return
        runCatching {
            val appCtx = context.applicationContext
            val wall = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSZ", Locale.US)
                .format(Date())
            val bootCount = runCatching {
                Settings.Global.getInt(appCtx.contentResolver, Settings.Global.BOOT_COUNT, -1)
            }.getOrDefault(-1)
            val unlocked = runCatching { UserManagerCompat.isUserUnlocked(appCtx) }
                .getOrDefault(false)
            val batteryExempt = runCatching {
                val pm = appCtx.getSystemService(Context.POWER_SERVICE) as? PowerManager
                pm?.isIgnoringBatteryOptimizations(appCtx.packageName) ?: false
            }.getOrDefault(false)
            val notifEnabled = runCatching {
                val nm = appCtx.getSystemService(Context.NOTIFICATION_SERVICE)
                    as? NotificationManager
                nm?.areNotificationsEnabled() ?: false
            }.getOrDefault(false)
            val line = buildString {
                append(wall)
                append(" | elapsed=").append(SystemClock.elapsedRealtime())
                append(" | boot=").append(bootCount)
                append(" | pid=").append(android.os.Process.myPid())
                append(" | unlocked=").append(unlocked)
                append(" | batteryExempt=").append(batteryExempt)
                append(" | notif=").append(notifEnabled)
                append(" | ").append(sanitize(eventType))
                append(" | ").append(sanitize(component))
                append(" | ").append(sanitize(status))
                append(" | ").append(sanitize(details))
                append('\n')
            }
            synchronized(lock) {
                val file = logFile(appCtx)
                file.appendText(line, Charsets.UTF_8)
                if (file.length() > MAX_LOG_BYTES) {
                    val trimmed = trimToRing(file.readText(Charsets.UTF_8))
                    file.writeText(trimmed, Charsets.UTF_8)
                }
            }
        }
    }

    fun readTail(context: Context, maxChars: Int = 64 * 1024): String = runCatching {
        synchronized(lock) {
            val file = logFile(context)
            if (!file.exists()) return ""
            val text = file.readText(Charsets.UTF_8)
            if (text.length <= maxChars) text else text.takeLast(maxChars)
        }
    }.getOrDefault("")

    fun logSizeBytes(context: Context): Long = runCatching {
        synchronized(lock) { logFile(context).length() }
    }.getOrDefault(0L)

    /** Timestamp baris terakhir yang mengandung salah satu penanda. */
    fun lastEventTimestamp(context: Context, markers: List<String>): String {
        val tail = readTail(context, maxChars = 256 * 1024)
        if (tail.isBlank()) return "Belum Ada"
        val line = tail.lineSequence()
            .lastOrNull { l -> markers.any { l.contains(it, ignoreCase = true) } }
            ?: return "Belum Ada"
        return line.substringBefore(" | ").ifBlank { "Belum Ada" }
    }

    /**
     * Salin log ke cacheDir (credential-protected) agar bisa dibagikan via
     * FileProvider yang sudah terdeklarasi. Mengembalikan file ekspor.
     */
    fun exportCopy(context: Context): File? = runCatching {
        val appCtx = context.applicationContext
        val content = synchronized(lock) {
            val file = logFile(appCtx)
            if (file.exists()) file.readText(Charsets.UTF_8) else ""
        }
        val out = File(appCtx.cacheDir, "telegram-auto-backup-bg-events.txt")
        out.writeText(
            if (content.isBlank()) "Belum ada event latar belakang tercatat.\n" else content,
            Charsets.UTF_8
        )
        out
    }.getOrNull()

    fun clear(context: Context) {
        runCatching {
            synchronized(lock) { logFile(context).delete() }
        }
    }
}
