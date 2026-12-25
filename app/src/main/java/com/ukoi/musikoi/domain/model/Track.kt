package com.ukoi.musikoi.domain.model

import java.util.Locale

data class Track(
    val id: Long,
    val contentUri: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val relativePath: String,
    val folderName: String,
    val fileName: String,
    val fileSizeBytes: Long = 0L
) {
    val formattedDuration: String
        get() = formatDurationMs(durationMs)
}

fun formatDurationMs(ms: Long): String {
    val safeMs = ms.coerceAtLeast(0L)
    val totalSeconds = safeMs / 1000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return String.format(Locale.US, "%02d:%02d", minutes, seconds)
}
