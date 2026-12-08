// Haber Akışı ana ekran ve kilit ekranı widget'ları (WidgetKit, iOS 17+).
// Veri: sunucunun her turda yazdığı app_config/widget belgesi (Firestore REST, herkese açık okuma; App Group gerekmez).
// Her 20 dakikada yenilenir; ağ yoksa son başarılı veri gösterilir. Dokununca uygulama açılır.
import SwiftUI
import WidgetKit

// MARK: - Veri

struct WidgetData: Codable {
    struct Headline: Codable { let id: String; let t: String; let s: String; let n: Int }
    struct Quake: Codable { let m: Double; let p: String; let at: Double; let d: Int? }
    struct Price: Codable { let v: Double; let c: Double? }
    struct Live: Codable { let h: String; let a: String; let gh: Int; let ga: Int; let min: Int? }

    let headlines: [Headline]
    let quake: Quake?
    let strongest: Quake?
    let quakes24: Int?
    let market: [String: Price]?
    let live: [Live]?

    static let placeholder = WidgetData(
        headlines: [Headline(id: "", t: "Gündem yükleniyor…", s: "Haber Akışı", n: 0)],
        quake: nil, strongest: nil, quakes24: nil, market: nil, live: nil)

    static let sample = WidgetData(
        headlines: [
            Headline(id: "1", t: "Şehir içi ulaşımda yeni dönem: kart yerine telefonla geçiş başladı", s: "Haber Ajansı", n: 4),
            Headline(id: "2", t: "Altın fiyatları haftaya rekorla başladı", s: "Ekonomi Gazetesi", n: 3),
            Headline(id: "3", t: "Yerli yazılım girişimi yeni yatırım turunu tamamladı", s: "Teknoloji Masası", n: 2),
            Headline(id: "4", t: "Ligde haftanın maçı nefes kesti", s: "Spor Servisi", n: 2),
        ],
        quake: Quake(m: 3.4, p: "Ege Denizi - Gökçeada açıkları", at: Date().addingTimeInterval(-3600).timeIntervalSince1970 * 1000, d: 15),
        strongest: Quake(m: 4.6, p: "Sındırgı (Balıkesir)", at: Date().addingTimeInterval(-7200).timeIntervalSince1970 * 1000, d: 10),
        quakes24: 6,
        market: ["usdtry": Price(v: 42.185, c: 0.21), "gram_gold": Price(v: 5612.4, c: 0.84), "eurtry": Price(v: 48.73, c: -0.12)],
        live: [Live(h: "YFK", a: "MSK", gh: 2, ga: 1, min: 67)])
}

enum Loader {
    static let cacheKey = "widget_json"

    static func url() -> URL? {
        var s = "https://firestore.googleapis.com/v1/projects/haber-68a3c/databases/(default)/documents/app_config/widget"
        if let k = Bundle.main.object(forInfoDictionaryKey: "FirestoreApiKey") as? String, !k.isEmpty, !k.hasPrefix("$") {
            s += "?key=\(k)"
        }
        return URL(string: s)
    }

    private struct Doc: Decodable {
        struct Fields: Decodable {
            struct Str: Decodable { let stringValue: String? }
            let json: Str?
        }
        let fields: Fields?
    }

    static func cached() -> WidgetData? {
        guard let s = UserDefaults.standard.string(forKey: cacheKey), let d = s.data(using: .utf8) else { return nil }
        return try? JSONDecoder().decode(WidgetData.self, from: d)
    }

    static func load() async -> WidgetData {
        guard let u = url() else { return cached() ?? .placeholder }
        do {
            var req = URLRequest(url: u)
            req.timeoutInterval = 15
            let (data, resp) = try await URLSession.shared.data(for: req)
            guard (resp as? HTTPURLResponse)?.statusCode == 200 else { return cached() ?? .placeholder }
            let doc = try JSONDecoder().decode(Doc.self, from: data)
            guard let json = doc.fields?.json?.stringValue, let jd = json.data(using: .utf8) else { return cached() ?? .placeholder }
            let w = try JSONDecoder().decode(WidgetData.self, from: jd)
            UserDefaults.standard.set(json, forKey: cacheKey)
            return w
        } catch {
            return cached() ?? .placeholder
        }
    }
}

struct Entry: TimelineEntry {
    let date: Date
    let data: WidgetData
}

struct Provider: TimelineProvider {
    func placeholder(in context: Context) -> Entry { Entry(date: Date(), data: .sample) }

    func getSnapshot(in context: Context, completion: @escaping (Entry) -> Void) {
        if context.isPreview {
            completion(Entry(date: Date(), data: Loader.cached() ?? .sample))
            return
        }
        Task { completion(Entry(date: Date(), data: await Loader.load())) }
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<Entry>) -> Void) {
        Task {
            let d = await Loader.load()
            completion(Timeline(entries: [Entry(date: Date(), data: d)], policy: .after(Date().addingTimeInterval(20 * 60))))
        }
    }
}

// MARK: - Yardımcılar

let navy = Color(red: 11 / 255, green: 31 / 255, blue: 58 / 255)
let brandRed = Color(red: 214 / 255, green: 40 / 255, blue: 40 / 255)

func quakeColor(_ m: Double) -> Color {
    if m >= 5 { return brandRed }
    if m >= 4 { return Color(red: 234 / 255, green: 88 / 255, blue: 12 / 255) }
    return Color(red: 234 / 255, green: 179 / 255, blue: 8 / 255)
}

func ago(_ ms: Double) -> String {
    let f = RelativeDateTimeFormatter()
    f.locale = Locale(identifier: "tr_TR")
    f.unitsStyle = .short
    return f.localizedString(for: Date(timeIntervalSince1970: ms / 1000), relativeTo: Date())
}

func trNumber(_ v: Double, _ digits: Int) -> String {
    let f = NumberFormatter()
    f.locale = Locale(identifier: "tr_TR")
    f.numberStyle = .decimal
    f.minimumFractionDigits = digits
    f.maximumFractionDigits = digits
    return f.string(from: NSNumber(value: v)) ?? String(v)
}

let accessoryFamilies: [WidgetFamily] = [.accessoryRectangular, .accessoryInline, .accessoryCircular]

struct Header: View {
    let title: String
    var body: some View {
        HStack(spacing: 5) {
            Circle().fill(brandRed).frame(width: 7, height: 7)
            Text(title).font(.system(size: 10, weight: .heavy)).foregroundStyle(.white.opacity(0.85)).lineLimit(1)
            Spacer(minLength: 0)
        }
    }
}

struct QuakeBadge: View {
    let m: Double
    var size: CGFloat = 40
    var body: some View {
        ZStack {
            Circle().fill(quakeColor(m).opacity(0.22))
            Circle().stroke(quakeColor(m), lineWidth: 2)
            Text(trNumber(m, 1)).font(.system(size: size * 0.36, weight: .black)).foregroundStyle(quakeColor(m))
        }
        .frame(width: size, height: size)
    }
}

struct QuakeLine: View {
    let q: WidgetData.Quake
    var body: some View {
        HStack(spacing: 8) {
            QuakeBadge(m: q.m, size: 30)
            VStack(alignment: .leading, spacing: 1) {
                Text(q.p).font(.system(size: 12, weight: .semibold)).foregroundStyle(.white).lineLimit(1)
                Text("Son deprem · \(ago(q.at))").font(.system(size: 10)).foregroundStyle(.white.opacity(0.65))
            }
        }
    }
}

struct PriceRow: View {
    let label: String
    let p: WidgetData.Price
    let digits: Int
    var body: some View {
        HStack(spacing: 4) {
            Text(label).font(.system(size: 11)).foregroundStyle(.white.opacity(0.7))
            Spacer(minLength: 2)
            Text(trNumber(p.v, digits)).font(.system(size: 12, weight: .bold)).foregroundStyle(.white)
            if let c = p.c, c != 0 {
                Image(systemName: c > 0 ? "arrowtriangle.up.fill" : "arrowtriangle.down.fill")
                    .font(.system(size: 7))
                    .foregroundStyle(c > 0 ? Color.green : Color.red)
            }
        }
    }
}

// MARK: - Gündem

struct GundemView: View {
    @Environment(\.widgetFamily) var family
    let data: WidgetData

    var body: some View {
        switch family {
        case .accessoryInline:
            Text(data.headlines.first?.t ?? "Haber Akışı")
        case .accessoryRectangular:
            VStack(alignment: .leading, spacing: 1) {
                Text("GÜNDEM").font(.system(size: 10, weight: .heavy))
                Text(data.headlines.first?.t ?? "Haber Akışı").font(.system(size: 13, weight: .semibold)).lineLimit(3)
            }
        default:
            let count = family == .systemSmall ? 1 : (family == .systemLarge ? 4 : 3)
            VStack(alignment: .leading, spacing: family == .systemLarge ? 10 : 7) {
                Header(title: "HABER AKIŞI · GÜNDEM")
                ForEach(Array(data.headlines.prefix(count).enumerated()), id: \.offset) { i, h in
                    VStack(alignment: .leading, spacing: 1) {
                        Text(h.t)
                            .font(.system(size: family == .systemSmall ? 15 : 13, weight: i == 0 ? .bold : .semibold))
                            .foregroundStyle(.white)
                            .lineLimit(family == .systemSmall ? 5 : 2)
                        if family != .systemSmall && h.n >= 2 {
                            Text("\(h.s) · \(h.n) kaynakta").font(.system(size: 10)).foregroundStyle(.white.opacity(0.6)).lineLimit(1)
                        }
                    }
                }
                if family == .systemLarge, let q = data.quake {
                    Rectangle().fill(.white.opacity(0.15)).frame(height: 1)
                    QuakeLine(q: q)
                }
                Spacer(minLength: 0)
            }
        }
    }
}

struct GundemEntryView: View {
    @Environment(\.widgetFamily) var family
    let entry: Entry
    var body: some View {
        GundemView(data: entry.data)
            .containerBackground(for: .widget) { accessoryFamilies.contains(family) ? Color.clear : navy }
    }
}

struct GundemWidget: Widget {
    let kind = "Gundem"
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: kind, provider: Provider()) { entry in
            GundemEntryView(entry: entry)
        }
        .configurationDisplayName("Gündem")
        .description("En çok yayıncının verdiği güncel başlıklar.")
        .supportedFamilies([.systemSmall, .systemMedium, .systemLarge, .accessoryRectangular, .accessoryInline])
    }
}

// MARK: - Nabız (deprem, piyasa, canlı maç)

struct NabizView: View {
    @Environment(\.widgetFamily) var family
    let data: WidgetData

    var quakeBlock: some View {
        VStack(alignment: .leading, spacing: 6) {
            Header(title: "DEPREM")
            if let q = data.quake {
                HStack(spacing: 8) {
                    QuakeBadge(m: q.m, size: family == .systemSmall ? 46 : 40)
                    VStack(alignment: .leading, spacing: 1) {
                        Text(q.p).font(.system(size: 12, weight: .semibold)).foregroundStyle(.white).lineLimit(2)
                        Text(ago(q.at)).font(.system(size: 10)).foregroundStyle(.white.opacity(0.65))
                    }
                }
                if let n = data.quakes24, let s = data.strongest {
                    Text("24 saatte \(n) deprem · en büyüğü \(trNumber(s.m, 1))")
                        .font(.system(size: 10)).foregroundStyle(.white.opacity(0.65)).lineLimit(2)
                }
            } else {
                Text("Son 24 saatte M3+ deprem yok").font(.system(size: 12)).foregroundStyle(.white.opacity(0.8))
            }
        }
    }

    var marketBlock: some View {
        VStack(alignment: .leading, spacing: 5) {
            Header(title: "PİYASA")
            if let m = data.market {
                if let p = m["usdtry"] { PriceRow(label: "Dolar", p: p, digits: 2) }
                if let p = m["eurtry"] { PriceRow(label: "Euro", p: p, digits: 2) }
                if let p = m["gram_gold"] { PriceRow(label: "Gram altın", p: p, digits: 0) }
            }
            if let l = data.live?.first {
                Rectangle().fill(.white.opacity(0.15)).frame(height: 1)
                HStack(spacing: 4) {
                    Circle().fill(brandRed).frame(width: 6, height: 6)
                    Text("\(l.h) \(l.gh)-\(l.ga) \(l.a)").font(.system(size: 12, weight: .bold)).foregroundStyle(.white).lineLimit(1)
                    if let min = l.min { Text("\(min)'").font(.system(size: 10)).foregroundStyle(.white.opacity(0.7)) }
                }
            }
        }
    }

    var body: some View {
        switch family {
        case .accessoryInline:
            if let q = data.quake { Text("Deprem \(trNumber(q.m, 1)) · \(q.p)") } else { Text("Haber Akışı") }
        case .accessoryRectangular:
            VStack(alignment: .leading, spacing: 1) {
                Text("SON DEPREM").font(.system(size: 10, weight: .heavy))
                if let q = data.quake {
                    Text("\(trNumber(q.m, 1)) · \(q.p)").font(.system(size: 13, weight: .semibold)).lineLimit(2)
                    Text(ago(q.at)).font(.system(size: 11))
                }
            }
        case .systemSmall:
            VStack(alignment: .leading) { quakeBlock; Spacer(minLength: 0) }
        default:
            HStack(alignment: .top, spacing: 14) {
                quakeBlock.frame(maxWidth: .infinity, alignment: .leading)
                marketBlock.frame(maxWidth: .infinity, alignment: .leading)
            }
        }
    }
}

struct NabizEntryView: View {
    @Environment(\.widgetFamily) var family
    let entry: Entry
    var body: some View {
        NabizView(data: entry.data)
            .containerBackground(for: .widget) { accessoryFamilies.contains(family) ? Color.clear : navy }
    }
}

struct NabizWidget: Widget {
    let kind = "Nabiz"
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: kind, provider: Provider()) { entry in
            NabizEntryView(entry: entry)
        }
        .configurationDisplayName("Deprem ve Piyasa")
        .description("Son deprem, Dolar, Euro, gram altın ve canlı maç.")
        .supportedFamilies([.systemSmall, .systemMedium, .accessoryRectangular, .accessoryInline])
    }
}

@main
struct HaberWidgets: WidgetBundle {
    var body: some Widget {
        GundemWidget()
        NabizWidget()
    }
}
