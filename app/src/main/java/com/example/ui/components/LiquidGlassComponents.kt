package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.selection.toggleable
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.example.ui.theme.LocalEdgeShimmerPhase
import com.example.ui.theme.LocalEdgeShimmerStrength
import com.example.ui.theme.LocalLiquidGlassColors
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.PI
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
 * Pola feedback tekan bersama Keepbox (inspirasi micro-interaction
 * "9 taps"): ditekan menyusut + glow warna tema, dilepas kembali
 * dengan satu overshoot spring kecil lalu menetap. Tanpa ripple,
 * tanpa geser layout (graphicsLayer saja). Mode Performa/low-end:
 * susut jauh lebih kecil, tanpa glow, tanpa overshoot.
 */
@Composable
fun Modifier.liquidPressFeedback(
    interactionSource: MutableInteractionSource,
    enabled: Boolean = true,
    pressedScale: Float = 0.96f,
    shape: Shape = ButtonShape16,
    glowColor: Color = LocalLiquidGlassColors.current.accentCyan
): Modifier {
    val lowEnd = LocalLowEndRenderMode.current
    val pressed by interactionSource.collectIsPressedAsState()
    val active = pressed && enabled
    val scale by animateFloatAsState(
        targetValue = if (active) {
            if (lowEnd) 1f - (1f - pressedScale) * 0.35f else pressedScale
        } else {
            1f
        },
        animationSpec = spring(
            dampingRatio = if (lowEnd) 1f else 0.55f,
            stiffness = 420f
        ),
        label = "liquidPressScale"
    )
    val glow by animateDpAsState(
        targetValue = if (active && !lowEnd) 12.dp else 0.dp,
        animationSpec = tween(durationMillis = 120),
        label = "liquidPressGlow"
    )
    return this
        .shadow(
            elevation = glow,
            shape = shape,
            clip = false,
            ambientColor = glowColor.copy(alpha = 0.55f),
            spotColor = glowColor.copy(alpha = 0.55f)
        )
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
}

/**
 * Pop ikon sekali saat keadaan berubah (Love terisi, play/pause):
 * membesar cepat lalu spring kembali dengan satu overshoot.
 * Keadaan akhir tetap tampil; render pertama tidak pop.
 */
@Composable
fun Modifier.liquidPopOnChange(key: Any?): Modifier {
    val lowEnd = LocalLowEndRenderMode.current
    val scale = remember { Animatable(1f) }
    var first by remember { mutableStateOf(true) }
    LaunchedEffect(key) {
        if (first) {
            first = false
        } else {
            scale.animateTo(
                targetValue = if (lowEnd) 1.10f else 1.28f,
                animationSpec = tween(durationMillis = 90)
            )
            scale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = if (lowEnd) 1f else 0.45f,
                    stiffness = 380f
                )
            )
        }
    }
    return this.graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
    }
}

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
                // Tema duotone: cyan di kiri, oranye senja di kanan,
                // mengikuti mockup. Tema lain posisi lama.
                val cyanCenter = if (glass.edgeShimmer) {
                    Offset(width * 0.14f, height * 0.24f)
                } else {
                    Offset(width * 0.86f, height * 0.09f)
                }
                val cyanRadius = (width * if (glass.edgeShimmer) 0.88f else 0.72f).coerceAtLeast(1f)
                val cyanOrbBrush = if (lowEndMode) null else {
                    Brush.radialGradient(
                        colors = listOf(
                            glass.orbCyan.copy(
                                alpha = if (glass.edgeShimmer) {
                                    if (glass.isDark) 0.52f else 0.34f
                                } else {
                                    (glass.orbCyan.alpha * 1.6f).coerceAtMost(0.30f)
                                }
                            ),
                            glass.orbCyan.copy(alpha = if (glass.edgeShimmer) 0.16f else 0f),
                            Color.Transparent
                        ),
                        center = cyanCenter,
                        radius = cyanRadius
                    )
                }
                val violetCenter = if (glass.edgeShimmer) {
                    Offset(width * 0.90f, height * 0.26f)
                } else {
                    Offset(width * 0.14f, height * 0.80f)
                }
                val violetRadius = (width * if (glass.edgeShimmer) 0.90f else 0.76f).coerceAtLeast(1f)
                val violetOrbBrush = if (lowEndMode) null else {
                    Brush.radialGradient(
                        colors = listOf(
                            glass.orbViolet.copy(
                                alpha = if (glass.edgeShimmer) {
                                    if (glass.isDark) 0.50f else 0.32f
                                } else {
                                    (glass.orbViolet.alpha * 1.6f).coerceAtMost(0.30f)
                                }
                            ),
                            glass.orbViolet.copy(alpha = if (glass.edgeShimmer) 0.15f else 0f),
                            Color.Transparent
                        ),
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
    reduceEffects: Boolean = false,
    edgeShimmer: Boolean = false
): Modifier {
    val glass = LocalLiquidGlassColors.current
    val lowEndMode = LocalLowEndRenderMode.current
    val shimmerPhase = LocalEdgeShimmerPhase.current
    val shimmerStrength = LocalEdgeShimmerStrength.current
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
            0f to Color.White.copy(alpha = if (glass.isDark) 0.13f else 0.12f),
            (if (glass.isDark) 0.42f else 0.60f) to Color.White.copy(alpha = 0f),
            1f to Color.Black.copy(alpha = if (glass.isDark) 0.10f else 0.01f)
        )
    }
    val borderBrush = remember(highlight, highlightBottom, glass, edgeShimmer) {
        if (edgeShimmer && glass.edgeShimmer) {
            // Rim statis duotone Senja Cyan: tepi kiri cyan, kanan
            // oranye, selalu terlihat seperti mockup; shimmer berjalan
            // di atasnya. Tema lain tidak masuk cabang ini.
            Brush.horizontalGradient(
                colors = listOf(
                    glass.accentCyan.copy(alpha = if (glass.isDark) 0.80f else 0.60f),
                    glass.accentCyan.copy(alpha = if (glass.isDark) 0.28f else 0.22f),
                    glass.accentViolet.copy(alpha = if (glass.isDark) 0.28f else 0.22f),
                    glass.accentViolet.copy(alpha = if (glass.isDark) 0.80f else 0.60f)
                )
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(
                    highlight ?: glass.glassBorderTop,
                    highlightBottom ?: glass.glassBorderBottom
                )
            )
        }
    }
    if (lowEndMode || reduceEffects) {
        return this
            .clip(shape)
            .background(color = tint, shape = shape)
            .border(
                width = borderWidth,
                brush = if (edgeShimmer && glass.edgeShimmer) borderBrush else Brush.verticalGradient(
                    colors = listOf(
                        highlight ?: if (glass.isDark) glass.glassBorderTop else glass.fieldBorder,
                        highlight ?: if (glass.isDark) glass.glassBorderTop else glass.fieldBorder
                    )
                ),
                shape = shape
            )
    }
    val base = this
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
    if (!edgeShimmer || shimmerStrength <= 0f) return base
    // Rim shimmer Senja Cyan: cahaya berjalan pelan menyusuri tepi kaca,
    // cyan dari kiri bertemu oranye di kanan. Fase bersama dibaca hanya
    // di draw phase; brush dibuat ulang di drawWithCache per posisi
    // sapuan (satu gradasi kecil per permukaan terlihat), tanpa
    // recomposition/layout per frame. Kecerahan kalem ala mockup:
    // alpha puncak dibatasi kekuatan tema (siaga 0,45 / aktif 0,70)
    // dikali amplop sinus agar muncul-hilang halus di ujung sapuan.
    val cyan = glass.accentCyan
    val orange = glass.accentViolet
    return base.drawWithCache {
        val outline = shape.createOutline(size, layoutDirection, this)
        val strokeWidth = 2.6.dp.toPx()
        onDrawWithContent {
            drawContent()
            val phase = shimmerPhase.value
            val envelope = sin(phase * PI.toFloat()).coerceIn(0f, 1f)
            if (envelope <= 0.01f) return@onDrawWithContent
            // Jendela cahaya selebar ~55% permukaan berjalan kiri->kanan;
            // di luar jendela tepi kembali ke border dasar yang tenang.
            val sweepWidth = size.width * 0.70f
            val sweepStart = -sweepWidth + phase * (size.width + sweepWidth)
            val rimBrush = Brush.horizontalGradient(
                0f to cyan.copy(alpha = 0f),
                0.35f to cyan.copy(alpha = 1f),
                0.65f to orange.copy(alpha = 1f),
                1f to orange.copy(alpha = 0f),
                startX = sweepStart,
                endX = sweepStart + sweepWidth
            )
            val rimPath = when (outline) {
                is androidx.compose.ui.graphics.Outline.Rectangle -> androidx.compose.ui.graphics.Path().apply { addRect(outline.rect) }
                is androidx.compose.ui.graphics.Outline.Rounded -> androidx.compose.ui.graphics.Path().apply { addRoundRect(outline.roundRect) }
                is androidx.compose.ui.graphics.Outline.Generic -> outline.path
            }
            drawPath(
                path = rimPath,
                brush = rimBrush,
                alpha = shimmerStrength * envelope,
                style = Stroke(width = strokeWidth)
            )
        }
    }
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
        reduceEffects = reduceEffects,
        edgeShimmer = true
    )

    val cardInteraction = remember { MutableInteractionSource() }
    val clickMod = when {
        onClick != null && onLongClick != null -> {
            Modifier.combinedClickable(
                interactionSource = cardInteraction,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick
            )
        }
        onClick != null -> {
            Modifier.clickable(
                interactionSource = cardInteraction,
                indication = null,
                onClick = onClick
            )
        }
        else -> Modifier
    }

    Column(
        modifier = modifier
            .then(
                if (onClick != null) {
                    Modifier.liquidPressFeedback(
                        interactionSource = cardInteraction,
                        pressedScale = 0.985f,
                        shape = shape
                    )
                } else {
                    Modifier
                }
            )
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
            .heightIn(min = if (compact) 26.dp else 30.dp)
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
            val pillBrush = if (selected && glass.edgeShimmer) {
                Brush.horizontalGradient(
                    colors = listOf(
                        glass.accentCyan.copy(alpha = if (glass.isDark) 0.42f else 0.26f),
                        glass.accentViolet.copy(alpha = if (glass.isDark) 0.42f else 0.26f)
                    )
                )
            } else {
                null
            }
            val pillBorder = if (selected) {
                accentColor.copy(alpha = if (glass.isDark) 0.50f else 0.42f)
            } else {
                Color.Transparent
            }

            val segmentInteraction = remember(option.testTag, option.label) { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .liquidPressFeedback(
                        interactionSource = segmentInteraction,
                        pressedScale = 0.94f,
                        shape = SegmentPillShape14,
                        glowColor = accentColor
                    )
                    .defaultMinSize(minHeight = 40.dp)
                    .clip(SegmentPillShape14)
                    .then(
                        if (pillBrush != null) Modifier.background(pillBrush)
                        else Modifier.background(pillBg)
                    )
                    .then(
                        if (selected) Modifier.border(1.dp, pillBorder, SegmentPillShape14)
                        else Modifier
                    )
                    .clickable(interactionSource = segmentInteraction, indication = null) { onSelect(index) }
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

    val chipInteraction = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .liquidPressFeedback(
                interactionSource = chipInteraction,
                pressedScale = 0.94f,
                shape = PillShape50,
                glowColor = accentColor
            )
            .defaultMinSize(minHeight = 38.dp)
            .frostedGlassSurface(
                shape = PillShape50,
                tint = bgColor,
                shadowElevation = 3.dp,
                highlight = borderColor,
                highlightBottom = borderColor.copy(alpha = borderColor.alpha * 0.5f)
            )
            .clickable(
                interactionSource = chipInteraction,
                indication = null,
                onClick = onClick
            )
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
    textStyle: TextStyle = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
    isLoading: Boolean = false
) {
    val glass = LocalLiquidGlassColors.current
    val shimmerPhase = LocalEdgeShimmerPhase.current
    val shimmerStrength = LocalEdgeShimmerStrength.current
    val bgBrush = remember(isPrimary, enabled, glass) {
        if (isPrimary) {
            Brush.horizontalGradient(
                colors = if (enabled && glass.edgeShimmer) {
                    listOf(
                        glass.accentCyan,
                        lerp(glass.accentCyan, glass.accentViolet, 0.5f),
                        glass.accentViolet
                    )
                } else if (enabled) {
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
                glass.accentCyan.copy(alpha = if (glass.isDark) 0.85f else 0.55f)
            } else {
                glass.fieldBorder
            }
        )
    }

    val buttonInteraction = remember { MutableInteractionSource() }
    Surface(
        shape = ButtonShape16,
        color = Color.Transparent,
        border = borderStroke,
        // Tombol sekunder mode terang tanpa bayangan Surface: bayangannya
        // terlihat menembus latar tembus pandang dan terbaca sebagai
        // pita pucat di tengah tombol. Mode gelap tidak berubah.
        shadowElevation = if (isPrimary && enabled) {
            6.dp
        } else if (!isPrimary && !glass.isDark) {
            0.dp
        } else {
            3.dp
        },
        modifier = modifier
            .liquidPressFeedback(
                interactionSource = buttonInteraction,
                enabled = enabled,
                pressedScale = 0.96f,
                shape = ButtonShape16
            )
            .minimumInteractiveComponentSize()
            .then(
                if (isPrimary && enabled && glass.edgeShimmer) {
                    Modifier.shadow(
                        elevation = 12.dp,
                        shape = ButtonShape16,
                        clip = false,
                        ambientColor = glass.accentCyan.copy(alpha = 0.45f),
                        spotColor = glass.accentViolet.copy(alpha = 0.45f)
                    )
                } else Modifier
            )
            .clip(ButtonShape16)
            .clickable(
                interactionSource = buttonInteraction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            )
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
    ) {
        Row(
            modifier = Modifier
                .background(bgBrush)
                .background(
                    Brush.verticalGradient(
                        0f to Color.White.copy(alpha = if (glass.isDark) 0.16f else 0.10f),
                        (if (glass.isDark) 0.45f else 0.60f) to Color.White.copy(alpha = 0f),
                        1f to Color.Black.copy(alpha = if (glass.isDark) 0.08f else 0.01f)
                    )
                )
                .then(
                    // Kilau lewat sesekali di tombol primer tema Senja
                    // Cyan, sefase sapuan rim; draw-phase saja.
                    if (isPrimary && enabled && shimmerStrength > 0f) {
                        Modifier.drawWithCache {
                            onDrawWithContent {
                                drawContent()
                                val phase = shimmerPhase.value
                                val envelope = sin(phase * PI.toFloat()).coerceIn(0f, 1f)
                                if (envelope > 0.01f) {
                                    val bandWidth = size.width * 0.45f
                                    val bandStart = -bandWidth + phase * (size.width + bandWidth)
                                    drawRect(
                                        brush = Brush.horizontalGradient(
                                            0f to Color.White.copy(alpha = 0f),
                                            0.5f to Color.White.copy(alpha = 0.24f),
                                            1f to Color.White.copy(alpha = 0f),
                                            startX = bandStart,
                                            endX = bandStart + bandWidth
                                        ),
                                        alpha = envelope
                                    )
                                }
                            }
                        }
                    } else {
                        Modifier
                    }
                )
                .padding(contentPadding),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    color = contentColor,
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(iconSpacing))
            } else if (icon != null) {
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


/**
 * Switch kaca Keepbox. Track ON tema Senja Cyan gradasi cyan->oranye
 * seperti mockup (Switch Material hanya bisa warna solid); tema lain
 * track solid aksen seperti sebelumnya. Semantik Role.Switch utuh.
 */
@Composable
fun LiquidGlassSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val glass = LocalLiquidGlassColors.current
    val switchInteraction = remember { MutableInteractionSource() }
    val switchPressed by switchInteraction.collectIsPressedAsState()
    val lowEndSwitch = LocalLowEndRenderMode.current
    // Knob meregang saat ditekan/meluncur lalu membulat lagi menetap
    // (prinsip toggle di reel). Mode Performa: regangan jauh lebih kecil.
    val thumbWidth by animateDpAsState(
        targetValue = if (switchPressed && enabled) {
            if (lowEndSwitch) 26.dp else 30.dp
        } else {
            24.dp
        },
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 380f),
        label = "switchThumbStretch"
    )
    val thumbOffset by animateDpAsState(
        targetValue = when {
            checked && switchPressed && enabled && !lowEndSwitch -> 18.dp
            checked && switchPressed && enabled -> 22.dp
            checked -> 24.dp
            else -> 4.dp
        },
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 320f),
        label = "switchThumb"
    )
    val trackBrush = remember(checked, enabled, glass) {
        when {
            checked && glass.edgeShimmer -> Brush.horizontalGradient(
                colors = listOf(glass.accentCyan, glass.accentViolet)
            )
            checked -> Brush.horizontalGradient(
                colors = listOf(glass.accentCyan, glass.accentCyan)
            )
            else -> Brush.horizontalGradient(
                colors = listOf(glass.fieldSurface, glass.fieldSurface)
            )
        }
    }
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(width = 52.dp, height = 32.dp)
            .clip(PillShape50)
            .background(trackBrush)
            .border(
                width = 1.dp,
                brush = if (checked && glass.edgeShimmer) {
                    Brush.horizontalGradient(
                        colors = listOf(
                            glass.accentCyan.copy(alpha = 0.9f),
                            glass.accentViolet.copy(alpha = 0.9f)
                        )
                    )
                } else {
                    Brush.horizontalGradient(
                        colors = listOf(
                            if (checked) glass.accentCyan else glass.fieldBorder,
                            if (checked) glass.accentCyan else glass.fieldBorder
                        )
                    )
                },
                shape = PillShape50
            )
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                interactionSource = switchInteraction,
                indication = null,
                onValueChange = onCheckedChange
            ),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(width = thumbWidth, height = 24.dp)
                .shadow(elevation = 3.dp, shape = CircleShape, clip = false)
                .clip(CircleShape)
                .background(
                    if (checked) {
                        if (glass.edgeShimmer) {
                            // Knob putih di mode terang agar tidak berat di
                            // atas track gradasi; gelap tetap navy.
                            if (glass.isDark) Color(0xFF0A1B29) else Color.White
                        } else {
                            glass.onAccent
                        }
                    } else {
                        if (glass.isDark) glass.textSecondary else Color.White
                    }
                )
        )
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
    val selectedIndex = items.indexOfFirst { it.route == selectedRoute }.coerceAtLeast(0)
    var rowSize by remember { mutableStateOf(IntSize.Zero) }
    // Pola BitChord (source dari Far): pill tidak pernah nempel ke jari.
    // Jari hanya menggeser target, pill mengejar target dengan pegas,
    // jadi tap berulang meluncur dan geser cepat tidak mental.
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var previewIndex by remember { mutableStateOf<Int?>(null) }
    var lastHapticTab by remember { mutableIntStateOf(selectedIndex) }
    val spacingPx = with(density) { 4.dp.toPx() }
    val itemWidthPx = if (rowSize.width > 0 && items.isNotEmpty()) {
        (rowSize.width - spacingPx * (items.size - 1)) / items.size
    } else 0f
    val stepPx = itemWidthPx + spacingPx
    val latestItems by rememberUpdatedState(items)
    val latestSelectedIndex by rememberUpdatedState(selectedIndex)
    val latestStepPx by rememberUpdatedState(stepPx)
    val latestOnSelect by rememberUpdatedState(onSelect)

    val pillTargetPx = if (stepPx > 0f) selectedIndex * stepPx + dragOffset else 0f
    val animatedPillOffset by animateFloatAsState(
        targetValue = pillTargetPx,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 320f),
        label = "pillOffset"
    )
    // Ketertinggalan pill dari targetnya menggerakkan stretch cair:
    // terlebar di tengah perjalanan, normal lagi saat tiba.
    val lag = if (stepPx > 0f) {
        (kotlin.math.abs(pillTargetPx - animatedPillOffset) / stepPx).coerceIn(0f, 1f)
    } else 0f

    LaunchedEffect(selectedIndex) {
        dragOffset = 0f
        previewIndex = null
        lastHapticTab = selectedIndex
    }

    val barSurfaceModifier = Modifier
        .fillMaxWidth()
        .frostedGlassSurface(
            shape = BottomBarShape32,
            tint = glass.dockSurface.copy(alpha = 0.85f),
            shadowElevation = 16.dp,
            bottomAlphaFactor = 1f,
            reduceEffects = reduceEffects,
            edgeShimmer = true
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
        Box(modifier = barSurfaceModifier.onSizeChanged { rowSize = it }) {
            if (itemWidthPx > 0f) {
                Box(
                    modifier = Modifier
                        .width(with(density) { itemWidthPx.toDp() })
                        .height(with(density) { rowSize.height.toDp() })
                        .graphicsLayer {
                            translationX = animatedPillOffset
                            scaleX = 1f + lag * 0.16f
                            scaleY = 1f - lag * 0.16f * 0.5f
                        }
                        .clip(BottomPillShape24)
                        .background(
                            if (glass.edgeShimmer) {
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        glass.accentCyan.copy(alpha = if (glass.isDark) 0.45f else 0.28f),
                                        glass.accentViolet.copy(alpha = if (glass.isDark) 0.45f else 0.28f)
                                    )
                                )
                            } else {
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        glass.accentCyan.copy(alpha = if (glass.isDark) 0.22f else 0.16f),
                                        glass.accentCyan.copy(alpha = if (glass.isDark) 0.22f else 0.16f)
                                    )
                                )
                            }
                        )
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.White.copy(
                                        alpha = if (glass.isDark) 0.14f else 0.10f
                                    ),
                                    Color.Transparent
                                )
                            )
                        )
                        .border(
                            1.dp,
                            if (glass.edgeShimmer) {
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        glass.accentCyan.copy(alpha = if (glass.isDark) 0.90f else 0.65f),
                                        glass.accentViolet.copy(alpha = if (glass.isDark) 0.90f else 0.65f)
                                    )
                                )
                            } else {
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        glass.accentCyan.copy(alpha = if (glass.isDark) 0.45f else 0.36f),
                                        glass.accentCyan.copy(alpha = if (glass.isDark) 0.45f else 0.36f)
                                    )
                                )
                            },
                            BottomPillShape24
                        )
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        var totalDrag = 0f
                        var dragStartIndex = latestSelectedIndex
                        detectHorizontalDragGestures(
                            onDragStart = {
                                totalDrag = 0f
                                dragStartIndex = latestSelectedIndex
                            },
                            onDragCancel = {
                                dragOffset = 0f
                                previewIndex = null
                            },
                            onDragEnd = {
                                val step = latestStepPx
                                if (step > 0f) {
                                    val newIndex = (dragStartIndex + totalDrag / step)
                                        .coerceIn(0f, latestItems.lastIndex.toFloat())
                                        .roundToInt()
                                    if (newIndex != latestSelectedIndex) {
                                        latestOnSelect(latestItems[newIndex].route)
                                    }
                                }
                                // Halaman pindah hanya di sini, saat jari lepas.
                                dragOffset = 0f
                                previewIndex = null
                            },
                            onHorizontalDrag = { _, delta ->
                                val step = latestStepPx
                                if (step <= 0f) return@detectHorizontalDragGestures
                                totalDrag += delta
                                val absolute = (dragStartIndex + totalDrag / step)
                                    .coerceIn(0f, latestItems.lastIndex.toFloat())
                                dragOffset = absolute * step -
                                    latestSelectedIndex * step
                                val approx = absolute.roundToInt()
                                previewIndex = approx
                                if (approx != lastHapticTab) {
                                    haptic.performHapticFeedback(
                                        HapticFeedbackType.TextHandleMove
                                    )
                                    lastHapticTab = approx
                                }
                            }
                        )
                    },
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEachIndexed { index, item ->
                    val isSelected = index == (previewIndex ?: selectedIndex)
                    val itemTint by animateColorAsState(
                        targetValue = if (isSelected) glass.accentCyan else glass.textSecondary,
                        animationSpec = tween(durationMillis = 200),
                        label = "navIconTint"
                    )
                    val labelColor by animateColorAsState(
                        targetValue = if (isSelected) {
                            if (glass.isDark) glass.textPrimary else glass.accentCyan
                        } else {
                            glass.textSecondary
                        },
                        animationSpec = tween(durationMillis = 200),
                        label = "navLabelColor"
                    )
                    val iconScale by animateFloatAsState(
                        targetValue = if (isSelected) 1.08f else 1f,
                        animationSpec = spring(dampingRatio = 0.72f, stiffness = 320f),
                        label = "navIconScale"
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(BottomPillShape24)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onSelect(item.route) }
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
                                    modifier = Modifier
                                        .size(22.dp)
                                        .graphicsLayer {
                                            scaleX = iconScale
                                            scaleY = iconScale
                                        }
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
