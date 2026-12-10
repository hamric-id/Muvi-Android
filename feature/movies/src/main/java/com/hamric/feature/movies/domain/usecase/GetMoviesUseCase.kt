package com.hamric.feature.movies.domain.usecase

import androidx.paging.PagingData
import com.hamric.core.model.Movie
import com.hamric.core.model.MoviesFilter
import com.hamric.feature.movies.domain.repository.MoviesRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject


class GetMoviesUseCase @Inject constructor(
    private val repository: MoviesRepository
) {
    operator fun invoke(moviesFilter: MoviesFilter): Flow<PagingData<Movie>> {
        return repository.getMoviesByGenre(moviesFilter)
    }
}
