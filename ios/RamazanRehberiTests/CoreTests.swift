import XCTest
import CoreLocation
import UserNotifications
@testable import RamazanRehberi

/// iOS çekirdek mantık testleri: vakit/sayaç, takvim, içerik, kayıtlar, bildirim planlama.
final class CoreTests: XCTestCase {

  override func tearDown() { L10n.current = "tr"; super.tearDown() }

  private func date(_ y: Int, _ m: Int, _ d: Int, _ h: Int = 12, _ min: Int = 0) -> Date {
    DateUtil.cal.date(from: DateComponents(year: y, month: m, day: d, hour: h, minute: min))!
  }

  private let manisa = PrayerTimes(imsak: "06:01", gunes: "07:34", ogle: "12:59", ikindi: "15:48", aksam: "18:13", yatsi: "19:31",
                                   dateStr: "2026-11-05", city: "Manisa", district: "Saruhanlı")

  /// Vakit sapması düzeltmesi: Aladhan / eski kayıtlar resmi sayılmaz, Diyanet tablosu yeniden çekilmeli.
  func testOfficialRefreshDetection() {
    let city = "TestIl", district = "TestIlce"
    let start = date(2030, 1, 10)
    func day(_ i: Int, _ src: String?) -> PrayerTimes {
      PrayerTimes(imsak: "06:00", gunes: "07:30", ogle: "12:30", ikindi: "15:00", aksam: "17:30", yatsi: "19:00",
                  dateStr: DateUtil.dateKey(DateUtil.addDays(i, to: start)), city: city, district: district, source: src)
    }
    PrayerCache.save((0..<7).map { day($0, PrayerTimes.sourceDiyanet) })
    XCTAssertFalse(PrayerCache.needsOfficialRefresh(city: city, district: district, from: start))
    // Aladhan boş günü doldurur ama resmi günün üzerine yazmaz
    PrayerCache.save([day(3, PrayerTimes.sourceAladhan)], overwrite: false)
    XCTAssertFalse(PrayerCache.needsOfficialRefresh(city: city, district: district, from: start))
    // Önümüzdeki günlerden biri Aladhan'dan geldiyse yenileme gerekir
    PrayerCache.save([day(5, PrayerTimes.sourceAladhan)])
    XCTAssertTrue(PrayerCache.needsOfficialRefresh(city: city, district: district, from: start))
    // Diyanet tablosu gelince tekrar resmi
    PrayerCache.save([day(5, PrayerTimes.sourceDiyanet)])
    XCTAssertFalse(PrayerCache.needsOfficialRefresh(city: city, district: district, from: start))
    // Eksik gün de yenileme gerektirir
    XCTAssertTrue(PrayerCache.needsOfficialRefresh(city: city, district: district, from: start, days: 8))
  }

  /// Diyanet resmi sitesinin yıllık tablosu (namazvakitleri.diyanet.gov.tr) doğru okunmalı; "Eyl&#252;l" gibi kodlar çözülmeli.
  func testParseOfficialYearTable() {
    let html = """
    <table class="table vakit-table" id="yourTable" aria-describedby="table-caption-yearly">
    <caption id="table-caption-yearly"><h3 class="h4">Saruhanlı İçin Yıllık Namaz Vakti</h3></caption>
    <tbody>
    <tr>
        <td>09 Şubat 2026 Pazartesi</td>
        <td>21 Şaban 1447</td>
        <td>06:38</td>
        <td>08:01</td>
        <td>13:29</td>
        <td>16:20</td>
        <td>18:47</td>
        <td>20:05</td>
    </tr>
    <tr><td>07 Eyl&#252;l 2026 Pazartesi</td><td>25 Rebiulevvel 1448</td><td>05:15</td><td>06:45</td><td>13:20</td><td>16:58</td><td>19:45</td><td>21:08</td></tr>
    </tbody></table>
    <table><tr><td>01 Ocak 2099 Perşembe</td><td>x</td><td>00:00</td><td>00:00</td><td>00:00</td><td>00:00</td><td>00:00</td><td>00:00</td></tr></table>
    """
    let days = DiyanetSource.parseYearTable(html)
    XCTAssertEqual(days.count, 2)  // tablo dışındaki satır alınmaz
    XCTAssertEqual(days[0].dateKey, "2026-02-09")
    XCTAssertEqual(days[0].times, ["06:38", "08:01", "13:29", "16:20", "18:47", "20:05"])
    XCTAssertEqual(days[1].dateKey, "2026-09-07")
    XCTAssertEqual(days[1].times[4], "19:45")
    XCTAssertEqual(DiyanetSource.monthNumber("Ağustos"), 8)
    XCTAssertEqual(DiyanetSource.monthNumber("Aralık"), 12)
    XCTAssertNil(DiyanetSource.monthNumber("Recep"))
  }

  /// Eski sürümün önbelleğinde "source" alanı yok: çözülebilmeli ve resmi sayılmamalı (yeniden çekilsin).
  func testLegacyCacheDecodesAsUnofficial() throws {
    let json = #"{"imsak":"06:00","gunes":"07:30","ogle":"12:30","ikindi":"15:00","aksam":"17:30","yatsi":"19:00","dateStr":"2030-01-01","city":"A","district":"B"}"#
    let p = try JSONDecoder().decode(PrayerTimes.self, from: Data(json.utf8))
    XCTAssertNil(p.source)
    XCTAssertFalse(p.isOfficial)
  }

  /// Aladhan'ın sahte koordinatı (8.88, 7.77) akşam düzeltmesinde kullanılmamalı.
  func testSunsetCoordsRejectsBogusMeta() {
    let own = LocalPrayerCalc.coords(city: AppData.shared.province)
    let c = PrayerService.sunsetCoords(meta: ["latitude": 8.8888888, "longitude": 7.7777777])
    if !AppData.shared.useCoordinates {
      XCTAssertEqual(c?.0, own.0); XCTAssertEqual(c?.1, own.1)
    }
  }

  func testCleanTime() {
    XCTAssertEqual(PrayerTimeUtils.clean("18:30 (+03)"), "18:30")
    XCTAssertEqual(PrayerTimeUtils.clean("5:07"), "05:07")
    XCTAssertEqual(PrayerTimeUtils.clean(nil, fallback: "12:00"), "12:00")
  }

  func testCountdownModes() {
    let normal = PrayerTimeUtils.countdown(manisa, fastingDates: [], now: date(2026, 11, 5, 14))
    XCTAssertEqual(normal.mode, .prayer)
    XCTAssertEqual(normal.targetTimeString, "15:48")
    XCTAssertEqual(normal.hours, 1); XCTAssertEqual(normal.minutes, 48)
    let night = PrayerTimeUtils.countdown(manisa, fastingDates: [], now: date(2026, 11, 5, 22))
    XCTAssertEqual(night.targetTimeString, "06:01"); XCTAssertEqual(night.hours, 8)
    let iftar = PrayerTimeUtils.countdown(manisa, fastingDates: ["2026-11-05"], now: date(2026, 11, 5, 14))
    XCTAssertEqual(iftar.mode, .iftar)
    let sahur = PrayerTimeUtils.countdown(manisa, fastingDates: ["2026-11-06"], now: date(2026, 11, 5, 21))
    XCTAssertEqual(sahur.mode, .sahur)
    let teravih = PrayerTimeUtils.countdown(manisa, fastingDates: [], now: date(2027, 2, 19, 18, 30))
    XCTAssertEqual(teravih.mode, .teravih)
  }

  func testRamadanCalendar() {
    XCTAssertEqual(RamadanCalendar.dayOfRamadan(date(2027, 2, 19)), 12)
    XCTAssertNil(RamadanCalendar.dayOfRamadan(date(2026, 11, 5)))
    XCTAssertTrue(RamadanCalendar.isRamadanDay("2027-03-08"))
    XCTAssertFalse(RamadanCalendar.isRamadanDay("2027-03-09"))
  }

  func testIslamicDays2026() {
    let days = IslamicDays.forYear(2026)
    XCTAssertTrue(days["2026-03-20"]?.title.contains("Ramazan Bayramı 1. Gün") == true, "Ramazan Bayramı tarihi")
    XCTAssertTrue(days["2026-05-27"]?.title.contains("Kurban Bayramı 1. Gün") == true, "Kurban Bayramı tarihi")
    XCTAssertGreaterThanOrEqual(days.values.filter { $0.category == "Mübarek Gece" }.count, 5)
  }

  func testHolidayCountdown() {
    let a = HolidayCountdown.calculate(date(2026, 11, 5, 0))
    XCTAssertTrue(a.title.contains("Ramazan"))
    XCTAssertEqual(a.days, 95)
    let b = HolidayCountdown.calculate(date(2027, 2, 19, 0))
    XCTAssertTrue(b.title.contains("Bayram"))
  }

  func testOfflineCalcCloseToDiyanet() {
    let t = LocalPrayerCalc.times(city: "Manisa", district: "Saruhanlı", date: date(2026, 11, 5))
    for (g, e) in zip(t.all, ["06:10", "07:34", "12:59", "15:48", "18:13", "19:31"]) {
      XCTAssertLessThanOrEqual(abs(PrayerTimeUtils.minutes(g) - PrayerTimeUtils.minutes(e)), 3, "\(g) / \(e)")
    }
    for p in AppContent.shared.provinces { XCTAssertNotNil(LocalPrayerCalc.provinceCoords[p.name], "koordinat yok: \(p.name)") }
  }

  func testMaghribRoundedUpLikeDiyanet() {
    XCTAssertEqual(LocalPrayerCalc.diyanetMaghrib("18:11", lat: 38.733, lon: 27.566, y: 2026, m: 11, d: 6, tzHours: 3), "18:12")
    XCTAssertEqual(LocalPrayerCalc.diyanetMaghrib("18:12", lat: 38.733, lon: 27.566, y: 2026, m: 11, d: 6, tzHours: 3), "18:12")
    XCTAssertEqual(LocalPrayerCalc.diyanetMaghrib("18:09", lat: 38.733, lon: 27.566, y: 2026, m: 11, d: 6, tzHours: 3), "18:09")
  }

  func testQiblaDiyanetMethod() {
    // Diyanet Kâbe koordinatı ve büyük çember açıları (gerçek kuzey)
    XCTAssertEqual(QiblaCalc.kaabaLat, 21.4225, accuracy: 1e-4)
    XCTAssertEqual(QiblaCalc.kaabaLon, 39.8261, accuracy: 1e-4)
    XCTAssertEqual(QiblaCalc.trueBearing(.init(latitude: 41.0082, longitude: 28.9784)), 151.6, accuracy: 0.15)
    XCTAssertEqual(QiblaCalc.trueBearing(.init(latitude: 39.9334, longitude: 32.8597)), 160.2, accuracy: 0.15)
    XCTAssertEqual(QiblaCalc.trueBearing(.init(latitude: 38.7333, longitude: 27.5667)), 145.2, accuracy: 0.15)
    XCTAssertEqual(QiblaCalc.distanceKm(.init(latitude: 41.0082, longitude: 28.9784)), 2405, accuracy: 25)
    // Diyanet biçimi: manyetik, tam derece (Saruhanlı, sapma +5,9°)
    XCTAssertEqual(QiblaCalc.diyanetAngle(trueBearing: 145.2, declination: 5.9), 139)
    // Diyanet'in yayımladığı açılar (2026 sapmaları WMM: Saruhanlı +5,88, İstanbul +6,36, Ankara +6,45)
    let y2026 = DateComponents(calendar: Calendar(identifier: .gregorian), year: 2026, month: 11, day: 7).date!
    XCTAssertEqual(QiblaCalc.diyanetPublishedAngle(trueBearing: 145.19, currentDeclination: 5.88, now: y2026), 141)
    XCTAssertEqual(QiblaCalc.diyanetPublishedAngle(trueBearing: 151.62, currentDeclination: 6.36, now: y2026), 147)
    XCTAssertEqual(QiblaCalc.diyanetPublishedAngle(trueBearing: 160.17, currentDeclination: 6.45, now: y2026), 155)
    // Diyanet tablosu ayrıştırma
    let days = DiyanetSource.parse([["MiladiTarihKisa": "07.11.2026", "Imsak": "06:12", "Gunes": "07:36", "Ogle": "12:58", "Ikindi": "15:46", "Aksam": "18:11", "Yatsi": "19:30", "KibleSaati": "10:46"]])
    XCTAssertEqual(days.first?.times, ["06:12", "07:36", "12:58", "15:46", "18:11", "19:30"])
    XCTAssertEqual(days.first?.dateKey, "2026-11-07")
    XCTAssertEqual(days.first?.kibleSaati, "10:46")
    XCTAssertEqual(DiyanetSource.norm("MANİSA"), "manisa")
    XCTAssertEqual(DiyanetSource.norm("Saruhanlı"), "saruhanli")
    XCTAssertEqual(QiblaCalc.turn(10, 350), 20, accuracy: 1e-9)
    XCTAssertEqual(QiblaCalc.turn(140, 150), -10, accuracy: 1e-9)
  }

  func testQiblaTimeSunPointsToKaaba() {
    let c = CLLocationCoordinate2D(latitude: 38.7333, longitude: 27.5667)
    var cal = Calendar(identifier: .gregorian); cal.timeZone = TimeZone(identifier: "Europe/Istanbul")!
    let day = cal.date(from: DateComponents(year: 2026, month: 11, day: 7, hour: 12))!
    let t = QiblaCalc.qiblaTime(c, day: day, calendar: cal)
    XCTAssertNotNil(t)
    let s = QiblaCalc.sun(c, t!)
    XCTAssertEqual(QiblaCalc.turn(QiblaCalc.trueBearing(c), s.azimuth), 0, accuracy: 0.1)
    XCTAssertEqual(cal.component(.hour, from: t!), 10)   // Android ile aynı: 10:46
  }

  func testHeadingFilterStability() {
    var f = HeadingFilter()
    var g = SystemRandomNumberGenerator()
    var outs: [Double] = []
    for i in 0..<500 {
      let noise = (Double.random(in: -1...1, using: &g) + Double.random(in: -1...1, using: &g)) * 3
      let v = f.update(145 + noise, at: Double(i) * 0.02)
      if i > 150 { outs.append(v) }
    }
    let m = outs.reduce(0, +) / Double(outs.count)
    let sd = sqrt(outs.map { ($0 - m) * ($0 - m) }.reduce(0, +) / Double(outs.count))
    XCTAssertLessThan(sd, 0.8)
    // Kuzeyden geçişte sıçrama yok
    var f2 = HeadingFilter(); var prev = f2.update(0, at: 0)
    for i in 1..<300 { let v = f2.update(QiblaCalc.norm(Double.random(in: -3...3, using: &g)), at: Double(i) * 0.02); XCTAssertLessThan(abs(v - prev), 3); prev = v }
  }

  func testContentAndTranslations() {
    let c = AppContent.shared
    XCTAssertEqual(c.surahs.count, 114)
    XCTAssertEqual(c.provinces.count, 81)
    XCTAssertEqual(c.english.surahMeanings.count, 114)  // İngilizce sure anlamları (SurahInfo.meaning)
    for d in [-3, 0, 1, 30, 31, 400] {
      XCTAssertFalse(c.spiritualForDay(d).verseTurkish.isEmpty)
      XCTAssertFalse(c.iftarMenu(day: d).soup.isEmpty)
      XCTAssertFalse(c.sahurMenu(day: d).warm.tr.isEmpty)
      XCTAssertFalse(c.tipForDay(d).tr.isEmpty)
    }
    L10n.current = "en"
    XCTAssertEqual(t("Ayarlar"), "Settings")
    XCTAssertEqual(t("Öğle Vaktine Kalan"), "Time until Dhuhr")
    XCTAssertEqual(t("Bilinmeyen"), "Bilinmeyen")
  }

  func testQuranText() {
    let q = QuranText.shared
    XCTAssertEqual(q.surah(1).count, 7)
    XCTAssertEqual(q.surah(2).count, 286)
    var total = 0
    for s in 1...114 { total += q.surah(s).count }
    XCTAssertEqual(total, 6236)
    XCTAssertFalse(q.page(604).isEmpty)
    XCTAssertEqual(q.firstPage(ofSurah: 2), 2)
  }

  /// Namaz takibi: işaretleme, seri, otomatik kaza (yalnız işaretli günler, bir kez).
  func testPrayerLogStreakAndAutoKaza() {
    let d = Shared.defaults
    d.removeObject(forKey: PrayerLog.key); d.removeObject(forKey: PrayerLog.reconciledKey); d.removeObject(forKey: PrayerLog.autoKazaKey)
    let today = date(2030, 3, 10)
    func k(_ i: Int) -> String { DateUtil.dateKey(DateUtil.addDays(i, to: today)) }
    for i in 1...3 { for v in FarzVakit.allCases { PrayerLog.set(v, on: k(-i), prayed: true) } }  // 3 gün tam
    PrayerLog.set(.ogle, on: k(-4), prayed: true)                                                 // 1/5
    // k(-5): hiç işaret yok → takip edilmemiş
    XCTAssertEqual(PrayerLog.streak(today: today), 3)
    PrayerLog.toggle(.sabah, on: k(0))
    XCTAssertTrue(PrayerLog.isPrayed(.sabah, on: k(0)))
    XCTAssertEqual(PrayerLog.streak(today: today), 3)  // bugün tamamlanmadı: dünden say
    let missed = PrayerLog.reconcileMissed(today: today)
    XCTAssertEqual(missed.values.reduce(0, +), 4)       // yalnız k(-4)'ün 4 eksik vakti
    XCTAssertNil(missed[.ogle])
    XCTAssertTrue(PrayerLog.reconcileMissed(today: today).isEmpty)  // ikinci kez eklenmez
    // İmsaktan önce dün işlenmez (dünün yatsısı hâlâ kılınabilir)
    d.removeObject(forKey: PrayerLog.reconciledKey)
    let early = PrayerLog.reconcileMissed(today: DateUtil.addDays(1, to: today), includeYesterday: false)
    XCTAssertEqual(early.values.reduce(0, +), 4)  // yalnız k(-4); dün (k(0)) beklemede
    XCTAssertGreaterThanOrEqual(PrayerLog.longestStreak(), 3)
    d.removeObject(forKey: PrayerLog.key); d.removeObject(forKey: PrayerLog.reconciledKey)
  }

  func testCurrentVakit() {
    XCTAssertNil(PrayerLog.currentVakit(manisa, now: date(2026, 11, 5, 5, 0)))      // imsaktan önce
    XCTAssertEqual(PrayerLog.currentVakit(manisa, now: date(2026, 11, 5, 7, 0)), .sabah)
    XCTAssertEqual(PrayerLog.currentVakit(manisa, now: date(2026, 11, 5, 14, 0)), .ogle)
    XCTAssertEqual(PrayerLog.currentVakit(manisa, now: date(2026, 11, 5, 21, 0)), .yatsi)
    XCTAssertEqual(PrayerLog.enteredVakits(manisa, now: date(2026, 11, 5, 16, 0)), [.sabah, .ogle, .ikindi])
    // İmsaktan önce "Kıldım" dünün yatsısına yazılır
    let late = PrayerLog.markTarget(manisa, now: date(2026, 11, 5, 1, 30))
    XCTAssertEqual(late.vakit, .yatsi); XCTAssertEqual(late.dateKey, "2026-11-04")
    XCTAssertEqual(PrayerLog.markTarget(manisa, now: date(2026, 11, 5, 14, 0)).dateKey, "2026-11-05")
    XCTAssertEqual(PrayerLog.dateKey(for: .yatsi, times: manisa, now: date(2026, 11, 5, 2, 0)), "2026-11-04")
    XCTAssertEqual(PrayerLog.dateKey(for: .ogle, times: manisa, now: date(2026, 11, 5, 2, 0)), "2026-11-05")
    XCTAssertEqual(FarzVakit.from(timeIndex: 1), nil)
    XCTAssertEqual(FarzVakit.from(timeIndex: 4), .aksam)
  }

  func testAutoLocationMatching() {
    XCTAssertEqual(AutoLocator.norm("Şanlıurfa"), "sanliurfa")
    XCTAssertEqual(AutoLocator.norm("İstanbul"), AutoLocator.norm("Istanbul"))
  }

  func testStores() {
    let s = AppData.shared
    s.kazaReset()
    s.kazaAddDays(10, includeVitir: false)
    XCTAssertEqual(s.kazaTotalRemaining, 50)
    s.kazaMarkPrayed(.sabah)
    XCTAssertEqual(s.kazaTotalRemaining, 49); XCTAssertEqual(s.kazaTotalPrayed, 1)
    s.kazaMarkPrayed(.vitir)
    XCTAssertEqual(s.kazaRemaining(.vitir), 0)
    s.readJuz = []; s.toggleJuz(3)
    XCTAssertEqual(s.readJuz, [3])
    let before = s.hatimCompleted
    s.completeHatim()
    XCTAssertEqual(s.hatimCompleted, before + 1); XCTAssertTrue(s.readJuz.isEmpty)
    for i in 0..<25 { s.saveZikir("e\(i)") }
    XCTAssertEqual(s.zikirSaved.count, 20)
    XCTAssertTrue(s.toggleFastingDate("2026-12-01"))
    XCTAssertFalse(s.toggleFastingDate("2026-12-01"))
  }

  /// Bildirim planlama: iOS sınırı (64) aşılmaz, ezan bildirimleri gelecekte kurulur.
  func testNotificationScheduling() {
    let s = AppData.shared
    s.notificationsEnabled = true
    NotificationScheduler.rescheduleAll()
    let exp = expectation(description: "pending")
    DispatchQueue.main.asyncAfter(deadline: .now() + 1.5) {
      UNUserNotificationCenter.current().getPendingNotificationRequests { reqs in
        XCTAssertLessThanOrEqual(reqs.count, 64)
        // Simülatörde izin verilmemişse liste boş olabilir; varsa hepsi gelecekte olmalı
        for r in reqs {
          if let d = (r.trigger as? UNCalendarNotificationTrigger)?.nextTriggerDate() { XCTAssertGreaterThan(d, Date()) }
        }
        exp.fulfill()
      }
    }
    wait(for: [exp], timeout: 30)
  }

  /// Tarif verisi: her menü öğesi türünde tarif var, kimlikler benzersiz, malzemeler okunuyor.
  /// Günlük manevi içerik doğru güne düşer (Kadir 27. gün, bayram arifesi 30. gün).
  func testSpiritualDayMapping() {
    let c = AppContent.shared
    XCTAssertEqual(c.spiritualForDay(27).verseSource, "Kadr Suresi, 1-3. Ayet")
    XCTAssertEqual(c.spiritualForDay(1).day, 1)
    XCTAssertEqual(c.spiritualForDay(15).day, 15)
    XCTAssertGreaterThan(c.spiritualForDay(11).day, 100)  // genel liste
    XCTAssertNotEqual(c.spiritualForDay(11).day, c.spiritualForDay(12).day)
  }

  /// Aile: üye ekle/kaldır, hedef işaretleme, çocuk yıldızları; tek cihaz, veri yalnız eklenir.
  func testFamilyGoalsAndStars() {
    let d = UserDefaults.standard
    let keys = [Family.membersKey, Family.progressKey, Family.starsKey, Family.goalsKey]
    let saved = keys.map { d.object(forKey: $0) }
    defer { for (k, v) in zip(keys, saved) { d.set(v, forKey: k) } }
    keys.forEach { d.removeObject(forKey: $0) }

    Family.addMember(name: "  Elif ", emoji: "👧", isChild: true)
    Family.addMember(name: "Anne", emoji: "👩", isChild: false)
    Family.addMember(name: "   ", emoji: "👦", isChild: true)  // boş ad eklenmez
    XCTAssertEqual(Family.members.map(\.name), ["Elif", "Anne"])
    XCTAssertEqual(Family.children.count, 1)

    let elif = Family.members[0].id, key = "2030-03-01"
    XCTAssertEqual(Family.dayProgress(on: key).total, 2 * Family.presetGoals.count)
    Family.toggle("iftar", member: elif, on: key)
    XCTAssertTrue(Family.done("iftar", member: elif, on: key))
    XCTAssertEqual(Family.dayProgress(on: key).done, 1)
    Family.toggle("iftar", member: elif, on: key)
    XCTAssertEqual(Family.dayProgress(on: key).done, 0)

    Family.toggleStar(elif, on: "2030-03-01"); Family.toggleStar(elif, on: "2030-03-02")
    XCTAssertEqual(Family.stars(elif), 2)
    // Üye kaldırılınca yıldız kaydı silinmez
    Family.removeMember(elif)
    XCTAssertEqual(Family.stars(elif), 2)
    XCTAssertEqual(Family.activity(day: 31).text, Family.activity(day: 1).text)
    XCTAssertEqual(Family.kidsTR.count, 30); XCTAssertEqual(Family.kidsEN.count, 30)
  }

  func testRecipeBook() {
    let all = RecipeBook.all
    XCTAssertGreaterThanOrEqual(all.count, 40)
    XCTAssertEqual(Set(all.map(\.id)).count, all.count)
    for c in Course.allCases { XCTAssertFalse(RecipeBook.list(c).isEmpty, c.rawValue) }
    for r in all {
      XCTAssertFalse(r.steps.isEmpty, r.id)
      XCTAssertFalse(r.ingredients.contains { $0.name.isEmpty }, r.id)
    }
    // Takma ad eşleşmesi ve bileşik ad
    XCTAssertEqual(RecipeBook.match("Süzme Mercimek Çorbası")?.id, "mercimek")
    XCTAssertEqual(RecipeBook.parts("Cacık & Şehriyeli Pirinç Pilavı").compactMap(RecipeBook.match).map(\.id), ["cacik", "pirinc_pilavi"])
    XCTAssertNil(RecipeBook.match("Bilinmeyen Yemek"))
  }

  func testIngredientScaling() {
    let i = Ingredient(raw: "1/2|su bardağı|pirinç")
    XCTAssertEqual(i.amount, 0.5)
    XCTAssertEqual(i.text(scale: 1), "½ su bardağı pirinç")
    XCTAssertEqual(i.text(scale: 3), "1 ½ su bardağı pirinç")
    XCTAssertEqual(Ingredient(raw: "500|gram|kıyma").text(scale: 0.5), "250 gram kıyma")
    XCTAssertNil(Ingredient(raw: "|| kimyon").amount)
    XCTAssertEqual(Ingredient(raw: "|| kimyon").name, "kimyon")
  }

  /// Menü kişiselleştirme: diyet uyarlaması ve günlük değişiklik; başka günlere dokunmaz.
  func testMenuPlannerDietAndOverride() {
    let d = UserDefaults.standard
    let savedEx = d.object(forKey: MenuPlanner.excludedKey), savedOv = d.object(forKey: MenuPlanner.overridesKey)
    defer { d.set(savedEx, forKey: MenuPlanner.excludedKey); d.set(savedOv, forKey: MenuPlanner.overridesKey) }
    d.removeObject(forKey: MenuPlanner.excludedKey); d.removeObject(forKey: MenuPlanner.overridesKey)

    let key = "2030-02-10"
    XCTAssertEqual(MenuPlanner.iftar(day: 3, key: key).count, 4)
    // Kırmızı eti kapat: ana yemek etsiz olmalı
    MenuPlanner.setExcluded([.et])
    for day in 1...30 {
      let main = MenuPlanner.iftar(day: day, key: key).first { $0.course == .main }!
      XCTAssertFalse(RecipeBook.inferTags(main.original).contains(.et) && !main.adapted, "gün \(day)")
      if let r = main.recipe, main.adapted { XCTAssertFalse(r.dietTags.contains(.et)) }
    }
    // Kullanıcı değişikliği yalnız o tarihe uygulanır
    MenuPlanner.setOverride("sutlac", course: .dessert, on: key)
    XCTAssertEqual(MenuPlanner.iftar(day: 3, key: key).first { $0.course == .dessert }?.recipe?.id, "sutlac")
    XCTAssertNil(MenuPlanner.overrides(on: "2030-02-11")["dessert"])
    MenuPlanner.setOverride(nil, course: .dessert, on: key)
    XCTAssertTrue(MenuPlanner.overrides(on: key).isEmpty)
  }

  func testRecipeStoreFavoritesHistory() {
    let d = UserDefaults.standard
    let f = d.object(forKey: RecipeStore.favoritesKey), h = d.object(forKey: RecipeStore.historyKey)
    defer { d.set(f, forKey: RecipeStore.favoritesKey); d.set(h, forKey: RecipeStore.historyKey) }
    d.removeObject(forKey: RecipeStore.favoritesKey); d.removeObject(forKey: RecipeStore.historyKey)
    RecipeStore.toggleFavorite("revani")
    XCTAssertTrue(RecipeStore.isFavorite("revani"))
    RecipeStore.toggleFavorite("revani")
    XCTAssertFalse(RecipeStore.isFavorite("revani"))
    RecipeStore.markCooked("revani", on: "2030-01-01")
    RecipeStore.markCooked("revani", on: "2030-01-01")  // aynı gün tekrar eklenmez
    RecipeStore.markCooked("revani", on: "2030-01-02")
    XCTAssertEqual(RecipeStore.cookedCount("revani"), 2)
  }
}
