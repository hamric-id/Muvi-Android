package com.hamric.feature.genres.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamric.core.model.Genre
import com.hamric.core.utility.Logger
import com.hamric.feature.genres.domain.usecase.ObserveGenresUseCase
import com.hamric.feature.genres.domain.usecase.SyncGenresUseCase
import com.hamric.feature.genres.presentation.state.GenresUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class GenresViewModel @Inject constructor(
    private val observeGenresUseCase: ObserveGenresUseCase,
    private val syncGenresUseCase: SyncGenresUseCase
) : ViewModel() {

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _isLoading = MutableStateFlow(true)
    private val _error = MutableStateFlow<String?>(null)

    private val _uiState = MutableStateFlow<GenresUiState>(GenresUiState.Loading)
    val uiState: StateFlow<GenresUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                observeGenresUseCase(),
                _isLoading,
                _error
            ) { genres: List<Genre>, loading, error ->
                when {
                    loading && genres.isEmpty() -> GenresUiState.Loading
                    error != null && genres.isEmpty() -> GenresUiState.Error(error)
                    genres.isEmpty() -> GenresUiState.Empty
                    else -> GenresUiState.Success(genres)
                }
            }.collect { state ->
                _uiState.value = state
            }
        }

        sync(forceRefresh = false, pullToRefresh = false)
    }

    fun refresh() = sync(forceRefresh = true, pullToRefresh = true)

    fun retry() = sync(forceRefresh = true, pullToRefresh = false)

    private fun sync(forceRefresh: Boolean, pullToRefresh: Boolean) {
        viewModelScope.launch {
            if (pullToRefresh) {
                _isRefreshing.update { true }
            } else if (_uiState.value !is GenresUiState.Success) {
                _isLoading.update { true }
            }
            _error.update { null }

            syncGenresUseCase(forceRefresh = forceRefresh)
                .onFailure { e ->
                    Logger.e("GenresViewModel", "Error syncing genres")
                    _error.update { "Unable to load genres. Please check your connection." }
                }

            _isLoading.update { false }
            _isRefreshing.update { false }
        }
    }
}