package com.example.notification

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

/**
 * Beta.14: menguras antrean notifikasi terpilih ke Bot Notifikasi.
 * Tanpa foreground service; constraint jaringan + backoff dari enqueue.
 */
class NotificationQueueWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val retryLater = runCatching {
            NotificationForwarder.drain(applicationContext)
        }.getOrDefault(false)
        return if (retryLater) Result.retry() else Result.success()
    }
}
