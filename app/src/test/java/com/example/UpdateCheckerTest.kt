package com.example

import com.example.update.AppVersion
import com.example.update.UpdateChecker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Perbandingan versi untuk popup pembaruan. Aturan Far yang dijaga:
 * popup hanya untuk rilis stabil yang lebih baru; beta tidak pernah
 * memicu popup; tidak ada yang lebih baru = tidak ada popup.
 */
// Robolectric agar org.json asli tersedia di unit test JVM
// (pola yang sama dengan ExampleRobolectricTest).
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UpdateCheckerTest {

    private fun v(raw: String) = AppVersion.parse(raw)!!

    @Test
    fun `parse tag rilis membuang awalan v dan sufiks build`() {
        assertEquals("1.4.0", v("v1.4.0-build.155-26-1").displayName())
        assertEquals("1.4.1-beta.1", v("v1.4.1-beta.1-build.156-27-1").displayName())
        assertEquals("1.4.1-beta.1", v("1.4.1-beta.1").displayName())
        assertTrue(v("v1.4.0-build.155-26-1").isStable)
        assertFalse(v("1.4.1-beta.1").isStable)
    }

    @Test
    fun `format tidak dikenal menghasilkan null`() {
        assertNull(AppVersion.parse(null))
        assertNull(AppVersion.parse(""))
        assertNull(AppVersion.parse("rilis-terbaru"))
        assertNull(AppVersion.parse("1.4"))
        assertNull(AppVersion.parse("v1.4.x"))
    }

    @Test
    fun `stabil lebih baru dari beta dengan inti sama`() {
        // Pengguna 1.4.1-beta.1 harus ditawari stabil 1.4.1.
        assertTrue(v("1.4.1") > v("1.4.1-beta.1"))
    }

    @Test
    fun `stabil lama tidak ditawarkan ke pengguna beta lebih baru`() {
        // Pengguna 1.4.1-beta.1 TIDAK boleh ditawari stabil 1.4.0.
        assertTrue(v("1.4.0") < v("1.4.1-beta.1"))
    }

    @Test
    fun `perbandingan inti numerik bukan leksikografik`() {
        assertTrue(v("1.10.0") > v("1.9.9"))
        assertTrue(v("2.0.0") > v("1.99.99"))
        assertEquals(0, v("1.4.0").compareTo(v("v1.4.0-build.155-26-1")))
    }

    @Test
    fun `antar beta dibandingkan numerik per segmen`() {
        assertTrue(v("1.4.1-beta.10") > v("1.4.1-beta.2"))
        assertTrue(v("1.4.1-beta.2") > v("1.4.1-beta.1"))
        assertTrue(v("1.4.1-beta.1") > v("1.4.1-alpha.9"))
        assertTrue(v("1.4.1-beta") < v("1.4.1-beta.1"))
    }

    @Test
    fun `parseRelease menolak prerelease dan draft`() {
        val prerelease = """
            {"tag_name":"v1.4.1-beta.1-build.156-27-1","prerelease":true,
             "html_url":"https://github.com/gfarrr/telegram-beckup/releases/tag/x",
             "body":"beta","assets":[]}
        """.trimIndent()
        assertNull(UpdateChecker.parseRelease(prerelease))

        val draft = """
            {"tag_name":"v1.5.0-build.160-30-1","draft":true,
             "html_url":"https://example.invalid","body":"","assets":[]}
        """.trimIndent()
        assertNull(UpdateChecker.parseRelease(draft))
    }

    @Test
    fun `parseRelease memilih aset apk bukan sha256`() {
        val json = """
            {"tag_name":"v1.4.1-build.157-28-1","prerelease":false,
             "html_url":"https://github.com/gfarrr/telegram-beckup/releases/tag/v1.4.1-build.157-28-1",
             "body":"Perbaikan antrean notifikasi.",
             "assets":[
               {"name":"app-release.apk.sha256","browser_download_url":"https://example.invalid/sha"},
               {"name":"app-release.apk","browser_download_url":"https://example.invalid/apk"}
             ]}
        """.trimIndent()
        val update = UpdateChecker.parseRelease(json)!!
        assertEquals("1.4.1", update.version.displayName())
        assertEquals("https://example.invalid/apk", update.downloadUrl)
    }

    @Test
    fun `parseRelease tanpa aset apk jatuh ke halaman rilis`() {
        val json = """
            {"tag_name":"v1.4.1-build.157-28-1","prerelease":false,
             "html_url":"https://github.com/gfarrr/telegram-beckup/releases/tag/v1.4.1-build.157-28-1",
             "body":"","assets":[]}
        """.trimIndent()
        val update = UpdateChecker.parseRelease(json)!!
        assertEquals(update.releasePageUrl, update.downloadUrl)
    }

    @Test
    fun `catatan rilis panjang tampil lengkap bukan cuplikan`() {
        val longBody = "baris\\n".repeat(300)
        val json = """
            {"tag_name":"v1.4.1-build.157-28-1","prerelease":false,
             "html_url":"https://example.invalid","body":"$longBody","assets":[]}
        """.trimIndent()
        val update = UpdateChecker.parseRelease(json)!!
        // 300 baris (~1.800 karakter) harus utuh agar dapat di-scroll
        // sampai akhir di popup, bukan dipotong jadi cuplikan 700 karakter.
        assertTrue(update.releaseNotes.length > 700)
        assertTrue(update.releaseNotes.endsWith("baris"))
        assertFalse(update.releaseNotes.endsWith("…"))
    }

    @Test
    fun `jangan munculkan hari ini berakhir tengah malam lokal besok`() {
        val cal = java.util.Calendar.getInstance()
        cal.set(2026, java.util.Calendar.DECEMBER, 20, 15, 30, 0)
        cal.set(java.util.Calendar.MILLISECOND, 0)
        val hideUntil = UpdateChecker.nextLocalMidnightMs(cal.timeInMillis)
        val expected = java.util.Calendar.getInstance()
        expected.set(2026, java.util.Calendar.DECEMBER, 21, 0, 0, 0)
        expected.set(java.util.Calendar.MILLISECOND, 0)
        assertEquals(expected.timeInMillis, hideUntil)
    }

    @Test
    fun `catatan rilis dibersihkan dari markdown mentah`() {
        val body = "### v1.4.1 (Build 158)\n\n- **Antrean Notifikasi:** terkuras `sendiri`.\n" +
            "- Lihat [rilis](https://example.invalid) untuk detail."
        val json = org.json.JSONObject()
            .put("tag_name", "v1.4.1-build.158-29-1")
            .put("prerelease", false)
            .put("html_url", "https://example.invalid")
            .put("body", body)
            .put("assets", org.json.JSONArray())
            .toString()
        val update = UpdateChecker.parseRelease(json)!!
        assertTrue(!update.releaseNotes.contains("###"))
        assertTrue(!update.releaseNotes.contains("**"))
        assertTrue(!update.releaseNotes.contains("`"))
        assertTrue(update.releaseNotes.contains("Antrean Notifikasi: terkuras sendiri."))
        assertTrue(update.releaseNotes.contains("Lihat rilis untuk detail."))
    }
}
