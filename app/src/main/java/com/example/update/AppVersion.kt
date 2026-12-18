package com.example.update

/**
 * Versi aplikasi dengan perbandingan semver yang benar, termasuk prerelease.
 *
 * Menerima dua format yang benar-benar dipakai proyek ini:
 * - versionName: "1.4.0", "1.4.1-beta.1"
 * - tag rilis GitHub: "v1.4.0-build.155-26-1", "v1.4.1-beta.1-build.156-27-1"
 *   (sufiks "-build.<versionCode>-<run>-<attempt>" dari workflow dibuang dulu)
 *
 * Aturan urutan (semver 2.0.0):
 * - Inti major.minor.patch dibandingkan numerik.
 * - Rilis stabil LEBIH BARU dari prerelease dengan inti yang sama:
 *   1.4.1 > 1.4.1-beta.1  -> pengguna beta ditawari stabilnya.
 * - 1.4.0 < 1.4.1-beta.1  -> pengguna beta TIDAK ditawari stabil lama.
 * - Antar-prerelease: identifier dibandingkan per segmen, numerik secara
 *   numerik (beta.10 > beta.2), dan daftar yang lebih pendek lebih lama
 *   bila semua segmen awal sama (beta < beta.1).
 */
data class AppVersion(
    val major: Int,
    val minor: Int,
    val patch: Int,
    /** Null = stabil. Non-null = label prerelease, mis. ["beta", "1"]. */
    val prerelease: List<String>? = null
) : Comparable<AppVersion> {

    val isStable: Boolean get() = prerelease == null

    /** "1.4.1" atau "1.4.1-beta.1" — tanpa awalan v dan tanpa sufiks build. */
    fun displayName(): String {
        val core = "$major.$minor.$patch"
        return if (prerelease == null) core else core + "-" + prerelease.joinToString(".")
    }

    override fun compareTo(other: AppVersion): Int {
        if (major != other.major) return major.compareTo(other.major)
        if (minor != other.minor) return minor.compareTo(other.minor)
        if (patch != other.patch) return patch.compareTo(other.patch)
        // Inti sama: stabil mengalahkan prerelease.
        val a = prerelease
        val b = other.prerelease
        if (a == null && b == null) return 0
        if (a == null) return 1
        if (b == null) return -1
        val shared = minOf(a.size, b.size)
        for (i in 0 until shared) {
            val cmp = comparePrereleaseIdentifier(a[i], b[i])
            if (cmp != 0) return cmp
        }
        return a.size.compareTo(b.size)
    }

    companion object {
        // Sufiks tag workflow: -build.<versionCode>-<runNumber>-<runAttempt>
        private val BUILD_SUFFIX = Regex("""-build\.\d+-\d+-\d+$""")
        private val VERSION_PATTERN =
            Regex("""^v?(\d+)\.(\d+)\.(\d+)(?:-([0-9A-Za-z]+(?:\.[0-9A-Za-z]+)*))?$""")

        /** Null bila format tidak dikenali — pemanggil harus diam (tanpa popup). */
        fun parse(raw: String?): AppVersion? {
            if (raw.isNullOrBlank()) return null
            val cleaned = raw.trim().replace(BUILD_SUFFIX, "")
            val match = VERSION_PATTERN.matchEntire(cleaned) ?: return null
            val (major, minor, patch, pre) = match.destructured
            return AppVersion(
                major = major.toInt(),
                minor = minor.toInt(),
                patch = patch.toInt(),
                prerelease = pre.takeIf { it.isNotEmpty() }?.split(".")
            )
        }

        private fun comparePrereleaseIdentifier(a: String, b: String): Int {
            val aNum = a.toLongOrNull()
            val bNum = b.toLongOrNull()
            return when {
                aNum != null && bNum != null -> aNum.compareTo(bNum)
                aNum != null -> -1 // numerik selalu lebih lama dari alfanumerik (semver)
                bNum != null -> 1
                else -> a.compareTo(b)
            }
        }
    }
}
