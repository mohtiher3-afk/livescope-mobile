package com.livescope.app.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.ScreenShare
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DataSaverOn
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import coil.compose.AsyncImage
import androidx.compose.ui.res.stringResource
import com.livescope.app.R
import com.livescope.app.data.local.FavoriteAccountEntity
import com.livescope.app.data.local.SearchHistoryEntity
import com.livescope.app.domain.ConnectionState
import com.livescope.app.domain.LiveStatus
import com.livescope.app.domain.ThemePreference
import com.livescope.app.recorder.RecorderScreen
import java.text.DateFormat
import java.text.NumberFormat
import java.time.Instant
import java.util.Date

private sealed class Destination(val route: String, val label: String, val icon: @Composable () -> Unit) {
    data object Home : Destination("home", "Home", { Icon(Icons.Default.Home, null) })
    data object Favorites : Destination("favorites", "Favorites", { Icon(Icons.Default.Favorite, null) })
    data object History : Destination("history", "History", { Icon(Icons.Default.History, null) })
    data object Settings : Destination("settings", "Settings", { Icon(Icons.Default.Settings, null) })
    data object Recorder : Destination("recorder", "Record", { Icon(Icons.AutoMirrored.Filled.ScreenShare, null) })
}

@Composable
fun LiveScopeApp(
    onRequestScreenCapture: (Boolean) -> Unit,
    initialLiveUsername: String? = null,
    onInitialLiveHandled: () -> Unit = {}
) {
    val navController = rememberNavController()
    val homeViewModel: HomeViewModel = hiltViewModel()
    val homeState by homeViewModel.uiState.collectAsStateWithLifecycle()
    val entry by navController.currentBackStackEntryAsState()
    val route = entry?.destination?.route ?: Destination.Home.route
    val destinations = listOf(Destination.Home, Destination.Recorder, Destination.Favorites, Destination.History, Destination.Settings)
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(homeState.errorMessage) {
        homeState.errorMessage?.let { snackbarHostState.showSnackbar(it) }
    }

    LaunchedEffect(initialLiveUsername) {
        initialLiveUsername?.let { username ->
            navController.navigate("tiktok-live/${Uri.encode(username.removePrefix("@"))}") {
                launchSingleTop = true
            }
            onInitialLiveHandled()
        }
    }

    LaunchedEffect(homeState.requestedLiveUsername) {
        homeState.requestedLiveUsername?.let { username ->
            navController.navigate("tiktok-live/${Uri.encode(username.removePrefix("@"))}") {
                launchSingleTop = true
            }
            homeViewModel.consumeTikTokLiveRequest()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (!route.startsWith("viewer")) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 4.dp
                ) {
                    destinations.forEach { destination ->
                        NavigationBarItem(
                            selected = route == destination.route,
                            onClick = {
                                navController.navigate(destination.route) {
                                    launchSingleTop = true
                                    popUpTo(Destination.Home.route)
                                }
                            },
                            icon = destination.icon,
                            label = { Text(destination.label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                indicatorColor = MaterialTheme.colorScheme.secondaryContainer
                            )
                        )
                    }
                }
            }
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Destination.Home.route,
            modifier = Modifier.padding(padding)
        ) {
            composable(Destination.Home.route) {
                HomeScreen(
                    state = homeState,
                    onQueryChange = homeViewModel::updateQuery,
                    onCheck = homeViewModel::checkLive,
                    onOpenTikTokLive = homeViewModel::openTikTokLive,
                    onSaveFavorite = homeViewModel::saveFavorite,
                    onOpenViewer = { navController.navigate("viewer/${it.removePrefix("@")}") },
                    onOpenLiveResult = { username ->
                        navController.navigate("tiktok-live/${Uri.encode(username.removePrefix("@"))}")
                    }
                )
            }
            composable(Destination.Favorites.route) { FavoritesScreen() }
            composable(Destination.History.route) {
                HistoryScreen(onSearchAgain = { username ->
                    homeViewModel.updateQuery(username)
                    navController.navigate(Destination.Home.route) { launchSingleTop = true }
                })
            }
            composable(Destination.Settings.route) { SettingsScreen() }
            composable(Destination.Recorder.route) { RecorderScreen(onRequestScreenCapture = onRequestScreenCapture) }
            composable("viewer/{username}") { backStack ->
                val requested = "@${backStack.arguments?.getString("username").orEmpty()}"
                LiveViewerScreen(
                    status = homeState.result?.takeIf { it.username.equals(requested, true) },
                    onBack = { navController.popBackStack() }
                )
            }
            composable("tiktok-live/{username}") { backStack ->
                TikTokLiveWebViewScreen(
                    username = backStack.arguments?.getString("username").orEmpty(),
                    onBack = { navController.popBackStack() },
                    onRequestScreenCapture = onRequestScreenCapture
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
    onOpenTikTokLive: () -> Unit,
    onSaveFavorite: () -> Unit,
    onOpenViewer: (String) -> Unit,
    onOpenLiveResult: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item { Spacer(Modifier.height(12.dp)) }
        item {
            HomeHero(
                query = state.query,
                validationMessage = state.validationMessage,
                isLoading = state.connectionState == ConnectionState.LOADING,
                onQueryChange = onQueryChange,
                onOpenTikTokLive = onOpenTikTokLive,
                onCheck = onCheck
            )
        }
        item {
            AnimatedVisibility(
                visible = state.result != null,
                enter = fadeIn() + expandVertically(animationSpec = spring(stiffness = Spring.StiffnessLow)),
                exit = fadeOut() + shrinkVertically()
            ) {
                state.result?.let { result ->
                    LiveStatusCard(
                        status = result,
                        favoriteSaved = state.favoriteSaved,
                        onSaveFavorite = onSaveFavorite,
                        onOpenViewer = { onOpenViewer(result.username) },
                        onOpenTikTokLive = { onOpenLiveResult(result.username) }
                    )
                }
            }
        }
        item {
            if (state.connectionState == ConnectionState.IDLE) ExpressivePrinciplesSurface()
        }
        item { Spacer(Modifier.height(8.dp)) }
    }
}

@Composable
private fun HomeHero(
    query: String,
    validationMessage: String?,
    isLoading: Boolean,
    onQueryChange: (String) -> Unit,
    onOpenTikTokLive: () -> Unit,
    onCheck: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 22.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(25.dp))
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("LiveScope", style = MaterialTheme.typography.displaySmall)
                    Text(
                        "Open a TikTok LIVE page by account name.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.76f)
                    )
                }
                LiveBadge(compact = true)
            }

            Text(
                "Open a TikTok LIVE",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold
            )
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = "TikTok username" },
                singleLine = true,
                shape = MaterialTheme.shapes.large,
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                label = { Text("TikTok account name") },
                placeholder = { Text("@username") },
                isError = validationMessage != null,
                supportingText = { validationMessage?.let { Text(it) } },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    focusedLabelColor = MaterialTheme.colorScheme.primary,
                    focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.62f),
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.42f)
                )
            )
            Button(
                onClick = onOpenTikTokLive,
                modifier = Modifier.fillMaxWidth().height(56.dp),
                enabled = !isLoading,
                shape = MaterialTheme.shapes.large,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(10.dp))
                Text("OPEN TIKTOK LIVE", style = MaterialTheme.typography.labelLarge)
            }
            OutlinedButton(
                onClick = onCheck,
                modifier = Modifier.fillMaxWidth().height(50.dp),
                enabled = !isLoading,
                shape = MaterialTheme.shapes.large
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.5.dp
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("CHECKING DEVELOPMENT STATUS", style = MaterialTheme.typography.labelLarge)
                } else {
                    Icon(Icons.Default.Search, contentDescription = null)
                    Spacer(Modifier.width(10.dp))
                    Text("CHECK DEVELOPMENT STATUS", style = MaterialTheme.typography.labelLarge)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.Verified,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    "The LIVE page opens inside LiveScope. TikTok may request sign-in.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                )
            }
        }
    }
}

@Composable
private fun ExpressivePrinciplesSurface() {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        tonalElevation = 1.dp
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.tertiaryContainer,
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Default.Verified,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("Designed for honest discovery", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Open a creator's TikTok LIVE page directly by account name; development status checks are labelled separately.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.78f)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LiveStatusCard(
    status: LiveStatus,
    favoriteSaved: Boolean,
    onSaveFavorite: () -> Unit,
    onOpenViewer: () -> Unit,
    onOpenTikTokLive: () -> Unit
) {
    val containerColor = if (status.isLive) {
        MaterialTheme.colorScheme.surfaceVariant
    } else {
        MaterialTheme.colorScheme.surface
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)),
        shape = MaterialTheme.shapes.extraLarge,
        color = containerColor,
        tonalElevation = 4.dp
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(status.profileImage, status.displayName ?: status.username, 58.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        status.displayName ?: status.username,
                        fontWeight = FontWeight.ExtraBold,
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(status.username, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (status.isLive) LiveBadge() else OfflineBadge()
            }

            status.sourceDisclosure?.let { SourceDisclosure(it) }

            if (status.isLive) {
                Text(status.title ?: "LIVE now", style = MaterialTheme.typography.headlineMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    status.viewerCount?.let { LiveMetric("${NumberFormat.getIntegerInstance().format(it)} viewers", Icons.Default.Favorite) }
                    status.category?.let { LiveMetric(it, Icons.Default.StarBorder) }
                    LiveMetric("Checked ${formatTime(status.lastCheckedAt)}", Icons.Default.Refresh)
                }
                Button(
                    onClick = onOpenTikTokLive,
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    shape = MaterialTheme.shapes.large
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(10.dp))
                    Text("WATCH TIKTOK LIVE", style = MaterialTheme.typography.labelLarge)
                }
                if (status.playback.available) {
                    OutlinedButton(
                        onClick = onOpenViewer,
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        shape = MaterialTheme.shapes.large
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(10.dp))
                        Text("WATCH VERIFIED STREAM", style = MaterialTheme.typography.labelLarge)
                    }
                }
            } else {
                Text("${status.username} is currently offline", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Save this creator to retain the last verified status and enable alerts when production notifications are configured.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LiveMetric("Last verified ${formatTime(status.lastCheckedAt)}", Icons.Default.Refresh)
            }

            OutlinedButton(
                onClick = onSaveFavorite,
                modifier = Modifier.fillMaxWidth().height(50.dp),
                enabled = !favoriteSaved,
                shape = MaterialTheme.shapes.large
            ) {
                Icon(if (favoriteSaved) Icons.Default.CheckCircle else Icons.Default.BookmarkBorder, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(if (favoriteSaved) "SAVED TO FAVORITES" else "SAVE TO FAVORITES", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun SourceDisclosure(message: String) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Default.PrivacyTip, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(message, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun LiveMetric(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    AssistChip(
        onClick = {},
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
        shape = MaterialTheme.shapes.medium,
        colors = AssistChipDefaults.assistChipColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            labelColor = MaterialTheme.colorScheme.onTertiaryContainer,
            leadingIconContentColor = MaterialTheme.colorScheme.onTertiaryContainer
        )
    )
}

@Composable
private fun PlaybackUnavailable(reason: String?, sourceUrl: String?) {
    val context = LocalContext.current
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.onError)
                    }
                }
                Spacer(Modifier.width(10.dp))
                Text("LIVE detected, playback unavailable", style = MaterialTheme.typography.titleMedium)
            }
            Text(reason ?: "An authorized playback source is not available.", style = MaterialTheme.typography.bodyMedium)
            if (sourceUrl != null) {
                OutlinedButton(
                    onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(sourceUrl))) },
                    shape = MaterialTheme.shapes.medium
                ) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("OPEN OFFICIAL SOURCE")
                }
            }
        }
    }
}

@Composable
private fun LiveBadge(compact: Boolean = false) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.error,
        contentColor = MaterialTheme.colorScheme.onError
    ) {
        Row(
            modifier = Modifier.padding(horizontal = if (compact) 10.dp else 12.dp, vertical = if (compact) 5.dp else 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(Modifier.size(if (compact) 6.dp else 7.dp).clip(CircleShape).background(MaterialTheme.colorScheme.onError))
            Text("LIVE", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold)
        }
    }
}

@Composable
private fun OfflineBadge() {
    AssistChip(
        onClick = {},
        label = { Text("OFFLINE") },
        shape = MaterialTheme.shapes.medium,
        colors = AssistChipDefaults.assistChipColors(
            containerColor = MaterialTheme.colorScheme.surface,
            labelColor = MaterialTheme.colorScheme.onSurfaceVariant
        )
    )
}

@Composable
private fun Avatar(url: String?, label: String, size: androidx.compose.ui.unit.Dp = 50.dp) {
    AsyncImage(
        model = url,
        contentDescription = "$label profile image",
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.secondaryContainer)
    )
}

@Composable
private fun FavoritesScreen(viewModel: FavoritesViewModel = hiltViewModel()) {
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    if (favorites.isEmpty()) {
        ScreenColumn("Favorites", "Saved public accounts and their last verified status.") {
            EmptyState("No saved accounts", "Search for a public creator and save them here.")
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item { ScreenHeader("Favorites", "Saved public accounts and their last verified status.") }
            items(favorites, key = { it.username }) { favorite ->
                FavoriteItem(favorite, viewModel::toggleNotifications, viewModel::remove)
            }
            item { Spacer(Modifier.height(14.dp)) }
        }
    }
}

@Composable
private fun FavoriteItem(
    item: FavoriteAccountEntity,
    onToggleNotifications: (String, Boolean) -> Unit,
    onRemove: (String) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = if (item.lastKnownLiveStatus) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceVariant,
            contentColor = if (item.lastKnownLiveStatus) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSurface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Avatar(item.profileImage, item.displayName ?: item.username, 54.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(item.displayName ?: item.username, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.width(8.dp))
                    if (item.lastKnownLiveStatus) LiveBadge(compact = true)
                }
                Text(item.username, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    "Checked ${formatTime(Instant.ofEpochMilli(item.lastCheckedAtEpochMs))}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(onClick = { onToggleNotifications(item.username, !item.notificationsEnabled) }) {
                    Icon(
                        Icons.Default.Notifications,
                        contentDescription = "Toggle live notifications",
                        tint = if (item.notificationsEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { onRemove(item.username) }) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "Remove favorite")
                }
            }
        }
    }
}

@Composable
private fun HistoryScreen(onSearchAgain: (String) -> Unit, viewModel: HistoryViewModel = hiltViewModel()) {
    val history by viewModel.history.collectAsStateWithLifecycle()
    if (history.isEmpty()) {
        ScreenColumn("History", "Recent availability checks stored on this device.") {
            EmptyState(stringResource(R.string.history_empty_title), stringResource(R.string.history_empty_message))
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item { ScreenHeader("History", "Recent availability checks stored on this device.") }
            item {
                OutlinedButton(
                    onClick = viewModel::clear,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(48.dp),
                    shape = MaterialTheme.shapes.large
                ) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("CLEAR HISTORY", style = MaterialTheme.typography.labelLarge)
                }
            }
            items(history, key = { it.id }) { item -> HistoryItem(item, onSearchAgain) }
            item { Spacer(Modifier.height(14.dp)) }
        }
    }
}

@Composable
private fun HistoryItem(item: SearchHistoryEntity, onSearchAgain: (String) -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clickable { onSearchAgain(item.username) },
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        ListItem(
            headlineContent = { Text(item.displayName ?: item.username, fontWeight = FontWeight.Bold) },
            supportingContent = {
                Text(
                    "${if (item.lastKnownLiveStatus) "LIVE" else "Offline"} · ${formatTime(Instant.ofEpochMilli(item.lastCheckedAtEpochMs))}"
                )
            },
            leadingContent = {
                Surface(
                    shape = CircleShape,
                    color = if (item.lastKnownLiveStatus) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            if (item.lastKnownLiveStatus) Icons.Default.PlayArrow else Icons.Default.History,
                            contentDescription = null,
                            tint = if (item.lastKnownLiveStatus) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            trailingContent = { Icon(Icons.Default.Refresh, contentDescription = "Search again") },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent)
        )
    }
}

@Composable
private fun SettingsScreen(viewModel: SettingsViewModel = hiltViewModel()) {
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { ScreenHeader("Settings", "Tune the LiveScope experience to your preference.") }
        item {
            SettingSurface("Appearance", Icons.Default.Palette) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ThemePreference.entries.toList()) { theme ->
                        SelectableChip(
                            label = theme.name.lowercase().replaceFirstChar { it.uppercase() },
                            selected = preferences.theme == theme,
                            onClick = { viewModel.setTheme(theme) }
                        )
                    }
                }
            }
        }
        item {
            SettingSurface("Expressive color", Icons.Default.Palette) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Use system color", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Personalize surfaces with your Android wallpaper colors when supported.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = preferences.dynamicColorEnabled, onCheckedChange = viewModel::setDynamicColor)
                }
            }
        }
        item {
            SettingSurface("Data saver", Icons.Default.DataSaverOn) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Reduce automatic media", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Avoid auto-play and defer large media to protect mobile data.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = preferences.dataSaverEnabled, onCheckedChange = viewModel::setDataSaver)
                }
            }
        }
        item {
            SettingSurface("Language & layout", Icons.Default.Language) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf("system" to "System", "en" to "English", "ar" to "العربية")) { (value, label) ->
                        SelectableChip(
                            label = label,
                            selected = preferences.languageCode == value,
                            onClick = { viewModel.setLanguage(value) }
                        )
                    }
                }
            }
        }
        item {
            SettingSurface("Privacy", Icons.Default.PrivacyTip) {
                Text(
                    "LiveScope never asks for TikTok passwords, cookies, session tokens, or private account data. Status appears only when an authorized public provider returns it.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item {
            SettingSurface("About", Icons.Default.Verified) {
                Text(
                    "LiveScope 0.1.0 · M3 Expressive design system enabled · Development mode uses clearly labelled mock data.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun SelectableChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = if (selected) {
            { Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp)) }
        } else null,
        shape = MaterialTheme.shapes.medium,
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
            selectedLeadingIconColor = MaterialTheme.colorScheme.onSecondaryContainer
        )
    )
}

@Composable
private fun SettingSurface(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                    }
                }
                Spacer(Modifier.width(12.dp))
                Text(title, style = MaterialTheme.typography.titleLarge)
            }
            content()
        }
    }
}

@Composable
private fun ScreenHeader(title: String, subtitle: String) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp)) {
        Text(title, style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(4.dp))
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ScreenColumn(title: String, subtitle: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(title, subtitle)
        Box(Modifier.weight(1f)) { content() }
    }
}

@Composable
private fun EmptyState(title: String, message: String) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
        ) {
            Column(
                modifier = Modifier.padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.tertiaryContainer, modifier = Modifier.size(64.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.StarBorder, contentDescription = null, modifier = Modifier.size(32.dp), tint = MaterialTheme.colorScheme.onTertiaryContainer)
                    }
                }
                Text(title, style = MaterialTheme.typography.titleLarge)
                Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.76f))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LiveViewerScreen(status: LiveStatus?, onBack: () -> Unit) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(status?.username ?: "Live Viewer", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = Color.Transparent)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (status == null) {
                EmptyState("Live result expired", "Search for the creator again before opening the viewer.")
            } else if (!status.playback.available || status.playback.url == null) {
                PlaybackUnavailable(status.playback.reason, status.sourceUrl)
            } else {
                Surface(
                    shape = MaterialTheme.shapes.extraLarge,
                    color = Color.Black,
                    tonalElevation = 6.dp
                ) {
                    AuthorizedVideoPlayer(status.playback.url)
                }
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Avatar(status.profileImage, status.displayName ?: status.username, 52.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(status.displayName ?: status.username, style = MaterialTheme.typography.titleLarge)
                            Text(
                                status.title ?: "LIVE",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        LiveBadge()
                    }
                }
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                ) {
                    Text(
                        "Verified source. Playback appears only because the configured provider supplied an authorized URL.",
                        modifier = Modifier.padding(14.dp),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}

@Composable
@androidx.annotation.OptIn(markerClass = [UnstableApi::class])
private fun AuthorizedVideoPlayer(url: String) {
    val context = LocalContext.current
    val player = remember(url) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(url))
            prepare()
            playWhenReady = true
        }
    }
    DisposableEffect(player) { onDispose { player.release() } }
    AndroidView(
        factory = { context ->
            PlayerView(context).apply {
                this.player = player
                useController = true
                controllerShowTimeoutMs = 3_000
            }
        },
        update = { it.player = player },
        modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(MaterialTheme.shapes.extraLarge)
    )
}

private fun formatTime(instant: Instant): String =
    DateFormat.getTimeInstance(DateFormat.SHORT).format(Date.from(instant))
