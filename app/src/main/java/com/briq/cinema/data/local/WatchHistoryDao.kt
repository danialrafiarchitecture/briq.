package com.briq.cinema.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface WatchHistoryDao {
    @Query("SELECT * FROM watch_history ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<WatchHistoryEntity>>

    @Query("SELECT * FROM watch_history WHERE mediaKey = :mediaKey LIMIT 1")
    fun observeByKey(mediaKey: String): Flow<WatchHistoryEntity?>

    @Upsert
    suspend fun upsert(entity: WatchHistoryEntity)

    @Query("DELETE FROM watch_history WHERE mediaKey = :mediaKey")
    suspend fun deleteByKey(mediaKey: String)

    @Query("DELETE FROM watch_history")
    suspend fun clearAll()
}
