package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.SystemClock

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PersonPin
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.ServiceLocator
import com.example.backup.BackupAndRestoreOrchestrator
import com.example.backup.UniversalFileFormatResolver
import com.example.backup.UniversalFormatFamily
import com.example.backup.CatalogImportPreview
import com.example.data.db.BackupItemEntity
import com.example.data.db.DeletedTombstoneEntity
import com.example.data.db.collectionItemKey
import com.example.data.db.MonitoredFolderEntity
import com.example.data.prefs.AutoClearCacheInterval
import com.example.data.prefs.BackupSettingsState
import com.example.data.prefs.NetworkPolicyMode
import com.example.data.prefs.UploadSpeedMode
import com.example.security.BotConfigStatus
import com.example.security.HiddenFilesPinManager
import com.example.ui.BotConnectionSummary
import com.example.ui.BotFormInputState
import com.example.ui.components.LiquidGlassButton
import com.example.ui.components.LiquidGlassSwitch
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidHorizontalChipRow
import com.example.ui.components.LiquidOptionChip
import com.example.ui.components.LiquidSectionHeader
import com.example.ui.components.LiquidSegmentOption
import com.example.ui.components.LiquidSegmentedBar
import com.example.ui.components.LiquidStatusPill
import com.example.ui.components.frostedGlassSurface
import com.example.ui.theme.LiquidColorPreset
import com.example.ui.theme.LocalLiquidGlassColors
import com.example.ui.theme.LocalLowEndRenderMode
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlin.math.roundToInt

private val OptionTileShape14 = RoundedCornerShape(14.dp)
private val CalloutShape14 = RoundedCornerShape(14.dp)
private val TextFieldShape16 = RoundedCornerShape(16.dp)

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: BackupSettingsState,
    backupBot: BotConnectionSummary,
    loggingBot: BotConnectionSummary,
    backupBotForm: BotFormInputState,
    loggingBotForm: BotFormInputState,
    monitoredFolders: List<MonitoredFolderEntity>,
    onBackupBotTokenChange: (String) -> Unit,
    onBackupBotTargetIdChange: (String) -> Unit,
    onTestBackupBotConnection: () -> Unit,
    onVerifyBackupBotTarget: () -> Unit,
    onOpenBackupBotPairingPin: () -> Unit,
    onLoggingBotTokenChange: (String) -> Unit,
    onLoggingBotGroupIdChange: (String) -> Unit,
    onTestLoggingBotConnection: () -> Unit,
    onSendTestLogToGroup: () -> Unit,
    onDisconnectBot: (Boolean) -> Unit,
    notificationBot: BotConnectionSummary? = null,
    notificationBotForm: BotFormInputState = BotFormInputState(),
    onNotificationBotTokenChange: (String) -> Unit = {},
    onNotificationBotTargetIdChange: (String) -> Unit = {},
    onTestNotificationBotConnection: () -> Unit = {},
    onVerifyNotificationBotTarget: () -> Unit = {},
    onDisconnectNotificationBot: () -> Unit = {},
    onOpenNotificationForwarding: () -> Unit = {},
    onToggleAutoBackup: (Boolean) -> Unit,
    onToggleStandby24x7: (Boolean) -> Unit = {},
    isBatteryOptimized: Boolean = false,
    onRequestBatteryUnrestricted: () -> Unit = {},
    onToggleCategories: (Boolean?, Boolean?, Boolean?) -> Unit,
    onSelectNetworkPolicy: (NetworkPolicyMode) -> Unit,
    onSelectUploadSpeedMode: (UploadSpeedMode) -> Unit = {},
    onSelectMaxConcurrentUploads: (Int) -> Unit = {},
    onUpdateConstraints: (Boolean?, Boolean?, Boolean?) -> Unit,
    onToggleForwardLogs: (Boolean) -> Unit,
    onChangeChunkSizeMiB: (Int) -> Unit,
    onAddSafFolder: () -> Unit,
    onReplaceSafFolder: (Long) -> Unit = {},
    onRemoveSafFolder: (Long) -> Unit,
    onExportCatalog: (includeApiKeys: Boolean, includeBotTokens: Boolean) -> Unit,
    onImportCatalog: () -> Unit,
    catalogImportPreview: CatalogImportPreview? = null,
    onConfirmCatalogImport: (exactRestore: Boolean, keepCurrentConfig: Boolean) -> Unit = { _, _ -> },
    onDismissCatalogImportPreview: () -> Unit = {},
    deletedArchive: List<DeletedTombstoneEntity> = emptyList(),
    onReviveDeletedFile: (String) -> Unit = {},
    onRemoveDeletedArchive: (String) -> Unit = {},
    onSendSnapshotToTelegram: () -> Unit,
    onChangeThemeMode: (String) -> Unit,
    onChangeThemeColorPreset: (String) -> Unit = {},
    onChangePerformanceMode: (Boolean) -> Unit = {},
    onChangeEqSettings: (Boolean, String, List<Int>) -> Unit = { _, _, _ -> },
    onChangeEqBassBoost: (Int) -> Unit = {},
    onChangeEqTrebleBoost: (Int) -> Unit = {},
    onChangeEqPreampGain: (Int) -> Unit = {},
    onChangeAppLanguage: (String) -> Unit = {},
    onChangeCollectionHiddenMenus: (Set<String>) -> Unit = {},
    onChangeLyricsTargetLanguage: (String) -> Unit = {},
    lyricsAiProvidersWithKey: Set<String> = emptySet(),
    onChangeLyricsTranslationSource: (String) -> Unit = {},
    onChangeLyricsAiProvider: (String) -> Unit = {},
    onChangeLyricsAiModel: (String) -> Unit = {},
    onChangeLyricsAiBaseUrl: (String) -> Unit = {},
    onChangeLyricsAiTemperature: (Float) -> Unit = {},
    onChangeLyricsAiCustomInstruction: (String) -> Unit = {},
    onSaveLyricsAiApiKey: (String, String) -> Unit = { _, _ -> },
    onClearLyricsAiApiKey: (String) -> Unit = {},
    hiddenItems: List<BackupItemEntity> = emptyList(),
    hiddenFavoriteItemKeys: Set<String> = emptySet(),
    onOpenHiddenFiles: () -> Unit = {},
    onHiddenItemClick: (BackupItemEntity) -> Unit = {},
    onUnhideItem: (BackupItemEntity) -> Unit = {},
    onToggleHiddenFavorite: (BackupItemEntity) -> Unit = {},
    onViewHiddenDetail: (BackupItemEntity) -> Unit = {},
    onDeleteHiddenItem: (BackupItemEntity) -> Unit = {},
    previewCacheSizeBytes: Long = 0L,
    onClearPreviewCacheNow: () -> Unit = {},
    lyricsTranslationCacheSizeBytes: Long = 0L,
    onClearLyricsTranslationCacheNow: () -> Unit = {},
    coverCacheSizeBytes: Long = 0L,
    onClearCoverCacheNow: () -> Unit = {},
    onSelectAutoClearCacheInterval: (AutoClearCacheInterval) -> Unit = {},
    bottomContentPadding: Dp = 115.dp,
    isActive: Boolean = true
) {
    val glass = LocalLiquidGlassColors.current
    val inputColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = glass.accentCyan,
        unfocusedBorderColor = glass.fieldBorder,
        focusedContainerColor = glass.fieldSurface,
        unfocusedContainerColor = glass.fieldSurface,
        focusedTextColor = glass.textPrimary,
        unfocusedTextColor = glass.textPrimary,
        focusedLabelColor = glass.accentCyan,
        unfocusedLabelColor = glass.textSecondary,
        focusedPlaceholderColor = glass.textSecondary,
        unfocusedPlaceholderColor = glass.textSecondary,
        cursorColor = glass.accentCyan
    )

    // Menu ringkas berkelompok: hanya daftar menu ATAU satu sub-halaman
    // yang dikomposisi pada satu waktu agar tetap ringan di perangkat lama.
    // Seluruh state formulir/pengaturan tetap di-hoist dari pemanggil dan
    // isi tiap kartu sub-halaman sama persis seperti tampilan lama.
    // Sengaja remember (bukan rememberSaveable), mengikuti pola sub-layar
    // notifikasi: setelah proses mati pengguna kembali ke daftar menu.
    var selectedCategory by remember { mutableStateOf<SettingsCategory?>(null) }

    // PIN File Tersembunyi (beta.3): state sesi hanya di memori layar ini.
    // Keluar sub-halaman, pindah tab, atau aplikasi ke latar = terkunci lagi.
    val pinContext = LocalContext.current
    val pinManager = remember {
        val locator = ServiceLocator.getInstance(pinContext.applicationContext)
        HiddenFilesPinManager(locator.tokenStore, locator.backupClient)
    }
    var pinEnabled by remember { mutableStateOf(pinManager.isPinEnabled()) }
    var vaultUnlocked by remember { mutableStateOf(false) }
    // Tab brankas Foto/Video/Musik/File (beta.10): hanya state sesi,
    // hitungan hanya tampil di dalam brankas yang sudah terbuka.
    var hiddenVaultTab by remember { mutableStateOf(HiddenVaultTab.PHOTO) }
    val hiddenItemsByTab = remember(hiddenItems) {
        hiddenItems.groupBy { hiddenVaultTabOf(it.category, it.displayName, it.mimeType) }
    }
    LaunchedEffect(vaultUnlocked, hiddenItemsByTab) {
        if (vaultUnlocked && hiddenItemsByTab[hiddenVaultTab].isNullOrEmpty()) {
            HiddenVaultTab.entries.firstOrNull { !hiddenItemsByTab[it].isNullOrEmpty() }
                ?.let { hiddenVaultTab = it }
        }
    }
    var pinMode by remember { mutableStateOf(HiddenPinMode.NONE) }
    var otpPurpose by remember { mutableStateOf(HiddenOtpPurpose.UNLOCK) }
    // Digit kode yang sudah diketik di-hoist ke sini (hanya memori, tidak
    // pernah disimpan ke disk/bundle) agar pindah ke Telegram untuk
    // melihat kode tidak menghapus ketikan saat kembali.
    var otpEntered by remember { mutableStateOf("") }
    var otpRecoveryDismissed by remember { mutableStateOf(false) }
    var pendingNewPin by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }
    var pinBusy by remember { mutableStateOf(false) }
    // Epoch sesi PIN: naik setiap relock (pindah tab/kategori, ON_STOP).
    // Transisi sukses async hanya sah bila epoch-nya masih sama, jadi
    // morph 700ms tidak bisa membuka brankas setelah pengguna pergi.
    var pinSessionEpoch by remember { mutableStateOf(0) }
    var showPinActivationWarnings by remember { mutableStateOf(false) }
    val pinScope = rememberCoroutineScope()
    // Transisi buka brankas hanya sah selagi aplikasi di depan;
    // relock latar belakang tidak boleh dibatalkan penyelesaian async.
    fun pinForeground(): Boolean =
        (pinContext as? androidx.activity.ComponentActivity)?.lifecycle
            ?.currentState
            ?.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED) == true
    LaunchedEffect(selectedCategory, isActive) {
        pinEnabled = pinManager.isPinEnabled()
        if (selectedCategory != SettingsCategory.HIDDEN_FILES || !isActive) {
            pinSessionEpoch++
            vaultUnlocked = false
            pendingNewPin = ""
            // Pengecualian relock: pemulihan OTP yang kodenya masih
            // berlaku dipertahankan (layar + digit), karena pengguna
            // memang harus pindah ke Telegram untuk membaca kode.
            // Brankas tetap terkunci dan kode tetap wajib diverifikasi.
            val keepOtpRecovery = pinMode == HiddenPinMode.OTP &&
                (pinBusy || pinManager.otpRemainingMs() > 0L)
            if (!keepOtpRecovery) {
                pinMode = HiddenPinMode.NONE
                otpEntered = ""
                pinError = null
            }
        } else if (
            pinEnabled && !vaultUnlocked && pinMode == HiddenPinMode.NONE &&
            !otpRecoveryDismissed && pinManager.otpRemainingMs() > 0L
        ) {
            // Proses sempat mati saat pengguna di Telegram: kembali ke
            // layar kode (bukan PIN) selama kode masih berlaku. Digit
            // yang sempat diketik tidak disimpan demi keamanan.
            otpPurpose = HiddenOtpPurpose.UNLOCK
            pinMode = HiddenPinMode.OTP
        } else if (
            pinMode == HiddenPinMode.OTP && !pinBusy &&
            pinManager.otpRemainingMs() <= 0L && otpEntered.isNotEmpty()
        ) {
            // Kode kedaluwarsa selama pengguna pergi: kembali ke PIN
            // dengan penjelasan, jangan diam-diam mengganti layar.
            pinMode = HiddenPinMode.NONE
            otpEntered = ""
            pinError = com.example.ui.tr(
                "Kode Telegram sudah tidak aktif/kedaluwarsa. Tekan Lupa PIN untuk minta kode baru.",
                "The Telegram code is no longer active or has expired. Tap Forgot PIN to request a new one."
            )
        }
    }
    val currentPinMode by rememberUpdatedState(pinMode)
    val currentPinBusy by rememberUpdatedState(pinBusy)
    DisposableEffect(pinContext) {
        val activity = pinContext as? androidx.activity.ComponentActivity
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_STOP -> {
                    pinSessionEpoch++
                    vaultUnlocked = false
                    pendingNewPin = ""
                    // Jangan relock ke PIN di tengah pemulihan OTP aktif:
                    // pengguna sedang membuka Telegram untuk membaca kode.
                    val keepOtpRecovery = currentPinMode == HiddenPinMode.OTP &&
                        (currentPinBusy || pinManager.otpRemainingMs() > 0L)
                    if (!keepOtpRecovery) {
                        pinMode = HiddenPinMode.NONE
                        otpEntered = ""
                        pinError = null
                    }
                }
                androidx.lifecycle.Lifecycle.Event.ON_START -> {
                    pinEnabled = pinManager.isPinEnabled()
                    if (
                        currentPinMode == HiddenPinMode.OTP && !currentPinBusy &&
                        pinManager.otpRemainingMs() <= 0L
                    ) {
                        pinMode = HiddenPinMode.NONE
                        otpEntered = ""
                        pinError = com.example.ui.tr(
                            "Kode Telegram sudah tidak aktif/kedaluwarsa. Tekan Lupa PIN untuk minta kode baru.",
                            "The Telegram code is no longer active or has expired. Tap Forgot PIN to request a new one."
                        )
                    }
                }
                else -> Unit
            }
        }
        activity?.lifecycle?.addObserver(observer)
        onDispose { activity?.lifecycle?.removeObserver(observer) }
    }
    // FLAG_SECURE hanya di layar PIN/brankas saat PIN aktif.
    DisposableEffect(pinEnabled, pinMode, selectedCategory, isActive) {
        val window = (pinContext as? android.app.Activity)?.window
        val secure = (pinEnabled || pinMode != HiddenPinMode.NONE) &&
            selectedCategory == SettingsCategory.HIDDEN_FILES && isActive
        if (secure) {
            window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        }
        onDispose {
            if (secure) {
                window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
    }
    // Dialog opsi ekspor indeks lengkap + konfirmasi impor.
    var showCatalogExportOptions by remember { mutableStateOf(false) }
    var archivePendingRemoval by remember { mutableStateOf<DeletedTombstoneEntity?>(null) }
    var exportIncludeApiKeys by remember { mutableStateOf(false) }
    var exportIncludeBotTokens by remember { mutableStateOf(false) }
    var importExactRestore by remember { mutableStateOf(false) }
    var importKeepCurrentConfig by remember { mutableStateOf(true) }
    // Bot Notifikasi bersifat opsional; bila konfigurasinya hilang saat
    // sub-halamannya terbuka, kembali ke daftar menu.
    val openCategory = selectedCategory?.takeUnless {
        it == SettingsCategory.NOTIFICATION_BOT && notificationBot == null
    }
    val menuListState = rememberLazyListState()

    // Back dari sub-halaman kembali ke menu. Hanya saat tab ini aktif:
    // tab yang pernah dibuka tetap terkomposisi di CachedTabHost, jadi
    // tanpa isActive handler ini akan merebut tombol Back di tab lain.
    BackHandler(enabled = openCategory != null && isActive) {
        selectedCategory = null
    }

    if (showPinActivationWarnings) {
        val botReady = pinManager.backupBotReady()
        val targetIsGroup = pinManager.backupTargetIsGroup()
        AlertDialog(
            onDismissRequest = { showPinActivationWarnings = false },
            containerColor = glass.dialogSurface,
            title = {
                Text(
                    com.example.ui.tr("Aktifkan PIN File Tersembunyi?", "Enable Hidden Files PIN?"),
                    color = glass.textPrimary
                )
            },
            text = {
                Column {
                    Text(
                        com.example.ui.tr(
                            "PIN 4-6 digit akan diminta setiap membuka File Tersembunyi. Lupa PIN bisa direset dengan kode sekali pakai yang dikirim Backup Bot ke chat tujuan backup.",
                            "A 4-6 digit PIN will be asked every time Hidden Files is opened. A forgotten PIN can be reset with a one-time code the Backup Bot sends to the backup destination chat."
                        ),
                        color = glass.textSecondary
                    )
                    if (!botReady) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            com.example.ui.tr(
                                "Peringatan: Backup Bot belum terverifikasi/siap kirim, jadi belum ada jalan pulang bila PIN lupa. Verifikasi tujuan backup dulu, atau ingat PIN-nya baik-baik.",
                                "Warning: the Backup Bot is not verified/ready to send, so there is no way back if the PIN is forgotten. Verify the backup destination first, or remember the PIN well."
                            ),
                            color = glass.statusWarning
                        )
                    }
                    if (targetIsGroup) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            com.example.ui.tr(
                                "Peringatan: tujuan backup adalah grup, semua anggota grup bisa membaca kode reset PIN yang dikirim ke sana.",
                                "Warning: the backup destination is a group, every group member can read the PIN reset code sent there."
                            ),
                            color = glass.statusWarning
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showPinActivationWarnings = false
                        pinError = null
                        pinMode = HiddenPinMode.SET_NEW
                        selectedCategory = SettingsCategory.HIDDEN_FILES
                    },
                    modifier = Modifier.testTag("btn_hidden_pin_warning_continue")
                ) {
                    Text(com.example.ui.tr("Lanjut Buat PIN", "Continue"), color = glass.accentCyan)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPinActivationWarnings = false }) {
                    Text(com.example.ui.tr("Batal", "Cancel"))
                }
            }
        )
    }

    if (openCategory == null) {
        LazyColumn(
            state = menuListState,
            modifier = Modifier
                .fillMaxSize()
                .testTag("settings_screen"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = bottomContentPadding),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(
                    text = com.example.ui.tr("Pengaturan & Bot", "Settings & Bots"),
                    style = MaterialTheme.typography.headlineMedium,
                    color = glass.textPrimary
                )
            }

            item {
                SettingsMenuGroup(title = com.example.ui.tr("Bot Telegram", "Telegram Bots")) {
                    SettingsMenuRow(
                        icon = Icons.Default.SmartToy,
                        title = "A. Backup Bot",
                        subtitle = "",
                        iconTint = glass.accentCyan,
                        statusText = botStatusLabel(backupBot.status),
                        statusColor = statusToColor(backupBot.status),
                        testTag = "settings_menu_backup_bot",
                        onClick = { selectedCategory = SettingsCategory.BACKUP_BOT }
                    )
                    SettingsMenuDivider()
                    SettingsMenuRow(
                        icon = Icons.Default.Groups,
                        title = "B. Logging Bot",
                        subtitle = "",
                        iconTint = glass.accentViolet,
                        statusText = botStatusLabel(loggingBot.status),
                        statusColor = statusToColor(loggingBot.status),
                        testTag = "settings_menu_logging_bot",
                        onClick = { selectedCategory = SettingsCategory.LOGGING_BOT }
                    )
                    if (notificationBot != null) {
                        SettingsMenuDivider()
                        SettingsMenuRow(
                            icon = Icons.Default.Notifications,
                            title = com.example.ui.tr("C. Bot Notifikasi", "C. Notification Bot"),
                            subtitle = "",
                            iconTint = glass.accentCyan,
                            statusText = botStatusLabel(notificationBot.status),
                            statusColor = statusToColor(notificationBot.status),
                            testTag = "settings_menu_notification_bot",
                            onClick = { selectedCategory = SettingsCategory.NOTIFICATION_BOT }
                        )
                    }
                }
            }

            item {
                SettingsMenuGroup(title = com.example.ui.tr("Backup & Jaringan", "Backup & Network")) {
                    SettingsMenuRow(
                        icon = Icons.Default.Wifi,
                        title = com.example.ui.tr("Jaringan & Data", "Network & Data"),
                        subtitle = networkPolicyLabel(settings.networkPolicy),
                        iconTint = glass.accentCyan,
                        testTag = "settings_menu_network",
                        onClick = { selectedCategory = SettingsCategory.NETWORK }
                    )
                    SettingsMenuDivider()
                    SettingsMenuRow(
                        icon = Icons.Default.Speed,
                        title = com.example.ui.tr("Performa Upload", "Upload Performance"),
                        subtitle = com.example.ui.tr("${settings.maxConcurrentUploads} file bersamaan · ${uploadSpeedLabel(settings.uploadSpeedMode)}", "${settings.maxConcurrentUploads} files at once · ${uploadSpeedLabel(settings.uploadSpeedMode)}"),
                        iconTint = glass.accentCyan,
                        testTag = "settings_menu_upload_performance",
                        onClick = { selectedCategory = SettingsCategory.UPLOAD_PERFORMANCE }
                    )
                    SettingsMenuDivider()
                    SettingsMenuRow(
                        icon = Icons.Default.CloudSync,
                        title = com.example.ui.tr("Auto Backup & Kategori", "Auto Backup & Categories"),
                        subtitle = if (settings.autoBackupEnabled) {
                            com.example.ui.tr("Aktif · ${monitoredFolders.size} folder SAF", "On · ${monitoredFolders.size} SAF folders")
                        } else {
                            com.example.ui.tr("Nonaktif · ${monitoredFolders.size} folder SAF", "Off · ${monitoredFolders.size} SAF folders")
                        },
                        iconTint = glass.accentCyan,
                        testTag = "settings_menu_auto_backup",
                        onClick = { selectedCategory = SettingsCategory.AUTO_BACKUP }
                    )
                }
            }

            item {
                SettingsMenuGroup(title = com.example.ui.tr("Penyimpanan & Tampilan", "Storage & Appearance")) {
                    SettingsMenuRow(
                        icon = Icons.Default.DeleteOutline,
                        title = com.example.ui.tr("Cache Pratinjau", "Preview Cache"),
                        subtitle = com.example.ui.tr("${BackupAndRestoreOrchestrator.formatBytes(previewCacheSizeBytes)} · otomatis: ${autoClearIntervalLabel(settings.autoClearCacheInterval)}", "${BackupAndRestoreOrchestrator.formatBytes(previewCacheSizeBytes)} · auto: ${autoClearIntervalLabel(settings.autoClearCacheInterval)}"),
                        iconTint = glass.accentCyan,
                        testTag = "settings_menu_preview_cache",
                        onClick = { selectedCategory = SettingsCategory.PREVIEW_CACHE }
                    )
                    SettingsMenuDivider()
                    SettingsMenuRow(
                        icon = Icons.Default.Storage,
                        title = com.example.ui.tr("Katalog & Pemulihan Indeks", "Catalog & Index Recovery"),
                        subtitle = "",
                        iconTint = glass.accentViolet,
                        testTag = "settings_menu_catalog",
                        onClick = { selectedCategory = SettingsCategory.CATALOG }
                    )
                    SettingsMenuDivider()
                    SettingsMenuRow(
                        icon = Icons.Default.VisibilityOff,
                        title = com.example.ui.tr("File Tersembunyi", "Hidden Files"),
                        // Tanpa jumlah file: hitungan membocorkan keberadaan.
                        subtitle = if (pinEnabled) com.example.ui.tr("PIN aktif", "PIN on") else com.example.ui.tr("PIN mati", "PIN off"),
                        iconTint = glass.accentViolet,
                        testTag = "settings_menu_hidden_files",
                        onClick = {
                            onOpenHiddenFiles()
                            selectedCategory = SettingsCategory.HIDDEN_FILES
                        }
                    )
                    SettingsMenuDivider()
                    SettingsMenuRow(
                        icon = Icons.Default.Palette,
                        title = com.example.ui.tr("Tampilan Liquid Glass", "Liquid Glass Appearance"),
                        subtitle = "${themeModeLabel(settings.darkThemeMode)} · ${colorPresetDisplayName(LiquidColorPreset.fromNameOrDefault(settings.themeColorPreset))}",
                        iconTint = glass.accentCyan,
                        testTag = "settings_menu_appearance",
                        onClick = { selectedCategory = SettingsCategory.APPEARANCE }
                    )
                }
            }

            item {
                SettingsMenuGroup(title = com.example.ui.tr("Musik", "Music")) {
                    SettingsMenuRow(
                        icon = Icons.Default.Equalizer,
                        title = com.example.ui.tr("Equalizer Musik", "Music Equalizer"),
                        subtitle = if (settings.eqEnabled) {
                            val boostSuffix = listOfNotNull(
                                if (settings.eqBassBoostMb > 0) "Bass +${settings.eqBassBoostMb / 100}" else null,
                                if (settings.eqTrebleBoostMb > 0) "Treble +${settings.eqTrebleBoostMb / 100}" else null,
                                if (settings.eqPreampGainMb != 0) com.example.ui.tr(
                                    "Penguat ${if (settings.eqPreampGainMb > 0) "+" else ""}${settings.eqPreampGainMb / 100} dB",
                                    "Boost ${if (settings.eqPreampGainMb > 0) "+" else ""}${settings.eqPreampGainMb / 100} dB"
                                ) else null
                            ).joinToString(" · ").let { if (it.isEmpty()) "" else " · $it" }
                            com.example.ui.tr(
                                "Aktif · ${eqPresetDisplayName(settings.eqPreset)}$boostSuffix",
                                "On · ${eqPresetDisplayName(settings.eqPreset)}$boostSuffix"
                            )
                        } else com.example.ui.tr("Mati", "Off"),
                        iconTint = glass.accentCyan,
                        testTag = "settings_menu_equalizer",
                        onClick = { selectedCategory = SettingsCategory.EQUALIZER }
                    )
                    SettingsMenuDivider()
                    SettingsMenuRow(
                        icon = Icons.Default.Language,
                        title = com.example.ui.tr("Bahasa", "Language"),
                        subtitle = if (settings.appLanguage == "en") "English" else "Indonesia",
                        iconTint = glass.accentCyan,
                        testTag = "settings_menu_language",
                        onClick = { selectedCategory = SettingsCategory.LANGUAGE }
                    )
                }
            }

            item {
                SettingsMenuGroup(title = com.example.ui.tr("Pembaruan", "Updates")) {
                    val context = LocalContext.current
                    val scope = rememberCoroutineScope()
                    var updateNotifications by remember { mutableStateOf(true) }
                    LaunchedEffect(context) {
                        com.example.update.UpdateChecker
                            .notificationsEnabledFlow(context)
                            .collect { updateNotifications = it }
                    }
                    var checkingUpdate by remember { mutableStateOf(false) }
                    var checkResult by remember { mutableStateOf<String?>(null) }
                    SettingsMenuRow(
                        icon = Icons.Default.Download,
                        title = com.example.ui.tr("Cek Pembaruan", "Check for Updates"),
                        subtitle = checkResult ?: com.example.ui.tr(
                            "Versi saat ini v${com.example.BuildConfig.VERSION_NAME}",
                            "Current version v${com.example.BuildConfig.VERSION_NAME}"
                        ),
                        iconTint = glass.accentCyan,
                        testTag = "settings_check_update",
                        statusText = if (checkingUpdate)
                            com.example.ui.tr("Memeriksa…", "Checking…") else null,
                        statusColor = glass.accentCyan,
                        onClick = {
                            if (!checkingUpdate) {
                                checkingUpdate = true
                                checkResult = null
                                scope.launch {
                                    val result = runCatching {
                                        com.example.update.UpdateChecker.manualCheck(
                                            context,
                                            com.example.BuildConfig.VERSION_NAME
                                        )
                                    }.getOrNull()
                                    checkingUpdate = false
                                    when (result) {
                                        is com.example.update.UpdateChecker.ManualCheckResult.UpdateFound -> {
                                            checkResult = null
                                            com.example.update.UpdateDownloader
                                                .offerUpdate(result.update)
                                        }
                                        com.example.update.UpdateChecker.ManualCheckResult.UpToDate ->
                                            checkResult = com.example.ui.tr(
                                                "Sudah versi terbaru",
                                                "Already up to date"
                                            )
                                        else -> checkResult = com.example.ui.tr(
                                            "Tidak bisa memeriksa, periksa koneksi",
                                            "Couldn't check, check your connection"
                                        )
                                    }
                                }
                            }
                        }
                    )
                    SettingsMenuDivider()
                    Box(modifier = Modifier.padding(horizontal = 10.dp)) {
                    SettingToggleRow(
                        title = com.example.ui.tr(
                            "Notifikasi Pembaruan",
                            "Update Notifications"
                        ),
                        subtitle = com.example.ui.tr(
                            "Beri tahu lewat notifikasi bila ada versi resmi baru, dicek tiap 12 jam.",
                            "Notify when a new official version is out, checked every 12 hours."
                        ),
                        checked = updateNotifications,
                        onCheckedChange = { enabled ->
                            updateNotifications = enabled
                            scope.launch {
                                runCatching {
                                    com.example.update.UpdateChecker
                                        .setNotificationsEnabled(context, enabled)
                                }
                            }
                        },
                        toggleModifier = Modifier.testTag("switch_update_notifications")
                    )
                    }
                }
            }

            item {
                SettingsDonationFooter()
            }
        }
        return
    }

    val subpageListState = remember(openCategory) { LazyListState() }
    LazyColumn(
        state = subpageListState,
        modifier = Modifier
            .fillMaxSize()
            .testTag("settings_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { selectedCategory = null },
                    modifier = Modifier
                        .frostedGlassSurface(
                            shape = CircleShape,
                            tint = glass.fieldSurface,
                            shadowElevation = 4.dp
                        )
                        .testTag("btn_settings_subpage_back")
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = com.example.ui.tr("Kembali", "Back"),
                        tint = glass.textPrimary
                    )
                }
                Text(
                    text = openCategory.title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = glass.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        when (openCategory) {
            SettingsCategory.BACKUP_BOT -> {
                // Section 1A: A. Backup Bot (Bot API Token + Telegram User ID / Chat ID + Tes Koneksi + Verifikasi Tujuan)
                item {
                    val statusColor = statusToColor(backupBot.status)
                    LiquidGlassCard(accentGlow = statusColor) {
                        LiquidSectionHeader(
                            icon = Icons.Default.SmartToy,
                            title = "A. Backup Bot",
                            subtitle = com.example.ui.tr("Tujuan utama file & manifest backup", "Main destination for backup files & manifests"),
                            iconTint = glass.accentCyan,
                            trailing = {
                                LiquidStatusPill(
                                    text = botStatusLabel(backupBot.status),
                                    color = statusColor,
                                    modifier = Modifier.testTag("badge_status_backup_bot")
                                )
                            }
                        )

                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = com.example.ui.tr("Semua operasi upload file, pengiriman manifest, dan snapshot katalog hanya diarahkan ke User ID / Chat ID tujuan yang terverifikasi di bawah ini.", "All file uploads, manifest deliveries, and catalog snapshots go only to the verified destination User ID / Chat ID below."),
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textSecondary
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedTextField(
                            value = backupBotForm.tokenInput,
                            onValueChange = onBackupBotTokenChange,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_backup_bot_token"),
                            label = { Text("Bot API Token (Backup Bot)") },
                            placeholder = { Text("123456789:AAH...") },
                            leadingIcon = { Icon(Icons.Default.Key, contentDescription = null, tint = glass.accentCyan) },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            shape = TextFieldShape16,
                            colors = inputColors
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedTextField(
                            value = backupBotForm.targetChatIdInput,
                            onValueChange = onBackupBotTargetIdChange,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_backup_target_id"),
                            label = { Text(com.example.ui.tr("Telegram User ID / Chat ID Tujuan", "Destination Telegram User ID / Chat ID")) },
                            placeholder = { Text(com.example.ui.tr("Contoh: 123456789", "Example: 123456789")) },
                            leadingIcon = { Icon(Icons.Default.PersonPin, contentDescription = null, tint = glass.accentCyan) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = TextFieldShape16,
                            colors = inputColors
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            LiquidGlassButton(
                                text = com.example.ui.tr("Tes Koneksi", "Test Connection"),
                                icon = Icons.Default.NetworkCheck,
                                onClick = onTestBackupBotConnection,
                                enabled = !backupBotForm.isBusy,
                                modifier = Modifier.weight(1f),
                                isPrimary = false,
                                testTag = "btn_test_backup_bot_connection"
                            )
                            LiquidGlassButton(
                                text = com.example.ui.tr("Verifikasi", "Verify"),
                                icon = Icons.Default.VerifiedUser,
                                onClick = onVerifyBackupBotTarget,
                                enabled = !backupBotForm.isBusy,
                                modifier = Modifier.weight(1f),
                                isPrimary = true,
                                testTag = "btn_verify_backup_target"
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            LiquidGlassButton(
                                text = if (backupBot.ownerIdentityPaired) com.example.ui.tr("Pairing Tervalidasi", "Pairing Verified") else com.example.ui.tr("Pairing PIN Pemilik", "Owner PIN Pairing"),
                                icon = Icons.Default.QrCodeScanner,
                                onClick = onOpenBackupBotPairingPin,
                                enabled = !backupBotForm.isBusy,
                                modifier = Modifier.weight(1f),
                                isPrimary = false,
                                testTag = "btn_open_backup_pairing_pin"
                            )
                            if (backupBot.config != null) {
                                LiquidGlassButton(
                                    text = com.example.ui.tr("Hapus", "Delete"),
                                    icon = Icons.Default.LinkOff,
                                    onClick = { onDisconnectBot(true) },
                                    enabled = !backupBotForm.isBusy,
                                    isPrimary = false,
                                    testTag = "settings_backup_bot_disconnect"
                                )
                            }
                        }

                        BotFeedbackBanner(form = backupBotForm, summary = backupBot)
                    }
                }
            }
            SettingsCategory.LOGGING_BOT -> {
                // Section 1B: B. Logging Bot (Logging Bot API Token + Telegram Group ID + Tes Koneksi + Kirim Log Tes)
                item {
                    val statusColor = statusToColor(loggingBot.status)
                    LiquidGlassCard(accentGlow = statusColor) {
                        LiquidSectionHeader(
                            icon = Icons.Default.Groups,
                            title = "B. Logging Bot",
                            subtitle = com.example.ui.tr("Bot terpisah khusus laporan grup log", "Separate bot dedicated to log group reports"),
                            iconTint = glass.accentViolet,
                            trailing = {
                                LiquidStatusPill(
                                    text = botStatusLabel(loggingBot.status),
                                    color = statusColor,
                                    modifier = Modifier.testTag("badge_status_logging_bot")
                                )
                            }
                        )

                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = com.example.ui.tr("Wajib berbeda dari Backup Bot. Seluruh laporan aktivitas hanya diarahkan ke Telegram Group ID yang terverifikasi di bawah ini (dengan redaksi rahasia otomatis).", "Must be different from the Backup Bot. All activity reports go only to the verified Telegram Group ID below (with automatic secret redaction)."),
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textSecondary
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedTextField(
                            value = loggingBotForm.tokenInput,
                            onValueChange = onLoggingBotTokenChange,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_logging_bot_token"),
                            label = { Text(com.example.ui.tr("Logging Bot API Token (Terpisah)", "Logging Bot API Token (Separate)")) },
                            placeholder = { Text("987654321:AAH...") },
                            leadingIcon = { Icon(Icons.Default.Key, contentDescription = null, tint = glass.accentViolet) },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            shape = TextFieldShape16,
                            colors = inputColors
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedTextField(
                            value = loggingBotForm.targetChatIdInput,
                            onValueChange = onLoggingBotGroupIdChange,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_logging_group_id"),
                            label = { Text(com.example.ui.tr("Telegram Group ID Tujuan Log", "Destination Telegram Group ID for Logs")) },
                            placeholder = { Text(com.example.ui.tr("Contoh: -1001234567890", "Example: -1001234567890")) },
                            leadingIcon = { Icon(Icons.Default.Groups, contentDescription = null, tint = glass.accentViolet) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = TextFieldShape16,
                            colors = inputColors
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            LiquidGlassButton(
                                text = com.example.ui.tr("Tes Koneksi", "Test Connection"),
                                icon = Icons.Default.NetworkCheck,
                                onClick = onTestLoggingBotConnection,
                                enabled = !loggingBotForm.isBusy,
                                modifier = Modifier.weight(1f),
                                isPrimary = false,
                                testTag = "btn_test_logging_bot_connection"
                            )
                            LiquidGlassButton(
                                text = com.example.ui.tr("Kirim Log Tes", "Send Test Log"),
                                icon = Icons.AutoMirrored.Filled.Send,
                                onClick = onSendTestLogToGroup,
                                enabled = !loggingBotForm.isBusy,
                                modifier = Modifier.weight(1f),
                                isPrimary = true,
                                testTag = "btn_send_test_log"
                            )
                        }

                        if (loggingBot.config != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            LiquidGlassButton(
                                text = com.example.ui.tr("Hapus Konfigurasi Logging Bot", "Remove Logging Bot Configuration"),
                                icon = Icons.Default.LinkOff,
                                onClick = { onDisconnectBot(false) },
                                enabled = !loggingBotForm.isBusy,
                                modifier = Modifier.fillMaxWidth(),
                                isPrimary = false,
                                testTag = "settings_logging_bot_disconnect"
                            )
                        }

                        BotFeedbackBanner(form = loggingBotForm, summary = loggingBot)

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 10.dp),
                            color = glass.divider
                        )

                        SettingToggleRow(
                            title = com.example.ui.tr("Teruskan Log ke Grup Telegram", "Forward Logs to Telegram Group"),
                            subtitle = com.example.ui.tr("Kirim laporan aktivitas hanya ke Group ID terkonfigurasi di atas.", "Send activity reports only to the Group ID configured above."),
                            checked = settings.forwardLogsToTelegram,
                            onCheckedChange = onToggleForwardLogs
                        )
                    }
                }
            }
            SettingsCategory.NOTIFICATION_BOT -> {
                // Section 1C: C. Bot Notifikasi (bot ketiga, opsional, terpisah dari Backup & Logging Bot)
                if (notificationBot != null) {
                    item {
                        val statusColor = statusToColor(notificationBot.status)
                        LiquidGlassCard(accentGlow = statusColor) {
                            LiquidSectionHeader(
                                icon = Icons.Default.Notifications,
                                title = com.example.ui.tr("C. Bot Notifikasi", "C. Notification Bot"),
                                subtitle = com.example.ui.tr("Bot terpisah khusus teruskan notifikasi", "Separate bot dedicated to forwarding notifications"),
                                iconTint = glass.accentCyan,
                                trailing = {
                                    LiquidStatusPill(
                                        text = botStatusLabel(notificationBot.status),
                                        color = statusColor,
                                        modifier = Modifier.testTag("badge_status_notification_bot")
                                    )
                                }
                            )

                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = com.example.ui.tr("Opsional dan mati secara bawaan. Notifikasi hanya dari aplikasi yang Anda pilih yang diteruskan ke Chat ID / Group ID tujuan bot ketiga ini.", "Optional and off by default. Only notifications from apps you choose are forwarded to this third bot's destination Chat ID / Group ID."),
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.textSecondary
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            OutlinedTextField(
                                value = notificationBotForm.tokenInput,
                                onValueChange = onNotificationBotTokenChange,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("input_notification_bot_token"),
                                label = { Text(com.example.ui.tr("Bot Notifikasi API Token (Terpisah)", "Notification Bot API Token (Separate)")) },
                                placeholder = { Text("555555555:AAH...") },
                                leadingIcon = { Icon(Icons.Default.Key, contentDescription = null, tint = glass.accentCyan) },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                shape = TextFieldShape16,
                                colors = inputColors
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            OutlinedTextField(
                                value = notificationBotForm.targetChatIdInput,
                                onValueChange = onNotificationBotTargetIdChange,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("input_notification_target_id"),
                                label = { Text(com.example.ui.tr("Telegram Chat ID / Group ID Tujuan Notifikasi", "Destination Telegram Chat ID / Group ID for Notifications")) },
                                placeholder = { Text(com.example.ui.tr("Contoh: 123456789 atau -1001234567890", "Example: 123456789 or -1001234567890")) },
                                leadingIcon = { Icon(Icons.Default.Notifications, contentDescription = null, tint = glass.accentCyan) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                shape = TextFieldShape16,
                                colors = inputColors
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                LiquidGlassButton(
                                    text = com.example.ui.tr("Tes Koneksi", "Test Connection"),
                                    icon = Icons.Default.NetworkCheck,
                                    onClick = onTestNotificationBotConnection,
                                    enabled = !notificationBotForm.isBusy,
                                    modifier = Modifier.weight(1f),
                                    isPrimary = false,
                                    testTag = "btn_test_notification_bot_connection"
                                )
                                LiquidGlassButton(
                                    text = com.example.ui.tr("Verifikasi", "Verify"),
                                    icon = Icons.Default.VerifiedUser,
                                    onClick = onVerifyNotificationBotTarget,
                                    enabled = !notificationBotForm.isBusy,
                                    modifier = Modifier.weight(1f),
                                    isPrimary = true,
                                    testTag = "btn_verify_notification_target"
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            LiquidGlassButton(
                                text = com.example.ui.tr("Pilih Aplikasi & Privasi Notifikasi", "Choose Apps & Notification Privacy"),
                                icon = Icons.Default.Notifications,
                                onClick = onOpenNotificationForwarding,
                                modifier = Modifier.fillMaxWidth(),
                                isPrimary = false,
                                testTag = "btn_open_notification_forwarding"
                            )

                            if (notificationBot.config != null) {
                                Spacer(modifier = Modifier.height(8.dp))
                                LiquidGlassButton(
                                    text = com.example.ui.tr("Hapus Konfigurasi Bot Notifikasi", "Remove Notification Bot Configuration"),
                                    icon = Icons.Default.LinkOff,
                                    onClick = onDisconnectNotificationBot,
                                    enabled = !notificationBotForm.isBusy,
                                    modifier = Modifier.fillMaxWidth(),
                                    isPrimary = false,
                                    testTag = "settings_notification_bot_disconnect"
                                )
                            }

                            BotFeedbackBanner(form = notificationBotForm, summary = notificationBot)
                        }
                    }
                }
            }
            SettingsCategory.NETWORK -> {
                // Section 2: Jaringan & Penggunaan Data (Tepat 3 Mode)
                item {
                    LiquidGlassCard {
                        LiquidSectionHeader(
                            icon = Icons.Default.Wifi,
                            title = com.example.ui.tr("Jaringan & Data", "Network & Data"),
                            subtitle = com.example.ui.tr("Atur jaringan yang diizinkan untuk backup otomatis", "Choose which networks automatic backup may use"),
                            iconTint = glass.accentCyan
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            NetworkPolicyMode.entries.forEach { mode ->
                                val isSelected = settings.networkPolicy == mode
                                SelectableOptionTile(
                                    selected = isSelected,
                                    onClick = { onSelectNetworkPolicy(mode) },
                                    radioTestTag = "radio_net_${mode.name.lowercase()}",
                                    title = networkPolicyLabel(mode),
                                    subtitle = networkPolicyDescription(mode)
                                )
                            }
                        }

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 10.dp),
                            color = glass.divider
                        )

                        SettingToggleRow(
                            title = com.example.ui.tr("Tunda File Besar (>25 MB) di Seluler", "Defer Large Files (>25 MB) on Cellular"),
                            subtitle = com.example.ui.tr("Hemat kuota seluler dengan menunggu Wi-Fi untuk file berukuran besar.", "Save cellular data by waiting for Wi-Fi for large files."),
                            checked = settings.deferLargeFilesOnCellular,
                            onCheckedChange = { onUpdateConstraints(it, null, null) }
                        )
                    }
                }
            }
            SettingsCategory.UPLOAD_PERFORMANCE -> {
                // Section 2B: Performa Upload (Jumlah Upload Bersamaan 1..5 & Optimasi Kecepatan Upload)
                item {
                    LiquidGlassCard(
                        accentGlow = glass.accentCyan,
                        modifier = Modifier.testTag("card_performa_upload")
                    ) {
                        LiquidSectionHeader(
                            icon = Icons.Default.Speed,
                            title = com.example.ui.tr("Performa Upload", "Upload Performance"),
                            subtitle = com.example.ui.tr("Concurrency & ritme batas laju Telegram", "Concurrency & Telegram rate-limit pacing"),
                            iconTint = glass.accentCyan
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LiquidStatusPill(
                                text = com.example.ui.tr("${settings.maxConcurrentUploads} File Bersamaan", "${settings.maxConcurrentUploads} Files at Once"),
                                color = glass.accentCyan,
                                modifier = Modifier.testTag("badge_active_concurrency")
                            )
                            LiquidStatusPill(
                                text = com.example.ui.tr("Aktif: ${uploadSpeedLabel(settings.uploadSpeedMode)}", "Active: ${uploadSpeedLabel(settings.uploadSpeedMode)}"),
                                color = glass.accentViolet,
                                modifier = Modifier.testTag("badge_active_upload_speed")
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = com.example.ui.tr("1. Jumlah Upload Bersamaan", "1. Concurrent Uploads"),
                            style = MaterialTheme.typography.titleSmall,
                            color = glass.textPrimary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = com.example.ui.tr("Default: 1 file. Berlaku untuk Auto Backup & upload manual tanpa mengganggu proses aktif.", "Default: 1 file. Applies to Auto Backup & manual uploads without interrupting active transfers."),
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textSecondary
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        val concurrencyOptions = remember {
                            (1..5).map { count ->
                                LiquidSegmentOption(
                                    label = "$count",
                                    testTag = "chip_concurrency_$count"
                                )
                            }
                        }
                        LiquidSegmentedBar(
                            options = concurrencyOptions,
                            selectedIndex = (settings.maxConcurrentUploads - 1).coerceIn(0, 4),
                            onSelect = { idx -> onSelectMaxConcurrentUploads(idx + 1) }
                        )

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 14.dp),
                            color = glass.divider
                        )

                        Text(
                            text = com.example.ui.tr("2. Optimasi Kecepatan Upload", "2. Upload Speed Optimization"),
                            style = MaterialTheme.typography.titleSmall,
                            color = glass.textPrimary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = com.example.ui.tr("Atur ritme jeda request agar stabil dan patuh pada batas laju API Telegram.", "Set the request pacing to stay stable and within Telegram API rate limits."),
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textSecondary
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            UploadSpeedMode.entries.forEach { speedMode ->
                                val isSelected = settings.uploadSpeedMode == speedMode
                                SelectableOptionTile(
                                    selected = isSelected,
                                    onClick = { onSelectUploadSpeedMode(speedMode) },
                                    radioTestTag = "radio_speed_${speedMode.name.lowercase()}",
                                    title = if (speedMode == UploadSpeedMode.SEDANG) com.example.ui.tr("${uploadSpeedLabel(speedMode)} (Default)", "${uploadSpeedLabel(speedMode)} (Default)") else uploadSpeedLabel(speedMode),
                                    subtitle = uploadSpeedDescription(speedMode),
                                    badgeText = "${speedMode.interChunkDelayMs}ms / ${speedMode.interItemDelayMs}ms"
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(CalloutShape14)
                                .background(glass.fieldSurface)
                                .border(1.dp, glass.fieldBorder, CalloutShape14)
                                .padding(10.dp)
                        ) {
                            Text(
                                text = com.example.ui.tr("Stabilitas & Rate Limit: Scheduler terpusat mematuhi retry_after HTTP 429, retry bertahap maksimal ${settings.uploadSpeedMode.maxRetryAttempts}x, dan menjaga RAM tetap ringan via streaming.", "Stability & Rate Limit: The central scheduler honors HTTP 429 retry_after, retries gradually up to ${settings.uploadSpeedMode.maxRetryAttempts}x, and keeps RAM light via streaming."),
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.textSecondary
                            )
                        }
                    }
                }
            }
            SettingsCategory.AUTO_BACKUP -> {
                // Section 3: Auto Backup, Kategori File, & Folder SAF
                item {
                    LiquidGlassCard {
                        LiquidSectionHeader(
                            icon = Icons.Default.CloudSync,
                            title = com.example.ui.tr("Auto Backup & Kategori", "Auto Backup & Categories"),
                            subtitle = com.example.ui.tr("Pilih media dan batas kondisi perangkat", "Choose media and device-condition limits"),
                            iconTint = glass.accentCyan
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        SettingToggleRow(
                            title = com.example.ui.tr("Sakelar Utama Auto Backup", "Auto Backup Master Switch"),
                            subtitle = com.example.ui.tr("Pantau perubahan MediaStore & rekonsiliasi berkala melalui WorkManager.", "Watch MediaStore changes & reconcile periodically via WorkManager."),
                            checked = settings.autoBackupEnabled,
                            onCheckedChange = onToggleAutoBackup
                        )
                        SettingToggleRow(
                            title = com.example.ui.tr("Mode Siaga 24/7 Nonstop", "24/7 Standby Mode"),
                            subtitle = com.example.ui.tr("Menjaga pemantau file baru tetap aktif 24/7 di latar belakang dengan notifikasi siaga tanpa dibekukan sistem.", "Keeps the new-file watcher active 24/7 in the background with a standby notification, without being frozen by the system."),
                            checked = settings.standby24x7Enabled,
                            onCheckedChange = onToggleStandby24x7,
                            toggleModifier = Modifier.testTag("toggle_standby_24x7")
                        )
                        if (isBatteryOptimized) {
                            Spacer(modifier = Modifier.height(6.dp))
                            LiquidGlassButton(
                                text = com.example.ui.tr("Izinkan Baterai Tanpa Batas (24/7)", "Allow Unrestricted Battery (24/7)"),
                                icon = Icons.Default.BatteryAlert,
                                onClick = onRequestBatteryUnrestricted,
                                modifier = Modifier.fillMaxWidth(),
                                isPrimary = false,
                                testTag = "btn_settings_battery_unrestricted"
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                        }
                        SettingToggleRow(
                            title = com.example.ui.tr("Foto & Gambar (JPG, PNG, WEBP, HEIC, RAW)", "Photos & Images (JPG, PNG, WEBP, HEIC, RAW)"),
                            subtitle = com.example.ui.tr("Dikirim sebagai dokumen asli tanpa kompresi ulang.", "Sent as original documents without recompression."),
                            checked = settings.backupPhotos,
                            onCheckedChange = { onToggleCategories(it, null, null) }
                        )
                        SettingToggleRow(
                            title = "Video (MP4, MOV, MKV, WEBM, AVI)",
                            subtitle = com.example.ui.tr("File besar otomatis dipecah per ${settings.chunkSizeMiB} MiB tanpa re-encoding.", "Large files are automatically split into ${settings.chunkSizeMiB} MiB parts without re-encoding."),
                            checked = settings.backupVideos,
                            onCheckedChange = { onToggleCategories(null, it, null) }
                        )
                        SettingToggleRow(
                            title = com.example.ui.tr("Semua Format File & Dokumen Universal", "All File Formats & Universal Documents"),
                            subtitle = com.example.ui.tr("Mendukung PDF, ZIP, APK, Audio, Database, hingga file tanpa ekstensi.", "Supports PDF, ZIP, APK, audio, databases, and even files without an extension."),
                            checked = settings.backupDocuments,
                            onCheckedChange = { onToggleCategories(null, null, it) }
                        )

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 8.dp),
                            color = glass.divider
                        )

                        SettingToggleRow(
                            title = com.example.ui.tr("Hanya Saat Mengisi Daya", "Only While Charging"),
                            subtitle = com.example.ui.tr("Jalankan Auto Backup latar belakang hanya ketika charger terpasang.", "Run background Auto Backup only while the charger is plugged in."),
                            checked = settings.requireCharging,
                            onCheckedChange = { onUpdateConstraints(null, it, null) }
                        )
                        SettingToggleRow(
                            title = com.example.ui.tr("Jeda Saat Baterai Lemah (<18%)", "Pause on Low Battery (<18%)"),
                            subtitle = com.example.ui.tr("Hentikan sementara unggahan otomatis saat baterai hampir habis.", "Temporarily stop automatic uploads when the battery is almost empty."),
                            checked = settings.pauseOnLowBattery,
                            onCheckedChange = { onUpdateConstraints(null, null, it) }
                        )

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 10.dp),
                            color = glass.divider
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = com.example.ui.tr("Ukuran Pemecahan File Besar", "Large File Split Size"),
                                style = MaterialTheme.typography.titleSmall,
                                color = glass.textPrimary
                            )
                            LiquidStatusPill(
                                text = com.example.ui.tr("${settings.chunkSizeMiB} MiB / Bagian", "${settings.chunkSizeMiB} MiB / Part"),
                                color = glass.accentCyan
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = com.example.ui.tr("Batas unduhan getFile Bot API adalah ~20 MB. Ukuran 15 MiB direkomendasikan agar semua bagian dapat dipulihkan aman.", "The Bot API getFile download limit is ~20 MB. A 15 MiB size is recommended so every part can be restored safely."),
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textSecondary
                        )
                        Slider(
                            value = settings.chunkSizeMiB.toFloat(),
                            onValueChange = { onChangeChunkSizeMiB(it.toInt()) },
                            valueRange = 5f..19f,
                            steps = 13,
                            colors = SliderDefaults.colors(
                                thumbColor = glass.accentCyan,
                                activeTrackColor = glass.accentCyan,
                                inactiveTrackColor = glass.fieldSurface
                            )
                        )

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 10.dp),
                            color = glass.divider
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = com.example.ui.tr("Folder Pantauan SAF (${monitoredFolders.size})", "Watched SAF Folders (${monitoredFolders.size})"),
                                style = MaterialTheme.typography.titleSmall,
                                color = glass.textPrimary
                            )
                            LiquidGlassButton(
                                text = com.example.ui.tr("Tambah Folder", "Add Folder"),
                                icon = Icons.Default.CreateNewFolder,
                                onClick = onAddSafFolder,
                                isPrimary = false,
                                testTag = "btn_add_saf_folder"
                            )
                        }

                        if (monitoredFolders.isEmpty()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = com.example.ui.tr("Belum ada folder khusus yang dipilih melalui Storage Access Framework.", "No custom folders selected via the Storage Access Framework yet."),
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.textSecondary
                            )
                        } else {
                            Spacer(modifier = Modifier.height(8.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                monitoredFolders.forEach { folder ->
                                    // Status folder dari scan terakhir:
                                    // izin hilang perlu dipilih ulang,
                                    // provider sesaat tidak menjawab akan
                                    // dicoba lagi otomatis.
                                    val folderStatusCategory =
                                        com.example.backup.SafFolderStatus
                                            .categoryOf(folder.lastPermissionError)
                                    val folderStatusText = when (folderStatusCategory) {
                                        "PERMISSION_LOST" -> com.example.ui.tr(
                                            "Izin akses hilang — pilih ulang folder ini",
                                            "Access permission lost — re-pick this folder"
                                        )
                                        "PROVIDER_NOT_RESPONDING" -> com.example.ui.tr(
                                            "Provider dokumen tidak menjawab sesaat; izin masih terdaftar dan akan dicoba lagi otomatis",
                                            "Document provider did not respond briefly; permission is still registered and will retry automatically"
                                        )
                                        "QUERY_ERROR" -> com.example.ui.tr(
                                            "Gagal diakses sesaat; akan dicoba lagi otomatis",
                                            "Briefly inaccessible; will retry automatically"
                                        )
                                        else -> null
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(OptionTileShape14)
                                            .background(glass.fieldSurface)
                                            .border(
                                                1.dp,
                                                if (folderStatusCategory == "PERMISSION_LOST") {
                                                    glass.statusError.copy(alpha = 0.55f)
                                                } else {
                                                    glass.fieldBorder
                                                },
                                                OptionTileShape14
                                            )
                                            .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Default.FolderOpen, contentDescription = null, tint = glass.accentCyan, modifier = Modifier.size(19.dp))
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = folder.displayName,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = glass.textPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            if (folderStatusText != null) {
                                                Spacer(modifier = Modifier.height(3.dp))
                                                Text(
                                                    text = folderStatusText,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = if (folderStatusCategory == "PERMISSION_LOST") {
                                                        glass.statusError
                                                    } else {
                                                        glass.textSecondary
                                                    },
                                                    modifier = Modifier
                                                        .padding(start = 27.dp)
                                                        .testTag("text_saf_folder_status_${folder.id}")
                                                )
                                            }
                                        }
                                        if (folderStatusCategory == "PERMISSION_LOST") {
                                            LiquidGlassButton(
                                                text = com.example.ui.tr("Pilih Ulang", "Re-pick"),
                                                icon = Icons.Default.FolderOpen,
                                                onClick = { onReplaceSafFolder(folder.id) },
                                                isPrimary = false,
                                                testTag = "btn_replace_saf_folder_${folder.id}",
                                                contentPadding = PaddingValues(
                                                    horizontal = 10.dp,
                                                    vertical = 7.dp
                                                ),
                                                iconSize = 15.dp,
                                                iconSpacing = 5.dp,
                                                textStyle = MaterialTheme.typography.labelMedium
                                                    .copy(fontWeight = FontWeight.SemiBold)
                                            )
                                        }
                                        IconButton(onClick = { onRemoveSafFolder(folder.id) }) {
                                            Icon(Icons.Default.DeleteOutline, contentDescription = com.example.ui.tr("Hapus Folder", "Remove Folder"), tint = glass.statusError)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            SettingsCategory.PREVIEW_CACHE -> {
                // Section 3B: Manajemen Cache Pratinjau Foto/Vidio/Musik & Penghapus Cache Otomatis
                item {
                    LiquidGlassCard(
                        accentGlow = glass.accentCyan,
                        modifier = Modifier.testTag("card_cache_management")
                    ) {
                        LiquidSectionHeader(
                            icon = Icons.Default.DeleteOutline,
                            title = com.example.ui.tr("Cache Pratinjau", "Preview Cache"),
                            subtitle = com.example.ui.tr("Bebaskan ruang cache foto, vidio, & musik", "Free up photo, video, & music cache space"),
                            iconTint = glass.accentCyan,
                            trailing = {
                                LiquidStatusPill(
                                    text = BackupAndRestoreOrchestrator.formatBytes(previewCacheSizeBytes),
                                    color = glass.accentCyan,
                                    modifier = Modifier.testTag("badge_preview_cache_size")
                                )
                            }
                        )

                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = com.example.ui.tr("Hapus cache media yang pernah dilihat untuk menghemat penyimpanan perangkat. Sampul kecil di galeri Koleksi tetap dipertahankan.", "Delete previously viewed media cache to save device storage. Small covers in the Collection gallery are kept."),
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textSecondary
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        LiquidGlassButton(
                            text = com.example.ui.tr("Hapus Cache Sekarang (${BackupAndRestoreOrchestrator.formatBytes(previewCacheSizeBytes)})", "Clear Cache Now (${BackupAndRestoreOrchestrator.formatBytes(previewCacheSizeBytes)})"),
                            icon = Icons.Default.DeleteOutline,
                            onClick = onClearPreviewCacheNow,
                            modifier = Modifier.fillMaxWidth(),
                            isPrimary = true,
                            testTag = "btn_clear_preview_cache"
                        )

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 12.dp),
                            color = glass.divider
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = com.example.ui.tr("Penghapus Cache Otomatis", "Automatic Cache Clearing"),
                                style = MaterialTheme.typography.titleSmall,
                                color = glass.textPrimary
                            )
                            LiquidStatusPill(
                                text = com.example.ui.tr("Aktif: ${autoClearIntervalLabel(settings.autoClearCacheInterval)}", "Active: ${autoClearIntervalLabel(settings.autoClearCacheInterval)}"),
                                color = if (settings.autoClearCacheInterval == AutoClearCacheInterval.OFF) glass.textSecondary else glass.statusSuccess,
                                modifier = Modifier.testTag("badge_auto_clear_cache_interval")
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = com.example.ui.tr("Pilih jadwal pembersihan otomatis untuk cache media pratinjau:", "Choose an automatic cleanup schedule for the media preview cache:"),
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textSecondary
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        val allIntervals = AutoClearCacheInterval.entries
                        val firstRowIntervals = allIntervals.take(4)
                        val secondRowIntervals = allIntervals.drop(4)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            firstRowIntervals.forEach { interval ->
                                LiquidOptionChip(
                                    label = autoClearIntervalLabel(interval),
                                    selected = settings.autoClearCacheInterval == interval,
                                    onClick = { onSelectAutoClearCacheInterval(interval) },
                                    modifier = Modifier.weight(1f),
                                    testTag = "chip_auto_clear_cache_${interval.name.lowercase()}"
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            secondRowIntervals.forEach { interval ->
                                LiquidOptionChip(
                                    label = autoClearIntervalLabel(interval),
                                    selected = settings.autoClearCacheInterval == interval,
                                    onClick = { onSelectAutoClearCacheInterval(interval) },
                                    modifier = Modifier.weight(1f),
                                    testTag = "chip_auto_clear_cache_${interval.name.lowercase()}"
                                )
                            }
                        }
                    }
                }
                // Cache terjemahan dan sampul dipisah: menghapus satu
                // tidak mengganggu yang lain.
                item {
                    SplitCacheCard(
                        title = com.example.ui.tr("Cache Terjemahan Lirik", "Lyric Translation Cache"),
                        subtitle = com.example.ui.tr("Hasil terjemahan AI & MyMemory", "AI & MyMemory translation results"),
                        body = com.example.ui.tr("Hapus terjemahan lirik yang tersimpan di HP. Sampul musik serta thumbnail foto & video tetap utuh, jadi Koleksi tidak loading ulang. Terjemahan dibuat ulang saat dibutuhkan (terjemahan AI memakai kuota lagi), termasuk yang sedang tampil di player.", "Delete lyric translations saved on this phone. Music covers and photo & video thumbnails stay intact, so Collection does not reload. Translations are rebuilt when needed (AI translation uses quota again), including the one currently shown in the player."),
                        sizeBytes = lyricsTranslationCacheSizeBytes,
                        buttonText = com.example.ui.tr("Hapus Cache Terjemahan Lirik", "Clear Lyric Translation Cache"),
                        confirmTitle = com.example.ui.tr("Hapus cache terjemahan lirik?", "Clear lyric translation cache?"),
                        confirmBody = com.example.ui.tr("Terjemahan lirik sebesar ${BackupAndRestoreOrchestrator.formatBytes(lyricsTranslationCacheSizeBytes)} akan dihapus. Sampul musik serta thumbnail foto & video tidak disentuh. Lagu dan backup aman.", "Lyric translations of ${BackupAndRestoreOrchestrator.formatBytes(lyricsTranslationCacheSizeBytes)} will be deleted. Music covers and photo & video thumbnails are untouched. Songs and backups are safe."),
                        cardTag = "card_lyrics_translation_cache",
                        badgeTag = "badge_lyrics_translation_cache_size",
                        buttonTag = "btn_clear_lyrics_translation_cache",
                        confirmTag = "btn_confirm_clear_lyrics_translation_cache",
                        onClear = onClearLyricsTranslationCacheNow
                    )
                }
                item {
                    SplitCacheCard(
                        title = com.example.ui.tr("Cache Sampul & Thumbnail", "Cover & Thumbnail Cache"),
                        subtitle = com.example.ui.tr("Sampul musik, thumbnail foto & video", "Music covers, photo & video thumbnails"),
                        body = com.example.ui.tr("Hapus sampul musik serta thumbnail foto & video yang tersimpan di HP. Terjemahan lirik tetap utuh. Sampul dan thumbnail dibuat atau diunduh ulang saat Koleksi dibuka, jadi sempat terlihat loading.", "Delete music covers and photo & video thumbnails saved on this phone. Lyric translations stay intact. Covers and thumbnails are rebuilt or downloaded again when Collection opens, so they briefly show loading."),
                        sizeBytes = coverCacheSizeBytes,
                        buttonText = com.example.ui.tr("Hapus Cache Sampul & Thumbnail", "Clear Cover & Thumbnail Cache"),
                        confirmTitle = com.example.ui.tr("Hapus cache sampul & thumbnail?", "Clear cover & thumbnail cache?"),
                        confirmBody = com.example.ui.tr("Sampul musik serta thumbnail foto & video sebesar ${BackupAndRestoreOrchestrator.formatBytes(coverCacheSizeBytes)} akan dihapus. Terjemahan lirik tidak disentuh. Lagu, file, dan backup aman; sampul/thumbnail dibuat ulang saat dibutuhkan.", "Music covers and photo & video thumbnails of ${BackupAndRestoreOrchestrator.formatBytes(coverCacheSizeBytes)} will be deleted. Lyric translations are untouched. Songs, files, and backups are safe; covers/thumbnails are rebuilt when needed."),
                        cardTag = "card_cover_cache",
                        badgeTag = "badge_cover_cache_size",
                        buttonTag = "btn_clear_cover_cache",
                        confirmTag = "btn_confirm_clear_cover_cache",
                        onClear = onClearCoverCacheNow
                    )
                }
            }
            SettingsCategory.CATALOG -> {
                // Section 4: Katalog Lokal & Snapshot ke Telegram
                item {
                    LiquidGlassCard {
                        LiquidSectionHeader(
                            icon = Icons.Default.Storage,
                            title = com.example.ui.tr("Katalog & Pemulihan Indeks", "Catalog & Index Recovery"),
                            subtitle = com.example.ui.tr("Indeks lengkap: file, folder, Love, pengaturan", "Complete index: files, folders, Love, settings"),
                            iconTint = glass.accentViolet
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = com.example.ui.tr("Ekspor JSON memuat katalog file, folder, Love, seluruh pengaturan, dan arsip file terhapus permanen. Impor bisa menggabung, atau Pulihkan Persis menyamakan katalog, folder, dan Love seperti perangkat asal. Snapshot ke Telegram tidak pernah memuat API key/token.", "The JSON export contains the file catalog, folders, Love, all settings, and the permanently-deleted archive. Import can merge, or Exact-Restore the catalog, folders, and Love like the source device. Telegram snapshots never contain API keys/tokens."),
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textSecondary
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            LiquidGlassButton(
                                text = com.example.ui.tr("Ekspor JSON", "Export JSON"),
                                icon = Icons.Default.Download,
                                onClick = {
                                    exportIncludeApiKeys = false
                                    exportIncludeBotTokens = false
                                    showCatalogExportOptions = true
                                },
                                modifier = Modifier.weight(1f),
                                isPrimary = false,
                                testTag = "btn_export_catalog"
                            )
                            LiquidGlassButton(
                                text = com.example.ui.tr("Impor JSON", "Import JSON"),
                                icon = Icons.Default.UploadFile,
                                onClick = onImportCatalog,
                                modifier = Modifier.weight(1f),
                                isPrimary = false,
                                testTag = "btn_import_catalog"
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        LiquidGlassButton(
                            text = com.example.ui.tr("Kirim Snapshot ke Tujuan Backup", "Send Snapshot to Backup Destination"),
                            icon = Icons.Default.CloudUpload,
                            onClick = onSendSnapshotToTelegram,
                            modifier = Modifier.fillMaxWidth(),
                            isPrimary = true,
                            testTag = "btn_snapshot_telegram"
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        var showAllDeletedArchive by remember { mutableStateOf(false) }
                        Text(
                            text = com.example.ui.tr("File Terhapus", "Deleted Files") +
                                if (deletedArchive.isNotEmpty()) " (${deletedArchive.size})" else "",
                            style = MaterialTheme.typography.titleSmall,
                            color = glass.textPrimary
                        )
                        Text(
                            text = com.example.ui.tr(
                                "Arsip file yang dihapus permanen. Hidupkan memasukkan file lagi ke katalog selama datanya masih terjangkau di Telegram; JSON indeks lama tidak bisa menghidupkannya selama arsip ini ada.",
                                "Archive of permanently deleted files. Revive puts a file back into the catalog while its data is still reachable on Telegram; old index JSON cannot resurrect it while this archive exists."
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textSecondary
                        )
                        if (deletedArchive.isEmpty()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = com.example.ui.tr("Belum ada file terhapus permanen.", "No permanently deleted files yet."),
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.textSecondary
                            )
                        }
                        (if (showAllDeletedArchive) deletedArchive else deletedArchive.take(20)).forEach { archived ->
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = archived.displayName.ifBlank {
                                            com.example.ui.tr("File tanpa nama", "Unnamed file")
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = glass.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = BackupAndRestoreOrchestrator.formatBytes(archived.sizeBytes) +
                                            " · " + com.example.ui.tr("dihapus", "deleted") + " " +
                                            java.text.SimpleDateFormat(
                                                "dd MMM yyyy HH:mm",
                                                java.util.Locale.getDefault()
                                            ).format(java.util.Date(archived.deletedAt)) +
                                            if (archived.canRevive) "" else " · " + com.example.ui.tr(
                                                "arsip lama, tidak bisa dihidupkan",
                                                "old archive, cannot be revived"
                                            ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = glass.textSecondary
                                    )
                                }
                                TextButton(
                                    onClick = { onReviveDeletedFile(archived.tombstoneKey) },
                                    enabled = archived.canRevive,
                                    modifier = Modifier.testTag("btn_revive_deleted_file")
                                ) {
                                    Text(
                                        com.example.ui.tr("Hidupkan", "Revive"),
                                        color = if (archived.canRevive) glass.accentCyan else glass.textSecondary
                                    )
                                }
                                TextButton(
                                    onClick = { archivePendingRemoval = archived },
                                    modifier = Modifier.testTag("btn_remove_deleted_archive")
                                ) {
                                    Text(
                                        com.example.ui.tr("Hapus Arsip", "Remove Archive"),
                                        color = glass.textSecondary
                                    )
                                }
                            }
                        }
                        if (deletedArchive.size > 20) {
                            Spacer(modifier = Modifier.height(8.dp))
                            TextButton(
                                onClick = { showAllDeletedArchive = !showAllDeletedArchive },
                                modifier = Modifier.testTag("btn_toggle_deleted_archive")
                            ) {
                                Text(
                                    text = if (showAllDeletedArchive) {
                                        com.example.ui.tr("Tampilkan Lebih Sedikit", "Show Less")
                                    } else {
                                        com.example.ui.tr(
                                            "Lihat Semua (${deletedArchive.size})",
                                            "Show All (${deletedArchive.size})"
                                        )
                                    },
                                    color = glass.accentCyan
                                )
                            }
                        }
                    }

                    archivePendingRemoval?.let { archived ->
                        AlertDialog(
                            onDismissRequest = { archivePendingRemoval = null },
                            shape = RoundedCornerShape(28.dp),
                            containerColor = glass.dialogSurface,
                            titleContentColor = glass.textPrimary,
                            textContentColor = glass.textSecondary,
                            title = { Text(com.example.ui.tr("Hapus Arsip Permanen?", "Permanently Remove Archive?")) },
                            text = {
                                Text(
                                    com.example.ui.tr(
                                        "Arsip ${archived.displayName} dibuang dari daftar File Terhapus. File ini tidak bisa dihidupkan lagi dari sini, dan JSON indeks lama bisa memunculkannya lagi bila diimpor.",
                                        "The archive for ${archived.displayName} is removed from the Deleted Files list. It can no longer be revived from here, and an old index JSON can resurrect it if imported."
                                    )
                                )
                            },
                            confirmButton = {
                                TextButton(
                                    onClick = {
                                        archivePendingRemoval = null
                                        onRemoveDeletedArchive(archived.tombstoneKey)
                                    },
                                    modifier = Modifier.testTag("btn_confirm_remove_archive")
                                ) {
                                    Text(com.example.ui.tr("Hapus Arsip", "Remove Archive"), color = glass.accentCyan)
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { archivePendingRemoval = null }) {
                                    Text(com.example.ui.tr("Batal", "Cancel"))
                                }
                            }
                        )
                    }

                    if (showCatalogExportOptions) {
                        AlertDialog(
                            onDismissRequest = { showCatalogExportOptions = false },
                            shape = RoundedCornerShape(28.dp),
                            containerColor = glass.dialogSurface,
                            titleContentColor = glass.textPrimary,
                            textContentColor = glass.textSecondary,
                            title = { Text(com.example.ui.tr("Ekspor Indeks Lengkap", "Export Complete Index")) },
                            text = {
                                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                                    Text(
                                        com.example.ui.tr(
                                            "File JSON memuat katalog file, folder, Love, file tersembunyi (nama filenya ikut terbaca, jangan bagikan file ini ke orang lain), seluruh pengaturan, dan arsip file terhapus permanen.",
                                            "The JSON file contains the file catalog, folders, Love, hidden files (their names are readable in it, do not share this file), all settings, and the permanently-deleted archive."
                                        )
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    SettingToggleRow(
                                        title = com.example.ui.tr("Sertakan API key", "Include API keys"),
                                        subtitle = com.example.ui.tr(
                                            "Peringatan: API key AI tersimpan plaintext di file JSON. Siapa pun yang memegang file bisa memakainya.",
                                            "Warning: AI API keys are stored in plaintext in the JSON file. Anyone holding the file can use them."
                                        ),
                                        checked = exportIncludeApiKeys,
                                        onCheckedChange = { exportIncludeApiKeys = it },
                                        toggleModifier = Modifier.testTag("toggle_export_api_keys")
                                    )
                                    SettingToggleRow(
                                        title = com.example.ui.tr("Sertakan token bot", "Include bot tokens"),
                                        subtitle = com.example.ui.tr(
                                            "Peringatan: token Backup/Logging/Notifikasi Bot tersimpan plaintext. Siapa pun yang memegang file bisa mengendalikan bot kamu.",
                                            "Warning: Backup/Logging/Notification bot tokens are stored in plaintext. Anyone holding the file can control your bots."
                                        ),
                                        checked = exportIncludeBotTokens,
                                        onCheckedChange = { exportIncludeBotTokens = it },
                                        toggleModifier = Modifier.testTag("toggle_export_bot_tokens")
                                    )
                                }
                            },
                            confirmButton = {
                                TextButton(
                                    onClick = {
                                        showCatalogExportOptions = false
                                        onExportCatalog(exportIncludeApiKeys, exportIncludeBotTokens)
                                    },
                                    modifier = Modifier.testTag("btn_confirm_export_catalog")
                                ) {
                                    Text(com.example.ui.tr("Ekspor", "Export"), color = glass.accentCyan)
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { showCatalogExportOptions = false }) {
                                    Text(com.example.ui.tr("Batal", "Cancel"))
                                }
                            }
                        )
                    }

                    catalogImportPreview?.let { preview ->
                        LaunchedEffect(preview) {
                            importExactRestore = false
                            importKeepCurrentConfig = preview.destinationConfigured
                        }
                        AlertDialog(
                            onDismissRequest = onDismissCatalogImportPreview,
                            shape = RoundedCornerShape(28.dp),
                            containerColor = glass.dialogSurface,
                            titleContentColor = glass.textPrimary,
                            textContentColor = glass.textSecondary,
                            title = { Text(com.example.ui.tr("Impor Indeks", "Import Index")) },
                            text = {
                                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                                    Text(
                                        com.example.ui.tr(
                                            "Isi file: ${preview.itemCount} file, ${preview.folderCount} folder, ${preview.favoriteCount} Love, ${preview.hiddenCount} file tersembunyi, ${preview.tombstoneCount} arsip terhapus permanen" +
                                                (if (preview.hasSettings) ", pengaturan lengkap" else "") +
                                                (if (preview.hasApiKeys) ", API key" else "") +
                                                (if (preview.hasBotTokens) ", token bot" else "") + ".",
                                            "File contents: ${preview.itemCount} files, ${preview.folderCount} folders, ${preview.favoriteCount} Love, ${preview.hiddenCount} hidden files, ${preview.tombstoneCount} permanently-deleted records" +
                                                (if (preview.hasSettings) ", complete settings" else "") +
                                                (if (preview.hasApiKeys) ", API keys" else "") +
                                                (if (preview.hasBotTokens) ", bot tokens" else "") + "."
                                        )
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth().clickable { importExactRestore = false },
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        RadioButton(
                                            selected = !importExactRestore,
                                            onClick = { importExactRestore = false },
                                            modifier = Modifier.testTag("radio_import_merge")
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(com.example.ui.tr("Gabung", "Merge"), style = MaterialTheme.typography.titleSmall, color = glass.textPrimary)
                                            Text(
                                                com.example.ui.tr(
                                                    "Tambahkan isi file ke perangkat ini. File terhapus permanen di arsip tetap terhapus.",
                                                    "Add the file contents to this device. Permanently deleted files in the archive stay deleted."
                                                ),
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth().clickable(enabled = preview.exactAvailable) { importExactRestore = true },
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        RadioButton(
                                            selected = importExactRestore && preview.exactAvailable,
                                            onClick = { if (preview.exactAvailable) importExactRestore = true },
                                            enabled = preview.exactAvailable,
                                            modifier = Modifier.testTag("radio_import_exact")
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(com.example.ui.tr("Pulihkan Persis", "Exact Restore"), style = MaterialTheme.typography.titleSmall, color = glass.textPrimary)
                                            Text(
                                                when {
                                                    !preview.exactAvailable -> com.example.ui.tr(
                                                        "Hanya untuk indeks schema v2. File ini schema v${preview.schemaVersion}, jadi hanya bisa mode Gabung.",
                                                        "Only for schema v2 indexes. This file is schema v${preview.schemaVersion}, so Merge is the only mode."
                                                    )
                                                    importKeepCurrentConfig -> com.example.ui.tr(
                                                        "Katalog, folder, Love, dan file tersembunyi disamakan seperti perangkat asal, tetapi konfigurasi dan tampilan perangkat ini dipertahankan (jadi tidak 100%). Sekitar ${preview.exactRemovalEstimate} item lokal selesai yang tidak ada di file dibuang dari indeks saja (pesan Telegram tidak disentuh, file lokal tidak disembunyikan dan bisa muncul lagi sebagai belum tercadangkan kecuali ada di arsip terhapus).",
                                                        "Catalog, folders, Love, and hidden files are made like the source device, but this device's configuration and appearance are kept (so not 100%). About ${preview.exactRemovalEstimate} completed local items not in the file are removed from the index only (Telegram messages untouched, local files are not hidden and may reappear as not backed up unless they are in the deleted archive)."
                                                    )
                                                    else -> com.example.ui.tr(
                                                        "Perangkat ini dibuat 100% seperti perangkat asal: katalog, folder, Love, file tersembunyi, pengaturan, dan tampilan. Sekitar ${preview.exactRemovalEstimate} item lokal selesai yang tidak ada di file dibuang dari indeks saja (pesan Telegram tidak disentuh, file lokal tidak disembunyikan dan bisa muncul lagi sebagai belum tercadangkan kecuali ada di arsip terhapus).",
                                                        "This device is made 100% like the source device: catalog, folders, Love, hidden files, settings, and appearance. About ${preview.exactRemovalEstimate} completed local items not in the file are removed from the index only (Telegram messages untouched, local files are not hidden and may reappear as not backed up unless they are in the deleted archive)."
                                                    )
                                                },
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                        }
                                    }
                                    if (preview.exactAvailable && preview.exactSkippedActiveEstimate > 0) {
                                        Text(
                                            com.example.ui.tr(
                                                "${preview.exactSkippedActiveEstimate} item antrean/transfer aktif tidak dibuang mode Persis (tidak dibatalkan) dan tetap ada setelah impor.",
                                                "${preview.exactSkippedActiveEstimate} queued/active transfer items are not removed by Exact mode (not cancelled) and remain after import."
                                            ),
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                    if (preview.blockedByLocalTombstoneCount > 0) {
                                        Text(
                                            com.example.ui.tr(
                                                "${preview.blockedByLocalTombstoneCount} file di JSON ada di arsip terhapus permanen perangkat ini dan tidak akan dihidupkan lagi.",
                                                "${preview.blockedByLocalTombstoneCount} files in the JSON are in this device's permanently-deleted archive and will not be resurrected."
                                            ),
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        com.example.ui.tr(
                                            "Yang tidak ikut berpindah: sampul/cover dan file hasil restore di perangkat asal, izin folder SAF (pilih ulang), dan status verifikasi bot (bot hasil impor wajib diverifikasi ulang).",
                                            "What does not transfer: covers and restored files from the source device, SAF folder permissions (re-pick them), and bot verification status (imported bots must be re-verified)."
                                        ),
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    SettingToggleRow(
                                        title = com.example.ui.tr("Pertahankan konfigurasi sekarang", "Keep current configuration"),
                                        subtitle = com.example.ui.tr(
                                            "Pengaturan, bot, dan API key perangkat ini tidak ditimpa file. Katalog, folder, Love, dan arsip terhapus tetap diterapkan.",
                                            "This device's settings, bots, and API keys are not overwritten by the file. Catalog, folders, Love, and the deleted archive still apply."
                                        ),
                                        checked = importKeepCurrentConfig,
                                        onCheckedChange = { importKeepCurrentConfig = it },
                                        toggleModifier = Modifier.testTag("toggle_import_keep_config")
                                    )
                                    if (preview.watchedFolderNames.isNotEmpty()) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            com.example.ui.tr(
                                                "Folder pantauan SAF (${preview.watchedFolderNames.joinToString(", ")}) izinnya tidak bisa berpindah; pilih ulang foldernya di Pengaturan setelah impor.",
                                                "Watched SAF folders (${preview.watchedFolderNames.joinToString(", ")}) permissions cannot transfer; re-pick them in Settings after importing."
                                            ),
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                            },
                            confirmButton = {
                                TextButton(
                                    onClick = {
                                        onConfirmCatalogImport(importExactRestore && preview.exactAvailable, importKeepCurrentConfig)
                                    },
                                    modifier = Modifier.testTag("btn_confirm_import_catalog")
                                ) {
                                    Text(
                                        if (importExactRestore && preview.exactAvailable) com.example.ui.tr("Pulihkan Persis", "Exact Restore")
                                        else com.example.ui.tr("Gabung", "Merge"),
                                        color = glass.accentCyan
                                    )
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = onDismissCatalogImportPreview) {
                                    Text(com.example.ui.tr("Batal", "Cancel"))
                                }
                            }
                        )
                    }
                }
            }
            SettingsCategory.HIDDEN_FILES -> {
              if (pinMode != HiddenPinMode.NONE || (pinEnabled && !vaultUnlocked)) {
                item {
                    HiddenPinFlowCard(
                        mode = if (pinMode == HiddenPinMode.NONE) HiddenPinMode.UNLOCK else pinMode,
                        pinManager = pinManager,
                        busy = pinBusy,
                        error = pinError,
                        otpEntered = otpEntered,
                        onOtpEnteredChange = { otpEntered = it },
                        pendingNewPinLength = pendingNewPin.length.takeIf { it in 4..6 },
                        sessionEpoch = pinSessionEpoch,
                        onConfirmMatches = { pin -> pin == pendingNewPin },
                        onBusyChange = { pinBusy = it },
                        onErrorChange = { pinError = it },
                        onUnlocked = {
                            vaultUnlocked = true
                            pinMode = HiddenPinMode.NONE
                            pinError = null
                        },
                        onSetNewPinReady = { pin ->
                            pendingNewPin = pin
                            pinError = null
                            pinMode = HiddenPinMode.CONFIRM_NEW
                        },
                        onConfirmNewPin = { pin ->
                            if (pin == pendingNewPin) {
                                pinBusy = true
                                val epochAtStart = pinSessionEpoch
                                pinScope.launch {
                                    try {
                                        pinManager.setPin(pin)
                                        pinEnabled = true
                                        vaultUnlocked = pinForeground() && epochAtStart == pinSessionEpoch
                                        pendingNewPin = ""
                                        pinMode = HiddenPinMode.NONE
                                        pinError = null
                                    } finally {
                                        pinBusy = false
                                    }
                                }
                            } else {
                                pendingNewPin = ""
                                pinError = com.example.ui.tr(
                                    "PIN tidak sama, ulangi dari awal.",
                                    "PINs do not match, start over."
                                )
                                pinMode = HiddenPinMode.SET_NEW
                            }
                        },
                        onVerifiedForChange = {
                            pinError = null
                            pinMode = HiddenPinMode.SET_NEW
                        },
                        onVerifiedForDisable = {
                            pinBusy = true
                            val epochAtStart = pinSessionEpoch
                            pinScope.launch {
                                try {
                                    pinManager.disablePin()
                                    pinEnabled = false
                                    vaultUnlocked = pinForeground() && epochAtStart == pinSessionEpoch
                                    pinMode = HiddenPinMode.NONE
                                    pinError = null
                                } finally {
                                    pinBusy = false
                                }
                            }
                        },
                        onForgotPin = { purpose ->
                            otpPurpose = purpose
                            otpEntered = ""
                            otpRecoveryDismissed = false
                            pinError = null
                            pinMode = HiddenPinMode.OTP
                        },
                        onOtpVerified = {
                            otpEntered = ""
                            pinError = null
                            when (otpPurpose) {
                                HiddenOtpPurpose.UNLOCK ->
                                    pinMode = HiddenPinMode.RESET_CHOICE
                                HiddenOtpPurpose.CHANGE ->
                                    pinMode = HiddenPinMode.SET_NEW
                                HiddenOtpPurpose.DISABLE -> {
                                    pinBusy = true
                                    val epochAtStart = pinSessionEpoch
                                    pinScope.launch {
                                        try {
                                            pinManager.disablePin()
                                            pinEnabled = false
                                            vaultUnlocked = pinForeground() && epochAtStart == pinSessionEpoch
                                            pinMode = HiddenPinMode.NONE
                                        } finally {
                                            pinBusy = false
                                        }
                                    }
                                }
                            }
                        },
                        onResetChoiceNewPin = {
                            pinError = null
                            pinMode = HiddenPinMode.SET_NEW
                        },
                        onResetChoiceDisable = {
                            pinBusy = true
                            val epochAtStart = pinSessionEpoch
                            pinScope.launch {
                                try {
                                    pinManager.disablePin()
                                    pinEnabled = false
                                    vaultUnlocked = pinForeground() && epochAtStart == pinSessionEpoch
                                    pinMode = HiddenPinMode.NONE
                                    pinError = null
                                } finally {
                                    pinBusy = false
                                }
                            }
                        },
                        onCancel = {
                            if (pinMode == HiddenPinMode.OTP) {
                                otpRecoveryDismissed = true
                            }
                            pinMode = HiddenPinMode.NONE
                            otpEntered = ""
                            pendingNewPin = ""
                            pinError = null
                            if (!pinEnabled) vaultUnlocked = true
                        }
                    )
                }
              } else {
                item {
                    LiquidGlassCard {
                        LiquidSectionHeader(
                            icon = Icons.Default.VisibilityOff,
                            title = com.example.ui.tr("File Tersembunyi", "Hidden Files"),
                            subtitle = if (pinEnabled) com.example.ui.tr("PIN aktif", "PIN on") else com.example.ui.tr("PIN mati", "PIN off"),
                            iconTint = glass.accentViolet
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = com.example.ui.tr(
                                "File di sini disembunyikan dari Koleksi, pencarian, dan hitungan Beranda. Ini bukan enkripsi: file tetap terlihat di galeri perangkat dan di chat tujuan backup, dan auto-backup tetap berjalan.",
                                "Files here are hidden from the Collection, search, and Home counts. This is not encryption: files stay visible in the device gallery and the backup chat, and auto-backup keeps running."
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textSecondary
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        if (!pinEnabled) {
                            LiquidGlassButton(
                                text = com.example.ui.tr("Aktifkan PIN", "Enable PIN"),
                                icon = Icons.Default.Lock,
                                testTag = "btn_hidden_enable_pin",
                                onClick = { showPinActivationWarnings = true }
                            )
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                LiquidGlassButton(
                                    text = com.example.ui.tr("Ganti PIN", "Change PIN"),
                                    icon = Icons.Default.Key,
                                    isPrimary = false,
                                    testTag = "btn_hidden_change_pin",
                                    onClick = {
                                        pinError = null
                                        pinMode = HiddenPinMode.VERIFY_CHANGE
                                    }
                                )
                                LiquidGlassButton(
                                    text = com.example.ui.tr("Matikan PIN", "Disable PIN"),
                                    icon = Icons.Default.Lock,
                                    isPrimary = false,
                                    testTag = "btn_hidden_disable_pin",
                                    onClick = {
                                        pinError = null
                                        pinMode = HiddenPinMode.VERIFY_DISABLE
                                    }
                                )
                            }
                        }
                    }
                }
                item {
                    LiquidHorizontalChipRow(
                        modifier = Modifier.fillMaxWidth(),
                        rowModifier = Modifier.testTag("hidden_vault_tabs")
                    ) {
                        HiddenVaultTab.entries.forEach { tab ->
                            val selected = tab == hiddenVaultTab
                            val count = hiddenItemsByTab[tab]?.size ?: 0
                            Column(
                                modifier = Modifier
                                    .clickable { hiddenVaultTab = tab }
                                    .padding(horizontal = 4.dp, vertical = 6.dp)
                                    .testTag("hidden_tab_${tab.name.lowercase()}"),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "${tab.label} ($count)",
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
                }
                val visibleHiddenItems = hiddenItemsByTab[hiddenVaultTab].orEmpty()
                if (visibleHiddenItems.isEmpty()) {
                    item {
                        LiquidGlassCard {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    Icons.Default.VisibilityOff,
                                    contentDescription = null,
                                    tint = glass.accentCyan,
                                    modifier = Modifier.size(44.dp)
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    if (hiddenItems.isEmpty()) {
                                        com.example.ui.tr("Belum Ada File Tersembunyi", "No Hidden Files Yet")
                                    } else {
                                        com.example.ui.tr(
                                            "Belum Ada ${hiddenVaultTab.label} Tersembunyi",
                                            "No Hidden ${hiddenVaultTab.labelEn} Yet"
                                        )
                                    },
                                    style = MaterialTheme.typography.titleLarge,
                                    color = glass.textPrimary,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    com.example.ui.tr(
                                        "Sembunyikan file dari menu titik tiga di Koleksi, lalu file itu hanya bisa dibuka dari sini.",
                                        "Hide a file from the three-dot menu in the Collection, and it can only be opened from here."
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = glass.textSecondary,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    items(
                        items = visibleHiddenItems.chunked(3),
                        key = { row -> "hidden_row_" + row.joinToString("_") { it.id } }
                    ) { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowItems.forEach { item ->
                                HiddenVaultGridCell(
                                    item = item,
                                    isFavorite = collectionItemKey(item) in hiddenFavoriteItemKeys,
                                    modifier = Modifier.weight(1f),
                                    onClick = { onHiddenItemClick(item) },
                                    onUnhide = { onUnhideItem(item) },
                                    onToggleFavorite = { onToggleHiddenFavorite(item) },
                                    onViewDetail = { onViewHiddenDetail(item) },
                                    onDelete = { onDeleteHiddenItem(item) }
                                )
                            }
                            repeat(3 - rowItems.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
              }
            }
            SettingsCategory.EQUALIZER -> {
                item {
                    LiquidGlassCard {
                        LiquidSectionHeader(
                            icon = Icons.Default.Equalizer,
                            title = com.example.ui.tr("Equalizer Musik", "Music Equalizer"),
                            subtitle = com.example.ui.tr("Atur suara pemutar musik Keepbox", "Shape the sound of the Keepbox music player"),
                            iconTint = glass.accentCyan
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        // Slider live: nilai diterapkan ke mesin selagi jari
                        // menggeser (throttle 50 ms), bukan menunggu dilepas,
                        // agar perubahan langsung terdengar saat mencari nada.
                        // State lokal tidak di-key ke settings agar tidak
                        // melompat balik oleh emisi prefs di tengah geseran;
                        // sinkronisasi dari luar hanya saat tidak digeser.
                        val eqLiveThrottle = remember { EqLiveThrottle() }
                        var draggingEqSlider by remember { mutableStateOf<String?>(null) }
                        var localBassDb by remember {
                            mutableStateOf((settings.eqBassBoostMb / 100f).coerceIn(0f, 12f))
                        }
                        var localTrebleDb by remember {
                            mutableStateOf((settings.eqTrebleBoostMb / 100f).coerceIn(0f, 12f))
                        }
                        var localPreampDb by remember {
                            mutableStateOf((settings.eqPreampGainMb / 100f).coerceIn(-10f, 10f))
                        }
                        var localBandLevelsDb by remember {
                            mutableStateOf(
                                (settings.eqBandLevelsMb + List(5) { 0 }).take(5)
                                    .map { (it / 100f).coerceIn(-12f, 12f) }
                            )
                        }
                        LaunchedEffect(settings.eqBassBoostMb) {
                            if (draggingEqSlider != "bass") {
                                localBassDb = (settings.eqBassBoostMb / 100f).coerceIn(0f, 12f)
                            }
                        }
                        LaunchedEffect(settings.eqTrebleBoostMb) {
                            if (draggingEqSlider != "treble") {
                                localTrebleDb = (settings.eqTrebleBoostMb / 100f).coerceIn(0f, 12f)
                            }
                        }
                        LaunchedEffect(settings.eqPreampGainMb) {
                            if (draggingEqSlider != "preamp") {
                                localPreampDb = (settings.eqPreampGainMb / 100f).coerceIn(-10f, 10f)
                            }
                        }
                        LaunchedEffect(settings.eqBandLevelsMb) {
                            if (draggingEqSlider?.startsWith("band") != true) {
                                localBandLevelsDb = (settings.eqBandLevelsMb + List(5) { 0 }).take(5)
                                    .map { (it / 100f).coerceIn(-12f, 12f) }
                            }
                        }
                        SettingToggleRow(
                            title = com.example.ui.tr("Aktifkan Equalizer", "Enable Equalizer"),
                            subtitle = com.example.ui.tr("Berlaku untuk musik yang diputar di Keepbox. Bass Boost dan Treble Boost berdiri sendiri: mengubahnya tidak mengubah preset/slider band, dan sebaliknya. Semuanya ikut mati saat equalizer dimatikan.", "Applies to music played in Keepbox. Bass Boost and Treble Boost are independent: changing them does not change the preset/band sliders, and vice versa. Everything turns off with the equalizer."),
                            checked = settings.eqEnabled,
                            onCheckedChange = { enabled ->
                                onChangeEqSettings(enabled, settings.eqPreset, settings.eqBandLevelsMb)
                            }
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        // Preset lembut (puncak ≤ +6 dB, langkah 0,5 dB):
                        // karakter terasa tanpa cempreng/kasar. Hipdut:
                        // bass nendang + vokal maju + kilau secukupnya.
                        val presets = remember {
                            listOf(
                                "FLAT" to listOf(0, 0, 0, 0, 0),
                                "HIPDUT" to listOf(600, 400, -100, 350, 450),
                                "BASS" to listOf(550, 350, -50, -200, -300),
                                "TREBLE" to listOf(-300, -150, 0, 300, 500),
                                "VOKAL" to listOf(-300, -100, 400, 500, 50),
                                "POP" to listOf(300, 50, 150, 300, 400),
                                "ROCK" to listOf(500, 200, -200, 300, 500)
                            )
                        }
                        Text("Preset", style = MaterialTheme.typography.titleSmall, color = glass.textPrimary)
                        Spacer(modifier = Modifier.height(8.dp))
                        androidx.compose.foundation.layout.FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            presets.forEach { (name, levels) ->
                                LiquidOptionChip(
                                    label = eqPresetDisplayName(name),
                                    selected = settings.eqPreset == name,
                                    onClick = {
                                        localBandLevelsDb = levels.map { it / 100f }
                                        onChangeEqSettings(true, name, levels)
                                    },
                                    testTag = "eq_preset_${name.lowercase()}"
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        // Bass/Treble Boost: slider 0..+12 dB yang berdiri
                        // sendiri. Menggesernya hanya menulis setelan boost
                        // terkait (dan menyalakan saklar master); preset dan
                        // slider band di bawah tidak ikut berubah.
                        Text(
                            com.example.ui.tr("Boost terpisah dari preset & slider band di bawah.", "Boosts are separate from the preset and band sliders below."),
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textSecondary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                com.example.ui.tr("Bass Boost", "Bass Boost"),
                                style = MaterialTheme.typography.bodyMedium,
                                color = glass.textPrimary
                            )
                            Text(
                                formatEqDb(localBassDb),
                                style = MaterialTheme.typography.bodyMedium,
                                color = glass.textSecondary
                            )
                        }
                        Slider(
                            value = localBassDb,
                            onValueChange = { value ->
                                draggingEqSlider = "bass"
                                localBassDb = value
                                if (eqLiveThrottle.shouldApply()) {
                                    onChangeEqBassBoost((value * 100).roundToInt())
                                }
                            },
                            onValueChangeFinished = {
                                draggingEqSlider = null
                                onChangeEqBassBoost((localBassDb * 100).roundToInt())
                            },
                            valueRange = 0f..12f,
                            steps = 11,
                            colors = SliderDefaults.colors(
                                thumbColor = glass.accentCyan,
                                activeTrackColor = glass.accentCyan
                            ),
                            modifier = Modifier.testTag("eq_bass_boost")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                com.example.ui.tr("Treble Boost", "Treble Boost"),
                                style = MaterialTheme.typography.bodyMedium,
                                color = glass.textPrimary
                            )
                            Text(
                                formatEqDb(localTrebleDb),
                                style = MaterialTheme.typography.bodyMedium,
                                color = glass.textSecondary
                            )
                        }
                        Slider(
                            value = localTrebleDb,
                            onValueChange = { value ->
                                draggingEqSlider = "treble"
                                localTrebleDb = value
                                if (eqLiveThrottle.shouldApply()) {
                                    onChangeEqTrebleBoost((value * 100).roundToInt())
                                }
                            },
                            onValueChangeFinished = {
                                draggingEqSlider = null
                                onChangeEqTrebleBoost((localTrebleDb * 100).roundToInt())
                            },
                            valueRange = 0f..12f,
                            steps = 11,
                            colors = SliderDefaults.colors(
                                thumbColor = glass.accentCyan,
                                activeTrackColor = glass.accentCyan
                            ),
                            modifier = Modifier.testTag("eq_treble_boost")
                        )
                        // Penguat suara (preamp/trim) -10..+10 dB, hanya
                        // berlaku saat EQ menyala. Bawaan +3 dB
                        // mengompensasi headroom EQ. Berdiri sendiri dari
                        // preset/band dan Bass/Treble Boost; mesin membatasi
                        // total stack +9 dB per region agar tidak pecah.
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                com.example.ui.tr("Penguat Suara", "Volume Boost"),
                                style = MaterialTheme.typography.bodyMedium,
                                color = glass.textPrimary
                            )
                            Text(
                                formatEqDb(localPreampDb),
                                style = MaterialTheme.typography.bodyMedium,
                                color = glass.textSecondary
                            )
                        }
                        Text(
                            com.example.ui.tr(
                                "Mengembalikan volume yang hilang saat equalizer menyala. Hanya berlaku saat equalizer aktif; terlalu tinggi bisa membuat suara pecah, jadi dibatasi otomatis bila band/boost sudah tinggi.",
                                "Restores volume lost while the equalizer is on. Applies only while the equalizer is active; too much can distort, so it is limited automatically when bands/boosts are already high."
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textSecondary
                        )
                        Slider(
                            value = localPreampDb,
                            onValueChange = { value ->
                                draggingEqSlider = "preamp"
                                localPreampDb = value
                                if (eqLiveThrottle.shouldApply()) {
                                    onChangeEqPreampGain((value * 100).roundToInt())
                                }
                            },
                            onValueChangeFinished = {
                                draggingEqSlider = null
                                onChangeEqPreampGain((localPreampDb * 100).roundToInt())
                            },
                            valueRange = -10f..10f,
                            steps = 19,
                            colors = SliderDefaults.colors(
                                thumbColor = glass.accentCyan,
                                activeTrackColor = glass.accentCyan
                            ),
                            modifier = Modifier.testTag("eq_preamp_gain")
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        val bandLabels = listOf("60 Hz", "230 Hz", "910 Hz", com.example.ui.tr("3,6 kHz", "3.6 kHz"), "14 kHz")
                        bandLabels.forEachIndexed { index, label ->
                            val levelDb = localBandLevelsDb.getOrElse(index) { 0f }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(label, style = MaterialTheme.typography.bodyMedium, color = glass.textPrimary)
                                Text(
                                    formatEqDb(levelDb),
                                    style = MaterialTheme.typography.bodyMedium, color = glass.textSecondary
                                )
                            }
                            Slider(
                                value = levelDb,
                                onValueChange = { value ->
                                    draggingEqSlider = "band$index"
                                    val newLevelsDb = localBandLevelsDb.toMutableList()
                                    while (newLevelsDb.size < 5) newLevelsDb.add(0f)
                                    newLevelsDb[index] = value
                                    localBandLevelsDb = newLevelsDb
                                    if (eqLiveThrottle.shouldApply()) {
                                        onChangeEqSettings(
                                            true, "CUSTOM",
                                            newLevelsDb.map { (it * 100).roundToInt() }
                                        )
                                    }
                                },
                                onValueChangeFinished = {
                                    draggingEqSlider = null
                                    onChangeEqSettings(
                                        true, "CUSTOM",
                                        localBandLevelsDb.map { (it * 100).roundToInt() }
                                    )
                                },
                                valueRange = -12f..12f,
                                steps = 47,
                                colors = SliderDefaults.colors(
                                    thumbColor = glass.accentCyan,
                                    activeTrackColor = glass.accentCyan
                                ),
                                modifier = Modifier.testTag("eq_band_$index")
                            )
                        }
                    }
                }
            }

            SettingsCategory.LANGUAGE -> {
                item {
                    LiquidGlassCard {
                        LiquidSectionHeader(
                            icon = Icons.Default.Language,
                            title = com.example.ui.tr("Bahasa Aplikasi", "App Language"),
                            subtitle = com.example.ui.tr("Bahasa tampilan Keepbox", "Keepbox display language"),
                            iconTint = glass.accentCyan
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LiquidOptionChip(
                                label = "Indonesia",
                                selected = settings.appLanguage != "en",
                                onClick = { onChangeAppLanguage("id") },
                                testTag = "app_language_id"
                            )
                            LiquidOptionChip(
                                label = "English",
                                selected = settings.appLanguage == "en",
                                onClick = { onChangeAppLanguage("en") },
                                testTag = "app_language_en"
                            )
                        }
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 14.dp),
                            color = glass.divider
                        )
                        Text(
                            com.example.ui.tr("Bahasa Terjemahan Lirik", "Lyrics Translation Language"),
                            style = MaterialTheme.typography.titleSmall, color = glass.textPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            com.example.ui.tr(
                                "Pilih Mati untuk menyembunyikan tombol Terjemahkan di pemutar musik.",
                                "Choose Off to hide the Translate button in the music player."
                            ),
                            style = MaterialTheme.typography.bodySmall, color = glass.textSecondary
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        val targetLanguages = remember {
                            listOf(
                                "off" to "Mati / Off", "id" to "Indonesia", "en" to "English",
                                "ms" to "Melayu", "ja" to "日本語", "ko" to "한국어",
                                "zh" to "中文", "ar" to "العربية", "es" to "Español",
                                "fr" to "Français", "de" to "Deutsch", "pt" to "Português",
                                "ru" to "Русский", "hi" to "हिन्दी", "th" to "ไทย",
                                "vi" to "Tiếng Việt"
                            )
                        }
                        androidx.compose.foundation.layout.FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            targetLanguages.forEach { (code, label) ->
                                LiquidOptionChip(
                                    label = label,
                                    selected = settings.lyricsTargetLanguage == code,
                                    onClick = { onChangeLyricsTargetLanguage(code) },
                                    testTag = "lyrics_target_$code"
                                )
                            }
                        }

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 14.dp),
                            color = glass.divider
                        )
                        Text(
                            com.example.ui.tr("Sumber Terjemahan Lirik", "Lyrics Translation Source"),
                            style = MaterialTheme.typography.titleSmall, color = glass.textPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            com.example.ui.tr(
                                "MyMemory gratis tanpa kunci. AI memakai kunci API milikmu sendiri dan hasil terjemahannya lebih natural; bila AI gagal, otomatis memakai MyMemory.",
                                "MyMemory is free with no key. AI uses your own API key for more natural results; if AI fails, MyMemory is used automatically."
                            ),
                            style = MaterialTheme.typography.bodySmall, color = glass.textSecondary
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LiquidOptionChip(
                                label = "MyMemory",
                                selected = settings.lyricsTranslationSource != "ai",
                                onClick = { onChangeLyricsTranslationSource("mymemory") },
                                testTag = "lyrics_source_mymemory"
                            )
                            LiquidOptionChip(
                                label = "AI",
                                selected = settings.lyricsTranslationSource == "ai",
                                onClick = { onChangeLyricsTranslationSource("ai") },
                                testTag = "lyrics_source_ai"
                            )
                        }
                        if (settings.lyricsTranslationSource == "ai") {
                            val aiScope = rememberCoroutineScope()
                            val aiContext = LocalContext.current
                            // Draft: semua perubahan di bagian ini HANYA
                            // tersimpan lewat tombol Simpan. Keluar sub-
                            // halaman / pindah tab tanpa Simpan = draft
                            // dibuang, kembali ke nilai tersimpan (kunci
                            // remember memakai isActive + nilai tersimpan).
                            var aiProviderDraft by remember(isActive, settings.lyricsAiProvider) {
                                mutableStateOf(settings.lyricsAiProvider)
                            }
                            var aiKeyInput by remember(isActive, settings.lyricsAiProvider) {
                                mutableStateOf("")
                            }
                            var aiKeyVisible by remember(isActive, settings.lyricsAiProvider) {
                                mutableStateOf(false)
                            }
                            // Kunci tersimpan yang sedang ditampilkan mata;
                            // hanya di memori layar, tidak pernah di-log.
                            var aiRevealedSavedKey by remember(isActive, settings.lyricsAiProvider) {
                                mutableStateOf<String?>(null)
                            }
                            var aiModelInput by remember(isActive, settings.lyricsAiModel) {
                                mutableStateOf(settings.lyricsAiModel)
                            }
                            var aiBaseUrlInput by remember(isActive, settings.lyricsAiBaseUrl) {
                                mutableStateOf(settings.lyricsAiBaseUrl)
                            }
                            var aiTemperature by remember(isActive, settings.lyricsAiTemperature) {
                                mutableStateOf(settings.lyricsAiTemperature)
                            }
                            var aiCustomInstructionInput by remember(
                                isActive, settings.lyricsAiCustomInstruction
                            ) {
                                mutableStateOf(settings.lyricsAiCustomInstruction)
                            }
                            var aiTesting by remember { mutableStateOf(false) }
                            var aiTestResult by remember { mutableStateOf<String?>(null) }
                            var aiSavedNote by remember { mutableStateOf(false) }
                            val providerDefaults = mapOf(
                                "gemini" to "gemini-2.5-flash",
                                "openai" to "gpt-4o-mini",
                                "custom" to ""
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            androidx.compose.foundation.layout.FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(
                                    "gemini" to "Gemini",
                                    "openai" to "OpenAI-compatible",
                                    "custom" to "Custom"
                                ).forEach { (providerId, label) ->
                                    LiquidOptionChip(
                                        label = label,
                                        selected = aiProviderDraft == providerId,
                                        onClick = {
                                            val oldDefault = providerDefaults[aiProviderDraft] ?: ""
                                            aiProviderDraft = providerId
                                            aiKeyInput = ""
                                            aiRevealedSavedKey = null
                                            aiKeyVisible = false
                                            aiSavedNote = false
                                            if (aiModelInput.isBlank() || aiModelInput == oldDefault) {
                                                aiModelInput = providerDefaults[providerId] ?: ""
                                            }
                                        },
                                        testTag = "lyrics_ai_provider_$providerId"
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            val aiSavedKeyExists = aiProviderDraft in lyricsAiProvidersWithKey
                            val aiKeyDisplayValue = when {
                                aiKeyInput.isNotEmpty() -> aiKeyInput
                                aiRevealedSavedKey != null -> aiRevealedSavedKey!!
                                aiSavedKeyExists -> com.example.media.ai.LYRICS_AI_MASKED_KEY
                                else -> ""
                            }
                            OutlinedTextField(
                                value = aiKeyDisplayValue,
                                onValueChange = { newValue ->
                                    aiKeyInput = com.example.media.ai.lyricsAiKeyInputFromEdit(newValue)
                                    if (aiKeyInput.isNotEmpty()) aiRevealedSavedKey = null
                                    aiSavedNote = false
                                },
                                modifier = Modifier.fillMaxWidth().testTag("input_lyrics_ai_key"),
                                label = { Text(com.example.ui.tr("Kunci API", "API Key")) },
                                placeholder = {
                                    Text(
                                        if (aiSavedKeyExists) {
                                            com.example.ui.tr(
                                                "Tersimpan terenkripsi, ketik untuk mengganti",
                                                "Saved encrypted, type to replace"
                                            )
                                        } else {
                                            com.example.ui.tr("Tempel kunci API kamu", "Paste your API key")
                                        }
                                    )
                                },
                                leadingIcon = {
                                    Icon(Icons.Default.Key, contentDescription = null, tint = glass.accentCyan)
                                },
                                trailingIcon = {
                                    IconButton(onClick = {
                                        when {
                                            aiRevealedSavedKey != null -> {
                                                aiRevealedSavedKey = null
                                                aiKeyVisible = false
                                            }
                                            aiKeyInput.isEmpty() && aiSavedKeyExists -> {
                                                val providerId = aiProviderDraft
                                                aiScope.launch {
                                                    val saved = kotlinx.coroutines.withContext(
                                                        kotlinx.coroutines.Dispatchers.IO
                                                    ) {
                                                        runCatching {
                                                            com.example.security.SecureTokenStore(
                                                                aiContext.applicationContext
                                                            ).getLyricsAiApiKey(providerId)
                                                        }.getOrNull()
                                                    }
                                                    if (!saved.isNullOrBlank()) {
                                                        aiRevealedSavedKey = saved
                                                        aiKeyVisible = true
                                                    }
                                                }
                                            }
                                            else -> aiKeyVisible = !aiKeyVisible
                                        }
                                    }) {
                                        Icon(
                                            if (aiKeyVisible) Icons.Default.VisibilityOff
                                            else Icons.Default.Visibility,
                                            contentDescription = com.example.ui.tr(
                                                if (aiKeyVisible) "Sembunyikan kunci" else "Lihat kunci",
                                                if (aiKeyVisible) "Hide key" else "Show key"
                                            ),
                                            tint = glass.textSecondary
                                        )
                                    }
                                },
                                visualTransformation = if (aiKeyVisible) {
                                    VisualTransformation.None
                                } else {
                                    PasswordVisualTransformation()
                                },
                                singleLine = true,
                                shape = TextFieldShape16,
                                colors = inputColors
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedTextField(
                                value = aiModelInput,
                                onValueChange = { aiModelInput = it; aiSavedNote = false },
                                modifier = Modifier.fillMaxWidth().testTag("input_lyrics_ai_model"),
                                label = { Text("Model") },
                                placeholder = {
                                    Text(providerDefaults[aiProviderDraft]?.ifBlank { "model" } ?: "model")
                                },
                                singleLine = true,
                                shape = TextFieldShape16,
                                colors = inputColors
                            )
                            if (aiProviderDraft != "gemini") {
                                Spacer(modifier = Modifier.height(10.dp))
                                OutlinedTextField(
                                    value = aiBaseUrlInput,
                                    onValueChange = { aiBaseUrlInput = it; aiSavedNote = false },
                                    modifier = Modifier.fillMaxWidth().testTag("input_lyrics_ai_base_url"),
                                    label = { Text("Base URL") },
                                    placeholder = {
                                        Text(
                                            if (aiProviderDraft == "openai") {
                                                "https://api.openai.com/v1"
                                            } else {
                                                "https://contoh.com/v1"
                                            }
                                        )
                                    },
                                    singleLine = true,
                                    shape = TextFieldShape16,
                                    colors = inputColors
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    com.example.ui.tr("Temperatur", "Temperature"),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = glass.textPrimary
                                )
                                Text(
                                    String.format(java.util.Locale.US, "%.2f", aiTemperature),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = glass.textSecondary
                                )
                            }
                            Slider(
                                value = aiTemperature,
                                onValueChange = { aiTemperature = it },
                                onValueChangeFinished = { aiSavedNote = false },
                                valueRange = 0f..2f,
                                colors = SliderDefaults.colors(
                                    thumbColor = glass.accentCyan,
                                    activeTrackColor = glass.accentCyan
                                ),
                                modifier = Modifier.testTag("lyrics_ai_temperature")
                            )
                            if (aiTemperature > 0.8f) {
                                Text(
                                    com.example.ui.tr(
                                        "Temperatur tinggi lebih puitis, tapi baris terjemahan bisa tidak konsisten.",
                                        "High temperature is more poetic, but translated lines may become inconsistent."
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = glass.textSecondary
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedTextField(
                                value = aiCustomInstructionInput,
                                onValueChange = {
                                    aiCustomInstructionInput = it.take(
                                        com.example.media.ai
                                            .LYRICS_AI_CUSTOM_INSTRUCTION_MAX_CHARS
                                    )
                                    aiSavedNote = false
                                },
                                modifier = Modifier.fillMaxWidth()
                                    .testTag("input_lyrics_ai_custom_instruction"),
                                label = {
                                    Text(
                                        com.example.ui.tr(
                                            "Instruksi Tambahan", "Additional Instruction"
                                        )
                                    )
                                },
                                placeholder = {
                                    Text(
                                        com.example.ui.tr(
                                            "cth. terjemahannya harus 100% betul, tetap puitis",
                                            "e.g. keep it 100% accurate, stay poetic"
                                        )
                                    )
                                },
                                supportingText = {
                                    Text(
                                        com.example.ui.tr(
                                            "Gaya terjemahan versimu sendiri. Kosongkan untuk bawaan. " +
                                                "Hasil lama dengan instruksi berbeda diterjemahkan ulang.",
                                            "Your own translation style. Leave empty for the default. " +
                                                "Results with a different instruction are translated again."
                                        )
                                    )
                                },
                                minLines = 2,
                                maxLines = 4,
                                shape = TextFieldShape16,
                                colors = inputColors
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                com.example.ui.tr(
                                    "Lirik dikirim ke provider AI pilihanmu saat terjemahan dimuat, termasuk otomatis bila mode terjemahan masih menyala. Kunci API disimpan terenkripsi di perangkat, terpisah per provider.",
                                    "Lyrics are sent to your chosen AI provider when translation loads, including automatically while translation mode stays on. Your API key is stored encrypted on this device, separately per provider."
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.textSecondary
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                LiquidGlassButton(
                                    text = com.example.ui.tr("Simpan", "Save"),
                                    onClick = {
                                        onChangeLyricsAiProvider(aiProviderDraft)
                                        onChangeLyricsAiModel(aiModelInput)
                                        onChangeLyricsAiBaseUrl(aiBaseUrlInput)
                                        onChangeLyricsAiTemperature(aiTemperature)
                                        onChangeLyricsAiCustomInstruction(
                                            aiCustomInstructionInput
                                        )
                                        if (aiKeyInput.isNotBlank()) {
                                            onSaveLyricsAiApiKey(aiProviderDraft, aiKeyInput)
                                            aiKeyInput = ""
                                        }
                                        aiRevealedSavedKey = null
                                        aiKeyVisible = false
                                        aiSavedNote = true
                                    },
                                    modifier = Modifier.weight(1f),
                                    testTag = "btn_save_lyrics_ai"
                                )
                                LiquidGlassButton(
                                    text = if (aiTesting) {
                                        com.example.ui.tr("Menguji...", "Testing...")
                                    } else {
                                        com.example.ui.tr("Tes Koneksi", "Test Connection")
                                    },
                                    onClick = {
                                        if (!aiTesting) {
                                            aiTesting = true
                                            aiTestResult = null
                                            val providerId = aiProviderDraft
                                            val model = aiModelInput
                                            val baseUrl = aiBaseUrlInput
                                            val temperature = aiTemperature
                                            val customInstruction = aiCustomInstructionInput
                                            val keyInput = aiKeyInput
                                            val target = settings.lyricsTargetLanguage
                                                .takeIf { it != "off" } ?: "id"
                                            aiScope.launch {
                                                val result = kotlinx.coroutines.withContext(
                                                    kotlinx.coroutines.Dispatchers.IO
                                                ) {
                                                    val key = keyInput.trim().ifBlank {
                                                        runCatching {
                                                            com.example.security.SecureTokenStore(
                                                                aiContext.applicationContext
                                                            ).getLyricsAiApiKey(providerId)
                                                        }.getOrNull() ?: ""
                                                    }
                                                    com.example.media.ai.LyricsAiTranslator.testConnection(
                                                        com.example.media.ai.LyricsAiConfig(
                                                            provider = com.example.media.ai.LyricsAiProvider
                                                                .fromId(providerId),
                                                            model = model,
                                                            baseUrl = baseUrl,
                                                            temperature = temperature,
                                                            customInstruction = customInstruction
                                                        ),
                                                        key,
                                                        target
                                                    )
                                                }
                                                aiTesting = false
                                                aiTestResult = if (result.isSuccess) {
                                                    com.example.ui.tr("Berhasil: ", "Success: ") +
                                                        (result.text ?: "")
                                                } else {
                                                    when (result.error) {
                                                        com.example.media.ai.LyricsAiError.INVALID_KEY ->
                                                            com.example.ui.tr(
                                                                "Kunci API salah atau tidak diterima.",
                                                                "API key is wrong or was rejected."
                                                            )
                                                        com.example.media.ai.LyricsAiError.QUOTA,
                                                        com.example.media.ai.LyricsAiError.RATE_LIMIT ->
                                                            com.example.ui.tr(
                                                                "Kuota AI habis atau kena batas. Coba lagi nanti.",
                                                                "AI quota is used up or rate limited. Try again later."
                                                            )
                                                        com.example.media.ai.LyricsAiError.TIMEOUT ->
                                                            com.example.ui.tr(
                                                                "Koneksi ke AI timeout. Cek internet lalu coba lagi.",
                                                                "AI connection timed out. Check your internet and retry."
                                                            )
                                                        com.example.media.ai.LyricsAiError.NETWORK ->
                                                            com.example.ui.tr(
                                                                "Tidak bisa menjangkau AI. Cek koneksi internet.",
                                                                "Could not reach the AI. Check your internet connection."
                                                            )
                                                        com.example.media.ai.LyricsAiError.REGION ->
                                                            com.example.ui.tr(
                                                                "Provider menolak dari wilayah ini.",
                                                                "The provider rejected requests from this region."
                                                            )
                                                        com.example.media.ai.LyricsAiError.BAD_CONFIG ->
                                                            com.example.ui.tr(
                                                                "Model, base URL, atau kunci belum lengkap.",
                                                                "Model, base URL, or key is incomplete."
                                                            )
                                                        else -> com.example.ui.tr(
                                                            "Tes gagal. Periksa kunci, model, dan base URL.",
                                                            "Test failed. Check the key, model, and base URL."
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                    isPrimary = false,
                                    enabled = !aiTesting,
                                    testTag = "btn_test_lyrics_ai"
                                )
                            }
                            if (aiSavedKeyExists) {
                                Spacer(modifier = Modifier.height(8.dp))
                                LiquidGlassButton(
                                    text = com.example.ui.tr(
                                        "Hapus Kunci Provider Ini", "Delete This Provider's Key"
                                    ),
                                    onClick = {
                                        onClearLyricsAiApiKey(aiProviderDraft)
                                        aiKeyInput = ""
                                        aiRevealedSavedKey = null
                                        aiKeyVisible = false
                                        aiSavedNote = false
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    isPrimary = false,
                                    testTag = "btn_clear_lyrics_ai_key"
                                )
                            }
                            if (aiProviderDraft != "gemini" &&
                                aiBaseUrlInput.trim().startsWith("http://")
                            ) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    com.example.ui.tr(
                                        "Base URL http:// mengirim kunci tanpa enkripsi. Pakai hanya untuk server lokalmu sendiri.",
                                        "An http:// base URL sends your key unencrypted. Use it only for your own local server."
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = glass.textSecondary
                                )
                            }
                            if (aiSavedNote) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    com.example.ui.tr("Pengaturan AI tersimpan.", "AI settings saved."),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = glass.accentCyan
                                )
                            }
                            aiTestResult?.let { resultText ->
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    resultText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = glass.textSecondary,
                                    modifier = Modifier.testTag("lyrics_ai_test_result")
                                )
                            }
                        }
                    }
                }
            }

            SettingsCategory.APPEARANCE -> {
                // Section 5: Tema Liquid Glass & Transparansi Batasan Platform
                item {
                    LiquidGlassCard {
                        LiquidSectionHeader(
                            icon = Icons.Default.Palette,
                            title = com.example.ui.tr("Tampilan Liquid Glass", "Liquid Glass Appearance"),
                            subtitle = com.example.ui.tr("Palet lembut & nyaman di mata untuk siang maupun malam", "A soft palette that is easy on the eyes, day or night"),
                            iconTint = glass.accentCyan
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        val themeModes = remember { listOf("DARK", "LIGHT", "SYSTEM") }
                        val themeOptions = remember(com.example.ui.AppLanguageState.code) {
                            listOf(
                                LiquidSegmentOption(com.example.ui.tr("Gelap", "Dark"), "theme_mode_dark"),
                                LiquidSegmentOption(com.example.ui.tr("Terang", "Light"), "theme_mode_light"),
                                LiquidSegmentOption(com.example.ui.tr("Sistem", "System"), "theme_mode_system")
                            )
                        }
                        val selectedThemeIdx = themeModes.indexOf(settings.darkThemeMode).let { if (it < 0) 0 else it }
                        LiquidSegmentedBar(
                            options = themeOptions,
                            selectedIndex = selectedThemeIdx,
                            onSelect = { idx -> onChangeThemeMode(themeModes[idx]) }
                        )

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 14.dp),
                            color = glass.divider
                        )

                        val activePreset = remember(settings.themeColorPreset) {
                            LiquidColorPreset.fromNameOrDefault(settings.themeColorPreset)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = com.example.ui.tr("Perpaduan Warna", "Color Pairing"),
                                style = MaterialTheme.typography.titleSmall,
                                color = glass.textPrimary
                            )
                            LiquidStatusPill(
                                text = "${colorPresetDisplayName(activePreset)} (${colorPresetPairLabel(activePreset)})",
                                color = glass.accentCyan
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))

                        val presetRows = remember { LiquidColorPreset.entries.chunked(2) }
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            presetRows.forEach { rowPresets ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    rowPresets.forEach { preset ->
                                        ColorPresetSwatchTile(
                                            preset = preset,
                                            selected = preset == activePreset,
                                            onClick = { onChangeThemeColorPreset(preset.name) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (rowPresets.size == 1) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 14.dp),
                            color = glass.divider
                        )

                        SettingToggleRow(
                            title = com.example.ui.tr("Mode Performa", "Performance Mode"),
                            subtitle = com.example.ui.tr(
                                "Efek kaca, shimmer, dan animasi orb diringankan agar lebih enteng di perangkat lemah. Mati = tampilan penuh seperti sekarang.",
                                "Lightens glass effects, shimmer, and orb animation for weaker devices. Off = full look as now."
                            ),
                            checked = settings.performanceModeEnabled,
                            onCheckedChange = onChangePerformanceMode,
                            toggleModifier = Modifier.testTag("toggle_performance_mode")
                        )

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 14.dp),
                            color = glass.divider
                        )

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(CalloutShape14)
                                .background(glass.fieldSurface)
                                .border(1.dp, glass.fieldBorder, CalloutShape14)
                                .padding(12.dp)
                        ) {
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Info, contentDescription = null, tint = glass.statusWarning, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = com.example.ui.tr("Catatan Keamanan & Batasan Platform", "Security Notes & Platform Limits"),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = glass.textPrimary
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = com.example.ui.tr(
                                        "• Aplikasi tidak pernah mengirim data secara otomatis ke Chat ID yang tidak dikonfigurasi.\n" +
                                        "• Jika ID tujuan diubah, antrean otomatis dihentikan hingga tujuan baru diverifikasi ulang.\n" +
                                            "• Token dilindungi AES-256-GCM Android Keystore dan selalu diredaksi dari seluruh log.",
                                        "• The app never sends data automatically to an unconfigured Chat ID.\n" +
                                        "• If the destination ID changes, the queue stops automatically until the new destination is re-verified.\n" +
                                        "• Tokens are protected by AES-256-GCM Android Keystore and always redacted from all logs."
                                ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = glass.textSecondary
                                )
                            }
                        }
                    }
                }
                item {
                    LiquidGlassCard {
                        LiquidSectionHeader(
                            icon = Icons.Default.FolderOpen,
                            title = com.example.ui.tr("Menu Atas Koleksi", "Collection Top Menu"),
                            subtitle = com.example.ui.tr("Pilih menu yang tampil di halaman Koleksi", "Choose which menus show on the Collection page"),
                            iconTint = glass.accentCyan
                        )
                        val hidden = settings.collectionHiddenMenus
                        fun toggle(key: String, show: Boolean) {
                            onChangeCollectionHiddenMenus(
                                if (show) hidden - key else hidden + key
                            )
                        }
                        @Composable
                        fun MenuToggle(key: String, label: String, alwaysOn: Boolean = false) {
                            SettingToggleRow(
                                title = label,
                                subtitle = if (alwaysOn) com.example.ui.tr("Selalu tampil", "Always shown") else "",
                                checked = alwaysOn || key !in hidden,
                                onCheckedChange = { show -> if (!alwaysOn) toggle(key, show) },
                                toggleModifier = Modifier.testTag("toggle_collection_menu_$key")
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(com.example.ui.tr("Kategori", "Categories"), style = MaterialTheme.typography.titleSmall, color = glass.textPrimary)
                        MenuToggle("cat_all", com.example.ui.tr("Semua", "All"), alwaysOn = true)
                        MenuToggle("cat_photo", com.example.ui.tr("Foto", "Photos"))
                        MenuToggle("cat_video", com.example.ui.tr("Video", "Videos"))
                        MenuToggle("cat_file", com.example.ui.tr("File", "Files"))
                        MenuToggle("cat_music", com.example.ui.tr("Musik", "Music"))
                        MenuToggle("cat_love", "Love")
                        MenuToggle("cat_folder", "Folder")
                        HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = glass.divider)
                        Text(com.example.ui.tr("Status Backup", "Backup Status"), style = MaterialTheme.typography.titleSmall, color = glass.textPrimary)
                        MenuToggle("status_all", com.example.ui.tr("Semua", "All"), alwaysOn = true)
                        MenuToggle("status_backed_up", com.example.ui.tr("Sudah Backup", "Backed Up"))
                        MenuToggle("status_cloud_only", com.example.ui.tr("Hanya Cloud", "Cloud Only"))
                        MenuToggle("status_in_progress", com.example.ui.tr("Proses", "In Progress"))
                        MenuToggle("status_not_backed_up", com.example.ui.tr("Belum Backup", "Not Backed Up"))
                        HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = glass.divider)
                        Text(com.example.ui.tr("Lainnya", "Other"), style = MaterialTheme.typography.titleSmall, color = glass.textPrimary)
                        MenuToggle("other_search", com.example.ui.tr("Ikon pencarian", "Search icon"))
                        MenuToggle("other_sort", com.example.ui.tr("Urutkan", "Sort"))
                        MenuToggle("other_layout", com.example.ui.tr("Tampilan grid/daftar", "Grid/list view"))
                        MenuToggle("other_count", com.example.ui.tr("Jumlah item", "Item count"))
                        Spacer(modifier = Modifier.height(10.dp))
                        LiquidGlassButton(
                            text = com.example.ui.tr("Tampilkan Semua", "Show All"),
                            icon = Icons.Default.CheckCircle,
                            onClick = { onChangeCollectionHiddenMenus(emptySet()) },
                            modifier = Modifier.fillMaxWidth(),
                            isPrimary = false,
                            testTag = "btn_collection_menu_show_all"
                        )
                    }
                }
            }
        }
    }
}

/** Kategori sub-halaman Pengaturan; judul dipakai di header sub-halaman. */
private enum class SettingsCategory {
    BACKUP_BOT, LOGGING_BOT, NOTIFICATION_BOT, NETWORK, UPLOAD_PERFORMANCE,
    AUTO_BACKUP, PREVIEW_CACHE, CATALOG, HIDDEN_FILES, APPEARANCE, EQUALIZER, LANGUAGE;

    val title: String
        get() = when (this) {
            BACKUP_BOT -> "A. Backup Bot"
            LOGGING_BOT -> "B. Logging Bot"
            NOTIFICATION_BOT -> com.example.ui.tr("C. Bot Notifikasi", "C. Notification Bot")
            NETWORK -> com.example.ui.tr("Jaringan & Data", "Network & Data")
            UPLOAD_PERFORMANCE -> com.example.ui.tr("Performa Upload", "Upload Performance")
            AUTO_BACKUP -> com.example.ui.tr("Auto Backup & Kategori", "Auto Backup & Categories")
            PREVIEW_CACHE -> com.example.ui.tr("Cache Pratinjau", "Preview Cache")
            CATALOG -> com.example.ui.tr("Katalog & Pemulihan Indeks", "Catalog & Index Recovery")
            HIDDEN_FILES -> com.example.ui.tr("File Tersembunyi", "Hidden Files")
            APPEARANCE -> com.example.ui.tr("Tampilan Liquid Glass", "Liquid Glass Appearance")
            EQUALIZER -> com.example.ui.tr("Equalizer Musik", "Music Equalizer")
            LANGUAGE -> com.example.ui.tr("Bahasa", "Language")
        }
}

private fun themeModeLabel(mode: String): String = when (mode) {
    "LIGHT" -> com.example.ui.tr("Terang", "Light")
    "SYSTEM" -> com.example.ui.tr("Sistem", "System")
    else -> com.example.ui.tr("Gelap", "Dark")
}

/** Label enum dari lapisan data dipetakan di sini agar ikut bahasa aplikasi. */
private fun networkPolicyLabel(mode: NetworkPolicyMode): String = when (mode) {
    NetworkPolicyMode.WIFI_ONLY -> com.example.ui.tr("Wi-Fi saja", "Wi-Fi only")
    NetworkPolicyMode.CELLULAR_ONLY -> com.example.ui.tr("Data seluler saja", "Cellular data only")
    NetworkPolicyMode.WIFI_AND_CELLULAR -> com.example.ui.tr("Wi-Fi + data seluler", "Wi-Fi + cellular data")
}

private fun networkPolicyDescription(mode: NetworkPolicyMode): String = when (mode) {
    NetworkPolicyMode.WIFI_ONLY -> com.example.ui.tr(
        "Hanya mencadangkan saat terhubung ke Wi-Fi (tanpa kuota seluler)",
        "Back up only while connected to Wi-Fi (no cellular data)"
    )
    NetworkPolicyMode.CELLULAR_ONLY -> com.example.ui.tr(
        "Hanya mencadangkan saat menggunakan jaringan data seluler",
        "Back up only while using the cellular data network"
    )
    NetworkPolicyMode.WIFI_AND_CELLULAR -> com.example.ui.tr(
        "Menggunakan jaringan aktif apa pun yang tersedia",
        "Use any available active network"
    )
}

private fun uploadSpeedLabel(mode: UploadSpeedMode): String = when (mode) {
    UploadSpeedMode.LAMBAT -> com.example.ui.tr("Lambat", "Slow")
    UploadSpeedMode.SEDANG -> com.example.ui.tr("Sedang", "Medium")
    UploadSpeedMode.CEPAT -> com.example.ui.tr("Cepat", "Fast")
}

private fun uploadSpeedDescription(mode: UploadSpeedMode): String = when (mode) {
    UploadSpeedMode.LAMBAT -> com.example.ui.tr(
        "Pembatasan laju request dan throttling stream (buffer 128 KB, jeda 1,2 dtk antar bagian, 1,5 dtk antar file) khusus untuk menghemat bandwidth pada koneksi terbatas.",
        "Request rate limiting and stream throttling (128 KB buffer, 1.2 s pause between parts, 1.5 s between files) to save bandwidth on limited connections."
    )
    UploadSpeedMode.SEDANG -> com.example.ui.tr(
        "Konfigurasi seimbang tanpa pembatasan stream (buffer 512 KB, jeda ringan 50 ms antar bagian, 80 ms antar file) agar tetap kencang namun ramah rate limit.",
        "Balanced configuration without stream throttling (512 KB buffer, light 50 ms pause between parts, 80 ms between files) to stay fast yet rate-limit friendly."
    )
    UploadSpeedMode.CEPAT -> com.example.ui.tr(
        "Kecepatan penuh tanpa jeda maupun pembatasan stream (buffer turbo 1 MB, paralel penuh) dengan tetap mematuhi rate limit HTTP 429 Telegram.",
        "Full speed with no pauses or stream throttling (1 MB turbo buffer, full parallelism) while still honoring Telegram's HTTP 429 rate limit."
    )
}

private fun autoClearIntervalLabel(interval: AutoClearCacheInterval): String = when (interval) {
    AutoClearCacheInterval.OFF -> "Off"
    AutoClearCacheInterval.MIN_5 -> com.example.ui.tr("5 menit", "5 minutes")
    AutoClearCacheInterval.MIN_15 -> com.example.ui.tr("15 menit", "15 minutes")
    AutoClearCacheInterval.MIN_30 -> com.example.ui.tr("30 menit", "30 minutes")
    AutoClearCacheInterval.HOUR_1 -> com.example.ui.tr("1 jam", "1 hour")
    AutoClearCacheInterval.HOUR_5 -> com.example.ui.tr("5 jam", "5 hours")
    AutoClearCacheInterval.HOUR_24 -> com.example.ui.tr("24 jam", "24 hours")
}

private fun botStatusLabel(status: BotConfigStatus): String = when (status) {
    BotConfigStatus.BELUM_DIKONFIGURASI -> com.example.ui.tr("BELUM DIKONFIGURASI", "NOT CONFIGURED")
    BotConfigStatus.BELUM_DIVERIFIKASI -> com.example.ui.tr("BELUM DIVERIFIKASI", "NOT VERIFIED")
    BotConfigStatus.BERHASIL -> com.example.ui.tr("Terhubung", "Connected")
    BotConfigStatus.GAGAL -> com.example.ui.tr("GAGAL", "FAILED")
}


/** Throttle penerapan live slider EQ: maksimal sekali per 50 ms. */
private class EqLiveThrottle {
    private var lastApplyMs: Long = 0L
    fun shouldApply(): Boolean {
        val now = SystemClock.uptimeMillis()
        if (now - lastApplyMs < 50L) return false
        lastApplyMs = now
        return true
    }
}

/** Format dB langkah 0,5: "+1,5 dB" / "-3 dB" / "0 dB". */
private fun formatEqDb(valueDb: Float): String {
    val rounded = (valueDb * 2).roundToInt() / 2f
    val sign = if (rounded > 0f) "+" else ""
    val text = if (rounded % 1f == 0f) {
        rounded.toInt().toString()
    } else {
        String.format(java.util.Locale.US, "%.1f", rounded).replace('.', ',')
    }
    return "$sign$text dB"
}

private fun eqPresetDisplayName(preset: String): String = when (preset) {
    "FLAT" -> "Flat"
    "BASS" -> "Bass"
    "TREBLE" -> "Treble"
    "VOKAL" -> com.example.ui.tr("Vokal", "Vocal")
    "POP" -> "Pop"
    "ROCK" -> "Rock"
    "HIPDUT" -> "Hipdut"
    "CUSTOM" -> com.example.ui.tr("Kustom", "Custom")
    else -> preset.lowercase().replaceFirstChar { it.uppercase() }
}

private fun colorPresetDisplayName(preset: LiquidColorPreset): String = when (preset) {
    LiquidColorPreset.SENJA_CYAN -> com.example.ui.tr("Senja Cyan", "Cyan Sunset")
    LiquidColorPreset.AURORA -> "Aurora"
    LiquidColorPreset.EMERALD_GOLD -> com.example.ui.tr("Zamrud", "Emerald")
    LiquidColorPreset.ROSE_VIOLET -> "Sakura"
    LiquidColorPreset.SUNSET_AMBER -> com.example.ui.tr("Senja", "Sunset")
    LiquidColorPreset.FOREST_TEAL -> com.example.ui.tr("Rimba", "Forest")
    LiquidColorPreset.OCEAN_BLUE -> com.example.ui.tr("Samudra", "Ocean")
    LiquidColorPreset.ABU -> com.example.ui.tr("Abu", "Gray")
}

private fun colorPresetPairLabel(preset: LiquidColorPreset): String = when (preset) {
    LiquidColorPreset.SENJA_CYAN -> com.example.ui.tr("Cyan • Oranye", "Cyan • Orange")
    LiquidColorPreset.AURORA -> com.example.ui.tr("Ungu • Hijau", "Purple • Green")
    LiquidColorPreset.EMERALD_GOLD -> com.example.ui.tr("Hijau • Emas", "Green • Gold")
    LiquidColorPreset.ROSE_VIOLET -> com.example.ui.tr("Mawar • Ungu", "Rose • Purple")
    LiquidColorPreset.SUNSET_AMBER -> com.example.ui.tr("Koral • Berry", "Coral • Berry")
    LiquidColorPreset.FOREST_TEAL -> com.example.ui.tr("Toska • Mint", "Teal • Mint")
    LiquidColorPreset.OCEAN_BLUE -> com.example.ui.tr("Biru • Indigo", "Blue • Indigo")
    LiquidColorPreset.ABU -> com.example.ui.tr("Abu • Perak", "Gray • Silver")
}

/** Grup menu: label kecil di atas satu kartu membulat berisi baris-baris. */
@Composable
private fun SettingsMenuGroup(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    val glass = LocalLiquidGlassColors.current
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = glass.textSecondary,
            modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
        )
        LiquidGlassCard(contentPadding = 6.dp, content = content)
    }
}

@Composable
private fun SettingsMenuDivider() {
    val glass = LocalLiquidGlassColors.current
    HorizontalDivider(
        modifier = Modifier.padding(start = 58.dp, end = 10.dp),
        color = glass.divider
    )
}

/** Satu baris menu: ikon yang sama dengan kartunya, nama, status ringkas, chevron. */
@Composable
private fun SettingsMenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    iconTint: Color,
    testTag: String,
    onClick: () -> Unit,
    statusText: String? = null,
    statusColor: Color? = null
) {
    val glass = LocalLiquidGlassColors.current
    val iconBg = remember(iconTint, glass.isDark) {
        iconTint.copy(alpha = if (glass.isDark) 0.14f else 0.11f)
    }
    val iconBorder = remember(iconTint, glass.isDark) {
        iconTint.copy(alpha = if (glass.isDark) 0.30f else 0.24f)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(iconBg)
                .border(1.dp, iconBorder, RoundedCornerShape(12.dp)),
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
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = glass.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (subtitle.isNotEmpty()) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (statusText != null && statusColor != null) {
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(statusColor)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = statusText,
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary,
                maxLines = 1
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = null,
            tint = glass.textSecondary,
            modifier = Modifier.size(20.dp)
        )
    }
}

/**
 * Footer Pengaturan: tombol donasi minimalis di tengah, tulisan kecil di
 * bawahnya. Pilihan donasi: Sociabuzz atau salin alamat kripto berlabel
 * jaringan agar tidak salah kirim.
 */
@Composable
private fun SettingsDonationFooter() {
    val glass = LocalLiquidGlassColors.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var showDonation by remember { mutableStateOf(false) }
    var copiedLabel by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        LiquidGlassButton(
            text = com.example.ui.tr("Donasi", "Donate"),
            icon = Icons.Default.Favorite,
            onClick = { copiedLabel = null; showDonation = true },
            isPrimary = false,
            testTag = "btn_donation",
            contentPadding = PaddingValues(horizontal = 22.dp, vertical = 9.dp)
        )
        Spacer(modifier = Modifier.height(10.dp))
        LiquidGlassButton(
            text = com.example.ui.tr("Join Telegram", "Join Telegram"),
            icon = Icons.AutoMirrored.Filled.Send,
            onClick = {
                runCatching {
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/keepbox_official"))
                    )
                }
            },
            isPrimary = false,
            testTag = "btn_join_telegram",
            contentPadding = PaddingValues(horizontal = 22.dp, vertical = 9.dp)
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "© 2026 gfar",
            style = MaterialTheme.typography.bodySmall,
            color = glass.textSecondary,
            textAlign = TextAlign.Center
        )
        Text(
            text = com.example.ui.tr("by_gfar · dibuat dengan ❤️", "by_gfar · made with ❤️"),
            style = MaterialTheme.typography.bodySmall,
            color = glass.textSecondary,
            textAlign = TextAlign.Center
        )
    }

    if (showDonation) {
        Dialog(onDismissRequest = { showDonation = false }) {
            LiquidGlassCard(isDialog = true, accentGlow = glass.accentCyan) {
                Text(
                    text = com.example.ui.tr("Dukung Pengembang", "Support the Developer"),
                    style = MaterialTheme.typography.titleLarge,
                    color = glass.textPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = com.example.ui.tr(
                        "Aplikasi ini gratis tanpa langganan. Donasi sukarela " +
                            "membantu pengembangan berikutnya.",
                        "This app is free with no subscription. Voluntary donations " +
                            "help fund future development."
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = glass.textSecondary
                )
                Spacer(modifier = Modifier.height(14.dp))
                LiquidGlassButton(
                    text = "Sociabuzz · sociabuzz.com/gfarrr",
                    icon = Icons.Default.Favorite,
                    onClick = {
                        showDonation = false
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse("https://sociabuzz.com/gfarrr"))
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    isPrimary = true,
                    testTag = "btn_donation_sociabuzz"
                )
                Spacer(modifier = Modifier.height(10.dp))
                listOf(
                    com.example.ui.tr("USDT · Jaringan BEP20", "USDT · BEP20 Network") to
                        "0x902808fac9d9C698C16674450a3E585Ca322501e",
                    com.example.ui.tr("USDT · Jaringan Tron (TRC-20)", "USDT · Tron Network (TRC-20)") to
                        "TMvaX8ejQry14f8suxnKeU3svxzssbwRgz",
                    com.example.ui.tr("BTC · Jaringan Bitcoin", "BTC · Bitcoin Network") to
                        "bc1qw5tmzs84m2jylne9p3wku7yzqd4e24m9xh09fj"
                ).forEach { (label, address) ->
                    LiquidGlassButton(
                        text = if (copiedLabel == label) com.example.ui.tr("Tersalin ✓ $label", "Copied ✓ $label")
                        else com.example.ui.tr("Salin $label", "Copy $label"),
                        onClick = {
                            clipboard.setText(AnnotatedString(address))
                            copiedLabel = label
                        },
                        modifier = Modifier.fillMaxWidth(),
                        isPrimary = false
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
                Text(
                    text = com.example.ui.tr("Periksa jaringan tujuan sebelum mengirim kripto.", "Check the destination network before sending crypto."),
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )
                Spacer(modifier = Modifier.height(12.dp))
                LiquidGlassButton(
                    text = com.example.ui.tr("Tutup", "Close"),
                    onClick = { showDonation = false },
                    modifier = Modifier.fillMaxWidth(),
                    isPrimary = false
                )
            }
        }
    }
}

@Composable
private fun ColorPresetSwatchTile(
    preset: LiquidColorPreset,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalLiquidGlassColors.current
    val swatchBrush = remember(preset) {
        Brush.linearGradient(listOf(preset.previewPrimary, preset.previewSecondary))
    }
    val tileBg = if (selected) {
        glass.accentCyan.copy(alpha = if (glass.isDark) 0.16f else 0.12f)
    } else {
        glass.fieldSurface
    }
    val tileBorder = if (selected) {
        glass.accentCyan.copy(alpha = if (glass.isDark) 0.58f else 0.48f)
    } else {
        glass.fieldBorder
    }

    Row(
        modifier = modifier
            .clip(OptionTileShape14)
            .background(tileBg)
            .border(if (selected) 1.5.dp else 1.dp, tileBorder, OptionTileShape14)
            .clickable(onClick = onClick)
            .testTag("color_preset_${preset.name.lowercase()}")
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(swatchBrush)
                .border(1.dp, glass.glassBorderTop, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = com.example.ui.tr("Aktif", "Active"),
                    tint = Color(0xFF0E141B),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = colorPresetDisplayName(preset),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                ),
                color = glass.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = colorPresetPairLabel(preset),
                style = MaterialTheme.typography.labelSmall,
                color = glass.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SelectableOptionTile(
    selected: Boolean,
    onClick: () -> Unit,
    radioTestTag: String,
    title: String,
    subtitle: String,
    badgeText: String? = null
) {
    val glass = LocalLiquidGlassColors.current
    val bgColor = if (selected) {
        glass.accentCyan.copy(alpha = if (glass.isDark) 0.14f else 0.10f)
    } else {
        glass.fieldSurface
    }
    val borderColor = if (selected) {
        glass.accentCyan.copy(alpha = if (glass.isDark) 0.48f else 0.40f)
    } else {
        glass.fieldBorder
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(OptionTileShape14)
            .background(bgColor)
            .border(1.dp, borderColor, OptionTileShape14)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = selected,
            onClick = onClick,
            colors = RadioButtonDefaults.colors(
                selectedColor = glass.accentCyan,
                unselectedColor = glass.textSecondary
            ),
            modifier = Modifier.testTag(radioTestTag)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = glass.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!badgeText.isNullOrBlank()) {
                    LiquidStatusPill(
                        text = badgeText,
                        color = if (selected) glass.accentCyan else glass.textSecondary
                    )
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary
            )
        }
    }
}

@Composable
private fun statusToColor(status: BotConfigStatus): Color {
    val glass = LocalLiquidGlassColors.current
    return when (status) {
        BotConfigStatus.BERHASIL -> glass.statusSuccess
        BotConfigStatus.BELUM_DIVERIFIKASI -> glass.statusWarning
        BotConfigStatus.GAGAL -> glass.statusError
        BotConfigStatus.BELUM_DIKONFIGURASI -> glass.textSecondary
    }
}

@Composable
private fun BotFeedbackBanner(
    form: BotFormInputState,
    summary: BotConnectionSummary
) {
    val glass = LocalLiquidGlassColors.current

    if (form.isBusy) {
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(CalloutShape14)
                .background(glass.fieldSurface)
                .border(1.dp, glass.fieldBorder, CalloutShape14)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = glass.accentCyan
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = form.statusFeedback,
                style = MaterialTheme.typography.bodySmall,
                color = glass.textPrimary
            )
        }
        return
    }

    if (!form.errorFeedback.isNullOrBlank()) {
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(CalloutShape14)
                .background(glass.statusError.copy(alpha = if (glass.isDark) 0.12f else 0.08f))
                .border(1.dp, glass.statusError.copy(alpha = 0.30f), CalloutShape14)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.ErrorOutline,
                contentDescription = null,
                tint = glass.statusError,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = form.errorFeedback,
                style = MaterialTheme.typography.bodySmall,
                color = glass.statusError
            )
        }
    } else if (form.statusFeedback.isNotBlank()) {
        val icon = when (summary.status) {
            BotConfigStatus.BERHASIL -> Icons.Default.CheckCircle
            BotConfigStatus.BELUM_DIVERIFIKASI -> Icons.Default.WarningAmber
            BotConfigStatus.GAGAL -> Icons.Default.ErrorOutline
            BotConfigStatus.BELUM_DIKONFIGURASI -> Icons.Default.Info
        }
        val tint = statusToColor(summary.status)
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(CalloutShape14)
                .background(tint.copy(alpha = if (glass.isDark) 0.11f else 0.08f))
                .border(1.dp, tint.copy(alpha = 0.26f), CalloutShape14)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = form.statusFeedback,
                style = MaterialTheme.typography.bodySmall,
                color = glass.textPrimary
            )
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    toggleModifier: Modifier = Modifier
) {
    val glass = LocalLiquidGlassColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = glass.textPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        LiquidGlassSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = toggleModifier
        )
    }
}

/**
 * Menggilir *mulainya* muatan sampul brankas saat brankas pertama
 * dibuka, agar belasan decode thumbnail tidak berebut CPU dengan frame
 * pertama (penyebab PIN benar terasa ~2 detik).
 *
 * Beta.4: gerbang ini hanya menggilir awal muatan, bukan menahan sel
 * abu-abu. Sampul yang sudah ada di cache memori dan sel yang pernah
 * diizinkan (scroll bolak-balik) langsung tampil tanpa antre; izin
 * dilepas setelah jeda singkat 40 ms, bukan ditahan selama muatan.
 */
internal class HiddenVaultCoverGate(
    permits: Int = 6,
    private val staggerMs: Long = 40L
) {
    private val semaphore = Semaphore(permits)
    private val allowedIds = mutableSetOf<String>()

    /** True bila sel boleh tampil seketika tanpa melewati gerbang. */
    fun isBypassed(itemId: String, hasMemoryCacheHit: Boolean): Boolean =
        hasMemoryCacheHit || synchronized(allowedIds) { itemId in allowedIds }

    suspend fun allow(itemId: String, hasMemoryCacheHit: Boolean, onAllowed: () -> Unit) {
        if (isBypassed(itemId, hasMemoryCacheHit)) {
            synchronized(allowedIds) { allowedIds += itemId }
            onAllowed()
            return
        }
        semaphore.withPermit {
            synchronized(allowedIds) { allowedIds += itemId }
            onAllowed()
            // Tahan izin sebentar saja untuk menggilir awal decode
            // berikutnya; sel ini sudah boleh memuat.
            if (staggerMs > 0) delay(staggerMs)
        }
    }
}

private val HiddenVaultCoverGateInstance = HiddenVaultCoverGate()

/**
 * Sel grid File Tersembunyi: 3 kolom seperti Koleksi, sampul memakai
 * komponen + cache sampul Koleksi yang sama persis (foto, frame video,
 * artwork musik, sampul permanen, auto-fetch Telegram untuk cloud-only).
 * Nama + ukuran di bawah sampul; menu titik tiga sama seperti beta.1.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HiddenVaultGridCell(
    item: BackupItemEntity,
    isFavorite: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onUnhide: () -> Unit,
    onToggleFavorite: () -> Unit,
    onViewDetail: () -> Unit,
    onDelete: () -> Unit
) {
    val glass = LocalLiquidGlassColors.current
    val context = LocalContext.current
    val lowEndMode = LocalLowEndRenderMode.current
    val orchestrator = remember(context) {
        ServiceLocator.getInstance(context.applicationContext).orchestrator
    }
    val descriptor = remember(item.displayName, item.mimeType) {
        UniversalFileFormatResolver.resolve(item.displayName, item.mimeType)
    }
    val isPhoto = item.category == "PHOTO" || descriptor.formatFamily == UniversalFormatFamily.PHOTO
    val isVideo = item.category == "VIDEO" || descriptor.formatFamily == UniversalFormatFamily.VIDEO
    val isMusic = item.category == "MUSIC" || descriptor.formatFamily == UniversalFormatFamily.AUDIO
    val isCloudOnly = item.sourceUri.startsWith("deleted_local://") || item.sourceUri.isBlank()
    var menuExpanded by remember(item.id) { mutableStateOf(false) }
    // Awal muatan sampul digilir singkat supaya frame pertama brankas
    // tampil dulu. Sampul dari cache memori / sel yang pernah tampil
    // langsung diizinkan, jadi scroll bolak-balik tidak abu-abu lagi.
    val hasMemoryCacheHit = remember(item.id, item.sha256) {
        CollectionCoverMemoryCache.get("${item.id}_${item.sha256}") != null
    }
    var coverAllowed by remember(item.id) {
        mutableStateOf(
            HiddenVaultCoverGateInstance.isBypassed(item.id, hasMemoryCacheHit)
        )
    }
    LaunchedEffect(item.id) {
        if (!coverAllowed) {
            HiddenVaultCoverGateInstance.allow(item.id, hasMemoryCacheHit) {
                coverAllowed = true
            }
        }
    }

    Column(
        modifier = modifier
            .combinedClickable(
                onClick = onClick,
                onLongClick = { menuExpanded = true }
            )
            .testTag("hidden_item_${item.id}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .frostedGlassSurface(
                    shape = RoundedCornerShape(16.dp),
                    tint = glass.glassSurfaceElevated,
                    shadowElevation = 2.dp,
                    highlight = glass.glassBorderTop,
                    highlightBottom = glass.glassBorderTop.copy(alpha = glass.glassBorderTop.alpha * 0.5f),
                    borderWidth = 1.dp
                )
        ) {
            if (coverAllowed) {
                CollectionVisualCoverOrIcon(
                    item = item,
                    descriptor = descriptor,
                    isPhoto = isPhoto,
                    isVideo = isVideo,
                    isMusic = isMusic,
                    isCloudOnly = isCloudOnly,
                    isCompactCard = true,
                    orchestrator = orchestrator,
                    lowEndMode = lowEndMode
                )
            }
            if (isVideo || isMusic) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color(0x66040A14))
                        .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isMusic) Icons.Default.AudioFile else Icons.Default.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
            if (isFavorite) {
                Icon(
                    imageVector = Icons.Default.Favorite,
                    contentDescription = null,
                    tint = Color(0xFFF472B6),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .size(16.dp)
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(4.dp)
            ) {
                GlassMoreButton(
                    sizeDp = 26,
                    iconSizeDp = 14,
                    contentDescription = com.example.ui.tr("Opsi File Tersembunyi", "Hidden File Options"),
                    testTag = "btn_hidden_more_${item.id}",
                    onClick = { menuExpanded = true }
                )
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    shape = RoundedCornerShape(28.dp),
                    containerColor = glass.dialogSurface,
                    shadowElevation = 16.dp
                ) {
                    DropdownMenuItem(
                        text = { Text(com.example.ui.tr("Tampilkan Lagi", "Show Again")) },
                        leadingIcon = {
                            Icon(Icons.Default.Visibility, null, tint = glass.accentCyan)
                        },
                        onClick = {
                            menuExpanded = false
                            onUnhide()
                        },
                        modifier = Modifier.testTag("menu_unhide_${item.id}")
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                if (isFavorite) com.example.ui.tr("Hapus dari Love", "Remove from Love")
                                else com.example.ui.tr("Tandai Love", "Mark as Love")
                            )
                        },
                        leadingIcon = {
                            Icon(
                                if (isFavorite) Icons.Default.Favorite
                                else Icons.Default.FavoriteBorder,
                                null,
                                tint = Color(0xFFF472B6)
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onToggleFavorite()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(com.example.ui.tr("Rincian Status & SHA-256", "Status & SHA-256 Details")) },
                        leadingIcon = {
                            Icon(Icons.Default.Info, null, tint = glass.textSecondary)
                        },
                        onClick = {
                            menuExpanded = false
                            onViewDetail()
                        }
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                com.example.ui.tr("Hapus File...", "Delete File..."),
                                color = glass.statusError,
                                fontWeight = FontWeight.SemiBold
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Default.Delete, null, tint = glass.statusError)
                        },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        },
                        modifier = Modifier.testTag("menu_hidden_delete_${item.id}")
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(5.dp))
        Text(
            text = item.displayName,
            style = MaterialTheme.typography.labelMedium,
            color = glass.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = BackupAndRestoreOrchestrator.formatBytes(item.sizeBytes),
            style = MaterialTheme.typography.labelSmall,
            color = glass.textSecondary,
            maxLines = 1
        )
    }
}

/** Tab File Tersembunyi: Foto/Video/Musik/File, seperti Koleksi. */
internal enum class HiddenVaultTab(val label: String, val labelEn: String) {
    PHOTO("Foto", "Photos"),
    VIDEO("Video", "Videos"),
    MUSIC("Musik", "Music"),
    FILE("File", "Files")
}

/**
 * Klasifikasi tab brankas memakai aturan yang sama dengan sel grid dan
 * pemutaran: kategori tersimpan atau keluarga format dari nama/mime.
 * Musik di antrean pemutaran tetap hanya lagu (filter audio di ViewModel),
 * jadi tab Musik tidak pernah mencampur foto/video/file ke antrean.
 */
internal fun hiddenVaultTabOf(category: String, displayName: String, mimeType: String?): HiddenVaultTab {
    val descriptor = UniversalFileFormatResolver.resolve(displayName, mimeType)
    return when {
        category == "PHOTO" || descriptor.formatFamily == UniversalFormatFamily.PHOTO ->
            HiddenVaultTab.PHOTO
        category == "VIDEO" || descriptor.formatFamily == UniversalFormatFamily.VIDEO ->
            HiddenVaultTab.VIDEO
        category == "MUSIC" || descriptor.formatFamily == UniversalFormatFamily.AUDIO ->
            HiddenVaultTab.MUSIC
        else -> HiddenVaultTab.FILE
    }
}

private enum class HiddenPinMode {
    NONE, UNLOCK, SET_NEW, CONFIRM_NEW, VERIFY_CHANGE, VERIFY_DISABLE, OTP, RESET_CHOICE
}

private enum class HiddenOtpPurpose { UNLOCK, CHANGE, DISABLE }

/**
 * Kartu alur PIN File Tersembunyi: buka kunci, buat/konfirmasi PIN,
 * verifikasi PIN lama untuk ganti/matikan, OTP lupa PIN, dan pilihan
 * reset. PIN/kode hanya hidup di state komposisi sesaat.
 */
@Composable
private fun HiddenPinFlowCard(
    mode: HiddenPinMode,
    pinManager: HiddenFilesPinManager,
    busy: Boolean,
    error: String?,
    otpEntered: String,
    onOtpEnteredChange: (String) -> Unit,
    pendingNewPinLength: Int?,
    onConfirmMatches: (String) -> Boolean,
    sessionEpoch: Int,
    onBusyChange: (Boolean) -> Unit,
    onErrorChange: (String?) -> Unit,
    onUnlocked: () -> Unit,
    onSetNewPinReady: (String) -> Unit,
    onConfirmNewPin: (String) -> Unit,
    onVerifiedForChange: () -> Unit,
    onVerifiedForDisable: () -> Unit,
    onForgotPin: (HiddenOtpPurpose) -> Unit,
    onOtpVerified: () -> Unit,
    onResetChoiceNewPin: () -> Unit,
    onResetChoiceDisable: () -> Unit,
    onCancel: () -> Unit
) {
    val glass = LocalLiquidGlassColors.current
    val scope = rememberCoroutineScope()
    var info by remember(mode) {
        mutableStateOf<String?>(
            if (mode == HiddenPinMode.OTP && pinManager.otpRemainingMs() > 0L) {
                com.example.ui.tr(
                    "Kode Telegram masih berlaku. Boleh pindah ke Telegram untuk melihatnya; kembali ke sini, layar kode dan angka yang sudah dimasukkan tetap sama.",
                    "Your Telegram code is still valid. You can switch to Telegram to read it; when you come back, this code screen and the digits you entered stay the same."
                )
            } else null
        )
    }
    val storedPinLength = remember(mode) { pinManager.pinLength() }
    var lockRemainingMs by remember(mode) {
        mutableStateOf(pinManager.lockoutRemainingMs())
    }
    // Ticker harus hidup lagi saat lockout baru muncul di tengah sesi
    // (PIN salah ke-5), bukan hanya saat masuk layar terkunci.
    LaunchedEffect(mode, lockRemainingMs > 0L) {
        while (lockRemainingMs > 0L) {
            kotlinx.coroutines.delay(500L)
            lockRemainingMs = pinManager.lockoutRemainingMs()
        }
    }
    // Hitungan mundur kirim ulang OTP: tombol harus terlihat tidak bisa
    // ditekan (abu-abu) selama cooldown/batas per jam, bukan tetap biru.
    var otpSending by remember(mode) { mutableStateOf(false) }
    // Tenggat lokal dari sisa waktu persisten: hitungan mundur tidak
    // membaca vault berulang-ulang, cukup sekali saat masuk/kirim.
    var otpResendDeadlineWall by remember(mode) {
        mutableStateOf(
            System.currentTimeMillis() + pinManager.otpResendRemainingMs()
        )
    }
    var otpHourlyDeadlineWall by remember(mode) {
        mutableStateOf(
            System.currentTimeMillis() + pinManager.otpHourlyLimitRemainingMs()
        )
    }
    var otpNowWall by remember(mode) {
        mutableStateOf(System.currentTimeMillis())
    }
    val otpResendRemainingMs =
        (otpResendDeadlineWall - otpNowWall).coerceAtLeast(0L)
    val otpHourlyRemainingMs =
        (otpHourlyDeadlineWall - otpNowWall).coerceAtLeast(0L)
    fun refreshOtpDeadlines() {
        val now = System.currentTimeMillis()
        otpNowWall = now
        otpResendDeadlineWall = now + pinManager.otpResendRemainingMs()
        otpHourlyDeadlineWall = now + pinManager.otpHourlyLimitRemainingMs()
    }
    LaunchedEffect(mode, otpResendDeadlineWall, otpHourlyDeadlineWall) {
        if (mode != HiddenPinMode.OTP) return@LaunchedEffect
        while (
            System.currentTimeMillis() <
            maxOf(otpResendDeadlineWall, otpHourlyDeadlineWall)
        ) {
            otpNowWall = System.currentTimeMillis()
            kotlinx.coroutines.delay(500L)
        }
        otpNowWall = System.currentTimeMillis()
    }
    fun formatCountdownMs(remainingMs: Long): String {
        val totalSeconds = ((remainingMs + 999L) / 1000L).coerceAtLeast(0L)
        return "%d:%02d".format(totalSeconds / 60L, totalSeconds % 60L)
    }

    suspend fun verifyOldPin(pin: String): Boolean {
        onBusyChange(true)
        onErrorChange(null)
        try {
            return when (val result = pinManager.verifyPin(pin)) {
            HiddenFilesPinManager.PinResult.Success -> true
            is HiddenFilesPinManager.PinResult.Wrong -> {
                onErrorChange(
                    com.example.ui.tr(
                        "PIN salah. ${result.attemptsLeftBeforeLockout} percobaan lagi sebelum terkunci sementara.",
                        "Wrong PIN. ${result.attemptsLeftBeforeLockout} attempts left before a temporary lockout."
                    )
                )
                false
            }
            is HiddenFilesPinManager.PinResult.Locked -> {
                lockRemainingMs = result.remainingMs
                onErrorChange(
                    com.example.ui.tr(
                        "Terlalu banyak PIN salah. Coba lagi nanti, atau pakai Lupa PIN.",
                        "Too many wrong PINs. Try again later, or use Forgot PIN."
                    )
                )
                false
            }
                HiddenFilesPinManager.PinResult.NoPin -> true
            }
        } finally {
            onBusyChange(false)
        }
    }

    LiquidGlassCard {
        when (mode) {
            HiddenPinMode.RESET_CHOICE -> {
                LiquidSectionHeader(
                    icon = Icons.Default.Lock,
                    title = com.example.ui.tr("PIN Direset", "PIN Reset"),
                    subtitle = com.example.ui.tr(
                        "Kode Telegram benar. Pilih langkah berikutnya.",
                        "Telegram code accepted. Choose what next."
                    ),
                    iconTint = glass.accentViolet
                )
                Spacer(modifier = Modifier.height(14.dp))
                LiquidGlassButton(
                    text = com.example.ui.tr("Buat PIN Baru", "Create New PIN"),
                    icon = Icons.Default.Key,
                    testTag = "btn_hidden_reset_new_pin",
                    enabled = !busy,
                    onClick = onResetChoiceNewPin
                )
                Spacer(modifier = Modifier.height(8.dp))
                LiquidGlassButton(
                    text = com.example.ui.tr("Matikan PIN Saja", "Just Disable PIN"),
                    icon = Icons.Default.Lock,
                    isPrimary = false,
                    testTag = "btn_hidden_reset_disable_pin",
                    enabled = !busy,
                    onClick = onResetChoiceDisable
                )
            }
            HiddenPinMode.OTP -> {
                HiddenPinPad(
                    title = com.example.ui.tr("KODE TELEGRAM", "TELEGRAM CODE"),
                    subtitle = info ?: com.example.ui.tr(
                        "Ini bukan PIN. Minta kode, buka Telegram untuk membacanya, lalu kembali ke sini dan masukkan 6 digitnya. Layar ini tetap sama selama kode berlaku (10 menit, sekali pakai).",
                        "This is not your PIN. Request a code, open Telegram to read it, then come back here and enter its 6 digits. This screen stays the same while the code is valid (10 minutes, one use)."
                    ),
                    submitLabel = com.example.ui.tr(
                        "Verifikasi Kode Telegram",
                        "Verify Telegram Code"
                    ),
                    exactLength = 6,
                    sessionEpoch = sessionEpoch,
                    isOtp = true,
                    enteredValue = otpEntered,
                    onEnteredValueChange = onOtpEnteredChange,
                    busy = busy,
                    error = error,
                    onSubmit = { code ->
                        onBusyChange(true)
                        onErrorChange(null)
                        try {
                            when (val result = pinManager.verifyOtp(code)) {
                            HiddenFilesPinManager.OtpVerifyResult.Success -> true
                            is HiddenFilesPinManager.OtpVerifyResult.Wrong -> {
                                onErrorChange(
                                    com.example.ui.tr(
                                        "Kode salah. Sisa percobaan: ${result.attemptsLeft}.",
                                        "Wrong code. Attempts left: ${result.attemptsLeft}."
                                    )
                                )
                                false
                            }
                            HiddenFilesPinManager.OtpVerifyResult.ExpiredOrNone -> {
                                onErrorChange(
                                    com.example.ui.tr(
                                        "Kode kedaluwarsa atau belum diminta. Minta kode baru; file kamu tetap aman.",
                                        "The code expired or was never requested. Request a new one; your files stay safe."
                                    )
                                )
                                false
                            }
                            HiddenFilesPinManager.OtpVerifyResult.Burned -> {
                                onErrorChange(
                                    com.example.ui.tr(
                                        "Kode hangus karena terlalu banyak salah. Minta kode baru; file kamu tetap aman.",
                                        "The code was burned after too many wrong tries. Request a new one; your files stay safe."
                                    )
                                )
                                false
                            }
                            }
                        } finally {
                            onBusyChange(false)
                        }
                    },
                    successLabel = com.example.ui.tr("Kode benar!", "Code accepted!"),
                    onSuccessComplete = { onOtpVerified() },
                    onDigitEdited = { if (error != null) onErrorChange(null) },
                    extraActionLabel = when {
                        otpSending -> com.example.ui.tr(
                            "Mengirim kode ke Telegram…",
                            "Sending code to Telegram…"
                        )
                        otpHourlyRemainingMs > 0L -> com.example.ui.tr(
                            "Batas 3 kode/jam — coba lagi dalam ${formatCountdownMs(otpHourlyRemainingMs)}",
                            "3-codes/hour limit — try again in ${formatCountdownMs(otpHourlyRemainingMs)}"
                        )
                        otpResendRemainingMs > 0L -> com.example.ui.tr(
                            "Kirim ulang dalam ${formatCountdownMs(otpResendRemainingMs)}",
                            "Resend in ${formatCountdownMs(otpResendRemainingMs)}"
                        )
                        info != null -> com.example.ui.tr(
                            "Kirim Ulang Kode ke Telegram",
                            "Resend Code to Telegram"
                        )
                        else -> com.example.ui.tr(
                            "Kirim Kode ke Telegram",
                            "Send Code to Telegram"
                        )
                    },
                    extraActionEnabled = !busy && !otpSending &&
                        otpResendRemainingMs <= 0L && otpHourlyRemainingMs <= 0L,
                    onExtraAction = {
                        otpSending = true
                        onBusyChange(true)
                        onErrorChange(null)
                        scope.launch {
                            try {
                            when (val result = pinManager.sendOtp()) {
                                HiddenFilesPinManager.OtpSendResult.Sent -> {
                                    otpSending = false
                                    refreshOtpDeadlines()
                                    onBusyChange(false)
                                    info = com.example.ui.tr(
                                        "Kode terkirim. Buka Telegram untuk melihatnya, lalu kembali ke sini — layar kode ini dan angka yang sudah kamu masukkan tidak akan berubah. Masukkan 6 digitnya sebelum 10 menit.",
                                        "Code sent. Open Telegram to read it, then come back here — this code screen and any digits you entered will not change. Enter its 6 digits within 10 minutes."
                                    ) + if (pinManager.backupTargetIsGroup()) {
                                        com.example.ui.tr(
                                            " Tujuan adalah grup: semua anggota bisa membaca kode itu.",
                                            " The destination is a group: every member can read that code."
                                        )
                                    } else ""
                                }
                                HiddenFilesPinManager.OtpSendResult.BotNotReady -> {
                                    onBusyChange(false)
                                    onErrorChange(
                                        com.example.ui.tr(
                                            "Backup Bot belum terverifikasi/siap kirim, jadi kode tidak bisa dikirim.",
                                            "The Backup Bot is not verified/ready to send, so no code can be sent."
                                        )
                                    )
                                }
                                is HiddenFilesPinManager.OtpSendResult.Cooldown -> {
                                    onBusyChange(false)
                                    onErrorChange(
                                        com.example.ui.tr(
                                            "Tunggu ${((result.remainingMs + 999) / 1000)} detik sebelum minta kode lagi.",
                                            "Wait ${((result.remainingMs + 999) / 1000)} seconds before requesting another code."
                                        )
                                    )
                                }
                                HiddenFilesPinManager.OtpSendResult.HourlyLimit -> {
                                    onBusyChange(false)
                                    onErrorChange(
                                        com.example.ui.tr(
                                            "Batas 3 kode per jam tercapai. Coba lagi nanti; file kamu tetap aman.",
                                            "The 3-codes-per-hour limit is reached. Try again later; your files stay safe."
                                        )
                                    )
                                }
                                HiddenFilesPinManager.OtpSendResult.NetworkFailed -> {
                                    onBusyChange(false)
                                    onErrorChange(
                                        com.example.ui.tr(
                                            "Kode gagal terkirim, periksa koneksi. Kode yang gagal terkirim tidak aktif.",
                                            "The code failed to send, check your connection. A code that failed to send is not active."
                                        )
                                    )
                                }
                            }
                            } finally {
                                otpSending = false
                                onBusyChange(false)
                                refreshOtpDeadlines()
                            }
                        }
                    },
                    onCancel = onCancel
                )
            }
            else -> {
                val isSet = mode == HiddenPinMode.SET_NEW || mode == HiddenPinMode.CONFIRM_NEW
                HiddenPinPad(
                    title = when (mode) {
                        HiddenPinMode.UNLOCK ->
                            com.example.ui.tr("Masukkan PIN", "Enter PIN")
                        HiddenPinMode.SET_NEW ->
                            com.example.ui.tr("Buat PIN Baru", "Create New PIN")
                        HiddenPinMode.CONFIRM_NEW ->
                            com.example.ui.tr("Ulangi PIN Baru", "Repeat New PIN")
                        HiddenPinMode.VERIFY_CHANGE ->
                            com.example.ui.tr("PIN Lama untuk Ganti PIN", "Old PIN to Change PIN")
                        HiddenPinMode.VERIFY_DISABLE ->
                            com.example.ui.tr("PIN Lama untuk Matikan PIN", "Old PIN to Disable PIN")
                        else -> ""
                    },
                    subtitle = if (isSet) {
                        com.example.ui.tr(
                            "PIN 4-6 digit. Jangan sampai lupa; jalan pulangnya kode Telegram ke chat tujuan backup.",
                            "A 4-6 digit PIN. Do not forget it; the way back is a Telegram code to the backup destination chat."
                        )
                    } else if (lockRemainingMs > 0L) {
                        com.example.ui.tr(
                            "Terkunci sementara, coba lagi dalam ${((lockRemainingMs + 999) / 1000)} detik.",
                            "Temporarily locked, try again in ${((lockRemainingMs + 999) / 1000)} seconds."
                        )
                    } else {
                        com.example.ui.tr(
                            "Ini PIN 4-6 digit kamu, bukan kode Telegram.",
                            "This is your 4-6 digit PIN, not a Telegram code."
                        )
                    },
                    submitLabel = when (mode) {
                        HiddenPinMode.UNLOCK -> com.example.ui.tr("Buka", "Open")
                        HiddenPinMode.CONFIRM_NEW -> com.example.ui.tr("Simpan PIN", "Save PIN")
                        else -> com.example.ui.tr("Lanjut", "Continue")
                    },
                    exactLength = when (mode) {
                        HiddenPinMode.CONFIRM_NEW -> pendingNewPinLength
                        HiddenPinMode.UNLOCK,
                        HiddenPinMode.VERIFY_CHANGE,
                        HiddenPinMode.VERIFY_DISABLE -> storedPinLength
                        else -> null
                    },
                    busy = busy,
                    sessionEpoch = sessionEpoch,
                    inputLocked = !isSet && lockRemainingMs > 0L,
                    error = error,
                    onSubmit = { pin ->
                        when (mode) {
                            HiddenPinMode.SET_NEW -> true
                            HiddenPinMode.CONFIRM_NEW -> {
                                val matches = onConfirmMatches(pin)
                                if (!matches) {
                                    onErrorChange(
                                        com.example.ui.tr(
                                            "PIN tidak sama, ulangi dari awal.",
                                            "PINs do not match, start over."
                                        )
                                    )
                                }
                                matches
                            }
                            HiddenPinMode.UNLOCK,
                            HiddenPinMode.VERIFY_CHANGE,
                            HiddenPinMode.VERIFY_DISABLE -> verifyOldPin(pin)
                            else -> false
                        }
                    },
                    successLabel = when (mode) {
                        HiddenPinMode.UNLOCK ->
                            com.example.ui.tr("Benar — terbuka!", "Correct — unlocked!")
                        HiddenPinMode.SET_NEW ->
                            com.example.ui.tr("Ulangi sekali lagi ya", "Repeat it once more")
                        HiddenPinMode.CONFIRM_NEW ->
                            com.example.ui.tr("PIN cocok!", "PIN matches!")
                        else ->
                            com.example.ui.tr("PIN benar!", "PIN accepted!")
                    },
                    onSuccessComplete = { pin ->
                        when (mode) {
                            HiddenPinMode.SET_NEW -> onSetNewPinReady(pin)
                            HiddenPinMode.CONFIRM_NEW -> onConfirmNewPin(pin)
                            HiddenPinMode.UNLOCK -> onUnlocked()
                            HiddenPinMode.VERIFY_CHANGE -> onVerifiedForChange()
                            HiddenPinMode.VERIFY_DISABLE -> onVerifiedForDisable()
                            else -> Unit
                        }
                    },
                    onFailureComplete = { pin ->
                        // Konfirmasi tidak sama: parent mengembalikan
                        // alur ke buat PIN dari awal setelah goyang.
                        if (mode == HiddenPinMode.CONFIRM_NEW) {
                            onConfirmNewPin(pin)
                        }
                    },
                    onDigitEdited = { if (error != null) onErrorChange(null) },
                    extraActionLabel = if (isSet) null else
                        com.example.ui.tr("Lupa PIN? Kirim kode ke Telegram", "Forgot PIN? Send a Telegram code"),
                    onExtraAction = if (isSet) null else ({
                        onForgotPin(
                            when (mode) {
                                HiddenPinMode.VERIFY_CHANGE -> HiddenOtpPurpose.CHANGE
                                HiddenPinMode.VERIFY_DISABLE -> HiddenOtpPurpose.DISABLE
                                else -> HiddenOtpPurpose.UNLOCK
                            }
                        )
                    }),
                    onCancel = if (mode == HiddenPinMode.UNLOCK) null else onCancel
                )
            }
        }
    }
}

private enum class HiddenPinPadPhase { IDLE, VERIFYING, SUCCESS, WRONG }

/**
 * Pad PIN/kode Liquid Glass: kotak kaca menyesuaikan panjang
 * (PIN 4-6, kode Telegram 6), digit pop, kotak aktif menyala warna
 * tema, lengkap langsung verifikasi, benar melebur jadi lingkaran
 * spinner lalu centang, salah goyang merah lalu kosong lagi.
 * PIN tersamar titik; digit kode Telegram terlihat (layar dilindungi
 * FLAG_SECURE saat PIN aktif). Keamanan tidak berubah: verifikasi
 * tetap lewat HiddenFilesPinManager, digit hanya di memori.
 */
@Composable
private fun HiddenPinPad(
    title: String,
    subtitle: String,
    submitLabel: String,
    exactLength: Int?,
    busy: Boolean,
    error: String?,
    inputLocked: Boolean = false,
    sessionEpoch: Int = 0,
    successLabel: String? = null,
    isOtp: Boolean = false,
    enteredValue: String? = null,
    onEnteredValueChange: ((String) -> Unit)? = null,
    onSubmit: suspend (String) -> Boolean,
    onSuccessComplete: (String) -> Unit,
    onFailureComplete: (String) -> Unit = {},
    onDigitEdited: () -> Unit = {},
    extraActionLabel: String? = null,
    extraActionEnabled: Boolean = true,
    onExtraAction: (() -> Unit)? = null,
    onCancel: (() -> Unit)? = null
) {
    val glass = LocalLiquidGlassColors.current
    val scope = rememberCoroutineScope()
    var localEntered by remember(title) { mutableStateOf("") }
    // OTP memakai state hoisted dari parent agar digit bertahan saat
    // pindah aplikasi; PIN tetap lokal dan hilang saat relock.
    val entered = enteredValue ?: localEntered
    fun updateEntered(value: String) {
        if (onEnteredValueChange != null) onEnteredValueChange(value)
        else localEntered = value
    }
    var phase by remember(title) { mutableStateOf(HiddenPinPadPhase.IDLE) }
    // Error dari luar fase verifikasi (mis. kirim kode gagal) tetap
    // mengosongkan ketikan seperti sebelumnya; error hasil verifikasi
    // ditangani fase WRONG setelah goyang, bukan sebelum.
    LaunchedEffect(error) {
        if (error != null && phase == HiddenPinPadPhase.IDLE) updateEntered("")
    }
    val accent = if (isOtp) glass.accentCyan else glass.accentViolet
    val maxLength = exactLength ?: 6
    // Jumlah kotak: pasti bila panjang diketahui; PIN baru/PIN lama
    // tanpa metadata mulai 4 kotak lalu tumbuh mengikuti ketikan.
    val boxCount = exactLength ?: entered.length.coerceIn(4, 6)
    val autoSubmit = exactLength != null
    val canSubmit = !busy && !inputLocked && phase == HiddenPinPadPhase.IDLE &&
        if (exactLength != null) entered.length == exactLength else entered.length in 4..6
    val keysEnabled = !busy && !inputLocked && phase == HiddenPinPadPhase.IDLE
    // Lupa PIN/Batal tetap hidup saat lockout: itu jalan keluarnya.
    val escapeEnabled = !busy && phase == HiddenPinPadPhase.IDLE

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val currentSessionEpoch by rememberUpdatedState(sessionEpoch)
    fun startVerify() {
        if (phase != HiddenPinPadPhase.IDLE || entered.isEmpty()) return
        val submitted = entered
        val epochAtStart = sessionEpoch
        phase = HiddenPinPadPhase.VERIFYING
        scope.launch {
            val ok = try {
                onSubmit(submitted)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                false
            }
            // Relock menang atas animasi sukses: bila aplikasi sudah
            // di latar belakang (Home/ganti tab) saat verifikasi atau
            // morph berjalan, transisi sukses tidak boleh membuka
            // brankas dari belakang. Pengguna memasukkan PIN lagi.
            val stillForeground = lifecycleOwner.lifecycle.currentState
                .isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)
            if (ok) {
                phase = HiddenPinPadPhase.SUCCESS
                delay(700L)
                val foregroundAfterMorph = lifecycleOwner.lifecycle.currentState
                    .isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)
                phase = HiddenPinPadPhase.IDLE
                updateEntered("")
                if (stillForeground && foregroundAfterMorph &&
                    epochAtStart == currentSessionEpoch
                ) {
                    onSuccessComplete(submitted)
                }
            } else {
                phase = HiddenPinPadPhase.WRONG
                delay(500L)
                updateEntered("")
                phase = HiddenPinPadPhase.IDLE
                if (stillForeground && epochAtStart == currentSessionEpoch) {
                    onFailureComplete(submitted)
                }
            }
        }
    }
    // Lengkap = langsung verifikasi, tanpa tombol. Hanya saat panjang
    // pasti; PIN baru 4-6 tetap pakai tombol karena pengguna yang
    // menentukan panjangnya.
    LaunchedEffect(entered, exactLength, busy, inputLocked) {
        if (autoSubmit && !busy && !inputLocked && entered.length == exactLength &&
            phase == HiddenPinPadPhase.IDLE
        ) {
            startVerify()
        }
    }
    val shakeX = remember(title) { Animatable(0f) }
    LaunchedEffect(phase) {
        if (phase == HiddenPinPadPhase.WRONG) {
            shakeX.animateTo(
                0f,
                keyframes {
                    durationMillis = 420
                    0f at 0
                    -12f at 70
                    12f at 140
                    -8f at 210
                    8f at 280
                    0f at 420
                }
            )
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(68.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.16f))
                .border(1.5.dp, accent.copy(alpha = 0.65f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                if (isOtp) Icons.AutoMirrored.Filled.Send else Icons.Default.Lock,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(34.dp)
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(accent.copy(alpha = 0.16f))
                .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
                .padding(horizontal = 12.dp, vertical = 5.dp)
        ) {
            Text(
                if (isOtp) {
                    com.example.ui.tr("BUKAN PIN • DARI TELEGRAM", "NOT YOUR PIN • FROM TELEGRAM")
                } else {
                    com.example.ui.tr("PIN FILE TERSEMBUNYI", "HIDDEN FILES PIN")
                },
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = accent,
                textAlign = TextAlign.Center
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            title,
            style = if (isOtp) {
                MaterialTheme.typography.headlineMedium
            } else {
                MaterialTheme.typography.titleLarge
            },
            fontWeight = FontWeight.Bold,
            color = glass.textPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = glass.textSecondary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(16.dp))
        // Area kotak/circle tingginya tetap agar layout tidak melompat
        // saat kotak melebur jadi lingkaran.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(76.dp)
                .offset(x = shakeX.value.dp),
            contentAlignment = Alignment.Center
        ) {
            if (phase == HiddenPinPadPhase.VERIFYING ||
                phase == HiddenPinPadPhase.SUCCESS
            ) {
                val checkScale by animateFloatAsState(
                    targetValue = if (phase == HiddenPinPadPhase.SUCCESS) 1f else 0.7f,
                    animationSpec = spring(
                        dampingRatio = 0.45f,
                        stiffness = 380f
                    ),
                    label = "hiddenPinCheckScale"
                )
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .graphicsLayer {
                            scaleX = checkScale
                            scaleY = checkScale
                        }
                        .shadow(
                            elevation = 18.dp,
                            shape = CircleShape,
                            ambientColor = accent,
                            spotColor = accent
                        )
                        .clip(CircleShape)
                        .background(
                            if (phase == HiddenPinPadPhase.SUCCESS) {
                                Color(0xFF22C55E).copy(alpha = 0.22f)
                            } else {
                                accent.copy(alpha = 0.16f)
                            }
                        )
                        .border(
                            2.dp,
                            if (phase == HiddenPinPadPhase.SUCCESS) {
                                Color(0xFF22C55E)
                            } else {
                                accent
                            },
                            CircleShape
                        )
                        .testTag("hidden_pin_morph_circle"),
                    contentAlignment = Alignment.Center
                ) {
                    if (phase == HiddenPinPadPhase.SUCCESS) {
                        Icon(
                            Icons.Default.Check,
                            contentDescription = null,
                            tint = Color(0xFF22C55E),
                            modifier = Modifier.size(40.dp)
                        )
                    } else {
                        CircularProgressIndicator(
                            modifier = Modifier.size(34.dp),
                            color = accent,
                            strokeWidth = 3.dp
                        )
                    }
                }
            } else {
                val boxWidth = when (boxCount) {
                    4 -> 56.dp
                    5 -> 48.dp
                    else -> 42.dp
                }
                val boxHeight = when (boxCount) {
                    4 -> 68.dp
                    5 -> 62.dp
                    else -> 56.dp
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    repeat(boxCount) { index ->
                        val filled = index < entered.length
                        val isActive = index == entered.length &&
                            phase == HiddenPinPadPhase.IDLE
                        val wrong = phase == HiddenPinPadPhase.WRONG
                        val digitScale by animateFloatAsState(
                            targetValue = if (filled) 1f else 0.6f,
                            animationSpec = spring(
                                dampingRatio = 0.42f,
                                stiffness = 520f
                            ),
                            label = "hiddenPinDigitPop"
                        )
                        val boxScale by animateFloatAsState(
                            targetValue = if (isActive) 1.05f else 1f,
                            animationSpec = spring(
                                dampingRatio = 0.6f,
                                stiffness = 420f
                            ),
                            label = "hiddenPinBoxScale"
                        )
                        Box(
                            modifier = Modifier
                                .size(width = boxWidth, height = boxHeight)
                                .graphicsLayer {
                                    scaleX = boxScale
                                    scaleY = boxScale
                                }
                                .shadow(
                                    elevation = if (isActive || wrong) 14.dp else 0.dp,
                                    shape = RoundedCornerShape(14.dp),
                                    ambientColor = if (wrong) {
                                        glass.statusError
                                    } else {
                                        accent
                                    },
                                    spotColor = if (wrong) {
                                        glass.statusError
                                    } else {
                                        accent
                                    }
                                )
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    when {
                                        wrong -> glass.statusError.copy(alpha = 0.18f)
                                        filled -> accent.copy(alpha = 0.20f)
                                        else -> glass.fieldSurface
                                    }
                                )
                                .border(
                                    width = if (filled || isActive || wrong) 2.dp else 1.dp,
                                    color = when {
                                        wrong -> glass.statusError
                                        filled || isActive -> accent
                                        else -> glass.fieldBorder
                                    },
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .testTag(
                                    if (isOtp) "hidden_otp_box_$index"
                                    else "hidden_pin_box_$index"
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (filled) {
                                Text(
                                    if (isOtp) entered[index].toString() else "•",
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (wrong) glass.statusError else accent,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.graphicsLayer {
                                        scaleX = digitScale
                                        scaleY = digitScale
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
        val statusText = when (phase) {
            HiddenPinPadPhase.VERIFYING ->
                com.example.ui.tr("Memeriksa…", "Checking…")
            HiddenPinPadPhase.SUCCESS ->
                successLabel ?: com.example.ui.tr("Benar!", "Correct!")
            else -> null
        }
        if (statusText != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                statusText,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (phase == HiddenPinPadPhase.SUCCESS) {
                    Color(0xFF22C55E)
                } else {
                    glass.textSecondary
                },
                textAlign = TextAlign.Center
            )
        }
        if (error != null && phase != HiddenPinPadPhase.SUCCESS) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                error,
                style = MaterialTheme.typography.bodySmall,
                color = glass.statusError,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("hidden_pin_error")
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        val keys = listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9"),
            listOf("", "0", "del")
        )
        keys.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                row.forEach { key ->
                    if (key.isEmpty()) {
                        Spacer(modifier = Modifier.size(64.dp))
                    } else {
                        val interaction = remember(key) { MutableInteractionSource() }
                        val pressed by interaction.collectIsPressedAsState()
                        val keyScale by animateFloatAsState(
                            targetValue = if (pressed) 0.9f else 1f,
                            animationSpec = spring(
                                dampingRatio = 0.5f,
                                stiffness = 600f
                            ),
                            label = "hiddenPinKeyScale"
                        )
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .graphicsLayer {
                                    scaleX = keyScale
                                    scaleY = keyScale
                                }
                                .shadow(
                                    elevation = if (pressed) 16.dp else 0.dp,
                                    shape = CircleShape,
                                    ambientColor = accent,
                                    spotColor = accent
                                )
                                .graphicsLayer {
                                    alpha = if (keysEnabled) 1f else 0.45f
                                }
                                .frostedGlassSurface(CircleShape, glass.glassSurface)
                                .clip(CircleShape)
                                .background(
                                    if (pressed) accent.copy(alpha = 0.28f)
                                    else Color.Transparent
                                )
                                .border(
                                    width = if (pressed) 2.dp else 0.dp,
                                    color = if (pressed) accent else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable(
                                    interactionSource = interaction,
                                    indication = null,
                                    enabled = keysEnabled
                                ) {
                                    onDigitEdited()
                                    updateEntered(
                                        when {
                                            key == "del" -> entered.dropLast(1)
                                            entered.length < maxLength -> entered + key
                                            else -> entered
                                        }
                                    )
                                }
                                .testTag("hidden_pin_key_$key"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (key == "del") {
                                Icon(
                                    Icons.AutoMirrored.Filled.Backspace,
                                    contentDescription = com.example.ui.tr("Hapus", "Delete"),
                                    tint = glass.textPrimary
                                )
                            } else {
                                Text(
                                    key,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = glass.textPrimary
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
        if (!autoSubmit) {
            LiquidGlassButton(
                text = if (busy) {
                    com.example.ui.tr("Membuka…", "Opening…")
                } else {
                    submitLabel
                },
                icon = if (isOtp) Icons.AutoMirrored.Filled.Send else Icons.Default.Lock,
                enabled = canSubmit,
                testTag = "btn_hidden_pin_submit",
                onClick = { startVerify() }
            )
        }
        if (extraActionLabel != null && onExtraAction != null) {
            Spacer(modifier = Modifier.height(6.dp))
            TextButton(
                onClick = {
                    // Minta kode baru = mulai dari kosong, jangan sampai
                    // kode lama ikut terkirim lagi saat verifikasi.
                    updateEntered("")
                    onExtraAction()
                },
                enabled = escapeEnabled && extraActionEnabled
            ) {
                Text(
                    extraActionLabel,
                    color = if (escapeEnabled && extraActionEnabled) {
                        accent
                    } else {
                        glass.textSecondary
                    }
                )
            }
        }
        if (onCancel != null) {
            TextButton(onClick = onCancel, enabled = escapeEnabled) {
                Text(com.example.ui.tr("Batal", "Cancel"), color = glass.textSecondary)
            }
        }
    }
}


/** Kartu hapus cache terpisah (terjemahan / sampul) dengan ukuran + konfirmasi sendiri. */
@Composable
private fun SplitCacheCard(
    title: String,
    subtitle: String,
    body: String,
    sizeBytes: Long,
    buttonText: String,
    confirmTitle: String,
    confirmBody: String,
    cardTag: String,
    badgeTag: String,
    buttonTag: String,
    confirmTag: String,
    onClear: () -> Unit
) {
    val glass = LocalLiquidGlassColors.current
    var showConfirm by remember { mutableStateOf(false) }
    LiquidGlassCard(modifier = Modifier.testTag(cardTag)) {
        LiquidSectionHeader(
            icon = Icons.Default.DeleteOutline,
            title = title,
            subtitle = subtitle,
            iconTint = glass.accentCyan,
            trailing = {
                LiquidStatusPill(
                    text = BackupAndRestoreOrchestrator.formatBytes(sizeBytes),
                    color = glass.accentCyan,
                    modifier = Modifier.testTag(badgeTag)
                )
            }
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodySmall,
            color = glass.textSecondary
        )
        Spacer(modifier = Modifier.height(10.dp))
        LiquidGlassButton(
            text = "$buttonText (${BackupAndRestoreOrchestrator.formatBytes(sizeBytes)})",
            icon = Icons.Default.DeleteOutline,
            onClick = { showConfirm = true },
            modifier = Modifier.fillMaxWidth(),
            isPrimary = false,
            testTag = buttonTag
        )
    }
    if (showConfirm) {
        AlertDialog(
            onDismissRequest = { showConfirm = false },
            containerColor = glass.dialogSurface,
            title = { Text(confirmTitle, color = glass.textPrimary) },
            text = { Text(confirmBody, color = glass.textSecondary) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showConfirm = false
                        onClear()
                    },
                    modifier = Modifier.testTag(confirmTag)
                ) {
                    Text(com.example.ui.tr("Hapus", "Delete"), color = glass.statusError)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirm = false }) {
                    Text(com.example.ui.tr("Batal", "Cancel"))
                }
            }
        )
    }
}
