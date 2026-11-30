package com.briq.cinema.data.local

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class BriqDatabaseDaoTest {

    private lateinit var database: BriqDatabase
    private lateinit var watchHistoryDao: WatchHistoryDao
    private lateinit var watchlistDao: WatchlistDao

    @Before
    fun setup() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            BriqDatabase::class.java,
        ).allowMainThreadQueries().build()
        watchHistoryDao = database.watchHistoryDao()
        watchlistDao = database.watchlistDao()
    }

    @After
    fun teardown() {
        database.close()
    }

    @Test
    fun `watchHistoryDao upsert updates progress on mediaKey conflict`() = runTest {
        val initial = WatchHistoryEntity(
            mediaKey = "tv_1396",
            mediaType = "TV",
            externalId = 1396,
            title = "Breaking Bad",
            posterUrl = "https://image.tmdb.org/t/p/w500/poster.jpg",
            backdropUrl = "https://image.tmdb.org/t/p/w780/backdrop.jpg",
            season = 1,
            episode = 1,
            currentTimeSec = 120L,
            durationSec = 2800L,
            updatedAt = 1000L,
        )
        watchHistoryDao.upsert(initial)

        val updated = initial.copy(
            season = 1,
            episode = 2,
            currentTimeSec = 940L,
            updatedAt = 2000L,
        )
        watchHistoryDao.upsert(updated)

        val all = watchHistoryDao.observeAll().first()
        assertEquals(1, all.size)
        assertEquals(updated, all.single())
    }

    @Test
    fun `watchHistoryDao observeAll orders by updatedAt descending`() = runTest {
        val oldest = WatchHistoryEntity(
            mediaKey = "movie_10",
            mediaType = "MOVIE",
            externalId = 10,
            title = "Oldest",
            posterUrl = "",
            backdropUrl = "",
            currentTimeSec = 10L,
            durationSec = 100L,
            updatedAt = 100L,
        )
        val newest = oldest.copy(mediaKey = "movie_20", externalId = 20, title = "Newest", updatedAt = 300L)
        val middle = oldest.copy(mediaKey = "anime_30", mediaType = "ANIME", externalId = 30, title = "Middle", updatedAt = 200L)

        watchHistoryDao.upsert(oldest)
        watchHistoryDao.upsert(newest)
        watchHistoryDao.upsert(middle)

        val orderedKeys = watchHistoryDao.observeAll().first().map { it.mediaKey }
        assertEquals(listOf("movie_20", "anime_30", "movie_10"), orderedKeys)
    }

    @Test
    fun `watchHistoryDao observeByKey deleteByKey and clearAll behave accurately`() = runTest {
        val first = WatchHistoryEntity(
            mediaKey = "movie_315162",
            mediaType = "MOVIE",
            externalId = 315162,
            title = "Puss in Boots",
            posterUrl = "",
            backdropUrl = "",
            currentTimeSec = 400L,
            durationSec = 6000L,
            updatedAt = 500L,
        )
        val second = first.copy(mediaKey = "anime_21", mediaType = "ANIME", externalId = 21, title = "One Piece", updatedAt = 600L)

        watchHistoryDao.upsert(first)
        watchHistoryDao.upsert(second)

        assertEquals(first, watchHistoryDao.observeByKey("movie_315162").first())
        assertNull(watchHistoryDao.observeByKey("missing_key").first())

        watchHistoryDao.deleteByKey("movie_315162")
        assertNull(watchHistoryDao.observeByKey("movie_315162").first())
        assertEquals(listOf(second), watchHistoryDao.observeAll().first())

        watchHistoryDao.clearAll()
        assertTrue(watchHistoryDao.observeAll().first().isEmpty())
    }

    @Test
    fun `watchlistDao upsert replaces duplicate mediaKey and orders by addedAt descending`() = runTest {
        val first = WatchlistEntity(
            mediaKey = "movie_550",
            mediaType = "MOVIE",
            externalId = 550,
            title = "Fight Club",
            posterUrl = "poster1",
            rating = 8.4,
            releaseYear = "1999",
            addedAt = 100L,
        )
        val second = WatchlistEntity(
            mediaKey = "tv_1399",
            mediaType = "TV",
            externalId = 1399,
            title = "Game of Thrones",
            posterUrl = "poster2",
            rating = 8.5,
            releaseYear = "2011",
            addedAt = 200L,
        )
        watchlistDao.upsert(first)
        watchlistDao.upsert(second)

        val replacedFirst = first.copy(rating = 8.8, addedAt = 300L)
        watchlistDao.upsert(replacedFirst)

        val all = watchlistDao.observeAll().first()
        assertEquals(2, all.size)
        assertEquals(listOf(replacedFirst, second), all)
    }

    @Test
    fun `watchlistDao observeByKey exists and deleteByKey manage watchlist entries`() = runTest {
        val item = WatchlistEntity(
            mediaKey = "anime_16498",
            mediaType = "ANIME",
            externalId = 16498,
            title = "Attack on Titan",
            posterUrl = "poster",
            rating = 9.0,
            releaseYear = "2013",
            addedAt = 1000L,
        )

        assertFalse(watchlistDao.exists("anime_16498"))
        assertNull(watchlistDao.observeByKey("anime_16498").first())

        watchlistDao.upsert(item)

        assertTrue(watchlistDao.exists("anime_16498"))
        assertEquals(item, watchlistDao.observeByKey("anime_16498").first())

        watchlistDao.deleteByKey("anime_16498")

        assertFalse(watchlistDao.exists("anime_16498"))
        assertNull(watchlistDao.observeByKey("anime_16498").first())
    }

    @Test
    fun `watchHistoryDao isolates multi-film resume timestamps across Movie A Movie B and TV Show C`() = runTest {
        val movieA = WatchHistoryEntity(
            mediaKey = "movie_271110",
            mediaType = "MOVIE",
            externalId = 271110,
            title = "Captain America: Civil War",
            posterUrl = "posterA",
            backdropUrl = "backdropA",
            season = null,
            episode = null,
            currentTimeSec = 600L,
            durationSec = 8820L,
            updatedAt = 1000L,
        )
        val movieB = WatchHistoryEntity(
            mediaKey = "movie_299536",
            mediaType = "MOVIE",
            externalId = 299536,
            title = "Avengers: Infinity War",
            posterUrl = "posterB",
            backdropUrl = "backdropB",
            season = null,
            episode = null,
            currentTimeSec = 1400L,
            durationSec = 8940L,
            updatedAt = 2000L,
        )
        val showC = WatchHistoryEntity(
            mediaKey = "tv_1396",
            mediaType = "TV",
            externalId = 1396,
            title = "Breaking Bad",
            posterUrl = "posterC",
            backdropUrl = "backdropC",
            season = 3,
            episode = 7,
            currentTimeSec = 1845L,
            durationSec = 2850L,
            updatedAt = 3000L,
        )

        watchHistoryDao.upsert(movieA)
        watchHistoryDao.upsert(movieB)
        watchHistoryDao.upsert(showC)

        val persistedA = watchHistoryDao.observeByKey("movie_271110").first()
        val persistedB = watchHistoryDao.observeByKey("movie_299536").first()
        val persistedC = watchHistoryDao.observeByKey("tv_1396").first()

        assertEquals(600L, persistedA?.currentTimeSec)
        assertEquals(1400L, persistedB?.currentTimeSec)
        assertEquals(1845L, persistedC?.currentTimeSec)
        assertEquals(3, persistedC?.season)
        assertEquals(7, persistedC?.episode)

        val all = watchHistoryDao.observeAll().first()
        assertEquals(listOf(showC, movieB, movieA), all)
    }
}
