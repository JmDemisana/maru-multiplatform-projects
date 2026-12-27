package io.maru.lastnotif

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

class MaruAudioUpdateFileProvider : FileProvider()

object MaruAudioAndroidUpdater {
    private const val ROTATOR_TAG = "maru-audio-rotator"
    private const val ROTATOR_APK = "maru-audio-rotator.apk"
    private const val LATEST_TAG = "maru-audio-latest"
    private const val LATEST_APK = "maru-audio-latest.apk"
    private const val MAX_APK_BYTES = 120L * 1024L * 1024L

    private val client = OkHttpClient.Builder().callTimeout(15, TimeUnit.SECONDS).build()
    private val downloadClient = client.newBuilder().callTimeout(3, TimeUnit.MINUTES).build()

    private fun assetUrl(tag: String, file: String) =
        "https://github.com/${MaruAudioEndpoints.REPO_SLUG}/releases/download/$tag/$file"

    @Suppress("DEPRECATION")
    private fun PackageInfo.code(): Long =
        if (Build.VERSION.SDK_INT >= 28) longVersionCode else versionCode.toLong()

    @Suppress("DEPRECATION")
    fun installedCode(context: Context): Long =
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).code() }
            .getOrDefault(BuildConfig.VERSION_CODE.toLong())

    @Suppress("DEPRECATION")
    fun installedVersionName(context: Context): String =
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty() }
            .getOrDefault(BuildConfig.VERSION_NAME)

    fun isRotatorChannel(context: Context): Boolean =
        MaruAudioVersion.isRotatorVersion(installedVersionName(context))

    suspend fun checkStableUpdate(context: Context): MaruAudioUpdate? = withContext(Dispatchers.IO) {
        val meta = readChannelMetadata(LATEST_TAG, LATEST_APK, isRotator = false) ?: return@withContext null
        val newer = MaruAudioVersion.isNewerRelease(
            remoteVersion = meta.versionName,
            remoteVersionCode = meta.versionCode,
            currentVersion = installedVersionName(context),
            currentVersionCode = installedCode(context),
            targetRotatorChannel = false
        )
        meta.takeIf { newer }
    }

    suspend fun checkRotatorUpdate(context: Context): MaruAudioUpdate? = withContext(Dispatchers.IO) {
        val meta = readChannelMetadata(ROTATOR_TAG, ROTATOR_APK, isRotator = true) ?: return@withContext null
        val newer = MaruAudioVersion.isNewerRelease(
            remoteVersion = meta.versionName,
            remoteVersionCode = meta.versionCode,
            currentVersion = installedVersionName(context),
            currentVersionCode = installedCode(context),
            targetRotatorChannel = true
        )
        meta.takeIf { newer }
    }

    suspend fun checkUpdate(context: Context): MaruAudioUpdate? =
        if (isRotatorChannel(context)) {
            checkStableUpdate(context)?.takeIf { it.versionCode > installedCode(context) }
                ?: checkRotatorUpdate(context)
                ?: checkStableUpdate(context)
        } else {
            checkStableUpdate(context)
        }

    private fun readChannelMetadata(tag: String, apkFileName: String, isRotator: Boolean): MaruAudioUpdate? {
        val request = Request.Builder()
            .url(assetUrl(tag, "update.json"))
            .header("User-Agent", "MaruAudio-Android-Updater")
            .build()
        val body = client.newCall(request).execute().use { response ->
            if (response.code == 404) return null
            if (!response.isSuccessful) throw IOException("GitHub returned HTTP ${response.code}.")
            response.body?.string() ?: error("Update manifest is empty.")
        }
        val value = JSONObject(body)
        val name = value.getString("versionName").trim()
        val displayLabel = value.optString("displayLabel").trim().ifEmpty { MaruAudioVersion.displayVersion(name) }
        val code = value.getLong("versionCode")
        val bytes = value.getLong("apkSize")
        val sha256 = value.getString("sha256").lowercase()
        require(
            MaruAudioVersion.validVersionPattern.matches(name) &&
                code > 0L &&
                bytes in 1L..MAX_APK_BYTES &&
                MaruAudioVersion.sha256Pattern.matches(sha256)
        ) { "Release manifest is invalid." }

        return MaruAudioUpdate(
            tag = tag,
            versionName = name,
            displayLabel = displayLabel,
            versionCode = code,
            sizeBytes = bytes,
            sha256 = sha256,
            downloadUrl = assetUrl(tag, apkFileName),
            isRotator = isRotator
        )
    }

    suspend fun downloadAndInstall(
        context: Context,
        update: MaruAudioUpdate,
        allowSameCode: Boolean = true,
        onProgress: (Float) -> Unit
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val currentCode = installedCode(context)
            require(if (allowSameCode) update.versionCode >= currentCode else update.versionCode > currentCode) {
                "This build is older than your installed version."
            }
            val directory = File(context.cacheDir, "maru-audio-updates")
            check(directory.isDirectory || directory.mkdirs()) { "Couldn't prepare update storage." }
            val temporary = File.createTempFile("part-", ".apk", directory)
            try {
                val request = Request.Builder().url(update.downloadUrl).build()
                downloadClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) throw IOException("Download returned HTTP ${response.code}.")
                    val digest = MessageDigest.getInstance("SHA-256")
                    var size = 0L
                    val body = response.body ?: error("Update payload is empty.")
                    body.byteStream().use { input ->
                        temporary.outputStream().use { output ->
                            val buffer = ByteArray(64 * 1024)
                            while (true) {
                                val count = input.read(buffer)
                                if (count == -1) break
                                size += count
                                check(size <= update.sizeBytes) { "Update size exceeded manifest." }
                                digest.update(buffer, 0, count)
                                output.write(buffer, 0, count)
                                if (update.sizeBytes > 0L) {
                                    onProgress((size.toFloat() / update.sizeBytes.toFloat()).coerceIn(0f, 1f))
                                }
                            }
                        }
                    }
                    val checksum = digest.digest().joinToString("") { "%02x".format(it.toInt() and 255) }
                    check(size == update.sizeBytes && checksum == update.sha256) {
                        "SHA-256 checksum mismatch."
                    }
                }
                verifyApk(context, temporary, update, allowSameCode = allowSameCode)
                val safeVer = update.versionName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                val verified = File(directory, "maru-audio-${update.versionCode}-$safeVer.apk")
                if (verified.exists()) verified.delete()
                check(temporary.renameTo(verified)) { "Couldn't stage verified APK." }
                directory.listFiles()?.filter { it != verified && it.name.startsWith("maru-audio-") }?.forEach { it.delete() }

                val launched = withContext(Dispatchers.Main) { launchInstaller(context, verified) }
                if (launched) {
                    "Verified SHA-256 and opened Android installer for ${update.displayLabel}."
                } else {
                    "Enable Install Unknown Apps for Maru Audio, then tap install again."
                }
            } finally {
                temporary.delete()
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun verifyApk(
        context: Context,
        file: File,
        update: MaruAudioUpdate,
        allowSameCode: Boolean
    ) {
        val manager = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
        val current = manager.getPackageInfo(context.packageName, flags)
        val candidate = manager.getPackageArchiveInfo(file.absolutePath, flags)
            ?: error("Android couldn't inspect the downloaded APK.")
        fun PackageInfo.signers() = (if (Build.VERSION.SDK_INT >= 28) signingInfo?.apkContentsSigners else signatures)
            .orEmpty().map { it.toCharsString() }.toSet()

        val codeOk = if (allowSameCode) candidate.code() >= current.code() else candidate.code() > current.code()
        check(
            candidate.packageName == current.packageName &&
                candidate.versionName == update.versionName &&
                candidate.code() == update.versionCode &&
                codeOk
        ) { "APK metadata does not match release manifest." }

        val trusted = current.signers()
        check(trusted.isNotEmpty() && trusted == candidate.signers()) {
            "APK signing certificate does not match installed Maru Audio."
        }
    }

    private fun launchInstaller(context: Context, apk: File): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            return false
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", apk)
        context.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        return true
    }
}
