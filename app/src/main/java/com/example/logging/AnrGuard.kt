package com.example.logging

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * Pengawas macet utas utama yang dibatasi agar tidak mencegah deep sleep.
 *
 * Beta.15 menjalankan detak dan thread pemeriksa setiap detik selamanya.
 * Selain membangunkan proses terus-menerus, elapsedRealtime tetap berjalan
 * saat perangkat tidur sehingga bangun dari deep sleep dapat terlihat
 * sebagai macet palsu. Beta.16 hanya memantau jendela startup dan selama
 * Activity foreground; saat aplikasi ke background setelah startup selesai,
 * detak berhenti dan thread pemeriksa menunggu tanpa polling.
 */
object AnrGuard {
    const val HEARTBEAT_MS = 1_000L
    const val STALL_THRESHOLD_MS = 3_000L
    const val STARTUP_MONITOR_MS = 60_000L

    private val started = AtomicBoolean(false)
    private val foreground = AtomicBoolean(false)
    private val monitoring = AtomicBoolean(false)
    private val beatScheduled = AtomicBoolean(false)
    private val lastBeatElapsedMs = AtomicLong(0L)
    private val stallReportedForBeat = AtomicLong(0L)
    private val startupDeadlineElapsedMs = AtomicLong(0L)
    private val processStartElapsedMs = SystemClock.elapsedRealtime()
    private val watcherLock = Object()

    @Volatile
    private var appContext: Context? = null

    private val mainHandler = Handler(Looper.getMainLooper())
    private val beat = object : Runnable {
        override fun run() {
            beatScheduled.set(false)
            if (!shouldMonitorNow()) {
                monitoring.set(false)
                synchronized(watcherLock) { watcherLock.notifyAll() }
                return
            }
            lastBeatElapsedMs.set(SystemClock.elapsedRealtime())
            scheduleBeat()
        }
    }

    /** Murni untuk test: apakah detak terakhir sudah melewati ambang macet. */
    fun isStall(lastBeatMs: Long, nowMs: Long, thresholdMs: Long = STALL_THRESHOLD_MS): Boolean =
        lastBeatMs > 0L && nowMs - lastBeatMs >= thresholdMs

    /** Murni untuk test: pantau hanya foreground atau jendela startup. */
    fun shouldMonitor(
        isForeground: Boolean,
        nowElapsedMs: Long,
        startupDeadlineElapsedMs: Long
    ): Boolean = isForeground || nowElapsedMs < startupDeadlineElapsedMs

    private fun shouldMonitorNow(): Boolean = shouldMonitor(
        isForeground = foreground.get(),
        nowElapsedMs = SystemClock.elapsedRealtime(),
        startupDeadlineElapsedMs = startupDeadlineElapsedMs.get()
    )

    /** Penanda tahap startup (APP_ONCREATE, FIRST_FRAME, dst) ke log. */
    fun markStartup(context: Context, stage: String) {
        val elapsed = SystemClock.elapsedRealtime() - processStartElapsedMs
        BackgroundEventLog.appendAsync(
            context, "STARTUP_TIMING", "AnrGuard", stage,
            "elapsedSinceProcessStartMs=$elapsed"
        )
    }

    fun start(context: Context) {
        appContext = context.applicationContext
        startupDeadlineElapsedMs.set(SystemClock.elapsedRealtime() + STARTUP_MONITOR_MS)
        markStartup(context, "APP_ONCREATE")
        if (!started.compareAndSet(false, true)) {
            enableMonitoring()
            return
        }
        enableMonitoring()
        Thread({
            while (true) {
                synchronized(watcherLock) {
                    while (!monitoring.get()) {
                        try {
                            watcherLock.wait()
                        } catch (e: InterruptedException) {
                            return@Thread
                        }
                    }
                }
                try {
                    Thread.sleep(HEARTBEAT_MS)
                } catch (e: InterruptedException) {
                    return@Thread
                }
                if (!shouldMonitorNow()) {
                    monitoring.set(false)
                    continue
                }
                val beatAt = lastBeatElapsedMs.get()
                val now = SystemClock.elapsedRealtime()
                if (isStall(beatAt, now) &&
                    stallReportedForBeat.compareAndSet(beatAt, now)
                ) {
                    appContext?.let { ctx ->
                        BackgroundEventLog.appendAsync(
                            ctx, "MAIN_THREAD_STALL", "AnrGuard", "DETECTED",
                            "stallMs=${now - beatAt} thresholdMs=$STALL_THRESHOLD_MS"
                        )
                    }
                }
            }
        }, "anr-guard").apply { isDaemon = true }.start()
    }

    /**
     * Dipanggil Activity pada onResume/onStop. Foreground mengaktifkan
     * pengawas; background mematikannya setelah jendela startup lewat agar
     * proses siaga dapat tidur dalam tanpa detak satu detik.
     */
    fun setForeground(context: Context, isForeground: Boolean) {
        appContext = context.applicationContext
        foreground.set(isForeground)
        if (isForeground) {
            if (!started.get()) {
                start(context)
            } else {
                enableMonitoring()
            }
        } else if (!shouldMonitorNow()) {
            monitoring.set(false)
            mainHandler.removeCallbacks(beat)
            beatScheduled.set(false)
            synchronized(watcherLock) { watcherLock.notifyAll() }
        }
    }

    private fun enableMonitoring() {
        if (!shouldMonitorNow()) return
        monitoring.set(true)
        lastBeatElapsedMs.set(SystemClock.elapsedRealtime())
        scheduleBeat()
        synchronized(watcherLock) { watcherLock.notifyAll() }
    }

    private fun scheduleBeat() {
        if (beatScheduled.compareAndSet(false, true)) {
            mainHandler.postDelayed(beat, HEARTBEAT_MS)
        }
    }
}
