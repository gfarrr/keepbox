package com.example.ui.screens

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.ServiceLocator
import com.example.backup.ActiveTransferProgress
import com.example.backup.AudioLyricLine
import com.example.backup.BackupAndRestoreOrchestrator
import com.example.media.BackgroundMusicState
import com.example.media.CoverColorExtractor
import com.example.media.CoverThemePalette
import com.example.media.createBackupExoPlayer
import com.example.backup.BackupMediaMetadataHelper
import com.example.backup.DeleteCollectionMode
import com.example.backup.OldFilesScanPreview
import com.example.backup.ProgressiveTelegramDataSource
import com.example.backup.UniversalFileFormatResolver
import com.example.data.db.BackupItemEntity
import com.example.data.db.BackupPartEntity
import com.example.data.db.CollectionBackupBadgeState
import com.example.data.db.collectionBadgeState
import com.example.ui.DuplicateConfirmDialogState
import com.example.ui.InAppMediaPreviewState
import com.example.ui.PairingDialogUiState
import com.example.ui.tr
import com.example.ui.components.LiquidGlassButton
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidStatusPill
import com.example.ui.components.frostedGlassSurface
import com.example.ui.theme.LiquidElectricCyan
import com.example.ui.theme.LocalLiquidGlassColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext



fun formatMediaDurationMinutes(positionMs: Long, durationMs: Long): String {
    return tr("${formatMmSs(positionMs)} / ${formatMmSs(durationMs)} menit", "${formatMmSs(positionMs)} / ${formatMmSs(durationMs)} min")
}

fun formatMmSs(millis: Long): String {
    val safeMs = millis.coerceAtLeast(0L)
    val totalSeconds = safeMs / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

@kotlin.OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun InAppMediaPreviewDialog(
    state: InAppMediaPreviewState?,
    isFavorite: Boolean = false,
    onToggleFavorite: () -> Unit = {},
    isCloudOnly: Boolean = false,
    liveTransferProgress: ActiveTransferProgress? = null,
    sharedMusicPlayer: ExoPlayer? = null,
    musicHasPreviousTrack: Boolean = false,
    musicHasNextTrack: Boolean = false,
    musicQueuePositionLabel: String? = null,
    musicAutoAdvanceEnabled: Boolean = true,
    musicShuffleEnabled: Boolean = false,
    musicIsPlaying: Boolean? = null,
    musicIsPreparing: Boolean = false,
    musicDurationMs: Long = 0L,
    musicCoverPalette: CoverThemePalette? = null,
    onMusicPreviousTrack: (() -> Unit)? = null,
    onMusicNextTrack: (() -> Unit)? = null,
    onMusicTogglePlayPause: (() -> Unit)? = null,
    onMusicToggleAutoAdvance: (() -> Unit)? = null,
    onMusicToggleShuffle: (() -> Unit)? = null,
    onMusicStopPlayback: (() -> Unit)? = null,
    onDownloadToDevice: (BackupItemEntity) -> Unit,
    onBackupItemNow: (BackupItemEntity) -> Unit = {},
    onOpenWithExternalApp: (BackupItemEntity) -> Unit,
    onOpenDetails: (BackupItemEntity) -> Unit,
    onDeleteItem: (BackupItemEntity) -> Unit = {},
    onSeekRequestToFraction: (Float) -> Unit = {},
    onDismiss: () -> Unit,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    audioOverlay: Boolean = false,
    showLyrics: Boolean = true,
    onShowLyricsChange: (Boolean) -> Unit = {},
    showTranslation: Boolean = false,
    onShowTranslationChange: (Boolean) -> Unit = {}
) {
    if (state == null) return
    val glass = LocalLiquidGlassColors.current
    val item = state.item
    val badgeState = item.collectionBadgeState
    val statusTextLabel = if (badgeState == CollectionBackupBadgeState.SUDAH_BACKUP && isCloudOnly) {
        tr("Hanya di Cloud", "Cloud Only")
    } else if (badgeState == CollectionBackupBadgeState.SUDAH_BACKUP) {
        tr("Lokal + Cloud", "Local + Cloud")
    } else {
        badgeState.label
    }
    val viewerRoleLabel = when {
        state.isAudio -> tr("Pemutar Musik", "Music Player")
        state.isVideo -> tr("Pemutar Vidio", "Video Player")
        else -> tr("Penampil Foto", "Photo Viewer")
    }

    val activeAudioPalette = if (state.isAudio) {
        state.coverPalette ?: musicCoverPalette ?: CoverColorExtractor.DefaultPalette
    } else null
    val resolvedAudioUi = activeAudioPalette?.let { palette ->
        CoverColorExtractor.resolveForTheme(
            palette = palette,
            isDark = glass.isDark,
            defaultAccentArgb = glass.accentCyan.toArgb(),
            defaultPanelTopArgb = glass.glassSurfaceElevated.toArgb(),
            defaultPanelBottomArgb = glass.glassSurface.toArgb(),
            defaultBackdropTopArgb = glass.bgTop.toArgb(),
            defaultBackdropBottomArgb = glass.bgBottom.toArgb()
        )
    }
    val backdropAnimMillis = 450
    // Backdrop selalu pekat penuh: versi tembus pandang membuat halaman
    // Koleksi/navigasi di belakang dialog foto-vidio tetap terbaca di
    // tepi atas dan bawah layar.
    val defaultBackdropTop = if (glass.isDark) Color(0xFF040B16) else glass.bgTop.copy(alpha = 1f)
    val defaultBackdropBottom = if (glass.isDark) Color(0xFF030710) else glass.bgBottom.copy(alpha = 1f)
    val animatedDialogBackdropTop by animateColorAsState(
        targetValue = resolvedAudioUi?.let { Color(it.backdropTopArgb).copy(alpha = 1f) } ?: defaultBackdropTop,
        animationSpec = tween(durationMillis = backdropAnimMillis),
        label = "music_dialog_backdrop_top"
    )
    val animatedDialogBackdropBottom by animateColorAsState(
        targetValue = resolvedAudioUi?.let { Color(it.backdropBottomArgb).copy(alpha = 1f) } ?: defaultBackdropBottom,
        animationSpec = tween(durationMillis = backdropAnimMillis),
        label = "music_dialog_backdrop_bottom"
    )
    val cardAccentGlow = if (resolvedAudioUi != null && activeAudioPalette?.isFromCover == true) {
        Color(resolvedAudioUi.accentArgb)
    } else null

    // Player audio hidup sebagai overlay satu jendela di dalam app (bukan
    // Dialog), jadi cover bisa shared-element terbang dari mini player
    // dan balik mendarat di tempat semula saat ditutup. Host membungkus
    // overlay ini dengan AnimatedVisibility; menutup cukup memanggil
    // onDismiss dan animasi keluar berjalan dengan state yang ditahan
    // host.
    // Foto/vidio juga overlay satu jendela, bukan Dialog: di Vivo
    // (Android 11, tombol navigasi) jendela Dialog MATCH_PARENT tetap
    // tidak menutup strip bawah layar dan seluruh isinya bergeser
    // ~26px sebagai satu kesatuan saat metadata/buffer pertama vidio
    // cloud tiba (terukur dari rekaman Far: tinggi semua kartu tetap,
    // hanya posisi yang berpindah, halaman belakang tembus di bawah).
    // Overlay di jendela activity yang sama geometrinya tetap sejak
    // frame pertama dan backdrop menutup sampai tepi layar.
    val useInAppOverlay = true
    val isAudioOverlay = audioOverlay && state.isAudio
    val coverSharedModifier: Modifier =
        if (isAudioOverlay && sharedTransitionScope != null && animatedVisibilityScope != null) {
            with(sharedTransitionScope) {
                Modifier.sharedElement(
                    rememberSharedContentState(key = "music-cover-${item.id}"),
                    animatedVisibilityScope = animatedVisibilityScope,
                    boundsTransform = BoundsTransform { _, _ ->
                        spring(dampingRatio = 0.86f, stiffness = 380f)
                    },
                    zIndexInOverlay = 2f
                )
            }
        } else {
            Modifier
        }

    val previewContent: @Composable () -> Unit = {
        // Inset sistem dibaca SEKALI saat pratinjau dibuka lalu
        // dikunci. Kunci maksimum beta.1 masih bisa menggeser isi
        // bila inset tumbuh di tengah buffering; snapshot awal di
        // jendela activity sudah nilai sebenarnya (halaman di
        // belakang sudah ter-layout), jadi geometri header, viewport,
        // kontrol, dan bar aksi identik sebelum/selama/sesudah
        // buffering. Tombol navigasi: inset bawah besar, bar aksi di
        // atas tombol sistem. Gestur: inset bawah kecil, lebih lega.
        // Bukan safeDrawing: itu ikut membawa inset keyboard (IME).
        val previewDensity = LocalDensity.current
        val previewLayoutDirection = LocalLayoutDirection.current
        val previewInsets = WindowInsets.systemBars
            .union(WindowInsets.displayCutout)
            .union(WindowInsets.statusBars)
            .union(WindowInsets.navigationBars)
        val stableInsetStart = remember(item.id) {
            with(previewDensity) {
                previewInsets.getLeft(previewDensity, previewLayoutDirection).toDp()
            }
        }
        val stableInsetTop = remember(item.id) {
            with(previewDensity) { previewInsets.getTop(previewDensity).toDp() }
        }
        val stableInsetEnd = remember(item.id) {
            with(previewDensity) {
                previewInsets.getRight(previewDensity, previewLayoutDirection).toDp()
            }
        }
        val stableInsetBottom = remember(item.id) {
            with(previewDensity) { previewInsets.getBottom(previewDensity).toDp() }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(animatedDialogBackdropTop, animatedDialogBackdropBottom)
                    )
                )
                .then(
                    // Overlay menelan sentuhan agar halaman di belakang
                    // tidak ikut tertekan selama player terbuka.
                    if (useInAppOverlay) {
                        Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {}
                    } else {
                        Modifier
                    }
                )
                // Padding inset snapshot awal (lihat di atas);
                // background digambar sebelum padding sehingga backdrop
                // pekat menutup sampai belakang status/navigation bar.
                .padding(
                    start = 14.dp + stableInsetStart,
                    top = 14.dp + stableInsetTop,
                    end = 14.dp + stableInsetEnd,
                    bottom = 14.dp + stableInsetBottom
                )
                .testTag("in_app_media_preview_dialog")
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Header bar
                LiquidGlassCard(
                    elevated = true,
                    cornerRadius = 18.dp,
                    contentPadding = 12.dp,
                    accentGlow = cardAccentGlow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                color = glass.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${BackupAndRestoreOrchestrator.formatBytes(item.sizeBytes)} • $statusTextLabel • $viewerRoleLabel",
                                style = MaterialTheme.typography.labelMedium,
                                color = when (badgeState) {
                                    CollectionBackupBadgeState.SUDAH_BACKUP -> if (isCloudOnly) {
                                        glass.badgeCloudOnly
                                    } else {
                                        glass.statusSuccess
                                    }
                                    CollectionBackupBadgeState.PROSES_BACKUP -> glass.statusWarning
                                    CollectionBackupBadgeState.BELUM_BACKUP -> glass.badgeInfo
                                }
                            )
                        }
                        IconButton(
                            onClick = onToggleFavorite,
                            modifier = Modifier.testTag("btn_toggle_love_media_preview")
                        ) {
                            Icon(
                                imageVector = if (isFavorite) {
                                    Icons.Default.Favorite
                                } else {
                                    Icons.Default.FavoriteBorder
                                },
                                contentDescription = if (isFavorite) {
                                    tr("Hapus dari Love", "Remove from Love")
                                } else {
                                    tr("Tandai Love", "Mark as Love")
                                },
                                tint = if (isFavorite) Color(0xFFF472B6) else glass.textPrimary
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("btn_close_media_preview")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = tr("Tutup Pratinjau", "Close Preview"),
                                tint = glass.textPrimary
                            )
                        }
                    }
                }

                // Media Viewport (Zoomable Photo, Video Player with 10s Auto-Play Buffering, or Music Player with 5s Auto-Play Buffering)
                val viewportHasOwnFrames = (state.isAudio || state.isVideo) && state.errorMessage == null
                val viewportBg = when {
                    viewportHasOwnFrames -> Color.Transparent
                    glass.isDark -> Color(0xD9050A14)
                    else -> glass.glassSurface.copy(alpha = 0.72f)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(vertical = 10.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(viewportBg)
                        .then(
                            if (viewportHasOwnFrames) Modifier
                            else Modifier.border(
                                1.dp,
                                if (glass.isDark) glass.glassBorderTop.copy(alpha = 0.45f) else glass.fieldBorder,
                                RoundedCornerShape(22.dp)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        state.errorMessage != null -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.WarningAmber,
                                    contentDescription = null,
                                    tint = glass.statusError,
                                    modifier = Modifier.size(42.dp)
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = state.errorMessage,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = glass.statusError,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        // Vidio & Musik TIDAK menampilkan layar progres unduhan pratinjau penuh:
                        // langsung buka player dengan buffering inline (10 dtk vidio / 5 dtk musik) & bar abu-abu!
                        state.isAudio -> {
                            InAppMusicPlayerView(
                                state = state,
                                sharedPlayer = sharedMusicPlayer,
                                initialDurationMs = musicDurationMs,
                                isPlayingOverride = musicIsPlaying,
                                hasPreviousTrack = musicHasPreviousTrack,
                                hasNextTrack = musicHasNextTrack,
                                queuePositionLabel = musicQueuePositionLabel,
                                autoAdvanceEnabled = musicAutoAdvanceEnabled,
                                shuffleEnabled = musicShuffleEnabled,
                                coverPalette = musicCoverPalette,
                                onPreviousTrack = onMusicPreviousTrack,
                                onNextTrack = onMusicNextTrack,
                                onTogglePlayPause = onMusicTogglePlayPause,
                                onToggleAutoAdvance = onMusicToggleAutoAdvance,
                                onToggleShuffle = onMusicToggleShuffle,
                                onStopPlayback = onMusicStopPlayback,
                                onSeekRequestToFraction = onSeekRequestToFraction,
                                coverSharedModifier = coverSharedModifier,
                                isPreparing = musicIsPreparing,
                                showLyrics = showLyrics,
                                onShowLyricsChange = onShowLyricsChange,
                                showTranslation = showTranslation,
                                onShowTranslationChange = onShowTranslationChange
                            )
                        }

                        state.isVideo -> {
                            InAppVideoPlayerWithControls(
                                state = state,
                                liveTransferProgress = liveTransferProgress,
                                onSeekRequestToFraction = onSeekRequestToFraction
                            )
                        }

                        state.isLoading -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp)
                                    .testTag("in_app_preview_loading")
                            ) {
                                CircularProgressIndicator(color = glass.accentCyan)
                                Spacer(modifier = Modifier.height(14.dp))
                                Text(
                                    text = liveTransferProgress?.statusNote
                                        ?: tr("Menyiapkan foto asli tanpa perlu membuka aplikasi luar...", "Preparing the original photo without opening an external app..."),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = glass.textPrimary,
                                    textAlign = TextAlign.Center
                                )
                                if (liveTransferProgress != null) {
                                    Spacer(modifier = Modifier.height(12.dp))
                                    val pct = liveTransferProgress.accurateProgressPercent
                                    if (pct != null) {
                                        LinearProgressIndicator(
                                            progress = { (pct / 100f).coerceIn(0f, 1f) },
                                            modifier = Modifier
                                                .fillMaxWidth(0.85f)
                                                .height(8.dp)
                                                .clip(RoundedCornerShape(4.dp))
                                                .testTag("preview_loading_progress_bar"),
                                            color = glass.accentCyan,
                                            trackColor = glass.glassSurfaceElevated
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                    }
                                    val speedLabel = BackupAndRestoreOrchestrator.formatSpeedBytesPerSec(
                                        liveTransferProgress.measuredSpeedBytesPerSec
                                    )?.let { " • $it" } ?: ""
                                    val pctText = pct?.let { "$it% • " } ?: ""
                                    Text(
                                        text = "${pctText}${BackupAndRestoreOrchestrator.formatBytes(liveTransferProgress.transferredBytes)} / ${BackupAndRestoreOrchestrator.formatBytes(liveTransferProgress.totalBytes)}$speedLabel",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = glass.accentCyan
                                    )
                                }
                            }
                        }

                        state.mediaUri != null -> {
                            var scale by remember(state.mediaUri) { mutableFloatStateOf(1f) }
                            var offsetX by remember(state.mediaUri) { mutableFloatStateOf(0f) }
                            var offsetY by remember(state.mediaUri) { mutableFloatStateOf(0f) }

                            AsyncImage(
                                model = state.mediaUri,
                                contentDescription = item.displayName,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(6.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .pointerInput(state.mediaUri) {
                                        detectTransformGestures { _, pan, zoom, _ ->
                                            val newScale = (scale * zoom).coerceIn(1f, 4f)
                                            scale = newScale
                                            if (newScale > 1f) {
                                                offsetX += pan.x
                                                offsetY += pan.y
                                            } else {
                                                offsetX = 0f
                                                offsetY = 0f
                                            }
                                        }
                                    }
                                    .graphicsLayer(
                                        scaleX = scale,
                                        scaleY = scale,
                                        translationX = offsetX,
                                        translationY = offsetY
                                    )
                                    .testTag("in_app_photo_viewer")
                            )
                        }
                    }
                }

                // Bottom Action Bar (Download / Backup Now, Open with 3rd-party App, SHA-256 Details)
                LiquidGlassCard(
                    elevated = true,
                    cornerRadius = 18.dp,
                    contentPadding = 12.dp,
                    accentGlow = cardAccentGlow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val actionBtnPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                    val actionBtnTextStyle = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        when (badgeState) {
                            CollectionBackupBadgeState.SUDAH_BACKUP -> {
                                LiquidGlassButton(
                                    text = com.example.ui.tr("Unduh Asli", "Download Original"),
                                    icon = Icons.Default.CloudDownload,
                                    onClick = { onDownloadToDevice(item) },
                                    modifier = Modifier.weight(1.18f),
                                    isPrimary = true,
                                    testTag = "btn_preview_download",
                                    contentPadding = actionBtnPadding,
                                    iconSize = 16.dp,
                                    iconSpacing = 5.dp,
                                    textStyle = actionBtnTextStyle
                                )
                            }
                            CollectionBackupBadgeState.BELUM_BACKUP -> {
                                LiquidGlassButton(
                                    text = tr("Cadangkan", "Back Up"),
                                    icon = Icons.Default.CloudUpload,
                                    onClick = {
                                        onBackupItemNow(item)
                                        onDismiss()
                                    },
                                    modifier = Modifier.weight(1.18f),
                                    isPrimary = true,
                                    testTag = "btn_preview_backup_now",
                                    contentPadding = actionBtnPadding,
                                    iconSize = 16.dp,
                                    iconSpacing = 5.dp,
                                    textStyle = actionBtnTextStyle
                                )
                            }
                            CollectionBackupBadgeState.PROSES_BACKUP -> {
                                LiquidGlassButton(
                                    text = tr("Memproses", "Processing"),
                                    icon = Icons.Default.Schedule,
                                    onClick = {},
                                    enabled = false,
                                    modifier = Modifier.weight(1.18f),
                                    isPrimary = false,
                                    testTag = "btn_preview_in_progress",
                                    contentPadding = actionBtnPadding,
                                    iconSize = 16.dp,
                                    iconSpacing = 5.dp,
                                    textStyle = actionBtnTextStyle
                                )
                            }
                        }
                        LiquidGlassButton(
                            text = com.example.ui.tr("App Lain", "Other App"),
                            icon = Icons.AutoMirrored.Filled.OpenInNew,
                            onClick = { onOpenWithExternalApp(item) },
                            modifier = Modifier.weight(1f),
                            isPrimary = false,
                            testTag = "btn_preview_external",
                            contentPadding = actionBtnPadding,
                            iconSize = 16.dp,
                            iconSpacing = 5.dp,
                            textStyle = actionBtnTextStyle
                        )
                        IconButton(
                            onClick = {
                                onDismiss()
                                onOpenDetails(item)
                            },
                            modifier = Modifier.testTag("btn_preview_details")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = tr("Rincian SHA-256", "SHA-256 Details"),
                                tint = glass.accentCyan
                            )
                        }
                        IconButton(
                            onClick = { onDeleteItem(item) },
                            modifier = Modifier.testTag("btn_preview_delete")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = tr("Hapus File", "Delete File"),
                                tint = glass.statusError
                            )
                        }
                    }
                }
            }
        }
    }

    if (useInAppOverlay) {
        // Host hanya memasang BackHandler untuk overlay audio;
        // foto/vidio menutup lewat tombol back di sini.
        BackHandler(enabled = !state.isAudio) { onDismiss() }
        previewContent()
    } else {
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            val view = LocalView.current
            val dialogWindow = (view.parent as? DialogWindowProvider)?.window
            SideEffect {
                dialogWindow?.let { window ->
                    // Hanya sekali: setLayout berulang pada tiap
                    // recomposition (progres buffering) dapat membuat
                    // jendela dialog diukur ulang dan tampak mantul.
                    if (window.attributes.width != android.view.WindowManager.LayoutParams.MATCH_PARENT ||
                        window.attributes.height != android.view.WindowManager.LayoutParams.MATCH_PARENT
                    ) {
                        window.setLayout(
                            android.view.WindowManager.LayoutParams.MATCH_PARENT,
                            android.view.WindowManager.LayoutParams.MATCH_PARENT
                        )
                    }
                    WindowCompat.setDecorFitsSystemWindows(window, false)
                    @Suppress("DEPRECATION")
                    window.statusBarColor = android.graphics.Color.TRANSPARENT
                    @Suppress("DEPRECATION")
                    window.navigationBarColor = android.graphics.Color.TRANSPARENT
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        window.isNavigationBarContrastEnforced = false
                        @Suppress("DEPRECATION")
                        window.isStatusBarContrastEnforced = false
                    }
                    WindowInsetsControllerCompat(window, view).apply {
                        isAppearanceLightStatusBars = !glass.isDark
                        isAppearanceLightNavigationBars = !glass.isDark
                    }
                }
            }
            previewContent()
        }
    }
}

/**
 * Komponen bar progres dengan bayangan abu-abu (buffered shadow bar) yang menampilkan
 * seberapa jauh pratinjau vidio/musik telah terunduh di latar belakang.
 */
@Composable
fun BufferedSeekBarWithGrayShadow(
    currentValue: Float,
    maxValue: Float,
    bufferedFraction: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    sliderTestTag: String,
    bufferedBarTestTag: String,
    accentColor: Color? = null
) {
    val glass = LocalLiquidGlassColors.current
    val resolvedAccent = accentColor ?: glass.accentCyan
    val density = LocalDensity.current
    val hasValidDuration = maxValue > 0f
    val safeMax = if (hasValidDuration) maxValue else 1f
    val clampedValue = if (hasValidDuration) currentValue.coerceIn(0f, safeMax) else 0f
    val playFraction = if (hasValidDuration) (clampedValue / safeMax).coerceIn(0f, 1f) else 0f
    val clampedBuffered = bufferedFraction.coerceIn(0f, 1f)
    val animatedBuffered by animateFloatAsState(
        targetValue = clampedBuffered,
        animationSpec = tween(durationMillis = 65, easing = LinearOutSlowInEasing),
        label = "buffered_shadow_fraction"
    )
    var isDragging by remember { mutableStateOf(false) }
    var totalWidthPx by remember { mutableFloatStateOf(0f) }
    val latestOnValueChange by rememberUpdatedState(onValueChange)
    val latestOnValueChangeFinished by rememberUpdatedState(onValueChangeFinished)
    val latestSafeMax by rememberUpdatedState(safeMax)
    val latestHasValidDuration by rememberUpdatedState(hasValidDuration)

    val trackHeight by animateDpAsState(
        targetValue = if (isDragging) 6.dp else 3.5.dp,
        animationSpec = tween(durationMillis = 120),
        label = "seek_track_height"
    )
    val thumbSize by animateDpAsState(
        targetValue = if (isDragging) 14.dp else 10.dp,
        animationSpec = tween(durationMillis = 120),
        label = "seek_thumb_size"
    )
    val horizontalPadDp = 8.dp
    val horizontalPadPx = with(density) { horizontalPadDp.toPx() }
    val usableWidthPx = (totalWidthPx - 2f * horizontalPadPx).coerceAtLeast(1f)
    val thumbSizePx = with(density) { thumbSize.toPx() }
    val thumbOffsetPx = (horizontalPadPx + playFraction * usableWidthPx - (thumbSizePx / 2f))
        .coerceIn(0f, (totalWidthPx - thumbSizePx).coerceAtLeast(0f))

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(36.dp)
            .onSizeChanged { size -> totalWidthPx = size.width.toFloat() }
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(clampedValue, 0f..safeMax)
                setProgress { target ->
                    if (!latestHasValidDuration) return@setProgress false
                    val clampedTarget = target.coerceIn(0f, latestSafeMax)
                    latestOnValueChange(clampedTarget)
                    latestOnValueChangeFinished()
                    true
                }
            }
            .pointerInput(horizontalPadPx) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (!latestHasValidDuration) return@awaitEachGesture
                    down.consume()
                    isDragging = true
                    fun emitAtX(xPx: Float) {
                        val width = (totalWidthPx - 2f * horizontalPadPx).coerceAtLeast(1f)
                        val fraction = ((xPx - horizontalPadPx) / width).coerceIn(0f, 1f)
                        latestOnValueChange(fraction * latestSafeMax)
                    }
                    emitAtX(down.position.x)
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                        if (change == null || !change.pressed) {
                            change?.consume()
                            break
                        }
                        if (change.position != change.previousPosition) {
                            change.consume()
                            emitAtX(change.position.x)
                        }
                    }
                    isDragging = false
                    latestOnValueChangeFinished()
                }
            }
            .testTag(sliderTestTag),
        contentAlignment = Alignment.CenterStart
    ) {
        // Track dasar minimalis + bayangan buffer + progres dinamis elegan
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalPadDp)
                .height(trackHeight)
                .clip(RoundedCornerShape(50))
                .background(if (glass.isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.10f)),
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(animatedBuffered)
                    .clip(RoundedCornerShape(50))
                    .background(
                        if (glass.isDark) Color(0xFF94A3B8).copy(alpha = 0.45f)
                        else Color(0xFF64748B).copy(alpha = 0.34f)
                    )
                    .testTag(bufferedBarTestTag)
            )
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(playFraction)
                    .clip(RoundedCornerShape(50))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                resolvedAccent.copy(alpha = 0.90f),
                                lerp(resolvedAccent, Color.White, if (glass.isDark) 0.35f else 0.18f)
                            )
                        )
                    )
            )
        }

        // Thumb bulat minimalis bercahaya lembut
        Box(
            modifier = Modifier
                .offset { IntOffset(x = thumbOffsetPx.toInt(), y = 0) }
                .size(thumbSize)
                .shadow(elevation = if (isDragging) 6.dp else 2.dp, shape = CircleShape)
                .clip(CircleShape)
                .background(Color.White)
                .border(
                    width = if (isDragging) 2.dp else 1.5.dp,
                    color = resolvedAccent,
                    shape = CircleShape
                )
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
fun InAppVideoPlayerWithControls(
    state: InAppMediaPreviewState,
    liveTransferProgress: ActiveTransferProgress? = null,
    initialDurationMs: Long = 0L,
    initialHasPlaybackStarted: Boolean = state.isCompleted,
    onSeekRequestToFraction: (Float) -> Unit = {}
) {
    val context = LocalContext.current
    val glass = LocalLiquidGlassColors.current
    val mediaUri = state.mediaUri
    val itemId = state.item.id
    val latestOnSeekRequest by rememberUpdatedState(onSeekRequestToFraction)

    val orchestrator = remember(context) {
        ServiceLocator.getInstance(context.applicationContext).orchestrator
    }

    val exoPlayer = remember(itemId) { createBackupExoPlayer(context, itemId = itemId, isVideo = true) }
    var boundUri by remember(itemId) { mutableStateOf<Uri?>(null) }
    var isExoBuffering by remember(itemId) { mutableStateOf(false) }
    var showDelayedExoBuffering by remember(itemId) { mutableStateOf(false) }
    var hasPlaybackStarted by remember(itemId) { mutableStateOf(initialHasPlaybackStarted || state.isCompleted) }
    var hasPlayerError by remember(itemId) { mutableStateOf(false) }
    var isWaitingForSeekBuffer by remember(itemId) { mutableStateOf(false) }
    var lastSeekWasLocalBuffered by remember(itemId) { mutableStateOf(false) }
    var isPlaying by remember(itemId) { mutableStateOf(false) }
    var playWhenReadyState by remember(itemId) { mutableStateOf(true) }
    var durationMs by remember(itemId) { mutableLongStateOf(initialDurationMs.coerceAtLeast(0L)) }
    var currentPosMs by remember(itemId) { mutableLongStateOf(0L) }
    var exoBufferedMs by remember(itemId) { mutableLongStateOf(0L) }
    var isUserSeeking by remember(itemId) { mutableStateOf(false) }
    var seekSliderMs by remember(itemId) { mutableFloatStateOf(0f) }
    // Target seek terakhir: ticker posisi tidak boleh menimpa posisi
    // optimistis sebelum ExoPlayer mendarat, agar tap +/-10 detik
    // beruntun terakumulasi, bukan hilang.
    var lastSeekTargetMs by remember(itemId) { mutableLongStateOf(-1L) }
    var lastSeekAtMs by remember(itemId) { mutableLongStateOf(0L) }

    val exoBufferedFraction = if (durationMs > 0L && mediaUri != null && !hasPlayerError && !isWaitingForSeekBuffer) {
        (exoBufferedMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val activePlayFloorFraction = if (
        durationMs > 0L &&
        mediaUri != null &&
        !hasPlayerError &&
        !isWaitingForSeekBuffer &&
        !isUserSeeking &&
        (isPlaying || (hasPlaybackStarted && !isExoBuffering))
    ) {
        (currentPosMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    // Persen yang ditampilkan harus mencerminkan unduhan nyata:
    // fraksi terkalibrasi bisa tertahan 0 selama SeekMap belum
    // terbaca, padahal byte unduhan sudah jauh (notifikasi 90%,
    // pemutar menulis Buffering 0% di beta.2).
    val transferFraction = liveTransferProgress
        ?.takeIf { it.itemId == itemId && it.totalBytes > 0L }
        ?.let { (it.transferredBytes.toFloat() / it.totalBytes.toFloat()).coerceIn(0f, 1f) }
        ?: 0f
    val contiguousByteFraction = if (state.item.sizeBytes > 0L) {
        (state.bufferedBytes.toFloat() / state.item.sizeBytes.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val effectiveBufferedFraction = when {
        state.isCompleted -> 1f
        else -> maxOf(
            state.bufferedFraction.coerceIn(0f, 1f),
            exoBufferedFraction,
            activePlayFloorFraction,
            transferFraction,
            contiguousByteFraction
        )
    }

    LaunchedEffect(
        isExoBuffering,
        state.isCompleted,
        isWaitingForSeekBuffer,
        lastSeekWasLocalBuffered,
        hasPlaybackStarted
    ) {
        if (!isExoBuffering || state.isCompleted) {
            showDelayedExoBuffering = false
        } else if (!hasPlaybackStarted || isWaitingForSeekBuffer) {
            showDelayedExoBuffering = true
        } else {
            delay(if (lastSeekWasLocalBuffered) 950L else 320L)
            showDelayedExoBuffering = isExoBuffering
        }
    }

    DisposableEffect(exoPlayer, itemId) {
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                hasPlaybackStarted = true
                isExoBuffering = false
                showDelayedExoBuffering = false
            }

            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                playWhenReadyState = playWhenReady
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                when (playbackState) {
                    Player.STATE_BUFFERING -> {
                        isExoBuffering = true
                    }
                    Player.STATE_READY -> {
                        isExoBuffering = false
                        isWaitingForSeekBuffer = false
                        lastSeekWasLocalBuffered = false
                        hasPlayerError = false
                        val d = exoPlayer.duration
                        if (d > 0L) durationMs = d
                        if (exoPlayer.playWhenReady && (exoPlayer.isPlaying || exoPlayer.currentPosition > 0L)) {
                            hasPlaybackStarted = true
                        }
                    }
                    Player.STATE_ENDED -> {
                        isExoBuffering = false
                        isWaitingForSeekBuffer = false
                        isPlaying = false
                        playWhenReadyState = false
                        if (durationMs > 0L) {
                            currentPosMs = durationMs
                            seekSliderMs = durationMs.toFloat()
                        }
                    }
                    Player.STATE_IDLE -> {
                        isExoBuffering = false
                    }
                }
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                if (playing) {
                    hasPlaybackStarted = true
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                hasPlayerError = true
                isExoBuffering = false
                isWaitingForSeekBuffer = false
                isPlaying = false
                playWhenReadyState = false
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            // Batalkan sesi streaming progresif terlebih dahulu agar DataSource tidak memblokir exoPlayer.release() di Main Thread
            runCatching { orchestrator.cancelPreviewPreparation(itemId) }
            runCatching {
                exoPlayer.removeListener(listener)
                exoPlayer.playWhenReady = false
                exoPlayer.stop()
                exoPlayer.clearVideoSurface()
                exoPlayer.release()
            }
        }
    }

    val latestBufferedBytes by rememberUpdatedState(state.bufferedBytes)
    val latestTransferBytes by rememberUpdatedState(
        liveTransferProgress?.takeIf { it.itemId == itemId }?.transferredBytes ?: 0L
    )
    val latestIsCompleted by rememberUpdatedState(state.isCompleted)
    var stallRetryDone by remember(itemId) { mutableStateOf(false) }
    LaunchedEffect(itemId, mediaUri) {
        if (mediaUri != null && boundUri != mediaUri) {
            boundUri = mediaUri
            hasPlayerError = false
            isExoBuffering = !state.isCompleted
            playWhenReadyState = true
            exoPlayer.setMediaItem(MediaItem.fromUri(mediaUri))
            exoPlayer.prepare()
            exoPlayer.playWhenReady = true
        }
        if (mediaUri != null) {
            // Watchdog anti-macet progresif (regresi beta.2): frame
            // pertama tampil dan durasi terbaca, tetapi pemutar
            // tertahan Buffering di posisi 0 padahal byte unduhan
            // sudah jauh, dan baru jalan setelah unduhan penuh.
            // Loader yang tertahan membaca sumber progresif
            // dibatalkan dengan prepare ulang sekali; sesudah itu
            // bagian yang sudah terunduh langsung diputar sambil
            // unduhan lanjut. Sekali saja agar tidak berputar.
            while (!stallRetryDone && !latestIsCompleted) {
                delay(6_000L)
                if (latestIsCompleted ||
                    exoPlayer.playbackState == Player.STATE_READY ||
                    exoPlayer.currentPosition > 0L
                ) {
                    break
                }
                val downloadedNow = maxOf(latestBufferedBytes, latestTransferBytes)
                if (exoPlayer.playWhenReady &&
                    exoPlayer.playbackState == Player.STATE_BUFFERING &&
                    exoPlayer.currentPosition == 0L &&
                    downloadedNow > 256L * 1024L
                ) {
                    stallRetryDone = true
                    hasPlayerError = false
                    exoPlayer.setMediaItem(MediaItem.fromUri(mediaUri))
                    exoPlayer.prepare()
                    exoPlayer.playWhenReady = true
                }
            }
        }
    }

    fun performVideoSeek(targetMsLong: Long) {
        val maxDur = if (durationMs > 0L) durationMs else (currentPosMs + 60_000L).coerceAtLeast(10_000L)
        val clampedMs = targetMsLong.coerceIn(0L, maxDur)
        lastSeekTargetMs = clampedMs
        lastSeekAtMs = android.os.SystemClock.elapsedRealtime()
        currentPosMs = clampedMs
        seekSliderMs = clampedMs.toFloat()
        val targetFraction = if (maxDur > 0L) (clampedMs.toFloat() / maxDur.toFloat()).coerceIn(0f, 1f) else 0f
        val insideDiskBuffer = state.isCompleted ||
            orchestrator.isSeekTargetBufferedOnDisk(itemId, targetFraction)
        lastSeekWasLocalBuffered = insideDiskBuffer
        if (!insideDiskBuffer) {
            latestOnSeekRequest(targetFraction)
            isWaitingForSeekBuffer = true
        } else {
            isWaitingForSeekBuffer = false
        }
        exoPlayer.seekTo(clampedMs)
        exoPlayer.playWhenReady = true
        playWhenReadyState = true
    }

    LaunchedEffect(exoPlayer, isUserSeeking) {
        while (isActive) {
            val playingNow = exoPlayer.isPlaying
            val pwrNow = exoPlayer.playWhenReady
            if (pwrNow != playWhenReadyState) {
                playWhenReadyState = pwrNow
            }
            if (!isUserSeeking) {
                val dur = exoPlayer.duration
                if (dur > 0L && dur != durationMs) durationMs = dur
                val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                val clampedPos = if (durationMs > 0L) pos.coerceAtMost(durationMs) else pos
                val seekStillLanding = lastSeekTargetMs >= 0L &&
                    android.os.SystemClock.elapsedRealtime() - lastSeekAtMs < 700L &&
                    kotlin.math.abs(clampedPos - lastSeekTargetMs) > 1_500L
                if (!seekStillLanding && clampedPos != currentPosMs) {
                    currentPosMs = clampedPos
                    seekSliderMs = clampedPos.toFloat()
                }
                if (playingNow && clampedPos > 0L) {
                    hasPlaybackStarted = true
                }
                val bufPos = exoPlayer.bufferedPosition.coerceAtLeast(0L)
                if (bufPos != exoBufferedMs) {
                    exoBufferedMs = bufPos
                }
                if (playingNow != isPlaying) {
                    isPlaying = playingNow
                }
            }
            delay(if (playingNow || isExoBuffering) 150L else 450L)
        }
    }

    val showBuffering = !state.isCompleted && (
        mediaUri == null ||
            (!hasPlaybackStarted && (state.isBuffering || isExoBuffering || showDelayedExoBuffering)) ||
            (hasPlaybackStarted && (state.isBuffering || showDelayedExoBuffering || isWaitingForSeekBuffer))
        )
    val showPauseAction = !hasPlayerError && (isPlaying || (playWhenReadyState && showBuffering))

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("video_player_root"),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Color.Black)
                .border(
                    1.dp,
                    if (glass.isDark) glass.glassBorderTop.copy(alpha = 0.55f) else glass.fieldBorder,
                    RoundedCornerShape(18.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            // PlayerView dipasang hanya setelah mediaUri siap,
            // sama seperti sebelum beta.2: memasang surface sebelum
            // sumber progresif terikat membuat pemutar tertahan
            // Buffering dan baru jalan setelah unduhan penuh.
            // Placeholder berukuran sama persis di dalam viewport
            // berbobot tetap, jadi geometri overlay tidak berubah
            // saat PlayerView masuk (tidak mantul).
            if (mediaUri != null) {
                AndroidView(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("in_app_video_player"),
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            useController = false
                            player = exoPlayer
                        }
                    },
                    update = { view ->
                        if (view.player !== exoPlayer) {
                            view.player = exoPlayer
                        }
                    }
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("in_app_video_player")
                )
            }

            if (showBuffering && !hasPlayerError) {
                if (!hasPlaybackStarted) {
                    // Buffering AWAL sebelum frame pertama vidio mulai diputar (progress asli, tanpa angka detik palsu)
                    val pct = (effectiveBufferedFraction * 100f).toInt().coerceIn(0, 100)
                    val downloadedBytes = state.bufferedBytes.coerceAtLeast(0L)
                    val totalBytes = state.item.sizeBytes.coerceAtLeast(0L)
                    val byteSummary = if (downloadedBytes > 0L && totalBytes > 0L) {
                        val dlMb = String.format(java.util.Locale.getDefault(), "%.1f", downloadedBytes / (1024f * 1024f))
                        val totalMb = String.format(java.util.Locale.getDefault(), "%.1f", totalBytes / (1024f * 1024f))
                        tr("$dlMb / $totalMb MB • Memutar otomatis saat siap", "$dlMb / $totalMb MB • Auto-plays when ready")
                    } else if (mediaUri == null || pct <= 0) {
                        tr("Mengambil metadata & awal vidio...", "Fetching metadata & the start of the video...")
                    } else {
                        tr("Memutar otomatis saat buffer siap", "Auto-plays when the buffer is ready")
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .widthIn(min = 252.dp)
                            .height(118.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (glass.isDark) Color(0xCC040B16) else glass.dialogSurface.copy(alpha = 0.94f))
                            .border(
                                1.dp,
                                if (glass.isDark) glass.glassBorderTop else glass.fieldBorder,
                                RoundedCornerShape(16.dp)
                            )
                            .padding(horizontal = 20.dp, vertical = 14.dp)
                            .testTag("video_inline_buffering_indicator")
                    ) {
                        CircularProgressIndicator(
                            color = glass.accentCyan,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(30.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (mediaUri == null || pct <= 0) {
                                tr("Menyiapkan pratinjau vidio...", "Preparing video preview...")
                            } else {
                                tr("Memuat vidio ($pct%)...", "Loading video ($pct%)...")
                            },
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = glass.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = byteSummary,
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    // Buffering TENGAH PEMUTARAN (koneksi lambat saat vidio sudah berjalan):
                    // Hanya spinner polos saja tanpa kartu maupun kalimat buffering 10/10 dtk.
                    CircularProgressIndicator(
                        color = Color.White.copy(alpha = 0.92f),
                        strokeWidth = 3.dp,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("video_mid_buffering_spinner")
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Panel Kontrol Vidio
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(if (glass.isDark) Color(0xD9081426) else glass.glassSurfaceElevated)
                .border(
                    1.dp,
                    if (glass.isDark) glass.glassBorderTop else glass.fieldBorder,
                    RoundedCornerShape(18.dp)
                )
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .testTag("video_controls_bar")
        ) {
            val effectivePosMs = if (isUserSeeking) seekSliderMs.toLong() else currentPosMs
            val sliderMax = if (durationMs > 0L) durationMs.toFloat() else 0f

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formatMediaDurationMinutes(effectivePosMs, durationMs),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = glass.accentCyan,
                    modifier = Modifier.testTag("text_video_time_progress")
                )
                val statusText = when {
                    hasPlayerError -> tr("Gagal Memuat (Ketuk Putar)", "Failed to Load (Tap Play)")
                    showBuffering && !hasPlaybackStarted -> tr("Memuat (${(effectiveBufferedFraction * 100).toInt()}%)", "Loading (${(effectiveBufferedFraction * 100).toInt()}%)")
                    showBuffering -> "Buffering (${(effectiveBufferedFraction * 100).toInt()}%)"
                    isPlaying -> tr("Sedang Memutar", "Now Playing")
                    else -> tr("Dijeda", "Paused")
                }
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (hasPlayerError) glass.statusError else glass.textSecondary,
                    modifier = Modifier.testTag("text_video_play_state")
                )
            }

            BufferedSeekBarWithGrayShadow(
                currentValue = if (isUserSeeking) seekSliderMs else currentPosMs.toFloat(),
                maxValue = sliderMax,
                bufferedFraction = effectiveBufferedFraction,
                onValueChange = { newValue ->
                    isUserSeeking = true
                    seekSliderMs = newValue
                    currentPosMs = newValue.toLong()
                },
                onValueChangeFinished = {
                    val targetMs = seekSliderMs.toLong().coerceAtLeast(0L)
                    isUserSeeking = false
                    performVideoSeek(targetMs)
                },
                sliderTestTag = "slider_video_seek",
                bufferedBarTestTag = "video_buffered_progress_bar"
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LiquidGlassButton(
                    text = tr("-10 dtk", "-10s"),
                    icon = Icons.Default.FastRewind,
                    onClick = {
                        val target = (currentPosMs - 10_000L).coerceAtLeast(0L)
                        performVideoSeek(target)
                    },
                    isPrimary = false,
                    testTag = "btn_video_rewind_10s"
                )

                LiquidGlassButton(
                    text = if (showPauseAction) "Pause" else tr("Putar", "Play"),
                    icon = if (showPauseAction) Icons.Default.Pause else Icons.Default.PlayArrow,
                    onClick = {
                        if (exoPlayer.isPlaying || (playWhenReadyState && showBuffering)) {
                            exoPlayer.pause()
                            playWhenReadyState = false
                        } else if (mediaUri != null) {
                            if (hasPlayerError) {
                                hasPlayerError = false
                                exoPlayer.prepare()
                            } else if (exoPlayer.playbackState == Player.STATE_ENDED ||
                                (durationMs > 0L && currentPosMs >= durationMs - 300L)
                            ) {
                                exoPlayer.seekTo(0L)
                                currentPosMs = 0L
                                seekSliderMs = 0f
                            }
                            playWhenReadyState = true
                            exoPlayer.play()
                        }
                    },
                    isPrimary = true,
                    testTag = "btn_video_play_pause"
                )

                LiquidGlassButton(
                    text = tr("+10 dtk", "+10s"),
                    icon = Icons.Default.FastForward,
                    onClick = {
                        val maxDur = if (durationMs > 0L) durationMs else (currentPosMs + 60_000L)
                        val target = (currentPosMs + 10_000L).coerceAtMost(maxDur)
                        performVideoSeek(target)
                    },
                    isPrimary = false,
                    testTag = "btn_video_forward_10s"
                )
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
fun InAppMusicPlayerView(
    state: InAppMediaPreviewState,
    sharedPlayer: ExoPlayer? = null,
    initialDurationMs: Long = 0L,
    isPlayingOverride: Boolean? = null,
    hasPreviousTrack: Boolean = false,
    hasNextTrack: Boolean = false,
    queuePositionLabel: String? = null,
    autoAdvanceEnabled: Boolean = true,
    shuffleEnabled: Boolean = false,
    coverPalette: CoverThemePalette? = null,
    onPreviousTrack: (() -> Unit)? = null,
    onNextTrack: (() -> Unit)? = null,
    onTogglePlayPause: (() -> Unit)? = null,
    onToggleAutoAdvance: (() -> Unit)? = null,
    onToggleShuffle: (() -> Unit)? = null,
    onStopPlayback: (() -> Unit)? = null,
    onSeekRequestToFraction: (Float) -> Unit = {},
    coverSharedModifier: Modifier = Modifier,
    isPreparing: Boolean = false,
    showLyrics: Boolean = true,
    onShowLyricsChange: (Boolean) -> Unit = {},
    showTranslation: Boolean = false,
    onShowTranslationChange: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val glass = LocalLiquidGlassColors.current
    val mediaUri = state.mediaUri
    val itemId = state.item.id
    val isManagedByBackgroundEngine = sharedPlayer != null
    val latestOnSeekRequest by rememberUpdatedState(onSeekRequestToFraction)
    val descriptor = remember(state.item.displayName, state.item.mimeType) {
        UniversalFileFormatResolver.resolve(state.item.displayName, state.item.mimeType)
    }

    val activePalette = state.coverPalette ?: coverPalette ?: CoverColorExtractor.DefaultPalette
    val resolvedUi = CoverColorExtractor.resolveForTheme(
        palette = activePalette,
        isDark = glass.isDark,
        defaultAccentArgb = glass.accentCyan.toArgb(),
        defaultPanelTopArgb = glass.glassSurfaceElevated.toArgb(),
        defaultPanelBottomArgb = glass.glassSurface.toArgb(),
        defaultBackdropTopArgb = glass.bgTop.toArgb(),
        defaultBackdropBottomArgb = glass.bgBottom.toArgb()
    )
    val colorAnimMillis = 420
    val animatedPanelTop by animateColorAsState(
        targetValue = Color(resolvedUi.panelTopArgb),
        animationSpec = tween(durationMillis = colorAnimMillis),
        label = "music_panel_top"
    )
    val animatedPanelBottom by animateColorAsState(
        targetValue = Color(resolvedUi.panelBottomArgb),
        animationSpec = tween(durationMillis = colorAnimMillis),
        label = "music_panel_bottom"
    )
    val animatedAccent by animateColorAsState(
        targetValue = Color(resolvedUi.accentArgb),
        animationSpec = tween(durationMillis = colorAnimMillis),
        label = "music_accent"
    )
    // Panel player memakai tint warna cover yang tembus pandang ala
    // frosted glass; alpha diturunkan di sini agar extractor warna cover
    // dan logika pemutaran tidak berubah sama sekali.
    val panelBrush = remember(animatedPanelTop, animatedPanelBottom, glass.isDark) {
        Brush.verticalGradient(
            colors = listOf(
                animatedPanelTop.copy(alpha = if (glass.isDark) 0.80f else 0.88f),
                animatedPanelBottom.copy(alpha = if (glass.isDark) 0.72f else 0.84f)
            )
        )
    }
    val panelSpecularBrush = remember(glass.isDark) {
        Brush.verticalGradient(
            0f to Color.White.copy(alpha = if (glass.isDark) 0.12f else 0.34f),
            0.42f to Color.White.copy(alpha = 0f),
            1f to Color.Black.copy(alpha = if (glass.isDark) 0.08f else 0.03f)
        )
    }
    val panelBorderColor = if (activePalette.isFromCover) {
        animatedAccent.copy(alpha = if (glass.isDark) 0.34f else 0.30f)
    } else if (glass.isDark) {
        glass.glassBorderTop
    } else {
        glass.fieldBorder
    }

    val orchestrator = remember(context) {
        ServiceLocator.getInstance(context.applicationContext).orchestrator
    }

    val exoPlayer = remember(sharedPlayer, if (isManagedByBackgroundEngine) "shared" else itemId) {
        sharedPlayer ?: createBackupExoPlayer(context, itemId = itemId, isVideo = false)
    }
    var boundUri by remember(itemId) { mutableStateOf<Uri?>(null) }
    // Sampul diambil dari cache bersama Koleksi/mini player agar
    // langsung tampil di frame pertama, tidak hilang sesaat saat
    // lagu ditekan; dekode tajam menyusul di latar belakang.
    var coverBitmap by remember(itemId, state.coverFile?.absolutePath) {
        mutableStateOf<ImageBitmap?>(
            CollectionCoverMemoryCache.get("${itemId}_${state.item.sha256}")
        )
    }
    var isExoBuffering by remember(itemId) {
        mutableStateOf(
            if (isManagedByBackgroundEngine) exoPlayer.playbackState == Player.STATE_BUFFERING
            else false
        )
    }
    var showDelayedExoBuffering by remember(itemId) { mutableStateOf(false) }
    var hasPlayerError by remember(itemId) { mutableStateOf(false) }
    var isWaitingForSeekBuffer by remember(itemId) { mutableStateOf(false) }
    var lastSeekWasLocalBuffered by remember(itemId) { mutableStateOf(false) }

    fun resolveExoEffectivePlaying(player: ExoPlayer): Boolean {
        if (hasPlayerError || player.playerError != null) return false
        if (player.isPlaying) return true
        return player.playWhenReady &&
            (player.playbackState == Player.STATE_BUFFERING || player.playbackState == Player.STATE_READY) &&
            player.playbackSuppressionReason == Player.PLAYBACK_SUPPRESSION_REASON_NONE
    }

    var isPlaying by remember(itemId) {
        mutableStateOf(
            if (isManagedByBackgroundEngine) {
                isPlayingOverride ?: resolveExoEffectivePlaying(exoPlayer)
            } else false
        )
    }
    var durationMs by remember(itemId) {
        mutableLongStateOf(
            maxOf(
                state.audioDurationMs ?: 0L,
                initialDurationMs,
                if (isManagedByBackgroundEngine) exoPlayer.duration.coerceAtLeast(0L) else 0L
            )
        )
    }
    var currentPosMs by remember(itemId) {
        mutableLongStateOf(
            if (isManagedByBackgroundEngine) exoPlayer.currentPosition.coerceAtLeast(0L) else 0L
        )
    }
    var exoBufferedMs by remember(itemId) { mutableLongStateOf(0L) }
    var isUserSeeking by remember(itemId) { mutableStateOf(false) }
    var seekSliderMs by remember(itemId) { mutableFloatStateOf(currentPosMs.toFloat()) }
    // Target seek terakhir: ticker posisi tidak boleh menimpa posisi
    // optimistis sebelum ExoPlayer mendarat, agar tap +/-10 detik
    // beruntun terakumulasi, bukan hilang.
    var lastSeekTargetMs by remember(itemId) { mutableLongStateOf(-1L) }
    var lastSeekAtMs by remember(itemId) { mutableLongStateOf(0L) }
    var playerErrorNote by remember(itemId) { mutableStateOf<String?>(null) }

    LaunchedEffect(itemId, state.audioDurationMs, initialDurationMs) {
        val candidate = maxOf(state.audioDurationMs ?: 0L, initialDurationMs)
        if (candidate > 0L && (durationMs <= 0L || (exoPlayer.duration <= 0L && candidate != durationMs))) {
            durationMs = candidate
        }
    }

    val effectiveIsPlaying = isPlayingOverride ?: isPlaying

    val exoBufferedFraction = if (durationMs > 0L && mediaUri != null && !hasPlayerError && !isWaitingForSeekBuffer) {
        (exoBufferedMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val activePlayFloorFraction = if (
        durationMs > 0L &&
        mediaUri != null &&
        !hasPlayerError &&
        !isWaitingForSeekBuffer &&
        !isUserSeeking &&
        (effectiveIsPlaying || (!isExoBuffering && currentPosMs > 0L))
    ) {
        (currentPosMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val effectiveBufferedFraction = when {
        state.isCompleted -> 1f
        else -> maxOf(
            state.bufferedFraction.coerceIn(0f, 1f),
            exoBufferedFraction,
            activePlayFloorFraction
        )
    }

    LaunchedEffect(isExoBuffering, state.isCompleted, isWaitingForSeekBuffer, lastSeekWasLocalBuffered) {
        if (!isExoBuffering || state.isCompleted) {
            showDelayedExoBuffering = false
        } else if (isWaitingForSeekBuffer) {
            showDelayedExoBuffering = true
        } else {
            delay(if (lastSeekWasLocalBuffered) 950L else 350L)
            showDelayedExoBuffering = isExoBuffering
        }
    }

    fun performMusicSeek(targetMsLong: Long) {
        val maxDur = if (durationMs > 0L) durationMs else (currentPosMs + 60_000L).coerceAtLeast(10_000L)
        // Jangan seek persis ke durasi: ExoPlayer langsung STATE_ENDED
        // dan lagu terasa berhenti sendiri saat +10 ditekan beruntun
        // sampai ujung. Beri napas setengah detik.
        val seekCeiling = if (durationMs > 1_000L) maxDur - 500L else maxDur
        val clampedMs = targetMsLong.coerceIn(0L, seekCeiling)
        lastSeekTargetMs = clampedMs
        lastSeekAtMs = android.os.SystemClock.elapsedRealtime()
        currentPosMs = clampedMs
        seekSliderMs = clampedMs.toFloat()
        val targetFraction = if (maxDur > 0L) (clampedMs.toFloat() / maxDur.toFloat()).coerceIn(0f, 1f) else 0f
        val insideDiskBuffer = state.isCompleted ||
            orchestrator.isSeekTargetBufferedOnDisk(itemId, targetFraction)
        lastSeekWasLocalBuffered = insideDiskBuffer
        if (!insideDiskBuffer) {
            latestOnSeekRequest(targetFraction)
            isWaitingForSeekBuffer = true
        } else {
            isWaitingForSeekBuffer = false
        }
        playerErrorNote = null
        exoPlayer.seekTo(clampedMs)
        exoPlayer.playWhenReady = true
    }

    LaunchedEffect(state.coverFile?.absolutePath) {
        val f = state.coverFile
        if (f != null) {
            val decoded = withContext(Dispatchers.IO) {
                if (f.exists() && f.length() > 0L) {
                    decodeSampledBitmapFromPath(f.absolutePath, maxDim = 384)
                } else null
            }
            if (decoded != null) {
                CollectionCoverMemoryCache.put("${itemId}_${state.item.sha256}", decoded)
                coverBitmap = decoded
            }
        }
    }

    DisposableEffect(exoPlayer, if (isManagedByBackgroundEngine) "shared" else itemId) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                when (playbackState) {
                    Player.STATE_BUFFERING -> {
                        isExoBuffering = true
                        isPlaying = resolveExoEffectivePlaying(exoPlayer)
                    }
                    Player.STATE_READY -> {
                        isExoBuffering = false
                        isWaitingForSeekBuffer = false
                        lastSeekWasLocalBuffered = false
                        hasPlayerError = false
                        playerErrorNote = null
                        val d = exoPlayer.duration.coerceAtLeast(0L)
                        val resolvedDur = maxOf(d, state.audioDurationMs ?: 0L, initialDurationMs, durationMs)
                        if (resolvedDur > 0L) durationMs = resolvedDur
                        isPlaying = resolveExoEffectivePlaying(exoPlayer)
                    }
                    Player.STATE_ENDED -> {
                        isExoBuffering = false
                        isWaitingForSeekBuffer = false
                        isPlaying = false
                        if (durationMs > 0L) {
                            currentPosMs = durationMs
                            seekSliderMs = durationMs.toFloat()
                        }
                    }
                    Player.STATE_IDLE -> {
                        isExoBuffering = false
                        isPlaying = false
                    }
                }
            }

            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                isPlaying = resolveExoEffectivePlaying(exoPlayer)
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing || resolveExoEffectivePlaying(exoPlayer)
            }

            override fun onPlayerError(error: PlaybackException) {
                hasPlayerError = true
                isExoBuffering = false
                isWaitingForSeekBuffer = false
                isPlaying = false
                playerErrorNote = tr("Gagal memuat stream audio; ketuk Putar untuk coba lagi", "Failed to load the audio stream; tap Play to try again")
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            runCatching { exoPlayer.removeListener(listener) }
            if (!isManagedByBackgroundEngine) {
                runCatching { orchestrator.cancelPreviewPreparation(itemId) }
                runCatching {
                    exoPlayer.playWhenReady = false
                    exoPlayer.stop()
                    exoPlayer.release()
                }
            }
        }
    }

    LaunchedEffect(itemId, mediaUri, isManagedByBackgroundEngine) {
        if (!isManagedByBackgroundEngine && mediaUri != null && boundUri != mediaUri) {
            boundUri = mediaUri
            hasPlayerError = false
            playerErrorNote = null
            isExoBuffering = !state.isCompleted
            exoPlayer.setMediaItem(MediaItem.fromUri(mediaUri))
            exoPlayer.prepare()
            exoPlayer.playWhenReady = true
        }
    }

    LaunchedEffect(exoPlayer, itemId, isUserSeeking) {
        while (isActive) {
            val playingNow = resolveExoEffectivePlaying(exoPlayer)
            if (!isUserSeeking) {
                val dur = exoPlayer.duration.coerceAtLeast(0L)
                val resolvedDur = maxOf(dur, state.audioDurationMs ?: 0L, initialDurationMs, durationMs)
                if (resolvedDur > 0L && resolvedDur != durationMs) durationMs = resolvedDur
                val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                val clampedPos = if (durationMs > 0L) pos.coerceAtMost(durationMs) else pos
                // Sama seperti pemutar video: selama seek baru mendarat,
                // ticker tidak menimpa posisi optimistis agar tap +10/-10
                // beruntun terakumulasi dari target terakhir.
                val seekStillLanding = lastSeekTargetMs >= 0L &&
                    android.os.SystemClock.elapsedRealtime() - lastSeekAtMs < 700L &&
                    kotlin.math.abs(clampedPos - lastSeekTargetMs) > 1_500L
                if (!seekStillLanding && clampedPos != currentPosMs) {
                    currentPosMs = clampedPos
                    seekSliderMs = clampedPos.toFloat()
                }
                val bufPos = exoPlayer.bufferedPosition.coerceAtLeast(0L)
                if (bufPos != exoBufferedMs) {
                    exoBufferedMs = bufPos
                }
                if (playingNow != isPlaying) {
                    isPlaying = playingNow
                }
            }
            delay(if (playingNow || isExoBuffering) 150L else 450L)
        }
    }

    var seekSyncVersion by remember(itemId) { mutableIntStateOf(0) }
    val performSeekAndBump: (Long) -> Unit = { targetMs ->
        performMusicSeek(targetMs)
        seekSyncVersion++
    }

    val lyricLines = remember(state.audioLyrics) {
        BackupMediaMetadataHelper.parseLyricsLinesCached(state.audioLyrics)
    }
    val hasLyrics = lyricLines.isNotEmpty()
    val hasSyncedLyrics = remember(lyricLines) {
        lyricLines.any { it.timestampMs != null }
    }
    // Mode lirik dan status terjemahan hidup di ViewModel selama sesi
    // musik yang sama: tutup-buka player dan ganti lagu tidak mereset.
    var translatedLines by remember(itemId) { mutableStateOf<List<String>?>(null) }
    var isTranslating by remember(itemId) { mutableStateOf(false) }
    var translationError by remember(itemId) { mutableStateOf<String?>(null) }
    val translationScope = androidx.compose.runtime.rememberCoroutineScope()
    val lyricsTargetLanguage by androidx.compose.runtime.produceState(initialValue = "id", itemId) {
        ServiceLocator.getInstance(context.applicationContext)
            .preferences.settingsFlow.collect { value = it.lyricsTargetLanguage }
    }
    // Target language Off menyembunyikan tombol dan terjemahan, apa pun
    // status yang diingat sesi ini.
    val effectiveShowTranslation = showTranslation && lyricsTargetLanguage != "off"
    fun requestTranslation() {
        if (isTranslating || translatedLines != null) return
        isTranslating = true
        translationError = null
        translationScope.launch {
            val result = com.example.media.LyricsTranslator.translateLines(
                context, lyricLines.map { it.text }, lyricsTargetLanguage
            )
            isTranslating = false
            if (result != null) {
                translatedLines = result
            } else {
                translationError = tr("Gagal menerjemahkan. Cek koneksi internet.", "Failed to translate. Check your internet connection.")
                onShowTranslationChange(false)
            }
        }
    }
    // Terjemahan yang diingat nyala langsung dimuat saat player dibuka
    // lagi / lagu berganti; cache membuatnya instan.
    LaunchedEffect(effectiveShowTranslation, hasLyrics, itemId, lyricsTargetLanguage) {
        if (effectiveShowTranslation && hasLyrics) {
            requestTranslation()
        }
    }
    val onToggleTranslation: () -> Unit = {
        if (effectiveShowTranslation) {
            onShowTranslationChange(false)
        } else {
            onShowTranslationChange(true)
            requestTranslation()
        }
    }
    // Ruang lirik disiapkan sejak frame pertama selama lagu masih
    // disiapkan: header ringkas + panel lirik tampil dalam layout final,
    // lirik mengisi panel itu saat tiba tanpa lompatan layout. Bila
    // ternyata tidak ada lirik, barulah beralih ke mode sampul besar.
    val showLyricsLayout = showLyrics && (hasLyrics || isPreparing)
    val displayTitle = remember(state.audioTitle, state.item.displayName) {
        state.audioTitle ?: state.item.displayName.substringBeforeLast('.').ifBlank { state.item.displayName }
    }
    val artistAlbumLine = remember(state.audioArtist, state.audioAlbum, com.example.ui.AppLanguageState.code) {
        buildString {
            val artist = state.audioArtist?.takeIf { it.isNotBlank() } ?: tr("Artis Tidak Diketahui", "Unknown Artist")
            append(artist)
            state.audioAlbum?.takeIf { it.isNotBlank() }?.let { alb ->
                append(" • ")
                append(alb)
            }
        }
    }
    val showBuffering = mediaUri == null || state.isBuffering || (!state.isCompleted && (showDelayedExoBuffering || isWaitingForSeekBuffer))
    val bufferedSecTarget = state.requiredBufferSeconds.coerceAtLeast(5)
    val bufferedSecCurrent = state.bufferedDurationSeconds.coerceAtMost(bufferedSecTarget)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("in_app_music_player"),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Area atas + lirik satu header yang bermorfosis: sampul,
        // tinggi panel, dan teks menganimasi antara mode sampul besar
        // dan mode header ringkas + panel lirik, jadi toggle lirik
        // terasa hidup tanpa dua panel bertukar mendadak dan tanpa
        // sampul ganda. Panel lirik mengisi ruang yang ditinggalkan
        // header yang menyusut, tanpa lompatan layout.
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val lyricsMode = showLyricsLayout
            val headerHeight by animateDpAsState(
                targetValue = if (lyricsMode) 112.dp else maxHeight,
                animationSpec = spring(dampingRatio = 0.92f, stiffness = 380f),
                label = "music_header_height"
            )
            val animatedCoverSize by animateDpAsState(
                targetValue = if (lyricsMode) 62.dp else 104.dp,
                animationSpec = spring(dampingRatio = 0.92f, stiffness = 380f),
                label = "music_cover_size"
            )
            val headerPadding by animateDpAsState(
                targetValue = if (lyricsMode) 10.dp else 16.dp,
                animationSpec = tween(durationMillis = 300),
                label = "music_header_padding"
            )
            val headerSpacing by animateDpAsState(
                targetValue = if (lyricsMode) 10.dp else 14.dp,
                animationSpec = tween(durationMillis = 300),
                label = "music_header_spacing"
            )
            val titleFontSize by animateFloatAsState(
                targetValue = if (lyricsMode) 14f else 16f,
                animationSpec = tween(durationMillis = 300),
                label = "music_title_font_size"
            )
            val lyricsProgress by animateFloatAsState(
                targetValue = if (lyricsMode) 1f else 0f,
                animationSpec = tween(durationMillis = 320),
                label = "music_lyrics_progress"
            )

            Column(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(headerHeight)
                        .clip(RoundedCornerShape(24.dp))
                        .background(panelBrush)
                        .background(panelSpecularBrush)
                        .border(1.dp, panelBorderColor, RoundedCornerShape(24.dp))
                        .padding(headerPadding),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(headerSpacing)
                    ) {
                        MusicArtworkBox(
                            coverBitmap = coverBitmap,
                            displayName = state.item.displayName,
                            badgeText = descriptor.badgeText,
                            coverSize = animatedCoverSize,
                            compact = animatedCoverSize < 80.dp,
                            accentCyan = animatedAccent,
                            modifier = coverSharedModifier
                        )

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = displayTitle,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = titleFontSize.sp,
                                    lineHeight = (titleFontSize + 5f).sp
                                ),
                                color = glass.textPrimary,
                                maxLines = if (lyricsProgress < 0.5f) 2 else 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("text_music_title")
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = artistAlbumLine,
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.textSecondary,
                                maxLines = if (lyricsProgress < 0.5f) 2 else 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("text_music_artist_album")
                            )
                            Spacer(
                                modifier = Modifier.height(
                                    if (lyricsMode) 5.dp else 8.dp
                                )
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(modifier = Modifier.weight(1f, fill = false)) {
                                    LiquidStatusPill(
                                        text = "${descriptor.badgeText} • ExoPlayer",
                                        color = animatedAccent,
                                        icon = Icons.Default.AudioFile,
                                        compact = true
                                    )
                                }
                                if (hasLyrics) {
                                    MusicLyricsToggleChip(
                                        showLyrics = showLyrics,
                                        accentColor = animatedAccent,
                                        onToggle = { onShowLyricsChange(!showLyrics) }
                                    )
                                }
                                AnimatedVisibility(
                                    visible = lyricsMode && hasLyrics &&
                                        lyricsTargetLanguage != "off",
                                    enter = fadeIn(animationSpec = tween(240)) +
                                        scaleIn(
                                            initialScale = 0.85f,
                                            animationSpec = tween(240)
                                        ),
                                    exit = fadeOut(animationSpec = tween(160)) +
                                        scaleOut(
                                            targetScale = 0.85f,
                                            animationSpec = tween(160)
                                        )
                                ) {
                                    MusicTranslateChip(
                                        active = effectiveShowTranslation,
                                        loading = isTranslating,
                                        accentColor = animatedAccent,
                                        onToggle = onToggleTranslation
                                    )
                                }
                            }
                            if (showBuffering && !hasPlayerError) {
                                Spacer(modifier = Modifier.height(6.dp))
                                MusicBufferingLine(
                                    curSec = bufferedSecCurrent,
                                    targetSec = bufferedSecTarget
                                )
                            } else if (playerErrorNote != null) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = playerErrorNote ?: "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = glass.statusError,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = lyricsMode,
                    enter = fadeIn(
                        animationSpec = tween(durationMillis = 300, delayMillis = 40)
                    ) + slideInVertically(
                        animationSpec = spring(dampingRatio = 0.92f, stiffness = 380f)
                    ) { fullHeight -> fullHeight / 14 },
                    exit = fadeOut(animationSpec = tween(durationMillis = 180)) +
                        slideOutVertically(
                            animationSpec = tween(durationMillis = 200)
                        ) { fullHeight -> fullHeight / 14 },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Spacer(modifier = Modifier.height(8.dp))

                        translationError?.let { errorText ->
                            Text(
                                text = errorText,
                                style = MaterialTheme.typography.labelSmall,
                                color = glass.statusError,
                                modifier = Modifier.padding(bottom = 6.dp)
                            )
                        }
                        if (hasLyrics) {
                            MusicLyricsPanel(
                                itemId = itemId,
                                translatedLines = if (effectiveShowTranslation) translatedLines else null,
                                lyricLines = lyricLines,
                                hasSyncedLyrics = hasSyncedLyrics,
                                exoPlayer = exoPlayer,
                                isPlaying = effectiveIsPlaying,
                                isUserSeeking = isUserSeeking,
                                fallbackPosMs = if (isUserSeeking) seekSliderMs.toLong() else currentPosMs,
                                durationMs = durationMs,
                                seekSyncVersion = seekSyncVersion,
                                onLineClickSeek = { targetMs -> if (lyricsMode) performSeekAndBump(targetMs) },
                                panelBrush = panelBrush,
                                panelBorderColor = panelBorderColor,
                                panelAccentColor = animatedAccent,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            )
                        } else {
                            // Panel penyiapan seukuran panel lirik final,
                            // agar lirik yang tiba mengisi ruang yang sama.
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(panelBrush)
                                    .background(panelSpecularBrush)
                                    .border(1.dp, panelBorderColor, RoundedCornerShape(24.dp))
                                    .testTag("music_lyrics_preparing_panel"),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    CircularProgressIndicator(color = animatedAccent)
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = tr("Menyiapkan audio...", "Preparing audio..."),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = glass.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Panel Kontrol Musik (mengubah gradasi panel dinamis sesuai sampul album lagu aktif)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(panelBrush)
                .background(panelSpecularBrush)
                .border(1.dp, panelBorderColor, RoundedCornerShape(24.dp))
                .padding(horizontal = 10.dp, vertical = 10.dp)
                .testTag("music_controls_bar")
        ) {
            val effectivePosMs = if (isUserSeeking) seekSliderMs.toLong() else currentPosMs
            val sliderMax = if (durationMs > 0L) durationMs.toFloat() else 0f

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formatMediaDurationMinutes(effectivePosMs, durationMs),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = animatedAccent,
                    modifier = Modifier.testTag("text_music_time_progress")
                )
                val statusLabel = when {
                    hasPlayerError -> tr("Gagal Memuat", "Failed to Load")
                    effectiveIsPlaying && isExoBuffering -> tr("Memuat Buffer...", "Loading Buffer...")
                    effectiveIsPlaying -> tr("Sedang Memutar", "Now Playing")
                    showBuffering -> "Buffering (${(effectiveBufferedFraction * 100).toInt()}%)"
                    else -> tr("Dijeda", "Paused")
                }
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (hasPlayerError) glass.statusError else glass.textSecondary,
                    modifier = Modifier.testTag("text_music_play_state")
                )
            }

            BufferedSeekBarWithGrayShadow(
                currentValue = if (isUserSeeking) seekSliderMs else currentPosMs.toFloat(),
                maxValue = sliderMax,
                bufferedFraction = effectiveBufferedFraction,
                onValueChange = { newValue ->
                    isUserSeeking = true
                    seekSliderMs = newValue
                    currentPosMs = newValue.toLong()
                },
                onValueChangeFinished = {
                    val targetMs = seekSliderMs.toLong().coerceAtLeast(0L)
                    isUserSeeking = false
                    performSeekAndBump(targetMs)
                },
                sliderTestTag = "slider_music_seek",
                bufferedBarTestTag = "music_buffered_progress_bar",
                accentColor = animatedAccent
            )

            if (queuePositionLabel != null || onToggleAutoAdvance != null || onToggleShuffle != null || onStopPlayback != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (queuePositionLabel != null || onToggleAutoAdvance != null) {
                        val queueText = buildString {
                            queuePositionLabel?.let {
                                append(tr("Lagu ", "Track "))
                                append(it)
                                append(" • ")
                            }
                            append(if (autoAdvanceEnabled) tr("Otomatis", "Auto") else tr("Sekali", "Once"))
                        }
                        val neutralChipBg = if (glass.isDark) Color(0x28FFFFFF) else Color.Black.copy(alpha = 0.06f)
                        val neutralChipBorder = if (glass.isDark) Color(0x28FFFFFF) else Color.Black.copy(alpha = 0.12f)
                        Row(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (autoAdvanceEnabled) animatedAccent.copy(alpha = if (glass.isDark) 0.16f else 0.12f)
                                    else neutralChipBg
                                )
                                .border(
                                    1.dp,
                                    if (autoAdvanceEnabled) animatedAccent.copy(alpha = if (glass.isDark) 0.38f else 0.32f)
                                    else neutralChipBorder,
                                    RoundedCornerShape(50)
                                )
                                .clickable(enabled = onToggleAutoAdvance != null) {
                                    onToggleAutoAdvance?.invoke()
                                }
                                .testTag("chip_music_queue_status")
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Repeat,
                                contentDescription = null,
                                tint = if (autoAdvanceEnabled) animatedAccent else glass.textSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = queueText,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (autoAdvanceEnabled) animatedAccent else glass.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }

                    if (onToggleShuffle != null) {
                        val shuffleIdleBg = if (glass.isDark) Color(0x20FFFFFF) else Color.Black.copy(alpha = 0.06f)
                        val shuffleIdleBorder = if (glass.isDark) Color(0x2EFFFFFF) else Color.Black.copy(alpha = 0.12f)
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (shuffleEnabled) animatedAccent.copy(alpha = if (glass.isDark) 0.22f else 0.15f)
                                    else shuffleIdleBg
                                )
                                .border(
                                    1.dp,
                                    if (shuffleEnabled) animatedAccent.copy(alpha = if (glass.isDark) 0.55f else 0.42f)
                                    else shuffleIdleBorder,
                                    RoundedCornerShape(50)
                                )
                                .clickable { onToggleShuffle() }
                                .testTag("btn_music_shuffle")
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Shuffle,
                                contentDescription = tr("Putar acak", "Shuffle"),
                                tint = if (shuffleEnabled) animatedAccent else glass.textSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = com.example.ui.tr("Acak", "Shuffle"),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (shuffleEnabled) animatedAccent else glass.textSecondary,
                                maxLines = 1
                            )
                        }
                    }

                    if (onStopPlayback != null) {
                        val stopTint = if (glass.isDark) Color(0xFFFCA5A5) else glass.statusError
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (glass.isDark) Color(0x26EF4444) else glass.statusError.copy(alpha = 0.11f))
                                .border(
                                    1.dp,
                                    if (glass.isDark) Color(0x55EF4444) else glass.statusError.copy(alpha = 0.34f),
                                    RoundedCornerShape(50)
                                )
                                .clickable { onStopPlayback() }
                                .testTag("btn_music_stop_playback")
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Stop,
                                contentDescription = tr("Hentikan pemutar musik", "Stop music player"),
                                tint = stopTint,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = com.example.ui.tr("Hentikan", "Stop"),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = stopTint,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            val circleActiveBg = if (glass.isDark) Color(0x33FFFFFF) else Color.Black.copy(alpha = 0.08f)
            val circleSecondaryBg = if (glass.isDark) Color(0x26FFFFFF) else Color.Black.copy(alpha = 0.07f)
            val circleDisabledBg = if (glass.isDark) Color(0x0DFFFFFF) else Color.Black.copy(alpha = 0.03f)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onPreviousTrack != null) {
                    IconButton(
                        onClick = { onPreviousTrack() },
                        enabled = hasPreviousTrack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .background(if (hasPreviousTrack) circleActiveBg else circleDisabledBg)
                            .testTag("btn_music_previous_track")
                    ) {
                        Icon(
                            imageVector = Icons.Default.SkipPrevious,
                            contentDescription = tr("Lagu sebelumnya", "Previous track"),
                            tint = if (hasPreviousTrack) glass.textPrimary else glass.textSecondary.copy(alpha = 0.35f)
                        )
                    }
                }

                IconButton(
                    onClick = {
                        val target = (currentPosMs - 10_000L).coerceAtLeast(0L)
                        performSeekAndBump(target)
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(circleSecondaryBg)
                        .testTag("btn_music_rewind_10s")
                ) {
                    Icon(
                        imageVector = Icons.Default.Replay10,
                        contentDescription = tr("-10 dtk", "-10s"),
                        tint = glass.textPrimary
                    )
                }

                val playButtonSecondStop = if (activePalette.isFromCover) {
                    val stopEnd = if (glass.isDark) {
                        Color(activePalette.notificationColorArgb)
                    } else {
                        lerp(animatedAccent, Color.Black, 0.28f)
                    }
                    lerp(animatedAccent, stopEnd, 0.28f)
                } else {
                    lerp(animatedAccent, glass.accentViolet, 0.45f)
                }
                val playButtonIconTint = if (animatedAccent.luminance() > 0.34f) {
                    Color(0xFF0A0F18)
                } else {
                    Color(0xFFF8FAFC)
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    animatedAccent,
                                    playButtonSecondStop
                                )
                            )
                        )
                        .border(
                            width = 1.dp,
                            color = animatedAccent.copy(alpha = 0.65f),
                            shape = CircleShape
                        )
                        .clickable {
                            if (isManagedByBackgroundEngine && onTogglePlayPause != null) {
                                onTogglePlayPause()
                            } else if (resolveExoEffectivePlaying(exoPlayer)) {
                                exoPlayer.pause()
                            } else if (mediaUri != null) {
                                if (hasPlayerError) {
                                    hasPlayerError = false
                                    playerErrorNote = null
                                    exoPlayer.prepare()
                                } else if (exoPlayer.playbackState == Player.STATE_ENDED ||
                                    (durationMs > 0L && currentPosMs >= durationMs - 300L)
                                ) {
                                    exoPlayer.seekTo(0L)
                                    currentPosMs = 0L
                                    seekSliderMs = 0f
                                    seekSyncVersion++
                                }
                                exoPlayer.play()
                            }
                        }
                        .testTag("btn_music_play_pause")
                ) {
                    Icon(
                        imageVector = if (effectiveIsPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (effectiveIsPlaying) "Pause" else tr("Putar", "Play"),
                        tint = playButtonIconTint,
                        modifier = Modifier.size(28.dp)
                    )
                }

                IconButton(
                    onClick = {
                        val maxDur = if (durationMs > 0L) durationMs else (currentPosMs + 60_000L)
                        val target = (currentPosMs + 10_000L).coerceAtMost(maxDur)
                        performSeekAndBump(target)
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(circleSecondaryBg)
                        .testTag("btn_music_forward_10s")
                ) {
                    Icon(
                        imageVector = Icons.Default.Forward10,
                        contentDescription = tr("+10 dtk", "+10s"),
                        tint = glass.textPrimary
                    )
                }

                if (onNextTrack != null) {
                    IconButton(
                        onClick = { onNextTrack() },
                        enabled = hasNextTrack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .background(if (hasNextTrack) circleActiveBg else circleDisabledBg)
                            .testTag("btn_music_next_track")
                    ) {
                        Icon(
                            imageVector = Icons.Default.SkipNext,
                            contentDescription = tr("Lagu berikutnya", "Next track"),
                            tint = if (hasNextTrack) glass.textPrimary else glass.textSecondary.copy(alpha = 0.35f)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Bilah pemutar musik mini yang melayang di atas navigasi bawah ketika dialog pemutar ditutup,
 * sehingga pengguna dapat terus mendengarkan di latar belakang, mengganti lagu, atau membuka kembali lirik.
 */
@kotlin.OptIn(ExperimentalSharedTransitionApi::class, ExperimentalAnimationApi::class)
@Composable
fun LiquidMusicMiniPlayerBar(
    musicState: BackgroundMusicState,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    onOpenPlayer: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNextTrack: () -> Unit,
    onStopPlayback: () -> Unit,
    modifier: Modifier = Modifier,
    reduceEffects: Boolean = false
) {
    val activeItem = musicState.activeItem ?: return
    val preview = musicState.previewState
    val glass = LocalLiquidGlassColors.current
    val coverFile = preview?.coverFile
    var coverBitmap by remember(activeItem.id, coverFile?.absolutePath) {
        mutableStateOf<ImageBitmap?>(
            CollectionCoverMemoryCache.get("${activeItem.id}_${activeItem.sha256}")
        )
    }

    LaunchedEffect(activeItem.id, coverFile?.absolutePath) {
        if (coverFile != null) {
            val decoded = withContext(Dispatchers.IO) {
                if (coverFile.exists() && coverFile.length() > 0L) {
                    decodeSampledBitmapFromPath(coverFile.absolutePath, maxDim = 256)
                } else null
            }
            if (decoded != null) {
                CollectionCoverMemoryCache.put("${activeItem.id}_${activeItem.sha256}", decoded)
                coverBitmap = decoded
            }
        }
    }

    val title = preview?.audioTitle?.takeIf { it.isNotBlank() }
        ?: activeItem.displayName.substringBeforeLast('.').ifBlank { activeItem.displayName }
    val subtitle = buildString {
        val artist = preview?.audioArtist?.takeIf { it.isNotBlank() }
        when {
            musicState.errorMessage != null -> append(tr("Gagal memuat", "Failed to load"))
            musicState.isBuffering || musicState.isPreparing -> append(tr("Menyiapkan audio...", "Preparing audio..."))
            artist != null -> append(artist)
            else -> append(tr("Pemutar Musik Latar Belakang", "Background Music Player"))
        }
        musicState.queuePositionLabel?.let {
            append(" • ")
            append(it)
        }
    }
    val progressFraction = if (musicState.durationMs > 0L) {
        (musicState.positionMs.toFloat() / musicState.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val coverPalette = musicState.coverPalette
    val resolvedMiniUi = CoverColorExtractor.resolveForTheme(
        palette = coverPalette,
        isDark = glass.isDark,
        defaultAccentArgb = glass.accentCyan.toArgb(),
        defaultPanelTopArgb = glass.dockSurface.toArgb(),
        defaultPanelBottomArgb = glass.dockSurface.toArgb(),
        defaultBackdropTopArgb = glass.bgTop.toArgb(),
        defaultBackdropBottomArgb = glass.bgBottom.toArgb()
    )
    val animatedMiniBg by animateColorAsState(
        // Kepekatan permukaan mini player 85% (pilihan Far): cukup pekat
        // agar tulisan di belakang tidak terbaca menembus, warna sampul
        // dan kesan glass tetap terasa.
        targetValue = if (coverPalette.isFromCover) {
            lerp(
                glass.dockSurface,
                Color(resolvedMiniUi.panelTopArgb).copy(alpha = 0.85f),
                if (glass.isDark) 0.44f else 0.58f
            ).copy(alpha = 0.85f)
        } else {
            glass.dockSurface.copy(alpha = 0.85f)
        },
        animationSpec = tween(durationMillis = 420),
        label = "mini_player_bg"
    )
    val animatedMiniAccent by animateColorAsState(
        targetValue = Color(resolvedMiniUi.accentArgb),
        animationSpec = tween(durationMillis = 420),
        label = "mini_player_accent"
    )
    val miniBorderColor = if (coverPalette.isFromCover) {
        animatedMiniAccent.copy(alpha = if (glass.isDark) 0.38f else 0.32f)
    } else if (glass.isDark) {
        glass.glassBorderTop
    } else {
        glass.fieldBorder
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(
                WindowInsets.navigationBars
                    .union(WindowInsets.displayCutout)
                    .only(WindowInsetsSides.Horizontal)
            )
            .padding(horizontal = 14.dp)
            .frostedGlassSurface(
                shape = RoundedCornerShape(32.dp),
                tint = animatedMiniBg,
                shadowElevation = 16.dp,
                highlight = miniBorderColor,
                highlightBottom = miniBorderColor.copy(alpha = miniBorderColor.alpha * 0.5f),
                // Tanpa peluruhan alpha ke bawah: 85% merata seperti contoh
                // yang dipilih Far.
                bottomAlphaFactor = 1f,
                reduceEffects = reduceEffects
            )
            .testTag("music_mini_player_container")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 4.dp, top = 6.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onOpenPlayer() }
                    .testTag("music_mini_player_bar")
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val coverSharedModifier: Modifier =
                    if (sharedTransitionScope != null && animatedVisibilityScope != null) {
                        with(sharedTransitionScope) {
                            Modifier.sharedElement(
                                rememberSharedContentState(key = "music-cover-${activeItem.id}"),
                                animatedVisibilityScope = animatedVisibilityScope,
                                boundsTransform = BoundsTransform { _, _ ->
                                    spring(dampingRatio = 0.86f, stiffness = 380f)
                                },
                                zIndexInOverlay = 2f
                            )
                        }
                    } else {
                        Modifier
                    }
                Box(
                    modifier = Modifier
                        .then(coverSharedModifier)
                        .size(52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(animatedMiniAccent.copy(alpha = 0.16f))
                        .border(1.dp, animatedMiniAccent.copy(alpha = 0.40f), RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    // Ganti lagu: sampul crossfade halus di dalam kotak
                    // yang sama, tanpa mengubah batas shared element.
                    AnimatedContent(
                        targetState = coverBitmap,
                        contentKey = { bmp -> activeItem.id to (bmp != null) },
                        transitionSpec = {
                            (fadeIn(animationSpec = tween(durationMillis = 260)) +
                                scaleIn(
                                    initialScale = 0.92f,
                                    animationSpec = tween(durationMillis = 260)
                                )) togetherWith
                                (fadeOut(animationSpec = tween(durationMillis = 200)) +
                                    scaleOut(
                                        targetScale = 0.96f,
                                        animationSpec = tween(durationMillis = 200)
                                    ))
                        },
                        label = "mini_player_cover"
                    ) { bmp ->
                        if (bmp != null) {
                            Image(
                                bitmap = bmp,
                                contentDescription = tr("Sampul $title", "Cover of $title"),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MusicNote,
                                    contentDescription = null,
                                    tint = animatedMiniAccent,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }
                }

                // Judul/artis crossfade mengikuti lagu; perubahan
                // subtitel lagu yang sama (menyiapkan -> artis) tampil
                // di tempat tanpa animasi ulang.
                AnimatedContent(
                    targetState = Triple(activeItem.id, title, subtitle),
                    contentKey = { it.first },
                    transitionSpec = {
                        (fadeIn(animationSpec = tween(durationMillis = 260)) +
                            slideInVertically(
                                animationSpec = tween(durationMillis = 260)
                            ) { fullHeight -> fullHeight / 3 }) togetherWith
                            (fadeOut(animationSpec = tween(durationMillis = 180)) +
                                slideOutVertically(
                                    animationSpec = tween(durationMillis = 180)
                                ) { fullHeight -> -fullHeight / 3 })
                    },
                    label = "mini_player_text",
                    modifier = Modifier.weight(1f)
                ) { (_, animatedTitle, animatedSubtitle) ->
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = animatedTitle,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 15.sp,
                                lineHeight = 18.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = glass.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("text_mini_player_title")
                        )
                        Text(
                            text = animatedSubtitle,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 12.sp,
                                lineHeight = 15.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = if (musicState.errorMessage != null) {
                                glass.statusError
                            } else {
                                glass.textSecondary
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("text_mini_player_subtitle")
                        )
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onTogglePlayPause,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("btn_mini_player_play_pause")
                ) {
                    AnimatedContent(
                        targetState = musicState.isPlaying,
                        transitionSpec = {
                            (fadeIn(animationSpec = tween(durationMillis = 160)) +
                                scaleIn(
                                    initialScale = 0.8f,
                                    animationSpec = tween(durationMillis = 160)
                                )) togetherWith
                                (fadeOut(animationSpec = tween(durationMillis = 120)) +
                                    scaleOut(
                                        targetScale = 0.8f,
                                        animationSpec = tween(durationMillis = 120)
                                    ))
                        },
                        label = "mini_player_play_pause"
                    ) { playing ->
                        Icon(
                            imageVector = if (playing) {
                                Icons.Default.Pause
                            } else {
                                Icons.Default.PlayArrow
                            },
                            contentDescription = if (playing) {
                                tr("Jeda musik", "Pause music")
                            } else {
                                tr("Putar musik", "Play music")
                            },
                            tint = animatedMiniAccent
                        )
                    }
                }

                IconButton(
                    onClick = onNextTrack,
                    enabled = musicState.hasNext,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("btn_mini_player_next")
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipNext,
                        contentDescription = tr("Lagu berikutnya", "Next track"),
                        tint = if (musicState.hasNext) glass.textPrimary else glass.textSecondary.copy(alpha = 0.35f)
                    )
                }

                IconButton(
                    onClick = onStopPlayback,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("btn_mini_player_stop")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = tr("Hentikan pemutar musik", "Stop music player"),
                        tint = glass.textSecondary
                    )
                }
            }
        }

        // Bilah progres di bagian bawah di dalam pill: garis tipis
        // membulat dengan inset kiri-kanan mengikuti lengkungan pill,
        // tidak menyentuh tepi dan tidak menutupi teks/tombol.
        val animatedProgress by animateFloatAsState(
            targetValue = progressFraction,
            animationSpec = tween(durationMillis = 350),
            label = "mini_player_progress"
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 18.dp, top = 3.dp, bottom = 8.dp)
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(if (glass.isDark) Color(0x33FFFFFF) else Color.Black.copy(alpha = 0.12f))
                .testTag("music_mini_player_progress")
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedProgress)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(2.dp))
                    .background(animatedMiniAccent)
            )
        }
    }
}

@Composable
private fun MusicArtworkBox(
    coverBitmap: ImageBitmap?,
    displayName: String,
    badgeText: String,
    coverSize: Dp,
    compact: Boolean,
    accentCyan: Color,
    modifier: Modifier = Modifier
) {
    val glass = LocalLiquidGlassColors.current
    val fallbackBgColors = if (glass.isDark) {
        listOf(Color(0xFF1A1C2E), Color(0xFF2D1B4E), Color(0xFF0F2027))
    } else {
        listOf(accentCyan.copy(alpha = 0.14f), glass.glassSurfaceElevated, accentCyan.copy(alpha = 0.08f))
    }
    Box(
        modifier = modifier
            .size(coverSize)
            .clip(RoundedCornerShape(if (compact) 14.dp else 18.dp))
            .background(Brush.linearGradient(colors = fallbackBgColors))
            .border(1.5.dp, accentCyan.copy(alpha = if (glass.isDark) 0.65f else 0.45f), RoundedCornerShape(if (compact) 14.dp else 18.dp))
            .testTag("in_app_music_cover"),
        contentAlignment = Alignment.Center
    ) {
        if (coverBitmap != null) {
            Image(
                bitmap = coverBitmap,
                contentDescription = tr("Sampul Musik $displayName", "Music cover of $displayName"),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(if (compact) 28.dp else 44.dp)
                        .clip(CircleShape)
                        .background(accentCyan.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.AudioFile,
                        contentDescription = tr("Sampul Musik", "Music Cover"),
                        tint = accentCyan,
                        modifier = Modifier.size(if (compact) 16.dp else 26.dp)
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = accentCyan,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun MusicLyricsToggleChip(
    showLyrics: Boolean,
    accentColor: Color,
    onToggle: () -> Unit
) {
    val glass = LocalLiquidGlassColors.current
    val chipBg by animateColorAsState(
        targetValue = if (showLyrics) {
            accentColor.copy(alpha = if (glass.isDark) 0.20f else 0.14f)
        } else {
            accentColor.copy(alpha = if (glass.isDark) 0.10f else 0.08f)
        },
        animationSpec = tween(durationMillis = 280),
        label = "lyrics_chip_bg"
    )
    val chipBorder by animateColorAsState(
        targetValue = accentColor.copy(
            alpha = if (showLyrics) (if (glass.isDark) 0.48f else 0.38f)
            else (if (glass.isDark) 0.28f else 0.24f)
        ),
        animationSpec = tween(durationMillis = 280),
        label = "lyrics_chip_border"
    )
    val contentTint by animateColorAsState(
        targetValue = if (showLyrics) accentColor else glass.textPrimary,
        animationSpec = tween(durationMillis = 280),
        label = "lyrics_chip_tint"
    )
    val arrowRotation by animateFloatAsState(
        targetValue = if (showLyrics) 180f else 0f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 420f),
        label = "lyrics_chip_arrow"
    )
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(chipBg)
            .border(width = 1.dp, color = chipBorder, shape = RoundedCornerShape(50))
            .clickable(onClick = onToggle)
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .testTag("btn_toggle_music_lyrics"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = Icons.Default.Lyrics,
            contentDescription = if (showLyrics) tr("Sembunyikan Lirik", "Hide Lyrics") else tr("Tampilkan Lirik", "Show Lyrics"),
            tint = accentColor,
            modifier = Modifier.size(12.dp)
        )
        Text(
            text = com.example.ui.tr("Lirik", "Lyrics"),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
            color = contentTint,
            maxLines = 1
        )
        Icon(
            imageVector = Icons.Default.KeyboardArrowDown,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier
                .size(12.dp)
                .graphicsLayer { rotationZ = arrowRotation }
        )
    }
}

@Composable
private fun MusicTranslateChip(
    active: Boolean,
    loading: Boolean,
    accentColor: Color,
    onToggle: () -> Unit
) {
    val glass = LocalLiquidGlassColors.current
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(accentColor.copy(alpha = if (active) 0.20f else 0.10f))
            .border(1.dp, accentColor.copy(alpha = if (active) 0.48f else 0.28f), RoundedCornerShape(50))
            .clickable(onClick = onToggle)
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .testTag("btn_translate_lyrics"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(12.dp), strokeWidth = 2.dp, color = accentColor
            )
        } else {
            Icon(Icons.Default.Translate, contentDescription = tr("Terjemahkan Lirik", "Translate Lyrics"),
                tint = accentColor, modifier = Modifier.size(12.dp))
        }
        Text(
            text = if (loading) tr("Menerjemahkan...", "Translating...") else tr("Terjemahkan", "Translate"),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
            color = if (active) accentColor else glass.textPrimary,
            maxLines = 1
        )
    }
}

@Composable
private fun MusicBufferingLine(
    curSec: Int,
    targetSec: Int
) {
    val glass = LocalLiquidGlassColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.testTag("music_inline_buffering_indicator")
    ) {
        CircularProgressIndicator(
            color = glass.accentCyan,
            strokeWidth = 2.dp,
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = tr("Buffering musik ($curSec/${targetSec} dtk) • Otomatis putar", "Buffering music ($curSec/${targetSec}s) • Auto-play"),
            style = MaterialTheme.typography.labelSmall,
            color = glass.accentCyan,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MusicLyricsPanel(
    itemId: String,
    lyricLines: List<AudioLyricLine>,
    translatedLines: List<String>? = null,
    hasSyncedLyrics: Boolean,
    exoPlayer: ExoPlayer,
    isPlaying: Boolean,
    isUserSeeking: Boolean = false,
    fallbackPosMs: Long,
    durationMs: Long = 0L,
    seekSyncVersion: Int,
    onLineClickSeek: (Long) -> Unit,
    panelBrush: Brush? = null,
    panelBorderColor: Color? = null,
    panelAccentColor: Color? = null,
    modifier: Modifier = Modifier
) {
    val glass = LocalLiquidGlassColors.current
    // Warna aktif mengikuti aksen sampul lagu atau biru cyan terang (LiquidElectricCyan)
    val lyricCyan = panelAccentColor ?: if (glass.isDark) glass.accentCyan else LiquidElectricCyan
    // Daftar lirik langsung dibuka di baris anchor aktif agar tidak ada
    // animasi scroll meluncur bersaing dengan fade buka player. Sapuan
    // karaoke/terjemahan tidak ditahan sama sekali.
    val initialAnchorIndex = remember(itemId) {
        if (!hasSyncedLyrics || lyricLines.isEmpty()) {
            0
        } else {
            val startPosMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                .takeIf { it > 0L } ?: fallbackPosMs
            val phase = resolveLyricPlaybackPhase(
                lyricLines = lyricLines,
                posMs = startPosMs,
                durationMs = durationMs
            )
            when {
                phase.instrumentalGap != null &&
                    phase.gapInsertBeforeLineIndex in 0 until lyricLines.size ->
                    (phase.gapInsertBeforeLineIndex - 1).coerceAtLeast(0)
                phase.instrumentalGap != null ->
                    (lyricLines.size - 1).coerceAtLeast(0)
                phase.activeLineIndex >= 0 ->
                    (phase.activeLineIndex - 1).coerceAtLeast(0)
                else -> 0
            }
        }
    }
    val lyricsListState = rememberLazyListState(
        initialFirstVisibleItemIndex = initialAnchorIndex
    )
    // Auto-scroll animasi hanya untuk pergantian baris setelah panel
    // settle; 300ms pertama (fade/morfosis) tidak ada scroll meluncur.
    var lyricsAutoScrollReady by remember(itemId) { mutableStateOf(false) }
    LaunchedEffect(itemId) {
        kotlinx.coroutines.delay(300)
        lyricsAutoScrollReady = true
    }
    val isUserDraggingLyrics by lyricsListState.interactionSource.collectIsDraggedAsState()
    var isUserTouchingLyrics by remember(itemId) { mutableStateOf(false) }
    val isUserManuallyControlling = isUserTouchingLyrics || isUserDraggingLyrics
    val lyricClockMsState = remember(itemId) { mutableLongStateOf(fallbackPosMs) }
    val lyricClockExactMsState = remember(itemId) { mutableDoubleStateOf(fallbackPosMs.toDouble()) }

    // Dengarkan loncatan posisi / play-pause ExoPlayer langsung tanpa delay polling 200-450ms
    DisposableEffect(exoPlayer, itemId, hasSyncedLyrics) {
        if (!hasSyncedLyrics) {
            onDispose { }
        } else {
            val syncListener = object : Player.Listener {
                override fun onPositionDiscontinuity(
                    oldPosition: Player.PositionInfo,
                    newPosition: Player.PositionInfo,
                    reason: Int
                ) {
                    val p = exoPlayer.currentPosition.coerceAtLeast(0L)
                    lyricClockExactMsState.doubleValue = p.toDouble()
                    lyricClockMsState.longValue = p
                }

                override fun onIsPlayingChanged(playing: Boolean) {
                    val p = exoPlayer.currentPosition.coerceAtLeast(0L)
                    if (p > 0L || playing) {
                        lyricClockExactMsState.doubleValue = p.toDouble()
                        lyricClockMsState.longValue = p
                    }
                }
            }
            exoPlayer.addListener(syncListener)
            onDispose {
                exoPlayer.removeListener(syncListener)
            }
        }
    }

    // Saat dijeda atau user menggeser seekbar, sinkronkan posisi lirik seketika
    LaunchedEffect(itemId, fallbackPosMs, isUserSeeking, seekSyncVersion, isPlaying) {
        if (!hasSyncedLyrics) return@LaunchedEffect
        if (isUserSeeking || !isPlaying) {
            val exoPos = exoPlayer.currentPosition.coerceAtLeast(0L)
            val synced = if (isUserSeeking || fallbackPosMs > 0L || exoPos <= 0L) fallbackPosMs else exoPos
            lyricClockExactMsState.doubleValue = synced.toDouble()
            lyricClockMsState.longValue = synced
        }
    }

    // Jam vsync sub-milidetik dengan phase-lock halus agar sapuan word-by-word 60/90/120fps tidak tersendat oleh interval tick AudioTrack ExoPlayer
    LaunchedEffect(itemId, seekSyncVersion, isPlaying, isUserSeeking) {
        if (!hasSyncedLyrics || isUserSeeking) return@LaunchedEffect
        val initialExoPos = exoPlayer.currentPosition.coerceAtLeast(0L)
        val startMs = if (initialExoPos > 0L) initialExoPos else fallbackPosMs
        lyricClockExactMsState.doubleValue = startMs.toDouble()
        lyricClockMsState.longValue = startMs

        if (!isPlaying) return@LaunchedEffect

        var lastFrameNanos = 0L
        while (isActive && isPlaying) {
            withFrameNanos { frameNanos ->
                val exoPos = exoPlayer.currentPosition.coerceAtLeast(0L)
                val speed = exoPlayer.playbackParameters.speed.coerceIn(0.25f, 3.0f)
                val actPlaying = exoPlayer.isPlaying
                val deltaNanos = if (lastFrameNanos > 0L && frameNanos > lastFrameNanos) {
                    frameNanos - lastFrameNanos
                } else {
                    0L
                }
                lastFrameNanos = frameNanos

                val nextExact = advanceSmoothLyricExactClockMs(
                    exoPosMs = exoPos,
                    prevExactMs = lyricClockExactMsState.doubleValue,
                    frameDeltaNanos = deltaNanos,
                    playbackSpeed = speed,
                    isExoActivelyPlaying = actPlaying
                )
                lyricClockExactMsState.doubleValue = nextExact
                val roundedMs = nextExact.toLong()
                if (roundedMs != lyricClockMsState.longValue) {
                    lyricClockMsState.longValue = roundedMs
                }
            }
        }
    }

    val lyricPhase by remember(lyricLines, hasSyncedLyrics, durationMs) {
        derivedStateOf {
            if (!hasSyncedLyrics) {
                LyricPlaybackPhase(activeLineIndex = -1)
            } else {
                resolveLyricPlaybackPhase(
                    lyricLines = lyricLines,
                    posMs = lyricClockMsState.longValue,
                    durationMs = durationMs
                )
            }
        }
    }
    val activeLyricIndex = lyricPhase.activeLineIndex
    val scrollAnchorIndex = when {
        lyricPhase.instrumentalGap != null && lyricPhase.gapInsertBeforeLineIndex in 0 until lyricLines.size ->
            (lyricPhase.gapInsertBeforeLineIndex - 1).coerceAtLeast(0)
        lyricPhase.instrumentalGap != null ->
            (lyricLines.size - 1).coerceAtLeast(0)
        activeLyricIndex >= 0 -> (activeLyricIndex - 1).coerceAtLeast(0)
        else -> -1
    }

    // Hanya jalankan animateScrollToItem saat pergantian baris aktif/jeda instrumen & batalkan jika user menyentuh layar
    LaunchedEffect(scrollAnchorIndex, hasSyncedLyrics, lyricsAutoScrollReady) {
        if (!hasSyncedLyrics || scrollAnchorIndex < 0) return@LaunchedEffect
        if (!lyricsAutoScrollReady) return@LaunchedEffect
        if (isUserManuallyControlling) return@LaunchedEffect
        if (lyricsListState.isScrollInProgress && isUserTouchingLyrics) return@LaunchedEffect
        coroutineScope {
            val scrollJob = launch {
                runCatching {
                    lyricsListState.animateScrollToItem(
                        index = scrollAnchorIndex
                    )
                }
            }
            val touchWatcherJob = launch {
                snapshotFlow { isUserManuallyControlling }.first { it }
                scrollJob.cancel()
            }
            scrollJob.join()
            touchWatcherJob.cancel()
        }
    }

    // Ukuran 18.sp sedikit lebih besar & nyaman dibaca, namun identik antara aktif/non-aktif agar tidak melompat atau pecah
    val activeLyricStyle = MaterialTheme.typography.bodyLarge.copy(
        fontSize = 18.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.Bold
    )
    val inactiveLyricStyle = MaterialTheme.typography.bodyLarge.copy(
        fontSize = 18.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.Medium
    )

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .let { mod ->
                if (panelBrush != null) mod.background(panelBrush)
                else mod.background(if (glass.isDark) Color(0x99061224) else glass.glassSurfaceElevated)
            }
            .background(
                Brush.verticalGradient(
                    0f to Color.White.copy(alpha = if (glass.isDark) 0.10f else 0.30f),
                    0.42f to Color.White.copy(alpha = 0f)
                )
            )
            .border(
                1.dp,
                panelBorderColor ?: if (glass.isDark) glass.glassBorderTop else glass.fieldBorder,
                RoundedCornerShape(24.dp)
            )
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("music_lyrics_panel")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Lyrics,
                    contentDescription = null,
                    tint = lyricCyan,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (hasSyncedLyrics) tr("Lirik Tersinkron", "Synced Lyrics") else tr("Lirik Lagu", "Song Lyrics"),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = lyricCyan,
                    maxLines = 1
                )
            }
            if (hasSyncedLyrics) {
                Text(
                    text = com.example.ui.tr("Ketuk baris untuk lompat", "Tap a line to jump"),
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Banner gelombang musik terpasang di atas daftar lirik agar indeks baris tidak bergeser & tidak pernah delay/tumpang-tindih saat pindah ke vokal
        AnimatedVisibility(
            visible = lyricPhase.instrumentalGap != null,
            enter = fadeIn(animationSpec = tween(110)) + expandVertically(animationSpec = tween(130)),
            exit = fadeOut(animationSpec = tween(90)) + shrinkVertically(animationSpec = tween(110))
        ) {
            val targetNextTs = lyricPhase.gapInsertBeforeLineIndex
                .takeIf { it in lyricLines.indices }
                ?.let { lyricLines[it].timestampMs }
            Column {
                InstrumentalInterludeRow(
                    gapKind = lyricPhase.instrumentalGap ?: InstrumentalGapKind.INTERLUDE,
                    progress = lyricPhase.gapProgress,
                    remainingGapMs = lyricPhase.remainingGapMs,
                    isPlaying = isPlaying,
                    accentCyan = lyricCyan,
                    onClick = targetNextTs?.let { ts -> { onLineClickSeek(ts) } }
                )
                Spacer(modifier = Modifier.height(6.dp))
            }
        }

        LazyColumn(
            state = lyricsListState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .pointerInput(itemId) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            isUserTouchingLyrics = event.changes.any { it.pressed }
                        }
                    }
                },
            contentPadding = PaddingValues(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            itemsIndexed(
                items = lyricLines,
                key = { index, line -> "${index}_${line.timestampMs ?: -1L}" },
                contentType = { _, line -> if (line.segments.isNotEmpty()) 1 else 0 }
            ) { index, line ->
                val isCueLine = isInstrumentalCueText(line.text)
                val isActive = index == activeLyricIndex
                val lineTimestamp = line.timestampMs
                val nextLineTimestamp = lyricLines.getOrNull(index + 1)?.timestampMs
                val animatedRowBg by animateColorAsState(
                    targetValue = when {
                        isActive && line.segments.isNotEmpty() -> lyricCyan.copy(alpha = 0.09f)
                        isActive -> lyricCyan.copy(alpha = 0.14f)
                        else -> Color.Transparent
                    },
                    animationSpec = tween(durationMillis = 110),
                    label = "lyric_row_bg"
                )
                val animatedTextColor by animateColorAsState(
                    targetValue = when {
                        isActive -> lyricCyan
                        hasSyncedLyrics -> glass.textSecondary.copy(alpha = 0.85f)
                        else -> glass.textPrimary.copy(alpha = 0.92f)
                    },
                    animationSpec = tween(durationMillis = 110),
                    label = "lyric_row_text_color"
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(animatedRowBg)
                        .semantics { text = AnnotatedString(line.text) }
                        .then(
                            if (lineTimestamp != null) {
                                Modifier.clickable { onLineClickSeek(lineTimestamp) }
                            } else {
                                Modifier
                            }
                        )
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Column {
                        if (isActive && line.segments.isNotEmpty()) {
                            ElrcKaraokeFlowRow(
                                line = line,
                                nextLineTimestampMs = nextLineTimestamp,
                                exactPosMsProvider = { lyricClockExactMsState.doubleValue },
                                activeCyan = lyricCyan,
                                lyricStyle = activeLyricStyle
                            )
                        } else {
                            Text(
                                text = if (isCueLine) "• ♪ •" else line.text,
                                style = if (isActive) activeLyricStyle else inactiveLyricStyle,
                                color = animatedTextColor,
                                textAlign = TextAlign.Start
                            )
                        }
                        val translation = translatedLines?.getOrNull(index)?.takeIf { it.isNotBlank() && !isCueLine }
                        if (translation != null) {
                            if (isActive && line.segments.isNotEmpty()) {
                                // Word-timed: terjemahan ikut tersapu seiring progres kata asli.
                                // Line-timed (tanpa segments) & baris non-aktif tetap plain di bawah.
                                SweptTranslationText(
                                    text = translation,
                                    line = line,
                                    nextLineTimestampMs = nextLineTimestamp,
                                    exactPosMsProvider = { lyricClockExactMsState.doubleValue },
                                    activeColor = lyricCyan.copy(alpha = 0.85f),
                                    upcomingColor = glass.textSecondary.copy(alpha = 0.65f),
                                    textStyle = inactiveLyricStyle.copy(fontSize = 14.sp),
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            } else {
                                Text(
                                    text = translation,
                                    style = inactiveLyricStyle.copy(fontSize = 14.sp),
                                    color = if (isActive) lyricCyan.copy(alpha = 0.85f)
                                        else glass.textSecondary.copy(alpha = 0.65f),
                                    textAlign = TextAlign.Start,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InstrumentalInterludeRow(
    gapKind: InstrumentalGapKind,
    progress: Float,
    remainingGapMs: Long,
    isPlaying: Boolean,
    accentCyan: Color,
    onClick: (() -> Unit)?
) {
    val infiniteTransition = rememberInfiniteTransition(label = "instrumental_wave")
    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * kotlin.math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1350, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "instrumental_wave_phase"
    )

    val labelText = when (gapKind) {
        InstrumentalGapKind.INTRO -> tr("Intro • Musik", "Intro • Music")
        InstrumentalGapKind.INTERLUDE -> tr("Instrumen • Musik", "Instrumental • Music")
        InstrumentalGapKind.OUTRO -> tr("Outro • Musik", "Outro • Music")
    }
    val remainingSec = ((remainingGapMs + 500L) / 1000L).coerceAtLeast(0L)
    val clampedProgress = progress.coerceIn(0f, 1f)

    val glass = LocalLiquidGlassColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        accentCyan.copy(alpha = if (glass.isDark) 0.16f else 0.12f),
                        if (glass.isDark) Color(0x8808182E) else accentCyan.copy(alpha = 0.05f),
                        accentCyan.copy(alpha = 0.08f)
                    )
                )
            )
            .border(1.dp, accentCyan.copy(alpha = 0.36f), RoundedCornerShape(12.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag("music_lyrics_instrumental_indicator")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .width(36.dp)
                    .height(16.dp)
            ) {
                val barCount = 7
                val stepX = size.width / (barCount + 1)
                val centerY = size.height / 2f
                val maxHalfHeight = (size.height / 2f) - 1.5.dp.toPx()
                val minHalfHeight = 2.dp.toPx()
                val barStrokePx = 2.5.dp.toPx()

                for (i in 0 until barCount) {
                    val envelope = 1f - (kotlin.math.abs(i - (barCount - 1) / 2f) / 4.2f)
                    val oscillation = if (isPlaying) {
                        0.5f + 0.5f * kotlin.math.sin(wavePhase + i * 0.85f)
                    } else {
                        0.28f + 0.12f * ((i + 1) % 2)
                    }
                    val halfH = minHalfHeight + (maxHalfHeight - minHalfHeight) * oscillation * envelope.coerceIn(0.45f, 1f)
                    val x = stepX * (i + 1)
                    val alpha = if (isPlaying) 0.55f + 0.45f * oscillation else 0.50f
                    drawLine(
                        color = accentCyan.copy(alpha = alpha),
                        start = Offset(x, centerY - halfH),
                        end = Offset(x, centerY + halfH),
                        strokeWidth = barStrokePx,
                        cap = StrokeCap.Round
                    )
                }
            }

            Text(
                text = labelText,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = accentCyan,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            val rightBadgeText = when {
                remainingSec >= 1L -> tr("${remainingSec} dtk", "${remainingSec}s")
                !isPlaying -> tr("Jeda", "Paused")
                else -> null
            }
            if (rightBadgeText != null) {
                Text(
                    text = rightBadgeText,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = accentCyan.copy(alpha = 0.90f),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(accentCyan.copy(alpha = 0.14f))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(5.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .clip(RoundedCornerShape(50))
                .background(if (glass.isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.10f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(clampedProgress.coerceIn(0.03f, 1f))
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(50))
                    .background(accentCyan.copy(alpha = 0.85f))
            )
        }
    }
}

/**
 * Fraksi sapuan satu baris word-timed: rata-rata tertimbang panjang teks dari
 * progres wipe tiap token (computeSyllableWipeProgressExact yang sama dengan
 * token asli), jadi terjemahan terungkap seiring kata asli tersapu — termasuk
 * nada panjang, karena token yang ditahan lama progresnya lambat.
 */
internal fun computeLineWipeProgressExact(
    tokens: List<ElrcResolvedToken>,
    exactPosMs: Double
): Float {
    var weightedSum = 0f
    var totalWeight = 0f
    for (token in tokens) {
        val weight = token.text.length.toFloat()
        if (weight <= 0f) continue
        weightedSum += weight * computeSyllableWipeProgressExact(
            startMs = token.startMs,
            endMs = token.endMs,
            exactPosMs = exactPosMs
        )
        totalWeight += weight
    }
    if (totalWeight <= 0f) return 1f
    return (weightedSum / totalWeight).coerceIn(0f, 1f)
}

/**
 * Snapshot satu baris visual hasil layout teks untuk sapuan karaoke.
 * [weight] = jumlah karakter terlihat di baris itu (tanpa spasi ekor hasil
 * wrap), dipakai membagi progres sapuan antarbaris secara berurutan.
 */
private data class SweepTextLine(
    val left: Float,
    val right: Float,
    val top: Float,
    val bottom: Float,
    val weight: Float
)

private fun TextLayoutResult.toSweepTextLines(): List<SweepTextLine> =
    List(lineCount) { lineIndex ->
        val visibleStart = getLineStart(lineIndex)
        val visibleEnd = getLineEnd(lineIndex, visibleEnd = true)
        SweepTextLine(
            left = getLineLeft(lineIndex),
            right = getLineRight(lineIndex),
            top = getLineTop(lineIndex),
            bottom = getLineBottom(lineIndex),
            weight = (visibleEnd - visibleStart).coerceAtLeast(0).toFloat()
        )
    }

/**
 * State layout untuk sapuan. Sengaja TIDAK dibaca di fase komposisi — hanya
 * ditulis dari onTextLayout (berubah saat teks/ukuran berubah saja) dan
 * dibaca di dalam drawWithContent, jadi perubahan layout hanya menginvalidasi
 * draw, bukan rekomposisi. Nilai list yang sama persis juga tidak
 * menginvalidasi apa pun (structural equality policy bawaan mutableStateOf).
 */
@Composable
private fun rememberSweepTextLinesState() =
    remember { mutableStateOf<List<SweepTextLine>?>(null) }

/**
 * Sapu mask teks yang sudah digambar (drawContent) dengan warna aktif ->
 * upcoming secara BERURUTAN mengikuti urutan baca.
 *
 * Satu baris / layout belum diketahui: persis perilaku lama, satu brush
 * horizontal selebar Text.
 *
 * Banyak baris (wrap): progres [progress] dipetakan ke total bobot karakter
 * semua baris; tiap baris dapat progres lokal
 * clamp((progress * totalWeight - weightBeforeLine) / lineWeight), jadi
 * baris ke-2 baru mulai tersapu setelah baris ke-1 selesai — bukan paralel
 * kiri-ke-kanan di semua baris sekaligus. Tiap baris dicat SrcIn hanya pada
 * pita vertikalnya sendiri (batas antarbaris di tengah celah top/bottom,
 * baris pertama mulai di 0 dan terakhir sampai dasar Text, jadi tidak ada
 * celah/tumpang tindih yang menyisakan mask putih), selebar penuh Text agar
 * overhang glyph horizontal tetap kena warna; brush-nya sendiri digeser ke
 * left/right baris itu. Feather di ujung baris menyambung ke awal baris
 * berikutnya karena progres lokal baris berikutnya mulai > 0 tepat saat
 * baris sebelumnya mendekati 1.
 *
 * Asumsi LTR (textAlign Start): urutan baris tetap benar untuk RTL, tapi
 * arah sapuan di dalam baris tetap kiri-ke-kanan seperti perilaku lama.
 */
private fun DrawScope.drawSequentialKaraokeSweep(
    lines: List<SweepTextLine>?,
    progress: Float,
    activeColor: Color,
    upcomingColor: Color
) {
    val p = progress.coerceIn(0f, 1f)
    when {
        p <= 0f -> {
            drawRect(color = upcomingColor, blendMode = BlendMode.SrcIn)
            return
        }
        p >= 1f -> {
            drawRect(color = activeColor, blendMode = BlendMode.SrcIn)
            return
        }
    }
    val totalWeight = lines?.sumOf { it.weight.toDouble() }?.toFloat() ?: 0f
    if (lines == null || lines.size <= 1 || totalWeight <= 0f) {
        drawRect(
            brush = buildKaraokeSweepBrush(
                wipeProgress = p,
                tokenWidthPx = size.width,
                activeColor = activeColor,
                upcomingColor = upcomingColor
            ),
            blendMode = BlendMode.SrcIn
        )
        return
    }
    val sweptWeight = p * totalWeight
    var weightBeforeLine = 0f
    lines.forEachIndexed { index, line ->
        val localProgress = if (line.weight > 0f) {
            ((sweptWeight - weightBeforeLine) / line.weight).coerceIn(0f, 1f)
        } else if (sweptWeight >= weightBeforeLine) {
            1f
        } else {
            0f
        }
        weightBeforeLine += line.weight

        val bandTop = if (index == 0) {
            0f
        } else {
            ((lines[index - 1].bottom + line.top) / 2f).coerceIn(0f, size.height)
        }
        val bandBottom = if (index == lines.lastIndex) {
            size.height
        } else {
            ((line.bottom + lines[index + 1].top) / 2f).coerceIn(bandTop, size.height)
        }
        if (bandBottom <= bandTop) return@forEachIndexed
        val bandTopLeft = Offset(0f, bandTop)
        val bandSize = Size(size.width, bandBottom - bandTop)
        val lineWidthPx = (line.right - line.left).coerceAtLeast(0f)
        when {
            localProgress <= 0f || lineWidthPx <= 0f -> drawRect(
                color = if (localProgress >= 1f) activeColor else upcomingColor,
                topLeft = bandTopLeft,
                size = bandSize,
                blendMode = BlendMode.SrcIn
            )
            localProgress >= 1f -> drawRect(
                color = activeColor,
                topLeft = bandTopLeft,
                size = bandSize,
                blendMode = BlendMode.SrcIn
            )
            else -> drawRect(
                brush = buildKaraokeSweepBrush(
                    wipeProgress = localProgress,
                    tokenWidthPx = lineWidthPx,
                    activeColor = activeColor,
                    upcomingColor = upcomingColor,
                    startXOffsetPx = line.left
                ),
                topLeft = bandTopLeft,
                size = bandSize,
                blendMode = BlendMode.SrcIn
            )
        }
    }
}

/**
 * Baris terjemahan dengan sapuan warna yang sama seperti ElrcSyllableToken:
 * teks dirender 1x sebagai mask putih, warna disapu di fase draw saja
 * (Offscreen + SrcIn + buildKaraokeSweepBrush). Posisi eksak dibaca di dalam
 * drawWithContent, jadi tidak ada rekomposisi per frame — hanya invalidasi
 * draw baris aktif ini, sama seperti token aslinya. Terjemahan yang wrap
 * jadi 2+ baris disapu berurutan per baris (drawSequentialKaraokeSweep).
 */
@Composable
private fun SweptTranslationText(
    text: String,
    line: AudioLyricLine,
    nextLineTimestampMs: Long?,
    exactPosMsProvider: () -> Double,
    activeColor: Color,
    upcomingColor: Color,
    textStyle: TextStyle,
    modifier: Modifier = Modifier
) {
    val resolvedTokens = remember(line, nextLineTimestampMs) {
        resolveElrcLineTokens(line, nextLineTimestampMs)
    }
    val baseMaskStyle = remember(textStyle) {
        textStyle.copy(color = Color.White)
    }
    val sweepLinesState = rememberSweepTextLinesState()
    Text(
        text = text,
        style = baseMaskStyle,
        textAlign = TextAlign.Start,
        onTextLayout = { sweepLinesState.value = it.toSweepTextLines() },
        modifier = modifier
            .graphicsLayer {
                compositingStrategy = CompositingStrategy.Offscreen
            }
            .drawWithContent {
                drawContent()
                drawSequentialKaraokeSweep(
                    lines = sweepLinesState.value,
                    progress = computeLineWipeProgressExact(
                        tokens = resolvedTokens,
                        exactPosMs = exactPosMsProvider()
                    ),
                    activeColor = activeColor,
                    upcomingColor = upcomingColor
                )
            }
    )
}

@kotlin.OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ElrcKaraokeFlowRow(
    line: AudioLyricLine,
    nextLineTimestampMs: Long?,
    exactPosMsProvider: () -> Double,
    activeCyan: Color,
    lyricStyle: TextStyle
) {
    val glass = LocalLiquidGlassColors.current
    val resolvedTokens = remember(line, nextLineTimestampMs) {
        resolveElrcLineTokens(line, nextLineTimestampMs)
    }
    val wordGroups = remember(resolvedTokens) {
        groupElrcTokensByWord(resolvedTokens)
    }
    val upcomingColor = remember(glass.isDark, glass.textPrimary) {
        if (glass.isDark) Color.White.copy(alpha = 0.30f) else glass.textPrimary.copy(alpha = 0.36f)
    }

    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("elrc_active_line_flow_row"),
        horizontalArrangement = Arrangement.Start,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        wordGroups.forEach { group ->
            if (group.size == 1) {
                ElrcSyllableToken(
                    token = group.first(),
                    exactPosMsProvider = exactPosMsProvider,
                    upcomingColor = upcomingColor,
                    activeColor = activeCyan,
                    baseTextStyle = lyricStyle
                )
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    group.forEach { token ->
                        ElrcSyllableToken(
                            token = token,
                            exactPosMsProvider = exactPosMsProvider,
                            upcomingColor = upcomingColor,
                            activeColor = activeCyan,
                            baseTextStyle = lyricStyle
                        )
                    }
                }
            }
        }
    }
}

internal fun buildKaraokeSweepBrush(
    wipeProgress: Float,
    tokenWidthPx: Float,
    activeColor: Color,
    upcomingColor: Color,
    // Geser titik awal sapuan (mis. left baris visual hasil wrap yang tidak
    // mulai di x=0); 0 = perilaku lama. Cabang tokenWidthPx <= 0 di bawah
    // memakai stop fraksional selebar rect, jadi offset tidak berlaku di sana.
    startXOffsetPx: Float = 0f
): Brush {
    val p = wipeProgress.coerceIn(0f, 1f)
    if (p <= 0f) return Brush.horizontalGradient(listOf(upcomingColor, upcomingColor))
    if (p >= 1f) return Brush.horizontalGradient(listOf(activeColor, activeColor))
    if (tokenWidthPx <= 0f) {
        val stops = buildFeatheredGradientColors(
            wipeProgress = p,
            activeColor = activeColor,
            upcomingColor = upcomingColor,
            feather = 0.20f,
            stopCount = 7
        )
        return Brush.horizontalGradient(*stops.toTypedArray())
    }
    val featherPx = (tokenWidthPx * 0.34f).coerceIn(16f, 44f)
    val gradStart = startXOffsetPx - featherPx + p * (tokenWidthPx + featherPx)
    val gradEnd = gradStart + featherPx
    return Brush.horizontalGradient(
        0.00f to activeColor,
        0.22f to lerp(activeColor, upcomingColor, 0.12f),
        0.50f to lerp(activeColor, upcomingColor, 0.50f),
        0.78f to lerp(activeColor, upcomingColor, 0.88f),
        1.00f to upcomingColor,
        startX = gradStart,
        endX = gradEnd
    )
}

@Composable
private fun ElrcSyllableToken(
    token: ElrcResolvedToken,
    exactPosMsProvider: () -> Double,
    upcomingColor: Color,
    activeColor: Color,
    baseTextStyle: TextStyle
) {
    val allowMultiLineWrap = token.text.length > 24
    val baseMaskStyle = remember(baseTextStyle) {
        baseTextStyle.copy(color = Color.White)
    }
    val sweepLinesState = rememberSweepTextLinesState()
    // Render teks 1x saja dengan mask putih; sapuan warna diproses penuh di GPU drawWithContent (Offscreen + SrcIn)
    // tanpa rekomposisi atau pembuatan ulang TextStyle/Paragraph setiap frame!
    // Token panjang (>24 char) yang wrap jadi 2+ baris disapu berurutan per
    // baris visual, sama seperti terjemahan; token 1 baris persis seperti lama.
    Text(
        text = token.text,
        softWrap = allowMultiLineWrap,
        maxLines = if (allowMultiLineWrap) Int.MAX_VALUE else 1,
        style = baseMaskStyle,
        onTextLayout = { sweepLinesState.value = it.toSweepTextLines() },
        modifier = Modifier
            .graphicsLayer {
                compositingStrategy = CompositingStrategy.Offscreen
            }
            .drawWithContent {
                drawContent()
                drawSequentialKaraokeSweep(
                    lines = sweepLinesState.value,
                    progress = computeSyllableWipeProgressExact(
                        startMs = token.startMs,
                        endMs = token.endMs,
                        exactPosMs = exactPosMsProvider()
                    ),
                    activeColor = activeColor,
                    upcomingColor = upcomingColor
                )
            }
            .testTag("elrc_syllable_token_${token.segmentIndex}")
    )
}

internal data class FeatheredPixelGradientSpec(
    val startX: Float,
    val endX: Float,
    val colorStops: List<Pair<Float, Color>>
)

internal fun buildFeatheredPixelGradientSpec(
    wipeProgress: Float,
    tokenWidthPx: Float,
    featherWidthPx: Float,
    activeColor: Color,
    upcomingColor: Color
): FeatheredPixelGradientSpec {
    val p = wipeProgress.coerceIn(0f, 1f)
    val safeWidth = tokenWidthPx.coerceAtLeast(1f)
    val safeFeather = featherWidthPx.coerceIn(60f, 80f)
    val gradStart = -safeFeather + p * (safeWidth + safeFeather)
    val gradEnd = gradStart + safeFeather
    val stops = listOf(0f, 0.16f, 0.33f, 0.50f, 0.67f, 0.84f, 1f).map { u ->
        val smoothU = u * u * (3f - 2f * u)
        u to lerp(activeColor, upcomingColor, smoothU)
    }
    return FeatheredPixelGradientSpec(
        startX = gradStart,
        endX = gradEnd,
        colorStops = stops
    )
}

internal fun buildFeatheredGradientColors(
    wipeProgress: Float,
    activeColor: Color,
    upcomingColor: Color,
    feather: Float = 0.42f,
    stopCount: Int = 9
): List<Pair<Float, Color>> {
    val p = wipeProgress.coerceIn(0f, 1f)
    val span = (2f * feather).coerceAtLeast(0.05f)
    val sweepStart = -span + p * (1f + span)
    val count = stopCount.coerceAtLeast(2)
    return List(count) { step ->
        val x = step.toFloat() / (count - 1).toFloat()
        val rawT = ((x - sweepStart) / span).coerceIn(0f, 1f)
        val smoothT = rawT * rawT * (3f - 2f * rawT)
        x to lerp(activeColor, upcomingColor, smoothT)
    }
}

internal data class ElrcResolvedToken(
    val segmentIndex: Int,
    val text: String,
    val startMs: Long,
    val endMs: Long
)

internal fun resolveElrcLineTokens(
    line: AudioLyricLine,
    nextLineTimestampMs: Long?
): List<ElrcResolvedToken> {
    if (line.segments.isEmpty()) return emptyList()
    return line.segments.mapIndexed { idx, seg ->
        val startMs = seg.startMs
        val nextSegStart = line.segments.getOrNull(idx + 1)?.startMs
        val explicitEnd = seg.endMs?.takeIf { it > startMs }
        val resolvedEnd = when {
            explicitEnd != null -> explicitEnd
            nextSegStart != null && nextSegStart > startMs -> nextSegStart
            nextLineTimestampMs != null && nextLineTimestampMs > startMs ->
                nextLineTimestampMs.coerceAtMost(startMs + 1_600L)
            else -> startMs + 650L
        }.coerceAtLeast(startMs + 100L)
        ElrcResolvedToken(
            segmentIndex = idx,
            text = seg.text,
            startMs = startMs,
            endMs = resolvedEnd
        )
    }
}

internal fun groupElrcTokensByWord(tokens: List<ElrcResolvedToken>): List<List<ElrcResolvedToken>> {
    if (tokens.isEmpty()) return emptyList()
    val groups = ArrayList<List<ElrcResolvedToken>>()
    var currentWord = ArrayList<ElrcResolvedToken>()
    var currentChars = 0

    for (token in tokens) {
        val text = token.text
        if (text.isEmpty()) continue
        if ((text.first().isWhitespace() || currentChars >= 18) && currentWord.isNotEmpty()) {
            groups.add(currentWord)
            currentWord = ArrayList()
            currentChars = 0
        }
        currentWord.add(token)
        currentChars += text.length
        if (text.last().isWhitespace()) {
            groups.add(currentWord)
            currentWord = ArrayList()
            currentChars = 0
        }
    }
    if (currentWord.isNotEmpty()) {
        groups.add(currentWord)
    }
    return groups
}

internal fun computeSyllableWipeProgress(
    startMs: Long,
    endMs: Long,
    posMs: Long
): Float {
    val durationMs = (endMs - startMs).coerceAtLeast(100L)
    return ((posMs - startMs).toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
}

internal fun computeSyllableWipeProgressExact(
    startMs: Long,
    endMs: Long,
    exactPosMs: Double
): Float {
    val durationMs = (endMs - startMs).coerceAtLeast(100L).toDouble()
    return ((exactPosMs - startMs.toDouble()) / durationMs).toFloat().coerceIn(0f, 1f)
}

internal fun computeSyllableScaleFactor(
    startMs: Long,
    endMs: Long,
    posMs: Long,
    maxScaleBoost: Float = 0.05f,
    settleDurationMs: Long = 110L
): Float {
    if (posMs < startMs) return 1f
    val durationMs = (endMs - startMs).coerceAtLeast(100L)
    val smoothStep: (Float) -> Float = { x ->
        val c = x.coerceIn(0f, 1f)
        c * c * (3f - 2f * c)
    }
    val intensity = when {
        posMs <= endMs -> {
            val p = ((posMs - startMs).toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
            when {
                p < 0.22f -> smoothStep(p / 0.22f)
                p <= 0.75f -> 1f
                else -> 1f - 0.55f * smoothStep((p - 0.75f) / 0.25f)
            }
        }
        posMs < endMs + settleDurationMs -> {
            val settleP = ((posMs - endMs).toFloat() / settleDurationMs.toFloat()).coerceIn(0f, 1f)
            0.45f * (1f - smoothStep(settleP))
        }
        else -> 0f
    }
    return 1f + maxScaleBoost * intensity
}

internal fun advanceSmoothLyricExactClockMs(
    exoPosMs: Long,
    prevExactMs: Double,
    frameDeltaNanos: Long,
    playbackSpeed: Float,
    isExoActivelyPlaying: Boolean
): Double {
    if (!isExoActivelyPlaying) {
        return exoPosMs.toDouble()
    }
    val clampedSpeed = playbackSpeed.coerceIn(0.25f, 3.0f).toDouble()
    val dtMs = if (frameDeltaNanos > 0L) {
        ((frameDeltaNanos / 1_000_000.0) * clampedSpeed).coerceIn(0.0, 64.0)
    } else {
        0.0
    }
    val freeRunning = prevExactMs + dtMs
    val diff = exoPosMs.toDouble() - freeRunning
    return when {
        // Hard snap hanya saat loncatan besar (seek / buffer stall > 240ms)
        kotlin.math.abs(diff) > 240.0 -> exoPosMs.toDouble()
        // Phase-lock lembut ke posisi AudioTrack HAL agar selalu sejalan tanpa pernah melompat atau mundur
        diff > 0.0 -> maxOf(prevExactMs, freeRunning + diff * 0.12)
        diff < -30.0 -> maxOf(prevExactMs, freeRunning + (diff + 30.0) * 0.05)
        else -> maxOf(prevExactMs, freeRunning)
    }
}

internal fun advanceMonotonicLyricClockMs(
    exoPosMs: Long,
    anchorExoPosMs: Long,
    anchorFrameNanos: Long,
    currentFrameNanos: Long,
    currentDisplayedMs: Long,
    playbackSpeed: Float,
    isExoActivelyPlaying: Boolean
): Pair<Long, Boolean> {
    if (!isExoActivelyPlaying) {
        return exoPosMs to true
    }
    if (exoPosMs < currentDisplayedMs - 160L || exoPosMs > currentDisplayedMs + 240L) {
        return exoPosMs to true
    }
    val elapsedSinceAnchorMs = if (anchorFrameNanos > 0L && currentFrameNanos >= anchorFrameNanos) {
        (((currentFrameNanos - anchorFrameNanos) / 1_000_000.0) * playbackSpeed.coerceIn(0.25f, 3.0f)).toLong()
    } else {
        0L
    }
    val interpolated = (anchorExoPosMs + elapsedSinceAnchorMs).coerceIn(exoPosMs, exoPosMs + 240L)
    val monotonic = maxOf(currentDisplayedMs, interpolated)
    val drift = kotlin.math.abs(exoPosMs - interpolated)
    val shouldResetAnchor = exoPosMs > interpolated + 12L || drift > 220L
    return monotonic to shouldResetAnchor
}

internal enum class InstrumentalGapKind {
    INTRO,
    INTERLUDE,
    OUTRO
}

internal data class LyricPlaybackPhase(
    val activeLineIndex: Int,
    val instrumentalGap: InstrumentalGapKind? = null,
    val gapInsertBeforeLineIndex: Int = -1,
    val gapProgress: Float = 0f,
    val remainingGapMs: Long = 0L
)

private val INSTRUMENTAL_CUE_WORD_REGEX = Regex(
    """^(?:♪+|♫+|🎵+|🎶+|\.{2,}|…+|~+|[-–—\s]+|[\[(]?(?:instrumental|instrumen|music|musik|interlude|solo|break|intro|outro)[\])]?)$""",
    RegexOption.IGNORE_CASE
)

internal fun isInstrumentalCueText(text: String): Boolean {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return true
    return INSTRUMENTAL_CUE_WORD_REGEX.matches(trimmed)
}

internal fun estimateLyricVocalEndMs(
    line: AudioLyricLine,
    nextLineTimestampMs: Long?
): Long {
    val startMs = line.timestampMs ?: 0L
    val capMs = nextLineTimestampMs ?: Long.MAX_VALUE
    val explicitLineEnd = line.explicitEndMs?.takeIf { it > startMs }
    if (line.segments.isNotEmpty()) {
        val lastSeg = line.segments.last()
        val lastEnd = lastSeg.endMs?.takeIf { it > lastSeg.startMs }
        val resolvedLastEnd = when {
            lastEnd != null -> lastEnd
            explicitLineEnd != null -> explicitLineEnd
            // Jika suku kata terakhir ELRC tidak punya tag penutup, beri ruang nada panjang hingga 4.2 detik
            else -> (lastSeg.startMs + 4_200L).coerceAtMost(capMs)
        }
        val combined = if (explicitLineEnd != null) minOf(resolvedLastEnd, explicitLineEnd) else resolvedLastEnd
        return combined.coerceIn(startMs + 200L, capMs.coerceAtLeast(startMs + 200L))
    }
    if (explicitLineEnd != null) {
        return explicitLineEnd.coerceIn(startMs + 300L, capMs.coerceAtLeast(startMs + 300L))
    }
    // Tanpa penanda akhir eksplisit, estimasi vokal + nada panjang konservatif (4.2–7.5 detik) agar tidak salah memicu jeda instrumen
    val charDuration = (line.text.trim().length * 95L).coerceIn(4_200L, 7_500L)
    return (startMs + charDuration).coerceAtMost(capMs)
}

internal fun resolveLyricPlaybackPhase(
    lyricLines: List<AudioLyricLine>,
    posMs: Long,
    durationMs: Long = 0L
): LyricPlaybackPhase {
    if (lyricLines.isEmpty()) return LyricPlaybackPhase(activeLineIndex = -1)
    val firstTimedIdx = lyricLines.indexOfFirst { it.timestampMs != null }
    if (firstTimedIdx < 0) return LyricPlaybackPhase(activeLineIndex = -1)
    val firstTimedTs = lyricLines[firstTimedIdx].timestampMs ?: 0L

    if (posMs < firstTimedTs) {
        return if (firstTimedTs >= 2_500L) {
            LyricPlaybackPhase(
                activeLineIndex = -1,
                instrumentalGap = InstrumentalGapKind.INTRO,
                gapInsertBeforeLineIndex = firstTimedIdx,
                gapProgress = (posMs.toFloat() / firstTimedTs.toFloat()).coerceIn(0f, 1f),
                remainingGapMs = (firstTimedTs - posMs).coerceAtLeast(0L)
            )
        } else {
            LyricPlaybackPhase(activeLineIndex = -1)
        }
    }

    var candidateIdx = -1
    for (i in lyricLines.indices) {
        val ts = lyricLines[i].timestampMs ?: continue
        if (ts <= posMs) {
            candidateIdx = i
        } else {
            break
        }
    }
    if (candidateIdx < 0) return LyricPlaybackPhase(activeLineIndex = -1)

    val candidateLine = lyricLines[candidateIdx]
    val candidateTs = candidateLine.timestampMs ?: 0L
    var nextTimedIdx: Int? = null
    var nextTimedTs: Long? = null
    for (j in (candidateIdx + 1) until lyricLines.size) {
        val ts = lyricLines[j].timestampMs
        if (ts != null) {
            nextTimedIdx = j
            nextTimedTs = ts
            break
        }
    }

    if (isInstrumentalCueText(candidateLine.text)) {
        val gapEnd = nextTimedTs ?: (durationMs.takeIf { it > candidateTs } ?: (candidateTs + 10_000L))
        val span = (gapEnd - candidateTs).coerceAtLeast(1_000L)
        return LyricPlaybackPhase(
            activeLineIndex = -1,
            instrumentalGap = if (nextTimedIdx == null) InstrumentalGapKind.OUTRO else InstrumentalGapKind.INTERLUDE,
            gapInsertBeforeLineIndex = nextTimedIdx ?: lyricLines.size,
            gapProgress = ((posMs - candidateTs).toFloat() / span.toFloat()).coerceIn(0f, 1f),
            remainingGapMs = (gapEnd - posMs).coerceAtLeast(0L)
        )
    }

    val hasExplicitEnd = candidateLine.explicitEndMs != null || candidateLine.segments.lastOrNull()?.endMs != null
    if (nextTimedIdx != null && nextTimedTs != null) {
        val vocalEndMs = estimateLyricVocalEndMs(candidateLine, nextTimedTs)
        val minSilentSpanMs = if (hasExplicitEnd) 2_600L else 4_500L
        val gapStartMs = vocalEndMs + if (hasExplicitEnd) 250L else 400L
        if ((nextTimedTs - vocalEndMs) >= minSilentSpanMs && posMs >= gapStartMs && posMs < nextTimedTs) {
            val span = (nextTimedTs - gapStartMs).coerceAtLeast(1_000L)
            return LyricPlaybackPhase(
                activeLineIndex = -1,
                instrumentalGap = InstrumentalGapKind.INTERLUDE,
                gapInsertBeforeLineIndex = nextTimedIdx,
                gapProgress = ((posMs - gapStartMs).toFloat() / span.toFloat()).coerceIn(0f, 1f),
                remainingGapMs = (nextTimedTs - posMs).coerceAtLeast(0L)
            )
        }
    } else if (durationMs > 0L) {
        val vocalEndMs = estimateLyricVocalEndMs(candidateLine, durationMs)
        val minOutroSpanMs = if (hasExplicitEnd) 3_000L else 4_500L
        val gapStartMs = vocalEndMs + if (hasExplicitEnd) 300L else 400L
        if ((durationMs - vocalEndMs) >= minOutroSpanMs && posMs >= gapStartMs && posMs < durationMs) {
            val span = (durationMs - gapStartMs).coerceAtLeast(1_000L)
            return LyricPlaybackPhase(
                activeLineIndex = -1,
                instrumentalGap = InstrumentalGapKind.OUTRO,
                gapInsertBeforeLineIndex = lyricLines.size,
                gapProgress = ((posMs - gapStartMs).toFloat() / span.toFloat()).coerceIn(0f, 1f),
                remainingGapMs = (durationMs - posMs).coerceAtLeast(0L)
            )
        }
    }

    return LyricPlaybackPhase(activeLineIndex = candidateIdx)
}

@Composable
fun BotPairingDialog(
    state: PairingDialogUiState,
    onTokenChange: (String) -> Unit,
    onValidateAndStartPairing: () -> Unit,
    onDismiss: () -> Unit
) {
    if (!state.isOpen) return
    val glass = LocalLiquidGlassColors.current
    val roleTitle = if (state.isForBackupBot) "Backup Bot" else "Logging Bot"

    Dialog(onDismissRequest = onDismiss) {
        LiquidGlassCard(
            isDialog = true,
            accentGlow = glass.accentCyan,
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = glass.accentCyan)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = tr("Verifikasi & Pairing $roleTitle", "Verify & Pair $roleTitle"),
                    style = MaterialTheme.typography.titleLarge,
                    color = glass.textPrimary
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (state.isForBackupBot) {
                    tr("Backup Bot digunakan khusus untuk menyimpan file cadangan & snapshot katalog di chat privat Anda. Harus berbeda dari Logging Bot.", "The Backup Bot is used only to store backup files & catalog snapshots in your private chat. It must be different from the Logging Bot.")
                } else {
                    tr("Logging Bot digunakan khusus untuk mengirim laporan aktivitas ke grup/chat log Telegram Anda. Harus berbeda dari Backup Bot.", "The Logging Bot is used only to send activity reports to your Telegram log group/chat. It must be different from the Backup Bot.")
                },
                style = MaterialTheme.typography.bodyMedium,
                color = glass.textSecondary
            )

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = state.rawTokenInput,
                onValueChange = onTokenChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_bot_token"),
                label = { Text(tr("Bot Token dari @BotFather", "Bot Token from @BotFather")) },
                placeholder = { Text("123456789:AAH...") },
                leadingIcon = { Icon(Icons.Default.Key, contentDescription = null, tint = glass.accentCyan) },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = glass.accentCyan,
                    unfocusedBorderColor = glass.fieldBorder,
                    focusedContainerColor = glass.fieldSurface,
                    unfocusedContainerColor = glass.fieldSurface,
                    focusedTextColor = glass.textPrimary,
                    unfocusedTextColor = glass.textPrimary,
                    focusedLabelColor = glass.accentCyan,
                    unfocusedLabelColor = glass.textSecondary,
                    cursorColor = glass.accentCyan
                )
            )

            if (state.validatedIdentity != null) {
                Spacer(modifier = Modifier.height(10.dp))
                LiquidStatusPill(
                    text = tr("Bot Terdeteksi: @${state.validatedIdentity.username} (${state.validatedIdentity.firstName})", "Bot Detected: @${state.validatedIdentity.username} (${state.validatedIdentity.firstName})"),
                    color = glass.statusSuccess
                )
            }

            if (state.verificationPin.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                LiquidGlassCard(accentGlow = glass.accentViolet) {
                    Text(
                        text = tr("Kode Pairing Sesi:", "Session Pairing Code:"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = glass.textSecondary
                    )
                    Text(
                        text = state.verificationPin,
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = glass.accentCyan
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = tr("Buka bot @${state.validatedIdentity?.username ?: ""} di Telegram, lalu tekan Start (/start) atau kirim kode di atas. Aplikasi akan menangkap Chat ID yang benar dan mengirim pesan uji.", "Open the bot @${state.validatedIdentity?.username ?: ""} in Telegram, then press Start (/start) or send the code above. The app will capture the correct Chat ID and send a test message."),
                        style = MaterialTheme.typography.bodyMedium,
                        color = glass.textSecondary
                    )
                }
            }

            if (state.statusMessage.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (state.isBusy || state.isListeningForStart) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = glass.accentCyan
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = state.statusMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = glass.textPrimary
                    )
                }
            }

            if (!state.errorMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.WarningAmber, contentDescription = null, tint = glass.statusError)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = state.errorMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = glass.statusError
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LiquidGlassButton(
                    text = com.example.ui.tr("Tutup", "Close"),
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    isPrimary = false
                )
                LiquidGlassButton(
                    text = if (state.validatedIdentity == null) tr("Uji getMe & Pairing", "Test getMe & Pairing") else tr("Cek Pesan Pairing", "Check Pairing Message"),
                    onClick = onValidateAndStartPairing,
                    enabled = !state.isBusy && state.rawTokenInput.isNotBlank(),
                    modifier = Modifier.weight(1f),
                    isPrimary = true,
                    testTag = "btn_verify_bot_submit"
                )
            }
        }
    }
}

@Composable
fun DuplicateConfirmationDialog(
    state: DuplicateConfirmDialogState?,
    onConfirmUploadCopy: () -> Unit,
    onDismiss: () -> Unit
) {
    if (state == null) return
    val glass = LocalLiquidGlassColors.current

    Dialog(onDismissRequest = onDismiss) {
        LiquidGlassCard(isDialog = true, accentGlow = glass.statusWarning) {
            Text(
                text = tr("File Duplikat Terdeteksi (SHA-256 Identik)", "Duplicate File Detected (Identical SHA-256)"),
                style = MaterialTheme.typography.titleLarge,
                color = glass.textPrimary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = tr("Konten file '${state.candidateName}' (${BackupAndRestoreOrchestrator.formatBytes(state.candidateSize)}) memiliki hash SHA-256 yang sama persis dengan file '${state.existingItem.displayName}' yang sudah berhasil dicadangkan.", "The contents of file '${state.candidateName}' (${BackupAndRestoreOrchestrator.formatBytes(state.candidateSize)}) have exactly the same SHA-256 hash as file '${state.existingItem.displayName}', which has already been backed up."),
                style = MaterialTheme.typography.bodyMedium,
                color = glass.textSecondary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "SHA-256: ${state.candidateSha256.take(24)}...",
                style = MaterialTheme.typography.labelMedium,
                color = glass.accentCyan
            )
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LiquidGlassButton(
                    text = tr("Lewati Duplikat", "Skip Duplicate"),
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    isPrimary = false
                )
                LiquidGlassButton(
                    text = tr("Tetap Unggah Salinan", "Upload Copy Anyway"),
                    onClick = onConfirmUploadCopy,
                    modifier = Modifier.weight(1f),
                    isPrimary = true
                )
            }
        }
    }
}

@Composable
fun OldFilesApprovalDialog(
    preview: OldFilesScanPreview?,
    onApprove: () -> Unit,
    onDismiss: () -> Unit
) {
    if (preview == null || preview.candidates.isEmpty()) return
    val glass = LocalLiquidGlassColors.current

    Dialog(onDismissRequest = onDismiss) {
        LiquidGlassCard(isDialog = true, accentGlow = glass.accentCyan) {
            Text(
                text = tr("Persetujuan Pemindaian File Lama", "Old Files Scan Approval"),
                style = MaterialTheme.typography.titleLarge,
                color = glass.textPrimary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = tr("Aplikasi akan mengunggah file mulai dari yang paling lama terlebih dahulu (oldest-first). Berikut ringkasan file lama yang belum ada di katalog backup Anda:", "The app will upload files starting from the oldest first (oldest-first). Here is a summary of the old files not yet in your backup catalog:"),
                style = MaterialTheme.typography.bodyMedium,
                color = glass.textSecondary
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = tr("• Total File Ditemukan: ${preview.candidates.size} file\n• Foto: ${preview.photoCount} | Video: ${preview.videoCount} | Dokumen: ${preview.documentCount}\n• Total Ukuran Asli: ${BackupAndRestoreOrchestrator.formatBytes(preview.totalBytes)}", "• Total Files Found: ${preview.candidates.size} files\n• Photos: ${preview.photoCount} | Videos: ${preview.videoCount} | Documents: ${preview.documentCount}\n• Total Original Size: ${BackupAndRestoreOrchestrator.formatBytes(preview.totalBytes)}"),
                style = MaterialTheme.typography.bodyLarge,
                color = glass.textPrimary
            )
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LiquidGlassButton(
                    text = com.example.ui.tr("Batal", "Cancel"),
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    isPrimary = false
                )
                LiquidGlassButton(
                    text = tr("Setujui & Antrekan", "Approve & Queue"),
                    onClick = onApprove,
                    modifier = Modifier.weight(1f),
                    isPrimary = true
                )
            }
        }
    }
}

@Composable
fun BackupItemDetailDialog(
    item: BackupItemEntity?,
    parts: List<BackupPartEntity>,
    isCloudOnly: Boolean = false,
    onRestore: (BackupItemEntity) -> Unit,
    onBackupNow: (BackupItemEntity) -> Unit = {},
    onDeleteItem: (BackupItemEntity) -> Unit = {},
    onDismiss: () -> Unit
) {
    if (item == null) return
    val glass = LocalLiquidGlassColors.current
    val dateFormat = SimpleDateFormat("dd MMM yyyy HH:mm:ss", Locale.forLanguageTag(tr("id-ID", "en-US")))
    val badgeState = item.collectionBadgeState
    val effectiveCloudOnly = badgeState == CollectionBackupBadgeState.SUDAH_BACKUP &&
        (isCloudOnly || item.sourceUri.startsWith("deleted_local://") || item.sourceUri.isBlank())

    Dialog(onDismissRequest = onDismiss) {
        LiquidGlassCard(
            isDialog = true,
            accentGlow = glass.accentCyan,
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                text = item.displayName,
                style = MaterialTheme.typography.titleLarge,
                color = glass.textPrimary
            )
            Spacer(modifier = Modifier.height(6.dp))
            LiquidStatusPill(
                text = tr("${if (effectiveCloudOnly) "Hanya di Cloud" else if (badgeState == CollectionBackupBadgeState.SUDAH_BACKUP) "Lokal + Cloud" else badgeState.label} • Kategori: ${item.category} • Status: ${item.status}", "${if (effectiveCloudOnly) "Cloud Only" else if (badgeState == CollectionBackupBadgeState.SUDAH_BACKUP) "Local + Cloud" else badgeState.label} • Category: ${item.category} • Status: ${item.status}"),
                color = when (badgeState) {
                    CollectionBackupBadgeState.SUDAH_BACKUP -> if (effectiveCloudOnly) glass.badgeCloudOnly else glass.statusSuccess
                    CollectionBackupBadgeState.PROSES_BACKUP -> glass.statusWarning
                    CollectionBackupBadgeState.BELUM_BACKUP -> glass.badgeInfo
                },
                icon = when (badgeState) {
                    CollectionBackupBadgeState.SUDAH_BACKUP -> if (effectiveCloudOnly) Icons.Default.CloudDone else Icons.Default.CheckCircle
                    CollectionBackupBadgeState.PROSES_BACKUP -> Icons.Default.Schedule
                    CollectionBackupBadgeState.BELUM_BACKUP -> Icons.Default.CloudUpload
                }
            )
            Spacer(modifier = Modifier.height(10.dp))

            val descriptor = com.example.backup.UniversalFileFormatResolver.resolve(
                rawFileName = item.displayName,
                reportedMimeType = item.mimeType
            )
            DetailRow(
                tr("Lokasi & Ketersediaan", "Location & Availability"),
                when {
                    effectiveCloudOnly -> tr("Hanya di Cloud Telegram (File lokal tidak ditemukan)", "Only in Telegram Cloud (Local file not found)")
                    badgeState == CollectionBackupBadgeState.SUDAH_BACKUP -> tr("Tersedia di Perangkat Lokal & Cloud Telegram", "Available on Local Device & Telegram Cloud")
                    badgeState == CollectionBackupBadgeState.PROSES_BACKUP -> tr("Perangkat Lokal (Sedang diunggah ke Telegram)", "Local Device (Uploading to Telegram)")
                    else -> tr("Hanya di Perangkat Lokal (Belum dicadangkan)", "Only on Local Device (Not backed up yet)")
                }
            )
            DetailRow(tr("Format & Ekstensi", "Format & Extension"), "${descriptor.formatFamily.displayLabel} (${if (descriptor.extension.isEmpty()) tr("Tanpa Ekstensi", "No Extension") else ".${descriptor.extension}"})")
            DetailRow(tr("Ukuran Asli (Tanpa Konversi)", "Original Size (No Conversion)"), tr("${BackupAndRestoreOrchestrator.formatBytes(item.sizeBytes)} (${item.sizeBytes} byte)", "${BackupAndRestoreOrchestrator.formatBytes(item.sizeBytes)} (${item.sizeBytes} bytes)"))
            DetailRow("MIME Type", item.mimeType)
            DetailRow(tr("SHA-256 Asli", "Original SHA-256"), item.sha256.ifBlank { tr("Akan dihitung saat proses backup dijalankan", "Will be calculated when the backup process runs") })
            DetailRow(tr("Total Bagian", "Total Parts"), if (badgeState == CollectionBackupBadgeState.BELUM_BACKUP) tr("Belum diunggah ke Telegram", "Not uploaded to Telegram yet") else tr("${parts.size} / ${item.totalParts.coerceAtLeast(parts.size)} bagian", "${parts.size} / ${item.totalParts.coerceAtLeast(parts.size)} parts"))
            if (item.botId != 0L || item.targetChatId != 0L) {
                DetailRow("Bot ID & Chat ID", "Bot ${item.botId} → Chat ${item.targetChatId}")
            }
            if (item.createdAt > 0L) {
                DetailRow(tr("Waktu File di Perangkat", "File Time on Device"), dateFormat.format(Date(item.createdAt)))
            }
            item.backedUpAt?.let {
                DetailRow(tr("Waktu Selesai Backup", "Backup Completion Time"), dateFormat.format(Date(it)))
            }
            item.restoredPath?.let {
                DetailRow(tr("Lokasi Unduhan Terakhir", "Last Download Location"), it)
            }

            if (parts.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = tr("Daftar Bagian (Chunks) di Telegram:", "List of Parts (Chunks) in Telegram:"),
                    style = MaterialTheme.typography.titleMedium,
                    color = glass.textPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                parts.forEach { p ->
                    Text(
                        text = tr("• Bagian #${p.partIndex}: ${BackupAndRestoreOrchestrator.formatBytes(p.partSizeBytes)} | MsgID: ${p.telegramMessageId} | SHA256: ${p.partSha256.take(12)}...", "• Part #${p.partIndex}: ${BackupAndRestoreOrchestrator.formatBytes(p.partSizeBytes)} | MsgID: ${p.telegramMessageId} | SHA256: ${p.partSha256.take(12)}..."),
                        style = MaterialTheme.typography.labelMedium,
                        color = glass.textSecondary,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LiquidGlassButton(
                    text = com.example.ui.tr("Tutup", "Close"),
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    isPrimary = false
                )
                if (badgeState == CollectionBackupBadgeState.SUDAH_BACKUP &&
                    parts.isNotEmpty() &&
                    (item.totalParts <= 0 || parts.size == item.totalParts)
                ) {
                    LiquidGlassButton(
                        text = tr("Unduh & Verifikasi", "Download & Verify"),
                        icon = Icons.Default.CloudDownload,
                        onClick = { onRestore(item) },
                        modifier = Modifier.weight(1f),
                        isPrimary = true,
                        testTag = "btn_modal_restore"
                    )
                } else if (badgeState == CollectionBackupBadgeState.BELUM_BACKUP) {
                    LiquidGlassButton(
                        text = com.example.ui.tr("Backup Sekarang", "Back Up Now"),
                        icon = Icons.Default.CloudUpload,
                        onClick = {
                            onBackupNow(item)
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f),
                        isPrimary = true,
                        testTag = "btn_modal_backup_now"
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            LiquidGlassButton(
                text = tr("Hapus File Ini...", "Delete This File..."),
                icon = Icons.Default.Delete,
                onClick = { onDeleteItem(item) },
                modifier = Modifier.fillMaxWidth(),
                isPrimary = false,
                testTag = "btn_modal_delete"
            )
        }
    }
}

@Composable
fun DeleteCollectionItemDialog(
    item: BackupItemEntity?,
    isCloudOnly: Boolean = false,
    onConfirmDelete: (DeleteCollectionMode) -> Unit,
    onDismiss: () -> Unit
) {
    if (item == null) return
    val glass = LocalLiquidGlassColors.current
    val badgeState = item.collectionBadgeState
    val isBackedUp = badgeState == CollectionBackupBadgeState.SUDAH_BACKUP
    val hasLocalSource = !isCloudOnly && !item.sourceUri.startsWith("deleted_local://") && item.sourceUri.isNotBlank()

    Dialog(onDismissRequest = onDismiss) {
        LiquidGlassCard(
            isDialog = true,
            accentGlow = glass.statusError,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("delete_collection_item_dialog")
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = null,
                    tint = glass.statusError,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = tr("Hapus File?", "Delete File?"),
                    style = MaterialTheme.typography.titleLarge,
                    color = glass.textPrimary
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "${item.displayName}\n${BackupAndRestoreOrchestrator.formatBytes(item.sizeBytes)} • ${badgeState.label}",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = glass.textPrimary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (isBackedUp && hasLocalSource) {
                    tr("Pilih hapus semua salinan atau hapus di HP saja. Android mungkin meminta persetujuan hapus dari sistem.", "Choose to delete all copies or delete on this phone only. Android may ask for system delete approval.")
                } else {
                    tr("File ini akan dihapus permanen.", "This file will be permanently deleted.")
                },
                style = MaterialTheme.typography.bodyMedium,
                color = glass.textSecondary
            )

            Spacer(modifier = Modifier.height(14.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LiquidGlassButton(
                    text = tr("Hapus Permanen (Semua)", "Delete Permanently (All)"),
                    icon = Icons.Default.Delete,
                    onClick = {
                        onConfirmDelete(DeleteCollectionMode.DELETE_FROM_COLLECTION_AND_DEVICE)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    isPrimary = true,
                    testTag = "btn_confirm_delete_everywhere"
                )

                if (isBackedUp && hasLocalSource) {
                    LiquidGlassButton(
                        text = tr("Hapus di HP Saja (Cloud Aman)", "Delete on Phone Only (Cloud Safe)"),
                        icon = Icons.Default.CheckCircle,
                        onClick = {
                            onConfirmDelete(DeleteCollectionMode.DELETE_LOCAL_ONLY_KEEP_COVER)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        isPrimary = false,
                        testTag = "btn_confirm_delete_local_keep_cover"
                    )
                }

                LiquidGlassButton(
                    text = com.example.ui.tr("Batal", "Cancel"),
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    isPrimary = false,
                    testTag = "btn_cancel_delete"
                )
            }
        }
    }
}

@Composable
fun BatchDeleteCollectionItemsDialog(
    items: List<BackupItemEntity>,
    missingLocalItemIds: Set<String> = emptySet(),
    onConfirmDelete: (DeleteCollectionMode) -> Unit,
    onDismiss: () -> Unit
) {
    if (items.isEmpty()) return
    val glass = LocalLiquidGlassColors.current
    val totalSize = remember(items) { items.sumOf { it.sizeBytes } }
    val backedUpCount = remember(items) {
        items.count { it.collectionBadgeState == CollectionBackupBadgeState.SUDAH_BACKUP }
    }
    val localBackedUpCount = remember(items, missingLocalItemIds) {
        items.count {
            it.collectionBadgeState == CollectionBackupBadgeState.SUDAH_BACKUP &&
                it.id !in missingLocalItemIds &&
                !it.sourceUri.startsWith("deleted_local://") &&
                it.sourceUri.isNotBlank()
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        LiquidGlassCard(
            isDialog = true,
            accentGlow = glass.statusError,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("batch_delete_collection_dialog")
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = null,
                    tint = glass.statusError,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = tr("Hapus ${items.size} File?", "Delete ${items.size} Files?"),
                    style = MaterialTheme.typography.titleLarge,
                    color = glass.textPrimary
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = tr("${items.size} file (${BackupAndRestoreOrchestrator.formatBytes(totalSize)}) • Terbackup: $backedUpCount/${items.size}", "${items.size} files (${BackupAndRestoreOrchestrator.formatBytes(totalSize)}) • Backed up: $backedUpCount/${items.size}"),
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = glass.textPrimary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (localBackedUpCount > 0) {
                    tr("Pilih hapus permanen atau hapus di HP saja ($localBackedUpCount file terbackup). Android mungkin meminta persetujuan hapus dari sistem.", "Choose permanent deletion or delete on this phone only ($localBackedUpCount files backed up). Android may ask for system delete approval.")
                } else {
                    tr("Semua ${items.size} file ini akan dihapus permanen.", "All ${items.size} of these files will be permanently deleted.")
                },
                style = MaterialTheme.typography.bodyMedium,
                color = glass.textSecondary
            )

            Spacer(modifier = Modifier.height(14.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LiquidGlassButton(
                    text = tr("Hapus Permanen (${items.size} File)", "Delete Permanently (${items.size} Files)"),
                    icon = Icons.Default.Delete,
                    onClick = {
                        onConfirmDelete(DeleteCollectionMode.DELETE_FROM_COLLECTION_AND_DEVICE)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    isPrimary = true,
                    testTag = "btn_confirm_batch_delete_everywhere"
                )

                if (localBackedUpCount > 0) {
                    LiquidGlassButton(
                        text = tr("Hapus di HP Saja (Cloud Aman)", "Delete on Phone Only (Cloud Safe)"),
                        icon = Icons.Default.CheckCircle,
                        onClick = {
                            onConfirmDelete(DeleteCollectionMode.DELETE_LOCAL_ONLY_KEEP_COVER)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        isPrimary = false,
                        testTag = "btn_confirm_batch_delete_local_keep_cover"
                    )
                }

                LiquidGlassButton(
                    text = com.example.ui.tr("Batal", "Cancel"),
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    isPrimary = false,
                    testTag = "btn_cancel_batch_delete"
                )
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    val glass = LocalLiquidGlassColors.current
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = glass.textSecondary)
        Spacer(modifier = Modifier.height(1.dp))
        Text(text = value, style = MaterialTheme.typography.bodySmall, color = glass.textPrimary)
    }
}
