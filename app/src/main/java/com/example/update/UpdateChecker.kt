package com.example.update

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.Calendar
import java.util.concurrent.TimeUnit

/** Info rilis stabil yang lebih baru, siap ditampilkan sebagai popup. */
data class AvailableUpdate(
    val version: AppVersion,
    /** Catatan rilis lengkap dari body GitHub; area popup yang di-scroll, bukan teksnya yang dipotong. */
    val releaseNotes: String,
    /** URL unduhan APK langsung bila ada aset .apk, selain itu halaman rilis. */
    val downloadUrl: String,
    val releasePageUrl: String,
    /** URL aset APK untuk unduhan in-app; null bila rilis tanpa APK. */
    val apkUrl: String? = null,
    /** SHA-256 aset dari digest GitHub, untuk verifikasi sebelum install. */
    val apkSha256: String? = null,
    /** Ukuran aset APK dalam byte; 0 bila tidak diketahui. */
    val apkSize: Long = 0L
)

// DataStore kecil terpisah khusus status cek update, supaya integrasi tidak
// perlu mengubah AppPreferencesRepository. Nama file berbeda dari
// "gfar_backup_preferences" / "gfar_worker_internal_state" yang sudah ada,
// jadi tidak ada konflik instance.
private val Context.updateCheckDataStore by preferencesDataStore(name = "gfar_update_check_state")

/**
 * Pengecek pembaruan dari rilis GitHub.
 *
 * Jaminan perilaku (permintaan Far):
 * - Hanya rilis STABIL yang bisa memicu popup. Endpoint
 *   /repos/{owner}/{repo}/releases/latest memang hanya mengembalikan rilis
 *   stabil terakhir (prerelease dan draft tidak dihitung), dan sebagai
 *   pertahanan kedua hasil parse yang berlabel prerelease tetap ditolak.
 * - Tidak ada versi lebih baru = tidak ada popup, tanpa kecuali.
 * - Semua kegagalan (offline, rate limit, JSON aneh) = diam, tanpa popup,
 *   tanpa mengganggu backup latar belakang. Kelas ini tidak menyentuh
 *   jalur backup/worker/service sama sekali; hanya dipanggil dari UI
 *   saat aplikasi dibuka.
 * - Dicek setiap aplikasi dibuka (keputusan Far 2026-12-20): rilis
 *   resmi baru langsung ditawarkan, tidak menunggu jatah harian.
 *   Hanya kegagalan jaringan yang diberi jeda 1 jam dan rate limit
 *   mengikuti Retry-After; selama jeda itu popup dijawab dari cache.
 * - "Nanti" hanya menutup popup sesi ini; buka aplikasi lagi popup
 *   muncul lagi. Centang "Jangan munculkan hari ini" menyembunyikan
 *   popup sampai besok. Tombol "Unduh" menunda tawaran 24 jam (kalau
 *   unduhan batal, masih diingatkan).
 */
object UpdateChecker {

    private const val OWNER = "gfarrr"
    private const val REPO = "keepbox"
    private const val LATEST_RELEASE_URL =
        "https://api.github.com/repos/$OWNER/$REPO/releases/latest"

    private const val MAX_BACKOFF_MS = 24L * 60 * 60 * 1000
    private const val FAILURE_THROTTLE_MS = 60L * 60 * 1000
    private const val DOWNLOAD_SNOOZE_MS = 24L * 60 * 60 * 1000
    // Batas pengaman sangat longgar saja: catatan rilis harus tampil LENGKAP
    // dan dapat di-scroll di popup. Batas lama 700 karakter membuat popup
    // hanya menampilkan cuplikan yang muat tanpa scroll, sisanya hilang.
    private const val MAX_NOTES_CHARS = 20_000

    private object Keys {
        // Jeda hanya setelah gagal/rate limit; cek sukses tidak
        // menunda cek berikutnya (popup tiap aplikasi dibuka).
        val FAILURE_BACKOFF_UNTIL = longPreferencesKey("failure_backoff_until")
        val HIDE_UNTIL = longPreferencesKey("hide_until")
        val SNOOZED_UNTIL = longPreferencesKey("snoozed_until")
        // Cache rilis stabil terakhir yang terlihat, supaya popup tetap bisa
        // muncul dari data lokal saat jaringan gagal/kena rate limit.
        val CACHED_VERSION = stringPreferencesKey("cached_version")
        val CACHED_NOTES = stringPreferencesKey("cached_notes")
        val CACHED_DOWNLOAD_URL = stringPreferencesKey("cached_download_url")
        val CACHED_PAGE_URL = stringPreferencesKey("cached_page_url")
        val CACHED_APK_URL = stringPreferencesKey("cached_apk_url")
        val CACHED_APK_SHA256 = stringPreferencesKey("cached_apk_sha256")
        val CACHED_APK_SIZE = longPreferencesKey("cached_apk_size")
        // Notifikasi latar belakang: saklar pengguna (bawaan hidup) dan
        // versi terakhir yang sudah dinotifikasi, agar tiap versi hanya
        // diumumkan sekali.
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("update_notifications_enabled")
        val LAST_NOTIFIED_VERSION = stringPreferencesKey("last_notified_version")
    }

    // Klien sendiri yang ringan dan terpisah dari SharedTelegramHttp agar
    // jalur backup tidak tersentuh sama sekali.
    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .build()
    }

    /**
     * Kembalikan update yang layak ditawarkan, atau null bila tidak ada /
     * belum waktunya / sudah ditutup pengguna. Aman dipanggil setiap
     * aplikasi dibuka; throttle dan cache ditangani di dalam.
     *
     * [force] melewati jeda kegagalan (untuk tombol manual "Cek
     * pembaruan" di Pengaturan kelak), tetapi tetap menghormati
     * centang "jangan munculkan hari ini".
     */
    suspend fun checkForUpdate(
        context: Context,
        currentVersionName: String,
        force: Boolean = false,
        // Ketukan notifikasi update: pengguna secara eksplisit membuka
        // tawaran, jadi "jangan munculkan hari ini"/tunda-unduh dilewati.
        ignoreDismissals: Boolean = false
    ): AvailableUpdate? {
        val current = AppVersion.parse(currentVersionName) ?: return null
        val store = context.applicationContext.updateCheckDataStore
        val prefs = store.data.first()
        val now = System.currentTimeMillis()

        if (!force && now < (prefs[Keys.FAILURE_BACKOFF_UNTIL] ?: 0L)) {
            // Baru saja gagal/kena rate limit: jawab dari cache lokal.
            return cachedUpdate(prefs, current, now, ignoreDismissals)
        }

        val fetched = fetchLatestStableRelease(currentVersionName)
        store.edit { p ->
            p[Keys.FAILURE_BACKOFF_UNTIL] = now + fetched.nextCheckDelayMs
            fetched.update?.let { update ->
                p[Keys.CACHED_VERSION] = update.version.displayName()
                p[Keys.CACHED_NOTES] = update.releaseNotes
                p[Keys.CACHED_DOWNLOAD_URL] = update.downloadUrl
                p[Keys.CACHED_PAGE_URL] = update.releasePageUrl
                update.apkUrl?.let { p[Keys.CACHED_APK_URL] = it }
                    ?: p.remove(Keys.CACHED_APK_URL)
                update.apkSha256?.let { p[Keys.CACHED_APK_SHA256] = it }
                    ?: p.remove(Keys.CACHED_APK_SHA256)
                p[Keys.CACHED_APK_SIZE] = update.apkSize
            }
        }
        val latest = fetched.update ?: return cachedUpdate(store.data.first(), current, now, ignoreDismissals)
        return latest.takeIf { isOfferable(it.version, current, prefs, now, ignoreDismissals) }
    }

    /** Hasil cek manual dari tombol Pengaturan. */
    sealed interface ManualCheckResult {
        data class UpdateFound(val update: AvailableUpdate) : ManualCheckResult
        data object UpToDate : ManualCheckResult
        data object Failed : ManualCheckResult
    }

    /**
     * Cek manual: paksa jaringan, abaikan hide/snooze (ketukan eksplisit).
     * Beda dari [checkForUpdate], kegagalan dibedakan dari "sudah terbaru"
     * agar UI bisa jujur. Cache versi lebih baru tetap ditawarkan saat
     * jaringan gagal.
     */
    suspend fun manualCheck(
        context: Context,
        currentVersionName: String
    ): ManualCheckResult {
        val current = AppVersion.parse(currentVersionName)
            ?: return ManualCheckResult.Failed
        val store = context.applicationContext.updateCheckDataStore
        val prefs = store.data.first()
        val now = System.currentTimeMillis()
        val fetched = fetchLatestStableRelease(currentVersionName)
        store.edit { p ->
            p[Keys.FAILURE_BACKOFF_UNTIL] = now + fetched.nextCheckDelayMs
            fetched.update?.let { update ->
                p[Keys.CACHED_VERSION] = update.version.displayName()
                p[Keys.CACHED_NOTES] = update.releaseNotes
                p[Keys.CACHED_DOWNLOAD_URL] = update.downloadUrl
                p[Keys.CACHED_PAGE_URL] = update.releasePageUrl
                update.apkUrl?.let { p[Keys.CACHED_APK_URL] = it }
                    ?: p.remove(Keys.CACHED_APK_URL)
                update.apkSha256?.let { p[Keys.CACHED_APK_SHA256] = it }
                    ?: p.remove(Keys.CACHED_APK_SHA256)
                p[Keys.CACHED_APK_SIZE] = update.apkSize
            }
        }
        val latest = fetched.update ?: run {
            val cached = cachedUpdate(prefs, current, now, ignoreDismissals = true)
            return if (cached != null) ManualCheckResult.UpdateFound(cached)
            else ManualCheckResult.Failed
        }
        return if (isOfferable(latest.version, current, prefs, now, ignoreDismissals = true)) {
            ManualCheckResult.UpdateFound(latest)
        } else ManualCheckResult.UpToDate
    }

    /**
     * Pengguna menekan "Nanti". Tanpa centang: tidak ada yang disimpan,
     * popup muncul lagi saat aplikasi dibuka berikutnya. Dengan centang
     * "Jangan munculkan hari ini": sembunyi sampai tengah malam lokal,
     * besok muncul lagi.
     */
    suspend fun dismiss(context: Context, hideToday: Boolean) {
        if (!hideToday) return
        context.applicationContext.updateCheckDataStore.edit { p ->
            p[Keys.HIDE_UNTIL] = nextLocalMidnightMs(System.currentTimeMillis())
        }
    }

    /** Tengah malam lokal berikutnya setelah [nowMs]. */
    internal fun nextLocalMidnightMs(nowMs: Long): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = nowMs
        cal.add(Calendar.DAY_OF_YEAR, 1)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    /** Saklar notifikasi update latar belakang (Pengaturan), bawaan hidup. */
    fun notificationsEnabledFlow(context: Context): Flow<Boolean> =
        context.applicationContext.updateCheckDataStore.data
            .map { it[Keys.NOTIFICATIONS_ENABLED] ?: true }

    suspend fun setNotificationsEnabled(context: Context, enabled: Boolean) {
        context.applicationContext.updateCheckDataStore.edit { p ->
            p[Keys.NOTIFICATIONS_ENABLED] = enabled
        }
    }

    /**
     * Kandidat notifikasi latar belakang: stabil lebih baru yang belum
     * pernah dinotifikasi. Menghormati saklar Pengaturan, centang
     * "Jangan munculkan hari ini", dan tunda setelah unduh — semuanya
     * lewat [checkForUpdate] yang sama dengan popup. Null = diam.
     * Pemanggil wajib [markNotified] setelah notifikasi benar-benar
     * tampil, agar kegagalan izin tidak menelan pengumuman versi ini.
     */
    suspend fun backgroundNotificationCandidate(
        context: Context,
        currentVersionName: String
    ): AvailableUpdate? {
        val prefs = context.applicationContext.updateCheckDataStore.data.first()
        if (prefs[Keys.NOTIFICATIONS_ENABLED] == false) return null
        val update = checkForUpdate(context, currentVersionName) ?: return null
        if (prefs[Keys.LAST_NOTIFIED_VERSION] == update.version.displayName()) return null
        return update
    }

    /** Catat versi ini sudah dinotifikasi; jangan umumkan lagi. */
    suspend fun markNotified(context: Context, version: AppVersion) {
        context.applicationContext.updateCheckDataStore.edit { p ->
            p[Keys.LAST_NOTIFIED_VERSION] = version.displayName()
        }
    }

    /** Pengguna menekan "Unduh": tunda tawaran, jangan hapus permanen. */
    suspend fun snoozeAfterDownload(context: Context) {
        context.applicationContext.updateCheckDataStore.edit { p ->
            p[Keys.SNOOZED_UNTIL] = System.currentTimeMillis() + DOWNLOAD_SNOOZE_MS
        }
    }

    private fun isOfferable(
        latest: AppVersion,
        current: AppVersion,
        prefs: androidx.datastore.preferences.core.Preferences,
        now: Long,
        ignoreDismissals: Boolean = false
    ): Boolean {
        if (!latest.isStable) return false // beta/prerelease tidak pernah popup
        if (latest <= current) return false // tidak lebih baru = tidak ada popup
        if (!ignoreDismissals) {
            if (now < (prefs[Keys.HIDE_UNTIL] ?: 0L)) return false
            if (now < (prefs[Keys.SNOOZED_UNTIL] ?: 0L)) return false
        }
        return true
    }

    private fun cachedUpdate(
        prefs: androidx.datastore.preferences.core.Preferences,
        current: AppVersion,
        now: Long,
        ignoreDismissals: Boolean = false
    ): AvailableUpdate? {
        val version = AppVersion.parse(prefs[Keys.CACHED_VERSION]) ?: return null
        if (!isOfferable(version, current, prefs, now, ignoreDismissals)) return null
        val pageUrl = prefs[Keys.CACHED_PAGE_URL] ?: return null
        return AvailableUpdate(
            version = version,
            releaseNotes = prefs[Keys.CACHED_NOTES].orEmpty(),
            downloadUrl = prefs[Keys.CACHED_DOWNLOAD_URL] ?: pageUrl,
            releasePageUrl = pageUrl,
            apkUrl = prefs[Keys.CACHED_APK_URL],
            apkSha256 = prefs[Keys.CACHED_APK_SHA256],
            apkSize = prefs[Keys.CACHED_APK_SIZE] ?: 0L
        )
    }

    private class FetchResult(
        val update: AvailableUpdate?,
        val nextCheckDelayMs: Long
    )

    private suspend fun fetchLatestStableRelease(currentVersionName: String): FetchResult =
        withContext(Dispatchers.IO) {
            try {
                val request = Request.Builder()
                    .url(LATEST_RELEASE_URL)
                    .header("Accept", "application/vnd.github+json")
                    .header("X-GitHub-Api-Version", "2022-11-28")
                    // GitHub API menolak request tanpa User-Agent.
                    .header("User-Agent", "Keepbox/$currentVersionName")
                    .build()
                httpClient.newCall(request).execute().use { response ->
                    when {
                        response.code == 403 || response.code == 429 -> {
                            val retryAfterSec =
                                response.header("Retry-After")?.toLongOrNull()
                            val delayMs = retryAfterSec?.times(1000)
                                ?.coerceIn(FAILURE_THROTTLE_MS, MAX_BACKOFF_MS)
                                ?: FAILURE_THROTTLE_MS
                            FetchResult(null, delayMs)
                        }
                        !response.isSuccessful -> FetchResult(null, FAILURE_THROTTLE_MS)
                        else -> {
                            val body = response.body?.string()
                                ?: return@use FetchResult(null, FAILURE_THROTTLE_MS)
                            FetchResult(parseRelease(body), 0L)
                        }
                    }
                }
            } catch (e: Exception) {
                // Offline / DNS / timeout: diam saja, coba lagi nanti.
                FetchResult(null, FAILURE_THROTTLE_MS)
            }
        }

    /** Parse JSON rilis; null bila tag tidak dikenali atau ternyata prerelease. */
    internal fun parseRelease(jsonBody: String): AvailableUpdate? {
        return try {
            val json = JSONObject(jsonBody)
            if (json.optBoolean("prerelease", false) || json.optBoolean("draft", false)) {
                return null
            }
            val version = AppVersion.parse(json.optString("tag_name")) ?: return null
            if (!version.isStable) return null
            val pageUrl = json.optString("html_url")
                .ifBlank { "https://github.com/$OWNER/$REPO/releases" }
            val apkAsset = findApkAsset(json)
            AvailableUpdate(
                version = version,
                releaseNotes = trimReleaseNotes(json.optString("body")),
                downloadUrl = apkAsset?.url ?: pageUrl,
                releasePageUrl = pageUrl,
                apkUrl = apkAsset?.url,
                apkSha256 = apkAsset?.sha256,
                apkSize = apkAsset?.size ?: 0L
            )
        } catch (e: Exception) {
            null
        }
    }

    private class ApkAsset(val url: String, val sha256: String?, val size: Long)

    private fun findApkAsset(json: JSONObject): ApkAsset? {
        val assets = json.optJSONArray("assets") ?: return null
        for (i in 0 until assets.length()) {
            val asset = assets.optJSONObject(i) ?: continue
            val name = asset.optString("name")
            // Nama aset berubah-ubah antar-rilis (app-release.apk,
            // keepbox-v1.8.0-build.215.apk); yang penting berakhiran .apk
            // persis (bukan .apk.sha256) dan sudah selesai diunggah.
            if (!name.endsWith(".apk", ignoreCase = true)) continue
            val state = asset.optString("state")
            if (state.isNotBlank() && state != "uploaded") continue
            val url = asset.optString("browser_download_url").ifBlank { continue }
            val sha = asset.optString("digest")
                .removePrefix("sha256:")
                .lowercase()
                .takeIf { it.length == 64 }
            return ApkAsset(url, sha, asset.optLong("size", 0L))
        }
        return null
    }

    internal fun stripMarkdown(text: String): String = text
        .lineSequence()
        .map { line ->
            line.trim()
                .replace(Regex("^#{1,6}\\s+"), "")
                .replace(Regex("^>\\s?"), "")
                .replace(Regex("\\*\\*(.+?)\\*\\*"), "$1")
                .replace(Regex("__(.+?)__"), "$1")
                .replace(Regex("(?<!\\*)\\*([^*]+)\\*(?!\\*)"), "$1")
                .replace("`", "")
                .replace(Regex("\\[(.+?)]\\([^)]*\\)"), "$1")
        }
        .joinToString("\n")
        .replace(Regex("\n{3,}"), "\n\n")
        .trim()

    private fun trimReleaseNotes(body: String?): String {
        val cleaned = stripMarkdown(body.orEmpty())
        if (cleaned.length <= MAX_NOTES_CHARS) return cleaned
        val cut = cleaned.lastIndexOf('\n', MAX_NOTES_CHARS)
            .takeIf { it > MAX_NOTES_CHARS / 2 } ?: MAX_NOTES_CHARS
        return cleaned.substring(0, cut).trimEnd() + "\n…"
    }
}
