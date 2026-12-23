import Foundation

/// Günün dilimi: selamlama ve vakit görseli namaz vakitlerine bağlı (Android `HomeHero.kt` ile aynı kurallar).
enum DayPeriod { case sabah, ogle, aksam, yatsi }

enum HeroTime {
  static func nowMinutes(_ date: Date = Date()) -> Int {
    let c = Calendar.current.dateComponents([.hour, .minute], from: date)
    return (c.hour ?? 0) * 60 + (c.minute ?? 0)
  }

  private static func m(_ s: String?, _ d: Int) -> Int {
    guard let s, s.range(of: #"\d{1,2}:\d{2}"#, options: .regularExpression) != nil else { return d }
    return PrayerTimeUtils.minutes(s)
  }

  static func period(_ pt: PrayerTimes?, now: Int) -> DayPeriod {
    let imsak = m(pt?.imsak, 330), ogle = m(pt?.ogle, 780), aksam = m(pt?.aksam, 1110), yatsi = m(pt?.yatsi, 1200)
    switch now {
    case imsak..<max(imsak, ogle): return .sabah
    case ogle..<max(ogle, aksam): return .ogle
    case aksam..<max(aksam, yatsi): return .aksam
    default: return .yatsi
    }
  }

  static func greeting(_ pt: PrayerTimes?, now: Int) -> String {
    switch period(pt, now: now) {
    case .sabah: return t("Hayırlı Sabahlar")
    case .ogle: return t("Hayırlı Günler")
    case .aksam: return t("Hayırlı Akşamlar")
    case .yatsi: return t("Hayırlı Geceler")
    }
  }

  /// 12 vakit görselinden şu ana denk gelen (dosya adı, uzantısız). Başlangıçlar namaz vakitlerine bağlı.
  static func imageName(_ pt: PrayerTimes?, now: Int) -> String {
    let imsak = m(pt?.imsak, 330), gunes = m(pt?.gunes, 420), ogle = m(pt?.ogle, 780)
    let ikindi = m(pt?.ikindi, 960), aksam = m(pt?.aksam, 1110), yatsi = m(pt?.yatsi, 1200)
    let slots: [(Int, String)] = [
      (0, "0000"), (imsak - 60, "0500"), (imsak, "0630"), (gunes, "0800"), (gunes + 90, "1000"), (ogle, "1200"),
      (ikindi, "1500"), (aksam - 75, "1700"), (aksam - 25, "1900"), (aksam, "2030"), (yatsi, "2130"), (yatsi + 60, "2300"),
    ]
    // Başlangıçlar sıralı kalsın (kısa günlerde dilimler üst üste binmesin)
    var prev = 0
    let fixed = slots.map { (start, name) -> (Int, String) in prev = max(prev, min(max(start, 0), 1440)); return (prev, name) }
    return "home_hero_" + (fixed.last { $0.0 <= now }?.1 ?? "0000")
  }
}

/// Ocak ayında kar efekti (Android `SnowSeason`).
enum SnowSeason {
  static func active(_ date: Date = Date()) -> Bool {
    #if DEBUG
    if UserDefaults.standard.bool(forKey: "debug_snow") { return true }
    #endif
    return Calendar.current.component(.month, from: date) == 1
  }
}
