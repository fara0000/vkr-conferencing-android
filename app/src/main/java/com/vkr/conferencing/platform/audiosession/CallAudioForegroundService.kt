package com.vkr.conferencing.platform.audiosession

import android.app.Notification
import android.app.Service
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.vkr.conferencing.R
import com.vkr.conferencing.app.VKRConferencingApp

/**
 * Foreground service that holds the active call's audio route. Required for
 * sustained microphone access on Android 14+ — without this the system will
 * mute the call after a few seconds in the background.
 *
 * We use the explicit `phoneCall` foreground service type (declared in the
 * manifest) so the system allows full duplex audio while the user has the
 * screen off.
 */
class CallAudioForegroundService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notification: Notification = NotificationCompat.Builder(this, VKRConferencingApp.CHANNEL_ACTIVE_CALL)
            .setSmallIcon(android.R.drawable.sym_call_outgoing)
            .setContentTitle(getString(R.string.app_name))
            .setContentText("Call in progress")
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .build()
        startForeground(2, notification)
        return START_STICKY
    }
}
