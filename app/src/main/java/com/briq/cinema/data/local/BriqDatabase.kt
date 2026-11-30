package com.briq.cinema.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        WatchHistoryEntity::class,
        WatchlistEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class BriqDatabase : RoomDatabase() {
    abstract fun watchHistoryDao(): WatchHistoryDao
    abstract fun watchlistDao(): WatchlistDao

    companion object {
        const val DATABASE_NAME = "briq_database"
    }
}
