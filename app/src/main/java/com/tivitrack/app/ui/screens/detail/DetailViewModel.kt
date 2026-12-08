package com.tivitrack.app.ui.screens.detail

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.tivitrack.app.data.local.TiviTrackDatabase
import com.tivitrack.app.data.local.entity.TrackedMediaEntity
import com.tivitrack.app.data.remote.TmdbClient
import com.tivitrack.app.data.repository.LocalTrackingRepository
import com.tivitrack.app.data.repository.TmdbRepository
import com.tivitrack.app.domain.model.EpisodeItem
import com.tivitrack.app.domain.model.MediaDetail
import com.tivitrack.app.domain.model.MediaType
import com.tivitrack.app.domain.model.WatchStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

sealed interface PendingCompletionAction {
    data object MarkMovieWatched : PendingCompletionAction
    data object MarkSeriesCompleted : PendingCompletionAction
    data class MarkSeasonWatched(val seasonNumber: Int) : PendingCompletionAction
    data class MarkEpisodeWatched(val episode: EpisodeItem) : PendingCompletionAction
}

data class DetailUiState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val detail: MediaDetail? = null,
    val trackedMedia: TrackedMediaEntity? = null,
    val selectedSeasonNumber: Int? = null,
    val isLoadingSeason: Boolean = false,
    val seasonEpisodes: List<EpisodeItem> = emptyList(),
    val visibleEpisodesCount: Int = DetailViewModel.EPISODES_PAGE_SIZE,
    val watchedEpisodeKeys: Set<Pair<Int, Int>> = emptySet(),
    val watchedAiredCount: Int = 0,
    val airedEpisodesCount: Int = 0,
    val isSavingCompletion: Boolean = false,
    val pendingCompletionAction: PendingCompletionAction? = null,
    val actionErrorMessage: String? = null
) {
    val displayedWatchedAiredCount: Int
        get() = if (airedEpisodesCount > 0) {
            watchedAiredCount.coerceAtMost(airedEpisodesCount)
        } else {
            watchedAiredCount
        }

    val seriesProgressFraction: Float
        get() = if (airedEpisodesCount > 0) {
            (displayedWatchedAiredCount.toFloat() / airedEpisodesCount.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }

    val seriesProgressPercent: Int
        get() = (seriesProgressFraction * 100f).toInt()
}

class DetailViewModel(
    private val mediaType: MediaType,
    private val mediaId: Int,
    private val tmdbRepository: TmdbRepository,
    private val localTrackingRepository: LocalTrackingRepository
) : ViewModel() {

    private val seasonCache = mutableMapOf<Int, List<EpisodeItem>>()
    private val trackingMutex = Mutex()

    private val _uiState = MutableStateFlow(DetailUiState())
    val uiState: StateFlow<DetailUiState> = _uiState.asStateFlow()

    init {
        observeLocalTracking()
        loadDetail()
    }

    fun retry() {
        loadDetail()
    }

    fun selectSeason(seasonNumber: Int) {
        if (_uiState.value.selectedSeasonNumber == seasonNumber && _uiState.value.seasonEpisodes.isNotEmpty()) {
            return
        }
        val cached = seasonCache[seasonNumber]
        if (cached != null) {
            _uiState.update {
                it.copy(
                    selectedSeasonNumber = seasonNumber,
                    isLoadingSeason = false,
                    seasonEpisodes = cached,
                    visibleEpisodesCount = EPISODES_PAGE_SIZE
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                selectedSeasonNumber = seasonNumber,
                isLoadingSeason = true,
                seasonEpisodes = emptyList(),
                visibleEpisodesCount = EPISODES_PAGE_SIZE
            )
        }

        viewModelScope.launch {
            val episodes = try {
                tmdbRepository.getSeasonEpisodes(mediaId, seasonNumber)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            if (episodes != null) {
                seasonCache[seasonNumber] = episodes
            }
            if (_uiState.value.selectedSeasonNumber == seasonNumber) {
                _uiState.update { state ->
                    state.copy(
                        isLoadingSeason = false,
                        seasonEpisodes = episodes.orEmpty(),
                        visibleEpisodesCount = EPISODES_PAGE_SIZE,
                        airedEpisodesCount = resolveAiredEpisodesCount(state.detail, state.trackedMedia)
                    )
                }
            }
        }
    }

    fun loadMoreEpisodes() {
        _uiState.update { state ->
            val nextCount = (state.visibleEpisodesCount + EPISODES_PAGE_SIZE)
                .coerceAtMost(state.seasonEpisodes.size)
            state.copy(visibleEpisodesCount = nextCount)
        }
    }

    fun consumeActionError() {
        _uiState.update { it.copy(actionErrorMessage = null) }
    }

    fun onStatusSelected(status: WatchStatus) {
        if (status == WatchStatus.WATCHING) return
        val state = _uiState.value
        if (state.isSavingCompletion) return
        val detail = state.detail ?: return
        val currentStatus = state.trackedMedia?.status

        if (currentStatus == status) {
            viewModelScope.launch {
                runTrackingWrite("No se pudo actualizar el estado de seguimiento.") {
                    when (detail.mediaType) {
                        MediaType.MOVIE -> {
                            localTrackingRepository.removeTrackedMedia(detail.id, MediaType.MOVIE)
                        }

                        MediaType.TV -> {
                            when (status) {
                                WatchStatus.PENDING -> {
                                    localTrackingRepository.deselectPendingSeries(
                                        detail = detail,
                                        airedEpisodesCount = resolveCompleteAiredEpisodesCount(detail)
                                    )
                                }

                                WatchStatus.COMPLETED -> {
                                    localTrackingRepository.clearCompletedSeries(detail.id)
                                }

                                WatchStatus.WATCHING -> Unit
                            }
                        }
                    }
                }
            }
            return
        }

        if (status == WatchStatus.COMPLETED) {
            val action = if (detail.mediaType == MediaType.MOVIE) {
                PendingCompletionAction.MarkMovieWatched
            } else {
                PendingCompletionAction.MarkSeriesCompleted
            }
            _uiState.update { it.copy(pendingCompletionAction = action) }
            return
        }

        viewModelScope.launch {
            runTrackingWrite("No se pudo guardar el estado de seguimiento.") {
                localTrackingRepository.saveMediaStatus(
                    detail = detail,
                    status = status,
                    airedEpisodesCount = resolveCompleteAiredEpisodesCount(detail),
                    finishedAtMillis = null
                )
            }
        }
    }

    fun onEpisodeToggleClicked(episode: EpisodeItem) {
        if (!episode.isAired) return
        val state = _uiState.value
        if (state.isSavingCompletion) return
        val detail = state.detail ?: return
        val key = episode.seasonNumber to episode.episodeNumber
        val isWatched = key in state.watchedEpisodeKeys

        if (isWatched) {
            viewModelScope.launch {
                runTrackingWrite("No se pudo desmarcar el capítulo.") {
                    localTrackingRepository.unmarkEpisodeWatched(
                        detail = detail,
                        episode = episode,
                        airedEpisodesCount = resolveCompleteAiredEpisodesCount(detail)
                    )
                }
            }
        } else {
            _uiState.update {
                it.copy(pendingCompletionAction = PendingCompletionAction.MarkEpisodeWatched(episode))
            }
        }
    }

    fun onMarkSeasonWatchedClicked(seasonNumber: Int) {
        val state = _uiState.value
        if (state.isSavingCompletion) return
        if (state.seasonEpisodes.none { it.isAired }) return
        _uiState.update {
            it.copy(pendingCompletionAction = PendingCompletionAction.MarkSeasonWatched(seasonNumber))
        }
    }

    fun onUnmarkSeasonClicked(seasonNumber: Int) {
        val state = _uiState.value
        if (state.isSavingCompletion) return
        val detail = state.detail ?: return
        val hasWatchedInSeason = state.seasonEpisodes.any { ep ->
            (ep.seasonNumber to ep.episodeNumber) in state.watchedEpisodeKeys
        }
        if (!hasWatchedInSeason) return

        viewModelScope.launch {
            runTrackingWrite("No se pudo desmarcar la temporada.") {
                localTrackingRepository.unmarkSeasonWatched(
                    detail = detail,
                    seasonNumber = seasonNumber,
                    airedEpisodesCount = resolveCompleteAiredEpisodesCount(detail)
                )
            }
        }
    }

    fun dismissCompletionDialog() {
        _uiState.update { it.copy(pendingCompletionAction = null) }
    }

    fun confirmCompletionDateTime(timestampMillis: Long) {
        val state = _uiState.value
        if (state.isSavingCompletion) return
        val detail = state.detail ?: return
        val action = state.pendingCompletionAction ?: return

        _uiState.update {
            it.copy(
                pendingCompletionAction = null,
                isSavingCompletion = true,
                actionErrorMessage = null
            )
        }

        viewModelScope.launch {
            try {
                trackingMutex.withLock {
                    when (action) {
                        PendingCompletionAction.MarkMovieWatched -> {
                            localTrackingRepository.saveMediaStatus(
                                detail = detail,
                                status = WatchStatus.COMPLETED,
                                airedEpisodesCount = 0,
                                finishedAtMillis = timestampMillis
                            )
                        }

                        PendingCompletionAction.MarkSeriesCompleted -> {
                            val allEpisodes = loadAllSeasonsIfPossible(detail)
                            if (allEpisodes == null) {
                                _uiState.update {
                                    it.copy(
                                        actionErrorMessage = "No se pudieron cargar todas las temporadas. Verifica tu conexión e inténtalo de nuevo."
                                    )
                                }
                                return@withLock
                            }
                            if (allEpisodes.none { it.isAired }) {
                                _uiState.update {
                                    it.copy(
                                        actionErrorMessage = "Esta serie aún no tiene episodios estrenados."
                                    )
                                }
                                return@withLock
                            }
                            localTrackingRepository.markSeriesCompleted(
                                detail = detail,
                                allEpisodes = allEpisodes,
                                watchedAtMillis = timestampMillis
                            )
                        }

                        is PendingCompletionAction.MarkSeasonWatched -> {
                            val episodes = seasonCache[action.seasonNumber]
                                ?: _uiState.value.seasonEpisodes
                            val newlyMarkedAiredKeys = episodes
                                .filter { it.isAired }
                                .mapTo(HashSet()) { it.seasonNumber to it.episodeNumber }
                            val completionInfo = evaluateSeriesCompletion(
                                detail = detail,
                                newlyMarkedAiredKeys = newlyMarkedAiredKeys
                            )
                            localTrackingRepository.markSeasonWatched(
                                detail = detail,
                                seasonEpisodes = episodes,
                                watchedAtMillis = timestampMillis,
                                airedEpisodesCount = completionInfo.airedEpisodesCount,
                                isSeriesFullyCompleted = completionInfo.isFullyCompleted
                            )
                        }

                        is PendingCompletionAction.MarkEpisodeWatched -> {
                            val newlyMarkedAiredKeys = if (action.episode.isAired) {
                                setOf(action.episode.seasonNumber to action.episode.episodeNumber)
                            } else {
                                emptySet()
                            }
                            val completionInfo = evaluateSeriesCompletion(
                                detail = detail,
                                newlyMarkedAiredKeys = newlyMarkedAiredKeys
                            )
                            localTrackingRepository.markEpisodeWatched(
                                detail = detail,
                                episode = action.episode,
                                watchedAtMillis = timestampMillis,
                                airedEpisodesCount = completionInfo.airedEpisodesCount,
                                isSeriesFullyCompleted = completionInfo.isFullyCompleted
                            )
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(actionErrorMessage = "No se pudo guardar el progreso en la base de datos local.")
                }
            } finally {
                _uiState.update { stateAfter ->
                    stateAfter.copy(
                        isSavingCompletion = false,
                        airedEpisodesCount = resolveAiredEpisodesCount(
                            stateAfter.detail,
                            stateAfter.trackedMedia
                        )
                    )
                }
            }
        }
    }

    private suspend fun runTrackingWrite(
        fallbackErrorMessage: String,
        block: suspend () -> Unit
    ) {
        try {
            trackingMutex.withLock {
                block()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            _uiState.update { it.copy(actionErrorMessage = fallbackErrorMessage) }
        }
    }

    private fun observeLocalTracking() {
        viewModelScope.launch {
            localTrackingRepository.observeTrackedMedia(mediaId, mediaType)
                .catch {
                    _uiState.update { state ->
                        state.copy(actionErrorMessage = "No se pudo leer el estado de seguimiento local.")
                    }
                }
                .collect { tracked ->
                    _uiState.update { state ->
                        state.copy(
                            trackedMedia = tracked,
                            airedEpisodesCount = resolveAiredEpisodesCount(state.detail, tracked)
                        )
                    }
                }
        }
        if (mediaType == MediaType.TV) {
            viewModelScope.launch {
                localTrackingRepository.observeWatchedEpisodes(mediaId)
                    .catch {
                        _uiState.update { state ->
                            state.copy(actionErrorMessage = "No se pudieron leer los capítulos vistos.")
                        }
                    }
                    .collect { watched ->
                        val keys = watched.mapTo(HashSet()) { it.seasonNumber to it.episodeNumber }
                        val watchedAired = watched.count { it.isAired }
                        _uiState.update { state ->
                            state.copy(
                                watchedEpisodeKeys = keys,
                                watchedAiredCount = watchedAired
                            )
                        }
                    }
            }
        }
    }

    private fun loadDetail() {
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        viewModelScope.launch {
            try {
                val detail = tmdbRepository.getMediaDetail(mediaId, mediaType)
                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        errorMessage = null,
                        detail = detail,
                        airedEpisodesCount = resolveAiredEpisodesCount(detail, state.trackedMedia)
                    )
                }
                val firstSeason = detail.seasons.firstOrNull()?.seasonNumber
                if (firstSeason != null) {
                    selectSeason(firstSeason)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = e.localizedMessage ?: "No se pudo cargar el detalle."
                    )
                }
            }
        }
    }

    private data class SeriesCompletionInfo(
        val isFullyCompleted: Boolean,
        val airedEpisodesCount: Int?
    )

    private suspend fun evaluateSeriesCompletion(
        detail: MediaDetail,
        newlyMarkedAiredKeys: Set<Pair<Int, Int>>
    ): SeriesCompletionInfo {
        val allEpisodes = loadAllSeasonsIfPossible(detail)
            ?: return SeriesCompletionInfo(
                isFullyCompleted = false,
                airedEpisodesCount = null
            )
        val allAiredKeys = allEpisodes
            .filter { it.isAired }
            .mapTo(HashSet()) { it.seasonNumber to it.episodeNumber }
        val currentWatchedKeys = _uiState.value.watchedEpisodeKeys
        val updatedWatchedKeys = currentWatchedKeys + newlyMarkedAiredKeys
        val isFullyCompleted = allAiredKeys.isNotEmpty() && allAiredKeys.all { it in updatedWatchedKeys }
        return SeriesCompletionInfo(
            isFullyCompleted = isFullyCompleted,
            airedEpisodesCount = allAiredKeys.size
        )
    }

    private suspend fun loadAllSeasonsIfPossible(detail: MediaDetail): List<EpisodeItem>? {
        if (detail.seasons.isEmpty()) return null
        val missingSeasons = detail.seasons
            .map { it.seasonNumber }
            .filter { it !in seasonCache }
        if (missingSeasons.isNotEmpty()) {
            val fetchedBySeason = tmdbRepository.getAllSeasonsEpisodes(detail.id, missingSeasons)
            seasonCache.putAll(fetchedBySeason)
        }
        val allLoaded = detail.seasons.all { season ->
            season.seasonNumber in seasonCache
        }
        if (!allLoaded) return null
        return detail.seasons.flatMap { seasonCache[it.seasonNumber].orEmpty() }
    }

    private fun resolveCompleteAiredEpisodesCount(detail: MediaDetail?): Int? {
        if (mediaType == MediaType.MOVIE || detail?.mediaType == MediaType.MOVIE) return 0
        if (detail != null &&
            detail.seasons.isNotEmpty() &&
            detail.seasons.all { it.seasonNumber in seasonCache }
        ) {
            return detail.seasons
                .flatMap { seasonCache[it.seasonNumber].orEmpty() }
                .count { it.isAired }
        }
        return null
    }

    private fun resolveAiredEpisodesCount(
        detail: MediaDetail?,
        tracked: TrackedMediaEntity?
    ): Int {
        if (mediaType == MediaType.MOVIE || detail?.mediaType == MediaType.MOVIE) return 0
        resolveCompleteAiredEpisodesCount(detail)?.let { return it }
        return tracked?.airedEpisodesCount ?: 0
    }

    companion object {
        const val EPISODES_PAGE_SIZE = 5

        fun factory(
            context: Context,
            mediaType: MediaType,
            mediaId: Int
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val database = TiviTrackDatabase.getInstance(context)
                val localRepository = LocalTrackingRepository(database)
                val tmdbRepository = TmdbRepository(TmdbClient.apiService)
                DetailViewModel(
                    mediaType = mediaType,
                    mediaId = mediaId,
                    tmdbRepository = tmdbRepository,
                    localTrackingRepository = localRepository
                )
            }
        }
    }
}
