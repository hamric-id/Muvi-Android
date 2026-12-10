package com.hamric.feature.movies.domain.usecase

import androidx.paging.PagingData
import com.google.common.truth.Truth.assertThat
import com.hamric.core.model.GenreFilter
import com.hamric.core.model.MoviesFilter
import com.hamric.feature.movies.domain.repository.MoviesRepository
import com.hamric.feature.movies.utils.CoroutineTestRule
import com.hamric.feature.movies.utils.TestDataFactory
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GetMoviesUseCaseTest {

    @get:Rule
    val coroutineTestRule = CoroutineTestRule()

    private lateinit var useCase: GetMoviesUseCase
    private lateinit var repository: MoviesRepository

    @Before
    fun setup() {
        repository = mockk()
        useCase = GetMoviesUseCase(repository)
    }

    @Test
    fun `invoke delegates MoviesFilter to repository and returns paging flow`() = runTest {
        val filter = MoviesFilter(
            keyword = "inception",
            genreFilter = GenreFilter(genreIds = setOf(28, 878))
        )
        val expectedPagingData = PagingData.from(TestDataFactory.createMovieList(3))
        every { repository.getMoviesByGenre(filter) } returns flowOf(expectedPagingData)

        val result = useCase(filter)

        assertThat(result).isNotNull()
        verify(exactly = 1) { repository.getMoviesByGenre(filter) }
    }

    @Test
    fun `invoke works with default empty MoviesFilter`() = runTest {
        val defaultFilter = MoviesFilter()
        every { repository.getMoviesByGenre(defaultFilter) } returns flowOf(PagingData.empty())

        val result = useCase(defaultFilter)

        assertThat(result).isNotNull()
        verify(exactly = 1) { repository.getMoviesByGenre(defaultFilter) }
    }
}