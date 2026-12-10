package com.hamric.feature.movies.data.repository

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import com.hamric.core.model.Movie
import com.hamric.core.model.MoviesFilter
import com.hamric.core.network.api.TmdbApi
import com.hamric.feature.movies.data.paging.MoviesDeduplicatingPagingSource
import com.hamric.feature.movies.data.paging.MoviesPagingSource
import com.hamric.feature.movies.domain.repository.MoviesRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject



class MoviesRepositoryImpl @Inject constructor(
    private val api: TmdbApi
) : MoviesRepository {

    override fun getMoviesByGenre(moviesFilter: MoviesFilter): Flow<PagingData<Movie>> {
        return Pager(
            config = PagingConfig(
                pageSize = 20,
                initialLoadSize = 20,
                prefetchDistance = 1,
                enablePlaceholders = false
            ),
            pagingSourceFactory = {
                MoviesDeduplicatingPagingSource(
                    MoviesPagingSource(api, moviesFilter)
                )
            }
        ).flow
    }
}

