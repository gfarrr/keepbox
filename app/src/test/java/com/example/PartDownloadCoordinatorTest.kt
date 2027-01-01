package com.example

import com.example.backup.ClaimResult
import com.example.backup.PartClaim
import com.example.backup.PartDownloadCoordinator
import com.example.backup.PartDownloadState
import com.example.backup.PartFingerprint
import com.example.backup.PartOutcome
import com.example.backup.PartOwner
import com.example.backup.PartSpec
import com.example.backup.RegisterResult
import com.example.backup.RejectReason
import java.util.concurrent.Callable
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class PartDownloadCoordinatorTest {

    private fun specs(count: Int, partSize: Long = 100L): List<PartSpec> =
        (1..count).map { PartSpec(it, "file-$it", "sha-$it", partSize) }

    private fun fingerprint(partIndex: Int, partSize: Long = 100L): PartFingerprint =
        PartFingerprint("file-$partIndex", "sha-$partIndex", partSize)

    private fun registered(count: Int, partSize: Long = 100L): PartDownloadCoordinator {
        val coordinator = PartDownloadCoordinator()
        assertEquals(
            RegisterResult.Registered,
            coordinator.registerItem(ITEM, count * partSize, specs(count, partSize)),
        )
        return coordinator
    }

    private fun ClaimResult.claim(): PartClaim = when (this) {
        is ClaimResult.Claimed -> claim
        else -> fail("expected Claimed but was $this").let { throw AssertionError() }
    }

    private fun ClaimResult.follow(): ClaimResult.Follow = when (this) {
        is ClaimResult.Follow -> this
        else -> fail("expected Follow but was $this").let { throw AssertionError() }
    }

    @Test
    fun meetInMiddle_previewFromStart_restoreFromEnd_followInFlightPart() = runBlocking {
        val coordinator = registered(10)
        val claimedIndexes = mutableListOf<Int>()

        // Preview completes 1-3 and is downloading 4.
        repeat(3) {
            val claim = coordinator.claimNext(PartOwner.PREVIEW, ITEM).claim()
            claimedIndexes += claim.partIndex
            assertTrue(coordinator.markCompleted(claim, verified = true))
        }
        val previewClaim4 = coordinator.claimNext(PartOwner.PREVIEW, ITEM).claim()
        assertEquals(4, previewClaim4.partIndex)
        claimedIndexes += previewClaim4.partIndex

        // Restore joins the active preview: claims from the end, 10 down to 5.
        val restoreOrder = mutableListOf<Int>()
        repeat(6) {
            val claim = coordinator.claimNext(PartOwner.RESTORE, ITEM).claim()
            restoreOrder += claim.partIndex
            claimedIndexes += claim.partIndex
            assertTrue(coordinator.markCompleted(claim, verified = true))
        }
        assertEquals(listOf(10, 9, 8, 7, 6, 5), restoreOrder)

        // Only part 4 remains, owned by preview: restore follows, no duplicate.
        val follow = coordinator.claimNext(PartOwner.RESTORE, ITEM).follow()
        assertEquals(4, follow.partIndex)
        assertEquals(PartOwner.PREVIEW, follow.owner)
        assertFalse(follow.outcome.isCompleted)

        assertTrue(coordinator.markCompleted(previewClaim4, verified = true))
        val outcome = withTimeout(1_000) { follow.outcome.await() }
        assertEquals(PartOutcome.Completed(4, PartOwner.PREVIEW, true), outcome)

        // Every part was claimed exactly once across both owners.
        assertEquals((1..10).toList(), claimedIndexes.sorted())
        assertEquals(ClaimResult.AllCompleted, coordinator.claimNext(PartOwner.RESTORE, ITEM))
        assertTrue(coordinator.isItemComplete(ITEM))
    }

    @Test
    fun viewerClose_abandonThenSettle_restoreReclaimsOnlyAfterSettle() = runBlocking {
        val coordinator = registered(3)
        val preview1 = coordinator.claimNext(PartOwner.PREVIEW, ITEM).claim()
        val preview2 = coordinator.claimNext(PartOwner.PREVIEW, ITEM).claim()
        assertEquals(1, preview1.partIndex)
        assertEquals(2, preview2.partIndex)

        // Viewer closes: both preview parts start abandoning.
        val abandoning = coordinator.abandonAll(PartOwner.PREVIEW, ITEM)
        assertEquals(listOf(1, 2), abandoning.map { it.partIndex })
        assertEquals(
            PartDownloadState.ABANDONING,
            coordinator.partSnapshot(ITEM, 1)?.state,
        )

        // While abandoning, restore must not steal 1/2; preview still counts
        // as active, so restore takes the highest unowned part (3).
        val restore3 = coordinator.claimNext(PartOwner.RESTORE, ITEM).claim()
        assertEquals(3, restore3.partIndex)

        // A follower on an abandoning part is notified only after settle.
        val follow2 = coordinator.followPart(ITEM, 2)
        assertTrue(follow2 != null && !follow2.isCompleted)

        // Preview jobs acknowledge they stopped.
        abandoning.forEach { assertTrue(coordinator.settleAbandon(it)) }
        abandoning.forEach { assertFalse(coordinator.settleAbandon(it)) } // double settle no-op
        val outcome = withTimeout(1_000) { follow2!!.await() }
        assertEquals(
            PartOutcome.Abandoned(2, PartOwner.PREVIEW, preview2.generation),
            outcome,
        )

        // Now restore reclaims from the lowest unowned part.
        assertEquals(1, coordinator.claimNext(PartOwner.RESTORE, ITEM).claim().partIndex)
        assertEquals(2, coordinator.claimNext(PartOwner.RESTORE, ITEM).claim().partIndex)
    }

    @Test
    fun cancelRestore_doesNotDisturbPreview() {
        val coordinator = registered(5)
        val preview1 = coordinator.claimNext(PartOwner.PREVIEW, ITEM).claim()
        val restore5 = coordinator.claimNext(PartOwner.RESTORE, ITEM).claim()
        assertEquals(1, preview1.partIndex)
        assertEquals(5, restore5.partIndex)

        // Restore is cancelled and settles; preview claim stays fully valid.
        val abandoning = coordinator.abandonAll(PartOwner.RESTORE, ITEM)
        assertEquals(listOf(5), abandoning.map { it.partIndex })
        assertEquals(1, coordinator.settleAllAbandoned(PartOwner.RESTORE, ITEM))

        val snapshot1 = coordinator.partSnapshot(ITEM, 1)
        assertEquals(PartDownloadState.CLAIMED, snapshot1?.state)
        assertEquals(PartOwner.PREVIEW, snapshot1?.owner)
        assertEquals(preview1.generation, snapshot1?.generation)
        assertTrue(coordinator.reportProgress(preview1, 50L))
        assertTrue(coordinator.markCompleted(preview1, verified = true))

        // Part 5 is claimable again (preview no longer active, but 2-4 are
        // lower, so a fresh restore goes sequential from 2).
        assertEquals(PartDownloadState.UNOWNED, coordinator.partSnapshot(ITEM, 5)?.state)
        assertEquals(2, coordinator.claimNext(PartOwner.RESTORE, ITEM).claim().partIndex)
    }

    @Test
    fun restoreWithoutPreview_claimsLowestFirst() {
        val coordinator = registered(4)
        assertEquals(1, coordinator.claimNext(PartOwner.RESTORE, ITEM).claim().partIndex)
        assertEquals(2, coordinator.claimNext(PartOwner.RESTORE, ITEM).claim().partIndex)
    }

    @Test
    fun seek_claimSpecificPart_thenSequentialClaimsUnaffected() {
        val coordinator = registered(10)
        val seek = coordinator.claimSpecific(PartOwner.PREVIEW, ITEM, 7).claim()
        assertEquals(7, seek.partIndex)

        // Restore asking for the seek part follows instead of duplicating.
        val follow = coordinator.claimSpecific(PartOwner.RESTORE, ITEM, 7).follow()
        assertEquals(PartOwner.PREVIEW, follow.owner)
        assertEquals(seek.generation, follow.generation)

        // Sequential preview claims still start from the lowest unowned part.
        assertEquals(1, coordinator.claimNext(PartOwner.PREVIEW, ITEM).claim().partIndex)
        assertEquals(2, coordinator.claimNext(PartOwner.PREVIEW, ITEM).claim().partIndex)
    }

    @Test
    fun doubleRelease_isNoOp_andStaleClaimCannotDisturbNewOwner() {
        val coordinator = registered(2)
        val first = coordinator.claimSpecific(PartOwner.PREVIEW, ITEM, 1).claim()
        assertTrue(coordinator.release(first))
        assertFalse(coordinator.release(first)) // double release: no-op
        assertEquals(PartDownloadState.UNOWNED, coordinator.partSnapshot(ITEM, 1)?.state)

        // Part is reclaimed by restore with a newer generation (anti-ABA).
        val second = coordinator.claimSpecific(PartOwner.RESTORE, ITEM, 1).claim()
        assertTrue(second.generation > first.generation)

        // Every stale-token operation is a no-op.
        assertFalse(coordinator.release(first))
        assertFalse(coordinator.requestAbandon(first))
        assertFalse(coordinator.settleAbandon(first))
        assertFalse(coordinator.reportProgress(first, 100L))
        assertFalse(coordinator.markCompleted(first, verified = true))

        val snapshot = coordinator.partSnapshot(ITEM, 1)
        assertEquals(PartDownloadState.CLAIMED, snapshot?.state)
        assertEquals(PartOwner.RESTORE, snapshot?.owner)
        assertTrue(coordinator.markCompleted(second, verified = true))
    }

    @Test
    fun claimAfterCompleted_reportsAlreadyDone() {
        val coordinator = registered(3)
        // Part 2 already in the preview cache, seeded as completed.
        assertTrue(
            coordinator.seedCompleted(ITEM, 2, fingerprint(2), PartOwner.PREVIEW, verified = true)
        )

        val result = coordinator.claimSpecific(PartOwner.RESTORE, ITEM, 2)
        assertEquals(ClaimResult.AlreadyCompleted(2, PartOwner.PREVIEW, true), result)

        // claimNext skips the completed part entirely.
        assertEquals(1, coordinator.claimNext(PartOwner.RESTORE, ITEM).claim().partIndex)
        assertEquals(3, coordinator.claimNext(PartOwner.RESTORE, ITEM).claim().partIndex)
        assertEquals(setOf(2), coordinator.completedPartIndexes(ITEM))
    }

    @Test
    fun abandoningPart_canStillComplete_settleThenNoOps() = runBlocking {
        val coordinator = registered(1)
        val claim = coordinator.claimNext(PartOwner.PREVIEW, ITEM).claim()
        val follow = coordinator.followPart(ITEM, 1)!!
        assertTrue(coordinator.requestAbandon(claim))
        assertTrue(coordinator.requestAbandon(claim)) // idempotent

        // Download finished during cancellation: completion wins.
        assertTrue(coordinator.markCompleted(claim, verified = false))
        assertFalse(coordinator.settleAbandon(claim))
        assertEquals(
            PartOutcome.Completed(1, PartOwner.PREVIEW, false),
            withTimeout(1_000) { follow.await() },
        )
        assertTrue(coordinator.isItemComplete(ITEM))
    }

    @Test
    fun progress_seededMonotonicNoDoubleCount_cappedAtTotal() {
        val coordinator = registered(4) // 4 x 100 = 400 total

        // Seeded completed part counts in full; partial cache seed counts too.
        assertTrue(
            coordinator.seedCompleted(ITEM, 1, fingerprint(1), PartOwner.PREVIEW, verified = true)
        )
        assertTrue(coordinator.seedPartProgress(ITEM, 2, 40L, fingerprint(2)))
        assertEquals(140L, coordinator.progress(ITEM)?.downloadedBytes)

        // Claiming part 2 and reporting less than the seed never goes back;
        // reporting the same bytes twice never double-counts.
        val claim2 = coordinator.claimSpecific(PartOwner.RESTORE, ITEM, 2).claim()
        assertTrue(coordinator.reportProgress(claim2, 30L))
        assertEquals(140L, coordinator.progress(ITEM)?.downloadedBytes)
        assertTrue(coordinator.reportProgress(claim2, 80L))
        assertTrue(coordinator.reportProgress(claim2, 80L))
        assertEquals(180L, coordinator.progress(ITEM)?.downloadedBytes)

        // Seeding over an in-flight part is refused.
        assertFalse(
            coordinator.seedCompleted(ITEM, 2, fingerprint(2), PartOwner.PREVIEW, verified = true)
        )

        assertTrue(coordinator.markCompleted(claim2, verified = true))
        assertEquals(200L, coordinator.progress(ITEM)?.downloadedBytes)

        // Released claim keeps its partial bytes (resumable), progress holds.
        val claim3 = coordinator.claimSpecific(PartOwner.PREVIEW, ITEM, 3).claim()
        assertTrue(coordinator.reportProgress(claim3, 50L))
        assertTrue(coordinator.release(claim3))
        assertEquals(250L, coordinator.progress(ITEM)?.downloadedBytes)

        // Over-reporting one part is capped at the part size and the total.
        val claim4 = coordinator.claimSpecific(PartOwner.RESTORE, ITEM, 4).claim()
        assertTrue(coordinator.reportProgress(claim4, 999_999L))
        assertEquals(350L, coordinator.progress(ITEM)?.downloadedBytes)

        val claim3Again = coordinator.claimSpecific(PartOwner.RESTORE, ITEM, 3).claim()
        assertTrue(coordinator.markCompleted(claim3Again, verified = true))
        assertTrue(coordinator.markCompleted(claim4, verified = true))
        val progress = coordinator.progress(ITEM)
        assertEquals(400L, progress?.downloadedBytes)
        assertEquals(400L, progress?.totalBytes)
        assertEquals(4, progress?.completedParts)
        assertEquals(1f, progress?.fraction)
    }

    @Test
    fun fingerprintMismatch_isRejectedEverywhere() {
        val coordinator = registered(3)
        val wrongSha = PartFingerprint("file-1", "sha-OTHER", 100L)
        val wrongFile = PartFingerprint("file-OTHER", "sha-1", 100L)
        val wrongSize = PartFingerprint("file-1", "sha-1", 999L)

        for (wrong in listOf(wrongSha, wrongFile, wrongSize)) {
            assertEquals(
                ClaimResult.Rejected(RejectReason.FINGERPRINT_MISMATCH),
                coordinator.claimSpecific(PartOwner.PREVIEW, ITEM, 1, wrong),
            )
            assertFalse(coordinator.seedCompleted(ITEM, 1, wrong, PartOwner.PREVIEW, true))
            assertFalse(coordinator.seedPartProgress(ITEM, 1, 10L, wrong))
            assertNull(coordinator.followPart(ITEM, 1, wrong))
        }
        // Nothing was claimed or seeded by the rejected attempts.
        assertEquals(PartDownloadState.UNOWNED, coordinator.partSnapshot(ITEM, 1)?.state)
        assertEquals(0L, coordinator.progress(ITEM)?.downloadedBytes)

        // Re-registering identical parts is fine; different parts are rejected.
        assertEquals(
            RegisterResult.AlreadyRegistered,
            coordinator.registerItem(ITEM, 300L, specs(3)),
        )
        val changed = specs(3).toMutableList().also {
            it[0] = PartSpec(1, "file-1", "sha-CHANGED", 100L)
        }
        assertEquals(
            RegisterResult.Rejected(RejectReason.ALREADY_REGISTERED_WITH_DIFFERENT_PARTS),
            coordinator.registerItem(ITEM, 300L, changed),
        )

        // Unknown item / part are rejected, not crashed.
        assertEquals(
            ClaimResult.Rejected(RejectReason.UNKNOWN_ITEM),
            coordinator.claimNext(PartOwner.PREVIEW, "no-such-item"),
        )
        assertEquals(
            ClaimResult.Rejected(RejectReason.UNKNOWN_PART),
            coordinator.claimSpecific(PartOwner.PREVIEW, ITEM, 99),
        )
    }

    @Test
    fun aliasAndCacheLease_shareOwnershipAndProtectCache() {
        val coordinator = registered(2)
        assertTrue(coordinator.registerAlias("preview-42", ITEM))
        assertTrue(coordinator.registerAlias("preview-42", ITEM)) // idempotent
        assertFalse(coordinator.registerAlias("preview-42", "other-item")) // conflict
        assertEquals(ITEM, coordinator.resolveItemId("preview-42"))

        // Claiming through the preview alias lands on the effective item.
        val claim = coordinator.claimNext(PartOwner.PREVIEW, "preview-42").claim()
        assertEquals(ITEM, claim.effectiveItemId)
        assertEquals(1, claim.partIndex)
        val follow = coordinator.claimSpecific(PartOwner.RESTORE, ITEM, 1).follow()
        assertEquals(PartOwner.PREVIEW, follow.owner)

        // Cache lease taken via alias protects the effective item.
        val lease = coordinator.acquireCacheLease("preview-42")
        assertEquals(ITEM, lease.effectiveItemId)
        assertTrue(coordinator.isCacheLeased(ITEM))
        assertTrue(coordinator.isCacheLeased("preview-42"))
        assertEquals(setOf(ITEM), coordinator.leasedItemIds())
        assertFalse(coordinator.forgetItem(ITEM)) // claimed + leased

        lease.close()
        lease.close() // double close: no-op
        assertTrue(lease.isReleased)
        assertFalse(coordinator.releaseCacheLease(lease))
        assertEquals(0, coordinator.cacheLeaseCount(ITEM))
        assertFalse(coordinator.forgetItem(ITEM)) // still claimed

        assertTrue(coordinator.markCompleted(claim, verified = true))
        val claim2 = coordinator.claimNext(PartOwner.RESTORE, ITEM).claim()
        assertTrue(coordinator.markCompleted(claim2, verified = true))
        assertTrue(coordinator.forgetItem(ITEM))
        assertEquals("preview-42", coordinator.resolveItemId("preview-42")) // alias dropped
        assertNull(coordinator.progress(ITEM))
    }

    @Test
    fun concurrentClaimSpecific_exactlyOneWinner() {
        val coordinator = registered(1)
        val threads = 16
        val pool = Executors.newFixedThreadPool(threads)
        try {
            val start = CountDownLatch(1)
            val futures = (1..threads).map {
                pool.submit(Callable {
                    start.await()
                    coordinator.claimSpecific(PartOwner.PREVIEW, ITEM, 1)
                })
            }
            start.countDown()
            val results = futures.map { it.get(10, TimeUnit.SECONDS) }
            assertEquals(1, results.count { it is ClaimResult.Claimed })
            assertEquals(threads - 1, results.count { it is ClaimResult.Follow })
        } finally {
            pool.shutdownNow()
        }
    }

    @Test
    fun concurrentClaimNext_everyPartClaimedExactlyOnce() {
        val coordinator = registered(10)
        val threads = 10
        val pool = Executors.newFixedThreadPool(threads)
        try {
            val start = CountDownLatch(1)
            val futures = (1..threads).map {
                pool.submit(Callable {
                    start.await()
                    coordinator.claimNext(PartOwner.PREVIEW, ITEM)
                })
            }
            start.countDown()
            val claimed = futures.map { it.get(10, TimeUnit.SECONDS).claim().partIndex }
            assertEquals((1..10).toList(), claimed.sorted())
        } finally {
            pool.shutdownNow()
        }
    }

    private companion object {
        const val ITEM = "item-1"
    }
}
