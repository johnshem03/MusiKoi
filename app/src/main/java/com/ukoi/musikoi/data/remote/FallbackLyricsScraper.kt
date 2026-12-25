package com.ukoi.musikoi.data.remote

import javax.inject.Inject
import javax.inject.Singleton

data class FallbackLyricsResult(
    val syncedLyrics: String? = null,
    val plainLyrics: String? = null,
    val matchedTitle: String = "",
    val matchedArtist: String = "",
    val sourceName: String = "FALLBACK"
)

/**
 * Clean extension point for secondary lyrics providers when LRCLIB returns no match.
 */
interface FallbackLyricsScraper {
    suspend fun fetchLyrics(
        title: String,
        artist: String,
        album: String,
        durationSec: Int
    ): FallbackLyricsResult?
}

@Singleton
class NoOpFallbackLyricsScraper @Inject constructor() : FallbackLyricsScraper {
    override suspend fun fetchLyrics(
        title: String,
        artist: String,
        album: String,
        durationSec: Int
    ): FallbackLyricsResult? = null
}
