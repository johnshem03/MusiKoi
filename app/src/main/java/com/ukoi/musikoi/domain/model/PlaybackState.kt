package com.ukoi.musikoi.domain.model

data class PlaybackState(
    val currentTrack: Track? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isShuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val isCrossfadeEnabled: Boolean = false,
    val crossfadeDurationSec: Int = 4,
    val isAutomixEnabled: Boolean = false,
    val lyrics: List<LyricLine> = emptyList(),
    val activeLyricIndex: Int = -1,
    val tracks: List<Track> = emptyList(),
    val upNextQueue: List<Track> = emptyList(),
    val folders: List<String> = listOf("All"),
    val selectedFolder: String = "All",
    val searchQuery: String = "",
    val isSidebarOpen: Boolean = false,
    val statusMessage: String? = null
)
