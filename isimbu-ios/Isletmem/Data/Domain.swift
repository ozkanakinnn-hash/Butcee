import Foundation

func L(_ key: String) -> String {
    AppCurrency.label(NSLocalizedString(key, comment: ""))
}

func Lf(_ key: String, _ args: CVarArg...) -> String {
    AppCurrency.label(String(format: NSLocalizedString(key, comment: ""), arguments: args))
}

enum OrderStatus: String, CaseIterable, Codable {
    case new, confirmed, awaitingProduction, inProduction, ready, outForDelivery, delivered, cancelled

    static let workflow: [OrderStatus] = [.new, .confirmed, .awaitingProduction, .inProduction, .ready, .outForDelivery, .delivered]

    var title: String { L("status_\(rawValue)") }

    var step: Int {
        switch self {
        case .new: return 1
        case .confirmed: return 2
        case .awaitingProduction: return 3
        case .inProduction: return 4
        case .ready: return 5
        case .outForDelivery: return 6
        case .delivered: return 7
        case .cancelled: return 0
        }
    }

    var isActive: Bool { self != .delivered && self != .cancelled }
    var isInProductionStage: Bool { self == .awaitingProduction || self == .inProduction }

    var next: OrderStatus? {
        switch self {
        case .new: return .confirmed
        case .confirmed: return .awaitingProduction
        case .awaitingProduction: return .inProduction
        case .inProduction: return .ready
        case .ready: return .outForDelivery
        case .outForDelivery: return .delivered
        case .delivered, .cancelled: return nil
        }
    }

    var nextActionTitle: String? {
        next == nil ? nil : L("status_action_\(rawValue)")
    }
}

enum PaymentMethod: String, CaseIterable, Codable {
    case cash, transfer, card, deposit, other
    var title: String { L("payment_\(rawValue)") }
}

enum CostCategory: String, CaseIterable, Codable {
    case rawMaterial, supplies, labor, packaging, shipping, other
    var title: String { L("cost_\(rawValue)") }
    var isDirectProduction: Bool {
        switch self {
        case .rawMaterial, .supplies, .labor, .packaging: return true
        case .shipping, .other: return false
        }
    }
}

enum DeliveryMethod: String, CaseIterable, Codable {
    case hand, courier, cargo
    var title: String { L("delivery_\(rawValue)") }
}

enum MaterialMovementType: String, CaseIterable, Codable {
    case purchase, loss, returned, adjustment, sale
    var title: String { L("mmove_\(rawValue)") }
    static let manual: [MaterialMovementType] = [.purchase, .loss, .returned, .adjustment]
}
