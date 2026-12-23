package io.maru.launcher.android

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import io.maru.launcher.core.LauncherTile
import io.maru.launcher.ui.FluentAppListScreen
import io.maru.launcher.ui.FluentSettingsSheet
import io.maru.launcher.ui.FluentStartScreen
import io.maru.launcher.ui.TileActionSheet
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val viewModel: LauncherViewModel by viewModels()
    private val resumeGeneration = mutableIntStateOf(0)
    private val launchSignal = mutableStateOf(0 to "")

    private var pendingWidgetParentId: String? = null
    private var pendingWidgetChildId: String? = null
    private var pendingWidgetAllocatedId: Int = -1

    private val pickSquareHomeZip = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importSquareHomeZip(uri)
    }

    private val pickWallpaper = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.setCustomWallpaperFromUri(uri)
    }

    private val bindWidgetLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val parentId = pendingWidgetParentId
        val allocatedId = pendingWidgetAllocatedId
        if (result.resultCode == RESULT_OK && parentId != null && allocatedId >= 0) {
            viewModel.attachBoundWidget(parentId, pendingWidgetChildId, allocatedId)
        } else if (allocatedId >= 0) {
            viewModel.widgetHostManager.deleteWidgetId(allocatedId)
        }
        pendingWidgetParentId = null
        pendingWidgetChildId = null
        pendingWidgetAllocatedId = -1
    }

    private val packageReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            viewModel.refreshInstalledApps()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(packageReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(packageReceiver, filter)
        }

        setContent {
            val state by viewModel.uiState.collectAsState()
            val badges by NotificationBadgeService.badgeCounts.collectAsState()
            val livePreviews by NotificationBadgeService.livePreviews.collectAsState()
            val badgesConnected by NotificationBadgeService.isConnected.collectAsState()
            val pagerState = rememberPagerState(pageCount = { 2 })
            val scope = rememberCoroutineScope()

            var showSettings by remember { mutableStateOf(false) }
            var activeTileMenu by remember { mutableStateOf<LauncherTile?>(null) }

            val isStarterLayout = remember(state.config.startTiles) {
                state.config.startTiles.isNotEmpty() &&
                    state.config.startTiles.all { it.id.startsWith("starter_") }
            }

            // Apply edge-to-edge immersive status/nav bar preferences
            LaunchedEffect(state.config.theme.hideStatusBar, state.config.theme.hideNavBar) {
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                if (state.config.theme.hideStatusBar) {
                    controller.hide(WindowInsetsCompat.Type.statusBars())
                } else {
                    controller.show(WindowInsetsCompat.Type.statusBars())
                }
                if (state.config.theme.hideNavBar) {
                    controller.hide(WindowInsetsCompat.Type.navigationBars())
                } else {
                    controller.show(WindowInsetsCompat.Type.navigationBars())
                }
            }

            LaunchedEffect(state.statusBanner) {
                if (state.statusBanner != null) {
                    delay(3200)
                    viewModel.clearBanner()
                }
            }

            BackHandler(enabled = pagerState.currentPage != 0 || state.expandedFolderId != null) {
                if (state.expandedFolderId != null) {
                    viewModel.closeInlineFolder()
                } else if (pagerState.currentPage != 0) {
                    scope.launch { pagerState.animateScrollToPage(0) }
                }
            }

            // Keep root Transparent when no custom wallpaper is loaded so Android's live system
            // wallpaper shines right through the Start tile cutouts immediately!
            val wp = state.wallpaperBitmap
            val rootBg = if (!state.config.theme.wallpaperBlendEnabled) {
                Color.Black
            } else {
                Color.Transparent
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(rootBg)
            ) {
                // Full-bleed Custom Wallpaper Blend Layer with subtle horizontal parallax
                if (state.config.theme.wallpaperBlendEnabled && wp != null) {
                    val blurDp = state.config.theme.acrylicBlurDp
                    val parallaxOffset = (pagerState.currentPage + pagerState.currentPageOffsetFraction) * -28f
                    Image(
                        bitmap = wp,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = 1.06f
                                scaleY = 1.06f
                                translationX = parallaxOffset
                            }
                            .then(if (blurDp > 0.5f) Modifier.blur(blurDp.dp) else Modifier)
                    )
                }

                val insetMod = Modifier
                    .fillMaxSize()
                    .then(if (!state.config.theme.hideStatusBar) Modifier.statusBarsPadding() else Modifier)
                    .then(if (!state.config.theme.hideNavBar) Modifier.navigationBarsPadding() else Modifier)

                HorizontalPager(
                    state = pagerState,
                    modifier = insetMod
                ) { page ->
                    if (page == 0) {
                        FluentStartScreen(
                            config = state.config,
                            installedApps = state.installedApps,
                            badgeCounts = badges,
                            livePreviews = livePreviews,
                            expandedFolderId = state.expandedFolderId,
                            resumeGeneration = resumeGeneration.intValue,
                            launchSignal = launchSignal.value,
                            isStarterLayout = isStarterLayout,
                            appRepository = viewModel.appRepository,
                            widgetHostManager = viewModel.widgetHostManager,
                            onLaunchApp = { tileId, comp, bounds, view ->
                                // Launch IMMEDIATELY on frame 0 + trigger non-blocking Turnstile Fly-Left!
                                launchSignal.value = (launchSignal.value.first + 1) to tileId
                                viewModel.launchApp(comp, bounds, view)
                            },
                            onToggleFolder = { viewModel.toggleInlineFolder(it) },
                            onTileLongPress = { activeTileMenu = it },
                            onBindWidgetRequest = { parentId, childId, provider ->
                                requestBindWidget(parentId, childId, provider)
                            },
                            onImportSquareHomeZip = {
                                pickSquareHomeZip.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
                            },
                            onOpenAllApps = {
                                scope.launch { pagerState.animateScrollToPage(1) }
                            },
                            onOpenSettings = { showSettings = true }
                        )
                    } else {
                        FluentAppListScreen(
                            config = state.config,
                            installedApps = state.installedApps,
                            appRepository = viewModel.appRepository,
                            onLaunchApp = { comp, bounds, view ->
                                viewModel.launchApp(comp, bounds, view)
                            },
                            onPinApp = { viewModel.pinAppToStart(it) },
                            onAddToDrawerFolder = { name, app -> viewModel.addAppToDrawerFolder(name, app) },
                            onOpenSettings = { showSettings = true }
                        )
                    }
                }

                state.statusBanner?.let { msg ->
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(bottom = 20.dp, start = 20.dp, end = 20.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0xEE111827))
                            .clickable { viewModel.clearBanner() }
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = msg,
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                if (showSettings) {
                    FluentSettingsSheet(
                        theme = state.config.theme,
                        iconPacks = state.iconPacks,
                        notificationBadgesConnected = badgesConnected,
                        onDismiss = { showSettings = false },
                        onUpdateTheme = { viewModel.updateTheme(it) },
                        onAutoImportSquareHome = {
                            showSettings = false
                            viewModel.tryAutoImportSquareHome()
                        },
                        onPickSquareHomeZip = {
                            showSettings = false
                            pickSquareHomeZip.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
                        },
                        onPickWallpaper = {
                            showSettings = false
                            pickWallpaper.launch(arrayOf("image/*"))
                        },
                        onOpenNotificationAccess = {
                            runCatching { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
                        },
                        onOpenDefaultHomeSettings = {
                            runCatching { startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) }
                        }
                    )
                }

                activeTileMenu?.let { tile ->
                    TileActionSheet(
                        tile = tile,
                        accentHex = state.config.theme.accentColorHex,
                        onDismiss = { activeTileMenu = null },
                        onResize = { w, h -> viewModel.resizeTile(tile.id, w, h) },
                        onUnpin = { viewModel.unpinTile(tile.id) }
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.widgetHostManager.startListening()
    }

    override fun onResume() {
        super.onResume()
        // Authentic Windows 10 Turnstile In on return to Start!
        resumeGeneration.intValue += 1
    }

    override fun onStop() {
        super.onStop()
        viewModel.widgetHostManager.stopListening()
    }

    override fun onDestroy() {
        super.onDestroy()
        runCatching { unregisterReceiver(packageReceiver) }
    }

    private fun requestBindWidget(parentTileId: String, childWidgetId: String?, providerString: String) {
        val providerInfo = viewModel.widgetHostManager.findProviderInfo(providerString)
        val cn = providerInfo?.provider ?: AppRepository.parseComponentName(providerString) ?: return
        val allocatedId = viewModel.widgetHostManager.allocateWidgetId()
        val bindIntent = viewModel.widgetHostManager.tryBindOrCreateIntent(allocatedId, cn)
        if (bindIntent == null) {
            viewModel.attachBoundWidget(parentTileId, childWidgetId, allocatedId)
        } else {
            pendingWidgetParentId = parentTileId
            pendingWidgetChildId = childWidgetId
            pendingWidgetAllocatedId = allocatedId
            bindWidgetLauncher.launch(bindIntent)
        }
    }
}
