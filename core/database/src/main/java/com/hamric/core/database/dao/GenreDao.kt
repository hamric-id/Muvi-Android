package com.hamric.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.hamric.core.database.entity.GenreEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface GenreDao {

    @Query("SELECT * FROM genre_previews")
    fun observeAll(): Flow<List<GenreEntity>>

    @Upsert
    suspend fun upsertAll(items: List<GenreEntity>)
}