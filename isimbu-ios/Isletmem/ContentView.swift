import SwiftUI

struct ContentView: View {
    var body: some View {
        TabView {
            OrdersView()
                .tabItem { Label(L("tab_orders"), systemImage: "doc.text") }
            BoardView()
                .tabItem { Label(L("tab_board"), systemImage: "rectangle.3.group") }
            CustomersView()
                .tabItem { Label(L("tab_customers"), systemImage: "person.2") }
            SummaryView()
                .tabItem { Label(L("tab_summary"), systemImage: "chart.bar") }
            SettingsView()
                .tabItem { Label(L("tab_settings"), systemImage: "gearshape") }
        }
        .tint(Palette.primary)
    }
}
