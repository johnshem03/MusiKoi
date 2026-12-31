import SwiftUI

/// Mandatory uKoi branding footer styling "uKoi" in Hot Rod Red (#D90429) with dynamic year.
struct UkoiFooter: View {
    private var currentYear: Int {
        Calendar.current.component(.year, from: Date())
    }

    var body: some View {
        VStack(spacing: 0) {
            Rectangle()
                .fill(MusiKoiColors.hairline)
                .frame(height: 1)

            VStack(spacing: 3) {
                (Text("Engineered by ")
                    .foregroundColor(MusiKoiColors.textSecondary)
                    .fontWeight(.regular)
                + Text("uKoi")
                    .foregroundColor(MusiKoiColors.accent)
                    .fontWeight(.bold))
                .font(.system(size: 12))

                Text("All Rights Reserved \(String(currentYear))")
                    .font(.system(size: 10, weight: .medium, design: .monospaced))
                    .foregroundColor(MusiKoiColors.textInactive)
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 14)
            .frame(maxWidth: .infinity)
        }
    }
}
