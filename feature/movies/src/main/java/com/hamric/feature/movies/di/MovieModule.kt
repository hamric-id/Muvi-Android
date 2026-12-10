package com.hamric.feature.movies.di

import com.hamric.feature.movies.data.repository.MoviesRepositoryImpl
import com.hamric.feature.movies.domain.repository.MoviesRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class MovieModule {

    @Binds
    @Singleton
    abstract fun bindMovieRepository(
        impl: MoviesRepositoryImpl
    ): MoviesRepository
}