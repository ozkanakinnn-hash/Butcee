import SwiftUI
import SwiftData

/// Üretim panosu: siparişleri aşamalara göre gösterir, tek dokunuşla sonraki aşamaya taşır.
struct BoardView: View {
    @Environment(\.modelContext) private var context
    @Query(sort: \Order.deliveryAt) private var allOrders: [Order]
    @State private var stage: OrderStatus = .new

    private var visible: [Order] { allOrders.filter { !$0.isArchived } }
    private func orders(in status: OrderStatus) -> [Order] { visible.filter { $0.status == status } }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 12) {
                    summary
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 8) {
                            ForEach(OrderStatus.workflow, id: \.self) { s in
                                ChipButton(title: "\(s.title) (\(orders(in: s).count))", selected: s == stage) { stage = s }
                            }
                        }
                    }
                    let list = orders(in: stage)
                    if list.isEmpty {
                        EmptyStateView(symbol: "tray", title: stage.title, message: L("board_empty_\(stage.rawValue)"))
                    }
                    ForEach(list) { order in
                        BoardCard(order: order) {
                            if let next = order.status.next {
                                withAnimation { OrderService.advance(order, to: next, context: context) }
                                try? context.save()
                            }
                        }
                    }
                }
                .padding(.horizontal, 16)
                .padding(.bottom, 24)
            }
            .screenBackground()
            .navigationTitle(L("board_title"))
            .navigationDestination(for: Order.self) { OrderDetailView(order: $0) }
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    NavigationLink { CalendarView() } label: { Image(systemName: "calendar") }
                        .accessibilityLabel(L("calendar_title"))
                }
            }
        }
    }

    private var summary: some View {
        let active = visible.filter { $0.status.isActive }
        let overdue = active.filter(\.isOverdue).count
        let soon = active.filter {
            !$0.isOverdue && $0.deliveryAt.timeIntervalSinceNow < 48 * 3600
        }.count
        return HStack(spacing: 8) {
            KpiTile(label: L("orders_kpi_active"), value: "\(active.count)")
            KpiTile(label: L("orders_kpi_overdue"), value: "\(overdue)", color: overdue > 0 ? Palette.error : Palette.textPrimary)
            KpiTile(label: L("badge_approaching"), value: "\(soon)", color: soon > 0 ? Palette.warning : Palette.textPrimary)
        }
    }
}

struct BoardCard: View {
    let order: Order
    let onAdvance: () -> Void

    var body: some View {
        SoftCard {
            VStack(alignment: .leading, spacing: 8) {
                NavigationLink(value: order) {
                    VStack(alignment: .leading, spacing: 6) {
                        HStack {
                            Text(order.customerName).font(.subheadline.weight(.semibold)).foregroundStyle(Palette.textPrimary)
                            Spacer()
                            if order.isOverdue { BadgeView(text: L("badge_overdue"), kind: .error) }
                        }
                        Text("\(order.number) • \(Fmt.dateTime(order.deliveryAt))")
                            .font(.caption).foregroundStyle(Palette.textSecondary).monospacedDigit()
                        if !order.productSummary.isEmpty {
                            Text(order.productSummary).font(.footnote).foregroundStyle(Palette.textSecondary).lineLimit(2)
                        }
                        if let text = order.customText?.nilIfBlank {
                            Text(Lf("board_custom_text_fmt", text)).font(.footnote).foregroundStyle(Palette.primary).lineLimit(1)
                        }
                        if !order.checklist.isEmpty {
                            Text(Lf("board_checklist_fmt", "\(order.checklist.filter(\.isDone).count)", "\(order.checklist.count)"))
                                .font(.caption.weight(.semibold)).foregroundStyle(Palette.textSecondary)
                        }
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                }
                .buttonStyle(.plain)
                if let title = order.status.nextActionTitle {
                    SmallActionButton(title: title, systemImage: "arrow.right", action: onAdvance)
                } else if order.status == .delivered {
                    Text(L("board_delivered_done")).font(.caption.weight(.semibold)).foregroundStyle(Palette.success)
                }
            }
        }
    }
}
