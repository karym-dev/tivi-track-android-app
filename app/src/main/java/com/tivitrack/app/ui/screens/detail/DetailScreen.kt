package com.tivitrack.app.ui.screens.detail

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.tivitrack.app.data.remote.TmdbImageUtils
import com.tivitrack.app.domain.model.CastMember
import com.tivitrack.app.domain.model.EpisodeItem
import com.tivitrack.app.domain.model.MediaDetail
import com.tivitrack.app.domain.model.MediaType
import com.tivitrack.app.domain.model.ProductionCompany
import com.tivitrack.app.domain.model.SeasonInfo
import com.tivitrack.app.domain.model.WatchStatus
import com.tivitrack.app.domain.util.DateUtils
import java.util.Locale

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DetailScreen(
    uiState: DetailUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onStatusSelected: (WatchStatus) -> Unit,
    onSelectSeason: (Int) -> Unit,
    onLoadMoreEpisodes: () -> Unit,
    onEpisodeToggleClicked: (EpisodeItem) -> Unit,
    onMarkSeasonWatchedClicked: (Int) -> Unit,
    onUnmarkSeasonClicked: (Int) -> Unit,
    onDismissCompletionDialog: () -> Unit,
    onConfirmCompletionDateTime: (Long) -> Unit,
    onConsumeActionError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.actionErrorMessage) {
        val message = uiState.actionErrorMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        onConsumeActionError()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        when {
            uiState.isLoading && uiState.detail == null -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }

            uiState.errorMessage != null && uiState.detail == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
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
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Text(
                                text = "Error al cargar el detalle",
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

            uiState.detail != null -> {
                val detail = uiState.detail
                val currentStatus = uiState.trackedMedia?.status
                val selectedSeasonNumber = uiState.selectedSeasonNumber

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding(),
                    contentPadding = PaddingValues(bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    item(key = "detail_header") {
                        DetailHeader(detail = detail)
                    }

                    if (detail.mediaType == MediaType.TV && uiState.watchedAiredCount > 0) {
                        item(key = "series_progress") {
                            SeriesProgressCard(
                                watchedAiredCount = uiState.displayedWatchedAiredCount,
                                airedEpisodesCount = uiState.airedEpisodesCount,
                                progressFraction = uiState.seriesProgressFraction,
                                progressPercent = uiState.seriesProgressPercent
                            )
                        }
                    }

                    item(key = "status_selector") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (uiState.isSavingCompletion) {
                                LinearProgressIndicator(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp)
                                )
                            }
                            TrackingStatusSelector(
                                mediaType = detail.mediaType,
                                releaseDate = detail.releaseDate,
                                currentStatus = currentStatus,
                                hasWatchedEpisodes = uiState.watchedEpisodeKeys.isNotEmpty(),
                                isSaving = uiState.isSavingCompletion,
                                onStatusSelected = onStatusSelected
                            )
                        }
                    }

                    if (detail.overview.isNotBlank()) {
                        item(key = "overview") {
                            ExpandableSynopsisSection(overview = detail.overview)
                        }
                    }

                    if (detail.mediaType == MediaType.TV && detail.seasons.isNotEmpty()) {
                        item(key = "seasons_header") {
                            val airedInSeason = uiState.seasonEpisodes.filter { it.isAired }
                            val hasAiredEpisodesInSeason = airedInSeason.isNotEmpty()
                            val isSeasonFullyWatched = hasAiredEpisodesInSeason &&
                                airedInSeason.all { ep ->
                                    (ep.seasonNumber to ep.episodeNumber) in uiState.watchedEpisodeKeys
                                }
                            val hasWatchedEpisodesInSeason = uiState.seasonEpisodes.any { ep ->
                                (ep.seasonNumber to ep.episodeNumber) in uiState.watchedEpisodeKeys
                            }

                            SeasonsHeaderAndSelector(
                                seasons = detail.seasons,
                                selectedSeasonNumber = selectedSeasonNumber,
                                hasAiredEpisodesInSeason = hasAiredEpisodesInSeason,
                                isSeasonFullyWatched = isSeasonFullyWatched,
                                hasWatchedEpisodesInSeason = hasWatchedEpisodesInSeason,
                                isSaving = uiState.isSavingCompletion,
                                onSelectSeason = onSelectSeason,
                                onMarkSeasonWatchedClicked = {
                                    if (selectedSeasonNumber != null) {
                                        onMarkSeasonWatchedClicked(selectedSeasonNumber)
                                    }
                                },
                                onUnmarkSeasonClicked = {
                                    if (selectedSeasonNumber != null) {
                                        onUnmarkSeasonClicked(selectedSeasonNumber)
                                    }
                                }
                            )
                        }

                        if (uiState.isLoadingSeason) {
                            item(key = "episodes_loading") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(28.dp),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        } else {
                            val visibleEpisodes = uiState.seasonEpisodes.take(uiState.visibleEpisodesCount)
                            items(
                                items = visibleEpisodes,
                                key = { ep -> "ep_${ep.seasonNumber}_${ep.episodeNumber}" }
                            ) { episode ->
                                val isWatched =
                                    (episode.seasonNumber to episode.episodeNumber) in uiState.watchedEpisodeKeys
                                EpisodeRowCard(
                                    episode = episode,
                                    isWatched = isWatched,
                                    isSaving = uiState.isSavingCompletion,
                                    onToggleWatched = { onEpisodeToggleClicked(episode) }
                                )
                            }

                            val remainingCount = uiState.seasonEpisodes.size - visibleEpisodes.size
                            if (remainingCount > 0) {
                                item(key = "load_more_episodes") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 20.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        FilledTonalButton(
                                            onClick = onLoadMoreEpisodes,
                                            shape = MaterialTheme.shapes.large,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.ExpandMore,
                                                contentDescription = null,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = if (remainingCount == 1) {
                                                    "Cargar más capítulos (1 restante)"
                                                } else {
                                                    "Cargar más capítulos ($remainingCount restantes)"
                                                },
                                                style = MaterialTheme.typography.labelLarge
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (detail.cast.isNotEmpty()) {
                        item(key = "cast_section") {
                            CastSection(cast = detail.cast)
                        }
                    }

                    if (detail.productionCompanies.isNotEmpty()) {
                        item(key = "production_companies") {
                            ProductionCompaniesSection(companies = detail.productionCompanies)
                        }
                    }
                }
            }
        }

        FloatingBackButton(
            onBack = onBack,
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(16.dp)
        )

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        )

        val pendingAction = uiState.pendingCompletionAction
        if (pendingAction != null) {
            val dialogTitle = when (pendingAction) {
                PendingCompletionAction.MarkMovieWatched -> "¿Cuándo la viste?"
                PendingCompletionAction.MarkSeriesCompleted -> "¿Cuándo completaste la serie?"
                is PendingCompletionAction.MarkSeasonWatched -> "¿Cuándo terminaste la temporada?"
                is PendingCompletionAction.MarkEpisodeWatched -> "¿Cuándo viste este capítulo?"
            }
            CompletionDateTimeDialog(
                title = dialogTitle,
                onDismiss = onDismissCompletionDialog,
                onConfirm = onConfirmCompletionDateTime
            )
        }
    }
}

@Composable
private fun FloatingBackButton(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.size(44.dp),
        shape = CircleShape,
        color = Color.Black.copy(alpha = 0.54f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Volver",
                tint = Color.White
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailHeader(detail: MediaDetail) {
    var logoLoadFailed by remember(detail.id, detail.mediaType) { mutableStateOf(false) }
    val backgroundColor = MaterialTheme.colorScheme.background
    val heroImageUrl = TmdbImageUtils.backdropUrl(detail.backdropPath)
        ?: TmdbImageUtils.posterUrl(detail.posterPath)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(440.dp)
    ) {
        if (heroImageUrl != null) {
            AsyncImage(
                model = heroImageUrl,
                contentDescription = detail.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Black.copy(alpha = 0.35f),
                        0.42f to Color.Transparent,
                        0.72f to backgroundColor.copy(alpha = 0.78f),
                        1.0f to backgroundColor
                    )
                )
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val logoUrl = TmdbImageUtils.logoUrl(detail.logoPath)
            if (logoUrl != null && !logoLoadFailed) {
                AsyncImage(
                    model = logoUrl,
                    contentDescription = detail.title,
                    contentScale = ContentScale.Fit,
                    alignment = Alignment.CenterStart,
                    onError = { logoLoadFailed = true },
                    modifier = Modifier
                        .fillMaxWidth(0.72f)
                        .height(68.dp)
                )
            } else {
                Text(
                    text = detail.title,
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            val fullReleaseDate = DateUtils.formatFullSpanishDate(detail.releaseDate)
            if (fullReleaseDate != null) {
                Text(
                    text = fullReleaseDate,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (detail.voteAverage > 0.0) {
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
                            text = String.format(Locale.US, "%.1f", detail.voteAverage),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }

                val durationOrSeasons = when {
                    detail.runtimeMinutes != null -> "${detail.runtimeMinutes} min"
                    detail.seasonsCount != null -> {
                        if (detail.seasonsCount == 1) "1 temporada" else "${detail.seasonsCount} temporadas"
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

            if (detail.genres.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    detail.genres.forEach { genre ->
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.9f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Text(
                                text = genre,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SeriesProgressCard(
    watchedAiredCount: Int,
    airedEpisodesCount: Int,
    progressFraction: Float,
    progressPercent: Int
) {
    val motionScheme = MaterialTheme.motionScheme
    val animatedProgress by animateFloatAsState(
        targetValue = progressFraction,
        animationSpec = motionScheme.defaultSpatialSpec(),
        label = "SeriesDetailProgress"
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Progreso de la serie",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (airedEpisodesCount > 0) {
                        "$watchedAiredCount / $airedEpisodesCount episodios · $progressPercent%"
                    } else {
                        if (watchedAiredCount == 1) "1 episodio visto" else "$watchedAiredCount episodios vistos"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1
                )
            }

            if (airedEpisodesCount > 0) {
                LinearProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(CircleShape),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    drawStopIndicator = {}
                )
            }
        }
    }
}

private data class TrackingStatusOption(
    val status: WatchStatus,
    val label: String,
    val icon: ImageVector,
    val enabled: Boolean = true
)

@Composable
private fun TrackingStatusSelector(
    mediaType: MediaType,
    releaseDate: String?,
    currentStatus: WatchStatus?,
    hasWatchedEpisodes: Boolean,
    isSaving: Boolean,
    onStatusSelected: (WatchStatus) -> Unit
) {
    val isUnreleasedMovie = mediaType == MediaType.MOVIE && DateUtils.isDateInFuture(releaseDate)
    val options = if (isUnreleasedMovie) {
        listOf(
            TrackingStatusOption(
                status = WatchStatus.PENDING,
                label = "Pendiente",
                icon = Icons.Rounded.Schedule
            )
        )
    } else if (mediaType == MediaType.MOVIE) {
        listOf(
            TrackingStatusOption(
                status = WatchStatus.PENDING,
                label = "Pendiente",
                icon = Icons.Rounded.Schedule
            ),
            TrackingStatusOption(
                status = WatchStatus.COMPLETED,
                label = "Vista",
                icon = Icons.Rounded.CheckCircle
            )
        )
    } else {
        listOf(
            TrackingStatusOption(
                status = WatchStatus.PENDING,
                label = "Pendiente",
                icon = Icons.Rounded.Schedule
            ),
            TrackingStatusOption(
                status = WatchStatus.WATCHING,
                label = "Viendo",
                icon = Icons.Rounded.PlayCircle,
                enabled = false
            ),
            TrackingStatusOption(
                status = WatchStatus.COMPLETED,
                label = "Completada",
                icon = Icons.Rounded.CheckCircle
            )
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Mi seguimiento",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground
        )

        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            options.forEachIndexed { index, option ->
                val isSelected = if (option.status == WatchStatus.WATCHING) {
                    currentStatus == WatchStatus.WATCHING && hasWatchedEpisodes
                } else {
                    currentStatus == option.status
                }
                SegmentedButton(
                    selected = isSelected,
                    enabled = option.enabled && !isSaving,
                    onClick = { onStatusSelected(option.status) },
                    icon = {},
                    colors = SegmentedButtonDefaults.colors(
                        disabledActiveContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        disabledActiveContentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    ),
                    shape = SegmentedButtonDefaults.itemShape(
                        index = index,
                        count = options.size
                    ),
                    label = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = option.icon,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1
                            )
                        }
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ExpandableSynopsisSection(overview: String) {
    var expanded by remember(overview) { mutableStateOf(false) }
    var hasOverflow by remember(overview) { mutableStateOf(false) }
    val motionScheme = MaterialTheme.motionScheme

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .animateContentSize(animationSpec = motionScheme.defaultSpatialSpec()),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Sinopsis",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = overview,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = if (expanded) Int.MAX_VALUE else 3,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { result ->
                    if (!expanded) {
                        hasOverflow = result.hasVisualOverflow
                    }
                }
            )
            if (hasOverflow || expanded) {
                TextButton(
                    onClick = { expanded = !expanded },
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text(
                        text = if (expanded) "Ver menos" else "Ver más",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun SeasonsHeaderAndSelector(
    seasons: List<SeasonInfo>,
    selectedSeasonNumber: Int?,
    hasAiredEpisodesInSeason: Boolean,
    isSeasonFullyWatched: Boolean,
    hasWatchedEpisodesInSeason: Boolean,
    isSaving: Boolean,
    onSelectSeason: (Int) -> Unit,
    onMarkSeasonWatchedClicked: () -> Unit,
    onUnmarkSeasonClicked: () -> Unit
) {
    var dropdownExpanded by remember { mutableStateOf(false) }
    val selectedSeason = seasons.firstOrNull { it.seasonNumber == selectedSeasonNumber }
        ?: seasons.firstOrNull()

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Temporadas",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TextButton(
                    onClick = onMarkSeasonWatchedClicked,
                    enabled = hasAiredEpisodesInSeason && !isSeasonFullyWatched && !isSaving,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DoneAll,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Marcar temporada como vista",
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                TextButton(
                    onClick = onUnmarkSeasonClicked,
                    enabled = hasWatchedEpisodesInSeason && !isSaving,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Desmarcar temporada",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        ExposedDropdownMenuBox(
            expanded = dropdownExpanded,
            onExpandedChange = { dropdownExpanded = !dropdownExpanded },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (dropdownExpanded) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    }
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = selectedSeason?.name ?: "Seleccionar temporada",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (selectedSeason != null) {
                            Text(
                                text = if (selectedSeason.episodeCount == 1) {
                                    "1 capítulo"
                                } else {
                                    "${selectedSeason.episodeCount} capítulos"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Rounded.ArrowDropDown,
                        contentDescription = "Seleccionar temporada",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            DropdownMenu(
                expanded = dropdownExpanded,
                onDismissRequest = { dropdownExpanded = false },
                modifier = Modifier.exposedDropdownSize(),
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                seasons.forEach { season ->
                    val isCurrent = season.seasonNumber == selectedSeasonNumber
                    DropdownMenuItem(
                        text = {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = season.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = if (isCurrent) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = "${season.episodeCount} ep.",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        onClick = {
                            dropdownExpanded = false
                            onSelectSeason(season.seasonNumber)
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun EpisodeRowCard(
    episode: EpisodeItem,
    isWatched: Boolean,
    isSaving: Boolean,
    onToggleWatched: () -> Unit
) {
    var expanded by remember(episode.seasonNumber, episode.episodeNumber) { mutableStateOf(false) }
    var hasOverflow by remember(episode.seasonNumber, episode.episodeNumber) { mutableStateOf(false) }
    val motionScheme = MaterialTheme.motionScheme
    val isAired = episode.isAired

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .animateContentSize(animationSpec = motionScheme.defaultSpatialSpec()),
        shape = MaterialTheme.shapes.large,
        color = if (isAired) {
            MaterialTheme.colorScheme.surfaceContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.72f)
        },
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isAired) {
                    val stillUrl = TmdbImageUtils.stillUrl(episode.stillPath)
                    Box(
                        modifier = Modifier
                            .width(116.dp)
                            .aspectRatio(16f / 9f)
                            .clip(MaterialTheme.shapes.medium)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        contentAlignment = Alignment.Center
                    ) {
                        if (stillUrl != null) {
                            AsyncImage(
                                model = stillUrl,
                                contentDescription = episode.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .width(116.dp)
                            .aspectRatio(16f / 9f)
                            .clip(MaterialTheme.shapes.medium)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "No estrenado",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "${episode.episodeNumber}. ${episode.name}",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (isAired) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onToggleWatched,
                    enabled = isAired && !isSaving
                ) {
                    Icon(
                        imageVector = if (isWatched) {
                            Icons.Rounded.CheckCircle
                        } else {
                            Icons.Outlined.Circle
                        },
                        contentDescription = if (isWatched) "Visto" else "Marcar como visto",
                        tint = when {
                            !isAired -> MaterialTheme.colorScheme.outline
                            isWatched -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }

            if (!isAired) {
                val formattedDate = DateUtils.formatFullSpanishDate(episode.airDate)
                val airDateLabel = if (formattedDate != null) {
                    "Estreno: $formattedDate"
                } else {
                    "Fecha de estreno por confirmar"
                }
                Text(
                    text = airDateLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            if (episode.overview.isNotBlank()) {
                Text(
                    text = episode.overview,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isAired) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                    },
                    maxLines = if (expanded) Int.MAX_VALUE else 2,
                    overflow = TextOverflow.Ellipsis,
                    onTextLayout = { result ->
                        if (!expanded) {
                            hasOverflow = result.hasVisualOverflow
                        }
                    }
                )
                if (hasOverflow || expanded) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.small)
                            .clickable { expanded = !expanded }
                            .padding(vertical = 2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (expanded) {
                                Icons.Rounded.KeyboardArrowUp
                            } else {
                                Icons.Rounded.KeyboardArrowDown
                            },
                            contentDescription = if (expanded) "Contraer" else "Expandir",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CastSection(cast: List<CastMember>) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Reparto",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 20.dp)
            )

            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(
                    items = cast,
                    key = { it.id }
                ) { member ->
                    Column(
                        modifier = Modifier.width(96.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                            contentAlignment = Alignment.Center
                        ) {
                            val profileUrl = TmdbImageUtils.posterUrl(member.profilePath)
                            if (profileUrl != null) {
                                AsyncImage(
                                    model = profileUrl,
                                    contentDescription = member.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Person,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }
                        Text(
                            text = member.name,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (member.character.isNotBlank()) {
                            Text(
                                text = member.character,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProductionCompaniesSection(companies: List<ProductionCompany>) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Compañías de producción",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 20.dp)
            )

            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(
                    items = companies,
                    key = { it.id }
                ) { company ->
                    var logoLoadFailed by remember(company.id) { mutableStateOf(false) }
                    val logoUrl = TmdbImageUtils.logoUrl(company.logoPath)

                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = if (logoUrl != null && !logoLoadFailed) {
                            Color(0xFFEAEEF5)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Box(
                            modifier = Modifier
                                .height(56.dp)
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (logoUrl != null && !logoLoadFailed) {
                                AsyncImage(
                                    model = logoUrl,
                                    contentDescription = company.name,
                                    contentScale = ContentScale.Fit,
                                    onError = { logoLoadFailed = true },
                                    modifier = Modifier
                                        .width(104.dp)
                                        .height(34.dp)
                                )
                            } else {
                                Text(
                                    text = company.name,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
