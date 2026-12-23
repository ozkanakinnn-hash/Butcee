import Foundation

/// Günlük ibadet kayıtları: okunan Kur'an sayfaları ve günlük zikir sayısı.
/// Yalnız EKLEME yapar; mevcut kayıtlar (hatim, toplam zikir) değişmez. Biçim:
///  - daily_quran_pages_v1: [ "YYYY-MM-DD": [sayfa no] ]  (aynı sayfa bir gün içinde bir kez sayılır)
///  - daily_zikir_v1:       [ "YYYY-MM-DD": adet ]
enum DailyLog {
  static let quranKey = "daily_quran_pages_v1"
  static let zikirKey = "daily_zikir_v1"
  static let quranGoalKey = "goal_quran_pages"
  static let zikirGoalKey = "goal_zikir"
  static var d: UserDefaults { .standard }

  static var quranGoal: Int { let v = d.integer(forKey: quranGoalKey); return v > 0 ? v : 10 }
  static var zikirGoal: Int { let v = d.integer(forKey: zikirGoalKey); return v > 0 ? v : 99 }

  static func pages(on key: String) -> Int { ((d.dictionary(forKey: quranKey) as? [String: [Int]])?[key] ?? []).count }
  static func zikir(on key: String) -> Int { (d.dictionary(forKey: zikirKey) as? [String: Int])?[key] ?? 0 }

  static func recordPage(_ page: Int, now: Date = AppClock.now()) {
    guard page > 0 else { return }
    let k = DateUtil.dateKey(now)
    var m = (d.dictionary(forKey: quranKey) as? [String: [Int]]) ?? [:]
    var set = Set(m[k] ?? [])
    guard set.insert(page).inserted else { return }
    m[k] = set.sorted()
    d.set(prune(m), forKey: quranKey)
    changed()
  }

  static func addZikir(_ n: Int = 1, now: Date = AppClock.now()) {
    let k = DateUtil.dateKey(now)
    var m = (d.dictionary(forKey: zikirKey) as? [String: Int]) ?? [:]
    m[k, default: 0] += n
    d.set(prune(m), forKey: zikirKey)
    changed()
  }

  /// 400 günden eski kayıtlar atılır (UserDefaults küçük kalsın). Ramazan arşivi için yeterli (bir önceki Ramazan dahil).
  private static func prune<V>(_ m: [String: V]) -> [String: V] {
    guard m.count > 400, let c = DateUtil.cal.date(byAdding: .day, value: -400, to: Date()) else { return m }
    let ck = DateUtil.dateKey(c)
    return m.filter { $0.key >= ck }
  }

  private static func changed() {
    if Thread.isMainThread { AppData.shared.dailyLogVersion += 1 }
    else { DispatchQueue.main.async { AppData.shared.dailyLogVersion += 1 } }
  }
}
