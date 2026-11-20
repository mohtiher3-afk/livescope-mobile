package com.livescope.app.di

import android.content.Context
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Room
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import com.livescope.app.BuildConfig
import com.livescope.app.data.DefaultLiveRepository
import com.livescope.app.data.LiveRepository
import com.livescope.app.util.LiveStatusCache
import com.livescope.app.data.PreferencesRepository
import com.livescope.app.data.local.LiveScopeDatabase
import com.livescope.app.data.local.LiveScopeDatabaseMigrations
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
        Room.databaseBuilder(context, LiveScopeDatabase::class.java, "livescope.db")
            .addMigrations(LiveScopeDatabaseMigrations.MIGRATION_2_3)
            .fallbackToDestructiveMigration()
            .build()

    @Provides fun provideFavoriteDao(database: LiveScopeDatabase) = database.favoriteAccountDao()
    @Provides fun provideHistoryDao(database: LiveScopeDatabase) = database.searchHistoryDao()
    @Provides fun provideNotificationPreferenceDao(database: LiveScopeDatabase) = database.notificationPreferenceDao()
    @Provides fun provideRecordingDao(database: LiveScopeDatabase) = database.recordingDao()
    @Provides fun provideCachedLiveStatusDao(database: LiveScopeDatabase) = database.cachedLiveStatusDao()
    @Provides fun provideDataStore(@ApplicationContext context: Context) = context.dataStore

    @Provides @Singleton
    fun provideLiveStatusCache(): LiveStatusCache = LiveStatusCache()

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
