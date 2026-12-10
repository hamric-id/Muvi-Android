package com.hamric.feature.movies.domain.repository

import androidx.paging.PagingData
import com.hamric.core.model.Movie
import com.hamric.core.model.MoviesFilter
import kotlinx.coroutines.flow.Flow

interface MoviesRepository {
    fun getMoviesByGenre(movieFilter: MoviesFilter): Flow<PagingData<Movie>>
}