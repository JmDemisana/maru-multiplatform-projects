package io.maru.lastnotif

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.core.app.NotificationManagerCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope
import coil.compose.SubcomposeAsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URLEncoder

class MainActivity : ComponentActivity() {
    private lateinit var prefs: LastNotifPrefs

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        MaruAudioDiskCache.init(cacheDir)
        LastFmScrobbler.initQueueStorage(filesDir)
        prefs = LastNotifPrefs(this)

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enableEdgeToEdge()
        val insetsController = WindowCompat.getInsetsController(window, window.decorView)
        insetsController.isAppearanceLightStatusBars = false
        insetsController.isAppearanceLightNavigationBars = false

        handleIntent(intent)
        setContent {
            MaruAudioTheme {
                AndroidMaruAudioRoot(activity = this, prefs = prefs)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val data: Uri = intent?.data ?: return
        if (data.scheme == "lastnotif" && data.host == "auth") {
            val token = data.getQueryParameter("token") ?: return
            lifecycleScope.launch {
                val session = withContext(Dispatchers.IO) { LastFmScrobbler.getMobileSession(token) }
                if (session != null) {
                    prefs.setLastfmSessionKey(session.key)
                    prefs.setLastfmUsername(session.username)
                    Toast.makeText(this@MainActivity, "Connected Last.fm as ${session.username}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
}

@Composable
private fun AndroidMaruAudioRoot(
    activity: ComponentActivity,
    prefs: LastNotifPrefs
) {
    val scope = rememberCoroutineScope()
    val scrobbleEnabled by prefs.scrobbleEnabled.collectAsState(initial = false)
    val receiverEnabled by prefs.receiverEnabled.collectAsState(initial = false)
    val localEnabled by prefs.localEnabled.collectAsState(initial = false)
    val lastfmUsername by prefs.lastfmUsername.collectAsState(initial = "")
    val sessionKey by prefs.lastfmSessionKey.collectAsState(initial = "")
    val scrobbleApps by prefs.scrobbleApps.collectAsState(initial = emptySet())
    val localApps by prefs.localApps.collectAsState(initial = emptySet())
    val scrobblePercentage by prefs.scrobblePercentage.collectAsState(initial = 50)
    val receiverUsername by prefs.receiverUsername.collectAsState(initial = "")
    val preferredPlatform by prefs.preferredPlatform.collectAsState(initial = "Apple Music")
    val directSongLaunch by prefs.directSongLaunch.collectAsState(initial = false)
    val notifySongUpdate by prefs.notifySongUpdate.collectAsState(initial = true)
    val mainFmt by prefs.notifMainFormat.collectAsState(initial = "{song_name}")
    val subFmt by prefs.notifSubFormat.collectAsState(initial = "{artist}")
    val intervalEnabled by prefs.intervalEnabled.collectAsState(initial = false)
    val intervalMinutes by prefs.intervalMinutes.collectAsState(initial = 5)
    val liveTrack by LastNotifPollerService.liveTrack.collectAsState()

    var pendingScrobbles by remember { mutableIntStateOf(LastFmScrobbler.pendingCount()) }
    var allApps by remember { mutableStateOf<List<SelectableAppItem>>(emptyList()) }
    var hasNotifAccess by remember { mutableStateOf(checkNotificationAccess(activity)) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasNotifAccess = checkNotificationAccess(activity)
                pendingScrobbles = LastFmScrobbler.pendingCount()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        allApps = withContext(Dispatchers.IO) { loadInstalledApps(activity) }
    }

    fun syncBackgroundService(scrobble: Boolean, receiver: Boolean, local: Boolean) {
        if (scrobble || receiver || local) {
            LastNotifPollerService.start(activity)
            LastNotifPollerAlarmScheduler.schedule(activity)
        } else {
            LastNotifPollerAlarmScheduler.cancel(activity)
            LastNotifPollerService.stop(activity)
        }
    }

    val store = remember(prefs, scrobbleEnabled, receiverEnabled, localEnabled) {
        object : MaruAudioSettingsStore {
            override fun setScrobbleEnabled(enabled: Boolean) {
                scope.launch {
                    prefs.setScrobbleEnabled(enabled)
                    syncBackgroundService(enabled, receiverEnabled, localEnabled)
                }
            }
            override fun setReceiverEnabled(enabled: Boolean) {
                scope.launch {
                    prefs.setReceiverEnabled(enabled)
                    syncBackgroundService(scrobbleEnabled, enabled, localEnabled)
                }
            }
            override fun setLocalEnabled(enabled: Boolean) {
                scope.launch {
                    prefs.setLocalEnabled(enabled)
                    syncBackgroundService(scrobbleEnabled, receiverEnabled, enabled)
                }
            }
            override fun setLastfmSessionKey(key: String) { scope.launch { prefs.setLastfmSessionKey(key) } }
            override fun setLastfmUsername(username: String) { scope.launch { prefs.setLastfmUsername(username) } }
            override fun setScrobblePercentage(pct: Int) { scope.launch { prefs.setScrobblePercentage(pct) } }
            override fun setScrobbleApps(apps: Set<String>) { scope.launch { prefs.setScrobbleApps(apps) } }
            override fun setLocalApps(apps: Set<String>) { scope.launch { prefs.setLocalApps(apps) } }
            override fun setReceiverUsername(username: String) { scope.launch { prefs.setReceiverUsername(username) } }
            override fun setPreferredPlatform(platform: String) { scope.launch { prefs.setPreferredPlatform(platform) } }
            override fun setDirectSongLaunch(enabled: Boolean) { scope.launch { prefs.setDirectSongLaunch(enabled) } }
            override fun setNotifySongUpdate(enabled: Boolean) { scope.launch { prefs.setNotifySongUpdate(enabled) } }
            override fun setNotifMainFormat(fmt: String) { scope.launch { prefs.setNotifMainFormat(fmt) } }
            override fun setNotifSubFormat(fmt: String) { scope.launch { prefs.setNotifSubFormat(fmt) } }
            override fun setIntervalEnabled(enabled: Boolean) { scope.launch { prefs.setIntervalEnabled(enabled) } }
            override fun setIntervalMinutes(minutes: Int) { scope.launch { prefs.setIntervalMinutes(minutes) } }
        }
    }

    val platform = remember(activity, hasNotifAccess) {
        object : MaruAudioPlatform {
            override val isDesktop: Boolean = false
            override val appVersionName: String = MaruAudioAndroidUpdater.installedVersionName(activity)
            override val appVersionCode: Long = MaruAudioAndroidUpdater.installedCode(activity)
            override val isRotatorChannel: Boolean = MaruAudioAndroidUpdater.isRotatorChannel(activity)
            override val cacheDir: File = activity.cacheDir
            override val hasNotificationAccess: Boolean get() = hasNotifAccess

            override fun openNotificationAccessSettings() {
                runCatching {
                    activity.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                }.onFailure {
                    runCatching { activity.startActivity(Intent(Settings.ACTION_SETTINGS)) }
                }
            }

            override fun openUrl(url: String) {
                runCatching {
                    activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                }.onFailure {
                    showToast("Couldn't open link: ${it.message}")
                }
            }

            override fun openInPreferredPlayer(
                platform: String,
                trackName: String,
                artistName: String,
                appleMusicUrl: String?
            ) {
                openAndroidPlayer(activity, platform, trackName, artistName, appleMusicUrl)
            }

            override fun copyToClipboard(label: String, text: String) {
                val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText(label, text))
            }

            override fun showToast(message: String) {
                activity.runOnUiThread {
                    Toast.makeText(activity, message, Toast.LENGTH_SHORT).show()
                }
            }

            override fun sendTestNotification(mainText: String, subText: String) {
                LastNotifNotificationManager(activity).sendAlert(mainText, subText)
                showToast("Sent test notification")
            }

            override fun restartBackgroundService() {
                LastNotifPollerService.stop(activity)
                LastNotifPollerService.start(activity)
                showToast("Maru Audio background service restarted")
            }

            override suspend fun exportNamiRecCards(
                monthLabel: String,
                language: String,
                entries: List<NamiRecEntry>,
                review: LastNotifApiClient.NamiMonthlyReview
            ): Result<List<String>> = AndroidNamiRecExporter.exportCards(activity, monthLabel, language, entries, review)

            override suspend fun checkStableUpdate(): MaruAudioUpdate? =
                MaruAudioAndroidUpdater.checkStableUpdate(activity)

            override suspend fun checkRotatorUpdate(): MaruAudioUpdate? =
                MaruAudioAndroidUpdater.checkRotatorUpdate(activity)

            override suspend fun checkUpdate(): MaruAudioUpdate? =
                MaruAudioAndroidUpdater.checkUpdate(activity)

            override suspend fun downloadAndInstallUpdate(
                update: MaruAudioUpdate,
                allowSameCode: Boolean,
                onProgress: (Float) -> Unit
            ): Result<String> = MaruAudioAndroidUpdater.downloadAndInstall(activity, update, allowSameCode, onProgress)
        }
    }

    val backController = remember { MaruAudioBackController() }
    BackHandler(enabled = true) {
        if (!backController.handleBack()) {
            platform.showToast("Maru Audio keeps scrobbling in the background, Senpai.")
        }
    }

    val settings = MaruAudioSettingsState(
        scrobbleEnabled = scrobbleEnabled,
        receiverEnabled = receiverEnabled,
        localEnabled = localEnabled,
        lastfmUsername = lastfmUsername,
        lastfmSessionKey = sessionKey,
        scrobbleApps = scrobbleApps,
        localApps = localApps,
        scrobblePercentage = scrobblePercentage,
        receiverUsername = receiverUsername,
        preferredPlatform = preferredPlatform,
        directSongLaunch = directSongLaunch,
        notifySongUpdate = notifySongUpdate,
        notifMainFormat = mainFmt,
        notifSubFormat = subFmt,
        intervalEnabled = intervalEnabled,
        intervalMinutes = intervalMinutes,
        pendingScrobbleCount = pendingScrobbles
    )

    CompositionLocalProvider(
        LocalMaruRemoteImage provides { url, contentDescription, modifier, fallback ->
            SubcomposeAsyncImage(
                model = url,
                contentDescription = contentDescription,
                modifier = modifier,
                contentScale = ContentScale.Crop,
                loading = { fallback() },
                error = { fallback() }
            )
        }
    ) {
        MaruAudioApp(
            settings = settings,
            store = store,
            platform = platform,
            liveTrack = liveTrack,
            allApps = allApps,
            backController = backController,
            onPendingCountChanged = { pendingScrobbles = LastFmScrobbler.pendingCount() }
        )
    }
}

private fun checkNotificationAccess(context: Context): Boolean = runCatching {
    NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
}.getOrDefault(false)

private val CIDER_PACKAGES = listOf(
    "com.cidercollective.cider",
    "sh.cider.android",
    "sh.cider.app",
    "sh.cider.mobile",
    "com.cider.android"
)

private fun resolveCiderPackage(context: Context): String? = CIDER_PACKAGES.firstOrNull { pkg ->
    runCatching { context.packageManager.getApplicationInfo(pkg, 0); true }.getOrDefault(false)
}

private fun openAndroidPlayer(
    context: Context,
    platform: String,
    trackName: String,
    artistName: String,
    appleMusicUrl: String?
) {
    if (appleMusicUrl.isNullOrBlank()) {
        runCatching {
            val queryText = listOf(artistName, trackName).filter { it.isNotBlank() }.joinToString(" - ")
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cm?.setPrimaryClip(ClipData.newPlainText("Track", queryText))
            Toast.makeText(context, "Track link unavailable, copied search query to clipboard.", Toast.LENGTH_SHORT).show()
        }
    }

    val encoded = URLEncoder.encode("$artistName $trackName".trim(), "UTF-8")
    val urls = ItunesClient.getStreamingUrls(trackName, artistName, appleMusicUrl)
    val intent = when (platform) {
        "Spotify" -> Intent(Intent.ACTION_VIEW, Uri.parse("spotify:search:$encoded")).setPackage("com.spotify.music")
        "YouTube Music" -> Intent(Intent.ACTION_VIEW, Uri.parse(urls.youtubeMusic)).setPackage("com.google.android.apps.youtube.music")
        "Cider" -> Intent(Intent.ACTION_VIEW, Uri.parse(urls.cider)).apply { resolveCiderPackage(context)?.let(::setPackage) }
        "Tidal" -> Intent(Intent.ACTION_VIEW, Uri.parse("tidal://search?query=$encoded")).setPackage("com.aspiro.tidal")
        else -> Intent(Intent.ACTION_VIEW, Uri.parse(urls.appleMusic)).setPackage("com.apple.android.music")
    }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        if (platform == "Cider") {
            val launch = resolveCiderPackage(context)?.let { context.packageManager.getLaunchIntentForPackage(it) }
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launch)
                return
            }
        }
        val fallback = when (platform) {
            "Spotify" -> urls.spotify
            "YouTube Music" -> urls.youtubeMusic
            "Tidal" -> urls.tidal
            else -> urls.appleMusic
        }
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(fallback)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}

private fun loadInstalledApps(context: Context): List<SelectableAppItem> {
    val pm = context.packageManager
    val mainIntent = Intent(Intent.ACTION_MAIN, null).addCategory(Intent.CATEGORY_LAUNCHER)
    val resolveInfos = pm.queryIntentActivities(mainIntent, 0)
    val mediaPackages = setOf(
        "com.spotify.music",
        "com.apple.android.music",
        "com.cidercollective.cider",
        "sh.cider.android",
        "com.google.android.apps.youtube.music",
        "com.aspiro.tidal",
        "com.amazon.mp3",
        "deezer.android.app",
        "com.soundcloud.android",
        "com.netease.cloudmusic",
        "com.tencent.qqmusic",
        "org.videolan.vlc",
        "com.foobar2000.foobar2000",
        "com.maxmpz.audioplayer",
        "gonemad.gmmp"
    )

    return resolveInfos.map { info ->
        val pkg = info.activityInfo.packageName
        val label = info.loadLabel(pm).toString()
        val bitmap = runCatching {
            val d = info.loadIcon(pm)
            val w = d.intrinsicWidth.coerceAtLeast(1)
            val h = d.intrinsicHeight.coerceAtLeast(1)
            val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val c = Canvas(b)
            d.setBounds(0, 0, c.width, c.height)
            d.draw(c)
            b.asImageBitmap()
        }.getOrNull()
        val isMedia = mediaPackages.contains(pkg) ||
            label.contains("music", ignoreCase = true) ||
            label.contains("player", ignoreCase = true) ||
            label.contains("audio", ignoreCase = true) ||
            label.contains("cider", ignoreCase = true)
        SelectableAppItem(id = pkg, label = label, isMedia = isMedia, icon = bitmap)
    }.sortedWith(compareByDescending<SelectableAppItem> { it.isMedia }.thenBy { it.label })
}
