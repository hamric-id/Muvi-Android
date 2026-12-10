package com.hamric.core.network.api

import com.hamric.core.network.response.GenresResponse
import com.hamric.core.network.response.MoviesResponse
import retrofit2.http.GET
import retrofit2.http.Query

interface TmdbApi {
    @GET("genre/movie/list")
    suspend fun getGenres(): GenresResponse

    @GET("discover/movie")
    suspend fun getMovies(
        @Query("with_genres") genreIds: String = "",
        @Query("without_genres") withoutGenreIds: String = "",
        @Query("with_keywords") keyword: String = "",
        @Query("page") page: Int = 1
    ): MoviesResponse
}