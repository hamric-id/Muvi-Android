package com.hamric.feature.genres.presentation.viewmodel

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import com.hamric.core.model.Genre
import com.hamric.core.utility.Logger
import com.hamric.feature.genres.domain.usecase.ObserveGenresUseCase
import com.hamric.feature.genres.domain.usecase.SyncGenresUseCase
import com.hamric.feature.genres.presentation.state.GenresUiState
import com.hamric.feature.genres.utils.CoroutineTestRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.runs
import io.mockk.unmockkObject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import kotlin.test.assertIs

@OptIn(ExperimentalCoroutinesApi::class)
class GenresViewModelTest {

    @get:Rule
    val coroutineTestRule = CoroutineTestRule()

    private lateinit var viewModel: GenresViewModel
    private val mockObserveGenresUseCase: ObserveGenresUseCase = mockk()
    private val mockSyncGenresUseCase: SyncGenresUseCase = mockk()

    @Before
    fun setup() {
        mockkObject(Logger)
        every { Logger.e(any(), any()) } just runs

        every { mockObserveGenresUseCase() } returns flowOf(emptyList())
        coEvery { mockSyncGenresUseCase(any()) } returns Result.success(Unit)
    }

    @After
    fun tearDown() {
        unmockkObject(Logger)
    }

    @Test
    fun `init should update state to Success when observeGenres emits genres`() = runTest {
        val expectedGenres = listOf(
            Genre(id = 28, name = "Action", posterPath = "/action.jpg"),
            Genre(id = 35, name = "Comedy", posterPath = "/comedy.jpg"),
            Genre(id = 18, name = "Drama", posterPath = null)
        )
        every { mockObserveGenresUseCase() } returns flowOf(expectedGenres)

        viewModel = GenresViewModel(mockObserveGenresUseCase, mockSyncGenresUseCase)
        advanceUntilIdle()

        viewModel.uiState.test {
            val state = awaitItem()
            assertIs<GenresUiState.Success>(state)
            assertThat(state.genres).isEqualTo(expectedGenres)
            cancelAndIgnoreRemainingEvents()
        }
        coVerify(exactly = 1) { mockSyncGenresUseCase(forceRefresh = false) }
    }

    @Test
    fun `uiState reacts automatically when posterPath updates in observed flow`() = runTest {
        val genresFlow = MutableStateFlow(
            listOf(Genre(id = 28, name = "Action", posterPath = null))
        )
        every { mockObserveGenresUseCase() } returns genresFlow

        viewModel = GenresViewModel(mockObserveGenresUseCase, mockSyncGenresUseCase)
        advanceUntilIdle()

        val initial = viewModel.uiState.value
        assertIs<GenresUiState.Success>(initial)
        assertThat(initial.genres.first().posterPath).isNull()

        genresFlow.value = listOf(Genre(id = 28, name = "Action", posterPath = "/action.jpg"))
        advanceUntilIdle()

        val updated = viewModel.uiState.value
        assertIs<GenresUiState.Success>(updated)
        assertThat(updated.genres.first().posterPath).isEqualTo("/action.jpg")
    }

    @Test
    fun `init should update state to Empty when sync succeeds and observed list is empty`() = runTest {
        every { mockObserveGenresUseCase() } returns flowOf(emptyList())
        coEvery { mockSyncGenresUseCase(false) } returns Result.success(Unit)

        viewModel = GenresViewModel(mockObserveGenresUseCase, mockSyncGenresUseCase)
        advanceUntilIdle()

        viewModel.uiState.test {
            val state = awaitItem()
            assertIs<GenresUiState.Empty>(state)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `init should update state to Error when sync fails and observed list is empty`() = runTest {
        every { mockObserveGenresUseCase() } returns flowOf(emptyList())
        coEvery { mockSyncGenresUseCase(false) } returns Result.failure(Exception("Network error"))

        viewModel = GenresViewModel(mockObserveGenresUseCase, mockSyncGenresUseCase)
        advanceUntilIdle()

        viewModel.uiState.test {
            val state = awaitItem()
            assertIs<GenresUiState.Error>(state)
            assertThat(state.message).isEqualTo("Unable to load genres. Please check your connection.")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `refresh should trigger sync with forceRefresh true`() = runTest {
        val genres = listOf(Genre(id = 28, name = "Action", posterPath = "/action.jpg"))
        every { mockObserveGenresUseCase() } returns flowOf(genres)

        viewModel = GenresViewModel(mockObserveGenresUseCase, mockSyncGenresUseCase)
        advanceUntilIdle()

        viewModel.refresh()
        advanceUntilIdle()

        coVerify(exactly = 1) { mockSyncGenresUseCase(forceRefresh = false) }
        coVerify(exactly = 1) { mockSyncGenresUseCase(forceRefresh = true) }
        assertThat(viewModel.isRefreshing.value).isFalse()
    }

    @Test
    fun `retry should trigger sync with forceRefresh true`() = runTest {
        val genres = listOf(Genre(id = 28, name = "Action", posterPath = "/action.jpg"))
        every { mockObserveGenresUseCase() } returns flowOf(genres)

        viewModel = GenresViewModel(mockObserveGenresUseCase, mockSyncGenresUseCase)
        advanceUntilIdle()

        viewModel.retry()
        advanceUntilIdle()

        coVerify(exactly = 1) { mockSyncGenresUseCase(forceRefresh = true) }
        assertThat(viewModel.isRefreshing.value).isFalse()
    }

    @Test
    fun `multiple rapid refreshes should complete cleanly without issues`() = runTest {
        val genres = listOf(Genre(id = 28, name = "Action", posterPath = "/action.jpg"))
        every { mockObserveGenresUseCase() } returns flowOf(genres)

        viewModel = GenresViewModel(mockObserveGenresUseCase, mockSyncGenresUseCase)
        advanceUntilIdle()

        viewModel.refresh()
        viewModel.refresh()
        viewModel.refresh()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertIs<GenresUiState.Success>(state)
        assertThat(state.genres).isEqualTo(genres)
        assertThat(viewModel.isRefreshing.value).isFalse()
    }
}