package com.example.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.LruCache
import android.util.Size
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircleFilled
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.example.ServiceLocator
import com.example.backup.BackupAndRestoreOrchestrator
import com.example.backup.BackupMediaMetadataHelper
import com.example.backup.UniversalFileDescriptor
import com.example.backup.UniversalFileFormatResolver
import com.example.backup.UniversalFormatFamily
import com.example.data.db.BackupItemEntity
import com.example.data.db.CollectionFolderEntity
import com.example.data.db.collectionItemKey
import com.example.data.db.CollectionBackupBadgeState
import com.example.data.db.collectionBadgeState
import com.example.data.db.effectiveGalleryTimestamp
import com.example.backup.ActiveTransferProgress
import com.example.data.db.JobStatus
import com.example.data.db.TransferOperationType
import com.example.ui.CollectionTab
import com.example.ui.DownloadButtonState
import com.example.ui.RestoreActiveProgress
import com.example.ui.RestorePhase
import com.example.ui.RestoreSessionState
import com.example.ui.deriveDownloadButtonState
import com.example.ui.isCloudOnlyBadge
import com.example.ui.restoreDedupeKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import com.example.ui.SortOption
import com.example.ui.tr
import com.example.ui.components.LiquidGlassButton
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidHorizontalChipRow
import com.example.ui.components.LiquidStatusPill
import com.example.ui.components.liquidPressFeedback
import com.example.ui.components.frostedGlassSurface
import com.example.ui.theme.LocalLiquidGlassColors
import com.example.ui.theme.LocalLowEndRenderMode
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

// Warna indikator status:
// - Centang Hijau: Sudah di-backup (Tersedia di Lokal + Cloud)
// - Awan Centang Cyan/Teal: Hanya di Cloud (Sudah Backup, File Lokal Tidak Ada)
// - Jam Oranye: Sedang dalam proses
// - Awan Backup Biru: Belum di-backup (Hanya di Lokal)
private val BadgeGreenColor = Color(0xFF10B981)
private val BadgeCloudOnlyColor = Color(0xFF22D3EE)
private val BadgeOrangeColor = Color(0xFFF59E0B)
private val BadgeBlueColor = Color(0xFF38BDF8)

private val TileShape16 = RoundedCornerShape(16.dp)
private val ThumbShape14 = RoundedCornerShape(14.dp)
private val BadgeCloudShape8 = RoundedCornerShape(8.dp)
private val TooltipShape12 = RoundedCornerShape(12.dp)
private val PillShape50 = RoundedCornerShape(50)
private val TileBottomScrimBrush = Brush.verticalGradient(
    colors = listOf(Color.Transparent, Color(0xCC040A14))
)
private val BadgeDarkBgColor = Color(0xD907101F)
// Tombol titik 3 (dan overlay Play): kaca gelap tembus pandang, bukan lingkaran
// hitam pekat. Alpha ~0.40 + border putih tipis supaya ikon putih tetap terlihat
// di sampul terang maupun gelap, tapi sampul di bawahnya masih tembus.
private val MoreButtonBgColor = Color(0x66040A14)
private val MoreButtonBorderColor = Color.White.copy(alpha = 0.35f)
private val CloudBadgeBgColor = Color(0xCC061326)

/** Latar kaca bersama untuk tombol titik 3 grid/folder/list dan overlay Play. */
private fun Modifier.moreButtonGlass(): Modifier = this
    .clip(CircleShape)
    .background(MoreButtonBgColor)
    .background(
        Brush.verticalGradient(
            0f to Color.White.copy(alpha = 0.18f),
            0.5f to Color.White.copy(alpha = 0f)
        )
    )
    .border(1.dp, MoreButtonBorderColor, CircleShape)

/**
 * Tombol titik 3 kaca dengan ukuran visual persis [sizeDp].
 * Sengaja Box+clickable, bukan IconButton: IconButton Material memaksa
 * ukuran interaktif minimum ~48dp sehingga latar kaca ikut membesar dan
 * menutupi kartu grid kecil. 36dp sesuai mockup yang disetujui Far.
 */
@Composable
internal fun GlassMoreButton(
    sizeDp: Int,
    iconSizeDp: Int,
    contentDescription: String,
    testTag: String,
    onClick: () -> Unit
) {
    val description = contentDescription
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .moreButtonGlass()
            .semantics(mergeDescendants = true) {
                role = Role.Button
                this.contentDescription = description
            }
            .clickable { onClick() }
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Default.MoreVert,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(iconSizeDp.dp)
        )
    }
}

private val localVideoThumbSemaphore = Semaphore(1)
private val localCoverExtractSemaphore = Semaphore(1)
private val remoteCoverFetchSemaphore = Semaphore(2)

object CollectionCoverMemoryCache {
    private const val MAX_CACHE_KB = 8 * 1024 // Beta.12: 8 MiB batas maksimum memori sampul
    private const val MAX_ITEM_COUNT = 48
    @Volatile
    private var maxItemLimit = MAX_ITEM_COUNT

    private val cache = object : LruCache<String, ImageBitmap>(MAX_CACHE_KB) {
        override fun sizeOf(key: String, value: ImageBitmap): Int {
            val estimatedBytes = value.width.toLong().coerceAtLeast(1L) *
                value.height.toLong().coerceAtLeast(1L) * 2L
            return (estimatedBytes / 1024L).toInt().coerceAtLeast(1)
        }
    }

    fun configureForLowEnd(isLowEnd: Boolean) {
        val targetMaxItems = if (isLowEnd) 32 else MAX_ITEM_COUNT
        maxItemLimit = targetMaxItems
        if (isLowEnd && cache.size() > 4 * 1024) {
            cache.trimToSize(3 * 1024)
        }
    }

    fun get(key: String): ImageBitmap? = cache.get(key)

    fun put(key: String, bitmap: ImageBitmap) {
        // Jangan timpa sampul tajam (384px player) dengan decode kecil
        // (256px mini/Koleksi): swap bitmap di tengah terbang shared
        // element terlihat sebagai loncat.
        val existing = cache.get(key)
        if (existing != null && existing.width >= bitmap.width && existing.height >= bitmap.height) return
        if (cache.get(key) == null && cache.size() > 0 && cache.putCount() % 8 == 0) {
            if (cache.snapshot().size >= maxItemLimit) {
                cache.trimToSize((cache.size() * 3) / 4)
            }
        }
        cache.put(key, bitmap)
    }

    fun sizeKb(): Int = cache.size()

    fun itemCount(): Int = cache.snapshot().size

    fun trimMemory(level: Int) {
        when {
            level >= android.content.ComponentCallbacks2.TRIM_MEMORY_MODERATE ||
                level == android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL -> {
                cache.evictAll()
            }
            level == android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW ||
                level == android.content.ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN ||
                level == android.content.ComponentCallbacks2.TRIM_MEMORY_BACKGROUND -> {
                cache.trimToSize(cache.size() / 2)
            }
            level == android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_MODERATE -> {
                cache.trimToSize((cache.size() * 3) / 4)
            }
        }
    }

    fun clear() {
        cache.evictAll()
    }
}

/**
 * Mendekode bitmap gambar/sampul dengan downsampling ke ukuran thumbnail (~280px)
 * dan format RGB_565 untuk menghemat penggunaan RAM hingga 95% pada perangkat tua.
 */
fun decodeSampledBitmapFromPath(path: String, maxDim: Int = 280): ImageBitmap? {
    return runCatching {
        val boundsOptions = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        BitmapFactory.decodeFile(path, boundsOptions)
        val origWidth = boundsOptions.outWidth
        val origHeight = boundsOptions.outHeight
        if (origWidth <= 0 || origHeight <= 0) return null

        var inSampleSize = 1
        val maxOriginal = maxOf(origWidth, origHeight)
        while (maxOriginal / (inSampleSize * 2) >= maxDim) {
            inSampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply {
            this.inSampleSize = inSampleSize
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        BitmapFactory.decodeFile(path, decodeOptions)?.asImageBitmap()
    }.getOrNull()
}

/**
 * Mendekode thumbnail video lokal secara aman pada background thread dengan batas konkurensi Semaphore(3)
 * agar tidak membebani CPU/RAM saat menggulir cepat.
 * Mengembalikan Pair(bitmap, isLocalFileMissing).
 */
private suspend fun decodeLocalVideoThumbnail(
    context: Context,
    uriStr: String,
    maxDim: Int = 280
): Pair<Bitmap?, Boolean> = localVideoThumbSemaphore.withPermit {
    withContext(Dispatchers.IO) {
        val parsedUri = runCatching { Uri.parse(uriStr) }.getOrNull() ?: return@withContext (null to true)
        var resolvedLocalFile: File? = null
        if (parsedUri.scheme.equals("file", ignoreCase = true)) {
            val f = parsedUri.path?.let { File(it) }
            if (f == null || !f.exists() || f.length() <= 0L) {
                return@withContext (null to true)
            }
            resolvedLocalFile = f
        } else if (parsedUri.scheme.equals("content", ignoreCase = true)) {
            val exists = runCatching {
                context.contentResolver.openAssetFileDescriptor(parsedUri, "r")?.use { true }
                    ?: context.contentResolver.openInputStream(parsedUri)?.use { true }
                    ?: false
            }.getOrDefault(false)
            if (!exists) {
                return@withContext (null to true)
            }
        } else {
            return@withContext (null to true)
        }

        val bmp = BackupMediaMetadataHelper.extractVideoThumbnailBitmap(
            context = context,
            sourceUri = parsedUri,
            localFile = resolvedLocalFile,
            maxDim = maxDim
        )
        (bmp to false)
    }
}

private fun isItemCloudOnly(
    item: BackupItemEntity,
    missingLocalItemIds: Set<String>
): Boolean {
    if (item.collectionBadgeState != CollectionBackupBadgeState.SUDAH_BACKUP) return false
    return isCloudOnlyBadge(
        isMissingLocal = item.id in missingLocalItemIds,
        sourceUri = item.sourceUri,
        restoredPath = item.restoredPath
    )
}

internal enum class CollectionStatusFilter {
    ALL,
    BACKED_UP,
    CLOUD_ONLY,
    IN_PROGRESS,
    NOT_BACKED_UP
}

@Immutable
data class PreparedCollectionCell(
    val item: BackupItemEntity,
    val isCloudOnly: Boolean,
    val badgeState: CollectionBackupBadgeState,
    val formattedSize: String,
    val descriptor: UniversalFileDescriptor,
    val isPhoto: Boolean,
    val isVideo: Boolean,
    val isMusic: Boolean
)

@Immutable
sealed class CollectionRowItem(val key: String) {
    data class DateHeader(
        val dateText: String,
        val count: Int,
        val timestamp: Long,
        // ID item tanggal ini saja (yang tampil terfilter), untuk lingkaran
        // pilih-per-tanggal di mode Pilih Banyak. Hanya ID, bukan entitas,
        // agar baris header tetap ringan.
        val itemIds: List<String> = emptyList(),
        // Kunci hari stabil (yyyyMMdd) untuk testTag; tidak tergantung
        // bahasa label tanggal yang tampil.
        val dayKey: String = ""
    ) : CollectionRowItem("header_$dateText")

    data class GridRow(
        val rowKey: String,
        val cells: List<PreparedCollectionCell>,
        val dateLabel: String
    ) : CollectionRowItem(rowKey)

    data class ListItem(
        val cell: PreparedCollectionCell,
        val formattedTime: String,
        val dateLabel: String
    ) : CollectionRowItem("list_${cell.item.id}")
}

@Immutable
internal data class CollectionScreenSnapshot(
    val displayedCount: Int = 0,
    val backedUpCount: Int = 0,
    val cloudOnlyCount: Int = 0,
    val inProgressCount: Int = 0,
    val notBackedUpCount: Int = 0,
    val rows: List<CollectionRowItem> = emptyList(),
    val visibleItems: List<BackupItemEntity> = emptyList()
)

/**
 * Snapshot beserta input persis yang dipakai membangunnya.
 *
 * Dulu status "sedang menyiapkan" hanya boolean sekali pakai: setelah snapshot
 * pertama (sering kosong/kecil, katalog belum datang) selesai, boolean itu mati
 * selamanya. Saat daftar besar tiba, snapshot lama yang kosong tetap tampil
 * selama build async di Dispatchers.Default berjalan, sehingga Koleksi
 * menampilkan empty-state "Belum Ada File..." + header 0 item padahal chip
 * status sudah menunjukkan ribuan item. Dengan mencatat input pembangunnya,
 * UI bisa tahu snapshot sedang basi untuk input saat ini dan menampilkan
 * loading, bukan empty-state.
 *
 * Referensi disimpan apa adanya (bukan salinan): perbandingan identitas (===)
 * adalah jalur cepat tiap recomposition; kesetaraan isi (==) hanya dicek bila
 * identitas berbeda, mis. ganti tab yang menghasilkan daftar baru berisi sama
 * (LaunchedEffect tidak jalan ulang untuk key yang setara, jadi snapshot lama
 * memang masih valid dan tidak boleh dianggap basi selamanya).
 */
private class BuiltCollectionSnapshot(
    val snapshot: CollectionScreenSnapshot,
    val items: List<BackupItemEntity>?,
    val missingLocalItemIds: Set<String>?,
    val selectedStatusFilter: CollectionStatusFilter?,
    val isGridView: Boolean?,
    val languageCode: String?
) {
    fun isStaleFor(
        items: List<BackupItemEntity>,
        missingLocalItemIds: Set<String>,
        selectedStatusFilter: CollectionStatusFilter,
        isGridView: Boolean,
        languageCode: String
    ): Boolean {
        if (this.selectedStatusFilter != selectedStatusFilter) return true
        if (this.isGridView != isGridView) return true
        if (this.languageCode != languageCode) return true
        if (this.items !== items && this.items != items) return true
        if (this.missingLocalItemIds !== missingLocalItemIds &&
            this.missingLocalItemIds != missingLocalItemIds
        ) return true
        return false
    }
}

internal fun buildCollectionSnapshot(
    items: List<BackupItemEntity>,
    missingLocalItemIds: Set<String>,
    selectedStatusFilter: CollectionStatusFilter,
    isGridView: Boolean
): CollectionScreenSnapshot {
    if (items.isEmpty()) {
        return CollectionScreenSnapshot()
    }
    var backedUp = 0
    var cloudOnlyCount = 0
    var inProgress = 0
    var notBackedUp = 0

    val locale = Locale.forLanguageTag(tr("id-ID", "en-US"))
    val dateGroupFormatter = SimpleDateFormat("EEEE, dd MMMM yyyy", locale)
    val timeFormatter = SimpleDateFormat("HH:mm", locale)
    val cal = Calendar.getInstance()
    val tempDate = Date()
    val dayLabelCache = HashMap<Int, String>()
    val dateGroups = LinkedHashMap<String, MutableList<PreparedCollectionCell>>()
    val visibleItems = ArrayList<BackupItemEntity>(items.size)
    var filteredCount = 0

    for (item in items) {
        val badgeState = item.collectionBadgeState
        val cloudOnly = if (badgeState == CollectionBackupBadgeState.SUDAH_BACKUP) {
            isCloudOnlyBadge(
                isMissingLocal = item.id in missingLocalItemIds,
                sourceUri = item.sourceUri,
                restoredPath = item.restoredPath
            )
        } else {
            false
        }
        when (badgeState) {
            CollectionBackupBadgeState.SUDAH_BACKUP -> {
                backedUp++
                if (cloudOnly) cloudOnlyCount++
            }
            CollectionBackupBadgeState.PROSES_BACKUP -> inProgress++
            CollectionBackupBadgeState.BELUM_BACKUP -> notBackedUp++
        }

        val matchesFilter = when (selectedStatusFilter) {
            CollectionStatusFilter.ALL -> true
            CollectionStatusFilter.BACKED_UP -> badgeState == CollectionBackupBadgeState.SUDAH_BACKUP
            CollectionStatusFilter.CLOUD_ONLY -> cloudOnly
            CollectionStatusFilter.IN_PROGRESS -> badgeState == CollectionBackupBadgeState.PROSES_BACKUP
            CollectionStatusFilter.NOT_BACKED_UP -> badgeState == CollectionBackupBadgeState.BELUM_BACKUP
        }
        if (!matchesFilter) continue

        filteredCount++
        visibleItems.add(item)
        val descriptor = UniversalFileFormatResolver.resolve(item.displayName, item.mimeType)
        val isPhoto = item.category == "PHOTO" || descriptor.formatFamily == UniversalFormatFamily.PHOTO
        val isVideo = item.category == "VIDEO" || descriptor.formatFamily == UniversalFormatFamily.VIDEO
        val isMusic = item.category == "MUSIC" || descriptor.formatFamily == UniversalFormatFamily.AUDIO

        val prepared = PreparedCollectionCell(
            item = item,
            isCloudOnly = cloudOnly,
            badgeState = badgeState,
            formattedSize = BackupAndRestoreOrchestrator.formatBytes(item.sizeBytes),
            descriptor = descriptor,
            isPhoto = isPhoto,
            isVideo = isVideo,
            isMusic = isMusic
        )

        val ts = item.effectiveGalleryTimestamp
        cal.timeInMillis = ts
        val dayKey = cal.get(Calendar.YEAR) * 1000 + cal.get(Calendar.DAY_OF_YEAR)
        val dateHeader = dayLabelCache.getOrPut(dayKey) {
            tempDate.time = ts
            dateGroupFormatter.format(tempDate)
        }
        dateGroups.getOrPut(dateHeader) { ArrayList() }.add(prepared)
    }

    val result = ArrayList<CollectionRowItem>(filteredCount + dateGroups.size)
    dateGroups.forEach { (dateHeader, dayCells) ->
        val firstTs = dayCells.firstOrNull()?.item?.effectiveGalleryTimestamp ?: 0L
        cal.timeInMillis = firstTs
        val dayKey = "%04d%02d%02d".format(
            Locale.US,
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
        result.add(
            CollectionRowItem.DateHeader(
                dateText = dateHeader,
                count = dayCells.size,
                timestamp = firstTs,
                itemIds = dayCells.map { it.item.id },
                dayKey = dayKey
            )
        )
        if (isGridView) {
            var idx = 0
            while (idx < dayCells.size) {
                val end = (idx + 3).coerceAtMost(dayCells.size)
                val rowCells = dayCells.subList(idx, end)
                result.add(
                    CollectionRowItem.GridRow(
                        rowKey = "row_${dateHeader}_${idx}_${rowCells[0].item.id}",
                        cells = rowCells,
                        dateLabel = dateHeader
                    )
                )
                idx = end
            }
        } else {
            for (cell in dayCells) {
                tempDate.time = cell.item.effectiveGalleryTimestamp
                result.add(
                    CollectionRowItem.ListItem(
                        cell = cell,
                        formattedTime = timeFormatter.format(tempDate),
                        dateLabel = dateHeader
                    )
                )
            }
        }
    }

    return CollectionScreenSnapshot(
        displayedCount = filteredCount,
        backedUpCount = backedUp,
        cloudOnlyCount = cloudOnlyCount,
        inProgressCount = inProgress,
        notBackedUpCount = notBackedUp,
        rows = result,
        visibleItems = visibleItems
    )
}

/** Keadaan lingkaran pilih-per-tanggal di header tanggal Koleksi. */
internal enum class DateSelectionState { EMPTY, PARTIAL, FULL }

/**
 * Lingkaran kecil pilih-semua-per-tanggal (mode Pilih Banyak saja):
 * kosong = belum ada yang dipilih tanggal ini, titik tengah = sebagian,
 * centang penuh = semua item tanggal ini terpilih. Visual 25dp di dalam
 * area sentuh 44dp agar tetap mudah diketuk tanpa memenuhi header.
 * Ketuk saat sebagian melengkapi tanggal ini; ketuk saat penuh melepas
 * tanggal ini saja (pilihan tanggal lain tidak disentuh).
 */
@Composable
private fun DateSelectionCircle(
    state: DateSelectionState,
    onClick: () -> Unit,
    testTag: String
) {
    val glass = LocalLiquidGlassColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val description = when (state) {
        DateSelectionState.EMPTY -> tr(
            "Pilih semua item tanggal ini",
            "Select all items on this date"
        )
        DateSelectionState.PARTIAL -> tr(
            "Sebagian item tanggal ini terpilih, ketuk untuk memilih semuanya",
            "Some items on this date are selected, tap to select all of them"
        )
        DateSelectionState.FULL -> tr(
            "Semua item tanggal ini terpilih, ketuk untuk membatalkan tanggal ini",
            "All items on this date are selected, tap to deselect this date"
        )
    }
    Box(
        modifier = Modifier
            .size(44.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Checkbox,
                onClick = onClick
            )
            .semantics { contentDescription = description }
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(25.dp)
                .liquidPressFeedback(
                    interactionSource = interactionSource,
                    shape = CircleShape
                )
                .clip(CircleShape)
                .background(
                    when (state) {
                        DateSelectionState.EMPTY -> glass.fieldSurface
                        DateSelectionState.PARTIAL ->
                            glass.accentCyan.copy(alpha = if (glass.isDark) 0.22f else 0.16f)
                        DateSelectionState.FULL -> glass.accentCyan
                    }
                )
                .border(
                    width = 1.5.dp,
                    color = when (state) {
                        DateSelectionState.EMPTY -> glass.textSecondary.copy(alpha = 0.65f)
                        DateSelectionState.PARTIAL, DateSelectionState.FULL -> glass.accentCyan
                    },
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            when (state) {
                DateSelectionState.EMPTY -> Unit
                DateSelectionState.PARTIAL -> Box(
                    modifier = Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(glass.accentCyan)
                )
                DateSelectionState.FULL -> Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = glass.onAccent,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
fun CollectionScreen(
    items: List<BackupItemEntity>,
    isCatalogLoaded: Boolean = true,
    missingLocalItemIds: Set<String> = emptySet(),
    selectedTab: CollectionTab,
    searchQuery: String,
    sortOption: SortOption,
    onSelectTab: (CollectionTab) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSortOptionChange: (SortOption) -> Unit,
    onItemClick: (BackupItemEntity) -> Unit,
    onRestoreClick: (BackupItemEntity) -> Unit,
    onRestoreAgainClick: (BackupItemEntity) -> Unit = onRestoreClick,
    // Flow diteruskan apa adanya (referensi stabil) dan hanya di-collect di
    // dalam dropdown yang terbuka, agar grid tidak recompose tiap persen.
    restoreUiStatesFlow: StateFlow<Map<String, RestoreSessionState>> =
        MutableStateFlow(emptyMap()),
    activeTransfersFlow: StateFlow<Map<String, ActiveTransferProgress>> =
        MutableStateFlow(emptyMap()),
    onBackupNowClick: (BackupItemEntity) -> Unit = {},
    onOpenExternalClick: (BackupItemEntity) -> Unit = {},
    onViewDetailClick: (BackupItemEntity) -> Unit = {},
    onDeleteClick: (BackupItemEntity) -> Unit = {},
    onPickFilesToBackup: () -> Unit,
    isMultiSelectMode: Boolean = false,
    selectedItemIds: Set<String> = emptySet(),
    onEnterMultiSelect: (BackupItemEntity) -> Unit = {},
    onToggleItemSelection: (BackupItemEntity) -> Unit = {},
    onToggleDateSelection: (List<String>) -> Unit = {},
    onHideSelectedClick: () -> Unit = {},
    isHideInFlight: Boolean = false,
    onExitMultiSelect: () -> Unit = {},
    onBatchDeleteClick: () -> Unit = {},
    // v1.5.0-beta.1: Love + folder custom (pengelompokan di app saja)
    folders: List<CollectionFolderEntity> = emptyList(),
    folderSourceItems: List<BackupItemEntity> = emptyList(),
    folderMemberships: Map<Long, Set<String>> = emptyMap(),
    favoriteItemKeys: Set<String> = emptySet(),
    openFolderId: Long? = null,
    onOpenFolder: (Long?) -> Unit = {},
    onCreateFolder: (String) -> Unit = {},
    onRenameFolder: (Long, String) -> Unit = { _, _ -> },
    onDeleteFolder: (Long) -> Unit = {},
    onAddSelectedToFolder: (Long, String) -> Unit = { _, _ -> },
    onCreateFolderAndAddSelected: (String) -> Unit = {},
    onAddItemToFolder: (BackupItemEntity, Long, String) -> Unit = { _, _, _ -> },
    onCreateFolderAndAddItem: (BackupItemEntity, String) -> Unit = { _, _ -> },
    onRemoveItemFromFolder: (BackupItemEntity) -> Unit = {},
    onToggleFavorite: (BackupItemEntity) -> Unit = {},
    onHideItem: (BackupItemEntity) -> Unit = {},
    hiddenMenus: Set<String> = emptySet(),
    bottomContentPadding: Dp = 115.dp
) {
    val context = LocalContext.current
    val glass = LocalLiquidGlassColors.current
    val lowEndMode = LocalLowEndRenderMode.current
    val orchestrator = remember(context) {
        ServiceLocator.getInstance(context.applicationContext).orchestrator
    }
    val isPreviewBandwidthBusy by orchestrator.isUserPreviewDownloadingFlow.collectAsStateWithLifecycle()
    LaunchedEffect(lowEndMode) {
        CollectionCoverMemoryCache.configureForLowEnd(lowEndMode)
    }

    BackHandler(enabled = isMultiSelectMode) {
        onExitMultiSelect()
    }

    val isFolderListVisible = selectedTab == CollectionTab.FOLDER && openFolderId == null
    val openFolder = folders.firstOrNull { it.id == openFolderId }

    BackHandler(enabled = !isMultiSelectMode && selectedTab == CollectionTab.FOLDER && openFolderId != null) {
        onOpenFolder(null)
    }

    // Dialog Love/Folder
    var showAddSelectedToFolder by remember { mutableStateOf(false) }
    var addToFolderForItem by remember { mutableStateOf<BackupItemEntity?>(null) }
    var folderNameDialog by remember { mutableStateOf<FolderNameDialogState?>(null) }
    var folderPendingDelete by remember { mutableStateOf<CollectionFolderEntity?>(null) }

    var sortMenuExpanded by remember { mutableStateOf(false) }
    var searchExpanded by remember { mutableStateOf(searchQuery.isNotBlank()) }
    var isGridView by remember { mutableStateOf(true) }
    var selectedStatusFilter by remember { mutableStateOf(CollectionStatusFilter.ALL) }
    // Menu atas yang disembunyikan dari Pengaturan: filter aktif yang
    // disembunyikan jatuh kembali ke Semua agar tidak terjebak.
    LaunchedEffect(hiddenMenus, selectedTab) {
        if (selectedTab != CollectionTab.ALL &&
            "cat_${selectedTab.name.lowercase()}" in hiddenMenus
        ) {
            onSelectTab(CollectionTab.ALL)
            onOpenFolder(null)
        }
    }
    LaunchedEffect(hiddenMenus, selectedStatusFilter) {
        val key = when (selectedStatusFilter) {
            CollectionStatusFilter.ALL -> null
            CollectionStatusFilter.BACKED_UP -> "status_backed_up"
            CollectionStatusFilter.CLOUD_ONLY -> "status_cloud_only"
            CollectionStatusFilter.IN_PROGRESS -> "status_in_progress"
            CollectionStatusFilter.NOT_BACKED_UP -> "status_not_backed_up"
        }
        if (key != null && key in hiddenMenus) {
            selectedStatusFilter = CollectionStatusFilter.ALL
        }
    }

    val languageCode = com.example.ui.AppLanguageState.code
    var builtSnapshot by remember {
        mutableStateOf(
            if (items.size <= 15) {
                BuiltCollectionSnapshot(
                    snapshot = buildCollectionSnapshot(items, missingLocalItemIds, selectedStatusFilter, isGridView),
                    items = items,
                    missingLocalItemIds = missingLocalItemIds,
                    selectedStatusFilter = selectedStatusFilter,
                    isGridView = isGridView,
                    languageCode = languageCode
                )
            } else {
                // Belum dibangun untuk input apa pun: basi sampai effect selesai.
                BuiltCollectionSnapshot(
                    snapshot = CollectionScreenSnapshot(),
                    items = null,
                    missingLocalItemIds = null,
                    selectedStatusFilter = null,
                    isGridView = null,
                    languageCode = null
                )
            }
        )
    }

    LaunchedEffect(items, missingLocalItemIds, selectedStatusFilter, isGridView, languageCode) {
        val built = if (items.size <= 15) {
            buildCollectionSnapshot(items, missingLocalItemIds, selectedStatusFilter, isGridView)
        } else {
            withContext(Dispatchers.Default) {
                buildCollectionSnapshot(items, missingLocalItemIds, selectedStatusFilter, isGridView)
            }
        }
        // Satu penulisan state: snapshot + input pembangunnya selalu sepasang.
        // Bila input berubah di tengah build, effect lama dibatalkan dan
        // penulisan ini tidak terjadi, jadi snapshot basi tidak pernah
        // ditandai sebagai snapshot untuk input terbaru.
        builtSnapshot = BuiltCollectionSnapshot(
            snapshot = built,
            items = items,
            missingLocalItemIds = missingLocalItemIds,
            selectedStatusFilter = selectedStatusFilter,
            isGridView = isGridView,
            languageCode = languageCode
        )
    }

    val snapshot = builtSnapshot.snapshot
    // Basi = snapshot yang tampil belum dibangun dari input saat ini (daftar
    // besar baru tiba / ganti tab / pencarian / filter / grid / bahasa) dan
    // build-nya masih berjalan. Selama basi, baris kosong berarti "memuat",
    // bukan "tidak ada file".
    // Di-cache: daftar baru yang isinya sama tidak memicu LaunchedEffect,
    // jadi tanpa remember equality O(n) berulang tiap recomposition.
    val isSnapshotStale = remember(
        builtSnapshot, items, missingLocalItemIds,
        selectedStatusFilter, isGridView, languageCode
    ) {
        builtSnapshot.isStaleFor(
            items, missingLocalItemIds, selectedStatusFilter, isGridView, languageCode
        )
    }
    val backedUpCount = snapshot.backedUpCount
    val cloudOnlyCount = snapshot.cloudOnlyCount
    val inProgressCount = snapshot.inProgressCount
    val notBackedUpCount = snapshot.notBackedUpCount
    val flattenedRows = snapshot.rows
    // Header jangan mengklaim 0 (atau jumlah tab lama) selama build berjalan:
    // items dari ViewModel sudah terfilter tab/pencarian/folder/Love, jadi
    // untuk filter status Semua jumlah tampil persis items.size. Untuk filter
    // status lain jumlah subsetnya belum diketahui sampai build selesai,
    // jadi pertahankan angka snapshot sebelumnya daripada mengarang.
    val headerDisplayedCount = if (isSnapshotStale && selectedStatusFilter == CollectionStatusFilter.ALL) {
        items.size
    } else {
        snapshot.displayedCount
    }

    val listState = rememberLazyListState()

    // Reset posisi scroll ke atas saat kategori atau filter status diubah
    LaunchedEffect(selectedTab, selectedStatusFilter) {
        listState.scrollToItem(0)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("collection_screen")
    ) {
        Spacer(modifier = Modifier.height(10.dp))

        // Header: Mode Pilih Banyak File (Multi-Select) vs Header Standar Galeri & Sortir
        if (isMultiSelectMode) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .frostedGlassSurface(
                        shape = RoundedCornerShape(18.dp),
                        tint = glass.dockSurface,
                        shadowElevation = 10.dp,
                        highlight = glass.accentCyan.copy(alpha = 0.50f),
                        highlightBottom = glass.accentCyan.copy(alpha = 0.22f)
                    )
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .testTag("collection_selection_action_bar"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(
                        onClick = onExitMultiSelect,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("btn_cancel_multi_select")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = tr("Batalkan Pilih Banyak File", "Cancel Multi-Select"),
                            tint = glass.textPrimary
                        )
                    }
                    Column(modifier = Modifier.padding(start = 4.dp)) {
                        Text(
                            text = tr("${selectedItemIds.size} dipilih", "${selectedItemIds.size} selected"),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = glass.accentCyan,
                            modifier = Modifier.testTag("text_selected_count")
                        )
                        Text(
                            text = tr("Ketuk item untuk memilih atau batal", "Tap items to select or deselect"),
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Mata tertutup: masukkan yang dipilih ke File
                    // Tersembunyi (menggantikan Pilih Semua global;
                    // pemilihan per tanggal lewat lingkaran di header
                    // tanggal). Mati bila belum ada pilihan atau proses
                    // menyembunyikan sedang berjalan.
                    IconButton(
                        onClick = onHideSelectedClick,
                        enabled = selectedItemIds.isNotEmpty() && !isHideInFlight,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(glass.fieldSurface)
                            .border(
                                width = 1.dp,
                                color = if (selectedItemIds.isNotEmpty() && !isHideInFlight) {
                                    glass.accentCyan.copy(alpha = 0.65f)
                                } else {
                                    glass.fieldBorder
                                },
                                shape = RoundedCornerShape(14.dp)
                            )
                            .testTag("btn_hide_selected_collection")
                    ) {
                        Icon(
                            imageVector = Icons.Default.VisibilityOff,
                            contentDescription = tr(
                                "Masukkan yang dipilih ke File Tersembunyi",
                                "Move selected to Hidden Files"
                            ),
                            tint = if (selectedItemIds.isNotEmpty() && !isHideInFlight) {
                                glass.accentCyan
                            } else {
                                glass.textSecondary
                            }
                        )
                    }

                    IconButton(
                        onClick = { showAddSelectedToFolder = true },
                        enabled = selectedItemIds.isNotEmpty(),
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(glass.fieldSurface)
                            .border(1.dp, glass.fieldBorder, RoundedCornerShape(14.dp))
                            .testTag("btn_add_selected_to_folder")
                    ) {
                        Icon(
                            imageVector = Icons.Default.CreateNewFolder,
                            contentDescription = tr("Masukkan ke Folder", "Add to Folder"),
                            tint = if (selectedItemIds.isNotEmpty()) glass.accentCyan else glass.textSecondary
                        )
                    }

                    LiquidGlassButton(
                        text = if (selectedItemIds.isNotEmpty()) tr("Hapus (${selectedItemIds.size})", "Delete (${selectedItemIds.size})") else tr("Hapus", "Delete"),
                        icon = Icons.Default.Delete,
                        onClick = onBatchDeleteClick,
                        enabled = selectedItemIds.isNotEmpty(),
                        isPrimary = true,
                        testTag = "btn_batch_delete_collection"
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = com.example.ui.tr("Galeri & Koleksi", "Gallery & Collection"),
                        style = MaterialTheme.typography.headlineMedium,
                        color = glass.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if ("other_count" !in hiddenMenus) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = when {
                            isFolderListVisible -> tr("${folders.size} folder", "${folders.size} folders")
                            selectedTab == CollectionTab.FOLDER && openFolder != null ->
                                tr("${headerDisplayedCount} item • ${openFolder.name}", "${headerDisplayedCount} items • ${openFolder.name}")
                            else -> tr("${headerDisplayedCount} item", "${headerDisplayedCount} items")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    }
                }

                if ("other_search" !in hiddenMenus) {
                Spacer(modifier = Modifier.width(8.dp))

                IconButton(
                    onClick = { searchExpanded = !searchExpanded },
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("btn_search_collection")
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = tr("Cari", "Search"),
                        tint = if (searchExpanded || searchQuery.isNotBlank()) glass.accentCyan else glass.textPrimary
                    )
                }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Search Bar: hanya tampil saat ikon cari diketuk / ada query
        AnimatedVisibility(visible = "other_search" !in hiddenMenus && (searchExpanded || searchQuery.isNotBlank())) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_search_collection"),
            placeholder = {
                Text(
                    text = if (isFolderListVisible) {
                        com.example.ui.tr("Cari nama folder...", "Search folder name...")
                    } else {
                        com.example.ui.tr("Cari nama file, ekstensi, atau SHA-256...", "Search file name, extension, or SHA-256...")
                    },
                    color = glass.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            leadingIcon = {
                Icon(Icons.Default.Search, contentDescription = tr("Cari", "Search"), tint = glass.accentCyan)
            },
            trailingIcon = {
                if (searchQuery.isNotBlank()) {
                    IconButton(onClick = { onSearchQueryChange("") }) {
                        Icon(Icons.Default.Clear, contentDescription = tr("Hapus Pencarian", "Clear Search"), tint = glass.textSecondary)
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = glass.accentCyan,
                unfocusedBorderColor = glass.fieldBorder,
                focusedContainerColor = glass.fieldSurface,
                unfocusedContainerColor = glass.fieldSurface,
                focusedTextColor = glass.textPrimary,
                unfocusedTextColor = glass.textPrimary,
                cursorColor = glass.accentCyan
            )
        )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Category Tabs: Semua, Foto, Video, File, Musik, Love, Folder.
        // Baris dapat digeser kanan-kiri bila tab tidak muat di layar.
        LiquidHorizontalChipRow(
            modifier = Modifier.fillMaxWidth(),
            rowModifier = Modifier.testTag("collection_category_tabs")
        ) {
            CollectionTab.entries.filter { it == CollectionTab.ALL || "cat_${it.name.lowercase()}" !in hiddenMenus }.forEach { tab ->
                val selected = tab == selectedTab
                Column(
                    modifier = Modifier
                        .clickable(onClick = { onSelectTab(tab) })
                        .padding(horizontal = 4.dp, vertical = 6.dp)
                        .testTag("tab_${tab.name.lowercase()}"),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = when (tab.name) {
                            "ALL" -> com.example.ui.tr("Semua", "All")
                            "PHOTO" -> com.example.ui.tr("Foto", "Photos")
                            "VIDEO" -> com.example.ui.tr("Video", "Videos")
                            "FILE" -> com.example.ui.tr("File", "Files")
                            "MUSIC" -> com.example.ui.tr("Musik", "Music")
                            else -> tab.label
                        },
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (selected) glass.textPrimary else glass.textSecondary,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .width(22.dp)
                            .height(2.dp)
                            .clip(RoundedCornerShape(1.dp))
                            .background(if (selected) glass.accentCyan else Color.Transparent)
                    )
                }
            }
        }

        if (selectedTab == CollectionTab.FOLDER && openFolder != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .frostedGlassSurface(
                        shape = RoundedCornerShape(16.dp),
                        tint = glass.dockSurface,
                        shadowElevation = 8.dp
                    )
                    .padding(horizontal = 6.dp, vertical = 4.dp)
                    .testTag("collection_open_folder_bar"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { onOpenFolder(null) },
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("btn_back_to_folder_list")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = tr("Kembali ke Daftar Folder", "Back to Folder List"),
                        tint = glass.accentCyan
                    )
                }
                Icon(
                    imageVector = Icons.Default.FolderOpen,
                    contentDescription = null,
                    tint = glass.accentCyan,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = openFolder.name,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = glass.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = com.example.ui.tr("Putar musik dari sini, antreannya hanya isi folder ini", "Play music from here, queue is only this folder"),
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Indikator & Filter Status Backup:
        // - Centang Hijau: Sudah di-backup (Lokal + Cloud / Semua Backup)
        // - Awan Centang Cyan: Hanya di Cloud (file lokal sudah tidak ada)
        // - Jam Oranye: Sedang proses
        // - Awan Biru: Belum di-backup
        if (!isFolderListVisible) LiquidHorizontalChipRow(
            modifier = Modifier.fillMaxWidth(),
            rowModifier = Modifier.testTag("collection_status_filter_row"),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            StatusFilterChip(
                label = tr("Semua (${items.size})", "All (${items.size})"),
                icon = null,
                accentColor = glass.accentCyan,
                selected = selectedStatusFilter == CollectionStatusFilter.ALL,
                onClick = { selectedStatusFilter = CollectionStatusFilter.ALL },
                testTag = "filter_status_all"
            )
            if ("status_backed_up" !in hiddenMenus) StatusFilterChip(
                label = if ((isSnapshotStale || !isCatalogLoaded) && flattenedRows.isEmpty()) tr("Sudah Backup (…)", "Backed Up (…)") else tr("Sudah Backup ($backedUpCount)", "Backed Up ($backedUpCount)"),
                icon = Icons.Default.CheckCircle,
                accentColor = glass.statusSuccess,
                selected = selectedStatusFilter == CollectionStatusFilter.BACKED_UP,
                onClick = {
                    selectedStatusFilter = if (selectedStatusFilter == CollectionStatusFilter.BACKED_UP) {
                        CollectionStatusFilter.ALL
                    } else {
                        CollectionStatusFilter.BACKED_UP
                    }
                },
                testTag = "filter_status_backed_up"
            )
            if ("status_cloud_only" !in hiddenMenus) StatusFilterChip(
                label = if ((isSnapshotStale || !isCatalogLoaded) && flattenedRows.isEmpty()) tr("Hanya Cloud (…)", "Cloud Only (…)") else tr("Hanya Cloud ($cloudOnlyCount)", "Cloud Only ($cloudOnlyCount)"),
                icon = Icons.Default.CloudDone,
                accentColor = glass.badgeCloudOnly,
                selected = selectedStatusFilter == CollectionStatusFilter.CLOUD_ONLY,
                onClick = {
                    selectedStatusFilter = if (selectedStatusFilter == CollectionStatusFilter.CLOUD_ONLY) {
                        CollectionStatusFilter.ALL
                    } else {
                        CollectionStatusFilter.CLOUD_ONLY
                    }
                },
                testTag = "filter_status_cloud_only"
            )
            if ("status_in_progress" !in hiddenMenus) StatusFilterChip(
                label = if ((isSnapshotStale || !isCatalogLoaded) && flattenedRows.isEmpty()) tr("Proses (…)", "In Progress (…)") else tr("Proses ($inProgressCount)", "In Progress ($inProgressCount)"),
                icon = Icons.Default.Schedule,
                accentColor = glass.statusWarning,
                selected = selectedStatusFilter == CollectionStatusFilter.IN_PROGRESS,
                onClick = {
                    selectedStatusFilter = if (selectedStatusFilter == CollectionStatusFilter.IN_PROGRESS) {
                        CollectionStatusFilter.ALL
                    } else {
                        CollectionStatusFilter.IN_PROGRESS
                    }
                },
                testTag = "filter_status_in_progress"
            )
            if ("status_not_backed_up" !in hiddenMenus) StatusFilterChip(
                label = if ((isSnapshotStale || !isCatalogLoaded) && flattenedRows.isEmpty()) tr("Belum Backup (…)", "Not Backed Up (…)") else tr("Belum Backup ($notBackedUpCount)", "Not Backed Up ($notBackedUpCount)"),
                icon = Icons.Default.CloudUpload,
                accentColor = glass.badgeInfo,
                selected = selectedStatusFilter == CollectionStatusFilter.NOT_BACKED_UP,
                onClick = {
                    selectedStatusFilter = if (selectedStatusFilter == CollectionStatusFilter.NOT_BACKED_UP) {
                        CollectionStatusFilter.ALL
                    } else {
                        CollectionStatusFilter.NOT_BACKED_UP
                    }
                },
                testTag = "filter_status_not_backed_up"
            )
        }

        // Baris ramping: jumlah item + sortir + grid/daftar ikon kecil
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if ("other_count" !in hiddenMenus) Text(
                text = if (isFolderListVisible) tr("${folders.size} folder", "${folders.size} folders")
                    else tr("${headerDisplayedCount} item", "${headerDisplayedCount} items"),
                style = MaterialTheme.typography.labelMedium,
                color = glass.textSecondary
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                if ("other_sort" !in hiddenMenus) Box {
                    IconButton(
                        onClick = { sortMenuExpanded = true },
                        modifier = Modifier.size(38.dp).testTag("btn_sort_collection")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Sort,
                            contentDescription = tr("Urutkan: ${sortOption.label}", "Sort: ${sortOption.label}"),
                            tint = glass.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = sortMenuExpanded,
                        onDismissRequest = { sortMenuExpanded = false },
                        shape = RoundedCornerShape(28.dp),
                        containerColor = glass.dialogSurface,
                        shadowElevation = 16.dp,
                        border = BorderStroke(1.dp, glass.glassBorderTop)
                    ) {
                        SortOption.entries.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option.label) },
                                onClick = {
                                    onSortOptionChange(option)
                                    sortMenuExpanded = false
                                }
                            )
                        }
                    }
                }
                if ("other_layout" !in hiddenMenus) IconButton(
                    onClick = { isGridView = !isGridView },
                    modifier = Modifier.size(38.dp).testTag("btn_toggle_gallery_layout")
                ) {
                    Icon(
                        imageVector = if (isGridView) Icons.AutoMirrored.Filled.ViewList else Icons.Default.GridView,
                        contentDescription = if (isGridView) tr("Tampilan Daftar", "List View") else tr("Tampilan Grid Galeri", "Gallery Grid View"),
                        tint = glass.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        if (isFolderListVisible && isCatalogLoaded) {
            CollectionFolderList(
                folders = folders,
                folderMemberships = folderMemberships,
                items = folderSourceItems.ifEmpty { items },
                missingLocalItemIds = missingLocalItemIds,
                orchestrator = orchestrator,
                lowEndMode = lowEndMode,
                isPreviewBandwidthBusy = isPreviewBandwidthBusy,
                searchQuery = searchQuery,
                bottomContentPadding = bottomContentPadding,
                onOpenFolder = { folder -> onOpenFolder(folder.id) },
                onCreateFolderClick = {
                    folderNameDialog = FolderNameDialogState.Create
                },
                onRenameFolderClick = { folder ->
                    folderNameDialog = FolderNameDialogState.Rename(folder)
                },
                onDeleteFolderClick = { folder -> folderPendingDelete = folder }
            )
        } else if ((flattenedRows.isEmpty() && (isSnapshotStale || !isCatalogLoaded)) || (isFolderListVisible && !isCatalogLoaded)) {
            // Snapshot untuk input saat ini belum selesai dibangun (daftar
            // besar baru tiba, ganti tab/pencarian/filter/grid/bahasa):
            // baris kosong di sini berarti memuat, bukan koleksi kosong.
            // Empty-state di bawah hanya tampil bila snapshot sudah dibangun
            // untuk input saat ini dan hasilnya memang kosong/terfilter habis.
            // Bila baris lama masih ada (ganti tab antar daftar besar), baris
            // lama tetap ditampilkan sampai build selesai, tanpa kedip spinner.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = bottomContentPadding)
                    .testTag("collection_loading"),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = glass.accentCyan)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = tr("Memuat koleksi...", "Loading collection..."),
                        style = MaterialTheme.typography.bodyMedium,
                        color = glass.textSecondary
                    )
                }
            }
        } else if (flattenedRows.isEmpty()) {
            // Empty State
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = bottomContentPadding),
                contentAlignment = Alignment.Center
            ) {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.InsertDriveFile,
                            contentDescription = null,
                            tint = glass.accentCyan,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = when {
                                searchQuery.isNotBlank() || selectedStatusFilter != CollectionStatusFilter.ALL ->
                                    tr("Tidak Ada File yang Sesuai Filter", "No Files Match the Filter")
                                selectedTab == CollectionTab.LOVE ->
                                    tr("Belum Ada File Bertanda Love", "No Love-Marked Files Yet")
                                selectedTab == CollectionTab.FOLDER && openFolder != null ->
                                    tr("Folder ${openFolder.name} Masih Kosong", "Folder ${openFolder.name} Is Still Empty")
                                else -> tr("Belum Ada File di Kategori ${selectedTab.label}", "No Files in the ${selectedTab.label} Category Yet")
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = glass.textPrimary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = when (selectedTab) {
                                CollectionTab.LOVE ->
                                    tr("Ketuk tombol love di dekat tombol tutup saat melihat foto, video, atau musik, dan file itu akan terkumpul di sini.", "Tap the love button near the close button while viewing a photo, video, or music, and that file will be collected here.")
                                CollectionTab.FOLDER ->
                                    tr("Gunakan Pilih Banyak File di Koleksi, lalu ketuk ikon folder di atas untuk memasukkan file ke folder ini. Satu file boleh masuk ke banyak folder.", "Use Select Multiple Files in Collection, then tap the folder icon above to add files to this folder. One file can be in many folders.")
                                else ->
                                    tr("Semua foto, video, dan file di perangkat akan tampil di sini dari terbaru hingga terlama lengkap dengan tanda status backup.", "All photos, videos, and files on the device will appear here from newest to oldest, complete with backup status badges.")
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = glass.textSecondary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        LiquidGlassButton(
                            text = tr("Pilih / Tambah File Perangkat", "Select / Add Device Files"),
                            onClick = onPickFilesToBackup,
                            isPrimary = true
                        )
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("collection_list_container")
            ) {
                val showScrollbar = flattenedRows.size > 4

                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.Top
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentPadding = PaddingValues(bottom = bottomContentPadding, end = if (showScrollbar) 6.dp else 0.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(
                            items = flattenedRows,
                            key = { it.key },
                            contentType = { row ->
                                when (row) {
                                    is CollectionRowItem.DateHeader -> 0
                                    is CollectionRowItem.GridRow -> 1
                                    is CollectionRowItem.ListItem -> 2
                                }
                            }
                        ) { row ->
                            when (row) {
                                is CollectionRowItem.DateHeader -> {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 6.dp, bottom = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = row.dateText,
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = glass.accentCyan,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = tr("${row.count} item", "${row.count} items"),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = glass.textSecondary,
                                            maxLines = 1
                                        )
                                        if (isMultiSelectMode && row.itemIds.isNotEmpty()) {
                                            val selectedInDate = row.itemIds.count {
                                                it in selectedItemIds
                                            }
                                            DateSelectionCircle(
                                                state = when {
                                                    selectedInDate == 0 ->
                                                        DateSelectionState.EMPTY
                                                    selectedInDate >= row.itemIds.size ->
                                                        DateSelectionState.FULL
                                                    else -> DateSelectionState.PARTIAL
                                                },
                                                onClick = {
                                                    onToggleDateSelection(row.itemIds)
                                                },
                                                testTag = "btn_toggle_date_${row.dayKey}"
                                            )
                                        }
                                    }
                                }

                                is CollectionRowItem.GridRow -> {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        for (colIndex in 0 until 3) {
                                            val cell = row.cells.getOrNull(colIndex)
                                            if (cell != null) {
                                                key(cell.item.id) {
                                                    val itemSelected = cell.item.id in selectedItemIds
                                                    Box(modifier = Modifier.weight(1f)) {
                                                        GalleryGridTile(
                                                            cell = cell,
                                                            orchestrator = orchestrator,
                                                            lowEndMode = lowEndMode,
                                                            isPreviewBandwidthBusy = isPreviewBandwidthBusy,
                                                            isMultiSelectMode = isMultiSelectMode,
                                                            isSelected = itemSelected,
                                                            onToggleSelection = onToggleItemSelection,
                                                            onEnterMultiSelect = onEnterMultiSelect,
                                                            onClick = onItemClick,
                                                            onRestoreClick = onRestoreClick,
                                                            onRestoreAgainClick = onRestoreAgainClick,
                                                            restoreUiStatesFlow = restoreUiStatesFlow,
                                                            activeTransfersFlow = activeTransfersFlow,
                                                            onBackupNowClick = onBackupNowClick,
                                                            onOpenExternalClick = onOpenExternalClick,
                                                            onViewDetailClick = onViewDetailClick,
                                                            onDeleteClick = onDeleteClick,
                                                            isFavorite = collectionItemKey(cell.item) in favoriteItemKeys,
                                                            isInOpenFolder = selectedTab == CollectionTab.FOLDER && openFolderId != null,
                                                            onToggleFavorite = onToggleFavorite,
                                                            onAddToFolderClick = { addToFolderForItem = it },
                                                            onRemoveFromFolderClick = onRemoveItemFromFolder,
                                        onHideItem = onHideItem
                                                        )
                                                    }
                                                }
                                            } else {
                                                Spacer(modifier = Modifier.weight(1f))
                                            }
                                        }
                                    }
                                }

                                is CollectionRowItem.ListItem -> {
                                    CollectionItemCard(
                                        cell = row.cell,
                                        formattedTime = row.formattedTime,
                                        orchestrator = orchestrator,
                                        lowEndMode = lowEndMode,
                                        isPreviewBandwidthBusy = isPreviewBandwidthBusy,
                                        isMultiSelectMode = isMultiSelectMode,
                                        isSelected = row.cell.item.id in selectedItemIds,
                                        onToggleSelection = onToggleItemSelection,
                                        onEnterMultiSelect = onEnterMultiSelect,
                                        onClick = onItemClick,
                                        onRestoreClick = onRestoreClick,
                                        onRestoreAgainClick = onRestoreAgainClick,
                                        restoreUiStatesFlow = restoreUiStatesFlow,
                                        activeTransfersFlow = activeTransfersFlow,
                                        onBackupNowClick = onBackupNowClick,
                                        onOpenExternalClick = onOpenExternalClick,
                                        onViewDetailClick = onViewDetailClick,
                                        onDeleteClick = onDeleteClick,
                                        isFavorite = collectionItemKey(row.cell.item) in favoriteItemKeys,
                                        isInOpenFolder = selectedTab == CollectionTab.FOLDER && openFolderId != null,
                                        onToggleFavorite = onToggleFavorite,
                                        onAddToFolderClick = { addToFolderForItem = it },
                                        onRemoveFromFolderClick = onRemoveItemFromFolder,
                                                            onHideItem = onHideItem
                                    )
                                }
                            }
                        }
                    }

                    // Jalur Scrollbar & Tooltip Tanggal Diisolasi dengan graphicsLayer agar scroll TIDAK memicu relayout LazyColumn
                    if (showScrollbar) {
                        CollectionScrollbarTrack(
                            listState = listState,
                            totalCount = flattenedRows.size,
                            bottomPadding = bottomContentPadding
                        )
                    }
                }

                if (showScrollbar) {
                    CollectionScrollbarTooltipOverlay(
                        listState = listState,
                        flattenedRows = flattenedRows,
                        lowEndMode = lowEndMode,
                        bottomPadding = bottomContentPadding,
                        modifier = Modifier.align(Alignment.CenterEnd)
                    )
                }
            }
        }
    }
        // --- Dialog Love/Folder ---
        if (showAddSelectedToFolder) {
            CollectionFolderPickerDialog(
                title = tr("Masukkan ${selectedItemIds.size} File ke Folder", "Add ${selectedItemIds.size} Files to Folder"),
                folders = folders,
                folderMemberships = folderMemberships,
                visibleItemKeys = folderSourceItems.mapTo(HashSet()) { collectionItemKey(it) },
                onPickFolder = { folder ->
                    showAddSelectedToFolder = false
                    onAddSelectedToFolder(folder.id, folder.name)
                },
                onCreateFolderClick = {
                    showAddSelectedToFolder = false
                    folderNameDialog = FolderNameDialogState.CreateAndAddSelected
                },
                onDismiss = { showAddSelectedToFolder = false }
            )
        }

        addToFolderForItem?.let { targetItem ->
            CollectionFolderPickerDialog(
                title = tr("Masukkan ke Folder", "Add to Folder"),
                folders = folders,
                folderMemberships = folderMemberships,
                visibleItemKeys = folderSourceItems.mapTo(HashSet()) { collectionItemKey(it) },
                onPickFolder = { folder ->
                    addToFolderForItem = null
                    onAddItemToFolder(targetItem, folder.id, folder.name)
                },
                onCreateFolderClick = {
                    addToFolderForItem = null
                    folderNameDialog = FolderNameDialogState.CreateAndAddItem(targetItem)
                },
                onDismiss = { addToFolderForItem = null }
            )
        }

        folderNameDialog?.let { dialogState ->
            CollectionFolderNameDialog(
                title = when (dialogState) {
                    is FolderNameDialogState.Rename -> tr("Ganti Nama Folder", "Rename Folder")
                    else -> tr("Folder Baru", "New Folder")
                },
                initialName = (dialogState as? FolderNameDialogState.Rename)?.folder?.name ?: "",
                confirmLabel = when (dialogState) {
                    is FolderNameDialogState.Rename -> tr("Simpan", "Save")
                    is FolderNameDialogState.Create -> tr("Buat Folder", "Create Folder")
                    else -> tr("Buat & Masukkan", "Create & Add")
                },
                onConfirm = { name ->
                    folderNameDialog = null
                    when (dialogState) {
                        is FolderNameDialogState.Create -> onCreateFolder(name)
                        is FolderNameDialogState.Rename -> onRenameFolder(dialogState.folder.id, name)
                        is FolderNameDialogState.CreateAndAddSelected -> onCreateFolderAndAddSelected(name)
                        is FolderNameDialogState.CreateAndAddItem -> onCreateFolderAndAddItem(dialogState.item, name)
                    }
                },
                onDismiss = { folderNameDialog = null }
            )
        }

        folderPendingDelete?.let { folder ->
            AlertDialog(
                onDismissRequest = { folderPendingDelete = null },
                shape = RoundedCornerShape(28.dp),
                containerColor = glass.dialogSurface,
                titleContentColor = glass.textPrimary,
                textContentColor = glass.textSecondary,
                title = { Text(tr("Hapus Folder '${folder.name}'?", "Delete Folder '${folder.name}'?")) },
                text = {
                    Text(
                        tr("Hanya foldernya yang dihapus. File di dalamnya tetap aman di perangkat dan di backup Telegram.", "Only the folder will be deleted. The files inside stay safe on the device and in the Telegram backup.")
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            folderPendingDelete = null
                            onDeleteFolder(folder.id)
                        },
                        modifier = Modifier.testTag("btn_confirm_delete_folder")
                    ) {
                        Text(tr("Hapus Folder", "Delete Folder"), color = glass.statusError)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { folderPendingDelete = null }) {
                        Text(tr("Batal", "Cancel"))
                    }
                }
            )
        }
}

@Composable
private fun CollectionScrollbarTrack(
    listState: LazyListState,
    totalCount: Int,
    bottomPadding: Dp = 115.dp
) {
    val glass = LocalLiquidGlassColors.current
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current
    var isThumbDragging by remember { mutableStateOf(false) }
    var dragProgress by remember { mutableStateOf<Float?>(null) }

    val listScrollProgress by remember(totalCount) {
        derivedStateOf {
            (listState.firstVisibleItemIndex.toFloat() / (totalCount - 1).coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
        }
    }
    val effectiveProgress = dragProgress ?: listScrollProgress

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxHeight()
            .padding(bottom = bottomPadding, top = 8.dp, start = 2.dp)
            .width(14.dp)
            .testTag("collection_scrollbar_track")
            .pointerInput(totalCount) {
                detectVerticalDragGestures(
                    onDragStart = {
                        isThumbDragging = true
                        val curIdx = listState.firstVisibleItemIndex
                        dragProgress = (curIdx.toFloat() / (totalCount - 1).coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                    },
                    onDragEnd = {
                        isThumbDragging = false
                        dragProgress = null
                    },
                    onDragCancel = {
                        isThumbDragging = false
                        dragProgress = null
                    },
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        val trackHeight = size.height.toFloat()
                        val thumbHeightPx = 42.dp.toPx()
                        val usableTrack = (trackHeight - thumbHeightPx).coerceAtLeast(1f)
                        val curIdx = listState.firstVisibleItemIndex
                        val fallbackP = (curIdx.toFloat() / (totalCount - 1).coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                        val prevP = dragProgress ?: fallbackP
                        val nextP = (prevP + dragAmount / usableTrack).coerceIn(0f, 1f)
                        dragProgress = nextP
                        val targetIndex = (nextP * (totalCount - 1)).toInt().coerceIn(0, totalCount - 1)
                        coroutineScope.launch {
                            listState.scrollToItem(targetIndex)
                        }
                    }
                )
            },
        contentAlignment = Alignment.TopEnd
    ) {
        val trackHeightPx = constraints.maxHeight.toFloat()
        val thumbHeightDp = 42.dp
        val thumbHeightPx = with(density) { thumbHeightDp.toPx() }
        val usableTrackPx = (trackHeightPx - thumbHeightPx).coerceAtLeast(1f)
        val thumbOffsetPx = effectiveProgress * usableTrackPx

        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .width(3.dp)
                .fillMaxHeight()
                .background(glass.divider, RoundedCornerShape(2.dp))
        )

        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .graphicsLayer { translationY = thumbOffsetPx }
                .size(width = 7.dp, height = thumbHeightDp)
                .clip(RoundedCornerShape(4.dp))
                .background(
                    if (isThumbDragging) glass.accentCyan else glass.accentCyan.copy(alpha = 0.65f)
                )
                .testTag("collection_scrollbar_thumb")
        )
    }
}

@Composable
private fun CollectionScrollbarTooltipOverlay(
    listState: LazyListState,
    flattenedRows: List<CollectionRowItem>,
    lowEndMode: Boolean,
    bottomPadding: Dp = 115.dp,
    modifier: Modifier = Modifier
) {
    val glass = LocalLiquidGlassColors.current
    val density = LocalDensity.current
    var isScrollActive by remember { mutableStateOf(false) }

    val isListScrolling by remember {
        derivedStateOf { listState.isScrollInProgress }
    }

    LaunchedEffect(isListScrolling) {
        if (isListScrolling) {
            isScrollActive = true
        } else {
            delay(1200L)
            isScrollActive = false
        }
    }

    val totalCount = flattenedRows.size
    val listScrollProgress by remember(totalCount) {
        derivedStateOf {
            (listState.firstVisibleItemIndex.toFloat() / (totalCount - 1).coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
        }
    }

    val currentVisibleDate by remember(flattenedRows) {
        derivedStateOf {
            val idx = listState.firstVisibleItemIndex.coerceIn(0, (flattenedRows.size - 1).coerceAtLeast(0))
            when (val row = flattenedRows.getOrNull(idx)) {
                is CollectionRowItem.DateHeader -> row.dateText
                is CollectionRowItem.GridRow -> row.dateLabel
                is CollectionRowItem.ListItem -> row.dateLabel
                null -> ""
            }
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxHeight()
            .padding(bottom = bottomPadding, top = 8.dp, end = 20.dp),
        contentAlignment = Alignment.TopEnd
    ) {
        val trackHeightPx = constraints.maxHeight.toFloat()
        val thumbHeightPx = with(density) { 42.dp.toPx() }
        val maxTooltipTopPx = with(density) { (maxHeight - 40.dp).coerceAtLeast(0.dp).toPx() }
        val usableTrackPx = (trackHeightPx - thumbHeightPx).coerceAtLeast(1f)
        val thumbOffsetPx = (listScrollProgress * usableTrackPx).coerceAtMost(maxTooltipTopPx)

        val showTooltip = isScrollActive && currentVisibleDate.isNotBlank()
        if (lowEndMode) {
            if (showTooltip) {
                Box(
                    modifier = Modifier
                        .graphicsLayer { translationY = thumbOffsetPx }
                        .align(Alignment.TopEnd)
                        .clip(TooltipShape12)
                        .background(glass.dialogSurface)
                        .border(1.dp, glass.accentCyan.copy(alpha = 0.50f), TooltipShape12)
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                        .testTag("scrollbar_date_tooltip")
                ) {
                    Text(
                        text = currentVisibleDate,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = glass.accentCyan,
                        maxLines = 1
                    )
                }
            }
        } else {
            AnimatedVisibility(
                visible = showTooltip,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .graphicsLayer { translationY = thumbOffsetPx }
                    .align(Alignment.TopEnd)
            ) {
                Box(
                    modifier = Modifier
                        .clip(TooltipShape12)
                        .background(glass.dialogSurface)
                        .border(1.dp, glass.accentCyan.copy(alpha = 0.50f), TooltipShape12)
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                        .testTag("scrollbar_date_tooltip")
                ) {
                    Text(
                        text = currentVisibleDate,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = glass.accentCyan,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusFilterChip(
    label: String,
    icon: ImageVector?,
    accentColor: Color,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val glass = LocalLiquidGlassColors.current
    Column(
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(horizontal = 2.dp, vertical = 6.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(accentColor)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (selected) glass.textPrimary else glass.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .width(22.dp)
                .height(2.dp)
                .clip(RoundedCornerShape(1.dp))
                .background(if (selected) accentColor else Color.Transparent)
        )
    }
}

/**
 * Lencana visual status backup pada item koleksi:
 * - SUDAH_BACKUP + lokal tersedia: Centang Hijau
 * - SUDAH_BACKUP + lokal terhapus (Hanya di Cloud): Awan Centang Cyan/Teal
 * - PROSES_BACKUP: Jam Oranye
 * - BELUM_BACKUP: Awan Backup Biru
 */
@Composable
fun BackupStatusCornerBadge(
    badgeState: CollectionBackupBadgeState,
    isCloudOnly: Boolean = false,
    modifier: Modifier = Modifier,
    testTag: String? = null
) {
    val (icon, badgeColor, contentDesc) = when (badgeState) {
        CollectionBackupBadgeState.SUDAH_BACKUP -> if (isCloudOnly) {
            Triple(
                Icons.Default.CloudDone,
                BadgeCloudOnlyColor,
                tr("Hanya di Cloud (Sudah di-backup, tidak ada di lokal)", "Cloud Only (Backed up, not on this device)")
            )
        } else {
            Triple(
                Icons.Default.CheckCircle,
                BadgeGreenColor,
                tr("Sudah di-backup (Tersedia di lokal & cloud)", "Backed up (Available locally & in the cloud)")
            )
        }
        CollectionBackupBadgeState.PROSES_BACKUP -> Triple(
            Icons.Default.Schedule,
            BadgeOrangeColor,
            tr("Sedang proses backup (Jam Oranye)", "Backup in progress (Orange Clock)")
        )
        CollectionBackupBadgeState.BELUM_BACKUP -> Triple(
            Icons.Default.CloudUpload,
            BadgeBlueColor,
            tr("Belum di-backup (Hanya di lokal)", "Not backed up (Local only)")
        )
    }

    Box(
        modifier = modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(BadgeDarkBgColor)
            .border(1.2.dp, badgeColor.copy(alpha = 0.85f), CircleShape)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDesc,
            tint = badgeColor,
            modifier = Modifier.size(17.dp)
        )
    }
}

/**
 * Komponen Sampul Visual (Cover Thumbnail) cerdas untuk halaman Koleksi:
 * 1. Mempertahankan sampul foto/video (`collection_covers`) secara permanen meskipun file asli di perangkat telah dihapus.
 * 2. Untuk video lokal, memuat frame thumbnail secara asinkron dengan Semaphore(3) agar scroll tetap ringan (tanpa ANR).
 * 3. Untuk item visual Hanya Cloud (Foto, Video, Musik), memuat sampul dari irisan kecil Telegram secara lazy dengan pembatalan otomatis saat scroll.
 */
@Composable
internal fun CollectionVisualCoverOrIcon(
    item: BackupItemEntity,
    descriptor: UniversalFileDescriptor,
    isPhoto: Boolean,
    isVideo: Boolean,
    isMusic: Boolean,
    isCloudOnly: Boolean,
    isCompactCard: Boolean,
    orchestrator: BackupAndRestoreOrchestrator,
    lowEndMode: Boolean,
    isPreviewBandwidthBusy: Boolean = false
) {
    val context = LocalContext.current
    val glass = LocalLiquidGlassColors.current
    val thumbDecodePx = if (lowEndMode) 192 else 256

    val isVisualMedia = isPhoto || isVideo || isMusic || descriptor.supportsVisualThumbnail
    val hasValidLocalScheme = item.sourceUri.startsWith("content://") || item.sourceUri.startsWith("file://")
    val canPreviewLocalUri = !isCloudOnly && (isPhoto || isVideo) && hasValidLocalScheme
    val canExtractLocalVisual = !isCloudOnly && isVisualMedia && hasValidLocalScheme
    val cacheKey = remember(item.id, item.sha256) {
        "${item.id}_${item.sha256}"
    }

    // Jangan pernah memanggil BitmapFactory.decodeFile atau ContentResolver di Main UI thread!
    var coverBitmap by remember(cacheKey) {
        mutableStateOf(CollectionCoverMemoryCache.get(cacheKey))
    }
    var localUriLoadFailed by remember(item.sourceUri, isCloudOnly) { mutableStateOf(false) }
    var isAutoFetchingPreview by remember(item.id, item.sourceUri, isCloudOnly) { mutableStateOf(false) }

    val imageRequest = remember(item.sourceUri, thumbDecodePx, isPhoto, canPreviewLocalUri, localUriLoadFailed) {
        if (isPhoto && canPreviewLocalUri && !localUriLoadFailed) {
            ImageRequest.Builder(context)
                .data(Uri.parse(item.sourceUri))
                .bitmapConfig(Bitmap.Config.RGB_565)
                .allowRgb565(true)
                .crossfade(false)
                .precision(Precision.INEXACT)
                .size(thumbDecodePx)
                .build()
        } else {
            null
        }
    }

    LaunchedEffect(
        item.id,
        item.sourceUri,
        item.status,
        item.sha256,
        isCloudOnly,
        localUriLoadFailed,
        lowEndMode,
        isPreviewBandwidthBusy
    ) {
        if (!isVisualMedia) return@LaunchedEffect

        // Jika gambar lokal bisa dimuat langsung oleh Coil (AsyncImage), tidak perlu IO sampul tambahan
        if (isPhoto && canPreviewLocalUri && !localUriLoadFailed) {
            return@LaunchedEffect
        }

        // Jika sudah ada di cache RAM, tidak perlu membuka disk/decoder sama sekali
        if (coverBitmap != null) {
            return@LaunchedEffect
        }

        // Tahan sebentar saat fling cepat agar sel yang segera terlepas tidak membuka disk/MediaMetadataRetriever
        delay(if (lowEndMode) 48L else 20L)

        // 1. Cek sampul permanen di disk (collection_covers) terlebih dahulu untuk Foto, Vidio, dan Musik
        val decodedFromDisk = withContext(Dispatchers.IO) {
            val cachedCover = orchestrator.getExistingPersistentCoverFile(item)
            if (cachedCover != null && cachedCover.exists() && cachedCover.length() > 0L) {
                runCatching {
                    decodeSampledBitmapFromPath(cachedCover.absolutePath, maxDim = thumbDecodePx)
                }.getOrNull()
            } else {
                null
            }
        }
        if (decodedFromDisk != null) {
            CollectionCoverMemoryCache.put(cacheKey, decodedFromDisk)
            coverBitmap = decodedFromDisk
            return@LaunchedEffect
        }

        // 2. Untuk video lokal yang masih tersedia, dekode frame thumbnail secara asinkron berbatas Semaphore
        if (isVideo && canPreviewLocalUri && !localUriLoadFailed) {
            val (rawVideoThumb, localMissing) = decodeLocalVideoThumbnail(context, item.sourceUri, maxDim = thumbDecodePx)
            if (rawVideoThumb != null) {
                val imgBmp = rawVideoThumb.asImageBitmap()
                CollectionCoverMemoryCache.put(cacheKey, imgBmp)
                coverBitmap = imgBmp
                if (item.collectionBadgeState == CollectionBackupBadgeState.SUDAH_BACKUP || item.sha256.isNotBlank()) {
                    withContext(Dispatchers.IO) {
                        runCatching { orchestrator.persistDecodedCoverBitmapIfMissing(item, rawVideoThumb) }
                    }
                }
                return@LaunchedEffect
            }
            if (localMissing) {
                localUriLoadFailed = true
            }
        }

        // 3. Ekstrak & simpan sampul dari file lokal (termasuk artwork album Musik & fallback Foto)
        //    atau dari cache pratinjau lengkap (collection_preview) untuk item video/musik/foto yang pernah diputar
        val hasCompletedPreviewCache = withContext(Dispatchers.IO) {
            orchestrator.getValidCompletedPreviewCacheFile(item) != null
        }
        if (canExtractLocalVisual || hasCompletedPreviewCache) {
            val extractedCoverBitmap = localCoverExtractSemaphore.withPermit {
                withContext(Dispatchers.IO) {
                    val savedCover = runCatching {
                        orchestrator.captureAndPersistCoverFromLocalOrCache(item)
                    }.getOrNull()
                    if (savedCover != null && savedCover.exists() && savedCover.length() > 0L) {
                        runCatching {
                            decodeSampledBitmapFromPath(savedCover.absolutePath, maxDim = thumbDecodePx)
                        }.getOrNull()
                    } else {
                        null
                    }
                }
            }
            if (extractedCoverBitmap != null) {
                CollectionCoverMemoryCache.put(cacheKey, extractedCoverBitmap)
                coverBitmap = extractedCoverBitmap
                return@LaunchedEffect
            }
        }

        // 4. Auto-fetch sampul Telegram secara lazy saat terlihat di layar (Foto, Vidio, dan Musik semua ukuran)
        val localPresent = canPreviewLocalUri && !localUriLoadFailed
        val shouldAutoFetchCover = !localPresent &&
            !isPreviewBandwidthBusy &&
            item.collectionBadgeState == CollectionBackupBadgeState.SUDAH_BACKUP &&
            (isPhoto || isVideo || isMusic || descriptor.supportsVisualThumbnail) &&
            !orchestrator.isRemoteCoverKnownUnavailable(item)

        if (!shouldAutoFetchCover) {
            return@LaunchedEffect
        }

        isAutoFetchingPreview = true
        val fetchedCoverBitmap = try {
            remoteCoverFetchSemaphore.withPermit {
                withContext(Dispatchers.IO) {
                    val ensuredCover = orchestrator.ensureCollectionCoverAndPreview(item)
                    if (ensuredCover != null && ensuredCover.exists() && ensuredCover.length() > 0L) {
                        runCatching {
                            decodeSampledBitmapFromPath(ensuredCover.absolutePath, maxDim = thumbDecodePx)
                        }.getOrNull()
                    } else {
                        null
                    }
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            null
        } finally {
            isAutoFetchingPreview = false
        }

        if (fetchedCoverBitmap != null) {
            CollectionCoverMemoryCache.put(cacheKey, fetchedCoverBitmap)
            coverBitmap = fetchedCoverBitmap
        }
    }

    val activeBitmap = coverBitmap
    when {
        activeBitmap != null -> {
            Image(
                bitmap = activeBitmap,
                contentDescription = item.displayName,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("cover_image_${item.id}"),
                contentScale = ContentScale.Crop
            )
        }

        imageRequest != null -> {
            AsyncImage(
                model = imageRequest,
                contentDescription = item.displayName,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("cover_image_${item.id}"),
                contentScale = ContentScale.Crop,
                onError = { localUriLoadFailed = true }
            )
        }

        isVisualMedia && isAutoFetchingPreview -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(6.dp)
                    .testTag("auto_fetching_cover_${item.id}"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(if (isCompactCard) 18.dp else 24.dp),
                    strokeWidth = 2.dp,
                    color = glass.accentCyan
                )
                if (!isCompactCard) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = com.example.ui.tr("Memuat sampul...", "Loading cover..."),
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.textPrimary,
                        maxLines = 1
                    )
                }
            }
        }

        else -> {
            if (descriptor.formatFamily == UniversalFormatFamily.VIDEO) {
                // Untuk video tanpa thumbnail tersimpan, tampilkan label format di pojok tanpa ikon Play ganda
                // karena GalleryGridTile dan CollectionItemCard sudah menampilkan tombol Play di tengah.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(Color(0xFF0F172A), Color(0xFF1E293B), Color(0xFF0C4A6E))
                            )
                        )
                        .padding(if (isCompactCard) 4.dp else 8.dp)
                ) {
                    Text(
                        text = descriptor.badgeText,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = glass.accentCyan,
                        maxLines = 1,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .clip(BadgeCloudShape8)
                            .background(BadgeDarkBgColor)
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }
            } else {
                val icon = when (descriptor.formatFamily) {
                    UniversalFormatFamily.PHOTO -> Icons.Default.Image
                    UniversalFormatFamily.VIDEO -> Icons.Default.PlayCircleFilled
                    UniversalFormatFamily.AUDIO -> Icons.Default.AudioFile
                    UniversalFormatFamily.DOCUMENT -> Icons.Default.Description
                    UniversalFormatFamily.ARCHIVE -> Icons.Default.FolderZip
                    UniversalFormatFamily.CODE_CONFIG -> Icons.Default.Code
                    UniversalFormatFamily.APP_PACKAGE -> Icons.Default.Android
                    UniversalFormatFamily.DATABASE -> Icons.Default.Storage
                    UniversalFormatFamily.UNKNOWN_BINARY -> Icons.AutoMirrored.Filled.InsertDriveFile
                }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(if (isCompactCard) 4.dp else 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = descriptor.formatFamily.displayLabel,
                        tint = glass.accentCyan,
                        modifier = Modifier.size(if (isCompactCard) 22.dp else 30.dp)
                    )
                    Spacer(modifier = Modifier.height(if (isCompactCard) 2.dp else 4.dp))
                    Text(
                        text = descriptor.badgeText,
                        style = if (isCompactCard) {
                            MaterialTheme.typography.labelMedium
                        } else {
                            MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                        },
                        color = glass.textPrimary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GalleryGridTile(
    cell: PreparedCollectionCell,
    orchestrator: BackupAndRestoreOrchestrator,
    lowEndMode: Boolean,
    isPreviewBandwidthBusy: Boolean = false,
    isMultiSelectMode: Boolean = false,
    isSelected: Boolean = false,
    onToggleSelection: (BackupItemEntity) -> Unit = {},
    onEnterMultiSelect: (BackupItemEntity) -> Unit = {},
    onClick: (BackupItemEntity) -> Unit,
    onRestoreClick: (BackupItemEntity) -> Unit,
    onRestoreAgainClick: (BackupItemEntity) -> Unit = onRestoreClick,
    restoreUiStatesFlow: StateFlow<Map<String, RestoreSessionState>> =
        MutableStateFlow(emptyMap()),
    activeTransfersFlow: StateFlow<Map<String, ActiveTransferProgress>> =
        MutableStateFlow(emptyMap()),
    onBackupNowClick: (BackupItemEntity) -> Unit,
    onOpenExternalClick: (BackupItemEntity) -> Unit,
    onViewDetailClick: (BackupItemEntity) -> Unit,
    onDeleteClick: (BackupItemEntity) -> Unit,
    isFavorite: Boolean = false,
    isInOpenFolder: Boolean = false,
    onToggleFavorite: (BackupItemEntity) -> Unit = {},
    onAddToFolderClick: (BackupItemEntity) -> Unit = {},
    onRemoveFromFolderClick: (BackupItemEntity) -> Unit = {},
    onHideItem: (BackupItemEntity) -> Unit = {}
) {
    val glass = LocalLiquidGlassColors.current
    val item = cell.item
    val isCloudOnly = cell.isCloudOnly
    val badgeState = cell.badgeState
    var optionsMenuExpanded by remember(item.id) { mutableStateOf(false) }

    val borderColor = if (isMultiSelectMode && isSelected) {
        glass.accentCyan
    } else {
        when (badgeState) {
            CollectionBackupBadgeState.SUDAH_BACKUP -> if (isCloudOnly) {
                BadgeCloudOnlyColor.copy(alpha = 0.55f)
            } else {
                BadgeGreenColor.copy(alpha = 0.45f)
            }
            CollectionBackupBadgeState.PROSES_BACKUP -> BadgeOrangeColor.copy(alpha = 0.55f)
            CollectionBackupBadgeState.BELUM_BACKUP -> glass.glassBorderTop
        }
    }
    val borderWidth = if (isMultiSelectMode && isSelected) 2.2.dp else 1.dp

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .frostedGlassSurface(
                shape = TileShape16,
                tint = glass.glassSurfaceElevated,
                shadowElevation = 2.dp,
                highlight = borderColor,
                highlightBottom = borderColor.copy(alpha = borderColor.alpha * 0.5f),
                borderWidth = borderWidth
            )
            .combinedClickable(
                onClick = {
                    if (isMultiSelectMode) {
                        onToggleSelection(item)
                    } else {
                        onClick(item)
                    }
                },
                onLongClick = {
                    if (isMultiSelectMode) {
                        onToggleSelection(item)
                    } else {
                        optionsMenuExpanded = true
                    }
                }
            )
            .testTag("catalog_item_${item.id}")
    ) {
        CollectionVisualCoverOrIcon(
            item = item,
            descriptor = cell.descriptor,
            isPhoto = cell.isPhoto,
            isVideo = cell.isVideo,
            isMusic = cell.isMusic,
            isCloudOnly = isCloudOnly,
            isCompactCard = false,
            orchestrator = orchestrator,
            lowEndMode = lowEndMode,
            isPreviewBandwidthBusy = isPreviewBandwidthBusy
        )

        if (isMultiSelectMode && isSelected) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(glass.accentCyan.copy(alpha = 0.16f))
            )
        }

        // Indikator Play di tengah untuk Video atau Musik
        if (cell.isVideo || cell.isMusic) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(34.dp)
                    .moreButtonGlass(),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (cell.isMusic) Icons.Default.AudioFile else Icons.Default.PlayArrow,
                    contentDescription = if (cell.isMusic) tr("Putar Musik", "Play Music") else tr("Putar Vidio", "Play Video"),
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // Grid bersih: tanpa nama file/ukuran. Menu tetap bisa dibuka
        // lewat tekan lama (combinedClickable) atau tombol titik tiga kecil.
        if (!isMultiSelectMode) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(4.dp)
            ) {
                GlassMoreButton(
                    sizeDp = 26,
                    iconSizeDp = 14,
                    contentDescription = tr("Opsi File", "File Options"),
                    testTag = "btn_more_${item.id}",
                    onClick = { optionsMenuExpanded = true }
                )
                if (optionsMenuExpanded) {
                    CollectionItemDropdownMenu(
                        expanded = true,
                        onDismiss = { optionsMenuExpanded = false },
                        item = item,
                        isPhoto = cell.isPhoto,
                        isVideo = cell.isVideo,
                        isMusic = cell.isMusic,
                        badgeState = badgeState,
                        onOpenPrimary = { onClick(item) },
                        onEnterMultiSelectClick = { onEnterMultiSelect(item) },
                        onRestoreClick = { onRestoreClick(item) },
                        onRestoreAgainClick = { onRestoreAgainClick(item) },
                        isCloudOnly = isCloudOnly,
                        restoreUiStatesFlow = restoreUiStatesFlow,
                        activeTransfersFlow = activeTransfersFlow,
                        onBackupNowClick = { onBackupNowClick(item) },
                        onOpenExternalClick = { onOpenExternalClick(item) },
                        onViewDetailClick = { onViewDetailClick(item) },
                        onDeleteClick = { onDeleteClick(item) },
                        isFavorite = isFavorite,
                        isInOpenFolder = isInOpenFolder,
                        onToggleFavoriteClick = { onToggleFavorite(item) },
                        onAddToFolderClick = { onAddToFolderClick(item) },
                        onRemoveFromFolderClick = { onRemoveFromFolderClick(item) },
                        onHideItemClick = { onHideItem(item) }
                    )
                }
            }
        }

        // Lencana eksplisit di pojok kiri atas jika file sudah tidak ada di perangkat lokal ("Hanya Cloud")
        if (isCloudOnly && !isMultiSelectMode) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(5.dp)
                    .clip(BadgeCloudShape8)
                    .background(CloudBadgeBgColor)
                    .border(1.dp, BadgeCloudOnlyColor.copy(alpha = 0.65f), BadgeCloudShape8)
                    .padding(horizontal = 5.dp, vertical = 2.dp)
                    .testTag("badge_cover_preserved_${item.id}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CloudDone,
                    contentDescription = tr("Hanya di Cloud", "Cloud Only"),
                    tint = BadgeCloudOnlyColor,
                    modifier = Modifier.size(11.dp)
                )
                Text(
                    text = "Cloud",
                    style = MaterialTheme.typography.labelSmall,
                    color = BadgeCloudOnlyColor
                )
            }
        }

        if (isMultiSelectMode) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(if (isSelected) glass.accentCyan else BadgeDarkBgColor)
                    .border(
                        width = 1.5.dp,
                        color = if (isSelected) glass.accentCyan else Color.White.copy(alpha = 0.75f),
                        shape = CircleShape
                    )
                    .testTag("select_indicator_${item.id}"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isSelected) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                    contentDescription = if (isSelected) tr("Terpilih", "Selected") else tr("Belum dipilih", "Not selected"),
                    tint = if (isSelected) Color(0xFF061224) else Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // Lencana Status Backup di Pojok Kanan Atas:
        // Centang Hijau (Lokal + Cloud), Awan Cyan (Hanya Cloud), Jam Oranye (Proses), Awan Biru (Belum Backup)
        BackupStatusCornerBadge(
            badgeState = badgeState,
            isCloudOnly = isCloudOnly,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp),
            testTag = "badge_status_${item.id}"
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CollectionItemCard(
    cell: PreparedCollectionCell,
    formattedTime: String,
    orchestrator: BackupAndRestoreOrchestrator,
    lowEndMode: Boolean,
    isPreviewBandwidthBusy: Boolean = false,
    isMultiSelectMode: Boolean = false,
    isSelected: Boolean = false,
    onToggleSelection: (BackupItemEntity) -> Unit = {},
    onEnterMultiSelect: (BackupItemEntity) -> Unit = {},
    onClick: (BackupItemEntity) -> Unit,
    onRestoreClick: (BackupItemEntity) -> Unit,
    onRestoreAgainClick: (BackupItemEntity) -> Unit = onRestoreClick,
    restoreUiStatesFlow: StateFlow<Map<String, RestoreSessionState>> =
        MutableStateFlow(emptyMap()),
    activeTransfersFlow: StateFlow<Map<String, ActiveTransferProgress>> =
        MutableStateFlow(emptyMap()),
    onBackupNowClick: (BackupItemEntity) -> Unit,
    onOpenExternalClick: (BackupItemEntity) -> Unit,
    onViewDetailClick: (BackupItemEntity) -> Unit,
    onDeleteClick: (BackupItemEntity) -> Unit,
    isFavorite: Boolean = false,
    isInOpenFolder: Boolean = false,
    onToggleFavorite: (BackupItemEntity) -> Unit = {},
    onAddToFolderClick: (BackupItemEntity) -> Unit = {},
    onRemoveFromFolderClick: (BackupItemEntity) -> Unit = {},
    onHideItem: (BackupItemEntity) -> Unit = {}
) {
    val glass = LocalLiquidGlassColors.current
    val item = cell.item
    val isCloudOnly = cell.isCloudOnly
    val badgeState = cell.badgeState
    val descriptor = cell.descriptor
    var optionsMenuExpanded by remember(item.id) { mutableStateOf(false) }

    Box {
        LiquidGlassCard(
            accentGlow = if (isMultiSelectMode && isSelected) glass.accentCyan else null,
            onClick = {
                if (isMultiSelectMode) {
                    onToggleSelection(item)
                } else {
                    onClick(item)
                }
            },
            onLongClick = {
                if (isMultiSelectMode) {
                    onToggleSelection(item)
                } else {
                    optionsMenuExpanded = true
                }
            },
            modifier = Modifier.testTag("catalog_item_${item.id}")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isMultiSelectMode) {
                    Box(
                        modifier = Modifier
                            .padding(end = 10.dp)
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(if (isSelected) glass.accentCyan else glass.glassSurface)
                            .border(
                                width = 1.5.dp,
                                color = if (isSelected) glass.accentCyan else glass.textSecondary,
                                shape = CircleShape
                            )
                            .testTag("select_checkbox_${item.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isSelected) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                            contentDescription = if (isSelected) tr("Terpilih", "Selected") else tr("Belum dipilih", "Not selected"),
                            tint = if (isSelected) Color(0xFF061224) else glass.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Thumbnail + Pojok Status Badge
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(ThumbShape14)
                        .background(glass.glassSurfaceElevated),
                    contentAlignment = Alignment.Center
                ) {
                    CollectionVisualCoverOrIcon(
                        item = item,
                        descriptor = descriptor,
                        isPhoto = cell.isPhoto,
                        isVideo = cell.isVideo,
                        isMusic = cell.isMusic,
                        isCloudOnly = isCloudOnly,
                        isCompactCard = true,
                        orchestrator = orchestrator,
                        lowEndMode = lowEndMode,
                        isPreviewBandwidthBusy = isPreviewBandwidthBusy
                    )
                    if (cell.isVideo || cell.isMusic) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .moreButtonGlass(),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (cell.isMusic) Icons.Default.AudioFile else Icons.Default.PlayArrow,
                                contentDescription = if (cell.isMusic) tr("Putar Musik", "Play Music") else tr("Putar Vidio", "Play Video"),
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    BackupStatusCornerBadge(
                        badgeState = badgeState,
                        isCloudOnly = isCloudOnly,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(2.dp)
                            .size(22.dp),
                        testTag = "badge_status_${item.id}"
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = glass.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "${cell.formattedSize} • ${descriptor.badgeText} • $formattedTime",
                        style = MaterialTheme.typography.bodyMedium,
                        color = glass.textSecondary
                    )
                    Spacer(modifier = Modifier.height(5.dp))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Pill Status Utama: Lokal + Cloud / Hanya di Cloud / Proses / Belum Backup
                        when (badgeState) {
                            CollectionBackupBadgeState.SUDAH_BACKUP -> {
                                if (isCloudOnly) {
                                    LiquidStatusPill(
                                        text = com.example.ui.tr("Hanya di Cloud", "Cloud Only"),
                                        color = glass.badgeCloudOnly,
                                        icon = Icons.Default.CloudDone
                                    )
                                } else {
                                    LiquidStatusPill(
                                        text = com.example.ui.tr("Lokal + Cloud", "Local + Cloud"),
                                        color = glass.statusSuccess,
                                        icon = Icons.Default.CheckCircle
                                    )
                                }
                            }
                            CollectionBackupBadgeState.PROSES_BACKUP -> {
                                LiquidStatusPill(
                                    text = com.example.ui.tr("Proses Backup", "Backing Up"),
                                    color = glass.statusWarning,
                                    icon = Icons.Default.Schedule
                                )
                            }
                            CollectionBackupBadgeState.BELUM_BACKUP -> {
                                LiquidStatusPill(
                                    text = com.example.ui.tr("Lokal (Belum Backup)", "Local (Not Backed Up)"),
                                    color = glass.badgeInfo,
                                    icon = Icons.Default.CloudUpload
                                )
                            }
                        }

                        LiquidStatusPill(
                            text = when {
                                cell.isPhoto -> tr("Lihat Foto", "View Photo")
                                cell.isVideo -> tr("Putar Vidio", "Play Video")
                                cell.isMusic -> tr("Putar Musik", "Play Music")
                                else -> tr("Buka File", "Open File")
                            },
                            color = glass.accentCyan,
                            icon = when {
                                cell.isPhoto -> Icons.Default.Visibility
                                cell.isVideo -> Icons.Default.PlayArrow
                                cell.isMusic -> Icons.Default.AudioFile
                                else -> Icons.AutoMirrored.Filled.OpenInNew
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.width(4.dp))

                // Tombol titik 3 (MoreVert) untuk opsi pengunduhan, backup sekarang, buka aplikasi pihak ke-3, rincian, dan hapus file.
                // Kaca yang sama dengan grid/folder supaya konsisten; ukuran 36dp
                // tetap rapi di kartu list (sebelumnya ikon polos tanpa latar).
                if (!isMultiSelectMode) {
                    Box {
                            GlassMoreButton(
                            sizeDp = 36,
                        iconSizeDp = 18,
                        contentDescription = tr("Opsi Koleksi & Pengunduhan", "Collection & Download Options"),
                        testTag = "btn_more_${item.id}",
                        onClick = { optionsMenuExpanded = true }
                    )

                        if (optionsMenuExpanded) {
                            CollectionItemDropdownMenu(
                                expanded = true,
                                onDismiss = { optionsMenuExpanded = false },
                                item = item,
                                isPhoto = cell.isPhoto,
                                isVideo = cell.isVideo,
                                isMusic = cell.isMusic,
                                badgeState = badgeState,
                                onOpenPrimary = { onClick(item) },
                                onEnterMultiSelectClick = { onEnterMultiSelect(item) },
                                onRestoreClick = { onRestoreClick(item) },
                                onRestoreAgainClick = { onRestoreAgainClick(item) },
                                isCloudOnly = isCloudOnly,
                                restoreUiStatesFlow = restoreUiStatesFlow,
                                activeTransfersFlow = activeTransfersFlow,
                                onBackupNowClick = { onBackupNowClick(item) },
                                onOpenExternalClick = { onOpenExternalClick(item) },
                                onViewDetailClick = { onViewDetailClick(item) },
                                onDeleteClick = { onDeleteClick(item) },
                                isFavorite = isFavorite,
                                isInOpenFolder = isInOpenFolder,
                                onToggleFavoriteClick = { onToggleFavorite(item) },
                                onAddToFolderClick = { onAddToFolderClick(item) },
                                onRemoveFromFolderClick = { onRemoveFromFolderClick(item) },
                        onHideItemClick = { onHideItem(item) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CollectionItemDropdownMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    item: BackupItemEntity,
    isPhoto: Boolean,
    isVideo: Boolean,
    isMusic: Boolean,
    badgeState: CollectionBackupBadgeState,
    onOpenPrimary: () -> Unit,
    onEnterMultiSelectClick: () -> Unit = {},
    onRestoreClick: () -> Unit,
    onRestoreAgainClick: () -> Unit = onRestoreClick,
    isCloudOnly: Boolean = false,
    restoreUiStatesFlow: StateFlow<Map<String, RestoreSessionState>> =
        MutableStateFlow(emptyMap()),
    activeTransfersFlow: StateFlow<Map<String, ActiveTransferProgress>> =
        MutableStateFlow(emptyMap()),
    onBackupNowClick: () -> Unit,
    onOpenExternalClick: () -> Unit,
    onViewDetailClick: () -> Unit,
    onDeleteClick: () -> Unit,
    isFavorite: Boolean = false,
    isInOpenFolder: Boolean = false,
    onToggleFavoriteClick: () -> Unit = {},
    onAddToFolderClick: () -> Unit = {},
    onRemoveFromFolderClick: () -> Unit = {},
    onHideItemClick: () -> Unit = {}
) {
    val glass = LocalLiquidGlassColors.current
    // Collect tanpa syarat di puncak: hook tidak boleh di dalam cabang.
    val restoreUiStates by restoreUiStatesFlow.collectAsStateWithLifecycle()
    val activeTransfers by activeTransfersFlow.collectAsStateWithLifecycle()
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = glass.dialogSurface,
        shadowElevation = 16.dp,
        border = BorderStroke(1.dp, glass.glassBorderTop)
    ) {
        DropdownMenuItem(
            text = {
                Text(
                    when {
                        isPhoto -> tr("Lihat Foto di Aplikasi", "View Photo in App")
                        isVideo -> tr("Putar Vidio di Aplikasi", "Play Video in App")
                        isMusic -> tr("Putar Musik di Aplikasi", "Play Music in App")
                        else -> tr("Buka dengan Aplikasi Pihak ke-3", "Open with Third-Party App")
                    }
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = when {
                        isPhoto -> Icons.Default.Visibility
                        isVideo -> Icons.Default.PlayCircleFilled
                        isMusic -> Icons.Default.AudioFile
                        else -> Icons.AutoMirrored.Filled.OpenInNew
                    },
                    contentDescription = null,
                    tint = glass.accentCyan
                )
            },
            onClick = {
                onDismiss()
                onOpenPrimary()
            },
            modifier = Modifier.testTag("menu_open_${item.id}")
        )

        DropdownMenuItem(
            text = { Text(if (isFavorite) tr("Hapus dari Love", "Remove from Love") else tr("Tandai Love", "Mark as Love")) },
            leadingIcon = {
                Icon(
                    imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = null,
                    tint = Color(0xFFF472B6)
                )
            },
            onClick = {
                onDismiss()
                onToggleFavoriteClick()
            },
            modifier = Modifier.testTag("menu_toggle_love_${item.id}")
        )

        DropdownMenuItem(
            text = { Text(tr("Sembunyikan", "Hide")) },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.VisibilityOff,
                    contentDescription = null,
                    tint = glass.textSecondary
                )
            },
            onClick = {
                onDismiss()
                onHideItemClick()
            },
            modifier = Modifier.testTag("menu_hide_${item.id}")
        )

        DropdownMenuItem(
            text = { Text(tr("Masukkan ke Folder...", "Add to Folder...")) },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.CreateNewFolder,
                    contentDescription = null,
                    tint = glass.accentCyan
                )
            },
            onClick = {
                onDismiss()
                onAddToFolderClick()
            },
            modifier = Modifier.testTag("menu_add_to_folder_${item.id}")
        )

        if (isInOpenFolder) {
            DropdownMenuItem(
                text = { Text(tr("Keluarkan dari Folder Ini", "Remove from This Folder")) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.FolderOpen,
                        contentDescription = null,
                        tint = glass.statusWarning
                    )
                },
                onClick = {
                    onDismiss()
                    onRemoveFromFolderClick()
                },
                modifier = Modifier.testTag("menu_remove_from_folder_${item.id}")
            )
        }

        DropdownMenuItem(
            text = { Text(tr("Pilih Banyak File", "Select Multiple Files")) },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Checklist,
                    contentDescription = tr("Pilih Banyak File", "Select Multiple Files"),
                    tint = glass.accentCyan
                )
            },
            onClick = {
                onDismiss()
                onEnterMultiSelectClick()
            },
            modifier = Modifier.testTag("menu_multi_select_${item.id}")
        )

        if (badgeState == CollectionBackupBadgeState.BELUM_BACKUP) {
            DropdownMenuItem(
                text = { Text(tr("Cadangkan Sekarang ke Telegram", "Back Up to Telegram Now")) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.CloudUpload,
                        contentDescription = null,
                        tint = glass.badgeInfo
                    )
                },
                onClick = {
                    onDismiss()
                    onBackupNowClick()
                },
                modifier = Modifier.testTag("menu_backup_now_${item.id}")
            )
        }

        if (badgeState == CollectionBackupBadgeState.SUDAH_BACKUP) {
            val sessionState = restoreUiStates[
                restoreDedupeKey(item.sha256, item.sizeBytes, item.displayName, item.id)
            ]
            val activeProgress = activeTransfers.values.firstOrNull {
                it.operationType == TransferOperationType.RESTORE &&
                    (it.itemId == item.id || it.requestedItemId == item.id)
            }?.let { progress ->
                RestoreActiveProgress(
                    phase = when (progress.restorePhase) {
                        "QUEUED" -> RestorePhase.QUEUED
                        "ASSEMBLING" -> RestorePhase.ASSEMBLING
                        "VERIFYING" -> RestorePhase.VERIFYING
                        "SAVING" -> RestorePhase.SAVING
                        else -> RestorePhase.DOWNLOADING
                    },
                    pct = progress.accurateProgressPercent,
                    requestedItemId = progress.requestedItemId,
                    itemId = progress.itemId
                )
            }
            val downloadState = deriveDownloadButtonState(
                sessionState = sessionState,
                activeProgress = activeProgress,
                itemId = item.id,
                statusRestored = item.status == JobStatus.RESTORED.name,
                restoredPathExists = !item.restoredPath.isNullOrBlank(),
                isCloudOnly = isCloudOnly,
                hasLocalOriginal = item.sourceUri.isNotBlank() &&
                    !item.sourceUri.startsWith("deleted_local://"),
                nowMs = System.currentTimeMillis(),
                savedExpiryMs = 2_500L
            )
            val alreadyOnDevice = downloadState == DownloadButtonState.AlreadyOnDevice ||
                downloadState == DownloadButtonState.Saved
            DropdownMenuItem(
                text = {
                    Text(
                        if (alreadyOnDevice) {
                            tr("Unduh Lagi File Asli", "Download Original Again")
                        } else {
                            downloadButtonLabel(
                                downloadState,
                                tr("Unduh / Simpan File Asli ke Perangkat", "Download / Save Original File to Device")
                            )
                        }
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.CloudDownload,
                        contentDescription = null,
                        tint = BadgeGreenColor
                    )
                },
                enabled = downloadState == DownloadButtonState.AlreadyOnDevice || downloadState.enabled,
                onClick = {
                    onDismiss()
                    if (alreadyOnDevice) onRestoreAgainClick() else onRestoreClick()
                },
                modifier = Modifier.testTag("btn_restore_${item.id}")
            )
        }

        if (isPhoto || isVideo || isMusic) {
            DropdownMenuItem(
                text = { Text(tr("Buka dengan Aplikasi Pihak ke-3", "Open with Third-Party App")) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = null,
                        tint = glass.accentViolet
                    )
                },
                onClick = {
                    onDismiss()
                    onOpenExternalClick()
                },
                modifier = Modifier.testTag("menu_external_${item.id}")
            )
        }

        HorizontalDivider()

        DropdownMenuItem(
            text = { Text(tr("Rincian Status & SHA-256", "Status & SHA-256 Details")) },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = null,
                    tint = glass.textSecondary
                )
            },
            onClick = {
                onDismiss()
                onViewDetailClick()
            },
            modifier = Modifier.testTag("menu_detail_${item.id}")
        )

        DropdownMenuItem(
            text = {
                Text(
                    text = tr("Hapus File...", "Delete File..."),
                    color = glass.statusError,
                    fontWeight = FontWeight.SemiBold
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = tr("Hapus File", "Delete File"),
                    tint = glass.statusError
                )
            },
            onClick = {
                onDismiss()
                onDeleteClick()
            },
            modifier = Modifier.testTag("menu_delete_${item.id}")
        )
    }
}

// ---------------------------------------------------------------------------
// v1.5.0-beta.1: Love + folder custom Koleksi
// Folder hanya pengelompokan di dalam aplikasi (album/playlist): file asli
// dan backup tidak berubah, satu file boleh masuk ke banyak folder.
// ---------------------------------------------------------------------------

private sealed class FolderNameDialogState {
    data object Create : FolderNameDialogState()
    data class Rename(val folder: CollectionFolderEntity) : FolderNameDialogState()
    data object CreateAndAddSelected : FolderNameDialogState()
    data class CreateAndAddItem(val item: BackupItemEntity) : FolderNameDialogState()
}

@Composable
private fun CollectionFolderList(
    folders: List<CollectionFolderEntity>,
    folderMemberships: Map<Long, Set<String>>,
    items: List<BackupItemEntity>,
    missingLocalItemIds: Set<String>,
    orchestrator: BackupAndRestoreOrchestrator,
    lowEndMode: Boolean,
    isPreviewBandwidthBusy: Boolean,
    searchQuery: String,
    bottomContentPadding: Dp,
    onOpenFolder: (CollectionFolderEntity) -> Unit,
    onCreateFolderClick: () -> Unit,
    onRenameFolderClick: (CollectionFolderEntity) -> Unit,
    onDeleteFolderClick: (CollectionFolderEntity) -> Unit
) {
    val glass = LocalLiquidGlassColors.current
    val context = LocalContext.current
    val visibleFolders = if (searchQuery.isBlank()) folders else
        folders.filter { it.name.contains(searchQuery.trim(), ignoreCase = true) }
    // Sampul custom per folder (itemKey) di SharedPreferences, tanpa migrasi DB.
    val coverPrefs = remember(context) {
        context.getSharedPreferences("keepbox_folder_covers", Context.MODE_PRIVATE)
    }
    var customCovers by remember {
        mutableStateOf(
            coverPrefs.all.entries.mapNotNull { (k, v) ->
                (k.toLongOrNull() to (v as? String)).let { if (it.first != null && it.second != null) it.first!! to it.second!! else null }
            }.toMap()
        )
    }
    var coverPickerFolder by remember { mutableStateOf<CollectionFolderEntity?>(null) }
    val itemsByKey = remember(items) { items.associateBy { collectionItemKey(it) } }

    val coverItemsByFolder = remember(items, folderMemberships, customCovers, folders) {
        folders.associate { folder ->
            val keys = folderMemberships[folder.id].orEmpty()
            val custom = customCovers[folder.id]
                ?.takeIf { it in keys }?.let { itemsByKey[it] }
            folder.id to (custom ?: items.firstOrNull { item ->
                collectionItemKey(item) in keys &&
                    (item.category == "PHOTO" || item.category == "VIDEO" || item.category == "MUSIC")
            } ?: items.firstOrNull { collectionItemKey(it) in keys })
        }
    }
    fun coverItemFor(folder: CollectionFolderEntity): BackupItemEntity? = coverItemsByFolder[folder.id]

    coverPickerFolder?.let { folder ->
        val keys = folderMemberships[folder.id].orEmpty()
        val candidates = items.filter { collectionItemKey(it) in keys }
        AlertDialog(
            onDismissRequest = { coverPickerFolder = null },
            shape = RoundedCornerShape(28.dp),
            containerColor = glass.dialogSurface,
            titleContentColor = glass.textPrimary,
            textContentColor = glass.textSecondary,
            title = { Text(tr("Sampul Folder ${folder.name}", "Cover for Folder ${folder.name}")) },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 380.dp)) {
                    item {
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            .clickable {
                                coverPrefs.edit().remove(folder.id.toString()).apply()
                                customCovers = customCovers - folder.id
                                coverPickerFolder = null
                            }.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Folder, contentDescription = null, tint = glass.accentCyan)
                        Spacer(Modifier.width(10.dp))
                        Text(tr("Sampul Otomatis (item teratas)", "Automatic Cover (top item)"), color = glass.textPrimary)
                    }
                    }
                    items(candidates, key = { it.id }) { item ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    val key = collectionItemKey(item)
                                    coverPrefs.edit().putString(folder.id.toString(), key).apply()
                                    customCovers = customCovers + (folder.id to key)
                                    coverPickerFolder = null
                                }.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp))
                                    .background(glass.glassSurfaceElevated),
                                contentAlignment = Alignment.Center
                            ) {
                                val descriptor = UniversalFileFormatResolver.resolve(item.displayName, item.mimeType)
                                CollectionVisualCoverOrIcon(
                                    item = item, descriptor = descriptor,
                                    isPhoto = item.category == "PHOTO",
                                    isVideo = item.category == "VIDEO",
                                    isMusic = item.category == "MUSIC",
                                    isCloudOnly = isCloudOnlyBadge(
                                        isMissingLocal = item.id in missingLocalItemIds,
                                        sourceUri = item.sourceUri,
                                        restoredPath = item.restoredPath
                                    ),
                                    isCompactCard = true, orchestrator = orchestrator,
                                    lowEndMode = lowEndMode,
                                    isPreviewBandwidthBusy = isPreviewBandwidthBusy
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(
                                item.displayName, color = glass.textPrimary, maxLines = 1,
                                overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { coverPickerFolder = null }) { Text(tr("Tutup", "Close")) }
            }
        )
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize().testTag("collection_folder_list"),
        contentPadding = PaddingValues(bottom = bottomContentPadding),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "create_folder", span = { GridItemSpan(maxLineSpan) }) {
            LiquidGlassCard(
                onClick = onCreateFolderClick,
                modifier = Modifier.fillMaxWidth().testTag("btn_create_folder")
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CreateNewFolder, contentDescription = null,
                        tint = glass.accentCyan, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(tr("Buat Folder Baru", "Create New Folder"),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = glass.textPrimary)
                        Text(tr("Album foto/video atau playlist musik, namanya bebas", "Photo/video album or music playlist, name it anything"),
                            style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
                    }
                }
            }
        }
        if (visibleFolders.isEmpty()) {
            item(key = "folder_empty", span = { GridItemSpan(maxLineSpan) }) {
                LiquidGlassCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.Folder, contentDescription = null,
                            tint = glass.accentCyan, modifier = Modifier.size(44.dp))
                        Spacer(Modifier.height(10.dp))
                        Text(
                            if (searchQuery.isBlank()) tr("Belum Ada Folder", "No Folders Yet") else tr("Tidak Ada Folder yang Cocok", "No Matching Folders"),
                            style = MaterialTheme.typography.titleLarge, color = glass.textPrimary,
                            textAlign = TextAlign.Center)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            tr("Buat folder untuk merapikan foto, video, dan musik. Isi folder lewat Pilih Banyak File, lalu ketuk ikon folder di atas. Satu file boleh masuk ke banyak folder, dan file aslinya tidak dipindah.", "Create folders to organize photos, videos, and music. Fill them via Select Multiple Files, then tap the folder icon above. One file can be in many folders, and the original file is not moved."),
                            style = MaterialTheme.typography.bodyMedium, color = glass.textSecondary,
                            textAlign = TextAlign.Center)
                    }
                }
            }
        }
        gridItems(visibleFolders, key = { "folder_${it.id}" }) { folder ->
            var menuExpanded by remember(folder.id) { mutableStateOf(false) }
            // Hitungan hanya anggota yang terlihat: file tersembunyi
            // tidak ikut terhitung (items sudah tersaring gerbang merge).
            val itemCount = folderMemberships[folder.id].orEmpty()
                .count { it in itemsByKey }
            val coverItem = coverItemFor(folder)
            // Tanpa clip di Column luar: clip RoundedCornerShape(18.dp) di sini
            // memotong glyph kiri-bawah teks jumlah item (baris terbawah tile,
            // mis. "127 item" tampil "'27 item"). Sampul di bawah tetap ter-clip sendiri.
            Column(
                modifier = Modifier
                    .clickable { onOpenFolder(folder) }
                    .testTag("collection_folder_${folder.id}")
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth().aspectRatio(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(glass.glassSurfaceElevated),
                    contentAlignment = Alignment.Center
                ) {
                    if (coverItem != null) {
                        val descriptor = UniversalFileFormatResolver.resolve(coverItem.displayName, coverItem.mimeType)
                        CollectionVisualCoverOrIcon(
                            item = coverItem, descriptor = descriptor,
                            isPhoto = coverItem.category == "PHOTO",
                            isVideo = coverItem.category == "VIDEO",
                            isMusic = coverItem.category == "MUSIC",
                            isCloudOnly = isCloudOnlyBadge(
                                isMissingLocal = coverItem.id in missingLocalItemIds,
                                sourceUri = coverItem.sourceUri,
                                restoredPath = coverItem.restoredPath
                            ),
                            isCompactCard = false, orchestrator = orchestrator,
                            lowEndMode = lowEndMode,
                            isPreviewBandwidthBusy = isPreviewBandwidthBusy
                        )
                    } else {
                        Icon(Icons.Default.Folder, contentDescription = null,
                            tint = glass.accentCyan, modifier = Modifier.size(56.dp))
                    }
                    Box(Modifier.align(Alignment.TopEnd).padding(6.dp)) {
                        GlassMoreButton(
                            sizeDp = 40,
                            iconSizeDp = 20,
                            contentDescription = tr("Opsi Folder ${folder.name}", "Options for Folder ${folder.name}"),
                            testTag = "btn_folder_menu_${folder.id}",
                            onClick = { menuExpanded = true }
                        )
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                            shape = RoundedCornerShape(28.dp),
                            containerColor = glass.dialogSurface,
                            shadowElevation = 16.dp,
                            border = BorderStroke(1.dp, glass.glassBorderTop)
                        ) {
                            DropdownMenuItem(
                                text = { Text(tr("Buka Folder", "Open Folder")) },
                                leadingIcon = { Icon(Icons.Default.FolderOpen, null, tint = glass.accentCyan) },
                                onClick = { menuExpanded = false; onOpenFolder(folder) })
                            DropdownMenuItem(
                                text = { Text(tr("Ganti Sampul", "Change Cover")) },
                                leadingIcon = { Icon(Icons.Default.Image, null, tint = glass.accentCyan) },
                                onClick = { menuExpanded = false; coverPickerFolder = folder },
                                modifier = Modifier.testTag("menu_cover_folder_${folder.id}"))
                            DropdownMenuItem(
                                text = { Text(tr("Ganti Nama", "Rename")) },
                                leadingIcon = { Icon(Icons.Default.Edit, null, tint = glass.accentCyan) },
                                onClick = { menuExpanded = false; onRenameFolderClick(folder) },
                                modifier = Modifier.testTag("menu_rename_folder_${folder.id}"))
                            DropdownMenuItem(
                                text = { Text(tr("Hapus Folder...", "Delete Folder..."), color = glass.statusError, fontWeight = FontWeight.SemiBold) },
                                leadingIcon = { Icon(Icons.Default.Delete, null, tint = glass.statusError) },
                                onClick = { menuExpanded = false; onDeleteFolderClick(folder) },
                                modifier = Modifier.testTag("menu_delete_folder_${folder.id}"))
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(folder.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = glass.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp))
                Text(tr("$itemCount item", "$itemCount items"), style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary, maxLines = 1, softWrap = false,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp))
            }
        }
    }
}

@Composable
private fun CollectionFolderPickerDialog(
    title: String,
    folders: List<CollectionFolderEntity>,
    folderMemberships: Map<Long, Set<String>>,
    visibleItemKeys: Set<String>? = null,
    onPickFolder: (CollectionFolderEntity) -> Unit,
    onCreateFolderClick: () -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalLiquidGlassColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = glass.dialogSurface,
        titleContentColor = glass.textPrimary,
        textContentColor = glass.textSecondary,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState())
                    .testTag("folder_picker_list")
            ) {
                if (folders.isEmpty()) {
                    Text(
                        text = tr("Belum ada folder. Buat folder baru di bawah, file langsung masuk ke dalamnya.", "No folders yet. Create a new folder below and the file will go straight into it."),
                        style = MaterialTheme.typography.bodyMedium,
                        color = glass.textSecondary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
                folders.forEach { folder ->
                    val itemCount = if (visibleItemKeys == null) {
                        folderMemberships[folder.id]?.size ?: 0
                    } else {
                        folderMemberships[folder.id].orEmpty()
                            .count { it in visibleItemKeys }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onPickFolder(folder) }
                            .padding(horizontal = 10.dp, vertical = 12.dp)
                            .testTag("folder_picker_${folder.id}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Folder,
                            contentDescription = null,
                            tint = glass.accentCyan,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = folder.name,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = glass.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = tr("$itemCount item", "$itemCount items"),
                                style = MaterialTheme.typography.labelSmall,
                                color = glass.textSecondary
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onCreateFolderClick() }
                        .padding(horizontal = 10.dp, vertical = 12.dp)
                        .testTag("folder_picker_create_new"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.CreateNewFolder,
                        contentDescription = null,
                        tint = glass.accentCyan,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = tr("Buat Folder Baru...", "Create New Folder..."),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = glass.accentCyan
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(tr("Batal", "Cancel"))
            }
        }
    )
}

@Composable
private fun CollectionFolderNameDialog(
    title: String,
    initialName: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalLiquidGlassColors.current
    var name by remember(initialName) { mutableStateOf(initialName) }
    val cleanName = name.trim()
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = glass.dialogSurface,
        titleContentColor = glass.textPrimary,
        textContentColor = glass.textSecondary,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(60) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_folder_name"),
                placeholder = {
                    Text(
                        text = tr("Nama folder, misalnya: Liburan", "Folder name, e.g. Vacation"),
                        color = glass.textSecondary
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = glass.accentCyan,
                    unfocusedBorderColor = glass.fieldBorder,
                    focusedContainerColor = glass.fieldSurface,
                    unfocusedContainerColor = glass.fieldSurface,
                    focusedTextColor = glass.textPrimary,
                    unfocusedTextColor = glass.textPrimary,
                    cursorColor = glass.accentCyan
                )
            )
        },
        confirmButton = {
            TextButton(
                onClick = { if (cleanName.isNotBlank()) onConfirm(cleanName) },
                enabled = cleanName.isNotBlank(),
                modifier = Modifier.testTag("btn_confirm_folder_name")
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(tr("Batal", "Cancel"))
            }
        }
    )
}
