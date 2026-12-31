package com.example.media

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.example.backup.BackupAndRestoreOrchestrator
import com.example.backup.ProgressiveTelegramDataSource
import com.example.data.db.BackupItemEntity
import com.example.ui.InAppMediaPreviewState
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class MusicRepeatMode {
    QUEUE, REPEAT_QUEUE, REPEAT_ONE, SINGLE;
    fun next(): MusicRepeatMode = entries[(ordinal + 1) % entries.size]
}

/** Pilihan Sumber Putar pengguna. Efektifnya bisa sementara lokal saat offline. */
enum class MusicSourceMode { LOCAL, CLOUD, BOTH }

internal fun effectiveMusicSourceMode(choice: MusicSourceMode, isOnline: Boolean): MusicSourceMode =
    if (!isOnline) MusicSourceMode.LOCAL else choice

internal fun isCloudBackedMusicItem(item: BackupItemEntity): Boolean =
    item.totalParts > 0 && item.uploadedParts >= item.totalParts

/**
 * Definisi Sumber Putar menurut status lagu (Far):
 * Cloud saja = HANYA status Cloud (ter-backup penuh, tanpa file lokal);
 * Lokal = file lokal tersedia (status Lokal maupun Lokal+Cloud);
 * Keduanya = semua. Lagu Lokal+Cloud TIDAK masuk Cloud saja.
 */
internal fun isCloudOnlyMusicItem(item: BackupItemEntity, localAvailable: Boolean): Boolean =
    isCloudBackedMusicItem(item) && !localAvailable

/**
 * Hasil scan lagu berikutnya yang dihitung di depan (mode Lokal/Cloud).
 * Kunci invalidasinya seluruh keadaan yang menentukan hasil scan:
 * antrean, posisi/lagu aktif, acak + siklusnya, mode ulang, sumber
 * efektif, dan status online. [resolved] false berarti kandidat belum
 * bisa ditentukan tanpa efek samping (siklus acak habis dan harus
 * diacak ulang) — ketukan Next memakai scan biasa saat itu juga.
 */
internal data class PrecomputedNextTrack(
    val queueIds: List<String>,
    val currentIndex: Int,
    val activeId: String?,
    val shuffleEnabled: Boolean,
    val shuffleOrderIds: List<String>,
    val repeatMode: MusicRepeatMode,
    val effectiveSourceMode: MusicSourceMode,
    val isOnline: Boolean,
    val candidateIndex: Int?,
    val resolved: Boolean
)

internal fun precomputedNextMatches(
    precomputed: PrecomputedNextTrack?,
    queueIds: List<String>,
    currentIndex: Int,
    activeId: String?,
    shuffleEnabled: Boolean,
    shuffleOrderIds: List<String>,
    repeatMode: MusicRepeatMode,
    effectiveSourceMode: MusicSourceMode,
    isOnline: Boolean
): Boolean = precomputed != null &&
    precomputed.queueIds == queueIds &&
    precomputed.currentIndex == currentIndex &&
    precomputed.activeId == activeId &&
    precomputed.shuffleEnabled == shuffleEnabled &&
    precomputed.shuffleOrderIds == shuffleOrderIds &&
    precomputed.repeatMode == repeatMode &&
    precomputed.effectiveSourceMode == effectiveSourceMode &&
    precomputed.isOnline == isOnline

/** Batas variabel SQLite aman untuk query IN restore antrean. */
internal const val RESTORE_QUEUE_QUERY_CHUNK = 900

/** Urutkan hasil query id mengikuti urutan antrean tersimpan; id hilang dilewati. */
internal fun reorderRestoredQueue(
    queueIds: List<String>,
    items: List<BackupItemEntity>
): List<BackupItemEntity> {
    val byId = items.associateBy { it.id }
    return queueIds.mapNotNull { byId[it] }
}

/** Snapshot penghapusan antrean untuk Urungkan. */
data class RemovedQueueItem(
    val item: BackupItemEntity,
    val queueIndex: Int,
    val shuffleIndex: Int
)

data class BackgroundMusicState(
    val activeItem: BackupItemEntity? = null,
    val previewState: InAppMediaPreviewState? = null,
    val queue: List<BackupItemEntity> = emptyList(),
    val currentIndex: Int = -1,
    val autoAdvanceEnabled: Boolean = true,
    val repeatMode: MusicRepeatMode = MusicRepeatMode.QUEUE,
    val sourceMode: MusicSourceMode = MusicSourceMode.BOTH,
    val isOnline: Boolean = true,
    val shuffleEnabled: Boolean = false,
    val shuffleOrderIds: List<String> = emptyList(),
    val isPlaying: Boolean = false,
    val isPreparing: Boolean = false,
    val isBuffering: Boolean = false,
    val hasPrevious: Boolean = false,
    val hasNext: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val bufferedFraction: Float = 0f,
    val coverPalette: CoverThemePalette = CoverColorExtractor.DefaultPalette,
    val errorMessage: String? = null
) {
    val hasActiveSession: Boolean get() = activeItem != null
    val effectiveSourceMode: MusicSourceMode
        get() = effectiveMusicSourceMode(sourceMode, isOnline)
    /** Pilihan awal bukan lokal, tetapi jaringan hilang: lokal hanya sementara. */
    val sourceTemporaryLocal: Boolean
        get() = !isOnline && sourceMode != MusicSourceMode.LOCAL
    val queuePositionLabel: String?
        get() = if (queue.isNotEmpty() && currentIndex in queue.indices) {
            val pos = if (shuffleEnabled && shuffleOrderIds.isNotEmpty()) {
                shuffleOrderIds.indexOf(activeItem?.id).takeIf { it >= 0 } ?: currentIndex
            } else currentIndex
            "${pos + 1} / ${queue.size}"
        } else null

    /**
     * Urutan yang ditampilkan di panel Antrian. Shuffle nyala: siklus
     * acak yang sudah ditentukan mesin dalam siklus penuh; lagu
     * aktif di posisi siklusnya, berikutnya ada di bawahnya.
     * Shuffle mati: urutan antrean biasa.
     */
    val displayQueue: List<BackupItemEntity>
        get() {
            if (!shuffleEnabled || shuffleOrderIds.isEmpty() || queue.isEmpty()) return queue
            val byId = queue.associateBy { it.id }
            val ordered = shuffleOrderIds.mapNotNull { byId[it] }
            // Siklus penuh tanpa rotasi: nomor baris = posisi siklus,
            // baris di atas lagu aktif = sudah diputar (redup di UI),
            // di bawahnya = berikutnya yang sebenarnya.
            return if (ordered.size == queue.size) ordered else queue
        }
}

/**
 * Durasi yang masuk akal untuk seekbar. Header file lawas/rusak dapat
 * mengklaim durasi jauh lebih besar dari isi sebenarnya (mis. header
 * Info MP3 menyebut 279 detik padahal file terpotong dan isinya hanya
 * ~83 detik). Bila durasi laporan > 1,5x estimasi dari ukuran berkas
 * dan bitrate, estimasi (+margin 10%) yang dipakai.
 */
internal fun saneAudioDurationMs(reportedMs: Long, sizeBytes: Long, bitrateBps: Int): Long {
    if (reportedMs <= 0L || sizeBytes <= 0L || bitrateBps <= 0) return reportedMs.coerceAtLeast(0L)
    val estimatedMs = sizeBytes * 8_000L / bitrateBps
    if (estimatedMs <= 0L) return reportedMs
    return if (reportedMs > estimatedMs * 3L / 2L) estimatedMs * 11L / 10L else reportedMs
}

/**
 * Error decoder/extractor pada file rusak/terpotong (mis. "invalid
 * backstep" MP3 lawas) tidak boleh menghentikan pemutaran dalam diam:
 * lagu dianggap selesai dan antrean lanjut. Error IO hanya diperlakukan
 * sama bila lagu sudah berjalan cukup jauh (EOF prematur), agar
 * gangguan jaringan di awal lagu tetap memakai jalur error biasa.
 */
internal fun shouldAdvanceOnPlayerError(errorCode: Int, positionMs: Long): Boolean =
    when (errorCode) {
        PlaybackException.ERROR_CODE_DECODING_FAILED,
        PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
        PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES,
        PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
        PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
        PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED,
        PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED -> true
        PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
        PlaybackException.ERROR_CODE_IO_INVALID_HTTP_CONTENT_TYPE,
        PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
        PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
        PlaybackException.ERROR_CODE_IO_NO_PERMISSION,
        PlaybackException.ERROR_CODE_IO_CLEARTEXT_NOT_PERMITTED,
        PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE -> positionMs > 10_000L
        else -> positionMs > 10_000L
    }

/**
 * EOF prematur: posisi sudah mencapai durasi masuk akal dan tidak ada
 * data terbuffer di depan posisi, tetapi player belum STATE_ENDED
 * (header mengklaim durasi lebih panjang dari isi file).
 */
internal fun isPrematureAudioEnd(positionMs: Long, saneDurationMs: Long, bufferedPositionMs: Long): Boolean =
    saneDurationMs > 5_000L &&
        positionMs > 5_000L &&
        positionMs >= saneDurationMs - 400L &&
        bufferedPositionMs <= positionMs + 1_500L

/**
 * Clock bisu file lawas/rusak: isi file sebenarnya sudah habis
 * (mis. frame MP3 terakhir di ~83 detik) tetapi header mengklaim
 * durasi jauh lebih panjang, sehingga ExoPlayer tidak pernah
 * STATE_ENDED dan tidak melempar error — posisi terus maju dalam
 * diam melewati data terbuffer terakhir. Posisi yang sudah jauh
 * melewati bufferedPosition saat benar-benar bermain adalah bukti
 * tidak ada lagi audio yang dirender, apa pun durasi header-nya.
 * Intro pelan yang sehat tidak terpengaruh karena data terbuffer
 * selalu berada di depan posisi.
 */
internal fun isPositionBeyondBufferedData(positionMs: Long, bufferedPositionMs: Long): Boolean =
    positionMs > 5_000L &&
        bufferedPositionMs > 0L &&
        positionMs > bufferedPositionMs + 3_000L

/**
 * Mesin pemutar musik persisten milik ServiceLocator + MediaSessionService.
 * Bertahan saat dialog pratinjau ditutup, aplikasi ditutup/diswipe, dan saat layar dimatikan,
 * mendukung mode acak (shuffle), auto-advance antrean, sinkronisasi durasi FLAC/progresif,
 * serta ekstraksi palet warna dinamis dari sampul album.
 */
@OptIn(UnstableApi::class)
class BackgroundMusicEngine(
    context: Context,
    private val orchestratorProvider: () -> BackupAndRestoreOrchestrator,
    private val engineScope: CoroutineScope,
    private val onCacheMutated: () -> Unit = {},
    private val randomProvider: Random = Random.Default,
    private val isOnlineProvider: () -> Boolean = {
        com.example.ServiceLocator.getInstance(context.applicationContext)
            .networkPolicyManager.getActiveNetworkSnapshot().isConnected
    }
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    private val repeatPrefs by lazy {
        appContext.getSharedPreferences("music_repeat_mode", Context.MODE_PRIVATE)
    }
    private val sourcePrefs by lazy {
        appContext.getSharedPreferences("music_source_mode", Context.MODE_PRIVATE)
    }
    private val sessionPrefs by lazy {
        appContext.getSharedPreferences("music_session", Context.MODE_PRIVATE)
    }
    @Volatile private var pendingRestoreSeekMs: Long = 0L
    // Posisi restore hanya milik lagu sesi terakhir: bila pengguna
    // langsung next/prev sebelum play, seek tidak boleh bocor ke
    // lagu berikutnya saat media-nya terikat.
    @Volatile private var pendingRestoreSeekItemId: String? = null
    @Volatile private var lastPersistedSessionKey: String = ""
    @Volatile private var lastPersistedPositionMs: Long = -1L
    private val initialSourceMode: MusicSourceMode
        get() = runCatching {
            MusicSourceMode.valueOf(
                sourcePrefs.getString("mode", MusicSourceMode.BOTH.name)
                    ?: MusicSourceMode.BOTH.name
            )
        }.getOrDefault(MusicSourceMode.BOTH)
    private val initialRepeatMode: MusicRepeatMode
        get() = runCatching {
            MusicRepeatMode.valueOf(
                repeatPrefs.getString("mode", MusicRepeatMode.QUEUE.name)
                    ?: MusicRepeatMode.QUEUE.name
            )
        }.getOrDefault(MusicRepeatMode.QUEUE)
    private val _musicState = MutableStateFlow(
        BackgroundMusicState(
            repeatMode = initialRepeatMode,
            sourceMode = initialSourceMode,
            autoAdvanceEnabled = initialRepeatMode != MusicRepeatMode.SINGLE
        )
    )
    val musicState: StateFlow<BackgroundMusicState> = _musicState.asStateFlow()


    private val _previewStateFlow = MutableStateFlow<InAppMediaPreviewState?>(null)
    val previewStateFlow: StateFlow<InAppMediaPreviewState?> = _previewStateFlow.asStateFlow()

    @Volatile
    private var sharedExoPlayer: ExoPlayer? = null

    @Volatile
    private var sessionPlayerWrapper: MusicSessionForwardingPlayer? = null

    @Volatile
    private var currentStreamItemId: String = ""

    @Volatile
    private var activePrepJob: Job? = null

    @Volatile
    private var activeStreamObserverJob: Job? = null

    @Volatile
    private var activeQueueScanJob: Job? = null

    @Volatile
    private var precomputedNext: PrecomputedNextTrack? = null

    @Volatile
    private var precomputeNextJob: Job? = null

    /** Kunci scan yang sedang berjalan, agar notify beruntun tidak me-restart-nya. */
    @Volatile
    private var precomputeScheduledKey: PrecomputedNextTrack? = null

    private val precomputeNextToken = AtomicLong(0L)

    // Cache id antrean per referensi list: notify beruntun tidak
    // membayar map O(n) + banding list O(n) di thread pemanggil.
    @Volatile private var cachedQueueIdsRef: List<BackupItemEntity>? = null
    @Volatile private var cachedQueueIds: List<String> = emptyList()

    private fun queueIdsFor(queue: List<BackupItemEntity>): List<String> {
        if (cachedQueueIdsRef === queue) return cachedQueueIds
        val ids = queue.map { it.id }
        cachedQueueIdsRef = queue
        cachedQueueIds = ids
        return ids
    }

    private val restoreLock = Any()

    @Volatile
    private var restoreJob: Job? = null

    // Ketukan dingin (proses baru bangun, sesi belum pulih) ditahan
    // satu saja agar tidak hilang dan tidak dobel saat restore selesai.
    private val pendingColdToggle = AtomicBoolean(false)
    private val pendingColdNext = AtomicBoolean(false)

    @Volatile
    private var positionTickerJob: Job? = null

    @Volatile
    private var lastNotificationHeartbeatMs: Long = 0L

    @Volatile
    private var consecutiveErrorSkips: Int = 0

    @Volatile
    private var lastProgressPositionMs: Long = -1L

    @Volatile
    private var lastProgressAtElapsedMs: Long = 0L

    @Volatile
    private var stallHandledGeneration: Long = -1L

    @Volatile
    private var silentOverrunSinceElapsedMs: Long = 0L

    @Volatile
    private var silentOverrunBufferedMs: Long = -1L

    @Volatile
    private var cachedLocalFileUri: String = ""

    @Volatile
    private var cachedLocalFileBytes: Long = 0L

    private val playGeneration = AtomicLong(0L)
    private val navScanToken = AtomicLong(0L)

    @Volatile
    private var boundMediaGeneration: Long = -1L

    @Volatile
    private var boundMediaUri: Uri? = null

    @Volatile
    private var lastHandledEndedGeneration: Long = -1L

    @Volatile
    private var currentGenDesiredPlayWhenReady: Boolean = false

    @Volatile
    private var suppressPlayWhenReadyCallback: Boolean = false

    private val queueLock = Any()
    private data class HistoryEntry(val item: BackupItemEntity, val queue: List<BackupItemEntity>)
    private val shuffleBackStack = mutableListOf<HistoryEntry>()
    private val shuffleVisitedIds = mutableSetOf<String>()
    private val shuffleOrderIds = mutableListOf<String>()

    @Volatile
    internal var onRequestStopService: (() -> Unit)? = null

    @Volatile
    internal var onMusicStateChangedListener: ((BackgroundMusicState) -> Unit)? = null

    internal val serviceLaunchRequests = AtomicInteger(0)

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }

    private fun isRobolectric(): Boolean =
        Build.FINGERPRINT.equals("robolectric", ignoreCase = true)

    private fun isOnlineSafe(): Boolean =
        runCatching { isOnlineProvider() }.getOrDefault(true)

    /** Segarkan status jaringan; pilihan awal tidak pernah diubah oleh offline. */
    fun refreshSourceOnlineState(): Boolean {
        val online = isOnlineSafe()
        if (_musicState.value.isOnline != online) {
            updateMusicStateAndNotify { it.copy(isOnline = online) }
        }
        return online
    }

    fun setSourceMode(mode: MusicSourceMode) {
        runCatching { sourcePrefs.edit().putString("mode", mode.name).apply() }
        val online = isOnlineSafe()
        updateMusicStateAndNotify { it.copy(sourceMode = mode, isOnline = online) }
    }

    private fun effectiveSourceModeNow(): MusicSourceMode =
        effectiveMusicSourceMode(_musicState.value.sourceMode, refreshSourceOnlineState())

    private fun isPlayerActivelyRunning(player: ExoPlayer): Boolean {
        if (player.playerError != null) return false
        if (!player.playWhenReady) return false
        if (player.isPlaying) return true
        return (player.playbackState == Player.STATE_BUFFERING || player.playbackState == Player.STATE_READY) &&
            player.playbackSuppressionReason == Player.PLAYBACK_SUPPRESSION_REASON_NONE
    }

    fun getExistingExoPlayer(): ExoPlayer? = sharedExoPlayer

    // Equalizer musik: setelan hanya dari Pengaturan, diterapkan ke sesi audio player.
    // Level disimpan dalam milliBel (100 mB = 1 dB), rentang UI/prefs ±1200 mB
    // (±12 dB, langkah 0,5 dB); nilai lama di luar itu di-clamp. Perangkat yang
    // rentangnya lebih sempit tetap aman karena level di-coerce ke bandLevelRange.
    @Volatile private var eqEnabled: Boolean = false
    @Volatile private var eqBandLevelsMb: List<Int> = listOf(0, 0, 0, 0, 0)
    // Boost independen (0..1200 mB): tidak pernah ditulis ke eqBandLevelsMb,
    // hanya digabung saat menghitung level efektif di mesin ini.
    @Volatile private var eqBassBoostMb: Int = 0
    @Volatile private var eqTrebleBoostMb: Int = 0
    // Penguat suara (preamp) -1000..+1000 mB, hanya berlaku saat EQ
    // menyala. Berdiri sendiri dari band dan Bass/Treble Boost.
    @Volatile private var eqPreampGainMb: Int = 300
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var equalizerSessionId: Int = 0

    fun applyEqualizerSettings(
        enabled: Boolean,
        bandLevelsMb: List<Int>,
        bassBoostMb: Int,
        trebleBoostMb: Int,
        preampGainMb: Int = 300
    ) {
        eqEnabled = enabled
        eqBandLevelsMb = (bandLevelsMb + List(5) { 0 }).take(5)
            .map { it.coerceIn(-1200, 1200) }
        eqBassBoostMb = bassBoostMb.coerceIn(0, 1200)
        eqTrebleBoostMb = trebleBoostMb.coerceIn(0, 1200)
        eqPreampGainMb = preampGainMb.coerceIn(-1000, 1000)
        sharedExoPlayer?.let { attachEqualizer(it) }
    }

    // Bobot kontribusi boost ke 5 titik band UI (60/230/910/3600/14000 Hz).
    private val bassBoostWeights = doubleArrayOf(1.0, 0.7, 0.0, 0.0, 0.0)
    private val trebleBoostWeights = doubleArrayOf(0.0, 0.0, 0.0, 0.6, 1.0)

    /**
     * Level efektif per titik band = level tersimpan + lapisan Treble Boost
     * (+ lapisan Bass Boost hanya sebagai fallback bila efek BassBoost
     * perangkat tidak tersedia/tidak mendukung strength). Level tersimpan
     * dan tampilan slider tidak berubah.
     *
     * Total stack (band + boost) dibatasi +9 dB per region/titik band:
     * menumpuk band +12 dB dengan boost +12 dB tidak lagi menghasilkan
     * +24 dB yang kasar/pecah, melainkan berhenti di +9 dB. Batas bawah
     * tidak diubah (cut tetap bebas sampai -12 dB).
     */
    private fun effectiveBandLevelsMb(includeBassFallback: Boolean): List<Double> =
        eqBandLevelsMb.mapIndexed { index, levelMb ->
            (levelMb +
                trebleBoostWeights[index] * eqTrebleBoostMb +
                if (includeBassFallback) bassBoostWeights[index] * effectiveBassBoostMb() else 0.0)
                .coerceAtMost(900.0)
        }

    /**
     * Kontribusi Bass Boost yang benar-benar boleh ditumpuk di region
     * rendah: band 60 Hz yang sudah tinggi menyisakan ruang lebih sedikit
     * agar total stack region rendah tetap ≤ +9 dB, baik Bass Boost
     * diterapkan lewat efek BassBoost perangkat maupun fallback band.
     * Setelan slider Bass Boost sendiri tidak diubah.
     */
    private fun effectiveBassBoostMb(): Int {
        val roomMb = (900 - (eqBandLevelsMb.getOrElse(0) { 0 })).coerceIn(0, 1200)
        return minOf(eqBassBoostMb, roomMb)
    }

    /**
     * Kekuatan BassBoost (0..1000) HANYA dari setelan Bass Boost tersendiri
     * (0..1200 mB, dibatasi ruang stack region rendah +9 dB), tidak lagi
     * dari band rendah: preset/slider band tidak mengubah setelannya, dan
     * menggeser Bass Boost tidak mengubah band. Plafon 850
     * (bukan 1000) agar ujung atasnya tidak terlalu kasar. Virtualizer
     * sengaja tidak dipakai: hasilnya sangat tergantung speaker/headphone
     * dan mudah membuat vokal terdengar kosong di speaker ponsel.
     */
    private fun bassBoostStrength(): Short =
        (effectiveBassBoostMb() * 850 / 1200).toShort()

    /**
     * Headroom lembut anti-distorsi: boost besar diturunkan sebagian lewat
     * volume player (bukan penuh, agar equalizer tetap terasa jelas lebih
     * keras/berkarakter, bukan sekadar lebih pelan). Dihitung dari level
     * efektif tertinggi termasuk kontribusi Bass/Treble Boost (kontribusi
     * bass dihitung dengan bobot fallback sebagai perkiraan konservatif,
     * baik efek BassBoost perangkat dipakai maupun tidak). Rumus bumbu
     * BitChord: puncak efektif ≤ +3 dB tanpa penurunan; di atas itu
     * headroom = setengah kelebihannya (puncak +6 dB → -1,5 dB, puncak
     * stack maksimum +9 dB → -3 dB). Penguat suara pengguna (bawaan
     * +3 dB) mengompensasi penurunan ini sebagai trim terpisah.
     * Equalizer mati = volume kembali 1f persis seperti semula.
     */
    private fun eqHeadroomVolume(): Float {
        if (!eqEnabled) return 1f
        val maxBoostDb = (effectiveBandLevelsMb(includeBassFallback = true)
            .maxOrNull() ?: 0.0).coerceAtLeast(0.0).toFloat() / 100f
        val headroomDb = ((maxBoostDb - 3f).coerceAtLeast(0f) * 0.5f).coerceAtMost(3f)
        return Math.pow(10.0, -headroomDb / 20.0).toFloat()
    }

    /**
     * Gain preamp efektif (mB) yang benar-benar diterapkan. EQ mati = 0.
     * Gain negatif selalu aman dan diterapkan penuh. Gain positif dibatasi
     * otomatis agar puncak perkiraan (level band efektif tertinggi
     * termasuk kontribusi Bass/Treble Boost + preamp) tidak melewati
     * +9 dB, sehingga slider +10 dB tidak membuat suara pecah saat band/
     * boost sudah dinaikkan tinggi. Bawaan +3 dB tetap terasa penuh pada
     * preset bawaan (puncak ≤ +6 dB, termasuk Hipdut).
     */
    private fun effectivePreampGainMb(): Int {
        if (!eqEnabled) return 0
        val requestedMb = eqPreampGainMb.coerceIn(-1000, 1000)
        if (requestedMb <= 0) return requestedMb
        val maxBandDb = (effectiveBandLevelsMb(includeBassFallback = true)
            .maxOrNull() ?: 0.0).toFloat() / 100f
        val safeCapDb = (9f - maxBandDb).coerceIn(0f, 10f)
        return minOf(requestedMb, (safeCapDb * 100f).toInt())
    }

    private fun attachEqualizer(player: ExoPlayer) {
        runCatching {
            // Headroom/restore volume berlaku walau sesi audio belum terbentuk.
            // Gain preamp negatif diterapkan lewat volume player (pasti
            // didukung semua perangkat); gain positif lewat LoudnessEnhancer
            // di bawah karena volume player tidak bisa melewati 1f.
            val preampMb = effectivePreampGainMb()
            player.volume = eqHeadroomVolume() * if (preampMb < 0) {
                Math.pow(10.0, preampMb / 2000.0).toFloat()
            } else {
                1f
            }
            val sessionId = player.audioSessionId
            if (sessionId == 0) return
            if (equalizer == null || equalizerSessionId != sessionId) {
                runCatching { equalizer?.release() }
                runCatching { bassBoost?.release() }
                runCatching { loudnessEnhancer?.release() }
                equalizer = null
                bassBoost = null
                loudnessEnhancer = null
                // Prioritas 0 = tertinggi: efek ini yang menang bila ada
                // aplikasi/efek lain yang berebut sesi audio yang sama.
                equalizer = Equalizer(0, sessionId)
                // BassBoost opsional per perangkat: kegagalannya tidak boleh
                // menggagalkan equalizer utama.
                bassBoost = runCatching { BassBoost(0, sessionId) }.getOrNull()
                // Preamp opsional per perangkat: kegagalannya tidak boleh
                // menggagalkan equalizer utama.
                loudnessEnhancer = runCatching { LoudnessEnhancer(sessionId) }.getOrNull()
                equalizerSessionId = sessionId
            }
            val eq = equalizer ?: return
            val bassBoostSupported = runCatching {
                bassBoost?.strengthSupported == true
            }.getOrDefault(false)
            // Tanpa BassBoost perangkat, Bass Boost tetap terasa lewat
            // kontribusi band rendah di level efektif (hanya di mesin).
            val effectiveLevelsMb = effectiveBandLevelsMb(
                includeBassFallback = !bassBoostSupported
            )
            // Petakan 5 titik UI (60/230/910/3600/14000 Hz) ke SEMUA band
            // perangkat dengan interpolasi log-frekuensi. Perangkat 5 band
            // standar menerima level persis seperti setelan; perangkat dengan
            // band lebih banyak tidak lagi menyisakan band di tengah pada 0 dB
            // (yang dulu membuat kurva terasa lebih lemah dari setelannya).
            val targetsHz = doubleArrayOf(60.0, 230.0, 910.0, 3600.0, 14000.0)
            val bandRange = eq.bandLevelRange
            for (band in 0 until eq.numberOfBands) {
                val freqHz = (eq.getCenterFreq(band.toShort()) / 1000).toDouble()
                    .coerceAtLeast(1.0)
                val levelMb = when {
                    freqHz <= targetsHz.first() -> effectiveLevelsMb.first()
                    freqHz >= targetsHz.last() -> effectiveLevelsMb.last()
                    else -> {
                        var upper = 1
                        while (upper < targetsHz.lastIndex && freqHz > targetsHz[upper]) upper++
                        val lower = upper - 1
                        val fraction = (kotlin.math.ln(freqHz) - kotlin.math.ln(targetsHz[lower])) /
                            (kotlin.math.ln(targetsHz[upper]) - kotlin.math.ln(targetsHz[lower]))
                        effectiveLevelsMb[lower] +
                            (effectiveLevelsMb[upper] - effectiveLevelsMb[lower]) * fraction
                    }
                }
                val level = levelMb.toInt()
                    .coerceIn(bandRange[0].toInt(), bandRange[1].toInt())
                eq.setBandLevel(band.toShort(), level.toShort())
            }
            eq.enabled = eqEnabled
            runCatching {
                val bass = bassBoost ?: return@runCatching
                if (bassBoostSupported) {
                    val strength = bassBoostStrength()
                    bass.setStrength(strength)
                    bass.enabled = eqEnabled && strength > 0
                } else {
                    bass.enabled = false
                }
            }
            // Preamp hanya saat EQ menyala; EQ mati gain kembali 0 dan
            // efek dimatikan, volume player dipulihkan eqHeadroomVolume().
            runCatching {
                val enhancer = loudnessEnhancer ?: return@runCatching
                val gainMb = effectivePreampGainMb().coerceAtLeast(0)
                enhancer.setTargetGain(gainMb)
                enhancer.enabled = eqEnabled && gainMb > 0
            }
        }
    }

    fun getOrCreateExoPlayer(): ExoPlayer {
        sharedExoPlayer?.let { return it }
        val created = createBackupExoPlayer(
            context = appContext,
            itemIdProvider = { currentStreamItemId },
            isVideo = false
        ).apply {
            addListener(playerListener)
        }
        sharedExoPlayer = created
        attachEqualizer(created)
        return created
    }

    fun getOrCreateSessionPlayer(): Player {
        sessionPlayerWrapper?.let { return it }
        val created = MusicSessionForwardingPlayer(getOrCreateExoPlayer())
        sessionPlayerWrapper = created
        return created
    }

    fun currentItemId(): String? = _musicState.value.activeItem?.id

    fun hasNextTrack(): Boolean {
        val snap = _musicState.value
        if (snap.queue.isEmpty() || snap.currentIndex !in snap.queue.indices) return false
        if (snap.shuffleEnabled) {
            if (snap.queue.size <= 1) return snap.repeatMode == MusicRepeatMode.REPEAT_QUEUE
            val order = snap.shuffleOrderIds
            val at = order.indexOf(snap.activeItem?.id)
            return at < 0 || at < order.lastIndex ||
                snap.repeatMode == MusicRepeatMode.REPEAT_QUEUE
        }
        return snap.currentIndex < snap.queue.lastIndex ||
            snap.repeatMode == MusicRepeatMode.REPEAT_QUEUE
    }

    fun hasPreviousTrack(): Boolean {
        val snap = _musicState.value
        if (snap.queue.isEmpty() || snap.currentIndex !in snap.queue.indices) return false
        return synchronized(queueLock) { shuffleBackStack.isNotEmpty() } ||
            snap.currentIndex > 0
    }

    /**
     * Urutan acak ditentukan di depan (bukan dipilih sesaat) agar
     * panel Antrian bisa menampilkan urutan berikutnya yang nyata.
     * Siklus dipertahankan selama himpunan lagu sama; lagu baru
     * ditambahkan acak di ekor, lagu hilang dibuang.
     */
    private fun ensureShuffleOrder(
        queue: List<BackupItemEntity>,
        activeId: String?,
        regenerate: Boolean = false
    ): List<String> = synchronized(queueLock) {
        val ids = queue.map { it.id }
        val idSet = ids.toSet()
        if (regenerate || shuffleOrderIds.isEmpty()) {
            shuffleOrderIds.clear()
            val rest = ids.filter { it != activeId }.shuffled(randomProvider)
            if (activeId != null && activeId in idSet) shuffleOrderIds.add(activeId)
            shuffleOrderIds.addAll(rest)
            if (activeId == null || activeId !in idSet) {
                // Tanpa lagu aktif urutan tetap acak penuh.
                val all = ids.shuffled(randomProvider)
                shuffleOrderIds.clear()
                shuffleOrderIds.addAll(all)
            }
        } else {
            shuffleOrderIds.retainAll(idSet)
            val present = shuffleOrderIds.toHashSet()
            val missing = ids.filter { it !in present }.shuffled(randomProvider)
            shuffleOrderIds.addAll(missing)
        }
        shuffleOrderIds.toList()
    }

    private fun computeNavFlags(
        queue: List<BackupItemEntity>,
        currentIndex: Int,
        shuffleEnabled: Boolean
    ): Pair<Boolean, Boolean> {
        if (queue.isEmpty() || currentIndex !in queue.indices) return false to false
        val hasPrev = synchronized(queueLock) { shuffleBackStack.isNotEmpty() } ||
            currentIndex > 0
        val snapMode = _musicState.value.repeatMode
        val hasNext = if (shuffleEnabled) {
            if (queue.size <= 1) snapMode == MusicRepeatMode.REPEAT_QUEUE
            else {
                val order = synchronized(queueLock) { shuffleOrderIds.toList() }
                val at = order.indexOf(queue.getOrNull(currentIndex)?.id)
                at < 0 || at < order.lastIndex || snapMode == MusicRepeatMode.REPEAT_QUEUE
            }
        } else {
            currentIndex < queue.lastIndex || snapMode == MusicRepeatMode.REPEAT_QUEUE
        }
        return hasPrev to hasNext
    }

    fun shouldKeepServiceAliveOnTaskRemoved(): Boolean {
        val snap = _musicState.value
        if (snap.activeItem == null) return false
        val player = sharedExoPlayer
        val playerActive = player != null && (
            isPlayerActivelyRunning(player) ||
                (player.playWhenReady && player.playbackState != Player.STATE_ENDED && player.playbackState != Player.STATE_IDLE)
            )
        return playerActive || snap.isPlaying || snap.isPreparing
    }

    fun isSessionPreparingOrActive(): Boolean {
        val snap = _musicState.value
        return snap.activeItem != null && (snap.isPlaying || snap.isPreparing || snap.isBuffering)
    }

    fun cycleRepeatMode() = setRepeatMode(_musicState.value.repeatMode.next())

    fun setRepeatMode(mode: MusicRepeatMode) {
        runCatching { repeatPrefs.edit().putString("mode", mode.name).apply() }
        updateMusicStateAndNotify { st ->
            val (hasPrev, hasNext) = computeNavFlags(st.queue, st.currentIndex, st.shuffleEnabled)
            st.copy(
                repeatMode = mode,
                autoAdvanceEnabled = mode != MusicRepeatMode.SINGLE,
                hasPrevious = hasPrev,
                hasNext = hasNext
            )
        }
    }

    fun toggleAutoAdvance() = cycleRepeatMode()

    fun setAutoAdvanceEnabled(enabled: Boolean) {
        setRepeatMode(if (enabled) MusicRepeatMode.QUEUE else MusicRepeatMode.SINGLE)
    }

    fun toggleShuffle() {
        setShuffleEnabled(!_musicState.value.shuffleEnabled)
    }

    fun setShuffleEnabled(enabled: Boolean) {
        synchronized(queueLock) {
            // Riwayat Previous dipertahankan saat acak dinyalakan/dimatikan.
            shuffleVisitedIds.clear()
            _musicState.value.activeItem?.id?.let { shuffleVisitedIds.add(it) }
            if (!enabled) shuffleOrderIds.clear()
        }
        val snap = _musicState.value
        val order = if (enabled) {
            ensureShuffleOrder(snap.queue, snap.activeItem?.id, regenerate = true)
        } else emptyList()
        updateMusicStateAndNotify { st ->
            val (hasPrev, hasNext) = computeNavFlags(st.queue, st.currentIndex, enabled)
            st.copy(
                shuffleEnabled = enabled,
                shuffleOrderIds = order,
                hasPrevious = hasPrev,
                hasNext = hasNext
            )
        }
    }

    /**
     * Memulai pemutaran lagu beserta daftar putar (playlist) musik di Koleksi.
     * Jika lagu yang sama sudah aktif tanpa error, mempertahankan posisi saat ini kecuali sudah selesai.
     */
    fun playTrack(
        item: BackupItemEntity,
        queue: List<BackupItemEntity> = listOf(item)
    ) {
        // Tap dari Antrian meneruskan daftar yang sama persis:
        // lewati normalisasi O(n) di main thread (penyebab lag/ANR
        // saat memilih lagu jauh di antrean besar mode acak).
        val normalizedQueue = if (queue === _musicState.value.queue &&
            queue.any { it.id == item.id }
        ) queue else normalizeAudioQueue(item = item, queue = queue)
        val targetIndex = normalizedQueue.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
        val currentSnap = _musicState.value

        if (currentSnap.activeItem?.id == item.id &&
            currentSnap.errorMessage == null &&
            currentSnap.previewState?.mediaUri != null
        ) {
            synchronized(queueLock) {
                shuffleVisitedIds.add(item.id)
            }
            val order = if (currentSnap.shuffleEnabled) {
                ensureShuffleOrder(normalizedQueue, item.id)
            } else emptyList()
            updateMusicStateAndNotify { st ->
                val (hasPrev, hasNext) = computeNavFlags(normalizedQueue, targetIndex, st.shuffleEnabled)
                st.copy(
                    queue = normalizedQueue,
                    shuffleOrderIds = order,
                    currentIndex = targetIndex,
                    hasPrevious = hasPrev,
                    hasNext = hasNext,
                    isPlaying = true
                )
            }
            runOnMain {
                val player = getOrCreateExoPlayer()
                if (player.playbackState == Player.STATE_ENDED) {
                    player.seekTo(0L)
                    lastHandledEndedGeneration = -1L
                }
                if (!player.isPlaying) {
                    player.playWhenReady = true
                    player.play()
                }
                syncStateFromExoPlayer(player)
            }
            ensurePlaybackServiceStarted()
            ensurePositionTickerRunning()
            return
        }

        synchronized(queueLock) {
            // Tap manual lagu berbeda: lagu yang ditinggalkan masuk
            // riwayat, bukan riwayatnya yang dihapus.
            val prev = currentSnap.activeItem
            if (prev != null && prev.id != item.id) {
                pushHistoryLocked(prev, currentSnap.queue.ifEmpty { listOf(prev) })
            }
            shuffleVisitedIds.add(item.id)
        }
        playTrackAtIndex(
            queue = normalizedQueue,
            targetIndex = targetIndex,
            autoPlay = true
        )
    }

    /**
     * Memperbarui antrean playlist (misal saat filter/urutan Koleksi berubah atau item dihapus)
     * tanpa mengganggu lagu yang sedang diputar.
     */
    fun syncQueueIfActive(updatedQueue: List<BackupItemEntity>) {
        val currentSnap = _musicState.value
        val active = currentSnap.activeItem ?: return
        if (updatedQueue.isEmpty()) return
        val newIdx = updatedQueue.indexOfFirst { it.id == active.id }
        if (newIdx >= 0) {
            val order = if (currentSnap.shuffleEnabled) {
                ensureShuffleOrder(updatedQueue, active.id)
            } else emptyList()
            updateMusicStateAndNotify { st ->
                val (hasPrev, hasNext) = computeNavFlags(updatedQueue, newIdx, st.shuffleEnabled)
                st.copy(
                    queue = updatedQueue,
                    shuffleOrderIds = order,
                    currentIndex = newIdx,
                    hasPrevious = hasPrev,
                    hasNext = hasNext
                )
            }
        }
    }


    /**
     * Geser-kiri di Antrian: keluarkan lagu dari antrean (bukan
     * menghapus file). Lagu aktif dilindungi. Mengembalikan snapshot
     * untuk Urungkan, atau null bila tidak boleh dihapus.
     */
    fun removeQueueItem(itemId: String): RemovedQueueItem? {
        val snap = _musicState.value
        if (snap.activeItem?.id == itemId || snap.queue.size <= 1) return null
        val queueIndex = snap.queue.indexOfFirst { it.id == itemId }
        if (queueIndex < 0) return null
        val removed = RemovedQueueItem(
            item = snap.queue[queueIndex],
            queueIndex = queueIndex,
            shuffleIndex = synchronized(queueLock) {
                shuffleOrderIds.indexOf(itemId).also { shuffleOrderIds.remove(itemId) }
            }
        )
        synchronized(queueLock) {
            shuffleBackStack.removeAll { it.item.id == itemId }
            shuffleVisitedIds.remove(itemId)
        }
        val newQueue = snap.queue.filterNot { it.id == itemId }
        val newIndex = newQueue.indexOfFirst { it.id == snap.activeItem?.id }
            .takeIf { it >= 0 } ?: snap.currentIndex.coerceIn(0, newQueue.lastIndex)
        val order = if (snap.shuffleEnabled) {
            synchronized(queueLock) { shuffleOrderIds.toList() }
        } else emptyList()
        updateMusicStateAndNotify { st ->
            val (hasPrev, hasNext) = computeNavFlags(newQueue, newIndex, st.shuffleEnabled)
            st.copy(
                queue = newQueue,
                shuffleOrderIds = order,
                currentIndex = newIndex,
                hasPrevious = hasPrev,
                hasNext = hasNext
            )
        }
        return removed
    }

    /** Urungkan penghapusan antrean: kembalikan ke posisi semula. */
    fun restoreQueueItem(removed: RemovedQueueItem) {
        val snap = _musicState.value
        if (snap.queue.any { it.id == removed.item.id }) return
        val newQueue = snap.queue.toMutableList().apply {
            add(removed.queueIndex.coerceIn(0, size), removed.item)
        }
        val order = if (snap.shuffleEnabled) {
            synchronized(queueLock) {
                if (removed.item.id !in shuffleOrderIds) {
                    shuffleOrderIds.add(
                        removed.shuffleIndex.coerceIn(0, shuffleOrderIds.size),
                        removed.item.id
                    )
                }
                shuffleOrderIds.toList()
            }
        } else emptyList()
        val newIndex = newQueue.indexOfFirst { it.id == snap.activeItem?.id }
            .takeIf { it >= 0 } ?: snap.currentIndex.coerceIn(0, newQueue.lastIndex)
        updateMusicStateAndNotify { st ->
            val (hasPrev, hasNext) = computeNavFlags(newQueue, newIndex, st.shuffleEnabled)
            st.copy(
                queue = newQueue,
                shuffleOrderIds = order,
                currentIndex = newIndex,
                hasPrevious = hasPrev,
                hasNext = hasNext
            )
        }
    }

    /**
     * Seret pegangan di Antrian: urutan tampil baru (id) menjadi
     * urutan putar sebenarnya. Acak nyala: siklus acak yang diubah
     * (urutan asli Koleksi tetap, unshuffle selamat). Acak mati:
     * antrean itu sendiri yang diurut ulang.
     */
    fun reorderQueueByIds(displayIds: List<String>) {
        val snap = _musicState.value
        if (snap.queue.isEmpty() || displayIds.size != snap.queue.size) return
        val byId = snap.queue.associateBy { it.id }
        if (displayIds.any { it !in byId } || displayIds.toSet().size != displayIds.size) return
        if (snap.shuffleEnabled) {
            synchronized(queueLock) {
                shuffleOrderIds.clear()
                shuffleOrderIds.addAll(displayIds)
            }
            updateMusicStateAndNotify { st ->
                val (hasPrev, hasNext) =
                    computeNavFlags(st.queue, st.currentIndex, true)
                st.copy(
                    shuffleOrderIds = displayIds,
                    hasPrevious = hasPrev,
                    hasNext = hasNext
                )
            }
        } else {
            val newQueue = displayIds.mapNotNull { byId[it] }
            val newIndex = newQueue.indexOfFirst { it.id == snap.activeItem?.id }
                .takeIf { it >= 0 } ?: snap.currentIndex.coerceIn(0, newQueue.lastIndex)
            updateMusicStateAndNotify { st ->
                val (hasPrev, hasNext) = computeNavFlags(newQueue, newIndex, false)
                st.copy(
                    queue = newQueue,
                    currentIndex = newIndex,
                    hasPrevious = hasPrev,
                    hasNext = hasNext
                )
            }
        }
    }

    fun handleItemDeleted(deletedItemId: String) {
        val snap = _musicState.value
        if (snap.queue.none { it.id == deletedItemId } && snap.activeItem?.id != deletedItemId) return
        synchronized(queueLock) {
            shuffleBackStack.removeAll { it.item.id == deletedItemId }
            shuffleVisitedIds.remove(deletedItemId)
        }
        val remaining = snap.queue.filterNot { it.id == deletedItemId }
        if (snap.activeItem?.id == deletedItemId) {
            if (remaining.isNotEmpty()) {
                val nextIndex = snap.currentIndex.coerceIn(0, remaining.lastIndex)
                playTrackAtIndex(remaining, nextIndex, autoPlay = snap.isPlaying || snap.isPreparing)
            } else {
                stopPlayback()
            }
        } else {
            syncQueueIfActive(remaining)
        }
    }

    fun skipToNext(): Boolean {
        val snap = _musicState.value
        if (snap.activeItem == null || snap.queue.isEmpty() ||
            snap.currentIndex !in snap.queue.indices
        ) {
            // Ketukan widget saat proses baru bangun: tunggu sesi
            // pulih, jangan buang ketukannya.
            return awaitRestoreThen(pendingColdNext) { skipToNext() }
        }
        if (!hasNextTrack()) return false

        val effectiveSource = effectiveSourceModeNow()
        if (effectiveSource == MusicSourceMode.BOTH) {
            activeQueueScanJob?.cancel()
            navScanToken.incrementAndGet()
            val nextIndex = pickNextTrackIndexLocked(snap, recordHistory = true) ?: return false
            playTrackAtIndex(snap.queue, nextIndex, autoPlay = true)
            return true
        }

        val expectedGen = playGeneration.get()
        val scanId = navScanToken.incrementAndGet()
        activeQueueScanJob?.cancel()
        activeQueueScanJob = engineScope.launch(Dispatchers.IO) {
            val nextIndex = resolveNextIndexOnIo(
                snap = snap,
                effectiveSource = effectiveSource,
                wrapAroundIfStartingFromCloud = false,
                recordHistory = true
            )
            if (playGeneration.get() != expectedGen || navScanToken.get() != scanId) return@launch
            if (nextIndex != null && nextIndex in snap.queue.indices) {
                playTrackAtIndex(
                    queue = snap.queue,
                    targetIndex = nextIndex,
                    autoPlay = true,
                    cancelQueueScan = false
                )
            }
        }
        return true
    }

    /**
     * Tahan satu ketukan dingin sampai restore sesi selesai, lalu
     * jalankan aksinya bila sesi memang pulih. Ketukan yang sama
     * yang datang selagi menunggu digabung jadi satu.
     */
    private fun awaitRestoreThen(pending: AtomicBoolean, action: () -> Unit): Boolean {
        if (!pending.compareAndSet(false, true)) return true
        val job = restoreSessionIfNeeded()
        engineScope.launch(Dispatchers.IO) {
            job.join()
            pending.set(false)
            if (_musicState.value.activeItem != null) action()
        }
        return true
    }

    private fun isSourceReadyOnIo(
        item: BackupItemEntity,
        orchestrator: BackupAndRestoreOrchestrator,
        sourceMode: MusicSourceMode
    ): Boolean = when (sourceMode) {
        MusicSourceMode.LOCAL -> runCatching {
            orchestrator.isLocalSourceOrPreviewAvailable(item)
        }.getOrDefault(false)
        MusicSourceMode.CLOUD -> isCloudOnlyMusicItem(
            item,
            runCatching { orchestrator.isLocalSourceOrPreviewAvailable(item) }
                .getOrDefault(false)
        )
        MusicSourceMode.BOTH -> true
    }

    /** Efek samping scan Next yang sah hanya saat lagu benar-benar diganti. */
    private fun commitNextSideEffects(
        snap: BackgroundMusicState,
        candidateIndex: Int,
        recordHistory: Boolean
    ) {
        val activeId = snap.activeItem?.id ?: return
        synchronized(queueLock) {
            if (snap.shuffleEnabled) {
                shuffleVisitedIds.add(activeId)
                snap.queue.getOrNull(candidateIndex)?.id?.let { shuffleVisitedIds.add(it) }
            }
            if (recordHistory) pushShuffleBackStackLocked(activeId)
        }
    }

    /**
     * Lagu berikutnya mode Lokal/Cloud: pakai kandidat yang sudah
     * dihitung di depan bila kuncinya masih cocok dan kandidatnya
     * terverifikasi masih siap (file lokal bisa terhapus di tengah);
     * selain itu scan penuh seperti sebelumnya.
     */
    private fun resolveNextIndexOnIo(
        snap: BackgroundMusicState,
        effectiveSource: MusicSourceMode,
        wrapAroundIfStartingFromCloud: Boolean,
        recordHistory: Boolean
    ): Int? {
        val orchestrator = orchestratorProvider()
        val precomputed = precomputedNext
        val candidate = precomputed?.candidateIndex
        if (precomputed != null && precomputed.resolved && candidate != null &&
            candidate in snap.queue.indices &&
            precomputedNextMatches(
                precomputed = precomputed,
                queueIds = queueIdsFor(snap.queue),
                currentIndex = snap.currentIndex,
                activeId = snap.activeItem?.id,
                shuffleEnabled = snap.shuffleEnabled,
                shuffleOrderIds = snap.shuffleOrderIds,
                repeatMode = snap.repeatMode,
                effectiveSourceMode = effectiveSource,
                isOnline = snap.isOnline
            ) &&
            isSourceReadyOnIo(snap.queue[candidate], orchestrator, effectiveSource)
        ) {
            commitNextSideEffects(snap, candidate, recordHistory)
            return candidate
        }
        return findNextOfflinePlayableIndexOnIo(
            queue = snap.queue,
            fromIndex = snap.currentIndex,
            activeId = snap.activeItem?.id,
            shuffleEnabled = snap.shuffleEnabled,
            orchestrator = orchestrator,
            wrapAroundIfStartingFromCloud = wrapAroundIfStartingFromCloud,
            recordHistory = recordHistory,
            sourceMode = effectiveSource
        )
    }

    /**
     * Hitung lagu berikutnya di depan setiap keadaan penentu berubah
     * (antrean/posisi/acak/ulang/sumber/online), agar ketukan Next
     * mode Lokal/Cloud tidak lagi scan antrean saat itu juga. Scan
     * depan ini murni: riwayat, visited, dan reshuffle siklus tidak
     * disentuh sebelum lagu benar-benar diganti.
     */
    private fun schedulePrecomputeNext(state: BackgroundMusicState) {
        val effectiveSource = effectiveMusicSourceMode(state.sourceMode, state.isOnline)
        if (state.activeItem == null || state.queue.isEmpty() ||
            state.currentIndex !in state.queue.indices ||
            effectiveSource == MusicSourceMode.BOTH
        ) {
            precomputeNextToken.incrementAndGet()
            precomputeNextJob?.cancel()
            precomputeNextJob = null
            precomputeScheduledKey = null
            precomputedNext = null
            return
        }
        val queueIds = queueIdsFor(state.queue)
        if (precomputeNextJob?.isActive == true && precomputedNextMatches(
                precomputed = precomputeScheduledKey,
                queueIds = queueIds,
                currentIndex = state.currentIndex,
                activeId = state.activeItem.id,
                shuffleEnabled = state.shuffleEnabled,
                shuffleOrderIds = state.shuffleOrderIds,
                repeatMode = state.repeatMode,
                effectiveSourceMode = effectiveSource,
                isOnline = state.isOnline
            )
        ) return
        if (precomputedNextMatches(
                precomputed = precomputedNext,
                queueIds = queueIds,
                currentIndex = state.currentIndex,
                activeId = state.activeItem.id,
                shuffleEnabled = state.shuffleEnabled,
                shuffleOrderIds = state.shuffleOrderIds,
                repeatMode = state.repeatMode,
                effectiveSourceMode = effectiveSource,
                isOnline = state.isOnline
            )
        ) return
        val token = precomputeNextToken.incrementAndGet()
        precomputeNextJob?.cancel()
        precomputeScheduledKey = PrecomputedNextTrack(
            queueIds = queueIds,
            currentIndex = state.currentIndex,
            activeId = state.activeItem.id,
            shuffleEnabled = state.shuffleEnabled,
            shuffleOrderIds = state.shuffleOrderIds,
            repeatMode = state.repeatMode,
            effectiveSourceMode = effectiveSource,
            isOnline = state.isOnline,
            candidateIndex = null,
            resolved = false
        )
        val snap = state
        precomputeNextJob = engineScope.launch(Dispatchers.IO) {
            // Jeda singkat: ledakan notify (buka Antrian + acak)
            // menyatu jadi satu scan dan tidak berebut CPU/IO
            // dengan frame pertama daftar. Next yang ditekan
            // sebelum scan selesai tetap scan cadangan biasa.
            delay(500L)
            if (precomputeNextToken.get() != token) return@launch
            val (candidate, resolved) = findNextOfflinePlayableIndexInternalOnIo(
                queue = snap.queue,
                fromIndex = snap.currentIndex,
                activeId = snap.activeItem?.id,
                shuffleEnabled = snap.shuffleEnabled,
                orchestrator = orchestratorProvider(),
                wrapAroundIfStartingFromCloud = false,
                recordHistory = false,
                sourceMode = effectiveSource,
                commitSideEffects = false
            )
            if (precomputeNextToken.get() != token) return@launch
            // Keadaan bisa berubah selama scan; hasil basi dibuang dan
            // perubahan itu sendiri sudah menjadwalkan hitung ulang.
            val now = _musicState.value
            if (!precomputedNextMatches(
                    precomputed = PrecomputedNextTrack(
                        queueIds = queueIds,
                        currentIndex = snap.currentIndex,
                        activeId = snap.activeItem?.id,
                        shuffleEnabled = snap.shuffleEnabled,
                        shuffleOrderIds = snap.shuffleOrderIds,
                        repeatMode = snap.repeatMode,
                        effectiveSourceMode = effectiveSource,
                        isOnline = snap.isOnline,
                        candidateIndex = candidate,
                        resolved = resolved
                    ),
                    queueIds = queueIdsFor(now.queue),
                    currentIndex = now.currentIndex,
                    activeId = now.activeItem?.id,
                    shuffleEnabled = now.shuffleEnabled,
                    shuffleOrderIds = now.shuffleOrderIds,
                    repeatMode = now.repeatMode,
                    effectiveSourceMode = effectiveMusicSourceMode(now.sourceMode, now.isOnline),
                    isOnline = now.isOnline
                )
            ) return@launch
            precomputedNext = PrecomputedNextTrack(
                queueIds = queueIds,
                currentIndex = snap.currentIndex,
                activeId = snap.activeItem?.id,
                shuffleEnabled = snap.shuffleEnabled,
                shuffleOrderIds = snap.shuffleOrderIds,
                repeatMode = snap.repeatMode,
                effectiveSourceMode = effectiveSource,
                isOnline = snap.isOnline,
                candidateIndex = candidate,
                resolved = resolved
            )
        }
    }

    internal fun peekPrecomputedNext(): PrecomputedNextTrack? = precomputedNext

    fun skipToPrevious(): Boolean {
        val snap = _musicState.value
        if (snap.queue.isEmpty() || snap.currentIndex !in snap.queue.indices) return false
        if (!hasPreviousTrack()) return false

        val effectiveSource = effectiveSourceModeNow()
        if (effectiveSource == MusicSourceMode.BOTH) {
            activeQueueScanJob?.cancel()
            navScanToken.incrementAndGet()
            val prev = pickPreviousLocked(snap) ?: return false
            playTrackAtIndex(prev.second, prev.first, autoPlay = true)
            return true
        }

        val expectedGen = playGeneration.get()
        val scanId = navScanToken.incrementAndGet()
        activeQueueScanJob?.cancel()
        activeQueueScanJob = engineScope.launch(Dispatchers.IO) {
            val orchestrator = orchestratorProvider()
            val prev = findPreviousOfflinePlayableOnIo(snap, orchestrator, effectiveSource)
            if (playGeneration.get() != expectedGen || navScanToken.get() != scanId) return@launch
            if (prev != null && prev.first in prev.second.indices) {
                playTrackAtIndex(
                    queue = prev.second,
                    targetIndex = prev.first,
                    autoPlay = true,
                    cancelQueueScan = false
                )
            }
        }
        return true
    }

    /** Previous = riwayat nyata dulu; fallback urutan antrean hanya bila riwayat kosong. */
    private fun pickPreviousLocked(snap: BackgroundMusicState): Pair<Int, List<BackupItemEntity>>? {
        synchronized(queueLock) {
            while (shuffleBackStack.isNotEmpty()) {
                val entry = shuffleBackStack.removeAt(shuffleBackStack.lastIndex)
                if (entry.item.id == snap.activeItem?.id) continue
                val inCurrent = snap.queue.indexOfFirst { it.id == entry.item.id }
                if (inCurrent >= 0) return inCurrent to snap.queue
                val inOwn = entry.queue.indexOfFirst { it.id == entry.item.id }
                if (inOwn >= 0) return inOwn to entry.queue
            }
        }
        val idx = snap.currentIndex - 1
        return if (idx in snap.queue.indices) idx to snap.queue else null
    }

    private fun findPreviousOfflinePlayableOnIo(
        snap: BackgroundMusicState,
        orchestrator: BackupAndRestoreOrchestrator,
        sourceMode: MusicSourceMode = MusicSourceMode.LOCAL
    ): Pair<Int, List<BackupItemEntity>>? {
        if (snap.queue.isEmpty() || snap.currentIndex !in snap.queue.indices) return null
        fun ready(item: BackupItemEntity): Boolean = when (sourceMode) {
            MusicSourceMode.LOCAL ->
                runCatching { orchestrator.isLocalSourceOrPreviewAvailable(item) }.getOrDefault(false)
            MusicSourceMode.CLOUD -> isCloudOnlyMusicItem(
                item,
                runCatching { orchestrator.isLocalSourceOrPreviewAvailable(item) }
                    .getOrDefault(false)
            )
            MusicSourceMode.BOTH -> true
        }
        // Riwayat yang tidak cocok sumber dilewati, bukan dihapus:
        // mengganti pilihan kembali tetap bisa menelusurinya.
        val history = synchronized(queueLock) { shuffleBackStack.toList() }
        for (entry in history.asReversed()) {
            if (entry.item.id == snap.activeItem?.id || !ready(entry.item)) continue
            val inCurrent = snap.queue.indexOfFirst { it.id == entry.item.id }
            val inOwn = entry.queue.indexOfFirst { it.id == entry.item.id }
            val result = when {
                inCurrent >= 0 -> inCurrent to snap.queue
                inOwn >= 0 -> inOwn to entry.queue
                else -> null
            }
            if (result != null) {
                synchronized(queueLock) { shuffleBackStack.remove(entry) }
                return result
            }
        }
        for (idx in (snap.currentIndex - 1) downTo 0) {
            if (ready(snap.queue[idx])) return idx to snap.queue
        }
        return null
    }

    private fun findNextOfflinePlayableIndexOnIo(
        queue: List<BackupItemEntity>,
        fromIndex: Int,
        activeId: String?,
        shuffleEnabled: Boolean,
        orchestrator: BackupAndRestoreOrchestrator,
        wrapAroundIfStartingFromCloud: Boolean,
        recordHistory: Boolean,
        sourceMode: MusicSourceMode = MusicSourceMode.LOCAL
    ): Int? = findNextOfflinePlayableIndexInternalOnIo(
        queue = queue,
        fromIndex = fromIndex,
        activeId = activeId,
        shuffleEnabled = shuffleEnabled,
        orchestrator = orchestrator,
        wrapAroundIfStartingFromCloud = wrapAroundIfStartingFromCloud,
        recordHistory = recordHistory,
        sourceMode = sourceMode,
        commitSideEffects = true
    ).first

    /**
     * Scan lagu berikutnya. [commitSideEffects] false = hitung di
     * depan saja: riwayat/visited tidak disentuh dan siklus acak
     * yang habis tidak diacak ulang lebih awal; keadaan terakhir itu
     * dilaporkan sebagai resolved=false agar ketukan Next scan ulang
     * dengan efek samping penuh. Hasil: (indeks kandidat, resolved).
     */
    private fun findNextOfflinePlayableIndexInternalOnIo(
        queue: List<BackupItemEntity>,
        fromIndex: Int,
        activeId: String?,
        shuffleEnabled: Boolean,
        orchestrator: BackupAndRestoreOrchestrator,
        wrapAroundIfStartingFromCloud: Boolean,
        recordHistory: Boolean,
        sourceMode: MusicSourceMode = MusicSourceMode.LOCAL,
        commitSideEffects: Boolean
    ): Pair<Int?, Boolean> {
        if (queue.isEmpty() || fromIndex !in queue.indices) return null to true
        val availabilityCache = HashMap<Int, Boolean>()
        fun isOfflineReady(idx: Int): Boolean =
            availabilityCache.getOrPut(idx) {
                isSourceReadyOnIo(queue[idx], orchestrator, sourceMode)
            }

        if (!shuffleEnabled) {
            for (idx in (fromIndex + 1)..queue.lastIndex) {
                if (isOfflineReady(idx)) {
                    if (commitSideEffects && recordHistory && activeId != null) {
                        synchronized(queueLock) {
                            pushShuffleBackStackLocked(activeId)
                        }
                    }
                    return idx to true
                }
            }
            if (wrapAroundIfStartingFromCloud ||
                _musicState.value.repeatMode == MusicRepeatMode.REPEAT_QUEUE
            ) {
                for (idx in 0 until fromIndex) {
                    if (isOfflineReady(idx)) {
                        if (commitSideEffects && recordHistory && activeId != null) {
                            synchronized(queueLock) {
                                pushShuffleBackStackLocked(activeId)
                            }
                        }
                        return idx to true
                    }
                }
            }
            return null to true
        }

        if (queue.size <= 1) return null to true
        // Ikuti urutan acak yang ditampilkan di Antrian: lewati yang
        // hanya di cloud, ambil berikutnya yang siap offline.
        var order = ensureShuffleOrder(queue, activeId)
        var startAt = order.indexOf(activeId).coerceAtLeast(0)
        val repeatQueue = _musicState.value.repeatMode == MusicRepeatMode.REPEAT_QUEUE
        if (startAt >= order.lastIndex) {
            if (!repeatQueue || activeId == null) return null to true
            // Siklus baru harus diacak ulang saat lagu benar-benar
            // diganti, bukan saat menghitung di depan.
            if (!commitSideEffects) return null to false
            order = reshuffleCycleLocked(queue, activeId)
            startAt = -1
        }
        val maxStep = if (repeatQueue) order.size - 1 else order.lastIndex - startAt
        // Peta id->indeks sekali, bukan indexOfFirst per langkah.
        val indexById = HashMap<String, Int>(queue.size)
        queue.forEachIndexed { idx, item -> indexById.putIfAbsent(item.id, idx) }
        for (step in 1..maxStep) {
            val candidateId = order[(startAt + step) % order.size]
            val candidateIdx = indexById[candidateId] ?: continue
            if (isOfflineReady(candidateIdx)) {
                if (commitSideEffects) {
                    synchronized(queueLock) {
                        if (activeId != null) {
                            shuffleVisitedIds.add(activeId)
                            if (recordHistory) pushShuffleBackStackLocked(activeId)
                        }
                        shuffleVisitedIds.add(candidateId)
                    }
                }
                return candidateIdx to true
            }
        }
        return null to true
    }

    private fun pickNextTrackIndexLocked(
        snap: BackgroundMusicState,
        recordHistory: Boolean
    ): Int? {
        if (snap.queue.isEmpty() || snap.currentIndex !in snap.queue.indices) return null
        if (!snap.shuffleEnabled) {
            var sequential = snap.currentIndex + 1
            if (sequential !in snap.queue.indices &&
                snap.repeatMode == MusicRepeatMode.REPEAT_QUEUE && snap.queue.isNotEmpty()
            ) sequential = 0
            return if (sequential in snap.queue.indices && sequential != snap.currentIndex ||
                sequential in snap.queue.indices && snap.queue.size == 1
            ) {
                if (recordHistory) {
                    synchronized(queueLock) {
                        snap.activeItem?.id?.let { pushShuffleBackStackLocked(it) }
                    }
                }
                sequential
            } else null
        }

        val activeId = snap.activeItem?.id ?: return null
        if (snap.queue.size <= 1) {
            return if (snap.repeatMode == MusicRepeatMode.REPEAT_QUEUE) snap.currentIndex else null
        }
        var order = ensureShuffleOrder(snap.queue, activeId)
        val at = order.indexOf(activeId)
        if (at < 0) return null
        if (at >= order.lastIndex) {
            if (snap.repeatMode != MusicRepeatMode.REPEAT_QUEUE) return null
            // Putaran baru diacak ulang; pembuka bukan lagu yang baru selesai.
            order = reshuffleCycleLocked(snap.queue, activeId)
        }
        val chosenId = if (at >= order.lastIndex || order.firstOrNull() != activeId && at == order.lastIndex) {
            order.first()
        } else order[(at + 1) % order.size]
        val chosen = snap.queue.indexOfFirst { it.id == chosenId }
        if (chosen !in snap.queue.indices || chosen == snap.currentIndex) return null
        synchronized(queueLock) {
            shuffleVisitedIds.add(activeId)
            shuffleVisitedIds.add(chosenId)
            if (recordHistory) pushShuffleBackStackLocked(activeId)
        }
        return chosen
    }

    private fun reshuffleCycleLocked(
        queue: List<BackupItemEntity>,
        justFinishedId: String
    ): List<String> = synchronized(queueLock) {
        val ids = queue.map { it.id }
        val opener = ids.filter { it != justFinishedId }.shuffled(randomProvider).firstOrNull()
            ?: justFinishedId
        val rest = ids.filter { it != opener }.shuffled(randomProvider)
        shuffleOrderIds.clear()
        shuffleOrderIds.add(opener)
        shuffleOrderIds.addAll(rest)
        shuffleOrderIds.toList()
    }

    private fun pushHistoryLocked(item: BackupItemEntity, queue: List<BackupItemEntity>) {
        if (shuffleBackStack.lastOrNull()?.item?.id != item.id) {
            shuffleBackStack.add(HistoryEntry(item, queue))
            if (shuffleBackStack.size > 100) shuffleBackStack.removeAt(0)
        }
    }

    private fun pushShuffleBackStackLocked(itemId: String) {
        val snap = _musicState.value
        val item = snap.queue.firstOrNull { it.id == itemId } ?: snap.activeItem ?: return
        pushHistoryLocked(item, snap.queue.ifEmpty { listOf(item) })
    }

    fun togglePlayPause() {
        val snap = _musicState.value
        if (snap.activeItem == null) {
            // Ketukan widget/notifikasi saat proses baru bangun dan
            // sesi belum selesai dipulihkan: tunggu restore, lalu
            // jalankan toggle-nya — ketukan tidak hilang.
            awaitRestoreThen(pendingColdToggle) { togglePlayPause() }
            return
        }
        if (snap.previewState?.mediaUri == null && sharedExoPlayer?.currentMediaItem == null) {
            val idx = snap.currentIndex.coerceIn(0, (snap.queue.size - 1).coerceAtLeast(0))
            if (idx in snap.queue.indices) playTrackAtIndex(snap.queue, idx, autoPlay = true)
            return
        }
        if (snap.errorMessage != null) {
            val idx = snap.currentIndex.coerceIn(0, (snap.queue.size - 1).coerceAtLeast(0))
            if (idx in snap.queue.indices) {
                playTrackAtIndex(snap.queue, idx, autoPlay = true)
            }
            return
        }
        runOnMain {
            val player = getOrCreateExoPlayer()
            if (isPlayerActivelyRunning(player) || currentGenDesiredPlayWhenReady) {
                currentGenDesiredPlayWhenReady = false
                player.playWhenReady = false
                player.pause()
                updateMusicStateAndNotify { st -> st.copy(isPlaying = false) }
            } else {
                currentGenDesiredPlayWhenReady = true
                ensurePlaybackServiceStarted()
                if (player.playbackState == Player.STATE_ENDED ||
                    (player.duration > 0L && player.currentPosition >= player.duration - 300L)
                ) {
                    lastHandledEndedGeneration = -1L
                    player.seekTo(0L)
                }
                player.playWhenReady = true
                player.play()
                updateMusicStateAndNotify { st -> st.copy(isPlaying = true) }
                ensurePositionTickerRunning()
            }
        }
    }

    fun pauseIfPlaying() {
        if (_musicState.value.activeItem == null) return
        currentGenDesiredPlayWhenReady = false
        runOnMain {
            sharedExoPlayer?.let { player ->
                player.playWhenReady = false
                if (player.isPlaying) {
                    player.pause()
                }
            }
        }
        updateMusicStateAndNotify { it.copy(isPlaying = false) }
    }

    fun requestSeekFraction(targetFraction: Float) {
        val currentPreview = _previewStateFlow.value ?: return
        val clamped = targetFraction.coerceIn(0f, 1f)
        // Sesi restore belum memuat audio: seek hanya menggeser
        // posisi lanjut, tanpa unduhan/buffering palsu. Play nanti
        // mulai dari posisi ini (pendingRestoreSeek).
        if (currentPreview.mediaUri == null && sharedExoPlayer?.currentMediaItem == null) {
            val duration = _musicState.value.durationMs
            if (duration > 0L) {
                pendingRestoreSeekMs = (clamped * duration).toLong()
                pendingRestoreSeekItemId = currentPreview.item.id
                updateMusicStateAndNotify {
                    it.copy(positionMs = pendingRestoreSeekMs)
                }
            }
            return
        }
        if (currentPreview.isCompleted) return
        val orchestrator = orchestratorProvider()
        val alreadyBuffered = orchestrator.isSeekTargetBufferedOnDisk(currentPreview.item.id, clamped)
        orchestrator.requestPreviewSeekTarget(currentPreview.item.id, clamped)
        val updated = currentPreview.copy(isBuffering = !alreadyBuffered)
        _previewStateFlow.value = updated
        updateMusicStateAndNotify {
            it.copy(
                previewState = updated,
                isBuffering = updated.isBuffering
            )
        }
    }

    fun stopPlayback() {
        runCatching { sessionPrefs.edit().clear().apply() }
        lastPersistedSessionKey = ""
        pendingRestoreSeekMs = 0L
        pendingRestoreSeekItemId = null
        val previousItemId = _musicState.value.activeItem?.id
        playGeneration.incrementAndGet()
        boundMediaGeneration = -1L
        boundMediaUri = null
        lastHandledEndedGeneration = -1L
        currentGenDesiredPlayWhenReady = false
        currentStreamItemId = ""

        synchronized(queueLock) {
            shuffleBackStack.clear()
            shuffleVisitedIds.clear()
            shuffleOrderIds.clear()
        }

        activeQueueScanJob?.cancel()
        activeQueueScanJob = null
        navScanToken.incrementAndGet()
        precomputeNextToken.incrementAndGet()
        precomputeNextJob?.cancel()
        precomputeNextJob = null
        precomputeScheduledKey = null
        precomputedNext = null
        restoreJob?.cancel()
        restoreJob = null
        pendingColdToggle.set(false)
        pendingColdNext.set(false)
        activePrepJob?.cancel()
        activePrepJob = null
        activeStreamObserverJob?.cancel()
        activeStreamObserverJob = null
        positionTickerJob?.cancel()
        positionTickerJob = null

        val orchestrator = runCatching { orchestratorProvider() }.getOrNull()
        if (previousItemId != null && orchestrator != null) {
            runCatching {
                orchestrator.cancelPreviewPreparation(previousItemId)
                orchestrator.clearActiveTransfer(previousItemId)
            }
        }

        _previewStateFlow.value = null
        val prevMode = _musicState.value.repeatMode
        val prevShuffle = _musicState.value.shuffleEnabled
        val resetState = BackgroundMusicState(
            autoAdvanceEnabled = prevMode != MusicRepeatMode.SINGLE,
            repeatMode = prevMode,
            sourceMode = _musicState.value.sourceMode,
            isOnline = isOnlineSafe(),
            shuffleEnabled = prevShuffle
        )
        _musicState.value = resetState
        onMusicStateChangedListener?.invoke(resetState)

        runOnMain {
            sharedExoPlayer?.let { player ->
                runCatching {
                    player.playWhenReady = false
                    player.stop()
                    player.clearMediaItems()
                }
            }
        }

        onRequestStopService?.invoke()
        if (!isRobolectric()) {
            runCatching {
                appContext.stopService(Intent(appContext, MusicPlaybackService::class.java))
            }
        }
    }

    /**
     * Dipanggil saat lagu saat ini selesai diputar (STATE_ENDED).
     * Otomatis memutar lagu berikutnya (berurutan atau acak) jika auto-advance aktif,
     * serta melewati lagu "Hanya di Cloud" saat perangkat offline.
     */
    internal fun onTrackPlaybackEnded(expectedGeneration: Long = playGeneration.get()) {
        val currentGen = playGeneration.get()
        if (expectedGeneration != currentGen) return
        if (boundMediaGeneration != currentGen && !isRobolectric()) return
        if (lastHandledEndedGeneration == currentGen) return
        lastHandledEndedGeneration = currentGen

        val snap = _musicState.value
        if (snap.repeatMode == MusicRepeatMode.SINGLE) {
            markPlaybackEndedCleanly()
            return
        }
        if (snap.repeatMode == MusicRepeatMode.REPEAT_ONE &&
            snap.currentIndex in snap.queue.indices
        ) {
            playTrackAtIndex(snap.queue, snap.currentIndex, autoPlay = true)
            return
        }
        if (snap.repeatMode == MusicRepeatMode.QUEUE && !hasNextTrack()) {
            markPlaybackEndedCleanly()
            return
        }

        val effectiveSource = effectiveSourceModeNow()
        if (effectiveSource == MusicSourceMode.BOTH) {
            val nextIndex = pickNextTrackIndexLocked(snap, recordHistory = true)
            if (nextIndex != null && nextIndex in snap.queue.indices) {
                playTrackAtIndex(
                    queue = snap.queue,
                    targetIndex = nextIndex,
                    autoPlay = true
                )
            } else {
                markPlaybackEndedCleanly()
            }
            return
        }

        val scanId = navScanToken.incrementAndGet()
        activeQueueScanJob?.cancel()
        activeQueueScanJob = engineScope.launch(Dispatchers.IO) {
            val nextIndex = resolveNextIndexOnIo(
                snap = snap,
                effectiveSource = effectiveSource,
                wrapAroundIfStartingFromCloud =
                    snap.repeatMode == MusicRepeatMode.REPEAT_QUEUE,
                recordHistory = true
            )
            if (playGeneration.get() != currentGen || navScanToken.get() != scanId) return@launch
            if (nextIndex != null && nextIndex in snap.queue.indices) {
                playTrackAtIndex(
                    queue = snap.queue,
                    targetIndex = nextIndex,
                    autoPlay = true,
                    cancelQueueScan = false
                )
            } else {
                markPlaybackEndedCleanly()
            }
        }
    }

    private fun markPlaybackEndedCleanly() {
        updateMusicStateAndNotify {
            it.copy(
                isPlaying = false,
                isPreparing = false,
                positionMs = if (it.durationMs > 0L) it.durationMs else it.positionMs
            )
        }
    }

    private fun playTrackAtIndex(
        queue: List<BackupItemEntity>,
        targetIndex: Int,
        autoPlay: Boolean,
        cancelQueueScan: Boolean = true
    ) {
        if (targetIndex !in queue.indices) return
        val item = queue[targetIndex]
        val previousItemId = _musicState.value.activeItem?.id
        val gen = playGeneration.incrementAndGet()
        navScanToken.incrementAndGet()
        if (cancelQueueScan) {
            activeQueueScanJob?.cancel()
            activeQueueScanJob = null
        }
        boundMediaGeneration = -1L
        boundMediaUri = null
        lastHandledEndedGeneration = -1L
        lastProgressPositionMs = -1L
        lastProgressAtElapsedMs = 0L
        stallHandledGeneration = -1L
        silentOverrunSinceElapsedMs = 0L
        silentOverrunBufferedMs = -1L
        currentGenDesiredPlayWhenReady = autoPlay
        currentStreamItemId = item.id

        synchronized(queueLock) {
            shuffleVisitedIds.add(item.id)
        }

        activePrepJob?.cancel()
        activeStreamObserverJob?.cancel()

        val orchestrator = orchestratorProvider()
        if (previousItemId != null && previousItemId != item.id) {
            runCatching { orchestrator.cancelPreviewPreparation(previousItemId) }
        }
        runCatching { orchestrator.clearPreviewSeekTarget(item.id) }

        runOnMain {
            if (playGeneration.get() != gen) return@runOnMain
            val player = getOrCreateExoPlayer()
            suppressPlayWhenReadyCallback = true
            try {
                if (!autoPlay) {
                    player.playWhenReady = false
                }
                player.stop()
                player.clearMediaItems()
            } finally {
                suppressPlayWhenReadyCallback = false
            }
        }

        val cleanTitle = item.displayName.substringBeforeLast('.').ifBlank { item.displayName }
        val initialPreview = InAppMediaPreviewState(
            item = item,
            mediaUri = null,
            isVideo = false,
            isAudio = true,
            audioTitle = cleanTitle,
            audioDurationMs = null,
            coverFile = null,
            coverPalette = CoverColorExtractor.DefaultPalette,
            mimeType = item.mimeType,
            isLoading = false,
            isBuffering = true,
            bufferedFraction = 0f,
            bufferedDurationSeconds = 0,
            requiredBufferSeconds = 5,
            isStreamedFromTelegram = true,
            errorMessage = null,
            loadedSnapshotFraction = 0f,
            snapshotVersion = 0,
            isCompleted = false
        )
        _previewStateFlow.value = initialPreview
        val order = if (_musicState.value.shuffleEnabled) {
            ensureShuffleOrder(queue, item.id)
        } else emptyList()
        updateMusicStateAndNotify { st ->
            val (hasPrev, hasNext) = computeNavFlags(queue, targetIndex, st.shuffleEnabled)
            st.copy(
                activeItem = item,
                previewState = initialPreview,
                queue = queue,
                shuffleOrderIds = order,
                currentIndex = targetIndex,
                isPlaying = autoPlay,
                isPreparing = true,
                isBuffering = true,
                hasPrevious = hasPrev,
                hasNext = hasNext,
                positionMs = 0L,
                durationMs = 0L,
                bufferedFraction = 0f,
                coverPalette = CoverColorExtractor.DefaultPalette,
                errorMessage = null
            )
        }

        if (autoPlay) {
            ensurePlaybackServiceStarted()
        }

        activePrepJob = engineScope.launch(Dispatchers.IO) {
            val initialCover = runCatching { orchestrator.getExistingPersistentCoverFile(item) }.getOrNull()
            val initialPalette = CoverColorExtractor.extractFromFile(initialCover)
            val isLocalAvailable = runCatching { orchestrator.isLocalSourceOrPreviewAvailable(item) }.getOrDefault(false)
            if (playGeneration.get() != gen) return@launch

            val effectiveSource = effectiveSourceModeNow()
            val sourceMismatch = when (effectiveSource) {
                MusicSourceMode.LOCAL -> !isLocalAvailable
                MusicSourceMode.CLOUD -> !isCloudOnlyMusicItem(item, isLocalAvailable)
                MusicSourceMode.BOTH -> false
            }
            if (sourceMismatch) {
                val snapNow = _musicState.value
                val fallbackIndex = findNextOfflinePlayableIndexOnIo(
                    queue = queue,
                    fromIndex = targetIndex,
                    activeId = item.id,
                    shuffleEnabled = snapNow.shuffleEnabled,
                    orchestrator = orchestrator,
                    wrapAroundIfStartingFromCloud = true,
                    recordHistory = false,
                    sourceMode = effectiveSource
                )
                if (playGeneration.get() != gen) return@launch
                if (fallbackIndex != null && fallbackIndex in queue.indices && fallbackIndex != targetIndex) {
                    playTrackAtIndex(
                        queue = queue,
                        targetIndex = fallbackIndex,
                        autoPlay = autoPlay,
                        cancelQueueScan = false
                    )
                    return@launch
                }
                val offlineMsg = when (effectiveSource) {
                    MusicSourceMode.CLOUD ->
                        "Sumber Cloud saja: tidak ada lagu lain berstatus Cloud saja di antrean"
                    else ->
                        "Mode offline: lagu ini hanya di cloud & tidak ada file offline lain di perangkat"
                }
                val offlineFailedPreview = InAppMediaPreviewState(
                    item = item,
                    mediaUri = null,
                    isVideo = false,
                    isAudio = true,
                    audioTitle = cleanTitle,
                    coverFile = initialCover,
                    coverPalette = initialPalette,
                    mimeType = item.mimeType,
                    isLoading = false,
                    isBuffering = false,
                    bufferedFraction = 0f,
                    errorMessage = offlineMsg,
                    loadedSnapshotFraction = 0f,
                    snapshotVersion = 0,
                    isCompleted = false
                )
                updatePreviewAndMusicState(gen) { st ->
                    st.copy(
                        previewState = offlineFailedPreview,
                        isPlaying = false,
                        isPreparing = false,
                        isBuffering = false,
                        bufferedFraction = 0f,
                        coverPalette = initialPalette,
                        errorMessage = offlineMsg
                    )
                }
                return@launch
            }

            val seededPreview = initialPreview.copy(
                coverFile = initialCover,
                coverPalette = initialPalette,
                isBuffering = !isLocalAvailable,
                bufferedFraction = if (isLocalAvailable) 1f else 0f,
                isStreamedFromTelegram = !isLocalAvailable,
                loadedSnapshotFraction = if (isLocalAvailable) 1f else 0f,
                isCompleted = isLocalAvailable
            )
            updatePreviewAndMusicState(gen) { state ->
                state.copy(
                    previewState = seededPreview,
                    isBuffering = seededPreview.isBuffering,
                    bufferedFraction = seededPreview.bufferedFraction,
                    coverPalette = initialPalette
                )
            }

            activeStreamObserverJob = engineScope.launch(Dispatchers.IO) {
                var lastEmittedBucket = -1
                var lastEmittedBuffering: Boolean? = null
                var lastEmittedCompleted: Boolean? = null
                var lastEmittedVersion = -1
                orchestrator.progressiveStreamMapFlow.collect { map ->
                    if (playGeneration.get() != gen) return@collect
                    val prog = map[item.id] ?: return@collect
                    val cur = _previewStateFlow.value ?: return@collect
                    if (cur.item.id != item.id) return@collect

                    val currentIsTgStream = cur.mediaUri?.scheme == ProgressiveTelegramDataSource.SCHEME_TG_STREAM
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

                    val updatedPreview = cur.copy(
                        mediaUri = resolvedUri,
                        isLoading = false,
                        isBuffering = prog.isBuffering,
                        bufferedFraction = nextBuffered,
                        bufferedDurationSeconds = prog.bufferedDurationSeconds,
                        requiredBufferSeconds = prog.requiredBufferSeconds,
                        loadedSnapshotFraction = if (prog.isCompleted) 1f else prog.snapshotFraction.coerceIn(0f, 1f),
                        snapshotVersion = prog.snapshotVersion,
                        isCompleted = prog.isCompleted
                    )
                    updatePreviewAndMusicState(gen) { st ->
                        st.copy(
                            previewState = updatedPreview,
                            isBuffering = updatedPreview.isBuffering,
                            bufferedFraction = updatedPreview.bufferedFraction
                        )
                    }
                    if (resolvedUri != null) {
                        bindMediaUriToExoPlayer(
                            gen = gen,
                            item = item,
                            mediaUri = resolvedUri,
                            preview = updatedPreview,
                            artworkBytes = loadCompressedArtworkBytes(updatedPreview.coverFile),
                            autoPlay = autoPlay
                        )
                    }
                }
            }

            val res = runCatching {
                orchestrator.prepareItemForPreviewOrOpen(item, isUserInteractive = true)
            }.getOrElse { Result.failure(it) }
            runCatching { onCacheMutated() }
            if (playGeneration.get() != gen) return@launch

            res.onSuccess { prepared ->
                val audioMeta = runCatching {
                    orchestrator.extractAudioMetadata(
                        item = item,
                        localFile = prepared.localCacheFile,
                        mediaUri = prepared.uri
                    )
                }.getOrNull()
                if (playGeneration.get() != gen) return@launch

                val cur = _previewStateFlow.value
                val keepExistingTgStream = cur?.mediaUri?.scheme == ProgressiveTelegramDataSource.SCHEME_TG_STREAM
                val resolvedUri = if (keepExistingTgStream) cur?.mediaUri ?: prepared.uri else prepared.uri
                val resolvedCover = audioMeta?.coverFile ?: initialCover
                    ?: runCatching { orchestrator.getExistingPersistentCoverFile(item) }.getOrNull()
                val resolvedPalette = CoverColorExtractor.extractFromFile(resolvedCover)
                val resolvedDurationMs = audioMeta?.durationMs?.takeIf { it > 0L }
                    ?: cur?.audioDurationMs?.takeIf { it > 0L }
                val enrichedPreview = InAppMediaPreviewState(
                    item = item,
                    mediaUri = resolvedUri,
                    isVideo = false,
                    isAudio = true,
                    audioTitle = audioMeta?.title ?: cur?.audioTitle ?: cleanTitle,
                    audioArtist = audioMeta?.artist ?: cur?.audioArtist,
                    audioAlbum = audioMeta?.album ?: cur?.audioAlbum,
                    audioLyrics = audioMeta?.lyrics ?: cur?.audioLyrics,
                    audioDurationMs = resolvedDurationMs,
                    coverFile = resolvedCover,
                    coverPalette = resolvedPalette,
                    mimeType = prepared.mimeType,
                    isLoading = false,
                    isBuffering = false,
                    bufferedFraction = 1f,
                    bufferedDurationSeconds = maxOf(cur?.bufferedDurationSeconds ?: 0, 5),
                    requiredBufferSeconds = 5,
                    isStreamedFromTelegram = prepared.isStreamedFromTelegram,
                    errorMessage = null,
                    loadedSnapshotFraction = 1f,
                    snapshotVersion = maxOf(cur?.snapshotVersion ?: 1, 1),
                    isCompleted = true
                )
                val artworkBytes = loadCompressedArtworkBytes(resolvedCover)
                updatePreviewAndMusicState(gen) { st ->
                    st.copy(
                        previewState = enrichedPreview,
                        isPreparing = false,
                        isBuffering = false,
                        bufferedFraction = 1f,
                        durationMs = if (resolvedDurationMs != null && resolvedDurationMs > 0L && st.durationMs <= 0L) {
                            resolvedDurationMs
                        } else if (resolvedDurationMs != null && resolvedDurationMs > st.durationMs) {
                            resolvedDurationMs
                        } else st.durationMs,
                        coverPalette = resolvedPalette,
                        errorMessage = null
                    )
                }
                bindMediaUriToExoPlayer(
                    gen = gen,
                    item = item,
                    mediaUri = resolvedUri,
                    preview = enrichedPreview,
                    artworkBytes = artworkBytes,
                    autoPlay = autoPlay
                )
            }.onFailure { err ->
                if (playGeneration.get() != gen) return@launch
                val snapNow = _musicState.value
                val effectiveSource = effectiveSourceModeNow()
                if (snapNow.autoAdvanceEnabled &&
                    ((effectiveSource == MusicSourceMode.LOCAL && !isLocalAvailable) ||
                        (effectiveSource == MusicSourceMode.CLOUD &&
                            !isCloudOnlyMusicItem(item, isLocalAvailable)))
                ) {
                    val fallbackIndex = findNextOfflinePlayableIndexOnIo(
                        queue = queue,
                        fromIndex = targetIndex,
                        activeId = item.id,
                        shuffleEnabled = snapNow.shuffleEnabled,
                        orchestrator = orchestrator,
                        wrapAroundIfStartingFromCloud = true,
                        recordHistory = false,
                        sourceMode = effectiveSource
                    )
                    if (playGeneration.get() != gen) return@launch
                    if (fallbackIndex != null && fallbackIndex in queue.indices && fallbackIndex != targetIndex) {
                        playTrackAtIndex(
                            queue = queue,
                            targetIndex = fallbackIndex,
                            autoPlay = autoPlay,
                            cancelQueueScan = false
                        )
                        return@launch
                    }
                }
                val errMsg = err.message ?: "Gagal memuat pratinjau media."
                val failedPreview = InAppMediaPreviewState(
                    item = item,
                    mediaUri = null,
                    isVideo = false,
                    isAudio = true,
                    audioTitle = cleanTitle,
                    coverFile = initialCover,
                    coverPalette = initialPalette,
                    mimeType = item.mimeType,
                    isLoading = false,
                    isBuffering = false,
                    bufferedFraction = 0f,
                    errorMessage = errMsg,
                    loadedSnapshotFraction = 0f,
                    snapshotVersion = 0,
                    isCompleted = false
                )
                updatePreviewAndMusicState(gen) { st ->
                    st.copy(
                        previewState = failedPreview,
                        isPlaying = false,
                        isPreparing = false,
                        isBuffering = false,
                        bufferedFraction = 0f,
                        coverPalette = initialPalette,
                        errorMessage = errMsg
                    )
                }
            }
        }
    }

    private fun updatePreviewAndMusicState(
        expectedGen: Long,
        transform: (BackgroundMusicState) -> BackgroundMusicState
    ) {
        if (playGeneration.get() != expectedGen) return
        var latestState: BackgroundMusicState? = null
        _musicState.update { current ->
            if (playGeneration.get() != expectedGen) current
            else {
                val updated = transform(current)
                _previewStateFlow.value = updated.previewState
                latestState = updated
                updated
            }
        }
        latestState?.let { onMusicStateChangedListener?.invoke(it) }
    }

    private fun updateMusicStateAndNotify(transform: (BackgroundMusicState) -> BackgroundMusicState) {
        val updated = _musicState.updateAndGetCompat(transform)
        persistSessionIfNeeded(updated)
        // Setiap perubahan antrean/posisi/acak/ulang/sumber/online
        // melewati sini; kunci precompute menentukan perlu hitung
        // ulang atau tidak.
        schedulePrecomputeNext(updated)
        onMusicStateChangedListener?.invoke(updated)
    }

    private fun persistSessionIfNeeded(st: BackgroundMusicState) {
        val active = st.activeItem ?: return
        if (st.queue.isEmpty()) return
        // Judul/artis metadata ikut disimpan agar mini player sesi
        // restore langsung menampilkan nama asli, bukan nama file.
        val metaPreview = st.previewState?.takeIf { it.item.id == active.id }
        val metaTitle = metaPreview?.audioTitle?.takeIf { it.isNotBlank() }
        val metaArtist = metaPreview?.audioArtist?.takeIf { it.isNotBlank() }
        val key = listOf(active.id, st.currentIndex, st.shuffleEnabled,
            st.repeatMode.name, st.sourceMode.name,
            st.queue.joinToString(",") { it.id },
            st.shuffleOrderIds.joinToString(","),
            metaTitle.orEmpty(), metaArtist.orEmpty()).joinToString("|")
        val posDelta = kotlin.math.abs(st.positionMs - lastPersistedPositionMs)
        if (key == lastPersistedSessionKey && posDelta < 5_000L) return
        lastPersistedSessionKey = key
        lastPersistedPositionMs = st.positionMs
        runCatching {
            sessionPrefs.edit()
                .putString("queue_ids", st.queue.joinToString("\n") { it.id })
                .putString("shuffle_ids", st.shuffleOrderIds.joinToString("\n"))
                .putString("active_id", active.id)
                .putInt("current_index", st.currentIndex)
                .putBoolean("shuffle", st.shuffleEnabled)
                .putString("repeat_mode", st.repeatMode.name)
                .putString("source_mode", st.sourceMode.name)
                .putLong("position_ms", st.positionMs)
                .putLong("duration_ms", st.durationMs)
                .putString("meta_title", metaTitle)
                .putString("meta_artist", metaArtist)
                .apply()
        }
    }

    /**
     * Pulihkan sesi antrean sebagai paused; tidak memuat audio.
     * Single-flight: pemanggil bersamaan (start app + ketukan widget
     * dingin) menunggu job yang sama, dan job-nya dikembalikan agar
     * ketukan dingin bisa menunggu restore selesai.
     */
    fun restoreSessionIfNeeded(): Job {
        synchronized(restoreLock) {
            restoreJob?.takeIf { it.isActive }?.let { return it }
            if (_musicState.value.activeItem != null) {
                return Job().apply { complete() }
            }
            val job = engineScope.launch(Dispatchers.IO) {
                runCatching {
                    val queueIds = sessionPrefs.getString("queue_ids", null)
                        ?.split("\n")?.filter { it.isNotBlank() } ?: return@runCatching
                    if (queueIds.isEmpty() || _musicState.value.activeItem != null) return@runCatching
                    val dao = com.example.ServiceLocator.getInstance(appContext).dao
                    // Hanya baris antrean yang diambil (per 900 id agar
                    // di bawah batas variabel SQLite), bukan seluruh
                    // tabel file; urutan mengikuti antrean tersimpan.
                    val queueItems = queueIds.chunked(RESTORE_QUEUE_QUERY_CHUNK)
                        .flatMap { chunk -> dao.getItemsByIds(chunk) }
                    val queue = reorderRestoredQueue(queueIds, queueItems)
                    if (queue.isEmpty()) return@runCatching
                    val activeId = sessionPrefs.getString("active_id", null)
                    val idx = queue.indexOfFirst { it.id == activeId }
                        .takeIf { it >= 0 }
                        ?: sessionPrefs.getInt("current_index", 0).coerceIn(0, queue.lastIndex)
                    val shuffle = sessionPrefs.getBoolean("shuffle", false)
                    val order = if (shuffle) {
                        val queueIdSet = queue.map { q -> q.id }.toSet()
                        val saved = sessionPrefs.getString("shuffle_ids", null)
                            ?.split("\n")?.filter { it in queueIdSet }
                            ?: emptyList()
                        val savedSet = saved.toSet()
                        val missing = queue.map { it.id }.filter { it !in savedSet }
                        (saved + missing).also { ord ->
                            synchronized(queueLock) {
                                shuffleOrderIds.clear(); shuffleOrderIds.addAll(ord)
                            }
                        }
                    } else emptyList()
                    val repeat = runCatching { MusicRepeatMode.valueOf(
                        sessionPrefs.getString("repeat_mode", MusicRepeatMode.QUEUE.name)!!) }
                        .getOrDefault(MusicRepeatMode.QUEUE)
                    val source = runCatching { MusicSourceMode.valueOf(
                        sessionPrefs.getString("source_mode", MusicSourceMode.BOTH.name)!!) }
                        .getOrDefault(MusicSourceMode.BOTH)
                    val active = queue[idx]
                    pendingRestoreSeekMs = sessionPrefs.getLong("position_ms", 0L).coerceAtLeast(0L)
                    pendingRestoreSeekItemId = active.id
                    val restoredDurationMs = sessionPrefs.getLong("duration_ms", 0L)
                    // Preview seed sesi restore: tanpa ini mini player
                    // hanya menampilkan nama (sampul/warna kosong) dan
                    // ketukan tidak membuka player penuh, karena dialog
                    // mensyaratkan previewState non-null — baru terisi
                    // setelah play. Sampul diambil dari cache persisten
                    // yang sudah ada saja (tanpa unduhan/audio), palet
                    // warna diekstrak darinya seperti jalur play biasa.
                    val restoredCover = runCatching {
                        orchestratorProvider().getExistingPersistentCoverFile(active)
                    }.getOrNull()
                    val restoredPalette = CoverColorExtractor.extractFromFile(restoredCover)
                    val restoredPreview = InAppMediaPreviewState(
                        item = active,
                        mediaUri = null,
                        isVideo = false,
                        isAudio = true,
                        audioTitle = sessionPrefs.getString("meta_title", null)
                            ?.takeIf { it.isNotBlank() }
                            ?: active.displayName.substringBeforeLast('.')
                                .ifBlank { active.displayName },
                        audioArtist = sessionPrefs.getString("meta_artist", null)
                            ?.takeIf { it.isNotBlank() },
                        audioDurationMs = restoredDurationMs.takeIf { it > 0L },
                        coverFile = restoredCover,
                        coverPalette = restoredPalette,
                        mimeType = active.mimeType,
                        isLoading = false,
                        isBuffering = false,
                        bufferedFraction = 0f,
                        requiredBufferSeconds = 5,
                        isStreamedFromTelegram = false,
                        errorMessage = null,
                        loadedSnapshotFraction = 0f,
                        snapshotVersion = 0,
                        isCompleted = false
                    )
                    if (_musicState.value.activeItem != null || !isActive) return@runCatching
                    _previewStateFlow.value = restoredPreview
                    updateMusicStateAndNotify { st ->
                        val (hasPrev, hasNext) = computeNavFlags(queue, idx, shuffle)
                        st.copy(activeItem = active, previewState = restoredPreview,
                            queue = queue, currentIndex = idx,
                            shuffleEnabled = shuffle, shuffleOrderIds = order,
                            repeatMode = repeat, sourceMode = source,
                            autoAdvanceEnabled = repeat != MusicRepeatMode.SINGLE,
                            isPlaying = false, isPreparing = false, isBuffering = false,
                            hasPrevious = hasPrev, hasNext = hasNext,
                            positionMs = pendingRestoreSeekMs,
                            durationMs = restoredDurationMs,
                            coverPalette = restoredPalette,
                            errorMessage = null)
                    }
                }
            }
            restoreJob = job
            return job
        }
    }

    private inline fun MutableStateFlow<BackgroundMusicState>.updateAndGetCompat(
        transform: (BackgroundMusicState) -> BackgroundMusicState
    ): BackgroundMusicState {
        while (true) {
            val prev = value
            val next = transform(prev)
            if (compareAndSet(prev, next)) return next
        }
    }

    private fun bindMediaUriToExoPlayer(
        gen: Long,
        item: BackupItemEntity,
        mediaUri: Uri,
        preview: InAppMediaPreviewState,
        artworkBytes: ByteArray?,
        autoPlay: Boolean
    ) {
        runOnMain {
            if (playGeneration.get() != gen) return@runOnMain
            val player = getOrCreateExoPlayer()
            val metadata = buildMediaMetadata(preview, item, artworkBytes)
            val alreadyBoundSameStream = boundMediaGeneration == gen && boundMediaUri == mediaUri
            if (alreadyBoundSameStream) {
                val currentMedia = player.currentMediaItem
                if (currentMedia != null &&
                    player.currentMediaItemIndex in 0 until player.mediaItemCount &&
                    currentMedia.mediaMetadata != metadata
                ) {
                    val updatedMedia = currentMedia.buildUpon()
                        .setMediaId(item.id)
                        .setMediaMetadata(metadata)
                        .build()
                    runCatching {
                        player.replaceMediaItem(player.currentMediaItemIndex, updatedMedia)
                    }
                }
                return@runOnMain
            }

            boundMediaGeneration = gen
            boundMediaUri = mediaUri
            val mediaItem = MediaItem.Builder()
                .setMediaId(item.id)
                .setUri(mediaUri)
                .setMediaMetadata(metadata)
                .build()
            val shouldPlay = currentGenDesiredPlayWhenReady && autoPlay
            player.playWhenReady = shouldPlay
            player.setMediaItem(mediaItem)
            if (pendingRestoreSeekMs > 0L) {
                // Hanya untuk lagu sesi restore itu sendiri; lagu
                // lain (next/prev sebelum play) mulai dari awal.
                if (pendingRestoreSeekItemId == item.id) {
                    player.seekTo(pendingRestoreSeekMs)
                }
                pendingRestoreSeekMs = 0L
                pendingRestoreSeekItemId = null
            }
            player.prepare()
            if (shouldPlay) {
                ensurePlaybackServiceStarted()
                ensurePositionTickerRunning()
            }
        }
    }

    private fun buildMediaMetadata(
        preview: InAppMediaPreviewState,
        item: BackupItemEntity,
        artworkBytes: ByteArray?
    ): MediaMetadata {
        val title = preview.audioTitle?.takeIf { it.isNotBlank() }
            ?: item.displayName.substringBeforeLast('.').ifBlank { item.displayName }
        val artist = preview.audioArtist?.takeIf { it.isNotBlank() } ?: "Pemutar Musik Koleksi"
        return MediaMetadata.Builder()
            .setTitle(title)
            .setDisplayTitle(title)
            .setArtist(artist)
            .setAlbumTitle(preview.audioAlbum?.takeIf { it.isNotBlank() })
            .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
            .setIsPlayable(true)
            .apply {
                if (artworkBytes != null && artworkBytes.isNotEmpty()) {
                    setArtworkData(artworkBytes, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
                }
            }
            .build()
    }

    private fun loadCompressedArtworkBytes(coverFile: File?): ByteArray? {
        if (coverFile == null || !coverFile.exists() || coverFile.length() <= 0L) return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(coverFile.absolutePath, bounds)
            val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
            if (maxDim <= 0) return null
            var inSample = 1
            while (maxDim / (inSample * 2) >= 384) {
                inSample *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = inSample
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            val bmp = BitmapFactory.decodeFile(coverFile.absolutePath, decodeOpts) ?: return null
            try {
                ByteArrayOutputStream().use { baos ->
                    bmp.compress(Bitmap.CompressFormat.JPEG, 82, baos)
                    val bytes = baos.toByteArray()
                    if (bytes.size <= 350_000) bytes else null
                }
            } finally {
                bmp.recycle()
            }
        }.getOrNull()
    }

    private fun ensurePlaybackServiceStarted() {
        serviceLaunchRequests.incrementAndGet()
        if (isRobolectric()) return
        runCatching {
            val intent = Intent(appContext, MusicPlaybackService::class.java)
            ContextCompat.startForegroundService(appContext, intent)
        }
    }

    private fun playerAudioBitrateBps(player: ExoPlayer): Int {
        for (group in player.currentTracks.groups) {
            for (i in 0 until group.length) {
                val format = group.getTrackFormat(i)
                val bitrate = maxOf(format.bitrate, format.averageBitrate)
                if (bitrate > 0) return bitrate
            }
        }
        return 0
    }

    /**
     * Durasi tampilan yang tidak lagi memakai max-merge buta: durasi
     * header yang menggelembung (file terpotong) dibatasi estimasi
     * ukuran/bitrate sehingga seekbar dan deteksi akhir lagu masuk akal.
     */
    private fun resolveSaneDurationMs(player: ExoPlayer): Long {
        val reported = maxOf(
            player.duration.coerceAtLeast(0L),
            _previewStateFlow.value?.audioDurationMs ?: 0L
        ).takeIf { it > 0L } ?: _musicState.value.durationMs
        val declaredBytes = _musicState.value.activeItem?.sizeBytes ?: 0L
        // Ukuran di database bisa ukuran file utuh sebelum terpotong;
        // ukuran berkas lokal sebenarnya yang menentukan isi nyata.
        val localBytes = actualLocalFileBytes()
        val sizeBytes = when {
            declaredBytes > 0L && localBytes > 0L -> minOf(declaredBytes, localBytes)
            localBytes > 0L -> localBytes
            else -> declaredBytes
        }
        return saneAudioDurationMs(reported, sizeBytes, playerAudioBitrateBps(player))
    }

    private fun actualLocalFileBytes(): Long {
        val uri = _previewStateFlow.value?.mediaUri ?: return 0L
        if (uri.scheme != "file") return 0L
        val key = uri.toString()
        if (key == cachedLocalFileUri) return cachedLocalFileBytes
        val bytes = runCatching { uri.path?.let { File(it).length() } ?: 0L }
            .getOrDefault(0L)
        cachedLocalFileUri = key
        cachedLocalFileBytes = bytes
        return bytes
    }

    private fun syncStateFromExoPlayer(player: ExoPlayer) {
        val active = currentGenDesiredPlayWhenReady && isPlayerActivelyRunning(player)
        val existingDur = resolveSaneDurationMs(player)
        val pos = player.currentPosition.coerceAtLeast(0L)
            .let { if (existingDur > 0L) it.coerceAtMost(existingDur) else it }

        val curPreview = _previewStateFlow.value
        val updatedPreview = if (existingDur > 0L && curPreview != null && (curPreview.audioDurationMs ?: 0L) != existingDur) {
            curPreview.copy(audioDurationMs = existingDur).also { _previewStateFlow.value = it }
        } else curPreview

        val prev = _musicState.value
        val stateChangedForNotif = prev.isPlaying != active || (prev.durationMs <= 0L && existingDur > 0L)
        _musicState.update { st ->
            st.copy(
                previewState = updatedPreview ?: st.previewState,
                isPlaying = active,
                positionMs = pos,
                durationMs = existingDur
            )
        }
        // Heartbeat berkala agar MusicPlaybackService dapat memulihkan
        // notifikasi kontrol bila sempat hilang/dibersihkan sistem,
        // tanpa memposting ulang notifikasi pada setiap tick posisi.
        val nowMs = System.currentTimeMillis()
        val heartbeatDue = active && nowMs - lastNotificationHeartbeatMs >= NOTIFICATION_HEARTBEAT_MS
        if (stateChangedForNotif || heartbeatDue) {
            lastNotificationHeartbeatMs = nowMs
            onMusicStateChangedListener?.invoke(_musicState.value)
        }
    }

    private fun ensurePositionTickerRunning() {
        val currentTicker = positionTickerJob
        if (currentTicker != null && currentTicker.isActive) return
        // WAJIB di Main: engineScope berjalan di Dispatchers.IO, sehingga
        // runOnMain() di sana hanya memposting callback secara asinkron.
        // Versi lama membaca keepRunning sebelum callback itu berjalan,
        // selalu mendapat false, dan ticker berhenti setelah satu putaran —
        // itulah sebabnya positionMs (dan progress bar mini di Beranda)
        // tidak pernah bergerak, sementara pemutar penuh yang membaca
        // ExoPlayer langsung tetap normal.
        positionTickerJob = engineScope.launch(Dispatchers.Main.immediate) {
            var onlineCheckTicks = 0
            while (isActive) {
                // Banner lokal sementara mengikuti jaringan tanpa
                // mengubah pilihan awal; cek berkala saja di Vivo.
                if (onlineCheckTicks++ % 6 == 0) refreshSourceOnlineState()
                val player = sharedExoPlayer
                if (player == null) break
                syncStateFromExoPlayer(player)
                if (checkPrematureEndOrStall(player)) break
                if (!isPlayerActivelyRunning(player)) break
                delay(350L)
            }
        }
    }

    /**
     * Jaring pengaman file rusak/terpotong: bila posisi mencapai durasi
     * masuk akal tanpa data terbuffer di depan (EOF prematur), atau
     * posisi membeku lama padahal seharusnya bermain dan buffer habis,
     * lagu dianggap selesai dan antrean lanjut — tidak pernah bisu
     * menggantung. Mengembalikan true bila ticker harus berhenti.
     */
    private fun checkPrematureEndOrStall(player: ExoPlayer): Boolean {
        val gen = playGeneration.get()
        if (boundMediaGeneration != gen) return false
        if (!currentGenDesiredPlayWhenReady || player.playerError != null) return false
        val state = player.playbackState
        if (state != Player.STATE_READY && state != Player.STATE_BUFFERING) return false
        val positionMs = player.currentPosition.coerceAtLeast(0L)
        val bufferedMs = player.bufferedPosition.coerceAtLeast(0L)
        val saneDurationMs = _musicState.value.durationMs
        val nowElapsed = android.os.SystemClock.elapsedRealtime()

        if (positionMs > 10_000L) {
            // Lagu terbukti berjalan sehat; reset jatah lewati-error.
            consecutiveErrorSkips = 0
        }
        // Seek mundur (mis. ketuk baris lirik saat lagu hampir habis
        // untuk kembali ke tengah) membuat posisi jauh di bawah
        // high-water mark lama. Tanpa reset, lastProgressAtElapsedMs
        // membeku sejak sebelum seek: timer stall terus menua walau
        // lagu bermain sehat, dan begitu buffered sesaat menyentuh
        // posisi (>10 detik setelah seek) lagu dianggap macet lalu
        // antrean lanjut sendiri. Lompatan mundur besar = seek:
        // baseline progres dan clock bisu dimulai ulang dari posisi
        // baru. (onPositionDiscontinuity juga mereset; ini jaring
        // pengaman bila callback itu terlewat.)
        if (lastProgressPositionMs > 0L && positionMs < lastProgressPositionMs - 3_000L) {
            resetEndWatchdogsAfterSeek(positionMs, nowElapsed)
        }
        if (lastProgressPositionMs < 0L || positionMs > lastProgressPositionMs + 200L) {
            lastProgressPositionMs = positionMs
            lastProgressAtElapsedMs = nowElapsed
        }

        // Clock bisu: posisi maju melewati data terbuffer terakhir
        // tanpa error/STATE_ENDED. Hanya dihitung saat benar-benar
        // bermain (STATE_READY + isPlaying, bukan jeda/buffering/
        // tertekan fokus audio) dan harus bertahan sesaat dengan
        // buffered yang tidak ikut maju, agar seek/streaming sehat
        // yang buffernya sedang mengejar tidak ikut terpotong.
        val silentOverrun = state == Player.STATE_READY &&
            player.isPlaying &&
            player.playbackSuppressionReason == Player.PLAYBACK_SUPPRESSION_REASON_NONE &&
            isPositionBeyondBufferedData(positionMs, bufferedMs)
        if (!silentOverrun) {
            silentOverrunSinceElapsedMs = 0L
            silentOverrunBufferedMs = -1L
        } else if (silentOverrunSinceElapsedMs == 0L ||
            bufferedMs > silentOverrunBufferedMs + 500L
        ) {
            silentOverrunSinceElapsedMs = nowElapsed
            silentOverrunBufferedMs = bufferedMs
        }
        val silentClock = silentOverrun &&
            silentOverrunSinceElapsedMs > 0L &&
            nowElapsed - silentOverrunSinceElapsedMs >= SILENT_OVERRUN_TIMEOUT_MS

        val prematureEnd = isPrematureAudioEnd(positionMs, saneDurationMs, bufferedMs)
        val previewCompleted = _previewStateFlow.value?.isCompleted == true
        val stalled = previewCompleted &&
            positionMs > 5_000L &&
            bufferedMs <= positionMs + 1_500L &&
            lastProgressAtElapsedMs > 0L &&
            nowElapsed - lastProgressAtElapsedMs >= STALL_TIMEOUT_MS
        if (!prematureEnd && !stalled && !silentClock) return false
        if (stallHandledGeneration == gen) return true
        stallHandledGeneration = gen
        onTrackPlaybackEnded(gen)
        return true
    }

    /**
     * Seek (lirik/slider/notifikasi) membatalkan semua bukti
     * akhir-lagu yang terkumpul sebelum seek: baseline progres
     * stall, clock bisu, dan penanda ended yang sudah ditangani
     * bila posisi baru jauh dari akhir, agar akhir lagu yang
     * sebenarnya nanti tetap memajukan antrean.
     */
    private fun resetEndWatchdogsAfterSeek(
        positionMs: Long,
        nowElapsedMs: Long = android.os.SystemClock.elapsedRealtime()
    ) {
        lastProgressPositionMs = positionMs.coerceAtLeast(0L)
        lastProgressAtElapsedMs = nowElapsedMs
        silentOverrunSinceElapsedMs = 0L
        silentOverrunBufferedMs = -1L
        val durationMs = _musicState.value.durationMs
        if (durationMs <= 0L || positionMs < durationMs - 1_000L) {
            lastHandledEndedGeneration = -1L
            if (stallHandledGeneration == playGeneration.get()) {
                stallHandledGeneration = -1L
            }
        }
    }

    private fun normalizeAudioQueue(
        item: BackupItemEntity,
        queue: List<BackupItemEntity>
    ): List<BackupItemEntity> {
        val distinct = queue.distinctBy { it.id }
        return if (distinct.any { it.id == item.id }) distinct else listOf(item) + distinct
    }

    internal val playerListener = object : Player.Listener {
        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            sharedExoPlayer?.let { attachEqualizer(it) }
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int
        ) {
            if (boundMediaGeneration != playGeneration.get()) return
            // Seek dari mana pun (ketuk lirik, slider, notifikasi)
            // mereset watchdog akhir-lagu; tanpa ini seek mundur
            // dekat akhir lagu membuat timer stall basi memajukan
            // antrean sendiri beberapa saat kemudian.
            resetEndWatchdogsAfterSeek(newPosition.positionMs)
            ensurePositionTickerRunning()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val player = sharedExoPlayer ?: return
            when (playbackState) {
                Player.STATE_BUFFERING -> {
                    val running = isPlayerActivelyRunning(player)
                    updateMusicStateAndNotify {
                        it.copy(
                            isBuffering = true,
                            isPlaying = running
                        )
                    }
                }
                Player.STATE_READY -> {
                    val curPreview = _previewStateFlow.value
                    val resolvedDur = resolveSaneDurationMs(player)
                    val updatedPreview = if (resolvedDur > 0L && curPreview != null && (curPreview.audioDurationMs ?: 0L) != resolvedDur) {
                        curPreview.copy(audioDurationMs = resolvedDur).also { _previewStateFlow.value = it }
                    } else curPreview
                    val running = isPlayerActivelyRunning(player)
                    updateMusicStateAndNotify {
                        it.copy(
                            previewState = updatedPreview ?: it.previewState,
                            isPreparing = false,
                            isBuffering = false,
                            isPlaying = running,
                            durationMs = resolvedDur,
                            errorMessage = null
                        )
                    }
                    if (running) {
                        ensurePositionTickerRunning()
                    }
                }
                Player.STATE_ENDED -> {
                    val endedGen = boundMediaGeneration
                    mainHandler.post {
                        // Bila pengguna seek mundur sebelum post ini
                        // berjalan, player sudah tidak ENDED lagi;
                        // jangan majukan antrean dari event basi.
                        if (sharedExoPlayer?.playbackState == Player.STATE_ENDED) {
                            onTrackPlaybackEnded(endedGen)
                        }
                    }
                }
                Player.STATE_IDLE -> {
                    if (!suppressPlayWhenReadyCallback &&
                        boundMediaGeneration == playGeneration.get() &&
                        !_musicState.value.isPreparing
                    ) {
                        _musicState.update { it.copy(isBuffering = false, isPlaying = false) }
                    }
                }
            }
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (suppressPlayWhenReadyCallback) return
            if (boundMediaGeneration != playGeneration.get()) return
            currentGenDesiredPlayWhenReady = playWhenReady
            val player = sharedExoPlayer ?: return
            val running = playWhenReady && isPlayerActivelyRunning(player)
            updateMusicStateAndNotify { st ->
                st.copy(isPlaying = running)
            }
            if (running) {
                ensurePlaybackServiceStarted()
                ensurePositionTickerRunning()
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (suppressPlayWhenReadyCallback) return
            if (boundMediaGeneration != playGeneration.get()) return
            val player = sharedExoPlayer
            val running = currentGenDesiredPlayWhenReady &&
                (isPlaying || (player != null && isPlayerActivelyRunning(player)))
            updateMusicStateAndNotify { st ->
                st.copy(
                    isPlaying = running,
                    isPreparing = if (running) false else st.isPreparing
                )
            }
            if (running) {
                ensurePlaybackServiceStarted()
                ensurePositionTickerRunning()
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            val snap = _musicState.value
            val active = snap.activeItem
            val errGen = playGeneration.get()
            val snapshotNavToken = navScanToken.get()
            val errorPositionMs = sharedExoPlayer?.currentPosition?.coerceAtLeast(0L)
                ?: snap.positionMs
            if (active != null && shouldAdvanceOnPlayerError(error.errorCode, errorPositionMs)) {
                if (snap.autoAdvanceEnabled && consecutiveErrorSkips < MAX_CONSECUTIVE_ERROR_SKIPS) {
                    // File rusak/terpotong: anggap lagu selesai dan lanjut
                    // ke lagu berikutnya, jangan berhenti bisu.
                    consecutiveErrorSkips++
                    mainHandler.post { onTrackPlaybackEnded(errGen) }
                } else {
                    publishPlayerErrorState(
                        errGen,
                        "File audio rusak atau terpotong; ketuk Putar untuk coba lagi"
                    )
                }
                return
            }
            if (active != null && snap.autoAdvanceEnabled && !isOnlineSafe()) {
                engineScope.launch(Dispatchers.IO) {
                    val orchestrator = orchestratorProvider()
                    val hasLocal = runCatching {
                        orchestrator.isLocalSourceOrPreviewAvailable(active)
                    }.getOrDefault(false)
                    if (!hasLocal && !isOnlineSafe() &&
                        playGeneration.get() == errGen &&
                        navScanToken.get() == snapshotNavToken
                    ) {
                        val nextIdx = findNextOfflinePlayableIndexOnIo(
                            queue = snap.queue,
                            fromIndex = snap.currentIndex,
                            activeId = active.id,
                            shuffleEnabled = snap.shuffleEnabled,
                            orchestrator = orchestrator,
                            wrapAroundIfStartingFromCloud = false,
                            recordHistory = false
                        )
                        if (nextIdx != null &&
                            nextIdx in snap.queue.indices &&
                            playGeneration.get() == errGen &&
                            navScanToken.get() == snapshotNavToken
                        ) {
                            playTrackAtIndex(
                                queue = snap.queue,
                                targetIndex = nextIdx,
                                autoPlay = true,
                                cancelQueueScan = false
                            )
                            return@launch
                        }
                    }
                    if (playGeneration.get() == errGen && navScanToken.get() == snapshotNavToken) {
                        publishPlayerErrorState(errGen)
                    }
                }
                return
            }
            if (playGeneration.get() == errGen && navScanToken.get() == snapshotNavToken) {
                publishPlayerErrorState(errGen)
            }
        }
    }

    private fun publishPlayerErrorState(
        expectedGen: Long,
        msg: String = "Gagal memuat stream audio; ketuk Putar untuk coba lagi"
    ) {
        if (playGeneration.get() != expectedGen) return
        val curPreview = _previewStateFlow.value
        val updatedPreview = curPreview?.copy(errorMessage = msg, isBuffering = false)
        _previewStateFlow.value = updatedPreview
        updateMusicStateAndNotify {
            if (playGeneration.get() != expectedGen) it
            else it.copy(
                previewState = updatedPreview,
                isPlaying = false,
                isPreparing = false,
                isBuffering = false,
                errorMessage = msg
            )
        }
    }

    /**
     * Pembungkus Player untuk MediaSession sehingga tombol Next, Previous, Play/Pause, dan Shuffle pada
     * notifikasi media, layar kunci, serta headset Bluetooth langsung mengontrol antrean mesin musik.
     */
    private inner class MusicSessionForwardingPlayer(
        player: ExoPlayer
    ) : ForwardingPlayer(player) {

        override fun getAvailableCommands(): Player.Commands {
            return super.getAvailableCommands().buildUpon()
                .add(Player.COMMAND_SEEK_TO_NEXT)
                .add(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                .add(Player.COMMAND_SEEK_TO_PREVIOUS)
                .add(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                .add(Player.COMMAND_SET_SHUFFLE_MODE)
                .build()
        }

        override fun isCommandAvailable(command: Int): Boolean {
            return when (command) {
                Player.COMMAND_SEEK_TO_NEXT,
                Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM -> hasNextTrack()
                Player.COMMAND_SEEK_TO_PREVIOUS,
                Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM ->
                    hasPreviousTrack() || wrappedPlayer.currentPosition > 0L
                Player.COMMAND_SET_SHUFFLE_MODE -> true
                else -> super.isCommandAvailable(command)
            }
        }

        override fun getShuffleModeEnabled(): Boolean = _musicState.value.shuffleEnabled

        override fun setShuffleModeEnabled(shuffleModeEnabled: Boolean) {
            setShuffleEnabled(shuffleModeEnabled)
        }

        override fun hasNextMediaItem(): Boolean = hasNextTrack()

        override fun hasPreviousMediaItem(): Boolean =
            hasPreviousTrack() || wrappedPlayer.currentPosition > 0L

        override fun seekToNext() {
            skipToNext()
        }

        override fun seekToNextMediaItem() {
            skipToNext()
        }

        override fun seekToPrevious() {
            if (!skipToPrevious()) {
                wrappedPlayer.seekTo(0L)
            }
        }

        override fun seekToPreviousMediaItem() {
            if (!skipToPrevious()) {
                wrappedPlayer.seekTo(0L)
            }
        }
    }

    private companion object {
        const val NOTIFICATION_HEARTBEAT_MS = 5_000L
        const val MAX_CONSECUTIVE_ERROR_SKIPS = 10
        const val STALL_TIMEOUT_MS = 10_000L
        const val SILENT_OVERRUN_TIMEOUT_MS = 2_500L
    }
}
