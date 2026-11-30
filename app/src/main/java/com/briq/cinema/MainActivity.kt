package com.briq.cinema

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.briq.cinema.data.preferences.ThemeMode
import com.briq.cinema.domain.model.MediaType
import com.briq.cinema.player.PlayerActivity
import com.briq.cinema.player.model.PlaybackLaunchRequest
import com.briq.cinema.ui.MainViewModel
import com.briq.cinema.ui.navigation.BriqAdaptiveShell
import com.briq.cinema.ui.navigation.BriqPrimaryTab
import com.briq.cinema.ui.navigation.BriqRoute
import com.briq.cinema.ui.screens.browse.BrowseScreen
import com.briq.cinema.ui.screens.detail.TitleDetailScreen
import com.briq.cinema.ui.screens.home.HomeScreen
import com.briq.cinema.ui.screens.library.LibraryScreen
import com.briq.cinema.ui.screens.search.SearchScreen
import com.briq.cinema.ui.screens.settings.SettingsScreen
import com.briq.cinema.ui.theme.BriqTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val mainViewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= 29) {
            window.isNavigationBarContrastEnforced = false
        }

        setContent {
            val prefs by mainViewModel.preferences.collectAsStateWithLifecycle()
            val darkTheme = when (prefs.themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }

            SideEffect {
                val insetsController = WindowCompat.getInsetsController(window, window.decorView)
                insetsController.isAppearanceLightStatusBars = !darkTheme
                insetsController.isAppearanceLightNavigationBars = !darkTheme
            }

            BriqTheme(darkTheme = darkTheme) {
                val context = LocalContext.current
                val navController = rememberNavController()
                val backStackEntry by navController.currentBackStackEntryAsState()
                val currentDestination = backStackEntry?.destination

                val launchVidyPlayer: (PlaybackLaunchRequest) -> Unit = { request ->
                    context.startActivity(
                        PlayerActivity.createVidyIntent(
                            context = context,
                            mediaType = request.mediaType,
                            externalId = request.externalId,
                            title = request.title.ifBlank {
                                formatFallbackTitle(request.mediaType, request.externalId)
                            },
                            posterUrl = request.posterUrl,
                            backdropUrl = request.backdropUrl,
                            season = request.season,
                            episode = request.episode,
                            resumeSec = request.resumeSec,
                        ),
                    )
                }

                val openDetail: (MediaType, Int) -> Unit = { mediaType, externalId ->
                    navController.navigate(
                        BriqRoute.TitleDetail(
                            mediaType = mediaType.name,
                            externalId = externalId,
                        ),
                    )
                }

                val selectedTab = when {
                    currentDestination == null -> BriqPrimaryTab.HOME
                    currentDestination.hasRoute<BriqRoute.Movies>() -> BriqPrimaryTab.MOVIES
                    currentDestination.hasRoute<BriqRoute.Shows>() -> BriqPrimaryTab.SHOWS
                    currentDestination.hasRoute<BriqRoute.Anime>() -> BriqPrimaryTab.ANIME
                    currentDestination.hasRoute<BriqRoute.Library>() -> BriqPrimaryTab.LIBRARY
                    currentDestination.hasRoute<BriqRoute.Home>() -> BriqPrimaryTab.HOME
                    else -> null
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    BriqAdaptiveShell(
                        selectedTab = selectedTab,
                        isSearchActive = currentDestination?.hasRoute<BriqRoute.Search>() == true,
                        isSettingsActive = currentDestination?.hasRoute<BriqRoute.Settings>() == true,
                        onSelectTab = { tab ->
                            navController.navigate(tab.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        onOpenSearch = {
                            navController.navigate(BriqRoute.Search) {
                                launchSingleTop = true
                            }
                        },
                        onOpenSettings = {
                            navController.navigate(BriqRoute.Settings) {
                                launchSingleTop = true
                            }
                        },
                    ) { contentPadding ->
                        NavHost(
                            navController = navController,
                            startDestination = BriqRoute.Home,
                        ) {
                            composable<BriqRoute.Home> {
                                HomeScreen(
                                    contentPadding = contentPadding,
                                    onOpenDetail = openDetail,
                                    onPlayItem = launchVidyPlayer,
                                    onSelectGenre = { genre ->
                                        navController.navigate(BriqRoute.Movies(genreId = genre.id)) {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                        }
                                    },
                                )
                            }

                            composable<BriqRoute.Movies> { entry ->
                                val route = entry.toRoute<BriqRoute.Movies>()
                                BrowseScreen(
                                    mediaType = MediaType.MOVIE,
                                    onOpenDetail = openDetail,
                                    contentPadding = contentPadding,
                                    initialGenreId = route.genreId,
                                )
                            }

                            composable<BriqRoute.Shows> { entry ->
                                val route = entry.toRoute<BriqRoute.Shows>()
                                BrowseScreen(
                                    mediaType = MediaType.TV,
                                    onOpenDetail = openDetail,
                                    contentPadding = contentPadding,
                                    initialGenreId = route.genreId,
                                )
                            }

                            composable<BriqRoute.Anime> { entry ->
                                val route = entry.toRoute<BriqRoute.Anime>()
                                BrowseScreen(
                                    mediaType = MediaType.ANIME,
                                    onOpenDetail = openDetail,
                                    contentPadding = contentPadding,
                                    initialGenreId = route.genreId,
                                )
                            }

                            composable<BriqRoute.Library> {
                                LibraryScreen(
                                    contentPadding = contentPadding,
                                    onOpenDetail = openDetail,
                                    onResumeItem = launchVidyPlayer,
                                )
                            }

                            composable<BriqRoute.Search> {
                                SearchScreen(
                                    onOpenDetail = openDetail,
                                    contentPadding = contentPadding,
                                )
                            }

                            composable<BriqRoute.Settings> {
                                SettingsScreen(
                                    contentPadding = contentPadding,
                                )
                            }

                            composable<BriqRoute.TitleDetail> {
                                TitleDetailScreen(
                                    contentPadding = contentPadding,
                                    onBack = { navController.popBackStack() },
                                    onOpenRelated = openDetail,
                                    onPlay = launchVidyPlayer,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatFallbackTitle(
    mediaType: MediaType,
    externalId: Int,
): String {
    val typeLabel = when (mediaType) {
        MediaType.MOVIE -> "Movie"
        MediaType.TV -> "Series"
        MediaType.ANIME -> "Anime"
    }
    return "$typeLabel #$externalId"
}
