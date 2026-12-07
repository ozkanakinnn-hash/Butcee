import XCTest
import SwiftData
@testable import Isletmem

final class FormatterTests: XCTestCase {
    override func setUp() { AppCurrency.override = AppCurrency.byCode("TRY") }
    override func tearDown() { AppCurrency.override = nil }

    func testDollarFormatAndParse() {
        AppCurrency.override = AppCurrency.byCode("USD")
        XCTAssertEqual(Fmt.tl(125_000), "$1,250")
        XCTAssertEqual(Fmt.tl(-125_050), "-$1,250.50")
        XCTAssertEqual(Fmt.parseTl("1,250.50"), 125_050)
        XCTAssertEqual(Fmt.parseTl("1,250"), 125_000)
        XCTAssertEqual(Fmt.parseTl("12,5"), 1_250)
        XCTAssertEqual(Fmt.plain(125_050), "1250.50")
        XCTAssertEqual(L("create_unit_price").contains("$"), true)
        AppCurrency.override = AppCurrency.byCode("CHF")
        XCTAssertEqual(Fmt.tl(125_050), "CHF 1,250.50")
        AppCurrency.override = AppCurrency.byCode("EUR")
        XCTAssertEqual(Fmt.tl(125_050), "1.250,50 €")
    }

    func testParseTl() {
        XCTAssertEqual(Fmt.parseTl("1250"), 125_000)
        XCTAssertEqual(Fmt.parseTl("1.250,50"), 125_050)
        XCTAssertEqual(Fmt.parseTl("12,5"), 1_250)
        XCTAssertEqual(Fmt.parseTl("12.5"), 1_250)
        XCTAssertEqual(Fmt.parseTl(" 99 ₺"), 9_900)
        XCTAssertEqual(Fmt.parseTl(""), 0)
        XCTAssertNil(Fmt.parseTl("-5"))
        XCTAssertNil(Fmt.parseTl("abc"))
    }

    func testPlainRoundTrip() {
        for kurus: Int64 in [0, 5, 100, 125_050, 99_999_999] {
            XCTAssertEqual(Fmt.parseTl(Fmt.plain(kurus)), kurus)
        }
    }

    func testTlFormat() {
        XCTAssertEqual(Fmt.tl(125_000), "1.250 ₺")
        XCTAssertEqual(Fmt.tl(125_050), "1.250,50 ₺")
    }

    func testWhatsAppPhone() {
        XCTAssertEqual(MessageService.whatsAppPhone("0532 123 45 67"), "905321234567")
        XCTAssertEqual(MessageService.whatsAppPhone("532 123 45 67"), "905321234567")
        XCTAssertEqual(MessageService.whatsAppPhone("+90 532 123 45 67"), "905321234567")
        XCTAssertNil(MessageService.whatsAppPhone("123"))
        XCTAssertNil(MessageService.whatsAppPhone(nil))
    }

    func testStatusWorkflow() {
        var status = OrderStatus.new
        var steps = 0
        while let next = status.next { status = next; steps += 1 }
        XCTAssertEqual(status, .delivered)
        XCTAssertEqual(steps, OrderStatus.workflow.count - 1)
        XCTAssertNil(OrderStatus.cancelled.next)
    }

    func testCsvEscape() {
        XCTAssertEqual(CsvExport.escape("=SUM(A1)"), "'=SUM(A1)")
        XCTAssertEqual(CsvExport.escape("a;b"), "\"a;b\"")
        XCTAssertEqual(CsvExport.escape("say \"hi\";"), "\"say \"\"hi\"\";\"")
    }
}

@MainActor
final class DataTests: XCTestCase {
    private func makeContext() throws -> ModelContext {
        let config = ModelConfiguration(isStoredInMemoryOnly: true)
        let container = try ModelContainer(
            for: Customer.self, Order.self, OrderItem.self, Payment.self,
            CostEntry.self, ChecklistItem.self, StatusEvent.self, ProductTemplate.self,
            Material.self, RecipeLine.self, MaterialMovement.self,
            configurations: config)
        return ModelContext(container)
    }

    private func sampleOrder(_ context: ModelContext) -> Order {
        let customer = OrderService.findOrCreateCustomer(name: "Ayşe Yılmaz", phone: "0532 111 22 33", context: context)
        let order = Order(number: "SP-2001", deliveryAt: Date().addingTimeInterval(86400))
        context.insert(order)
        order.customer = customer
        let item = OrderItem(productName: "Pasta", quantity: 2, unitPriceKurus: 50_000)
        context.insert(item)
        item.order = order
        OrderService.addPayment(order, amount: 30_000, method: .deposit, note: nil, context: context)
        OrderService.addCost(order, category: .rawMaterial, amount: 20_000, note: nil, context: context)
        OrderService.addCost(order, category: .shipping, amount: 5_000, note: nil, context: context)
        return order
    }

    func testTotals() throws {
        let context = try makeContext()
        let order = sampleOrder(context)
        try context.save()
        XCTAssertEqual(order.totalKurus, 100_000)
        XCTAssertEqual(order.paidKurus, 30_000)
        XCTAssertEqual(order.remainingKurus, 70_000)
        XCTAssertEqual(order.costKurus, 25_000)
        XCTAssertEqual(order.directCostKurus, 20_000)
    }

    func testCustomerMatchedByPhone() throws {
        let context = try makeContext()
        let a = OrderService.findOrCreateCustomer(name: "Ayşe", phone: "05321112233", context: context)
        try context.save()
        let b = OrderService.findOrCreateCustomer(name: "Ayşe Y.", phone: "0532 111 22 33", context: context)
        XCTAssertEqual(a.persistentModelID, b.persistentModelID)
    }

    func testAdvanceRecordsHistory() throws {
        let context = try makeContext()
        let order = sampleOrder(context)
        OrderService.advance(order, to: .confirmed, context: context)
        try context.save()
        XCTAssertEqual(order.status, .confirmed)
        XCTAssertEqual(order.history.count, 1)
    }

    func testBackupRoundTrip() throws {
        let source = try makeContext()
        let order = sampleOrder(source)
        order.customText = "İyi ki doğdun"
        OrderService.addChecklistPreset(order, context: source)
        source.insert(ProductTemplate(name: "Kurabiye", defaultPriceKurus: 1_500))
        try source.save()
        let data = try BackupService.export(context: source)

        let target = try makeContext()
        try BackupService.restore(data, context: target)
        let orders = try target.fetch(FetchDescriptor<Order>())
        XCTAssertEqual(orders.count, 1)
        let restored = try XCTUnwrap(orders.first)
        XCTAssertEqual(restored.number, "SP-2001")
        XCTAssertEqual(restored.customerName, "Ayşe Yılmaz")
        XCTAssertEqual(restored.totalKurus, 100_000)
        XCTAssertEqual(restored.paidKurus, 30_000)
        XCTAssertEqual(restored.costKurus, 25_000)
        XCTAssertEqual(restored.checklist.count, OrderService.checklistPresetKeys.count)
        XCTAssertEqual(restored.customText, "İyi ki doğdun")
        XCTAssertEqual(try target.fetch(FetchDescriptor<ProductTemplate>()).count, 1)
    }

    func testSummaryStats() throws {
        let context = try makeContext()
        let order = sampleOrder(context)
        try context.save()
        let stats = SummaryStats(orders: [order], period: .month)
        XCTAssertEqual(stats.orderCount, 1)
        XCTAssertEqual(stats.sales, 100_000)
        XCTAssertEqual(stats.collected, 30_000)
        XCTAssertEqual(stats.netProfit, 75_000)
        XCTAssertEqual(stats.receivable, 70_000)
    }

    func testMessageContainsOrderNumber() throws {
        let context = try makeContext()
        let order = sampleOrder(context)
        try context.save()
        let text = MessageService.message(.ready, order: order)
        XCTAssertTrue(text.contains("SP-2001"))
        XCTAssertTrue(MessageService.receipt(order: order, businessName: "Atölye").hasPrefix("Atölye"))
    }

    func testRecipeConsumesMaterialsAndRevertsOnCancel() throws {
        let context = try makeContext()
        let flour = Material(name: "Un", unit: "kg", stock: 10, lowThreshold: 1, unitCostKurus: 4_000)
        let cocoa = Material(name: "Kakao", unit: "kg", stock: 2, unitCostKurus: 30_000)
        context.insert(flour); context.insert(cocoa)
        let brownie = ProductTemplate(name: "Brownie", defaultPriceKurus: 20_000)
        context.insert(brownie)
        MaterialService.saveRecipe(brownie, lines: [(flour, 0.5), (cocoa, 0.1)], context: context)
        try context.save()
        XCTAssertEqual(brownie.unitCostKurus, 5_000)

        let order = Order(number: "SP-3001", deliveryAt: Date().addingTimeInterval(86400))
        context.insert(order)
        let item = OrderItem(productName: "brownie", quantity: 4, unitPriceKurus: 20_000)
        context.insert(item)
        item.order = order
        MaterialService.consume(orderNumber: order.number, items: [("brownie", 4)], context: context)
        try context.save()
        XCTAssertEqual(flour.stock, 8, accuracy: 1e-9)
        XCTAssertEqual(cocoa.stock, 1.6, accuracy: 1e-9)

        OrderService.advance(order, to: .cancelled, context: context)
        try context.save()
        XCTAssertEqual(flour.stock, 10, accuracy: 1e-9)
        XCTAssertEqual(cocoa.stock, 2, accuracy: 1e-9)

        MaterialService.record(flour, type: .purchase, quantity: 5, unitCostKurus: 6_000, context: context)
        XCTAssertEqual(flour.stock, 15, accuracy: 1e-9)
        XCTAssertEqual(brownie.unitCostKurus, 6_000)
    }

    func testCapacityPlanner() throws {
        XCTAssertEqual(CapacityPlanner.level(count: 3, capacity: 0), .none)
        XCTAssertEqual(CapacityPlanner.level(count: 0, capacity: 1), .ok)
        XCTAssertEqual(CapacityPlanner.level(count: 1, capacity: 1), .full)
        XCTAssertEqual(CapacityPlanner.level(count: 4, capacity: 5), .near)
        XCTAssertEqual(CapacityPlanner.level(count: 2, capacity: 10), .ok)

        let context = try makeContext()
        let cal = Calendar.current
        let today = cal.startOfDay(for: Date())
        let d1 = cal.date(byAdding: .hour, value: 36, to: today)!
        let d2 = cal.date(byAdding: .day, value: 1, to: d1)!
        for (i, d) in [d1, d1, d2, d2].enumerated() {
            context.insert(Order(number: "C-\(i)", deliveryAt: d))
        }
        let cancelled = Order(number: "C-9", deliveryAt: d2)
        cancelled.status = .cancelled
        context.insert(cancelled)
        try context.save()
        let orders = try context.fetch(FetchDescriptor<Order>())
        let load = try XCTUnwrap(CapacityPlanner.dayLoad(orders, day: d1, capacity: 2))
        XCTAssertEqual(load.count, 2)
        XCTAssertEqual(load.next, cal.date(byAdding: .day, value: 2, to: cal.startOfDay(for: d1)))
        XCTAssertNil(CapacityPlanner.dayLoad(orders, day: d1, capacity: 0))
    }
}

final class MessageParserTests: XCTestCase {
    /// 7 Aralık 2026 Pazartesi 10:00
    private let now: Date = {
        var c = DateComponents(); c.year = 2026; c.month = 12; c.day = 7; c.hour = 10
        return Calendar.current.date(from: c)!
    }()

    private func day(_ y: Int, _ m: Int, _ d: Int) -> Date {
        var c = DateComponents(); c.year = y; c.month = m; c.day = d
        return Calendar.current.date(from: c)!
    }

    func testGenericItemNameStopsAtFillerWords() {
        let r = OrderMessageParser.parse("12 adet kurabiye istiyorum\nTel: 0532 418 27 90", templateNames: [], now: now)
        XCTAssertEqual(r.items.map(\.name), ["Kurabiye"])
        XCTAssertEqual(r.items.first?.quantity, 12)
    }

    func testWhatsAppExport() {
        let msg = """
        [07.12.2026 14:32] Ayşe Yılmaz: Merhaba, cumartesi saat 15:30 için 2 adet çikolatalı pasta istiyorum
        [07.12.2026 14:33] Ayşe Yılmaz: bir de kurabiye x3 olsun
        [07.12.2026 14:33] Ayşe Yılmaz: Tel: 0532 123 45 67
        """
        let r = OrderMessageParser.parse(msg, templateNames: ["Çikolatalı Pasta", "Kurabiye", "Brownie"], now: now)
        XCTAssertEqual(r.customerName, "Ayşe Yılmaz")
        XCTAssertEqual(r.phone, "05321234567")
        XCTAssertEqual(r.date, day(2026, 12, 12))
        XCTAssertEqual(r.hour, 15)
        XCTAssertEqual(r.minute, 30)
        XCTAssertEqual(r.items.first { $0.name == "Çikolatalı Pasta" }?.quantity, 2)
        XCTAssertEqual(r.items.first { $0.name == "Kurabiye" }?.quantity, 3)
    }

    func testLabelsMonthDateAndGenericItems() {
        let msg = """
        Ad Soyad: Mehmet Demir
        Telefon: +90 555 987 65 43
        Adres: Atatürk Mah. Gül Sok. No: 5 Kadıköy
        24 aralık teslim, 3 kutu lokum ve iki adet kupa
        """
        let r = OrderMessageParser.parse(msg, templateNames: ["Kupa"], now: now)
        XCTAssertEqual(r.customerName, "Mehmet Demir")
        XCTAssertEqual(r.phone, "05559876543")
        XCTAssertEqual(r.address, "Atatürk Mah. Gül Sok. No: 5 Kadıköy")
        XCTAssertEqual(r.date, day(2026, 12, 24))
        XCTAssertEqual(r.items.first { $0.templateName != nil }?.quantity, 2)
        XCTAssertTrue(r.items.contains { $0.templateName == nil && $0.name.hasPrefix("Lokum") && $0.quantity == 3 })
    }

    func testRelativeDates() {
        XCTAssertEqual(OrderMessageParser.parse("yarın alabilir miyim", templateNames: [], now: now).date, day(2026, 12, 8))
        XCTAssertEqual(OrderMessageParser.parse("öbür gün olur", templateNames: [], now: now).date, day(2026, 12, 9))
        XCTAssertEqual(OrderMessageParser.parse("5.1 de lazım", templateNames: [], now: now).date, day(2027, 1, 5))
        XCTAssertEqual(OrderMessageParser.parse("pazartesi", templateNames: [], now: now).date, day(2026, 12, 14))
        XCTAssertTrue(OrderMessageParser.parse("Merhaba, nasılsınız?", templateNames: ["Pasta"], now: now).isEmpty)
    }
}

final class ProGateTests: XCTestCase {
    func testEarlyUserGetsOneMonthGift() {
        let now = Date(timeIntervalSince1970: 1_800_000_000)
        let until = ProStore.giftDecision(hasData: true, now: now)
        XCTAssertNotNil(until)
        let days = Calendar.current.dateComponents([.day], from: now, to: until!).day
        XCTAssertEqual(days, 30)
    }

    func testFreshInstallGetsNoGift() {
        XCTAssertNil(ProStore.giftDecision(hasData: false, now: Date()))
    }

    @MainActor func testFreeLimits() {
        let store = ProStore.shared
        guard !store.isPro else { return }
        XCTAssertTrue(store.canAddOrder(activeCount: 14))
        XCTAssertFalse(store.canAddOrder(activeCount: 15))
        XCTAssertTrue(store.canAddTemplate(count: 2))
        XCTAssertFalse(store.canAddTemplate(count: 3))
    }
}
