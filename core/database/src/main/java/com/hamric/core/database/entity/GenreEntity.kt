package com.hamric.core.database.entity


import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "genre_previews")
data class GenreEntity(
    @PrimaryKey val genreId: Int,
    val posterPath: String,
    val updatedAt: Long
)