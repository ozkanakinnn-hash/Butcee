import SwiftUI
import BackgroundTasks
import UserNotifications

final class AppDelegate: NSObject, UIApplicationDelegate, UNUserNotificationCenterDelegate {
  func application(_ application: UIApplication, didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil) -> Bool {
    UNUserNotificationCenter.current().delegate = self
    NotificationScheduler.registerCategories()
    BGTaskScheduler.shared.register(forTaskWithIdentifier: "akin.ai2.refresh", using: nil) { task in
      // Arka planda vakitleri tazele ve önümüzdeki günlerin bildirimlerini yeniden planla
      DispatchQueue.main.async {
        PrayerService.shared.reload()
        AppDelegate.scheduleRefresh()
        DispatchQueue.main.asyncAfter(deadline: .now() + 10) { task.setTaskCompleted(success: true) }
      }
    }
    return true
  }

  static func scheduleRefresh() {
    let req = BGAppRefreshTaskRequest(identifier: "akin.ai2.refresh")
    req.earliestBeginDate = Date(timeIntervalSinceNow: 6 * 3600)
    try? BGTaskScheduler.shared.submit(req)
  }

  // Bildirim eylemleri: "Kıldım" / "20 dk sonra hatırlat"
  func userNotificationCenter(_ center: UNUserNotificationCenter, didReceive response: UNNotificationResponse,
                              withCompletionHandler completionHandler: @escaping () -> Void) {
    let info = response.notification.request.content.userInfo
    let action = response.actionIdentifier
    DispatchQueue.main.async {
      NotificationScheduler.handle(action: action, userInfo: info)
      completionHandler()
    }
  }

  // Uygulama açıkken de bildirimi göster
  func userNotificationCenter(_ center: UNUserNotificationCenter, willPresent notification: UNNotification,
                              withCompletionHandler completionHandler: @escaping (UNNotificationPresentationOptions) -> Void) {
    completionHandler([.banner, .sound, .list])
  }
}

@main
struct RamazanRehberiApp: App {
  @UIApplicationDelegateAdaptor(AppDelegate.self) var delegate
  @StateObject private var store = AppData.shared
  @StateObject private var prayers = PrayerService.shared
  @Environment(\.scenePhase) private var phase

  init() {
    QuranText.shared.preload()
    MidnightChrome.apply()
  }

  var body: some Scene {
    WindowGroup {
      ThemedRoot()
        .environmentObject(store)
        .environmentObject(prayers)
        .onAppear {
          AutoLocator.shared.refreshIfEnabled()
          prayers.reload()
          #if DEBUG
          if UserDefaults.standard.bool(forKey: "debug_seed_log") {
            PrayerLog.seedSample()
            if store.kazaTotalRemaining == 0 { store.kazaAdd(.sabah, 14); store.kazaAdd(.yatsi, 9); store.kazaAdd(.ikindi, 6) }
          }
          if UserDefaults.standard.bool(forKey: "debug_reset_plan") { store.planBlocks = []; store.planQadaPace = 0 }
          // -debug_seed_plan YES: örnek iş günü (ekran görüntüleri)
          if UserDefaults.standard.bool(forKey: "debug_seed_plan") {
            let en = L10n.isEnglish, today = DateUtil.dateKey(AppClock.now())
            store.planBlocks = [
              PlanBlock(title: en ? "Work" : "İş", start: 540, end: 1080, breakStart: 780, breakEnd: 840, weekdays: [2, 3, 4, 5, 6]),
              PlanBlock(title: en ? "Project meeting" : "Proje toplantısı", start: 825, end: 870, date: today),
              PlanBlock(title: en ? "English class" : "İngilizce kursu", start: 1140, end: 1245, weekdays: [4]),
            ]
            store.planQadaPace = 2
            PlanStore.delays = ["ogle": Dictionary(uniqueKeysWithValues: (1...7).map { ("2026-01-0\($0)", 24 + $0) })]
            PrayerLog.defaults.set([today: [0]], forKey: PrayerLog.key)
            store.planVersion += 1
          }
          #endif
          CalendarSource.shared.refresh()
          store.applyAutoKaza()
          AppDelegate.scheduleRefresh()
        }
    }
    .onChange(of: phase) { p in
      if p == .active {
        AutoLocator.shared.refreshIfEnabled()
        prayers.reload()
        CalendarSource.shared.refresh()
        store.applyAutoKaza()
        store.prayerLogVersion += 1  // widget/Siri'den gelen işaretleri göster
      }
    }
  }
}

/// Midnight Blue paletini uygular; dil değişince arayüzü yeniden kurar.
/// Uygulama her zaman koyu görünümde çalışır (eski açık/koyu/sistem seçimi kaldırıldı, kayıtlı değer silinmez).
struct ThemedRoot: View {
  @EnvironmentObject var store: AppData

  var body: some View {
    let palette = Palette.midnight
    Group {
      if store.onboardingCompleted {
        RootView()
      } else {
        OnboardingView()
      }
    }
    .id(store.language)
    .environment(\.palette, palette)
    .tint(palette.primary)
    .preferredColorScheme(store.themeMode == .LIGHT ? .light : (store.themeMode == .DARK ? .dark : nil))
  }
}
