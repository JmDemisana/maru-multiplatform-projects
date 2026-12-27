package io.maru.lastnotif

import android.service.notification.NotificationListenerService
import android.util.Log

/**
 * Registers Maru Audio as an Android NotificationListenerService so MediaSessionManager
 * can query active media sessions across Spotify, Apple Music, Cider, and other players.
 */
class LastNotifMediaListenerService : NotificationListenerService() {
    override fun onListenerConnected() {
        super.onListenerConnected()
        Log.d("LastNotifMediaListener", "Notification listener connected")
    }
}
