package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.BuildConfig
import com.example.ui.components.LiquidGlassButton
import com.example.ui.components.LiquidGlassCard
import com.example.ui.theme.LocalLiquidGlassColors
import com.example.ui.tr
import com.example.update.AvailableUpdate
import com.example.update.UpdateChecker
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Popup pembaruan dengan gaya yang sama seperti dialog lain di aplikasi
 * (LiquidGlassCard isDialog + LiquidGlassButton, pola DuplicateConfirmationDialog
 * di BackupDialogs.kt). Tidak ada tampilan baru yang diperkenalkan.
 */
@Composable
fun UpdateAvailableDialog(
    update: AvailableUpdate,
    /** hideToday=true bila centang "Jangan munculkan hari ini" aktif. */
    onDismiss: (hideToday: Boolean) -> Unit,
    onDownload: () -> Unit
) {
    val glass = LocalLiquidGlassColors.current
    var hideToday by remember(update.version) { mutableStateOf(false) }

    Dialog(onDismissRequest = { onDismiss(hideToday) }) {
        LiquidGlassCard(isDialog = true, accentGlow = glass.accentCyan) {
            Text(
                text = tr("Pembaruan Tersedia", "Update Available"),
                style = MaterialTheme.typography.titleLarge,
                color = glass.textPrimary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = tr(
                    "Versi ${update.version.displayName()} sudah rilis. Versi kamu saat ini ${BuildConfig.VERSION_NAME}.",
                    "Version ${update.version.displayName()} is out. You are currently on version ${BuildConfig.VERSION_NAME}."
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = glass.textSecondary
            )
            if (update.releaseNotes.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                // Area catatan: tinggi dibatasi tetap (maks 220dp) dan
                // isinya di-scroll vertikal di dalam batas itu, sehingga
                // catatan lengkap selalu dapat dibaca sampai akhir.
                // Judul dan tombol Nanti/Unduh berada di luar area ini
                // dan tetap diam. Catatan tidak dipotong menjadi cuplikan
                // (lihat MAX_NOTES_CHARS di UpdateChecker).
                val notesScrollState = rememberScrollState()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp)
                        .verticalScroll(notesScrollState)
                ) {
                    Text(
                        text = UpdateChecker.stripMarkdown(update.releaseNotes),
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textSecondary
                    )
                }
                if (notesScrollState.canScrollForward) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = tr("Geser catatan ke atas untuk membaca selengkapnya", "Scroll the notes up to read them in full"),
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.textSecondary
                    )
                }
            }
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
                    style = MaterialTheme.typography.bodyMedium,
                    color = glass.textSecondary
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LiquidGlassButton(
                    text = tr("Nanti", "Later"),
                    onClick = { onDismiss(hideToday) },
                    modifier = Modifier.weight(1f),
                    isPrimary = false
                )
                LiquidGlassButton(
                    text = tr("Unduh", "Download"),
                    onClick = onDownload,
                    modifier = Modifier.weight(1f),
                    isPrimary = true
                )
            }
        }
    }
}

/**
 * Host sekali pasang: taruh di dalam TelegramAutoBackupTheme di MainActivity,
 * sejajar TelegramAutoBackupApp. Menunggu UI tampil dulu (selaras pola
 * beta.16 "UI terlebih dahulu"), lalu cek sekali. Bila tidak ada update
 * stabil yang lebih baru, tidak ada apa pun yang muncul.
 */
@Composable
fun UpdateCheckHost() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var available by remember { mutableStateOf<AvailableUpdate?>(null) }

    LaunchedEffect(Unit) {
        // Jangan bersaing dengan frame pertama / startup engine.
        delay(2_500)
        available = runCatching {
            UpdateChecker.checkForUpdate(context, BuildConfig.VERSION_NAME)
        }.getOrNull()
    }

    val update = available ?: return
    UpdateAvailableDialog(
        update = update,
        onDismiss = { hideToday ->
            available = null
            scope.launch {
                runCatching { UpdateChecker.dismiss(context, hideToday) }
            }
        },
        onDownload = {
            available = null
            scope.launch { runCatching { UpdateChecker.snoozeAfterDownload(context) } }
            runCatching {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse(update.downloadUrl))
                )
            }
        }
    )
}
