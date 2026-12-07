import SwiftUI
import SwiftData

/// Aylık teslimat takvimi ve seçili günün planı.
struct CalendarView: View {
    @Query(sort: \Order.deliveryAt) private var allOrders: [Order]
    @State private var month = Calendar.current.date(from: Calendar.current.dateComponents([.year, .month], from: Date())) ?? Date()
    @State private var selected = Calendar.current.startOfDay(for: Date())
    @State private var showCreate = false
    @AppStorage(AppSettings.dailyCapacityKey) private var dailyCapacity = 0

    private let cal = Calendar.current
    private var orders: [Order] { allOrders.filter { !$0.isArchived && $0.status != .cancelled } }

    private func orders(on day: Date) -> [Order] { orders.filter { cal.isDate($0.deliveryAt, inSameDayAs: day) } }

    private var days: [Date?] {
        guard let range = cal.range(of: .day, in: .month, for: month) else { return [] }
        let weekday = cal.component(.weekday, from: month)
        let leading = (weekday - cal.firstWeekday + 7) % 7
        let dates = range.compactMap { cal.date(byAdding: .day, value: $0 - 1, to: month) }
        return Array(repeating: nil, count: leading) + dates
    }

    var body: some View {
        ScrollView {
            VStack(spacing: 14) {
                SoftCard {
                    VStack(spacing: 10) {
                        HStack {
                            Button { shift(-1) } label: { Image(systemName: "chevron.left") }
                                .accessibilityLabel(L("cd_prev_month"))
                            Spacer()
                            Text(Fmt.monthYear(month).capitalized).font(.headline)
                            Spacer()
                            Button { shift(1) } label: { Image(systemName: "chevron.right") }
                                .accessibilityLabel(L("cd_next_month"))
                        }
                        let symbols = reorderedWeekdaySymbols()
                        LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 4), count: 7), spacing: 6) {
                            // Aynı ızgarada iki ForEach: kimlikler çakışmasın (hafta günü 0…6, gün "d0…")
                            ForEach(symbols.indices, id: \.self) { i in
                                Text(symbols[i]).font(.caption2.weight(.semibold)).foregroundStyle(Palette.textSecondary)
                            }
                            ForEach(days.indices.map { "d\($0)" }, id: \.self) { key in
                                let i = Int(key.dropFirst()) ?? 0
                                if let day = days[i] { dayCell(day) } else { Color.clear.frame(height: 40) }
                            }
                        }
                        HStack(spacing: 14) {
                            legend(Palette.warning, L("calendar_legend_pending"))
                            legend(Palette.success, L("calendar_legend_ready"))
                        }
                        .font(.caption)
                        if dailyCapacity > 0 {
                            HStack(spacing: 14) {
                                capacityLegend(Palette.error, L("calendar_legend_full"))
                                capacityLegend(Palette.warning, L("calendar_legend_near"))
                            }
                            .font(.caption)
                        }
                    }
                }
                let list = orders(on: selected)
                SectionTitle(text: Lf("calendar_day_header_fmt", Fmt.dateLong(selected), "\(list.count)"))
                if list.isEmpty {
                    EmptyStateView(symbol: "calendar", title: L("calendar_empty_title"), message: L("calendar_empty_desc"))
                }
                ForEach(list) { o in
                    NavigationLink(value: o) { OrderRow(order: o) }.buttonStyle(.plain)
                }
                PrimaryButton(title: L("calendar_add_order_today"), systemImage: "plus") { showCreate = true }
            }
            .padding(16)
        }
        .screenBackground()
        .navigationTitle(L("calendar_title"))
        .navigationBarTitleDisplayMode(.inline)
        .sheet(isPresented: $showCreate) { CreateOrderView(presetDate: selected) }
    }

    private func shift(_ value: Int) {
        if let m = cal.date(byAdding: .month, value: value, to: month) { month = m }
    }

    private func reorderedWeekdaySymbols() -> [String] {
        let s = cal.veryShortStandaloneWeekdaySymbols
        let first = cal.firstWeekday - 1
        return Array(s[first...] + s[..<first])
    }

    private func legend(_ color: Color, _ text: String) -> some View {
        HStack(spacing: 4) {
            Circle().fill(color).frame(width: 7, height: 7)
            Text(text).foregroundStyle(Palette.textSecondary)
        }
    }

    private func capacityLegend(_ color: Color, _ text: String) -> some View {
        HStack(spacing: 4) {
            RoundedRectangle(cornerRadius: 3).stroke(color, lineWidth: 1.5).frame(width: 10, height: 10)
            Text(text).foregroundStyle(Palette.textSecondary)
        }
    }

    private func dayCell(_ day: Date) -> some View {
        let list = orders(on: day)
        let isSelected = cal.isDate(day, inSameDayAs: selected)
        let isToday = cal.isDateInToday(day)
        let pending = list.contains { $0.status.step <= OrderStatus.inProduction.step }
        let ready = list.contains { $0.status == .ready || $0.status == .outForDelivery || $0.status == .delivered }
        return Button { selected = cal.startOfDay(for: day) } label: {
            VStack(spacing: 3) {
                Text("\(cal.component(.day, from: day))")
                    .font(.subheadline.weight(isToday ? .bold : .regular))
                    .foregroundStyle(isSelected ? Color.white : Palette.textPrimary)
                HStack(spacing: 2) {
                    if pending { Circle().fill(isSelected ? Color.white : Palette.warning).frame(width: 5, height: 5) }
                    if ready { Circle().fill(isSelected ? Color.white : Palette.success).frame(width: 5, height: 5) }
                }
                .frame(height: 5)
            }
            .frame(maxWidth: .infinity, minHeight: 40)
            .background(isSelected ? Palette.primary : (isToday ? Palette.primarySoft : Color.clear))
            .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
            .overlay {
                let level = CapacityPlanner.level(count: list.count, capacity: dailyCapacity)
                if !isSelected && (level == .full || level == .near) {
                    RoundedRectangle(cornerRadius: 10, style: .continuous)
                        .stroke(level == .full ? Palette.error : Palette.warning, lineWidth: 1.5)
                }
            }
        }
        .buttonStyle(.plain)
    }
}
