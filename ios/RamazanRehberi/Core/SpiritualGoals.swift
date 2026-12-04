import Foundation

/// Kişisel manevi hedefler (teravih, sadaka, iyilik, dua … + kullanıcının ekledikleri).
/// Namaz, Kur'an ve zikir burada TUTULMAZ: onlar PrayerLog / DailyLog'dan sayılır (aynı ibadet iki yerde girilmez).
/// Kayıtlar yalnız cihazda; yalnız eklenir. Biçim:
///  - spiritual_goals_v1:          [Goal] (JSON)
///  - spiritual_goal_progress_v1:  [ "YYYY-MM-DD": [goalId: adet] ]
///  - ramadan_day_notes_v1:        [ "YYYY-MM-DD": not ]
struct SpiritualGoal: Codable, Identifiable, Hashable {
  var id: String
  var title: String
  var emoji: String
  /// Günlük hedef adedi (1 = işaretle-geç)
  var target: Int
  var active: Bool
}

enum SpiritualGoals {
  static let goalsKey = "spiritual_goals_v1"
  static let progressKey = "spiritual_goal_progress_v1"
  static let notesKey = "ramadan_day_notes_v1"
  static var d: UserDefaults { .standard }

  static var presets: [SpiritualGoal] {
    let en = L10n.isEnglish
    return [
      SpiritualGoal(id: "teravih", title: en ? "Tarawih prayer" : "Teravih namazı", emoji: "🕌", target: 1, active: true),
      SpiritualGoal(id: "dua", title: en ? "Make a dua" : "Dua et", emoji: "🤲", target: 1, active: true),
      SpiritualGoal(id: "sadaka", title: en ? "Give charity" : "Sadaka ver", emoji: "💝", target: 1, active: true),
      SpiritualGoal(id: "iyilik", title: en ? "Do a good deed" : "Bir iyilik yap", emoji: "🌱", target: 1, active: true),
    ]
  }

  static func all() -> [SpiritualGoal] {
    guard let data = d.data(forKey: goalsKey), let list = try? JSONDecoder().decode([SpiritualGoal].self, from: data) else { return presets }
    return list
  }

  static func active() -> [SpiritualGoal] { all().filter(\.active) }

  static func save(_ list: [SpiritualGoal]) {
    if let data = try? JSONEncoder().encode(list) { d.set(data, forKey: goalsKey) }
    changed()
  }

  static func progress(_ id: String, on key: String) -> Int {
    ((d.dictionary(forKey: progressKey) as? [String: [String: Int]])?[key] ?? [:])[id] ?? 0
  }

  static func set(_ id: String, on key: String, value: Int) {
    var m = (d.dictionary(forKey: progressKey) as? [String: [String: Int]]) ?? [:]
    var day = m[key] ?? [:]
    day[id] = value > 0 ? value : nil
    m[key] = day.isEmpty ? nil : day
    d.set(m, forKey: progressKey)
    changed()
  }

  /// Dokununca bir artır; hedefe ulaştıysa sıfırla (işaretle / geri al).
  static func step(_ g: SpiritualGoal, on key: String) {
    let v = progress(g.id, on: key)
    set(g.id, on: key, value: v >= g.target ? 0 : v + 1)
  }

  /// O gün tamamlanan / toplam etkin hedef.
  static func completed(on key: String) -> (done: Int, total: Int) {
    let list = active()
    return (list.filter { progress($0.id, on: key) >= $0.target }.count, list.count)
  }

  static func note(on key: String) -> String { (d.dictionary(forKey: notesKey) as? [String: String])?[key] ?? "" }

  static func setNote(_ text: String, on key: String) {
    var m = (d.dictionary(forKey: notesKey) as? [String: String]) ?? [:]
    let t = text.trimmingCharacters(in: .whitespacesAndNewlines)
    m[key] = t.isEmpty ? nil : t
    d.set(m, forKey: notesKey)
  }

  private static func changed() {
    if Thread.isMainThread { AppData.shared.dailyLogVersion += 1 }
    else { DispatchQueue.main.async { AppData.shared.dailyLogVersion += 1 } }
  }
}

/// Bir günün Ramazan özeti: namaz, Kur'an, zikir ve kişisel hedefler (gerçek kayıtlardan).
struct RamadanDayScore {
  let namaz: Int
  let pages: Int
  let zikir: Int
  let goalsDone: Int
  let goalsTotal: Int

  init(key: String) {
    namaz = PrayerLog.count(on: key)
    pages = DailyLog.pages(on: key)
    zikir = DailyLog.zikir(on: key)
    let g = SpiritualGoals.completed(on: key)
    goalsDone = g.done
    goalsTotal = g.total
  }

  /// 0…1: dört alanın ortalaması (namaz x/5, Kur'an ve zikir hedefe oranla, kişisel hedefler).
  var fraction: Double {
    var parts = [Double(namaz) / 5,
                 min(1, Double(pages) / Double(DailyLog.quranGoal)),
                 min(1, Double(zikir) / Double(DailyLog.zikirGoal))]
    if goalsTotal > 0 { parts.append(Double(goalsDone) / Double(goalsTotal)) }
    return parts.reduce(0, +) / Double(parts.count)
  }

  var isEmpty: Bool { namaz == 0 && pages == 0 && zikir == 0 && goalsDone == 0 }
}
