package io.maru.movies.desktop.engine

import io.maru.manime.readResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

object MoviesDesktopStore {
    fun appDataDir(): File {
        val base = System.getenv("APPDATA")?.takeIf { it.isNotBlank() }
            ?: System.getProperty("user.home")
        return File(base, "NanamiMovies").also { it.mkdirs() }
    }

    fun defaultDownloadsDir(): File {
        val home = System.getProperty("user.home") ?: "."
        return File(File(home, "Videos"), "Nanami Movies/Downloads").also { it.mkdirs() }
    }

    fun clipsDir(): File {
        val home = System.getProperty("user.home") ?: "."
        return File(File(home, "Videos"), "Nanami Movies/Clips").also { it.mkdirs() }
    }
}

data class MoviesDesktopReleaseCheck(
    val available: Boolean,
    val tag: String,
    val version: String,
    val downloadUrl: String?,
    val expectedSha256: String?,
    val notes: String?,
    val versionCode: Long = 0L,
    val exeSize: Long = 0L
)

object MoviesDesktopUpdater {
    private const val REPO = "JmDemisana/maru-multiplatform-projects"
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    internal fun compareSemver(a: String, b: String): Int {
        fun parse(v: String): List<Long> {
            val clean = v.trim().removePrefix("v").removePrefix("V").substringBefore('+')
            val core = clean.substringBefore('-')
            val pre = clean.substringAfter('-', "")
            val nums = core.split('.').map { it.toLongOrNull() ?: 0L }
            // Unified numeric releases ("25" < "25-rotator.01" < "26") vs legacy dotted semver ("1.0.2-rotator.1" < "1.0.2").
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

    internal fun isNewerRelease(
        remoteVersion: String,
        remoteVersionCode: Long,
        currentVersion: String,
        currentVersionCode: Long,
        targetRotatorChannel: Boolean = false
    ): Boolean {
        val currentIsRotator = currentVersion.contains("-rotator.", ignoreCase = true)
        if (remoteVersionCode > 0L && currentVersionCode > 0L) {
            if (remoteVersionCode != currentVersionCode) {
                return remoteVersionCode > currentVersionCode
            }
            return if (targetRotatorChannel) {
                !currentIsRotator || compareSemver(remoteVersion, currentVersion) > 0
            } else {
                // Stable channel: same-code rotator users can switch right back to Stable!
                currentIsRotator
            }
        }
        if (!targetRotatorChannel && currentIsRotator && remoteVersion.isNotBlank() &&
            !remoteVersion.contains("-rotator.", ignoreCase = true)
        ) {
            return true
        }
        return remoteVersion.isNotBlank() && compareSemver(remoteVersion, currentVersion) > 0
    }

    suspend fun checkForUpdate(
        currentVersion: String,
        rotatorChannel: Boolean,
        currentVersionCode: Long = 0L
    ): MoviesDesktopReleaseCheck = withContext(Dispatchers.IO) {
        val tag = if (rotatorChannel) "nanami-movies-desktop-rotator" else "nanami-movies-desktop-latest"
        val exeAsset = if (rotatorChannel) "NanamiMovies-rotator-x64-setup.exe" else "NanamiMovies-latest-x64-setup.exe"
        val updateJsonUrl = "https://github.com/$REPO/releases/download/$tag/update.json"
        val exeUrl = "https://github.com/$REPO/releases/download/$tag/$exeAsset"

        val metaReq = Request.Builder()
            .url(updateJsonUrl)
            .header("Accept", "application/json")
            .header("User-Agent", "NanamiMoviesDesktop/$currentVersion")
            .build()
        val metaRaw = client.newCall(metaReq).readResponse { resp ->
            if (!resp.isSuccessful) error("Release check returned HTTP ${resp.code}")
            resp.body?.string().orEmpty()
        }
        val meta = JSONObject(metaRaw)
        val remoteVersion = meta.optString("version", "").trim()
        val remoteCode = meta.optLong("versionCode", 0L)
        val exeSize = meta.optLong("exeSize", 0L)
        val expectedSha = meta.optString("sha256", "").trim().lowercase()
            .takeIf { it.length == 64 && it.all { c -> c in '0'..'9' || c in 'a'..'f' } }

        val newer = isNewerRelease(
            remoteVersion = remoteVersion,
            remoteVersionCode = remoteCode,
            currentVersion = currentVersion,
            currentVersionCode = currentVersionCode,
            targetRotatorChannel = rotatorChannel
        )
        MoviesDesktopReleaseCheck(
            available = newer && expectedSha != null,
            tag = tag,
            version = remoteVersion.ifBlank { tag },
            downloadUrl = exeUrl,
            expectedSha256 = expectedSha,
            notes = meta.optString("displayLabel", "").takeIf { it.isNotBlank() },
            versionCode = remoteCode,
            exeSize = exeSize
        )
    }

    suspend fun downloadAndRunInstaller(
        downloadUrl: String,
        expectedSha256: String?,
        onProgress: (Int, String) -> Unit
    ): Boolean = withContext(Dispatchers.IO) {
        val verifiedSha = expectedSha256?.trim()?.lowercase()
            ?.takeIf { it.length == 64 && it.all { c -> c in '0'..'9' || c in 'a'..'f' } }
            ?: error("Missing SHA-256 verification checksum for installer.")
        val tempDir = File(System.getProperty("java.io.tmpdir"), "NanamiMoviesUpdate").also { it.mkdirs() }
        val installer = File(tempDir, "NanamiMovies-update-setup.exe")
        onProgress(5, "Downloading installer...")
        val req = Request.Builder().url(downloadUrl).header("User-Agent", "NanamiMoviesDesktop").build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("Download failed (HTTP ${resp.code})")
            val body = resp.body ?: error("Empty installer body")
            val total = body.contentLength()
            val digest = MessageDigest.getInstance("SHA-256")
            var downloaded = 0L
            body.byteStream().use { input ->
                installer.outputStream().use { output ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        output.write(buf, 0, read)
                        digest.update(buf, 0, read)
                        downloaded += read
                        if (total > 0L) {
                            val pct = ((downloaded * 90L) / total).toInt().coerceIn(5, 95)
                            onProgress(pct, "Downloading update ($pct%)...")
                        }
                    }
                }
            }
            val actualSha = digest.digest().joinToString("") { "%02x".format(it) }
            if (!actualSha.equals(verifiedSha, ignoreCase = true)) {
                installer.delete()
                error("Installer SHA-256 verification failed.")
            }
        }
        onProgress(100, "Launching installer...")
        ProcessBuilder(installer.absolutePath, "/S").start()
        true
    }
}
