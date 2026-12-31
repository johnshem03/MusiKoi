import SwiftUI

struct PlayerScreen: View {
    @EnvironmentObject private var viewModel: PlayerViewModel
    @Environment(\.scenePhase) private var scenePhase

    var body: some View {
        GeometryReader { geo in
            ZStack(alignment: .leading) {
                MusiKoiColors.canvas
                    .ignoresSafeArea()

                // Strict 80/20 Viewport Split + bass edge glow overlay
                ZStack {
                    VStack(spacing: 0) {
                        LyricsCanvas(
                            currentTrack: viewModel.currentTrack,
                            lyrics: viewModel.lyrics,
                            activeLyricIndex: viewModel.activeLyricIndex,
                            isLoadingLyrics: viewModel.isLoadingLyrics,
                            lyricsSourceLabel: viewModel.lyricsSourceLabel,
                            hasLibraryTracks: !viewModel.allTracks.isEmpty,
                            onLyricTap: { ts in viewModel.seek(to: ts) },
                            onLongPressCanvas: { viewModel.isManualLyricsOpen = true },
                            onOpenSidebar: { viewModel.isSidebarOpen = true },
                            onImportFolder: { viewModel.isFolderPickerOpen = true }
                        )
                        .frame(height: max(0, geo.size.height * 0.80))

                        ControlDock(
                            positionMs: viewModel.positionMs,
                            durationMs: viewModel.durationMs,
                            isPlaying: viewModel.isPlaying,
                            isShuffleEnabled: viewModel.isShuffleEnabled,
                            repeatMode: viewModel.repeatMode,
                            isCrossfadeEnabled: viewModel.isCrossfadeEnabled,
                            crossfadeDurationSec: viewModel.crossfadeDurationSec,
                            onSeekTo: { viewModel.seek(to: $0) },
                            onTogglePlayPause: { viewModel.togglePlayPause() },
                            onSkipPrevious: { viewModel.skipPrevious() },
                            onSkipNext: { viewModel.skipNext() },
                            onToggleShuffle: { viewModel.toggleShuffle() },
                            onCycleRepeat: { viewModel.cycleRepeatMode() },
                            onToggleCrossfade: { viewModel.toggleCrossfade() },
                            onLongPressCrossfade: { viewModel.isAudioSettingsOpen = true }
                        )
                        .frame(height: max(0, geo.size.height * 0.20))
                    }

                    BassEdgeGlowOverlay(
                        sampleBass: { viewModel.sampleBassFrame() },
                        isPlaying: viewModel.isPlaying
                    )
                    .ignoresSafeArea()
                }

                // Left-edge swipe gesture strip to slide open the glass sidebar
                if !viewModel.isSidebarOpen {
                    Color.clear
                        .frame(width: 24)
                        .frame(maxHeight: .infinity)
                        .contentShape(Rectangle())
                        .gesture(
                            DragGesture(minimumDistance: 16)
                                .onEnded { value in
                                    if value.translation.width > 44 {
                                        viewModel.isSidebarOpen = true
                                    }
                                }
                        )
                }

                SlidingGlassSidebar(
                    isOpen: viewModel.isSidebarOpen,
                    tracks: viewModel.filteredTracks,
                    upNextQueue: viewModel.upNextQueue,
                    currentTrackId: viewModel.currentTrack?.id,
                    folders: viewModel.folders,
                    selectedFolder: viewModel.selectedFolder,
                    searchQuery: viewModel.searchQuery,
                    isCrossfadeEnabled: viewModel.isCrossfadeEnabled,
                    crossfadeDurationSec: viewModel.crossfadeDurationSec,
                    isAutomixEnabled: viewModel.isAutomixEnabled,
                    onSelectFolder: { viewModel.selectFolder($0) },
                    onSearchQueryChange: { viewModel.updateSearchQuery($0) },
                    onSelectTrack: { viewModel.selectTrack($0) },
                    onImportFolder: { viewModel.isFolderPickerOpen = true },
                    onRescan: {
                        Task { await viewModel.scanLibraryAndRestoreSession(autoPlay: false) }
                    },
                    onOpenAudioSettings: { viewModel.isAudioSettingsOpen = true },
                    onDismiss: { viewModel.isSidebarOpen = false }
                )

                if viewModel.isManualLyricsOpen, let track = viewModel.currentTrack {
                    ManualLyricsDialog(
                        track: track,
                        isSearching: viewModel.isLoadingLyrics,
                        onDismiss: { viewModel.isManualLyricsOpen = false },
                        onSearch: { title, artist, album in
                            viewModel.searchManualLyrics(title: title, artist: artist, album: album)
                        }
                    )
                }
            }
        }
        .sheet(isPresented: $viewModel.isAudioSettingsOpen) {
            AudioSettingsSheet(
                isCrossfadeEnabled: viewModel.isCrossfadeEnabled,
                crossfadeDurationSec: viewModel.crossfadeDurationSec,
                isAutomixEnabled: viewModel.isAutomixEnabled,
                onToggleCrossfade: { viewModel.toggleCrossfade() },
                onCrossfadeDurationChange: { viewModel.setCrossfadeDurationSec($0) },
                onToggleAutomix: { viewModel.toggleAutomix() }
            )
            .presentationDetents([.medium])
            .presentationDragIndicator(.hidden)
        }
        .sheet(isPresented: $viewModel.isFolderPickerOpen) {
            FolderDocumentPicker(
                onPickFolder: { url in viewModel.handleFolderPicked(url) },
                onCancel: { viewModel.isFolderPickerOpen = false }
            )
        }
        .onChange(of: scenePhase) { newPhase in
            if newPhase == .background || newPhase == .inactive {
                viewModel.persistSessionNow()
            }
        }
        .preferredColorScheme(.dark)
    }
}
