import SwiftUI

/// Top 80% synced lyrics canvas in Matte Black (#111113) with auto-centering active lyric,
/// Hot Rod Red (#D90429) left bar, tap-to-seek, and long-press manual query hook.
struct LyricsCanvas: View {
    let currentTrack: Track?
    let lyrics: [LyricLine]
    let activeLyricIndex: Int
    let isLoadingLyrics: Bool
    let lyricsSourceLabel: String?
    let hasLibraryTracks: Bool
    let onLyricTap: (Int64) -> Void
    let onLongPressCanvas: () -> Void
    let onOpenSidebar: () -> Void
    let onImportFolder: () -> Void

    private var hasSyncedLines: Bool {
        lyrics.contains { $0.isSynced }
    }

    var body: some View {
        VStack(spacing: 0) {
            // Minimal top pill/handle + whisper track metadata
            HStack(alignment: .center, spacing: 14) {
                Button {
                    MusiKoiHaptics.light()
                    onOpenSidebar()
                } label: {
                    HStack(spacing: 7) {
                        GriddyIcons.sidebarHandle()
                            .foregroundColor(MusiKoiColors.textPrimary)
                            .frame(width: 16, height: 16)
                        RoundedRectangle(cornerRadius: 3)
                            .fill(MusiKoiColors.accent)
                            .frame(width: 6, height: 6)
                    }
                    .padding(.horizontal, 11)
                    .padding(.vertical, 7)
                    .background(MusiKoiColors.surface)
                    .overlay(
                        RoundedRectangle(cornerRadius: 10, style: .continuous)
                            .stroke(MusiKoiColors.hairline, lineWidth: 1)
                    )
                    .cornerRadius(10)
                }
                .buttonStyle(TactilePressStyle())
                .accessibilityLabel("Open Library Sidebar")

                Spacer(minLength: 4)

                if let track = currentTrack {
                    VStack(alignment: .trailing, spacing: 2) {
                        Text(track.title)
                            .font(MusiKoiTypography.titleCompact)
                            .foregroundColor(MusiKoiColors.textPrimary.opacity(0.92))
                            .lineLimit(1)

                        let subtitle: String = {
                            if let label = lyricsSourceLabel, !label.isEmpty {
                                return "\(track.artist)  ·  \(label)"
                            }
                            return track.artist
                        }()
                        Text(subtitle)
                            .font(MusiKoiTypography.subtitleCompact)
                            .foregroundColor(MusiKoiColors.textInactive)
                            .lineLimit(1)
                    }
                }
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 10)

            if lyrics.isEmpty {
                emptyState
            } else {
                ScrollViewReader { proxy in
                    ScrollView(showsIndicators: false) {
                        LazyVStack(alignment: .leading, spacing: 18) {
                            ForEach(Array(lyrics.enumerated()), id: \.element.id) { index, line in
                                let isActive = hasSyncedLines && index == activeLyricIndex
                                LyricLineRow(
                                    line: line,
                                    isActive: isActive,
                                    isUnsyncedMode: !hasSyncedLines,
                                    onTap: {
                                        if let ts = line.timestampMs {
                                            MusiKoiHaptics.light()
                                            onLyricTap(ts)
                                        }
                                    },
                                    onLongPress: {
                                        if currentTrack != nil {
                                            MusiKoiHaptics.medium()
                                            onLongPressCanvas()
                                        }
                                    }
                                )
                                .id(index)
                            }
                        }
                        .padding(.horizontal, 24)
                        .padding(.top, 56)
                        .padding(.bottom, 120)
                    }
                    .onChange(of: activeLyricIndex) { newIndex in
                        guard lyrics.indices.contains(newIndex) else { return }
                        withAnimation(.easeInOut(duration: 0.34)) {
                            proxy.scrollTo(newIndex, anchor: UnitPoint(x: 0.5, y: 0.36))
                        }
                    }
                }
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(MusiKoiColors.canvas)
        .contentShape(Rectangle())
        .onLongPressGesture(minimumDuration: 0.5) {
            if currentTrack != nil {
                MusiKoiHaptics.medium()
                onLongPressCanvas()
            }
        }
    }

    private var emptyState: some View {
        VStack(spacing: 10) {
            Spacer()
            Text(currentTrack?.title ?? "MusiKoi")
                .font(MusiKoiTypography.lyricActive)
                .foregroundColor(MusiKoiColors.textPrimary)
                .multilineTextAlignment(.center)

            Text(emptySubtitle)
                .font(MusiKoiTypography.subtitleCompact)
                .foregroundColor(MusiKoiColors.textInactive)
                .multilineTextAlignment(.center)
                .padding(.horizontal, 28)

            if !hasLibraryTracks {
                Button {
                    MusiKoiHaptics.medium()
                    onImportFolder()
                } label: {
                    HStack(spacing: 8) {
                        GriddyIcons.folderPlus()
                            .foregroundColor(MusiKoiColors.textPrimary)
                            .frame(width: 16, height: 16)
                        Text("Import Music Folder")
                            .font(MusiKoiTypography.titleCompact)
                            .foregroundColor(MusiKoiColors.textPrimary)
                    }
                    .padding(.horizontal, 16)
                    .padding(.vertical, 10)
                    .background(MusiKoiColors.accent)
                    .cornerRadius(10)
                }
                .buttonStyle(TactilePressStyle())
                .padding(.top, 10)
            }
            Spacer()
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .padding(.horizontal, 24)
    }

    private var emptySubtitle: String {
        if !hasLibraryTracks {
            return "Add audio files in Files → On My iPhone → MusiKoi, or tap Import Music Folder below."
        }
        if isLoadingLyrics {
            return "Matching synced lyrics…"
        }
        if lyricsSourceLabel == LyricsSource.instrumental.label {
            return "Instrumental track — long-press to search"
        }
        return "No lyrics matched — long-press to search manually"
    }
}

private struct LyricLineRow: View {
    let line: LyricLine
    let isActive: Bool
    let isUnsyncedMode: Bool
    let onTap: () -> Void
    let onLongPress: () -> Void

    var body: some View {
        HStack(alignment: .center, spacing: 0) {
            if isActive {
                RoundedRectangle(cornerRadius: 2)
                    .fill(MusiKoiColors.accent)
                    .frame(width: 3, height: 26)
                Spacer().frame(width: 12)
            } else {
                Spacer().frame(width: 15)
            }

            Text(line.text)
                .font(isActive ? MusiKoiTypography.lyricActive : MusiKoiTypography.lyricInactive)
                .foregroundColor(
                    isActive
                        ? MusiKoiColors.textPrimary
                        : (isUnsyncedMode ? MusiKoiColors.textPrimary.opacity(0.86) : MusiKoiColors.textInactive)
                )
                .fixedSize(horizontal: false, vertical: true)
                .multilineTextAlignment(.leading)

            Spacer(minLength: 0)
        }
        .scaleEffect(isActive ? 1.0 : (isUnsyncedMode ? 0.98 : 0.94), anchor: .leading)
        .animation(.spring(response: 0.28, dampingFraction: 0.8), value: isActive)
        .contentShape(Rectangle())
        .onTapGesture(perform: onTap)
        .onLongPressGesture(minimumDuration: 0.5, perform: onLongPress)
    }
}
