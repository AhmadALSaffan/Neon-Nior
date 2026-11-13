package com.neonnoir.presentation.discover

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.neonnoir.domain.discovery.DiscoveryResult
import com.neonnoir.domain.usecase.DiscoverMoviesUseCase
import com.neonnoir.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class DiscoverViewModel @Inject constructor(
    private val discoverMovies: DiscoverMoviesUseCase,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val _uiState = MutableLiveData<DiscoverUiState>(DiscoverUiState.Idle)
    val uiState: LiveData<DiscoverUiState> = _uiState

    private var lastQuery = ""
    private var job: Job? = null

    // Runs the request passed in from the Search screen, if any
    init {
        savedStateHandle.get<String>("query")?.takeIf { it.isNotBlank() }?.let { submit(it) }
    }

    // Ranks the catalog for a request; repeating the last successful request is a no-op
    fun submit(query: String, force: Boolean = false) {
        val q = query.trim()
        if (q.isBlank()) {
            _uiState.value = DiscoverUiState.Idle
            return
        }
        val current = _uiState.value
        if (!force && q == lastQuery && (current is DiscoverUiState.Results || current is DiscoverUiState.Empty)) return
        lastQuery = q
        job?.cancel()
        job = viewModelScope.launch {
            _uiState.value = DiscoverUiState.Loading
            _uiState.value = when (val result = discoverMovies(q)) {
                is Resource.Success ->
                    if (result.data.isEmpty) DiscoverUiState.Empty(result.data) else DiscoverUiState.Results(result.data)
                is Resource.Error -> DiscoverUiState.Error(result.message)
                is Resource.Loading -> DiscoverUiState.Loading
            }
        }
    }

    // Repeats the last request after a failure
    fun retry() = submit(lastQuery, force = true)
}

sealed class DiscoverUiState {
    object Idle : DiscoverUiState()
    object Loading : DiscoverUiState()
    data class Results(val result: DiscoveryResult) : DiscoverUiState()
    data class Empty(val result: DiscoveryResult) : DiscoverUiState()
    data class Error(val message: String) : DiscoverUiState()
}
