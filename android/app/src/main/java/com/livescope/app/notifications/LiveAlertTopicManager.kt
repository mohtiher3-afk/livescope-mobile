package com.livescope.app.notifications

import com.google.firebase.messaging.FirebaseMessaging
import timber.log.Timber
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LiveAlertTopicManager @Inject constructor() {
    fun setSubscribed(username: String, subscribed: Boolean) {
        val topic = topicFor(username)
        val task = if (subscribed) {
            FirebaseMessaging.getInstance().subscribeToTopic(topic)
        } else {
            FirebaseMessaging.getInstance().unsubscribeFromTopic(topic)
        }
        task.addOnFailureListener { error ->
            Timber.w(error, "Unable to update LIVE alert subscription")
        }
    }

    companion object {
        fun topicFor(username: String): String {
            val normalized = username
                .trim()
                .removePrefix("@")
                .lowercase(Locale.ROOT)
                .replace(Regex("[^a-zA-Z0-9_.~%-]"), "_")
            return "livescope_live_$normalized"
        }
    }
}
