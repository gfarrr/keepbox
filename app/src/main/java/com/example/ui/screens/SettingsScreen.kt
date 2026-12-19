package com.example.ui.screens

import android.content.Intent
import android.net.Uri

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PersonPin
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.filled.Wifi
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
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.backup.BackupAndRestoreOrchestrator
import com.example.data.db.MonitoredFolderEntity
import com.example.data.prefs.AutoClearCacheInterval
import com.example.data.prefs.BackupSettingsState
import com.example.data.prefs.NetworkPolicyMode
import com.example.data.prefs.UploadSpeedMode
import com.example.security.BotConfigStatus
import com.example.ui.BotConnectionSummary
import com.example.ui.BotFormInputState
import com.example.ui.components.LiquidGlassButton
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidOptionChip
import com.example.ui.components.LiquidSectionHeader
import com.example.ui.components.LiquidSegmentOption
import com.example.ui.components.LiquidSegmentedBar
import com.example.ui.components.LiquidStatusPill
import com.example.ui.theme.LiquidColorPreset
import com.example.ui.theme.LocalLiquidGlassColors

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
    onRemoveSafFolder: (Long) -> Unit,
    onExportCatalog: () -> Unit,
    onImportCatalog: () -> Unit,
    onSendSnapshotToTelegram: () -> Unit,
    onChangeThemeMode: (String) -> Unit,
    onChangeThemeColorPreset: (String) -> Unit = {},
    onChangeEqSettings: (Boolean, String, List<Int>) -> Unit = { _, _, _ -> },
    onChangeAppLanguage: (String) -> Unit = {},
    onChangeLyricsTargetLanguage: (String) -> Unit = {},
    previewCacheSizeBytes: Long = 0L,
    onClearPreviewCacheNow: () -> Unit = {},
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
                    text = "Pengaturan & Bot",
                    style = MaterialTheme.typography.headlineMedium,
                    color = glass.textPrimary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Kelola Backup Bot, Logging Bot, jaringan, performa upload, cache, dan tampilan Liquid Glass.",
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )
            }

            item {
                SettingsMenuGroup(title = com.example.ui.tr("Bot Telegram", "Telegram Bots")) {
                    SettingsMenuRow(
                        icon = Icons.Default.SmartToy,
                        title = "A. Backup Bot",
                        subtitle = "Tujuan utama file & manifest backup",
                        iconTint = glass.accentCyan,
                        statusText = backupBot.status.displayLabel,
                        statusColor = statusToColor(backupBot.status),
                        testTag = "settings_menu_backup_bot",
                        onClick = { selectedCategory = SettingsCategory.BACKUP_BOT }
                    )
                    SettingsMenuDivider()
                    SettingsMenuRow(
                        icon = Icons.Default.Groups,
                        title = "B. Logging Bot",
                        subtitle = "Bot terpisah khusus laporan grup log",
                        iconTint = glass.accentViolet,
                        statusText = loggingBot.status.displayLabel,
                        statusColor = statusToColor(loggingBot.status),
                        testTag = "settings_menu_logging_bot",
                        onClick = { selectedCategory = SettingsCategory.LOGGING_BOT }
                    )
                    if (notificationBot != null) {
                        SettingsMenuDivider()
                        SettingsMenuRow(
                            icon = Icons.Default.Notifications,
                            title = "C. Bot Notifikasi",
                            subtitle = "Bot terpisah khusus teruskan notifikasi",
                            iconTint = glass.accentCyan,
                            statusText = notificationBot.status.displayLabel,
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
                        subtitle = settings.networkPolicy.label,
                        iconTint = glass.accentCyan,
                        testTag = "settings_menu_network",
                        onClick = { selectedCategory = SettingsCategory.NETWORK }
                    )
                    SettingsMenuDivider()
                    SettingsMenuRow(
                        icon = Icons.Default.Speed,
                        title = com.example.ui.tr("Performa Upload", "Upload Performance"),
                        subtitle = "${settings.maxConcurrentUploads} file bersamaan · ${settings.uploadSpeedMode.label}",
                        iconTint = glass.accentCyan,
                        testTag = "settings_menu_upload_performance",
                        onClick = { selectedCategory = SettingsCategory.UPLOAD_PERFORMANCE }
                    )
                    SettingsMenuDivider()
                    SettingsMenuRow(
                        icon = Icons.Default.CloudSync,
                        title = com.example.ui.tr("Auto Backup & Kategori", "Auto Backup & Categories"),
                        subtitle = if (settings.autoBackupEnabled) {
                            "Aktif · ${monitoredFolders.size} folder SAF"
                        } else {
                            "Nonaktif · ${monitoredFolders.size} folder SAF"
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
                        subtitle = "${BackupAndRestoreOrchestrator.formatBytes(previewCacheSizeBytes)} · otomatis: ${settings.autoClearCacheInterval.label}",
                        iconTint = glass.accentCyan,
                        testTag = "settings_menu_preview_cache",
                        onClick = { selectedCategory = SettingsCategory.PREVIEW_CACHE }
                    )
                    SettingsMenuDivider()
                    SettingsMenuRow(
                        icon = Icons.Default.Storage,
                        title = com.example.ui.tr("Katalog & Pemulihan Indeks", "Catalog & Index Recovery"),
                        subtitle = "Cadangkan indeks file_id untuk ganti perangkat",
                        iconTint = glass.accentViolet,
                        testTag = "settings_menu_catalog",
                        onClick = { selectedCategory = SettingsCategory.CATALOG }
                    )
                    SettingsMenuDivider()
                    SettingsMenuRow(
                        icon = Icons.Default.Palette,
                        title = com.example.ui.tr("Tampilan Liquid Glass", "Liquid Glass Appearance"),
                        subtitle = "${themeModeLabel(settings.darkThemeMode)} · ${LiquidColorPreset.fromNameOrDefault(settings.themeColorPreset).displayName}",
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
                        subtitle = if (settings.eqEnabled) "Aktif · ${settings.eqPreset}" else "Mati",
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
                    modifier = Modifier.testTag("btn_settings_subpage_back")
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Kembali",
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
                            subtitle = "Tujuan utama file & manifest backup",
                            iconTint = glass.accentCyan,
                            trailing = {
                                LiquidStatusPill(
                                    text = backupBot.status.displayLabel,
                                    color = statusColor,
                                    modifier = Modifier.testTag("badge_status_backup_bot")
                                )
                            }
                        )

                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Semua operasi upload file, pengiriman manifest, dan snapshot katalog hanya diarahkan ke User ID / Chat ID tujuan yang terverifikasi di bawah ini.",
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
                            label = { Text("Telegram User ID / Chat ID Tujuan") },
                            placeholder = { Text("Contoh: 123456789") },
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
                                text = "Tes Koneksi",
                                icon = Icons.Default.NetworkCheck,
                                onClick = onTestBackupBotConnection,
                                enabled = !backupBotForm.isBusy,
                                modifier = Modifier.weight(1f),
                                isPrimary = false,
                                testTag = "btn_test_backup_bot_connection"
                            )
                            LiquidGlassButton(
                                text = "Verifikasi",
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
                                text = if (backupBot.ownerIdentityPaired) "Pairing Tervalidasi" else "Pairing PIN Pemilik",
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
                            subtitle = "Bot terpisah khusus laporan grup log",
                            iconTint = glass.accentViolet,
                            trailing = {
                                LiquidStatusPill(
                                    text = loggingBot.status.displayLabel,
                                    color = statusColor,
                                    modifier = Modifier.testTag("badge_status_logging_bot")
                                )
                            }
                        )

                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Wajib berbeda dari Backup Bot. Seluruh laporan aktivitas hanya diarahkan ke Telegram Group ID yang terverifikasi di bawah ini (dengan redaksi rahasia otomatis).",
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
                            label = { Text("Logging Bot API Token (Terpisah)") },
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
                            label = { Text("Telegram Group ID Tujuan Log") },
                            placeholder = { Text("Contoh: -1001234567890") },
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
                                text = "Tes Koneksi",
                                icon = Icons.Default.NetworkCheck,
                                onClick = onTestLoggingBotConnection,
                                enabled = !loggingBotForm.isBusy,
                                modifier = Modifier.weight(1f),
                                isPrimary = false,
                                testTag = "btn_test_logging_bot_connection"
                            )
                            LiquidGlassButton(
                                text = "Kirim Log Tes",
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
                                text = "Hapus Konfigurasi Logging Bot",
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
                            title = "Teruskan Log ke Grup Telegram",
                            subtitle = "Kirim laporan aktivitas hanya ke Group ID terkonfigurasi di atas.",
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
                                title = "C. Bot Notifikasi",
                                subtitle = "Bot terpisah khusus teruskan notifikasi",
                                iconTint = glass.accentCyan,
                                trailing = {
                                    LiquidStatusPill(
                                        text = notificationBot.status.displayLabel,
                                        color = statusColor,
                                        modifier = Modifier.testTag("badge_status_notification_bot")
                                    )
                                }
                            )

                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Opsional dan mati secara bawaan. Notifikasi hanya dari aplikasi yang Anda pilih yang diteruskan ke Chat ID / Group ID tujuan bot ketiga ini.",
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
                                label = { Text("Bot Notifikasi API Token (Terpisah)") },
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
                                label = { Text("Telegram Chat ID / Group ID Tujuan Notifikasi") },
                                placeholder = { Text("Contoh: 123456789 atau -1001234567890") },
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
                                    text = "Tes Koneksi",
                                    icon = Icons.Default.NetworkCheck,
                                    onClick = onTestNotificationBotConnection,
                                    enabled = !notificationBotForm.isBusy,
                                    modifier = Modifier.weight(1f),
                                    isPrimary = false,
                                    testTag = "btn_test_notification_bot_connection"
                                )
                                LiquidGlassButton(
                                    text = "Verifikasi",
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
                                text = "Pilih Aplikasi & Privasi Notifikasi",
                                icon = Icons.Default.Notifications,
                                onClick = onOpenNotificationForwarding,
                                modifier = Modifier.fillMaxWidth(),
                                isPrimary = false,
                                testTag = "btn_open_notification_forwarding"
                            )

                            if (notificationBot.config != null) {
                                Spacer(modifier = Modifier.height(8.dp))
                                LiquidGlassButton(
                                    text = "Hapus Konfigurasi Bot Notifikasi",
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
                            subtitle = "Atur jaringan yang diizinkan untuk backup otomatis",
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
                                    title = mode.label,
                                    subtitle = mode.description
                                )
                            }
                        }

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 10.dp),
                            color = glass.divider
                        )

                        SettingToggleRow(
                            title = "Tunda File Besar (>25 MB) di Seluler",
                            subtitle = "Hemat kuota seluler dengan menunggu Wi-Fi untuk file berukuran besar.",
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
                            subtitle = "Concurrency & ritme batas laju Telegram",
                            iconTint = glass.accentCyan
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LiquidStatusPill(
                                text = "${settings.maxConcurrentUploads} File Bersamaan",
                                color = glass.accentCyan,
                                modifier = Modifier.testTag("badge_active_concurrency")
                            )
                            LiquidStatusPill(
                                text = "Aktif: ${settings.uploadSpeedMode.label}",
                                color = glass.accentViolet,
                                modifier = Modifier.testTag("badge_active_upload_speed")
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "1. Jumlah Upload Bersamaan",
                            style = MaterialTheme.typography.titleSmall,
                            color = glass.textPrimary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Default: 1 file. Berlaku untuk Auto Backup & upload manual tanpa mengganggu proses aktif.",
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
                            text = "2. Optimasi Kecepatan Upload",
                            style = MaterialTheme.typography.titleSmall,
                            color = glass.textPrimary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Atur ritme jeda request agar stabil dan patuh pada batas laju API Telegram.",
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
                                    title = if (speedMode == UploadSpeedMode.SEDANG) "${speedMode.label} (Default)" else speedMode.label,
                                    subtitle = speedMode.description,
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
                                text = "Stabilitas & Rate Limit: Scheduler terpusat mematuhi retry_after HTTP 429, retry bertahap maksimal ${settings.uploadSpeedMode.maxRetryAttempts}x, dan menjaga RAM tetap ringan via streaming.",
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
                            subtitle = "Pilih media dan batas kondisi perangkat",
                            iconTint = glass.accentCyan
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        SettingToggleRow(
                            title = "Sakelar Utama Auto Backup",
                            subtitle = "Pantau perubahan MediaStore & rekonsiliasi berkala melalui WorkManager.",
                            checked = settings.autoBackupEnabled,
                            onCheckedChange = onToggleAutoBackup
                        )
                        SettingToggleRow(
                            title = stringResource(R.string.standby_24x7_title),
                            subtitle = stringResource(R.string.standby_24x7_subtitle),
                            checked = settings.standby24x7Enabled,
                            onCheckedChange = onToggleStandby24x7,
                            toggleModifier = Modifier.testTag("toggle_standby_24x7")
                        )
                        if (isBatteryOptimized) {
                            Spacer(modifier = Modifier.height(6.dp))
                            LiquidGlassButton(
                                text = "Izinkan Baterai Tanpa Batas (24/7)",
                                icon = Icons.Default.BatteryAlert,
                                onClick = onRequestBatteryUnrestricted,
                                modifier = Modifier.fillMaxWidth(),
                                isPrimary = false,
                                testTag = "btn_settings_battery_unrestricted"
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                        }
                        SettingToggleRow(
                            title = "Foto & Gambar (JPG, PNG, WEBP, HEIC, RAW)",
                            subtitle = "Dikirim sebagai dokumen asli tanpa kompresi ulang.",
                            checked = settings.backupPhotos,
                            onCheckedChange = { onToggleCategories(it, null, null) }
                        )
                        SettingToggleRow(
                            title = "Video (MP4, MOV, MKV, WEBM, AVI)",
                            subtitle = "File besar otomatis dipecah per ${settings.chunkSizeMiB} MiB tanpa re-encoding.",
                            checked = settings.backupVideos,
                            onCheckedChange = { onToggleCategories(null, it, null) }
                        )
                        SettingToggleRow(
                            title = "Semua Format File & Dokumen Universal",
                            subtitle = "Mendukung PDF, ZIP, APK, Audio, Database, hingga file tanpa ekstensi.",
                            checked = settings.backupDocuments,
                            onCheckedChange = { onToggleCategories(null, null, it) }
                        )

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 8.dp),
                            color = glass.divider
                        )

                        SettingToggleRow(
                            title = "Hanya Saat Mengisi Daya",
                            subtitle = "Jalankan Auto Backup latar belakang hanya ketika charger terpasang.",
                            checked = settings.requireCharging,
                            onCheckedChange = { onUpdateConstraints(null, it, null) }
                        )
                        SettingToggleRow(
                            title = "Jeda Saat Baterai Lemah (<18%)",
                            subtitle = "Hentikan sementara unggahan otomatis saat baterai hampir habis.",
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
                                text = "Ukuran Pemecahan File Besar",
                                style = MaterialTheme.typography.titleSmall,
                                color = glass.textPrimary
                            )
                            LiquidStatusPill(
                                text = "${settings.chunkSizeMiB} MiB / Bagian",
                                color = glass.accentCyan
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Batas unduhan getFile Bot API adalah ~20 MB. Ukuran 15 MiB direkomendasikan agar semua bagian dapat dipulihkan aman.",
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
                                text = "Folder Pantauan SAF (${monitoredFolders.size})",
                                style = MaterialTheme.typography.titleSmall,
                                color = glass.textPrimary
                            )
                            LiquidGlassButton(
                                text = "Tambah Folder",
                                icon = Icons.Default.CreateNewFolder,
                                onClick = onAddSafFolder,
                                isPrimary = false,
                                testTag = "btn_add_saf_folder"
                            )
                        }

                        if (monitoredFolders.isEmpty()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Belum ada folder khusus yang dipilih melalui Storage Access Framework.",
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.textSecondary
                            )
                        } else {
                            Spacer(modifier = Modifier.height(8.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                monitoredFolders.forEach { folder ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(OptionTileShape14)
                                            .background(glass.fieldSurface)
                                            .border(1.dp, glass.fieldBorder, OptionTileShape14)
                                            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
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
                                        IconButton(onClick = { onRemoveSafFolder(folder.id) }) {
                                            Icon(Icons.Default.DeleteOutline, contentDescription = "Hapus Folder", tint = glass.statusError)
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
                            subtitle = "Bebaskan ruang cache foto, vidio, & musik",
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
                            text = "Hapus cache media yang pernah dilihat untuk menghemat penyimpanan perangkat. Sampul kecil di galeri Koleksi tetap dipertahankan.",
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textSecondary
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        LiquidGlassButton(
                            text = "Hapus Cache Sekarang (${BackupAndRestoreOrchestrator.formatBytes(previewCacheSizeBytes)})",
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
                                text = "Penghapus Cache Otomatis",
                                style = MaterialTheme.typography.titleSmall,
                                color = glass.textPrimary
                            )
                            LiquidStatusPill(
                                text = "Aktif: ${settings.autoClearCacheInterval.label}",
                                color = if (settings.autoClearCacheInterval == AutoClearCacheInterval.OFF) glass.textSecondary else glass.statusSuccess,
                                modifier = Modifier.testTag("badge_auto_clear_cache_interval")
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Pilih jadwal pembersihan otomatis untuk cache media pratinjau:",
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
                                    label = interval.label,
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
                                    label = interval.label,
                                    selected = settings.autoClearCacheInterval == interval,
                                    onClick = { onSelectAutoClearCacheInterval(interval) },
                                    modifier = Modifier.weight(1f),
                                    testTag = "chip_auto_clear_cache_${interval.name.lowercase()}"
                                )
                            }
                        }
                    }
                }
            }
            SettingsCategory.CATALOG -> {
                // Section 4: Katalog Lokal & Snapshot ke Telegram
                item {
                    LiquidGlassCard {
                        LiquidSectionHeader(
                            icon = Icons.Default.Storage,
                            title = com.example.ui.tr("Katalog & Pemulihan Indeks", "Catalog & Index Recovery"),
                            subtitle = "Cadangkan indeks file_id untuk ganti perangkat",
                            iconTint = glass.accentViolet
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Telegram Bot API tidak mengizinkan bot membaca riwayat pesan lama secara bebas. Ekspor katalog atau kirim Snapshot Katalog ke tujuan Backup Bot agar indeks tetap aman.",
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textSecondary
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            LiquidGlassButton(
                                text = "Ekspor JSON",
                                icon = Icons.Default.Download,
                                onClick = onExportCatalog,
                                modifier = Modifier.weight(1f),
                                isPrimary = false,
                                testTag = "btn_export_catalog"
                            )
                            LiquidGlassButton(
                                text = "Impor JSON",
                                icon = Icons.Default.UploadFile,
                                onClick = onImportCatalog,
                                modifier = Modifier.weight(1f),
                                isPrimary = false,
                                testTag = "btn_import_catalog"
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        LiquidGlassButton(
                            text = "Kirim Snapshot ke Tujuan Backup",
                            icon = Icons.Default.CloudUpload,
                            onClick = onSendSnapshotToTelegram,
                            modifier = Modifier.fillMaxWidth(),
                            isPrimary = true,
                            testTag = "btn_snapshot_telegram"
                        )
                    }
                }
            }
            SettingsCategory.EQUALIZER -> {
                item {
                    LiquidGlassCard {
                        LiquidSectionHeader(
                            icon = Icons.Default.Equalizer,
                            title = com.example.ui.tr("Equalizer Musik", "Music Equalizer"),
                            subtitle = "Atur suara pemutar musik Keepbox",
                            iconTint = glass.accentCyan
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        SettingToggleRow(
                            title = com.example.ui.tr("Aktifkan Equalizer", "Enable Equalizer"),
                            subtitle = "Berlaku untuk musik yang diputar di Keepbox",
                            checked = settings.eqEnabled,
                            onCheckedChange = { enabled ->
                                onChangeEqSettings(enabled, settings.eqPreset, settings.eqBandLevelsMb)
                            }
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        val presets = remember {
                            listOf(
                                "FLAT" to listOf(0, 0, 0, 0, 0),
                                "BASS" to listOf(600, 400, 0, -200, -200),
                                "TREBLE" to listOf(-200, -100, 0, 400, 600),
                                "VOKAL" to listOf(-300, 0, 500, 400, 0),
                                "POP" to listOf(300, 100, 300, 200, 300),
                                "ROCK" to listOf(500, 200, -100, 300, 500)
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
                                    label = name.lowercase().replaceFirstChar { it.uppercase() },
                                    selected = settings.eqPreset == name,
                                    onClick = { onChangeEqSettings(true, name, levels) },
                                    testTag = "eq_preset_${name.lowercase()}"
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        val bandLabels = listOf("60 Hz", "230 Hz", "910 Hz", "3,6 kHz", "14 kHz")
                        bandLabels.forEachIndexed { index, label ->
                            var localDb by remember(index, settings.eqBandLevelsMb.getOrElse(index) { 0 }) {
                                mutableStateOf(settings.eqBandLevelsMb.getOrElse(index) { 0 } / 100f)
                            }
                            val levelDb = localDb
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(label, style = MaterialTheme.typography.bodyMedium, color = glass.textPrimary)
                                Text(
                                    "${if (levelDb > 0) "+" else ""}${levelDb.toInt()} dB",
                                    style = MaterialTheme.typography.bodyMedium, color = glass.textSecondary
                                )
                            }
                            Slider(
                                value = levelDb,
                                onValueChange = { value -> localDb = value },
                                onValueChangeFinished = {
                                    val newLevels = settings.eqBandLevelsMb.toMutableList()
                                    while (newLevels.size < 5) newLevels.add(0)
                                    newLevels[index] = (localDb * 100).toInt()
                                    onChangeEqSettings(settings.eqEnabled, "CUSTOM", newLevels)
                                },
                                valueRange = -12f..12f,
                                steps = 23,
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
                            subtitle = "Palet lembut & nyaman di mata untuk siang maupun malam",
                            iconTint = glass.accentCyan
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        val themeModes = remember { listOf("DARK", "LIGHT", "SYSTEM") }
                        val themeOptions = remember {
                            listOf(
                                LiquidSegmentOption("Gelap", "theme_mode_dark"),
                                LiquidSegmentOption("Terang", "theme_mode_light"),
                                LiquidSegmentOption("Sistem", "theme_mode_system")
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
                                text = "Perpaduan Warna",
                                style = MaterialTheme.typography.titleSmall,
                                color = glass.textPrimary
                            )
                            LiquidStatusPill(
                                text = "${activePreset.displayName} (${activePreset.pairLabel})",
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
                                        text = "Catatan Keamanan & Batasan Platform",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = glass.textPrimary
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "• Aplikasi tidak pernah mengirim data secara otomatis ke Chat ID yang tidak dikonfigurasi.\n" +
                                        "• Jika ID tujuan diubah, antrean otomatis dihentikan hingga tujuan baru diverifikasi ulang.\n" +
                                        "• Token dilindungi AES-256-GCM Android Keystore dan selalu diredaksi dari seluruh log.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = glass.textSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Kategori sub-halaman Pengaturan; judul dipakai di header sub-halaman. */
private enum class SettingsCategory(val title: String) {
    BACKUP_BOT("A. Backup Bot"),
    LOGGING_BOT("B. Logging Bot"),
    NOTIFICATION_BOT("C. Bot Notifikasi"),
    NETWORK("Jaringan & Data"),
    UPLOAD_PERFORMANCE("Performa Upload"),
    AUTO_BACKUP("Auto Backup & Kategori"),
    PREVIEW_CACHE("Cache Pratinjau"),
    CATALOG("Katalog & Pemulihan Indeks"),
    APPEARANCE("Tampilan Liquid Glass"),
    EQUALIZER("Equalizer Musik"),
    LANGUAGE("Bahasa")
}

private fun themeModeLabel(mode: String): String = when (mode) {
    "LIGHT" -> "Terang"
    "SYSTEM" -> "Sistem"
    else -> "Gelap"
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
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = glass.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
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
            LiquidStatusPill(text = statusText, color = statusColor, compact = true)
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
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "© 2026 gfar",
            style = MaterialTheme.typography.bodySmall,
            color = glass.textSecondary,
            textAlign = TextAlign.Center
        )
        Text(
            text = "by_gfar · dibuat dengan ❤️",
            style = MaterialTheme.typography.bodySmall,
            color = glass.textSecondary,
            textAlign = TextAlign.Center
        )
    }

    if (showDonation) {
        Dialog(onDismissRequest = { showDonation = false }) {
            LiquidGlassCard(isDialog = true, accentGlow = glass.accentCyan) {
                Text(
                    text = "Dukung Pengembang",
                    style = MaterialTheme.typography.titleLarge,
                    color = glass.textPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Aplikasi ini gratis tanpa langganan. Donasi sukarela " +
                        "membantu pengembangan berikutnya.",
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
                    "USDT · Jaringan BEP20" to
                        "0x902808fac9d9C698C16674450a3E585Ca322501e",
                    "USDT · Jaringan Tron (TRC-20)" to
                        "TMvaX8ejQry14f8suxnKeU3svxzssbwRgz",
                    "BTC · Jaringan Bitcoin" to
                        "bc1qw5tmzs84m2jylne9p3wku7yzqd4e24m9xh09fj"
                ).forEach { (label, address) ->
                    LiquidGlassButton(
                        text = if (copiedLabel == label) "Tersalin ✓ $label"
                        else "Salin $label",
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
                    text = "Periksa jaringan tujuan sebelum mengirim kripto.",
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
                    contentDescription = "Aktif",
                    tint = Color(0xFF0E141B),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = preset.displayName,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                ),
                color = glass.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = preset.pairLabel,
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
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = toggleModifier,
            colors = SwitchDefaults.colors(
                checkedThumbColor = glass.onAccent,
                checkedTrackColor = glass.accentCyan,
                uncheckedThumbColor = glass.textSecondary,
                uncheckedTrackColor = glass.fieldSurface,
                uncheckedBorderColor = glass.fieldBorder
            )
        )
    }
}
