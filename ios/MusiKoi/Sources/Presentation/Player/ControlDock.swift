import SwiftUI

/// Bottom 20% Precision Control Dock in Matte Charcoal (#1A1A1E) with hairline border (#2A2A30).
struct ControlDock: View {
    let positionMs: Int64
    let durationMs: Int64
    let isPlaying: Bool
    let isShuffleEnabled: Bool
    let repeatMode: RepeatMode
    let isCrossfadeEnabled: Bool
    let crossfadeDurationSec: Int
    let onSeekTo: (Int64) -> Void
    let onTogglePlayPause: () -> Void
    let onSkipPrevious: () -> Void
    let onSkipNext: () -> Void
    let onToggleShuffle: () -> Void
    let onCycleRepeat: () -> Void
    let onToggleCrossfade: () -> Void
    let onLongPressCrossfade: () -> Void

    var body: some View {
        VStack(spacing: 0) {
            Rectangle()
                .fill(MusiKoiColors.hairline)
                .frame(height: 1)

            VStack(spacing: 8) {
                PrecisionSeekBar(
                    positionMs: positionMs,
                    durationMs: durationMs,
                    onSeekTo: onSeekTo
                )

                // Primary Transport Row
                HStack(spacing: 24) {
                    TactileTransportButton(label: "Previous Track", icon: { GriddyIcons.skipPrevious() }, action: onSkipPrevious)
                    TactilePlayPauseButton(isPlaying: isPlaying, action: onTogglePlayPause)
                    TactileTransportButton(label: "Next Track", icon: { GriddyIcons.skipNext() }, action: onSkipNext)
                }

                // Secondary Queue & Playback Modes
                HStack {
                    Spacer()
                    TactileModeButton(
                        label: "Shuffle",
                        isActive: isShuffleEnabled,
                        onTap: onToggleShuffle
                    ) {
                        GriddyIcons.shuffle()
                    }
                    Spacer()
                    TactileModeButton(
                        label: "Repeat",
                        isActive: repeatMode != .off,
                        badgeText: repeatMode == .one ? "1" : (repeatMode == .all ? "ALL" : nil),
                        onTap: onCycleRepeat
                    ) {
                        if repeatMode == .one {
                            GriddyIcons.repeatOne()
                        } else {
                            GriddyIcons.repeatAll()
                        }
                    }
                    Spacer()
                    TactileModeButton(
                        label: "Crossfade",
                        isActive: isCrossfadeEnabled,
                        badgeText: isCrossfadeEnabled ? "\(crossfadeDurationSec)s" : nil,
                        onTap: onToggleCrossfade,
                        onLongPress: onLongPressCrossfade
                    ) {
                        GriddyIcons.crossfade()
                    }
                    Spacer()
                }
            }
            .padding(.horizontal, 18)
            .padding(.vertical, 8)
            .frame(maxWidth: .infinity, maxHeight: .infinity)
        }
        .background(MusiKoiColors.surface)
    }
}

private struct PrecisionSeekBar: View {
    let positionMs: Int64
    let durationMs: Int64
    let onSeekTo: (Int64) -> Void

    @State private var isDragging = false
    @State private var dragProgress: Double = 0

    private var playbackProgress: Double {
        guard durationMs > 0 else { return 0 }
        return min(1, max(0, Double(positionMs) / Double(durationMs)))
    }

    private var activeProgress: Double {
        isDragging ? dragProgress : playbackProgress
    }

    private var displayedPositionMs: Int64 {
        isDragging ? Int64((dragProgress * Double(durationMs)).rounded()) : positionMs
    }

    var body: some View {
        HStack(spacing: 10) {
            Text(formatDurationMs(displayedPositionMs))
                .font(MusiKoiTypography.timestampMono)
                .foregroundColor(MusiKoiColors.textSecondary)
                .frame(minWidth: 38, alignment: .leading)

            GeometryReader { geo in
                let width = max(1, geo.size.width)
                let height = geo.size.height
                let fillWidth = width * activeProgress

                Canvas { context, size in
                    let trackHeight: CGFloat = 2.5
                    let centerY = size.height / 2.0
                    let trackRect = CGRect(x: 0, y: centerY - trackHeight / 2.0, width: size.width, height: trackHeight)
                    context.fill(
                        Path(roundedRect: trackRect, cornerRadius: trackHeight / 2.0),
                        with: .color(MusiKoiColors.hairline)
                    )

                    if fillWidth > 0 {
                        let activeRect = CGRect(x: 0, y: centerY - trackHeight / 2.0, width: fillWidth, height: trackHeight)
                        context.fill(
                            Path(roundedRect: activeRect, cornerRadius: trackHeight / 2.0),
                            with: .color(MusiKoiColors.accent)
                        )
                    }

                    let dotCenter = CGPoint(x: fillWidth, y: centerY)
                    let haloRadius: CGFloat = isDragging ? 11 : 8
                    let dotRadius: CGFloat = isDragging ? 5.5 : 4.2

                    let haloRect = CGRect(
                        x: dotCenter.x - haloRadius,
                        y: dotCenter.y - haloRadius,
                        width: haloRadius * 2,
                        height: haloRadius * 2
                    )
                    context.fill(
                        Path(ellipseIn: haloRect),
                        with: .radialGradient(
                            Gradient(colors: [MusiKoiColors.accentGlow.opacity(0.55), .clear]),
                            center: dotCenter,
                            startRadius: 0,
                            endRadius: haloRadius
                        )
                    )

                    let dotRect = CGRect(
                        x: dotCenter.x - dotRadius,
                        y: dotCenter.y - dotRadius,
                        width: dotRadius * 2,
                        height: dotRadius * 2
                    )
                    context.fill(Path(ellipseIn: dotRect), with: .color(MusiKoiColors.accentGlow))
                }
                .frame(width: width, height: height)
                .contentShape(Rectangle())
                .gesture(
                    DragGesture(minimumDistance: 0)
                        .onChanged { value in
                            guard durationMs > 0 else { return }
                            isDragging = true
                            dragProgress = min(1, max(0, Double(value.location.x / width)))
                        }
                        .onEnded { value in
                            if durationMs > 0 {
                                let ratio = min(1, max(0, Double(value.location.x / width)))
                                onSeekTo(Int64((ratio * Double(durationMs)).rounded()))
                                MusiKoiHaptics.light()
                            }
                            isDragging = false
                        }
                )
            }
            .frame(height: 22)

            Text(formatDurationMs(durationMs))
                .font(MusiKoiTypography.timestampMono)
                .foregroundColor(MusiKoiColors.textInactive)
                .frame(minWidth: 38, alignment: .trailing)
        }
    }
}
