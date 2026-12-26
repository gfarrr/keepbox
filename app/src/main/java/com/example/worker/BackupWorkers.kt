package com.example.worker

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import android.provider.MediaStore
import androidx.core.app.NotificationCompat
import androidx.core.os.UserManagerCompat
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.example.R
import com.example.ServiceLocator
import com.example.data.prefs.NetworkPolicyMode
import com.example.logging.BackgroundEventLog
import com.example.security.SecureTokenStore
import com.example.ui.AppLanguageState
import com.example.ui.tr
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Mode ikon notifikasi sesuai aktivitas nyata:
 * - STANDBY_SCAN_BOX: Ikon blok kotak / logo aplikasi saat hanya memindai atau siaga.
 * - UPLOADING_ANIMATED_UP: Ikon animasi bergerak mengarah ke atas saat sedang melakukan upload.
 * - DOWNLOADING_ANIMATED_DOWN: Ikon animasi bergerak mengarah ke bawah saat sedang melakukan unduhan.
 * - COMPLETED_BOX: Ikon blok kotak saat seluruh antrean selesai.
 */
enum class NotificationIconMode {
    STANDBY_SCAN_BOX,
    UPLOADING_ANIMATED_UP,
    DOWNLOADING_ANIMATED_DOWN,
    COMPLETED_BOX;

    fun resolveSmallIconResId(): Int = when (this) {
        STANDBY_SCAN_BOX -> R.drawable.ic_notification_standby_box
        UPLOADING_ANIMATED_UP -> android.R.drawable.stat_sys_upload
        DOWNLOADING_ANIMATED_DOWN -> android.R.drawable.stat_sys_download
        COMPLETED_BOX -> R.drawable.ic_notification_standby_box
    }
}

/** Ikon besar logo Keepbox untuk notifikasi; di-cache agar tidak decode berulang. */
internal object KeepboxNotificationIcon {
    @Volatile private var cached: Bitmap? = null
    fun largeIcon(context: Context): Bitmap? {
        cached?.let { return it }
        return runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.ic_launcher_logo)?.let { full ->
                if (full.width > 192) Bitmap.createScaledBitmap(full, 192, 192, true) else full
            }
        }.getOrNull()?.also { cached = it }
    }
}

/**
 * Bahasa notifikasi: [AppLanguageState] hanya diisi MainActivity/ViewModel,
 * sedangkan proses bisa hidup dari boot/service/worker tanpa UI sehingga
 * state tetap bawaan "id" walau preferensi tersimpan "en". Sinkronkan
 * sekali per proses dari preferensi tersimpan agar tr() pada notifikasi
 * benar; sesudah itu perubahan bahasa dari UI memperbarui state langsung.
 *
 * Di main thread snapshot yang belum terhidrasi bisa masih bawaan "id",
 * jadi state tidak ditimpa dari sana (kecuali "en" dari cache, yang hanya
 * bisa berasal dari preferensi/UI): hidrasi otoritatif berjalan asinkron
 * di engineScope agar promosi FGS/main thread tidak pernah terblokir.
 * Di luar main thread dipakai getOrHydrateCachedSnapshot(), pola yang
 * sudah dipakai jalur worker di file ini. Kegagalan apa pun diabaikan:
 * notifikasi tetap tampil dengan bahasa terakhir yang diketahui.
 */
internal object NotificationLanguageSync {
    private val synced = java.util.concurrent.atomic.AtomicBoolean(false)
    private val asyncHydrationStarted = java.util.concurrent.atomic.AtomicBoolean(false)

    fun sync(context: Context) {
        if (synced.get()) return
        runCatching {
            val locator = ServiceLocator.getInstance(context.applicationContext)
            val onMainThread = android.os.Looper.myLooper() == android.os.Looper.getMainLooper()
            if (!onMainThread && !Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) {
                apply(locator.preferences.getOrHydrateCachedSnapshot().appLanguage)
                synced.set(true)
                return
            }
            if (locator.preferences.getCachedSnapshot().appLanguage == "en") {
                apply("en")
            }
            if (asyncHydrationStarted.compareAndSet(false, true)) {
                locator.engineScope.launch {
                    runCatching {
                        apply(locator.preferences.getSnapshot().appLanguage)
                        synced.set(true)
                    }.onFailure { asyncHydrationStarted.set(false) }
                }
            }
        }
    }

    /** Hanya untuk reset diagnostik/test agar sinkronisasi bisa diulang. */
    fun resetForTesting() {
        synced.set(false)
        asyncHydrationStarted.set(false)
    }

    private fun apply(code: String) {
        if ((code == "en" || code == "id") && AppLanguageState.code != code) {
            AppLanguageState.code = code
        }
    }
}

enum class ForegroundStartStatus {
    IDLE,
    RUNNING_FOREGROUND,
    DELEGATED_TO_WORKMANAGER,
    FAILED_START_FOREGROUND_SERVICE,
    FAILED_START_FOREGROUND_PROMOTION,
    STOPPED_ON_TIMEOUT,
    STOPPED_NORMALLY
}

/**
 * Tahap 5 — Status eksplisit siklus hidup Foreground Service transfer.
 */
enum class ServiceLifecycleState {
    IDLE,
    STARTING,
    FOREGROUND_ACTIVE,
    TRANSFER_RUNNING,
    TRANSFER_PAUSED,
    RECOVERING,
    STOPPING,
    STOPPED,
    ERROR
}

data class ForegroundServiceDiagnosticEvent(
    val status: ForegroundStartStatus,
    val action: String,
    val reason: String,
    val exceptionClass: String? = null,
    val timestampMillis: Long = System.currentTimeMillis()
)

/**
 * Pelacak diagnostik background persisten dan real-time (Tahap 1 — System Diagnostics & Forensic Monitoring):
 * Mencatat [MEMORY], [PROCESS_EXIT], [SERVICE_LIFECYCLE], [SCAN_REQUESTED], [SCAN_START], [SCAN_FINISH],
 * [SCAN_FAILED], [SCAN_CANCELLED], [SCAN_CONCURRENCY], [PERFORMANCE], dan [ANR_DIAGNOSTICS]
 * tanpa mengubah perilaku operasional maupun skema database, serta tanpa membocorkan token/URI pribadi.
 */
object SystemDiagnosticTracker {
    val recordedEvents = java.util.concurrent.CopyOnWriteArrayList<com.example.data.db.SystemDiagnosticEntity>()
    private val seenRecordedEventTypes = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private val eventsListLock = Any()
    private val diagnosticScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val recentDiagnosticSignatures = java.util.concurrent.ConcurrentHashMap<String, Long>()
    private val diagnosticInsertCounter = java.util.concurrent.atomic.AtomicInteger(0)
    private val clearGeneration = java.util.concurrent.atomic.AtomicLong(0L)

    val processSessionId: String = "ps_${System.currentTimeMillis().toString(36)}_${android.os.Process.myPid()}"
    val currentPid: Int
        get() = android.os.Process.myPid()

    private val scanIdGenerator = java.util.concurrent.atomic.AtomicLong(0L)
    private val activeScansMap = java.util.concurrent.ConcurrentHashMap<Long, ActiveScanSession>()
    private val activeScanCounter = java.util.concurrent.atomic.AtomicInteger(0)
    val maxConcurrentScansObserved = java.util.concurrent.atomic.AtomicInteger(0)
    val overlapEventsDetected = java.util.concurrent.atomic.AtomicInteger(0)
    val lastRecordedProcessExits = java.util.concurrent.CopyOnWriteArrayList<ProcessExitDiagnosticRecord>()

    @Volatile
    var lastDetectedAbnormalProcessKillAtMs: Long = 0L
        internal set

    // Stage 4: Scheduler Consolidation Instrumentation
    data class SchedulerDiagnosticRecord(
        val eventType: String,
        val uniqueWorkName: String,
        val workId: String,
        val schedulerType: String,
        val triggerSource: String,
        val workState: String,
        val existingWorkPolicy: String = "KEEP",
        val runAttemptCount: Int = 0,
        val durationMs: Long = 0L,
        val resultStatus: String = "",
        val errorClass: String? = null,
        val errorReason: String = "NONE",
        val constraintsSummary: String = "NONE",
        val timestampMillis: Long = System.currentTimeMillis()
    ) {
        val workName: String get() = uniqueWorkName
        val executionState: String get() = workState
        val retryAttempt: Int get() = runAttemptCount
        val result: String get() = resultStatus

        fun toForensicLogLine(): String {
            val errPart = if (!errorClass.isNullOrBlank() || (errorReason.isNotBlank() && errorReason != "NONE")) {
                " | error=${errorClass ?: "ERR"}:$errorReason"
            } else {
                ""
            }
            return "[$eventType] uniqueWork=$uniqueWorkName | workId=$workId | scheduler=$schedulerType | " +
                "source=$triggerSource | policy=$existingWorkPolicy | state=$workState | attempt=$runAttemptCount | " +
                "durationMs=$durationMs | result=$resultStatus | constraints=$constraintsSummary | ts=$timestampMillis$errPart"
        }
    }

    val recordedSchedulerEvents = java.util.concurrent.CopyOnWriteArrayList<SchedulerDiagnosticRecord>()
    val schedulerRegisteredCount = java.util.concurrent.atomic.AtomicInteger(0)
    val schedulerUpdatedCount = java.util.concurrent.atomic.AtomicInteger(0)
    val schedulerTriggeredCount = java.util.concurrent.atomic.AtomicInteger(0)
    val schedulerStartedCount = java.util.concurrent.atomic.AtomicInteger(0)
    val schedulerFinishedCount = java.util.concurrent.atomic.AtomicInteger(0)
    val schedulerFailedCount = java.util.concurrent.atomic.AtomicInteger(0)
    val schedulerCancelledCount = java.util.concurrent.atomic.AtomicInteger(0)
    val schedulerRecoveredCount = java.util.concurrent.atomic.AtomicInteger(0)
    val schedulerDuplicatePreventedCount = java.util.concurrent.atomic.AtomicInteger(0)

    // Stage 5: Foreground Service Lifecycle Instrumentation
    data class ServiceLifecycleDiagnosticRecord(
        val eventType: String,
        val timestampMillis: Long = System.currentTimeMillis(),
        val processSessionId: String = SystemDiagnosticTracker.processSessionId,
        val pid: Int = SystemDiagnosticTracker.currentPid,
        val startId: Int = -1,
        val triggerSource: String = "UNKNOWN",
        val transferId: String = "NONE",
        val maskedFileId: String = "NONE",
        val activeJobsCount: Int = 0,
        val pendingJobsCount: Int = 0,
        val dbStatus: String = "IDLE",
        val serviceDurationMs: Long = 0L,
        val stopReason: String = "NONE",
        val errorClass: String? = null,
        val serviceStatus: String = "ACTIVE"
    ) {
        val timestamp: Long get() = timestampMillis
        val processSession: String get() = processSessionId

        fun toForensicLogLine(): String {
            val safeErrorClass = errorClass?.takeIf { it.isNotBlank() } ?: "NONE"
            return "[SERVICE_LIFECYCLE] event=$eventType | ts=$timestampMillis | process_session=$processSessionId | " +
                "pid=$pid | start_id=$startId | trigger=$triggerSource | transfer_id=$transferId | " +
                "file_id=$maskedFileId | masked_file_id=$maskedFileId | active_jobs=$activeJobsCount | " +
                "pending_jobs=$pendingJobsCount | db_status=$dbStatus | duration_ms=$serviceDurationMs | " +
                "service_duration_ms=$serviceDurationMs | service_status=$serviceStatus | " +
                "stop_reason=$stopReason | error_class=$safeErrorClass"
        }
    }

    val recordedServiceLifecycleEvents = java.util.concurrent.CopyOnWriteArrayList<ServiceLifecycleDiagnosticRecord>()
    val serviceRequestedCount = java.util.concurrent.atomic.AtomicInteger(0)
    val serviceCreatedCount = java.util.concurrent.atomic.AtomicInteger(0)
    val serviceForegroundCount = java.util.concurrent.atomic.AtomicInteger(0)
    val serviceTransferStartedCount = java.util.concurrent.atomic.AtomicInteger(0)
    val serviceTransferFinishedCount = java.util.concurrent.atomic.AtomicInteger(0)
    val serviceIdleCount = java.util.concurrent.atomic.AtomicInteger(0)
    val serviceStopRequestedCount = java.util.concurrent.atomic.AtomicInteger(0)
    val serviceStoppedCount = java.util.concurrent.atomic.AtomicInteger(0)
    val serviceRestartedCount = java.util.concurrent.atomic.AtomicInteger(0)
    val serviceRecoveryStartedCount = java.util.concurrent.atomic.AtomicInteger(0)
    val serviceRecoveryFinishedCount = java.util.concurrent.atomic.AtomicInteger(0)
    val serviceStartFailedCount = java.util.concurrent.atomic.AtomicInteger(0)
    val serviceTimeoutCount = java.util.concurrent.atomic.AtomicInteger(0)
    val serviceInterruptedCount = java.util.concurrent.atomic.AtomicInteger(0)
    val memoryTrimEventsCount = java.util.concurrent.atomic.AtomicInteger(0)

    private val DIAGNOSTIC_URI_REDACT_REGEX = Regex("""(?:content|file)://[^\s|,;\]]+""")
    private val EXIT_SUBREASON_REGEX = Regex("""subreason=([^\s,)]+)""", RegexOption.IGNORE_CASE)

    /**
     * Tahap 6 — Rekaman profil eksekusi CPU vs Wall-Clock vs I/O Wait beserta delta RAM (Sebelum vs Sesudah).
     */
    data class CpuAndMemoryProfileRecord(
        val operationName: String,
        val componentName: String,
        val startTimeMillis: Long,
        val finishTimeMillis: Long,
        val wallDurationMs: Long,
        val threadCpuDurationMs: Long,
        val processCpuDurationMs: Long,
        val ioWaitDurationMs: Long,
        val itemsProcessed: Int,
        val resultStatus: String,
        val beforeMemory: MemorySnapshotReport,
        val afterMemory: MemorySnapshotReport
    ) {
        val javaHeapDeltaBytes: Long
            get() = afterMemory.javaHeapUsedBytes - beforeMemory.javaHeapUsedBytes
        val nativeHeapDeltaBytes: Long
            get() = afterMemory.nativeHeapAllocatedBytes - beforeMemory.nativeHeapAllocatedBytes
        val totalPssDeltaKb: Int
            get() = if (beforeMemory.totalPssKb >= 0 && afterMemory.totalPssKb >= 0) {
                afterMemory.totalPssKb - beforeMemory.totalPssKb
            } else {
                0
            }

        fun toForensicLogLine(): String {
            return "[STAGE6_PROFILE] op=$operationName | component=$componentName | status=$resultStatus | " +
                "items=$itemsProcessed | start_ts=$startTimeMillis | finish_ts=$finishTimeMillis | " +
                "wall_ms=$wallDurationMs | thread_cpu_ms=$threadCpuDurationMs | proc_cpu_ms=$processCpuDurationMs | " +
                "io_wait_ms=$ioWaitDurationMs | java_before_kb=${beforeMemory.javaHeapUsedBytes / 1024} | " +
                "java_after_kb=${afterMemory.javaHeapUsedBytes / 1024} | java_delta_kb=${javaHeapDeltaBytes / 1024} | " +
                "peak_java_kb=${afterMemory.peakJavaHeapBytes / 1024} | native_alloc_kb=${afterMemory.nativeHeapAllocatedBytes / 1024} | " +
                "total_pss_kb=${afterMemory.totalPssKb} | dalvik_pss_kb=${afterMemory.dalvikPssKb} | " +
                "native_pss_kb=${afterMemory.nativePssKb} | other_pss_kb=${afterMemory.otherPssKb}"
        }
    }

    val recordedProfileRecords = java.util.concurrent.CopyOnWriteArrayList<CpuAndMemoryProfileRecord>()

    data class ActiveScanSession(
        val scanId: Long,
        val parentScanId: Long?,
        val type: String,
        val source: String,
        val startTimeMillis: Long,
        val startElapsedRealtime: Long,
        val targetSummary: String = ""
    )

    data class ProcessExitDiagnosticRecord(
        val pid: Int,
        val processName: String,
        val reasonCode: Int,
        val reasonName: String,
        val subReason: String,
        val status: Int,
        val importance: Int,
        val pssKb: Long,
        val rssKb: Long,
        val timestampMillis: Long,
        val description: String
    ) {
        fun toFormattedLogLine(): String {
            val pssStr = if (pssKb > 0L) "${pssKb / 1024}MB(${pssKb}KB)" else "NOT_AVAILABLE"
            val rssStr = if (rssKb > 0L) "${rssKb / 1024}MB(${rssKb}KB)" else "NOT_AVAILABLE"
            return "[PROCESS_EXIT] exit_ts=$timestampMillis pid=$pid process=$processName reason=$reasonName($reasonCode) subreason=$subReason status=$status importance=$importance last_pss=$pssStr last_rss=$rssStr desc=$description"
        }
    }

    private val noisyEventsExcludedFromTelegramLog = setOf(
        "SAF_SCAN_STARTED",
        "SAF_SCAN_COMPLETED",
        "SCAN_COORDINATOR",
        "SCAN_STARTED",
        "SCAN_COMPLETED",
        "SCAN_REQUESTED",
        "SCAN_MERGED",
        "SCAN_QUEUED",
        "SCAN_START",
        "SCAN_FINISH",
        "SCAN_FINISHED",
        "SCAN_FAILED",
        "SCAN_CANCELLED",
        "SCAN_RECURSIVE_PREVENTED",
        "SCAN_CONCURRENCY",
        "SCAN_DURATION",
        "SCAN_DUPLICATE_TRIGGER",
        "SCHEDULER_REGISTERED",
        "SCHEDULER_UPDATED",
        "SCHEDULER_TRIGGERED",
        "SCHEDULER_STARTED",
        "SCHEDULER_FINISHED",
        "SCHEDULER_CANCELLED",
        "SCHEDULER_RECOVERED",
        "SCHEDULER_DUPLICATE_PREVENTED",
        "MEMORY_USAGE",
        "MEMORY",
        "PROCESS_EXIT",
        "SERVICE_LIFECYCLE",
        "SERVICE_REQUESTED",
        "SERVICE_CREATED",
        "SERVICE_CREATE",
        "SERVICE_START_COMMAND",
        "SERVICE_FOREGROUND",
        "SERVICE_FOREGROUND_ENTER",
        "SERVICE_TRANSFER_STARTED",
        "SERVICE_TRANSFER_FINISHED",
        "SERVICE_IDLE",
        "SERVICE_TASK_REMOVED",
        "SERVICE_DESTROY",
        "SERVICE_RECOVERY_STARTED",
        "SERVICE_RECOVERY_FINISHED",
        "SERVICE_TIMEOUT",
        "SERVICE_INTERRUPTED",
        "PERFORMANCE",
        "ANR_DIAGNOSTICS",
        "ACTIVE_WORKERS",
        "ACTIVE_COROUTINES",
        "BACKGROUND_SERVICE_STATE",
        "WORKER_RESTARTED",
        "SERVICE_RESTARTED",
        "PROCESS_RECOVERY",
        "ANR_RELATED_WARNING",
        "FILE_DISCOVERED",
        "FILE_SKIPPED",
        "FILE_ENQUEUED",
        "AUTO_QUEUE_TRIGGERED",
        "AUTO_UPLOAD_STARTED",
        "AUTO_UPLOAD_RETRY_SCHEDULED",
        "AUTO_UPLOAD_COMPLETED",
        "WORK_SCHEDULED",
        "SERVICE_START_REQUESTED",
        "SERVICE_STARTED",
        "SERVICE_STOPPED",
        "SERVICE_STOP_REQUESTED",
        "SERVICE_ON_DESTROY",
        "PROCESS_RESTART_RECOVERY",
        "STANDBY_NOTIFICATION_RESTORED",
        "OBSERVER_REGISTERED",
        "OBSERVER_EVENT_RECEIVED",
        "RECONCILIATION_STARTED",
        "RECONCILIATION_COMPLETED",
        "STANDBY_HEARTBEAT"
    )

    private val highFrequencyBoundedEventTypes = setOf(
        "FILE_DISCOVERED",
        "FILE_SKIPPED",
        "FILE_ENQUEUED",
        "MEMORY_USAGE",
        "MEMORY",
        "PERFORMANCE",
        "ACTIVE_COROUTINES",
        "ACTIVE_WORKERS",
        "SCAN_DURATION",
        "SCAN_REQUESTED",
        "SCAN_START",
        "SCAN_FINISH",
        "SCAN_STARTED",
        "SCAN_COMPLETED",
        "SCAN_COORDINATOR",
        "SCAN_CONCURRENCY",
        "SCAN_QUEUED",
        "SCAN_MERGED",
        "SAF_SCAN_STARTED",
        "SAF_SCAN_COMPLETED",
        "RECONCILIATION_STARTED",
        "RECONCILIATION_COMPLETED",
        "OBSERVER_REGISTERED",
        "OBSERVER_EVENT_RECEIVED",
        "SCHEDULER_REGISTERED",
        "SCHEDULER_UPDATED",
        "SCHEDULER_TRIGGERED",
        "SCHEDULER_STARTED",
        "SCHEDULER_FINISHED",
        "SCHEDULER_DUPLICATE_PREVENTED",
        "SERVICE_REQUESTED",
        "SERVICE_CREATED",
        "SERVICE_CREATE",
        "SERVICE_START_COMMAND",
        "SERVICE_FOREGROUND",
        "SERVICE_FOREGROUND_ENTER",
        "SERVICE_TRANSFER_STARTED",
        "SERVICE_TRANSFER_FINISHED",
        "SERVICE_IDLE",
        "SERVICE_STOP_REQUESTED",
        "SERVICE_STOPPED",
        "SERVICE_DESTROY",
        "BACKGROUND_SERVICE_STATE",
        "WORK_SCHEDULED",
        "WORKER_RESTARTED",
        "AUTO_UPLOAD_STARTED",
        "AUTO_UPLOAD_COMPLETED"
    )

    private val persistedDiagnosticCooldowns = java.util.concurrent.ConcurrentHashMap<String, Long>()

    @Volatile var lastObserverEventTimestamp: Long = 0L
    @Volatile var lastScanTimestamp: Long = 0L
    @Volatile var lastReconciliationTimestamp: Long = 0L
    @Volatile var totalFilesDiscovered: Int = 0
    @Volatile var totalFilesEnqueued: Int = 0
    @Volatile var totalFilesSkipped: Int = 0
    @Volatile var lastFailureReason: String? = null
    @Volatile var schedulingFailed: Boolean = false

    // Metrik forensik RAM, ANR, Pemindaian & Konkurensi
    @Volatile var baselineJavaHeapBytes: Long = 0L
    @Volatile var lastJavaHeapUsedBytes: Long = 0L
    @Volatile var lastJavaHeapMaxBytes: Long = 0L
    @Volatile var lastJavaHeapFreeBytes: Long = 0L
    @Volatile var peakJavaHeapUsedBytes: Long = 0L
    @Volatile var lastNativeHeapAllocatedBytes: Long = 0L
    @Volatile var lastNativeHeapSizeBytes: Long = 0L
    @Volatile var lastNativeHeapFreeBytes: Long = 0L
    @Volatile var peakNativeHeapAllocatedBytes: Long = 0L
    @Volatile var lastTotalPssKb: Int = -1
    @Volatile var lastDalvikPssKb: Int = -1
    @Volatile var lastNativePssKb: Int = -1
    @Volatile var lastOtherPssKb: Int = -1
    @Volatile var lastTotalPrivateDirtyKb: Int = -1
    @Volatile var lastMemoryGrowthBytes: Long = 0L
    @Volatile var lastScanDurationMs: Long = 0L
    @Volatile var duplicateScanTriggersSuppressed: Int = 0
    @Volatile var activeWorkersCount: Int = 0
    @Volatile var activeCoroutinesCount: Int = 0
    @Volatile var anrWarningsCount: Int = 0

    data class MemorySnapshotReport(
        val stage: String,
        val javaHeapUsedBytes: Long,
        val javaHeapMaxBytes: Long,
        val nativeHeapAllocatedBytes: Long,
        val peakJavaHeapBytes: Long,
        val memoryGrowthBytes: Long,
        val javaHeapFreeBytes: Long = (javaHeapMaxBytes - javaHeapUsedBytes).coerceAtLeast(0L),
        val nativeHeapSizeBytes: Long = 0L,
        val nativeHeapFreeBytes: Long = 0L,
        val totalPssKb: Int = -1,
        val dalvikPssKb: Int = -1,
        val nativePssKb: Int = -1,
        val otherPssKb: Int = -1,
        val totalPrivateDirtyKb: Int = -1,
        val processSessionId: String = SystemDiagnosticTracker.processSessionId,
        val pid: Int = SystemDiagnosticTracker.currentPid,
        val timestampMillis: Long = System.currentTimeMillis()
    ) {
        val javaHeapUsedMb: Long
            get() = javaHeapUsedBytes / (1024 * 1024)
        val javaHeapMaxMb: Long
            get() = (javaHeapMaxBytes / (1024 * 1024)).coerceAtLeast(1L)

        fun toForensicLogString(componentName: String): String {
            fun fmtKb(kb: Int): String = if (kb >= 0) "${kb / 1024}MB(${kb}KB)" else "NOT_AVAILABLE"
            fun fmtBytes(bytes: Long): String = if (bytes >= 0L) "${bytes / (1024 * 1024)}MB(${bytes / 1024}KB)" else "NOT_AVAILABLE"
            return "[MEMORY] stage=$stage | component=$componentName | process_session=$processSessionId | pid=$pid | " +
                "TOTAL_PSS=${fmtKb(totalPssKb)} | DALVIK_PSS=${fmtKb(dalvikPssKb)} | NATIVE_PSS=${fmtKb(nativePssKb)} | " +
                "OTHER_PSS=${fmtKb(otherPssKb)} | TOTAL_PRIVATE_DIRTY=${fmtKb(totalPrivateDirtyKb)} | " +
                "JAVA_HEAP_USED=${fmtBytes(javaHeapUsedBytes)} | JAVA_HEAP_MAX=${fmtBytes(javaHeapMaxBytes)} | " +
                "JAVA_HEAP_FREE=${fmtBytes(javaHeapFreeBytes)} | NATIVE_HEAP_ALLOCATED=${fmtBytes(nativeHeapAllocatedBytes)} | " +
                "NATIVE_HEAP_SIZE=${fmtBytes(nativeHeapSizeBytes)} | NATIVE_HEAP_FREE=${fmtBytes(nativeHeapFreeBytes)} | " +
                "PEAK_JAVA_HEAP=${fmtBytes(peakJavaHeapBytes)} | javaUsed=${javaHeapUsedMb}MB/${javaHeapMaxMb}MB | " +
                "native=${nativeHeapAllocatedBytes / (1024 * 1024)}MB | peak=${peakJavaHeapBytes / (1024 * 1024)}MB | " +
                "growth=${memoryGrowthBytes / 1024}KB | ts=$timestampMillis"
        }
    }

    /**
     * Menyaring token rahasia dan menyamarkan URI pribadi (SAF / MediaStore / file) menggunakan hash pendek
     * agar tidak membocorkan nama folder atau path pribadi pengguna di dalam log diagnosis.
     */
    fun maskSafUrisAndSecrets(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        val secretCleaned = SecureTokenStore.redactSecrets(raw)
        if (!secretCleaned.contains("://")) return secretCleaned
        return secretCleaned.replace(DIAGNOSTIC_URI_REDACT_REGEX) { match ->
            val uriStr = match.value
            val hashSuffix = runCatching {
                val digest = java.security.MessageDigest.getInstance("SHA-256").digest(uriStr.toByteArray(Charsets.UTF_8))
                com.example.backup.IntegrityChecker.bytesToHex(digest, 4)
            }.getOrDefault("redacted")
            val scheme = uriStr.substringBefore("://", "uri")
            "$scheme://[REDACTED_URI:$hashSuffix]"
        }
    }

    fun currentActiveWorkersCount(): Int = activeWorkersCount.coerceAtLeast(0)

    fun currentActiveScansCount(): Int = activeScanCounter.get().coerceAtLeast(0)

    @Volatile
    private var lastPssSampleAtMs: Long = 0L

    fun getActiveScansSnapshot(): List<ActiveScanSession> = activeScansMap.values.sortedBy { it.scanId }

    fun captureMemorySnapshot(stage: String, includeDetailedPss: Boolean = false): MemorySnapshotReport {
        val runtime = Runtime.getRuntime()
        val usedJava = (runtime.totalMemory() - runtime.freeMemory()).coerceAtLeast(0L)
        val maxJava = runtime.maxMemory().coerceAtLeast(usedJava)
        val freeJava = (maxJava - usedJava).coerceAtLeast(0L)
        val nativeAlloc = runCatching { android.os.Debug.getNativeHeapAllocatedSize() }.getOrDefault(-1L)
        val nativeSize = runCatching { android.os.Debug.getNativeHeapSize() }.getOrDefault(-1L)
        val nativeFree = runCatching { android.os.Debug.getNativeHeapFreeSize() }.getOrDefault(-1L)

        var totalPss = lastTotalPssKb
        var dalvikPss = lastDalvikPssKb
        var nativePss = lastNativePssKb
        var otherPss = lastOtherPssKb
        var totalPrivateDirty = lastTotalPrivateDirtyKb
        val isRobolectric = Build.FINGERPRINT.equals("robolectric", ignoreCase = true)
        val isMainThreadOnDevice = android.os.Looper.myLooper() == android.os.Looper.getMainLooper() && !isRobolectric
        val nowMs = System.currentTimeMillis()
        // Debug.getMemoryInfo melakukan IPC mahal; hanya panggil saat diminta eksplisit, Robolectric, atau tiap >= 5 menit.
        val pssIntervalDue = isRobolectric || includeDetailedPss || totalPss <= 0 || (nowMs - lastPssSampleAtMs) >= 300_000L
        if (isMainThreadOnDevice) {
            if (pssIntervalDue) {
                lastPssSampleAtMs = nowMs
                diagnosticScope.launch {
                    runCatching {
                        val memInfo = android.os.Debug.MemoryInfo()
                        android.os.Debug.getMemoryInfo(memInfo)
                        lastTotalPssKb = memInfo.totalPss
                        lastDalvikPssKb = memInfo.dalvikPss
                        lastNativePssKb = memInfo.nativePss
                        lastOtherPssKb = memInfo.otherPss
                        lastTotalPrivateDirtyKb = memInfo.totalPrivateDirty
                    }
                }
            }
        } else if (pssIntervalDue) {
            lastPssSampleAtMs = nowMs
            runCatching {
                val memInfo = android.os.Debug.MemoryInfo()
                android.os.Debug.getMemoryInfo(memInfo)
                totalPss = memInfo.totalPss
                dalvikPss = memInfo.dalvikPss
                nativePss = memInfo.nativePss
                otherPss = memInfo.otherPss
                totalPrivateDirty = memInfo.totalPrivateDirty
                lastTotalPssKb = totalPss
                lastDalvikPssKb = dalvikPss
                lastNativePssKb = nativePss
                lastOtherPssKb = otherPss
                lastTotalPrivateDirtyKb = totalPrivateDirty
            }
        }

        if (baselineJavaHeapBytes <= 0L) {
            baselineJavaHeapBytes = usedJava
        }
        lastJavaHeapUsedBytes = usedJava
        lastJavaHeapMaxBytes = maxJava
        lastJavaHeapFreeBytes = freeJava
        if (usedJava > peakJavaHeapUsedBytes) {
            peakJavaHeapUsedBytes = usedJava
        }
        val safeNativeAlloc = nativeAlloc.coerceAtLeast(0L)
        lastNativeHeapAllocatedBytes = safeNativeAlloc
        lastNativeHeapSizeBytes = nativeSize.coerceAtLeast(0L)
        lastNativeHeapFreeBytes = nativeFree.coerceAtLeast(0L)
        if (safeNativeAlloc > peakNativeHeapAllocatedBytes) {
            peakNativeHeapAllocatedBytes = safeNativeAlloc
        }

        val growth = usedJava - baselineJavaHeapBytes
        lastMemoryGrowthBytes = growth
        return MemorySnapshotReport(
            stage = stage,
            javaHeapUsedBytes = usedJava,
            javaHeapMaxBytes = maxJava,
            nativeHeapAllocatedBytes = safeNativeAlloc,
            peakJavaHeapBytes = peakJavaHeapUsedBytes,
            memoryGrowthBytes = growth,
            javaHeapFreeBytes = freeJava,
            nativeHeapSizeBytes = nativeSize,
            nativeHeapFreeBytes = nativeFree,
            totalPssKb = totalPss,
            dalvikPssKb = dalvikPss,
            nativePssKb = nativePss,
            otherPssKb = otherPss,
            totalPrivateDirtyKb = totalPrivateDirty,
            processSessionId = processSessionId,
            pid = currentPid
        )
    }

    fun recordMemorySnapshot(
        context: Context?,
        stage: String,
        componentName: String = "MemoryMonitor"
    ): MemorySnapshotReport {
        val snap = captureMemorySnapshot(stage, includeDetailedPss = false)
        val detailsLine = snap.toForensicLogString(componentName)
        record(
            context = context,
            eventType = "MEMORY_USAGE",
            componentName = componentName,
            status = "OK",
            details = detailsLine
        )
        return snap
    }

    fun recordMemoryTrimEvent(
        context: Context?,
        level: Int,
        componentName: String = "ServiceLocator"
    ): MemorySnapshotReport {
        val trimCount = memoryTrimEventsCount.incrementAndGet()
        val snap = captureMemorySnapshot("TRIM_MEMORY_LEVEL_$level", includeDetailedPss = true)
        val detailsLine = "${snap.toForensicLogString(componentName)} | trim_level=$level | trim_count=$trimCount"
        record(
            context = context,
            eventType = "MEMORY_USAGE",
            componentName = componentName,
            status = "TRIM_MEMORY_$level",
            details = detailsLine
        )
        return snap
    }

    /**
     * Mengukur waktu eksekusi CPU (Thread CPU & Process CPU), Wall-clock, I/O wait, serta delta memori RAM
     * sebelum dan sesudah suatu operasi untuk profil performa Tahap 6.
     */
    suspend fun <T> profileSuspendOperation(
        context: Context?,
        operationName: String,
        componentName: String = "Stage6Profiler",
        itemsCountExtractor: ((T) -> Int)? = null,
        block: suspend () -> T
    ): Pair<T, CpuAndMemoryProfileRecord> {
        val beforeMem = captureMemorySnapshot("${operationName}_BEFORE")
        val startWallMillis = System.currentTimeMillis()
        val startElapsed = SystemClock.elapsedRealtime()
        val startThreadCpuNs = runCatching { android.os.Debug.threadCpuTimeNanos() }.getOrDefault(-1L)
        val startThreadCpuMs = runCatching { SystemClock.currentThreadTimeMillis() }.getOrDefault(0L)
        val startProcCpuMs = runCatching { android.os.Process.getElapsedCpuTime() }.getOrDefault(0L)
        var status = "SUCCESS"
        var itemsProcessed = 0
        try {
            val result = block()
            itemsProcessed = itemsCountExtractor?.invoke(result) ?: 0
            val finishWallMillis = System.currentTimeMillis()
            val wallDurationMs = (SystemClock.elapsedRealtime() - startElapsed).coerceAtLeast(0L)
            val threadCpuMs = if (startThreadCpuNs >= 0L) {
                val endNs = runCatching { android.os.Debug.threadCpuTimeNanos() }.getOrDefault(startThreadCpuNs)
                ((endNs - startThreadCpuNs) / 1_000_000L).coerceAtLeast(0L)
            } else {
                (runCatching { SystemClock.currentThreadTimeMillis() }.getOrDefault(startThreadCpuMs) - startThreadCpuMs).coerceAtLeast(0L)
            }
            val procCpuMs = (runCatching { android.os.Process.getElapsedCpuTime() }.getOrDefault(startProcCpuMs) - startProcCpuMs).coerceAtLeast(0L)
            val effectiveCpuMs = maxOf(threadCpuMs, procCpuMs).coerceAtMost(wallDurationMs.coerceAtLeast(threadCpuMs))
            val ioWaitMs = (wallDurationMs - effectiveCpuMs).coerceAtLeast(0L)
            val afterMem = captureMemorySnapshot("${operationName}_AFTER")
            val profile = CpuAndMemoryProfileRecord(
                operationName = operationName,
                componentName = componentName,
                startTimeMillis = startWallMillis,
                finishTimeMillis = finishWallMillis,
                wallDurationMs = wallDurationMs,
                threadCpuDurationMs = threadCpuMs,
                processCpuDurationMs = procCpuMs,
                ioWaitDurationMs = ioWaitMs,
                itemsProcessed = itemsProcessed,
                resultStatus = status,
                beforeMemory = beforeMem,
                afterMemory = afterMem
            )
            synchronized(eventsListLock) {
                recordedProfileRecords.add(0, profile)
                while (recordedProfileRecords.size > 40) {
                    recordedProfileRecords.removeAt(recordedProfileRecords.lastIndex)
                }
            }
            record(
                context = context,
                eventType = "PERFORMANCE",
                componentName = componentName,
                status = status,
                details = profile.toForensicLogLine()
            )
            return result to profile
        } catch (t: Throwable) {
            status = "FAILED:${t.javaClass.simpleName}"
            val finishWallMillis = System.currentTimeMillis()
            val wallDurationMs = (SystemClock.elapsedRealtime() - startElapsed).coerceAtLeast(0L)
            val threadCpuMs = (runCatching { SystemClock.currentThreadTimeMillis() }.getOrDefault(startThreadCpuMs) - startThreadCpuMs).coerceAtLeast(0L)
            val procCpuMs = (runCatching { android.os.Process.getElapsedCpuTime() }.getOrDefault(startProcCpuMs) - startProcCpuMs).coerceAtLeast(0L)
            val afterMem = captureMemorySnapshot("${operationName}_FAILED")
            val profile = CpuAndMemoryProfileRecord(
                operationName = operationName,
                componentName = componentName,
                startTimeMillis = startWallMillis,
                finishTimeMillis = finishWallMillis,
                wallDurationMs = wallDurationMs,
                threadCpuDurationMs = threadCpuMs,
                processCpuDurationMs = procCpuMs,
                ioWaitDurationMs = (wallDurationMs - threadCpuMs).coerceAtLeast(0L),
                itemsProcessed = itemsProcessed,
                resultStatus = status,
                beforeMemory = beforeMem,
                afterMemory = afterMem
            )
            synchronized(eventsListLock) {
                recordedProfileRecords.add(0, profile)
                while (recordedProfileRecords.size > 40) {
                    recordedProfileRecords.removeAt(recordedProfileRecords.lastIndex)
                }
            }
            record(
                context = context,
                eventType = "PERFORMANCE",
                componentName = componentName,
                status = status,
                details = profile.toForensicLogLine(),
                exceptionClass = t.javaClass.simpleName
            )
            throw t
        }
    }

    /**
     * Bagian C: Diagnosis Penyebab Aplikasi Mati (ApplicationExitInfo, Android 11+ / API 30+).
     * Memeriksa alasan berhentinya proses pada sesi sebelumnya tanpa menduplikasi entri yang sudah dicatat.
     */
    fun inspectAndRecordProcessExits(context: Context): List<ProcessExitDiagnosticRecord> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            return emptyList()
        }
        return runCatching {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? android.app.ActivityManager
                ?: return@runCatching emptyList()
            val exitInfos = am.getHistoricalProcessExitReasons(context.packageName, 0, 10)
            if (exitInfos.isEmpty()) {
                return@runCatching emptyList()
            }

            val prefs = context.getSharedPreferences("forensic_diag_prefs", Context.MODE_PRIVATE)
            val seenSet = prefs.getStringSet("seen_exit_keys", emptySet())?.toMutableSet() ?: mutableSetOf()
            val newlyRecorded = mutableListOf<ProcessExitDiagnosticRecord>()

            for (info in exitInfos) {
                val reasonName = mapExitReasonToName(info.reason)
                val subReason = extractExitSubReason(info)
                val safeDesc = maskSafUrisAndSecrets(info.description ?: "NONE")
                val rec = ProcessExitDiagnosticRecord(
                    pid = info.pid,
                    processName = info.processName ?: context.packageName,
                    reasonCode = info.reason,
                    reasonName = reasonName,
                    subReason = subReason,
                    status = info.status,
                    importance = info.importance,
                    pssKb = info.pss,
                    rssKb = info.rss,
                    timestampMillis = info.timestamp,
                    description = safeDesc
                )
                synchronized(eventsListLock) {
                    if (lastRecordedProcessExits.none { it.pid == rec.pid && it.timestampMillis == rec.timestampMillis && it.reasonCode == rec.reasonCode }) {
                        lastRecordedProcessExits.add(rec)
                        while (lastRecordedProcessExits.size > 25) {
                            lastRecordedProcessExits.removeAt(0)
                        }
                    }
                }
                val uniqueKey = "${rec.pid}_${rec.timestampMillis}_${rec.reasonCode}"
                if (uniqueKey !in seenSet) {
                    seenSet.add(uniqueKey)
                    newlyRecorded.add(rec)
                    val formatted = rec.toFormattedLogLine()
                    record(
                        context = context,
                        eventType = "PROCESS_EXIT",
                        componentName = "ProcessExitMonitor",
                        status = reasonName,
                        details = formatted
                    )
                    val isGenuineKill = isGenuineKillExitRecord(rec)
                    if (isGenuineKill) {
                        val ageMs = System.currentTimeMillis() - rec.timestampMillis
                        if (ageMs in 0L..(12 * 60 * 60_000L) && rec.timestampMillis > lastDetectedAbnormalProcessKillAtMs) {
                            lastDetectedAbnormalProcessKillAtMs = rec.timestampMillis
                        }
                        if (rec.reasonName != "REASON_USER_STOPPED") {
                            logToActivityLoggerAsync(
                                context = context,
                                level = "WARN",
                                category = com.example.logging.ActivityLogger.CATEGORY_PROCESS_EXIT,
                                title = "[PROCESS_EXIT] ${rec.reasonName} (PID ${rec.pid})",
                                message = formatted
                            )
                        }
                    }
                }
            }
            while (seenSet.size > 100) {
                val first = seenSet.firstOrNull() ?: break
                seenSet.remove(first)
            }
            prefs.edit().putStringSet("seen_exit_keys", seenSet).apply()
            newlyRecorded
        }.getOrElse { err ->
            record(
                context = context,
                eventType = "PROCESS_EXIT",
                componentName = "ProcessExitMonitor",
                status = "ERROR",
                details = "[PROCESS_EXIT] Gagal membaca ApplicationExitInfo: ${err.javaClass.simpleName}: ${err.message}",
                exceptionClass = err.javaClass.simpleName
            )
            emptyList()
        }
    }

    fun isGenuineKillExitRecord(rec: ProcessExitDiagnosticRecord): Boolean {
        return rec.reasonName in setOf(
            "REASON_ANR",
            "REASON_LOW_MEMORY",
            "REASON_CRASH",
            "REASON_CRASH_NATIVE",
            "REASON_EXCESSIVE_RESOURCE_USAGE",
            "REASON_SIGNALED",
            "REASON_INITIALIZATION_FAILURE",
            "REASON_USER_STOPPED"
        )
    }

    private fun mapExitReasonToName(reason: Int): String = when (reason) {
        1 -> "REASON_EXIT_SELF"
        2 -> "REASON_SIGNALED"
        3 -> "REASON_LOW_MEMORY"
        4 -> "REASON_CRASH"
        5 -> "REASON_CRASH_NATIVE"
        6 -> "REASON_ANR"
        7 -> "REASON_INITIALIZATION_FAILURE"
        8 -> "REASON_PERMISSION_CHANGE"
        9 -> "REASON_EXCESSIVE_RESOURCE_USAGE"
        10 -> "REASON_USER_REQUESTED"
        11 -> "REASON_USER_STOPPED"
        12 -> "REASON_DEPENDENCY_DIED"
        13 -> "REASON_OTHER"
        14 -> "REASON_FREEZER"
        15 -> "REASON_PACKAGE_STATE_CHANGE"
        16 -> "REASON_PACKAGE_UPDATED"
        else -> "REASON_UNKNOWN"
    }

    private fun extractExitSubReason(info: Any): String {
        return runCatching {
            val method = info.javaClass.getMethod("getSubReason")
            val subCode = method.invoke(info) as? Int
            if (subCode != null) "SUBREASON_$subCode" else "NOT_AVAILABLE"
        }.getOrElse {
            val rawStr = runCatching { info.toString() }.getOrDefault("")
            val match = EXIT_SUBREASON_REGEX.find(rawStr)
            match?.groupValues?.getOrNull(1) ?: "NOT_AVAILABLE"
        }
    }

    /**
     * Bagian D & Tahap 5 (Bagian Q): Diagnosis Siklus Hidup Foreground Service ([SERVICE_LIFECYCLE]).
     */
    fun maskFileOrTransferId(rawId: String?): String {
        if (rawId.isNullOrBlank() || rawId == "NONE") return "NONE"
        val cleaned = maskSafUrisAndSecrets(rawId)
        if (cleaned.length <= 16 && !cleaned.contains('/') && !cleaned.contains(':')) {
            return cleaned
        }
        val hashSuffix = runCatching {
            val digest = java.security.MessageDigest.getInstance("SHA-256").digest(rawId.toByteArray(Charsets.UTF_8))
            com.example.backup.IntegrityChecker.bytesToHex(digest, 4)
        }.getOrDefault("masked")
        return "fid_$hashSuffix"
    }

    fun recordServiceLifecycle(
        context: Context?,
        event: String,
        startId: Int = -1,
        trigger: String = "UNKNOWN",
        serviceStatus: String = "ACTIVE",
        stopReason: String = "NONE",
        exceptionClass: String? = null,
        transferId: String = "NONE",
        maskedFileId: String = "NONE",
        activeJobsCount: Int = 0,
        pendingJobsCount: Int = 0,
        dbStatus: String = "IDLE",
        serviceDurationMs: Long = 0L
    ) {
        val now = System.currentTimeMillis()
        val pid = currentPid
        val safeTrigger = maskSafUrisAndSecrets(trigger).ifBlank { "UNKNOWN" }
        val safeStopReason = maskSafUrisAndSecrets(stopReason).ifBlank { "NONE" }
        val safeTransferId = maskFileOrTransferId(transferId)
        val safeMaskedFileId = maskFileOrTransferId(if (maskedFileId == "NONE") transferId else maskedFileId)
        val safeDbStatus = maskSafUrisAndSecrets(dbStatus).ifBlank { "IDLE" }

        when (event) {
            "SERVICE_REQUESTED", "SERVICE_START_REQUESTED" -> serviceRequestedCount.incrementAndGet()
            "SERVICE_CREATED", "SERVICE_CREATE" -> serviceCreatedCount.incrementAndGet()
            "SERVICE_FOREGROUND", "SERVICE_FOREGROUND_ENTER" -> serviceForegroundCount.incrementAndGet()
            "SERVICE_TRANSFER_STARTED" -> serviceTransferStartedCount.incrementAndGet()
            "SERVICE_TRANSFER_FINISHED" -> serviceTransferFinishedCount.incrementAndGet()
            "SERVICE_IDLE" -> serviceIdleCount.incrementAndGet()
            "SERVICE_STOP_REQUESTED" -> serviceStopRequestedCount.incrementAndGet()
            "SERVICE_STOPPED", "SERVICE_DESTROY" -> serviceStoppedCount.incrementAndGet()
            "SERVICE_RESTARTED" -> serviceRestartedCount.incrementAndGet()
            "SERVICE_RECOVERY_STARTED" -> serviceRecoveryStartedCount.incrementAndGet()
            "SERVICE_RECOVERY_FINISHED" -> serviceRecoveryFinishedCount.incrementAndGet()
            "SERVICE_START_FAILED" -> serviceStartFailedCount.incrementAndGet()
            "SERVICE_TIMEOUT" -> serviceTimeoutCount.incrementAndGet()
            "SERVICE_INTERRUPTED" -> serviceInterruptedCount.incrementAndGet()
        }

        val recordEntry = ServiceLifecycleDiagnosticRecord(
            eventType = event,
            timestampMillis = now,
            processSessionId = processSessionId,
            pid = pid,
            startId = startId,
            triggerSource = safeTrigger,
            transferId = safeTransferId,
            maskedFileId = safeMaskedFileId,
            activeJobsCount = activeJobsCount.coerceAtLeast(0),
            pendingJobsCount = pendingJobsCount.coerceAtLeast(0),
            dbStatus = safeDbStatus,
            serviceDurationMs = serviceDurationMs.coerceAtLeast(0L),
            stopReason = safeStopReason,
            errorClass = exceptionClass,
            serviceStatus = serviceStatus
        )
        synchronized(eventsListLock) {
            recordedServiceLifecycleEvents.add(0, recordEntry)
            while (recordedServiceLifecycleEvents.size > 60) {
                recordedServiceLifecycleEvents.removeAt(recordedServiceLifecycleEvents.lastIndex)
            }
        }

        val line = recordEntry.toForensicLogLine()
        record(
            context = context,
            eventType = event,
            componentName = "BackupForegroundService",
            status = serviceStatus,
            details = line,
            exceptionClass = exceptionClass
        )
        if (event in setOf("SERVICE_START_FAILED", "SERVICE_TIMEOUT", "SERVICE_INTERRUPTED")) {
            logToActivityLoggerAsync(
                context = context,
                level = "WARN",
                category = com.example.logging.ActivityLogger.CATEGORY_SERVICE_LIFECYCLE,
                title = "[SERVICE_LIFECYCLE] $event",
                message = line
            )
        }
    }

    /**
     * Bagian E & F: Diagnosis Pemindaian Lengkap & Deteksi Pemindaian Tumpang Tindih (Overlapping Scans).
     */
    fun recordScanRequested(
        context: Context?,
        triggerSource: String,
        scanType: String,
        parentScanId: Long? = null,
        details: String = ""
    ) {
        val now = System.currentTimeMillis()
        val safeDetails = maskSafUrisAndSecrets(details)
        val line = "[SCAN_REQUESTED] source=$triggerSource | type=$scanType | parent_scan_id=${parentScanId ?: "none"} | " +
            "active_scans=${activeScansMap.size} | details=$safeDetails | ts=$now"
        record(
            context = context,
            eventType = "SCAN_REQUESTED",
            componentName = "MediaDetectionAndScanner",
            status = "REQUESTED",
            details = line
        )
    }

    fun beginScanSession(
        context: Context?,
        triggerSource: String,
        scanType: String,
        parentScanId: Long? = null,
        targetSummary: String = ""
    ): Long {
        val scanId = scanIdGenerator.incrementAndGet()
        val now = System.currentTimeMillis()
        val elapsedNow = SystemClock.elapsedRealtime()
        val safeTarget = maskSafUrisAndSecrets(targetSummary)
        val session = ActiveScanSession(
            scanId = scanId,
            parentScanId = parentScanId,
            type = scanType,
            source = triggerSource,
            startTimeMillis = now,
            startElapsedRealtime = elapsedNow,
            targetSummary = safeTarget
        )
        activeScansMap[scanId] = session
        val currentActive = activeScanCounter.incrementAndGet()
        val maxActive = maxConcurrentScansObserved.updateAndGet { prev -> maxOf(prev, currentActive) }
        val activeSnapshot = activeScansMap.values.sortedBy { it.scanId }
        val activeCountAtStart = activeSnapshot.size
        val isOverlap = activeCountAtStart > 1
        if (isOverlap) {
            overlapEventsDetected.incrementAndGet()
        }

        val startLine = "[SCAN_START] scan_id=$scanId | parent_scan_id=${parentScanId ?: "none"} | " +
            "source=$triggerSource | type=$scanType | start_time=$now | active_scans=$activeCountAtStart | " +
            "overlap=$isOverlap | target=${safeTarget.ifBlank { "default" }}"
        record(
            context = context,
            eventType = "SCAN_START",
            componentName = "MediaDetectionAndScanner",
            status = "STARTED",
            details = startLine
        )

        if (isOverlap) {
            val concurrencyLine = "[SCAN_CONCURRENCY] scan_id=$scanId | overlap=true | " +
                "active_count_at_start=$activeCountAtStart | max_active_scans=$maxActive | " +
                "active_scan_ids=${activeSnapshot.map { it.scanId }} | " +
                "active_scan_types=${activeSnapshot.map { it.type }} | " +
                "active_sources=${activeSnapshot.map { it.source }}"
            record(
                context = context,
                eventType = "SCAN_CONCURRENCY",
                componentName = "ScanConcurrencyMonitor",
                status = "OVERLAP_DETECTED",
                details = concurrencyLine
            )
            logToActivityLoggerAsync(
                context = context,
                level = "WARN",
                category = com.example.logging.ActivityLogger.CATEGORY_SCAN_CONCURRENCY,
                title = "[SCAN_CONCURRENCY] Overlap Detected ($activeCountAtStart aktif)",
                message = concurrencyLine
            )
        }
        return scanId
    }

    fun endScanSession(
        context: Context?,
        scanId: Long,
        status: String,
        errorReason: String? = null,
        entriesExamined: Int = 0,
        filesFound: Int = 0,
        newCandidates: Int = 0,
        skippedKnown: Int = 0,
        foldersTraversed: Int = 0,
        maxSafDepth: Int = 0
    ) {
        val removed = activeScansMap.remove(scanId)
        val remainingActive = activeScanCounter.updateAndGet { cur -> (cur - 1).coerceAtLeast(0) }
        val finishTime = System.currentTimeMillis()
        val durationMs = if (removed != null) {
            (SystemClock.elapsedRealtime() - removed.startElapsedRealtime).coerceAtLeast(0L)
        } else {
            0L
        }
        lastScanDurationMs = durationMs
        lastScanTimestamp = finishTime

        val upperStatus = status.uppercase()
        val eventTag = when {
            upperStatus.contains("CANCEL") -> "SCAN_CANCELLED"
            upperStatus.contains("FAIL") || errorReason != null -> "SCAN_FAILED"
            else -> "SCAN_FINISH"
        }
        val safeErr = maskSafUrisAndSecrets(errorReason ?: "none")
        val parentIdStr = removed?.parentScanId?.toString() ?: "none"
        val sourceStr = removed?.source ?: "UNKNOWN"
        val typeStr = removed?.type ?: "UNKNOWN"
        val startTimeMillis = removed?.startTimeMillis ?: finishTime
        val finishLine = "[$eventTag] scan_id=$scanId | parent_scan_id=$parentIdStr | " +
            "source=$sourceStr | type=$typeStr | start_time=$startTimeMillis | " +
            "finish_time=$finishTime | duration_ms=$durationMs | status=$upperStatus | " +
            "entries_examined=$entriesExamined | files_found=$filesFound | new_candidates=$newCandidates | " +
            "skipped_known=$skippedKnown | folders_traversed=$foldersTraversed | max_saf_depth=$maxSafDepth | " +
            "active_scans_remaining=$remainingActive | error=$safeErr"

        record(
            context = context,
            eventType = eventTag,
            componentName = "MediaDetectionAndScanner",
            status = upperStatus,
            details = finishLine,
            exceptionClass = if (eventTag == "SCAN_FAILED") errorReason?.take(64) else null
        )
        if (eventTag == "SCAN_FAILED") {
            logToActivityLoggerAsync(
                context = context,
                level = "WARN",
                category = com.example.logging.ActivityLogger.CATEGORY_BACKGROUND_SCAN,
                title = "[$eventTag] #$scanId $typeStr (${durationMs}ms)",
                message = finishLine
            )
        }
    }

    /**
     * Bagian G: Diagnosis ANR & Operasi Lambat ([PERFORMANCE], [ANR_DIAGNOSTICS]) dengan android.os.Trace.
     */
    inline fun <T> traceSyncOperation(
        context: Context?,
        operationName: String,
        componentName: String = "SystemDiagnosticTracker",
        warnThresholdMs: Long = 500L,
        block: () -> T
    ): T {
        val traceLabel = "$componentName.$operationName".take(120)
        val isMainThread = runCatching {
            android.os.Looper.getMainLooper()?.thread === Thread.currentThread()
        }.getOrDefault(false)
        val startElapsed = SystemClock.elapsedRealtime()
        runCatching { android.os.Trace.beginSection(traceLabel) }
        return try {
            block()
        } finally {
            runCatching { android.os.Trace.endSection() }
            val elapsedMs = (SystemClock.elapsedRealtime() - startElapsed).coerceAtLeast(0L)
            recordOperationDuration(
                context = context,
                componentName = componentName,
                operationName = operationName,
                elapsedMs = elapsedMs,
                isMainThread = isMainThread,
                slowThresholdMs = warnThresholdMs
            )
        }
    }

    suspend inline fun <T> traceSuspendOperation(
        context: Context?,
        operationName: String,
        componentName: String = "SystemDiagnosticTracker",
        warnThresholdMs: Long = 1_000L,
        block: suspend () -> T
    ): T {
        val traceLabel = "$componentName.$operationName".take(120)
        val isMainThread = runCatching {
            android.os.Looper.getMainLooper()?.thread === Thread.currentThread()
        }.getOrDefault(false)
        val startElapsed = SystemClock.elapsedRealtime()
        runCatching { android.os.Trace.beginSection(traceLabel) }
        return try {
            block()
        } finally {
            runCatching { android.os.Trace.endSection() }
            val elapsedMs = (SystemClock.elapsedRealtime() - startElapsed).coerceAtLeast(0L)
            recordOperationDuration(
                context = context,
                componentName = componentName,
                operationName = operationName,
                elapsedMs = elapsedMs,
                isMainThread = isMainThread,
                slowThresholdMs = warnThresholdMs
            )
        }
    }

    fun recordOperationDuration(
        context: Context?,
        componentName: String,
        operationName: String,
        elapsedMs: Long,
        isMainThread: Boolean,
        slowThresholdMs: Long = 500L
    ) {
        val isMainThreadViolation = isMainThread && elapsedMs >= 150L
        val isSlowOp = elapsedMs >= slowThresholdMs
        if (!isMainThreadViolation && !isSlowOp) {
            return
        }
        val perfLine = "[PERFORMANCE] component=$componentName | op=${maskSafUrisAndSecrets(operationName)} | " +
            "duration_ms=$elapsedMs | main_thread=$isMainThread | threshold_ms=$slowThresholdMs | " +
            "process_session=$processSessionId | pid=$currentPid"
        record(
            context = context,
            eventType = "PERFORMANCE",
            componentName = componentName,
            status = "SLOW_OP",
            details = perfLine
        )
        recordAnrAuditStatus(
            context = context,
            componentName = componentName,
            operation = operationName,
            elapsedMs = elapsedMs,
            isWarning = isMainThreadViolation || elapsedMs >= 2_500L
        )
        if (isMainThreadViolation) {
            logToActivityLoggerAsync(
                context = context,
                level = "WARN",
                category = com.example.logging.ActivityLogger.CATEGORY_ANR_DIAGNOSTICS,
                title = "[ANR_DIAGNOSTICS] Main Thread Lambat (${elapsedMs}ms)",
                message = perfLine
            )
        }
    }

    fun recordActiveConcurrency(
        @Suppress("UNUSED_PARAMETER") context: Context?,
        activeWorkers: Int,
        activeCoroutines: Int,
        @Suppress("UNUSED_PARAMETER") componentName: String = "ConcurrencyMonitor"
    ) {
        activeWorkersCount = activeWorkers.coerceAtLeast(0)
        activeCoroutinesCount = activeCoroutines.coerceAtLeast(0)
    }

    fun recordAnrAuditStatus(
        context: Context?,
        componentName: String,
        operation: String,
        elapsedMs: Long,
        isWarning: Boolean = false
    ) {
        if (!isWarning) {
            return
        }
        anrWarningsCount++
        val safeOp = maskSafUrisAndSecrets(operation)
        val line = "[ANR_DIAGNOSTICS] component=$componentName | op=$safeOp | elapsedMs=${elapsedMs}ms | mainThreadSafe=false | pid=$currentPid | process_session=$processSessionId"
        record(
            context = context,
            eventType = "ANR_RELATED_WARNING",
            componentName = componentName,
            status = "WARN",
            details = line
        )
    }

    private fun logToActivityLoggerAsync(
        context: Context?,
        level: String,
        category: String,
        title: String,
        message: String
    ) {
        val ctx = context?.applicationContext ?: return
        diagnosticScope.launch {
            runCatching {
                ServiceLocator.getInstance(ctx).logger.log(
                    level = level,
                    category = category,
                    title = title,
                    message = message
                )
            }
        }
    }

    fun recordSchedulerEvent(
        context: Context?,
        eventType: String,
        uniqueWorkName: String,
        workId: String = "N/A",
        schedulerType: String = "WORK_MANAGER",
        triggerSource: String = "SYSTEM",
        workState: String = "ENQUEUED",
        existingWorkPolicy: String = if (eventType == "SCHEDULER_UPDATED") "UPDATE" else "KEEP",
        runAttemptCount: Int = 0,
        durationMs: Long = 0L,
        resultStatus: String = eventType.removePrefix("SCHEDULER_"),
        errorClass: String? = null,
        errorReason: String? = null,
        constraintsSummary: String = "NONE",
        extraDetails: String = ""
    ) {
        when (eventType) {
            "SCHEDULER_REGISTERED" -> schedulerRegisteredCount.incrementAndGet()
            "SCHEDULER_UPDATED" -> schedulerUpdatedCount.incrementAndGet()
            "SCHEDULER_TRIGGERED" -> schedulerTriggeredCount.incrementAndGet()
            "SCHEDULER_STARTED" -> schedulerStartedCount.incrementAndGet()
            "SCHEDULER_FINISHED" -> schedulerFinishedCount.incrementAndGet()
            "SCHEDULER_FAILED" -> schedulerFailedCount.incrementAndGet()
            "SCHEDULER_CANCELLED" -> schedulerCancelledCount.incrementAndGet()
            "SCHEDULER_RECOVERED" -> schedulerRecoveredCount.incrementAndGet()
            "SCHEDULER_DUPLICATE_PREVENTED" -> {
                schedulerDuplicatePreventedCount.incrementAndGet()
                duplicateScanTriggersSuppressed++
            }
        }
        val safeErr = errorReason?.let { maskSafUrisAndSecrets(it) } ?: "NONE"
        val recordEntry = SchedulerDiagnosticRecord(
            eventType = eventType,
            uniqueWorkName = uniqueWorkName,
            workId = workId,
            schedulerType = schedulerType,
            triggerSource = triggerSource,
            workState = workState,
            existingWorkPolicy = existingWorkPolicy,
            runAttemptCount = runAttemptCount,
            durationMs = durationMs,
            resultStatus = resultStatus,
            errorClass = errorClass,
            errorReason = safeErr,
            constraintsSummary = constraintsSummary,
            timestampMillis = System.currentTimeMillis()
        )
        synchronized(eventsListLock) {
            recordedSchedulerEvents.add(0, recordEntry)
            while (recordedSchedulerEvents.size > 60) {
                recordedSchedulerEvents.removeAt(recordedSchedulerEvents.lastIndex)
            }
        }
        val fullDetails = if (extraDetails.isNotBlank()) {
            "${recordEntry.toForensicLogLine()} | extra=${maskSafUrisAndSecrets(extraDetails)}"
        } else {
            recordEntry.toForensicLogLine()
        }
        record(
            context = context,
            eventType = eventType,
            componentName = "$schedulerType:$uniqueWorkName",
            status = resultStatus,
            details = fullDetails,
            exceptionClass = errorClass
        )
    }

    fun clearTransientUploadFailure(itemDisplayName: String? = null) {
        val current = lastFailureReason ?: return
        if (!current.startsWith("AUTO_UPLOAD_FAILED")) return
        val shouldClear = itemDisplayName.isNullOrBlank() ||
            current.contains(itemDisplayName, ignoreCase = true) ||
            current.contains("connection closed", ignoreCase = true) ||
            current.contains("Gangguan jaringan", ignoreCase = true) ||
            current.contains("Auto upload tertunda", ignoreCase = true)
        if (shouldClear) {
            lastFailureReason = null
        }
    }

    fun record(
        context: Context?,
        eventType: String,
        componentName: String,
        status: String,
        details: String,
        exceptionClass: String? = null
    ) {
        val now = System.currentTimeMillis()
        when (eventType) {
            "OBSERVER_EVENT_RECEIVED" -> lastObserverEventTimestamp = now
            "RECONCILIATION_STARTED", "RECONCILIATION_COMPLETED", "SAF_SCAN_STARTED", "SAF_SCAN_COMPLETED", "SCAN_STARTED", "SCAN_COMPLETED", "SCAN_START", "SCAN_FINISH" -> {
                lastReconciliationTimestamp = now
                lastScanTimestamp = now
            }
            "SCAN_DUPLICATE_TRIGGER" -> duplicateScanTriggersSuppressed++
            "FILE_DISCOVERED" -> {
                lastScanTimestamp = now
                totalFilesDiscovered++
            }
            "FILE_SKIPPED" -> totalFilesSkipped++
            "FILE_ENQUEUED" -> totalFilesEnqueued++
            "WORK_SCHEDULED", "SCHEDULER_REGISTERED", "SCHEDULER_UPDATED" -> schedulingFailed = false
        }

        val isNoisyEventType = eventType in noisyEventsExcludedFromTelegramLog
        val safeDetails = maskSafUrisAndSecrets(details)
        // Log file persisten: event normal selama ini hanya in-memory dan
        // hilang bersama proses, sehingga kematian proses tak terlacak.
        if (context != null && BackgroundEventLog.shouldLogEvent(eventType)) {
            val upper = eventType.uppercase()
            val syncWrite = upper.startsWith("BOOT") || upper.startsWith("WATCHDOG") ||
                upper.startsWith("NATIVE") || upper.startsWith("SERVICE") ||
                upper.startsWith("PROCESS") || upper.startsWith("STANDBY") ||
                upper.contains("FAIL") || upper.contains("ERROR")
            if (syncWrite) {
                BackgroundEventLog.append(context, eventType, componentName, status, safeDetails)
            } else {
                val ctx = context.applicationContext
                diagnosticScope.launch {
                    BackgroundEventLog.append(ctx, eventType, componentName, status, safeDetails)
                }
            }
        }

        if (eventType == "SERVICE_START_FAILED" ||
            eventType == "WORK_FAILED" ||
            eventType == "SCHEDULER_FAILED" ||
            eventType == "SAF_PERMISSION_ERROR" ||
            eventType == "AUTO_UPLOAD_FAILED"
        ) {
            lastFailureReason = "$eventType di $componentName: $safeDetails"
            if ((eventType == "WORK_FAILED" || eventType == "SCHEDULER_FAILED") &&
                !Build.FINGERPRINT.equals("robolectric", ignoreCase = true) &&
                status != "RETRY" &&
                status != "ENQUEUED_RETRY" &&
                status != "CANCELLED" &&
                status != "CANCELLED_RECOVERING" &&
                status != "RECOVERED"
            ) {
                schedulingFailed = true
            }
        } else if (eventType == "AUTO_UPLOAD_COMPLETED") {
            clearTransientUploadFailure()
        }

        val isLifecycleOrScanSessionEvent = eventType in setOf(
            "SCAN_COORDINATOR",
            "SCAN_REQUESTED",
            "SCAN_MERGED",
            "SCAN_QUEUED",
            "SCAN_STARTED",
            "SCAN_START",
            "SCAN_FINISH",
            "SCAN_FINISHED",
            "SCAN_FAILED",
            "SCAN_CANCELLED",
            "SCAN_RECURSIVE_PREVENTED",
            "SCAN_CONCURRENCY",
            "SCHEDULER_REGISTERED",
            "SCHEDULER_UPDATED",
            "SCHEDULER_TRIGGERED",
            "SCHEDULER_STARTED",
            "SCHEDULER_FINISHED",
            "SCHEDULER_FAILED",
            "SCHEDULER_CANCELLED",
            "SCHEDULER_RECOVERED",
            "SCHEDULER_DUPLICATE_PREVENTED",
            "PROCESS_EXIT",
            "SERVICE_REQUESTED",
            "SERVICE_CREATED",
            "SERVICE_CREATE",
            "SERVICE_START_COMMAND",
            "SERVICE_FOREGROUND",
            "SERVICE_FOREGROUND_ENTER",
            "SERVICE_TRANSFER_STARTED",
            "SERVICE_TRANSFER_FINISHED",
            "SERVICE_IDLE",
            "SERVICE_TASK_REMOVED",
            "SERVICE_STOP_REQUESTED",
            "SERVICE_STOPPED",
            "SERVICE_DESTROY",
            "SERVICE_RESTARTED",
            "SERVICE_RECOVERY_STARTED",
            "SERVICE_RECOVERY_FINISHED",
            "SERVICE_START_FAILED",
            "SERVICE_TIMEOUT",
            "SERVICE_INTERRUPTED"
        )
        val sigKey = "$eventType|$componentName|$status|$safeDetails"
        val prevTime = recentDiagnosticSignatures[sigKey]
        val cooldownWindowMs = when {
            isLifecycleOrScanSessionEvent -> 0L
            isNoisyEventType -> 5_000L
            else -> 10_000L
        }
        val isDuplicateBurst = prevTime != null && cooldownWindowMs > 0L && (now - prevTime) in 0L until cooldownWindowMs
        if (!isDuplicateBurst) {
            recentDiagnosticSignatures[sigKey] = now
        }
        if (recentDiagnosticSignatures.size > 512) {
            recentDiagnosticSignatures.entries.removeIf { (now - it.value) > 60_000L }
        }

        val entity = com.example.data.db.SystemDiagnosticEntity(
            eventType = eventType,
            componentName = componentName,
            status = status,
            details = safeDetails,
            exceptionClass = exceptionClass,
            timestampMillis = now
        )
        if (!isDuplicateBurst || !seenRecordedEventTypes.contains(eventType)) {
            synchronized(eventsListLock) {
                if (eventType in highFrequencyBoundedEventTypes) {
                    var existingSameTypeCount = 0
                    var lastIdx = -1
                    for (i in 0 until recordedEvents.size) {
                        if (recordedEvents[i].eventType == eventType) {
                            existingSameTypeCount++
                            lastIdx = i
                        }
                    }
                    if (existingSameTypeCount >= 8 && lastIdx >= 0) {
                        recordedEvents.removeAt(lastIdx)
                    }
                }
                seenRecordedEventTypes.add(eventType)
                recordedEvents.add(0, entity)
                while (recordedEvents.size > 100) {
                    recordedEvents.removeAt(recordedEvents.lastIndex)
                }
            }
        }
        if (context != null && !isDuplicateBurst && shouldPersistDiagnosticToDatabase(eventType, status, safeDetails, exceptionClass, now)) {
            val generationAtRecord = clearGeneration.get()
            diagnosticScope.launch {
                try {
                    if (clearGeneration.get() != generationAtRecord) return@launch
                    val locator = ServiceLocator.getInstance(context)
                    locator.dao.insertDiagnostic(entity)
                    if (diagnosticInsertCounter.incrementAndGet() % 20 == 0) {
                        runCatching { locator.dao.pruneOldDiagnostics() }
                    }

                    if (isNoisyEventType) {
                        return@launch
                    }

                    val isRecoveringCancellation = status in setOf(
                        "CANCELLED", "CANCELLED_RECOVERING", "RETRY", "ENQUEUED_RETRY", "RECOVERED"
                    )
                    val isFailureOrError = isRecoveringCancellation ||
                        status.contains("FAIL", ignoreCase = true) ||
                        status.contains("ERROR", ignoreCase = true) ||
                        eventType.contains("FAIL", ignoreCase = true) ||
                        eventType.contains("ERROR", ignoreCase = true) ||
                        exceptionClass != null
                    if (!isFailureOrError) {
                        return@launch
                    }

                    val logLevel = if (isRecoveringCancellation) "WARN" else "ERROR"
                    val logCategory = when {
                        eventType.contains("SERVICE", ignoreCase = true) || eventType.contains("STANDBY", ignoreCase = true) || eventType.contains("HEARTBEAT", ignoreCase = true) -> "STANDBY"
                        eventType.contains("RECOVERY", ignoreCase = true) || eventType.contains("RESTART", ignoreCase = true) || eventType.contains("BOOT", ignoreCase = true) -> "RECOVERY"
                        eventType.contains("OBSERVER", ignoreCase = true) -> "OBSERVER"
                        eventType.contains("WORK", ignoreCase = true) || eventType.contains("SCHEDULE", ignoreCase = true) -> "SCHEDULER"
                        eventType.contains("FILE", ignoreCase = true) || eventType.contains("SAF", ignoreCase = true) || eventType.contains("SCAN", ignoreCase = true) -> "SCANNER"
                        eventType.contains("UPLOAD", ignoreCase = true) -> "BACKUP"
                        else -> "SYSTEM"
                    }
                    val fullMessage = if (!exceptionClass.isNullOrBlank()) {
                        "$safeDetails (Ex: $exceptionClass)"
                    } else {
                        safeDetails
                    }
                    locator.logger.log(
                        level = logLevel,
                        category = logCategory,
                        title = "$eventType • $componentName",
                        message = fullMessage
                    )
                } catch (_: Throwable) {
                }
            }
        }
    }

    private fun shouldPersistDiagnosticToDatabase(
        eventType: String,
        status: String,
        details: String,
        exceptionClass: String?,
        nowMillis: Long
    ): Boolean {
        val upperEvent = eventType.uppercase()
        val upperStatus = status.uppercase()

        val isFailureOrAlert = exceptionClass != null ||
            upperEvent in setOf(
                "SERVICE_START_FAILED",
                "SERVICE_TIMEOUT",
                "SERVICE_INTERRUPTED",
                "WORK_FAILED",
                "SCHEDULER_FAILED",
                "SAF_PERMISSION_ERROR",
                "SCAN_FAILED",
                "AUTO_UPLOAD_FAILED",
                "MEDIASTORE_VERSION_RESET",
                "ANR_RELATED_WARNING"
            ) ||
            upperStatus.contains("FAIL") ||
            upperStatus.contains("ERROR") ||
            upperStatus.contains("DENIED") ||
            upperStatus.contains("TIMEOUT") ||
            upperStatus.contains("INTERRUPTED") ||
            upperStatus.contains("OVERLAP_DETECTED") ||
            upperStatus == "CANCELLED_RECOVERING" ||
            upperStatus == "SLOW_OP" ||
            upperStatus == "WARN"

        val isImportantMemoryPressure = upperEvent == "MEMORY_USAGE" &&
            (upperStatus.startsWith("TRIM_MEMORY") || upperStatus.contains("LOW_MEMORY"))

        val isAbnormalProcessExit = upperEvent == "PROCESS_EXIT" &&
            upperStatus !in setOf("EMPTY", "NOT_SUPPORTED", "REASON_EXIT_SELF", "REASON_USER_REQUESTED", "REASON_USER_STOPPED")

        val isMeaningfulScanWithFiles = upperEvent in setOf("SCAN_FINISH", "SCAN_COMPLETED") &&
            (
                (details.contains("new_candidates=") && !details.contains("new_candidates=0")) ||
                    (details.contains("enqueued=") && !details.contains("enqueued=0"))
                )

        val shouldPersist = isFailureOrAlert || isImportantMemoryPressure || isAbnormalProcessExit || isMeaningfulScanWithFiles
        if (!shouldPersist) {
            return false
        }

        val dbCooldownMs = when {
            isAbnormalProcessExit -> 5_000L
            isMeaningfulScanWithFiles -> 120_000L
            else -> 60_000L
        }
        val dbKey = "$upperEvent|$upperStatus"
        val prevDbWrite = persistedDiagnosticCooldowns[dbKey]
        if (prevDbWrite != null && (nowMillis - prevDbWrite) in 0L until dbCooldownMs) {
            return false
        }
        persistedDiagnosticCooldowns[dbKey] = nowMillis
        if (persistedDiagnosticCooldowns.size > 128) {
            persistedDiagnosticCooldowns.entries.removeIf { (nowMillis - it.value) > 300_000L }
        }
        return true
    }

    /**
     * Bagian I: Menghasilkan laporan teks lengkap seluruh sistem diagnosis Tahap 1, 2, 3 & 4 untuk inspeksi/ekspor.
     */
    fun buildForensicDiagnosticReport(
        context: Context?,
        persistedDiagnostics: List<com.example.data.db.SystemDiagnosticEntity> = emptyList()
    ): String {
        val sb = StringBuilder(8192)
        val dateFormat = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", java.util.Locale.US)
        val now = System.currentTimeMillis()
        val liveMem = captureMemorySnapshot("DIAGNOSTIC_REPORT_EXPORT", includeDetailedPss = true)
        val coordinator = runCatching {
            if (context != null) {
                val loc = ServiceLocator.getInstance(context)
                if (loc.isMediaScannerInitialized) loc.scanCoordinator else null
            } else null
        }.getOrNull()

        sb.appendLine("========================================================")
        sb.appendLine("KEEPBOX — STAGE 1 FORENSIC DIAGNOSTIC REPORT")
        sb.appendLine("========================================================")
        sb.appendLine("Generated At     : ${dateFormat.format(java.util.Date(now))} ($now)")
        sb.appendLine("Device           : ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE}, SDK ${Build.VERSION.SDK_INT})")
        sb.appendLine("Process Session  : $processSessionId")
        sb.appendLine("Current PID      : $currentPid")
        sb.appendLine("FGS Active       : ${BackupForegroundService.isServiceCurrentlyForeground} (Status=${BackupForegroundService.lastStartStatus})")
        sb.appendLine("Active Workers   : $activeWorkersCount | Active Coroutines: $activeCoroutinesCount")
        sb.appendLine("Active Scans Now : ${activeScanCounter.get()} | Max Concurrent Scans: ${maxConcurrentScansObserved.get()} | Overlaps Detected: ${overlapEventsDetected.get()}")
        val coord = coordinator
        sb.appendLine(
            "ScanCoordinator  : running=${coord?.isRunning() ?: false} | MaxActiveHeavyScans=${coord?.maxActiveHeavyScansObserved?.get() ?: 0} | " +
                "requested=${coord?.totalRequestsReceived?.get() ?: 0} | merged=${coord?.totalRequestsMerged?.get() ?: 0} | " +
                "queued=${coord?.totalRequestsQueued?.get() ?: 0} | executed=${coord?.totalBatchesExecuted?.get() ?: 0} | " +
                "failed=${coord?.totalScansFailed?.get() ?: 0} | cancelled=${coord?.totalScansCancelled?.get() ?: 0} | " +
                "recursivePrevented=${coord?.totalRecursivePrevented?.get() ?: 0}"
        )
        sb.appendLine(
            "SchedulerStage4  : registered=${schedulerRegisteredCount.get()} | updated=${schedulerUpdatedCount.get()} | " +
                "triggered=${schedulerTriggeredCount.get()} | started=${schedulerStartedCount.get()} | " +
                "finished=${schedulerFinishedCount.get()} | failed=${schedulerFailedCount.get()} | " +
                "cancelled=${schedulerCancelledCount.get()} | recovered=${schedulerRecoveredCount.get()} | " +
                "duplicatePrevented=${schedulerDuplicatePreventedCount.get()}"
        )
        sb.appendLine(
            "ServiceStage5    : state=${BackupForegroundService.currentLifecycleState} | requested=${serviceRequestedCount.get()} | " +
                "created=${serviceCreatedCount.get()} | foreground=${serviceForegroundCount.get()} | " +
                "transferStarted=${serviceTransferStartedCount.get()} | transferFinished=${serviceTransferFinishedCount.get()} | " +
                "idle=${serviceIdleCount.get()} | stopRequested=${serviceStopRequestedCount.get()} | " +
                "stopped=${serviceStoppedCount.get()} | restarted=${serviceRestartedCount.get()} | " +
                "recoveryStarted=${serviceRecoveryStartedCount.get()} | recoveryFinished=${serviceRecoveryFinishedCount.get()} | " +
                "startFailed=${serviceStartFailedCount.get()} | timeout=${serviceTimeoutCount.get()} | " +
                "interrupted=${serviceInterruptedCount.get()}"
        )
        sb.appendLine("Files Discovered : $totalFilesDiscovered | Enqueued: $totalFilesEnqueued | Skipped: $totalFilesSkipped")
        sb.appendLine("ANR Warnings     : $anrWarningsCount | Last Failure: ${lastFailureReason ?: "NONE"}")
        sb.appendLine()
        sb.appendLine("--- [1] LIVE MEMORY SNAPSHOT ---")
        sb.appendLine(liveMem.toForensicLogString("DiagnosticExporter"))
        sb.appendLine()
        sb.appendLine("--- [2] HISTORICAL PROCESS EXIT INFO (Android 11+ / API 30+) ---")
        if (lastRecordedProcessExits.isEmpty() && context != null) {
            runCatching { inspectAndRecordProcessExits(context) }
        }
        if (lastRecordedProcessExits.isEmpty()) {
            sb.appendLine("No historical ApplicationExitInfo records found (or below API 30).")
        } else {
            for (exit in lastRecordedProcessExits) {
                sb.appendLine("${dateFormat.format(java.util.Date(exit.timestampMillis))} | ${exit.toFormattedLogLine()}")
            }
        }
        sb.appendLine()
        sb.appendLine("--- [3] ACTIVE SCAN SESSIONS SNAPSHOT ---")
        val activeScans = getActiveScansSnapshot()
        if (activeScans.isEmpty()) {
            sb.appendLine("No active scans running at export time.")
        } else {
            for (s in activeScans) {
                sb.appendLine("scan_id=${s.scanId} | parent=${s.parentScanId ?: "none"} | type=${s.type} | source=${s.source} | start=${s.startTimeMillis}")
            }
        }
        sb.appendLine()
        sb.appendLine("--- [3.5] STAGE 4 SCHEDULER CONSOLIDATION DIAGNOSTICS ---")
        if (recordedSchedulerEvents.isEmpty()) {
            sb.appendLine("No Stage 4 scheduler events recorded in memory.")
        } else {
            for (schedEv in recordedSchedulerEvents.take(50)) {
                sb.appendLine(schedEv.toForensicLogLine())
            }
        }
        sb.appendLine()
        sb.appendLine("--- [3.6] STAGE 5 FOREGROUND SERVICE LIFECYCLE DIAGNOSTICS ---")
        if (recordedServiceLifecycleEvents.isEmpty()) {
            sb.appendLine("No Stage 5 service lifecycle events recorded in memory.")
        } else {
            for (svcEv in recordedServiceLifecycleEvents.take(50)) {
                sb.appendLine(svcEv.toForensicLogLine())
            }
        }
        sb.appendLine()
        sb.appendLine("--- [4] FORENSIC DIAGNOSTIC EVENTS (NEWEST FIRST) ---")
        val combined = (recordedEvents.toList() + persistedDiagnostics)
            .distinctBy { "${it.timestampMillis}|${it.eventType}|${it.componentName}|${it.details}" }
            .sortedByDescending { it.timestampMillis }
            .take(500)
        for (ev in combined) {
            val ts = dateFormat.format(java.util.Date(ev.timestampMillis))
            val exSuffix = if (!ev.exceptionClass.isNullOrBlank()) " [Ex=${ev.exceptionClass}]" else ""
            sb.appendLine("$ts | [${ev.eventType}] (${ev.status}) @${ev.componentName}: ${ev.details}$exSuffix")
        }
        return sb.toString()
    }

    fun clearAll() {
        clearGeneration.incrementAndGet()
        synchronized(eventsListLock) {
            recordedEvents.clear()
            seenRecordedEventTypes.clear()
            recordedSchedulerEvents.clear()
            recordedServiceLifecycleEvents.clear()
            recordedProfileRecords.clear()
            lastRecordedProcessExits.clear()
        }
        memoryTrimEventsCount.set(0)
        schedulerRegisteredCount.set(0)
        schedulerUpdatedCount.set(0)
        schedulerTriggeredCount.set(0)
        schedulerStartedCount.set(0)
        schedulerFinishedCount.set(0)
        schedulerFailedCount.set(0)
        schedulerCancelledCount.set(0)
        schedulerRecoveredCount.set(0)
        schedulerDuplicatePreventedCount.set(0)
        serviceRequestedCount.set(0)
        serviceCreatedCount.set(0)
        serviceForegroundCount.set(0)
        serviceTransferStartedCount.set(0)
        serviceTransferFinishedCount.set(0)
        serviceIdleCount.set(0)
        serviceStopRequestedCount.set(0)
        serviceStoppedCount.set(0)
        serviceRestartedCount.set(0)
        serviceRecoveryStartedCount.set(0)
        serviceRecoveryFinishedCount.set(0)
        serviceStartFailedCount.set(0)
        serviceTimeoutCount.set(0)
        serviceInterruptedCount.set(0)
        recentDiagnosticSignatures.clear()
        persistedDiagnosticCooldowns.clear()
        activeScansMap.clear()
        activeScanCounter.set(0)
        maxConcurrentScansObserved.set(0)
        overlapEventsDetected.set(0)
        lastObserverEventTimestamp = 0L
        lastScanTimestamp = 0L
        lastReconciliationTimestamp = 0L
        totalFilesDiscovered = 0
        totalFilesEnqueued = 0
        totalFilesSkipped = 0
        lastFailureReason = null
        schedulingFailed = false
        baselineJavaHeapBytes = 0L
        lastJavaHeapUsedBytes = 0L
        lastJavaHeapMaxBytes = 0L
        lastJavaHeapFreeBytes = 0L
        peakJavaHeapUsedBytes = 0L
        lastNativeHeapAllocatedBytes = 0L
        lastNativeHeapSizeBytes = 0L
        lastNativeHeapFreeBytes = 0L
        peakNativeHeapAllocatedBytes = 0L
        lastTotalPssKb = -1
        lastDalvikPssKb = -1
        lastNativePssKb = -1
        lastOtherPssKb = -1
        lastTotalPrivateDirtyKb = -1
        lastMemoryGrowthBytes = 0L
        lastScanDurationMs = 0L
        duplicateScanTriggersSuppressed = 0
        activeWorkersCount = 0
        activeCoroutinesCount = 0
        anrWarningsCount = 0
    }
}


/**
 * Tahap 5 — Foreground Service Lifecycle Optimization:
 * Foreground Service khusus untuk eksekusi transfer aktif (upload & download/restore) dengan tipe `dataSync`.
 *
 * Prinsip arsitektur Tahap 5:
 * 1. Pemisahan Tanggung Jawab: Pemindaian (MediaStore/SAF/Reconciliation) ditangani oleh ContentObserver +
 *    WorkManager + ScanCoordinator. Service ini HANYA menjalankan transfer aktif dari antrean Room.
 * 2. Tidak Hidup Permanen (No Ghost/Idle Service): Service hanya dimulai ketika ada pekerjaan transfer
 *    yang memenuhi syarat (eligible) dan segera berhenti (`STOP_FOREGROUND_REMOVE` + `stopSelfResult(latestStartId)`)
 *    ketika seluruh antrean selesai.
 * 3. Pencegahan Race Condition Start/Stop: Menggunakan `startStopLock`, `latestStartId`, dan pemeriksaan ulang
 *    antrean Room sebelum berhenti sehingga kedatangan file baru tepat saat service akan berhenti tetap diproses.
 * 4. Pemulihan Idempoten Setelah Process Death: Saat dimulai kembali (termasuk `START_STICKY` dengan `intent == null`),
 *    service memulihkan status Room (`UPLOADING`/`DOWNLOADING`/`PARTIAL`/`QUEUED`) tanpa mengunggah ulang chunk yang sudah sukses.
 * 5. Kepatuhan Android 12–16: Memanggil `startForeground` seketika di `onStartCommand`, menangani `onTimeout` Android 15/16
 *    dengan aman dan menyerahkan kelanjutan antrean ke WorkManager tanpa me-restart diri sendiri secara paksa.
 */
class BackupForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var progressObserverJob: Job? = null
    private var queueExecutionJob: Job? = null
    private var standbyMonitorJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    suspend fun awaitQueueExecutionForTesting(timeoutMs: Long = 15_000L) {
        kotlinx.coroutines.withTimeoutOrNull(timeoutMs) {
            queueExecutionJob?.join()
        }
    }

    override fun onCreate() {
        super.onCreate()
        activeServiceInstance = this
        serviceCreatedAtElapsedMs = SystemClock.elapsedRealtime()
        ensureChannel(this)
        transitionLifecycleState(ServiceLifecycleState.STARTING)
        SystemDiagnosticTracker.recordServiceLifecycle(
            context = applicationContext,
            event = "SERVICE_CREATED",
            startId = 0,
            trigger = "Service.onCreate",
            serviceStatus = ServiceLifecycleState.STARTING.name,
            stopReason = "NONE"
        )
        SystemDiagnosticTracker.recordServiceLifecycle(
            context = applicationContext,
            event = "SERVICE_CREATE",
            startId = 0,
            trigger = "Service.onCreate",
            serviceStatus = "CREATED",
            stopReason = "NONE"
        )
        SystemDiagnosticTracker.recordMemorySnapshot(
            context = applicationContext,
            stage = "FGS_START",
            componentName = "BackupForegroundService"
        )
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        runCatching {
            SystemDiagnosticTracker.recordMemorySnapshot(
                context = applicationContext,
                stage = "FGS_ON_TRIM_MEMORY_$level",
                componentName = "BackupForegroundService"
            )
            ServiceLocator.getInstance(applicationContext).onTrimMemory(level)
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        runCatching {
            SystemDiagnosticTracker.recordMemorySnapshot(
                context = applicationContext,
                stage = "FGS_ON_LOW_MEMORY",
                componentName = "BackupForegroundService"
            )
            ServiceLocator.getInstance(applicationContext).onTrimMemory(android.content.ComponentCallbacks2.TRIM_MEMORY_COMPLETE)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        activeServiceInstance = this
        val mainStartNs = System.nanoTime()
        val isProcessRestart = intent == null || intent.action == null
        val action = intent?.action ?: ACTION_START_QUEUE
        val triggerReason = intent?.getStringExtra(EXTRA_TRIGGER_REASON)
            ?: if (isProcessRestart) "START_STICKY_NULL_INTENT" else action

        synchronized(startStopLock) {
            if (startId > 0) {
                currentStartId = startId
            }
            lastTriggerSource = triggerReason
        }

        SystemDiagnosticTracker.recordServiceLifecycle(
            context = applicationContext,
            event = "SERVICE_START_COMMAND",
            startId = startId,
            trigger = triggerReason,
            serviceStatus = "STARTING",
            stopReason = "NONE"
        )

        NotificationLanguageSync.sync(applicationContext)
        if (isProcessRestart) {
            transitionLifecycleState(ServiceLifecycleState.RECOVERING)
            SystemDiagnosticTracker.recordServiceLifecycle(
                context = applicationContext,
                event = "SERVICE_RESTARTED",
                startId = startId,
                trigger = "START_STICKY_NULL_INTENT",
                serviceStatus = ServiceLifecycleState.RECOVERING.name,
                stopReason = "NONE",
                dbStatus = "RECOVERING_FROM_PROCESS_DEATH"
            )
            SystemDiagnosticTracker.record(
                this,
                eventType = "PROCESS_RESTART_RECOVERY",
                componentName = "BackupForegroundService",
                status = "RESTARTED",
                details = "Service dipulihkan otomatis oleh sistem OS via START_STICKY (intent=null, startId=$startId)"
            )
            SystemDiagnosticTracker.record(
                this,
                eventType = "PROCESS_RECOVERY",
                componentName = "BackupForegroundService",
                status = "RECOVERED",
                details = "Proses aplikasi dipulihkan di background"
            )
            val locatorForRestart = ServiceLocator.getInstance(applicationContext)
            if (locatorForRestart.preferences.getOrHydrateCachedSnapshot().autoBackupEnabled) {
                BackupSyncWorker.enqueueMediaEventScan(
                    context = applicationContext,
                    changedUris = emptyList(),
                    triggerSource = "START_STICKY_PROCESS_RESTART"
                )
                postTransientAutoRecoveryNotification(
                    context = applicationContext,
                    triggerSource = "START_STICKY_PROCESS_RESTART",
                    title = tr("Auto-Recovery Aktif • Aplikasi Hidup Kembali", "Auto-Recovery Active • App Is Back"),
                    content = tr("Sistem memulihkan layanan Auto Backup, memindai file baru & melanjutkan antrean.", "The system restored the Auto Backup service, is scanning for new files, and resuming the queue."),
                    bypassCooldown = true,
                    timeoutMs = 60_000L
                )
            }
        }

        val isStandbyIntentAction = action == ACTION_START_STANDBY_WATCH
        if (isStandbyIntentAction) {
            setStandbyWatchSessionRequested(applicationContext, true)
        } else if (isProcessRestart && isPersistedStandbyWatchRequested(applicationContext)) {
            val snapRestart = ServiceLocator.getInstance(applicationContext).preferences.getOrHydrateCachedSnapshot()
            if (snapRestart.autoBackupEnabled && snapRestart.standby24x7Enabled) {
                isStandbyWatchSessionRequested = true
            }
        }
        val standbyModeActive = shouldKeepStandbyServiceAlive(applicationContext)

        if (action == ACTION_STOP_SERVICE) {
            val stopReason = intent?.getStringExtra(EXTRA_STOP_REASON) ?: "ACTION_STOP_SERVICE"
            if (stopReason.contains("DISABLED", ignoreCase = true) || stopReason.contains("OFF", ignoreCase = true)) {
                setStandbyWatchSessionRequested(applicationContext, false)
            }
            standbyMonitorJob?.cancel()
            standbyMonitorJob = null
            transitionLifecycleState(ServiceLifecycleState.STOPPING)
            recordDiagnostic(
                status = ForegroundStartStatus.STOPPED_NORMALLY,
                action = action,
                reason = "Service dihentikan melalui ACTION_STOP_SERVICE ($stopReason)."
            )
            SystemDiagnosticTracker.recordServiceLifecycle(
                context = applicationContext,
                event = "SERVICE_STOP_REQUESTED",
                startId = startId,
                trigger = action,
                serviceStatus = ServiceLifecycleState.STOPPING.name,
                stopReason = stopReason,
                serviceDurationMs = currentServiceDurationMs()
            )
            SystemDiagnosticTracker.record(
                this,
                eventType = "BACKGROUND_SERVICE_STATE",
                componentName = "BackupForegroundService",
                status = "STOPPED",
                details = "ACTION_STOP_SERVICE: $stopReason"
            )
            SystemDiagnosticTracker.recordMemorySnapshot(
                context = applicationContext,
                stage = "FGS_STOP_NORMAL",
                componentName = "BackupForegroundService"
            )
            stopForegroundCompat(removeNotification = true)
            stopSelfResult(if (startId > 0) startId else currentStartId)
            stopSelf()
            transitionLifecycleState(ServiceLifecycleState.STOPPED)
            SystemDiagnosticTracker.recordServiceLifecycle(
                context = applicationContext,
                event = "SERVICE_STOPPED",
                startId = startId,
                trigger = action,
                serviceStatus = ServiceLifecycleState.STOPPED.name,
                stopReason = stopReason,
                serviceDurationMs = currentServiceDurationMs()
            )
            return START_NOT_STICKY
        }

        val isManualTrigger = intent?.getBooleanExtra(EXTRA_MANUAL_TRIGGER, false) ?: false
        val useSpecialUseType = standbyModeActive && action != ACTION_START_QUEUE
        val wasAlreadyRunningForeground = isServiceCurrentlyForeground &&
            (queueExecutionJob?.isActive == true || standbyMonitorJob?.isActive == true)

        if (!wasAlreadyRunningForeground) {
            val initialNotification = if (standbyModeActive && isStandbyIntentAction) {
                buildUploadNotification(
                    context = this,
                    title = tr(STANDBY_NOTIFICATION_TITLE, "Keepbox Standby"),
                    content = tr(STANDBY_NOTIFICATION_CONTENT, "Keepbox is on standby, watching for new photos, videos, music, and files in the background"),
                    progressPercent = null,
                    isOngoing = true,
                    indeterminate = false,
                    iconMode = NotificationIconMode.STANDBY_SCAN_BOX
                )
            } else {
                buildUploadNotification(
                    context = this,
                    title = tr("Menyiapkan Antrean Backup", "Preparing Backup Queue"),
                    content = tr("Memeriksa antrean transfer...", "Checking the transfer queue..."),
                    progressPercent = null,
                    isOngoing = true,
                    indeterminate = true,
                    iconMode = NotificationIconMode.STANDBY_SCAN_BOX
                )
            }

            val promoted = startForegroundCompat(
                notification = initialNotification,
                action = action,
                startId = startId,
                trigger = triggerReason,
                useSpecialUseType = useSpecialUseType
            )
            if (!promoted) {
                transitionLifecycleState(ServiceLifecycleState.ERROR)
                SystemDiagnosticTracker.recordServiceLifecycle(
                    context = applicationContext,
                    event = "SERVICE_START_FAILED",
                    startId = startId,
                    trigger = triggerReason,
                    serviceStatus = ServiceLifecycleState.ERROR.name,
                    stopReason = lastStartErrorReason ?: "PromotionFailed",
                    exceptionClass = "PromotionFailed",
                    serviceDurationMs = currentServiceDurationMs()
                )
                BackupSyncWorker.enqueuePendingRecoveryWork(applicationContext, triggerSource = "FGS_PROMOTION_FAILED")
                stopSelf(startId)
                transitionLifecycleState(ServiceLifecycleState.STOPPED)
                return START_NOT_STICKY
            }
        }

        val locator = ServiceLocator.getInstance(applicationContext)

        if (action == ACTION_PAUSE_ALL_TRANSFERS) {
            transitionLifecycleState(ServiceLifecycleState.TRANSFER_PAUSED)
            serviceScope.launch {
                // Pratinjau tidak masuk activeDownloadJobs, jadi Jeda harus
                // membatalkannya eksplisit agar aksinya tidak tanpa efek.
                runCatching { locator.orchestrator.cancelAllUserPreviewPreparations() }
                runCatching {
                    locator.orchestrator.pauseAllActiveTransfers(reason = "Dijeda oleh pengguna melalui notifikasi.")
                }
                if (shouldKeepStandbyServiceAlive(applicationContext)) {
                    transitionLifecycleState(ServiceLifecycleState.FOREGROUND_ACTIVE)
                    if (locator.orchestrator.activeTransfersMapFlow.value.isEmpty()) {
                        enterStandbyMonitoringMode(applicationContext, forceUpdate = true)
                    } else {
                        runCatching {
                            locator.orchestrator.refreshAndroidTransferProgressNotification(forceUpdate = true)
                        }
                    }
                    ensureStandbyMonitorLoopRunning()
                } else {
                    stopServiceWhenIdleInternal(
                        startIdToStop = synchronized(startStopLock) { currentStartId },
                        trigger = ACTION_PAUSE_ALL_TRANSFERS,
                        stopReason = "USER_PAUSED_ALL_TRANSFERS",
                        dbStatus = "PAUSED"
                    )
                }
            }
            return if (shouldKeepStandbyServiceAlive(applicationContext)) START_STICKY else START_NOT_STICKY
        }

        if (action == ACTION_CANCEL_ALL_TRANSFERS) {
            serviceScope.launch {
                // Pratinjau tidak masuk activeDownloadJobs, jadi Batal harus
                // membatalkannya eksplisit agar aksinya tidak tanpa efek.
                runCatching { locator.orchestrator.cancelAllUserPreviewPreparations() }
                runCatching {
                    locator.orchestrator.cancelAllActiveTransfers(reason = "Dibatalkan oleh pengguna melalui notifikasi.")
                }
                if (shouldKeepStandbyServiceAlive(applicationContext)) {
                    transitionLifecycleState(ServiceLifecycleState.FOREGROUND_ACTIVE)
                    if (locator.orchestrator.activeTransfersMapFlow.value.isEmpty()) {
                        enterStandbyMonitoringMode(applicationContext, forceUpdate = true)
                    } else {
                        runCatching {
                            locator.orchestrator.refreshAndroidTransferProgressNotification(forceUpdate = true)
                        }
                    }
                    ensureStandbyMonitorLoopRunning()
                } else {
                    stopServiceWhenIdleInternal(
                        startIdToStop = synchronized(startStopLock) { currentStartId },
                        trigger = ACTION_CANCEL_ALL_TRANSFERS,
                        stopReason = "USER_CANCELLED_ALL_TRANSFERS",
                        dbStatus = "CANCELED"
                    )
                }
            }
            return if (shouldKeepStandbyServiceAlive(applicationContext)) START_STICKY else START_NOT_STICKY
        }

        if (action == ACTION_RESUME_ALL_TRANSFERS) {
            serviceScope.launch {
                runCatching {
                    locator.orchestrator.resumeAllPausedTransfers()
                }
            }
        }

        if (isStandbyIntentAction) {
            enterStandbyMonitoringMode(applicationContext)
            val snap = locator.preferences.getOrHydrateCachedSnapshot()
            BackupSyncWorker.ensurePersistentSchedulesRegistered(
                context = applicationContext,
                autoBackupEnabled = snap.autoBackupEnabled,
                policyMode = snap.networkPolicy,
                triggerSource = "STANDBY_24X7_SERVICE"
            )
            MediaTriggerJobService.scheduleNativeRecoveryJobs(
                context = applicationContext,
                autoBackupEnabled = snap.autoBackupEnabled
            )
            locator.mediaScanner.registerObserversIfNeeded()
        } else if (locator.isOrchestratorInitialized) {
            locator.orchestrator.requestQueueRerun(isManualTrigger = isManualTrigger)
        }

        if (progressObserverJob?.isActive != true) {
            progressObserverJob = serviceScope.launch {
                var sawActiveTransfers = false
                locator.orchestrator.activeTransfersMapFlow.collect { activeMap ->
                    if (activeMap.isNotEmpty()) {
                        sawActiveTransfers = true
                        locator.orchestrator.refreshAndroidTransferProgressNotification(forceUpdate = false)
                    } else if (sawActiveTransfers) {
                        // Transisi aktif -> kosong (termasuk pratinjau yang
                        // finally-nya hanya clearActiveTransfer): refresh
                        // penutup paksa + drained agar 4109 kembali siaga /
                        // dicabut, bukan stuck di progres terakhir.
                        sawActiveTransfers = false
                        runCatching {
                            locator.orchestrator.refreshAndroidTransferProgressNotification(forceUpdate = true)
                        }
                        runCatching {
                            notifyTransferQueueDrained(
                                applicationContext,
                                reason = "Seluruh transfer/pratinjau aktif selesai"
                            )
                        }
                    }
                }
            }
        }

        if (standbyModeActive) {
            ensureStandbyMonitorLoopRunning()
        }

        ensureQueueExecutionRunning(
            isManualTrigger = isManualTrigger || action == ACTION_RESUME_ALL_TRANSFERS,
            startId = startId,
            triggerSource = triggerReason,
            isProcessRestart = isProcessRestart,
            scheduleSystemJobsOnStart = !wasAlreadyRunningForeground
        )

        val elapsedMs = (System.nanoTime() - mainStartNs) / 1_000_000L
        SystemDiagnosticTracker.recordAnrAuditStatus(
            context = applicationContext,
            componentName = "BackupForegroundService",
            operation = "onStartCommand($action)",
            elapsedMs = elapsedMs,
            isWarning = elapsedMs > 200L
        )

        val autoEnabled = locator.preferences.getCachedSnapshot().autoBackupEnabled
        return if (autoEnabled || isManualTrigger || standbyModeActive) {
            START_STICKY
        } else {
            START_NOT_STICKY
        }
    }

    private fun ensureQueueExecutionRunning(
        isManualTrigger: Boolean,
        startId: Int,
        triggerSource: String = "START_QUEUE",
        isProcessRestart: Boolean = false,
        scheduleSystemJobsOnStart: Boolean = false
    ) {
        synchronized(startStopLock) {
            if (startId > 0) {
                currentStartId = startId
            }
            if (isManualTrigger) {
                pendingManualTrigger = true
            }
            rerunQueuePass = true
            lastTriggerSource = triggerSource
            if (queueExecutionJob?.isActive == true) {
                return
            }
        }

        queueExecutionJob = serviceScope.launch {
            val locator = ServiceLocator.getInstance(applicationContext)
            activeServiceWorkersCounter.incrementAndGet()
            SystemDiagnosticTracker.recordActiveConcurrency(
                context = applicationContext,
                activeWorkers = activeServiceWorkersCounter.get(),
                activeCoroutines = locator.orchestrator.currentActiveCoroutinesCount() + 1,
                componentName = "BackupForegroundService"
            )

            if (scheduleSystemJobsOnStart) {
                runCatching {
                    val snap = locator.preferences.getCachedSnapshot()
                    BackupSyncWorker.ensurePersistentSchedulesRegistered(
                        context = applicationContext,
                        autoBackupEnabled = snap.autoBackupEnabled,
                        policyMode = snap.networkPolicy,
                        triggerSource = "FOREGROUND_SERVICE_START"
                    )
                }
            }

            var stopReasonForSession = "QUEUE_COMPLETED_EMPTY"
            var finalDbStatus = "IDLE"
            var passCount = 0

            try {
                while (isActive && passCount < 8) {
                    passCount++
                    val manualNow: Boolean
                    val activeTrigger: String
                    val activeStartIdSnapshot: Int
                    synchronized(startStopLock) {
                        rerunQueuePass = false
                        manualNow = pendingManualTrigger
                        pendingManualTrigger = false
                        activeTrigger = lastTriggerSource
                        activeStartIdSnapshot = currentStartId
                    }

                    val activeWakeLock = acquirePartialWakeLock(
                        applicationContext,
                        "gfar:ForegroundQueueWakeLock",
                        10 * 60_000L
                    )
                    try {
                        locator.orchestrator.runAutoClearPreviewCacheIfDue()
                        val currentSnap = locator.preferences.getSnapshot()
                        if (currentSnap.autoBackupEnabled) {
                            locator.mediaScanner.registerObserversIfNeeded()
                            if (isProcessRestart && passCount == 1) {
                                val hasSafFolders = runCatching {
                                    locator.dao.getEnabledMonitoredFolders().isNotEmpty()
                                }.getOrDefault(false)
                                if (hasSafFolders) {
                                    BackupSyncWorker.enqueueSafReconciliation(
                                        context = applicationContext,
                                        treeUri = null,
                                        triggerSource = "START_STICKY_PROCESS_RESTART"
                                    )
                                }
                            }
                        }

                        // Tahap 1 Pemulihan: periksa dan pulihkan item yang terputus di Room
                        transitionLifecycleState(ServiceLifecycleState.RECOVERING)
                        locator.orchestrator.recoverInterruptedJobsIfNeeded(
                            triggerSource = if (isProcessRestart) "START_STICKY_PROCESS_RESTART" else "FGS_QUEUE_PASS:$activeTrigger"
                        )

                        // Tahap 2 Pemeriksaan Kelayakan Transfer: jika antrean kosong & tidak ada unduhan aktif, segera berhenti!
                        val eligibleNow = locator.orchestrator.hasEligibleTransferWork(isManualTrigger = manualNow)
                        val pendingSnapshot = locator.dao.getPendingItemsForWorker()
                        if (!eligibleNow && !locator.orchestrator.hasActiveTransfersOrDownloads()) {
                            val shouldLoopAgain = synchronized(startStopLock) { rerunQueuePass }
                            if (shouldLoopAgain) {
                                continue
                            }
                            stopReasonForSession = if (pendingSnapshot.isEmpty()) {
                                "QUEUE_EMPTY"
                            } else {
                                "NO_ELIGIBLE_ITEMS_NOW"
                            }
                            finalDbStatus = if (pendingSnapshot.isEmpty()) "EMPTY" else "DEFERRED_TO_WORKMANAGER"
                            break
                        }

                        // Tahap 3 Eksekusi Transfer Aktif (Upload & Download/Restore)
                        val firstCandidate = pendingSnapshot.firstOrNull()
                        transitionLifecycleState(ServiceLifecycleState.TRANSFER_RUNNING)
                        SystemDiagnosticTracker.recordServiceLifecycle(
                            context = applicationContext,
                            event = "SERVICE_TRANSFER_STARTED",
                            startId = activeStartIdSnapshot,
                            trigger = activeTrigger,
                            serviceStatus = ServiceLifecycleState.TRANSFER_RUNNING.name,
                            stopReason = "NONE",
                            transferId = firstCandidate?.id ?: "ACTIVE_BATCH",
                            maskedFileId = firstCandidate?.id ?: "ACTIVE_BATCH",
                            activeJobsCount = locator.orchestrator.activeTransfersMapFlow.value.size.coerceAtLeast(1),
                            pendingJobsCount = pendingSnapshot.size,
                            dbStatus = firstCandidate?.status ?: "TRANSFER_RUNNING",
                            serviceDurationMs = currentServiceDurationMs()
                        )

                        // Catatan penting Tahap 5 (Bagian D):
                        // Pemindaian (MediaStore / SAF) TIDAK dijalankan di dalam Foreground Service transfer.
                        // Service ini murni mengeksekusi antrean transfer yang sudah ada di Room.
                        locator.orchestrator.processPendingQueue(
                            isManualTrigger = manualNow,
                            waitIfAlreadyRunning = true
                        )

                        // Jika masih ada proses download/restore yang sedang berlangsung, tunggu hingga selesai
                        var wakeLockRenewedAt = SystemClock.elapsedRealtime()
                        while (isActive && locator.orchestrator.hasActiveTransfersOrDownloads()) {
                            delay(80L)
                            // Download besar bisa >10 menit: perpanjang wake lock
                            // selama transfer/download masih aktif.
                            if (SystemClock.elapsedRealtime() - wakeLockRenewedAt > 5 * 60_000L) {
                                wakeLockRenewedAt = SystemClock.elapsedRealtime()
                                runCatching { activeWakeLock?.acquire(10 * 60_000L) }
                            }
                        }

                        val remainingAfterPass = locator.dao.getPendingItemsForWorker()
                        SystemDiagnosticTracker.recordServiceLifecycle(
                            context = applicationContext,
                            event = "SERVICE_TRANSFER_FINISHED",
                            startId = activeStartIdSnapshot,
                            trigger = activeTrigger,
                            serviceStatus = ServiceLifecycleState.FOREGROUND_ACTIVE.name,
                            stopReason = "NONE",
                            transferId = firstCandidate?.id ?: "ACTIVE_BATCH",
                            maskedFileId = firstCandidate?.id ?: "ACTIVE_BATCH",
                            activeJobsCount = locator.orchestrator.activeTransfersMapFlow.value.size,
                            pendingJobsCount = remainingAfterPass.size,
                            dbStatus = if (remainingAfterPass.isEmpty()) "COMPLETED_ALL" else "REMAINING_${remainingAfterPass.size}",
                            serviceDurationMs = currentServiceDurationMs()
                        )

                        locator.engineScope.launch(Dispatchers.IO) {
                            runCatching { locator.logger.flushPendingLogsToTelegram() }
                        }
                        val latestSnap = locator.preferences.getSnapshot()
                        if (latestSnap.autoBackupEnabled) {
                            BackupSyncWorker.ensurePersistentSchedulesRegistered(
                                context = applicationContext,
                                autoBackupEnabled = true,
                                policyMode = latestSnap.networkPolicy,
                                triggerSource = "FOREGROUND_SERVICE_QUEUE_END"
                            )
                        }

                        // Tahap 4 Pemeriksaan Ulang Sebelum Stop (Mencegah Start/Stop Race Condition):
                        // Jika ada file baru masuk atau permintaan start baru tepat saat transfer selesai, lanjutkan loop!
                        val nextManualPending = synchronized(startStopLock) { pendingManualTrigger }
                        val hasMoreEligible = locator.orchestrator.hasEligibleTransferWork(isManualTrigger = nextManualPending) ||
                            locator.orchestrator.hasActiveTransfersOrDownloads()
                        val rerunFlag = synchronized(startStopLock) {
                            if (hasMoreEligible) {
                                rerunQueuePass = true
                            }
                            rerunQueuePass
                        }
                        if (!rerunFlag) {
                            stopReasonForSession = "ALL_TRANSFERS_FINISHED"
                            finalDbStatus = if (remainingAfterPass.isEmpty()) "COMPLETED_EMPTY" else "WAITING_CONSTRAINTS"
                            break
                        }
                    } catch (ce: kotlinx.coroutines.CancellationException) {
                        stopReasonForSession = "COROUTINE_CANCELLED"
                        finalDbStatus = "INTERRUPTED"
                        throw ce
                    } catch (t: Throwable) {
                        SystemDiagnosticTracker.record(
                            applicationContext,
                            eventType = "WORK_FAILED",
                            componentName = "BackupForegroundService",
                            status = "RECOVERED",
                            details = "Kesalahan dalam putaran antrean: ${t.message ?: t.javaClass.simpleName}",
                            exceptionClass = t.javaClass.simpleName
                        )
                        stopReasonForSession = "ERROR:${t.javaClass.simpleName}"
                        finalDbStatus = "ERROR_RECOVERED"
                    } finally {
                        releaseWakeLockQuietly(activeWakeLock)
                    }
                }
            } finally {
                val remainingWorkers = activeServiceWorkersCounter.decrementAndGet().coerceAtLeast(0)
                SystemDiagnosticTracker.recordActiveConcurrency(
                    context = applicationContext,
                    activeWorkers = remainingWorkers,
                    activeCoroutines = if (locator.isOrchestratorInitialized) locator.orchestrator.currentActiveCoroutinesCount() else 0,
                    componentName = "BackupForegroundService"
                )

                val finalSnap = runCatching { locator.preferences.getSnapshot() }.getOrNull()
                if (finalSnap?.autoBackupEnabled == true) {
                    BackupSyncWorker.ensurePersistentSchedulesRegistered(
                        context = applicationContext,
                        autoBackupEnabled = true,
                        policyMode = finalSnap.networkPolicy,
                        triggerSource = "FOREGROUND_SERVICE_IDLE"
                    )
                    val remainingPending = runCatching { locator.dao.getPendingItemsForWorker().isNotEmpty() }.getOrDefault(false)
                    if (remainingPending) {
                        BackupSyncWorker.enqueuePendingRecoveryWork(
                            context = applicationContext,
                            triggerSource = "FGS_DEFERRED_REMAINING_QUEUE"
                        )
                    }
                }

                if (lastStartStatus != ForegroundStartStatus.STOPPED_ON_TIMEOUT) {
                    if (shouldKeepStandbyServiceAlive(applicationContext)) {
                        transitionLifecycleState(ServiceLifecycleState.FOREGROUND_ACTIVE)
                        // Antrean selesai: paksa siaga menggantikan progres
                        // terakhir, kecuali pratinjau/unduhan lain masih
                        // aktif di luar antrean ini.
                        if (!locator.isOrchestratorInitialized ||
                            locator.orchestrator.activeTransfersMapFlow.value.isEmpty()
                        ) {
                            enterStandbyMonitoringMode(applicationContext, forceUpdate = true)
                        }
                        ensureStandbyMonitorLoopRunning()
                        SystemDiagnosticTracker.recordServiceLifecycle(
                            context = applicationContext,
                            event = "SERVICE_IDLE",
                            startId = synchronized(startStopLock) { currentStartId.takeIf { it > 0 } ?: startId },
                            trigger = lastTriggerSource,
                            serviceStatus = ServiceLifecycleState.FOREGROUND_ACTIVE.name,
                            stopReason = "STANDBY_24X7_KEPT_ALIVE",
                            activeJobsCount = 0,
                            pendingJobsCount = runCatching { locator.dao.getPendingItemsForWorker().size }.getOrDefault(0),
                            dbStatus = finalDbStatus,
                            serviceDurationMs = currentServiceDurationMs()
                        )
                    } else {
                        stopServiceWhenIdleInternal(
                            startIdToStop = synchronized(startStopLock) { currentStartId.takeIf { it > 0 } ?: startId },
                            trigger = lastTriggerSource,
                            stopReason = stopReasonForSession,
                            dbStatus = finalDbStatus
                        )
                    }
                }
            }
        }
    }

    private fun ensureStandbyMonitorLoopRunning() {
        if (Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) {
            return
        }
        if (standbyMonitorJob?.isActive == true) {
            return
        }
        standbyMonitorJob = serviceScope.launch {
            val locator = ServiceLocator.getInstance(applicationContext)
            // Beta.9: cek rutin pertama setelah 10 menit, bukan langsung
            // saat service bangkit (media tetap instan via observer).
            var lastIncrementalCheckAtMs = System.currentTimeMillis()
            var lastScheduleEnsureAtMs = 0L
            var lastStandbyScanFoundZero = false
            var tick = 0L
            while (isActive) {
                delay(STANDBY_WATCH_INTERVAL_MS)
                tick++
                // Seluruh tick dibungkus: exception snapshot/scan tidak boleh
                // membunuh loop permanen (single point of failure beta.5).
                runCatching {
                    val snap = locator.preferences.getCachedSnapshot()
                    if (!snap.autoBackupEnabled || !snap.standby24x7Enabled) {
                        setStandbyWatchSessionRequested(applicationContext, false)
                        val stillBusy = queueExecutionJob?.isActive == true ||
                            (locator.isOrchestratorInitialized && locator.orchestrator.hasActiveTransfersOrDownloads())
                        if (!stillBusy) {
                            stopServiceWhenIdleInternal(
                                startIdToStop = synchronized(startStopLock) { currentStartId },
                                trigger = "STANDBY_MONITOR_DISABLED",
                                stopReason = "STANDBY_OR_AUTO_DISABLED",
                                dbStatus = "IDLE"
                            )
                        }
                        return@runCatching
                    }

                    // REPOST-FIRST: notifikasi siaga dipulihkan sebelum langkah
                    // lain yang bisa exception/menggantung.
                    runCatching {
                        val activeTransfersNow = locator.isOrchestratorInitialized &&
                            (locator.orchestrator.hasActiveTransfersOrDownloads() ||
                                locator.orchestrator.activeTransfersMapFlow.value.isNotEmpty())
                        // Pulihkan juga bila 4109 masih menampilkan progres
                        // basi (transfer/pratinjau selesai tanpa transisi
                        // yang tertangkap observer), bukan hanya bila hilang.
                        val staleProgressPosted =
                            lastPostedNotificationKey?.startsWith("PROGRESS|") == true
                        if (!activeTransfersNow &&
                            (staleProgressPosted ||
                                !isStandbyNotificationActiveInSystem(applicationContext))
                        ) {
                            enterStandbyMonitoringMode(
                                applicationContext,
                                forceUpdate = staleProgressPosted
                            )
                            SystemDiagnosticTracker.record(
                                applicationContext,
                                eventType = "STANDBY_NOTIFICATION_REPOSTED",
                                componentName = "BackupForegroundService",
                                status = "REPOSTED",
                                details = "Notifikasi siaga hilang dan diposting ulang oleh loop standby (tick=$tick)"
                            )
                        }
                    }.onFailure { err ->
                        SystemDiagnosticTracker.record(
                            applicationContext,
                            eventType = "STANDBY_LOOP_STEP_FAILED",
                            componentName = "BackupForegroundService",
                            status = "REPOST_FAILED",
                            details = err.message ?: "repost gagal",
                            exceptionClass = err.javaClass.simpleName
                        )
                    }

                    if (tick % 30L == 0L) {
                        BackgroundEventLog.append(
                            applicationContext,
                            "STANDBY_HEARTBEAT",
                            "BackupForegroundService",
                            "ALIVE",
                            "tick=$tick notifActive=" +
                                isStandbyNotificationActiveInSystem(applicationContext)
                        )
                    }

                    runCatching { locator.mediaScanner.registerObserversIfNeeded() }
                        .onFailure { err ->
                            SystemDiagnosticTracker.record(
                                applicationContext,
                                eventType = "STANDBY_LOOP_STEP_FAILED",
                                componentName = "BackupForegroundService",
                                status = "OBSERVER_FAILED",
                                details = err.message ?: "registerObservers gagal",
                                exceptionClass = err.javaClass.simpleName
                            )
                        }

                    // IPC jadwal cukup 15 menit sekali; tiap 15 dtk hanya
                    // mengundang kill Vivo.
                    val nowForSchedulesMs = System.currentTimeMillis()
                    if (nowForSchedulesMs - lastScheduleEnsureAtMs >= 60 * 60_000L) {
                        lastScheduleEnsureAtMs = nowForSchedulesMs
                        runCatching {
                            BackupSyncWorker.ensurePersistentSchedulesRegistered(
                                context = applicationContext,
                                autoBackupEnabled = true,
                                policyMode = snap.networkPolicy,
                                triggerSource = "STANDBY_24X7_LOOP"
                            )
                            MediaTriggerJobService.scheduleNativeRecoveryJobs(
                                context = applicationContext,
                                autoBackupEnabled = true
                            )
                        }.onFailure { err ->
                            SystemDiagnosticTracker.record(
                                applicationContext,
                                eventType = "STANDBY_LOOP_STEP_FAILED",
                                componentName = "BackupForegroundService",
                                status = "SCHEDULE_FAILED",
                                details = err.message ?: "ensure schedules gagal",
                                exceptionClass = err.javaClass.simpleName
                            )
                        }
                    }

                    val nowMs = System.currentTimeMillis()
                    // Beta.9: dirty SAF saja tidak urgent tiap tick; SAF dicek
                    // berkala 10 menit. Media tetap instan.
                    val hasUrgentDirty = BackupSyncWorker.hasDirtyMediaEventPending() ||
                        locator.mediaScanner.pendingWriteUris.isNotEmpty()
                    val scanThrottleMs = if (lastStandbyScanFoundZero) 5 * 60_000L else 2 * 60_000L
                    val routineDue = (nowMs - lastIncrementalCheckAtMs) >= 30 * 60_000L
                    if ((hasUrgentDirty && nowMs - lastIncrementalCheckAtMs >= scanThrottleMs) ||
                        (routineDue && locator.preferences.tryClaimBackgroundScan(
                            com.example.data.prefs.AppPreferencesRepository.BACKGROUND_SCAN_GATE_MS, nowMs
                        ))) {
                        lastIncrementalCheckAtMs = nowMs
                        BackupSyncWorker.clearDirtyMediaEventForStandbyScan()
                        // Scan/flush diberi timeout agar tidak menggantung tick.
                        val newlyFound = withTimeoutOrNull(90_000L) {
                            runCatching {
                                locator.mediaScanner.requestMediaScan(
                                    source = com.example.backup.ScanTriggerSource.WATCHDOG,
                                    recentWindowMs = 30 * 60_000L
                                )
                            }.getOrDefault(0)
                        } ?: 0
                        lastStandbyScanFoundZero = newlyFound == 0
                        val hasSafFolders = runCatching {
                            locator.dao.getEnabledMonitoredFolders().isNotEmpty()
                        }.getOrDefault(false)
                        if (hasSafFolders) {
                            withTimeoutOrNull(90_000L) {
                                runCatching {
                                    locator.mediaScanner.requestSafScan(
                                        explicitTreeUri = null,
                                        source = com.example.backup.ScanTriggerSource.WATCHDOG
                                    )
                                }
                            }
                        }
                        if (newlyFound > 0 || locator.orchestrator.hasEligibleTransferWork(isManualTrigger = false)) {
                            ensureQueueExecutionRunning(
                                isManualTrigger = false,
                                startId = synchronized(startStopLock) { currentStartId },
                                triggerSource = "STANDBY_WATCHDOG_DISCOVERY",
                                isProcessRestart = false,
                                scheduleSystemJobsOnStart = false
                            )
                        }
                    }
                    if (tick % 10L == 0L) withTimeoutOrNull(30_000L) {
                        runCatching { locator.logger.flushPendingLogsToTelegram() }
                    }
                }.onFailure { err ->
                    if (err is CancellationException) throw err
                    SystemDiagnosticTracker.record(
                        applicationContext,
                        eventType = "STANDBY_LOOP_STEP_FAILED",
                        componentName = "BackupForegroundService",
                        status = "TICK_FAILED",
                        details = err.message ?: "tick standby gagal",
                        exceptionClass = err.javaClass.simpleName
                    )
                }
                // Keluar loop hanya bila standby/auto memang dimatikan.
                val latest = runCatching { locator.preferences.getOrHydrateCachedSnapshot() }
                    .getOrNull()
                if (latest != null && (!latest.autoBackupEnabled || !latest.standby24x7Enabled)) {
                    break
                }
            }
        }
    }

    private fun stopServiceWhenIdleInternal(
        startIdToStop: Int,
        trigger: String,
        stopReason: String,
        dbStatus: String
    ) {
        val durationMs = currentServiceDurationMs()
        // Invalide trailing progres agar 4109 tidak muncul lagi setelah
        // notifikasi foreground dicabut di bawah.
        notificationCallSeq.incrementAndGet()
        lastPostedNotificationKey = null
        synchronized(startStopLock) {
            transitionLifecycleState(ServiceLifecycleState.IDLE)
            transitionLifecycleState(ServiceLifecycleState.STOPPING)
            isServiceCurrentlyForeground = false
            if (lastStartStatus != ForegroundStartStatus.STOPPED_ON_TIMEOUT) {
                lastStartStatus = ForegroundStartStatus.STOPPED_NORMALLY
            }
        }
        SystemDiagnosticTracker.recordServiceLifecycle(
            context = applicationContext,
            event = "SERVICE_IDLE",
            startId = startIdToStop,
            trigger = trigger,
            serviceStatus = ServiceLifecycleState.IDLE.name,
            stopReason = stopReason,
            activeJobsCount = 0,
            pendingJobsCount = 0,
            dbStatus = dbStatus,
            serviceDurationMs = durationMs
        )
        SystemDiagnosticTracker.recordServiceLifecycle(
            context = applicationContext,
            event = "SERVICE_STOP_REQUESTED",
            startId = startIdToStop,
            trigger = trigger,
            serviceStatus = ServiceLifecycleState.STOPPING.name,
            stopReason = stopReason,
            activeJobsCount = 0,
            pendingJobsCount = 0,
            dbStatus = dbStatus,
            serviceDurationMs = durationMs
        )
        stopForegroundCompat(removeNotification = true)
        if (startIdToStop > 0) {
            stopSelfResult(startIdToStop)
        } else {
            stopSelf()
        }
        synchronized(startStopLock) {
            transitionLifecycleState(ServiceLifecycleState.STOPPED)
        }
        SystemDiagnosticTracker.recordServiceLifecycle(
            context = applicationContext,
            event = "SERVICE_STOPPED",
            startId = startIdToStop,
            trigger = trigger,
            serviceStatus = ServiceLifecycleState.STOPPED.name,
            stopReason = stopReason,
            activeJobsCount = 0,
            pendingJobsCount = 0,
            dbStatus = dbStatus,
            serviceDurationMs = durationMs
        )
    }

    override fun onTimeout(startId: Int) {
        handleDataSyncTimeout(startId = startId, fgsType = ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        handleDataSyncTimeout(startId = startId, fgsType = fgsType)
    }

    internal fun handleDataSyncTimeout(startId: Int, fgsType: Int) {
        val reason = "Batas waktu eksekusi Foreground Service dataSync Android 15+ tercapai (startId=$startId, type=$fgsType). Menghentikan service dengan aman dan mengalihkan kelanjutan antrean ke WorkManager."
        val durationMs = currentServiceDurationMs()
        lastDataSyncTimeoutAtMs = SystemClock.elapsedRealtime()
        isServiceCurrentlyForeground = false
        lastStartErrorReason = reason
        transitionLifecycleState(ServiceLifecycleState.STOPPING)
        recordDiagnostic(
            status = ForegroundStartStatus.STOPPED_ON_TIMEOUT,
            action = "onTimeout",
            reason = reason
        )
        SystemDiagnosticTracker.recordServiceLifecycle(
            context = applicationContext,
            event = "SERVICE_TIMEOUT",
            startId = startId,
            trigger = "onTimeout(type=$fgsType)",
            serviceStatus = ServiceLifecycleState.STOPPING.name,
            stopReason = "FGS_DATA_SYNC_TIMEOUT",
            dbStatus = "INTERRUPTING_FOR_TIMEOUT",
            serviceDurationMs = durationMs
        )
        SystemDiagnosticTracker.recordServiceLifecycle(
            context = applicationContext,
            event = "SERVICE_INTERRUPTED",
            startId = startId,
            trigger = "onTimeout(type=$fgsType)",
            serviceStatus = ServiceLifecycleState.STOPPING.name,
            stopReason = "FGS_DATA_SYNC_TIMEOUT",
            dbStatus = "PARTIAL_OR_QUEUED_SAVED",
            serviceDurationMs = durationMs
        )
        SystemDiagnosticTracker.record(
            this,
            eventType = "BACKGROUND_SERVICE_STATE",
            componentName = "BackupForegroundService",
            status = "STOPPED_ON_TIMEOUT",
            details = reason
        )
        runCatching {
            val appCtx = applicationContext
            val locator = ServiceLocator.getInstance(appCtx)
            queueExecutionJob?.cancel()
            progressObserverJob?.cancel()
            if (locator.isOrchestratorInitialized) {
                if (Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) {
                    kotlinx.coroutines.runBlocking(Dispatchers.IO) {
                        runCatching { locator.orchestrator.interruptActiveTransfersOnTimeout(reason) }
                    }
                } else {
                    locator.engineScope.launch {
                        runCatching { locator.orchestrator.interruptActiveTransfersOnTimeout(reason) }
                    }
                }
            }
            locator.engineScope.launch {
                runCatching {
                    locator.logger.log(
                        level = "WARN",
                        category = "SERVICE",
                        title = "Batas Waktu Foreground Service dataSync Tercapai",
                        message = reason
                    )
                }
            }
            val snap = locator.preferences.getCachedSnapshot()
            BackupSyncWorker.ensurePersistentSchedulesRegistered(
                context = appCtx,
                autoBackupEnabled = snap.autoBackupEnabled,
                policyMode = snap.networkPolicy,
                triggerSource = "FGS_TIMEOUT"
            )
            BackupSyncWorker.enqueuePendingRecoveryWork(appCtx, triggerSource = "FGS_TIMEOUT")
            if (snap.autoBackupEnabled) {
                NotificationLanguageSync.sync(appCtx)
                postTransientAutoRecoveryNotification(
                    context = appCtx,
                    triggerSource = "FGS_DATA_SYNC_TIMEOUT",
                    title = tr("Auto-Recovery • Dialihkan ke Latar Belakang", "Auto-Recovery • Moved to Background"),
                    content = tr("Batas waktu sesi transfer tercapai; kelanjutan backup otomatis dialihkan aman ke WorkManager.", "The transfer session time limit was reached; automatic backup will safely continue via WorkManager."),
                    bypassCooldown = true
                )
            }
            stopForegroundCompat(removeNotification = true)
            stopSelf(startId)
            transitionLifecycleState(ServiceLifecycleState.STOPPED)
            SystemDiagnosticTracker.recordServiceLifecycle(
                context = appCtx,
                event = "SERVICE_STOPPED",
                startId = startId,
                trigger = "onTimeout",
                serviceStatus = ServiceLifecycleState.STOPPED.name,
                stopReason = "STOPPED_ON_TIMEOUT",
                dbStatus = "DELEGATED_TO_WORKMANAGER",
                serviceDurationMs = durationMs
            )
            return
        }
        stopForegroundCompat(removeNotification = true)
        stopSelf(startId)
        transitionLifecycleState(ServiceLifecycleState.STOPPED)
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        runCatching {
            val appCtx = applicationContext
            if (!Build.FINGERPRINT.equals("robolectric", ignoreCase = true) &&
                !UserManagerCompat.isUserUnlocked(appCtx)
            ) {
                BootRecoveryReceiver.scheduleWatchdogAlarm(appCtx)
                return
            }
            val locator = ServiceLocator.getInstance(appCtx)
            val snap = locator.preferences.getOrHydrateCachedSnapshot()
            val autoEnabled = snap.autoBackupEnabled
            recordDiagnostic(
                status = if (isServiceCurrentlyForeground) ForegroundStartStatus.RUNNING_FOREGROUND else ForegroundStartStatus.DELEGATED_TO_WORKMANAGER,
                action = "onTaskRemoved",
                reason = "Aplikasi dikeluarkan dari Recents (autoBackupEnabled=$autoEnabled). Memastikan jadwal WorkManager tetap aktif."
            )
            SystemDiagnosticTracker.recordServiceLifecycle(
                context = appCtx,
                event = "SERVICE_TASK_REMOVED",
                startId = currentStartId,
                trigger = rootIntent?.action ?: "TASK_REMOVED",
                serviceStatus = if (isServiceCurrentlyForeground) "RUNNING_FOREGROUND" else "DELEGATED_TO_WORKMANAGER",
                stopReason = "USER_SWIPE_RECENTS(autoBackupEnabled=$autoEnabled)",
                serviceDurationMs = currentServiceDurationMs()
            )
            SystemDiagnosticTracker.record(
                appCtx,
                eventType = "BACKGROUND_SERVICE_STATE",
                componentName = "BackupForegroundService",
                status = "TASK_REMOVED",
                details = "Aplikasi di-swipe dari Recents (autoBackupEnabled=$autoEnabled)"
            )
            if (autoEnabled) {
                BackupSyncWorker.ensurePersistentSchedulesRegistered(
                    context = appCtx,
                    autoBackupEnabled = true,
                    policyMode = snap.networkPolicy,
                    triggerSource = "TASK_REMOVED"
                )
                MediaTriggerJobService.scheduleNativeRecoveryJobs(
                    context = appCtx,
                    autoBackupEnabled = true
                )
                BootRecoveryReceiver.scheduleWatchdogAlarm(appCtx, delayMs = 60_000L)
                BackupSyncWorker.enqueuePendingRecoveryWork(appCtx, triggerSource = "TASK_REMOVED")
                if (snap.standby24x7Enabled && canStartForegroundServiceFromBackground(appCtx)) {
                    locator.engineScope.launch {
                        delay(350L)
                        runCatching { startStandbyWatchService(appCtx) }
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        val wasRunning = isServiceCurrentlyForeground || (queueExecutionJob?.isActive == true) || (standbyMonitorJob?.isActive == true)
        stopForegroundCompat(removeNotification = true)
        if (activeServiceInstance === this) {
            activeServiceInstance = null
        }
        standbyMonitorJob?.cancel()
        progressObserverJob?.cancel()
        queueExecutionJob?.cancel()
        serviceScope.cancel()
        if (wasRunning && currentLifecycleState != ServiceLifecycleState.STOPPED) {
            SystemDiagnosticTracker.recordServiceLifecycle(
                context = applicationContext,
                event = "SERVICE_INTERRUPTED",
                startId = currentStartId,
                trigger = "Service.onDestroy",
                serviceStatus = ServiceLifecycleState.STOPPED.name,
                stopReason = lastStartErrorReason ?: "DESTROYED_WHILE_ACTIVE",
                serviceDurationMs = currentServiceDurationMs()
            )
        }
        transitionLifecycleState(ServiceLifecycleState.STOPPED)
        SystemDiagnosticTracker.recordServiceLifecycle(
            context = applicationContext,
            event = "SERVICE_DESTROY",
            startId = currentStartId,
            trigger = "Service.onDestroy",
            serviceStatus = "DESTROYED",
            stopReason = lastStartErrorReason ?: lastStartStatus.name,
            serviceDurationMs = currentServiceDurationMs()
        )
        SystemDiagnosticTracker.recordServiceLifecycle(
            context = applicationContext,
            event = "SERVICE_STOPPED",
            startId = currentStartId,
            trigger = "Service.onDestroy",
            serviceStatus = ServiceLifecycleState.STOPPED.name,
            stopReason = lastStartErrorReason ?: lastStartStatus.name,
            serviceDurationMs = currentServiceDurationMs()
        )
        SystemDiagnosticTracker.recordMemorySnapshot(
            context = applicationContext,
            stage = "FGS_STOP_NORMAL",
            componentName = "BackupForegroundService"
        )
        SystemDiagnosticTracker.record(
            this,
            eventType = "SERVICE_ON_DESTROY",
            componentName = "BackupForegroundService",
            status = "DESTROYED",
            details = "BackupForegroundService onDestroy dipanggil oleh sistem/stopSelf"
        )
        SystemDiagnosticTracker.record(
            this,
            eventType = "BACKGROUND_SERVICE_STATE",
            componentName = "BackupForegroundService",
            status = "DESTROYED",
            details = "onDestroy"
        )
        runCatching {
            val appCtx = applicationContext
            val snap = ServiceLocator.getInstance(appCtx).preferences.getCachedSnapshot()
            if (snap.autoBackupEnabled) {
                BackupSyncWorker.ensurePersistentSchedulesRegistered(
                    context = appCtx,
                    autoBackupEnabled = true,
                    policyMode = snap.networkPolicy,
                    triggerSource = "FGS_ON_DESTROY"
                )
                MediaTriggerJobService.scheduleNativeRecoveryJobs(
                    context = appCtx,
                    autoBackupEnabled = true
                )
                if (snap.standby24x7Enabled) {
                    // Selalu pasang watchdog 60 dtk saat standby ON, termasuk
                    // self-stop bersih yang sebelumnya menekan pemulihan.
                    BootRecoveryReceiver.scheduleWatchdogAlarm(appCtx, delayMs = 60_000L)
                }
            }
        }
        super.onDestroy()
    }

    private fun startForegroundCompat(
        notification: Notification,
        action: String = ACTION_START_QUEUE,
        startId: Int = -1,
        trigger: String = action,
        useSpecialUseType: Boolean = false
    ): Boolean {
        return try {
            simulatedStartForegroundPromotionFailure?.let { throw it }
            val resolvedType = if (useSpecialUseType && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            } else {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    resolvedType
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            isServiceCurrentlyForeground = true
            lastStartErrorReason = null
            transitionLifecycleState(ServiceLifecycleState.FOREGROUND_ACTIVE)
            recordDiagnostic(
                status = ForegroundStartStatus.RUNNING_FOREGROUND,
                action = action,
                reason = if (useSpecialUseType) {
                    "Service berhasil dipromosikan ke Foreground (specialUse 24/7 Standby)."
                } else {
                    "Service berhasil dipromosikan ke Foreground (dataSync)."
                }
            )
            SystemDiagnosticTracker.recordServiceLifecycle(
                context = applicationContext,
                event = "SERVICE_FOREGROUND",
                startId = startId,
                trigger = trigger,
                serviceStatus = ServiceLifecycleState.FOREGROUND_ACTIVE.name,
                stopReason = "NONE",
                serviceDurationMs = currentServiceDurationMs()
            )
            SystemDiagnosticTracker.recordServiceLifecycle(
                context = applicationContext,
                event = "SERVICE_FOREGROUND_ENTER",
                startId = startId,
                trigger = trigger,
                serviceStatus = "ACTIVE_FOREGROUND",
                stopReason = "NONE",
                serviceDurationMs = currentServiceDurationMs()
            )
            SystemDiagnosticTracker.record(
                this,
                eventType = "SERVICE_STARTED",
                componentName = "BackupForegroundService",
                status = "STARTED",
                details = "BackupForegroundService berhasil berjalan di foreground (action=$action, startId=$startId)"
            )
            SystemDiagnosticTracker.record(
                this,
                eventType = "BACKGROUND_SERVICE_STATE",
                componentName = "BackupForegroundService",
                status = "ACTIVE_FOREGROUND",
                details = "Service aktif di foreground (action=$action, startId=$startId)"
            )
            true
        } catch (t: Throwable) {
            isServiceCurrentlyForeground = false
            transitionLifecycleState(ServiceLifecycleState.ERROR)
            val safeMsg = "${t.javaClass.simpleName}: ${t.message ?: "Gagal memanggil startForeground"}"
            lastStartErrorReason = safeMsg
            recordDiagnostic(
                status = ForegroundStartStatus.FAILED_START_FOREGROUND_PROMOTION,
                action = action,
                reason = safeMsg,
                exceptionClass = t.javaClass.simpleName
            )
            SystemDiagnosticTracker.recordServiceLifecycle(
                context = applicationContext,
                event = "SERVICE_START_FAILED",
                startId = startId,
                trigger = trigger,
                serviceStatus = ServiceLifecycleState.ERROR.name,
                stopReason = safeMsg,
                exceptionClass = t.javaClass.simpleName,
                serviceDurationMs = currentServiceDurationMs()
            )
            runCatching {
                val appCtx = applicationContext
                ServiceLocator.getInstance(appCtx).engineScope.launch {
                    runCatching {
                        ServiceLocator.getInstance(appCtx).logger.log(
                            level = "WARN",
                            category = "SERVICE",
                            title = "Gagal Memulai Foreground Service (startForeground)",
                            message = "Aksi: $action | Penyebab: $safeMsg. Mengalihkan eksekusi ke WorkManager."
                        )
                    }
                }
            }
            false
        }
    }

    private fun stopForegroundCompat(removeNotification: Boolean = true) {
        isServiceCurrentlyForeground = false
        if (removeNotification) {
            lastNotifiedCompletedCount = -1
            lastNotifiedRemainingCount = -1
            lastNotifiedIconMode = null
        }
        runCatching {
            if (removeNotification) {
                stopForeground(STOP_FOREGROUND_REMOVE)
                cancelStandbyNotificationIfStandbyOff(applicationContext)
            } else {
                stopForeground(STOP_FOREGROUND_DETACH)
            }
        }
    }

    data class TransferNotificationSnapshot(
        val notificationId: Int,
        val isCompletion: Boolean,
        val title: String,
        val content: String,
        val completedFilesCount: Int,
        val remainingFilesCount: Int,
        val overallProgressPercent: Int?,
        val iconMode: NotificationIconMode = NotificationIconMode.STANDBY_SCAN_BOX,
        val smallIconResId: Int = iconMode.resolveSmallIconResId(),
        val timestampMillis: Long = System.currentTimeMillis()
    )

    companion object {
        const val CHANNEL_ID = "gfar_telegram_backup_transfer_channel"
        const val COMPLETION_CHANNEL_ID = "gfar_telegram_backup_completion_channel_v2"
        const val RECOVERY_CHANNEL_ID = "gfar_telegram_auto_recovery_channel"
        const val NOTIFICATION_ID = 4109
        // ID terpisah untuk WorkManager SystemForegroundService: memakai 4109
        // membuat worker selesai mencabut notifikasi siaga FGS (tabrakan ID).
        const val WORKER_NOTIFICATION_ID = 4116
        const val COMPLETION_NOTIFICATION_ID = 4110
        const val RECOVERY_NOTIFICATION_ID = 4112
        const val TRANSIENT_RECOVERY_TIMEOUT_MS = 8_000L
        const val ROUTINE_RECOVERY_NOTIFY_COOLDOWN_MS = 10 * 60_000L
        const val STANDBY_NOTIFICATION_TITLE = "Keepbox Siaga"
        const val STANDBY_NOTIFICATION_CONTENT = "Keepbox siaga memantau foto, vidio, musik dan file baru di latar belakang"
        const val ACTION_START_QUEUE = "com.example.worker.action.START_QUEUE"
        const val ACTION_START_STANDBY_WATCH = "com.example.worker.action.START_STANDBY_WATCH"
        const val ACTION_STOP_SERVICE = "com.example.worker.action.STOP_SERVICE"
        const val ACTION_PAUSE_ALL_TRANSFERS = "com.example.worker.action.PAUSE_ALL_TRANSFERS"
        const val ACTION_RESUME_ALL_TRANSFERS = "com.example.worker.action.RESUME_ALL_TRANSFERS"
        const val ACTION_CANCEL_ALL_TRANSFERS = "com.example.worker.action.CANCEL_ALL_TRANSFERS"
        const val EXTRA_MANUAL_TRIGGER = "extra_manual_trigger"
        const val EXTRA_TRIGGER_REASON = "extra_trigger_reason"
        const val EXTRA_STOP_REASON = "extra_stop_reason"
        const val STANDBY_WATCH_INTERVAL_MS = 60_000L
        private const val STANDBY_PREFS_NAME = "backup_fgs_standby_prefs"
        private const val KEY_STANDBY_WATCH_REQUESTED = "standby_watch_requested"
        private const val MIN_PROGRESS_NOTIFY_INTERVAL_MS = 2_000L

        // Satu kunci bersama untuk notifikasi 4109: posting progres menimpa
        // kunci siaga (dan sebaliknya), jadi transisi drained -> siaga tidak
        // pernah terblokir gerbang siaga lama saat 4109 masih menampilkan
        // progres transfer/pratinjau (bug beta.9: stuck 100%/20%).
        @Volatile private var lastPostedNotificationKey: String? = null

        // Urutan panggilan notifikasi: update progres yang tertahan throttle
        // 2 detik hanya boleh diposting trailing bila tidak ada panggilan
        // yang lebih baru (progres lain, siaga, atau selesai) sesudahnya.
        private val notificationCallSeq = java.util.concurrent.atomic.AtomicLong(0L)
        private val trailingProgressLock = Any()
        @Volatile private var trailingProgressJob: Job? = null
        @Volatile private var pendingTrailingProgressSeq: Long = -1L
        @Volatile private var pendingTrailingProgressAction: (() -> Unit)? = null
        private val notificationChannelEnsured = java.util.concurrent.atomic.AtomicBoolean(false)

        @Volatile
        internal var isStandbyWatchSessionRequested: Boolean = false

        internal fun setStandbyWatchSessionRequested(context: Context, requested: Boolean) {
            isStandbyWatchSessionRequested = requested
            runCatching {
                context.applicationContext
                    .getSharedPreferences(STANDBY_PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putBoolean(KEY_STANDBY_WATCH_REQUESTED, requested)
                    .apply()
            }
        }

        internal fun isPersistedStandbyWatchRequested(context: Context): Boolean {
            return runCatching {
                context.applicationContext
                    .getSharedPreferences(STANDBY_PREFS_NAME, Context.MODE_PRIVATE)
                    .getBoolean(KEY_STANDBY_WATCH_REQUESTED, false)
            }.getOrDefault(false)
        }

        fun shouldKeepStandbyServiceAlive(context: Context): Boolean {
            // Preferensi adalah sumber kebenaran: flag sesi in-memory hilang
            // saat proses dibunuh, dan mengandalkan flag itu membuat standby
            // tidak pernah hidup lagi sampai pengguna membuka aplikasi.
            val locator = ServiceLocator.getInstance(context.applicationContext)
            val snap = locator.preferences.getOrHydrateCachedSnapshot()
            return snap.autoBackupEnabled && snap.standby24x7Enabled
        }

        /**
         * Satu-satunya jalur membatalkan notifikasi siaga/transfer (4109).
         * Selama Mode Siaga ON notifikasi TIDAK pernah dibatalkan; sebagai
         * gantinya mode siaga diposting ulang. Flag in-memory
         * [isServiceCurrentlyForeground] mudah false palsu setelah proses
         * dibunuh, jadi gerbangnya preferensi terhidrasi.
         */
        fun cancelStandbyNotificationIfStandbyOff(context: Context) {
            val appCtx = context.applicationContext
            if (shouldKeepStandbyServiceAlive(appCtx)) {
                enterStandbyMonitoringMode(appCtx, forceUpdate = true)
                return
            }
            // Batalkan trailing progres agar tidak menghidupkan lagi 4109
            // setelah notifikasi dicabut.
            notificationCallSeq.incrementAndGet()
            lastPostedNotificationKey = null
            synchronized(trailingProgressLock) {
                pendingTrailingProgressAction = null
                trailingProgressJob?.cancel()
                trailingProgressJob = null
            }
            runCatching {
                val nm = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                nm?.cancel(NOTIFICATION_ID)
            }
        }

        fun canStartForegroundServiceFromBackground(context: Context): Boolean {
            val appCtx = context.applicationContext
            if (isAppProcessInForeground(appCtx)) return true
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
            return runCatching {
                val pm = appCtx.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
                pm.isIgnoringBatteryOptimizations(appCtx.packageName)
            }.getOrDefault(false)
        }

        private fun isMainThreadOnDevice(): Boolean {
            return android.os.Looper.myLooper() == android.os.Looper.getMainLooper() &&
                !Build.FINGERPRINT.equals("robolectric", ignoreCase = true)
        }

        internal val startStopLock = Any()
        private val historyListLock = Any()
        internal val activeServiceWorkersCounter = java.util.concurrent.atomic.AtomicInteger(0)

        private val _lifecycleStateFlow = kotlinx.coroutines.flow.MutableStateFlow(ServiceLifecycleState.IDLE)
        val lifecycleStateFlow: kotlinx.coroutines.flow.StateFlow<ServiceLifecycleState> = _lifecycleStateFlow
        val currentLifecycleState: ServiceLifecycleState
            get() = _lifecycleStateFlow.value

        val stateTransitionHistory = java.util.concurrent.CopyOnWriteArrayList<ServiceLifecycleState>()

        @Volatile
        internal var rerunQueuePass: Boolean = false

        @Volatile
        internal var pendingManualTrigger: Boolean = false

        @Volatile
        internal var lastTriggerSource: String = "START_QUEUE"

        @Volatile
        var currentStartId: Int = -1
            internal set

        @Volatile
        internal var serviceCreatedAtElapsedMs: Long = 0L

        @Volatile
        var isServiceCurrentlyForeground: Boolean = false
            internal set

        @Volatile
        var lastStartStatus: ForegroundStartStatus = ForegroundStartStatus.IDLE
            internal set

        @Volatile
        var lastStartErrorReason: String? = null
            internal set

        @Volatile
        var lastDataSyncTimeoutAtMs: Long = 0L
            internal set

        fun isWithinDataSyncTimeoutCooldown(cooldownMs: Long = 60 * 60_000L): Boolean {
            val lastTimeout = lastDataSyncTimeoutAtMs
            if (lastTimeout <= 0L) return false
            val elapsed = SystemClock.elapsedRealtime() - lastTimeout
            return elapsed in 0L until cooldownMs
        }

        fun isAppProcessInForeground(context: Context): Boolean {
            return runCatching {
                val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? android.app.ActivityManager
                    ?: return false
                val myPid = android.os.Process.myPid()
                am.runningAppProcesses?.any { proc ->
                    proc.pid == myPid &&
                        proc.importance <= android.app.ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
                } == true
            }.getOrDefault(false)
        }

        @Volatile
        var simulatedStartForegroundServiceFailure: Throwable? = null

        @Volatile
        var simulatedStartForegroundPromotionFailure: Throwable? = null

        val recordedServiceDiagnostics = java.util.concurrent.CopyOnWriteArrayList<ForegroundServiceDiagnosticEvent>()

        @Volatile
        internal var activeServiceInstance: BackupForegroundService? = null

        @Volatile
        private var lastProgressNotifyAtMs: Long = 0L

        @Volatile
        private var lastNotifiedCompletedCount: Int = -1

        @Volatile
        private var lastNotifiedRemainingCount: Int = -1

        @Volatile
        private var lastNotifiedIconMode: NotificationIconMode? = null

        @Volatile
        internal var lastAutoRecoveryNotifyElapsedMs: Long = 0L

        data class AutoRecoveryNotificationEvent(
            val triggerSource: String,
            val title: String,
            val content: String,
            val recoveredCount: Int,
            val pendingCount: Int,
            val timeoutMs: Long,
            val postedToOs: Boolean,
            val timestampMillis: Long = System.currentTimeMillis()
        )

        val recordedNotifications = java.util.concurrent.CopyOnWriteArrayList<TransferNotificationSnapshot>()
        val recordedRecoveryNotifications = java.util.concurrent.CopyOnWriteArrayList<AutoRecoveryNotificationEvent>()

        internal fun transitionLifecycleState(newState: ServiceLifecycleState) {
            synchronized(historyListLock) {
                _lifecycleStateFlow.value = newState
                stateTransitionHistory.add(newState)
                while (stateTransitionHistory.size > 300) {
                    stateTransitionHistory.removeAt(0)
                }
            }
        }

        internal fun currentServiceDurationMs(): Long {
            val createdAt = serviceCreatedAtElapsedMs
            if (createdAt <= 0L) return 0L
            return (SystemClock.elapsedRealtime() - createdAt).coerceAtLeast(0L)
        }

        internal fun recordDiagnostic(
            status: ForegroundStartStatus,
            action: String,
            reason: String,
            exceptionClass: String? = null
        ) {
            lastStartStatus = status
            val event = ForegroundServiceDiagnosticEvent(
                status = status,
                action = action,
                reason = reason,
                exceptionClass = exceptionClass,
                timestampMillis = System.currentTimeMillis()
            )
            synchronized(historyListLock) {
                recordedServiceDiagnostics.add(event)
                while (recordedServiceDiagnostics.size > 200) {
                    recordedServiceDiagnostics.removeAt(0)
                }
            }
            val mappedEventType = when (status) {
                ForegroundStartStatus.RUNNING_FOREGROUND -> "SERVICE_STARTED"
                ForegroundStartStatus.STOPPED_NORMALLY, ForegroundStartStatus.STOPPED_ON_TIMEOUT -> "SERVICE_STOPPED"
                ForegroundStartStatus.FAILED_START_FOREGROUND_SERVICE, ForegroundStartStatus.FAILED_START_FOREGROUND_PROMOTION -> "SERVICE_START_FAILED"
                else -> null
            }
            if (mappedEventType != null) {
                SystemDiagnosticTracker.record(
                    null,
                    eventType = mappedEventType,
                    componentName = "BackupForegroundService",
                    status = status.name,
                    details = "Aksi: $action | $reason",
                    exceptionClass = exceptionClass
                )
            }
        }

        fun clearRecordedNotifications() {
            NotificationLanguageSync.resetForTesting()
            synchronized(historyListLock) {
                recordedNotifications.clear()
                recordedRecoveryNotifications.clear()
                recordedServiceDiagnostics.clear()
                stateTransitionHistory.clear()
            }
            _lifecycleStateFlow.value = ServiceLifecycleState.IDLE
            currentStartId = -1
            rerunQueuePass = false
            pendingManualTrigger = false
            lastTriggerSource = "START_QUEUE"
            serviceCreatedAtElapsedMs = 0L
            SystemDiagnosticTracker.clearAll()
            notificationCallSeq.incrementAndGet()
            lastPostedNotificationKey = null
            synchronized(trailingProgressLock) {
                pendingTrailingProgressAction = null
                trailingProgressJob?.cancel()
                trailingProgressJob = null
            }
            lastProgressNotifyAtMs = 0L
            lastNotifiedCompletedCount = -1
            lastNotifiedRemainingCount = -1
            lastNotifiedIconMode = null
            lastAutoRecoveryNotifyElapsedMs = 0L
            isStandbyWatchSessionRequested = false
            isServiceCurrentlyForeground = false
            activeServiceInstance = null
            lastStartStatus = ForegroundStartStatus.IDLE
            lastStartErrorReason = null
            lastDataSyncTimeoutAtMs = 0L
            simulatedStartForegroundServiceFailure = null
            simulatedStartForegroundPromotionFailure = null
            activeServiceWorkersCounter.set(0)
        }

        fun resetDiagnosticsForTesting(context: Context? = null) {
            clearRecordedNotifications()
            if (context != null) {
                runCatching {
                    context.applicationContext
                        .getSharedPreferences(STANDBY_PREFS_NAME, Context.MODE_PRIVATE)
                        .edit()
                        .clear()
                        .commit()
                }
            }
        }

        internal fun acquirePartialWakeLock(
            context: Context,
            tag: String,
            timeoutMs: Long
        ): PowerManager.WakeLock? {
            return runCatching {
                val pm = context.applicationContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
                    ?: return null
                pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, tag).apply {
                    setReferenceCounted(false)
                    acquire(timeoutMs)
                }
            }.getOrNull()
        }

        internal fun releaseWakeLockQuietly(wakeLock: PowerManager.WakeLock?) {
            runCatching {
                if (wakeLock?.isHeld == true) {
                    wakeLock.release()
                }
            }
        }

        fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                if (notificationChannelEnsured.get() && !Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) {
                    return
                }
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
                if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                    val channel = NotificationChannel(
                        CHANNEL_ID,
                        "Transfer & Auto Backup Telegram",
                        NotificationManager.IMPORTANCE_LOW
                    ).apply {
                        description = "Menampilkan progres transfer dan status pencadangan otomatis di latar belakang."
                        setShowBadge(false)
                    }
                    nm.createNotificationChannel(channel)
                }
                if (nm.getNotificationChannel(COMPLETION_CHANNEL_ID) == null) {
                    val completionChannel = NotificationChannel(
                        COMPLETION_CHANNEL_ID,
                        "Hasil Transfer & Backup Selesai",
                        NotificationManager.IMPORTANCE_DEFAULT
                    ).apply {
                        description = "Menampilkan pemberitahuan saat backup atau unduhan Telegram selesai."
                        setShowBadge(true)
                        enableLights(true)
                    }
                    nm.createNotificationChannel(completionChannel)
                }
                if (nm.getNotificationChannel(RECOVERY_CHANNEL_ID) == null) {
                    val recoveryChannel = NotificationChannel(
                        RECOVERY_CHANNEL_ID,
                        "Auto-Recovery & Status Backup",
                        NotificationManager.IMPORTANCE_DEFAULT
                    ).apply {
                        description = "Menampilkan notifikasi saat aplikasi melakukan auto-recovery atau catch-up di latar belakang."
                        setShowBadge(true)
                        setSound(null, null)
                        enableVibration(false)
                        enableLights(false)
                    }
                    nm.createNotificationChannel(recoveryChannel)
                }
                notificationChannelEnsured.set(true)
            }
        }

        /**
         * Menampilkan notifikasi auto-recovery / catch-up latar belakang.
         * Jika `timeoutMs <= 0L`, notifikasi tetap tampil sampai pengguna mengetuk atau menggesernya.
         */
        fun postTransientAutoRecoveryNotification(
            context: Context,
            triggerSource: String,
            title: String = tr("Auto-Recovery Aktif • Aplikasi Tetap Hidup", "Auto-Recovery Active • App Still Running"),
            content: String,
            recoveredCount: Int = 0,
            pendingCount: Int = 0,
            bypassCooldown: Boolean = false,
            timeoutMs: Long = TRANSIENT_RECOVERY_TIMEOUT_MS
        ): Boolean {
            val appCtx = context.applicationContext
            NotificationLanguageSync.sync(appCtx)
            val locator = ServiceLocator.getInstance(appCtx)
            if (!locator.preferences.getOrHydrateCachedSnapshot().autoBackupEnabled) {
                return false
            }

            val nowElapsed = SystemClock.elapsedRealtime()
            val lastNotifiedElapsed = lastAutoRecoveryNotifyElapsedMs
            if (!bypassCooldown &&
                lastNotifiedElapsed > 0L &&
                (nowElapsed - lastNotifiedElapsed) in 0L until ROUTINE_RECOVERY_NOTIFY_COOLDOWN_MS
            ) {
                return false
            }

            val clampedTimeoutMs = if (timeoutMs <= 0L) 0L else timeoutMs.coerceIn(3_000L, 600_000L)
            val nm = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            val canPostToOs = nm != null && nm.areNotificationsEnabled() && (
                Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                    Build.FINGERPRINT.equals("robolectric", ignoreCase = true) ||
                    androidx.core.content.ContextCompat.checkSelfPermission(
                        appCtx,
                        android.Manifest.permission.POST_NOTIFICATIONS
                    ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                )

            var posted = false
            if (canPostToOs && nm != null) {
                runCatching {
                    ensureChannel(appCtx)
                    val openAppIntent = Intent(appCtx, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    }
                    val pendingIntentFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    } else {
                        PendingIntent.FLAG_UPDATE_CURRENT
                    }
                    val openAppPendingIntent = PendingIntent.getActivity(
                        appCtx,
                        RECOVERY_NOTIFICATION_ID,
                        openAppIntent,
                        pendingIntentFlags
                    )
                    val builder = NotificationCompat.Builder(appCtx, RECOVERY_CHANNEL_ID)
                        .setSmallIcon(NotificationIconMode.STANDBY_SCAN_BOX.resolveSmallIconResId())
                        .setLargeIcon(KeepboxNotificationIcon.largeIcon(appCtx))
                        .setContentTitle(title)
                        .setContentText(content)
                        .setStyle(NotificationCompat.BigTextStyle().bigText(content))
                        .setOngoing(false)
                        .setAutoCancel(true)
                        .setOnlyAlertOnce(true)
                        .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                        .setCategory(NotificationCompat.CATEGORY_STATUS)
                        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                        .setContentIntent(openAppPendingIntent)
                    if (clampedTimeoutMs > 0L) {
                        builder.setSilent(true)
                        builder.setTimeoutAfter(clampedTimeoutMs)
                    }
                    val notification = builder.build()

                    nm.notify(RECOVERY_NOTIFICATION_ID, notification)
                    posted = true
                    if (clampedTimeoutMs > 0L && !Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) {
                        locator.engineScope.launch {
                            delay(clampedTimeoutMs + 400L)
                            if (lastAutoRecoveryNotifyElapsedMs == nowElapsed) {
                                runCatching { nm.cancel(RECOVERY_NOTIFICATION_ID) }
                            }
                        }
                    }
                }
            }

            if (posted || Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) {
                lastAutoRecoveryNotifyElapsedMs = nowElapsed
            }

            synchronized(historyListLock) {
                recordedRecoveryNotifications.add(
                    AutoRecoveryNotificationEvent(
                        triggerSource = triggerSource,
                        title = title,
                        content = content,
                        recoveredCount = recoveredCount,
                        pendingCount = pendingCount,
                        timeoutMs = clampedTimeoutMs,
                        postedToOs = posted
                    )
                )
                while (recordedRecoveryNotifications.size > 100) {
                    recordedRecoveryNotifications.removeAt(0)
                }

                recordedNotifications.add(
                    TransferNotificationSnapshot(
                        notificationId = RECOVERY_NOTIFICATION_ID,
                        isCompletion = false,
                        title = title,
                        content = content,
                        completedFilesCount = recoveredCount,
                        remainingFilesCount = pendingCount,
                        overallProgressPercent = null,
                        iconMode = NotificationIconMode.STANDBY_SCAN_BOX,
                        smallIconResId = NotificationIconMode.STANDBY_SCAN_BOX.resolveSmallIconResId()
                    )
                )
                while (recordedNotifications.size > 200) {
                    recordedNotifications.removeAt(0)
                }
            }

            SystemDiagnosticTracker.record(
                appCtx,
                eventType = "PROCESS_RECOVERY",
                componentName = "AutoRecoveryNotifier",
                status = if (posted) "NOTIFIED" else "PERMISSION_SKIPPED",
                details = "Notifikasi sesaat auto-recovery (${clampedTimeoutMs}ms, trigger=$triggerSource, recovered=$recoveredCount, pending=$pendingCount)"
            )
            return posted
        }

        fun buildUploadNotification(
            context: Context,
            title: String,
            content: String,
            progressPercent: Int?,
            isOngoing: Boolean = true,
            indeterminate: Boolean = true,
            iconMode: NotificationIconMode = if (isOngoing) {
                NotificationIconMode.STANDBY_SCAN_BOX
            } else {
                NotificationIconMode.COMPLETED_BOX
            }
        ): Notification {
            NotificationLanguageSync.sync(context)
            ensureChannel(context)
            val openAppIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntentFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }
            val pendingIntent = PendingIntent.getActivity(context, 0, openAppIntent, pendingIntentFlags)

            val smallIcon = iconMode.resolveSmallIconResId()

            val isCompletionNotification = !isOngoing && iconMode == NotificationIconMode.COMPLETED_BOX
            val targetChannelId = if (isCompletionNotification) COMPLETION_CHANNEL_ID else CHANNEL_ID
            val targetPriority = if (isCompletionNotification) {
                NotificationCompat.PRIORITY_DEFAULT
            } else {
                NotificationCompat.PRIORITY_LOW
            }
            val targetCategory = if (isCompletionNotification) {
                NotificationCompat.CATEGORY_STATUS
            } else {
                NotificationCompat.CATEGORY_SERVICE
            }

            val builder = NotificationCompat.Builder(context, targetChannelId)
                .setSmallIcon(smallIcon)
                .setLargeIcon(KeepboxNotificationIcon.largeIcon(context))
                .setContentTitle(title)
                .setContentText(content)
                .setStyle(NotificationCompat.BigTextStyle().bigText(content))
                .setOngoing(isOngoing)
                .setAutoCancel(!isOngoing)
                .setOnlyAlertOnce(true)
                .setPriority(targetPriority)
                .setCategory(targetCategory)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
                .setContentIntent(pendingIntent)

            if (isOngoing) {
                val dismissIntent = Intent(context.applicationContext, BootRecoveryReceiver::class.java).apply {
                    action = BootRecoveryReceiver.ACTION_NOTIFICATION_DISMISSED
                }
                val dismissPendingIntent = PendingIntent.getBroadcast(
                    context.applicationContext,
                    NOTIFICATION_ID,
                    dismissIntent,
                    pendingIntentFlags
                )
                builder.setDeleteIntent(dismissPendingIntent)

                // Aksi Jeda/Batal hanya saat transfer benar-benar berjalan:
                // ikon siaga/selesai tidak pernah menampilkannya, dan pada
                // 100% tidak ada lagi yang bisa dijeda/dibatalkan.
                if ((iconMode == NotificationIconMode.UPLOADING_ANIMATED_UP ||
                        iconMode == NotificationIconMode.DOWNLOADING_ANIMATED_DOWN) &&
                    (progressPercent == null || progressPercent < 100)
                ) {
                    val pauseIntent = Intent(context.applicationContext, BackupForegroundService::class.java).apply {
                        action = ACTION_PAUSE_ALL_TRANSFERS
                    }
                    val pausePendingIntent = PendingIntent.getService(
                        context.applicationContext,
                        NOTIFICATION_ID + 1,
                        pauseIntent,
                        pendingIntentFlags
                    )
                    val cancelIntent = Intent(context.applicationContext, BackupForegroundService::class.java).apply {
                        action = ACTION_CANCEL_ALL_TRANSFERS
                    }
                    val cancelPendingIntent = PendingIntent.getService(
                        context.applicationContext,
                        NOTIFICATION_ID + 2,
                        cancelIntent,
                        pendingIntentFlags
                    )
                    builder.addAction(android.R.drawable.ic_media_pause, tr("Jeda", "Pause"), pausePendingIntent)
                    builder.addAction(android.R.drawable.ic_menu_close_clear_cancel, tr("Batal", "Cancel"), cancelPendingIntent)
                }

                if (progressPercent != null && progressPercent > 0) {
                    builder.setProgress(100, progressPercent.coerceIn(0, 100), false)
                } else if (indeterminate) {
                    builder.setProgress(100, 0, true)
                } else {
                    builder.setProgress(0, 0, false)
                }
            } else {
                builder.setProgress(0, 0, false)
            }
            val built = builder.build()
            if (isOngoing) {
                built.flags = built.flags or Notification.FLAG_ONGOING_EVENT or Notification.FLAG_NO_CLEAR
            }
            return built
        }

        /**
         * Posting trailing untuk update progres yang tertahan throttle:
         * hanya satu job terjadwal, aksi terbaru yang menang, dan aksi
         * dibuang bila panggilan notifikasi yang lebih baru (progres lain,
         * siaga, selesai, pencabutan) sudah terjadi sesudahnya agar progres
         * basi tidak menghidupkan lagi notifikasi transfer.
         */
        private fun scheduleTrailingProgressUpdate(
            context: Context,
            callSeq: Long,
            action: () -> Unit
        ) {
            synchronized(trailingProgressLock) {
                pendingTrailingProgressSeq = callSeq
                pendingTrailingProgressAction = action
                if (trailingProgressJob?.isActive == true) return
                val remainingMs = (MIN_PROGRESS_NOTIFY_INTERVAL_MS -
                    (System.currentTimeMillis() - lastProgressNotifyAtMs))
                    .coerceIn(50L, MIN_PROGRESS_NOTIFY_INTERVAL_MS)
                trailingProgressJob = ServiceLocator.getInstance(context.applicationContext)
                    .engineScope.launch {
                        delay(remainingMs)
                        val pendingSeq: Long
                        val pendingAction: (() -> Unit)?
                        synchronized(trailingProgressLock) {
                            pendingSeq = pendingTrailingProgressSeq
                            pendingAction = pendingTrailingProgressAction
                            pendingTrailingProgressAction = null
                            trailingProgressJob = null
                        }
                        if (pendingAction != null && pendingSeq == notificationCallSeq.get()) {
                            pendingAction.invoke()
                        }
                    }
            }
        }

        /**
         * Memperbarui notifikasi progres yang sama (NOTIFICATION_ID = 4109) secara ter-throttle
         * agar tidak memicu ANR atau pembuatan notifikasi berulang.
         */
        fun updateProgressNotification(
            context: Context,
            title: String,
            content: String,
            completedFilesCount: Int,
            remainingFilesCount: Int,
            overallProgressPercent: Int?,
            forceUpdate: Boolean = false,
            iconMode: NotificationIconMode = NotificationIconMode.UPLOADING_ANIMATED_UP
        ) {
            NotificationLanguageSync.sync(context)
            val callSeq = notificationCallSeq.incrementAndGet()
            val now = System.currentTimeMillis()
            val iconChanged = iconMode != lastNotifiedIconMode
            val countsChanged = completedFilesCount != lastNotifiedCompletedCount ||
                remainingFilesCount != lastNotifiedRemainingCount
            val gateKey = "PROGRESS|$title|$content|${overallProgressPercent ?: -1}|$iconMode"
            if (!forceUpdate && gateKey == lastPostedNotificationKey && isStandbyNotificationActiveInSystem(context)) return
            if (!forceUpdate && (now - lastProgressNotifyAtMs) < MIN_PROGRESS_NOTIFY_INTERVAL_MS) {
                // Jangan buang update terakhir (mis. 100%) karena lantai
                // throttle 2 detik: jadwalkan posting trailing saat lantai
                // berakhir, kecuali ada panggilan yang lebih baru sesudahnya.
                scheduleTrailingProgressUpdate(context, callSeq) {
                    updateProgressNotification(
                        context = context.applicationContext,
                        title = title,
                        content = content,
                        completedFilesCount = completedFilesCount,
                        remainingFilesCount = remainingFilesCount,
                        overallProgressPercent = overallProgressPercent,
                        forceUpdate = true,
                        iconMode = iconMode
                    )
                }
                return
            }
            lastPostedNotificationKey = gateKey
            lastProgressNotifyAtMs = now
            lastNotifiedCompletedCount = completedFilesCount
            lastNotifiedRemainingCount = remainingFilesCount
            lastNotifiedIconMode = iconMode

            val snapshot = TransferNotificationSnapshot(
                notificationId = NOTIFICATION_ID,
                isCompletion = false,
                title = title,
                content = content,
                completedFilesCount = completedFilesCount,
                remainingFilesCount = remainingFilesCount,
                overallProgressPercent = overallProgressPercent,
                iconMode = iconMode,
                smallIconResId = iconMode.resolveSmallIconResId(),
                timestampMillis = now
            )
            synchronized(historyListLock) {
                recordedNotifications.add(snapshot)
                while (recordedNotifications.size > 200) {
                    recordedNotifications.removeAt(0)
                }
            }

            runCatching {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
                if (!nm.areNotificationsEnabled()) return
                val isStandbyMode = iconMode == NotificationIconMode.STANDBY_SCAN_BOX && overallProgressPercent == null
                val notification = buildUploadNotification(
                    context = context,
                    title = title,
                    content = content,
                    progressPercent = overallProgressPercent,
                    isOngoing = true,
                    indeterminate = !isStandbyMode && overallProgressPercent == null,
                    iconMode = iconMode
                )
                nm.notify(NOTIFICATION_ID, notification)
            }
        }

        /**
         * Menampilkan notifikasi penyelesaian saat seluruh pekerjaan terkait dalam sesi transfer selesai.
         */
        fun postCompletionNotification(
            context: Context,
            title: String,
            content: String,
            completedFilesCount: Int,
            failedFilesCount: Int = 0
        ) {
            NotificationLanguageSync.sync(context)
            val now = System.currentTimeMillis()
            // Invalide trailing progres: update 100% yang tertahan throttle
            // tidak boleh muncul lagi setelah transfer dinyatakan selesai.
            notificationCallSeq.incrementAndGet()
            lastNotifiedCompletedCount = -1
            lastNotifiedRemainingCount = -1
            lastNotifiedIconMode = null
            val snapshot = TransferNotificationSnapshot(
                notificationId = COMPLETION_NOTIFICATION_ID,
                isCompletion = true,
                title = title,
                content = content,
                completedFilesCount = completedFilesCount,
                remainingFilesCount = 0,
                overallProgressPercent = 100,
                iconMode = NotificationIconMode.COMPLETED_BOX,
                smallIconResId = NotificationIconMode.COMPLETED_BOX.resolveSmallIconResId(),
                timestampMillis = now
            )
            synchronized(historyListLock) {
                recordedNotifications.add(snapshot)
                while (recordedNotifications.size > 200) {
                    recordedNotifications.removeAt(0)
                }
            }

            runCatching {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
                if (!isServiceCurrentlyForeground) {
                    cancelStandbyNotificationIfStandbyOff(context)
                }
                if (!nm.areNotificationsEnabled()) return
                val notification = buildUploadNotification(
                    context = context,
                    title = title,
                    content = content,
                    progressPercent = null,
                    isOngoing = false,
                    indeterminate = false,
                    iconMode = NotificationIconMode.COMPLETED_BOX
                )
                nm.notify(COMPLETION_NOTIFICATION_ID, notification)
            }
        }

        /**
         * Menghapus notifikasi penyelesaian unduhan/pratinjau dari bar notifikasi.
         */
        fun dismissCompletionNotification(context: Context) {
            runCatching {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                nm?.cancel(COMPLETION_NOTIFICATION_ID)
            }
        }

        /**
         * Memperbarui snapshot notifikasi ke mode Siaga tanpa pernah menyalakan Foreground Service idle.
         */
        fun enterStandbyMonitoringMode(context: Context, forceUpdate: Boolean = false) {
            val appCtx = context.applicationContext
            NotificationLanguageSync.sync(appCtx)
            val now = System.currentTimeMillis()
            val standbyTitle = tr(STANDBY_NOTIFICATION_TITLE, "Keepbox Standby")
            val standbyContent = tr(STANDBY_NOTIFICATION_CONTENT, "Keepbox is on standby, watching for new photos, videos, music, and files in the background")
            val standbyKey = "STANDBY|$standbyTitle|$standbyContent"
            // Gerbang hanya berlaku bila yang terakhir diposting ke 4109
            // memang siaga ini; forceUpdate (transisi drained) melewatinya.
            // Beta.11: siaga yang sudah tampil tidak diposting ulang hanya
            // untuk menyegarkan timestamp ("14 menit lalu" -> "Sekarang"
            // memicu kill Vivo), termasuk saat forceUpdate dari jalur
            // bangun berkala. Transisi dari progres tetap jalan karena
            // kunci terakhirnya PROGRESS, bukan STANDBY.
            if (standbyKey == lastPostedNotificationKey &&
                isStandbyNotificationActiveInSystem(appCtx)
            ) return
            notificationCallSeq.incrementAndGet()
            lastPostedNotificationKey = standbyKey
            // Progres transfer berikutnya boleh tampil seketika, tidak
            // tertahan lantai throttle dari posting sebelum siaga.
            lastProgressNotifyAtMs = 0L
            lastNotifiedCompletedCount = -1
            lastNotifiedRemainingCount = -1
            lastNotifiedIconMode = NotificationIconMode.STANDBY_SCAN_BOX
            val snapshot = TransferNotificationSnapshot(
                notificationId = NOTIFICATION_ID,
                isCompletion = false,
                title = standbyTitle,
                content = standbyContent,
                completedFilesCount = 0,
                remainingFilesCount = 0,
                overallProgressPercent = null,
                iconMode = NotificationIconMode.STANDBY_SCAN_BOX,
                smallIconResId = NotificationIconMode.STANDBY_SCAN_BOX.resolveSmallIconResId(),
                timestampMillis = now
            )
            synchronized(historyListLock) {
                recordedNotifications.add(snapshot)
                while (recordedNotifications.size > 200) {
                    recordedNotifications.removeAt(0)
                }
            }

            runCatching {
                val nm = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
                if (!nm.areNotificationsEnabled()) return
                val standbyNotification = buildUploadNotification(
                    context = appCtx,
                    title = standbyTitle,
                    content = standbyContent,
                    progressPercent = null,
                    isOngoing = isServiceCurrentlyForeground || shouldKeepStandbyServiceAlive(appCtx),
                    indeterminate = false,
                    iconMode = NotificationIconMode.STANDBY_SCAN_BOX
                )
                nm.notify(NOTIFICATION_ID, standbyNotification)
            }
        }

        /**
         * Memeriksa apakah notifikasi transfer (NOTIFICATION_ID = 4109) saat ini masih aktif
         * di NotificationManager sistem operasi.
         */
        fun isStandbyNotificationActiveInSystem(context: Context): Boolean {
            return runCatching {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return false
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    nm.activeNotifications.any { it.id == NOTIFICATION_ID }
                } else {
                    recordedNotifications.any { !it.isCompletion && it.notificationId == NOTIFICATION_ID }
                }
            }.getOrDefault(false)
        }

        /**
         * Memperbarui notifikasi progres jika sedang ada transfer aktif,
         * atau menjaga Foreground Service Siaga 24/7 tetap hidup bila fitur aktif.
         */
        fun ensureStandbyNotificationActive(context: Context, forceRepost: Boolean = false): Boolean {
            val appCtx = context.applicationContext
            val locator = ServiceLocator.getInstance(appCtx)
            val snap = locator.preferences.getOrHydrateCachedSnapshot()
            if (!snap.autoBackupEnabled) return false

            val hasActiveTransfers = locator.isOrchestratorInitialized &&
                locator.orchestrator.activeTransfersMapFlow.value.isNotEmpty()
            if (hasActiveTransfers) {
                locator.engineScope.launch {
                    runCatching {
                        locator.orchestrator.refreshAndroidTransferProgressNotification(forceUpdate = true)
                    }
                }
                return true
            }
            if (snap.standby24x7Enabled && shouldKeepStandbyServiceAlive(appCtx)) {
                if (!isServiceCurrentlyForeground) {
                    return startStandbyWatchService(appCtx)
                }
                // 4109 aktif saja tidak cukup: bila yang terakhir diposting
                // progres transfer padahal tidak ada transfer aktif, itu
                // notifikasi basi yang harus diganti siaga.
                val staleProgressPosted = lastPostedNotificationKey?.startsWith("PROGRESS|") == true
                if (forceRepost || staleProgressPosted || !isStandbyNotificationActiveInSystem(appCtx)) {
                    enterStandbyMonitoringMode(appCtx, forceUpdate = forceRepost || staleProgressPosted)
                }
                // Loop bisa mati diam-diam sementara service/notifikasi ada.
                activeServiceInstance?.ensureStandbyMonitorLoopRunning()
                return true
            }
            return isStandbyNotificationActiveInSystem(appCtx)
        }

        /**
         * Memulai Foreground Service khusus saat ada transfer antrean yang memenuhi syarat (eligible).
         * - Jika antrean kosong dan tidak ada download aktif (`checkEligibleWork = true`), service TIDAK dimulai
         *   dan mencatat `SERVICE_IDLE`.
         * - Mengembalikan true HANYA jika panggilan `startForegroundService` berhasil tanpa exception.
         * - Jika ditolak OS di background (Android 12–16), mencatat `SERVICE_START_FAILED` dan mendelegasikan ke WorkManager.
         */
        fun startQueueTransferService(
            context: Context,
            isManualTrigger: Boolean,
            isFromBootBroadcast: Boolean = false,
            triggerReason: String = if (isManualTrigger) "MANUAL_TRANSFER" else "AUTO_QUEUE_TRANSFER",
            checkEligibleWork: Boolean = true
        ): Boolean {
            val appCtx = context.applicationContext
            val locator = ServiceLocator.getInstance(appCtx)

            if (checkEligibleWork && isMainThreadOnDevice()) {
                locator.engineScope.launch {
                    runCatching {
                        startQueueTransferService(
                            context = appCtx,
                            isManualTrigger = isManualTrigger,
                            isFromBootBroadcast = isFromBootBroadcast,
                            triggerReason = triggerReason,
                            checkEligibleWork = true
                        )
                    }
                }
                return true
            }

            val pendingCount: Int
            val activeCount: Int
            val hasWork: Boolean
            if (checkEligibleWork) {
                val activeDownloadsOrUploads = locator.isOrchestratorInitialized &&
                    locator.orchestrator.hasActiveTransfersOrDownloads()
                val pendingList = runCatching {
                    kotlinx.coroutines.runBlocking(Dispatchers.IO) {
                        locator.dao.getPendingItemsForWorker()
                    }
                }.getOrDefault(emptyList())
                pendingCount = pendingList.size
                activeCount = if (locator.isOrchestratorInitialized) {
                    locator.orchestrator.activeTransfersMapFlow.value.size
                } else {
                    0
                }
                val now = System.currentTimeMillis()
                val anyEligiblePending = pendingList.any { item ->
                    when (item.status) {
                        com.example.data.db.JobStatus.PAUSED.name,
                        com.example.data.db.JobStatus.CANCELED.name,
                        com.example.data.db.JobStatus.COMPLETED.name,
                        com.example.data.db.JobStatus.RESTORED.name,
                        com.example.data.db.JobStatus.FAILED_PERMANENT.name -> false
                        com.example.data.db.JobStatus.RETRY_WAIT.name -> isManualTrigger || item.nextRetryAt == null || item.nextRetryAt <= now
                        else -> true
                    }
                }
                hasWork = activeDownloadsOrUploads || anyEligiblePending
                if (!hasWork) {
                    transitionLifecycleState(ServiceLifecycleState.IDLE)
                    SystemDiagnosticTracker.recordServiceLifecycle(
                        context = appCtx,
                        event = "SERVICE_IDLE",
                        startId = currentStartId,
                        trigger = triggerReason,
                        serviceStatus = ServiceLifecycleState.IDLE.name,
                        stopReason = "QUEUE_EMPTY_SKIP_START",
                        activeJobsCount = activeCount,
                        pendingJobsCount = pendingCount,
                        dbStatus = "EMPTY"
                    )
                    return false
                }
            } else {
                pendingCount = 0
                activeCount = 0
            }

            SystemDiagnosticTracker.recordServiceLifecycle(
                context = appCtx,
                event = "SERVICE_REQUESTED",
                startId = currentStartId,
                trigger = triggerReason,
                serviceStatus = ServiceLifecycleState.STARTING.name,
                stopReason = "NONE",
                activeJobsCount = activeCount,
                pendingJobsCount = pendingCount,
                dbStatus = if (pendingCount > 0) "QUEUED_$pendingCount" else "ACTIVE_TRANSFER"
            )
            SystemDiagnosticTracker.record(
                appCtx,
                eventType = "SERVICE_START_REQUESTED",
                componentName = "BackupForegroundService",
                status = "REQUESTED",
                details = "Permintaan memulai transfer antrean (manual=$isManualTrigger, boot=$isFromBootBroadcast, trigger=$triggerReason)"
            )

            if (isFromBootBroadcast && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val msg = "Android 14/15+ melarang memulai Foreground Service dataSync langsung dari BOOT_COMPLETED; mendelegasikan ke WorkManager."
                isServiceCurrentlyForeground = false
                lastStartErrorReason = msg
                transitionLifecycleState(ServiceLifecycleState.IDLE)
                recordDiagnostic(
                    status = ForegroundStartStatus.DELEGATED_TO_WORKMANAGER,
                    action = ACTION_START_QUEUE,
                    reason = msg
                )
                SystemDiagnosticTracker.recordServiceLifecycle(
                    context = appCtx,
                    event = "SERVICE_START_FAILED",
                    startId = currentStartId,
                    trigger = "BOOT_COMPLETED",
                    serviceStatus = "DELEGATED_TO_WORKMANAGER",
                    stopReason = msg,
                    exceptionClass = "BootCompletedFgsRestriction",
                    activeJobsCount = activeCount,
                    pendingJobsCount = pendingCount,
                    dbStatus = "DEFERRED_TO_WORKMANAGER"
                )
                BackupSyncWorker.enqueuePendingRecoveryWork(appCtx, triggerSource = "BOOT_DELEGATED_FGS")
                return false
            }

            return try {
                synchronized(startStopLock) {
                    rerunQueuePass = true
                    if (isManualTrigger) {
                        pendingManualTrigger = true
                    }
                    lastTriggerSource = triggerReason
                    transitionLifecycleState(ServiceLifecycleState.STARTING)
                }
                simulatedStartForegroundServiceFailure?.let { throw it }
                val intent = Intent(appCtx, BackupForegroundService::class.java).apply {
                    action = ACTION_START_QUEUE
                    putExtra(EXTRA_MANUAL_TRIGGER, isManualTrigger)
                    putExtra(EXTRA_TRIGGER_REASON, triggerReason)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    appCtx.startForegroundService(intent)
                } else {
                    appCtx.startService(intent)
                }
                true
            } catch (t: Throwable) {
                isServiceCurrentlyForeground = false
                transitionLifecycleState(ServiceLifecycleState.ERROR)
                val errReason = "${t.javaClass.simpleName}: ${t.message ?: "startForegroundService ditolak sistem"}"
                lastStartErrorReason = errReason
                recordDiagnostic(
                    status = ForegroundStartStatus.FAILED_START_FOREGROUND_SERVICE,
                    action = ACTION_START_QUEUE,
                    reason = errReason,
                    exceptionClass = t.javaClass.simpleName
                )
                SystemDiagnosticTracker.recordServiceLifecycle(
                    context = appCtx,
                    event = "SERVICE_START_FAILED",
                    startId = currentStartId,
                    trigger = triggerReason,
                    serviceStatus = ServiceLifecycleState.ERROR.name,
                    stopReason = errReason,
                    exceptionClass = t.javaClass.simpleName,
                    activeJobsCount = activeCount,
                    pendingJobsCount = pendingCount,
                    dbStatus = "FALLBACK_WORKMANAGER"
                )
                runCatching {
                    ServiceLocator.getInstance(appCtx).engineScope.launch {
                        runCatching {
                            ServiceLocator.getInstance(appCtx).logger.log(
                                level = "WARN",
                                category = "SERVICE",
                                title = "Gagal Memulai Foreground Service Transfer",
                                message = "Penyebab: $errReason. Mengalihkan eksekusi antrean ke WorkManager."
                            )
                        }
                    }
                }
                BackupSyncWorker.enqueuePendingRecoveryWork(appCtx, triggerSource = "FGS_START_REJECTED")
                false
            }
        }

        /**
         * Mengaktifkan pemantauan 24/7 nonstop (ContentObserver + WorkManager + Native JobScheduler +
         * Foreground Service Siaga type `specialUse` pada Android 14+ bila `standby24x7Enabled` aktif).
         */
        fun startStandbyWatchService(context: Context): Boolean {
            val appCtx = context.applicationContext
            val locator = ServiceLocator.getInstance(appCtx)
            val snap = locator.preferences.getOrHydrateCachedSnapshot()
            BackupSyncWorker.ensurePersistentSchedulesRegistered(
                context = appCtx,
                autoBackupEnabled = snap.autoBackupEnabled,
                policyMode = snap.networkPolicy,
                triggerSource = "STANDBY_WATCH_SERVICE"
            )
            MediaTriggerJobService.scheduleNativeRecoveryJobs(
                context = appCtx,
                autoBackupEnabled = snap.autoBackupEnabled
            )
            if (snap.autoBackupEnabled) {
                val isRobolectric = Build.FINGERPRINT.equals("robolectric", ignoreCase = true)
                if (isRobolectric) {
                    locator.mediaScanner.registerObserversIfNeeded()
                } else {
                    locator.engineScope.launch {
                        runCatching { locator.mediaScanner.registerObserversIfNeeded() }
                    }
                }
                if (snap.standby24x7Enabled) {
                    setStandbyWatchSessionRequested(appCtx, true)
                    if (!canStartForegroundServiceFromBackground(appCtx)) {
                        recordDiagnostic(
                            status = ForegroundStartStatus.DELEGATED_TO_WORKMANAGER,
                            action = ACTION_START_STANDBY_WATCH,
                            reason = "Pembatasan FGS background aktif (Android 12+ tanpa pengecualian baterai); mengandalkan WorkManager, JobScheduler, dan Watchdog sampai dibuka."
                        )
                        return true
                    }
                    return try {
                        synchronized(startStopLock) {
                            lastTriggerSource = "STANDBY_WATCH_24X7"
                            if (!isServiceCurrentlyForeground) {
                                transitionLifecycleState(ServiceLifecycleState.STARTING)
                            }
                        }
                        simulatedStartForegroundServiceFailure?.let { throw it }
                        val intent = Intent(appCtx, BackupForegroundService::class.java).apply {
                            action = ACTION_START_STANDBY_WATCH
                            putExtra(EXTRA_TRIGGER_REASON, "STANDBY_WATCH_24X7")
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            appCtx.startForegroundService(intent)
                        } else {
                            appCtx.startService(intent)
                        }
                        true
                    } catch (t: Throwable) {
                        recordDiagnostic(
                            status = ForegroundStartStatus.DELEGATED_TO_WORKMANAGER,
                            action = ACTION_START_STANDBY_WATCH,
                            reason = "FGS standby ditolak di latar belakang (${t.javaClass.simpleName}); melanjutkan via WorkManager & JobScheduler.",
                            exceptionClass = t.javaClass.simpleName
                        )
                        false
                    }
                } else {
                    setStandbyWatchSessionRequested(appCtx, false)
                    val stillBusy = locator.isOrchestratorInitialized &&
                        (locator.orchestrator.hasActiveTransfersOrDownloads() ||
                            locator.orchestrator.activeTransfersMapFlow.value.isNotEmpty())
                    if (isServiceCurrentlyForeground && !stillBusy) {
                        stopQueueTransferService(appCtx, reason = "STANDBY_24X7_DISABLED")
                    }
                    recordDiagnostic(
                        status = ForegroundStartStatus.DELEGATED_TO_WORKMANAGER,
                        action = ACTION_START_STANDBY_WATCH,
                        reason = "Mode Siaga 24/7 dimatikan; pemantauan dijalankan oleh ContentObserver & WorkManager."
                    )
                }
            } else {
                setStandbyWatchSessionRequested(appCtx, false)
                BootRecoveryReceiver.cancelKeepAliveAlarm(appCtx)
                BootRecoveryReceiver.cancelWatchdogAlarm(appCtx)
                MediaTriggerJobService.cancelAllLegacySystemJobs(appCtx)
                if (isServiceCurrentlyForeground) {
                    stopQueueTransferService(appCtx, reason = "AUTO_BACKUP_DISABLED")
                }
            }
            return true
        }

        /**
         * Dipanggil oleh `BackupAndRestoreOrchestrator` ketika suatu batch upload atau download selesai.
         * Jika Mode Siaga 24/7 aktif, service tetap hidup dan notifikasi bersih kembali ke mode Siaga
         * tanpa progres bar 100% yang tersisa; jika tidak aktif, menghentikan service dengan aman.
         */
        fun notifyTransferQueueDrained(context: Context, reason: String = "Seluruh antrean transfer selesai") {
            val appCtx = context.applicationContext
            val locator = ServiceLocator.getInstance(appCtx)
            if (isMainThreadOnDevice()) {
                locator.engineScope.launch {
                    runCatching { notifyTransferQueueDrained(appCtx, reason) }
                }
                return
            }
            val stillHasActive = locator.isOrchestratorInitialized && locator.orchestrator.hasActiveTransfersOrDownloads()
            if (stillHasActive) return
            val hasMoreEligible = runCatching {
                kotlinx.coroutines.runBlocking(Dispatchers.IO) {
                    locator.orchestrator.hasEligibleTransferWork(isManualTrigger = false)
                }
            }.getOrDefault(false)
            if (hasMoreEligible) return
            if (shouldKeepStandbyServiceAlive(appCtx)) {
                if (isServiceCurrentlyForeground || currentLifecycleState in setOf(
                        ServiceLifecycleState.TRANSFER_RUNNING,
                        ServiceLifecycleState.RECOVERING,
                        ServiceLifecycleState.FOREGROUND_ACTIVE,
                        ServiceLifecycleState.STARTING
                    )
                ) {
                    transitionLifecycleState(ServiceLifecycleState.FOREGROUND_ACTIVE)
                    // Transisi drained wajib melewati gerbang siaga: 4109
                    // saat ini masih menampilkan progres transfer terakhir.
                    enterStandbyMonitoringMode(appCtx, forceUpdate = true)
                }
                return
            }
            if (isServiceCurrentlyForeground || currentLifecycleState in setOf(
                    ServiceLifecycleState.STARTING,
                    ServiceLifecycleState.FOREGROUND_ACTIVE,
                    ServiceLifecycleState.TRANSFER_RUNNING,
                    ServiceLifecycleState.RECOVERING
                )
            ) {
                stopQueueTransferService(appCtx, reason = reason)
            } else {
                cancelStandbyNotificationIfStandbyOff(appCtx)
            }
        }

        fun stopQueueTransferService(context: Context, reason: String = "Antrean transfer selesai atau dihentikan pengguna") {
            val appCtx = context.applicationContext
            // Verifikasi snapshot terhidrasi sebelum stop destruktif: snapshot
            // basi/default tidak boleh mematikan standby yang sebenarnya ON.
            val hydrated = runCatching {
                kotlinx.coroutines.runBlocking(Dispatchers.IO) {
                    ServiceLocator.getInstance(appCtx).preferences.getSnapshot()
                }
            }.getOrElse {
                ServiceLocator.getInstance(appCtx).preferences.getOrHydrateCachedSnapshot()
            }
            val explicitDisable = reason.contains("OFF", ignoreCase = true) ||
                reason.contains("DISABLED", ignoreCase = true) ||
                reason.contains("dimatikan", ignoreCase = true)
            if (!explicitDisable && hydrated.autoBackupEnabled && hydrated.standby24x7Enabled) {
                val locator = ServiceLocator.getInstance(appCtx)
                val hasActiveTransfers = locator.isOrchestratorInitialized &&
                    locator.orchestrator.activeTransfersMapFlow.value.isNotEmpty()
                if (!hasActiveTransfers) {
                    enterStandbyMonitoringMode(appCtx, forceUpdate = true)
                }
                activeServiceInstance?.ensureStandbyMonitorLoopRunning()
                SystemDiagnosticTracker.record(
                    appCtx,
                    eventType = "STANDBY_STOP_PREVENTED",
                    componentName = "BackupForegroundService",
                    status = "KEPT_ALIVE",
                    details = "stopQueueTransferService ditahan karena standby ON (reason=$reason)"
                )
                return
            }
            val startIdSnap: Int
            val durationMs = currentServiceDurationMs()
            synchronized(startStopLock) {
                startIdSnap = currentStartId
                rerunQueuePass = false
                pendingManualTrigger = false
                transitionLifecycleState(ServiceLifecycleState.IDLE)
                transitionLifecycleState(ServiceLifecycleState.STOPPING)
                isServiceCurrentlyForeground = false
                lastStartStatus = ForegroundStartStatus.STOPPED_NORMALLY
            }
            SystemDiagnosticTracker.recordServiceLifecycle(
                context = appCtx,
                event = "SERVICE_IDLE",
                startId = startIdSnap,
                trigger = "stopQueueTransferService",
                serviceStatus = ServiceLifecycleState.IDLE.name,
                stopReason = reason,
                activeJobsCount = 0,
                pendingJobsCount = 0,
                dbStatus = "IDLE",
                serviceDurationMs = durationMs
            )
            SystemDiagnosticTracker.recordServiceLifecycle(
                context = appCtx,
                event = "SERVICE_STOP_REQUESTED",
                startId = startIdSnap,
                trigger = "stopQueueTransferService",
                serviceStatus = ServiceLifecycleState.STOPPING.name,
                stopReason = reason,
                activeJobsCount = 0,
                pendingJobsCount = 0,
                dbStatus = "STOPPING",
                serviceDurationMs = durationMs
            )
            SystemDiagnosticTracker.recordMemorySnapshot(
                context = appCtx,
                stage = "FGS_STOP_NORMAL",
                componentName = "BackupForegroundService"
            )
            SystemDiagnosticTracker.record(
                appCtx,
                eventType = "BACKGROUND_SERVICE_STATE",
                componentName = "BackupForegroundService",
                status = "STOP_REQUESTED",
                details = reason
            )
            val liveService = activeServiceInstance
            runCatching {
                liveService?.standbyMonitorJob?.cancel()
                liveService?.stopForegroundCompat(removeNotification = true)
                appCtx.stopService(Intent(appCtx, BackupForegroundService::class.java))
                cancelStandbyNotificationIfStandbyOff(appCtx)
            }
            synchronized(startStopLock) {
                transitionLifecycleState(ServiceLifecycleState.STOPPED)
            }
            SystemDiagnosticTracker.recordServiceLifecycle(
                context = appCtx,
                event = "SERVICE_STOPPED",
                startId = startIdSnap,
                trigger = "stopQueueTransferService",
                serviceStatus = ServiceLifecycleState.STOPPED.name,
                stopReason = reason,
                activeJobsCount = 0,
                pendingJobsCount = 0,
                dbStatus = "STOPPED",
                serviceDurationMs = durationMs
            )
        }
    }
}

/**
 * Kompatibilitas JobService legacy:
 * Pada Tahap 4 (Background Scheduler Consolidation), seluruh penjadwalan persisten
 * (MediaStore ContentUriTrigger, Periodic Reconciliation 30 menit, SAF Reconciliation, dan Pending Queue Recovery)
 * telah dikonsolidasikan sepenuhnya ke WorkManager agar tidak ada duplikasi pemindaian
 * atau rolling heartbeat 45 detik yang membangunkan proses aplikasi terus-menerus.
 *
 * Jika terdapat job lama yang masih tersisa dari versi sebelumnya, kelas ini membatalkan
 * seluruh job JobScheduler manual dan mendelegasikannya ke WorkManager secara aman.
 */
class MediaTriggerJobService : JobService() {

    private val jobScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeNativeJobs = java.util.concurrent.ConcurrentHashMap<Int, Job>()

    override fun onDestroy() {
        activeNativeJobs.values.forEach { it.cancel() }
        activeNativeJobs.clear()
        jobScope.cancel()
        super.onDestroy()
    }

    override fun onStartJob(params: JobParameters?): Boolean {
        val appCtx = applicationContext
        val jobId = params?.jobId ?: JOB_ID_MEDIA_CONTENT_TRIGGER
        val triggeredUris = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            params?.triggeredContentUris?.toList().orEmpty()
        } else {
            emptyList()
        }

        if (jobId == JOB_ID_NATIVE_PERSISTED_RECOVERY_OLD ||
            jobId == JOB_ID_NATIVE_CONTENT_TRIGGER_OLD
        ) {
            // Job ID lama di rentang WorkManager: matikan dan pasang ID baru.
            cancelNativeRecoveryJobs(appCtx)
            val snapOld = ServiceLocator.getInstance(appCtx).preferences.getOrHydrateCachedSnapshot()
            scheduleNativeRecoveryJobs(appCtx, autoBackupEnabled = snapOld.autoBackupEnabled)
            params?.let { jobFinished(it, false) }
            return false
        }

        if (jobId == JOB_ID_NATIVE_PERSISTED_RECOVERY || jobId == JOB_ID_NATIVE_CONTENT_TRIGGER ||
            jobId == JOB_ID_NATIVE_CONTENT_TRIGGER_B || jobId == JOB_ID_NATIVE_CHARGING_TRIGGER
        ) {
            BackgroundEventLog.append(
                appCtx, "NATIVE_JOB_START", "MediaTriggerJobService", "STARTED",
                "jobId=$jobId triggeredUris=${triggeredUris.size}"
            )
            // Arm pasangan ping-pong SEGERA, sebelum scan panjang: bila proses
            // dibunuh di tengah scan, trigger berikutnya sudah terdaftar.
            if (jobId == JOB_ID_NATIVE_CONTENT_TRIGGER ||
                jobId == JOB_ID_NATIVE_CONTENT_TRIGGER_B
            ) {
                scheduleNativeContentTrigger(
                    appCtx,
                    if (jobId == JOB_ID_NATIVE_CONTENT_TRIGGER) {
                        JOB_ID_NATIVE_CONTENT_TRIGGER_B
                    } else {
                        JOB_ID_NATIVE_CONTENT_TRIGGER
                    }
                )
            }
            val snap = ServiceLocator.getInstance(appCtx).preferences.getOrHydrateCachedSnapshot()
            if (!snap.autoBackupEnabled) {
                cancelNativeRecoveryJobs(appCtx)
                params?.let { jobFinished(it, false) }
                return false
            }
            if (Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) {
                kotlinx.coroutines.runBlocking(Dispatchers.IO) {
                    executeNativeJobScanAndDispatch(appCtx, jobId, triggeredUris)
                }
                params?.let { jobFinished(it, false) }
                return false
            }
            activeNativeJobs[jobId]?.cancel()
            lateinit var selfJob: Job
            selfJob = jobScope.launch {
                try {
                    executeNativeJobScanAndDispatch(appCtx, jobId, triggeredUris)
                } finally {
                    activeNativeJobs.remove(jobId, selfJob)
                    // jobFinished DULU: selama job masih berjalan ia ada di
                    // allPendingJobs sehingga re-arm content-trigger jadi no-op
                    // dan trigger mati setelah sekali jalan.
                    runCatching { params?.let { jobFinished(it, false) } }
                    runCatching {
                        val latest = ServiceLocator.getInstance(appCtx).preferences.getOrHydrateCachedSnapshot()
                        scheduleNativeRecoveryJobs(appCtx, autoBackupEnabled = latest.autoBackupEnabled)
                    }
                }
            }
            activeNativeJobs[jobId] = selfJob
            return true
        }

        cancelAllLegacySystemJobs(appCtx)
        SystemDiagnosticTracker.recordSchedulerEvent(
            context = appCtx,
            eventType = "SCHEDULER_DUPLICATE_PREVENTED",
            uniqueWorkName = "LEGACY_JOB_$jobId",
            workId = jobId.toString(),
            schedulerType = "LEGACY_JOB_SCHEDULER",
            triggerSource = "MediaTriggerJobService.onStartJob",
            workState = "CANCELLED",
            resultStatus = "MIGRATED_TO_WORK_MANAGER",
            extraDetails = "Legacy JobId=$jobId dibatalkan dan didelegasikan ke WorkManager (triggeredUris=${triggeredUris.size})"
        )

        val snap = ServiceLocator.getInstance(appCtx).preferences.getCachedSnapshot()
        if (snap.autoBackupEnabled) {
            BackupSyncWorker.ensurePersistentSchedulesRegistered(
                context = appCtx,
                autoBackupEnabled = true,
                policyMode = snap.networkPolicy,
                triggerSource = "LEGACY_JOB_MIGRATION"
            )
            if (triggeredUris.isNotEmpty()) {
                BackupSyncWorker.enqueueMediaEventScan(
                    context = appCtx,
                    changedUris = triggeredUris,
                    triggerSource = "LEGACY_JOB_SCHEDULER"
                )
            }
        }
        jobFinished(params, false)
        return false
    }

    internal fun runNativeJobForTesting(
        jobId: Int = JOB_ID_NATIVE_CONTENT_TRIGGER,
        triggeredUris: List<android.net.Uri> = emptyList()
    ) {
        val appCtx = applicationContext
        kotlinx.coroutines.runBlocking(Dispatchers.IO) {
            executeNativeJobScanAndDispatch(appCtx, jobId, triggeredUris)
        }
    }

    private suspend fun executeNativeJobScanAndDispatch(
        appCtx: Context,
        jobId: Int,
        triggeredUris: List<android.net.Uri>
    ) {
        runCatching {
            val locator = ServiceLocator.getInstance(appCtx)
            val snap = locator.preferences.getSnapshot()
            if (!snap.autoBackupEnabled) return
            // Beta.13: catat pemicu charging agar re-arm tidak berputar
            // saat charger masih terpasang (job langsung jalan lagi).
            if (jobId == JOB_ID_NATIVE_CHARGING_TRIGGER) {
                markChargingTriggerRun(appCtx)
            }

            scheduleNativeRecoveryJobs(appCtx, autoBackupEnabled = true)
            BackupSyncWorker.ensurePersistentSchedulesRegistered(
                context = appCtx,
                autoBackupEnabled = true,
                policyMode = snap.networkPolicy,
                triggerSource = "NATIVE_JOB_$jobId"
            )
            locator.mediaScanner.registerObserversIfNeeded()
            val recoveredInterrupted = locator.orchestrator.recoverInterruptedJobsIfNeeded(triggerSource = "NATIVE_JOB_$jobId")

            // Beta.11 mode diam: bangun periodik tanpa URI pemicu dan
            // tanpa antrean hanya scan bila gerbang bersama 25 menit
            // lolos; selain itu cukup pasang ulang jadwal lalu tidur,
            // tanpa scan berat, tanpa notifikasi, tanpa flush log.
            val isPeriodicWake = jobId == JOB_ID_NATIVE_PERSISTED_RECOVERY && triggeredUris.isEmpty()
            val pendingBefore = runCatching { locator.dao.getPendingItemsForWorker().size }.getOrDefault(0)
            if (isPeriodicWake && pendingBefore == 0 && recoveredInterrupted == 0 &&
                !locator.preferences.tryClaimBackgroundScan(
                    com.example.data.prefs.AppPreferencesRepository.BACKGROUND_SCAN_GATE_MS
                )
            ) {
                BackgroundEventLog.append(
                    appCtx, "NATIVE_JOB_QUIET_SKIP", "MediaTriggerJobService", "SKIPPED",
                    "jobId=$jobId gate=background_scan"
                )
                return
            }

            val scannedCount = locator.mediaScanner.requestMediaScan(
                source = com.example.backup.ScanTriggerSource.CONTENT_OBSERVER,
                changedUris = triggeredUris,
                recentWindowMs = 60 * 60_000L
            )
            val hasSafFolders = runCatching {
                locator.dao.getEnabledMonitoredFolders().isNotEmpty()
            }.getOrDefault(false)
            val safCount = if (hasSafFolders) {
                locator.mediaScanner.requestSafScan(
                    explicitTreeUri = null,
                    source = com.example.backup.ScanTriggerSource.WORK_MANAGER
                )
            } else {
                0
            }

            // Bangun kosong tidak menyalakan layanan siaga/notifikasi;
            // hanya bila ada file baru atau antrean menunggu.
            val hasWorkAfterScan = scannedCount + safCount > 0 ||
                runCatching { locator.dao.getPendingItemsForWorker().isNotEmpty() }.getOrDefault(false)
            if (hasWorkAfterScan && snap.standby24x7Enabled &&
                !BackupForegroundService.isServiceCurrentlyForeground &&
                BackupForegroundService.canStartForegroundServiceFromBackground(appCtx)
            ) {
                BackupForegroundService.startStandbyWatchService(appCtx)
            }

            val netAllowed = locator.networkPolicyManager.evaluateUploadAllowed(
                settings = snap,
                fileSizeBytes = 0L,
                isManualTrigger = false
            ) is com.example.network.PolicyCheckResult.Allowed

            if (netAllowed &&
                locator.orchestrator.canAttemptAutoDispatchOrSelfHeal() &&
                locator.orchestrator.hasEligibleTransferWork(isManualTrigger = false)
            ) {
                kotlinx.coroutines.withTimeoutOrNull(4 * 60_000L) {
                    locator.orchestrator.processPendingQueue(
                        isManualTrigger = false,
                        waitIfAlreadyRunning = true
                    )
                }
            }
            if (locator.orchestrator.hasRunnablePendingItems(isManualTrigger = false)) {
                BackupSyncWorker.enqueuePendingRecoveryWork(
                    context = appCtx,
                    triggerSource = "NATIVE_JOB_$jobId(scanned=${scannedCount + safCount})"
                )
            }
            if (locator.mediaScanner.pendingWriteUris.isNotEmpty() ||
                locator.preferences.getPersistedPendingMediaUris().isNotEmpty() ||
                (jobId == JOB_ID_NATIVE_CONTENT_TRIGGER && scannedCount + safCount == 0)
            ) {
                // Scan kosong dari trigger bisa berarti baris IS_PENDING kamera
                // belum terlihat; jadwalkan recheck berjenjang seperti jalur WM.
                BackupSyncWorker.schedulePendingWriteFollowUpWork(
                    context = appCtx,
                    attempt = 0,
                    triggerSource = "NATIVE_JOB_IS_PENDING_$jobId"
                )
            }
            val queuedTotal = scannedCount + safCount
            if (queuedTotal > 0) {
                NotificationLanguageSync.sync(appCtx)
                BackupForegroundService.postTransientAutoRecoveryNotification(
                    context = appCtx,
                    triggerSource = "NATIVE_JOB_$jobId",
                    content = tr("Pemulihan latar belakang menemukan $queuedTotal file baru dan memasukkannya ke antrean backup.", "Background recovery found $queuedTotal new files and added them to the backup queue."),
                    pendingCount = queuedTotal,
                    timeoutMs = 60_000L
                )
            }
            BackgroundEventLog.append(
                appCtx, "NATIVE_JOB_DONE", "MediaTriggerJobService", "SUCCESS",
                "jobId=$jobId scanned=$scannedCount saf=$safCount"
            )
            if (queuedTotal > 0) locator.logger.flushPendingLogsToTelegram()
        }.onFailure { error ->
            if (error is kotlinx.coroutines.CancellationException) throw error
            BackgroundEventLog.append(
                appCtx, "NATIVE_JOB_FAILED", "MediaTriggerJobService", "FAILED",
                "jobId=$jobId error=${error.javaClass.simpleName}: ${error.message}"
            )
        }
    }

    override fun onStopJob(params: JobParameters?): Boolean {
        val jobId = params?.jobId ?: -1
        if (jobId == JOB_ID_NATIVE_PERSISTED_RECOVERY_OLD ||
            jobId == JOB_ID_NATIVE_CONTENT_TRIGGER_OLD
        ) {
            cancelNativeRecoveryJobs(applicationContext)
            val snapOld = ServiceLocator.getInstance(applicationContext).preferences.getOrHydrateCachedSnapshot()
            scheduleNativeRecoveryJobs(applicationContext, autoBackupEnabled = snapOld.autoBackupEnabled)
            return false
        }
        if (jobId == JOB_ID_NATIVE_PERSISTED_RECOVERY || jobId == JOB_ID_NATIVE_CONTENT_TRIGGER ||
            jobId == JOB_ID_NATIVE_CONTENT_TRIGGER_B || jobId == JOB_ID_NATIVE_CHARGING_TRIGGER
        ) {
            BackgroundEventLog.append(
                applicationContext, "NATIVE_JOB_STOP", "MediaTriggerJobService", "STOPPED",
                "jobId=$jobId"
            )
            activeNativeJobs.remove(jobId)?.cancel()
            val snap = ServiceLocator.getInstance(applicationContext).preferences.getOrHydrateCachedSnapshot()
            // Satu mekanisme saja: return true = sistem menjadwalkan ulang
            // dengan backoff linear 10 dtk. Schedule eksplisit di sini no-op
            // karena job yang berhenti masih ada di allPendingJobs.
            return snap.autoBackupEnabled
        }
        cancelAllLegacySystemJobs(applicationContext)
        return false
    }

    companion object {
        const val JOB_ID_MEDIA_CONTENT_TRIGGER = 4111
        const val JOB_ID_PERSISTED_BOOT_HEARTBEAT = 4112
        const val JOB_ID_IMMEDIATE_ONE_SHOT = 4113
        const val JOB_ID_ROLLING_HEARTBEAT = 4115

        // ID job pemulihan native (di luar rentang legacy 4111-4115 dan tidak
        // pernah dibatalkan pembersihan legacy). Job periodik persisted
        // bertahan melewati reboot; job content-trigger membangunkan proses
        // saat MediaStore berubah. Keduanya independen dari WorkManager,
        // yang jadwalnya terbukti bisa mati diam-diam di perangkat pengguna.
        // ID harus di atas rentang default WorkManager [0,10000]: ID lama
        // 4211/4212 bisa tertimpa/ditimpa job WorkManager secara diam-diam.
        const val JOB_ID_NATIVE_PERSISTED_RECOVERY = 14211
        const val JOB_ID_NATIVE_CONTENT_TRIGGER = 14212
        // Ping-pong: trigger yang sedang jalan meng-arm ID pasangannya di awal
        // onStartJob, jadi re-arm tidak no-op dan trigger tak mati sekali jalan.
        const val JOB_ID_NATIVE_CONTENT_TRIGGER_B = 14213
        // Beta.13 pemicu charging resmi sistem: JobScheduler menjalankan
        // job ini saat charger terpasang walau proses mati, pengganti
        // ACTION_POWER_CONNECTED yang tidak dikirim ke manifest sejak
        // Android 8. Persisted agar selamat dari reboot.
        const val JOB_ID_NATIVE_CHARGING_TRIGGER = 14214
        const val CHARGING_TRIGGER_COOLDOWN_MS = 30 * 60_000L
        const val JOB_ID_NATIVE_PERSISTED_RECOVERY_OLD = 4211
        const val JOB_ID_NATIVE_CONTENT_TRIGGER_OLD = 4212
        const val NATIVE_RECOVERY_PERIOD_MS = 30 * 60_000L
        const val NATIVE_RECOVERY_FLEX_MS = 10 * 60_000L

        private val nativeScheduleLock = Any()

        private val LEGACY_JOB_IDS = intArrayOf(
            JOB_ID_MEDIA_CONTENT_TRIGGER,
            JOB_ID_PERSISTED_BOOT_HEARTBEAT,
            JOB_ID_IMMEDIATE_ONE_SHOT,
            JOB_ID_ROLLING_HEARTBEAT
        )

        /**
         * Job lama hanya boleh dibatalkan bila komponen servicenya benar-benar
         * [MediaTriggerJobService]. ID lama (4111-4115) berada di dalam rentang ID
         * JobScheduler yang dipakai WorkManager, jadi membatalkan berdasarkan ID saja
         * dapat membunuh job WorkManager (periodik/ContentUriTrigger) sementara
         * database WorkManager tetap menganggapnya ENQUEUED dan kebijakan KEEP
         * tidak pernah mendaftarkannya ulang. Itulah yang membuat pemulihan latar
         * belakang mati permanen sampai aplikasi dibuka.
         */
        internal fun isLegacyJob(jobId: Int, serviceClassName: String?): Boolean =
            jobId in LEGACY_JOB_IDS && serviceClassName == MediaTriggerJobService::class.java.name

        fun cancelAllLegacySystemJobs(context: Context): Int {
            return runCatching {
                val appCtx = context.applicationContext
                val scheduler = appCtx.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return 0
                var cancelled = 0
                for (job in scheduler.allPendingJobs) {
                    if (isLegacyJob(job.id, job.service?.className)) {
                        scheduler.cancel(job.id)
                        cancelled++
                    }
                }
                if (cancelled > 0) {
                    SystemDiagnosticTracker.recordSchedulerEvent(
                        context = appCtx,
                        eventType = "SCHEDULER_CANCELLED",
                        uniqueWorkName = "LEGACY_JOB_SCHEDULER_ALL",
                        workId = LEGACY_JOB_IDS.joinToString(","),
                        schedulerType = "LEGACY_JOB_SCHEDULER",
                        triggerSource = "cancelAllLegacySystemJobs",
                        workState = "CANCELLED",
                        resultStatus = "CANCELLED",
                        extraDetails = "Membatalkan $cancelled job JobScheduler duplikat"
                    )
                }
                cancelled
            }.getOrDefault(0)
        }

        fun hasAnyLegacyPendingJobs(context: Context): Boolean {
            return runCatching {
                val appCtx = context.applicationContext
                val scheduler = appCtx.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return false
                scheduler.allPendingJobs.any { isLegacyJob(it.id, it.service?.className) }
            }.getOrDefault(false)
        }

        fun hasNativeRecoveryJobs(context: Context): Boolean {
            return runCatching {
                val appCtx = context.applicationContext
                val scheduler = appCtx.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler
                    ?: return false
                val pending = scheduler.allPendingJobs.filter {
                    it.service?.className == MediaTriggerJobService::class.java.name
                }.map { it.id }.toSet()
                JOB_ID_NATIVE_PERSISTED_RECOVERY in pending &&
                    JOB_ID_NATIVE_CHARGING_TRIGGER in pending &&
                    (JOB_ID_NATIVE_CONTENT_TRIGGER in pending ||
                        JOB_ID_NATIVE_CONTENT_TRIGGER_B in pending)
            }.getOrDefault(false)
        }

        fun cancelNativeRecoveryJobs(context: Context) {
            runCatching {
                val appCtx = context.applicationContext
                val scheduler = appCtx.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler
                    ?: return
                // Hanya batalkan job milik service ini: ID lama 4211/4212 berada
                // di rentang WorkManager dan bisa jadi milik job WorkManager.
                val nativeIds = setOf(
                    JOB_ID_NATIVE_PERSISTED_RECOVERY,
                    JOB_ID_NATIVE_CONTENT_TRIGGER,
                    JOB_ID_NATIVE_CONTENT_TRIGGER_B,
                    JOB_ID_NATIVE_CHARGING_TRIGGER,
                    JOB_ID_NATIVE_PERSISTED_RECOVERY_OLD,
                    JOB_ID_NATIVE_CONTENT_TRIGGER_OLD
                )
                for (job in scheduler.allPendingJobs) {
                    if (job.id in nativeIds &&
                        job.service?.className == MediaTriggerJobService::class.java.name
                    ) {
                        scheduler.cancel(job.id)
                    }
                }
            }
        }

        /**
         * Mendaftarkan job pemulihan native JobScheduler sebagai jalur
         * independen di samping WorkManager. Idempoten: job yang sudah
         * terdaftar tidak dijadwalkan ulang agar timer periodik tidak reset.
         */
        fun scheduleNativeRecoveryJobs(context: Context, autoBackupEnabled: Boolean) {
            synchronized(nativeScheduleLock) {
            runCatching {
                val appCtx = context.applicationContext
                if (!autoBackupEnabled) {
                    cancelNativeRecoveryJobs(appCtx)
                    return@runCatching
                }
                val scheduler = appCtx.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler
                    ?: return@runCatching
                // Migrasi: batalkan job native ID lama (rentang WorkManager).
                for (job in scheduler.allPendingJobs) {
                    if ((job.id == JOB_ID_NATIVE_PERSISTED_RECOVERY_OLD ||
                            job.id == JOB_ID_NATIVE_CONTENT_TRIGGER_OLD) &&
                        job.service?.className == MediaTriggerJobService::class.java.name
                    ) {
                        scheduler.cancel(job.id)
                    }
                }
                val pendingIds = scheduler.allPendingJobs.filter {
                    it.service?.className == MediaTriggerJobService::class.java.name
                }.map { it.id }.toSet()
                val component = ComponentName(appCtx, MediaTriggerJobService::class.java)
                // Job periodik lama 15 menit tidak berubah sendiri: jadwal
                // ulang bila interval terdaftar bukan 30 menit beta.11.
                val existingPeriodic = scheduler.allPendingJobs.firstOrNull {
                    it.id == JOB_ID_NATIVE_PERSISTED_RECOVERY &&
                        it.service?.className == MediaTriggerJobService::class.java.name
                }
                if (existingPeriodic != null &&
                    existingPeriodic.intervalMillis != NATIVE_RECOVERY_PERIOD_MS
                ) {
                    scheduler.cancel(JOB_ID_NATIVE_PERSISTED_RECOVERY)
                }
                if (JOB_ID_NATIVE_PERSISTED_RECOVERY !in pendingIds ||
                    (existingPeriodic != null &&
                        existingPeriodic.intervalMillis != NATIVE_RECOVERY_PERIOD_MS)
                ) {
                    val periodic = JobInfo.Builder(JOB_ID_NATIVE_PERSISTED_RECOVERY, component)
                        .setPeriodic(NATIVE_RECOVERY_PERIOD_MS, NATIVE_RECOVERY_FLEX_MS)
                        .setPersisted(true)
                        .setBackoffCriteria(10_000L, JobInfo.BACKOFF_POLICY_LINEAR)
                        .build()
                    scheduler.schedule(periodic)
                }
                if (JOB_ID_NATIVE_CONTENT_TRIGGER !in pendingIds &&
                    JOB_ID_NATIVE_CONTENT_TRIGGER_B !in pendingIds
                ) {
                    scheduleNativeContentTrigger(appCtx, JOB_ID_NATIVE_CONTENT_TRIGGER)
                }
                if (JOB_ID_NATIVE_CHARGING_TRIGGER !in pendingIds) {
                    // Bila charger sudah terpasang dan pemicu baru saja
                    // jalan, tunda re-arm sisa cooldown agar tidak loop;
                    // bila belum charging, tanpa latency agar colok
                    // charger langsung membangunkan scan + antrean.
                    val sinceLastMs = System.currentTimeMillis() -
                        lastChargingTriggerRunAtMs(appCtx)
                    val latencyMs = if (isDeviceCharging(appCtx) &&
                        sinceLastMs in 0 until CHARGING_TRIGGER_COOLDOWN_MS
                    ) {
                        CHARGING_TRIGGER_COOLDOWN_MS - sinceLastMs
                    } else {
                        0L
                    }
                    val charging = JobInfo.Builder(JOB_ID_NATIVE_CHARGING_TRIGGER, component)
                        .setRequiresCharging(true)
                        .setPersisted(true)
                        .setMinimumLatency(latencyMs)
                        .setBackoffCriteria(10_000L, JobInfo.BACKOFF_POLICY_LINEAR)
                        .build()
                    val result = scheduler.schedule(charging)
                    BackgroundEventLog.append(
                        appCtx, "CHARGING_TRIGGER_ARMED", "MediaTriggerJobService",
                        if (result == JobScheduler.RESULT_SUCCESS) "SUCCESS" else "FAILED",
                        "jobId=$JOB_ID_NATIVE_CHARGING_TRIGGER latencyMs=$latencyMs result=$result"
                    )
                }
            }
            }
        }

        private const val TRIGGER_PREFS = "native_trigger_prefs"
        private const val KEY_LAST_CHARGING_TRIGGER_AT_MS = "last_charging_trigger_at_ms"

        internal fun isDeviceCharging(context: Context): Boolean = runCatching {
            val status = context.applicationContext.registerReceiver(
                null, android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED)
            )?.getIntExtra(android.os.BatteryManager.EXTRA_STATUS, -1) ?: -1
            status == android.os.BatteryManager.BATTERY_STATUS_CHARGING ||
                status == android.os.BatteryManager.BATTERY_STATUS_FULL
        }.getOrDefault(false)

        private fun lastChargingTriggerRunAtMs(context: Context): Long = runCatching {
            context.applicationContext
                .getSharedPreferences(TRIGGER_PREFS, Context.MODE_PRIVATE)
                .getLong(KEY_LAST_CHARGING_TRIGGER_AT_MS, 0L)
        }.getOrDefault(0L)

        private fun markChargingTriggerRun(context: Context) {
            runCatching {
                context.applicationContext
                    .getSharedPreferences(TRIGGER_PREFS, Context.MODE_PRIVATE)
                    .edit()
                    .putLong(KEY_LAST_CHARGING_TRIGGER_AT_MS, System.currentTimeMillis())
                    .apply()
            }
        }

        private const val SAF_TREE_PREFS = "native_saf_trigger_prefs"
        private const val KEY_SAF_TREE_URIS = "saf_tree_uris"

        /** Ingat tree URI SAF agar trigger native bisa dipasang saat proses dingin. */
        fun rememberSafTreeUris(context: Context, treeUris: List<String>) {
            runCatching {
                context.applicationContext
                    .getSharedPreferences(SAF_TREE_PREFS, Context.MODE_PRIVATE)
                    .edit()
                    .putStringSet(KEY_SAF_TREE_URIS, treeUris.toSet())
                    .apply()
            }
        }

        private fun rememberedSafTreeUris(context: Context): List<android.net.Uri> =
            runCatching {
                context.applicationContext
                    .getSharedPreferences(SAF_TREE_PREFS, Context.MODE_PRIVATE)
                    .getStringSet(KEY_SAF_TREE_URIS, emptySet())
                    .orEmpty()
                    .mapNotNull { runCatching { android.net.Uri.parse(it) }.getOrNull() }
            }.getOrDefault(emptyList())

        /**
         * Pasang satu content-trigger native (MediaStore + tree/children SAF).
         * SAF tidak punya event saat proses mati selain trigger ini.
         */
        fun scheduleNativeContentTrigger(context: Context, jobId: Int) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return
            runCatching {
                val appCtx = context.applicationContext
                val scheduler = appCtx.getSystemService(Context.JOB_SCHEDULER_SERVICE)
                    as? JobScheduler ?: return
                val component = ComponentName(appCtx, MediaTriggerJobService::class.java)
                val builder = JobInfo.Builder(jobId, component)
                    .addTriggerContentUri(
                        JobInfo.TriggerContentUri(
                            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                            JobInfo.TriggerContentUri.FLAG_NOTIFY_FOR_DESCENDANTS
                        )
                    )
                    .addTriggerContentUri(
                        JobInfo.TriggerContentUri(
                            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                            JobInfo.TriggerContentUri.FLAG_NOTIFY_FOR_DESCENDANTS
                        )
                    )
                    .addTriggerContentUri(
                        JobInfo.TriggerContentUri(
                            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                            JobInfo.TriggerContentUri.FLAG_NOTIFY_FOR_DESCENDANTS
                        )
                    )
                    .addTriggerContentUri(
                        JobInfo.TriggerContentUri(
                            MediaStore.Files.getContentUri("external"),
                            JobInfo.TriggerContentUri.FLAG_NOTIFY_FOR_DESCENDANTS
                        )
                    )
                    .setTriggerContentUpdateDelay(1_000L)
                    .setTriggerContentMaxDelay(3_000L)
                    .setBackoffCriteria(10_000L, JobInfo.BACKOFF_POLICY_LINEAR)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    builder.addTriggerContentUri(
                        JobInfo.TriggerContentUri(
                            MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                            JobInfo.TriggerContentUri.FLAG_NOTIFY_FOR_DESCENDANTS
                        )
                    )
                }
                for (treeUri in rememberedSafTreeUris(appCtx)) {
                    runCatching {
                        builder.addTriggerContentUri(
                            JobInfo.TriggerContentUri(
                                treeUri,
                                JobInfo.TriggerContentUri.FLAG_NOTIFY_FOR_DESCENDANTS
                            )
                        )
                        val rootDocId = runCatching {
                            android.provider.DocumentsContract.getTreeDocumentId(treeUri)
                        }.getOrNull()
                        if (!rootDocId.isNullOrBlank()) {
                            val childrenUri = android.provider.DocumentsContract
                                .buildChildDocumentsUriUsingTree(treeUri, rootDocId)
                            builder.addTriggerContentUri(
                                JobInfo.TriggerContentUri(
                                    childrenUri,
                                    JobInfo.TriggerContentUri.FLAG_NOTIFY_FOR_DESCENDANTS
                                )
                            )
                        }
                    }
                }
                val result = scheduler.schedule(builder.build())
                BackgroundEventLog.append(
                    appCtx, "NATIVE_TRIGGER_ARMED", "MediaTriggerJobService",
                    if (result == JobScheduler.RESULT_SUCCESS) "SUCCESS" else "FAILED",
                    "jobId=$jobId result=$result safTrees=${rememberedSafTreeUris(appCtx).size}"
                )
            }
        }

        fun scheduleAllSystemJobs(
            context: Context,
            autoBackupEnabled: Boolean,
            forceReschedule: Boolean = false
        ) {
            val appCtx = context.applicationContext
            cancelAllLegacySystemJobs(appCtx)
            BootRecoveryReceiver.cancelKeepAliveAlarm(appCtx)
            SystemDiagnosticTracker.recordSchedulerEvent(
                context = appCtx,
                eventType = "SCHEDULER_DUPLICATE_PREVENTED",
                uniqueWorkName = "LEGACY_JOB_SCHEDULER_SUITE",
                workId = "4111,4112,4113,4115",
                schedulerType = "LEGACY_JOB_SCHEDULER",
                triggerSource = "scheduleAllSystemJobs(force=$forceReschedule)",
                workState = "SUPPRESSED",
                resultStatus = "DELEGATED_TO_WORK_MANAGER",
                extraDetails = "JobScheduler manual dinonaktifkan pada Tahap 4; menggunakan WorkManager sebagai pengelola utama"
            )
            val snap = ServiceLocator.getInstance(appCtx).preferences.getCachedSnapshot()
            BackupSyncWorker.ensurePersistentSchedulesRegistered(
                context = appCtx,
                autoBackupEnabled = autoBackupEnabled,
                policyMode = snap.networkPolicy,
                forceUpdate = false,
                triggerSource = "MediaTriggerJobService.scheduleAllSystemJobs"
            )
        }

        fun scheduleRollingHeartbeatJob(
            context: Context,
            autoBackupEnabled: Boolean = true,
            delayMs: Long = 45_000L,
            forceReschedule: Boolean = false
        ) {
            val appCtx = context.applicationContext
            cancelAllLegacySystemJobs(appCtx)
            SystemDiagnosticTracker.recordSchedulerEvent(
                context = appCtx,
                eventType = "SCHEDULER_DUPLICATE_PREVENTED",
                uniqueWorkName = "JOB_ID_ROLLING_HEARTBEAT",
                workId = JOB_ID_ROLLING_HEARTBEAT.toString(),
                schedulerType = "LEGACY_JOB_SCHEDULER",
                triggerSource = "scheduleRollingHeartbeatJob(delayMs=$delayMs)",
                workState = "SUPPRESSED",
                resultStatus = "HEARTBEAT_DISABLED",
                extraDetails = "Rolling heartbeat 45 detik dinonaktifkan pada Tahap 4"
            )
        }

        fun scheduleImmediateOneShotJob(context: Context) {
            val appCtx = context.applicationContext
            cancelAllLegacySystemJobs(appCtx)
            SystemDiagnosticTracker.recordSchedulerEvent(
                context = appCtx,
                eventType = "SCHEDULER_DUPLICATE_PREVENTED",
                uniqueWorkName = "JOB_ID_IMMEDIATE_ONE_SHOT",
                workId = JOB_ID_IMMEDIATE_ONE_SHOT.toString(),
                schedulerType = "LEGACY_JOB_SCHEDULER",
                triggerSource = "scheduleImmediateOneShotJob",
                workState = "SUPPRESSED",
                resultStatus = "DELEGATED_TO_WORK_MANAGER"
            )
            BackupSyncWorker.enqueuePendingRecoveryWork(appCtx, triggerSource = "LEGACY_IMMEDIATE_ONE_SHOT")
        }

        fun scheduleMediaTriggerJob(
            context: Context,
            autoBackupEnabled: Boolean = true,
            forceReschedule: Boolean = false
        ) {
            val appCtx = context.applicationContext
            cancelAllLegacySystemJobs(appCtx)
            SystemDiagnosticTracker.recordSchedulerEvent(
                context = appCtx,
                eventType = "SCHEDULER_DUPLICATE_PREVENTED",
                uniqueWorkName = "JOB_ID_MEDIA_CONTENT_TRIGGER",
                workId = JOB_ID_MEDIA_CONTENT_TRIGGER.toString(),
                schedulerType = "LEGACY_JOB_SCHEDULER",
                triggerSource = "scheduleMediaTriggerJob(force=$forceReschedule)",
                workState = "SUPPRESSED",
                resultStatus = "DELEGATED_TO_WORK_MANAGER"
            )
            if (autoBackupEnabled) {
                val snap = ServiceLocator.getInstance(appCtx).preferences.getCachedSnapshot()
                BackupSyncWorker.scheduleMediaContentTriggerWork(
                    context = appCtx,
                    autoBackupEnabled = true,
                    policyMode = snap.networkPolicy,
                    rearmAfterTriggerCompletion = false
                )
            }
        }

        fun schedulePersistedBootHeartbeatJob(context: Context, autoBackupEnabled: Boolean) {
            val appCtx = context.applicationContext
            cancelAllLegacySystemJobs(appCtx)
            SystemDiagnosticTracker.recordSchedulerEvent(
                context = appCtx,
                eventType = "SCHEDULER_DUPLICATE_PREVENTED",
                uniqueWorkName = "JOB_ID_PERSISTED_BOOT_HEARTBEAT",
                workId = JOB_ID_PERSISTED_BOOT_HEARTBEAT.toString(),
                schedulerType = "LEGACY_JOB_SCHEDULER",
                triggerSource = "schedulePersistedBootHeartbeatJob",
                workState = "SUPPRESSED",
                resultStatus = "DELEGATED_TO_WORK_MANAGER"
            )
        }
    }
}

/**
 * Worker 1 (`WORK_MEDIA_EVENT`):
 * Menangani deteksi perubahan MediaStore berbasis `ContentUriTrigger` (dan one-time media event).
 * - TIDAK memerlukan constraint jaringan (pemindaian lokal & penyisipan ke Room berjalan meskipun offline).
 * - Hanya menjalankan incremental MediaStore scan (`requestMediaScan`) melalui `ScanCoordinator`
 *   serta menguras (drain) dirty state yang masuk selama worker sedang aktif di bawah `ExistingWorkPolicy.KEEP`.
 * - Jika ada kandidat baru yang masuk antrean Room, memicu `WORK_PENDING_RECOVERY` (`BackupSyncWorker`)
 *   yang memiliki constraint jaringan sesuai kebijakan pengguna.
 */
class MediaContentTriggerWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun getForegroundInfo(): ForegroundInfo {
        val notification = buildForegroundNotification(applicationContext)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                BackupForegroundService.WORKER_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            ForegroundInfo(BackupForegroundService.WORKER_NOTIFICATION_ID, notification)
        }
    }

    companion object {
        internal fun buildForegroundNotification(context: Context): Notification {
            NotificationLanguageSync.sync(context)
            return BackupForegroundService.buildUploadNotification(
                context = context,
                title = tr("Memeriksa File Baru", "Checking for New Files"),
                content = tr("Memeriksa file terbaru untuk Auto Backup...", "Checking the latest files for Auto Backup..."),
                progressPercent = null,
                iconMode = NotificationIconMode.STANDBY_SCAN_BOX
            )
        }
    }

    override suspend fun doWork(): Result {
        val triggeredUris = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            triggeredContentUris.toList()
        } else {
            emptyList()
        }
        val inputUris = inputData.getStringArray(BackupSyncWorker.KEY_CHANGED_URIS)
            ?.mapNotNull { raw -> runCatching { android.net.Uri.parse(raw) }.getOrNull() }
            .orEmpty()
        val combinedUris = (triggeredUris + inputUris).distinct()
        val triggerSrc = inputData.getString(BackupSyncWorker.KEY_TRIGGER_SOURCE) ?: "CONTENT_URI_TRIGGER"
        val pendingAttempt = inputData.getInt(BackupSyncWorker.KEY_PENDING_WRITE_ATTEMPT, -1)
        val isTriggerWork = BackupSyncWorker.WORK_MEDIA_EVENT in tags &&
            BackupSyncWorker.WORK_MEDIA_IMMEDIATE_SCAN !in tags

        return BackupSyncWorker.executeMediaEventWorkerPass(
            context = applicationContext,
            workId = id.toString(),
            runAttemptCount = runAttemptCount,
            triggeredUris = combinedUris,
            triggerSource = triggerSrc,
            pendingWriteAttempt = pendingAttempt,
            isContentUriTriggerWork = isTriggerWork,
            runUploadsInline = true,
            onBeforeInlineUpload = {
                if (!BackupForegroundService.isWithinDataSyncTimeoutCooldown()) {
                    runCatching { setForeground(getForegroundInfo()) }
                }
            }
        )
    }
}

/**
 * Worker 2 (`WORK_PERIODIC_RECONCILIATION`):
 * Menjalankan rekonsiliasi inkremental berkala (setiap 30 menit) untuk MediaStore dan SAF.
 * - TIDAK memerlukan constraint jaringan agar deteksi file yang terlewat saat proses mati/doze
 *   tetap masuk ke antrean Room meskipun perangkat sedang offline.
 * - Hanya memicu worker upload (`WORK_PENDING_RECOVERY`) apabila ditemukan item yang menunggu diunggah.
 */
/**
 * Beta.13 pendamping pemicu charging: one-time work ber-constraint
 * charging. Sistem menjalankannya saat charger terpasang walau proses
 * mati; worker lalu enqueue scan + antrean dan memasang ulang dirinya
 * dengan delay cooldown agar tidak berputar selama charger terpasang.
 * Toggle "Hanya Saat Mengisi Daya" tetap gerbang upload saja; pemicu
 * ini jalan apa pun posisi toggle selama Auto Backup aktif.
 */
class ChargingTriggerWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val appCtx = applicationContext
        val snap = ServiceLocator.getInstance(appCtx).preferences.getOrHydrateCachedSnapshot()
        if (!snap.autoBackupEnabled) return Result.success()
        BackgroundEventLog.append(
            appCtx, "CHARGING_TRIGGER_FIRED", "ChargingTriggerWorker", "STARTED",
            "source=WORK_MANAGER"
        )
        BackupSyncWorker.enqueueTriggerScanAndQueue(appCtx, "WM_CHARGING_TRIGGER")
        BackupSyncWorker.scheduleChargingTriggerWork(
            appCtx,
            initialDelayMs = MediaTriggerJobService.CHARGING_TRIGGER_COOLDOWN_MS,
            appendOrReplace = true
        )
        return Result.success()
    }
}

class PeriodicReconciliationWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val triggerSrc = inputData.getString(BackupSyncWorker.KEY_TRIGGER_SOURCE) ?: "PERIODIC_30M"
        return BackupSyncWorker.executePeriodicReconciliationWorkerPass(
            context = applicationContext,
            workId = id.toString(),
            runAttemptCount = runAttemptCount,
            triggerSource = triggerSrc,
            runUploadsInline = true
        )
    }
}

/**
 * Worker 3 (`WORK_SAF_RECONCILIATION`):
 * Menjalankan rekonsiliasi inkremental khusus folder SAF melalui `ScanCoordinator`.
 * - TIDAK memerlukan constraint jaringan (operasi metadata dokumen lokal).
 * - Menguras seluruh dirty SAF tree URI yang masuk saat worker sedang berjalan dengan `ExistingWorkPolicy.KEEP`.
 */
class SafReconciliationWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun getForegroundInfo(): ForegroundInfo {
        NotificationLanguageSync.sync(applicationContext)
        val notification = BackupForegroundService.buildUploadNotification(
            context = applicationContext,
            title = tr("Memeriksa Folder Terpantau", "Checking Monitored Folders"),
            content = tr("Menyelaraskan perubahan folder SAF...", "Syncing SAF folder changes..."),
            progressPercent = null,
            iconMode = NotificationIconMode.STANDBY_SCAN_BOX
        )
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                BackupForegroundService.WORKER_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            ForegroundInfo(BackupForegroundService.WORKER_NOTIFICATION_ID, notification)
        }
    }

    override suspend fun doWork(): Result {
        val explicitTreeUri = inputData.getString(BackupSyncWorker.KEY_SAF_TREE_URI)
            ?.takeIf { it.isNotBlank() }
            ?.let { raw -> runCatching { android.net.Uri.parse(raw) }.getOrNull() }
        val triggerSrc = inputData.getString(BackupSyncWorker.KEY_TRIGGER_SOURCE) ?: "SAF_RECONCILIATION"
        return BackupSyncWorker.executeSafReconciliationWorkerPass(
            context = applicationContext,
            workId = id.toString(),
            runAttemptCount = runAttemptCount,
            explicitTreeUri = explicitTreeUri,
            triggerSource = triggerSrc
        )
    }
}

/**
 * Worker 4 (`WORK_PENDING_RECOVERY` / `UNIQUE_IMMEDIATE_WORK`):
 * Pengelola utama pemulihan antrean & eksekusi upload di background menggunakan WorkManager.
 * Memisahkan proses pemindaian lokal (tanpa syarat internet) dari proses pengunggahan ke Telegram
 * (mengikuti `NetworkPolicyMode` pengguna).
 */
class BackupSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun getForegroundInfo(): ForegroundInfo {
        val notification = buildForegroundNotification(applicationContext)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                BackupForegroundService.WORKER_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            ForegroundInfo(BackupForegroundService.WORKER_NOTIFICATION_ID, notification)
        }
    }

    override suspend fun doWork(): Result {
        val triggerSrc = inputData.getString(KEY_TRIGGER_SOURCE) ?: "PENDING_RECOVERY_QUEUE"
        val locator = ServiceLocator.getInstance(applicationContext)
        val snap = runCatching { locator.preferences.getSnapshot() }.getOrElse { locator.preferences.getCachedSnapshot() }
        val hasEligibleTransfer = snap.autoBackupEnabled &&
            runCatching { locator.orchestrator.hasEligibleTransferWork(isManualTrigger = false) }.getOrDefault(false)
        val netAllowed = if (hasEligibleTransfer) {
            runCatching {
                locator.networkPolicyManager.evaluateUploadAllowed(
                    settings = snap,
                    fileSizeBytes = 0L,
                    isManualTrigger = false
                ) is com.example.network.PolicyCheckResult.Allowed
            }.getOrDefault(false)
        } else {
            false
        }
        var promotedForeground = false
        if (hasEligibleTransfer && netAllowed && !BackupForegroundService.isWithinDataSyncTimeoutCooldown()) {
            promotedForeground = runCatching {
                setForeground(getForegroundInfo())
                true
            }.getOrElse { err ->
                BackupForegroundService.recordDiagnostic(
                    status = ForegroundStartStatus.DELEGATED_TO_WORKMANAGER,
                    action = "BackupSyncWorker.setForeground",
                    reason = "Worker berjalan di latar belakang standar (${err.javaClass.simpleName}: ${err.message})",
                    exceptionClass = err.javaClass.simpleName
                )
                false
            }
        }
        return executePendingRecoveryWorkerPass(
            context = applicationContext,
            workId = id.toString(),
            runAttemptCount = runAttemptCount,
            triggerSource = triggerSrc,
            onBeforeUploadStart = {
                if (!promotedForeground && !BackupForegroundService.isWithinDataSyncTimeoutCooldown()) {
                    promotedForeground = runCatching {
                        setForeground(getForegroundInfo())
                        true
                    }.getOrDefault(false)
                }
            }
        )
    }

    companion object {
        internal fun buildForegroundNotification(context: Context): Notification {
            NotificationLanguageSync.sync(context)
            return BackupForegroundService.buildUploadNotification(
                context = context,
                title = tr("Memproses Antrean Backup", "Processing Backup Queue"),
                content = tr("Memeriksa & menyiapkan antrean Auto Backup...", "Checking and preparing the Auto Backup queue..."),
                progressPercent = null,
                iconMode = NotificationIconMode.STANDBY_SCAN_BOX
            )
        }

        // Nama Unique Work Kanonis (Tahap 4 — Background Scheduler Consolidation)
        const val WORK_MEDIA_EVENT = "gfar_telegram_media_content_trigger"
        const val WORK_MEDIA_IMMEDIATE_SCAN = "gfar_telegram_media_immediate_scan"
        const val WORK_PERIODIC_RECONCILIATION = "gfar_telegram_periodic_reconcile"
        const val WORK_SAF_RECONCILIATION = "gfar_telegram_saf_reconcile"
        const val WORK_PENDING_RECOVERY = "gfar_telegram_immediate_queue"
        const val WORK_CHARGING_TRIGGER = "gfar_telegram_charging_trigger"
        /** Gerbang dedup bersama semua pemicu bangun (cas/layar/jaringan). */
        const val TRIGGER_SCAN_GATE_MS = 3 * 60_000L
        const val TAG_IS_PENDING_FOLLOWUP_DELAYED = "gfar_telegram_is_pending_followup_delayed"
        const val TAG_PENDING_RECOVERY_DELAYED = "gfar_telegram_pending_recovery_delayed"

        // Alias kompatibilitas dengan kode yang sudah ada
        const val UNIQUE_MEDIA_TRIGGER_WORK = WORK_MEDIA_EVENT
        const val UNIQUE_PERIODIC_WORK = WORK_PERIODIC_RECONCILIATION
        const val UNIQUE_IMMEDIATE_WORK = WORK_PENDING_RECOVERY

        // Interval rekonsiliasi berkala >= 15 menit (30 menit sesuai desain Tahap 4)
        const val PERIODIC_RECONCILIATION_INTERVAL_MINUTES = 30L
        const val PERIODIC_RECONCILIATION_FLEX_MINUTES = 10L
        const val MAX_TRANSIENT_RETRY_ATTEMPTS = 5
        private const val MAX_DIRTY_DRAIN_ITERATIONS = 3
        private const val MAX_PENDING_WRITE_FOLLOWUP_ATTEMPTS = 4
        private val pendingFollowUpCapLock = Any()
        private var pendingFollowUpWindowStartMs = 0L
        private var pendingFollowUpCountInWindow = 0

        const val KEY_TRIGGER_SOURCE = "key_trigger_source"
        const val KEY_CHANGED_URIS = "key_changed_uris"
        const val KEY_SAF_TREE_URI = "key_saf_tree_uri"
        const val KEY_PENDING_WRITE_ATTEMPT = "key_pending_write_attempt"

        // Dirty-state atomik untuk menangani event baru yang datang saat worker sedang RUNNING dengan kebijakan KEEP
        private val dirtyMediaEventFlag = java.util.concurrent.atomic.AtomicBoolean(false)
        private val dirtyQueueRerunFlag = java.util.concurrent.atomic.AtomicBoolean(false)
        private val dirtyMediaEventGeneration = java.util.concurrent.atomic.AtomicLong(0L)
        private val pendingDirtyMediaUris = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
        private val pendingDirtySafTreeUris = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
        private val activeWorkerNames = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

        @Volatile
        private var lastRegisteredPeriodicConfigSignature: String? = null

        // Beta.7: throttle pendaftaran ulang jadwal dari callback bising
        // (network/idle/standby) yang sebelumnya memicu IPC + log berulang.
        @Volatile
        private var lastScheduleEnsureAtMs: Long = 0L
        @Volatile
        private var lastScheduleEnsureSignature: String? = null

        @Volatile
        var simulatedWorkerFailureProvider: ((uniqueWorkName: String, runAttemptCount: Int) -> Throwable?)? = null

        fun resetSchedulerStateForTesting(context: Context? = null) {
            dirtyMediaEventFlag.set(false)
            dirtyQueueRerunFlag.set(false)
            dirtyMediaEventGeneration.set(0L)
            pendingDirtyMediaUris.clear()
            pendingDirtySafTreeUris.clear()
            activeWorkerNames.clear()
            lastRegisteredPeriodicConfigSignature = null
            lastScheduleEnsureAtMs = 0L
            lastScheduleEnsureSignature = null
            simulatedWorkerFailureProvider = null
            if (context != null) {
                runCatching {
                    val wm = getWorkManagerSafe(context)
                    wm.cancelUniqueWork(WORK_MEDIA_EVENT).result.get(2, java.util.concurrent.TimeUnit.SECONDS)
                    wm.cancelUniqueWork(WORK_MEDIA_IMMEDIATE_SCAN).result.get(2, java.util.concurrent.TimeUnit.SECONDS)
                    wm.cancelUniqueWork(WORK_PERIODIC_RECONCILIATION).result.get(2, java.util.concurrent.TimeUnit.SECONDS)
                    wm.cancelUniqueWork(WORK_SAF_RECONCILIATION).result.get(2, java.util.concurrent.TimeUnit.SECONDS)
                    wm.cancelUniqueWork(WORK_PENDING_RECOVERY).result.get(2, java.util.concurrent.TimeUnit.SECONDS)
                    wm.cancelUniqueWork(WORK_CHARGING_TRIGGER).result.get(2, java.util.concurrent.TimeUnit.SECONDS)
                    wm.cancelAllWork().result.get(2, java.util.concurrent.TimeUnit.SECONDS)
                    wm.pruneWork().result.get(2, java.util.concurrent.TimeUnit.SECONDS)
                }
                runCatching {
                    context.applicationContext
                        .getSharedPreferences("backup_worker_deep_sweep_prefs", Context.MODE_PRIVATE)
                        .edit()
                        .clear()
                        .apply()
                }
                MediaTriggerJobService.cancelAllLegacySystemJobs(context)
                BootRecoveryReceiver.cancelKeepAliveAlarm(context)
            }
        }

        fun getWorkManagerSafe(context: Context): WorkManager {
            val appCtx = context.applicationContext
            return try {
                WorkManager.getInstance(appCtx)
            } catch (_: Throwable) {
                runCatching {
                    val config = androidx.work.Configuration.Builder()
                        .setMinimumLoggingLevel(android.util.Log.INFO)
                        .build()
                    WorkManager.initialize(appCtx, config)
                }
                WorkManager.getInstance(appCtx)
            }
        }

        fun resetSchedulerTrackingForTesting(context: Context? = null) {
            resetSchedulerStateForTesting(context)
        }

        fun hasDirtyMediaEventPending(): Boolean {
            return dirtyMediaEventFlag.get() || pendingDirtyMediaUris.isNotEmpty()
        }
        fun clearDirtyMediaEventForStandbyScan() { dirtyMediaEventFlag.set(false) }

        fun isWorkerCurrentlyActiveInMemory(uniqueWorkName: String): Boolean {
            return uniqueWorkName in activeWorkerNames
        }

        fun isAnyWorkerRunningInMemory(): Boolean {
            return activeWorkerNames.isNotEmpty()
        }

        /**
         * Menandai perubahan MediaStore baru secara atomik & persisten agar jika worker sedang berjalan
         * di bawah `ExistingWorkPolicy.KEEP`, event baru tidak hilang dan langsung dikuras (drain)
         * sebelum worker selesai atau pada rekonsiliasi berikutnya.
         */
        fun markMediaEventDirty(
            context: Context,
            changedUris: Collection<android.net.Uri> = emptyList(),
            triggerSource: String = "CONTENT_OBSERVER"
        ) {
            val appCtx = context.applicationContext
            dirtyMediaEventFlag.set(true)
            dirtyMediaEventGeneration.incrementAndGet()
            for (uri in changedUris) {
                val s = uri.toString()
                if (s.isNotBlank() && pendingDirtyMediaUris.size < 500) {
                    pendingDirtyMediaUris.add(s)
                }
            }
            val locator = ServiceLocator.getInstance(appCtx)
            val snapshotUris = pendingDirtyMediaUris.toSet()
            locator.engineScope.launch {
                runCatching {
                    locator.preferences.setPersistedDirtyMediaEvent(true)
                    if (snapshotUris.isNotEmpty()) {
                        val existing = locator.preferences.getPersistedPendingMediaUris()
                        locator.preferences.updatePersistedPendingMediaUris(existing + snapshotUris)
                    }
                }
            }
            SystemDiagnosticTracker.recordSchedulerEvent(
                context = appCtx,
                eventType = "SCHEDULER_TRIGGERED",
                uniqueWorkName = WORK_MEDIA_EVENT,
                workId = "dirty_gen_${dirtyMediaEventGeneration.get()}",
                schedulerType = "DIRTY_STATE_TRACKER",
                triggerSource = triggerSource,
                workState = if (isWorkerCurrentlyActiveInMemory(WORK_MEDIA_EVENT)) "RUNNING_DIRTY_MARKED" else "DIRTY_MARKED",
                resultStatus = "DIRTY_RECORDED",
                extraDetails = "changedUris=${changedUris.size} pendingTotal=${pendingDirtyMediaUris.size}"
            )
        }

        fun markSafEventDirty(
            context: Context,
            treeUris: Collection<android.net.Uri> = emptyList(),
            triggerSource: String = "SAF_EVENT"
        ) {
            val appCtx = context.applicationContext
            for (uri in treeUris) {
                val s = uri.toString()
                if (s.isNotBlank() && pendingDirtySafTreeUris.size < 200) {
                    pendingDirtySafTreeUris.add(s)
                }
            }
            if (treeUris.isEmpty()) {
                pendingDirtySafTreeUris.add("__ALL_ENABLED_SAF__")
            }
            val snapshotTrees = pendingDirtySafTreeUris.toSet()
            val locator = ServiceLocator.getInstance(appCtx)
            locator.engineScope.launch {
                runCatching {
                    val existing = locator.preferences.getPersistedDirtySafTrees()
                    locator.preferences.updatePersistedDirtySafTrees(existing + snapshotTrees)
                }
            }
            SystemDiagnosticTracker.recordSchedulerEvent(
                context = appCtx,
                eventType = "SCHEDULER_TRIGGERED",
                uniqueWorkName = WORK_SAF_RECONCILIATION,
                workId = "saf_dirty_${snapshotTrees.size}",
                schedulerType = "DIRTY_STATE_TRACKER",
                triggerSource = triggerSource,
                workState = if (isWorkerCurrentlyActiveInMemory(WORK_SAF_RECONCILIATION)) "RUNNING_DIRTY_MARKED" else "DIRTY_MARKED",
                resultStatus = "DIRTY_RECORDED",
                extraDetails = "safTrees=${snapshotTrees.size}"
            )
        }

        suspend fun hasPendingDirtyEvents(context: Context): Boolean {
            if (dirtyMediaEventFlag.get() || pendingDirtyMediaUris.isNotEmpty() || pendingDirtySafTreeUris.isNotEmpty()) {
                return true
            }
            val prefs = ServiceLocator.getInstance(context.applicationContext).preferences
            return prefs.getPersistedDirtyMediaEvent() ||
                prefs.getPersistedPendingMediaUris().isNotEmpty() ||
                prefs.getPersistedDirtySafTrees().isNotEmpty()
        }

        private suspend fun takeAndClearDirtyMediaBatch(
            context: Context,
            initialUris: List<android.net.Uri> = emptyList()
        ): Pair<Boolean, List<android.net.Uri>> {
            val appCtx = context.applicationContext
            val prefs = ServiceLocator.getInstance(appCtx).preferences
            val wasDirtyInMem = dirtyMediaEventFlag.getAndSet(false)
            val memUris = mutableListOf<String>()
            val iterator = pendingDirtyMediaUris.iterator()
            while (iterator.hasNext()) {
                val item = iterator.next()
                memUris.add(item)
                iterator.remove()
            }
            val persistedDirty = runCatching { prefs.getPersistedDirtyMediaEvent() }.getOrDefault(false)
            val persistedUris = runCatching { prefs.getPersistedPendingMediaUris() }.getOrDefault(emptySet())
            if (persistedDirty) {
                runCatching { prefs.setPersistedDirtyMediaEvent(false) }
            }
            if (persistedUris.isNotEmpty()) {
                runCatching { prefs.updatePersistedPendingMediaUris(emptySet()) }
            }
            val mergedUris = LinkedHashSet<android.net.Uri>()
            mergedUris.addAll(initialUris)
            for (raw in memUris) {
                runCatching { android.net.Uri.parse(raw) }.getOrNull()?.let { mergedUris.add(it) }
            }
            for (raw in persistedUris) {
                runCatching { android.net.Uri.parse(raw) }.getOrNull()?.let { mergedUris.add(it) }
            }
            val hadAnyWork = wasDirtyInMem || persistedDirty || mergedUris.isNotEmpty()
            return hadAnyWork to mergedUris.toList()
        }

        private suspend fun takeAndClearDirtySafTrees(
            context: Context,
            explicitTreeUri: android.net.Uri? = null
        ): Set<String> {
            val appCtx = context.applicationContext
            val prefs = ServiceLocator.getInstance(appCtx).preferences
            val taken = LinkedHashSet<String>()
            if (explicitTreeUri != null) {
                taken.add(explicitTreeUri.toString())
            }
            val it = pendingDirtySafTreeUris.iterator()
            while (it.hasNext()) {
                val raw = it.next()
                taken.add(raw)
                it.remove()
            }
            val persisted = runCatching { prefs.getPersistedDirtySafTrees() }.getOrDefault(emptySet())
            if (persisted.isNotEmpty()) {
                taken.addAll(persisted)
                runCatching { prefs.updatePersistedDirtySafTrees(emptySet()) }
            }
            return taken
        }

        /**
         * Mengklasifikasikan kegagalan Worker menjadi TRANSIENT (perlu `Result.retry()` dengan backoff)
         * vs PERMANENT (harus `Result.failure()` dan dicatat jelas tanpa retry tak terbatas).
         */
        fun isTransientWorkerError(t: Throwable): Boolean {
            if (t is kotlinx.coroutines.CancellationException) return true
            if (t is java.io.IOException ||
                t is java.net.SocketTimeoutException ||
                t is java.net.UnknownHostException ||
                t is java.net.ConnectException ||
                t is android.database.sqlite.SQLiteDatabaseLockedException ||
                t is android.database.sqlite.SQLiteException
            ) {
                return true
            }
            if (t is SecurityException || t is IllegalArgumentException) {
                return false
            }
            val msg = (t.message ?: "").lowercase()
            if (msg.contains("security") ||
                msg.contains("permission") ||
                msg.contains("revoked") ||
                msg.contains("permanent") ||
                msg.contains("unauthorized") ||
                msg.contains("bot not configured") ||
                msg.contains("invalid token")
            ) {
                return false
            }
            return true
        }

        /**
         * Eksekusi inti Worker 1 (`WORK_MEDIA_EVENT` / `MediaContentTriggerWorker`):
         * Menjalankan incremental MediaStore scan dan menguras dirty state yang masuk saat worker aktif.
         */
        suspend fun executeMediaEventWorkerPass(
            context: Context,
            workId: String = "manual_media_event",
            runAttemptCount: Int = 0,
            triggeredUris: List<android.net.Uri> = emptyList(),
            initialUris: List<android.net.Uri> = triggeredUris,
            triggerSource: String = "CONTENT_URI_TRIGGER",
            pendingWriteAttempt: Int = -1,
            isContentUriTriggerWork: Boolean = (
                pendingWriteAttempt < 0 &&
                    triggerSource != "IS_PENDING_FOLLOWUP" &&
                    !triggerSource.contains("IMMEDIATE", ignoreCase = true) &&
                    !triggerSource.contains("DIRTY_FOLLOW_UP", ignoreCase = true)
                ),
            runUploadsInline: Boolean = Build.FINGERPRINT.equals("robolectric", ignoreCase = true),
            onBeforeInlineUpload: (suspend () -> Unit)? = null
        ): Result {
            val appCtx = context.applicationContext
            val startMs = SystemClock.elapsedRealtime()
            val locator = ServiceLocator.getInstance(appCtx)
            val settings = locator.preferences.getSnapshot()
            val trackedWorkName = if (isContentUriTriggerWork) WORK_MEDIA_EVENT else WORK_MEDIA_IMMEDIATE_SCAN

            if (!settings.autoBackupEnabled) {
                SystemDiagnosticTracker.recordSchedulerEvent(
                    context = appCtx,
                    eventType = "SCHEDULER_CANCELLED",
                    uniqueWorkName = trackedWorkName,
                    workId = workId,
                    schedulerType = "WORK_MANAGER",
                    triggerSource = triggerSource,
                    workState = "CANCELLED_AUTO_BACKUP_OFF",
                    runAttemptCount = runAttemptCount,
                    resultStatus = "SKIPPED_DISABLED",
                    constraintsSummary = "contentUriTrigger=$isContentUriTriggerWork,network=NOT_REQUIRED"
                )
                return Result.success()
            }

            activeWorkerNames.add(trackedWorkName)
            val activeWorkers = BackupForegroundService.activeServiceWorkersCounter.incrementAndGet()
            SystemDiagnosticTracker.recordActiveConcurrency(
                context = appCtx,
                activeWorkers = activeWorkers,
                activeCoroutines = if (locator.isOrchestratorInitialized) locator.orchestrator.currentActiveCoroutinesCount() + 1 else 1,
                componentName = "MediaContentTriggerWorker"
            )
            SystemDiagnosticTracker.record(
                appCtx,
                eventType = "OBSERVER_EVENT_RECEIVED",
                componentName = "MediaContentTriggerWorker",
                status = "TRIGGERED",
                details = "Pemicu MediaStore mendeteksi ${triggeredUris.size} URI terpicu (source=$triggerSource, trigger=$isContentUriTriggerWork)"
            )
            SystemDiagnosticTracker.recordSchedulerEvent(
                context = appCtx,
                eventType = "SCHEDULER_STARTED",
                uniqueWorkName = trackedWorkName,
                workId = workId,
                schedulerType = "WORK_MANAGER",
                triggerSource = triggerSource,
                workState = "RUNNING",
                runAttemptCount = runAttemptCount,
                resultStatus = "RUNNING",
                constraintsSummary = "contentUriTrigger=$isContentUriTriggerWork,network=NOT_REQUIRED"
            )

            var willReturnRetry = false
            var wasCancelled = false
            return try {
                simulatedWorkerFailureProvider?.invoke(trackedWorkName, runAttemptCount)?.let { throw it }

                locator.mediaScanner.registerObserversIfNeeded()
                var totalNewlyQueued = 0
                var drainPass = 0
                var initialUrisForPass = initialUris.ifEmpty { triggeredUris }

                val nowEventMs = System.currentTimeMillis()
                val lastReconcileAt = settings.lastReconciliationAt
                val dynamicWindowMs = if (lastReconcileAt in 1 until nowEventMs) {
                    ((nowEventMs - lastReconcileAt) + 15 * 60_000L).coerceIn(30 * 60_000L, 24 * 60 * 60_000L)
                } else {
                    6 * 60 * 60_000L
                }

                do {
                    val (_, batchUris) = takeAndClearDirtyMediaBatch(appCtx, initialUrisForPass)
                    initialUrisForPass = emptyList()
                    val newlyQueued = locator.mediaScanner.requestMediaScan(
                        source = com.example.backup.ScanTriggerSource.WORK_MANAGER,
                        changedUris = batchUris,
                        recentWindowMs = dynamicWindowMs
                    )
                    totalNewlyQueued += newlyQueued
                    drainPass++
                } while (
                    drainPass < MAX_DIRTY_DRAIN_ITERATIONS &&
                    (dirtyMediaEventFlag.get() || pendingDirtyMediaUris.isNotEmpty())
                )

                val hasPendingItems = totalNewlyQueued > 0 || locator.dao.getPendingItemsForWorker().isNotEmpty()
                if (hasPendingItems) {
                    var inlineUploadStartMs = 0L
                    var netAllowedForCatchUp = false
                    var ranForegroundInlineHook = false
                    if (runUploadsInline) {
                        val netAllowed = locator.networkPolicyManager.evaluateUploadAllowed(
                            settings = settings,
                            fileSizeBytes = 0L,
                            isManualTrigger = false
                        ) is com.example.network.PolicyCheckResult.Allowed
                        netAllowedForCatchUp = netAllowed
                        val hasRunnableNow = totalNewlyQueued > 0 ||
                            locator.orchestrator.hasRunnablePendingItems(isManualTrigger = false)
                        if (netAllowed && hasRunnableNow && locator.orchestrator.canAttemptAutoDispatchOrSelfHeal()) {
                            inlineUploadStartMs = SystemClock.elapsedRealtime()
                            if (onBeforeInlineUpload != null) {
                                ranForegroundInlineHook = true
                                runCatching { onBeforeInlineUpload.invoke() }
                            }
                            val inlineProgressJob = locator.engineScope.launch {
                                var sawActiveTransfers = false
                                locator.orchestrator.activeTransfersMapFlow.collect { activeMap ->
                                    if (activeMap.isNotEmpty()) {
                                        sawActiveTransfers = true
                                        locator.orchestrator.refreshAndroidTransferProgressNotification(forceUpdate = false)
                                    } else if (sawActiveTransfers) {
                                        sawActiveTransfers = false
                                        runCatching {
                                            locator.orchestrator.refreshAndroidTransferProgressNotification(forceUpdate = true)
                                        }
                                        runCatching {
                                            BackupForegroundService.notifyTransferQueueDrained(
                                                appCtx,
                                                reason = "Seluruh transfer/pratinjau aktif selesai"
                                            )
                                        }
                                    }
                                }
                            }
                            try {
                                if (Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) {
                                    locator.orchestrator.processPendingQueue(
                                        isManualTrigger = false,
                                        waitIfAlreadyRunning = true
                                    )
                                } else {
                                    kotlinx.coroutines.withTimeoutOrNull(4 * 60_000L) {
                                        locator.orchestrator.processPendingQueue(
                                            isManualTrigger = false,
                                            waitIfAlreadyRunning = true
                                        )
                                    }
                                }
                            } finally {
                                inlineProgressJob.cancel()
                                // Refresh penutup paksa: transisi kosong bisa
                                // terlewat collector yang baru dibatalkan.
                                if (locator.orchestrator.activeTransfersMapFlow.value.isEmpty()) {
                                    runCatching {
                                        locator.orchestrator.refreshAndroidTransferProgressNotification(forceUpdate = true)
                                    }
                                }
                            }
                        }
                    }
                    // Tutup celah buta selama upload inline berlangsung:
                    // Bila worker dipromosikan menjadi Foreground (SystemForegroundService menahan NOTIFICATION_ID = 4109
                    // sampai doWork() selesai), delegasikan catch-up scan ke WORK_MEDIA_IMMEDIATE_SCAN agar worker upload
                    // langsung selesai dan notifikasi proses upload segera hilang setelah Transfer Selesai.
                    val catchUpNeeded = isContentUriTriggerWork &&
                        inlineUploadStartMs > 0L &&
                        ((SystemClock.elapsedRealtime() - inlineUploadStartMs) >= 1_500L ||
                            dirtyMediaEventFlag.get() ||
                            pendingDirtyMediaUris.isNotEmpty())
                    if (catchUpNeeded) {
                        if (ranForegroundInlineHook && !Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) {
                            enqueueMediaEventScan(
                                context = appCtx,
                                changedUris = emptyList(),
                                triggerSource = "POST_INLINE_UPLOAD_CATCHUP"
                            )
                        } else {
                            val (_, catchUpUris) = takeAndClearDirtyMediaBatch(appCtx)
                            val catchUpQueued = locator.mediaScanner.requestMediaScan(
                                source = com.example.backup.ScanTriggerSource.WORK_MANAGER,
                                changedUris = catchUpUris,
                                recentWindowMs = 30 * 60_000L
                            )
                            totalNewlyQueued += catchUpQueued
                            if (catchUpQueued > 0 && runUploadsInline && netAllowedForCatchUp &&
                                locator.orchestrator.canAttemptAutoDispatchOrSelfHeal()
                            ) {
                                if (Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) {
                                    locator.orchestrator.processPendingQueue(
                                        isManualTrigger = false,
                                        waitIfAlreadyRunning = true
                                    )
                                } else {
                                    kotlinx.coroutines.withTimeoutOrNull(2 * 60_000L) {
                                        locator.orchestrator.processPendingQueue(
                                            isManualTrigger = false,
                                            waitIfAlreadyRunning = true
                                        )
                                    }
                                }
                            }
                        }
                    }
                    val hasRunnable = locator.orchestrator.hasRunnablePendingItems(isManualTrigger = false)
                    if (hasRunnable) {
                        enqueuePendingRecoveryWork(
                            context = appCtx,
                            triggerSource = "MEDIA_EVENT_NEW_ITEMS(queued=$totalNewlyQueued)"
                        )
                    }
                    // Pending-recovery ENQUEUED yang menunggu constraint
                    // jaringan TIDAK boleh dibatalkan di sini: hasRunnable
                    // false persis saat item WAITING_NETWORK/RETRY_WAIT, dan
                    // membatalkannya menghilangkan wakeup saat jaringan cocok.
                    val isInBackgroundOrTest = Build.FINGERPRINT.equals("robolectric", ignoreCase = true) ||
                        !BackupForegroundService.isAppProcessInForeground(appCtx)
                    val remainingPendingCount = locator.dao.getPendingItemsForWorker().size
                    val recoveredViaPendingFollowUp = totalNewlyQueued > 0 &&
                        (pendingWriteAttempt >= 0 ||
                            triggerSource.contains("RECHECK", ignoreCase = true) ||
                            triggerSource.contains("IS_PENDING", ignoreCase = true))
                    if (isInBackgroundOrTest &&
                        totalNewlyQueued > 0 &&
                        (recoveredViaPendingFollowUp || !netAllowedForCatchUp || remainingPendingCount > 0)
                    ) {
                        NotificationLanguageSync.sync(appCtx)
                        val notifTitle = if (recoveredViaPendingFollowUp) {
                            tr("Auto-Recovery Latar Belakang • File Baru Terdeteksi", "Background Auto-Recovery • New Files Detected")
                        } else {
                            tr("Auto Backup Latar Belakang • Antrean Tersimpan", "Background Auto Backup • Queue Saved")
                        }
                        val notifBody = when {
                            recoveredViaPendingFollowUp && remainingPendingCount > 0 ->
                                tr("Berhasil menangkap $totalNewlyQueued file kamera/media setelah penulisan selesai ($remainingPendingCount menunggu antrean).", "Captured $totalNewlyQueued camera/media files after writing finished ($remainingPendingCount waiting in queue).")
                            recoveredViaPendingFollowUp ->
                                tr("Berhasil menangkap & memproses $totalNewlyQueued file kamera/media di latar belakang.", "Captured and processed $totalNewlyQueued camera/media files in the background.")
                            !netAllowedForCatchUp ->
                                tr("Terdeteksi $totalNewlyQueued file baru. Menunggu koneksi sesuai kebijakan jaringan untuk mengunggah otomatis.", "Detected $totalNewlyQueued new files. Waiting for a connection that matches your network policy to upload automatically.")
                            else ->
                                tr("Mendeteksi $totalNewlyQueued file baru & meneruskan $remainingPendingCount item ke antrean latar belakang.", "Detected $totalNewlyQueued new files and forwarded $remainingPendingCount items to the background queue.")
                        }
                        BackupForegroundService.postTransientAutoRecoveryNotification(
                            context = appCtx,
                            triggerSource = triggerSource,
                            title = notifTitle,
                            content = notifBody,
                            recoveredCount = if (recoveredViaPendingFollowUp) totalNewlyQueued else 0,
                            pendingCount = remainingPendingCount,
                            bypassCooldown = recoveredViaPendingFollowUp || !netAllowedForCatchUp,
                            timeoutMs = 60_000L
                        )
                    }
                    scheduleDelayedRetryRecoveryIfNeeded(
                        context = appCtx,
                        fromWorkerWorkId = null,
                        triggerSource = "MEDIA_EVENT_RETRY_WAIT"
                    )
                }
                if (locator.mediaScanner.pendingWriteUris.isNotEmpty() ||
                    locator.preferences.getPersistedPendingMediaUris().isNotEmpty()
                ) {
                    val nextAttempt = if (pendingWriteAttempt >= 0) pendingWriteAttempt + 1 else 0
                    schedulePendingWriteFollowUpWork(
                        context = appCtx,
                        attempt = nextAttempt,
                        triggerSource = "MEDIA_EVENT_IS_PENDING(attempt=$nextAttempt)"
                    )
                } else if (
                    totalNewlyQueued == 0 &&
                    ((isContentUriTriggerWork && pendingWriteAttempt < 0 && triggeredUris.isNotEmpty()) ||
                        (triggerSource.startsWith("CONTENT_TRIGGER_EMPTY_RECHECK") && pendingWriteAttempt in 0..3))
                ) {
                    // Pada Android 11+, baris IS_PENDING=1 milik kamera/pengunduh disembunyikan dari query pihak ketiga;
                    // jadwalkan pemeriksaan ulang berbatas (2s -> 5s -> 12s -> 30s -> 60s) hingga penulisan selesai.
                    val nextAttempt = if (pendingWriteAttempt >= 0) pendingWriteAttempt + 1 else 0
                    schedulePendingWriteFollowUpWork(
                        context = appCtx,
                        attempt = nextAttempt,
                        triggerSource = "CONTENT_TRIGGER_EMPTY_RECHECK(attempt=$nextAttempt)"
                    )
                }

                val durationMs = (SystemClock.elapsedRealtime() - startMs).coerceAtLeast(0L)
                SystemDiagnosticTracker.recordSchedulerEvent(
                    context = appCtx,
                    eventType = "SCHEDULER_FINISHED",
                    uniqueWorkName = trackedWorkName,
                    workId = workId,
                    schedulerType = "WORK_MANAGER",
                    triggerSource = triggerSource,
                    workState = "SUCCEEDED",
                    runAttemptCount = runAttemptCount,
                    durationMs = durationMs,
                    resultStatus = "SUCCESS",
                    constraintsSummary = "contentUriTrigger=$isContentUriTriggerWork,network=NOT_REQUIRED",
                    extraDetails = "enqueued=$totalNewlyQueued drainPasses=$drainPass inline=$runUploadsInline"
                )
                Result.success()
            } catch (t: Throwable) {
                val durationMs = (SystemClock.elapsedRealtime() - startMs).coerceAtLeast(0L)
                val isCancelled = t is CancellationException
                if (isCancelled) {
                    wasCancelled = true
                }
                val isTransient = !isCancelled &&
                    isTransientWorkerError(t) &&
                    runAttemptCount < MAX_TRANSIENT_RETRY_ATTEMPTS
                willReturnRetry = isTransient && !isContentUriTriggerWork
                val outcomeLabel = when {
                    isCancelled -> "CANCELLED"
                    willReturnRetry -> "RETRY"
                    else -> "FAILURE"
                }
                if (isTransient || isCancelled || isContentUriTriggerWork) {
                    markMediaEventDirty(
                        appCtx,
                        triggeredUris,
                        if (isCancelled) "CANCEL_RECOVERY:$triggerSource" else "RETRY_RECOVERY:$triggerSource"
                    )
                }
                // Pembatalan yang masuk jalur recovery (digantikan scan lebih
                // baru / dihentikan OS lalu dijadwalkan ulang) bukan kegagalan:
                // satu event SCHEDULER_CANCELLED level WARN, bukan WORK_FAILED +
                // SCHEDULER_FAILED ERROR ganda.
                if (!isCancelled) {
                    SystemDiagnosticTracker.record(
                        appCtx,
                        eventType = "WORK_FAILED",
                        componentName = "MediaContentTriggerWorker",
                        status = outcomeLabel,
                        details = t.message ?: "Kegagalan MediaContentTriggerWorker",
                        exceptionClass = t.javaClass.simpleName
                    )
                }
                val pendingAttempt = Regex("attempt=(\\d+)").find(triggerSource)
                    ?.groupValues?.getOrNull(1)?.toIntOrNull() ?: -1
                SystemDiagnosticTracker.recordSchedulerEvent(
                    context = appCtx,
                    eventType = if (isCancelled) "SCHEDULER_CANCELLED" else "SCHEDULER_FAILED",
                    uniqueWorkName = trackedWorkName,
                    workId = workId,
                    schedulerType = "WORK_MANAGER",
                    triggerSource = triggerSource,
                    workState = when {
                        isCancelled -> "CANCELLED_RECOVERING"
                        willReturnRetry -> "ENQUEUED_RETRY"
                        isContentUriTriggerWork -> "RECOVERED"
                        else -> "FAILED_PERMANENT"
                    },
                    existingWorkPolicy = when {
                        isContentUriTriggerWork -> "APPEND_OR_REPLACE"
                        pendingAttempt > 0 -> "REPLACE"
                        else -> "KEEP"
                    },
                    runAttemptCount = runAttemptCount,
                    durationMs = durationMs,
                    resultStatus = when {
                        isCancelled -> "CANCELLED_RECOVERING"
                        isContentUriTriggerWork -> "RECOVERED"
                        else -> outcomeLabel
                    },
                    errorClass = if (isCancelled) null else t.javaClass.simpleName,
                    errorReason = if (isCancelled) {
                        "Scan dibatalkan/digantikan; event ditandai dan dijadwalkan ulang otomatis."
                    } else {
                        t.message ?: "Worker error"
                    },
                    constraintsSummary = "contentUriTrigger=$isContentUriTriggerWork,network=NOT_REQUIRED"
                )
                SystemDiagnosticTracker.recordMemorySnapshot(
                    context = appCtx,
                    stage = "BACKGROUND_WORK_FAILED_MEDIA_TRIGGER",
                    componentName = "MediaContentTriggerWorker"
                )
                withContext(NonCancellable) {
                    if (runCatching { locator.orchestrator.hasRunnablePendingItems(isManualTrigger = false) }.getOrDefault(false)) {
                        enqueuePendingRecoveryWork(appCtx, triggerSource = "MEDIA_EVENT_ERROR_FALLBACK")
                    }
                    // Jika trigger MediaStore gagal sementara atau dibatalkan OS, pindahkan pemindaian ke WORK_MEDIA_IMMEDIATE_SCAN
                    // agar listener ContentUriTrigger tetap bisa langsung di-rearm bersih.
                    if (isContentUriTriggerWork && (isCancelled || isTransientWorkerError(t))) {
                        enqueueMediaEventScan(
                            context = appCtx,
                            changedUris = triggeredUris,
                            triggerSource = if (isCancelled) "CANCELLED_TRIGGER_FALLBACK" else "TRANSIENT_TRIGGER_FALLBACK"
                        )
                    }
                }
                when {
                    willReturnRetry -> Result.retry()
                    isContentUriTriggerWork -> Result.success()
                    isCancelled -> Result.retry()
                    else -> Result.failure()
                }
            } finally {
                withContext(NonCancellable) {
                    activeWorkerNames.remove(trackedWorkName)
                    val remWorkers = BackupForegroundService.activeServiceWorkersCounter.decrementAndGet().coerceAtLeast(0)
                    val noActiveTransfers = !locator.isOrchestratorInitialized || !locator.orchestrator.hasActiveTransfersOrDownloads()
                    if (noActiveTransfers) {
                        if (BackupForegroundService.isServiceCurrentlyForeground &&
                            BackupForegroundService.shouldKeepStandbyServiceAlive(appCtx)
                        ) {
                            BackupForegroundService.enterStandbyMonitoringMode(appCtx, forceUpdate = true)
                        } else if (!BackupForegroundService.isServiceCurrentlyForeground) {
                            BackupForegroundService.cancelStandbyNotificationIfStandbyOff(appCtx)
                        }
                    }
                    SystemDiagnosticTracker.recordActiveConcurrency(
                        context = appCtx,
                        activeWorkers = remWorkers,
                        activeCoroutines = if (locator.isOrchestratorInitialized) locator.orchestrator.currentActiveCoroutinesCount() else 0,
                        componentName = "MediaContentTriggerWorker"
                    )
                    val latest = runCatching { locator.preferences.getSnapshot() }
                        .getOrElse { locator.preferences.getOrHydrateCachedSnapshot() }
                    if (latest.autoBackupEnabled) {
                        val shouldRearmTrigger = isContentUriTriggerWork && (!willReturnRetry || wasCancelled)
                        scheduleMediaContentTriggerWork(
                            context = appCtx,
                            autoBackupEnabled = true,
                            policyMode = latest.networkPolicy,
                            rearmAfterTriggerCompletion = shouldRearmTrigger,
                            forceReplace = wasCancelled && isContentUriTriggerWork,
                            triggerSource = when {
                                wasCancelled && isContentUriTriggerWork -> "MEDIA_TRIGGER_CANCEL_REARM"
                                shouldRearmTrigger -> "MEDIA_TRIGGER_REARM"
                                else -> "MEDIA_WORKER_VERIFY_TRIGGER"
                            },
                            currentWorkId = workId
                        )
                        if (!willReturnRetry &&
                            !isContentUriTriggerWork &&
                            (dirtyMediaEventFlag.get() || pendingDirtyMediaUris.isNotEmpty())
                        ) {
                            enqueueMediaEventScan(
                                context = appCtx,
                                changedUris = emptyList(),
                                triggerSource = "DIRTY_FOLLOW_UP_AFTER_MEDIA_WORKER"
                            )
                        }
                    }
                }
            }
        }

        /**
         * Eksekusi inti Worker 2 (`WORK_PERIODIC_RECONCILIATION` / `PeriodicReconciliationWorker`):
         * Menjalankan rekonsiliasi inkremental MediaStore + SAF secara berkala tanpa constraint jaringan.
         */
        suspend fun executePeriodicReconciliationWorkerPass(
            context: Context,
            workId: String = "manual_periodic_reconcile",
            runAttemptCount: Int = 0,
            triggerSource: String = "PERIODIC_30M",
            runUploadsInline: Boolean = Build.FINGERPRINT.equals("robolectric", ignoreCase = true)
        ): Result {
            val appCtx = context.applicationContext
            val startMs = SystemClock.elapsedRealtime()
            val locator = ServiceLocator.getInstance(appCtx)
            val settings = locator.preferences.getSnapshot()

            if (!settings.autoBackupEnabled) {
                SystemDiagnosticTracker.recordSchedulerEvent(
                    context = appCtx,
                    eventType = "SCHEDULER_CANCELLED",
                    uniqueWorkName = WORK_PERIODIC_RECONCILIATION,
                    workId = workId,
                    schedulerType = "WORK_MANAGER",
                    triggerSource = triggerSource,
                    workState = "CANCELLED_AUTO_BACKUP_OFF",
                    runAttemptCount = runAttemptCount,
                    resultStatus = "SKIPPED_DISABLED",
                    constraintsSummary = "interval=${PERIODIC_RECONCILIATION_INTERVAL_MINUTES}m,network=NOT_REQUIRED"
                )
                return Result.success()
            }

            activeWorkerNames.add(WORK_PERIODIC_RECONCILIATION)
            val activeWorkers = BackupForegroundService.activeServiceWorkersCounter.incrementAndGet()
            SystemDiagnosticTracker.recordActiveConcurrency(
                context = appCtx,
                activeWorkers = activeWorkers,
                activeCoroutines = if (locator.isOrchestratorInitialized) locator.orchestrator.currentActiveCoroutinesCount() + 1 else 1,
                componentName = "PeriodicReconciliationWorker"
            )
            SystemDiagnosticTracker.recordSchedulerEvent(
                context = appCtx,
                eventType = "SCHEDULER_STARTED",
                uniqueWorkName = WORK_PERIODIC_RECONCILIATION,
                workId = workId,
                schedulerType = "WORK_MANAGER",
                triggerSource = triggerSource,
                workState = "RUNNING",
                runAttemptCount = runAttemptCount,
                resultStatus = "RUNNING",
                constraintsSummary = "interval=${PERIODIC_RECONCILIATION_INTERVAL_MINUTES}m,network=NOT_REQUIRED"
            )

            var wasCancelled = false
            var takenSafTreesForCancelRecovery: Set<String> = emptySet()
            return try {
                simulatedWorkerFailureProvider?.invoke(WORK_PERIODIC_RECONCILIATION, runAttemptCount)?.let { throw it }

                locator.mediaScanner.registerObserversIfNeeded()
                val recoveredInterrupted = locator.orchestrator.recoverInterruptedJobsIfNeeded(
                    triggerSource = triggerSource
                )

                val netAllowed = locator.networkPolicyManager.evaluateUploadAllowed(
                    settings = settings,
                    fileSizeBytes = 0L,
                    isManualTrigger = false
                ) is com.example.network.PolicyCheckResult.Allowed

                // Pulihkan item FAILED_RETRYABLE lama (>25 menit) ke QUEUED jika jaringan saat ini siap & batas pengaman belum terlampaui
                var recoveredRetryableCount = 0
                if (netAllowed && locator.orchestrator.canAttemptAutoDispatchOrSelfHeal()) {
                    val nowCheckMs = System.currentTimeMillis()
                    val staleCutoffMs = nowCheckMs - 25 * 60_000L
                    val pendingForHeal = locator.dao.getPendingItemsForWorker()
                    for (item in pendingForHeal) {
                        if ((item.status == com.example.data.db.JobStatus.FAILED_RETRYABLE.name ||
                                item.status == com.example.data.db.JobStatus.FAILED.name) &&
                            item.updatedAt <= staleCutoffMs
                        ) {
                            locator.dao.upsertItem(
                                item.copy(
                                    status = com.example.data.db.JobStatus.QUEUED.name,
                                    nextRetryAt = null,
                                    retryCount = 0,
                                    lastError = "Dijadwalkan ulang otomatis oleh pemulihan berkala",
                                    errorPermanent = false,
                                    updatedAt = nowCheckMs
                                )
                            )
                            recoveredRetryableCount++
                        }
                    }
                }

                val hadPersistedDirty = hasPendingDirtyEvents(appCtx)
                val nowScanMs = System.currentTimeMillis()
                val lastReconcileAt = settings.lastReconciliationAt
                val deepSweepPrefs = appCtx.getSharedPreferences("backup_worker_deep_sweep_prefs", Context.MODE_PRIVATE)
                val lastDeepSweepAt = deepSweepPrefs.getLong("last_deep_sweep_at_ms", 0L)
                val deepSweepDue = lastReconcileAt <= 0L ||
                    lastDeepSweepAt <= 0L ||
                    (nowScanMs - lastDeepSweepAt) >= 2 * 60 * 60_000L ||
                    hadPersistedDirty
                // Jendela pemindaian adaptif: mencakup seluruh jeda sejak rekonsiliasi terakhir agar file saat Doze tidak terlewat
                val dynamicWindowMs = if (lastReconcileAt in 1 until nowScanMs) {
                    ((nowScanMs - lastReconcileAt) + 15 * 60_000L).coerceIn(30 * 60_000L, 24 * 60 * 60_000L)
                } else {
                    6 * 60 * 60_000L
                }

                val (_, dirtyUris) = takeAndClearDirtyMediaBatch(appCtx)
                // Beta.11 gerbang bersama: periodik tanpa dirty dan tanpa
                // antrean tidak mengulang scan yang baru dijalankan jalur
                // lain dalam 25 menit.
                val pendingBeforePeriodic = runCatching {
                    locator.dao.getPendingItemsForWorker().size
                }.getOrDefault(0)
                if (!hadPersistedDirty && dirtyUris.isEmpty() && pendingBeforePeriodic == 0 &&
                    recoveredInterrupted == 0 &&
                    !locator.preferences.tryClaimBackgroundScan(
                        com.example.data.prefs.AppPreferencesRepository.BACKGROUND_SCAN_GATE_MS, nowScanMs
                    )
                ) {
                    SystemDiagnosticTracker.recordSchedulerEvent(
                        context = appCtx,
                        eventType = "SCHEDULER_FINISHED",
                        uniqueWorkName = WORK_PERIODIC_RECONCILIATION,
                        workId = workId,
                        schedulerType = "WORK_MANAGER",
                        triggerSource = triggerSource,
                        workState = "SUCCEEDED",
                        runAttemptCount = runAttemptCount,
                        resultStatus = "QUIET_SKIP",
                        constraintsSummary = "interval=${PERIODIC_RECONCILIATION_INTERVAL_MINUTES}m,gate=background_scan"
                    )
                    return Result.success()
                }
                val fastQueued = locator.mediaScanner.requestMediaScan(
                    source = com.example.backup.ScanTriggerSource.WORK_MANAGER,
                    changedUris = dirtyUris,
                    recentWindowMs = dynamicWindowMs
                )

                // Jalankan full 20-page sweep setiap 2 jam / saat ada dirty event, dan jaring pengaman 2 jam terakhir
                // (independen dari checkpoint) setiap 30 menit agar tidak ada file baru yang bisa tertahan lama.
                val dirtySafTrees = takeAndClearDirtySafTrees(appCtx)
                takenSafTreesForCancelRecovery = dirtySafTrees
                val hasSafFolders = runCatching {
                    locator.dao.getEnabledMonitoredFolders().isNotEmpty()
                }.getOrDefault(false)
                val safQueued = when {
                    // SAF tidak punya event saat proses mati: scan tiap
                    // periodik bila folder SAF ada, bukan hanya deep-sweep.
                    "__ALL_ENABLED_SAF__" in dirtySafTrees || hasSafFolders -> {
                        locator.mediaScanner.requestSafScan(
                            explicitTreeUri = null,
                            source = com.example.backup.ScanTriggerSource.WORK_MANAGER
                        )
                    }
                    dirtySafTrees.isNotEmpty() -> {
                        var count = 0
                        for (rawTree in dirtySafTrees) {
                            val parsed = runCatching { android.net.Uri.parse(rawTree) }.getOrNull() ?: continue
                            count += locator.mediaScanner.requestSafScan(
                                explicitTreeUri = parsed,
                                source = com.example.backup.ScanTriggerSource.WORK_MANAGER
                            )
                        }
                        count
                    }
                    else -> 0
                }
                val reconcileQueued = if (deepSweepDue) {
                    deepSweepPrefs.edit().putLong("last_deep_sweep_at_ms", nowScanMs).apply()
                    locator.mediaScanner.requestFullReconciliation(
                        source = com.example.backup.ScanTriggerSource.WORK_MANAGER,
                        sinceTimestampMillis = 0L,
                        includeAllUnbackedUp = true
                    )
                } else {
                    // Beta.11: rekonsiliasi penuh jendela 2 jam tiap 30
                    // menit dihapus; delta checkpoint di atas sudah
                    // mencakup file baru. Full sweep tetap 2 jam sekali.
                    0
                }

                val totalEnqueued = fastQueued + safQueued + reconcileQueued
                val hasPending = totalEnqueued > 0 || locator.dao.getPendingItemsForWorker().isNotEmpty()
                if (hasPending) {
                    if (runUploadsInline && netAllowed && locator.orchestrator.canAttemptAutoDispatchOrSelfHeal()) {
                        if (Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) {
                            locator.orchestrator.processPendingQueue(
                                isManualTrigger = false,
                                waitIfAlreadyRunning = true
                            )
                        } else {
                            // Batasi inline upload agar worker periodik tetap selesai aman dalam kuota 10 menit WorkManager;
                            // sisa antrean otomatis dilanjutkan oleh WORK_PENDING_RECOVERY.
                            kotlinx.coroutines.withTimeoutOrNull(4 * 60_000L) {
                                locator.orchestrator.processPendingQueue(
                                    isManualTrigger = false,
                                    waitIfAlreadyRunning = true
                                )
                            }
                        }
                    }
                    if (locator.orchestrator.hasRunnablePendingItems(isManualTrigger = false)) {
                        enqueuePendingRecoveryWork(
                            context = appCtx,
                            triggerSource = "PERIODIC_RECONCILIATION(enqueued=$totalEnqueued)"
                        )
                    }
                    scheduleDelayedRetryRecoveryIfNeeded(
                        context = appCtx,
                        fromWorkerWorkId = null,
                        triggerSource = "PERIODIC_RECONCILIATION_RETRY_WAIT"
                    )
                }
                if (locator.mediaScanner.pendingWriteUris.isNotEmpty() ||
                    locator.preferences.getPersistedPendingMediaUris().isNotEmpty()
                ) {
                    schedulePendingWriteFollowUpWork(
                        context = appCtx,
                        attempt = 0,
                        triggerSource = "PERIODIC_RECONCILIATION_IS_PENDING"
                    )
                }

                val shouldNotifyInBackground = Build.FINGERPRINT.equals("robolectric", ignoreCase = true) ||
                    !BackupForegroundService.isAppProcessInForeground(appCtx)
                val remainingQueue = locator.dao.getPendingItemsForWorker().size
                val totalRecoveredNow = recoveredInterrupted + recoveredRetryableCount
                if (shouldNotifyInBackground &&
                    (totalRecoveredNow > 0 || totalEnqueued > 0 || remainingQueue > 0)
                ) {
                    NotificationLanguageSync.sync(appCtx)
                    val summaryContent = when {
                        totalRecoveredNow > 0 || totalEnqueued > 0 ->
                            tr("Memulihkan $totalRecoveredNow job & mendeteksi $totalEnqueued file baru ($remainingQueue antrean aktif). Aplikasi tetap hidup.", "Recovered $totalRecoveredNow jobs and detected $totalEnqueued new files ($remainingQueue active in queue). The app is still running.")
                        else ->
                            tr("Auto-Recovery aktif memantau & memproses $remainingQueue antrean cadangan di latar belakang.", "Auto-Recovery is actively monitoring and processing $remainingQueue backup queue items in the background.")
                    }
                    BackupForegroundService.postTransientAutoRecoveryNotification(
                        context = appCtx,
                        triggerSource = triggerSource,
                        title = tr("Auto-Recovery Aktif • Aplikasi Tetap Hidup", "Auto-Recovery Active • App Still Running"),
                        content = summaryContent,
                        recoveredCount = totalRecoveredNow,
                        pendingCount = remainingQueue,
                        bypassCooldown = totalRecoveredNow > 0 || totalEnqueued > 0,
                        timeoutMs = 60_000L
                    )
                }

                val durationMs = (SystemClock.elapsedRealtime() - startMs).coerceAtLeast(0L)
                SystemDiagnosticTracker.recordSchedulerEvent(
                    context = appCtx,
                    eventType = "SCHEDULER_FINISHED",
                    uniqueWorkName = WORK_PERIODIC_RECONCILIATION,
                    workId = workId,
                    schedulerType = "WORK_MANAGER",
                    triggerSource = triggerSource,
                    workState = "SUCCEEDED",
                    runAttemptCount = runAttemptCount,
                    durationMs = durationMs,
                    resultStatus = "SUCCESS",
                    constraintsSummary = "interval=${PERIODIC_RECONCILIATION_INTERVAL_MINUTES}m,network=NOT_REQUIRED",
                    extraDetails = "fast=$fastQueued saf=$safQueued reconcile=$reconcileQueued recovered=$recoveredInterrupted+$recoveredRetryableCount deep=$deepSweepDue winMs=$dynamicWindowMs inline=$runUploadsInline"
                )
                Result.success()
            } catch (t: Throwable) {
                val durationMs = (SystemClock.elapsedRealtime() - startMs).coerceAtLeast(0L)
                val isCancelled = t is CancellationException
                if (isCancelled) {
                    wasCancelled = true
                    markMediaEventDirty(appCtx, emptyList(), "PERIODIC_CANCEL_RECOVERY")
                    if (takenSafTreesForCancelRecovery.isNotEmpty()) {
                        val parsedSafUris = takenSafTreesForCancelRecovery
                            .filter { it != "__ALL_ENABLED_SAF__" }
                            .mapNotNull { runCatching { android.net.Uri.parse(it) }.getOrNull() }
                        markSafEventDirty(appCtx, parsedSafUris, "PERIODIC_CANCEL_RECOVERY")
                    }
                }
                val isTransient = !isCancelled && isTransientWorkerError(t) && runAttemptCount < MAX_TRANSIENT_RETRY_ATTEMPTS
                val outcomeLabel = when {
                    isCancelled -> "CANCELLED"
                    isTransient -> "RETRY"
                    else -> "FAILURE"
                }
                if (!isCancelled) {
                    SystemDiagnosticTracker.record(
                        appCtx,
                        eventType = "WORK_FAILED",
                        componentName = "PeriodicReconciliationWorker",
                        status = outcomeLabel,
                        details = t.message ?: "Kegagalan PeriodicReconciliationWorker",
                        exceptionClass = t.javaClass.simpleName
                    )
                }
                SystemDiagnosticTracker.recordSchedulerEvent(
                    context = appCtx,
                    eventType = if (isCancelled) "SCHEDULER_CANCELLED" else "SCHEDULER_FAILED",
                    uniqueWorkName = WORK_PERIODIC_RECONCILIATION,
                    workId = workId,
                    schedulerType = "WORK_MANAGER",
                    triggerSource = triggerSource,
                    workState = when {
                        isCancelled -> "CANCELLED_RECOVERING"
                        isTransient -> "ENQUEUED_RETRY"
                        else -> "FAILED_PERMANENT"
                    },
                    existingWorkPolicy = "KEEP",
                    runAttemptCount = runAttemptCount,
                    durationMs = durationMs,
                    resultStatus = if (isCancelled) "CANCELLED_RECOVERING" else outcomeLabel,
                    errorClass = if (isCancelled) null else t.javaClass.simpleName,
                    errorReason = if (isCancelled) {
                        "Rekonsiliasi dibatalkan; event ditandai dan dijadwalkan ulang otomatis."
                    } else {
                        t.message ?: "Periodic reconciliation error"
                    },
                    constraintsSummary = "interval=${PERIODIC_RECONCILIATION_INTERVAL_MINUTES}m,network=NOT_REQUIRED"
                )
                if (isTransient || isCancelled) Result.retry() else Result.failure()
            } finally {
                withContext(NonCancellable) {
                    activeWorkerNames.remove(WORK_PERIODIC_RECONCILIATION)
                    val remWorkers = BackupForegroundService.activeServiceWorkersCounter.decrementAndGet().coerceAtLeast(0)
                    SystemDiagnosticTracker.recordActiveConcurrency(
                        context = appCtx,
                        activeWorkers = remWorkers,
                        activeCoroutines = if (locator.isOrchestratorInitialized) locator.orchestrator.currentActiveCoroutinesCount() else 0,
                        componentName = "PeriodicReconciliationWorker"
                    )
                    // Self-heal: pastikan listener WORK_MEDIA_EVENT ContentUriTrigger dan antrean WORK_PENDING_RECOVERY
                    // dipulihkan otomatis apabila pernah mati/dibatalkan/terhenti OS.
                    val latest = runCatching { locator.preferences.getSnapshot() }
                        .getOrElse { locator.preferences.getOrHydrateCachedSnapshot() }
                    if (latest.autoBackupEnabled) {
                        scheduleMediaContentTriggerWork(
                            context = appCtx,
                            autoBackupEnabled = true,
                            policyMode = latest.networkPolicy,
                            rearmAfterTriggerCompletion = false,
                            forceReplace = false,
                            triggerSource = if (wasCancelled) "PeriodicReconciliationWorker.cancelSelfHeal" else "PeriodicReconciliationWorker.selfHeal"
                        )
                        val hasRunnable = runCatching {
                            locator.orchestrator.hasRunnablePendingItems(isManualTrigger = false)
                        }.getOrDefault(false)
                        if (hasRunnable) {
                            val wm = getWorkManagerSafe(appCtx)
                            val existingRecovery = runCatching {
                                wm.getWorkInfosForUniqueWork(WORK_PENDING_RECOVERY).get()
                            }.getOrDefault(emptyList())
                            val hasActiveOrEnqueued = existingRecovery.any {
                                it.state == androidx.work.WorkInfo.State.RUNNING ||
                                    (it.state == androidx.work.WorkInfo.State.ENQUEUED &&
                                        TAG_PENDING_RECOVERY_DELAYED !in it.tags)
                            }
                            if (!hasActiveOrEnqueued) {
                                enqueuePendingRecoveryWork(
                                    context = appCtx,
                                    policyMode = latest.networkPolicy,
                                    triggerSource = "PeriodicReconciliationWorker.selfHealQueue"
                                )
                            }
                        }
                        scheduleDelayedRetryRecoveryIfNeeded(
                            context = appCtx,
                            fromWorkerWorkId = null,
                            triggerSource = "PeriodicReconciliationWorker.selfHealRetryWait"
                        )
                        val hasRemainingDirtySaf = runCatching {
                            pendingDirtySafTreeUris.isNotEmpty() ||
                                locator.preferences.getPersistedDirtySafTrees().isNotEmpty()
                        }.getOrDefault(false)
                        if (hasRemainingDirtySaf) {
                            enqueueSafReconciliation(
                                context = appCtx,
                                treeUri = null,
                                triggerSource = if (wasCancelled) "PeriodicReconciliationWorker.cancelSelfHealSaf" else "PeriodicReconciliationWorker.selfHealSaf"
                            )
                        }
                    }
                }
            }
        }

        /**
         * Eksekusi inti Worker 3 (`WORK_SAF_RECONCILIATION` / `SafReconciliationWorker`):
         * Menjalankan incremental SAF scan melalui `ScanCoordinator` dan menguras dirty SAF trees.
         */
        suspend fun executeSafReconciliationWorkerPass(
            context: Context,
            workId: String = "manual_saf_reconcile",
            runAttemptCount: Int = 0,
            explicitTreeUri: android.net.Uri? = null,
            triggerSource: String = "SAF_RECONCILIATION"
        ): Result {
            val appCtx = context.applicationContext
            val startMs = SystemClock.elapsedRealtime()
            val locator = ServiceLocator.getInstance(appCtx)
            val settings = locator.preferences.getSnapshot()

            if (!settings.autoBackupEnabled) {
                SystemDiagnosticTracker.recordSchedulerEvent(
                    context = appCtx,
                    eventType = "SCHEDULER_CANCELLED",
                    uniqueWorkName = WORK_SAF_RECONCILIATION,
                    workId = workId,
                    schedulerType = "WORK_MANAGER",
                    triggerSource = triggerSource,
                    workState = "CANCELLED_AUTO_BACKUP_OFF",
                    runAttemptCount = runAttemptCount,
                    resultStatus = "SKIPPED_DISABLED",
                    constraintsSummary = "network=NOT_REQUIRED"
                )
                return Result.success()
            }

            activeWorkerNames.add(WORK_SAF_RECONCILIATION)
            val activeWorkers = BackupForegroundService.activeServiceWorkersCounter.incrementAndGet()
            SystemDiagnosticTracker.recordActiveConcurrency(
                context = appCtx,
                activeWorkers = activeWorkers,
                activeCoroutines = if (locator.isOrchestratorInitialized) locator.orchestrator.currentActiveCoroutinesCount() + 1 else 1,
                componentName = "SafReconciliationWorker"
            )
            SystemDiagnosticTracker.recordSchedulerEvent(
                context = appCtx,
                eventType = "SCHEDULER_STARTED",
                uniqueWorkName = WORK_SAF_RECONCILIATION,
                workId = workId,
                schedulerType = "WORK_MANAGER",
                triggerSource = triggerSource,
                workState = "RUNNING",
                runAttemptCount = runAttemptCount,
                resultStatus = "RUNNING",
                constraintsSummary = "network=NOT_REQUIRED"
            )

            return try {
                simulatedWorkerFailureProvider?.invoke(WORK_SAF_RECONCILIATION, runAttemptCount)?.let { throw it }

                var totalSafQueued = 0
                var drainPass = 0
                var currentExplicitUri = explicitTreeUri

                do {
                    val dirtyTrees = takeAndClearDirtySafTrees(appCtx, currentExplicitUri)
                    currentExplicitUri = null
                    if (dirtyTrees.isEmpty() || "__ALL_ENABLED_SAF__" in dirtyTrees) {
                        totalSafQueued += locator.mediaScanner.requestSafScan(
                            explicitTreeUri = null,
                            source = com.example.backup.ScanTriggerSource.WORK_MANAGER
                        )
                    } else {
                        for (rawTree in dirtyTrees) {
                            val parsed = runCatching { android.net.Uri.parse(rawTree) }.getOrNull()
                            totalSafQueued += locator.mediaScanner.requestSafScan(
                                explicitTreeUri = parsed,
                                source = com.example.backup.ScanTriggerSource.WORK_MANAGER
                            )
                        }
                    }
                    drainPass++
                } while (drainPass < MAX_DIRTY_DRAIN_ITERATIONS && pendingDirtySafTreeUris.isNotEmpty())

                if (totalSafQueued > 0 || locator.dao.getPendingItemsForWorker().isNotEmpty()) {
                    val netAllowed = locator.networkPolicyManager.evaluateUploadAllowed(
                        settings = settings,
                        fileSizeBytes = 0L,
                        isManualTrigger = false
                    ) is com.example.network.PolicyCheckResult.Allowed
                    if (netAllowed && locator.orchestrator.canAttemptAutoDispatchOrSelfHeal()) {
                        locator.orchestrator.processPendingQueue(
                            isManualTrigger = false,
                            waitIfAlreadyRunning = true
                        )
                    }
                    if (locator.orchestrator.hasRunnablePendingItems(isManualTrigger = false)) {
                        enqueuePendingRecoveryWork(
                            context = appCtx,
                            triggerSource = "SAF_RECONCILIATION(queued=$totalSafQueued)"
                        )
                    }
                }

                if (totalSafQueued > 0) {
                    NotificationLanguageSync.sync(appCtx)
                    BackupForegroundService.postTransientAutoRecoveryNotification(
                        context = appCtx,
                        triggerSource = "SAF_RECONCILIATION",
                        content = tr("Folder terpantau menemukan $totalSafQueued file baru dan memasukkannya ke antrean backup.", "Monitored folders found $totalSafQueued new files and added them to the backup queue."),
                        pendingCount = totalSafQueued,
                        timeoutMs = 60_000L
                    )
                }
                val durationMs = (SystemClock.elapsedRealtime() - startMs).coerceAtLeast(0L)
                SystemDiagnosticTracker.recordSchedulerEvent(
                    context = appCtx,
                    eventType = "SCHEDULER_FINISHED",
                    uniqueWorkName = WORK_SAF_RECONCILIATION,
                    workId = workId,
                    schedulerType = "WORK_MANAGER",
                    triggerSource = triggerSource,
                    workState = "SUCCEEDED",
                    runAttemptCount = runAttemptCount,
                    durationMs = durationMs,
                    resultStatus = "SUCCESS",
                    constraintsSummary = "network=NOT_REQUIRED",
                    extraDetails = "safQueued=$totalSafQueued drainPasses=$drainPass"
                )
                Result.success()
            } catch (t: Throwable) {
                val durationMs = (SystemClock.elapsedRealtime() - startMs).coerceAtLeast(0L)
                val isCancelled = t is CancellationException
                if (isCancelled) {
                    markSafEventDirty(appCtx, listOfNotNull(explicitTreeUri), "SAF_CANCEL_RECOVERY:$triggerSource")
                }
                val isTransient = isTransientWorkerError(t) && runAttemptCount < MAX_TRANSIENT_RETRY_ATTEMPTS
                val outcomeLabel = if (isCancelled) "CANCELLED" else if (isTransient) "RETRY" else "FAILURE"
                SystemDiagnosticTracker.record(
                    appCtx,
                    eventType = "WORK_FAILED",
                    componentName = "SafReconciliationWorker",
                    status = outcomeLabel,
                    details = t.message ?: "Kegagalan SafReconciliationWorker",
                    exceptionClass = t.javaClass.simpleName
                )
                SystemDiagnosticTracker.recordSchedulerEvent(
                    context = appCtx,
                    eventType = "SCHEDULER_FAILED",
                    uniqueWorkName = WORK_SAF_RECONCILIATION,
                    workId = workId,
                    schedulerType = "WORK_MANAGER",
                    triggerSource = triggerSource,
                    workState = if (isTransient) "ENQUEUED_RETRY" else "FAILED_PERMANENT",
                    runAttemptCount = runAttemptCount,
                    durationMs = durationMs,
                    resultStatus = outcomeLabel,
                    errorClass = t.javaClass.simpleName,
                    errorReason = t.message ?: "SAF worker error",
                    constraintsSummary = "network=NOT_REQUIRED"
                )
                if (isTransient) Result.retry() else Result.failure()
            } finally {
                withContext(NonCancellable) {
                    activeWorkerNames.remove(WORK_SAF_RECONCILIATION)
                    val remWorkers = BackupForegroundService.activeServiceWorkersCounter.decrementAndGet().coerceAtLeast(0)
                    SystemDiagnosticTracker.recordActiveConcurrency(
                        context = appCtx,
                        activeWorkers = remWorkers,
                        activeCoroutines = if (locator.isOrchestratorInitialized) locator.orchestrator.currentActiveCoroutinesCount() else 0,
                        componentName = "SafReconciliationWorker"
                    )
                }
            }
        }

        /**
         * Eksekusi inti Worker 4 (`WORK_PENDING_RECOVERY` / `BackupSyncWorker`):
         * Memulihkan pekerjaan yang terputus, menguras dirty scan jika ada, dan mengunggah
         * antrean Room ke Telegram sesuai kebijakan jaringan.
         */
        suspend fun executePendingRecoveryWorkerPass(
            context: Context,
            workId: String = "manual_pending_recovery",
            runAttemptCount: Int = 0,
            triggerSource: String = "PENDING_RECOVERY_QUEUE",
            onBeforeUploadStart: (suspend () -> Unit)? = null
        ): Result {
            val appCtx = context.applicationContext
            val startMs = SystemClock.elapsedRealtime()
            val locator = ServiceLocator.getInstance(appCtx)
            val settings = locator.preferences.getSnapshot()

            if (!settings.autoBackupEnabled) {
                locator.logger.flushPendingLogsToTelegram()
                SystemDiagnosticTracker.recordSchedulerEvent(
                    context = appCtx,
                    eventType = "SCHEDULER_CANCELLED",
                    uniqueWorkName = WORK_PENDING_RECOVERY,
                    workId = workId,
                    schedulerType = "WORK_MANAGER",
                    triggerSource = triggerSource,
                    workState = "CANCELLED_AUTO_BACKUP_OFF",
                    runAttemptCount = runAttemptCount,
                    resultStatus = "SKIPPED_DISABLED",
                    constraintsSummary = "network=${settings.networkPolicy.name}"
                )
                return Result.success()
            }

            activeWorkerNames.add(WORK_PENDING_RECOVERY)
            val activeWorkers = BackupForegroundService.activeServiceWorkersCounter.incrementAndGet()
            SystemDiagnosticTracker.recordActiveConcurrency(
                context = appCtx,
                activeWorkers = activeWorkers,
                activeCoroutines = if (locator.isOrchestratorInitialized) locator.orchestrator.currentActiveCoroutinesCount() + 1 else 1,
                componentName = "BackupSyncWorker"
            )
            SystemDiagnosticTracker.recordSchedulerEvent(
                context = appCtx,
                eventType = "SCHEDULER_STARTED",
                uniqueWorkName = WORK_PENDING_RECOVERY,
                workId = workId,
                schedulerType = "WORK_MANAGER",
                triggerSource = triggerSource,
                workState = "RUNNING",
                runAttemptCount = runAttemptCount,
                resultStatus = "RUNNING",
                constraintsSummary = "network=${settings.networkPolicy.name}"
            )

            ensurePersistentSchedulesRegistered(
                context = appCtx,
                autoBackupEnabled = true,
                policyMode = settings.networkPolicy,
                forceUpdate = false,
                triggerSource = "BackupSyncWorker.doWork"
            )

            val wakeLock = BackupForegroundService.acquirePartialWakeLock(
                context = appCtx,
                tag = "gfar:BackupSyncWorkerWakeLock",
                timeoutMs = 5 * 60_000L
            )
            var willReturnRetry = false
            var wasCancelled = false
            var shouldRecoverWithCooldown = false
            return try {
                simulatedWorkerFailureProvider?.invoke(WORK_PENDING_RECOVERY, runAttemptCount)?.let { throw it }

                locator.mediaScanner.registerObserversIfNeeded()
                val recoveredInterrupted = locator.orchestrator.recoverInterruptedJobsIfNeeded(
                    triggerSource = triggerSource
                )
                val nowScanMs = System.currentTimeMillis()
                val lastReconcileAt = settings.lastReconciliationAt
                val dynamicWindowMs = if (lastReconcileAt in 1 until nowScanMs) {
                    ((nowScanMs - lastReconcileAt) + 15 * 60_000L).coerceIn(30 * 60_000L, 24 * 60 * 60_000L)
                } else {
                    6 * 60 * 60_000L
                }

                val isRecoveryTrigger = recoveredInterrupted > 0 ||
                    triggerSource.contains("BOOT", ignoreCase = true) ||
                    triggerSource.contains("RECOVERY", ignoreCase = true) ||
                    triggerSource.contains("FGS_", ignoreCase = true) ||
                    triggerSource.contains("TASK_REMOVED", ignoreCase = true) ||
                    triggerSource.contains("BACKUP_SYNC_", ignoreCase = true) ||
                    triggerSource.contains("TIMEOUT", ignoreCase = true) ||
                    triggerSource.contains("MEDIA_EVENT", ignoreCase = true) ||
                    triggerSource.contains("PERIODIC", ignoreCase = true) ||
                    triggerSource.contains("WORK_MANAGER_DELEGATE", ignoreCase = true)
                val staleReconcile = lastReconcileAt <= 0L ||
                    (nowScanMs - lastReconcileAt) >= 15 * 60_000L
                val hasSafFolders = runCatching {
                    locator.dao.getEnabledMonitoredFolders().isNotEmpty()
                }.getOrDefault(false)
                val initialNetAllowed = locator.networkPolicyManager.evaluateUploadAllowed(
                    settings = settings,
                    fileSizeBytes = 0L,
                    isManualTrigger = false
                ) is com.example.network.PolicyCheckResult.Allowed

                // Pulihkan hanya item FAILED_RETRYABLE/FAILED lama (>= 25 menit) agar batas retry normal tetap dihormati
                var healedStaleRetryable = 0
                if (initialNetAllowed && locator.orchestrator.canAttemptAutoDispatchOrSelfHeal()) {
                    val staleCutoffMs = nowScanMs - 25 * 60_000L
                    val pendingForHeal = locator.dao.getPendingItemsForWorker()
                    for (item in pendingForHeal) {
                        if ((item.status == com.example.data.db.JobStatus.FAILED_RETRYABLE.name ||
                                item.status == com.example.data.db.JobStatus.FAILED.name) &&
                            item.updatedAt <= staleCutoffMs
                        ) {
                            locator.dao.upsertItem(
                                item.copy(
                                    status = com.example.data.db.JobStatus.QUEUED.name,
                                    nextRetryAt = null,
                                    retryCount = 0,
                                    lastError = "Dijadwalkan ulang otomatis oleh pemulihan antrean",
                                    errorPermanent = false,
                                    updatedAt = nowScanMs
                                )
                            )
                            healedStaleRetryable++
                        }
                    }
                }
                val isInBackgroundOrTest = Build.FINGERPRINT.equals("robolectric", ignoreCase = true) ||
                    !BackupForegroundService.isAppProcessInForeground(appCtx)

                var totalScannedInPass = 0
                var drainPass = 0
                var lastNetAllowed = initialNetAllowed
                do {
                    dirtyQueueRerunFlag.set(false)
                    // Jika ada dirty media/SAF event atau pemicu pemulihan/timeout/reconcile tertunda,
                    // pindai MediaStore & SAF secara inkremental terlebih dahulu agar file baru tidak terlewat
                    val (hadDirtyMedia, dirtyUris) = takeAndClearDirtyMediaBatch(appCtx)
                    if (hadDirtyMedia ||
                        (drainPass == 0 && (isRecoveryTrigger || staleReconcile))
                    ) {
                        totalScannedInPass += locator.mediaScanner.requestMediaScan(
                            source = com.example.backup.ScanTriggerSource.WORK_MANAGER,
                            changedUris = dirtyUris,
                            recentWindowMs = dynamicWindowMs
                        )
                    }
                    val dirtySaf = takeAndClearDirtySafTrees(appCtx)
                    if (dirtySaf.isNotEmpty() || (drainPass == 0 && hasSafFolders && (isRecoveryTrigger || staleReconcile))) {
                        totalScannedInPass += locator.mediaScanner.requestSafScan(
                            explicitTreeUri = null,
                            source = com.example.backup.ScanTriggerSource.WORK_MANAGER
                        )
                    }

                    // Pemrosesan upload hanya dijalankan apabila kebijakan jaringan mengizinkan
                    val netAllowed = locator.networkPolicyManager.evaluateUploadAllowed(
                        settings = settings,
                        fileSizeBytes = 0L,
                        isManualTrigger = false
                    ) is com.example.network.PolicyCheckResult.Allowed
                    lastNetAllowed = netAllowed
                    if (netAllowed) {
                        if (locator.orchestrator.hasEligibleTransferWork(isManualTrigger = false)) {
                            runCatching { onBeforeUploadStart?.invoke() }
                        }
                        val workerProgressJob = locator.engineScope.launch {
                            var sawActiveTransfers = false
                            locator.orchestrator.activeTransfersMapFlow.collect { activeMap ->
                                if (activeMap.isNotEmpty()) {
                                    sawActiveTransfers = true
                                    locator.orchestrator.refreshAndroidTransferProgressNotification(forceUpdate = false)
                                } else if (sawActiveTransfers) {
                                    sawActiveTransfers = false
                                    runCatching {
                                        locator.orchestrator.refreshAndroidTransferProgressNotification(forceUpdate = true)
                                    }
                                    runCatching {
                                        BackupForegroundService.notifyTransferQueueDrained(
                                            appCtx,
                                            reason = "Seluruh transfer/pratinjau aktif selesai"
                                        )
                                    }
                                }
                            }
                        }
                        try {
                            locator.orchestrator.processPendingQueue(
                                isManualTrigger = false,
                                waitIfAlreadyRunning = true
                            )
                        } finally {
                            workerProgressJob.cancel()
                            // Refresh penutup paksa: transisi kosong bisa
                            // terlewat collector yang baru dibatalkan.
                            if (locator.orchestrator.activeTransfersMapFlow.value.isEmpty()) {
                                runCatching {
                                    locator.orchestrator.refreshAndroidTransferProgressNotification(forceUpdate = true)
                                }
                            }
                        }
                        locator.engineScope.launch(Dispatchers.IO) {
                            runCatching { locator.logger.flushPendingLogsToTelegram() }
                        }
                    }
                    drainPass++
                } while (
                    drainPass < MAX_DIRTY_DRAIN_ITERATIONS &&
                    (dirtyQueueRerunFlag.get() || dirtyMediaEventFlag.get() || pendingDirtyMediaUris.isNotEmpty() || pendingDirtySafTreeUris.isNotEmpty())
                )

                if (locator.mediaScanner.pendingWriteUris.isNotEmpty() ||
                    locator.preferences.getPersistedPendingMediaUris().isNotEmpty()
                ) {
                    schedulePendingWriteFollowUpWork(
                        context = appCtx,
                        attempt = 0,
                        triggerSource = "PENDING_RECOVERY_IS_PENDING"
                    )
                }
                scheduleDelayedRetryRecoveryIfNeeded(
                    context = appCtx,
                    fromWorkerWorkId = workId,
                    triggerSource = "PENDING_RECOVERY_RETRY_WAIT"
                )

                val remainingPending = locator.dao.getPendingItemsForWorker().size
                val totalRecoveredInPass = recoveredInterrupted + healedStaleRetryable
                if (isRecoveryTrigger && isInBackgroundOrTest &&
                    (totalRecoveredInPass > 0 || remainingPending > 0 || totalScannedInPass > 0)
                ) {
                    NotificationLanguageSync.sync(appCtx)
                    val recoveryMsg = when {
                        totalRecoveredInPass > 0 ->
                            tr("Memulihkan $totalRecoveredInPass proses backup terputus ($remainingPending antrean aktif).", "Recovered $totalRecoveredInPass interrupted backup processes ($remainingPending active in queue).")
                        remainingPending > 0 ->
                            tr("Melanjutkan $remainingPending file dalam antrean backup otomatis.", "Resuming $remainingPending files in the automatic backup queue.")
                        else ->
                            tr("Menemukan & memproses $totalScannedInPass file baru saat pemulihan latar belakang.", "Found and processed $totalScannedInPass new files during background recovery.")
                    }
                    BackupForegroundService.postTransientAutoRecoveryNotification(
                        context = appCtx,
                        triggerSource = triggerSource,
                        title = tr("Auto-Recovery Aktif • Aplikasi Tetap Hidup", "Auto-Recovery Active • App Still Running"),
                        content = recoveryMsg,
                        recoveredCount = totalRecoveredInPass,
                        pendingCount = remainingPending,
                        bypassCooldown = totalRecoveredInPass > 0 || totalScannedInPass > 0,
                        timeoutMs = 60_000L
                    )
                }

                val durationMs = (SystemClock.elapsedRealtime() - startMs).coerceAtLeast(0L)
                SystemDiagnosticTracker.recordSchedulerEvent(
                    context = appCtx,
                    eventType = "SCHEDULER_FINISHED",
                    uniqueWorkName = WORK_PENDING_RECOVERY,
                    workId = workId,
                    schedulerType = "WORK_MANAGER",
                    triggerSource = triggerSource,
                    workState = "SUCCEEDED",
                    runAttemptCount = runAttemptCount,
                    durationMs = durationMs,
                    resultStatus = "SUCCESS",
                    constraintsSummary = "network=${settings.networkPolicy.name}(allowed=$lastNetAllowed)"
                )
                Result.success()
            } catch (t: Throwable) {
                val durationMs = (SystemClock.elapsedRealtime() - startMs).coerceAtLeast(0L)
                val isCancelled = t is CancellationException
                if (isCancelled) {
                    wasCancelled = true
                }
                val isTransientError = isTransientWorkerError(t)
                val canRetryNow = !isCancelled && isTransientError && runAttemptCount < MAX_TRANSIENT_RETRY_ATTEMPTS
                willReturnRetry = canRetryNow
                val exhaustedTransient = !isCancelled && isTransientError && runAttemptCount >= MAX_TRANSIENT_RETRY_ATTEMPTS
                shouldRecoverWithCooldown = isCancelled || exhaustedTransient
                val outcomeLabel = when {
                    isCancelled -> "CANCELLED"
                    canRetryNow -> "RETRY"
                    exhaustedTransient -> "COOLDOWN_RECOVERY"
                    else -> "FAILURE"
                }
                withContext(NonCancellable) {
                    runCatching { locator.orchestrator.recoverInterruptedJobsIfNeeded() }
                }
                SystemDiagnosticTracker.record(
                    appCtx,
                    eventType = "WORK_FAILED",
                    componentName = "BackupSyncWorker",
                    status = outcomeLabel,
                    details = t.message ?: "Kegagalan BackupSyncWorker",
                    exceptionClass = t.javaClass.simpleName
                )
                SystemDiagnosticTracker.recordSchedulerEvent(
                    context = appCtx,
                    eventType = "SCHEDULER_FAILED",
                    uniqueWorkName = WORK_PENDING_RECOVERY,
                    workId = workId,
                    schedulerType = "WORK_MANAGER",
                    triggerSource = triggerSource,
                    workState = when {
                        canRetryNow -> "ENQUEUED_RETRY"
                        shouldRecoverWithCooldown -> "ENQUEUED_COOLDOWN_RECOVERY"
                        else -> "FAILED_PERMANENT"
                    },
                    runAttemptCount = runAttemptCount,
                    durationMs = durationMs,
                    resultStatus = outcomeLabel,
                    errorClass = t.javaClass.simpleName,
                    errorReason = t.message ?: "BackupSyncWorker error",
                    constraintsSummary = "network=${settings.networkPolicy.name}"
                )
                SystemDiagnosticTracker.recordMemorySnapshot(
                    context = appCtx,
                    stage = "BACKGROUND_WORK_FAILED_SYNC_WORKER",
                    componentName = "BackupSyncWorker"
                )
                when {
                    canRetryNow -> Result.retry()
                    shouldRecoverWithCooldown -> Result.success()
                    else -> Result.failure()
                }
            } finally {
                withContext(NonCancellable) {
                    activeWorkerNames.remove(WORK_PENDING_RECOVERY)
                    val remWorkers = BackupForegroundService.activeServiceWorkersCounter.decrementAndGet().coerceAtLeast(0)
                    val noActiveTransfers = !locator.isOrchestratorInitialized || !locator.orchestrator.hasActiveTransfersOrDownloads()
                    if (noActiveTransfers) {
                        if (BackupForegroundService.isServiceCurrentlyForeground &&
                            BackupForegroundService.shouldKeepStandbyServiceAlive(appCtx)
                        ) {
                            BackupForegroundService.enterStandbyMonitoringMode(appCtx, forceUpdate = true)
                        } else if (!BackupForegroundService.isServiceCurrentlyForeground) {
                            BackupForegroundService.cancelStandbyNotificationIfStandbyOff(appCtx)
                        }
                    }
                    SystemDiagnosticTracker.recordActiveConcurrency(
                        context = appCtx,
                        activeWorkers = remWorkers,
                        activeCoroutines = if (locator.isOrchestratorInitialized) locator.orchestrator.currentActiveCoroutinesCount() else 0,
                        componentName = "BackupSyncWorker"
                    )
                    if (!willReturnRetry) {
                        if (shouldRecoverWithCooldown || wasCancelled) {
                            scheduleCooldownPendingRecoveryIfNeeded(
                                context = appCtx,
                                fromWorkerWorkId = workId,
                                delayMs = if (wasCancelled) 30_000L else 120_000L,
                                triggerSource = if (wasCancelled) "BACKUP_SYNC_CANCEL_RECOVERY" else "BACKUP_SYNC_EXHAUSTED_COOLDOWN"
                            )
                        }
                        scheduleDelayedRetryRecoveryIfNeeded(
                            context = appCtx,
                            fromWorkerWorkId = workId,
                            triggerSource = "BACKUP_SYNC_RETRY_WAIT"
                        )
                    }
                    BackupForegroundService.releaseWakeLockQuietly(wakeLock)
                }
            }
        }

        /**
         * Mengembalikan kebijakan pendaftaran untuk `WORK_MEDIA_EVENT`:
         * - `KEEP` saat dipanggil untuk memastikan trigger aktif (mencegah pembatalan worker yang sedang berjalan/menunggu).
         * - `APPEND_OR_REPLACE` hanya saat re-arm tepat setelah `MediaContentTriggerWorker` selesai mengeksekusi trigger.
         */
        fun resolveMediaTriggerWorkPolicy(rearmAfterTriggerCompletion: Boolean): ExistingWorkPolicy {
            return if (rearmAfterTriggerCompletion) {
                ExistingWorkPolicy.APPEND_OR_REPLACE
            } else {
                ExistingWorkPolicy.KEEP
            }
        }

        /**
         * Mengembalikan kebijakan pendaftaran untuk `WORK_PENDING_RECOVERY` (`UNIQUE_IMMEDIATE_WORK`):
         * Selalu `KEEP` agar pekerjaan upload yang sedang aktif tidak pernah membatalkan dirinya sendiri.
         */
        fun resolveImmediateQueueWorkPolicy(): ExistingWorkPolicy = ExistingWorkPolicy.KEEP

        fun resolveSafReconciliationWorkPolicy(): ExistingWorkPolicy = ExistingWorkPolicy.KEEP

        fun resolveRequiredNetworkType(policyMode: NetworkPolicyMode): NetworkType {
            return resolveNetworkTypeForPolicy(policyMode)
        }

        fun resolveNetworkTypeForPolicy(policyMode: NetworkPolicyMode): NetworkType {
            // Constraint WorkManager berbasis metered, kebijakan aplikasi
            // berbasis transport (Wi-Fi/seluler) — keduanya tidak sama:
            // hotspot Wi-Fi bisa metered, seluler bisa unmetered. Pakai
            // CONNECTED dan biarkan kebijakan in-app yang memutuskan.
            return NetworkType.CONNECTED
        }

        /**
         * Memastikan seluruh jadwal persisten WorkManager (`WORK_PERIODIC_RECONCILIATION` 30 menit &
         * `WORK_MEDIA_EVENT` ContentUriTrigger) terdaftar secara idempoten tanpa mereset timer periodik
         * atau membatalkan worker yang sedang aktif.
         */
        fun ensurePersistentSchedulesRegistered(
            context: Context,
            autoBackupEnabled: Boolean = true,
            policyMode: NetworkPolicyMode = NetworkPolicyMode.WIFI_AND_CELLULAR,
            forceUpdate: Boolean = false,
            triggerSource: String = "SYSTEM_INIT"
        ) {
            scheduleOrUpdatePeriodicWork(
                context = context,
                autoBackupEnabled = autoBackupEnabled,
                policyMode = policyMode,
                forceUpdate = forceUpdate,
                triggerSource = triggerSource
            )
        }

        fun scheduleOrUpdatePeriodicWork(
            context: Context,
            autoBackupEnabled: Boolean,
            policyMode: NetworkPolicyMode,
            forceUpdate: Boolean = false,
            triggerSource: String = "scheduleOrUpdatePeriodicWork"
        ) {
            // Lewati pendaftaran ulang yang sama dalam 45 detik, kecuali
            // pemicu kritis (boot/watchdog/repair/pengaturan) atau forceUpdate.
            val ensureSignature = "$autoBackupEnabled|${policyMode.name}"
            val criticalSource = listOf(
                "BOOT", "WATCHDOG", "REPAIR", "SETTING", "TOGGLE", "USER", "MANUAL"
            ).any { triggerSource.contains(it, ignoreCase = true) }
            val nowEnsureMs = System.currentTimeMillis()
            if (autoBackupEnabled && !forceUpdate && !criticalSource &&
                !Build.FINGERPRINT.equals("robolectric", ignoreCase = true) &&
                lastScheduleEnsureSignature == ensureSignature &&
                nowEnsureMs - lastScheduleEnsureAtMs < 10 * 60_000L
            ) {
                return
            }
            lastScheduleEnsureSignature = ensureSignature
            lastScheduleEnsureAtMs = nowEnsureMs
            if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper() &&
                !Build.FINGERPRINT.equals("robolectric", ignoreCase = true)
            ) {
                val appCtx = context.applicationContext
                ServiceLocator.getInstance(appCtx).engineScope.launch(Dispatchers.IO) {
                    scheduleOrUpdatePeriodicWork(
                        context = appCtx,
                        autoBackupEnabled = autoBackupEnabled,
                        policyMode = policyMode,
                        forceUpdate = forceUpdate,
                        triggerSource = triggerSource
                    )
                }
                return
            }
            runCatching {
                val appCtx = context.applicationContext
                val workManager = getWorkManagerSafe(appCtx)
                MediaTriggerJobService.cancelAllLegacySystemJobs(appCtx)
                BootRecoveryReceiver.cancelKeepAliveAlarm(appCtx)

                if (!autoBackupEnabled) {
                    lastRegisteredPeriodicConfigSignature = null
                    BootRecoveryReceiver.cancelWatchdogAlarm(appCtx)
                    MediaTriggerJobService.cancelNativeRecoveryJobs(appCtx)
                    workManager.cancelUniqueWork(WORK_PERIODIC_RECONCILIATION)
                    workManager.cancelUniqueWork(WORK_PENDING_RECOVERY)
                    workManager.cancelUniqueWork(WORK_MEDIA_EVENT)
                    workManager.cancelUniqueWork(WORK_MEDIA_IMMEDIATE_SCAN)
                    workManager.cancelUniqueWork(WORK_SAF_RECONCILIATION)
                    workManager.cancelUniqueWork(WORK_CHARGING_TRIGGER)
                    BackupForegroundService.stopQueueTransferService(appCtx)

                    SystemDiagnosticTracker.record(
                        appCtx,
                        eventType = "WORK_CANCELLED",
                        componentName = "WorkManager",
                        status = "CANCELLED",
                        details = "Semua pekerjaan WorkManager dibatalkan karena Auto Backup OFF"
                    )
                    SystemDiagnosticTracker.recordSchedulerEvent(
                        context = appCtx,
                        eventType = "SCHEDULER_CANCELLED",
                        uniqueWorkName = "ALL_UNIQUE_WORKS",
                        workId = "ALL",
                        schedulerType = "WORK_MANAGER",
                        triggerSource = triggerSource,
                        workState = "CANCELLED",
                        resultStatus = "CANCELLED",
                        constraintsSummary = "autoBackupEnabled=false"
                    )
                    return@runCatching
                }

                val snap = ServiceLocator.getInstance(appCtx).preferences.getOrHydrateCachedSnapshot()
                // Periodic Reconciliation TIDAK menggunakan network constraint agar pemindaian lokal tetap jalan saat offline
                val periodicConstraints = Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.NOT_REQUIRED)
                    .setRequiresBatteryNotLow(snap.pauseOnLowBattery)
                    .setRequiresCharging(snap.requireCharging)
                    .build()

                val configSignature = "interval=${PERIODIC_RECONCILIATION_INTERVAL_MINUTES}m|batt=${snap.pauseOnLowBattery}|chg=${snap.requireCharging}"
                val existingInfos = runCatching {
                    workManager.getWorkInfosForUniqueWork(WORK_PERIODIC_RECONCILIATION).get()
                }.getOrDefault(emptyList())
                val activePeriodicInfo = existingInfos.firstOrNull {
                    it.state == androidx.work.WorkInfo.State.ENQUEUED ||
                        it.state == androidx.work.WorkInfo.State.RUNNING ||
                        it.state == androidx.work.WorkInfo.State.BLOCKED
                }

                val periodicRequest = PeriodicWorkRequestBuilder<PeriodicReconciliationWorker>(
                    PERIODIC_RECONCILIATION_INTERVAL_MINUTES,
                    TimeUnit.MINUTES,
                    PERIODIC_RECONCILIATION_FLEX_MINUTES,
                    TimeUnit.MINUTES
                )
                    .setConstraints(periodicConstraints)
                    .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                    .addTag(WORK_PERIODIC_RECONCILIATION)
                    .build()

                if (activePeriodicInfo != null && !forceUpdate &&
                    (lastRegisteredPeriodicConfigSignature == null || lastRegisteredPeriodicConfigSignature == configSignature)
                ) {
                    lastRegisteredPeriodicConfigSignature = configSignature
                    SystemDiagnosticTracker.recordSchedulerEvent(
                        context = appCtx,
                        eventType = "SCHEDULER_DUPLICATE_PREVENTED",
                        uniqueWorkName = WORK_PERIODIC_RECONCILIATION,
                        workId = activePeriodicInfo.id.toString(),
                        schedulerType = "WORK_MANAGER",
                        triggerSource = triggerSource,
                        workState = activePeriodicInfo.state.name,
                        runAttemptCount = activePeriodicInfo.runAttemptCount,
                        resultStatus = "SKIPPED_ALREADY_ACTIVE_KEEP",
                        constraintsSummary = configSignature
                    )
                } else {
                    val isUpdate = activePeriodicInfo != null &&
                        (forceUpdate || (lastRegisteredPeriodicConfigSignature != null && lastRegisteredPeriodicConfigSignature != configSignature))
                    val periodicPolicy = if (isUpdate) {
                        ExistingPeriodicWorkPolicy.UPDATE
                    } else {
                        ExistingPeriodicWorkPolicy.KEEP
                    }

                    workManager.enqueueUniquePeriodicWork(
                        WORK_PERIODIC_RECONCILIATION,
                        periodicPolicy,
                        periodicRequest
                    )
                    lastRegisteredPeriodicConfigSignature = configSignature

                    runCatching {
                        SystemDiagnosticTracker.record(
                            appCtx,
                            eventType = "WORK_SCHEDULED",
                            componentName = "WorkManager",
                            status = if (isUpdate) "UPDATED" else "SCHEDULED",
                            details = "WORK_PERIODIC_RECONCILIATION dijadwalkan setiap $PERIODIC_RECONCILIATION_INTERVAL_MINUTES menit (policy=$periodicPolicy)"
                        )
                        SystemDiagnosticTracker.recordSchedulerEvent(
                            context = appCtx,
                            eventType = if (isUpdate) "SCHEDULER_UPDATED" else "SCHEDULER_REGISTERED",
                            uniqueWorkName = WORK_PERIODIC_RECONCILIATION,
                            workId = (activePeriodicInfo?.id ?: periodicRequest.id).toString(),
                            schedulerType = "WORK_MANAGER",
                            triggerSource = triggerSource,
                            workState = activePeriodicInfo?.state?.name ?: "ENQUEUED",
                            runAttemptCount = activePeriodicInfo?.runAttemptCount ?: 0,
                            resultStatus = if (isUpdate) "UPDATED" else "REGISTERED",
                            constraintsSummary = configSignature
                        )
                    }
                }

                scheduleMediaContentTriggerWork(
                    context = appCtx,
                    autoBackupEnabled = true,
                    policyMode = policyMode,
                    rearmAfterTriggerCompletion = false,
                    triggerSource = triggerSource
                )

                // Jalur pemulihan independen dari proses aplikasi: alarm watchdog
                // membangunkan BootRecoveryReceiver secara berkala untuk mendaftarkan
                // ulang jadwal + pemantau media bila proses dibunuh OS.
                if (!BootRecoveryReceiver.hasActiveWatchdogAlarm(appCtx)) {
                    BootRecoveryReceiver.scheduleWatchdogAlarm(appCtx)
                }
                MediaTriggerJobService.scheduleNativeRecoveryJobs(appCtx, autoBackupEnabled = true)
                scheduleChargingTriggerWork(appCtx)

                // Perbaikan satu kali untuk instalasi yang job JobScheduler-nya sudah
                // terlanjur dibatalkan versi lama (tabrakan ID legacy vs WorkManager):
                // database WorkManager masih ENQUEUED sehingga KEEP tidak mendaftarkan
                // ulang. Paksa UPDATE periodik + REPLACE trigger satu kali saja.
                val repairPrefs = appCtx.getSharedPreferences(
                    "backup_worker_deep_sweep_prefs",
                    Context.MODE_PRIVATE
                )
                // Repair di-version-kan per versionCode: tiap rilis memaksa
                // UPDATE periodik + REPLACE trigger sekali, karena job OS bisa
                // hilang diam-diam sementara DB WorkManager bilang ENQUEUED.
                val versionCode = runCatching {
                    @Suppress("DEPRECATION")
                    appCtx.packageManager.getPackageInfo(appCtx.packageName, 0).versionCode
                }.getOrDefault(145)
                val repairKey = "bg_schedule_repair_done_v$versionCode"
                if (!repairPrefs.getBoolean(repairKey, false)) {
                    workManager.enqueueUniquePeriodicWork(
                        WORK_PERIODIC_RECONCILIATION,
                        ExistingPeriodicWorkPolicy.UPDATE,
                        periodicRequest
                    )
                    scheduleMediaContentTriggerWork(
                        context = appCtx,
                        autoBackupEnabled = true,
                        policyMode = policyMode,
                        rearmAfterTriggerCompletion = false,
                        forceReplace = true,
                        triggerSource = "BG_SCHEDULE_REPAIR"
                    )
                    repairPrefs.edit().putBoolean(repairKey, true).apply()
                    SystemDiagnosticTracker.record(
                        appCtx,
                        eventType = "WORK_SCHEDULED",
                        componentName = "WorkManager",
                        status = "REPAIRED",
                        details = "BG_SCHEDULE_REPAIR: periodik UPDATE + media trigger REPLACE satu kali untuk memulihkan job yang mungkin terhapus tabrakan ID legacy"
                    )
                }
            }.onFailure { err ->
                runCatching {
                    SystemDiagnosticTracker.record(
                        context,
                        eventType = "WORK_FAILED",
                        componentName = "WorkManager",
                        status = "FAILED",
                        details = err.message ?: "Gagal menjadwalkan pekerjaan periodik",
                        exceptionClass = err.javaClass.simpleName
                    )
                    SystemDiagnosticTracker.recordSchedulerEvent(
                        context = context,
                        eventType = "SCHEDULER_FAILED",
                        uniqueWorkName = WORK_PERIODIC_RECONCILIATION,
                        schedulerType = "WORK_MANAGER",
                        triggerSource = triggerSource,
                        workState = "FAILED",
                        resultStatus = "REGISTRATION_FAILED",
                        errorClass = err.javaClass.simpleName,
                        errorReason = err.message
                    )
                }
            }
        }

        /**
         * Mendaftarkan ContentUriTrigger tingkat sistem operasi Android (WorkManager) menggunakan
         * `MediaContentTriggerWorker` (`WORK_MEDIA_EVENT`) dan `ExistingWorkPolicy.KEEP`
         * agar tidak pernah membatalkan worker yang sedang aktif.
         */
        fun scheduleMediaContentTriggerWork(
            context: Context,
            autoBackupEnabled: Boolean = true,
            policyMode: NetworkPolicyMode = NetworkPolicyMode.WIFI_AND_CELLULAR,
            rearmAfterTriggerCompletion: Boolean = false,
            triggerSource: String = "scheduleMediaContentTriggerWork",
            currentWorkId: String? = null,
            forceReplace: Boolean = false
        ) {
            if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper() &&
                !Build.FINGERPRINT.equals("robolectric", ignoreCase = true)
            ) {
                val appCtx = context.applicationContext
                ServiceLocator.getInstance(appCtx).engineScope.launch(Dispatchers.IO) {
                    scheduleMediaContentTriggerWork(
                        context = appCtx,
                        autoBackupEnabled = autoBackupEnabled,
                        policyMode = policyMode,
                        rearmAfterTriggerCompletion = rearmAfterTriggerCompletion,
                        triggerSource = triggerSource,
                        currentWorkId = currentWorkId,
                        forceReplace = forceReplace
                    )
                }
                return
            }
            runCatching {
                val appCtx = context.applicationContext
                val workManager = getWorkManagerSafe(appCtx)
                if (!autoBackupEnabled) {
                    workManager.cancelUniqueWork(WORK_MEDIA_EVENT)
                    SystemDiagnosticTracker.record(
                        appCtx,
                        eventType = "WORK_CANCELLED",
                        componentName = "WorkManager",
                        status = "CANCELLED",
                        details = "WORK_MEDIA_EVENT dibatalkan"
                    )
                    SystemDiagnosticTracker.recordSchedulerEvent(
                        context = appCtx,
                        eventType = "SCHEDULER_CANCELLED",
                        uniqueWorkName = WORK_MEDIA_EVENT,
                        schedulerType = "WORK_MANAGER",
                        triggerSource = triggerSource,
                        workState = "CANCELLED",
                        resultStatus = "CANCELLED"
                    )
                    return@runCatching
                }

                val existingInfos = runCatching {
                    workManager.getWorkInfosForUniqueWork(WORK_MEDIA_EVENT).get()
                }.getOrDefault(emptyList())
                val alreadyEnqueuedOther = existingInfos.firstOrNull {
                    it.state == androidx.work.WorkInfo.State.ENQUEUED &&
                        (currentWorkId == null || it.id.toString() != currentWorkId)
                }
                val runningOther = existingInfos.firstOrNull {
                    it.state == androidx.work.WorkInfo.State.RUNNING &&
                        (currentWorkId == null || it.id.toString() != currentWorkId)
                }
                val hasAnyLiveOrRunning = existingInfos.any {
                    it.state == androidx.work.WorkInfo.State.ENQUEUED ||
                        it.state == androidx.work.WorkInfo.State.RUNNING
                }
                val activeInfo = alreadyEnqueuedOther ?: runningOther ?: existingInfos.firstOrNull {
                    hasAnyLiveOrRunning && it.state == androidx.work.WorkInfo.State.BLOCKED
                }

                if ((!forceReplace && !rearmAfterTriggerCompletion && activeInfo != null) ||
                    (rearmAfterTriggerCompletion && alreadyEnqueuedOther != null)
                ) {
                    val skippedInfo = alreadyEnqueuedOther ?: activeInfo!!
                    SystemDiagnosticTracker.recordSchedulerEvent(
                        context = appCtx,
                        eventType = "SCHEDULER_DUPLICATE_PREVENTED",
                        uniqueWorkName = WORK_MEDIA_EVENT,
                        workId = skippedInfo.id.toString(),
                        schedulerType = "WORK_MANAGER",
                        triggerSource = triggerSource,
                        workState = skippedInfo.state.name,
                        runAttemptCount = skippedInfo.runAttemptCount,
                        resultStatus = "SKIPPED_ALREADY_ACTIVE_KEEP",
                        constraintsSummary = "contentUriTrigger=MediaStore,network=NOT_REQUIRED"
                    )
                    return@runCatching
                }

                val constraintBuilder = Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.NOT_REQUIRED)
                    .addContentUriTrigger(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, true)
                    .addContentUriTrigger(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, true)
                    .addContentUriTrigger(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, true)
                    .addContentUriTrigger(MediaStore.Files.getContentUri("external"), true)
                    .setTriggerContentUpdateDelay(1, TimeUnit.SECONDS)
                    .setTriggerContentMaxDelay(3, TimeUnit.SECONDS)

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    constraintBuilder.addContentUriTrigger(
                        MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                        true
                    )
                }

                val triggerRequest = OneTimeWorkRequestBuilder<MediaContentTriggerWorker>()
                    .setConstraints(constraintBuilder.build())
                    .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
                    .addTag(WORK_MEDIA_EVENT)
                    .build()

                val hasRunningSelf = existingInfos.any {
                    it.state == androidx.work.WorkInfo.State.RUNNING &&
                        (currentWorkId == null || it.id.toString() == currentWorkId)
                }
                val hasOrphanBlocked = !hasAnyLiveOrRunning && existingInfos.any {
                    it.state == androidx.work.WorkInfo.State.BLOCKED
                }
                val policy = when {
                    forceReplace -> ExistingWorkPolicy.REPLACE
                    rearmAfterTriggerCompletion && hasRunningSelf -> ExistingWorkPolicy.APPEND_OR_REPLACE
                    rearmAfterTriggerCompletion -> ExistingWorkPolicy.REPLACE
                    hasOrphanBlocked -> ExistingWorkPolicy.REPLACE
                    else -> resolveMediaTriggerWorkPolicy(false)
                }
                workManager.enqueueUniqueWork(
                    WORK_MEDIA_EVENT,
                    policy,
                    triggerRequest
                )

                runCatching {
                    SystemDiagnosticTracker.record(
                        appCtx,
                        eventType = "WORK_SCHEDULED",
                        componentName = "WorkManager",
                        status = "SCHEDULED",
                        details = "WORK_MEDIA_EVENT dijadwalkan (policy=$policy, rearm=$rearmAfterTriggerCompletion)"
                    )
                    SystemDiagnosticTracker.recordSchedulerEvent(
                        context = appCtx,
                        eventType = if (rearmAfterTriggerCompletion) "SCHEDULER_UPDATED" else "SCHEDULER_REGISTERED",
                        uniqueWorkName = WORK_MEDIA_EVENT,
                        workId = triggerRequest.id.toString(),
                        schedulerType = "WORK_MANAGER",
                        triggerSource = triggerSource,
                        workState = "ENQUEUED",
                        existingWorkPolicy = policy.name,
                        resultStatus = if (rearmAfterTriggerCompletion) "REARMED" else "REGISTERED",
                        constraintsSummary = "contentUriTrigger=MediaStore,network=NOT_REQUIRED,policy=$policy"
                    )
                }
            }.onFailure { err ->
                runCatching {
                    SystemDiagnosticTracker.record(
                        context,
                        eventType = "WORK_FAILED",
                        componentName = "WorkManager",
                        status = "FAILED",
                        details = err.message ?: "Gagal menjadwalkan trigger work",
                        exceptionClass = err.javaClass.simpleName
                    )
                    SystemDiagnosticTracker.recordSchedulerEvent(
                        context = context,
                        eventType = "SCHEDULER_FAILED",
                        uniqueWorkName = WORK_MEDIA_EVENT,
                        schedulerType = "WORK_MANAGER",
                        triggerSource = triggerSource,
                        workState = "FAILED",
                        resultStatus = "REGISTRATION_FAILED",
                        errorClass = err.javaClass.simpleName,
                        errorReason = err.message
                    )
                }
            }
        }

        /**
         * Menjadwalkan pemindaian MediaStore one-time (`WORK_MEDIA_IMMEDIATE_SCAN`) dengan kebijakan `KEEP`
         * serta menandai dirty-state agar tidak bertabrakan dengan listener persisten `WORK_MEDIA_EVENT`.
         */
        /**
         * Pasang pendamping WorkManager pemicu charging (idempoten KEEP).
         * Constraint charging membuat sistem menjalankannya saat charger
         * terpasang walau proses mati, apa pun toggle requireCharging.
         */
        fun scheduleChargingTriggerWork(
            context: Context,
            initialDelayMs: Long = 0L,
            appendOrReplace: Boolean = false
        ) {
            runCatching {
                val appCtx = context.applicationContext
                val snap = ServiceLocator.getInstance(appCtx).preferences
                    .getOrHydrateCachedSnapshot()
                if (!snap.autoBackupEnabled) return@runCatching
                val builder = OneTimeWorkRequestBuilder<ChargingTriggerWorker>()
                    .setConstraints(
                        Constraints.Builder().setRequiresCharging(true).build()
                    )
                    .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                    .addTag(WORK_CHARGING_TRIGGER)
                if (initialDelayMs > 0L) {
                    builder.setInitialDelay(initialDelayMs, TimeUnit.MILLISECONDS)
                }
                getWorkManagerSafe(appCtx).enqueueUniqueWork(
                    WORK_CHARGING_TRIGGER,
                    if (appendOrReplace) {
                        ExistingWorkPolicy.APPEND_OR_REPLACE
                    } else {
                        ExistingWorkPolicy.KEEP
                    },
                    builder.build()
                )
            }
        }

        /**
         * Satu pintu semua pemicu bangun beta.13 (charger, layar menyala,
         * buka kunci, jaringan tersedia, WM charging): enqueue scan media
         * + SAF + antrean pending, didedup gerbang bersama agar pemicu
         * yang datang berdekatan tidak mengulang scan berat yang sama.
         * Antrean pending selalu di-enqueue walau scan terdedup.
         */
        fun enqueueTriggerScanAndQueue(context: Context, triggerSource: String) {
            // Beta.16 pengaman utas utama: pemicu dapat datang dari
            // NotificationListener/dynamic receiver di main thread, padahal
            // isinya membaca prefs, mengklaim gerbang persisten, menulis log,
            // dan IPC WorkManager. Lempar ke IO; jangan blokir UI/listener.
            if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper() &&
                !Build.FINGERPRINT.equals("robolectric", ignoreCase = true)
            ) {
                val appCtx = context.applicationContext
                ServiceLocator.getInstance(appCtx).engineScope.launch(Dispatchers.IO) {
                    enqueueTriggerScanAndQueue(appCtx, triggerSource)
                }
                return
            }
            runCatching {
                val appCtx = context.applicationContext
                val locator = ServiceLocator.getInstance(appCtx)
                val snap = locator.preferences.getOrHydrateCachedSnapshot()
                if (!snap.autoBackupEnabled) return@runCatching
                val claimed = locator.preferences.tryClaimBackgroundScan(TRIGGER_SCAN_GATE_MS)
                BackgroundEventLog.appendAsync(
                    appCtx, "TRIGGER_WAKE", "BackupSyncWorker",
                    if (claimed) "SCAN_ENQUEUED" else "DEDUPED",
                    "source=$triggerSource"
                )
                if (claimed) {
                    enqueueMediaEventScan(appCtx, emptyList(), "TRIGGER:$triggerSource")
                    enqueueSafReconciliation(appCtx, null, "TRIGGER:$triggerSource")
                }
                enqueuePendingRecoveryWork(
                    appCtx,
                    policyMode = snap.networkPolicy,
                    triggerSource = "TRIGGER:$triggerSource"
                )
            }
        }

        fun enqueueMediaEventScan(
            context: Context,
            changedUris: Collection<android.net.Uri> = emptyList(),
            triggerSource: String = "MEDIA_EVENT"
        ) {
            if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper() &&
                !Build.FINGERPRINT.equals("robolectric", ignoreCase = true)
            ) {
                val appCtx = context.applicationContext
                markMediaEventDirty(appCtx, changedUris, triggerSource)
                ServiceLocator.getInstance(appCtx).engineScope.launch(Dispatchers.IO) {
                    enqueueMediaEventScan(appCtx, changedUris, triggerSource)
                }
                return
            }
            runCatching {
                val appCtx = context.applicationContext
                val snap = ServiceLocator.getInstance(appCtx).preferences.getOrHydrateCachedSnapshot()
                if (!snap.autoBackupEnabled) return@runCatching
                markMediaEventDirty(appCtx, changedUris, triggerSource)
                val wm = getWorkManagerSafe(appCtx)
                val existing = runCatching { wm.getWorkInfosForUniqueWork(WORK_MEDIA_IMMEDIATE_SCAN).get() }.getOrDefault(emptyList())
                val runningNowInfo = existing.firstOrNull {
                    it.state == androidx.work.WorkInfo.State.RUNNING
                }
                val immediateEnqueuedInfo = existing.firstOrNull {
                    it.state == androidx.work.WorkInfo.State.ENQUEUED &&
                        TAG_IS_PENDING_FOLLOWUP_DELAYED !in it.tags
                }
                val delayedFollowUpOnly = existing.any {
                    it.state == androidx.work.WorkInfo.State.ENQUEUED &&
                        TAG_IS_PENDING_FOLLOWUP_DELAYED in it.tags
                }
                val coalesceTarget = runningNowInfo ?: immediateEnqueuedInfo
                if (coalesceTarget != null || isWorkerCurrentlyActiveInMemory(WORK_MEDIA_IMMEDIATE_SCAN)) {
                    SystemDiagnosticTracker.recordSchedulerEvent(
                        context = appCtx,
                        eventType = "SCHEDULER_DUPLICATE_PREVENTED",
                        uniqueWorkName = WORK_MEDIA_IMMEDIATE_SCAN,
                        workId = coalesceTarget?.id?.toString() ?: "ACTIVE_IN_MEMORY",
                        schedulerType = "WORK_MANAGER",
                        triggerSource = triggerSource,
                        workState = coalesceTarget?.state?.name ?: "RUNNING",
                        resultStatus = "COALESCED_INTO_IMMEDIATE_WORKER_VIA_DIRTY_FLAG",
                        constraintsSummary = "policy=KEEP,dirtyFlag=true"
                    )
                    return@runCatching
                }

                val data = androidx.work.Data.Builder()
                    .putString(KEY_TRIGGER_SOURCE, triggerSource)
                    .putStringArray(KEY_CHANGED_URIS, changedUris.map { it.toString() }.toTypedArray())
                    .build()

                val request = OneTimeWorkRequestBuilder<MediaContentTriggerWorker>()
                    .setInputData(data)
                    .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.NOT_REQUIRED).build())
                    .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
                    .addTag(WORK_MEDIA_IMMEDIATE_SCAN)
                    .build()

                val effectivePolicy = if (delayedFollowUpOnly) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP
                wm.enqueueUniqueWork(WORK_MEDIA_IMMEDIATE_SCAN, effectivePolicy, request)
                SystemDiagnosticTracker.recordSchedulerEvent(
                    context = appCtx,
                    eventType = "SCHEDULER_REGISTERED",
                    uniqueWorkName = WORK_MEDIA_IMMEDIATE_SCAN,
                    workId = request.id.toString(),
                    schedulerType = "WORK_MANAGER",
                    triggerSource = triggerSource,
                    workState = "ENQUEUED",
                    existingWorkPolicy = effectivePolicy.name,
                    resultStatus = if (delayedFollowUpOnly) "REPLACED_DELAYED_FOLLOWUP" else "ENQUEUED",
                    constraintsSummary = "network=NOT_REQUIRED,expedited=false,policy=$effectivePolicy"
                )
            }
        }

        /**
         * Menjadwalkan pengecekan ulang terbatas via WorkManager untuk file `IS_PENDING = 1`
         * agar tidak tertahan apabila proses aplikasi berhenti sebelum penulisan kamera/unduhan selesai.
         * Maksimal 3 kali (`6s -> 18s -> 45s`) tanpa loop permanen.
         */
        fun schedulePendingWriteFollowUpWork(
            context: Context,
            attempt: Int = 0,
            triggerSource: String = "IS_PENDING_FOLLOWUP"
        ) {
            if (attempt < 0 || attempt >= MAX_PENDING_WRITE_FOLLOWUP_ATTEMPTS) return
            if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper() &&
                !Build.FINGERPRINT.equals("robolectric", ignoreCase = true)
            ) {
                val appCtx = context.applicationContext
                ServiceLocator.getInstance(appCtx).engineScope.launch(Dispatchers.IO) {
                    schedulePendingWriteFollowUpWork(appCtx, attempt, triggerSource)
                }
                return
            }
            runCatching {
                val appCtx = context.applicationContext
                val locator = ServiceLocator.getInstance(appCtx)
                val snap = locator.preferences.getOrHydrateCachedSnapshot()
                if (!snap.autoBackupEnabled) return@runCatching

                val delayMs = when (attempt) {
                    0 -> 5_000L
                    1 -> 15_000L
                    2 -> 45_000L
                    else -> 120_000L
                }
                // Cap global rantai follow-up: maks 4 jadwal per 10 menit.
                val nowCapMs = System.currentTimeMillis()
                synchronized(pendingFollowUpCapLock) {
                    if (nowCapMs - pendingFollowUpWindowStartMs > 10 * 60_000L) {
                        pendingFollowUpWindowStartMs = nowCapMs; pendingFollowUpCountInWindow = 0
                    }
                    if (pendingFollowUpCountInWindow >= 4) return@runCatching
                    pendingFollowUpCountInWindow++
                }
                val wm = getWorkManagerSafe(appCtx)
                val existing = runCatching {
                    wm.getWorkInfosForUniqueWork(WORK_MEDIA_IMMEDIATE_SCAN).get()
                }.getOrDefault(emptyList())
                val hasWaitingEnqueued = existing.any { it.state == androidx.work.WorkInfo.State.ENQUEUED }
                if (attempt > 0 && hasWaitingEnqueued) {
                    return@runCatching
                }

                val data = androidx.work.Data.Builder()
                    .putString(KEY_TRIGGER_SOURCE, triggerSource)
                    .putInt(KEY_PENDING_WRITE_ATTEMPT, attempt)
                    .build()

                val request = OneTimeWorkRequestBuilder<MediaContentTriggerWorker>()
                    .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                    .setInputData(data)
                    .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.NOT_REQUIRED).build())
                    .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
                    .addTag(WORK_MEDIA_IMMEDIATE_SCAN)
                    .addTag(TAG_IS_PENDING_FOLLOWUP_DELAYED)
                    .build()

                val isActiveNow = isWorkerCurrentlyActiveInMemory(WORK_MEDIA_IMMEDIATE_SCAN) ||
                    existing.any { it.state == androidx.work.WorkInfo.State.RUNNING }
                val policy = when {
                    isActiveNow -> ExistingWorkPolicy.APPEND_OR_REPLACE
                    attempt > 0 -> ExistingWorkPolicy.REPLACE
                    else -> ExistingWorkPolicy.KEEP
                }
                wm.enqueueUniqueWork(WORK_MEDIA_IMMEDIATE_SCAN, policy, request)
                SystemDiagnosticTracker.recordSchedulerEvent(
                    context = appCtx,
                    eventType = if (attempt > 0) "SCHEDULER_UPDATED" else "SCHEDULER_REGISTERED",
                    uniqueWorkName = WORK_MEDIA_IMMEDIATE_SCAN,
                    workId = request.id.toString(),
                    schedulerType = "WORK_MANAGER",
                    triggerSource = triggerSource,
                    workState = "ENQUEUED",
                    existingWorkPolicy = policy.name,
                    resultStatus = "ENQUEUED_IS_PENDING_FOLLOWUP",
                    constraintsSummary = "network=NOT_REQUIRED,delayMs=$delayMs,attempt=$attempt,policy=$policy"
                )
            }
        }

        /**
         * Menjadwalkan rekonsiliasi inkremental SAF (`WORK_SAF_RECONCILIATION`) dengan kebijakan `KEEP`
         * serta mencatat dirty SAF tree URI agar folder baru/berubah tidak pernah hilang saat worker aktif.
         */
        fun scheduleSafReconciliationWork(
            context: Context,
            dirtyTreeUris: Set<String> = emptySet(),
            triggerSource: String = "SAF_RECONCILIATION"
        ) {
            val firstUri = dirtyTreeUris.firstOrNull()?.let { runCatching { android.net.Uri.parse(it) }.getOrNull() }
            if (dirtyTreeUris.size > 1) {
                markSafEventDirty(
                    context = context,
                    treeUris = dirtyTreeUris.mapNotNull { runCatching { android.net.Uri.parse(it) }.getOrNull() },
                    triggerSource = triggerSource
                )
            }
            enqueueSafReconciliation(
                context = context,
                treeUri = firstUri,
                triggerSource = triggerSource
            )
        }

        fun enqueueSafReconciliation(
            context: Context,
            treeUri: android.net.Uri? = null,
            triggerSource: String = "SAF_RECONCILIATION"
        ) {
            if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper() &&
                !Build.FINGERPRINT.equals("robolectric", ignoreCase = true)
            ) {
                val appCtx = context.applicationContext
                markSafEventDirty(appCtx, listOfNotNull(treeUri), triggerSource)
                ServiceLocator.getInstance(appCtx).engineScope.launch(Dispatchers.IO) {
                    enqueueSafReconciliation(appCtx, treeUri, triggerSource)
                }
                return
            }
            runCatching {
                val appCtx = context.applicationContext
                markSafEventDirty(appCtx, listOfNotNull(treeUri), triggerSource)
                val wm = getWorkManagerSafe(appCtx)
                val existing = runCatching { wm.getWorkInfosForUniqueWork(WORK_SAF_RECONCILIATION).get() }.getOrDefault(emptyList())
                val runningInfo = existing.firstOrNull {
                    it.state == androidx.work.WorkInfo.State.RUNNING ||
                        it.state == androidx.work.WorkInfo.State.ENQUEUED
                }
                if (runningInfo != null || isWorkerCurrentlyActiveInMemory(WORK_SAF_RECONCILIATION)) {
                    SystemDiagnosticTracker.recordSchedulerEvent(
                        context = appCtx,
                        eventType = "SCHEDULER_DUPLICATE_PREVENTED",
                        uniqueWorkName = WORK_SAF_RECONCILIATION,
                        workId = runningInfo?.id?.toString() ?: "ACTIVE_IN_MEMORY",
                        schedulerType = "WORK_MANAGER",
                        triggerSource = triggerSource,
                        workState = runningInfo?.state?.name ?: "RUNNING",
                        resultStatus = "COALESCED_INTO_SAF_WORKER_VIA_DIRTY_FLAG",
                        constraintsSummary = "policy=KEEP,dirtySafTrees=${pendingDirtySafTreeUris.size}"
                    )
                    return@runCatching
                }

                val data = androidx.work.Data.Builder()
                    .putString(KEY_TRIGGER_SOURCE, triggerSource)
                    .putString(KEY_SAF_TREE_URI, treeUri?.toString() ?: "")
                    .build()

                // Beta.9: boot menunda SAF 10 menit (media dulu); enqueue saat
                // throttle SAF masih berjalan ditunda sisa throttle-nya agar
                // notifikasi "Memeriksa Folder Terpantau" tidak muncul tiap menit.
                val safDelayMs = when {
                    triggerSource.contains("BOOT", ignoreCase = true) -> 10 * 60_000L
                    else -> ServiceLocator.getInstance(appCtx).preferences
                        .safIncrementalThrottleRemainingMs()
                }
                val requestBuilder = OneTimeWorkRequestBuilder<SafReconciliationWorker>()
                    .setInputData(data)
                    .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.NOT_REQUIRED).build())
                if (safDelayMs > 0L) requestBuilder.setInitialDelay(safDelayMs, TimeUnit.MILLISECONDS)
                // Tanpa expedited: satu jalur promosi foreground saja.
                val request = requestBuilder
                    .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 20, TimeUnit.SECONDS)
                    .addTag(WORK_SAF_RECONCILIATION)
                    .build()

                wm.enqueueUniqueWork(
                    WORK_SAF_RECONCILIATION,
                    resolveSafReconciliationWorkPolicy(),
                    request
                )
                SystemDiagnosticTracker.recordSchedulerEvent(
                    context = appCtx,
                    eventType = "SCHEDULER_REGISTERED",
                    uniqueWorkName = WORK_SAF_RECONCILIATION,
                    workId = request.id.toString(),
                    schedulerType = "WORK_MANAGER",
                    triggerSource = triggerSource,
                    workState = "ENQUEUED",
                    resultStatus = "ENQUEUED_KEEP",
                    constraintsSummary = "network=NOT_REQUIRED,policy=KEEP"
                )
            }
        }

        /**
         * Menjadwalkan worker pemulihan & pemrosesan antrean upload (`WORK_PENDING_RECOVERY`)
         * dengan constraint jaringan sesuai `NetworkPolicyMode` dan kebijakan `ExistingWorkPolicy.KEEP`.
         */
        fun scheduleImmediateWork(
            context: Context,
            policyMode: NetworkPolicyMode? = null,
            triggerSource: String = "PENDING_RECOVERY"
        ) {
            enqueuePendingRecoveryWork(
                context = context,
                policyMode = policyMode,
                triggerSource = triggerSource
            )
        }

        fun enqueuePendingRecoveryWork(
            context: Context,
            policyMode: NetworkPolicyMode? = null,
            triggerSource: String = "PENDING_RECOVERY"
        ) {
            if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper() &&
                !Build.FINGERPRINT.equals("robolectric", ignoreCase = true)
            ) {
                val appCtx = context.applicationContext
                ServiceLocator.getInstance(appCtx).engineScope.launch(Dispatchers.IO) {
                    enqueuePendingRecoveryWork(appCtx, policyMode, triggerSource)
                }
                return
            }
            runCatching {
                val appCtx = context.applicationContext
                val locator = ServiceLocator.getInstance(appCtx)
                if (locator.isOrchestratorInitialized) {
                    locator.orchestrator.requestQueueRerun(isManualTrigger = false)
                }
                val snap = locator.preferences.getOrHydrateCachedSnapshot()
                if (!snap.autoBackupEnabled) return@runCatching

                val wm = getWorkManagerSafe(appCtx)
                val existing = runCatching { wm.getWorkInfosForUniqueWork(WORK_PENDING_RECOVERY).get() }.getOrDefault(emptyList())
                val activeInfo = existing.firstOrNull {
                    it.state == androidx.work.WorkInfo.State.RUNNING ||
                        (it.state == androidx.work.WorkInfo.State.ENQUEUED &&
                            TAG_PENDING_RECOVERY_DELAYED !in it.tags)
                }
                val hasDelayedRecoveryEnqueued = existing.any {
                    it.state == androidx.work.WorkInfo.State.ENQUEUED &&
                        TAG_PENDING_RECOVERY_DELAYED in it.tags
                }
                val networkType = resolveNetworkTypeForPolicy(policyMode ?: snap.networkPolicy)
                val constraintsSummary = "network=${networkType.name},policy=KEEP"

                if (activeInfo != null || isWorkerCurrentlyActiveInMemory(WORK_PENDING_RECOVERY)) {
                    dirtyQueueRerunFlag.set(true)
                    SystemDiagnosticTracker.recordSchedulerEvent(
                        context = appCtx,
                        eventType = "SCHEDULER_DUPLICATE_PREVENTED",
                        uniqueWorkName = WORK_PENDING_RECOVERY,
                        workId = activeInfo?.id?.toString() ?: "ACTIVE_IN_MEMORY",
                        schedulerType = "WORK_MANAGER",
                        triggerSource = triggerSource,
                        workState = activeInfo?.state?.name ?: "RUNNING",
                        runAttemptCount = activeInfo?.runAttemptCount ?: 0,
                        resultStatus = "SKIPPED_ALREADY_ENQUEUED_KEEP",
                        constraintsSummary = constraintsSummary
                    )
                    return@runCatching
                }

                val constraints = Constraints.Builder()
                    .setRequiredNetworkType(networkType)
                    .setRequiresBatteryNotLow(snap.pauseOnLowBattery)
                    .setRequiresCharging(snap.requireCharging)
                    .build()

                val data = androidx.work.Data.Builder()
                    .putString(KEY_TRIGGER_SOURCE, triggerSource)
                    .build()

                val canUseExpedited = !snap.pauseOnLowBattery && !snap.requireCharging
                val oneTimeBuilder = OneTimeWorkRequestBuilder<BackupSyncWorker>()
                    .setConstraints(constraints)
                    .setInputData(data)
                    .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
                    .addTag(WORK_PENDING_RECOVERY)
                if (canUseExpedited) {
                    oneTimeBuilder.setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                }
                val oneTime = oneTimeBuilder.build()

                val hasOrphanBlocked = existing.any { it.state == androidx.work.WorkInfo.State.BLOCKED }
                val effectivePolicy = if (hasOrphanBlocked || hasDelayedRecoveryEnqueued) {
                    ExistingWorkPolicy.REPLACE
                } else {
                    resolveImmediateQueueWorkPolicy()
                }
                wm.enqueueUniqueWork(
                    WORK_PENDING_RECOVERY,
                    effectivePolicy,
                    oneTime
                )

                runCatching {
                    SystemDiagnosticTracker.record(
                        appCtx,
                        eventType = "WORK_SCHEDULED",
                        componentName = "WorkManager",
                        status = "ENQUEUED",
                        details = "WORK_PENDING_RECOVERY didaftarkan untuk eksekusi antrean (source=$triggerSource)"
                    )
                    SystemDiagnosticTracker.recordSchedulerEvent(
                        context = appCtx,
                        eventType = "SCHEDULER_REGISTERED",
                        uniqueWorkName = WORK_PENDING_RECOVERY,
                        workId = oneTime.id.toString(),
                        schedulerType = "WORK_MANAGER",
                        triggerSource = triggerSource,
                        workState = "ENQUEUED",
                        resultStatus = "ENQUEUED_KEEP",
                        constraintsSummary = constraintsSummary
                    )
                }
            }.onFailure { err ->
                runCatching {
                    SystemDiagnosticTracker.record(
                        context,
                        eventType = "WORK_FAILED",
                        componentName = "WorkManager",
                        status = "FAILED",
                        details = err.message ?: "Gagal enqueue WORK_PENDING_RECOVERY",
                        exceptionClass = err.javaClass.simpleName
                    )
                    SystemDiagnosticTracker.recordSchedulerEvent(
                        context = context,
                        eventType = "SCHEDULER_FAILED",
                        uniqueWorkName = WORK_PENDING_RECOVERY,
                        schedulerType = "WORK_MANAGER",
                        triggerSource = triggerSource,
                        workState = "FAILED",
                        resultStatus = "ENQUEUE_FAILED",
                        errorClass = err.javaClass.simpleName,
                        errorReason = err.message
                    )
                }
            }
        }

        suspend fun scheduleDelayedRetryRecoveryIfNeeded(
            context: Context,
            fromWorkerWorkId: String? = null,
            triggerSource: String = "RETRY_WAIT_DELAYED"
        ) {
            runCatching {
                val appCtx = context.applicationContext
                val locator = ServiceLocator.getInstance(appCtx)
                val snap = locator.preferences.getSnapshot()
                if (!snap.autoBackupEnabled) return
                val now = System.currentTimeMillis()
                val pending = locator.dao.getPendingItemsForWorker()
                val nextRetryTime = pending.mapNotNull { item ->
                    if (item.status == com.example.data.db.JobStatus.RETRY_WAIT.name) {
                        item.nextRetryAt ?: (now + 10_000L)
                    } else null
                }.minOrNull() ?: return
                val delayMs = (nextRetryTime - now).coerceIn(5_000L, 180_000L)
                val wm = getWorkManagerSafe(appCtx)
                val existing = runCatching { wm.getWorkInfosForUniqueWork(WORK_PENDING_RECOVERY).get() }.getOrDefault(emptyList())
                val hasWaitingOther = existing.any {
                    (it.state == androidx.work.WorkInfo.State.ENQUEUED || it.state == androidx.work.WorkInfo.State.BLOCKED) &&
                        (fromWorkerWorkId == null || it.id.toString() != fromWorkerWorkId)
                }
                if (hasWaitingOther) return

                val networkType = resolveNetworkTypeForPolicy(snap.networkPolicy)
                val constraints = Constraints.Builder()
                    .setRequiredNetworkType(networkType)
                    .setRequiresBatteryNotLow(snap.pauseOnLowBattery)
                    .setRequiresCharging(snap.requireCharging)
                    .build()

                val data = androidx.work.Data.Builder()
                    .putString(KEY_TRIGGER_SOURCE, triggerSource)
                    .build()

                val request = OneTimeWorkRequestBuilder<BackupSyncWorker>()
                    .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                    .setConstraints(constraints)
                    .setInputData(data)
                    .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
                    .addTag(WORK_PENDING_RECOVERY)
                    .addTag(TAG_PENDING_RECOVERY_DELAYED)
                    .build()

                val isSelfRunning = fromWorkerWorkId != null && existing.any {
                    it.id.toString() == fromWorkerWorkId && it.state == androidx.work.WorkInfo.State.RUNNING
                }
                val policy = if (isSelfRunning) ExistingWorkPolicy.APPEND_OR_REPLACE else ExistingWorkPolicy.KEEP
                wm.enqueueUniqueWork(WORK_PENDING_RECOVERY, policy, request)
                SystemDiagnosticTracker.recordSchedulerEvent(
                    context = appCtx,
                    eventType = "SCHEDULER_REGISTERED",
                    uniqueWorkName = WORK_PENDING_RECOVERY,
                    workId = request.id.toString(),
                    schedulerType = "WORK_MANAGER",
                    triggerSource = triggerSource,
                    workState = "ENQUEUED",
                    existingWorkPolicy = policy.name,
                    resultStatus = "ENQUEUED_DELAYED_RETRY",
                    constraintsSummary = "network=${networkType.name},delayMs=$delayMs,policy=$policy"
                )
            }
        }

        suspend fun scheduleCooldownPendingRecoveryIfNeeded(
            context: Context,
            fromWorkerWorkId: String? = null,
            delayMs: Long = 120_000L,
            triggerSource: String = "BACKUP_SYNC_COOLDOWN_RECOVERY"
        ) {
            runCatching {
                val appCtx = context.applicationContext
                val locator = ServiceLocator.getInstance(appCtx)
                val snap = locator.preferences.getSnapshot()
                if (!snap.autoBackupEnabled) return
                if (!locator.orchestrator.hasRunnablePendingItems(isManualTrigger = false)) return

                val wm = getWorkManagerSafe(appCtx)
                val existing = runCatching { wm.getWorkInfosForUniqueWork(WORK_PENDING_RECOVERY).get() }.getOrDefault(emptyList())
                val hasWaitingOther = existing.any {
                    (it.state == androidx.work.WorkInfo.State.ENQUEUED || it.state == androidx.work.WorkInfo.State.BLOCKED) &&
                        (fromWorkerWorkId == null || it.id.toString() != fromWorkerWorkId)
                }
                if (hasWaitingOther) return

                val clampedDelayMs = delayMs.coerceIn(15_000L, 15 * 60_000L)
                val networkType = resolveNetworkTypeForPolicy(snap.networkPolicy)
                val constraints = Constraints.Builder()
                    .setRequiredNetworkType(networkType)
                    .setRequiresBatteryNotLow(snap.pauseOnLowBattery)
                    .setRequiresCharging(snap.requireCharging)
                    .build()

                val data = androidx.work.Data.Builder()
                    .putString(KEY_TRIGGER_SOURCE, triggerSource)
                    .build()

                val request = OneTimeWorkRequestBuilder<BackupSyncWorker>()
                    .setInitialDelay(clampedDelayMs, TimeUnit.MILLISECONDS)
                    .setConstraints(constraints)
                    .setInputData(data)
                    .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
                    .addTag(WORK_PENDING_RECOVERY)
                    .addTag(TAG_PENDING_RECOVERY_DELAYED)
                    .build()

                val isSelfRunning = fromWorkerWorkId != null && existing.any {
                    it.id.toString() == fromWorkerWorkId && it.state == androidx.work.WorkInfo.State.RUNNING
                }
                val policy = if (isSelfRunning) ExistingWorkPolicy.APPEND_OR_REPLACE else ExistingWorkPolicy.REPLACE
                wm.enqueueUniqueWork(WORK_PENDING_RECOVERY, policy, request)
                SystemDiagnosticTracker.recordSchedulerEvent(
                    context = appCtx,
                    eventType = "SCHEDULER_REGISTERED",
                    uniqueWorkName = WORK_PENDING_RECOVERY,
                    workId = request.id.toString(),
                    schedulerType = "WORK_MANAGER",
                    triggerSource = triggerSource,
                    workState = "ENQUEUED",
                    existingWorkPolicy = policy.name,
                    resultStatus = "ENQUEUED_COOLDOWN_RECOVERY",
                    constraintsSummary = "network=${networkType.name},delayMs=$clampedDelayMs,policy=$policy"
                )
            }
        }

        fun enqueueImmediateQueuePass(context: Context) {
            enqueuePendingRecoveryWork(context, triggerSource = "enqueueImmediateQueuePass")
        }
    }
}

/**
 * Memulihkan penjadwalan Auto Backup secara bersih melalui WorkManager
 * begitu ponsel menyala kembali (`BOOT_COMPLETED` / `LOCKED_BOOT_COMPLETED` / `MY_PACKAGE_REPLACED`).
 *
 * Aturan Tahap 4 (Background Scheduler Consolidation):
 * 1. TIDAK menjalankan full scan berat secara langsung di dalam `BroadcastReceiver`.
 * 2. TIDAK menjadwalkan `AlarmManager` heartbeat berulang.
 * 3. TIDAK menjadwalkan ulang secara membabi buta; memverifikasi dan memulihkan unique work
 *    WorkManager (`WORK_PERIODIC_RECONCILIATION`, `WORK_MEDIA_EVENT`, dan `WORK_PENDING_RECOVERY`).
 */
class BootRecoveryReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val mainStartNs = System.nanoTime()
        val action = intent?.action ?: return
        val supportedActions = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_LOCKED_BOOT_COMPLETED,
            Intent.ACTION_USER_UNLOCKED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_USER_PRESENT,
            Intent.ACTION_POWER_CONNECTED,
            Intent.ACTION_SCREEN_ON,
            "android.intent.action.QUICKBOOT_POWERON",
            "com.htc.intent.action.QUICKBOOT_POWERON",
            ACTION_KEEP_ALIVE_ALARM,
            ACTION_WATCHDOG_ALARM,
            ACTION_NOTIFICATION_DISMISSED
        )
        if (action !in supportedActions) return

        // Beta.16 receiver async: di perangkat nyata onReceive hanya
        // memvalidasi action lalu goAsync. Log file, prefs watchdog,
        // requestRebind IPC, pembatalan job lama, diagnostik DB, dan
        // pemulihan semuanya berjalan di IO, bukan main thread receiver.
        // Robolectric tetap sinkron agar test lama deterministik.
        if (Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) {
            kotlinx.coroutines.runBlocking {
                handleReceive(context, action, mainStartNs)
            }
            return
        }
        val appCtx = context.applicationContext
        val pendingResult = runCatching { goAsync() }.getOrNull()
        ServiceLocator.getInstance(appCtx).engineScope.launch(Dispatchers.IO) {
            try {
                handleReceive(appCtx, action, mainStartNs)
            } finally {
                runCatching { pendingResult?.finish() }
            }
        }
    }

    private suspend fun handleReceive(
        context: Context,
        action: String,
        mainStartNs: Long
    ) {
        val appCtx = context.applicationContext
        BackgroundEventLog.append(
            appCtx,
            if (action == ACTION_WATCHDOG_ALARM) "WATCHDOG_FIRED" else "BOOT_RECEIVED",
            "BootRecoveryReceiver", "RECEIVED", "action=$action"
        )
        if (action == ACTION_WATCHDOG_ALARM) {
            // Pasang ulang watchdog lebih dulu agar jalur pemulihan tidak pernah
            // putus, bahkan bila langkah pemulihan di bawah gagal/terkunci.
            scheduleWatchdogAlarm(appCtx)
        }
        if (!Build.FINGERPRINT.equals("robolectric", ignoreCase = true) &&
            !UserManagerCompat.isUserUnlocked(appCtx)
        ) {
            // Jangan lewati pemulihan secara permanen hanya karena storage belum
            // terdekripsi: watchdog akan mencoba lagi setelah perangkat terbuka.
            scheduleWatchdogAlarm(appCtx, delayMs = 2 * 60_000L)
            BackgroundEventLog.append(
                appCtx, "BOOT_LOCKED_DEFERRED", "BootRecoveryReceiver", "DEFERRED",
                "action=$action userLocked=true"
            )
            BackupForegroundService.recordDiagnostic(
                status = ForegroundStartStatus.DELEGATED_TO_WORKMANAGER,
                action = action,
                reason = "Perangkat masih terkunci (Direct Boot); watchdog singkat dipasang dan pemulihan ditunda hingga USER_UNLOCKED."
            )
            return
        }

        val locator = ServiceLocator.getInstance(appCtx)
        val cachedSettings = locator.preferences.getCachedSnapshot()
        // Beta.14: jalur recovery/watchdog ikut mengikat ulang listener notifikasi.
        com.example.notification.NotificationForwardingListener.requestRebindIfEnabled(appCtx)

        // Bersihkan legacy AlarmManager atau JobScheduler jika masih ada
        cancelKeepAliveAlarm(appCtx)
        MediaTriggerJobService.cancelAllLegacySystemJobs(appCtx)

        if (action == ACTION_KEEP_ALIVE_ALARM) {
            SystemDiagnosticTracker.recordSchedulerEvent(
                context = appCtx,
                eventType = "SCHEDULER_DUPLICATE_PREVENTED",
                uniqueWorkName = "LEGACY_KEEP_ALIVE_ALARM",
                workId = KEEP_ALIVE_REQUEST_CODE.toString(),
                schedulerType = "LEGACY_ALARM_MANAGER",
                triggerSource = action,
                workState = "CANCELLED",
                resultStatus = "HEARTBEAT_ALARM_RETIRED"
            )
            return
        }

        if (action == ACTION_NOTIFICATION_DISMISSED) {
            if (cachedSettings.autoBackupEnabled) {
                val hasActive = locator.isOrchestratorInitialized &&
                    locator.orchestrator.hasActiveTransfersOrDownloads()
                val standbyActive = cachedSettings.standby24x7Enabled &&
                    BackupForegroundService.shouldKeepStandbyServiceAlive(appCtx)
                if (hasActive || standbyActive) {
                    BackupForegroundService.ensureStandbyNotificationActive(appCtx, forceRepost = true)
                }
            }
            return
        }

        BackupForegroundService.recordDiagnostic(
            status = ForegroundStartStatus.DELEGATED_TO_WORKMANAGER,
            action = action,
            reason = "Broadcast sistem ($action) diterima; memulihkan jadwal WorkManager secara idempoten tanpa menjalankan full scan di BroadcastReceiver."
        )
        SystemDiagnosticTracker.record(
            appCtx,
            eventType = "PROCESS_RECOVERY",
            componentName = "BootRecoveryReceiver",
            status = "RECOVERED",
            details = "Broadcast pemulihan diterima: $action"
        )
        SystemDiagnosticTracker.record(
            appCtx,
            eventType = "WORKER_RESTARTED",
            componentName = "BootRecoveryReceiver",
            status = "RESCHEDULED",
            details = "Memverifikasi dan memulihkan jadwal WorkManager dari broadcast: $action"
        )
        SystemDiagnosticTracker.recordSchedulerEvent(
            context = appCtx,
            eventType = "SCHEDULER_RECOVERED",
            uniqueWorkName = BackupSyncWorker.WORK_PERIODIC_RECONCILIATION,
            workId = action,
            schedulerType = "BOOT_RECEIVER",
            triggerSource = action,
            workState = if (cachedSettings.autoBackupEnabled) "RECOVERING" else "DISABLED",
            resultStatus = "RECOVERED",
            constraintsSummary = "autoBackupEnabled=${cachedSettings.autoBackupEnabled}"
        )
        SystemDiagnosticTracker.recordSchedulerEvent(
            context = appCtx,
            eventType = "SCHEDULER_RECOVERED",
            uniqueWorkName = BackupSyncWorker.WORK_PENDING_RECOVERY,
            workId = action,
            schedulerType = "BOOT_RECEIVER",
            triggerSource = action,
            workState = if (cachedSettings.autoBackupEnabled) "RECOVERING" else "DISABLED",
            resultStatus = "RECOVERED",
            constraintsSummary = "autoBackupEnabled=${cachedSettings.autoBackupEnabled}"
        )

        val isWatchdogCycle = action == ACTION_WATCHDOG_ALARM
        val isTriggerWake = action == Intent.ACTION_USER_PRESENT ||
            action == Intent.ACTION_POWER_CONNECTED ||
            action == Intent.ACTION_SCREEN_ON
        val isCriticalBootOrUpdate = !isWatchdogCycle && !isTriggerWake

        if (Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) {
            val resolvedSettings = runCatching {
                kotlinx.coroutines.runBlocking { locator.preferences.getSnapshot() }
            }.getOrDefault(cachedSettings)
            BackupSyncWorker.ensurePersistentSchedulesRegistered(
                context = appCtx,
                autoBackupEnabled = resolvedSettings.autoBackupEnabled,
                policyMode = resolvedSettings.networkPolicy,
                forceUpdate = false,
                triggerSource = "BOOT_RECEIVER:$action"
            )
            MediaTriggerJobService.scheduleNativeRecoveryJobs(
                context = appCtx,
                autoBackupEnabled = resolvedSettings.autoBackupEnabled
            )
            if (resolvedSettings.autoBackupEnabled) {
                locator.mediaScanner.registerObserversIfNeeded()
                locator.mediaScanner.startContinuousBackgroundWatch()
                val hasSafFolders = runCatching {
                    kotlinx.coroutines.runBlocking { locator.dao.getEnabledMonitoredFolders().isNotEmpty() }
                }.getOrDefault(false)
                BackupSyncWorker.enqueueMediaEventScan(appCtx, emptyList(), "BOOT_RECOVERY:$action")
                if (hasSafFolders) {
                    BackupSyncWorker.enqueueSafReconciliation(appCtx, null, "BOOT_RECOVERY:$action")
                }
                BackupSyncWorker.enqueuePendingRecoveryWork(appCtx, triggerSource = "BOOT_RECEIVER:$action")
                val pendingUris = runCatching {
                    kotlinx.coroutines.runBlocking { locator.preferences.getPersistedPendingMediaUris() }
                }.getOrDefault(emptySet())
                if (pendingUris.isNotEmpty()) {
                    BackupSyncWorker.schedulePendingWriteFollowUpWork(
                        context = appCtx,
                        attempt = 0,
                        triggerSource = "BOOT_PENDING_URIS:$action"
                    )
                }
                val pendingCount = runCatching {
                    kotlinx.coroutines.runBlocking { locator.dao.getPendingItemsForWorker().size }
                }.getOrDefault(0)
                if (isCriticalBootOrUpdate || pendingCount > 0) {
                    NotificationLanguageSync.sync(appCtx)
                    BackupForegroundService.postTransientAutoRecoveryNotification(
                        context = appCtx,
                        triggerSource = "BOOT_RECEIVER:$action",
                        title = tr("Auto-Recovery Aktif • Aplikasi Tetap Hidup", "Auto-Recovery Active • App Still Running"),
                        content = tr("Pemantau Auto Backup, pemindaian file baru & antrean dipulihkan aktif.", "Auto Backup monitoring, new-file scanning, and the queue have been restored."),
                        pendingCount = pendingCount,
                        bypassCooldown = isCriticalBootOrUpdate,
                        timeoutMs = if (isWatchdogCycle) 60_000L else 0L
                    )
                }
            }
            val elapsedMs = (System.nanoTime() - mainStartNs) / 1_000_000L
            SystemDiagnosticTracker.recordAnrAuditStatus(
                context = appCtx,
                componentName = "BootRecoveryReceiver",
                operation = "onReceive($action)",
                elapsedMs = elapsedMs,
                isWarning = elapsedMs > 200L
            )
            return
        }

        // Sudah di IO dari onReceive async; jalankan langsung tanpa
        // goAsync/launch kedua.
        try {
                locator.startBackgroundAutoBackupEngine(triggerRecoveryScan = false)
                val settings = locator.preferences.getSnapshot()
                BackupSyncWorker.ensurePersistentSchedulesRegistered(
                    context = appCtx,
                    autoBackupEnabled = settings.autoBackupEnabled,
                    policyMode = settings.networkPolicy,
                    forceUpdate = false,
                    triggerSource = "BOOT_RECEIVER:$action"
                )
                MediaTriggerJobService.scheduleNativeRecoveryJobs(
                    context = appCtx,
                    autoBackupEnabled = settings.autoBackupEnabled
                )
                if (settings.autoBackupEnabled) {
                    if (!hasActiveWatchdogAlarm(appCtx)) {
                        scheduleWatchdogAlarm(appCtx)
                    }
                    locator.mediaScanner.registerObserversIfNeeded()
                    locator.mediaScanner.startContinuousBackgroundWatch()
                    // BOOT_COMPLETED dikirim setelah user unlock; mengecualikannya
                    // membuat standby tidak pernah menyala setelah restart.
                    // Jalur terkunci sudah ditangani gate isUserUnlocked di atas.
                    val isLockedBootBroadcast = action == Intent.ACTION_LOCKED_BOOT_COMPLETED
                    val pendingBeforeWake = runCatching {
                        locator.dao.getPendingItemsForWorker().size
                    }.getOrDefault(0)
                    // Beta.11: siklus watchdog rutin yang kosong tidak
                    // menyalakan siaga, tidak enqueue scan, tidak posting
                    // notifikasi. Boot/update kritis tetap memulihkan penuh.
                    val quietWatchdogWake = isWatchdogCycle && pendingBeforeWake == 0 &&
                        !locator.preferences.tryClaimBackgroundScan(
                            com.example.data.prefs.AppPreferencesRepository.BACKGROUND_SCAN_GATE_MS
                        )
                    if (!quietWatchdogWake && settings.standby24x7Enabled &&
                        (isCriticalBootOrUpdate || pendingBeforeWake > 0) &&
                        !isLockedBootBroadcast &&
                        !BackupForegroundService.isServiceCurrentlyForeground &&
                        BackupForegroundService.canStartForegroundServiceFromBackground(appCtx)
                    ) {
                        BackupForegroundService.startStandbyWatchService(appCtx)
                    }
                    val recovered = locator.orchestrator.recoverInterruptedJobsIfNeeded(triggerSource = "BOOT_RECEIVER:$action")
                    val hasSafFolders = runCatching {
                        locator.dao.getEnabledMonitoredFolders().isNotEmpty()
                    }.getOrDefault(false)
                    // Beta.13: pemicu cas/layar/buka-kunci selalu enqueue
                    // scan + antrean (dedup gerbang bersama), apa pun
                    // toggle requireCharging; toggle hanya gerbang upload.
                    val triggerScanClaimed = !isTriggerWake ||
                        locator.preferences.tryClaimBackgroundScan(
                            BackupSyncWorker.TRIGGER_SCAN_GATE_MS
                        )
                    if (isTriggerWake) {
                        BackgroundEventLog.append(
                            appCtx, "TRIGGER_WAKE", "BootRecoveryReceiver",
                            if (triggerScanClaimed) "SCAN_ENQUEUED" else "DEDUPED",
                            "action=$action"
                        )
                    }
                    if ((!quietWatchdogWake && triggerScanClaimed) || recovered > 0) {
                        BackupSyncWorker.enqueueMediaEventScan(appCtx, emptyList(), "BOOT_RECOVERY:$action")
                        if (hasSafFolders) {
                            BackupSyncWorker.enqueueSafReconciliation(appCtx, null, "BOOT_RECOVERY:$action")
                        }
                    }
                    if (pendingBeforeWake > 0 || recovered > 0 || isCriticalBootOrUpdate ||
                        isTriggerWake
                    ) {
                        BackupSyncWorker.enqueuePendingRecoveryWork(appCtx, triggerSource = "BOOT_RECEIVER:$action")
                    }
                    BackupSyncWorker.scheduleDelayedRetryRecoveryIfNeeded(
                        context = appCtx,
                        fromWorkerWorkId = null,
                        triggerSource = "BOOT_RECEIVER_RETRY_WAIT:$action"
                    )
                    if (locator.preferences.getPersistedPendingMediaUris().isNotEmpty()) {
                        BackupSyncWorker.schedulePendingWriteFollowUpWork(
                            context = appCtx,
                            attempt = 0,
                            triggerSource = "BOOT_PENDING_URIS:$action"
                        )
                    }
                    val pendingCount = locator.dao.getPendingItemsForWorker().size
                    if (recovered > 0 || pendingCount > 0) {
                        NotificationLanguageSync.sync(appCtx)
                        BackupForegroundService.postTransientAutoRecoveryNotification(
                            context = appCtx,
                            triggerSource = "BOOT_RECEIVER:$action",
                            title = tr("Auto-Recovery Aktif • Aplikasi Tetap Hidup", "Auto-Recovery Active • App Still Running"),
                            content = if (recovered > 0 || pendingCount > 0) {
                                tr("Memulihkan $recovered job terputus & memindai file baru ($pendingCount antrean menunggu).", "Recovering $recovered interrupted jobs and scanning for new files ($pendingCount waiting in queue).")
                            } else {
                                tr("Pemantau Auto Backup & pemindaian file baru dipulihkan aktif.", "Auto Backup monitoring and new-file scanning have been restored.")
                            },
                            recoveredCount = recovered,
                            pendingCount = pendingCount,
                            bypassCooldown = recovered > 0,
                            timeoutMs = if (isWatchdogCycle) 60_000L else 0L
                        )
                    }
                }
                BackgroundEventLog.append(
                    appCtx, "BOOT_RECOVERY_DONE", "BootRecoveryReceiver", "SUCCESS",
                    "action=$action auto=${settings.autoBackupEnabled} standby=${settings.standby24x7Enabled}"
                )
        } catch (err: Throwable) {
            if (err is CancellationException) throw err
            BackgroundEventLog.append(
                appCtx, "BOOT_RECOVERY_FAILED", "BootRecoveryReceiver", "FAILED",
                "action=$action error=${err.javaClass.simpleName}: ${err.message}"
            )
        }
    }

    companion object {
        const val ACTION_KEEP_ALIVE_ALARM = "com.example.worker.action.KEEP_ALIVE_ALARM"
        const val ACTION_WATCHDOG_ALARM = "com.example.worker.action.WATCHDOG_ALARM"
        const val ACTION_NOTIFICATION_DISMISSED = "com.example.worker.action.NOTIFICATION_DISMISSED"
        private const val KEEP_ALIVE_REQUEST_CODE = 4114
        private const val WATCHDOG_REQUEST_CODE = 4214

        /** Interval watchdog pemulihan independen (bukan heartbeat menit-an). */
        const val WATCHDOG_INTERVAL_MS = 60 * 60_000L
        private const val WATCHDOG_WINDOW_MS = 15 * 60_000L
        private const val WATCHDOG_PREFS_NAME = "boot_recovery_watchdog_prefs"
        private const val KEY_WATCHDOG_NEXT_TRIGGER_AT_MS = "watchdog_next_trigger_at_ms"
        private const val WATCHDOG_EXPIRED_GRACE_MS = 20 * 60_000L
        private const val KEY_WATCHDOG_INTERVAL_MS = "watchdog_interval_ms"

        private fun watchdogPrefs(context: Context): android.content.SharedPreferences {
            val appCtx = context.applicationContext
            val storageCtx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                appCtx.createDeviceProtectedStorageContext()
            } else {
                appCtx
            }
            return storageCtx.getSharedPreferences(WATCHDOG_PREFS_NAME, Context.MODE_PRIVATE)
        }

        private fun watchdogPendingIntent(context: Context, flags: Int): PendingIntent? {
            val intent = Intent(context, BootRecoveryReceiver::class.java).apply {
                action = ACTION_WATCHDOG_ALARM
            }
            return PendingIntent.getBroadcast(context, WATCHDOG_REQUEST_CODE, intent, flags)
        }

        /**
         * Memasang alarm watchdog satu kali yang memasang ulang dirinya sendiri
         * setiap kali terpicu. Ini jalur pemulihan independen dari proses aplikasi
         * dan dari WorkManager: bila proses dibunuh OS/Vivo, watchdog membangunkan
         * receiver untuk mendaftarkan ulang jadwal WorkManager, observer media,
         * dan memindai file yang terlewat, tanpa pengguna membuka aplikasi.
         * Beta.11: interval rutin 60 menit (jalur utama native periodik 30 menit);
         * watchdog hanya cadangan boot/terkunci/pemulihan singkat. Di Android 12+ tanpa izin
         * exact alarm digunakan jendela inexact.
         */
        fun scheduleWatchdogAlarm(context: Context, delayMs: Long = WATCHDOG_INTERVAL_MS) {
            runCatching {
                val appCtx = context.applicationContext
                val am = appCtx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
                val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                } else {
                    PendingIntent.FLAG_UPDATE_CURRENT
                }
                val pi = watchdogPendingIntent(appCtx, flags) ?: return
                val triggerAtMs = System.currentTimeMillis() + delayMs.coerceAtLeast(60_000L)
                when {
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms() ->
                        am.setWindow(AlarmManager.RTC_WAKEUP, triggerAtMs, WATCHDOG_WINDOW_MS, pi)
                    Build.VERSION.SDK_INT in Build.VERSION_CODES.M..Build.VERSION_CODES.R ->
                        // API <=30: exact tidak butuh izin khusus.
                        am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ->
                        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
                    else -> am.set(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
                }
                watchdogPrefs(appCtx).edit().putLong(KEY_WATCHDOG_NEXT_TRIGGER_AT_MS, triggerAtMs)
                    .putLong(KEY_WATCHDOG_INTERVAL_MS, delayMs).commit()
                BackgroundEventLog.append(
                    appCtx, "WATCHDOG_ARMED", "BootRecoveryReceiver", "ARMED",
                    "nextAt=$triggerAtMs delayMs=${delayMs.coerceAtLeast(60_000L)}"
                )
            }
        }

        fun cancelWatchdogAlarm(context: Context) {
            runCatching {
                val appCtx = context.applicationContext
                watchdogPrefs(appCtx).edit().remove(KEY_WATCHDOG_NEXT_TRIGGER_AT_MS).apply()
                val am = appCtx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
                val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
                } else {
                    PendingIntent.FLAG_NO_CREATE
                }
                val pi = watchdogPendingIntent(appCtx, flags)
                if (pi != null) {
                    am.cancel(pi)
                    pi.cancel()
                }
                BackgroundEventLog.append(
                    appCtx, "WATCHDOG_CANCELLED", "BootRecoveryReceiver", "CANCELLED", ""
                )
            }
        }

        fun hasActiveWatchdogAlarm(context: Context): Boolean {
            return runCatching {
                val appCtx = context.applicationContext
                val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
                } else {
                    PendingIntent.FLAG_NO_CREATE
                }
                if (watchdogPendingIntent(appCtx, flags) == null) return false
                val nextTriggerAtMs = watchdogPrefs(appCtx).getLong(KEY_WATCHDOG_NEXT_TRIGGER_AT_MS, 0L)
                if (nextTriggerAtMs <= 0L) return false
                // Alarm rutin versi lama (15 menit) dianggap tidak aktif agar
                // jalur ensure menggantinya dengan interval 60 menit beta.11.
                val armedIntervalMs = watchdogPrefs(appCtx).getLong(KEY_WATCHDOG_INTERVAL_MS, 0L)
                if (armedIntervalMs in 1 until WATCHDOG_INTERVAL_MS &&
                    nextTriggerAtMs - System.currentTimeMillis() > 2 * 60_000L
                ) return false
                System.currentTimeMillis() <= nextTriggerAtMs + WATCHDOG_EXPIRED_GRACE_MS
            }.getOrDefault(false)
        }

        /**
         * Pada Tahap 4, AlarmManager heartbeat 60-90 detik telah dipensiunkan sepenuhnya
         * agar tidak menguras baterai atau memicu pemindaian duplikat.
         * Pemanggilan fungsi ini hanya memastikan alarm lama dibatalkan dan mencatat pencegahan duplikasi.
         */
        fun scheduleKeepAliveAlarm(context: Context, delayMs: Long = 90_000L) {
            val appCtx = context.applicationContext
            cancelKeepAliveAlarm(appCtx)
            SystemDiagnosticTracker.recordSchedulerEvent(
                context = appCtx,
                eventType = "SCHEDULER_DUPLICATE_PREVENTED",
                uniqueWorkName = "KEEP_ALIVE_ALARM",
                workId = KEEP_ALIVE_REQUEST_CODE.toString(),
                schedulerType = "LEGACY_ALARM_MANAGER",
                triggerSource = "scheduleKeepAliveAlarm(delayMs=$delayMs)",
                workState = "SUPPRESSED",
                resultStatus = "ALARM_HEARTBEAT_DISABLED",
                extraDetails = "AlarmManager heartbeat dinonaktifkan pada Tahap 4; menggunakan WorkManager"
            )
        }

        fun hasActiveKeepAliveAlarm(context: Context): Boolean {
            return runCatching {
                val appCtx = context.applicationContext
                val intent = Intent(appCtx, BootRecoveryReceiver::class.java).apply {
                    action = ACTION_KEEP_ALIVE_ALARM
                }
                val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
                } else {
                    PendingIntent.FLAG_NO_CREATE
                }
                PendingIntent.getBroadcast(appCtx, KEEP_ALIVE_REQUEST_CODE, intent, flags) != null
            }.getOrDefault(false)
        }

        fun cancelKeepAliveAlarm(context: Context) {
            runCatching {
                val appCtx = context.applicationContext
                val am = appCtx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
                val intent = Intent(appCtx, BootRecoveryReceiver::class.java).apply {
                    action = ACTION_KEEP_ALIVE_ALARM
                }
                val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
                } else {
                    PendingIntent.FLAG_NO_CREATE
                }
                val pi = PendingIntent.getBroadcast(appCtx, KEEP_ALIVE_REQUEST_CODE, intent, flags)
                if (pi != null) {
                    am.cancel(pi)
                    pi.cancel()
                }
            }
        }
    }
}
