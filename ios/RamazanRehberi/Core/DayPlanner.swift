import Foundation

/// Gün planlayıcının hesap kısmı. Yalnızca dakikalarla çalışır (gün başlangıcından itibaren);
/// arayüz, takvim ve depolama bilmez, bu yüzden birim testleriyle birebir denenir.
///
/// Fikir: her farz namazın bir vakit aralığı vardır (ör. öğle, ikindiye kadar). Kişinin dolu saatleri
/// bu aralıktan çıkarılır ve kalan boşluklardan, kişinin alışkanlığına en yakın olanı önerilir.

/// Kişinin dolu olduğu bir zaman dilimi. [start]/[end] planlanan günün başından dakika; gece yarısını aşan
/// bloklar için negatif ya da 1440'tan büyük olabilir.
struct BusyBlock: Codable, Hashable, Identifiable {
  enum Source: String, Codable { case routine, oneOff, calendar }
  var id: String
  var title: String
  var start: Int
  var end: Int
  var source: Source = .routine
}

struct MinuteRange: Hashable {
  var start: Int
  var end: Int
  var length: Int { max(0, end - start) }
}

struct PrayerWindow: Hashable {
  let vakit: FarzVakit
  let start: Int
  let end: Int

  /// Günün beş vakit aralığı. Sabah güneş doğunca, yatsı ertesi günün imsakında biter.
  static func all(_ t: PrayerTimes, nextImsak: String? = nil) -> [PrayerWindow] {
    let m = t.all.map { PrayerTimeUtils.minutes($0) }
    // Yüksek enlemlerde yatsı gece yarısından sonraya kalabilir (00:30 → 1470)
    let isha = m[5] < m[4] ? m[5] + 1440 : m[5]
    let next = PrayerTimeUtils.minutes(nextImsak ?? t.imsak) + 1440
    return [
      PrayerWindow(vakit: .sabah, start: m[0], end: m[1]),
      PrayerWindow(vakit: .ogle, start: m[2], end: m[3]),
      PrayerWindow(vakit: .ikindi, start: m[3], end: m[4]),
      PrayerWindow(vakit: .aksam, start: m[4], end: isha),
      PrayerWindow(vakit: .yatsi, start: isha, end: max(isha + 1, next)),
    ]
  }
}

enum SlotState: String {
  case free       // rahat boşluk var
  case tight      // boşluk var ama dar
  case conflict   // vakit boyunca dolu: kısa bir ara gerekiyor
  case passed     // vakit çıktı
}

struct PlanSlot: Identifiable, Hashable {
  let window: PrayerWindow
  var start: Int
  var end: Int
  var state: SlotState
  /// Vakit aralığına düşen dolu bloklar (sıralı)
  var busy: [BusyBlock]
  /// Vakit aralığında kalan boş dakika
  var freeMinutes: Int
  /// Önerilen saatin içinde bulunduğu boşluğun sonu
  var gapEnd: Int
  /// Bu boşluğa yerleştirilen kaza namazı sayısı
  var qada: Int = 0
  var isFriday: Bool = false

  var vakit: FarzVakit { window.vakit }
  var id: Int { vakit.rawValue }
  /// Önerilen saat bir işin hemen bitişindeyse o iş
  var follows: BusyBlock? { state == .conflict ? nil : busy.filter { $0.end <= start && start - $0.end <= 5 }.max { $0.end < $1.end } }
  /// Önerilen saatten sonra başlayan ilk iş
  var before: BusyBlock? { state == .conflict ? nil : busy.filter { $0.start >= end }.min { $0.start < $1.start } }
  /// Boşluk yokken önerilen ara hangi işin içine düşüyor
  var interrupts: BusyBlock? { state == .conflict ? busy.first { $0.start <= start && $0.end > start } ?? busy.first : nil }
}

struct PlanOptions {
  /// Abdest ve hazırlık dahil bir namaz için ayrılan süre (dakika)
  var duration = 15
  /// Bir kaza namazı için eklenen süre
  var qadaMinutes = 8
  /// Güne yerleştirilecek kaza sayısı
  var qadaPerDay = 0
  /// Kişinin vakit girdikten sonra alışılmış gecikmesi (dakika); yoksa [defaultDelay]
  var usualDelay: [FarzVakit: Int] = [:]
  var defaultDelay = 10
  /// Cuma günü öğle vaktinde camiye gidiliyor: vakit girer girmez, daha uzun süre
  var friday = false
  var fridayDuration = 45

  /// Bundan kısa boşluğa namaz yerleştirilmez
  var shortest: Int { max(8, duration / 2) }
}

struct DayPlan {
  var slots: [PlanSlot]
  /// Gün içindeki bütün dolu bloklar (birleştirilmemiş, sıralı)
  var busy: [BusyBlock]

  func slot(_ v: FarzVakit) -> PlanSlot? { slots.first { $0.vakit == v } }
  var conflicts: [PlanSlot] { slots.filter { $0.state == .conflict } }
  /// Henüz kılınmamış, vakti çıkmamış ilk namaz
  func next(prayed: Set<FarzVakit>, now: Int) -> PlanSlot? {
    slots.first { !prayed.contains($0.vakit) && $0.window.end > now }
  }
}

enum DayPlanner {
  /// Aralıktan dolu blokları çıkarır; kalan boşlukları sırayla verir.
  static func freeGaps(in w: MinuteRange, busy: [BusyBlock]) -> [MinuteRange] {
    var gaps: [MinuteRange] = []
    var cursor = w.start
    for b in busy.sorted(by: { ($0.start, $0.end) < ($1.start, $1.end) }) where b.end > w.start && b.start < w.end && b.end > b.start {
      if b.start > cursor { gaps.append(MinuteRange(start: cursor, end: min(b.start, w.end))) }
      cursor = max(cursor, b.end)
      if cursor >= w.end { break }
    }
    if cursor < w.end { gaps.append(MinuteRange(start: cursor, end: w.end)) }
    return gaps.filter { $0.length > 0 }
  }

  /// [now]: bugün planlanıyorsa şu anki dakika (geçmişe öneri yapılmaz); başka günlerde nil.
  static func plan(windows: [PrayerWindow], busy: [BusyBlock], options o: PlanOptions, now: Int? = nil,
                   prayed: Set<FarzVakit> = []) -> DayPlan {
    let sorted = busy.filter { $0.end > $0.start }.sorted { ($0.start, $0.end) < ($1.start, $1.end) }
    var slots = windows.map { place($0, busy: sorted, options: o, now: prayed.contains($0.vakit) ? nil : now) }
    if o.qadaPerDay > 0 {
      // Kazalar, içinde en çok yer olan boşluklara; her vakte en fazla bir tane
      var left = o.qadaPerDay
      let order = slots.indices
        .filter { slots[$0].state == .free && slots[$0].gapEnd - slots[$0].end >= o.qadaMinutes }
        .sorted { slots[$0].gapEnd - slots[$0].end > slots[$1].gapEnd - slots[$1].end }
      for i in order where left > 0 {
        slots[i].qada = 1
        slots[i].end += o.qadaMinutes
        left -= 1
      }
    }
    return DayPlan(slots: slots, busy: sorted)
  }

  private static func place(_ w: PrayerWindow, busy: [BusyBlock], options o: PlanOptions, now: Int?) -> PlanSlot {
    let friday = o.friday && w.vakit == .ogle
    let duration = min(friday ? o.fridayDuration : o.duration, max(1, w.end - w.start))
    let inside = busy.filter { $0.end > w.start && $0.start < w.end }
    let preferred = min(w.start + (friday ? 0 : max(0, o.usualDelay[w.vakit] ?? o.defaultDelay)), w.end - duration)
    let from = max(w.start, now ?? w.start)
    if from >= w.end {
      return PlanSlot(window: w, start: preferred, end: preferred + duration, state: .passed, busy: inside, freeMinutes: 0, gapEnd: w.end, isFriday: friday)
    }
    let gaps = freeGaps(in: MinuteRange(start: from, end: w.end), busy: inside)
    let free = gaps.reduce(0) { $0 + $1.length }

    // Tam süre sığan boşluklar içinde alışılmış saate en yakın başlangıç
    var best: (start: Int, gap: MinuteRange)?
    for g in gaps where g.length >= duration {
      let s = min(max(preferred, g.start), g.end - duration)
      if best == nil || abs(s - preferred) < abs(best!.start - preferred) { best = (s, g) }
    }
    if let b = best {
      let state: SlotState = free < duration * 2 && !friday ? .tight : .free
      return PlanSlot(window: w, start: b.start, end: b.start + duration, state: state, busy: inside, freeMinutes: free, gapEnd: b.gap.end, isFriday: friday)
    }
    // Tam süre sığmıyor ama kısa bir boşluk var
    if let g = gaps.max(by: { $0.length < $1.length }), g.length >= o.shortest {
      return PlanSlot(window: w, start: g.start, end: g.end, state: .tight, busy: inside, freeMinutes: free, gapEnd: g.end, isFriday: friday)
    }
    // Boşluk yok: alışılmış saatte kısa ara önerilir
    let s = max(from, min(preferred, w.end - duration))
    return PlanSlot(window: w, start: s, end: min(s + duration, w.end), state: .conflict, busy: inside, freeMinutes: free, gapEnd: w.end, isFriday: friday)
  }

  // MARK: Kaza temposu

  /// Günde [perDay] kaza ile [remaining] borcun biteceği gün sayısı (borç ya da tempo yoksa nil).
  static func qadaDays(remaining: Int, perDay: Int) -> Int? {
    guard remaining > 0, perDay > 0 else { return nil }
    return (remaining + perDay - 1) / perDay
  }

  // MARK: Kişisel ritim

  /// Son işaretlemelerin ortancası; en az [minimum] kayıt yoksa nil.
  static func medianDelay(_ delays: [Int], minimum: Int = 5) -> Int? {
    guard delays.count >= minimum else { return nil }
    let s = delays.sorted()
    return s.count % 2 == 1 ? s[s.count / 2] : (s[s.count / 2 - 1] + s[s.count / 2]) / 2
  }

  // MARK: Yazım

  /// Dakikayı "HH:mm" yazar; ertesi güne taşan dakikalar başa sarar (1470 → 00:30).
  static func clock(_ minute: Int) -> String {
    let m = ((minute % 1440) + 1440) % 1440
    return String(format: "%02d:%02d", m / 60, m % 60)
  }

  /// Plan dakikasının gerçek tarihi. Saat bileşenleriyle kurulur, yaz saati geçişinde kaymaz.
  static func date(_ minute: Int, on day: Date) -> Date {
    let dayShift = Int((Double(minute) / 1440).rounded(.down))
    let m = minute - dayShift * 1440
    let base = DateUtil.addDays(dayShift, to: DateUtil.startOfDay(day))
    return DateUtil.cal.date(bySettingHour: m / 60, minute: m % 60, second: 0, of: base) ?? base.addingTimeInterval(Double(m) * 60)
  }

  /// [date]'in, [day] gününün başından dakikası (ertesi gün için 1440+).
  static func minute(_ date: Date, on day: Date) -> Int {
    let shift = DateUtil.cal.dateComponents([.day], from: DateUtil.startOfDay(day), to: DateUtil.startOfDay(date)).day ?? 0
    let c = DateUtil.cal.dateComponents([.hour, .minute], from: date)
    return shift * 1440 + (c.hour ?? 0) * 60 + (c.minute ?? 0)
  }
}
