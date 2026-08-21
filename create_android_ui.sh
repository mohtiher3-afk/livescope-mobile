#!/usr/bin/env bash
set -euo pipefail
ROOT="/home/ubuntu/livescope/android/app/src/main/java/com/livescope/app"

cat > "$ROOT/ui/LiveViewModels.kt" <<'EOF_VIEWMODELS'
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
    val favoriteSaved: Boolean = false
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repository: LiveRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState = _uiState.asStateFlow()

    fun updateQuery(query: String) {
        _uiState.update { it.copy(query = query, validationMessage = null, errorMessage = null, favoriteSaved = false) }
    }

    fun checkLive() {
        when (val validation = normalizeUsername(_uiState.value.query)) {
            is UsernameValidation.Invalid -> _uiState.update { it.copy(validationMessage = validation.message) }
            is UsernameValidation.Valid -> viewModelScope.launch {
                _uiState.update { it.copy(query = validation.normalized, connectionState = ConnectionState.LOADING, errorMessage = null, favoriteSaved = false) }
                repository.checkLive(validation.normalized).fold(
                    onSuccess = { status -> _uiState.update { it.copy(connectionState = ConnectionState.SUCCESS, result = status) } },
                    onFailure = { error -> _uiState.update { it.copy(connectionState = ConnectionState.ERROR, errorMessage = error.toFriendlyMessage()) } }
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
    private val preferencesRepository: PreferencesRepository
) : ViewModel() {
    val preferences: StateFlow<AppPreferences> = preferencesRepository.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppPreferences())

    fun setTheme(theme: ThemePreference) = viewModelScope.launch { preferencesRepository.setTheme(theme) }
    fun setDataSaver(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setDataSaver(enabled) }
    fun setLanguage(language: String) = viewModelScope.launch { preferencesRepository.setLanguage(language) }
}

private fun Throwable.toFriendlyMessage(): String = when ((this as? LiveScopeException)?.failure) {
    LiveScopeFailure.Network -> "Unable to connect. Check your network and try again."
    LiveScopeFailure.NotFound -> "We could not find that public account."
    LiveScopeFailure.RateLimited -> "Too many requests. Please wait a moment before trying again."
    is LiveScopeFailure.Server -> "The service is temporarily unavailable."
    null -> "Something went wrong. Please try again."
}
EOF_VIEWMODELS

cat > "$ROOT/ui/theme/Theme.kt" <<'EOF_THEME'
package com.livescope.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFF2D55),
    onPrimary = Color.White,
    secondary = Color(0xFF9F86FF),
    tertiary = Color(0xFF3DDC97),
    background = Color(0xFF0D0D10),
    onBackground = Color(0xFFF4F0F4),
    surface = Color(0xFF17171C),
    onSurface = Color(0xFFF4F0F4),
    surfaceVariant = Color(0xFF26262E),
    onSurfaceVariant = Color(0xFFCAC5D0),
    error = Color(0xFFFFB4AB)
)

private val LightColors = lightColorScheme(
    primary = Color(0xFFC8003C),
    secondary = Color(0xFF6049B7),
    tertiary = Color(0xFF006C43)
)

@Composable
fun LiveScopeTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (darkTheme) DarkColors else LightColors, content = content)
}
EOF_THEME

cat > "$ROOT/MainActivity.kt" <<'EOF_MAIN'
package com.livescope.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import com.livescope.app.domain.ThemePreference
import com.livescope.app.ui.SettingsViewModel
import com.livescope.app.ui.LiveScopeApp
import com.livescope.app.ui.theme.LiveScopeTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settingsViewModel: SettingsViewModel = hiltViewModel()
            val preferences by settingsViewModel.preferences.collectAsState()
            val darkTheme = when (preferences.theme) {
                ThemePreference.SYSTEM -> androidx.compose.foundation.isSystemInDarkTheme()
                ThemePreference.DARK -> true
                ThemePreference.LIGHT -> false
            }
            LiveScopeTheme(darkTheme = darkTheme) { LiveScopeApp() }
        }
    }
}
EOF_MAIN

cat > "$ROOT/ui/LiveScopeApp.kt" <<'EOF_UI'
package com.livescope.app.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DataSaverOn
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Divider
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import coil.compose.AsyncImage
import com.livescope.app.data.local.FavoriteAccountEntity
import com.livescope.app.data.local.SearchHistoryEntity
import com.livescope.app.domain.ConnectionState
import com.livescope.app.domain.LiveStatus
import com.livescope.app.domain.ThemePreference
import java.text.DateFormat
import java.text.NumberFormat
import java.time.Instant
import java.util.Date

private sealed class Destination(val route: String, val label: String, val icon: @Composable () -> Unit) {
    data object Home : Destination("home", "Home", { Icon(Icons.Default.Home, null) })
    data object Favorites : Destination("favorites", "Favorites", { Icon(Icons.Default.Favorite, null) })
    data object History : Destination("history", "History", { Icon(Icons.Default.History, null) })
    data object Settings : Destination("settings", "Settings", { Icon(Icons.Default.Settings, null) })
}

@Composable
fun LiveScopeApp() {
    val navController = rememberNavController()
    val homeViewModel: HomeViewModel = hiltViewModel()
    val homeState by homeViewModel.uiState.collectAsStateWithLifecycle()
    val entry by navController.currentBackStackEntryAsState()
    val route = entry?.destination?.route ?: Destination.Home.route
    val destinations = listOf(Destination.Home, Destination.Favorites, Destination.History, Destination.Settings)
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(homeState.errorMessage) { homeState.errorMessage?.let { snackbarHostState.showSnackbar(it) } }
    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (!route.startsWith("viewer")) NavigationBar {
                destinations.forEach { destination ->
                    NavigationBarItem(
                        selected = route == destination.route,
                        onClick = { navController.navigate(destination.route) { launchSingleTop = true; popUpTo(Destination.Home.route) } },
                        icon = destination.icon,
                        label = { Text(destination.label) }
                    )
                }
            }
        }
    ) { padding ->
        NavHost(navController = navController, startDestination = Destination.Home.route, modifier = Modifier.padding(padding)) {
            composable(Destination.Home.route) {
                HomeScreen(
                    state = homeState,
                    onQueryChange = homeViewModel::updateQuery,
                    onCheck = homeViewModel::checkLive,
                    onSaveFavorite = homeViewModel::saveFavorite,
                    onOpenViewer = { navController.navigate("viewer/${it.removePrefix("@")}") }
                )
            }
            composable(Destination.Favorites.route) { FavoritesScreen() }
            composable(Destination.History.route) { HistoryScreen(onSearchAgain = { username ->
                homeViewModel.updateQuery(username)
                navController.navigate(Destination.Home.route) { launchSingleTop = true }
            }) }
            composable(Destination.Settings.route) { SettingsScreen() }
            composable("viewer/{username}") { backStack ->
                val requested = "@${backStack.arguments?.getString("username").orEmpty()}"
                LiveViewerScreen(
                    status = homeState.result?.takeIf { it.username.equals(requested, true) },
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}

@Composable
private fun HomeScreen(
    state: HomeUiState,
    onQueryChange: (String) -> Unit,
    onCheck: () -> Unit,
    onSaveFavorite: () -> Unit,
    onOpenViewer: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item { Spacer(Modifier.height(18.dp)) }
        item {
            Text("LiveScope", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Black)
            Text("Watch public LIVE streams without opening TikTok", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item {
            ElevatedCard(colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Find a public creator", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = state.query,
                        onValueChange = onQueryChange,
                        modifier = Modifier.fillMaxWidth().semantics { contentDescription = "TikTok username" },
                        singleLine = true,
                        label = { Text("Enter TikTok username") },
                        placeholder = { Text("@username") },
                        isError = state.validationMessage != null,
                        supportingText = { state.validationMessage?.let { Text(it) } }
                    )
                    Button(
                        onClick = onCheck,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        enabled = state.connectionState != ConnectionState.LOADING
                    ) {
                        if (state.connectionState == ConnectionState.LOADING) {
                            CircularProgressIndicator(Modifier.size(22.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                            Spacer(Modifier.width(10.dp))
                            Text("CHECKING")
                        } else Text("CHECK LIVE")
                    }
                    Text("Only publicly available, authorized sources are used. No TikTok sign-in is requested.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item {
            state.result?.let { result ->
                LiveStatusCard(result, state.favoriteSaved, onSaveFavorite, { onOpenViewer(result.username) })
            }
        }
        item {
            if (state.connectionState == ConnectionState.IDLE) ProductPrinciplesCard()
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun ProductPrinciplesCard() {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Designed for clarity", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("LiveScope shows the last verification time and never implies a playable stream until an authorized source has supplied one.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun LiveStatusCard(
    status: LiveStatus,
    favoriteSaved: Boolean,
    onSaveFavorite: () -> Unit,
    onOpenViewer: () -> Unit
) {
    ElevatedCard {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(status.profileImage, status.displayName ?: status.username)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(status.displayName ?: status.username, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
                    Text(status.username, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (status.isLive) LiveBadge() else AssistChip(onClick = {}, label = { Text("OFFLINE") })
            }
            if (status.isLive) {
                Text(status.title ?: "LIVE now", style = MaterialTheme.typography.titleMedium)
                status.viewerCount?.let { Text("${NumberFormat.getIntegerInstance().format(it)} viewers", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                status.category?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary) }
                if (status.playback.available) {
                    Button(onClick = onOpenViewer, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.PlayArrow, null)
                        Spacer(Modifier.width(8.dp))
                        Text("WATCH LIVE")
                    }
                } else {
                    PlaybackUnavailable(status.playback.reason, status.sourceUrl)
                }
            } else {
                Text("${status.username} is currently offline", style = MaterialTheme.typography.titleMedium)
                Text("Save this creator to follow their latest checked status.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            OutlinedButton(onClick = onSaveFavorite, modifier = Modifier.fillMaxWidth(), enabled = !favoriteSaved) {
                Icon(if (favoriteSaved) Icons.Default.CheckCircle else Icons.Default.BookmarkBorder, null)
                Spacer(Modifier.width(8.dp))
                Text(if (favoriteSaved) "SAVED TO FAVORITES" else "SAVE TO FAVORITES")
            }
            Text("Last verified ${formatTime(status.lastCheckedAt)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PlaybackUnavailable(reason: String?, sourceUrl: String?) {
    val context = LocalContext.current
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.ErrorOutline, null, tint = MaterialTheme.colorScheme.onErrorContainer)
                Spacer(Modifier.width(8.dp))
                Text("LIVE detected, playback unavailable", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onErrorContainer)
            }
            Text(reason ?: "An authorized playback source is not available.", color = MaterialTheme.colorScheme.onErrorContainer)
            if (sourceUrl != null) OutlinedButton(onClick = {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(sourceUrl)))
            }) {
                Icon(Icons.AutoMirrored.Filled.OpenInNew, null)
                Spacer(Modifier.width(8.dp))
                Text("OPEN OFFICIAL SOURCE")
            }
        }
    }
}

@Composable
private fun LiveBadge() {
    Box(Modifier.clip(RoundedCornerShape(50)).background(Color(0xFFFF2D55)).padding(horizontal = 10.dp, vertical = 5.dp)) {
        Text("LIVE", color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Black)
    }
}

@Composable
private fun Avatar(url: String?, label: String) {
    AsyncImage(
        model = url,
        contentDescription = "$label profile image",
        contentScale = ContentScale.Crop,
        modifier = Modifier.size(50.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)
    )
}

@Composable
private fun FavoritesScreen(viewModel: FavoritesViewModel = hiltViewModel()) {
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    ScreenTitle("Favorites", "Saved public accounts and their last verified status.")
    if (favorites.isEmpty()) EmptyState("No saved accounts", "Search for a public creator and save them here.")
    else LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Spacer(Modifier.height(90.dp)) }
        items(favorites, key = { it.username }) { favorite -> FavoriteItem(favorite, viewModel::toggleNotifications, viewModel::remove) }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun FavoriteItem(
    item: FavoriteAccountEntity,
    onToggleNotifications: (String, Boolean) -> Unit,
    onRemove: (String) -> Unit
) {
    Card {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(item.profileImage, item.displayName ?: item.username)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(item.displayName ?: item.username, fontWeight = FontWeight.Bold)
                Text(item.username, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${if (item.lastKnownLiveStatus) "LIVE" else "OFFLINE"} · Checked ${formatTime(Instant.ofEpochMilli(item.lastCheckedAtEpochMs))}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(onClick = { onToggleNotifications(item.username, !item.notificationsEnabled) }) {
                    Icon(Icons.Default.Notifications, contentDescription = "Toggle live notifications", tint = if (item.notificationsEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { onRemove(item.username) }) { Icon(Icons.Default.DeleteOutline, contentDescription = "Remove favorite") }
            }
        }
    }
}

@Composable
private fun HistoryScreen(onSearchAgain: (String) -> Unit, viewModel: HistoryViewModel = hiltViewModel()) {
    val history by viewModel.history.collectAsStateWithLifecycle()
    ScreenTitle("History", "Recent availability checks stored on this device.")
    if (history.isEmpty()) EmptyState("No recent searches", "Your searches will appear here.")
    else LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Spacer(Modifier.height(92.dp)) }
        item { OutlinedButton(onClick = viewModel::clear, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.DeleteOutline, null); Spacer(Modifier.width(8.dp)); Text("CLEAR HISTORY") } }
        items(history, key = { it.id }) { item -> HistoryItem(item, onSearchAgain) }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun HistoryItem(item: SearchHistoryEntity, onSearchAgain: (String) -> Unit) {
    ListItem(
        modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surface).clickable { onSearchAgain(item.username) },
        headlineContent = { Text(item.displayName ?: item.username, fontWeight = FontWeight.SemiBold) },
        supportingContent = { Text("${if (item.lastKnownLiveStatus) "LIVE" else "Offline"} · ${formatTime(Instant.ofEpochMilli(item.lastCheckedAtEpochMs))}") },
        trailingContent = { Icon(Icons.Default.Refresh, "Search again") }
    )
}

@Composable
private fun SettingsScreen(viewModel: SettingsViewModel = hiltViewModel()) {
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Spacer(Modifier.height(18.dp)) }
        item { Text("Settings", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold) }
        item { Text("Control the local LiveScope experience.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        item {
            SettingCard("Appearance", Icons.Default.DarkMode) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemePreference.entries.forEach { theme ->
                        val label = theme.name.lowercase().replaceFirstChar { it.uppercase() }
                        if (preferences.theme == theme) Button(onClick = { viewModel.setTheme(theme) }) { Text(label) }
                        else OutlinedButton(onClick = { viewModel.setTheme(theme) }) { Text(label) }
                    }
                }
            }
        }
        item {
            SettingCard("Data saver", Icons.Default.DataSaverOn) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Avoid automatic playback and large media", Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Switch(checked = preferences.dataSaverEnabled, onCheckedChange = viewModel::setDataSaver)
                }
            }
        }
        item {
            SettingCard("Language", Icons.Default.Language) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("system" to "System", "en" to "English", "ar" to "العربية").forEach { (value, label) ->
                        if (preferences.languageCode == value) Button(onClick = { viewModel.setLanguage(value) }) { Text(label) }
                        else OutlinedButton(onClick = { viewModel.setLanguage(value) }) { Text(label) }
                    }
                }
            }
        }
        item {
            SettingCard("Privacy", Icons.Default.Bookmark) {
                Text("LiveScope does not ask for TikTok passwords, cookies, session tokens, or private account data. Status is shown only when a public, authorized provider returns it.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item {
            SettingCard("About", Icons.Default.CheckCircle) {
                Text("LiveScope 0.1.0 · Development mode uses clearly labelled mock data.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun SettingCard(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, content: @Composable () -> Unit) {
    Card { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) { Icon(icon, null); Spacer(Modifier.width(10.dp)); Text(title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium) }
        content()
    } }
}

@Composable
private fun ScreenTitle(title: String, subtitle: String) {
    Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp)) {
        Column { Text(title, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold); Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
private fun EmptyState(title: String, message: String) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Default.StarBorder, null, modifier = Modifier.size(44.dp), tint = MaterialTheme.colorScheme.secondary)
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LiveViewerScreen(status: LiveStatus?, onBack: () -> Unit) {
    Scaffold(topBar = {
        CenterAlignedTopAppBar(
            title = { Text(status?.username ?: "Live Viewer") },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = Color.Transparent)
        )
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (status == null) {
                EmptyState("Live result expired", "Search for the creator again before opening the viewer.")
            } else if (!status.playback.available || status.playback.url == null) {
                PlaybackUnavailable(status.playback.reason, status.sourceUrl)
            } else {
                AuthorizedVideoPlayer(status.playback.url)
                Row(verticalAlignment = Alignment.CenterVertically) { Avatar(status.profileImage, status.displayName ?: status.username); Spacer(Modifier.width(10.dp)); Column { Text(status.displayName ?: status.username, fontWeight = FontWeight.Bold); Text(status.title ?: "LIVE", maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant) }; Spacer(Modifier.weight(1f)); LiveBadge() }
                Text("Verified source. Playback is available only because the configured provider explicitly supplied an authorized URL.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun AuthorizedVideoPlayer(url: String) {
    val context = LocalContext.current
    val player = remember(url) { ExoPlayer.Builder(context).build().apply { setMediaItem(MediaItem.fromUri(url)); prepare(); playWhenReady = true } }
    DisposableEffect(player) { onDispose { player.release() } }
    AndroidView(
        factory = { context -> PlayerView(context).apply { this.player = player; useController = true; controllerShowTimeoutMs = 3_000 } },
        update = { it.player = player },
        modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(20.dp)).background(Color.Black)
    )
}

private fun formatTime(instant: Instant): String = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date.from(instant))
EOF_UI

mkdir -p "/home/ubuntu/livescope/android/app/src/main/res/values-ar"
cat > "/home/ubuntu/livescope/android/app/src/main/res/values-ar/strings.xml" <<'EOF_AR'
<resources>
    <string name="app_name">لايف سكوب</string>
</resources>
EOF_AR
