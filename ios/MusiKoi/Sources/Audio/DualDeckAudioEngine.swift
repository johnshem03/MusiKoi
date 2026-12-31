import AVFoundation
import Combine
import Foundation
import MediaPlayer

/// Dual-deck `AVAudioEngine` orchestrator mirroring Android `DualDeckController` + `MusicPlaybackService`:
/// - Persistent 1024-frame mixer taps driving real-time bass edge glow & `-45 dBFS` Automix silence detection
/// - Equal-power `cos/sin` crossfade between Deck A and Deck B without stopping the opposite deck
/// - Generation-guarded `scheduleSegment` playback for sample-accurate seek & race-free transitions
/// - Full Lock Screen / Control Center integration via `MPNowPlayingInfoCenter` and `MPRemoteCommandCenter`
@MainActor
final class DualDeckAudioEngine: ObservableObject {
    private final class Deck {
        let player = AVAudioPlayerNode()
        let mixer = AVAudioMixerNode()
        let analyzer: BassAndSilenceAnalyzer
        var audioFile: AVAudioFile?
        var connectedFormatKey: String?
        var track: Track?
        var securityScopedURL: URL?
        var seekOffsetFrames: AVAudioFramePosition = 0
        var totalFrames: AVAudioFramePosition = 0
        var generation: UInt64 = 0

        init(bassEnergyBus: BassEnergyBus, isActive: Bool) {
            self.analyzer = BassAndSilenceAnalyzer(bassEnergyBus: bassEnergyBus, isActiveDeck: isActive)
        }

        func releaseSecurityScope() {
            securityScopedURL?.stopAccessingSecurityScopedResource()
            securityScopedURL = nil
        }
    }

    @Published private(set) var isPlaying: Bool = false
    @Published private(set) var positionMs: Int64 = 0
    @Published private(set) var durationMs: Int64 = 0

    var onRequestNextTrack: (() -> Track?)?
    var onRequestPreviousTrack: (() -> Void)?
    var onTrackHandover: ((Track) -> Void)?
    var onPlaybackPaused: ((Int64) -> Void)?

    let bassEnergyBus: BassEnergyBus

    private let preferencesStore: PreferencesStore
    private let engine = AVAudioEngine()
    private let deckA: Deck
    private let deckB: Deck
    private var activeDeck: Deck
    private var standbyDeck: Deck

    private var crossfadeEnabled: Bool = false
    private var crossfadeDurationSec: Int = 4
    private var automixEnabled: Bool = false
    private var repeatMode: RepeatMode = .off

    private var monitorTimer: Timer?
    private var transitionTask: Task<Void, Never>?
    private var isTransitioning: Bool = false
    private var sustainedSilenceMs: Double = 0
    private var hasConfiguredEngine: Bool = false
    private var remoteCommandsConfigured: Bool = false
    private var observersConfigured: Bool = false

    private static let monitorIntervalSec: TimeInterval = 0.1
    private static let fadeStepMs: UInt64 = 50
    private static let minTrackDurationForMixMs: Int64 = 12_000
    private static let automixTailWindowMs: Int64 = 18_000
    private static let sustainedSilenceThresholdMs: Double = 600
    private static let automixOverlapFadeMs: Int64 = 1_800

    init(bassEnergyBus: BassEnergyBus, preferencesStore: PreferencesStore) {
        self.bassEnergyBus = bassEnergyBus
        self.preferencesStore = preferencesStore
        self.deckA = Deck(bassEnergyBus: bassEnergyBus, isActive: true)
        self.deckB = Deck(bassEnergyBus: bassEnergyBus, isActive: false)
        self.activeDeck = deckA
        self.standbyDeck = deckB

        configureAudioSessionAndObservers()
        configureEngineGraph()
        configureRemoteCommands()
        startMonitorTimer()
    }

    deinit {
        monitorTimer?.invalidate()
        transitionTask?.cancel()
        NotificationCenter.default.removeObserver(self)
        deckA.mixer.removeTap(onBus: 0)
        deckB.mixer.removeTap(onBus: 0)
        deckA.releaseSecurityScope()
        deckB.releaseSecurityScope()
    }

    func updateSettings(
        crossfadeEnabled: Bool,
        crossfadeDurationSec: Int,
        automixEnabled: Bool,
        repeatMode: RepeatMode
    ) {
        self.crossfadeEnabled = crossfadeEnabled
        self.crossfadeDurationSec = min(12, max(1, crossfadeDurationSec))
        self.automixEnabled = automixEnabled
        self.repeatMode = repeatMode
    }

    func loadAndPlay(track: Track, startPositionMs: Int64 = 0, autoPlay: Bool = true) {
        cancelActiveTransition()
        stopDeck(standbyDeck)

        guard prepareDeck(activeDeck, with: track) else {
            isPlaying = false
            return
        }

        let safeStartMs = min(max(0, startPositionMs), max(0, durationMs))
        scheduleDeck(activeDeck, fromMs: safeStartMs, autoPlay: autoPlay)
        updateNowPlayingInfo()
    }

    func togglePlayPause() {
        if isPlaying {
            pause()
        } else {
            play()
        }
    }

    func play() {
        ensureEngineRunning()
        guard let track = activeDeck.track else { return }

        if activeDeck.audioFile == nil {
            loadAndPlay(track: track, startPositionMs: positionMs, autoPlay: true)
            return
        }

        if positionMs >= durationMs - 200 && durationMs > 0 {
            scheduleDeck(activeDeck, fromMs: 0, autoPlay: true)
        } else {
            activeDeck.player.play()
            isPlaying = true
        }
        updateNowPlayingInfo()
    }

    func pause() {
        cancelActiveTransition()
        activeDeck.player.pause()
        isPlaying = false
        bassEnergyBus.reset()
        onPlaybackPaused?(positionMs)
        updateNowPlayingInfo()
    }

    func seek(to targetMs: Int64) {
        guard activeDeck.audioFile != nil else { return }
        cancelActiveTransition()

        let clamped = min(max(0, targetMs), max(0, durationMs))
        let wasPlaying = isPlaying
        scheduleDeck(activeDeck, fromMs: clamped, autoPlay: wasPlaying)
        updateNowPlayingInfo()
    }

    func stopAll() {
        cancelActiveTransition()
        stopDeck(activeDeck)
        stopDeck(standbyDeck)
        isPlaying = false
        positionMs = 0
        durationMs = 0
        bassEnergyBus.reset()
        MPNowPlayingInfoCenter.default().nowPlayingInfo = nil
    }

    // MARK: - Engine Setup

    private func configureAudioSessionAndObservers() {
        let session = AVAudioSession.sharedInstance()
        try? session.setCategory(.playback, mode: .default, options: [])
        try? session.setActive(true)

        guard !observersConfigured else { return }
        observersConfigured = true

        NotificationCenter.default.addObserver(
            self,
            selector: #selector(handleAudioInterruption(_:)),
            name: AVAudioSession.interruptionNotification,
            object: session
        )
        NotificationCenter.default.addObserver(
            self,
            selector: #selector(handleRouteChange(_:)),
            name: AVAudioSession.routeChangeNotification,
            object: session
        )
    }

    private func configureEngineGraph() {
        guard !hasConfiguredEngine else { return }
        hasConfiguredEngine = true

        engine.attach(deckA.player)
        engine.attach(deckA.mixer)
        engine.attach(deckB.player)
        engine.attach(deckB.mixer)

        // Mixers stay permanently connected with persistent taps so crossfade never interrupts playback.
        engine.connect(deckA.mixer, to: engine.mainMixerNode, format: nil)
        engine.connect(deckB.mixer, to: engine.mainMixerNode, format: nil)

        // Default initial connections; reconnected dynamically when a file's processingFormat differs.
        engine.connect(deckA.player, to: deckA.mixer, format: nil)
        engine.connect(deckB.player, to: deckB.mixer, format: nil)

        let analyzerA = deckA.analyzer
        let analyzerB = deckB.analyzer
        deckA.mixer.installTap(onBus: 0, bufferSize: 1024, format: nil) { buffer, _ in
            analyzerA.process(buffer: buffer)
        }
        deckB.mixer.installTap(onBus: 0, bufferSize: 1024, format: nil) { buffer, _ in
            analyzerB.process(buffer: buffer)
        }

        ensureEngineRunning()
    }

    private func ensureEngineRunning() {
        try? AVAudioSession.sharedInstance().setActive(true)
        if !engine.isRunning {
            try? engine.start()
        }
    }

    @objc private func handleAudioInterruption(_ notification: Notification) {
        guard let userInfo = notification.userInfo,
              let typeRaw = userInfo[AVAudioSessionInterruptionTypeKey] as? UInt,
              let type = AVAudioSession.InterruptionType(rawValue: typeRaw) else {
            return
        }

        if type == .began {
            pause()
        } else if type == .ended {
            if let optsRaw = userInfo[AVAudioSessionInterruptionOptionKey] as? UInt {
                let options = AVAudioSession.InterruptionOptions(rawValue: optsRaw)
                if options.contains(.shouldResume) {
                    play()
                }
            }
        }
    }

    @objc private func handleRouteChange(_ notification: Notification) {
        guard let userInfo = notification.userInfo,
              let reasonRaw = userInfo[AVAudioSessionRouteChangeReasonKey] as? UInt,
              let reason = AVAudioSession.RouteChangeReason(rawValue: reasonRaw) else {
            return
        }
        if reason == .oldDeviceUnavailable && isPlaying {
            pause()
        }
    }

    // MARK: - Deck Loading & Scheduling

    private func prepareDeck(_ deck: Deck, with track: Track) -> Bool {
        deck.generation &+= 1
        deck.player.stop()
        deck.releaseSecurityScope()

        var resolvedURL = track.url
        if let bookmarkId = track.bookmarkId, let refreshedURL = preferencesStore.resolveBookmark(id: bookmarkId) {
            if refreshedURL.startAccessingSecurityScopedResource() {
                deck.securityScopedURL = refreshedURL
            }
            if FileManager.default.fileExists(atPath: track.url.path) {
                resolvedURL = track.url
            }
        } else if track.url.startAccessingSecurityScopedResource() {
            deck.securityScopedURL = track.url
        }

        guard let audioFile = try? AVAudioFile(forReading: resolvedURL) else {
            deck.releaseSecurityScope()
            deck.audioFile = nil
            deck.track = nil
            return false
        }

        let processingFormat = audioFile.processingFormat
        let formatKey = "\(processingFormat.sampleRate)_\(processingFormat.channelCount)"
        if deck.connectedFormatKey != formatKey {
            engine.disconnectNodeOutput(deck.player)
            engine.connect(deck.player, to: deck.mixer, format: processingFormat)
            deck.connectedFormatKey = formatKey
        }

        deck.audioFile = audioFile
        deck.track = track
        deck.totalFrames = max(0, audioFile.length)
        deck.seekOffsetFrames = 0
        deck.analyzer.reset()

        if deck === activeDeck {
            let sr = processingFormat.sampleRate
            if sr > 0 {
                durationMs = Int64((Double(deck.totalFrames) / sr * 1000.0).rounded())
            } else {
                durationMs = track.durationMs
            }
        }
        return true
    }

    private func scheduleDeck(_ deck: Deck, fromMs: Int64, autoPlay: Bool) {
        guard let file = deck.audioFile else { return }
        let sampleRate = file.processingFormat.sampleRate
        guard sampleRate > 0 else { return }

        deck.generation &+= 1
        let expectedGeneration = deck.generation
        deck.player.stop()

        let startFrame = min(
            max(0, AVAudioFramePosition((Double(fromMs) / 1000.0) * sampleRate)),
            max(0, deck.totalFrames - 1)
        )
        let remainingFrames = deck.totalFrames - startFrame
        guard remainingFrames > 0 else { return }

        deck.seekOffsetFrames = startFrame
        if deck === activeDeck {
            positionMs = fromMs
            durationMs = Int64((Double(deck.totalFrames) / sampleRate * 1000.0).rounded())
        }

        ensureEngineRunning()

        let frameCount = AVAudioFrameCount(min(remainingFrames, Int64(UInt32.max)))
        deck.player.scheduleSegment(
            file,
            startingFrame: startFrame,
            frameCount: frameCount,
            at: nil,
            completionCallbackType: .dataPlayedBack
        ) { [weak self, weak deck] _ in
            DispatchQueue.main.async {
                guard let self = self, let deck = deck else { return }
                self.handleDeckSegmentFinished(deck: deck, generation: expectedGeneration)
            }
        }

        if autoPlay {
            deck.player.play()
            if deck === activeDeck {
                isPlaying = true
            }
        } else if deck === activeDeck {
            isPlaying = false
        }
    }

    private func stopDeck(_ deck: Deck) {
        deck.generation &+= 1
        deck.player.stop()
        deck.mixer.outputVolume = 1.0
        deck.audioFile = nil
        deck.track = nil
        deck.seekOffsetFrames = 0
        deck.totalFrames = 0
        deck.analyzer.reset()
        deck.releaseSecurityScope()
    }

    private func handleDeckSegmentFinished(deck: Deck, generation: UInt64) {
        guard deck === activeDeck else { return }
        guard deck.generation == generation else { return }
        guard !isTransitioning else { return }

        if repeatMode == .one, let currentTrack = deck.track {
            loadAndPlay(track: currentTrack, startPositionMs: 0, autoPlay: true)
            return
        }

        if let nextTrack = onRequestNextTrack?() {
            onTrackHandover?(nextTrack)
            loadAndPlay(track: nextTrack, startPositionMs: 0, autoPlay: true)
        } else {
            isPlaying = false
            positionMs = durationMs
            bassEnergyBus.reset()
            updateNowPlayingInfo()
        }
    }

    // MARK: - Monitoring, Crossfade & Automix

    private func startMonitorTimer() {
        monitorTimer?.invalidate()
        monitorTimer = Timer.scheduledTimer(withTimeInterval: Self.monitorIntervalSec, repeats: true) { [weak self] _ in
            Task { @MainActor [weak self] in
                self?.monitorTick()
            }
        }
    }

    private func monitorTick() {
        updateActivePlaybackPosition()
        evaluateTransitionOpportunity()
    }

    private func updateActivePlaybackPosition() {
        guard let file = activeDeck.audioFile,
              let nodeTime = activeDeck.player.lastRenderTime,
              nodeTime.isSampleTimeValid,
              let playerTime = activeDeck.player.playerTime(forNodeTime: nodeTime) else {
            return
        }

        let sampleRate = file.processingFormat.sampleRate
        guard sampleRate > 0 else { return }

        let currentFrame = max(0, activeDeck.seekOffsetFrames + playerTime.sampleTime)
        let currentMs = min(durationMs, Int64((Double(currentFrame) / sampleRate * 1000.0).rounded()))
        positionMs = max(0, currentMs)
    }

    private func evaluateTransitionOpportunity() {
        guard !isTransitioning else { return }
        guard crossfadeEnabled || automixEnabled else {
            sustainedSilenceMs = 0
            return
        }
        guard isPlaying, repeatMode != .one else {
            sustainedSilenceMs = 0
            return
        }
        guard durationMs > Self.minTrackDurationForMixMs, positionMs >= 4_000 else {
            sustainedSilenceMs = 0
            return
        }

        let remainingMs = max(0, durationMs - positionMs)
        let requestedCrossfadeMs = Int64(crossfadeDurationSec * 1_000)
        let effectiveCrossfadeMs = min(requestedCrossfadeMs, max(1_000, durationMs / 3))

        var automixTriggered = false
        if automixEnabled && remainingMs <= Self.automixTailWindowMs {
            if activeDeck.analyzer.latestRmsDbfs < BassAndSilenceAnalyzer.silenceThresholdDbfs {
                sustainedSilenceMs += Self.monitorIntervalSec * 1000.0
            } else {
                sustainedSilenceMs = 0
            }
            automixTriggered = sustainedSilenceMs >= Self.sustainedSilenceThresholdMs
        } else {
            sustainedSilenceMs = 0
        }

        let crossfadeTriggered = crossfadeEnabled && remainingMs <= effectiveCrossfadeMs
        guard automixTriggered || crossfadeTriggered else { return }

        guard let nextTrack = onRequestNextTrack?() else {
            sustainedSilenceMs = 0
            return
        }

        sustainedSilenceMs = 0
        let fadeMs = crossfadeEnabled
            ? min(effectiveCrossfadeMs, max(600, remainingMs))
            : Self.automixOverlapFadeMs

        launchCrossfade(outgoing: activeDeck, incoming: standbyDeck, nextTrack: nextTrack, fadeDurationMs: fadeMs)
    }

    private func launchCrossfade(outgoing: Deck, incoming: Deck, nextTrack: Track, fadeDurationMs: Int64) {
        guard prepareDeck(incoming, with: nextTrack) else { return }

        isTransitioning = true
        transitionTask?.cancel()
        transitionTask = Task { [weak self] in
            guard let self = self else { return }
            defer { self.isTransitioning = false }

            incoming.mixer.outputVolume = 0.0
            self.scheduleDeck(incoming, fromMs: 0, autoPlay: true)

            // Switch active deck ownership and notify ViewModel immediately
            outgoing.analyzer.isActiveDeck = false
            incoming.analyzer.isActiveDeck = true
            self.activeDeck = incoming
            self.standbyDeck = outgoing
            if let file = incoming.audioFile, file.processingFormat.sampleRate > 0 {
                self.durationMs = Int64((Double(incoming.totalFrames) / file.processingFormat.sampleRate * 1000.0).rounded())
            } else {
                self.durationMs = nextTrack.durationMs
            }
            self.positionMs = 0
            self.isPlaying = true
            self.onTrackHandover?(nextTrack)
            self.updateNowPlayingInfo()

            let steps = max(1, Int(fadeDurationMs / Int64(Self.fadeStepMs)))
            for step in 1...steps {
                if Task.isCancelled || !self.isPlaying { break }
                let t = Double(step) / Double(steps)
                let angle = t * (Double.pi / 2.0)
                outgoing.mixer.outputVolume = Float(max(0, min(1, cos(angle))))
                incoming.mixer.outputVolume = Float(max(0, min(1, sin(angle))))
                try? await Task.sleep(nanoseconds: Self.fadeStepMs * 1_000_000)
            }

            incoming.mixer.outputVolume = 1.0
            self.stopDeck(outgoing)
        }
    }

    private func cancelActiveTransition() {
        transitionTask?.cancel()
        transitionTask = nil
        isTransitioning = false
        standbyDeck.mixer.outputVolume = 1.0
        activeDeck.mixer.outputVolume = 1.0
        activeDeck.analyzer.isActiveDeck = true
        standbyDeck.analyzer.isActiveDeck = false
    }

    // MARK: - Lock Screen & Control Center

    private func configureRemoteCommands() {
        guard !remoteCommandsConfigured else { return }
        remoteCommandsConfigured = true

        let center = MPRemoteCommandCenter.shared()

        center.playCommand.isEnabled = true
        center.playCommand.addTarget { [weak self] _ in
            Task { @MainActor in self?.play() }
            return .success
        }

        center.pauseCommand.isEnabled = true
        center.pauseCommand.addTarget { [weak self] _ in
            Task { @MainActor in self?.pause() }
            return .success
        }

        center.togglePlayPauseCommand.isEnabled = true
        center.togglePlayPauseCommand.addTarget { [weak self] _ in
            Task { @MainActor in self?.togglePlayPause() }
            return .success
        }

        center.nextTrackCommand.isEnabled = true
        center.nextTrackCommand.addTarget { [weak self] _ in
            Task { @MainActor in
                guard let self = self, let next = self.onRequestNextTrack?() else { return }
                self.onTrackHandover?(next)
                self.loadAndPlay(track: next, startPositionMs: 0, autoPlay: true)
            }
            return .success
        }

        center.previousTrackCommand.isEnabled = true
        center.previousTrackCommand.addTarget { [weak self] _ in
            Task { @MainActor in self?.onRequestPreviousTrack?() }
            return .success
        }

        center.changePlaybackPositionCommand.isEnabled = true
        center.changePlaybackPositionCommand.addTarget { [weak self] event in
            guard let posEvent = event as? MPChangePlaybackPositionCommandEvent else {
                return .commandFailed
            }
            let targetMs = Int64((posEvent.positionTime * 1000.0).rounded())
            Task { @MainActor in self?.seek(to: targetMs) }
            return .success
        }
    }

    private func updateNowPlayingInfo() {
        guard let track = activeDeck.track else {
            MPNowPlayingInfoCenter.default().nowPlayingInfo = nil
            return
        }
        var info: [String: Any] = [
            MPMediaItemPropertyTitle: track.title,
            MPMediaItemPropertyArtist: track.artist,
            MPMediaItemPropertyPlaybackDuration: Double(durationMs) / 1000.0,
            MPNowPlayingInfoPropertyElapsedPlaybackTime: Double(positionMs) / 1000.0,
            MPNowPlayingInfoPropertyPlaybackRate: isPlaying ? 1.0 : 0.0
        ]
        if !track.album.isEmpty {
            info[MPMediaItemPropertyAlbumTitle] = track.album
        }
        MPNowPlayingInfoCenter.default().nowPlayingInfo = info
    }
}
