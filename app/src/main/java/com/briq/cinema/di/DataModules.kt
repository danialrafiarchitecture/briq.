package com.briq.cinema.di

import android.content.Context
import androidx.room.Room
import com.briq.cinema.BuildConfig
import com.briq.cinema.data.local.BriqDatabase
import com.briq.cinema.data.local.WatchHistoryDao
import com.briq.cinema.data.local.WatchlistDao
import com.briq.cinema.data.remote.anilist.AniListApiService
import com.briq.cinema.data.remote.tmdb.TmdbApiService
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.serialization.json.Json
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Qualifier
import javax.inject.Singleton

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class TmdbRetrofit

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class AniListRetrofit

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApplicationScope

@Module
@InstallIn(SingletonComponent::class)
object DataModules {

    @Provides
    @Singleton
    @ApplicationScope
    fun provideApplicationScope(): CoroutineScope =
        CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient {
        val tmdbApiKeyInterceptor = Interceptor { chain ->
            val original = chain.request()
            if (
                original.url.host.equals(TmdbApiService.HOST, ignoreCase = true) &&
                BuildConfig.TMDB_API_KEY.isNotBlank() &&
                original.url.queryParameter("api_key") == null
            ) {
                val updatedUrl = original.url.newBuilder()
                    .addQueryParameter("api_key", BuildConfig.TMDB_API_KEY)
                    .build()
                chain.proceed(original.newBuilder().url(updatedUrl).build())
            } else {
                chain.proceed(original)
            }
        }

        val loggingInterceptor = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) {
                HttpLoggingInterceptor.Level.BASIC
            } else {
                HttpLoggingInterceptor.Level.NONE
            }
        }

        return OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .addInterceptor(loggingInterceptor)
            .addInterceptor(tmdbApiKeyInterceptor)
            .build()
    }

    @Provides
    @Singleton
    @TmdbRetrofit
    fun provideTmdbRetrofit(
        okHttpClient: OkHttpClient,
        json: Json,
    ): Retrofit = Retrofit.Builder()
        .baseUrl(TmdbApiService.BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(json.asConverterFactory("application/json; charset=UTF8".toMediaType()))
        .build()

    @Provides
    @Singleton
    fun provideTmdbApiService(
        @TmdbRetrofit retrofit: Retrofit,
    ): TmdbApiService = retrofit.create(TmdbApiService::class.java)

    @Provides
    @Singleton
    @AniListRetrofit
    fun provideAniListRetrofit(
        okHttpClient: OkHttpClient,
        json: Json,
    ): Retrofit = Retrofit.Builder()
        .baseUrl(AniListApiService.BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(json.asConverterFactory("application/json; charset=UTF8".toMediaType()))
        .build()

    @Provides
    @Singleton
    fun provideAniListApiService(
        @AniListRetrofit retrofit: Retrofit,
    ): AniListApiService = retrofit.create(AniListApiService::class.java)

    @Provides
    @Singleton
    fun provideBriqDatabase(
        @ApplicationContext context: Context,
    ): BriqDatabase = Room.databaseBuilder(
        context,
        BriqDatabase::class.java,
        BriqDatabase.DATABASE_NAME,
    )
        .fallbackToDestructiveMigration(true)
        .build()

    @Provides
    fun provideWatchHistoryDao(database: BriqDatabase): WatchHistoryDao =
        database.watchHistoryDao()

    @Provides
    fun provideWatchlistDao(database: BriqDatabase): WatchlistDao =
        database.watchlistDao()
}
