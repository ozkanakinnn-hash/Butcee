import Foundation

/// Müşteriye gönderilecek hazır mesajlar ve sipariş fişi (Android IntentUtils karşılığı).
enum MessageTemplate: String, CaseIterable, Identifiable {
    case received, inProduction, ready, outForDelivery, paymentReminder, delivered
    var id: String { rawValue }
    var title: String { L("msg_title_\(rawValue)") }

    static func forStatus(_ status: OrderStatus) -> MessageTemplate {
        switch status {
        case .new, .confirmed, .cancelled: return .received
        case .awaitingProduction, .inProduction: return .inProduction
        case .ready: return .ready
        case .outForDelivery: return .outForDelivery
        case .delivered: return .delivered
        }
    }
}

enum MessageService {
    /// WhatsApp için uluslararası biçim (TR varsayılan). Geçersizse nil.
    static func whatsAppPhone(_ raw: String?) -> String? {
        guard let raw else { return nil }
        let digits = raw.filter { $0.isNumber }
        if digits.count < 7 { return nil }
        if digits.hasPrefix("90") && digits.count >= 12 { return digits }
        if digits.hasPrefix("0") && digits.count == 11 { return "9" + digits }
        if digits.count == 10 && digits.hasPrefix("5") { return "90" + digits }
        return digits
    }

    static func whatsAppURL(phone: String?, text: String) -> URL? {
        guard let number = whatsAppPhone(phone) else { return nil }
        var comps = URLComponents(string: "https://wa.me/\(number)")
        comps?.queryItems = [URLQueryItem(name: "text", value: text)]
        return comps?.url
    }

    static func phoneURL(_ raw: String?) -> URL? {
        guard let raw else { return nil }
        let cleaned = raw.filter { $0.isNumber || $0 == "+" }
        return cleaned.isEmpty ? nil : URL(string: "tel:\(cleaned)")
    }

    static func message(_ template: MessageTemplate, order: Order) -> String {
        let name = order.customerName.isEmpty ? L("customer") : order.customerName
        var lines: [String] = [Lf("msg_body_\(template.rawValue)", name, order.number)]
        let items = order.productSummary.isEmpty ? L("msg_your_order") : order.productSummary
        lines.append(L("msg_items") + items)
        if let text = order.customText?.nilIfBlank {
            lines.append(L("msg_custom_text") + text)
        }
        if template != .delivered {
            lines.append(L("msg_delivery") + order.deliveryMethod.title + " • " + Fmt.dateTime(order.deliveryAt))
            if let address = order.deliveryAddress?.nilIfBlank { lines.append(L("msg_address") + address) }
        }
        if let tracking = order.trackingCode?.nilIfBlank, template == .ready || template == .outForDelivery {
            lines.append(L("msg_tracking") + tracking)
        }
        if order.remainingKurus == 0 {
            lines.append(L("msg_paid_full"))
        } else {
            lines.append(L("msg_remaining") + Fmt.tl(order.remainingKurus))
        }
        return lines.joined(separator: "\n")
    }

    static func receipt(order: Order, businessName: String) -> String {
        var out: [String] = []
        let header = businessName.nilIfBlank ?? L("app_name")
        out.append(header)
        out.append(Lf("receipt_title_fmt", order.number))
        out.append(L("receipt_customer") + (order.customerName.isEmpty ? "-" : order.customerName))
        out.append(L("receipt_status") + order.status.title)
        out.append(L("receipt_delivery") + order.deliveryMethod.title + " • " + Fmt.dateTime(order.deliveryAt))
        if let address = order.deliveryAddress?.nilIfBlank { out.append(L("msg_address") + address) }
        if let tracking = order.trackingCode?.nilIfBlank { out.append(L("receipt_tracking") + tracking) }
        out.append("")
        out.append(L("receipt_items"))
        for item in order.items.sorted(by: { $0.sortOrder < $1.sortOrder }) {
            out.append("• \(item.quantity) × \(item.productName) — \(Fmt.tl(item.lineTotalKurus))")
        }
        let personal = [
            order.designModel?.nilIfBlank.map { L("receipt_model") + $0 },
            order.productColor?.nilIfBlank.map { L("receipt_color") + $0 },
            order.dimensions?.nilIfBlank.map { L("receipt_size") + $0 },
            order.customText?.nilIfBlank.map { L("receipt_text") + $0 }
        ].compactMap { $0 }
        if !personal.isEmpty { out.append(L("receipt_personal") + personal.joined(separator: ", ")) }
        out.append("")
        out.append(L("receipt_total") + Fmt.tl(order.totalKurus))
        out.append(L("receipt_paid") + Fmt.tl(order.paidKurus))
        out.append(L("receipt_remaining") + (order.remainingKurus == 0 ? L("msg_paid_full_short") : Fmt.tl(order.remainingKurus)))
        return out.joined(separator: "\n")
    }
}
