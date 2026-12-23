package io.maru.launcher.core

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.File
import java.io.InputStream
import java.util.zip.ZipInputStream

/**
 * Pure Kotlin importer for Square Home backups (.zip exports or backup directories).
 * Extracts:
 *  - Start screen tiles (layout/_initial) including 6-subcolumn half-width/height geometry
 *  - Tile groups / Start folders (T=7 -> layout/<groupId>)
 *  - Swipeable stacks / cubes (T=12 -> child apps & widgets)
 *  - App Drawer folders (folders/<id>)
 *  - Custom labels, icon overrides, hidden apps, icon pack package, and bundled wallpaper bytes
 */
object SquareHomeImporter {

    data class ImportResult(
        val config: LauncherConfig,
        val wallpaperBytes: ByteArray?,
        val importedTileCount: Int,
        val importedFolderCount: Int,
        val widgetProvidersFound: List<String>
    )

    fun importFromZip(inputStream: InputStream): ImportResult {
        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(inputStream).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    val normalized = normalizeZipPath(entry.name)
                    entries[normalized] = zis.readBytes()
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        return parseEntries(entries)
    }

    fun importFromDirectory(dir: File): ImportResult {
        val entries = mutableMapOf<String, ByteArray>()
        if (dir.isDirectory) {
            dir.walkTopDown().filter { it.isFile }.forEach { file ->
                val rel = file.relativeTo(dir).path.replace('\\', '/')
                entries[normalizeZipPath(rel)] = file.readBytes()
            }
        }
        return parseEntries(entries)
    }

    internal fun parseEntries(entries: Map<String, ByteArray>): ImportResult {
        val prefsJson = entries["prefs"]?.toString(Charsets.UTF_8)
        val labelsJson = entries["labels"]?.toString(Charsets.UTF_8)
        val iconsJson = entries["icons"]?.toString(Charsets.UTF_8)
        val hiddensJson = entries["hiddens"]?.toString(Charsets.UTF_8)
        val wallpaperBytes = entries["wallpaper"]

        val customLabels = parseStringMap(labelsJson)
        val customIcons = parseStringMap(iconsJson)
        val hiddenComponents = parseStringSet(hiddensJson)

        val groupLayouts = mutableMapOf<String, JsonArray>()
        for ((path, bytes) in entries) {
            if (path.startsWith("layout/")) {
                val id = path.removePrefix("layout/")
                runCatching {
                    val el = JsonParser.parseString(bytes.toString(Charsets.UTF_8))
                    if (el.isJsonArray) groupLayouts[id] = el.asJsonArray
                }
            }
        }

        val drawerFolders = mutableListOf<DrawerFolder>()
        for ((path, bytes) in entries) {
            if (path.startsWith("folders/")) {
                val id = path.removePrefix("folders/")
                runCatching {
                    val obj = JsonParser.parseString(bytes.toString(Charsets.UTF_8)).asJsonObject
                    val name = obj.get("l")?.asString?.takeIf { it.isNotBlank() } ?: "Folder"
                    val items = obj.getAsJsonArray("i")?.mapNotNull {
                        it.takeIf { e -> e.isJsonPrimitive }?.asString
                    } ?: emptyList()
                    if (items.isNotEmpty()) {
                        drawerFolders.add(DrawerFolder(id = id, name = name, components = items))
                    }
                }
            }
        }
        drawerFolders.sortBy { it.name.lowercase() }

        val widgetProviders = mutableListOf<String>()
        val detectedIconPacks = mutableListOf<String>()
        customIcons.values.forEach { extractIconPackPackage(it)?.let(detectedIconPacks::add) }

        val initialArray = groupLayouts["_initial"] ?: JsonArray()
        val rawPlacements = mutableListOf<Pair<LauncherTile, GridPackingEngine.RawTilePlacement>>()
        for (idx in 0 until initialArray.size()) {
            val el = initialArray.get(idx)
            if (!el.isJsonObject) continue
            val obj = el.asJsonObject
            val parsed = parseTileObject(
                obj = obj,
                fallbackOrder = idx,
                groupLayouts = groupLayouts,
                widgetProviders = widgetProviders,
                detectedIconPacks = detectedIconPacks
            )
            if (parsed != null) {
                rawPlacements.add(parsed)
            }
        }

        val packedStartTiles = GridPackingEngine.packTiles(rawPlacements, gridColumns = 6)

        val prefsObj = runCatching {
            prefsJson?.let { JsonParser.parseString(it).asJsonObject }
        }.getOrNull()

        val hideStatus = prefsObj?.get("hideStatus")?.asBoolean ?: false
        val hideNavi = prefsObj?.get("hideNavi")?.asBoolean ?: false
        val tileSpacingPct = prefsObj?.get("tileSpacing")?.asInt ?: 100
        val gapDp = ((tileSpacingPct / 100f) * 5f).coerceIn(2f, 12f)
        val iconPack = detectedIconPacks
            .groupingBy { it }
            .eachCount()
            .maxByOrNull { it.value }
            ?.key

        val theme = FluentThemeConfig(
            gridColumns = 6,
            tileGapDp = gapDp,
            tileScrimAlpha = 0.08f,
            wallpaperBlendEnabled = true,
            acrylicBlurDp = 0f,
            showRevealBorders = true,
            liveTileNotifications = true,
            hideStatusBar = hideStatus,
            hideNavBar = hideNavi,
            tileCornerRadiusDp = 0f,
            animationStyle = StartAnimationStyle.TURNSTILE,
            iconPackPackage = iconPack
        )

        val config = LauncherConfig(
            version = 1,
            theme = theme,
            startTiles = packedStartTiles,
            drawerFolders = drawerFolders,
            customLabels = customLabels,
            customIcons = customIcons,
            hiddenComponents = hiddenComponents
        )

        return ImportResult(
            config = config,
            wallpaperBytes = wallpaperBytes,
            importedTileCount = packedStartTiles.size,
            importedFolderCount = drawerFolders.size,
            widgetProvidersFound = widgetProviders.distinct()
        )
    }

    private fun parseTileObject(
        obj: JsonObject,
        fallbackOrder: Int,
        groupLayouts: Map<String, JsonArray>,
        widgetProviders: MutableList<String>,
        detectedIconPacks: MutableList<String>
    ): Pair<LauncherTile, GridPackingEngine.RawTilePlacement>? {
        val id = obj.get("I")?.asString ?: "tile_$fallbackOrder"
        val type = obj.get("T")?.asInt ?: 0
        val label = obj.get("l")?.asString?.takeIf { it.isNotBlank() }
        val iconRef = obj.get("i")?.asString?.takeIf { it.isNotBlank() }
        iconRef?.let { extractIconPackPackage(it)?.let(detectedIconPacks::add) }

        val placement = parsePortraitPlacement(obj.getAsJsonObject("Lp"), fallbackOrder)
        val compact = placement.colSpan == 1 || placement.rowSpan == 1

        return when (type) {
            // Standard App / Shortcut Tile
            0 -> {
                val component = extractComponentFromTarget(obj.get("t"))
                val secondary = extractComponentFromTarget(obj.get("t1"))
                if (component == null) return null
                LauncherTile(
                    id = id,
                    kind = TileKind.APP,
                    col = placement.preferredCol,
                    row = 0,
                    colSpan = placement.colSpan,
                    rowSpan = placement.rowSpan,
                    label = label,
                    componentName = component,
                    secondaryComponentName = secondary,
                    iconRef = iconRef,
                    showLabel = !compact
                ) to placement
            }
            // Widget Tile
            1 -> {
                val provider = obj.get("p")?.asString?.takeIf { it.isNotBlank() } ?: return null
                widgetProviders.add(provider)
                LauncherTile(
                    id = id,
                    kind = TileKind.WIDGET,
                    col = placement.preferredCol,
                    row = 0,
                    colSpan = placement.colSpan,
                    rowSpan = placement.rowSpan,
                    label = label ?: provider.substringAfterLast('.').removeSuffix("Widget"),
                    widgetProvider = provider,
                    showLabel = false
                ) to placement
            }
            // Tile Group / Inline Start Folder
            7 -> {
                val groupId = obj.get("id")?.asString
                val childArray = groupId?.let { groupLayouts[it] } ?: JsonArray()
                val rawChildren = mutableListOf<Pair<LauncherTile, GridPackingEngine.RawTilePlacement>>()
                for (cIdx in 0 until childArray.size()) {
                    val cEl = childArray.get(cIdx)
                    if (!cEl.isJsonObject) continue
                    parseTileObject(
                        obj = cEl.asJsonObject,
                        fallbackOrder = cIdx,
                        groupLayouts = groupLayouts,
                        widgetProviders = widgetProviders,
                        detectedIconPacks = detectedIconPacks
                    )?.let(rawChildren::add)
                }
                val packedChildren = GridPackingEngine.packTiles(rawChildren, gridColumns = 6)
                LauncherTile(
                    id = id,
                    kind = TileKind.FOLDER,
                    col = placement.preferredCol,
                    row = 0,
                    colSpan = placement.colSpan,
                    rowSpan = placement.rowSpan,
                    label = label,
                    iconRef = iconRef,
                    folderChildren = packedChildren,
                    showLabel = !compact || label != null
                ) to placement
            }
            // Swipeable Stack / Cube (apps or widgets)
            12 -> {
                val stackArr = obj.get("t")?.takeIf { it.isJsonArray }?.asJsonArray ?: return null
                val stackChildren = mutableListOf<LauncherTile>()
                for (sIdx in 0 until stackArr.size()) {
                    val sEl = stackArr.get(sIdx)
                    if (!sEl.isJsonObject) continue
                    parseTileObject(
                        obj = sEl.asJsonObject,
                        fallbackOrder = sIdx,
                        groupLayouts = groupLayouts,
                        widgetProviders = widgetProviders,
                        detectedIconPacks = detectedIconPacks
                    )?.first?.let(stackChildren::add)
                }
                if (stackChildren.isEmpty()) return null
                LauncherTile(
                    id = id,
                    kind = TileKind.STACK,
                    col = placement.preferredCol,
                    row = 0,
                    colSpan = placement.colSpan,
                    rowSpan = placement.rowSpan,
                    label = label,
                    stackItems = stackChildren,
                    showLabel = !compact
                ) to placement
            }
            else -> null
        }
    }

    private fun parsePortraitPlacement(
        lpObj: JsonObject?,
        fallbackOrder: Int
    ): GridPackingEngine.RawTilePlacement {
        val colObj = lpObj?.getAsJsonObject("3")
            ?: lpObj?.entrySet()?.firstOrNull()?.value?.takeIf { it.isJsonObject }?.asJsonObject

        val order = colObj?.get("O")?.asInt ?: fallbackOrder
        val baseX = colObj?.get("X")?.asInt ?: 0
        val baseW = colObj?.get("W")?.asInt ?: 1
        val baseH = colObj?.get("H")?.asInt ?: 1
        val halfPos = colObj?.get("HP")?.asBoolean ?: false
        val halfW = colObj?.get("HW")?.asBoolean ?: false
        val halfH = colObj?.get("HH")?.asBoolean ?: false

        val subCol = baseX * 2 + if (halfPos) 1 else 0
        val subW = if (halfW) 1 else baseW * 2
        val subH = if (halfH) 1 else baseH * 2

        return GridPackingEngine.RawTilePlacement(
            order = order,
            preferredCol = subCol,
            colSpan = subW,
            rowSpan = subH
        )
    }

    private fun extractComponentFromTarget(targetEl: JsonElement?): String? {
        if (targetEl == null || targetEl.isJsonNull) return null
        val obj = when {
            targetEl.isJsonObject -> targetEl.asJsonObject
            targetEl.isJsonPrimitive && targetEl.asJsonPrimitive.isString -> {
                runCatching { JsonParser.parseString(targetEl.asString).asJsonObject }.getOrNull()
            }
            else -> null
        } ?: return null
        return obj.get("c")?.asString?.takeIf { it.isNotBlank() }
    }

    fun extractIconPackPackage(iconRef: String): String? {
        if (!iconRef.startsWith("r:")) return null
        val body = iconRef.removePrefix("r:")
        return body.substringBefore(':', missingDelimiterValue = "").takeIf { it.isNotBlank() }
    }

    private fun parseStringMap(raw: String?): Map<String, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JsonParser.parseString(raw).asJsonObject
            buildMap {
                for ((k, v) in obj.entrySet()) {
                    if (v.isJsonPrimitive) put(k, v.asString)
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun parseStringSet(raw: String?): Set<String> {
        if (raw.isNullOrBlank()) return emptySet()
        return runCatching {
            val el = JsonParser.parseString(raw)
            when {
                el.isJsonArray -> el.asJsonArray.mapNotNull {
                    it.takeIf { e -> e.isJsonPrimitive }?.asString
                }.toSet()
                el.isJsonObject -> el.asJsonObject.keySet().toSet()
                else -> emptySet()
            }
        }.getOrDefault(emptySet())
    }

    private fun normalizeZipPath(raw: String): String {
        val clean = raw.replace('\\', '/').trimStart('/')
        val parts = clean.split('/')
        // Strip leading hidden/dated backup folder like ".backup_261223/" if present
        return if (parts.size >= 2 && (parts[0].startsWith(".backup") || parts[0].startsWith("backup"))) {
            parts.drop(1).joinToString("/")
        } else {
            clean
        }
    }
}
