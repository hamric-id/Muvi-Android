package com.hamric.feature.genres.domain.usecase

import com.hamric.core.model.Genre
import com.hamric.feature.genres.domain.repository.GenreRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject


class ObserveGenresUseCase @Inject constructor(
    private val repository: GenreRepository
) {
    operator fun invoke(): Flow<List<Genre>> = repository.observeGenres()
}