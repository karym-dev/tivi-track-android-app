package com.tivitrack.app.ui.screens.library

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.tivitrack.app.data.local.TiviTrackDatabase
import com.tivitrack.app.data.repository.LocalTrackingRepository
import com.tivitrack.app.domain.model.LibraryMediaItem
import com.tivitrack.app.domain.model.MediaType
import com.tivitrack.app.domain.model.WatchStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class LibraryTypeFilter(val label: String) {
    ALL("Todo"),
    MOVIE("Películas"),
    TV("Series")
}

enum class LibraryStatusFilter(
    val label: String,
    val watchStatus: WatchStatus?
) {
    ALL("Todas", null),
    PENDING("Pendientes", WatchStatus.PENDING),
    IN_PROGRESS("En progreso", WatchStatus.WATCHING),
    WATCHED("Vistas", WatchStatus.COMPLETED)
}

data class LibraryUiState(
    val searchQuery: String = "",
    val typeFilter: LibraryTypeFilter = LibraryTypeFilter.ALL,
    val statusFilter: LibraryStatusFilter = LibraryStatusFilter.ALL,
    val allItems: List<LibraryMediaItem> = emptyList()
) {
    val showInProgressFilter: Boolean
        get() = typeFilter != LibraryTypeFilter.MOVIE

    val filteredItems: List<LibraryMediaItem>
        get() {
            val trimmedQuery = searchQuery.trim()
            return allItems.filter { item ->
                val matchesType = when (typeFilter) {
                    LibraryTypeFilter.ALL -> true
                    LibraryTypeFilter.MOVIE -> item.mediaType == MediaType.MOVIE
                    LibraryTypeFilter.TV -> item.mediaType == MediaType.TV
                }
                val expectedStatus = statusFilter.watchStatus
                val matchesStatus = expectedStatus == null || item.status == expectedStatus
                val matchesQuery = trimmedQuery.isEmpty() ||
                    item.title.contains(trimmedQuery, ignoreCase = true)

                matchesType && matchesStatus && matchesQuery
            }
        }
}

class LibraryViewModel(
    private val localTrackingRepository: LocalTrackingRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(LibraryUiState())
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            localTrackingRepository.observeLibraryWithProgress()
                .catch { /* Mantener el último estado conocido si Room falla */ }
                .collect { items ->
                    _uiState.update { it.copy(allItems = items) }
                }
        }
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun clearSearchQuery() {
        _uiState.update { it.copy(searchQuery = "") }
    }

    fun onTypeFilterSelected(filter: LibraryTypeFilter) {
        _uiState.update { state ->
            val updatedStatus = if (
                filter == LibraryTypeFilter.MOVIE &&
                state.statusFilter == LibraryStatusFilter.IN_PROGRESS
            ) {
                LibraryStatusFilter.ALL
            } else {
                state.statusFilter
            }
            state.copy(
                typeFilter = filter,
                statusFilter = updatedStatus
            )
        }
    }

    fun onStatusFilterSelected(filter: LibraryStatusFilter) {
        _uiState.update { it.copy(statusFilter = filter) }
    }

    companion object {
        fun factory(context: Context): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val database = TiviTrackDatabase.getInstance(context)
                LibraryViewModel(LocalTrackingRepository(database))
            }
        }
    }
}
