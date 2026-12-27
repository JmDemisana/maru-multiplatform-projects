package io.maru.lastnotif.desktop

import com.google.gson.GsonBuilder
import io.maru.lastnotif.LastFmScrobbler
import io.maru.lastnotif.MaruAudioSettingsState
import io.maru.lastnotif.MaruAudioSettingsStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.RandomAccessFile
import java.nio.channels.FileLock

object DesktopAppPaths {
    fun appDataDir(): File {
        val base = System.getenv("APPDATA")?.takeIf { it.isNotBlank() }
            ?: System.getProperty("user.home")
        return File(base, "MaruAudio").also { it.mkdirs() }
    }

    fun cacheDir(): File = File(appDataDir(), "cache").also { it.mkdirs() }

    fun picturesExportDir(): File {
        val home = System.getProperty("user.home") ?: "."
        return File(File(home, "Pictures"), "Maru Audio").also { it.mkdirs() }
    }
}

object DesktopSingleInstance {
    private var lockFile: RandomAccessFile? = null
    private var fileLock: FileLock? = null

    fun acquire(): Boolean = runCatching {
        val f = File(DesktopAppPaths.appDataDir(), ".instance.lock")
        val raf = RandomAccessFile(f, "rw")
        val lock = raf.channel.tryLock()
        if (lock == null) {
            raf.close()
            false
        } else {
            lockFile = raf
            fileLock = lock
            true
        }
    }.getOrDefault(true)

    fun release() {
        runCatching { fileLock?.release() }
        runCatching { lockFile?.close() }
        fileLock = null
        lockFile = null
    }
}

object WindowsAutoStart {
    private const val REG_KEY = "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Run"
    private const val VALUE_NAME = "MaruAudio"

    private fun isWindows(): Boolean =
        System.getProperty("os.name").orEmpty().contains("win", ignoreCase = true)

    fun isEnabled(): Boolean {
        if (!isWindows()) return false
        return runCatching {
            val proc = ProcessBuilder("reg", "query", REG_KEY, "/v", VALUE_NAME)
                .redirectErrorStream(true)
                .start()
            val out = proc.inputStream.bufferedReader().readText()
            proc.waitFor() == 0 && out.contains(VALUE_NAME, ignoreCase = true)
        }.getOrDefault(false)
    }

    fun setEnabled(enabled: Boolean): Boolean {
        if (!isWindows()) return false
        return runCatching {
            if (enabled) {
                val exePath = resolveLauncherExecutable() ?: return false
                val cmdValue = "\"$exePath\" --minimized"
                val proc = ProcessBuilder("reg", "add", REG_KEY, "/v", VALUE_NAME, "/t", "REG_SZ", "/d", cmdValue, "/f")
                    .redirectErrorStream(true)
                    .start()
                proc.waitFor() == 0
            } else {
                val proc = ProcessBuilder("reg", "delete", REG_KEY, "/v", VALUE_NAME, "/f")
                    .redirectErrorStream(true)
                    .start()
                proc.waitFor()
                true
            }
        }.getOrDefault(false)
    }

    private fun resolveLauncherExecutable(): String? {
        val appDir = System.getProperty("compose.application.resources.dir")?.let { File(it).parentFile }
        val packagedExe = appDir?.let { File(it, "Maru Audio.exe") }
        if (packagedExe != null && packagedExe.isFile) return packagedExe.absolutePath

        val localInstall = System.getenv("LOCALAPPDATA")?.let {
            File(it, "Programs\\Maru Audio\\Maru Audio.exe")
        }
        if (localInstall != null && localInstall.isFile) return localInstall.absolutePath

        return runCatching { ProcessHandle.current().info().command().orElse(null) }.getOrNull()
    }
}

class DesktopSettingsStore : MaruAudioSettingsStore {
    private val gson = GsonBuilder().setPrettyPrinting().create()
    private val file = File(DesktopAppPaths.appDataDir(), "settings.json")
    private val lock = Any()

    private data class PersistedSettings(
        val scrobbleEnabled: Boolean = true,
        val receiverEnabled: Boolean = false,
        val localEnabled: Boolean = true,
        val lastfmUsername: String = "",
        val lastfmSessionKey: String = "",
        val scrobbleApps: List<String> = emptyList(),
        val localApps: List<String> = emptyList(),
        val scrobblePercentage: Int = 50,
        val receiverUsername: String = "",
        val preferredPlatform: String = "Apple Music",
        val directSongLaunch: Boolean = false,
        val notifMainFormat: String = "{song_name}",
        val notifSubFormat: String = "{artist}",
        val ciderEnabled: Boolean = true,
        val ciderAppToken: String = "",
        val minimizeToTray: Boolean = true,
        val launchAtStartup: Boolean = false
    )

    private val _state = MutableStateFlow(loadInitial())
    val state: StateFlow<MaruAudioSettingsState> = _state.asStateFlow()

    private fun loadInitial(): MaruAudioSettingsState {
        val loaded = runCatching {
            if (file.isFile) gson.fromJson(file.readText(Charsets.UTF_8), PersistedSettings::class.java)
            else null
        }.getOrNull() ?: PersistedSettings()

        val startup = WindowsAutoStart.isEnabled() || loaded.launchAtStartup
        return MaruAudioSettingsState(
            scrobbleEnabled = loaded.scrobbleEnabled,
            receiverEnabled = loaded.receiverEnabled,
            localEnabled = loaded.localEnabled,
            lastfmUsername = loaded.lastfmUsername,
            lastfmSessionKey = loaded.lastfmSessionKey,
            scrobbleApps = loaded.scrobbleApps.toSet(),
            localApps = loaded.localApps.toSet(),
            scrobblePercentage = loaded.scrobblePercentage.coerceIn(10, 90),
            receiverUsername = loaded.receiverUsername,
            preferredPlatform = loaded.preferredPlatform.ifBlank { "Apple Music" },
            directSongLaunch = loaded.directSongLaunch,
            notifMainFormat = loaded.notifMainFormat.ifBlank { "{song_name}" },
            notifSubFormat = loaded.notifSubFormat.ifBlank { "{artist}" },
            ciderEnabled = loaded.ciderEnabled,
            ciderAppToken = loaded.ciderAppToken,
            minimizeToTray = loaded.minimizeToTray,
            launchAtStartup = startup,
            pendingScrobbleCount = LastFmScrobbler.pendingCount()
        )
    }

    private fun update(transform: (MaruAudioSettingsState) -> MaruAudioSettingsState) {
        synchronized(lock) {
            val next = transform(_state.value)
            _state.value = next
            persistLocked(next)
        }
    }

    fun refreshPendingCount() {
        val count = LastFmScrobbler.pendingCount()
        if (_state.value.pendingScrobbleCount != count) {
            _state.value = _state.value.copy(pendingScrobbleCount = count)
        }
    }

    private fun persistLocked(s: MaruAudioSettingsState) {
        runCatching {
            file.parentFile?.mkdirs()
            val payload = PersistedSettings(
                scrobbleEnabled = s.scrobbleEnabled,
                receiverEnabled = s.receiverEnabled,
                localEnabled = s.localEnabled,
                lastfmUsername = s.lastfmUsername,
                lastfmSessionKey = s.lastfmSessionKey,
                scrobbleApps = s.scrobbleApps.toList(),
                localApps = s.localApps.toList(),
                scrobblePercentage = s.scrobblePercentage,
                receiverUsername = s.receiverUsername,
                preferredPlatform = s.preferredPlatform,
                directSongLaunch = s.directSongLaunch,
                notifMainFormat = s.notifMainFormat,
                notifSubFormat = s.notifSubFormat,
                ciderEnabled = s.ciderEnabled,
                ciderAppToken = s.ciderAppToken,
                minimizeToTray = s.minimizeToTray,
                launchAtStartup = s.launchAtStartup
            )
            file.writeText(gson.toJson(payload), Charsets.UTF_8)
        }
    }

    override fun setScrobbleEnabled(enabled: Boolean) = update { it.copy(scrobbleEnabled = enabled) }
    override fun setReceiverEnabled(enabled: Boolean) = update { it.copy(receiverEnabled = enabled) }
    override fun setLocalEnabled(enabled: Boolean) = update { it.copy(localEnabled = enabled) }
    override fun setLastfmSessionKey(key: String) = update { it.copy(lastfmSessionKey = key.trim()) }
    override fun setLastfmUsername(username: String) = update { it.copy(lastfmUsername = username.trim()) }
    override fun setScrobblePercentage(pct: Int) = update { it.copy(scrobblePercentage = pct.coerceIn(10, 90)) }
    override fun setScrobbleApps(apps: Set<String>) = update { it.copy(scrobbleApps = apps) }
    override fun setLocalApps(apps: Set<String>) = update { it.copy(localApps = apps) }
    override fun setReceiverUsername(username: String) = update { it.copy(receiverUsername = username.trim()) }
    override fun setPreferredPlatform(platform: String) = update { it.copy(preferredPlatform = platform) }
    override fun setDirectSongLaunch(enabled: Boolean) = update { it.copy(directSongLaunch = enabled) }
    override fun setNotifySongUpdate(enabled: Boolean) = update { it.copy(notifySongUpdate = enabled) }
    override fun setNotifMainFormat(fmt: String) = update { it.copy(notifMainFormat = fmt) }
    override fun setNotifSubFormat(fmt: String) = update { it.copy(notifSubFormat = fmt) }
    override fun setIntervalEnabled(enabled: Boolean) = update { it.copy(intervalEnabled = enabled) }
    override fun setIntervalMinutes(minutes: Int) = update { it.copy(intervalMinutes = minutes) }
    override fun setCiderEnabled(enabled: Boolean) = update { it.copy(ciderEnabled = enabled) }
    override fun setCiderAppToken(token: String) = update { it.copy(ciderAppToken = token.trim()) }
    override fun setMinimizeToTray(enabled: Boolean) = update { it.copy(minimizeToTray = enabled) }
    override fun setLaunchAtStartup(enabled: Boolean) {
        val applied = WindowsAutoStart.setEnabled(enabled)
        update { it.copy(launchAtStartup = if (enabled) applied else false) }
    }
}
