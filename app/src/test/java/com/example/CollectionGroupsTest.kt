package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.db.BackupCategory
import com.example.data.db.BackupDatabase
import com.example.data.db.BackupItemEntity
import com.example.data.db.CollectionFavoriteEntity
import com.example.data.db.CollectionFolderEntity
import com.example.data.db.CollectionFolderItemEntity
import com.example.data.db.CollectionHiddenItemEntity
import com.example.data.db.JobStatus
import com.example.data.db.collectionItemKey
import com.example.ui.CollectionTab
import com.example.ui.MainBackupViewModel
import com.example.ui.SortOption
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * v1.5.0-beta.1: Love + folder custom Koleksi.
 * Yang dijaga: kunci file stabil sebelum/sesudah backup, tab Love dan
 * folder terbuka hanya menampilkan isinya (antrean musik mengikuti daftar
 * yang tampil), satu file boleh di banyak folder, hapus folder tidak
 * menghapus file, dan migrasi 5->6 aman dari indeks runtime.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CollectionGroupsTest {

    private fun item(
        id: String,
        name: String,
        size: Long,
        category: BackupCategory,
        status: JobStatus = JobStatus.COMPLETED,
        sha256: String = "sha_$id",
        sourceUri: String = "content://media/external/file/$id"
    ) = BackupItemEntity(
        id = id,
        sourceUri = sourceUri,
        displayName = name,
        mimeType = when (category) {
            BackupCategory.PHOTO -> "image/jpeg"
            BackupCategory.VIDEO -> "video/mp4"
            BackupCategory.MUSIC -> "audio/mpeg"
            BackupCategory.FILE -> "application/octet-stream"
        },
        category = category.name,
        sizeBytes = size,
        sha256 = sha256,
        status = status.name,
        totalParts = 1,
        uploadedParts = 1,
        uploadedBytes = size,
        botId = 1L,
        targetChatId = 2L,
        createdAt = 1_700_000_000_000L,
        updatedAt = 1_700_000_000_000L,
        backedUpAt = 1_700_000_000_000L
    )

    @Test
    fun `kunci file sama untuk item sintetis perangkat dan item database`() {
        val synthetic = item(
            id = "device_abc_12345",
            name = "Badut.flac",
            size = 18_110_000L,
            category = BackupCategory.MUSIC,
            status = JobStatus.NOT_BACKED_UP,
            sha256 = ""
        )
        val backedUp = synthetic.copy(
            id = "db_row_99",
            status = JobStatus.COMPLETED.name,
            sha256 = "deadbeef"
        )
        val cloudOnly = backedUp.copy(sourceUri = "deleted_local://Badut.flac")

        assertEquals(collectionItemKey(synthetic), collectionItemKey(backedUp))
        assertEquals(collectionItemKey(synthetic), collectionItemKey(cloudOnly))
    }

    @Test
    fun `tab love dan folder terbuka hanya menampilkan isinya`() {
        val photo = item("p1", "liburan.jpg", 100_000L, BackupCategory.PHOTO)
        val songInFolder = item("m1", "badut.flac", 200_000L, BackupCategory.MUSIC)
        val songOutside = item("m2", "alone.mp3", 300_000L, BackupCategory.MUSIC)
        val video = item("v1", "jalan.mp4", 400_000L, BackupCategory.VIDEO)
        val all = listOf(photo, songInFolder, songOutside, video)

        val love = MainBackupViewModel.mergeFilterAndSortCollectionItems(
            dbItems = all,
            deviceCandidates = emptyList(),
            tab = CollectionTab.LOVE,
            query = "",
            sort = SortOption.NEWEST,
            favoriteItemKeys = setOf(collectionItemKey(photo), collectionItemKey(songOutside))
        )
        assertEquals(setOf("p1", "m2"), love.map { it.id }.toSet())

        // Folder belum dibuka: tidak ada item (layar menampilkan daftar folder).
        val folderList = MainBackupViewModel.mergeFilterAndSortCollectionItems(
            dbItems = all,
            deviceCandidates = emptyList(),
            tab = CollectionTab.FOLDER,
            query = "",
            sort = SortOption.NEWEST,
            openFolderItemKeys = null
        )
        assertTrue(folderList.isEmpty())

        // Folder terbuka: hanya isi folder; antrean musik dari daftar ini
        // berarti hanya lagu di folder itu.
        val folderContents = MainBackupViewModel.mergeFilterAndSortCollectionItems(
            dbItems = all,
            deviceCandidates = emptyList(),
            tab = CollectionTab.FOLDER,
            query = "",
            sort = SortOption.NEWEST,
            openFolderItemKeys = setOf(
                collectionItemKey(songInFolder),
                collectionItemKey(video)
            )
        )
        assertEquals(setOf("m1", "v1"), folderContents.map { it.id }.toSet())
        assertEquals(
            listOf("m1"),
            folderContents.filter { it.category == BackupCategory.MUSIC.name }.map { it.id }
        )
    }

    @Test
    fun `satu file boleh di banyak folder dan hapus folder tidak menghapus file`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, BackupDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.backupDao()
            val song = item("m1", "badut.flac", 200_000L, BackupCategory.MUSIC)
            dao.upsertItem(song)
            val key = collectionItemKey(song)

            val playlistId = dao.insertCollectionFolder(CollectionFolderEntity(name = "Hipdut"))
            val favoritesId = dao.insertCollectionFolder(CollectionFolderEntity(name = "Favorit"))
            dao.insertCollectionFolderItems(
                listOf(
                    CollectionFolderItemEntity(folderId = playlistId, itemKey = key),
                    CollectionFolderItemEntity(folderId = favoritesId, itemKey = key),
                    // Duplikat di folder yang sama diabaikan, bukan error.
                    CollectionFolderItemEntity(folderId = playlistId, itemKey = key)
                )
            )
            dao.insertCollectionFavorite(CollectionFavoriteEntity(itemKey = key))

            assertEquals(2, dao.observeCollectionFolders().first().size)
            assertEquals(2, dao.observeCollectionFolderItems().first().size)
            assertEquals(1, dao.observeCollectionFavorites().first().size)

            dao.renameCollectionFolder(playlistId, "Hipdut Santai")
            assertEquals(
                "Hipdut Santai",
                dao.observeCollectionFolders().first().first { it.id == playlistId }.name
            )

            // Hapus folder saja: file dan keanggotaan folder lain tetap ada.
            dao.deleteCollectionFolder(playlistId)
            assertEquals(1, dao.observeCollectionFolders().first().size)
            assertEquals(1, dao.observeCollectionFolderItems().first().size)
            assertEquals(song.id, dao.getItemById(song.id)?.id)
            assertEquals(1, dao.observeCollectionFavorites().first().size)
        } finally {
            db.close()
        }
    }

    @Test
    fun `migrasi 5 ke 6 membuat tabel love folder dan selamat dari indeks runtime`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "v150-migration-${System.nanoTime()}.db"
        context.deleteDatabase(dbName)
        try {
            // Buat skema v6 asli Room, lalu mundurkan menjadi keadaan v5
            // pengguna lama: tabel Love/Folder belum ada, enam indeks
            // runtime ekstra ada, marker sudah done=1.
            val created = Room.databaseBuilder(context, BackupDatabase::class.java, dbName)
                .allowMainThreadQueries()
                .build()
            created.openHelper.writableDatabase
            created.close()

            val path = context.getDatabasePath(dbName)
            val raw = android.database.sqlite.SQLiteDatabase.openDatabase(
                path.path, null, android.database.sqlite.SQLiteDatabase.OPEN_READWRITE
            )
            raw.execSQL("DROP TABLE IF EXISTS collection_folders")
            raw.execSQL("DROP TABLE IF EXISTS collection_folder_items")
            raw.execSQL("DROP TABLE IF EXISTS collection_favorites")
            listOf(
                "CREATE INDEX index_backup_items_sourceUri ON backup_items(sourceUri)",
                "CREATE INDEX index_backup_items_createdAt ON backup_items(createdAt DESC)",
                "CREATE INDEX index_backup_items_name_size ON backup_items(displayName, sizeBytes)",
                "CREATE INDEX index_backup_items_status_updatedAt ON backup_items(status, updatedAt DESC)",
                "CREATE INDEX index_backup_items_status_createdAt ON backup_items(status, createdAt DESC)",
                "CREATE INDEX index_activity_logs_forwarded ON activity_logs(forwardedToTelegram, createdAt)",
                "CREATE TABLE IF NOT EXISTS runtime_index_marker " +
                    "(id INTEGER PRIMARY KEY, done INTEGER NOT NULL)",
                "INSERT OR REPLACE INTO runtime_index_marker (id, done) VALUES (1, 1)"
            ).forEach { raw.execSQL(it) }
            raw.version = 5
            raw.close()

            val migrated = Room.databaseBuilder(context, BackupDatabase::class.java, dbName)
                .addMigrations(BackupDatabase.MIGRATION_5_6)
                .addCallback(BackupDatabase.runtimeIndexCallback)
                .allowMainThreadQueries()
                .build()
            try {
                val sqlite = migrated.openHelper.writableDatabase
                val tableCount = sqlite.query(
                    "SELECT COUNT(*) FROM sqlite_master WHERE type = 'table' AND name IN " +
                        "('collection_folders', 'collection_folder_items', 'collection_favorites')"
                ).use { cursor ->
                    assertTrue(cursor.moveToFirst())
                    cursor.getInt(0)
                }
                assertEquals(3, tableCount)

                val indexNames = BackupDatabase.RUNTIME_INDEX_NAMES
                    .joinToString(",") { "'$it'" }
                val runtimeIndexCount = sqlite.query(
                    "SELECT COUNT(*) FROM sqlite_master " +
                        "WHERE type = 'index' AND name IN ($indexNames)"
                ).use { cursor ->
                    assertTrue(cursor.moveToFirst())
                    cursor.getInt(0)
                }
                // Dibuang sebelum validasi Room, dibuat ulang oleh onOpen.
                assertEquals(6, runtimeIndexCount)
            } finally {
                migrated.close()
            }
        } finally {
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun `file tersembunyi hilang dari semua tab pencarian love folder dan hanya tampil di brankas`() {
        val photo = item("p1", "rahasia.jpg", 100_000L, BackupCategory.PHOTO)
        val song = item("m1", "badut.flac", 200_000L, BackupCategory.MUSIC)
        val hiddenSong = item("m2", "sembunyi.mp3", 300_000L, BackupCategory.MUSIC)
        val all = listOf(photo, song, hiddenSong)
        val hiddenKeys = setOf(collectionItemKey(photo), collectionItemKey(hiddenSong))

        for (tab in CollectionTab.values()) {
            val result = MainBackupViewModel.mergeFilterAndSortCollectionItems(
                dbItems = all,
                deviceCandidates = emptyList(),
                tab = tab,
                query = "",
                sort = SortOption.NEWEST,
                favoriteItemKeys = hiddenKeys + collectionItemKey(song),
                openFolderItemKeys = hiddenKeys + collectionItemKey(song),
                hiddenItemKeys = hiddenKeys
            )
            assertTrue(
                "tab $tab membocorkan file tersembunyi",
                result.none { it.id in setOf("p1", "m2") }
            )
        }

        // Pencarian nama file tersembunyi tidak menemukan apa pun.
        val search = MainBackupViewModel.mergeFilterAndSortCollectionItems(
            dbItems = all,
            deviceCandidates = emptyList(),
            tab = CollectionTab.ALL,
            query = "rahasia",
            sort = SortOption.NEWEST,
            hiddenItemKeys = hiddenKeys
        )
        assertTrue(search.isEmpty())

        // Brankas: merge yang sama dibalik, hanya isi tersembunyi.
        val vault = MainBackupViewModel.mergeFilterAndSortCollectionItems(
            dbItems = all,
            deviceCandidates = emptyList(),
            tab = CollectionTab.ALL,
            query = "",
            sort = SortOption.NEWEST,
            hiddenItemKeys = hiddenKeys,
            hiddenOnly = true
        )
        assertEquals(setOf("p1", "m2"), vault.map { it.id }.toSet())
    }

    @Test
    fun `aktivitas menyembunyikan riwayat file tersembunyi dan menggenerikkan yang aktif`() {
        val done = item("d1", "rahasia.jpg", 100_000L, BackupCategory.PHOTO)
        val active = item(
            "a1", "proses.mp4", 200_000L, BackupCategory.VIDEO,
            status = JobStatus.UPLOADING
        )
        val visibleDone = item("d2", "biasa.jpg", 150_000L, BackupCategory.PHOTO)
        val result = MainBackupViewModel.filterItemsForTransferActivity(
            items = listOf(done, active, visibleDone),
            activeTransferIds = setOf(active.id),
            hiddenItemKeys = setOf(collectionItemKey(done), collectionItemKey(active))
        )
        assertTrue(result.none { it.id == "d1" })
        assertEquals(
            "File tersembunyi",
            result.first { it.id == "a1" }.displayName
        )
        assertEquals("biasa.jpg", result.first { it.id == "d2" }.displayName)
    }

    @Test
    fun `hitungan terlihat mengecualikan tersembunyi dan impor hidden union lalu persis`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, BackupDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.backupDao()
            val visible = item("v1", "biasa.jpg", 100_000L, BackupCategory.PHOTO)
            val hidden = item("h1", "rahasia.jpg", 300_000L, BackupCategory.PHOTO)
            dao.upsertItem(visible)
            dao.upsertItem(hidden)
            dao.insertCollectionHiddenItem(
                CollectionHiddenItemEntity(itemKey = collectionItemKey(hidden))
            )

            assertEquals(2, dao.observeCompletedCount().first())
            assertEquals(1, dao.observeVisibleCompletedCount().first())
            assertEquals(100_000L, dao.observeVisibleTotalBackedUpBytes().first())

            // Gabung: union, baris lama tetap.
            dao.applyCatalogImportTransaction(
                removeItemIds = emptyList(),
                items = emptyList(),
                parts = emptyList(),
                tombstones = emptyList(),
                replaceFolders = false,
                folders = emptyList(),
                replaceFavorites = false,
                favorites = emptyList(),
                removeFavoriteAndMembershipKeys = emptyList(),
                replaceHiddenItems = false,
                hiddenItems = listOf(
                    CollectionHiddenItemEntity(itemKey = collectionItemKey(visible))
                )
            )
            assertEquals(2, dao.getAllCollectionHiddenItems().size)

            // Pulihkan Persis: ganti total sesuai blok JSON.
            dao.applyCatalogImportTransaction(
                removeItemIds = emptyList(),
                items = emptyList(),
                parts = emptyList(),
                tombstones = emptyList(),
                replaceFolders = false,
                folders = emptyList(),
                replaceFavorites = false,
                favorites = emptyList(),
                removeFavoriteAndMembershipKeys = emptyList(),
                replaceHiddenItems = true,
                hiddenItems = listOf(
                    CollectionHiddenItemEntity(itemKey = collectionItemKey(hidden))
                )
            )
            assertEquals(
                listOf(collectionItemKey(hidden)),
                dao.getAllCollectionHiddenItems().map { it.itemKey }
            )
        } finally {
            db.close()
        }
    }

    @Test
    fun `migrasi 8 ke 9 membuat tabel file tersembunyi dan selamat dari indeks runtime`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "v195-migration-${System.nanoTime()}.db"
        context.deleteDatabase(dbName)
        try {
            val created = Room.databaseBuilder(context, BackupDatabase::class.java, dbName)
                .allowMainThreadQueries()
                .build()
            created.openHelper.writableDatabase
            created.close()

            val path = context.getDatabasePath(dbName)
            val raw = android.database.sqlite.SQLiteDatabase.openDatabase(
                path.path, null, android.database.sqlite.SQLiteDatabase.OPEN_READWRITE
            )
            raw.execSQL("DROP TABLE IF EXISTS collection_hidden_items")
            listOf(
                "CREATE INDEX index_backup_items_sourceUri ON backup_items(sourceUri)",
                "CREATE INDEX index_backup_items_createdAt ON backup_items(createdAt DESC)",
                "CREATE INDEX index_backup_items_name_size ON backup_items(displayName, sizeBytes)",
                "CREATE INDEX index_backup_items_status_updatedAt ON backup_items(status, updatedAt DESC)",
                "CREATE INDEX index_backup_items_status_createdAt ON backup_items(status, createdAt DESC)",
                "CREATE INDEX index_activity_logs_forwarded ON activity_logs(forwardedToTelegram, createdAt)",
                "CREATE TABLE IF NOT EXISTS runtime_index_marker " +
                    "(id INTEGER PRIMARY KEY, done INTEGER NOT NULL)",
                "INSERT OR REPLACE INTO runtime_index_marker (id, done) VALUES (1, 1)"
            ).forEach { raw.execSQL(it) }
            raw.version = 8
            raw.close()

            val migrated = Room.databaseBuilder(context, BackupDatabase::class.java, dbName)
                .addMigrations(BackupDatabase.MIGRATION_8_9)
                .addCallback(BackupDatabase.runtimeIndexCallback)
                .allowMainThreadQueries()
                .build()
            try {
                val sqlite = migrated.openHelper.writableDatabase
                val tableCount = sqlite.query(
                    "SELECT COUNT(*) FROM sqlite_master WHERE type = 'table' " +
                        "AND name = 'collection_hidden_items'"
                ).use { cursor ->
                    assertTrue(cursor.moveToFirst())
                    cursor.getInt(0)
                }
                assertEquals(1, tableCount)

                val indexNames = BackupDatabase.RUNTIME_INDEX_NAMES
                    .joinToString(",") { "'$it'" }
                val runtimeIndexCount = sqlite.query(
                    "SELECT COUNT(*) FROM sqlite_master " +
                        "WHERE type = 'index' AND name IN ($indexNames)"
                ).use { cursor ->
                    assertTrue(cursor.moveToFirst())
                    cursor.getInt(0)
                }
                assertEquals(6, runtimeIndexCount)
            } finally {
                migrated.close()
            }
        } finally {
            context.deleteDatabase(dbName)
        }
    }
}
