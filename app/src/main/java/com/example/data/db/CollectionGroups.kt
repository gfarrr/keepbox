package com.example.data.db

import androidx.compose.runtime.Immutable
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * v1.5.0-beta.1: Love + folder custom (album/playlist) di Koleksi.
 *
 * Folder hanya pengelompokan di dalam aplikasi: file asli di perangkat dan
 * backup di Telegram tidak dipindah, diubah, atau dihapus. Satu file boleh
 * masuk ke banyak folder sekaligus.
 *
 * Identitas file memakai [collectionItemKey], bukan `backup_items.id`:
 * file perangkat yang belum ter-backup tampil sebagai item sintetis
 * (`device_...`) dan id-nya berubah menjadi id database setelah ter-backup,
 * sedangkan SHA-256 masih kosong sebelum backup pertama. Nama + ukuran
 * adalah kunci yang sama yang dipakai penggabungan Koleksi untuk
 * deduplikasi, sehingga tanda Love dan keanggotaan folder tetap melekat
 * sebelum maupun sesudah file ter-backup (termasuk salinan Hanya Cloud).
 * Konsekuensi yang diterima: mengganti nama file di perangkat membuat
 * tanda lama tidak lagi cocok, sama seperti deduplikasi Koleksi saat ini.
 */
fun collectionItemKey(item: BackupItemEntity): String {
    val name = item.displayName.trim().lowercase()
    if (name.isNotBlank() && item.sizeBytes > 0L) {
        return "name:$name:${item.sizeBytes}"
    }
    val uri = item.sourceUri.trim()
    if (uri.isNotBlank() && !uri.startsWith("deleted_local://")) {
        return "uri:$uri"
    }
    return "id:${item.id}"
}

/** Folder custom buatan pengguna, misalnya "Liburan" atau "Hipdut Favorit". */
@Immutable
@Entity(tableName = "collection_folders")
data class CollectionFolderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

/** Keanggotaan satu file di satu folder; satu file boleh di banyak folder. */
@Immutable
@Entity(
    tableName = "collection_folder_items",
    primaryKeys = ["folderId", "itemKey"],
    indices = [Index(value = ["itemKey"])]
)
data class CollectionFolderItemEntity(
    val folderId: Long,
    val itemKey: String,
    val addedAt: Long = System.currentTimeMillis()
)

/**
 * v1.9.5-beta.1: file tersembunyi dari Koleksi. Hanya penyembunyian di
 * dalam aplikasi (bukan enkripsi): file tetap terlihat di galeri
 * perangkat dan di chat tujuan backup, dan auto-backup tetap berjalan.
 * Aksesnya lewat Pengaturan -> File Tersembunyi. Identitas memakai
 * [collectionItemKey] yang sama dengan Love/folder.
 */
@Immutable
@Entity(tableName = "collection_hidden_items")
data class CollectionHiddenItemEntity(
    @PrimaryKey val itemKey: String,
    val hiddenAt: Long = System.currentTimeMillis()
)

/** Tanda Love (favorit) untuk satu file. */
@Immutable
@Entity(tableName = "collection_favorites")
data class CollectionFavoriteEntity(
    @PrimaryKey val itemKey: String,
    val addedAt: Long = System.currentTimeMillis()
)

/**
 * Arsip file yang dihapus permanen (tombstone) untuk indeks JSON schema v2.
 * Dicatat setiap penghapusan permanen dari Koleksi agar JSON lama yang
 * masih memuat file tersebut tidak menghidupkannya lagi saat diimpor di
 * perangkat lain. Kunci utama sha256+ukuran; nama+ukuran cadangan bila
 * hash tidak diketahui.
 */
@Immutable
@Entity(tableName = "deleted_tombstones")
data class DeletedTombstoneEntity(
    @PrimaryKey val tombstoneKey: String,
    val sha256: String = "",
    val sizeBytes: Long = 0L,
    val displayName: String = "",
    val deletedAt: Long = System.currentTimeMillis(),
    // Data hidupkan-kembali (Hidupkan File Lama): metadata item + bagian
    // Telegram disimpan agar file bisa dimasukkan lagi ke katalog dan
    // diunduh selama file_id masih terjangkau di server Telegram.
    val itemId: String = "",
    val sourceUri: String = "",
    val mimeType: String = "",
    val category: String = "",
    val totalParts: Int = 0,
    val botId: Long = 0L,
    val targetChatId: Long = 0L,
    val createdAt: Long = 0L,
    val backedUpAt: Long = 0L,
    /** JSONArray bagian: partIndex, ukuran, sha, file_id, messageId, bot/chat. */
    val partsJson: String = ""
) {
    val canRevive: Boolean get() = partsJson.isNotBlank() && partsJson != "[]"
}

fun tombstoneKeyFor(sha256: String, sizeBytes: Long, displayName: String): String {
    val sha = sha256.trim().lowercase()
    if (sha.isNotBlank() && sizeBytes > 0L) return "sha:$sha:$sizeBytes"
    val name = displayName.trim().lowercase()
    if (name.isNotBlank() && sizeBytes > 0L) return "name:$name:$sizeBytes"
    return ""
}

fun BackupItemEntity.toDeletedTombstone(
    parts: List<BackupPartEntity> = emptyList(),
    deletedAt: Long = System.currentTimeMillis()
): DeletedTombstoneEntity? {
    val key = tombstoneKeyFor(sha256, sizeBytes, displayName)
    if (key.isBlank()) return null
    return DeletedTombstoneEntity(
        tombstoneKey = key,
        sha256 = sha256.trim().lowercase(),
        sizeBytes = sizeBytes,
        displayName = displayName,
        deletedAt = deletedAt,
        itemId = id,
        sourceUri = sourceUri,
        mimeType = mimeType,
        category = category,
        totalParts = if (parts.isNotEmpty()) parts.size else totalParts,
        botId = botId,
        targetChatId = targetChatId,
        createdAt = createdAt,
        backedUpAt = backedUpAt ?: 0L,
        partsJson = encodeTombstoneParts(parts)
    )
}

/** Bagian Telegram -> JSON ringkas untuk arsip tombstone / ekspor indeks. */
fun encodeTombstoneParts(parts: List<BackupPartEntity>): String {
    val usable = parts.filter { it.telegramFileId.isNotBlank() }
        .sortedBy { it.partIndex }
    if (usable.isEmpty()) return ""
    val array = org.json.JSONArray()
    for (part in usable) {
        array.put(
            org.json.JSONObject().apply {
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
    return array.toString()
}

/** JSON bagian tombstone -> entitas bagian untuk item [itemId] hasil hidupkan. */
fun decodeTombstoneParts(partsJson: String, itemId: String): List<BackupPartEntity> {
    if (partsJson.isBlank()) return emptyList()
    val array = runCatching { org.json.JSONArray(partsJson) }.getOrNull()
        ?: return emptyList()
    val out = ArrayList<BackupPartEntity>()
    for (i in 0 until array.length()) {
        val obj = array.optJSONObject(i) ?: continue
        val fileId = obj.optString("telegramFileId", "")
        if (fileId.isBlank()) continue
        out.add(
            BackupPartEntity(
                itemId = itemId,
                partIndex = obj.optInt("partIndex", i + 1),
                totalParts = obj.optInt("totalParts", array.length()),
                partSizeBytes = obj.optLong("partSizeBytes", 0L),
                partSha256 = obj.optString("partSha256", ""),
                telegramFileId = fileId,
                telegramFileUniqueId = obj.optString("telegramFileUniqueId", ""),
                telegramMessageId = obj.optLong("telegramMessageId", 0L),
                botId = obj.optLong("botId", 0L),
                chatId = obj.optLong("chatId", 0L),
                uploadedAt = obj.optLong("uploadedAt", 0L)
            )
        )
    }
    return out.sortedBy { it.partIndex }
}
