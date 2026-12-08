package com.tivitrack.app.ui.navigation

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.tivitrack.app.AppUiState
import com.tivitrack.app.domain.model.MediaType
import com.tivitrack.app.ui.screens.detail.DetailScreen
import com.tivitrack.app.ui.screens.detail.DetailViewModel
import com.tivitrack.app.ui.screens.home.HomeScreen
import com.tivitrack.app.ui.screens.home.HomeViewModel
import com.tivitrack.app.ui.screens.library.LibraryScreen
import com.tivitrack.app.ui.screens.library.LibraryViewModel
import com.tivitrack.app.ui.screens.onboarding.OnboardingScreen
import com.tivitrack.app.ui.screens.onboarding.OnboardingViewModel
import com.tivitrack.app.ui.screens.search.SearchScreen
import com.tivitrack.app.ui.screens.search.SearchViewModel
import com.tivitrack.app.ui.screens.settings.SettingsScreen
import com.tivitrack.app.ui.screens.settings.SettingsViewModel

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TiviTrackNavHost(
    appUiState: AppUiState,
    onCompleteOnboarding: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = TopLevelDestination.entries.any { it.route == currentRoute }
    val startDestination = remember {
        if (appUiState.userProfile.onboardingCompleted) {
            TiviTrackRoutes.HOME
        } else {
            TiviTrackRoutes.ONBOARDING
        }
    }
    val motionScheme = MaterialTheme.motionScheme

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                ) {
                    TopLevelDestination.entries.forEach { destination ->
                        val isSelected = currentRoute == destination.route
                        NavigationBarItem(
                            selected = isSelected,
                            onClick = {
                                navController.navigate(destination.route) {
                                    popUpTo(TiviTrackRoutes.HOME) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = if (isSelected) {
                                        destination.selectedIcon
                                    } else {
                                        destination.unselectedIcon
                                    },
                                    contentDescription = destination.label
                                )
                            },
                            label = {
                                Text(
                                    text = destination.label,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = startDestination,
            enterTransition = { fadeIn(motionScheme.fastEffectsSpec()) },
            exitTransition = { fadeOut(motionScheme.fastEffectsSpec()) },
            popEnterTransition = { fadeIn(motionScheme.fastEffectsSpec()) },
            popExitTransition = { fadeOut(motionScheme.fastEffectsSpec()) }
        ) {
            composable(route = TiviTrackRoutes.ONBOARDING) {
                val appContext = LocalContext.current.applicationContext
                val onboardingViewModel: OnboardingViewModel = viewModel(
                    factory = OnboardingViewModel.factory(appContext)
                )
                val restoreState by onboardingViewModel.restoreState.collectAsStateWithLifecycle()

                OnboardingScreen(
                    restoreState = restoreState,
                    onBackupFileSelected = onboardingViewModel::onBackupFileSelected,
                    onDismissRestoreDialog = onboardingViewModel::dismissRestoreDialog,
                    onConfirmRestore = { password ->
                        onboardingViewModel.confirmRestore(password) {
                            navController.navigate(TiviTrackRoutes.HOME) {
                                popUpTo(TiviTrackRoutes.ONBOARDING) { inclusive = true }
                                launchSingleTop = true
                            }
                        }
                    },
                    onCompleteOnboarding = { name ->
                        onCompleteOnboarding(name)
                        navController.navigate(TiviTrackRoutes.HOME) {
                            popUpTo(TiviTrackRoutes.ONBOARDING) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                )
            }

            composable(route = TiviTrackRoutes.HOME) {
                val appContext = LocalContext.current.applicationContext
                val homeViewModel: HomeViewModel = viewModel(
                    factory = HomeViewModel.factory(appContext)
                )
                val homeUiState by homeViewModel.uiState.collectAsStateWithLifecycle()

                HomeScreen(
                    uiState = homeUiState,
                    userName = appUiState.userProfile.name,
                    bottomBarPadding = innerPadding.calculateBottomPadding(),
                    resolveImageModel = homeViewModel::resolveImageModel,
                    onRetry = homeViewModel::refresh,
                    onNavigateToDetail = { mediaType, mediaId ->
                        navController.navigate(TiviTrackRoutes.detailRoute(mediaType, mediaId))
                    }
                )
            }

            composable(route = TiviTrackRoutes.SEARCH) {
                val searchViewModel: SearchViewModel = viewModel(
                    factory = SearchViewModel.factory()
                )
                val searchUiState by searchViewModel.uiState.collectAsStateWithLifecycle()

                SearchScreen(
                    uiState = searchUiState,
                    bottomBarPadding = innerPadding.calculateBottomPadding(),
                    onQueryChange = searchViewModel::onQueryChange,
                    onClearQuery = searchViewModel::clearQuery,
                    onFilterSelected = searchViewModel::onFilterSelected,
                    onRetry = searchViewModel::retry,
                    onNavigateToDetail = { mediaType, mediaId ->
                        navController.navigate(TiviTrackRoutes.detailRoute(mediaType, mediaId))
                    }
                )
            }

            composable(route = TiviTrackRoutes.LIBRARY) {
                val appContext = LocalContext.current.applicationContext
                val libraryViewModel: LibraryViewModel = viewModel(
                    factory = LibraryViewModel.factory(appContext)
                )
                val libraryUiState by libraryViewModel.uiState.collectAsStateWithLifecycle()

                LibraryScreen(
                    uiState = libraryUiState,
                    bottomBarPadding = innerPadding.calculateBottomPadding(),
                    onSearchQueryChange = libraryViewModel::onSearchQueryChange,
                    onClearSearchQuery = libraryViewModel::clearSearchQuery,
                    onTypeFilterSelected = libraryViewModel::onTypeFilterSelected,
                    onStatusFilterSelected = libraryViewModel::onStatusFilterSelected,
                    onNavigateToDetail = { mediaType, mediaId ->
                        navController.navigate(TiviTrackRoutes.detailRoute(mediaType, mediaId))
                    }
                )
            }

            composable(route = TiviTrackRoutes.SETTINGS) {
                val appContext = LocalContext.current.applicationContext
                val settingsViewModel: SettingsViewModel = viewModel(
                    factory = SettingsViewModel.factory(appContext)
                )
                val settingsUiState by settingsViewModel.uiState.collectAsStateWithLifecycle()

                SettingsScreen(
                    uiState = settingsUiState,
                    bottomBarPadding = innerPadding.calculateBottomPadding(),
                    onUpdateUserName = settingsViewModel::updateUserName,
                    onExportLocationSelected = settingsViewModel::onExportLocationSelected,
                    onDismissExportDialog = settingsViewModel::dismissExportDialog,
                    onConfirmExport = settingsViewModel::confirmExport,
                    onImportFileSelected = settingsViewModel::onImportFileSelected,
                    onDismissImportDialog = settingsViewModel::dismissImportDialog,
                    onConfirmImport = settingsViewModel::confirmImport,
                    onClearImageCache = settingsViewModel::clearImageCache,
                    onResetLibrary = settingsViewModel::resetLibrary,
                    onConsumeStatusMessage = settingsViewModel::consumeStatusMessage
                )
            }

            composable(
                route = TiviTrackRoutes.DETAIL_PATTERN,
                arguments = listOf(
                    navArgument(TiviTrackRoutes.DETAIL_ARG_MEDIA_TYPE) {
                        type = NavType.StringType
                    },
                    navArgument(TiviTrackRoutes.DETAIL_ARG_MEDIA_ID) {
                        type = NavType.IntType
                    }
                )
            ) { entry ->
                val rawMediaType = entry.arguments?.getString(TiviTrackRoutes.DETAIL_ARG_MEDIA_TYPE)
                    ?: MediaType.MOVIE.name
                val mediaType = MediaType.valueOf(rawMediaType)
                val mediaId = entry.arguments?.getInt(TiviTrackRoutes.DETAIL_ARG_MEDIA_ID) ?: 0

                val appContext = LocalContext.current.applicationContext
                val detailViewModel: DetailViewModel = viewModel(
                    key = "${mediaType.name}_$mediaId",
                    factory = DetailViewModel.factory(
                        context = appContext,
                        mediaType = mediaType,
                        mediaId = mediaId
                    )
                )
                val detailUiState by detailViewModel.uiState.collectAsStateWithLifecycle()

                DetailScreen(
                    uiState = detailUiState,
                    onBack = { navController.popBackStack() },
                    onRetry = detailViewModel::retry,
                    onStatusSelected = detailViewModel::onStatusSelected,
                    onSelectSeason = detailViewModel::selectSeason,
                    onLoadMoreEpisodes = detailViewModel::loadMoreEpisodes,
                    onEpisodeToggleClicked = detailViewModel::onEpisodeToggleClicked,
                    onMarkSeasonWatchedClicked = detailViewModel::onMarkSeasonWatchedClicked,
                    onUnmarkSeasonClicked = detailViewModel::onUnmarkSeasonClicked,
                    onDismissCompletionDialog = detailViewModel::dismissCompletionDialog,
                    onConfirmCompletionDateTime = detailViewModel::confirmCompletionDateTime,
                    onConsumeActionError = detailViewModel::consumeActionError
                )
            }
        }
    }
}
