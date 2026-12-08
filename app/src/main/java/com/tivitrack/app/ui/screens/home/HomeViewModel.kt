package com.tivitrack.app.ui.screens.home

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.tivitrack.app.data.cache.CachedHomeSnapshot
import com.tivitrack.app.data.cache.HomeCacheManager
import com.tivitrack.app.data.cache.HomeCachePolicy
import com.tivitrack.app.data.cache.HomeImageKind
import com.tivitrack.app.data.local.TiviTrackDatabase
import com.tivitrack.app.data.network.NetworkConnectivityChecker
import com.tivitrack.app.data.remote.TmdbClient
import com.tivitrack.app.data.remote.TmdbImageUtils
import com.tivitrack.app.data.repository.LocalTrackingRepository
import com.tivitrack.app.data.repository.TmdbRepository
import com.tivitrack.app.domain.model.HomeFeedData
import com.tivitrack.app.domain.model.MediaType
import com.tivitrack.app.domain.model.WatchStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class HomeSyncPillState {
    HIDDEN,
    UPDATING,
    UPDATED,
    OFFLINE_CACHED
}

data class HomeUiState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val feed: HomeFeedData? = null,
    val syncPillState: HomeSyncPillState = HomeSyncPillState.HIDDEN,
    val trackedStatusMap: Map<Pair<Int, MediaType>, WatchStatus> = emptyMap()
)

class HomeViewModel(
    private val tmdbRepository: TmdbRepository,
    private val localTrackingRepository: LocalTrackingRepository,
    private val homeCacheManager: HomeCacheManager,
    private val networkChecker: NetworkConnectivityChecker
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private var pillDismissJob: Job? = null

    init {
        observeTrackedLibrary()
        loadInitialFeed()
    }

    fun refresh() {
        viewModelScope.launch {
            val cached = readCachedSnapshotSafely()
            if (cached == null) {
                _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            }
            syncFeed(cached = cached, syncDaily = true, syncWeekly = true)
        }
    }

    fun resolveImageModel(kind: HomeImageKind, tmdbPath: String?): Any? {
        if (tmdbPath.isNullOrBlank()) return null
        homeCacheManager.resolveLocalFile(kind, tmdbPath)?.let { return it }
        return when (kind) {
            HomeImageKind.POSTER -> TmdbImageUtils.posterUrl(tmdbPath)
            HomeImageKind.BACKDROP -> TmdbImageUtils.backdropUrl(tmdbPath)
            HomeImageKind.LOGO -> TmdbImageUtils.logoUrl(tmdbPath)
        }
    }

    private fun observeTrackedLibrary() {
        viewModelScope.launch {
            localTrackingRepository.observeLibrary()
                .catch { /* Mantener el último mapa de seguimiento conocido si Room falla */ }
                .collect { trackedItems ->
                    val statusMap = trackedItems.associate { entity ->
                        (entity.mediaId to entity.mediaType) to entity.status
                    }
                    _uiState.update { it.copy(trackedStatusMap = statusMap) }
                }
        }
    }

    private fun loadInitialFeed() {
        viewModelScope.launch {
            val cached = readCachedSnapshotSafely()
            if (cached != null) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = null,
                        feed = cached.feed
                    )
                }
            }

            val now = System.currentTimeMillis()
            val needsDaily = cached == null ||
                HomeCachePolicy.needsDailyRefresh(cached.lastDailySyncMillis, now)
            val needsWeekly = cached == null ||
                HomeCachePolicy.needsWeeklyRefresh(cached.lastWeeklySyncMillis, now)

            if (needsDaily || needsWeekly) {
                syncFeed(
                    cached = cached,
                    syncDaily = needsDaily,
                    syncWeekly = needsWeekly
                )
            }
        }
    }

    private suspend fun readCachedSnapshotSafely(): CachedHomeSnapshot? = try {
        homeCacheManager.readSnapshot()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    private suspend fun syncFeed(
        cached: CachedHomeSnapshot?,
        syncDaily: Boolean,
        syncWeekly: Boolean
    ) {
        if (!networkChecker.isOnline()) {
            if (cached != null) {
                showTimedPill(HomeSyncPillState.OFFLINE_CACHED, OFFLINE_PILL_DURATION_MS)
            } else {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "Sin conexión a Internet. Conéctate para cargar el catálogo inicial."
                    )
                }
            }
            return
        }

        if (cached != null) {
            pillDismissJob?.cancel()
            _uiState.update { it.copy(syncPillState = HomeSyncPillState.UPDATING) }
        }

        try {
            val updatedFeed = if (syncDaily) {
                tmdbRepository.getHomeFeed(
                    includeWeeklyTrending = syncWeekly,
                    cachedWeeklyTrending = cached?.feed?.trendingWeek.orEmpty()
                )
            } else {
                val weeklyItems = tmdbRepository.getWeeklyTrending()
                requireNotNull(cached).feed.copy(trendingWeek = weeklyItems)
            }

            val syncedAtMillis = System.currentTimeMillis()
            val updatedDailyTimestamp = if (syncDaily) {
                syncedAtMillis
            } else {
                requireNotNull(cached).lastDailySyncMillis
            }
            val updatedWeeklyTimestamp = if (syncWeekly) {
                syncedAtMillis
            } else {
                requireNotNull(cached).lastWeeklySyncMillis
            }

            homeCacheManager.commitSnapshotAtomically(
                feed = updatedFeed,
                lastDailySyncMillis = updatedDailyTimestamp,
                lastWeeklySyncMillis = updatedWeeklyTimestamp
            )

            _uiState.update {
                it.copy(
                    isLoading = false,
                    errorMessage = null,
                    feed = updatedFeed
                )
            }
            showTimedPill(HomeSyncPillState.UPDATED, UPDATED_PILL_DURATION_MS)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (cached != null) {
                showTimedPill(HomeSyncPillState.OFFLINE_CACHED, OFFLINE_PILL_DURATION_MS)
            } else {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = e.localizedMessage ?: "No se pudo cargar el contenido de TMDb."
                    )
                }
            }
        }
    }

    private fun showTimedPill(state: HomeSyncPillState, durationMillis: Long) {
        pillDismissJob?.cancel()
        _uiState.update { it.copy(syncPillState = state) }
        pillDismissJob = viewModelScope.launch {
            delay(durationMillis)
            _uiState.update { it.copy(syncPillState = HomeSyncPillState.HIDDEN) }
        }
    }

    companion object {
        private const val UPDATED_PILL_DURATION_MS = 2_500L
        private const val OFFLINE_PILL_DURATION_MS = 3_000L

        fun factory(context: Context): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val appContext = context.applicationContext
                val database = TiviTrackDatabase.getInstance(appContext)
                val tmdbRepository = TmdbRepository(TmdbClient.apiService)
                val localTrackingRepository = LocalTrackingRepository(database)
                val homeCacheManager = HomeCacheManager(appContext, database.homeCacheDao())
                val networkChecker = NetworkConnectivityChecker(appContext)
                HomeViewModel(
                    tmdbRepository = tmdbRepository,
                    localTrackingRepository = localTrackingRepository,
                    homeCacheManager = homeCacheManager,
                    networkChecker = networkChecker
                )
            }
        }
    }
}
