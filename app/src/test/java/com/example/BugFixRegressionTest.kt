package com.example

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.backup.BackupAndRestoreOrchestrator
import com.example.backup.MediaCandidateSummary
import com.example.backup.ProgressiveMediaPartSlot
import com.example.backup.ProgressiveMediaSession
import com.example.backup.ProgressiveTelegramDataSource
import com.example.data.db.BackupCategory
import com.example.data.db.BackupDao
import com.example.data.db.BackupDatabase
import com.example.data.db.BackupItemEntity
import com.example.data.db.BackupPartEntity
import com.example.data.db.CollectionBackupBadgeState
import com.example.data.db.JobStatus
import com.example.data.db.QUEUED_BACKUP_STATUSES
import com.example.data.db.TransferCanonicalStatus
import com.example.data.db.canonicalTransferStatus
import com.example.data.db.collectionBadgeState
import com.example.data.db.distinctForActivity
import com.example.data.prefs.AppPreferencesRepository
import com.example.logging.ActivityLogger
import com.example.network.NetworkPolicyManager
import com.example.network.TelegramBackupClient
import com.example.network.TelegramLoggingClient
import com.example.security.SecureTokenStore
import com.example.security.VerifiedBotConfig
import com.example.ui.CollectionTab
import com.example.ui.MainBackupViewModel
import com.example.ui.SortOption
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BugFixRegressionTest {

    private lateinit var context: Context
    private lateinit var database: BackupDatabase
    private lateinit var dao: BackupDao
    private lateinit var preferences: AppPreferencesRepository
    private lateinit var tokenStore: SecureTokenStore
    private lateinit var logger: ActivityLogger
    private lateinit var orchestrator: BackupAndRestoreOrchestrator
    private lateinit var tempDir: File

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, BackupDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = database.backupDao()
        preferences = AppPreferencesRepository(context)
        tokenStore = SecureTokenStore(context)
        logger = ActivityLogger(
            dao = dao,
            tokenStore = tokenStore,
            preferences = preferences,
            loggingClient = TelegramLoggingClient()
        )
        orchestrator = BackupAndRestoreOrchestrator(
            context = context,
            dao = dao,
            tokenStore = tokenStore,
            preferences = preferences,
            networkPolicyManager = NetworkPolicyManager(context),
            backupClient = TelegramBackupClient(),
            logger = logger
        )
        tempDir = File(context.cacheDir, "bugfix_regression_test_${System.nanoTime()}").apply {
            mkdirs()
        }
    }

    @After
    fun tearDown() {
        database.close()
        tempDir.deleteRecursively()
    }

    @Test
    fun `resolveEffectiveBackupAndParts finds completed backup parts via fallback for synthetic and duplicate items`() = runBlocking {
        val completedItem = BackupItemEntity(
            id = "real_completed_1",
            sourceUri = "deleted_local://photo_1.jpg",
            displayName = "IMG_20250101_120000.jpg",
            mimeType = "image/jpeg",
            category = BackupCategory.PHOTO.name,
            sizeBytes = 250_000L,
            sha256 = "abcdef0123456789abcdef0123456789abcdef0123456789abcdef0123456789",
            status = JobStatus.COMPLETED.name,
            totalParts = 2,
            uploadedParts = 2,
            uploadedBytes = 250_000L,
            botId = 100L,
            targetChatId = 200L,
            createdAt = 1_700_000_000_000L,
            updatedAt = 1_700_000_001_000L,
            backedUpAt = 1_700_000_002_000L
        )
        dao.upsertItem(completedItem)
        dao.insertPart(
            BackupPartEntity(
                itemId = completedItem.id,
                partIndex = 1,
                totalParts = 2,
                partSizeBytes = 150_000L,
                partSha256 = "hash_p1",
                telegramFileId = "tg_file_1",
                telegramFileUniqueId = "uniq_1",
                telegramMessageId = 10L,
                botId = 100L,
                chatId = 200L,
                uploadedAt = 1_700_000_001_000L
            )
        )
        dao.insertPart(
            BackupPartEntity(
                itemId = completedItem.id,
                partIndex = 2,
                totalParts = 2,
                partSizeBytes = 100_000L,
                partSha256 = "hash_p2",
                telegramFileId = "tg_file_2",
                telegramFileUniqueId = "uniq_2",
                telegramMessageId = 12L,
                botId = 100L,
                chatId = 200L,
                uploadedAt = 1_700_000_002_000L
            )
        )

        // Simulasikan item sintetis "device_..." (misal muncul setelah galeri dipindai sebelum sync)
        val syntheticDeviceItem = BackupItemEntity(
            id = "device_content_999",
            sourceUri = "content://media/external/images/media/999",
            displayName = "IMG_20250101_120000.jpg",
            mimeType = "image/jpeg",
            category = BackupCategory.PHOTO.name,
            sizeBytes = 250_000L,
            sha256 = "",
            status = JobStatus.NOT_BACKED_UP.name,
            totalParts = 0,
            uploadedParts = 0,
            uploadedBytes = 0L,
            botId = 0L,
            targetChatId = 0L,
            createdAt = 1_700_000_000_000L,
            updatedAt = 1_700_000_000_000L,
            backedUpAt = null
        )

        val (resolvedItem, resolvedParts) = orchestrator.resolveEffectiveBackupAndParts(syntheticDeviceItem)
        assertEquals("real_completed_1", resolvedItem.id)
        assertEquals(JobStatus.COMPLETED.name, resolvedItem.status)
        assertEquals(2, resolvedParts.size)
        assertEquals(listOf(1, 2), resolvedParts.map { it.partIndex })
    }

    @Test
    fun `deduplicateQueueItemsIfNeeded and mergeFilterAndSortCollectionItems always preserve COMPLETED backup over unbacked duplicate`() = runBlocking {
        val sharedUri = "content://media/external/images/media/42"
        val completedItem = BackupItemEntity(
            id = "item_completed",
            sourceUri = sharedUri,
            displayName = "holiday.jpg",
            mimeType = "image/jpeg",
            category = BackupCategory.PHOTO.name,
            sizeBytes = 100_000L,
            sha256 = "1111111111111111111111111111111111111111111111111111111111111111",
            status = JobStatus.COMPLETED.name,
            totalParts = 1,
            uploadedParts = 1,
            uploadedBytes = 100_000L,
            botId = 1L,
            targetChatId = 2L,
            createdAt = 1_700_000_000_000L,
            updatedAt = 1_700_000_000_000L,
            backedUpAt = 1_700_000_010_000L
        )
        val unbackedDuplicate = BackupItemEntity(
            id = "item_unbacked_bigger",
            sourceUri = sharedUri,
            displayName = "holiday.jpg",
            mimeType = "image/jpeg",
            category = BackupCategory.PHOTO.name,
            sizeBytes = 200_000L, // lebih besar namun belum di-backup
            sha256 = "",
            status = JobStatus.NOT_BACKED_UP.name,
            totalParts = 0,
            uploadedParts = 0,
            uploadedBytes = 0L,
            botId = 0L,
            targetChatId = 0L,
            createdAt = 1_700_000_005_000L,
            updatedAt = 1_700_000_005_000L,
            backedUpAt = null
        )
        dao.upsertItem(completedItem)
        dao.upsertItem(unbackedDuplicate)
        dao.insertPart(
            BackupPartEntity(
                itemId = completedItem.id,
                partIndex = 1,
                totalParts = 1,
                partSizeBytes = 100_000L,
                partSha256 = "p_hash",
                telegramFileId = "tg_holiday",
                telegramFileUniqueId = "uniq_holiday",
                telegramMessageId = 99L,
                botId = 1L,
                chatId = 2L,
                uploadedAt = 1_700_000_010_000L
            )
        )

        val deletedCount = orchestrator.deduplicateQueueItemsIfNeeded()
        assertEquals(1, deletedCount)

        val remainingItem = dao.getItemById(completedItem.id)
        assertNotNull(remainingItem)
        assertEquals(JobStatus.COMPLETED.name, remainingItem!!.status)
        assertEquals(1, dao.getPartsForItem(completedItem.id).size)

        // Uji mergeFilterAndSortCollectionItems: COMPLETED harus tetap menang melawan kandidat galeri dengan nama sama walau ukuran lebih besar
        val merged = MainBackupViewModel.mergeFilterAndSortCollectionItems(
            dbItems = listOf(completedItem),
            deviceCandidates = listOf(
                MediaCandidateSummary(
                    uri = Uri.parse("content://media/external/images/media/42"),
                    displayName = "holiday.jpg",
                    sizeBytes = 200_000L,
                    mimeType = "image/jpeg",
                    dateAddedMillis = 1_700_000_005_000L
                )
            ),
            deletedHiddenUris = emptySet(),
            deletedLocalOnlyUris = emptySet(),
            tab = CollectionTab.ALL,
            query = "",
            sort = SortOption.NEWEST
        )
        assertEquals(1, merged.size)
        assertEquals(CollectionBackupBadgeState.SUDAH_BACKUP, merged.first().collectionBadgeState)
    }

    @Test
    fun `isOriginalLocalFilePresent distinguishes missing local file from local file available`() {
        val existingFile = File(tempDir, "present.jpg").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }
        val deletedLocalSchemeItem = BackupItemEntity(
            id = "cloud_only_1",
            sourceUri = "deleted_local://present.jpg",
            displayName = "present.jpg",
            mimeType = "image/jpeg",
            category = BackupCategory.PHOTO.name,
            sizeBytes = 4L,
            sha256 = "abc",
            status = JobStatus.COMPLETED.name,
            totalParts = 1,
            uploadedParts = 1,
            uploadedBytes = 4L,
            botId = 1L,
            targetChatId = 2L,
            createdAt = 1L,
            updatedAt = 1L,
            backedUpAt = 2L
        )
        val missingFileItem = deletedLocalSchemeItem.copy(
            id = "cloud_only_2",
            sourceUri = Uri.fromFile(File(tempDir, "does_not_exist.jpg")).toString()
        )
        val presentFileItem = deletedLocalSchemeItem.copy(
            id = "local_and_cloud_3",
            sourceUri = Uri.fromFile(existingFile).toString()
        )

        assertFalse(orchestrator.isOriginalLocalFilePresent(deletedLocalSchemeItem))
        assertFalse(orchestrator.isOriginalLocalFilePresent(missingFileItem))
        assertTrue(orchestrator.isOriginalLocalFilePresent(presentFileItem))
    }

    @Test
    fun `ghost queue - failed retryable at cap and stale duplicate of completed do not count as antre and stale duplicate is cleaned`() = runBlocking {
        fun item(
            id: String,
            sourceUri: String,
            displayName: String,
            sizeBytes: Long,
            sha256: String,
            status: String,
            retryCount: Int = 0,
            allowDuplicateOverride: Boolean = false
        ) = BackupItemEntity(
            id = id,
            sourceUri = sourceUri,
            displayName = displayName,
            mimeType = "image/jpeg",
            category = BackupCategory.PHOTO.name,
            sizeBytes = sizeBytes,
            sha256 = sha256,
            status = status,
            totalParts = 1,
            uploadedParts = if (status == JobStatus.COMPLETED.name) 1 else 0,
            uploadedBytes = if (status == JobStatus.COMPLETED.name) sizeBytes else 0L,
            botId = 101L,
            targetChatId = 1001L,
            createdAt = 1_700_000_000_000L,
            updatedAt = 1_700_000_000_000L,
            backedUpAt = if (status == JobStatus.COMPLETED.name) 1_700_000_010_000L else null,
            retryCount = retryCount,
            lastError = if (status == JobStatus.FAILED_RETRYABLE.name) "sumber ditolak provider" else null,
            allowDuplicateOverride = allowDuplicateOverride
        )

        // Baris selesai hasil duplikat manual: pass dedup lama menyaring
        // keluar allowDuplicateOverride sehingga pending normal dengan
        // konten sama tidak pernah dibersihkan.
        dao.upsertItem(
            item(
                id = "ghost_completed_manual",
                sourceUri = "content://com.android.externalstorage.documents/tree/primary%3ADCIM/document/primary%3ADCIM%2FWhatsApp%2Fghost.jpg",
                displayName = "ghost.jpg",
                sizeBytes = 100_000L,
                sha256 = "aaaa",
                status = JobStatus.COMPLETED.name,
                allowDuplicateOverride = true
            )
        )
        dao.upsertItem(
            item(
                id = "ghost_pending_duplicate",
                sourceUri = "content://media/external/images/media/777",
                displayName = "ghost.jpg",
                sizeBytes = 100_000L,
                sha256 = "aaaa",
                status = JobStatus.QUEUED.name
            )
        )
        // Gagal mencapai batas retry: tampil Gagal di Aktivitas dan
        // dilewati antrean otomatis, jadi bukan "Antre".
        dao.upsertItem(
            item(
                id = "ghost_failed_at_cap",
                sourceUri = "content://media/external/images/media/778",
                displayName = "failed.jpg",
                sizeBytes = 50_000L,
                sha256 = "bbbb",
                status = JobStatus.FAILED_RETRYABLE.name,
                retryCount = 5
            )
        )
        dao.upsertItem(
            item(
                id = "real_queued",
                sourceUri = "content://media/external/images/media/779",
                displayName = "real.jpg",
                sizeBytes = 60_000L,
                sha256 = "cccc",
                status = JobStatus.QUEUED.name
            )
        )

        assertEquals(
            "Hanya antrean nyata yang dihitung di Beranda",
            1,
            dao.observeQueuedCount().first()
        )

        val deleted = orchestrator.deduplicateQueueItemsIfNeeded()
        assertTrue("Duplikat basi harus dibersihkan nyata, bukan hanya disembunyikan", deleted >= 1)
        assertEquals(null, dao.getItemById("ghost_pending_duplicate"))
        assertNotNull(dao.getItemById("ghost_completed_manual"))
        assertNotNull(dao.getItemById("ghost_failed_at_cap"))
        assertEquals(1, dao.observeQueuedCount().first())
    }

    @Test
    fun `ghost queue - failed retryable at cap is not eligible auto work but stays manual`() = runBlocking {
        preferences.setAutoBackupEnabled(true)
        tokenStore.saveBackupBotConfig(
            VerifiedBotConfig(
                token = "101:test-token",
                botId = 101L,
                botUsername = "BackupBot",
                botFirstName = "BackupBot",
                verifiedChatId = 1001L,
                verifiedChatTitle = "BackupChat",
                verifiedUserId = 1L,
                verifiedAt = System.currentTimeMillis(),
                lastCheckedAt = System.currentTimeMillis(),
                lastCheckOk = true
            )
        )
        try {
            dao.upsertItem(
                BackupItemEntity(
                    id = "ghost_failed_only",
                    sourceUri = "content://media/external/images/media/780",
                    displayName = "failed_only.jpg",
                    mimeType = "image/jpeg",
                    category = BackupCategory.PHOTO.name,
                    sizeBytes = 50_000L,
                    sha256 = "dddd",
                    status = JobStatus.FAILED_RETRYABLE.name,
                    totalParts = 1,
                    uploadedParts = 0,
                    uploadedBytes = 0L,
                    botId = 101L,
                    targetChatId = 1001L,
                    createdAt = 1_700_000_000_000L,
                    updatedAt = 1_700_000_000_000L,
                    backedUpAt = null,
                    retryCount = 5,
                    lastError = "Batas percobaan ulang tercapai"
                )
            )
            assertFalse(
                "Item gagal di batas retry tidak boleh membangunkan antrean otomatis berulang",
                orchestrator.hasEligibleTransferWork(isManualTrigger = false)
            )
            assertTrue(orchestrator.hasEligibleTransferWork(isManualTrigger = true))
            assertEquals(0, dao.observeQueuedCount().first())
        } finally {
            tokenStore.clearBackupBotConfig()
        }
    }

    @Test
    fun `ghost queue - retry wait is counted antre and stays visible in Aktivitas waiting`() = runBlocking {
        fun item(id: String, status: String) = BackupItemEntity(
            id = id,
            sourceUri = "content://media/external/images/media/$id",
            displayName = "$id.jpg",
            mimeType = "image/jpeg",
            category = BackupCategory.PHOTO.name,
            sizeBytes = 10_000L,
            sha256 = "sha_$id",
            status = status,
            totalParts = 1,
            uploadedParts = 0,
            uploadedBytes = 0L,
            botId = 101L,
            targetChatId = 1001L,
            createdAt = 1_700_000_000_000L,
            updatedAt = 1_700_000_000_000L,
            backedUpAt = null,
            retryCount = 2,
            nextRetryAt = System.currentTimeMillis() + 60 * 60_000L,
            lastError = "File sumber belum terbaca; dicoba lagi otomatis."
        )

        // Semua status yang dihitung observeQueuedCount harus masuk
        // kategori menunggu/jeda di Aktivitas, bukan Gagal.
        for (status in QUEUED_BACKUP_STATUSES) {
            val canonical = item("parity_$status", status).canonicalTransferStatus
            assertTrue(
                "$status dihitung antrean tetapi kategori Aktivitasnya $canonical",
                canonical == TransferCanonicalStatus.WAITING ||
                    canonical == TransferCanonicalStatus.PAUSED
            )
        }

        val retryWait = item("ghost_retry_wait", JobStatus.RETRY_WAIT.name)
        dao.upsertItem(retryWait)
        assertEquals(1, dao.observeQueuedCount().first())
        assertEquals(TransferCanonicalStatus.WAITING, retryWait.canonicalTransferStatus)

        // Riwayat dibersihkan / item pernah di-dismiss saat masih
        // diklasifikasikan Gagal: item antrean tetap harus terlihat.
        val visible = MainBackupViewModel.filterItemsForTransferActivity(
            items = listOf(retryWait),
            clearedBeforeMillis = retryWait.updatedAt + 1_000L,
            dismissedItemKeys = setOf("${retryWait.id}@${retryWait.updatedAt}")
        )
        assertEquals(listOf(retryWait.id), visible.map { it.id })
    }

    @Test
    fun `ghost queue - pending not hidden behind completed and stale duplicate not shown waiting`() = runBlocking {
        fun item(
            id: String,
            sourceUri: String,
            sizeBytes: Long,
            sha256: String,
            status: String,
            allowDuplicateOverride: Boolean = false
        ) = BackupItemEntity(
            id = id,
            sourceUri = sourceUri,
            displayName = "$id.jpg",
            mimeType = "image/jpeg",
            category = BackupCategory.PHOTO.name,
            sizeBytes = sizeBytes,
            sha256 = sha256,
            status = status,
            totalParts = 1,
            uploadedParts = if (status == JobStatus.COMPLETED.name) 1 else 0,
            uploadedBytes = if (status == JobStatus.COMPLETED.name) sizeBytes else 0L,
            botId = 101L,
            targetChatId = 1001L,
            createdAt = 1_700_000_000_000L,
            updatedAt = 1_700_000_000_000L,
            backedUpAt = if (status == JobStatus.COMPLETED.name) 1_700_000_010_000L else null,
            allowDuplicateOverride = allowDuplicateOverride
        )

        val uriChanged = "content://media/external/images/media/901"
        val completedChanged = item("done_changed", uriChanged, 100_000L, "aaaa", JobStatus.COMPLETED.name)
        // Ukuran berubah + hash belum terisi: masih dihitung antrean,
        // jadi tidak boleh tertutup baris selesai ber-URI sama.
        val pendingChanged = item("pending_changed", uriChanged, 120_000L, "", JobStatus.QUEUED.name)

        val uriStale = "content://media/external/images/media/902"
        val completedStale = item("done_stale", uriStale, 100_000L, "bbbb", JobStatus.COMPLETED.name)
        // URI+ukuran sama dengan yang selesai: duplikat basi, tidak
        // dihitung antrean dan tidak tampil sebagai menunggu.
        val pendingStale = item("pending_stale", uriStale, 100_000L, "", JobStatus.QUEUED.name)

        // Duplikat manual tampil per baris di Aktivitas, jadi dihitung
        // per baris juga di Beranda.
        val override1 = item(
            "override_1", "content://media/external/images/media/903",
            10_000L, "cccc", JobStatus.QUEUED.name, allowDuplicateOverride = true
        )
        val override2 = item(
            "override_2", "content://media/external/images/media/904",
            10_000L, "cccc", JobStatus.QUEUED.name, allowDuplicateOverride = true
        )

        val all = listOf(
            pendingStale, completedStale,
            pendingChanged, completedChanged,
            override1, override2
        )
        all.forEach { dao.upsertItem(it) }

        assertEquals(
            "pending_changed + 2 duplikat manual; pending_stale bukan antrean",
            3,
            dao.observeQueuedCount().first()
        )

        val visibleIds = MainBackupViewModel.filterItemsForTransferActivity(all)
            .map { it.id }
            .toSet()
        assertTrue("pending_changed harus terlihat di Aktivitas", "pending_changed" in visibleIds)
        assertTrue("done_changed harus tetap terlihat", "done_changed" in visibleIds)
        assertTrue("done_stale harus tetap terlihat", "done_stale" in visibleIds)
        assertFalse("pending_stale tidak boleh tampil menunggu", "pending_stale" in visibleIds)
        assertTrue("override_1" in visibleIds && "override_2" in visibleIds)

        // Dedup Aktivitas memisahkan kelas status: baris gagal
        // berkonten sama dengan antrean tetap tampil (tombol ulangnya
        // terjangkau), dan duplikat pending terhadap baris selesai
        // disaring filter antrean basi, bukan oleh dedup.
        val failedSameContent = item(
            "failed_same", "content://media/external/images/media/905",
            10_000L, "dddd", JobStatus.FAILED_RETRYABLE.name
        )
        val queuedSameContent = item(
            "queued_same", "content://media/external/images/media/906",
            10_000L, "dddd", JobStatus.QUEUED.name
        )
        assertEquals(
            setOf("failed_same", "queued_same"),
            listOf(failedSameContent, queuedSameContent).distinctForActivity()
                .map { it.id }.toSet()
        )
        val pendingSameContent = item(
            "pending_same", "content://media/external/images/media/907",
            10_000L, "eeee", JobStatus.QUEUED.name
        )
        val completedSameContent = item(
            "done_same", "content://media/external/images/media/908",
            10_000L, "eeee", JobStatus.COMPLETED.name
        )
        assertEquals(
            listOf("done_same"),
            MainBackupViewModel.filterItemsForTransferActivity(
                listOf(pendingSameContent, completedSameContent)
            ).map { it.id }
        )
    }

    @Test
    fun `ghost queue - active and waiting same content both counted and visible`() = runBlocking {
        fun item(id: String, status: String, sha256: String, sourceUri: String) =
            BackupItemEntity(
                id = id,
                sourceUri = sourceUri,
                displayName = "$id.jpg",
                mimeType = "image/jpeg",
                category = BackupCategory.PHOTO.name,
                sizeBytes = 10_000L,
                sha256 = sha256,
                status = status,
                totalParts = 1,
                uploadedParts = 0,
                uploadedBytes = 0L,
                botId = 101L,
                targetChatId = 1001L,
                createdAt = 1_700_000_000_000L,
                updatedAt = 1_700_000_000_000L,
                backedUpAt = null
            )

        // QUEUED + UPLOADING berkonten sama: badge menghitung 2
        // (1 antre + 1 aktif), jadi Aktivitas harus menampilkan 2.
        val queued = item(
            "pair_queued", JobStatus.QUEUED.name, "ffff",
            "content://media/external/images/media/910"
        )
        val uploading = item(
            "pair_uploading", JobStatus.UPLOADING.name, "ffff",
            "content://media/external/images/media/911"
        )
        // UPLOADING berkonten sama dengan COMPLETED: terhitung Aktif,
        // jadi tidak boleh hilang di balik baris selesai.
        val done = item(
            "pair_done", JobStatus.COMPLETED.name, "gggg",
            "content://media/external/images/media/912"
        ).copy(uploadedParts = 1, uploadedBytes = 10_000L, backedUpAt = 1_700_000_010_000L)
        val uploadingDone = item(
            "pair_uploading_done", JobStatus.UPLOADING.name, "gggg",
            "content://media/external/images/media/913"
        )
        // Tanpa hash dan tanpa URI: tiap baris dihitung sendiri,
        // bukan tergabung kunci kosong.
        val blank1 = item("blank_1", JobStatus.QUEUED.name, "", "")
        val blank2 = item("blank_2", JobStatus.QUEUED.name, " ", " ")

        val all = listOf(queued, uploading, done, uploadingDone, blank1, blank2)
        all.forEach { dao.upsertItem(it) }

        assertEquals(3, dao.observeQueuedCount().first())
        assertEquals(2, dao.observeActiveCount().first())
        assertEquals(1, dao.observeCompletedCount().first())
        assertEquals(
            all.map { it.id }.toSet(),
            MainBackupViewModel.filterItemsForTransferActivity(all)
                .map { it.id }.toSet()
        )

        // FAILED_RETRYABLE bukan riwayat: membersihkan riwayat /
        // dismiss lama tidak boleh menyembunyikan tombol ulangnya.
        val failedRetryable = item(
            "failed_retryable_visible", JobStatus.FAILED_RETRYABLE.name, "hhhh",
            "content://media/external/images/media/914"
        )
        val visibleAfterClear = MainBackupViewModel.filterItemsForTransferActivity(
            items = listOf(failedRetryable),
            clearedBeforeMillis = failedRetryable.updatedAt + 1_000L,
            dismissedItemKeys = setOf(
                "${failedRetryable.id}@${failedRetryable.updatedAt}"
            )
        )
        assertEquals(listOf(failedRetryable.id), visibleAfterClear.map { it.id })
    }

    @OptIn(UnstableApi::class)
    @Test
    fun `ProgressiveTelegramDataSource reads across multi-part slots zero-copy, emits seek hints, and transitions to assembled file`() {
        val part1Bytes = ByteArray(100) { idx -> (idx % 127).toByte() }
        val part2Bytes = ByteArray(80) { idx -> ((idx + 50) % 127).toByte() }
        val part1File = File(tempDir, "part_001.bin").apply { writeBytes(part1Bytes) }
        val part2File = File(tempDir, "part_002.bin").apply { writeBytes(part2Bytes) }
        val assembledFile = File(tempDir, "assembled_final.mp4")

        val seekHintOffsets = mutableListOf<Long>()
        val slot1 = ProgressiveMediaPartSlot(
            partIndex = 1,
            startOffset = 0L,
            partSizeBytes = 100L,
            file = part1File
        ).apply {
            downloadedBytes = 100L
            isCompleted = true
        }
        val slot2 = ProgressiveMediaPartSlot(
            partIndex = 2,
            startOffset = 100L,
            partSizeBytes = 80L,
            file = part2File
        )

        val session = ProgressiveMediaSession(
            itemId = "stream_test_1",
            totalBytes = 180L,
            slots = listOf(slot1, slot2),
            onSeekByteOffsetRequested = { offset -> seekHintOffsets.add(offset) }
        )

        // Request seek hint ke bagian 2 yang belum selesai -> harus memicu callback tepat sekali untuk part 2
        session.requestSeekHint(130L)
        session.requestSeekHint(140L)
        assertEquals(listOf(130L), seekHintOffsets)

        // Tandai part 2 selesai sehingga seluruh stream siap dibaca via ProgressiveTelegramDataSource
        slot2.downloadedBytes = 80L
        slot2.isCompleted = true

        val factory = ProgressiveTelegramDataSource.Factory(DefaultDataSource.Factory(context)) { id ->
            if (id == "stream_test_1") session else null
        }
        val ds = factory.createDataSource()
        val streamUri = ProgressiveTelegramDataSource.buildStreamUri("stream_test_1")

        // Baca rentang lintas batas part_001 -> part_002 (offset 80..139, 60 byte) tanpa snapshot copy
        val totalLen = ds.open(DataSpec.Builder().setUri(streamUri).setPosition(80L).setLength(60L).build())
        assertEquals(60L, totalLen)
        val crossBuffer = ByteArray(60)
        var totalRead = 0
        while (totalRead < 60) {
            val r = ds.read(crossBuffer, totalRead, 60 - totalRead)
            assertTrue(r > 0)
            totalRead += r
        }
        assertEquals(60, totalRead)
        val expectedCross = part1Bytes.sliceArray(80 until 100) + part2Bytes.sliceArray(0 until 40)
        assertArrayEquals(expectedCross, crossBuffer)
        ds.close()

        // Setelah file akhir selesai dirakit (onAssembledComplete), pembacaan membaca langsung dari assembledFile
        assembledFile.writeBytes(part1Bytes + part2Bytes)
        session.onAssembledComplete(assembledFile)

        val openedRemaining = ds.open(DataSpec.Builder().setUri(streamUri).setPosition(0L).build())
        assertEquals(180L, openedRemaining)
        val fullRead = ByteArray(180)
        var offset = 0
        while (offset < 180) {
            val r = ds.read(fullRead, offset, 180 - offset)
            if (r == C.RESULT_END_OF_INPUT) break
            offset += r
        }
        assertEquals(180, offset)
        assertArrayEquals(part1Bytes + part2Bytes, fullRead)
        ds.close()
    }
}
