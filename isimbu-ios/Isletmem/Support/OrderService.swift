import Foundation
import SwiftData

/// Sipariş iş kuralları (Android LedgerRepository karşılığı).
enum OrderService {
    private static let seqKey = "order_sequence"

    static func nextOrderNumber() -> String {
        let defaults = UserDefaults.standard
        let next = max(defaults.integer(forKey: seqKey), 1000) + 1
        defaults.set(next, forKey: seqKey)
        return "SP-\(next)"
    }

    static func advance(_ order: Order, to status: OrderStatus, context: ModelContext) {
        guard order.status != status else { return }
        let event = StatusEvent(from: order.status, to: status)
        event.order = order
        context.insert(event)
        let wasCancelled = order.status == .cancelled
        order.status = status
        order.updatedAt = Date()
        if status == .cancelled {
            MaterialService.revert(orderNumber: order.number, context: context)
        } else if wasCancelled {
            MaterialService.sync(order: order, context: context)
        }
        if status == .delivered || status == .cancelled {
            ReminderService.cancel(order: order)
        }
    }

    static func addPayment(_ order: Order, amount: Int64, method: PaymentMethod, note: String?, context: ModelContext) {
        let payment = Payment(amountKurus: amount, method: method, note: note)
        payment.order = order
        context.insert(payment)
        order.updatedAt = Date()
    }

    static func setArchived(_ order: Order, _ archived: Bool) {
        order.isArchived = archived
        order.updatedAt = Date()
        if archived { ReminderService.cancel(order: order) } else { ReminderService.schedule(order: order) }
    }

    static func addChecklistItem(_ order: Order, title: String, context: ModelContext) {
        let clean = title.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !clean.isEmpty else { return }
        let next = (order.checklist.map(\.sortOrder).max() ?? -1) + 1
        let item = ChecklistItem(title: clean, sortOrder: next)
        item.order = order
        context.insert(item)
        order.updatedAt = Date()
    }

    static let checklistPresetKeys = ["checklist_preset_1", "checklist_preset_2", "checklist_preset_3", "checklist_preset_4"]

    static func addChecklistPreset(_ order: Order, context: ModelContext) {
        for key in checklistPresetKeys { addChecklistItem(order, title: L(key), context: context) }
    }

    static func addCost(_ order: Order, category: CostCategory, amount: Int64, note: String?, context: ModelContext) {
        let cost = CostEntry(category: category, amountKurus: amount, note: note)
        cost.order = order
        context.insert(cost)
        order.updatedAt = Date()
    }

    static func delete(_ order: Order, context: ModelContext) {
        ReminderService.cancel(order: order)
        MaterialService.revert(orderNumber: order.number, context: context)
        context.delete(order)
    }

    /// Müşteriyi telefona göre bulur; yoksa oluşturur.
    static func findOrCreateCustomer(name: String, phone: String, context: ModelContext) -> Customer {
        let cleanName = name.trimmingCharacters(in: .whitespacesAndNewlines)
        let digits = phone.filter { $0.isNumber }
        if let all = try? context.fetch(FetchDescriptor<Customer>()) {
            if !digits.isEmpty, let match = all.first(where: { $0.normalizedPhone == digits }) { return match }
            if let match = all.first(where: { $0.name.caseInsensitiveCompare(cleanName) == .orderedSame && digits.isEmpty }) {
                return match
            }
        }
        let customer = Customer(name: cleanName, phone: phone.isEmpty ? nil : phone)
        context.insert(customer)
        return customer
    }
}

enum OrderFilter: String, CaseIterable, Identifiable {
    case all, newConfirmed, inProduction, ready, outForDelivery
    var id: String { rawValue }
    var title: String { L("filter_\(rawValue)") }

    func matches(_ order: Order) -> Bool {
        switch self {
        case .all: return true
        case .newConfirmed: return order.status == .new || order.status == .confirmed
        case .inProduction: return order.status.isInProductionStage
        case .ready: return order.status == .ready
        case .outForDelivery: return order.status == .outForDelivery
        }
    }
}
