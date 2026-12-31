import SwiftUI

/// Satin Matte Black & Hot Rod Red color palette mirroring Android `Color.kt`.
enum MusiKoiColors {
    static let canvas = Color(red: 0x11 / 255.0, green: 0x11 / 255.0, blue: 0x13 / 255.0)
    static let surface = Color(red: 0x1A / 255.0, green: 0x1A / 255.0, blue: 0x1E / 255.0)
    static let elevatedSurface = Color(red: 0x22 / 255.0, green: 0x22 / 255.0, blue: 0x28 / 255.0)
    static let hairline = Color(red: 0x2A / 255.0, green: 0x2A / 255.0, blue: 0x30 / 255.0)
    static let glassSidebarTint = Color(red: 0x14 / 255.0, green: 0x14 / 255.0, blue: 0x18 / 255.0).opacity(0.80)

    static let accent = Color(red: 0xD9 / 255.0, green: 0x04 / 255.0, blue: 0x29 / 255.0)
    static let accentGlow = Color(red: 0xFF / 255.0, green: 0x2A / 255.0, blue: 0x2A / 255.0)
    static let accentSubtle = Color(red: 0xD9 / 255.0, green: 0x04 / 255.0, blue: 0x29 / 255.0).opacity(0.16)

    static let textPrimary = Color(red: 0xF4 / 255.0, green: 0xF4 / 255.0, blue: 0xF6 / 255.0)
    static let textSecondary = Color(red: 0x9A / 255.0, green: 0x9A / 255.0, blue: 0xA6 / 255.0)
    static let textInactive = Color(red: 0x5A / 255.0, green: 0x5A / 255.0, blue: 0x64 / 255.0)
    static let scrim = Color.black.opacity(0.60)
}

/// Typography tokens mirroring Android `Type.kt`.
enum MusiKoiTypography {
    static let lyricActive = Font.system(size: 24, weight: .bold)
    static let lyricInactive = Font.system(size: 18, weight: .medium)
    static let timestampMono = Font.system(size: 11, weight: .medium, design: .monospaced).monospacedDigit()
    static let titleCompact = Font.system(size: 14, weight: .semibold)
    static let subtitleCompact = Font.system(size: 12, weight: .regular)
    static let badgeLabel = Font.system(size: 9, weight: .bold, design: .monospaced)
}
