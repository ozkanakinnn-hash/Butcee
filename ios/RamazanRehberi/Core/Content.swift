import Foundation

// Android uygulamasındaki içerik (Kotlin data nesneleri) birebir content.json olarak paketlenir.

struct Bi: Codable, Hashable {
  let tr: String
  let en: String
  var text: String { L10n.isEnglish ? en : tr }
}

struct Benefit: Codable, Hashable {
  let title: Bi
  let body: Bi
  let source: String
}

struct Country: Codable, Hashable {
  let code: String
  let name: String
  let cities: [String]
}

struct Province: Codable, Hashable {
  let id: Int
  let name: String
  let districts: [String]
}

struct NameSuggestion: Codable, Hashable {
  let name: String
  let meaning: String
}

struct SurahInfo: Codable, Hashable, Identifiable {
  let number: Int
  let nameTurkish: String
  let nameArabic: String
  let meaningTurkish: String
  let totalVerses: Int
  let revelationType: String
  let juzNumber: Int
  let juzRangeStr: String
  var id: Int { number }
  var meaning: String { L10n.isEnglish ? (AppContent.shared.english.surahMeanings[safe: number - 1] ?? meaningTurkish) : meaningTurkish }
}

struct RamadanRange: Codable, Hashable {
  let start: String
  let end: String
}

struct RamadanMenu: Codable, Hashable {
  let day: Int
  let soup: String
  let mainDish: String
  let sideDish: String
  let dessert: String
}

struct SahurMenu: Codable, Hashable {
  let day: Int
  let warm: Bi
  let protein: Bi
  let grain: Bi
  let drink: Bi
}

struct SpiritualItem: Codable, Hashable {
  let day: Int
  var verseArabic: String
  var verseTurkish: String
  var verseSource: String
  var hadithTurkish: String
  var hadithSource: String
  var prayerTurkish: String
  var prayerSource: String
  var esmaArabic: String
  var esmaTurkish: String
  var esmaMeaning: String
}

struct EnglishSpiritual: Codable, Hashable {
  let verse: String
  let verseSource: String
  let hadith: String
  let hadithSource: String
  let prayer: String
  let prayerSource: String
  let esmaMeaning: String
}

private struct RawContent: Decodable {
  struct English: Decodable {
    let dishes: [String: String]
    let spiritual: [String: EnglishSpiritual]
    let nameMeanings: [String: String]
    let surahMeanings: [String]
  }
  struct Fasting: Decodable {
    let religiousBenefits: [Benefit]
    let medicalBenefits: [Benefit]
    let medicalNote: Bi
    let iftarTips: [Bi]
    let sahurTips: [Bi]
    let dailyTips: [Bi]
  }
  struct Locations: Decodable { let countries: [Country] }
  struct Names: Decodable { let girls: [NameSuggestion]; let boys: [NameSuggestion] }
  struct Quran: Decodable { let surahs: [SurahInfo]; let BASMALA_AR: String }
  struct Ramadan: Decodable { let ranges: [RamadanRange] }
  struct Menus: Decodable { let menus: [RamadanMenu] }
  struct Sahur: Decodable { let menus: [SahurMenu] }
  struct Spiritual: Decodable { let list: [SpiritualItem]; let generalList: [SpiritualItem] }
  struct Provinces: Decodable { let list: [Province] }
  struct I18n: Decodable { let dictionary: [String: String] }
  struct Motivation: Decodable { let sahur: [String]; let iftar: [String] }

  let EnglishContent: English
  let FastingKnowledge: Fasting
  let LocationsData: Locations
  let NameSuggestions: Names
  let QuranData: Quran
  let RamadanCalendar: Ramadan
  let RamadanMenus: Menus
  let SahurMenus: Sahur
  let SpiritualQuotes: Spiritual
  let TurkeyProvinces: Provinces
  let I18nKt: I18n
  let MotivationMessages: Motivation
}

struct EnglishContentData {
  let dishes: [String: String]
  let spiritual: [Int: EnglishSpiritual]
  let nameMeanings: [String: String]
  let surahMeanings: [String]
  func dish(_ tr: String) -> String { dishes[tr] ?? tr }
}

final class AppContent {
  static let shared = AppContent()

  let english: EnglishContentData
  let religiousBenefits: [Benefit]
  let medicalBenefits: [Benefit]
  let medicalNote: Bi
  let iftarTips: [Bi]
  let sahurTips: [Bi]
  let dailyTips: [Bi]
  let countries: [Country]
  let girls: [NameSuggestion]
  let boys: [NameSuggestion]
  let surahs: [SurahInfo]
  let basmalaArabic: String
  let ramadanRanges: [RamadanRange]
  let iftarMenus: [RamadanMenu]
  let sahurMenus: [SahurMenu]
  let spiritualRamadan: [SpiritualItem]
  let spiritualGeneral: [SpiritualItem]
  let provinces: [Province]
  let dictionary: [String: String]
  let sahurMotivation: [String]
  let iftarMotivation: [String]

  private init() {
    let url = Bundle.main.url(forResource: "content", withExtension: "json")!
    let raw = try! JSONDecoder().decode(RawContent.self, from: Data(contentsOf: url))
    let e = raw.EnglishContent
    english = EnglishContentData(
      dishes: e.dishes,
      spiritual: Dictionary(uniqueKeysWithValues: e.spiritual.compactMap { k, v in Int(k).map { ($0, v) } }),
      nameMeanings: e.nameMeanings,
      surahMeanings: e.surahMeanings
    )
    religiousBenefits = raw.FastingKnowledge.religiousBenefits
    medicalBenefits = raw.FastingKnowledge.medicalBenefits
    medicalNote = raw.FastingKnowledge.medicalNote
    iftarTips = raw.FastingKnowledge.iftarTips
    sahurTips = raw.FastingKnowledge.sahurTips
    dailyTips = raw.FastingKnowledge.dailyTips
    countries = raw.LocationsData.countries
    girls = raw.NameSuggestions.girls
    boys = raw.NameSuggestions.boys
    surahs = raw.QuranData.surahs
    basmalaArabic = raw.QuranData.BASMALA_AR
    ramadanRanges = raw.RamadanCalendar.ranges
    iftarMenus = raw.RamadanMenus.menus
    sahurMenus = raw.SahurMenus.menus
    spiritualRamadan = raw.SpiritualQuotes.list
    spiritualGeneral = raw.SpiritualQuotes.generalList
    provinces = raw.TurkeyProvinces.list
    dictionary = raw.I18nKt.dictionary
    sahurMotivation = raw.MotivationMessages.sahur
    iftarMotivation = raw.MotivationMessages.iftar
  }

  // MARK: - Günlük seçimler (Android ile aynı kurallar)

  func spiritualToday(_ date: Date = AppClock.now()) -> SpiritualItem {
    if let d = RamadanCalendar.dayOfRamadan(date) { return spiritualForDay(d) }
    return localized(spiritualGeneral[DateUtil.dayOfYear(date) % spiritualGeneral.count])
  }

  /// Ramazan'ın `day`. günü: önce o güne yazılmış içerik (1-10, 15, 27 Kadir, 30), yoksa genel listeden sırayla.
  /// Yeni içerik üretilmez; yalnız mevcut, kaynaklı metinler gün gün dağıtılır.
  func spiritualForDay(_ day: Int) -> SpiritualItem {
    if let i = spiritualRamadan.first(where: { $0.day == day }) { return localized(i) }
    guard !spiritualGeneral.isEmpty else {
      let n = spiritualRamadan.count
      return localized(spiritualRamadan[((day - 1) % n + n) % n])
    }
    let missing = (1...max(30, day)).filter { d in !spiritualRamadan.contains { $0.day == d } }
    let idx = missing.firstIndex(of: day) ?? max(0, day)
    return localized(spiritualGeneral[idx % spiritualGeneral.count])
  }

  private func localized(_ item: SpiritualItem) -> SpiritualItem {
    guard L10n.isEnglish, let en = english.spiritual[item.day] else { return item }
    var i = item
    i.verseTurkish = en.verse; i.verseSource = en.verseSource
    i.hadithTurkish = en.hadith; i.hadithSource = en.hadithSource
    i.prayerTurkish = en.prayer; i.prayerSource = en.prayerSource
    i.esmaMeaning = en.esmaMeaning
    return i
  }

  func namesToday(_ date: Date = AppClock.now()) -> ([NameSuggestion], [NameSuggestion]) {
    let d = DateUtil.dayOfYear(date)
    func pick(_ list: [NameSuggestion]) -> [NameSuggestion] {
      (0..<3).map { list[(d * 3 + $0) % list.count] }.map { n in
        L10n.isEnglish ? NameSuggestion(name: n.name, meaning: english.nameMeanings[n.name] ?? n.meaning) : n
      }
    }
    return (pick(girls), pick(boys))
  }

  func iftarMenu(day: Int) -> RamadanMenu {
    let n = iftarMenus.count
    let m = iftarMenus[((day - 1) % n + n) % n]
    guard L10n.isEnglish else { return m }
    return RamadanMenu(day: m.day, soup: english.dish(m.soup), mainDish: english.dish(m.mainDish), sideDish: english.dish(m.sideDish), dessert: english.dish(m.dessert))
  }

  func sahurMenu(day: Int) -> SahurMenu {
    let n = sahurMenus.count
    return sahurMenus[((day - 1) % n + n) % n]
  }

  func tipForDay(_ day: Int) -> Bi {
    let n = dailyTips.count
    return dailyTips[((day - 1) % n + n) % n]
  }
}

extension Array {
  subscript(safe i: Int) -> Element? { indices.contains(i) ? self[i] : nil }
}
