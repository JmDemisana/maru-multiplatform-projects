package io.maru.nanamireview

object NanamiReviewEndpoints {
    const val REPO_SLUG = "JmDemisana/maru-multiplatform-projects"
    const val ANDROID_ROTATOR_TAG = "nanami-review-rotator"
    const val ANDROID_LATEST_TAG = "nanami-review-latest"
    const val DESKTOP_ROTATOR_TAG = "nanami-review-desktop-rotator"
    const val DESKTOP_LATEST_TAG = "nanami-review-desktop-latest"
    const val DEFAULT_NANAMI_AI_CHAT_URL = "https://nanami-ai.pages.dev/api/chat"
    const val DEFAULT_NANAMI_AI_V1_URL = "https://nanami-ai.pages.dev/api/v1/chat/completions"
}

data class NanamiReviewUpdate(
    val tag: String,
    val versionName: String,
    val displayLabel: String,
    val versionCode: Long,
    val sizeBytes: Long,
    val sha256: String,
    val downloadUrl: String,
    val isRotator: Boolean
)

object NanamiReviewVersion {
    val sha256Pattern = Regex("^[0-9a-f]{64}$")
    private val rotatorPattern = Regex("^(\\d+)-rotator\\.(\\d+)$", RegexOption.IGNORE_CASE)

    fun isRotatorVersion(versionName: String): Boolean =
        versionName.contains("rotator", ignoreCase = true)

    fun displayVersion(versionName: String): String {
        val m = rotatorPattern.matchEntire(versionName.trim())
        return if (m != null) {
            "Rotator ${m.groupValues[1]}-${m.groupValues[2].padStart(2, '0')}"
        } else {
            "Release ${versionName.trim()}"
        }
    }

    fun isNewerRelease(
        remoteVersion: String,
        remoteVersionCode: Long,
        currentVersion: String,
        currentVersionCode: Long,
        targetRotatorChannel: Boolean
    ): Boolean {
        if (remoteVersionCode > currentVersionCode) return true
        if (remoteVersionCode < currentVersionCode) return false
        val remoteRot = rotatorPattern.matchEntire(remoteVersion.trim())
        val currentRot = rotatorPattern.matchEntire(currentVersion.trim())
        return when {
            targetRotatorChannel && remoteRot != null && currentRot != null -> {
                val rSeq = remoteRot.groupValues[2].toIntOrNull() ?: 0
                val cSeq = currentRot.groupValues[2].toIntOrNull() ?: 0
                rSeq > cSeq
            }
            !targetRotatorChannel && currentRot != null && remoteRot == null -> true
            targetRotatorChannel && currentRot == null && remoteRot != null -> true
            else -> remoteVersion.trim() != currentVersion.trim()
        }
    }
}
