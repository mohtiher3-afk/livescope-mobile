package com.livescope.app

import com.livescope.app.data.LiveRepository
import com.livescope.app.data.local.FavoriteAccountEntity
import com.livescope.app.data.local.SearchHistoryEntity
import com.livescope.app.domain.LiveStatus
import com.livescope.app.domain.Playback
import com.livescope.app.ui.HomeViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import java.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before fun setup() { Dispatchers.setMain(dispatcher) }
    @After fun tearDown() { Dispatchers.resetMain() }

    @Test fun `valid search exposes backend live result`() = runTest {
        val viewModel = HomeViewModel(FakeLiveRepository())
        viewModel.updateQuery("@playable_demo")
        viewModel.checkLive()
        advanceUntilIdle()

        assertEquals("@playable_demo", viewModel.uiState.value.result?.username)
        assertNotNull(viewModel.uiState.value.result)
    }
}

private class FakeLiveRepository : LiveRepository {
    override suspend fun checkLive(username: String): Result<LiveStatus> = Result.success(
        LiveStatus(username, "Demo", null, true, "Demo", 1, null, Instant.now(), null, Instant.now(), Playback(false))
    )
    override fun observeFavorites(): Flow<List<FavoriteAccountEntity>> = emptyFlow()
    override fun observeHistory(): Flow<List<SearchHistoryEntity>> = emptyFlow()
    override suspend fun saveFavorite(status: LiveStatus, notificationsEnabled: Boolean) = Unit
    override suspend fun removeFavorite(username: String) = Unit
    override suspend fun toggleNotifications(username: String, enabled: Boolean) = Unit
    override suspend fun clearHistory() = Unit
    override suspend fun getCachedLiveStatus(username: String): LiveStatus? = null
    override suspend fun cacheLiveStatus(status: LiveStatus) = Unit
    override suspend fun clearCachedLiveStatus(username: String) = Unit
    override suspend fun clearAllCachedLiveStatus() = Unit
}
