import XCTest
import SwiftData
@testable import Isletmem

final class FormatterTests: XCTestCase {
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
}
