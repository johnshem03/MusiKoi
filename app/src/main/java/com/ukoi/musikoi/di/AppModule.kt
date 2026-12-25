package com.ukoi.musikoi.di

import android.content.Context
import androidx.room.Room
import com.ukoi.musikoi.data.local.LyricsDao
import com.ukoi.musikoi.data.local.LyricsDatabase
import com.ukoi.musikoi.data.remote.FallbackLyricsScraper
import com.ukoi.musikoi.data.remote.NoOpFallbackLyricsScraper
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.header
import io.ktor.http.HttpHeaders
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideLyricsDatabase(
        @ApplicationContext context: Context
    ): LyricsDatabase {
        return Room.databaseBuilder(
            context,
            LyricsDatabase::class.java,
            "musikoi_lyrics.db"
        )
            .fallbackToDestructiveMigration()
            .build()
    }

    @Provides
    @Singleton
    fun provideLyricsDao(database: LyricsDatabase): LyricsDao = database.lyricsDao()

    @Provides
    @Singleton
    fun provideHttpClient(): HttpClient {
        return HttpClient(OkHttp) {
            engine {
                config {
                    connectTimeout(8, TimeUnit.SECONDS)
                    readTimeout(12, TimeUnit.SECONDS)
                    writeTimeout(12, TimeUnit.SECONDS)
                }
            }
            install(HttpTimeout) {
                connectTimeoutMillis = 8_000L
                requestTimeoutMillis = 12_000L
                socketTimeoutMillis = 12_000L
            }
            install(ContentNegotiation) {
                json(
                    Json {
                        ignoreUnknownKeys = true
                        isLenient = true
                        coerceInputValues = true
                    }
                )
            }
            defaultRequest {
                header(HttpHeaders.UserAgent, "MusiKoi/1.0.0 (Android)")
            }
        }
    }

    @Provides
    @Singleton
    fun provideFallbackLyricsScraper(
        impl: NoOpFallbackLyricsScraper
    ): FallbackLyricsScraper = impl
}
