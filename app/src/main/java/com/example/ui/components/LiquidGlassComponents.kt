package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalLiquidGlassColors
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import com.example.ui.theme.LocalLowEndRenderMode

private val PillShape50 = RoundedCornerShape(50)
private val ButtonShape16 = RoundedCornerShape(16.dp)
private val SegmentRailShape18 = RoundedCornerShape(18.dp)
private val SegmentPillShape14 = RoundedCornerShape(14.dp)
private val BottomBarShape32 = RoundedCornerShape(32.dp)
private val BottomPillShape24 = RoundedCornerShape(24.dp)
private val IconBadgeShape12 = RoundedCornerShape(12.dp)
private val SnackbarShape24 = RoundedCornerShape(24.dp)

/**
 * Latar belakang utama bergaya Liquid Glass dengan shader ter-cache via drawWithCache
 * agar tidak mengalokasikan ulang Brush/Shader setiap frame scroll, serta mode ringan otomatis
 * pada perangkat spesifikasi lama.
 */
@Composable
fun LiquidGlassBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val glass = LocalLiquidGlassColors.current
    val lowEndMode = LocalLowEndRenderMode.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val width = size.width
                val height = size.height
                val bgBrush = Brush.verticalGradient(
                    colors = listOf(glass.bgTop, glass.bgMiddle, glass.bgBottom),
                    startY = 0f,
                    endY = height
                )
                val cyanCenter = Offset(width * 0.86f, height * 0.09f)
                val cyanRadius = (width * 0.72f).coerceAtLeast(1f)
                val cyanOrbBrush = if (lowEndMode) null else {
                    Brush.radialGradient(
                        colors = listOf(glass.orbCyan.copy(alpha = (glass.orbCyan.alpha * 1.6f).coerceAtMost(0.30f)), Color.Transparent),
                        center = cyanCenter,
                        radius = cyanRadius
                    )
                }
                val violetCenter = Offset(width * 0.14f, height * 0.80f)
                val violetRadius = (width * 0.76f).coerceAtLeast(1f)
                val violetOrbBrush = if (lowEndMode) null else {
                    Brush.radialGradient(
                        colors = listOf(glass.orbViolet.copy(alpha = (glass.orbViolet.alpha * 1.6f).coerceAtMost(0.30f)), Color.Transparent),
                        center = violetCenter,
                        radius = violetRadius
                    )
                }
                onDrawBehind {
                    drawRect(brush = bgBrush)
                    if (cyanOrbBrush != null) {
                        drawCircle(
                            brush = cyanOrbBrush,
                            center = cyanCenter,
                            radius = cyanRadius
                        )
                    }
                    if (violetOrbBrush != null) {
                        drawCircle(
                            brush = violetOrbBrush,
                            center = violetCenter,
                            radius = violetRadius
                        )
                    }
                }
            },
        content = content
    )
}

/**
 * Material frosted glass bersama untuk seluruh permukaan Keepbox.
 *
 * Resepnya meniru rasa kaca buram ala Mornye tanpa blur realtime dan tanpa
 * pustaka tambahan, agar tetap ringan di Android 11: tint tembus pandang
 * yang menggelap halus ke bawah, kilau specular putih di sisi atas yang
 * memudar di tengah, border highlight gradasi atas-ke-bawah, dan bayangan
 * lembut. Konten di belakang permukaan terlihat samar menembus tint;
 * kartu memakai material yang sama sebagai kaca palsu di atas backdrop.
 * Mode low-end memakai tint + border saja, tanpa gradasi/shadow.
 * Ukuran dan padding pemanggil tidak diubah material ini.
 */
@Composable
fun Modifier.frostedGlassSurface(
    shape: Shape,
    tint: Color,
    shadowElevation: Dp = 10.dp,
    highlight: Color? = null,
    highlightBottom: Color? = null,
    bottomAlphaFactor: Float = 0.86f,
    borderWidth: Dp = 1.dp,
    reduceEffects: Boolean = false
): Modifier {
    val glass = LocalLiquidGlassColors.current
    val lowEndMode = LocalLowEndRenderMode.current
    val fillBrush = remember(tint, bottomAlphaFactor) {
        Brush.verticalGradient(
            colors = listOf(
                tint,
                tint.copy(alpha = (tint.alpha * bottomAlphaFactor).coerceIn(0.30f, 0.98f))
            )
        )
    }
    val specularBrush = remember(glass.isDark) {
        Brush.verticalGradient(
            0f to Color.White.copy(alpha = if (glass.isDark) 0.13f else 0.38f),
            0.42f to Color.White.copy(alpha = 0f),
            1f to Color.Black.copy(alpha = if (glass.isDark) 0.10f else 0.04f)
        )
    }
    val borderBrush = remember(highlight, highlightBottom, glass) {
        Brush.verticalGradient(
            colors = listOf(
                highlight ?: glass.glassBorderTop,
                highlightBottom ?: glass.glassBorderBottom
            )
        )
    }
    if (lowEndMode || reduceEffects) {
        return this
            .clip(shape)
            .background(color = tint, shape = shape)
            .border(
                width = borderWidth,
                color = highlight ?: if (glass.isDark) glass.glassBorderTop else glass.fieldBorder,
                shape = shape
            )
    }
    return this
        .shadow(
            elevation = shadowElevation,
            shape = shape,
            clip = false,
            ambientColor = Color.Black.copy(alpha = if (glass.isDark) 0.45f else 0.18f),
            spotColor = Color.Black.copy(alpha = if (glass.isDark) 0.45f else 0.18f)
        )
        .clip(shape)
        .background(brush = fillBrush, shape = shape)
        .background(brush = specularBrush, shape = shape)
        .border(width = borderWidth, brush = borderBrush, shape = shape)
}

/**
 * Fraksi alpha fade chip dari tepi (1f) ke dalam (0f) mengikuti kurva kosinus
 * 0,5 * (1 + cos(pi * t)) pada t = 0,0; 0,1; ...; 1,0. Turunan kurva nol di
 * kedua ujung, jadi tidak ada garis potong lurus di batas dalam fade dan
 * transisinya terasa seperti blur, bukan gradasi linear yang patah di tengah.
 */
private val ChipFadeCosineAlphaFractions = floatArrayOf(
    1f, 0.9755f, 0.9045f, 0.7939f, 0.6545f, 0.5f,
    0.3455f, 0.2061f, 0.0955f, 0.0245f, 0f
)

/**
 * Brush satu tepi chip: alpha bergerak dari [edgeAlpha] di tepi luar ke
 * [innerAlpha] di batas dalam mengikuti kurva kosinus di atas. Semua stop
 * memakai RGB [color] yang sama dan hanya alpha-nya yang berubah, termasuk
 * stop beralpha 0 (bukan [Color.Transparent] yang RGB-nya hitam), agar
 * ujung fade tidak menggelap jadi fringe hitam.
 *
 * [startX]/[endX] wajib eksplisit dalam koordinat canvas baris: koordinat
 * shader Brush bersifat absolut, jadi gradient tanpa startX/endX pada
 * drawRect yang digeser ke tepi kanan hanya menyampling ujung clamp-nya —
 * hasilnya pita solid beralpha puncak dengan garis potong lurus di batas
 * dalam (bug fade beta.2), bukan gradasi. Pemanggil membuat brush ini di
 * drawWithCache, jadi hanya dibuat ulang saat ukuran/tema berubah, bukan
 * per frame scroll.
 */
private fun chipEdgeBrush(
    color: Color,
    edgeAlpha: Float,
    innerAlpha: Float,
    edgeAtLeft: Boolean,
    startX: Float,
    endX: Float
): Brush {
    val lastIndex = ChipFadeCosineAlphaFractions.lastIndex
    val stops = Array(ChipFadeCosineAlphaFractions.size) { index ->
        // Posisi stop selalu menaik 0f -> 1f dari kiri ke kanan; untuk tepi
        // kanan fraksi kosinus dibalik agar alpha tepi berada di sisi kanan.
        val fractionIndex = if (edgeAtLeft) index else lastIndex - index
        val position = index.toFloat() / lastIndex
        val fraction = ChipFadeCosineAlphaFractions[fractionIndex]
        position to color.copy(
            alpha = innerAlpha + (edgeAlpha - innerAlpha) * fraction
        )
    }
    return Brush.horizontalGradient(*stops, startX = startX, endX = endX)
}

/**
 * Baris chip horizontal dengan gradasi memudar di tepi yang masih punya isi,
 * agar pengguna tahu baris bisa digeser (bukan kepotong). Fade selebar
 * 48.dp berupa dua lapis: veil abu lembut (warna [fadeColor] permukaan/
 * latar tema yang digeser ke abu
 * [com.example.ui.theme.LiquidGlassColors.textSecondary], bukan hitam
 * pekat) lalu mask alpha DstIn yang melarutkan chip+veil ke latar asli
 * sampai sisa samar di tepi luar. Mask inilah yang menghilangkan garis
 * potong lurus di semua sisi rect fade (batas dalam, atas/bawah, dan tepi
 * luar): veil abu saja akan terlihat sebagai kotak abu bergaris tegas
 * karena RGB-nya sengaja beda dari latar. Fade digambar di draw phase
 * (bukan node overlay), jadi tidak memengaruhi ukuran baris, tidak punya
 * pointer input sehingga ketukan chip di tepi dan gesture scroll tetap
 * lewat, dan boolean tepi yang berbalik hanya menginvalidasi draw, bukan
 * memicu recomposition per frame scroll.
 */
@Composable
fun LiquidHorizontalChipRow(
    modifier: Modifier = Modifier,
    rowModifier: Modifier = Modifier,
    fadeColor: Color = LocalLiquidGlassColors.current.bgMiddle,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.spacedBy(8.dp),
    verticalAlignment: Alignment.Vertical = Alignment.CenterVertically,
    content: @Composable RowScope.() -> Unit
) {
    val state = rememberScrollState()
    val showStart by remember(state) {
        derivedStateOf { state.maxValue != Int.MAX_VALUE && state.canScrollBackward }
    }
    val showEnd by remember(state) {
        derivedStateOf { state.maxValue != Int.MAX_VALUE && state.canScrollForward }
    }
    val glass = LocalLiquidGlassColors.current
    // Veil abu lembut: RGB permukaan/latar pemanggil (card di Beranda dan
    // diagnostik Aktivitas, bgMiddle di backdrop Aktivitas/Koleksi) digeser
    // ke textSecondary yang memang abu bertint palet aktif. Di mode gelap
    // ini mengangkat warna dari nyaris hitam jadi abu slate; di mode terang
    // menurunkannya jadi abu muda. Alpha veil sengaja tipis karena pelarutan
    // utama dikerjakan mask di bawah; veil hanya memberi semburat abu di
    // tengah transisi, bukan pita penutup chip.
    val veil = remember(fadeColor, glass.textSecondary, glass.isDark) {
        lerp(
            fadeColor.copy(alpha = 1f),
            glass.textSecondary,
            if (glass.isDark) 0.26f else 0.20f
        )
    }
    val veilPeakAlpha = if (glass.isDark) 0.40f else 0.34f
    // Sisa alpha chip di tepi luar setelah mask: cukup samar untuk terasa
    // melarut seperti blur, cukup terlihat untuk tahu masih ada isi.
    val maskFloorAlpha = if (glass.isDark) 0.22f else 0.26f
    Box(
        modifier = modifier
            // Offscreen wajib dan harus di luar drawWithCache: mask DstIn
            // hanya boleh menghapus isi baris ini, bukan card/backdrop di
            // belakangnya. Layer-nya hanya selebar baris x setinggi chip.
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithCache {
                // Feather lebar agar transisi blur; dibatasi 38% lebar baris
                // supaya fade kiri+kanan tidak tumpang tindih di tengah
                // pada baris sempit. Brush di-cache per ukuran/tema dengan
                // startX/endX eksplisit (lihat chipEdgeBrush).
                val edgePx = 48.dp.toPx().coerceAtMost(size.width * 0.38f)
                val rightStartX = size.width - edgePx
                val leftVeilBrush = chipEdgeBrush(
                    veil, veilPeakAlpha, 0f, edgeAtLeft = true,
                    startX = 0f, endX = edgePx
                )
                val rightVeilBrush = chipEdgeBrush(
                    veil, veilPeakAlpha, 0f, edgeAtLeft = false,
                    startX = rightStartX, endX = size.width
                )
                // Mask DstIn hanya membaca alpha sumber, RGB tidak dipakai.
                val leftMaskBrush = chipEdgeBrush(
                    Color.Black, maskFloorAlpha, 1f, edgeAtLeft = true,
                    startX = 0f, endX = edgePx
                )
                val rightMaskBrush = chipEdgeBrush(
                    Color.Black, maskFloorAlpha, 1f, edgeAtLeft = false,
                    startX = rightStartX, endX = size.width
                )
                onDrawWithContent {
                    drawContent()
                    // Boolean tepi dibaca di draw phase: perubahannya hanya
                    // menggambar ulang fade, tanpa recomposition/relayout
                    // baris chip. Jangan ganti dengan overlay Box
                    // fillMaxHeight: di Column berconstraint tinggi terbatas
                    // overlay itu mengembang setinggi sisa layar dan
                    // mendorong konten di bawahnya, sedangkan di LazyColumn
                    // (tinggi tak terbatas) tingginya jadi 0.
                    // RTL: awal baris di kanan, jadi showStart menggambar
                    // tepi kanan dan showEnd tepi kiri.
                    val startIsLeft = layoutDirection == LayoutDirection.Ltr
                    val showLeft = if (startIsLeft) showStart else showEnd
                    val showRight = if (startIsLeft) showEnd else showStart
                    if (showLeft) {
                        val edgeSize = Size(edgePx, size.height)
                        drawRect(brush = leftVeilBrush, topLeft = Offset.Zero, size = edgeSize)
                        drawRect(
                            brush = leftMaskBrush,
                            topLeft = Offset.Zero,
                            size = edgeSize,
                            blendMode = BlendMode.DstIn
                        )
                    }
                    if (showRight) {
                        val edgeSize = Size(edgePx, size.height)
                        val topLeft = Offset(rightStartX, 0f)
                        drawRect(brush = rightVeilBrush, topLeft = topLeft, size = edgeSize)
                        drawRect(
                            brush = rightMaskBrush,
                            topLeft = topLeft,
                            size = edgeSize,
                            blendMode = BlendMode.DstIn
                        )
                    }
                }
            }
    ) {
        Row(
            modifier = rowModifier
                .fillMaxWidth()
                .horizontalScroll(state),
            horizontalArrangement = horizontalArrangement,
            verticalAlignment = verticalAlignment,
            content = content
        )
    }
}

/**
 * Panel Frosted Liquid Glass dengan caching Brush agar tidak memicu alokasi shader
 * pada setiap rekomposisi item LazyColumn, serta mode solid hemat-GPU untuk perangkat lama.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    elevated: Boolean = false,
    isDialog: Boolean = false,
    contentPadding: Dp = 16.dp,
    accentGlow: Color? = null,
    reduceEffects: Boolean = false,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val glass = LocalLiquidGlassColors.current
    val shape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }
    val baseSurface = when {
        isDialog -> glass.dialogSurface
        elevated -> glass.glassSurfaceElevated
        else -> glass.glassSurface
    }
    val topHighlight = remember(accentGlow, glass.glassBorderTop, glass.isDark) {
        when {
            accentGlow != null -> accentGlow.copy(alpha = if (glass.isDark) 0.44f else 0.34f)
            else -> glass.glassBorderTop
        }
    }

    val bottomHighlight = remember(accentGlow, glass.glassBorderBottom, glass.isDark) {
        accentGlow?.copy(alpha = if (glass.isDark) 0.16f else 0.18f) ?: glass.glassBorderBottom
    }
    val surfaceModifier = Modifier.frostedGlassSurface(
        shape = shape,
        tint = baseSurface,
        shadowElevation = if (isDialog || elevated) 10.dp else 3.dp,
        highlight = topHighlight,
        highlightBottom = bottomHighlight,
        // Dialog menjaga tint bawahnya agar teks padat tetap terbaca;
        // kartu biasa melarut lebih tembus ke backdrop.
        bottomAlphaFactor = if (isDialog) 0.96f else 0.86f,
        reduceEffects = reduceEffects
    )

    val clickMod = when {
        onClick != null && onLongClick != null -> {
            Modifier.combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
        }
        onClick != null -> {
            Modifier.clickable(onClick = onClick)
        }
        else -> Modifier
    }

    Column(
        modifier = modifier
            .then(surfaceModifier)
            .then(clickMod)
            .padding(contentPadding),
        content = content
    )
}

@Composable
fun LiquidSectionHeader(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    iconTint: Color = LocalLiquidGlassColors.current.accentCyan,
    trailing: (@Composable () -> Unit)? = null
) {
    val glass = LocalLiquidGlassColors.current
    val iconBg = remember(iconTint, glass.isDark) {
        iconTint.copy(alpha = if (glass.isDark) 0.14f else 0.11f)
    }
    val iconBorder = remember(iconTint, glass.isDark) {
        iconTint.copy(alpha = if (glass.isDark) 0.30f else 0.24f)
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .frostedGlassSurface(
                        shape = IconBadgeShape12,
                        tint = iconBg,
                        shadowElevation = 2.dp,
                        highlight = iconBorder,
                        highlightBottom = iconBorder.copy(alpha = iconBorder.alpha * 0.5f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = glass.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(10.dp))
            trailing()
        }
    }
}

@Composable
fun LiquidStatusPill(
    text: String,
    color: Color,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val glass = LocalLiquidGlassColors.current
    val bgColor = remember(color, glass.isDark) {
        color.copy(alpha = if (glass.isDark) 0.14f else 0.11f)
    }
    val borderColor = remember(color, glass.isDark) {
        color.copy(alpha = if (glass.isDark) 0.34f else 0.28f)
    }
    val hPad = if (compact) 8.dp else 10.dp
    val vPad = if (compact) 4.dp else 5.dp
    val iconSize = if (compact) 12.dp else 14.dp
    val labelStyle = if (compact) {
        MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    } else {
        MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
    }
    Row(
        modifier = modifier
            .frostedGlassSurface(
                shape = PillShape50,
                tint = bgColor,
                shadowElevation = 2.dp,
                highlight = borderColor,
                highlightBottom = borderColor.copy(alpha = borderColor.alpha * 0.5f)
            )
            .padding(horizontal = hPad, vertical = vPad),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(iconSize)
            )
            Spacer(modifier = Modifier.width(if (compact) 4.dp else 5.dp))
        } else {
            Box(
                modifier = Modifier
                    .size(if (compact) 6.dp else 7.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Spacer(modifier = Modifier.width(if (compact) 5.dp else 6.dp))
        }
        Text(
            text = text,
            style = labelStyle,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

data class LiquidSegmentOption(
    val label: String,
    val testTag: String? = null
)

@Composable
fun LiquidSegmentedBar(
    options: List<LiquidSegmentOption>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = LocalLiquidGlassColors.current.accentCyan
) {
    val glass = LocalLiquidGlassColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .frostedGlassSurface(
                shape = SegmentRailShape18,
                tint = glass.fieldSurface,
                shadowElevation = 4.dp
            )
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        options.forEachIndexed { index, option ->
            val selected = index == selectedIndex
            val pillBg = if (selected) {
                accentColor.copy(alpha = if (glass.isDark) 0.22f else 0.14f)
            } else {
                Color.Transparent
            }
            val pillBorder = if (selected) {
                accentColor.copy(alpha = if (glass.isDark) 0.50f else 0.42f)
            } else {
                Color.Transparent
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 40.dp)
                    .clip(SegmentPillShape14)
                    .background(pillBg)
                    .then(
                        if (selected) Modifier.border(1.dp, pillBorder, SegmentPillShape14)
                        else Modifier
                    )
                    .clickable { onSelect(index) }
                    .then(if (option.testTag != null) Modifier.testTag(option.testTag) else Modifier)
                    .padding(horizontal = 8.dp, vertical = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = option.label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = if (selected) {
                        if (glass.isDark) glass.textPrimary else accentColor
                    } else {
                        glass.textSecondary
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun LiquidOptionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = LocalLiquidGlassColors.current.accentCyan,
    icon: ImageVector? = null,
    testTag: String? = null
) {
    val glass = LocalLiquidGlassColors.current
    val bgColor = if (selected) {
        accentColor.copy(alpha = if (glass.isDark) 0.20f else 0.13f)
    } else {
        glass.fieldSurface
    }
    val borderColor = if (selected) {
        accentColor.copy(alpha = if (glass.isDark) 0.52f else 0.45f)
    } else {
        glass.fieldBorder
    }
    val textColor = if (selected) {
        if (glass.isDark) accentColor else accentColor
    } else {
        glass.textSecondary
    }

    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 38.dp)
            .frostedGlassSurface(
                shape = PillShape50,
                tint = bgColor,
                shadowElevation = 3.dp,
                highlight = borderColor,
                highlightBottom = borderColor.copy(alpha = borderColor.alpha * 0.5f)
            )
            .clickable(onClick = onClick)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .padding(horizontal = 13.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) accentColor else glass.textSecondary,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun LiquidGlassButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    isPrimary: Boolean = true,
    testTag: String? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 11.dp),
    iconSize: Dp = 18.dp,
    iconSpacing: Dp = 7.dp,
    textStyle: TextStyle = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
) {
    val glass = LocalLiquidGlassColors.current
    val bgBrush = remember(isPrimary, enabled, glass) {
        if (isPrimary) {
            Brush.horizontalGradient(
                colors = if (enabled) {
                    listOf(glass.accentCyan, glass.accentViolet)
                } else {
                    listOf(glass.fieldSurface, glass.fieldSurface)
                }
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(glass.fieldSurface, glass.glassSurface)
            )
        }
    }

    val contentColor = if (isPrimary && enabled) {
        glass.onAccent
    } else if (enabled) {
        glass.textPrimary
    } else {
        glass.textSecondary.copy(alpha = 0.5f)
    }

    val borderStroke = remember(isPrimary, enabled, glass) {
        BorderStroke(
            1.dp,
            if (isPrimary && enabled) {
                glass.accentCyan.copy(alpha = if (glass.isDark) 0.55f else 0.40f)
            } else {
                glass.fieldBorder
            }
        )
    }

    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = ButtonShape16,
        color = Color.Transparent,
        border = borderStroke,
        shadowElevation = if (isPrimary && enabled) 6.dp else 3.dp,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
    ) {
        Row(
            modifier = Modifier
                .background(bgBrush)
                .background(
                    Brush.verticalGradient(
                        0f to Color.White.copy(alpha = if (glass.isDark) 0.16f else 0.30f),
                        0.45f to Color.White.copy(alpha = 0f),
                        1f to Color.Black.copy(alpha = if (glass.isDark) 0.08f else 0.03f)
                    )
                )
                .padding(contentPadding),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(iconSize)
                )
                Spacer(modifier = Modifier.width(iconSpacing))
            }
            Text(
                text = text,
                style = textStyle,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun LiquidGlassSnackbar(
    snackbarData: SnackbarData,
    modifier: Modifier = Modifier
) {
    val glass = LocalLiquidGlassColors.current
    Surface(
        modifier = modifier
            .windowInsetsPadding(
                WindowInsets.navigationBars
                    .union(WindowInsets.displayCutout)
                    .only(WindowInsetsSides.Horizontal)
            )
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .fillMaxWidth(),
        shape = SnackbarShape24,
        color = glass.dialogSurface,
        border = BorderStroke(1.dp, glass.glassBorderTop),
        shadowElevation = 12.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 4.dp, height = 22.dp)
                        .clip(PillShape50)
                        .background(glass.accentCyan)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = snackbarData.visuals.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = glass.textPrimary
                )
            }
            snackbarData.visuals.actionLabel?.let { actionLabel ->
                Spacer(modifier = Modifier.width(8.dp))
                TextButton(onClick = { snackbarData.performAction() }) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = glass.accentCyan
                    )
                }
            }
        }
    }
}

data class LiquidNavItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val badgeCount: Int = 0
)

/**
 * Navigasi bawah pill frosted melayang yang menghormati
 * WindowInsets.navigationBars. Tint dock tembus pandang agar konten yang
 * berjalan di belakangnya terlihat samar; label tetap terbaca karena tint
 * gelap/terang palet menjaga kontras teks.
 */
@Composable
fun LiquidGlassBottomBar(
    items: List<LiquidNavItem>,
    selectedRoute: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    reduceEffects: Boolean = false
) {
    val glass = LocalLiquidGlassColors.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val selectedIndex = items.indexOfFirst { it.route == selectedRoute }.coerceAtLeast(0)
    var rowSize by remember { mutableStateOf(IntSize.Zero) }
    // Indeks pratinjau selama jari menempel. Halaman TIDAK pindah sampai
    // jari dilepas (keputusan Far, biar ringan); yang bergerak hanya pill.
    var previewIndex by remember { mutableStateOf<Int?>(null) }
    val pillX = remember { Animatable(0f) }
    val pillScale = remember { Animatable(1f) }
    var pillInitialized by remember { mutableStateOf(false) }
    val spacingPx = with(density) { 4.dp.toPx() }
    val itemWidthPx = if (rowSize.width > 0 && items.isNotEmpty()) {
        (rowSize.width - spacingPx * (items.size - 1)) / items.size
    } else 0f
    // Nilai terbaru untuk gesture: kunci pointerInput dibuat stabil agar
    // perubahan hitungan antrean (identitas items baru) tidak membatalkan
    // drag yang sedang berjalan dan menyangkutkan previewIndex.
    val latestItems by rememberUpdatedState(items)
    val latestSelectedIndex by rememberUpdatedState(selectedIndex)
    val latestItemWidthPx by rememberUpdatedState(itemWidthPx)
    val latestRowSize by rememberUpdatedState(rowSize)
    fun targetX(index: Int) = index * (itemWidthPx + spacingPx)
    fun indexAt(x: Float): Int {
        if (itemWidthPx <= 0f) return selectedIndex
        return ((x + spacingPx / 2f) / (itemWidthPx + spacingPx)).toInt()
            .coerceIn(0, items.lastIndex)
    }

    LaunchedEffect(selectedIndex, rowSize.width) {
        if (itemWidthPx > 0f && previewIndex == null) {
            if (!pillInitialized) {
                pillX.snapTo(targetX(selectedIndex))
                pillInitialized = true
            } else {
                pillX.animateTo(
                    targetX(selectedIndex),
                    tween(durationMillis = 260, easing = FastOutSlowInEasing)
                )
            }
        }
    }

    val barSurfaceModifier = Modifier
        .fillMaxWidth()
        .frostedGlassSurface(
            shape = BottomBarShape32,
            // Kepekatan navigasi bawah 85% (pilihan Far), sama dengan
            // mini player; permukaan glass lain tidak berubah.
            tint = glass.dockSurface.copy(alpha = 0.85f),
            shadowElevation = 16.dp,
            bottomAlphaFactor = 1f,
            reduceEffects = reduceEffects
        )
        .padding(horizontal = 6.dp, vertical = 6.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(
                WindowInsets.navigationBars
                    .union(WindowInsets.displayCutout)
                    .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
            )
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Box(
            modifier = barSurfaceModifier
                .onSizeChanged { rowSize = it }
                .pointerInput(Unit) {
                    fun indexAtLatest(x: Float): Int {
                        val w = latestItemWidthPx
                        if (w <= 0f) return latestSelectedIndex
                        return ((x + spacingPx / 2f) / (w + spacingPx)).toInt()
                            .coerceIn(0, latestItems.lastIndex)
                    }
                    fun targetXLatest(index: Int) =
                        index * (latestItemWidthPx + spacingPx)
                    awaitPointerEventScope {
                        while (true) {
                            val downEvent = awaitPointerEvent()
                            val down = downEvent.changes.firstOrNull { it.pressed }
                                ?: continue
                            var cancelled = false
                            var current = indexAtLatest(down.position.x)
                            previewIndex = current
                            scope.launch { pillScale.animateTo(1.07f, tween(160)) }
                            scope.launch {
                                pillX.snapTo(
                                    (down.position.x - latestItemWidthPx / 2f)
                                        .coerceIn(0f, targetXLatest(latestItems.lastIndex))
                                )
                            }
                            down.consume()
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id }
                                if (change == null) {
                                    cancelled = true
                                    break
                                }
                                if (change.changedToUpIgnoreConsumed()) {
                                    // Lepas di luar kapsul = batal, pill balik.
                                    cancelled = change.position.x < 0f ||
                                        change.position.x > latestRowSize.width ||
                                        change.position.y < 0f ||
                                        change.position.y > latestRowSize.height
                                    break
                                }
                                val idx = indexAtLatest(change.position.x)
                                if (idx != current) {
                                    current = idx
                                    previewIndex = idx
                                    haptic.performHapticFeedback(
                                        HapticFeedbackType.TextHandleMove
                                    )
                                }
                                scope.launch {
                                    pillX.snapTo(
                                        (change.position.x - latestItemWidthPx / 2f)
                                            .coerceIn(0f, targetXLatest(latestItems.lastIndex))
                                    )
                                }
                                change.consume()
                            }
                            previewIndex = null
                            scope.launch {
                                pillScale.animateTo(
                                    1f,
                                    spring(dampingRatio = 0.6f, stiffness = 420f)
                                )
                            }
                            if (!cancelled) {
                                // Satu-satunya titik pindah halaman: jari lepas.
                                onSelect(latestItems[current].route)
                                scope.launch {
                                    pillX.animateTo(
                                        targetXLatest(current),
                                        spring(dampingRatio = 0.72f, stiffness = 380f)
                                    )
                                }
                            } else {
                                scope.launch {
                                    pillX.animateTo(
                                        targetXLatest(latestSelectedIndex),
                                        spring(dampingRatio = 0.72f, stiffness = 380f)
                                    )
                                }
                            }
                        }
                    }
                }
        ) {
            // Pill kapsul yang meluncur mengikuti jari / snap ke tab tujuan.
            if (itemWidthPx > 0f) {
                Box(
                    modifier = Modifier
                        .offset { IntOffset(pillX.value.roundToInt(), 0) }
                        .graphicsLayer { scaleX = pillScale.value }
                        .width(with(density) { itemWidthPx.toDp() })
                        .height(with(density) { rowSize.height.toDp() })
                        .clip(BottomPillShape24)
                        .background(
                            glass.accentCyan.copy(
                                alpha = if (glass.isDark) 0.22f else 0.16f
                            )
                        )
                        .background(
                            Brush.verticalGradient(
                                0f to Color.White.copy(
                                    alpha = if (glass.isDark) 0.14f else 0.30f
                                ),
                                0.5f to Color.White.copy(alpha = 0f)
                            )
                        )
                        .border(
                            1.dp,
                            glass.accentCyan.copy(
                                alpha = if (glass.isDark) 0.45f else 0.36f
                            ),
                            BottomPillShape24
                        )
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEachIndexed { index, item ->
                    val isSelected = index == (previewIndex ?: selectedIndex)
                    val itemTint by animateColorAsState(
                        targetValue = if (isSelected) glass.accentCyan else glass.textSecondary,
                        animationSpec = tween(durationMillis = 220),
                        label = "navIconTint"
                    )
                    val labelColor by animateColorAsState(
                        targetValue = if (isSelected) {
                            if (glass.isDark) glass.textPrimary else glass.accentCyan
                        } else {
                            glass.textSecondary
                        },
                        animationSpec = tween(durationMillis = 220),
                        label = "navLabelColor"
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(BottomPillShape24)
                            .semantics {
                                role = Role.Tab
                                selected = item.route == selectedRoute
                                onClick {
                                    onSelect(item.route)
                                    true
                                }
                            }
                            .testTag("nav_${item.route}")
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isSelected) item.selectedIcon else item.unselectedIcon,
                                    contentDescription = item.label,
                                    tint = itemTint,
                                    modifier = Modifier.size(22.dp)
                                )
                                if (item.badgeCount > 0) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .offset(x = 12.dp, y = (-5).dp)
                                            .clip(PillShape50)
                                            .background(glass.accentViolet)
                                            .border(1.5.dp, glass.dockSurface, PillShape50)
                                            .padding(horizontal = 5.dp, vertical = 1.dp)
                                    ) {
                                        Text(
                                            text = if (item.badgeCount > 99) "99+" else item.badgeCount.toString(),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = Color.White,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = labelColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
