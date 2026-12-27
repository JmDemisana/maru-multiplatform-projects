package io.maru.lastnotif

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import java.io.File

data class ActiveTrackState(
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val isPlaying: Boolean = false,
    val pollingMethod: String = "Idle",
    val timestamp: Long = System.currentTimeMillis(),
    val durationMs: Long = 0L,
    val positionMs: Long = 0L,
    val artworkUrl: String? = null,
    val artworkBitmap: ImageBitmap? = null
)

data class SelectableAppItem(
    val id: String,
    val label: String,
    val isMedia: Boolean,
    val icon: ImageBitmap? = null
)

data class NamiRecEntry(
    val id: String,
    val rank: Int,
    val rawTitle: String,
    val trackName: String,
    val artistName: String,
    val albumName: String = "",
    val artworkUrl: String? = null,
    val primaryGenreName: String? = null,
    val releaseDate: String? = null,
    val matched: Boolean = false
)

data class SongDetailState(
    val title: String,
    val artist: String,
    val album: String = "",
    val artworkUrl: String? = null,
    val appleMusicUrl: String? = null,
    val genre: String? = null,
    val releaseDate: String? = null
)

data class MaruAudioSettingsState(
    val scrobbleEnabled: Boolean = false,
    val receiverEnabled: Boolean = false,
    val localEnabled: Boolean = false,
    val lastfmUsername: String = "",
    val lastfmSessionKey: String = "",
    val scrobbleApps: Set<String> = emptySet(),
    val localApps: Set<String> = emptySet(),
    val scrobblePercentage: Int = 50,
    val receiverUsername: String = "",
    val preferredPlatform: String = "Apple Music",
    val directSongLaunch: Boolean = false,
    val notifySongUpdate: Boolean = true,
    val notifMainFormat: String = "{song_name}",
    val notifSubFormat: String = "{artist}",
    val intervalEnabled: Boolean = false,
    val intervalMinutes: Int = 5,
    val ciderEnabled: Boolean = true,
    val ciderAppToken: String = "",
    val minimizeToTray: Boolean = true,
    val launchAtStartup: Boolean = false,
    val pendingScrobbleCount: Int = 0
)

interface MaruAudioSettingsStore {
    fun setScrobbleEnabled(enabled: Boolean)
    fun setReceiverEnabled(enabled: Boolean)
    fun setLocalEnabled(enabled: Boolean)
    fun setLastfmSessionKey(key: String)
    fun setLastfmUsername(username: String)
    fun setScrobblePercentage(pct: Int)
    fun setScrobbleApps(apps: Set<String>)
    fun setLocalApps(apps: Set<String>)
    fun setReceiverUsername(username: String)
    fun setPreferredPlatform(platform: String)
    fun setDirectSongLaunch(enabled: Boolean)
    fun setNotifySongUpdate(enabled: Boolean)
    fun setNotifMainFormat(fmt: String)
    fun setNotifSubFormat(fmt: String)
    fun setIntervalEnabled(enabled: Boolean)
    fun setIntervalMinutes(minutes: Int)
    fun setCiderEnabled(enabled: Boolean) {}
    fun setCiderAppToken(token: String) {}
    fun setMinimizeToTray(enabled: Boolean) {}
    fun setLaunchAtStartup(enabled: Boolean) {}
}

interface MaruAudioPlatform {
    val isDesktop: Boolean
    val appVersionName: String
    val appVersionCode: Long
    val isRotatorChannel: Boolean
    val cacheDir: File

    val hasNotificationAccess: Boolean
        get() = true

    fun openNotificationAccessSettings() {}
    fun openUrl(url: String)
    fun openInPreferredPlayer(
        platform: String,
        trackName: String,
        artistName: String,
        appleMusicUrl: String?
    )
    fun copyToClipboard(label: String, text: String)
    fun showToast(message: String)
    fun sendTestNotification(mainText: String, subText: String) {}
    fun restartBackgroundService() {}
    fun controlPlayback(command: String) {}
    fun openExportsFolder() {}

    suspend fun exportNamiRecCards(
        monthLabel: String,
        language: String,
        entries: List<NamiRecEntry>,
        review: LastNotifApiClient.NamiMonthlyReview
    ): Result<List<String>>

    suspend fun checkStableUpdate(): MaruAudioUpdate?
    suspend fun checkRotatorUpdate(): MaruAudioUpdate?
    suspend fun checkUpdate(): MaruAudioUpdate?
    suspend fun downloadAndInstallUpdate(
        update: MaruAudioUpdate,
        allowSameCode: Boolean,
        onProgress: (Float) -> Unit
    ): Result<String>
}

typealias MaruRemoteImageRenderer = @Composable (
    url: String,
    contentDescription: String?,
    modifier: Modifier,
    fallback: @Composable () -> Unit
) -> Unit

val LocalMaruRemoteImage = staticCompositionLocalOf<MaruRemoteImageRenderer> {
    { _, _, _, fallback -> fallback() }
}
