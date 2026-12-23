import Foundation
import SwiftUI
import WidgetKit

enum AppThemeMode: String, CaseIterable { case LIGHT, DARK, SYSTEM }
enum AppColorTheme: String, CaseIterable { case SARAY, IZNIK, ZUMRUT
  var title: String {
    switch self { case .SARAY: return t("Saray"); case .IZNIK: return t("İznik Çinisi"); case .ZUMRUT: return t("Zümrüt") }
  }
}

/// Uygulamanın kalıcı durumu (Android'deki AppPreferences + Zikir/Hatim/Kaza depoları).
final class AppData: ObservableObject {
  static let shared = AppData()
  private let d = UserDefaults.standard
  private let s = Shared.defaults

  @Published var onboardingCompleted: Bool { didSet { d.set(onboardingCompleted, forKey: "key_onboarding_completed") } }
  @Published var userName: String { didSet { d.set(userName, forKey: "key_user_name") } }
  @Published var country: String { didSet { s.set(country, forKey: "key_country"); locationChanged() } }
  @Published var province: String { didSet { s.set(province, forKey: "key_province"); locationChanged() } }
  @Published var district: String { didSet { s.set(district, forKey: "key_district"); locationChanged() } }
  @Published var themeMode: AppThemeMode { didSet { s.set(themeMode.rawValue, forKey: "key_theme_mode"); WidgetCenter.shared.reloadAllTimelines() } }
  @Published var colorTheme: AppColorTheme { didSet { s.set(colorTheme.rawValue, forKey: "key_color_theme"); WidgetCenter.shared.reloadAllTimelines() } }
  @Published var language: String { didSet { d.set(language, forKey: "key_language"); s.set(language, forKey: "key_language"); L10n.current = language; WidgetCenter.shared.reloadAllTimelines() } }

  // GPS ile otomatik konum
  @Published var autoLocation: Bool { didSet { d.set(autoLocation, forKey: "key_auto_location"); if autoLocation { AutoLocator.shared.refreshIfEnabled() } } }
  @Published var useCoordinates: Bool { didSet { s.set(useCoordinates, forKey: "key_use_coords") } }

  // Bildirimler
  @Published var notificationsEnabled: Bool { didSet { d.set(notificationsEnabled, forKey: "key_notif_enabled"); reschedule() } }
  @Published var notifyImsak: Bool { didSet { d.set(notifyImsak, forKey: "key_notify_imsak"); reschedule() } }
  @Published var notifyOgle: Bool { didSet { d.set(notifyOgle, forKey: "key_notify_ogle"); reschedule() } }
  @Published var notifyIkindi: Bool { didSet { d.set(notifyIkindi, forKey: "key_notify_ikindi"); reschedule() } }
  @Published var notifyIftar: Bool { didSet { d.set(notifyIftar, forKey: "key_notify_iftar"); reschedule() } }
  @Published var notifyYatsi: Bool { didSet { d.set(notifyYatsi, forKey: "key_notify_yatsi"); reschedule() } }
  @Published var remindBeforeImsak: Bool { didSet { d.set(remindBeforeImsak, forKey: "key_remind_before_imsak"); reschedule() } }
  @Published var remindBeforeImsakMinutes: Int { didSet { d.set(remindBeforeImsakMinutes, forKey: "key_remind_before_imsak_min"); reschedule() } }
  @Published var remindBeforeIftar: Bool { didSet { d.set(remindBeforeIftar, forKey: "key_remind_before_iftar"); reschedule() } }
  @Published var remindBeforeIftarMinutes: Int { didSet { d.set(remindBeforeIftarMinutes, forKey: "key_remind_before_iftar_min"); reschedule() } }
  @Published var ezanSound: Bool { didSet { d.set(ezanSound, forKey: "key_ezan_sound"); reschedule() } }

  // Oruç
  @Published var fastingDates: Set<String> { didSet { s.set(Array(fastingDates), forKey: "key_fasting_dates"); reschedule(); WidgetCenter.shared.reloadAllTimelines() } }
  @Published var fastingStatus: [String: String] { didSet { d.set(fastingStatus, forKey: "key_fasting_status") } }
  @Published var notes: [String] { didSet { d.set(notes, forKey: "key_ramadan_notes") } }

  // Zikirmatik
  @Published var zikirCount: Int { didSet { d.set(zikirCount, forKey: "zikir_count") } }
  @Published var zikirMode: String { didSet { d.set(zikirMode, forKey: "zikir_mode") } }
  @Published var zikirTesbihatStep: Int { didSet { d.set(zikirTesbihatStep, forKey: "zikir_tesbihat_step") } }
  @Published var zikirTotal: Int { didSet { d.set(zikirTotal, forKey: "zikir_total") } }
  @Published var zikirSaved: [String] { didSet { d.set(zikirSaved, forKey: "zikir_saved") } }

  // Hatim
  @Published var readJuz: Set<Int> { didSet { d.set(Array(readJuz), forKey: "hatim_juz") } }
  @Published var readSurahs: Set<Int> { didSet { d.set(Array(readSurahs), forKey: "hatim_surah") } }
  @Published var hatimCompleted: Int { didSet { d.set(hatimCompleted, forKey: "hatim_completed") } }
  @Published var lastPage: Int { didSet { d.set(lastPage, forKey: "hatim_last_page") } }
  @Published var bookmarkPage: Int { didSet { d.set(bookmarkPage, forKey: "hatim_bookmark_page") } }
  @Published var readerFontStep: Int { didSet { d.set(readerFontStep, forKey: "hatim_font_step") } }

  // Kaza
  @Published var kazaRemainingMap: [String: Int] { didSet { d.set(kazaRemainingMap, forKey: "kaza_kalan"); PlanStore.qadaLeft = kazaTotalRemaining; planChanged() } }
  @Published var kazaPrayedMap: [String: Int] { didSet { d.set(kazaPrayedMap, forKey: "kaza_kilinan") } }

  // Namaz takibi: kılınmayan vakitler otomatik kazaya eklensin mi (widget/Siri ile ortak depo)
  @Published var autoKaza: Bool { didSet { s.set(autoKaza, forKey: PrayerLog.autoKazaKey) } }
  /// Kilit ekranında sıradaki vakte canlı geri sayım (Canlı Etkinlik)
  @Published var liveActivityEnabled: Bool { didSet { d.set(liveActivityEnabled, forKey: "key_live_activity"); LiveActivityManager.refresh() } }
  /// Kıldım işaretleri değişince arayüzü tazelemek için sayaç
  @Published var prayerLogVersion = 0
  /// Günlük Kur'an / zikir kayıtları değişince artar (DailyLog).
  @Published var dailyLogVersion = 0

  // Gün planı (veri PlanStore'da, App Group'ta durur)
  @Published var planBlocks: [PlanBlock] { didSet { PlanStore.blocks = planBlocks; planChanged() } }
  @Published var planDuration: Int { didSet { PlanStore.duration = planDuration; planChanged() } }
  @Published var planFriday: Bool { didSet { PlanStore.fridayMosque = planFriday; planChanged() } }
  @Published var planQadaPace: Int { didSet { PlanStore.qadaPace = planQadaPace; planChanged() } }
  /// Önerilen saat gelince hatırlat
  @Published var planReminders: Bool { didSet { d.set(planReminders, forKey: "key_plan_reminders"); reschedule() } }
  /// Sabah 08:00'de günün planını özetle
  @Published var planMorning: Bool { didSet { d.set(planMorning, forKey: "key_plan_morning"); reschedule() } }
  /// Plan verisi değişince ekranları tazelemek için sayaç
  @Published var planVersion = 0

  private init() {
    let d = UserDefaults.standard, s = Shared.defaults
    func b(_ k: String, _ def: Bool) -> Bool { d.object(forKey: k) == nil ? def : d.bool(forKey: k) }
    func i(_ k: String, _ def: Int) -> Int { d.object(forKey: k) == nil ? def : d.integer(forKey: k) }
    onboardingCompleted = d.bool(forKey: "key_onboarding_completed")
    userName = d.string(forKey: "key_user_name") ?? ""
    country = s.string(forKey: "key_country") ?? "Türkiye"
    province = s.string(forKey: "key_province") ?? "İstanbul"
    district = s.string(forKey: "key_district") ?? "Fatih"
    themeMode = AppThemeMode(rawValue: s.string(forKey: "key_theme_mode") ?? "") ?? .SYSTEM
    colorTheme = AppColorTheme(rawValue: s.string(forKey: "key_color_theme") ?? "") ?? .SARAY
    let lang = d.string(forKey: "key_language") ?? (Locale.preferredLanguages.first?.hasPrefix("tr") == false ? "en" : "tr")
    language = lang
    L10n.current = lang
    autoLocation = b("key_auto_location", true)
    useCoordinates = s.bool(forKey: "key_use_coords")
    notificationsEnabled = d.bool(forKey: "key_notif_enabled")
    notifyImsak = b("key_notify_imsak", true)
    notifyOgle = b("key_notify_ogle", true)
    notifyIkindi = b("key_notify_ikindi", true)
    notifyIftar = b("key_notify_iftar", true)
    notifyYatsi = b("key_notify_yatsi", true)
    remindBeforeImsak = b("key_remind_before_imsak", false)
    remindBeforeImsakMinutes = i("key_remind_before_imsak_min", 45)
    remindBeforeIftar = b("key_remind_before_iftar", true)
    remindBeforeIftarMinutes = i("key_remind_before_iftar_min", 15)
    ezanSound = b("key_ezan_sound", true)
    fastingDates = Set((s.array(forKey: "key_fasting_dates") as? [String]) ?? [])
    fastingStatus = (d.dictionary(forKey: "key_fasting_status") as? [String: String]) ?? [:]
    notes = (d.array(forKey: "key_ramadan_notes") as? [String]) ?? []
    zikirCount = d.integer(forKey: "zikir_count")
    zikirMode = d.string(forKey: "zikir_mode") ?? "33"
    zikirTesbihatStep = d.integer(forKey: "zikir_tesbihat_step")
    zikirTotal = d.integer(forKey: "zikir_total")
    zikirSaved = (d.array(forKey: "zikir_saved") as? [String]) ?? []
    readJuz = Set((d.array(forKey: "hatim_juz") as? [Int]) ?? [])
    readSurahs = Set((d.array(forKey: "hatim_surah") as? [Int]) ?? [])
    hatimCompleted = d.integer(forKey: "hatim_completed")
    lastPage = i("hatim_last_page", 1)
    bookmarkPage = d.integer(forKey: "hatim_bookmark_page")
    readerFontStep = i("hatim_font_step", 1)
    kazaRemainingMap = (d.dictionary(forKey: "kaza_kalan") as? [String: Int]) ?? [:]
    kazaPrayedMap = (d.dictionary(forKey: "kaza_kilinan") as? [String: Int]) ?? [:]
    planBlocks = PlanStore.blocks
    planDuration = PlanStore.duration
    planFriday = PlanStore.fridayMosque
    planQadaPace = PlanStore.qadaPace
    planReminders = b("key_plan_reminders", true)
    planMorning = b("key_plan_morning", true)
    autoKaza = s.object(forKey: PrayerLog.autoKazaKey) == nil ? true : s.bool(forKey: PrayerLog.autoKazaKey)
    liveActivityEnabled = b("key_live_activity", true)
    NotificationCenter.default.addObserver(forName: PrayerLog.changedNotification, object: nil, queue: .main) { [weak self] _ in
      self?.prayerLogVersion += 1
      WidgetCenter.shared.reloadAllTimelines()
      LiveActivityManager.refresh()
      self?.reschedule()  // kılınan vakit için hatırlatma gelmesin
    }
    PlanStore.qadaLeft = kazaTotalRemaining
    if s.string(forKey: "key_language") == nil { s.set(lang, forKey: "key_language") }
  }

  /// Plan yeniden hesaplanmalı: ekranlar, widget ve hatırlatmalar tazelenir.
  func planChanged() {
    planVersion += 1
    WidgetCenter.shared.reloadAllTimelines()
    reschedule()
  }

  var locationLabel: String { "\(province) / \(district)" }

  private var suppressLocationReload = false

  /// GPS'ten gelen konumu tek seferde uygular (vakitler bir kez yeniden yüklenir).
  func applyAutoLocation(country: String, province: String, district: String, useCoordinates: Bool) {
    suppressLocationReload = true
    self.useCoordinates = useCoordinates
    self.country = country
    self.province = province
    self.district = district
    suppressLocationReload = false
    locationChanged()
  }

  /// Listeden elle seçim: otomatik konum kapanır.
  func applyManualLocation(country: String, province: String, district: String) {
    suppressLocationReload = true
    autoLocation = false
    useCoordinates = false
    self.country = country
    self.province = province
    self.district = district
    suppressLocationReload = false
    locationChanged()
  }

  private func locationChanged() {
    if suppressLocationReload { return }
    PrayerService.shared.reload()
    WidgetCenter.shared.reloadAllTimelines()
  }

  private var rescheduleWork: DispatchWorkItem?
  func reschedule() {
    rescheduleWork?.cancel()
    let w = DispatchWorkItem { NotificationScheduler.rescheduleAll() }
    rescheduleWork = w
    DispatchQueue.main.asyncAfter(deadline: .now() + 0.6, execute: w)
  }

  // MARK: Oruç
  func isFastingDay(_ key: String) -> Bool { RamadanCalendar.isRamadanDay(key) || fastingDates.contains(key) }

  @discardableResult
  func toggleFastingDate(_ key: String) -> Bool {
    if fastingDates.contains(key) {
      fastingDates.remove(key); fastingStatus[key] = nil; return false
    }
    fastingDates.insert(key); fastingStatus[key] = "fasted"; return true
  }

  func setFastingStatus(_ key: String, _ status: String) {
    fastingStatus[key] = status
    if status == "fasted" { fastingDates.insert(key) } else { fastingDates.remove(key) }
  }

  // MARK: Zikir
  func saveZikir(_ entry: String) { zikirSaved = Array(([entry] + zikirSaved).prefix(20)) }

  // MARK: Hatim
  func toggleJuz(_ j: Int) { if readJuz.contains(j) { readJuz.remove(j) } else { readJuz.insert(j) } }
  func toggleSurah(_ n: Int) { if readSurahs.contains(n) { readSurahs.remove(n) } else { readSurahs.insert(n) } }
  func completeHatim() { hatimCompleted += 1; readJuz = []; readSurahs = [] }

  // MARK: Kaza
  func kazaRemaining(_ v: KazaVakit) -> Int { kazaRemainingMap[v.rawValue] ?? 0 }
  func kazaPrayed(_ v: KazaVakit) -> Int { kazaPrayedMap[v.rawValue] ?? 0 }
  var kazaTotalRemaining: Int { KazaVakit.allCases.reduce(0) { $0 + kazaRemaining($1) } }
  var kazaTotalPrayed: Int { KazaVakit.allCases.reduce(0) { $0 + kazaPrayed($1) } }
  func kazaMarkPrayed(_ v: KazaVakit) {
    let r = kazaRemaining(v); guard r > 0 else { return }
    kazaRemainingMap[v.rawValue] = r - 1
    kazaPrayedMap[v.rawValue] = kazaPrayed(v) + 1
  }
  func kazaAdd(_ v: KazaVakit, _ n: Int) { kazaRemainingMap[v.rawValue] = max(0, kazaRemaining(v) + n) }
  func kazaAddDays(_ days: Int, includeVitir: Bool) {
    for v in KazaVakit.allCases where v != .vitir || includeVitir { kazaRemainingMap[v.rawValue] = kazaRemaining(v) + days }
  }
  /// Takipte işaretlenmeyen geçmiş vakitleri kaza borcuna ekler (her gün yalnız bir kez).
  @discardableResult
  func applyAutoKaza(today: Date = Date()) -> Int {
    // İmsaktan önce dünün yatsısı hâlâ kılınabilir: dün henüz kazaya işlenmez
    let beforeImsak = PrayerLog.currentVakit(PrayerCache.timesFor(date: today), now: today) == nil
    let missed = PrayerLog.reconcileMissed(today: today, includeYesterday: !beforeImsak)
    var n = 0
    for (v, c) in missed { if let k = KazaVakit(rawValue: v.kazaKey) { kazaAdd(k, c); n += c } }
    return n
  }

  /// Bugünün bir vaktini işaretle / kaldır.
  func togglePrayed(_ v: FarzVakit, on date: Date = Date()) {
    PrayerLog.toggle(v, on: DateUtil.dateKey(date))
  }

  func kazaReset() { kazaRemainingMap = [:]; kazaPrayedMap = [:] }
}

enum KazaVakit: String, CaseIterable, Identifiable {
  case sabah, ogle, ikindi, aksam, yatsi, vitir
  var id: String { rawValue }
  var name: String {
    let tr = ["sabah": "Sabah", "ogle": "Öğle", "ikindi": "İkindi", "aksam": "Akşam", "yatsi": "Yatsı", "vitir": "Vitir"][rawValue]!
    let en = ["sabah": "Fajr", "ogle": "Dhuhr", "ikindi": "Asr", "aksam": "Maghrib", "yatsi": "Isha", "vitir": "Witr"][rawValue]!
    return L10n.isEnglish ? en : tr
  }
  var arabic: String { ["sabah": "الصبح", "ogle": "الظهر", "ikindi": "العصر", "aksam": "المغرب", "yatsi": "العشاء", "vitir": "الوتر"][rawValue]! }
}
