package com.example.update

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.BuildConfig
import com.example.R
import com.example.ui.tr
import com.example.worker.NotificationLanguageSync
import java.util.concurrent.TimeUnit

/**
 * Notifikasi update latar belakang (permintaan Far 2026-12-22).
 *
 * Tanpa server: WorkManager membangunkan worker ini tiap ~12 jam, worker
 * menanyakan rilis stabil terakhir ke GitHub lewat [UpdateChecker] yang
 * sama dengan popup (stabil saja, beta tidak pernah), dan bila ada versi
 * resmi lebih baru yang belum pernah dinotifikasi, satu notifikasi biasa
 * ditampilkan. Ketuk notifikasi membuka app dan popup update tampil.
 *
 * Worker ini terpisah total dari mesin backup/latar belakang: tidak
 * menyentuh trigger, antrean, atau service backup sama sekali. Semua
 * kegagalan (offline, rate limit, izin notifikasi belum diberikan,
 * saklar Pengaturan mati) berakhir diam dengan Result.success agar
 * tidak ada retry berisik; jadwal 12 jam berikutnya mencoba lagi.
 * Di HP agresif (Vivo) jalannya bisa telat beberapa jam — notifikasi
 * tetap sampai, hanya tidak tepat waktu.
 */
class UpdateNotificationWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val context = applicationContext
        // Izin notifikasi belum diberikan: diam, jangan minta izin dari
        // latar belakang, dan jangan tandai versi sebagai ternotifikasi
        // agar pengumuman tidak hilang bila izin diberikan kemudian.
        if (!canPostNotifications(context)) return Result.success()

        val update = runCatching {
            UpdateChecker.backgroundNotificationCandidate(
                context,
                BuildConfig.VERSION_NAME
            )
        }.getOrNull() ?: return Result.success()

        // Bahasa notifikasi mengikuti bahasa aplikasi, bukan bawaan "id"
        // di proses dingin (pola yang sama dengan notifikasi backup).
        runCatching { NotificationLanguageSync.sync(context) }

        val posted = runCatching { postNotification(context, update) }
            .getOrDefault(false)
        if (posted) {
            runCatching { UpdateChecker.markNotified(context, update.version) }
        }
        return Result.success()
    }

    private fun canPostNotifications(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        val manager = context.getSystemService(NotificationManager::class.java)
        return manager?.areNotificationsEnabled() == true
    }

    private fun postNotification(context: Context, update: AvailableUpdate): Boolean {
        val manager = context.getSystemService(NotificationManager::class.java)
            ?: return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                tr("Pembaruan Keepbox", "Keepbox Updates"),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = tr(
                    "Memberi tahu bila ada versi resmi Keepbox yang lebih baru.",
                    "Lets you know when a newer official Keepbox version is available."
                )
            }
            manager.createNotificationChannel(channel)
        }

        val launchIntent = context.packageManager
            .getLaunchIntentForPackage(context.packageName)
            ?.apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(EXTRA_OPEN_UPDATE, true)
            } ?: return false
        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val version = update.version.displayName()
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_standby_box)
            .setContentTitle(tr("Pembaruan tersedia", "Update available"))
            .setContentText(
                tr(
                    "Keepbox v$version sudah rilis. Ketuk untuk memperbarui.",
                    "Keepbox v$version is out. Tap to update."
                )
            )
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()
        manager.notify(NOTIFICATION_ID, notification)
        return true
    }

    companion object {
        /** Extra intent: buka popup update (ketukan notifikasi). */
        const val EXTRA_OPEN_UPDATE = "com.example.extra.OPEN_UPDATE_POPUP"

        private const val UNIQUE_WORK_NAME = "keepbox_update_notification_check"
        private const val CHANNEL_ID = "keepbox_update_available"
        private const val NOTIFICATION_ID = 7301
        private const val INTERVAL_HOURS = 12L
        private const val FLEX_HOURS = 1L

        /**
         * Jadwalkan cek berkala. Policy KEEP: dipanggil tiap app dibuka
         * pun jadwal yang sudah ada tidak digeser/diduplikasi. WorkManager
         * sendiri yang bertahan melewati restart HP, jadi tidak perlu
         * receiver boot khusus. Jalan pertama setelah interval pertama
         * (~12 jam), bukan seketika, agar tidak dobel dengan popup yang
         * baru saja dilihat pengguna saat membuka app.
         */
        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<UpdateNotificationWorker>(
                INTERVAL_HOURS,
                TimeUnit.HOURS,
                FLEX_HOURS,
                TimeUnit.HOURS
            )
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.MINUTES)
                .addTag(UNIQUE_WORK_NAME)
                .build()
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniquePeriodicWork(
                    UNIQUE_WORK_NAME,
                    ExistingPeriodicWorkPolicy.KEEP,
                    request
                )
        }
    }
}
