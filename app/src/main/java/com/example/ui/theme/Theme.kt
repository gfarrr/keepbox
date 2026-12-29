package com.example.ui.theme

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

enum class LiquidColorPreset(
    val displayName: String,
    val pairLabel: String,
    val previewPrimary: Color,
    val previewSecondary: Color
) {
    SENJA_CYAN(
        displayName = "Senja Cyan",
        pairLabel = "Cyan • Oranye",
        previewPrimary = Color(0xFF14C8F5),
        previewSecondary = Color(0xFFFF9435)
    ),
    AURORA(
        displayName = "Aurora",
        pairLabel = "Ungu • Hijau",
        previewPrimary = Color(0xFFA78BFA),
        previewSecondary = Color(0xFF34D399)
    ),
    EMERALD_GOLD(
        displayName = "Zamrud",
        pairLabel = "Hijau • Emas",
        previewPrimary = Color(0xFF34D399),
        previewSecondary = Color(0xFFE5B85C)
    ),
    ROSE_VIOLET(
        displayName = "Sakura",
        pairLabel = "Mawar • Ungu",
        previewPrimary = Color(0xFFF48FB1),
        previewSecondary = Color(0xFFA78BFA)
    ),
    SUNSET_AMBER(
        displayName = "Senja",
        pairLabel = "Koral • Berry",
        previewPrimary = Color(0xFFF6995C),
        previewSecondary = Color(0xFFE07A9A)
    ),
    FOREST_TEAL(
        displayName = "Rimba",
        pairLabel = "Toska • Mint",
        previewPrimary = Color(0xFF2DD4BF),
        previewSecondary = Color(0xFF86EFAC)
    ),
    OCEAN_BLUE(
        displayName = "Samudra",
        pairLabel = "Biru • Indigo",
        previewPrimary = Color(0xFF38BDF8),
        previewSecondary = Color(0xFF818CF8)
    ),
    ABU(
        displayName = "Abu",
        pairLabel = "Abu • Perak",
        previewPrimary = Color(0xFFC9CDD3),
        previewSecondary = Color(0xFF8E959E)
    );

    companion object {
        fun fromNameOrDefault(name: String?): LiquidColorPreset {
            return entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: SENJA_CYAN
        }
    }
}

@Immutable
data class LiquidGlassColors(
    val isDark: Boolean,
    val bgTop: Color,
    val bgMiddle: Color,
    val bgBottom: Color,
    val orbCyan: Color,
    val orbViolet: Color,
    val glassSurface: Color,
    val glassSurfaceElevated: Color,
    val glassBorderTop: Color,
    val glassBorderBottom: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accentCyan: Color,
    val accentViolet: Color,
    val statusSuccess: Color,
    val statusWarning: Color,
    val statusError: Color,
    val fieldSurface: Color = if (isDark) Color(0x8C0E1B2D) else Color(0x9ED8DFDC),
    val fieldBorder: Color = if (isDark) Color(0x4793B4D4) else Color(0x59455B66),
    val dockSurface: Color = if (isDark) Color(0xBF0D1829) else Color(0xD9E2E6E2),
    val dialogSurface: Color = if (isDark) Color(0xD9111F34) else Color(0xE0E8EBE7),
    val divider: Color = if (isDark) Color(0x1FD0E4F7) else Color(0x26344955),
    val onAccent: Color = if (isDark) Color(0xFF061523) else Color(0xFFF3F6F5),
    val badgeCloudOnly: Color = if (isDark) Color(0xFF5EEAD4) else Color(0xFF14726A),
    val badgeInfo: Color = if (isDark) Color(0xFF60A5FA) else Color(0xFF23648E),
    // Tema duotone bawaan: tepi kaca cyan kiri / oranye kanan bernapas
    // pelan (rim shimmer). Tema lain false, perilaku lama utuh.
    val edgeShimmer: Boolean = false
)


// ==================== 0. SENJA CYAN (Cyan & Oranye Senja, bawaan) ====================
// Kecerahan tenang mengikuti mockup yang disetujui Far: cyan lembut di
// kiri, oranye senja hangat di kanan, tidak neon.
private val SenjaCyanDarkPalette = LiquidGlassColors(
    isDark = true,
    bgTop = Color(0xFF04101D),
    bgMiddle = Color(0xFF071626),
    bgBottom = Color(0xFF150E13),
    orbCyan = Color(0x5914C8F5),
    orbViolet = Color(0x52FF9435),
    glassSurface = Color(0x8C0D2233),
    glassSurfaceElevated = Color(0xB3133042),
    glassBorderTop = Color(0x8C9FE9FF),
    glassBorderBottom = Color(0x73FF9435),
    textPrimary = Color(0xFFF2F7FA),
    textSecondary = Color(0xFF9FB4C4),
    accentCyan = Color(0xFF14C8F5),
    accentViolet = Color(0xFFFF9435),
    statusSuccess = Color(0xFF34D399),
    statusWarning = Color(0xFFFBBF24),
    statusError = Color(0xFFF87171),
    fieldSurface = Color(0x990C1A26),
    fieldBorder = Color(0x665E9DB8),
    dockSurface = Color(0xBF0B1826),
    dialogSurface = Color(0xD90E1E2C),
    divider = Color(0x1FCFEAF7),
    onAccent = Color(0xFF07131D),
    badgeCloudOnly = Color(0xFF5EEAD4),
    badgeInfo = Color(0xFF38BDF8),
    edgeShimmer = true
)

// Mode terang: perpaduan biru-oranye dihidupkan seperti pill navigasi
// Beranda yang sudah pas menurut Far. Hanya warna yang berubah; efek
// kaca, shimmer, dan rim sama persis, mode gelap tidak disentuh.
private val SenjaCyanLightPalette = LiquidGlassColors(
    isDark = false,
    bgTop = Color(0xFFA8D6EE),
    bgMiddle = Color(0xFFD8E6E2),
    bgBottom = Color(0xFFF4CBA6),
    orbCyan = Color(0x400EA5E9),
    orbViolet = Color(0x38F97316),
    glassSurface = Color(0xA6DCEEF6),
    glassSurfaceElevated = Color(0xBFE8F3F7),
    glassBorderTop = Color(0xB3F4FAFC),
    glassBorderBottom = Color(0x80F97316),
    textPrimary = Color(0xFF1C2A33),
    textSecondary = Color(0xFF3F5A6B),
    accentCyan = Color(0xFF0B93D8),
    accentViolet = Color(0xFFF97316),
    statusSuccess = Color(0xFF1E7047),
    statusWarning = Color(0xFFA65B12),
    statusError = Color(0xFFB33232),
    fieldSurface = Color(0x9ECBE4F0),
    fieldBorder = Color(0x662E7FA8),
    dockSurface = Color(0xD9E0EEF3),
    dialogSurface = Color(0xE0E8F3F7),
    divider = Color(0x26344C59),
    onAccent = Color(0xFFF3F8FA),
    badgeCloudOnly = Color(0xFF14726A),
    badgeInfo = Color(0xFF0B93D8),
    edgeShimmer = true
)

// ==================== 1. AURORA (Ungu & Hijau Mint) ====================
private val AuroraDarkPalette = LiquidGlassColors(
    isDark = true,
    bgTop = Color(0xFF120F21),
    bgMiddle = Color(0xFF131926),
    bgBottom = Color(0xFF0C1818),
    orbCyan = Color(0x24A78BFA),
    orbViolet = Color(0x2034D399),
    glassSurface = Color(0x8C1B1B2E),
    glassSurfaceElevated = Color(0xB322233A),
    glassBorderTop = Color(0x59ECE9FF),
    glassBorderBottom = Color(0x2E34D399),
    textPrimary = Color(0xFFF0EFF8),
    textSecondary = Color(0xFFA7A9C2),
    accentCyan = Color(0xFFA78BFA),
    accentViolet = Color(0xFF34D399),
    statusSuccess = Color(0xFF34D399),
    statusWarning = Color(0xFFFBBF24),
    statusError = Color(0xFFF87171),
    fieldSurface = Color(0x99151526),
    fieldBorder = Color(0x479C98C9),
    dockSurface = Color(0xBF131324),
    dialogSurface = Color(0xD918192C),
    divider = Color(0x1FE0DCFF),
    onAccent = Color(0xFF120E21),
    badgeCloudOnly = Color(0xFF5EEAD4),
    badgeInfo = Color(0xFFA78BFA)
)

private val AuroraLightPalette = LiquidGlassColors(
    isDark = false,
    bgTop = Color(0xFFD5D1DC),
    bgMiddle = Color(0xFFD9DBD6),
    bgBottom = Color(0xFFCAD6D1),
    orbCyan = Color(0x266A48A8),
    orbViolet = Color(0x241B7A5C),
    glassSurface = Color(0xA6E7E4EB),
    glassSurfaceElevated = Color(0xBFECEAEF),
    glassBorderTop = Color(0xB3F4F2F6),
    glassBorderBottom = Color(0x47453F59),
    textPrimary = Color(0xFF231F30),
    textSecondary = Color(0xFF544F66),
    accentCyan = Color(0xFF6A48A8),
    accentViolet = Color(0xFF1B7A5C),
    statusSuccess = Color(0xFF1C734B),
    statusWarning = Color(0xFFA65B12),
    statusError = Color(0xFFB33232),
    fieldSurface = Color(0x9EDAD7E0),
    fieldBorder = Color(0x59554D6B),
    dockSurface = Color(0xD9E4E1E8),
    dialogSurface = Color(0xE0EAE7EE),
    divider = Color(0x263E3852),
    onAccent = Color(0xFFF5F3F8),
    badgeCloudOnly = Color(0xFF15756A),
    badgeInfo = Color(0xFF5E489C)
)

// ==================== 2. ZAMRUD (Hijau & Emas Hangat) ====================
private val EmeraldGoldDarkPalette = LiquidGlassColors(
    isDark = true,
    bgTop = Color(0xFF0C1A15),
    bgMiddle = Color(0xFF10201A),
    bgBottom = Color(0xFF151C13),
    orbCyan = Color(0x2234D399),
    orbViolet = Color(0x1EE5B85C),
    glassSurface = Color(0x8C142720),
    glassSurfaceElevated = Color(0xB31B3229),
    glassBorderTop = Color(0x59E3F7EE),
    glassBorderBottom = Color(0x2EE5B85C),
    textPrimary = Color(0xFFECF5F0),
    textSecondary = Color(0xFF98B5A8),
    accentCyan = Color(0xFF34D399),
    accentViolet = Color(0xFFE5B85C),
    statusSuccess = Color(0xFF4ADE80),
    statusWarning = Color(0xFFFBBF24),
    statusError = Color(0xFFF87171),
    fieldSurface = Color(0x9910201A),
    fieldBorder = Color(0x4786B8A3),
    dockSurface = Color(0xBF0F1E18),
    dialogSurface = Color(0xD914261F),
    divider = Color(0x1FD2F0E2),
    onAccent = Color(0xFF081912),
    badgeCloudOnly = Color(0xFF5EEAD4),
    badgeInfo = Color(0xFF60A5FA)
)

private val EmeraldGoldLightPalette = LiquidGlassColors(
    isDark = false,
    bgTop = Color(0xFFCED8D1),
    bgMiddle = Color(0xFFDADBD0),
    bgBottom = Color(0xFFD0D6CB),
    orbCyan = Color(0x261E734E),
    orbViolet = Color(0x229E6E1F),
    glassSurface = Color(0xA6E4EAE3),
    glassSurfaceElevated = Color(0xBFEAEFE8),
    glassBorderTop = Color(0xB3F2F5F0),
    glassBorderBottom = Color(0x473A5246),
    textPrimary = Color(0xFF1E2D26),
    textSecondary = Color(0xFF4B6056),
    accentCyan = Color(0xFF1E734E),
    accentViolet = Color(0xFF9A6B1E),
    statusSuccess = Color(0xFF1B7246),
    statusWarning = Color(0xFFA65B12),
    statusError = Color(0xFFB33232),
    fieldSurface = Color(0x9ED6DFD6),
    fieldBorder = Color(0x59455E52),
    dockSurface = Color(0xD9E1E7E0),
    dialogSurface = Color(0xE0E8EDE6),
    divider = Color(0x26354C41),
    onAccent = Color(0xFFF4F7F3),
    badgeCloudOnly = Color(0xFF14726A),
    badgeInfo = Color(0xFF23648E)
)

// ==================== 3. SAKURA (Mawar & Ungu) ====================
private val RoseVioletDarkPalette = LiquidGlassColors(
    isDark = true,
    bgTop = Color(0xFF1B101C),
    bgMiddle = Color(0xFF1E1426),
    bgBottom = Color(0xFF141021),
    orbCyan = Color(0x22F48FB1),
    orbViolet = Color(0x20A78BFA),
    glassSurface = Color(0x8C2A1C30),
    glassSurfaceElevated = Color(0xB334223D),
    glassBorderTop = Color(0x59FCE8F3),
    glassBorderBottom = Color(0x2EA78BFA),
    textPrimary = Color(0xFFF7EEF5),
    textSecondary = Color(0xFFBCA0B8),
    accentCyan = Color(0xFFF48FB1),
    accentViolet = Color(0xFFA78BFA),
    statusSuccess = Color(0xFF34D399),
    statusWarning = Color(0xFFFBBF24),
    statusError = Color(0xFFF87171),
    fieldSurface = Color(0x99221628),
    fieldBorder = Color(0x47BF92B8),
    dockSurface = Color(0xBF1F1324),
    dialogSurface = Color(0xD927192E),
    divider = Color(0x1FF5D8EE),
    onAccent = Color(0xFF240B18),
    badgeCloudOnly = Color(0xFF5EEAD4),
    badgeInfo = Color(0xFFA78BFA)
)

private val RoseVioletLightPalette = LiquidGlassColors(
    isDark = false,
    bgTop = Color(0xFFDBD0D7),
    bgMiddle = Color(0xFFDCD6DA),
    bgBottom = Color(0xFFD2CEDB),
    orbCyan = Color(0x24A83B67),
    orbViolet = Color(0x226A4A9C),
    glassSurface = Color(0xA6EAE3E8),
    glassSurfaceElevated = Color(0xBFEFE9ED),
    glassBorderTop = Color(0xB3F6F0F4),
    glassBorderBottom = Color(0x47573D4E),
    textPrimary = Color(0xFF2C1E28),
    textSecondary = Color(0xFF614D5B),
    accentCyan = Color(0xFFA63A66),
    accentViolet = Color(0xFF6A4A9C),
    statusSuccess = Color(0xFF1E7047),
    statusWarning = Color(0xFFA65B12),
    statusError = Color(0xFFB33232),
    fieldSurface = Color(0x9EDFD6DC),
    fieldBorder = Color(0x59664B5E),
    dockSurface = Color(0xD9E7DFE5),
    dialogSurface = Color(0xE0EDE6EB),
    divider = Color(0x2652394A),
    onAccent = Color(0xFFF9F2F6),
    badgeCloudOnly = Color(0xFF14726A),
    badgeInfo = Color(0xFF634894)
)

// ==================== 4. SENJA (Koral & Berry Hangat) ====================
private val SunsetAmberDarkPalette = LiquidGlassColors(
    isDark = true,
    bgTop = Color(0xFF1C1310),
    bgMiddle = Color(0xFF211716),
    bgBottom = Color(0xFF181117),
    orbCyan = Color(0x22F6995C),
    orbViolet = Color(0x1EE07A9A),
    glassSurface = Color(0x8C2B1E1B),
    glassSurfaceElevated = Color(0xB3362622),
    glassBorderTop = Color(0x59FCEEE5),
    glassBorderBottom = Color(0x2EE07A9A),
    textPrimary = Color(0xFFF7EFEA),
    textSecondary = Color(0xFFC2A89D),
    accentCyan = Color(0xFFF6995C),
    accentViolet = Color(0xFFE07A9A),
    statusSuccess = Color(0xFF34D399),
    statusWarning = Color(0xFFFBBF24),
    statusError = Color(0xFFF87171),
    fieldSurface = Color(0x99231816),
    fieldBorder = Color(0x47C49A8A),
    dockSurface = Color(0xBF201513),
    dialogSurface = Color(0xD92A1C19),
    divider = Color(0x1FF5DFD3),
    onAccent = Color(0xFF241106),
    badgeCloudOnly = Color(0xFF5EEAD4),
    badgeInfo = Color(0xFFF6995C)
)

private val SunsetAmberLightPalette = LiquidGlassColors(
    isDark = false,
    bgTop = Color(0xFFDDD3CA),
    bgMiddle = Color(0xFFDFD8D0),
    bgBottom = Color(0xFFD7CECF),
    orbCyan = Color(0x24B24F24),
    orbViolet = Color(0x209A3D64),
    glassSurface = Color(0xA6ECE5DE),
    glassSurfaceElevated = Color(0xBFF0EAE4),
    glassBorderTop = Color(0xB3F7F2EC),
    glassBorderBottom = Color(0x475C443B),
    textPrimary = Color(0xFF2E221D),
    textSecondary = Color(0xFF635048),
    accentCyan = Color(0xFFB24F24),
    accentViolet = Color(0xFF9A3D64),
    statusSuccess = Color(0xFF1E7047),
    statusWarning = Color(0xFFA65B12),
    statusError = Color(0xFFB33232),
    fieldSurface = Color(0x9EE0D7CF),
    fieldBorder = Color(0x596B5247),
    dockSurface = Color(0xD9E8E1DA),
    dialogSurface = Color(0xE0EFE8E1),
    divider = Color(0x26543E35),
    onAccent = Color(0xFFFAF5F0),
    badgeCloudOnly = Color(0xFF14726A),
    badgeInfo = Color(0xFF9C4B2A)
)

// ==================== 5. RIMBA (Toska & Mint) ====================
private val ForestTealDarkPalette = LiquidGlassColors(
    isDark = true,
    bgTop = Color(0xFF0A181A),
    bgMiddle = Color(0xFF0E2020),
    bgBottom = Color(0xFF0C1A15),
    orbCyan = Color(0x222DD4BF),
    orbViolet = Color(0x1E86EFAC),
    glassSurface = Color(0x8C132729),
    glassSurfaceElevated = Color(0xB3193234),
    glassBorderTop = Color(0x59E0FAF7),
    glassBorderBottom = Color(0x2E86EFAC),
    textPrimary = Color(0xFFEAF6F5),
    textSecondary = Color(0xFF93B5B2),
    accentCyan = Color(0xFF2DD4BF),
    accentViolet = Color(0xFF86EFAC),
    statusSuccess = Color(0xFF4ADE80),
    statusWarning = Color(0xFFFBBF24),
    statusError = Color(0xFFF87171),
    fieldSurface = Color(0x990F2022),
    fieldBorder = Color(0x4784B8B5),
    dockSurface = Color(0xBF0D1D1F),
    dialogSurface = Color(0xD9122527),
    divider = Color(0x1FD0F2EE),
    onAccent = Color(0xFF051A18),
    badgeCloudOnly = Color(0xFF5EEAD4),
    badgeInfo = Color(0xFF38BDF8)
)

private val ForestTealLightPalette = LiquidGlassColors(
    isDark = false,
    bgTop = Color(0xFFCCD8D6),
    bgMiddle = Color(0xFFD5DDD7),
    bgBottom = Color(0xFFCBD8D0),
    orbCyan = Color(0x2612736D),
    orbViolet = Color(0x223B7A4B),
    glassSurface = Color(0xA6E3ECEA),
    glassSurfaceElevated = Color(0xBFE8F0ED),
    glassBorderTop = Color(0xB3F0F6F4),
    glassBorderBottom = Color(0x4734524F),
    textPrimary = Color(0xFF1C2E2C),
    textSecondary = Color(0xFF49615E),
    accentCyan = Color(0xFF12736D),
    accentViolet = Color(0xFF3B7A4B),
    statusSuccess = Color(0xFF1E7047),
    statusWarning = Color(0xFFA65B12),
    statusError = Color(0xFFB33232),
    fieldSurface = Color(0x9ED3DFDC),
    fieldBorder = Color(0x59425E5B),
    dockSurface = Color(0xD9E0E9E7),
    dialogSurface = Color(0xE0E6EFED),
    divider = Color(0x26314D4A),
    onAccent = Color(0xFFF2F7F6),
    badgeCloudOnly = Color(0xFF12736D),
    badgeInfo = Color(0xFF23648E)
)

// ==================== 6. SAMUDRA (Biru & Indigo) ====================
private val OceanBlueDarkPalette = LiquidGlassColors(
    isDark = true,
    bgTop = LiquidDeepNavy,
    bgMiddle = LiquidMidnightBlue,
    bgBottom = Color(0xFF09111E),
    orbCyan = Color(0x1E38BDF8),
    orbViolet = Color(0x1A818CF8),
    glassSurface = Color(0x8C152338),
    glassSurfaceElevated = Color(0xB31A2C46),
    glassBorderTop = Color(0x59E2F1FF),
    glassBorderBottom = Color(0x2E38BDF8),
    textPrimary = Color(0xFFEAF1F8),
    textSecondary = Color(0xFF96ADC7),
    accentCyan = LiquidElectricCyan,
    accentViolet = LiquidRoyalViolet,
    statusSuccess = LiquidEmerald,
    statusWarning = LiquidAmber,
    statusError = LiquidCoralRed,
    fieldSurface = Color(0x990F1C2F),
    fieldBorder = Color(0x478EB2D6),
    dockSurface = Color(0xBF0D1829),
    dialogSurface = Color(0xD9111F34),
    divider = Color(0x1FD0E4F7),
    onAccent = Color(0xFF061523),
    badgeCloudOnly = Color(0xFF5EEAD4),
    badgeInfo = Color(0xFF60A5FA)
)

private val OceanBlueLightPalette = LiquidGlassColors(
    isDark = false,
    bgTop = Color(0xFFD0D7D4),
    bgMiddle = Color(0xFFD9DCD6),
    bgBottom = Color(0xFFCCD4D7),
    orbCyan = Color(0x2B1E7584),
    orbViolet = Color(0x2263568F),
    glassSurface = Color(0xA6E5E9E5),
    glassSurfaceElevated = Color(0xBFEBEDE8),
    glassBorderTop = Color(0xB3F2F4F0),
    glassBorderBottom = Color(0x473B505C),
    textPrimary = FrostedInkDark,
    textSecondary = FrostedMutedSlate,
    accentCyan = FrostedPrimaryBlue,
    accentViolet = FrostedSecondaryIndigo,
    statusSuccess = Color(0xFF1E7047),
    statusWarning = Color(0xFFA65B12),
    statusError = Color(0xFFB33232),
    fieldSurface = Color(0x9ED8DFDC),
    fieldBorder = Color(0x59455B66),
    dockSurface = Color(0xD9E2E6E2),
    dialogSurface = Color(0xE0E8EBE7),
    divider = Color(0x26344955),
    onAccent = Color(0xFFF3F6F5),
    badgeCloudOnly = Color(0xFF14726A),
    badgeInfo = Color(0xFF23648E)
)


// ==================== 7. ABU (Abu Netral & Perak) ====================
// Pilihan Far: abu-abu tenang, aksen perak-putih, tanpa warna mencolok.
private val AbuDarkPalette = LiquidGlassColors(
    isDark = true,
    bgTop = Color(0xFF17181A),
    bgMiddle = Color(0xFF1D1E21),
    bgBottom = Color(0xFF121315),
    orbCyan = Color(0x26C9CDD3),
    orbViolet = Color(0x1E8E959E),
    glassSurface = Color(0x8C26282C),
    glassSurfaceElevated = Color(0xB3303237),
    glassBorderTop = Color(0x66F2F3F5),
    glassBorderBottom = Color(0x338E959E),
    textPrimary = Color(0xFFF4F5F6),
    textSecondary = Color(0xFFA9ADB4),
    accentCyan = Color(0xFFD7DADE),
    accentViolet = Color(0xFF9BA1A9),
    statusSuccess = Color(0xFF34D399),
    statusWarning = Color(0xFFFBBF24),
    statusError = Color(0xFFF87171),
    fieldSurface = Color(0x99202225),
    fieldBorder = Color(0x47B9BEC6),
    dockSurface = Color(0xBF1B1C1F),
    dialogSurface = Color(0xD9242529),
    divider = Color(0x1FE8EAED),
    onAccent = Color(0xFF17181A),
    badgeCloudOnly = Color(0xFFC9CDD3),
    badgeInfo = Color(0xFFB9BEC6)
)

private val AbuLightPalette = LiquidGlassColors(
    isDark = false,
    bgTop = Color(0xFFD8D9DB),
    bgMiddle = Color(0xFFE1E2E4),
    bgBottom = Color(0xFFCFCFD2),
    orbCyan = Color(0x245A6068),
    orbViolet = Color(0x1E7A8089),
    glassSurface = Color(0xA6ECEDEF),
    glassSurfaceElevated = Color(0xBFF2F3F4),
    glassBorderTop = Color(0xB3FFFFFF),
    glassBorderBottom = Color(0x475A6068),
    textPrimary = Color(0xFF232528),
    textSecondary = Color(0xFF5A5E64),
    accentCyan = Color(0xFF4A4F56),
    accentViolet = Color(0xFF7A8089),
    statusSuccess = Color(0xFF1E7047),
    statusWarning = Color(0xFFA65B12),
    statusError = Color(0xFFB33232),
    fieldSurface = Color(0x9EDFDFE1),
    fieldBorder = Color(0x595A6068),
    dockSurface = Color(0xD9E7E8EA),
    dialogSurface = Color(0xE0EFEFF0),
    divider = Color(0x263A3D42),
    onAccent = Color(0xFFF5F6F7),
    badgeCloudOnly = Color(0xFF4A4F56),
    badgeInfo = Color(0xFF5A6068)
)

val LocalLiquidGlassColors = staticCompositionLocalOf { SenjaCyanDarkPalette }

/**
 * Fase shimmer tepi bersama 0f..1f dari satu animasi di root tema.
 * Komponen membacanya hanya di fase draw (drawWithCache/Canvas), jadi
 * frame animasi hanya menginvalidasi draw permukaan yang terlihat,
 * tanpa recomposition/layout. Kekuatan 0f berarti shimmer mati.
 */
val LocalEdgeShimmerPhase = staticCompositionLocalOf<State<Float>> { mutableFloatStateOf(0f) }
val LocalEdgeShimmerStrength = staticCompositionLocalOf { 0f }

val LocalLowEndRenderMode = staticCompositionLocalOf { false }

private fun resolveGlassPalette(preset: LiquidColorPreset, useDark: Boolean): LiquidGlassColors {
    return when (preset) {
        LiquidColorPreset.SENJA_CYAN -> if (useDark) SenjaCyanDarkPalette else SenjaCyanLightPalette
        LiquidColorPreset.AURORA -> if (useDark) AuroraDarkPalette else AuroraLightPalette
        LiquidColorPreset.EMERALD_GOLD -> if (useDark) EmeraldGoldDarkPalette else EmeraldGoldLightPalette
        LiquidColorPreset.ROSE_VIOLET -> if (useDark) RoseVioletDarkPalette else RoseVioletLightPalette
        LiquidColorPreset.SUNSET_AMBER -> if (useDark) SunsetAmberDarkPalette else SunsetAmberLightPalette
        LiquidColorPreset.FOREST_TEAL -> if (useDark) ForestTealDarkPalette else ForestTealLightPalette
        LiquidColorPreset.OCEAN_BLUE -> if (useDark) OceanBlueDarkPalette else OceanBlueLightPalette
        LiquidColorPreset.ABU -> if (useDark) AbuDarkPalette else AbuLightPalette
    }
}

/** Palet gelap preset tema untuk widget 2x2 (mengikuti tema app). */
fun widgetThemePalette(presetName: String?): LiquidGlassColors =
    resolveGlassPalette(LiquidColorPreset.fromNameOrDefault(presetName), useDark = true)

private fun buildMaterialColorScheme(glass: LiquidGlassColors): ColorScheme {
    return if (glass.isDark) {
        darkColorScheme(
            primary = glass.accentCyan,
            onPrimary = glass.onAccent,
            primaryContainer = glass.accentCyan.copy(alpha = 0.24f),
            onPrimaryContainer = glass.textPrimary,
            secondary = glass.accentViolet,
            onSecondary = glass.onAccent,
            background = glass.bgTop,
            onBackground = glass.textPrimary,
            surface = glass.bgMiddle,
            onSurface = glass.textPrimary,
            surfaceVariant = glass.glassSurfaceElevated,
            onSurfaceVariant = glass.textSecondary,
            // Permukaan bawaan Material (menu dropdown, dialog, sheet)
            // memakai token frosted yang sama dengan komponen Keepbox,
            // bukan abu solid bawaan skema gelap.
            surfaceContainerLowest = glass.glassSurface,
            surfaceContainerLow = glass.glassSurface,
            surfaceContainer = glass.dockSurface,
            surfaceContainerHigh = glass.dialogSurface,
            surfaceContainerHighest = glass.glassSurfaceElevated,
            outline = glass.fieldBorder,
            outlineVariant = glass.divider,
            error = glass.statusError
        )
    } else {
        lightColorScheme(
            primary = glass.accentCyan,
            onPrimary = glass.onAccent,
            primaryContainer = glass.accentCyan.copy(alpha = 0.18f),
            onPrimaryContainer = glass.textPrimary,
            secondary = glass.accentViolet,
            onSecondary = glass.onAccent,
            background = glass.bgMiddle,
            onBackground = glass.textPrimary,
            surface = glass.dialogSurface,
            onSurface = glass.textPrimary,
            surfaceVariant = glass.fieldSurface,
            onSurfaceVariant = glass.textSecondary,
            surfaceContainerLowest = glass.glassSurface,
            surfaceContainerLow = glass.glassSurface,
            surfaceContainer = glass.dockSurface,
            surfaceContainerHigh = glass.dialogSurface,
            surfaceContainerHighest = glass.glassSurfaceElevated,
            outline = glass.fieldBorder,
            outlineVariant = glass.divider,
            error = glass.statusError
        )
    }
}

@Composable
fun TelegramAutoBackupTheme(
    themeMode: String = "DARK",
    colorPresetName: String = LiquidColorPreset.SENJA_CYAN.name,
    backupActive: Boolean = false,
    isLowEndDevice: Boolean = false,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        "LIGHT" -> false
        "SYSTEM" -> isSystemInDarkTheme()
        else -> true
    }

    val preset = remember(colorPresetName) { LiquidColorPreset.fromNameOrDefault(colorPresetName) }
    val glassColors = remember(preset, useDark) { resolveGlassPalette(preset, useDark) }
    val colorScheme = remember(glassColors) { buildMaterialColorScheme(glassColors) }

    // Satu animasi fase bersama untuk rim shimmer tema Senja Cyan:
    // cahaya berjalan pelan menyusuri tepi kaca ~7 detik (lebih hidup
    // saat backup jalan), tanpa rotasi cepat. Tema lain / mode
    // low-end: kekuatan 0, tidak ada draw ekstra.
    val shimmerStrength = when {
        !glassColors.edgeShimmer || isLowEndDevice -> 0f
        // Mode terang: rim dilembutkan agar tidak terbaca sebagai
        // garis keras di atas kaca nyaris putih.
        !glassColors.isDark && backupActive -> 0.5f
        !glassColors.isDark -> 0.35f
        backupActive -> 1.0f
        else -> 0.85f
    }
    // Transisi tak hingga hanya dibuat saat shimmer benar-benar jalan;
    // kekuatan 0 (tema lain / low-end / Mode Performa) tidak membuang
    // frame GPU untuk animasi yang tidak terlihat.
    val shimmerPhase: State<Float> = if (shimmerStrength > 0f) {
        val shimmerTransition = rememberInfiniteTransition(label = "edgeShimmer")
        shimmerTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = if (backupActive) 4500 else 7000,
                    easing = LinearEasing
                ),
                repeatMode = RepeatMode.Restart
            ),
            label = "edgeShimmerPhase"
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    CompositionLocalProvider(
        LocalLiquidGlassColors provides glassColors,
        LocalLowEndRenderMode provides isLowEndDevice,
        LocalEdgeShimmerPhase provides shimmerPhase,
        LocalEdgeShimmerStrength provides shimmerStrength
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
