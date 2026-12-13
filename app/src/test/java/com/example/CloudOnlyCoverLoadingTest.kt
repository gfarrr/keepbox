package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.backup.BackupAndRestoreOrchestrator
import com.example.backup.BackupMediaMetadataHelper
import com.example.backup.MediaDetectionAndScanner
import com.example.data.db.BackupCategory
import com.example.data.db.BackupDatabase
import com.example.data.db.BackupItemEntity
import com.example.data.db.BackupPartEntity
import com.example.data.db.JobStatus
import com.example.data.prefs.AppPreferencesRepository
import com.example.logging.ActivityLogger
import com.example.network.NetworkPolicyManager
import com.example.network.PairingStepResult
import com.example.network.TelegramApiResult
import com.example.network.TelegramBackupClient
import com.example.network.TelegramPairingManager
import com.example.security.SecureTokenStore
import com.example.ui.CollectionTab
import com.example.ui.SortOption
import com.example.ui.screens.CollectionCoverMemoryCache
import com.example.ui.screens.CollectionScreen
import com.example.ui.theme.TelegramAutoBackupTheme
import com.example.worker.BackupForegroundService
import com.example.worker.BackupSyncWorker
import com.example.worker.SystemDiagnosticTracker
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CloudOnlyCoverLoadingTest {

    @get:Rule
    val composeTestRule = createComposeRule()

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

    private val validToken = "123456789:AAH_cloud_cover_test_token_1234567"
    private val chatId = 987654321L

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("collection_sync_cache", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("collection_cover_unavailable_v1", Context.MODE_PRIVATE).edit().clear().commit()
        File(context.filesDir, "collection_covers").deleteRecursively()
        File(context.cacheDir, "collection_preview").deleteRecursively()
        File(context.cacheDir, "cover_fetch_tmp").deleteRecursively()
        CollectionCoverMemoryCache.clear()

        BackupSyncWorker.getWorkManagerSafe(context)
        BackupSyncWorker.resetSchedulerStateForTesting(context)
        BackupForegroundService.clearRecordedNotifications()
        SystemDiagnosticTracker.clearAll()

        tempRootDir = File(context.cacheDir, "cloud_cover_test_${System.nanoTime()}").apply { mkdirs() }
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
        runBlocking { delay(50L) }
        scanner.stopContinuousBackgroundWatch()
        BackupSyncWorker.resetSchedulerStateForTesting(context)
        ServiceLocator.clearTestOverrides()
        BackupForegroundService.clearRecordedNotifications()
        context.getSharedPreferences("collection_sync_cache", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("collection_cover_unavailable_v1", Context.MODE_PRIVATE).edit().clear().commit()
        File(context.filesDir, "collection_covers").deleteRecursively()
        File(context.cacheDir, "collection_preview").deleteRecursively()
        File(context.cacheDir, "cover_fetch_tmp").deleteRecursively()
        CollectionCoverMemoryCache.clear()
        db.close()
        tokenStore.clearBackupBotConfig()
        tokenStore.clearLoggingBotConfig()
        tempRootDir.deleteRecursively()
    }

    private fun createValidPngBytes(color: Int = 0xFF00BCD4.toInt(), width: Int = 64, height: Int = 64): ByteArray {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(color)
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        bmp.recycle()
        return out.toByteArray()
    }

    private fun buildId3Mp3Header(imageBytes: ByteArray): ByteArray {
        val mime = "image/png\u0000".toByteArray(StandardCharsets.US_ASCII)
        val desc = "\u0000".toByteArray(StandardCharsets.ISO_8859_1)
        val apicPayload = ByteArrayOutputStream().apply {
            write(0) // ISO-8859-1 encoding
            write(mime)
            write(3) // Cover (front)
            write(desc)
            write(imageBytes)
        }.toByteArray()

        val frameHeader = ByteArray(10)
        "APIC".toByteArray(StandardCharsets.US_ASCII).copyInto(frameHeader, 0)
        ByteBuffer.wrap(frameHeader, 4, 4).order(ByteOrder.BIG_ENDIAN).putInt(apicPayload.size)

        val tagPayloadSize = frameHeader.size + apicPayload.size
        val id3Header = ByteArray(10)
        "ID3".toByteArray(StandardCharsets.US_ASCII).copyInto(id3Header, 0)
        id3Header[3] = 3 // ID3v2.3
        id3Header[6] = ((tagPayloadSize ushr 21) and 0x7F).toByte()
        id3Header[7] = ((tagPayloadSize ushr 14) and 0x7F).toByte()
        id3Header[8] = ((tagPayloadSize ushr 7) and 0x7F).toByte()
        id3Header[9] = (tagPayloadSize and 0x7F).toByte()

        return id3Header + frameHeader + apicPayload + ByteArray(2048) { 0x55 }
    }

    private fun buildFlacPictureBlock(imageBytes: ByteArray): ByteArray {
        val mime = "image/png".toByteArray(StandardCharsets.US_ASCII)
        val out = ByteArrayOutputStream()
        val buf = ByteBuffer.allocate(32).order(ByteOrder.BIG_ENDIAN)
        buf.putInt(3) // Front cover
        buf.putInt(mime.size)
        out.write(buf.array(), 0, 8)
        out.write(mime)
        val descBuf = ByteBuffer.allocate(24).order(ByteOrder.BIG_ENDIAN)
        descBuf.putInt(0) // empty description
        descBuf.putInt(64)
        descBuf.putInt(64)
        descBuf.putInt(32)
        descBuf.putInt(0)
        descBuf.putInt(imageBytes.size)
        out.write(descBuf.array())
        out.write(imageBytes)
        return out.toByteArray()
    }

    private fun buildOggOpusHeader(imageBytes: ByteArray): ByteArray {
        val picBlock = buildFlacPictureBlock(imageBytes)
        val b64 = Base64.encodeToString(picBlock, Base64.NO_WRAP)
        val commentEntry = "METADATA_BLOCK_PICTURE=$b64".toByteArray(StandardCharsets.UTF_8)
        val vendor = "libopus".toByteArray(StandardCharsets.UTF_8)

        val packet = ByteArrayOutputStream().apply {
            write("OpusTags".toByteArray(StandardCharsets.US_ASCII))
            write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(vendor.size).array())
            write(vendor)
            write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(1).array())
            write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(commentEntry.size).array())
            write(commentEntry)
        }.toByteArray()

        // Split packet into Ogg segments (max 255 per segment, chunk <= 4 KiB cleanly for small image)
        val segs = ArrayList<Int>()
        var rem = packet.size
        while (rem >= 255) {
            segs.add(255)
            rem -= 255
        }
        segs.add(rem)

        val oggPage = ByteArrayOutputStream()
        oggPage.write("OggS".toByteArray(StandardCharsets.US_ASCII))
        oggPage.write(byteArrayOf(0, 0)) // version + header type
        oggPage.write(ByteArray(8)) // granule
        oggPage.write(ByteArray(12)) // serial/seq/crc
        oggPage.write(segs.size)
        segs.forEach { oggPage.write(it) }
        oggPage.write(packet)
        return oggPage.toByteArray()
    }

    private fun buildMp4M4aWithCovr(imageBytes: ByteArray): ByteArray {
        fun box(type: String, payload: ByteArray): ByteArray {
            val total = 8 + payload.size
            val out = ByteArrayOutputStream(total)
            out.write(ByteBuffer.allocate(4).order(ByteOrder.BIG_ENDIAN).putInt(total).array())
            out.write(type.toByteArray(StandardCharsets.ISO_8859_1))
            out.write(payload)
            return out.toByteArray()
        }
        val ftyp = box("ftyp", "M4A \u0000\u0000\u0000\u0000M4A mp42".toByteArray(StandardCharsets.ISO_8859_1))
        val dataHeader = ByteArray(8)
        val dataBox = box("data", dataHeader + imageBytes)
        val covrBox = box("covr", dataBox)
        val ilstBox = box("ilst", covrBox)
        val metaBox = box("meta", ByteArray(4) + ilstBox)
        val udtaBox = box("udta", metaBox)
        val moovBox = box("moov", udtaBox)
        return ftyp + moovBox
    }

    private fun createCloudItem(
        id: String,
        name: String,
        mime: String,
        category: BackupCategory,
        sizeBytes: Long,
        parts: List<Pair<String, Long>>
    ): BackupItemEntity {
        val item = BackupItemEntity(
            id = id,
            sourceUri = "deleted_local://$id",
            displayName = name,
            mimeType = mime,
            sizeBytes = sizeBytes,
            sha256 = "sha_$id",
            category = category.name,
            status = JobStatus.COMPLETED.name,
            totalParts = parts.size,
            uploadedParts = parts.size,
            uploadedBytes = sizeBytes,
            botId = 101L,
            targetChatId = chatId,
            createdAt = 1_700_000_000_000L,
            updatedAt = 1_700_000_000_000L,
            backedUpAt = 1_700_000_000_000L
        )
        runBlocking {
            db.backupDao().upsertItem(item)
            val partEntities = parts.mapIndexed { idx, (fileId, partSize) ->
                BackupPartEntity(
                    itemId = id,
                    partIndex = idx + 1,
                    totalParts = parts.size,
                    partSizeBytes = partSize,
                    partSha256 = "psha_${id}_${idx + 1}",
                    telegramFileId = fileId,
                    telegramFileUniqueId = "u_${fileId}",
                    telegramMessageId = 9000L + idx,
                    botId = 101L,
                    chatId = chatId,
                    uploadedAt = 1_700_000_000_000L
                )
            }
            db.backupDao().insertPartsBatch(partEntities)
        }
        return item
    }

    @Test
    fun `cloud photo cover uses range fetch stores persistently outside preview cache and survives clearPreviewCacheNow`() = runBlocking {
        val pngBytes = createValidPngBytes()
        val remoteMetaCalls = AtomicInteger(0)
        val rangeDownloads = AtomicInteger(0)
        val fullDownloads = AtomicInteger(0)

        val rangeClient = object : TelegramBackupClient() {
            override suspend fun getRemoteFileMeta(token: String, fileId: String): TelegramApiResult<TelegramBackupClient.TelegramRemoteFileMeta> {
                remoteMetaCalls.incrementAndGet()
                return TelegramApiResult.Success(TelegramBackupClient.TelegramRemoteFileMeta("photos/$fileId.png", pngBytes.size.toLong()))
            }

            override suspend fun downloadFileRangeToBytes(
                token: String,
                filePath: String,
                startInclusive: Long,
                endInclusive: Long
            ): TelegramApiResult<ByteArray> {
                rangeDownloads.incrementAndGet()
                val end = endInclusive.toInt().coerceAtMost(pngBytes.lastIndex)
                return TelegramApiResult.Success(pngBytes.copyOfRange(startInclusive.toInt(), end + 1))
            }

            override suspend fun downloadFileById(
                token: String,
                fileId: String,
                destinationFile: File,
                onProgressBytes: (Long) -> Unit
            ): TelegramApiResult<File> {
                fullDownloads.incrementAndGet()
                return super.downloadFileById(token, fileId, destinationFile, onProgressBytes)
            }
        }
        val rangeOrchestrator = BackupAndRestoreOrchestrator(
            context = context,
            dao = db.backupDao(),
            tokenStore = tokenStore,
            preferences = prefs,
            networkPolicyManager = NetworkPolicyManager(context),
            backupClient = rangeClient,
            logger = logger,
            delayProvider = { _ -> }
        )

        val photoItem = createCloudItem(
            id = "cloud_photo_1",
            name = "Screenshot_cloud.png",
            mime = "image/png",
            category = BackupCategory.PHOTO,
            sizeBytes = pngBytes.size.toLong(),
            parts = listOf("tg_photo_1" to pngBytes.size.toLong())
        )

        val coverFile = rangeOrchestrator.ensureCollectionCoverAndPreview(photoItem)
        assertNotNull("Cloud photo cover must be created", coverFile)
        assertTrue(coverFile!!.exists() && coverFile.length() > 0L)
        assertTrue(
            "Cover must live in persistent filesDir/collection_covers, not cacheDir/collection_preview",
            coverFile.absolutePath.contains("collection_covers")
        )
        assertEquals(0, fullDownloads.get())
        assertEquals(1, remoteMetaCalls.get())
        assertEquals(1, rangeDownloads.get())
        assertNull("Preview cache must NOT be polluted by cover fetch", rangeOrchestrator.getValidCompletedPreviewCacheFile(photoItem))

        // Clearing preview cache MUST NOT delete persistent cover thumbnails!
        File(context.cacheDir, "collection_preview/dummy_preview/video.mp4").apply {
            parentFile?.mkdirs()
            writeBytes(ByteArray(2048))
        }
        rangeOrchestrator.clearPreviewCacheNow()
        assertTrue("Persistent cover MUST survive clearPreviewCacheNow", coverFile.exists() && coverFile.length() > 0L)

        // Calling ensureCollectionCoverAndPreview again must reuse persistent disk cover with 0 network calls!
        val cachedCover = rangeOrchestrator.ensureCollectionCoverAndPreview(photoItem)
        assertNotNull(cachedCover)
        assertEquals(1, rangeDownloads.get())
    }

    @Test
    fun `cloud music large multi-part FLAC OGG OPUS M4A MP3 extract cover art from small header slice`() = runBlocking {
        val pngBytes = createValidPngBytes(color = 0xFFE91E63.toInt())
        val flacHeader = run {
            val picBlock = buildFlacPictureBlock(pngBytes)
            val hdr = byteArrayOf(
                'f'.code.toByte(), 'L'.code.toByte(), 'a'.code.toByte(), 'C'.code.toByte(),
                (0x80 or 6).toByte(),
                ((picBlock.size ushr 16) and 0xFF).toByte(),
                ((picBlock.size ushr 8) and 0xFF).toByte(),
                (picBlock.size and 0xFF).toByte()
            )
            hdr + picBlock + ByteArray(1024)
        }
        val mp3Header = buildId3Mp3Header(pngBytes)
        val oggHeader = buildOggOpusHeader(pngBytes)
        val m4aHeader = buildMp4M4aWithCovr(pngBytes)

        val headersByFileId = mapOf(
            "tg_flac_52mb_p1" to (flacHeader to 20L * 1024L * 1024L),
            "tg_mp3_p1" to (mp3Header to 4L * 1024L * 1024L),
            "tg_opus_p1" to (oggHeader to 3L * 1024L * 1024L),
            "tg_m4a_p1" to (m4aHeader to 8L * 1024L * 1024L)
        )
        val downloadedRanges = ConcurrentHashMap<String, Int>()

        val audioClient = object : TelegramBackupClient() {
            override suspend fun getRemoteFileMeta(token: String, fileId: String): TelegramApiResult<TelegramBackupClient.TelegramRemoteFileMeta> {
                val pair = headersByFileId[fileId]
                    ?: return TelegramApiResult.Error(404, 404, "Not found", false)
                return TelegramApiResult.Success(TelegramBackupClient.TelegramRemoteFileMeta("audio/$fileId", pair.second))
            }

            override suspend fun downloadFileRangeToBytes(
                token: String,
                filePath: String,
                startInclusive: Long,
                endInclusive: Long
            ): TelegramApiResult<ByteArray> {
                val id = filePath.substringAfterLast('/')
                val bytes = headersByFileId.getValue(id).first
                val safeEnd = endInclusive.toInt().coerceAtMost(bytes.lastIndex)
                val slice = bytes.copyOfRange(startInclusive.toInt().coerceAtLeast(0), safeEnd + 1)
                downloadedRanges.merge(id, slice.size) { a, b -> a + b }
                return TelegramApiResult.Success(slice)
            }
        }
        val audioOrchestrator = BackupAndRestoreOrchestrator(
            context = context,
            dao = db.backupDao(),
            tokenStore = tokenStore,
            preferences = prefs,
            networkPolicyManager = NetworkPolicyManager(context),
            backupClient = audioClient,
            logger = logger,
            delayProvider = { _ -> }
        )

        val items = listOf(
            createCloudItem(
                id = "music_flac_52mb",
                name = "Tak Panda.flac",
                mime = "audio/flac",
                category = BackupCategory.MUSIC,
                sizeBytes = 52L * 1024L * 1024L,
                parts = listOf(
                    "tg_flac_52mb_p1" to 20L * 1024L * 1024L,
                    "tg_flac_52mb_p2" to 20L * 1024L * 1024L,
                    "tg_flac_52mb_p3" to 12L * 1024L * 1024L
                )
            ),
            createCloudItem("music_mp3", "song.mp3", "audio/mpeg", BackupCategory.MUSIC, 4L * 1024L * 1024L, listOf("tg_mp3_p1" to 4L * 1024L * 1024L)),
            createCloudItem("music_opus", "track.opus", "audio/opus", BackupCategory.MUSIC, 3L * 1024L * 1024L, listOf("tg_opus_p1" to 3L * 1024L * 1024L)),
            createCloudItem("music_m4a", "album.m4a", "audio/mp4", BackupCategory.MUSIC, 8L * 1024L * 1024L, listOf("tg_m4a_p1" to 8L * 1024L * 1024L))
        )

        for (item in items) {
            val cover = audioOrchestrator.ensureCollectionCoverAndPreview(item)
            assertNotNull("Expected cover for ${item.displayName}", cover)
            assertTrue(cover!!.exists() && cover.length() > 0L)
            val decoded = BitmapFactory.decodeFile(cover.absolutePath)
            assertNotNull("Saved cover must decode as valid bitmap for ${item.displayName}", decoded)
            decoded?.recycle()
        }
        assertTrue("52 MB FLAC downloaded <= 512 KiB", (downloadedRanges["tg_flac_52mb_p1"] ?: Int.MAX_VALUE) <= 512 * 1024)
    }

    @Test
    fun `missing artwork or permanent HTTP error is cached so failed items do not retry and waste quota`() = runBlocking {
        val plainAudioBytes = ByteArray(1024) { 0x11 } // No ID3 / FLAC / OGG / M4A artwork
        val metaCalls = AtomicInteger(0)

        val quotaGuardClient = object : TelegramBackupClient() {
            override suspend fun getRemoteFileMeta(token: String, fileId: String): TelegramApiResult<TelegramBackupClient.TelegramRemoteFileMeta> {
                metaCalls.incrementAndGet()
                return when (fileId) {
                    "tg_404" -> TelegramApiResult.Error(400, 400, "Bad Request: invalid file_id", isRetryable = false)
                    else -> TelegramApiResult.Success(TelegramBackupClient.TelegramRemoteFileMeta("audio/$fileId", plainAudioBytes.size.toLong()))
                }
            }

            override suspend fun downloadFileRangeToBytes(
                token: String,
                filePath: String,
                startInclusive: Long,
                endInclusive: Long
            ): TelegramApiResult<ByteArray> = TelegramApiResult.Success(plainAudioBytes)
        }
        val orch = BackupAndRestoreOrchestrator(
            context = context,
            dao = db.backupDao(),
            tokenStore = tokenStore,
            preferences = prefs,
            networkPolicyManager = NetworkPolicyManager(context),
            backupClient = quotaGuardClient,
            logger = logger,
            delayProvider = { _ -> }
        )

        val noArtAudio = createCloudItem("no_art_opus", "no_cover.opus", "audio/opus", BackupCategory.MUSIC, 1024L, listOf("tg_no_art" to 1024L))
        val notFoundPhoto = createCloudItem("gone_photo", "gone.jpg", "image/jpeg", BackupCategory.PHOTO, 2048L, listOf("tg_404" to 2048L))

        assertNull(orch.ensureCollectionCoverAndPreview(noArtAudio))
        assertNull(orch.ensureCollectionCoverAndPreview(notFoundPhoto))
        assertEquals(2, metaCalls.get())
        assertTrue(orch.isRemoteCoverKnownUnavailable(noArtAudio))
        assertTrue(orch.isRemoteCoverKnownUnavailable(notFoundPhoto))

        // Repeat calls MUST NOT touch Telegram again!
        assertNull(orch.ensureCollectionCoverAndPreview(noArtAudio))
        assertNull(orch.ensureCollectionCoverAndPreview(notFoundPhoto))
        assertEquals("Unavailable items must NOT trigger repeat Telegram requests", 2, metaCalls.get())
    }

    @Test
    fun `cancelling off-screen cover fetch aborts request without blacklisting and frees concurrency slot`() = runBlocking {
        val pngBytes = createValidPngBytes()
        val fetchStarted = CompletableDeferred<Unit>()
        val releaseFetch = CompletableDeferred<Unit>()
        val fetchAttemptCount = AtomicInteger(0)

        val cancellableClient = object : TelegramBackupClient() {
            override suspend fun getRemoteFileMeta(token: String, fileId: String): TelegramApiResult<TelegramBackupClient.TelegramRemoteFileMeta> {
                return TelegramApiResult.Success(TelegramBackupClient.TelegramRemoteFileMeta("photos/$fileId", pngBytes.size.toLong()))
            }

            override suspend fun downloadFileRangeToBytes(
                token: String,
                filePath: String,
                startInclusive: Long,
                endInclusive: Long
            ): TelegramApiResult<ByteArray> {
                val attempt = fetchAttemptCount.incrementAndGet()
                if (attempt == 1) {
                    fetchStarted.complete(Unit)
                    releaseFetch.await()
                }
                return TelegramApiResult.Success(pngBytes)
            }
        }
        val orch = BackupAndRestoreOrchestrator(
            context = context,
            dao = db.backupDao(),
            tokenStore = tokenStore,
            preferences = prefs,
            networkPolicyManager = NetworkPolicyManager(context),
            backupClient = cancellableClient,
            logger = logger,
            delayProvider = { _ -> }
        )

        val item = createCloudItem("scroll_photo", "scroll.png", "image/png", BackupCategory.PHOTO, pngBytes.size.toLong(), listOf("tg_scroll" to pngBytes.size.toLong()))

        val offScreenJob = launch {
            orch.ensureCollectionCoverAndPreview(item)
        }
        fetchStarted.await()
        offScreenJob.cancel()
        offScreenJob.join()

        // Cancellation MUST NOT mark the item as unavailable!
        assertFalse("Cancelled off-screen request must not blacklist cover", orch.isRemoteCoverKnownUnavailable(item))

        // Scrolling back onto screen fetches and persists the cover cleanly
        val coverAfterScrollBack = orch.ensureCollectionCoverAndPreview(item)
        assertNotNull(coverAfterScrollBack)
        assertTrue(coverAfterScrollBack!!.exists() && coverAfterScrollBack.length() > 0L)
        assertEquals(2, fetchAttemptCount.get())
    }

    @Test
    fun `collection screen displays cloud-only cover and preserves local-plus-cloud cover without blocking scroll`() {
        val pngCloud = createValidPngBytes(color = 0xFF22D3EE.toInt())
        val pngLocal = createValidPngBytes(color = 0xFF10B981.toInt())

        val localFile = File(tempRootDir, "local_photo.png").apply { writeBytes(pngLocal) }
        val localItem = BackupItemEntity(
            id = "local_plus_cloud_1",
            sourceUri = Uri.fromFile(localFile).toString(),
            displayName = "local_photo.png",
            mimeType = "image/png",
            sizeBytes = pngLocal.size.toLong(),
            sha256 = "sha_local_1",
            category = BackupCategory.PHOTO.name,
            status = JobStatus.COMPLETED.name,
            totalParts = 1,
            uploadedParts = 1,
            uploadedBytes = pngLocal.size.toLong(),
            botId = 101L,
            targetChatId = chatId,
            createdAt = 1_700_000_002_000L,
            updatedAt = 1_700_000_002_000L,
            backedUpAt = 1_700_000_002_000L
        )
        val cloudPhotoItem = createCloudItem(
            id = "ui_cloud_photo",
            name = "cloud_pic.png",
            mime = "image/png",
            category = BackupCategory.PHOTO,
            sizeBytes = pngCloud.size.toLong(),
            parts = listOf("tg_ui_cloud_photo" to pngCloud.size.toLong())
        )
        val cloudNoCoverOpus = createCloudItem(
            id = "ui_cloud_no_cover",
            name = "voice_note.opus",
            mime = "audio/opus",
            category = BackupCategory.MUSIC,
            sizeBytes = 1024L,
            parts = listOf("tg_ui_no_cover" to 1024L)
        )

        val uiClient = object : TelegramBackupClient() {
            override suspend fun getRemoteFileMeta(token: String, fileId: String): TelegramApiResult<TelegramBackupClient.TelegramRemoteFileMeta> {
                val len = if (fileId == "tg_ui_cloud_photo") pngCloud.size.toLong() else 1024L
                return TelegramApiResult.Success(TelegramBackupClient.TelegramRemoteFileMeta("files/$fileId", len))
            }

            override suspend fun downloadFileRangeToBytes(
                token: String,
                filePath: String,
                startInclusive: Long,
                endInclusive: Long
            ): TelegramApiResult<ByteArray> {
                return if (filePath.endsWith("tg_ui_cloud_photo")) {
                    TelegramApiResult.Success(pngCloud)
                } else {
                    TelegramApiResult.Success(ByteArray(1024))
                }
            }
        }
        val uiOrchestrator = BackupAndRestoreOrchestrator(
            context = context,
            dao = db.backupDao(),
            tokenStore = tokenStore,
            preferences = prefs,
            networkPolicyManager = NetworkPolicyManager(context),
            backupClient = uiClient,
            logger = logger,
            delayProvider = { _ -> }
        )
        ServiceLocator.setTestOverrides(
            dao = db.backupDao(),
            preferences = prefs,
            orchestrator = uiOrchestrator,
            mediaScanner = scanner
        )

        val allItems = listOf(localItem, cloudPhotoItem, cloudNoCoverOpus)
        composeTestRule.setContent {
            TelegramAutoBackupTheme(themeMode = "DARK") {
                CollectionScreen(
                    items = allItems,
                    missingLocalItemIds = setOf(cloudPhotoItem.id, cloudNoCoverOpus.id),
                    selectedTab = CollectionTab.ALL,
                    searchQuery = "",
                    sortOption = SortOption.NEWEST,
                    onSelectTab = {},
                    onSearchQueryChange = {},
                    onSortOptionChange = {},
                    onItemClick = {},
                    onRestoreClick = {},
                    onPickFilesToBackup = {}
                )
            }
        }

        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithTag("cover_image_${cloudPhotoItem.id}", useUnmergedTree = true)
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeTestRule.onNodeWithTag("cover_image_${cloudPhotoItem.id}", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("cover_image_${localItem.id}", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("catalog_item_${cloudNoCoverOpus.id}").assertIsDisplayed()
        assertNotNull(uiOrchestrator.getExistingPersistentCoverFile(cloudPhotoItem))
    }
}
