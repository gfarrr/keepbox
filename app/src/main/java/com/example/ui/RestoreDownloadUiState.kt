package com.example.ui

/**
 * Pure, shared derivation for the "Unduh Asli" (restore original) button.
 *
 * Viewer, overflow menu, and detail surfaces must all derive their button
 * state through [deriveDownloadButtonState] so they can never disagree
 * (e.g. one surface showing "Saved" while another still allows a tap that
 * downloads a duplicate "(1)" copy). No Android dependencies: every input
 * is passed in, which keeps the rules unit-testable.
 */

/** How long a just-finished save keeps showing [DownloadButtonState.Saved]. */
const val DEFAULT_RESTORE_SAVED_EXPIRY_MS: Long = 60_000L

/**
 * Per-item restore state remembered for the current session (in memory only,
 * keyed by [restoreDedupeKey] by the caller). It covers the gap between
 * enqueueing/finishing a restore and the persisted item status catching up.
 */
sealed interface RestoreSessionState {
    /** Restore was enqueued but has not started/finished yet. */
    data object Queued : RestoreSessionState

    /** Restore finished and the original was saved to [path] at [atMs]. */
    data class Saved(val path: String, val atMs: Long) : RestoreSessionState

    /** Restore failed at [atMs]; the button must offer a retry. */
    data class Failed(val message: String, val atMs: Long) : RestoreSessionState
}

/** Phase of an in-flight restore, as reported by the restore engine. */
enum class RestorePhase {
    QUEUED,
    DOWNLOADING,
    ASSEMBLING,
    VERIFYING,
    SAVING
}

/**
 * Snapshot of the currently active restore progress.
 *
 * [requestedItemId] is the id the user originally tapped; [itemId] is the id
 * the engine is actually working on. They can differ when duplicate catalog
 * entries (aliases of the same file) collapse onto one canonical item, so
 * matching checks both against the item id and its aliases.
 */
data class RestoreActiveProgress(
    val phase: RestorePhase,
    val pct: Int? = null,
    val requestedItemId: String? = null,
    val itemId: String? = null
)

/** What the "Unduh Asli" button shows and whether it accepts taps. */
sealed interface DownloadButtonState {
    /** Tap guard: false while queued/in-flight and once the file is on device. */
    val enabled: Boolean

    /** True while work is queued or in flight (spinner / progress UI). */
    val isLoading: Boolean

    data object Idle : DownloadButtonState {
        override val enabled: Boolean = true
        override val isLoading: Boolean = false
    }

    data object Queued : DownloadButtonState {
        override val enabled: Boolean = false
        override val isLoading: Boolean = true
    }

    data class Downloading(val pct: Int?) : DownloadButtonState {
        override val enabled: Boolean = false
        override val isLoading: Boolean = true
    }

    data class Assembling(val pct: Int?) : DownloadButtonState {
        override val enabled: Boolean = false
        override val isLoading: Boolean = true
    }

    data object Verifying : DownloadButtonState {
        override val enabled: Boolean = false
        override val isLoading: Boolean = true
    }

    data object Saving : DownloadButtonState {
        override val enabled: Boolean = false
        override val isLoading: Boolean = true
    }

    /** Just saved in this session; transient confirmation, taps guarded. */
    data object Saved : DownloadButtonState {
        override val enabled: Boolean = false
        override val isLoading: Boolean = false
    }

    /** Original is already on this device; downloading again would duplicate it. */
    data object AlreadyOnDevice : DownloadButtonState {
        override val enabled: Boolean = false
        override val isLoading: Boolean = false
    }

    /** Last attempt failed; enabled so the user can retry. */
    data object Failed : DownloadButtonState {
        override val enabled: Boolean = true
        override val isLoading: Boolean = false
    }
}

/**
 * Canonical key identifying "the same original file" across duplicate
 * catalog entries, for deduping queued/active/session restore state.
 *
 * - SHA-256 present: `hash:<sha-lowercase>:<sizeBytes>` (strongest identity;
 *   size included so a truncated/corrupt hash entry cannot collide).
 * - Else display name present: `name:<name-trimmed-lowercase>:<sizeBytes>`.
 * - Else: `id:<itemId>` (no cross-entry dedupe possible).
 */
fun restoreDedupeKey(
    sha256: String?,
    sizeBytes: Long,
    displayName: String?,
    itemId: String
): String {
    val sha = sha256?.trim()?.lowercase().orEmpty()
    if (sha.isNotEmpty()) return "hash:$sha:$sizeBytes"
    val name = displayName?.trim()?.lowercase().orEmpty()
    if (name.isNotEmpty()) return "name:$name:$sizeBytes"
    return "id:${itemId.trim()}"
}

/**
 * Derives the single button state every surface must show for one item.
 *
 * Precedence (first match wins):
 * 1. Session [RestoreSessionState.Queued] — a tap already enqueued work,
 *    even if the engine has not published progress yet.
 * 2. Active progress whose requested/working id matches [itemId] or one of
 *    [aliasIds] — in-flight work wins over any restored/on-device signal,
 *    so e.g. assembling never reads as saved.
 * 3. Session [RestoreSessionState.Saved] still within [savedExpiryMs] —
 *    transient "Saved" confirmation. Once expired it falls through, which
 *    lands on [DownloadButtonState.AlreadyOnDevice] when the item is also
 *    restored/on-device, or back to the rules below otherwise.
 * 4. Session [RestoreSessionState.Failed] — retryable failure.
 * 5. [restoredPathExists] and not [isCloudOnly] — a downloaded copy is
 *    proven present. [statusRestored] alone is only a database flag: after
 *    the copy is deleted it must not lock the button on "On Device".
 * 6. [hasLocalOriginal] and not [isCloudOnly] — the original never left
 *    this device, so there is nothing to download.
 * 7. [DownloadButtonState.Idle].
 */
fun deriveDownloadButtonState(
    sessionState: RestoreSessionState? = null,
    activeProgress: RestoreActiveProgress? = null,
    itemId: String,
    aliasIds: Set<String> = emptySet(),
    statusRestored: Boolean = false,
    restoredPathExists: Boolean = false,
    isCloudOnly: Boolean = false,
    hasLocalOriginal: Boolean = false,
    nowMs: Long,
    savedExpiryMs: Long = DEFAULT_RESTORE_SAVED_EXPIRY_MS
): DownloadButtonState {
    if (sessionState is RestoreSessionState.Queued) {
        return DownloadButtonState.Queued
    }

    if (activeProgress != null && activeProgress.matches(itemId, aliasIds)) {
        return activeProgress.toButtonState()
    }

    if (sessionState is RestoreSessionState.Saved) {
        // A future atMs (clock skew) counts as recent; exactly at the
        // expiry boundary the confirmation has expired.
        val ageMs = nowMs - sessionState.atMs
        if (savedExpiryMs > 0L && ageMs < savedExpiryMs) {
            return DownloadButtonState.Saved
        }
        // Expired: fall through so restored/on-device rules decide.
    }

    if (sessionState is RestoreSessionState.Failed) {
        return DownloadButtonState.Failed
    }

    if (restoredPathExists && !isCloudOnly) {
        return DownloadButtonState.AlreadyOnDevice
    }

    if (hasLocalOriginal && !isCloudOnly) {
        return DownloadButtonState.AlreadyOnDevice
    }

    return DownloadButtonState.Idle
}

private fun RestoreActiveProgress.matches(itemId: String, aliasIds: Set<String>): Boolean {
    fun matchesId(candidate: String?): Boolean {
        val id = candidate?.trim().orEmpty()
        return id.isNotEmpty() && (id == itemId || id in aliasIds)
    }
    return matchesId(requestedItemId) || matchesId(itemId)
}

private fun RestoreActiveProgress.toButtonState(): DownloadButtonState {
    val clampedPct = pct?.coerceIn(0, 100)
    return when (phase) {
        RestorePhase.QUEUED -> DownloadButtonState.Queued
        RestorePhase.DOWNLOADING -> DownloadButtonState.Downloading(clampedPct)
        RestorePhase.ASSEMBLING -> DownloadButtonState.Assembling(clampedPct)
        RestorePhase.VERIFYING -> DownloadButtonState.Verifying
        RestorePhase.SAVING -> DownloadButtonState.Saving
    }
}


/**
 * Single cloud-only truth for badges/labels: an item is cloud-only when the
 * local-presence scan says it is missing, or when its original source is
 * gone (deleted-local marker / blank) AND no downloaded copy is recorded.
 * A recorded [restoredPath] cancels the deleted-local veto, so a file saved
 * to Download/TelegramAutoBackup reads "Local + Cloud" even though its
 * original gallery source was deleted earlier. The missing set still wins:
 * it is refreshed against the restored copy itself, so a stale restoredPath
 * whose copy was deleted externally returns to cloud-only.
 */
fun isCloudOnlyBadge(
    isMissingLocal: Boolean,
    sourceUri: String,
    restoredPath: String?
): Boolean {
    if (isMissingLocal) return true
    val originalGone = sourceUri.isBlank() || sourceUri.startsWith("deleted_local://")
    return originalGone && restoredPath.isNullOrBlank()
}

/**
 * Whether local presence is proven by either the original source file or a
 * verified downloaded copy. Missing-local means neither is present.
 */
fun hasLocalPresenceEvidence(
    originalPresent: Boolean,
    restoredCopyPresent: Boolean
): Boolean = originalPresent || restoredCopyPresent

/**
 * Display name of the downloaded copy recorded in [restoredPath]
 * (e.g. "Download/TelegramAutoBackup/photo (1).jpg" -> "photo (1).jpg",
 * or an absolute app-folder path). Falls back to [fallbackName] when the
 * recorded path carries no usable name segment.
 */
fun restoredCopyDisplayName(restoredPath: String?, fallbackName: String): String? {
    val segment = restoredPath
        ?.trim()
        ?.trimEnd('/')
        ?.substringAfterLast('/')
        ?.trim()
        .orEmpty()
    if (segment.isNotEmpty() && !segment.contains("://")) return segment
    return fallbackName.trim().takeIf { it.isNotEmpty() }
}

/**
 * Status after the local copy is deleted (cloud backup kept): a restored
 * item returns to plain backed-up so no surface keeps claiming the file is
 * on device. Every other status is untouched.
 */
fun statusAfterLocalDelete(status: String): String =
    if (status == "RESTORED") "COMPLETED" else status

/** Whether a cached full-size preview file can be saved as the original. */
enum class CacheReuseDecision {
    /** Cache holds the complete, verified original; save it, no download. */
    Reuse,

    /** Cache cannot be trusted as the original; download it properly. */
    Redownload
}

/**
 * Decides whether the preview cache already holds the whole original.
 *
 * Reuse requires all of: cached size equals the expected size, an expected
 * SHA-256 is known, and the cached file's SHA-256 matches it. Any mismatch
 * or missing hash means [CacheReuseDecision.Redownload] — size alone never
 * proves the cached bytes are the original.
 */
fun decideCacheReuse(
    cachedSizeBytes: Long?,
    expectedSizeBytes: Long,
    expectedSha256: String?,
    cachedSha256: String?
): CacheReuseDecision {
    if (cachedSizeBytes == null || cachedSizeBytes < 0L || expectedSizeBytes < 0L) {
        return CacheReuseDecision.Redownload
    }
    if (cachedSizeBytes != expectedSizeBytes) return CacheReuseDecision.Redownload
    val expectedSha = expectedSha256?.trim()?.lowercase().orEmpty()
    if (expectedSha.isEmpty()) return CacheReuseDecision.Redownload
    val cachedSha = cachedSha256?.trim()?.lowercase().orEmpty()
    if (cachedSha.isEmpty()) return CacheReuseDecision.Redownload
    return if (cachedSha == expectedSha) {
        CacheReuseDecision.Reuse
    } else {
        CacheReuseDecision.Redownload
    }
}

/** Whether an existing on-device file already is the downloaded original. */
enum class AlreadyDownloadedDecision {
    /** Same name, size, and hash already on device; do not download again. */
    AlreadySaved,

    /**
     * A different (or unverifiable) file occupies the expected name+size;
     * download and export as a new copy instead of overwriting it or
     * falsely claiming the original is already saved.
     */
    ExportNewCopy,

    /** Nothing usable on device under the expected identity; download. */
    Download
}

/**
 * Decides, before downloading, what an existing candidate file on device
 * means for this restore.
 *
 * - [isPendingOrphan] (a leftover from an unfinished/pending export) is
 *   never trusted: [AlreadyDownloadedDecision.Download].
 * - Missing candidate (no name or no size): [AlreadyDownloadedDecision.Download].
 * - Name (trimmed, case-insensitive) + size + SHA-256 all match:
 *   [AlreadyDownloadedDecision.AlreadySaved].
 * - Name + size match but hash differs or cannot be verified (either hash
 *   missing): [AlreadyDownloadedDecision.ExportNewCopy].
 * - Name or size differs: [AlreadyDownloadedDecision.Download].
 */
fun decideAlreadyDownloaded(
    existingName: String?,
    existingSizeBytes: Long?,
    existingSha256: String?,
    expectedName: String,
    expectedSizeBytes: Long,
    expectedSha256: String?,
    isPendingOrphan: Boolean = false
): AlreadyDownloadedDecision {
    if (isPendingOrphan) return AlreadyDownloadedDecision.Download

    val existing = existingName?.trim()?.lowercase().orEmpty()
    if (existing.isEmpty() || existingSizeBytes == null) {
        return AlreadyDownloadedDecision.Download
    }
    if (existing != expectedName.trim().lowercase()) {
        return AlreadyDownloadedDecision.Download
    }
    if (existingSizeBytes != expectedSizeBytes) {
        return AlreadyDownloadedDecision.Download
    }

    val existingSha = existingSha256?.trim()?.lowercase().orEmpty()
    val expectedSha = expectedSha256?.trim()?.lowercase().orEmpty()
    return if (existingSha.isNotEmpty() && existingSha == expectedSha) {
        AlreadyDownloadedDecision.AlreadySaved
    } else {
        AlreadyDownloadedDecision.ExportNewCopy
    }
}
