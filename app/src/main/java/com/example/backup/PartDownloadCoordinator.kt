package com.example.backup

import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred

/**
 * Coordinates who downloads which part of a multi-part item when a preview
 * (streaming viewer/player) and a restore ("Unduh Asli") may work on the
 * same item at the same time, so no part is ever downloaded twice.
 *
 * Thread-safety / locking contract:
 * - Every public function is safe to call from any thread.
 * - All state is guarded by one synchronous [ReentrantLock]. No IO and no
 *   suspension ever happens inside the lock; follower [Deferred]s are
 *   completed only after the lock has been released.
 * - Parts are keyed by `effectiveItemId + partIndex` (partIndex is 1-based,
 *   matching the part entities). A preview id can be aliased to the
 *   effective id with [registerAlias]; every API resolves aliases first.
 *
 * Ownership lifecycle per part:
 * `UNOWNED -> CLAIMED -> COMPLETED`, or `CLAIMED -> ABANDONING -> UNOWNED`
 * when the owner cancels and later acknowledges it has stopped
 * ([requestAbandon] / [abandonAll], then [settleAbandon]). A part in
 * [PartDownloadState.ABANDONING] is not claimable yet, because the old owner
 * may still hold the part file open. [release] is the immediate give-up for
 * a claim that never really started (or failed cleanly).
 *
 * Every claim carries a per-part [PartClaim.generation] that increases on
 * each new claim (anti-ABA): operations with a stale claim token are no-ops
 * returning `false`, so a late callback from a cancelled download can never
 * disturb the part's new owner.
 *
 * Claim policy ([claimNext]):
 * - [PartOwner.PREVIEW] claims the lowest unowned part (sequential playback),
 *   or a specific part via [claimSpecific] for seeks.
 * - [PartOwner.RESTORE] claims the highest unowned part while a preview is
 *   actively claiming parts of the same item (meet-in-the-middle), and the
 *   lowest unowned part otherwise (plain sequential restore, reusing any
 *   parts the preview/cache already completed).
 * - When nothing is unowned but parts are still in flight, [claimNext]
 *   returns [ClaimResult.Follow] for the lowest in-flight part instead of
 *   duplicating work; await its outcome, then call [claimNext] again.
 */
class PartDownloadCoordinator {

    // ------------------------------------------------------------------ types

    private class PartRecord(val spec: PartSpec) {
        var state: PartDownloadState = PartDownloadState.UNOWNED
        var owner: PartOwner? = null
        var generation: Long = 0L
        var completedSource: PartOwner? = null
        var verified: Boolean = false
        var progressBytes: Long = 0L
        val followers = mutableListOf<CompletableDeferred<PartOutcome>>()
    }

    private class ItemRecord(
        val effectiveItemId: String,
        val totalSizeBytes: Long,
        val parts: Map<Int, PartRecord>, // keyed by partIndex, ascending
    ) {
        var progressHighWaterBytes: Long = 0L
    }

    private class PendingCompletion(
        val deferred: CompletableDeferred<PartOutcome>,
        val outcome: PartOutcome,
    )

    private val lock = ReentrantLock()
    private val items = mutableMapOf<String, ItemRecord>()
    private val aliases = mutableMapOf<String, String>() // previewItemId -> effectiveItemId
    private val cacheLeases = mutableMapOf<String, MutableSet<Long>>() // effectiveItemId -> leaseIds
    private var nextLeaseId = 0L

    // ------------------------------------------------------------- registration

    /**
     * Registers an item and its parts so they can be claimed. Call once when
     * a preview or restore session starts (before claiming). Re-registering
     * with identical total size and part fingerprints is a harmless
     * [RegisterResult.AlreadyRegistered]; re-registering with different
     * fingerprints/total is [RegisterResult.Rejected] and changes nothing —
     * call [forgetItem] first if the item genuinely changed. If
     * [effectiveItemId] is a known preview alias it is resolved first.
     */
    fun registerItem(
        effectiveItemId: String,
        totalSizeBytes: Long,
        parts: List<PartSpec>,
    ): RegisterResult {
        require(effectiveItemId.isNotBlank()) { "effectiveItemId must not be blank" }
        require(totalSizeBytes > 0L) { "totalSizeBytes must be > 0" }
        require(parts.isNotEmpty()) { "parts must not be empty" }
        require(parts.distinctBy { it.partIndex }.size == parts.size) { "duplicate partIndex in parts" }
        return lock.withLock {
            val resolvedId = resolveLocked(effectiveItemId)
            val existing = items[resolvedId]
            if (existing != null) {
                val identical = existing.totalSizeBytes == totalSizeBytes &&
                    existing.parts.size == parts.size &&
                    parts.all { spec -> existing.parts[spec.partIndex]?.spec?.fingerprint == spec.fingerprint }
                return@withLock if (identical) {
                    RegisterResult.AlreadyRegistered
                } else {
                    RegisterResult.Rejected(RejectReason.ALREADY_REGISTERED_WITH_DIFFERENT_PARTS)
                }
            }
            val records = parts.sortedBy { it.partIndex }
                .associate { it.partIndex to PartRecord(it) }
            items[resolvedId] = ItemRecord(resolvedId, totalSizeBytes, records)
            RegisterResult.Registered
        }
    }

    /**
     * Maps a preview/session item id to the effective item id that owns the
     * parts, so preview and restore share one ownership table even when they
     * know the item by different ids. Returns false (changing nothing) if
     * [previewItemId] is already aliased to a different item, or is itself a
     * registered item different from [effectiveItemId]. Aliasing an id to
     * itself is a no-op returning true. The effective id is resolved through
     * existing aliases, so alias chains never form.
     */
    fun registerAlias(previewItemId: String, effectiveItemId: String): Boolean {
        require(previewItemId.isNotBlank()) { "previewItemId must not be blank" }
        require(effectiveItemId.isNotBlank()) { "effectiveItemId must not be blank" }
        return lock.withLock {
            val resolvedEffective = resolveLocked(effectiveItemId)
            if (previewItemId == resolvedEffective) return@withLock true
            val existingAlias = aliases[previewItemId]
            if (existingAlias != null) return@withLock existingAlias == resolvedEffective
            if (items.containsKey(previewItemId)) return@withLock false
            aliases[previewItemId] = resolvedEffective
            true
        }
    }

    /** Returns the effective item id for [itemId] (itself if not an alias). */
    fun resolveItemId(itemId: String): String {
        require(itemId.isNotBlank()) { "itemId must not be blank" }
        return lock.withLock { resolveLocked(itemId) }
    }

    /** Removes a preview alias. Returns true if one existed. */
    fun unregisterAlias(previewItemId: String): Boolean {
        require(previewItemId.isNotBlank()) { "previewItemId must not be blank" }
        return lock.withLock { aliases.remove(previewItemId) != null }
    }

    /**
     * Drops all coordinator state for an item (parts, progress, aliases
     * pointing at it). Refused (false) while any part is claimed/abandoning
     * or a cache lease is held, so in-flight work is never orphaned.
     */
    fun forgetItem(itemId: String): Boolean {
        require(itemId.isNotBlank()) { "itemId must not be blank" }
        return lock.withLock {
            val resolvedId = resolveLocked(itemId)
            val item = items[resolvedId] ?: return@withLock false
            val busy = item.parts.values.any {
                it.state == PartDownloadState.CLAIMED || it.state == PartDownloadState.ABANDONING
            }
            if (busy || cacheLeases[resolvedId]?.isNotEmpty() == true) return@withLock false
            items.remove(resolvedId)
            aliases.entries.removeAll { it.value == resolvedId }
            true
        }
    }

    // ------------------------------------------------------------------ claims

    /**
     * Claims the next part for [owner] using the policy described on the
     * class: preview takes the lowest unowned part; restore takes the
     * highest unowned part while a preview is active on the item, otherwise
     * the lowest. Completed parts are always skipped. If no part is unowned
     * but some are in flight, returns [ClaimResult.Follow] for the lowest
     * in-flight part — await it, then call again. [ClaimResult.AllCompleted]
     * means every part is done.
     */
    fun claimNext(owner: PartOwner, itemId: String): ClaimResult {
        require(itemId.isNotBlank()) { "itemId must not be blank" }
        return lock.withLock {
            val item = items[resolveLocked(itemId)]
                ?: return@withLock ClaimResult.Rejected(RejectReason.UNKNOWN_ITEM)
            val unowned = item.parts.values.filter { it.state == PartDownloadState.UNOWNED }
            if (unowned.isNotEmpty()) {
                val previewActive = item.parts.values.any {
                    it.owner == PartOwner.PREVIEW &&
                        (it.state == PartDownloadState.CLAIMED || it.state == PartDownloadState.ABANDONING)
                }
                val chosen = when {
                    owner == PartOwner.PREVIEW -> unowned.first()
                    previewActive -> unowned.last()
                    else -> unowned.first()
                }
                return@withLock ClaimResult.Claimed(claimLocked(item, chosen, owner))
            }
            val inFlight = item.parts.values.firstOrNull {
                it.state == PartDownloadState.CLAIMED || it.state == PartDownloadState.ABANDONING
            }
            if (inFlight != null) {
                return@withLock followLocked(inFlight)
            }
            ClaimResult.AllCompleted
        }
    }

    /**
     * Claims one specific part (preview seek target, or restore filling a
     * known gap). If [expectedFingerprint] is given it must match the
     * registered fingerprint, otherwise the claim is
     * [ClaimResult.Rejected] with [RejectReason.FINGERPRINT_MISMATCH] and
     * nothing changes. A completed part yields [ClaimResult.AlreadyCompleted]
     * (already done — do not download again); a part owned by someone else
     * yields [ClaimResult.Follow] instead of a duplicate download.
     */
    fun claimSpecific(
        owner: PartOwner,
        itemId: String,
        partIndex: Int,
        expectedFingerprint: PartFingerprint? = null,
    ): ClaimResult {
        require(itemId.isNotBlank()) { "itemId must not be blank" }
        require(partIndex >= 1) { "partIndex is 1-based" }
        return lock.withLock {
            val item = items[resolveLocked(itemId)]
                ?: return@withLock ClaimResult.Rejected(RejectReason.UNKNOWN_ITEM)
            val record = item.parts[partIndex]
                ?: return@withLock ClaimResult.Rejected(RejectReason.UNKNOWN_PART)
            if (expectedFingerprint != null && expectedFingerprint != record.spec.fingerprint) {
                return@withLock ClaimResult.Rejected(RejectReason.FINGERPRINT_MISMATCH)
            }
            when (record.state) {
                PartDownloadState.UNOWNED -> ClaimResult.Claimed(claimLocked(item, record, owner))
                PartDownloadState.COMPLETED -> ClaimResult.AlreadyCompleted(
                    partIndex = partIndex,
                    source = record.completedSource,
                    verified = record.verified,
                )
                PartDownloadState.CLAIMED, PartDownloadState.ABANDONING -> followLocked(record)
            }
        }
    }

    /**
     * Returns a [Deferred] for the outcome of an in-flight (claimed or
     * abandoning) part, or an already-completed deferred if the part is
     * done. Returns null when the part is unowned (claim it instead), the
     * item/part is unknown, or [expectedFingerprint] does not match.
     * Cancelling the awaiting coroutine does not cancel the part or other
     * followers; each call gets its own deferred.
     */
    fun followPart(
        itemId: String,
        partIndex: Int,
        expectedFingerprint: PartFingerprint? = null,
    ): Deferred<PartOutcome>? {
        require(itemId.isNotBlank()) { "itemId must not be blank" }
        require(partIndex >= 1) { "partIndex is 1-based" }
        return lock.withLock {
            val item = items[resolveLocked(itemId)] ?: return@withLock null
            val record = item.parts[partIndex] ?: return@withLock null
            if (expectedFingerprint != null && expectedFingerprint != record.spec.fingerprint) {
                return@withLock null
            }
            when (record.state) {
                PartDownloadState.UNOWNED -> null
                PartDownloadState.COMPLETED -> CompletableDeferred(
                    PartOutcome.Completed(partIndex, record.completedSource, record.verified)
                )
                PartDownloadState.CLAIMED, PartDownloadState.ABANDONING ->
                    CompletableDeferred<PartOutcome>().also { record.followers.add(it) }
            }
        }
    }

    // ------------------------------------------------------- completion / give-up

    /**
     * Marks a claimed part completed. [source] defaults to the claim owner;
     * pass it explicitly when e.g. restore adopts a part the preview cache
     * produced. [verified] records whether the part bytes were hash-checked.
     * Also accepted while the part is abandoning (the download finished
     * during cancellation); a later [settleAbandon] then no-ops. Returns
     * false for a stale/already-settled claim. Followers receive
     * [PartOutcome.Completed].
     */
    fun markCompleted(
        claim: PartClaim,
        verified: Boolean,
        source: PartOwner = claim.owner,
    ): Boolean {
        val completions = mutableListOf<PendingCompletion>()
        val done = lock.withLock {
            val (item, record) = lookupLocked(claim) ?: return@withLock false
            if (!isCurrentClaim(record, claim)) return@withLock false
            if (record.state != PartDownloadState.CLAIMED &&
                record.state != PartDownloadState.ABANDONING
            ) return@withLock false
            completeLocked(item, record, source, verified, completions)
            true
        }
        fire(completions)
        return done
    }

    /**
     * Seeds a part as already completed without a claim — e.g. a full,
     * hash-checked part found in the preview cache before restore starts.
     * The [fingerprint] must match the registered part. Only applies to an
     * unowned part (false while someone is downloading it); on an already
     * completed part it only upgrades `verified`/source and returns true.
     * Seeded bytes count toward [progress] immediately.
     */
    fun seedCompleted(
        itemId: String,
        partIndex: Int,
        fingerprint: PartFingerprint,
        source: PartOwner?,
        verified: Boolean,
    ): Boolean {
        require(itemId.isNotBlank()) { "itemId must not be blank" }
        require(partIndex >= 1) { "partIndex is 1-based" }
        val completions = mutableListOf<PendingCompletion>()
        val done = lock.withLock {
            val item = items[resolveLocked(itemId)] ?: return@withLock false
            val record = item.parts[partIndex] ?: return@withLock false
            if (fingerprint != record.spec.fingerprint) return@withLock false
            when (record.state) {
                PartDownloadState.UNOWNED -> {
                    completeLocked(item, record, source, verified, completions)
                    true
                }
                PartDownloadState.COMPLETED -> {
                    if (verified) record.verified = true
                    if (record.completedSource == null) record.completedSource = source
                    true
                }
                PartDownloadState.CLAIMED, PartDownloadState.ABANDONING -> false
            }
        }
        fire(completions)
        return done
    }

    /**
     * Immediately gives a claim back (download failed cleanly or never
     * started); the part becomes claimable again at once and followers
     * receive [PartOutcome.Released]. Double release and stale claims are
     * no-ops returning false. A claim already abandoning must be finished
     * with [settleAbandon] instead.
     */
    fun release(claim: PartClaim): Boolean {
        val completions = mutableListOf<PendingCompletion>()
        val done = lock.withLock {
            val (_, record) = lookupLocked(claim) ?: return@withLock false
            if (!isCurrentClaim(record, claim)) return@withLock false
            if (record.state != PartDownloadState.CLAIMED) return@withLock false
            unownLocked(record, PartOutcome.Released(claim.partIndex, claim.owner, claim.generation), completions)
            true
        }
        fire(completions)
        return done
    }

    /**
     * Starts abandoning a claim because its owner is being cancelled (viewer
     * closed, restore cancelled). The part enters
     * [PartDownloadState.ABANDONING] and stays unclaimable until the owner
     * acknowledges it has fully stopped via [settleAbandon] — this prevents
     * a new owner from writing the part file while the old one still has it
     * open. Idempotent for the current claim; false for stale claims.
     * Followers are notified only on settle (or completion).
     */
    fun requestAbandon(claim: PartClaim): Boolean = lock.withLock {
        val (_, record) = lookupLocked(claim) ?: return@withLock false
        if (!isCurrentClaim(record, claim)) return@withLock false
        when (record.state) {
            PartDownloadState.CLAIMED -> {
                record.state = PartDownloadState.ABANDONING
                true
            }
            PartDownloadState.ABANDONING -> true
            else -> false
        }
    }

    /**
     * Abandons every part [owner] currently holds on the item (viewer close /
     * restore cancel) and returns the claim tokens that now need a
     * [settleAbandon] acknowledgement each — including parts already
     * abandoning, so the caller can settle the full set. The other owner's
     * claims are untouched.
     */
    fun abandonAll(owner: PartOwner, itemId: String): List<PartClaim> {
        require(itemId.isNotBlank()) { "itemId must not be blank" }
        return lock.withLock {
            val item = items[resolveLocked(itemId)] ?: return@withLock emptyList()
            item.parts.values
                .filter {
                    it.owner == owner &&
                        (it.state == PartDownloadState.CLAIMED || it.state == PartDownloadState.ABANDONING)
                }
                .map { record ->
                    record.state = PartDownloadState.ABANDONING
                    PartClaim(item.effectiveItemId, record.spec.partIndex, owner, record.generation, record.spec.fingerprint)
                }
        }
    }

    /**
     * Acknowledges that an abandoning owner has fully stopped; the part
     * becomes claimable again and followers receive [PartOutcome.Abandoned]
     * (they should re-claim). Returns false if the claim is stale, already
     * settled, or the part completed during abandonment.
     */
    fun settleAbandon(claim: PartClaim): Boolean {
        val completions = mutableListOf<PendingCompletion>()
        val done = lock.withLock {
            val (_, record) = lookupLocked(claim) ?: return@withLock false
            if (!isCurrentClaim(record, claim)) return@withLock false
            if (record.state != PartDownloadState.ABANDONING) return@withLock false
            unownLocked(record, PartOutcome.Abandoned(claim.partIndex, claim.owner, claim.generation), completions)
            true
        }
        fire(completions)
        return done
    }

    /**
     * Settles every abandoning part of [owner] on the item at once (when the
     * owner's jobs have all acknowledged collectively). Returns how many
     * parts were settled.
     */
    fun settleAllAbandoned(owner: PartOwner, itemId: String): Int {
        require(itemId.isNotBlank()) { "itemId must not be blank" }
        val completions = mutableListOf<PendingCompletion>()
        val settled = lock.withLock {
            val item = items[resolveLocked(itemId)] ?: return@withLock 0
            var count = 0
            for (record in item.parts.values) {
                if (record.owner == owner && record.state == PartDownloadState.ABANDONING) {
                    unownLocked(
                        record,
                        PartOutcome.Abandoned(record.spec.partIndex, owner, record.generation),
                        completions,
                    )
                    count++
                }
            }
            count
        }
        fire(completions)
        return settled
    }

    // ---------------------------------------------------------------- progress

    /**
     * Reports bytes downloaded so far for the claimed part. Per part only
     * the maximum ever reported counts (capped at the part size), so
     * duplicate reports from preview+restore never double-count and
     * [progress] never goes backwards — reported bytes are retained even if
     * the claim is later released/abandoned, since the partial part file
     * remains resumable. Returns false for stale claims.
     */
    fun reportProgress(claim: PartClaim, bytesDownloadedForPart: Long): Boolean = lock.withLock {
        val (_, record) = lookupLocked(claim) ?: return@withLock false
        if (!isCurrentClaim(record, claim)) return@withLock false
        if (record.state != PartDownloadState.CLAIMED &&
            record.state != PartDownloadState.ABANDONING
        ) return@withLock false
        mergeProgressLocked(record, bytesDownloadedForPart)
        true
    }

    /**
     * Seeds partial progress without a claim (e.g. a partially cached part
     * found on disk). Max-merged and capped exactly like [reportProgress];
     * a mismatched [expectedFingerprint] is rejected with false.
     */
    fun seedPartProgress(
        itemId: String,
        partIndex: Int,
        bytesDownloadedForPart: Long,
        expectedFingerprint: PartFingerprint? = null,
    ): Boolean {
        require(itemId.isNotBlank()) { "itemId must not be blank" }
        require(partIndex >= 1) { "partIndex is 1-based" }
        return lock.withLock {
            val item = items[resolveLocked(itemId)] ?: return@withLock false
            val record = item.parts[partIndex] ?: return@withLock false
            if (expectedFingerprint != null && expectedFingerprint != record.spec.fingerprint) {
                return@withLock false
            }
            mergeProgressLocked(record, bytesDownloadedForPart)
            true
        }
    }

    /**
     * Aggregated progress for the item: unique bytes per part (per-part
     * maximum, completed/seeded parts count in full), monotonic over time,
     * capped at the registered total size. Null for an unknown item.
     */
    fun progress(itemId: String): PartProgress? {
        require(itemId.isNotBlank()) { "itemId must not be blank" }
        return lock.withLock {
            val item = items[resolveLocked(itemId)] ?: return@withLock null
            progressLocked(item)
        }
    }

    // -------------------------------------------------------------- inspection

    /** Snapshot of one part, or null if the item/part is unknown. */
    fun partSnapshot(itemId: String, partIndex: Int): PartSnapshot? {
        require(itemId.isNotBlank()) { "itemId must not be blank" }
        require(partIndex >= 1) { "partIndex is 1-based" }
        return lock.withLock {
            val item = items[resolveLocked(itemId)] ?: return@withLock null
            item.parts[partIndex]?.let { snapshotLocked(it) }
        }
    }

    /** Snapshot of the whole item (all parts + progress), or null if unknown. */
    fun snapshot(itemId: String): ItemSnapshot? {
        require(itemId.isNotBlank()) { "itemId must not be blank" }
        return lock.withLock {
            val item = items[resolveLocked(itemId)] ?: return@withLock null
            ItemSnapshot(
                effectiveItemId = item.effectiveItemId,
                totalSizeBytes = item.totalSizeBytes,
                parts = item.parts.values.map { snapshotLocked(it) },
                progress = progressLocked(item),
            )
        }
    }

    /** Indexes of parts already completed (by anyone, or seeded). */
    fun completedPartIndexes(itemId: String): Set<Int> {
        require(itemId.isNotBlank()) { "itemId must not be blank" }
        return lock.withLock {
            val item = items[resolveLocked(itemId)] ?: return@withLock emptySet()
            item.parts.values
                .filter { it.state == PartDownloadState.COMPLETED }
                .mapTo(mutableSetOf()) { it.spec.partIndex }
        }
    }

    /** True when the item is registered and every part is completed. */
    fun isItemComplete(itemId: String): Boolean {
        require(itemId.isNotBlank()) { "itemId must not be blank" }
        return lock.withLock {
            val item = items[resolveLocked(itemId)] ?: return@withLock false
            item.parts.values.all { it.state == PartDownloadState.COMPLETED }
        }
    }

    // ------------------------------------------------------------- cache leases

    /**
     * Acquires a cache-use lease protecting the item's cached part files
     * from eviction while a preview/restore is using them. Leases are
     * refcounted per effective item id (aliases resolved) and work even
     * before [registerItem]. Close the lease (or call [releaseCacheLease])
     * when done; closing twice is a no-op.
     */
    fun acquireCacheLease(itemId: String): CacheLease {
        require(itemId.isNotBlank()) { "itemId must not be blank" }
        return lock.withLock {
            val resolvedId = resolveLocked(itemId)
            val leaseId = ++nextLeaseId
            cacheLeases.getOrPut(resolvedId) { mutableSetOf() }.add(leaseId)
            CacheLease(resolvedId, leaseId) { releaseCacheLeaseInternal(resolvedId, leaseId) }
        }
    }

    /** Releases a lease; equivalent to [CacheLease.close]. False if already released. */
    fun releaseCacheLease(lease: CacheLease): Boolean = lease.release()

    /** How many cache leases are currently held for the item (alias-aware). */
    fun cacheLeaseCount(itemId: String): Int {
        require(itemId.isNotBlank()) { "itemId must not be blank" }
        return lock.withLock { cacheLeases[resolveLocked(itemId)]?.size ?: 0 }
    }

    /** True while at least one cache lease protects the item (alias-aware). */
    fun isCacheLeased(itemId: String): Boolean = cacheLeaseCount(itemId) > 0

    /** Effective item ids currently protected by at least one cache lease. */
    fun leasedItemIds(): Set<String> = lock.withLock {
        cacheLeases.filterValues { it.isNotEmpty() }.keys.toSet()
    }

    private fun releaseCacheLeaseInternal(effectiveItemId: String, leaseId: Long): Boolean =
        lock.withLock {
            val leases = cacheLeases[effectiveItemId] ?: return@withLock false
            val removed = leases.remove(leaseId)
            if (leases.isEmpty()) cacheLeases.remove(effectiveItemId)
            removed
        }

    // ---------------------------------------------------------------- internals

    private fun resolveLocked(itemId: String): String = aliases[itemId] ?: itemId

    private fun claimLocked(item: ItemRecord, record: PartRecord, owner: PartOwner): PartClaim {
        record.generation += 1
        record.state = PartDownloadState.CLAIMED
        record.owner = owner
        return PartClaim(
            effectiveItemId = item.effectiveItemId,
            partIndex = record.spec.partIndex,
            owner = owner,
            generation = record.generation,
            fingerprint = record.spec.fingerprint,
        )
    }

    private fun followLocked(record: PartRecord): ClaimResult.Follow {
        val deferred = CompletableDeferred<PartOutcome>()
        record.followers.add(deferred)
        return ClaimResult.Follow(
            partIndex = record.spec.partIndex,
            owner = requireNotNull(record.owner) { "in-flight part without owner" },
            generation = record.generation,
            outcome = deferred,
        )
    }

    private fun lookupLocked(claim: PartClaim): Pair<ItemRecord, PartRecord>? {
        val item = items[resolveLocked(claim.effectiveItemId)] ?: return null
        val record = item.parts[claim.partIndex] ?: return null
        if (record.spec.fingerprint != claim.fingerprint) return null
        return item to record
    }

    private fun isCurrentClaim(record: PartRecord, claim: PartClaim): Boolean =
        record.owner == claim.owner && record.generation == claim.generation

    private fun completeLocked(
        item: ItemRecord,
        record: PartRecord,
        source: PartOwner?,
        verified: Boolean,
        completions: MutableList<PendingCompletion>,
    ) {
        record.state = PartDownloadState.COMPLETED
        record.owner = null
        record.completedSource = source
        record.verified = verified
        record.progressBytes = record.spec.fingerprint.partSizeBytes
        drainFollowersLocked(
            record,
            PartOutcome.Completed(record.spec.partIndex, source, verified),
            completions,
        )
        progressLocked(item) // refresh the monotonic high-water mark
    }

    private fun unownLocked(
        record: PartRecord,
        outcome: PartOutcome,
        completions: MutableList<PendingCompletion>,
    ) {
        record.state = PartDownloadState.UNOWNED
        record.owner = null
        drainFollowersLocked(record, outcome, completions)
    }

    private fun drainFollowersLocked(
        record: PartRecord,
        outcome: PartOutcome,
        completions: MutableList<PendingCompletion>,
    ) {
        if (record.followers.isEmpty()) return
        record.followers.forEach { completions.add(PendingCompletion(it, outcome)) }
        record.followers.clear()
    }

    private fun mergeProgressLocked(record: PartRecord, bytes: Long) {
        val capped = bytes.coerceIn(0L, record.spec.fingerprint.partSizeBytes)
        if (capped > record.progressBytes) record.progressBytes = capped
    }

    private fun progressLocked(item: ItemRecord): PartProgress {
        val summed = item.parts.values.sumOf {
            it.progressBytes.coerceAtMost(it.spec.fingerprint.partSizeBytes)
        }
        val downloaded = maxOf(item.progressHighWaterBytes, summed)
            .coerceAtMost(item.totalSizeBytes)
        item.progressHighWaterBytes = downloaded
        return PartProgress(
            effectiveItemId = item.effectiveItemId,
            downloadedBytes = downloaded,
            totalBytes = item.totalSizeBytes,
            completedParts = item.parts.values.count { it.state == PartDownloadState.COMPLETED },
            totalParts = item.parts.size,
        )
    }

    private fun snapshotLocked(record: PartRecord): PartSnapshot = PartSnapshot(
        partIndex = record.spec.partIndex,
        state = record.state,
        owner = record.owner,
        generation = record.generation,
        fingerprint = record.spec.fingerprint,
        progressBytes = record.progressBytes,
        completedSource = record.completedSource,
        verified = record.verified,
    )

    /** Completes follower deferreds after the lock has been released. */
    private fun fire(completions: List<PendingCompletion>) {
        completions.forEach { it.deferred.complete(it.outcome) }
    }
}

/** Who is downloading a part: the streaming preview or the restore. */
enum class PartOwner { PREVIEW, RESTORE }

/** Ownership state of one part. See [PartDownloadCoordinator] for transitions. */
enum class PartDownloadState { UNOWNED, CLAIMED, COMPLETED, ABANDONING }

/** Why a registration or claim was rejected without changing any state. */
enum class RejectReason {
    UNKNOWN_ITEM,
    UNKNOWN_PART,
    FINGERPRINT_MISMATCH,
    ALREADY_REGISTERED_WITH_DIFFERENT_PARTS,
}

/**
 * Identity of one part's expected content. Two claims/seeds only refer to
 * the same bytes when all three fields match; [partSha256] may be blank for
 * parts that have no recorded hash, in which case file id + size still must
 * match exactly.
 */
data class PartFingerprint(
    val telegramFileId: String,
    val partSha256: String,
    val partSizeBytes: Long,
) {
    init {
        require(telegramFileId.isNotBlank()) { "telegramFileId must not be blank" }
        require(partSizeBytes > 0L) { "partSizeBytes must be > 0" }
    }
}

/** One part of an item as registered with [PartDownloadCoordinator.registerItem]. */
data class PartSpec(
    val partIndex: Int,
    val telegramFileId: String,
    val partSha256: String,
    val partSizeBytes: Long,
) {
    init {
        require(partIndex >= 1) { "partIndex is 1-based" }
    }

    val fingerprint: PartFingerprint = PartFingerprint(telegramFileId, partSha256, partSizeBytes)
}

/**
 * Token proving ownership of one part. Pass it back to
 * [PartDownloadCoordinator.markCompleted], [PartDownloadCoordinator.release],
 * [PartDownloadCoordinator.requestAbandon], [PartDownloadCoordinator.settleAbandon]
 * and [PartDownloadCoordinator.reportProgress]. [generation] makes stale
 * tokens harmless no-ops after the part changes owner.
 */
data class PartClaim(
    val effectiveItemId: String,
    val partIndex: Int,
    val owner: PartOwner,
    val generation: Long,
    val fingerprint: PartFingerprint,
)

/** Terminal outcome of one claim generation, delivered to followers. */
sealed interface PartOutcome {
    val partIndex: Int

    /** The part finished; [source] produced it, [verified] = hash-checked. */
    data class Completed(
        override val partIndex: Int,
        val source: PartOwner?,
        val verified: Boolean,
    ) : PartOutcome

    /** The owner gave the claim back immediately; the part is claimable again. */
    data class Released(
        override val partIndex: Int,
        val owner: PartOwner,
        val generation: Long,
    ) : PartOutcome

    /** The owner cancelled and has now stopped; the part is claimable again. */
    data class Abandoned(
        override val partIndex: Int,
        val owner: PartOwner,
        val generation: Long,
    ) : PartOutcome
}

/** Result of [PartDownloadCoordinator.claimNext] / [PartDownloadCoordinator.claimSpecific]. */
sealed interface ClaimResult {
    /** You own the part now; download it and settle with the [claim] token. */
    data class Claimed(val claim: PartClaim) : ClaimResult

    /** The part is already done — do not download it again. */
    data class AlreadyCompleted(
        val partIndex: Int,
        val source: PartOwner?,
        val verified: Boolean,
    ) : ClaimResult

    /**
     * Someone else is already downloading this part. Await [outcome] instead
     * of duplicating work; on [PartOutcome.Completed] use the finished part,
     * on Released/Abandoned claim again.
     */
    data class Follow(
        val partIndex: Int,
        val owner: PartOwner,
        val generation: Long,
        val outcome: Deferred<PartOutcome>,
    ) : ClaimResult

    /** Every part of the item is completed; nothing left to claim. */
    data object AllCompleted : ClaimResult

    /** Nothing was claimed and no state changed; see [reason]. */
    data class Rejected(val reason: RejectReason) : ClaimResult
}

/** Result of [PartDownloadCoordinator.registerItem]. */
sealed interface RegisterResult {
    /** The item was newly registered. */
    data object Registered : RegisterResult

    /** The item was already registered with identical parts; no change. */
    data object AlreadyRegistered : RegisterResult

    /** Registration refused and nothing changed; see [reason]. */
    data class Rejected(val reason: RejectReason) : RegisterResult
}

/**
 * Aggregated, monotonic download progress for one item. [downloadedBytes]
 * counts unique bytes per part (seeded/completed parts in full), never
 * decreases, and is capped at [totalBytes].
 */
data class PartProgress(
    val effectiveItemId: String,
    val downloadedBytes: Long,
    val totalBytes: Long,
    val completedParts: Int,
    val totalParts: Int,
) {
    /** Completion fraction in 0f..1f (1f when totalBytes is not positive). */
    val fraction: Float
        get() = if (totalBytes <= 0L) 1f
        else (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
}

/** Point-in-time view of one part. */
data class PartSnapshot(
    val partIndex: Int,
    val state: PartDownloadState,
    val owner: PartOwner?,
    val generation: Long,
    val fingerprint: PartFingerprint,
    val progressBytes: Long,
    val completedSource: PartOwner?,
    val verified: Boolean,
)

/** Point-in-time view of a whole item. */
data class ItemSnapshot(
    val effectiveItemId: String,
    val totalSizeBytes: Long,
    val parts: List<PartSnapshot>,
    val progress: PartProgress,
)

/**
 * Refcounted protection against cache eviction for one item's part files.
 * Obtain via [PartDownloadCoordinator.acquireCacheLease]; [close] is
 * idempotent, so `use {}` and double-close are both safe.
 */
class CacheLease internal constructor(
    val effectiveItemId: String,
    val leaseId: Long,
    private val onRelease: () -> Boolean,
) : AutoCloseable {

    private val released = AtomicBoolean(false)

    /** True after this lease has been released. */
    val isReleased: Boolean get() = released.get()

    /** Releases the lease; returns true only for the first release. */
    fun release(): Boolean {
        if (!released.compareAndSet(false, true)) return false
        return onRelease()
    }

    override fun close() {
        release()
    }
}
