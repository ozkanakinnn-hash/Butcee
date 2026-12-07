import SwiftUI
import UniformTypeIdentifiers

/// Müşteriye gönderilen "sipariş durumu" kartının verisi (tutar ve ödeme bilgisi bilerek yok).
struct StatusCardData: Transferable {
    let business: String
    let firstName: String
    let status: OrderStatus
    let number: String
    let items: [String]
    let extraCount: Int
    let deliveryText: String
    let isHandDelivery: Bool
    let tracking: String?

    init(order: Order, businessName: String) {
        business = businessName.nilIfBlank ?? L("app_name")
        firstName = order.customerName.split(separator: " ").first.map(String.init) ?? ""
        status = order.status
        number = order.number
        let sorted = order.items.sorted { $0.sortOrder < $1.sortOrder }
        items = sorted.prefix(4).map { "\($0.quantity) × \($0.productName)" }
        extraCount = max(0, sorted.count - 4)
        deliveryText = "\(Fmt.dateLong(order.deliveryAt)) · \(order.deliveryAt.formatted(date: .omitted, time: .shortened))"
        isHandDelivery = order.deliveryMethod == .hand
        tracking = order.trackingCode?.nilIfBlank
    }

    /// Kartta işaretlenecek son aşama (-1: henüz yok).
    static func reachedStep(_ status: OrderStatus) -> Int {
        switch status {
        case .new, .cancelled: return -1
        case .confirmed, .awaitingProduction: return 0
        case .inProduction: return 1
        case .ready: return 2
        case .outForDelivery: return 3
        case .delivered: return 4
        }
    }

    static var transferRepresentation: some TransferRepresentation {
        DataRepresentation(exportedContentType: .png) { card in
            try await card.pngData()
        }
    }

    @MainActor
    func pngData() throws -> Data {
        let renderer = ImageRenderer(content: StatusCardView(data: self).environment(\.colorScheme, .light))
        renderer.scale = 3
        guard let image = renderer.uiImage, let png = image.pngData() else { throw CocoaError(.fileWriteUnknown) }
        return png
    }
}

/// 360×450 pt → 3x ile 1080×1350 px (Instagram/WhatsApp dikey).
struct StatusCardView: View {
    let data: StatusCardData
    private let steps = [L("card_step_confirmed"), L("card_step_making"), L("card_step_ready"), L("card_step_on_way"), L("card_step_delivered")]

    private var accent: Color { data.status == .cancelled ? Color(red: 0.77, green: 0.27, blue: 0.21) : Color(red: 0.18, green: 0.49, blue: 0.36) }
    private var accentSoft: Color { data.status == .cancelled ? Color(red: 0.98, green: 0.89, blue: 0.88) : Color(red: 0.87, green: 0.95, blue: 0.91) }
    private let ink = Color(red: 0.13, green: 0.13, blue: 0.12)
    private let muted = Color(red: 0.43, green: 0.42, blue: 0.38)

    var body: some View {
        ZStack {
            LinearGradient(colors: [Color(red: 0.98, green: 0.96, blue: 0.93), Color(red: 0.94, green: 0.91, blue: 0.86)],
                           startPoint: .top, endPoint: .bottom)
            VStack(alignment: .leading, spacing: 0) {
                Text(data.business.uppercased()).font(.system(size: 12, weight: .bold)).foregroundStyle(accent).lineLimit(1)
                Spacer().frame(height: 22)
                if !data.firstName.isEmpty {
                    Text(Lf("card_hello_fmt", data.firstName)).font(.system(size: 15)).foregroundStyle(muted)
                    Spacer().frame(height: 6)
                }
                Text(L("card_headline_\(data.status.rawValue)")).font(.system(size: 23, weight: .bold)).foregroundStyle(ink)
                    .lineLimit(2).minimumScaleFactor(0.7)
                Text("#\(data.number)").font(.system(size: 12)).foregroundStyle(muted).padding(.top, 4)
                if data.status != .cancelled { progress.padding(.top, 22) }
                itemsBox.padding(.top, 20)
                if data.status != .cancelled && data.status != .delivered {
                    Text(data.isHandDelivery ? L("card_delivery_time") : L("card_estimated_delivery"))
                        .font(.system(size: 9, weight: .bold)).foregroundStyle(muted).padding(.top, 18)
                    Text(data.deliveryText).font(.system(size: 15, weight: .bold)).foregroundStyle(ink).padding(.top, 2)
                }
                if let tracking = data.tracking, data.status != .cancelled {
                    Text(Lf("card_tracking_fmt", tracking)).font(.system(size: 12)).foregroundStyle(muted).padding(.top, 8)
                }
                Spacer(minLength: 8)
                Text(L("card_thanks")).font(.system(size: 11)).foregroundStyle(muted)
            }
            .padding(24)
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
            .background(Color.white)
            .clipShape(RoundedRectangle(cornerRadius: 20, style: .continuous))
            .padding(24)
        }
        .frame(width: 360, height: 450)
    }

    private var progress: some View {
        let reached = StatusCardData.reachedStep(data.status)
        return HStack(alignment: .top, spacing: 0) {
            ForEach(steps.indices, id: \.self) { i in
                VStack(spacing: 6) {
                    ZStack {
                        if i > 0 {
                            Rectangle().fill(i <= reached ? accent : Color(white: 0.9)).frame(height: 3)
                                .offset(x: -26).frame(width: 52)
                        }
                        Circle().fill(i <= reached ? accent : Color(white: 0.9)).frame(width: i == reached ? 16 : 11)
                    }
                    .frame(height: 16)
                    Text(steps[i]).font(.system(size: 9, weight: i == reached ? .bold : .regular))
                        .foregroundStyle(i == reached ? accent : muted).lineLimit(1).minimumScaleFactor(0.7)
                }
                .frame(maxWidth: .infinity)
            }
        }
    }

    private var itemsBox: some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(L("card_your_order")).font(.system(size: 9, weight: .bold)).foregroundStyle(accent)
            ForEach(data.items, id: \.self) { Text($0).font(.system(size: 14)).foregroundStyle(ink).lineLimit(1) }
            if data.extraCount > 0 {
                Text(Lf("card_more_fmt", "\(data.extraCount)")).font(.system(size: 12)).foregroundStyle(muted)
            }
        }
        .padding(14)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(accentSoft)
        .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
    }
}
