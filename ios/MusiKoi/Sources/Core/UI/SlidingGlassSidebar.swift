import SwiftUI

private enum SidebarTab {
    case library
    case upNext
}

/// Frosted dark-glass sliding sidebar mirroring Android `SlidingGlassSidebar.kt`.
struct SlidingGlassSidebar: View {
    let isOpen: Bool
    let tracks: [Track]
    let upNextQueue: [Track]
    let currentTrackId: String?
    let folders: [String]
    let selectedFolder: String
    let searchQuery: String
    let isCrossfadeEnabled: Bool
    let crossfadeDurationSec: Int
    let isAutomixEnabled: Bool
    let onSelectFolder: (String) -> Void
    let onSearchQueryChange: (String) -> Void
    let onSelectTrack: (Track) -> Void
    let onImportFolder: () -> Void
    let onRescan: () -> Void
    let onOpenAudioSettings: () -> Void
    let onDismiss: () -> Void

    @State private var activeTab: SidebarTab = .library

    var body: some View {
        GeometryReader { geo in
            let isWide = geo.size.width > geo.size.height || geo.size.width >= 600
            let sidebarWidth = isWide
                ? min(440, geo.size.width * 0.48)
                : min(360, geo.size.width * 0.86)

            ZStack(alignment: .leading) {
                if isOpen {
                    MusiKoiColors.scrim
                        .ignoresSafeArea()
                        .onTapGesture(perform: onDismiss)
                        .transition(.opacity)
                }

                if isOpen {
                    HStack(spacing: 0) {
                        VStack(spacing: 0) {
                            header

                            if activeTab == .library {
                                HStack(spacing: 8) {
                                    sidebarSearchBar
                                    smallIconButton(label: "Import Folder", icon: { GriddyIcons.folderPlus() }, action: onImportFolder)
                                    smallIconButton(label: "Rescan Library", icon: { GriddyIcons.refresh() }, action: onRescan)
                                }
                                .padding(.horizontal, 16)
                                .padding(.top, 10)

                                FolderFilterChips(
                                    folders: folders,
                                    selectedFolder: selectedFolder,
                                    onSelectFolder: onSelectFolder
                                )
                                .padding(.top, 10)

                                FreeFormSongList(
                                    tracks: tracks,
                                    currentTrackId: currentTrackId,
                                    onSelectTrack: onSelectTrack
                                )
                                .padding(.top, 6)
                            } else {
                                QueuePanel(
                                    queue: upNextQueue,
                                    currentTrackId: currentTrackId,
                                    onSelectTrack: onSelectTrack
                                )
                                .padding(.top, 6)
                            }

                            engineStatusBar
                            UkoiFooter()
                        }
                        .frame(maxWidth: .infinity, maxHeight: .infinity)

                        // Crisp 1pt right border
                        Rectangle()
                            .fill(MusiKoiColors.hairline)
                            .frame(width: 1)
                            .ignoresSafeArea()
                    }
                    .frame(width: sidebarWidth)
                    .background(
                        ZStack {
                            Rectangle().fill(.ultraThinMaterial)
                            Rectangle().fill(MusiKoiColors.glassSidebarTint)
                        }
                        .ignoresSafeArea()
                    )
                    .gesture(
                        DragGesture(minimumDistance: 24)
                            .onEnded { value in
                                if value.translation.width < -72 {
                                    onDismiss()
                                }
                            }
                    )
                    .transition(.move(edge: .leading))
                }
            }
            .animation(.easeInOut(duration: 0.24), value: isOpen)
        }
    }

    private var header: some View {
        HStack(spacing: 6) {
            HStack(spacing: 8) {
                RoundedRectangle(cornerRadius: 2)
                    .fill(MusiKoiColors.accent)
                    .frame(width: 4, height: 18)
                Text("MusiKoi")
                    .font(.system(size: 17, weight: .bold))
                    .foregroundColor(MusiKoiColors.textPrimary)
            }

            Spacer(minLength: 6)

            tabSwitch

            smallIconButton(label: "Audio Settings", icon: { GriddyIcons.sliders() }, action: onOpenAudioSettings)
            smallIconButton(label: "Close Sidebar", icon: { GriddyIcons.close() }, action: onDismiss)
        }
        .padding(.leading, 16)
        .padding(.trailing, 12)
        .padding(.top, 12)
    }

    private var tabSwitch: some View {
        HStack(spacing: 2) {
            tabChip(title: "Library", isSelected: activeTab == .library) {
                activeTab = .library
            }
            tabChip(title: "Up Next", isSelected: activeTab == .upNext) {
                activeTab = .upNext
            }
        }
        .padding(2)
        .background(MusiKoiColors.surface)
        .overlay(
            RoundedRectangle(cornerRadius: 8, style: .continuous)
                .stroke(MusiKoiColors.hairline, lineWidth: 1)
        )
        .cornerRadius(8)
    }

    private func tabChip(title: String, isSelected: Bool, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(title)
                .font(.system(size: 11, weight: isSelected ? .semibold : .medium))
                .foregroundColor(isSelected ? MusiKoiColors.textPrimary : MusiKoiColors.textInactive)
                .padding(.horizontal, 9)
                .padding(.vertical, 5)
                .background(isSelected ? MusiKoiColors.accent : MusiKoiColors.surface)
                .cornerRadius(6)
        }
    }

    private var sidebarSearchBar: some View {
        HStack(spacing: 8) {
            GriddyIcons.search()
                .foregroundColor(MusiKoiColors.textInactive)
                .frame(width: 15, height: 15)

            TextField(
                "Search title, artist…",
                text: Binding(
                    get: { searchQuery },
                    set: { onSearchQueryChange($0) }
                )
            )
            .font(.system(size: 13))
            .foregroundColor(MusiKoiColors.textPrimary)
            .accentColor(MusiKoiColors.accent)
            .autocorrectionDisabled()

            if !searchQuery.isEmpty {
                Button {
                    onSearchQueryChange("")
                } label: {
                    GriddyIcons.close()
                        .foregroundColor(MusiKoiColors.textSecondary)
                        .frame(width: 13, height: 13)
                }
            }
        }
        .padding(.horizontal, 11)
        .padding(.vertical, 8)
        .background(MusiKoiColors.surface)
        .overlay(
            RoundedRectangle(cornerRadius: 10, style: .continuous)
                .stroke(MusiKoiColors.hairline, lineWidth: 1)
        )
        .cornerRadius(10)
    }

    private var engineStatusBar: some View {
        let anyActive = isCrossfadeEnabled || isAutomixEnabled
        let badge = isCrossfadeEnabled ? "\(crossfadeDurationSec)s" : (isAutomixEnabled ? "AUTO" : "OFF")
        let detail = "\(isCrossfadeEnabled ? "Crossfade \(crossfadeDurationSec)s" : "Crossfade Off") · \(isAutomixEnabled ? "Automix On" : "Automix Off")"

        return Button {
            MusiKoiHaptics.light()
            onOpenAudioSettings()
        } label: {
            HStack {
                VStack(alignment: .leading, spacing: 2) {
                    Text("Crossfade & Automix")
                        .font(.system(size: 11, weight: .semibold))
                        .foregroundColor(anyActive ? MusiKoiColors.textPrimary : MusiKoiColors.textSecondary)
                    Text(detail)
                        .font(.system(size: 10, weight: .medium, design: .monospaced))
                        .foregroundColor(MusiKoiColors.textInactive)
                        .lineLimit(1)
                }
                Spacer(minLength: 8)
                Text(badge)
                    .font(MusiKoiTypography.badgeLabel)
                    .foregroundColor(anyActive ? MusiKoiColors.textPrimary : MusiKoiColors.textSecondary)
                    .padding(.horizontal, 6)
                    .padding(.vertical, 3)
                    .background(anyActive ? MusiKoiColors.accent : MusiKoiColors.elevatedSurface)
                    .cornerRadius(4)
            }
            .padding(.horizontal, 11)
            .padding(.vertical, 8)
            .background(MusiKoiColors.surface)
            .overlay(
                RoundedRectangle(cornerRadius: 8, style: .continuous)
                    .stroke(MusiKoiColors.hairline, lineWidth: 1)
            )
            .cornerRadius(8)
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 8)
    }

    private func smallIconButton<Icon: View>(
        label: String,
        @ViewBuilder icon: () -> Icon,
        action: @escaping () -> Void
    ) -> some View {
        Button {
            MusiKoiHaptics.light()
            action()
        } label: {
            icon()
                .foregroundColor(MusiKoiColors.textSecondary)
                .frame(width: 16, height: 16)
                .frame(width: 34, height: 34)
                .background(MusiKoiColors.surface)
                .overlay(
                    RoundedRectangle(cornerRadius: 8, style: .continuous)
                        .stroke(MusiKoiColors.hairline, lineWidth: 1)
                )
                .cornerRadius(8)
        }
        .accessibilityLabel(label)
    }
}
