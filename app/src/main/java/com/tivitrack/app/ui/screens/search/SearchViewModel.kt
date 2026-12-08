package com.tivitrack.app.ui.screens.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.tivitrack.app.data.remote.TmdbClient
import com.tivitrack.app.data.repository.TmdbRepository
import com.tivitrack.app.domain.model.MediaType
import com.tivitrack.app.domain.model.SearchResultItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class SearchFilter(val label: String) {
    ALL("Todo"),
    MOVIE("Películas"),
    TV("Series")
}

data class SearchUiState(
    val query: String = "",
    val filter: SearchFilter = SearchFilter.ALL,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val results: List<SearchResultItem> = emptyList()
) {
    val visibleResults: List<SearchResultItem>
        get() = when (filter) {
            SearchFilter.ALL -> results
            SearchFilter.MOVIE -> results.filter { it.mediaType == MediaType.MOVIE }
            SearchFilter.TV -> results.filter { it.mediaType == MediaType.TV }
        }
}

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class SearchViewModel(
    private val tmdbRepository: TmdbRepository
) : ViewModel() {

    private val queryFlow = MutableStateFlow("")
    private val retryTrigger = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    init {
        observeSearchQueries()
    }

    fun onQueryChange(newQuery: String) {
        queryFlow.value = newQuery
        if (newQuery.isBlank()) {
            _uiState.update {
                it.copy(
                    query = newQuery,
                    isLoading = false,
                    errorMessage = null,
                    results = emptyList()
                )
            }
        } else {
            _uiState.update { it.copy(query = newQuery) }
        }
    }

    fun clearQuery() {
        onQueryChange("")
    }

    fun onFilterSelected(filter: SearchFilter) {
        _uiState.update { it.copy(filter = filter) }
    }

    fun retry() {
        retryTrigger.tryEmit(Unit)
    }

    private fun observeSearchQueries() {
        viewModelScope.launch {
            val debouncedQuery = queryFlow
                .map { it.trim() }
                .debounce(SEARCH_DEBOUNCE_MS)
                .distinctUntilChanged()

            combine(
                debouncedQuery,
                retryTrigger.onStart { emit(Unit) }
            ) { query, _ -> query }
                .flatMapLatest { query ->
                    flow {
                        if (query.isBlank()) {
                            emit(SearchAttempt.Empty)
                        } else {
                            emit(SearchAttempt.Loading)
                            try {
                                val items = tmdbRepository.searchMedia(query)
                                emit(SearchAttempt.Success(items))
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                emit(
                                    SearchAttempt.Error(
                                        e.localizedMessage ?: "No se pudo completar la búsqueda."
                                    )
                                )
                            }
                        }
                    }
                }
                .collect { attempt ->
                    when (attempt) {
                        SearchAttempt.Empty -> _uiState.update {
                            it.copy(
                                isLoading = false,
                                errorMessage = null,
                                results = emptyList()
                            )
                        }

                        SearchAttempt.Loading -> _uiState.update {
                            it.copy(isLoading = true, errorMessage = null)
                        }

                        is SearchAttempt.Success -> _uiState.update {
                            it.copy(
                                isLoading = false,
                                errorMessage = null,
                                results = attempt.items
                            )
                        }

                        is SearchAttempt.Error -> _uiState.update {
                            it.copy(
                                isLoading = false,
                                errorMessage = attempt.message,
                                results = emptyList()
                            )
                        }
                    }
                }
        }
    }

    private sealed interface SearchAttempt {
        data object Empty : SearchAttempt
        data object Loading : SearchAttempt
        data class Success(val items: List<SearchResultItem>) : SearchAttempt
        data class Error(val message: String) : SearchAttempt
    }

    companion object {
        private const val SEARCH_DEBOUNCE_MS = 400L

        fun factory(): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                SearchViewModel(TmdbRepository(TmdbClient.apiService))
            }
        }
    }
}
