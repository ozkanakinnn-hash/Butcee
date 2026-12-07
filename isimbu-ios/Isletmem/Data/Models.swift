import Foundation
import SwiftData

@Model
final class Customer {
    var name: String = ""
    var phone: String?
    var address: String?
    var notes: String?
    var createdAt: Date = Date()
    @Relationship(deleteRule: .nullify, inverse: \Order.customer)
    var orders: [Order] = []

    init(name: String, phone: String? = nil, address: String? = nil, notes: String? = nil) {
        self.name = name
        self.phone = phone
        self.address = address
        self.notes = notes
        self.createdAt = Date()
    }

    var normalizedPhone: String? {
        guard let phone else { return nil }
        let digits = phone.filter { $0.isNumber }
        return digits.isEmpty ? nil : digits
    }
}

@Model
final class Order {
    var number: String = ""
    var statusRaw: String = OrderStatus.new.rawValue
    var deliveryAt: Date = Date()
    var reminderEnabled: Bool = false
    var notes: String?
    var isArchived: Bool = false
    var createdAt: Date = Date()
    var updatedAt: Date = Date()
    var productColor: String?
    var dimensions: String?
    var designModel: String?
    var customText: String?
    var specialRequests: String?
    var productionNotes: String?
    var deliveryMethodRaw: String = DeliveryMethod.hand.rawValue
    var deliveryAddress: String?
    var trackingCode: String?
    var customer: Customer?

    @Relationship(deleteRule: .cascade, inverse: \OrderItem.order)
    var items: [OrderItem] = []
    @Relationship(deleteRule: .cascade, inverse: \Payment.order)
    var payments: [Payment] = []
    @Relationship(deleteRule: .cascade, inverse: \CostEntry.order)
    var costs: [CostEntry] = []
    @Relationship(deleteRule: .cascade, inverse: \ChecklistItem.order)
    var checklist: [ChecklistItem] = []
    @Relationship(deleteRule: .cascade, inverse: \StatusEvent.order)
    var history: [StatusEvent] = []

    init(number: String, deliveryAt: Date) {
        self.number = number
        self.deliveryAt = deliveryAt
        self.createdAt = Date()
        self.updatedAt = Date()
    }

    var status: OrderStatus {
        get { OrderStatus(rawValue: statusRaw) ?? .new }
        set { statusRaw = newValue.rawValue }
    }

    var deliveryMethod: DeliveryMethod {
        get { DeliveryMethod(rawValue: deliveryMethodRaw) ?? .hand }
        set { deliveryMethodRaw = newValue.rawValue }
    }

    var customerName: String { customer?.name ?? "" }
    var totalKurus: Int64 { items.reduce(0) { $0 + $1.lineTotalKurus } }
    var paidKurus: Int64 { payments.reduce(0) { $0 + $1.amountKurus } }
    var remainingKurus: Int64 { max(0, totalKurus - paidKurus) }
    var overpaidKurus: Int64 { max(0, paidKurus - totalKurus) }
    var costKurus: Int64 { costs.reduce(0) { $0 + $1.amountKurus } }
    var directCostKurus: Int64 { costs.filter { $0.category.isDirectProduction }.reduce(0) { $0 + $1.amountKurus } }

    var productSummary: String {
        items.sorted { $0.sortOrder < $1.sortOrder }
            .map { "\($0.quantity)x \($0.productName)" }
            .joined(separator: ", ")
    }

    var isOverdue: Bool { status.isActive && deliveryAt < Date() }
}

@Model
final class OrderItem {
    var productName: String = ""
    var quantity: Int = 1
    var unitPriceKurus: Int64 = 0
    var sortOrder: Int = 0
    var order: Order?

    init(productName: String, quantity: Int, unitPriceKurus: Int64, sortOrder: Int = 0) {
        self.productName = productName
        self.quantity = quantity
        self.unitPriceKurus = unitPriceKurus
        self.sortOrder = sortOrder
    }

    var lineTotalKurus: Int64 { Int64(quantity) * unitPriceKurus }
}

@Model
final class Payment {
    var amountKurus: Int64 = 0
    var date: Date = Date()
    var methodRaw: String = PaymentMethod.cash.rawValue
    var note: String?
    var order: Order?

    init(amountKurus: Int64, date: Date = Date(), method: PaymentMethod = .cash, note: String? = nil) {
        self.amountKurus = amountKurus
        self.date = date
        self.methodRaw = method.rawValue
        self.note = note
    }

    var method: PaymentMethod { PaymentMethod(rawValue: methodRaw) ?? .cash }
}

@Model
final class CostEntry {
    var categoryRaw: String = CostCategory.rawMaterial.rawValue
    var note: String?
    var amountKurus: Int64 = 0
    var createdAt: Date = Date()
    var order: Order?

    init(category: CostCategory, amountKurus: Int64, note: String? = nil) {
        self.categoryRaw = category.rawValue
        self.amountKurus = amountKurus
        self.note = note
    }

    var category: CostCategory { CostCategory(rawValue: categoryRaw) ?? .other }
}

@Model
final class ChecklistItem {
    var title: String = ""
    var isDone: Bool = false
    var sortOrder: Int = 0
    var order: Order?

    init(title: String, sortOrder: Int = 0) {
        self.title = title
        self.sortOrder = sortOrder
    }
}

@Model
final class StatusEvent {
    var fromRaw: String?
    var toRaw: String = OrderStatus.new.rawValue
    var changedAt: Date = Date()
    var order: Order?

    init(from: OrderStatus?, to: OrderStatus) {
        self.fromRaw = from?.rawValue
        self.toRaw = to.rawValue
        self.changedAt = Date()
    }

    var to: OrderStatus { OrderStatus(rawValue: toRaw) ?? .new }
}

@Model
final class ProductTemplate {
    var name: String = ""
    var defaultPriceKurus: Int64 = 0
    var createdAt: Date = Date()
    /// Reçeteden hesaplanan 1 adet malzeme maliyeti (reçete yoksa 0).
    var unitCostKurus: Int64 = 0
    @Relationship(deleteRule: .cascade, inverse: \RecipeLine.template)
    var recipe: [RecipeLine] = []

    init(name: String, defaultPriceKurus: Int64) {
        self.name = name
        self.defaultPriceKurus = defaultPriceKurus
    }
}

/// Hammadde (un, şeker, kutu…). Stok ondalıklı tutulur (kg, lt…).
@Model
final class Material {
    var name: String = ""
    var unit: String = "adet"
    var stock: Double = 0
    var lowThreshold: Double?
    var unitCostKurus: Int64 = 0
    var createdAt: Date = Date()
    @Relationship(deleteRule: .cascade, inverse: \RecipeLine.material)
    var recipeLines: [RecipeLine] = []
    @Relationship(deleteRule: .cascade, inverse: \MaterialMovement.material)
    var movements: [MaterialMovement] = []

    init(name: String, unit: String, stock: Double = 0, lowThreshold: Double? = nil, unitCostKurus: Int64 = 0) {
        self.name = name
        self.unit = unit
        self.stock = stock
        self.lowThreshold = lowThreshold
        self.unitCostKurus = unitCostKurus
        self.createdAt = Date()
    }

    var isLowStock: Bool {
        if stock <= 0 { return true }
        guard let lowThreshold else { return false }
        return stock <= lowThreshold
    }
}

/// Ürünün 1 adedi için kullanılan malzeme miktarı.
@Model
final class RecipeLine {
    var quantity: Double = 0
    var template: ProductTemplate?
    var material: Material?

    init(quantity: Double) {
        self.quantity = quantity
    }
}

/// Malzeme stok hareketi. Satış hareketleri sipariş numarasıyla bağlanır (düzenle/iptal geri alır).
@Model
final class MaterialMovement {
    var typeRaw: String = MaterialMovementType.adjustment.rawValue
    var delta: Double = 0
    var unitCostKurus: Int64 = 0
    var note: String?
    var orderNumber: String?
    var createdAt: Date = Date()
    var material: Material?

    init(type: MaterialMovementType, delta: Double, unitCostKurus: Int64 = 0, note: String? = nil, orderNumber: String? = nil) {
        self.typeRaw = type.rawValue
        self.delta = delta
        self.unitCostKurus = unitCostKurus
        self.note = note
        self.orderNumber = orderNumber
        self.createdAt = Date()
    }

    var type: MaterialMovementType { MaterialMovementType(rawValue: typeRaw) ?? .adjustment }
}
