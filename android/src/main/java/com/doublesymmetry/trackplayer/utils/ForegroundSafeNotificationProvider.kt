package com.doublesymmetry.trackplayer.utils

import android.app.ForegroundServiceStartNotAllowedException
import android.os.Build
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaNotification
import androidx.media3.session.MediaSession
import com.google.common.collect.ImmutableList
import timber.log.Timber

/**
 * Media3 1.8.0 only catches ForegroundServiceStartNotAllowedException on the synchronous
 * notification path. When artwork loads asynchronously, the provider callback runs
 * MediaNotificationManager.startForeground() unguarded and crashes the app if it is in the
 * background on Android 12+. This wrapper catches that exception, matching the upstream fix
 * in Media3 1.11.0 (https://github.com/androidx/media/issues/3270).
 *
 * The callback runs inline because MediaNotificationManager executes it via
 * Util.postOrRun on the main looper, which is also the session player's looper.
 */
@OptIn(UnstableApi::class)
class ForegroundSafeNotificationProvider(
    private val delegate: MediaNotification.Provider
) : MediaNotification.Provider {

    override fun createNotification(
        mediaSession: MediaSession,
        mediaButtonPreferences: ImmutableList<CommandButton>,
        actionFactory: MediaNotification.ActionFactory,
        onNotificationChangedCallback: MediaNotification.Provider.Callback
    ): MediaNotification {
        return delegate.createNotification(
            mediaSession,
            mediaButtonPreferences,
            actionFactory
        ) { notification ->
            try {
                onNotificationChangedCallback.onNotificationChanged(notification)
            } catch (e: IllegalStateException) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    e is ForegroundServiceStartNotAllowedException
                ) {
                    Timber.w(e, "Failed to start foreground after async notification update")
                } else {
                    throw e
                }
            }
        }
    }

    override fun handleCustomCommand(
        session: MediaSession,
        action: String,
        extras: Bundle
    ): Boolean = delegate.handleCustomCommand(session, action, extras)
}
