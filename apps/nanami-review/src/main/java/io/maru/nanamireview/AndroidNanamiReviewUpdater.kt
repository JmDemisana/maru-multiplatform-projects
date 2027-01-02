package io.maru.nanamireview

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

object AndroidNanamiReviewUpdater {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun checkStableUpdate(currentVersion: String, currentCode: Long): NanamiReviewUpdate? =
        checkChannel(rotatorChannel = false, currentVersion = currentVersion, currentCode = currentCode)

    suspend fun checkRotatorUpdate(currentVersion: String, currentCode: Long): NanamiReviewUpdate? =
        checkChannel(rotatorChannel = true, currentVersion = currentVersion, currentCode = currentCode)

    suspend fun checkUpdate(currentVersion: String, currentCode: Long): NanamiReviewUpdate? {
        val isRot = NanamiReviewVersion.isRotatorVersion(currentVersion)
        return if (isRot) {
            checkStableUpdate(currentVersion, currentCode)?.takeIf { it.versionCode > currentCode }
                ?: checkRotatorUpdate(currentVersion, currentCode)
                ?: checkStableUpdate(currentVersion, currentCode)
        } else {
            checkStableUpdate(currentVersion, currentCode)
        }
    }

    private suspend fun checkChannel(
        rotatorChannel: Boolean,
        currentVersion: String,
        currentCode: Long
    ): NanamiReviewUpdate? = withContext(Dispatchers.IO) {
        val tag = if (rotatorChannel) NanamiReviewEndpoints.ANDROID_ROTATOR_TAG else NanamiReviewEndpoints.ANDROID_LATEST_TAG
        val apkAsset = if (rotatorChannel) "nanami-review-rotator.apk" else "nanami-review-latest.apk"
        val metaUrl = "https://github.com/${NanamiReviewEndpoints.REPO_SLUG}/releases/download/$tag/update.json"
        val apkUrl = "https://github.com/${NanamiReviewEndpoints.REPO_SLUG}/releases/download/$tag/$apkAsset"

        val req = Request.Builder()
            .url(metaUrl)
            .header("Accept", "application/json")
            .header("User-Agent", "NanamiReviewAndroid/$currentVersion")
            .build()

        val raw = client.newCall(req).execute().use { resp ->
            if (resp.code == 404) return@withContext null
            if (!resp.isSuccessful) error("Release check returned HTTP ${resp.code}")
            resp.body?.string().orEmpty()
        }
        val meta = JSONObject(raw)
        val remoteVersion = meta.optString("versionName", meta.optString("version", "")).trim()
        val displayLabel = meta.optString("displayLabel", "").trim().ifEmpty { NanamiReviewVersion.displayVersion(remoteVersion) }
        val remoteCode = meta.optLong("versionCode", 0L)
        val apkSize = meta.optLong("apkSize", 0L)
        val sha256 = meta.optString("sha256", "").trim().lowercase()
        if (!NanamiReviewVersion.sha256Pattern.matches(sha256) || remoteVersion.isBlank()) return@withContext null

        val newer = NanamiReviewVersion.isNewerRelease(
            remoteVersion = remoteVersion,
            remoteVersionCode = remoteCode,
            currentVersion = currentVersion,
            currentVersionCode = currentCode,
            targetRotatorChannel = rotatorChannel
        )
        if (!newer) return@withContext null

        NanamiReviewUpdate(
            tag = tag,
            versionName = remoteVersion,
            displayLabel = displayLabel,
            versionCode = remoteCode,
            sizeBytes = apkSize,
            sha256 = sha256,
            downloadUrl = apkUrl,
            isRotator = rotatorChannel
        )
    }

    suspend fun downloadAndInstall(
        context: Context,
        update: NanamiReviewUpdate,
        onProgress: (Float) -> Unit
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            require(NanamiReviewVersion.sha256Pattern.matches(update.sha256)) { "Missing SHA-256 digest." }
            val dir = File(context.cacheDir, "nanami-review-updates").also { it.mkdirs() }
            val outFile = File(dir, "nanami-review-${update.versionName}.apk")
            val req = Request.Builder().url(update.downloadUrl).build()
            val digest = MessageDigest.getInstance("SHA-256")
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("Download failed: HTTP ${resp.code}")
                val body = resp.body ?: error("Empty response body")
                val total = body.contentLength().coerceAtLeast(update.sizeBytes).coerceAtLeast(1L)
                var copied = 0L
                val buf = ByteArray(16 * 1024)
                body.byteStream().use { input ->
                    outFile.outputStream().use { out ->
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
                outFile.delete()
                error("SHA-256 mismatch! Download rejected.")
            }

            val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", outFile)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            "Verified SHA-256 and opened Android package installer."
        }
    }
}
