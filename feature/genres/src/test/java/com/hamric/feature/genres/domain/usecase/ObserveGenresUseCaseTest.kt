package com.hamric.feature.genres.domain.usecase

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import com.hamric.core.model.Genre
import com.hamric.feature.genres.domain.repository.GenreRepository
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test

class ObserveGenresUseCaseTest {

    private lateinit var useCase: ObserveGenresUseCase
    private val mockRepository: GenreRepository = mockk()

    @Before
    fun setup() {
        useCase = ObserveGenresUseCase(mockRepository)
    }

    @Test
    fun `invoke returns flow of genres from repository`() = runTest {
        val expectedGenres = listOf(
            Genre(id = 28, name = "Action", posterPath = "/action.jpg"),
            Genre(id = 35, name = "Comedy", posterPath = null)
        )
        every { mockRepository.observeGenres() } returns flowOf(expectedGenres)

        useCase().test {
            assertThat(awaitItem()).isEqualTo(expectedGenres)
            awaitComplete()
        }

        verify(exactly = 1) { mockRepository.observeGenres() }
    }

    @Test
    fun `invoke emits empty list when repository has no genres`() = runTest {
        every { mockRepository.observeGenres() } returns flowOf(emptyList())

        useCase().test {
            assertThat(awaitItem()).isEmpty()
            awaitComplete()
        }
    }
}