package com.example.ui.screens

import android.content.Intent
import android.content.pm.ApplicationInfo
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.prefs.BackupSettingsState
import com.example.ui.components.LiquidGlassButton
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidSectionHeader
import com.example.ui.components.LiquidStatusPill
import com.example.ui.theme.LocalLiquidGlassColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class SelectableApp(
    val label: String,
    val packageName: String,
    val isSystem: Boolean
)

/**
 * Beta.14: sub-layar Teruskan Notifikasi ke Telegram.
 * Memakai komponen dan gaya yang sama persis dengan Pengaturan yang ada;
 * tidak mengubah tampilan layar lain.
 */
@Composable
fun NotificationForwardingScreen(
    settings: BackupSettingsState,
    listenerAccessGranted: Boolean,
    onBack: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectedPackagesChange: (Set<String>) -> Unit,
    onSaveKeywords: (String, String) -> Unit,
    onEmergencyStop: () -> Unit,
    onClearQueue: () -> Unit,
    onOpenAccessSettings: () -> Unit,
    bottomContentPadding: Dp = 115.dp
) {
    val glass = LocalLiquidGlassColors.current
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var showSystemApps by remember { mutableStateOf(false) }
    var includeKeywords by remember(settings.notificationIncludeKeywords) {
        mutableStateOf(settings.notificationIncludeKeywords)
    }
    var excludeKeywords by remember(settings.notificationExcludeKeywords) {
        mutableStateOf(settings.notificationExcludeKeywords)
    }
    var apps by remember { mutableStateOf<List<SelectableApp>>(emptyList()) }

    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.IO) {
            runCatching {
                val pm = context.packageManager
                val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                pm.queryIntentActivities(intent, 0)
                    .mapNotNull { resolve ->
                        val info = resolve.activityInfo?.applicationInfo ?: return@mapNotNull null
                        val pkg = info.packageName ?: return@mapNotNull null
                        if (pkg == context.packageName) return@mapNotNull null
                        SelectableApp(
                            label = pm.getApplicationLabel(info).toString().ifBlank { pkg },
                            packageName = pkg,
                            isSystem = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                        )
                    }
                    .distinctBy { it.packageName }
                    .sortedBy { it.label.lowercase() }
            }.getOrDefault(emptyList())
        }
    }

    val selected = settings.notificationSelectedPackages
    val visibleApps = remember(apps, searchQuery, showSystemApps, selected) {
        apps.filter { app ->
            (showSystemApps || !app.isSystem || app.packageName in selected) &&
                (searchQuery.isBlank() ||
                    app.label.contains(searchQuery, ignoreCase = true) ||
                    app.packageName.contains(searchQuery, ignoreCase = true))
        }.sortedWith(
            compareByDescending<SelectableApp> { it.packageName in selected }
                .thenBy { it.label.lowercase() }
        )
    }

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

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("notification_forwarding_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("btn_notification_back")) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Kembali",
                        tint = glass.textPrimary
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Teruskan Notifikasi",
                        style = MaterialTheme.typography.headlineMedium,
                        color = glass.textPrimary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Notifikasi aplikasi terpilih diteruskan ke Bot Notifikasi Telegram Anda sendiri.",
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textSecondary
                    )
                }
            }
        }

        item {
            LiquidGlassCard {
                LiquidSectionHeader(
                    icon = Icons.Default.Notifications,
                    title = "Akses & Status",
                    subtitle = "Fitur opsional, mati secara bawaan",
                    iconTint = glass.accentCyan,
                    trailing = {
                        LiquidStatusPill(
                            text = when {
                                settings.notificationEmergencyStopped -> "BERHENTI DARURAT"
                                !settings.notificationForwardingEnabled -> "NONAKTIF"
                                listenerAccessGranted -> "AKTIF"
                                else -> "AKSES BELUM DIBERIKAN"
                            },
                            color = glass.accentCyan,
                            modifier = Modifier.testTag("badge_notification_forwarding")
                        )
                    }
                )
                Spacer(modifier = Modifier.height(10.dp))
                NotificationToggleRow(
                    title = "Teruskan Notifikasi ke Telegram",
                    subtitle = "Hanya aplikasi yang dipilih di bawah yang isinya dibaca dan diteruskan.",
                    checked = settings.notificationForwardingEnabled &&
                        !settings.notificationEmergencyStopped,
                    onCheckedChange = onToggleEnabled
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (listenerAccessGranted) {
                        "Akses notifikasi sudah diberikan ke aplikasi ini."
                    } else {
                        "Akses notifikasi belum diberikan. Aktifkan \"Teruskan Notifikasi ke Telegram\" di pengaturan Android. Pada Android 13+ hasil sideload, buka Info aplikasi → ⋮ → Izinkan pengaturan terbatas bila pilihan akses terkunci."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )
                Spacer(modifier = Modifier.height(12.dp))
                LiquidGlassButton(
                    text = "Buka Pengaturan Akses Notifikasi",
                    icon = Icons.Default.Notifications,
                    onClick = onOpenAccessSettings,
                    modifier = Modifier.fillMaxWidth(),
                    isPrimary = !listenerAccessGranted,
                    testTag = "btn_open_notification_access"
                )
            }
        }

        item {
            LiquidGlassCard {
                LiquidSectionHeader(
                    icon = Icons.Default.CheckCircle,
                    title = "Pilih Aplikasi",
                    subtitle = "${selected.size} aplikasi dipilih",
                    iconTint = glass.accentCyan
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_notification_app_search"),
                    label = { Text("Cari aplikasi") },
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = null, tint = glass.accentCyan)
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = inputColors
                )
                Spacer(modifier = Modifier.height(6.dp))
                NotificationToggleRow(
                    title = "Tampilkan aplikasi sistem",
                    subtitle = "Aplikasi bawaan perangkat ikut ditampilkan dalam daftar.",
                    checked = showSystemApps,
                    onCheckedChange = { showSystemApps = it }
                )
                if (selected.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    LiquidGlassButton(
                        text = "Hapus Semua Pilihan",
                        icon = Icons.Default.DeleteOutline,
                        onClick = { onSelectedPackagesChange(emptySet()) },
                        modifier = Modifier.fillMaxWidth(),
                        isPrimary = false,
                        testTag = "btn_notification_clear_selection"
                    )
                }
            }
        }

        items(visibleApps, key = { it.packageName }) { app ->
            LiquidGlassCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onSelectedPackagesChange(
                                if (app.packageName in selected) selected - app.packageName
                                else selected + app.packageName
                            )
                        }
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = app.label,
                            style = MaterialTheme.typography.titleSmall,
                            color = glass.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = app.packageName,
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Switch(
                        checked = app.packageName in selected,
                        onCheckedChange = { checked ->
                            onSelectedPackagesChange(
                                if (checked) selected + app.packageName
                                else selected - app.packageName
                            )
                        },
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
        }

        item {
            LiquidGlassCard {
                LiquidSectionHeader(
                    icon = Icons.Default.Search,
                    title = "Filter Kata Kunci",
                    subtitle = "Pisahkan dengan koma; kosong berarti tanpa filter",
                    iconTint = glass.accentCyan
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = includeKeywords,
                    onValueChange = { includeKeywords = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_notification_include_keywords"),
                    label = { Text("Hanya teruskan bila mengandung") },
                    placeholder = { Text("Contoh: pembayaran, transfer") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = inputColors
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = excludeKeywords,
                    onValueChange = { excludeKeywords = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_notification_exclude_keywords"),
                    label = { Text("Jangan teruskan bila mengandung") },
                    placeholder = { Text("Contoh: promo, diskon") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = inputColors
                )
                Spacer(modifier = Modifier.height(12.dp))
                LiquidGlassButton(
                    text = "Simpan Filter",
                    icon = Icons.Default.CheckCircle,
                    onClick = { onSaveKeywords(includeKeywords, excludeKeywords) },
                    modifier = Modifier.fillMaxWidth(),
                    isPrimary = true,
                    testTag = "btn_notification_save_keywords"
                )
            }
        }

        item {
            LiquidGlassCard {
                LiquidSectionHeader(
                    icon = Icons.Default.Info,
                    title = "Privasi",
                    subtitle = "Isi notifikasi hanya ke bot Anda sendiri",
                    iconTint = glass.accentCyan
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Fitur ini mati secara bawaan dan daftar aplikasi kosong sampai Anda memilih sendiri. " +
                        "Isi notifikasi hanya dibaca dari aplikasi terpilih, lalu dikirim ke Bot Notifikasi Telegram " +
                        "yang Anda konfigurasi — bukan ke server pengembang. Notifikasi dari aplikasi lain tidak " +
                        "dibaca isinya; kedatangannya hanya dipakai sebagai pemicu memeriksa file backup baru. " +
                        "Antrean tersimpan terenkripsi perangkat di database aplikasi dan terhapus setelah terkirim " +
                        "atau kedaluwarsa 24 jam.",
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 10.dp),
                    color = glass.divider
                )
                LiquidGlassButton(
                    text = "Kosongkan Antrean Notifikasi",
                    icon = Icons.Default.DeleteOutline,
                    onClick = onClearQueue,
                    modifier = Modifier.fillMaxWidth(),
                    isPrimary = false,
                    testTag = "btn_notification_clear_queue"
                )
                Spacer(modifier = Modifier.height(8.dp))
                LiquidGlassButton(
                    text = "Berhenti Darurat",
                    icon = Icons.Default.WarningAmber,
                    onClick = onEmergencyStop,
                    modifier = Modifier.fillMaxWidth(),
                    isPrimary = false,
                    testTag = "btn_notification_emergency_stop"
                )
            }
        }
    }
}

@Composable
private fun NotificationToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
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
