import SwiftUI

enum AppTheme: String, CaseIterable, Identifiable {
    case system, light, dark
    var id: String { rawValue }
    var title: String { L("theme_\(rawValue)") }
    var colorScheme: ColorScheme? {
        switch self {
        case .system: return nil
        case .light: return .light
        case .dark: return .dark
        }
    }
}

enum AppSettings {
    static let themeKey = "app_theme"
    static let businessNameKey = "business_name"
    static let defaultReminderKey = "default_reminder"
}
