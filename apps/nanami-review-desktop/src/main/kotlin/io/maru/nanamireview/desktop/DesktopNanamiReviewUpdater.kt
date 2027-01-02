package io.maru.nanamireview.desktop

import io.maru.nanamireview.NanamiReviewEndpoints
import io.maru.nanamireview.NanamiReviewUpdate
import io.maru.nanamireview.NanamiReviewVersion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

object DesktopNanamiReviewUpdater {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun checkStableUpdate(): NanamiReviewUpdate? = checkChannel(rotatorChannel = false)
    suspend fun checkRotatorUpdate(): NanamiReviewUpdate? = checkChannel(rotatorChannel = true)

    suspend fun checkUpdate(): NanamiReviewUpdate? {
        val isRot = NanamiReviewVersion.isRotatorVersion(NanamiReviewDesktopBuildInfo.VERSION_NAME)
        return if (isRot) {
            checkStableUpdate()?.takeIf { it.versionCode > NanamiReviewDesktopBuildInfo.VERSION_CODE }
                ?: checkRotatorUpdate()
                ?: checkStableUpdate()
        } else {
            checkStableUpdate()
        }
    }

    private suspend fun checkChannel(rotatorChannel: Boolean): NanamiReviewUpdate? = withContext(Dispatchers.IO) {
        val tag = if (rotatorChannel) NanamiReviewEndpoints.DESKTOP_ROTATOR_TAG else NanamiReviewEndpoints.DESKTOP_LATEST_TAG
        val exeAsset = if (rotatorChannel) "NanamiReview-rotator-x64-setup.exe" else "NanamiReview-latest-x64-setup.exe"
        val metaUrl = "https://github.com/${NanamiReviewEndpoints.REPO_SLUG}/releases/download/$tag/update.json"
        val exeUrl = "https://github.com/${NanamiReviewEndpoints.REPO_SLUG}/releases/download/$tag/$exeAsset"

        val req = Request.Builder()
            .url(metaUrl)
            .header("Accept", "application/json")
            .header("User-Agent", "NanamiReviewDesktop/${NanamiReviewDesktopBuildInfo.VERSION_NAME}")
            .build()

        val raw = client.newCall(req).execute().use { resp ->
            if (resp.code == 404) return@withContext null
            if (!resp.isSuccessful) error("Release check returned HTTP ${resp.code}")
            resp.body?.string().orEmpty()
        }
        val meta = JSONObject(raw)
        val remoteVersion = meta.optString("version", "").trim()
        val displayLabel = meta.optString("displayLabel", "").trim().ifEmpty { NanamiReviewVersion.displayVersion(remoteVersion) }
        val remoteCode = meta.optLong("versionCode", 0L)
        val exeSize = meta.optLong("exeSize", 0L)
        val sha256 = meta.optString("sha256", "").trim().lowercase()
        if (!NanamiReviewVersion.sha256Pattern.matches(sha256) || remoteVersion.isBlank()) return@withContext null

        val newer = NanamiReviewVersion.isNewerRelease(
            remoteVersion = remoteVersion,
            remoteVersionCode = remoteCode,
            currentVersion = NanamiReviewDesktopBuildInfo.VERSION_NAME,
            currentVersionCode = NanamiReviewDesktopBuildInfo.VERSION_CODE,
            targetRotatorChannel = rotatorChannel
        )
        if (!newer) return@withContext null

        NanamiReviewUpdate(
            tag = tag,
            versionName = remoteVersion,
            displayLabel = displayLabel,
            versionCode = remoteCode,
            sizeBytes = exeSize,
            sha256 = sha256,
            downloadUrl = exeUrl,
            isRotator = rotatorChannel
        )
    }

    suspend fun downloadAndRunInstaller(
        appDataDir: File,
        update: NanamiReviewUpdate,
        onProgress: (Float) -> Unit
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            require(NanamiReviewVersion.sha256Pattern.matches(update.sha256)) { "Missing valid SHA-256 checksum." }
            val dir = File(appDataDir, "updates").also { it.mkdirs() }
            val outExe = File(dir, "NanamiReview-${update.versionName}-setup.exe")
            val req = Request.Builder().url(update.downloadUrl).build()
            val digest = MessageDigest.getInstance("SHA-256")
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("Download failed: HTTP ${resp.code}")
                val body = resp.body ?: error("Empty body")
                val total = body.contentLength().coerceAtLeast(update.sizeBytes).coerceAtLeast(1L)
                var copied = 0L
                val buf = ByteArray(16 * 1024)
                body.byteStream().use { input ->
                    outExe.outputStream().use { out ->
                        while (true) {
                            val read = input.read(buf)
                            if (read <= 0) break
                            out.write(buf, 0, read)
                            digest.update(buf, 0, read)
                            copied += read
                            onProgress((copied.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                        }
                    }
                }
            }
            val actualHash = digest.digest().joinToString("") { "%02x".format(it) }
            if (!actualHash.equals(update.sha256, ignoreCase = true)) {
                outExe.delete()
                error("SHA-256 checksum mismatch! Installer rejected.")
            }
            ProcessBuilder(outExe.absolutePath, "/S").start()
            "Verified SHA-256 and launched silent installer."
        }
    }
}
