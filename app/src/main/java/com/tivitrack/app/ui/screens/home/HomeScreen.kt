package com.tivitrack.app.ui.screens.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.tivitrack.app.R
import com.tivitrack.app.data.cache.HomeImageKind
import com.tivitrack.app.domain.model.FeaturedShowcaseCard
import com.tivitrack.app.domain.model.HeroMediaItem
import com.tivitrack.app.domain.model.MediaSummary
import com.tivitrack.app.domain.model.MediaType
import com.tivitrack.app.domain.model.WatchStatus
import com.tivitrack.app.ui.components.shimmerEffect
import kotlinx.coroutines.delay
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HomeScreen(
    uiState: HomeUiState,
    userName: String,
    bottomBarPadding: Dp,
    resolveImageModel: (HomeImageKind, String?) -> Any?,
    onRetry: () -> Unit,
    onNavigateToDetail: (MediaType, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var showAppTitleInTopBar by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (!showAppTitleInTopBar) {
            delay(5_000L)
            showAppTitleInTopBar = true
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        when {
            uiState.isLoading && uiState.feed == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = bottomBarPadding),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "Cargando cartelera...",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            uiState.errorMessage != null && uiState.feed == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp, vertical = 24.dp)
                        .padding(bottom = bottomBarPadding),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = MaterialTheme.shapes.extraLarge,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Text(
                                text = "Error al conectar con TMDb",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = uiState.errorMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Button(
                                onClick = onRetry,
                                shape = MaterialTheme.shapes.medium
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Reintentar")
                            }
                        }
                    }
                }
            }

            uiState.feed != null -> {
                val feed = uiState.feed
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = bottomBarPadding + 28.dp),
                    verticalArrangement = Arrangement.spacedBy(28.dp)
                ) {
                    if (feed.heroItems.isNotEmpty()) {
                        item(key = "hero_carousel") {
                            HeroCarousel(
                                items = feed.heroItems,
                                resolveImageModel = resolveImageModel,
                                onNavigateToDetail = onNavigateToDetail
                            )
                        }
                    }

                    if (feed.trendingToday.isNotEmpty()) {
                        item(key = "trending_today") {
                            MediaPosterCarouselSection(
                                title = "En boca de todos hoy",
                                items = feed.trendingToday,
                                trackedStatusMap = uiState.trackedStatusMap,
                                resolveImageModel = resolveImageModel,
                                onNavigateToDetail = onNavigateToDetail
                            )
                        }
                    }

                    if (feed.trendingWeek.isNotEmpty()) {
                        item(key = "trending_week") {
                            MediaPosterCarouselSection(
                                title = "Lo más visto de la semana",
                                items = feed.trendingWeek,
                                trackedStatusMap = uiState.trackedStatusMap,
                                resolveImageModel = resolveImageModel,
                                onNavigateToDetail = onNavigateToDetail
                            )
                        }
                    }

                    if (feed.featuredRandomMovie != null) {
                        item(key = "featured_random_movie") {
                            FeaturedShowcaseBackdropCard(
                                item = feed.featuredRandomMovie,
                                resolveImageModel = resolveImageModel,
                                onClick = {
                                    onNavigateToDetail(
                                        feed.featuredRandomMovie.mediaType,
                                        feed.featuredRandomMovie.id
                                    )
                                }
                            )
                        }
                    }

                    if (feed.popularMovies.isNotEmpty()) {
                        item(key = "popular_movies") {
                            MediaPosterCarouselSection(
                                title = "Películas del momento",
                                items = feed.popularMovies,
                                trackedStatusMap = uiState.trackedStatusMap,
                                resolveImageModel = resolveImageModel,
                                onNavigateToDetail = onNavigateToDetail
                            )
                        }
                    }

                    if (feed.popularTv.isNotEmpty()) {
                        item(key = "popular_tv") {
                            MediaPosterCarouselSection(
                                title = "Series que todos ven",
                                items = feed.popularTv,
                                trackedStatusMap = uiState.trackedStatusMap,
                                resolveImageModel = resolveImageModel,
                                onNavigateToDetail = onNavigateToDetail
                            )
                        }
                    }

                    if (feed.featuredRandomTv != null) {
                        item(key = "featured_random_tv") {
                            FeaturedShowcaseBackdropCard(
                                item = feed.featuredRandomTv,
                                resolveImageModel = resolveImageModel,
                                onClick = {
                                    onNavigateToDetail(
                                        feed.featuredRandomTv.mediaType,
                                        feed.featuredRandomTv.id
                                    )
                                }
                            )
                        }
                    }

                    if (feed.nowPlayingMovies.isNotEmpty()) {
                        item(key = "now_playing_movies") {
                            MediaPosterCarouselSection(
                                title = "Actualmente en cines",
                                items = feed.nowPlayingMovies,
                                trackedStatusMap = uiState.trackedStatusMap,
                                resolveImageModel = resolveImageModel,
                                onNavigateToDetail = onNavigateToDetail
                            )
                        }
                    }

                    if (feed.onTheAirTv.isNotEmpty()) {
                        item(key = "on_the_air_tv") {
                            MediaPosterCarouselSection(
                                title = "Nuevos lanzamientos en TV",
                                items = feed.onTheAirTv,
                                trackedStatusMap = uiState.trackedStatusMap,
                                resolveImageModel = resolveImageModel,
                                onNavigateToDetail = onNavigateToDetail
                            )
                        }
                    }

                    if (feed.topRatedMustWatchTv.isNotEmpty()) {
                        item(key = "top_rated_must_watch") {
                            MediaPosterCarouselSection(
                                title = "Imprescindibles mejor valoradas",
                                items = feed.topRatedMustWatchTv,
                                trackedStatusMap = uiState.trackedStatusMap,
                                resolveImageModel = resolveImageModel,
                                onNavigateToDetail = onNavigateToDetail
                            )
                        }
                    }

                    if (feed.hiddenGemTv.isNotEmpty()) {
                        item(key = "hidden_gems_tv") {
                            MediaPosterCarouselSection(
                                title = "Joyas ocultas por descubrir",
                                items = feed.hiddenGemTv,
                                trackedStatusMap = uiState.trackedStatusMap,
                                resolveImageModel = resolveImageModel,
                                onNavigateToDetail = onNavigateToDetail
                            )
                        }
                    }

                    if (feed.criticallyAcclaimedTv.isNotEmpty()) {
                        item(key = "critically_acclaimed_tv") {
                            MediaPosterCarouselSection(
                                title = "Aclamadas por la crítica",
                                items = feed.criticallyAcclaimedTv,
                                trackedStatusMap = uiState.trackedStatusMap,
                                resolveImageModel = resolveImageModel,
                                onNavigateToDetail = onNavigateToDetail
                            )
                        }
                    }
                }
            }
        }

        FixedInvisibleTopBar(
            userName = userName,
            showAppTitle = showAppTitleInTopBar,
            modifier = Modifier.align(Alignment.TopCenter)
        )

        FloatingSyncStatusPill(
            state = uiState.syncPillState,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 58.dp, start = 16.dp, end = 16.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FixedInvisibleTopBar(
    userName: String,
    showAppTitle: Boolean,
    modifier: Modifier = Modifier
) {
    val greeting = remember(userName) { resolveGreetingForHour(userName) }
    val motionScheme = MaterialTheme.motionScheme
    val textShadow = Shadow(
        color = Color.Black.copy(alpha = 0.72f),
        offset = Offset(0f, 2f),
        blurRadius = 10f
    )
    val topScrim = Brush.verticalGradient(
        colors = listOf(
            Color.Black.copy(alpha = 0.56f),
            Color.Black.copy(alpha = 0.22f),
            Color.Transparent
        )
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(topScrim)
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        AnimatedContent(
            targetState = showAppTitle,
            transitionSpec = {
                (fadeIn(motionScheme.slowEffectsSpec()) +
                    slideInVertically(motionScheme.defaultSpatialSpec()) { it / 3 } +
                    scaleIn(initialScale = 0.94f, animationSpec = motionScheme.defaultSpatialSpec())) togetherWith
                    (fadeOut(motionScheme.defaultEffectsSpec()) +
                        slideOutVertically(motionScheme.defaultSpatialSpec()) { -it / 3 } +
                        scaleOut(targetScale = 0.96f, animationSpec = motionScheme.defaultSpatialSpec()))
            },
            label = "TopOverlayTitle",
            modifier = Modifier.fillMaxWidth()
        ) { isTitleVisible ->
            if (!isTitleVisible) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        text = greeting,
                        style = MaterialTheme.typography.titleLarge.copy(shadow = textShadow),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier.size(30.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_tivitrack_logo),
                                contentDescription = null,
                                colorFilter = ColorFilter.tint(Color.Black.copy(alpha = 0.55f)),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .offset(y = 1.5.dp)
                            )
                            Image(
                                painter = painterResource(id = R.drawable.ic_tivitrack_logo),
                                contentDescription = null,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Text(
                            text = "tivi track",
                            style = MaterialTheme.typography.titleLarge.copy(shadow = textShadow),
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FloatingSyncStatusPill(
    state: HomeSyncPillState,
    modifier: Modifier = Modifier
) {
    val motionScheme = MaterialTheme.motionScheme
    AnimatedVisibility(
        visible = state != HomeSyncPillState.HIDDEN,
        enter = fadeIn(motionScheme.fastEffectsSpec()) +
            slideInVertically(motionScheme.fastSpatialSpec()) { -it },
        exit = fadeOut(motionScheme.fastEffectsSpec()) +
            slideOutVertically(motionScheme.fastSpatialSpec()) { -it },
        modifier = modifier
    ) {
        val containerColor = when (state) {
            HomeSyncPillState.UPDATED -> MaterialTheme.colorScheme.secondaryContainer
            HomeSyncPillState.OFFLINE_CACHED -> MaterialTheme.colorScheme.surfaceContainerHigh
            HomeSyncPillState.UPDATING,
            HomeSyncPillState.HIDDEN -> MaterialTheme.colorScheme.surfaceContainerHigh
        }
        val contentColor = when (state) {
            HomeSyncPillState.UPDATED -> MaterialTheme.colorScheme.onSecondaryContainer
            HomeSyncPillState.OFFLINE_CACHED,
            HomeSyncPillState.UPDATING,
            HomeSyncPillState.HIDDEN -> MaterialTheme.colorScheme.onSurface
        }

        Surface(
            shape = CircleShape,
            color = containerColor.copy(alpha = 0.94f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shadowElevation = 6.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when (state) {
                    HomeSyncPillState.UPDATING -> {
                        CircularProgressIndicator(
                            modifier = Modifier.size(15.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Actualizando catálogo...",
                            style = MaterialTheme.typography.labelMedium,
                            color = contentColor
                        )
                    }

                    HomeSyncPillState.UPDATED -> {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = contentColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Catálogo actualizado",
                            style = MaterialTheme.typography.labelMedium,
                            color = contentColor
                        )
                    }

                    HomeSyncPillState.OFFLINE_CACHED -> {
                        Icon(
                            imageVector = Icons.Rounded.CloudOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Sin conexión · Mostrando catálogo guardado",
                            style = MaterialTheme.typography.labelMedium,
                            color = contentColor
                        )
                    }

                    HomeSyncPillState.HIDDEN -> Unit
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
private fun HeroCarousel(
    items: List<HeroMediaItem>,
    resolveImageModel: (HomeImageKind, String?) -> Any?,
    onNavigateToDetail: (MediaType, Int) -> Unit
) {
    val pagerState = rememberPagerState(pageCount = { items.size })
    val motionScheme = MaterialTheme.motionScheme
    val backgroundColor = MaterialTheme.colorScheme.background

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxWidth()
        ) { pageIndex ->
            val item = items[pageIndex]
            var isBackdropLoading by remember(item.id, item.mediaType) { mutableStateOf(true) }
            var logoLoadFailed by remember(item.id, item.mediaType) { mutableStateOf(false) }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(500.dp)
            ) {
                if (isBackdropLoading) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .shimmerEffect()
                    )
                }

                AsyncImage(
                    model = resolveImageModel(HomeImageKind.BACKDROP, item.backdropPath),
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    onSuccess = { isBackdropLoading = false },
                    onError = { isBackdropLoading = false },
                    modifier = Modifier.fillMaxSize()
                )

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Black.copy(alpha = 0.25f),
                                0.45f to Color.Transparent,
                                0.72f to backgroundColor.copy(alpha = 0.75f),
                                1.0f to backgroundColor
                            )
                        )
                )

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val logoModel = resolveImageModel(HomeImageKind.LOGO, item.logoPath)
                    if (logoModel != null && !logoLoadFailed) {
                        AsyncImage(
                            model = logoModel,
                            contentDescription = item.title,
                            contentScale = ContentScale.Fit,
                            alignment = Alignment.CenterStart,
                            onError = { logoLoadFailed = true },
                            modifier = Modifier
                                .fillMaxWidth(0.68f)
                                .height(68.dp)
                        )
                    } else {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (item.voteAverage > 0.0) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Star,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = String.format(Locale.US, "%.1f", item.voteAverage),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            }
                        }

                        if (item.releaseYear != null) {
                            Text(
                                text = item.releaseYear,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        val durationOrSeasons = when {
                            item.runtimeMinutes != null -> "${item.runtimeMinutes} min"
                            item.seasonsCount != null -> {
                                if (item.seasonsCount == 1) {
                                    "1 temporada"
                                } else {
                                    "${item.seasonsCount} temporadas"
                                }
                            }
                            else -> null
                        }
                        if (durationOrSeasons != null) {
                            Text(
                                text = durationOrSeasons,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (item.genres.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            item.genres.forEach { genreName ->
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.88f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Text(
                                        text = genreName,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }

                    Button(
                        onClick = { onNavigateToDetail(item.mediaType, item.id) },
                        shape = MaterialTheme.shapes.large
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Más información",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(items.size) { index ->
                val isSelected = pagerState.currentPage == index
                val indicatorWidth by animateDpAsState(
                    targetValue = if (isSelected) 24.dp else 7.dp,
                    animationSpec = motionScheme.fastSpatialSpec(),
                    label = "HeroIndicatorWidth"
                )
                val indicatorColor by animateColorAsState(
                    targetValue = if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    },
                    animationSpec = motionScheme.fastEffectsSpec(),
                    label = "HeroIndicatorColor"
                )
                Box(
                    modifier = Modifier
                        .padding(horizontal = 3.dp)
                        .height(7.dp)
                        .width(indicatorWidth)
                        .clip(CircleShape)
                        .background(indicatorColor)
                )
            }
        }
    }
}

@Composable
private fun MediaPosterCarouselSection(
    title: String,
    items: List<MediaSummary>,
    trackedStatusMap: Map<Pair<Int, MediaType>, WatchStatus>,
    resolveImageModel: (HomeImageKind, String?) -> Any?,
    onNavigateToDetail: (MediaType, Int) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(horizontal = 20.dp)
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(
                items = items,
                key = { item -> "${item.mediaType.name}_${item.id}" }
            ) { media ->
                PosterMediaCard(
                    item = media,
                    watchStatus = trackedStatusMap[media.id to media.mediaType],
                    resolveImageModel = resolveImageModel,
                    onClick = { onNavigateToDetail(media.mediaType, media.id) }
                )
            }
        }
    }
}

private val PendingStatusAccent = Color(0xFFFFC107)
private val CompletedStatusAccent = Color(0xFF4CAF50)

@Composable
private fun PosterMediaCard(
    item: MediaSummary,
    watchStatus: WatchStatus?,
    resolveImageModel: (HomeImageKind, String?) -> Any?,
    onClick: () -> Unit
) {
    var isPosterLoading by remember(item.id, item.mediaType) { mutableStateOf(true) }

    Box(
        modifier = Modifier
            .width(126.dp)
            .aspectRatio(2f / 3f)
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = onClick)
    ) {
        if (isPosterLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .shimmerEffect()
            )
        }

        AsyncImage(
            model = resolveImageModel(HomeImageKind.POSTER, item.posterPath),
            contentDescription = item.title,
            contentScale = ContentScale.Crop,
            onSuccess = { isPosterLoading = false },
            onError = { isPosterLoading = false },
            modifier = Modifier.fillMaxSize()
        )

        if (watchStatus != null) {
            val statusAccent = when (watchStatus) {
                WatchStatus.PENDING -> PendingStatusAccent
                WatchStatus.WATCHING -> MaterialTheme.colorScheme.secondary
                WatchStatus.COMPLETED -> CompletedStatusAccent
            }
            val statusIcon = when (watchStatus) {
                WatchStatus.PENDING -> Icons.Rounded.Schedule
                WatchStatus.WATCHING -> Icons.Rounded.PlayCircle
                WatchStatus.COMPLETED -> Icons.Rounded.CheckCircle
            }
            val statusDescription = when (watchStatus) {
                WatchStatus.PENDING -> "Pendiente"
                WatchStatus.WATCHING -> "Viendo"
                WatchStatus.COMPLETED -> "Completada"
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(74.dp)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            0.0f to statusAccent.copy(alpha = 0.72f),
                            0.55f to statusAccent.copy(alpha = 0.24f),
                            1.0f to Color.Transparent
                        )
                    )
            )

            Surface(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.86f),
                border = BorderStroke(1.dp, statusAccent.copy(alpha = 0.68f))
            ) {
                Box(
                    modifier = Modifier.padding(4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = statusIcon,
                        contentDescription = statusDescription,
                        tint = statusAccent,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }

        if (item.voteAverage > 0.0) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp),
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.86f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = String.format(Locale.US, "%.1f", item.voteAverage),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun FeaturedShowcaseBackdropCard(
    item: FeaturedShowcaseCard,
    resolveImageModel: (HomeImageKind, String?) -> Any?,
    onClick: () -> Unit
) {
    var isBackdropLoading by remember(item.id, item.mediaType) { mutableStateOf(true) }
    var logoLoadFailed by remember(item.id, item.mediaType) { mutableStateOf(false) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .aspectRatio(16f / 9f)
            .clip(MaterialTheme.shapes.extraLarge)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (isBackdropLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .shimmerEffect()
                )
            }

            AsyncImage(
                model = resolveImageModel(HomeImageKind.BACKDROP, item.backdropPath),
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                onSuccess = { isBackdropLoading = false },
                onError = { isBackdropLoading = false },
                modifier = Modifier.fillMaxSize()
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.35f to Color.Black.copy(alpha = 0.2f),
                            1.0f to Color.Black.copy(alpha = 0.88f)
                        )
                    )
            )

            if (item.voteAverage > 0.0) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp),
                    shape = MaterialTheme.shapes.small,
                    color = Color.Black.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = String.format(Locale.US, "%.1f", item.voteAverage),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val logoModel = resolveImageModel(HomeImageKind.LOGO, item.logoPath)
                if (logoModel != null && !logoLoadFailed) {
                    AsyncImage(
                        model = logoModel,
                        contentDescription = item.title,
                        contentScale = ContentScale.Fit,
                        alignment = Alignment.CenterStart,
                        onError = { logoLoadFailed = true },
                        modifier = Modifier
                            .fillMaxWidth(0.58f)
                            .height(44.dp)
                    )
                } else {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                val metaParts = listOfNotNull(
                    item.releaseYear,
                    item.primaryGenreName
                )
                if (metaParts.isNotEmpty()) {
                    Text(
                        text = metaParts.joinToString(" · "),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.84f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

private fun resolveGreetingForHour(userName: String): String {
    val cleanName = userName.trim()
    val namePart = if (cleanName.isNotEmpty()) ", $cleanName" else ""
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when (hour) {
        in 5..11 -> "Buenos días$namePart ☀️"
        in 12..18 -> "Buenas tardes$namePart 🌤️"
        else -> "Buenas noches$namePart 🌙"
    }
}
