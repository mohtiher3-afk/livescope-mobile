package com.livescope.app.data

import com.livescope.app.data.local.CachedLiveStatusDao
import com.livescope.app.data.local.CachedLiveStatusEntity
import com.livescope.app.data.local.FavoriteAccountDao
import com.livescope.app.data.local.FavoriteAccountEntity
import com.livescope.app.data.local.NotificationPreferenceDao
import com.livescope.app.data.local.NotificationPreferenceEntity
import com.livescope.app.data.local.SearchHistoryDao
import com.livescope.app.data.local.SearchHistoryEntity
import com.livescope.app.data.remote.LiveScopeApi
import com.livescope.app.data.remote.LiveStatusDto
import com.livescope.app.domain.LiveStatus
import com.livescope.app.notifications.LiveAlertTopicManager
import com.livescope.app.util.LiveStatusCache
import com.livescope.app.domain.Playback
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.retryWhen
import retrofit2.HttpException
import java.io.IOException
import java.time.Instant
import java.util.concurrent.TimeUnit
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
    fun observeLiveStatus(username: String): Flow<LiveStatus>

    /** Last verified LIVE status for an account, persisted so it survives process death and offline periods. */
    suspend fun getCachedLiveStatus(username: String): LiveStatus?
    /** Persist a freshly verified status. Safe to call after every successful check. */
    suspend fun cacheLiveStatus(status: LiveStatus)
    suspend fun clearCachedLiveStatus(username: String)
    suspend fun clearAllCachedLiveStatus()
}

@Singleton
class DefaultLiveRepository @Inject constructor(
    private val api: LiveScopeApi,
    private val favorites: FavoriteAccountDao,
    private val history: SearchHistoryDao,
    private val notifications: NotificationPreferenceDao,
    private val liveAlertTopics: LiveAlertTopicManager,
    private val liveStatusCache: LiveStatusCache,
    private val cachedLiveStatus: CachedLiveStatusDao
) : LiveRepository {

    companion object {
        private const val STATUS_CACHE_TTL_SECONDS = 60
        private const val HISTORY_CACHE_TTL_SECONDS = 30
    }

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
        liveStatusCache.put(status.username, status, STATUS_CACHE_TTL_SECONDS.toLong())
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
        cacheLiveStatus(status)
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
        liveAlertTopics.setSubscribed(status.username, notificationsEnabled)
    }

    override suspend fun removeFavorite(username: String) {
        favorites.delete(username)
        liveAlertTopics.setSubscribed(username, false)
    }

    override suspend fun toggleNotifications(username: String, enabled: Boolean) {
        notifications.upsert(NotificationPreferenceEntity(username, enabled, System.currentTimeMillis()))
        favorites.get(username)?.let { favorites.upsert(it.copy(notificationsEnabled = enabled)) }
        liveAlertTopics.setSubscribed(username, enabled)
    }

    override suspend fun clearHistory() = history.clear()

    override suspend fun getCachedLiveStatus(username: String): LiveStatus? =
        cachedLiveStatus.get(username.removePrefix("@"))?.toDomain()

    override suspend fun cacheLiveStatus(status: LiveStatus) {
        cachedLiveStatus.upsert(status.toEntity())
    }

    override suspend fun clearCachedLiveStatus(username: String) {
        cachedLiveStatus.delete(username.removePrefix("@"))
    }

    override suspend fun clearAllCachedLiveStatus() = cachedLiveStatus.clear()

    override fun observeLiveStatus(username: String): Flow<LiveStatus> {
        val pending = MutableStateFlow<LiveStatus?>(null)
        var fetchPending = false

        fun freshFetch(): Flow<LiveStatus> = flow {
            checkLive(username).fold(
                onSuccess = { status ->
                    pending.value = status
                    emit(status)
                },
                onFailure = { error ->
                    // إرجاع القيمة المخزنة عند الفشل بدلًا من رمي الخطأ
                    liveStatusCache.get(username)?.let { emit(it.data as LiveStatus) }
                }
            )
        }.retryWhen { _, attempt ->
            // إعادة المحاولة حتى attempt=2 (3 محاولات) فقط لتجنب التحميل الزائد
            attempt < 3 && liveStatusCache.isStale(username, HISTORY_CACHE_TTL_SECONDS.toLong())
        }

        return flow {
            pending.value?.let { emit(it) }

            val cached = liveStatusCache.get(username)
            if (cached != null && System.currentTimeMillis() - cached.timestamp <= TimeUnit.SECONDS.toMillis(STATUS_CACHE_TTL_SECONDS.toLong())) {
                emit(cached.data as LiveStatus)
            }

            if (!fetchPending) {
                fetchPending = true
                freshFetch().collect { value ->
                    pending.value = value
                    emit(value)
                }
            }
        }
    }
}

class LiveScopeException(val failure: LiveScopeFailure) : Exception() {
    fun toFriendlyMessage(): String = when (failure) {
        is LiveScopeFailure.Network -> "Could not reach the server. Check your internet connection."
        is LiveScopeFailure.NotFound -> "Account not found."
        is LiveScopeFailure.RateLimited -> "Rate limit exceeded. Try again later."
        is LiveScopeFailure.Server -> failure.message.ifEmpty { "A server error occurred." }
    }

    override val message: String
        get() = toFriendlyMessage()
}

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
    source = source,
    sourceDisclosure = sourceDisclosure,
    playback = Playback(playback.available, playback.url, playback.reason)
)

private fun CachedLiveStatusEntity.toDomain(): LiveStatus = LiveStatus(
    username = username,
    displayName = displayName,
    profileImage = profileImage,
    isLive = isLive,
    title = title,
    viewerCount = viewerCount,
    category = category,
    startedAt = startedAtEpochMs?.let { runCatching { Instant.ofEpochMilli(it) }.getOrNull() },
    sourceUrl = sourceUrl,
    lastCheckedAt = runCatching { Instant.ofEpochMilli(lastCheckedAtEpochMs) }.getOrElse { Instant.now() },
    source = source,
    sourceDisclosure = sourceDisclosure,
    playback = Playback(false, null, "Playback is not available from a cached status.")
)

private fun LiveStatus.toEntity(): CachedLiveStatusEntity = CachedLiveStatusEntity(
    username = username.removePrefix("@"),
    displayName = displayName,
    profileImage = profileImage,
    isLive = isLive,
    title = title,
    viewerCount = viewerCount,
    category = category,
    startedAtEpochMs = startedAt?.toEpochMilli(),
    sourceUrl = sourceUrl,
    source = source,
    sourceDisclosure = sourceDisclosure,
    lastCheckedAtEpochMs = lastCheckedAt.toEpochMilli()
)
