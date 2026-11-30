package com.briq.cinema.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "watchlist")
data class WatchlistEntity(
    @PrimaryKey
    val mediaKey: String,
    val mediaType: String,
    val externalId: Int,
    val title: String,
    val posterUrl: String,
    val rating: Double = 0.0,
    val releaseYear: String = "",
    val addedAt: Long = System.currentTimeMillis(),
)
