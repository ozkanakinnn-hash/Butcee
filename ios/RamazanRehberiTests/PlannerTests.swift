import XCTest
@testable import RamazanRehberi

/// Gün planlayıcı: dolu saatler, öneri saati, kaza yerleşimi, kişisel ritim ve gece vardiyası.
final class PlannerTests: XCTestCase {

  private let suite = "akin.ai2.tests.planner"
  private var saved: UserDefaults!

  override func setUp() {
    super.setUp()
    L10n.current = "tr"
    saved = Shared.defaults
    UserDefaults.standard.removePersistentDomain(forName: suite)
    Shared.defaults = UserDefaults(suiteName: suite)!
  }

  override func tearDown() {
    UserDefaults.standard.removePersistentDomain(forName: suite)
    Shared.defaults = saved
    super.tearDown()
  }

  private func date(_ y: Int, _ m: Int, _ d: Int, _ h: Int = 12, _ min: Int = 0) -> Date {
    DateUtil.cal.date(from: DateComponents(year: y, month: m, day: d, hour: h, minute: min))!
  }

  private func times(_ key: String) -> PrayerTimes {
    PrayerTimes(imsak: "06:00", gunes: "07:30", ogle: "13:00", ikindi: "15:45", aksam: "18:15", yatsi: "19:30",
                dateStr: key, city: "İstanbul", district: "Fatih", source: PrayerTimes.sourceDiyanet)
  }

  private var windows: [PrayerWindow] { PrayerWindow.all(times("2030-01-09")) }

  private func m(_ s: String) -> Int { PrayerTimeUtils.minutes(s) }

  private func busy(_ a: String, _ b: String, _ title: String = "İş") -> BusyBlock {
    BusyBlock(id: "\(title)\(a)", title: title, start: m(a), end: m(b))
  }

  func testEmptyDayUsesUsualDelay() {
    var o = PlanOptions()
    o.usualDelay = [.ikindi: 40]
    let p = DayPlanner.plan(windows: windows, busy: [], options: o)
    XCTAssertEqual(p.slots.count, 5)
    XCTAssertTrue(p.slots.allSatisfy { $0.state == .free })
    XCTAssertEqual(PlanText.time(p.slot(.ogle)!), "13:10–13:25")
    XCTAssertEqual(PlanText.time(p.slot(.ikindi)!), "16:25–16:40")
    XCTAssertEqual(p.slot(.yatsi)!.window.end, 1440 + 360, "Yatsı ertesi imsaka kadar sürer")
  }

  func testSlotGoesIntoGap() {
    // Mola 12:30–13:30, sonra 18:00'e kadar iş: öğle molaya, ikindi iş çıkışına düşer
    let b = [busy("09:00", "12:30"), busy("13:30", "18:00")]
    let p = DayPlanner.plan(windows: windows, busy: b, options: PlanOptions())
    XCTAssertEqual(PlanText.time(p.slot(.ogle)!), "13:10–13:25")
    XCTAssertEqual(p.slot(.ogle)!.before?.start, m("13:30"))
    XCTAssertEqual(PlanText.time(p.slot(.ikindi)!), "18:00–18:15")
    XCTAssertEqual(p.slot(.ikindi)!.state, .tight, "İkindi için yalnız 15 dakika var")
    XCTAssertEqual(p.slot(.ikindi)!.follows?.end, m("18:00"))
  }

  func testFullWindowNeedsBreak() {
    let p = DayPlanner.plan(windows: windows, busy: [busy("15:00", "18:30", "Toplantı")], options: PlanOptions())
    let s = p.slot(.ikindi)!
    XCTAssertEqual(s.state, .conflict)
    XCTAssertEqual(s.interrupts?.title, "Toplantı")
    XCTAssertEqual(p.conflicts.map(\.vakit), [.ikindi])
    XCTAssertTrue(PlanText.reason(s).contains("Toplantı"))
    XCTAssertGreaterThanOrEqual(s.start, s.window.start)
    XCTAssertLessThanOrEqual(s.end, s.window.end)
  }

  func testShortGapIsTight() {
    let p = DayPlanner.plan(windows: windows, busy: [busy("12:00", "14:00"), busy("14:10", "17:00")], options: PlanOptions())
    let s = p.slot(.ogle)!
    XCTAssertEqual(s.state, .tight)
    XCTAssertEqual(PlanText.time(s), "14:00–14:10")
  }

  func testOverlappingBlocksAreMerged() {
    let gaps = DayPlanner.freeGaps(in: MinuteRange(start: 0, end: 100),
                                   busy: [BusyBlock(id: "a", title: "", start: 10, end: 50), BusyBlock(id: "b", title: "", start: 20, end: 30),
                                          BusyBlock(id: "c", title: "", start: 45, end: 60), BusyBlock(id: "d", title: "", start: 90, end: 140)])
    XCTAssertEqual(gaps, [MinuteRange(start: 0, end: 10), MinuteRange(start: 60, end: 90)])
  }

  func testReplansFromNow() {
    // Öğle önerisi 13:10'du; saat 14:20 olduysa öneri şimdiye taşınır. Kılındıysa taşınmaz.
    let late = DayPlanner.plan(windows: windows, busy: [], options: PlanOptions(), now: m("14:20"))
    XCTAssertEqual(late.slot(.ogle)!.start, m("14:20"))
    XCTAssertEqual(late.slot(.sabah)!.state, .passed)
    let done = DayPlanner.plan(windows: windows, busy: [], options: PlanOptions(), now: m("14:20"), prayed: [.ogle])
    XCTAssertEqual(done.slot(.ogle)!.start, m("13:10"))
    XCTAssertEqual(late.next(prayed: [.ogle], now: m("14:20"))?.vakit, .ikindi)
    // Vaktin bitimine 5 dakika kala öneri vakti aşmaz
    let last = DayPlanner.plan(windows: windows, busy: [], options: PlanOptions(), now: m("15:40")).slot(.ogle)!
    XCTAssertEqual(last.start, m("15:40"))
    XCTAssertLessThanOrEqual(last.end, last.window.end)
  }

  func testQadaIsPlacedInWideGaps() {
    var o = PlanOptions()
    o.qadaPerDay = 2
    let p = DayPlanner.plan(windows: windows, busy: [busy("15:00", "18:30", "Toplantı")], options: o)
    XCTAssertEqual(p.slots.reduce(0) { $0 + $1.qada }, 2)
    XCTAssertEqual(p.slot(.ikindi)!.qada, 0, "Boşluğu olmayan vakte kaza konmaz")
    XCTAssertEqual(p.slot(.yatsi)!.end - p.slot(.yatsi)!.start, 23)
    XCTAssertEqual(DayPlanner.qadaDays(remaining: 29, perDay: 2), 15)
    XCTAssertNil(DayPlanner.qadaDays(remaining: 0, perDay: 2))
    XCTAssertNil(DayPlanner.qadaDays(remaining: 5, perDay: 0))
  }

  func testFridayAtMosque() {
    var o = PlanOptions()
    o.friday = true
    let s = DayPlanner.plan(windows: windows, busy: [], options: o).slot(.ogle)!
    XCTAssertEqual(PlanText.time(s), "13:00–13:45")
    XCTAssertEqual(PlanText.name(s), "Cuma")
  }

  func testRoutineBlocksBreakAndNightShift() {
    let wed = date(2030, 1, 9)  // Çarşamba
    XCTAssertEqual(DateUtil.cal.component(.weekday, from: wed), 4)
    let work = PlanBlock(title: "İş", start: m("09:00"), end: m("18:00"), breakStart: m("12:30"), breakEnd: m("13:30"), weekdays: [2, 3, 4, 5, 6])
    let b = PlanStore.busy(on: wed, blocks: [work], calendar: [:]).filter { $0.start >= 0 && $0.start < 1440 }
    XCTAssertEqual(b.map { [$0.start, $0.end] }, [[m("09:00"), m("12:30")], [m("13:30"), m("18:00")]])
    XCTAssertTrue(PlanStore.busy(on: date(2030, 1, 13), blocks: [work], calendar: [:]).filter { $0.start < 1440 }.isEmpty, "Pazar boş")

    // Gece vardiyası 22:00–06:30: çarşamba sabahına salı vardiyasının sonu sarkar
    let night = PlanBlock(title: "Vardiya", start: m("22:00"), end: m("06:30"), weekdays: [3, 4])
    let n = PlanStore.busy(on: wed, blocks: [night], calendar: [:])
    XCTAssertEqual(n.map { [$0.start, $0.end] }, [[-120, m("06:30")], [m("22:00"), 1440 + m("06:30")]])
    let p = DayPlanner.plan(windows: windows, busy: n, options: PlanOptions())
    XCTAssertEqual(p.slot(.sabah)!.start, m("06:30"))
    XCTAssertEqual(p.slot(.yatsi)!.start, m("19:40"))
  }

  func testOneOffAndCalendarBlocks() {
    let wed = date(2030, 1, 9)
    let once = PlanBlock(title: "Doktor", start: m("16:00"), end: m("17:00"), date: "2030-01-09")
    let cal = ["2030-01-09": [BusyBlock(id: "e1", title: "Toplantı", start: m("13:00"), end: m("14:00"), source: .calendar)]]
    XCTAssertEqual(PlanStore.busy(on: wed, blocks: [once], calendar: cal).map(\.title), ["Toplantı", "Doktor"])
    XCTAssertFalse(PlanStore.busy(on: date(2030, 1, 10), blocks: [once], calendar: cal).contains { $0.start >= 0 })
  }

  func testStoreRoundTrip() {
    XCTAssertFalse(PlanStore.isSetUp)
    XCTAssertEqual(PlanStore.duration, 15)
    let b = PlanBlock(title: "Okul", start: 480, end: 900, weekdays: [2])
    PlanStore.blocks = [b]
    XCTAssertEqual(PlanStore.blocks, [b])
    XCTAssertTrue(PlanStore.isSetUp)
  }

  func testRhythmLearnsFromMarks() {
    let keys = (6...12).map { String(format: "2030-01-%02d", $0) }
    PrayerCache.save(keys.map(times))
    for (i, k) in keys.prefix(5).enumerated() {
      // Vakit 13:00; işaretler 13:50–13:54
      let d = DateUtil.date(fromKey: k)!
      PlanStore.recordMark(.ogle, dateKey: k, prayed: true, now: DayPlanner.date(m("13:50") + i, on: d))
    }
    XCTAssertEqual(PlanStore.usualDelays()[.ogle], 52 - 15)
    // Akşam topluca işaretlenen öğle ritmi bozmaz
    PlanStore.recordMark(.ogle, dateKey: keys[5], prayed: true, now: DayPlanner.date(m("22:00"), on: DateUtil.date(fromKey: keys[5])!))
    XCTAssertEqual(PlanStore.delays["ogle"]?.count, 5)
    // Geri alınan işaret silinir; beş kayıttan azsa alışkanlık söylenmez
    PlanStore.recordMark(.ogle, dateKey: keys[0], prayed: false)
    XCTAssertNil(PlanStore.usualDelays()[.ogle])
  }

  func testPlanDayBeforeDawnIsYesterday() {
    PrayerCache.save(["2030-01-08", "2030-01-09", "2030-01-10"].map(times))
    let night = date(2030, 1, 9, 2, 0)
    XCTAssertEqual(DateUtil.dateKey(PlanStore.planDay(now: night)), "2030-01-08")
    let n = PlanStore.next(now: night)
    XCTAssertEqual(n?.slot.vakit, .yatsi)
    XCTAssertEqual(n.map { DateUtil.dateKey($0.day) }, "2030-01-08")
    // Yatsı kılındıysa sıradaki bugünün sabahıdır
    PrayerLog.set(.yatsi, on: "2030-01-08", prayed: true)
    let after = PlanStore.next(now: night)
    XCTAssertEqual(after?.slot.vakit, .sabah)
    XCTAssertEqual(after.map { DateUtil.dateKey($0.day) }, "2030-01-09")
  }

  func testClockAndDate() {
    XCTAssertEqual(DayPlanner.clock(1470), "00:30")
    let d = date(2030, 1, 9)
    XCTAssertEqual(DayPlanner.date(1470, on: d), date(2030, 1, 10, 0, 30))
    XCTAssertEqual(DayPlanner.minute(date(2030, 1, 10, 0, 30), on: d), 1470)
  }

  /// İlk açılış ekranındaki düğmeler İngilizcede Türkçe kalmasın.
  func testOnboardingIsTranslated() {
    L10n.current = "en"
    for k in ["Başlayalım", "Devam", "Daha sonra", "Bildirim izni ver", "Size nasıl hitap edelim?", "Hitap Edilecek İsim", "Namaz vakitleri için konumunuzu seçin", "Kaydet", "Kapat"] {
      XCTAssertNotEqual(L10n.t(k), k, k)
    }
  }
}
