package io.maru.lastnotif.desktop

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import io.maru.lastnotif.ActiveTrackState
import io.maru.lastnotif.LastFmScrobbler
import io.maru.lastnotif.LastNotifApiClient
import io.maru.lastnotif.SelectableAppItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.jetbrains.skia.Image as SkiaImage
import org.json.JSONObject
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.util.Base64
import java.util.concurrent.TimeUnit

object DesktopMediaApps {
    val knownApps: List<SelectableAppItem> = listOf(
        "Apple Music",
        "Cider",
        "Spotify",
        "YouTube Music",
        "Tidal",
        "VLC Media Player",
        "Foobar2000",
        "MusicBee",
        "iTunes",
        "AIMP",
        "Google Chrome",
        "Microsoft Edge",
        "Firefox",
        "Brave",
        "Opera",
        "Nanami Browser"
    ).map { name -> SelectableAppItem(id = name, label = name, isMedia = true) }

    fun matchesFilter(appName: String?, selectedApps: Set<String>): Boolean {
        if (selectedApps.isEmpty()) return true
        val detected = appName?.trim()?.lowercase().orEmpty()
        if (detected.isEmpty()) return true
        return selectedApps.any { allowed ->
            val clean = allowed.trim().lowercase()
            detected == clean || detected.contains(clean) || clean.contains(detected)
        }
    }
}

class DesktopMediaEngine(
    private val settingsStore: DesktopSettingsStore,
    private val scope: CoroutineScope
) {
    private val ciderClient = OkHttpClient.Builder()
        .connectTimeout(700, TimeUnit.MILLISECONDS)
        .readTimeout(1200, TimeUnit.MILLISECONDS)
        .build()

    private val _liveTrack = MutableStateFlow<ActiveTrackState?>(null)
    val liveTrack: StateFlow<ActiveTrackState?> = _liveTrack.asStateFlow()

    private var pollJob: Job? = null
    private val helperLock = Any()
    private var smtcProcess: Process? = null
    private var smtcWriter: BufferedWriter? = null
    private var smtcReader: BufferedReader? = null

    private var lastSmtcTrackKey: String? = null
    private var cachedSmtcThumb: ImageBitmap? = null
    private var lastReceiverPollMs = 0L

    // Scrobbler state
    private var currentScrobbleKey: String? = null
    private var scrobbleTrackTitle = ""
    private var scrobbleTrackArtist = ""
    private var scrobbleTrackAlbum = ""
    private var scrobbleTrackDurationMs = 0L
    private var scrobbleStartTimeMs = 0L
    private var scrobbleSubmitted = false

    fun start() {
        pollJob?.cancel()
        pollJob = scope.launch(Dispatchers.IO) {
            while (isActive) {
                try {
                    tick()
                } catch (e: Exception) {
                    System.err.println("[DesktopMediaEngine] poll tick error: ${e.message}")
                }
                delay(1500L)
            }
        }
    }

    fun shutdown() {
        pollJob?.cancel()
        synchronized(helperLock) {
            runCatching {
                smtcWriter?.write("quit\n")
                smtcWriter?.flush()
            }
            runCatching { smtcProcess?.destroy() }
            smtcProcess = null
            smtcWriter = null
            smtcReader = null
        }
    }

    fun controlPlayback(command: String) {
        scope.launch(Dispatchers.IO) {
            val settings = settingsStore.state.value
            val currentSource = _liveTrack.value?.pollingMethod.orEmpty()
            if (settings.ciderEnabled && currentSource.equals("Cider 4", ignoreCase = true)) {
                if (sendCiderControl(command, settings.ciderAppToken)) return@launch
            }
            sendSmtcCommand(command)
        }
    }

    private fun tick() {
        val settings = settingsStore.state.value

        var detected: ActiveTrackState? = null
        var detectedAppName: String? = null

        // 1. Cider 4 Local RPC (127.0.0.1:10767)
        if (settings.localEnabled && settings.ciderEnabled) {
            val cider = pollCider4(settings.ciderAppToken)
            if (cider != null) {
                detected = cider
                detectedAppName = "Cider"
            }
        }

        // 2. Native Windows SMTC Helper
        if (settings.localEnabled && (detected == null || !detected.isPlaying)) {
            val smtc = pollWindowsSmtc()
            if (smtc != null && (detected == null || smtc.first.isPlaying)) {
                detected = smtc.first
                detectedAppName = smtc.second
            }
        }

        // Apply Local Monitor app filter for display
        val displayLocal = if (detected != null && DesktopMediaApps.matchesFilter(detectedAppName, settings.localApps)) {
            detected
        } else null

        var finalDisplay = displayLocal

        // 3. Remote Last.fm Receiver fallback (polled every 6s when local is idle)
        if (settings.receiverEnabled && (finalDisplay == null || !finalDisplay.isPlaying)) {
            val now = System.currentTimeMillis()
            val targetUser = settings.receiverUsername.ifBlank { settings.lastfmUsername }.trim()
            if (targetUser.isNotEmpty() && now - lastReceiverPollMs >= 6000L) {
                lastReceiverPollMs = now
                val np = LastNotifApiClient.getNowPlaying(targetUser)
                if (np != null && np.isPlaying) {
                    finalDisplay = ActiveTrackState(
                        title = np.title,
                        artist = np.artist,
                        album = np.album,
                        isPlaying = true,
                        pollingMethod = "Receiver",
                        timestamp = now
                    )
                }
            } else if (_liveTrack.value?.pollingMethod == "Receiver" && finalDisplay == null) {
                finalDisplay = _liveTrack.value
            }
        }

        _liveTrack.value = finalDisplay

        // 4. Background Scrobbler (independent of display filter, respects scrobbleApps!)
        if (settings.scrobbleEnabled && settings.lastfmSessionKey.isNotBlank()) {
            if (detected != null && detected.isPlaying && DesktopMediaApps.matchesFilter(detectedAppName, settings.scrobbleApps)) {
                handleScrobble(detected, settings.lastfmSessionKey, settings.scrobblePercentage)
            } else if (LastFmScrobbler.pendingCount() > 0) {
                val flushed = LastFmScrobbler.flushPendingScrobbles(settings.lastfmSessionKey)
                if (flushed > 0) settingsStore.refreshPendingCount()
            }
        }
    }

    private fun handleScrobble(track: ActiveTrackState, sessionKey: String, percentage: Int) {
        val title = track.title.trim()
        val artist = track.artist.trim()
        if (title.isEmpty() || artist.isEmpty()) return

        val key = "${artist.lowercase()}:::${title.lowercase()}"
        val now = System.currentTimeMillis()

        if (currentScrobbleKey != key) {
            // Submit previous track if it met threshold right before switching
            if (currentScrobbleKey != null && !scrobbleSubmitted) {
                val elapsed = now - scrobbleStartTimeMs
                val threshold = computeThresholdMs(scrobbleTrackDurationMs, percentage)
                if (elapsed >= threshold) {
                    LastFmScrobbler.scrobble(
                        scrobbleTrackArtist,
                        scrobbleTrackTitle,
                        scrobbleTrackAlbum.ifBlank { null },
                        scrobbleStartTimeMs / 1000L,
                        sessionKey
                    )
                    settingsStore.refreshPendingCount()
                }
            }
            currentScrobbleKey = key
            scrobbleTrackTitle = title
            scrobbleTrackArtist = artist
            scrobbleTrackAlbum = track.album.trim()
            scrobbleTrackDurationMs = track.durationMs
            scrobbleStartTimeMs = now
            scrobbleSubmitted = false
            LastFmScrobbler.updateNowPlaying(artist, title, track.album.ifBlank { null }, sessionKey)
        } else {
            if (scrobbleTrackDurationMs <= 0L && track.durationMs > 0L) {
                scrobbleTrackDurationMs = track.durationMs
            }
            if (!scrobbleSubmitted) {
                val elapsed = now - scrobbleStartTimeMs
                val pos = track.positionMs
                val threshold = computeThresholdMs(scrobbleTrackDurationMs, percentage)
                if (elapsed >= threshold || (pos >= threshold && elapsed >= 15_000L)) {
                    LastFmScrobbler.scrobble(
                        artist,
                        title,
                        track.album.ifBlank { null },
                        scrobbleStartTimeMs / 1000L,
                        sessionKey
                    )
                    scrobbleSubmitted = true
                    settingsStore.refreshPendingCount()
                }
            }
        }
    }

    private fun computeThresholdMs(durationMs: Long, percentage: Int): Long {
        val pct = percentage.coerceIn(10, 90)
        return if (durationMs > 0L) {
            (durationMs * (pct / 100.0)).toLong().coerceIn(20_000L, 240_000L)
        } else {
            30_000L
        }
    }

    private fun pollCider4(appToken: String): ActiveTrackState? {
        return runCatching {
            val reqBuilder = Request.Builder()
                .url("http://127.0.0.1:10767/api/v1/playback/now-playing")
                .header("Accept", "application/json")
            if (appToken.isNotBlank()) {
                reqBuilder.header("apptoken", appToken)
            }
            ciderClient.newCall(reqBuilder.build()).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val raw = resp.body?.string() ?: return null
                val root = JSONObject(raw)
                val info = root.optJSONObject("info") ?: return null
                val title = info.optString("name", "").trim()
                val artist = info.optString("artistName", "").trim()
                val album = info.optString("albumName", "").trim()
                if (title.isEmpty() && artist.isEmpty()) return null

                val status = root.optString("status", "")
                val isPlaying = info.optBoolean("isPlaying", status.equals("ok", ignoreCase = true) && !info.optBoolean("paused", false))
                val durationMs = info.optLong("durationInMillis", 0L)
                val positionSec = info.optDouble("currentPlaybackTime", 0.0)
                val positionMs = if (positionSec > 0.0) (positionSec * 1000.0).toLong() else 0L

                val artworkObj = info.optJSONObject("artwork")
                val rawArtUrl = artworkObj?.optString("url", "")?.trim().orEmpty()
                val artUrl = rawArtUrl
                    .replace("{w}", "600")
                    .replace("{h}", "600")
                    .takeIf { it.startsWith("http") }

                ActiveTrackState(
                    title = title,
                    artist = artist,
                    album = album,
                    isPlaying = isPlaying,
                    pollingMethod = "Cider 4",
                    timestamp = System.currentTimeMillis(),
                    durationMs = durationMs,
                    positionMs = positionMs,
                    artworkUrl = artUrl
                )
            }
        }.getOrNull()
    }

    private fun sendCiderControl(command: String, appToken: String): Boolean {
        val path = when (command) {
            "play" -> "/api/v1/playback/play"
            "pause" -> "/api/v1/playback/pause"
            "toggle", "playpause" -> "/api/v1/playback/playpause"
            "next" -> "/api/v1/playback/next"
            "previous", "prev" -> "/api/v1/playback/previous"
            else -> return false
        }
        return runCatching {
            val reqBuilder = Request.Builder()
                .url("http://127.0.0.1:10767$path")
                .post(ByteArray(0).toRequestBody(null))
            if (appToken.isNotBlank()) reqBuilder.header("apptoken", appToken)
            ciderClient.newCall(reqBuilder.build()).execute().use { it.isSuccessful }
        }.getOrDefault(false)
    }

    private fun resolveSmtcHelper(): File? {
        val candidates = listOfNotNull(
            System.getProperty("compose.application.resources.dir")?.let { File(it, "maudio-smtc.exe") },
            File("resources/windows/maudio-smtc.exe"),
            File("apps/maru-audio-desktop/resources/windows/maudio-smtc.exe")
        )
        return candidates.firstOrNull { it.isFile }
    }

    private fun ensureSmtcHelperLocked(): Boolean {
        val existing = smtcProcess
        if (existing != null && existing.isAlive && smtcWriter != null && smtcReader != null) {
            return true
        }
        val exe = resolveSmtcHelper() ?: return false
        return runCatching {
            val proc = ProcessBuilder(exe.absolutePath)
                .redirectError(ProcessBuilder.Redirect.DISCARD)
                .start()
            smtcProcess = proc
            smtcWriter = BufferedWriter(OutputStreamWriter(proc.outputStream, Charsets.UTF_8))
            smtcReader = BufferedReader(InputStreamReader(proc.inputStream, Charsets.UTF_8))
            true
        }.getOrDefault(false)
    }

    private fun sendSmtcCommand(command: String): String? = synchronized(helperLock) {
        if (!ensureSmtcHelperLocked()) return null
        return runCatching {
            smtcWriter?.write(command)
            smtcWriter?.write("\n")
            smtcWriter?.flush()
            smtcReader?.readLine()
        }.onFailure {
            runCatching { smtcProcess?.destroy() }
            smtcProcess = null
            smtcWriter = null
            smtcReader = null
        }.getOrNull()
    }

    private fun pollWindowsSmtc(): Pair<ActiveTrackState, String>? {
        val raw = sendSmtcCommand("poll") ?: return null
        val obj = runCatching { JSONObject(raw) }.getOrNull() ?: return null
        if (!obj.optBoolean("active", false)) return null

        val title = obj.optString("title", "").trim()
        val artist = obj.optString("artist", "").trim()
        val album = obj.optString("album", "").trim()
        if (title.isEmpty() && artist.isEmpty()) return null

        val appName = obj.optString("appName", "Windows Media").ifBlank { "Windows Media" }
        val isPlaying = obj.optBoolean("isPlaying", false)
        val posMs = obj.optLong("positionMs", 0L)
        val durMs = obj.optLong("durationMs", 0L)

        val trackKey = "$appName::$artist::$title"
        if (trackKey != lastSmtcTrackKey) {
            lastSmtcTrackKey = trackKey
            cachedSmtcThumb = null
            val thumbRaw = sendSmtcCommand("poll_thumb")
            val thumbObj = thumbRaw?.let { runCatching { JSONObject(it) }.getOrNull() }
            val b64 = thumbObj?.optString("artworkBase64", "").orEmpty()
            if (b64.isNotBlank()) {
                cachedSmtcThumb = runCatching {
                    val bytes = Base64.getDecoder().decode(b64)
                    SkiaImage.makeFromEncoded(bytes).toComposeImageBitmap()
                }.getOrNull()
            }
        }

        val state = ActiveTrackState(
            title = title,
            artist = artist,
            album = album,
            isPlaying = isPlaying,
            pollingMethod = appName,
            timestamp = System.currentTimeMillis(),
            durationMs = durMs,
            positionMs = posMs,
            artworkBitmap = cachedSmtcThumb
        )
        return state to appName
    }
}
