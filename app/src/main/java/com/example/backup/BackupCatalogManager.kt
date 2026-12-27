package com.example.backup

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.db.BackupDao
import com.example.data.db.BackupItemEntity
import com.example.data.db.BackupPartEntity
import com.example.data.db.CollectionFavoriteEntity
import com.example.data.db.CollectionFolderEntity
import com.example.data.db.CollectionHiddenItemEntity
import com.example.data.db.DeletedTombstoneEntity
import com.example.data.db.JobStatus
import com.example.data.db.decodeTombstoneParts
import com.example.data.db.tombstoneKeyFor
import com.example.data.prefs.AppPreferencesRepository
import com.example.data.prefs.AutoClearCacheInterval
import com.example.data.prefs.BackupSettingsState
import com.example.data.prefs.NetworkPolicyMode
import com.example.data.prefs.UploadSpeedMode
import com.example.logging.ActivityLogger
import com.example.network.TelegramApiResult
import com.example.network.TelegramBackupClient
import com.example.security.BotRole
import com.example.security.SecureTokenStore
import com.example.security.VerifiedBotConfig
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** Opsi ekspor manual. Rahasia tidak pernah ikut secara bawaan. */
data class CatalogExportOptions(
    val includeApiKeys: Boolean = false,
    val includeBotTokens: Boolean = false
)

enum class CatalogImportMode { MERGE, EXACT }

data class CatalogImportOptions(
    val mode: CatalogImportMode = CatalogImportMode.MERGE,
    val keepCurrentConfig: Boolean = true
)

/** Ringkasan isi JSON sebelum impor dijalankan (konfirmasi pengguna). */
data class CatalogImportPreview(
    val schemaVersion: Int,
    val exportedAt: Long,
    val itemCount: Int,
    val tombstoneCount: Int,
    val folderCount: Int,
    val favoriteCount: Int,
    val hiddenCount: Int = 0,
    val hasSettings: Boolean,
    val hasApiKeys: Boolean,
    val hasBotTokens: Boolean,
    val watchedFolderNames: List<String>,
    val exactRemovalEstimate: Int,
    val destinationConfigured: Boolean,
    /** Pulihkan Persis hanya untuk schema v2; v1 hanya bisa Gabung. */
    val exactAvailable: Boolean = false,
    /** Baris antrean/transfer aktif yang akan dilewati mode Persis. */
    val exactSkippedActiveEstimate: Int = 0,
    /** Item JSON yang diblokir arsip terhapus lokal perangkat ini. */
    val blockedByLocalTombstoneCount: Int = 0
)

data class CatalogImportSummary(
    val importedItems: Int,
    val importedParts: Int,
    val skippedItems: Int,
    val tombstonesApplied: Int = 0,
    val foldersImported: Int = 0,
    val favoritesImported: Int = 0,
    val hiddenImported: Int = 0,
    val removedItems: Int = 0,
    val settingsApplied: Boolean = false,
    val secretsApplied: Int = 0,
    val safFoldersNeedingPermission: Int = 0,
    val mode: CatalogImportMode = CatalogImportMode.MERGE,
    /** Baris antrean/transfer aktif yang dilewati (tidak dibatalkan). */
    val skippedActiveItems: Int = 0,
    /** Item JSON diblokir arsip terhapus (lokal/JSON), tidak dihidupkan. */
    val blockedByTombstoneItems: Int = 0,
    val botsImported: Int = 0,
    /** Base URL AI dari JSON dibuang karena key-nya tidak ikut. */
    val aiBaseUrlCleared: Boolean = false,
    /** Salinan persisten berhasil diperbarui ke hasil impor. */
    val persistentCopySaved: Boolean = true
)

/**
 * Mengelola ekspor/impor indeks lengkap Keepbox (JSON schema v2; v1 lama
 * tetap bisa diimpor) serta snapshot katalog ke chat privat Backup Bot.
 *
 * Schema v2 membawa katalog file_id seperti v1, ditambah folder custom,
 * Love, seluruh pengaturan pengguna, arsip penghapusan permanen
 * (tombstone), daftar folder pantauan SAF sebagai pengingat (izin SAF
 * tidak bisa berpindah perangkat), metadata bot, dan — hanya bila
 * pengguna mencentang opsi ekspor manual — API key AI / token bot dalam
 * plaintext. Snapshot otomatis ke Telegram dan salinan persisten lokal
 * TIDAK PERNAH memuat rahasia.
 */
class BackupCatalogManager(
    private val context: Context,
    private val dao: BackupDao,
    private val tokenStore: SecureTokenStore,
    private val preferences: AppPreferencesRepository,
    private val backupClient: TelegramBackupClient,
    private val logger: ActivityLogger
) {
    companion object {
        const val CATALOG_SCHEMA_VERSION = 2
    }

    // ------------------------------------------------------------------
    // Ekspor
    // ------------------------------------------------------------------

    suspend fun buildCatalogJsonString(
        options: CatalogExportOptions = CatalogExportOptions()
    ): String = withContext(Dispatchers.IO) {
        val allItems = dao.getCompletedAndRestoredItems()
        val allParts = dao.getAllParts().groupBy { it.itemId }
        val botConfig = tokenStore.getBackupBotConfig()
        val settings = preferences.getSnapshot()

        val root = JSONObject().apply {
            put("schemaVersion", CATALOG_SCHEMA_VERSION)
            put("appPackage", context.packageName)
            put("exportedAt", System.currentTimeMillis())
            put("botId", botConfig?.botId ?: 0L)
            put("botUsername", botConfig?.botUsername ?: "")
            put("totalCompletedItems", allItems.size)
            put("totalBytes", allItems.sumOf { it.sizeBytes })
        }

        val itemsArray = JSONArray()
        for (item in allItems) {
            val partsArray = JSONArray()
            for (part in allParts[item.id].orEmpty().sortedBy { it.partIndex }) {
                partsArray.put(
                    JSONObject().apply {
                        put("partIndex", part.partIndex)
                        put("totalParts", part.totalParts)
                        put("partSizeBytes", part.partSizeBytes)
                        put("partSha256", part.partSha256)
                        put("telegramFileId", part.telegramFileId)
                        put("telegramFileUniqueId", part.telegramFileUniqueId)
                        put("telegramMessageId", part.telegramMessageId)
                        put("botId", part.botId)
                        put("chatId", part.chatId)
                        put("uploadedAt", part.uploadedAt)
                    }
                )
            }
            itemsArray.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("sourceUri", item.sourceUri)
                    put("displayName", item.displayName)
                    put("mimeType", item.mimeType)
                    put("category", item.category)
                    put("sizeBytes", item.sizeBytes)
                    put("sha256", item.sha256)
                    put("status", item.status)
                    put("totalParts", item.totalParts)
                    put("uploadedParts", item.uploadedParts)
                    put("uploadedBytes", item.uploadedBytes)
                    put("botId", item.botId)
                    put("targetChatId", item.targetChatId)
                    put("createdAt", item.createdAt)
                    put("updatedAt", item.updatedAt)
                    put("backedUpAt", item.backedUpAt ?: item.updatedAt)
                    put("schemaVersion", item.schemaVersion)
                    put("parts", partsArray)
                }
            )
        }
        root.put("items", itemsArray)

        // Tombstone: jangan ekspor yang file-nya hidup lagi di katalog
        // (sudah ter-backup ulang setelah pernah dihapus).
        val liveShaKeys = allItems.mapNotNull {
            tombstoneKeyFor(it.sha256, it.sizeBytes, "").takeIf { k -> k.isNotBlank() }
        }.toSet()
        val liveNameKeys = allItems.mapNotNull {
            tombstoneKeyFor("", it.sizeBytes, it.displayName).takeIf { k -> k.isNotBlank() }
        }.toSet()
        val tombstonesArray = JSONArray()
        for (t in dao.getAllDeletedTombstones()) {
            if (t.tombstoneKey in liveShaKeys) continue
            if (t.sha256.isBlank() && t.tombstoneKey in liveNameKeys) continue
            tombstonesArray.put(
                JSONObject().apply {
                    put("sha256", t.sha256)
                    put("sizeBytes", t.sizeBytes)
                    put("displayName", t.displayName)
                    put("deletedAt", t.deletedAt)
                    // Data Hidupkan File Lama ikut terbawa antarperangkat.
                    put("itemId", t.itemId)
                    put("sourceUri", t.sourceUri)
                    put("mimeType", t.mimeType)
                    put("category", t.category)
                    put("totalParts", t.totalParts)
                    put("botId", t.botId)
                    put("targetChatId", t.targetChatId)
                    put("createdAt", t.createdAt)
                    put("backedUpAt", t.backedUpAt)
                    if (t.partsJson.isNotBlank()) {
                        runCatching { put("parts", JSONArray(t.partsJson)) }
                    }
                }
            )
        }
        root.put("tombstones", tombstonesArray)

        val folderItemsByFolder = dao.getAllCollectionFolderItems().groupBy { it.folderId }
        val foldersArray = JSONArray()
        for (folder in dao.getAllCollectionFolders()) {
            val keysArray = JSONArray()
            folderItemsByFolder[folder.id].orEmpty().forEach { keysArray.put(it.itemKey) }
            foldersArray.put(
                JSONObject().apply {
                    put("name", folder.name)
                    put("createdAt", folder.createdAt)
                    put("updatedAt", folder.updatedAt)
                    put("itemKeys", keysArray)
                }
            )
        }
        root.put("folders", foldersArray)

        val favoritesArray = JSONArray()
        for (fav in dao.getAllCollectionFavorites()) {
            favoritesArray.put(
                JSONObject().apply {
                    put("itemKey", fav.itemKey)
                    put("addedAt", fav.addedAt)
                }
            )
        }
        root.put("favorites", favoritesArray)

        // File tersembunyi ikut indeks (schema tetap v2, blok aditif):
        // tanpa ini Pulihkan Persis di perangkat baru memunculkan lagi
        // semua file tersembunyi tanpa peringatan. itemKey memuat nama
        // file seperti folder/Love; PIN tidak pernah diekspor.
        val hiddenArray = JSONArray()
        for (hidden in dao.getAllCollectionHiddenItems()) {
            hiddenArray.put(
                JSONObject().apply {
                    put("itemKey", hidden.itemKey)
                    put("hiddenAt", hidden.hiddenAt)
                }
            )
        }
        root.put("hiddenItems", hiddenArray)

        root.put("settings", settingsToJson(settings))

        val watchedArray = JSONArray()
        for (folder in dao.getAllMonitoredFolders()) {
            watchedArray.put(
                JSONObject().apply {
                    put("displayName", folder.displayName)
                    put("treeUri", folder.treeUri)
                    put("enabled", folder.enabled)
                }
            )
        }
        root.put("watchedFolders", watchedArray)

        val botsJson = JSONObject()
        for (role in BotRole.values()) {
            val cfg = tokenStore.getBotConfig(role) ?: continue
            botsJson.put(
                role.vaultKey,
                JSONObject().apply {
                    put("botId", cfg.botId)
                    put("botUsername", cfg.botUsername)
                    put("botFirstName", cfg.botFirstName)
                    put("verifiedChatId", cfg.verifiedChatId)
                    put("verifiedChatTitle", cfg.verifiedChatTitle)
                    put("verifiedUserId", cfg.verifiedUserId)
                    put("verifiedAt", cfg.verifiedAt)
                    put("verificationStatus", cfg.verificationStatus)
                    put("ownerIdentityPaired", cfg.ownerIdentityPaired)
                    if (options.includeBotTokens && cfg.token.isNotBlank()) {
                        put("token", cfg.token)
                    }
                }
            )
        }
        root.put("bots", botsJson)

        if (options.includeApiKeys) {
            val keysJson = JSONObject()
            for (provider in tokenStore.getLyricsAiProvidersWithKey()) {
                tokenStore.getLyricsAiApiKey(provider)?.let { keysJson.put(provider, it) }
            }
            if (keysJson.length() > 0) root.put("lyricsAiKeys", keysJson)
        }

        root.toString(2)
    }

    private fun settingsToJson(s: BackupSettingsState): JSONObject = JSONObject().apply {
        put("autoBackupEnabled", s.autoBackupEnabled)
        put("standby24x7Enabled", s.standby24x7Enabled)
        put("backupPhotos", s.backupPhotos)
        put("backupVideos", s.backupVideos)
        put("backupDocuments", s.backupDocuments)
        put("networkPolicy", s.networkPolicy.name)
        put("uploadSpeedMode", s.uploadSpeedMode.name)
        put("maxConcurrentUploads", s.maxConcurrentUploads)
        put("deferLargeFilesOnCellular", s.deferLargeFilesOnCellular)
        put("requireCharging", s.requireCharging)
        put("pauseOnLowBattery", s.pauseOnLowBattery)
        put("forwardLogsToTelegram", s.forwardLogsToTelegram)
        put("chunkSizeMiB", s.chunkSizeMiB)
        put("darkThemeMode", s.darkThemeMode)
        put("themeColorPreset", s.themeColorPreset)
        put("autoClearCacheInterval", s.autoClearCacheInterval.name)
        // Penanda URI tersembunyi per-perangkat tidak diekspor: URI
        // galeri perangkat asal tidak berlaku di perangkat tujuan.
        put("notificationForwardingEnabled", s.notificationForwardingEnabled)
        put("notificationSelectedPackages", JSONArray(s.notificationSelectedPackages.toList()))
        put("notificationIncludeKeywords", s.notificationIncludeKeywords)
        put("notificationExcludeKeywords", s.notificationExcludeKeywords)
        put("notificationEmergencyStopped", s.notificationEmergencyStopped)
        put("eqEnabled", s.eqEnabled)
        put("eqPreset", s.eqPreset)
        put("eqBandLevelsMb", JSONArray(s.eqBandLevelsMb))
        put("eqBassBoostMb", s.eqBassBoostMb)
        put("eqTrebleBoostMb", s.eqTrebleBoostMb)
        put("eqPreampGainMb", s.eqPreampGainMb)
        put("appLanguage", s.appLanguage)
        put("lyricsTargetLanguage", s.lyricsTargetLanguage)
        put("lyricsTranslationSource", s.lyricsTranslationSource)
        put("lyricsAiProvider", s.lyricsAiProvider)
        put("lyricsAiModel", s.lyricsAiModel)
        put("lyricsAiBaseUrl", s.lyricsAiBaseUrl)
        put("lyricsAiTemperature", s.lyricsAiTemperature.toDouble())
        put("lyricsAiCustomInstruction", s.lyricsAiCustomInstruction)
        put("collectionHiddenMenus", JSONArray(s.collectionHiddenMenus.toList()))
        put("performanceModeEnabled", s.performanceModeEnabled)
    }

    private fun settingsFromJson(obj: JSONObject): BackupSettingsState {
        fun stringSet(key: String): Set<String> {
            val arr = obj.optJSONArray(key) ?: return emptySet()
            val out = LinkedHashSet<String>()
            for (i in 0 until arr.length()) {
                arr.optString(i, "").trim().takeIf { it.isNotBlank() }?.let { out.add(it) }
            }
            return out
        }
        val bandsArr = obj.optJSONArray("eqBandLevelsMb")
        val bands = if (bandsArr != null) {
            (0 until bandsArr.length()).map {
                // ±15 dB di sini hanya agar tuple preset lama (+14 dB)
                // masih dikenali normalisasi; hasil akhir di-clamp ±12 dB
                // saat diterapkan ke prefs/mesin.
                bandsArr.optInt(it, 0).coerceIn(-1500, 1500)
            }
        } else {
            listOf(0, 0, 0, 0, 0)
        }
        val d = BackupSettingsState()
        return BackupSettingsState(
            autoBackupEnabled = obj.optBoolean("autoBackupEnabled", d.autoBackupEnabled),
            standby24x7Enabled = obj.optBoolean("standby24x7Enabled", d.standby24x7Enabled),
            backupPhotos = obj.optBoolean("backupPhotos", d.backupPhotos),
            backupVideos = obj.optBoolean("backupVideos", d.backupVideos),
            backupDocuments = obj.optBoolean("backupDocuments", d.backupDocuments),
            networkPolicy = runCatching {
                NetworkPolicyMode.valueOf(obj.optString("networkPolicy", d.networkPolicy.name))
            }.getOrDefault(d.networkPolicy),
            uploadSpeedMode = runCatching {
                UploadSpeedMode.valueOf(obj.optString("uploadSpeedMode", d.uploadSpeedMode.name))
            }.getOrDefault(d.uploadSpeedMode),
            maxConcurrentUploads = obj.optInt("maxConcurrentUploads", d.maxConcurrentUploads).coerceIn(1, 5),
            deferLargeFilesOnCellular = obj.optBoolean("deferLargeFilesOnCellular", d.deferLargeFilesOnCellular),
            requireCharging = obj.optBoolean("requireCharging", d.requireCharging),
            pauseOnLowBattery = obj.optBoolean("pauseOnLowBattery", d.pauseOnLowBattery),
            forwardLogsToTelegram = obj.optBoolean("forwardLogsToTelegram", d.forwardLogsToTelegram),
            chunkSizeMiB = obj.optInt("chunkSizeMiB", d.chunkSizeMiB).coerceIn(5, 19),
            darkThemeMode = obj.optString("darkThemeMode", d.darkThemeMode).ifBlank { d.darkThemeMode },
            themeColorPreset = obj.optString("themeColorPreset", d.themeColorPreset).ifBlank { d.themeColorPreset },
            autoClearCacheInterval = runCatching {
                AutoClearCacheInterval.valueOf(obj.optString("autoClearCacheInterval", d.autoClearCacheInterval.name))
            }.getOrDefault(d.autoClearCacheInterval),
            // Penanda URI dari JSON sengaja diabaikan (per-perangkat).
            deletedHiddenUris = emptySet(),
            deletedLocalOnlyUris = emptySet(),
            notificationForwardingEnabled = obj.optBoolean("notificationForwardingEnabled", false),
            notificationSelectedPackages = stringSet("notificationSelectedPackages"),
            notificationIncludeKeywords = obj.optString("notificationIncludeKeywords", ""),
            notificationExcludeKeywords = obj.optString("notificationExcludeKeywords", ""),
            notificationEmergencyStopped = obj.optBoolean("notificationEmergencyStopped", false),
            eqEnabled = obj.optBoolean("eqEnabled", false),
            eqPreset = obj.optString("eqPreset", "FLAT").ifBlank { "FLAT" },
            eqBandLevelsMb = (bands + List(5) { 0 }).take(5),
            eqBassBoostMb = obj.optInt("eqBassBoostMb", 0).coerceIn(0, 1200),
            eqTrebleBoostMb = obj.optInt("eqTrebleBoostMb", 0).coerceIn(0, 1200),
            // JSON lama tanpa kunci ini memakai bawaan kompensasi +3 dB.
            eqPreampGainMb = obj.optInt("eqPreampGainMb", 300).coerceIn(-1000, 1000),
            appLanguage = obj.optString("appLanguage", "id").ifBlank { "id" },
            lyricsTargetLanguage = obj.optString("lyricsTargetLanguage", "id").ifBlank { "id" },
            lyricsTranslationSource = if (obj.optString("lyricsTranslationSource", "mymemory") == "ai") "ai" else "mymemory",
            lyricsAiProvider = obj.optString("lyricsAiProvider", "gemini").ifBlank { "gemini" },
            lyricsAiModel = obj.optString("lyricsAiModel", ""),
            lyricsAiBaseUrl = obj.optString("lyricsAiBaseUrl", ""),
            lyricsAiTemperature = obj.optDouble("lyricsAiTemperature", 0.3).toFloat().coerceIn(0f, 2f),
            // JSON lama tanpa kunci ini: instruksi kosong (bawaan).
            lyricsAiCustomInstruction = com.example.media.ai.sanitizeLyricsAiCustomInstruction(
                obj.optString("lyricsAiCustomInstruction", "")
            ),
            collectionHiddenMenus = stringSet("collectionHiddenMenus"),
            // JSON lama tanpa kunci ini: Mode Performa mati (bawaan).
            performanceModeEnabled = obj.optBoolean("performanceModeEnabled", false)
        )
    }

    suspend fun exportCatalogToUri(
        targetUri: Uri,
        options: CatalogExportOptions = CatalogExportOptions()
    ): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val jsonText = buildCatalogJsonString(options)
            val root = JSONObject(jsonText)
            val count = root.optInt("totalCompletedItems", 0)
            context.contentResolver.openOutputStream(targetUri, "wt")?.use { out ->
                out.bufferedWriter(Charsets.UTF_8).use { writer ->
                    writer.write(jsonText)
                    writer.flush()
                }
            } ?: return@withContext Result.failure(IllegalStateException("Tidak dapat membuka URI tujuan ekspor."))

            logger.log(
                level = "SUCCESS",
                category = "CATALOG",
                title = "Indeks Lengkap Berhasil Diekspor",
                message = "$count file tercadangkan beserta folder, Love, file tersembunyi, pengaturan, dan arsip penghapusan disimpan ke file JSON. Nama file tersembunyi ikut terbaca di JSON, jangan bagikan file ini ke orang lain." +
                    if (options.includeApiKeys || options.includeBotTokens) {
                        " File memuat rahasia plaintext atas pilihan pengguna."
                    } else {
                        ""
                    }
            )
            Result.success(count)
        } catch (e: Exception) {
            logger.log("ERROR", "CATALOG", "Gagal Mengekspor Katalog", e.message ?: "Error tidak diketahui")
            Result.failure(e)
        }
    }

    suspend fun savePersistentCatalogLocally(
        allowEmpty: Boolean = false
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            // Salinan persisten tidak pernah memuat rahasia.
            val jsonText = buildCatalogJsonString(CatalogExportOptions())
            val root = JSONObject(jsonText)
            val count = root.optInt("totalCompletedItems", 0)
            // Katalog kosong biasanya tidak menimpa salinan lama (jaga-jaga
            // DB sesaat kosong), kecuali setelah Pulihkan Persis yang
            // memang menghasilkan katalog kosong: salinan lama wajib
            // diganti agar pemulihan otomatis tidak menghidupkannya lagi.
            if (count == 0 && !allowEmpty) return@withContext false

            val internalFile = File(context.filesDir, "telegram_backup_persistent_catalog.json")
            internalFile.writeText(jsonText, Charsets.UTF_8)

            runCatching {
                context.getExternalFilesDir(null)?.let { extDir ->
                    val extFile = File(extDir, "telegram_backup_persistent_catalog.json")
                    extFile.writeText(jsonText, Charsets.UTF_8)
                }
            }
            true
        } catch (e: Exception) {
            false
        }
    }

    suspend fun autoRestorePersistentCatalogIfEmpty(): CatalogImportSummary? = withContext(Dispatchers.IO) {
        try {
            val completedCount = dao.observeCompletedCount().first()
            if (completedCount > 0) return@withContext null

            val internalFile = File(context.filesDir, "telegram_backup_persistent_catalog.json")
            val externalFile = runCatching {
                context.getExternalFilesDir(null)?.let { File(it, "telegram_backup_persistent_catalog.json") }
            }.getOrNull()

            val targetFile = when {
                internalFile.exists() && internalFile.length() > 0 -> internalFile
                externalFile != null && externalFile.exists() && externalFile.length() > 0 -> externalFile
                else -> null
            } ?: return@withContext null

            val jsonText = targetFile.bufferedReader(Charsets.UTF_8).use { it.readText() }
            // Pemulihan otomatis tidak menimpa konfigurasi perangkat ini.
            val result = importCatalogFromJson(
                jsonText,
                CatalogImportOptions(mode = CatalogImportMode.MERGE, keepCurrentConfig = true)
            )
            result.getOrNull()?.also { summary ->
                if (summary.importedItems > 0) {
                    logger.log(
                        level = "SUCCESS",
                        category = "CATALOG",
                        title = "Katalog Dipulihkan Otomatis",
                        message = "Memulihkan ${summary.importedItems} file tercadangkan dari salinan persisten lokal."
                    )
                }
            }
        } catch (e: Exception) {
            null
        }
    }

    // ------------------------------------------------------------------
    // Impor
    // ------------------------------------------------------------------

    /**
     * Status yang boleh dibuang dari indeks oleh impor. Baris antrean /
     * transfer aktif (belum selesai) tidak pernah dibuang tanpa
     * membatalkan pekerjaannya: impor melewatinya dan melaporkannya.
     */
    private fun isRemovableByImport(status: String): Boolean = status in setOf(
        JobStatus.COMPLETED.name,
        JobStatus.RESTORED.name,
        JobStatus.FAILED.name,
        JobStatus.FAILED_PERMANENT.name,
        JobStatus.CANCELED.name
    )

    /** Pencocok tombstone gabungan (arsip lokal + arsip dari JSON). */
    private class TombstoneMatcher(tombstones: List<DeletedTombstoneEntity>) {
        private val shaKeys = tombstones.map { it.tombstoneKey }.toSet()
        private val nameOnlyKeys = tombstones
            .filter { it.sha256.isBlank() }
            .map { it.tombstoneKey }
            .toSet()

        fun matches(sha256: String, sizeBytes: Long, displayName: String): Boolean {
            val shaKey = tombstoneKeyFor(sha256, sizeBytes, "")
            if (shaKey.isNotBlank() && shaKey in shaKeys) return true
            val nameKey = tombstoneKeyFor("", sizeBytes, displayName)
            return nameKey.isNotBlank() && nameKey in nameOnlyKeys
        }

        fun matches(item: BackupItemEntity): Boolean =
            matches(item.sha256, item.sizeBytes, item.displayName)
    }

    private fun readCatalogText(sourceUri: Uri): String? =
        context.contentResolver.openInputStream(sourceUri)?.use { input ->
            input.buffered(64 * 1024).reader(Charsets.UTF_8).use { it.readText() }
        }

    suspend fun previewCatalogFromUri(sourceUri: Uri): Result<CatalogImportPreview> =
        withContext(Dispatchers.IO) {
            try {
                val rawJson = readCatalogText(sourceUri)
                    ?: return@withContext Result.failure(
                        IllegalStateException("File katalog tidak dapat dibaca.")
                    )
                val root = JSONObject(rawJson)
                val version = root.optInt("schemaVersion", 0)
                if (version < 1) {
                    return@withContext Result.failure(
                        IllegalArgumentException("Format file katalog tidak dikenali (schemaVersion invalid).")
                    )
                }
                if (version > CATALOG_SCHEMA_VERSION) {
                    return@withContext Result.failure(
                        IllegalArgumentException(
                            "File indeks schema v$version lebih baru dari yang didukung aplikasi ini (v$CATALOG_SCHEMA_VERSION). Perbarui Keepbox dulu."
                        )
                    )
                }
                // Item valid sama persis dengan parser impor: hash+ukuran
                // ada dan minimal satu bagian punya file_id Telegram.
                data class PreviewItem(
                    val id: String,
                    val sha256: String,
                    val sizeBytes: Long,
                    val displayName: String
                )
                val itemsArray = root.optJSONArray("items") ?: JSONArray()
                val previewItems = ArrayList<PreviewItem>()
                for (i in 0 until itemsArray.length()) {
                    val obj = itemsArray.optJSONObject(i) ?: continue
                    val sha = obj.optString("sha256", "")
                    val size = obj.optLong("sizeBytes", 0L)
                    if (sha.isBlank() || size <= 0L) continue
                    val partsArr = obj.optJSONArray("parts") ?: JSONArray()
                    val hasUsablePart = (0 until partsArr.length()).any { pi ->
                        partsArr.optJSONObject(pi)
                            ?.optString("telegramFileId", "")
                            ?.isNotBlank() == true
                    }
                    if (!hasUsablePart) continue
                    previewItems.add(
                        PreviewItem(
                            id = obj.optString("id", ""),
                            sha256 = sha,
                            sizeBytes = size,
                            displayName = obj.optString("displayName", "")
                        )
                    )
                }
                // Arsip terhapus lokal perangkat ini ikut dihitung:
                // item JSON yang cocok dengannya tidak akan dihidupkan.
                val localTombstones = dao.getAllDeletedTombstones()
                val localMatcher = TombstoneMatcher(localTombstones)
                val blocked = previewItems.count {
                    localMatcher.matches(it.sha256, it.sizeBytes, it.displayName)
                }
                val effectiveIds = previewItems
                    .filterNot { localMatcher.matches(it.sha256, it.sizeBytes, it.displayName) }
                    .map { it.id }
                    .filter { it.isNotBlank() }
                    .toSet()
                // Estimasi Persis memakai predikat yang sama dengan impor
                // sebenarnya: baris terminal/selesai di luar JSON dibuang,
                // baris antrean/transfer aktif dilewati (dihitung terpisah).
                val snapshot = dao.getAllItemsSnapshot()
                val removalEstimate = snapshot.count {
                    it.id !in effectiveIds && isRemovableByImport(it.status)
                }
                val skippedActiveEstimate = snapshot.count {
                    !isRemovableByImport(it.status)
                }
                val botsJson = root.optJSONObject("bots")
                val hasBotTokens = botsJson != null && BotRole.values().any { role ->
                    botsJson.optJSONObject(role.vaultKey)?.optString("token", "")?.isNotBlank() == true
                }
                val watchedArray = root.optJSONArray("watchedFolders") ?: JSONArray()
                val watchedNames = (0 until watchedArray.length()).mapNotNull { i ->
                    watchedArray.optJSONObject(i)?.optString("displayName", "")
                        ?.takeIf { it.isNotBlank() }
                }
                Result.success(
                    CatalogImportPreview(
                        schemaVersion = version,
                        exportedAt = root.optLong("exportedAt", 0L),
                        itemCount = previewItems.size,
                        tombstoneCount = root.optJSONArray("tombstones")?.length() ?: 0,
                        folderCount = root.optJSONArray("folders")?.length() ?: 0,
                        favoriteCount = root.optJSONArray("favorites")?.length() ?: 0,
                        hiddenCount = root.optJSONArray("hiddenItems")?.length() ?: 0,
                        hasSettings = root.optJSONObject("settings") != null,
                        hasApiKeys = (root.optJSONObject("lyricsAiKeys")?.length() ?: 0) > 0,
                        hasBotTokens = hasBotTokens,
                        watchedFolderNames = watchedNames,
                        exactRemovalEstimate = removalEstimate,
                        destinationConfigured =
                            tokenStore.getBackupBotConfig()?.token?.isNotBlank() == true,
                        exactAvailable = version == CATALOG_SCHEMA_VERSION,
                        exactSkippedActiveEstimate = skippedActiveEstimate,
                        blockedByLocalTombstoneCount = blocked
                    )
                )
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun importCatalogFromUri(
        sourceUri: Uri,
        options: CatalogImportOptions = CatalogImportOptions()
    ): Result<CatalogImportSummary> = withContext(Dispatchers.IO) {
        try {
            val rawJson = readCatalogText(sourceUri)
                ?: return@withContext Result.failure(IllegalStateException("File katalog tidak dapat dibaca."))
            val res = importCatalogFromJson(rawJson, options)
            val summary = res.getOrNull() ?: return@withContext res
            // Salinan persisten diperbarui ke keadaan hasil impor (tanpa
            // rahasia) agar pemulihan otomatis tidak menghidupkan keadaan
            // lama. Pulihkan Persis boleh menghasilkan katalog kosong:
            // salinan lama tetap wajib diganti/dibersihkan, dan kegagalan
            // menyimpannya dilaporkan, bukan ditelan.
            val saved = savePersistentCatalogLocally(
                allowEmpty = options.mode == CatalogImportMode.EXACT
            )
            if (!saved) {
                logger.log(
                    "ERROR", "CATALOG", "Salinan Persisten Gagal Diperbarui",
                    "Impor selesai tetapi salinan persisten lokal gagal ditulis; " +
                        "pemulihan otomatis bisa menghidupkan katalog lama."
                )
            }
            Result.success(summary.copy(persistentCopySaved = saved))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private data class ParsedCatalogItem(
        val entity: BackupItemEntity,
        val parts: List<BackupPartEntity>
    )

    suspend fun importCatalogFromJson(
        rawJson: String,
        options: CatalogImportOptions = CatalogImportOptions()
    ): Result<CatalogImportSummary> = withContext(Dispatchers.IO) {
        try {
            val root = JSONObject(rawJson)
            val version = root.optInt("schemaVersion", 0)
            if (version < 1) {
                return@withContext Result.failure(
                    IllegalArgumentException("Format file katalog tidak dikenali (schemaVersion invalid).")
                )
            }
            if (version > CATALOG_SCHEMA_VERSION) {
                return@withContext Result.failure(
                    IllegalArgumentException(
                        "File indeks schema v$version lebih baru dari yang didukung aplikasi ini (v$CATALOG_SCHEMA_VERSION). Perbarui Keepbox dulu."
                    )
                )
            }
            val exact = options.mode == CatalogImportMode.EXACT
            if (exact && version != CATALOG_SCHEMA_VERSION) {
                // File v1 hanya katalog: Pulihkan Persis darinya akan
                // mengosongkan folder/Love/pengaturan tanpa data pengganti.
                return@withContext Result.failure(
                    IllegalArgumentException(
                        "Pulihkan Persis hanya untuk indeks schema v$CATALOG_SCHEMA_VERSION. File v$version hanya bisa diimpor dengan mode Gabung."
                    )
                )
            }
            val nowMillis = System.currentTimeMillis()

            // Blok yang absen berarti "tidak disentuh", bukan "kosong":
            // hanya blok yang benar-benar ada di JSON yang diterapkan.
            val foldersBlock = root.optJSONArray("folders")
            val favoritesBlock = root.optJSONArray("favorites")
            val hiddenBlock = root.optJSONArray("hiddenItems")
            val tombstonesBlock = root.optJSONArray("tombstones")

            // --- Parse item katalog ---
            val itemsArray = root.optJSONArray("items") ?: JSONArray()
            val parsedItems = ArrayList<ParsedCatalogItem>()
            var skippedItems = 0
            for (i in 0 until itemsArray.length()) {
                val obj = itemsArray.optJSONObject(i) ?: continue
                val sha256 = obj.optString("sha256", "")
                val sizeBytes = obj.optLong("sizeBytes", 0L)
                val partsArr = obj.optJSONArray("parts") ?: JSONArray()
                if (sha256.isBlank() || sizeBytes <= 0L || partsArr.length() == 0) {
                    skippedItems++
                    continue
                }
                val itemId = obj.optString("id").ifBlank { java.util.UUID.randomUUID().toString() }
                val entity = BackupItemEntity(
                    id = itemId,
                    sourceUri = obj.optString("sourceUri", "catalog://imported/$itemId"),
                    displayName = obj.optString("displayName", "file_$itemId"),
                    mimeType = obj.optString("mimeType", "application/octet-stream"),
                    category = obj.optString("category", "FILE"),
                    sizeBytes = sizeBytes,
                    sha256 = sha256,
                    status = JobStatus.COMPLETED.name,
                    totalParts = obj.optInt("totalParts", partsArr.length()),
                    uploadedParts = partsArr.length(),
                    uploadedBytes = sizeBytes,
                    botId = obj.optLong("botId", 0L),
                    targetChatId = obj.optLong("targetChatId", 0L),
                    createdAt = obj.optLong("createdAt", nowMillis),
                    updatedAt = nowMillis,
                    backedUpAt = obj.optLong("backedUpAt", nowMillis),
                    schemaVersion = version
                )
                val parts = ArrayList<BackupPartEntity>()
                for (p in 0 until partsArr.length()) {
                    val pObj = partsArr.optJSONObject(p) ?: continue
                    val part = BackupPartEntity(
                        itemId = itemId,
                        partIndex = pObj.optInt("partIndex", p + 1),
                        totalParts = pObj.optInt("totalParts", partsArr.length()),
                        partSizeBytes = pObj.optLong("partSizeBytes", 0L),
                        partSha256 = pObj.optString("partSha256", ""),
                        telegramFileId = pObj.optString("telegramFileId", ""),
                        telegramFileUniqueId = pObj.optString("telegramFileUniqueId", ""),
                        telegramMessageId = pObj.optLong("telegramMessageId", 0L),
                        botId = pObj.optLong("botId", entity.botId),
                        chatId = pObj.optLong("chatId", entity.targetChatId),
                        uploadedAt = pObj.optLong("uploadedAt", nowMillis)
                    )
                    if (part.telegramFileId.isNotBlank()) parts.add(part)
                }
                if (parts.isEmpty()) {
                    skippedItems++
                    continue
                }
                parsedItems.add(ParsedCatalogItem(entity, parts))
            }

            // --- Tombstone: arsip JSON digabung arsip lokal (union) ---
            // Arsip lokal tidak pernah dihapus oleh impor, dan item JSON
            // yang cocok dengan arsip mana pun tidak dihidupkan lagi:
            // JSON lama tidak bisa membangkitkan file yang sudah dihapus
            // permanen di perangkat ini.
            val jsonShaKeys = parsedItems.map {
                tombstoneKeyFor(it.entity.sha256, it.entity.sizeBytes, "")
            }.toSet()
            val jsonNameKeys = parsedItems.map {
                tombstoneKeyFor("", it.entity.sizeBytes, it.entity.displayName)
            }.toSet()
            val jsonTombstones = ArrayList<DeletedTombstoneEntity>()
            if (tombstonesBlock != null) {
                for (i in 0 until tombstonesBlock.length()) {
                    val obj = tombstonesBlock.optJSONObject(i) ?: continue
                    val sha = obj.optString("sha256", "").trim().lowercase()
                    val size = obj.optLong("sizeBytes", 0L)
                    val name = obj.optString("displayName", "")
                    val key = tombstoneKeyFor(sha, size, name)
                    if (key.isBlank() || key in jsonShaKeys) continue
                    if (sha.isBlank() && key in jsonNameKeys) continue
                    jsonTombstones.add(
                        DeletedTombstoneEntity(
                            tombstoneKey = key,
                            sha256 = sha,
                            sizeBytes = size,
                            displayName = name,
                            deletedAt = obj.optLong("deletedAt", nowMillis),
                            itemId = obj.optString("itemId", ""),
                            sourceUri = obj.optString("sourceUri", ""),
                            mimeType = obj.optString("mimeType", ""),
                            category = obj.optString("category", ""),
                            totalParts = obj.optInt("totalParts", 0),
                            botId = obj.optLong("botId", 0L),
                            targetChatId = obj.optLong("targetChatId", 0L),
                            createdAt = obj.optLong("createdAt", 0L),
                            backedUpAt = obj.optLong("backedUpAt", 0L),
                            partsJson = obj.optJSONArray("parts")?.toString() ?: ""
                        )
                    )
                }
            }
            val localTombstones = dao.getAllDeletedTombstones()
            // Arsip JSON lama tanpa data hidupkan tidak boleh menimpa
            // arsip lokal yang lebih lengkap untuk file yang sama.
            val localByKey = localTombstones.associateBy { it.tombstoneKey }
            val mergedJsonTombstones = jsonTombstones.map { incoming ->
                val local = localByKey[incoming.tombstoneKey]
                if (local != null && local.partsJson.length > incoming.partsJson.length) {
                    local
                } else {
                    incoming
                }
            }
            val unionMatcher = TombstoneMatcher(localTombstones + jsonTombstones)

            val blockedItems = parsedItems.filter { unionMatcher.matches(it.entity) }
            val effectiveItems = parsedItems.filterNot { unionMatcher.matches(it.entity) }
            val blockedByTombstoneItems = blockedItems.size
            skippedItems += blockedByTombstoneItems

            // --- Hitung perubahan katalog (belum menyentuh DB) ---
            val snapshot = dao.getAllItemsSnapshot()
            var importedItems = 0
            var importedParts = 0
            var removedItems = 0
            var skippedActiveItems = 0
            var tombstonesApplied = blockedByTombstoneItems
            val itemsToUpsert: List<ParsedCatalogItem>
            val rowsToRemove: List<BackupItemEntity>
            val removeFavoriteKeys = ArrayList<String>()

            if (exact) {
                // Katalog dibuat persis seperti JSON untuk baris
                // selesai/terminal. Baris antrean/transfer aktif dilewati
                // (tidak dibatalkan diam-diam) dan dilaporkan.
                val effectiveIds = effectiveItems.map { it.entity.id }.toSet()
                rowsToRemove = snapshot.filter {
                    it.id !in effectiveIds && isRemovableByImport(it.status)
                }
                val activeIds = snapshot
                    .filterNot { isRemovableByImport(it.status) }
                    .map { it.id }
                    .toSet()
                skippedActiveItems = activeIds.size
                // Baris aktif dengan id sama tidak ditimpa katalog JSON.
                itemsToUpsert = effectiveItems.filterNot { it.entity.id in activeIds }
                skippedItems += effectiveItems.size - itemsToUpsert.size
                removedItems = rowsToRemove.size
                tombstonesApplied += rowsToRemove.count { unionMatcher.matches(it) }
            } else {
                // Gabung: katalog lama perilaku v1, ditambah tombstone.
                val existingKeys = HashSet<String>(256)
                for (summary in dao.getCompletedHashSizeSummaries()) {
                    existingKeys.add("${summary.sha256.lowercase(Locale.ROOT)}:${summary.sizeBytes}")
                }
                val toInsert = ArrayList<ParsedCatalogItem>()
                for (parsed in effectiveItems) {
                    val key = "${parsed.entity.sha256.lowercase(Locale.ROOT)}:${parsed.entity.sizeBytes}"
                    if (!existingKeys.add(key)) {
                        skippedItems++
                        continue
                    }
                    toInsert.add(parsed)
                }
                itemsToUpsert = toInsert
                // Tombstone (JSON + lokal) menghapus item tujuan yang
                // cocok dan sudah terminal; yang masih aktif dilewati.
                val victims = snapshot.filter {
                    unionMatcher.matches(it) && isRemovableByImport(it.status)
                }
                skippedActiveItems = snapshot.count {
                    unionMatcher.matches(it) && !isRemovableByImport(it.status)
                }
                rowsToRemove = victims
                removedItems = victims.size
                tombstonesApplied += victims.size
                for (victim in victims) {
                    removeFavoriteKeys.add(
                        "name:${victim.displayName.trim().lowercase()}:${victim.sizeBytes}"
                    )
                }
            }
            importedItems = itemsToUpsert.size
            importedParts = itemsToUpsert.sumOf { it.parts.size }

            // --- Parse folder + Love (absen = tidak disentuh) ---
            val foldersToImport = ArrayList<Pair<CollectionFolderEntity, List<String>>>()
            if (foldersBlock != null) {
                for (i in 0 until foldersBlock.length()) {
                    val obj = foldersBlock.optJSONObject(i) ?: continue
                    val name = obj.optString("name", "").trim()
                    if (name.isBlank()) continue
                    val keysArr = obj.optJSONArray("itemKeys") ?: JSONArray()
                    val keys = (0 until keysArr.length()).mapNotNull { k ->
                        keysArr.optString(k, "").trim().takeIf { it.isNotBlank() }
                    }
                    foldersToImport.add(
                        CollectionFolderEntity(
                            name = name,
                            createdAt = obj.optLong("createdAt", nowMillis),
                            updatedAt = obj.optLong("updatedAt", nowMillis)
                        ) to keys
                    )
                }
            }
            val favoritesToImport = ArrayList<CollectionFavoriteEntity>()
            if (favoritesBlock != null) {
                for (i in 0 until favoritesBlock.length()) {
                    val obj = favoritesBlock.optJSONObject(i) ?: continue
                    val key = obj.optString("itemKey", "").trim()
                    if (key.isBlank()) continue
                    favoritesToImport.add(
                        CollectionFavoriteEntity(
                            itemKey = key,
                            addedAt = obj.optLong("addedAt", nowMillis)
                        )
                    )
                }
            }

            val hiddenToImport = ArrayList<CollectionHiddenItemEntity>()
            if (hiddenBlock != null) {
                for (i in 0 until hiddenBlock.length()) {
                    val obj = hiddenBlock.optJSONObject(i) ?: continue
                    val key = obj.optString("itemKey", "").trim()
                    if (key.isBlank()) continue
                    hiddenToImport.add(
                        CollectionHiddenItemEntity(
                            itemKey = key,
                            hiddenAt = obj.optLong("hiddenAt", nowMillis)
                        )
                    )
                }
            }

            // --- Satu transaksi Room untuk seluruh perubahan DB ---
            val (foldersImported, favoritesImported) = dao.applyCatalogImportTransaction(
                removeItemIds = rowsToRemove.map { it.id },
                items = itemsToUpsert.map { it.entity },
                parts = itemsToUpsert.flatMap { it.parts },
                // Union: hanya menambah arsip JSON, arsip lokal tetap.
                tombstones = mergedJsonTombstones,
                replaceFolders = exact && foldersBlock != null,
                folders = foldersToImport,
                replaceFavorites = exact && favoritesBlock != null,
                favorites = favoritesToImport,
                removeFavoriteAndMembershipKeys = removeFavoriteKeys,
                replaceHiddenItems = exact && hiddenBlock != null,
                hiddenItems = hiddenToImport
            )

            // --- Pengaturan + rahasia (kecuali pertahankan konfigurasi) ---
            var settingsApplied = false
            var secretsApplied = 0
            var botsImported = 0
            var aiBaseUrlCleared = false
            if (!options.keepCurrentConfig) {
                val keysJson = root.optJSONObject("lyricsAiKeys")
                root.optJSONObject("settings")?.let { settingsObj ->
                    val imported = settingsFromJson(settingsObj)
                    val installedPackages = imported.notificationSelectedPackages.filter { pkg ->
                        runCatching {
                            context.packageManager.getPackageInfo(pkg, 0)
                            true
                        }.getOrDefault(false)
                    }.toSet()
                    // Base URL AI hanya ikut bila API key provider yang
                    // sama juga ikut dari JSON. Tanpa itu, key lama di
                    // perangkat ini tidak boleh terkirim ke host baru.
                    val keyForProvider = keysJson
                        ?.optString(imported.lyricsAiProvider, "")
                        ?.trim()
                        .orEmpty()
                    val safeBaseUrl = if (
                        imported.lyricsAiBaseUrl.isNotBlank() && keyForProvider.isBlank()
                    ) {
                        aiBaseUrlCleared = true
                        ""
                    } else {
                        imported.lyricsAiBaseUrl
                    }
                    preferences.applyImportedSettings(
                        imported.copy(
                            notificationSelectedPackages = installedPackages,
                            lyricsAiBaseUrl = safeBaseUrl
                        )
                    )
                    settingsApplied = true
                }
                root.optJSONObject("bots")?.let { botsJson ->
                    for (role in BotRole.values()) {
                        val obj = botsJson.optJSONObject(role.vaultKey) ?: continue
                        val token = obj.optString("token", "").trim()
                        // Tanpa token, metadata saja tidak cukup untuk
                        // memulihkan bot; konfigurasi saat ini dibiarkan.
                        if (token.isBlank()) continue
                        // Bot hasil impor belum terverifikasi di perangkat
                        // ini: pengguna wajib tes/verifikasi ulang sebelum
                        // bot dipakai mengirim apa pun.
                        tokenStore.saveBotConfig(
                            role,
                            VerifiedBotConfig(
                                token = token,
                                botId = obj.optLong("botId", 0L),
                                botUsername = obj.optString("botUsername", ""),
                                botFirstName = obj.optString("botFirstName", ""),
                                verifiedChatId = obj.optLong("verifiedChatId", 0L),
                                verifiedChatTitle = obj.optString("verifiedChatTitle", ""),
                                verifiedUserId = obj.optLong("verifiedUserId", 0L),
                                verifiedAt = 0L,
                                lastCheckedAt = 0L,
                                lastCheckOk = false,
                                verificationStatus = "BELUM_DIVERIFIKASI",
                                ownerIdentityPaired = false
                            )
                        )
                        secretsApplied++
                        botsImported++
                    }
                }
                keysJson?.let {
                    val providers = it.keys()
                    while (providers.hasNext()) {
                        val provider = providers.next()
                        val key = it.optString(provider, "").trim()
                        if (key.isNotBlank()) {
                            tokenStore.saveLyricsAiApiKey(provider, key)
                            secretsApplied++
                        }
                    }
                }
            }

            // --- Penanda sembunyi: hanya dari tombstone ---
            // Item yang dibuang mode Persis tanpa tombstone TIDAK
            // disembunyikan permanen: file lokalnya boleh muncul lagi
            // sebagai belum tercadangkan (janji mode ini hanya indeks).
            // Sebaliknya item hasil impor dibuka penandanya agar tidak
            // tersembunyi oleh penanda lama perangkat tujuan.
            val tombstonedRemovedUris = rowsToRemove
                .filter { unionMatcher.matches(it) }
                .map { it.sourceUri }
                .filter { it.isNotBlank() }
            if (tombstonedRemovedUris.isNotEmpty()) {
                preferences.markUrisDeletedFromCollection(tombstonedRemovedUris)
            }
            val importedUris = itemsToUpsert
                .map { it.entity.sourceUri }
                .filter { it.isNotBlank() }
            if (importedUris.isNotEmpty()) {
                preferences.unmarkUrisDeletedFromCollection(importedUris)
            }

            // Folder SAF: izin tidak bisa berpindah; hitung yang belum
            // terpasang di perangkat ini sebagai pengingat pilih ulang.
            val watchedArray = root.optJSONArray("watchedFolders") ?: JSONArray()
            val currentTreeUris = dao.getAllMonitoredFolders().map { it.treeUri }.toSet()
            var safNeedingPermission = 0
            for (i in 0 until watchedArray.length()) {
                val obj = watchedArray.optJSONObject(i) ?: continue
                if (obj.optString("treeUri", "") !in currentTreeUris) safNeedingPermission++
            }

            val summary = CatalogImportSummary(
                importedItems = importedItems,
                importedParts = importedParts,
                skippedItems = skippedItems,
                tombstonesApplied = tombstonesApplied,
                foldersImported = foldersImported,
                favoritesImported = favoritesImported,
                hiddenImported = hiddenToImport.size,
                removedItems = removedItems,
                settingsApplied = settingsApplied,
                secretsApplied = secretsApplied,
                safFoldersNeedingPermission = safNeedingPermission,
                mode = options.mode,
                skippedActiveItems = skippedActiveItems,
                blockedByTombstoneItems = blockedByTombstoneItems,
                botsImported = botsImported,
                aiBaseUrlCleared = aiBaseUrlCleared
            )
            logger.log(
                level = "SUCCESS",
                category = "CATALOG",
                title = if (exact) "Pulihkan Persis Selesai" else "Impor Indeks Selesai",
                message = "Mode ${options.mode.name}: ${summary.importedItems} file (${summary.importedParts} bagian), " +
                    "dilewati ${summary.skippedItems} (terblokir arsip terhapus ${summary.blockedByTombstoneItems}), " +
                    "dibuang dari indeks ${summary.removedItems}, antrean aktif dilewati ${summary.skippedActiveItems}, " +
                    "tombstone diterapkan ${summary.tombstonesApplied}, folder ${summary.foldersImported}, " +
                    "Love ${summary.favoritesImported}, file tersembunyi ${summary.hiddenImported}, pengaturan ${if (settingsApplied) "diterapkan" else "dipertahankan"}, " +
                    "rahasia dipulihkan ${summary.secretsApplied} (bot belum terverifikasi ${summary.botsImported}), " +
                    "base URL AI dibuang ${summary.aiBaseUrlCleared}, " +
                    "folder SAF perlu izin ulang ${summary.safFoldersNeedingPermission}."
            )
            Result.success(summary)
        } catch (e: Exception) {
            logger.log("ERROR", "CATALOG", "Gagal Mengimpor Katalog", e.message ?: "File JSON rusak")
            Result.failure(e)
        }
    }

    // ------------------------------------------------------------------
    // Hidupkan File Lama
    // ------------------------------------------------------------------

    data class RevivedFile(
        val displayName: String,
        val localFilePresent: Boolean
    )

    private fun isLocalFilePresent(sourceUriString: String): Boolean {
        if (sourceUriString.isBlank() ||
            sourceUriString.startsWith("deleted_local://")
        ) {
            return false
        }
        return runCatching {
            val uri = Uri.parse(sourceUriString)
            when (uri.scheme) {
                "file" -> uri.path?.let { File(it).exists() } ?: false
                "content" -> context.contentResolver.query(
                    uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null
                )?.use { it.moveToFirst() } ?: false
                else -> false
            }
        }.getOrDefault(false)
    }

    /**
     * Menghidupkan file dari arsip terhapus permanen: file_id setiap
     * bagian diverifikasi dulu ke Telegram (getFile). Bila ada yang
     * sudah tidak terjangkau, arsip dipertahankan dan kegagalannya
     * dilaporkan jujur. Berhasil = item masuk lagi sebagai
     * COMPLETED (Hanya Cloud bila file lokal sudah tidak ada),
     * penanda sembunyi dibuka, arsip dibuang.
     */
    suspend fun reviveDeletedFile(tombstoneKey: String): Result<RevivedFile> =
        withContext(Dispatchers.IO) {
            try {
                val tombstone = dao.getDeletedTombstone(tombstoneKey)
                    ?: return@withContext Result.failure(
                        IllegalStateException("Arsip file terhapus tidak ditemukan.")
                    )
                val itemId = tombstone.itemId.ifBlank {
                    java.util.UUID.randomUUID().toString()
                }
                val parts = decodeTombstoneParts(tombstone.partsJson, itemId)
                if (parts.isEmpty()) {
                    return@withContext Result.failure(
                        IllegalStateException(
                            "Arsip lama ini tidak menyimpan data file Telegram, jadi file tidak bisa dihidupkan dari sini."
                        )
                    )
                }
                val botConfig = tokenStore.getBackupBotConfig()
                if (botConfig == null || botConfig.token.isBlank()) {
                    return@withContext Result.failure(
                        IllegalStateException(
                            "Backup Bot belum dikonfigurasi, jadi file_id tidak bisa diverifikasi. Arsip dipertahankan."
                        )
                    )
                }
                for (part in parts) {
                    when (val meta = backupClient.getRemoteFileMeta(
                        botConfig.token, part.telegramFileId
                    )) {
                        is TelegramApiResult.Success -> Unit
                        is TelegramApiResult.Error -> return@withContext Result.failure(
                            IllegalStateException(
                                "Bagian ${part.partIndex} dari ${parts.size} sudah tidak terjangkau di Telegram (${meta.description}). " +
                                    "File mungkin sudah benar-benar hilang dari server atau diunggah bot lain. Arsip dipertahankan."
                            )
                        )
                    }
                }
                val localPresent = isLocalFilePresent(tombstone.sourceUri)
                val nowMillis = System.currentTimeMillis()
                val item = BackupItemEntity(
                    id = itemId,
                    sourceUri = if (localPresent) {
                        tombstone.sourceUri
                    } else {
                        "deleted_local://$itemId"
                    },
                    displayName = tombstone.displayName.ifBlank { "file_$itemId" },
                    mimeType = tombstone.mimeType.ifBlank { "application/octet-stream" },
                    category = tombstone.category.ifBlank { "FILE" },
                    sizeBytes = tombstone.sizeBytes,
                    sha256 = tombstone.sha256,
                    status = JobStatus.COMPLETED.name,
                    totalParts = parts.size,
                    uploadedParts = parts.size,
                    uploadedBytes = tombstone.sizeBytes,
                    botId = tombstone.botId,
                    targetChatId = tombstone.targetChatId,
                    createdAt = if (tombstone.createdAt > 0L) tombstone.createdAt else nowMillis,
                    updatedAt = nowMillis,
                    backedUpAt = if (tombstone.backedUpAt > 0L) tombstone.backedUpAt else nowMillis,
                    schemaVersion = CATALOG_SCHEMA_VERSION
                )
                dao.reviveDeletedTombstone(tombstoneKey, item, parts)
                if (tombstone.sourceUri.isNotBlank()) {
                    preferences.unmarkUrisDeletedFromCollection(
                        listOf(tombstone.sourceUri)
                    )
                }
                logger.log(
                    level = "SUCCESS",
                    category = "CATALOG",
                    title = "File Lama Dihidupkan",
                    message = "${item.displayName} dimasukkan lagi ke katalog " +
                        if (localPresent) {
                            "dan file lokalnya masih ada."
                        } else {
                            "sebagai Hanya Cloud; unduh untuk memulihkannya ke perangkat."
                        }
                )
                Result.success(RevivedFile(item.displayName, localPresent))
            } catch (e: Exception) {
                logger.log(
                    "ERROR", "CATALOG", "Gagal Menghidupkan File Lama",
                    e.message ?: "Error tidak diketahui"
                )
                Result.failure(e)
            }
        }

    /** Menghapus satu arsip terhapus permanen dari daftar (tanpa hidupkan). */
    suspend fun removeDeletedArchive(tombstoneKey: String): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                val tombstone = dao.getDeletedTombstone(tombstoneKey)
                    ?: return@withContext Result.failure(
                        IllegalStateException("Arsip file terhapus tidak ditemukan.")
                    )
                dao.deleteDeletedTombstone(tombstoneKey)
                logger.log(
                    level = "WARN",
                    category = "CATALOG",
                    title = "Arsip Terhapus Dibuang",
                    message = "Arsip ${tombstone.displayName} dibuang dari daftar File Terhapus; " +
                        "JSON indeks lama kini bisa memunculkannya lagi bila diimpor."
                )
                Result.success(tombstone.displayName)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun uploadCatalogSnapshotToTelegram(): Result<Long> = withContext(Dispatchers.IO) {
        val botConfig = tokenStore.getBackupBotConfig()
            ?: return@withContext Result.failure(IllegalStateException("Backup Bot belum dikonfigurasi (BELUM DIKONFIGURASI)."))

        if (!botConfig.isReadyForDispatch) {
            return@withContext Result.failure(
                IllegalStateException(
                    "Tujuan Backup Bot (${botConfig.verifiedChatId}) berstatus ${botConfig.resolvedStatus.displayLabel}. Wajib melakukan Verifikasi Tujuan terlebih dahulu."
                )
            )
        }

        // Snapshot otomatis tidak pernah memuat API key / token bot.
        val jsonText = buildCatalogJsonString(CatalogExportOptions())
        val root = JSONObject(jsonText)
        val totalItems = root.optInt("totalCompletedItems", 0)
        val totalBytes = root.optLong("totalBytes", 0L)

        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val fileName = "gfar_backup_catalog_$stamp.json"
        val tempFile = File(context.cacheDir, fileName)

        try {
            tempFile.writeText(jsonText, Charsets.UTF_8)
            val caption = buildString {
                appendLine("🗂 SNAPSHOT INDEKS LENGKAP KEEPBOX")
                appendLine("Schema: v$CATALOG_SCHEMA_VERSION")
                appendLine("Total File: $totalItems file")
                appendLine("Total Ukuran: ${BackupAndRestoreOrchestrator.formatBytes(totalBytes)}")
                appendLine("Memuat katalog, folder, Love, pengaturan, dan arsip penghapusan. Tanpa API key/token.")
                appendLine("Simpan file JSON ini untuk memulihkan Keepbox kapan saja.")
            }

            when (val res = backupClient.sendDocumentFile(
                token = botConfig.token,
                chatId = botConfig.verifiedChatId,
                file = tempFile,
                uploadFileName = fileName,
                mimeType = "application/json",
                caption = caption
            )) {
                is TelegramApiResult.Success -> {
                    val now = System.currentTimeMillis()
                    preferences.recordCatalogSnapshotTime(now)
                    logger.log(
                        level = "SUCCESS",
                        category = "CATALOG",
                        title = "Snapshot Katalog Terkirim ke Telegram",
                        message = "File $fileName ($totalItems item) berhasil dikirim ke chat Backup Bot."
                    )
                    Result.success(res.data.messageId)
                }
                is TelegramApiResult.Error -> {
                    logger.log("ERROR", "CATALOG", "Gagal Mengirim Snapshot Katalog", res.description)
                    Result.failure(IllegalStateException(res.description))
                }
            }
        } finally {
            tempFile.delete()
        }
    }
}
