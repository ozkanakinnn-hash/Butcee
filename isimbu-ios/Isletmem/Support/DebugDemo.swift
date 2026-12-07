import Foundation
import SwiftData
import SwiftUI

/// Mağaza ekran görüntüleri için başlatma bayrakları. Yalnızca DEBUG derlemede etkin; yayın sürümünde hep kapalı.
/// Örnek: `-debug_demo YES -debug_screen calendar`
enum DebugFlags {
    static var demo: Bool {
        #if DEBUG
        return UserDefaults.standard.bool(forKey: "debug_demo")
        #else
        return false
        #endif
    }

    static var screen: String? {
        #if DEBUG
        return UserDefaults.standard.string(forKey: "debug_screen")
        #else
        return nil
        #endif
    }

    /// Örnek müşteri mesajı (ayrıştırıcı Türkçe mesaj biçimini tanır).
    static let sampleMessage = """
    [08.12.2026 10:14] Zeynep Kaya: Merhaba, cumartesi saat 14:00'e 2 adet doğum günü pastası ve 12 adet kurabiye istiyorum
    [08.12.2026 10:15] Zeynep Kaya: Tel: 0532 418 27 90
    [08.12.2026 10:15] Zeynep Kaya: Adres: Moda Mah. Gül Sok. No: 7 Kadıköy
    """
}

#if DEBUG
/// Ekran görüntüleri için örnek işletme verisi (kişisel veri değildir; uydurma adlar).
enum DemoData {
    static func seedIfNeeded(context: ModelContext) {
        guard DebugFlags.demo else { return }
        let existing = (try? context.fetchCount(FetchDescriptor<Order>())) ?? 0
        guard existing == 0 else { return }
        let en = Locale.preferredLanguages.first?.hasPrefix("en") == true
        func t(_ tr: String, _ e: String) -> String { en ? e : tr }

        UserDefaults.standard.set(t("Tatlı Atölye", "Sweet Studio"), forKey: AppSettings.businessNameKey)
        UserDefaults.standard.set(4, forKey: AppSettings.dailyCapacityKey)

        // Malzemeler ve reçeteler
        let flour = Material(name: t("Un", "Flour"), unit: "kg", stock: 1.5, lowThreshold: 3, unitCostKurus: 3_500)
        let sugar = Material(name: t("Şeker", "Sugar"), unit: "kg", stock: 6, lowThreshold: 2, unitCostKurus: 4_200)
        let butter = Material(name: t("Tereyağı", "Butter"), unit: "kg", stock: 0.8, lowThreshold: 1, unitCostKurus: 42_000)
        let cocoa = Material(name: t("Kakao", "Cocoa"), unit: "kg", stock: 2.4, lowThreshold: 0.5, unitCostKurus: 38_000)
        let box = Material(name: t("Pasta kutusu", "Cake box"), unit: "adet", stock: 0, lowThreshold: 10, unitCostKurus: 1_800)
        let eggs = Material(name: t("Yumurta", "Eggs"), unit: "adet", stock: 60, lowThreshold: 20, unitCostKurus: 450)
        for m in [flour, sugar, butter, cocoa, box, eggs] { context.insert(m) }

        let cake = ProductTemplate(name: t("Doğum günü pastası", "Birthday cake"), defaultPriceKurus: 120_000)
        let cookie = ProductTemplate(name: t("Kurabiye", "Cookie"), defaultPriceKurus: 2_500)
        let brownie = ProductTemplate(name: "Brownie", defaultPriceKurus: 9_000)
        for p in [cake, cookie, brownie] { context.insert(p) }
        if en {
            // Mesaj tanıma Türkçe ürün adlarını şablonla eşleştirir; İngilizce görüntüde fiyatların dolması için
            context.insert(ProductTemplate(name: "Doğum günü pastası", defaultPriceKurus: 120_000))
            context.insert(ProductTemplate(name: "Kurabiye", defaultPriceKurus: 2_500))
        }
        MaterialService.saveRecipe(cake, lines: [(flour, 0.4), (sugar, 0.3), (butter, 0.25), (eggs, 6), (box, 1)], context: context)
        MaterialService.saveRecipe(cookie, lines: [(flour, 0.03), (sugar, 0.015), (butter, 0.02)], context: context)
        MaterialService.saveRecipe(brownie, lines: [(flour, 0.05), (cocoa, 0.03), (butter, 0.04), (eggs, 1)], context: context)

        // Siparişler: kapasite 4 → bazı günler dolu/dolmak üzere
        let cal = Calendar.current
        let today = cal.startOfDay(for: Date())
        let people: [(String, String)] = [
            ("Elif Şahin", "0532 111 22 33"), ("Mert Aydın", "0541 222 33 44"), ("Selin Kurt", "0555 333 44 55"),
            ("Burak Çelik", "0533 444 55 66"), ("Deniz Arslan", "0542 555 66 77"), ("Ece Yıldız", "0536 666 77 88"),
            ("Can Öztürk", "0538 777 88 99"), ("Ayla Demir", "0530 888 99 00")
        ]
        let plan: [(Int, Int, OrderStatus, Int, [(ProductTemplate, Int)], Int64)] = [
            (0, 11, .ready, 0, [(cake, 1)], 120_000),
            (0, 15, .outForDelivery, 1, [(brownie, 12)], 50_000),
            (0, 17, .inProduction, 2, [(cookie, 40)], 0),
            (0, 19, .inProduction, 3, [(cake, 1), (cookie, 20)], 80_000),
            (1, 12, .inProduction, 4, [(cake, 2)], 100_000),
            (1, 16, .awaitingProduction, 5, [(brownie, 24)], 0),
            (1, 18, .confirmed, 6, [(cookie, 30)], 25_000),
            (2, 13, .confirmed, 7, [(cake, 1)], 50_000),
            (2, 14, .new, 0, [(brownie, 6), (cookie, 10)], 0),
            (2, 15, .new, 1, [(cake, 1)], 0),
            (2, 17, .confirmed, 2, [(cookie, 50)], 40_000),
            (3, 12, .new, 3, [(cake, 3)], 150_000),
            (3, 16, .confirmed, 4, [(brownie, 10)], 0),
            (3, 18, .new, 5, [(cookie, 25)], 0),
            (5, 14, .new, 6, [(cake, 1)], 60_000),
            (-1, 15, .delivered, 7, [(cake, 1), (brownie, 8)], 192_000),
            (-2, 13, .delivered, 1, [(cookie, 60)], 150_000)
        ]
        var customers: [Customer] = []
        for (name, phone) in people {
            let c = Customer(name: name, phone: phone)
            context.insert(c)
            customers.append(c)
        }
        for (index, p) in plan.enumerated() {
            let day = cal.date(byAdding: .day, value: p.0, to: today) ?? today
            var at = cal.date(bySettingHour: p.1, minute: index % 2 == 0 ? 0 : 30, second: 0, of: day) ?? day
            if p.0 == 0 {
                // Bugünkü siparişler hep ileri saatte olsun (görüntü hangi saatte alınırsa alınsın "Gecikti" görünmesin)
                let hourStart = cal.dateInterval(of: .hour, for: Date())?.start ?? Date()
                at = cal.date(byAdding: .minute, value: 90 + index * 90, to: hourStart) ?? at
            }
            let order = Order(number: "SP-\(1041 + index)", deliveryAt: at)
            context.insert(order)
            order.customer = customers[p.3]
            order.status = p.2
            if index % 3 == 0 { order.deliveryMethod = .courier; order.deliveryAddress = "Moda Mah. Gül Sok. No: 7 Kadıköy" }
            if index == 1 { order.deliveryMethod = .cargo; order.trackingCode = "YK48213977" }
            if index == 0 { order.customText = t("İyi ki doğdun Elif!", "Happy birthday Elif!"); order.productColor = t("Pembe", "Pink") }
            for (k, item) in p.4.enumerated() {
                let it = OrderItem(productName: item.0.name, quantity: item.1, unitPriceKurus: item.0.defaultPriceKurus, sortOrder: k)
                context.insert(it)
                it.order = order
            }
            if p.5 > 0 { OrderService.addPayment(order, amount: p.5, method: .deposit, note: nil, context: context) }
            OrderService.addCost(order, category: .rawMaterial,
                                 amount: p.4.reduce(Int64(0)) { $0 + Int64($1.1) * $1.0.unitCostKurus }, note: nil, context: context)
            let e = StatusEvent(from: nil, to: p.2)
            context.insert(e)
            e.order = order
        }
        try? context.save()
    }
}

/// `-debug_screen <ad>`: ekran görüntüsü için doğrudan açılan ekran.
/// paywall · create_import · calendar · materials · recipe · statuscard · detail · board · orders · summary
struct DebugScreenView: View {
    let screen: String
    @Query(sort: \Order.number) private var orders: [Order]
    @Query(sort: \ProductTemplate.name) private var templates: [ProductTemplate]
    @AppStorage(AppSettings.businessNameKey) private var business = ""

    var body: some View {
        switch screen {
        case "create_import":
            CreateOrderView(demoMessage: DebugFlags.sampleMessage)
        case "calendar":
            NavigationStack { CalendarView() }
        case "materials":
            NavigationStack { MaterialsView() }
        case "recipe":
            if let t = templates.first(where: { $0.recipe.count >= 5 }) { RecipeSheet(template: t) } else { Color.clear }
        case "statuscard":
            if let o = orders.first { statusCard(o) } else { Color.clear }
        case "detail":
            if let o = orders.first { NavigationStack { OrderDetailView(order: o) } } else { Color.clear }
        case "paywall":
            PaywallView()
        case "board":
            ContentView(tab: 1, routed: true)
        case "summary":
            ContentView(tab: 3, routed: true)
        default:
            ContentView(tab: 0, routed: true)
        }
    }

    private func statusCard(_ order: Order) -> some View {
        NavigationStack {
            VStack(spacing: 18) {
                Text(L("status_card_share")).font(.headline).foregroundStyle(Palette.textSecondary)
                StatusCardView(data: StatusCardData(order: order, businessName: business))
                    .clipShape(RoundedRectangle(cornerRadius: 24, style: .continuous))
                    .shadow(color: .black.opacity(0.12), radius: 18, y: 8)
                Spacer()
            }
            .padding(.top, 24)
            .frame(maxWidth: .infinity)
            .screenBackground()
            .navigationTitle("#\(order.number)")
            .navigationBarTitleDisplayMode(.inline)
        }
    }
}
#endif
