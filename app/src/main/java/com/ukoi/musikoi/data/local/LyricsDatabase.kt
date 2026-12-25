package com.ukoi.musikoi.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [LyricsEntity::class],
    version = 1,
    exportSchema = false
)
abstract class LyricsDatabase : RoomDatabase() {
    abstract fun lyricsDao(): LyricsDao
}
