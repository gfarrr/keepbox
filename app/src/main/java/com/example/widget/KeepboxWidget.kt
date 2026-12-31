package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.ServiceLocator
import com.example.backup.BackupAndRestoreOrchestrator
import com.example.data.prefs.BackupSettingsState
import com.example.media.BackgroundMusicState
import com.example.media.MusicPlaybackService
import com.example.ui.theme.widgetThemePalette
import androidx.compose.ui.graphics.toArgb
import java.io.File
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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
    val english: Boolean = false,
    /** Warna palet sampul lagu aktif; hanya dipakai bila [adaptiveColor]. */
    val coverTopArgb: Int = 0,
    val coverBottomArgb: Int = 0,
    val coverAccentArgb: Int = 0,
    val adaptiveColor: Boolean = false,
    /** Warna tema app terpilih; widget 2x2 dan 4x2 tanpa sampul lagu. */
    val themeName: String = "SENJA_CYAN",
    val themeTopArgb: Int = 0xFF04101D.toInt(),
    val themeBottomArgb: Int = 0xFF150E13.toInt(),
    val themeAccentArgb: Int = 0xFF14C8F5.toInt()
) {
    val hasSong: Boolean get() = !songTitle.isNullOrBlank()
    val statusText: String
        get() = when {
            standby && english -> "Standby"
            standby -> "Siaga"
            english -> "Paused"
            else -> "Jeda"
        }
    val countText: String
        get() {
            val count = String.format(
                Locale.forLanguageTag(if (english) "en-US" else "id-ID"),
                "%,d", completedCount.coerceAtLeast(0)
            )
            return if (english) "$count files safe" else "$count file aman"
        }
    val sizeText: String
        get() = BackupAndRestoreOrchestrator.formatBytes(totalBytes.coerceAtLeast(0L))
    val summaryText: String get() = "$countText • $sizeText"

    /** Warna latar efektif: palet sampul digelapkan agar teks putih kontras. */
    val effectiveBgTopArgb: Int get() = widgetDarkenForText(widgetCompositeOverDark(coverTopArgb))
    val effectiveBgBottomArgb: Int
        get() = widgetDarkenForText(widgetCompositeOverDark(coverBottomArgb))
    /** Aksen yang cukup terang untuk teks status di atas latar gelap. */
    val effectiveAccentArgb: Int get() = widgetReadableAccent(coverAccentArgb)
    /** Latar 2x2 dari tema app, digelapkan agar teks putih tetap terbaca. */
    val effectiveThemeTopArgb: Int
        get() = widgetDarkenForText(widgetCompositeOverDark(themeTopArgb))
    val effectiveThemeBottomArgb: Int
        get() = widgetDarkenForText(widgetCompositeOverDark(themeBottomArgb))
    val effectiveThemeAccentArgb: Int get() = widgetReadableAccent(themeAccentArgb)
    /**
     * Warna widget 4x2: sampul lagu aktif bila ada; tanpa lagu/sampul
     * mengikuti tema app terpilih (bukan warna bawaan tetap).
     */
    val musicWidgetTopArgb: Int
        get() = if (adaptiveColor) effectiveBgTopArgb else effectiveThemeTopArgb
    val musicWidgetBottomArgb: Int
        get() = if (adaptiveColor) effectiveBgBottomArgb else effectiveThemeBottomArgb
    val musicWidgetAccentArgb: Int
        get() = if (adaptiveColor) effectiveAccentArgb else effectiveThemeAccentArgb
}

/** Luminansi relatif sRGB (0..1), murni aritmetika ARGB agar bisa dites. */
internal fun widgetLuminance(argb: Int): Double {
    fun channel(value: Int): Double {
        val c = value / 255.0
        return if (c <= 0.03928) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)
    }
    return 0.2126 * channel((argb shr 16) and 0xFF) +
        0.7152 * channel((argb shr 8) and 0xFF) +
        0.0722 * channel(argb and 0xFF)
}

/** Rasio kontras teks putih di atas [argb] (WCAG). */
internal fun widgetContrastWithWhite(argb: Int): Double =
    1.05 / (widgetLuminance(argb) + 0.05)

/** Ratakan warna tembus pandang palet di atas dasar gelap widget. */
internal fun widgetCompositeOverDark(argb: Int): Int {
    val alpha = ((argb ushr 24) and 0xFF) / 255.0
    fun blend(channel: Int, base: Int): Int =
        (channel * alpha + base * (1.0 - alpha)).toInt().coerceIn(0, 255)
    val r = blend((argb shr 16) and 0xFF, 0x0C)
    val g = blend((argb shr 8) and 0xFF, 0x14)
    val b = blend(argb and 0xFF, 0x1D)
    return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
}

/**
 * Gelapkan warna latar sampai teks putih di atasnya berkontras >= 4.5:1,
 * walau sampulnya terang (kuning/putih). Hue dipertahankan, hanya diskala.
 */
internal fun widgetDarkenForText(argb: Int): Int {
    var r = (argb shr 16) and 0xFF
    var g = (argb shr 8) and 0xFF
    var b = argb and 0xFF
    var guard = 0
    while (widgetContrastWithWhite((0xFF shl 24) or (r shl 16) or (g shl 8) or b) < 4.5 &&
        guard < 24
    ) {
        r = (r * 0.85).toInt(); g = (g * 0.85).toInt(); b = (b * 0.85).toInt()
        guard++
    }
    return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
}

/** Terangkan aksen (campur ke putih) sampai terbaca di latar gelap. */
internal fun widgetReadableAccent(argb: Int): Int {
    var r = (argb shr 16) and 0xFF
    var g = (argb shr 8) and 0xFF
    var b = argb and 0xFF
    var guard = 0
    while (widgetLuminance((0xFF shl 24) or (r shl 16) or (g shl 8) or b) < 0.30 &&
        guard < 24
    ) {
        r += ((255 - r) * 0.25).toInt().coerceAtLeast(1)
        g += ((255 - g) * 0.25).toInt().coerceAtLeast(1)
        b += ((255 - b) * 0.25).toInt().coerceAtLeast(1)
        guard++
    }
    return (0xFF shl 24) or (r.coerceAtMost(255) shl 16) or
        (g.coerceAtMost(255) shl 8) or b.coerceAtMost(255)
}


/** Jeda minimum render widget untuk perubahan jumlah/ukuran file saja. */
internal const val WIDGET_COUNT_RENDER_THROTTLE_MS = 2_000L

internal enum class WidgetRenderDecision { RENDER_NOW, DEFER }

/**
 * Perubahan musik/status/tema selalu render segera. Perubahan yang hanya
 * jumlah/ukuran file (backup massal menyelesaikan file beruntun) ditahan
 * sampai [WIDGET_COUNT_RENDER_THROTTLE_MS] dari render terakhir; state
 * terbaru tetap dirender setelah jeda, jadi angka tidak pernah basi lama.
 */
internal fun widgetRenderDecision(
    previous: KeepboxWidgetState?,
    next: KeepboxWidgetState,
    lastRenderAtMs: Long,
    nowMs: Long
): WidgetRenderDecision {
    if (previous == null) return WidgetRenderDecision.RENDER_NOW
    val onlyCountChanged = next.copy(
        completedCount = previous.completedCount,
        totalBytes = previous.totalBytes
    ) == previous
    if (!onlyCountChanged) return WidgetRenderDecision.RENDER_NOW
    return if (nowMs - lastRenderAtMs >= WIDGET_COUNT_RENDER_THROTTLE_MS) {
        WidgetRenderDecision.RENDER_NOW
    } else {
        WidgetRenderDecision.DEFER
    }
}

/**
 * Ikon optimistis dari ketukan tombol: selama state mesin belum menyusul
 * (maks. 3 detik), render yang kebetulan lewat tidak boleh membalik ikon
 * ke keadaan lama. Setelah state cocok atau jendela lewat, state asli menang.
 */
internal fun widgetEffectiveIsPlaying(
    stateIsPlaying: Boolean,
    optimisticIsPlaying: Boolean?,
    optimisticAgeMs: Long
): Boolean = when {
    optimisticIsPlaying == null -> stateIsPlaying
    optimisticIsPlaying == stateIsPlaying -> stateIsPlaying
    optimisticAgeMs in 0..3_000L -> optimisticIsPlaying
    else -> stateIsPlaying
}

/**
 * Widget layar utama Keepbox: status siaga + jumlah/ukuran file aman dan
 * mini player (sampul, judul, play/pause, next). Sengaja TANPA tombol
 * backup — backup Keepbox berjalan otomatis. Ketuk widget membuka app.
 *
 * RemoteViews (tanpa dependensi baru) agar ringan di perangkat kelas
 * Vivo Y20. Pembaruan digerakkan perubahan state (Room, pengaturan,
 * mesin musik) dengan distinct; perubahan jumlah/ukuran file saja
 * di-throttle 2 detik agar backup massal tidak menggambar ulang widget
 * terus-terusan, sedangkan musik/status render segera. Tidak ada polling
 * berkala (updatePeriodMillis = 0).
 *
 * Tombol play/pause/next memakai PendingIntent foreground-service
 * langsung ke MusicPlaybackService — jalur yang sama dengan tombol
 * notifikasi musik — bukan broadcast + antrean IO, yang di Vivo bisa
 * tertahan beberapa detik sebelum perintah sampai ke mesin musik.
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
        // Jalur lama: widget yang belum ter-render ulang setelah update app
        // masih memegang PendingIntent broadcast ini. Teruskan langsung ke
        // service musik (tanpa antrean IO / refresh database) agar ketukan
        // tidak hilang dan tidak telat seperti jalur lama.
        val serviceAction = when (intent.action) {
            ACTION_TOGGLE -> MusicPlaybackService.ACTION_TOGGLE_PLAY_PAUSE
            ACTION_NEXT -> MusicPlaybackService.ACTION_NEXT_TRACK
            else -> return
        }
        val appContext = context.applicationContext
        runCatching {
            val serviceIntent = Intent(appContext, MusicPlaybackService::class.java).apply {
                action = serviceAction
                putExtra(MusicPlaybackService.EXTRA_FROM_WIDGET, true)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                appContext.startForegroundService(serviceIntent)
            } else {
                appContext.startService(serviceIntent)
            }
        }
    }

    companion object {
        const val ACTION_TOGGLE = "com.example.widget.ACTION_TOGGLE"
        const val ACTION_NEXT = "com.example.widget.ACTION_NEXT"
    }
}

/**
 * Widget kecil 2x2: status siaga + jumlah/ukuran file aman saja,
 * tanpa musik (permintaan Far). Ketuk membuka app.
 */
class KeepboxStatusWidgetProvider : AppWidgetProvider() {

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
}

object KeepboxWidgetUpdater {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val observing = AtomicBoolean(false)

    // Ikon optimistis ketukan terakhir; dibersihkan begitu state mesin cocok.
    @Volatile private var optimisticIsPlaying: Boolean? = null
    @Volatile private var optimisticAtMs: Long = 0L

    // Cache bitmap: cover per path+mtime+ukuran, gradien per warna+ukuran.
    // Render berulang (backup massal) tidak decode/menggambar ulang.
    private val bitmapCacheLock = Any()
    private var cachedCoverKey: String? = null
    private var cachedCoverBitmap: Bitmap? = null
    private val gradientCache = LinkedHashMap<String, Bitmap>()

    fun hasWidgets(context: Context): Boolean = runCatching {
        val manager = AppWidgetManager.getInstance(context)
        manager.getAppWidgetIds(ComponentName(context, KeepboxWidgetProvider::class.java))
            .isNotEmpty() ||
            manager.getAppWidgetIds(
                ComponentName(context, KeepboxStatusWidgetProvider::class.java)
            ).isNotEmpty()
    }.getOrDefault(false)

    /**
     * Balik ikon play/pause seketika saat perintah tombol diterima service,
     * sebelum mesin musik selesai memproses (buffering/restore). Partial
     * update hanya menyentuh ikon; render state berikutnya merekonsiliasi.
     */
    fun optimisticIconUpdate(context: Context, expectedIsPlaying: Boolean) {
        optimisticIsPlaying = expectedIsPlaying
        optimisticAtMs = SystemClock.elapsedRealtime()
        runCatching {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, KeepboxWidgetProvider::class.java)
            )
            if (ids.isEmpty()) return
            val views = RemoteViews(context.packageName, R.layout.widget_keepbox)
            views.setImageViewResource(
                R.id.widget_play_pause,
                if (expectedIsPlaying) R.drawable.ic_notif_pause else R.drawable.ic_notif_play
            )
            views.setContentDescription(
                R.id.widget_play_pause,
                if (expectedIsPlaying) "Pause" else "Play"
            )
            ids.forEach { manager.partiallyUpdateAppWidget(it, views) }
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
    fun startObserving(context: Context) {
        if (!hasWidgets(context)) return
        if (!observing.compareAndSet(false, true)) return
        scope.launch {
            runCatching {
                val locator = ServiceLocator.getInstance(context)
                var lastRendered: KeepboxWidgetState? = null
                var lastRenderAtMs = 0L
                var pendingState: KeepboxWidgetState? = null
                var pendingJob: Job? = null
                val renderLock = Any()

                fun renderNow(state: KeepboxWidgetState) {
                    synchronized(renderLock) {
                        pendingJob?.cancel()
                        pendingJob = null
                        pendingState = null
                        render(context, state)
                        lastRendered = state
                        lastRenderAtMs = SystemClock.elapsedRealtime()
                    }
                }

                combine(
                    locator.dao.observeVisibleCompletedCount(),
                    locator.dao.observeVisibleTotalBackedUpBytes(),
                    locator.preferences.settingsFlow,
                    locator.musicEngine.musicState
                ) { count, bytes, settings, music ->
                    stateFrom(settings, count, bytes, music)
                }
                    .distinctUntilChanged()
                    .collect { state ->
                        val nowMs = SystemClock.elapsedRealtime()
                        val (previous, lastAtMs) = synchronized(renderLock) {
                            lastRendered to lastRenderAtMs
                        }
                        when (widgetRenderDecision(previous, state, lastAtMs, nowMs)) {
                            WidgetRenderDecision.RENDER_NOW -> renderNow(state)
                            WidgetRenderDecision.DEFER -> synchronized(renderLock) {
                                // Simpan state terbaru saja; satu timer trailing
                                // merendernya saat jendela throttle berakhir.
                                pendingState = state
                                if (pendingJob?.isActive != true) {
                                    val waitMs = (lastAtMs +
                                        WIDGET_COUNT_RENDER_THROTTLE_MS - nowMs)
                                        .coerceAtLeast(50L)
                                    pendingJob = scope.launch {
                                        delay(waitMs)
                                        val trailing = synchronized(renderLock) {
                                            pendingState.also { pendingState = null }
                                        }
                                        if (trailing != null) renderNow(trailing)
                                    }
                                }
                            }
                        }
                    }
            }.onFailure { observing.set(false) }
        }
    }

    private suspend fun refresh(context: Context) {
        val locator = ServiceLocator.getInstance(context)
        val settings = locator.preferences.settingsFlow.first()
        render(
            context,
            stateFrom(
                settings,
                locator.dao.observeVisibleCompletedCount().first(),
                locator.dao.observeVisibleTotalBackedUpBytes().first(),
                locator.musicEngine.musicState.value
            )
        )
    }

    private fun stateFrom(
        settings: BackupSettingsState,
        count: Int,
        bytes: Long,
        music: BackgroundMusicState
    ): KeepboxWidgetState {
        val preview = music.previewState
        val palette = music.coverPalette
        val theme = widgetThemePalette(settings.themeColorPreset)
        val title = preview?.audioTitle?.takeIf { it.isNotBlank() }
            ?: music.activeItem?.displayName?.substringBeforeLast('.')
                ?.takeIf { it.isNotBlank() }
        return KeepboxWidgetState(
            standby = settings.autoBackupEnabled && settings.standby24x7Enabled,
            completedCount = count,
            totalBytes = bytes,
            songTitle = title,
            songArtist = preview?.audioArtist?.takeIf { it.isNotBlank() },
            coverPath = preview?.coverFile?.absolutePath,
            isPlaying = music.isPlaying,
            english = settings.appLanguage == "en",
            coverTopArgb = palette.panelTopColorArgb,
            coverBottomArgb = palette.panelBottomColorArgb,
            coverAccentArgb = palette.accentColorArgb,
            // Warna adaptif hanya bila ada lagu dan paletnya dari sampul asli.
            adaptiveColor = title != null && palette.isFromCover,
            themeName = settings.themeColorPreset,
            themeTopArgb = theme.bgTop.toArgb(),
            themeBottomArgb = theme.glassSurfaceElevated.toArgb(),
            themeAccentArgb = theme.accentCyan.toArgb()
        )
    }

    private fun render(context: Context, rawState: KeepboxWidgetState) {
        val optimistic = optimisticIsPlaying
        val effectivePlaying = widgetEffectiveIsPlaying(
            rawState.isPlaying,
            optimistic,
            SystemClock.elapsedRealtime() - optimisticAtMs
        )
        if (optimistic != null && effectivePlaying == rawState.isPlaying) {
            optimisticIsPlaying = null
        }
        val state = if (effectivePlaying == rawState.isPlaying) rawState
            else rawState.copy(isPlaying = effectivePlaying)
        val manager = AppWidgetManager.getInstance(context)
        val musicIds = manager.getAppWidgetIds(
            ComponentName(context, KeepboxWidgetProvider::class.java)
        )
        if (musicIds.isNotEmpty()) {
            val views = buildViews(context, state)
            musicIds.forEach { manager.updateAppWidget(it, views) }
        }
        val statusIds = manager.getAppWidgetIds(
            ComponentName(context, KeepboxStatusWidgetProvider::class.java)
        )
        if (statusIds.isNotEmpty()) {
            val views = buildStatusViews(context, state)
            statusIds.forEach { manager.updateAppWidget(it, views) }
        }
    }

    /** Widget 2x2: status + jumlah/ukuran file saja, tanpa musik. */
    internal fun buildStatusViews(context: Context, state: KeepboxWidgetState): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_keepbox_status)
        views.setTextViewText(R.id.widget_status, state.statusText)
        views.setTextViewText(R.id.widget_count, state.countText)
        views.setTextViewText(R.id.widget_size, state.sizeText)
        views.setImageViewResource(
            R.id.widget_status_dot,
            if (state.standby) R.drawable.widget_dot_on else R.drawable.widget_dot_off
        )
        // 2x2 mengikuti tema app (bukan sampul); scrim menjaga teks terbaca.
        views.setImageViewBitmap(
            R.id.widget_status_bg,
            gradientBackground(
                state.effectiveThemeTopArgb,
                state.effectiveThemeBottomArgb,
                state.effectiveThemeAccentArgb,
                240, 240
            )
        )
        views.setTextColor(R.id.widget_status, state.effectiveThemeAccentArgb)
        views.setOnClickPendingIntent(R.id.widget_status_root, openAppIntent(context))
        return views
    }

    private fun openAppIntent(context: Context): PendingIntent =
        PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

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

        // Latar adaptif warna sampul + scrim gelap agar teks tetap terbaca;
        // tanpa lagu/palet sampul, mengikuti tema app terpilih.
        views.setImageViewBitmap(
            R.id.widget_bg_image,
            gradientBackground(
                state.musicWidgetTopArgb,
                state.musicWidgetBottomArgb,
                state.musicWidgetAccentArgb,
                360, 180
            )
        )
        views.setTextColor(R.id.widget_status, state.musicWidgetAccentArgb)

        views.setOnClickPendingIntent(R.id.widget_root, openAppIntent(context))
        views.setOnClickPendingIntent(
            R.id.widget_play_pause,
            musicServiceIntent(context, MusicPlaybackService.ACTION_TOGGLE_PLAY_PAUSE, 1)
        )
        views.setOnClickPendingIntent(
            R.id.widget_next,
            musicServiceIntent(context, MusicPlaybackService.ACTION_NEXT_TRACK, 2)
        )
        return views
    }

    /**
     * Latar gradien palet sampul (sudah digelapkan untuk kontras teks)
     * ditambah scrim hitam gradien di atasnya, sudut membulat + tepi aksen.
     * Bitmap kecil agar transaksi RemoteViews tetap ringan.
     */
    private fun gradientBackground(
        topArgb: Int,
        bottomArgb: Int,
        accentArgb: Int,
        width: Int,
        height: Int
    ): Bitmap {
        val key = "$topArgb|$bottomArgb|$accentArgb|${width}x$height"
        synchronized(bitmapCacheLock) {
            gradientCache[key]?.let { return it }
        }
        val drawn = drawGradientBackground(topArgb, bottomArgb, accentArgb, width, height)
        synchronized(bitmapCacheLock) {
            gradientCache[key] = drawn
            // Simpan beberapa warna terakhir saja (cover + tema, dua ukuran).
            while (gradientCache.size > 4) {
                gradientCache.remove(gradientCache.keys.first())
            }
        }
        return drawn
    }

    private fun drawGradientBackground(
        topArgb: Int,
        bottomArgb: Int,
        accentArgb: Int,
        width: Int,
        height: Int
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val rect = RectF(1f, 1f, width - 1f, height - 1f)
        val radius = 34f
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                topArgb, bottomArgb,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rect, radius, radius, fill)
        // Scrim gelap: jaminan keterbacaan teks putih di sampul seterang apa pun.
        val scrim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, height.toFloat(),
                0x59000000, 0x8C000000, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rect, radius, radius, scrim)
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = (accentArgb and 0x00FFFFFF) or 0x59000000
        }
        canvas.drawRoundRect(rect, radius, radius, stroke)
        return bitmap
    }

    /**
     * Perintah tombol langsung ke MusicPlaybackService, persis jalur tombol
     * notifikasi musik. Request code dibedakan dari notifikasi (4605/4606)
     * agar PendingIntent widget tidak menimpa/menyerupai milik notifikasi.
     */
    private fun musicServiceIntent(
        context: Context,
        action: String,
        requestCode: Int
    ): PendingIntent {
        val intent = Intent(context, MusicPlaybackService::class.java).apply {
            this.action = action
            putExtra(MusicPlaybackService.EXTRA_FROM_WIDGET, true)
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            PendingIntent.getForegroundService(context, requestCode, intent, flags)
        } else {
            PendingIntent.getService(context, requestCode, intent, flags)
        }
    }

    /**
     * Dekode sampul kecil saja (≤192px) agar transaksi RemoteViews ringan,
     * di-cache per path+mtime+ukuran agar render berulang tidak decode ulang.
     */
    private fun decodeCover(path: String?): Bitmap? {
        val file = path?.let { File(it) }?.takeIf { it.isFile && it.length() > 0L } ?: return null
        val key = "${file.absolutePath}|${file.lastModified()}|${file.length()}"
        synchronized(bitmapCacheLock) {
            if (cachedCoverKey == key) return cachedCoverBitmap
        }
        val decoded = runCatching {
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
        synchronized(bitmapCacheLock) {
            cachedCoverKey = key
            cachedCoverBitmap = decoded
        }
        return decoded
    }
}
