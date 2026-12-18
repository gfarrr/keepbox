package com.example

import android.app.NotificationManager
import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.example.backup.BackupAndRestoreOrchestrator
import com.example.backup.MediaDetectionAndScanner
import com.example.backup.IntegrityChecker
import com.example.backup.ScanPriority
import com.example.backup.ScanRequest
import com.example.backup.ScanTriggerSource
import com.example.backup.ScanType
import com.example.data.db.BackupCategory
import com.example.data.db.BackupDatabase
import com.example.data.db.BackupItemEntity
import com.example.data.db.JobStatus
import com.example.data.db.MonitoredFolderEntity
import com.example.data.prefs.AppPreferencesRepository
import com.example.data.prefs.MediaStoreVolumeCheckpoint
import com.example.data.prefs.NetworkPolicyMode
import com.example.data.prefs.UploadSpeedMode
import com.example.logging.ActivityLogger
import com.example.network.NetworkPolicyManager
import com.example.network.PairingStepResult
import com.example.network.TelegramApiResult
import com.example.network.TelegramBackupClient
import com.example.network.TelegramDocumentReceipt
import com.example.network.TelegramPairingManager
import com.example.notification.NotificationForwarder
import com.example.security.BotConfigStatus
import com.example.security.BotRole
import com.example.security.VerifiedBotConfig
import com.example.security.SecureTokenStore
import com.example.worker.BackupForegroundService
import com.example.worker.BackupSyncWorker
import com.example.worker.BootRecoveryReceiver
import com.example.worker.MediaTriggerJobService
import com.example.worker.SystemDiagnosticTracker
import java.io.File
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BackgroundAutoBackupRegressionTest {

    private lateinit var context: Context
    private lateinit var db: BackupDatabase
    private lateinit var tokenStore: SecureTokenStore
    private lateinit var prefs: AppPreferencesRepository
    private lateinit var fakeBackupClient: Stage3FakeTelegramBackupClient
    private lateinit var fakeLoggingClient: Stage3FakeTelegramLoggingClient
    private lateinit var pairing: TelegramPairingManager
    private lateinit var logger: ActivityLogger
    private lateinit var orchestrator: BackupAndRestoreOrchestrator
    private lateinit var scanner: MediaDetectionAndScanner
    private lateinit var tempRootDir: File

    private val validToken = "123456789:AAH_bg_regression_token_1234567890"
    private val chatId = 987654321L

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        BackupSyncWorker.getWorkManagerSafe(context)
        BackupSyncWorker.resetSchedulerStateForTesting(context)
        BackupForegroundService.resetDiagnosticsForTesting(context)
        SystemDiagnosticTracker.clearAll()

        tempRootDir = File(context.cacheDir, "bg_regression_${System.nanoTime()}").apply { mkdirs() }
        Stage3FakeMediaStoreProvider.reset(tempRootDir)
        Stage3FakeSafDocumentsProvider.reset(tempRootDir)
        Robolectric.setupContentProvider(Stage3FakeMediaStoreProvider::class.java, "media")
        Robolectric.setupContentProvider(Stage3FakeSafDocumentsProvider::class.java, Stage3FakeSafDocumentsProvider.AUTHORITY)

        db = Room.inMemoryDatabaseBuilder(context, BackupDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        tokenStore = SecureTokenStore(context).apply {
            clearBackupBotConfig()
            clearLoggingBotConfig()
        }
        prefs = AppPreferencesRepository(context)
        prefs.resetSafScanThrottleForTesting()
        runBlocking {
            prefs.setAutoBackupEnabled(true)
            prefs.setCategoryEnabled(photos = true, videos = false, documents = false)
            prefs.setNetworkPolicy(NetworkPolicyMode.WIFI_AND_CELLULAR)
            prefs.setUploadSpeedMode(UploadSpeedMode.CEPAT)
            prefs.setMaxConcurrentUploads(1)
            prefs.resetMediaStoreCheckpoint("external_primary")
            prefs.updatePersistedPendingMediaUris(emptySet())
            prefs.setPersistedDirtyMediaEvent(false)
            prefs.updatePersistedDirtySafTrees(emptySet())
        }
        fakeBackupClient = Stage3FakeTelegramBackupClient()
        fakeLoggingClient = Stage3FakeTelegramLoggingClient()
        pairing = TelegramPairingManager(tokenStore, fakeBackupClient, fakeLoggingClient)
        logger = ActivityLogger(db.backupDao(), tokenStore, prefs, fakeLoggingClient)
        orchestrator = BackupAndRestoreOrchestrator(
            context = context,
            dao = db.backupDao(),
            tokenStore = tokenStore,
            preferences = prefs,
            networkPolicyManager = NetworkPolicyManager(context),
            backupClient = fakeBackupClient,
            logger = logger,
            delayProvider = { _ -> }
        )
        scanner = MediaDetectionAndScanner(
            context = context,
            dao = db.backupDao(),
            preferences = prefs,
            orchestrator = orchestrator,
            logger = logger
        )
        scanner.customMediaStoreVersionProvider = { "v1" }
        scanner.customMediaStoreGenerationProvider = null
        ServiceLocator.setTestOverrides(
            dao = db.backupDao(),
            preferences = prefs,
            orchestrator = orchestrator,
            mediaScanner = scanner
        )

        runBlocking {
            val res = pairing.verifyConfiguredTarget(validToken, chatId.toString(), isForBackupBot = true)
            assertTrue(res is PairingStepResult.TargetVerifiedSuccess)
        }
    }

    @After
    fun tearDown() {
        scanner.stopContinuousBackgroundWatch()
        BackupSyncWorker.resetSchedulerStateForTesting(context)
        ServiceLocator.clearTestOverrides()
        BackupForegroundService.resetDiagnosticsForTesting(context)
        db.close()
        tokenStore.clearBackupBotConfig()
        tokenStore.clearLoggingBotConfig()
        tempRootDir.deleteRecursively()
    }

    @Test
    fun `test 1 - enqueueMediaEventScan uses separate unique work without being dropped by armed ContentUriTrigger and cancels both when disabled`() {
        val wm = WorkManager.getInstance(context)
        BackupSyncWorker.ensurePersistentSchedulesRegistered(
            context = context,
            autoBackupEnabled = true,
            policyMode = NetworkPolicyMode.WIFI_AND_CELLULAR,
            triggerSource = "RegressionTest"
        )

        val uriTriggerWorks = wm.getWorkInfosForUniqueWork(BackupSyncWorker.WORK_MEDIA_EVENT)
            .get(5, TimeUnit.SECONDS)
        assertEquals(1, uriTriggerWorks.size)
        assertEquals(WorkInfo.State.ENQUEUED, uriTriggerWorks.first().state)

        // Immediate media event scan MUST enqueue on WORK_MEDIA_IMMEDIATE_SCAN even while WORK_MEDIA_EVENT is ENQUEUED
        BackupSyncWorker.enqueueMediaEventScan(
            context = context,
            changedUris = listOf(Uri.parse("content://media/external/images/media/7001")),
            triggerSource = "ImmediateEventTest"
        )

        val immediateWorks = wm.getWorkInfosForUniqueWork(BackupSyncWorker.WORK_MEDIA_IMMEDIATE_SCAN)
            .get(5, TimeUnit.SECONDS)
        assertEquals(1, immediateWorks.size)
        assertEquals(WorkInfo.State.ENQUEUED, immediateWorks.first().state)

        // Disabling autoBackup must cancel both WORK_MEDIA_EVENT and WORK_MEDIA_IMMEDIATE_SCAN
        BackupSyncWorker.scheduleOrUpdatePeriodicWork(
            context = context,
            autoBackupEnabled = false,
            policyMode = NetworkPolicyMode.WIFI_AND_CELLULAR,
            triggerSource = "DisableTest"
        )
        val afterDisableTrigger = wm.getWorkInfosForUniqueWork(BackupSyncWorker.WORK_MEDIA_EVENT)
            .get(5, TimeUnit.SECONDS)
        val afterDisableImmediate = wm.getWorkInfosForUniqueWork(BackupSyncWorker.WORK_MEDIA_IMMEDIATE_SCAN)
            .get(5, TimeUnit.SECONDS)
        assertTrue(afterDisableTrigger.isEmpty() || afterDisableTrigger.all { it.state == WorkInfo.State.CANCELLED })
        assertTrue(afterDisableImmediate.isEmpty() || afterDisableImmediate.all { it.state == WorkInfo.State.CANCELLED })
    }

    @Test
    fun `test 2 - IS_PENDING file in background schedules bounded follow-up, preserves watermark, uploads on second pass, and leaves no sticky ongoing standby notification`() = runBlocking {
        // Older committed baseline photo
        Stage3FakeMediaStoreProvider.addMediaRow(
            id = 5000L,
            displayName = "baseline_5000.jpg",
            mimeType = "image/jpeg",
            sizeBytes = 4096L,
            dateAddedSec = 1_700_000_000L,
            generationAdded = 50L,
            isPending = 0,
            createDiskFile = true
        )
        // New photo captured while IS_PENDING = 1
        Stage3FakeMediaStoreProvider.addMediaRow(
            id = 5001L,
            displayName = "camera_capture_5001.jpg",
            mimeType = "image/jpeg",
            sizeBytes = 0L,
            dateAddedSec = 1_700_000_010L,
            generationAdded = 51L,
            isPending = 1,
            createDiskFile = true
        )

        // First background media event worker pass hits IS_PENDING = 1
        val pass1 = BackupSyncWorker.executeMediaEventWorkerPass(
            context = context,
            workId = "bg-pass-1",
            runAttemptCount = 0,
            triggeredUris = listOf(MediaStore.Images.Media.EXTERNAL_CONTENT_URI),
            triggerSource = "CONTENT_URI_TRIGGER"
        )
        assertEquals(ListenableWorker.Result.success(), pass1)

        // Watermark must stop at 5000 / gen 50 so 5001 is NOT skipped when it commits
        val checkpointAfterPending = prefs.getMediaStoreCheckpoint("external_primary#images")
        assertEquals(5000L, checkpointAfterPending.lastMaxMediaId)
        assertEquals(50L, checkpointAfterPending.lastGenerationAdded)

        // Bounded IS_PENDING follow-up work must be scheduled on WORK_MEDIA_IMMEDIATE_SCAN
        val wm = WorkManager.getInstance(context)
        val followUps = wm.getWorkInfosForUniqueWork(BackupSyncWorker.WORK_MEDIA_IMMEDIATE_SCAN)
            .get(5, TimeUnit.SECONDS)
        assertEquals(1, followUps.size)
        assertEquals(WorkInfo.State.ENQUEUED, followUps.first().state)

        // Camera finishes writing IS_PENDING -> 0
        Stage3FakeMediaStoreProvider.updatePendingFlag(id = 5001L, isPending = 0, newSizeBytes = 12_288L)

        // Simulated follow-up execution (attempt = 0 -> finished upload)
        val pass2 = BackupSyncWorker.executeMediaEventWorkerPass(
            context = context,
            workId = "bg-pass-2",
            runAttemptCount = 0,
            triggeredUris = emptyList(),
            triggerSource = "IS_PENDING_FOLLOWUP",
            pendingWriteAttempt = 0
        )
        assertEquals(ListenableWorker.Result.success(), pass2)

        val recoveryResult = BackupSyncWorker.executePendingRecoveryWorkerPass(
            context = context,
            workId = "bg-upload-pass",
            runAttemptCount = 0,
            triggerSource = "BACKGROUND_UPLOAD"
        )
        assertEquals(ListenableWorker.Result.success(), recoveryResult)

        // Both photos must now be COMPLETED in DB without opening MainActivity
        val item5000 = db.backupDao().findAnyByUri("content://media/external/images/media/5000")
        val item5001 = db.backupDao().findAnyByUri("content://media/external/images/media/5001")
        assertNotNull(item5000)
        assertNotNull(item5001)
        assertEquals(JobStatus.COMPLETED.name, item5000?.status)
        assertEquals(JobStatus.COMPLETED.name, item5001?.status)

        // Standby notification (4109) must NOT remain stuck active after idle completion
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val activeIds = shadowOf(nm).allNotifications.map { it.extras }
        assertFalse(BackupForegroundService.isStandbyNotificationActiveInSystem(context))
        assertTrue(activeIds.isNotEmpty() || !BackupForegroundService.isServiceCurrentlyForeground)
        assertFalse(BackupForegroundService.isServiceCurrentlyForeground)
    }

    @Test
    fun `test 3 - unbaselined device with 2300 existing photos detects newest newly added photos first without truncation`() = runBlocking {
        // 2,300 old photos already in MediaStore with initialBaselineEstablished = false
        for (i in 1..2300) {
            val id = i.toLong()
            Stage3FakeMediaStoreProvider.addMediaRow(
                id = id,
                displayName = "archive_photo_$i.jpg",
                mimeType = "image/jpeg",
                sizeBytes = 2048L,
                dateAddedSec = 1_690_000_000L + i,
                generationAdded = id,
                isPending = 0,
                createDiskFile = false
            )
        }
        // 3 brand new photos taken at the very top (IDs 2301..2303)
        for (i in 2301..2303) {
            val id = i.toLong()
            Stage3FakeMediaStoreProvider.addMediaRow(
                id = id,
                displayName = "brand_new_shot_$i.jpg",
                mimeType = "image/jpeg",
                sizeBytes = 6144L,
                dateAddedSec = 1_710_000_000L + i,
                generationAdded = id,
                isPending = 0,
                createDiskFile = true
            )
        }

        val result = scanner.scanCoordinator.submitScanAndAwait(
            ScanRequest(
                type = ScanType.MEDIASTORE_FAST,
                source = ScanTriggerSource.WORK_MANAGER,
                priority = ScanPriority.NEW_FILE_EVENT,
                changedUris = setOf(MediaStore.Images.Media.EXTERNAL_CONTENT_URI.toString())
            )
        )

        assertEquals("SUCCESS", result.status)
        for (i in 2301..2303) {
            val queued = db.backupDao().findAnyByUri("content://media/external/images/media/$i")
            assertNotNull("Brand new item $i must NOT be truncated behind 2300 old photos", queued)
        }
        val checkpoint = prefs.getMediaStoreCheckpoint("external_primary#images")
        assertTrue("Initial baseline must be established after scanning top window", checkpoint.initialBaselineEstablished)
        assertEquals(2303L, checkpoint.lastMaxMediaId)
    }

    @Test
    fun `test 4 - transient bot health downgrade when verified earlier self-heals automatically during background pass`() = runBlocking {
        // Simulate temporary network hiccup earlier that set lastCheckOk = false while keeping verifiedAt > 0
        tokenStore.updateBotHealthStatus(
            isBackupBot = true,
            isOk = false,
            errorMessage = "Temporary timeout",
            explicitStatus = BotConfigStatus.GAGAL
        )
        assertFalse(orchestrator.isBackupBotReadyForAutoDispatch())
        assertTrue(orchestrator.canAttemptAutoDispatchOrSelfHeal())

        Stage3FakeMediaStoreProvider.addMediaRow(
            id = 8801L,
            displayName = "bg_self_heal_8801.jpg",
            mimeType = "image/jpeg",
            sizeBytes = 5120L,
            dateAddedSec = 1_710_000_500L,
            generationAdded = 88L,
            isPending = 0,
            createDiskFile = true
        )

        val workerRes = BackupSyncWorker.executeMediaEventWorkerPass(
            context = context,
            workId = "self-heal-worker",
            runAttemptCount = 0,
            triggeredUris = listOf(Uri.parse("content://media/external/images/media/8801")),
            triggerSource = "BACKGROUND_SELF_HEAL_TEST"
        )
        assertEquals(ListenableWorker.Result.success(), workerRes)

        val item = db.backupDao().findAnyByUri("content://media/external/images/media/8801")
        assertNotNull(item)
        assertEquals(JobStatus.COMPLETED.name, item?.status)
        assertTrue(orchestrator.isBackupBotReadyForAutoDispatch())
    }

    @Test
    fun `test 5 - screenshot or queued file whose stream size differs from stale metadata resyncs automatically and completes upload`() = runBlocking {
        // Case A: Screenshot recorded with stale smaller sizeBytes (2048) while actual stream on disk is larger (8192)
        Stage3FakeMediaStoreProvider.addMediaRow(
            id = 9101L,
            displayName = "Screenshot_20260401_bigger.png",
            mimeType = "image/png",
            sizeBytes = 8192L,
            dateAddedSec = 1_710_100_000L,
            generationAdded = 91L,
            isPending = 0,
            createDiskFile = true
        )
        val uriLarger = "content://media/external/images/media/9101"
        val itemLarger = BackupItemEntity(
            id = "item-screenshot-larger",
            sourceUri = uriLarger,
            displayName = "Screenshot_20260401_bigger.png",
            mimeType = "image/png",
            category = BackupCategory.PHOTO.name,
            sizeBytes = 2048L, // stale smaller size
            sha256 = "0000000000000000000000000000000000000000000000000000000000000001",
            status = JobStatus.QUEUED.name,
            totalParts = 1,
            uploadedParts = 0,
            uploadedBytes = 0L,
            botId = 101L,
            targetChatId = chatId,
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis(),
            backedUpAt = null
        )
        db.backupDao().upsertItem(itemLarger)

        // Case B: Downloaded/edited photo recorded with stale larger sizeBytes (12288) while actual stream is smaller (6144)
        Stage3FakeMediaStoreProvider.addMediaRow(
            id = 9102L,
            displayName = "Screenshot_20260401_smaller.png",
            mimeType = "image/png",
            sizeBytes = 6144L,
            dateAddedSec = 1_710_100_010L,
            generationAdded = 92L,
            isPending = 0,
            createDiskFile = true
        )
        val uriSmaller = "content://media/external/images/media/9102"
        val itemSmaller = BackupItemEntity(
            id = "item-screenshot-smaller",
            sourceUri = uriSmaller,
            displayName = "Screenshot_20260401_smaller.png",
            mimeType = "image/png",
            category = BackupCategory.PHOTO.name,
            sizeBytes = 12288L, // stale larger size
            sha256 = "0000000000000000000000000000000000000000000000000000000000000002",
            status = JobStatus.QUEUED.name,
            totalParts = 1,
            uploadedParts = 0,
            uploadedBytes = 0L,
            botId = 101L,
            targetChatId = chatId,
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis(),
            backedUpAt = null
        )
        db.backupDao().upsertItem(itemSmaller)

        orchestrator.processPendingQueue(isManualTrigger = false)

        val expectedLargerSha = IntegrityChecker.computeSha256AndSize(context, Uri.parse(uriLarger)).first
        val expectedSmallerSha = IntegrityChecker.computeSha256AndSize(context, Uri.parse(uriSmaller)).first

        val finishedLarger = db.backupDao().getItemById("item-screenshot-larger")
        assertNotNull(finishedLarger)
        assertEquals(JobStatus.COMPLETED.name, finishedLarger?.status)
        assertEquals(8192L, finishedLarger?.sizeBytes)
        assertEquals(8192L, finishedLarger?.uploadedBytes)
        assertEquals(expectedLargerSha, finishedLarger?.sha256)

        val finishedSmaller = db.backupDao().getItemById("item-screenshot-smaller")
        assertNotNull(finishedSmaller)
        assertEquals(JobStatus.COMPLETED.name, finishedSmaller?.status)
        assertEquals(6144L, finishedSmaller?.sizeBytes)
        assertEquals(6144L, finishedSmaller?.uploadedBytes)
        assertEquals(expectedSmallerSha, finishedSmaller?.sha256)
    }

    @Test
    fun `test 6 - queued file deleted while offline immediately stops as FAILED_PERMANENT without looping FileNotFoundException`() = runBlocking {
        Stage3FakeMediaStoreProvider.addMediaRow(
            id = 9201L,
            displayName = "deleted_offline_photo.jpg",
            mimeType = "image/jpeg",
            sizeBytes = 4096L,
            dateAddedSec = 1_710_200_000L,
            generationAdded = 93L,
            isPending = 0,
            createDiskFile = true
        )
        val uriStr = "content://media/external/images/media/9201"
        val item = BackupItemEntity(
            id = "item-deleted-offline",
            sourceUri = uriStr,
            displayName = "deleted_offline_photo.jpg",
            mimeType = "image/jpeg",
            category = BackupCategory.PHOTO.name,
            sizeBytes = 4096L,
            sha256 = "abc123",
            status = JobStatus.QUEUED.name,
            totalParts = 1,
            uploadedParts = 0,
            uploadedBytes = 0L,
            botId = 101L,
            targetChatId = chatId,
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis(),
            backedUpAt = null
        )
        db.backupDao().upsertItem(item)

        // Simulate user deleting the photo while device was offline before queue executes
        Stage3FakeMediaStoreProvider.removeMediaRow(9201L, deleteDiskFile = true)

        orchestrator.processPendingQueue(isManualTrigger = false)

        val updated = db.backupDao().getItemById("item-deleted-offline")
        assertNotNull(updated)
        assertEquals(JobStatus.FAILED_PERMANENT.name, updated?.status)
        assertTrue(updated?.errorPermanent == true)
        assertTrue(db.backupDao().getPendingItemsForWorker().none { it.id == "item-deleted-offline" })

        // Subsequent queue pass must keep it out of retries
        orchestrator.processPendingQueue(isManualTrigger = false)
        val afterSecondPass = db.backupDao().getItemById("item-deleted-offline")
        assertEquals(JobStatus.FAILED_PERMANENT.name, afterSecondPass?.status)
    }

    @Test
    fun `test 7 - persistent transient sendDocument exception increments retryCount and stops auto-retrying after maxRetryAttempts`() = runBlocking {
        val maxRetries = prefs.getSnapshot().uploadSpeedMode.maxRetryAttempts

        val failingClient = object : TelegramBackupClient() {
            override suspend fun getMe(token: String) = fakeBackupClient.getMe(token)
            override suspend fun getWebhookInfo(token: String) = fakeBackupClient.getWebhookInfo(token)
            override suspend fun getChat(token: String, chatId: Long) = fakeBackupClient.getChat(token, chatId)
            override suspend fun getBotMemberPermissions(token: String, chatId: Long, botUserId: Long) =
                fakeBackupClient.getBotMemberPermissions(token, chatId, botUserId)
            override suspend fun sendDocumentFile(
                token: String,
                chatId: Long,
                file: File,
                uploadFileName: String,
                mimeType: String,
                caption: String,
                onProgressBytes: (Long) -> Unit
            ): TelegramApiResult<TelegramDocumentReceipt> {
                throw java.io.IOException("Simulated transient connection reset")
            }
        }
        val failingOrchestrator = BackupAndRestoreOrchestrator(
            context = context,
            dao = db.backupDao(),
            tokenStore = tokenStore,
            preferences = prefs,
            networkPolicyManager = NetworkPolicyManager(context),
            backupClient = failingClient,
            logger = logger,
            delayProvider = { _ -> }
        )

        Stage3FakeMediaStoreProvider.addMediaRow(
            id = 9301L,
            displayName = "flaky_upload.jpg",
            mimeType = "image/jpeg",
            sizeBytes = 4096L,
            dateAddedSec = 1_710_300_000L,
            generationAdded = 94L,
            isPending = 0,
            createDiskFile = true
        )
        val item = BackupItemEntity(
            id = "item-transient-bounded",
            sourceUri = "content://media/external/images/media/9301",
            displayName = "flaky_upload.jpg",
            mimeType = "image/jpeg",
            category = BackupCategory.PHOTO.name,
            sizeBytes = 4096L,
            sha256 = "",
            status = JobStatus.QUEUED.name,
            totalParts = 1,
            uploadedParts = 0,
            uploadedBytes = 0L,
            botId = 101L,
            targetChatId = chatId,
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis(),
            backedUpAt = null,
            retryCount = (maxRetries - 2).coerceAtLeast(0)
        )
        db.backupDao().upsertItem(item)

        // Penultimate attempt -> retryCount = maxRetries - 1, status RETRY_WAIT
        failingOrchestrator.executeSingleBackupJob("item-transient-bounded", isManualTrigger = false)
        val afterPass1 = db.backupDao().getItemById("item-transient-bounded")
        assertNotNull(afterPass1)
        assertEquals(maxRetries - 1, afterPass1?.retryCount)
        assertEquals(JobStatus.RETRY_WAIT.name, afterPass1?.status)

        // Final attempt -> retryCount = maxRetries, transitions to FAILED_RETRYABLE
        failingOrchestrator.executeSingleBackupJob("item-transient-bounded", isManualTrigger = false)
        val afterPass2 = db.backupDao().getItemById("item-transient-bounded")
        assertNotNull(afterPass2)
        assertEquals(maxRetries, afterPass2?.retryCount)
        assertEquals(JobStatus.FAILED_RETRYABLE.name, afterPass2?.status)

        // Automatic background queue must NOT keep auto-retrying item once retryCount >= maxRetryAttempts
        failingOrchestrator.processPendingQueue(isManualTrigger = false)
        val afterWorkerPass = db.backupDao().getItemById("item-transient-bounded")
        assertEquals(maxRetries, afterWorkerPass?.retryCount)
        assertEquals(JobStatus.FAILED_RETRYABLE.name, afterWorkerPass?.status)
    }

    @Test
    fun `test 8 - incremental scan with 1200 modified older rows prioritizes newest photo first without truncation and updates lastReconciliationAt`() = runBlocking {
        prefs.saveMediaStoreCheckpoint(
            MediaStoreVolumeCheckpoint(
                volumeName = "external_primary",
                mediaStoreVersion = "v1",
                lastGenerationAdded = 100L,
                lastGenerationModified = 100L,
                lastDateAddedSec = 1_690_000_000L,
                lastDateModifiedSec = 1_690_000_000L,
                lastMaxMediaId = 100L,
                initialBaselineEstablished = true
            )
        )
        prefs.recordReconciliationTime(0L)
        assertEquals(0L, prefs.getSnapshot().lastReconciliationAt)

        for (i in 1..1200) {
            val id = i.toLong()
            Stage3FakeMediaStoreProvider.addMediaRow(
                id = id,
                displayName = "older_modified_$i.jpg",
                mimeType = "image/jpeg",
                sizeBytes = 2048L,
                dateAddedSec = 1_690_000_000L + i,
                generationAdded = 2000L + i,
                isPending = 0,
                createDiskFile = true
            )
        }
        // Brand-new camera capture at the very top
        Stage3FakeMediaStoreProvider.addMediaRow(
            id = 1201L,
            displayName = "IMG_20261121_221139.jpg",
            mimeType = "image/jpeg",
            sizeBytes = 8192L,
            dateAddedSec = 1_720_000_000L,
            generationAdded = 3500L,
            isPending = 0,
            createDiskFile = true
        )

        val result = scanner.scanCoordinator.submitScanAndAwait(
            ScanRequest(
                type = ScanType.MEDIASTORE_FAST,
                source = ScanTriggerSource.WORK_MANAGER,
                priority = ScanPriority.NEW_FILE_EVENT,
                changedUris = setOf(MediaStore.Images.Media.EXTERNAL_CONTENT_URI.toString())
            )
        )
        assertEquals("SUCCESS", result.status)

        val newestQueued = db.backupDao().findAnyByUri("content://media/external/images/media/1201")
        assertNotNull("Newest photo must be detected immediately rather than truncated behind 1200 older modified rows", newestQueued)
        assertTrue(
            "Fast incremental scan must update lastReconciliationAt so background wakeup does not treat state as permanently stale",
            prefs.getSnapshot().lastReconciliationAt > 0L
        )
    }

    @Test
    fun `test 9 - routine OS freezer and idle exit reasons are excluded from genuine kill classification`() {
        val now = System.currentTimeMillis()
        val freezerExit = SystemDiagnosticTracker.ProcessExitDiagnosticRecord(
            pid = 101,
            processName = "com.example",
            reasonCode = 14,
            reasonName = "REASON_FREEZER",
            subReason = "NONE",
            status = 0,
            importance = 400,
            pssKb = 10_000,
            rssKb = 20_000,
            timestampMillis = now,
            description = "frozen while idle"
        )
        val otherExit = freezerExit.copy(pid = 102, reasonCode = 13, reasonName = "REASON_OTHER", description = "cached reclaim")
        val lowMemKill = freezerExit.copy(pid = 103, reasonCode = 3, reasonName = "REASON_LOW_MEMORY", description = "oom kill")
        val userStopKill = freezerExit.copy(pid = 104, reasonCode = 11, reasonName = "REASON_USER_STOPPED", description = "force stop")

        assertFalse(SystemDiagnosticTracker.isGenuineKillExitRecord(freezerExit))
        assertFalse(SystemDiagnosticTracker.isGenuineKillExitRecord(otherExit))
        assertTrue(SystemDiagnosticTracker.isGenuineKillExitRecord(lowMemKill))
        assertTrue(SystemDiagnosticTracker.isGenuineKillExitRecord(userStopKill))
    }

    @Test
    fun `test 10 - empty CONTENT_URI_TRIGGER schedules single delayed recheck for Android 11+ hidden IS_PENDING writes`() = runBlocking {
        val wm = WorkManager.getInstance(context)
        val result = BackupSyncWorker.executeMediaEventWorkerPass(
            context = context,
            workId = "empty-hidden-pending-trigger",
            runAttemptCount = 0,
            triggeredUris = listOf(MediaStore.Images.Media.EXTERNAL_CONTENT_URI),
            triggerSource = "CONTENT_URI_TRIGGER",
            isContentUriTriggerWork = true,
            runUploadsInline = true
        )
        assertEquals(ListenableWorker.Result.success(), result)

        val immediateFollowUps = wm.getWorkInfosForUniqueWork(BackupSyncWorker.WORK_MEDIA_IMMEDIATE_SCAN)
            .get(5, TimeUnit.SECONDS)
        assertEquals(1, immediateFollowUps.size)
        assertEquals(WorkInfo.State.ENQUEUED, immediateFollowUps.first().state)
        assertTrue(BackupSyncWorker.TAG_IS_PENDING_FOLLOWUP_DELAYED in immediateFollowUps.first().tags)
    }

    @Test
    fun `test 11 - delayed RETRY_WAIT or cooldown recovery is replaced immediately when new file arrives`() = runBlocking {
        val retryItem = BackupItemEntity(
            id = "retry-wait-item",
            sourceUri = "file://${File(tempRootDir, "missing_retry.jpg").absolutePath}",
            displayName = "missing_retry.jpg",
            mimeType = "image/jpeg",
            category = BackupCategory.PHOTO.name,
            sizeBytes = 2048L,
            sha256 = "",
            status = JobStatus.RETRY_WAIT.name,
            totalParts = 1,
            uploadedParts = 0,
            uploadedBytes = 0L,
            botId = 101L,
            targetChatId = chatId,
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis(),
            backedUpAt = null,
            retryCount = 1,
            nextRetryAt = System.currentTimeMillis() + 120_000L
        )
        db.backupDao().upsertItem(retryItem)

        BackupSyncWorker.scheduleDelayedRetryRecoveryIfNeeded(
            context = context,
            fromWorkerWorkId = null,
            triggerSource = "RETRY_WAIT_TEST"
        )
        val wm = WorkManager.getInstance(context)
        val delayedInfos = wm.getWorkInfosForUniqueWork(BackupSyncWorker.WORK_PENDING_RECOVERY)
            .get(5, TimeUnit.SECONDS)
        assertEquals(1, delayedInfos.size)
        val delayedId = delayedInfos.first().id
        assertTrue(BackupSyncWorker.TAG_PENDING_RECOVERY_DELAYED in delayedInfos.first().tags)

        // New file arrives -> immediate enqueuePendingRecoveryWork must replace delayed timer rather than skipping
        val newFile = File(tempRootDir, "brand_new_urgent.jpg").apply { writeBytes(ByteArray(1024) { 3 }) }
        db.backupDao().upsertItem(
            retryItem.copy(
                id = "brand-new-queued",
                sourceUri = Uri.fromFile(newFile).toString(),
                displayName = "brand_new_urgent.jpg",
                status = JobStatus.QUEUED.name,
                retryCount = 0,
                nextRetryAt = null
            )
        )
        BackupSyncWorker.enqueuePendingRecoveryWork(
            context = context,
            triggerSource = "NEW_FILE_IMMEDIATE"
        )

        val immediateInfos = wm.getWorkInfosForUniqueWork(BackupSyncWorker.WORK_PENDING_RECOVERY)
            .get(5, TimeUnit.SECONDS)
        assertEquals(1, immediateInfos.size)
        assertTrue(
            "Delayed recovery timer must be replaced by immediate work when new item arrives",
            immediateInfos.first().id != delayedId &&
                BackupSyncWorker.TAG_PENDING_RECOVERY_DELAYED !in immediateInfos.first().tags
        )
    }

    @Test
    fun `test 12 - CONTENT_TRIGGER_EMPTY_RECHECK continues boundedly for slow hidden IS_PENDING saves`() = runBlocking {
        val wm = WorkManager.getInstance(context)
        val pass = BackupSyncWorker.executeMediaEventWorkerPass(
            context = context,
            workId = "empty-recheck-attempt-0",
            runAttemptCount = 0,
            triggeredUris = emptyList(),
            triggerSource = "CONTENT_TRIGGER_EMPTY_RECHECK(attempt=0)",
            pendingWriteAttempt = 0,
            isContentUriTriggerWork = false,
            runUploadsInline = false
        )
        assertEquals(ListenableWorker.Result.success(), pass)

        val followUps = wm.getWorkInfosForUniqueWork(BackupSyncWorker.WORK_MEDIA_IMMEDIATE_SCAN)
            .get(5, TimeUnit.SECONDS)
        assertEquals(1, followUps.size)
        assertEquals(WorkInfo.State.ENQUEUED, followUps.first().state)
        assertTrue(BackupSyncWorker.TAG_IS_PENDING_FOLLOWUP_DELAYED in followUps.first().tags)
    }

    @Test
    fun `test 13 - out-of-order IS_PENDING row behind committed row does not advance checkpoint past pending ID`() = runBlocking {
        prefs.saveMediaStoreCheckpoint(
            MediaStoreVolumeCheckpoint(
                volumeName = "external_primary",
                mediaStoreVersion = "v1",
                lastGenerationAdded = 60L,
                lastGenerationModified = 60L,
                lastDateAddedSec = 1_700_000_000L,
                lastDateModifiedSec = 1_700_000_000L,
                lastMaxMediaId = 7000L,
                initialBaselineEstablished = true
            )
        )
        // Row 7002 finishes before 7001; in DESC order 7002 is inspected first while 7001 is still IS_PENDING=1
        Stage3FakeMediaStoreProvider.addMediaRow(
            id = 7002L,
            displayName = "faster_7002.jpg",
            mimeType = "image/jpeg",
            sizeBytes = 4096L,
            dateAddedSec = 1_700_000_020L,
            generationAdded = 72L,
            isPending = 0,
            createDiskFile = true
        )
        Stage3FakeMediaStoreProvider.addMediaRow(
            id = 7001L,
            displayName = "slower_7001.jpg",
            mimeType = "image/jpeg",
            sizeBytes = 0L,
            dateAddedSec = 1_700_000_010L,
            generationAdded = 71L,
            isPending = 1,
            createDiskFile = true
        )

        val scan1 = scanner.scanCoordinator.submitScanAndAwait(
            ScanRequest(
                type = ScanType.MEDIASTORE_FAST,
                source = ScanTriggerSource.WORK_MANAGER,
                priority = ScanPriority.NEW_FILE_EVENT,
                changedUris = setOf(MediaStore.Images.Media.EXTERNAL_CONTENT_URI.toString())
            )
        )
        assertEquals(1, scan1.enqueuedCount)

        val ckpt = prefs.getMediaStoreCheckpoint("external_primary")
        assertTrue(
            "Checkpoint must stay below pending row 7001 (got maxId=${ckpt.lastMaxMediaId}, gen=${ckpt.lastGenerationAdded})",
            ckpt.lastMaxMediaId < 7001L && ckpt.lastGenerationAdded < 71L
        )
    }

    @Test
    fun `test 14 - MainBackupViewModel refreshDeviceGalleryItems immediately enqueues new unbacked candidate when auto backup is on`() = runBlocking {
        prefs.saveMediaStoreCheckpoint(
            MediaStoreVolumeCheckpoint(
                volumeName = "external_primary",
                mediaStoreVersion = "v1",
                lastGenerationAdded = 80L,
                lastGenerationModified = 80L,
                lastDateAddedSec = 1_700_000_000L,
                lastDateModifiedSec = 1_700_000_000L,
                lastMaxMediaId = 8000L,
                initialBaselineEstablished = true
            )
        )
        prefs.recordReconciliationTime(System.currentTimeMillis() - 10_000L)

        val viewModel = com.example.ui.MainBackupViewModel(context.applicationContext as android.app.Application)
        Stage3FakeMediaStoreProvider.addMediaRow(
            id = 8050L,
            displayName = "opened_app_capture_8050.jpg",
            mimeType = "image/jpeg",
            sizeBytes = 6144L,
            dateAddedSec = System.currentTimeMillis() / 1000L,
            generationAdded = 85L,
            isPending = 0,
            createDiskFile = true
        )

        viewModel.refreshDeviceGalleryItems(force = true)

        val uri8050 = "content://media/external/images/media/8050"
        val deadline = System.currentTimeMillis() + 5_000L
        var item8050: BackupItemEntity? = null
        while (System.currentTimeMillis() < deadline) {
            item8050 = db.backupDao().findAnyByUri(uri8050)
            if (item8050 != null && item8050.status != JobStatus.NOT_BACKED_UP.name) break
            kotlinx.coroutines.delay(50L)
        }
        assertNotNull("Newly visible item in Koleksi must be enqueued immediately for auto-backup", item8050)
        assertTrue(
            "Expected candidate in Koleksi to be visible",
            viewModel.deviceMediaCandidates.value.any { it.uri.toString() == uri8050 }
        )
    }

    @Test
    fun `test 15 - PeriodicReconciliationWorker scans enabled SAF folders and dirty SAF trees instead of discarding them`() = runBlocking {
        val safDir = File(tempRootDir, "saf_periodic_recovery").apply { mkdirs() }
        val safFile = File(safDir, "saf_unseen_doc.pdf").apply { writeBytes(ByteArray(2048) { 0x2A }) }
        val safTreeUri = Uri.fromFile(safDir).toString()

        db.backupDao().insertMonitoredFolder(
            MonitoredFolderEntity(
                treeUri = safTreeUri,
                displayName = "SAF Recovery Folder",
                enabled = true,
                addedAt = System.currentTimeMillis()
            )
        )
        prefs.updatePersistedDirtySafTrees(setOf(safTreeUri))

        val res = BackupSyncWorker.executePeriodicReconciliationWorkerPass(
            context = context,
            workId = "periodic-saf-recovery-test",
            runAttemptCount = 0,
            triggerSource = "PERIODIC_30M",
            runUploadsInline = false
        )
        assertEquals(ListenableWorker.Result.success(), res)

        val queuedSafItem = db.backupDao().getAllItemsSnapshot().firstOrNull {
            it.displayName == safFile.name
        }
        assertNotNull("SAF file must be discovered and queued during PeriodicReconciliationWorker", queuedSafItem)
        assertTrue("Persisted dirty SAF trees must be drained after periodic SAF scan", prefs.getPersistedDirtySafTrees().isEmpty())
    }

    @Test
    fun `test 16 - BackupSyncWorker cancelled pass prioritizes shorter cooldown recovery over longer RETRY_WAIT timer`() = runBlocking {
        val now = System.currentTimeMillis()
        val effectiveBotId = tokenStore.getBackupBotConfig()!!.effectiveBotId
        val retryFile = File(tempRootDir, "retry_wait_long.jpg").apply { writeBytes(ByteArray(1024) { 1 }) }
        val queuedFile = File(tempRootDir, "runnable_queued.jpg").apply { writeBytes(ByteArray(1024) { 2 }) }

        db.backupDao().upsertItem(
            BackupItemEntity(
                id = "retry_long_1",
                sourceUri = Uri.fromFile(retryFile).toString(),
                displayName = retryFile.name,
                mimeType = "image/jpeg",
                category = BackupCategory.PHOTO.name,
                sizeBytes = 1024L,
                sha256 = "sha_retry_long_1",
                status = JobStatus.RETRY_WAIT.name,
                totalParts = 1,
                uploadedParts = 0,
                uploadedBytes = 0L,
                botId = effectiveBotId,
                targetChatId = chatId,
                retryCount = 1,
                nextRetryAt = now + 180_000L,
                createdAt = now - 5_000L,
                updatedAt = now - 1_000L,
                backedUpAt = null
            )
        )
        db.backupDao().upsertItem(
            BackupItemEntity(
                id = "queued_runnable_1",
                sourceUri = Uri.fromFile(queuedFile).toString(),
                displayName = queuedFile.name,
                mimeType = "image/jpeg",
                category = BackupCategory.PHOTO.name,
                sizeBytes = 1024L,
                sha256 = "sha_queued_runnable_1",
                status = JobStatus.QUEUED.name,
                totalParts = 1,
                uploadedParts = 0,
                uploadedBytes = 0L,
                botId = effectiveBotId,
                targetChatId = chatId,
                createdAt = now - 3_000L,
                updatedAt = now - 500L,
                backedUpAt = null
            )
        )

        BackupSyncWorker.simulatedWorkerFailureProvider = { uniqueWorkName, _ ->
            if (uniqueWorkName == BackupSyncWorker.WORK_PENDING_RECOVERY) {
                kotlinx.coroutines.CancellationException("Simulated OS cancellation with mixed queue")
            } else null
        }

        val res = BackupSyncWorker.executePendingRecoveryWorkerPass(
            context = context,
            workId = "sync-cancel-cooldown-priority",
            runAttemptCount = 0,
            triggerSource = "PENDING_RECOVERY_QUEUE"
        )
        assertEquals(ListenableWorker.Result.success(), res)

        val wm = WorkManager.getInstance(context)
        val scheduled = wm.getWorkInfosForUniqueWork(BackupSyncWorker.WORK_PENDING_RECOVERY).get(5, TimeUnit.SECONDS)
        assertEquals(1, scheduled.size)
        assertEquals(WorkInfo.State.ENQUEUED, scheduled.first().state)
        assertTrue(
            "Expected short cooldown recovery (ENQUEUED_COOLDOWN_RECOVERY) to take precedence over 180s delayed retry",
            SystemDiagnosticTracker.recordedSchedulerEvents.any {
                it.workName == BackupSyncWorker.WORK_PENDING_RECOVERY &&
                    it.result == "ENQUEUED_COOLDOWN_RECOVERY"
            }
        )
    }

    @Test
    fun `test 17 - BootRecoveryReceiver restores schedules and observers on ACTION_USER_UNLOCKED and ACTION_MY_PACKAGE_REPLACED`() = runBlocking {
        val wm = WorkManager.getInstance(context)
        wm.cancelAllWork().result.get(5, TimeUnit.SECONDS)
        wm.pruneWork().result.get(5, TimeUnit.SECONDS)

        val receiver = BootRecoveryReceiver()
        receiver.onReceive(context, Intent(Intent.ACTION_USER_UNLOCKED))
        receiver.onReceive(context, Intent(Intent.ACTION_MY_PACKAGE_REPLACED))

        val periodic = wm.getWorkInfosForUniqueWork(BackupSyncWorker.WORK_PERIODIC_RECONCILIATION).get(5, TimeUnit.SECONDS)
        val mediaEvent = wm.getWorkInfosForUniqueWork(BackupSyncWorker.WORK_MEDIA_EVENT).get(5, TimeUnit.SECONDS)
        assertTrue(
            "WORK_PERIODIC_RECONCILIATION must be restored after unlock/update",
            periodic.any { it.state == WorkInfo.State.ENQUEUED || it.state == WorkInfo.State.RUNNING }
        )
        assertTrue(
            "WORK_MEDIA_EVENT must be restored after unlock/update",
            mediaEvent.any { it.state == WorkInfo.State.ENQUEUED || it.state == WorkInfo.State.RUNNING }
        )
        assertTrue("MediaStore observer must be registered on unlock/update recovery", scanner.isObserverRegistered())
        assertFalse(BootRecoveryReceiver.hasActiveKeepAliveAlarm(context))
        assertFalse(MediaTriggerJobService.hasAnyLegacyPendingJobs(context))
    }

    @Test
    fun `test 18 - legacy job cleanup never cancels WorkManager jobs sharing legacy ids`() {
        val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as JobScheduler
        // Job lama milik MediaTriggerJobService dengan ID legacy.
        scheduler.schedule(
            JobInfo.Builder(
                MediaTriggerJobService.JOB_ID_MEDIA_CONTENT_TRIGGER,
                ComponentName(context, MediaTriggerJobService::class.java)
            ).setMinimumLatency(60_000L).build()
        )
        // Job WorkManager (SystemJobService) yang kebetulan memakai ID di rentang legacy:
        // membatalkannya membuat database WorkManager tetap ENQUEUED tetapi job sistem
        // hilang, sehingga pemulihan latar belakang mati permanen.
        scheduler.schedule(
            JobInfo.Builder(
                MediaTriggerJobService.JOB_ID_PERSISTED_BOOT_HEARTBEAT,
                ComponentName(context, "androidx.work.impl.background.systemjob.SystemJobService")
            ).setMinimumLatency(60_000L).build()
        )

        val cancelled = MediaTriggerJobService.cancelAllLegacySystemJobs(context)

        assertEquals(1, cancelled)
        val remainingIds = scheduler.allPendingJobs.map { it.id }
        assertFalse(
            "Legacy MediaTriggerJobService job must be cancelled",
            MediaTriggerJobService.JOB_ID_MEDIA_CONTENT_TRIGGER in remainingIds
        )
        assertTrue(
            "WorkManager job sharing a legacy id must survive legacy cleanup",
            MediaTriggerJobService.JOB_ID_PERSISTED_BOOT_HEARTBEAT in remainingIds
        )
        assertFalse(MediaTriggerJobService.hasAnyLegacyPendingJobs(context))
        assertFalse(
            MediaTriggerJobService.isLegacyJob(
                MediaTriggerJobService.JOB_ID_PERSISTED_BOOT_HEARTBEAT,
                "androidx.work.impl.background.systemjob.SystemJobService"
            )
        )
        assertTrue(
            MediaTriggerJobService.isLegacyJob(
                MediaTriggerJobService.JOB_ID_MEDIA_CONTENT_TRIGGER,
                MediaTriggerJobService::class.java.name
            )
        )
    }

    @Test
    fun `test 19 - persistent schedule registration arms watchdog and watchdog re-arms itself`() {
        val wm = WorkManager.getInstance(context)
        BackupSyncWorker.ensurePersistentSchedulesRegistered(
            context = context,
            autoBackupEnabled = true,
            policyMode = NetworkPolicyMode.WIFI_AND_CELLULAR,
            triggerSource = "RegressionTestWatchdog"
        )

        assertTrue(
            "Watchdog alarm must be armed alongside persistent schedules",
            BootRecoveryReceiver.hasActiveWatchdogAlarm(context)
        )
        val repairPrefs = context.getSharedPreferences(
            "backup_worker_deep_sweep_prefs",
            Context.MODE_PRIVATE
        )
        assertTrue(
            "Per-versionCode background schedule repair must be marked done",
            repairPrefs.getBoolean("bg_schedule_repair_done_v144", false)
        )

        // Watchdog terpicu (mis. setelah proses dibunuh OS): harus memasang ulang
        // dirinya dan memastikan jadwal periodik + trigger media tetap terdaftar.
        BootRecoveryReceiver().onReceive(
            context,
            Intent(BootRecoveryReceiver.ACTION_WATCHDOG_ALARM)
        )
        assertTrue(
            "Watchdog must re-arm itself when it fires",
            BootRecoveryReceiver.hasActiveWatchdogAlarm(context)
        )
        val periodic = wm.getWorkInfosForUniqueWork(BackupSyncWorker.WORK_PERIODIC_RECONCILIATION)
            .get(5, TimeUnit.SECONDS)
        val mediaEvent = wm.getWorkInfosForUniqueWork(BackupSyncWorker.WORK_MEDIA_EVENT)
            .get(5, TimeUnit.SECONDS)
        assertTrue(periodic.any { it.state == WorkInfo.State.ENQUEUED || it.state == WorkInfo.State.RUNNING })
        assertTrue(mediaEvent.any { it.state == WorkInfo.State.ENQUEUED || it.state == WorkInfo.State.RUNNING })

        // Watchdog harus dianggap TIDAK aktif bila timestamp di SharedPreferences device-protected
        // sudah lewat > 10 menit meski PendingIntent masih ada, atau setelah cancelWatchdogAlarm.
        val dpPrefs = context.createDeviceProtectedStorageContext()
            .getSharedPreferences("boot_recovery_watchdog_prefs", Context.MODE_PRIVATE)
        dpPrefs.edit()
            .putLong("watchdog_next_trigger_at_ms", System.currentTimeMillis() - (11 * 60_000L))
            .commit()
        assertFalse(
            "Expired watchdog (>10 minutes past) must be treated as inactive even if PendingIntent exists",
            BootRecoveryReceiver.hasActiveWatchdogAlarm(context)
        )
        dpPrefs.edit()
            .putLong("watchdog_next_trigger_at_ms", System.currentTimeMillis() - (5 * 60_000L))
            .commit()
        assertTrue(
            "Watchdog within 10-minute grace window must still be treated as active",
            BootRecoveryReceiver.hasActiveWatchdogAlarm(context)
        )
        BootRecoveryReceiver.cancelWatchdogAlarm(context)
        assertFalse(BootRecoveryReceiver.hasActiveWatchdogAlarm(context))
    }

    @Test
    fun `test 20 - persistent schedule registration arms native recovery jobs while leaving legacy cleanup intact`() {
        MediaTriggerJobService.scheduleNativeRecoveryJobs(context, autoBackupEnabled = true)
        assertTrue(
            "Pre-condition: native jobs scheduled before update",
            MediaTriggerJobService.hasNativeRecoveryJobs(context)
        )

        BackupSyncWorker.ensurePersistentSchedulesRegistered(
            context = context,
            autoBackupEnabled = true,
            policyMode = NetworkPolicyMode.WIFI_AND_CELLULAR,
            triggerSource = "RegressionTestNativeJobsCancelled"
        )
        assertTrue(
            "Native persisted + content-trigger jobs must stay armed as independent revival path",
            MediaTriggerJobService.hasNativeRecoveryJobs(context)
        )
        assertEquals(60 * 60_000L, BootRecoveryReceiver.WATCHDOG_INTERVAL_MS)

        // isLegacyJob dan cancelAllLegacySystemJobs tetap utuh dan tidak membatalkan WorkManager.
        assertFalse(
            MediaTriggerJobService.isLegacyJob(
                MediaTriggerJobService.JOB_ID_PERSISTED_BOOT_HEARTBEAT,
                "androidx.work.impl.background.systemjob.SystemJobService"
            )
        )
        assertTrue(
            MediaTriggerJobService.isLegacyJob(
                MediaTriggerJobService.JOB_ID_MEDIA_CONTENT_TRIGGER,
                MediaTriggerJobService::class.java.name
            )
        )
    }

    @Test
    fun `test 21 - boot receiver unconditionally enqueues scan and pending recovery and arms native recovery jobs`() {
        MediaTriggerJobService.scheduleNativeRecoveryJobs(context, autoBackupEnabled = true)
        val wm = WorkManager.getInstance(context)
        BootRecoveryReceiver().onReceive(
            context,
            Intent(Intent.ACTION_BOOT_COMPLETED)
        )
        val immediate = wm.getWorkInfosForUniqueWork(BackupSyncWorker.WORK_MEDIA_IMMEDIATE_SCAN)
            .get(5, TimeUnit.SECONDS)
        val pending = wm.getWorkInfosForUniqueWork(BackupSyncWorker.WORK_PENDING_RECOVERY)
            .get(5, TimeUnit.SECONDS)
        assertTrue(
            "Boot recovery must enqueue media scan without stale/runnable gates",
            immediate.any { it.state == WorkInfo.State.ENQUEUED || it.state == WorkInfo.State.RUNNING }
        )
        assertTrue(
            "Boot recovery must enqueue pending recovery without runnable gate",
            pending.any { it.state == WorkInfo.State.ENQUEUED || it.state == WorkInfo.State.RUNNING }
        )
        assertTrue(
            "Boot recovery must keep native recovery jobs armed",
            MediaTriggerJobService.hasNativeRecoveryJobs(context)
        )
    }

    @Test
    fun `test 22 - ACTION_START_STANDBY_WATCH starts specialUse foreground standby service and stays FOREGROUND_ACTIVE on empty queue`() {
        runBlocking {
        prefs.setStandby24x7Enabled(true)
        assertTrue(prefs.getSnapshot().standby24x7Enabled)

        val controller = Robolectric.buildService(
            BackupForegroundService::class.java,
            Intent(context, BackupForegroundService::class.java).apply {
                action = BackupForegroundService.ACTION_START_STANDBY_WATCH
                putExtra("extra_trigger_reason", "STANDBY_TEST")
            }
        ).create().startCommand(0, 1)
        val service = controller.get()

        assertTrue(BackupForegroundService.isServiceCurrentlyForeground)
        assertTrue(BackupForegroundService.shouldKeepStandbyServiceAlive(context))
        assertEquals(
            com.example.worker.ServiceLifecycleState.FOREGROUND_ACTIVE,
            BackupForegroundService.currentLifecycleState
        )
        assertEquals(
            android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            service.foregroundServiceType
        )
        val latest = BackupForegroundService.recordedNotifications.lastOrNull { !it.isCompletion }
        assertNotNull(latest)
        assertEquals(BackupForegroundService.STANDBY_NOTIFICATION_TITLE, latest?.title)
        assertEquals(null, latest?.overallProgressPercent)
        assertTrue(BackupForegroundService.isStandbyNotificationActiveInSystem(context))
        controller.destroy()
        }
    }

    @Test
    fun `test 23 - upload and download while 24x7 standby active return notification cleanly to Siaga without stuck 100 percent bar`() {
        runBlocking {
        prefs.setStandby24x7Enabled(true)
        val controller = Robolectric.buildService(
            BackupForegroundService::class.java,
            Intent(context, BackupForegroundService::class.java).apply {
                action = BackupForegroundService.ACTION_START_STANDBY_WATCH
            }
        ).create().startCommand(0, 1)

        Stage3FakeMediaStoreProvider.addMediaRow(
            id = 9501L,
            displayName = "standby_upload_9501.jpg",
            mimeType = "image/jpeg",
            sizeBytes = 6144L,
            dateAddedSec = 1_720_500_000L,
            generationAdded = 95L,
            isPending = 0,
            createDiskFile = true
        )
        val uriStr = "content://media/external/images/media/9501"
        val item = BackupItemEntity(
            id = "item-standby-clean-9501",
            sourceUri = uriStr,
            displayName = "standby_upload_9501.jpg",
            mimeType = "image/jpeg",
            category = BackupCategory.PHOTO.name,
            sizeBytes = 6144L,
            sha256 = "",
            status = JobStatus.QUEUED.name,
            totalParts = 1,
            uploadedParts = 0,
            uploadedBytes = 0L,
            botId = 101L,
            targetChatId = chatId,
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis(),
            backedUpAt = null
        )
        db.backupDao().upsertItem(item)

        orchestrator.processPendingQueue(isManualTrigger = false)

        val finished = db.backupDao().getItemById("item-standby-clean-9501")
        assertEquals(JobStatus.COMPLETED.name, finished?.status)
        assertTrue(
            "24/7 standby service must remain alive after queue drains",
            BackupForegroundService.isServiceCurrentlyForeground
        )
        val lastProgressSnapshot = BackupForegroundService.recordedNotifications.lastOrNull { !it.isCompletion }
        assertNotNull(lastProgressSnapshot)
        assertEquals(BackupForegroundService.STANDBY_NOTIFICATION_TITLE, lastProgressSnapshot?.title)
        assertEquals(
            "Standby notification must have no progress bar after upload finishes",
            null,
            lastProgressSnapshot?.overallProgressPercent
        )
        controller.destroy()
        }
    }

    @Test
    fun `test 24 - ACTION_NOTIFICATION_DISMISSED reposts standby notification when 24x7 standby active`() {
        runBlocking {
        prefs.setStandby24x7Enabled(true)
        Robolectric.buildService(
            BackupForegroundService::class.java,
            Intent(context, BackupForegroundService::class.java).apply {
                action = BackupForegroundService.ACTION_START_STANDBY_WATCH
            }
        ).create().startCommand(0, 1)

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(BackupForegroundService.NOTIFICATION_ID)
        assertFalse(BackupForegroundService.isStandbyNotificationActiveInSystem(context))

        BootRecoveryReceiver().onReceive(
            context,
            Intent(BootRecoveryReceiver.ACTION_NOTIFICATION_DISMISSED)
        )

        assertTrue(
            "Swiped standby notification must be restored when 24/7 standby is active",
            BackupForegroundService.isStandbyNotificationActiveInSystem(context)
        )
        }
    }

    @Test
    fun `test 25 - MediaTriggerJobService re-arms native recovery jobs and PeriodicReconciliationWorker scans SAF folders every pass`() = runBlocking<Unit> {
        MediaTriggerJobService.scheduleNativeRecoveryJobs(context, autoBackupEnabled = true)
        assertTrue(MediaTriggerJobService.hasNativeRecoveryJobs(context))

        val jobService = Robolectric.buildService(MediaTriggerJobService::class.java).create().get()
        jobService.runNativeJobForTesting(MediaTriggerJobService.JOB_ID_NATIVE_CONTENT_TRIGGER)
        assertTrue(
            "MediaTriggerJobService must re-arm native recovery jobs after running",
            MediaTriggerJobService.hasNativeRecoveryJobs(context)
        )

        // SAF tidak punya event saat proses mati: periodik kini scan folder
        // SAF setiap pass bila folder terpantau ada.
        val now = System.currentTimeMillis()
        prefs.recordReconciliationTime(now - 60_000L)
        context.getSharedPreferences("backup_worker_deep_sweep_prefs", Context.MODE_PRIVATE)
            .edit()
            .putLong("last_deep_sweep_at_ms", now - 60_000L)
            .commit()
        prefs.setPersistedDirtyMediaEvent(false)
        prefs.updatePersistedDirtySafTrees(emptySet())

        val safDirA = File(tempRootDir, "saf_dir_a").apply { mkdirs() }
        val safDirB = File(tempRootDir, "saf_dir_b").apply { mkdirs() }
        File(safDirA, "file_a.pdf").writeBytes(ByteArray(1024) { 1 })
        File(safDirB, "file_b.pdf").writeBytes(ByteArray(1024) { 2 })
        val uriA = Uri.fromFile(safDirA).toString()
        val uriB = Uri.fromFile(safDirB).toString()
        db.backupDao().insertMonitoredFolder(
            MonitoredFolderEntity(treeUri = uriA, displayName = "SAF A", enabled = true, addedAt = now)
        )
        db.backupDao().insertMonitoredFolder(
            MonitoredFolderEntity(treeUri = uriB, displayName = "SAF B", enabled = true, addedAt = now)
        )

        // 1) Tanpa dirty tree pun folder SAF tetap di-scan tiap periodik
        val noDirtyRes = BackupSyncWorker.executePeriodicReconciliationWorkerPass(
            context = context,
            workId = "periodic-no-dirty-saf",
            runAttemptCount = 0,
            triggerSource = "PERIODIC_30M",
            runUploadsInline = false
        )
        assertEquals(ListenableWorker.Result.success(), noDirtyRes)
        assertNotNull(db.backupDao().getAllItemsSnapshot().firstOrNull { it.displayName == "file_a.pdf" })
        assertNotNull(db.backupDao().getAllItemsSnapshot().firstOrNull { it.displayName == "file_b.pdf" })

        // 2) Pass berikutnya tetap sukses (dedup mencegah duplikat)
        prefs.updatePersistedDirtySafTrees(setOf(uriA))
        prefs.setPersistedDirtyMediaEvent(false)
        val dirtyOnlyARes = BackupSyncWorker.executePeriodicReconciliationWorkerPass(
            context = context,
            workId = "periodic-dirty-a-saf",
            runAttemptCount = 0,
            triggerSource = "PERIODIC_30M",
            runUploadsInline = false
        )
        assertEquals(ListenableWorker.Result.success(), dirtyOnlyARes)
        assertNotNull(db.backupDao().getAllItemsSnapshot().firstOrNull { it.displayName == "file_a.pdf" })
        assertNotNull(db.backupDao().getAllItemsSnapshot().firstOrNull { it.displayName == "file_b.pdf" })
    }

    @Test
    fun `test 26 - standby keep-alive follows preferences after process death and boot arms native jobs`() = runBlocking {
        prefs.setAutoBackupEnabled(true)
        prefs.setStandby24x7Enabled(true)
        // Simulasikan proses baru setelah dibunuh OS: flag sesi in-memory hilang,
        // tetapi preferensi standby tetap ON sehingga service harus tetap hidup.
        BackupForegroundService.isStandbyWatchSessionRequested = false
        assertTrue(
            "Standby keep-alive must follow preferences, not the in-memory session flag",
            BackupForegroundService.shouldKeepStandbyServiceAlive(context)
        )

        MediaTriggerJobService.cancelNativeRecoveryJobs(context)
        assertFalse(MediaTriggerJobService.hasNativeRecoveryJobs(context))
        BootRecoveryReceiver().onReceive(context, Intent(Intent.ACTION_BOOT_COMPLETED))
        assertTrue(
            "BOOT_COMPLETED must re-arm native recovery jobs",
            MediaTriggerJobService.hasNativeRecoveryJobs(context)
        )
        assertTrue(
            "BOOT_COMPLETED must keep watchdog armed",
            BootRecoveryReceiver.hasActiveWatchdogAlarm(context)
        )
    }

    @Test
    fun `test 27 - worker notification id separated and standby cancel guard respects standby`() = runBlocking {
        assertTrue(
            "WorkManager FGS must not share the standby notification ID",
            BackupForegroundService.WORKER_NOTIFICATION_ID !=
                BackupForegroundService.NOTIFICATION_ID
        )
        prefs.setAutoBackupEnabled(true)
        prefs.setStandby24x7Enabled(true)
        BackupForegroundService.enterStandbyMonitoringMode(context)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        assertNotNull(shadowOf(nm).getNotification(BackupForegroundService.NOTIFICATION_ID))
        // Cancel saat standby ON tidak boleh mencabut notifikasi siaga.
        BackupForegroundService.cancelStandbyNotificationIfStandbyOff(context)
        assertNotNull(
            "Standby notification must survive cancel while standby is ON",
            shadowOf(nm).getNotification(BackupForegroundService.NOTIFICATION_ID)
        )
        // Standby OFF: cancel benar-benar mencabut.
        prefs.setStandby24x7Enabled(false)
        BackupForegroundService.cancelStandbyNotificationIfStandbyOff(context)
        assertNull(shadowOf(nm).getNotification(BackupForegroundService.NOTIFICATION_ID))
    }

    @Test
    fun `test 28 - native trigger ping-pong ids are distinct and outside WorkManager range`() {
        assertTrue(
            MediaTriggerJobService.JOB_ID_NATIVE_CONTENT_TRIGGER !=
                MediaTriggerJobService.JOB_ID_NATIVE_CONTENT_TRIGGER_B
        )
        assertTrue(MediaTriggerJobService.JOB_ID_NATIVE_CONTENT_TRIGGER > 10_000)
        assertTrue(MediaTriggerJobService.JOB_ID_NATIVE_CONTENT_TRIGGER_B > 10_000)
        MediaTriggerJobService.scheduleNativeContentTrigger(
            context, MediaTriggerJobService.JOB_ID_NATIVE_CONTENT_TRIGGER_B
        )
        val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as JobScheduler
        assertTrue(
            scheduler.allPendingJobs.any {
                it.id == MediaTriggerJobService.JOB_ID_NATIVE_CONTENT_TRIGGER_B
            }
        )
    }

    @Test
    fun `test 29 - background event log sanitizes, filters noise, and rings`() {
        val log = com.example.logging.BackgroundEventLog
        assertFalse(log.shouldLogEvent("PERFORMANCE"))
        assertFalse(log.shouldLogEvent("MEMORY_USAGE"))
        assertTrue(log.shouldLogEvent("BOOT_RECEIVED"))
        assertTrue(log.shouldLogEvent("WATCHDOG_FIRED"))
        val sanitized = log.sanitize(
            "token=123456789:AAEabcdefghijklmnopqrstuvwxyz0123456789 " +
                "uri=content://com.android.externalstorage.documents/tree/primary%3ADCIM " +
                "chat_id=-1001234567890"
        )
        assertFalse(sanitized.contains("AAEabcdefghijklmnopqrstuvwxyz"))
        assertFalse(sanitized.contains("primary%3ADCIM"))
        assertFalse(sanitized.contains("-1001234567890"))
        val big = (1..2000).joinToString("\n") { "line-$it " + "x".repeat(200) }
        val trimmed = log.trimToRing(big, keepBytes = 4096)
        assertTrue(trimmed.toByteArray(Charsets.UTF_8).size <= 4096)
        assertTrue(trimmed.contains("line-2000"))
        assertFalse(trimmed.contains("line-1 "))
        // Append + baca kembali lewat device-protected storage.
        log.clear(context)
        log.append(context, "BOOT_RECEIVED", "Test", "RECEIVED", "action=BOOT_COMPLETED")
        assertTrue(log.readTail(context).contains("BOOT_RECEIVED"))
        assertTrue(log.logSizeBytes(context) > 0L)
        log.clear(context)
    }

    @Test
    fun `test 30 - targeted fast path enqueues item uri without delta and dedups repeat trigger`() = runBlocking {
        Stage3FakeMediaStoreProvider.addMediaRow(
            id = 9601L,
            displayName = "fast_path_9601.jpg",
            mimeType = "image/jpeg",
            sizeBytes = 8192L,
            dateAddedSec = System.currentTimeMillis() / 1000L,
            generationAdded = 960L,
            isPending = 0,
            createDiskFile = true
        )
        val uri = Uri.parse("content://media/external/images/media/9601")
        val queued = scanner.requestMediaScan(
            source = ScanTriggerSource.CONTENT_OBSERVER,
            changedUris = listOf(uri)
        )
        assertEquals(1, queued)
        val item = db.backupDao().findAnyByUri(uri.toString())
        assertNotNull(item)
        // Jalur cepat tidak memajukan checkpoint delta.
        val checkpoint = prefs.getMediaStoreCheckpoint("external_primary#images")
        assertEquals(0L, checkpoint.lastMaxMediaId)
        // Pemicu yang sama dalam jendela dedup tidak enqueue ulang.
        val queuedAgain = scanner.requestMediaScan(
            source = ScanTriggerSource.WORK_MANAGER,
            changedUris = listOf(uri)
        )
        assertEquals(0, queuedAgain)
        assertEquals(
            1,
            db.backupDao().getUriSummariesBySourceUris(listOf(uri.toString())).size
        )
    }

    @Test
    fun `test 31 - koleksi targeted refresh returns recent candidates without full scan`() = runBlocking {
        Stage3FakeMediaStoreProvider.addMediaRow(
            id = 9602L,
            displayName = "koleksi_recent_9602.jpg",
            mimeType = "image/jpeg",
            sizeBytes = 4096L,
            dateAddedSec = System.currentTimeMillis() / 1000L,
            generationAdded = 961L,
            isPending = 0,
            createDiskFile = true
        )
        val recent = scanner.queryRecentCollectionCandidates(limitPerCategory = 10)
        assertTrue(
            recent.any { it.uri.toString() == "content://media/external/images/media/9602" }
        )
    }

    private fun completedEntity(
        id: String, uri: String, name: String, size: Long, sha: String,
        status: String = JobStatus.COMPLETED.name
    ) = BackupItemEntity(
        id = id, sourceUri = uri, displayName = name, mimeType = "image/png",
        category = BackupCategory.PHOTO.name, sizeBytes = size, sha256 = sha,
        status = status, totalParts = 1, uploadedParts = 1, uploadedBytes = size,
        botId = 1L, targetChatId = chatId, createdAt = 1_000L, updatedAt = 2_000L,
        backedUpAt = 2_000L
    )

    @Test
    fun `test 32 - hash-only and name-only completed dedup queries`() = runBlocking {
        val dao = db.backupDao()
        dao.upsertItem(completedEntity("old1", "file:///sdcard/vivo_logo.png", "vivo_logo.png", 1234L, "abc123"))
        assertNotNull(dao.findCompletedByHashOnly("abc123"))
        assertNotNull(dao.findCompletedByNameOnly("VIVO_LOGO.PNG"))
        assertNull(dao.findCompletedByHashOnly("missing"))
    }

    @Test
    fun `test 33 - dedup never deletes completed tombstone rows`() = runBlocking {
        val dao = db.backupDao()
        // Same hash+size+name, different URI forms: both COMPLETED must survive.
        dao.upsertItem(completedEntity("tomb1", "file:///sdcard/vivo_logo.png", "vivo_logo.png", 1234L, "abc123"))
        dao.upsertItem(completedEntity("tomb2", "content://media/external/images/media/777", "vivo_logo.png", 1234L, "abc123"))
        orchestrator.deduplicateQueueItemsIfNeeded()
        assertNotNull(dao.getItemById("tomb1"))
        assertNotNull(dao.getItemById("tomb2"))
    }

    @Test
    fun `test 34 - summary order puts completed before not backed up`() = runBlocking {
        val dao = db.backupDao()
        val uri = "content://media/external/images/media/888"
        dao.upsertItem(completedEntity("nb1", uri, "a.png", 100L, "", JobStatus.NOT_BACKED_UP.name))
        dao.upsertItem(completedEntity("done1", uri, "a.png", 100L, "sha-a"))
        val summaries = dao.getUriSummariesBySourceUris(listOf(uri))
        assertEquals(JobStatus.COMPLETED.name, summaries.first().status)
        val all = dao.getLightweightUriSummaries().filter { it.sourceUri == uri }
        assertEquals(JobStatus.COMPLETED.name, all.first().status)
    }

    @Test
    fun `test 35 - stale metadata size old file is duplicate not re-enqueued`() = runBlocking {
        val dao = db.backupDao()
        val file = File(tempRootDir, "vivo_logo_old.png").apply {
            writeBytes(ByteArray(4096) { (it % 251).toByte() })
        }
        val (sha, realSize) = IntegrityChecker.computeSha256AndSize(context, Uri.fromFile(file))
        // Old completed row under a different URI form.
        dao.upsertItem(completedEntity("old-file", "content://media/external/images/media/999", "vivo_logo_old.png", realSize, sha))
        // Candidate reports a stale, larger MediaStore size.
        val outcome = orchestrator.inspectAndEnqueueUri(
            uri = Uri.fromFile(file),
            allowDuplicateOverride = false,
            triggerQueueImmediately = false,
            isAutoBackgroundScan = true,
            knownDisplayName = "vivo_logo_old.png",
            knownSizeBytes = realSize + 50_000L,
            knownMimeType = "image/png"
        )
        assertTrue(outcome is com.example.backup.EnqueueOutcome.DuplicateDetected)
        assertEquals(1, dao.getAllItemsSnapshot().size)
    }

    private suspend fun insertSafDir(name: String, vararg files: String): Pair<File, String> {
        val dir = File(tempRootDir, name).apply { mkdirs() }
        for ((i, f) in files.withIndex()) {
            File(dir, f).writeBytes(ByteArray(1024 + i) { (it % 251).toByte() })
        }
        val uri = Uri.fromFile(dir).toString()
        db.backupDao().insertMonitoredFolder(
            MonitoredFolderEntity(treeUri = uri, displayName = name, enabled = true, addedAt = System.currentTimeMillis())
        )
        return dir to uri
    }

    @Test
    fun `test 36 - saf incremental throttle 10 minutes persisted across process death`() = runBlocking {
        val (dir, _) = insertSafDir("saf_throttle", "saf_one.pdf")
        val queued1 = scanner.requestSafScan(source = ScanTriggerSource.WORK_MANAGER)
        assertEquals(1, queued1)
        assertTrue(prefs.getLastSafIncrementalScanAtMs() > 0L)
        assertTrue(prefs.safIncrementalThrottleRemainingMs() > 0L)

        // File baru dalam jendela 10 menit: scan latar belakang di-skip.
        File(dir, "saf_two.pdf").writeBytes(ByteArray(2048) { 7 })
        val queued2 = scanner.requestSafScan(source = ScanTriggerSource.WORK_MANAGER)
        assertEquals(0, queued2)
        assertNull(db.backupDao().getAllItemsSnapshot().firstOrNull { it.displayName == "saf_two.pdf" })
        // Event tidak hilang: dirty persisten tertandai.
        assertTrue(prefs.getPersistedDirtySafTrees().isNotEmpty())

        // Proses mati: instance prefs baru tetap membaca throttle persisten.
        val prefsAfterDeath = AppPreferencesRepository(context)
        assertTrue(prefsAfterDeath.safIncrementalThrottleRemainingMs() > 0L)

        // Setelah 10 menit lewat, scan jalan lagi dan file kedua masuk.
        prefs.recordSafIncrementalScanAtMs(System.currentTimeMillis() - 10 * 60_000L - 1_000L)
        val queued3 = scanner.requestSafScan(source = ScanTriggerSource.WORK_MANAGER)
        assertEquals(1, queued3)
        assertNotNull(db.backupDao().getAllItemsSnapshot().firstOrNull { it.displayName == "saf_two.pdf" })
    }

    @Test
    fun `test 37 - media fast path unaffected by saf throttle`() = runBlocking {
        insertSafDir("saf_throttle_media", "saf_waiting.pdf")
        prefs.recordSafIncrementalScanAtMs(System.currentTimeMillis())
        Stage3FakeMediaStoreProvider.addMediaRow(
            id = 9701L,
            displayName = "fast_9701.jpg",
            mimeType = "image/jpeg",
            sizeBytes = 8192L,
            dateAddedSec = System.currentTimeMillis() / 1000L,
            generationAdded = 970L,
            isPending = 0,
            createDiskFile = true
        )
        val uri = Uri.parse("content://media/external/images/media/9701")
        val queued = scanner.requestMediaScan(
            source = ScanTriggerSource.CONTENT_OBSERVER,
            changedUris = listOf(uri)
        )
        assertEquals(1, queued)
        assertNotNull(db.backupDao().findAnyByUri(uri.toString()))
        // SAF tetap tertahan throttle.
        assertNull(db.backupDao().getAllItemsSnapshot().firstOrNull { it.displayName == "saf_waiting.pdf" })
    }

    @Test
    fun `test 38 - saf full hourly in background and manual bypass`() = runBlocking {
        val (dir, _) = insertSafDir("saf_full", "full_one.pdf")
        val now = System.currentTimeMillis()
        // Full baru saja jalan: full latar belakang berikutnya di-skip SAF-nya.
        prefs.recordSafFullScanAtMs(now)
        val queuedFull = scanner.requestFullReconciliation(
            source = ScanTriggerSource.WORK_MANAGER,
            sinceTimestampMillis = 0L,
            includeAllUnbackedUp = true
        )
        assertEquals(0, queuedFull)
        assertNull(db.backupDao().getAllItemsSnapshot().firstOrNull { it.displayName == "full_one.pdf" })

        // Manual bebas throttle.
        val queuedManual = scanner.requestFullReconciliation(
            source = ScanTriggerSource.MANUAL,
            sinceTimestampMillis = 0L,
            includeAllUnbackedUp = true
        )
        assertTrue(queuedManual >= 1)
        assertNotNull(db.backupDao().getAllItemsSnapshot().firstOrNull { it.displayName == "full_one.pdf" })

        // Setelah sejam, full latar belakang jalan lagi.
        File(dir, "full_two.pdf").writeBytes(ByteArray(2048) { 9 })
        prefs.recordSafFullScanAtMs(System.currentTimeMillis() - 61 * 60_000L)
        val queuedHourly = scanner.requestFullReconciliation(
            source = ScanTriggerSource.WORK_MANAGER,
            sinceTimestampMillis = 0L,
            includeAllUnbackedUp = true
        )
        assertTrue(queuedHourly >= 1)
        assertNotNull(db.backupDao().getAllItemsSnapshot().firstOrNull { it.displayName == "full_two.pdf" })
    }

    @Test
    fun `test 39 - unchanged saf rescan does not enqueue or rewrite metadata`() = runBlocking {
        val (_, uri) = insertSafDir("saf_unchanged", "same_one.pdf", "same_two.pdf")
        val queued1 = scanner.requestSafScan(source = ScanTriggerSource.WORK_MANAGER)
        assertEquals(2, queued1)
        val metaBefore = db.backupDao().getSafMetadataForTree(uri)
        assertEquals(2, metaBefore.size)
        val itemsBefore = db.backupDao().getAllItemsSnapshot().size

        prefs.recordSafIncrementalScanAtMs(System.currentTimeMillis() - 11 * 60_000L)
        val queued2 = scanner.requestSafScan(source = ScanTriggerSource.WORK_MANAGER)
        assertEquals(0, queued2)
        assertEquals(itemsBefore, db.backupDao().getAllItemsSnapshot().size)
        // Metadata unchanged tidak ditulis ulang (lastSeenAt tetap).
        val metaAfter = db.backupDao().getSafMetadataForTree(uri)
        assertEquals(
            metaBefore.associate { it.docUri to it.lastSeenAt },
            metaAfter.associate { it.docUri to it.lastSeenAt }
        )
    }

    @Test
    fun beta9StandbyTickIsSixtySeconds() {
        org.junit.Assert.assertEquals(60_000L, com.example.worker.BackupForegroundService.STANDBY_WATCH_INTERVAL_MS)
    }

    @Test
    fun beta10SinglePartUsesActualEofSizeNotStaleSpec() = runBlocking {
        val photo = File(tempRootDir, "IMG_camera.jpg").apply {
            writeBytes(ByteArray(70_000) { (it % 251).toByte() })
        }
        // Spec basi 54.300 byte seperti SIZE MediaStore yang membeku saat
        // kamera menulis ulang file; hasil harus ukuran aktual sampai EOF.
        val staleSpec = com.example.backup.PartSplitSpec(
            partIndex = 1, totalParts = 1, offsetBytes = 0L, lengthBytes = 54_300L
        )
        val part = com.example.backup.FileSplitter.materializeSinglePart(
            context, Uri.fromFile(photo), "beta10-test", photo.name, staleSpec
        )
        assertEquals(70_000L, part.sizeBytes)
        assertTrue(part.sha256.isNotBlank())
    }

    @Test
    fun beta11QuietWakeIntervalsAndSharedScanGate() {
        // Satu jalur utama native 30 menit, watchdog cadangan 60 menit.
        assertEquals(30 * 60_000L, com.example.worker.MediaTriggerJobService.NATIVE_RECOVERY_PERIOD_MS)
        assertEquals(60 * 60_000L, com.example.worker.BootRecoveryReceiver.WATCHDOG_INTERVAL_MS)
        // Gerbang scan bersama: klaim pertama lolos, klaim berdekatan
        // dari jalur lain ditolak, setelah interval lolos lagi.
        prefs.resetSafScanThrottleForTesting()
        val t0 = 1_000_000_000L
        assertTrue(prefs.tryClaimBackgroundScan(25 * 60_000L, t0))
        org.junit.Assert.assertFalse(prefs.tryClaimBackgroundScan(25 * 60_000L, t0 + 60_000L))
        assertTrue(prefs.tryClaimBackgroundScan(25 * 60_000L, t0 + 26 * 60_000L))
    }

    @Test
    fun beta12PagedSummaryQuery() = runBlocking {
        val dao = db.backupDao()
        repeat(5) { i ->
            dao.upsertItem(completedEntity("page$i", "content://media/external/images/media/${9000 + i}", "p$i.png", 100L + i, "sha$i"))
        }
        assertEquals(2, dao.getLightweightUriSummariesPage(limit = 2, offset = 0).size)
        assertEquals(2, dao.getLightweightUriSummariesPage(limit = 2, offset = 2).size)
        assertEquals(1, dao.getLightweightUriSummariesPage(limit = 2, offset = 4).size)
        assertTrue(dao.getLightweightUriSummariesPage(limit = 2, offset = 5).isEmpty())
    }

    @Test
    fun beta13ChargingAndWakeTriggersArmed() {
        // Job charging native terdaftar bersama job pemulihan lain.
        MediaTriggerJobService.scheduleNativeRecoveryJobs(context, autoBackupEnabled = true)
        val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as JobScheduler
        val chargingJob = scheduler.allPendingJobs.firstOrNull {
            it.id == MediaTriggerJobService.JOB_ID_NATIVE_CHARGING_TRIGGER
        }
        assertNotNull("charging job 14214 must be armed", chargingJob)
        assertTrue(chargingJob!!.isRequireCharging)
        assertTrue(chargingJob.isPersisted)
        assertTrue(MediaTriggerJobService.hasNativeRecoveryJobs(context))
        // Pendamping WorkManager charging ter-enqueue.
        BackupSyncWorker.scheduleChargingTriggerWork(context)
        val wmInfos = WorkManager.getInstance(context)
            .getWorkInfosForUniqueWork(BackupSyncWorker.WORK_CHARGING_TRIGGER)
            .get(5, TimeUnit.SECONDS)
        assertTrue(wmInfos.any {
            it.state == WorkInfo.State.ENQUEUED || it.state == WorkInfo.State.RUNNING
        })
        // Gerbang dedup pemicu bersama: klaim pertama lolos, kedua ditolak.
        prefs.resetSafScanThrottleForTesting()
        assertTrue(prefs.tryClaimBackgroundScan(BackupSyncWorker.TRIGGER_SCAN_GATE_MS))
        assertFalse(prefs.tryClaimBackgroundScan(BackupSyncWorker.TRIGGER_SCAN_GATE_MS))
        // Auto Backup OFF membatalkan job charging.
        MediaTriggerJobService.scheduleNativeRecoveryJobs(context, autoBackupEnabled = false)
        assertFalse(scheduler.allPendingJobs.any {
            it.id == MediaTriggerJobService.JOB_ID_NATIVE_CHARGING_TRIGGER
        })
    }
    @Test
    fun beta14NotificationForwardingDefaultsFilterDedupAndThirdBot() = runBlocking {
        // Bawaan mati, daftar aplikasi kosong.
        val snap = prefs.getSnapshot()
        assertFalse(snap.notificationForwardingEnabled)
        assertTrue(snap.notificationSelectedPackages.isEmpty())
        assertFalse(snap.notificationEmergencyStopped)

        // Filter: hanya paket terpilih, kata kunci sertakan/kecualikan.
        val selected = setOf("com.whatsapp")
        assertTrue(NotificationForwarder.passesFilter(
            selected, "com.whatsapp", "Budi", "transfer diterima", "", ""
        ))
        assertFalse(NotificationForwarder.passesFilter(
            selected, "com.other", "Budi", "transfer diterima", "", ""
        ))
        assertFalse(NotificationForwarder.passesFilter(
            selected, "com.whatsapp", "Promo", "diskon besar", "", "promo, diskon"
        ))
        assertFalse(NotificationForwarder.passesFilter(
            selected, "com.whatsapp", "Budi", "halo", "transfer", ""
        ))

        // Fingerprint stabil dalam bucket, beda isi beda sidik.
        val now = System.currentTimeMillis()
        val fp1 = NotificationForwarder.computeFingerprint("com.whatsapp", "Budi", "halo  dunia", now)
        val fp2 = NotificationForwarder.computeFingerprint("com.whatsapp", "Budi", "halo dunia", now + 1000)
        val fp3 = NotificationForwarder.computeFingerprint("com.whatsapp", "Budi", "pesan lain", now)
        assertEquals(fp1, fp2)
        assertFalse(fp1 == fp3)

        // Antrean + dedup Room (migrasi 3->4 tabel baru).
        val dao = db.backupDao()
        val inserted = dao.insertQueuedNotification(
            com.example.data.db.QueuedNotificationEntity(
                fingerprint = fp1, packageName = "com.whatsapp", appLabel = "WhatsApp",
                payload = "halo", createdAt = now, expiresAt = now + 60_000
            )
        )
        assertTrue(inserted > 0)
        // Fingerprint unik: duplikat diabaikan.
        assertEquals(-1L, dao.insertQueuedNotification(
            com.example.data.db.QueuedNotificationEntity(
                fingerprint = fp1, packageName = "com.whatsapp", appLabel = "WhatsApp",
                payload = "halo", createdAt = now, expiresAt = now + 60_000
            )
        ))
        dao.insertNotificationDedup(
            com.example.data.db.NotificationDedupEntity(fp1, now, now + 60_000)
        )
        assertNotNull(dao.findValidNotificationDedup(fp1, now))
        assertEquals(1, dao.countQueuedNotifications())

        // Bot ketiga tersimpan terpisah di vault yang sama.
        tokenStore.saveNotificationBotConfig(
            VerifiedBotConfig(
                token = "555555555:AAH_notification_token_1234567890",
                botId = 555555555L, botUsername = "notif_bot", botFirstName = "Notif",
                verifiedChatId = 111222333L, verifiedChatTitle = "Tujuan Notifikasi",
                verifiedUserId = 0L, verifiedAt = now, lastCheckedAt = now,
                lastCheckOk = true, verificationStatus = BotConfigStatus.BERHASIL.name
            )
        )
        assertEquals("notif_bot", tokenStore.getNotificationBotConfig()?.botUsername)
        assertEquals("notif_bot", tokenStore.getBotConfig(BotRole.NOTIFICATION)?.botUsername)
        assertTrue(tokenStore.getNotificationBotConfig()!!.isReadyForDispatch)

        // Token yang sama dengan bot lain ditolak sebelum jaringan.
        tokenStore.saveBackupBotConfig(
            VerifiedBotConfig(
                token = validToken, botId = 123456789L, botUsername = "backup_bot",
                botFirstName = "Backup", verifiedChatId = chatId,
                verifiedChatTitle = "Tujuan Backup", verifiedUserId = 0L,
                verifiedAt = now, lastCheckedAt = now, lastCheckOk = true,
                verificationStatus = BotConfigStatus.BERHASIL.name
            )
        )
        val conflict = pairing.validateBotToken(validToken, BotRole.NOTIFICATION)
        assertTrue(conflict is PairingStepResult.ValidationFailed)
    }

    @Test
    fun beta15AnrGuardStallDetectionAndDeferredStartup() {
        // Deteksi macet utas utama: di bawah ambang aman, di atas ambang
        // tercatat, detak kosong tidak dianggap macet.
        assertFalse(com.example.logging.AnrGuard.isStall(1_000L, 3_999L))
        assertTrue(com.example.logging.AnrGuard.isStall(1_000L, 4_000L))
        assertTrue(com.example.logging.AnrGuard.isStall(1_000L, 9_000L))
        assertFalse(com.example.logging.AnrGuard.isStall(0L, 99_000L))
        assertEquals(3_000L, com.example.logging.AnrGuard.STALL_THRESHOLD_MS)

        // Kerja berat startup ditunda, bukan bersamaan frame pertama.
        assertTrue(ServiceLocator.ENGINE_HEAVY_STEP_DELAY_MS >= 3_000L)
        assertTrue(
            com.example.ui.MainBackupViewModel.FIRST_RESUME_FULL_SCAN_DELAY_MS >= 3_000L
        )

        // Log asinkron tetap menulis baris yang bisa dibaca kembali.
        com.example.logging.BackgroundEventLog.appendAsync(
            context, "STARTUP_TIMING", "AnrGuard", "TEST", "beta15"
        )
        var tail = ""
        repeat(50) {
            tail = com.example.logging.BackgroundEventLog.readTail(context)
            if (tail.contains("STARTUP_TIMING")) return@repeat
            Thread.sleep(20L)
        }
        assertTrue(tail.contains("STARTUP_TIMING"))
    }
    @Test
    fun beta16Migration34DropsRuntimeIndexesBeforeRoomValidation() {
        val dbName = "beta16-migration-${System.nanoTime()}.db"
        context.deleteDatabase(dbName)
        try {
            // Buat skema v4 asli Room, lalu mundurkan menjadi keadaan v3
            // pengguna lama: tabel notifikasi belum ada, enam indeks runtime
            // ekstra ada, dan marker beta.15 sudah done=1.
            val created = Room.databaseBuilder(context, BackupDatabase::class.java, dbName)
                .allowMainThreadQueries()
                .build()
            created.openHelper.writableDatabase
            created.close()

            val path = context.getDatabasePath(dbName)
            val raw = android.database.sqlite.SQLiteDatabase.openDatabase(
                path.path, null, android.database.sqlite.SQLiteDatabase.OPEN_READWRITE
            )
            raw.execSQL("DROP TABLE IF EXISTS queued_notifications")
            raw.execSQL("DROP TABLE IF EXISTS notification_dedup")
            raw.execSQL("DROP TABLE IF EXISTS collection_folders")
            raw.execSQL("DROP TABLE IF EXISTS collection_folder_items")
            raw.execSQL("DROP TABLE IF EXISTS collection_favorites")
            listOf(
                "CREATE INDEX index_backup_items_sourceUri ON backup_items(sourceUri)",
                "CREATE INDEX index_backup_items_createdAt ON backup_items(createdAt DESC)",
                "CREATE INDEX index_backup_items_name_size ON backup_items(displayName, sizeBytes)",
                "CREATE INDEX index_backup_items_status_updatedAt ON backup_items(status, updatedAt DESC)",
                "CREATE INDEX index_backup_items_status_createdAt ON backup_items(status, createdAt DESC)",
                "CREATE INDEX index_activity_logs_forwarded ON activity_logs(forwardedToTelegram, createdAt)",
                "CREATE TABLE IF NOT EXISTS runtime_index_marker " +
                    "(id INTEGER PRIMARY KEY, done INTEGER NOT NULL)",
                "INSERT OR REPLACE INTO runtime_index_marker (id, done) VALUES (1, 1)"
            ).forEach { raw.execSQL(it) }
            raw.version = 3
            raw.close()

            // Membuka database menjalankan MIGRATION_3_4 + validasi Room +
            // onOpen. Tanpa drop indeks runtime, validasi TableInfo gagal.
            val migrated = Room.databaseBuilder(context, BackupDatabase::class.java, dbName)
                .addMigrations(
                    BackupDatabase.MIGRATION_3_4,
                    BackupDatabase.MIGRATION_4_5,
                    BackupDatabase.MIGRATION_5_6
                )
                .addCallback(BackupDatabase.runtimeIndexCallback)
                .allowMainThreadQueries()
                .build()
            try {
                val sqlite = migrated.openHelper.writableDatabase
                val indexNames = BackupDatabase.RUNTIME_INDEX_NAMES
                    .joinToString(",") { "'$it'" }
                val runtimeIndexCount = sqlite.query(
                    "SELECT COUNT(*) FROM sqlite_master " +
                        "WHERE type = 'index' AND name IN ($indexNames)"
                ).use { cursor ->
                    assertTrue(cursor.moveToFirst())
                    cursor.getInt(0)
                }
                // Dibuang sebelum validasi, lalu dibuat ulang oleh onOpen.
                assertEquals(6, runtimeIndexCount)
                val markerDone = sqlite.query(
                    "SELECT done FROM runtime_index_marker WHERE id = 1"
                ).use { cursor ->
                    assertTrue(cursor.moveToFirst())
                    cursor.getInt(0)
                }
                assertEquals(1, markerDone)
                val queuedTableCount = sqlite.query(
                    "SELECT COUNT(*) FROM sqlite_master " +
                        "WHERE type = 'table' AND name = 'queued_notifications'"
                ).use { cursor ->
                    assertTrue(cursor.moveToFirst())
                    cursor.getInt(0)
                }
                assertEquals(1, queuedTableCount)
            } finally {
                migrated.close()
            }
        } finally {
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun beta16AnrGuardOnlyMonitorsStartupOrForeground() {
        val guard = com.example.logging.AnrGuard
        // Jendela startup: dipantau walau background.
        assertTrue(guard.shouldMonitor(false, 1_000L, 61_000L))
        // Setelah startup dan background: berhenti, tidak cegah deep sleep.
        assertFalse(guard.shouldMonitor(false, 61_000L, 61_000L))
        assertFalse(guard.shouldMonitor(false, 999_000L, 61_000L))
        // Foreground selalu dipantau.
        assertTrue(guard.shouldMonitor(true, 999_000L, 61_000L))
        assertTrue(ServiceLocator.ENGINE_UI_START_DELAY_MS >= 3_000L)
    }
}
