package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PauseCircleOutline
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import android.content.Intent
import android.provider.Settings
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.platform.LocalContext
import com.example.backup.ActiveTransferProgress
import com.example.backup.BackupAndRestoreOrchestrator
import com.example.backup.MediaDetectionAndScanner
import com.example.data.db.ActivityLogEntity
import com.example.data.db.BackupItemEntity
import com.example.data.db.JobStatus
import com.example.data.db.SystemDiagnosticEntity
import com.example.data.db.SystemMonitoringStatus
import com.example.data.db.TransferCanonicalStatus
import com.example.data.db.TransferOperationType
import com.example.data.db.canonicalTransferStatus
import com.example.data.db.distinctForActivity
import com.example.data.db.transferOperationType
import com.example.data.prefs.UploadSpeedMode
import com.example.security.SecureTokenStore
import com.example.ui.AppLanguageState
import com.example.ui.components.LiquidGlassButton
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidHorizontalChipRow
import com.example.ui.components.LiquidOptionChip
import com.example.ui.components.LiquidSectionHeader
import com.example.ui.components.LiquidSegmentOption
import com.example.ui.components.LiquidSegmentedBar
import com.example.ui.components.LiquidStatusPill
import com.example.ui.theme.LocalLiquidGlassColors
import com.example.ui.tr
import com.example.worker.BackupForegroundService
import com.example.logging.BackgroundEventLog
import com.example.worker.BootRecoveryReceiver
import com.example.worker.MediaTriggerJobService
import com.example.worker.SystemDiagnosticTracker
import java.text.SimpleDateFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Date
import java.util.Locale

enum class TransferActivitySectionFilter(
    private val labelId: String,
    private val labelEn: String,
    val tagSuffix: String
) {
    ALL("Semua", "All", "all"),
    ACTIVE_UPLOAD("Upload Aktif", "Active Uploads", "upload"),
    ACTIVE_DOWNLOAD_RESTORE("Download & Restore Aktif", "Active Downloads & Restores", "download"),
    WAITING_QUEUE("Antrean Menunggu", "Waiting Queue", "waiting"),
    COMPLETED("Selesai", "Completed", "completed"),
    FAILED("Gagal", "Failed", "failed");

    val label: String get() = tr(labelId, labelEn)
}

private val TRANSIENT_TRANSFER_STATUSES = setOf(
    TransferCanonicalStatus.UPLOADING,
    TransferCanonicalStatus.VERIFYING,
    TransferCanonicalStatus.DOWNLOADING,
    TransferCanonicalStatus.ASSEMBLING
)
private val ACTIVE_UPLOAD_VERIFY_STATUSES = setOf(
    TransferCanonicalStatus.UPLOADING,
    TransferCanonicalStatus.VERIFYING
)
private val PAUSABLE_CANONICAL_STATUSES = setOf(
    TransferCanonicalStatus.UPLOADING,
    TransferCanonicalStatus.WAITING
)
private val RETRYABLE_JOB_STATUSES = setOf(
    JobStatus.FAILED_RETRYABLE,
    JobStatus.FAILED_PERMANENT,
    JobStatus.FAILED,
    JobStatus.RETRY_WAIT,
    JobStatus.WAITING_NETWORK,
    JobStatus.PARTIAL,
    JobStatus.CANCELED
)
private val InsetStripShape16 = RoundedCornerShape(16.dp)
private val IconBoxShape10 = RoundedCornerShape(10.dp)
private val DiagBoxShape12 = RoundedCornerShape(12.dp)
private val ProgressShape6 = RoundedCornerShape(6.dp)

private data class Tuple5Buckets(
    val uploads: List<BackupItemEntity>,
    val downloads: List<BackupItemEntity>,
    val waiting: List<BackupItemEntity>,
    val completed: List<BackupItemEntity>,
    val failed: List<BackupItemEntity>
)

/** Ringkasan log latar belakang; dibaca di IO, ditampilkan apa adanya. */
private data class BackgroundLogSummary(
    val logSizeKb: Long = 0L,
    val lastBoot: String = "-",
    val lastWatchdog: String = "-",
    val lastNative: String = "-",
    val lastScan: String = "-",
    val watchdogActive: Boolean = false,
    val nativeJobsRegistered: Boolean = false
)

@Composable
fun ActivityAndQueueScreen(
    allItems: List<BackupItemEntity>,
    logs: List<ActivityLogEntity>,
    uploadSpeedMode: UploadSpeedMode = UploadSpeedMode.SEDANG,
    maxConcurrentUploads: Int = 1,
    activeTransfersMap: Map<String, ActiveTransferProgress> = emptyMap(),
    systemStatus: SystemMonitoringStatus = SystemMonitoringStatus.MONITORING_CONFIGURED,
    systemDiagnostics: List<SystemDiagnosticEntity> = emptyList(),
    onRetryJob: (String) -> Unit,
    onPauseJob: (String) -> Unit = {},
    onResumeJob: (String) -> Unit = {},
    onCancelJob: (String) -> Unit,
    onFlushLogsToTelegram: () -> Unit,
    onClearLogs: () -> Unit,
    onClearDiagnostics: () -> Unit = {},
    onClearActivityHistory: (onlyFailed: Boolean) -> Unit = {},
    onDismissActivityItem: (BackupItemEntity) -> Unit = {},
    onItemClick: (BackupItemEntity) -> Unit,
    bottomContentPadding: Dp = 115.dp
) {
    val context = LocalContext.current
    val glass = LocalLiquidGlassColors.current
    var selectedSubTab by remember { mutableIntStateOf(0) } // 0 = Aktivitas Transfer, 1 = Log Aktivitas & Telegram, 2 = Diagnostik 24/7
    var selectedSectionFilter by remember { mutableStateOf(TransferActivitySectionFilter.ALL) }
    val dateFormat = remember(AppLanguageState.code) {
        SimpleDateFormat("dd MMM HH:mm:ss", Locale.forLanguageTag(tr("id-ID", "en-US")))
    }

    // Kunci dedup yang sama dengan hitungan antrean Beranda/badge
    // (activityDistinctKey): baris antrean tidak tertutup baris
    // selesai/gagal ber-URI sama, duplikat manual tampil per baris.
    val displayItems = remember(allItems) {
        allItems.distinctForActivity()
    }

    val activeStatusSignature = remember(activeTransfersMap) {
        if (activeTransfersMap.isEmpty()) {
            emptyMap()
        } else {
            activeTransfersMap.entries.associate { (id, prog) ->
                id to (prog.operationType to prog.canonicalStatus)
            }
        }
    }

    // Klasifikasikan item ke 5 kategori pemantauan transfer nyata dalam 1 pass O(N) tanpa alokasi berulang
    val transferBuckets = remember(displayItems, activeStatusSignature) {
        val uploads = ArrayList<BackupItemEntity>()
        val downloads = ArrayList<BackupItemEntity>()
        val waiting = ArrayList<BackupItemEntity>()
        val completed = ArrayList<BackupItemEntity>()
        val failed = ArrayList<BackupItemEntity>()
        for (item in displayItems) {
            val live = activeStatusSignature[item.id]
            val liveOp = live?.first
            val liveStatus = live?.second
            if (liveOp == TransferOperationType.UPLOAD &&
                (liveStatus == TransferCanonicalStatus.UPLOADING || liveStatus == TransferCanonicalStatus.VERIFYING)
            ) {
                uploads.add(item)
            } else if ((liveOp == TransferOperationType.DOWNLOAD || liveOp == TransferOperationType.RESTORE) &&
                (liveStatus == TransferCanonicalStatus.DOWNLOADING ||
                    liveStatus == TransferCanonicalStatus.ASSEMBLING ||
                    liveStatus == TransferCanonicalStatus.VERIFYING)
            ) {
                downloads.add(item)
            } else {
                // Entri peta transfer aktif yang status live-nya bukan
                // upload/download aktif tidak boleh membuat item hilang
                // dari semua kategori; klasifikasikan dari status DB-nya.
                // Status aktif DB tanpa entri live (mis. UPLOADING basi
                // sebelum recovery mengubahnya ke QUEUED/PARTIAL) masuk
                // bucket aktif, bukan menunggu: observeActiveCount
                // menghitungnya "Aktif" di Beranda/badge, jadi pill
                // Upload Aktif harus menunjukkan angka yang sama dan
                // Antrean Menunggu hanya berisi status antrean
                // (QUEUED_BACKUP_STATUSES).
                when (item.canonicalTransferStatus) {
                    TransferCanonicalStatus.UPLOADING,
                    TransferCanonicalStatus.VERIFYING -> uploads.add(item)
                    TransferCanonicalStatus.DOWNLOADING,
                    TransferCanonicalStatus.ASSEMBLING -> downloads.add(item)
                    TransferCanonicalStatus.WAITING,
                    TransferCanonicalStatus.PAUSED -> waiting.add(item)
                    TransferCanonicalStatus.COMPLETED -> completed.add(item)
                    TransferCanonicalStatus.FAILED -> failed.add(item)
                }
            }
        }
        Tuple5Buckets(uploads, downloads, waiting, completed, failed)
    }

    val activeUploadItems = transferBuckets.uploads
    val activeDownloadRestoreItems = transferBuckets.downloads
    val waitingQueueItems = transferBuckets.waiting
    val completedItems = transferBuckets.completed
    val failedItems = transferBuckets.failed

    val filteredTransferItems = remember(
        selectedSectionFilter,
        transferBuckets
    ) {
        when (selectedSectionFilter) {
            TransferActivitySectionFilter.ALL -> {
                // Urutkan prioritas tampilan: Aktif (Upload / Download & Restore) -> Menunggu/Jeda -> Gagal -> Selesai
                buildList(
                    activeUploadItems.size + activeDownloadRestoreItems.size +
                        waitingQueueItems.size + failedItems.size + completedItems.size
                ) {
                    addAll(activeUploadItems)
                    addAll(activeDownloadRestoreItems)
                    addAll(waitingQueueItems)
                    addAll(failedItems)
                    addAll(completedItems)
                }
            }
            TransferActivitySectionFilter.ACTIVE_UPLOAD -> activeUploadItems
            TransferActivitySectionFilter.ACTIVE_DOWNLOAD_RESTORE -> activeDownloadRestoreItems
            TransferActivitySectionFilter.WAITING_QUEUE -> waitingQueueItems
            TransferActivitySectionFilter.COMPLETED -> completedItems
            TransferActivitySectionFilter.FAILED -> failedItems
        }
    }

    val totalMeasuredSpeedBps = remember(activeTransfersMap) {
        activeTransfersMap.values
            .mapNotNull { it.measuredSpeedBytesPerSec }
            .takeIf { it.isNotEmpty() }
            ?.sum()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("activity_queue_screen")
    ) {
        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = com.example.ui.tr("Aktivitas", "Activity"),
            style = MaterialTheme.typography.headlineMedium,
            color = glass.textPrimary
        )
        Spacer(modifier = Modifier.height(2.dp))
        val activeTotalHeader = activeUploadItems.size + activeDownloadRestoreItems.size
        Text(
            text = if (activeTotalHeader > 0) {
                tr("Pemantauan aktif • $activeTotalHeader transfer berjalan • ${waitingQueueItems.size} antre", "Monitoring active • $activeTotalHeader transfers running • ${waitingQueueItems.size} queued")
            } else {
                tr("Pemantauan aktif • ${waitingQueueItems.size} antre", "Monitoring active • ${waitingQueueItems.size} queued")
            },
            style = MaterialTheme.typography.bodySmall,
            color = glass.textSecondary,
            modifier = Modifier.testTag("queue_pill_status")
        )
        Text(
            text = tr("${maxConcurrentUploads.coerceIn(1, 5)} file bersamaan • kecepatan ${uploadSpeedMode.label.lowercase()}", "${maxConcurrentUploads.coerceIn(1, 5)} files at once • ${uploadSpeedMode.label.lowercase()} speed") +
                (BackupAndRestoreOrchestrator.formatSpeedBytesPerSec(totalMeasuredSpeedBps)?.let { " • $it" } ?: ""),
            style = MaterialTheme.typography.labelSmall,
            color = glass.textSecondary,
            modifier = Modifier.testTag("queue_pill_concurrency")
        )

        Spacer(modifier = Modifier.height(10.dp))

        Spacer(modifier = Modifier.height(12.dp))

        // Tab teks ringan dengan garis bawah
        val subTabLabels = listOf(
            tr("Aktivitas (${displayItems.size})", "Activity (${displayItems.size})"),
            tr("Log (${logs.size})", "Log (${logs.size})"),
            tr("Diagnostik (${systemDiagnostics.size})", "Diagnostics (${systemDiagnostics.size})")
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            subTabLabels.forEachIndexed { index, label ->
                val selected = selectedSubTab == index
                Column(
                    modifier = Modifier
                        .clickable { selectedSubTab = index }
                        .padding(vertical = 6.dp)
                        .testTag("activity_subtab_$index"),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        color = if (selected) glass.textPrimary else glass.textSecondary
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

        Spacer(modifier = Modifier.height(10.dp))

        if (selectedSubTab == 0) {
            // Filter Kategori Aktivitas Transfer (Upload Aktif, Download/Restore Aktif, Menunggu, Selesai, Gagal)
            val countsByFilter = remember(
                displayItems.size,
                activeUploadItems.size,
                activeDownloadRestoreItems.size,
                waitingQueueItems.size,
                completedItems.size,
                failedItems.size
            ) {
                mapOf(
                    // Jumlah bucket, bukan displayItems.size, agar hitungan
                    // tab selalu sama dengan item yang benar-benar tampil.
                    TransferActivitySectionFilter.ALL to
                        (activeUploadItems.size + activeDownloadRestoreItems.size +
                            waitingQueueItems.size + completedItems.size + failedItems.size),
                    TransferActivitySectionFilter.ACTIVE_UPLOAD to activeUploadItems.size,
                    TransferActivitySectionFilter.ACTIVE_DOWNLOAD_RESTORE to activeDownloadRestoreItems.size,
                    TransferActivitySectionFilter.WAITING_QUEUE to waitingQueueItems.size,
                    TransferActivitySectionFilter.COMPLETED to completedItems.size,
                    TransferActivitySectionFilter.FAILED to failedItems.size
                )
            }
            LiquidHorizontalChipRow(modifier = Modifier.fillMaxWidth()) {
                TransferActivitySectionFilter.entries.forEach { sectionFilter ->
                    val isSelected = selectedSectionFilter == sectionFilter
                    val count = countsByFilter[sectionFilter] ?: 0
                    val filterAccent = when (sectionFilter) {
                        TransferActivitySectionFilter.FAILED -> glass.statusError
                        TransferActivitySectionFilter.COMPLETED -> glass.statusSuccess
                        TransferActivitySectionFilter.WAITING_QUEUE -> glass.statusWarning
                        else -> glass.accentCyan
                    }
                    Column(
                        modifier = Modifier
                            .clickable { selectedSectionFilter = sectionFilter }
                            .padding(horizontal = 6.dp, vertical = 6.dp)
                            .testTag("transfer_filter_${sectionFilter.tagSuffix}"),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(filterAccent)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "${sectionFilter.label} ($count)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSelected) glass.textPrimary else glass.textSecondary
                            )
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Box(
                            modifier = Modifier
                                .width(18.dp)
                                .height(2.dp)
                                .clip(RoundedCornerShape(1.dp))
                                .background(if (isSelected) filterAccent else Color.Transparent)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // FAILED_RETRYABLE tidak ikut dibersihkan (masih bisa
            // dipulihkan/diulang manual), jadi tombol dan angkanya
            // hanya menghitung riwayat yang benar-benar terhapus.
            val clearableFailedCount = failedItems.count {
                it.status != JobStatus.FAILED_RETRYABLE.name
            }
            val canClearCurrentFilter = when (selectedSectionFilter) {
                TransferActivitySectionFilter.ALL -> completedItems.isNotEmpty() || clearableFailedCount > 0
                TransferActivitySectionFilter.COMPLETED -> completedItems.isNotEmpty()
                TransferActivitySectionFilter.FAILED -> clearableFailedCount > 0
                else -> false
            }
            if (canClearCurrentFilter) {
                val isFailedFilter = selectedSectionFilter == TransferActivitySectionFilter.FAILED
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(InsetStripShape16)
                        .background(glass.fieldSurface)
                        .border(1.dp, glass.fieldBorder, InsetStripShape16)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isFailedFilter) {
                                tr("$clearableFailedCount transfer gagal dapat dibersihkan", "$clearableFailedCount failed transfers can be cleared")
                            } else {
                                tr("${completedItems.size} selesai • $clearableFailedCount gagal", "${completedItems.size} completed • $clearableFailedCount failed")
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = glass.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = tr("Koleksi cloud & transfer aktif tetap aman", "Your cloud collection & active transfers stay safe"),
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    LiquidGlassButton(
                        text = if (isFailedFilter) tr("Bersihkan Gagal", "Clear Failed") else tr("Bersihkan Riwayat", "Clear History"),
                        icon = Icons.Default.DeleteSweep,
                        onClick = { onClearActivityHistory(isFailedFilter) },
                        isPrimary = false,
                        testTag = "btn_clear_activity_history"
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            if (filteredTransferItems.isEmpty()) {
                LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = tr("Belum Ada Pekerjaan pada Kategori '${selectedSectionFilter.label}'", "No Jobs in the '${selectedSectionFilter.label}' Category Yet"),
                        style = MaterialTheme.typography.titleMedium,
                        color = glass.textPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = tr("Setiap proses upload aktif, download/restore aktif, antrean menunggu, pekerjaan selesai, maupun pekerjaan gagal akan ditampilkan secara akurat di sini.", "Every active upload, active download/restore, waiting queue item, completed job, and failed job will be shown accurately here."),
                        style = MaterialTheme.typography.bodyMedium,
                        color = glass.textSecondary
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = bottomContentPadding),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredTransferItems, key = { it.id }) { item ->
                        val formattedUpdated = remember(item.id, item.updatedAt) {
                            dateFormat.format(Date(item.updatedAt))
                        }
                        QueueJobCard(
                            item = item,
                            liveProgress = activeTransfersMap[item.id],
                            formattedUpdated = formattedUpdated,
                            onRetryJob = onRetryJob,
                            onPauseJob = onPauseJob,
                            onResumeJob = onResumeJob,
                            onCancelJob = onCancelJob,
                            onDismissItem = onDismissActivityItem,
                            onItemClick = onItemClick
                        )
                    }
                }
            }
        } else if (selectedSubTab == 1) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LiquidGlassButton(
                    text = tr("Kirim Log ke Telegram", "Send Log to Telegram"),
                    icon = Icons.AutoMirrored.Filled.Send,
                    onClick = onFlushLogsToTelegram,
                    modifier = Modifier.weight(1f),
                    isPrimary = true,
                    testTag = "btn_flush_logs"
                )
                LiquidGlassButton(
                    text = com.example.ui.tr("Bersihkan", "Clear"),
                    icon = Icons.Default.DeleteSweep,
                    onClick = onClearLogs,
                    enabled = logs.isNotEmpty(),
                    isPrimary = false,
                    testTag = "btn_clear_logs"
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (logs.isEmpty()) {
                LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = com.example.ui.tr("Log Aktivitas Kosong", "Activity Log Empty"),
                        style = MaterialTheme.typography.titleMedium,
                        color = glass.textPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = tr("Semua event backup, restore, perubahan jaringan, dan verifikasi bot akan tercatat di sini dengan redaksi token otomatis.", "All backup, restore, network-change, and bot-verification events will be recorded here with automatic token redaction."),
                        style = MaterialTheme.typography.bodyMedium,
                        color = glass.textSecondary
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = bottomContentPadding),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(logs, key = { it.id }) { log ->
                        val formattedTime = remember(log.id, log.createdAt) {
                            dateFormat.format(Date(log.createdAt))
                        }
                        LogEntryCard(
                            log = log,
                            formattedTime = formattedTime
                        )
                    }
                }
            }
        } else {
            // Diagnostik 24/7 & Background Reliability
            SystemDiagnosticsTabContent(
                systemStatus = systemStatus,
                systemDiagnostics = systemDiagnostics,
                dateFormat = dateFormat,
                onClearDiagnostics = onClearDiagnostics,
                bottomContentPadding = bottomContentPadding
            )
        }
    }
}

@Composable
private fun SystemDiagnosticsTabContent(
    systemStatus: SystemMonitoringStatus,
    systemDiagnostics: List<SystemDiagnosticEntity>,
    dateFormat: SimpleDateFormat,
    onClearDiagnostics: () -> Unit,
    bottomContentPadding: Dp = 120.dp
) {
    val context = LocalContext.current
    val glass = LocalLiquidGlassColors.current
    var showTechnicalDetail by remember { mutableStateOf(false) }
    var showGuide by remember { mutableStateOf(false) }

    val statusColor = when (systemStatus) {
        SystemMonitoringStatus.MONITORING_ACTIVE -> glass.statusSuccess
        SystemMonitoringStatus.UPLOAD_ACTIVE -> glass.accentCyan
        SystemMonitoringStatus.QUEUE_PENDING -> glass.statusWarning
        SystemMonitoringStatus.RECONCILIATION_PENDING -> glass.accentCyan
        SystemMonitoringStatus.MONITORING_CONFIGURED -> glass.textSecondary
        SystemMonitoringStatus.NETWORK_UNAVAILABLE -> glass.statusWarning
        SystemMonitoringStatus.PERMISSION_REQUIRED -> glass.statusError
        SystemMonitoringStatus.SCHEDULING_FAILED -> glass.statusError
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("system_diagnostics_screen"),
        contentPadding = PaddingValues(bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 0. Tombol Aksi Diagnostik di Atas agar langsung terlihat tanpa scroll panjang
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LiquidGlassButton(
                    text = tr("Ekspor Laporan", "Export Report"),
                    icon = Icons.AutoMirrored.Filled.Send,
                    onClick = {
                        runCatching {
                            val reportText = SystemDiagnosticTracker.buildForensicDiagnosticReport(
                                context = context,
                                persistedDiagnostics = systemDiagnostics
                            )
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Keepbox — Forensic Diagnostic Report")
                                putExtra(Intent.EXTRA_TEXT, reportText)
                            }
                            context.startActivity(Intent.createChooser(sendIntent, tr("Ekspor Laporan Forensik", "Export Forensic Report")))
                        }
                    },
                    modifier = Modifier.weight(1f),
                    isPrimary = false,
                    testTag = "btn_export_diagnostics_report"
                )
                LiquidGlassButton(
                    text = com.example.ui.tr("Bersihkan Riwayat", "Clear History"),
                    icon = Icons.Default.DeleteSweep,
                    onClick = onClearDiagnostics,
                    isPrimary = false,
                    testTag = "btn_clear_diagnostics"
                )
            }
        }

        // 0b. Log event latar belakang persisten (bertahan melewati kill)
        item {
            LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                LiquidSectionHeader(
                    icon = Icons.Default.Info,
                    title = tr("Log Latar Belakang", "Background Log"),
                    subtitle = tr("Rekaman boot, watchdog, trigger, dan service — kirim file ini bila backup diam", "Boot, watchdog, trigger, and service records — send this file if backup goes quiet"),
                    iconTint = glass.accentCyan
                )
                Spacer(modifier = Modifier.height(8.dp))
                // Beta.16 log Aktivitas IO: membaca file log, prefs watchdog,
                // dan JobScheduler tidak lagi di main thread saat compose.
                val backgroundLogSummary by produceState(
                    initialValue = BackgroundLogSummary(),
                    key1 = context
                ) {
                    value = withContext(Dispatchers.IO) {
                        BackgroundLogSummary(
                            logSizeKb = BackgroundEventLog.logSizeBytes(context) / 1024,
                            lastBoot = BackgroundEventLog.lastEventTimestamp(
                                context, listOf("BOOT_RECEIVED", "BOOT_RECOVERY")
                            ),
                            lastWatchdog = BackgroundEventLog.lastEventTimestamp(
                                context, listOf("WATCHDOG_FIRED")
                            ),
                            lastNative = BackgroundEventLog.lastEventTimestamp(
                                context, listOf("NATIVE_JOB_START")
                            ),
                            lastScan = BackgroundEventLog.lastEventTimestamp(
                                context, listOf("SCAN_FINISH", "SCAN_COMPLETED")
                            ),
                            watchdogActive = BootRecoveryReceiver.hasActiveWatchdogAlarm(context),
                            nativeJobsRegistered = MediaTriggerJobService.hasNativeRecoveryJobs(context)
                        )
                    }
                }
                val logSizeKb = backgroundLogSummary.logSizeKb
                val lastBoot = backgroundLogSummary.lastBoot
                val lastWatchdog = backgroundLogSummary.lastWatchdog
                val lastNative = backgroundLogSummary.lastNative
                val lastScan = backgroundLogSummary.lastScan
                val shareLogScope = rememberCoroutineScope()
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = tr("• Ukuran log: $logSizeKb KB", "• Log size: $logSizeKb KB"),
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.textSecondary
                    )
                    Text(
                        text = tr("• Boot terakhir: $lastBoot", "• Last boot: $lastBoot"),
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.textSecondary
                    )
                    Text(
                        text = tr("• Watchdog terakhir: $lastWatchdog", "• Last watchdog: $lastWatchdog"),
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.textSecondary
                    )
                    Text(
                        text = tr("• Job native terakhir: $lastNative", "• Last native job: $lastNative"),
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.textSecondary
                    )
                    Text(
                        text = tr("• Scan terakhir: $lastScan", "• Last scan: $lastScan"),
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.textSecondary
                    )
                    Text(
                        text = tr(
                            "• Watchdog aktif: ${backgroundLogSummary.watchdogActive} • Job native terdaftar: ${backgroundLogSummary.nativeJobsRegistered} • Service foreground: ${BackupForegroundService.isServiceCurrentlyForeground}",
                            "• Watchdog active: ${backgroundLogSummary.watchdogActive} • Native jobs registered: ${backgroundLogSummary.nativeJobsRegistered} • Foreground service: ${BackupForegroundService.isServiceCurrentlyForeground}"
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.textSecondary
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                LiquidGlassButton(
                    text = tr("Bagikan Log .txt", "Share Log .txt"),
                    icon = Icons.AutoMirrored.Filled.Send,
                    onClick = {
                        // Ekspor menyalin file: IO dulu, baru chooser di main.
                        shareLogScope.launch {
                            runCatching {
                                val file = withContext(Dispatchers.IO) {
                                    BackgroundEventLog.exportCopy(context)
                                } ?: return@runCatching
                                val uri = androidx.core.content.FileProvider.getUriForFile(
                                    context,
                                    context.packageName + ".fileprovider",
                                    file
                                )
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, tr("Keepbox — Log Latar Belakang", "Keepbox — Background Log"))
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                withContext(Dispatchers.Main) {
                                    context.startActivity(
                                        Intent.createChooser(sendIntent, tr("Bagikan Log Latar Belakang", "Share Background Log"))
                                    )
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    isPrimary = true,
                    testTag = "btn_share_bg_event_log"
                )
            }
        }

        // 1. Status Pemantauan Sistem Card
        item {
            LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                LiquidSectionHeader(
                    icon = Icons.Default.MonitorHeart,
                    title = tr("Status Pemantauan Sistem", "System Monitoring Status"),
                    subtitle = tr("Indikator pemantauan latar belakang real-time", "Real-time background monitoring indicators"),
                    iconTint = statusColor,
                    trailing = {
                        LiquidStatusPill(
                            text = localizedSystemStatusName(systemStatus),
                            color = statusColor,
                            icon = if (systemStatus == SystemMonitoringStatus.MONITORING_ACTIVE) Icons.Default.CheckCircle else Icons.Default.Info,
                            modifier = Modifier.testTag("diagnostic_system_status")
                        )
                    }
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = localizedSystemStatusDescription(systemStatus),
                    style = MaterialTheme.typography.bodyMedium,
                    color = glass.textPrimary
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Telemetry Quick Stats
                LiquidHorizontalChipRow(
                    modifier = Modifier.fillMaxWidth(),
                    fadeColor = glass.glassSurface
                ) {
                    val isFgs = BackupForegroundService.isServiceCurrentlyForeground
                    LiquidStatusPill(
                        text = if (isFgs) tr("Service: Foreground Aktif", "Service: Foreground Active") else tr("Service: Standby (Worker)", "Service: Standby (Worker)"),
                        color = if (isFgs) glass.statusSuccess else glass.textSecondary,
                        icon = Icons.Default.PowerSettingsNew,
                        modifier = Modifier.testTag("diag_pill_fgs")
                    )
                    val isObs = MediaDetectionAndScanner.isObserverRegistered
                    LiquidStatusPill(
                        text = if (isObs) tr("Observer: Terdaftar", "Observer: Registered") else tr("Observer: Standby", "Observer: Standby"),
                        color = if (isObs) glass.statusSuccess else glass.statusWarning,
                        icon = Icons.Default.Sync,
                        modifier = Modifier.testTag("diag_pill_observer")
                    )
                    LiquidStatusPill(
                        text = tr("File Ditemukan: ${SystemDiagnosticTracker.totalFilesDiscovered}", "Files Found: ${SystemDiagnosticTracker.totalFilesDiscovered}"),
                        color = glass.accentCyan,
                        modifier = Modifier.testTag("diag_pill_discovered")
                    )
                    LiquidStatusPill(
                        text = tr("Masuk Antrean: ${SystemDiagnosticTracker.totalFilesEnqueued}", "Queued: ${SystemDiagnosticTracker.totalFilesEnqueued}"),
                        color = glass.accentViolet,
                        modifier = Modifier.testTag("diag_pill_enqueued")
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                val lastObsEvent = SystemDiagnosticTracker.lastObserverEventTimestamp
                val lastReconcile = SystemDiagnosticTracker.lastReconciliationTimestamp
                val lastFailure = SystemDiagnosticTracker.lastFailureReason

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(DiagBoxShape12)
                        .background(glass.fieldSurface)
                        .border(1.dp, glass.fieldBorder, DiagBoxShape12)
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val lastObsText = remember(lastObsEvent, AppLanguageState.code) {
                        if (lastObsEvent > 0L) dateFormat.format(Date(lastObsEvent)) else tr("Belum Ada", "None Yet")
                    }
                    val lastReconcileText = remember(lastReconcile, AppLanguageState.code) {
                        if (lastReconcile > 0L) dateFormat.format(Date(lastReconcile)) else tr("Belum Ada", "None Yet")
                    }
                    Text(
                        text = tr("• Event Terakhir Observer: $lastObsText", "• Last Observer Event: $lastObsText"),
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.textSecondary
                    )
                    Text(
                        text = tr("• Rekonsiliasi Terakhir: $lastReconcileText", "• Last Reconciliation: $lastReconcileText"),
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.textSecondary
                    )
                    val benignRecheck = lastFailure != null && (
                        lastFailure.contains("CONTENT_TRIGGER_EMPTY_RECHECK") ||
                            lastFailure.contains("CANCELLED") ||
                            lastFailure.contains("Job was cancelled")
                        )
                    Text(
                        text = when {
                            lastFailure == null -> tr("• Sistem normal, tidak ada kegagalan", "• System normal, no failures")
                            benignRecheck -> tr("• Pemeriksaan ulang kosong dibatalkan, itu normal", "• Empty recheck cancelled, that is normal")
                            else -> tr("• Kegagalan Terakhir: $lastFailure", "• Last Failure: $lastFailure")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (lastFailure != null && !benignRecheck) glass.statusError else glass.textSecondary
                    )
                }
            }
        }

        // 2. Panduan Background 24/7 (Vivo Y20 / Funtouch OS 11) Card
        item {
            LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                LiquidSectionHeader(
                    icon = Icons.Default.Build,
                    title = tr("Panduan 24/7 (Optimasi Daya)", "24/7 Guide (Power Optimization)"),
                    iconTint = glass.accentCyan
                )
                Text(
                    text = if (showGuide) tr("Sembunyikan panduan", "Hide guide") else tr("Lihat panduan", "Show guide"),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = glass.accentCyan,
                    modifier = Modifier
                        .clickable { showGuide = !showGuide }
                        .padding(vertical = 6.dp)
                        .testTag("btn_toggle_guide_24_7")
                )
                if (showGuide) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = tr("Agar Auto Backup tetap berjalan nonstop saat layar mati di Vivo Y20 / Android 11, terapkan 4 langkah optimasi daya ini:", "To keep Auto Backup running nonstop while the screen is off on the Vivo Y20 / Android 11, apply these 4 power-optimization steps:"),
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )
                Spacer(modifier = Modifier.height(8.dp))

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = tr("1. Mulai Otomatis: Buka Pengaturan > Aplikasi > Pengelola Mulai Otomatis > Aktifkan Keepbox.", "1. Autostart: Open Settings > Apps > Autostart Manager > Enable Keepbox."),
                        style = MaterialTheme.typography.labelMedium,
                        color = glass.textPrimary
                    )
                    Text(
                        text = tr("2. Konsumsi Daya Tinggi: Buka Pengaturan > Baterai > Manajemen Konsumsi Daya Latar Belakang > Izinkan Konsumsi Daya Tinggi.", "2. High Power Consumption: Open Settings > Battery > Background Power Consumption Management > Allow High Power Consumption."),
                        style = MaterialTheme.typography.labelMedium,
                        color = glass.textPrimary
                    )
                    Text(
                        text = tr("3. Bebas Optimasi Baterai: Matikan optimasi baterai agar sistem tidak membekukan worker.", "3. Battery Optimization Exemption: Turn off battery optimization so the system doesn't freeze the worker."),
                        style = MaterialTheme.typography.labelMedium,
                        color = glass.textPrimary
                    )
                    Text(
                        text = tr("4. Kunci Aplikasi di Recent Apps: Buka menu Recent Apps, tarik kartu aplikasi ke bawah lalu klik ikon Gembok.", "4. Lock the App in Recent Apps: Open the Recent Apps menu, pull the app card down, then tap the Lock icon."),
                        style = MaterialTheme.typography.labelMedium,
                        color = glass.textPrimary
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                LiquidGlassButton(
                    text = tr("Buka Pengaturan Baterai Sistem", "Open System Battery Settings"),
                    icon = Icons.Default.PowerSettingsNew,
                    onClick = {
                        val pkgUri = android.net.Uri.fromParts("package", context.packageName, null)
                        val directOk = runCatching {
                            context.startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pkgUri))
                        }.isSuccess
                        val listOk = directOk || runCatching {
                            context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                        }.isSuccess
                        if (!listOk) {
                            runCatching {
                                context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri))
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    isPrimary = false,
                    testTag = "btn_open_battery_settings"
                )
                }
            }
        }

        item {
            Text(
                text = if (showTechnicalDetail) tr("Sembunyikan detail teknis", "Hide technical detail") else tr("Lihat detail teknis", "Show technical detail"),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = glass.accentCyan,
                modifier = Modifier
                    .clickable { showTechnicalDetail = !showTechnicalDetail }
                    .padding(vertical = 6.dp)
                    .testTag("btn_toggle_technical_detail")
            )
        }

        // 3. Header Riwayat Event
        if (showTechnicalDetail) {
        item {
            Text(
                text = tr("Riwayat Diagnostik Latar Belakang (${systemDiagnostics.size})", "Background Diagnostics History (${systemDiagnostics.size})"),
                style = MaterialTheme.typography.titleSmall,
                color = glass.textPrimary
            )
        }

        // 4. Daftar Event Diagnostik
        if (systemDiagnostics.isEmpty()) {
            item {
                LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = tr("Belum Ada Event Diagnostik", "No Diagnostic Events Yet"),
                        style = MaterialTheme.typography.titleMedium,
                        color = glass.textPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = tr("Diagnostik 24/7 hanya mencatat kejadian penting seperti error/peringatan, penyebab proses dihentikan OS, tekanan memori, dan ringkasan scan bermakna—aman tanpa membocorkan token.", "24/7 diagnostics only record important events such as errors/warnings, reasons the OS stopped the process, memory pressure, and meaningful scan summaries—safe, without leaking tokens."),
                        style = MaterialTheme.typography.bodyMedium,
                        color = glass.textSecondary
                    )
                }
            }
        } else {
            items(systemDiagnostics, key = { it.id }) { diag ->
                val formattedTime = remember(diag.id, diag.timestampMillis) {
                    dateFormat.format(Date(diag.timestampMillis))
                }
                DiagnosticItemCard(
                    diag = diag,
                    formattedTime = formattedTime
                )
            }
        }
        }
    }
}

@Composable
private fun DiagnosticItemCard(
    diag: SystemDiagnosticEntity,
    formattedTime: String
) {
    val glass = LocalLiquidGlassColors.current
    val isFailure = diag.eventType.contains("FAILED") || diag.status.contains("FAIL") || diag.exceptionClass != null
    val isSuccess = diag.eventType.contains("STARTED") || diag.eventType.contains("COMPLETED") || diag.eventType == "FILE_ENQUEUED"

    val icon = when {
        isFailure -> Icons.Default.ErrorOutline
        diag.eventType.contains("OBSERVER") -> Icons.Default.Sync
        diag.eventType.contains("FILE") -> Icons.Default.CloudUpload
        else -> Icons.Default.Info
    }

    val iconColor = when {
        isFailure -> glass.statusError
        isSuccess -> glass.statusSuccess
        else -> glass.accentCyan
    }

    LiquidGlassCard(modifier = Modifier.testTag("diagnostic_item_${diag.eventType}")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = diag.eventType,
                    style = MaterialTheme.typography.titleSmall,
                    color = glass.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            LiquidStatusPill(
                text = diag.status,
                color = iconColor
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = diag.details,
            style = MaterialTheme.typography.bodySmall,
            color = glass.textSecondary
        )

        if (diag.exceptionClass != null) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = tr("Pengecualian: ${diag.exceptionClass}", "Exception: ${diag.exceptionClass}"),
                style = MaterialTheme.typography.labelSmall,
                color = glass.statusError
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = "[${diag.componentName}] • $formattedTime",
            style = MaterialTheme.typography.labelSmall,
            color = glass.textSecondary.copy(alpha = 0.7f)
        )
    }
}

@Composable
private fun QueueJobCard(
    item: BackupItemEntity,
    liveProgress: ActiveTransferProgress?,
    formattedUpdated: String,
    onRetryJob: (String) -> Unit,
    onPauseJob: (String) -> Unit,
    onResumeJob: (String) -> Unit,
    onCancelJob: (String) -> Unit,
    onDismissItem: (BackupItemEntity) -> Unit = {},
    onItemClick: (BackupItemEntity) -> Unit
) {
    val glass = LocalLiquidGlassColors.current
    val jobStatus = remember(item.status) {
        runCatching { JobStatus.valueOf(item.status) }.getOrDefault(JobStatus.QUEUED)
    }
    val itemCanonical = item.canonicalTransferStatus
    // Tanpa progres live, badge kartu mengikuti status DB apa adanya
    // agar sama dengan bucket pill dan hitungan Aktif Beranda/badge;
    // menurunkannya ke WAITING membuat kartu di tab Upload Aktif
    // berlabel menunggu (atau sebaliknya) untuk item yang sama.
    val canonicalStatus = liveProgress?.canonicalStatus ?: itemCanonical
    val operationType = liveProgress?.operationType ?: item.transferOperationType

    val statusColor: Color = when (canonicalStatus) {
        TransferCanonicalStatus.COMPLETED -> glass.statusSuccess
        TransferCanonicalStatus.UPLOADING,
        TransferCanonicalStatus.DOWNLOADING,
        TransferCanonicalStatus.ASSEMBLING,
        TransferCanonicalStatus.VERIFYING -> glass.accentCyan
        TransferCanonicalStatus.WAITING,
        TransferCanonicalStatus.PAUSED -> glass.statusWarning
        TransferCanonicalStatus.FAILED -> glass.statusError
    }

    val operationIcon = when (operationType) {
        TransferOperationType.UPLOAD -> Icons.Default.CloudUpload
        TransferOperationType.DOWNLOAD -> Icons.Default.CloudDownload
        TransferOperationType.RESTORE -> Icons.Default.Restore
    }

    // Sumber progres nyata: utamakan liveProgress saat proses transfer aktif, fallback ke byte tersimpan di DB
    val processedBytes = (liveProgress?.transferredBytes ?: item.uploadedBytes).coerceAtLeast(0L)
    val totalBytes = if (liveProgress != null && liveProgress.totalBytes > 0L) {
        liveProgress.totalBytes
    } else {
        item.sizeBytes
    }
    val hasKnownTotalSize = totalBytes > 0L
    val accuratePercent: Int? = if (hasKnownTotalSize) {
        if (canonicalStatus == TransferCanonicalStatus.COMPLETED) {
            100
        } else {
            ((processedBytes.coerceIn(0L, totalBytes) * 100L) / totalBytes).toInt().coerceIn(0, 100)
        }
    } else {
        null
    }

    val measuredSpeedLabel = BackupAndRestoreOrchestrator.formatSpeedBytesPerSec(liveProgress?.measuredSpeedBytesPerSec)

    val canPause = canonicalStatus in PAUSABLE_CANONICAL_STATUSES && jobStatus != JobStatus.PAUSED
    val canResume = canonicalStatus == TransferCanonicalStatus.PAUSED || jobStatus == JobStatus.PAUSED
    val canRetry = jobStatus in RETRYABLE_JOB_STATUSES
    val canCancel = !jobStatus.isTerminal
    // FAILED_RETRYABLE bukan riwayat: ia dipulihkan berkala dan harus
    // tetap terlihat agar bisa diulang manual, jadi tidak bisa
    // di-dismiss (sama seperti status antrean).
    val canDismiss = liveProgress == null &&
        jobStatus != JobStatus.FAILED_RETRYABLE &&
        (canonicalStatus == TransferCanonicalStatus.COMPLETED || canonicalStatus == TransferCanonicalStatus.FAILED)

    LiquidGlassCard(
        contentPadding = 14.dp,
        onClick = { onItemClick(item) }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(IconBoxShape10)
                        .background(statusColor.copy(alpha = if (glass.isDark) 0.14f else 0.11f))
                        .border(1.dp, statusColor.copy(alpha = 0.28f), IconBoxShape10),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = operationIcon,
                        contentDescription = localizedOperationLabel(operationType.displayLabel),
                        tint = statusColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = item.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    color = glass.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            LiquidStatusPill(
                text = canonicalStatus.name,
                color = statusColor,
                modifier = Modifier.testTag("badge_canonical_status_${item.id}")
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Baris metadata: Jenis Operasi • Status • Ukuran File (jika diketahui) • Bagian
        val currentPart = liveProgress?.currentPart ?: item.uploadedParts
        val totalParts = (liveProgress?.totalParts ?: item.totalParts).coerceAtLeast(1)
        val sizeSummaryText = if (hasKnownTotalSize) {
            "${BackupAndRestoreOrchestrator.formatBytes(processedBytes)} / ${BackupAndRestoreOrchestrator.formatBytes(totalBytes)}"
        } else {
            tr("${BackupAndRestoreOrchestrator.formatBytes(processedBytes)} diproses (Ukuran total tidak diketahui)", "${BackupAndRestoreOrchestrator.formatBytes(processedBytes)} processed (Total size unknown)")
        }
        val percentBadgeText = accuratePercent?.let { " • $it%" } ?: ""
        val speedBadgeText = measuredSpeedLabel?.let { " • $it" } ?: ""

        Text(
            text = tr("Operasi: ${localizedOperationLabel(operationType.displayLabel)} (${localizedCanonicalLabel(canonicalStatus.displayLabel)}) • $sizeSummaryText$percentBadgeText$speedBadgeText", "Operation: ${localizedOperationLabel(operationType.displayLabel)} (${localizedCanonicalLabel(canonicalStatus.displayLabel)}) • $sizeSummaryText$percentBadgeText$speedBadgeText"),
            style = MaterialTheme.typography.bodySmall,
            color = glass.textSecondary
        )

        Spacer(modifier = Modifier.height(2.dp))

        Text(
            text = tr("Bagian $currentPart/$totalParts • Diperbarui: $formattedUpdated", "Part $currentPart/$totalParts • Updated: $formattedUpdated"),
            style = MaterialTheme.typography.labelSmall,
            color = glass.textSecondary.copy(alpha = 0.85f)
        )

        val noteText = if (!liveProgress?.statusNote.isNullOrBlank()) {
            liveProgress?.statusNote.orEmpty()
        } else if (liveProgress == null && itemCanonical in ACTIVE_UPLOAD_VERIFY_STATUSES) {
            tr("Status aktif tersimpan; menunggu proses transfer berjalan.", "Active status saved; waiting for the transfer process to run.")
        } else {
            null
        }

        if (!noteText.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = noteText,
                style = MaterialTheme.typography.bodySmall,
                color = glass.accentCyan
            )
        }

        if (!jobStatus.isTerminal) {
            Spacer(modifier = Modifier.height(8.dp))
            if (hasKnownTotalSize && accuratePercent != null) {
                val progressFraction = (processedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                LinearProgressIndicator(
                    progress = { progressFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(ProgressShape6),
                    color = statusColor,
                    trackColor = glass.fieldSurface
                )
            } else if (canonicalStatus in TRANSIENT_TRANSFER_STATUSES) {
                // Jika total ukuran tidak diketahui, tampilkan indikator progres tanpa persentase simulasi
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(ProgressShape6),
                    color = statusColor,
                    trackColor = glass.fieldSurface
                )
            }
        }

        val rawErr = liveProgress?.safeErrorMessage ?: item.lastError
        val safeErr = remember(item.id, rawErr) {
            rawErr?.takeIf { it.isNotBlank() }?.let { SecureTokenStore.redactSecrets(it) }
        }
        if (!safeErr.isNullOrBlank()) {
            val errTint = if (canonicalStatus == TransferCanonicalStatus.FAILED) glass.statusError else glass.statusWarning
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(DiagBoxShape12)
                    .background(errTint.copy(alpha = if (glass.isDark) 0.11f else 0.08f))
                    .border(1.dp, errTint.copy(alpha = 0.28f), DiagBoxShape12)
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Text(
                    text = safeErr,
                    style = MaterialTheme.typography.bodySmall,
                    color = errTint
                )
            }
        }

        if (canPause || canResume || canRetry || canCancel || canDismiss) {
            HorizontalDivider(
                modifier = Modifier.padding(top = 10.dp, bottom = 2.dp),
                color = glass.divider
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (canPause) {
                    IconButton(onClick = { onPauseJob(item.id) }, modifier = Modifier.testTag("btn_pause_${item.id}")) {
                        Icon(Icons.Default.PauseCircleOutline, contentDescription = tr("Jeda", "Pause"), tint = glass.statusWarning)
                    }
                }
                if (canResume) {
                    IconButton(onClick = { onResumeJob(item.id) }, modifier = Modifier.testTag("btn_resume_${item.id}")) {
                        Icon(Icons.Default.PlayCircleOutline, contentDescription = tr("Lanjutkan", "Resume"), tint = glass.statusSuccess)
                    }
                }
                if (canRetry) {
                    IconButton(onClick = { onRetryJob(item.id) }, modifier = Modifier.testTag("btn_retry_${item.id}")) {
                        Icon(Icons.Default.Refresh, contentDescription = tr("Coba Lagi", "Retry"), tint = glass.accentCyan)
                    }
                }
                if (canCancel) {
                    IconButton(onClick = { onCancelJob(item.id) }, modifier = Modifier.testTag("btn_cancel_${item.id}")) {
                        Icon(Icons.Default.Cancel, contentDescription = tr("Batalkan", "Cancel"), tint = glass.statusError)
                    }
                }
                if (canDismiss) {
                    IconButton(onClick = { onDismissItem(item) }, modifier = Modifier.testTag("btn_dismiss_${item.id}")) {
                        Icon(Icons.Default.DeleteSweep, contentDescription = tr("Hapus dari Aktivitas", "Remove from Activity"), tint = glass.textSecondary)
                    }
                }
            }
        }
    }
}

@Composable
private fun LogEntryCard(
    log: ActivityLogEntity,
    formattedTime: String
) {
    val glass = LocalLiquidGlassColors.current
    val levelColor = when (log.level) {
        "SUCCESS" -> glass.statusSuccess
        "WARN" -> glass.statusWarning
        "ERROR" -> glass.statusError
        else -> glass.accentCyan
    }
    val levelIcon = when (log.level) {
        "SUCCESS" -> Icons.Default.CheckCircle
        "WARN" -> Icons.Default.WarningAmber
        "ERROR" -> Icons.Default.ErrorOutline
        else -> Icons.Default.Info
    }
    val redactedMessage = remember(log.id, log.message) {
        SecureTokenStore.redactSecrets(log.message)
    }

    LiquidGlassCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                    imageVector = levelIcon,
                    contentDescription = log.level,
                    tint = levelColor,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = log.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = glass.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            LiquidStatusPill(
                text = if (log.forwardedToTelegram) tr("Terkirim ke Log Bot", "Sent to Log Bot") else tr("Lokal", "Local"),
                color = if (log.forwardedToTelegram) glass.statusSuccess else glass.textSecondary,
                icon = if (log.forwardedToTelegram) Icons.Default.CheckCircle else Icons.Default.Schedule
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = redactedMessage,
            style = MaterialTheme.typography.bodyMedium,
            color = glass.textSecondary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "[${log.category}] • $formattedTime",
            style = MaterialTheme.typography.labelMedium,
            color = glass.textSecondary.copy(alpha = 0.75f)
        )
    }
}

private fun localizedSystemStatusName(status: SystemMonitoringStatus): String = when (status) {
    SystemMonitoringStatus.MONITORING_CONFIGURED -> tr("Pemantauan Dikonfigurasi", "Monitoring Configured")
    SystemMonitoringStatus.MONITORING_ACTIVE -> tr("Pemantauan Aktif", "Monitoring Active")
    SystemMonitoringStatus.RECONCILIATION_PENDING -> tr("Rekonsiliasi Berjalan", "Reconciliation Running")
    SystemMonitoringStatus.QUEUE_PENDING -> tr("Antrean Menunggu", "Queue Waiting")
    SystemMonitoringStatus.UPLOAD_ACTIVE -> tr("Transfer Berjalan", "Transfer Running")
    SystemMonitoringStatus.PERMISSION_REQUIRED -> tr("Izin Diperlukan", "Permission Required")
    SystemMonitoringStatus.NETWORK_UNAVAILABLE -> tr("Jaringan Tidak Sesuai", "Network Not Suitable")
    SystemMonitoringStatus.SCHEDULING_FAILED -> tr("Penjadwalan Gagal", "Scheduling Failed")
}

private fun localizedSystemStatusDescription(status: SystemMonitoringStatus): String = when (status) {
    SystemMonitoringStatus.MONITORING_CONFIGURED -> tr("Penjadwalan sistem, JobScheduler, dan WorkManager telah dikonfigurasi dan siap siaga.", "System scheduling, JobScheduler, and WorkManager are configured and on standby.")
    SystemMonitoringStatus.MONITORING_ACTIVE -> tr("ContentObserver dan/atau Foreground Service aktif mendeteksi perubahan berkas secara real-time.", "ContentObserver and/or the Foreground Service are actively detecting file changes in real time.")
    SystemMonitoringStatus.RECONCILIATION_PENDING -> tr("Sedang memindai atau merekonsiliasi berkas media yang terlewat dari penyimpanan perangkat.", "Scanning or reconciling missed media files from device storage.")
    SystemMonitoringStatus.QUEUE_PENDING -> tr("Terdapat berkas baru dalam antrean yang menunggu giliran pemrosesan.", "New files are in the queue waiting to be processed.")
    SystemMonitoringStatus.UPLOAD_ACTIVE -> tr("Transfer unggahan atau unduhan sedang aktif berlangsung.", "An upload or download transfer is actively running.")
    SystemMonitoringStatus.PERMISSION_REQUIRED -> tr("Aplikasi memerlukan izin akses media atau penyimpanan untuk mendeteksi berkas baru.", "The app needs media or storage access permission to detect new files.")
    SystemMonitoringStatus.NETWORK_UNAVAILABLE -> tr("Koneksi internet terputus atau tidak memenuhi kebijakan jaringan yang dipilih (misal: Wi-Fi Only).", "The internet connection is down or does not meet the selected network policy (e.g. Wi-Fi Only).")
    SystemMonitoringStatus.SCHEDULING_FAILED -> tr("Terjadi kegagalan saat mendaftarkan pekerjaan di JobScheduler atau WorkManager sistem.", "Failed to register work with the system JobScheduler or WorkManager.")
}

private fun localizedOperationLabel(label: String): String = when (label) {
    "Upload Backup" -> tr("Upload Backup", "Backup Upload")
    "Download Pratinjau" -> tr("Download Pratinjau", "Preview Download")
    "Restore File Asli" -> tr("Restore File Asli", "Restore Original File")
    else -> label
}

private fun localizedCanonicalLabel(label: String): String = when (label) {
    "Menunggu Antrean" -> tr("Menunggu Antrean", "Waiting in Queue")
    "Mengunggah" -> tr("Mengunggah", "Uploading")
    "Mengunduh" -> tr("Mengunduh", "Downloading")
    "Menyusun File" -> tr("Menyusun File", "Assembling File")
    "Memverifikasi SHA-256" -> tr("Memverifikasi SHA-256", "Verifying SHA-256")
    "Selesai" -> tr("Selesai", "Completed")
    "Dijeda" -> tr("Dijeda", "Paused")
    "Gagal" -> tr("Gagal", "Failed")
    else -> label
}
