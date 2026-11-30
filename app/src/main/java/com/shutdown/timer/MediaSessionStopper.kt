package com.shutdown.timer

import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Build
import android.provider.Settings

data class MediaStopResult(
    val accessGranted: Boolean,
    val activeSessions: Int = 0,
    val commandsSent: Int = 0
)

object MediaSessionStopper {
    fun hasAccess(context: Context): Boolean {
        val component = ComponentName(context, MediaControlService::class.java)
        return if (Build.VERSION.SDK_INT >= 27) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.isNotificationListenerAccessGranted(component)
        } else {
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ) ?: return false
            enabled.split(":").any { ComponentName.unflattenFromString(it) == component }
        }
    }

    fun stopActivePlayback(context: Context): MediaStopResult {
        if (!hasAccess(context)) return MediaStopResult(accessGranted = false)

        val sessionManager = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
        val controllers: List<MediaController> = try {
            sessionManager.getActiveSessions(ComponentName(context, MediaControlService::class.java))
        } catch (_: SecurityException) {
            return MediaStopResult(accessGranted = false)
        } catch (_: Exception) {
            return MediaStopResult(accessGranted = true)
        }

        var active = 0
        var sent = 0
        controllers.forEach { controller ->
            val state = controller.playbackState ?: return@forEach
            val isPlaying = state.state == PlaybackState.STATE_PLAYING ||
                state.state == PlaybackState.STATE_BUFFERING ||
                state.state == PlaybackState.STATE_CONNECTING
            if (!isPlaying) return@forEach

            active++
            try {
                val actions = state.actions
                when {
                    actions and PlaybackState.ACTION_STOP != 0L ->
                        controller.transportControls.stop()
                    actions and PlaybackState.ACTION_PAUSE != 0L ||
                        actions and PlaybackState.ACTION_PLAY_PAUSE != 0L ->
                        controller.transportControls.pause()
                    else -> return@forEach
                }
                sent++
            } catch (_: Exception) {
                // A media app may reject external transport commands.
            }
        }
        return MediaStopResult(accessGranted = true, activeSessions = active, commandsSent = sent)
    }
}
