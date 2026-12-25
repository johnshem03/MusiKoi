package com.ukoi.musikoi.data.local

import android.content.ContentUris
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.MediaStore
import com.ukoi.musikoi.domain.model.Track
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Strictly scoped read-only MediaStore scanner for the device's Music/ directory
 * and all nested subfolders inside Music/.
 */
@Singleton
class MusicFolderScanner @Inject constructor(
    @ApplicationContext private val context: Context
) {

    suspend fun scanMusicFolder(): List<Track> = withContext(Dispatchers.IO) {
        val tracks = mutableListOf<Track>()
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.RELATIVE_PATH,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.SIZE
        )

        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND " +
            "${MediaStore.Audio.Media.RELATIVE_PATH} LIKE ?"
        val selectionArgs = arrayOf("Music/%")
        val sortOrder = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"

        try {
            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                sortOrder
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val pathCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.RELATIVE_PATH)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)

                while (cursor.moveToNext()) {
                    val relativePath = cursor.getString(pathCol).orEmpty()
                    if (!isStrictMusicRelativePath(relativePath)) continue

                    val fileName = cursor.getString(nameCol).orEmpty()
                    val extension = fileName.substringAfterLast('.', "").lowercase()
                    if (extension !in SUPPORTED_EXTENSIONS) continue

                    val id = cursor.getLong(idCol)
                    val contentUri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        id
                    )

                    var title = normalizeTag(cursor.getString(titleCol))
                    var artist = normalizeTag(cursor.getString(artistCol))
                    var album = normalizeTag(cursor.getString(albumCol))
                    var durationMs = cursor.getLong(durationCol).coerceAtLeast(0L)
                    val fileSizeBytes = cursor.getLong(sizeCol).coerceAtLeast(0L)

                    if (title.isEmpty() || artist.isEmpty() || durationMs <= 0L) {
                        val fallback = readRetrieverFallback(contentUri)
                        if (title.isEmpty()) title = fallback.title
                        if (artist.isEmpty()) artist = fallback.artist
                        if (album.isEmpty()) album = fallback.album
                        if (durationMs <= 0L) durationMs = fallback.durationMs
                    }

                    val finalTitle = title.ifEmpty {
                        fileName.substringBeforeLast('.').ifBlank { "Untitled Track" }
                    }
                    val finalArtist = artist.ifEmpty { "Unknown Artist" }
                    val folderName = extractFolderSegment(relativePath)

                    tracks += Track(
                        id = id,
                        contentUri = contentUri.toString(),
                        title = finalTitle,
                        artist = finalArtist,
                        album = album,
                        durationMs = durationMs,
                        relativePath = relativePath,
                        folderName = folderName,
                        fileName = fileName,
                        fileSizeBytes = fileSizeBytes
                    )
                }
            }
        } catch (_: SecurityException) {
            return@withContext emptyList()
        }

        tracks
    }

    fun extractFolders(tracks: List<Track>): List<String> {
        val subfolders = tracks
            .map { it.folderName }
            .filter { it.isNotBlank() }
            .distinct()
            .sortedWith(String.CASE_INSENSITIVE_ORDER)
        return listOf("All") + subfolders
    }

    private fun isStrictMusicRelativePath(relativePath: String): Boolean {
        if (relativePath.isBlank() || relativePath.contains("..")) return false
        return relativePath.startsWith("Music/", ignoreCase = true)
    }

    private fun extractFolderSegment(relativePath: String): String {
        val withoutPrefix = if (relativePath.startsWith("Music/", ignoreCase = true)) {
            relativePath.substring(6)
        } else {
            relativePath
        }
        return withoutPrefix.trim('/').ifEmpty { "Music" }
    }

    private fun normalizeTag(raw: String?): String {
        val trimmed = raw?.trim().orEmpty()
        return if (trimmed.equals("<unknown>", ignoreCase = true)) "" else trimmed
    }

    private fun readRetrieverFallback(uri: Uri): FallbackMetadata {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val title = normalizeTag(
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
            )
            val artist = normalizeTag(
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
            )
            val album = normalizeTag(
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
            )
            val durationMs = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?.coerceAtLeast(0L)
                ?: 0L
            FallbackMetadata(
                title = title,
                artist = artist,
                album = album,
                durationMs = durationMs
            )
        } catch (_: Exception) {
            FallbackMetadata()
        } finally {
            runCatching { retriever.release() }
        }
    }

    private data class FallbackMetadata(
        val title: String = "",
        val artist: String = "",
        val album: String = "",
        val durationMs: Long = 0L
    )

    companion object {
        val SUPPORTED_EXTENSIONS = setOf("mp3", "flac", "m4a", "wav", "ogg", "opus")
    }
}
