package io.maru.launcher.android

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class LiveTilePreview(
    val count: Int,
    val title: String?,
    val text: String?
)

/**
 * Lightweight NotificationListenerService powering Windows 10 Live Tile counts + notification previews.
 * All previews stay strictly in volatile RAM and clear automatically when notifications are dismissed.
 */
class NotificationBadgeService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        _isConnected.value = true
        refreshCounts()
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        _isConnected.value = false
        _badgeCounts.value = emptyMap()
        _livePreviews.value = emptyMap()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        refreshCounts()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        refreshCounts()
    }

    private fun refreshCounts() {
        val active = runCatching { activeNotifications }.getOrNull() ?: return
        val counts = mutableMapOf<String, Int>()
        val latest = mutableMapOf<String, Pair<String?, String?>>()

        for (sbn in active) {
            val n = sbn.notification ?: continue
            if ((n.flags and Notification.FLAG_ONGOING_EVENT) != 0) continue
            if ((n.flags and Notification.FLAG_GROUP_SUMMARY) != 0) continue
            val pkg = sbn.packageName ?: continue
            counts[pkg] = (counts[pkg] ?: 0) + 1

            if (pkg !in latest) {
                val extras = n.extras
                val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.takeIf { it.isNotBlank() }
                val text = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.takeIf { it.isNotBlank() }
                if (title != null || text != null) {
                    latest[pkg] = title to text
                }
            }
        }
        _badgeCounts.value = counts
        _livePreviews.value = counts.mapValues { (pkg, c) ->
            val pair = latest[pkg]
            LiveTilePreview(count = c, title = pair?.first, text = pair?.second)
        }
    }

    companion object {
        private val _badgeCounts = MutableStateFlow<Map<String, Int>>(emptyMap())
        val badgeCounts: StateFlow<Map<String, Int>> = _badgeCounts.asStateFlow()

        private val _livePreviews = MutableStateFlow<Map<String, LiveTilePreview>>(emptyMap())
        val livePreviews: StateFlow<Map<String, LiveTilePreview>> = _livePreviews.asStateFlow()

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()
    }
}
