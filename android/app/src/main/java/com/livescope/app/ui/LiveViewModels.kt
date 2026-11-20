package com.livescope.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.livescope.app.data.LiveRepository
import com.livescope.app.data.LiveScopeException
import com.livescope.app.data.LiveScopeFailure
import com.livescope.app.data.PreferencesRepository
import com.livescope.app.data.local.FavoriteAccountEntity
import com.livescope.app.data.local.SearchHistoryEntity
import com.livescope.app.domain.AppPreferences
import com.livescope.app.domain.ConnectionState
import com.livescope.app.domain.LiveStatus
import com.livescope.app.domain.ThemePreference
import com.livescope.app.util.UsernameValidation
import com.livescope.app.util.normalizeUsername
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HomeUiState(
    val query: String = "",
    val validationMessage: String? = null,
    val connectionState: ConnectionState = ConnectionState.IDLE,
    val result: LiveStatus? = null,
    val errorMessage: String? = null,
    val favoriteSaved: Boolean = false,
    val requestedLiveUsername: String? = null
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repository: LiveRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState = _uiState.asStateFlow()

    fun updateQuery(query: String) {
        _uiState.update {
            it.copy(
                query = query,
                validationMessage = null,
                errorMessage = null,
                favoriteSaved = false,
                requestedLiveUsername = null
            )
        }
    }

    fun openTikTokLive() {
        when (val validation = normalizeUsername(_uiState.value.query)) {
            is UsernameValidation.Invalid -> _uiState.update { it.copy(validationMessage = validation.message) }
            is UsernameValidation.Valid -> _uiState.update {
                it.copy(
                    query = validation.normalized,
                    validationMessage = null,
                    requestedLiveUsername = validation.normalized
                )
            }
        }
    }

    fun consumeTikTokLiveRequest() {
        _uiState.update { it.copy(requestedLiveUsername = null) }
    }

    fun checkLive() {
        when (val validation = normalizeUsername(_uiState.value.query)) {
            is UsernameValidation.Invalid -> _uiState.update { it.copy(validationMessage = validation.message) }
            is UsernameValidation.Valid -> viewModelScope.launch {
                _uiState.update { it.copy(query = validation.normalized, connectionState = ConnectionState.LOADING, errorMessage = null, favoriteSaved = false) }
                repository.checkLive(validation.normalized).fold(
                    onSuccess = { status -> _uiState.update { it.copy(connectionState = ConnectionState.SUCCESS, result = status) } },
                    onFailure = { error ->
                        // Watch LIVE without signing in, even offline: fall back to the last verified status
                        // so a previously checked account still shows its cached LIVE state instead of an error.
                        val cached = repository.getCachedLiveStatus(validation.normalized)
                        if (cached != null) {
                            _uiState.update {
                                it.copy(
                                    connectionState = ConnectionState.SUCCESS,
                                    result = cached,
                                    errorMessage = "Showing last verified status — ${error.toFriendlyMessage().lowercase()}."
                                )
                            }
                        } else {
                            _uiState.update { it.copy(connectionState = ConnectionState.ERROR, errorMessage = error.toFriendlyMessage()) }
                        }
                    }
                )
            }
        }
    }

    fun saveFavorite() {
        val status = _uiState.value.result ?: return
        viewModelScope.launch {
            repository.saveFavorite(status)
            _uiState.update { it.copy(favoriteSaved = true) }
        }
    }
}

@HiltViewModel
class FavoritesViewModel @Inject constructor(
    private val repository: LiveRepository
) : ViewModel() {
    val favorites: StateFlow<List<FavoriteAccountEntity>> = repository.observeFavorites()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun remove(username: String) = viewModelScope.launch { repository.removeFavorite(username) }
    fun toggleNotifications(username: String, enabled: Boolean) = viewModelScope.launch { repository.toggleNotifications(username, enabled) }
}

@HiltViewModel
class HistoryViewModel @Inject constructor(
    private val repository: LiveRepository
) : ViewModel() {
    val history: StateFlow<List<SearchHistoryEntity>> = repository.observeHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun clear() = viewModelScope.launch { repository.clearHistory() }
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferencesRepository: PreferencesRepository,
    private val repository: LiveRepository
) : ViewModel() {
    val preferences: StateFlow<AppPreferences> = preferencesRepository.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppPreferences())
    private val _clearCacheMessage = MutableStateFlow<String?>(null)
    val clearCacheMessage: StateFlow<String?> = _clearCacheMessage.asStateFlow()

    fun setTheme(theme: ThemePreference) = viewModelScope.launch { preferencesRepository.setTheme(theme) }
    fun setDataSaver(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setDataSaver(enabled) }
    fun setLanguage(language: String) = viewModelScope.launch { preferencesRepository.setLanguage(language) }
    fun setDynamicColor(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setDynamicColor(enabled) }

    fun clearCachedLiveStatus() = viewModelScope.launch {
        runCatching { repository.clearAllCachedLiveStatus() }
            .onSuccess { _clearCacheMessage.value = "Cached LIVE statuses cleared." }
            .onFailure { _clearCacheMessage.value = "Could not clear cached LIVE statuses." }
    }

    fun consumeClearCacheMessage() { _clearCacheMessage.value = null }
}

private fun Throwable.toFriendlyMessage(): String = when ((this as? LiveScopeException)?.failure) {
    LiveScopeFailure.Network -> "Unable to connect. Check your network and try again."
    LiveScopeFailure.NotFound -> "We could not find that public account."
    LiveScopeFailure.RateLimited -> "Too many requests. Please wait a moment before trying again."
    is LiveScopeFailure.Server -> "The service is temporarily unavailable."
    null -> "Something went wrong. Please try again."
}
