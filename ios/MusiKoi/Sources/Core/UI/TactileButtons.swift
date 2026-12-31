import SwiftUI
import UIKit

enum MusiKoiHaptics {
    static func light() {
        let generator = UIImpactFeedbackGenerator(style: .light)
        generator.impactOccurred()
    }

    static func medium() {
        let generator = UIImpactFeedbackGenerator(style: .medium)
        generator.impactOccurred()
    }
}

struct TactilePressStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .scaleEffect(configuration.isPressed ? 0.92 : 1.0)
            .brightness(configuration.isPressed ? -0.05 : 0)
            .animation(.spring(response: 0.16, dampingFraction: 0.72), value: configuration.isPressed)
    }
}

struct TactilePlayPauseButton: View {
    let isPlaying: Bool
    let action: () -> Void

    var body: some View {
        Button {
            MusiKoiHaptics.medium()
            action()
        } label: {
            ZStack {
                Circle()
                    .fill(
                        RadialGradient(
                            colors: [
                                MusiKoiColors.accentGlow.opacity(isPlaying ? 0.42 : 0.24),
                                Color.clear
                            ],
                            center: .center,
                            startRadius: 10,
                            endRadius: 36
                        )
                    )
                    .frame(width: 66, height: 66)

                Circle()
                    .fill(
                        LinearGradient(
                            colors: [MusiKoiColors.accentGlow, MusiKoiColors.accent],
                            startPoint: .topLeading,
                            endPoint: .bottomTrailing
                        )
                    )
                    .frame(width: 52, height: 52)
                    .overlay(
                        Circle()
                            .stroke(MusiKoiColors.accentGlow.opacity(0.65), lineWidth: 1)
                    )

                Group {
                    if isPlaying {
                        GriddyIcons.pause()
                    } else {
                        GriddyIcons.play()
                            .offset(x: 1.5)
                    }
                }
                .foregroundColor(MusiKoiColors.textPrimary)
                .frame(width: 22, height: 22)
            }
        }
        .buttonStyle(TactilePressStyle())
        .accessibilityLabel(isPlaying ? "Pause" : "Play")
    }
}

struct TactileTransportButton<Icon: View>: View {
    let label: String
    let icon: Icon
    let action: () -> Void

    init(label: String, @ViewBuilder icon: () -> Icon, action: @escaping () -> Void) {
        self.label = label
        self.icon = icon()
        self.action = action
    }

    var body: some View {
        Button {
            MusiKoiHaptics.light()
            action()
        } label: {
            ZStack {
                RoundedRectangle(cornerRadius: 12, style: .continuous)
                    .fill(MusiKoiColors.elevatedSurface)
                    .overlay(
                        RoundedRectangle(cornerRadius: 12, style: .continuous)
                            .stroke(MusiKoiColors.hairline, lineWidth: 1)
                    )
                icon
                    .foregroundColor(MusiKoiColors.textPrimary)
                    .frame(width: 20, height: 20)
            }
            .frame(width: 44, height: 40)
        }
        .buttonStyle(TactilePressStyle())
        .accessibilityLabel(label)
    }
}

struct TactileModeButton<Icon: View>: View {
    let label: String
    let isActive: Bool
    var badgeText: String? = nil
    let icon: Icon
    let onTap: () -> Void
    var onLongPress: (() -> Void)? = nil

    @State private var isPressed = false

    init(
        label: String,
        isActive: Bool,
        badgeText: String? = nil,
        onTap: @escaping () -> Void,
        onLongPress: (() -> Void)? = nil,
        @ViewBuilder icon: () -> Icon
    ) {
        self.label = label
        self.isActive = isActive
        self.badgeText = badgeText
        self.onTap = onTap
        self.onLongPress = onLongPress
        self.icon = icon()
    }

    var body: some View {
        ZStack(alignment: .topTrailing) {
            ZStack {
                RoundedRectangle(cornerRadius: 10, style: .continuous)
                    .fill(isActive ? MusiKoiColors.accentSubtle : Color.clear)
                    .overlay(
                        RoundedRectangle(cornerRadius: 10, style: .continuous)
                            .stroke(isActive ? MusiKoiColors.accent.opacity(0.7) : Color.clear, lineWidth: 1)
                    )

                icon
                    .foregroundColor(isActive ? MusiKoiColors.accent : MusiKoiColors.textInactive)
                    .frame(width: 18, height: 18)
            }
            .frame(width: 48, height: 34)

            if let badgeText = badgeText {
                Text(badgeText)
                    .font(MusiKoiTypography.badgeLabel)
                    .foregroundColor(MusiKoiColors.textPrimary)
                    .padding(.horizontal, 4)
                    .padding(.vertical, 1.5)
                    .background(MusiKoiColors.accent)
                    .cornerRadius(4)
                    .offset(x: 4, y: -4)
            }
        }
        .scaleEffect(isPressed ? 0.90 : 1.0)
        .animation(.spring(response: 0.15, dampingFraction: 0.72), value: isPressed)
        .contentShape(Rectangle())
        .onTapGesture {
            MusiKoiHaptics.light()
            onTap()
        }
        .onLongPressGesture(minimumDuration: 0.45, pressing: { pressing in
            isPressed = pressing
        }, perform: {
            if let onLongPress = onLongPress {
                MusiKoiHaptics.medium()
                onLongPress()
            }
        })
        .accessibilityLabel(label)
    }
}
