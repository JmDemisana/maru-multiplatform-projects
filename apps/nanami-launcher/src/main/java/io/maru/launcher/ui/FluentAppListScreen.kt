package io.maru.launcher.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.view.View
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Folder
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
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
 * Authentic Windows 10 Mobile App List:
 * - Razor-sharp 0dp architectural Windows 10 geometry (no rounded Android pills)
 * - Clean translucent backdrop over wallpaper parallax
 * - Square accent/glass app tiles + clean list typography (no cluttered trailing pin icons)
 * - Long-press any app for authentic Windows Phone flyout (Pin to Start / App info / Uninstall)
 * - Iconic Windows Phone lowercase/sharp letter squares + 4x7 Turnstile Alphabet Jump List
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FluentAppListScreen(
    config: LauncherConfig,
    installedApps: List<InstalledAppEntry>,
    appRepository: AppRepository,
    onLaunchApp: (String?, android.graphics.Rect?, View?) -> Unit,
    onPinApp: (InstalledAppEntry) -> Unit,
    onAddToDrawerFolder: (folderName: String, app: InstalledAppEntry) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val anchorView = LocalView.current
    val accent = Color(config.theme.accentColorHex)
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var query by remember { mutableStateOf("") }
    var showJumpGrid by remember { mutableStateOf(false) }
    var openDrawerFolderId by remember { mutableStateOf<String?>(null) }
    var contextMenuApp by remember { mutableStateOf<InstalledAppEntry?>(null) }
    var folderPickerApp by remember { mutableStateOf<InstalledAppEntry?>(null) }
    var newFolderName by remember { mutableStateOf("") }

    val visibleApps = remember(installedApps, config.hiddenComponents, query) {
        val base = installedApps.filterNot {
            it.componentKey in config.hiddenComponents || it.shortComponentKey in config.hiddenComponents
        }
        if (query.isBlank()) base
        else base.filter { it.label.contains(query, ignoreCase = true) }
    }

    val grouped = remember(visibleApps) {
        visibleApps.groupBy { app ->
            val first = app.label.firstOrNull()?.lowercaseChar() ?: '#'
            if (first in 'a'..'z') first.toString() else "#"
        }.toSortedMap(compareBy<String> { if (it == "#") "0" else it })
    }

    val availableLetters = remember(grouped) { grouped.keys }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.84f))
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 14.dp)) {
            // Sharp Windows 10 Mobile Search Box + Settings Gear
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .background(Color.White.copy(alpha = 0.08f))
                        .border(1.5.dp, Color.White.copy(alpha = 0.35f))
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        if (query.isEmpty()) {
                            Text(
                                text = "Search",
                                color = Color.White.copy(alpha = 0.50f),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Light
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Normal
                            ),
                            cursorBrush = SolidColor(accent),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (query.isNotEmpty()) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Clear",
                            tint = Color.White.copy(alpha = 0.8f),
                            modifier = Modifier
                                .size(18.dp)
                                .clickable { query = "" }
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.65f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(Modifier.width(6.dp))
                IconButton(onClick = onOpenSettings) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "Settings",
                        tint = Color.White.copy(alpha = 0.85f)
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                // Imported Drawer Folders
                if (query.isBlank() && config.drawerFolders.isNotEmpty()) {
                    items(config.drawerFolders, key = { "folder_${it.id}" }) { folder ->
                        WindowsPhoneDrawerFolderRow(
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
                            onLongPressApp = { contextMenuApp = it }
                        )
                    }
                    item(key = "folders_spacer") { Spacer(Modifier.height(10.dp)) }
                }

                // Authentic Windows 10 Mobile A-Z List
                grouped.forEach { (letter, appsInGroup) ->
                    item(key = "hdr_$letter") {
                        Box(
                            modifier = Modifier
                                .padding(top = 12.dp, bottom = 6.dp)
                                .size(40.dp)
                                .border(1.5.dp, accent)
                                .clickable { showJumpGrid = true }
                                .padding(start = 6.dp, bottom = 3.dp),
                            contentAlignment = Alignment.BottomStart
                        ) {
                            Text(
                                text = letter,
                                color = accent,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Light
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
                                .combinedClickable(
                                    onClick = { onLaunchApp(app.componentKey, null, anchorView) },
                                    onLongClick = { contextMenuApp = app }
                                )
                                .padding(vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Sharp Windows Phone 40dp square app tile badge
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .background(accent.copy(alpha = 0.22f))
                                    .border(0.75.dp, Color.White.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (iconBmp != null) {
                                    Image(
                                        bitmap = iconBmp,
                                        contentDescription = app.label,
                                        modifier = Modifier.size(30.dp)
                                    )
                                } else {
                                    Text(
                                        text = app.label.take(1).uppercase(),
                                        color = Color.White,
                                        fontWeight = FontWeight.Light,
                                        fontSize = 18.sp
                                    )
                                }
                            }
                            Spacer(Modifier.width(14.dp))
                            Text(
                                text = app.label,
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Light,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // Authentic Windows Phone Long-Press Flyout Menu (Pin to Start / App info / Uninstall)
        contextMenuApp?.let { app ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.65f))
                    .clickable { contextMenuApp = null },
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth(0.78f)
                        .background(Color(0xFF141414))
                        .border(1.5.dp, Color.White.copy(alpha = 0.28f))
                        .padding(vertical = 8.dp)
                ) {
                    Text(
                        text = app.label,
                        color = accent,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                    )
                    WindowsFlyoutItem("Pin to Start") {
                        onPinApp(app)
                        contextMenuApp = null
                    }
                    WindowsFlyoutItem("Add to App List folder") {
                        folderPickerApp = app
                        newFolderName = ""
                        contextMenuApp = null
                    }
                    WindowsFlyoutItem("App info") {
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                    data = Uri.parse("package:${app.packageName}")
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                            )
                        }
                        contextMenuApp = null
                    }
                    WindowsFlyoutItem("Uninstall") {
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_DELETE).apply {
                                    data = Uri.parse("package:${app.packageName}")
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                            )
                        }
                        contextMenuApp = null
                    }
                }
            }
        }

        // App List Folder Picker / Creator Dialog (sharp Windows 10 Fluent style)
        folderPickerApp?.let { app ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.72f))
                    .clickable { folderPickerApp = null },
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth(0.82f)
                        .background(Color(0xFF141414))
                        .border(1.5.dp, Color.White.copy(alpha = 0.28f))
                        .padding(16.dp)
                ) {
                    Text(
                        text = "Add ${app.label} to folder",
                        color = accent,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(10.dp))
                    config.drawerFolders.forEach { folder ->
                        WindowsFlyoutItem(folder.name) {
                            onAddToDrawerFolder(folder.name, app)
                            folderPickerApp = null
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(38.dp)
                            .background(Color.White.copy(alpha = 0.08f))
                            .border(1.dp, accent.copy(alpha = 0.7f))
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            if (newFolderName.isEmpty()) {
                                Text("New folder name...", color = Color.White.copy(alpha = 0.45f), fontSize = 14.sp)
                            }
                            BasicTextField(
                                value = newFolderName,
                                onValueChange = { newFolderName = it },
                                singleLine = true,
                                textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                                cursorBrush = SolidColor(accent),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Text(
                            text = "Create",
                            color = accent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clickable {
                                    if (newFolderName.isNotBlank()) {
                                        onAddToDrawerFolder(newFolderName, app)
                                        folderPickerApp = null
                                    }
                                }
                                .padding(horizontal = 6.dp)
                        )
                    }
                }
            }
        }

        // Iconic Windows 10 Mobile 4x7 Alphabet Jump List Overlay (crisp FluentDecelerate zoom)
        AnimatedVisibility(
            visible = showJumpGrid,
            enter = fadeIn(tween(170, easing = FluentDecelerate)) +
                scaleIn(tween(210, easing = FluentDecelerate), initialScale = 0.88f),
            exit = fadeOut(tween(130, easing = FluentAccelerate)) +
                scaleOut(tween(150, easing = FluentAccelerate), targetScale = 0.90f)
        ) {
            val allLetters = listOf("#") + ('a'..'z').map { it.toString() }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.95f))
                    .clickable { showJumpGrid = false }
                    .padding(horizontal = 24.dp, vertical = 32.dp),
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
                                .height(62.dp)
                                .background(if (enabled) accent else Color(0xFF1A1A1A))
                                .clickable(enabled = enabled) {
                                    showJumpGrid = false
                                    var targetIdx = if (query.isBlank() && config.drawerFolders.isNotEmpty()) {
                                        config.drawerFolders.size + 1
                                    } else 0
                                    for ((k, list) in grouped) {
                                        if (k == ch) break
                                        targetIdx += 1 + list.size
                                    }
                                    scope.launch { listState.scrollToItem(targetIdx) }
                                }
                                .padding(start = 10.dp, bottom = 6.dp),
                            contentAlignment = Alignment.BottomStart
                        ) {
                            Text(
                                text = ch,
                                color = if (enabled) Color.White else Color.White.copy(alpha = 0.25f),
                                fontSize = 26.sp,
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
private fun WindowsFlyoutItem(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 18.dp, vertical = 13.dp)
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 16.sp,
            fontWeight = FontWeight.Light
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WindowsPhoneDrawerFolderRow(
    folder: DrawerFolder,
    expanded: Boolean,
    accent: Color,
    installedApps: List<InstalledAppEntry>,
    iconPack: String?,
    appRepository: AppRepository,
    anchorView: View,
    onToggle: () -> Unit,
    onLaunchApp: (String?, android.graphics.Rect?, View?) -> Unit,
    onLongPressApp: (InstalledAppEntry) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggle() }
                .padding(vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(accent),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Folder,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.width(14.dp))
            Text(
                text = folder.name,
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Light
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, top = 4.dp, bottom = 8.dp)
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
                            .combinedClickable(
                                onClick = { onLaunchApp(matched?.componentKey ?: comp, null, anchorView) },
                                onLongClick = { if (matched != null) onLongPressApp(matched) }
                            )
                            .padding(vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .background(accent.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (bmp != null) {
                                Image(bitmap = bmp, contentDescription = label, modifier = Modifier.size(24.dp))
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = label,
                            color = Color.White.copy(alpha = 0.92f),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Light
                        )
                    }
                }
            }
        }
    }
}
