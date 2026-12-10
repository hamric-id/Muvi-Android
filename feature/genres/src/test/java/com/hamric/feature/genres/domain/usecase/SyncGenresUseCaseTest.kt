package com.hamric.feature.genres.domain.usecase

import com.google.common.truth.Truth.assertThat
import com.hamric.feature.genres.domain.repository.GenreRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test

class SyncGenresUseCaseTest {

    private lateinit var useCase: SyncGenresUseCase
    private val mockRepository: GenreRepository = mockk()

    @Before
    fun setup() {
        useCase = SyncGenresUseCase(mockRepository)
    }

    @Test
    fun `invoke delegates to repository with default forceRefresh false`() = runTest {
        coEvery { mockRepository.syncGenres(false) } returns Result.success(Unit)

        val result = useCase()

        assertThat(result.isSuccess).isTrue()
        coVerify(exactly = 1) { mockRepository.syncGenres(false) }
    }

    @Test
    fun `invoke forwards forceRefresh true to repository`() = runTest {
        coEvery { mockRepository.syncGenres(true) } returns Result.success(Unit)

        val result = useCase(forceRefresh = true)

        assertThat(result.isSuccess).isTrue()
        coVerify(exactly = 1) { mockRepository.syncGenres(true) }
    }

    @Test
    fun `invoke returns failure when repository sync fails`() = runTest {
        val exception = RuntimeException("Sync failed")
        coEvery { mockRepository.syncGenres(false) } returns Result.failure(exception)

        val result = useCase()

        assertThat(result.isFailure).isTrue()
        assertThat(result.exceptionOrNull()).isEqualTo(exception)
    }
}