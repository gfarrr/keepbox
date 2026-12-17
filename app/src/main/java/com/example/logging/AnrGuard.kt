package com.example.logging

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * Beta.15 pengaman ANR: pengawas macet utas utama + penanda waktu startup.
 *
 * Cara kerja ringan: Handler di main looper memperbarui detak setiap
 * [HEARTBEAT_MS]; thread daemon memeriksa detak itu. Bila main thread
 * tidak berdetak lebih dari [STALL_THRESHOLD_MS] (ambang ANR Android
 * sekitar 5 detik), kejadian dicatat ke log latar belakang asinkron
 * agar penyebab ANR berikutnya terbukti dari log, bukan tebakan.
 * Pengawas ini hanya mencatat; ia tidak mengubah perilaku aplikasi.
 */
object AnrGuard {
    const val HEARTBEAT_MS = 1_000L
    const val STALL_THRESHOLD_MS = 3_000L

    private val started = AtomicBoolean(false)
    private val lastBeatElapsedMs = AtomicLong(0L)
    private val stallReportedForBeat = AtomicLong(0L)
    private val processStartElapsedMs = SystemClock.elapsedRealtime()

    /** Murni untuk test: apakah detak terakhir sudah melewati ambang macet. */
    fun isStall(lastBeatMs: Long, nowMs: Long, thresholdMs: Long = STALL_THRESHOLD_MS): Boolean =
        lastBeatMs > 0L && nowMs - lastBeatMs >= thresholdMs

    /** Penanda tahap startup (APP_ONCREATE, FIRST_FRAME, dst) ke log. */
    fun markStartup(context: Context, stage: String) {
        val elapsed = SystemClock.elapsedRealtime() - processStartElapsedMs
        BackgroundEventLog.appendAsync(
            context, "STARTUP_TIMING", "AnrGuard", stage,
            "elapsedSinceProcessStartMs=$elapsed"
        )
    }

    fun start(context: Context) {
        if (!started.compareAndSet(false, true)) return
        val appCtx = context.applicationContext
        markStartup(appCtx, "APP_ONCREATE")
        lastBeatElapsedMs.set(SystemClock.elapsedRealtime())
        val mainHandler = Handler(Looper.getMainLooper())
        val beat = object : Runnable {
            override fun run() {
                lastBeatElapsedMs.set(SystemClock.elapsedRealtime())
                mainHandler.postDelayed(this, HEARTBEAT_MS)
            }
        }
        mainHandler.post(beat)
        Thread({
            while (true) {
                try {
                    Thread.sleep(HEARTBEAT_MS)
                } catch (e: InterruptedException) {
                    return@Thread
                }
                val beatAt = lastBeatElapsedMs.get()
                val now = SystemClock.elapsedRealtime()
                if (isStall(beatAt, now) &&
                    stallReportedForBeat.compareAndSet(beatAt, now)
                ) {
                    BackgroundEventLog.appendAsync(
                        appCtx, "MAIN_THREAD_STALL", "AnrGuard", "DETECTED",
                        "stallMs=${now - beatAt} thresholdMs=$STALL_THRESHOLD_MS"
                    )
                }
            }
        }, "anr-guard").apply { isDaemon = true }.start()
    }
}
