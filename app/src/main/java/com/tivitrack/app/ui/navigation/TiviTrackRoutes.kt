package com.tivitrack.app.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.ui.graphics.vector.ImageVector
import com.tivitrack.app.domain.model.MediaType

object TiviTrackRoutes {
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val SEARCH = "search"
    const val LIBRARY = "library"
    const val SETTINGS = "settings"
    const val DETAIL_ARG_MEDIA_TYPE = "mediaType"
    const val DETAIL_ARG_MEDIA_ID = "mediaId"
    const val DETAIL_PATTERN = "detail/{$DETAIL_ARG_MEDIA_TYPE}/{$DETAIL_ARG_MEDIA_ID}"

    fun detailRoute(mediaType: MediaType, mediaId: Int): String =
        "detail/${mediaType.name}/$mediaId"
}

enum class TopLevelDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME(
        route = TiviTrackRoutes.HOME,
        label = "Inicio",
        selectedIcon = Icons.Rounded.Home,
        unselectedIcon = Icons.Outlined.Home
    ),
    SEARCH(
        route = TiviTrackRoutes.SEARCH,
        label = "Buscar",
        selectedIcon = Icons.Rounded.Search,
        unselectedIcon = Icons.Outlined.Search
    ),
    LIBRARY(
        route = TiviTrackRoutes.LIBRARY,
        label = "Biblioteca",
        selectedIcon = Icons.Rounded.Bookmarks,
        unselectedIcon = Icons.Outlined.Bookmarks
    ),
    SETTINGS(
        route = TiviTrackRoutes.SETTINGS,
        label = "Ajustes",
        selectedIcon = Icons.Rounded.Settings,
        unselectedIcon = Icons.Outlined.Settings
    )
}
