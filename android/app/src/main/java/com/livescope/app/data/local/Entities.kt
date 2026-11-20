package com.livescope.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "favorite_accounts")
data class FavoriteAccountEntity(
    @PrimaryKey val username: String,
    val displayName: String?,
    val profileImage: String?,
    val lastKnownLiveStatus: Boolean,
    val lastCheckedAtEpochMs: Long,
    val notificationsEnabled: Boolean
)

@Entity(tableName = "search_history")
data class SearchHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val username: String,
    val displayName: String?,
    val lastKnownLiveStatus: Boolean,
    val lastCheckedAtEpochMs: Long
)

@Entity(tableName = "notification_preferences")
data class NotificationPreferenceEntity(
    @PrimaryKey val username: String,
    val enabled: Boolean,
    val updatedAtEpochMs: Long
)

@Entity(tableName = "screen_recordings")
data class RecordingEntity(
    @PrimaryKey val id: String,
    val fileUri: String,
    val displayName: String,
    val createdAtEpochMs: Long,
    val durationMs: Long,
    val sizeBytes: Long,
    val includeMicrophone: Boolean,
    val uploadState: String,
    val telegramChatId: String? = null,
    val telegramMessageId: Long? = null,
    val errorMessage: String? = null
)

/**
 * Persists the last verified LIVE status for a checked account so it survives process death and
 * is available on devices without a network connection. This is the offline backbone for
 * "watch LIVE without signing in": a previously verified account shows its last known state
 * instead of an error when the provider is unreachable.
 */
@Entity(tableName = "cached_live_status")
data class CachedLiveStatusEntity(
    @PrimaryKey val username: String,
    val displayName: String?,
    val profileImage: String?,
    val isLive: Boolean,
    val title: String?,
    val viewerCount: Long?,
    val category: String?,
    val startedAtEpochMs: Long?,
    val sourceUrl: String?,
    val source: String?,
    val sourceDisclosure: String?,
    val lastCheckedAtEpochMs: Long
)
