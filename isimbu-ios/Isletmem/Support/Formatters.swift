import Foundation

enum Fmt {
    private static let trLocale = Locale(identifier: "tr_TR")

    /// Android sürümüyle aynı biçim: "1.250 ₺", kuruş varsa "1.250,50 ₺".
    static func tl(_ kurus: Int64, alwaysDecimals: Bool = false) -> String {
        let absKurus = kurus == Int64.min ? Int64.max : abs(kurus)
        let nf = NumberFormatter()
        nf.locale = trLocale
        nf.numberStyle = .decimal
        let whole = absKurus % 100 == 0 && !alwaysDecimals
        nf.minimumFractionDigits = whole ? 0 : 2
        nf.maximumFractionDigits = whole ? 0 : 2
        let value = NSDecimalNumber(value: absKurus).dividing(by: NSDecimalNumber(value: 100))
        let text = nf.string(from: value) ?? "0"
        return (kurus < 0 ? "-" : "") + text + " ₺"
    }

    /// Girdi alanı için sembolsüz tutar: "1250" veya "1250,50".
    static func plain(_ kurus: Int64) -> String {
        let whole = kurus / 100, frac = abs(kurus % 100)
        return frac == 0 ? "\(whole)" : String(format: "%lld,%02lld", whole, frac)
    }

    /// Kullanıcı girdisini kuruşa çevirir. Geçersizse nil.
    static func parseTl(_ raw: String) -> Int64? {
        var s = raw.trimmingCharacters(in: .whitespaces)
            .replacingOccurrences(of: " ", with: "")
            .replacingOccurrences(of: "₺", with: "")
        if s.isEmpty { return 0 }
        if s.hasPrefix("-") { return nil }
        if s.contains(",") && s.contains(".") {
            s = s.replacingOccurrences(of: ".", with: "").replacingOccurrences(of: ",", with: ".")
        } else {
            s = s.replacingOccurrences(of: ",", with: ".")
        }
        guard let dec = Decimal(string: s, locale: Locale(identifier: "en_US_POSIX")) else { return nil }
        let scaled = NSDecimalNumber(decimal: dec * 100)
        let rounded = scaled.rounding(accordingToBehavior: NSDecimalNumberHandler(
            roundingMode: .plain, scale: 0, raiseOnExactness: false,
            raiseOnOverflow: false, raiseOnUnderflow: false, raiseOnDivideByZero: false))
        let value = rounded.int64Value
        if value < 0 || value > 100_000_000_000 { return nil }
        return value
    }

    static func dateTime(_ date: Date, now: Date = Date()) -> String {
        let cal = Calendar.current
        let time = date.formatted(date: .omitted, time: .shortened)
        if cal.isDate(date, inSameDayAs: now) { return "\(L("today")), \(time)" }
        if let tomorrow = cal.date(byAdding: .day, value: 1, to: now), cal.isDate(date, inSameDayAs: tomorrow) {
            return "\(L("tomorrow")), \(time)"
        }
        return "\(date.formatted(.dateTime.day().month(.abbreviated))), \(time)"
    }

    static func dateLong(_ date: Date) -> String {
        date.formatted(.dateTime.day().month(.wide).year())
    }

    static func monthYear(_ date: Date) -> String {
        date.formatted(.dateTime.month(.wide).year())
    }

    static func initials(_ name: String) -> String {
        let parts = name.split(separator: " ").filter { !$0.isEmpty }
        if parts.isEmpty { return "?" }
        if parts.count == 1 { return String(parts[0].prefix(2)).uppercased() }
        return (String(parts[0].prefix(1)) + String(parts[parts.count - 1].prefix(1))).uppercased()
    }
}
