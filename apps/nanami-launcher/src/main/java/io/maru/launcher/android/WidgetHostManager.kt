package io.maru.launcher.android

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent

/**
 * Manages Android AppWidgetHost bindings for embedded Start tiles and widget stacks.
 */
class WidgetHostManager(private val context: Context) {

    companion object {
        const val HOST_ID = 0x4E414D49 // "NAMI"
    }

    val appWidgetManager: AppWidgetManager = AppWidgetManager.getInstance(context)
    val appWidgetHost: AppWidgetHost = AppWidgetHost(context.applicationContext, HOST_ID)

    fun startListening() {
        runCatching { appWidgetHost.startListening() }
    }

    fun stopListening() {
        runCatching { appWidgetHost.stopListening() }
    }

    fun allocateWidgetId(): Int = appWidgetHost.allocateAppWidgetId()

    fun deleteWidgetId(appWidgetId: Int) {
        if (appWidgetId >= 0) {
            runCatching { appWidgetHost.deleteAppWidgetId(appWidgetId) }
        }
    }

    fun findProviderInfo(providerString: String?): AppWidgetProviderInfo? {
        if (providerString.isNullOrBlank()) return null
        val cn = AppRepository.parseComponentName(providerString) ?: return null
        return appWidgetManager.installedProviders.firstOrNull {
            it.provider == cn ||
                (it.provider.packageName == cn.packageName && it.provider.shortClassName == cn.shortClassName)
        }
    }

    /**
     * Attempts immediate silent bind; if Android requires user permission, returns an Intent
     * for ACTION_APPWIDGET_BIND so the Activity can launch the system one-tap bind dialog.
     */
    fun tryBindOrCreateIntent(appWidgetId: Int, provider: ComponentName): Intent? {
        val bound = runCatching {
            appWidgetManager.bindAppWidgetIdIfAllowed(appWidgetId, provider)
        }.getOrDefault(false)
        if (bound) return null

        return Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, provider)
        }
    }

    fun createHostView(appWidgetId: Int): AppWidgetHostView? {
        if (appWidgetId < 0) return null
        val info = appWidgetManager.getAppWidgetInfo(appWidgetId) ?: return null
        return runCatching {
            appWidgetHost.createView(context, appWidgetId, info).apply {
                setAppWidget(appWidgetId, info)
            }
        }.getOrNull()
    }
}
