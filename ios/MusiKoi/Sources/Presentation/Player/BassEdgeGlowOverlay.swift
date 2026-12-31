import Combine
import SwiftUI

/// Draw-phase-only perimeter lighting overlay pulsing along screen edges in sync
/// with sub-bass and kick transients while keeping the center lyrics crystal-clear.
struct BassEdgeGlowOverlay: View {
    let sampleBass: () -> BassFrame
    let isPlaying: Bool

    @StateObject private var smoother = BassGlowSmoother()

    var body: some View {
        TimelineView(.animation(minimumInterval: 1.0 / 60.0, paused: !isPlaying && smoother.isAtRest)) { timeline in
            Canvas { context, size in
                let values = smoother.step(
                    now: timeline.date.timeIntervalSinceReferenceDate,
                    isPlaying: isPlaying,
                    raw: isPlaying ? sampleBass() : .zero
                )

                let energy = values.energy
                let punch = values.punch
                let tilt = values.tilt
                let intensity = min(1, max(0, energy * 0.65 + punch * 0.55))
                guard intensity > 0.004 else { return }

                let w = size.width
                let h = size.height
                guard w > 0 && h > 0 else { return }

                let sideGlowWidth = min(w * 0.25, w * (0.045 + 0.145 * Double(energy) + 0.055 * Double(punch)))
                let topGlowHeight = h * (0.025 + 0.065 * Double(energy) + 0.025 * Double(punch))
                let bottomGlowHeight = h * (0.030 + 0.080 * Double(energy) + 0.030 * Double(punch))

                let leftBias = min(1.22, max(0.78, Double(1 - tilt * 0.22)))
                let rightBias = min(1.22, max(0.78, Double(1 + tilt * 0.22)))

                let baseAlpha = min(0.36, max(0, 0.06 + 0.28 * Double(intensity)))
                let peakAlpha = min(0.28, max(0, 0.04 + 0.22 * Double(punch)))
                let rimThickness = 1.0 + 2.0 * Double(intensity)
                let rimAlpha = min(0.85, max(0, 0.20 + 0.62 * Double(intensity)))

                // Left wash + rim
                let leftAlpha = min(0.42, baseAlpha * leftBias)
                let leftRect = CGRect(x: 0, y: 0, width: sideGlowWidth, height: h)
                context.fill(
                    Path(leftRect),
                    with: .linearGradient(
                        Gradient(stops: [
                            .init(color: MusiKoiColors.accentGlow.opacity(min(0.52, leftAlpha * 0.65 + peakAlpha * 0.45)), location: 0.0),
                            .init(color: MusiKoiColors.accent.opacity(leftAlpha), location: 0.35),
                            .init(color: .clear, location: 1.0)
                        ]),
                        startPoint: CGPoint(x: 0, y: 0),
                        endPoint: CGPoint(x: sideGlowWidth, y: 0)
                    )
                )
                context.fill(
                    Path(CGRect(x: 0, y: 0, width: rimThickness, height: h)),
                    with: .color(MusiKoiColors.accentGlow.opacity(min(0.90, rimAlpha * leftBias)))
                )

                // Right wash + rim
                let rightAlpha = min(0.42, baseAlpha * rightBias)
                let rightRect = CGRect(x: w - sideGlowWidth, y: 0, width: sideGlowWidth, height: h)
                context.fill(
                    Path(rightRect),
                    with: .linearGradient(
                        Gradient(stops: [
                            .init(color: .clear, location: 0.0),
                            .init(color: MusiKoiColors.accent.opacity(rightAlpha), location: 0.65),
                            .init(color: MusiKoiColors.accentGlow.opacity(min(0.52, rightAlpha * 0.65 + peakAlpha * 0.45)), location: 1.0)
                        ]),
                        startPoint: CGPoint(x: w - sideGlowWidth, y: 0),
                        endPoint: CGPoint(x: w, y: 0)
                    )
                )
                context.fill(
                    Path(CGRect(x: w - rimThickness, y: 0, width: rimThickness, height: h)),
                    with: .color(MusiKoiColors.accentGlow.opacity(min(0.90, rimAlpha * rightBias)))
                )

                // Top wash + rim
                let topAlpha = min(0.28, baseAlpha * 0.62)
                let topRect = CGRect(x: 0, y: 0, width: w, height: topGlowHeight)
                context.fill(
                    Path(topRect),
                    with: .linearGradient(
                        Gradient(stops: [
                            .init(color: MusiKoiColors.accentGlow.opacity(min(0.36, topAlpha + peakAlpha * 0.25)), location: 0.0),
                            .init(color: MusiKoiColors.accent.opacity(topAlpha * 0.70), location: 0.45),
                            .init(color: .clear, location: 1.0)
                        ]),
                        startPoint: CGPoint(x: 0, y: 0),
                        endPoint: CGPoint(x: 0, y: topGlowHeight)
                    )
                )
                context.fill(
                    Path(CGRect(x: 0, y: 0, width: w, height: rimThickness)),
                    with: .color(MusiKoiColors.accent.opacity(min(0.55, rimAlpha * 0.55)))
                )

                // Bottom wash + rim
                let bottomAlpha = min(0.34, baseAlpha * 0.78)
                let bottomRect = CGRect(x: 0, y: h - bottomGlowHeight, width: w, height: bottomGlowHeight)
                context.fill(
                    Path(bottomRect),
                    with: .linearGradient(
                        Gradient(stops: [
                            .init(color: .clear, location: 0.0),
                            .init(color: MusiKoiColors.accent.opacity(bottomAlpha * 0.75), location: 0.55),
                            .init(color: MusiKoiColors.accentGlow.opacity(min(0.42, bottomAlpha + peakAlpha * 0.30)), location: 1.0)
                        ]),
                        startPoint: CGPoint(x: 0, y: h - bottomGlowHeight),
                        endPoint: CGPoint(x: 0, y: h)
                    )
                )
                context.fill(
                    Path(CGRect(x: 0, y: h - rimThickness, width: w, height: rimThickness)),
                    with: .color(MusiKoiColors.accentGlow.opacity(min(0.70, rimAlpha * 0.70)))
                )

                // Focused radial kick blooms anchored along lower-mid side edges
                if punch > 0.06 {
                    let bloomRadius = min(w * 0.25, w * (0.15 + 0.10 * Double(punch)))
                    let centerY = h * 0.72
                    let bloomAlpha = min(0.36, 0.08 + 0.26 * Double(punch))

                    let leftCenter = CGPoint(x: 0, y: centerY)
                    let leftCircle = Path(ellipseIn: CGRect(
                        x: leftCenter.x - bloomRadius,
                        y: leftCenter.y - bloomRadius,
                        width: bloomRadius * 2,
                        height: bloomRadius * 2
                    ))
                    context.fill(
                        leftCircle,
                        with: .radialGradient(
                            Gradient(colors: [
                                MusiKoiColors.accentGlow.opacity(min(0.40, bloomAlpha * leftBias)),
                                MusiKoiColors.accent.opacity(min(0.20, bloomAlpha * 0.45 * leftBias)),
                                .clear
                            ]),
                            center: leftCenter,
                            startRadius: 0,
                            endRadius: bloomRadius
                        )
                    )

                    let rightCenter = CGPoint(x: w, y: centerY)
                    let rightCircle = Path(ellipseIn: CGRect(
                        x: rightCenter.x - bloomRadius,
                        y: rightCenter.y - bloomRadius,
                        width: bloomRadius * 2,
                        height: bloomRadius * 2
                    ))
                    context.fill(
                        rightCircle,
                        with: .radialGradient(
                            Gradient(colors: [
                                MusiKoiColors.accentGlow.opacity(min(0.40, bloomAlpha * rightBias)),
                                MusiKoiColors.accent.opacity(min(0.20, bloomAlpha * 0.45 * rightBias)),
                                .clear
                            ]),
                            center: rightCenter,
                            startRadius: 0,
                            endRadius: bloomRadius
                        )
                    )
                }
            }
        }
        .allowsHitTesting(false)
    }
}

private final class BassGlowSmoother: ObservableObject {
    private static let attackTau: Float = 0.028
    private static let energyDecayTau: Float = 0.220
    private static let punchDecayTau: Float = 0.170
    private static let tiltTau: Float = 0.120

    private var lastTime: TimeInterval = 0
    private var smoothEnergy: Float = 0
    private var smoothPunch: Float = 0
    private var smoothTilt: Float = 0

    var isAtRest: Bool {
        smoothEnergy == 0 && smoothPunch == 0 && smoothTilt == 0
    }

    func step(now: TimeInterval, isPlaying: Bool, raw: BassFrame) -> (energy: Float, punch: Float, tilt: Float) {
        let dt: Float
        if lastTime == 0 {
            dt = 0.016
        } else {
            dt = Float(min(0.05, max(0.001, now - lastTime)))
        }
        lastTime = now

        let targetEnergy = isPlaying ? raw.energy : 0
        let targetPunch = isPlaying ? raw.punch : 0
        let targetTilt = isPlaying ? raw.stereoTilt : 0

        let energyCoeff = 1 - expf(-dt / (targetEnergy > smoothEnergy ? Self.attackTau : Self.energyDecayTau))
        let punchCoeff = 1 - expf(-dt / (targetPunch > smoothPunch ? Self.attackTau : Self.punchDecayTau))
        let tiltCoeff = 1 - expf(-dt / Self.tiltTau)

        let nextEnergy = smoothEnergy + energyCoeff * (targetEnergy - smoothEnergy)
        let nextPunch = smoothPunch + punchCoeff * (targetPunch - smoothPunch)
        let nextTilt = smoothTilt + tiltCoeff * (targetTilt - smoothTilt)

        smoothEnergy = (!isPlaying && nextEnergy < 0.002) ? 0 : nextEnergy
        smoothPunch = (!isPlaying && nextPunch < 0.002) ? 0 : nextPunch
        smoothTilt = (!isPlaying && abs(nextTilt) < 0.002) ? 0 : nextTilt

        return (smoothEnergy, smoothPunch, smoothTilt)
    }
}
