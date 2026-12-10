package com.hamric.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.hamric.core.database.dao.GenreDao
import com.hamric.core.database.entity.GenreEntity

@Database(
    entities = [
        GenreEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class MuviDatabase : RoomDatabase() {
    abstract fun genreDao(): GenreDao
}