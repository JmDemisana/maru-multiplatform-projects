package io.maru.launcher.android

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Process
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import io.maru.launcher.core.InstalledAppEntry
import org.xmlpull.v1.XmlPullParser

/**
 * Fast LauncherApps repository with LRU bitmap cache and full Android Icon Pack support
 * (both global appfilter.xml mapping and Square Home "r:<pkg>:drawable/<name>" overrides).
 */
class AppRepository(private val context: Context) {

    private val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
    private val pm: PackageManager = context.packageManager

    private val iconCache = LruCache<String, ImageBitmap>(180)
    private var activeIconPack: String? = null
    private var iconPackMap: Map<String, String> = emptyMap()

    fun loadInstalledApps(): List<InstalledAppEntry> {
        val activities = runCatching {
            launcherApps.getActivityList(null, Process.myUserHandle())
        }.getOrDefault(emptyList())

        return activities
            .filter { it.componentName.packageName != context.packageName }
            .map { info ->
                InstalledAppEntry(
                    packageName = info.componentName.packageName,
                    className = info.componentName.className,
                    label = info.label?.toString()?.takeIf { it.isNotBlank() }
                        ?: info.componentName.packageName
                )
            }
            .sortedBy { it.label.lowercase() }
    }

    fun listInstalledIconPacks(): List<Pair<String, String>> {
        val themes = listOf(
            "org.adw.launcher.THEMES",
            "com.novalauncher.THEME",
            "com.gau.go.launcherex.theme"
        )
        val found = linkedMapOf<String, String>()
        for (action in themes) {
            val resolved = runCatching {
                pm.queryIntentActivities(Intent(action), PackageManager.MATCH_DEFAULT_ONLY)
            }.getOrDefault(emptyList())
            for (ri in resolved) {
                val pkg = ri.activityInfo?.packageName ?: continue
                if (pkg !in found) {
                    val label = ri.loadLabel(pm)?.toString() ?: pkg
                    found[pkg] = label
                }
            }
        }
        return found.entries.map { it.key to it.value }.sortedBy { it.second.lowercase() }
    }

    fun setIconPack(iconPackPackage: String?) {
        if (activeIconPack == iconPackPackage) return
        activeIconPack = iconPackPackage
        iconCache.evictAll()
        iconPackMap = if (iconPackPackage.isNullOrBlank()) {
            emptyMap()
        } else {
            parseIconPackAppFilter(iconPackPackage)
        }
    }

    fun resolveIcon(componentName: String?, iconRef: String? = null): ImageBitmap? {
        val cacheKey = "${activeIconPack.orEmpty()}|${iconRef.orEmpty()}|${componentName.orEmpty()}"
        iconCache.get(cacheKey)?.let { return it }

        val drawable: Drawable? =
            loadDirectIconRef(iconRef)
                ?: loadFromActiveIconPack(componentName)
                ?: loadSystemActivityIcon(componentName)

        val bmp = drawable?.let { drawableToBitmap(it, 144) }?.asImageBitmap()
        if (bmp != null) {
            iconCache.put(cacheKey, bmp)
        }
        return bmp
    }

    fun launchComponent(
        componentName: String?,
        sourceBounds: android.graphics.Rect? = null,
        anchorView: android.view.View? = null
    ): Boolean {
        if (componentName.isNullOrBlank()) return false
        val cn = parseComponentName(componentName) ?: return false

        // Launch IMMEDIATELY on frame 0 with Android's native clip-reveal / scale-up
        // transition anchored directly to the tapped tile bounds (zero artificial delay!).
        val optsBundle = if (anchorView != null && sourceBounds != null && sourceBounds.width() > 0) {
            runCatching {
                android.app.ActivityOptions.makeClipRevealAnimation(
                    anchorView,
                    sourceBounds.left,
                    sourceBounds.top,
                    sourceBounds.width(),
                    sourceBounds.height()
                ).toBundle()
            }.getOrNull()
        } else null

        // 1. Try exact LauncherApps startMainActivity with sourceBounds + native reveal transition
        val startedExact = runCatching {
            launcherApps.startMainActivity(cn, Process.myUserHandle(), sourceBounds, optsBundle)
            true
        }.getOrDefault(false)
        if (startedExact) return true

        // 2. Fallback: launch package's default launcher intent immediately
        val launchIntent = pm.getLaunchIntentForPackage(cn.packageName) ?: return false
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        return runCatching {
            if (optsBundle != null) {
                context.startActivity(launchIntent, optsBundle)
            } else {
                context.startActivity(launchIntent)
            }
            true
        }.getOrDefault(false)
    }

    fun resolveLabel(
        componentName: String?,
        explicitLabel: String?,
        customLabels: Map<String, String>,
        installedApps: List<InstalledAppEntry>
    ): String {
        if (!explicitLabel.isNullOrBlank()) return explicitLabel
        if (componentName.isNullOrBlank()) return ""
        customLabels[componentName]?.let { return it }

        val cn = parseComponentName(componentName)
        val exact = installedApps.firstOrNull {
            it.componentKey == componentName || it.shortComponentKey == componentName
        }
        if (exact != null) return exact.label

        if (cn != null) {
            installedApps.firstOrNull { it.packageName == cn.packageName }?.let { return it.label }
        }
        return cn?.packageName?.substringAfterLast('.')?.replaceFirstChar { it.uppercase() } ?: ""
    }

    private fun loadDirectIconRef(iconRef: String?): Drawable? {
        if (iconRef.isNullOrBlank() || !iconRef.startsWith("r:")) return null
        // Format: r:com.pashapuma.pix.material.dark:drawable/facebook_dym
        val body = iconRef.removePrefix("r:")
        val pkg = body.substringBefore(':', "")
        val resPart = body.substringAfter(':', "")
        val type = resPart.substringBefore('/', "drawable")
        val name = resPart.substringAfter('/', "")
        if (pkg.isBlank() || name.isBlank()) return null

        return runCatching {
            val res = pm.getResourcesForApplication(pkg)
            val id = res.getIdentifier(name, type, pkg)
            if (id != 0) res.getDrawable(id, null) else null
        }.getOrNull()
    }

    private fun loadFromActiveIconPack(componentName: String?): Drawable? {
        val pack = activeIconPack ?: return null
        if (componentName.isNullOrBlank() || iconPackMap.isEmpty()) return null
        val cn = parseComponentName(componentName) ?: return null
        val fullKey = "${cn.packageName}/${cn.className}"
        val drawableName = iconPackMap[fullKey] ?: iconPackMap[cn.packageName] ?: return null
        return runCatching {
            val res = pm.getResourcesForApplication(pack)
            val id = res.getIdentifier(drawableName, "drawable", pack)
            if (id != 0) res.getDrawable(id, null) else null
        }.getOrNull()
    }

    private fun loadSystemActivityIcon(componentName: String?): Drawable? {
        val cn = parseComponentName(componentName ?: return null) ?: return null
        return runCatching { pm.getActivityIcon(cn) }.getOrNull()
            ?: runCatching { pm.getApplicationIcon(cn.packageName) }.getOrNull()
    }

    private fun parseIconPackAppFilter(packPkg: String): Map<String, String> {
        val map = HashMap<String, String>(512)
        runCatching {
            val res = pm.getResourcesForApplication(packPkg)
            val xmlId = res.getIdentifier("appfilter", "xml", packPkg)
            if (xmlId != 0) {
                val parser = res.getXml(xmlId)
                var event = parser.eventType
                while (event != XmlPullParser.END_DOCUMENT) {
                    if (event == XmlPullParser.START_TAG && parser.name == "item") {
                        val comp = parser.getAttributeValue(null, "component")
                        val drawable = parser.getAttributeValue(null, "drawable")
                        if (!comp.isNullOrBlank() && !drawable.isNullOrBlank()) {
                            val inner = comp.removePrefix("ComponentInfo{").removeSuffix("}")
                            map[inner] = drawable
                            val pkg = inner.substringBefore('/')
                            if (pkg.isNotBlank() && pkg !in map) {
                                map[pkg] = drawable
                            }
                        }
                    }
                    event = parser.next()
                }
            }
        }
        return map
    }

    private fun drawableToBitmap(drawable: Drawable, sizePx: Int): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            val b = drawable.bitmap
            if (b.width <= sizePx * 2 && b.height <= sizePx * 2) return b
        }
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }

    companion object {
        fun parseComponentName(raw: String): ComponentName? {
            val clean = raw.trim()
            if (!clean.contains('/')) return null
            val pkg = clean.substringBefore('/')
            val clsRaw = clean.substringAfter('/')
            val cls = if (clsRaw.startsWith(".")) "$pkg$clsRaw" else clsRaw
            return ComponentName(pkg, cls)
        }
    }
}
