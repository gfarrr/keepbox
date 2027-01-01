package com.example

import com.example.ui.AlreadyDownloadedDecision
import com.example.ui.CacheReuseDecision
import com.example.ui.DownloadButtonState
import com.example.ui.RestoreActiveProgress
import com.example.ui.RestorePhase
import com.example.ui.RestoreSessionState
import com.example.ui.decideAlreadyDownloaded
import com.example.ui.decideCacheReuse
import com.example.ui.deriveDownloadButtonState
import com.example.ui.hasLocalPresenceEvidence
import com.example.ui.isCloudOnlyBadge
import com.example.ui.restoredCopyDisplayName
import com.example.ui.statusAfterLocalDelete
import com.example.ui.restoreDedupeKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RestoreDownloadUiStateTest {

    private fun derive(
        sessionState: RestoreSessionState? = null,
        activeProgress: RestoreActiveProgress? = null,
        itemId: String = "item-1",
        aliasIds: Set<String> = emptySet(),
        statusRestored: Boolean = false,
        restoredPathExists: Boolean = false,
        isCloudOnly: Boolean = false,
        hasLocalOriginal: Boolean = false,
        nowMs: Long = 100_000L,
        savedExpiryMs: Long = 60_000L
    ): DownloadButtonState = deriveDownloadButtonState(
        sessionState = sessionState,
        activeProgress = activeProgress,
        itemId = itemId,
        aliasIds = aliasIds,
        statusRestored = statusRestored,
        restoredPathExists = restoredPathExists,
        isCloudOnly = isCloudOnly,
        hasLocalOriginal = hasLocalOriginal,
        nowMs = nowMs,
        savedExpiryMs = savedExpiryMs
    )

    private fun progress(
        phase: RestorePhase,
        pct: Int? = null,
        requestedItemId: String? = null,
        itemId: String? = null
    ) = RestoreActiveProgress(
        phase = phase,
        pct = pct,
        requestedItemId = requestedItemId,
        itemId = itemId
    )

    // ---- enabled / isLoading contract ----

    @Test
    fun buttonState_enabledAndLoadingFlags() {
        assertTrue(DownloadButtonState.Idle.enabled)
        assertFalse(DownloadButtonState.Idle.isLoading)

        assertTrue(DownloadButtonState.Failed.enabled)
        assertFalse(DownloadButtonState.Failed.isLoading)

        val loading = listOf(
            DownloadButtonState.Queued,
            DownloadButtonState.Downloading(10),
            DownloadButtonState.Assembling(null),
            DownloadButtonState.Verifying,
            DownloadButtonState.Saving
        )
        loading.forEach { state ->
            assertFalse("$state must guard taps", state.enabled)
            assertTrue("$state must show loading", state.isLoading)
        }

        listOf(DownloadButtonState.Saved, DownloadButtonState.AlreadyOnDevice).forEach { state ->
            assertFalse("$state must guard repeat taps", state.enabled)
            assertFalse("$state is not loading", state.isLoading)
        }
    }

    // ---- derive precedence ----

    @Test
    fun derive_noSignals_isIdle() {
        assertEquals(DownloadButtonState.Idle, derive())
    }

    @Test
    fun derive_sessionQueuedWinsOverEverything() {
        val state = derive(
            sessionState = RestoreSessionState.Queued,
            activeProgress = progress(RestorePhase.DOWNLOADING, pct = 40, itemId = "item-1"),
            statusRestored = true,
            restoredPathExists = true,
            hasLocalOriginal = true
        )
        assertEquals(DownloadButtonState.Queued, state)
    }

    @Test
    fun derive_activeProgressMapsEveryPhase() {
        assertEquals(
            DownloadButtonState.Queued,
            derive(activeProgress = progress(RestorePhase.QUEUED, itemId = "item-1"))
        )
        assertEquals(
            DownloadButtonState.Downloading(42),
            derive(activeProgress = progress(RestorePhase.DOWNLOADING, pct = 42, itemId = "item-1"))
        )
        assertEquals(
            DownloadButtonState.Downloading(null),
            derive(activeProgress = progress(RestorePhase.DOWNLOADING, itemId = "item-1"))
        )
        assertEquals(
            DownloadButtonState.Assembling(7),
            derive(activeProgress = progress(RestorePhase.ASSEMBLING, pct = 7, itemId = "item-1"))
        )
        assertEquals(
            DownloadButtonState.Verifying,
            derive(activeProgress = progress(RestorePhase.VERIFYING, itemId = "item-1"))
        )
        assertEquals(
            DownloadButtonState.Saving,
            derive(activeProgress = progress(RestorePhase.SAVING, itemId = "item-1"))
        )
    }

    @Test
    fun derive_activeProgressPctIsClamped() {
        assertEquals(
            DownloadButtonState.Downloading(100),
            derive(activeProgress = progress(RestorePhase.DOWNLOADING, pct = 140, itemId = "item-1"))
        )
        assertEquals(
            DownloadButtonState.Assembling(0),
            derive(activeProgress = progress(RestorePhase.ASSEMBLING, pct = -5, itemId = "item-1"))
        )
    }

    @Test
    fun derive_activeProgressWinsOverRestoredAndLocal() {
        val state = derive(
            activeProgress = progress(RestorePhase.DOWNLOADING, pct = 90, itemId = "item-1"),
            statusRestored = true,
            restoredPathExists = true,
            hasLocalOriginal = true
        )
        assertEquals(DownloadButtonState.Downloading(90), state)
    }

    @Test
    fun derive_assemblingIsNotSavedEvenWhenRestored() {
        val state = derive(
            sessionState = RestoreSessionState.Saved(path = "/sdcard/Download/a.jpg", atMs = 99_000L),
            activeProgress = progress(RestorePhase.ASSEMBLING, pct = 100, itemId = "item-1"),
            statusRestored = true,
            restoredPathExists = true
        )
        assertEquals(DownloadButtonState.Assembling(100), state)
        assertFalse(state.enabled)
        assertTrue(state.isLoading)
    }

    @Test
    fun derive_activeProgressMatchesRequestedId() {
        val state = derive(
            activeProgress = progress(
                RestorePhase.DOWNLOADING,
                pct = 10,
                requestedItemId = "item-1",
                itemId = "canonical-9"
            )
        )
        assertEquals(DownloadButtonState.Downloading(10), state)
    }

    @Test
    fun derive_activeProgressMatchesAliasIds() {
        val byWorkingId = derive(
            activeProgress = progress(RestorePhase.DOWNLOADING, pct = 10, itemId = "alias-2"),
            aliasIds = setOf("alias-2", "alias-3")
        )
        assertEquals(DownloadButtonState.Downloading(10), byWorkingId)

        val byRequestedId = derive(
            activeProgress = progress(
                RestorePhase.VERIFYING,
                requestedItemId = "alias-3",
                itemId = "canonical-9"
            ),
            aliasIds = setOf("alias-2", "alias-3")
        )
        assertEquals(DownloadButtonState.Verifying, byRequestedId)
    }

    @Test
    fun derive_activeProgressForOtherItemIsIgnored() {
        val state = derive(
            activeProgress = progress(
                RestorePhase.DOWNLOADING,
                pct = 10,
                requestedItemId = "other-1",
                itemId = "other-2"
            ),
            aliasIds = setOf("alias-2")
        )
        assertEquals(DownloadButtonState.Idle, state)
    }

    @Test
    fun derive_recentSavedShowsSaved() {
        val state = derive(
            sessionState = RestoreSessionState.Saved(path = "/sdcard/Download/a.jpg", atMs = 90_000L),
            statusRestored = true,
            restoredPathExists = true
        )
        assertEquals(DownloadButtonState.Saved, state)
        assertFalse(state.enabled)
    }

    @Test
    fun derive_expiredSavedWithRestoredBecomesAlreadyOnDevice() {
        val justExpired = derive(
            sessionState = RestoreSessionState.Saved(path = "/sdcard/Download/a.jpg", atMs = 40_000L),
            statusRestored = true,
            restoredPathExists = true
        )
        assertEquals(DownloadButtonState.AlreadyOnDevice, justExpired)

        val longExpired = derive(
            sessionState = RestoreSessionState.Saved(path = "/sdcard/Download/a.jpg", atMs = 1_000L),
            restoredPathExists = true
        )
        assertEquals(DownloadButtonState.AlreadyOnDevice, longExpired)
    }

    @Test
    fun derive_expiredSavedWithoutRestoredFallsThroughToIdle() {
        val state = derive(
            sessionState = RestoreSessionState.Saved(path = "/sdcard/Download/a.jpg", atMs = 1_000L),
            isCloudOnly = true
        )
        assertEquals(DownloadButtonState.Idle, state)
    }

    @Test
    fun derive_savedWithFutureTimestampCountsAsRecent() {
        val state = derive(
            sessionState = RestoreSessionState.Saved(path = "/sdcard/Download/a.jpg", atMs = 200_000L)
        )
        assertEquals(DownloadButtonState.Saved, state)
    }

    @Test
    fun derive_failedIsRetryableAndWinsOverRestored() {
        val state = derive(
            sessionState = RestoreSessionState.Failed(message = "network", atMs = 99_000L),
            statusRestored = true,
            restoredPathExists = true,
            hasLocalOriginal = true
        )
        assertEquals(DownloadButtonState.Failed, state)
        assertTrue(state.enabled)
        assertFalse(state.isLoading)
    }

    @Test
    fun derive_activeRetryWinsOverPreviousFailure() {
        val state = derive(
            sessionState = RestoreSessionState.Failed(message = "network", atMs = 90_000L),
            activeProgress = progress(RestorePhase.DOWNLOADING, pct = 5, itemId = "item-1")
        )
        assertEquals(DownloadButtonState.Downloading(5), state)
    }

    @Test
    fun derive_restoredCopyProofMeansAlreadyOnDevice() {
        assertEquals(
            DownloadButtonState.AlreadyOnDevice,
            derive(restoredPathExists = true)
        )
        assertEquals(
            DownloadButtonState.AlreadyOnDevice,
            derive(statusRestored = true, restoredPathExists = true)
        )
    }

    @Test
    fun derive_statusRestoredFlagAloneDoesNotLockButton() {
        // Bug beta.1: copy deleted via Keepbox, RESTORED flag remained and
        // the button stayed "Di Perangkat" forever.
        assertEquals(
            DownloadButtonState.Idle,
            derive(statusRestored = true)
        )
        assertEquals(
            DownloadButtonState.Idle,
            derive(statusRestored = true, isCloudOnly = true)
        )
        // Recorded restoredPath but presence scan says missing (copy gone
        // externally): cloud-only wins, button offers download again.
        assertEquals(
            DownloadButtonState.Idle,
            derive(statusRestored = true, restoredPathExists = true, isCloudOnly = true)
        )
    }

    // ---- cloud-only badge / missing evidence ----

    @Test
    fun badge_deletedLocalWithRestoredCopyIsLocalPlusCloud() {
        assertFalse(
            isCloudOnlyBadge(
                isMissingLocal = false,
                sourceUri = "deleted_local://item-1",
                restoredPath = "Download/TelegramAutoBackup/a.jpg"
            )
        )
        assertFalse(
            isCloudOnlyBadge(
                isMissingLocal = false,
                sourceUri = "",
                restoredPath = "/storage/emulated/0/Android/data/x/a.jpg"
            )
        )
    }

    @Test
    fun badge_deletedLocalWithoutRestoredCopyIsCloudOnly() {
        assertTrue(
            isCloudOnlyBadge(
                isMissingLocal = false,
                sourceUri = "deleted_local://item-1",
                restoredPath = null
            )
        )
        assertTrue(
            isCloudOnlyBadge(
                isMissingLocal = false,
                sourceUri = "",
                restoredPath = "  "
            )
        )
    }

    @Test
    fun badge_missingScanWinsOverStaleRestoredPath() {
        assertTrue(
            isCloudOnlyBadge(
                isMissingLocal = true,
                sourceUri = "deleted_local://item-1",
                restoredPath = "Download/TelegramAutoBackup/a.jpg"
            )
        )
        assertFalse(
            isCloudOnlyBadge(
                isMissingLocal = false,
                sourceUri = "content://media/external/images/media/42",
                restoredPath = null
            )
        )
    }

    @Test
    fun missingEvidence_originalOrRestoredCopyCountsAsPresent() {
        assertTrue(hasLocalPresenceEvidence(originalPresent = true, restoredCopyPresent = false))
        assertTrue(hasLocalPresenceEvidence(originalPresent = false, restoredCopyPresent = true))
        assertTrue(hasLocalPresenceEvidence(originalPresent = true, restoredCopyPresent = true))
        assertFalse(hasLocalPresenceEvidence(originalPresent = false, restoredCopyPresent = false))
    }

    @Test
    fun restoredCopyName_parsesRecordedPathAndFallsBack() {
        assertEquals(
            "a (1).jpg",
            restoredCopyDisplayName("Download/TelegramAutoBackup/a (1).jpg", "a.jpg")
        )
        assertEquals(
            "a.jpg",
            restoredCopyDisplayName("/storage/emulated/0/Android/data/x/TelegramAutoBackup/a.jpg", "b.jpg")
        )
        assertEquals("a.jpg", restoredCopyDisplayName(null, "a.jpg"))
        assertEquals("a.jpg", restoredCopyDisplayName("  ", "a.jpg"))
        assertEquals(null, restoredCopyDisplayName(null, " "))
    }

    @Test
    fun statusAfterLocalDelete_downgradesOnlyRestored() {
        assertEquals("COMPLETED", statusAfterLocalDelete("RESTORED"))
        assertEquals("COMPLETED", statusAfterLocalDelete("COMPLETED"))
        assertEquals("QUEUED", statusAfterLocalDelete("QUEUED"))
        assertEquals("NOT_BACKED_UP", statusAfterLocalDelete("NOT_BACKED_UP"))
    }

    @Test
    fun derive_localOriginalMeansAlreadyOnDeviceUnlessCloudOnly() {
        assertEquals(
            DownloadButtonState.AlreadyOnDevice,
            derive(hasLocalOriginal = true, isCloudOnly = false)
        )
        assertEquals(
            DownloadButtonState.Idle,
            derive(hasLocalOriginal = true, isCloudOnly = true)
        )
        assertEquals(
            DownloadButtonState.Idle,
            derive(hasLocalOriginal = false, isCloudOnly = true)
        )
    }

    // ---- dedupe key ----

    @Test
    fun dedupeKey_prefersHashWithSize() {
        assertEquals(
            "hash:abcdef:1234",
            restoreDedupeKey(
                sha256 = "  ABCDEF ",
                sizeBytes = 1234L,
                displayName = "Photo.JPG",
                itemId = "item-1"
            )
        )
        // Same hash but different size is a different key.
        assertFalse(
            restoreDedupeKey("abcdef", 1234L, "Photo.JPG", "item-1") ==
                restoreDedupeKey("abcdef", 999L, "Photo.JPG", "item-2")
        )
        // Duplicate entries of the same file share one key regardless of id/name.
        assertEquals(
            restoreDedupeKey("ABCDEF", 1234L, "Photo.JPG", "item-1"),
            restoreDedupeKey("abcdef", 1234L, "photo (1).jpg", "item-2")
        )
    }

    @Test
    fun dedupeKey_fallsBackToLowercasedNameWithSize() {
        assertEquals(
            "name:photo.jpg:1234",
            restoreDedupeKey(sha256 = null, sizeBytes = 1234L, displayName = " Photo.JPG ", itemId = "item-1")
        )
        assertEquals(
            "name:photo.jpg:1234",
            restoreDedupeKey(sha256 = "   ", sizeBytes = 1234L, displayName = "PHOTO.jpg", itemId = "item-2")
        )
    }

    @Test
    fun dedupeKey_fallsBackToId() {
        assertEquals(
            "id:item-1",
            restoreDedupeKey(sha256 = null, sizeBytes = 1234L, displayName = null, itemId = "item-1")
        )
        assertEquals(
            "id:item-1",
            restoreDedupeKey(sha256 = "", sizeBytes = 0L, displayName = "  ", itemId = " item-1 ")
        )
    }

    // ---- cache reuse ----

    @Test
    fun cacheReuse_sizeAndHashMatchReuses() {
        assertEquals(
            CacheReuseDecision.Reuse,
            decideCacheReuse(
                cachedSizeBytes = 1234L,
                expectedSizeBytes = 1234L,
                expectedSha256 = "ABCDEF",
                cachedSha256 = " abcdef "
            )
        )
    }

    @Test
    fun cacheReuse_mismatchOrMissingHashRedownloads() {
        // Size mismatch.
        assertEquals(
            CacheReuseDecision.Redownload,
            decideCacheReuse(1000L, 1234L, "abcdef", "abcdef")
        )
        // Hash mismatch at the same size.
        assertEquals(
            CacheReuseDecision.Redownload,
            decideCacheReuse(1234L, 1234L, "abcdef", "000000")
        )
        // Expected hash absent: size alone never proves the original.
        assertEquals(
            CacheReuseDecision.Redownload,
            decideCacheReuse(1234L, 1234L, null, "abcdef")
        )
        assertEquals(
            CacheReuseDecision.Redownload,
            decideCacheReuse(1234L, 1234L, "  ", "abcdef")
        )
        // Cached hash not computed yet.
        assertEquals(
            CacheReuseDecision.Redownload,
            decideCacheReuse(1234L, 1234L, "abcdef", null)
        )
        // No cached file.
        assertEquals(
            CacheReuseDecision.Redownload,
            decideCacheReuse(null, 1234L, "abcdef", "abcdef")
        )
    }

    // ---- already downloaded ----

    @Test
    fun alreadyDownloaded_nameSizeHashMatchIsAlreadySaved() {
        assertEquals(
            AlreadyDownloadedDecision.AlreadySaved,
            decideAlreadyDownloaded(
                existingName = "Photo.JPG",
                existingSizeBytes = 1234L,
                existingSha256 = "ABCDEF",
                expectedName = "photo.jpg",
                expectedSizeBytes = 1234L,
                expectedSha256 = "abcdef"
            )
        )
    }

    @Test
    fun alreadyDownloaded_sameNameSizeDifferentHashExportsNewCopy() {
        assertEquals(
            AlreadyDownloadedDecision.ExportNewCopy,
            decideAlreadyDownloaded(
                existingName = "photo.jpg",
                existingSizeBytes = 1234L,
                existingSha256 = "000000",
                expectedName = "photo.jpg",
                expectedSizeBytes = 1234L,
                expectedSha256 = "abcdef"
            )
        )
        // Unverifiable hash is never claimed as already saved either.
        assertEquals(
            AlreadyDownloadedDecision.ExportNewCopy,
            decideAlreadyDownloaded(
                existingName = "photo.jpg",
                existingSizeBytes = 1234L,
                existingSha256 = null,
                expectedName = "photo.jpg",
                expectedSizeBytes = 1234L,
                expectedSha256 = "abcdef"
            )
        )
        assertEquals(
            AlreadyDownloadedDecision.ExportNewCopy,
            decideAlreadyDownloaded(
                existingName = "photo.jpg",
                existingSizeBytes = 1234L,
                existingSha256 = "abcdef",
                expectedName = "photo.jpg",
                expectedSizeBytes = 1234L,
                expectedSha256 = null
            )
        )
    }

    @Test
    fun alreadyDownloaded_missingOrDifferentFileDownloads() {
        // Missing candidate.
        assertEquals(
            AlreadyDownloadedDecision.Download,
            decideAlreadyDownloaded(null, null, null, "photo.jpg", 1234L, "abcdef")
        )
        assertEquals(
            AlreadyDownloadedDecision.Download,
            decideAlreadyDownloaded("  ", 1234L, "abcdef", "photo.jpg", 1234L, "abcdef")
        )
        assertEquals(
            AlreadyDownloadedDecision.Download,
            decideAlreadyDownloaded("photo.jpg", null, "abcdef", "photo.jpg", 1234L, "abcdef")
        )
        // Different name, even with matching hash.
        assertEquals(
            AlreadyDownloadedDecision.Download,
            decideAlreadyDownloaded("other.jpg", 1234L, "abcdef", "photo.jpg", 1234L, "abcdef")
        )
        // Same name, different size.
        assertEquals(
            AlreadyDownloadedDecision.Download,
            decideAlreadyDownloaded("photo.jpg", 999L, "abcdef", "photo.jpg", 1234L, "abcdef")
        )
    }

    @Test
    fun alreadyDownloaded_pendingOrphanAlwaysDownloads() {
        assertEquals(
            AlreadyDownloadedDecision.Download,
            decideAlreadyDownloaded(
                existingName = "photo.jpg",
                existingSizeBytes = 1234L,
                existingSha256 = "abcdef",
                expectedName = "photo.jpg",
                expectedSizeBytes = 1234L,
                expectedSha256 = "abcdef",
                isPendingOrphan = true
            )
        )
    }
}
