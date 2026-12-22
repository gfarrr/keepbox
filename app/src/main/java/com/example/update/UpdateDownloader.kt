package com.example.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/** Keadaan unduhan APK pembaruan di dalam aplikasi. */
sealed interface UpdateDownloadState {
    data object Idle : UpdateDownloadState
    data class Downloading(val fraction: Float, val downloadedBytes: Long, val totalBytes: Long) :
        UpdateDownloadState
    data class Ready(val file: File) : UpdateDownloadState
    /** [reason] kode stabil untuk dipetakan UI ke pesan dwibahasa. */
    data class Failed(val reason: String) : UpdateDownloadState
}

/**
 * Pengunduh APK pembaruan (resep BitChord, disesuaikan Keepbox).
 * Scope milik sendiri: menutup popup tidak membatalkan unduhan.
 * Tidak menyentuh jalur backup/Telegram sama sekali.
 */
object UpdateDownloader {

    private const val MAX_RETRIES = 5
    private val TRANSIENT_CODES = setOf(408, 425, 429)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _downloadState =
        MutableStateFlow<UpdateDownloadState>(UpdateDownloadState.Idle)
    val downloadState: StateFlow<UpdateDownloadState> = _downloadState.asStateFlow()

    /** Update stabil yang sedang ditawarkan sesi ini (untuk ikon Beranda). */
    private val _availableUpdate = MutableStateFlow<AvailableUpdate?>(null)
    val availableUpdate: StateFlow<AvailableUpdate?> = _availableUpdate.asStateFlow()

    private val _dialogVisible = MutableStateFlow(false)
    val dialogVisible: StateFlow<Boolean> = _dialogVisible.asStateFlow()

    @Volatile private var downloadJob: Job? = null
    @Volatile private var activeCall: Call? = null
    @Volatile private var cancelRequested = false

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    fun offerUpdate(update: AvailableUpdate?) {
        _availableUpdate.value = update
        if (update != null) _dialogVisible.value = true
    }

    fun showDialog() {
        if (_availableUpdate.value != null) _dialogVisible.value = true
    }

    fun hideDialog() {
        _dialogVisible.value = false
    }

    /** Hapus APK sisa sesi lalu; .part dipertahankan untuk resume. */
    fun clearCache(context: Context) {
        if (_downloadState.value is UpdateDownloadState.Downloading ||
            _downloadState.value is UpdateDownloadState.Ready
        ) return
        runCatching {
            updatesDir(context).listFiles()?.forEach { file ->
                if (file.name.endsWith(".apk")) file.delete()
            }
        }
    }

    fun resetFailed() {
        if (_downloadState.value is UpdateDownloadState.Failed) {
            _downloadState.value = UpdateDownloadState.Idle
        }
    }

    fun startDownload(context: Context, update: AvailableUpdate) {
        val apkUrl = update.apkUrl ?: return
        if (downloadJob?.isActive == true) return
        val appContext = context.applicationContext
        cancelRequested = false
        val previous = downloadJob
        downloadJob = scope.launch {
            previous?.join()
            if (cancelRequested) return@launch
            downloadWithRetries(appContext, update, apkUrl)
        }
    }

    fun cancelDownload() {
        cancelRequested = true
        runCatching { activeCall?.cancel() }
        downloadJob?.cancel()
        _downloadState.value = UpdateDownloadState.Idle
    }

    private fun updatesDir(context: Context): File =
        File(context.cacheDir, "updates").apply { mkdirs() }

    private suspend fun downloadWithRetries(
        context: Context,
        update: AvailableUpdate,
        apkUrl: String
    ) {
        val dir = updatesDir(context)
        val target = File(dir, "keepbox-${update.version.displayName()}.apk")
        val part = File(dir, target.name + ".part")
        // Bersihkan file versi lain; hanya .part versi ini dipertahankan.
        runCatching {
            dir.listFiles()?.forEach { file ->
                if (file != part && file != target) file.delete()
            }
        }
        if (target.exists() && verifyFile(target, update)) {
            _downloadState.value = UpdateDownloadState.Ready(target)
            return
        }
        target.delete()

        var lastReason = "network"
        for (attempt in 1..MAX_RETRIES) {
            if (cancelRequested) return
            try {
                downloadOnce(update, apkUrl, part)
                if (cancelRequested) return
                if (!verifyFile(part, update)) {
                    part.delete()
                    _downloadState.value = UpdateDownloadState.Failed("verify")
                    return
                }
                if (!part.renameTo(target)) {
                    part.copyTo(target, overwrite = true)
                    part.delete()
                }
                _downloadState.value = UpdateDownloadState.Ready(target)
                return
            } catch (e: CancellationException) {
                throw e
            } catch (e: TransientHttpException) {
                lastReason = "http_${e.code}"
            } catch (e: IOException) {
                if (cancelRequested) return
                lastReason = "network"
            } catch (e: Exception) {
                lastReason = "unknown"
            }
            if (attempt < MAX_RETRIES) delay(1000L shl (attempt - 1))
        }
        if (!cancelRequested) {
            _downloadState.value = UpdateDownloadState.Failed(lastReason)
        }
    }

    private class TransientHttpException(val code: Int) : IOException("HTTP $code")

    private fun downloadOnce(update: AvailableUpdate, apkUrl: String, part: File) {
        var have = if (part.exists()) part.length() else 0L
        val expectedTotal = update.apkSize.takeIf { it > 0 }
        if (expectedTotal != null && have > expectedTotal) {
            part.delete()
            have = 0L
        }
        val requestBuilder = Request.Builder()
            .url(apkUrl)
            .header("Accept-Encoding", "identity")
            .header("User-Agent", "Keepbox-Update")
        if (have > 0) requestBuilder.header("Range", "bytes=$have-")

        val call = httpClient.newCall(requestBuilder.build())
        activeCall = call
        try {
            call.execute().use { response ->
                when {
                    response.code == 416 -> {
                        // Sudah lengkap bila ukuran cocok; selain itu file asing.
                        if (expectedTotal != null && have == expectedTotal) return
                        part.delete()
                        throw IOException("Range not satisfiable")
                    }
                    response.code in TRANSIENT_CODES || response.code >= 500 ->
                        throw TransientHttpException(response.code)
                    !response.isSuccessful ->
                        throw TransientHttpException(response.code)
                }
                val body = response.body ?: throw IOException("Empty body")
                val append: Boolean
                val total: Long
                if (response.code == 206 && have > 0) {
                    val range = response.header("Content-Range").orEmpty()
                    val start = range.substringAfter("bytes ", "")
                        .substringBefore("-").toLongOrNull()
                    if (start != have) {
                        part.delete()
                        throw IOException("Content-Range mismatch")
                    }
                    append = true
                    total = range.substringAfter("/", "").toLongOrNull()
                        ?: expectedTotal ?: (have + body.contentLength())
                } else {
                    // Server mengabaikan Range (200): mulai dari nol.
                    append = false
                    have = 0L
                    total = expectedTotal ?: body.contentLength()
                }
                var written = have
                reportProgress(written, total)
                body.byteStream().use { input ->
                    FileOutputStream(part, append).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            if (cancelRequested) throw IOException("Cancelled")
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            written += read
                            reportProgress(written, total)
                        }
                    }
                }
                if (total > 0 && written < total) {
                    throw IOException("Incomplete download $written/$total")
                }
            }
        } finally {
            if (activeCall === call) activeCall = null
        }
    }

    private fun reportProgress(written: Long, total: Long) {
        val fraction = if (total > 0) (written.toFloat() / total).coerceIn(0f, 1f) else 0f
        _downloadState.value = UpdateDownloadState.Downloading(fraction, written, total)
    }

    private fun verifyFile(file: File, update: AvailableUpdate): Boolean {
        if (!file.exists() || file.length() == 0L) return false
        if (update.apkSize > 0 && file.length() != update.apkSize) return false
        val expectedSha = update.apkSha256?.lowercase()?.takeIf { it.length == 64 }
            ?: return true
        return runCatching { sha256Hex(file) == expectedSha }.getOrDefault(false)
    }

    private fun sha256Hex(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    /**
     * Luncurkan installer sistem. Mengembalikan kode hasil untuk UI:
     * "installing", "unknown_sources" (saklar izin dibuka), "wrong_package",
     * atau "failed". Tidak pernah throw.
     */
    fun installApk(context: Context, file: File): String {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                !context.packageManager.canRequestPackageInstalls()
            ) {
                val settingsIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                val opened = runCatching { context.startActivity(settingsIntent) }.isSuccess
                if (opened) return "unknown_sources"
                // Layar setting tidak ada: lanjut coba installer apa adanya.
            }
            @Suppress("DEPRECATION")
            val archiveInfo = context.packageManager.getPackageArchiveInfo(file.absolutePath, 0)
            if (archiveInfo == null || archiveInfo.packageName != context.packageName) {
                file.delete()
                _downloadState.value = UpdateDownloadState.Failed("wrong_package")
                return "wrong_package"
            }
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_INSTALL_PACKAGE).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                putExtra(Intent.EXTRA_NOT_UNKNOWN_SOURCE, true)
                putExtra(Intent.EXTRA_RETURN_RESULT, true)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            "installing"
        } catch (e: Exception) {
            _downloadState.value = UpdateDownloadState.Failed("install")
            "failed"
        }
    }
}
