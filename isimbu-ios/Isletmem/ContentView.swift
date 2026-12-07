import SwiftUI

struct ContentView: View {
    @Environment(\.modelContext) private var context
    @State var tab = 0
    /// DEBUG ekran yönlendirmesinden açıldıysa tekrar yönlendirme (sonsuz döngü olmasın).
    var routed = false

    var body: some View {
        root.task {
            ProStore.shared.start()
            ProStore.shared.initGate(context: context)
        }
    }

    @ViewBuilder private var root: some View {
        #if DEBUG
        if !routed, let screen = DebugFlags.screen {
            DebugScreenView(screen: screen)
                .onAppear { DemoData.seedIfNeeded(context: context) }
        } else {
            tabs.onAppear { DemoData.seedIfNeeded(context: context) }
        }
        #else
        tabs
        #endif
    }

    private var tabs: some View {
        TabView(selection: $tab) {
            OrdersView()
                .tabItem { Label(L("tab_orders"), systemImage: "doc.text") }.tag(0)
            BoardView()
                .tabItem { Label(L("tab_board"), systemImage: "rectangle.3.group") }.tag(1)
            CustomersView()
                .tabItem { Label(L("tab_customers"), systemImage: "person.2") }.tag(2)
            SummaryView()
                .tabItem { Label(L("tab_summary"), systemImage: "chart.bar") }.tag(3)
            SettingsView()
                .tabItem { Label(L("tab_settings"), systemImage: "gearshape") }.tag(4)
        }
        .tint(Palette.primary)
    }
}
