package io.maru.movies

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.KeyEvent
import androidx.annotation.OptIn
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService

/**
 * Activity-level media key bridge so Bluetooth earbuds, wired headset hooks
 * (KEYCODE_HEADSETHOOK), and hardware media keys still control playback even when
 * the player is minimized to the floating miniplayer or a sheet/dialog has focus.
 */
internal object ActiveMoviesMediaKeyBridge {
    @Volatile
    var handler: ((KeyEvent) -> Boolean)? = null

    fun dispatch(event: KeyEvent): Boolean {
        val current = handler ?: return false
        return when (event.keyCode) {
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
            KeyEvent.KEYCODE_HEADSETHOOK,
            KeyEvent.KEYCODE_MEDIA_PLAY,
            KeyEvent.KEYCODE_MEDIA_PAUSE,
            KeyEvent.KEYCODE_MEDIA_NEXT,
            KeyEvent.KEYCODE_MEDIA_PREVIOUS,
            KeyEvent.KEYCODE_MEDIA_FAST_FORWARD,
            KeyEvent.KEYCODE_MEDIA_REWIND,
            KeyEvent.KEYCODE_MEDIA_STOP -> {
                if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                    current(event)
                } else {
                    // Consume ACTION_UP too so Android does not route the release to another app.
                    true
                }
            }
            else -> false
        }
    }
}

/** Publishes the current player to Android SystemUI, lockscreen, and Bluetooth AVRCP earbuds. */
@OptIn(UnstableApi::class)
class MoviesPlaybackService : MediaSessionService() {
    override fun onCreate() {
        super.onCreate()
        instance = this
        activeSession?.let(::addSession)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = activeSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = activeSession?.player
        if (player == null || !player.playWhenReady || player.playbackState == Player.STATE_ENDED) {
            stopSelf()
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        sessions.forEach(::removeSession)
        super.onDestroy()
    }

    companion object {
        @Volatile
        private var activeSession: MediaSession? = null
        @Volatile
        private var instance: MoviesPlaybackService? = null
        private val stopHandler = Handler(Looper.getMainLooper())
        @Volatile
        private var pendingStop: Runnable? = null
        private const val STOP_DELAY_MS = 750L

        internal fun attach(context: Context, session: MediaSession): Boolean {
            pendingStop?.let { stopHandler.removeCallbacks(it) }
            pendingStop = null
            activeSession?.let { prev ->
                if (prev !== session) instance?.removeSession(prev)
            }
            activeSession = session
            val live = instance
            if (live != null) {
                live.addSession(session)
                return true
            }
            return runCatching {
                context.startService(Intent(context, MoviesPlaybackService::class.java)) != null
            }.onFailure { err ->
                Log.w("MoviesPlaybackService", "Could not bind MediaSessionService", err)
            }.getOrDefault(false)
        }

        internal fun detach(context: Context, session: MediaSession) {
            if (activeSession !== session) return
            instance?.removeSession(session)
            activeSession = null
            val appCtx = context.applicationContext
            pendingStop?.let { stopHandler.removeCallbacks(it) }
            val task = Runnable {
                if (activeSession == null) {
                    runCatching {
                        appCtx.stopService(Intent(appCtx, MoviesPlaybackService::class.java))
                    }
                }
            }
            pendingStop = task
            stopHandler.postDelayed(task, STOP_DELAY_MS)
        }
    }
}
