package com.hamric.feature.movies.data.paging

import android.util.Log
import androidx.paging.PagingSource
import androidx.paging.PagingState
import com.hamric.core.model.Movie
import com.hamric.core.model.MoviesFilter
import com.hamric.core.network.api.TmdbApi
import com.hamric.core.network.mapper.toDomainModel
import com.hamric.core.utility.Logger

class MoviesPagingSource(
    private val api: TmdbApi,
    private val moviesFilter: MoviesFilter
) : PagingSource<Int, Movie>() {

    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, Movie> {
        return try {
            val page = params.key ?: 1
            val response = api.getMovies(
                genreIds = moviesFilter.genreFilter.toQueryParam()  ,
                keyword = moviesFilter.keyword,
                page = page
            )

            val movies = response.results.map { it.toDomainModel() }

            LoadResult.Page(
                data = movies,
                prevKey = if (page > 1) page - 1 else null,
                nextKey = if (response.page < response.totalPages) page + 1 else null
            )
        } catch (e: Exception) {
            LoadResult.Error(e)
        }
    }

    override fun getRefreshKey(state: PagingState<Int, Movie>): Int? {
        return 1
    }
}

