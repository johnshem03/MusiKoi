import SwiftUI

struct FreeFormSongList: View {
    let tracks: [Track]
    let currentTrackId: String?
    let onSelectTrack: (Track) -> Void

    var body: some View {
        if tracks.isEmpty {
            VStack(spacing: 8) {
                GriddyIcons.musicNote()
                    .foregroundColor(MusiKoiColors.textInactive)
                    .frame(width: 28, height: 28)
                Text("No tracks found")
                    .font(MusiKoiTypography.titleCompact)
                    .foregroundColor(MusiKoiColors.textSecondary)
                Text("Add audio files in Files → On My iPhone → MusiKoi or tap + Folder")
                    .font(MusiKoiTypography.subtitleCompact)
                    .foregroundColor(MusiKoiColors.textInactive)
                    .multilineTextAlignment(.center)
                    .padding(.horizontal, 24)
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
        } else {
            ScrollView(showsIndicators: false) {
                LazyVStack(spacing: 6) {
                    ForEach(tracks) { track in
                        let isCurrent = track.id == currentTrackId
                        TrackRowView(track: track, isCurrent: isCurrent) {
                            MusiKoiHaptics.light()
                            onSelectTrack(track)
                        }
                    }
                }
                .padding(.horizontal, 14)
                .padding(.vertical, 6)
            }
        }
    }
}

struct TrackRowView: View {
    let track: Track
    let isCurrent: Bool
    let onTap: () -> Void

    var body: some View {
        Button(action: onTap) {
            HStack(spacing: 10) {
                if isCurrent {
                    RoundedRectangle(cornerRadius: 2)
                        .fill(MusiKoiColors.accent)
                        .frame(width: 3, height: 30)
                } else {
                    Spacer().frame(width: 3)
                }

                VStack(alignment: .leading, spacing: 2) {
                    Text(track.title)
                        .font(MusiKoiTypography.titleCompact)
                        .foregroundColor(isCurrent ? MusiKoiColors.textPrimary : MusiKoiColors.textPrimary.opacity(0.88))
                        .lineLimit(1)

                    Text("\(track.artist) · \(track.folderName)")
                        .font(MusiKoiTypography.subtitleCompact)
                        .foregroundColor(isCurrent ? MusiKoiColors.textSecondary : MusiKoiColors.textInactive)
                        .lineLimit(1)
                }

                Spacer(minLength: 6)

                Text(track.formattedDuration)
                    .font(MusiKoiTypography.timestampMono)
                    .foregroundColor(isCurrent ? MusiKoiColors.accent : MusiKoiColors.textInactive)
                    .padding(.horizontal, 6)
                    .padding(.vertical, 3)
                    .background(isCurrent ? MusiKoiColors.accentSubtle : MusiKoiColors.elevatedSurface)
                    .cornerRadius(5)
            }
            .padding(.horizontal, 10)
            .padding(.vertical, 9)
            .background(isCurrent ? MusiKoiColors.surface : MusiKoiColors.canvas.opacity(0.45))
            .overlay(
                RoundedRectangle(cornerRadius: 10, style: .continuous)
                    .stroke(isCurrent ? MusiKoiColors.accent.opacity(0.45) : MusiKoiColors.hairline.opacity(0.65), lineWidth: 1)
            )
            .cornerRadius(10)
        }
        .buttonStyle(TactilePressStyle())
    }
}
