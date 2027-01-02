package com.example.data.db

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

data class BackupUriStatusSummary(
    val id: String,
    val sourceUri: String,
    val status: String,
    val sizeBytes: Long,
    val createdAt: Long
)

data class BackupCompletedHashSummary(
    val sha256: String,
    val sizeBytes: Long
)

data class SafNameSizeSummary(
    val docUri: String,
    val displayName: String,
    val sizeBytes: Long
)

@Dao
interface BackupDao {

    @Query("SELECT * FROM backup_items ORDER BY createdAt DESC, id DESC")
    fun observeAllItems(): Flow<List<BackupItemEntity>>

    @Query("SELECT * FROM backup_items WHERE status IN ('COMPLETED', 'RESTORING', 'RESTORED', 'DOWNLOADING', 'ASSEMBLING') ORDER BY createdAt DESC, id DESC")
    fun observeCatalogItems(): Flow<List<BackupItemEntity>>

    @Query("SELECT * FROM backup_items WHERE status NOT IN ('COMPLETED', 'RESTORED') ORDER BY updatedAt DESC")
    fun observeQueueAndHistoryItems(): Flow<List<BackupItemEntity>>

    @Query("SELECT * FROM backup_items ORDER BY createdAt ASC")
    suspend fun getAllItemsSnapshot(): List<BackupItemEntity>

    @Query("SELECT * FROM backup_items WHERE status IN ('COMPLETED', 'RESTORED') ORDER BY createdAt ASC")
    suspend fun getCompletedAndRestoredItems(): List<BackupItemEntity>

    @Query("SELECT * FROM backup_items WHERE status IN ('DOWNLOADING', 'ASSEMBLING', 'RESTORING') ORDER BY updatedAt DESC")
    suspend fun getInterruptedDownloadItems(): List<BackupItemEntity>

    @Query("SELECT sha256, sizeBytes FROM backup_items WHERE sha256 != '' AND status IN ('COMPLETED', 'RESTORED', 'RESTORING', 'DOWNLOADING', 'ASSEMBLING')")
    suspend fun getCompletedHashSizeSummaries(): List<BackupCompletedHashSummary>

    // COMPLETED-like rows first so summary-map merge never lets a stale
    // NOT_BACKED_UP row mask a completed backup for the same URI (beta.8).
    @Query("SELECT id, sourceUri, status, sizeBytes, createdAt FROM backup_items ORDER BY CASE WHEN status IN ('COMPLETED','RESTORED','RESTORING','DOWNLOADING','ASSEMBLING') THEN 0 WHEN status IN ('QUEUED','WAITING','UPLOADING','VERIFYING','PARTIAL','PAUSED','WAITING_NETWORK','RETRY_WAIT') THEN 1 ELSE 2 END, updatedAt DESC")
    suspend fun getLightweightUriSummaries(): List<BackupUriStatusSummary>

    // Beta.12: summary map dibaca per halaman agar seluruh tabel tidak
    // pernah sekaligus berada di RAM sebagai satu List.
    @Query("SELECT id, sourceUri, status, sizeBytes, createdAt FROM backup_items ORDER BY CASE WHEN status IN ('COMPLETED','RESTORED','RESTORING','DOWNLOADING','ASSEMBLING') THEN 0 WHEN status IN ('QUEUED','WAITING','UPLOADING','VERIFYING','PARTIAL','PAUSED','WAITING_NETWORK','RETRY_WAIT') THEN 1 ELSE 2 END, updatedAt DESC LIMIT :limit OFFSET :offset")
    suspend fun getLightweightUriSummariesPage(limit: Int, offset: Int): List<BackupUriStatusSummary>

    /** Jalur cepat beta.7: ringkasan hanya untuk URI yang berubah (index sourceUri). */
    @Query("SELECT id, sourceUri, status, sizeBytes, createdAt FROM backup_items WHERE sourceUri IN (:sourceUris) ORDER BY CASE WHEN status IN ('COMPLETED','RESTORED','RESTORING','DOWNLOADING','ASSEMBLING') THEN 0 WHEN status IN ('QUEUED','WAITING','UPLOADING','VERIFYING','PARTIAL','PAUSED','WAITING_NETWORK','RETRY_WAIT') THEN 1 ELSE 2 END, updatedAt DESC")
    suspend fun getUriSummariesBySourceUris(sourceUris: List<String>): List<BackupUriStatusSummary>

    @Query(
        """
        SELECT sourceUri FROM backup_items
        WHERE status IN (
            'COMPLETED', 'RESTORED', 'RESTORING', 'DOWNLOADING', 'ASSEMBLING',
            'QUEUED', 'UPLOADING', 'VERIFYING', 'PARTIAL', 'PAUSED',
            'WAITING_NETWORK', 'RETRY_WAIT'
        )
        """
    )
    suspend fun getAllProcessedSourceUris(): List<String>

    @Query("SELECT sourceUri FROM backup_items WHERE status IN ('COMPLETED', 'RESTORED', 'RESTORING', 'DOWNLOADING', 'ASSEMBLING')")
    suspend fun getAllCompletedSourceUris(): List<String>

    @Query("SELECT COUNT(*) FROM backup_items WHERE status IN ('COMPLETED', 'RESTORED') AND updatedAt >= :sinceMillis")
    suspend fun countCompletedSince(sinceMillis: Long): Int

    @Query("SELECT COALESCE(SUM(sizeBytes), 0) FROM backup_items WHERE status IN ('COMPLETED', 'RESTORED') AND updatedAt >= :sinceMillis")
    suspend fun sumCompletedBytesSince(sinceMillis: Long): Long

    @Query("SELECT * FROM backup_items WHERE id = :id LIMIT 1")
    suspend fun getItemById(id: String): BackupItemEntity?

    /** Hanya baris antrean sesi musik; pemanggil memecah id per 900 dan mengurutkan ulang. */
    @Query("SELECT * FROM backup_items WHERE id IN (:ids)")
    suspend fun getItemsByIds(ids: List<String>): List<BackupItemEntity>

    @Query("SELECT * FROM backup_items WHERE sha256 = :sha256 AND sizeBytes = :sizeBytes AND sha256 != '' AND status IN ('COMPLETED', 'RESTORED', 'RESTORING', 'DOWNLOADING', 'ASSEMBLING') LIMIT 1")
    suspend fun findCompletedDuplicate(sha256: String, sizeBytes: Long): BackupItemEntity?

    @Query("SELECT * FROM backup_items WHERE sha256 = :sha256 AND sizeBytes = :sizeBytes AND sha256 != '' AND status IN ('COMPLETED', 'RESTORED', 'RESTORING', 'DOWNLOADING', 'ASSEMBLING') ORDER BY backedUpAt DESC, updatedAt DESC")
    suspend fun findCompletedItemsByHashAndSize(sha256: String, sizeBytes: Long): List<BackupItemEntity>

    @Query("SELECT * FROM backup_items WHERE sha256 = :sha256 AND sizeBytes = :sizeBytes AND sha256 != '' AND status IN ('NOT_BACKED_UP', 'DISCOVERED', 'WAITING', 'QUEUED', 'UPLOADING', 'VERIFYING', 'PARTIAL', 'PAUSED', 'RETRY_WAIT', 'WAITING_NETWORK', 'FAILED_RETRYABLE') ORDER BY createdAt ASC LIMIT 1")
    suspend fun findActiveOrPendingDuplicate(sha256: String, sizeBytes: Long): BackupItemEntity?

    @Query("SELECT * FROM backup_items WHERE sha256 = :sha256 AND sizeBytes = :sizeBytes AND sha256 != '' ORDER BY updatedAt DESC LIMIT 1")
    suspend fun findAnyByHashAndSize(sha256: String, sizeBytes: Long): BackupItemEntity?

    @Query("SELECT * FROM backup_items WHERE LOWER(displayName) = LOWER(:displayName) AND sizeBytes = :sizeBytes AND sizeBytes > 0 AND status IN ('COMPLETED', 'RESTORED', 'RESTORING', 'DOWNLOADING', 'ASSEMBLING') LIMIT 1")
    suspend fun findCompletedByNameAndSize(displayName: String, sizeBytes: Long): BackupItemEntity?

    /** Beta.8: hash-only dedup — identical content already completed under any name/size metadata. */
    @Query("SELECT * FROM backup_items WHERE sha256 = :sha256 AND sha256 != '' AND status IN ('COMPLETED', 'RESTORED', 'RESTORING', 'DOWNLOADING', 'ASSEMBLING') ORDER BY backedUpAt DESC, updatedAt DESC LIMIT 1")
    suspend fun findCompletedByHashOnly(sha256: String): BackupItemEntity?

    /** Beta.8: name-only completed match, used to trigger real-size/hash resolution when MediaStore size is stale. */
    @Query("SELECT * FROM backup_items WHERE LOWER(displayName) = LOWER(:displayName) AND status IN ('COMPLETED', 'RESTORED', 'RESTORING', 'DOWNLOADING', 'ASSEMBLING') ORDER BY backedUpAt DESC, updatedAt DESC LIMIT 1")
    suspend fun findCompletedByNameOnly(displayName: String): BackupItemEntity?

    @Query("SELECT * FROM backup_items WHERE LOWER(displayName) = LOWER(:displayName) AND sizeBytes = :sizeBytes AND sizeBytes > 0 AND status IN ('COMPLETED', 'RESTORED', 'RESTORING', 'DOWNLOADING', 'ASSEMBLING') ORDER BY backedUpAt DESC, updatedAt DESC")
    suspend fun findCompletedItemsByNameAndSize(displayName: String, sizeBytes: Long): List<BackupItemEntity>

    @Query("SELECT * FROM backup_items WHERE LOWER(displayName) = LOWER(:displayName) AND sizeBytes = :sizeBytes AND sizeBytes > 0 AND status IN ('NOT_BACKED_UP', 'DISCOVERED', 'WAITING', 'QUEUED', 'UPLOADING', 'VERIFYING', 'PARTIAL', 'PAUSED', 'RETRY_WAIT', 'WAITING_NETWORK', 'FAILED_RETRYABLE') ORDER BY createdAt ASC LIMIT 1")
    suspend fun findActiveOrPendingByNameAndSize(displayName: String, sizeBytes: Long): BackupItemEntity?

    @Query("SELECT * FROM backup_items WHERE LOWER(displayName) = LOWER(:displayName) AND sizeBytes = :sizeBytes AND sizeBytes > 0 ORDER BY updatedAt DESC LIMIT 1")
    suspend fun findAnyByNameAndSize(displayName: String, sizeBytes: Long): BackupItemEntity?

    @Query("SELECT * FROM backup_items WHERE LOWER(displayName) = LOWER(:displayName) AND allowDuplicateOverride = 0 AND category IN ('PHOTO', 'VIDEO')")
    suspend fun findCameraMediaByName(displayName: String): List<BackupItemEntity>

    @Query("SELECT * FROM backup_items WHERE sourceUri = :sourceUri AND status NOT IN ('CANCELED', 'FAILED_PERMANENT', 'FAILED') ORDER BY updatedAt DESC LIMIT 1")
    suspend fun findExistingByUri(sourceUri: String): BackupItemEntity?

    @Query("SELECT * FROM backup_items WHERE sourceUri = :sourceUri ORDER BY updatedAt DESC LIMIT 1")
    suspend fun findAnyByUri(sourceUri: String): BackupItemEntity?

    @Query("SELECT * FROM backup_items WHERE status IN ('NOT_BACKED_UP', 'DISCOVERED', 'WAITING', 'QUEUED', 'UPLOADING', 'VERIFYING', 'PARTIAL', 'PAUSED', 'RETRY_WAIT', 'WAITING_NETWORK', 'FAILED_RETRYABLE') ORDER BY CASE WHEN status IN ('PARTIAL', 'UPLOADING', 'VERIFYING') THEN 0 ELSE 1 END, createdAt DESC, id DESC")
    suspend fun getPendingItemsForWorker(): List<BackupItemEntity>

    // Kunci DISTINCT selaras activityDistinctKey di BackupEntities:
    // duplikat manual per baris (tampil per baris juga di Aktivitas),
    // baris normal per hash+ukuran / sourceUri, dan baris tanpa hash
    // maupun URI per baris — kunci '' akan menggabungkan baris-baris
    // berbeda jadi satu hitungan padahal tampil terpisah. TRIM agar
    // hash/URI berisi spasi saja diperlakukan kosong seperti isBlank
    // di sisi Kotlin, dan prefix cabang mencegah kunci hash/URI/id
    // saling bertabrakan.
    @Query("SELECT COUNT(DISTINCT CASE WHEN allowDuplicateOverride = 1 THEN 'id:' || id WHEN TRIM(sha256) != '' THEN 'hash:' || sha256 || ':' || sizeBytes WHEN TRIM(sourceUri) != '' THEN 'uri:' || sourceUri ELSE 'id:' || id END) FROM backup_items WHERE status IN ('COMPLETED', 'RESTORED')")
    fun observeCompletedCount(): Flow<Int>

    @Query("SELECT COALESCE(SUM(sizeBytes), 0) FROM backup_items WHERE status IN ('COMPLETED', 'RESTORED')")
    fun observeTotalBackedUpBytes(): Flow<Long>

    // v1.9.5-beta.1: hitungan yang terlihat pengguna (badge Koleksi dan
    // total Beranda) mengecualikan file tersembunyi, agar badge tidak
    // membocorkan keberadaannya. Kunci SQL meniru collectionItemKey:
    // nama trim+lowercase+ukuran, lalu URI (bukan deleted_local://),
    // lalu id. Query mentah di atas tetap dipakai pemeriksaan internal
    // katalog (pemulihan otomatis tidak boleh terpicu hanya karena
    // semua file disembunyikan).
    @Query(
        "SELECT COUNT(DISTINCT CASE WHEN allowDuplicateOverride = 1 THEN 'id:' || id WHEN TRIM(sha256) != '' THEN 'hash:' || sha256 || ':' || sizeBytes WHEN TRIM(sourceUri) != '' THEN 'uri:' || sourceUri ELSE 'id:' || id END) " +
            "FROM backup_items WHERE status IN ('COMPLETED', 'RESTORED') AND " +
            "(CASE WHEN TRIM(displayName) != '' AND sizeBytes > 0 THEN 'name:' || LOWER(TRIM(displayName)) || ':' || sizeBytes " +
            "WHEN TRIM(sourceUri) != '' AND sourceUri NOT LIKE 'deleted_local://%' THEN 'uri:' || TRIM(sourceUri) " +
            "ELSE 'id:' || id END) NOT IN (SELECT itemKey FROM collection_hidden_items)"
    )
    fun observeVisibleCompletedCount(): Flow<Int>

    @Query(
        "SELECT COALESCE(SUM(sizeBytes), 0) FROM backup_items " +
            "WHERE status IN ('COMPLETED', 'RESTORED') AND " +
            "(CASE WHEN TRIM(displayName) != '' AND sizeBytes > 0 THEN 'name:' || LOWER(TRIM(displayName)) || ':' || sizeBytes " +
            "WHEN TRIM(sourceUri) != '' AND sourceUri NOT LIKE 'deleted_local://%' THEN 'uri:' || TRIM(sourceUri) " +
            "ELSE 'id:' || id END) NOT IN (SELECT itemKey FROM collection_hidden_items)"
    )
    fun observeVisibleTotalBackedUpBytes(): Flow<Long>

    /**
     * Jumlah antrean Beranda: hanya pekerjaan yang benar-benar menunggu
     * diproses. FAILED_RETRYABLE adalah keadaan gagal (tampil di Aktivitas
     * bagian Gagal dan dipulihkan berkala/manual), bukan antrean; menghitungnya
     * membuat "1 Antre" hantu yang tidak pernah bergerak setelah batas retry
     * tercapai karena antrean otomatis memang melewatinya. Baris pending
     * normal yang kontennya (hash+ukuran) atau URI-nya sudah COMPLETED juga
     * bukan antrean: itu duplikat basi yang tertutup baris selesai di
     * Aktivitas, dan dibersihkan nyata oleh deduplicateQueueItemsIfNeeded.
     * Duplikat manual (allowDuplicateOverride) tetap dihitung per baris
     * karena memang sengaja diantrekan pengguna dan tampil per baris di
     * Aktivitas. Daftar status di sini harus sama persis dengan
     * QUEUED_BACKUP_STATUSES di BackupEntities.
     */
    @Query(
        """
        SELECT COUNT(DISTINCT CASE WHEN pending.allowDuplicateOverride = 1 THEN 'id:' || pending.id WHEN TRIM(pending.sha256) != '' THEN 'hash:' || pending.sha256 || ':' || pending.sizeBytes WHEN TRIM(pending.sourceUri) != '' THEN 'uri:' || pending.sourceUri ELSE 'id:' || pending.id END)
        FROM backup_items AS pending
        WHERE pending.status IN (
            'NOT_BACKED_UP', 'DISCOVERED', 'WAITING', 'QUEUED',
            'WAITING_NETWORK', 'PARTIAL', 'PAUSED', 'RETRY_WAIT'
        )
        AND (
            pending.allowDuplicateOverride = 1
            OR NOT EXISTS (
                SELECT 1 FROM backup_items AS done
                WHERE done.id != pending.id
                  AND done.status IN ('COMPLETED', 'RESTORED', 'RESTORING')
                  AND (
                      (TRIM(pending.sha256) != '' AND done.sha256 = pending.sha256 AND done.sizeBytes = pending.sizeBytes)
                      OR (
                          TRIM(pending.sourceUri) != '' AND done.sourceUri = pending.sourceUri
                          AND done.sizeBytes = pending.sizeBytes
                          AND (TRIM(pending.sha256) = '' OR TRIM(done.sha256) = '' OR done.sha256 = pending.sha256)
                      )
                  )
            )
        )
        """
    )
    fun observeQueuedCount(): Flow<Int>

    @Query("SELECT COUNT(DISTINCT CASE WHEN allowDuplicateOverride = 1 THEN 'id:' || id WHEN TRIM(sha256) != '' THEN 'hash:' || sha256 || ':' || sizeBytes WHEN TRIM(sourceUri) != '' THEN 'uri:' || sourceUri ELSE 'id:' || id END) FROM backup_items WHERE status IN ('UPLOADING', 'VERIFYING', 'RESTORING', 'DOWNLOADING', 'ASSEMBLING')")
    fun observeActiveCount(): Flow<Int>

    @Query("SELECT MAX(backedUpAt) FROM backup_items WHERE status IN ('COMPLETED', 'RESTORED')")
    fun observeLastSuccessfulBackupTime(): Flow<Long?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertItem(item: BackupItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertItemsBatch(items: List<BackupItemEntity>)

    @Update
    suspend fun updateItem(item: BackupItemEntity)

    @Query("UPDATE backup_items SET createdAt = :createdAt WHERE id = :id AND (createdAt <= 0 OR createdAt > :createdAt)")
    suspend fun syncOriginalCreatedAt(id: String, createdAt: Long)

    @Transaction
    suspend fun syncOriginalCreatedAtBatch(updates: List<Pair<String, Long>>) {
        for ((id, createdAt) in updates) {
            syncOriginalCreatedAt(id, createdAt)
        }
    }

    @Query("UPDATE backup_items SET status = :status, updatedAt = :updatedAt, lastError = :lastError, errorPermanent = :permanent WHERE id = :id")
    suspend fun updateStatus(
        id: String,
        status: String,
        updatedAt: Long = System.currentTimeMillis(),
        lastError: String? = null,
        permanent: Boolean = false
    )

    @Query("UPDATE backup_items SET uploadedParts = :uploadedParts, uploadedBytes = :uploadedBytes, status = :status, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateProgress(
        id: String,
        uploadedParts: Int,
        uploadedBytes: Long,
        status: String,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("UPDATE backup_items SET sourceUri = :sourceUri WHERE id = :id AND sourceUri NOT LIKE 'deleted_local://%'")
    suspend fun updateSourceUri(id: String, sourceUri: String)

    @Query("DELETE FROM backup_items WHERE id = :id")
    suspend fun deleteItemById(id: String)

    @Query("DELETE FROM backup_items WHERE id IN (:ids)")
    suspend fun deleteItemsByIds(ids: List<String>)

    @Query("SELECT id FROM backup_items WHERE status IN (:statuses) AND backedUpAt IS NULL")
    suspend fun getItemIdsByStatusesWithoutBackup(statuses: List<String>): List<String>

    @Query("SELECT * FROM backup_items WHERE sourceUri = :sourceUri")
    suspend fun getItemsBySourceUri(sourceUri: String): List<BackupItemEntity>

    @Query("SELECT * FROM backup_items WHERE sourceUri IN (:sourceUris) ORDER BY updatedAt DESC")
    suspend fun getItemsBySourceUrisBatch(sourceUris: List<String>): List<BackupItemEntity>

    // Parts
    @Query("SELECT * FROM backup_parts WHERE itemId = :itemId ORDER BY partIndex ASC")
    suspend fun getPartsForItem(itemId: String): List<BackupPartEntity>

    @Query("SELECT * FROM backup_parts WHERE itemId IN (:itemIds) ORDER BY itemId ASC, partIndex ASC")
    suspend fun getPartsForItemIds(itemIds: List<String>): List<BackupPartEntity>

    @Query("SELECT * FROM backup_parts")
    suspend fun getAllParts(): List<BackupPartEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPart(part: BackupPartEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPartsBatch(parts: List<BackupPartEntity>)

    @Transaction
    suspend fun upsertItemsAndPartsBatch(
        items: List<BackupItemEntity>,
        parts: List<BackupPartEntity>
    ) {
        if (items.isNotEmpty()) {
            upsertItemsBatch(items)
        }
        if (parts.isNotEmpty()) {
            insertPartsBatch(parts)
        }
    }

    @Query("DELETE FROM backup_parts WHERE itemId = :itemId")
    suspend fun deletePartsForItem(itemId: String)

    @Query("DELETE FROM backup_parts WHERE itemId IN (:itemIds)")
    suspend fun deletePartsForItemIds(itemIds: List<String>)

    @Transaction
    suspend fun recordPartAndProgress(
        part: BackupPartEntity,
        uploadedParts: Int,
        uploadedBytes: Long,
        newStatus: String
    ) {
        insertPart(part)
        updateProgress(
            id = part.itemId,
            uploadedParts = uploadedParts,
            uploadedBytes = uploadedBytes,
            status = newStatus
        )
    }

    // Monitored Folders
    @Query("SELECT * FROM monitored_folders ORDER BY addedAt DESC")
    fun observeMonitoredFolders(): Flow<List<MonitoredFolderEntity>>

    @Query("SELECT * FROM monitored_folders WHERE enabled = 1")
    suspend fun getEnabledMonitoredFolders(): List<MonitoredFolderEntity>

    @Query("SELECT * FROM monitored_folders WHERE treeUri = :treeUri LIMIT 1")
    suspend fun getMonitoredFolderByTreeUri(treeUri: String): MonitoredFolderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMonitoredFolder(folder: MonitoredFolderEntity)

    @Query("UPDATE monitored_folders SET lastScannedAt = :timestampMillis WHERE id = :id")
    suspend fun updateMonitoredFolderLastScanned(id: Long, timestampMillis: Long = System.currentTimeMillis())

    @Query(
        """
        UPDATE monitored_folders
        SET lastScannedAt = :scannedAt,
            initialScanCompleted = :initialScanCompleted,
            lastCompleteScanAt = :lastCompleteScanAt,
            resumeCursorDocId = :resumeCursorDocId,
            lastKnownFileCount = :lastKnownFileCount,
            lastPermissionError = :lastPermissionError
        WHERE id = :id
        """
    )
    suspend fun updateMonitoredFolderScanState(
        id: Long,
        scannedAt: Long,
        initialScanCompleted: Boolean,
        lastCompleteScanAt: Long?,
        resumeCursorDocId: String?,
        lastKnownFileCount: Int,
        lastPermissionError: String? = null
    )

    @Query("SELECT * FROM monitored_folders WHERE id = :id LIMIT 1")
    suspend fun getMonitoredFolderById(id: Long): MonitoredFolderEntity?

    @Query(
        """
        UPDATE monitored_folders
        SET treeUri = :treeUri,
            displayName = :displayName,
            lastPermissionError = NULL
        WHERE id = :id
        """
    )
    suspend fun updateMonitoredFolderTreeUri(
        id: Long,
        treeUri: String,
        displayName: String
    )

    @Query(
        """
        UPDATE monitored_folders
        SET initialScanCompleted = 0,
            lastCompleteScanAt = NULL,
            resumeCursorDocId = NULL,
            lastKnownFileCount = 0
        WHERE id = :id
        """
    )
    suspend fun resetMonitoredFolderScanProgress(id: Long)

    @Query("DELETE FROM monitored_folders WHERE id = :id")
    suspend fun deleteMonitoredFolder(id: Long)

    // SAF Document Metadata Index (Stage 3)
    @Query("SELECT * FROM saf_document_metadata WHERE treeUri = :treeUri")
    suspend fun getSafMetadataForTree(treeUri: String): List<SafDocumentMetadataEntity>

    @Query("SELECT docUri, displayName, sizeBytes FROM saf_document_metadata")
    suspend fun getAllSafNameSizeSummaries(): List<SafNameSizeSummary>

    @Query("SELECT COUNT(*) FROM monitored_folders WHERE enabled = 1")
    suspend fun countEnabledMonitoredFolders(): Int

    @Query("SELECT * FROM saf_document_metadata WHERE docUri IN (:docUris)")
    suspend fun getSafMetadataByUris(docUris: List<String>): List<SafDocumentMetadataEntity>

    @Query("SELECT COUNT(*) FROM saf_document_metadata WHERE treeUri = :treeUri")
    suspend fun countSafMetadataForTree(treeUri: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSafMetadataBatch(items: List<SafDocumentMetadataEntity>)

    @Query("DELETE FROM saf_document_metadata WHERE treeUri = :treeUri")
    suspend fun deleteSafMetadataForTree(treeUri: String)

    @Query("DELETE FROM saf_document_metadata WHERE docUri IN (:docUris)")
    suspend fun deleteSafMetadataByUris(docUris: List<String>)

    @Query("SELECT * FROM saf_document_metadata WHERE LOWER(displayName) = LOWER(:displayName) AND (:sizeBytes <= 0 OR sizeBytes = :sizeBytes OR sizeKnown = 0) ORDER BY lastSeenAt DESC LIMIT 10")
    fun findSafMetadataByNameAndSizeSync(displayName: String, sizeBytes: Long): List<SafDocumentMetadataEntity>

    @Query("DELETE FROM saf_document_metadata WHERE treeUri = :treeUri AND lastSeenAt < :olderThanMillis")
    suspend fun pruneStaleSafMetadataForTree(treeUri: String, olderThanMillis: Long)

    // Activity Logs
    @Query("SELECT * FROM activity_logs ORDER BY createdAt DESC LIMIT 150")
    fun observeRecentLogs(): Flow<List<ActivityLogEntity>>

    @Query("SELECT * FROM activity_logs WHERE forwardedToTelegram = 0 AND retryCount < 30 ORDER BY createdAt ASC LIMIT 50")
    suspend fun getUnforwardedLogs(): List<ActivityLogEntity>

    @Query("UPDATE activity_logs SET retryCount = 0 WHERE forwardedToTelegram = 0")
    suspend fun resetUnforwardedLogRetries()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: ActivityLogEntity): Long

    @Query("UPDATE activity_logs SET forwardedToTelegram = 1 WHERE id IN (:ids)")
    suspend fun markLogsForwarded(ids: List<Long>)

    @Query("UPDATE activity_logs SET retryCount = retryCount + 1 WHERE id IN (:ids)")
    suspend fun incrementLogRetry(ids: List<Long>)

    @Query("DELETE FROM activity_logs")
    suspend fun clearAllLogs()

    @Query("DELETE FROM activity_logs WHERE id NOT IN (SELECT id FROM activity_logs ORDER BY createdAt DESC LIMIT 200) AND (forwardedToTelegram = 1 OR retryCount >= 30)")
    suspend fun pruneOldLogs()

    // System Diagnostics
    @Query("SELECT * FROM system_diagnostics ORDER BY timestampMillis DESC LIMIT 100")
    fun observeRecentDiagnostics(): Flow<List<SystemDiagnosticEntity>>

    @Query("SELECT * FROM system_diagnostics ORDER BY timestampMillis DESC LIMIT 100")
    suspend fun getRecentDiagnosticsSnapshot(): List<SystemDiagnosticEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDiagnostic(diagnostic: SystemDiagnosticEntity): Long

    @Query("DELETE FROM system_diagnostics")
    suspend fun clearAllDiagnostics()

    @Query("DELETE FROM system_diagnostics WHERE id NOT IN (SELECT id FROM system_diagnostics ORDER BY timestampMillis DESC LIMIT 120)")
    suspend fun pruneOldDiagnostics()

    @Query(
        """
        DELETE FROM system_diagnostics
        WHERE eventType IN (
            'FILE_DISCOVERED', 'FILE_SKIPPED', 'FILE_ENQUEUED',
            'SCAN_REQUESTED', 'SCAN_QUEUED', 'SCAN_MERGED', 'SCAN_START', 'SCAN_STARTED', 'SCAN_DURATION',
            'SCAN_COORDINATOR', 'SCAN_DUPLICATE_TRIGGER', 'SAF_SCAN_STARTED',
            'RECONCILIATION_STARTED', 'ACTIVE_WORKERS', 'ACTIVE_COROUTINES',
            'OBSERVER_REGISTERED', 'OBSERVER_EVENT_RECEIVED', 'OBSERVER_UNREGISTERED',
            'SCHEDULER_REGISTERED', 'SCHEDULER_UPDATED', 'SCHEDULER_TRIGGERED', 'SCHEDULER_STARTED', 'SCHEDULER_FINISHED',
            'SCHEDULER_CANCELLED', 'SCHEDULER_DUPLICATE_PREVENTED',
            'SERVICE_REQUESTED', 'SERVICE_CREATED', 'SERVICE_CREATE', 'SERVICE_START_COMMAND',
            'SERVICE_FOREGROUND', 'SERVICE_FOREGROUND_ENTER', 'SERVICE_TRANSFER_STARTED', 'SERVICE_TRANSFER_FINISHED',
            'SERVICE_IDLE', 'SERVICE_STOP_REQUESTED', 'SERVICE_STOPPED', 'SERVICE_DESTROY', 'BACKGROUND_SERVICE_STATE',
            'WORKER_RESTARTED', 'AUTO_UPLOAD_STARTED', 'AUTO_UPLOAD_COMPLETED'
        )
           OR (eventType = 'MEMORY_USAGE' AND status = 'OK')
           OR (eventType = 'PERFORMANCE' AND status = 'OK')
           OR (eventType = 'ANR_RELATED_WARNING' AND status = 'GUARD_PASS')
           OR (eventType = 'PROCESS_EXIT' AND status IN ('EMPTY', 'NOT_SUPPORTED'))
        """
    )
    suspend fun purgeRoutineNoisyDiagnostics()
    // Beta.14: antrean + dedup notifikasi terpilih
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertQueuedNotification(item: QueuedNotificationEntity): Long

    @Query("SELECT * FROM queued_notifications WHERE status = 'QUEUED' AND expiresAt > :nowMillis AND (nextRetryAt IS NULL OR nextRetryAt <= :nowMillis) ORDER BY createdAt ASC LIMIT :limit")
    suspend fun getQueuedNotifications(nowMillis: Long, limit: Int = 20): List<QueuedNotificationEntity>

    @Query("SELECT MIN(nextRetryAt) FROM queued_notifications WHERE status = 'QUEUED' AND nextRetryAt IS NOT NULL")
    suspend fun earliestQueuedNextRetryAt(): Long?

    @Query("SELECT COUNT(*) FROM queued_notifications WHERE status = 'QUEUED'")
    suspend fun countQueuedNotifications(): Int

    @Query("DELETE FROM queued_notifications WHERE id = :id")
    suspend fun deleteQueuedNotification(id: Long)

    @Query("UPDATE queued_notifications SET retryCount = retryCount + 1, lastError = :error, nextRetryAt = :nextRetryAt WHERE id = :id")
    suspend fun incrementQueuedNotificationRetry(id: Long, error: String?, nextRetryAt: Long)

    // Rate-limit 429 bersifat per chat: tunda seluruh antrean tanpa
    // membakar retryCount item mana pun.
    @Query("UPDATE queued_notifications SET nextRetryAt = :nextRetryAt, lastError = :error WHERE status = 'QUEUED' AND (nextRetryAt IS NULL OR nextRetryAt < :nextRetryAt)")
    suspend fun deferAllQueuedNotifications(nextRetryAt: Long, error: String?)

    @Query("UPDATE queued_notifications SET status = 'FAILED', lastError = :error WHERE id = :id")
    suspend fun markQueuedNotificationFailed(id: Long, error: String?)

    @Query("DELETE FROM queued_notifications WHERE expiresAt <= :nowMillis OR status = 'FAILED'")
    suspend fun purgeExpiredQueuedNotifications(nowMillis: Long)

    @Query("DELETE FROM queued_notifications")
    suspend fun clearQueuedNotifications()

    @Query("SELECT * FROM notification_dedup WHERE fingerprint = :fingerprint AND expiresAt > :nowMillis LIMIT 1")
    suspend fun findValidNotificationDedup(fingerprint: String, nowMillis: Long): NotificationDedupEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotificationDedup(item: NotificationDedupEntity)

    @Query("DELETE FROM notification_dedup WHERE expiresAt <= :nowMillis")
    suspend fun purgeExpiredNotificationDedup(nowMillis: Long)

    @Query("DELETE FROM notification_dedup")
    suspend fun clearNotificationDedup()

    // v1.5.0-beta.1: Love + folder custom Koleksi (pengelompokan di app saja)
    @Query("SELECT * FROM collection_folders ORDER BY name COLLATE NOCASE ASC, id ASC")
    fun observeCollectionFolders(): Flow<List<CollectionFolderEntity>>

    @Query("SELECT * FROM collection_folder_items ORDER BY addedAt ASC")
    fun observeCollectionFolderItems(): Flow<List<CollectionFolderItemEntity>>

    @Query("SELECT * FROM collection_favorites ORDER BY addedAt DESC")
    fun observeCollectionFavorites(): Flow<List<CollectionFavoriteEntity>>

    @Insert
    suspend fun insertCollectionFolder(folder: CollectionFolderEntity): Long

    @Query("UPDATE collection_folders SET name = :name, updatedAt = :updatedAt WHERE id = :id")
    suspend fun renameCollectionFolder(id: Long, name: String, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM collection_folders WHERE id = :id")
    suspend fun deleteCollectionFolderRow(id: Long)

    @Query("DELETE FROM collection_folder_items WHERE folderId = :folderId")
    suspend fun deleteCollectionFolderItems(folderId: Long)

    /** Menghapus folder saja; file asli dan backup tidak disentuh. */
    @Transaction
    suspend fun deleteCollectionFolder(folderId: Long) {
        deleteCollectionFolderItems(folderId)
        deleteCollectionFolderRow(folderId)
    }

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCollectionFolderItems(items: List<CollectionFolderItemEntity>)

    @Query("DELETE FROM collection_folder_items WHERE folderId = :folderId AND itemKey = :itemKey")
    suspend fun deleteCollectionFolderItem(folderId: Long, itemKey: String)

    @Query("SELECT EXISTS(SELECT 1 FROM collection_favorites WHERE itemKey = :itemKey)")
    suspend fun isCollectionFavorite(itemKey: String): Boolean

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCollectionFavorite(favorite: CollectionFavoriteEntity)

    @Query("DELETE FROM collection_favorites WHERE itemKey = :itemKey")
    suspend fun deleteCollectionFavorite(itemKey: String)

    // v1.9.5-beta.1: file tersembunyi dari Koleksi (Pengaturan saja)
    @Query("SELECT * FROM collection_hidden_items ORDER BY hiddenAt DESC")
    fun observeCollectionHiddenItems(): Flow<List<CollectionHiddenItemEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM collection_hidden_items WHERE itemKey = :itemKey)")
    suspend fun isCollectionHidden(itemKey: String): Boolean

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCollectionHiddenItem(hidden: CollectionHiddenItemEntity)

    @Query("DELETE FROM collection_hidden_items WHERE itemKey = :itemKey")
    suspend fun deleteCollectionHiddenItem(itemKey: String)

    // Hapus massal kunci tersembunyi (Urungkan sembunyi massal).
    // Pemanggil wajib memecah daftar menjadi potongan <= 900 kunci agar
    // tidak melewati batas variabel SQLite perangkat lama.
    @Query("DELETE FROM collection_hidden_items WHERE itemKey IN (:itemKeys)")
    suspend fun deleteCollectionHiddenItems(itemKeys: List<String>)

    @Query("SELECT * FROM collection_hidden_items ORDER BY hiddenAt DESC")
    suspend fun getAllCollectionHiddenItems(): List<CollectionHiddenItemEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCollectionHiddenItems(hidden: List<CollectionHiddenItemEntity>)

    /**
     * Sisipkan kunci tersembunyi massal dalam satu transaksi, dipecah
     * 400 baris per INSERT (2 variabel per baris = 800, di bawah batas
     * 999 variabel SQLite lama). Gagal di tengah = tidak ada yang
     * setengah tersembunyi.
     */
    @Transaction
    suspend fun insertCollectionHiddenItemsChunked(
        hidden: List<CollectionHiddenItemEntity>
    ) {
        hidden.chunked(400).forEach { chunk ->
            insertCollectionHiddenItems(chunk)
        }
    }

    /**
     * Hapus kunci tersembunyi massal (Urungkan) dalam satu transaksi,
     * dipecah 900 kunci per DELETE IN (...) agar di bawah batas
     * variabel SQLite lama.
     */
    @Transaction
    suspend fun deleteCollectionHiddenItemsChunked(itemKeys: List<String>) {
        itemKeys.chunked(900).forEach { chunk ->
            deleteCollectionHiddenItems(chunk)
        }
    }

    @Query("DELETE FROM collection_hidden_items")
    suspend fun deleteAllCollectionHiddenItems()

    // Indeks lengkap schema v2: ekspor/impor folder, Love, tombstone, SAF.
    @Query("SELECT * FROM collection_folders ORDER BY name COLLATE NOCASE ASC, id ASC")
    suspend fun getAllCollectionFolders(): List<CollectionFolderEntity>

    @Query("SELECT * FROM collection_folder_items ORDER BY addedAt ASC")
    suspend fun getAllCollectionFolderItems(): List<CollectionFolderItemEntity>

    @Query("SELECT * FROM collection_favorites ORDER BY addedAt DESC")
    suspend fun getAllCollectionFavorites(): List<CollectionFavoriteEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCollectionFavorites(favorites: List<CollectionFavoriteEntity>)

    @Query("DELETE FROM collection_folder_items")
    suspend fun deleteAllCollectionFolderItems()

    @Query("DELETE FROM collection_folders")
    suspend fun deleteAllCollectionFolders()

    @Query("DELETE FROM collection_favorites")
    suspend fun deleteAllCollectionFavorites()

    @Query("DELETE FROM collection_folder_items WHERE itemKey = :itemKey")
    suspend fun deleteCollectionFolderItemsByItemKey(itemKey: String)

    @Query("SELECT * FROM deleted_tombstones ORDER BY deletedAt DESC")
    suspend fun getAllDeletedTombstones(): List<DeletedTombstoneEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDeletedTombstones(tombstones: List<DeletedTombstoneEntity>)

    @Query("DELETE FROM deleted_tombstones")
    suspend fun deleteAllDeletedTombstones()

    @Query("SELECT * FROM deleted_tombstones WHERE tombstoneKey = :key LIMIT 1")
    suspend fun getDeletedTombstone(key: String): DeletedTombstoneEntity?

    @Query("DELETE FROM deleted_tombstones WHERE tombstoneKey = :key")
    suspend fun deleteDeletedTombstone(key: String)

    @Query("SELECT * FROM deleted_tombstones ORDER BY deletedAt DESC")
    fun observeDeletedTombstones(): Flow<List<DeletedTombstoneEntity>>

    /** Hidupkan file lama: item+bagian masuk lagi, arsipnya dibuang, atomik. */
    @Transaction
    suspend fun reviveDeletedTombstone(
        tombstoneKey: String,
        item: BackupItemEntity,
        parts: List<BackupPartEntity>
    ) {
        deletePartsForItem(item.id)
        upsertItem(item)
        if (parts.isNotEmpty()) insertPartsBatch(parts)
        deleteDeletedTombstone(tombstoneKey)
    }

    @Query("SELECT * FROM monitored_folders ORDER BY addedAt DESC")
    suspend fun getAllMonitoredFolders(): List<MonitoredFolderEntity>

    /**
     * Seluruh perubahan DB satu impor indeks (katalog, tombstone, folder,
     * Love) dalam satu transaksi Room: gagal di tengah = tidak ada yang
     * setengah berubah. Folder/Love hanya diganti total bila bloknya ada
     * di JSON (replaceFolders/replaceFavorites); blok absen = tidak
     * disentuh. Tombstone selalu digabung (union), tidak pernah dihapus
     * oleh impor. Mengembalikan (folderTerimpor, loveTerimpor).
     */
    @Transaction
    suspend fun applyCatalogImportTransaction(
        removeItemIds: List<String>,
        items: List<BackupItemEntity>,
        parts: List<BackupPartEntity>,
        tombstones: List<DeletedTombstoneEntity>,
        replaceFolders: Boolean,
        folders: List<Pair<CollectionFolderEntity, List<String>>>,
        replaceFavorites: Boolean,
        favorites: List<CollectionFavoriteEntity>,
        removeFavoriteAndMembershipKeys: List<String>,
        replaceHiddenItems: Boolean = false,
        hiddenItems: List<CollectionHiddenItemEntity> = emptyList()
    ): Pair<Int, Int> {
        removeItemIds.chunked(200).forEach { chunk ->
            deletePartsForItemIds(chunk)
            deleteItemsByIds(chunk)
        }
        if (items.isNotEmpty()) {
            // Bagian lama item yang ditulis ulang dibuang dulu agar tidak
            // ada sisa part dari katalog sebelumnya.
            items.map { it.id }.chunked(200).forEach { chunk ->
                deletePartsForItemIds(chunk)
            }
            items.chunked(250).forEach { chunk -> upsertItemsBatch(chunk) }
            parts.chunked(500).forEach { chunk -> insertPartsBatch(chunk) }
        }
        if (tombstones.isNotEmpty()) upsertDeletedTombstones(tombstones)
        for (key in removeFavoriteAndMembershipKeys) {
            deleteCollectionFavorite(key)
            deleteCollectionFolderItemsByItemKey(key)
            // Item yang dibuang tombstone tidak meninggalkan baris
            // tersembunyi yatim.
            deleteCollectionHiddenItem(key)
        }
        var foldersImported = 0
        if (replaceFolders) {
            deleteAllCollectionFolderItems()
            deleteAllCollectionFolders()
        }
        if (folders.isNotEmpty()) {
            val existingByName = getAllCollectionFolders()
                .associateBy { it.name.trim().lowercase() }
                .toMutableMap()
            for ((folder, itemKeys) in folders) {
                val nameKey = folder.name.trim().lowercase()
                val folderId = existingByName[nameKey]?.id
                    ?: insertCollectionFolder(folder).also { newId ->
                        existingByName[nameKey] = folder.copy(id = newId)
                    }
                val memberships = itemKeys
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                    .distinct()
                    .map { CollectionFolderItemEntity(folderId = folderId, itemKey = it) }
                if (memberships.isNotEmpty()) insertCollectionFolderItems(memberships)
                foldersImported++
            }
        }
        if (replaceFavorites) deleteAllCollectionFavorites()
        if (favorites.isNotEmpty()) insertCollectionFavorites(favorites)
        // Gabung = union (INSERT IGNORE), Pulihkan Persis = ganti total
        // hanya bila blok hiddenItems ada di JSON.
        if (replaceHiddenItems) deleteAllCollectionHiddenItems()
        if (hiddenItems.isNotEmpty()) insertCollectionHiddenItems(hiddenItems)
        return foldersImported to favorites.size
    }

}

@Database(
    entities = [
        BackupItemEntity::class,
        BackupPartEntity::class,
        MonitoredFolderEntity::class,
        SafDocumentMetadataEntity::class,
        ActivityLogEntity::class,
        SystemDiagnosticEntity::class,
        QueuedNotificationEntity::class,
        NotificationDedupEntity::class,
        CollectionFolderEntity::class,
        CollectionFolderItemEntity::class,
        CollectionFavoriteEntity::class,
        CollectionHiddenItemEntity::class,
        DeletedTombstoneEntity::class
    ],
    version = 9,
    exportSchema = false
)
abstract class BackupDatabase : RoomDatabase() {
    abstract fun backupDao(): BackupDao

    companion object {
        @Volatile
        private var INSTANCE: BackupDatabase? = null

        val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS system_diagnostics (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        eventType TEXT NOT NULL,
                        componentName TEXT NOT NULL,
                        status TEXT NOT NULL,
                        details TEXT NOT NULL,
                        exceptionClass TEXT,
                        timestampMillis INTEGER NOT NULL
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS index_system_diagnostics_eventType ON system_diagnostics(eventType)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_system_diagnostics_timestampMillis ON system_diagnostics(timestampMillis)")
            }
        }

        val MIGRATION_2_3 = object : androidx.room.migration.Migration(2, 3) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE monitored_folders ADD COLUMN initialScanCompleted INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE monitored_folders ADD COLUMN lastCompleteScanAt INTEGER")
                db.execSQL("ALTER TABLE monitored_folders ADD COLUMN resumeCursorDocId TEXT")
                db.execSQL("ALTER TABLE monitored_folders ADD COLUMN lastKnownFileCount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE monitored_folders ADD COLUMN lastPermissionError TEXT")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS saf_document_metadata (
                        docUri TEXT NOT NULL PRIMARY KEY,
                        treeUri TEXT NOT NULL,
                        documentId TEXT NOT NULL,
                        parentDocumentId TEXT NOT NULL,
                        displayName TEXT NOT NULL,
                        mimeType TEXT NOT NULL,
                        sizeBytes INTEGER NOT NULL,
                        sizeKnown INTEGER NOT NULL,
                        providerLastModified INTEGER NOT NULL,
                        lastModifiedKnown INTEGER NOT NULL,
                        firstObservedAt INTEGER NOT NULL,
                        lastSeenAt INTEGER NOT NULL,
                        contentFingerprint TEXT NOT NULL
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS index_saf_document_metadata_treeUri ON saf_document_metadata(treeUri)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_saf_document_metadata_documentId ON saf_document_metadata(documentId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_saf_document_metadata_treeUri_lastSeenAt ON saf_document_metadata(treeUri, lastSeenAt)")
            }
        }

        /**
         * Indeks performa yang dibuat runtime di [runtimeIndexCallback.onOpen],
         * bukan bagian skema entitas Room. Indeks ini harus dibuang di awal
         * migrasi 3->4: Room memvalidasi TableInfo (termasuk indeks) tepat
         * setelah migrate() selesai, dan indeks ekstra pada tabel entitas
         * membuat validasi gagal pada setiap percobaan membuka database.
         * Setelah validasi lolos, onOpen membuatnya lagi dan memasang marker.
         */
        internal val RUNTIME_INDEX_NAMES = listOf(
            "index_backup_items_sourceUri",
            "index_backup_items_createdAt",
            "index_backup_items_name_size",
            "index_backup_items_status_updatedAt",
            "index_backup_items_status_createdAt",
            "index_activity_logs_forwarded"
        )

        private val RUNTIME_INDEX_SQL = listOf(
            "CREATE INDEX IF NOT EXISTS index_backup_items_sourceUri ON backup_items(sourceUri)",
            "CREATE INDEX IF NOT EXISTS index_backup_items_createdAt ON backup_items(createdAt DESC)",
            "CREATE INDEX IF NOT EXISTS index_backup_items_name_size ON backup_items(displayName, sizeBytes)",
            "CREATE INDEX IF NOT EXISTS index_backup_items_status_updatedAt ON backup_items(status, updatedAt DESC)",
            "CREATE INDEX IF NOT EXISTS index_backup_items_status_createdAt ON backup_items(status, createdAt DESC)",
            "CREATE INDEX IF NOT EXISTS index_activity_logs_forwarded ON activity_logs(forwardedToTelegram, createdAt)"
        )

        val MIGRATION_3_4 = object : androidx.room.migration.Migration(3, 4) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                // Beta.16 akar ANR upgrade: buang enam indeks runtime yang
                // tidak dikenal skema entitas SEBELUM Room memvalidasi hasil
                // migrasi. Marker direset agar onOpen membuat ulang indeks
                // setelah validasi, bukan mengira pekerjaan sudah selesai.
                RUNTIME_INDEX_NAMES.forEach { indexName ->
                    db.execSQL("DROP INDEX IF EXISTS $indexName")
                }
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS runtime_index_marker " +
                        "(id INTEGER PRIMARY KEY, done INTEGER NOT NULL)"
                )
                db.execSQL(
                    "INSERT OR REPLACE INTO runtime_index_marker (id, done) VALUES (1, 0)"
                )
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS queued_notifications (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        fingerprint TEXT NOT NULL,
                        packageName TEXT NOT NULL,
                        appLabel TEXT NOT NULL,
                        payload TEXT NOT NULL,
                        status TEXT NOT NULL,
                        retryCount INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL,
                        expiresAt INTEGER NOT NULL,
                        lastError TEXT
                    )
                """.trimIndent())
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_queued_notifications_fingerprint ON queued_notifications(fingerprint)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_queued_notifications_status_createdAt ON queued_notifications(status, createdAt)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_queued_notifications_expiresAt ON queued_notifications(expiresAt)")
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS notification_dedup (
                        fingerprint TEXT NOT NULL PRIMARY KEY,
                        createdAt INTEGER NOT NULL,
                        expiresAt INTEGER NOT NULL
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS index_notification_dedup_expiresAt ON notification_dedup(expiresAt)")
            }
        }

        /**
         * v1.4.1-beta.1: kolom nextRetryAt untuk backoff per item dan
         * retry_after 429 pada antrean notifikasi. Sama seperti migrasi
         * 3->4, enam indeks runtime yang tidak dikenal skema entitas harus
         * dibuang SEBELUM Room memvalidasi hasil migrasi, dan marker
         * direset agar onOpen membuatnya ulang setelah validasi lolos.
         * Tanpa ini upgrade dari v1.4.0 gagal validasi TableInfo dan
         * database tidak bisa dibuka (pelajaran beta.14-16).
         */
        val MIGRATION_4_5 = object : androidx.room.migration.Migration(4, 5) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                RUNTIME_INDEX_NAMES.forEach { indexName ->
                    db.execSQL("DROP INDEX IF EXISTS $indexName")
                }
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS runtime_index_marker " +
                        "(id INTEGER PRIMARY KEY, done INTEGER NOT NULL)"
                )
                db.execSQL(
                    "INSERT OR REPLACE INTO runtime_index_marker (id, done) VALUES (1, 0)"
                )
                db.execSQL(
                    "ALTER TABLE queued_notifications ADD COLUMN nextRetryAt INTEGER"
                )
            }
        }

        /**
         * v1.5.0-beta.1: tabel Love + folder custom Koleksi. Sama seperti
         * migrasi 3->4 dan 4->5, enam indeks runtime yang tidak dikenal
         * skema entitas dibuang SEBELUM Room memvalidasi hasil migrasi dan
         * marker direset agar onOpen membuatnya ulang setelah validasi.
         * SQL di bawah harus persis sama dengan skema yang dihasilkan Room
         * dari entitas di CollectionGroups.kt.
         */
        val MIGRATION_5_6 = object : androidx.room.migration.Migration(5, 6) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                RUNTIME_INDEX_NAMES.forEach { indexName ->
                    db.execSQL("DROP INDEX IF EXISTS $indexName")
                }
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS runtime_index_marker " +
                        "(id INTEGER PRIMARY KEY, done INTEGER NOT NULL)"
                )
                db.execSQL(
                    "INSERT OR REPLACE INTO runtime_index_marker (id, done) VALUES (1, 0)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `collection_folders` " +
                        "(`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`name` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, " +
                        "`updatedAt` INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `collection_folder_items` " +
                        "(`folderId` INTEGER NOT NULL, `itemKey` TEXT NOT NULL, " +
                        "`addedAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`folderId`, `itemKey`))"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_collection_folder_items_itemKey` " +
                        "ON `collection_folder_items` (`itemKey`)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `collection_favorites` " +
                        "(`itemKey` TEXT NOT NULL, `addedAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`itemKey`))"
                )
            }
        }


        /**
         * Indeks lengkap schema v2: tabel arsip penghapusan permanen
         * (tombstone). Sama seperti migrasi sebelumnya, enam indeks runtime
         * dibuang SEBELUM Room memvalidasi hasil migrasi dan marker direset
         * agar onOpen membuatnya ulang setelah validasi lolos.
         */
        val MIGRATION_6_7 = object : androidx.room.migration.Migration(6, 7) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                RUNTIME_INDEX_NAMES.forEach { indexName ->
                    db.execSQL("DROP INDEX IF EXISTS $indexName")
                }
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS runtime_index_marker " +
                        "(id INTEGER PRIMARY KEY, done INTEGER NOT NULL)"
                )
                db.execSQL(
                    "INSERT OR REPLACE INTO runtime_index_marker (id, done) VALUES (1, 0)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `deleted_tombstones` " +
                        "(`tombstoneKey` TEXT NOT NULL, `sha256` TEXT NOT NULL, " +
                        "`sizeBytes` INTEGER NOT NULL, `displayName` TEXT NOT NULL, " +
                        "`deletedAt` INTEGER NOT NULL, PRIMARY KEY(`tombstoneKey`))"
                )
            }
        }

        /**
         * Hidupkan File Lama: arsip tombstone menyimpan metadata item +
         * bagian Telegram (partsJson) agar file terhapus permanen bisa
         * dimasukkan lagi ke katalog selama file_id masih terjangkau.
         */
        val MIGRATION_7_8 = object : androidx.room.migration.Migration(7, 8) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                RUNTIME_INDEX_NAMES.forEach { indexName ->
                    db.execSQL("DROP INDEX IF EXISTS $indexName")
                }
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS runtime_index_marker " +
                        "(id INTEGER PRIMARY KEY, done INTEGER NOT NULL)"
                )
                db.execSQL(
                    "INSERT OR REPLACE INTO runtime_index_marker (id, done) VALUES (1, 0)"
                )
                val columns = listOf(
                    "itemId TEXT NOT NULL DEFAULT ''",
                    "sourceUri TEXT NOT NULL DEFAULT ''",
                    "mimeType TEXT NOT NULL DEFAULT ''",
                    "category TEXT NOT NULL DEFAULT ''",
                    "totalParts INTEGER NOT NULL DEFAULT 0",
                    "botId INTEGER NOT NULL DEFAULT 0",
                    "targetChatId INTEGER NOT NULL DEFAULT 0",
                    "createdAt INTEGER NOT NULL DEFAULT 0",
                    "backedUpAt INTEGER NOT NULL DEFAULT 0",
                    "partsJson TEXT NOT NULL DEFAULT ''"
                )
                for (column in columns) {
                    db.execSQL("ALTER TABLE deleted_tombstones ADD COLUMN $column")
                }
            }
        }

        /**
         * v1.9.5-beta.1: tabel file tersembunyi Koleksi. Sama seperti
         * migrasi sebelumnya, enam indeks runtime yang tidak dikenal
         * skema entitas dibuang SEBELUM Room memvalidasi hasil migrasi
         * dan marker direset agar onOpen membuatnya ulang setelah
         * validasi lolos. SQL harus persis skema entitas
         * CollectionHiddenItemEntity di CollectionGroups.kt.
         */
        val MIGRATION_8_9 = object : androidx.room.migration.Migration(8, 9) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                RUNTIME_INDEX_NAMES.forEach { indexName ->
                    db.execSQL("DROP INDEX IF EXISTS $indexName")
                }
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS runtime_index_marker " +
                        "(id INTEGER PRIMARY KEY, done INTEGER NOT NULL)"
                )
                db.execSQL(
                    "INSERT OR REPLACE INTO runtime_index_marker (id, done) VALUES (1, 0)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `collection_hidden_items` " +
                        "(`itemKey` TEXT NOT NULL, `hiddenAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`itemKey`))"
                )
            }
        }

        /**
         * Membuat indeks runtime setelah Room selesai memvalidasi skema.
         * Marker persisten membuat enam CREATE INDEX hanya berjalan sekali,
         * bukan di setiap open. Migrasi 3->4 mereset marker karena indeks
         * sengaja dibuang sebelum validasi dan harus dibuat ulang di sini.
         */
        internal val runtimeIndexCallback = object : RoomDatabase.Callback() {
            override fun onOpen(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                super.onOpen(db)
                runCatching {
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS runtime_index_marker " +
                            "(id INTEGER PRIMARY KEY, done INTEGER NOT NULL)"
                    )
                    val alreadyDone = db.query(
                        "SELECT done FROM runtime_index_marker WHERE id = 1"
                    ).use { cursor ->
                        cursor.moveToFirst() && cursor.getInt(0) == 1
                    }
                    if (!alreadyDone) {
                        RUNTIME_INDEX_SQL.forEach { sql -> db.execSQL(sql) }
                        db.execSQL(
                            "INSERT OR REPLACE INTO runtime_index_marker (id, done) VALUES (1, 1)"
                        )
                    }
                }
            }
        }

        fun getInstance(context: Context): BackupDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    BackupDatabase::class.java,
                    "telegram_auto_backup.db"
                )
                    .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9)
                    .addCallback(runtimeIndexCallback)
                    .fallbackToDestructiveMigrationOnDowngrade(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
