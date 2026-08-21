#!/usr/bin/env bash
set -euo pipefail
ROOT="/home/ubuntu/livescope/android/app/src/main/java/com/livescope/app"

cat > "$ROOT/LiveScopeApplication.kt" <<'EOF_APP'
package com.livescope.app

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import timber.log.Timber

@HiltAndroidApp
class LiveScopeApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEBUG) Timber.plant(Timber.DebugTree())
    }
}
EOF_APP

cat > "$ROOT/domain/Models.kt" <<'EOF_MODELS'
package com.livescope.app.domain

import java.time.Instant

data class Playback(
    val available: Boolean,
    val url: String? = null,
    val reason: String? = null
)

data class LiveStatus(
    val username: String,
    val displayName: String? = null,
    val profileImage: String? = null,
    val isLive: Boolean,
    val title: String? = null,
    val viewerCount: Long? = null,
    val category: String? = null,
    val startedAt: Instant? = null,
    val sourceUrl: String? = null,
    val lastCheckedAt: Instant,
    val playback: Playback
)

enum class ConnectionState { IDLE, LOADING, SUCCESS, ERROR }

enum class ThemePreference { SYSTEM, DARK, LIGHT }

data class AppPreferences(
    val theme: ThemePreference = ThemePreference.DARK,
    val dataSaverEnabled: Boolean = false,
    val languageCode: String = "system"
)
EOF_MODELS

cat > "$ROOT/util/UsernameValidator.kt" <<'EOF_VALIDATOR'
package com.livescope.app.util

private val USERNAME_REGEX = Regex("^[A-Za-z0-9._]{1,24}$")

sealed interface UsernameValidation {
    data class Valid(val normalized: String) : UsernameValidation
    data class Invalid(val message: String) : UsernameValidation
}

fun normalizeUsername(value: String): UsernameValidation {
    val candidate = value.trim().removePrefix("@").lowercase()
    return if (USERNAME_REGEX.matches(candidate)) {
        UsernameValidation.Valid("@$candidate")
    } else {
        UsernameValidation.Invalid("Use 1–24 letters, numbers, dots, or underscores.")
    }
}
EOF_VALIDATOR

cat > "$ROOT/data/local/Entities.kt" <<'EOF_ENTITIES'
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
EOF_ENTITIES

cat > "$ROOT/data/local/Daos.kt" <<'EOF_DAOS'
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
EOF_DAOS

cat > "$ROOT/data/local/LiveScopeDatabase.kt" <<'EOF_DATABASE'
package com.livescope.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [FavoriteAccountEntity::class, SearchHistoryEntity::class, NotificationPreferenceEntity::class],
    version = 1,
    exportSchema = true
)
abstract class LiveScopeDatabase : RoomDatabase() {
    abstract fun favoriteAccountDao(): FavoriteAccountDao
    abstract fun searchHistoryDao(): SearchHistoryDao
    abstract fun notificationPreferenceDao(): NotificationPreferenceDao
}
EOF_DATABASE

cat > "$ROOT/data/remote/LiveScopeApi.kt" <<'EOF_API'
package com.livescope.app.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.http.GET
import retrofit2.http.Path

interface LiveScopeApi {
    @GET("api/health")
    suspend fun health(): HealthDto

    @GET("api/account/{username}")
    suspend fun account(@Path("username") username: String): AccountDto

    @GET("api/live/{username}")
    suspend fun live(@Path("username") username: String): LiveStatusDto
}

@Serializable
data class HealthDto(
    val status: String,
    val version: String,
    val provider: String
)

@Serializable
data class AccountDto(
    val username: String,
    val displayName: String? = null,
    val profileImage: String? = null,
    val sourceUrl: String? = null,
    val lastCheckedAt: String
)

@Serializable
data class PlaybackDto(
    val available: Boolean,
    val url: String? = null,
    val reason: String? = null
)

@Serializable
data class LiveStatusDto(
    val username: String,
    val displayName: String? = null,
    val profileImage: String? = null,
    val isLive: Boolean,
    val title: String? = null,
    val viewerCount: Long? = null,
    val category: String? = null,
    val startedAt: String? = null,
    val sourceUrl: String? = null,
    val lastCheckedAt: String,
    val playback: PlaybackDto
)
EOF_API

cat > "$ROOT/data/PreferencesRepository.kt" <<'EOF_PREFERENCES'
package com.livescope.app.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.edit
import com.livescope.app.domain.AppPreferences
import com.livescope.app.domain.ThemePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PreferencesRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>
) {
    private object Keys {
        val theme = stringPreferencesKey("theme")
        val dataSaver = booleanPreferencesKey("data_saver")
        val language = stringPreferencesKey("language")
    }

    val preferences: Flow<AppPreferences> = dataStore.data.map { values ->
        AppPreferences(
            theme = runCatching { ThemePreference.valueOf(values[Keys.theme] ?: ThemePreference.DARK.name) }
                .getOrDefault(ThemePreference.DARK),
            dataSaverEnabled = values[Keys.dataSaver] ?: false,
            languageCode = values[Keys.language] ?: "system"
        )
    }

    suspend fun setTheme(theme: ThemePreference) = dataStore.edit { it[Keys.theme] = theme.name }
    suspend fun setDataSaver(enabled: Boolean) = dataStore.edit { it[Keys.dataSaver] = enabled }
    suspend fun setLanguage(language: String) = dataStore.edit { it[Keys.language] = language }
}
EOF_PREFERENCES

cat > "$ROOT/data/LiveRepository.kt" <<'EOF_REPOSITORY'
package com.livescope.app.data

import com.livescope.app.data.local.FavoriteAccountDao
import com.livescope.app.data.local.FavoriteAccountEntity
import com.livescope.app.data.local.NotificationPreferenceDao
import com.livescope.app.data.local.NotificationPreferenceEntity
import com.livescope.app.data.local.SearchHistoryDao
import com.livescope.app.data.local.SearchHistoryEntity
import com.livescope.app.data.remote.LiveScopeApi
import com.livescope.app.data.remote.LiveStatusDto
import com.livescope.app.domain.LiveStatus
import com.livescope.app.domain.Playback
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import retrofit2.HttpException
import java.io.IOException
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

sealed interface LiveScopeFailure {
    data object Network : LiveScopeFailure
    data object NotFound : LiveScopeFailure
    data object RateLimited : LiveScopeFailure
    data class Server(val message: String) : LiveScopeFailure
}

interface LiveRepository {
    suspend fun checkLive(username: String): Result<LiveStatus>
    fun observeFavorites(): Flow<List<FavoriteAccountEntity>>
    fun observeHistory(): Flow<List<SearchHistoryEntity>>
    suspend fun saveFavorite(status: LiveStatus, notificationsEnabled: Boolean = false)
    suspend fun removeFavorite(username: String)
    suspend fun toggleNotifications(username: String, enabled: Boolean)
    suspend fun clearHistory()
}

@Singleton
class DefaultLiveRepository @Inject constructor(
    private val api: LiveScopeApi,
    private val favorites: FavoriteAccountDao,
    private val history: SearchHistoryDao,
    private val notifications: NotificationPreferenceDao
) : LiveRepository {
    override suspend fun checkLive(username: String): Result<LiveStatus> = try {
        val status = api.live(username.removePrefix("@")).toDomain()
        history.insert(
            SearchHistoryEntity(
                username = status.username,
                displayName = status.displayName,
                lastKnownLiveStatus = status.isLive,
                lastCheckedAtEpochMs = status.lastCheckedAt.toEpochMilli()
            )
        )
        favorites.get(status.username)?.let { current ->
            favorites.upsert(
                current.copy(
                    displayName = status.displayName ?: current.displayName,
                    profileImage = status.profileImage ?: current.profileImage,
                    lastKnownLiveStatus = status.isLive,
                    lastCheckedAtEpochMs = status.lastCheckedAt.toEpochMilli()
                )
            )
        }
        Result.success(status)
    } catch (error: HttpException) {
        Result.failure(
            when (error.code()) {
                404 -> LiveScopeException(LiveScopeFailure.NotFound)
                429 -> LiveScopeException(LiveScopeFailure.RateLimited)
                else -> LiveScopeException(LiveScopeFailure.Server("The service is temporarily unavailable."))
            }
        )
    } catch (_: IOException) {
        Result.failure(LiveScopeException(LiveScopeFailure.Network))
    } catch (error: Exception) {
        Result.failure(error)
    }

    override fun observeFavorites(): Flow<List<FavoriteAccountEntity>> = favorites.observeAll()
    override fun observeHistory(): Flow<List<SearchHistoryEntity>> = history.observeRecent()

    override suspend fun saveFavorite(status: LiveStatus, notificationsEnabled: Boolean) {
        favorites.upsert(
            FavoriteAccountEntity(
                username = status.username,
                displayName = status.displayName,
                profileImage = status.profileImage,
                lastKnownLiveStatus = status.isLive,
                lastCheckedAtEpochMs = status.lastCheckedAt.toEpochMilli(),
                notificationsEnabled = notificationsEnabled
            )
        )
        notifications.upsert(NotificationPreferenceEntity(status.username, notificationsEnabled, System.currentTimeMillis()))
    }

    override suspend fun removeFavorite(username: String) = favorites.delete(username)

    override suspend fun toggleNotifications(username: String, enabled: Boolean) {
        notifications.upsert(NotificationPreferenceEntity(username, enabled, System.currentTimeMillis()))
        favorites.get(username)?.let { favorites.upsert(it.copy(notificationsEnabled = enabled)) }
    }

    override suspend fun clearHistory() = history.clear()
}

class LiveScopeException(val failure: LiveScopeFailure) : Exception()

private fun LiveStatusDto.toDomain(): LiveStatus = LiveStatus(
    username = username,
    displayName = displayName,
    profileImage = profileImage,
    isLive = isLive,
    title = title,
    viewerCount = viewerCount,
    category = category,
    startedAt = startedAt?.let { runCatching { Instant.parse(it) }.getOrNull() },
    sourceUrl = sourceUrl,
    lastCheckedAt = runCatching { Instant.parse(lastCheckedAt) }.getOrElse { Instant.now() },
    playback = Playback(playback.available, playback.url, playback.reason)
)
EOF_REPOSITORY

cat > "$ROOT/di/AppModule.kt" <<'EOF_DI'
package com.livescope.app.di

import android.content.Context
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Room
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import com.livescope.app.BuildConfig
import com.livescope.app.data.DefaultLiveRepository
import com.livescope.app.data.LiveRepository
import com.livescope.app.data.local.LiveScopeDatabase
import com.livescope.app.data.remote.LiveScopeApi
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

private val Context.dataStore by preferencesDataStore(name = "livescope_preferences")

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds abstract fun bindLiveRepository(repository: DefaultLiveRepository): LiveRepository
}

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides @Singleton
    fun provideDatabase(@ApplicationContext context: Context): LiveScopeDatabase =
        Room.databaseBuilder(context, LiveScopeDatabase::class.java, "livescope.db").fallbackToDestructiveMigration().build()

    @Provides fun provideFavoriteDao(database: LiveScopeDatabase) = database.favoriteAccountDao()
    @Provides fun provideHistoryDao(database: LiveScopeDatabase) = database.searchHistoryDao()
    @Provides fun provideNotificationPreferenceDao(database: LiveScopeDatabase) = database.notificationPreferenceDao()
    @Provides fun provideDataStore(@ApplicationContext context: Context) = context.dataStore

    @Provides @Singleton
    fun provideApi(): LiveScopeApi {
        val logging = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC else HttpLoggingInterceptor.Level.NONE
        }
        val client = OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(18, TimeUnit.SECONDS)
            .addInterceptor(logging)
            .addInterceptor { chain ->
                chain.proceed(chain.request().newBuilder()
                    .header("X-Client-Platform", "android")
                    .build())
            }
            .build()
        val json = Json { ignoreUnknownKeys = true; explicitNulls = false }
        return Retrofit.Builder()
            .baseUrl(BuildConfig.API_BASE_URL)
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(LiveScopeApi::class.java)
    }
}
EOF_DI
