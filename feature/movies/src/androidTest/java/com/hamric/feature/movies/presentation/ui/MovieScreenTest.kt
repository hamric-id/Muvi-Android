package com.hamric.feature.movies.presentation.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.PagingSource
import androidx.paging.PagingState
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.hamric.core.model.GenreFilter
import com.hamric.core.model.Movie
import com.hamric.core.model.MoviesFilter
import com.hamric.feature.movies.domain.repository.MoviesRepository
import com.hamric.feature.movies.domain.usecase.GetMoviesUseCase
import com.hamric.feature.movies.presentation.ui.components.LoadingIndicator
import com.hamric.feature.movies.presentation.viewmodel.MoviesViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException
import java.net.SocketTimeoutException

@RunWith(AndroidJUnit4::class)
class MovieScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun topBar_isDisplayedWithTitle_andBackButtonInvokesCallback() {
        val repository = FakeMoviesRepository()
        val viewModel = createViewModel(repository)
        var backClicked = false

        composeTestRule.setContent {
            MaterialTheme {
                MoviesScreen(
                    title = "Action Movies",
                    onBack = { backClicked = true },
                    viewModel = viewModel,
                    onMovieClick = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Action Movies").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Back").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Back").performClick()

        assertThat(backClicked).isTrue()
    }

    @Test
    fun topBar_isHidden_whenTitleIsNull() {
        val repository = FakeMoviesRepository()
        val viewModel = createViewModel(repository)

        composeTestRule.setContent {
            MaterialTheme {
                MoviesScreen(
                    title = null,
                    onBack = {},
                    viewModel = viewModel,
                    onMovieClick = {}
                )
            }
        }

        composeTestRule.onNodeWithContentDescription("Back").assertDoesNotExist()
    }

    @Test
    fun moviesList_displaysMovieDetails_andClickingItemInvokesOnMovieClick() {
        val movies = listOf(
            sampleMovie(
                id = 1,
                title = "Inception",
                releaseDate = "2010-07-16",
                voteAverage = 8.4,
                voteCount = 35000,
                overview = "A thief who steals corporate secrets through dream-sharing."
            ),
            sampleMovie(
                id = 2,
                title = "Interstellar",
                releaseDate = "2014-11-07",
                voteAverage = 8.7,
                voteCount = 34000,
                overview = "Explorers travel through a wormhole in space."
            )
        )
        val repository = FakeMoviesRepository { flowOf(PagingData.from(movies)) }
        val viewModel = createViewModel(repository)
        var clickedMovie: Movie? = null

        composeTestRule.setContent {
            MaterialTheme {
                MoviesScreen(
                    onBack = {},
                    viewModel = viewModel,
                    onMovieClick = { clickedMovie = it }
                )
            }
        }

        composeTestRule.onNodeWithText("Inception").assertIsDisplayed()
        composeTestRule.onNodeWithText("2010-07-16").assertIsDisplayed()
        composeTestRule.onNodeWithText("8.4").assertIsDisplayed()
        composeTestRule.onNodeWithText(" (35000 votes)").assertIsDisplayed()
        composeTestRule.onNodeWithText("Interstellar").assertIsDisplayed()

        composeTestRule.onNodeWithText("Interstellar").performClick()

        assertThat(clickedMovie).isEqualTo(movies[1])
    }

    @Test
    fun filterChange_updatesDisplayedMovies() {
        val defaultMovies = listOf(sampleMovie(id = 1, title = "Popular Movie"))
        val filteredMovies = listOf(sampleMovie(id = 2, title = "The Matrix"))
        val repository = FakeMoviesRepository { filter ->
            if (filter.keyword == "matrix" && filter.genreFilter.genreIds == setOf(28)) {
                flowOf(PagingData.from(filteredMovies))
            } else {
                flowOf(PagingData.from(defaultMovies))
            }
        }
        val viewModel = createViewModel(repository)
        val keyword = MutableStateFlow("")
        val genreFilter = MutableStateFlow(GenreFilter())

        composeTestRule.setContent {
            MaterialTheme {
                MoviesScreen(
                    genreFilter = genreFilter,
                    keyword = keyword,
                    onBack = {},
                    viewModel = viewModel,
                    onMovieClick = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Popular Movie").assertIsDisplayed()

        composeTestRule.runOnUiThread {
            keyword.value = "matrix"
            genreFilter.value = GenreFilter(genreIds = setOf(28))
        }

        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithText("The Matrix").fetchSemanticsNodes().isNotEmpty()
        }

        composeTestRule.onNodeWithText("The Matrix").assertIsDisplayed()
        composeTestRule.onNodeWithText("Popular Movie").assertDoesNotExist()
    }

    @Test
    fun initialError_showsErrorState_andRetryReloadsMovies() {
        val recoveredMovies = listOf(sampleMovie(id = 10, title = "Recovered Movie"))
        val repository = FakeMoviesRepository { throw IOException("No internet") }
        val viewModel = createViewModel(repository)

        composeTestRule.setContent {
            MaterialTheme {
                MoviesScreen(
                    onBack = {},
                    viewModel = viewModel,
                    onMovieClick = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Error: Network error. Please check your connection.")
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("Retry").assertIsDisplayed()

        repository.setHandler { flowOf(PagingData.from(recoveredMovies)) }
        composeTestRule.onNodeWithText("Retry").performClick()

        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithText("Recovered Movie").fetchSemanticsNodes().isNotEmpty()
        }

        composeTestRule.onNodeWithText("Recovered Movie").assertIsDisplayed()
        composeTestRule.onNodeWithText("Error: Network error. Please check your connection.")
            .assertDoesNotExist()
    }

    @Test
    fun initialSocketTimeoutError_showsTimeoutMessage() {
        val repository = FakeMoviesRepository { throw SocketTimeoutException("Timeout") }
        val viewModel = createViewModel(repository)

        composeTestRule.setContent {
            MaterialTheme {
                MoviesScreen(
                    onBack = {},
                    viewModel = viewModel,
                    onMovieClick = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Error: Connection timeout. Please try again.")
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("Retry").assertIsDisplayed()
    }

    @Test
    fun errorWithExistingMovies_showsErrorBannerAndKeepsMoviesVisible() {
        val initialMovies = listOf(sampleMovie(id = 1, title = "Cached Movie"))
        val repository = FakeMoviesRepository { filter ->
            if (filter.keyword.isEmpty()) {
                flowOf(PagingData.from(initialMovies))
            } else {
                throw IOException("Network failure")
            }
        }
        val viewModel = createViewModel(repository)
        val keyword = MutableStateFlow("")

        composeTestRule.setContent {
            MaterialTheme {
                MoviesScreen(
                    keyword = keyword,
                    onBack = {},
                    viewModel = viewModel,
                    onMovieClick = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Cached Movie").assertIsDisplayed()

        composeTestRule.runOnUiThread {
            keyword.value = "dune"
        }

        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule
                .onAllNodesWithText("⚠️ Network error. Please check your connection.")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }

        composeTestRule
            .onNodeWithText("⚠️ Network error. Please check your connection.")
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("Cached Movie").assertIsDisplayed()
    }

    @Test
    fun pagingAppendError_showsLoadMoreError_andRetryLoadsNextPage() {
        var shouldFailPageTwo = true
        val pageOneMovies = (1..10).map { index ->
            sampleMovie(id = index, title = "Movie $index")
        }
        val pageTwoMovies = listOf(sampleMovie(id = 11, title = "Movie 11"))

        val repository = FakeMoviesRepository {
            Pager(
                config = PagingConfig(pageSize = 10, prefetchDistance = 1, enablePlaceholders = false),
                pagingSourceFactory = {
                    object : PagingSource<Int, Movie>() {
                        override fun getRefreshKey(state: PagingState<Int, Movie>): Int? = null

                        override suspend fun load(params: LoadParams<Int>): LoadResult<Int, Movie> {
                            val page = params.key ?: 1
                            return when (page) {
                                1 -> LoadResult.Page(
                                    data = pageOneMovies,
                                    prevKey = null,
                                    nextKey = 2
                                )
                                2 -> if (shouldFailPageTwo) {
                                    LoadResult.Error(IOException("Page 2 failed"))
                                } else {
                                    LoadResult.Page(
                                        data = pageTwoMovies,
                                        prevKey = 1,
                                        nextKey = null
                                    )
                                }
                                else -> LoadResult.Page(data = emptyList(), prevKey = null, nextKey = null)
                            }
                        }
                    }
                }
            ).flow
        }
        val viewModel = createViewModel(repository)

        composeTestRule.setContent {
            MaterialTheme {
                MoviesScreen(
                    onBack = {},
                    viewModel = viewModel,
                    onMovieClick = {}
                )
            }
        }

        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithText("Movie 1").fetchSemanticsNodes().isNotEmpty()
        }

        composeTestRule.onNode(hasScrollToIndexAction()).performScrollToIndex(9)

        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule
                .onAllNodesWithText("Error: Failed to load more movies")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }

        composeTestRule.onNode(hasScrollToIndexAction()).performScrollToIndex(10)
        composeTestRule.onNodeWithText("Error: Failed to load more movies").assertIsDisplayed()

        shouldFailPageTwo = false
        composeTestRule.onNodeWithText("Retry").performClick()

        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithText("Movie 11").fetchSemanticsNodes().isNotEmpty()
        }

        composeTestRule.onNode(hasScrollToIndexAction()).performScrollToIndex(10)
        composeTestRule.onNodeWithText("Movie 11").assertIsDisplayed()
    }

    @Test
    fun loadingIndicator_displaysIndeterminateProgressIndicator() {
        composeTestRule.setContent {
            MaterialTheme {
                LoadingIndicator()
            }
        }

        composeTestRule.onNode(
            SemanticsMatcher.expectValue(
                SemanticsProperties.ProgressBarRangeInfo,
                ProgressBarRangeInfo.Indeterminate
            )
        ).assertIsDisplayed()
    }

    private fun createViewModel(repository: MoviesRepository): MoviesViewModel {
        return MoviesViewModel(GetMoviesUseCase(repository))
    }

    private fun sampleMovie(
        id: Int = 1,
        title: String = "Test Movie",
        posterPath: String? = "/poster.jpg",
        backdropPath: String? = "/backdrop.jpg",
        overview: String = "Test overview",
        releaseDate: String = "2024-01-01",
        voteAverage: Double = 7.5,
        voteCount: Int = 100
    ): Movie = Movie(
        id = id,
        title = title,
        posterPath = posterPath,
        backdropPath = backdropPath,
        overview = overview,
        releaseDate = releaseDate,
        voteAverage = voteAverage,
        voteCount = voteCount
    )

    private class FakeMoviesRepository(
        private var handler: (MoviesFilter) -> Flow<PagingData<Movie>> = {
            flowOf(PagingData.from(emptyList()))
        }
    ) : MoviesRepository {
        fun setHandler(newHandler: (MoviesFilter) -> Flow<PagingData<Movie>>) {
            handler = newHandler
        }

        override fun getMoviesByGenre(movieFilter: MoviesFilter): Flow<PagingData<Movie>> {
            return handler(movieFilter)
        }
    }
}
