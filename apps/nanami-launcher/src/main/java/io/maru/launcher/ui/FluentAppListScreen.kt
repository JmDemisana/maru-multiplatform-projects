package io.maru.launcher.ui

import android.view.View
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.maru.launcher.android.AppRepository
import io.maru.launcher.core.DrawerFolder
import io.maru.launcher.core.InstalledAppEntry
import io.maru.launcher.core.LauncherConfig
import kotlinx.coroutines.launch

/**
 * Authentic Windows 10 Mobile A-Z App List with:
 * - Instant search bar
 * - Imported Square Home drawer folders (collapsible)
 * - Windows 10 Alphabet Jump Grid overlay (tap any letter header A..Z)
 * - Tap to launch immediately (0ms delay), long-press to pin to Start
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FluentAppListScreen(
    config: LauncherConfig,
    installedApps: List<InstalledAppEntry>,
    appRepository: AppRepository,
    onLaunchApp: (String?, android.graphics.Rect?, View?) -> Unit,
    onPinApp: (InstalledAppEntry) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val anchorView = LocalView.current
    val accent = Color(config.theme.accentColorHex)
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var query by remember { mutableStateOf("") }
    var showJumpGrid by remember { mutableStateOf(false) }
    var openDrawerFolderId by remember { mutableStateOf<String?>(null) }

    val visibleApps = remember(installedApps, config.hiddenComponents, query) {
        val base = installedApps.filterNot {
            it.componentKey in config.hiddenComponents || it.shortComponentKey in config.hiddenComponents
        }
        if (query.isBlank()) base
        else base.filter { it.label.contains(query, ignoreCase = true) }
    }

    val grouped = remember(visibleApps) {
        visibleApps.groupBy { app ->
            val first = app.label.firstOrNull()?.uppercaseChar() ?: '#'
            if (first in 'A'..'Z') first.toString() else "#"
        }.toSortedMap(compareBy<String> { if (it == "#") "0" else it })
    }

    val availableLetters = remember(grouped) { grouped.keys }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.78f))
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 14.dp)) {
            // Top Search + Settings Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.White.copy(alpha = 0.10f))
                        .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (query.isEmpty()) {
                            Text(
                                text = "Search apps...",
                                color = Color.White.copy(alpha = 0.45f),
                                fontSize = 14.sp
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                            cursorBrush = SolidColor(accent),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (query.isNotEmpty()) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Clear",
                            tint = Color.White.copy(alpha = 0.7f),
                            modifier = Modifier
                                .size(18.dp)
                                .clickable { query = "" }
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                IconButton(onClick = onOpenSettings) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "Launcher Settings",
                        tint = Color.White
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(bottom = 90.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                // Imported Drawer Folders (when not searching)
                if (query.isBlank() && config.drawerFolders.isNotEmpty()) {
                    item(key = "folders_header") {
                        Text(
                            text = "FOLDERS",
                            color = accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    }
                    items(config.drawerFolders, key = { "folder_${it.id}" }) { folder ->
                        DrawerFolderRow(
                            folder = folder,
                            expanded = openDrawerFolderId == folder.id,
                            accent = accent,
                            installedApps = installedApps,
                            iconPack = config.theme.iconPackPackage,
                            appRepository = appRepository,
                            anchorView = anchorView,
                            onToggle = {
                                openDrawerFolderId = if (openDrawerFolderId == folder.id) null else folder.id
                            },
                            onLaunchApp = onLaunchApp,
                            onPinApp = onPinApp
                        )
                    }
                    item(key = "folders_spacer") { Spacer(Modifier.height(10.dp)) }
                }

                // A-Z Grouped Apps
                grouped.forEach { (letter, appsInGroup) ->
                    item(key = "hdr_$letter") {
                        Box(
                            modifier = Modifier
                                .padding(top = 8.dp, bottom = 4.dp)
                                .size(34.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .border(1.5.dp, accent, RoundedCornerShape(2.dp))
                                .clickable { showJumpGrid = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = letter,
                                color = accent,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    items(appsInGroup, key = { it.componentKey }) { app ->
                        val iconBmp = remember(app.componentKey, config.theme.iconPackPackage) {
                            appRepository.resolveIcon(app.componentKey, config.customIcons[app.componentKey])
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(3.dp))
                                .combinedClickable(
                                    onClick = { onLaunchApp(app.componentKey, null, anchorView) },
                                    onLongClick = { onPinApp(app) }
                                )
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (iconBmp != null) {
                                Image(
                                    bitmap = iconBmp,
                                    contentDescription = app.label,
                                    modifier = Modifier.size(36.dp)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .background(accent.copy(alpha = 0.25f), RoundedCornerShape(4.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(app.label.take(1).uppercase(), color = Color.White)
                                }
                            }
                            Spacer(Modifier.width(14.dp))
                            Text(
                                text = app.label,
                                color = Color.White,
                                fontSize = 15.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { onPinApp(app) },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PushPin,
                                    contentDescription = "Pin to Start",
                                    tint = Color.White.copy(alpha = 0.35f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Authentic Windows 10 Mobile Alphabet Jump Grid Overlay
        AnimatedVisibility(
            visible = showJumpGrid,
            enter = fadeIn() + scaleIn(initialScale = 0.92f),
            exit = fadeOut() + scaleOut(targetScale = 0.92f)
        ) {
            val allLetters = listOf("#") + ('A'..'Z').map { it.toString() }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.92f))
                    .clickable { showJumpGrid = false }
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(allLetters) { ch ->
                        val enabled = ch in availableLetters
                        Box(
                            modifier = Modifier
                                .height(58.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(
                                    if (enabled) accent.copy(alpha = 0.22f)
                                    else Color.White.copy(alpha = 0.04f)
                                )
                                .border(
                                    1.dp,
                                    if (enabled) accent.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.08f),
                                    RoundedCornerShape(3.dp)
                                )
                                .clickable(enabled = enabled) {
                                    showJumpGrid = false
                                    // Compute target item index in LazyColumn
                                    var targetIdx = if (query.isBlank() && config.drawerFolders.isNotEmpty()) {
                                        config.drawerFolders.size + 2
                                    } else 0
                                    for ((k, list) in grouped) {
                                        if (k == ch) break
                                        targetIdx += 1 + list.size
                                    }
                                    scope.launch { listState.scrollToItem(targetIdx) }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = ch,
                                color = if (enabled) Color.White else Color.White.copy(alpha = 0.22f),
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Light
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawerFolderRow(
    folder: DrawerFolder,
    expanded: Boolean,
    accent: Color,
    installedApps: List<InstalledAppEntry>,
    iconPack: String?,
    appRepository: AppRepository,
    anchorView: View,
    onToggle: () -> Unit,
    onLaunchApp: (String?, android.graphics.Rect?, View?) -> Unit,
    onPinApp: (InstalledAppEntry) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(3.dp))
                .background(if (expanded) Color.White.copy(alpha = 0.08f) else Color.Transparent)
                .clickable { onToggle() }
                .padding(vertical = 8.dp, horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(accent.copy(alpha = 0.22f), RoundedCornerShape(3.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Folder,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(14.dp))
            Text(
                text = "${folder.name} (${folder.components.size})",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, top = 4.dp, bottom = 6.dp)
            ) {
                folder.components.forEach { comp ->
                    val matched = installedApps.firstOrNull {
                        it.componentKey == comp || it.shortComponentKey == comp ||
                            it.packageName == comp.substringBefore('/')
                    }
                    val label = matched?.label ?: comp.substringBefore('/').substringAfterLast('.')
                    val bmp = remember(comp, iconPack) { appRepository.resolveIcon(comp, null) }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onLaunchApp(matched?.componentKey ?: comp, null, anchorView) }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (bmp != null) {
                            Image(bitmap = bmp, contentDescription = label, modifier = Modifier.size(28.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(text = label, color = Color.White.copy(alpha = 0.9f), fontSize = 14.sp, modifier = Modifier.weight(1f))
                        if (matched != null) {
                            Text(
                                text = "Pin",
                                color = accent,
                                fontSize = 12.sp,
                                modifier = Modifier
                                    .clickable { onPinApp(matched) }
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
