import SwiftUI
import SwiftData

struct OrdersView: View {
    @Query(sort: \Order.deliveryAt) private var allOrders: [Order]
    @State private var search = ""
    @State private var filter: OrderFilter = .all
    @State private var showCreate = false

    private var visible: [Order] {
        allOrders.filter { !$0.isArchived && $0.status != .cancelled }
    }

    private var filtered: [Order] {
        let q = search.trimmingCharacters(in: .whitespaces).lowercased()
        return visible.filter { order in
            guard filter.matches(order) else { return false }
            if q.isEmpty { return true }
            return order.customerName.lowercased().contains(q)
                || order.number.lowercased().contains(q)
                || (order.customer?.phone ?? "").contains(q)
                || order.productSummary.lowercased().contains(q)
        }
    }

    private var active: [Order] { visible.filter { $0.status.isActive } }

    private var sections: [(String, Color, [Order])] {
        let now = Date()
        let cal = Calendar.current
        let activeList = filtered.filter { $0.status.isActive }
        let overdue = activeList.filter { $0.deliveryAt < now && !cal.isDate($0.deliveryAt, inSameDayAs: now) }
        let today = activeList.filter { cal.isDate($0.deliveryAt, inSameDayAs: now) }
        let tomorrow = activeList.filter {
            guard let t = cal.date(byAdding: .day, value: 1, to: now) else { return false }
            return cal.isDate($0.deliveryAt, inSameDayAs: t)
        }
        let upcoming = activeList.filter { order in
            !overdue.contains(where: { $0 === order }) && !today.contains(where: { $0 === order })
                && !tomorrow.contains(where: { $0 === order })
        }
        let past = filtered.filter { $0.status == .delivered }.sorted { $0.deliveryAt > $1.deliveryAt }
        return [
            (L("orders_header_overdue"), Palette.error, overdue),
            (L("orders_header_today"), Palette.textSecondary, today),
            (L("orders_header_tomorrow"), Palette.textSecondary, tomorrow),
            (L("orders_header_upcoming"), Palette.textSecondary, upcoming),
            (L("orders_header_past"), Palette.textSecondary, past)
        ].filter { !$0.2.isEmpty }
    }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 12) {
                    kpis
                    filterChips
                    if visible.isEmpty {
                        EmptyStateView(symbol: "doc.text", title: L("orders_empty_title"), message: L("orders_empty_desc"))
                        PrimaryButton(title: L("orders_create_new"), systemImage: "plus") { showCreate = true }
                    } else if filtered.isEmpty {
                        EmptyStateView(symbol: "magnifyingglass", title: L("orders_empty_search_title"), message: L("orders_empty_search_desc"))
                    } else {
                        ForEach(sections, id: \.0) { section in
                            SectionTitle(text: section.0, color: section.1)
                            ForEach(section.2) { order in
                                NavigationLink(value: order) { OrderRow(order: order) }
                                    .buttonStyle(.plain)
                            }
                        }
                    }
                }
                .padding(.horizontal, 16)
                .padding(.bottom, 24)
            }
            .screenBackground()
            .navigationTitle(L("orders_title"))
            .searchable(text: $search, prompt: L("orders_search_hint"))
            .navigationDestination(for: Order.self) { OrderDetailView(order: $0) }
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button { showCreate = true } label: { Image(systemName: "plus.circle.fill") }
                        .accessibilityLabel(L("orders_new"))
                }
            }
            .sheet(isPresented: $showCreate) { CreateOrderView() }
        }
    }

    private var kpis: some View {
        let now = Date()
        let cal = Calendar.current
        let todayCount = active.filter { cal.isDate($0.deliveryAt, inSameDayAs: now) }.count
        let overdueCount = active.filter { $0.deliveryAt < now && !cal.isDate($0.deliveryAt, inSameDayAs: now) }.count
        let receivable = active.reduce(Int64(0)) { $0 + $1.remainingKurus }
        return VStack(spacing: 8) {
            HStack(spacing: 8) {
                KpiTile(label: L("orders_kpi_active"), value: "\(active.count)")
                KpiTile(label: L("orders_kpi_today"), value: "\(todayCount)")
            }
            HStack(spacing: 8) {
                KpiTile(label: L("orders_kpi_receivable"), value: Fmt.tl(receivable),
                        color: receivable > 0 ? Palette.warning : Palette.success)
                KpiTile(label: L("orders_kpi_overdue"), value: "\(overdueCount)",
                        color: overdueCount > 0 ? Palette.error : Palette.textPrimary)
            }
        }
    }

    private var filterChips: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 8) {
                ForEach(OrderFilter.allCases) { f in
                    ChipButton(title: f.title, selected: filter == f) { filter = f }
                }
            }
        }
    }
}

struct OrderRow: View {
    let order: Order

    var body: some View {
        SoftCard {
            VStack(alignment: .leading, spacing: 8) {
                HStack(spacing: 10) {
                    InitialsAvatar(name: order.customerName)
                    VStack(alignment: .leading, spacing: 2) {
                        Text(order.customerName).font(.subheadline.weight(.semibold)).foregroundStyle(Palette.textPrimary)
                        Text("\(order.number) • \(Fmt.dateTime(order.deliveryAt))")
                            .font(.caption).foregroundStyle(Palette.textSecondary).monospacedDigit()
                    }
                    Spacer(minLength: 4)
                    BadgeView(text: order.status.title, kind: order.status.badgeKind)
                }
                if !order.productSummary.isEmpty {
                    Text(order.productSummary).font(.footnote).foregroundStyle(Palette.textSecondary).lineLimit(2)
                }
                HStack {
                    Text(Lf("orders_total_fmt", Fmt.tl(order.totalKurus)))
                        .font(.footnote.weight(.semibold)).monospacedDigit().foregroundStyle(Palette.textPrimary)
                    Spacer()
                    if order.isOverdue { BadgeView(text: L("badge_overdue"), kind: .error) }
                    if order.remainingKurus == 0 && order.totalKurus > 0 {
                        BadgeView(text: L("badge_paid"), kind: .success)
                    } else {
                        Text(Lf("orders_remaining_fmt", Fmt.tl(order.remainingKurus)))
                            .font(.footnote.weight(.semibold)).foregroundStyle(Palette.warning).monospacedDigit()
                    }
                }
            }
        }
    }
}
