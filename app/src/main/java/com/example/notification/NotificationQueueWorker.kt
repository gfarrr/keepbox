package com.example.notification

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

/**
 * Beta.14: menguras antrean notifikasi terpilih ke Bot Notifikasi.
 * Tanpa foreground service; constraint jaringan + backoff dari enqueue.
 *
 * v1.4.1-beta.1: deferral (429/backoff/belum jatuh tempo) dan kelanjutan
 * batch dijadwalkan eksplisit oleh [NotificationForwarder.drain] dengan
 * delay persis, jadi worker cukup sukses. Hanya drain yang sedang
 * berjalan di pemicu lain (BUSY) dan kegagalan tak terduga yang meminta
 * retry WorkManager. Terhalang konfigurasi ditutup worker berkala 15 menit.
 */
class NotificationQueueWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val outcome = runCatching {
            NotificationForwarder.drain(applicationContext)
        }.getOrElse { return Result.retry() }
        return if (outcome == NotificationForwarder.DrainOutcome.BUSY) {
            Result.retry()
        } else {
            Result.success()
        }
    }
}
