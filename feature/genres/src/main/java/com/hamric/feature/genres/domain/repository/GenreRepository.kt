package com.hamric.feature.genres.domain.repository

import com.hamric.core.model.Genre
import kotlinx.coroutines.flow.Flow

interface GenreRepository {
    fun observeGenres(): Flow<List<Genre>>
    suspend fun syncGenres(forceRefresh: Boolean = false): Result<Unit>
}