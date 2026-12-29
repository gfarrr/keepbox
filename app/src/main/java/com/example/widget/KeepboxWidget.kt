package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.ServiceLocator
import com.example.backup.BackupAndRestoreOrchestrator
import java.io.File
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Snapshot murni yang ditampilkan widget; mudah dites tanpa Android UI. */
data class KeepboxWidgetState(
    val standby: Boolean = true,
    val completedCount: Int = 0,
    val totalBytes: Long = 0L,
    val songTitle: String? = null,
    val songArtist: String? = null,
    val coverPath: String? = null,
    val isPlaying: Boolean = false,
    val english: Boolean = false
) {
    val hasSong: Boolean get() = !songTitle.isNullOrBlank()
    val statusText: String
        get() = when {
            standby && english -> "Standby"
            standby -> "Siaga"
            english -> "Paused"
            else -> "Jeda"
        }
    val summaryText: String
        get() {
            val count = String.format(
                Locale.forLanguageTag(if (english) "en-US" else "id-ID"),
                "%,d", completedCount.coerceAtLeast(0)
            )
            val size = BackupAndRestoreOrchestrator.formatBytes(totalBytes.coerceAtLeast(0L))
            return if (english) "$count files safe • $size" else "$count file aman • $size"
        }
}

/**
 * Widget layar utama Keepbox: status siaga + jumlah/ukuran file aman dan
 * mini player (sampul, judul, play/pause, next). Sengaja TANPA tombol
 * backup — backup Keepbox berjalan otomatis. Ketuk widget membuka app.
 *
 * RemoteViews (tanpa dependensi baru) agar ringan di perangkat kelas
 * Vivo Y20. Pembaruan digerakkan perubahan state (Room, pengaturan,
 * mesin musik) dengan debounce + distinct; tidak ada polling berkala
 * (updatePeriodMillis = 0).
 */
class KeepboxWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        KeepboxWidgetUpdater.refreshAsync(context.applicationContext)
        KeepboxWidgetUpdater.startObserving(context.applicationContext)
    }

    override fun onEnabled(context: Context) {
        KeepboxWidgetUpdater.startObserving(context.applicationContext)
        KeepboxWidgetUpdater.refreshAsync(context.applicationContext)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        manager: AppWidgetManager,
        id: Int,
        newOptions: Bundle?
    ) {
        KeepboxWidgetUpdater.refreshAsync(context.applicationContext)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val appContext = context.applicationContext
        when (intent.action) {
            ACTION_TOGGLE -> KeepboxWidgetUpdater.toggleAsync(appContext)
            ACTION_NEXT -> KeepboxWidgetUpdater.nextAsync(appContext)
        }
    }

    companion object {
        const val ACTION_TOGGLE = "com.example.widget.ACTION_TOGGLE"
        const val ACTION_NEXT = "com.example.widget.ACTION_NEXT"
    }
}

object KeepboxWidgetUpdater {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val observing = AtomicBoolean(false)

    fun hasWidgets(context: Context): Boolean = runCatching {
        AppWidgetManager.getInstance(context)
            .getAppWidgetIds(ComponentName(context, KeepboxWidgetProvider::class.java))
            .isNotEmpty()
    }.getOrDefault(false)

    fun toggleAsync(context: Context) {
        scope.launch {
            runCatching { ServiceLocator.getInstance(context).musicEngine.togglePlayPause() }
            runCatching { refresh(context) }
        }
    }

    fun nextAsync(context: Context) {
        scope.launch {
            runCatching { ServiceLocator.getInstance(context).musicEngine.skipToNext() }
            runCatching { refresh(context) }
        }
    }

    fun refreshAsync(context: Context) {
        if (!hasWidgets(context)) return
        scope.launch { runCatching { refresh(context) } }
    }

    /**
     * Amati perubahan state sekali per proses, hanya bila widget terpasang.
     * Kunci distinct hanya bidang yang tampil di widget, jadi tick posisi
     * musik tidak memicu render ulang.
     */
    @OptIn(FlowPreview::class)
    fun startObserving(context: Context) {
        if (!hasWidgets(context)) return
        if (!observing.compareAndSet(false, true)) return
        scope.launch {
            runCatching {
                val locator = ServiceLocator.getInstance(context)
                combine(
                    locator.dao.observeVisibleCompletedCount(),
                    locator.dao.observeVisibleTotalBackedUpBytes(),
                    locator.preferences.settingsFlow,
                    locator.musicEngine.musicState
                ) { count, bytes, settings, music ->
                    val preview = music.previewState
                    KeepboxWidgetState(
                        standby = settings.autoBackupEnabled && settings.standby24x7Enabled,
                        completedCount = count,
                        totalBytes = bytes,
                        songTitle = preview?.audioTitle?.takeIf { it.isNotBlank() }
                            ?: music.activeItem?.displayName?.substringBeforeLast('.')
                                ?.takeIf { it.isNotBlank() },
                        songArtist = preview?.audioArtist?.takeIf { it.isNotBlank() },
                        coverPath = preview?.coverFile?.absolutePath,
                        isPlaying = music.isPlaying,
                        english = settings.appLanguage == "en"
                    )
                }
                    .distinctUntilChanged()
                    .debounce(300L)
                    .collect { state -> render(context, state) }
            }.onFailure { observing.set(false) }
        }
    }

    private suspend fun refresh(context: Context) {
        val locator = ServiceLocator.getInstance(context)
        val settings = locator.preferences.settingsFlow.first()
        val music = locator.musicEngine.musicState.value
        val preview = music.previewState
        render(
            context,
            KeepboxWidgetState(
                standby = settings.autoBackupEnabled && settings.standby24x7Enabled,
                completedCount = locator.dao.observeVisibleCompletedCount().first(),
                totalBytes = locator.dao.observeVisibleTotalBackedUpBytes().first(),
                songTitle = preview?.audioTitle?.takeIf { it.isNotBlank() }
                    ?: music.activeItem?.displayName?.substringBeforeLast('.')
                        ?.takeIf { it.isNotBlank() },
                songArtist = preview?.audioArtist?.takeIf { it.isNotBlank() },
                coverPath = preview?.coverFile?.absolutePath,
                isPlaying = music.isPlaying,
                english = settings.appLanguage == "en"
            )
        )
    }

    private fun render(context: Context, state: KeepboxWidgetState) {
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(
            ComponentName(context, KeepboxWidgetProvider::class.java)
        )
        if (ids.isEmpty()) return
        val views = buildViews(context, state)
        ids.forEach { manager.updateAppWidget(it, views) }
    }

    internal fun buildViews(context: Context, state: KeepboxWidgetState): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_keepbox)
        views.setTextViewText(R.id.widget_status, state.statusText)
        views.setTextViewText(R.id.widget_summary, state.summaryText)
        views.setImageViewResource(
            R.id.widget_status_dot,
            if (state.standby) R.drawable.widget_dot_on else R.drawable.widget_dot_off
        )

        if (state.hasSong) {
            views.setViewVisibility(R.id.widget_player_row, View.VISIBLE)
            views.setViewVisibility(R.id.widget_no_song, View.GONE)
            views.setTextViewText(R.id.widget_song_title, state.songTitle)
            views.setTextViewText(
                R.id.widget_song_artist,
                state.songArtist ?: if (state.english) "Keepbox Music" else "Musik Keepbox"
            )
            val cover = decodeCover(state.coverPath)
            if (cover != null) {
                views.setImageViewBitmap(R.id.widget_cover, cover)
            } else {
                views.setImageViewResource(R.id.widget_cover, R.drawable.ic_notification_music)
            }
            views.setImageViewResource(
                R.id.widget_play_pause,
                if (state.isPlaying) R.drawable.ic_notif_pause else R.drawable.ic_notif_play
            )
            views.setContentDescription(
                R.id.widget_play_pause,
                if (state.isPlaying) "Pause" else "Play"
            )
        } else {
            views.setViewVisibility(R.id.widget_player_row, View.GONE)
            views.setViewVisibility(R.id.widget_no_song, View.VISIBLE)
            views.setTextViewText(
                R.id.widget_no_song,
                if (state.english) "No song yet — tap to open Keepbox"
                else "Belum ada lagu — ketuk untuk buka Keepbox"
            )
        }

        val openApp = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_root, openApp)
        views.setOnClickPendingIntent(
            R.id.widget_play_pause,
            broadcastIntent(context, KeepboxWidgetProvider.ACTION_TOGGLE, 1)
        )
        views.setOnClickPendingIntent(
            R.id.widget_next,
            broadcastIntent(context, KeepboxWidgetProvider.ACTION_NEXT, 2)
        )
        return views
    }

    private fun broadcastIntent(context: Context, action: String, requestCode: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context, requestCode,
            Intent(context, KeepboxWidgetProvider::class.java).setAction(action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    /** Dekode sampul kecil saja (≤192px) agar transaksi RemoteViews ringan. */
    private fun decodeCover(path: String?): Bitmap? {
        val file = path?.let { File(it) }?.takeIf { it.isFile && it.length() > 0L } ?: return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= 192 && bounds.outHeight / (sample * 2) >= 192) {
                sample *= 2
            }
            BitmapFactory.decodeFile(
                file.absolutePath,
                BitmapFactory.Options().apply { inSampleSize = sample }
            )
        }.getOrNull()
    }
}
