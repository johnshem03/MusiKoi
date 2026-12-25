package com.ukoi.musikoi.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query

@Entity(tableName = "lyrics_cache")
data class LyricsEntity(
    @PrimaryKey val trackId: Long,
    val fileSizeBytes: Long,
    val durationMs: Long,
    val syncedLyrics: String?,
    val plainLyrics: String?,
    val matchedTitle: String,
    val matchedArtist: String,
    val source: String,
    val isInstrumental: Boolean = false,
    val updatedAtMs: Long
)

@Dao
interface LyricsDao {

    @Query(
        "SELECT * FROM lyrics_cache " +
            "WHERE trackId = :trackId AND fileSizeBytes = :fileSizeBytes AND durationMs = :durationMs " +
            "LIMIT 1"
    )
    suspend fun getCachedLyrics(
        trackId: Long,
        fileSizeBytes: Long,
        durationMs: Long
    ): LyricsEntity?

    @Query("SELECT * FROM lyrics_cache WHERE trackId = :trackId LIMIT 1")
    suspend fun getByTrackId(trackId: Long): LyricsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: LyricsEntity)

    @Query("DELETE FROM lyrics_cache WHERE trackId = :trackId")
    suspend fun deleteForTrack(trackId: Long)
}
