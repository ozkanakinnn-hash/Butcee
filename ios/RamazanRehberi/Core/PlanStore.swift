import Foundation

/// Kişinin elle girdiği dolu saatler: haftalık (iş, okul, kurs) ya da tek günlük.
struct PlanBlock: Codable, Hashable, Identifiable {
  var id = UUID().uuidString
  var title: String
  var start: Int          // dakika
  var end: Int            // start'tan küçükse ertesi güne taşar (gece vardiyası)
  var breakStart: Int?    // mola (boş sayılır)
  var breakEnd: Int?
  /// Calendar.weekday (1 Pazar … 7 Cumartesi); tek günlükte boş
  var weekdays: [Int] = []
  /// Tek günlükse "YYYY-MM-DD"
  var date: String?

  func applies(on day: Date) -> Bool {
    if let date { return date == DateUtil.dateKey(day) }
    return weekdays.contains(DateUtil.cal.component(.weekday, from: day))
  }

  /// Bloğun, başladığı günün dakikalarıyla dolu parçaları (mola varsa iki parça).
  var ranges: [MinuteRange] {
    let e = end <= start ? end + 1440 : end
    guard var bs = breakStart, var be = breakEnd else { return [MinuteRange(start: start, end: e)] }
    if bs < start { bs += 1440; be += 1440 }
    if be < bs { be += 1440 }
    guard be > bs, bs < e else { return [MinuteRange(start: start, end: e)] }
    return [MinuteRange(start: start, end: bs), MinuteRange(start: min(be, e), end: e)].filter { $0.length > 0 }
  }
}

/// Planın kalıcı ayarları ve verisi. App Group'ta durur: uygulama, widget, Siri ve bildirimler aynı planı görür.
enum PlanStore {
  static let blocksKey = "plan_blocks_v1"
  static let calendarKey = "plan_calendar_busy_v1"
  static let calendarOnKey = "plan_calendar_on"
  static let delaysKey = "plan_delays_v1"
  static let durationKey = "plan_duration"
  static let fridayKey = "plan_friday"
  static let qadaPaceKey = "plan_qada_pace"
  static let qadaLeftKey = "plan_qada_left"

  private static var d: UserDefaults { Shared.defaults }

  static var blocks: [PlanBlock] {
    get { d.data(forKey: blocksKey).flatMap { try? JSONDecoder().decode([PlanBlock].self, from: $0) } ?? [] }
    set { d.set(try? JSONEncoder().encode(newValue), forKey: blocksKey) }
  }

  /// Telefon takviminden okunan dolu saatler: gün → bloklar (yalnız önümüzdeki günler, cihazda kalır).
  static var calendarBusy: [String: [BusyBlock]] {
    get { d.data(forKey: calendarKey).flatMap { try? JSONDecoder().decode([String: [BusyBlock]].self, from: $0) } ?? [:] }
    set { d.set(try? JSONEncoder().encode(newValue), forKey: calendarKey) }
  }

  static var duration: Int {
    get { let v = d.integer(forKey: durationKey); return v == 0 ? 15 : v }
    set { d.set(newValue, forKey: durationKey) }
  }
  static var fridayMosque: Bool {
    get { d.bool(forKey: fridayKey) }
    set { d.set(newValue, forKey: fridayKey) }
  }
  static var qadaPace: Int {
    get { d.integer(forKey: qadaPaceKey) }
    set { d.set(newValue, forKey: qadaPaceKey) }
  }
  static var qadaLeft: Int {
    get { d.integer(forKey: qadaLeftKey) }
    set { d.set(newValue, forKey: qadaLeftKey) }
  }

  /// Kişi planı kurmuş mu (dolu saat girmiş ya da takvimini bağlamış)
  static var isSetUp: Bool { !blocks.isEmpty || d.bool(forKey: calendarOnKey) }

  // MARK: Dolu saatler

  /// Günün dolu blokları. Dünkü gece vardiyasının sabaha sarkan parçası ve ertesi sabahın erken işi de dahildir
  /// (yatsı vakti ertesi imsaka kadar sürer).
  static func busy(on day: Date, blocks: [PlanBlock]? = nil, calendar: [String: [BusyBlock]]? = nil) -> [BusyBlock] {
    let all = blocks ?? self.blocks
    let cal = calendar ?? self.calendarBusy
    var out: [BusyBlock] = []
    for shift in -1...1 {
      let that = DateUtil.addDays(shift, to: day)
      let off = shift * 1440
      for b in all where b.applies(on: that) {
        for (i, r) in b.ranges.enumerated() {
          out.append(BusyBlock(id: "\(b.id)_\(shift)_\(i)", title: b.title, start: r.start + off, end: r.end + off,
                               source: b.date == nil ? .routine : .oneOff))
        }
      }
      for e in cal[DateUtil.dateKey(that)] ?? [] {
        out.append(BusyBlock(id: "\(e.id)_\(shift)", title: e.title, start: e.start + off, end: e.end + off, source: .calendar))
      }
    }
    return out.filter { $0.end > 0 && $0.start < 1440 + 6 * 60 }.sorted { ($0.start, $0.end) < ($1.start, $1.end) }
  }

  // MARK: Plan

  static func options(for day: Date) -> PlanOptions {
    var o = PlanOptions()
    o.duration = duration
    o.usualDelay = usualDelays()
    o.friday = fridayMosque && DateUtil.cal.component(.weekday, from: day) == 6
    o.qadaPerDay = min(qadaPace, qadaLeft)
    return o
  }

  /// [now] verilirse ve [day] bugünse, öneriler şu andan sonrasına kurulur.
  static func plan(for day: Date, now: Date? = nil) -> DayPlan {
    let times = PrayerCache.timesFor(date: day)
    let next = PrayerCache.timesFor(date: DateUtil.addDays(1, to: day))
    let minute = now.map { DayPlanner.minute($0, on: day) }
    return DayPlanner.plan(windows: PrayerWindow.all(times, nextImsak: next.imsak), busy: busy(on: day), options: options(for: day),
                           now: minute.flatMap { $0 >= 0 ? $0 : nil }, prayed: PrayerLog.prayed(on: DateUtil.dateKey(day)))
  }

  /// "Şimdi"nin ait olduğu plan günü: imsaktan önce hâlâ dünün planı (yatsı) sürer.
  static func planDay(now: Date) -> Date {
    let imsak = PrayerTimeUtils.minutes(PrayerCache.timesFor(date: now).imsak)
    return DayPlanner.minute(now, on: now) < imsak ? DateUtil.addDays(-1, to: now) : now
  }

  /// Sıradaki namaz ve günü: bugün kalmadıysa ertesi günün sabahı.
  static func next(now: Date) -> (slot: PlanSlot, day: Date)? {
    let day = planDay(now: now)
    let p = plan(for: day, now: now)
    if let s = p.next(prayed: PrayerLog.prayed(on: DateUtil.dateKey(day)), now: DayPlanner.minute(now, on: day)) { return (s, day) }
    let tomorrow = DateUtil.addDays(1, to: day)
    return plan(for: tomorrow, now: now).slots.first.map { ($0, tomorrow) }
  }

  // MARK: Kişisel ritim ("kıldım" işaretlerinin vakte göre gecikmesi)

  /// vakit → gün → gecikme (dakika)
  static var delays: [String: [String: Int]] {
    get { (d.dictionary(forKey: delaysKey) as? [String: [String: Int]]) ?? [:] }
    set { d.set(newValue, forKey: delaysKey) }
  }

  /// İşaret, vakit çıkmadan konduysa gecikmesi kaydedilir; sonradan toplu işaretleme ritmi bozmaz.
  static func recordMark(_ v: FarzVakit, dateKey: String, prayed: Bool, now: Date = Date()) {
    guard let day = DateUtil.date(fromKey: dateKey) else { return }
    var all = delays
    var mine = all[v.kazaKey] ?? [:]
    if prayed {
      guard mine[dateKey] == nil else { return }
      let next = PrayerCache.timesFor(date: DateUtil.addDays(1, to: day)).imsak
      let w = PrayerWindow.all(PrayerCache.timesFor(date: day), nextImsak: next)[v.rawValue]
      let m = DayPlanner.minute(now, on: day)
      guard m >= w.start, m < w.end else { return }
      mine[dateKey] = m - w.start
      for old in mine.keys.sorted().dropLast(21) { mine[old] = nil }
    } else {
      mine[dateKey] = nil
    }
    all[v.kazaKey] = mine
    delays = all
  }

  /// Vakit başına alışılmış başlangıç gecikmesi. İşaret namazdan sonra konduğu için namaz süresi düşülür.
  static func usualDelays() -> [FarzVakit: Int] {
    let all = delays
    var out: [FarzVakit: Int] = [:]
    for v in FarzVakit.allCases {
      if let m = DayPlanner.medianDelay(Array((all[v.kazaKey] ?? [:]).values)) { out[v] = max(0, m - duration) }
    }
    return out
  }
}

/// Plan cümleleri (uygulama, widget, bildirim ve Siri aynı metni kullanır).
enum PlanText {
  private static func tr(_ a: String, _ b: String) -> String { L10n.isEnglish ? b : a }

  static func name(_ s: PlanSlot) -> String { s.isFriday ? tr("Cuma", "Jumu'ah") : s.vakit.name }

  static func time(_ s: PlanSlot) -> String { "\(DayPlanner.clock(s.start))–\(DayPlanner.clock(s.end))" }

  static func state(_ s: PlanSlot) -> String {
    switch s.state {
    case .free: return tr("Uygun", "Free")
    case .tight: return tr("Dar", "Tight")
    case .conflict: return tr("Ara gerek", "Break needed")
    case .passed: return tr("Vakit çıktı", "Time over")
    }
  }

  /// Önerinin nedeni, tek cümle.
  static func reason(_ s: PlanSlot) -> String {
    let len = s.end - s.start
    switch s.state {
    case .passed:
      return tr("Vakit \(DayPlanner.clock(s.window.end)) itibarıyla çıktı.", "The time ended at \(DayPlanner.clock(s.window.end)).")
    case .conflict:
      if let b = s.interrupts {
        return tr("Vakit boyunca dolusun. “\(b.title)” sırasında \(len) dakikalık ara gerekiyor.",
                  "You are busy the whole time. You need a \(len)-minute break during “\(b.title)”.")
      }
      return tr("Vaktin sonuna yetişmek için hemen başla.", "Start now to make it before the time ends.")
    case .tight, .free:
      if let f = s.follows, let b = s.before {
        return tr("“\(f.title)” ile “\(b.title)” arasındaki boşluk.", "The gap between “\(f.title)” and “\(b.title)”.")
      }
      if let f = s.follows { return tr("“\(f.title)” \(DayPlanner.clock(f.end)) bitince.", "Right after “\(f.title)” ends at \(DayPlanner.clock(f.end)).") }
      if let b = s.before { return tr("“\(b.title)” \(DayPlanner.clock(b.start)) başlamadan önce.", "Before “\(b.title)” starts at \(DayPlanner.clock(b.start)).") }
      if s.busy.isEmpty { return tr("Bu vakitte başka işin yok.", "Nothing else in this time.") }
      if s.freeMinutes >= 120 {
        let h = s.freeMinutes / 60
        return tr("Bu vakitte \(h) saatten uzun boşluğun var.", "You have more than \(h) free hours in this time.")
      }
      return tr("Bu vakitte \(s.freeMinutes) dakika boşluğun var.", "You have \(s.freeMinutes) free minutes in this time.")
    }
  }

  static func qada(_ s: PlanSlot) -> String? { s.qada > 0 ? tr("+ \(s.qada) kaza", "+ \(s.qada) qada") : nil }

  /// Günün özeti: "Öğle 13:34, İkindi 18:00, Akşam için ara gerek".
  static func summary(_ p: DayPlan) -> String {
    p.slots.filter { $0.vakit != .sabah }.map { s in
      s.state == .conflict ? tr("\(name(s)) için ara gerek", "\(name(s)) needs a break") : "\(name(s)) \(DayPlanner.clock(s.start))"
    }.joined(separator: ", ")
  }
}
