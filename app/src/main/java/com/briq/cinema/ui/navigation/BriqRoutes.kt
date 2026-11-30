package com.briq.cinema.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.ui.graphics.vector.ImageVector
import kotlinx.serialization.Serializable

@Serializable
sealed interface BriqRoute {
    @Serializable
    data object Home : BriqRoute

    @Serializable
    data class Movies(
        val genreId: String? = null,
    ) : BriqRoute

    @Serializable
    data class Shows(
        val genreId: String? = null,
    ) : BriqRoute

    @Serializable
    data class Anime(
        val genreId: String? = null,
    ) : BriqRoute

    @Serializable
    data object Library : BriqRoute

    @Serializable
    data object Search : BriqRoute

    @Serializable
    data object Settings : BriqRoute

    @Serializable
    data class TitleDetail(
        val mediaType: String,
        val externalId: Int,
    ) : BriqRoute
}

enum class BriqPrimaryTab(
    val label: String,
    val icon: ImageVector,
    val route: BriqRoute,
) {
    HOME("Home", Icons.Rounded.Home, BriqRoute.Home),
    MOVIES("Movies", Icons.Rounded.Movie, BriqRoute.Movies()),
    SHOWS("Shows", Icons.Rounded.Tv, BriqRoute.Shows()),
    ANIME("Anime", Icons.Rounded.Animation, BriqRoute.Anime()),
    LIBRARY("Library", Icons.Rounded.Bookmarks, BriqRoute.Library),
}
