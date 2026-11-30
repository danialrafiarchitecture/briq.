package com.briq.cinema.data.local

import com.briq.cinema.di.ApplicationScope
import com.briq.cinema.domain.model.MediaItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LibraryRepository @Inject constructor(
    private val watchHistoryDao: WatchHistoryDao,
    private val watchlistDao: WatchlistDao,
    @ApplicationScope private val appScope: CoroutineScope,
) {
    private val writeMutex = Mutex()

    val continueWatching: Flow<List<WatchHistoryEntity>> = watchHistoryDao.observeAll()

    val watchlist: Flow<List<WatchlistEntity>> = watchlistDao.observeAll()

    fun observeWatchHistory(mediaKey: String): Flow<WatchHistoryEntity?> =
        watchHistoryDao.observeByKey(mediaKey)

    fun isInWatchlist(mediaKey: String): Flow<Boolean> =
        watchlistDao.observeByKey(mediaKey).map { it != null }

    suspend fun saveProgress(entity: WatchHistoryEntity) {
        writeMutex.withLock {
            watchHistoryDao.upsert(entity)
        }
    }

    fun saveProgressAppScoped(entity: WatchHistoryEntity) {
        appScope.launch {
            writeMutex.withLock {
                try {
                    watchHistoryDao.upsert(entity)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Throwable) {
                }
            }
        }
    }

    suspend fun removeFromHistory(mediaKey: String) {
        watchHistoryDao.deleteByKey(mediaKey)
    }

    suspend fun clearWatchHistory() {
        watchHistoryDao.clearAll()
    }

    suspend fun toggleWatchlist(item: MediaItem) {
        if (watchlistDao.exists(item.mediaKey)) {
            watchlistDao.deleteByKey(item.mediaKey)
        } else {
            watchlistDao.upsert(
                WatchlistEntity(
                    mediaKey = item.mediaKey,
                    mediaType = item.mediaType.name,
                    externalId = item.externalId,
                    title = item.title,
                    posterUrl = item.posterUrl,
                    rating = item.rating,
                    releaseYear = item.releaseYear,
                    addedAt = System.currentTimeMillis(),
                )
            )
        }
    }
}
