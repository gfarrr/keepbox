package com.example.update

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** Info rilis stabil yang lebih baru, siap ditampilkan sebagai popup. */
data class AvailableUpdate(
    val version: AppVersion,
    /** Catatan rilis lengkap dari body GitHub; area popup yang di-scroll, bukan teksnya yang dipotong. */
    val releaseNotes: String,
    /** URL unduhan APK langsung bila ada aset .apk, selain itu halaman rilis. */
    val downloadUrl: String,
    val releasePageUrl: String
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
 * - Jaringan dibatasi: cek sukses berikutnya paling cepat 24 jam lagi,
 *   percobaan gagal 1 jam lagi, kena rate limit mengikuti Retry-After.
 *   Batas API GitHub tanpa token adalah 60 request/jam per IP, jadi
 *   pola ini jauh di bawah batas.
 * - Versi yang ditutup lewat "Nanti" diingat dan tidak ditawarkan lagi;
 *   versi yang lebih baru dari itu tetap ditawarkan. Tombol "Unduh"
 *   hanya menunda tawaran 24 jam (kalau unduhan batal, masih diingatkan).
 */
object UpdateChecker {

    private const val OWNER = "gfarrr"
    private const val REPO = "telegram-beckup"
    private const val LATEST_RELEASE_URL =
        "https://api.github.com/repos/$OWNER/$REPO/releases/latest"

    private const val SUCCESS_THROTTLE_MS = 24L * 60 * 60 * 1000
    private const val FAILURE_THROTTLE_MS = 60L * 60 * 1000
    private const val DOWNLOAD_SNOOZE_MS = 24L * 60 * 60 * 1000
    // Batas pengaman sangat longgar saja: catatan rilis harus tampil LENGKAP
    // dan dapat di-scroll di popup. Batas lama 700 karakter membuat popup
    // hanya menampilkan cuplikan yang muat tanpa scroll, sisanya hilang.
    private const val MAX_NOTES_CHARS = 20_000

    private object Keys {
        val NEXT_CHECK_AT = longPreferencesKey("next_check_at")
        val DISMISSED_VERSION = stringPreferencesKey("dismissed_version")
        val SNOOZED_UNTIL = longPreferencesKey("snoozed_until")
        // Cache rilis stabil terakhir yang terlihat, supaya popup tetap bisa
        // muncul dari data lokal tanpa request baru di dalam masa throttle.
        val CACHED_VERSION = stringPreferencesKey("cached_version")
        val CACHED_NOTES = stringPreferencesKey("cached_notes")
        val CACHED_DOWNLOAD_URL = stringPreferencesKey("cached_download_url")
        val CACHED_PAGE_URL = stringPreferencesKey("cached_page_url")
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
     * [force] melewati throttle (untuk tombol manual "Cek pembaruan" di
     * Pengaturan kelak), tetapi tetap menghormati versi yang ditutup
     * kecuali pemanggil memang ingin menampilkannya lagi.
     */
    suspend fun checkForUpdate(
        context: Context,
        currentVersionName: String,
        force: Boolean = false
    ): AvailableUpdate? {
        val current = AppVersion.parse(currentVersionName) ?: return null
        val store = context.applicationContext.updateCheckDataStore
        val prefs = store.data.first()
        val now = System.currentTimeMillis()

        if (!force && now < (prefs[Keys.NEXT_CHECK_AT] ?: 0L)) {
            // Masih masa throttle: jawab dari cache lokal saja.
            return cachedUpdate(prefs, current, now)
        }

        val fetched = fetchLatestStableRelease(currentVersionName)
        store.edit { p ->
            p[Keys.NEXT_CHECK_AT] = now + fetched.nextCheckDelayMs
            fetched.update?.let { update ->
                p[Keys.CACHED_VERSION] = update.version.displayName()
                p[Keys.CACHED_NOTES] = update.releaseNotes
                p[Keys.CACHED_DOWNLOAD_URL] = update.downloadUrl
                p[Keys.CACHED_PAGE_URL] = update.releasePageUrl
            }
        }
        val latest = fetched.update ?: return cachedUpdate(store.data.first(), current, now)
        return latest.takeIf { isOfferable(it.version, current, prefs, now) }
    }

    /** Pengguna menekan "Nanti": jangan tawarkan versi ini lagi. */
    suspend fun dismiss(context: Context, version: AppVersion) {
        context.applicationContext.updateCheckDataStore.edit { p ->
            p[Keys.DISMISSED_VERSION] = version.displayName()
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
        now: Long
    ): Boolean {
        if (!latest.isStable) return false // beta/prerelease tidak pernah popup
        if (latest <= current) return false // tidak lebih baru = tidak ada popup
        if (prefs[Keys.DISMISSED_VERSION] == latest.displayName()) return false
        if (now < (prefs[Keys.SNOOZED_UNTIL] ?: 0L)) return false
        return true
    }

    private fun cachedUpdate(
        prefs: androidx.datastore.preferences.core.Preferences,
        current: AppVersion,
        now: Long
    ): AvailableUpdate? {
        val version = AppVersion.parse(prefs[Keys.CACHED_VERSION]) ?: return null
        if (!isOfferable(version, current, prefs, now)) return null
        val pageUrl = prefs[Keys.CACHED_PAGE_URL] ?: return null
        return AvailableUpdate(
            version = version,
            releaseNotes = prefs[Keys.CACHED_NOTES].orEmpty(),
            downloadUrl = prefs[Keys.CACHED_DOWNLOAD_URL] ?: pageUrl,
            releasePageUrl = pageUrl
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
                    .header("User-Agent", "TelegramAutoBackup/$currentVersionName")
                    .build()
                httpClient.newCall(request).execute().use { response ->
                    when {
                        response.code == 403 || response.code == 429 -> {
                            val retryAfterSec =
                                response.header("Retry-After")?.toLongOrNull()
                            val delayMs = retryAfterSec?.times(1000)
                                ?.coerceIn(FAILURE_THROTTLE_MS, SUCCESS_THROTTLE_MS)
                                ?: FAILURE_THROTTLE_MS
                            FetchResult(null, delayMs)
                        }
                        !response.isSuccessful -> FetchResult(null, FAILURE_THROTTLE_MS)
                        else -> {
                            val body = response.body?.string()
                                ?: return@use FetchResult(null, FAILURE_THROTTLE_MS)
                            FetchResult(parseRelease(body), SUCCESS_THROTTLE_MS)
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
            AvailableUpdate(
                version = version,
                releaseNotes = trimReleaseNotes(json.optString("body")),
                downloadUrl = findApkDownloadUrl(json) ?: pageUrl,
                releasePageUrl = pageUrl
            )
        } catch (e: Exception) {
            null
        }
    }

    private fun findApkDownloadUrl(json: JSONObject): String? {
        val assets = json.optJSONArray("assets") ?: return null
        for (i in 0 until assets.length()) {
            val asset = assets.optJSONObject(i) ?: continue
            val name = asset.optString("name")
            // Nama aset berubah-ubah antar-rilis (app-release.apk,
            // Telegram-Auto-Backup-v1.4.0-build155.apk); yang penting
            // berakhiran .apk persis, bukan .apk.sha256.
            if (name.endsWith(".apk", ignoreCase = true)) {
                return asset.optString("browser_download_url").ifBlank { null }
            }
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
