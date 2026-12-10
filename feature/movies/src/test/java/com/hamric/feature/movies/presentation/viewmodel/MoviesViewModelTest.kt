package com.hamric.feature.movies.presentation.viewmodel

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.paging.PagingData
import com.google.common.truth.Truth.assertThat
import com.hamric.core.model.GenreFilter
import com.hamric.core.model.MoviesFilter
import com.hamric.core.utility.Logger
import com.hamric.feature.movies.domain.usecase.GetMoviesUseCase
import com.hamric.feature.movies.presentation.ui.state.MoviesUiState
import com.hamric.feature.movies.utils.CoroutineTestRule
import com.hamric.feature.movies.utils.TestDataFactory
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.runs
import io.mockk.unmockkObject
import io.mockk.verify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import java.net.SocketTimeoutException
import kotlin.test.assertIs

@OptIn(ExperimentalCoroutinesApi::class)
class MoviesViewModelTest {

    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    @get:Rule
    val coroutineTestRule = CoroutineTestRule()

    private lateinit var viewModel: MoviesViewModel
    private lateinit var getMoviesUseCase: GetMoviesUseCase

    @Before
    fun setup() {
        mockkObject(Logger)
        every { Logger.e(any(), any()) } just runs
        every { Logger.d(any(), any()) } just runs

        getMoviesUseCase = mockk()
        every { getMoviesUseCase(any()) } returns flowOf(PagingData.from(TestDataFactory.createMovieList(3)))
    }

    @After
    fun tearDown() {
        unmockkObject(Logger)
    }

    @Test
    fun `init fetches default filter and transitions to Success with non-null movies`() = runTest {
        viewModel = MoviesViewModel(getMoviesUseCase)
        advanceUntilIdle()

        assertIs<MoviesUiState.Success>(viewModel.uiState.value)
        assertThat(viewModel.movies.value).isNotNull()
        verify(exactly = 1) { getMoviesUseCase(MoviesFilter()) }
    }

    @Test
    fun `onFilterChanged updates filter and triggers new fetch`() = runTest {
        val updatedFilter = MoviesFilter(
            keyword = "matrix",
            genreFilter = GenreFilter(genreIds = setOf(28))
        )
        viewModel = MoviesViewModel(getMoviesUseCase)
        advanceUntilIdle()

        viewModel.onFilterChanged(updatedFilter)
        advanceUntilIdle()

        assertIs<MoviesUiState.Success>(viewModel.uiState.value)
        assertThat(viewModel.movies.value).isNotNull()
        verify(exactly = 1) { getMoviesUseCase(MoviesFilter()) }
        verify(exactly = 1) { getMoviesUseCase(updatedFilter) }
    }

    @Test
    fun `refresh re-fetches current filter and updates state to Success`() = runTest {
        val filter = MoviesFilter(keyword = "dune")
        viewModel = MoviesViewModel(getMoviesUseCase)
        advanceUntilIdle()

        viewModel.onFilterChanged(filter)
        advanceUntilIdle()

        viewModel.refresh()
        advanceUntilIdle()

        assertIs<MoviesUiState.Success>(viewModel.uiState.value)
        assertThat(viewModel.movies.value).isNotNull()
        verify(exactly = 2) { getMoviesUseCase(filter) }
    }

    @Test
    fun `retry delegates to refresh and reloads movies`() = runTest {
        viewModel = MoviesViewModel(getMoviesUseCase)
        advanceUntilIdle()

        viewModel.retry()
        advanceUntilIdle()

        assertIs<MoviesUiState.Success>(viewModel.uiState.value)
        assertThat(viewModel.movies.value).isNotNull()
        verify(exactly = 2) { getMoviesUseCase(MoviesFilter()) }
    }

    @Test
    fun `fetchMovies maps SocketTimeoutException to timeout message`() = runTest {
        every { getMoviesUseCase(any()) } throws SocketTimeoutException("timeout")

        viewModel = MoviesViewModel(getMoviesUseCase)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertIs<MoviesUiState.Error>(state)
        assertThat(state.message).isEqualTo("Connection timeout. Please try again.")
    }

    @Test
    fun `fetchMovies maps IOException to network error message`() = runTest {
        every { getMoviesUseCase(any()) } throws IOException("no internet")

        viewModel = MoviesViewModel(getMoviesUseCase)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertIs<MoviesUiState.Error>(state)
        assertThat(state.message).isEqualTo("Network error. Please check your connection.")
    }

    @Test
    fun `fetchMovies maps unexpected exception to generic error message`() = runTest {
        every { getMoviesUseCase(any()) } throws IllegalStateException("boom")

        viewModel = MoviesViewModel(getMoviesUseCase)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertIs<MoviesUiState.Error>(state)
        assertThat(state.message).isEqualTo("Unable to load movies. Please try again.")
    }

    @Test
    fun `clearError resets Error state back to Idle`() = runTest {
        every { getMoviesUseCase(any()) } throws IOException("offline")

        viewModel = MoviesViewModel(getMoviesUseCase)
        advanceUntilIdle()
        assertIs<MoviesUiState.Error>(viewModel.uiState.value)

        viewModel.clearError()

        assertIs<MoviesUiState.Idle>(viewModel.uiState.value)
    }

    @Test
    fun `clearError does not change state when not in Error`() = runTest {
        viewModel = MoviesViewModel(getMoviesUseCase)
        advanceUntilIdle()
        assertIs<MoviesUiState.Success>(viewModel.uiState.value)

        viewModel.clearError()

        assertIs<MoviesUiState.Success>(viewModel.uiState.value)
    }

    @Test
    fun `onCleared clears movies flow reference`() = runTest {
        viewModel = MoviesViewModel(getMoviesUseCase)
        advanceUntilIdle()
        assertThat(viewModel.movies.value).isNotNull()

        viewModel.onCleared()

        assertThat(viewModel.movies.value).isNull()
    }
}