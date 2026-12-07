import Foundation

/// Tutarların gösterildiği para birimi (yalnızca simge ve sayı biçimi; kur çevirisi yok).
/// Tutarlar her zaman 1/100 birim (kuruş/sent) olarak saklanır; birim değişince veri değişmez. Android `AppCurrency` ile aynı.
struct AppCurrency: Identifiable, Equatable {
    let code: String
    let symbol: String
    /// Simge sayının önünde ("$1,250").
    let prefix: Bool
    /// "1.250,50" biçimi; değilse "1,250.50".
    let decimalComma: Bool
    var id: String { code }

    static let all: [AppCurrency] = [
        AppCurrency(code: "TRY", symbol: "₺", prefix: false, decimalComma: true),
        AppCurrency(code: "USD", symbol: "$", prefix: true, decimalComma: false),
        AppCurrency(code: "EUR", symbol: "€", prefix: false, decimalComma: true),
        AppCurrency(code: "GBP", symbol: "£", prefix: true, decimalComma: false),
        AppCurrency(code: "CAD", symbol: "CA$", prefix: true, decimalComma: false),
        AppCurrency(code: "AUD", symbol: "A$", prefix: true, decimalComma: false),
        AppCurrency(code: "CHF", symbol: "CHF", prefix: true, decimalComma: false),
        AppCurrency(code: "AZN", symbol: "₼", prefix: false, decimalComma: true)
    ]

    static func byCode(_ code: String?) -> AppCurrency? { all.first { $0.code == code } }

    /// Test için geçici seçim (nil: kayıtlı ayar).
    static var override: AppCurrency?

    static var current: AppCurrency {
        if let override { return override }
        return byCode(UserDefaults.standard.string(forKey: AppSettings.currencyKey)) ?? all[0]
    }

    /// İlk açılışta bölgeye göre varsayılanı yazar: Türkiye ₺, diğerlerinde cihaz para birimi listede varsa o, yoksa $.
    static func ensureDefault() {
        let defaults = UserDefaults.standard
        guard byCode(defaults.string(forKey: AppSettings.currencyKey)) == nil else { return }
        let locale = Locale.current
        let region = locale.region?.identifier ?? ""
        let resolved: AppCurrency
        if region == "TR" || (region.isEmpty && locale.language.languageCode?.identifier == "tr") {
            resolved = all[0]
        } else {
            resolved = byCode(locale.currency?.identifier) ?? byCode("USD")!
        }
        defaults.set(resolved.code, forKey: AppSettings.currencyKey)
    }

    /// "Türk lirası (₺)"
    var displayName: String {
        let lang = Locale(identifier: Locale.preferredLanguages.first ?? "tr")
        let name = lang.localizedString(forCurrencyCode: code) ?? code
        return "\(name.prefix(1).uppercased(with: lang))\(name.dropFirst()) (\(symbol))"
    }

    /// Kaynak metinlerdeki "₺" işaretini seçili simgeyle değiştirir.
    static func label(_ text: String) -> String {
        let c = current
        return c.symbol == "₺" ? text : text.replacingOccurrences(of: "₺", with: c.symbol)
    }
}
