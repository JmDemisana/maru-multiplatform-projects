package io.maru.lastnotif

object MaruAudioEndpoints {
    const val REPO_SLUG = "JmDemisana/maru-multiplatform-projects"
    const val SITE_ORIGIN = "https://maruchan.pages.dev"
    const val VERCEL_API_ORIGIN = "https://maru-api-wine.vercel.app"
    const val LASTFM_AUTH_CALLBACK = "$SITE_ORIGIN/lastnotif-auth.html"
    const val NAMIREC_API_URL = "$VERCEL_API_ORIGIN/api/namitalk-chat"
    const val NAMIREC_API_FALLBACK_URL = "$SITE_ORIGIN/api/namitalk-chat"
    const val BROWSER_USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/136.0.0.0 Safari/537.36"
}

data class MaruAudioUpdate(
    val tag: String,
    val versionName: String,
    val displayLabel: String,
    val versionCode: Long,
    val sizeBytes: Long,
    val sha256: String,
    val downloadUrl: String,
    val isRotator: Boolean
)

object MaruAudioVersion {
    val validVersionPattern = Regex("[0-9.]+(?:-rotator\\.[0-9]+)?")
    val sha256Pattern = Regex("[a-f0-9]{64}")

    fun isRotatorVersion(versionName: String): Boolean =
        versionName.contains("-rotator.", ignoreCase = true)

    fun displayVersion(versionName: String): String {
        val clean = versionName.trim()
        val match = Regex("^([0-9]+)-rotator\\.([0-9]+)$", RegexOption.IGNORE_CASE).matchEntire(clean)
        if (match != null) {
            return "Rotator ${match.groupValues[1]}-${match.groupValues[2].padStart(2, '0')}"
        }
        return if (clean.all { it.isDigit() } && clean.isNotEmpty()) {
            "Release $clean"
        } else {
            clean
        }
    }

    fun compareSemver(a: String, b: String): Int {
        fun parse(v: String): List<Long> {
            val clean = v.trim().removePrefix("v").removePrefix("V").substringBefore('+')
            val core = clean.substringBefore('-')
            val pre = clean.substringAfter('-', "")
            val nums = core.split('.').map { it.toLongOrNull() ?: 0L }
            val isUnifiedNumeric = !core.contains('.')
            val stableFlag = if (isUnifiedNumeric) {
                if (pre.isEmpty()) 0L else 1L
            } else {
                if (pre.isEmpty()) 1L else 0L
            }
            val preNum = pre.split('.', '-', '_').lastOrNull()?.toLongOrNull() ?: 0L
            return listOf(
                nums.getOrElse(0) { 0L },
                nums.getOrElse(1) { 0L },
                nums.getOrElse(2) { 0L },
                stableFlag,
                preNum
            )
        }
        val pa = parse(a)
        val pb = parse(b)
        for (i in pa.indices) {
            val cmp = pa[i].compareTo(pb[i])
            if (cmp != 0) return cmp
        }
        return 0
    }

    /**
     * Option 1 same-versionCode dual-channel comparison:
     * - Release N and Rotator N-MM share versionCode = N * 1000.
     * - Stable N -> Rotator N-MM is allowed when targeting rotator.
     * - Rotator N-MM -> Stable N is allowed when targeting stable (same code rollback).
     * - Release N+1 bumps versionCode to (N+1) * 1000 so both channels upgrade cleanly.
     */
    fun isNewerRelease(
        remoteVersion: String,
        remoteVersionCode: Long,
        currentVersion: String,
        currentVersionCode: Long,
        targetRotatorChannel: Boolean = false
    ): Boolean {
        val currentIsRotator = isRotatorVersion(currentVersion)
        if (remoteVersionCode > 0L && currentVersionCode > 0L) {
            if (remoteVersionCode != currentVersionCode) {
                return remoteVersionCode > currentVersionCode
            }
            return if (targetRotatorChannel) {
                !currentIsRotator || compareSemver(remoteVersion, currentVersion) > 0
            } else {
                currentIsRotator
            }
        }
        if (!targetRotatorChannel && currentIsRotator && remoteVersion.isNotBlank() &&
            !isRotatorVersion(remoteVersion)
        ) {
            return true
        }
        return remoteVersion.isNotBlank() && compareSemver(remoteVersion, currentVersion) > 0
    }
}

object LastNotifFormat {
    fun applyFormat(
        fmt: String,
        title: String,
        artist: String,
        album: String,
        pollingMethod: String
    ): String {
        if (fmt.isBlank()) return title
        val resolvedSource = pollingMethod.ifBlank { "Media Player" }
        return fmt
            .replace("{song_name}", title, ignoreCase = true)
            .replace("{title}", title, ignoreCase = true)
            .replace("{track}", title, ignoreCase = true)
            .replace("{song}", title, ignoreCase = true)
            .replace("{artist}", artist, ignoreCase = true)
            .replace("{album}", album, ignoreCase = true)
            .replace("{source}", resolvedSource, ignoreCase = true)
            .replace("{media_player}", resolvedSource, ignoreCase = true)
            .replace("{player}", resolvedSource, ignoreCase = true)
            .replace("{polling_method}", resolvedSource, ignoreCase = true)
    }
}
