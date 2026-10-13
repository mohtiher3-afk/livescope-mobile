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
}

@Singleton
class DefaultLiveRepository @Inject constructor(
    private val api: LiveScopeApi,
    private val favorites: FavoriteAccountDao,
    private val history: SearchHistoryDao,
    private val notifications: NotificationPreferenceDao,
    private val liveAlertTopics: LiveAlertTopicManager,
    private val liveStatusCache: LiveStatusCache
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
                    liveStatusCache.get(username)?.let { emit(it.data) }
                }
            )
        }.retryWhen { _, attempt ->
            // إعادة المحاولة حتى attempt=2 (3 محاولات) فقط لتجنب التحميل الزائد
            attempt < 3 && liveStatusCache.isStale(username, HISTORY_CACHE_TTL_SECONDS.toLong())
        }

        return flow {
            pending.value?.let { emit(it) }

            val cached = liveStatusCache.get(username)
            if (cached != null && System.currentTimeMillis() - cached.timestamp <= STATUS_CACHE_TTL_SECONDS * 1_000L) {
                emit(cached.data)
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
        is LiveScopeFailure.Network -> "تعذّر الاتصال بالخادم. تأكد من اتصالك بالإنترنت."
        is LiveScopeFailure.NotFound -> "لم يتم العثور على الحساب."
        is LiveScopeFailure.RateLimited -> "تم تجاوز الحد المسموح. حاول مرة أخرى لاحقًا."
        is LiveScopeFailure.Server -> failure.message.ifEmpty { "حدث خطأ على الخادم." }
    }

    override val message: String
        get() = failure.toFriendlyMessage()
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
