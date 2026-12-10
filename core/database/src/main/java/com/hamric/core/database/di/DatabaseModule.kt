package com.hamric.core.database.di

import android.content.Context
import androidx.room.Room
import com.hamric.core.database.MuviDatabase
import com.hamric.core.database.dao.GenreDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideMuviDatabase(
        @ApplicationContext context: Context
    ): MuviDatabase {
        return Room.databaseBuilder(
            context,
            MuviDatabase::class.java,
            "muvi_database"
        ).build()
    }

    @Provides
    fun provideGenreDao(
        database: MuviDatabase
    ): GenreDao {
        return database.genreDao()
    }
}