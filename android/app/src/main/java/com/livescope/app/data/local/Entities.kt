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
