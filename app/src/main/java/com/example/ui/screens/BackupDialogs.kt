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
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector4D
import androidx.compose.animation.core.TwoWayConverter
import androidx.compose.animation.core.CubicBezierEasing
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
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.layout.wrapContentHeight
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
import androidx.compose.material.icons.filled.DragHandle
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
import androidx.compose.material.icons.filled.QueueMusic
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.text
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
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
import com.example.media.MusicRepeatMode
import com.example.media.MusicSourceMode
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
import com.example.ui.DownloadButtonState
import com.example.ui.isCloudOnlyBadge
import com.example.ui.DuplicateConfirmDialogState
import com.example.ui.InAppMediaPreviewState
import com.example.ui.PairingDialogUiState
import com.example.ui.tr
import com.example.ui.components.LiquidGlassButton
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidStatusPill
import com.example.ui.components.frostedGlassSurface
import com.example.ui.components.liquidPopOnChange
import com.example.ui.components.liquidPressFeedback
import com.example.ui.theme.LiquidElectricCyan
import com.example.ui.theme.LocalLiquidGlassColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull



// Kurva meluncur cepat lalu mendarat lembut (referensi Far,
// rasa Apple Music): dipakai fade perpindahan halaman.
private val PlayerSmoothEase = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

// Konverter eksplisit untuk Animatable<Rect> morfosis sampul:
// Rect.VectorConverter adalah extension yang tidak selalu
// ter-resolve tanpa import khusus (gagal compile beta.6),
// jadi definisikan sendiri.
private val coverRectConverter: TwoWayConverter<Rect, AnimationVector4D> =
    TwoWayConverter(
        convertToVector = { rect ->
            AnimationVector4D(rect.left, rect.top, rect.right, rect.bottom)
        },
        convertFromVector = { vector ->
            Rect(vector.v1, vector.v2, vector.v3, vector.v4)
        }
    )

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

/** Label tombol Unduh Asli dari state bersama; persen hanya saat fase berpersen. */
internal fun downloadButtonLabel(state: DownloadButtonState, idleLabel: String): String = when (state) {
    DownloadButtonState.Idle -> idleLabel
    DownloadButtonState.Queued -> tr("Menyiapkan…", "Preparing…")
    is DownloadButtonState.Downloading ->
        state.pct?.let { tr("Mengunduh $it%", "Downloading $it%") } ?: tr("Mengunduh…", "Downloading…")
    is DownloadButtonState.Assembling ->
        state.pct?.let { tr("Menyusun $it%", "Assembling $it%") } ?: tr("Menyusun…", "Assembling…")
    DownloadButtonState.Verifying -> tr("Verifikasi…", "Verifying…")
    DownloadButtonState.Saving -> tr("Menyimpan…", "Saving…")
    DownloadButtonState.Saved -> tr("Tersimpan ✓", "Saved ✓")
    DownloadButtonState.AlreadyOnDevice -> tr("Di Perangkat ✓", "On Device ✓")
    DownloadButtonState.Failed -> tr("Gagal, Ulangi", "Failed, Retry")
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
    musicRepeatMode: MusicRepeatMode = MusicRepeatMode.QUEUE,
    musicSourceMode: MusicSourceMode = MusicSourceMode.BOTH,
    musicSourceTemporaryLocal: Boolean = false,
    musicShuffleEnabled: Boolean = false,
    musicIsPlaying: Boolean? = null,
    musicIsPreparing: Boolean = false,
    musicDurationMs: Long = 0L,
    musicCoverPalette: CoverThemePalette? = null,
    onMusicPreviousTrack: (() -> Unit)? = null,
    onMusicNextTrack: (() -> Unit)? = null,
    onMusicTogglePlayPause: (() -> Unit)? = null,
    onMusicToggleAutoAdvance: (() -> Unit)? = null,
    onMusicSetRepeatMode: ((MusicRepeatMode) -> Unit)? = null,
    onMusicSetSourceMode: ((MusicSourceMode) -> Unit)? = null,
    onMusicRefreshSourceOnline: (() -> Unit)? = null,
    onMusicToggleShuffle: (() -> Unit)? = null,
    onMusicStopPlayback: (() -> Unit)? = null,
    musicQueue: List<BackupItemEntity> = emptyList(),
    musicCurrentIndex: Int = -1,
    onMusicQueueItem: (BackupItemEntity) -> Unit = {},
    onMusicQueueRemove: (BackupItemEntity) -> com.example.media.RemovedQueueItem? = { null },
    onMusicQueueRestore: (com.example.media.RemovedQueueItem) -> Unit = {},
    onMusicQueueReorder: (List<String>) -> Unit = {},
    onDownloadToDevice: (BackupItemEntity) -> Unit,
    downloadButtonState: DownloadButtonState = DownloadButtonState.Idle,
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
    onShowTranslationChange: (Boolean) -> Unit = {},
    externalHeldOffset: Animatable<Float, *>? = null,
    playerOpen: Boolean = true,
    onPlayerHeightChanged: (Float) -> Unit = {}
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
    val backdropAnimMillis = 400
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
    val glowLeftTarget = if (activeAudioPalette?.isFromCover == true && resolvedAudioUi != null) {
        Color(resolvedAudioUi.accentArgb)
    } else glass.accentCyan
    val glowRightTarget = if (activeAudioPalette?.isFromCover == true) {
        Color(activeAudioPalette.notificationColorArgb)
    } else glass.accentViolet
    val animatedGlowLeft by animateColorAsState(
        targetValue = glowLeftTarget,
        animationSpec = tween(durationMillis = 400),
        label = "cover_glow_left"
    )
    val animatedGlowRight by animateColorAsState(
        targetValue = glowRightTarget,
        animationSpec = tween(durationMillis = 400),
        label = "cover_glow_right"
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
    var closingBySwipe by remember { mutableStateOf(false) }
    LaunchedEffect(playerOpen) { if (playerOpen) closingBySwipe = false }
    val coverSharedModifier: Modifier =
        if (isAudioOverlay && !closingBySwipe && sharedTransitionScope != null && animatedVisibilityScope != null) {
            with(sharedTransitionScope) {
                Modifier.sharedElement(
                    rememberSharedContentState(key = "music-cover-${item.id}"),
                    animatedVisibilityScope = animatedVisibilityScope,
                    boundsTransform = BoundsTransform { _, _ ->
                        spring(dampingRatio = 1.0f, stiffness = 195f)
                    },
                    zIndexInOverlay = 2f
                )
            }
        } else {
            Modifier
        }

    // Geser turun menutup player mengikuti jari (teknik held
    // BitChord): satu Animatable offset, spring kritis 1.0/195
    // menyelesaikan tutup atau pulang, bisa diinterupsi.
    val playerHeldOffset = externalHeldOffset ?: remember(item.id) { Animatable(0f) }
    var playerHeightPx by remember(item.id) { mutableFloatStateOf(1f) }
    val playerDragScope = androidx.compose.runtime.rememberCoroutineScope()
    val latestOnDismiss by rememberUpdatedState(onDismiss)
    val playerDensity = LocalDensity.current
    val closeThresholdPx = with(playerDensity) { 140.dp.toPx() }
    // Satu job drag + satu job settle. Dulu tiap event drag meluncurkan
    // coroutine snapTo sendiri: snap yang antre bisa jalan SETELAH
    // settle mulai, membatalkan animateTo-nya (Animatable: snap
    // membatalkan animasi berjalan) dan offset nyangkut di tengah
    // tanpa dismiss/pulang (video Far 18-22 dtk). Sekarang amount
    // diakumulasi dan dikuras satu job; settle membatalkan drag,
    // drag baru membatalkan settle (interupsi aman, settle ulang
    // saat jari lepas).
    var swipeDragJob by remember { mutableStateOf<Job?>(null) }
    var swipeSettleJob by remember { mutableStateOf<Job?>(null) }
    var pendingSwipeDragPx by remember { mutableFloatStateOf(0f) }
    var swipeDismissSent by remember { mutableStateOf(false) }
    var swipeSettlingClose by remember { mutableStateOf(false) }
    LaunchedEffect(playerOpen) { if (playerOpen) swipeDismissSent = false }
    fun swipeDragBy(amount: Float) {
        if (!isAudioOverlay || swipeDismissSent) return
        swipeSettleJob?.cancel()
        swipeSettleJob = null
        swipeSettlingClose = false
        closingBySwipe = false
        pendingSwipeDragPx += amount
        if (swipeDragJob?.isActive == true) return
        swipeDragJob = playerDragScope.launch {
            while (pendingSwipeDragPx != 0f) {
                val amt = pendingSwipeDragPx
                pendingSwipeDragPx = 0f
                playerHeldOffset.snapTo(
                    (playerHeldOffset.value + amt).coerceAtLeast(0f)
                )
            }
        }
    }
    fun settleSwipe(velocityPxPerSec: Float = 0f) {
        if (!isAudioOverlay || swipeDismissSent) return
        // Amount drag yang belum sempat dikuras ikut dihitung dan
        // diterapkan dulu, agar keputusan tutup/pulang memakai
        // posisi jari terakhir, bukan posisi sebelum antrean snap.
        val effectiveOffset = (playerHeldOffset.value + pendingSwipeDragPx)
            .coerceAtLeast(0f)
        pendingSwipeDragPx = 0f
        swipeDragJob?.cancel()
        swipeDragJob = null
        swipeSettleJob?.cancel()
        val flingClose = velocityPxPerSec > 1_100f &&
            effectiveOffset > with(playerDensity) { 36.dp.toPx() }
        val shouldClose = flingClose ||
            (effectiveOffset > closeThresholdPx && velocityPxPerSec > -900f)
        // Settle kedua (mis. onPreFling lalu onDragEnd) tidak boleh
        // membatalkan tutup yang sudah berjalan jadi pulang.
        if (!shouldClose && swipeSettlingClose &&
            swipeSettleJob?.isActive == true
        ) return
        if (!shouldClose && effectiveOffset <= 0f) return
        swipeSettlingClose = shouldClose
        // Ambang spring dalam px: default 0,01px membuat ekor spring
        // kritis merayap sangat lama sebelum dismiss/pulang terasa
        // selesai. 1,5px tidak terlihat, settle tuntas ~0,45 dtk.
        val settleSpring = spring(
            dampingRatio = 1.0f,
            stiffness = 195f,
            visibilityThreshold = 1.5f
        )
        swipeSettleJob = playerDragScope.launch {
            playerHeldOffset.snapTo(effectiveOffset)
            if (shouldClose) {
                // Satu gerakan kontinu (beta.5): dulu settle spring
                // lambat ke 62% layar BERHENTI dulu, baru dismiss +
                // fade keluar spring lagi — dua tahap itu terasa diam
                // <1 detik dengan ghost cover (tes Far). Sekarang
                // offset meluncur terus sampai bawah layar dengan
                // spring lebih kencang, dismiss dikirim di tengah
                // jalan (~42%) dan luncuran BERLANJUT selama fade
                // keluar pendek, jadi tidak ada jeda tahap. Timeout
                // jaga-jaga: settle tidak boleh nyangkut.
                val fullHeight = playerHeightPx.coerceAtLeast(closeThresholdPx * 2f)
                val dismissAt = maxOf(fullHeight * 0.36f, effectiveOffset)
                val closeSpring = spring(
                    dampingRatio = 1.0f,
                    stiffness = 260f,
                    visibilityThreshold = 1.5f
                )
                val slideJob = launch {
                    playerHeldOffset.animateTo(
                        fullHeight,
                        closeSpring,
                        initialVelocity = velocityPxPerSec.coerceAtLeast(0f)
                    )
                }
                val waitStartMs = android.os.SystemClock.elapsedRealtime()
                while (playerHeldOffset.value < dismissAt &&
                    android.os.SystemClock.elapsedRealtime() - waitStartMs < 500L
                ) {
                    withFrameNanos { }
                }
                closingBySwipe = true
                withFrameNanos { }
                if (!swipeDismissSent) {
                    swipeDismissSent = true
                    latestOnDismiss()
                }
                val finished = kotlinx.coroutines.withTimeoutOrNull(900L) {
                    slideJob.join()
                    true
                }
                if (finished == null) {
                    slideJob.cancel()
                    playerHeldOffset.snapTo(fullHeight)
                }
            } else {
                val finished = kotlinx.coroutines.withTimeoutOrNull(900L) {
                    playerHeldOffset.animateTo(
                        0f,
                        settleSpring,
                        initialVelocity = velocityPxPerSec
                    )
                    true
                }
                if (finished == null) playerHeldOffset.snapTo(0f)
            }
        }
    }
    // Daftar lirik/antrian: sisa drag turun hanya dikonsumsi saat
    // daftar sudah di posisi teratas (onPostScroll), drag naik
    // mengembalikan offset dulu (onPreScroll). Scroll normal utuh.
    val playerNestedScrollConnection = remember(playerHeldOffset) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.Drag) return Offset.Zero
                val held = playerHeldOffset.value
                if (held > 0f && available.y < 0f) {
                    val consumed = minOf(held, -available.y)
                    swipeDragBy(-consumed)
                    return Offset(0f, -consumed)
                }
                return Offset.Zero
            }
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (source != NestedScrollSource.Drag) return Offset.Zero
                if (available.y > 0f) {
                    swipeDragBy(available.y)
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }
            override suspend fun onPreFling(available: Velocity): Velocity {
                if (playerHeldOffset.value > 0f) {
                    settleSwipe(available.y)
                    return available
                }
                return Velocity.Zero
            }
        }
    }
    val swipeDownModifier: Modifier = if (isAudioOverlay) {
        Modifier.pointerInput(Unit) {
            val velocityTracker =
                androidx.compose.ui.input.pointer.util.VelocityTracker()
            detectVerticalDragGestures(
                onDragStart = {
                    velocityTracker.resetTracking()
                    swipeSettleJob?.cancel()
                    swipeSettleJob = null
                },
                onVerticalDrag = { change, dragAmount ->
                    velocityTracker.addPosition(change.uptimeMillis, change.position)
                    if (dragAmount > 0f || playerHeldOffset.value > 0f) {
                        change.consume()
                        swipeDragBy(dragAmount)
                    }
                },
                onDragEnd = {
                    settleSwipe(velocityTracker.calculateVelocity().y)
                },
                onDragCancel = { settleSwipe() }
            )
        }
    } else Modifier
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
                .then(
                    // Exit dimulai: telan semua sentuhan di overlay
                    // yang sedang memudar agar tidak menekan kontrol
                    // tak terlihat (bar progres dll.) maupun halaman
                    // di belakangnya.
                    if (isAudioOverlay && !playerOpen) {
                        Modifier.pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) {
                                    awaitPointerEvent(PointerEventPass.Initial)
                                        .changes.forEach { it.consume() }
                                }
                            }
                        }
                    } else Modifier
                )
                .onSizeChanged {
                    playerHeightPx = it.height.toFloat().coerceAtLeast(1f)
                    onPlayerHeightChanged(playerHeightPx)
                }
                .graphicsLayer {
                    if (isAudioOverlay) {
                        val frac = (playerHeldOffset.value /
                            playerHeightPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
                        translationY = playerHeldOffset.value
                        // Konten ikut memudar+mengecil sedikit saat
                        // digeser tutup, menyatu dengan fade keluar.
                        alpha = (1f - frac * 1.15f).coerceIn(0f, 1f)
                        val s = 1f - frac * 0.02f
                        scaleX = s
                        scaleY = s
                    }
                }
                .background(
                    Brush.verticalGradient(
                        colors = listOf(animatedDialogBackdropTop, animatedDialogBackdropBottom)
                    )
                )
                .then(
                    if (isAudioOverlay) {
                        Modifier.background(
                            Brush.horizontalGradient(
                                0f to animatedGlowLeft.copy(alpha = if (glass.isDark) 0.34f else 0.20f),
                                0.32f to Color.Transparent,
                                0.68f to Color.Transparent,
                                1f to animatedGlowRight.copy(alpha = if (glass.isDark) 0.34f else 0.20f)
                            )
                        )
                    } else Modifier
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
                    modifier = Modifier.fillMaxWidth().then(swipeDownModifier)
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
                                tint = if (isFavorite) Color(0xFFF472B6) else glass.textPrimary,
                                modifier = Modifier.liquidPopOnChange(isFavorite)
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
                                repeatMode = musicRepeatMode,
                                sourceMode = musicSourceMode,
                                sourceTemporaryLocal = musicSourceTemporaryLocal,
                                shuffleEnabled = musicShuffleEnabled,
                                coverPalette = musicCoverPalette,
                                onPreviousTrack = onMusicPreviousTrack,
                                onNextTrack = onMusicNextTrack,
                                onTogglePlayPause = onMusicTogglePlayPause,
                                onToggleAutoAdvance = onMusicToggleAutoAdvance,
                                onSetRepeatMode = onMusicSetRepeatMode,
                                onSetSourceMode = onMusicSetSourceMode,
                                onRefreshSourceOnline = onMusicRefreshSourceOnline,
                                onToggleShuffle = onMusicToggleShuffle,
                                onStopPlayback = onMusicStopPlayback,
                                queue = musicQueue,
                                currentIndex = musicCurrentIndex,
                                onQueueItem = onMusicQueueItem,
                                onQueueRemove = onMusicQueueRemove,
                                onQueueRestore = onMusicQueueRestore,
                                onQueueReorder = onMusicQueueReorder,
                                onSeekRequestToFraction = onSeekRequestToFraction,
                                coverSharedModifier = coverSharedModifier,
                                isPreparing = musicIsPreparing,
                                showLyrics = showLyrics,
                                onShowLyricsChange = onShowLyricsChange,
                                showTranslation = showTranslation,
                                onShowTranslationChange = onShowTranslationChange,
                                playerOpen = playerOpen,
                                nestedScrollConnection = playerNestedScrollConnection,
                                swipeDownModifier = swipeDownModifier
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
                    modifier = Modifier.fillMaxWidth().then(swipeDownModifier)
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
                                    text = downloadButtonLabel(
                                        downloadButtonState,
                                        com.example.ui.tr("Unduh Asli", "Download Original")
                                    ),
                                    icon = Icons.Default.CloudDownload,
                                    onClick = { onDownloadToDevice(item) },
                                    enabled = downloadButtonState.enabled,
                                    isLoading = downloadButtonState.isLoading,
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

@kotlin.OptIn(UnstableApi::class, ExperimentalFoundationApi::class, ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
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
    repeatMode: MusicRepeatMode = MusicRepeatMode.QUEUE,
    sourceMode: MusicSourceMode = MusicSourceMode.BOTH,
    sourceTemporaryLocal: Boolean = false,
    shuffleEnabled: Boolean = false,
    coverPalette: CoverThemePalette? = null,
    onPreviousTrack: (() -> Unit)? = null,
    onNextTrack: (() -> Unit)? = null,
    onTogglePlayPause: (() -> Unit)? = null,
    onToggleAutoAdvance: (() -> Unit)? = null,
    onSetRepeatMode: ((MusicRepeatMode) -> Unit)? = null,
    onSetSourceMode: ((MusicSourceMode) -> Unit)? = null,
    onRefreshSourceOnline: (() -> Unit)? = null,
    onToggleShuffle: (() -> Unit)? = null,
    onStopPlayback: (() -> Unit)? = null,
    queue: List<BackupItemEntity> = emptyList(),
    currentIndex: Int = -1,
    onQueueItem: (BackupItemEntity) -> Unit = {},
    onQueueRemove: (BackupItemEntity) -> com.example.media.RemovedQueueItem? = { null },
    onQueueRestore: (com.example.media.RemovedQueueItem) -> Unit = {},
    onQueueReorder: (List<String>) -> Unit = {},
    onSeekRequestToFraction: (Float) -> Unit = {},
    coverSharedModifier: Modifier = Modifier,
    isPreparing: Boolean = false,
    showLyrics: Boolean = true,
    onShowLyricsChange: (Boolean) -> Unit = {},
    showTranslation: Boolean = false,
    onShowTranslationChange: (Boolean) -> Unit = {},
    playerOpen: Boolean = true,
    nestedScrollConnection: NestedScrollConnection? = null,
    swipeDownModifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val glass = LocalLiquidGlassColors.current
    val mediaUri = state.mediaUri
    val itemId = state.item.id
    val isManagedByBackgroundEngine = sharedPlayer != null
    val latestOnSeekRequest by rememberUpdatedState(onSeekRequestToFraction)
    // Player mulai ditutup (exit AnimatedVisibility masih jalan):
    // overlay tak terlihat tidak boleh lagi menerima seek/sentuhan.
    val latestPlayerOpen by rememberUpdatedState(playerOpen)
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
    val colorAnimMillis = 400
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
            0f to Color.White.copy(alpha = if (glass.isDark) 0.12f else 0.11f),
            (if (glass.isDark) 0.42f else 0.60f) to Color.White.copy(alpha = 0f),
            1f to Color.Black.copy(alpha = if (glass.isDark) 0.08f else 0.01f)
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
        // Selama animasi keluar overlay masih hidup ~0,5 dtk tapi
        // sudah tak terlihat; ketukan di bekas bar progres tidak
        // boleh menggeser lagu (bug tes Far beta.13).
        if (!latestPlayerOpen) return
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
                // Jangan tukar bitmap di tengah terbang sampul:
                // tunggu mendarat bila sampul lama sudah tampil.
                if (coverBitmap != null) delay(500)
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

    var showQueue by remember { mutableStateOf(false) }
    // Thumbnail Antrian baru decode setelah morfosis mendarat;
    // cache-hit tetap instan karena bitmap awal dari cache.
    var queueThumbsEnabled by remember { mutableStateOf(false) }
    LaunchedEffect(showQueue) {
        if (showQueue) { delay(350L); queueThumbsEnabled = true }
        else queueThumbsEnabled = false
    }
    LaunchedEffect(exoPlayer, itemId, isUserSeeking, showQueue) {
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
            delay(if (showQueue) 1000L else if (playingNow || isExoBuffering) 150L else 450L)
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
    // Invalidasi terjemahan di memori: hasil lama dibuang bila lagu,
    // bahasa, sumber/provider/model/temperatur/instruksi berubah, atau
    // cache terjemahan dihapus (generasi naik) — tanpa perlu ganti lagu.
    val initialTranslationSettingsKey = remember(itemId) {
        val settings = ServiceLocator.getInstance(context.applicationContext)
            .preferences.getCachedSnapshot()
        com.example.media.LyricsTranslator.translationSettingsKey(
            source = settings.lyricsTranslationSource,
            provider = settings.lyricsAiProvider,
            model = settings.lyricsAiModel,
            baseUrl = settings.lyricsAiBaseUrl,
            temperature = settings.lyricsAiTemperature,
            customInstruction = settings.lyricsAiCustomInstruction,
            targetLanguage = settings.lyricsTargetLanguage
        )
    }
    val translationSettingsKey by androidx.compose.runtime.produceState(
        initialValue = initialTranslationSettingsKey,
        itemId
    ) {
        ServiceLocator.getInstance(context.applicationContext)
            .preferences.settingsFlow.collect { settings ->
                value = com.example.media.LyricsTranslator.translationSettingsKey(
                    source = settings.lyricsTranslationSource,
                    provider = settings.lyricsAiProvider,
                    model = settings.lyricsAiModel,
                    baseUrl = settings.lyricsAiBaseUrl,
                    temperature = settings.lyricsAiTemperature,
                    customInstruction = settings.lyricsAiCustomInstruction,
                    targetLanguage = settings.lyricsTargetLanguage
                )
            }
    }
    val translationInvalidationGeneration by
        com.example.media.LyricsTranslator.invalidationGeneration
            .collectAsState()
    val translationStateKey = Triple(
        itemId, translationSettingsKey, translationInvalidationGeneration
    )
    var translatedLines by remember(translationStateKey) {
        mutableStateOf<List<String>?>(null)
    }
    var translationSource by remember(translationStateKey) {
        mutableStateOf<com.example.media.LyricsTranslator.Source?>(null)
    }
    var isTranslating by remember(translationStateKey) { mutableStateOf(false) }
    var translationError by remember(translationStateKey) {
        mutableStateOf<String?>(null)
    }
    val translationScope = androidx.compose.runtime.rememberCoroutineScope()
    var translationJob by remember { mutableStateOf<Job?>(null) }
    val latestTranslationItemId by rememberUpdatedState(itemId)
    val latestTranslationLanguage = remember { mutableStateOf("id") }
    val lyricsTargetLanguage by androidx.compose.runtime.produceState(initialValue = "id", itemId) {
        ServiceLocator.getInstance(context.applicationContext)
            .preferences.settingsFlow.collect { value = it.lyricsTargetLanguage }
    }
    // Target language Off menyembunyikan tombol dan terjemahan, apa pun
    // status yang diingat sesi ini.
    val effectiveShowTranslation = showTranslation && lyricsTargetLanguage != "off"
    SideEffect { latestTranslationLanguage.value = lyricsTargetLanguage }
    DisposableEffect(translationStateKey) {
        onDispose { translationJob?.cancel() }
    }
    fun requestTranslation() {
        if (isTranslating || translatedLines != null || translationJob?.isActive == true) return
        val requestItemId = itemId
        val requestLanguage = lyricsTargetLanguage
        val requestLines = lyricLines.map { it.text }
        isTranslating = true
        translationError = null
        translationJob = translationScope.launch {
            val result = com.example.media.LyricsTranslator.translateLinesDetailed(
                context, requestLines, requestLanguage
            )
            // Hasil lagu/bahasa/setelan lama tidak boleh menimpa yang baru.
            if (latestTranslationItemId != requestItemId ||
                latestTranslationLanguage.value != requestLanguage
            ) return@launch
            isTranslating = false
            if (result != null) {
                translatedLines = result.lines
                translationSource = result.source
            } else {
                translationError = tr("Gagal menerjemahkan. Cek koneksi internet.", "Failed to translate. Check your internet connection.")
                onShowTranslationChange(false)
            }
        }
    }
    // Terjemahan yang diingat nyala langsung dimuat saat player dibuka
    // lagi / lagu berganti / setelan berubah / cache dihapus; cache
    // membuatnya instan.
    LaunchedEffect(effectiveShowTranslation, hasLyrics, translationStateKey) {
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
    // Halaman lirik selalu bisa dibuka, termasuk lagu tanpa lirik:
    // pengguna awam tidak mengira tombol rusak/app error. Tanpa
    // lirik tampil empty-state; saat menyiapkan tampil statusnya.
    // Preferensi sesi "lirik nyala" tidak memaksa lagu tanpa lirik
    // membuka empty-state; halaman itu tampil bila tombol Lirik
    // memang diketuk pada overlay ini.
    var lyricsExplicitlyOpened by remember { mutableStateOf(false) }
    val showLyricsLayout = showLyrics && (hasLyrics || isPreparing || lyricsExplicitlyOpened)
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

    var showRepeatSheet by remember { mutableStateOf(false) }
    var showSourceSheet by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { onRefreshSourceOnline?.invoke() }
    val lyricsMode = showLyricsLayout && !showQueue
    // Gate mount panel lirik (audit): placeholder seukuran dulu,
    // panel mount setelah progres >0.85 lalu di-latch sampai mode
    // lirik dimatikan, agar tidak unmount di tengah animasi keluar.
    val lyricsMountProgress = remember { Animatable(0f) }
    var lyricsPanelLatched by remember { mutableStateOf(false) }
    LaunchedEffect(lyricsMode) {
        if (lyricsMode) {
            if (!lyricsPanelLatched) {
                lyricsMountProgress.snapTo(0f)
                launch {
                    snapshotFlow { lyricsMountProgress.value }
                        .first { it > 0.85f }
                    lyricsPanelLatched = true
                }
                lyricsMountProgress.animateTo(
                    1f,
                    spring(dampingRatio = 1.0f, stiffness = 195f)
                )
            }
        }
        // Latch bertahan seumur overlay: bolak-balik Lirik/Antrian
        // dan ganti lagu tidak membayar placeholder lagi.
    }
    // Auto-hide kontrol hanya di mode lirik saat benar-benar
    // memutar: fade+geser graphicsLayer saja, layout tidak berubah
    // sehingga lirik tidak lompat. Header+terjemahan tetap tampil.
    var controlsVisible by remember { mutableStateOf(true) }
    var controlsInteractionVersion by remember { mutableIntStateOf(0) }
    var lyricsScrolling by remember { mutableStateOf(false) }
    val touchExplorationEnabled = remember(context) {
        val am = context.getSystemService(android.content.Context.ACCESSIBILITY_SERVICE)
            as? android.view.accessibility.AccessibilityManager
        am?.isTouchExplorationEnabled == true
    }
    val canAutoHideControls = lyricsMode && hasLyrics && effectiveIsPlaying && !showBuffering &&
        !isUserSeeking && !hasPlayerError && !isPreparing && !lyricsScrolling &&
        !touchExplorationEnabled
    LaunchedEffect(playerOpen) {
        if (playerOpen) {
            showQueue = false
            lyricsPanelLatched = false
            lyricsExplicitlyOpened = false
            controlsVisible = true
        }
    }
    LaunchedEffect(lyricsMode, canAutoHideControls, controlsInteractionVersion) {
        if (!lyricsMode) {
            controlsVisible = true
        } else if (canAutoHideControls) {
            delay(4_000L)
            controlsVisible = false
        } else if (!lyricsScrolling) {
            // Pause/buffer/seek/error: kontrol selalu tampil.
            // Scroll lirik tidak memunculkan kontrol tersembunyi.
            controlsVisible = true
        }
    }
    val controlsAlpha = remember { Animatable(1f) }
    LaunchedEffect(controlsVisible) {
        controlsAlpha.animateTo(
            if (controlsVisible) 1f else 0f,
            tween(durationMillis = 250)
        )
    }
    var controlsHeightDp by remember { mutableStateOf(260.dp) }
    // Ruang bawah area konten dikunci ke tinggi kontrol terbesar
    // yang pernah terukur: pindah Sampul/Lirik/Antrian dan preview
    // lirik muncul/hilang tidak mengubah ukuran area konten
    // (dulu padding dianimasikan 280ms = relayout LazyColumn dan
    // sampul tiap frame, terasa kendat-kendut di Vivo).
    var controlsReserveDp by remember { mutableStateOf(260.dp) }
    val playerViewDensity = LocalDensity.current
    // SATU jam eksak untuk preview sampul DAN halaman lirik.
    // Dulu baris preview dipilih dari ticker posisi 150ms sedangkan
    // sapuannya membaca jam eksak per frame: baris bisa telat ganti
    // sampai ~150ms+ setelah sapuan selesai, atau sapuan jalan di
    // baris yang belum berganti (laporan Far: kadang cepat, kadang
    // ketinggalan). Sekarang indeks baris diturunkan dari jam eksak
    // yang sama persis dengan yang dibaca sapuan, jadi ganti baris
    // dan sapuan selalu sejalan; ticker 150ms hanya untuk seekbar.
    val lyricExactPosMs = remember(itemId) {
        mutableDoubleStateOf(currentPosMs.toDouble())
    }
    val lyricClockMs = remember(itemId) { mutableLongStateOf(currentPosMs) }
    val currentLyric by remember(lyricLines, hasSyncedLyrics, durationMs, lyricClockMs) {
        derivedStateOf {
            if (!hasSyncedLyrics) null else {
                val phase = resolveLyricPlaybackPhase(
                    lyricLines, lyricClockMs.longValue, durationMs
                )
                val idx = phase.activeLineIndex
                val line = lyricLines.getOrNull(idx)
                if (line == null || line.text.isBlank() ||
                    isInstrumentalCueText(line.text)
                ) {
                    null
                } else idx to line
            }
        }
    }
    // Jam jalan di sampul + lirik (antrian tidak perlu), mulai
    // selalu snap ke posisi ExoPlayer/target seek agar balik dari
    // antrian atau habis seek tidak membawa sisa jam lama.
    val lyricClockActive = hasSyncedLyrics && !showQueue
    DisposableEffect(exoPlayer, itemId, lyricClockActive) {
        if (!lyricClockActive) {
            onDispose { }
        } else {
            val syncListener = object : Player.Listener {
                override fun onPositionDiscontinuity(
                    oldPosition: Player.PositionInfo,
                    newPosition: Player.PositionInfo,
                    reason: Int
                ) {
                    val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                    lyricExactPosMs.doubleValue = pos.toDouble()
                    lyricClockMs.longValue = pos
                }
                override fun onIsPlayingChanged(playing: Boolean) {
                    val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                    if (pos > 0L || playing) {
                        lyricExactPosMs.doubleValue = pos.toDouble()
                        lyricClockMs.longValue = pos
                    }
                }
            }
            exoPlayer.addListener(syncListener)
            onDispose { exoPlayer.removeListener(syncListener) }
        }
    }
    LaunchedEffect(
        itemId, lyricClockActive, effectiveIsPlaying,
        isUserSeeking, seekSyncVersion,
        // Selagi seekbar digeser, jam mengikuti jari seketika.
        if (isUserSeeking) seekSliderMs else 0f
    ) {
        if (!lyricClockActive) return@LaunchedEffect
        val seekLanding = lastSeekTargetMs >= 0L &&
            android.os.SystemClock.elapsedRealtime() - lastSeekAtMs < 700L
        val startMs = when {
            isUserSeeking -> seekSliderMs.toLong().coerceAtLeast(0L)
            seekLanding -> lastSeekTargetMs
            else -> exoPlayer.currentPosition.coerceAtLeast(0L)
        }
        lyricExactPosMs.doubleValue = startMs.toDouble()
        lyricClockMs.longValue = startMs
        if (isUserSeeking || !effectiveIsPlaying) return@LaunchedEffect
        var lastFrameNanos = 0L
        while (isActive) {
            withFrameNanos { frameNanos ->
                val exoPos = exoPlayer.currentPosition.coerceAtLeast(0L)
                val delta = if (lastFrameNanos > 0L && frameNanos > lastFrameNanos) {
                    frameNanos - lastFrameNanos
                } else 0L
                lastFrameNanos = frameNanos
                val nextExact = advanceSmoothLyricExactClockMs(
                    exoPosMs = exoPos,
                    prevExactMs = lyricExactPosMs.doubleValue,
                    frameDeltaNanos = delta,
                    playbackSpeed = exoPlayer.playbackParameters.speed
                        .coerceIn(0.25f, 3.0f),
                    isExoActivelyPlaying = exoPlayer.isPlaying
                )
                lyricExactPosMs.doubleValue = nextExact
                val roundedMs = nextExact.toLong()
                if (roundedMs != lyricClockMs.longValue) {
                    lyricClockMs.longValue = roundedMs
                }
            }
        }
    }
    val animatedGlowRight by animateColorAsState(
        targetValue = if (activePalette.isFromCover) {
            Color(activePalette.notificationColorArgb)
        } else glass.accentViolet,
        animationSpec = tween(durationMillis = 400),
        label = "player_glow_right"
    )
    // Rim + glow sisi sampul mengikuti palet lagu (kiri aksen,
    // kanan warna kedua sampul); tanpa sampul jatuh ke warna tema.
    // animateColorAsState mulai di target pada komposisi pertama
    // (instan saat buka), bertransisi halus saat lagu berganti.
    val rimBrush = remember(animatedAccent, animatedGlowRight) {
        Brush.horizontalGradient(listOf(animatedAccent, animatedGlowRight))
    }

    // Transisi Sampul/Lirik/Antrian (beta.15): morfosis sampul
    // satu elemen yang selalu hidup seperti beta.6 (gerakan
    // mulus di perangkat Far), tetapi target rect dihitung
    // deterministik dari ukuran area halaman, bukan diukur dari
    // placeholder. Beta.7/8 gagal karena gerbang alpha dan dua
    // pemilik animasi yang saling membatalkan; di sini SATU
    // LaunchedEffect(playerPageKey) di dalam BoxWithConstraints
    // menjalankan morfosis + fade halaman, tanpa gerbang alpha:
    // fade selalu berakhir di 1 (fallback 450ms, beta.16).
    // Placeholder sampul besar/header kosong; sampul asli
    // digambar lapisan morfosis di atas isi halaman. Shared-
    // element mini<->player tetap pada lapisan morfosis itu.
    val playerPageKey = when {
        showQueue -> 2
        lyricsMode -> 1
        else -> 0
    }
    val pageEnter = remember { Animatable(1f) }
    var lastPlayerPageKey by remember { mutableIntStateOf(playerPageKey) }
    val coverRectAnim = remember { Animatable(Rect.Zero, coverRectConverter) }
    var coverRectPlaced by remember { mutableStateOf(false) }
    // Tujuan morfosis terakhir yang dijalankan effect; dipakai
    // membedakan koreksi ukuran area saat diam (sampul mengikuti
    // rect target) dari perpindahan halaman yang effect-nya
    // belum jalan (sampul tetap di rect saat ini, tidak loncat).
    val lastCoverTarget = remember { object { var pageKey: Int? = null } }

    val queueListState = rememberLazyListState()
    var queueWasOpen by remember { mutableStateOf(false) }
    // Beta.7: state seret diangkat ke sini agar lagu berganti
    // tidak menggerakkan daftar melawan jari yang sedang menyeret.
    var draggingId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(showQueue, itemId) {
        if (showQueue && currentIndex in queue.indices && draggingId == null) {
            if (!queueWasOpen) {
                // Buka Antrian: langsung di lagu yang diputar,
                // bukan nyangkut di atas.
                queueListState.scrollToItem(currentIndex)
            } else {
                // Lagu berganti saat Antrian terbuka: ikuti halus.
                runCatching { queueListState.animateScrollToItem(currentIndex) }
            }
        }
        queueWasOpen = showQueue
    }

    // BoxWithConstraints luar: ukuran acuan morfosis yang TIDAK
    // berubah antar halaman. Dulu tinggi area dihitung dari
    // BoxWithConstraints dalam yang padding bawahnya berubah
    // per halaman; pada frame pertama balik ke Sampul nilai
    // basi halaman Lirik tertangkap effect, target sampul
    // jadi raksasa lalu menyusut mendadak di akhir (beta.15).
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .testTag("in_app_music_player")
    ) {
      val playerOuterWidth = maxWidth
      val playerOuterHeight = maxHeight
      Column(
        modifier = Modifier
            .fillMaxSize()
            // Sampul: ruang bawah dikunci setinggi kontrol agar
            // sampul+judul tidak tertutup kontrol. Lirik/Antrian:
            // panel mengisi penuh sampai bawah dan kontrol melayang
            // di atasnya (isi panel diberi padding bawah setinggi
            // kontrol), jadi saat kontrol auto-hide tidak ada
            // lubang kosong dan panel tidak lompat.
            .padding(
                bottom = if (lyricsMode || showQueue) {
                    8.dp
                } else {
                    controlsReserveDp + 8.dp
                }
            )
      ) {
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val playerMaxWidth = maxWidth
            // Rect target deterministik: header Lirik/Antrian
            // selalu di (6dp, 0) ukuran 62dp; sampul besar
            // persegi di tengah horizontal dengan tepi atas
            // tetap dari rumus yang sama dipakai layout Sampul
            // di bawah, jadi placeholder dan sampul morfosis
            // selalu berimpit tanpa pengukuran layout.
            // Tinggi area Sampul dari constraint LUAR yang stabil
            // di semua halaman, selalu dikurangi ruang kontrol +
            // 8dp: persis tinggi area dalam saat di Sampul, dan
            // tidak pernah menangkap nilai basi frame pertama
            // perpindahan halaman (penyebab sampul raksasa
            // beta.15). Placeholder Sampul memakai bigCoverTopDp
            // dan coverSideDp yang sama, jadi tetap berimpit.
            val sampulAreaHeightDp =
                (playerOuterHeight - controlsReserveDp - 8.dp)
                    .coerceAtLeast(0.dp)
            // Cadangan teks di bawah sampul dihitung dari isi
            // sebenarnya (judul 1-2 baris, artis, chip yang bisa
            // membungkus, slot status tetap): rumus lama tetap
            // 150dp membuat teks buffering biru kepotong panel
            // kontrol saat judul panjang 2 baris (tes Far).
            val coverLayout = playerCoverLayout(
                areaHeightDp = sampulAreaHeightDp.value,
                outerWidthDp = playerOuterWidth.value,
                titleLength = displayTitle.length,
                chipTextLengths = listOf(
                    descriptor.badgeText.length + 12,
                    when {
                        sourceTemporaryLocal -> 24
                        sourceMode == MusicSourceMode.LOCAL -> 13
                        sourceMode == MusicSourceMode.CLOUD -> 13
                        else -> 16
                    }
                )
            )
            val coverSideDp = coverLayout.coverSideDp.dp
            val bigCoverTopDp = coverLayout.topDp.dp
            val coverTargetRect = with(playerViewDensity) {
                if (playerPageKey == 0) {
                    val left = ((playerMaxWidth - coverSideDp) / 2).toPx()
                    val top = bigCoverTopDp.toPx()
                    val side = coverSideDp.toPx()
                    Rect(left, top, left + side, top + side)
                } else {
                    Rect(6.dp.toPx(), 0f, 68.dp.toPx(), 62.dp.toPx())
                }
            }
            // Target terbaru untuk jaring pengaman retarget:
            // bila target terkoreksi (mis. tinggi kontrol baru
            // terukur) berbeda >2dp saat halaman sama, morfosis
            // menyesuaikan di tengah jalan, bukan snap di akhir.
            val latestCoverTarget by rememberUpdatedState(coverTargetRect)
            // Satu-satunya pemilik animasi halaman: morfosis
            // sampul + fade isi berjalan paralel dari effect
            // ber-kunci kunci halaman saja. Pengukuran layout
            // tidak memiliki/membatalkan animasi; watcher
            // retarget hidup di dalam effect yang sama dan
            // hanya bereaksi pada koreksi target. Toggle cepat:
            // effect lama dibatalkan, effect halaman terakhir
            // menganimasikan dari rect saat ini. Tanpa gerbang
            // alpha: fade selalu selesai di 1 (fallback 450ms).
            LaunchedEffect(playerPageKey) {
                val initialTarget = coverTargetRect
                val retargetThresholdPx = with(playerViewDensity) { 2.dp.toPx() }
                coroutineScope {
                    launch {
                        lastCoverTarget.pageKey = playerPageKey
                        coroutineScope {
                            launch {
                                snapshotFlow { latestCoverTarget }.collect { corrected ->
                                    val currentTarget = coverRectAnim.targetValue
                                    val correctedDiffers =
                                        kotlin.math.abs(corrected.left - currentTarget.left) > retargetThresholdPx ||
                                            kotlin.math.abs(corrected.top - currentTarget.top) > retargetThresholdPx ||
                                            kotlin.math.abs(corrected.right - currentTarget.right) > retargetThresholdPx ||
                                            kotlin.math.abs(corrected.bottom - currentTarget.bottom) > retargetThresholdPx
                                    // Emisi awal yang sama dengan
                                    // target awal bukan koreksi;
                                    // animateTo utama yang jalan.
                                    // Child launch sendiri: retarget
                                    // membatalkan animateTo utama
                                    // lewat mutator Animatable, dan
                                    // pembatalan itu hanya mengenai
                                    // child-nya, bukan watcher/scope.
                                    if (correctedDiffers && corrected != initialTarget) {
                                        launch {
                                            coverRectAnim.animateTo(
                                                corrected,
                                                spring(dampingRatio = 1.0f, stiffness = 195f)
                                            )
                                        }
                                    }
                                }
                            }
                            // Child launch sendiri dengan alasan
                            // yang sama: dibatalkan retarget tidak
                            // membatalkan effect halaman.
                            launch {
                                if (!coverRectPlaced) {
                                    coverRectPlaced = true
                                    coverRectAnim.snapTo(initialTarget)
                                } else if (initialTarget != coverRectAnim.targetValue) {
                                    coverRectAnim.animateTo(
                                        initialTarget,
                                        spring(dampingRatio = 1.0f, stiffness = 195f)
                                    )
                                }
                            }
                        }
                    }
                    launch {
                        if (playerPageKey != lastPlayerPageKey) {
                            val previousPageKey = lastPlayerPageKey
                            lastPlayerPageKey = playerPageKey
                            pageEnter.snapTo(0f)
                            // Isi/judul baru masuk setelah sampul
                            // hampir mendarat (morfosis ~70-85%),
                            // jadi judul tidak tertutup/dobel
                            // lama. Lirik<->Antrian sampul tidak
                            // bergerak: fade langsung tanpa jeda.
                            val morphMoves = (previousPageKey == 0) != (playerPageKey == 0)
                            withTimeoutOrNull(450L) {
                                if (morphMoves) delay(160L)
                                pageEnter.animateTo(
                                    1f,
                                    tween(durationMillis = 200, easing = PlayerSmoothEase)
                                )
                            }
                            // Fallback eksplisit: alpha tidak
                            // pernah nyangkut di bawah 1.
                            if (pageEnter.value != 1f) {
                                pageEnter.snapTo(1f)
                            }
                        }
                    }
                }
            }
            // Isi halaman saja yang memudar; lapisan sampul
            // morfosis di bawah tidak ikut alpha ini.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        // Alpha saja: scale/translation pada
                        // daftar besar mahal di Vivo Far. Mulai
                        // 0.35 (tidak pernah 0, tanpa gerbang)
                        // agar judul/isi tidak menonjol di bawah
                        // sampul yang masih meluncur, lalu penuh
                        // saat sampul mendarat.
                        alpha = 0.35f + 0.65f * pageEnter.value
                    }
            ) {
            when {
                showQueue -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp).then(swipeDownModifier),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Placeholder kosong header Antrian:
                            // sampul asli meluncur ke kotak ini
                            // (lapisan morfosis), bukan ghost ke
                            // mini tersembunyi.
                            Box(modifier = Modifier.size(62.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tr("Antrian", "Queue") +
                                        (queuePositionLabel?.let { " • $it" } ?: ""),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = glass.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = displayTitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = glass.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (onStopPlayback != null) {
                                IconButton(
                                    onClick = onStopPlayback,
                                    modifier = Modifier.testTag("btn_music_stop_playback")
                                ) {
                                    Icon(
                                        Icons.Default.Stop,
                                        contentDescription = tr("Hentikan pemutar musik", "Stop music player"),
                                        tint = glass.statusError
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        // Urutan tampil lokal selama seret: commit ke
                        // engine hanya saat pegangan dilepas, daftar
                        // 392 lagu tidak recompose penuh tiap gerakan.
                        val queueIdsKey = remember(queue) { queue.map { it.id } }
                        // Beta.7: bila urutan hasil commit sama dengan
                        // urutan lokal seretan, pakai instance yang
                        // sama — daftar tidak dibuat ulang dan baris
                        // tidak melompat saat jari dilepas.
                        val displayOrderHolder = remember {
                            object {
                                var list: androidx.compose.runtime.snapshots.SnapshotStateList<BackupItemEntity>? = null
                            }
                        }
                        val displayOrder = remember(queueIdsKey) {
                            val existing = displayOrderHolder.list
                            if (existing != null &&
                                existing.map { it.id } == queueIdsKey
                            ) {
                                existing
                            } else {
                                mutableStateListOf<BackupItemEntity>()
                                    .apply { addAll(queue) }
                                    .also { displayOrderHolder.list = it }
                            }
                        }
                        var dragOffsetY by remember { mutableFloatStateOf(0f) }
                        var undoRemoved by remember {
                            mutableStateOf<com.example.media.RemovedQueueItem?>(null)
                        }
                        LaunchedEffect(undoRemoved) {
                            if (undoRemoved != null) {
                                delay(5_000L)
                                undoRemoved = null
                            }
                        }
                        var queueRowPx by remember { mutableFloatStateOf(with(playerViewDensity) { 72.dp.toPx() }) }
                        // Satu pemilik seretan (beta.5): swap lokal
                        // dipakai gestur jari DAN auto-scroll tepi,
                        // agar urutan/offset tidak pernah punya dua
                        // penulis. Offset hanya dibaca di
                        // graphicsLayer baris yang diseret (deferred),
                        // jadi gerakan jari tidak recompose daftar.
                        fun settleQueueSwaps() {
                            val id = draggingId ?: return
                            val idx = displayOrder.indexOfFirst { it.id == id }
                            if (idx < 0) return
                            // Beta.6: jangan swap keluar area terlihat.
                            // Seret ke atas cepat membuat baris keluar
                            // viewport, komposisinya dibuang, gestur
                            // batal dan lagu hilang dari layar. Swap
                            // dijepit ke rentang terlihat; auto-scroll
                            // tepi membuka rentang, sisa offset lalu
                            // diteruskan jadi swap berikutnya.
                            val visible = queueListState.layoutInfo.visibleItemsInfo
                            // Beta.7: sisakan satu baris penyangga di
                            // dalam viewport. Baris yang diseret tidak
                            // pernah menyentuh tepi komposisi, jadi
                            // gesturnya tidak batal dan lagu tidak
                            // hilang saat diseret ke atas (bug Far:
                            // lagu hilang + antrian macet).
                            val minIdx = ((visible.minOfOrNull { it.index } ?: 0) + 1)
                                .coerceAtMost(idx)
                            val maxIdx = ((visible.maxOfOrNull { it.index }
                                ?: displayOrder.lastIndex) - 1)
                                .coerceAtLeast(idx)
                            val (target, rest) = queueDragSwap(
                                dragOffsetY, queueRowPx, idx,
                                displayOrder.lastIndex, minIdx, maxIdx
                            )
                            if (target != idx) {
                                val moved = displayOrder.removeAt(idx)
                                displayOrder.add(target, moved)
                            }
                            dragOffsetY = rest
                        }
                        // Auto-scroll tepi: jari diam di dekat tepi
                        // atas/bawah tetap menggulir daftar dan
                        // baris terus mengikuti jari (offset
                        // dikompensasi sebesar scroll yang terjadi).
                        LaunchedEffect(draggingId) {
                            val id = draggingId ?: return@LaunchedEffect
                            val edgePx = with(playerViewDensity) { 72.dp.toPx() }
                            val maxSpeedPx = with(playerViewDensity) { 12.dp.toPx() }
                            var missingFrames = 0
                            while (draggingId == id) {
                                withFrameNanos { }
                                val info = queueListState.layoutInfo
                                val viewport = info.viewportEndOffset -
                                    info.viewportStartOffset
                                if (viewport <= 0) continue
                                val itemInfo = info.visibleItemsInfo
                                    .firstOrNull { it.key == id }
                                if (itemInfo == null) {
                                    // Penjaga anti-macet: baris seretan
                                    // hilang dari komposisi (gestur
                                    // batal tanpa onDragCancel) tidak
                                    // boleh meninggalkan draggingId
                                    // menggantung — itu yang membuat
                                    // antrian tidak bisa disentuh.
                                    missingFrames++
                                    if (missingFrames > 30) {
                                        onQueueReorder(displayOrder.map { it.id })
                                        draggingId = null
                                        dragOffsetY = 0f
                                        break
                                    }
                                    continue
                                }
                                missingFrames = 0
                                val centerY = itemInfo.offset + dragOffsetY +
                                    itemInfo.size / 2f
                                val speed = when {
                                    centerY < edgePx ->
                                        -maxSpeedPx * (1f - centerY / edgePx)
                                            .coerceIn(0f, 1f)
                                    centerY > viewport - edgePx ->
                                        maxSpeedPx * (1f - (viewport - centerY) / edgePx)
                                            .coerceIn(0f, 1f)
                                    else -> 0f
                                }
                                if (speed != 0f) {
                                    val scrolled = queueListState.scrollBy(speed)
                                    if (scrolled != 0f) {
                                        dragOffsetY += scrolled
                                        settleQueueSwaps()
                                    }
                                }
                            }
                        }
                        val localCurrentIndex = displayOrder
                            .indexOfFirst { it.id == itemId }
                        LazyColumn(
                            state = queueListState,
                            userScrollEnabled = draggingId == null,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .then(nestedScrollConnection?.let { Modifier.nestedScroll(it) } ?: Modifier)
                                .clip(RoundedCornerShape(24.dp))
                                .background(panelBrush)
                                .border(1.dp, panelBorderColor, RoundedCornerShape(24.dp))
                                .padding(8.dp)
                                .testTag("music_queue_panel"),
                            contentPadding = PaddingValues(
                                top = 8.dp,
                                bottom = controlsHeightDp + 16.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            itemsIndexed(displayOrder, key = { _, q -> q.id }) { index, qItem ->
                                val isCurrent = qItem.id == itemId
                                // Beta.7: perbatasan sudah-diputar dari
                                // urutan lokal seretan, bukan indeks
                                // engine lama — tidak ada pembalikan
                                // massal saat jari dilepas.
                                val isPlayed = localCurrentIndex >= 0 &&
                                    index < localCurrentIndex
                                val isDragging = draggingId == qItem.id
                                val rowBg = if (isCurrent) {
                                    animatedAccent.copy(alpha = 0.18f)
                                        .compositeOver(glass.glassSurfaceElevated.copy(alpha = 1f))
                                } else glass.glassSurfaceElevated.copy(alpha = 1f)
                                var rowWidthPx by remember(qItem.id) {
                                    mutableFloatStateOf(0f)
                                }
                                val haptic = LocalHapticFeedback.current
                                val dismissRef = remember(qItem.id) {
                                    object {
                                        var state: androidx.compose.material3.SwipeToDismissBoxState? = null
                                    }
                                }
                                val dismissState = rememberSwipeToDismissBoxState(
                                    // Beta.6: hapus hanya geser kiri yang
                                    // disengaja jauh (>55% lebar), goyangan
                                    // horizontal saat seret vertikal tidak
                                    // pernah cukup untuk menghilangkan lagu.
                                    positionalThreshold = { total -> total * 0.55f },
                                    confirmValueChange = { value ->
                                        // Beta.7: jentikan pendek tapi
                                        // cepat tidak menghapus — jarak
                                        // nyata saat lepas harus cukup.
                                        val swipeDistance = kotlin.math.abs(
                                            runCatching {
                                                dismissRef.state?.requireOffset() ?: 0f
                                            }.getOrDefault(0f)
                                        )
                                        if (value == SwipeToDismissBoxValue.EndToStart &&
                                            !isCurrent &&
                                            (rowWidthPx <= 0f ||
                                                swipeDistance >= rowWidthPx * 0.4f)
                                        ) {
                                            val removed = onQueueRemove(qItem)
                                            if (removed != null) undoRemoved = removed
                                            removed != null
                                        } else false
                                    }
                                )
                                SideEffect { dismissRef.state = dismissState }
                                // Haptic sekali saat melewati ambang
                                // hapus, agar penghapusan tidak terasa
                                // tiba-tiba. snapshotFlow: tidak
                                // recompose baris tiap frame geser.
                                LaunchedEffect(dismissState, rowWidthPx) {
                                    var fired = false
                                    snapshotFlow {
                                        runCatching { dismissState.requireOffset() }
                                            .getOrDefault(0f)
                                    }.collect { offset ->
                                        val past = rowWidthPx > 0f &&
                                            kotlin.math.abs(offset) >= rowWidthPx * 0.55f
                                        if (past && !fired) {
                                            fired = true
                                            haptic.performHapticFeedback(
                                                HapticFeedbackType.LongPress
                                            )
                                        } else if (!past) {
                                            fired = false
                                        }
                                    }
                                }
                                SwipeToDismissBox(
                                    modifier = Modifier
                                        .zIndex(if (isDragging) 1f else 0f)
                                        .animateItem(
                                            fadeInSpec = null,
                                            fadeOutSpec = null,
                                            placementSpec = if (isDragging) null else spring(
                                                dampingRatio = 1.0f,
                                                stiffness = 700f
                                            )
                                        ),
                                    state = dismissState,
                                    enableDismissFromStartToEnd = false,
                                    enableDismissFromEndToStart = !isCurrent && draggingId == null,
                                    backgroundContent = {
                                        // Offset dibaca hanya di latar
                                        // (deferred): frame geser tidak
                                        // me-recompose isi baris.
                                        val swipeOffsetPx = runCatching {
                                            dismissState.requireOffset()
                                        }.getOrDefault(0f)
                                        val swipeFraction = if (rowWidthPx > 0f) {
                                            (kotlin.math.abs(swipeOffsetPx) / rowWidthPx)
                                                .coerceIn(0f, 1f)
                                        } else 0f
                                        if (swipeOffsetPx != 0f) Row(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(
                                                    glass.statusError.copy(
                                                        alpha = 0.35f + 0.5f * swipeFraction
                                                    )
                                                )
                                                .padding(horizontal = 16.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.End
                                        ) {
                                            Icon(
                                                Icons.Default.Delete,
                                                contentDescription = null,
                                                tint = Color.White
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = tr("Hapus dari antrian", "Remove from queue"),
                                                color = Color.White,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .onSizeChanged { if (it.width > 0) rowWidthPx = it.width.toFloat(); val h = it.height + with(playerViewDensity) { 4.dp.toPx() }; if (index == 0 && it.height > 0 && kotlin.math.abs(h - queueRowPx) > 1f) queueRowPx = h }
                                        .graphicsLayer {
                                            // Tanpa alpha baris: tidak ada
                                            // layer offscreen per baris
                                            // sudah-diputar. Redup lewat
                                            // warna teks/latar di bawah.
                                            translationY = if (isDragging) dragOffsetY else 0f
                                        }
                                        .shadow(
                                            elevation = if (isDragging) 6.dp else 0.dp,
                                            shape = RoundedCornerShape(14.dp)
                                        )
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            if (isDragging) {
                                                animatedAccent.copy(alpha = 0.22f).compositeOver(glass.glassSurfaceElevated.copy(alpha = 1f))
                                            } else rowBg
                                        )
                                        .clickable { onQueueItem(qItem) }
                                        .padding(horizontal = 8.dp, vertical = 10.dp)
                                        .testTag("music_queue_item_$index"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "${index + 1}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isCurrent) {
                                            FontWeight.Bold
                                        } else FontWeight.Normal,
                                        color = if (isCurrent) {
                                            animatedAccent
                                        } else glass.textSecondary,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.width(30.dp)
                                    )
                                    QueueCoverThumb(
                                        decodeEnabled = draggingId == null && queueThumbsEnabled,
                                        item = qItem,
                                        isCurrent = isCurrent,
                                        isPlaying = effectiveIsPlaying,
                                        accentColor = animatedAccent,
                                        orchestrator = orchestrator,
                                        currentCoverBitmap = if (qItem.id == itemId) {
                                            coverBitmap
                                        } else null
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = qItem.displayName.substringBeforeLast('.')
                                                .ifBlank { qItem.displayName },
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal
                                            ),
                                            color = when { isCurrent -> animatedAccent; isPlayed -> glass.textPrimary.copy(alpha = 0.45f); else -> glass.textPrimary },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = BackupAndRestoreOrchestrator.formatBytes(qItem.sizeBytes) +
                                                if (isPlayed && draggingId == null) {
                                                    " • " + tr("Sudah diputar", "Played")
                                                } else "",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = glass.textSecondary,
                                            maxLines = 1
                                        )
                                    }
                                    if (isCurrent) {
                                        Text(
                                            text = tr("Diputar", "Playing"),
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = animatedAccent
                                        )
                                    } else if (isPlayed && draggingId == null) {
                                        Icon(
                                            Icons.Default.CheckCircle,
                                            contentDescription = tr("Sudah diputar", "Played"),
                                            tint = animatedAccent.copy(alpha = 0.7f),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Icon(
                                        Icons.Default.DragHandle,
                                        contentDescription = tr(
                                            "Seret untuk memindah nomor antrian",
                                            "Drag to reorder queue"
                                        ),
                                        tint = if (isDragging) {
                                            animatedAccent
                                        } else glass.textSecondary,
                                        modifier = Modifier
                                            .size(36.dp)
                                            .padding(6.dp)
                                            .pointerInput(qItem.id) {
                                                detectVerticalDragGestures(
                                                    onDragStart = {
                                                        draggingId = qItem.id
                                                        dragOffsetY = 0f
                                                    },
                                                    onDragEnd = {
                                                        // Commit dulu, baru
                                                        // kosongkan state:
                                                        // tidak ada frame
                                                        // urutan basi.
                                                        onQueueReorder(
                                                            displayOrder.map { it.id }
                                                        )
                                                        draggingId = null
                                                        dragOffsetY = 0f
                                                    },
                                                    onDragCancel = {
                                                        onQueueReorder(
                                                            displayOrder.map { it.id }
                                                        )
                                                        draggingId = null
                                                        dragOffsetY = 0f
                                                    },
                                                    onVerticalDrag = { change, dragAmount ->
                                                        change.consume()
                                                        dragOffsetY += dragAmount
                                                        settleQueueSwaps()
                                                    }
                                                )
                                            }
                                            .testTag("queue_drag_handle_$index")
                                    )
                                }
                                }
                            }
                        }
                        undoRemoved?.let { removed ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(glass.glassSurfaceElevated)
                                    .border(
                                        1.dp,
                                        animatedAccent.copy(alpha = 0.4f),
                                        RoundedCornerShape(16.dp)
                                    )
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = null,
                                    tint = glass.textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = tr("Dihapus dari antrian", "Removed from queue"),
                                    color = glass.textPrimary,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = tr("Urungkan", "Undo"),
                                    color = animatedAccent,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clickable {
                                            onQueueRestore(removed)
                                            undoRemoved = null
                                        }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                        .testTag("btn_queue_undo_remove")
                                )
                            }
                        }
                    }
                }

                lyricsMode -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp).then(swipeDownModifier),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Placeholder kosong header Lirik:
                            // sampul asli meluncur ke kotak ini
                            // (lapisan morfosis).
                            Box(modifier = Modifier.size(62.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = displayTitle,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = glass.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("text_music_title")
                                )
                                Text(
                                    text = artistAlbumLine,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = glass.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("text_music_artist_album")
                                )
                            }
                            if (hasLyrics && lyricsTargetLanguage != "off") {
                                MusicTranslateChip(
                                    active = effectiveShowTranslation,
                                    loading = isTranslating,
                                    accentColor = animatedAccent,
                                    onToggle = onToggleTranslation
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        if (effectiveShowTranslation && translatedLines != null) {
                            translationSource?.let { source ->
                                Text(
                                    text = when (source) {
                                        com.example.media.LyricsTranslator.Source.AI ->
                                            tr("Terjemahan: AI", "Translation: AI")
                                        com.example.media.LyricsTranslator.Source.MYMEMORY ->
                                            tr("Terjemahan: MyMemory", "Translation: MyMemory")
                                        com.example.media.LyricsTranslator.Source.MYMEMORY_AI_FAILED ->
                                            tr("AI gagal, memakai MyMemory", "AI failed, using MyMemory")
                                        com.example.media.LyricsTranslator.Source.MYMEMORY_AI_NO_KEY ->
                                            tr("Kunci AI kosong, memakai MyMemory", "AI key is empty, using MyMemory")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = glass.textSecondary,
                                    modifier = Modifier
                                        .padding(bottom = 6.dp)
                                        .testTag("text_translation_source")
                                )
                            }
                        }
                        translationError?.let { errorText ->
                            Text(
                                text = errorText,
                                style = MaterialTheme.typography.labelSmall,
                                color = glass.statusError,
                                modifier = Modifier.padding(bottom = 6.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .semantics {
                                    if (!controlsVisible) {
                                        customActions = listOf(
                                            CustomAccessibilityAction(
                                                tr("Tampilkan kontrol", "Show controls")
                                            ) {
                                                controlsVisible = true
                                                controlsInteractionVersion++
                                                true
                                            }
                                        )
                                    }
                                }
                                .pointerInput(controlsVisible) {
                                    // Tap sekali saat kontrol tersembunyi:
                                    // konsumsi up di pass Initial agar
                                    // baris lirik tidak ikut seek. Drag
                                    // (scroll) tidak memunculkan kontrol.
                                    awaitPointerEventScope {
                                        while (true) {
                                            val downEvent = awaitPointerEvent(PointerEventPass.Initial)
                                            val down = downEvent.changes.firstOrNull { it.pressed }
                                                ?: continue
                                            val start = down.position
                                            var moved = false
                                            var upChange: androidx.compose.ui.input.pointer.PointerInputChange? = null
                                            while (true) {
                                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                                val change = event.changes.firstOrNull { it.id == down.id }
                                                    ?: break
                                                if ((change.position - start).getDistance() >
                                                    viewConfiguration.touchSlop
                                                ) {
                                                    moved = true
                                                    lyricsScrolling = true
                                                }
                                                if (!change.pressed) {
                                                    upChange = change
                                                    break
                                                }
                                            }
                                            lyricsScrolling = false
                                            if (!moved && !controlsVisible) {
                                                upChange?.consume()
                                                controlsVisible = true
                                                controlsInteractionVersion++
                                            } else if (moved && controlsVisible) {
                                                controlsInteractionVersion++
                                            }
                                        }
                                    }
                                }
                        ) {
                        if (hasLyrics && lyricsPanelLatched) {
                            androidx.compose.runtime.key(itemId) {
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
                                lyricExactPosMs = lyricExactPosMs,
                                lyricClockMs = lyricClockMs,
                                onLineClickSeek = { targetMs -> performSeekAndBump(targetMs) },
                                panelBrush = panelBrush,
                                panelBorderColor = panelBorderColor,
                                panelAccentColor = animatedAccent,
                                nestedScrollConnection = nestedScrollConnection,
                                // Panel penuh sampai bawah; baris
                                // terakhir bisa digeser naik melewati
                                // kontrol melayang, dan saat kontrol
                                // auto-hide tidak ada lubang kosong.
                                bottomContentPadding = controlsHeightDp + 16.dp,
                                modifier = Modifier.fillMaxSize()
                            )
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(panelBrush)
                                    .background(panelSpecularBrush)
                                    .border(1.dp, panelBorderColor, RoundedCornerShape(24.dp))
                                    .testTag(if (isPreparing && !hasLyrics) "music_lyrics_preparing_panel" else "music_lyrics_placeholder_panel"),
                                contentAlignment = Alignment.Center
                            ) {
                                when {
                                    isPreparing && !hasLyrics -> {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier.padding(horizontal = 28.dp)
                                        ) {
                                            CircularProgressIndicator(color = animatedAccent)
                                            Spacer(Modifier.height(12.dp))
                                            Text(
                                                text = tr("Menyiapkan lagu...", "Preparing song..."),
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                color = glass.textPrimary,
                                                textAlign = TextAlign.Center
                                            )
                                            Spacer(Modifier.height(6.dp))
                                            Text(
                                                text = tr(
                                                    "Sebentar ya, liriknya lagi dicek.",
                                                    "Hang on, checking for lyrics."
                                                ),
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = glass.textSecondary,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                    !hasLyrics -> {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier
                                                .padding(horizontal = 28.dp)
                                                .testTag("music_lyrics_empty_state")
                                        ) {
                                            Icon(
                                                Icons.Default.Lyrics,
                                                contentDescription = null,
                                                tint = animatedAccent,
                                                modifier = Modifier.size(44.dp)
                                            )
                                            Spacer(Modifier.height(14.dp))
                                            Text(
                                                text = tr("Lirik belum ada", "No lyrics yet"),
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                color = glass.textPrimary,
                                                textAlign = TextAlign.Center
                                            )
                                            Spacer(Modifier.height(6.dp))
                                            Text(
                                                text = tr(
                                                    "Lagu ini belum punya lirik tersimpan, jadi belum bisa ditampilkan di sini. Keepbox membaca lirik dari dalam file lagu atau file .lrc dengan nama yang sama di folder lagu ini.",
                                                    "This song has no saved lyrics yet, so there is nothing to show here. Keepbox reads lyrics embedded in the song file or from a .lrc file with the same name in the song's folder."
                                                ),
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = glass.textSecondary,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        }
                    }
                }

                else -> {
                    Column(
                        modifier = Modifier.fillMaxSize().then(swipeDownModifier),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Top
                    ) {
                        // Tepi atas tetap dari rumus deterministik
                        // yang sama dengan rect target morfosis,
                        // agar placeholder dan sampul berimpit.
                        Spacer(Modifier.height(bigCoverTopDp))
                        // Placeholder kosong seukuran sampul
                        // besar; sampul asli digambar lapisan
                        // morfosis di atas isi halaman.
                        Box(
                            modifier = Modifier
                                .size(coverSideDp)
                                .aspectRatio(1f)
                        )
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = displayTitle,
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = glass.textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("text_music_title")
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = artistAlbumLine,
                            style = MaterialTheme.typography.bodyMedium,
                            color = glass.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("text_music_artist_album")
                        )
                        Spacer(Modifier.height(10.dp))
                        // FlowRow: di layar sempit/navigasi tombol
                        // chip Sumber turun ke baris berikut,
                        // bukan menyempitkan teks chip FLAC.
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(
                                8.dp,
                                Alignment.CenterHorizontally
                            ),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            LiquidStatusPill(
                                text = "${descriptor.badgeText} • ${BackupAndRestoreOrchestrator.formatBytes(state.item.sizeBytes)}",
                                color = animatedAccent,
                                icon = Icons.Default.AudioFile,
                                compact = true
                            )
                            LiquidStatusPill(
                                text = tr("Sumber: ", "Source: ") + when {
                                    sourceTemporaryLocal -> tr("Lokal (sementara)", "Local (temporary)")
                                    sourceMode == MusicSourceMode.LOCAL -> tr("Lokal", "Local")
                                    sourceMode == MusicSourceMode.CLOUD -> "Cloud"
                                    else -> tr("Keduanya", "Both")
                                },
                                color = animatedAccent,
                                icon = Icons.Default.CloudDone,
                                compact = true,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable(enabled = onSetSourceMode != null) {
                                        showSourceSheet = true
                                    }
                                    .testTag("chip_music_source")
                            )
                        }
                        // Slot status tinggi tetap selalu dipesan
                        // (sudah masuk cadangan rumus sampul), jadi
                        // teks buffering/error tidak pernah kepotong
                        // panel kontrol dan layout tidak lompat saat
                        // status muncul/hilang.
                        Spacer(Modifier.height(8.dp))
                        Box(
                            modifier = Modifier.height(22.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (showBuffering && !hasPlayerError) {
                                MusicBufferingLine(
                                    curSec = bufferedSecCurrent,
                                    targetSec = bufferedSecTarget
                                )
                            } else if (playerErrorNote != null) {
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
            }
            }
            // Lapisan sampul morfosis: satu elemen selalu hidup,
            // posisi/ukuran dari coverRectAnim, di atas isi
            // halaman yang memudar. Tanpa pointerInput agar
            // sentuhan tembus ke halaman (geser tutup tetap
            // bekerja). Saat diam sampul mengikuti rect target
            // deterministik (koreksi bila ukuran area berubah,
            // mis. tinggi kontrol baru terukur); saat halaman
            // baru berganti dan effect belum jalan, sampul
            // tetap di rect saat ini lalu meluncur, tidak loncat
            // ke tujuan. Frame pertama: rect target langsung,
            // jadi shared-element dari mini mendarat di sini.
            val morphRect = when {
                !coverRectPlaced -> coverTargetRect
                coverRectAnim.isRunning -> coverRectAnim.value
                playerPageKey == lastCoverTarget.pageKey -> coverTargetRect
                else -> coverRectAnim.value
            }
            val morphFrac = with(playerViewDensity) {
                val smallPx = 62.dp.toPx()
                val bigPx = coverSideDp.toPx()
                if (bigPx > smallPx) {
                    ((morphRect.width - smallPx) / (bigPx - smallPx)).coerceIn(0f, 1f)
                } else 1f
            }
            val morphCorner = (14f + 14f * morphFrac).dp
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            morphRect.left.toInt(),
                            morphRect.top.toInt()
                        )
                    }
                    .then(coverSharedModifier)
                    .size(
                        with(playerViewDensity) { morphRect.width.toDp() },
                        with(playerViewDensity) { morphRect.height.toDp() }
                    )
                    .shadow(
                        elevation = (4f + 24f * morphFrac).dp,
                        shape = RoundedCornerShape(morphCorner),
                        ambientColor = animatedAccent.copy(alpha = 0.55f),
                        spotColor = animatedGlowRight.copy(alpha = 0.55f)
                    )
                    .clip(RoundedCornerShape(morphCorner))
                    .background(panelBrush)
                    .border(
                        (1.5f + 0.5f * morphFrac).dp,
                        rimBrush,
                        RoundedCornerShape(morphCorner)
                    )
                    .testTag("in_app_music_cover"),
                contentAlignment = Alignment.Center
            ) {
                val morphBitmap = coverBitmap
                if (morphBitmap != null) {
                    // Besar: Crop memenuhi kotak. Kecil: Fit utuh
                    // agar teks artwork tidak terpotong.
                    // Crossfade mengikuti morfosis, bitmap sama.
                    Image(
                        bitmap = morphBitmap,
                        contentDescription = tr(
                            "Sampul $displayTitle",
                            "Cover of $displayTitle"
                        ),
                        contentScale = ContentScale.Crop,
                        alpha = morphFrac,
                        modifier = Modifier.fillMaxSize()
                    )
                    Image(
                        bitmap = morphBitmap,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        alpha = 1f - morphFrac,
                        modifier = Modifier.fillMaxSize().padding(2.dp)
                    )
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Default.MusicNote,
                            contentDescription = null,
                            tint = animatedAccent,
                            modifier = Modifier.size((24f + 32f * morphFrac).dp)
                        )
                        if (morphFrac > 0.35f) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                descriptor.badgeText,
                                style = MaterialTheme.typography.labelLarge
                                    .copy(fontWeight = FontWeight.Bold),
                                color = animatedAccent
                            )
                        }
                    }
                }
            }
        }

      }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .onSizeChanged { size ->
                    val measured = with(playerViewDensity) { size.height.toDp() }
                    if (kotlin.math.abs(measured.value - controlsHeightDp.value) > 1f) {
                        controlsHeightDp = measured
                    }
                    if (measured.value > controlsReserveDp.value) {
                        controlsReserveDp = measured
                    }
                }
                .graphicsLayer {
                    alpha = controlsAlpha.value
                    translationY = (1f - controlsAlpha.value) * 24.dp.toPx()
                }
                .then(
                    if (!controlsVisible) {
                        Modifier
                            .clearAndSetSemantics { }
                            .focusProperties { canFocus = false }
                    } else Modifier
                )
                .clip(RoundedCornerShape(24.dp))
                .background(panelBrush)
                .background(panelSpecularBrush)
                .border(1.dp, panelBorderColor, RoundedCornerShape(24.dp))
                .then(swipeDownModifier)
                .pointerInput(Unit) {
                    // Interaksi apa pun di kontrol me-reset timer
                    // auto-hide; hanya mengamati, tidak mengonsumsi.
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            if (event.changes.any { !it.pressed && it.previousPressed }) {
                                controlsInteractionVersion++
                            }
                        }
                    }
                }
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .testTag("music_controls_bar")
        ) {
            val effectivePosMs = if (isUserSeeking) seekSliderMs.toLong() else currentPosMs
            val sliderMax = if (durationMs > 0L) durationMs.toFloat() else 0f

            // Slot preview tinggi tetap + fade saja: expand/shrink
            // mengubah tinggi kontrol dan area sampul tiap baris
            // muncul/hilang atau pindah halaman (kendat-kendut).
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .graphicsLayer { alpha = pageEnter.value },
                contentAlignment = Alignment.Center
            ) {
            if (!lyricsMode && !showQueue && currentLyric != null) {
                val lyric = currentLyric
                if (lyric != null) {
                    val (lyricIndex, lyricLine) = lyric
                    val nextTs = lyricLines.getOrNull(lyricIndex + 1)?.timestampMs
                    val previewTranslation = if (effectiveShowTranslation) {
                        translatedLines?.getOrNull(lyricIndex)
                            ?.takeIf { it.isNotBlank() }
                    } else null
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { lyricsExplicitlyOpened = true; onShowLyricsChange(true) }
                            .padding(vertical = 6.dp, horizontal = 8.dp)
                            .testTag("music_lyric_preview")
                    ) {
                        // Word-timed: mesin per-token yang sama persis
                        // dengan halaman lirik (ElrcKaraokeFlowRow),
                        // terpusat satu baris. Dulu preview menyapu
                        // selebar kotak dengan progres rata-rata token,
                        // jadi kadang lebih cepat/kadang lebih lambat
                        // dari halaman lirik (tes beta.4). Line-timed
                        // tetap SweptTranslationText 1 baris ellipsize,
                        // brush-nya kini dipetakan ke lebar teks asli.
                        if (lyricLine.segments.isNotEmpty() &&
                            lyricLine.text.length <= 52
                        ) {
                            ElrcKaraokeFlowRow(
                                line = lyricLine,
                                nextLineTimestampMs = nextTs,
                                exactPosMsProvider = { lyricExactPosMs.doubleValue },
                                activeCyan = animatedAccent,
                                lyricStyle = MaterialTheme.typography.bodyMedium
                                    .copy(fontWeight = FontWeight.SemiBold),
                                centeredSingleLine = true,
                                upcomingColorOverride = glass.textPrimary.copy(alpha = 0.38f)
                            )
                        } else {
                            SweptTranslationText(
                                text = lyricLine.text,
                                line = lyricLine,
                                nextLineTimestampMs = nextTs,
                                exactPosMsProvider = { lyricExactPosMs.doubleValue },
                                activeColor = animatedAccent,
                                upcomingColor = glass.textPrimary.copy(alpha = 0.38f),
                                textStyle = MaterialTheme.typography.bodyMedium
                                    .copy(fontWeight = FontWeight.SemiBold),
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = TextAlign.Center,
                                maxLines = 1
                            )
                        }
                        AnimatedVisibility(
                            visible = previewTranslation != null,
                            enter = fadeIn(tween(180)),
                            exit = fadeOut(tween(140))
                        ) {
                            if (previewTranslation != null) {
                                SweptTranslationText(
                                    text = previewTranslation,
                                    line = lyricLine,
                                    nextLineTimestampMs = nextTs,
                                    exactPosMsProvider = { lyricExactPosMs.doubleValue },
                                    activeColor = animatedAccent.copy(alpha = 0.85f),
                                    upcomingColor = glass.textSecondary.copy(alpha = 0.55f),
                                    textStyle = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.fillMaxWidth(),
                                    textAlign = TextAlign.Center,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formatMmSs(effectivePosMs),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = animatedAccent,
                    modifier = Modifier.testTag("text_music_time_progress")
                )
                val statusLabel = when {
                    hasPlayerError -> tr("Gagal Memuat", "Failed to Load")
                    effectiveIsPlaying && isExoBuffering -> tr("Memuat Buffer...", "Loading Buffer...")
                    showBuffering -> "Buffering (${(effectiveBufferedFraction * 100).toInt()}%)"
                    else -> queuePositionLabel ?: ""
                }
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (hasPlayerError) glass.statusError else glass.textSecondary,
                    modifier = Modifier.testTag("text_music_play_state")
                )
                Text(
                    text = formatMmSs(durationMs),
                    style = MaterialTheme.typography.labelLarge,
                    color = glass.textSecondary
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

            val circleBg = if (glass.isDark) Color(0x26FFFFFF) else Color.Black.copy(alpha = 0.07f)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { onToggleShuffle?.invoke() },
                    enabled = onToggleShuffle != null,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(if (shuffleEnabled) animatedAccent.copy(alpha = 0.22f) else circleBg)
                        .testTag("btn_music_shuffle")
                ) {
                    Icon(
                        Icons.Default.Shuffle,
                        contentDescription = tr("Putar acak", "Shuffle"),
                        tint = if (shuffleEnabled) animatedAccent else glass.textSecondary
                    )
                }
                IconButton(
                    onClick = { onPreviousTrack?.invoke() },
                    enabled = onPreviousTrack != null && hasPreviousTrack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(circleBg)
                        .testTag("btn_music_previous_track")
                ) {
                    Icon(
                        Icons.Default.SkipPrevious,
                        contentDescription = tr("Lagu sebelumnya", "Previous track"),
                        tint = if (hasPreviousTrack) glass.textPrimary else glass.textSecondary.copy(alpha = 0.35f)
                    )
                }
                val playInteraction = remember { MutableInteractionSource() }
                val playSecondStop = if (glass.edgeShimmer) glass.accentViolet
                    else lerp(animatedAccent, glass.accentViolet, 0.45f)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(64.dp)
                        .liquidPressFeedback(
                            interactionSource = playInteraction,
                            pressedScale = 0.92f,
                            shape = CircleShape,
                            glowColor = animatedAccent
                        )
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(animatedAccent, playSecondStop)))
                        .border(1.5.dp, rimBrush, CircleShape)
                        .clickable(
                            interactionSource = playInteraction,
                            indication = null
                        ) {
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
                    AnimatedContent(
                        targetState = effectiveIsPlaying,
                        transitionSpec = {
                            (fadeIn(animationSpec = tween(durationMillis = 140)) +
                                scaleIn(
                                    initialScale = 0.7f,
                                    animationSpec = spring(dampingRatio = 0.55f, stiffness = 420f)
                                )) togetherWith
                                (fadeOut(animationSpec = tween(durationMillis = 100)) +
                                    scaleOut(
                                        targetScale = 0.7f,
                                        animationSpec = tween(durationMillis = 100)
                                    ))
                        },
                        label = "music_play_pause_morph"
                    ) { playing ->
                        Icon(
                            if (playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (playing) "Pause" else tr("Putar", "Play"),
                            tint = if (animatedAccent.luminance() > 0.34f) Color(0xFF0A0F18) else Color(0xFFF8FAFC),
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
                IconButton(
                    onClick = { onNextTrack?.invoke() },
                    enabled = onNextTrack != null && hasNextTrack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(circleBg)
                        .testTag("btn_music_next_track")
                ) {
                    Icon(
                        Icons.Default.SkipNext,
                        contentDescription = tr("Lagu berikutnya", "Next track"),
                        tint = if (hasNextTrack) glass.textPrimary else glass.textSecondary.copy(alpha = 0.35f)
                    )
                }
                // Tombol ulang tetap di tempat yang sama: pencet gilir
                // 4 mode, tahan buka pilihan lengkap. Warna ikut tema.
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .background(
                            if (repeatMode != MusicRepeatMode.QUEUE) {
                                animatedAccent.copy(alpha = 0.22f)
                            } else circleBg,
                            CircleShape
                        )
                        .combinedClickable(
                            enabled = onToggleAutoAdvance != null,
                            onClick = { onToggleAutoAdvance?.invoke() },
                            onLongClick = { showRepeatSheet = true }
                        )
                        .testTag("chip_music_queue_status"),
                    contentAlignment = Alignment.Center
                ) {
                    if (repeatMode == MusicRepeatMode.SINGLE) {
                        Text(
                            text = "1",
                            color = animatedAccent,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    } else {
                        Icon(
                            Icons.Default.Repeat,
                            contentDescription = tr("Mode putaran", "Repeat mode"),
                            tint = if (repeatMode != MusicRepeatMode.QUEUE) {
                                animatedAccent
                            } else glass.textSecondary
                        )
                        if (repeatMode == MusicRepeatMode.REPEAT_ONE) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = (-2).dp, y = 2.dp)
                                    .size(15.dp)
                                    .clip(CircleShape)
                                    .background(animatedAccent),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "1",
                                    color = glass.bgTop,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            if (showRepeatSheet) {
                Dialog(onDismissRequest = { showRepeatSheet = false }) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(glass.glassSurfaceElevated)
                            .border(1.dp, animatedAccent.copy(alpha = 0.35f), RoundedCornerShape(24.dp))
                            .padding(16.dp)
                    ) {
                        Text(
                            text = tr("Pilih Mode Putaran", "Choose Repeat Mode"),
                            color = glass.textPrimary,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(12.dp))
                        val options = listOf(
                            MusicRepeatMode.QUEUE to tr(
                                "Antrian — habis, berhenti", "Queue — stop at end"
                            ),
                            MusicRepeatMode.REPEAT_QUEUE to tr(
                                "Ulangi Antrian — balik dari awal", "Repeat Queue"
                            ),
                            MusicRepeatMode.REPEAT_ONE to tr(
                                "Ulangi Lagu — lagu ini terus", "Repeat One"
                            ),
                            MusicRepeatMode.SINGLE to tr(
                                "Satu Lagu — selesai, berhenti", "Single — stop after song"
                            )
                        )
                        options.forEach { (mode, label) ->
                            val selected = mode == repeatMode
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        if (selected) animatedAccent.copy(alpha = 0.18f)
                                        else Color.Transparent
                                    )
                                    .clickable {
                                        onSetRepeatMode?.invoke(mode)
                                        showRepeatSheet = false
                                    }
                                    .padding(horizontal = 12.dp, vertical = 12.dp)
                                    .testTag("repeat_mode_" + mode.name),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (mode == MusicRepeatMode.SINGLE) {
                                    Text(
                                        "1",
                                        color = if (selected) animatedAccent else glass.textSecondary,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.width(24.dp)
                                    )
                                } else {
                                    Icon(
                                        Icons.Default.Repeat,
                                        contentDescription = null,
                                        tint = if (selected) animatedAccent else glass.textSecondary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = label,
                                    color = glass.textPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                if (selected) {
                                    Icon(
                                        Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = animatedAccent
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (showSourceSheet) {
                Dialog(onDismissRequest = { showSourceSheet = false }) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(glass.glassSurfaceElevated)
                            .border(1.dp, animatedAccent.copy(alpha = 0.35f), RoundedCornerShape(24.dp))
                            .padding(16.dp)
                    ) {
                        Text(
                            text = tr("Sumber Putar", "Playback Source"),
                            color = glass.textPrimary,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = tr(
                                "Jaringan hilang? Otomatis pindah ke lokal. Jaringan balik? Kembali ke pilihanmu.",
                                "Network lost? Switches to local automatically, then back to your choice."
                            ),
                            color = glass.textSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Spacer(Modifier.height(12.dp))
                        val sourceOptions = listOf(
                            MusicSourceMode.LOCAL to tr(
                                "Lokal Saja — file di HP (termasuk Lokal+Cloud)", "Local Only — on-device files"
                            ),
                            MusicSourceMode.CLOUD to tr(
                                "Cloud Saja — cuma status Cloud, tanpa file lokal", "Cloud Only — cloud-status only"
                            ),
                            MusicSourceMode.BOTH to tr(
                                "Keduanya — lokal + cloud", "Both — local + cloud"
                            )
                        )
                        sourceOptions.forEach { (mode, label) ->
                            val selected = mode == sourceMode
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        if (selected) animatedAccent.copy(alpha = 0.18f)
                                        else Color.Transparent
                                    )
                                    .clickable {
                                        onSetSourceMode?.invoke(mode)
                                        showSourceSheet = false
                                    }
                                    .padding(horizontal = 12.dp, vertical = 12.dp)
                                    .testTag("source_mode_" + mode.name),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    when (mode) {
                                        MusicSourceMode.LOCAL -> Icons.Default.AudioFile
                                        MusicSourceMode.CLOUD -> Icons.Default.CloudDone
                                        MusicSourceMode.BOTH -> Icons.Default.CloudDownload
                                    },
                                    contentDescription = null,
                                    tint = if (selected) animatedAccent else glass.textSecondary,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = label,
                                    color = glass.textPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                if (selected) {
                                    Icon(
                                        Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = animatedAccent
                                    )
                                }
                            }
                        }
                    }
                }
            }
            val lyricsBtnColor by animateColorAsState(
                targetValue = if (lyricsMode) animatedAccent else glass.textSecondary,
                animationSpec = tween(durationMillis = 260),
                label = "lyrics_btn_color"
            )
            val queueBtnColor by animateColorAsState(
                targetValue = if (showQueue) animatedAccent else glass.textSecondary,
                animationSpec = tween(durationMillis = 260),
                label = "queue_btn_color"
            )
            val lyricsBtnBg by animateColorAsState(
                targetValue = if (lyricsMode) animatedAccent.copy(alpha = 0.16f)
                    else Color.Transparent,
                animationSpec = tween(durationMillis = 260),
                label = "lyrics_btn_bg"
            )
            val queueBtnBg by animateColorAsState(
                targetValue = if (showQueue) animatedAccent.copy(alpha = 0.16f)
                    else Color.Transparent,
                animationSpec = tween(durationMillis = 260),
                label = "queue_btn_bg"
            )
            val lyricsBtnScale by animateFloatAsState(
                targetValue = if (lyricsMode) 1.06f else 1f,
                animationSpec = spring(dampingRatio = 0.72f, stiffness = 320f),
                label = "lyrics_btn_scale"
            )
            val queueBtnScale by animateFloatAsState(
                targetValue = if (showQueue) 1.06f else 1f,
                animationSpec = spring(dampingRatio = 0.72f, stiffness = 320f),
                label = "queue_btn_scale"
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .graphicsLayer {
                            scaleX = lyricsBtnScale
                            scaleY = lyricsBtnScale
                        }
                        .clip(RoundedCornerShape(16.dp))
                        .background(lyricsBtnBg)
                        .clickable {
                            if (showQueue) {
                                showQueue = false
                                lyricsExplicitlyOpened = true
                                if (!showLyrics) onShowLyricsChange(true)
                            } else if (lyricsMode) {
                                lyricsExplicitlyOpened = false
                                onShowLyricsChange(false)
                            } else {
                                lyricsExplicitlyOpened = true
                                onShowLyricsChange(true)
                            }
                        }
                        .padding(horizontal = 18.dp, vertical = 6.dp)
                        .testTag("btn_toggle_music_lyrics")
                ) {
                    Icon(
                        Icons.Default.Lyrics,
                        contentDescription = tr("Lirik", "Lyrics"),
                        tint = lyricsBtnColor
                    )
                    Text(
                        tr("Lirik", "Lyrics"),
                        style = MaterialTheme.typography.labelSmall,
                        color = lyricsBtnColor
                    )
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .graphicsLayer {
                            scaleX = queueBtnScale
                            scaleY = queueBtnScale
                        }
                        .clip(RoundedCornerShape(16.dp))
                        .background(queueBtnBg)
                        .clickable(enabled = queue.isNotEmpty()) {
                            showQueue = !showQueue
                        }
                        .padding(horizontal = 18.dp, vertical = 6.dp)
                        .testTag("btn_music_queue")
                ) {
                    Icon(
                        Icons.Default.QueueMusic,
                        contentDescription = tr("Antrian", "Queue"),
                        tint = queueBtnColor
                    )
                    Text(
                        tr("Antrian", "Queue"),
                        style = MaterialTheme.typography.labelSmall,
                        color = queueBtnColor
                    )
                }
            }
        }
        if (lyricsMode && !controlsVisible) {
            // Penahan sentuhan di area kontrol tersembunyi: tap
            // memunculkan kontrol, tombol alpha-0 tidak tertekan,
            // swipe-down tetap bisa menutup.
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(controlsHeightDp)
                    .then(swipeDownModifier)
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val downEvent = awaitPointerEvent(PointerEventPass.Initial)
                                val down = downEvent.changes.firstOrNull { it.pressed }
                                    ?: continue
                                val start = down.position
                                var moved = false
                                var upChange: androidx.compose.ui.input.pointer.PointerInputChange? = null
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                        ?: break
                                    if ((change.position - start).getDistance() >
                                        viewConfiguration.touchSlop
                                    ) moved = true
                                    if (!change.pressed) {
                                        upChange = change
                                        break
                                    }
                                }
                                if (!moved) {
                                    upChange?.consume()
                                    controlsVisible = true
                                    controlsInteractionVersion++
                                }
                            }
                        }
                    }
                    .testTag("music_controls_hidden_tap_area")
            )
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
                    decodeSampledBitmapFromPath(coverFile.absolutePath, maxDim = 384)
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
                                    spring(dampingRatio = 1.0f, stiffness = 195f)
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

/**
 * Matematika swap seretan Antrian (beta.5): dari offset jari dan
 * tinggi baris, tentukan indeks tujuan + sisa offset. Murni agar
 * bisa dites; UI hanya menerapkan perpindahan daftarnya.
 */
/** Hasil tata letak sampul player (semua dp). */
internal data class PlayerCoverLayout(
    val coverSideDp: Float,
    val topDp: Float,
    val textReserveDp: Float
)

/**
 * Ukuran sampul besar + cadangan teks di bawahnya.
 *
 * Cadangan = spacer 16 + judul (32/baris, maks 2) + spacer 4 +
 * artis 20 + spacer 10 + chip (26, atau 58 bila membungkus 2
 * baris di layar sempit) + spacer 8 + slot status tetap 22.
 * Sampul tidak pernah lebih besar dari sisa area setelah
 * cadangan itu, jadi judul panjang 2 baris + chip + teks
 * buffering selalu muat di atas panel kontrol. Judul 1 baris
 * mempertahankan ukuran lama (0,62 tinggi area).
 */
internal fun playerCoverLayout(
    areaHeightDp: Float,
    outerWidthDp: Float,
    titleLength: Int,
    chipTextLengths: List<Int>
): PlayerCoverLayout {
    val charsPerLine = ((outerWidthDp - 32f) / 12f).coerceAtLeast(18f)
    val titleLines = kotlin.math.ceil(titleLength / charsPerLine)
        .toInt().coerceIn(1, 2)
    // Lebar pill kira-kira 7dp/karakter + ikon/padding 36dp.
    val chipsWidth = chipTextLengths.sumOf { it * 7 + 36 } + 8
    val chipHeight = if (chipsWidth > outerWidthDp - 32f) 58f else 26f
    val textReserve = 16f + titleLines * 32f + 4f + 20f + 10f +
        chipHeight + 8f + 22f
    val coverSide = minOf(
        outerWidthDp,
        areaHeightDp * 0.62f,
        (areaHeightDp - textReserve).coerceAtLeast(0f)
    )
    val top = ((areaHeightDp - coverSide - textReserve) / 2f)
        .coerceAtLeast(0f)
    return PlayerCoverLayout(coverSide, top, textReserve)
}

internal fun queueDragSwap(
    offsetY: Float,
    rowPx: Float,
    index: Int,
    lastIndex: Int,
    minIndex: Int = 0,
    maxIndex: Int = lastIndex
): Pair<Int, Float> {
    if (rowPx <= 0f || index !in 0..lastIndex) return index to offsetY
    val lo = minIndex.coerceIn(0, index)
    val hi = maxIndex.coerceIn(index, lastIndex)
    var idx = index
    var offset = offsetY
    // Beta.8: swap proporsional jarak jari, maks 3 per panggilan.
    // Satu swap/frame (beta.7) membuat seretan jauh terasa lelet:
    // jari sudah jauh, baris tertinggal dan kelebihan offset
    // dibuang. Target tetap diturunkan dari offset jari sendiri,
    // jadi tidak teleport melebihi posisi jari; sisa dibatasi.
    var swaps = 0
    while (swaps < 3 && offset > rowPx / 2 && idx < hi) { idx++; offset -= rowPx; swaps++ }
    while (swaps < 3 && offset < -rowPx / 2 && idx > lo) { idx--; offset += rowPx; swaps++ }
    offset = offset.coerceIn(-rowPx * 0.75f, rowPx * 0.75f)
    if (idx == 0) offset = maxOf(offset, -rowPx / 2)
    if (idx == lastIndex) offset = minOf(offset, rowPx / 2)
    return idx to offset
}

/**
 * Thumbnail sampul baris Antrian (beta.6): kotak tetap 44dp agar
 * baris tidak lompat saat sampul tiba. Sumber hanya cache memori
 * bersama + file sampul permanen (dekode kecil 128px di IO),
 * tanpa ekstrak/fetch jaringan saat scroll. Tanpa sampul:
 * ikon musik seperti tampilan lama.
 */
private val QueueCoverDecodeGate = Semaphore(3)

@Composable
private fun QueueCoverThumb(
    decodeEnabled: Boolean = true,
    item: BackupItemEntity,
    isCurrent: Boolean,
    isPlaying: Boolean,
    accentColor: Color,
    orchestrator: BackupAndRestoreOrchestrator,
    currentCoverBitmap: ImageBitmap?
) {
    val glass = LocalLiquidGlassColors.current
    val cacheKey = remember(item.id, item.sha256) { "${item.id}_${item.sha256}" }
    var thumbBitmap by remember(cacheKey) {
        mutableStateOf(CollectionCoverMemoryCache.get(cacheKey))
    }
    LaunchedEffect(cacheKey, decodeEnabled) {
        // Saat seret antrian: jangan dekode cover baru,
        // frame untuk jari dulu. Lanjut lagi setelah lepas.
        if (decodeEnabled && thumbBitmap == null) {
            // Jeda singkat: baris yang hanya lewat saat fling
            // tidak membuka disk.
            delay(40L)
            val decoded = QueueCoverDecodeGate.withPermit {
              withContext(Dispatchers.IO) {
                val coverFile = runCatching {
                    orchestrator.getExistingPersistentCoverFileReadOnly(item)
                }.getOrNull()
                if (coverFile != null && coverFile.exists() &&
                    coverFile.length() > 0L
                ) {
                    runCatching {
                        decodeSampledBitmapFromPath(
                            coverFile.absolutePath,
                            maxDim = 128
                        )
                    }.getOrNull()
                } else null
              }
            }
            if (decoded != null) {
                CollectionCoverMemoryCache.put(cacheKey, decoded)
                thumbBitmap = decoded
            }
        }
    }
    val shownBitmap = currentCoverBitmap ?: thumbBitmap
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (isCurrent) accentColor.copy(alpha = 0.18f)
                else glass.glassSurface.copy(alpha = 0.55f)
            )
            .border(
                1.dp,
                if (isCurrent) accentColor.copy(alpha = 0.55f)
                else glass.glassBorderTop.copy(alpha = 0.35f),
                RoundedCornerShape(10.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        if (shownBitmap != null) {
            Image(
                bitmap = shownBitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                Icons.Default.MusicNote,
                contentDescription = null,
                tint = if (isCurrent) accentColor else glass.textSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
        if (isCurrent && isPlaying) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(3.dp)
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(accentColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.Pause,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(10.dp)
                )
            }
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
                // Sampul ringkas (header lirik) ditampilkan utuh:
                // Crop memotong tepi artwork non-persegi (teks
                // sampul kepotong di screenshot Far).
                contentScale = if (compact) ContentScale.Fit else ContentScale.Crop,
                modifier = Modifier.fillMaxSize().padding(if (compact) 2.dp else 0.dp)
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
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(50))
            .background(accentColor.copy(alpha = if (active) 0.20f else 0.10f))
            .border(1.dp, accentColor.copy(alpha = if (active) 0.48f else 0.28f), RoundedCornerShape(50))
            .semantics {
                toggleableState = if (active) ToggleableState.On else ToggleableState.Off
            }
            .clickable(onClick = onToggle)
            .padding(horizontal = 10.dp, vertical = 8.dp)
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
    // Jam eksak bersama preview sampul: satu sumber, tidak ada
    // dua jam yang bisa beda fase saat pindah halaman.
    lyricExactPosMs: androidx.compose.runtime.MutableDoubleState,
    lyricClockMs: androidx.compose.runtime.MutableLongState,
    onLineClickSeek: (Long) -> Unit,
    panelBrush: Brush? = null,
    panelBorderColor: Color? = null,
    panelAccentColor: Color? = null,
    nestedScrollConnection: NestedScrollConnection? = null,
    bottomContentPadding: Dp = 0.dp,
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
    // Jam eksak milik induk (lyricExactPosMs/lyricClockMs), sama
    // persis dengan preview sampul; panel hanya membaca.
    val lyricPhase by remember(lyricLines, hasSyncedLyrics, durationMs, lyricClockMs) {
        derivedStateOf {
            if (!hasSyncedLyrics) {
                LyricPlaybackPhase(activeLineIndex = -1)
            } else {
                resolveLyricPlaybackPhase(
                    lyricLines = lyricLines,
                    posMs = lyricClockMs.longValue,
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
                    0f to Color.White.copy(alpha = if (glass.isDark) 0.10f else 0.10f),
                    (if (glass.isDark) 0.42f else 0.60f) to Color.White.copy(alpha = 0f)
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
                .then(nestedScrollConnection?.let { Modifier.nestedScroll(it) } ?: Modifier)
                .pointerInput(itemId) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            isUserTouchingLyrics = event.changes.any { it.pressed }
                        }
                    }
                },
            contentPadding = PaddingValues(top = 4.dp, bottom = 4.dp + bottomContentPadding),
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
                                exactPosMsProvider = { lyricExactPosMs.doubleValue },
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
                                    exactPosMsProvider = { lyricExactPosMs.doubleValue },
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
        // Satu baris: sapuan dipetakan ke left/right teks sebenarnya,
        // bukan selebar kotak. Teks terpusat lebih sempit dari kotaknya;
        // memetakan ke kotak membuat sapuan telat mulai lalu ngebut
        // (preview sampul tidak sinkron dengan halaman lirik, beta.4).
        val only = lines?.firstOrNull()
        val textWidth = only?.let { (it.right - it.left).coerceAtLeast(0f) } ?: 0f
        drawRect(
            brush = buildKaraokeSweepBrush(
                wipeProgress = p,
                tokenWidthPx = if (textWidth > 0f) textWidth else size.width,
                activeColor = activeColor,
                upcomingColor = upcomingColor,
                startXOffsetPx = if (textWidth > 0f) (only?.left ?: 0f) else 0f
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
    modifier: Modifier = Modifier,
    textAlign: TextAlign = TextAlign.Start,
    maxLines: Int = Int.MAX_VALUE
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
        textAlign = textAlign,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { sweepLinesState.value = it.toSweepTextLines() },
        modifier = modifier
            .graphicsLayer {
                compositingStrategy = CompositingStrategy.Offscreen
            }
            .drawWithContent {
                drawContent()
                drawSequentialKaraokeSweep(
                    lines = sweepLinesState.value,
                    progress = if (resolvedTokens.isNotEmpty()) {
                        computeLineWipeProgressExact(
                            tokens = resolvedTokens,
                            exactPosMs = exactPosMsProvider()
                        )
                    } else {
                        // LRC per baris: sapuan mengikuti rentang
                        // waktu baris ini ke baris berikutnya.
                        val start = line.timestampMs?.toDouble()
                        val end = (line.explicitEndMs ?: nextLineTimestampMs)
                            ?.toDouble()
                        if (start == null || end == null || end <= start) 1f
                        else ((exactPosMsProvider() - start) / (end - start))
                            .toFloat().coerceIn(0f, 1f)
                    },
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
    lyricStyle: TextStyle,
    centeredSingleLine: Boolean = false,
    upcomingColorOverride: Color? = null
) {
    val glass = LocalLiquidGlassColors.current
    val resolvedTokens = remember(line, nextLineTimestampMs) {
        resolveElrcLineTokens(line, nextLineTimestampMs)
    }
    val wordGroups = remember(resolvedTokens) {
        groupElrcTokensByWord(resolvedTokens)
    }
    val upcomingColor = upcomingColorOverride ?: remember(glass.isDark, glass.textPrimary) {
        if (glass.isDark) Color.White.copy(alpha = 0.30f) else glass.textPrimary.copy(alpha = 0.36f)
    }

    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (centeredSingleLine) {
                    Modifier.heightIn(max = 30.dp).clip(RoundedCornerShape(0.dp))
                } else Modifier
            )
            .testTag("elrc_active_line_flow_row"),
        horizontalArrangement = if (centeredSingleLine) Arrangement.Center else Arrangement.Start,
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
    downloadButtonState: DownloadButtonState = DownloadButtonState.Idle,
    onRestoreAgain: (BackupItemEntity) -> Unit = onRestore,
    onBackupNow: (BackupItemEntity) -> Unit = {},
    onDeleteItem: (BackupItemEntity) -> Unit = {},
    onDismiss: () -> Unit
) {
    if (item == null) return
    val glass = LocalLiquidGlassColors.current
    val dateFormat = SimpleDateFormat("dd MMM yyyy HH:mm:ss", Locale.forLanguageTag(tr("id-ID", "en-US")))
    val badgeState = item.collectionBadgeState
    val effectiveCloudOnly = badgeState == CollectionBackupBadgeState.SUDAH_BACKUP &&
        isCloudOnlyBadge(
            isMissingLocal = isCloudOnly,
            sourceUri = item.sourceUri,
            restoredPath = item.restoredPath
        )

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
                    // Sudah di perangkat: rincian menawarkan Unduh Lagi eksplisit
                    // (salinan Downloads bisa saja sudah dihapus manual).
                    val alreadyOnDevice = downloadButtonState == DownloadButtonState.AlreadyOnDevice ||
                        downloadButtonState == DownloadButtonState.Saved
                    LiquidGlassButton(
                        text = if (alreadyOnDevice) {
                            tr("Unduh Lagi", "Download Again")
                        } else {
                            downloadButtonLabel(
                                downloadButtonState,
                                tr("Unduh & Verifikasi", "Download & Verify")
                            )
                        },
                        icon = Icons.Default.CloudDownload,
                        onClick = { if (alreadyOnDevice) onRestoreAgain(item) else onRestore(item) },
                        enabled = downloadButtonState == DownloadButtonState.AlreadyOnDevice || downloadButtonState.enabled,
                        isLoading = downloadButtonState.isLoading,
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
    // Salinan Downloads juga file lokal yang bisa dihapus di HP saja.
    val hasLocalSource = !isCloudOnly && (
        (!item.sourceUri.startsWith("deleted_local://") && item.sourceUri.isNotBlank()) ||
            !item.restoredPath.isNullOrBlank()
        )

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
                !isCloudOnlyBadge(
                    isMissingLocal = it.id in missingLocalItemIds,
                    sourceUri = it.sourceUri,
                    restoredPath = it.restoredPath
                )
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
