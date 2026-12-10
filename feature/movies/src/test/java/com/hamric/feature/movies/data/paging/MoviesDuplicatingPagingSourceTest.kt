package com.hamric.feature.movies.data.paging

import androidx.paging.PagingSource
import androidx.paging.PagingState
import com.google.common.truth.Truth.assertThat
import com.hamric.core.model.Movie
import com.hamric.core.utility.Logger
import com.hamric.feature.movies.utils.TestDataFactory
import io.mockk.every
import io.mockk.just
import io.mockk.mockkObject
import io.mockk.runs
import io.mockk.unmockkObject
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import kotlin.test.assertIs

class MoviesDeduplicatingPagingSourceTest {

    @Before
    fun setup() {
        mockkObject(Logger)
        every { Logger.d(any(), any()) } just runs
    }

    @After
    fun tearDown() {
        unmockkObject(Logger)
    }

    @Test
    fun `load filters out duplicate movie IDs across pages`() = runTest {
        val page1Movies = listOf(
            TestDataFactory.createMovie(id = 1, title = "First"),
            TestDataFactory.createMovie(id = 2, title = "Second")
        )
        val page2Movies = listOf(
            TestDataFactory.createMovie(id = 2, title = "Duplicate Second"),
            TestDataFactory.createMovie(id = 3, title = "Third")
        )

        val fakeDelegate = object : PagingSource<Int, Movie>() {
            override suspend fun load(params: LoadParams<Int>): LoadResult<Int, Movie> {
                return when (params.key ?: 1) {
                    1 -> LoadResult.Page(data = page1Movies, prevKey = null, nextKey = 2)
                    else -> LoadResult.Page(data = page2Movies, prevKey = 1, nextKey = 3)
                }
            }

            override fun getRefreshKey(state: PagingState<Int, Movie>): Int? = 1
        }

        val dedupSource = MoviesDeduplicatingPagingSource(fakeDelegate)

        val firstPage = assertIs<PagingSource.LoadResult.Page<Int, Movie>>(
            dedupSource.load(PagingSource.LoadParams.Refresh(null, 20, false))
        )
        assertThat(firstPage.data.map { it.id }).containsExactly(1, 2).inOrder()
        assertThat(firstPage.nextKey).isEqualTo(2)

        val secondPage = assertIs<PagingSource.LoadResult.Page<Int, Movie>>(
            dedupSource.load(PagingSource.LoadParams.Append(2, 20, false))
        )
        assertThat(secondPage.data.map { it.id }).containsExactly(3)
        assertThat(secondPage.nextKey).isEqualTo(3)
    }

    @Test
    fun `load sets nextKey to null when non-empty page contains only duplicate IDs`() = runTest {
        val initialMovies = listOf(TestDataFactory.createMovie(id = 10))
        val allDuplicatePage = listOf(TestDataFactory.createMovie(id = 10))

        val fakeDelegate = object : PagingSource<Int, Movie>() {
            override suspend fun load(params: LoadParams<Int>): LoadResult<Int, Movie> {
                return when (params.key ?: 1) {
                    1 -> LoadResult.Page(data = initialMovies, prevKey = null, nextKey = 2)
                    else -> LoadResult.Page(data = allDuplicatePage, prevKey = 1, nextKey = 3)
                }
            }

            override fun getRefreshKey(state: PagingState<Int, Movie>): Int? = 1
        }

        val dedupSource = MoviesDeduplicatingPagingSource(fakeDelegate)
        dedupSource.load(PagingSource.LoadParams.Refresh(null, 20, false))

        val nextResult = assertIs<PagingSource.LoadResult.Page<Int, Movie>>(
            dedupSource.load(PagingSource.LoadParams.Append(2, 20, false))
        )
        assertThat(nextResult.data).isEmpty()
        assertThat(nextResult.nextKey).isNull()
    }
}