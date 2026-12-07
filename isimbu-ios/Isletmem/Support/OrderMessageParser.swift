import Foundation

/// Mesajdan çıkarılan kalem. `templateName` doluysa kayıtlı bir ürünle eşleşmiştir.
struct ParsedItem: Equatable {
    let name: String
    let quantity: Int
    var templateName: String? = nil
}

/// WhatsApp/Instagram mesajından çıkarılan sipariş taslağı. Hiçbir alan zorunlu değil; kullanıcı kontrol eder.
struct ParsedOrderMessage {
    var customerName: String?
    var phone: String?
    var items: [ParsedItem] = []
    /// Tarih bulunduysa günün başlangıcı; saat ayrıca `hour`/`minute`.
    var date: Date?
    var hour: Int?
    var minute: Int?
    var address: String?
    var body: String = ""

    var isEmpty: Bool {
        customerName == nil && phone == nil && items.isEmpty && date == nil && hour == nil && address == nil
    }
}

/// Cihaz üstünde, kural tabanlı Türkçe sipariş mesajı ayrıştırıcı (Android `OrderMessageParser` ile aynı kurallar).
/// İnternet ya da yapay zekâ kullanmaz.
enum OrderMessageParser {
    static let maxInput = 4000
    private static let tr = Locale(identifier: "tr_TR")
    private static let wb = "(?<![\\p{L}\\p{N}])"

    private static func rx(_ pattern: String, _ ci: Bool = false) -> NSRegularExpression {
        // Desenler sabit; geçersiz olursa testler yakalar.
        try! NSRegularExpression(pattern: pattern, options: ci ? [.caseInsensitive, .anchorsMatchLines] : [.anchorsMatchLines])
    }

    private static let exportLine = rx("^\\[?\\d{1,2}[./]\\d{1,2}[./]\\d{2,4},?\\s+\\d{1,2}[:.]\\d{2}(?::\\d{2})?\\]?\\s*(?:-\\s*)?([^:\\n]{1,40}):\\s*(.*)$")
    private static let phoneRx = rx("(?<!\\d)(?:\\+?90[\\s-]?|0)?\\(?(5\\d{2})\\)?[\\s-]?(\\d{3})[\\s-]?(\\d{2})[\\s-]?(\\d{2})(?!\\d)")
    private static let labelName = rx("^(?:ad(?:ı)?\\s*soyad(?:ı)?|isim|ad|alıcı|müşteri)\\s*[:\\-]\\s*(.+)$", true)
    private static let labelPhone = rx("^(?:tel(?:efon)?|gsm|cep)\\s*[:\\-]", true)
    private static let labelAddress = rx("^(?:adres|teslimat adresi|açık adres)\\s*[:\\-]\\s*(.+)$", true)
    private static let addressHint = rx(wb + "(mah(?:alle(?:si)?)?\\.?|sok(?:ak|ağı)?\\.?|cad(?:de(?:si)?)?\\.?|bulvar[ıi]?|apt\\.?|apartman[ıi]?|no\\s*:|daire|kat\\s*:?\\s*\\d)", true)
    private static let timeRx = rx("(?:saat\\s*)?(?<![\\d.,])([01]?\\d|2[0-3])[:.]([0-5]\\d)(?![\\d.])", true)
    private static let hourOnlyRx = rx("saat\\s*([01]?\\d|2[0-3])(?![\\d:.])", true)
    private static let numericDate = rx("(?<![\\d.])(\\d{1,2})[./](\\d{1,2})(?:[./](\\d{2,4}))?(?![\\d.:])")
    private static let monthDate = rx("(?<!\\d)(\\d{1,2})\\s+(ocak|şubat|mart|nisan|mayıs|haziran|temmuz|ağustos|eylül|ekim|kasım|aralık)", true)

    private static let months = ["ocak", "şubat", "mart", "nisan", "mayıs", "haziran", "temmuz", "ağustos", "eylül", "ekim", "kasım", "aralık"]
    /// Calendar hafta günü: 1 = Pazar … 7 = Cumartesi
    private static let weekdays: [(String, Int)] = [
        ("cumartesi", 7), ("pazartesi", 2), ("çarşamba", 4), ("perşembe", 5), ("salı", 3), ("cuma", 6), ("pazar", 1)
    ]
    private static let numberWords: [String: Int] = [
        "bir": 1, "iki": 2, "üç": 3, "dört": 4, "beş": 5, "altı": 6, "yedi": 7, "sekiz": 8,
        "dokuz": 9, "on": 10, "yirmi": 20, "otuz": 30, "kırk": 40, "elli": 50, "yüz": 100
    ]
    private static let unitWords = "adet|tane|kutu|paket|kg|kilo|porsiyon|dilim|set|takım|çift"
    private static let genericItem = rx("(?<![\\d.,:])(\\d{1,3})\\s*(?:\(unitWords))\\s+([a-zçğıöşü][a-zçğıöşü \\t]{1,40})", true)
    /// Ürün adını bitiren dolgu sözcükleri ("12 adet kurabiye istiyorum" → "Kurabiye").
    private static let nameStopWords: Set<String> = ["ve", "ile", "istiyorum", "istiyoruz", "istiyordum", "lazım", "rica", "olsun", "olur", "alabilir", "alabilirim", "almak", "için", "tel", "telefon", "adres", "saat", "yarın", "bugün", "lütfen", "teşekkürler"]

    // MARK: - Yardımcılar

    private static func groups(_ re: NSRegularExpression, _ s: String) -> [String]? {
        let ns = s as NSString
        guard let m = re.firstMatch(in: s, range: NSRange(location: 0, length: ns.length)) else { return nil }
        return (0..<m.numberOfRanges).map { i in
            let r = m.range(at: i)
            return r.location == NSNotFound ? "" : ns.substring(with: r)
        }
    }

    private static func contains(_ pattern: String, _ s: String) -> Bool {
        groups(rx(pattern, true), s) != nil
    }

    // MARK: - Ayrıştırma

    static func parse(_ text: String, templateNames: [String], now: Date = Date()) -> ParsedOrderMessage {
        let raw = String(text.prefix(maxInput)).replacingOccurrences(of: "\r", with: "")
        var customer: String?
        var bodyLines: [String] = []
        for line in raw.components(separatedBy: "\n") {
            let trimmed = line.trimmingCharacters(in: .whitespaces)
            if let g = groups(exportLine, trimmed) {
                let sender = g[1].trimmingCharacters(in: .whitespaces)
                if customer == nil, !sender.isEmpty, groups(phoneRx, sender) == nil { customer = sender }
                bodyLines.append(g[2])
            } else {
                bodyLines.append(line)
            }
        }
        let clean = bodyLines.map { $0.trimmingCharacters(in: .whitespaces) }.filter { !$0.isEmpty }
        let body = clean.joined(separator: "\n")
        let lower = body.lowercased(with: tr)

        var address: String?
        for line in clean {
            if let g = groups(labelName, line) { customer = String(g[1].trimmingCharacters(in: .whitespaces).prefix(60)) }
            if let g = groups(labelAddress, line) { address = g[1].trimmingCharacters(in: .whitespaces) }
        }
        if address == nil {
            address = clean.first { groups(addressHint, $0) != nil && groups(labelPhone, $0) == nil }
        }

        let phone = groups(phoneRx, body).map { "0" + $0.dropFirst().joined() }

        let (date, consumed) = findDate(lower, now: now)
        var hour: Int?
        var minute: Int?
        let withoutDate = consumed.map { lower.replacingOccurrences(of: $0, with: " ") } ?? lower
        if let g = groups(timeRx, withoutDate) {
            hour = Int(g[1]); minute = Int(g[2])
        } else if let g = groups(hourOnlyRx, withoutDate) {
            hour = Int(g[1]); minute = 0
        }

        return ParsedOrderMessage(
            customerName: customer.map { String($0.prefix(60)) },
            phone: phone,
            items: findItems(withoutDate, templateNames: templateNames),
            date: date,
            hour: hour,
            minute: minute,
            address: address.map { String($0.prefix(300)) },
            body: String(body.prefix(1000))
        )
    }

    private static func findDate(_ lower: String, now: Date) -> (Date?, String?) {
        let cal = Calendar.current
        let today = cal.startOfDay(for: now)
        func plus(_ n: Int) -> Date { cal.date(byAdding: .day, value: n, to: today) ?? today }

        if let g = groups(monthDate, lower), let day = Int(g[1]), let month = months.firstIndex(of: g[2].lowercased(with: tr)), (1...31).contains(day) {
            return (futureDate(today, day: day, month: month, year: nil), g[0])
        }
        let ns = lower as NSString
        for m in numericDate.matches(in: lower, range: NSRange(location: 0, length: ns.length)) {
            guard let day = Int(ns.substring(with: m.range(at: 1))), let mon = Int(ns.substring(with: m.range(at: 2))) else { continue }
            var year: Int?
            if m.range(at: 3).location != NSNotFound, let y = Int(ns.substring(with: m.range(at: 3))) { year = y < 100 ? 2000 + y : y }
            if (1...31).contains(day), (1...12).contains(mon) {
                return (futureDate(today, day: day, month: mon - 1, year: year), ns.substring(with: m.range))
            }
        }
        if contains(wb + "öbür\\s*gün|" + wb + "ertesi\\s*gün", lower) { return (plus(2), nil) }
        if contains(wb + "yarın", lower) { return (plus(1), nil) }
        if contains(wb + "bugün", lower) { return (plus(0), nil) }
        for (word, dow) in weekdays where contains(wb + word, lower) {
            var diff = (dow - cal.component(.weekday, from: today) + 7) % 7
            if diff == 0 { diff = 7 }
            if contains("(gelecek|haftaya|önümüzdeki)\\s+" + word, lower), diff < 7 { diff += 7 }
            return (plus(diff), nil)
        }
        return (nil, nil)
    }

    private static func futureDate(_ today: Date, day: Int, month: Int, year: Int?) -> Date {
        let cal = Calendar.current
        var comps = cal.dateComponents([.year], from: today)
        if let year { comps.year = year }
        comps.month = month + 1
        comps.day = 1
        let first = cal.date(from: comps) ?? today
        let maxDay = cal.range(of: .day, in: .month, for: first)?.count ?? 28
        comps.day = min(day, maxDay)
        var result = cal.date(from: comps) ?? today
        if year == nil, result < today { result = cal.date(byAdding: .year, value: 1, to: result) ?? result }
        return result
    }

    private static func quantityBefore(_ text: NSString, _ index: Int) -> Int? {
        let before = text.substring(to: index).trimmingCharacters(in: .whitespacesAndNewlines)
        let tokens = before.components(separatedBy: .whitespacesAndNewlines).filter { !$0.isEmpty }
            .suffix(3).map { $0.trimmingCharacters(in: CharacterSet(charactersIn: ",.:-()")) }
        var i = tokens.count - 1
        if i >= 0, groups(rx("^(?:\(unitWords))$"), tokens[tokens.startIndex + i]) != nil { i -= 1 }
        guard i >= 0 else { return nil }
        let token = tokens[tokens.startIndex + i]
        if let n = Int(token) { return (1...999).contains(n) ? n : nil }
        return numberWords[token]
    }

    private static func quantityAfter(_ text: NSString, _ end: Int) -> Int? {
        let after = String(text.substring(from: end).prefix(12))
        if let g = groups(rx("^\\s*[x×*]\\s*(\\d{1,3})"), after), let n = Int(g[1]) { return (1...999).contains(n) ? n : nil }
        if let g = groups(rx("^\\s*[:\\-]?\\s*(\\d{1,3})\\s*(?:\(unitWords))"), after), let n = Int(g[1]) { return (1...999).contains(n) ? n : nil }
        return nil
    }

    private static func findItems(_ lower: String, templateNames: [String]) -> [ParsedItem] {
        var result: [ParsedItem] = []
        let ns = lower as NSString
        var used = [Bool](repeating: false, count: ns.length)
        for name in templateNames.filter({ !$0.trimmingCharacters(in: .whitespaces).isEmpty }).sorted(by: { $0.count > $1.count }) {
            let key = name.trimmingCharacters(in: .whitespaces).lowercased(with: tr)
            var from = 0
            var total = 0
            while from < ns.length {
                let r = ns.range(of: key, options: [], range: NSRange(location: from, length: ns.length - from))
                if r.location == NSNotFound { break }
                from = r.location + r.length
                if (r.location..<(r.location + r.length)).contains(where: { used[$0] }) { continue }
                for k in r.location..<(r.location + r.length) { used[k] = true }
                total += quantityBefore(ns, r.location) ?? quantityAfter(ns, r.location + r.length) ?? 1
            }
            if total > 0 {
                let clean = name.trimmingCharacters(in: .whitespaces)
                result.append(ParsedItem(name: clean, quantity: min(total, 999), templateName: name))
            }
        }
        for m in genericItem.matches(in: lower, range: NSRange(location: 0, length: ns.length)) {
            let start = m.range(at: 2).location
            if start < used.count, used[start] { continue }
            let words = ns.substring(with: m.range(at: 2)).trimmingCharacters(in: .whitespacesAndNewlines)
                .components(separatedBy: .whitespacesAndNewlines).filter { !$0.isEmpty }
            let name = words.prefix { !nameStopWords.contains($0) }.prefix(3).joined(separator: " ")
            guard !name.isEmpty, !result.contains(where: { $0.name.lowercased(with: tr) == name }) else { continue }
            let qty = Int(ns.substring(with: m.range(at: 1))) ?? 1
            let titled = name.prefix(1).uppercased(with: tr) + name.dropFirst()
            result.append(ParsedItem(name: titled, quantity: max(1, min(qty, 999))))
        }
        return result
    }
}
