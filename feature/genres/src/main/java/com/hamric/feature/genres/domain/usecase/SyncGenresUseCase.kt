package com.hamric.feature.genres.domain.usecase

import com.hamric.feature.genres.domain.repository.GenreRepository
import javax.inject.Inject

class SyncGenresUseCase @Inject constructor(
    private val repository: GenreRepository
) {
    suspend operator fun invoke(forceRefresh: Boolean = false): Result<Unit> {
        return repository.syncGenres(forceRefresh)
    }
}