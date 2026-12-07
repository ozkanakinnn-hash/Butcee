import SwiftUI

/// Android sürümündeki "Okyanus" paletinin iOS karşılığı. Koyu temada saf siyah zemin.
enum Palette {
    static let primary = Color(light: 0x0F766E, dark: 0x2DD4BF)
    static let primaryLight = Color(light: 0x14A39A, dark: 0x5EEAD4)
    static let primarySoft = Color(light: 0xDDF3F0, dark: 0x0B2B28)
    static let background = Color(light: 0xF4F7F7, dark: 0x000000)
    static let surface = Color(light: 0xFFFFFF, dark: 0x0C1011)
    static let surfaceSecondary = Color(light: 0xEBF1F1, dark: 0x151B1D)
    static let textPrimary = Color(light: 0x0D1B1E, dark: 0xF1F5F6)
    static let textSecondary = Color(light: 0x586A6F, dark: 0x9BAAAF)
    static let border = Color(light: 0xE1E9EA, dark: 0x1D2629)
    static let success = Color(light: 0x15803D, dark: 0x4ADE80)
    static let warning = Color(light: 0xB45309, dark: 0xFBBF24)
    static let error = Color(light: 0xC62828, dark: 0xF87171)
}

extension Color {
    init(light: UInt32, dark: UInt32) {
        self.init(UIColor { trait in
            let hex = trait.userInterfaceStyle == .dark ? dark : light
            return UIColor(
                red: CGFloat((hex >> 16) & 0xFF) / 255,
                green: CGFloat((hex >> 8) & 0xFF) / 255,
                blue: CGFloat(hex & 0xFF) / 255,
                alpha: 1
            )
        })
    }
}

struct SoftCard<Content: View>: View {
    @ViewBuilder var content: () -> Content
    var body: some View {
        content()
            .padding(16)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(Palette.surface)
            .clipShape(RoundedRectangle(cornerRadius: 24, style: .continuous))
            .overlay(
                RoundedRectangle(cornerRadius: 24, style: .continuous)
                    .stroke(Palette.border, lineWidth: 0.75)
            )
    }
}
