package com.example.ui

import android.app.Application
import android.content.Intent
import android.content.IntentSender
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ServiceLocator
import com.example.backup.ActiveTransferProgress
import com.example.backup.CatalogExportOptions
import com.example.backup.CatalogImportMode
import com.example.backup.CatalogImportOptions
import com.example.backup.CatalogImportPreview
import com.example.backup.CatalogImportSummary
import com.example.backup.DeleteCollectionMode
import com.example.backup.EnqueueOutcome
import com.example.backup.MediaPermissionState
import com.example.backup.OldFilesScanPreview
import com.example.backup.RestoreOutcome
import com.example.data.db.TransferOperationType
import com.example.data.db.ActivityLogEntity
import com.example.data.db.BackupItemEntity
import java.io.File
import com.example.data.db.BackupPartEntity
import com.example.data.db.CollectionBackupBadgeState
import com.example.data.db.DeletedTombstoneEntity
import com.example.data.db.MonitoredFolderEntity
import com.example.data.db.TransferCanonicalStatus
import com.example.data.db.canonicalTransferStatus
import com.example.data.db.collectionBadgeState
import com.example.data.db.distinctForActivity
import com.example.data.db.isQueuedBackupWork
import com.example.data.prefs.AutoClearCacheInterval
import com.example.data.prefs.BackupSettingsState
import com.example.data.prefs.NetworkPolicyMode
import com.example.data.prefs.UploadSpeedMode
import com.example.network.ActiveNetworkSnapshot
import com.example.network.PairingStepResult
import com.example.network.TelegramBotIdentity
import com.example.security.BotConfigStatus
import com.example.security.BotRole
import com.example.security.SecureTokenStore
import com.example.security.VerifiedBotConfig
import com.example.worker.BackupForegroundService
import com.example.worker.BackupSyncWorker
import android.provider.MediaStore
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

enum class CollectionTab(private val labelId: String, private val labelEn: String) {
    ALL("Semua", "All"),
    PHOTO("Foto", "Photo"),
    VIDEO("Vidio", "Video"),
    FILE("File", "File"),
    MUSIC("Musik", "Music"),
    LOVE("Love", "Love"),
    FOLDER("Folder", "Folder");

    val label: String get() = tr(labelId, labelEn)
}

enum class SortOption(private val labelId: String, private val labelEn: String) {
    NEWEST("Terbaru → Terlama", "Newest → Oldest"),
    OLDEST("Terlama → Terbaru", "Oldest → Newest"),
    SIZE_DESC("Ukuran Terbesar", "Largest Size"),
    SIZE_ASC("Ukuran Terkecil", "Smallest Size"),
    NAME_ASC("Nama (A - Z)", "Name (A - Z)");

    val label: String get() = tr(labelId, labelEn)
}

@Immutable
data class BotConnectionSummary(
    val config: VerifiedBotConfig?,
    val status: BotConfigStatus,
    val statusBadge: String, // BELUM DIKONFIGURASI | BELUM DIVERIFIKASI | BERHASIL | GAGAL
    val isHealthy: Boolean,
    val ownerIdentityPaired: Boolean,
    val detailNote: String
)

@Immutable
data class BotFormInputState(
    val tokenInput: String = "",
    val targetChatIdInput: String = "",
    val isBusy: Boolean = false,
    val status: BotConfigStatus = BotConfigStatus.BELUM_DIKONFIGURASI,
    val statusFeedback: String = "",
    val errorFeedback: String? = null,
    val validatedBotUsername: String? = null,
    val ownerIdentityPaired: Boolean = false
)

data class PairingDialogUiState(
    val isOpen: Boolean = false,
    val isForBackupBot: Boolean = true,
    val rawTokenInput: String = "",
    val rawTargetChatIdInput: String = "",
    val isBusy: Boolean = false,
    val validatedIdentity: TelegramBotIdentity? = null,
    val verificationPin: String = "",
    val statusMessage: String = "",
    val errorMessage: String? = null,
    val webhookConflictUrl: String? = null,
    val isListeningForStart: Boolean = false
)

data class DuplicateConfirmDialogState(
    val existingItem: BackupItemEntity,
    val candidateUri: Uri,
    val candidateName: String,
    val candidateSize: Long,
    val candidateSha256: String
)

data class InAppMediaPreviewState(
    val item: BackupItemEntity,
    val mediaUri: Uri? = null,
    val isVideo: Boolean = false,
    val isAudio: Boolean = false,
    val audioTitle: String? = null,
    val audioArtist: String? = null,
    val audioAlbum: String? = null,
    val audioLyrics: String? = null,
    val audioDurationMs: Long? = null,
    val coverFile: File? = null,
    val coverPalette: com.example.media.CoverThemePalette? = null,
    val mimeType: String = "",
    val isLoading: Boolean = false,
    val isBuffering: Boolean = false,
    val bufferedBytes: Long = 0L,
    val bufferedFraction: Float = 1f,
    val bufferedDurationSeconds: Int = 0,
    val requiredBufferSeconds: Int = 0,
    val isStreamedFromTelegram: Boolean = false,
    val errorMessage: String? = null,
    val loadedSnapshotFraction: Float = 1f,
    val snapshotVersion: Int = 0,
    val isCompleted: Boolean = true
)

/**
 * Snackbar terstruktur: [id] unik per pesan (pesan sama berurutan tetap
 * tampil lagi dan penutupan pesan lama tidak menghapus pesan baru),
 * [actionLabel] opsional untuk aksi seperti Urungkan.
 */
@Immutable
data class SnackbarUiState(
    val id: Long,
    val message: String,
    val actionLabel: String? = null
)

/** Rencana sembunyi massal: yang disembunyikan, dilewati, tak teresolusi. */
internal data class HideSelectedPlan(
    val toHide: List<BackupItemEntity>,
    val skippedPlayingOrQueued: List<BackupItemEntity>,
    val unresolvedIds: Set<String>,
    val hiddenKeys: List<String>,
    val skippedKeys: List<String>
)

class MainBackupViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val locator = ServiceLocator.getInstance(appContext)

    private fun <T> observeDaoOnIo(
        block: (com.example.data.db.BackupDao) -> kotlinx.coroutines.flow.Flow<T>
    ): kotlinx.coroutines.flow.Flow<T> = flow {
        val dao = withContext(kotlinx.coroutines.Dispatchers.IO) { locator.dao }
        emitAll(block(dao))
    }.catch { err ->
        if (err is IllegalStateException && err.message?.contains("closed", ignoreCase = true) == true) {
            return@catch
        }
        throw err
    }.flowOn(kotlinx.coroutines.Dispatchers.IO)

    val settingsState: StateFlow<BackupSettingsState> = flow {
        val prefs = withContext(kotlinx.coroutines.Dispatchers.IO) { locator.preferences }
        emitAll(prefs.settingsFlow)
    }
        .flowOn(kotlinx.coroutines.Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.Eagerly, BackupSettingsState())

    // State EQ "hidup" untuk slider live (throttle 50 ms di UI): mesin
    // langsung menerima nilai terbaru selagi jari menggeser, sedangkan
    // penulisan DataStore di-debounce agar tidak menulis 20x/detik dan
    // tidak balapan urutan. Holder ini sumber kebenaran selama debounce,
    // agar menggeser slider lain tidak mengembalikan komponen lama.
    @Volatile private var eqLiveEnabled: Boolean? = null
    @Volatile private var eqLivePreset: String = "FLAT"
    @Volatile private var eqLiveBandLevelsMb: List<Int> = listOf(0, 0, 0, 0, 0)
    @Volatile private var eqLiveBassBoostMb: Int = 0
    @Volatile private var eqLiveTrebleBoostMb: Int = 0
    @Volatile private var eqLivePreampGainMb: Int = 300
    private var eqPersistJob: Job? = null
    // Hanya komponen yang benar-benar diubah yang ditulis saat debounce
    // selesai, agar snapshot awal yang belum terhidrasi tidak menimpa
    // komponen lain di prefs.
    private val eqDirtyComponents = mutableSetOf<String>()

    private fun syncEqLiveFromSettings(settings: BackupSettingsState) {
        if (eqPersistJob?.isActive == true) return
        eqLiveEnabled = settings.eqEnabled
        eqLivePreset = settings.eqPreset
        eqLiveBandLevelsMb = settings.eqBandLevelsMb
        eqLiveBassBoostMb = settings.eqBassBoostMb
        eqLiveTrebleBoostMb = settings.eqTrebleBoostMb
        eqLivePreampGainMb = settings.eqPreampGainMb
    }

    private fun ensureEqLiveInitialized() {
        if (eqLiveEnabled == null) syncEqLiveFromSettings(settingsState.value)
    }

    private fun applyEqLiveToEngine() {
        ensureEqLiveInitialized()
        if (locator.isMusicEngineInitialized) {
            locator.musicEngine.applyEqualizerSettings(
                eqLiveEnabled == true, eqLiveBandLevelsMb,
                eqLiveBassBoostMb, eqLiveTrebleBoostMb, eqLivePreampGainMb
            )
        }
    }

    private fun scheduleEqPersist(component: String) {
        synchronized(eqDirtyComponents) { eqDirtyComponents.add(component) }
        eqPersistJob?.cancel()
        eqPersistJob = viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            delay(200)
            val dirty = synchronized(eqDirtyComponents) {
                eqDirtyComponents.toSet().also { eqDirtyComponents.clear() }
            }
            // Boost/preamp dulu (menyalakan saklar master), saklar/preset/
            // band terakhir agar status mati tidak tertimpa.
            if ("bass" in dirty) locator.preferences.setEqBassBoost(eqLiveBassBoostMb)
            if ("treble" in dirty) locator.preferences.setEqTrebleBoost(eqLiveTrebleBoostMb)
            if ("preamp" in dirty) locator.preferences.setEqPreampGain(eqLivePreampGainMb)
            if ("settings" in dirty) {
                locator.preferences.setEqSettings(
                    eqLiveEnabled == true, eqLivePreset, eqLiveBandLevelsMb
                )
            }
        }
    }

    // v1.9.5-beta.1: kunci file tersembunyi dari Koleksi. Satu sumber
    // untuk gerbang filter Koleksi, Aktivitas, dan nama generik transfer.
    val hiddenItemKeys: StateFlow<Set<String>> =
        observeDaoOnIo { dao ->
            dao.observeCollectionHiddenItems().map { rows ->
                rows.mapTo(LinkedHashSet(rows.size)) { it.itemKey }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    // Badge Koleksi + total Beranda mengecualikan file tersembunyi.
    val completedCount: StateFlow<Int> = observeDaoOnIo { it.observeVisibleCompletedCount() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000L), 0)

    val totalBackedUpBytes: StateFlow<Long> = observeDaoOnIo { it.observeVisibleTotalBackedUpBytes() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000L), 0L)

    val queuedCount: StateFlow<Int> = observeDaoOnIo { it.observeQueuedCount() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000L), 0)

    val activeCount: StateFlow<Int> = observeDaoOnIo { it.observeActiveCount() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000L), 0)

    val lastSuccessfulBackupTime: StateFlow<Long?> = observeDaoOnIo { it.observeLastSuccessfulBackupTime() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000L), null)

    private val rawActiveTransferProgress: StateFlow<ActiveTransferProgress?> = flow {
        val orch = withContext(kotlinx.coroutines.Dispatchers.IO) { locator.orchestrator }
        emitAll(orch.activeTransferFlow)
    }
        .flowOn(kotlinx.coroutines.Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000L), null)

    private val rawActiveTransfersMap: StateFlow<Map<String, ActiveTransferProgress>> = flow {
        val orch = withContext(kotlinx.coroutines.Dispatchers.IO) { locator.orchestrator }
        emitAll(orch.activeTransfersMapFlow)
    }
        .flowOn(kotlinx.coroutines.Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val monitoredFolders: StateFlow<List<MonitoredFolderEntity>> = observeDaoOnIo { it.observeMonitoredFolders() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Arsip file terhapus permanen (Hidupkan File Lama) di Pengaturan. */
    val deletedArchive: StateFlow<List<DeletedTombstoneEntity>> =
        observeDaoOnIo { it.observeDeletedTombstones() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentLogs: StateFlow<List<ActivityLogEntity>> = observeDaoOnIo { it.observeRecentLogs() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Sinyal katalog benar-benar sudah dimuat dari DB (emisi pertama
    // observeAllItems), agar Koleksi bisa membedakan "masih memuat" dari
    // "benar-benar kosong" dan tidak menampilkan pesan kosong sesaat.
    private val _isCatalogLoaded = MutableStateFlow(false)
    val isCatalogLoaded: StateFlow<Boolean> = _isCatalogLoaded.asStateFlow()

    // Pair atomik (daftar DB, sudah emisi pertama): flag loaded hanya boleh
    // menyala setelah merge daftar terfilter yang memuat emisi DB itu selesai,
    // bukan saat emisi DB mentah tiba (merge masih berjalan di Default).
    private val allItemsWithLoadedFlag: StateFlow<Pair<List<BackupItemEntity>, Boolean>> =
        observeDaoOnIo { it.observeAllItems() }
            .map { items -> items to true }
            .stateIn(
                viewModelScope, SharingStarted.WhileSubscribed(5000),
                emptyList<BackupItemEntity>() to false
            )

    val allItems: StateFlow<List<BackupItemEntity>> = allItemsWithLoadedFlag
        .map { it.first }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Kartu transfer Beranda/Aktivitas: nama file tersembunyi diganti
    // generik, termasuk di catatan status yang memuat nama aslinya.
    private fun genericizeHiddenTransfer(
        progress: ActiveTransferProgress,
        hiddenKeys: Set<String>,
        itemsById: Map<String, BackupItemEntity>
    ): ActiveTransferProgress {
        val item = itemsById[progress.itemId] ?: return progress
        if (com.example.data.db.collectionItemKey(item) !in hiddenKeys) return progress
        val generic = tr("File tersembunyi", "Hidden file")
        return progress.copy(
            displayName = generic,
            statusNote = progress.statusNote.replace(progress.displayName, generic)
        )
    }

    val activeTransferProgress: StateFlow<ActiveTransferProgress?> = combine(
        rawActiveTransferProgress, hiddenItemKeys, allItems
    ) { progress, hiddenKeys, items ->
        progress?.let {
            genericizeHiddenTransfer(it, hiddenKeys, items.associateBy { item -> item.id })
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000L), null)

    val activeTransfersMap: StateFlow<Map<String, ActiveTransferProgress>> = combine(
        rawActiveTransfersMap, hiddenItemKeys, allItems
    ) { activeMap, hiddenKeys, items ->
        if (hiddenKeys.isEmpty() || activeMap.isEmpty()) {
            activeMap
        } else {
            val itemsById = items.associateBy { it.id }
            activeMap.mapValues { (_, progress) ->
                genericizeHiddenTransfer(progress, hiddenKeys, itemsById)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000L), emptyMap())

    // State sesi Unduh Asli per kunci kanonik: Queued diset sinkron sebelum
    // launch agar tombol langsung berubah dan tap berulang tertolak.
    private val _restoreUiStates = MutableStateFlow<Map<String, RestoreSessionState>>(emptyMap())
    val restoreUiStates: StateFlow<Map<String, RestoreSessionState>> = _restoreUiStates.asStateFlow()

    val activityTransferItems: StateFlow<List<BackupItemEntity>> = combine(
        allItems,
        activeTransfersMap,
        settingsState,
        hiddenItemKeys
    ) { items, activeMap, settings, hiddenKeys ->
        filterItemsForTransferActivity(
            items = items,
            activeTransferIds = activeMap.keys,
            clearedBeforeMillis = settings.activityHistoryClearedAtMillis,
            dismissedItemKeys = settings.dismissedActivityItemKeys,
            hiddenItemKeys = hiddenKeys
        )
    }
        .flowOn(kotlinx.coroutines.Dispatchers.Default)
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Semua file media/dokumen di perangkat lokal (walau belum di-backup)
    private val _deviceMediaCandidates = MutableStateFlow<List<com.example.backup.MediaCandidateSummary>>(emptyList())
    val deviceMediaCandidates: StateFlow<List<com.example.backup.MediaCandidateSummary>> = _deviceMediaCandidates.asStateFlow()

    // Daftar ID item database yang file aslinya sudah tidak ada di perangkat lokal ("Hanya di Cloud")
    private val _missingLocalItemIds = MutableStateFlow<Set<String>>(emptySet())
    val missingLocalItemIds: StateFlow<Set<String>> = _missingLocalItemIds.asStateFlow()

    private val verifiedMissingLocalUris = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private val verifiedPresentLocalUris = java.util.concurrent.ConcurrentHashMap<String, Long>()
    private val collectionSyncPrefs by lazy {
        appContext.getSharedPreferences("collection_sync_cache", android.content.Context.MODE_PRIVATE)
    }

    private fun loadPersistedMissingLocalItemIds(): Set<String> {
        return runCatching {
            collectionSyncPrefs.getStringSet("missing_local_item_ids", emptySet())?.toSet() ?: emptySet()
        }.getOrDefault(emptySet())
    }

    private fun persistMissingLocalItemIds(ids: Set<String>) {
        runCatching {
            collectionSyncPrefs.edit()
                .putStringSet("missing_local_item_ids", HashSet(ids))
                .apply()
        }
    }

    /** ID item + alias duplikatnya (SHA+ukuran atau nama+ukuran sama). */
    private fun aliasIdsFor(items: Collection<BackupItemEntity>): Set<String> {
        if (items.isEmpty()) return emptySet()
        val ids = items.mapTo(HashSet()) { it.id }
        val shaKeys = items.filter { it.sha256.isNotBlank() && it.sizeBytes > 0L }
            .mapTo(HashSet()) { "${it.sha256.lowercase()}_${it.sizeBytes}" }
        val nameKeys = items.filter { it.displayName.isNotBlank() && it.sizeBytes > 0L }
            .mapTo(HashSet()) { "${it.displayName.trim().lowercase()}_${it.sizeBytes}" }
        for (candidate in allItems.value) {
            val shaHit = candidate.sha256.isNotBlank() && candidate.sizeBytes > 0L &&
                "${candidate.sha256.lowercase()}_${candidate.sizeBytes}" in shaKeys
            val nameHit = candidate.displayName.isNotBlank() && candidate.sizeBytes > 0L &&
                "${candidate.displayName.trim().lowercase()}_${candidate.sizeBytes}" in nameKeys
            if (shaHit || nameHit) ids.add(candidate.id)
        }
        return ids
    }

    /**
     * Unduhan selesai: label Lokal + Cloud berubah seketika, tanpa menunggu
     * scan galeri berikutnya. Alias ikut dibersihkan dari daftar missing.
     */
    private suspend fun markLocalPresentImmediately(items: Collection<BackupItemEntity>) {
        if (items.isEmpty()) return
        localSyncMutex.withLock { markLocalPresentLocked(items) }
    }

    private fun markLocalPresentLocked(items: Collection<BackupItemEntity>) {
        items.forEach { verifiedMissingLocalUris.remove(it.sourceUri) }
        val ids = aliasIdsFor(items)
        val current = _missingLocalItemIds.value
        val updated = current - ids
        if (updated != current) {
            _missingLocalItemIds.value = updated
            persistMissingLocalItemIds(updated)
        }
    }

    /**
     * File lokal baru saja dihapus (backup cloud dipertahankan): label
     * Hanya di Cloud + tombol Unduh Asli kembali seketika. State sesi
     * Tersimpan dibuang agar tombol tidak terkunci "Di Perangkat".
     */
    private suspend fun markLocalMissingImmediately(items: Collection<BackupItemEntity>) {
        if (items.isEmpty()) return
        localSyncMutex.withLock { markLocalMissingLocked(items) }
    }

    private fun markLocalMissingLocked(items: Collection<BackupItemEntity>) {
        val ids = aliasIdsFor(items)
        val current = _missingLocalItemIds.value
        val updated = current + ids
        if (updated != current) {
            _missingLocalItemIds.value = updated
            persistMissingLocalItemIds(updated)
        }
        val keys = items.mapTo(HashSet()) {
            restoreDedupeKey(it.sha256, it.sizeBytes, it.displayName, it.id)
        }
        synchronized(_restoreUiStates) {
            _restoreUiStates.value = _restoreUiStates.value - keys
        }
    }

    /** Item dihapus permanen: bersihkan state sesi + missing-nya. */
    private suspend fun clearRestoreSessionAndMissing(items: Collection<BackupItemEntity>) {
        if (items.isEmpty()) return
        localSyncMutex.withLock { clearRestoreSessionAndMissingLocked(items) }
    }

    private fun clearRestoreSessionAndMissingLocked(items: Collection<BackupItemEntity>) {
        val ids = aliasIdsFor(items)
        val current = _missingLocalItemIds.value
        val updated = current - ids
        if (updated != current) {
            _missingLocalItemIds.value = updated
            persistMissingLocalItemIds(updated)
        }
        val keys = items.mapTo(HashSet()) {
            restoreDedupeKey(it.sha256, it.sizeBytes, it.displayName, it.id)
        }
        synchronized(_restoreUiStates) {
            _restoreUiStates.value = _restoreUiStates.value - keys
        }
    }

    /**
     * ID item yang salinan hasil unduhannya (restoredPath) terbukti masih ada:
     * path absolut dicek langsung, salinan Downloads dicek batch nama+ukuran
     * MediaStore (termasuk nama aktual "(1)"). Inilah bukti lokal kedua di
     * samping file asli sourceUri; tanpa ini item yang aslinya sudah dihapus
     * selamanya terbaca Hanya di Cloud walau salinannya ada.
     */
    private fun restoredPresentItemIds(
        dbItems: List<BackupItemEntity>
    ): Set<String> {
        val candidates = dbItems.filter {
            !it.id.startsWith("device_") && !it.restoredPath.isNullOrBlank()
        }
        if (candidates.isEmpty()) return emptySet()
        val present = HashSet<String>()
        val needQuery = ArrayList<BackupItemEntity>()
        for (item in candidates) {
            val restoredPath = item.restoredPath.orEmpty()
            val absolutePresent = restoredPath.startsWith("/") && runCatching {
                File(restoredPath).let { file ->
                    file.isFile && file.length() > 0L &&
                        (item.sizeBytes <= 0L || file.length() == item.sizeBytes)
                }
            }.getOrDefault(false)
            if (hasLocalPresenceEvidence(absolutePresent, restoredCopyPresent = false)) {
                present.add(item.id)
            } else {
                needQuery.add(item)
            }
        }
        if (needQuery.isNotEmpty()) {
            val pairs = needQuery.mapNotNull { item ->
                restoredCopyDisplayName(item.restoredPath, item.displayName)
                    ?.let { it to item.sizeBytes }
            }
            val foundKeys = queryRestoredDownloadsNameSizePairs(pairs)
            for (item in needQuery) {
                val key = buildNameSizeKey(
                    restoredCopyDisplayName(item.restoredPath, item.displayName).orEmpty(),
                    item.sizeBytes
                )
                if (key != null && key in foundKeys) present.add(item.id)
            }
        }
        if (present.isEmpty()) return present
        // Alias duplikat file yang sama ikut terbukti lokal: salinan
        // Downloads-nya satu, walau restoredPath tercatat di baris alias.
        val presentItems = candidates.filter { it.id in present }
        val shaKeys = presentItems.filter { it.sha256.isNotBlank() && it.sizeBytes > 0L }
            .mapTo(HashSet()) { "${it.sha256.lowercase()}_${it.sizeBytes}" }
        val nameKeys = presentItems.filter { it.displayName.isNotBlank() && it.sizeBytes > 0L }
            .mapTo(HashSet()) { "${it.displayName.trim().lowercase()}_${it.sizeBytes}" }
        for (candidate in dbItems) {
            val shaHit = candidate.sha256.isNotBlank() && candidate.sizeBytes > 0L &&
                "${candidate.sha256.lowercase()}_${candidate.sizeBytes}" in shaKeys
            val nameHit = candidate.displayName.isNotBlank() && candidate.sizeBytes > 0L &&
                "${candidate.displayName.trim().lowercase()}_${candidate.sizeBytes}" in nameKeys
            if (shaHit || nameHit) present.add(candidate.id)
        }
        return present
    }

    @Volatile
    private var lastGalleryRefreshAtMs: Long = 0L

    @Volatile
    private var lastGalleryScanStartedAtMs: Long = 0L

    // Beta.7: dirty flag Koleksi menggantikan tick-gate yang bisa menelan event.
    private val galleryDirty = java.util.concurrent.atomic.AtomicBoolean(false)
    @Volatile
    private var lastTargetedGalleryRefreshAtMs: Long = 0L

    @Volatile
    private var lastMissingVerifyCompletedAtMs: Long = 0L

    @Volatile
    private var hasEmittedInitialCatalog = false

    @Volatile
    private var hasCompletedInitialMissingScan = false

    // Collection filters & search
    private val _selectedCollectionTab = MutableStateFlow(CollectionTab.ALL)
    val selectedCollectionTab: StateFlow<CollectionTab> = _selectedCollectionTab.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    // v1.5.0-beta.1: Love + folder custom Koleksi. Pengelompokan di app
    // saja; file asli dan backup tidak berubah.
    val collectionFolders: StateFlow<List<com.example.data.db.CollectionFolderEntity>> =
        observeDaoOnIo { it.observeCollectionFolders() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favoriteItemKeys: StateFlow<Set<String>> =
        observeDaoOnIo { dao ->
            dao.observeCollectionFavorites().map { favorites ->
                favorites.mapTo(LinkedHashSet(favorites.size)) { it.itemKey }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    /** Keanggotaan folder: folderId -> kumpulan collectionItemKey. */
    val collectionFolderMemberships: StateFlow<Map<Long, Set<String>>> =
        observeDaoOnIo { dao ->
            dao.observeCollectionFolderItems().map { rows ->
                rows.groupBy({ it.folderId }, { it.itemKey })
                    .mapValues { (_, keys) -> keys.toSet() }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    private val _openCollectionFolderId = MutableStateFlow<Long?>(null)
    val openCollectionFolderId: StateFlow<Long?> = _openCollectionFolderId.asStateFlow()

    private val _sortOption = MutableStateFlow(SortOption.NEWEST)
    val sortOption: StateFlow<SortOption> = _sortOption.asStateFlow()

    private val _collectionFilterInputs = combine(
        _selectedCollectionTab,
        _searchQuery,
        _sortOption
    ) { tab, query, sort ->
        Triple(tab, query, sort)
    }

    private val _collectionGroupInputs = combine(
        favoriteItemKeys,
        collectionFolderMemberships,
        _openCollectionFolderId,
        hiddenItemKeys
    ) { favorites, memberships, openFolderId, hiddenKeys ->
        Triple(favorites, memberships, openFolderId) to hiddenKeys
    }

    @OptIn(kotlinx.coroutines.FlowPreview::class)
    val filteredCatalogItems: StateFlow<List<BackupItemEntity>> = combine(
        allItemsWithLoadedFlag.debounce { (items, _) ->
            if (!hasEmittedInitialCatalog && items.isNotEmpty()) {
                hasEmittedInitialCatalog = true
                0L
            } else if (items.isEmpty()) {
                0L
            } else {
                55L
            }
        },
        _deviceMediaCandidates,
        _collectionFilterInputs,
        _collectionGroupInputs,
        settingsState
    ) { dbItemsWithFlag, deviceCandidates, filterTriple, groupTriple, settings ->
        mergeFilterAndSortCollectionItems(
            dbItems = dbItemsWithFlag.first,
            deviceCandidates = deviceCandidates,
            tab = filterTriple.first,
            query = filterTriple.second,
            sort = filterTriple.third,
            deletedHiddenUris = settings.deletedHiddenUris,
            deletedLocalOnlyUris = settings.deletedLocalOnlyUris,
            favoriteItemKeys = groupTriple.first.first,
            openFolderItemKeys = groupTriple.first.third?.let { folderId ->
                groupTriple.first.second[folderId] ?: emptySet()
            },
            hiddenItemKeys = groupTriple.second
        ) to dbItemsWithFlag.second
    }
        .flowOn(kotlinx.coroutines.Dispatchers.Default)
        .onEach { (_, dbLoaded) -> if (dbLoaded) _isCatalogLoaded.value = true }
        .map { it.first }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Semua item katalog tanpa filter tab, untuk sampul folder. */
    val allCatalogItems: StateFlow<List<BackupItemEntity>> = combine(
        allItems, _deviceMediaCandidates,
        settingsState.map { it.deletedHiddenUris to it.deletedLocalOnlyUris }.distinctUntilChanged(),
        hiddenItemKeys
    ) { dbItems, deviceCandidates, deleted, hiddenKeys ->
        mergeFilterAndSortCollectionItems(
            dbItems = dbItems, deviceCandidates = deviceCandidates,
            tab = CollectionTab.ALL, query = "", sort = SortOption.NEWEST,
            deletedHiddenUris = deleted.first,
            deletedLocalOnlyUris = deleted.second,
            hiddenItemKeys = hiddenKeys
        )
    }.flowOn(kotlinx.coroutines.Dispatchers.Default)
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Isi brankas Pengaturan -> File Tersembunyi (merge yang sama, terbalik). */
    val hiddenCatalogItems: StateFlow<List<BackupItemEntity>> = combine(
        allItems, _deviceMediaCandidates,
        settingsState.map { it.deletedHiddenUris to it.deletedLocalOnlyUris }.distinctUntilChanged(),
        hiddenItemKeys
    ) { dbItems, deviceCandidates, deleted, hiddenKeys ->
        if (hiddenKeys.isEmpty()) {
            emptyList()
        } else {
            mergeFilterAndSortCollectionItems(
                dbItems = dbItems, deviceCandidates = deviceCandidates,
                tab = CollectionTab.ALL, query = "", sort = SortOption.NEWEST,
                deletedHiddenUris = deleted.first,
                deletedLocalOnlyUris = deleted.second,
                hiddenItemKeys = hiddenKeys,
                hiddenOnly = true
            )
        }
    }.flowOn(kotlinx.coroutines.Dispatchers.Default)
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Brankas dibuka: pastikan kandidat perangkat cukup segar. */
    fun onHiddenFilesOpened() {
        refreshDeviceGalleryItems(force = false)
    }

    @Volatile
    private var backupBotFormTouchedByUser = false
    @Volatile
    private var loggingBotFormTouchedByUser = false
    @Volatile
    private var notificationBotFormTouchedByUser = false

    // Bot status states (diinisialisasi tanpa I/O Keystore di Main Thread; dimuat via Dispatchers.IO pada init)
    private val _backupBotStatus = MutableStateFlow(computeBotSummary(isBackupBot = true, allowBlockingIo = false))
    val backupBotStatus: StateFlow<BotConnectionSummary> = _backupBotStatus.asStateFlow()

    private val _loggingBotStatus = MutableStateFlow(computeBotSummary(isBackupBot = false, allowBlockingIo = false))
    val loggingBotStatus: StateFlow<BotConnectionSummary> = _loggingBotStatus.asStateFlow()

    // Inline Settings Bot Form States (for Backup Bot and Logging Bot)
    private val _backupBotForm = MutableStateFlow(createInitialBotForm(isBackupBot = true, allowBlockingIo = false))
    val backupBotForm: StateFlow<BotFormInputState> = _backupBotForm.asStateFlow()

    private val _loggingBotForm = MutableStateFlow(createInitialBotForm(isBackupBot = false, allowBlockingIo = false))
    val loggingBotForm: StateFlow<BotFormInputState> = _loggingBotForm.asStateFlow()

    private val _notificationBotStatus = MutableStateFlow(computeBotSummary(BotRole.NOTIFICATION, allowBlockingIo = false))
    val notificationBotStatus: StateFlow<BotConnectionSummary> = _notificationBotStatus.asStateFlow()

    private val _notificationBotForm = MutableStateFlow(createInitialBotForm(BotRole.NOTIFICATION, allowBlockingIo = false))
    val notificationBotForm: StateFlow<BotFormInputState> = _notificationBotForm.asStateFlow()

    private val _notificationListenerAccessGranted = MutableStateFlow(false)
    val notificationListenerAccessGranted: StateFlow<Boolean> = _notificationListenerAccessGranted.asStateFlow()

    // Live network & permissions snapshot
    private val _networkSnapshot = MutableStateFlow(
        ActiveNetworkSnapshot(
            isConnected = true,
            isValidated = true,
            isWifi = true,
            isCellular = false,
            isMetered = false,
            transportLabel = tr("Memeriksa jaringan...", "Checking network...")
        )
    )
    val networkSnapshot: StateFlow<ActiveNetworkSnapshot> = _networkSnapshot.asStateFlow()

    private val initialPermissionState = evaluateDetailedMediaPermissions()
    private val _mediaPermissionState = MutableStateFlow(initialPermissionState)
    val mediaPermissionState: StateFlow<MediaPermissionState> = _mediaPermissionState.asStateFlow()

    private val _hasMediaPermissions = MutableStateFlow(
        computeMediaPermissionsGranted(initialPermissionState, settingsState.value)
    )
    val hasMediaPermissions: StateFlow<Boolean> = _hasMediaPermissions.asStateFlow()

    private val _hasNotificationPermission = MutableStateFlow(
        evaluateNotificationPermissionGranted()
    )
    val hasNotificationPermission: StateFlow<Boolean> = _hasNotificationPermission.asStateFlow()

    private val _isBatteryOptimized = MutableStateFlow(false)
    val isBatteryOptimized: StateFlow<Boolean> = _isBatteryOptimized.asStateFlow()

    // Dialog & banner states
    private val _pairingDialogState = MutableStateFlow(PairingDialogUiState())
    val pairingDialogState: StateFlow<PairingDialogUiState> = _pairingDialogState.asStateFlow()

    private val _duplicateDialogState = MutableStateFlow<DuplicateConfirmDialogState?>(null)
    val duplicateDialogState: StateFlow<DuplicateConfirmDialogState?> = _duplicateDialogState.asStateFlow()

    private val _oldFilesPreview = MutableStateFlow<OldFilesScanPreview?>(null)
    val oldFilesPreview: StateFlow<OldFilesScanPreview?> = _oldFilesPreview.asStateFlow()

    private val _isScanningOldFiles = MutableStateFlow(false)
    val isScanningOldFiles: StateFlow<Boolean> = _isScanningOldFiles.asStateFlow()

    private val _selectedDetailItem = MutableStateFlow<BackupItemEntity?>(null)
    val selectedDetailItem: StateFlow<BackupItemEntity?> = _selectedDetailItem.asStateFlow()

    private val _selectedDetailParts = MutableStateFlow<List<BackupPartEntity>>(emptyList())
    val selectedDetailParts: StateFlow<List<BackupPartEntity>> = _selectedDetailParts.asStateFlow()

    private val _nonAudioMediaPreview = MutableStateFlow<InAppMediaPreviewState?>(null)
    private val _isMusicPlayerDialogVisible = MutableStateFlow(false)

    // Seed mini player saat lagu diketuk di Koleksi: mini player tampil
    // seketika dengan judul/cover lagu yang ditekan, sementara antrean
    // dan playback dibangun di belakang layar. Player penuh hanya dibuka
    // dari mini player (atau mengetuk lagu yang sedang aktif), saat state
    // engine sudah panas sehingga transisi shared element mulus. Token
    // menjaga tap cepat/stop tidak menyisakan seed lagu lama.
    private data class PendingMusicSeed(
        val token: Long,
        val state: com.example.media.BackgroundMusicState,
        val openFullPlayerWhenReady: Boolean = false
    )

    private val _pendingMusicSeed = MutableStateFlow<PendingMusicSeed?>(null)
    private val pendingMusicLock = Any()

    // Mode lirik dan status terjemahan diingat selama sesi musik yang
    // sama: tutup-buka player penuh dan ganti lagu tidak meresetnya.
    // Direset saat sesi dihentikan / sesi baru dimulai dari kosong.
    private val _musicShowLyrics = MutableStateFlow(false)
    val musicShowLyrics: StateFlow<Boolean> = _musicShowLyrics.asStateFlow()
    private val _musicShowTranslation = MutableStateFlow(false)
    val musicShowTranslation: StateFlow<Boolean> = _musicShowTranslation.asStateFlow()

    fun setMusicShowLyrics(show: Boolean) {
        _musicShowLyrics.value = show
    }

    fun setMusicShowTranslation(show: Boolean) {
        _musicShowTranslation.value = show
    }

    private fun resetMusicLyricsUiState() {
        _musicShowLyrics.value = false
        _musicShowTranslation.value = false
    }

    // Judul/artis metadata terakhir per lagu, agar seed mini player
    // langsung memakai judul asli dari cache, bukan nama file mentah
    // yang lalu berganti di tempat saat metadata engine tiba.
    private val musicTitleCache = object : LinkedHashMap<String, Pair<String?, String?>>(
        16, 0.75f, true
    ) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<String, Pair<String?, String?>>
        ): Boolean = size > 64
    }

    @Volatile
    private var pendingMusicToken = 0L

    val backgroundMusicState: StateFlow<com.example.media.BackgroundMusicState> = combine(
        locator.musicEngine.musicState,
        _pendingMusicSeed
    ) { engineState, pendingSeed ->
        engineState.previewState?.let { preview ->
            val metaTitle = preview.audioTitle?.takeIf { it.isNotBlank() }
            val metaArtist = preview.audioArtist?.takeIf { it.isNotBlank() }
            if (metaTitle != null || metaArtist != null) {
                synchronized(musicTitleCache) {
                    musicTitleCache[preview.item.id + "_" + preview.item.sha256] =
                        metaTitle to metaArtist
                }
            }
        }
        if (pendingSeed != null &&
            engineState.activeItem?.id != pendingSeed.state.activeItem?.id
        ) {
            pendingSeed.state
        } else {
            engineState
        }
    }.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        locator.musicEngine.musicState.value
    )

    val inAppMediaPreview: StateFlow<InAppMediaPreviewState?> = combine(
        _nonAudioMediaPreview,
        locator.musicEngine.previewStateFlow,
        _isMusicPlayerDialogVisible
    ) { nonAudio, musicPreview, showMusicDialog ->
        when {
            nonAudio != null -> nonAudio
            showMusicDialog && musicPreview != null -> musicPreview
            else -> null
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _itemPendingDelete = MutableStateFlow<BackupItemEntity?>(null)
    val itemPendingDelete: StateFlow<BackupItemEntity?> = _itemPendingDelete.asStateFlow()

    private val _isCollectionMultiSelectMode = MutableStateFlow(false)
    val isCollectionMultiSelectMode: StateFlow<Boolean> = _isCollectionMultiSelectMode.asStateFlow()

    private val _selectedCollectionItemIds = MutableStateFlow<Set<String>>(emptySet())
    val selectedCollectionItemIds: StateFlow<Set<String>> = _selectedCollectionItemIds.asStateFlow()

    // Sembunyi massal (mata tertutup di Pilih Banyak): guard atomik agar
    // ketuk dobel tidak menjalankan dua batch, StateFlow agar tombolnya
    // mati selama proses berjalan.
    private val hideSelectedGuard = java.util.concurrent.atomic.AtomicBoolean(false)
    private val _isHideSelectedInFlight = MutableStateFlow(false)
    val isHideSelectedInFlight: StateFlow<Boolean> = _isHideSelectedInFlight.asStateFlow()

    // Token Urungkan sembunyi massal: hanya kunci yang benar-benar baru
    // disisipkan batch itu (kunci yang sudah tersembunyi sebelumnya tidak
    // ikut ditampilkan lagi). Id token = id snackbar aksinya.
    private data class HideUndoToken(val snackbarId: Long, val keys: List<String>)

    private val hideUndoLock = Any()
    private var pendingHideUndo: HideUndoToken? = null
    private val snackbarIdSequence = java.util.concurrent.atomic.AtomicLong(0L)

    private val _itemsPendingBatchDelete = MutableStateFlow<List<BackupItemEntity>>(emptyList())
    val itemsPendingBatchDelete: StateFlow<List<BackupItemEntity>> = _itemsPendingBatchDelete.asStateFlow()

    // Dialog persetujuan hapus MediaStore dari sistem (Android 11+).
    // MainActivity mengamati ini dan meluncurkan IntentSender-nya.
    private val _pendingMediaDeleteIntentSender = MutableStateFlow<IntentSender?>(null)
    val pendingMediaDeleteIntentSender: StateFlow<IntentSender?> = _pendingMediaDeleteIntentSender.asStateFlow()
    private var mediaDeleteConsentDeferred: CompletableDeferred<Boolean>? = null

    fun onMediaDeleteConsentResult(granted: Boolean) {
        _pendingMediaDeleteIntentSender.value = null
        mediaDeleteConsentDeferred?.complete(granted)
        mediaDeleteConsentDeferred = null
    }

    /** Hasil permintaan persetujuan hapus sistem; gagal tidak disamarkan jadi kosong. */
    private sealed interface MediaDeleteConsentOutcome {
        data class Granted(val consentedUris: Set<String>) : MediaDeleteConsentOutcome
        data object Cancelled : MediaDeleteConsentOutcome
        data class Failed(val message: String) : MediaDeleteConsentOutcome
    }

    /**
     * Minta persetujuan sistem untuk menghapus media perangkat (satu dialog
     * untuk satuan maupun batch). Sumber SAF/file diresolusi orchestrator ke
     * padanan MediaStore-nya. Batal = Cancelled; exception
     * createDeleteRequest = Failed dengan pesan jujur + log diagnostik,
     * tidak pernah ditelan menjadi set kosong.
     */
    private suspend fun requestMediaDeleteConsent(
        targets: List<BackupItemEntity>,
        mode: DeleteCollectionMode
    ): MediaDeleteConsentOutcome {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            return MediaDeleteConsentOutcome.Granted(emptySet())
        }
        val plan = locator.orchestrator.prepareMediaDeleteConsent(targets, mode)
        if (plan.mediaUris.isEmpty()) {
            // Tidak ada URI MediaStore yang perlu persetujuan (mis. SAF murni
            // tanpa padanan galeri): lanjut ke hapus langsung di orchestrator,
            // yang memverifikasi dan melaporkan penyebab spesifiknya.
            locator.logger.log(
                level = "WARN",
                category = "CATALOG",
                title = "Diagnostik Persetujuan Hapus",
                message = "Dialog sistem tidak dibuat: terkumpul=${plan.collectedCount}, " +
                    "belum teresolusi=${plan.unresolvedCount}. Lanjut hapus langsung terverifikasi."
            )
            return MediaDeleteConsentOutcome.Granted(emptySet())
        }
        val pendingIntent = try {
            MediaStore.createDeleteRequest(appContext.contentResolver, plan.mediaUris)
        } catch (e: Exception) {
            locator.logger.log(
                level = "ERROR",
                category = "CATALOG",
                title = "Diagnostik Persetujuan Hapus",
                message = "createDeleteRequest gagal untuk ${plan.mediaUris.size} URI MediaStore " +
                    "(terkumpul=${plan.collectedCount}, belum teresolusi=${plan.unresolvedCount}): " +
                    "${e.javaClass.simpleName}: ${e.message ?: "-"}"
            )
            return MediaDeleteConsentOutcome.Failed(
                tr(
                    "Dialog hapus dari sistem gagal dibuat, jadi tidak ada yang diubah. Detailnya tercatat di log diagnostik.",
                    "The system delete dialog could not be created, so nothing was changed. Details were recorded in the diagnostic log."
                )
            )
        }
        locator.logger.log(
            level = "INFO",
            category = "CATALOG",
            title = "Diagnostik Persetujuan Hapus",
            message = "Dialog sistem diluncurkan untuk ${plan.mediaUris.size} URI MediaStore " +
                "(terkumpul=${plan.collectedCount}, belum teresolusi=${plan.unresolvedCount})."
        )
        val deferred = CompletableDeferred<Boolean>()
        mediaDeleteConsentDeferred = deferred
        _pendingMediaDeleteIntentSender.value = pendingIntent.intentSender
        val granted = deferred.await()
        if (!granted) return MediaDeleteConsentOutcome.Cancelled
        val grantedMedia = plan.mediaUris.map { it.toString() }.toSet()
        // Sertakan URI sumber asli yang padanan MediaStore-nya disetujui,
        // agar orchestrator tahu file SAF/file itu sudah hilang.
        val grantedSources = plan.sourceUriToMediaUri
            .filterValues { it in grantedMedia }
            .keys
        return MediaDeleteConsentOutcome.Granted(grantedMedia + grantedSources)
    }

    private val _snackbarMessage = MutableStateFlow<SnackbarUiState?>(null)
    val snackbarMessage: StateFlow<SnackbarUiState?> = _snackbarMessage.asStateFlow()

    private val _previewCacheSizeBytes = MutableStateFlow(0L)
    val previewCacheSizeBytes: StateFlow<Long> = _previewCacheSizeBytes.asStateFlow()

    private val _lyricsTranslationCacheSizeBytes = MutableStateFlow(0L)
    val lyricsTranslationCacheSizeBytes: StateFlow<Long> =
        _lyricsTranslationCacheSizeBytes.asStateFlow()

    private val _coverCacheSizeBytes = MutableStateFlow(0L)
    val coverCacheSizeBytes: StateFlow<Long> = _coverCacheSizeBytes.asStateFlow()

    private var pairingPollJob: Job? = null
    private var activePreviewJob: Job? = null
    private var activeStreamObserverJob: Job? = null
    private val localSyncMutex = kotlinx.coroutines.sync.Mutex()
    private val galleryScanMutex = kotlinx.coroutines.sync.Mutex()

    val systemDiagnostics: StateFlow<List<com.example.data.db.SystemDiagnosticEntity>> = observeDaoOnIo { it.observeRecentDiagnostics() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val systemMonitoringStatus: StateFlow<com.example.data.db.SystemMonitoringStatus> = combine(
        settingsState,
        _mediaPermissionState,
        activeTransfersMap,
        queuedCount,
        _networkSnapshot
    ) { settings, perms, activeTransfers, qCount, netSnap ->
        calculateMonitoringStatus(settings, perms, activeTransfers, qCount, netSnap)
    }
        .flowOn(kotlinx.coroutines.Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, com.example.data.db.SystemMonitoringStatus.MONITORING_CONFIGURED)

    fun calculateMonitoringStatus(
        settings: BackupSettingsState,
        perms: MediaPermissionState,
        activeTransfers: Map<String, ActiveTransferProgress>,
        queuedCount: Int,
        netSnap: ActiveNetworkSnapshot
    ): com.example.data.db.SystemMonitoringStatus {
        if (!settings.autoBackupEnabled) {
            return com.example.data.db.SystemMonitoringStatus.MONITORING_CONFIGURED
        }
        if (!perms.hasAnyMediaPermission) {
            return com.example.data.db.SystemMonitoringStatus.PERMISSION_REQUIRED
        }
        val isTransferActive = activeTransfers.values.any {
            it.canonicalStatus in setOf(
                com.example.data.db.TransferCanonicalStatus.UPLOADING,
                com.example.data.db.TransferCanonicalStatus.DOWNLOADING,
                com.example.data.db.TransferCanonicalStatus.ASSEMBLING,
                com.example.data.db.TransferCanonicalStatus.VERIFYING
            )
        }
        if (isTransferActive) {
            return com.example.data.db.SystemMonitoringStatus.UPLOAD_ACTIVE
        }
        if (com.example.worker.SystemDiagnosticTracker.schedulingFailed) {
            return com.example.data.db.SystemMonitoringStatus.SCHEDULING_FAILED
        }
        if (queuedCount > 0) {
            if (!netSnap.isConnected) {
                return com.example.data.db.SystemMonitoringStatus.NETWORK_UNAVAILABLE
            }
            val wifiPolicyBlocked = settings.networkPolicy == NetworkPolicyMode.WIFI_ONLY && !netSnap.isWifi
            if (wifiPolicyBlocked) {
                return com.example.data.db.SystemMonitoringStatus.NETWORK_UNAVAILABLE
            }
            return com.example.data.db.SystemMonitoringStatus.QUEUE_PENDING
        }
        val isObserverActive = com.example.backup.MediaDetectionAndScanner.isObserverRegistered ||
            (locator.isMediaScannerInitialized && locator.mediaScanner.isObserverRegistered())
        val isFgsActive = com.example.worker.BackupForegroundService.isServiceCurrentlyForeground
        if (isObserverActive || isFgsActive) {
            return com.example.data.db.SystemMonitoringStatus.MONITORING_ACTIVE
        }
        return com.example.data.db.SystemMonitoringStatus.MONITORING_CONFIGURED
    }

    fun clearAllDiagnostics() {
        com.example.worker.SystemDiagnosticTracker.clearAll()
        if (locator.isMediaScannerInitialized) {
            locator.mediaScanner.clearScanDiagnostics()
        }
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            com.example.worker.SystemDiagnosticTracker.clearAll()
            locator.dao.clearAllDiagnostics()
            com.example.worker.SystemDiagnosticTracker.clearAll()
            postMessage(tr("Riwayat diagnostik 24/7 dibersihkan.", "24/7 diagnostics history cleared."))
        }
    }

    init {
        viewModelScope.launch {
            settingsState.collect { settings ->
                com.example.ui.AppLanguageState.code = settings.appLanguage
                // Selama debounce slider live, jangan timpa nilai hidup
                // dengan snapshot lama; di luar itu ikuti prefs (impor dll).
                syncEqLiveFromSettings(settings)
                applyEqLiveToEngine()
            }
        }
        // Beta.16 UI terlebih dahulu: jangan mulai engine bersamaan
        // dengan konstruksi ViewModel/frame pertama.
        locator.startBackgroundAutoBackupEngine(
            startupDelayMs = ServiceLocator.ENGINE_UI_START_DELAY_MS
        )
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val cachedMissing = loadPersistedMissingLocalItemIds()
            if (cachedMissing.isNotEmpty() && _missingLocalItemIds.value.isEmpty() && !hasCompletedInitialMissingScan) {
                _missingLocalItemIds.value = cachedMissing
            }
            val initialBackupForm = createInitialBotForm(isBackupBot = true, allowBlockingIo = true)
            if (!backupBotFormTouchedByUser) {
                _backupBotForm.value = initialBackupForm
            }
            val initialLoggingForm = createInitialBotForm(isBackupBot = false, allowBlockingIo = true)
            if (!loggingBotFormTouchedByUser) {
                _loggingBotForm.value = initialLoggingForm
            }
            val initialNotificationForm = createInitialBotForm(BotRole.NOTIFICATION, allowBlockingIo = true)
            if (!notificationBotFormTouchedByUser) {
                _notificationBotForm.value = initialNotificationForm
            }
            // Observer didaftarkan engine setelah jeda UI; jangan paksa
            // konstruksi scanner/database bersamaan frame pertama.
        }
        refreshSystemAndBotState(rescanGallery = false)
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            @OptIn(kotlinx.coroutines.FlowPreview::class)
            combine(allItems, settingsState) { items, settings ->
                items to settings.deletedLocalOnlyUris
            }
                .debounce { (items, _) ->
                    if (!hasCompletedInitialMissingScan && items.isNotEmpty()) 0L else 140L
                }
                .collect { (items, deletedLocalOnlyUris) ->
                    updateMissingLocalItemIds(
                        dbItems = items,
                        scanned = _deviceMediaCandidates.value,
                        deletedLocalOnlyUris = deletedLocalOnlyUris
                    )
                    if (items.isNotEmpty()) {
                        hasCompletedInitialMissingScan = true
                    }
                }
        }
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            @OptIn(kotlinx.coroutines.FlowPreview::class)
            locator.mediaScanner.deviceMediaChangeTick
                .debounce(300L)
                .collect { tick ->
                    try {
                        if (tick > 0L) {
                            // Event tidak pernah ditelan tick-gate: tandai dirty,
                            // refresh targeted segera, scan penuh ter-throttle.
                            galleryDirty.set(true)
                            refreshKoleksiTargeted()
                        }
                    } catch (ce: kotlinx.coroutines.CancellationException) {
                        throw ce
                    } catch (_: Throwable) {
                    }
                }
        }
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            locator.preferences.settingsFlow
                .map { s ->
                    listOf(
                        s.autoBackupEnabled,
                        s.networkPolicy,
                        s.backupPhotos,
                        s.backupVideos,
                        s.backupDocuments,
                        s.pauseOnLowBattery,
                        s.requireCharging
                    )
                }
                .distinctUntilChanged()
                .collect {
                    try {
                        val s = locator.preferences.getSnapshot()
                        val hasSaf = runCatching { locator.dao.countEnabledMonitoredFolders() > 0 }.getOrDefault(false)
                        val perms = evaluateDetailedMediaPermissions(hasSafFoldersOverride = hasSaf)
                        _mediaPermissionState.value = perms
                        _hasMediaPermissions.value = computeMediaPermissionsGranted(perms, s)
                        _hasNotificationPermission.value = evaluateNotificationPermissionGranted()
                        if (s.autoBackupEnabled) {
                            locator.mediaScanner.startContinuousBackgroundWatch()
                        } else {
                            BackupSyncWorker.scheduleOrUpdatePeriodicWork(
                                context = appContext,
                                autoBackupEnabled = false,
                                policyMode = s.networkPolicy
                            )
                        }
                    } catch (ce: kotlinx.coroutines.CancellationException) {
                        throw ce
                    } catch (_: Throwable) {
                    }
                }
        }
    }

    /**
     * Dipanggil saat aplikasi kembali ke foreground setelah berada di latar belakang.
     * Memverifikasi ulang keberadaan file lokal via batch query MediaStore (< 15ms di IO thread)
     * agar foto/video/file yang dihapus dari luar aplikasi langsung berstatus "Hanya di Cloud"
     * tanpa memblokir Main Thread ataupun menunggu debounce scan galeri.
     */
    fun onAppResumedFromBackground() {
        // Screenshot/penghapusan saat di app lain: targeted dulu agar Koleksi
        // segar segera, sweep missing di bawah tetap berjalan ter-throttle mutex.
        galleryDirty.set(true)
        refreshKoleksiTargeted()
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            localSyncMutex.withLock {
                val dbItems = runCatching { locator.dao.getAllItemsSnapshot() }.getOrDefault(emptyList())
                if (dbItems.isNotEmpty()) {
                    val deletedLocalOnlyUris = runCatching {
                        locator.preferences.getSnapshot().deletedLocalOnlyUris
                    }.getOrDefault(emptySet())

                    val presentMediaKeys = queryPresentMediaStoreKeysBatch(dbItems)
                    val restoredPresentIds = restoredPresentItemIds(dbItems)
                    val now = System.currentTimeMillis()
                    val detectedMissingIds = HashSet<String>(_missingLocalItemIds.value)
                    val missingCandidateUris = HashSet<String>()
                    val needVerifyItems = ArrayList<BackupItemEntity>()

                    for (dbItem in dbItems) {
                        if (dbItem.id.startsWith("device_")) continue
                        val uriStr = dbItem.sourceUri
                        if (dbItem.id in restoredPresentIds) {
                            // Salinan Downloads terbukti ada: lokal, walau
                            // file asli sudah dihapus (deleted_local://).
                            verifiedMissingLocalUris.remove(uriStr)
                            detectedMissingIds.remove(dbItem.id)
                            continue
                        }
                        if (uriStr.startsWith("deleted_local://") || uriStr.isBlank() || uriStr in deletedLocalOnlyUris) {
                            detectedMissingIds.add(dbItem.id)
                            continue
                        }
                        val target = extractMediaStoreMatchTarget(uriStr)
                        if (target != null && presentMediaKeys.matches(target)) {
                            verifiedMissingLocalUris.remove(uriStr)
                            if (verifiedPresentLocalUris.size < 5_000) {
                                verifiedPresentLocalUris[uriStr] = now
                            }
                            detectedMissingIds.remove(dbItem.id)
                        } else if (uriStr.startsWith("file://")) {
                            val path = runCatching { Uri.parse(uriStr).path }.getOrNull()
                            val exists = !path.isNullOrBlank() && File(path).let { it.exists() && it.length() > 0L }
                            if (exists) {
                                verifiedMissingLocalUris.remove(uriStr)
                                if (verifiedPresentLocalUris.size < 5_000) {
                                    verifiedPresentLocalUris[uriStr] = now
                                }
                                detectedMissingIds.remove(dbItem.id)
                            } else {
                                needVerifyItems.add(dbItem)
                            }
                        } else {
                            needVerifyItems.add(dbItem)
                        }
                    }

                    if (needVerifyItems.isNotEmpty()) {
                        val presentByNameSize = queryPresentMediaStoreNameSizeBatch(needVerifyItems)
                        val stillUnverified = ArrayList<BackupItemEntity>()
                        for (dbItem in needVerifyItems) {
                            val nameSizeKey = buildNameSizeKey(dbItem.displayName, dbItem.sizeBytes)
                            if (nameSizeKey != null && nameSizeKey in presentByNameSize) {
                                verifiedMissingLocalUris.remove(dbItem.sourceUri)
                                if (verifiedPresentLocalUris.size < 5_000) {
                                    verifiedPresentLocalUris[dbItem.sourceUri] = now
                                }
                                detectedMissingIds.remove(dbItem.id)
                            } else {
                                stillUnverified.add(dbItem)
                            }
                        }
                        if (stillUnverified.isNotEmpty()) {
                            val safSummaries = runCatching { locator.dao.getAllSafNameSizeSummaries() }.getOrDefault(emptyList())
                            val safDocUris = safSummaries.mapTo(HashSet(safSummaries.size)) { it.docUri }
                            val safNameSizeKeys = safSummaries.mapNotNullTo(HashSet(safSummaries.size)) {
                                buildNameSizeKey(it.displayName, it.sizeBytes)
                            }
                            val hasUnindexedSafFolders = safSummaries.isEmpty() &&
                                runCatching { locator.dao.countEnabledMonitoredFolders() > 0 }.getOrDefault(false)

                            val needIndividualProbe = ArrayList<BackupItemEntity>(stillUnverified.size)
                            for (dbItem in stillUnverified) {
                                val uriStr = dbItem.sourceUri
                                val nameSizeKey = buildNameSizeKey(dbItem.displayName, dbItem.sizeBytes)
                                val inSafIndex = uriStr in safDocUris || (nameSizeKey != null && nameSizeKey in safNameSizeKeys)
                                if (isStandardMediaStoreNonPickerUri(uriStr) && !inSafIndex && !hasUnindexedSafFolders) {
                                    verifiedPresentLocalUris.remove(uriStr)
                                    if (uriStr.isNotBlank() && verifiedMissingLocalUris.size < 5_000) {
                                        verifiedMissingLocalUris.add(uriStr)
                                    }
                                    detectedMissingIds.add(dbItem.id)
                                    missingCandidateUris.add(uriStr)
                                } else {
                                    needIndividualProbe.add(dbItem)
                                }
                            }

                            if (needIndividualProbe.isNotEmpty()) {
                                val immediateSnapshot = detectedMissingIds.toSet()
                                if (_missingLocalItemIds.value != immediateSnapshot) {
                                    _missingLocalItemIds.value = immediateSnapshot
                                    persistMissingLocalItemIds(immediateSnapshot)
                                }
                                val probeSemaphore = Semaphore(6)
                                val probeResults = java.util.Collections.synchronizedMap(HashMap<String, Boolean>(needIndividualProbe.size))
                                for (chunk in needIndividualProbe.chunked(80)) {
                                    coroutineScope {
                                        chunk.map { dbItem ->
                                            async(kotlinx.coroutines.Dispatchers.IO) {
                                                probeSemaphore.withPermit {
                                                    val present = runCatching {
                                                        locator.orchestrator.isOriginalLocalFilePresent(dbItem)
                                                    }.getOrDefault(false)
                                                    probeResults[dbItem.id] = present
                                                }
                                            }
                                        }.awaitAll()
                                    }
                                    kotlinx.coroutines.yield()
                                }
                                for (dbItem in needIndividualProbe) {
                                    val present = probeResults[dbItem.id] == true
                                    if (present) {
                                        verifiedMissingLocalUris.remove(dbItem.sourceUri)
                                        if (verifiedPresentLocalUris.size < 5_000) {
                                            verifiedPresentLocalUris[dbItem.sourceUri] = now
                                        }
                                        detectedMissingIds.remove(dbItem.id)
                                    } else {
                                        verifiedPresentLocalUris.remove(dbItem.sourceUri)
                                        if (dbItem.sourceUri.isNotBlank() && verifiedMissingLocalUris.size < 5_000) {
                                            verifiedMissingLocalUris.add(dbItem.sourceUri)
                                        }
                                        detectedMissingIds.add(dbItem.id)
                                        missingCandidateUris.add(dbItem.sourceUri)
                                    }
                                }
                            }
                        }
                    }

                    val currentCandidates = _deviceMediaCandidates.value
                    if (currentCandidates.isNotEmpty()) {
                        val fakeItemsForCandidateCheck = currentCandidates.mapNotNull { c ->
                            extractMediaStoreMatchTarget(c.uri.toString())?.let {
                                BackupItemEntity(
                                    id = "cand_${it.mediaId}",
                                    sourceUri = c.uri.toString(),
                                    displayName = c.displayName,
                                    mimeType = c.mimeType,
                                    category = "PHOTO",
                                    sizeBytes = c.sizeBytes,
                                    sha256 = "",
                                    status = "NOT_BACKED_UP",
                                    totalParts = 1,
                                    uploadedParts = 0,
                                    uploadedBytes = 0L,
                                    botId = 0L,
                                    targetChatId = 0L,
                                    createdAt = c.dateAddedMillis,
                                    updatedAt = c.dateAddedMillis,
                                    backedUpAt = null
                                )
                            }
                        }
                        val presentCandidateKeys = if (fakeItemsForCandidateCheck.isNotEmpty()) {
                            queryPresentMediaStoreKeysBatch(fakeItemsForCandidateCheck)
                        } else {
                            PresentMediaStoreKeys.EMPTY
                        }
                        val filteredCandidates = currentCandidates.filter { c ->
                            val uriStr = c.uri.toString()
                            val target = extractMediaStoreMatchTarget(uriStr)
                            when {
                                uriStr in missingCandidateUris -> false
                                target != null -> presentCandidateKeys.matches(target)
                                uriStr.startsWith("file://") -> {
                                    val path = runCatching { Uri.parse(uriStr).path }.getOrNull()
                                    !path.isNullOrBlank() && File(path).exists()
                                }
                                else -> true
                            }
                        }
                        if (filteredCandidates.size != currentCandidates.size) {
                            _deviceMediaCandidates.value = filteredCandidates
                        }
                    }

                    val nextMissing = detectedMissingIds.toSet()
                    if (_missingLocalItemIds.value != nextMissing) {
                        _missingLocalItemIds.value = nextMissing
                    }
                    persistMissingLocalItemIds(nextMissing)
                    lastMissingVerifyCompletedAtMs = System.currentTimeMillis()
                }
            }
            galleryScanMutex.withLock {
                refreshDeviceGalleryInternal(force = true, skipMissingRecheck = true)
            }
        }
    }

    internal suspend fun updateMissingLocalItemIds(
        dbItems: List<BackupItemEntity>,
        scanned: List<com.example.backup.MediaCandidateSummary>,
        deletedLocalOnlyUris: Set<String>
    ) {
        localSyncMutex.withLock {
            updateMissingLocalItemIdsInternal(
                dbItems = dbItems,
                scanned = scanned,
                deletedLocalOnlyUris = deletedLocalOnlyUris,
                bypassPresentCache = false
            )
        }
    }

    private suspend fun updateMissingLocalItemIdsInternal(
        dbItems: List<BackupItemEntity>,
        scanned: List<com.example.backup.MediaCandidateSummary>,
        deletedLocalOnlyUris: Set<String>,
        bypassPresentCache: Boolean
    ) {
        if (dbItems.isEmpty()) {
            if (_missingLocalItemIds.value.isNotEmpty()) {
                _missingLocalItemIds.value = emptySet()
            }
            persistMissingLocalItemIds(emptySet())
            return
        }
        val scannedUris = scanned.mapTo(HashSet(scanned.size.coerceAtLeast(1))) { it.uri.toString() }
        val scannedNameSize = HashSet<String>(scanned.size.coerceAtLeast(1))
        for (cand in scanned) {
            buildNameSizeKey(cand.displayName, cand.sizeBytes)?.let { scannedNameSize.add(it) }
        }
        val now = System.currentTimeMillis()
        val missing = java.util.Collections.synchronizedSet(HashSet<String>())
        val uncachedItems = ArrayList<BackupItemEntity>()
        // Bukti salinan Downloads diperiksa SEBELUM shortcut deleted_local /
        // verifiedMissing: salinan yang ada membatalkan keduanya, dan
        // shortcut lama tidak boleh menyembunyikannya selamanya.
        val restoredPresentIds = restoredPresentItemIds(dbItems)

        for (dbItem in dbItems) {
            if (dbItem.id.startsWith("device_")) continue
            val uriStr = dbItem.sourceUri
            if (dbItem.id in restoredPresentIds) {
                verifiedMissingLocalUris.remove(uriStr)
                continue
            }
            if (uriStr.startsWith("deleted_local://") || uriStr.isBlank() || uriStr in deletedLocalOnlyUris) {
                missing.add(dbItem.id)
                continue
            }
            val itemNameSizeKey = buildNameSizeKey(dbItem.displayName, dbItem.sizeBytes)
            if (uriStr in scannedUris || (itemNameSizeKey != null && itemNameSizeKey in scannedNameSize)) {
                verifiedMissingLocalUris.remove(uriStr)
                if (verifiedPresentLocalUris.size < 5_000) {
                    verifiedPresentLocalUris[uriStr] = now
                }
                continue
            }
            if (!bypassPresentCache && verifiedMissingLocalUris.contains(uriStr)) {
                missing.add(dbItem.id)
                continue
            }
            val cachedPresentAt = verifiedPresentLocalUris[uriStr]
            if (!bypassPresentCache && cachedPresentAt != null && (now - cachedPresentAt) in 0L until 120_000L) {
                continue
            }
            uncachedItems.add(dbItem)
        }

        if (uncachedItems.isEmpty()) {
            val finalSnapshot = missing.toSet()
            if (_missingLocalItemIds.value != finalSnapshot) {
                _missingLocalItemIds.value = finalSnapshot
            }
            persistMissingLocalItemIds(finalSnapshot)
            return
        }

        // Batch query MediaStore lintas kategori & semua volume (internal + MicroSD) (< 25ms)
        val presentMediaKeys = queryPresentMediaStoreKeysBatch(uncachedItems)
        val needNameSizeOrProbe = ArrayList<BackupItemEntity>(uncachedItems.size)
        for (dbItem in uncachedItems) {
            val target = extractMediaStoreMatchTarget(dbItem.sourceUri)
            if (target != null && presentMediaKeys.matches(target)) {
                verifiedMissingLocalUris.remove(dbItem.sourceUri)
                if (verifiedPresentLocalUris.size < 5_000) {
                    verifiedPresentLocalUris[dbItem.sourceUri] = now
                }
            } else if (dbItem.sourceUri.startsWith("file://")) {
                val path = runCatching { Uri.parse(dbItem.sourceUri).path }.getOrNull()
                if (!path.isNullOrBlank() && File(path).let { it.exists() && it.length() > 0L }) {
                    verifiedMissingLocalUris.remove(dbItem.sourceUri)
                    if (verifiedPresentLocalUris.size < 5_000) {
                        verifiedPresentLocalUris[dbItem.sourceUri] = now
                    }
                } else {
                    needNameSizeOrProbe.add(dbItem)
                }
            } else {
                needNameSizeOrProbe.add(dbItem)
            }
        }

        val afterNameSize = if (needNameSizeOrProbe.isNotEmpty()) {
            val matchedByNameSize = queryPresentMediaStoreNameSizeBatch(needNameSizeOrProbe)
            val remaining = ArrayList<BackupItemEntity>(needNameSizeOrProbe.size)
            for (dbItem in needNameSizeOrProbe) {
                val nameSizeKey = buildNameSizeKey(dbItem.displayName, dbItem.sizeBytes)
                if (nameSizeKey != null && nameSizeKey in matchedByNameSize) {
                    verifiedMissingLocalUris.remove(dbItem.sourceUri)
                    if (verifiedPresentLocalUris.size < 5_000) {
                        verifiedPresentLocalUris[dbItem.sourceUri] = now
                    }
                } else {
                    remaining.add(dbItem)
                }
            }
            remaining
        } else {
            emptyList()
        }

        val needIndividualProbe = if (afterNameSize.isNotEmpty()) {
            val safSummaries = runCatching { locator.dao.getAllSafNameSizeSummaries() }.getOrDefault(emptyList())
            val safDocUris = safSummaries.mapTo(HashSet(safSummaries.size)) { it.docUri }
            val safNameSizeKeys = safSummaries.mapNotNullTo(HashSet(safSummaries.size)) {
                buildNameSizeKey(it.displayName, it.sizeBytes)
            }
            val hasUnindexedSafFolders = safSummaries.isEmpty() &&
                runCatching { locator.dao.countEnabledMonitoredFolders() > 0 }.getOrDefault(false)

            val slowProbeList = ArrayList<BackupItemEntity>(afterNameSize.size)
            for (dbItem in afterNameSize) {
                val uriStr = dbItem.sourceUri
                val nameSizeKey = buildNameSizeKey(dbItem.displayName, dbItem.sizeBytes)
                val inSafIndex = uriStr in safDocUris || (nameSizeKey != null && nameSizeKey in safNameSizeKeys)
                if (isStandardMediaStoreNonPickerUri(uriStr) && !inSafIndex && !hasUnindexedSafFolders) {
                    verifiedPresentLocalUris.remove(uriStr)
                    if (uriStr.isNotBlank() && verifiedMissingLocalUris.size < 5_000) {
                        verifiedMissingLocalUris.add(uriStr)
                    }
                    missing.add(dbItem.id)
                } else {
                    slowProbeList.add(dbItem)
                }
            }
            slowProbeList
        } else {
            emptyList()
        }

        // Terbitkan hasil batch MediaStore seketika agar label "Hanya Cloud" tidak tertahan probe SAF
        if (needIndividualProbe.isNotEmpty()) {
            val immediateSnapshot = missing.toSet()
            if (_missingLocalItemIds.value != immediateSnapshot) {
                _missingLocalItemIds.value = immediateSnapshot
                persistMissingLocalItemIds(immediateSnapshot)
            }

            val probeSorted = needIndividualProbe.sortedByDescending {
                it.status == com.example.data.db.JobStatus.COMPLETED.name ||
                    it.status == com.example.data.db.JobStatus.RESTORED.name
            }
            val probeLimit = probeSorted.take(2_000)
            val probeSemaphore = Semaphore(6)
            val chunkSize = 80
            for (chunkStart in probeLimit.indices step chunkSize) {
                val chunk = probeLimit.subList(chunkStart, (chunkStart + chunkSize).coerceAtMost(probeLimit.size))
                coroutineScope {
                    chunk.map { dbItem ->
                        async(kotlinx.coroutines.Dispatchers.IO) {
                            probeSemaphore.withPermit {
                                val present = runCatching {
                                    locator.orchestrator.isOriginalLocalFilePresent(dbItem)
                                }.getOrDefault(false)
                                val uriStr = dbItem.sourceUri
                                if (!present) {
                                    verifiedPresentLocalUris.remove(uriStr)
                                    if (uriStr.isNotBlank() && verifiedMissingLocalUris.size < 5_000) {
                                        verifiedMissingLocalUris.add(uriStr)
                                    }
                                    missing.add(dbItem.id)
                                } else {
                                    verifiedMissingLocalUris.remove(uriStr)
                                    if (verifiedPresentLocalUris.size < 5_000) {
                                        verifiedPresentLocalUris[uriStr] = now
                                    }
                                }
                            }
                        }
                    }.awaitAll()
                }
                kotlinx.coroutines.yield()
            }
        }

        val finalSnapshot = missing.toSet()
        if (_missingLocalItemIds.value != finalSnapshot) {
            _missingLocalItemIds.value = finalSnapshot
        }
        persistMissingLocalItemIds(finalSnapshot)
        lastMissingVerifyCompletedAtMs = System.currentTimeMillis()
    }

    private data class MediaStoreMatchTarget(
        val volumeHint: String?,
        val mediaId: Long
    )

    private class PresentMediaStoreKeys(
        val foundInExternal: Set<Long>,
        val foundByVolume: Map<String, Set<Long>>
    ) {
        fun matches(target: MediaStoreMatchTarget): Boolean {
            val hint = target.volumeHint?.lowercase()
            if (hint.isNullOrBlank() || hint == "external" || hint == "picker" || hint == "picker_get_content") {
                if (target.mediaId in foundInExternal) return true
                return foundByVolume.values.any { target.mediaId in it }
            }
            val volSet = foundByVolume[hint]
            if (volSet != null) {
                return target.mediaId in volSet || (hint == "external_primary" && target.mediaId in foundInExternal)
            }
            return target.mediaId in foundInExternal
        }

        companion object {
            val EMPTY = PresentMediaStoreKeys(emptySet(), emptyMap())
        }
    }

    private fun buildNameSizeKey(displayName: String, sizeBytes: Long): String? {
        if (displayName.isBlank() || sizeBytes <= 0L) return null
        return "${displayName.trim().lowercase()}_$sizeBytes"
    }

    private fun isStandardMediaStoreNonPickerUri(uriStr: String): Boolean {
        if (!uriStr.startsWith("content://", ignoreCase = true)) return false
        val parsed = runCatching { Uri.parse(uriStr) }.getOrNull() ?: return false
        val authority = parsed.authority?.lowercase() ?: return false
        if (authority != MediaStore.AUTHORITY) return false
        val firstSeg = parsed.pathSegments.firstOrNull()?.lowercase()
        return firstSeg != "picker" && firstSeg != "picker_get_content"
    }

    private fun extractMediaStoreMatchTarget(uriStr: String): MediaStoreMatchTarget? {
        val parsed = runCatching { Uri.parse(uriStr) }.getOrNull() ?: return null
        if (!parsed.scheme.equals("content", ignoreCase = true)) return null
        val authority = parsed.authority?.lowercase() ?: return null
        if (authority == MediaStore.AUTHORITY) {
            val mediaId = parsed.lastPathSegment?.toLongOrNull()?.takeIf { it > 0L } ?: return null
            val firstSegment = parsed.pathSegments.firstOrNull()?.lowercase()
            return MediaStoreMatchTarget(volumeHint = firstSegment, mediaId = mediaId)
        }
        if (authority == "com.android.providers.media.documents") {
            val docId = runCatching { android.provider.DocumentsContract.getDocumentId(parsed) }.getOrNull()
                ?: parsed.lastPathSegment
                ?: return null
            val mediaId = docId.substringAfter(':', "").toLongOrNull()?.takeIf { it > 0L } ?: return null
            return MediaStoreMatchTarget(volumeHint = null, mediaId = mediaId)
        }
        return null
    }

    private fun resolveAllQueryableMediaStoreVolumes(extraVolumeHints: Collection<String>): List<String> {
        val volumes = LinkedHashSet<String>()
        volumes.add("external")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching { MediaStore.getExternalVolumeNames(appContext) }
                .getOrDefault(emptySet())
                .forEach { vol ->
                    val clean = vol.trim().lowercase()
                    if (clean.isNotBlank() && clean != "external" && clean != MediaStore.VOLUME_EXTERNAL_PRIMARY.lowercase()) {
                        volumes.add(clean)
                    }
                }
        }
        for (hint in extraVolumeHints) {
            val clean = hint.trim().lowercase()
            if (clean.isNotBlank() &&
                clean != "external" &&
                clean != "picker" &&
                clean != "picker_get_content"
            ) {
                volumes.add(clean)
            }
        }
        return volumes.toList()
    }

    private fun buildMediaStoreCollectionsForVolume(volumeName: String): List<Uri> {
        val uris = ArrayList<Uri>(5)
        uris.add(MediaStore.Files.getContentUri(volumeName))
        uris.add(MediaStore.Images.Media.getContentUri(volumeName))
        uris.add(MediaStore.Video.Media.getContentUri(volumeName))
        uris.add(MediaStore.Audio.Media.getContentUri(volumeName))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            uris.add(MediaStore.Downloads.getContentUri(volumeName))
        }
        return uris
    }

    private fun queryPresentMediaStoreKeysBatch(items: List<BackupItemEntity>): PresentMediaStoreKeys {
        val allIds = LinkedHashSet<Long>()
        val explicitVolumeHints = LinkedHashSet<String>()
        for (item in items) {
            extractMediaStoreMatchTarget(item.sourceUri)?.let { target ->
                allIds.add(target.mediaId)
                target.volumeHint?.let { explicitVolumeHints.add(it) }
            }
        }
        if (allIds.isEmpty()) return PresentMediaStoreKeys.EMPTY

        val foundInExternal = HashSet<Long>(allIds.size)
        val foundByVolume = HashMap<String, HashSet<Long>>()
        val contentResolver = appContext.contentResolver
        val projection = arrayOf(MediaStore.MediaColumns._ID)
        val volumes = resolveAllQueryableMediaStoreVolumes(explicitVolumeHints)

        for (vol in volumes) {
            val collections = buildMediaStoreCollectionsForVolume(vol)
            val volSet = if (vol == "external") null else foundByVolume.getOrPut(vol) { HashSet() }
            val remainingIdsForVolume = allIds.toMutableList()
            remainingIdsForVolume.chunked(350).forEach { chunk ->
                val unresolvedInChunk = chunk.toMutableSet()
                for (collectionUri in collections) {
                    if (unresolvedInChunk.isEmpty()) break
                    val activeChunk = unresolvedInChunk.toList()
                    val placeholders = activeChunk.joinToString(",") { "?" }
                    val selection = "${MediaStore.MediaColumns._ID} IN ($placeholders)"
                    val args = Array(activeChunk.size) { idx -> activeChunk[idx].toString() }
                    runCatching {
                        contentResolver.query(collectionUri, projection, selection, args, null)?.use { cursor ->
                            val idCol = cursor.getColumnIndex(MediaStore.MediaColumns._ID)
                            if (idCol >= 0) {
                                while (cursor.moveToNext()) {
                                    val id = cursor.getLong(idCol)
                                    if (id > 0L) {
                                        unresolvedInChunk.remove(id)
                                        if (vol == "external") {
                                            foundInExternal.add(id)
                                        } else {
                                            volSet?.add(id)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        return PresentMediaStoreKeys(foundInExternal = foundInExternal, foundByVolume = foundByVolume)
    }

    private fun queryPresentMediaStoreNameSizeBatch(items: List<BackupItemEntity>): Set<String> =
        queryPresentMediaStoreNameSizePairs(items.map { it.displayName to it.sizeBytes })

    // Nama beda, bukan overload: List<Pair<...>> dan List<BackupItemEntity>
    // terhapus jadi List yang sama di JVM (platform declaration clash).
    private fun queryPresentMediaStoreNameSizePairs(
        nameSizePairs: List<Pair<String, Long>>
    ): Set<String> {
        val wantedKeys = HashSet<String>(nameSizePairs.size)
        val distinctNames = LinkedHashSet<String>()
        for ((displayName, sizeBytes) in nameSizePairs) {
            val key = buildNameSizeKey(displayName, sizeBytes) ?: continue
            wantedKeys.add(key)
            distinctNames.add(displayName.trim())
        }
        if (distinctNames.isEmpty()) return emptySet()

        val foundKeys = HashSet<String>(wantedKeys.size)
        val contentResolver = appContext.contentResolver
        val projection = arrayOf(
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.SIZE
        )
        val volumes = resolveAllQueryableMediaStoreVolumes(emptyList())

        for (vol in volumes) {
            if (foundKeys.size >= wantedKeys.size) break
            val collections = buildMediaStoreCollectionsForVolume(vol)
            for (nameChunk in distinctNames.toList().chunked(120)) {
                if (foundKeys.size >= wantedKeys.size) break
                val placeholders = nameChunk.joinToString(",") { "?" }
                val selection = "${MediaStore.MediaColumns.DISPLAY_NAME} IN ($placeholders)"
                val args = nameChunk.toTypedArray()
                for (collectionUri in collections) {
                    if (foundKeys.size >= wantedKeys.size) break
                    runCatching {
                        contentResolver.query(collectionUri, projection, selection, args, null)?.use { cursor ->
                            val nameCol = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                            val sizeCol = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
                            if (nameCol >= 0 && sizeCol >= 0) {
                                while (cursor.moveToNext()) {
                                    val name = cursor.getString(nameCol) ?: continue
                                    val size = cursor.getLong(sizeCol)
                                    val key = buildNameSizeKey(name, size)
                                    if (key != null && key in wantedKeys) {
                                        foundKeys.add(key)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        return foundKeys
    }

    /**
     * Bukti salinan Downloads: nama+ukuran HANYA di
     * Download/TelegramAutoBackup. File kembaran nama+ukuran di folder lain
     * (mis. WhatsApp) bukan bukti salinan unduhan masih ada.
     */
    private fun queryRestoredDownloadsNameSizePairs(
        nameSizePairs: List<Pair<String, Long>>
    ): Set<String> {
        val wantedKeys = HashSet<String>(nameSizePairs.size)
        val distinctNames = LinkedHashSet<String>()
        for ((displayName, sizeBytes) in nameSizePairs) {
            val key = buildNameSizeKey(displayName, sizeBytes) ?: continue
            wantedKeys.add(key)
            distinctNames.add(displayName.trim())
        }
        if (distinctNames.isEmpty()) return emptySet()
        val foundKeys = HashSet<String>(wantedKeys.size)
        val contentResolver = appContext.contentResolver
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val collection = MediaStore.Downloads.getContentUri(
                MediaStore.VOLUME_EXTERNAL_PRIMARY
            )
            val projection = arrayOf(
                MediaStore.MediaColumns.DISPLAY_NAME,
                MediaStore.MediaColumns.SIZE
            )
            for (nameChunk in distinctNames.toList().chunked(120)) {
                if (foundKeys.size >= wantedKeys.size) break
                val placeholders = nameChunk.joinToString(",") { "?" }
                val selection = "${MediaStore.MediaColumns.DISPLAY_NAME} IN ($placeholders) AND " +
                    "${MediaStore.MediaColumns.RELATIVE_PATH} IN (?, ?)"
                val args = (nameChunk + listOf(
                    "Download/TelegramAutoBackup/",
                    "Download/TelegramAutoBackup"
                )).toTypedArray()
                runCatching {
                    contentResolver.query(collection, projection, selection, args, null)?.use { cursor ->
                        val nameCol = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                        val sizeCol = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
                        if (nameCol >= 0 && sizeCol >= 0) {
                            while (cursor.moveToNext()) {
                                val key = buildNameSizeKey(
                                    cursor.getString(nameCol).orEmpty(),
                                    cursor.getLong(sizeCol)
                                )
                                if (key != null && key in wantedKeys) foundKeys.add(key)
                            }
                        }
                    }
                }
            }
            return foundKeys
        }
        // Android lama: tabel Files dengan path Downloads/TelegramAutoBackup.
        val collection = MediaStore.Files.getContentUri("external")
        val projection = arrayOf(
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATA
        )
        for (nameChunk in distinctNames.toList().chunked(120)) {
            if (foundKeys.size >= wantedKeys.size) break
            val placeholders = nameChunk.joinToString(",") { "?" }
            val selection = "${MediaStore.MediaColumns.DISPLAY_NAME} IN ($placeholders)"
            runCatching {
                contentResolver.query(
                    collection, projection, selection, nameChunk.toTypedArray(), null
                )?.use { cursor ->
                    val nameCol = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                    val sizeCol = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
                    val dataCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATA)
                    if (nameCol >= 0 && sizeCol >= 0 && dataCol >= 0) {
                        while (cursor.moveToNext()) {
                            val path = cursor.getString(dataCol).orEmpty()
                            if (!path.contains("/Download/TelegramAutoBackup/")) continue
                            val key = buildNameSizeKey(
                                cursor.getString(nameCol).orEmpty(),
                                cursor.getLong(sizeCol)
                            )
                            if (key != null && key in wantedKeys) foundKeys.add(key)
                        }
                    }
                }
            }
        }
        return foundKeys
    }

    /**
     * Refresh targeted Koleksi beta.7: query item terbaru saja, gabung dan
     * terbitkan segera (screenshot baru langsung muncul), lalu scan penuh
     * ter-throttle 60 detik untuk penghapusan/status Hanya Cloud.
     */
    fun refreshKoleksiTargeted() {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val now = System.currentTimeMillis()
            if (now - lastTargetedGalleryRefreshAtMs < 800L &&
                _deviceMediaCandidates.value.isNotEmpty()
            ) {
                return@launch
            }
            lastTargetedGalleryRefreshAtMs = now
            val recent = runCatching {
                locator.mediaScanner.queryRecentCollectionCandidates(limitPerCategory = 75)
            }.getOrDefault(emptyList())
            if (recent.isNotEmpty()) {
                val recentUris = recent.map { it.uri.toString() }.toHashSet()
                val merged = recent + _deviceMediaCandidates.value.filter {
                    it.uri.toString() !in recentUris
                }
                if (merged != _deviceMediaCandidates.value) {
                    _deviceMediaCandidates.value = merged
                }
            }
            val sinceFullMs = System.currentTimeMillis() - lastGalleryRefreshAtMs
            if (_deviceMediaCandidates.value.isEmpty() || sinceFullMs >= 10 * 60_000L) {
                galleryDirty.set(false)
                refreshDeviceGalleryItems(force = false)
            } else if (galleryDirty.get()) {
                // Scan penuh tertunda sampai throttle lewat, dirty tetap tercatat.
                kotlinx.coroutines.delay(10 * 60_000L - sinceFullMs)
                if (galleryDirty.getAndSet(false)) {
                    refreshDeviceGalleryItems(force = false)
                }
            }
        }
    }

    /**
     * Beta.15 pengaman ANR: resume pertama hanya refresh targeted
     * (item terbaru, ringan) agar frame pertama tampil dulu; scan
     * galeri penuh menyusul setelah jeda, bukan dipaksa bersamaan
     * dengan startup engine dan compose pertama.
     */
    fun refreshGalleryOnFirstResumeDeferred() {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val recent = runCatching {
                locator.mediaScanner.queryRecentCollectionCandidates(limitPerCategory = 75)
            }.getOrDefault(emptyList())
            if (recent.isNotEmpty()) {
                val recentUris = recent.map { it.uri.toString() }.toHashSet()
                val merged = recent + _deviceMediaCandidates.value.filter {
                    it.uri.toString() !in recentUris
                }
                if (merged != _deviceMediaCandidates.value) {
                    _deviceMediaCandidates.value = merged
                }
            }
            kotlinx.coroutines.delay(FIRST_RESUME_FULL_SCAN_DELAY_MS)
            refreshDeviceGalleryItems(force = false)
        }
    }

    fun refreshDeviceGalleryItems(force: Boolean = false) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val now = System.currentTimeMillis()
            // Beta.11: buka app tidak scan galeri penuh berulang;
            // kandidat lama + refresh targeted cukup, full scan 10 menit.
            if (!force && _deviceMediaCandidates.value.isNotEmpty() && (now - lastGalleryRefreshAtMs) < 10 * 60_000L) {
                return@launch
            }
            if (!force && galleryScanMutex.isLocked) return@launch
            galleryScanMutex.withLock {
                refreshDeviceGalleryInternal(force = force, skipMissingRecheck = false)
            }
        }
    }

    private suspend fun refreshDeviceGalleryInternal(
        force: Boolean,
        skipMissingRecheck: Boolean
    ) {
        val innerNow = System.currentTimeMillis()
        if (!force && _deviceMediaCandidates.value.isNotEmpty() && (innerNow - lastGalleryRefreshAtMs) < 10 * 60_000L) {
            return
        }
        lastGalleryScanStartedAtMs = innerNow
        locator.orchestrator.deduplicateQueueItemsIfNeeded()
        val scanned = runCatching {
            locator.mediaScanner.requestManualCollectionScan(
                limitPerCategory = 600,
                source = com.example.backup.ScanTriggerSource.MANUAL
            )
        }.onFailure { err ->
            val safeReason = SecureTokenStore.redactSecrets(err.message ?: "Gagal memindai galeri perangkat")
            locator.logger.log(
                level = "WARN",
                category = "BACKUP",
                title = "Gagal Memuat Galeri Perangkat",
                message = "Diagnostik pemindaian: $safeReason"
            )
        }.getOrDefault(emptyList())

        lastGalleryRefreshAtMs = System.currentTimeMillis()

        // Segera terbitkan hasil pemindaian perangkat ke Koleksi sebelum sinkronisasi DB berjalan
        if (_deviceMediaCandidates.value != scanned) {
            _deviceMediaCandidates.value = scanned
        }

        // Sinkronkan timestamp asli (dateAddedMillis) dari perangkat ke database Room
        // agar ketika file dihapus dari perangkat, item tersebut TIDAK melompat ke urutan paling atas di Koleksi.
        // Sekaligus bersihkan entri belum-tercadangkan (NOT_BACKED_UP) yang file fisiknya sudah dihapus dari perangkat.
        runCatching {
            val dbSnapshot = locator.dao.getAllItemsSnapshot()
            val scannedByUri = scanned.associateBy { it.uri.toString() }
            val scannedByNameSize = scanned.associateBy { "${it.displayName.lowercase()}_${it.sizeBytes}" }
            val timestampUpdates = ArrayList<Pair<String, Long>>()
            val staleIdsToDelete = ArrayList<String>()
            val restoredFromLocalIds = HashSet<String>()
            val restoredPresentIds = restoredPresentItemIds(dbSnapshot)
            val nowMs = System.currentTimeMillis()
            for (dbItem in dbSnapshot) {
                val matchedCandidate = scannedByUri[dbItem.sourceUri]
                    ?: scannedByNameSize["${dbItem.displayName.lowercase()}_${dbItem.sizeBytes}"]
                if (dbItem.id in restoredPresentIds) {
                    verifiedMissingLocalUris.remove(dbItem.sourceUri)
                    restoredFromLocalIds.add(dbItem.id)
                }
                if (matchedCandidate != null) {
                    verifiedMissingLocalUris.remove(dbItem.sourceUri)
                    if (verifiedPresentLocalUris.size < 5_000) {
                        verifiedPresentLocalUris[dbItem.sourceUri] = nowMs
                    }
                    restoredFromLocalIds.add(dbItem.id)
                    if (matchedCandidate.dateAddedMillis > 0L) {
                        if (dbItem.createdAt <= 0L || (dbItem.createdAt - matchedCandidate.dateAddedMillis) > 5_000L) {
                            timestampUpdates.add(dbItem.id to matchedCandidate.dateAddedMillis)
                        }
                    }
                } else if (
                    dbItem.status == com.example.data.db.JobStatus.NOT_BACKED_UP.name &&
                    dbItem.backedUpAt == null &&
                    dbItem.uploadedParts == 0 &&
                    (dbItem.sourceUri.startsWith("deleted_local://") || dbItem.sourceUri.isBlank())
                ) {
                    staleIdsToDelete.add(dbItem.id)
                }
            }
            if (timestampUpdates.isNotEmpty()) {
                locator.dao.syncOriginalCreatedAtBatch(timestampUpdates)
            }
            if (staleIdsToDelete.isNotEmpty()) {
                staleIdsToDelete.chunked(200).forEach { chunk ->
                    locator.dao.deleteItemsByIds(chunk)
                }
            }
            if (skipMissingRecheck && (nowMs - lastMissingVerifyCompletedAtMs) < 10_000L) {
                if (restoredFromLocalIds.isNotEmpty()) {
                    localSyncMutex.withLock {
                        val currentMissing = _missingLocalItemIds.value
                        val updatedMissing = currentMissing - restoredFromLocalIds
                        if (updatedMissing != currentMissing) {
                            _missingLocalItemIds.value = updatedMissing
                            persistMissingLocalItemIds(updatedMissing)
                        }
                    }
                }
            } else {
                val deletedLocalOnly = locator.preferences.getSnapshot().deletedLocalOnlyUris
                localSyncMutex.withLock {
                    updateMissingLocalItemIdsInternal(
                        dbItems = dbSnapshot,
                        scanned = scanned,
                        deletedLocalOnlyUris = deletedLocalOnly,
                        bypassPresentCache = force
                    )
                }
            }

            val settingsSnapshot = locator.preferences.getSnapshot()
            if (settingsSnapshot.autoBackupEnabled && scanned.isNotEmpty()) {
                val primaryCheckpoint = locator.preferences.getMediaStoreCheckpoint("external_primary")
                val recentCutoffMs = when {
                    settingsSnapshot.lastReconciliationAt > 0L ->
                        (settingsSnapshot.lastReconciliationAt - 5 * 60_000L).coerceAtLeast(0L)
                    primaryCheckpoint.lastDateAddedSec > 0L ->
                        (primaryCheckpoint.lastDateAddedSec * 1000L - 60_000L).coerceAtLeast(0L)
                    else -> (nowMs - 60 * 60_000L).coerceAtLeast(0L)
                }
                val activeOrCompletedUris = HashSet<String>(dbSnapshot.size)
                val activeOrCompletedNameSizes = HashSet<String>(dbSnapshot.size)
                for (item in dbSnapshot) {
                    if (item.status != com.example.data.db.JobStatus.NOT_BACKED_UP.name &&
                        item.status != com.example.data.db.JobStatus.DISCOVERED.name
                    ) {
                        if (item.sourceUri.isNotBlank()) activeOrCompletedUris.add(item.sourceUri)
                        if (item.sizeBytes > 0L && item.displayName.isNotBlank()) {
                            activeOrCompletedNameSizes.add("${item.displayName.lowercase()}_${item.sizeBytes}")
                        }
                    }
                }
                val newCandidatesToAutoBackup = scanned.filter { candidate ->
                    val uriStr = candidate.uri.toString()
                    if (uriStr.isBlank() || candidate.sizeBytes <= 0L) return@filter false
                    if (uriStr in settingsSnapshot.deletedHiddenUris ||
                        uriStr in settingsSnapshot.deletedLocalOnlyUris
                    ) {
                        return@filter false
                    }
                    val alreadyKnown = uriStr in activeOrCompletedUris ||
                        (candidate.displayName.isNotBlank() &&
                            "${candidate.displayName.lowercase()}_${candidate.sizeBytes}" in activeOrCompletedNameSizes)
                    if (alreadyKnown) return@filter false

                    val catAllowed = if (candidate.isFromSafFolder) {
                        true
                    } else {
                        when (com.example.backup.UniversalFileFormatResolver.resolve(candidate.displayName, candidate.mimeType).backupCategory) {
                            com.example.data.db.BackupCategory.PHOTO -> settingsSnapshot.backupPhotos
                            com.example.data.db.BackupCategory.VIDEO -> settingsSnapshot.backupVideos
                            com.example.data.db.BackupCategory.FILE,
                            com.example.data.db.BackupCategory.MUSIC -> settingsSnapshot.backupDocuments
                        }
                    }
                    if (!catAllowed) return@filter false

                    val mediaId = candidate.uri.lastPathSegment?.toLongOrNull() ?: -1L
                    candidate.isFromSafFolder ||
                        candidate.dateAddedMillis >= recentCutoffMs ||
                        (primaryCheckpoint.initialBaselineEstablished &&
                            primaryCheckpoint.lastMaxMediaId > 0L &&
                            mediaId > primaryCheckpoint.lastMaxMediaId)
                }
                if (newCandidatesToAutoBackup.isNotEmpty()) {
                    locator.mediaScanner.requestEnsureCandidatesProcessed(
                        candidates = newCandidatesToAutoBackup,
                        source = com.example.backup.ScanTriggerSource.RECOVERY
                    )
                } else if (locator.orchestrator.hasEligibleTransferWork(isManualTrigger = false)) {
                    locator.orchestrator.triggerQueueProcessing(isManualTrigger = false)
                }
            }
        }.onFailure { err ->
            val safeReason = SecureTokenStore.redactSecrets(err.message ?: "Gagal menyinkronkan metadata koleksi")
            locator.logger.log(
                level = "WARN",
                category = "BACKUP",
                title = "Gagal Sinkronisasi Metadata Koleksi",
                message = safeReason
            )
        }
    }

    /** Tutup snackbar [id] saja; pesan baru yang sudah menggantikannya utuh. */
    fun dismissSnackbar(id: Long? = null) {
        val current = _snackbarMessage.value ?: return
        if (id != null && current.id != id) return
        _snackbarMessage.value = null
        synchronized(hideUndoLock) {
            if (pendingHideUndo?.snackbarId == current.id) {
                pendingHideUndo = null
            }
        }
    }

    fun postMessage(msg: String) {
        // Pesan biasa menggantikan snackbar aksi: token Urungkan lama
        // tidak lagi bisa diketuk, jadi dibuang agar tidak basi.
        synchronized(hideUndoLock) { pendingHideUndo = null }
        _snackbarMessage.value = SnackbarUiState(
            id = snackbarIdSequence.incrementAndGet(),
            message = msg
        )
    }

    /** Snackbar beraksi Urungkan untuk batch sembunyi yang baru selesai. */
    private fun postHideUndoSnackbar(message: String, undoKeys: List<String>) {
        val id = snackbarIdSequence.incrementAndGet()
        synchronized(hideUndoLock) {
            pendingHideUndo = HideUndoToken(snackbarId = id, keys = undoKeys)
        }
        _snackbarMessage.value = SnackbarUiState(
            id = id,
            message = message,
            actionLabel = tr("Urungkan", "Undo")
        )
    }

    private fun readBotConfigForUi(isBackupBot: Boolean, allowBlockingIo: Boolean): VerifiedBotConfig? =
        readBotConfigForUi(if (isBackupBot) BotRole.BACKUP else BotRole.LOGGING, allowBlockingIo)

    private fun readBotConfigForUi(role: BotRole, allowBlockingIo: Boolean): VerifiedBotConfig? {
        if (!allowBlockingIo) {
            if (!locator.isTokenStoreInitialized || !locator.tokenStore.isVaultLoadedInMemory) {
                return null
            }
            return locator.tokenStore.getCachedBotConfigOrNull(role)
        }
        return locator.tokenStore.getBotConfig(role)
    }

    private fun createInitialBotForm(isBackupBot: Boolean, allowBlockingIo: Boolean = true): BotFormInputState =
        createInitialBotForm(if (isBackupBot) BotRole.BACKUP else BotRole.LOGGING, allowBlockingIo)

    private fun createInitialBotForm(role: BotRole, allowBlockingIo: Boolean = true): BotFormInputState {
        val cfg = readBotConfigForUi(role, allowBlockingIo)
        if (cfg == null) {
            return BotFormInputState(
                status = BotConfigStatus.BELUM_DIKONFIGURASI,
                statusFeedback = when (role) {
                    BotRole.BACKUP -> tr("Masukkan Bot API Token dan Telegram User ID / Chat ID tujuan backup.", "Enter the Bot API Token and the Telegram User ID / Chat ID of the backup destination.")
                    BotRole.LOGGING -> tr("Masukkan Logging Bot API Token dan Telegram Group ID tujuan log.", "Enter the Logging Bot API Token and the Telegram Group ID of the log destination.")
                    BotRole.NOTIFICATION -> tr("Masukkan Bot Notifikasi API Token dan Telegram Chat ID / Group ID tujuan notifikasi.", "Enter the Notification Bot API Token and the Telegram Chat ID / Group ID of the notification destination.")
                }
            )
        }
        return BotFormInputState(
            tokenInput = cfg.token,
            targetChatIdInput = if (cfg.verifiedChatId != 0L) cfg.verifiedChatId.toString() else "",
            status = cfg.resolvedStatus,
            statusFeedback = if (cfg.isReadyForDispatch) {
                tr("Terverifikasi: @${cfg.botUsername} → ${cfg.verifiedChatTitle} (ID: ${cfg.verifiedChatId})", "Verified: @${cfg.botUsername} → ${cfg.verifiedChatTitle} (ID: ${cfg.verifiedChatId})")
            } else {
                cfg.lastErrorMessage ?: tr("Tujuan belum diverifikasi.", "Destination not verified yet.")
            },
            errorFeedback = if (!cfg.lastCheckOk) cfg.lastErrorMessage else null,
            validatedBotUsername = cfg.botUsername.takeIf { it.isNotBlank() },
            ownerIdentityPaired = cfg.ownerIdentityPaired
        )
    }

    @Volatile
    private var lastLightweightSystemRefreshAtMs: Long = 0L

    @Volatile
    private var lastPreviewCacheRefreshAtMs: Long = 0L

    fun onNavigationTabSelected(route: String) {
        val now = System.currentTimeMillis()
        when (route) {
            "koleksi" -> {
                refreshDeviceGalleryItems(force = false)
            }
            "pengaturan" -> {
                if ((now - lastPreviewCacheRefreshAtMs) >= 10_000L) {
                    refreshPreviewCacheSize()
                }
                refreshSystemAndBotStateLightweight(minIntervalMs = 10_000L)
            }
            "beranda" -> {
                refreshSystemAndBotStateLightweight(minIntervalMs = 10_000L)
            }
            else -> Unit
        }
    }

    private fun refreshSystemAndBotStateLightweight(minIntervalMs: Long = 10_000L) {
        val now = System.currentTimeMillis()
        if ((now - lastLightweightSystemRefreshAtMs) < minIntervalMs) return
        lastLightweightSystemRefreshAtMs = now
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val hasSaf = runCatching { locator.dao.countEnabledMonitoredFolders() > 0 }.getOrDefault(false)
            val perms = evaluateDetailedMediaPermissions(hasSafFoldersOverride = hasSaf)
            _backupBotStatus.value = computeBotSummary(isBackupBot = true, allowBlockingIo = true)
            _loggingBotStatus.value = computeBotSummary(isBackupBot = false, allowBlockingIo = true)
            _notificationBotStatus.value = computeBotSummary(BotRole.NOTIFICATION, allowBlockingIo = true)
            _notificationListenerAccessGranted.value =
                com.example.notification.NotificationForwardingListener.isAccessGranted(appContext)
            _networkSnapshot.value = locator.networkPolicyManager.getActiveNetworkSnapshot()
            _mediaPermissionState.value = perms
            _hasMediaPermissions.value = computeMediaPermissionsGranted(perms, settingsState.value)
            _hasNotificationPermission.value = evaluateNotificationPermissionGranted()
            _isBatteryOptimized.value = checkIsBatteryOptimized()
        }
    }

    fun refreshSystemAndBotState(rescanGallery: Boolean = true) {
        lastLightweightSystemRefreshAtMs = System.currentTimeMillis()
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val hasSaf = runCatching { locator.dao.countEnabledMonitoredFolders() > 0 }.getOrDefault(false)
            val perms = evaluateDetailedMediaPermissions(hasSafFoldersOverride = hasSaf)
            _backupBotStatus.value = computeBotSummary(isBackupBot = true, allowBlockingIo = true)
            _loggingBotStatus.value = computeBotSummary(isBackupBot = false, allowBlockingIo = true)
            _notificationBotStatus.value = computeBotSummary(BotRole.NOTIFICATION, allowBlockingIo = true)
            _notificationListenerAccessGranted.value =
                com.example.notification.NotificationForwardingListener.isAccessGranted(appContext)
            _networkSnapshot.value = locator.networkPolicyManager.getActiveNetworkSnapshot()
            _mediaPermissionState.value = perms
            _hasMediaPermissions.value = computeMediaPermissionsGranted(perms, settingsState.value)
            _hasNotificationPermission.value = evaluateNotificationPermissionGranted()
            _isBatteryOptimized.value = checkIsBatteryOptimized()
        }
        refreshPreviewCacheSize()
        if (rescanGallery) {
            refreshDeviceGalleryItems()
        }
    }

    fun refreshPreviewCacheSize() {
        lastPreviewCacheRefreshAtMs = System.currentTimeMillis()
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            _previewCacheSizeBytes.value = locator.orchestrator.calculatePreviewCacheSizeBytes()
            _lyricsTranslationCacheSizeBytes.value =
                locator.orchestrator.calculateLyricsTranslationCacheSizeBytes()
            _coverCacheSizeBytes.value =
                locator.orchestrator.calculateCoverCacheSizeBytes()
        }
    }

    private fun computeBotSummary(isBackupBot: Boolean, allowBlockingIo: Boolean = true): BotConnectionSummary =
        computeBotSummary(if (isBackupBot) BotRole.BACKUP else BotRole.LOGGING, allowBlockingIo)

    private fun computeBotSummary(role: BotRole, allowBlockingIo: Boolean = true): BotConnectionSummary {
        val isBackupBot = role == BotRole.BACKUP
        val cfg = readBotConfigForUi(role, allowBlockingIo)

        if (cfg == null || cfg.token.isBlank() || cfg.verifiedChatId == 0L) {
            return BotConnectionSummary(
                config = cfg,
                status = BotConfigStatus.BELUM_DIKONFIGURASI,
                statusBadge = tr("BELUM DIKONFIGURASI", "NOT CONFIGURED"),
                isHealthy = false,
                ownerIdentityPaired = false,
                detailNote = when (role) {
                    BotRole.BACKUP -> tr("Token atau User ID / Chat ID tujuan backup belum dikonfigurasi.", "The token or User ID / Chat ID of the backup destination isn't configured yet.")
                    BotRole.LOGGING -> tr("Token atau Group ID tujuan log belum dikonfigurasi.", "The token or Group ID of the log destination isn't configured yet.")
                    BotRole.NOTIFICATION -> tr("Token atau Chat ID / Group ID tujuan notifikasi belum dikonfigurasi.", "The token or Chat ID / Group ID of the notification destination isn't configured yet.")
                }
            )
        }

        val resolved = cfg.resolvedStatus
        val identitySuffix = when (role) {
            BotRole.BACKUP ->
                if (cfg.ownerIdentityPaired) tr(" • Identitas Pemilik Tervalidasi (Pairing)", " • Owner Identity Validated (Pairing)") else tr(" • Tujuan Terjangkau (Tanpa Klaim Kepemilikan)", " • Destination Reachable (No Ownership Claim)")
            BotRole.LOGGING -> tr(" • Grup Log Terverifikasi", " • Log Group Verified")
            BotRole.NOTIFICATION -> tr(" • Tujuan Notifikasi Terverifikasi", " • Notification Destination Verified")
        }

        return when (resolved) {
            BotConfigStatus.BERHASIL -> BotConnectionSummary(
                config = cfg,
                status = BotConfigStatus.BERHASIL,
                statusBadge = tr("BERHASIL", "CONNECTED"),
                isHealthy = true,
                ownerIdentityPaired = cfg.ownerIdentityPaired,
                detailNote = "@${cfg.botUsername} → ${cfg.verifiedChatTitle} (ID: ${cfg.verifiedChatId})$identitySuffix"
            )
            BotConfigStatus.BELUM_DIVERIFIKASI -> BotConnectionSummary(
                config = cfg,
                status = BotConfigStatus.BELUM_DIVERIFIKASI,
                statusBadge = tr("BELUM DIVERIFIKASI", "NOT VERIFIED"),
                isHealthy = false,
                ownerIdentityPaired = false,
                detailNote = cfg.lastErrorMessage ?: tr("Tujuan ID ${cfg.verifiedChatId} berubah dan wajib diverifikasi ulang sebelum pengiriman.", "Destination ID ${cfg.verifiedChatId} changed and must be re-verified before sending.")
            )
            BotConfigStatus.GAGAL -> BotConnectionSummary(
                config = cfg,
                status = BotConfigStatus.GAGAL,
                statusBadge = tr("GAGAL", "FAILED"),
                isHealthy = false,
                ownerIdentityPaired = false,
                detailNote = cfg.lastErrorMessage ?: tr("Verifikasi atau pengiriman terakhir ke ID ${cfg.verifiedChatId} gagal.", "The last verification or send to ID ${cfg.verifiedChatId} failed.")
            )
            BotConfigStatus.BELUM_DIKONFIGURASI -> BotConnectionSummary(
                config = cfg,
                status = BotConfigStatus.BELUM_DIKONFIGURASI,
                statusBadge = tr("BELUM DIKONFIGURASI", "NOT CONFIGURED"),
                isHealthy = false,
                ownerIdentityPaired = false,
                detailNote = tr("Belum dikonfigurasi lengkap.", "Not fully configured yet.")
            )
        }
    }

    // Inline Settings Bot Configuration Handlers
    fun onBackupBotTokenChange(newToken: String) {
        backupBotFormTouchedByUser = true
        val current = _backupBotForm.value
        if (newToken.trim() == current.tokenInput.trim()) {
            if (newToken != current.tokenInput) {
                _backupBotForm.value = current.copy(tokenInput = newToken)
            }
            return
        }
        val nextStatus = if (newToken.isBlank() || current.targetChatIdInput.isBlank()) {
            BotConfigStatus.BELUM_DIKONFIGURASI
        } else {
            BotConfigStatus.BELUM_DIVERIFIKASI
        }
        _backupBotForm.value = current.copy(
            tokenInput = newToken,
            status = nextStatus,
            errorFeedback = null,
            ownerIdentityPaired = false,
            statusFeedback = tr("Perubahan belum diverifikasi. Ketuk 'Verifikasi Tujuan' untuk mengaktifkan pengiriman.", "Changes not verified yet. Tap 'Verify Destination' to enable sending.")
        )
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val parsedId = locator.pairingManager.parseTargetIdOrNull(current.targetChatIdInput)
            locator.tokenStore.markTargetChangedRequiresVerification(
                isBackupBot = true,
                newToken = newToken,
                newTargetChatId = parsedId
            )
            refreshSystemAndBotState(rescanGallery = false)
        }
    }

    fun onBackupBotTargetIdChange(newTargetId: String) {
        backupBotFormTouchedByUser = true
        val current = _backupBotForm.value
        if (newTargetId.trim() == current.targetChatIdInput.trim()) {
            if (newTargetId != current.targetChatIdInput) {
                _backupBotForm.value = current.copy(targetChatIdInput = newTargetId)
            }
            return
        }
        val nextStatus = if (current.tokenInput.isBlank() || newTargetId.isBlank()) {
            BotConfigStatus.BELUM_DIKONFIGURASI
        } else {
            BotConfigStatus.BELUM_DIVERIFIKASI
        }
        _backupBotForm.value = current.copy(
            targetChatIdInput = newTargetId,
            status = nextStatus,
            errorFeedback = null,
            ownerIdentityPaired = false,
            statusFeedback = tr("ID tujuan diubah. Ketuk 'Verifikasi Tujuan' untuk memvalidasi ulang sebelum pengiriman berikutnya.", "Destination ID changed. Tap 'Verify Destination' to re-validate before the next send.")
        )
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val parsedId = locator.pairingManager.parseTargetIdOrNull(newTargetId)
            locator.tokenStore.markTargetChangedRequiresVerification(
                isBackupBot = true,
                newToken = current.tokenInput,
                newTargetChatId = parsedId
            )
            refreshSystemAndBotState(rescanGallery = false)
        }
    }

    fun onLoggingBotTokenChange(newToken: String) {
        loggingBotFormTouchedByUser = true
        val current = _loggingBotForm.value
        if (newToken.trim() == current.tokenInput.trim()) {
            if (newToken != current.tokenInput) {
                _loggingBotForm.value = current.copy(tokenInput = newToken)
            }
            return
        }
        val nextStatus = if (newToken.isBlank() || current.targetChatIdInput.isBlank()) {
            BotConfigStatus.BELUM_DIKONFIGURASI
        } else {
            BotConfigStatus.BELUM_DIVERIFIKASI
        }
        _loggingBotForm.value = current.copy(
            tokenInput = newToken,
            status = nextStatus,
            errorFeedback = null,
            statusFeedback = tr("Token diubah. Ketuk 'Kirim Log Tes' untuk memverifikasi grup tujuan.", "Token changed. Tap 'Send Test Log' to verify the destination group.")
        )
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val parsedId = locator.pairingManager.parseTargetIdOrNull(current.targetChatIdInput)
            locator.tokenStore.markTargetChangedRequiresVerification(
                isBackupBot = false,
                newToken = newToken,
                newTargetChatId = parsedId
            )
            refreshSystemAndBotState(rescanGallery = false)
        }
    }

    fun onLoggingBotTargetGroupIdChange(newGroupId: String) {
        loggingBotFormTouchedByUser = true
        val current = _loggingBotForm.value
        if (newGroupId.trim() == current.targetChatIdInput.trim()) {
            if (newGroupId != current.targetChatIdInput) {
                _loggingBotForm.value = current.copy(targetChatIdInput = newGroupId)
            }
            return
        }
        val nextStatus = if (current.tokenInput.isBlank() || newGroupId.isBlank()) {
            BotConfigStatus.BELUM_DIKONFIGURASI
        } else {
            BotConfigStatus.BELUM_DIVERIFIKASI
        }
        _loggingBotForm.value = current.copy(
            targetChatIdInput = newGroupId,
            status = nextStatus,
            errorFeedback = null,
            statusFeedback = tr("Group ID diubah. Ketuk 'Kirim Log Tes' untuk memvalidasi izin grup.", "Group ID changed. Tap 'Send Test Log' to validate group permissions.")
        )
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val parsedId = locator.pairingManager.parseTargetIdOrNull(newGroupId)
            locator.tokenStore.markTargetChangedRequiresVerification(
                isBackupBot = false,
                newToken = current.tokenInput,
                newTargetChatId = parsedId
            )
            refreshSystemAndBotState(rescanGallery = false)
        }
    }

    /**
     * Tombol "Tes Koneksi" pada Backup Bot maupun Logging Bot:
     * Menguji token ke `getMe` dan memastikan tidak konflik dengan bot satunya.
     * Jika ID tujuan masih kosong atau belum diverifikasi, status tetap BELUM DIKONFIGURASI / BELUM DIVERIFIKASI.
     */
    fun testBotConnectionOnly(isForBackupBot: Boolean) {
        val formFlow = if (isForBackupBot) _backupBotForm else _loggingBotForm
        val current = formFlow.value
        if (current.isBusy) return

        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            formFlow.value = current.copy(
                isBusy = true,
                errorFeedback = null,
                statusFeedback = tr("Menguji koneksi Bot API Token via getMe...", "Testing the Bot API Token connection via getMe...")
            )
            when (val res = locator.pairingManager.validateBotToken(current.tokenInput, isForBackupBot)) {
                is PairingStepResult.BotValidated -> {
                    val hasTarget = current.targetChatIdInput.isNotBlank()
                    val nextStatus = if (!hasTarget) {
                        BotConfigStatus.BELUM_DIKONFIGURASI
                    } else {
                        BotConfigStatus.BELUM_DIVERIFIKASI
                    }
                    val targetRequirementMsg = if (isForBackupBot) {
                        if (!hasTarget) {
                            tr("Token valid (@${res.identity.username}), namun kolom User ID / Chat ID tujuan masih kosong (BELUM DIKONFIGURASI).", "Token is valid (@${res.identity.username}), but the destination User ID / Chat ID field is still empty (NOT CONFIGURED).")
                        } else {
                            tr("Token valid (@${res.identity.username}). Sekarang ketuk 'Verifikasi Tujuan' untuk memvalidasi ID tujuan ${current.targetChatIdInput}.", "Token is valid (@${res.identity.username}). Now tap 'Verify Destination' to validate destination ID ${current.targetChatIdInput}.")
                        }
                    } else {
                        if (!hasTarget) {
                            tr("Token valid (@${res.identity.username}), namun kolom Telegram Group ID masih kosong (BELUM DIKONFIGURASI).", "Token is valid (@${res.identity.username}), but the Telegram Group ID field is still empty (NOT CONFIGURED).")
                        } else {
                            tr("Token valid (@${res.identity.username}). Sekarang ketuk 'Kirim Log Tes' untuk memverifikasi izin grup ${current.targetChatIdInput}.", "Token is valid (@${res.identity.username}). Now tap 'Send Test Log' to verify group ${current.targetChatIdInput} permissions.")
                        }
                    }
                    formFlow.value = formFlow.value.copy(
                        isBusy = false,
                        status = nextStatus,
                        validatedBotUsername = res.identity.username,
                        statusFeedback = targetRequirementMsg,
                        errorFeedback = null
                    )
                }
                is PairingStepResult.ValidationFailed -> {
                    formFlow.value = formFlow.value.copy(
                        isBusy = false,
                        status = res.status,
                        errorFeedback = res.reason,
                        statusFeedback = ""
                    )
                }
                else -> {
                    formFlow.value = formFlow.value.copy(isBusy = false)
                }
            }
            refreshSystemAndBotState()
        }
    }

    /**
     * Tombol "Verifikasi Tujuan" (Backup Bot) & "Kirim Log Tes" (Logging Bot):
     * Memverifikasi keterjangkauan ID tujuan, izin grup (getChatMember), dan mengirim pesan verifikasi/log tes.
     */
    fun verifyTargetAndSendTest(isForBackupBot: Boolean) {
        val formFlow = if (isForBackupBot) _backupBotForm else _loggingBotForm
        val current = formFlow.value
        if (current.isBusy) return

        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            formFlow.value = current.copy(
                isBusy = true,
                errorFeedback = null,
                statusFeedback = if (isForBackupBot) {
                    tr("Memverifikasi keterjangkauan tujuan & izin pengiriman dokumen...", "Verifying destination reachability & document-sending permission...")
                } else {
                    tr("Memeriksa keanggotaan grup & mengirim Log Tes ke Group ID...", "Checking group membership & sending a Test Log to the Group ID...")
                }
            )

            when (val res = locator.pairingManager.verifyConfiguredTarget(
                rawToken = current.tokenInput,
                rawTargetChatId = current.targetChatIdInput,
                isForBackupBot = isForBackupBot
            )) {
                is PairingStepResult.TargetVerifiedSuccess -> {
                    formFlow.value = formFlow.value.copy(
                        isBusy = false,
                        tokenInput = res.config.token,
                        targetChatIdInput = res.config.verifiedChatId.toString(),
                        status = BotConfigStatus.BERHASIL,
                        validatedBotUsername = res.config.botUsername,
                        ownerIdentityPaired = res.config.ownerIdentityPaired,
                        statusFeedback = res.statusNote,
                        errorFeedback = null
                    )
                    val roleLabel = if (isForBackupBot) "Tujuan Backup Bot" else "Grup Logging Bot"
                    locator.logger.log(
                        level = "SUCCESS",
                        category = "PAIRING",
                        title = "$roleLabel Terverifikasi (BERHASIL)",
                        message = "Bot @${res.config.botUsername} → Tujuan ID ${res.config.verifiedChatId} (${res.config.verifiedChatTitle})"
                    )
                    if (!isForBackupBot) {
                        // Segera dorong seluruh log tertunda ke grup yang baru diverifikasi
                        locator.logger.flushPendingLogsToTelegram()
                    } else {
                        // Pastikan Auto Backup langsung aktif saat Backup Bot diverifikasi
                        locator.preferences.setAutoBackupEnabled(true)
                        locator.startBackgroundAutoBackupEngine()
                        locator.mediaScanner.requestMediaScan(
                            source = com.example.backup.ScanTriggerSource.RECOVERY
                        )
                        locator.mediaScanner.requestFullReconciliation(
                            source = com.example.backup.ScanTriggerSource.RECOVERY,
                            sinceTimestampMillis = 0L,
                            includeAllUnbackedUp = true
                        )
                        locator.orchestrator.triggerQueueProcessing(isManualTrigger = false)
                        locator.logger.flushPendingLogsToTelegram()
                    }
                    refreshSystemAndBotState()
                    postMessage(if (isForBackupBot) tr("Tujuan Backup Bot berhasil diverifikasi!", "Backup Bot destination verified successfully!") else tr("Grup Logging Bot berhasil diverifikasi!", "Logging Bot group verified successfully!"))
                }
                is PairingStepResult.ValidationFailed -> {
                    formFlow.value = formFlow.value.copy(
                        isBusy = false,
                        status = res.status,
                        errorFeedback = res.reason,
                        statusFeedback = ""
                    )
                    refreshSystemAndBotState()
                    postMessage(res.reason)
                }
                else -> {
                    formFlow.value = formFlow.value.copy(isBusy = false)
                    refreshSystemAndBotState()
                }
            }
        }
    }

    fun evaluateDetailedMediaPermissions(hasSafFoldersOverride: Boolean? = null): MediaPermissionState {
        val hasSaf = hasSafFoldersOverride ?: monitoredFolders.value.isNotEmpty()
        return if (locator.isMediaScannerInitialized) {
            locator.mediaScanner.evaluateMediaPermissions(hasSafFolders = hasSaf)
        } else {
            com.example.backup.MediaDetectionAndScanner.evaluateMediaPermissionsForContext(
                context = appContext,
                hasSafFolders = hasSaf
            )
        }
    }

    /**
     * Memeriksa apakah izin media untuk kategori yang diaktifkan telah terpenuhi.
     * Membedakan izin foto, video, dan audio/dokumen (tidak menganggap izin foto berarti akses audio/seluruh file tersedia).
     */
    fun checkMediaPermissionsGranted(
        settings: BackupSettingsState = settingsState.value
    ): Boolean {
        val perms = evaluateDetailedMediaPermissions()
        return computeMediaPermissionsGranted(perms, settings)
    }

    private fun computeMediaPermissionsGranted(
        perms: MediaPermissionState,
        settings: BackupSettingsState
    ): Boolean {
        val photosOk = !settings.backupPhotos || perms.canReadPhotos
        val videosOk = !settings.backupVideos || perms.canReadVideos
        val audioOrDocsOk = !settings.backupDocuments || perms.canReadAudio || perms.hasSafFoldersConfigured
        if (!settings.backupPhotos && !settings.backupVideos && !settings.backupDocuments) {
            return perms.hasAnyMediaPermission
        }
        return photosOk && videosOk && audioOrDocsOk
    }

    private fun evaluateNotificationPermissionGranted(): Boolean {
        val nm = appContext.getSystemService(Application.NOTIFICATION_SERVICE) as? android.app.NotificationManager
        val systemEnabled = nm?.areNotificationsEnabled() ?: true
        if (!systemEnabled) return false
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU &&
            !android.os.Build.FINGERPRINT.equals("robolectric", ignoreCase = true)
        ) {
            return androidx.core.content.ContextCompat.checkSelfPermission(
                appContext,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        }
        return true
    }

    private fun checkIsBatteryOptimized(): Boolean {
        val pm = appContext.getSystemService(Application.POWER_SERVICE) as? PowerManager ?: return false
        return !pm.isIgnoringBatteryOptimizations(appContext.packageName)
    }

    // Collection Filters
    fun setCollectionTab(tab: CollectionTab) {
        if (tab != CollectionTab.FOLDER) {
            _openCollectionFolderId.value = null
        }
        if (tab == CollectionTab.FOLDER && _selectedCollectionTab.value != CollectionTab.FOLDER) {
            // Pencarian di daftar folder berarti mencari nama folder, bukan
            // file; jangan bawa kata kunci file dari tab sebelumnya.
            _searchQuery.value = ""
        }
        _selectedCollectionTab.value = tab
    }

    // --- v1.5.0-beta.1: Love + folder custom Koleksi ---

    fun toggleFavoriteItem(item: BackupItemEntity) {
        val key = com.example.data.db.collectionItemKey(item)
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                // Baca status dari database, bukan StateFlow yang mungkin
                // belum terisi/basi saat penampil baru dibuka.
                if (locator.dao.isCollectionFavorite(key)) {
                    locator.dao.deleteCollectionFavorite(key)
                } else {
                    locator.dao.insertCollectionFavorite(
                        com.example.data.db.CollectionFavoriteEntity(itemKey = key)
                    )
                }
            }.onFailure { err ->
                postMessage(tr("Gagal mengubah tanda Love: ${err.message}", "Failed to change the Love mark: ${err.message}"))
            }
        }
    }

    /**
     * Sembunyikan file dari Koleksi (menu titik tiga). Hanya di dalam
     * aplikasi: file tetap di galeri/chat Telegram dan auto-backup tetap
     * jalan dengan nama generik di notifikasi/log. Lagu yang sedang aktif
     * atau antre tidak boleh disembunyikan (engine tidak punya
     * remove-from-queue), pesannya jujur.
     */
    /**
     * ID + kunci koleksi lagu yang sedang diputar/antre (engine + seed
     * mini player yang masih dibangun). Kunci ikut dijaga karena entri
     * duplikat berkunci sama yang disembunyikan akan ikut menyembunyikan
     * lagu antre itu dari Koleksi.
     */
    private fun queuedMusicIdsAndKeys(): Pair<Set<String>, Set<String>> {
        val queuedItems = ArrayList<BackupItemEntity>()
        if (locator.isMusicEngineInitialized) {
            val engineState = locator.musicEngine.musicState.value
            queuedItems.addAll(engineState.queue)
            engineState.activeItem?.let { queuedItems.add(it) }
        }
        _pendingMusicSeed.value?.state?.let { pendingState ->
            queuedItems.addAll(pendingState.queue)
            pendingState.activeItem?.let { queuedItems.add(it) }
        }
        return queuedItems.mapTo(HashSet()) { it.id } to
            queuedItems.mapTo(HashSet()) { com.example.data.db.collectionItemKey(it) }
    }

    fun hideCollectionItem(item: BackupItemEntity) {
        // Tanpa gerbang audio: entri non-audio berkunci koleksi sama
        // dengan lagu diputar/antre pun akan ikut menyembunyikan lagu
        // itu, jadi sama-sama diblokir (seperti rencana sembunyi massal).
        val (queuedIds, queuedKeys) = queuedMusicIdsAndKeys()
        val inQueue = item.id in queuedIds ||
            com.example.data.db.collectionItemKey(item) in queuedKeys
        if (inQueue) {
            postMessage(
                tr(
                    "File ini sedang diputar atau antre, jadi belum bisa disembunyikan. Hentikan pemutaran dulu.",
                    "This file is playing or queued, so it can't be hidden yet. Stop playback first."
                )
            )
            return
        }
        val key = com.example.data.db.collectionItemKey(item)
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                locator.dao.insertCollectionHiddenItem(
                    com.example.data.db.CollectionHiddenItemEntity(itemKey = key)
                )
                // Cache pratinjau file asli dibersihkan khusus item ini
                // (termasuk baris duplikat berkunci sama).
                val matchingIds = allItems.value
                    .filter { com.example.data.db.collectionItemKey(it) == key }
                    .map { it.id } + item.id
                matchingIds.distinct().forEach { id ->
                    // Jangan hapus cache yang sedang dipakai Unduh Asli aktif.
                    if (locator.orchestrator.isCacheInUse(id)) return@forEach
                    runCatching {
                        File(appContext.cacheDir, "collection_preview/$id")
                            .deleteRecursively()
                    }
                }
            }.onSuccess {
                postMessage(
                    tr(
                        "File disembunyikan dari Koleksi. Buka lewat Pengaturan → File Tersembunyi. File tetap terlihat di galeri dan chat Telegram.",
                        "File hidden from the Collection. Open it via Settings → Hidden Files. It stays visible in the gallery and Telegram chat."
                    )
                )
            }.onFailure { err ->
                postMessage(tr("Gagal menyembunyikan file. Coba lagi.", "Failed to hide the file. Please try again."))
            }
        }
    }

    /**
     * Sembunyikan semua item terpilih sekaligus (tombol mata tertutup di
     * mode Pilih Banyak, menggantikan Pilih Semua global; pemilihan per
     * tanggal lewat lingkaran header tanggal).
     *
     * Semantik jujur:
     * - Pilihan di-snapshot saat tombol diketuk; pilihan baru yang dibuat
     *   selama proses berjalan tidak ikut disembunyikan dan tidak hilang.
     * - Item hanya-di-perangkat (sintetis, belum ada baris DB) ikut
     *   teresolusi lewat merge Koleksi yang sama.
     * - Lagu diputar/antre (id ATAU kunci koleksi sama) dilewati dan
     *   tetap terpilih; ID yang tidak teresolusi juga tetap terpilih.
     * - Hitungan pesan per kunci unik, bukan per baris duplikat.
     * - Hanya ID yang benar-benar tersembunyi yang dikeluarkan dari
     *   pilihan; mode Pilih Banyak tetap hidup bila masih ada sisa.
     * - Urungkan hanya menampilkan lagi kunci yang baru disisipkan
     *   batch ini; kunci yang sudah tersembunyi sebelumnya tetap
     *   tersembunyi.
     * Bukan enkripsi: file tetap di galeri/chat Telegram, auto-backup
     * jalan, nama generik di notifikasi/log (gerbang hidden yang sama).
     * Nama file tidak pernah masuk pesan/log jalur ini.
     */
    fun hideSelectedCollectionItems() {
        val snapshotIds = LinkedHashSet(_selectedCollectionItemIds.value)
        if (snapshotIds.isEmpty()) return
        if (!hideSelectedGuard.compareAndSet(false, true)) return
        _isHideSelectedInFlight.value = true
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val targets = resolveSelectedCollectionItems(
                    selectedIds = snapshotIds,
                    includeHidden = true
                ).distinctBy { it.id }
                val (queuedIds, queuedKeys) = queuedMusicIdsAndKeys()
                val plan = planHideSelected(snapshotIds, targets, queuedIds, queuedKeys)
                if (plan.toHide.isEmpty()) {
                    postMessage(hideSelectedNothingHiddenMessage(plan))
                    return@launch
                }
                // Baca kunci tersembunyi yang sudah ada SEBELUM menyisipkan,
                // agar token Urungkan hanya berisi kunci baru batch ini.
                val existingHiddenKeys = locator.dao.getAllCollectionHiddenItems()
                    .mapTo(HashSet()) { it.itemKey }
                val newlyInsertedKeys = newlyInsertedHiddenKeys(
                    plan.hiddenKeys,
                    existingHiddenKeys
                )
                locator.dao.insertCollectionHiddenItemsChunked(
                    plan.hiddenKeys.map { key ->
                        com.example.data.db.CollectionHiddenItemEntity(itemKey = key)
                    }
                )
                // Cache pratinjau dibersihkan khusus item berkunci sama,
                // kecuali yang sedang dipakai Unduh Asli aktif (lease).
                val hiddenKeySet = plan.hiddenKeys.toSet()
                val matchingIds = (
                    plan.toHide.map { it.id } +
                        allItems.value
                            .filter { com.example.data.db.collectionItemKey(it) in hiddenKeySet }
                            .map { it.id }
                    ).distinct()
                matchingIds.forEach { id ->
                    if (locator.orchestrator.isCacheInUse(id)) return@forEach
                    runCatching {
                        File(appContext.cacheDir, "collection_preview/$id")
                            .deleteRecursively()
                    }
                }
                closePreviewOrDetailIfHidden(
                    hiddenIds = plan.toHide.mapTo(HashSet()) { it.id },
                    hiddenKeys = hiddenKeySet
                )
                removeHiddenIdsFromSelection(plan.toHide.mapTo(HashSet()) { it.id })
                val message = hideSelectedDoneMessage(plan, newlyInsertedKeys.size)
                if (newlyInsertedKeys.isNotEmpty()) {
                    postHideUndoSnackbar(message, newlyInsertedKeys)
                } else {
                    postMessage(message)
                }
            } catch (err: kotlinx.coroutines.CancellationException) {
                throw err
            } catch (err: Exception) {
                // Tanpa detail exception: bisa memuat nama/path file.
                postMessage(
                    tr(
                        "Gagal menyembunyikan file terpilih. Pilihanmu tidak diubah, coba lagi.",
                        "Failed to hide the selected files. Your selection was left unchanged, please try again."
                    )
                )
            } finally {
                hideSelectedGuard.set(false)
                _isHideSelectedInFlight.value = false
            }
        }
    }

    /**
     * Urungkan batch sembunyi terakhir: hapus massal hanya kunci yang
     * baru disisipkan batch itu (token [snackbarId]), dipecah per
     * potongan aman SQLite. Token sekali pakai; ketuk dobel tidak
     * menghapus apa pun dua kali.
     */
    fun undoHideSelected(snackbarId: Long) {
        val token = synchronized(hideUndoLock) {
            val pending = pendingHideUndo
            if (pending == null || pending.snackbarId != snackbarId) {
                null
            } else {
                pendingHideUndo = null
                pending
            }
        } ?: return
        if (token.keys.isEmpty()) return
        if (!hideSelectedGuard.compareAndSet(false, true)) {
            // Batch lain sedang berjalan: tampilkan lagi snackbar
            // Urungkan (id baru), karena snackbar lama sudah tertutup
            // oleh ketukan aksi dan dismiss-nya akan membuang token
            // yang sekadar dikembalikan.
            postHideUndoSnackbar(
                tr(
                    "Proses lain sedang berjalan. Ketuk Urungkan untuk mencoba lagi.",
                    "Another process is running. Tap Undo to try again."
                ),
                token.keys
            )
            return
        }
        _isHideSelectedInFlight.value = true
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                locator.dao.deleteCollectionHiddenItemsChunked(token.keys)
                postMessage(
                    tr(
                        "${token.keys.size} file ditampilkan lagi di Koleksi.",
                        "${token.keys.size} files are shown in the Collection again."
                    )
                )
            } catch (err: kotlinx.coroutines.CancellationException) {
                throw err
            } catch (err: Exception) {
                // Penghapusan per potongan atomik; menawarkan Urungkan lagi
                // aman karena kunci yang sudah terhapus tinggal dilewati.
                postHideUndoSnackbar(
                    tr(
                        "Gagal menampilkan lagi file. Ketuk Urungkan untuk mencoba lagi.",
                        "Failed to show the files again. Tap Undo to try again."
                    ),
                    token.keys
                )
            } finally {
                hideSelectedGuard.set(false)
                _isHideSelectedInFlight.value = false
            }
        }
    }

    /** Pesan jujur saat tidak ada satu pun yang bisa disembunyikan. */
    private fun hideSelectedNothingHiddenMessage(plan: HideSelectedPlan): String {
        val skipped = plan.skippedKeys.size
        val unresolved = plan.unresolvedIds.size
        return when {
            skipped > 0 && unresolved > 0 -> tr(
                "Belum ada yang disembunyikan: $skipped lagu sedang diputar/antre dan $unresolved pilihan tidak ditemukan di Koleksi. Semuanya tetap terpilih.",
                "Nothing was hidden yet: $skipped songs are playing/queued and $unresolved selections weren't found in the Collection. Everything stays selected."
            )
            skipped > 0 -> tr(
                "Lagu terpilih sedang diputar atau antre, jadi belum bisa disembunyikan. Hentikan pemutaran dulu. Pilihan tetap dipertahankan.",
                "The selected songs are playing or queued, so they can't be hidden yet. Stop playback first. Your selection is kept."
            )
            else -> tr(
                "File terpilih tidak ditemukan di Koleksi, jadi belum ada yang disembunyikan. Pilihan tetap dipertahankan.",
                "The selected files weren't found in the Collection, so nothing was hidden. Your selection is kept."
            )
        }
    }

    /**
     * Pesan selesai sembunyi massal, hitungan per kunci unik yang
     * benar-benar baru disembunyikan batch ini; kunci yang sudah
     * tersembunyi sebelumnya dilaporkan terpisah, bukan dihitung lagi.
     */
    private fun hideSelectedDoneMessage(
        plan: HideSelectedPlan,
        newlyHiddenCount: Int
    ): String {
        val alreadyHiddenCount = plan.hiddenKeys.size - newlyHiddenCount
        val base = if (newlyHiddenCount > 0) {
            tr(
                "$newlyHiddenCount file disembunyikan dari Koleksi. Buka lewat Pengaturan → File Tersembunyi. File tetap terlihat di galeri dan chat Telegram.",
                "$newlyHiddenCount files hidden from the Collection. Open them via Settings → Hidden Files. They stay visible in the gallery and Telegram chat."
            )
        } else {
            tr(
                "File terpilih sudah ada di File Tersembunyi, jadi tidak ada yang baru disembunyikan.",
                "The selected files were already in Hidden Files, so nothing new was hidden."
            )
        }
        val notes = StringBuilder()
        if (newlyHiddenCount > 0 && alreadyHiddenCount > 0) {
            notes.append(
                tr(
                    " $alreadyHiddenCount file sudah tersembunyi sebelumnya dan tetap tersembunyi.",
                    " $alreadyHiddenCount files were already hidden and stay hidden."
                )
            )
        }
        if (plan.skippedKeys.isNotEmpty()) {
            notes.append(
                tr(
                    " ${plan.skippedKeys.size} lagu dilewati karena sedang diputar/antre dan tetap terpilih.",
                    " ${plan.skippedKeys.size} songs were skipped because they are playing/queued and stay selected."
                )
            )
        }
        if (plan.unresolvedIds.isNotEmpty()) {
            notes.append(
                tr(
                    " ${plan.unresolvedIds.size} pilihan tidak ditemukan di Koleksi dan tetap terpilih.",
                    " ${plan.unresolvedIds.size} selections weren't found in the Collection and stay selected."
                )
            )
        }
        return base + notes.toString()
    }

    /** Tutup pratinjau/rincian yang itemnya baru saja disembunyikan. */
    private fun closePreviewOrDetailIfHidden(
        hiddenIds: Set<String>,
        hiddenKeys: Set<String>
    ) {
        fun matches(item: BackupItemEntity?): Boolean =
            item != null && (
                item.id in hiddenIds ||
                    com.example.data.db.collectionItemKey(item) in hiddenKeys
                )
        if (matches(_selectedDetailItem.value)) {
            closeItemDetail()
        }
        val musicPreviewItem = if (locator.isMusicEngineInitialized) {
            locator.musicEngine.previewStateFlow.value?.item
        } else {
            null
        }
        if (matches(_nonAudioMediaPreview.value?.item) || matches(musicPreviewItem)) {
            closeInAppMediaPreview()
        }
    }

    /**
     * Keluarkan hanya ID yang tersembunyi dari pilihan saat ini; pilihan
     * baru selama proses, yang dilewati, dan yang tak teresolusi tetap.
     * Mode Pilih Banyak mati hanya bila pilihan benar-benar kosong.
     */
    private fun removeHiddenIdsFromSelection(hiddenIds: Set<String>) {
        val updated = selectionAfterHide(_selectedCollectionItemIds.value, hiddenIds)
        _selectedCollectionItemIds.value = updated
        if (updated.isEmpty()) {
            _isCollectionMultiSelectMode.value = false
        }
    }

    /** Tampilkan lagi file tersembunyi ke Koleksi. */
    fun unhideCollectionItem(item: BackupItemEntity) {
        val key = com.example.data.db.collectionItemKey(item)
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                locator.dao.deleteCollectionHiddenItem(key)
            }.onSuccess {
                postMessage(tr("File ditampilkan lagi di Koleksi.", "File is shown in the Collection again."))
            }.onFailure { err ->
                postMessage(tr("Gagal menampilkan file. Coba lagi.", "Failed to unhide the file. Please try again."))
            }
        }
    }

    fun openCollectionFolder(folderId: Long?) {
        // Kata kunci pencarian nama folder tidak boleh ikut menyaring isi
        // folder (atau daftar folder saat kembali), nanti folder tampak kosong.
        _searchQuery.value = ""
        _openCollectionFolderId.value = folderId
        if (folderId != null) {
            _selectedCollectionTab.value = CollectionTab.FOLDER
        }
    }

    fun createCollectionFolder(name: String) {
        val cleanName = name.trim()
        if (cleanName.isBlank()) return
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                locator.dao.insertCollectionFolder(
                    com.example.data.db.CollectionFolderEntity(name = cleanName)
                )
            }.onSuccess {
                postMessage(tr("Folder '$cleanName' dibuat.", "Folder '$cleanName' created."))
            }.onFailure { err ->
                postMessage(tr("Gagal membuat folder: ${err.message}", "Failed to create the folder: ${err.message}"))
            }
        }
    }

    fun renameCollectionFolder(folderId: Long, name: String) {
        val cleanName = name.trim()
        if (cleanName.isBlank()) return
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                locator.dao.renameCollectionFolder(folderId, cleanName)
            }.onFailure { err ->
                postMessage(tr("Gagal mengganti nama folder: ${err.message}", "Failed to rename the folder: ${err.message}"))
            }
        }
    }

    /** Menghapus folder saja; file di dalamnya tidak ikut terhapus. */
    fun deleteCollectionFolder(folderId: Long) {
        if (_openCollectionFolderId.value == folderId) {
            _openCollectionFolderId.value = null
        }
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                locator.dao.deleteCollectionFolder(folderId)
            }.onSuccess {
                postMessage(tr("Folder dihapus. File di dalamnya tetap aman.", "Folder deleted. The files inside it stay safe."))
            }.onFailure { err ->
                postMessage(tr("Gagal menghapus folder: ${err.message}", "Failed to delete the folder: ${err.message}"))
            }
        }
    }

    private fun selectedCollectionItems(
        selectedIds: Set<String>
    ): List<BackupItemEntity> {
        if (selectedIds.isEmpty()) return emptyList()
        return filteredCatalogItems.value.filter { it.id in selectedIds }
    }

    /**
     * File terpilih bisa berasal dari tab lain (pilihan tidak dibersihkan
     * saat ganti tab). Bila daftar tampil saat ini tidak memuat semuanya,
     * selesaikan dari gabungan seluruh Koleksi seperti jalur hapus massal.
     * Merge yang sama juga menghasilkan item hanya-di-perangkat
     * (sintetis, belum ada baris DB), jadi pilihan file yang belum
     * di-backup tetap teresolusi walau tab/pencarian sudah berganti.
     * [includeHidden] untuk sembunyi massal: pilihan basi yang kuncinya
     * sudah tersembunyi tetap teresolusi agar bisa dikeluarkan dari
     * pilihan dengan jujur (dan tidak ikut token Urungkan).
     */
    private suspend fun resolveSelectedCollectionItems(
        selectedIds: Set<String> = _selectedCollectionItemIds.value,
        includeHidden: Boolean = false
    ): List<BackupItemEntity> {
        if (selectedIds.isEmpty()) return emptyList()
        val visible = selectedCollectionItems(selectedIds)
        if (visible.mapTo(HashSet()) { it.id }.containsAll(selectedIds)) {
            return visible.distinctBy { it.id }
        }
        val dbItems = runCatching { locator.dao.getAllItemsSnapshot() }
            .getOrDefault(emptyList())
        val settings = runCatching { locator.preferences.getSnapshot() }
            .getOrDefault(settingsState.value)
        val hiddenKeys = if (includeHidden) {
            emptySet()
        } else {
            runCatching {
                locator.dao.getAllCollectionHiddenItems().mapTo(HashSet()) { it.itemKey }
            }.getOrDefault(emptySet())
        }
        val mergedAll = mergeFilterAndSortCollectionItems(
            dbItems = dbItems,
            deviceCandidates = _deviceMediaCandidates.value,
            tab = CollectionTab.ALL,
            query = "",
            sort = _sortOption.value,
            deletedHiddenUris = settings.deletedHiddenUris,
            deletedLocalOnlyUris = settings.deletedLocalOnlyUris,
            hiddenItemKeys = hiddenKeys
        )
        val byId = (visible + mergedAll).associateBy { it.id }
        return selectedIds.mapNotNull { byId[it] }
    }

    /** Masukkan file terpilih (Pilih Banyak) ke folder yang sudah ada. */
    fun addSelectedItemsToFolder(folderId: Long, folderName: String) {
        if (_selectedCollectionItemIds.value.isEmpty()) return
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val targets = resolveSelectedCollectionItems()
            if (targets.isEmpty()) {
                postMessage(tr("File terpilih tidak ditemukan di Koleksi.", "The selected files weren't found in the Collection."))
                return@launch
            }
            runCatching {
                locator.dao.insertCollectionFolderItems(
                    targets.map { item ->
                        com.example.data.db.CollectionFolderItemEntity(
                            folderId = folderId,
                            itemKey = com.example.data.db.collectionItemKey(item)
                        )
                    }
                )
            }.onSuccess {
                clearCollectionSelection()
                postMessage(tr("${targets.size} file dimasukkan ke folder '$folderName'.", "${targets.size} files added to folder '$folderName'."))
            }.onFailure { err ->
                postMessage(tr("Gagal memasukkan ke folder: ${err.message}", "Failed to add it to the folder: ${err.message}"))
            }
        }
    }

    /** Buat folder baru lalu langsung masukkan file terpilih ke dalamnya. */
    fun createFolderAndAddSelectedItems(name: String) {
        val cleanName = name.trim()
        if (cleanName.isBlank()) return
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val targets = resolveSelectedCollectionItems()
            runCatching {
                val folderId = locator.dao.insertCollectionFolder(
                    com.example.data.db.CollectionFolderEntity(name = cleanName)
                )
                if (targets.isNotEmpty()) {
                    locator.dao.insertCollectionFolderItems(
                        targets.map { item ->
                            com.example.data.db.CollectionFolderItemEntity(
                                folderId = folderId,
                                itemKey = com.example.data.db.collectionItemKey(item)
                            )
                        }
                    )
                }
                folderId
            }.onSuccess {
                clearCollectionSelection()
                postMessage(
                    if (targets.isEmpty()) {
                        tr("Folder '$cleanName' dibuat.", "Folder '$cleanName' created.")
                    } else {
                        tr("${targets.size} file dimasukkan ke folder '$cleanName'.", "${targets.size} files added to folder '$cleanName'.")
                    }
                )
            }.onFailure { err ->
                postMessage(tr("Gagal membuat folder: ${err.message}", "Failed to create the folder: ${err.message}"))
            }
        }
    }

    /** Masukkan satu file (dari menu item) ke folder yang sudah ada. */
    fun addItemToFolder(item: BackupItemEntity, folderId: Long, folderName: String) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                locator.dao.insertCollectionFolderItems(
                    listOf(
                        com.example.data.db.CollectionFolderItemEntity(
                            folderId = folderId,
                            itemKey = com.example.data.db.collectionItemKey(item)
                        )
                    )
                )
            }.onSuccess {
                postMessage(tr("File dimasukkan ke folder '$folderName'.", "File added to folder '$folderName'."))
            }.onFailure { err ->
                postMessage(tr("Gagal memasukkan ke folder: ${err.message}", "Failed to add it to the folder: ${err.message}"))
            }
        }
    }

    /** Buat folder baru lalu langsung masukkan satu file ke dalamnya. */
    fun createFolderAndAddItem(item: BackupItemEntity, name: String) {
        val cleanName = name.trim()
        if (cleanName.isBlank()) return
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val folderId = locator.dao.insertCollectionFolder(
                    com.example.data.db.CollectionFolderEntity(name = cleanName)
                )
                locator.dao.insertCollectionFolderItems(
                    listOf(
                        com.example.data.db.CollectionFolderItemEntity(
                            folderId = folderId,
                            itemKey = com.example.data.db.collectionItemKey(item)
                        )
                    )
                )
            }.onSuccess {
                postMessage(tr("File dimasukkan ke folder '$cleanName'.", "File added to folder '$cleanName'."))
            }.onFailure { err ->
                postMessage(tr("Gagal membuat folder: ${err.message}", "Failed to create the folder: ${err.message}"))
            }
        }
    }

    /** Keluarkan satu file dari folder yang sedang dibuka; file tetap ada. */
    fun removeItemFromOpenFolder(item: BackupItemEntity) {
        val folderId = _openCollectionFolderId.value ?: return
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                locator.dao.deleteCollectionFolderItem(
                    folderId,
                    com.example.data.db.collectionItemKey(item)
                )
            }.onSuccess {
                postMessage(tr("File dikeluarkan dari folder. File tetap aman.", "File removed from the folder. The file stays safe."))
            }.onFailure { err ->
                postMessage(tr("Gagal mengeluarkan dari folder: ${err.message}", "Failed to remove it from the folder: ${err.message}"))
            }
        }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setSortOption(option: SortOption) {
        _sortOption.value = option
    }

    fun openItemDetail(item: BackupItemEntity) {
        _selectedDetailItem.value = item
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val (resolvedItem, resolvedParts) = locator.orchestrator.getEffectiveItemAndPartsForDetail(item)
            _selectedDetailItem.value = resolvedItem
            _selectedDetailParts.value = resolvedParts
        }
    }

    fun closeItemDetail() {
        _selectedDetailItem.value = null
        _selectedDetailParts.value = emptyList()
    }

    /**
     * Aksi utama saat kartu di halaman Koleksi diketuk:
     * - Musik/Audio: langsung putar dan tampilkan mini player di bawah,
     *   tetap di halaman yang sama. Player penuh hanya dibuka dari mini
     *   player, atau dengan mengetuk lagu yang sedang aktif.
     * - Foto/Video: tampilkan langsung di dalam aplikasi.
     * - File lain: buka menggunakan aplikasi pihak ketiga yang mendukung.
     * Menu titik tiga "Putar Musik" memakai jalur yang sama persis.
     */
    fun onCollectionItemPrimaryClick(item: BackupItemEntity) {
        onItemPrimaryClick(item, fromHiddenVault = false)
    }

    /** Ketuk item di brankas: antrean musik hanya isi brankas. */
    fun onHiddenItemPrimaryClick(item: BackupItemEntity) {
        onItemPrimaryClick(item, fromHiddenVault = true)
    }

    private fun onItemPrimaryClick(item: BackupItemEntity, fromHiddenVault: Boolean) {
        val descriptor = com.example.backup.UniversalFileFormatResolver.resolve(
            rawFileName = item.displayName,
            reportedMimeType = item.mimeType
        )
        val isPhoto = item.category == "PHOTO" ||
            descriptor.formatFamily == com.example.backup.UniversalFormatFamily.PHOTO
        val isVideo = item.category == "VIDEO" ||
            descriptor.formatFamily == com.example.backup.UniversalFormatFamily.VIDEO
        val isAudio = item.category == "MUSIC" ||
            descriptor.backupCategory == com.example.data.db.BackupCategory.MUSIC ||
            descriptor.formatFamily == com.example.backup.UniversalFormatFamily.AUDIO

        when {
            isAudio -> playMusicFromCollection(item, fromHiddenVault)
            isPhoto || isVideo -> openInAppMediaPreview(item, isVideo = isVideo, isAudio = false)
            else -> openItemWithThirdPartyApp(item)
        }
    }

    private fun isAudioBackupItem(item: BackupItemEntity): Boolean {
        if (item.category == "MUSIC") return true
        val descriptor = com.example.backup.UniversalFileFormatResolver.resolve(
            rawFileName = item.displayName,
            reportedMimeType = item.mimeType
        )
        return descriptor.backupCategory == com.example.data.db.BackupCategory.MUSIC ||
            descriptor.formatFamily == com.example.backup.UniversalFormatFamily.AUDIO
    }

    /**
     * Memutar lagu dari Koleksi tanpa membuka player penuh. Mini player
     * tampil seketika dari seed (judul dari item, cover dari cache bersama
     * Koleksi/mini player), sedangkan pembangunan antrean dan persiapan
     * playback berjalan paralel di belakang layar. Mengetuk lagu yang
     * sedang aktif membuka player penuh sebagai jalan pintas.
     */
    private fun playMusicFromCollection(
        item: BackupItemEntity,
        fromHiddenVault: Boolean = false
    ) {
        val engineState = locator.musicEngine.musicState.value
        if (engineState.hasActiveSession && engineState.activeItem?.id == item.id) {
            reopenActiveMusicPlayer()
            return
        }
        synchronized(pendingMusicLock) {
            val pending = _pendingMusicSeed.value
            if (pending != null && pending.state.activeItem?.id == item.id) {
                // Lagu yang sama masih disiapkan: anggap sebagai permintaan
                // membuka player penuh begitu engine siap.
                _pendingMusicSeed.value = pending.copy(openFullPlayerWhenReady = true)
                return
            }
        }

        val previousNonAudioId = _nonAudioMediaPreview.value?.item?.id
        activePreviewJob?.cancel()
        activePreviewJob = null
        activeStreamObserverJob?.cancel()
        activeStreamObserverJob = null
        _nonAudioMediaPreview.value = null
        _isMusicPlayerDialogVisible.value = false
        if (previousNonAudioId != null && previousNonAudioId != item.id) {
            locator.orchestrator.cancelPreviewPreparation(previousNonAudioId)
        }

        if (!engineState.hasActiveSession && _pendingMusicSeed.value == null) {
            resetMusicLyricsUiState()
        }
        val cleanTitle = item.displayName.substringBeforeLast('.').ifBlank { item.displayName }
        val cachedMeta = synchronized(musicTitleCache) {
            musicTitleCache[item.id + "_" + item.sha256]
        }
        // Label antrean dihitung sejak seed dari daftar yang terlihat,
        // agar tidak muncul belakangan dan menggeser subtitel mini player.
        val visibleAudioSeed = (
            if (fromHiddenVault) hiddenCatalogItems.value else filteredCatalogItems.value
            ).filter(::isAudioBackupItem)
        val seedQueueIndex = visibleAudioSeed.indexOfFirst { it.id == item.id }
        val seedPreview = InAppMediaPreviewState(
            item = item,
            mediaUri = null,
            isVideo = false,
            isAudio = true,
            audioTitle = cachedMeta?.first ?: cleanTitle,
            audioArtist = cachedMeta?.second,
            coverFile = null,
            coverPalette = com.example.media.CoverColorExtractor.DefaultPalette,
            mimeType = item.mimeType,
            isLoading = false,
            isBuffering = true,
            bufferedFraction = 0f,
            requiredBufferSeconds = 5,
            isStreamedFromTelegram = true,
            errorMessage = null,
            loadedSnapshotFraction = 0f,
            snapshotVersion = 0,
            isCompleted = false
        )
        val token = synchronized(pendingMusicLock) {
            val nextToken = ++pendingMusicToken
            _pendingMusicSeed.value = PendingMusicSeed(
                token = nextToken,
                state = com.example.media.BackgroundMusicState(
                    activeItem = item,
                    previewState = seedPreview,
                    queue = if (seedQueueIndex >= 0) visibleAudioSeed else emptyList(),
                    currentIndex = seedQueueIndex,
                    autoAdvanceEnabled = engineState.autoAdvanceEnabled,
                    shuffleEnabled = engineState.shuffleEnabled,
                    isPlaying = true,
                    isPreparing = true,
                    isBuffering = true
                )
            )
            nextToken
        }

        activePreviewJob = viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val playlist = runCatching {
                val visibleAudio = (
                    if (fromHiddenVault) hiddenCatalogItems.value
                    else filteredCatalogItems.value
                    ).filter(::isAudioBackupItem)
                if (visibleAudio.any { it.id == item.id }) {
                    visibleAudio
                } else {
                    val dbItems = runCatching { locator.dao.getAllItemsSnapshot() }.getOrDefault(emptyList())
                    val settings = runCatching { locator.preferences.getSnapshot() }.getOrDefault(settingsState.value)
                    val hiddenKeys = runCatching {
                        locator.dao.getAllCollectionHiddenItems()
                            .mapTo(HashSet()) { it.itemKey }
                    }.getOrDefault(emptySet())
                    val allAudio = mergeFilterAndSortCollectionItems(
                        dbItems = dbItems,
                        deviceCandidates = _deviceMediaCandidates.value,
                        tab = CollectionTab.MUSIC,
                        query = "",
                        sort = _sortOption.value,
                        deletedHiddenUris = settings.deletedHiddenUris,
                        deletedLocalOnlyUris = settings.deletedLocalOnlyUris,
                        hiddenItemKeys = hiddenKeys,
                        hiddenOnly = fromHiddenVault
                    ).filter(::isAudioBackupItem)
                    when {
                        allAudio.any { it.id == item.id } -> allAudio
                        // Dari brankas antrean tidak boleh tercampur lagu
                        // Koleksi yang terlihat.
                        fromHiddenVault -> listOf(item)
                        else -> listOf(item) + allAudio.filterNot { it.id == item.id }
                    }
                }
            }.getOrDefault(listOf(item))

            // Kunci yang sama dengan stop/tap berikutnya: lagu lama tidak
            // boleh mulai bermain setelah pengguna membatalkan/mengganti.
            synchronized(pendingMusicLock) {
                if (!isActive || pendingMusicToken != token) return@launch
                val pending = _pendingMusicSeed.value
                if (pending?.token != token) return@launch
                locator.musicEngine.playTrack(item = item, queue = playlist)
                _pendingMusicSeed.value = null
                if (!pending.state.isPlaying) {
                    locator.musicEngine.pauseIfPlaying()
                }
                if (pending.openFullPlayerWhenReady) {
                    _isMusicPlayerDialogVisible.value = true
                }
            }
        }
    }

    /** Membatalkan seed mini player yang belum diambil alih engine. */
    private fun cancelPendingMusicSeed() {
        synchronized(pendingMusicLock) {
            pendingMusicToken++
            _pendingMusicSeed.value = null
        }
    }

    fun reopenActiveMusicPlayer() {
        synchronized(pendingMusicLock) {
            val pending = _pendingMusicSeed.value
            if (pending != null &&
                locator.musicEngine.musicState.value.activeItem?.id != pending.state.activeItem?.id
            ) {
                // Mini player masih seed: player penuh dibuka begitu engine
                // mengambil alih, tanpa membatalkan pembangunan antrean.
                _pendingMusicSeed.value = pending.copy(openFullPlayerWhenReady = true)
                return
            }
            if (pending != null) {
                _pendingMusicSeed.value = null
            }
        }
        if (locator.musicEngine.musicState.value.hasActiveSession) {
            activePreviewJob?.cancel()
            activePreviewJob = null
            activeStreamObserverJob?.cancel()
            activeStreamObserverJob = null
            _nonAudioMediaPreview.value = null
            _isMusicPlayerDialogVisible.value = true
        }
    }

    fun stopBackgroundMusicPlayback() {
        _isMusicPlayerDialogVisible.value = false
        resetMusicLyricsUiState()
        synchronized(pendingMusicLock) {
            pendingMusicToken++
            _pendingMusicSeed.value = null
            activePreviewJob?.cancel()
            activePreviewJob = null
            if (locator.isMusicEngineInitialized) {
                locator.musicEngine.stopPlayback()
            }
        }
    }

    fun toggleBackgroundMusicPlayPause() {
        synchronized(pendingMusicLock) {
            val pending = _pendingMusicSeed.value
            if (pending != null &&
                locator.musicEngine.musicState.value.activeItem?.id != pending.state.activeItem?.id
            ) {
                _pendingMusicSeed.value = pending.copy(
                    state = pending.state.copy(isPlaying = !pending.state.isPlaying)
                )
                return
            }
        }
        if (locator.isMusicEngineInitialized) {
            locator.musicEngine.togglePlayPause()
        }
    }

    fun skipToNextMusicTrack() {
        // Selama seed, antrean belum ada: jangan menggerakkan antrean lama.
        if (_pendingMusicSeed.value != null) return
        if (locator.isMusicEngineInitialized) {
            locator.musicEngine.skipToNext()
        }
    }

    fun skipToPreviousMusicTrack() {
        if (_pendingMusicSeed.value != null) return
        if (locator.isMusicEngineInitialized) {
            locator.musicEngine.skipToPrevious()
        }
    }

    fun toggleMusicAutoAdvance() {
        if (locator.isMusicEngineInitialized) {
            locator.musicEngine.cycleRepeatMode()
        }
    }

    fun setMusicRepeatMode(mode: com.example.media.MusicRepeatMode) {
        if (locator.isMusicEngineInitialized) {
            locator.musicEngine.setRepeatMode(mode)
        }
    }

    fun refreshMusicSourceOnline() {
        if (locator.isMusicEngineInitialized) {
            locator.musicEngine.refreshSourceOnlineState()
        }
    }

    fun setMusicSourceMode(mode: com.example.media.MusicSourceMode) {
        if (locator.isMusicEngineInitialized) {
            locator.musicEngine.setSourceMode(mode)
        }
    }

    fun playMusicQueueItem(item: com.example.data.db.BackupItemEntity) {
        if (_pendingMusicSeed.value != null) return
        if (locator.isMusicEngineInitialized) {
            val queue = locator.musicEngine.musicState.value.queue
            locator.musicEngine.playTrack(item = item, queue = queue.ifEmpty { listOf(item) })
        }
    }

    fun removeMusicQueueItem(
        item: com.example.data.db.BackupItemEntity
    ): com.example.media.RemovedQueueItem? =
        if (locator.isMusicEngineInitialized) {
            locator.musicEngine.removeQueueItem(item.id)
        } else null

    fun restoreMusicQueueItem(removed: com.example.media.RemovedQueueItem) {
        if (locator.isMusicEngineInitialized) {
            locator.musicEngine.restoreQueueItem(removed)
        }
    }

    fun reorderMusicQueue(displayIds: List<String>) {
        if (locator.isMusicEngineInitialized) {
            locator.musicEngine.reorderQueueByIds(displayIds)
        }
    }

    fun toggleMusicShuffle() {
        if (locator.isMusicEngineInitialized) {
            locator.musicEngine.toggleShuffle()
        }
    }

    fun getSharedMusicExoPlayer(): androidx.media3.exoplayer.ExoPlayer? =
        if (locator.isMusicEngineInitialized) locator.musicEngine.getOrCreateExoPlayer() else null

    fun openInAppMediaPreview(
        item: BackupItemEntity,
        isVideo: Boolean = item.category == "VIDEO",
        isAudio: Boolean = item.category == "MUSIC" ||
            com.example.backup.UniversalFileFormatResolver.resolve(item.displayName, item.mimeType).formatFamily ==
            com.example.backup.UniversalFormatFamily.AUDIO
    ) {
        if (isAudio) {
            // Musik tidak pernah membuka player penuh dari daftar:
            // cukup putar + mini player, sama seperti tap item Koleksi.
            playMusicFromCollection(item)
            return
        }

        // Foto/video mengambil alih layar: seed musik yang belum jadi
        // dibatalkan agar mini player tidak nyangkut di belakang viewer.
        cancelPendingMusicSeed()
        if (isVideo && locator.isMusicEngineInitialized) {
            locator.musicEngine.pauseIfPlaying()
        }
        _isMusicPlayerDialogVisible.value = false

        val previousItemId = _nonAudioMediaPreview.value?.item?.id
        activePreviewJob?.cancel()
        activeStreamObserverJob?.cancel()
        if (previousItemId != null && previousItemId != item.id) {
            locator.orchestrator.cancelPreviewPreparation(previousItemId)
        }
        locator.orchestrator.clearPreviewSeekTarget(item.id)
        activePreviewJob = viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val initialCover = runCatching { locator.orchestrator.getExistingPersistentCoverFile(item) }.getOrNull()
            val isLocalAvailable = runCatching { locator.orchestrator.isLocalSourceOrPreviewAvailable(item) }.getOrDefault(false)
            val requiredBufferSec = if (isVideo) 10 else 0

            // Untuk Vidio: JANGAN tampilkan layar progres unduhan pratinjau penuh (isLoading = false).
            // Langsung buka pemutar Vidio dengan indikator buffering di dalam player hingga minimal 10 dtk terunduh!
            val showBlockingLoader = !isVideo
            _nonAudioMediaPreview.value = InAppMediaPreviewState(
                item = item,
                mediaUri = null,
                isVideo = isVideo,
                isAudio = false,
                audioTitle = null,
                coverFile = initialCover,
                mimeType = item.mimeType,
                isLoading = showBlockingLoader,
                isBuffering = isVideo && !isLocalAvailable,
                bufferedBytes = if (isLocalAvailable) item.sizeBytes else 0L,
                bufferedFraction = if (isLocalAvailable) 1f else 0f,
                bufferedDurationSeconds = 0,
                requiredBufferSeconds = requiredBufferSec,
                isStreamedFromTelegram = !isLocalAvailable,
                errorMessage = null,
                loadedSnapshotFraction = if (isLocalAvailable) 1f else 0f,
                snapshotVersion = 0,
                isCompleted = isLocalAvailable
            )

            if (isVideo) {
                activeStreamObserverJob = viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                    var lastEmittedBucket = -1
                    var lastEmittedBuffering: Boolean? = null
                    var lastEmittedCompleted: Boolean? = null
                    var lastEmittedVersion = -1
                    locator.orchestrator.progressiveStreamMapFlow.collect { map ->
                        val prog = map[item.id] ?: return@collect
                        val cur = _nonAudioMediaPreview.value ?: return@collect
                        if (cur.item.id != item.id) return@collect

                        // Jika sudah terikat dengan URI tgstream://, PERTAHANKAN URI tersebut sampai dialog ditutup
                        // agar ExoPlayer memutar secara kontinyu tanpa reload / tersendat.
                        val currentIsTgStream = cur.mediaUri?.scheme == com.example.backup.ProgressiveTelegramDataSource.SCHEME_TG_STREAM
                        val resolvedUri = when {
                            currentIsTgStream -> cur.mediaUri
                            prog.streamUri != null && (cur.mediaUri == null || prog.isCompleted) -> prog.streamUri
                            else -> cur.mediaUri
                        }
                        val nextBuffered = prog.bufferedFraction.coerceIn(0f, 1f)
                        val nextBucket = (nextBuffered * 300f).toInt()
                        val uriChanged = resolvedUri != cur.mediaUri
                        val stateChanged = uriChanged ||
                            lastEmittedBuffering != prog.isBuffering ||
                            lastEmittedCompleted != prog.isCompleted ||
                            lastEmittedVersion != prog.snapshotVersion ||
                            nextBucket != lastEmittedBucket
                        if (!stateChanged) return@collect

                        lastEmittedBucket = nextBucket
                        lastEmittedBuffering = prog.isBuffering
                        lastEmittedCompleted = prog.isCompleted
                        lastEmittedVersion = prog.snapshotVersion

                        _nonAudioMediaPreview.value = cur.copy(
                            mediaUri = resolvedUri,
                            isLoading = false,
                            isBuffering = prog.isBuffering,
                            bufferedBytes = prog.bufferedBytes,
                            bufferedFraction = nextBuffered,
                            bufferedDurationSeconds = prog.bufferedDurationSeconds,
                            requiredBufferSeconds = prog.requiredBufferSeconds,
                            loadedSnapshotFraction = if (prog.isCompleted) 1f else prog.snapshotFraction.coerceIn(0f, 1f),
                            snapshotVersion = prog.snapshotVersion,
                            isCompleted = prog.isCompleted
                        )
                    }
                }
            }

            val res = locator.orchestrator.prepareItemForPreviewOrOpen(item, isUserInteractive = true)
            refreshPreviewCacheSize()
            if (!isActive) return@launch
            res.onSuccess { prepared ->
                if (!isActive) return@launch
                val cur = _nonAudioMediaPreview.value
                val keepExistingTgStream = cur?.mediaUri?.scheme == com.example.backup.ProgressiveTelegramDataSource.SCHEME_TG_STREAM
                _nonAudioMediaPreview.value = InAppMediaPreviewState(
                    item = item,
                    mediaUri = if (keepExistingTgStream) cur?.mediaUri else prepared.uri,
                    isVideo = isVideo,
                    isAudio = false,
                    audioTitle = null,
                    coverFile = initialCover ?: runCatching { locator.orchestrator.getExistingPersistentCoverFile(item) }.getOrNull(),
                    mimeType = prepared.mimeType,
                    isLoading = false,
                    isBuffering = false,
                    bufferedBytes = prepared.localCacheFile?.length() ?: item.sizeBytes,
                    bufferedFraction = 1f,
                    bufferedDurationSeconds = maxOf(cur?.bufferedDurationSeconds ?: 0, requiredBufferSec),
                    requiredBufferSeconds = requiredBufferSec,
                    isStreamedFromTelegram = prepared.isStreamedFromTelegram,
                    errorMessage = null,
                    loadedSnapshotFraction = 1f,
                    snapshotVersion = maxOf(cur?.snapshotVersion ?: 1, 1),
                    isCompleted = true
                )
            }.onFailure { err ->
                if (!isActive) return@launch
                _nonAudioMediaPreview.value = InAppMediaPreviewState(
                    item = item,
                    mediaUri = null,
                    isVideo = isVideo,
                    isAudio = false,
                    audioTitle = null,
                    coverFile = initialCover,
                    mimeType = item.mimeType,
                    isLoading = false,
                    isBuffering = false,
                    bufferedFraction = 0f,
                    errorMessage = err.message ?: tr("Gagal memuat pratinjau media.", "Failed to load the media preview."),
                    loadedSnapshotFraction = 0f,
                    snapshotVersion = 0,
                    isCompleted = false
                )
            }
        }
    }

    /**
     * Meminta pengunduhan prioritas pada menit/posisi yang diminta pengguna saat memutar video atau musik.
     */
    fun requestMediaPreviewSeek(targetFraction: Float) {
        val current = _nonAudioMediaPreview.value
        if (current != null) {
            val clamped = targetFraction.coerceIn(0f, 1f)
            if (current.isCompleted) return
            val alreadyBuffered = locator.orchestrator.isSeekTargetBufferedOnDisk(current.item.id, clamped)
            locator.orchestrator.requestPreviewSeekTarget(current.item.id, clamped)
            _nonAudioMediaPreview.value = current.copy(isBuffering = !alreadyBuffered)
        } else if (_isMusicPlayerDialogVisible.value && locator.isMusicEngineInitialized) {
            locator.musicEngine.requestSeekFraction(targetFraction)
        }
    }

    fun closeInAppMediaPreview() {
        val nonAudioItemId = _nonAudioMediaPreview.value?.item?.id
        // Seed musik yang masih membangun antrean bukan pratinjau yang
        // ditutup: biarkan mini player-nya tetap hidup.
        if (_pendingMusicSeed.value == null) {
            activePreviewJob?.cancel()
            activePreviewJob = null
        }
        activeStreamObserverJob?.cancel()
        activeStreamObserverJob = null
        if (nonAudioItemId != null) {
            locator.orchestrator.cancelPreviewPreparation(nonAudioItemId)
            locator.orchestrator.clearActiveTransfer(nonAudioItemId)
        }
        val protectedMusicId = _pendingMusicSeed.value?.state?.activeItem?.id
            ?: if (locator.isMusicEngineInitialized) locator.musicEngine.currentItemId() else null
        locator.orchestrator.cancelAllUserPreviewPreparationsExcept(protectedMusicId)
        BackupForegroundService.dismissCompletionNotification(appContext)
        _nonAudioMediaPreview.value = null
        // Saat dialog pemutar musik ditutup, JANGAN matikan musik: biarkan terus berjalan di background!
        _isMusicPlayerDialogVisible.value = false
    }

    /**
     * Membuka file koleksi (baik yang sudah di-backup maupun belum di-backup) menggunakan aplikasi pihak ketiga
     * yang mendukung di perangkat melalui FileProvider (FLAG_GRANT_READ_URI_PERMISSION).
     */
    fun openItemWithThirdPartyApp(item: BackupItemEntity) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            postMessage(tr("Menyiapkan '${item.displayName}' untuk dibuka...", "Preparing '${item.displayName}' to open..."))
            val res = locator.orchestrator.prepareItemForPreviewOrOpen(item)
            res.onSuccess { rawPrepared ->
                val prepared = locator.orchestrator.ensureShareablePreparedMedia(rawPrepared)
                val launched = runCatching {
                    val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(prepared.uri, prepared.mimeType)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    val pm = appContext.packageManager
                    if (viewIntent.resolveActivity(pm) != null) {
                        val chooser = Intent.createChooser(viewIntent, tr("Buka ${item.displayName} dengan", "Open ${item.displayName} with")).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        withContext(kotlinx.coroutines.Dispatchers.Main) {
                            appContext.startActivity(chooser)
                        }
                        true
                    } else {
                        val fallbackIntent = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(prepared.uri, "*/*")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        val chooser = Intent.createChooser(fallbackIntent, tr("Buka ${item.displayName} dengan", "Open ${item.displayName} with")).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        withContext(kotlinx.coroutines.Dispatchers.Main) {
                            appContext.startActivity(chooser)
                        }
                        true
                    }
                }.getOrDefault(false)

                if (!launched) {
                    postMessage(tr("Tidak ditemukan aplikasi pihak ketiga yang mendukung format '${prepared.mimeType}'.", "No third-party app found that supports the '${prepared.mimeType}' format."))
                    openItemDetail(item)
                }
            }.onFailure { err ->
                postMessage(tr("Gagal membuka file: ${err.message}", "Failed to open the file: ${err.message}"))
            }
        }
    }

    /**
     * Mencadangkan satu item dari halaman Koleksi yang berstatus Belum Backup (Awan Biru).
     */
    fun backupSingleCollectionItem(item: BackupItemEntity) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val existingInDb = locator.dao.getItemById(item.id)
            if (existingInDb != null) {
                locator.orchestrator.retryJob(existingInDb.id)
                postMessage(tr("'${item.displayName}' dimasukkan ke antrean backup.", "'${item.displayName}' added to the backup queue."))
                refreshSystemAndBotState()
                return@launch
            }
            val parsedUri = runCatching { Uri.parse(item.sourceUri) }.getOrNull()
            if (parsedUri != null) {
                enqueueSelectedUris(listOf(parsedUri))
            } else {
                postMessage(tr("URI sumber file tidak valid.", "The file source URI is invalid."))
            }
        }
    }

    /**
     * Membuka dialog konfirmasi penghapusan file pada halaman Koleksi.
     */
    fun requestDeleteCollectionItem(item: BackupItemEntity) {
        _itemPendingDelete.value = item
    }

    fun dismissDeleteCollectionItemDialog() {
        _itemPendingDelete.value = null
    }

    /**
     * Mengeksekusi penghapusan file (baik hapus permanen maupun hapus file lokal di HP saja dengan mempertahankan backup cloud).
     */
    fun confirmDeleteCollectionItem(
        mode: DeleteCollectionMode = DeleteCollectionMode.DELETE_FROM_COLLECTION_AND_DEVICE
    ) {
        val target = _itemPendingDelete.value ?: return
        _itemPendingDelete.value = null
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            // Persetujuan hapus sistem DULU; batal/gagal = tidak ada yang diubah.
            val consented = when (val outcome = requestMediaDeleteConsent(listOf(target), mode)) {
                is MediaDeleteConsentOutcome.Granted -> outcome.consentedUris
                MediaDeleteConsentOutcome.Cancelled -> {
                    postMessage(tr("Penghapusan dibatalkan, tidak ada yang diubah.", "Deletion cancelled, nothing was changed."))
                    return@launch
                }
                is MediaDeleteConsentOutcome.Failed -> {
                    postMessage(outcome.message)
                    return@launch
                }
            }
            if (mode == DeleteCollectionMode.DELETE_FROM_COLLECTION_AND_DEVICE) {
                if (_selectedDetailItem.value?.id == target.id) {
                    closeItemDetail()
                }
                if (_nonAudioMediaPreview.value?.item?.id == target.id) {
                    closeInAppMediaPreview()
                }
                if (locator.isMusicEngineInitialized) {
                    locator.musicEngine.handleItemDeleted(target.id)
                }
            }
            removeMatchingCandidatesImmediately(listOf(target))
            val res = locator.orchestrator.deleteCollectionItem(target, mode, consented)
            res.onSuccess { outcome ->
                if (outcome.deletedFromCollection) {
                    clearRestoreSessionAndMissing(listOf(target))
                } else if (mode == DeleteCollectionMode.DELETE_LOCAL_ONLY_KEEP_COVER &&
                    outcome.localFileDeleted
                ) {
                    markLocalMissingImmediately(listOf(target))
                }
                if (outcome.deletedFromCollection) {
                    runCatching {
                        locator.dao.deleteCollectionHiddenItem(
                            com.example.data.db.collectionItemKey(target)
                        )
                    }
                }
                if (!outcome.deletedFromCollection && _selectedDetailItem.value?.id == target.id) {
                    _selectedDetailItem.value = locator.dao.getItemById(target.id)
                }
                postMessage(outcome.summaryMessage)
            }.onFailure { err ->
                postMessage(tr("Gagal menghapus file: ${err.message}", "Failed to delete the file: ${err.message}"))
            }
            refreshDeviceGalleryItems(force = true)
            refreshSystemAndBotState()
        }
    }

    /**
     * Masuk ke mode pemilihan banyak file (Multi-Select) di halaman Koleksi mulai dari item yang ditekan lama.
     */
    fun enterCollectionMultiSelectWithItem(item: BackupItemEntity) {
        _isCollectionMultiSelectMode.value = true
        _selectedCollectionItemIds.value = _selectedCollectionItemIds.value + item.id
    }

    fun toggleCollectionItemSelection(item: BackupItemEntity) {
        val current = _selectedCollectionItemIds.value
        _selectedCollectionItemIds.value = if (item.id in current) {
            current - item.id
        } else {
            current + item.id
        }
    }

    /**
     * Lingkaran header tanggal: belum/sebagian terpilih -> lengkapi
     * tanggal ini; sudah penuh -> lepas tanggal ini saja. Pilihan
     * tanggal/tab lain tidak disentuh.
     */
    fun toggleCollectionDateSelection(itemIds: List<String>) {
        if (itemIds.isEmpty()) return
        _selectedCollectionItemIds.value = toggleDateSelectionIds(
            _selectedCollectionItemIds.value,
            itemIds
        )
    }

    fun clearCollectionSelection() {
        _isCollectionMultiSelectMode.value = false
        _selectedCollectionItemIds.value = emptySet()
    }

    fun requestBatchDeleteSelectedItems() {
        val selectedIds = _selectedCollectionItemIds.value
        if (selectedIds.isEmpty()) return
        val targetsFromCatalog = filteredCatalogItems.value.filter { it.id in selectedIds }
        if (targetsFromCatalog.isNotEmpty()) {
            _itemsPendingBatchDelete.value = targetsFromCatalog
            return
        }
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val targets = locator.dao.getAllItemsSnapshot().filter { it.id in selectedIds }
            if (targets.isEmpty()) {
                clearCollectionSelection()
                return@launch
            }
            _itemsPendingBatchDelete.value = targets
        }
    }

    fun dismissBatchDeleteDialog() {
        _itemsPendingBatchDelete.value = emptyList()
    }

    fun confirmBatchDeleteCollectionItems(
        mode: DeleteCollectionMode = DeleteCollectionMode.DELETE_FROM_COLLECTION_AND_DEVICE
    ) {
        val targets = _itemsPendingBatchDelete.value
        if (targets.isEmpty()) return
        _itemsPendingBatchDelete.value = emptyList()
        val targetIds = targets.mapTo(HashSet(targets.size)) { it.id }
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            // Satu dialog persetujuan sistem untuk seluruh batch; batal/gagal = utuh.
            val consented = when (val outcome = requestMediaDeleteConsent(targets, mode)) {
                is MediaDeleteConsentOutcome.Granted -> outcome.consentedUris
                MediaDeleteConsentOutcome.Cancelled -> {
                    postMessage(tr("Penghapusan dibatalkan, tidak ada yang diubah.", "Deletion cancelled, nothing was changed."))
                    return@launch
                }
                is MediaDeleteConsentOutcome.Failed -> {
                    postMessage(outcome.message)
                    return@launch
                }
            }
            clearCollectionSelection()
            if (mode == DeleteCollectionMode.DELETE_FROM_COLLECTION_AND_DEVICE) {
                if (_selectedDetailItem.value?.id in targetIds) {
                    closeItemDetail()
                }
                if (_nonAudioMediaPreview.value?.item?.id in targetIds) {
                    closeInAppMediaPreview()
                }
                if (locator.isMusicEngineInitialized) {
                    targetIds.forEach { deletedId ->
                        locator.musicEngine.handleItemDeleted(deletedId)
                    }
                }
            }
            if (mode == DeleteCollectionMode.DELETE_FROM_COLLECTION_AND_DEVICE) {
                removeMatchingCandidatesImmediately(targets)
            } else {
                removeMatchingCandidatesImmediately(
                    targets.filter {
                        it.collectionBadgeState == com.example.data.db.CollectionBackupBadgeState.SUDAH_BACKUP
                    }
                )
            }
            val res = locator.orchestrator.deleteMultipleCollectionItems(targets, mode, consented)
            res.onSuccess { outcome ->
                val affectedTargets = targets.filter { it.id in outcome.affectedIds }
                if (mode == DeleteCollectionMode.DELETE_FROM_COLLECTION_AND_DEVICE &&
                    outcome.deletedFromCollectionCount > 0
                ) {
                    clearRestoreSessionAndMissing(affectedTargets)
                } else if (mode == DeleteCollectionMode.DELETE_LOCAL_ONLY_KEEP_COVER &&
                    outcome.localOnlyDeletedCount > 0
                ) {
                    markLocalMissingImmediately(affectedTargets)
                }
                if (mode == DeleteCollectionMode.DELETE_FROM_COLLECTION_AND_DEVICE &&
                    outcome.deletedFromCollectionCount > 0
                ) {
                    targets.filter { it.id in outcome.affectedIds }.forEach { target ->
                        runCatching {
                            locator.dao.deleteCollectionHiddenItem(
                                com.example.data.db.collectionItemKey(target)
                            )
                        }
                    }
                }
                if (outcome.deletedFromCollectionCount == 0) {
                    val detailId = _selectedDetailItem.value?.id
                    if (detailId != null && detailId in targetIds) {
                        _selectedDetailItem.value = locator.dao.getItemById(detailId)
                    }
                }
                postMessage(outcome.summaryMessage)
            }.onFailure { err ->
                postMessage(tr("Gagal menghapus file terpilih: ${err.message}", "Failed to delete the selected files: ${err.message}"))
            }
            refreshDeviceGalleryItems(force = true)
            refreshSystemAndBotState()
        }
    }

    private fun removeMatchingCandidatesImmediately(targets: List<BackupItemEntity>): Set<String> {
        if (targets.isEmpty()) return emptySet()
        val targetUris = targets.mapNotNullTo(HashSet()) {
            it.sourceUri.takeIf { uri -> uri.isNotBlank() }
        }
        val targetNameSizeKeys = targets.mapNotNullTo(HashSet()) { item ->
            if (item.displayName.isNotBlank() && item.sizeBytes > 0L) {
                "${item.displayName.lowercase()}_${item.sizeBytes}"
            } else {
                null
            }
        }
        val current = _deviceMediaCandidates.value
        if (current.isEmpty()) return targetUris
        val matchedUris = LinkedHashSet<String>(targetUris)
        val kept = ArrayList<com.example.backup.MediaCandidateSummary>(current.size)
        for (candidate in current) {
            val uriStr = candidate.uri.toString()
            val nameSizeKey = if (candidate.displayName.isNotBlank() && candidate.sizeBytes > 0L) {
                "${candidate.displayName.lowercase()}_${candidate.sizeBytes}"
            } else {
                null
            }
            if (uriStr in targetUris || (nameSizeKey != null && nameSizeKey in targetNameSizeKeys)) {
                matchedUris.add(uriStr)
            } else {
                kept.add(candidate)
            }
        }
        if (kept.size != current.size) {
            _deviceMediaCandidates.value = kept
        }
        return matchedUris
    }

    fun getExistingCoverFile(item: BackupItemEntity): File? {
        return locator.orchestrator.getExistingPersistentCoverFile(item)
    }

    fun isLocalSourceOrPreviewAvailable(item: BackupItemEntity): Boolean {
        return locator.orchestrator.isLocalSourceOrPreviewAvailable(item)
    }

    fun isOriginalLocalFilePresent(item: BackupItemEntity): Boolean {
        return locator.orchestrator.isOriginalLocalFilePresent(item)
    }

    suspend fun ensureCollectionCoverAndPreview(item: BackupItemEntity): File? {
        return locator.orchestrator.ensureCollectionCoverAndPreview(item)
    }

    // File Backup Actions (diurutkan mulai dari file yang lebih lama terlebih dahulu)
    fun enqueueSelectedUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            var addedCount = 0
            // Urutkan file yang dipilih berdasarkan timestamp asli perangkat dari yang paling lama ke yang lebih baru
            val urisSortedOldestFirst = uris
                .mapIndexed { index, uri ->
                    val ts = locator.orchestrator.resolveSourceTimestampMillis(uri) ?: (System.currentTimeMillis() + index)
                    Triple(index, ts, uri)
                }
                .sortedWith(compareBy<Triple<Int, Long, Uri>> { it.second }.thenBy { it.first })

            for ((orderIdx, triple) in urisSortedOldestFirst.withIndex()) {
                val uri = triple.third
                val orderedCreatedAt = triple.second + orderIdx
                when (
                    val outcome = locator.orchestrator.inspectAndEnqueueUri(
                        uri = uri,
                        allowDuplicateOverride = false,
                        triggerQueueImmediately = false,
                        preferredCreatedAtMillis = orderedCreatedAt
                    )
                ) {
                    is EnqueueOutcome.Enqueued -> addedCount++
                    is EnqueueOutcome.DuplicateDetected -> {
                        _duplicateDialogState.value = DuplicateConfirmDialogState(
                            existingItem = outcome.existingItem,
                            candidateUri = outcome.candidateUri,
                            candidateName = outcome.candidateName,
                            candidateSize = outcome.candidateSize,
                            candidateSha256 = outcome.candidateSha256
                        )
                    }
                    is EnqueueOutcome.Rejected -> {
                        postMessage(outcome.reason)
                    }
                }
            }
            if (addedCount > 0) {
                val cfg = locator.tokenStore.getBackupBotConfig()
                if (cfg == null || !cfg.isReadyForDispatch) {
                    postMessage(tr("$addedCount file masuk antrean (urutan terlama lebih dulu). Verifikasikan Tujuan Backup Bot di Pengaturan untuk mulai mengunggah.", "$addedCount files queued (oldest first). Verify the Backup Bot destination in Settings to start uploading."))
                } else {
                    postMessage(tr("$addedCount file ditambahkan ke antrean backup (mulai dari file terlama).", "$addedCount files added to the backup queue (starting from the oldest file)."))
                    locator.orchestrator.triggerQueueProcessing(isManualTrigger = true)
                }
            }
            refreshSystemAndBotState()
        }
    }

    fun confirmDuplicateUploadAnyway() {
        val dup = _duplicateDialogState.value ?: return
        _duplicateDialogState.value = null
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val res = locator.orchestrator.inspectAndEnqueueUri(
                uri = dup.candidateUri,
                allowDuplicateOverride = true,
                triggerQueueImmediately = true
            )
            if (res is EnqueueOutcome.Enqueued) {
                postMessage(tr("Salinan '${dup.candidateName}' dimasukkan ke antrean backup.", "A copy of '${dup.candidateName}' was added to the backup queue."))
            }
        }
    }

    fun dismissDuplicateDialog() {
        _duplicateDialogState.value = null
    }

    fun triggerManualBackupNow() {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            refreshSystemAndBotState()
            val cfg = locator.tokenStore.getBackupBotConfig()
            if (cfg == null || cfg.token.isBlank() || cfg.verifiedChatId == 0L) {
                postMessage(tr("Backup Bot atau ID Tujuan belum dikonfigurasi (BELUM DIKONFIGURASI).", "The Backup Bot or Destination ID isn't configured yet (NOT CONFIGURED)."))
                return@launch
            }
            if (!cfg.isReadyForDispatch) {
                postMessage(tr("Tujuan Backup berstatus ${cfg.resolvedStatus.displayLabel}. Lakukan Verifikasi Tujuan terlebih dahulu.", "The Backup destination status is ${cfg.resolvedStatus.displayLabel}. Verify the destination first."))
                return@launch
            }
            if (locator.preferences.getSnapshot().autoBackupEnabled) {
                locator.mediaScanner.requestFullReconciliation(
                    source = com.example.backup.ScanTriggerSource.MANUAL,
                    sinceTimestampMillis = 0L,
                    includeAllUnbackedUp = true
                )
            }
            locator.orchestrator.triggerQueueProcessing(isManualTrigger = true)
            postMessage(tr("Memproses antrean backup ke tujuan ID ${cfg.verifiedChatId}...", "Processing the backup queue to destination ID ${cfg.verifiedChatId}..."))
        }
    }

    fun retryBackupJob(itemId: String) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            locator.orchestrator.retryJob(itemId)
            refreshSystemAndBotState()
        }
    }

    fun pauseBackupJob(itemId: String) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            locator.orchestrator.pauseSingleJob(itemId)
            refreshSystemAndBotState()
        }
    }

    fun resumeBackupJob(itemId: String) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            locator.orchestrator.resumePausedJob(itemId)
            refreshSystemAndBotState()
        }
    }

    fun cancelBackupJob(itemId: String) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            locator.orchestrator.cancelJob(itemId)
            refreshSystemAndBotState()
        }
    }

    fun clearTransferActivityHistory(onlyFailed: Boolean = false) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val activeIds = activeTransfersMap.value.keys
            val deadTerminalStatuses = listOf(
                com.example.data.db.JobStatus.FAILED.name,
                com.example.data.db.JobStatus.FAILED_PERMANENT.name,
                com.example.data.db.JobStatus.CANCELED.name
            )
            val deadIds = locator.dao.getItemIdsByStatusesWithoutBackup(deadTerminalStatuses)
                .filter { it !in activeIds }
            if (deadIds.isNotEmpty()) {
                deadIds.chunked(200).forEach { chunk ->
                    locator.dao.deletePartsForItemIds(chunk)
                    locator.dao.deleteItemsByIds(chunk)
                }
            }

            val dbItems = locator.dao.getAllItemsSnapshot()
            if (onlyFailed) {
                val settingsSnap = locator.preferences.getSnapshot()
                val remainingFailedKeys = filterItemsForTransferActivity(
                    items = dbItems,
                    activeTransferIds = activeIds,
                    clearedBeforeMillis = settingsSnap.activityHistoryClearedAtMillis,
                    dismissedItemKeys = settingsSnap.dismissedActivityItemKeys
                )
                    .filter {
                        it.id !in activeIds &&
                            it.id !in deadIds &&
                            it.status != com.example.data.db.JobStatus.FAILED_RETRYABLE.name &&
                            it.canonicalTransferStatus == TransferCanonicalStatus.FAILED
                    }
                    .map { "${it.id}@${it.updatedAt}" }
                if (remainingFailedKeys.isNotEmpty()) {
                    locator.preferences.dismissActivityItemKeys(remainingFailedKeys)
                }
                postMessage(tr("Daftar transfer gagal dibersihkan.", "Failed transfer list cleared."))
            } else {
                val maxTerminalTs = dbItems
                    .filter { isTerminalOrHistoryActivityItem(it) }
                    .maxOfOrNull { maxOf(it.updatedAt, it.backedUpAt ?: 0L) } ?: 0L
                locator.preferences.recordActivityHistoryCleared(
                    maxOf(System.currentTimeMillis(), maxTerminalTs)
                )
                postMessage(tr("Riwayat aktivitas transfer dibersihkan. Koleksi cloud tetap tersimpan aman.", "Transfer activity history cleared. Your cloud collection stays safely stored."))
            }
            refreshSystemAndBotState()
        }
    }

    fun dismissActivityItem(item: BackupItemEntity) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            if (activeTransfersMap.value.containsKey(item.id)) {
                postMessage(tr("Transfer '${item.displayName}' masih berjalan.", "Transfer '${item.displayName}' is still running."))
                return@launch
            }
            // Item yang masih dihitung antrean tidak boleh disembunyikan
            // dari Aktivitas; itu menciptakan antrean hantu yang terhitung
            // di Beranda/badge/status pemantauan tanpa bisa diaksi.
            // Batalkan atau ulangi itemnya dari Aktivitas.
            if (item.isQueuedBackupWork) {
                postMessage(tr("Item '${item.displayName}' masih dalam antrean.", "Item '${item.displayName}' is still in the queue."))
                return@launch
            }
            if (item.status == com.example.data.db.JobStatus.FAILED_RETRYABLE.name) {
                postMessage(tr("Item '${item.displayName}' masih bisa diulang.", "Item '${item.displayName}' can still be retried."))
                return@launch
            }
            val isDeadWithoutBackup = item.backedUpAt == null && item.status in setOf(
                com.example.data.db.JobStatus.FAILED.name,
                com.example.data.db.JobStatus.FAILED_PERMANENT.name,
                com.example.data.db.JobStatus.CANCELED.name
            )
            if (isDeadWithoutBackup) {
                locator.dao.deletePartsForItem(item.id)
                locator.dao.deleteItemById(item.id)
            } else {
                locator.preferences.dismissActivityItemKeys(listOf("${item.id}@${item.updatedAt}"))
            }
            postMessage(tr("Item '${item.displayName}' dihapus dari daftar aktivitas.", "Item '${item.displayName}' removed from the activity list."))
            refreshSystemAndBotState()
        }
    }

    /**
     * Unduh Asli dengan guard tap sinkron: state Queued terpasang sebelum
     * coroutine apa pun jalan, tap berulang untuk file yang sama (termasuk
     * alias) diabaikan tanpa pesan dobel. [forceNewCopy] hanya dari aksi
     * eksplisit "Unduh Lagi" di menu/rincian.
     */
    fun restoreItem(item: BackupItemEntity, forceNewCopy: Boolean = false) {
        val key = restoreDedupeKey(item.sha256, item.sizeBytes, item.displayName, item.id)
        synchronized(_restoreUiStates) {
            val current = _restoreUiStates.value[key]
            if (current is RestoreSessionState.Queued) {
                if (forceNewCopy) {
                    postMessage(tr(
                        "Unduhan file ini sedang berjalan; salinan baru bisa dibuat setelah selesai.",
                        "This file is already downloading; a new copy can be made after it finishes."
                    ))
                }
                return
            }
            val activeRestore = activeTransfersMap.value.values.any {
                it.operationType == TransferOperationType.RESTORE &&
                    (it.itemId == item.id || it.requestedItemId == item.id)
            }
            if (activeRestore) return
            _restoreUiStates.value = _restoreUiStates.value + (key to RestoreSessionState.Queued)
        }
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            // Job milik scope orchestrator: keluar aplikasi tidak membatalkan
            // unduhan; ViewModel hanya mengamati hasilnya selama masih hidup.
            val res = runCatching {
                locator.orchestrator.startRestoreDownload(item, forceNewCopy).await()
            }.getOrElse { err -> Result.failure(err) }
            res.onSuccess { outcome ->
                // Label Lokal + Cloud seketika; jangan tunggu scan galeri.
                markLocalPresentImmediately(listOf(item))
                synchronized(_restoreUiStates) {
                    _restoreUiStates.value = _restoreUiStates.value +
                        (key to RestoreSessionState.Saved(outcome.path, System.currentTimeMillis()))
                }
                postMessage(
                    when (outcome) {
                        is RestoreOutcome.AlreadyDownloaded -> tr(
                            "File sudah ada di perangkat: ${outcome.path}",
                            "File is already on this device: ${outcome.path}"
                        )
                        is RestoreOutcome.FromCache -> tr(
                            "Disimpan dari cache pratinjau (tanpa unduh ulang), SHA-256 cocok: ${outcome.path}",
                            "Saved from preview cache (no re-download), SHA-256 matches: ${outcome.path}"
                        )
                        is RestoreOutcome.FromTelegram -> tr(
                            "Unduhan selesai & SHA-256 cocok! Disimpan di: ${outcome.path}",
                            "Download complete & SHA-256 matches! Saved to: ${outcome.path}"
                        )
                    }
                )
                if (_selectedDetailItem.value?.id == item.id) {
                    val (resolved, parts) = locator.orchestrator.getEffectiveItemAndPartsForDetail(item)
                    _selectedDetailItem.value = resolved
                    _selectedDetailParts.value = parts
                }
            }.onFailure { err ->
                if (err is kotlinx.coroutines.CancellationException) {
                    synchronized(_restoreUiStates) {
                        _restoreUiStates.value = _restoreUiStates.value - key
                    }
                } else {
                    synchronized(_restoreUiStates) {
                        _restoreUiStates.value = _restoreUiStates.value +
                            (key to RestoreSessionState.Failed(
                                err.message.orEmpty(), System.currentTimeMillis()
                            ))
                    }
                    postMessage(tr("Gagal mengunduh file: ${err.message}", "Failed to download the file: ${err.message}"))
                }
            }
            refreshSystemAndBotState()
        }
    }

    /** Aksi eksplisit "Unduh Lagi" (menu Koleksi/rincian): boleh salinan baru. */
    fun restoreItemAgain(item: BackupItemEntity) = restoreItem(item, forceNewCopy = true)

    // Old files scanning with user consent
    fun scanOldFilesForPreview() {
        if (_isScanningOldFiles.value) return
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            _isScanningOldFiles.value = true
            try {
                val preview = locator.mediaScanner.requestManualOldFilesPreview(
                    source = com.example.backup.ScanTriggerSource.MANUAL
                )
                _oldFilesPreview.value = preview
                if (preview.candidates.isEmpty()) {
                    postMessage(tr("Tidak ditemukan file lama baru yang belum tercadangkan.", "No new old files found that haven't been backed up yet."))
                }
            } finally {
                _isScanningOldFiles.value = false
            }
        }
    }

    fun dismissOldFilesPreview() {
        _oldFilesPreview.value = null
    }

    fun approveOldFilesBackup() {
        val preview = _oldFilesPreview.value ?: return
        _oldFilesPreview.value = null
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val count = locator.mediaScanner.enqueueApprovedOldFiles(preview.candidates)
            postMessage(tr("$count file lama berhasil dimasukkan ke antrean backup (mulai dari yang terlama).", "$count old files added to the backup queue (starting from the oldest)."))
        }
    }

    // SAF Monitored Folders

    /**
     * Ambil grant persisten folder SAF dan buktikan terdaftar di
     * Android. Folder tanpa grant tidak boleh diam-diam tersimpan,
     * karena dia akan error di setiap scan selamanya.
     */
    private fun takePersistableSafGrant(treeUri: Uri): Boolean {
        val taken = runCatching {
            appContext.contentResolver.takePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        }.isSuccess || runCatching {
            appContext.contentResolver.takePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }.isSuccess
        if (!taken) return false
        return runCatching {
            appContext.contentResolver.persistedUriPermissions.any { permission ->
                permission.isReadPermission &&
                    (permission.uri == treeUri ||
                        permission.uri.toString() == treeUri.toString())
            }
        }.getOrDefault(false)
    }

    /** Lepas grant persisten folder yang dihapus/diganti. */
    private fun releasePersistableSafGrant(treeUri: Uri) {
        runCatching {
            val permission = appContext.contentResolver.persistedUriPermissions
                .firstOrNull {
                    it.uri == treeUri || it.uri.toString() == treeUri.toString()
                } ?: return
            var flags = 0
            if (permission.isReadPermission) {
                flags = flags or Intent.FLAG_GRANT_READ_URI_PERMISSION
            }
            if (permission.isWritePermission) {
                flags = flags or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            }
            if (flags != 0) {
                appContext.contentResolver.releasePersistableUriPermission(
                    permission.uri,
                    flags
                )
            }
        }
    }

    private fun safFolderDisplayName(treeUri: Uri): String =
        treeUri.lastPathSegment?.substringAfterLast(':')?.substringAfterLast('/')
            ?.takeIf { it.isNotBlank() } ?: "Folder Pilihan"

    fun addMonitoredSafFolder(treeUri: Uri) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            if (!takePersistableSafGrant(treeUri)) {
                locator.logger.log(
                    "WARN",
                    "SYSTEM",
                    "Folder Pantauan Gagal Ditambahkan",
                    "Grant izin persisten tidak terdaftar untuk folder pilihan; " +
                        "folder tidak disimpan."
                )
                postMessage(
                    tr(
                        "Folder tidak ditambahkan: izin akses persisten tidak diberikan Android. Coba pilih foldernya lagi.",
                        "Folder not added: Android did not grant persistent access. Try picking the folder again."
                    )
                )
                return@launch
            }
            val name = safFolderDisplayName(treeUri)
            locator.dao.insertMonitoredFolder(
                MonitoredFolderEntity(
                    treeUri = treeUri.toString(),
                    displayName = name,
                    addedAt = System.currentTimeMillis()
                )
            )
            locator.mediaScanner.registerObserversIfNeeded()
            val queuedFromFolder = locator.mediaScanner.requestSafScan(
                explicitTreeUri = treeUri,
                source = com.example.backup.ScanTriggerSource.SAF_SCANNER
            )
            locator.logger.log(
                "INFO",
                "SYSTEM",
                "Folder Pantauan Ditambahkan",
                "Folder SAF: $name | File baru antre: $queuedFromFolder"
            )
            if (locator.preferences.getSnapshot().autoBackupEnabled) {
                com.example.worker.BackupForegroundService.startStandbyWatchService(appContext)
                locator.mediaScanner.requestFullReconciliation(
                    source = com.example.backup.ScanTriggerSource.SAF_SCANNER,
                    sinceTimestampMillis = 0L,
                    includeAllUnbackedUp = true
                )
                locator.orchestrator.triggerQueueProcessing(isManualTrigger = false)
            }
            if (queuedFromFolder > 0) {
                postMessage(tr("Folder '$name' ditambahkan: $queuedFromFolder file langsung dimasukkan ke antrean backup.", "Folder '$name' added: $queuedFromFolder files added straight to the backup queue."))
            } else {
                postMessage(tr("Folder '$name' ditambahkan ke pemantauan Auto Backup 24/7.", "Folder '$name' added to 24/7 Auto Backup monitoring."))
            }
            refreshDeviceGalleryItems()
            refreshSystemAndBotState()
        }
    }

    /**
     * Pilih ulang folder pantauan yang izinnya hilang: baris folder yang
     * sama diganti URI/grant barunya, bukan menambah folder baru. Grant
     * baru diambil dan dibuktikan dulu; bila gagal, folder lama tidak
     * disentuh sama sekali.
     */
    fun replaceMonitoredSafFolder(folderId: Long, treeUri: Uri) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val existing = locator.dao.getMonitoredFolderById(folderId)
            if (existing == null) {
                postMessage(
                    tr(
                        "Folder pantauan tidak ditemukan lagi.",
                        "The watched folder no longer exists."
                    )
                )
                return@launch
            }
            if (!takePersistableSafGrant(treeUri)) {
                locator.logger.log(
                    "WARN",
                    "SYSTEM",
                    "Pilih Ulang Folder Pantauan Gagal",
                    "Grant izin persisten tidak terdaftar untuk folder pilihan; " +
                        "folder lama tidak diubah."
                )
                postMessage(
                    tr(
                        "Folder tidak diganti: izin akses persisten tidak diberikan Android. Coba pilih foldernya lagi.",
                        "Folder not replaced: Android did not grant persistent access. Try picking the folder again."
                    )
                )
                return@launch
            }
            val name = safFolderDisplayName(treeUri)
            val newTreeUri = treeUri.toString()
            val duplicate = locator.dao.getMonitoredFolderByTreeUri(newTreeUri)
            if (duplicate != null && duplicate.id != folderId) {
                // Folder pilihan sudah dipantau baris lain: baris lama
                // yang bermasalah dibuang, pemantauan tetap satu.
                locator.dao.deleteMonitoredFolder(folderId)
                if (existing.treeUri != newTreeUri) {
                    releasePersistableSafGrant(Uri.parse(existing.treeUri))
                }
                postMessage(
                    tr(
                        "Folder '$name' sudah ada di daftar pantauan; entri lama yang bermasalah dihapus.",
                        "Folder '$name' is already watched; the broken old entry was removed."
                    )
                )
            } else {
                val uriChanged = existing.treeUri != newTreeUri
                locator.dao.updateMonitoredFolderTreeUri(
                    id = folderId,
                    treeUri = newTreeUri,
                    displayName = name
                )
                if (uriChanged) {
                    // Indeks metadata pohon lama tidak berlaku untuk
                    // pohon baru; progres scan dimulai ulang dan grant
                    // lama dilepas agar tidak menumpuk.
                    locator.dao.deleteSafMetadataForTree(existing.treeUri)
                    locator.dao.resetMonitoredFolderScanProgress(folderId)
                    releasePersistableSafGrant(Uri.parse(existing.treeUri))
                }
                locator.logger.log(
                    "INFO",
                    "SYSTEM",
                    "Folder Pantauan Dipilih Ulang",
                    "Folder SAF: $name | URI berubah: $uriChanged"
                )
                postMessage(
                    tr(
                        "Folder '$name' dipilih ulang dan izinnya diperbarui.",
                        "Folder '$name' re-picked and its permission refreshed."
                    )
                )
            }
            locator.mediaScanner.registerObserversIfNeeded()
            locator.mediaScanner.requestSafScan(
                explicitTreeUri = treeUri,
                source = com.example.backup.ScanTriggerSource.SAF_SCANNER
            )
            refreshDeviceGalleryItems()
            refreshSystemAndBotState()
        }
    }

    fun removeMonitoredSafFolder(folderId: Long) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val existing = locator.dao.getMonitoredFolderById(folderId)
            locator.dao.deleteMonitoredFolder(folderId)
            // Lepas grant persisten agar tidak menumpuk sampai batas
            // grant per-app Android.
            existing?.let { releasePersistableSafGrant(Uri.parse(it.treeUri)) }
            locator.logger.log(
                level = "INFO",
                category = "PENGATURAN",
                title = "Folder Pantauan Dihapus",
                message = "Folder ID $folderId dihapus dari daftar folder yang dipantau 24/7."
            )
            postMessage(tr("Folder dihapus dari daftar pemantauan.", "Folder removed from the monitored list."))
        }
    }

    // Settings updates: Pastikan sakelar ON/OFF langsung menghentikan atau menjalankan Auto Backup
    fun setAutoBackupEnabled(enabled: Boolean) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            locator.preferences.setAutoBackupEnabled(enabled)
            val s = locator.preferences.getSnapshot()
            BackupSyncWorker.ensurePersistentSchedulesRegistered(
                context = appContext,
                autoBackupEnabled = enabled,
                policyMode = s.networkPolicy,
                triggerSource = "MainBackupViewModel.setAutoBackupEnabled"
            )
            if (enabled) {
                com.example.worker.SystemDiagnosticTracker.record(
                    appContext,
                    eventType = "MONITORING_ENABLED",
                    componentName = "MainBackupViewModel",
                    status = "ENABLED",
                    details = "Auto Backup diaktifkan (ON) oleh pengguna"
                )
                com.example.worker.BackupForegroundService.startStandbyWatchService(appContext)
                locator.mediaScanner.registerObserversIfNeeded()
                locator.mediaScanner.startContinuousBackgroundWatch()
                locator.logger.log(
                    level = "INFO",
                    category = "PENGATURAN",
                    title = "Auto Backup Diaktifkan (ON)",
                    message = "Pemantauan otomatis foto/video/file baru dan pencadangan file yang belum di-backup aktif. Mode jaringan: ${s.networkPolicy.label}."
                )
                postMessage(tr("Auto Backup diaktifkan. Memproses file baru, file dalam proses, dan file yang belum di-backup.", "Auto Backup enabled. Processing new files, in-progress files, and files not yet backed up."))
                locator.mediaScanner.requestMediaScan(
                    source = com.example.backup.ScanTriggerSource.MANUAL
                )
                locator.mediaScanner.requestFullReconciliation(
                    source = com.example.backup.ScanTriggerSource.MANUAL,
                    sinceTimestampMillis = 0L,
                    includeAllUnbackedUp = true
                )
                locator.orchestrator.triggerQueueProcessing(isManualTrigger = false)
                locator.logger.flushPendingLogsToTelegram()
            } else {
                com.example.worker.BackupForegroundService.setStandbyWatchSessionRequested(appContext, false)
                com.example.worker.MediaTriggerJobService.cancelNativeRecoveryJobs(appContext)
                com.example.worker.MediaTriggerJobService.cancelAllLegacySystemJobs(appContext)
                com.example.worker.BootRecoveryReceiver.cancelKeepAliveAlarm(appContext)
                com.example.worker.BootRecoveryReceiver.cancelWatchdogAlarm(appContext)
                com.example.worker.BackupForegroundService.stopQueueTransferService(
                    context = appContext,
                    reason = "AUTO_BACKUP_DISABLED"
                )
                com.example.worker.SystemDiagnosticTracker.record(
                    appContext,
                    eventType = "MONITORING_DISABLED",
                    componentName = "MainBackupViewModel",
                    status = "DISABLED",
                    details = "Auto Backup dimatikan (OFF) oleh pengguna"
                )
                locator.logger.log(
                    level = "INFO",
                    category = "PENGATURAN",
                    title = "Auto Backup Dimatikan (OFF)",
                    message = "Pemantauan latar belakang dan proses pencadangan otomatis dihentikan oleh pengguna."
                )
                locator.mediaScanner.stopContinuousBackgroundWatch()
                locator.orchestrator.pauseActiveAutoBackupJobs()
                postMessage(tr("Auto Backup dimatikan. Semua proses auto backup telah dihentikan.", "Auto Backup disabled. All auto backup processes have been stopped."))
                locator.logger.flushPendingLogsToTelegram()
            }
            refreshSystemAndBotState()
        }
    }

    fun setStandby24x7Enabled(enabled: Boolean) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            locator.preferences.setStandby24x7Enabled(enabled)
            com.example.logging.BackgroundEventLog.append(
                appContext, "STANDBY_SETTING", "MainBackupViewModel",
                if (enabled) "ENABLED" else "DISABLED", "standby24x7=$enabled"
            )
            val s = locator.preferences.getSnapshot()
            if (enabled && s.autoBackupEnabled) {
                com.example.worker.BackupForegroundService.startStandbyWatchService(appContext)
                com.example.worker.BootRecoveryReceiver.scheduleWatchdogAlarm(appContext)
                locator.logger.log(
                    level = "INFO",
                    category = "PENGATURAN",
                    title = "Mode Siaga 24/7 Diaktifkan",
                    message = "Layanan Siaga 24/7 nonstop aktif menjaga pemantau file baru di latar belakang."
                )
                postMessage(tr("Mode Siaga 24/7 aktif. Pemantau tetap menjaga deteksi file baru di latar belakang.", "24/7 Standby Mode is active. The monitor keeps watching for new files in the background."))
            } else {
                com.example.worker.BackupForegroundService.startStandbyWatchService(appContext)
                locator.logger.log(
                    level = "INFO",
                    category = "PENGATURAN",
                    title = "Mode Siaga 24/7 Dimatikan",
                    message = "Notifikasi siaga dimatikan; pemantauan dijalankan melalui ContentObserver & WorkManager berkala."
                )
                postMessage(tr("Mode Siaga 24/7 dimatikan.", "24/7 Standby Mode disabled."))
            }
            refreshSystemAndBotState()
        }
    }

    fun updateCategoryPreferences(photos: Boolean? = null, videos: Boolean? = null, documents: Boolean? = null) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            locator.preferences.setCategoryEnabled(photos, videos, documents)
            val s = locator.preferences.getSnapshot()
            locator.logger.log(
                level = "INFO",
                category = "PENGATURAN",
                title = "Kategori Backup Diperbarui",
                message = "Status kategori -> Foto: ${if (s.backupPhotos) "Aktif" else "Nonaktif"}, Video: ${if (s.backupVideos) "Aktif" else "Nonaktif"}, Dokumen/Musik: ${if (s.backupDocuments) "Aktif" else "Nonaktif"}."
            )
            if (s.autoBackupEnabled) {
                locator.mediaScanner.requestFullReconciliation(
                    source = com.example.backup.ScanTriggerSource.MANUAL,
                    sinceTimestampMillis = 0L,
                    includeAllUnbackedUp = true
                )
            }
        }
    }

    fun updateNetworkPolicy(mode: NetworkPolicyMode) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            locator.preferences.setNetworkPolicy(mode)
            val snap = locator.preferences.getSnapshot()
            BackupSyncWorker.ensurePersistentSchedulesRegistered(
                context = appContext,
                autoBackupEnabled = snap.autoBackupEnabled,
                policyMode = mode,
                triggerSource = "MainBackupViewModel.updateNetworkPolicy"
            )
            locator.logger.log("INFO", "PENGATURAN", "Kebijakan Jaringan Diubah", "Mode aktif: ${mode.label}")
            if (snap.autoBackupEnabled) {
                locator.orchestrator.triggerQueueProcessing(isManualTrigger = false)
            }
            refreshSystemAndBotState()
        }
    }

    fun updateUploadSpeedMode(mode: UploadSpeedMode) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            locator.preferences.setUploadSpeedMode(mode)
            locator.backupClient.applySpeedMode(mode)
            locator.orchestrator.notifyConcurrencyOrSpeedConfigChanged()
            locator.logger.log(
                level = "INFO",
                category = "PENGATURAN",
                title = "Kecepatan Upload Diubah: ${mode.label}",
                message = "Buffer I/O: ${mode.ioBufferSizeBytes / 1024} KB | Jeda bagian: ${mode.interChunkDelayMs} ms | Jeda file: ${mode.interItemDelayMs} ms."
            )
            postMessage(tr("Kecepatan upload diatur ke mode ${mode.label}.", "Upload speed set to ${mode.label} mode."))
        }
    }

    fun updateMaxConcurrentUploads(concurrency: Int) {
        val clamped = concurrency.coerceIn(1, 5)
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            locator.preferences.setMaxConcurrentUploads(clamped)
            locator.orchestrator.notifyConcurrencyOrSpeedConfigChanged()
            locator.logger.log(
                level = "INFO",
                category = "PENGATURAN",
                title = "Performa Upload Diubah: $clamped File Bersamaan",
                message = "Batas jumlah upload bersamaan diperbarui ke $clamped file tanpa menghentikan transfer yang sedang berjalan."
            )
            postMessage(tr("Jumlah upload bersamaan diatur ke $clamped file.", "Concurrent uploads set to $clamped files."))
        }
    }

    fun updateDeviceConstraints(
        deferLargeOnCellular: Boolean? = null,
        requireCharging: Boolean? = null,
        pauseOnLowBattery: Boolean? = null
    ) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            locator.preferences.setConstraints(deferLargeOnCellular, requireCharging, pauseOnLowBattery)
            val s = locator.preferences.getSnapshot()
            locator.logger.log(
                level = "INFO",
                category = "PENGATURAN",
                title = "Batasan Perangkat Diperbarui",
                message = "Tunda file besar di seluler: ${if (s.deferLargeFilesOnCellular) "Ya" else "Tidak"}, Wajib dicas: ${if (s.requireCharging) "Ya" else "Tidak"}, Jeda saat baterai lemah: ${if (s.pauseOnLowBattery) "Ya" else "Tidak"}."
            )
        }
    }

    fun setForwardLogsToTelegram(enabled: Boolean) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            locator.preferences.setForwardLogsToTelegram(enabled)
            locator.logger.log(
                level = "INFO",
                category = "PENGATURAN",
                title = "Pengiriman Log ke Bot Telegram",
                message = "Status penerusan log ke bot log Telegram: ${if (enabled) "AKTIF (24/7)" else "NONAKTIF"}."
            )
            if (enabled) {
                locator.logger.flushPendingLogsToTelegram()
            }
        }
    }

    fun setChunkSizeMiB(sizeMiB: Int) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            locator.preferences.setChunkSizeMiB(sizeMiB)
            locator.logger.log(
                level = "INFO",
                category = "PENGATURAN",
                title = "Ukuran Bagian File Diubah: $sizeMiB MiB",
                message = "File lebih besar dari $sizeMiB MiB akan dipecah secara otomatis sebelum diunggah."
            )
            postMessage(tr("Batas ukuran per bagian diatur ke $sizeMiB MiB.", "Per-part size limit set to $sizeMiB MiB."))
        }
    }

    // Preset/band/saklar saja; boost/preamp diteruskan apa adanya dari
    // holder hidup dan tidak ditulis ulang nilainya. Dipanggil live
    // (throttle 50 ms) selagi slider digeser maupun saat dilepas.
    fun setEqSettings(enabled: Boolean, preset: String, bandLevelsMb: List<Int>) {
        ensureEqLiveInitialized()
        eqLiveEnabled = enabled
        eqLivePreset = preset
        eqLiveBandLevelsMb = (bandLevelsMb + List(5) { 0 }).take(5)
            .map { it.coerceIn(-1200, 1200) }
        applyEqLiveToEngine()
        scheduleEqPersist("settings")
    }

    // Boost saja (+ saklar master menyala); preset/band/boost lain tidak
    // diubah, hanya diteruskan apa adanya ke mesin agar langsung terdengar.
    fun setEqBassBoost(bassBoostMb: Int) {
        ensureEqLiveInitialized()
        eqLiveEnabled = true
        eqLiveBassBoostMb = bassBoostMb.coerceIn(0, 1200)
        applyEqLiveToEngine()
        scheduleEqPersist("bass")
    }

    fun setEqTrebleBoost(trebleBoostMb: Int) {
        ensureEqLiveInitialized()
        eqLiveEnabled = true
        eqLiveTrebleBoostMb = trebleBoostMb.coerceIn(0, 1200)
        applyEqLiveToEngine()
        scheduleEqPersist("treble")
    }

    // Penguat suara saja (+ saklar master menyala, pola Bass/Treble
    // Boost); preset/band/boost tidak diubah, hanya diteruskan apa
    // adanya ke mesin agar langsung terdengar.
    fun setEqPreampGain(preampGainMb: Int) {
        ensureEqLiveInitialized()
        eqLiveEnabled = true
        eqLivePreampGainMb = preampGainMb.coerceIn(-1000, 1000)
        applyEqLiveToEngine()
        scheduleEqPersist("preamp")
    }

    fun setCollectionHiddenMenus(hidden: Set<String>) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            locator.preferences.setCollectionHiddenMenus(hidden)
        }
    }

    fun setAppLanguage(code: String) {
        com.example.ui.AppLanguageState.code = code
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            locator.preferences.setAppLanguage(code)
        }
    }

    fun setLyricsTargetLanguage(code: String) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            locator.preferences.setLyricsTargetLanguage(code)
        }
    }

    private val _lyricsAiProvidersWithKey = MutableStateFlow<Set<String>>(emptySet())
    val lyricsAiProvidersWithKey: StateFlow<Set<String>> =
        _lyricsAiProvidersWithKey.asStateFlow()

    init {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            _lyricsAiProvidersWithKey.value =
                runCatching { locator.tokenStore.getLyricsAiProvidersWithKey() }
                    .getOrDefault(emptySet())
        }
    }

    fun setLyricsTranslationSource(source: String) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            locator.preferences.setLyricsTranslationSource(source)
        }
    }

    fun setLyricsAiProvider(provider: String) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            locator.preferences.setLyricsAiProvider(provider)
        }
    }

    fun setLyricsAiModel(model: String) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            locator.preferences.setLyricsAiModel(model)
        }
    }

    fun setLyricsAiBaseUrl(baseUrl: String) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            locator.preferences.setLyricsAiBaseUrl(baseUrl)
        }
    }

    fun setLyricsAiTemperature(temperature: Float) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            locator.preferences.setLyricsAiTemperature(temperature)
        }
    }

    fun setLyricsAiCustomInstruction(instruction: String) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            locator.preferences.setLyricsAiCustomInstruction(instruction)
        }
    }

    fun saveLyricsAiApiKey(providerId: String, apiKey: String) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            runCatching { locator.tokenStore.saveLyricsAiApiKey(providerId, apiKey) }
            _lyricsAiProvidersWithKey.value =
                runCatching { locator.tokenStore.getLyricsAiProvidersWithKey() }
                    .getOrDefault(emptySet())
        }
    }

    fun clearLyricsAiApiKey(providerId: String) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            runCatching { locator.tokenStore.clearLyricsAiApiKey(providerId) }
            _lyricsAiProvidersWithKey.value =
                runCatching { locator.tokenStore.getLyricsAiProvidersWithKey() }
                    .getOrDefault(emptySet())
        }
    }

    fun setDarkThemeMode(mode: String) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            locator.preferences.setDarkThemeMode(mode)
            locator.logger.log(
                level = "INFO",
                category = "PENGATURAN",
                title = "Tema Aplikasi Diubah",
                message = "Mode tema baru: $mode"
            )
        }
    }

    fun setThemeColorPreset(preset: String) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            locator.preferences.setThemeColorPreset(preset)
            val resolved = com.example.ui.theme.LiquidColorPreset.fromNameOrDefault(preset)
            locator.logger.log(
                level = "INFO",
                category = "PENGATURAN",
                title = "Palet Warna Diubah: ${resolved.displayName}",
                message = "Perpaduan warna Liquid Glass diubah ke ${resolved.displayName} (${resolved.pairLabel})."
            )
        }
    }

    fun setPerformanceModeEnabled(enabled: Boolean) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            locator.preferences.setPerformanceModeEnabled(enabled)
        }
    }

    fun clearPreviewCacheManual() {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val (deletedCount, freedBytes) = locator.orchestrator.clearPreviewCacheNow(isAutoTriggered = false)
            _previewCacheSizeBytes.value = locator.orchestrator.calculatePreviewCacheSizeBytes()
            val formattedSize = com.example.backup.BackupAndRestoreOrchestrator.formatBytes(freedBytes)
            locator.logger.log(
                level = "SUCCESS",
                category = "CACHE",
                title = "Cache Pratinjau Dibersihkan Manual",
                message = "Membersihkan $deletedCount file cache lama, membebaskan total $formattedSize memori penyimpanan."
            )
            postMessage(tr("Cache pratinjau berhasil dihapus ($deletedCount file, $formattedSize dibebaskan).", "Preview cache deleted ($deletedCount files, $formattedSize freed)."))
        }
    }

    fun clearLyricsTranslationCacheManual() {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val (deletedCount, freedBytes) =
                locator.orchestrator.clearLyricsTranslationCacheNow()
            _lyricsTranslationCacheSizeBytes.value =
                locator.orchestrator.calculateLyricsTranslationCacheSizeBytes()
            val formattedSize =
                com.example.backup.BackupAndRestoreOrchestrator.formatBytes(freedBytes)
            postMessage(tr("Cache terjemahan lirik dihapus ($deletedCount file, $formattedSize dibebaskan). Sampul Koleksi tetap utuh; terjemahan dibuat ulang saat dibutuhkan.", "Lyric translation cache deleted ($deletedCount files, $formattedSize freed). Collection covers stay intact; translations are rebuilt when needed."))
        }
    }

    fun clearCoverCacheManual() {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val (deletedCount, freedBytes) = locator.orchestrator.clearCoverCacheNow()
            _coverCacheSizeBytes.value =
                locator.orchestrator.calculateCoverCacheSizeBytes()
            val formattedSize =
                com.example.backup.BackupAndRestoreOrchestrator.formatBytes(freedBytes)
            postMessage(tr("Cache sampul dihapus ($deletedCount file, $formattedSize dibebaskan). Terjemahan lirik tetap utuh; sampul dibuat ulang saat dibutuhkan.", "Cover cache deleted ($deletedCount files, $formattedSize freed). Lyric translations stay intact; covers are rebuilt when needed."))
        }
    }

    fun updateAutoClearCacheInterval(interval: AutoClearCacheInterval) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            locator.preferences.setAutoClearCacheInterval(interval)
            locator.logger.log(
                level = "INFO",
                category = "CACHE",
                title = "Penghapus Cache Otomatis Diatur: ${interval.label}",
                message = if (interval == AutoClearCacheInterval.OFF) {
                    "Penghapus cache pratinjau otomatis dimatikan."
                } else {
                    "Cache pratinjau foto/video/musik akan dibersihkan otomatis setiap ${interval.label}."
                }
            )
            postMessage(tr("Penghapus cache otomatis diatur ke: ${interval.label}", "Automatic cache cleaner set to: ${interval.label}"))
        }
    }

    // Catalog Export / Import / Snapshot (indeks lengkap schema v2)
    @Volatile
    private var pendingCatalogExportOptions = CatalogExportOptions()

    fun setPendingCatalogExportOptions(includeApiKeys: Boolean, includeBotTokens: Boolean) {
        pendingCatalogExportOptions = CatalogExportOptions(
            includeApiKeys = includeApiKeys,
            includeBotTokens = includeBotTokens
        )
    }

    fun exportCatalogToUri(uri: Uri) {
        val options = pendingCatalogExportOptions
        pendingCatalogExportOptions = CatalogExportOptions()
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val res = locator.catalogManager.exportCatalogToUri(uri, options)
            res.onSuccess { count ->
                postMessage(
                    tr(
                        "Indeks lengkap ($count file, folder, Love, pengaturan) berhasil diekspor ke file JSON.",
                        "Complete index ($count files, folders, Love, settings) exported to a JSON file."
                    )
                )
            }.onFailure { err ->
                postMessage(tr("Gagal mengekspor katalog: ${err.message}", "Failed to export the catalog: ${err.message}"))
            }
        }
    }

    private val _catalogImportPreview = MutableStateFlow<CatalogImportPreview?>(null)
    val catalogImportPreview: StateFlow<CatalogImportPreview?> = _catalogImportPreview.asStateFlow()
    @Volatile
    private var pendingCatalogImportUri: Uri? = null

    /** Langkah 1 impor: baca isi JSON dan tampilkan ringkasan konfirmasi. */
    fun previewCatalogImport(uri: Uri) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            locator.catalogManager.previewCatalogFromUri(uri)
                .onSuccess { preview ->
                    pendingCatalogImportUri = uri
                    _catalogImportPreview.value = preview
                }
                .onFailure { err ->
                    postMessage(tr("Gagal membaca file indeks: ${err.message}", "Failed to read the index file: ${err.message}"))
                }
        }
    }

    fun dismissCatalogImportPreview() {
        _catalogImportPreview.value = null
        pendingCatalogImportUri = null
    }

    /** Hidupkan satu file dari arsip terhapus permanen. */
    fun reviveDeletedFile(tombstoneKey: String) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            postMessage(tr("Memverifikasi file lama ke Telegram...", "Verifying the old file with Telegram..."))
            locator.catalogManager.reviveDeletedFile(tombstoneKey)
                .onSuccess { revived ->
                    refreshSystemAndBotState(rescanGallery = false)
                    postMessage(
                        if (revived.localFilePresent) {
                            tr(
                                "${revived.displayName} dihidupkan lagi dan file lokalnya masih ada.",
                                "${revived.displayName} was revived and its local file still exists."
                            )
                        } else {
                            tr(
                                "${revived.displayName} dihidupkan lagi sebagai Hanya Cloud. Unduh dari Koleksi untuk memulihkannya.",
                                "${revived.displayName} was revived as Cloud Only. Download it from Collection to restore it."
                            )
                        }
                    )
                }
                .onFailure { err ->
                    postMessage(tr("Gagal menghidupkan file: ${err.message}", "Failed to revive the file: ${err.message}"))
                }
        }
    }

    /** Buang satu arsip terhapus permanen dari daftar. */
    fun removeDeletedArchive(tombstoneKey: String) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            locator.catalogManager.removeDeletedArchive(tombstoneKey)
                .onSuccess { name ->
                    postMessage(
                        tr(
                            "Arsip $name dibuang. JSON indeks lama kini bisa memunculkannya lagi bila diimpor.",
                            "Archive for $name removed. An old index JSON can now resurrect it if imported."
                        )
                    )
                }
                .onFailure { err ->
                    postMessage(tr("Gagal membuang arsip: ${err.message}", "Failed to remove the archive: ${err.message}"))
                }
        }
    }

    /** Langkah 2 impor: jalankan mode pilihan pengguna. */
    fun confirmCatalogImport(exactRestore: Boolean, keepCurrentConfig: Boolean) {
        val uri = pendingCatalogImportUri
        _catalogImportPreview.value = null
        pendingCatalogImportUri = null
        if (uri == null) return
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val res: Result<CatalogImportSummary> = locator.catalogManager.importCatalogFromUri(
                uri,
                CatalogImportOptions(
                    mode = if (exactRestore) CatalogImportMode.EXACT else CatalogImportMode.MERGE,
                    keepCurrentConfig = keepCurrentConfig
                )
            )
            res.onSuccess { summary ->
                refreshSystemAndBotState(rescanGallery = false)
                postMessage(catalogImportSummaryMessage(summary))
            }.onFailure { err ->
                postMessage(tr("Gagal mengimpor katalog: ${err.message}", "Failed to import the catalog: ${err.message}"))
            }
        }
    }

    private fun catalogImportSummaryMessage(summary: CatalogImportSummary): String {
        val exact = summary.mode == CatalogImportMode.EXACT
        return buildString {
            append(
                if (exact) {
                    tr(
                        "Pulihkan Persis selesai: ${summary.importedItems} file, ${summary.foldersImported} folder, ${summary.favoritesImported} Love.",
                        "Exact restore complete: ${summary.importedItems} files, ${summary.foldersImported} folders, ${summary.favoritesImported} Love."
                    )
                } else {
                    tr(
                        "Impor selesai: ${summary.importedItems} file baru, ${summary.skippedItems} duplikat dilewati, ${summary.foldersImported} folder, ${summary.favoritesImported} Love.",
                        "Import complete: ${summary.importedItems} new files, ${summary.skippedItems} duplicates skipped, ${summary.foldersImported} folders, ${summary.favoritesImported} Love."
                    )
                }
            )
            if (summary.removedItems > 0) {
                append(tr(" ${summary.removedItems} item dibuang dari indeks lokal (Telegram tidak disentuh).", " ${summary.removedItems} items removed from the local index (Telegram untouched)."))
            }
            if (summary.tombstonesApplied > 0) {
                append(tr(" ${summary.tombstonesApplied} file terhapus permanen tetap terhapus.", " ${summary.tombstonesApplied} permanently deleted files stayed deleted."))
            }
            append(
                if (summary.settingsApplied) {
                    tr(" Pengaturan diterapkan dari file.", " Settings applied from the file.")
                } else {
                    tr(" Konfigurasi sekarang dipertahankan.", " Current configuration kept.")
                }
            )
            if (summary.secretsApplied > 0) {
                append(tr(" ${summary.secretsApplied} rahasia (API key/token) dipulihkan ke vault terenkripsi.", " ${summary.secretsApplied} secrets (API keys/tokens) restored to the encrypted vault."))
            }
            if (summary.blockedByTombstoneItems > 0) {
                append(tr(" ${summary.blockedByTombstoneItems} file dari JSON tidak dihidupkan karena ada di arsip terhapus permanen.", " ${summary.blockedByTombstoneItems} files from the JSON were not resurrected because they are in the permanently-deleted archive."))
            }
            if (summary.skippedActiveItems > 0) {
                append(tr(" ${summary.skippedActiveItems} item antrean/transfer aktif dilewati dan tidak dibatalkan.", " ${summary.skippedActiveItems} queued/active transfer items were skipped and not cancelled."))
            }
            if (summary.botsImported > 0) {
                append(tr(" ${summary.botsImported} bot hasil impor belum terverifikasi: verifikasi ulang dulu sebelum dipakai.", " ${summary.botsImported} imported bots are unverified: re-verify them before use."))
            }
            if (summary.aiBaseUrlCleared) {
                append(tr(" Base URL AI dari file dibuang karena API key-nya tidak ikut, agar key lama tidak terkirim ke host baru.", " The AI base URL from the file was dropped because its API key was not included, so the existing key is not sent to a new host."))
            }
            if (!summary.persistentCopySaved) {
                append(tr(" Peringatan: salinan persisten lokal gagal diperbarui, pemulihan otomatis bisa menghidupkan katalog lama.", " Warning: the local persistent copy failed to update, auto-restore may resurrect the old catalog."))
            }
            if (summary.safFoldersNeedingPermission > 0) {
                append(tr(" ${summary.safFoldersNeedingPermission} folder pantauan SAF perlu dipilih ulang izinnya di Pengaturan.", " ${summary.safFoldersNeedingPermission} watched SAF folders need their permission re-picked in Settings."))
            }
        }
    }

    fun sendCatalogSnapshotToTelegram() {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            postMessage(tr("Mengirim snapshot katalog JSON ke tujuan Backup Bot...", "Sending the JSON catalog snapshot to the Backup Bot destination..."))
            val res = locator.catalogManager.uploadCatalogSnapshotToTelegram()
            res.onSuccess {
                postMessage(tr("Snapshot katalog berhasil dikirim ke tujuan Backup Bot di Telegram!", "Catalog snapshot sent to the Backup Bot destination on Telegram!"))
                refreshSystemAndBotState()
            }.onFailure { err ->
                postMessage(tr("Gagal mengirim snapshot katalog: ${err.message}", "Failed to send the catalog snapshot: ${err.message}"))
                refreshSystemAndBotState()
            }
        }
    }

    fun flushLogsNow() {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val logCfg = locator.tokenStore.getLoggingBotConfig()
            if (logCfg == null || !logCfg.isReadyForDispatch) {
                postMessage(tr("Logging Bot atau Group ID tujuan log belum diverifikasi (${logCfg?.resolvedStatus?.displayLabel ?: "BELUM DIKONFIGURASI"}).", "The Logging Bot or log destination Group ID hasn't been verified yet (${logCfg?.resolvedStatus?.displayLabel ?: "NOT CONFIGURED"})."))
                return@launch
            }
            val ok = locator.logger.flushPendingLogsToTelegram()
            refreshSystemAndBotState()
            if (ok) {
                postMessage(tr("Log aktivitas berhasil dikirim ke grup tujuan (${logCfg.verifiedChatId}).", "Activity log sent to the destination group (${logCfg.verifiedChatId})."))
            } else {
                postMessage(tr("Gagal mengirim log ke grup tujuan. Periksa status Logging Bot.", "Failed to send the log to the destination group. Check the Logging Bot status."))
            }
        }
    }

    fun clearLocalLogs() {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            locator.logger.markClearedNow()
            locator.dao.clearAllLogs()
            postMessage(tr("Log aktivitas lokal dibersihkan.", "Local activity log cleared."))
        }
    }

    // Modal Pairing Autentik (Opsional untuk memvalidasi kepemilikan Telegram User ID via PIN)
    fun openBotPairingModal(isForBackupBot: Boolean) {
        pairingPollJob?.cancel()
        val form = if (isForBackupBot) _backupBotForm.value else _loggingBotForm.value
        _pairingDialogState.value = PairingDialogUiState(
            isOpen = true,
            isForBackupBot = isForBackupBot,
            rawTokenInput = form.tokenInput,
            rawTargetChatIdInput = form.targetChatIdInput,
            statusMessage = tr("Gunakan sesi Pairing PIN untuk memvalidasi kepemilikan Telegram User ID secara autentik.", "Use a PIN Pairing session to authentically validate Telegram User ID ownership.")
        )
    }

    fun closeBotPairingModal() {
        pairingPollJob?.cancel()
        _pairingDialogState.value = PairingDialogUiState(isOpen = false)
    }

    fun updatePairingTokenInput(token: String) {
        _pairingDialogState.value = _pairingDialogState.value.copy(
            rawTokenInput = token,
            errorMessage = null,
            webhookConflictUrl = null
        )
    }

    fun updatePairingTargetIdInput(targetId: String) {
        _pairingDialogState.value = _pairingDialogState.value.copy(
            rawTargetChatIdInput = targetId,
            errorMessage = null
        )
    }

    fun validateBotTokenAndStartPairing() {
        val current = _pairingDialogState.value
        if (current.isBusy) return
        pairingPollJob?.cancel()

        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            _pairingDialogState.value = current.copy(
                isBusy = true,
                errorMessage = null,
                webhookConflictUrl = null,
                statusMessage = tr("Memeriksa getMe dan getWebhookInfo ke Telegram API...", "Checking getMe and getWebhookInfo with the Telegram API...")
            )

            val expectedTargetId = if (current.rawTargetChatIdInput.isNotBlank()) {
                val parsed = locator.pairingManager.parseTargetIdOrNull(current.rawTargetChatIdInput)
                if (parsed == null) {
                    _pairingDialogState.value = _pairingDialogState.value.copy(
                        isBusy = false,
                        errorMessage = tr("Format ID Tujuan ('${current.rawTargetChatIdInput}') tidak valid.", "The Destination ID format ('${current.rawTargetChatIdInput}') is invalid."),
                        statusMessage = ""
                    )
                    return@launch
                }
                parsed
            } else null

            when (val step = locator.pairingManager.validateBotToken(current.rawTokenInput, current.isForBackupBot)) {
                is PairingStepResult.ValidationFailed -> {
                    _pairingDialogState.value = _pairingDialogState.value.copy(
                        isBusy = false,
                        errorMessage = step.reason,
                        statusMessage = ""
                    )
                }
                is PairingStepResult.WebhookConflict -> {
                    _pairingDialogState.value = _pairingDialogState.value.copy(
                        isBusy = false,
                        validatedIdentity = step.identity,
                        webhookConflictUrl = step.webhookUrl,
                        errorMessage = tr("Webhook aktif terdeteksi pada @${step.identity.username}. Aplikasi tidak menghapus webhook secara diam-diam.", "An active webhook was detected on @${step.identity.username}. The app won't delete the webhook silently.")
                    )
                }
                is PairingStepResult.BotValidated -> {
                    if (step.webhookInfo.url.isNotBlank()) {
                        _pairingDialogState.value = _pairingDialogState.value.copy(
                            isBusy = false,
                            validatedIdentity = step.identity,
                            webhookConflictUrl = step.webhookInfo.url,
                            errorMessage = tr("Bot @${step.identity.username} memiliki webhook aktif (${step.webhookInfo.url}). Gunakan tombol 'Verifikasi Tujuan' langsung di halaman Pengaturan tanpa polling getUpdates.", "Bot @${step.identity.username} has an active webhook (${step.webhookInfo.url}). Use the 'Verify Destination' button directly on the Settings page without getUpdates polling.")
                        )
                        return@launch
                    }

                    _pairingDialogState.value = _pairingDialogState.value.copy(
                        isBusy = false,
                        validatedIdentity = step.identity,
                        verificationPin = step.verificationCode,
                        isListeningForStart = true,
                        statusMessage = tr("Bot @${step.identity.username} valid! Kirim kode ${step.verificationCode} dari akun Telegram Anda ke bot.", "Bot @${step.identity.username} is valid! Send code ${step.verificationCode} from your Telegram account to the bot.")
                    )
                    startShortPairingSession(
                        token = current.rawTokenInput,
                        identity = step.identity,
                        pin = step.verificationCode,
                        isForBackupBot = current.isForBackupBot,
                        expectedTargetId = expectedTargetId
                    )
                }
                else -> Unit
            }
        }
    }

    private fun startShortPairingSession(
        token: String,
        identity: TelegramBotIdentity,
        pin: String,
        isForBackupBot: Boolean,
        expectedTargetId: Long?
    ) {
        pairingPollJob?.cancel()
        pairingPollJob = viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            var offset: Long? = null
            val maxAttempts = 12
            for (attempt in 1..maxAttempts) {
                if (!isActive || !_pairingDialogState.value.isOpen) break

                val (res, nextOffset) = locator.pairingManager.pollAndVerifyPairing(
                    rawToken = token,
                    identity = identity,
                    expectedPin = pin,
                    isForBackupBot = isForBackupBot,
                    expectedTargetChatId = expectedTargetId,
                    lastOffset = offset
                )
                offset = nextOffset

                when (res) {
                    is PairingStepResult.PairedSuccess -> {
                        val roleName = if (isForBackupBot) "Backup Bot" else "Logging Bot"
                        locator.logger.log(
                            level = "SUCCESS",
                            category = "PAIRING",
                            title = "$roleName Pairing Autentik Berhasil (@${res.config.botUsername})",
                            message = "Chat ID: ${res.config.verifiedChatId} | User ID Tervalidasi: ${res.config.verifiedUserId}"
                        )
                        if (isForBackupBot) {
                            _backupBotForm.value = createInitialBotForm(isBackupBot = true)
                            locator.preferences.setAutoBackupEnabled(true)
                            locator.startBackgroundAutoBackupEngine()
                            locator.mediaScanner.requestMediaScan(
                                source = com.example.backup.ScanTriggerSource.RECOVERY
                            )
                            locator.mediaScanner.requestFullReconciliation(
                                source = com.example.backup.ScanTriggerSource.RECOVERY,
                                sinceTimestampMillis = 0L,
                                includeAllUnbackedUp = true
                            )
                            locator.orchestrator.triggerQueueProcessing(isManualTrigger = false)
                            locator.logger.flushPendingLogsToTelegram()
                        } else {
                            _loggingBotForm.value = createInitialBotForm(isBackupBot = false)
                            locator.logger.flushPendingLogsToTelegram()
                        }
                        refreshSystemAndBotState()
                        _pairingDialogState.value = PairingDialogUiState(isOpen = false)
                        postMessage(if (isForBackupBot) tr("Backup Bot (@${res.config.botUsername}) berhasil di-pair & identitas pemilik tervalidasi!", "Backup Bot (@${res.config.botUsername}) paired successfully & owner identity validated!") else tr("Logging Bot (@${res.config.botUsername}) berhasil di-pair & identitas pemilik tervalidasi!", "Logging Bot (@${res.config.botUsername}) paired successfully & owner identity validated!"))
                        return@launch
                    }
                    is PairingStepResult.WaitingForStartMessage -> {
                        _pairingDialogState.value = _pairingDialogState.value.copy(
                            isListeningForStart = true,
                            statusMessage = tr("${res.hintMessage} (Menunggu pesan... percobaan $attempt/$maxAttempts)", "${res.hintMessage} (Waiting for a message... attempt $attempt/$maxAttempts)")
                        )
                    }
                    is PairingStepResult.ValidationFailed -> {
                        _pairingDialogState.value = _pairingDialogState.value.copy(
                            isListeningForStart = false,
                            errorMessage = res.reason
                        )
                        return@launch
                    }
                    else -> Unit
                }
                delay(1500L)
            }

            if (_pairingDialogState.value.isOpen && _pairingDialogState.value.isListeningForStart) {
                _pairingDialogState.value = _pairingDialogState.value.copy(
                    isListeningForStart = false,
                    errorMessage = tr("Waktu sesi pairing habis (60 detik). Pastikan Anda mengirim kode $pin dari akun yang sesuai.", "The pairing session timed out (60 seconds). Make sure you send code $pin from the matching account.")
                )
            }
        }
    }

    // Beta.14: Bot Notifikasi (bot ketiga) + pengaturan penerusan notifikasi.
    fun onNotificationBotTokenChange(newToken: String) {
        notificationBotFormTouchedByUser = true
        val current = _notificationBotForm.value
        if (newToken.trim() == current.tokenInput.trim()) {
            if (newToken != current.tokenInput) {
                _notificationBotForm.value = current.copy(tokenInput = newToken)
            }
            return
        }
        _notificationBotForm.value = current.copy(
            tokenInput = newToken,
            status = if (newToken.isBlank() || current.targetChatIdInput.isBlank()) {
                BotConfigStatus.BELUM_DIKONFIGURASI
            } else BotConfigStatus.BELUM_DIVERIFIKASI,
            errorFeedback = null,
            statusFeedback = tr("Token diubah. Ketuk 'Verifikasi' untuk memverifikasi tujuan notifikasi.", "Token changed. Tap 'Verify' to verify the notification destination.")
        )
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val parsedId = locator.pairingManager.parseTargetIdOrNull(current.targetChatIdInput)
            locator.tokenStore.markTargetChangedRequiresVerification(
                BotRole.NOTIFICATION, newToken, parsedId
            )
            refreshSystemAndBotState(rescanGallery = false)
        }
    }

    fun onNotificationBotTargetIdChange(newTargetId: String) {
        notificationBotFormTouchedByUser = true
        val current = _notificationBotForm.value
        if (newTargetId.trim() == current.targetChatIdInput.trim()) {
            if (newTargetId != current.targetChatIdInput) {
                _notificationBotForm.value = current.copy(targetChatIdInput = newTargetId)
            }
            return
        }
        _notificationBotForm.value = current.copy(
            targetChatIdInput = newTargetId,
            status = if (current.tokenInput.isBlank() || newTargetId.isBlank()) {
                BotConfigStatus.BELUM_DIKONFIGURASI
            } else BotConfigStatus.BELUM_DIVERIFIKASI,
            errorFeedback = null,
            statusFeedback = tr("ID tujuan diubah. Ketuk 'Verifikasi' untuk memvalidasi ulang.", "Destination ID changed. Tap 'Verify' to re-validate.")
        )
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val parsedId = locator.pairingManager.parseTargetIdOrNull(newTargetId)
            locator.tokenStore.markTargetChangedRequiresVerification(
                BotRole.NOTIFICATION, current.tokenInput, parsedId
            )
            refreshSystemAndBotState(rescanGallery = false)
        }
    }

    fun testNotificationBotConnection() {
        val current = _notificationBotForm.value
        if (current.isBusy) return
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            _notificationBotForm.value = current.copy(
                isBusy = true, errorFeedback = null,
                statusFeedback = tr("Menguji koneksi Bot API Token via getMe...", "Testing the Bot API Token connection via getMe...")
            )
            when (val res = locator.pairingManager.validateBotToken(
                current.tokenInput, BotRole.NOTIFICATION
            )) {
                is com.example.network.PairingStepResult.BotValidated -> {
                    val hasTarget = current.targetChatIdInput.isNotBlank()
                    _notificationBotForm.value = _notificationBotForm.value.copy(
                        isBusy = false,
                        status = if (!hasTarget) BotConfigStatus.BELUM_DIKONFIGURASI
                        else BotConfigStatus.BELUM_DIVERIFIKASI,
                        validatedBotUsername = res.identity.username,
                        statusFeedback = if (!hasTarget) {
                            tr("Token valid (@${res.identity.username}), namun kolom Chat ID / Group ID tujuan masih kosong (BELUM DIKONFIGURASI).", "Token is valid (@${res.identity.username}), but the destination Chat ID / Group ID field is still empty (NOT CONFIGURED).")
                        } else {
                            tr("Token valid (@${res.identity.username}). Sekarang ketuk 'Verifikasi' untuk memvalidasi ID tujuan ${current.targetChatIdInput}.", "Token is valid (@${res.identity.username}). Now tap 'Verify' to validate destination ID ${current.targetChatIdInput}.")
                        },
                        errorFeedback = null
                    )
                }
                is com.example.network.PairingStepResult.ValidationFailed -> {
                    _notificationBotForm.value = _notificationBotForm.value.copy(
                        isBusy = false, status = res.status,
                        errorFeedback = res.reason, statusFeedback = ""
                    )
                }
                else -> _notificationBotForm.value = _notificationBotForm.value.copy(isBusy = false)
            }
            refreshSystemAndBotState(rescanGallery = false)
        }
    }

    fun verifyNotificationBotTarget() {
        val current = _notificationBotForm.value
        if (current.isBusy) return
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            _notificationBotForm.value = current.copy(
                isBusy = true, errorFeedback = null,
                statusFeedback = tr("Memverifikasi tujuan & mengirim pesan tes Bot Notifikasi...", "Verifying the destination & sending a Notification Bot test message...")
            )
            when (val res = locator.pairingManager.verifyConfiguredTarget(
                rawToken = current.tokenInput,
                rawTargetChatId = current.targetChatIdInput,
                role = BotRole.NOTIFICATION
            )) {
                is com.example.network.PairingStepResult.TargetVerifiedSuccess -> {
                    _notificationBotForm.value = _notificationBotForm.value.copy(
                        isBusy = false,
                        tokenInput = res.config.token,
                        targetChatIdInput = res.config.verifiedChatId.toString(),
                        status = BotConfigStatus.BERHASIL,
                        validatedBotUsername = res.config.botUsername,
                        statusFeedback = res.statusNote,
                        errorFeedback = null
                    )
                    locator.logger.log(
                        level = "SUCCESS", category = "PAIRING",
                        title = "Bot Notifikasi Terverifikasi (BERHASIL)",
                        message = "Bot @${res.config.botUsername} → Tujuan ID ${res.config.verifiedChatId} (${res.config.verifiedChatTitle})"
                    )
                    com.example.notification.NotificationForwarder.enqueueDrain(appContext)
                    refreshSystemAndBotState(rescanGallery = false)
                    postMessage(tr("Bot Notifikasi berhasil diverifikasi!", "Notification Bot verified successfully!"))
                }
                is com.example.network.PairingStepResult.ValidationFailed -> {
                    _notificationBotForm.value = _notificationBotForm.value.copy(
                        isBusy = false, status = res.status,
                        errorFeedback = res.reason, statusFeedback = ""
                    )
                    refreshSystemAndBotState(rescanGallery = false)
                    postMessage(res.reason)
                }
                else -> {
                    _notificationBotForm.value = _notificationBotForm.value.copy(isBusy = false)
                    refreshSystemAndBotState(rescanGallery = false)
                }
            }
        }
    }

    fun disconnectNotificationBot() {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            locator.tokenStore.clearNotificationBotConfig()
            com.example.notification.NotificationForwarder.clearQueue(appContext)
            _notificationBotForm.value = createInitialBotForm(BotRole.NOTIFICATION)
            locator.logger.log(
                "WARN", "PAIRING", "Bot Notifikasi Diputuskan",
                "Token, tujuan, dan antrean notifikasi dihapus."
            )
            refreshSystemAndBotState(rescanGallery = false)
            postMessage(tr("Konfigurasi Bot Notifikasi telah dihapus dengan aman.", "Notification Bot configuration deleted securely."))
        }
    }

    fun setNotificationForwardingEnabled(enabled: Boolean) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            locator.preferences.setNotificationForwardingEnabled(enabled)
            if (enabled) {
                com.example.notification.NotificationForwardingListener
                    .requestRebindIfEnabled(appContext)
                com.example.notification.NotificationForwarder.enqueueDrain(appContext)
            } else {
                com.example.notification.NotificationForwarder.cancelDrain(appContext)
            }
            _notificationListenerAccessGranted.value =
                com.example.notification.NotificationForwardingListener.isAccessGranted(appContext)
        }
    }

    fun setNotificationSelectedPackages(packages: Set<String>) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            locator.preferences.setNotificationSelectedPackages(packages)
        }
    }

    fun setNotificationKeywords(include: String, exclude: String) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            locator.preferences.setNotificationKeywords(include, exclude)
        }
    }

    fun setNotificationEmergencyStopped(stopped: Boolean) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            locator.preferences.setNotificationEmergencyStopped(stopped)
            if (stopped) {
                com.example.notification.NotificationForwarder.clearQueue(appContext)
                postMessage(tr("Penerusan notifikasi dihentikan darurat dan antrean dikosongkan.", "Notification forwarding emergency-stopped and the queue cleared."))
            }
        }
    }

    fun clearNotificationQueue() {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            com.example.notification.NotificationForwarder.clearQueue(appContext)
            postMessage(tr("Antrean notifikasi dikosongkan.", "Notification queue cleared."))
        }
    }

    fun refreshNotificationListenerAccess() {
        _notificationListenerAccessGranted.value =
            com.example.notification.NotificationForwardingListener.isAccessGranted(appContext)
    }


    fun disconnectBot(isForBackupBot: Boolean) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            if (isForBackupBot) {
                locator.tokenStore.clearBackupBotConfig()
                _backupBotForm.value = createInitialBotForm(isBackupBot = true)
                locator.logger.log("WARN", "PAIRING", "Backup Bot Diputuskan", "Token dan tujuan dihapus dari penyimpanan terenkripsi.")
            } else {
                locator.tokenStore.clearLoggingBotConfig()
                _loggingBotForm.value = createInitialBotForm(isBackupBot = false)
                locator.logger.log("WARN", "PAIRING", "Logging Bot Diputuskan", "Token dan Group ID dihapus dari penyimpanan terenkripsi.")
            }
            refreshSystemAndBotState()
            postMessage(tr("Konfigurasi bot telah dihapus dengan aman.", "Bot configuration deleted securely."))
        }
    }

    companion object {
        /** Jeda scan galeri penuh setelah resume pertama (pengaman ANR). */
        const val FIRST_RESUME_FULL_SCAN_DELAY_MS = 5_000L

        /** Lingkaran tanggal: sebagian -> lengkapi, penuh -> lepas tanggal itu saja. */
        internal fun toggleDateSelectionIds(
            current: Set<String>,
            itemIds: List<String>
        ): Set<String> {
            val dateIds = itemIds.toCollection(LinkedHashSet())
            if (dateIds.isEmpty()) return current
            return if (dateIds.all { it in current }) {
                current - dateIds
            } else {
                current + dateIds
            }
        }

        /**
         * Pisahkan target sembunyi massal: lagu diputar/antre (id ATAU
         * kunci koleksi sama dengan antrean) dilewati, ID snapshot yang
         * tidak teresolusi dicatat apa adanya. Kunci hasil unik berurutan
         * agar hitungan pesan jujur per file, bukan per duplikat.
         */
        internal fun planHideSelected(
            snapshotIds: Set<String>,
            targets: List<BackupItemEntity>,
            queuedIds: Set<String>,
            queuedKeys: Set<String>
        ): HideSelectedPlan {
            val distinctTargets = targets.distinctBy { it.id }
            val skipped = distinctTargets.filter { item ->
                item.id in queuedIds ||
                    com.example.data.db.collectionItemKey(item) in queuedKeys
            }
            val skippedIds = skipped.mapTo(HashSet()) { it.id }
            val toHide = distinctTargets.filter { it.id !in skippedIds }
            return HideSelectedPlan(
                toHide = toHide,
                skippedPlayingOrQueued = skipped,
                unresolvedIds = snapshotIds - distinctTargets.mapTo(HashSet()) { it.id },
                hiddenKeys = toHide
                    .map { com.example.data.db.collectionItemKey(it) }
                    .distinct(),
                skippedKeys = skipped
                    .map { com.example.data.db.collectionItemKey(it) }
                    .distinct()
            )
        }

        /** Kunci yang benar-benar baru disisipkan batch ini (token Urungkan). */
        internal fun newlyInsertedHiddenKeys(
            hiddenKeys: List<String>,
            existingHiddenKeys: Set<String>
        ): List<String> = hiddenKeys.filter { it !in existingHiddenKeys }

        /** Pilihan sesudah sembunyi: hanya ID tersembunyi yang keluar. */
        internal fun selectionAfterHide(
            current: Set<String>,
            hiddenIds: Set<String>
        ): Set<String> = current - hiddenIds

        /** Baris pemenang merge: prioritas status, seri dimenangkan yang punya salinan Downloads. */
        private fun preferredOver(
            item: BackupItemEntity,
            existing: BackupItemEntity
        ): Boolean {
            val itemPriority = statusPriority(item.status)
            val existingPriority = statusPriority(existing.status)
            if (itemPriority != existingPriority) return itemPriority > existingPriority
            return !item.restoredPath.isNullOrBlank() && existing.restoredPath.isNullOrBlank()
        }

        private fun statusPriority(status: String): Int = when (status) {
            com.example.data.db.JobStatus.COMPLETED.name,
            com.example.data.db.JobStatus.RESTORED.name,
            com.example.data.db.JobStatus.RESTORING.name -> 3

            com.example.data.db.JobStatus.WAITING.name,
            com.example.data.db.JobStatus.UPLOADING.name,
            com.example.data.db.JobStatus.DOWNLOADING.name,
            com.example.data.db.JobStatus.ASSEMBLING.name,
            com.example.data.db.JobStatus.VERIFYING.name,
            com.example.data.db.JobStatus.PARTIAL.name,
            com.example.data.db.JobStatus.PAUSED.name,
            com.example.data.db.JobStatus.QUEUED.name,
            com.example.data.db.JobStatus.DISCOVERED.name,
            com.example.data.db.JobStatus.WAITING_NETWORK.name,
            com.example.data.db.JobStatus.RETRY_WAIT.name,
            com.example.data.db.JobStatus.FAILED_RETRYABLE.name,
            com.example.data.db.JobStatus.FAILED.name -> 2

            else -> 1
        }

        /**
         * Menggabungkan seluruh file di perangkat (walau belum di-backup) dengan data backup di database,
         * menetapkan status visual (Centang Hijau / Jam Oranye / Awan Biru), serta mengurutkan dari
         * yang terbaru hingga terlama (default) persis seperti tata letak Galeri bawaan.
         */
        fun mergeFilterAndSortCollectionItems(
            dbItems: List<BackupItemEntity>,
            deviceCandidates: List<com.example.backup.MediaCandidateSummary>,
            tab: CollectionTab,
            query: String,
            sort: SortOption,
            deletedHiddenUris: Set<String> = emptySet(),
            deletedLocalOnlyUris: Set<String> = emptySet(),
            favoriteItemKeys: Set<String> = emptySet(),
            openFolderItemKeys: Set<String>? = null,
            hiddenItemKeys: Set<String> = emptySet(),
            hiddenOnly: Boolean = false
        ): List<BackupItemEntity> {
            val visibleDbItems = dbItems.filter { it.sourceUri !in deletedHiddenUris }
            val dbByUri = LinkedHashMap<String, BackupItemEntity>()
            val dbByNameAndSize = LinkedHashMap<String, BackupItemEntity>()

            for (item in visibleDbItems) {
                val existingUri = dbByUri[item.sourceUri]
                if (existingUri == null || preferredOver(item, existingUri)) {
                    dbByUri[item.sourceUri] = item
                }
                val nameSizeKey = "${item.displayName.lowercase()}_${item.sizeBytes}"
                val existingKey = dbByNameAndSize[nameSizeKey]
                if (existingKey == null || preferredOver(item, existingKey)) {
                    dbByNameAndSize[nameSizeKey] = item
                }
            }

            val mergedById = LinkedHashMap<String, BackupItemEntity>()
            val keyToMergedId = LinkedHashMap<String, String>()

            fun tryAddOrUpdateItem(item: BackupItemEntity) {
                val nameSizeKey = if (item.displayName.isNotBlank() && item.sizeBytes > 0L) {
                    "${item.displayName.lowercase()}_${item.sizeBytes}"
                } else null

                val hashKey = if (item.sha256.isNotBlank() && item.sizeBytes > 0L) {
                    "${item.sha256}_${item.sizeBytes}"
                } else null

                val existingId = (hashKey?.let { keyToMergedId[it] }) ?: (nameSizeKey?.let { keyToMergedId[it] })
                if (existingId != null) {
                    val existingItem = mergedById[existingId]
                    if (existingItem != null) {
                        if (preferredOver(item, existingItem)) {
                            mergedById.remove(existingId)
                            mergedById[item.id] = item
                            nameSizeKey?.let { keyToMergedId[it] = item.id }
                            hashKey?.let { keyToMergedId[it] = item.id }
                        }
                        return
                    }
                }

                mergedById[item.id] = item
                nameSizeKey?.let { keyToMergedId[it] = item.id }
                hashKey?.let { keyToMergedId[it] = item.id }
            }

            val uniqueCandidates = deviceCandidates.distinctBy { candidate ->
                if (candidate.sizeBytes > 0L && candidate.displayName.isNotBlank()) {
                    "${candidate.displayName.lowercase()}_${candidate.sizeBytes}"
                } else {
                    candidate.uri.toString()
                }
            }

            // 1. Proses seluruh file perangkat unik agar tata letak sama persis seperti membuka Galeri
            for (candidate in uniqueCandidates) {
                val uriStr = candidate.uri.toString()
                if (uriStr in deletedHiddenUris || uriStr in deletedLocalOnlyUris) {
                    continue
                }
                val nameSizeKey = "${candidate.displayName.lowercase()}_${candidate.sizeBytes}"
                val matchedDb = dbByUri[uriStr] ?: dbByNameAndSize[nameSizeKey]

                if (matchedDb != null) {
                    val effectiveCreated = if (candidate.dateAddedMillis > 0L) {
                        if (matchedDb.createdAt in 1L until candidate.dateAddedMillis) {
                            matchedDb.createdAt
                        } else {
                            candidate.dateAddedMillis
                        }
                    } else {
                        matchedDb.createdAt
                    }
                    val resolvedDescriptor = com.example.backup.UniversalFileFormatResolver.resolve(
                        rawFileName = matchedDb.displayName,
                        reportedMimeType = matchedDb.mimeType
                    )
                    val resolvedCategory = if (resolvedDescriptor.backupCategory == com.example.data.db.BackupCategory.MUSIC) {
                        com.example.data.db.BackupCategory.MUSIC.name
                    } else {
                        matchedDb.category
                    }
                    val liveSourceUri = if (
                        !matchedDb.sourceUri.startsWith("deleted_local://") &&
                        matchedDb.sourceUri !in deletedLocalOnlyUris &&
                        uriStr.isNotBlank()
                    ) {
                        uriStr
                    } else {
                        matchedDb.sourceUri
                    }
                    tryAddOrUpdateItem(
                        matchedDb.copy(
                            sourceUri = liveSourceUri,
                            category = resolvedCategory,
                            createdAt = effectiveCreated
                        )
                    )
                } else {
                    val descriptor = com.example.backup.UniversalFileFormatResolver.resolve(
                        rawFileName = candidate.displayName,
                        reportedMimeType = candidate.mimeType
                    )
                    val syntheticId = "device_${candidate.displayName.lowercase().hashCode().toUInt().toString(16)}_${candidate.sizeBytes}"
                    val ts = if (candidate.dateAddedMillis > 0L) candidate.dateAddedMillis else 0L
                    tryAddOrUpdateItem(
                        BackupItemEntity(
                            id = syntheticId,
                            sourceUri = uriStr,
                            displayName = descriptor.preservedFileName,
                            mimeType = descriptor.resolvedMimeType,
                            category = descriptor.backupCategory.name,
                            sizeBytes = candidate.sizeBytes,
                            sha256 = "",
                            status = com.example.data.db.JobStatus.NOT_BACKED_UP.name,
                            totalParts = 1,
                            uploadedParts = 0,
                            uploadedBytes = 0L,
                            botId = 0L,
                            targetChatId = 0L,
                            createdAt = ts,
                            updatedAt = ts,
                            backedUpAt = null
                        )
                    )
                }
            }

            // 2. Tambahkan juga item dari database yang tidak ada lagi di perangkat lokal (misal sudah dihapus dari memori HP tapi masih ada di backup Telegram)
            for (dbItem in visibleDbItems) {
                // Jika daftar kandidat perangkat aktif tersedia namun item DB ini berstatus NOT_BACKED_UP (belum pernah di-backup ke cloud)
                // dan sudah tidak ada di daftar file perangkat, abaikan agar file yang baru dihapus dari HP tidak muncul tiba-tiba di atas Koleksi.
                if (
                    uniqueCandidates.isNotEmpty() &&
                    dbItem.backedUpAt == null &&
                    dbItem.uploadedParts == 0 &&
                    (
                        dbItem.status == com.example.data.db.JobStatus.NOT_BACKED_UP.name ||
                            (dbItem.status == com.example.data.db.JobStatus.FAILED_PERMANENT.name &&
                                dbItem.lastError?.contains("dihapus", ignoreCase = true) == true)
                        )
                ) {
                    continue
                }
                val resolvedDescriptor = com.example.backup.UniversalFileFormatResolver.resolve(
                    rawFileName = dbItem.displayName,
                    reportedMimeType = dbItem.mimeType
                )
                val resolvedCategory = if (resolvedDescriptor.backupCategory == com.example.data.db.BackupCategory.MUSIC) {
                    com.example.data.db.BackupCategory.MUSIC.name
                } else {
                    dbItem.category
                }
                tryAddOrUpdateItem(dbItem.copy(category = resolvedCategory))
            }

            // Gerbang file tersembunyi: satu titik sebelum pengelompokan
            // media/tab/pencarian, jadi semua tab, pencarian, sampul
            // folder, dan antrean musik konsisten. hiddenOnly membalik
            // gerbang untuk daftar brankas.
            val rawMerged = mergedById.values.filter { item ->
                !com.example.backup.MediaDetectionAndScanner.isThumbnailOrCameraArtifact(item.displayName, item.sourceUri) &&
                    if (hiddenOnly) {
                        com.example.data.db.collectionItemKey(item) in hiddenItemKeys
                    } else {
                        com.example.data.db.collectionItemKey(item) !in hiddenItemKeys
                    }
            }
            val mediaGroups = LinkedHashMap<String, MutableList<BackupItemEntity>>()
            val allMerged = ArrayList<BackupItemEntity>(rawMerged.size)
            for (item in rawMerged) {
                val isPhotoOrVideo = item.category == com.example.data.db.BackupCategory.PHOTO.name ||
                    item.category == com.example.data.db.BackupCategory.VIDEO.name
                if (isPhotoOrVideo && !item.allowDuplicateOverride && item.displayName.isNotBlank()) {
                    val key = item.displayName.trim().lowercase()
                    mediaGroups.getOrPut(key) { mutableListOf() }.add(item)
                } else {
                    allMerged.add(item)
                }
            }
            for ((_, group) in mediaGroups) {
                if (group.size == 1) {
                    allMerged.add(group[0])
                } else {
                    val bestItem = group.maxWithOrNull(
                        compareBy<BackupItemEntity> { statusPriority(it.status) }
                            .thenBy { it.sizeBytes }
                            .thenBy { it.createdAt }
                    ) ?: group[0]
                    allMerged.add(bestItem)
                }
            }

            val byTab = when (tab) {
                CollectionTab.ALL -> allMerged
                CollectionTab.PHOTO -> allMerged.filter { it.category == "PHOTO" }
                CollectionTab.VIDEO -> allMerged.filter { it.category == "VIDEO" }
                CollectionTab.FILE -> allMerged.filter { it.category == "FILE" }
                CollectionTab.MUSIC -> allMerged.filter { it.category == "MUSIC" }
                // Love: hanya file bertanda love. Antrean musik mengikuti
                // daftar yang tampil, jadi memutar dari Love/Folder hanya
                // mengantre musik di kelompok itu.
                CollectionTab.LOVE -> allMerged.filter {
                    com.example.data.db.collectionItemKey(it) in favoriteItemKeys
                }
                // Folder belum dibuka: layar menampilkan daftar folder,
                // bukan item. Folder terbuka: hanya isi folder itu.
                CollectionTab.FOLDER -> if (openFolderItemKeys == null) {
                    emptyList()
                } else {
                    allMerged.filter {
                        com.example.data.db.collectionItemKey(it) in openFolderItemKeys
                    }
                }
            }

            val bySearch = if (query.isBlank()) {
                byTab
            } else {
                val q = query.trim().removePrefix(".")
                byTab.filter { item ->
                    if (item.displayName.contains(q, ignoreCase = true) ||
                        item.sha256.contains(q, ignoreCase = true) ||
                        item.mimeType.contains(q, ignoreCase = true)
                    ) {
                        true
                    } else {
                        val descriptor = com.example.backup.UniversalFileFormatResolver.resolve(
                            rawFileName = item.displayName,
                            reportedMimeType = item.mimeType
                        )
                        descriptor.extension.equals(q, ignoreCase = true) ||
                            descriptor.badgeText.contains(q, ignoreCase = true) ||
                            descriptor.formatFamily.displayLabel.contains(q, ignoreCase = true)
                    }
                }
            }

            return when (sort) {
                SortOption.NEWEST -> bySearch.sortedWith(
                    compareByDescending<BackupItemEntity> {
                        if (it.createdAt > 0L) it.createdAt else (it.backedUpAt ?: it.updatedAt)
                    }.thenByDescending { it.id }
                )
                SortOption.OLDEST -> bySearch.sortedWith(
                    compareBy<BackupItemEntity> {
                        if (it.createdAt > 0L) it.createdAt else (it.backedUpAt ?: it.updatedAt)
                    }.thenBy { it.id }
                )
                SortOption.SIZE_DESC -> bySearch.sortedByDescending { it.sizeBytes }
                SortOption.SIZE_ASC -> bySearch.sortedBy { it.sizeBytes }
                SortOption.NAME_ASC -> bySearch.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.displayName })
            }
        }

        private const val MAX_RECENT_COMPLETED_ACTIVITY_ITEMS = 100

        private val ACTIVITY_ALWAYS_VISIBLE_STATUSES = setOf(
            com.example.data.db.JobStatus.NOT_BACKED_UP.name,
            com.example.data.db.JobStatus.DISCOVERED.name,
            com.example.data.db.JobStatus.WAITING.name,
            com.example.data.db.JobStatus.QUEUED.name,
            com.example.data.db.JobStatus.WAITING_NETWORK.name,
            com.example.data.db.JobStatus.UPLOADING.name,
            com.example.data.db.JobStatus.DOWNLOADING.name,
            com.example.data.db.JobStatus.ASSEMBLING.name,
            com.example.data.db.JobStatus.PARTIAL.name,
            com.example.data.db.JobStatus.PAUSED.name,
            com.example.data.db.JobStatus.VERIFYING.name,
            com.example.data.db.JobStatus.RESTORING.name,
            // RETRY_WAIT dihitung antrean oleh observeQueuedCount, jadi
            // tidak boleh diperlakukan riwayat yang bisa dibersihkan /
            // di-dismiss: itu membuat "1 Antre" hantu tanpa item terlihat
            // di Aktivitas. Ia tetap tampil di Antrean Menunggu sampai
            // jadwalnya jalan, diulang manual, atau dibatalkan.
            com.example.data.db.JobStatus.RETRY_WAIT.name,
            // FAILED_RETRYABLE memang bukan antrean, tetapi bukan
            // riwayat juga: ia dipulihkan berkala dan tombol ulangnya
            // harus tetap terjangkau. Membersihkan/menyembunyikannya
            // sebagai riwayat membuat pekerjaan yang masih bisa
            // berjalan hilang dari Aktivitas tanpa cara mengaksi.
            com.example.data.db.JobStatus.FAILED_RETRYABLE.name
        )

        private fun isTerminalOrHistoryActivityItem(item: BackupItemEntity): Boolean {
            if (item.status in ACTIVITY_ALWAYS_VISIBLE_STATUSES) return false
            return item.status in setOf(
                com.example.data.db.JobStatus.COMPLETED.name,
                com.example.data.db.JobStatus.RESTORED.name,
                com.example.data.db.JobStatus.FAILED.name,
                com.example.data.db.JobStatus.FAILED_PERMANENT.name,
                com.example.data.db.JobStatus.CANCELED.name
            )
        }

        fun filterItemsForTransferActivity(
            items: List<BackupItemEntity>,
            activeTransferIds: Set<String> = emptySet(),
            clearedBeforeMillis: Long = 0L,
            dismissedItemKeys: Set<String> = emptySet(),
            maxRecentCompleted: Int = MAX_RECENT_COMPLETED_ACTIVITY_ITEMS,
            hiddenItemKeys: Set<String> = emptySet()
        ): List<BackupItemEntity> {
            // Cermin persis pengecualian observeQueuedCount: baris antrean
            // normal yang kontennya (hash+ukuran) atau URI+ukurannya sudah
            // COMPLETED/RESTORED/RESTORING adalah duplikat basi, bukan
            // antrean. Ia tidak dihitung Beranda dan tidak boleh tampil
            // sebagai Antrean Menunggu di Aktivitas (baris selesainya yang
            // tampil; baris basi dibersihkan deduplicateQueueItemsIfNeeded).
            // Sebaliknya baris antrean yang TIDAK memenuhi pengecualian ini
            // (mis. ukuran berubah / hash belum terisi) tetap dihitung dan
            // wajib terlihat: kunci distinctForActivity tidak membiarkannya
            // tertutup baris selesai ber-URI sama.
            val completedAnchors = items.filter { item ->
                item.status == com.example.data.db.JobStatus.COMPLETED.name ||
                    item.status == com.example.data.db.JobStatus.RESTORED.name ||
                    item.status == com.example.data.db.JobStatus.RESTORING.name
            }
            val anchorsByHashSize = completedAnchors
                .filter { it.sha256.isNotBlank() }
                .groupBy { "${it.sha256}:${it.sizeBytes}" }
            val anchorsBySourceUri = completedAnchors
                .filter { it.sourceUri.isNotBlank() }
                .groupBy { it.sourceUri }
            val withoutStaleQueueDuplicates = if (completedAnchors.isEmpty()) {
                items
            } else {
                items.filterNot { item ->
                    item.isQueuedBackupWork && !item.allowDuplicateOverride && (
                        (item.sha256.isNotBlank() &&
                            anchorsByHashSize["${item.sha256}:${item.sizeBytes}"]
                                .orEmpty().any { it.id != item.id }) ||
                            (item.sourceUri.isNotBlank() &&
                                anchorsBySourceUri[item.sourceUri].orEmpty().any { anchor ->
                                    anchor.id != item.id &&
                                        anchor.sizeBytes == item.sizeBytes &&
                                        (item.sha256.isBlank() || anchor.sha256.isBlank() ||
                                            anchor.sha256 == item.sha256)
                                })
                        )
                }
            }

            val deduplicated = withoutStaleQueueDuplicates.distinctForActivity()

            val nonCompleted = ArrayList<BackupItemEntity>()
            val completedHistory = ArrayList<BackupItemEntity>()

            for (item in deduplicated) {
                val isActivelyTransferring = item.id in activeTransferIds
                val isHistoryItem = !isActivelyTransferring && isTerminalOrHistoryActivityItem(item)
                if (isHistoryItem) {
                    val eventTs = maxOf(item.updatedAt, item.backedUpAt ?: 0L)
                    if (clearedBeforeMillis > 0L && eventTs <= clearedBeforeMillis) {
                        continue
                    }
                    if ("${item.id}@${item.updatedAt}" in dismissedItemKeys) {
                        continue
                    }
                }

                // File tersembunyi: riwayat selesai/terminal hilang penuh;
                // pekerjaan aktif/antre tetap tampil agar tidak jadi
                // antrean hantu, tetapi namanya generik.
                val isHidden = com.example.data.db.collectionItemKey(item) in hiddenItemKeys
                if (isHidden && isHistoryItem) {
                    continue
                }
                val displayItem = if (isHidden) {
                    item.copy(displayName = tr("File tersembunyi", "Hidden file"))
                } else {
                    item
                }
                val isCompletedStatus = !isActivelyTransferring && (
                    item.status == com.example.data.db.JobStatus.COMPLETED.name ||
                        item.status == com.example.data.db.JobStatus.RESTORED.name
                    )
                if (isCompletedStatus) {
                    completedHistory.add(displayItem)
                } else {
                    nonCompleted.add(displayItem)
                }
            }

            val boundedCompleted = completedHistory
                .sortedByDescending { maxOf(it.updatedAt, it.backedUpAt ?: 0L) }
                .take(maxRecentCompleted.coerceAtLeast(0))

            return buildList(nonCompleted.size + boundedCompleted.size) {
                addAll(nonCompleted)
                addAll(boundedCompleted)
            }
        }
    }

    override fun onCleared() {
        if (locator.isOrchestratorInitialized) {
            val activeMusicId = if (locator.isMusicEngineInitialized) {
                locator.musicEngine.currentItemId()
            } else null
            locator.orchestrator.cancelAllUserPreviewPreparationsExcept(activeMusicId)
        }
        super.onCleared()
    }
}
