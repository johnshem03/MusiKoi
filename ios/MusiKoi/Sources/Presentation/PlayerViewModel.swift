import Combine
import Foundation
import SwiftUI

@MainActor
final class PlayerViewModel: ObservableObject {
    @Published var allTracks: [Track] = []
    @Published var filteredTracks: [Track] = []
    @Published var upNextQueue: [Track] = []
    @Published var folders: [String] = ["All"]
    @Published var selectedFolder: String = "All"
    @Published var searchQuery: String = ""

    @Published var currentTrack: Track?
    @Published var isPlaying: Bool = false
    @Published var positionMs: Int64 = 0
    @Published var durationMs: Int64 = 0

    @Published var isShuffleEnabled: Bool = false
    @Published var repeatMode: RepeatMode = .off
    @Published var isCrossfadeEnabled: Bool = false
    @Published var crossfadeDurationSec: Int = 4
    @Published var isAutomixEnabled: Bool = false

    @Published var lyrics: [LyricLine] = []
    @Published var activeLyricIndex: Int = -1
    @Published var isLoadingLyrics: Bool = false
    @Published var lyricsSourceLabel: String?

    @Published var isSidebarOpen: Bool = false
    @Published var isAudioSettingsOpen: Bool = false
    @Published var isManualLyricsOpen: Bool = false
    @Published var isFolderPickerOpen: Bool = false

    private let preferencesStore: PreferencesStore
    private let musicScanner: MusicFolderScanner
    private let bassEnergyBus: BassEnergyBus
    private let audioEngine: DualDeckAudioEngine
    private let matchLyricsUseCase: MatchLyricsUseCase

    private var cancellables = Set<AnyCancellable>()
    private var lyricsTask: Task<Void, Never>?
    private var lastLoadedLyricsTrackId: String?
    private var hasRestoredSession: Bool = false
    private var activeQueue: [Track] = []
    private var currentQueueIndex: Int = -1

    init() {
        let prefsStore = PreferencesStore()
        let bus = BassEnergyBus()
        let engine = DualDeckAudioEngine(bassEnergyBus: bus, preferencesStore: prefsStore)
        let db = LyricsDatabase(inMemory: false)
        let api = LrcLibApi()
        let matcher = MatchLyricsUseCase(lyricsDatabase: db, lrcLibApi: api)
        let scanner = MusicFolderScanner(preferencesStore: prefsStore)

        self.preferencesStore = prefsStore
        self.bassEnergyBus = bus
        self.audioEngine = engine
        self.matchLyricsUseCase = matcher
        self.musicScanner = scanner

        let saved = prefsStore.load()
        self.isShuffleEnabled = saved.isShuffleEnabled
        self.repeatMode = saved.repeatMode
        self.selectedFolder = saved.selectedFolder
        self.isCrossfadeEnabled = saved.isCrossfadeEnabled
        self.crossfadeDurationSec = saved.crossfadeDurationSec
        self.isAutomixEnabled = saved.isAutomixEnabled

        syncEngineSettings()
        bindAudioEngine()

        Task {
            await scanLibraryAndRestoreSession()
        }
    }

    func sampleBassFrame() -> BassFrame {
        bassEnergyBus.sampleCurrent()
    }

    func scanLibraryAndRestoreSession(autoPlay: Bool = false) async {
        let result = await musicScanner.scanLibrary()
        allTracks = result.tracks
        folders = result.folders

        if !folders.contains(selectedFolder) {
            selectedFolder = "All"
            preferencesStore.setSelectedFolder("All")
        }
        applyFilters()

        if !hasRestoredSession {
            hasRestoredSession = true
            let saved = preferencesStore.load()
            let restored = allTracks.first(where: { $0.id == saved.lastTrackId }) ?? allTracks.first
            if let restored = restored {
                rebuildQueue(around: restored)
                currentTrack = restored
                durationMs = restored.durationMs
                let startPos = (restored.id == saved.lastTrackId) ? min(saved.lastPositionMs, max(0, restored.durationMs)) : 0
                positionMs = startPos
                audioEngine.loadAndPlay(track: restored, startPositionMs: startPos, autoPlay: autoPlay)
                requestLyrics(for: restored)
            }
        } else if let current = currentTrack,
                  let updated = allTracks.first(where: { $0.id == current.id }) {
            currentTrack = updated
            rebuildQueue(around: updated)
        } else if currentTrack == nil, let first = allTracks.first {
            rebuildQueue(around: first)
            currentTrack = first
            durationMs = first.durationMs
            audioEngine.loadAndPlay(track: first, startPositionMs: 0, autoPlay: false)
            requestLyrics(for: first)
        }
    }

    func handleFolderPicked(_ url: URL) {
        isFolderPickerOpen = false
        preferencesStore.addFolderBookmark(url: url)
        Task {
            await scanLibraryAndRestoreSession(autoPlay: false)
        }
    }

    func selectFolder(_ folder: String) {
        selectedFolder = folder
        preferencesStore.setSelectedFolder(folder)
        applyFilters()
    }

    func updateSearchQuery(_ query: String) {
        searchQuery = query
        applyFilters()
    }

    func selectTrack(_ track: Track) {
        isSidebarOpen = false
        currentTrack = track
        positionMs = 0
        durationMs = track.durationMs
        rebuildQueue(around: track)
        audioEngine.loadAndPlay(track: track, startPositionMs: 0, autoPlay: true)
        persistLastPlayed()
        requestLyrics(for: track)
    }

    func togglePlayPause() {
        guard currentTrack != nil else { return }
        audioEngine.togglePlayPause()
        persistLastPlayed()
    }

    func seek(to ms: Int64) {
        audioEngine.seek(to: ms)
        positionMs = ms
        updateActiveLyricIndex(for: ms)
        preferencesStore.saveLastPosition(ms)
    }

    func skipNext() {
        guard let next = computeNextTrack(forceAdvance: true) else { return }
        selectTrack(next)
    }

    func skipPrevious() {
        if positionMs > 3_500 {
            seek(to: 0)
            return
        }
        guard !activeQueue.isEmpty else { return }
        if currentQueueIndex > 0 {
            selectTrack(activeQueue[currentQueueIndex - 1])
        } else if repeatMode == .all, let last = activeQueue.last {
            selectTrack(last)
        } else {
            seek(to: 0)
        }
    }

    func toggleShuffle() {
        isShuffleEnabled.toggle()
        preferencesStore.setShuffleEnabled(isShuffleEnabled)
        if let current = currentTrack {
            rebuildQueue(around: current)
        }
    }

    func cycleRepeatMode() {
        repeatMode = repeatMode.next()
        preferencesStore.setRepeatMode(repeatMode)
        syncEngineSettings()
    }

    func toggleCrossfade() {
        isCrossfadeEnabled.toggle()
        preferencesStore.setCrossfadeEnabled(isCrossfadeEnabled)
        syncEngineSettings()
    }

    func setCrossfadeDurationSec(_ seconds: Int) {
        let clamped = min(12, max(1, seconds))
        crossfadeDurationSec = clamped
        preferencesStore.setCrossfadeDurationSec(clamped)
        syncEngineSettings()
    }

    func toggleAutomix() {
        isAutomixEnabled.toggle()
        preferencesStore.setAutomixEnabled(isAutomixEnabled)
        syncEngineSettings()
    }

    func searchManualLyrics(title: String, artist: String, album: String) {
        guard let track = currentTrack else { return }
        lyricsTask?.cancel()
        isLoadingLyrics = true

        let targetTrackId = track.id
        lyricsTask = Task {
            let result = await matchLyricsUseCase.searchManualOverride(
                track: track,
                title: title,
                artist: artist,
                album: album
            )
            guard !Task.isCancelled, self.currentTrack?.id == targetTrackId else { return }
            self.applyLyricsResult(result, for: track.id)
            self.isManualLyricsOpen = false
        }
    }

    func persistSessionNow() {
        persistLastPlayed()
    }

    // MARK: - Private Wiring

    private func bindAudioEngine() {
        audioEngine.$isPlaying
            .receive(on: DispatchQueue.main)
            .sink { [weak self] playing in
                self?.isPlaying = playing
            }
            .store(in: &cancellables)

        audioEngine.$positionMs
            .receive(on: DispatchQueue.main)
            .sink { [weak self] pos in
                guard let self = self else { return }
                self.positionMs = pos
                self.updateActiveLyricIndex(for: pos)
            }
            .store(in: &cancellables)

        audioEngine.$durationMs
            .receive(on: DispatchQueue.main)
            .sink { [weak self] dur in
                guard let self = self, dur > 0 else { return }
                self.durationMs = dur
            }
            .store(in: &cancellables)

        audioEngine.onRequestNextTrack = { [weak self] in
            self?.computeNextTrack(forceAdvance: false)
        }

        audioEngine.onRequestPreviousTrack = { [weak self] in
            self?.skipPrevious()
        }

        audioEngine.onTrackHandover = { [weak self] incomingTrack in
            guard let self = self else { return }
            self.currentTrack = incomingTrack
            if let idx = self.activeQueue.firstIndex(where: { $0.id == incomingTrack.id }) {
                self.currentQueueIndex = idx
                self.refreshUpNextDisplay()
            } else {
                self.rebuildQueue(around: incomingTrack)
            }
            self.persistLastPlayed()
            self.requestLyrics(for: incomingTrack)
        }

        audioEngine.onPlaybackPaused = { [weak self] pos in
            self?.preferencesStore.saveLastPosition(pos)
        }
    }

    private func syncEngineSettings() {
        audioEngine.updateSettings(
            crossfadeEnabled: isCrossfadeEnabled,
            crossfadeDurationSec: crossfadeDurationSec,
            automixEnabled: isAutomixEnabled,
            repeatMode: repeatMode
        )
    }

    private func applyFilters() {
        let query = InputSanitizer.sanitizeQuery(searchQuery).lowercased()
        filteredTracks = allTracks.filter { track in
            let folderMatches = selectedFolder == "All" || track.folderName == selectedFolder
            if !folderMatches { return false }
            if query.isEmpty { return true }
            return track.title.lowercased().contains(query)
                || track.artist.lowercased().contains(query)
                || track.folderName.lowercased().contains(query)
        }
    }

    private func rebuildQueue(around track: Track) {
        let baseList = filteredTracks.contains(where: { $0.id == track.id }) ? filteredTracks : allTracks
        if isShuffleEnabled {
            var remaining = baseList.filter { $0.id != track.id }
            remaining.shuffle()
            activeQueue = [track] + remaining
            currentQueueIndex = 0
        } else {
            activeQueue = baseList
            currentQueueIndex = activeQueue.firstIndex(where: { $0.id == track.id }) ?? 0
        }
        refreshUpNextDisplay()
    }

    private func refreshUpNextDisplay() {
        guard !activeQueue.isEmpty, currentQueueIndex >= 0, currentQueueIndex < activeQueue.count else {
            upNextQueue = []
            return
        }
        upNextQueue = Array(activeQueue[currentQueueIndex...])
    }

    private func computeNextTrack(forceAdvance: Bool) -> Track? {
        guard !activeQueue.isEmpty else { return nil }
        if !forceAdvance && repeatMode == .one, let current = currentTrack {
            return current
        }
        let nextIndex = currentQueueIndex + 1
        if nextIndex < activeQueue.count {
            return activeQueue[nextIndex]
        }
        if repeatMode == .all || (forceAdvance && activeQueue.count > 1) {
            return activeQueue.first
        }
        return nil
    }

    private func requestLyrics(for track: Track) {
        // Clear stale lyrics immediately whenever switching tracks so old lyrics never linger.
        if lastLoadedLyricsTrackId != track.id {
            lyrics = []
            activeLyricIndex = -1
            lyricsSourceLabel = nil
            lastLoadedLyricsTrackId = track.id
        }

        lyricsTask?.cancel()
        isLoadingLyrics = true
        let targetId = track.id

        lyricsTask = Task {
            let result = await matchLyricsUseCase.matchLyrics(track: track)
            guard !Task.isCancelled, self.currentTrack?.id == targetId else { return }
            self.applyLyricsResult(result, for: targetId)
        }
    }

    private func applyLyricsResult(_ result: LyricsMatchResult, for trackId: String) {
        guard currentTrack?.id == trackId else { return }
        isLoadingLyrics = false
        lyrics = result.lines
        lyricsSourceLabel = result.source == .none ? nil : result.source.label
        lastLoadedLyricsTrackId = trackId
        updateActiveLyricIndex(for: positionMs)
    }

    private func updateActiveLyricIndex(for currentPosMs: Int64) {
        guard !lyrics.isEmpty else {
            activeLyricIndex = -1
            return
        }
        var latestIndex = -1
        for (index, line) in lyrics.enumerated() {
            guard let ts = line.timestampMs else { continue }
            if ts <= currentPosMs {
                latestIndex = index
            } else {
                break
            }
        }
        if latestIndex != activeLyricIndex {
            activeLyricIndex = latestIndex
        }
    }

    private func persistLastPlayed() {
        guard let track = currentTrack else { return }
        preferencesStore.saveLastPlayed(
            trackId: track.id,
            folder: selectedFolder,
            positionMs: positionMs
        )
    }
}
