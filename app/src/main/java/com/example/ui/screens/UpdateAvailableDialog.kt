package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.ui.components.LiquidGlassCard
import com.example.ui.theme.LocalLiquidGlassColors
import com.example.ui.tr
import com.example.update.AvailableUpdate
import com.example.update.UpdateChecker
import com.example.update.UpdateDownloadState
import com.example.update.UpdateDownloader
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Popup pembaruan gaya alert BitChord (kartu sempit, hairline progress,
 * aksi bertumpuk) dengan bahan Liquid Glass Keepbox dan kebijakan tampil
 * Keepbox: cek tiap app dibuka, stabil saja, Nanti, jangan munculkan
 * hari ini. Unduhan APK berjalan di dalam aplikasi.
 */
@Composable
fun UpdateAvailableDialog(
    update: AvailableUpdate,
    downloadState: UpdateDownloadState,
    /** hideToday=true bila centang "Jangan munculkan hari ini" aktif. */
    onDismiss: (hideToday: Boolean) -> Unit,
    onDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onInstall: () -> Unit,
    onOpenReleases: () -> Unit
) {
    val glass = LocalLiquidGlassColors.current
    var hideToday by remember(update.version) { mutableStateOf(false) }
    val versionName = update.version.displayName()

    Dialog(onDismissRequest = { onDismiss(hideToday) }) {
        LiquidGlassCard(
            modifier = Modifier.width(300.dp),
            cornerRadius = 20.dp,
            isDialog = true,
            accentGlow = glass.accentCyan,
            contentPadding = 0.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 19.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = tr("Pembaruan Tersedia", "Update Available"),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = glass.textPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = when (downloadState) {
                        is UpdateDownloadState.Downloading -> tr(
                            "Mengunduh Keepbox $versionName…",
                            "Downloading Keepbox $versionName…"
                        )
                        is UpdateDownloadState.Ready -> tr(
                            "Keepbox $versionName siap dipasang.",
                            "Keepbox $versionName is ready to install."
                        )
                        is UpdateDownloadState.Failed -> tr(
                            "Gagal mengunduh Keepbox $versionName.",
                            "Couldn't download Keepbox $versionName."
                        )
                        UpdateDownloadState.Idle -> tr(
                            "Keepbox $versionName tersedia untuk diunduh. Versi kamu saat ini ${BuildConfig.VERSION_NAME}.",
                            "Keepbox $versionName is available to download. You are currently on version ${BuildConfig.VERSION_NAME}."
                        )
                    },
                    fontSize = 13.sp,
                    lineHeight = 17.sp,
                    color = glass.textSecondary,
                    textAlign = TextAlign.Center
                )

                if (downloadState is UpdateDownloadState.Downloading ||
                    downloadState is UpdateDownloadState.Failed
                ) {
                    Spacer(modifier = Modifier.height(14.dp))
                    val fraction = (downloadState as? UpdateDownloadState.Downloading)
                        ?.fraction ?: 0f
                    // Hairline progress khas BitChord: 4dp selebar kartu.
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(glass.textPrimary.copy(alpha = 0.14f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fraction)
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(glass.accentCyan)
                        )
                    }
                    if (downloadState is UpdateDownloadState.Downloading) {
                        Spacer(modifier = Modifier.height(8.dp))
                        val percent = (downloadState.fraction * 100).toInt()
                        Text(
                            text = if (downloadState.totalBytes > 0) {
                                tr(
                                    "Mengunduh… $percent% · ${formatMb(downloadState.downloadedBytes)} dari ${formatMb(downloadState.totalBytes)}",
                                    "Downloading… $percent% · ${formatMb(downloadState.downloadedBytes)} of ${formatMb(downloadState.totalBytes)}"
                                )
                            } else {
                                tr("Mengunduh… $percent%", "Downloading… $percent%")
                            },
                            fontSize = 12.sp,
                            color = glass.textSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                    if (downloadState is UpdateDownloadState.Failed) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = failedMessage(downloadState.reason),
                            fontSize = 11.sp,
                            color = glass.statusError,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                if (update.releaseNotes.isNotBlank() &&
                    downloadState !is UpdateDownloadState.Downloading
                ) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Hairline()
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = tr("Yang baru", "What's new"),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = glass.textPrimary.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    val notesScrollState = rememberScrollState()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp)
                            .verticalScroll(notesScrollState)
                    ) {
                        Text(
                            text = UpdateChecker.stripMarkdown(update.releaseNotes),
                            fontSize = 13.sp,
                            lineHeight = 17.sp,
                            color = glass.textSecondary
                        )
                    }
                }

                if (downloadState is UpdateDownloadState.Idle) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { hideToday = !hideToday },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = hideToday,
                            onCheckedChange = { hideToday = it },
                            colors = CheckboxDefaults.colors(
                                checkedColor = glass.accentCyan,
                                uncheckedColor = glass.textSecondary,
                                checkmarkColor = Color.White
                            )
                        )
                        Text(
                            text = tr("Jangan munculkan hari ini", "Don't show again today"),
                            fontSize = 13.sp,
                            color = glass.textSecondary
                        )
                    }
                }
            }

            // Aksi full-width bertumpuk, pemisah hairline.
            when (downloadState) {
                UpdateDownloadState.Idle -> {
                    if (update.apkUrl != null) {
                        AlertAction(
                            text = tr("Unduh Sekarang", "Download Now"),
                            primary = true,
                            testTag = "btn_update_download",
                            onClick = onDownload
                        )
                    } else {
                        AlertAction(
                            text = tr("Buka Halaman Rilis", "Open Releases Page"),
                            primary = true,
                            testTag = "btn_update_open_releases",
                            onClick = onOpenReleases
                        )
                    }
                    AlertAction(
                        text = tr("Nanti", "Remind Me Later"),
                        primary = false,
                        testTag = "btn_update_later",
                        onClick = { onDismiss(hideToday) }
                    )
                }
                is UpdateDownloadState.Downloading -> {
                    AlertAction(
                        text = tr("Batal", "Cancel"),
                        primary = false,
                        testTag = "btn_update_cancel",
                        onClick = onCancelDownload
                    )
                    AlertAction(
                        text = tr("Tutup, unduhan lanjut", "Close, keep downloading"),
                        primary = false,
                        testTag = "btn_update_close_downloading",
                        onClick = { onDismiss(false) }
                    )
                }
                is UpdateDownloadState.Ready -> {
                    AlertAction(
                        text = tr("Pasang Sekarang", "Install Now"),
                        primary = true,
                        testTag = "btn_update_install",
                        onClick = onInstall
                    )
                    AlertAction(
                        text = tr("Nanti", "Later"),
                        primary = false,
                        testTag = "btn_update_install_later",
                        onClick = { onDismiss(false) }
                    )
                }
                is UpdateDownloadState.Failed -> {
                    AlertAction(
                        text = tr("Coba Lagi", "Try Again"),
                        primary = true,
                        testTag = "btn_update_retry",
                        onClick = onDownload
                    )
                    AlertAction(
                        text = tr("Buka Halaman Rilis", "Open Releases Page"),
                        primary = false,
                        testTag = "btn_update_open_releases",
                        onClick = onOpenReleases
                    )
                    AlertAction(
                        text = tr("Nanti", "Later"),
                        primary = false,
                        testTag = "btn_update_failed_later",
                        onClick = { onDismiss(false) }
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

@Composable
private fun Hairline() {
    val glass = LocalLiquidGlassColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(0.5.dp)
            .background(glass.textPrimary.copy(alpha = 0.14f))
    )
}

@Composable
private fun AlertAction(
    text: String,
    primary: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val glass = LocalLiquidGlassColors.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Hairline()
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .background(
                if (pressed) glass.textPrimary.copy(alpha = 0.09f) else Color.Transparent
            )
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = 17.sp,
            fontWeight = if (primary) FontWeight.SemiBold else FontWeight.Normal,
            color = glass.accentCyan,
            textAlign = TextAlign.Center
        )
    }
}

private fun formatMb(bytes: Long): String {
    val mb = bytes / (1024.0 * 1024.0)
    return String.format(java.util.Locale.US, "%.1f MB", mb)
}

@Composable
private fun failedMessage(reason: String): String = when {
    reason == "verify" -> tr(
        "File unduhan tidak cocok dengan catatan GitHub, jadi dibuang demi keamanan. Coba lagi.",
        "The downloaded file didn't match GitHub's record, so it was discarded for safety. Try again."
    )
    reason == "wrong_package" -> tr(
        "File unduhan bukan Keepbox, jadi dibuang demi keamanan.",
        "The downloaded file wasn't Keepbox, so it was discarded for safety."
    )
    reason == "install" -> tr(
        "Installer Android tidak bisa dibuka. Coba lagi, atau unduh dari halaman rilis.",
        "The Android installer couldn't be opened. Try again, or download from the releases page."
    )
    reason.startsWith("http_") -> tr(
        "GitHub menolak unduhan sementara. Coba lagi sebentar lagi.",
        "GitHub temporarily refused the download. Try again in a bit."
    )
    else -> tr(
        "Koneksi terputus di tengah unduhan. Unduhan berikutnya lanjut dari posisi terakhir.",
        "The connection dropped mid-download. The next download resumes where it left off."
    )
}

/**
 * Ikon update melayang di pojok kanan atas Beranda, hanya saat ada update
 * atau unduhan berjalan/siap. Lingkaran kaca bersih tanpa kotak latar;
 * saat mengunduh menjadi cincin persen. Ketuk membuka popup lagi.
 */
@Composable
fun BerandaUpdateIcon(modifier: Modifier = Modifier) {
    val update by UpdateDownloader.availableUpdate.collectAsStateWithLifecycle()
    val downloadState by UpdateDownloader.downloadState.collectAsStateWithLifecycle()
    if (update == null) return
    val glass = LocalLiquidGlassColors.current

    Box(
        modifier = modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(glass.glassSurfaceElevated.copy(alpha = 0.55f))
            .border(1.dp, glass.accentCyan.copy(alpha = 0.65f), CircleShape)
            .clickable { UpdateDownloader.showDialog() }
            .testTag("btn_beranda_update"),
        contentAlignment = Alignment.Center
    ) {
        when (val state = downloadState) {
            is UpdateDownloadState.Downloading -> {
                Canvas(modifier = Modifier.size(30.dp)) {
                    val stroke = 2.5.dp.toPx()
                    val inset = stroke / 2
                    drawArc(
                        color = glass.accentCyan.copy(alpha = 0.2f),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = Size(size.width - stroke, size.height - stroke),
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = glass.accentCyan,
                        startAngle = -90f,
                        sweepAngle = 360f * state.fraction,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = Size(size.width - stroke, size.height - stroke),
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                }
                Text(
                    text = "${(state.fraction * 100).toInt()}",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = glass.textPrimary
                )
            }
            else -> {
                Icon(
                    imageVector = Icons.Default.Download,
                    contentDescription = tr(
                        "Pembaruan tersedia: v${update?.version?.displayName()}",
                        "Update available: v${update?.version?.displayName()}"
                    ),
                    tint = glass.accentCyan,
                    modifier = Modifier.size(20.dp)
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 6.dp, end = 6.dp)
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(glass.statusSuccess)
                )
            }
        }
    }
}

/**
 * Host sekali pasang di MainActivity: cek tiap app dibuka (delay agar UI
 * tampil dulu), popup stabil saja. Ikon Beranda membaca state yang sama.
 */
@Composable
fun UpdateCheckHost() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val update by UpdateDownloader.availableUpdate.collectAsStateWithLifecycle()
    val dialogVisible by UpdateDownloader.dialogVisible.collectAsStateWithLifecycle()
    val downloadState by UpdateDownloader.downloadState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        UpdateDownloader.clearCache(context)
        // Dibuka dari notifikasi update: tawaran ditampilkan walau hari
        // ini sempat disembunyikan, karena ketukan itu pilihan pengguna.
        val fromNotification = (context as? android.app.Activity)?.intent
            ?.getBooleanExtra(
                com.example.update.UpdateNotificationWorker.EXTRA_OPEN_UPDATE,
                false
            ) == true
        delay(if (fromNotification) 600 else 2_500)
        val found = runCatching {
            UpdateChecker.checkForUpdate(
                context,
                BuildConfig.VERSION_NAME,
                force = fromNotification,
                ignoreDismissals = fromNotification
            )
        }.getOrNull()
        if (found != null) UpdateDownloader.offerUpdate(found)
    }

    val current = update ?: return
    if (!dialogVisible) return
    UpdateAvailableDialog(
        update = current,
        downloadState = downloadState,
        onDismiss = { hideToday ->
            UpdateDownloader.hideDialog()
            scope.launch {
                runCatching { UpdateChecker.dismiss(context, hideToday) }
            }
        },
        onDownload = {
            UpdateDownloader.resetFailed()
            UpdateDownloader.startDownload(context, current)
        },
        onCancelDownload = { UpdateDownloader.cancelDownload() },
        onInstall = {
            val ready = downloadState as? UpdateDownloadState.Ready ?: return@UpdateAvailableDialog
            when (UpdateDownloader.installApk(context, ready.file)) {
                "installing" -> {
                    UpdateDownloader.hideDialog()
                    scope.launch {
                        runCatching { UpdateChecker.snoozeAfterDownload(context) }
                    }
                }
                // unknown_sources: popup tetap terbuka, setelah saklar izin
                // dinyalakan pengguna menekan Pasang Sekarang lagi.
            }
        },
        onOpenReleases = {
            UpdateDownloader.resetFailed()
            UpdateDownloader.hideDialog()
            runCatching {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse(current.releasePageUrl))
                )
            }
        }
    )
}
