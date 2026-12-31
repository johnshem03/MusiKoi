import SwiftUI

struct ManualLyricsDialog: View {
    let track: Track
    let isSearching: Bool
    let onDismiss: () -> Void
    let onSearch: (_ title: String, _ artist: String, _ album: String) -> Void

    @State private var title: String
    @State private var artist: String
    @State private var album: String

    init(
        track: Track,
        isSearching: Bool,
        onDismiss: @escaping () -> Void,
        onSearch: @escaping (_ title: String, _ artist: String, _ album: String) -> Void
    ) {
        self.track = track
        self.isSearching = isSearching
        self.onDismiss = onDismiss
        self.onSearch = onSearch

        let parsed = InputSanitizer.parseTrackMetadata(track: track)
        _title = State(initialValue: parsed.title)
        _artist = State(initialValue: parsed.artist)
        _album = State(initialValue: parsed.album)
    }

    var body: some View {
        ZStack {
            MusiKoiColors.scrim
                .ignoresSafeArea()
                .onTapGesture {
                    if !isSearching { onDismiss() }
                }

            VStack(alignment: .leading, spacing: 12) {
                HStack {
                    HStack(spacing: 10) {
                        RoundedRectangle(cornerRadius: 2)
                            .fill(MusiKoiColors.accent)
                            .frame(width: 3, height: 18)
                        Text("Manual Lyrics Match")
                            .font(.system(size: 15, weight: .bold))
                            .foregroundColor(MusiKoiColors.textPrimary)
                    }
                    Spacer()
                    Text(track.formattedDuration)
                        .font(MusiKoiTypography.timestampMono)
                        .foregroundColor(MusiKoiColors.accent)
                        .padding(.horizontal, 7)
                        .padding(.vertical, 3)
                        .background(MusiKoiColors.accentSubtle)
                        .cornerRadius(5)
                }

                Text("Refine query to match synced lyrics via LRCLIB")
                    .font(MusiKoiTypography.subtitleCompact)
                    .foregroundColor(MusiKoiColors.textInactive)

                MatteField(label: "Song Title", placeholder: "Required track title", text: $title)
                MatteField(label: "Artist", placeholder: "Optional artist name", text: $artist)
                MatteField(label: "Album", placeholder: "Optional album name", text: $album)

                HStack(spacing: 10) {
                    Button {
                        onDismiss()
                    } label: {
                        Text("Cancel")
                            .font(.system(size: 13, weight: .semibold))
                            .foregroundColor(MusiKoiColors.textSecondary)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 11)
                            .background(MusiKoiColors.elevatedSurface)
                            .overlay(
                                RoundedRectangle(cornerRadius: 10, style: .continuous)
                                    .stroke(MusiKoiColors.hairline, lineWidth: 1)
                            )
                            .cornerRadius(10)
                    }
                    .disabled(isSearching)

                    let canSubmit = !title.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty && !isSearching
                    Button {
                        MusiKoiHaptics.medium()
                        onSearch(title, artist, album)
                    } label: {
                        Text(isSearching ? "Searching…" : "Fetch Lyrics")
                            .font(.system(size: 13, weight: .semibold))
                            .foregroundColor(MusiKoiColors.textPrimary)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 11)
                            .background(canSubmit ? MusiKoiColors.accent : MusiKoiColors.accent.opacity(0.45))
                            .cornerRadius(10)
                    }
                    .disabled(!canSubmit)
                }
                .padding(.top, 6)
            }
            .padding(20)
            .frame(maxWidth: 400)
            .background(MusiKoiColors.surface)
            .overlay(
                RoundedRectangle(cornerRadius: 14, style: .continuous)
                    .stroke(MusiKoiColors.hairline, lineWidth: 1)
            )
            .cornerRadius(14)
            .padding(.horizontal, 24)
        }
    }
}

private struct MatteField: View {
    let label: String
    let placeholder: String
    @Binding var text: String

    var body: some View {
        VStack(alignment: .leading, spacing: 5) {
            Text(label)
                .font(.system(size: 11, weight: .medium))
                .foregroundColor(MusiKoiColors.textSecondary)

            TextField(placeholder, text: $text)
                .font(.system(size: 13))
                .foregroundColor(MusiKoiColors.textPrimary)
                .accentColor(MusiKoiColors.accent)
                .autocorrectionDisabled()
                .padding(.horizontal, 12)
                .padding(.vertical, 10)
                .background(MusiKoiColors.canvas)
                .overlay(
                    RoundedRectangle(cornerRadius: 9, style: .continuous)
                        .stroke(MusiKoiColors.hairline, lineWidth: 1)
                )
                .cornerRadius(9)
        }
    }
}
