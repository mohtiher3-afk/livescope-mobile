package com.livescope.app.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.livescope.app.R
import timber.log.Timber

/**
 * Receives messages issued by the LiveScope backend after it has verified a subscribed public
 * account through an authorized provider. This service never contacts TikTok directly.
 */
class LiveScopeMessagingService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        // Send to the backend only through an authenticated, TLS-protected device registration API.
        // Deliberately not persisted in logs or Room. Device registration is enabled after Firebase setup.
        Timber.i("FCM token refreshed; registration is pending configured backend support")
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val username = message.data["username"] ?: "A saved creator"
        val title = message.data["title"] ?: "$username is LIVE"
        showLiveNotification(title, "A subscribed public account appears to be live.")
    }

    private fun showLiveNotification(title: String, body: String) {
        if (android.os.Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val manager = getSystemService(NotificationManager::class.java)
        val channelId = "live_alerts"
        manager.createNotificationChannel(NotificationChannel(channelId, "LIVE alerts", NotificationManager.IMPORTANCE_HIGH))
        val notification = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(android.R.drawable.presence_video_online)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        manager.notify(title.hashCode(), notification)
    }
}
