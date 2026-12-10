package com.hamric.feature.movies.presentation.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.hamric.core.model.Movie
import com.hamric.core.model.MoviesFilter
import com.hamric.core.utility.Logger
import com.hamric.feature.movies.domain.usecase.GetMoviesUseCase
import com.hamric.feature.movies.presentation.ui.state.MoviesUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class MoviesViewModel @Inject constructor(
    private val getMoviesUseCase: GetMoviesUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow<MoviesUiState>(MoviesUiState.Idle)
    val uiState: StateFlow<MoviesUiState> = _uiState.asStateFlow()

    private val _movies = MutableStateFlow<Flow<PagingData<Movie>>?>(null)
    val movies: StateFlow<Flow<PagingData<Movie>>?> = _movies.asStateFlow()
    private val refreshTrigger = Channel<Unit>(Channel.CONFLATED)
    private val _moviesFilter = MutableStateFlow<MoviesFilter>(MoviesFilter())


    init {
        viewModelScope.launch {
            _moviesFilter
                .collect {
                    fetchMovies(it)
                }
        }

        viewModelScope.launch {
            refreshTrigger
                .receiveAsFlow()
                .collect {
                    fetchMovies(_moviesFilter.value)
                }
        }
    }

    private fun fetchMovies(moviesFilter: MoviesFilter) {
        _uiState.update { MoviesUiState.Loading }
        _moviesFilter.value = moviesFilter

        try {
            val pagingFlow = getMoviesUseCase(moviesFilter)
                .cachedIn(viewModelScope)
            _movies.value = pagingFlow
            _uiState.update { MoviesUiState.Success }
        } catch (e: Exception) {
            Logger.e("MoviesViewModel", "Error loading movies for genre ${moviesFilter.genreFilter.toQueryParam()}")

            val userMessage = when (e) {
                is java.net.SocketTimeoutException -> "Connection timeout. Please try again."
                is java.io.IOException -> "Network error. Please check your connection."
                else -> "Unable to load movies. Please try again."
            }
            _uiState.update { MoviesUiState.Error(userMessage) }
        }
    }

    fun onFilterChanged(moviesFilter: MoviesFilter){
        _moviesFilter.value = moviesFilter
    }

    fun refresh() {
        viewModelScope.launch {
            _movies.value = null
            refreshTrigger.trySend(Unit)
        }
    }

    fun retry(){
        refresh()
    }

    fun clearError() {
        if (_uiState.value is MoviesUiState.Error) {
            _uiState.update { MoviesUiState.Idle }
        }
    }

    public override fun onCleared() {
        super.onCleared()
        _movies.value = null
    }
}


