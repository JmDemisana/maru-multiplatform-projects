package io.maru.launcher.ui

import android.view.View
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import io.maru.launcher.android.AppRepository
import io.maru.launcher.android.LiveTilePreview
import io.maru.launcher.android.WidgetHostManager
import io.maru.launcher.core.FluentThemeConfig
import io.maru.launcher.core.GridPackingEngine
import io.maru.launcher.core.InstalledAppEntry
import io.maru.launcher.core.LauncherConfig
import io.maru.launcher.core.LauncherTile
import io.maru.launcher.core.TileKind
import kotlinx.coroutines.delay

@Composable
fun FluentStartScreen(
    config: LauncherConfig,
    installedApps: List<InstalledAppEntry>,
    badgeCounts: Map<String, Int>,
    livePreviews: Map<String, LiveTilePreview>,
    expandedFolderId: String?,
    resumeGeneration: Int,
    launchSignal: Pair<Int, String>,
    isStarterLayout: Boolean,
    appRepository: AppRepository,
    widgetHostManager: WidgetHostManager,
    onLaunchApp: (tileId: String, component: String?, bounds: android.graphics.Rect?, view: View?) -> Unit,
    onToggleFolder: (String) -> Unit,
    onTileLongPress: (LauncherTile) -> Unit,
    onBindWidgetRequest: (parentTileId: String, childWidgetId: String?, provider: String) -> Unit,
    onImportSquareHomeZip: () -> Unit,
    onOpenAllApps: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val anchorView = LocalView.current
    val theme = config.theme
    val scrollState = rememberScrollState()
    val cols = theme.gridColumns.coerceAtLeast(4)
    val gap = theme.tileGapDp.dp
    val accent = Color(theme.accentColorHex)

    val expandedFolder = remember(expandedFolderId, config.startTiles) {
        config.startTiles.firstOrNull { it.id == expandedFolderId && it.kind == TileKind.FOLDER }
    }
    val expandAfterRow = expandedFolder?.let { it.row + it.rowSpan } ?: Int.MAX_VALUE
    val folderRows = expandedFolder?.let {
        GridPackingEngine.totalRows(it.folderChildren).coerceAtLeast(2)
    } ?: 0

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(onLongPress = { onOpenSettings() })
            }
    ) {
        val horizontalPad = gap
        val topPad = if (isStarterLayout) 64.dp else gap
        val usableWidth = (maxWidth - horizontalPad * 2).coerceAtLeast(120.dp)
        val cellSize = (usableWidth - gap * (cols - 1)) / cols
        val step = cellSize + gap

        val extraFolderHeight: Dp = if (expandedFolder != null) {
            step * folderRows + 52.dp
        } else 0.dp

        val baseRows = GridPackingEngine.totalRows(config.startTiles).coerceAtLeast(8)
        val contentHeight = maxOf(maxHeight, topPad + step * baseRows + extraFolderHeight + 96.dp)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
        ) {
            // Full-viewport OLED pure black mask with exact tile windows punched out via BlendMode.Clear
            // so the wallpaper shines ONLY through tiles with zero outer edge leaks!
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(contentHeight)
                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                    .drawBehind {
                        drawRect(Color.Black)
                        val padXPx = horizontalPad.toPx()
                        val padYPx = topPad.toPx()
                        val stepPx = step.toPx()
                        val cellPx = cellSize.toPx()
                        val gapPx = gap.toPx()
                        val extraFolderPx = extraFolderHeight.toPx()
                        val cornerPx = theme.tileCornerRadiusDp.dp.toPx()

                        config.startTiles.forEach { tile ->
                            val xPx = padXPx + stepPx * tile.col
                            val yPx = padYPx + stepPx * tile.row + if (tile.row >= expandAfterRow) extraFolderPx else 0f
                            val wPx = cellPx * tile.colSpan + gapPx * (tile.colSpan - 1)
                            val hPx = cellPx * tile.rowSpan + gapPx * (tile.rowSpan - 1)
                            drawRoundRect(
                                color = Color.Transparent,
                                topLeft = Offset(xPx, yPx),
                                size = Size(wPx, hPx),
                                cornerRadius = CornerRadius(cornerPx, cornerPx),
                                blendMode = BlendMode.Clear
                            )
                        }
                    }
            ) {
                // One-tap Import Square Home bar when still on starter grid
                if (isStarterLayout) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = horizontalPad, vertical = 8.dp)
                            .height(46.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color(0xFF111827))
                            .border(1.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(3.dp))
                            .clickable { onImportSquareHomeZip() }
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.UploadFile,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Import Square Home Backup (.zip)",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Settings",
                            tint = Color.White.copy(alpha = 0.75f),
                            modifier = Modifier
                                .size(20.dp)
                                .clickable { onOpenSettings() }
                        )
                    }
                }

                config.startTiles.forEach { tile ->
                    val yOffset = topPad + step * tile.row + if (tile.row >= expandAfterRow) extraFolderHeight else 0.dp
                    val xOffset = horizontalPad + step * tile.col
                    val tileW = cellSize * tile.colSpan + gap * (tile.colSpan - 1)
                    val tileH = cellSize * tile.rowSpan + gap * (tile.rowSpan - 1)

                    Box(
                        modifier = Modifier
                            .offset(x = xOffset, y = yOffset)
                            .width(tileW)
                            .height(tileH)
                    ) {
                        RenderStartTile(
                            tile = tile,
                            theme = theme,
                            config = config,
                            installedApps = installedApps,
                            badgeCounts = badgeCounts,
                            livePreviews = livePreviews,
                            resumeGeneration = resumeGeneration,
                            launchSignal = launchSignal,
                            appRepository = appRepository,
                            widgetHostManager = widgetHostManager,
                            anchorView = anchorView,
                            onLaunchApp = onLaunchApp,
                            onToggleFolder = onToggleFolder,
                            onTileLongPress = onTileLongPress,
                            onBindWidgetRequest = onBindWidgetRequest
                        )
                    }
                }

                // Authentic Windows 10 Mobile "All apps ->" + Settings footer below pinned tiles
                val footerY = topPad + step * baseRows + extraFolderHeight + 16.dp
                Row(
                    modifier = Modifier
                        .offset(x = horizontalPad, y = footerY)
                        .width(usableWidth)
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .clickable { onOpenSettings() }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Settings",
                            tint = Color.White.copy(alpha = 0.55f),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Settings",
                            color = Color.White.copy(alpha = 0.55f),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Light
                        )
                    }
                    Row(
                        modifier = Modifier
                            .clickable { onOpenAllApps() }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "All apps",
                            color = Color.White.copy(alpha = 0.9f),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Light
                        )
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .border(1.2.dp, Color.White.copy(alpha = 0.85f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = "All apps",
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }

                // Windows 10 Mobile Inline Start Folder Drawer
                if (expandedFolder != null) {
                    val drawerY = topPad + step * expandAfterRow
                    AnimatedVisibility(
                        visible = true,
                        enter = expandVertically(tween(240, easing = FluentDecelerate)) + fadeIn(tween(180)),
                        exit = shrinkVertically(tween(190, easing = FluentAccelerate)) + fadeOut(tween(140)),
                        modifier = Modifier
                            .offset(x = horizontalPad, y = drawerY)
                            .width(usableWidth)
                    ) {
                        InlineFolderPanel(
                            folder = expandedFolder,
                            theme = theme,
                            config = config,
                            installedApps = installedApps,
                            badgeCounts = badgeCounts,
                            cellSize = cellSize,
                            gap = gap,
                            appRepository = appRepository,
                            anchorView = anchorView,
                            onLaunchApp = onLaunchApp,
                            onClose = { onToggleFolder(expandedFolder.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RenderStartTile(
    tile: LauncherTile,
    theme: FluentThemeConfig,
    config: LauncherConfig,
    installedApps: List<InstalledAppEntry>,
    badgeCounts: Map<String, Int>,
    livePreviews: Map<String, LiveTilePreview>,
    resumeGeneration: Int,
    launchSignal: Pair<Int, String>,
    appRepository: AppRepository,
    widgetHostManager: WidgetHostManager,
    anchorView: View,
    onLaunchApp: (String, String?, android.graphics.Rect?, View?) -> Unit,
    onToggleFolder: (String) -> Unit,
    onTileLongPress: (LauncherTile) -> Unit,
    onBindWidgetRequest: (String, String?, String) -> Unit
) {
    val customTint = tile.customTintHex?.let { Color(it) }

    when (tile.kind) {
        TileKind.APP -> {
            val pkg = tile.componentName?.substringBefore('/')
            val badge = pkg?.let { badgeCounts[it] } ?: 0
            val livePreview = if (theme.liveTileNotifications) pkg?.let { livePreviews[it] } else null
            val label = appRepository.resolveLabel(
                tile.componentName,
                tile.label,
                config.customLabels,
                installedApps
            )
            val iconRef = tile.iconRef ?: tile.componentName?.let { config.customIcons[it] }
            val iconBmp = remember(tile.componentName, iconRef, theme.iconPackPackage) {
                appRepository.resolveIcon(tile.componentName, iconRef)
            }

            FluentTileSurface(
                modifier = Modifier.fillMaxSize(),
                tileId = tile.id,
                rowIndex = tile.row,
                cornerRadiusDp = theme.tileCornerRadiusDp,
                scrimAlpha = theme.tileScrimAlpha,
                showRevealBorder = theme.showRevealBorders,
                customTint = customTint,
                animationStyle = theme.animationStyle,
                resumeGeneration = resumeGeneration,
                launchSignal = launchSignal,
                onTap = { bounds -> onLaunchApp(tile.id, tile.componentName, bounds, anchorView) },
                onLongPress = { onTileLongPress(tile) }
            ) {
                TileAppContent(
                    iconBmp = iconBmp,
                    label = label,
                    showLabel = tile.showLabel && tile.colSpan >= 2 && tile.rowSpan >= 2,
                    badgeCount = badge,
                    livePreview = if (tile.colSpan >= 2 && tile.rowSpan >= 2) livePreview else null,
                    isLarge = tile.colSpan >= 4 && tile.rowSpan >= 4,
                    isCompact = tile.colSpan == 1 || tile.rowSpan == 1
                )
            }
        }

        TileKind.FOLDER -> {
            val totalBadge = tile.folderChildren.sumOf { child ->
                val pkg = child.componentName?.substringBefore('/')
                pkg?.let { badgeCounts[it] } ?: 0
            }
            val iconBmp = remember(tile.iconRef, theme.iconPackPackage) {
                tile.iconRef?.let { appRepository.resolveIcon(null, it) }
            }
            FluentTileSurface(
                modifier = Modifier.fillMaxSize(),
                tileId = tile.id,
                rowIndex = tile.row,
                cornerRadiusDp = theme.tileCornerRadiusDp,
                scrimAlpha = theme.tileScrimAlpha,
                showRevealBorder = theme.showRevealBorders,
                customTint = customTint,
                animationStyle = theme.animationStyle,
                resumeGeneration = resumeGeneration,
                launchSignal = launchSignal,
                onTap = { onToggleFolder(tile.id) },
                onLongPress = { onTileLongPress(tile) }
            ) {
                if (iconBmp != null) {
                    TileAppContent(
                        iconBmp = iconBmp,
                        label = tile.label.orEmpty(),
                        showLabel = !tile.label.isNullOrBlank() && tile.rowSpan >= 2,
                        badgeCount = totalBadge,
                        isLarge = tile.colSpan >= 4,
                        isCompact = tile.colSpan == 1 || tile.rowSpan == 1
                    )
                } else {
                    Box(modifier = Modifier.fillMaxSize().padding(8.dp)) {
                        Column(
                            modifier = Modifier.align(Alignment.Center),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            val preview = tile.folderChildren.take(4)
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                preview.take(2).forEach { child ->
                                    MiniFolderIcon(child, appRepository, theme.iconPackPackage)
                                }
                            }
                            if (preview.size > 2) {
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    preview.drop(2).forEach { child ->
                                        MiniFolderIcon(child, appRepository, theme.iconPackPackage)
                                    }
                                }
                            }
                        }
                        if (!tile.label.isNullOrBlank() && tile.rowSpan >= 2) {
                            TileLabelText(
                                text = tile.label,
                                modifier = Modifier.align(Alignment.BottomStart).padding(2.dp)
                            )
                        }
                        if (totalBadge > 0) {
                            BadgePill(
                                count = totalBadge,
                                modifier = Modifier.align(Alignment.TopEnd)
                            )
                        }
                    }
                }
            }
        }

        TileKind.WIDGET -> {
            WidgetTileCard(
                parentTileId = tile.id,
                rowIndex = tile.row,
                widgetTile = tile,
                theme = theme,
                resumeGeneration = resumeGeneration,
                launchSignal = launchSignal,
                widgetHostManager = widgetHostManager,
                onBindWidgetRequest = onBindWidgetRequest,
                onLongPress = { onTileLongPress(tile) }
            )
        }

        TileKind.STACK -> {
            val items = tile.stackItems
            if (items.isEmpty()) return
            val pagerState = rememberPagerState(pageCount = { items.size })

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(theme.tileCornerRadiusDp.dp))
            ) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    val child = items[page]
                    if (child.kind == TileKind.WIDGET) {
                        WidgetTileCard(
                            parentTileId = tile.id,
                            rowIndex = tile.row,
                            widgetTile = child,
                            theme = theme,
                            resumeGeneration = resumeGeneration,
                            launchSignal = launchSignal,
                            widgetHostManager = widgetHostManager,
                            onBindWidgetRequest = onBindWidgetRequest,
                            onLongPress = { onTileLongPress(tile) }
                        )
                    } else {
                        val pkg = child.componentName?.substringBefore('/')
                        val badge = pkg?.let { badgeCounts[it] } ?: 0
                        val label = appRepository.resolveLabel(
                            child.componentName,
                            child.label,
                            config.customLabels,
                            installedApps
                        )
                        val iconRef = child.iconRef ?: child.componentName?.let { config.customIcons[it] }
                        val iconBmp = remember(child.componentName, iconRef, theme.iconPackPackage) {
                            appRepository.resolveIcon(child.componentName, iconRef)
                        }
                        FluentTileSurface(
                            modifier = Modifier.fillMaxSize(),
                            tileId = tile.id,
                            rowIndex = tile.row,
                            cornerRadiusDp = theme.tileCornerRadiusDp,
                            scrimAlpha = theme.tileScrimAlpha,
                            showRevealBorder = theme.showRevealBorders,
                            animationStyle = theme.animationStyle,
                            resumeGeneration = resumeGeneration,
                            launchSignal = launchSignal,
                            onTap = { bounds -> onLaunchApp(tile.id, child.componentName, bounds, anchorView) },
                            onLongPress = { onTileLongPress(tile) }
                        ) {
                            TileAppContent(
                                iconBmp = iconBmp,
                                label = label,
                                showLabel = tile.rowSpan >= 2,
                                badgeCount = badge,
                                isLarge = tile.colSpan >= 4 && tile.rowSpan >= 4,
                                isCompact = false
                            )
                        }
                    }
                }

                if (items.size > 1) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        repeat(items.size) { idx ->
                            Box(
                                modifier = Modifier
                                    .size(if (pagerState.currentPage == idx) 6.dp else 4.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (pagerState.currentPage == idx) Color.White.copy(alpha = 0.9f)
                                        else Color.White.copy(alpha = 0.35f)
                                    )
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InlineFolderPanel(
    folder: LauncherTile,
    theme: FluentThemeConfig,
    config: LauncherConfig,
    installedApps: List<InstalledAppEntry>,
    badgeCounts: Map<String, Int>,
    cellSize: Dp,
    gap: Dp,
    appRepository: AppRepository,
    anchorView: View,
    onLaunchApp: (String, String?, android.graphics.Rect?, View?) -> Unit,
    onClose: () -> Unit
) {
    val step = cellSize + gap
    val rows = GridPackingEngine.totalRows(folder.folderChildren).coerceAtLeast(2)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(Color(0xEB0E1420))
            .border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(3.dp))
            .padding(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Folder,
                    contentDescription = null,
                    tint = Color(theme.accentColorHex),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = folder.label ?: "Folder",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Text(
                text = "Close",
                color = Color(theme.accentColorHex),
                fontSize = 12.sp,
                modifier = Modifier
                    .clickable { onClose() }
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(step * rows)
        ) {
            folder.folderChildren.forEach { child ->
                val xOffset = step * child.col
                val yOffset = step * child.row
                val w = cellSize * child.colSpan + gap * (child.colSpan - 1)
                val h = cellSize * child.rowSpan + gap * (child.rowSpan - 1)
                val pkg = child.componentName?.substringBefore('/')
                val badge = pkg?.let { badgeCounts[it] } ?: 0
                val label = appRepository.resolveLabel(
                    child.componentName,
                    child.label,
                    config.customLabels,
                    installedApps
                )
                val iconBmp = remember(child.componentName, child.iconRef, theme.iconPackPackage) {
                    appRepository.resolveIcon(child.componentName, child.iconRef)
                }

                Box(
                    modifier = Modifier
                        .offset(x = xOffset, y = yOffset)
                        .width(w)
                        .height(h)
                ) {
                    FluentTileSurface(
                        modifier = Modifier.fillMaxSize(),
                        tileId = child.id,
                        rowIndex = child.row,
                        cornerRadiusDp = theme.tileCornerRadiusDp,
                        scrimAlpha = 0.25f,
                        showRevealBorder = true,
                        animationStyle = theme.animationStyle,
                        onTap = { bounds ->
                            onLaunchApp(child.id, child.componentName, bounds, anchorView)
                            onClose()
                        }
                    ) {
                        TileAppContent(
                            iconBmp = iconBmp,
                            label = label,
                            showLabel = child.rowSpan >= 2,
                            badgeCount = badge,
                            isLarge = false,
                            isCompact = child.colSpan == 1 || child.rowSpan == 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetTileCard(
    parentTileId: String,
    rowIndex: Int,
    widgetTile: LauncherTile,
    theme: FluentThemeConfig,
    resumeGeneration: Int,
    launchSignal: Pair<Int, String>,
    widgetHostManager: WidgetHostManager,
    onBindWidgetRequest: (String, String?, String) -> Unit,
    onLongPress: () -> Unit
) {
    val isChild = parentTileId != widgetTile.id
    val shape = RoundedCornerShape(theme.tileCornerRadiusDp.dp)

    if (widgetTile.boundWidgetId >= 0) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(shape)
                .border(
                    1.dp,
                    if (theme.showRevealBorders) Color.White.copy(alpha = 0.16f) else Color.Transparent,
                    shape
                )
        ) {
            AndroidView(
                factory = {
                    widgetHostManager.createHostView(widgetTile.boundWidgetId)
                        ?: View(it)
                },
                modifier = Modifier.fillMaxSize()
            )
        }
    } else {
        FluentTileSurface(
            modifier = Modifier.fillMaxSize(),
            tileId = parentTileId,
            rowIndex = rowIndex,
            cornerRadiusDp = theme.tileCornerRadiusDp,
            scrimAlpha = 0.42f,
            showRevealBorder = true,
            customTint = Color(0xFF102A4C),
            animationStyle = theme.animationStyle,
            resumeGeneration = resumeGeneration,
            launchSignal = launchSignal,
            onTap = {
                widgetTile.widgetProvider?.let { provider ->
                    onBindWidgetRequest(parentTileId, if (isChild) widgetTile.id else null, provider)
                }
            },
            onLongPress = onLongPress
        ) {
            Column(
                modifier = Modifier.fillMaxSize().padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Widgets,
                    contentDescription = null,
                    tint = Color(theme.accentColorHex),
                    modifier = Modifier.size(28.dp)
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = widgetTile.label ?: "Widget",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.78f),
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(Modifier.width(2.dp))
                    Text(
                        text = "Tap to bind widget",
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 11.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun TileAppContent(
    iconBmp: androidx.compose.ui.graphics.ImageBitmap?,
    label: String,
    showLabel: Boolean,
    badgeCount: Int,
    livePreview: LiveTilePreview? = null,
    isLarge: Boolean,
    isCompact: Boolean
) {
    // Windows 10 Live Tile alternation: gently cycles between icon and live notification snippet
    val hasLiveSnippet = livePreview != null && (!livePreview.title.isNullOrBlank() || !livePreview.text.isNullOrBlank())
    var showingSnippet by remember(hasLiveSnippet) { mutableStateOf(false) }
    LaunchedEffect(hasLiveSnippet) {
        if (!hasLiveSnippet) {
            showingSnippet = false
        } else {
            while (true) {
                delay(4200)
                showingSnippet = !showingSnippet
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize().padding(if (isCompact) 6.dp else 10.dp)) {
        if (showingSnippet && livePreview != null) {
            // Authentic Windows 10 Live Tile notification face
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = if (showLabel) 18.dp else 0.dp),
                verticalArrangement = Arrangement.Top
            ) {
                livePreview.title?.let { t ->
                    Text(
                        text = t,
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TextStyle(shadow = Shadow(Color.Black.copy(alpha = 0.85f), Offset(0f, 1f), 4f))
                    )
                }
                livePreview.text?.let { body ->
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = body,
                        color = Color.White.copy(alpha = 0.88f),
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        maxLines = if (isLarge) 5 else 3,
                        overflow = TextOverflow.Ellipsis,
                        style = TextStyle(shadow = Shadow(Color.Black.copy(alpha = 0.85f), Offset(0f, 1f), 4f))
                    )
                }
            }
        } else {
            val iconSize = when {
                isLarge -> 84.dp
                isCompact -> 28.dp
                else -> 52.dp
            }
            if (iconBmp != null) {
                Image(
                    bitmap = iconBmp,
                    contentDescription = label,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(iconSize)
                        .align(Alignment.Center)
                        .offset(y = if (showLabel) (-7).dp else 0.dp)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(iconSize)
                        .align(Alignment.Center)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.White.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label.take(1).uppercase(),
                        color = Color.White,
                        fontWeight = FontWeight.Light,
                        fontSize = if (isCompact) 13.sp else 20.sp
                    )
                }
            }
        }

        if (showLabel && label.isNotBlank()) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                TileLabelText(
                    text = label,
                    modifier = Modifier.weight(1f)
                )
                if (badgeCount > 0) {
                    Text(
                        text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        style = TextStyle(shadow = Shadow(Color.Black.copy(alpha = 0.9f), Offset(0f, 1f), 4f)),
                        modifier = Modifier.padding(start = 6.dp)
                    )
                }
            }
        } else if (badgeCount > 0) {
            BadgePill(
                count = badgeCount,
                modifier = Modifier.align(Alignment.TopEnd)
            )
        }
    }
}

@Composable
private fun MiniFolderIcon(
    child: LauncherTile,
    appRepository: AppRepository,
    iconPack: String?
) {
    val bmp = remember(child.componentName, child.iconRef, iconPack) {
        appRepository.resolveIcon(child.componentName, child.iconRef)
    }
    if (bmp != null) {
        Image(
            bitmap = bmp,
            contentDescription = null,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun TileLabelText(
    text: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        color = Color.White,
        fontSize = 11.5.sp,
        fontWeight = FontWeight.Normal,
        textAlign = TextAlign.Start,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        style = TextStyle(
            shadow = Shadow(
                color = Color.Black.copy(alpha = 0.92f),
                offset = Offset(0f, 1.5f),
                blurRadius = 5f
            )
        ),
        modifier = modifier
    )
}

@Composable
private fun BadgePill(
    count: Int,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(20.dp)
            .clip(CircleShape)
            .background(Color(0xFFEF4444)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = if (count > 99) "99" else count.toString(),
            color = Color.White,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
