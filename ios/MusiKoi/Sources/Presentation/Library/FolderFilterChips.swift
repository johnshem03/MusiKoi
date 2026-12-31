import SwiftUI

struct FolderFilterChips: View {
    let folders: [String]
    let selectedFolder: String
    let onSelectFolder: (String) -> Void

    var body: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 8) {
                ForEach(folders, id: \.self) { folder in
                    let isSelected = folder == selectedFolder
                    Button {
                        MusiKoiHaptics.light()
                        onSelectFolder(folder)
                    } label: {
                        Text(folder)
                            .font(.system(size: 12, weight: isSelected ? .semibold : .medium))
                            .foregroundColor(isSelected ? MusiKoiColors.textPrimary : MusiKoiColors.textSecondary)
                            .padding(.horizontal, 12)
                            .padding(.vertical, 6)
                            .background(isSelected ? MusiKoiColors.accent : MusiKoiColors.surface)
                            .overlay(
                                RoundedRectangle(cornerRadius: 8, style: .continuous)
                                    .stroke(isSelected ? MusiKoiColors.accentGlow.opacity(0.65) : MusiKoiColors.hairline, lineWidth: 1)
                            )
                            .cornerRadius(8)
                    }
                    .buttonStyle(TactilePressStyle())
                }
            }
            .padding(.horizontal, 16)
        }
    }
}
