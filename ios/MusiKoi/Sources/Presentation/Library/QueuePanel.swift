import SwiftUI

struct QueuePanel: View {
    let queue: [Track]
    let currentTrackId: String?
    let onSelectTrack: (Track) -> Void

    var body: some View {
        if queue.isEmpty {
            VStack(spacing: 8) {
                GriddyIcons.queue()
                    .foregroundColor(MusiKoiColors.textInactive)
                    .frame(width: 28, height: 28)
                Text("Queue is empty")
                    .font(MusiKoiTypography.titleCompact)
                    .foregroundColor(MusiKoiColors.textSecondary)
                Text("Select a track from Library to populate Up Next")
                    .font(MusiKoiTypography.subtitleCompact)
                    .foregroundColor(MusiKoiColors.textInactive)
                    .multilineTextAlignment(.center)
                    .padding(.horizontal, 24)
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
        } else {
            ScrollView(showsIndicators: false) {
                LazyVStack(spacing: 6) {
                    ForEach(Array(queue.enumerated()), id: \.element.id) { index, track in
                        let isCurrent = track.id == currentTrackId
                        Button {
                            MusiKoiHaptics.light()
                            onSelectTrack(track)
                        } label: {
                            HStack(spacing: 10) {
                                Text(String(format: "%02d", index + 1))
                                    .font(MusiKoiTypography.timestampMono)
                                    .foregroundColor(isCurrent ? MusiKoiColors.accent : MusiKoiColors.textInactive)
                                    .frame(width: 22, alignment: .leading)

                                VStack(alignment: .leading, spacing: 2) {
                                    Text(track.title)
                                        .font(MusiKoiTypography.titleCompact)
                                        .foregroundColor(isCurrent ? MusiKoiColors.textPrimary : MusiKoiColors.textPrimary.opacity(0.88))
                                        .lineLimit(1)
                                    Text(track.artist)
                                        .font(MusiKoiTypography.subtitleCompact)
                                        .foregroundColor(MusiKoiColors.textInactive)
                                        .lineLimit(1)
                                }
                                Spacer(minLength: 6)
                                Text(track.formattedDuration)
                                    .font(MusiKoiTypography.timestampMono)
                                    .foregroundColor(isCurrent ? MusiKoiColors.accent : MusiKoiColors.textInactive)
                            }
                            .padding(.horizontal, 12)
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
                .padding(.horizontal, 14)
                .padding(.vertical, 6)
            }
        }
    }
}
