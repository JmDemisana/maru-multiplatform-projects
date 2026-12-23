package io.maru.launcher.android

import android.app.Application
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Environment
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.maru.launcher.core.FluentThemeConfig
import io.maru.launcher.core.GridPackingEngine
import io.maru.launcher.core.InstalledAppEntry
import io.maru.launcher.core.LauncherConfig
import io.maru.launcher.core.LauncherJsonStore
import io.maru.launcher.core.LauncherTile
import io.maru.launcher.core.SquareHomeImporter
import io.maru.launcher.core.TileKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

data class LauncherUiState(
    val config: LauncherConfig = LauncherConfig(),
    val installedApps: List<InstalledAppEntry> = emptyList(),
    val iconPacks: List<Pair<String, String>> = emptyList(),
    val wallpaperBitmap: ImageBitmap? = null,
    val expandedFolderId: String? = null,
    val statusBanner: String? = null,
    val isLoading: Boolean = true
)

class LauncherViewModel(application: Application) : AndroidViewModel(application) {

    private val ctx = application.applicationContext
    val appRepository = AppRepository(ctx)
    val widgetHostManager = WidgetHostManager(ctx)

    private val configFile = File(ctx.filesDir, "nanami_launcher_config.json")
    private val wallpaperFile = File(ctx.filesDir, "nanami_wallpaper.jpg")

    private val _uiState = MutableStateFlow(LauncherUiState())
    val uiState: StateFlow<LauncherUiState> = _uiState.asStateFlow()

    init {
        loadInitialState()
    }

    private fun loadInitialState() {
        viewModelScope.launch(Dispatchers.IO) {
            val apps = appRepository.loadInstalledApps()
            val iconPacks = appRepository.listInstalledIconPacks()
            var config = LauncherJsonStore.loadFromFile(configFile)

            if (config == null || config.startTiles.isEmpty()) {
                config = buildDefaultStarterConfig(apps)
                LauncherJsonStore.saveToFile(configFile, config)
            }

            appRepository.setIconPack(config.theme.iconPackPackage)
            val wp = loadSavedWallpaper(config.theme.customWallpaperPath)

            _uiState.value = LauncherUiState(
                config = config,
                installedApps = apps,
                iconPacks = iconPacks,
                wallpaperBitmap = wp,
                isLoading = false
            )
        }
    }

    fun refreshInstalledApps() {
        viewModelScope.launch(Dispatchers.IO) {
            val apps = appRepository.loadInstalledApps()
            val packs = appRepository.listInstalledIconPacks()
            _uiState.value = _uiState.value.copy(installedApps = apps, iconPacks = packs)
        }
    }

    fun toggleInlineFolder(folderId: String) {
        val current = _uiState.value.expandedFolderId
        _uiState.value = _uiState.value.copy(
            expandedFolderId = if (current == folderId) null else folderId
        )
    }

    fun closeInlineFolder() {
        if (_uiState.value.expandedFolderId != null) {
            _uiState.value = _uiState.value.copy(expandedFolderId = null)
        }
    }

    fun launchApp(
        componentName: String?,
        sourceBounds: android.graphics.Rect? = null,
        anchorView: android.view.View? = null
    ) {
        appRepository.launchComponent(componentName, sourceBounds, anchorView)
    }

    fun pinAppToStart(app: InstalledAppEntry) {
        val current = _uiState.value.config
        val (col, row) = GridPackingEngine.findNextFreeSlot(current.startTiles, 2, 2, current.theme.gridColumns)
        val newTile = LauncherTile(
            id = "tile_${UUID.randomUUID().toString().take(8)}",
            kind = TileKind.APP,
            col = col,
            row = row,
            colSpan = 2,
            rowSpan = 2,
            componentName = app.componentKey,
            showLabel = true
        )
        updateConfig(current.copy(startTiles = current.startTiles + newTile))
        showBanner("Pinned ${app.label} to Start")
    }

    fun addAppToDrawerFolder(folderName: String, app: InstalledAppEntry) {
        val cleanName = folderName.trim().takeIf { it.isNotBlank() } ?: return
        val current = _uiState.value.config
        val existing = current.drawerFolders.firstOrNull { it.name.equals(cleanName, ignoreCase = true) }
        val updatedFolders = if (existing != null) {
            current.drawerFolders.map { f ->
                if (f.id == existing.id && app.componentKey !in f.components) {
                    f.copy(components = f.components + app.componentKey)
                } else f
            }
        } else {
            current.drawerFolders + io.maru.launcher.core.DrawerFolder(
                id = "df_${UUID.randomUUID().toString().take(8)}",
                name = cleanName,
                components = listOf(app.componentKey)
            )
        }.sortedBy { it.name.lowercase() }
        updateConfig(current.copy(drawerFolders = updatedFolders))
        showBanner("Added ${app.label} to $cleanName")
    }

    fun removeAppFromDrawerFolder(folderId: String, componentKey: String) {
        val current = _uiState.value.config
        val updated = current.drawerFolders.mapNotNull { f ->
            if (f.id == folderId) {
                val rem = f.components.filterNot { it == componentKey }
                if (rem.isEmpty()) null else f.copy(components = rem)
            } else f
        }
        updateConfig(current.copy(drawerFolders = updated))
    }

    fun unpinTile(tileId: String) {
        val current = _uiState.value.config
        val target = current.startTiles.firstOrNull { it.id == tileId }
        if (target != null && target.boundWidgetId >= 0) {
            widgetHostManager.deleteWidgetId(target.boundWidgetId)
        }
        val remaining = current.startTiles.filterNot { it.id == tileId }
        updateConfig(current.copy(startTiles = remaining))
        if (_uiState.value.expandedFolderId == tileId) {
            closeInlineFolder()
        }
    }

    fun resizeTile(tileId: String, colSpan: Int, rowSpan: Int) {
        val current = _uiState.value.config
        val repacked = GridPackingEngine.repackAfterResize(
            tiles = current.startTiles,
            resizedTileId = tileId,
            newColSpan = colSpan,
            newRowSpan = rowSpan,
            gridColumns = current.theme.gridColumns
        ).map { tile ->
            if (tile.id == tileId) {
                tile.copy(showLabel = colSpan >= 2 && rowSpan >= 2)
            } else tile
        }
        updateConfig(current.copy(startTiles = repacked))
    }

    fun renameTile(tileId: String, newLabel: String?) {
        val current = _uiState.value.config
        val updated = current.startTiles.map { tile ->
            if (tile.id == tileId) tile.copy(label = newLabel?.takeIf { it.isNotBlank() }) else tile
        }
        updateConfig(current.copy(startTiles = updated))
    }

    fun attachBoundWidget(parentTileId: String, childWidgetId: String?, appWidgetId: Int) {
        val current = _uiState.value.config
        val updated = current.startTiles.map { tile ->
            when {
                tile.id == parentTileId && childWidgetId == null -> {
                    tile.copy(boundWidgetId = appWidgetId)
                }
                tile.id == parentTileId && childWidgetId != null -> {
                    tile.copy(
                        stackItems = tile.stackItems.map { child ->
                            if (child.id == childWidgetId) child.copy(boundWidgetId = appWidgetId) else child
                        }
                    )
                }
                else -> tile
            }
        }
        updateConfig(current.copy(startTiles = updated))
        showBanner("Widget bound to Start tile")
    }

    fun updateTheme(transform: (FluentThemeConfig) -> FluentThemeConfig) {
        val current = _uiState.value.config
        val nextTheme = transform(current.theme)
        if (nextTheme.iconPackPackage != current.theme.iconPackPackage) {
            appRepository.setIconPack(nextTheme.iconPackPackage)
        }
        updateConfig(current.copy(theme = nextTheme))
    }

    fun setCustomWallpaperFromUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val saved = runCatching {
                ctx.contentResolver.openInputStream(uri)?.use { input ->
                    wallpaperFile.outputStream().use { out -> input.copyTo(out) }
                }
                wallpaperFile.exists()
            }.getOrDefault(false)

            if (saved) {
                val bmp = loadSavedWallpaper(wallpaperFile.absolutePath)
                updateConfig(
                    _uiState.value.config.copy(
                        theme = _uiState.value.config.theme.copy(
                            customWallpaperPath = wallpaperFile.absolutePath,
                            wallpaperBlendEnabled = true
                        )
                    )
                )
                _uiState.value = _uiState.value.copy(wallpaperBitmap = bmp)
                showBanner("Wallpaper updated")
            }
        }
    }

    fun importSquareHomeZip(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val result = runCatching {
                ctx.contentResolver.openInputStream(uri)?.use { stream ->
                    SquareHomeImporter.importFromZip(stream)
                }
            }.getOrNull()

            if (result == null || result.importedTileCount == 0) {
                showBanner("Could not read Square Home backup zip")
                return@launch
            }
            applySquareHomeImport(result)
        }
    }

    /**
     * Auto-discovers the latest Square Home backup zip or directory in Downloads or Square Home data if accessible.
     */
    fun tryAutoImportSquareHome() {
        viewModelScope.launch(Dispatchers.IO) {
            val candidates = mutableListOf<File>()
            val ext = Environment.getExternalStorageDirectory()
            val sqhBackups = File(ext, "Android/data/com.ss.squarehome2/files/backups")
            if (sqhBackups.isDirectory) {
                sqhBackups.listFiles()?.sortedByDescending { it.lastModified() }?.let(candidates::addAll)
            }
            val downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            if (downloads.isDirectory) {
                downloads.listFiles { f ->
                    f.isFile && f.name.endsWith(".zip", ignoreCase = true) &&
                        (f.name.contains("backup", ignoreCase = true) || f.name.contains("square", ignoreCase = true))
                }?.sortedByDescending { it.lastModified() }?.let(candidates::addAll)
            }

            for (candidate in candidates) {
                val res = runCatching {
                    if (candidate.isDirectory) {
                        SquareHomeImporter.importFromDirectory(candidate)
                    } else {
                        candidate.inputStream().use { SquareHomeImporter.importFromZip(it) }
                    }
                }.getOrNull()
                if (res != null && res.importedTileCount > 0) {
                    applySquareHomeImport(res)
                    return@launch
                }
            }
            showBanner("Tap Import Zip to pick your Square Home backup file")
        }
    }

    private fun applySquareHomeImport(result: SquareHomeImporter.ImportResult) {
        var wpPath = _uiState.value.config.theme.customWallpaperPath
        var wpBmp = _uiState.value.wallpaperBitmap

        if (result.wallpaperBytes != null && result.wallpaperBytes.isNotEmpty()) {
            runCatching {
                wallpaperFile.writeBytes(result.wallpaperBytes)
                wpPath = wallpaperFile.absolutePath
                wpBmp = loadSavedWallpaper(wpPath)
            }
        }

        val finalConfig = result.config.copy(
            theme = result.config.theme.copy(customWallpaperPath = wpPath)
        )
        appRepository.setIconPack(finalConfig.theme.iconPackPackage)
        updateConfig(finalConfig)
        _uiState.value = _uiState.value.copy(
            wallpaperBitmap = wpBmp,
            expandedFolderId = null
        )
        showBanner(
            "Imported ${result.importedTileCount} tiles & ${result.importedFolderCount} folders from Square Home!"
        )
    }

    fun exportNanamiConfigJson(): String = LauncherJsonStore.toJson(_uiState.value.config)

    fun importNanamiConfigJson(json: String) {
        val parsed = LauncherJsonStore.fromJson(json)
        if (parsed != null) {
            appRepository.setIconPack(parsed.theme.iconPackPackage)
            updateConfig(parsed)
            showBanner("Restored Nanami Launcher layout")
        } else {
            showBanner("Invalid Nanami layout JSON")
        }
    }

    fun clearBanner() {
        _uiState.value = _uiState.value.copy(statusBanner = null)
    }

    private fun showBanner(msg: String) {
        _uiState.value = _uiState.value.copy(statusBanner = msg)
    }

    private fun updateConfig(newConfig: LauncherConfig) {
        _uiState.value = _uiState.value.copy(config = newConfig)
        viewModelScope.launch(Dispatchers.IO) {
            LauncherJsonStore.saveToFile(configFile, newConfig)
        }
    }

    private fun loadSavedWallpaper(path: String?): ImageBitmap? {
        val file = path?.let(::File)?.takeIf { it.exists() }
            ?: wallpaperFile.takeIf { it.exists() }
            ?: return null
        return runCatching {
            val opts = BitmapFactory.Options().apply { inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888 }
            BitmapFactory.decodeFile(file.absolutePath, opts)?.asImageBitmap()
        }.getOrNull()
    }

    private fun buildDefaultStarterConfig(apps: List<InstalledAppEntry>): LauncherConfig {
        val featured = apps.take(12)
        val raw = featured.mapIndexed { idx, app ->
            val col = (idx % 3) * 2
            val tile = LauncherTile(
                id = "starter_$idx",
                kind = TileKind.APP,
                col = col,
                row = 0,
                colSpan = 2,
                rowSpan = 2,
                componentName = app.componentKey,
                showLabel = true
            )
            tile to GridPackingEngine.RawTilePlacement(idx, col, 2, 2)
        }
        return LauncherConfig(
            version = 1,
            theme = FluentThemeConfig(),
            startTiles = GridPackingEngine.packTiles(raw, gridColumns = 6)
        )
    }
}
