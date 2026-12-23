import Foundation
import UserNotifications

/// iOS'ta uygulama arka planda kod çalıştıramadığı için bildirimler günler öncesinden planlanır.
/// Sistem sınırı 64 bekleyen bildirim: önümüzdeki ~6 gün için vakit + sahur/iftar + günlük Ramazan bilgisi.
enum NotificationScheduler {
  static let center = UNUserNotificationCenter.current()

  static func requestPermission(_ done: ((Bool) -> Void)? = nil) {
    center.requestAuthorization(options: [.alert, .sound, .badge]) { ok, _ in
      DispatchQueue.main.async {
        if ok { AppData.shared.notificationsEnabled = true }
        done?(ok)
      }
    }
  }

  static let prayerCategory = "PRAYER"
  static let actionPrayed = "PRAYED"
  static let actionSnooze = "SNOOZE20"

  /// Ezan bildirimine basılı tutunca: "Kıldım" ve "20 dk sonra hatırlat".
  static func registerCategories() {
    let en = AppData.shared.language == "en"
    let prayed = UNNotificationAction(identifier: actionPrayed, title: en ? "Prayed ✓" : "Kıldım ✓", options: [])
    let snooze = UNNotificationAction(identifier: actionSnooze, title: en ? "Remind me in 20 min" : "20 dk sonra hatırlat", options: [])
    center.setNotificationCategories([UNNotificationCategory(identifier: prayerCategory, actions: [prayed, snooze], intentIdentifiers: [])])
  }

  /// Bildirim eylemini işler (AppDelegate'ten).
  static func handle(action: String, userInfo: [AnyHashable: Any]) {
    guard let raw = userInfo["vakit"] as? Int, let v = FarzVakit(rawValue: raw) else { return }
    let key = userInfo["date"] as? String ?? DateUtil.dateKey(Date())
    switch action {
    case actionPrayed:
      PrayerLog.set(v, on: key, prayed: true)
    case actionSnooze:
      let en = AppData.shared.language == "en"
      let c = UNMutableNotificationContent()
      c.title = en ? "⏰ \(v.name) reminder" : "⏰ \(v.name) hatırlatması"
      c.body = en ? "Have you prayed \(v.name)?" : "\(v.name) namazını kıldınız mı?"
      c.sound = .default
      c.categoryIdentifier = prayerCategory
      c.userInfo = ["vakit": v.rawValue, "date": key]
      center.add(UNNotificationRequest(identifier: "snooze_\(key)_\(v.rawValue)", content: c,
                                       trigger: UNTimeIntervalNotificationTrigger(timeInterval: 20 * 60, repeats: false)))
    default:
      break
    }
  }

  static func rescheduleAll() {
    // "20 dk sonra hatırlat" istekleri korunur; kalan her şey yeniden planlanır
    center.getPendingNotificationRequests { reqs in
      let old = reqs.map(\.identifier).filter { !$0.hasPrefix("snooze_") && $0 != "test" }
      DispatchQueue.main.async {
        center.removePendingNotificationRequests(withIdentifiers: old)
        scheduleAll()
      }
    }
  }

  private static func scheduleAll() {
    let st = AppData.shared
    guard st.notificationsEnabled else { return }
    let en = st.language == "en"
    let place = st.locationLabel
    var requests: [UNNotificationRequest] = []
    let now = Date()

    func add(_ id: String, _ date: Date, _ title: String, _ body: String, sound: String?, vakit: FarzVakit? = nil, dateKey: String? = nil) {
      guard date > now else { return }
      let c = UNMutableNotificationContent()
      c.title = title
      c.body = body
      if let v = vakit {
        c.categoryIdentifier = prayerCategory
        c.userInfo = ["vakit": v.rawValue, "date": dateKey ?? DateUtil.dateKey(date)]
      }
      c.sound = sound.map { UNNotificationSound(named: UNNotificationSoundName($0)) } ?? .default
      if #available(iOS 15.0, *) { c.interruptionLevel = .timeSensitive }
      let comps = DateUtil.cal.dateComponents([.year, .month, .day, .hour, .minute], from: date)
      requests.append(UNNotificationRequest(identifier: id, content: c, trigger: UNCalendarNotificationTrigger(dateMatching: comps, repeats: false)))
    }

    let ezan = st.ezanSound ? "ezan_aksam.caf" : nil
    // iOS en fazla 64 bekleyen bildirime izin verir: sınır dolana kadar günleri doldur (en çok 30 gün)
    for offset in 0..<30 {
      if requests.count >= 60 { break }
      let day = DateUtil.addDays(offset, to: now)
      let key = DateUtil.dateKey(day)
      let pt = PrayerCache.timesFor(date: day)
      let fasting = st.isFastingDay(key)
      func at(_ s: String) -> Date { PrayerTimeUtils.date(s, on: day) }

      if st.notifyImsak {
        add("imsak_\(key)", at(pt.imsak), en ? "🌙 Imsak Time" : "🌙 İmsak Vakti",
            en ? "Imsak time for \(place) (\(pt.imsak))." : "\(place) için imsak vakti (\(pt.imsak)).", sound: ezan, vakit: .sabah)
      }
      if st.notifyOgle {
        add("ogle_\(key)", at(pt.ogle), en ? "🕌 Dhuhr Adhan" : "🕌 Öğle Ezanı",
            en ? "Dhuhr prayer time for \(place) (\(pt.ogle))." : "\(place) için öğle namazı vakti girdi (\(pt.ogle)).", sound: ezan, vakit: .ogle)
      }
      if st.notifyIkindi {
        add("ikindi_\(key)", at(pt.ikindi), en ? "🕌 Asr Adhan" : "🕌 İkindi Ezanı",
            en ? "Asr prayer time for \(place) (\(pt.ikindi))." : "\(place) için ikindi namazı vakti girdi (\(pt.ikindi)).", sound: ezan, vakit: .ikindi)
      }
      if st.notifyIftar {
        if fasting {
          add("aksam_\(key)", at(pt.aksam), en ? "🕌 Maghrib Adhan • Iftar Time" : "🕌 Akşam Ezanı • İftar Vakti",
              en ? "It's iftar time for \(place) (\(pt.aksam)). May Allah accept your fast! 🤲" : "\(place) için iftar vakti (\(pt.aksam)). Allah orucunuzu kabul etsin! 🤲", sound: ezan, vakit: .aksam)
        } else {
          add("aksam_\(key)", at(pt.aksam), en ? "🕌 Maghrib Adhan" : "🕌 Akşam Ezanı",
              en ? "Maghrib prayer time for \(place) (\(pt.aksam))." : "\(place) için akşam namazı vakti girdi (\(pt.aksam)).", sound: ezan, vakit: .aksam)
        }
      }
      if st.notifyYatsi {
        add("yatsi_\(key)", at(pt.yatsi), en ? "🕌 Isha Adhan" : "🕌 Yatsı Ezanı",
            en ? "Isha prayer time for \(place) (\(pt.yatsi))." : "\(place) için yatsı namazı vakti girdi (\(pt.yatsi)).", sound: ezan, vakit: .yatsi)
      }
      if fasting {
        if st.remindBeforeImsak {
          let m = st.remindBeforeImsakMinutes
          add("sahur_\(key)", at(pt.imsak).addingTimeInterval(TimeInterval(-m * 60)),
              en ? "🌙 \(m) minutes left until suhoor ends" : "🌙 Sahura \(m) dakika kaldı",
              AppContent.shared.sahurMotivation.randomElement() ?? "", sound: "sahur_davul.caf")
        }
        if st.remindBeforeIftar {
          let m = st.remindBeforeIftarMinutes
          add("iftar_\(key)", at(pt.aksam).addingTimeInterval(TimeInterval(-m * 60)),
              en ? "🍽️ \(m) minutes until iftar" : "🍽️ İftara \(m) dakika kaldı",
              AppContent.shared.iftarMotivation.randomElement() ?? "", sound: "bildirim_ney.caf")
        }
      }
      // Gün planı: önerilen saat vakit girişinden uzaksa hatırlat; sabah günün özeti (yalnız 3 gün, sınır dolmasın)
      if offset < 3 && PlanStore.isSetUp {
        L10n.current = st.language
        let plan = PlanStore.plan(for: day, now: offset == 0 ? now : nil)
        let prayed = PrayerLog.prayed(on: key)
        if st.planMorning {
          add("plan_\(key)", at("08:00"), en ? "🗓️ Today's plan" : "🗓️ Bugünün planı", PlanText.summary(plan), sound: "bildirim_ney.caf")
        }
        if st.planReminders {
          for s in plan.slots where !prayed.contains(s.vakit) && s.state != .passed && s.start - s.window.start >= 20 {
            let body = PlanText.reason(s) + (PlanText.qada(s).map { " \($0)" } ?? "")
            add("slot_\(s.vakit.rawValue)_\(key)", DayPlanner.date(s.start, on: day),
                "🗓️ \(PlanText.name(s)) \(PlanText.time(s))", body, sound: "bildirim_ney.caf", vakit: s.vakit, dateKey: key)
          }
        }
      }
      if let rd = RamadanCalendar.dayOfRamadan(day) {
        L10n.current = st.language
        add("tip_\(key)", at("10:30"), en ? "🌙 Ramadan Day \(rd) • Daily Tip" : "🌙 Ramazan'ın \(rd). Günü • Günün Bilgisi",
            AppContent.shared.tipForDay(rd).text, sound: "bildirim_ney.caf")
      }
    }
    requests.sort { a, b in
      let da = (a.trigger as? UNCalendarNotificationTrigger)?.nextTriggerDate() ?? .distantFuture
      let db = (b.trigger as? UNCalendarNotificationTrigger)?.nextTriggerDate() ?? .distantFuture
      return da < db
    }
    let scheduled = Array(requests.prefix(60))
    for r in scheduled { center.add(r) }
    // Son planlanan günde: bildirimlerin devam etmesi için uygulamayı açma hatırlatması
    if let last = scheduled.last.flatMap({ ($0.trigger as? UNCalendarNotificationTrigger)?.nextTriggerDate() }) {
      let c = UNMutableNotificationContent()
      c.title = en ? "🔔 Keep adhan notifications on" : "🔔 Ezan bildirimleri devam etsin"
      c.body = en ? "Open Ezan & Vakit once so the next days' prayer notifications are scheduled." : "Sonraki günlerin vakit bildirimleri için Ezan & Vakit'i bir kez açın."
      c.sound = .default
      let at = DateUtil.cal.date(bySettingHour: 12, minute: 0, second: 0, of: last) ?? last
      let comps = DateUtil.cal.dateComponents([.year, .month, .day, .hour, .minute], from: at > now ? at : last.addingTimeInterval(60))
      center.add(UNNotificationRequest(identifier: "refresh_reminder", content: c, trigger: UNCalendarNotificationTrigger(dateMatching: comps, repeats: false)))
    }
  }

  /// "Bildirimi test et": 10 saniye sonra ezan sesiyle örnek bildirim.
  static func sendTest() {
    let en = AppData.shared.language == "en"
    let c = UNMutableNotificationContent()
    c.title = en ? "✅ Notification test successful" : "✅ Bildirim testi başarılı"
    c.body = en ? "Adhan and reminders will arrive on time on this phone." : "Ezan ve hatırlatıcılar bu telefonda vaktinde gelecek."
    c.sound = UNNotificationSound(named: UNNotificationSoundName("ezan_aksam.caf"))
    center.add(UNNotificationRequest(identifier: "test", content: c, trigger: UNTimeIntervalNotificationTrigger(timeInterval: 10, repeats: false)))
  }

  static func authorizationStatus(_ done: @escaping (UNAuthorizationStatus) -> Void) {
    center.getNotificationSettings { s in DispatchQueue.main.async { done(s.authorizationStatus) } }
  }
}
