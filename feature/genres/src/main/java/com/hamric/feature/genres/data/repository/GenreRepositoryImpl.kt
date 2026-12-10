package com.hamric.feature.genres.data.repository

import com.hamric.core.database.dao.GenreDao
import com.hamric.core.database.entity.GenreEntity
import com.hamric.core.model.Genre
import com.hamric.core.model.GenreFilter
import com.hamric.core.model.GenreFilterLogic
import com.hamric.core.network.api.TmdbApi
import com.hamric.feature.genres.domain.repository.GenreRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import javax.inject.Inject

class GenreRepositoryImpl @Inject constructor(
    private val api: TmdbApi,
    private val previewDao: GenreDao
) : GenreRepository {

    private val baseGenres = MutableStateFlow<List<Genre>>(emptyList())

    override fun observeGenres(): Flow<List<Genre>> {
        return combine(baseGenres, previewDao.observeAll()) { genres, previews ->
            val postersByGenreId = previews.associate { it.genreId to it.posterPath }
            genres.map { genre ->
                Genre(
                    id = genre.id,
                    name = genre.name,
                    posterPath = postersByGenreId[genre.id]
                )
            }
        }
    }

    override suspend fun syncGenres(forceRefresh: Boolean): Result<Unit> {
        return try {
            val genres = if (forceRefresh || baseGenres.value.isEmpty()) {
                val fetched = api.getGenres().genres.map { dto ->
                    Genre(id = dto.id, name = dto.name, posterPath = null)
                }
                baseGenres.value = fetched
                fetched
            } else {
                baseGenres.value
            }

            if (genres.isEmpty()) return Result.success(Unit)

            val allGenreIds = genres.map { it.id }.toSet()

            for (pass in 1..3) {
                val cachedPosters = previewDao.observeAll().first()
                    .associate { it.genreId to it.posterPath }

                val remainingIds = allGenreIds
                    .filter { id -> cachedPosters[id].isNullOrBlank() }
                    .toSet()

                if (remainingIds.isEmpty()) break

                val query = GenreFilter(
                    genreIds = remainingIds,
                    logic = GenreFilterLogic.OR
                ).toQueryParam()

                if (query.isNullOrBlank()) break

                val movies = api.getMovies(
                    genreIds = query,
                    page = pass
                ).results

                val now = System.currentTimeMillis()
                val usedPosters = cachedPosters.values.filterNotNull().toMutableSet()
                val foundInPass = mutableMapOf<Int, GenreEntity>()

                for (movie in movies) {
                    val poster = movie.posterPath
                    if (poster.isNullOrBlank() || poster in usedPosters) continue

                    val targetGenreId = movie.genreIds.orEmpty()
                        .firstOrNull { it in remainingIds && it !in foundInPass }
                        ?: continue

                    foundInPass[targetGenreId] = GenreEntity(
                        genreId = targetGenreId,
                        posterPath = poster,
                        updatedAt = now
                    )
                    usedPosters.add(poster)
                }

                if (foundInPass.isEmpty()) break
                previewDao.upsertAll(foundInPass.values.toList())
            }

            resolveDuplicatePosters(allGenreIds)

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun resolveDuplicatePosters(allGenreIds: Set<Int>) {
        val currents = previewDao.observeAll().first()
            .filter { it.genreId in allGenreIds && it.posterPath.isNotBlank() }

        val usedPosters = currents.map { it.posterPath }.toMutableSet()
        val duplicatesByPoster = currents.groupBy { it.posterPath }
            .filterValues { it.size > 1 }

        if (duplicatesByPoster.isEmpty()) return

        val now = System.currentTimeMillis()
        val replacements = mutableListOf<GenreEntity>()

        for ((_, collidingEntries) in duplicatesByPoster) {
            val keepGenreId = collidingEntries.first().genreId
            val genresToReplace = collidingEntries.drop(1)

            for (entry in genresToReplace) {
                val excludedIds = GenreFilter(
                    genreIds = setOf(keepGenreId),
                    logic = GenreFilterLogic.OR
                ).toQueryParam().orEmpty()

                val candidates = api.getMovies(
                    genreIds = entry.genreId.toString(),
                    withoutGenreIds = excludedIds,
                    page = 1
                ).results

                val uniquePoster = candidates
                    .mapNotNull { it.posterPath }
                    .firstOrNull { it.isNotBlank() && it !in usedPosters }

                if (uniquePoster != null) {
                    replacements.add(
                        GenreEntity(
                            genreId = entry.genreId,
                            posterPath = uniquePoster,
                            updatedAt = now
                        )
                    )
                    usedPosters.add(uniquePoster)
                }
            }
        }

        if (replacements.isNotEmpty()) {
            previewDao.upsertAll(replacements)
        }
    }
}