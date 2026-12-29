package com.example

import android.app.ActivityManager
import android.app.Application
import android.content.ComponentCallbacks2
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.os.Build
import androidx.core.os.UserManagerCompat
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import java.io.File
import com.example.backup.BackupAndRestoreOrchestrator
import com.example.backup.BackupCatalogManager
import com.example.backup.IntegrityChecker
import com.example.backup.MediaDetectionAndScanner
import com.example.data.db.BackupDao
import com.example.data.db.BackupDatabase
import com.example.data.prefs.AppPreferencesRepository
import com.example.logging.ActivityLogger
import com.example.network.NetworkPolicyManager
import com.example.network.TelegramBackupClient
import com.example.network.TelegramLoggingClient
import com.example.network.TelegramNotificationClient
import com.example.network.TelegramPairingManager
import com.example.security.SecureTokenStore
import com.example.ui.tr
import com.example.worker.BackupForegroundService
import com.example.worker.BackupSyncWorker
import com.example.worker.BootRecoveryReceiver
import com.example.worker.MediaTriggerJobService
import com.example.worker.SystemDiagnosticTracker
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class DevicePerformanceProfile(
    val isLowEndDevice: Boolean,
    val memoryClassMb: Int,
    val thumbnailMaxDimPx: Int
) {
    companion object {
        fun detect(context: Context): DevicePerformanceProfile {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val memClass = am?.memoryClass ?: 128
            val lowRam = am?.isLowRamDevice == true
            val cpuCores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
            val legacyAndroid = Build.VERSION.SDK_INT <= Build.VERSION_CODES.O_MR1
            val isLowEnd = lowRam || memClass <= 128 || cpuCores <= 4 || legacyAndroid
            return DevicePerformanceProfile(
                isLowEndDevice = isLowEnd,
                memoryClassMb = memClass,
                thumbnailMaxDimPx = if (isLowEnd) 192 else 256
            )
        }
    }
}

/**
 * Custom Application agar mesin Auto Backup, ContentObserver, pemulihan antrean,
 * penjadwal latar belakang, dan Coil ImageLoader berhemat RAM langsung siap otomatis
 * tanpa membebani Main Thread.
 */
class TelegramBackupApplication : Application(), ImageLoaderFactory {

    override fun newImageLoader(): ImageLoader {
        val profile = ServiceLocator.getInstance(this).devicePerformanceProfile
        com.example.ui.screens.CollectionCoverMemoryCache.configureForLowEnd(profile.isLowEndDevice)
        val cacheFraction = if (profile.isLowEndDevice) 0.08 else 0.15
        val diskBytes = if (profile.isLowEndDevice) 32L * 1024L * 1024L else 64L * 1024L * 1024L
        return ImageLoader.Builder(this)
            .bitmapConfig(Bitmap.Config.RGB_565)
            .allowRgb565(true)
            .allowHardware(Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && !profile.isLowEndDevice)
            .crossfade(false)
            .bitmapFactoryMaxParallelism(if (profile.isLowEndDevice) 1 else 2)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(cacheFraction)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(File(cacheDir, "coil_image_cache"))
                    .maxSizeBytes(diskBytes)
                    .build()
            }
            .build()
    }

    override fun onCreate() {
        super.onCreate()
        // Beta.15 pengaman ANR: log startup asinkron, jangan sentuh disk
        // di main thread saat Application.onCreate.
        com.example.logging.BackgroundEventLog.appendAsync(
            this, "PROCESS_START", "TelegramBackupApplication", "STARTED",
            "pid=${android.os.Process.myPid()}"
        )
        com.example.logging.AnrGuard.start(this)
        if (BuildConfig.DEBUG) {
            runCatching {
                android.os.StrictMode.setThreadPolicy(
                    android.os.StrictMode.ThreadPolicy.Builder()
                        .detectDiskReads()
                        .detectDiskWrites()
                        .detectNetwork()
                        .detectCustomSlowCalls()
                        .penaltyLog()
                        .build()
                )
                android.os.StrictMode.setVmPolicy(
                    android.os.StrictMode.VmPolicy.Builder()
                        .detectLeakedSqlLiteObjects()
                        .detectLeakedClosableObjects()
                        .detectActivityLeaks()
                        .penaltyLog()
                        .build()
                )
            }
        }
        if (!Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) {
            if (!UserManagerCompat.isUserUnlocked(this)) {
                // Storage terenkripsi belum tersedia; jangan lewati pemulihan
                // secara permanen. Watchdog akan membangunkan receiver untuk
                // mendaftarkan ulang jadwal setelah perangkat terbuka.
                com.example.worker.BootRecoveryReceiver.scheduleWatchdogAlarm(this, delayMs = 2 * 60_000L)
            } else {
                val locator = ServiceLocator.getInstance(this)
                locator.engineScope.launch {
                    // Beta.16 UI terlebih dahulu: diagnostik startup tidak
                    // berebut CPU/disk dengan frame pertama.
                    delay(ServiceLocator.ENGINE_UI_START_DELAY_MS)
                    runCatching {
                        SystemDiagnosticTracker.recordMemorySnapshot(
                            context = this@TelegramBackupApplication,
                            stage = "APP_START",
                            componentName = "TelegramBackupApplication"
                        )
                        SystemDiagnosticTracker.inspectAndRecordProcessExits(this@TelegramBackupApplication)
                    }
                }
                com.example.widget.KeepboxWidgetUpdater.startObserving(this)
                locator.startBackgroundAutoBackupEngine(
                    startupDelayMs = ServiceLocator.ENGINE_UI_START_DELAY_MS
                )
            }
        } else {
            SystemDiagnosticTracker.recordMemorySnapshot(
                context = this,
                stage = "APP_START",
                componentName = "TelegramBackupApplication"
            )
            runCatching {
                SystemDiagnosticTracker.inspectAndRecordProcessExits(this)
            }
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        runCatching {
            val locator = ServiceLocator.getInstance(this)
            if (Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) {
                locator.onTrimMemory(level)
            } else {
                locator.engineScope.launch {
                    runCatching { locator.onTrimMemory(level) }
                }
            }
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        runCatching {
            val locator = ServiceLocator.getInstance(this)
            if (Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) {
                locator.onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_COMPLETE)
            } else {
                locator.engineScope.launch {
                    runCatching { locator.onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_COMPLETE) }
                }
            }
        }
    }
}

/**
 * Penyedia dependensi terpusat (Constructor Injection) yang ringan, thread-safe,
 * menggunakan inisialisasi lazy agar pemanggilan ServiceLocator.getInstance(context)
 * di Main Thread selesai dalam 0 ms tanpa memicu I/O disk, Room SQLite, atau Android Keystore.
 */
class ServiceLocator private constructor(context: Context) {

    private val appContext = context.applicationContext
    val devicePerformanceProfile: DevicePerformanceProfile by lazy(LazyThreadSafetyMode.PUBLICATION) {
        DevicePerformanceProfile.detect(appContext)
    }
    val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val engineStarted = AtomicBoolean(false)
    private val engineStartScheduled = AtomicBoolean(false)
    @Volatile
    private var engineStartJob: kotlinx.coroutines.Job? = null
    // Beta.15: rebind listener cukup sekali per proses dari jalur engine,
    // dan selalu asinkron (disk mirror + IPC tidak di main thread).
    private val listenerRebindAttempted = AtomicBoolean(false)

    private val networkCallbackRegistered = AtomicBoolean(false)
    private val dynamicTriggerReceiverRegistered = AtomicBoolean(false)
    @Volatile
    private var dynamicTriggerReceiver: BroadcastReceiver? = null

    /**
     * Beta.13 pemicu dinamis saat proses hidup: POWER_CONNECTED,
     * USER_PRESENT, SCREEN_ON tidak dikirim ke manifest receiver sejak
     * Android 8, jadi didaftarkan dinamis di sini dan diarahkan ke
     * gerbang pemicu bersama. Saat proses mati, jalur charging
     * JobScheduler/WorkManager + USER_UNLOCKED manifest yang menutup.
     */
    fun registerDynamicTriggerReceiver() {
        if (!dynamicTriggerReceiverRegistered.compareAndSet(false, true)) return
        runCatching {
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context?, intent: Intent?) {
                    val action = intent?.action ?: return
                    BackupSyncWorker.enqueueTriggerScanAndQueue(
                        appContext, "DYNAMIC:$action"
                    )
                    if (action == Intent.ACTION_POWER_CONNECTED) {
                        MediaTriggerJobService.scheduleNativeRecoveryJobs(
                            appContext, autoBackupEnabled = true
                        )
                        BackupSyncWorker.scheduleChargingTriggerWork(appContext)
                    }
                }
            }
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_POWER_CONNECTED)
                addAction(Intent.ACTION_USER_PRESENT)
                addAction(Intent.ACTION_SCREEN_ON)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                appContext.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                @Suppress("UnspecifiedRegisterReceiverFlag")
                appContext.registerReceiver(receiver, filter)
            }
            dynamicTriggerReceiver = receiver
        }.onFailure {
            dynamicTriggerReceiverRegistered.set(false)
        }
    }

    fun unregisterDynamicTriggerReceiver() {
        val receiver = dynamicTriggerReceiver ?: return
        dynamicTriggerReceiver = null
        dynamicTriggerReceiverRegistered.set(false)
        runCatching { appContext.unregisterReceiver(receiver) }
    }

    @field:Volatile
    var isDatabaseInitialized: Boolean = false
        get() = field || testDaoOverride != null
        private set

    @field:Volatile
    var isOrchestratorInitialized: Boolean = false
        get() = field || testOrchestratorOverride != null
        private set

    @field:Volatile
    var isMediaScannerInitialized: Boolean = false
        get() = field || testMediaScannerOverride != null
        private set

    @Volatile
    var isTokenStoreInitialized: Boolean = false
        private set

    @Volatile
    var isMusicEngineInitialized: Boolean = false
        private set

    val database: BackupDatabase by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        BackupDatabase.getInstance(appContext).also {
            isDatabaseInitialized = true
        }
    }

    private val defaultDao: BackupDao by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        database.backupDao()
    }

    val dao: BackupDao
        get() = testDaoOverride ?: defaultDao

    private val defaultPreferences: AppPreferencesRepository by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        AppPreferencesRepository(appContext)
    }

    val preferences: AppPreferencesRepository
        get() = testPreferencesOverride ?: defaultPreferences

    val tokenStore: SecureTokenStore by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        SecureTokenStore(appContext).also {
            isTokenStoreInitialized = true
        }
    }

    val networkPolicyManager: NetworkPolicyManager by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        NetworkPolicyManager(appContext)
    }

    val backupClient: TelegramBackupClient by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        TelegramBackupClient()
    }

    val loggingClient: TelegramLoggingClient by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        TelegramLoggingClient()
    }

    val notificationClient: TelegramNotificationClient by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        TelegramNotificationClient()
    }

    val pairingManager: TelegramPairingManager by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        TelegramPairingManager(
            tokenStore = tokenStore,
            backupClient = backupClient,
            loggingClient = loggingClient,
            notificationClient = notificationClient
        )
    }

    val logger: ActivityLogger by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        ActivityLogger(
            dao = defaultDao,
            tokenStore = tokenStore,
            preferences = defaultPreferences,
            loggingClient = loggingClient
        )
    }

    @Volatile
    private var scheduledCatalogSaveJob: kotlinx.coroutines.Job? = null

    val catalogManager: BackupCatalogManager by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        BackupCatalogManager(
            context = appContext,
            dao = defaultDao,
            tokenStore = tokenStore,
            preferences = defaultPreferences,
            backupClient = backupClient,
            logger = logger
        )
    }

    private val defaultOrchestrator: BackupAndRestoreOrchestrator by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        BackupAndRestoreOrchestrator(
            context = appContext,
            dao = defaultDao,
            tokenStore = tokenStore,
            preferences = defaultPreferences,
            networkPolicyManager = networkPolicyManager,
            backupClient = backupClient,
            logger = logger
        ).also { orch ->
            isOrchestratorInitialized = true
            orch.onBackupItemCompleted = {
                // Beta.8: cache ringkasan scanner basi setelah upload selesai.
                if (isMediaScannerInitialized) {
                    runCatching { mediaScanner.invalidateSummaryMapCache() }
                }
                if (Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) {
                    catalogManager.savePersistentCatalogLocally()
                } else {
                    val cur = scheduledCatalogSaveJob
                    if (cur == null || !cur.isActive) {
                        scheduledCatalogSaveJob = engineScope.launch {
                            kotlinx.coroutines.delay(4_000L)
                            runCatching { catalogManager.savePersistentCatalogLocally() }
                        }
                    }
                }
            }
        }
    }

    val orchestrator: BackupAndRestoreOrchestrator
        get() = testOrchestratorOverride?.also { isOrchestratorInitialized = true } ?: defaultOrchestrator

    private val defaultMediaScanner: MediaDetectionAndScanner by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        MediaDetectionAndScanner(
            context = appContext,
            dao = defaultDao,
            preferences = defaultPreferences,
            orchestrator = defaultOrchestrator,
            logger = logger
        ).also {
            isMediaScannerInitialized = true
        }
    }

    val mediaScanner: MediaDetectionAndScanner
        get() = testMediaScannerOverride?.also { isMediaScannerInitialized = true } ?: defaultMediaScanner

    val scanCoordinator: com.example.backup.ScanCoordinator
        get() = mediaScanner.scanCoordinator

    val musicEngine: com.example.media.BackgroundMusicEngine by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        com.example.media.BackgroundMusicEngine(
            context = appContext,
            orchestratorProvider = { orchestrator },
            engineScope = engineScope,
            isOnlineProvider = { networkPolicyManager.getActiveNetworkSnapshot().isConnected }
        ).also { engine ->
            isMusicEngineInitialized = true
            val snapshot = preferences.getCachedSnapshot()
            engine.restoreSessionIfNeeded()
            engine.applyEqualizerSettings(
                snapshot.eqEnabled,
                snapshot.eqBandLevelsMb,
                snapshot.eqBassBoostMb,
                snapshot.eqTrebleBoostMb,
                snapshot.eqPreampGainMb
            )
        }
    }

    /**
     * Menangani tekanan memori OS (onTrimMemory / onLowMemory) agar aplikasi tidak di-kill oleh LMKD
     * saat berada di background atau saat memproses banyak file.
     */
    fun onTrimMemory(level: Int) {
        IntegrityChecker.onTrimMemorySignal(level)
        com.example.ui.screens.CollectionCoverMemoryCache.trimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW ||
            level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN
        ) {
            com.example.backup.UniversalFileFormatResolver.clearCache()
        }
        runCatching {
            coil.Coil.imageLoader(appContext).memoryCache?.trimMemory(level)
        }
        if (isMediaScannerInitialized) {
            mediaScanner.trimTransientMemoryCaches()
        }
        if (isOrchestratorInitialized) {
            orchestrator.onTrimMemory(level)
        }
        SystemDiagnosticTracker.recordMemoryTrimEvent(
            context = appContext,
            level = level,
            componentName = "ServiceLocator"
        )
    }

    /**
     * Menghidupkan mesin pemantau & pencadangan otomatis di latar belakang pada Dispatchers.IO:
     * 1. Memulihkan item yang sebelumnya tertunda/terputus saat proses backup (UPLOADING/PARTIAL/QUEUED).
     * 2. Mendaftarkan ContentObserver & pemantau perubahan untuk mendeteksi file baru dan file belum di-backup.
     * 3. Mendaftarkan pemantau perubahan jaringan (sekali saja) agar antrean otomatis lanjut saat internet/Wi-Fi tersambung.
     * 4. Menjadwalkan WorkManager periodik & ContentUriTrigger MediaStore tingkat OS.
     */
    fun startBackgroundAutoBackupEngine(
        triggerRecoveryScan: Boolean = BackupForegroundService.isAppProcessInForeground(appContext),
        startupDelayMs: Long = 0L
    ) {
        // Beta.16 UI terlebih dahulu: panggilan dari Application/ViewModel/
        // Activity dijadwalkan setelah frame pertama. Panggilan latar
        // belakang kritis (delay 0, mis. boot receiver) membatalkan jadwal
        // dan langsung berjalan.
        if (startupDelayMs > 0L &&
            !Build.FINGERPRINT.equals("robolectric", ignoreCase = true) &&
            !engineStarted.get()
        ) {
            if (engineStartScheduled.compareAndSet(false, true)) {
                engineStartJob = engineScope.launch {
                    delay(startupDelayMs)
                    engineStartScheduled.set(false)
                    engineStartJob = null
                    startBackgroundAutoBackupEngine(
                        triggerRecoveryScan = triggerRecoveryScan,
                        startupDelayMs = 0L
                    )
                }
            }
            return
        }
        if (startupDelayMs == 0L) {
            engineStartJob?.cancel()
            engineStartJob = null
            engineStartScheduled.set(false)
        }
        if (!Build.FINGERPRINT.equals("robolectric", ignoreCase = true) &&
            !UserManagerCompat.isUserUnlocked(appContext)
        ) {
            // Belum bisa menyentuh storage terenkripsi, tetapi pendaftaran
            // pemulihan tidak boleh hilang: pasang watchdog dan biarkan
            // engineStarted belum terkonsumsi agar percobaan berikutnya jalan.
            com.example.worker.BootRecoveryReceiver.scheduleWatchdogAlarm(appContext, delayMs = 2 * 60_000L)
            return
        }
        // Beta.15 pengaman ANR: ikat ulang listener notifikasi asinkron,
        // sekali per proses, tidak sinkron di main thread tiap start.
        if (listenerRebindAttempted.compareAndSet(false, true)) {
            engineScope.launch {
                runCatching {
                    com.example.notification.NotificationForwardingListener
                        .requestRebindIfEnabled(appContext)
                }
            }
        }
        if (!engineStarted.compareAndSet(false, true)) {
            // Jika mesin sudah hidup, pastikan observer tetap aktif dan jalankan recovery scan saat app kembali ke foreground
            engineScope.launch {
                runCatching {
                    val settings = preferences.getSnapshot()
                    if (settings.autoBackupEnabled) {
                        mediaScanner.registerObserversIfNeeded()
                        mediaScanner.startContinuousBackgroundWatch()
                        if (triggerRecoveryScan) {
                            mediaScanner.requestMediaScan(
                                source = com.example.backup.ScanTriggerSource.RECOVERY
                            )
                            val hasSafFolders = runCatching {
                                dao.getEnabledMonitoredFolders().isNotEmpty()
                            }.getOrDefault(false)
                            if (hasSafFolders) {
                                mediaScanner.requestSafScan(
                                    source = com.example.backup.ScanTriggerSource.RECOVERY
                                )
                            }
                            if (orchestrator.hasEligibleTransferWork(isManualTrigger = false)) {
                                orchestrator.triggerQueueProcessing(isManualTrigger = false)
                            }
                        }
                    }
                }
            }
            return
        }

        engineScope.launch {
            runCatching {
                registerDynamicTriggerReceiver()
                if (networkCallbackRegistered.compareAndSet(false, true)) {
                    networkPolicyManager.registerNetworkChangeCallback {
                        engineScope.launch {
                            runCatching {
                                dao.resetUnforwardedLogRetries()
                                logger.flushPendingLogsToTelegram()
                                val snap = preferences.getSnapshot()
                                if (snap.autoBackupEnabled) {
                                    BackupSyncWorker.ensurePersistentSchedulesRegistered(
                                        context = appContext,
                                        autoBackupEnabled = true,
                                        policyMode = snap.networkPolicy,
                                        triggerSource = "NetworkCallback.onAvailable"
                                    )
                                    // Beta.13: jaringan tersedia = pemicu
                                    // bangun juga (scan + antrean, dedup).
                                    BackupSyncWorker.enqueueTriggerScanAndQueue(
                                        appContext, "NETWORK_AVAILABLE"
                                    )
                                    if (orchestrator.hasRunnablePendingItems(isManualTrigger = false)) {
                                        orchestrator.triggerQueueProcessing(isManualTrigger = false)
                                    }
                                }
                            }
                        }
                    }
                }
                // Beta.15 pengaman ANR: kerja berat non-kritis (purge,
                // flush log, restore katalog, dedup antrean) ditunda
                // sampai UI sempat tampil dan dijalankan terpisah agar
                // tidak berebut CPU/disk/lock SQLite dengan frame pertama.
                engineScope.launch {
                    runCatching {
                        kotlinx.coroutines.delay(ENGINE_HEAVY_STEP_DELAY_MS)
                        dao.purgeRoutineNoisyDiagnostics()
                        dao.pruneOldDiagnostics()
                        dao.pruneOldLogs()
                        dao.resetUnforwardedLogRetries()
                        logger.flushPendingLogsToTelegram()
                        catalogManager.autoRestorePersistentCatalogIfEmpty()
                        orchestrator.deduplicateQueueItemsIfNeeded()
                    }
                }
                val recoveredCount = orchestrator.recoverInterruptedJobsIfNeeded(
                    triggerSource = if (triggerRecoveryScan) "ENGINE_START_FG" else "ENGINE_START_BG"
                )
                val settings = preferences.getSnapshot()
                BackupSyncWorker.ensurePersistentSchedulesRegistered(
                    context = appContext,
                    autoBackupEnabled = settings.autoBackupEnabled,
                    policyMode = settings.networkPolicy,
                    triggerSource = "ServiceLocator.startBackgroundAutoBackupEngine"
                )
                if (settings.autoBackupEnabled) {
                    mediaScanner.registerObserversIfNeeded()
                    mediaScanner.startContinuousBackgroundWatch()
                    if (!Build.FINGERPRINT.equals("robolectric", ignoreCase = true) &&
                        settings.standby24x7Enabled
                    ) {
                        BackupForegroundService.startStandbyWatchService(appContext)
                    }
                    if (triggerRecoveryScan) {
                        mediaScanner.requestMediaScan(
                            source = com.example.backup.ScanTriggerSource.RECOVERY
                        )
                        if (orchestrator.hasEligibleTransferWork(isManualTrigger = false)) {
                            orchestrator.triggerQueueProcessing(isManualTrigger = false)
                        }
                    } else {
                        val hasPendingRunnable = recoveredCount > 0 ||
                            orchestrator.hasRunnablePendingItems(isManualTrigger = false)
                        val staleReconcile = settings.lastReconciliationAt <= 0L ||
                            (System.currentTimeMillis() - settings.lastReconciliationAt) >= 15 * 60_000L
                        val newlyDetectedExits = runCatching {
                            SystemDiagnosticTracker.inspectAndRecordProcessExits(appContext)
                        }.getOrDefault(emptyList())
                        val nowKillCheckMs = System.currentTimeMillis()
                        val newlyDetectedGenuineKill = newlyDetectedExits.any { rec ->
                            SystemDiagnosticTracker.isGenuineKillExitRecord(rec) &&
                                (nowKillCheckMs - rec.timestampMillis) in 0L..(12 * 60 * 60_000L)
                        }
                        val hasDirtyEvents = BackupSyncWorker.hasPendingDirtyEvents(appContext)
                        val hasSafFolders = runCatching {
                            dao.getEnabledMonitoredFolders().isNotEmpty()
                        }.getOrDefault(false)
                        val shouldRunRecoveryScan = staleReconcile || hasPendingRunnable || newlyDetectedGenuineKill || hasDirtyEvents
                        if (shouldRunRecoveryScan) {
                            BackupSyncWorker.enqueueMediaEventScan(
                                context = appContext,
                                changedUris = emptyList(),
                                triggerSource = "BG_ENGINE_COLD_RECOVERY"
                            )
                            if (hasSafFolders) {
                                BackupSyncWorker.enqueueSafReconciliation(
                                    context = appContext,
                                    treeUri = null,
                                    triggerSource = "BG_ENGINE_COLD_RECOVERY"
                                )
                            }
                        }
                        if (hasPendingRunnable) {
                            BackupSyncWorker.enqueuePendingRecoveryWork(
                                context = appContext,
                                policyMode = settings.networkPolicy,
                                triggerSource = "BG_ENGINE_COLD_RECOVERY"
                            )
                        }
                        if (!BackupForegroundService.isAppProcessInForeground(appContext) &&
                            (recoveredCount > 0 || hasPendingRunnable || newlyDetectedGenuineKill)
                        ) {
                            val pendingCount = runCatching { dao.getPendingItemsForWorker().size }.getOrDefault(0)
                            val detailMsg = when {
                                recoveredCount > 0 ->
                                    tr("Aplikasi bangkit di latar belakang, memulihkan $recoveredCount antrean & memindai file baru ($pendingCount menunggu).", "The app woke up in the background, recovering $recoveredCount queued items & scanning for new files ($pendingCount waiting).")
                                hasPendingRunnable ->
                                    tr("Aplikasi aktif kembali di latar belakang, memindai file baru & melanjutkan $pendingCount antrean backup.", "The app is active again in the background, scanning for new files & resuming $pendingCount queued backups.")
                                else ->
                                    tr("Auto-Recovery memulihkan pemantau & memindai file baru yang terlewat di latar belakang.", "Auto-Recovery restored the watcher & scanned for missed new files in the background.")
                            }
                            BackupForegroundService.postTransientAutoRecoveryNotification(
                                context = appContext,
                                triggerSource = "BG_ENGINE_COLD_RECOVERY",
                                title = tr("Auto-Recovery Aktif • Aplikasi Tetap Hidup", "Auto-Recovery Active • App Still Running"),
                                content = detailMsg,
                                recoveredCount = recoveredCount,
                                pendingCount = pendingCount,
                                bypassCooldown = recoveredCount > 0 || newlyDetectedGenuineKill
                            )
                        }
                    }
                    logger.flushPendingLogsToTelegram()
                }
            }
        }
    }

    /**
     * Dipanggil saat MainActivity berpindah ke background (onStop) menggunakan shared engineScope
     * tanpa membuat CoroutineScope baru dan tanpa menyalakan Foreground Service jika tidak ada transfer aktif.
     */
    fun onAppMovedToBackground() {
        // Beta.12: lepas cache UI/scan begitu ke latar belakang agar
        // proses siaga tidak membawa memori Koleksi berjam-jam.
        runCatching { onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) }
        engineScope.launch {
            runCatching {
                val snap = preferences.getSnapshot()
                if (snap.autoBackupEnabled) {
                    BackupSyncWorker.ensurePersistentSchedulesRegistered(
                        context = appContext,
                        autoBackupEnabled = true,
                        policyMode = snap.networkPolicy,
                        triggerSource = "ServiceLocator.onAppMovedToBackground"
                    )
                    MediaTriggerJobService.scheduleNativeRecoveryJobs(appContext, autoBackupEnabled = true)
                    if (!BootRecoveryReceiver.hasActiveWatchdogAlarm(appContext)) {
                        BootRecoveryReceiver.scheduleWatchdogAlarm(appContext)
                    }
                    mediaScanner.registerObserversIfNeeded()
                    mediaScanner.startContinuousBackgroundWatch()
                    if (!Build.FINGERPRINT.equals("robolectric", ignoreCase = true) &&
                        snap.standby24x7Enabled
                    ) {
                        BackupForegroundService.startStandbyWatchService(appContext)
                    }
                    if (orchestrator.hasEligibleTransferWork(isManualTrigger = false)) {
                        orchestrator.triggerQueueProcessing(isManualTrigger = false)
                    }
                }
            }
        }
    }

    companion object {
        /** Jeda kerja berat engine agar frame pertama UI tampil dulu. */
        const val ENGINE_HEAVY_STEP_DELAY_MS = 4_000L

        /** Beta.16: engine dimulai setelah UI sempat tampil. */
        const val ENGINE_UI_START_DELAY_MS = 5_000L

        @Volatile
        private var INSTANCE: ServiceLocator? = null

        @Volatile
        internal var testDaoOverride: BackupDao? = null

        @Volatile
        internal var testPreferencesOverride: AppPreferencesRepository? = null

        @Volatile
        internal var testOrchestratorOverride: BackupAndRestoreOrchestrator? = null

        @Volatile
        internal var testMediaScannerOverride: MediaDetectionAndScanner? = null

        fun setTestOverrides(
            dao: BackupDao? = null,
            preferences: AppPreferencesRepository? = null,
            orchestrator: BackupAndRestoreOrchestrator? = null,
            mediaScanner: MediaDetectionAndScanner? = null
        ) {
            testDaoOverride = dao
            testPreferencesOverride = preferences
            testOrchestratorOverride = orchestrator
            testMediaScannerOverride = mediaScanner
            INSTANCE?.apply {
                if (dao != null) isDatabaseInitialized = true
                if (orchestrator != null) isOrchestratorInitialized = true
                if (mediaScanner != null) isMediaScannerInitialized = true
            }
        }

        fun clearTestOverrides() {
            INSTANCE?.engineScope?.coroutineContext?.cancelChildren()
            INSTANCE = null
            testDaoOverride = null
            testPreferencesOverride = null
            testOrchestratorOverride = null
            testMediaScannerOverride = null
        }

        fun getInstance(context: Context): ServiceLocator {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: ServiceLocator(context).also { INSTANCE = it }
            }
        }
    }
}

