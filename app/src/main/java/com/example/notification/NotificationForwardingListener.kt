package com.example.notification

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationManagerCompat
import com.example.ServiceLocator
import com.example.logging.BackgroundEventLog
import com.example.worker.BackupSyncWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Beta.14: adaptasi BridgeNotificationListener dari Far Message Bridge
 * (terbukti aman/lancar di Android 11-16 pada perangkat Far).
 *
 * Dua peran, dipisah tegas:
 * 1. Pemicu bangun backup: saat notifikasi masuk dan fitur aktif, scan +
 *    antrean backup di-enqueue SEBELUM isi notifikasi dibaca.
 * 2. Penerusan: isi (extras) HANYA dibaca bila paket ada di daftar
 *    aplikasi yang dipilih pengguna.
 */
class NotificationForwardingListener : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onListenerConnected() {
        super.onListenerConnected()
        val appContext = applicationContext
        serviceScope.launch {
            runCatching {
                val snap = ServiceLocator.getInstance(appContext).preferences.getSnapshot()
                BackgroundEventLog.append(
                    appContext, "NOTIFICATION_LISTENER", "NotificationForwardingListener",
                    "CONNECTED", "enabled=${snap.notificationForwardingEnabled}"
                )
                if (snap.notificationForwardingEnabled && !snap.notificationEmergencyStopped) {
                    BackupSyncWorker.enqueueTriggerScanAndQueue(appContext, "NOTIFICATION_LISTENER")
                    NotificationForwarder.enqueueDrain(appContext)
                }
            }
        }
    }

    override fun onListenerDisconnected() {
        val appContext = applicationContext
        serviceScope.launch {
            runCatching {
                BackgroundEventLog.append(
                    appContext, "NOTIFICATION_LISTENER", "NotificationForwardingListener",
                    "DISCONNECTED", ""
                )
                requestRebindIfEnabled(appContext)
            }
        }
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val packageName = sbn.packageName ?: return
        if (packageName == applicationContext.packageName || packageName == "android") {
            // Beta.15: alasan dilewati dicatat agar tes pemicu terbukti.
            BackgroundEventLog.appendAsync(
                applicationContext, "NOTIFICATION_LISTENER",
                "NotificationForwardingListener", "SKIPPED",
                "reason=own_or_android_package pkg=$packageName"
            )
            return
        }
        // Beta.15: notifikasi screenshot berasal dari com.android.systemui.
        // Paket itu kini ikut MEMICU scan backup, tetapi isinya tidak
        // pernah dibaca/diteruskan (tidak masuk daftar aplikasi terpilih
        // lewat jalur ini).

        val appContext = applicationContext
        val postTime = if (sbn.postTime > 0L) sbn.postTime else System.currentTimeMillis()
        serviceScope.launch {
            runCatching {
                val snap = ServiceLocator.getInstance(appContext).preferences.getSnapshot()
                if (!snap.notificationForwardingEnabled || snap.notificationEmergencyStopped) {
                    BackgroundEventLog.appendAsync(
                        appContext, "NOTIFICATION_LISTENER",
                        "NotificationForwardingListener", "SKIPPED",
                        "reason=forwarding_disabled_or_emergency_stop pkg=$packageName"
                    )
                    return@runCatching
                }
                // 1) Pemicu bangun backup, sebelum extras disentuh.
                BackupSyncWorker.enqueueTriggerScanAndQueue(appContext, "NOTIFICATION_LISTENER")
                // 2) Isi hanya untuk aplikasi terpilih. SystemUI
                // (screenshot) berhenti di pemicu, isi tidak dibaca.
                if (packageName == "com.android.systemui") {
                    BackgroundEventLog.appendAsync(
                        appContext, "NOTIFICATION_LISTENER",
                        "NotificationForwardingListener", "TRIGGER_ONLY",
                        "reason=systemui_screenshot_content_not_read"
                    )
                    return@runCatching
                }
                if (packageName !in snap.notificationSelectedPackages) {
                    BackgroundEventLog.appendAsync(
                        appContext, "NOTIFICATION_LISTENER",
                        "NotificationForwardingListener", "SKIPPED",
                        "reason=package_not_selected pkg=$packageName"
                    )
                    return@runCatching
                }

                val notification = sbn.notification ?: return@runCatching
                if ((notification.flags and Notification.FLAG_ONGOING_EVENT) != 0) return@runCatching
                if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return@runCatching
                val extras = notification.extras ?: return@runCatching
                val maxProgress = extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0)
                val indeterminate = extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false)
                if (maxProgress > 0 || indeterminate) return@runCatching

                val title = extras.getCharSequence(Notification.EXTRA_TITLE)
                    ?.toString()?.trim().orEmpty()
                val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
                    ?.toString()?.trim().orEmpty()
                val text = extras.getCharSequence(Notification.EXTRA_TEXT)
                    ?.toString()?.trim().orEmpty()
                val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)
                    ?.toString()?.trim().orEmpty()
                val body = when {
                    bigText.isNotEmpty() -> bigText
                    text.isNotEmpty() -> text
                    else -> subText
                }
                if (body.isEmpty() && title.isEmpty()) return@runCatching

                NotificationForwarder.handle(
                    context = appContext,
                    packageName = packageName,
                    appLabel = resolveAppLabel(appContext.packageManager, packageName),
                    title = title,
                    body = body,
                    timestampMillis = postTime
                )
            }
        }
    }

    private fun resolveAppLabel(pm: PackageManager, pkg: String): String {
        return try {
            val appInfo = pm.getApplicationInfo(pkg, 0)
            pm.getApplicationLabel(appInfo).toString().ifBlank { pkg }
        } catch (e: Exception) {
            pkg
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        fun isAccessGranted(context: Context): Boolean = runCatching {
            NotificationManagerCompat.getEnabledListenerPackages(context)
                .contains(context.packageName)
        }.getOrDefault(false)

        /**
         * Ikat ulang listener yang lepas (pola RecoveryCoordinator Bridge).
         * Dipanggil dari jalur recovery/watchdog yang sudah ada; hanya bila
         * fitur aktif dan akses pernah diberikan pengguna.
         */
        fun requestRebindIfEnabled(context: Context) {
            runCatching {
                val appCtx = context.applicationContext
                val snap = ServiceLocator.getInstance(appCtx).preferences.getCachedSnapshot()
                if (!snap.notificationForwardingEnabled || snap.notificationEmergencyStopped) return
                if (!isAccessGranted(appCtx)) return
                requestRebind(
                    ComponentName(appCtx, NotificationForwardingListener::class.java)
                )
            }
        }
    }
}
