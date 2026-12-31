import SwiftUI

struct AudioSettingsSheet: View {
    let isCrossfadeEnabled: Bool
    let crossfadeDurationSec: Int
    let isAutomixEnabled: Bool
    let onToggleCrossfade: () -> Void
    let onCrossfadeDurationChange: (Int) -> Void
    let onToggleAutomix: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            Capsule()
                .fill(MusiKoiColors.hairline)
                .frame(width: 36, height: 4)
                .frame(maxWidth: .infinity)
                .padding(.top, 10)

            HStack(spacing: 10) {
                RoundedRectangle(cornerRadius: 2)
                    .fill(MusiKoiColors.accent)
                    .frame(width: 3, height: 18)
                Text("Crossfade & Automix")
                    .font(.system(size: 16, weight: .bold))
                    .foregroundColor(MusiKoiColors.textPrimary)
            }

            SettingsToggleCard(
                title: "Equal-Power Crossfade",
                subtitle: "Smooth cos/sin transition prevents mid-fade volume dips",
                isOn: isCrossfadeEnabled,
                onToggle: onToggleCrossfade
            )

            VStack(alignment: .leading, spacing: 10) {
                HStack {
                    Text("Crossfade Duration")
                        .font(MusiKoiTypography.titleCompact)
                        .foregroundColor(MusiKoiColors.textPrimary)
                    Spacer()
                    Text("\(crossfadeDurationSec)s")
                        .font(.system(size: 12, weight: .semibold, design: .monospaced))
                        .foregroundColor(isCrossfadeEnabled ? MusiKoiColors.accent : MusiKoiColors.textInactive)
                        .padding(.horizontal, 8)
                        .padding(.vertical, 3)
                        .background(isCrossfadeEnabled ? MusiKoiColors.accentSubtle : MusiKoiColors.elevatedSurface)
                        .cornerRadius(5)
                }

                Slider(
                    value: Binding(
                        get: { Double(crossfadeDurationSec) },
                        set: { onCrossfadeDurationChange(Int($0.rounded())) }
                    ),
                    in: 1...12,
                    step: 1
                )
                .accentColor(MusiKoiColors.accent)
                .disabled(!isCrossfadeEnabled)
                .opacity(isCrossfadeEnabled ? 1.0 : 0.45)
            }
            .padding(14)
            .background(MusiKoiColors.canvas)
            .overlay(
                RoundedRectangle(cornerRadius: 10, style: .continuous)
                    .stroke(MusiKoiColors.hairline, lineWidth: 1)
            )
            .cornerRadius(10)

            SettingsToggleCard(
                title: "Automix Silence Trim",
                subtitle: "Triggers next deck early when tail RMS drops below -45 dBFS",
                isOn: isAutomixEnabled,
                onToggle: onToggleAutomix
            )

            Spacer(minLength: 8)
        }
        .padding(.horizontal, 20)
        .padding(.bottom, 20)
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
        .background(MusiKoiColors.surface.ignoresSafeArea())
    }
}

private struct SettingsToggleCard: View {
    let title: String
    let subtitle: String
    let isOn: Bool
    let onToggle: () -> Void

    var body: some View {
        HStack(spacing: 12) {
            VStack(alignment: .leading, spacing: 2) {
                Text(title)
                    .font(MusiKoiTypography.titleCompact)
                    .foregroundColor(MusiKoiColors.textPrimary)
                Text(subtitle)
                    .font(MusiKoiTypography.subtitleCompact)
                    .foregroundColor(MusiKoiColors.textInactive)
                    .fixedSize(horizontal: false, vertical: true)
            }
            Spacer(minLength: 4)
            Toggle("", isOn: Binding(
                get: { isOn },
                set: { _ in onToggle() }
            ))
            .labelsHidden()
            .toggleStyle(SwitchToggleStyle(tint: MusiKoiColors.accent))
        }
        .padding(14)
        .background(MusiKoiColors.canvas)
        .overlay(
            RoundedRectangle(cornerRadius: 10, style: .continuous)
                .stroke(MusiKoiColors.hairline, lineWidth: 1)
        )
        .cornerRadius(10)
    }
}
