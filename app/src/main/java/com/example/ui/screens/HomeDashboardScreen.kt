package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.backup.ActiveTransferProgress
import com.example.backup.BackupAndRestoreOrchestrator
import com.example.data.prefs.BackupSettingsState
import com.example.network.ActiveNetworkSnapshot
import com.example.security.BotConfigStatus
import com.example.ui.AppLanguageState
import com.example.ui.BotConnectionSummary
import com.example.ui.components.LiquidGlassButton
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidGlassSwitch
import com.example.ui.components.frostedGlassSurface
import com.example.ui.components.LiquidSectionHeader
import com.example.ui.components.LiquidStatusPill
import com.example.ui.theme.LocalLiquidGlassColors
import com.example.ui.theme.LocalLowEndRenderMode
import com.example.ui.tr
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

private val ProgressBarShape8 = RoundedCornerShape(8.dp)
private val CapsuleShape = RoundedCornerShape(999.dp)

@Composable
fun HomeDashboardScreen(
    backupBot: BotConnectionSummary,
    loggingBot: BotConnectionSummary,
    settings: BackupSettingsState,
    networkSnapshot: ActiveNetworkSnapshot,
    completedCount: Int,
    totalBackedUpBytes: Long,
    queuedCount: Int,
    activeCount: Int,
    lastBackupTimeMillis: Long?,
    activeTransfer: ActiveTransferProgress?,
    hasMediaPermissions: Boolean,
    hasNotificationPermission: Boolean = true,
    isBatteryOptimized: Boolean,
    onToggleAutoBackup: (Boolean) -> Unit,
    onPickFilesForBackup: () -> Unit,
    onPickPhotosVideosForBackup: () -> Unit,
    onTriggerBackupNow: () -> Unit,
    onScanOldFiles: () -> Unit,
    onOpenBotConfig: (Boolean) -> Unit,
    onNavigateToCollection: () -> Unit,
    onNavigateToActivity: () -> Unit,
    onRequestPermissions: () -> Unit,
    onRequestBatteryUnrestricted: () -> Unit,
    bottomContentPadding: Dp = 114.dp
) {
    val glass = LocalLiquidGlassColors.current
    val isActive = activeTransfer != null || activeCount > 0
    val dateFormatter = remember(AppLanguageState.code) {
        SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.forLanguageTag(tr("id-ID", "en-US")))
    }
    val formattedLastBackup = remember(lastBackupTimeMillis, AppLanguageState.code) {
        if (lastBackupTimeMillis != null && lastBackupTimeMillis > 0L) {
            dateFormatter.format(Date(lastBackupTimeMillis))
        } else {
            tr("Belum Ada", "None Yet")
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("home_dashboard_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Judul ringkas + status jaringan/siaga satu baris
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Keepbox",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = glass.textPrimary
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (networkSnapshot.isWifi) Icons.Default.Wifi else Icons.Default.SignalCellularAlt,
                        contentDescription = null,
                        tint = if (networkSnapshot.isConnected) glass.statusSuccess else glass.statusError,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = networkSnapshot.transportLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textSecondary,
                        maxLines = 1
                    )
                    if (settings.autoBackupEnabled && settings.standby24x7Enabled) {
                        Spacer(modifier = Modifier.width(10.dp))
                        Icon(
                            imageVector = Icons.Default.Bolt,
                            contentDescription = null,
                            tint = glass.statusSuccess,
                            modifier = Modifier
                                .size(16.dp)
                                .testTag("home_pill_standby_24x7")
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = tr("Siaga 24/7", "Standby 24/7"),
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textSecondary,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Peringatan hanya saat relevan (izin, bot, baterai)
        if (!hasMediaPermissions || !hasNotificationPermission || backupBot.config == null || !backupBot.isHealthy || isBatteryOptimized) {
            item {
                LiquidGlassCard(accentGlow = glass.statusWarning) {
                    LiquidSectionHeader(
                        icon = Icons.Default.WarningAmber,
                        title = tr("Perhatian Konfigurasi & Izin", "Configuration & Permission Notice"),
                        subtitle = tr("Selesaikan item berikut agar backup latar belakang optimal", "Complete the items below so background backup works optimally"),
                        iconTint = glass.statusWarning
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    val warnings = buildList<@Composable () -> Unit> {
                        if (backupBot.config == null || !backupBot.isHealthy) {
                            add {
                                WarningRowItem(
                                    icon = Icons.Default.SmartToy,
                                    text = if (backupBot.config == null) {
                                        tr("Backup Bot belum dikonfigurasi. Ketuk Backup Bot di bawah untuk memasukkan Token & Pairing.", "Backup Bot isn't set up yet. Tap Backup Bot below to enter your Token & Pairing.")
                                    } else {
                                        tr("Backup Bot memerlukan perhatian. Ketuk Backup Bot di bawah untuk memeriksa.", "Backup Bot needs attention. Tap Backup Bot below to check.")
                                    },
                                    actionLabel = tr("Atur Bot", "Set Up Bot"),
                                    onAction = { onOpenBotConfig(true) }
                                )
                            }
                        }
                        if (!hasMediaPermissions) {
                            add {
                                WarningRowItem(
                                    icon = Icons.Default.Security,
                                    text = tr("Izin akses Foto/Video belum diberikan untuk deteksi Auto Backup.", "Photo/Video access permission hasn't been granted for Auto Backup detection."),
                                    actionLabel = tr("Berikan Izin", "Grant Permission"),
                                    onAction = onRequestPermissions
                                )
                            }
                        }
                        if (!hasNotificationPermission) {
                            add {
                                WarningRowItem(
                                    icon = Icons.Default.WarningAmber,
                                    text = tr("Izin notifikasi belum aktif — pemberitahuan backup & Auto-Recovery tidak dapat tampil di layar.", "Notification permission isn't active yet — backup & Auto-Recovery notifications can't appear on screen."),
                                    actionLabel = tr("Izinkan Notifikasi", "Allow Notifications"),
                                    onAction = onRequestPermissions
                                )
                            }
                        }
                        if (isBatteryOptimized) {
                            add {
                                WarningRowItem(
                                    icon = Icons.Default.BatteryAlert,
                                    text = tr("Pembatasan baterai aktif. Atur Baterai ke \"Tidak Dibatasi\" agar Auto Backup tidak dimatikan Android setelah beberapa jam.", "Battery restrictions are active. Set Battery to \"Unrestricted\" so Android doesn't kill Auto Backup after a few hours."),
                                    actionLabel = tr("Atur Baterai", "Set Battery"),
                                    onAction = onRequestBatteryUnrestricted
                                )
                            }
                        }
                    }
                    warnings.forEachIndexed { idx, rowContent ->
                        if (idx > 0) {
                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 6.dp),
                                color = glass.divider
                            )
                        }
                        rowContent()
                    }
                }
            }
        }

        // Bola kaca Siaga + angka total + status bot satu kapsul
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                SiagaOrb(
                    isActive = isActive,
                    autoBackupEnabled = settings.autoBackupEnabled,
                    activeCount = activeCount,
                    queuedCount = queuedCount
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = BackupAndRestoreOrchestrator.formatBytes(totalBackedUpBytes),
                    style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                    color = glass.textPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = tr("Total ukuran backup • $completedCount file", "Total backup size • $completedCount files"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = glass.textSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(14.dp))
                BotStatusCapsule(
                    backupBot = backupBot,
                    loggingBot = loggingBot,
                    onOpenBotConfig = onOpenBotConfig
                )
            }
        }

        // Progres transfer aktif, hanya saat berjalan
        item {
            AnimatedVisibility(visible = activeTransfer != null) {
                activeTransfer?.let { progress ->
                    val fraction = if (progress.totalBytes > 0) {
                        (progress.transferredBytes.toFloat() / progress.totalBytes.toFloat()).coerceIn(0f, 1f)
                    } else 0f
                    val transferAccent = if (progress.isRestore) glass.accentViolet else glass.accentCyan
                    LiquidGlassCard(elevated = true, accentGlow = transferAccent) {
                        LiquidSectionHeader(
                            icon = if (progress.isRestore) Icons.Default.Restore else Icons.Default.CloudSync,
                            title = if (progress.isRestore) tr("Memulihkan File...", "Restoring File...") else tr("Sedang Mengunggah...", "Uploading..."),
                            iconTint = transferAccent,
                            trailing = {
                                LiquidStatusPill(
                                    text = tr("Bagian ${progress.currentPart}/${progress.totalParts}", "Part ${progress.currentPart}/${progress.totalParts}"),
                                    color = transferAccent
                                )
                            }
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = progress.displayName,
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = glass.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "${progress.statusNote} • ${BackupAndRestoreOrchestrator.formatBytes(progress.transferredBytes)} / ${BackupAndRestoreOrchestrator.formatBytes(progress.totalBytes)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textSecondary
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { fraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(ProgressBarShape8),
                            color = transferAccent,
                            trackColor = glass.fieldSurface
                        )
                    }
                }
            }
        }

        // Aksi utama + dua aksi bulat kecil
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                LiquidGlassButton(
                    text = tr("Backup Sekarang", "Back Up Now"),
                    icon = Icons.Default.CloudSync,
                    onClick = onTriggerBackupNow,
                    modifier = Modifier.fillMaxWidth(),
                    isPrimary = true,
                    testTag = "btn_backup_now"
                )
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    RoundAction(
                        icon = Icons.Default.PhotoLibrary,
                        label = tr("Foto/Video", "Photo/Video"),
                        testTag = "btn_pick_media",
                        onClick = onPickPhotosVideosForBackup
                    )
                    Spacer(modifier = Modifier.width(44.dp))
                    RoundAction(
                        icon = Icons.Default.CloudUpload,
                        label = tr("Pilih File", "Choose File"),
                        testTag = "btn_pick_files",
                        // Duotone Senja Cyan: kiri cyan, kanan oranye.
                        accent = if (glass.edgeShimmer) glass.accentViolet else glass.accentCyan,
                        onClick = onPickFilesForBackup
                    )
                }
            }
        }

        // Ringkas: toggle, antrean/terakhir, mode, pindai lama, pintasan
        item {
            LiquidGlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = tr("Auto Backup Otomatis", "Automatic Auto Backup"),
                            style = MaterialTheme.typography.titleMedium,
                            color = glass.textPrimary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (settings.autoBackupEnabled) {
                                tr("Aktif memantau media baru (${settings.networkPolicy.label})", "Actively monitoring new media (${settings.networkPolicy.label})")
                            } else {
                                tr("Nonaktif — aktifkan untuk deteksi media baru otomatis", "Inactive — enable it for automatic new-media detection")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    LiquidGlassSwitch(
                        checked = settings.autoBackupEnabled,
                        onCheckedChange = onToggleAutoBackup,
                        modifier = Modifier.testTag("switch_auto_backup_home")
                    )
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = glass.divider)
                SlimInfoRow(
                    label = tr("Antrean / Diproses", "Queued / Processing"),
                    value = tr("$queuedCount Antre • $activeCount Aktif", "$queuedCount Queued • $activeCount Active")
                )
                SlimInfoRow(
                    label = tr("Backup Berhasil Terakhir", "Last Successful Backup"),
                    value = formattedLastBackup
                )
                SlimInfoRow(
                    label = tr("Mode Jaringan", "Network Mode"),
                    value = settings.networkPolicy.label
                )
                SlimInfoRow(
                    label = tr("Kecepatan Upload", "Upload Speed"),
                    value = settings.uploadSpeedMode.label,
                    testTag = "home_pill_upload_speed"
                )
                Spacer(modifier = Modifier.height(12.dp))
                LiquidGlassButton(
                    text = tr("Pindai Lama", "Scan Old Files"),
                    icon = Icons.Default.History,
                    onClick = onScanOldFiles,
                    modifier = Modifier.fillMaxWidth(),
                    isPrimary = false,
                    testTag = "btn_scan_old_files"
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LiquidGlassButton(
                        text = tr("Koleksi & Restore", "Collection & Restore"),
                        icon = Icons.Default.FolderSpecial,
                        onClick = onNavigateToCollection,
                        modifier = Modifier.weight(1f),
                        isPrimary = false,
                        testTag = "shortcut_collection"
                    )
                    LiquidGlassButton(
                        text = tr("Log & Antrean", "Log & Queue"),
                        icon = Icons.AutoMirrored.Filled.ListAlt,
                        onClick = onNavigateToActivity,
                        modifier = Modifier.weight(1f),
                        isPrimary = false,
                        testTag = "shortcut_activity"
                    )
                }
            }
        }
    }
    // Ikon update melayang pojok kanan atas, hanya saat update tersedia.
    // Overlay: tidak menggeser layout saat tidak ada update.
    BerandaUpdateIcon(
        modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(top = 52.dp, end = 16.dp)
    )
    }
}

/**
 * Bola kaca Siaga beraura lembut. Seluruh animasi terisolasi di sini:
 * nilai animasi hanya dibaca di fase graphicsLayer/Canvas, tanpa blur
 * real-time, partikel terbatas. Warna murni dari tema aktif.
 */
@Composable
private fun SiagaOrb(
    isActive: Boolean,
    autoBackupEnabled: Boolean,
    activeCount: Int,
    queuedCount: Int
) {
    val glass = LocalLiquidGlassColors.current
    // Mode Performa / low-end: orb diam, tanpa animasi tak hingga.
    val performanceMode = LocalLowEndRenderMode.current
    val transition = if (performanceMode) null else rememberInfiniteTransition(label = "siagaOrb")
    val spin = transition?.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isActive) 9000 else 24000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbSpin"
    ) ?: remember { mutableFloatStateOf(0f) }
    val breathe = transition?.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isActive) 1600 else 2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orbBreathe"
    ) ?: remember { mutableFloatStateOf(0.5f) }
    val particlePhase = transition?.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isActive) 3200 else 6500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbParticles"
    ) ?: remember { mutableFloatStateOf(0f) }
    val accent = glass.accentCyan
    val violet = glass.accentViolet
    val auraAlpha = when {
        glass.edgeShimmer && glass.isDark -> 0.46f
        glass.edgeShimmer -> 0.26f
        glass.isDark -> 0.20f
        else -> 0.14f
    }

    Box(
        modifier = Modifier.size(248.dp),
        contentAlignment = Alignment.Center
    ) {
        // Aura elemental berputar pelan di belakang bola
        Canvas(
            modifier = Modifier
                .size(248.dp)
                .graphicsLayer { rotationZ = spin.value }
        ) {
            val c = center
            val r = size.minDimension / 2f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = auraAlpha), Color.Transparent),
                    center = Offset(c.x - r * 0.45f, c.y - r * 0.35f),
                    radius = r * 0.95f
                ),
                radius = r * 0.95f,
                center = Offset(c.x - r * 0.45f, c.y - r * 0.35f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(violet.copy(alpha = auraAlpha), Color.Transparent),
                    center = Offset(c.x + r * 0.5f, c.y + r * 0.4f),
                    radius = r * 0.9f
                ),
                radius = r * 0.9f,
                center = Offset(c.x + r * 0.5f, c.y + r * 0.4f)
            )
        }
        // Ring cahaya miring mengelilingi bola
        Box(
            modifier = Modifier
                .size(216.dp)
                .graphicsLayer {
                    rotationX = 68f
                    rotationZ = spin.value * 0.6f
                    cameraDistance = 14f * density
                    alpha = 0.55f + breathe.value * 0.30f
                }
                .border(1.5.dp, accent.copy(alpha = if (glass.edgeShimmer) 0.85f else 0.55f), CircleShape)
        )
        Box(
            modifier = Modifier
                .size(196.dp)
                .graphicsLayer {
                    rotationX = 74f
                    rotationZ = -spin.value * 0.4f
                    cameraDistance = 14f * density
                    alpha = 0.35f + breathe.value * 0.25f
                }
                .border(1.dp, violet.copy(alpha = if (glass.edgeShimmer) 0.80f else 0.45f), CircleShape)
        )
        // Bola kaca utama, bernapas halus
        Box(
            modifier = Modifier
                .size(176.dp)
                .graphicsLayer {
                    val s = 1f + breathe.value * if (isActive) 0.025f else 0.012f
                    scaleX = s
                    scaleY = s
                }
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            accent.copy(alpha = if (glass.edgeShimmer && glass.isDark) 0.50f else if (glass.isDark) 0.30f else 0.20f),
                            glass.glassSurfaceElevated,
                            glass.glassSurface
                        )
                    )
                )
                .then(
                    if (glass.edgeShimmer) {
                        Modifier.border(
                            1.5.dp,
                            Brush.horizontalGradient(
                                colors = listOf(
                                    accent.copy(alpha = 0.85f),
                                    violet.copy(alpha = 0.85f)
                                )
                            ),
                            CircleShape
                        )
                    } else {
                        Modifier.border(1.dp, glass.glassBorderTop, CircleShape)
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            // Aurora berputar di dalam kaca
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { rotationZ = -spin.value * 0.5f }
            ) {
                val c = center
                val r = size.minDimension / 2f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(violet.copy(alpha = auraAlpha + 0.06f), Color.Transparent),
                        center = Offset(c.x + r * 0.55f, c.y - r * 0.5f),
                        radius = r * 0.85f
                    ),
                    radius = r * 0.85f,
                    center = Offset(c.x + r * 0.55f, c.y - r * 0.5f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = auraAlpha + 0.04f), Color.Transparent),
                        center = Offset(c.x - r * 0.55f, c.y + r * 0.55f),
                        radius = r * 0.8f
                    ),
                    radius = r * 0.8f,
                    center = Offset(c.x - r * 0.55f, c.y + r * 0.55f)
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Brush.linearGradient(listOf(accent, violet))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.CloudDone,
                        contentDescription = tr("Ikon Cloud Backup", "Cloud Backup Icon"),
                        tint = glass.onAccent,
                        modifier = Modifier.size(30.dp)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = when {
                        isActive -> tr("Mencadangkan", "Backing Up")
                        autoBackupEnabled -> tr("Siaga", "Standby")
                        else -> tr("Nonaktif", "Inactive")
                    },
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = glass.textPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = when {
                        isActive -> tr("$activeCount aktif • $queuedCount antre", "$activeCount active • $queuedCount queued")
                        autoBackupEnabled -> tr("Semua sistem berjalan normal", "All systems running normally")
                        else -> tr("Auto Backup mati", "Auto Backup is off")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 18.dp)
                )
            }
        }
        // Partikel naik terbatas di sekitar bola
        Canvas(modifier = Modifier.size(248.dp)) {
            val phase = particlePhase.value
            val w = size.width
            val h = size.height
            for (i in 0 until 14) {
                val seed = (i * 37 % 100) / 100f
                val frac = (phase + seed) % 1f
                val x = w * (0.16f + 0.68f * ((i * 53 % 100) / 100f)) +
                    sin((frac * 2f * PI + i).toFloat()) * 6f
                val y = h * (0.92f - frac * 0.84f)
                val a = sin(frac * PI.toFloat()).coerceIn(0f, 1f) *
                    (if (isActive) 0.80f else if (glass.edgeShimmer) 0.60f else 0.40f)
                drawCircle(
                    color = (if (i % 2 == 0) accent else violet).copy(alpha = a),
                    radius = 2.2f + (i % 3) * 1.1f,
                    center = Offset(x, y)
                )
            }
        }
    }
}

@Composable
private fun BotStatusCapsule(
    backupBot: BotConnectionSummary,
    loggingBot: BotConnectionSummary,
    onOpenBotConfig: (Boolean) -> Unit
) {
    val glass = LocalLiquidGlassColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .frostedGlassSurface(
                shape = CapsuleShape,
                tint = glass.glassSurface,
                shadowElevation = 3.dp,
                highlight = glass.fieldBorder,
                highlightBottom = glass.fieldBorder,
                edgeShimmer = true
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BotStatusHalf(
            modifier = Modifier.weight(1f),
            title = tr("Backup Bot", "Backup Bot"),
            summary = backupBot,
            connectedColor = if (glass.edgeShimmer) glass.accentCyan else glass.statusSuccess,
            testTag = "card_backup_bot",
            onClick = { onOpenBotConfig(true) }
        )
        Box(
            modifier = Modifier
                .width(1.dp)
                .height(22.dp)
                .background(glass.divider)
        )
        BotStatusHalf(
            modifier = Modifier.weight(1f),
            title = tr("Logging Bot", "Logging Bot"),
            summary = loggingBot,
            connectedColor = if (glass.edgeShimmer) glass.accentViolet else glass.statusSuccess,
            testTag = "card_logging_bot",
            onClick = { onOpenBotConfig(false) }
        )
    }
}

@Composable
private fun BotStatusHalf(
    modifier: Modifier = Modifier,
    title: String,
    summary: BotConnectionSummary,
    connectedColor: Color,
    testTag: String,
    onClick: () -> Unit
) {
    val glass = LocalLiquidGlassColors.current
    val dotColor = when (summary.status) {
        BotConfigStatus.BERHASIL -> connectedColor
        BotConfigStatus.BELUM_DIVERIFIKASI -> glass.statusWarning
        BotConfigStatus.GAGAL -> glass.statusError
        BotConfigStatus.BELUM_DIKONFIGURASI -> glass.textSecondary
    }
    Row(
        modifier = modifier
            .testTag(testTag)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(dotColor)
                .border(1.dp, dotColor.copy(alpha = 0.55f), CircleShape)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = glass.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun RoundAction(
    icon: ImageVector,
    label: String,
    testTag: String,
    accent: Color? = null,
    onClick: () -> Unit
) {
    val glass = LocalLiquidGlassColors.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .testTag(testTag)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .frostedGlassSurface(
                    shape = CircleShape,
                    tint = glass.glassSurface,
                    shadowElevation = 3.dp,
                    highlight = glass.fieldBorder,
                    highlightBottom = glass.fieldBorder,
                    edgeShimmer = true
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accent ?: glass.accentCyan,
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = glass.textSecondary
        )
    }
}

@Composable
private fun SlimInfoRow(
    label: String,
    value: String,
    testTag: String? = null
) {
    val glass = LocalLiquidGlassColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = glass.textSecondary,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = glass.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun WarningRowItem(
    icon: ImageVector,
    text: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    val glass = LocalLiquidGlassColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = glass.statusWarning,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        LiquidGlassButton(
            text = actionLabel,
            onClick = onAction,
            isPrimary = false
        )
    }
}
