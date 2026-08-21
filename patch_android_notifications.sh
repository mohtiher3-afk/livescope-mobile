#!/usr/bin/env bash
set -euo pipefail
ROOT="/home/ubuntu/livescope/android"
APP="$ROOT/app/src/main/java/com/livescope/app"

python3 - <<'PY'
from pathlib import Path
p = Path('/home/ubuntu/livescope/android/app/build.gradle.kts')
s = p.read_text()
s = s.replace('buildConfigField("String", "API_BASE_URL", "\\\"$apiBaseUrl\\\"")', 'buildConfigField("String", "API_BASE_URL", "\\\"$apiBaseUrl\\\"")\n        manifestPlaceholders["usesCleartextTraffic"] = "false"')
s = s.replace('debug {\n            applicationIdSuffix = ".debug"', 'debug {\n            manifestPlaceholders["usesCleartextTraffic"] = "true"\n            applicationIdSuffix = ".debug"')
s = s.replace('implementation(libs.timber)', 'implementation(libs.timber)\n    implementation("com.google.android.material:material:1.12.0")\n    implementation(platform("com.google.firebase:firebase-bom:33.7.0"))\n    implementation("com.google.firebase:firebase-messaging")')
p.write_text(s)

p = Path('/home/ubuntu/livescope/android/app/src/main/AndroidManifest.xml')
s = p.read_text().replace('android:icon="@mipmap/ic_launcher"', 'android:icon="@android:drawable/ic_media_play"')
s = s.replace('android:usesCleartextTraffic="true"', 'android:usesCleartextTraffic="${usesCleartextTraffic}"')
s = s.replace('        <activity', '        <service\n            android:name=".notifications.LiveScopeMessagingService"\n            android:exported="false">\n            <intent-filter>\n                <action android:name="com.google.firebase.MESSAGING_EVENT" />\n            </intent-filter>\n        </service>\n        <activity')
p.write_text(s)
PY

mkdir -p "$APP/notifications"
cat > "$APP/notifications/LiveScopeMessagingService.kt" <<'EOF_MESSAGING'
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
EOF_MESSAGING

cat > "$APP/notifications/NotificationMaintenanceWorker.kt" <<'EOF_WORKER'
package com.livescope.app.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import timber.log.Timber

/**
 * Reserved for non-network local maintenance such as pruning expired UI metadata. It intentionally
 * does not poll social platforms. Server-side scheduled checks, backoff, and provider quotas stay
 * on the backend where they can be governed centrally.
 */
class NotificationMaintenanceWorker(appContext: Context, parameters: WorkerParameters) : CoroutineWorker(appContext, parameters) {
    override suspend fun doWork(): Result {
        Timber.d("Notification maintenance completed")
        return Result.success()
    }
}
EOF_WORKER
