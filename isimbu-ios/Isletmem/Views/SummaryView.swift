import SwiftUI
import SwiftData
import Charts
import UniformTypeIdentifiers

enum SummaryPeriod: String, CaseIterable, Identifiable {
    case today, week, month, lastMonth, year
    var id: String { rawValue }
    var title: String { L("period_\(rawValue)") }

    func interval(now: Date = Date(), cal: Calendar = .current) -> DateInterval {
        switch self {
        case .today:
            return cal.dateInterval(of: .day, for: now) ?? DateInterval(start: now, duration: 86400)
        case .week:
            return cal.dateInterval(of: .weekOfYear, for: now) ?? DateInterval(start: now, duration: 7 * 86400)
        case .month:
            return cal.dateInterval(of: .month, for: now) ?? DateInterval(start: now, duration: 30 * 86400)
        case .lastMonth:
            let prev = cal.date(byAdding: .month, value: -1, to: now) ?? now
            return cal.dateInterval(of: .month, for: prev) ?? DateInterval(start: prev, duration: 30 * 86400)
        case .year:
            return cal.dateInterval(of: .year, for: now) ?? DateInterval(start: now, duration: 365 * 86400)
        }
    }
}

struct SummaryStats {
    struct DayPoint: Identifiable { let day: Date; let collected: Int64; let orders: Int; var id: Date { day } }
    struct ProductLine: Identifiable { let name: String; let quantity: Int; let revenue: Int64; var id: String { name } }

    var orderCount = 0
    var sales: Int64 = 0
    var collected: Int64 = 0
    var cost: Int64 = 0
    var costedSales: Int64 = 0
    var costedOrders = 0
    var receivable: Int64 = 0
    var overdue = 0
    var points: [DayPoint] = []
    var products: [ProductLine] = []

    var netProfit: Int64 { costedSales - cost }
    var missingCost: Int { orderCount - costedOrders }

    init(orders: [Order], period: SummaryPeriod) {
        let range = period.interval()
        let cal = Calendar.current
        let valid = orders.filter { $0.status != .cancelled }
        let inPeriod = valid.filter { range.contains($0.createdAt) }
        orderCount = inPeriod.count
        sales = inPeriod.reduce(0) { $0 + $1.totalKurus }
        let costed = inPeriod.filter { !$0.costs.isEmpty }
        costedOrders = costed.count
        costedSales = costed.reduce(0) { $0 + $1.totalKurus }
        cost = costed.reduce(0) { $0 + $1.costKurus }
        let payments = valid.flatMap(\.payments).filter { range.contains($0.date) }
        collected = payments.reduce(0) { $0 + $1.amountKurus }
        let active = valid.filter { $0.status.isActive && !$0.isArchived }
        receivable = active.reduce(0) { $0 + $1.remainingKurus }
        overdue = active.filter(\.isOverdue).count

        if period != .today {
            var byDay: [Date: (Int64, Int)] = [:]
            for p in payments { byDay[cal.startOfDay(for: p.date), default: (0, 0)].0 += p.amountKurus }
            for o in inPeriod { byDay[cal.startOfDay(for: o.createdAt), default: (0, 0)].1 += 1 }
            points = byDay.map { DayPoint(day: $0.key, collected: $0.value.0, orders: $0.value.1) }.sorted { $0.day < $1.day }
        }

        var lines: [String: (Int, Int64)] = [:]
        for item in inPeriod.flatMap(\.items) {
            let key = item.productName.trimmingCharacters(in: .whitespaces)
            lines[key, default: (0, 0)].0 += item.quantity
            lines[key, default: (0, 0)].1 += item.lineTotalKurus
        }
        products = lines.map { ProductLine(name: $0.key, quantity: $0.value.0, revenue: $0.value.1) }
            .sorted { $0.revenue > $1.revenue }
            .prefix(5).map { $0 }
    }
}

struct SummaryView: View {
    @Query(sort: \Order.createdAt) private var orders: [Order]
    @State private var period: SummaryPeriod = .month
    @State private var appeared = false
    @State private var showPaywall = false
    @ObservedObject private var pro = ProStore.shared

    var body: some View {
        let stats = SummaryStats(orders: orders, period: period)
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 14) {
                    Text(L("summary_subtitle")).font(.subheadline).foregroundStyle(Palette.textSecondary)
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 8) {
                            ForEach(SummaryPeriod.allCases) { p in
                                ChipButton(title: p.title, selected: p == period) {
                                    withAnimation(.easeInOut) { period = p }
                                }
                            }
                        }
                    }
                    kpis(stats)
                    profitCard(stats)
                    chartsCard(stats)
                    productsCard(stats)
                    if pro.isPro {
                        ShareLink(item: CsvReport(text: CsvExport.csv(orders: orders, period: period), name: "isletmem-\(period.rawValue).csv"),
                                  preview: SharePreview(L("summary_csv_export"))) {
                            Label(L("summary_csv_export"), systemImage: "tablecells")
                                .font(.subheadline.weight(.semibold))
                                .frame(maxWidth: .infinity, minHeight: 44)
                        }
                    } else {
                        Button { showPaywall = true } label: {
                            Label(L("summary_csv_export_pro"), systemImage: "crown")
                                .font(.subheadline.weight(.semibold))
                                .frame(maxWidth: .infinity, minHeight: 44)
                        }
                        .accessibilityIdentifier("summary_export_pro")
                    }
                }
                .padding(.horizontal, 16)
                .padding(.bottom, 24)
            }
            .screenBackground()
            .navigationTitle(L("summary_title"))
            .onAppear { withAnimation(.easeOut(duration: 0.8)) { appeared = true } }
            .sheet(isPresented: $showPaywall) { PaywallView(reason: L("pro_reason_csv")) }
        }
    }

    private func kpis(_ s: SummaryStats) -> some View {
        VStack(spacing: 8) {
            HStack(spacing: 8) {
                KpiTile(label: L("summary_total_sales"), value: Fmt.tl(s.sales))
                KpiTile(label: L("summary_collected"), value: Fmt.tl(s.collected), color: Palette.success)
            }
            HStack(spacing: 8) {
                KpiTile(label: L("orders_kpi_receivable"), value: Fmt.tl(s.receivable),
                        color: s.receivable > 0 ? Palette.warning : Palette.textPrimary)
                KpiTile(label: L("summary_orders"), value: "\(s.orderCount)")
            }
            if s.overdue > 0 {
                KpiTile(label: L("summary_overdue_orders"), value: "\(s.overdue)", color: Palette.error)
            }
        }
    }

    private func profitCard(_ s: SummaryStats) -> some View {
        SoftCard {
            VStack(alignment: .leading, spacing: 8) {
                Text(L("summary_net_profit")).font(.headline)
                if s.costedOrders == 0 {
                    Text(s.orderCount == 0 ? L("summary_no_data") : Lf("summary_missing_cost_all_fmt", "\(s.orderCount)"))
                        .font(.footnote).foregroundStyle(Palette.textSecondary)
                } else {
                    AmountRow(title: L("summary_costed_sales"), value: s.costedSales)
                    AmountRow(title: L("summary_total_cost"), value: s.cost, color: Palette.error)
                    AmountRow(title: L("summary_net_profit"), value: s.netProfit, bold: true,
                              color: s.netProfit >= 0 ? Palette.success : Palette.error)
                    if s.missingCost > 0 {
                        Text(Lf("summary_missing_cost_some_fmt", "\(s.missingCost)", "\(s.costedOrders)"))
                            .font(.footnote).foregroundStyle(Palette.warning)
                    }
                }
            }
        }
    }

    private func chartsCard(_ s: SummaryStats) -> some View {
        SoftCard {
            VStack(alignment: .leading, spacing: 10) {
                Text(L("summary_chart_daily_collection")).font(.headline)
                if s.points.isEmpty {
                    Text(L("summary_empty_chart_desc")).font(.footnote).foregroundStyle(Palette.textSecondary)
                } else {
                    Chart(s.points) { p in
                        BarMark(x: .value("day", p.day, unit: .day),
                                y: .value("tl", appeared ? Double(p.collected) / 100 : 0))
                            .foregroundStyle(LinearGradient(colors: [Palette.primaryLight, Palette.primary],
                                                            startPoint: .top, endPoint: .bottom))
                            .cornerRadius(4)
                    }
                    .frame(height: 170)
                    Text(L("summary_chart_daily_orders")).font(.headline).padding(.top, 6)
                    Chart(s.points) { p in
                        LineMark(x: .value("day", p.day, unit: .day), y: .value("n", appeared ? p.orders : 0))
                            .interpolationMethod(.catmullRom)
                            .foregroundStyle(Palette.primary)
                        PointMark(x: .value("day", p.day, unit: .day), y: .value("n", appeared ? p.orders : 0))
                            .foregroundStyle(Palette.primary)
                    }
                    .frame(height: 140)
                }
            }
        }
    }

    private func productsCard(_ s: SummaryStats) -> some View {
        SoftCard {
            VStack(alignment: .leading, spacing: 8) {
                Text(L("summary_top_products")).font(.headline)
                if s.products.isEmpty {
                    Text(L("summary_no_product_sales")).font(.footnote).foregroundStyle(Palette.textSecondary)
                }
                let maxRevenue = max(s.products.first?.revenue ?? 1, 1)
                ForEach(s.products) { p in
                    VStack(alignment: .leading, spacing: 4) {
                        HStack {
                            Text(p.name).font(.subheadline.weight(.semibold)).lineLimit(1)
                            Spacer()
                            Text(Lf("summary_product_line_fmt", "\(p.quantity)", Fmt.tl(p.revenue)))
                                .font(.caption).foregroundStyle(Palette.textSecondary).monospacedDigit()
                        }
                        GeometryReader { geo in
                            Capsule().fill(Palette.surfaceSecondary)
                                .overlay(alignment: .leading) {
                                    Capsule().fill(Palette.primary)
                                        .frame(width: appeared ? geo.size.width * CGFloat(p.revenue) / CGFloat(maxRevenue) : 0)
                                }
                        }
                        .frame(height: 6)
                    }
                }
            }
        }
    }
}

/// Excel uyumlu (UTF-8 BOM, noktalı virgül) CSV raporu.
enum CsvExport {
    static func escape(_ raw: String) -> String {
        var s = raw
        if let first = s.first, "=+-@".contains(first) { s = "'" + s }
        if s.contains(";") || s.contains("\"") || s.contains("\n") {
            s = "\"" + s.replacingOccurrences(of: "\"", with: "\"\"") + "\""
        }
        return s
    }

    static func csv(orders: [Order], period: SummaryPeriod) -> String {
        let range = period.interval()
        let header = ["csv_number", "csv_customer", "csv_phone", "csv_status", "csv_created", "csv_delivery",
                      "csv_items", "csv_total", "csv_paid", "csv_remaining", "csv_cost"].map(L)
        var rows = [header.joined(separator: ";")]
        let df = DateFormatter()
        df.dateFormat = "dd.MM.yyyy HH:mm"
        for o in orders where range.contains(o.createdAt) {
            let fields = [
                o.number, o.customerName, o.customer?.phone ?? "", o.status.title,
                df.string(from: o.createdAt), df.string(from: o.deliveryAt), o.productSummary,
                Fmt.plain(o.totalKurus), Fmt.plain(o.paidKurus), Fmt.plain(o.remainingKurus), Fmt.plain(o.costKurus)
            ]
            rows.append(fields.map(escape).joined(separator: ";"))
        }
        return rows.joined(separator: "\r\n")
    }

}

/// Paylaşılınca dosyaya yazılan CSV (yalnızca dokunulduğunda oluşturulur).
struct CsvReport: Transferable {
    let text: String
    let name: String

    static var transferRepresentation: some TransferRepresentation {
        FileRepresentation(exportedContentType: .commaSeparatedText) { report in
            let url = FileManager.default.temporaryDirectory.appendingPathComponent(report.name)
            var data = Data([0xEF, 0xBB, 0xBF])
            data.append(Data(report.text.utf8))
            try data.write(to: url, options: .atomic)
            return SentTransferredFile(url)
        }
    }
}
