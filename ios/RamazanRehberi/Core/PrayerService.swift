import Foundation
import CoreLocation
import WidgetKit

/// Namaz vakitleri: önce Diyanet'in resmi ilçe tablosu, eksik günler için Aladhan (method=13), en son çevrimdışı hesap.
final class PrayerService: ObservableObject {
  static let shared = PrayerService()

  @Published var today: PrayerTimes
  @Published var tomorrow: PrayerTimes
  @Published var isLoading = false

  private init() {
    today = PrayerCache.timesFor(date: Date())
    tomorrow = PrayerCache.timesFor(date: DateUtil.addDays(1, to: Date()))
  }

  static let countryEnglish: [String: String] = [
    "TR": "Turkey", "DE": "Germany", "NL": "Netherlands", "FR": "France", "AT": "Austria", "BE": "Belgium",
    "GB": "United Kingdom", "CH": "Switzerland", "SE": "Sweden", "DK": "Denmark", "NO": "Norway",
    "US": "United States", "CA": "Canada", "AU": "Australia", "AZ": "Azerbaijan", "SA": "Saudi Arabia",
    "BA": "Bosnia and Herzegovina", "CY": "Cyprus",
  ]

  func reload() {
    let st = AppData.shared
    let now = Date()
    today = PrayerCache.timesFor(date: now)
    tomorrow = PrayerCache.timesFor(date: DateUtil.addDays(1, to: now))
    let city = st.province, district = st.district, countryName = st.country
    let code = AppContent.shared.countries.first { $0.name == countryName }?.code ?? "TR"
    let country = Self.countryEnglish[code] ?? countryName
    // Bu ay + gelecek ay önbellekte yoksa indir
    let cal = DateUtil.cal
    let months: [Date] = [now, cal.date(byAdding: .month, value: 1, to: now)!]
    let missing = months.filter { m in
      let last = cal.date(byAdding: .day, value: -1, to: cal.date(byAdding: .month, value: 1, to: cal.date(from: cal.dateComponents([.year, .month], from: m))!)!)!
      return PrayerCache.get(city: city, district: district, dateKey: DateUtil.dateKey(last)) == nil
        || PrayerCache.get(city: city, district: district, dateKey: DateUtil.dateKey(m)) == nil
    }
    // Önümüzdeki günler Aladhan/yerel hesaptan geldiyse Diyanet tablosu yeniden çekilir
    // (eskiden ay bir kez dolunca Diyanet'e hiç dönülmüyor, vakitler ±1 dk sapıyordu).
    let needOfficial = Self.shouldTryDiyanet(city: city, district: district, now: now)
    if missing.isEmpty && !needOfficial { afterUpdate(); return }
    isLoading = true
    Task {
      // 1) Diyanet'in resmi ilçe tablosu (dakikası dakikasına). GPS koordinat modunda atlanır.
      if needOfficial || !missing.isEmpty, !AppData.shared.useCoordinates, CalcMethod.isDiyanet {
        Shared.defaults.set(Date().timeIntervalSince1970, forKey: Self.diyanetTryKey(city, district))
        _ = await DiyanetSource.fetchAndStore(country: countryName, province: city, district: district)
      }
      await geocodeIfNeeded(city: city, district: district, country: country, code: code)
      // 2) Diyanet tablosunun kapsamadığı günler için Aladhan (Diyanet yöntemi)
      let stillMissing = months.filter { m in
        let last = cal.date(byAdding: .day, value: -1, to: cal.date(byAdding: .month, value: 1, to: cal.date(from: cal.dateComponents([.year, .month], from: m))!)!)!
        return PrayerCache.get(city: city, district: district, dateKey: DateUtil.dateKey(last)) == nil
          || PrayerCache.get(city: city, district: district, dateKey: DateUtil.dateKey(m)) == nil
      }
      for m in stillMissing {
        let c = cal.dateComponents([.year, .month], from: m)
        await fetchMonth(year: c.year!, month: c.month!, city: city, district: district, country: country)
      }
      await MainActor.run {
        self.today = PrayerCache.timesFor(date: Date())
        self.tomorrow = PrayerCache.timesFor(date: DateUtil.addDays(1, to: Date()))
        self.isLoading = false
        self.afterUpdate()
      }
    }
  }

  static func diyanetTryKey(_ city: String, _ district: String) -> String { "diyanet_last_try|\(city)|\(district)" }

  /// Diyanet'e yeniden sorulmalı mı: GPS modunda hayır; önümüzdeki 7 günün hepsi resmi tablodansa hayır;
  /// değilse en çok 3 saatte bir dene (Diyanet'in kapsamadığı yerlerde ağı yormamak için).
  static func shouldTryDiyanet(city: String, district: String, now: Date = Date()) -> Bool {
    if AppData.shared.useCoordinates || !CalcMethod.isDiyanet { return false }
    guard PrayerCache.needsOfficialRefresh(city: city, district: district, from: now) else { return false }
    let last = Shared.defaults.double(forKey: diyanetTryKey(city, district))
    return now.timeIntervalSince1970 - last > 3 * 3600
  }

  private func afterUpdate() {
    NotificationScheduler.rescheduleAll()
    WidgetCenter.shared.reloadAllTimelines()
    LiveActivityManager.refresh()
  }

  private func fetchMonth(year: Int, month: Int, city: String, district: String, country: String) async {
    let isTurkey = country == "Turkey"
    let method = String(CalcMethod.current), school = String(CalcMethod.isDiyanet ? 0 : CalcMethod.asrSchool)
    var comps: URLComponents
    if AppData.shared.useCoordinates, let c = Shared.defaults.array(forKey: "key_gps_coords") as? [Double], c.count == 2 {
      // GPS koordinatına göre (yurt dışı / ilçe eşleşmedi)
      comps = URLComponents(string: "https://api.aladhan.com/v1/calendar/\(year)/\(month)")!
      comps.queryItems = [
        URLQueryItem(name: "latitude", value: String(c[0])),
        URLQueryItem(name: "longitude", value: String(c[1])),
        URLQueryItem(name: "method", value: method),
        URLQueryItem(name: "school", value: school),
      ]
    } else {
      let address = isTurkey ? "\(district), \(city), Turkey" : "\(city), \(country)"
      comps = URLComponents(string: "https://api.aladhan.com/v1/calendarByAddress/\(year)/\(month)")!
      comps.queryItems = [
        URLQueryItem(name: "address", value: address),
        URLQueryItem(name: "method", value: method),
        URLQueryItem(name: "school", value: school),
      ]
    }
    guard let url = comps.url else { return }
    var req = URLRequest(url: url, timeoutInterval: 8)
    req.setValue("RamazanRehberi-iOS/1.0", forHTTPHeaderField: "User-Agent")
    do {
      let (data, resp) = try await URLSession.shared.data(for: req)
      guard (resp as? HTTPURLResponse)?.statusCode == 200,
            let root = try JSONSerialization.jsonObject(with: data) as? [String: Any],
            let days = root["data"] as? [[String: Any]] else { return }
      var list: [PrayerTimes] = []
      for d in days {
        guard let tm = d["timings"] as? [String: String],
              let date = (d["date"] as? [String: Any])?["gregorian"] as? [String: Any],
              let ds = date["date"] as? String else { continue }
        let p = ds.split(separator: "-")
        guard p.count == 3 else { continue }
        let key = "\(p[2])-\(p[1])-\(p[0])"
        list.append(PrayerTimes(
          imsak: PrayerTimeUtils.clean(tm["Fajr"], fallback: "05:45"),  // Diyanet İmsak = Aladhan Fajr
          gunes: PrayerTimeUtils.clean(tm["Sunrise"], fallback: "07:10"),
          ogle: PrayerTimeUtils.clean(tm["Dhuhr"], fallback: "13:05"),
          ikindi: PrayerTimeUtils.clean(tm["Asr"], fallback: "16:20"),
          aksam: CalcMethod.isDiyanet ? diyanetAksam(PrayerTimeUtils.clean(tm["Maghrib"], fallback: "18:45"), day: d, key: key)
                                      : PrayerTimeUtils.clean(tm["Maghrib"], fallback: "18:45"),
          yatsi: PrayerTimeUtils.clean(tm["Isha"], fallback: "20:05"),
          dateStr: key, city: city, district: district, source: PrayerTimes.sourceAladhan))
      }
      if !list.isEmpty { PrayerCache.save(list, overwrite: false) }
    } catch {
      // Çevrimdışı: yerel hesap kullanılır
    }
  }

  /// Diyanet gibi yuvarla: güneş batışı yukarı yuvarlanır (+7 dk temkin); servis 1 dk erken kaldıysa düzeltilir.
  private func diyanetAksam(_ maghrib: String, day: [String: Any], key: String) -> String {
    let meta = day["meta"] as? [String: Any] ?? [:]
    let p = key.split(separator: "-").compactMap { Int($0) }
    guard p.count == 3, let c = Self.sunsetCoords(meta: meta) else { return maghrib }
    let lat = c.0, lon = c.1
    let tz = TimeZone(identifier: (meta["timezone"] as? String) ?? "Europe/Istanbul") ?? .current
    let date = DateUtil.date(fromKey: key) ?? Date()
    let tzH = Double(tz.secondsFromGMT(for: date)) / 3600
    return LocalPrayerCalc.diyanetMaghrib(maghrib, lat: lat, lon: lon, y: p[0], m: p[1], d: p[2], tzHours: tzH)
  }

  /// Akşam düzeltmesi için koordinat. Aladhan adres modunda bazen sahte koordinat döndürüyor
  /// (ör. 8.8888888, 7.7777777); bu durumda GPS ya da il merkezi kullanılır.
  static func sunsetCoords(meta: [String: Any]) -> (Double, Double)? {
    if AppData.shared.useCoordinates, let c = Shared.defaults.array(forKey: "key_gps_coords") as? [Double], c.count == 2 {
      return (c[0], c[1])
    }
    let own = LocalPrayerCalc.coords(city: AppData.shared.province)
    func num(_ k: String) -> Double? { (meta[k] as? Double) ?? (meta[k] as? NSNumber)?.doubleValue }
    if let lat = num("latitude"), let lon = num("longitude"), abs(lat - own.0) < 1.5, abs(lon - own.1) < 1.5 {
      return (lat, lon)
    }
    return own
  }

  /// Yurt dışı şehirler için çevrimdışı hesapta kullanılacak koordinatı bir kez kaydeder.
  private func geocodeIfNeeded(city: String, district: String, country: String, code: String) async {
    if LocalPrayerCalc.provinceCoords[city] != nil { return }
    if Shared.defaults.array(forKey: "key_coords_\(city)") != nil { return }
    let geocoder = CLGeocoder()
    if let place = try? await geocoder.geocodeAddressString("\(city), \(country)").first, let loc = place.location {
      Shared.defaults.set([loc.coordinate.latitude, loc.coordinate.longitude], forKey: "key_coords_\(city)")
    }
  }

  func times(for date: Date) -> PrayerTimes { PrayerCache.timesFor(date: date) }

  /// Kıble ve camiler için şehir koordinatı.
  var cityCoordinate: CLLocationCoordinate2D {
    let c = LocalPrayerCalc.coords(city: AppData.shared.province)
    return CLLocationCoordinate2D(latitude: c.0, longitude: c.1)
  }
}
