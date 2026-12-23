package io.maru.launcher.core

/**
 * Pure Kotlin Multiplatform data models for Nanami Launcher.
 * Zero Android dependencies so Desktop (Windows 11 Full Screen Start) can share 1:1.
 */
enum class TileKind {
    APP,
    FOLDER,
    WIDGET,
    STACK
}

data class LauncherTile(
    val id: String,
    val kind: TileKind,
    val col: Int,
    val row: Int,
    val colSpan: Int = 2,
    val rowSpan: Int = 2,
    val label: String? = null,
    val componentName: String? = null,
    val secondaryComponentName: String? = null,
    val iconRef: String? = null,
    val widgetProvider: String? = null,
    val boundWidgetId: Int = -1,
    val folderChildren: List<LauncherTile> = emptyList(),
    val stackItems: List<LauncherTile> = emptyList(),
    val showLabel: Boolean = true,
    val customTintHex: Long? = null
)

data class DrawerFolder(
    val id: String,
    val name: String,
    val components: List<String> = emptyList()
)

data class FluentThemeConfig(
    val gridColumns: Int = 6,
    val tileGapDp: Float = 5f,
    val tileScrimAlpha: Float = 0.24f,
    val wallpaperBlendEnabled: Boolean = true,
    val acrylicBlurDp: Float = 0f,
    val showRevealBorders: Boolean = true,
    val accentColorHex: Long = 0xFF38BDF8L,
    val hideStatusBar: Boolean = false,
    val tileCornerRadiusDp: Float = 2f,
    val iconPackPackage: String? = null,
    val customWallpaperPath: String? = null
)

data class LauncherConfig(
    val version: Int = 1,
    val theme: FluentThemeConfig = FluentThemeConfig(),
    val startTiles: List<LauncherTile> = emptyList(),
    val drawerFolders: List<DrawerFolder> = emptyList(),
    val customLabels: Map<String, String> = emptyMap(),
    val customIcons: Map<String, String> = emptyMap(),
    val hiddenComponents: Set<String> = emptySet()
)

data class InstalledAppEntry(
    val packageName: String,
    val className: String,
    val label: String
) {
    val componentKey: String get() = "$packageName/$className"
    val shortComponentKey: String
        get() = if (className.startsWith(packageName)) {
            "$packageName/${className.removePrefix(packageName)}"
        } else {
            componentKey
        }
}
