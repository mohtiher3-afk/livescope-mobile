package com.livescope.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface FavoriteAccountDao {
    @Query("SELECT * FROM favorite_accounts ORDER BY lastCheckedAtEpochMs DESC")
    fun observeAll(): Flow<List<FavoriteAccountEntity>>

    @Query("SELECT * FROM favorite_accounts WHERE username = :username LIMIT 1")
    suspend fun get(username: String): FavoriteAccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(account: FavoriteAccountEntity)

    @Query("DELETE FROM favorite_accounts WHERE username = :username")
    suspend fun delete(username: String)
}

@Dao
interface SearchHistoryDao {
    @Query("SELECT * FROM search_history ORDER BY lastCheckedAtEpochMs DESC LIMIT 50")
    fun observeRecent(): Flow<List<SearchHistoryEntity>>

    @Insert
    suspend fun insert(item: SearchHistoryEntity)

    @Query("DELETE FROM search_history")
    suspend fun clear()
}

@Dao
interface NotificationPreferenceDao {
    @Query("SELECT * FROM notification_preferences WHERE username = :username LIMIT 1")
    suspend fun get(username: String): NotificationPreferenceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: NotificationPreferenceEntity)
}

@Dao
interface RecordingDao {
    @Query("SELECT * FROM screen_recordings ORDER BY createdAtEpochMs DESC")
    fun observeAll(): Flow<List<RecordingEntity>>

    @Query("SELECT * FROM screen_recordings WHERE id = :id LIMIT 1")
    suspend fun get(id: String): RecordingEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: RecordingEntity)

    @Query("UPDATE screen_recordings SET uploadState = :state, telegramMessageId = :messageId, errorMessage = :errorMessage WHERE id = :id")
    suspend fun updateUploadState(id: String, state: String, messageId: Long? = null, errorMessage: String? = null)

    @Query("UPDATE screen_recordings SET telegramChatId = :chatId WHERE id = :id")
    suspend fun updateTelegramChatId(id: String, chatId: String)

    @Query("DELETE FROM screen_recordings WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface CachedLiveStatusDao {
    @Query("SELECT * FROM cached_live_status ORDER BY lastCheckedAtEpochMs DESC")
    fun observeAll(): Flow<List<CachedLiveStatusEntity>>

    @Query("SELECT * FROM cached_live_status WHERE username = :username LIMIT 1")
    suspend fun get(username: String): CachedLiveStatusEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: CachedLiveStatusEntity)

    @Query("DELETE FROM cached_live_status WHERE username = :username")
    suspend fun delete(username: String)

    @Query("DELETE FROM cached_live_status")
    suspend fun clear()
}
