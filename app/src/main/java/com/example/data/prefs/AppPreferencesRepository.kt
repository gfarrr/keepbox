package com.example.data.prefs

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private val Context.dataStore by preferencesDataStore(name = "gfar_backup_preferences")
private val Context.workerInternalDataStore by preferencesDataStore(name = "gfar_worker_internal_state")

enum class NetworkPolicyMode(val label: String, val description: String) {
    WIFI_ONLY("Wi-Fi saja", "Hanya mencadangkan saat terhubung ke Wi-Fi (tanpa kuota seluler)"),
    CELLULAR_ONLY("Data seluler saja", "Hanya mencadangkan saat menggunakan jaringan data seluler"),
    WIFI_AND_CELLULAR("Wi-Fi + data seluler", "Menggunakan jaringan aktif apa pun yang tersedia")
}

/**
 * Konfigurasi terpusat Kecepatan Upload untuk seluruh jalur antrean upload (manual maupun Auto Backup).
 * Terintegrasi dengan pengaturan jumlah upload bersamaan (1..5 file) dan tetap mematuhi
 * batas rate limit Telegram Bot API (termasuk HTTP 429 retry_after serta retry bertahap).
 */
enum class UploadSpeedMode(
    val label: String,
    val badgeLabel: String,
    val description: String,
    val interChunkDelayMs: Long,
    val interItemDelayMs: Long,
    val baseRetryDelaySeconds: Long,
    val retryAfterSafetyBufferSeconds: Long,
    val slotStaggerDelayMs: Long = 0L,
    val ioBufferSizeBytes: Int = 256 * 1024,
    val streamPacingDelayMs: Long = 0L,
    val maxRetryAttempts: Int = 5,
    val maxConcurrentUploads: Int = 5
) {
    LAMBAT(
        label = "Lambat",
        badgeLabel = "Lambat (Hemat Bandwidth)",
        description = "Pembatasan laju request dan throttling stream (buffer 128 KB, jeda 1,2 dtk antar bagian, 1,5 dtk antar file) khusus untuk menghemat bandwidth pada koneksi terbatas.",
        interChunkDelayMs = 1_200L,
        interItemDelayMs = 1_500L,
        baseRetryDelaySeconds = 15L,
        retryAfterSafetyBufferSeconds = 3L,
        slotStaggerDelayMs = 300L,
        ioBufferSizeBytes = 128 * 1024,
        streamPacingDelayMs = 4L
    ),
    SEDANG(
        label = "Sedang",
        badgeLabel = "Sedang (Default)",
        description = "Konfigurasi seimbang tanpa pembatasan stream (buffer 512 KB, jeda ringan 50 ms antar bagian, 80 ms antar file) agar tetap kencang namun ramah rate limit.",
        interChunkDelayMs = 50L,
        interItemDelayMs = 80L,
        baseRetryDelaySeconds = 8L,
        retryAfterSafetyBufferSeconds = 2L,
        slotStaggerDelayMs = 0L,
        ioBufferSizeBytes = 512 * 1024,
        streamPacingDelayMs = 0L
    ),
    CEPAT(
        label = "Cepat",
        badgeLabel = "Cepat (Optimal)",
        description = "Kecepatan penuh tanpa jeda maupun pembatasan stream (buffer turbo 1 MB, paralel penuh) dengan tetap mematuhi rate limit HTTP 429 Telegram.",
        interChunkDelayMs = 0L,
        interItemDelayMs = 0L,
        baseRetryDelaySeconds = 4L,
        retryAfterSafetyBufferSeconds = 1L,
        slotStaggerDelayMs = 0L,
        ioBufferSizeBytes = 1024 * 1024,
        streamPacingDelayMs = 0L
    );

    /**
     * Menghitung durasi tunggu retry bertahap (exponential backoff) atau berdasarkan nilai
     * retry_after dari respons HTTP 429 Telegram Bot API.
     */
    fun computeRetryDelaySeconds(retryCount: Int, retryAfterHeaderSeconds: Int? = null): Long {
        if (retryAfterHeaderSeconds != null && retryAfterHeaderSeconds > 0) {
            return (retryAfterHeaderSeconds.toLong() + retryAfterSafetyBufferSeconds).coerceIn(1L, 3600L)
        }
        val safeAttempt = retryCount.coerceIn(0, 4)
        return ((1L shl safeAttempt) * baseRetryDelaySeconds).coerceIn(baseRetryDelaySeconds, 300L)
    }

    /**
     * Menentukan jumlah upload bersamaan efektif berdasarkan pilihan pengguna (1..5)
     * serta kondisi perangkat (memori bebas) dan kualitas koneksi.
     */
    fun resolveEffectiveConcurrency(
        userConfiguredConcurrency: Int,
        isLowMemory: Boolean = false,
        isSlowConnection: Boolean = false
    ): Int {
        val clamped = userConfiguredConcurrency.coerceIn(1, 5)
        if (isLowMemory) return 1
        if (isSlowConnection) {
            return when (this) {
                LAMBAT -> 1
                SEDANG -> clamped.coerceAtMost(2)
                CEPAT -> clamped.coerceAtMost(3)
            }
        }
        return clamped
    }
}

/**
 * Opsi penghapusan cache pratinjau otomatis sesuai pengaturan pengguna:
 * "Off", "5 menit", "15 menit", "30 menit", "1 jam", "5 jam", "24 jam".
 */
enum class AutoClearCacheInterval(val label: String, val intervalMillis: Long) {
    OFF("Off", 0L),
    MIN_5("5 menit", 5 * 60_000L),
    MIN_15("15 menit", 15 * 60_000L),
    MIN_30("30 menit", 30 * 60_000L),
    HOUR_1("1 jam", 60 * 60_000L),
    HOUR_5("5 jam", 5 * 3_600_000L),
    HOUR_24("24 jam", 24 * 3_600_000L)
}

data class MediaStoreVolumeCheckpoint(
    val volumeName: String,
    val mediaStoreVersion: String = "",
    val lastGenerationAdded: Long = 0L,
    val lastGenerationModified: Long = 0L,
    val lastDateAddedSec: Long = 0L,
    val lastDateModifiedSec: Long = 0L,
    val lastMaxMediaId: Long = 0L,
    val initialBaselineEstablished: Boolean = false,
    val updatedAtMillis: Long = 0L
) {
    fun serialize(): String {
        val safeVersion = mediaStoreVersion.replace("|", "_")
        return listOf(
            volumeName.replace("|", "_"),
            safeVersion,
            lastGenerationAdded.toString(),
            lastGenerationModified.toString(),
            lastDateAddedSec.toString(),
            lastDateModifiedSec.toString(),
            lastMaxMediaId.toString(),
            if (initialBaselineEstablished) "1" else "0",
            updatedAtMillis.toString()
        ).joinToString("|")
    }

    companion object {
        fun deserialize(volumeName: String, raw: String?): MediaStoreVolumeCheckpoint {
            if (raw.isNullOrBlank()) return MediaStoreVolumeCheckpoint(volumeName = volumeName)
            val parts = raw.split("|")
            if (parts.size < 9) return MediaStoreVolumeCheckpoint(volumeName = volumeName)
            return MediaStoreVolumeCheckpoint(
                volumeName = parts[0].ifBlank { volumeName },
                mediaStoreVersion = parts[1],
                lastGenerationAdded = parts[2].toLongOrNull() ?: 0L,
                lastGenerationModified = parts[3].toLongOrNull() ?: 0L,
                lastDateAddedSec = parts[4].toLongOrNull() ?: 0L,
                lastDateModifiedSec = parts[5].toLongOrNull() ?: 0L,
                lastMaxMediaId = parts[6].toLongOrNull() ?: 0L,
                initialBaselineEstablished = parts[7] == "1",
                updatedAtMillis = parts[8].toLongOrNull() ?: 0L
            )
        }
    }
}

@Immutable
data class BackupSettingsState(
    val autoBackupEnabled: Boolean = true,
    val standby24x7Enabled: Boolean = true,
    val backupPhotos: Boolean = true,
    val backupVideos: Boolean = true,
    val backupDocuments: Boolean = true,
    val networkPolicy: NetworkPolicyMode = NetworkPolicyMode.WIFI_AND_CELLULAR,
    val uploadSpeedMode: UploadSpeedMode = UploadSpeedMode.SEDANG,
    val maxConcurrentUploads: Int = 1,
    val deferLargeFilesOnCellular: Boolean = false,
    val requireCharging: Boolean = false,
    val pauseOnLowBattery: Boolean = false,
    val forwardLogsToTelegram: Boolean = true,
    val chunkSizeMiB: Int = 15,
    val darkThemeMode: String = "DARK", // DARK, LIGHT, SYSTEM
    val themeColorPreset: String = "SENJA_CYAN", // SENJA_CYAN (bawaan), AURORA, EMERALD_GOLD, ROSE_VIOLET, SUNSET_AMBER, FOREST_TEAL, OCEAN_BLUE
    val autoClearCacheInterval: AutoClearCacheInterval = AutoClearCacheInterval.OFF,
    val lastCacheClearedAt: Long = 0L,
    val lastCatalogSnapshotAt: Long = 0L,
    val lastReconciliationAt: Long = 0L,
    val deletedHiddenUris: Set<String> = emptySet(),
    val deletedLocalOnlyUris: Set<String> = emptySet(),
    val activityHistoryClearedAtMillis: Long = 0L,
    val dismissedActivityItemKeys: Set<String> = emptySet(),
    // Beta.14: teruskan notifikasi ke Bot Notifikasi. Mati secara bawaan,
    // daftar aplikasi kosong sampai pengguna memilih sendiri.
    val notificationForwardingEnabled: Boolean = false,
    val notificationSelectedPackages: Set<String> = emptySet(),
    val notificationIncludeKeywords: String = "",
    val notificationExcludeKeywords: String = "",
    val notificationEmergencyStopped: Boolean = false,
    val eqEnabled: Boolean = false,
    val eqPreset: String = "FLAT",
    val eqBandLevelsMb: List<Int> = listOf(0, 0, 0, 0, 0),
    // Bass/Treble Boost berdiri sendiri dari preset & slider band:
    // mengubah boost tidak menulis ulang band/preset, dan sebaliknya.
    val eqBassBoostMb: Int = 0,
    val eqTrebleBoostMb: Int = 0,
    // Penguat suara (preamp) khusus saat EQ menyala, -1000..+1000 mB
    // (-10..+10 dB). Bawaan +3 dB untuk mengompensasi penurunan headroom
    // maksimum mesin EQ agar suara tidak terasa mengecil. Berdiri sendiri
    // dari preset/band dan Bass/Treble Boost.
    val eqPreampGainMb: Int = 300,
    val appLanguage: String = "id",
    val lyricsTargetLanguage: String = "id",
    // Terjemahan lirik AI (opsional, kunci milik pengguna di vault terenkripsi).
    val lyricsTranslationSource: String = "mymemory", // mymemory | ai
    val lyricsAiProvider: String = "gemini", // gemini | openai | custom
    val lyricsAiModel: String = "",
    val lyricsAiBaseUrl: String = "",
    val lyricsAiTemperature: Float = 0.3f,
    // Instruksi gaya tambahan pengguna untuk prompt terjemahan AI.
    // Kosong secara bawaan; dibersihkan/dibatasi sebelum masuk prompt.
    val lyricsAiCustomInstruction: String = "",
    // Menu atas Koleksi yang disembunyikan pengguna (tampilan saja).
    val collectionHiddenMenus: Set<String> = emptySet(),
    // Mode Performa pilihan pengguna: efek visual diringankan.
    // Mati secara bawaan agar tampilan sekarang tidak berubah.
    val performanceModeEnabled: Boolean = false
)

class AppPreferencesRepository(private val context: Context) {

    // Cermin sinkron device-protected untuk dua saklar lifecycle: snapshot
    // DataStore belum terhidrasi pada proses dingin (boot/START_STICKY) dan
    // default-nya true, sehingga user yang mematikan auto/standby bisa
    // "dihidupkan lagi" oleh jalur main-thread.
    private val lifecycleMirror: android.content.SharedPreferences by lazy {
        val appCtx = context.applicationContext
        val storageCtx = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) {
            appCtx.createDeviceProtectedStorageContext()
        } else {
            appCtx
        }
        storageCtx.getSharedPreferences("lifecycle_flags_mirror", Context.MODE_PRIVATE)
    }

    private fun readLifecycleMirror(): BackupSettingsState {
        val prefs = runCatching { lifecycleMirror }.getOrNull() ?: return BackupSettingsState()
        if (!prefs.contains("auto_backup_enabled") && !prefs.contains("standby_24x7_enabled")) {
            return BackupSettingsState()
        }
        return BackupSettingsState(
            autoBackupEnabled = prefs.getBoolean("auto_backup_enabled", true),
            standby24x7Enabled = prefs.getBoolean("standby_24x7_enabled", true),
            notificationForwardingEnabled = prefs.getBoolean("notification_forwarding_enabled", false),
            notificationSelectedPackages = prefs.getStringSet("notification_selected_packages", emptySet()) ?: emptySet(),
            notificationEmergencyStopped = prefs.getBoolean("notification_emergency_stopped", false)
        )
    }

    @Volatile private var lastMirrorAuto: Boolean? = null
    @Volatile private var lastMirrorStandby: Boolean? = null
    @Volatile private var lastMirrorNotification: String? = null
    private fun writeLifecycleMirror(state: BackupSettingsState) {
        val notificationKey = "${state.notificationForwardingEnabled}|${state.notificationEmergencyStopped}|" +
            state.notificationSelectedPackages.sorted().joinToString(",")
        if (lastMirrorAuto == state.autoBackupEnabled && lastMirrorStandby == state.standby24x7Enabled &&
            lastMirrorNotification == notificationKey
        ) return
        lastMirrorAuto = state.autoBackupEnabled; lastMirrorStandby = state.standby24x7Enabled
        lastMirrorNotification = notificationKey
        runCatching {
            lifecycleMirror.edit()
                .putBoolean("auto_backup_enabled", state.autoBackupEnabled)
                .putBoolean("standby_24x7_enabled", state.standby24x7Enabled)
                .putBoolean("notification_forwarding_enabled", state.notificationForwardingEnabled)
                .putStringSet("notification_selected_packages", state.notificationSelectedPackages)
                .putBoolean("notification_emergency_stopped", state.notificationEmergencyStopped)
                .apply()
        }
    }

    @Volatile
    private var latestCachedSnapshot: BackupSettingsState = readLifecycleMirror()

    private val hasHydratedSnapshot = java.util.concurrent.atomic.AtomicBoolean(false)

    private val cachedVolumeCheckpoints = java.util.concurrent.ConcurrentHashMap<String, MediaStoreVolumeCheckpoint>()

    private object Keys {
        val AUTO_BACKUP_ENABLED = booleanPreferencesKey("auto_backup_enabled_v3")
        val STANDBY_24X7_ENABLED = booleanPreferencesKey("standby_24x7_enabled_v1")
        val BACKUP_PHOTOS = booleanPreferencesKey("backup_photos_v3")
        val BACKUP_VIDEOS = booleanPreferencesKey("backup_videos_v3")
        val BACKUP_DOCUMENTS = booleanPreferencesKey("backup_documents_v3")
        val NETWORK_POLICY = stringPreferencesKey("network_policy_v3")
        val UPLOAD_SPEED_MODE = stringPreferencesKey("upload_speed_mode")
        val MAX_CONCURRENT_UPLOADS = intPreferencesKey("max_concurrent_uploads")
        val DEFER_LARGE_ON_CELLULAR = booleanPreferencesKey("defer_large_on_cellular_v3")
        val REQUIRE_CHARGING = booleanPreferencesKey("require_charging_v3")
        val PAUSE_ON_LOW_BATTERY = booleanPreferencesKey("pause_on_low_battery_v3")
        val FORWARD_LOGS_TO_TELEGRAM = booleanPreferencesKey("forward_logs_to_telegram")
        val CHUNK_SIZE_MIB = intPreferencesKey("chunk_size_mib")
        val DARK_THEME_MODE = stringPreferencesKey("dark_theme_mode")
        val THEME_COLOR_PRESET = stringPreferencesKey("theme_color_preset")
        val PERFORMANCE_MODE_ENABLED = booleanPreferencesKey("performance_mode_enabled_v1")
        val THEME_DEFAULT_SEEDED = booleanPreferencesKey("theme_default_seeded_v1")
        val AUTO_CLEAR_CACHE_INTERVAL = stringPreferencesKey("auto_clear_cache_interval")
        val LAST_CACHE_CLEARED_AT = longPreferencesKey("last_cache_cleared_at")
        val LAST_CATALOG_SNAPSHOT_AT = longPreferencesKey("last_catalog_snapshot_at")
        val LAST_RECONCILIATION_AT = longPreferencesKey("last_reconciliation_at")
        val DELETED_HIDDEN_URIS = stringSetPreferencesKey("deleted_hidden_uris")
        val DELETED_LOCAL_ONLY_URIS = stringSetPreferencesKey("deleted_local_only_uris")
        val ACTIVITY_HISTORY_CLEARED_AT = longPreferencesKey("activity_history_cleared_at")
        val DISMISSED_ACTIVITY_ITEM_KEYS = stringSetPreferencesKey("dismissed_activity_item_keys")
        val NOTIFICATION_FORWARDING_ENABLED = booleanPreferencesKey("notification_forwarding_enabled_v1")
        val NOTIFICATION_SELECTED_PACKAGES = stringSetPreferencesKey("notification_selected_packages_v1")
        val NOTIFICATION_INCLUDE_KEYWORDS = stringPreferencesKey("notification_include_keywords_v1")
        val NOTIFICATION_EXCLUDE_KEYWORDS = stringPreferencesKey("notification_exclude_keywords_v1")
        val NOTIFICATION_EMERGENCY_STOPPED = booleanPreferencesKey("notification_emergency_stopped_v1")
        val EQ_ENABLED = booleanPreferencesKey("eq_enabled_v1")
        val EQ_PRESET = stringPreferencesKey("eq_preset_v1")
        val EQ_BANDS = stringPreferencesKey("eq_bands_mb_v1")
        val EQ_BASS_BOOST = intPreferencesKey("eq_bass_boost_mb_v1")
        val EQ_TREBLE_BOOST = intPreferencesKey("eq_treble_boost_mb_v1")
        val EQ_PREAMP_GAIN = intPreferencesKey("eq_preamp_gain_mb_v1")
        val APP_LANGUAGE = stringPreferencesKey("app_language_v1")
        val LYRICS_TARGET_LANGUAGE = stringPreferencesKey("lyrics_target_language_v1")
        val LYRICS_TRANSLATION_SOURCE = stringPreferencesKey("lyrics_translation_source_v1")
        val LYRICS_AI_PROVIDER = stringPreferencesKey("lyrics_ai_provider_v1")
        val LYRICS_AI_MODEL = stringPreferencesKey("lyrics_ai_model_v1")
        val LYRICS_AI_BASE_URL = stringPreferencesKey("lyrics_ai_base_url_v1")
        val LYRICS_AI_TEMPERATURE = floatPreferencesKey("lyrics_ai_temperature_v1")
        val LYRICS_AI_CUSTOM_INSTRUCTION = stringPreferencesKey("lyrics_ai_custom_instruction_v1")
        val COLLECTION_HIDDEN_MENUS = stringSetPreferencesKey("collection_hidden_menus_v1")
        val PERSISTED_PENDING_MEDIA_URIS = stringSetPreferencesKey("persisted_pending_media_uris_v3")
        val PERSISTED_DIRTY_MEDIA_EVENT = booleanPreferencesKey("persisted_dirty_media_event_v4")
        val PERSISTED_DIRTY_SAF_TREES = stringSetPreferencesKey("persisted_dirty_saf_trees_v4")

        fun mediaStoreCheckpointKey(volumeName: String) =
            stringPreferencesKey("mediastore_checkpoint_v3_${volumeName.lowercase()}")
    }

    // Preset lama terlalu tajam. Bila level tersimpan persis tuple preset
    // lama (generasi beta.2 maupun generasi +6 dB) untuk preset yang sama,
    // pakai kurva lembut barunya tanpa perlu pengguna mengetuk ulang
    // preset; level CUSTOM tidak diubah (hanya di-clamp ±12 dB di pemanggil).
    private fun normalizeLegacyEqPreset(preset: String, bands: List<Int>): List<Int> =
        when (preset to bands) {
            "BASS" to listOf(1400, 1000, 200, -400, -500),
            "BASS" to listOf(600, 400, 0, -200, -300) -> listOf(550, 350, -50, -200, -300)
            "TREBLE" to listOf(-500, -300, 0, 900, 1400),
            "TREBLE" to listOf(-300, -200, 0, 400, 600) -> listOf(-300, -150, 0, 300, 500)
            "VOKAL" to listOf(-600, -200, 900, 1000, 200),
            "VOKAL" to listOf(-300, -100, 500, 600, 100) -> listOf(-300, -100, 400, 500, 50)
            "POP" to listOf(700, 400, 600, 700, 800),
            "POP" to listOf(400, 100, 200, 400, 500) -> listOf(300, 50, 150, 300, 400)
            "ROCK" to listOf(1100, 600, -300, 700, 1200),
            "ROCK" to listOf(600, 300, -200, 400, 600) -> listOf(500, 200, -200, 300, 500)
            else -> bands
        }

    /**
     * Bawaan tema Senja Cyan hanya untuk pemasangan baru. Pengguna lama
     * yang belum pernah memilih tema tidak punya kunci tema tersimpan,
     * tetapi DataStore-nya sudah berisi kunci lain: mereka tetap Aurora
     * (bawaan lama) dan tidak dipindah paksa. Pemasangan baru yang
     * DataStore-nya masih kosong mendapat Senja Cyan. Keputusan ini
     * dibakukan sekali oleh [seedThemeDefaultOnce] agar tulisan
     * latar belakang sesudahnya tidak mengubah klasifikasi.
     */
    private fun legacyAwareThemeDefault(
        prefs: androidx.datastore.preferences.core.Preferences
    ): String {
        // Kunci operasional latar belakang (checkpoint MediaStore, antrean
        // tertunda, timestamp) bisa tertulis di pemasangan baru sebelum
        // seed berjalan, jadi tidak dihitung sebagai tanda pengguna lama.
        val hasUserKeys = prefs.asMap().keys.any { key ->
            val name = key.name
            !name.startsWith("mediastore_checkpoint") &&
                !name.startsWith("persisted_") &&
                !name.startsWith("last_") &&
                name != "theme_default_seeded_v1" &&
                name != "activity_history_cleared_at"
        }
        return if (hasUserKeys) "AURORA" else "SENJA_CYAN"
    }

    private val themeSeedScope =
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO)

    init {
        seedThemeDefaultOnce()
    }

    private fun seedThemeDefaultOnce() {
        themeSeedScope.launch {
            runCatching {
                context.dataStore.edit { prefs ->
                    if (prefs[Keys.THEME_DEFAULT_SEEDED] != true) {
                        if (prefs[Keys.THEME_COLOR_PRESET] == null) {
                            prefs[Keys.THEME_COLOR_PRESET] = legacyAwareThemeDefault(prefs)
                        }
                        prefs[Keys.THEME_DEFAULT_SEEDED] = true
                    }
                }
            }
        }
    }

    private fun mapPreferences(prefs: androidx.datastore.preferences.core.Preferences): BackupSettingsState {
        val modeName = prefs[Keys.NETWORK_POLICY] ?: NetworkPolicyMode.WIFI_AND_CELLULAR.name
        val networkMode = runCatching { NetworkPolicyMode.valueOf(modeName) }
            .getOrDefault(NetworkPolicyMode.WIFI_AND_CELLULAR)

        val speedName = prefs[Keys.UPLOAD_SPEED_MODE] ?: UploadSpeedMode.SEDANG.name
        val speedMode = runCatching { UploadSpeedMode.valueOf(speedName) }
            .getOrDefault(UploadSpeedMode.SEDANG)

        val cacheIntervalName = prefs[Keys.AUTO_CLEAR_CACHE_INTERVAL] ?: AutoClearCacheInterval.OFF.name
        val cacheInterval = runCatching { AutoClearCacheInterval.valueOf(cacheIntervalName) }
            .getOrDefault(AutoClearCacheInterval.OFF)

        return BackupSettingsState(
            autoBackupEnabled = prefs[Keys.AUTO_BACKUP_ENABLED] ?: true,
            standby24x7Enabled = prefs[Keys.STANDBY_24X7_ENABLED] ?: true,
            backupPhotos = prefs[Keys.BACKUP_PHOTOS] ?: true,
            backupVideos = prefs[Keys.BACKUP_VIDEOS] ?: true,
            backupDocuments = prefs[Keys.BACKUP_DOCUMENTS] ?: true,
            networkPolicy = networkMode,
            uploadSpeedMode = speedMode,
            maxConcurrentUploads = (prefs[Keys.MAX_CONCURRENT_UPLOADS] ?: 1).coerceIn(1, 5),
            deferLargeFilesOnCellular = prefs[Keys.DEFER_LARGE_ON_CELLULAR] ?: false,
            requireCharging = prefs[Keys.REQUIRE_CHARGING] ?: false,
            pauseOnLowBattery = prefs[Keys.PAUSE_ON_LOW_BATTERY] ?: false,
            forwardLogsToTelegram = prefs[Keys.FORWARD_LOGS_TO_TELEGRAM] ?: true,
            chunkSizeMiB = (prefs[Keys.CHUNK_SIZE_MIB] ?: 15).coerceIn(5, 19),
            darkThemeMode = prefs[Keys.DARK_THEME_MODE] ?: "DARK",
            themeColorPreset = prefs[Keys.THEME_COLOR_PRESET] ?: legacyAwareThemeDefault(prefs),
            autoClearCacheInterval = cacheInterval,
            lastCacheClearedAt = prefs[Keys.LAST_CACHE_CLEARED_AT] ?: 0L,
            lastCatalogSnapshotAt = prefs[Keys.LAST_CATALOG_SNAPSHOT_AT] ?: 0L,
            lastReconciliationAt = prefs[Keys.LAST_RECONCILIATION_AT] ?: 0L,
            deletedHiddenUris = prefs[Keys.DELETED_HIDDEN_URIS] ?: emptySet(),
            deletedLocalOnlyUris = prefs[Keys.DELETED_LOCAL_ONLY_URIS] ?: emptySet(),
            activityHistoryClearedAtMillis = prefs[Keys.ACTIVITY_HISTORY_CLEARED_AT] ?: 0L,
            dismissedActivityItemKeys = prefs[Keys.DISMISSED_ACTIVITY_ITEM_KEYS] ?: emptySet(),
            notificationForwardingEnabled = prefs[Keys.NOTIFICATION_FORWARDING_ENABLED] ?: false,
            notificationSelectedPackages = prefs[Keys.NOTIFICATION_SELECTED_PACKAGES] ?: emptySet(),
            notificationIncludeKeywords = prefs[Keys.NOTIFICATION_INCLUDE_KEYWORDS] ?: "",
            notificationExcludeKeywords = prefs[Keys.NOTIFICATION_EXCLUDE_KEYWORDS] ?: "",
            notificationEmergencyStopped = prefs[Keys.NOTIFICATION_EMERGENCY_STOPPED] ?: false,
            eqEnabled = prefs[Keys.EQ_ENABLED] ?: false,
            eqPreset = prefs[Keys.EQ_PRESET] ?: "FLAT",
            // Normalisasi preset lama SEBELUM clamp ±12 dB agar tuple lama
            // (+14 dB) masih dikenali; CUSTOM lama di-clamp sesudahnya.
            eqBandLevelsMb = normalizeLegacyEqPreset(
                prefs[Keys.EQ_PRESET] ?: "FLAT",
                (prefs[Keys.EQ_BANDS] ?: "0,0,0,0,0").split(",")
                    .mapNotNull { it.trim().toIntOrNull() }
                    .let { if (it.size == 5) it else listOf(0, 0, 0, 0, 0) }
            ).map { it.coerceIn(-1200, 1200) },
            eqBassBoostMb = (prefs[Keys.EQ_BASS_BOOST] ?: 0).coerceIn(0, 1200),
            eqTrebleBoostMb = (prefs[Keys.EQ_TREBLE_BOOST] ?: 0).coerceIn(0, 1200),
            eqPreampGainMb = (prefs[Keys.EQ_PREAMP_GAIN] ?: 300).coerceIn(-1000, 1000),
            appLanguage = prefs[Keys.APP_LANGUAGE] ?: "id",
            lyricsTargetLanguage = prefs[Keys.LYRICS_TARGET_LANGUAGE] ?: "id",
            lyricsTranslationSource = prefs[Keys.LYRICS_TRANSLATION_SOURCE] ?: "mymemory",
            lyricsAiProvider = prefs[Keys.LYRICS_AI_PROVIDER] ?: "gemini",
            lyricsAiModel = prefs[Keys.LYRICS_AI_MODEL] ?: "",
            lyricsAiBaseUrl = prefs[Keys.LYRICS_AI_BASE_URL] ?: "",
            lyricsAiTemperature = (prefs[Keys.LYRICS_AI_TEMPERATURE] ?: 0.3f).coerceIn(0f, 2f),
            lyricsAiCustomInstruction = com.example.media.ai.sanitizeLyricsAiCustomInstruction(
                prefs[Keys.LYRICS_AI_CUSTOM_INSTRUCTION] ?: ""
            ),
            collectionHiddenMenus = prefs[Keys.COLLECTION_HIDDEN_MENUS] ?: emptySet(),
            performanceModeEnabled = prefs[Keys.PERFORMANCE_MODE_ENABLED] ?: false
        )
    }

    val settingsFlow: Flow<BackupSettingsState> = context.dataStore.data
        .map { prefs ->
            mapPreferences(prefs).also {
                latestCachedSnapshot = it
                hasHydratedSnapshot.set(true)
            }
        }
        .distinctUntilChanged()

    fun getCachedSnapshot(): BackupSettingsState = latestCachedSnapshot

    fun getOrHydrateCachedSnapshot(): BackupSettingsState {
        if (hasHydratedSnapshot.get() ||
            android.os.Build.FINGERPRINT.equals("robolectric", ignoreCase = true) ||
            android.os.Looper.myLooper() == android.os.Looper.getMainLooper()
        ) {
            return latestCachedSnapshot
        }
        return runCatching {
            kotlinx.coroutines.runBlocking(kotlinx.coroutines.Dispatchers.IO) {
                getSnapshot()
            }
        }.getOrDefault(latestCachedSnapshot)
    }

    suspend fun getSnapshot(): BackupSettingsState = settingsFlow.first().also {
        latestCachedSnapshot = it
        hasHydratedSnapshot.set(true)
    }

    suspend fun setAutoBackupEnabled(enabled: Boolean) {
        latestCachedSnapshot = latestCachedSnapshot.copy(autoBackupEnabled = enabled)
        writeLifecycleMirror(latestCachedSnapshot)
        context.dataStore.edit { prefs ->
            prefs[Keys.AUTO_BACKUP_ENABLED] = enabled
            latestCachedSnapshot = mapPreferences(prefs)
        }
    }

    suspend fun setStandby24x7Enabled(enabled: Boolean) {
        latestCachedSnapshot = latestCachedSnapshot.copy(standby24x7Enabled = enabled)
        writeLifecycleMirror(latestCachedSnapshot)
        context.dataStore.edit { prefs ->
            prefs[Keys.STANDBY_24X7_ENABLED] = enabled
            latestCachedSnapshot = mapPreferences(prefs)
        }
    }

    suspend fun setCategoryEnabled(photos: Boolean? = null, videos: Boolean? = null, documents: Boolean? = null) {
        context.dataStore.edit { prefs ->
            photos?.let { prefs[Keys.BACKUP_PHOTOS] = it }
            videos?.let { prefs[Keys.BACKUP_VIDEOS] = it }
            documents?.let { prefs[Keys.BACKUP_DOCUMENTS] = it }
            latestCachedSnapshot = mapPreferences(prefs)
        }
    }

    suspend fun setNetworkPolicy(mode: NetworkPolicyMode) {
        latestCachedSnapshot = latestCachedSnapshot.copy(networkPolicy = mode)
        context.dataStore.edit { prefs ->
            prefs[Keys.NETWORK_POLICY] = mode.name
            latestCachedSnapshot = mapPreferences(prefs)
        }
    }

    suspend fun setUploadSpeedMode(mode: UploadSpeedMode) {
        latestCachedSnapshot = latestCachedSnapshot.copy(uploadSpeedMode = mode)
        context.dataStore.edit { prefs ->
            prefs[Keys.UPLOAD_SPEED_MODE] = mode.name
            latestCachedSnapshot = mapPreferences(prefs)
        }
    }

    suspend fun setMaxConcurrentUploads(concurrency: Int) {
        val clamped = concurrency.coerceIn(1, 5)
        latestCachedSnapshot = latestCachedSnapshot.copy(maxConcurrentUploads = clamped)
        context.dataStore.edit { prefs ->
            prefs[Keys.MAX_CONCURRENT_UPLOADS] = clamped
            latestCachedSnapshot = mapPreferences(prefs)
        }
    }

    suspend fun setConstraints(
        deferLargeOnCellular: Boolean? = null,
        requireCharging: Boolean? = null,
        pauseOnLowBattery: Boolean? = null
    ) {
        context.dataStore.edit { prefs ->
            deferLargeOnCellular?.let { prefs[Keys.DEFER_LARGE_ON_CELLULAR] = it }
            requireCharging?.let { prefs[Keys.REQUIRE_CHARGING] = it }
            pauseOnLowBattery?.let { prefs[Keys.PAUSE_ON_LOW_BATTERY] = it }
            latestCachedSnapshot = mapPreferences(prefs)
        }
    }

    suspend fun setForwardLogsToTelegram(enabled: Boolean) {
        latestCachedSnapshot = latestCachedSnapshot.copy(forwardLogsToTelegram = enabled)
        context.dataStore.edit { prefs ->
            prefs[Keys.FORWARD_LOGS_TO_TELEGRAM] = enabled
            latestCachedSnapshot = mapPreferences(prefs)
        }
    }

    suspend fun setNotificationForwardingEnabled(enabled: Boolean) {
        latestCachedSnapshot = latestCachedSnapshot.copy(
            notificationForwardingEnabled = enabled,
            notificationEmergencyStopped = if (enabled) false else latestCachedSnapshot.notificationEmergencyStopped
        )
        writeLifecycleMirror(latestCachedSnapshot)
        context.dataStore.edit { prefs ->
            prefs[Keys.NOTIFICATION_FORWARDING_ENABLED] = enabled
            if (enabled) prefs[Keys.NOTIFICATION_EMERGENCY_STOPPED] = false
            latestCachedSnapshot = mapPreferences(prefs)
        }
        writeLifecycleMirror(latestCachedSnapshot)
    }

    suspend fun setNotificationSelectedPackages(packages: Set<String>) {
        val clean = packages.map { it.trim() }.filter { it.isNotBlank() }.toSet()
        latestCachedSnapshot = latestCachedSnapshot.copy(notificationSelectedPackages = clean)
        writeLifecycleMirror(latestCachedSnapshot)
        context.dataStore.edit { prefs ->
            prefs[Keys.NOTIFICATION_SELECTED_PACKAGES] = clean
            latestCachedSnapshot = mapPreferences(prefs)
        }
        writeLifecycleMirror(latestCachedSnapshot)
    }

    suspend fun setNotificationKeywords(include: String, exclude: String) {
        latestCachedSnapshot = latestCachedSnapshot.copy(
            notificationIncludeKeywords = include,
            notificationExcludeKeywords = exclude
        )
        context.dataStore.edit { prefs ->
            prefs[Keys.NOTIFICATION_INCLUDE_KEYWORDS] = include
            prefs[Keys.NOTIFICATION_EXCLUDE_KEYWORDS] = exclude
            latestCachedSnapshot = mapPreferences(prefs)
        }
    }

    suspend fun setNotificationEmergencyStopped(stopped: Boolean) {
        latestCachedSnapshot = latestCachedSnapshot.copy(notificationEmergencyStopped = stopped)
        writeLifecycleMirror(latestCachedSnapshot)
        context.dataStore.edit { prefs ->
            prefs[Keys.NOTIFICATION_EMERGENCY_STOPPED] = stopped
            latestCachedSnapshot = mapPreferences(prefs)
        }
        writeLifecycleMirror(latestCachedSnapshot)
    }

    suspend fun setChunkSizeMiB(sizeMiB: Int) {
        val clamped = sizeMiB.coerceIn(5, 19)
        latestCachedSnapshot = latestCachedSnapshot.copy(chunkSizeMiB = clamped)
        context.dataStore.edit { prefs ->
            prefs[Keys.CHUNK_SIZE_MIB] = clamped
            latestCachedSnapshot = mapPreferences(prefs)
        }
    }

    // Hanya menulis saklar/preset/band. Key boost sengaja tidak disentuh
    // agar preset & slider band tidak pernah mengubah Bass/Treble Boost.
    suspend fun setEqSettings(enabled: Boolean, preset: String, bandLevelsMb: List<Int>) {
        val bands = (bandLevelsMb + List(5) { 0 }).take(5).map { it.coerceIn(-1200, 1200) }
        latestCachedSnapshot = latestCachedSnapshot.copy(
            eqEnabled = enabled, eqPreset = preset, eqBandLevelsMb = bands
        )
        context.dataStore.edit { prefs ->
            prefs[Keys.EQ_ENABLED] = enabled
            prefs[Keys.EQ_PRESET] = preset
            prefs[Keys.EQ_BANDS] = bands.joinToString(",")
            latestCachedSnapshot = mapPreferences(prefs)
        }
    }

    // Hanya menulis boost terkait + menyalakan saklar master. Preset, level
    // band, dan boost satunya tidak disentuh sama sekali.
    suspend fun setEqBassBoost(bassBoostMb: Int) {
        val clamped = bassBoostMb.coerceIn(0, 1200)
        latestCachedSnapshot = latestCachedSnapshot.copy(
            eqEnabled = true, eqBassBoostMb = clamped
        )
        context.dataStore.edit { prefs ->
            prefs[Keys.EQ_ENABLED] = true
            prefs[Keys.EQ_BASS_BOOST] = clamped
            latestCachedSnapshot = mapPreferences(prefs)
        }
    }

    suspend fun setEqTrebleBoost(trebleBoostMb: Int) {
        val clamped = trebleBoostMb.coerceIn(0, 1200)
        latestCachedSnapshot = latestCachedSnapshot.copy(
            eqEnabled = true, eqTrebleBoostMb = clamped
        )
        context.dataStore.edit { prefs ->
            prefs[Keys.EQ_ENABLED] = true
            prefs[Keys.EQ_TREBLE_BOOST] = clamped
            latestCachedSnapshot = mapPreferences(prefs)
        }
    }

    // Hanya menulis penguat suara + menyalakan saklar master (pola yang
    // sama dengan Bass/Treble Boost agar langsung terdengar). Preset,
    // band, dan kedua boost tidak disentuh sama sekali.
    suspend fun setEqPreampGain(preampGainMb: Int) {
        val clamped = preampGainMb.coerceIn(-1000, 1000)
        latestCachedSnapshot = latestCachedSnapshot.copy(
            eqEnabled = true, eqPreampGainMb = clamped
        )
        context.dataStore.edit { prefs ->
            prefs[Keys.EQ_ENABLED] = true
            prefs[Keys.EQ_PREAMP_GAIN] = clamped
            latestCachedSnapshot = mapPreferences(prefs)
        }
    }

    suspend fun setCollectionHiddenMenus(hidden: Set<String>) {
        latestCachedSnapshot = latestCachedSnapshot.copy(collectionHiddenMenus = hidden)
        context.dataStore.edit { prefs ->
            prefs[Keys.COLLECTION_HIDDEN_MENUS] = hidden
            latestCachedSnapshot = mapPreferences(prefs)
        }
    }

    suspend fun setAppLanguage(code: String) {
        latestCachedSnapshot = latestCachedSnapshot.copy(appLanguage = code)
        context.dataStore.edit { prefs ->
            prefs[Keys.APP_LANGUAGE] = code
            latestCachedSnapshot = mapPreferences(prefs)
        }
    }

    suspend fun setLyricsTargetLanguage(code: String) {
        latestCachedSnapshot = latestCachedSnapshot.copy(lyricsTargetLanguage = code)
        context.dataStore.edit { prefs ->
            prefs[Keys.LYRICS_TARGET_LANGUAGE] = code
            latestCachedSnapshot = mapPreferences(prefs)
        }
    }

    suspend fun setLyricsTranslationSource(source: String) {
        val clean = if (source == "ai") "ai" else "mymemory"
        latestCachedSnapshot = latestCachedSnapshot.copy(lyricsTranslationSource = clean)
        context.dataStore.edit { prefs ->
            prefs[Keys.LYRICS_TRANSLATION_SOURCE] = clean
            latestCachedSnapshot = mapPreferences(prefs)
        }
    }

    suspend fun setLyricsAiProvider(provider: String) {
        latestCachedSnapshot = latestCachedSnapshot.copy(lyricsAiProvider = provider)
        context.dataStore.edit { prefs ->
            prefs[Keys.LYRICS_AI_PROVIDER] = provider
            latestCachedSnapshot = mapPreferences(prefs)
        }
    }

    suspend fun setLyricsAiModel(model: String) {
        val clean = model.trim()
        latestCachedSnapshot = latestCachedSnapshot.copy(lyricsAiModel = clean)
        context.dataStore.edit { prefs ->
            prefs[Keys.LYRICS_AI_MODEL] = clean
            latestCachedSnapshot = mapPreferences(prefs)
        }
    }

    suspend fun setLyricsAiBaseUrl(baseUrl: String) {
        val clean = baseUrl.trim()
        latestCachedSnapshot = latestCachedSnapshot.copy(lyricsAiBaseUrl = clean)
        context.dataStore.edit { prefs ->
            prefs[Keys.LYRICS_AI_BASE_URL] = clean
            latestCachedSnapshot = mapPreferences(prefs)
        }
    }

    suspend fun setLyricsAiTemperature(temperature: Float) {
        val clean = temperature.coerceIn(0f, 2f)
        latestCachedSnapshot = latestCachedSnapshot.copy(lyricsAiTemperature = clean)
        context.dataStore.edit { prefs ->
            prefs[Keys.LYRICS_AI_TEMPERATURE] = clean
            latestCachedSnapshot = mapPreferences(prefs)
        }
    }

    suspend fun setLyricsAiCustomInstruction(instruction: String) {
        val clean = com.example.media.ai.sanitizeLyricsAiCustomInstruction(instruction)
        latestCachedSnapshot = latestCachedSnapshot.copy(lyricsAiCustomInstruction = clean)
        context.dataStore.edit { prefs ->
            prefs[Keys.LYRICS_AI_CUSTOM_INSTRUCTION] = clean
            latestCachedSnapshot = mapPreferences(prefs)
        }
    }

    suspend fun setDarkThemeMode(mode: String) {
        latestCachedSnapshot = latestCachedSnapshot.copy(darkThemeMode = mode)
        context.dataStore.edit { prefs ->
            prefs[Keys.DARK_THEME_MODE] = mode
            latestCachedSnapshot = mapPreferences(prefs)
        }
    }

    suspend fun setThemeColorPreset(preset: String) {
        latestCachedSnapshot = latestCachedSnapshot.copy(themeColorPreset = preset)
        context.dataStore.edit { prefs ->
            prefs[Keys.THEME_COLOR_PRESET] = preset
            latestCachedSnapshot = mapPreferences(prefs)
        }
    }

    suspend fun setPerformanceModeEnabled(enabled: Boolean) {
        latestCachedSnapshot = latestCachedSnapshot.copy(performanceModeEnabled = enabled)
        context.dataStore.edit { prefs ->
            prefs[Keys.PERFORMANCE_MODE_ENABLED] = enabled
            latestCachedSnapshot = mapPreferences(prefs)
        }
    }

    suspend fun setAutoClearCacheInterval(interval: AutoClearCacheInterval) {
        latestCachedSnapshot = latestCachedSnapshot.copy(autoClearCacheInterval = interval)
        context.dataStore.edit { prefs ->
            prefs[Keys.AUTO_CLEAR_CACHE_INTERVAL] = interval.name
            latestCachedSnapshot = mapPreferences(prefs)
        }
    }

    /**
     * Menerapkan seluruh pengaturan pengguna dari indeks JSON (impor
     * Gabung tanpa pertahankan konfigurasi, atau Pulihkan Persis).
     * Timestamp operasional (cache/snapshot/rekonsiliasi) dan riwayat
     * aktivitas perangkat ini tidak ditimpa.
     */
    suspend fun applyImportedSettings(imported: BackupSettingsState) {
        context.dataStore.edit { prefs ->
            prefs[Keys.AUTO_BACKUP_ENABLED] = imported.autoBackupEnabled
            prefs[Keys.STANDBY_24X7_ENABLED] = imported.standby24x7Enabled
            prefs[Keys.BACKUP_PHOTOS] = imported.backupPhotos
            prefs[Keys.BACKUP_VIDEOS] = imported.backupVideos
            prefs[Keys.BACKUP_DOCUMENTS] = imported.backupDocuments
            prefs[Keys.NETWORK_POLICY] = imported.networkPolicy.name
            prefs[Keys.UPLOAD_SPEED_MODE] = imported.uploadSpeedMode.name
            prefs[Keys.MAX_CONCURRENT_UPLOADS] = imported.maxConcurrentUploads.coerceIn(1, 5)
            prefs[Keys.DEFER_LARGE_ON_CELLULAR] = imported.deferLargeFilesOnCellular
            prefs[Keys.REQUIRE_CHARGING] = imported.requireCharging
            prefs[Keys.PAUSE_ON_LOW_BATTERY] = imported.pauseOnLowBattery
            prefs[Keys.FORWARD_LOGS_TO_TELEGRAM] = imported.forwardLogsToTelegram
            prefs[Keys.CHUNK_SIZE_MIB] = imported.chunkSizeMiB.coerceIn(5, 19)
            prefs[Keys.DARK_THEME_MODE] = imported.darkThemeMode
            prefs[Keys.THEME_COLOR_PRESET] = imported.themeColorPreset
            prefs[Keys.AUTO_CLEAR_CACHE_INTERVAL] = imported.autoClearCacheInterval.name
            // Penanda URI tersembunyi bersifat per-perangkat (URI galeri
            // berbeda antarperangkat): tidak ditimpa dari JSON. Penanda
            // hanya berubah lewat tombstone hasil impor, bukan blind copy.
            prefs[Keys.NOTIFICATION_FORWARDING_ENABLED] = imported.notificationForwardingEnabled
            prefs[Keys.NOTIFICATION_SELECTED_PACKAGES] = imported.notificationSelectedPackages
            prefs[Keys.NOTIFICATION_INCLUDE_KEYWORDS] = imported.notificationIncludeKeywords
            prefs[Keys.NOTIFICATION_EXCLUDE_KEYWORDS] = imported.notificationExcludeKeywords
            prefs[Keys.NOTIFICATION_EMERGENCY_STOPPED] = imported.notificationEmergencyStopped
            prefs[Keys.EQ_ENABLED] = imported.eqEnabled
            prefs[Keys.EQ_PRESET] = imported.eqPreset
            // Tulis apa adanya (maks ±15 dB dari JSON) agar normalisasi
            // preset lama di mapPreferences mengenali tuple +14 dB;
            // snapshot hasil mapPreferences sudah ternormalisasi/ter-clamp.
            prefs[Keys.EQ_BANDS] = (imported.eqBandLevelsMb + List(5) { 0 }).take(5)
                .map { it.coerceIn(-1500, 1500) }.joinToString(",")
            prefs[Keys.EQ_BASS_BOOST] = imported.eqBassBoostMb.coerceIn(0, 1200)
            prefs[Keys.EQ_TREBLE_BOOST] = imported.eqTrebleBoostMb.coerceIn(0, 1200)
            prefs[Keys.EQ_PREAMP_GAIN] = imported.eqPreampGainMb.coerceIn(-1000, 1000)
            prefs[Keys.APP_LANGUAGE] = imported.appLanguage
            prefs[Keys.LYRICS_TARGET_LANGUAGE] = imported.lyricsTargetLanguage
            prefs[Keys.LYRICS_TRANSLATION_SOURCE] = if (imported.lyricsTranslationSource == "ai") "ai" else "mymemory"
            prefs[Keys.LYRICS_AI_PROVIDER] = imported.lyricsAiProvider
            prefs[Keys.LYRICS_AI_MODEL] = imported.lyricsAiModel
            prefs[Keys.LYRICS_AI_BASE_URL] = imported.lyricsAiBaseUrl
            prefs[Keys.LYRICS_AI_TEMPERATURE] = imported.lyricsAiTemperature.coerceIn(0f, 2f)
            prefs[Keys.LYRICS_AI_CUSTOM_INSTRUCTION] =
                com.example.media.ai.sanitizeLyricsAiCustomInstruction(imported.lyricsAiCustomInstruction)
            prefs[Keys.COLLECTION_HIDDEN_MENUS] = imported.collectionHiddenMenus
            prefs[Keys.PERFORMANCE_MODE_ENABLED] = imported.performanceModeEnabled
            latestCachedSnapshot = mapPreferences(prefs)
        }
        writeLifecycleMirror(latestCachedSnapshot)
    }

    suspend fun recordCacheClearedTime(timestamp: Long = System.currentTimeMillis()) {
        latestCachedSnapshot = latestCachedSnapshot.copy(lastCacheClearedAt = timestamp)
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_CACHE_CLEARED_AT] = timestamp
            latestCachedSnapshot = mapPreferences(prefs)
        }
    }

    suspend fun recordCatalogSnapshotTime(timestamp: Long = System.currentTimeMillis()) {
        latestCachedSnapshot = latestCachedSnapshot.copy(lastCatalogSnapshotAt = timestamp)
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_CATALOG_SNAPSHOT_AT] = timestamp
            latestCachedSnapshot = mapPreferences(prefs)
        }
    }

    suspend fun recordReconciliationTime(timestamp: Long = System.currentTimeMillis()) {
        latestCachedSnapshot = latestCachedSnapshot.copy(lastReconciliationAt = timestamp)
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_RECONCILIATION_AT] = timestamp
            latestCachedSnapshot = mapPreferences(prefs)
        }
    }

    suspend fun markUriDeletedFromCollection(uriString: String) {
        if (uriString.isBlank()) return
        markUrisDeletedFromCollection(listOf(uriString))
    }

    suspend fun markUrisDeletedFromCollection(uriStrings: Collection<String>) {
        val cleanUris = uriStrings.filter { it.isNotBlank() }
        if (cleanUris.isEmpty()) return
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.DELETED_HIDDEN_URIS] ?: emptySet()
            prefs[Keys.DELETED_HIDDEN_URIS] = current + cleanUris
            latestCachedSnapshot = mapPreferences(prefs)
        }
    }

    suspend fun unmarkUriDeletedFromCollection(uriString: String) {
        if (uriString.isBlank()) return
        unmarkUrisDeletedFromCollection(listOf(uriString))
    }

    /** Membuka penanda sembunyi untuk banyak URI sekaligus (impor indeks). */
    suspend fun unmarkUrisDeletedFromCollection(uriStrings: Collection<String>) {
        val cleanUris = uriStrings.filter { it.isNotBlank() }.toSet()
        if (cleanUris.isEmpty()) return
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.DELETED_HIDDEN_URIS] ?: emptySet()
            if (current.any { it in cleanUris }) {
                prefs[Keys.DELETED_HIDDEN_URIS] = current - cleanUris
            }
            val localOnly = prefs[Keys.DELETED_LOCAL_ONLY_URIS] ?: emptySet()
            if (localOnly.any { it in cleanUris }) {
                prefs[Keys.DELETED_LOCAL_ONLY_URIS] = localOnly - cleanUris
            }
            latestCachedSnapshot = mapPreferences(prefs)
        }
    }

    suspend fun markUriLocalFileDeletedKeepCover(uriString: String) {
        if (uriString.isBlank()) return
        markUrisLocalFileDeletedKeepCover(listOf(uriString))
    }

    suspend fun markUrisLocalFileDeletedKeepCover(uriStrings: Collection<String>) {
        val cleanUris = uriStrings.filter { it.isNotBlank() }
        if (cleanUris.isEmpty()) return
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.DELETED_LOCAL_ONLY_URIS] ?: emptySet()
            prefs[Keys.DELETED_LOCAL_ONLY_URIS] = current + cleanUris
            latestCachedSnapshot = mapPreferences(prefs)
        }
    }

    suspend fun recordActivityHistoryCleared(clearedAtMillis: Long = System.currentTimeMillis()) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.ACTIVITY_HISTORY_CLEARED_AT] ?: 0L
            prefs[Keys.ACTIVITY_HISTORY_CLEARED_AT] = maxOf(current, clearedAtMillis)
            prefs.remove(Keys.DISMISSED_ACTIVITY_ITEM_KEYS)
            latestCachedSnapshot = mapPreferences(prefs)
        }
    }

    suspend fun dismissActivityItemKeys(itemKeys: Collection<String>) {
        val clean = itemKeys.filter { it.isNotBlank() }
        if (clean.isEmpty()) return
        context.dataStore.edit { prefs ->
            val merged = ((prefs[Keys.DISMISSED_ACTIVITY_ITEM_KEYS] ?: emptySet()) + clean)
            val bounded = if (merged.size > 300) merged.toList().takeLast(300).toSet() else merged
            prefs[Keys.DISMISSED_ACTIVITY_ITEM_KEYS] = bounded
            latestCachedSnapshot = mapPreferences(prefs)
        }
    }

    suspend fun getMediaStoreCheckpoint(volumeName: String = "external_primary"): MediaStoreVolumeCheckpoint {
        val normVolume = volumeName.ifBlank { "external_primary" }.lowercase()
        cachedVolumeCheckpoints[normVolume]?.let { return it }
        val prefs = context.workerInternalDataStore.data.first()
        val key = Keys.mediaStoreCheckpointKey(normVolume)
        val raw = prefs[key] ?: context.dataStore.data.first()[key]
        val decoded = MediaStoreVolumeCheckpoint.deserialize(normVolume, raw)
        cachedVolumeCheckpoints[normVolume] = decoded
        return decoded
    }

    suspend fun saveMediaStoreCheckpoint(checkpoint: MediaStoreVolumeCheckpoint) {
        val normVolume = checkpoint.volumeName.ifBlank { "external_primary" }.lowercase()
        val normalized = checkpoint.copy(volumeName = normVolume)
        cachedVolumeCheckpoints[normVolume] = normalized
        val key = Keys.mediaStoreCheckpointKey(normVolume)
        context.workerInternalDataStore.edit { prefs ->
            prefs[key] = normalized.serialize()
        }
    }

    suspend fun resetMediaStoreCheckpoint(volumeName: String = "external_primary") {
        val normVolume = volumeName.ifBlank { "external_primary" }.lowercase()
        val empty = MediaStoreVolumeCheckpoint(volumeName = normVolume)
        cachedVolumeCheckpoints[normVolume] = empty
        val key = Keys.mediaStoreCheckpointKey(normVolume)
        context.workerInternalDataStore.edit { prefs ->
            prefs.remove(key)
        }
    }

    suspend fun getPersistedPendingMediaUris(): Set<String> {
        val prefs = context.workerInternalDataStore.data.first()
        return prefs[Keys.PERSISTED_PENDING_MEDIA_URIS] ?: emptySet()
    }

    suspend fun updatePersistedPendingMediaUris(uris: Set<String>) {
        val bounded = if (uris.size > 500) uris.take(500).toSet() else uris
        context.workerInternalDataStore.edit { prefs ->
            if (bounded.isEmpty()) {
                prefs.remove(Keys.PERSISTED_PENDING_MEDIA_URIS)
            } else {
                prefs[Keys.PERSISTED_PENDING_MEDIA_URIS] = bounded
            }
        }
    }

    suspend fun getPersistedDirtyMediaEvent(): Boolean {
        val prefs = context.workerInternalDataStore.data.first()
        return prefs[Keys.PERSISTED_DIRTY_MEDIA_EVENT] ?: false
    }

    suspend fun setPersistedDirtyMediaEvent(dirty: Boolean) {
        context.workerInternalDataStore.edit { prefs ->
            if (!dirty) {
                prefs.remove(Keys.PERSISTED_DIRTY_MEDIA_EVENT)
            } else {
                prefs[Keys.PERSISTED_DIRTY_MEDIA_EVENT] = true
            }
        }
    }

    suspend fun getPersistedDirtySafTrees(): Set<String> {
        val prefs = context.workerInternalDataStore.data.first()
        return prefs[Keys.PERSISTED_DIRTY_SAF_TREES] ?: emptySet()
    }

    suspend fun updatePersistedDirtySafTrees(trees: Set<String>) {
        val bounded = if (trees.size > 200) trees.take(200).toSet() else trees
        context.workerInternalDataStore.edit { prefs ->
            if (bounded.isEmpty()) {
                prefs.remove(Keys.PERSISTED_DIRTY_SAF_TREES)
            } else {
                prefs[Keys.PERSISTED_DIRTY_SAF_TREES] = bounded
            }
        }
    }

    // Beta.9: throttle scan SAF latar belakang. Timestamp persisten di
    // SharedPreferences device-protected agar selamat dari process death
    // (dibunuh Vivo) dan bisa dibaca sinkron sebelum enqueue worker.
    private fun safThrottlePrefs() =
        context.createDeviceProtectedStorageContext()
            .getSharedPreferences("saf_scan_throttle", Context.MODE_PRIVATE)

    fun getLastSafIncrementalScanAtMs(): Long =
        safThrottlePrefs().getLong("last_saf_incremental_at_ms", 0L)

    fun getLastSafFullScanAtMs(): Long =
        safThrottlePrefs().getLong("last_saf_full_at_ms", 0L)

    fun recordSafIncrementalScanAtMs(timestampMs: Long) {
        safThrottlePrefs().edit().putLong("last_saf_incremental_at_ms", timestampMs).apply()
    }

    fun recordSafFullScanAtMs(timestampMs: Long) {
        safThrottlePrefs().edit()
            .putLong("last_saf_full_at_ms", timestampMs)
            .putLong("last_saf_incremental_at_ms", timestampMs)
            .apply()
    }

    /** Sisa throttle incremental SAF (ms); 0 bila sudah boleh scan. */
    fun safIncrementalThrottleRemainingMs(nowMs: Long = System.currentTimeMillis()): Long {
        val last = getLastSafIncrementalScanAtMs()
        if (last <= 0L) return 0L
        return (SAF_INCREMENTAL_THROTTLE_MS - (nowMs - last)).coerceAtLeast(0L)
    }

    // Beta.11: satu gerbang scan latar belakang bersama untuk native job,
    // watchdog, WorkManager periodik, dan loop siaga. Persisten agar
    // selamat dari process death; jalur yang bangun berdekatan tidak
    // mengulang scan berat yang sama.
    fun tryClaimBackgroundScan(minIntervalMs: Long, nowMs: Long = System.currentTimeMillis()): Boolean {
        val prefs = safThrottlePrefs()
        synchronized(BACKGROUND_SCAN_GATE_LOCK) {
            val last = prefs.getLong("last_background_scan_at_ms", 0L)
            if (last > 0L && nowMs - last < minIntervalMs) return false
            prefs.edit().putLong("last_background_scan_at_ms", nowMs).apply()
            return true
        }
    }

    fun getLastBackgroundScanAtMs(): Long =
        safThrottlePrefs().getLong("last_background_scan_at_ms", 0L)

    fun resetSafScanThrottleForTesting() {
        safThrottlePrefs().edit().clear().commit()
    }

    companion object {
        const val SAF_INCREMENTAL_THROTTLE_MS = 10 * 60_000L
        const val SAF_FULL_THROTTLE_MS = 60 * 60_000L
        const val BACKGROUND_SCAN_GATE_MS = 25 * 60_000L
        private val BACKGROUND_SCAN_GATE_LOCK = Any()
    }
}
