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

/** Tanda Love (favorit) untuk satu file. */
@Immutable
@Entity(tableName = "collection_favorites")
data class CollectionFavoriteEntity(
    @PrimaryKey val itemKey: String,
    val addedAt: Long = System.currentTimeMillis()
)
