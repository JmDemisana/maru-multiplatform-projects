package io.maru.lastnotif.desktop

import io.maru.lastnotif.MaruAudioEndpoints
import io.maru.lastnotif.MaruAudioUpdate
import io.maru.lastnotif.MaruAudioVersion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

object DesktopMaruAudioUpdater {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun checkStableUpdate(): MaruAudioUpdate? = checkChannel(rotatorChannel = false)

    suspend fun checkRotatorUpdate(): MaruAudioUpdate? = checkChannel(rotatorChannel = true)

    suspend fun checkUpdate(): MaruAudioUpdate? {
        val isRot = MaruAudioVersion.isRotatorVersion(MaruAudioDesktopBuildInfo.VERSION_NAME)
        return if (isRot) {
            checkStableUpdate()?.takeIf { it.versionCode > MaruAudioDesktopBuildInfo.VERSION_CODE }
                ?: checkRotatorUpdate()
                ?: checkStableUpdate()
        } else {
            checkStableUpdate()
        }
    }

    private suspend fun checkChannel(rotatorChannel: Boolean): MaruAudioUpdate? = withContext(Dispatchers.IO) {
        val tag = if (rotatorChannel) "maru-audio-desktop-rotator" else "maru-audio-desktop-latest"
        val exeAsset = if (rotatorChannel) "MaruAudio-rotator-x64-setup.exe" else "MaruAudio-latest-x64-setup.exe"
        val updateJsonUrl = "https://github.com/${MaruAudioEndpoints.REPO_SLUG}/releases/download/$tag/update.json"
        val exeUrl = "https://github.com/${MaruAudioEndpoints.REPO_SLUG}/releases/download/$tag/$exeAsset"

        val metaReq = Request.Builder()
            .url(updateJsonUrl)
            .header("Accept", "application/json")
            .header("User-Agent", "MaruAudioDesktop/${MaruAudioDesktopBuildInfo.VERSION_NAME}")
            .build()

        val raw = client.newCall(metaReq).execute().use { resp ->
            if (resp.code == 404) return@withContext null
            if (!resp.isSuccessful) error("Release check returned HTTP ${resp.code}")
            resp.body?.string().orEmpty()
        }
        val meta = JSONObject(raw)
        val remoteVersion = meta.optString("version", "").trim()
        val displayLabel = meta.optString("displayLabel", "").trim().ifEmpty { MaruAudioVersion.displayVersion(remoteVersion) }
        val remoteCode = meta.optLong("versionCode", 0L)
        val exeSize = meta.optLong("exeSize", 0L)
        val sha256 = meta.optString("sha256", "").trim().lowercase()
        if (!MaruAudioVersion.sha256Pattern.matches(sha256) || remoteVersion.isBlank()) return@withContext null

        val newer = MaruAudioVersion.isNewerRelease(
            remoteVersion = remoteVersion,
            remoteVersionCode = remoteCode,
            currentVersion = MaruAudioDesktopBuildInfo.VERSION_NAME,
            currentVersionCode = MaruAudioDesktopBuildInfo.VERSION_CODE,
            targetRotatorChannel = rotatorChannel
        )
        if (!newer) return@withContext null

        MaruAudioUpdate(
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
        update: MaruAudioUpdate,
        onProgress: (Float) -> Unit
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            require(MaruAudioVersion.sha256Pattern.matches(update.sha256)) {
                "Missing valid SHA-256 checksum."
            }
            val tempDir = File(System.getProperty("java.io.tmpdir"), "MaruAudioUpdate").also { it.mkdirs() }
            val installer = File(tempDir, "MaruAudio-update-setup.exe")
            val req = Request.Builder()
                .url(update.downloadUrl)
                .header("User-Agent", "MaruAudioDesktop/${MaruAudioDesktopBuildInfo.VERSION_NAME}")
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("Installer download failed (HTTP ${resp.code})")
                val body = resp.body ?: error("Installer body empty")
                val total = body.contentLength().takeIf { it > 0L } ?: update.sizeBytes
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
                                onProgress((downloaded.toFloat() / total.toFloat()).coerceIn(0f, 0.98f))
                            }
                        }
                    }
                }
                val actualSha = digest.digest().joinToString("") { "%02x".format(it) }
                if (!actualSha.equals(update.sha256, ignoreCase = true)) {
                    installer.delete()
                    error("SHA-256 checksum verification failed.")
                }
            }
            onProgress(1f)
            ProcessBuilder(installer.absolutePath, "/S").start()
            "Verified SHA-256 and launched silent installer for ${update.displayLabel}."
        }
    }
}
