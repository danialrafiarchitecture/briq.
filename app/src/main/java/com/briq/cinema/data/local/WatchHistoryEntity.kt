package com.briq.cinema.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "watch_history")
data class WatchHistoryEntity(
    @PrimaryKey
    val mediaKey: String,
    val mediaType: String,
    val externalId: Int,
    val title: String,
    val posterUrl: String,
    val backdropUrl: String,
    val season: Int? = null,
    val episode: Int? = null,
    val currentTimeSec: Long = 0L,
    val durationSec: Long = 0L,
    val updatedAt: Long = System.currentTimeMillis(),
)
