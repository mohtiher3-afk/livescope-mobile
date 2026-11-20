package com.livescope.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        FavoriteAccountEntity::class,
        SearchHistoryEntity::class,
        NotificationPreferenceEntity::class,
        RecordingEntity::class,
        CachedLiveStatusEntity::class
    ],
    version = 4,
    exportSchema = true
)
abstract class LiveScopeDatabase : RoomDatabase() {
    abstract fun favoriteAccountDao(): FavoriteAccountDao
    abstract fun searchHistoryDao(): SearchHistoryDao
    abstract fun notificationPreferenceDao(): NotificationPreferenceDao
    abstract fun recordingDao(): RecordingDao
    abstract fun cachedLiveStatusDao(): CachedLiveStatusDao
}
