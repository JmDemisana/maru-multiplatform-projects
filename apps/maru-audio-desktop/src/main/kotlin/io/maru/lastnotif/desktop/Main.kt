package io.maru.lastnotif.desktop

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Tray
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberTrayState
import androidx.compose.ui.window.rememberWindowState
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.disk.DiskCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.ImageRequest
import coil3.request.crossfade
import io.maru.lastnotif.ItunesClient
import io.maru.lastnotif.LastFmScrobbler
import io.maru.lastnotif.LastNotifApiClient
import io.maru.lastnotif.LocalMaruRemoteImage
import io.maru.lastnotif.MaruAccent
import io.maru.lastnotif.MaruAudioApp
import io.maru.lastnotif.MaruAudioBackController
import io.maru.lastnotif.MaruAudioDiskCache
import io.maru.lastnotif.MaruAudioEndpoints
import io.maru.lastnotif.MaruAudioPlatform
import io.maru.lastnotif.MaruAudioTheme
import io.maru.lastnotif.MaruAudioUpdate
import io.maru.lastnotif.MaruAudioVersion
import io.maru.lastnotif.MaruPanelSolid
import io.maru.lastnotif.MaruShape
import io.maru.lastnotif.MaruTextStrong
import io.maru.lastnotif.NamiRecEntry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import okio.Path.Companion.toOkioPath
import java.awt.Desktop
import java.awt.Dimension
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.io.File
import java.net.URI
import java.util.concurrent.TimeUnit
import javax.imageio.ImageIO

fun main(args: Array<String>) {
    if (!DesktopSingleInstance.acquire()) return

    val startMinimized = args.any { it.equals("--minimized", ignoreCase = true) || it.equals("--tray", ignoreCase = true) }

    MaruAudioDiskCache.init(DesktopAppPaths.cacheDir())
    LastFmScrobbler.initQueueStorage(DesktopAppPaths.appDataDir())

    SingletonImageLoader.setSafe { ctx ->
        val imgHttp = OkHttpClient.Builder()
            .dispatcher(Dispatcher().apply {
                maxRequests = 48
                maxRequestsPerHost = 12
            })
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(18, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .addInterceptor { chain ->
                val req = chain.request().newBuilder()
                    .header("User-Agent", MaruAudioEndpoints.BROWSER_USER_AGENT)
                    .build()
                chain.proceed(req)
            }
            .build()
        ImageLoader.Builder(ctx)
            .components { add(OkHttpNetworkFetcherFactory(callFactory = { imgHttp })) }
            .diskCache {
                DiskCache.Builder()
                    .directory(File(DesktopAppPaths.cacheDir(), "images").also { it.mkdirs() }.toOkioPath())
                    .maxSizeBytes(160L * 1024L * 1024L)
                    .build()
            }
            .crossfade(true)
            .build()
    }

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val settingsStore = DesktopSettingsStore()
    val mediaEngine = DesktopMediaEngine(settingsStore, appScope)
    val toastBus = MutableSharedFlow<String>(extraBufferCapacity = 8)

    mediaEngine.start()

    application {
        val brandIcon: ImageBitmap? = remember {
            runCatching {
                DesktopSettingsStore::class.java.classLoader
                    ?.getResourceAsStream("icon.png")
                    ?.use { stream -> ImageIO.read(stream)?.toComposeImageBitmap() }
            }.getOrNull()
        }
        val iconPainter = remember(brandIcon) { brandIcon?.let { BitmapPainter(it) } }

        var windowVisible by remember { mutableStateOf(!startMinimized) }
        val windowState = rememberWindowState(
            size = DpSize(1120.dp, 760.dp),
            position = WindowPosition(Alignment.Center)
        )
        val trayState = rememberTrayState()
        val settings by settingsStore.state.collectAsState()
        val liveTrack by mediaEngine.liveTrack.collectAsState()
        val backController = remember { MaruAudioBackController() }

        var toastMessage by remember { mutableStateOf<String?>(null) }
        LaunchedEffect(Unit) {
            toastBus.collect { msg ->
                toastMessage = msg
                delay(3200L)
                if (toastMessage == msg) toastMessage = null
            }
        }

        val authServer = remember {
            DesktopAuthServer(appScope) { user, sk ->
                settingsStore.setLastfmUsername(user)
                settingsStore.setLastfmSessionKey(sk)
                windowVisible = true
                toastBus.tryEmit("Connected Last.fm as $user")
            }.also { it.start() }
        }

        fun cleanExit() {
            authServer.stop()
            mediaEngine.shutdown()
            appScope.cancel()
            DesktopSingleInstance.release()
            exitApplication()
        }

        val platform = remember {
            object : MaruAudioPlatform {
                override val isDesktop: Boolean = true
                override val appVersionName: String = MaruAudioDesktopBuildInfo.VERSION_NAME
                override val appVersionCode: Long = MaruAudioDesktopBuildInfo.VERSION_CODE
                override val isRotatorChannel: Boolean =
                    MaruAudioVersion.isRotatorVersion(MaruAudioDesktopBuildInfo.VERSION_NAME)
                override val cacheDir: File = DesktopAppPaths.cacheDir()

                override fun openUrl(url: String) {
                    runCatching {
                        if (Desktop.isDesktopSupported()) {
                            Desktop.getDesktop().browse(URI(url))
                        }
                    }.onFailure {
                        showToast("Couldn't open browser: ${it.message}")
                    }
                }

                override fun openInPreferredPlayer(
                    platform: String,
                    trackName: String,
                    artistName: String,
                    appleMusicUrl: String?
                ) {
                    val urls = ItunesClient.getStreamingUrls(trackName, artistName, appleMusicUrl)
                    val target = when (platform) {
                        "Spotify" -> urls.spotify
                        "YouTube Music" -> urls.youtubeMusic
                        "Tidal" -> urls.tidal
                        "Cider" -> urls.cider
                        else -> urls.appleMusic
                    }
                    openUrl(target)
                }

                override fun copyToClipboard(label: String, text: String) {
                    runCatching {
                        Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(text), null)
                    }
                }

                override fun showToast(message: String) {
                    toastBus.tryEmit(message)
                }

                override fun controlPlayback(command: String) {
                    mediaEngine.controlPlayback(command)
                }

                override fun openExportsFolder() {
                    runCatching {
                        val dir = DesktopAppPaths.picturesExportDir()
                        if (Desktop.isDesktopSupported()) {
                            Desktop.getDesktop().open(dir)
                        }
                    }
                }

                override suspend fun exportNamiRecCards(
                    monthLabel: String,
                    language: String,
                    entries: List<NamiRecEntry>,
                    review: LastNotifApiClient.NamiMonthlyReview
                ): Result<List<String>> = DesktopNamiRecExporter.exportCards(monthLabel, language, entries, review)

                override suspend fun checkStableUpdate(): MaruAudioUpdate? =
                    DesktopMaruAudioUpdater.checkStableUpdate()

                override suspend fun checkRotatorUpdate(): MaruAudioUpdate? =
                    DesktopMaruAudioUpdater.checkRotatorUpdate()

                override suspend fun checkUpdate(): MaruAudioUpdate? =
                    DesktopMaruAudioUpdater.checkUpdate()

                override suspend fun downloadAndInstallUpdate(
                    update: MaruAudioUpdate,
                    allowSameCode: Boolean,
                    onProgress: (Float) -> Unit
                ): Result<String> = DesktopMaruAudioUpdater.downloadAndRunInstaller(update, onProgress)
            }
        }

        if (iconPainter != null) {
            val tooltip = liveTrack?.takeIf { it.title.isNotBlank() }?.let {
                "Maru Audio: ${it.title} • ${it.artist}"
            } ?: "Maru Audio (${MaruAudioVersion.displayVersion(MaruAudioDesktopBuildInfo.VERSION_NAME)})"

            Tray(
                state = trayState,
                icon = iconPainter,
                tooltip = tooltip,
                onAction = { windowVisible = !windowVisible }
            ) {
                Item(if (windowVisible) "Hide Maru Audio" else "Show Maru Audio") {
                    windowVisible = !windowVisible
                }
                if (liveTrack != null && liveTrack!!.title.isNotBlank()) {
                    Separator()
                    Item(if (liveTrack!!.isPlaying) "Pause Playback" else "Resume Playback") {
                        mediaEngine.controlPlayback("toggle")
                    }
                    Item("Next Track") {
                        mediaEngine.controlPlayback("next")
                    }
                }
                Separator()
                Item("Quit Maru Audio") {
                    cleanExit()
                }
            }
        }

        Window(
            onCloseRequest = {
                if (settings.minimizeToTray && iconPainter != null) {
                    windowVisible = false
                } else {
                    cleanExit()
                }
            },
            state = windowState,
            visible = windowVisible,
            title = "Maru Audio",
            icon = iconPainter,
            undecorated = false,
            resizable = true,
            onPreviewKeyEvent = { event ->
                if (event.type == KeyEventType.KeyDown && event.key == Key.Escape) {
                    backController.handleBack()
                } else {
                    false
                }
            }
        ) {
            window.minimumSize = Dimension(720, 560)

            CompositionLocalProvider(
                LocalMaruRemoteImage provides { url, contentDescription, modifier, fallback ->
                    val ctx = LocalPlatformContext.current
                    var showFallback by remember(url) { mutableStateOf(true) }
                    val req = remember(url, ctx) {
                        ImageRequest.Builder(ctx)
                            .data(url)
                            .crossfade(true)
                            .build()
                    }
                    Box(modifier = modifier) {
                        if (showFallback) {
                            fallback()
                        }
                        AsyncImage(
                            model = req,
                            contentDescription = contentDescription,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                            onState = { st ->
                                showFallback = st !is coil3.compose.AsyncImagePainter.State.Success
                            }
                        )
                    }
                }
            ) {
                MaruAudioTheme {
                    Box(Modifier.fillMaxSize()) {
                        MaruAudioApp(
                            settings = settings,
                            store = settingsStore,
                            platform = platform,
                            liveTrack = liveTrack,
                            allApps = DesktopMediaApps.knownApps,
                            backController = backController,
                            onPendingCountChanged = { settingsStore.refreshPendingCount() }
                        )

                        AnimatedVisibility(
                            visible = toastMessage != null,
                            enter = fadeIn(),
                            exit = fadeOut(),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 86.dp)
                        ) {
                            toastMessage?.let { msg ->
                                Surface(
                                    shape = MaruShape,
                                    color = MaruPanelSolid,
                                    border = BorderStroke(1.dp, MaruAccent)
                                ) {
                                    Text(
                                        msg,
                                        color = MaruTextStrong,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
