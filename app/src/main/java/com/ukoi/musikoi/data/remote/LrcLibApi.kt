package com.ukoi.musikoi.data.remote

import com.ukoi.musikoi.core.security.InputSanitizer
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.http.isSuccess
import kotlinx.serialization.Serializable
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class LrcLibTrackResponse(
    val id: Long = 0L,
    val trackName: String? = null,
    val artistName: String? = null,
    val albumName: String? = null,
    val duration: Double? = null,
    val instrumental: Boolean = false,
    val plainLyrics: String? = null,
    val syncedLyrics: String? = null
)

@Singleton
class LrcLibApi @Inject constructor(
    private val httpClient: HttpClient
) {

    suspend fun getExact(
        trackName: String,
        artistName: String,
        albumName: String? = null,
        durationSec: Int? = null
    ): LrcLibTrackResponse? {
        val cleanTrack = InputSanitizer.sanitizeQuery(trackName)
        val cleanArtist = InputSanitizer.sanitizeQuery(artistName)
        if (cleanTrack.isEmpty() || cleanArtist.isEmpty()) return null

        val cleanAlbum = InputSanitizer.sanitizeQuery(albumName)
        return try {
            val response = httpClient.get("$BASE_URL/get") {
                parameter("track_name", cleanTrack)
                parameter("artist_name", cleanArtist)
                if (cleanAlbum.isNotEmpty()) {
                    parameter("album_name", cleanAlbum)
                }
                if (durationSec != null && durationSec > 0) {
                    parameter("duration", durationSec)
                }
            }
            if (response.status.isSuccess()) {
                response.body<LrcLibTrackResponse>()
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun search(
        query: String? = null,
        trackName: String? = null,
        artistName: String? = null,
        albumName: String? = null
    ): List<LrcLibTrackResponse> {
        val cleanQuery = InputSanitizer.sanitizeQuery(query)
        val cleanTrack = InputSanitizer.sanitizeQuery(trackName)
        val cleanArtist = InputSanitizer.sanitizeQuery(artistName)
        val cleanAlbum = InputSanitizer.sanitizeQuery(albumName)

        if (cleanQuery.isEmpty() && cleanTrack.isEmpty()) return emptyList()

        return try {
            val response = httpClient.get("$BASE_URL/search") {
                if (cleanQuery.isNotEmpty()) {
                    parameter("q", cleanQuery)
                }
                if (cleanTrack.isNotEmpty()) {
                    parameter("track_name", cleanTrack)
                }
                if (cleanArtist.isNotEmpty()) {
                    parameter("artist_name", cleanArtist)
                }
                if (cleanAlbum.isNotEmpty()) {
                    parameter("album_name", cleanAlbum)
                }
            }
            if (response.status.isSuccess()) {
                response.body<List<LrcLibTrackResponse>>()
            } else {
                emptyList()
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private companion object {
        const val BASE_URL = "https://lrclib.net/api"
    }
}
