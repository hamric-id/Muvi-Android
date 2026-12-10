package com.hamric.feature.genres.data.repository

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import com.hamric.core.database.dao.GenreDao
import com.hamric.core.database.entity.GenreEntity
import com.hamric.core.network.api.TmdbApi
import com.hamric.core.network.response.GenreResponse
import com.hamric.core.network.response.GenresResponse
import com.hamric.core.network.response.MovieResponse
import com.hamric.core.network.response.MoviesResponse
import com.hamric.feature.genres.utils.CoroutineTestRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.never
import org.mockito.Mockito.verify
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
class GenreRepositoryImplTest {

    @get:Rule
    val coroutineTestRule = CoroutineTestRule()

    private lateinit var repository: GenreRepositoryImpl
    private val mockApi: TmdbApi = mock()
    private lateinit var fakeDao: FakeGenreDao

    @Before
    fun setup() {
        fakeDao = FakeGenreDao()
        repository = GenreRepositoryImpl(mockApi, fakeDao)
    }

    @Test
    fun `syncGenres fetches genres and missing posters and emits combined Genre list`() = runTest {
        whenever(mockApi.getGenres()).thenReturn(
            GenresResponse(
                listOf(
                    GenreResponse(id = 28, name = "Action"),
                    GenreResponse(id = 35, name = "Comedy")
                )
            )
        )
        whenever(
            mockApi.getMovies(
                genreIds = eq("28|35"),
                withoutGenreIds = eq(""),
                keyword = eq(""),
                page = eq(1)
            )
        ).thenReturn(
            MoviesResponse(
                page = 1,
                totalPages = 1,
                totalResults = 2,
                results = listOf(
                    sampleMovie(id = 1, posterPath = "/action.jpg", genreIds = listOf(28)),
                    sampleMovie(id = 2, posterPath = "/comedy.jpg", genreIds = listOf(35))
                )
            )
        )

        repository.observeGenres().test {
            assertThat(awaitItem()).isEmpty()

            val result = repository.syncGenres()
            assertThat(result.isSuccess).isTrue()

            val latest = expectMostRecentItem()
            assertThat(latest).hasSize(2)
            assertThat(latest[0].id).isEqualTo(28)
            assertThat(latest[0].name).isEqualTo("Action")
            assertThat(latest[0].posterPath).isEqualTo("/action.jpg")
            assertThat(latest[1].id).isEqualTo(35)
            assertThat(latest[1].name).isEqualTo("Comedy")
            assertThat(latest[1].posterPath).isEqualTo("/comedy.jpg")

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `syncGenres skips getMovies when all genres already have cached posters`() = runTest {
        fakeDao.upsertAll(
            listOf(
                GenreEntity(genreId = 28, posterPath = "/cached_action.jpg", updatedAt = 100L),
                GenreEntity(genreId = 35, posterPath = "/cached_comedy.jpg", updatedAt = 100L)
            )
        )
        whenever(mockApi.getGenres()).thenReturn(
            GenresResponse(
                listOf(
                    GenreResponse(id = 28, name = "Action"),
                    GenreResponse(id = 35, name = "Comedy")
                )
            )
        )

        val result = repository.syncGenres()

        assertThat(result.isSuccess).isTrue()
        verify(mockApi, never()).getMovies(any(), any(), any(), any())
    }

    @Test
    fun `syncGenres runs second pass only for remaining missing genreIds`() = runTest {
        whenever(mockApi.getGenres()).thenReturn(
            GenresResponse(
                listOf(
                    GenreResponse(id = 28, name = "Action"),
                    GenreResponse(id = 99, name = "Documentary")
                )
            )
        )
        whenever(
            mockApi.getMovies(
                genreIds = eq("28|99"),
                withoutGenreIds = eq(""),
                keyword = eq(""),
                page = eq(1)
            )
        ).thenReturn(
            MoviesResponse(
                page = 1,
                totalPages = 2,
                totalResults = 2,
                results = listOf(
                    sampleMovie(id = 1, posterPath = "/action.jpg", genreIds = listOf(28))
                )
            )
        )
        whenever(
            mockApi.getMovies(
                genreIds = eq("99"),
                withoutGenreIds = eq(""),
                keyword = eq(""),
                page = eq(2)
            )
        ).thenReturn(
            MoviesResponse(
                page = 2,
                totalPages = 2,
                totalResults = 2,
                results = listOf(
                    sampleMovie(id = 2, posterPath = "/doc.jpg", genreIds = listOf(99))
                )
            )
        )

        val result = repository.syncGenres()

        assertThat(result.isSuccess).isTrue()
        val cached = fakeDao.currentItems().associateBy { it.genreId }
        assertThat(cached[28]?.posterPath).isEqualTo("/action.jpg")
        assertThat(cached[99]?.posterPath).isEqualTo("/doc.jpg")
    }

    @Test
    fun `syncGenres resolves duplicate posterPath using withoutGenreIds`() = runTest {
        fakeDao.upsertAll(
            listOf(
                GenreEntity(genreId = 28, posterPath = "/shared.jpg", updatedAt = 100L),
                GenreEntity(genreId = 12, posterPath = "/shared.jpg", updatedAt = 100L)
            )
        )
        whenever(mockApi.getGenres()).thenReturn(
            GenresResponse(
                listOf(
                    GenreResponse(id = 28, name = "Action"),
                    GenreResponse(id = 12, name = "Adventure")
                )
            )
        )
        whenever(
            mockApi.getMovies(
                genreIds = eq("12"),
                withoutGenreIds = eq("28"),
                keyword = eq(""),
                page = eq(1)
            )
        ).thenReturn(
            MoviesResponse(
                page = 1,
                totalPages = 1,
                totalResults = 1,
                results = listOf(
                    sampleMovie(id = 5, posterPath = "/adventure_unique.jpg", genreIds = listOf(12))
                )
            )
        )

        val result = repository.syncGenres()

        assertThat(result.isSuccess).isTrue()
        val cached = fakeDao.currentItems().associateBy { it.genreId }
        assertThat(cached[28]?.posterPath).isEqualTo("/shared.jpg")
        assertThat(cached[12]?.posterPath).isEqualTo("/adventure_unique.jpg")
    }

    @Test
    fun `syncGenres returns failure when API throws exception`() = runTest {
        whenever(mockApi.getGenres()).thenThrow(RuntimeException("Network error"))

        val result = repository.syncGenres()

        assertThat(result.isFailure).isTrue()
        assertThat(result.exceptionOrNull()).isNotNull()
    }

    @Test
    fun `syncGenres handles empty genre list from API without calling getMovies`() = runTest {
        whenever(mockApi.getGenres()).thenReturn(GenresResponse(emptyList()))

        val result = repository.syncGenres()

        assertThat(result.isSuccess).isTrue()
        verify(mockApi, never()).getMovies(any(), any(), any(), any())
    }

    private fun sampleMovie(
        id: Int,
        posterPath: String?,
        genreIds: List<Int>
    ) = MovieResponse(
        id = id,
        title = "Movie $id",
        posterPath = posterPath,
        backdropPath = null,
        overview = "",
        releaseDate = "2026-01-01",
        voteAverage = 7.5,
        voteCount = 100,
        genreIds = genreIds
    )

    private class FakeGenreDao : GenreDao {
        private val items = MutableStateFlow<List<GenreEntity>>(emptyList())

        override fun observeAll(): Flow<List<GenreEntity>> = items

        override suspend fun upsertAll(items: List<GenreEntity>) {
            this.items.update { current ->
                val map = current.associateBy { it.genreId }.toMutableMap()
                items.forEach { map[it.genreId] = it }
                map.values.toList()
            }
        }

        fun currentItems(): List<GenreEntity> = items.value
    }
}