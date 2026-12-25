package com.ukoi.musikoi.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ukoi.musikoi.audio.PlaybackController
import com.ukoi.musikoi.audio.PlayerSnapshot
import com.ukoi.musikoi.audio.dsp.BassEnergyBus
import com.ukoi.musikoi.audio.dsp.BassFrame
import com.ukoi.musikoi.data.local.MusicFolderScanner
import com.ukoi.musikoi.data.local.PreferencesStore
import com.ukoi.musikoi.domain.model.LyricLine
import com.ukoi.musikoi.domain.model.PlaybackState
import com.ukoi.musikoi.domain.model.RepeatMode
import com.ukoi.musikoi.domain.model.Track
import com.ukoi.musikoi.domain.usecase.LyricsSource
import com.ukoi.musikoi.domain.usecase.MatchLyricsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.math.abs

/**
 * Main ViewModel bridging scoped Music/ scanning, DataStore preferences (including
 * resume-where-you-left-off track/folder/position), Media3 PlaybackController, and LRCLIB lyrics.
 */
@HiltViewModel
class MainViewModel @Inject constructor(
    private val musicFolderScanner: MusicFolderScanner,
    private val playbackController: PlaybackController,
    private val preferencesStore: PreferencesStore,
    private val matchLyricsUseCase: MatchLyricsUseCase,
    private val bassEnergyBus: BassEnergyBus
) : ViewModel() {

    private val _uiState = MutableStateFlow(PlaybackState())
    val uiState: StateFlow<PlaybackState> = _uiState.asStateFlow()

    fun sampleBassFrame(): BassFrame = bassEnergyBus.sampleCurrent()

    private val _hasAudioPermission = MutableStateFlow(false)
    val hasAudioPermission: StateFlow<Boolean> = _hasAudioPermission.asStateFlow()

    private val _isScanningLibrary = MutableStateFlow(false)
    val isScanningLibrary: StateFlow<Boolean> = _isScanningLibrary.asStateFlow()

    private val _isLoadingLyrics = MutableStateFlow(false)
    val isLoadingLyrics: StateFlow<Boolean> = _isLoadingLyrics.asStateFlow()

    private val _lyricsSourceLabel = MutableStateFlow<String?>(null)
    val lyricsSourceLabel: StateFlow<String?> = _lyricsSourceLabel.asStateFlow()

    private val _isManualLyricsDialogOpen = MutableStateFlow(false)
    val isManualLyricsDialogOpen: StateFlow<Boolean> = _isManualLyricsDialogOpen.asStateFlow()

    private val _isAudioSettingsSheetOpen = MutableStateFlow(false)
    val isAudioSettingsSheetOpen: StateFlow<Boolean> = _isAudioSettingsSheetOpen.asStateFlow()

    val filteredTracks: StateFlow<List<Track>> = _uiState
        .map { state -> filterTracks(state.tracks, state.selectedFolder, state.searchQuery) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = emptyList()
        )

    private var hasScannedOnce = false
    private var lastLoadedTrackId: Long? = null
    private var lastLyricsTrackId: Long? = null
    private var lyricsFetchJob: Job? = null
    private var activePlaybackFolder: String = "All"
    private var lastPersistedPosMs: Long = -1L

    init {
        playbackController.connect()
        observePreferences()
        observePlaybackSnapshot()
    }

    fun syncAudioPermission(granted: Boolean) {
        val wasGranted = _hasAudioPermission.value
        _hasAudioPermission.value = granted
        if (granted && (!wasGranted || !hasScannedOnce)) {
            scanLibrary()
        }
    }

    fun scanLibrary() {
        if (!_hasAudioPermission.value || _isScanningLibrary.value) return
        viewModelScope.launch {
            _isScanningLibrary.value = true
            try {
                val scannedTracks = musicFolderScanner.scanMusicFolder()
                hasScannedOnce = true
                val folders = musicFolderScanner.extractFolders(scannedTracks)
                val savedPrefs = preferencesStore.preferencesFlow.first()

                val validSelectedFolder = if (savedPrefs.selectedFolder in folders) {
                    savedPrefs.selectedFolder
                } else {
                    "All"
                }

                val activeSnap = playbackController.snapshot.value
                val liveServiceTrackId = activeSnap.currentMediaId?.toLongOrNull()
                val liveServiceTrack = liveServiceTrackId?.let { id ->
                    scannedTracks.firstOrNull { it.id == id }
                }

                var tracksToPrepare: List<Track> = emptyList()
                var startIndexToPrepare = 0
                var startPositionToPrepare = 0L

                _uiState.update { state ->
                    if (liveServiceTrack != null) {
                        val tracksById = scannedTracks.associateBy { it.id }
                        val resolvedQueue = activeSnap.queueMediaIds
                            .mapNotNull { it.toLongOrNull()?.let { id -> tracksById[id] } }
                            .ifEmpty { scannedTracks }
                        state.copy(
                            tracks = scannedTracks,
                            folders = folders,
                            selectedFolder = validSelectedFolder,
                            currentTrack = liveServiceTrack,
                            positionMs = activeSnap.positionMs,
                            durationMs = activeSnap.durationMs.takeIf { it > 0L }
                                ?: liveServiceTrack.durationMs,
                            upNextQueue = resolvedQueue
                        )
                    } else {
                        val savedTrack = scannedTracks.firstOrNull { it.id == savedPrefs.lastTrackId }
                        val preferredFolder = if (savedPrefs.lastTrackFolder in folders) {
                            savedPrefs.lastTrackFolder
                        } else {
                            validSelectedFolder
                        }
                        val folderQueue = filterTracks(scannedTracks, preferredFolder, "")

                        val activeQueue: List<Track>
                        val matchedCurrent: Track?
                        val restoredPos: Long

                        if (savedTrack != null) {
                            val inFolderQueue = folderQueue.any { it.id == savedTrack.id }
                            activeQueue = if (inFolderQueue) folderQueue else scannedTracks
                            activePlaybackFolder = if (inFolderQueue) preferredFolder else "All"
                            matchedCurrent = savedTrack
                            restoredPos = savedPrefs.lastPositionMs.coerceIn(0L, savedTrack.durationMs)
                        } else {
                            activeQueue = folderQueue.ifEmpty { scannedTracks }
                            activePlaybackFolder = if (folderQueue.isNotEmpty()) preferredFolder else "All"
                            matchedCurrent = activeQueue.firstOrNull()
                            restoredPos = 0L
                        }

                        if (matchedCurrent != null) {
                            tracksToPrepare = activeQueue
                            startIndexToPrepare = activeQueue
                                .indexOfFirst { it.id == matchedCurrent.id }
                                .coerceAtLeast(0)
                            startPositionToPrepare = restoredPos
                        }

                        val reorderedUpNext = if (activeQueue.isNotEmpty()) {
                            activeQueue.drop(startIndexToPrepare) + activeQueue.take(startIndexToPrepare)
                        } else {
                            emptyList()
                        }

                        state.copy(
                            tracks = scannedTracks,
                            folders = folders,
                            selectedFolder = validSelectedFolder,
                            currentTrack = matchedCurrent,
                            positionMs = restoredPos,
                            durationMs = matchedCurrent?.durationMs ?: 0L,
                            upNextQueue = reorderedUpNext
                        )
                    }
                }

                if (tracksToPrepare.isNotEmpty()) {
                    _uiState.value.currentTrack?.let { current ->
                        lastLoadedTrackId = current.id
                        lastPersistedPosMs = startPositionToPrepare
                        triggerLyricsFetchIfNeeded(current)
                    }
                    playbackController.setQueue(
                        tracks = tracksToPrepare,
                        startIndex = startIndexToPrepare,
                        playWhenReady = false,
                        startPositionMs = startPositionToPrepare
                    )
                } else {
                    _uiState.value.currentTrack?.let { current ->
                        lastLoadedTrackId = current.id
                        triggerLyricsFetchIfNeeded(current)
                    }
                }
            } finally {
                _isScanningLibrary.value = false
            }
        }
    }

    fun togglePlayPause() {
        val state = _uiState.value
        val snapshot = playbackController.snapshot.value
        if (snapshot.queueMediaIds.isEmpty() && state.tracks.isNotEmpty()) {
            val activeList = filterTracks(state.tracks, activePlaybackFolder, "")
                .ifEmpty { state.tracks }
            val startIdx = activeList.indexOfFirst { it.id == state.currentTrack?.id }
                .coerceAtLeast(0)
            playbackController.setQueue(
                tracks = activeList,
                startIndex = startIdx,
                playWhenReady = true,
                startPositionMs = state.positionMs
            )
            return
        }
        playbackController.togglePlayPause()
    }

    fun seekTo(positionMs: Long) {
        val duration = _uiState.value.durationMs.coerceAtLeast(0L)
        val clamped = if (duration > 0L) positionMs.coerceIn(0L, duration) else positionMs.coerceAtLeast(0L)
        playbackController.seekTo(clamped)
        lastPersistedPosMs = clamped
        viewModelScope.launch {
            preferencesStore.saveLastPosition(clamped)
        }
        _uiState.update { state ->
            state.copy(
                positionMs = clamped,
                activeLyricIndex = resolveActiveLyricIndex(state.lyrics, clamped)
            )
        }
    }

    fun skipNext() {
        playbackController.skipNext()
    }

    fun skipPrevious() {
        playbackController.skipPrevious()
    }

    fun toggleShuffle() {
        val next = !_uiState.value.isShuffleEnabled
        playbackController.setShuffleEnabled(next)
        viewModelScope.launch {
            preferencesStore.setShuffleEnabled(next)
        }
        _uiState.update {
            it.copy(
                isShuffleEnabled = next,
                statusMessage = if (next) "Shuffle On" else "Shuffle Off"
            )
        }
    }

    fun cycleRepeatMode() {
        val next = _uiState.value.repeatMode.next()
        playbackController.setRepeatMode(next)
        viewModelScope.launch {
            preferencesStore.setRepeatMode(next)
        }
        _uiState.update {
            it.copy(
                repeatMode = next,
                statusMessage = when (next) {
                    RepeatMode.OFF -> "Repeat Off"
                    RepeatMode.ALL -> "Repeat All"
                    RepeatMode.ONE -> "Repeat One"
                }
            )
        }
    }

    fun toggleCrossfade() {
        val next = !_uiState.value.isCrossfadeEnabled
        viewModelScope.launch {
            preferencesStore.setCrossfadeEnabled(next)
        }
        _uiState.update { state ->
            state.copy(
                isCrossfadeEnabled = next,
                statusMessage = if (next) {
                    "Crossfade ${state.crossfadeDurationSec}s On"
                } else {
                    "Crossfade Off"
                }
            )
        }
    }

    fun onCrossfadeLongPress() {
        _isAudioSettingsSheetOpen.value = true
    }

    fun dismissAudioSettingsSheet() {
        _isAudioSettingsSheetOpen.value = false
    }

    fun setCrossfadeDurationSec(seconds: Int) {
        val clamped = seconds.coerceIn(1, 12)
        viewModelScope.launch {
            preferencesStore.setCrossfadeDurationSec(clamped)
        }
        _uiState.update { it.copy(crossfadeDurationSec = clamped) }
    }

    fun toggleAutomix() {
        val next = !_uiState.value.isAutomixEnabled
        viewModelScope.launch {
            preferencesStore.setAutomixEnabled(next)
        }
        _uiState.update {
            it.copy(
                isAutomixEnabled = next,
                statusMessage = if (next) "Automix Silence Trim On" else "Automix Off"
            )
        }
    }

    fun selectTrack(track: Track) {
        val currentFiltered = filteredTracks.value
        val inFiltered = currentFiltered.any { it.id == track.id }
        val activeQueue = if (inFiltered) currentFiltered else _uiState.value.tracks
        activePlaybackFolder = if (inFiltered) _uiState.value.selectedFolder else "All"

        lastPersistedPosMs = 0L
        viewModelScope.launch {
            preferencesStore.saveLastPlayed(track.id, activePlaybackFolder, 0L)
        }

        val startIndex = activeQueue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        playbackController.setQueue(
            tracks = activeQueue,
            startIndex = startIndex,
            playWhenReady = true,
            startPositionMs = 0L
        )
        setSidebarOpen(false)
    }

    fun selectFolder(folder: String) {
        _uiState.update { it.copy(selectedFolder = folder) }
        viewModelScope.launch {
            preferencesStore.setSelectedFolder(folder)
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun setSidebarOpen(isOpen: Boolean) {
        _uiState.update { it.copy(isSidebarOpen = isOpen) }
    }

    fun onLyricsLongPress() {
        if (_uiState.value.currentTrack != null) {
            _isManualLyricsDialogOpen.value = true
        }
    }

    fun dismissManualLyricsDialog() {
        _isManualLyricsDialogOpen.value = false
    }

    fun submitManualLyricsSearch(title: String, artist: String, album: String) {
        val track = _uiState.value.currentTrack ?: return
        lyricsFetchJob?.cancel()
        lyricsFetchJob = viewModelScope.launch {
            _isLoadingLyrics.value = true
            try {
                val result = matchLyricsUseCase.searchManualOverride(
                    track = track,
                    title = title,
                    artist = artist,
                    album = album
                )
                if (_uiState.value.currentTrack?.id == track.id) {
                    _lyricsSourceLabel.value = result.source.label
                    _uiState.update { state ->
                        state.copy(
                            lyrics = result.lines,
                            activeLyricIndex = resolveActiveLyricIndex(result.lines, state.positionMs),
                            statusMessage = when {
                                result.isInstrumental && result.lines.isEmpty() -> "Instrumental track"
                                result.lines.isNotEmpty() -> "Matched via ${result.source.label}"
                                else -> "No lyrics found for manual query"
                            }
                        )
                    }
                    if (result.lines.isNotEmpty() || result.isInstrumental) {
                        _isManualLyricsDialogOpen.value = false
                    }
                }
            } finally {
                _isLoadingLyrics.value = false
            }
        }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    private fun observePreferences() {
        viewModelScope.launch {
            preferencesStore.preferencesFlow
                .distinctUntilChanged()
                .collect { prefs ->
                    playbackController.setShuffleEnabled(prefs.isShuffleEnabled)
                    playbackController.setRepeatMode(prefs.repeatMode)
                    _uiState.update { state ->
                        val resolvedFolder = if (prefs.selectedFolder in state.folders) {
                            prefs.selectedFolder
                        } else {
                            state.selectedFolder
                        }
                        state.copy(
                            isShuffleEnabled = prefs.isShuffleEnabled,
                            repeatMode = prefs.repeatMode,
                            selectedFolder = resolvedFolder,
                            isCrossfadeEnabled = prefs.isCrossfadeEnabled,
                            crossfadeDurationSec = prefs.crossfadeDurationSec,
                            isAutomixEnabled = prefs.isAutomixEnabled
                        )
                    }
                }
        }
    }

    private fun observePlaybackSnapshot() {
        viewModelScope.launch {
            playbackController.snapshot.collect { snap ->
                applyPlayerSnapshot(snap)
            }
        }
    }

    private fun applyPlayerSnapshot(snap: PlayerSnapshot) {
        var trackToFetchLyrics: Track? = null
        var changedTrackId: Long? = null

        _uiState.update { state ->
            val tracksById = state.tracks.associateBy { it.id }
            val currentId = snap.currentMediaId?.toLongOrNull()
            val resolvedTrack = if (currentId != null) {
                tracksById[currentId] ?: state.currentTrack
            } else {
                state.currentTrack
            }

            val resolvedDuration = when {
                snap.durationMs > 0L -> snap.durationMs
                resolvedTrack != null -> resolvedTrack.durationMs
                else -> 0L
            }

            val trackChanged = resolvedTrack?.id != null && resolvedTrack.id != lastLoadedTrackId
            val lyricsOutOfSync = resolvedTrack?.id != null && resolvedTrack.id != lastLyricsTrackId
            if (trackChanged) {
                lastLoadedTrackId = resolvedTrack?.id
                trackToFetchLyrics = resolvedTrack
                changedTrackId = resolvedTrack?.id
            } else if (lyricsOutOfSync) {
                trackToFetchLyrics = resolvedTrack
            }

            val nextLyrics = if (trackChanged || lyricsOutOfSync) emptyList() else state.lyrics
            val resolvedQueue = if (snap.queueMediaIds.isNotEmpty()) {
                snap.queueMediaIds.mapNotNull { idStr ->
                    idStr.toLongOrNull()?.let { tracksById[it] }
                }
            } else {
                state.upNextQueue
            }

            state.copy(
                currentTrack = resolvedTrack,
                isPlaying = snap.isPlaying,
                positionMs = snap.positionMs,
                durationMs = resolvedDuration,
                isShuffleEnabled = snap.isShuffleEnabled,
                repeatMode = snap.repeatMode,
                lyrics = nextLyrics,
                activeLyricIndex = resolveActiveLyricIndex(nextLyrics, snap.positionMs),
                upNextQueue = resolvedQueue
            )
        }

        if (changedTrackId != null) {
            lastPersistedPosMs = snap.positionMs
            viewModelScope.launch {
                preferencesStore.saveLastPlayed(
                    trackId = changedTrackId!!,
                    folder = activePlaybackFolder,
                    positionMs = snap.positionMs
                )
            }
        } else if (snap.isConnected && snap.currentMediaId != null) {
            val delta = abs(snap.positionMs - lastPersistedPosMs)
            if ((snap.isPlaying && delta >= 5_000L) || (!snap.isPlaying && delta >= 1_000L)) {
                lastPersistedPosMs = snap.positionMs
                viewModelScope.launch {
                    preferencesStore.saveLastPosition(snap.positionMs)
                }
            }
        }

        trackToFetchLyrics?.let { triggerLyricsFetchIfNeeded(it) }
    }

    private fun triggerLyricsFetchIfNeeded(track: Track) {
        if (lastLyricsTrackId == track.id && _uiState.value.lyrics.isNotEmpty()) return
        lastLyricsTrackId = track.id
        lyricsFetchJob?.cancel()
        lyricsFetchJob = viewModelScope.launch {
            _isLoadingLyrics.value = true
            _lyricsSourceLabel.value = null
            try {
                val result = matchLyricsUseCase.matchLyrics(track)
                if (_uiState.value.currentTrack?.id == track.id) {
                    _lyricsSourceLabel.value = result.source
                        .takeIf { it != LyricsSource.NONE }
                        ?.label
                    _uiState.update { state ->
                        state.copy(
                            lyrics = result.lines,
                            activeLyricIndex = resolveActiveLyricIndex(result.lines, state.positionMs)
                        )
                    }
                }
            } finally {
                _isLoadingLyrics.value = false
            }
        }
    }

    private fun filterTracks(
        tracks: List<Track>,
        selectedFolder: String,
        searchQuery: String
    ): List<Track> {
        val query = searchQuery.trim()
        return tracks.filter { track ->
            val matchesFolder = selectedFolder == "All" ||
                track.folderName.equals(selectedFolder, ignoreCase = true)
            val matchesQuery = query.isEmpty() ||
                track.title.contains(query, ignoreCase = true) ||
                track.artist.contains(query, ignoreCase = true) ||
                track.folderName.contains(query, ignoreCase = true)
            matchesFolder && matchesQuery
        }
    }

    private fun resolveActiveLyricIndex(lyrics: List<LyricLine>, positionMs: Long): Int {
        var active = -1
        for (i in lyrics.indices) {
            val ts = lyrics[i].timestampMs ?: continue
            if (ts <= positionMs) {
                active = i
            } else {
                break
            }
        }
        return active
    }
}
