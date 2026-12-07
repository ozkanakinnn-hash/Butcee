import SwiftUI
import SwiftData

@main
struct IsletmemApp: App {
    @AppStorage(AppSettings.themeKey) private var themeRaw = AppTheme.light.rawValue

    var body: some Scene {
        WindowGroup {
            ContentView()
                .preferredColorScheme((AppTheme(rawValue: themeRaw) ?? .light).colorScheme)
        }
        .modelContainer(for: [
            Customer.self, Order.self, OrderItem.self, Payment.self,
            CostEntry.self, ChecklistItem.self, StatusEvent.self, ProductTemplate.self,
            Material.self, RecipeLine.self, MaterialMovement.self
        ])
    }
}
