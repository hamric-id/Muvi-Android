package com.hamric.feature.movies.data.paging

import androidx.paging.PagingSource
import androidx.paging.PagingState
import com.google.common.truth.Truth.assertThat
import com.hamric.core.model.GenreFilter
import com.hamric.core.model.Movie
import com.hamric.core.model.MoviesFilter
import com.hamric.core.network.api.TmdbApi
import com.hamric.feature.movies.utils.TestDataFactory
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import java.io.IOException
import kotlin.test.assertIs

class MoviesPagingSourceTest {

    private lateinit var api: TmdbApi

    @Before
    fun setup() {
        api = mockk()
    }

    @Test
    fun `load returns Page with mapped movies and nextKey when more pages exist`() = runTest {
        val filter = MoviesFilter(
            keyword = "space",
            genreFilter = GenreFilter(genreIds = setOf(878))
        )
        val responses = listOf(
            TestDataFactory.createMovieResponse(id = 10, title = "Movie 10"),
            TestDataFactory.createMovieResponse(id = 11, title = "Movie 11")
        )
        coEvery {
            api.getMovies(
                genreIds = filter.genreFilter.toQueryParam().orEmpty(),
                keyword = "space",
                page = 1
            )
        } returns TestDataFactory.createMoviesResponse(
            page = 1,
            results = responses,
            totalPages = 3,
            totalResults = 60
        )

        val pagingSource = MoviesPagingSource(api, filter)
        val result = pagingSource.load(
            PagingSource.LoadParams.Refresh(
                key = null,
                loadSize = 20,
                placeholdersEnabled = false
            )
        )

        val page = assertIs<PagingSource.LoadResult.Page<Int, Movie>>(result)
        assertThat(page.data.map { it.id }).containsExactly(10, 11).inOrder()
        assertThat(page.prevKey).isNull()
        assertThat(page.nextKey).isEqualTo(2)
        coVerify(exactly = 1) {
            api.getMovies(
                genreIds = filter.genreFilter.toQueryParam().orEmpty(),
                keyword = "space",
                page = 1
            )
        }
    }

    @Test
    fun `load sets prevKey and null nextKey on final page`() = runTest {
        val filter = MoviesFilter()
        coEvery {
            api.getMovies(
                genreIds = any(),
                keyword = "",
                page = 3
            )
        } returns TestDataFactory.createMoviesResponse(
            page = 3,
            results = listOf(TestDataFactory.createMovieResponse(id = 99)),
            totalPages = 3,
            totalResults = 41
        )

        val pagingSource = MoviesPagingSource(api, filter)
        val result = pagingSource.load(
            PagingSource.LoadParams.Append(
                key = 3,
                loadSize = 20,
                placeholdersEnabled = false
            )
        )

        val page = assertIs<PagingSource.LoadResult.Page<Int, Movie>>(result)
        assertThat(page.prevKey).isEqualTo(2)
        assertThat(page.nextKey).isNull()
    }

    @Test
    fun `load returns Error when api throws exception`() = runTest {
        val error = IOException("Network failure")
        coEvery { api.getMovies(any(), any(), any(), any()) } throws error

        val pagingSource = MoviesPagingSource(api, MoviesFilter())
        val result = pagingSource.load(
            PagingSource.LoadParams.Refresh(
                key = null,
                loadSize = 20,
                placeholdersEnabled = false
            )
        )

        val loadError = assertIs<PagingSource.LoadResult.Error<Int, Movie>>(result)
        assertThat(loadError.throwable).isEqualTo(error)
    }

    @Test
    fun `getRefreshKey returns 1`() {
        val pagingSource = MoviesPagingSource(api, MoviesFilter())
        val state = PagingState<Int, Movie>(
            pages = emptyList(),
            anchorPosition = null,
            config = androidx.paging.PagingConfig(pageSize = 20),
            leadingPlaceholderCount = 0
        )

        assertThat(pagingSource.getRefreshKey(state)).isEqualTo(1)
    }
}