import SwiftUI
import UserNotifications

private func tr(_ a: String, _ b: String) -> String { L10n.isEnglish ? b : a }

// MARK: - Bildirim sihirbazı (iOS)

struct NotificationWizardView: View {
  @Environment(\.palette) var p
  @EnvironmentObject var store: AppData
  @State private var status: UNAuthorizationStatus = .notDetermined
  @State private var pending = 0
  @State private var testSent = false

  var body: some View {
    ScrollView {
      VStack(alignment: .leading, spacing: 12) {
        Text(tr("Ezan ve iftar bildirimlerinin vaktinde gelmesi için adımları kontrol edin.", "Check these steps so adhan and iftar notifications arrive on time."))
          .font(.system(size: 14)).foregroundStyle(p.onSurfaceVariant)
        step(1, tr("Bildirim izni", "Notification permission"),
             status == .authorized || status == .provisional ? tr("İzin verildi ✓", "Allowed ✓") : tr("İzin verilmedi", "Not allowed"),
             ok: status == .authorized || status == .provisional,
             action: status == .denied ? tr("Ayarları Aç", "Open Settings") : tr("İzin ver", "Allow")) {
          if status == .denied { openSettings() } else { NotificationScheduler.requestPermission { _ in refresh() } }
        }
        step(2, tr("Uygulama bildirimleri", "App notifications"),
             store.notificationsEnabled ? tr("Açık ✓", "On ✓") : tr("Kapalı", "Off"), ok: store.notificationsEnabled,
             action: store.notificationsEnabled ? nil : tr("Aç", "Turn on")) { store.notificationsEnabled = true; refresh() }
        step(3, tr("Planlanan bildirimler", "Scheduled notifications"),
             tr("Önümüzdeki günler için \(pending) bildirim hazır", "\(pending) notifications ready for the coming days"), ok: pending > 0,
             action: tr("Yenile", "Refresh")) { NotificationScheduler.rescheduleAll(); DispatchQueue.main.asyncAfter(deadline: .now() + 1) { refresh() } }
        step(4, tr("Odak / Rahatsız Etme", "Focus / Do Not Disturb"),
             tr("Odak modu açıksa Ezan & Vakit'i izin verilen uygulamalara ekleyin.", "If a Focus mode is on, add Ezan & Vakit to allowed apps."), ok: nil,
             action: tr("Ayarları Aç", "Open Settings")) { openSettings() }
        step(5, tr("Uygulamayı ara sıra açın", "Open the app now and then"),
             tr("iOS bildirimleri önceden planlar; uygulamayı haftada bir açmak vakitleri tazeler.", "iOS schedules notifications in advance; opening the app weekly refreshes the times."), ok: nil, action: nil) {}
        Button {
          NotificationScheduler.sendTest(); testSent = true
        } label: {
          Text(testSent ? tr("✅ 10 saniye içinde test bildirimi gelecek", "✅ A test notification will arrive in 10 seconds") : tr("🔔 Bildirimi Test Et", "🔔 Test Notification"))
            .font(.system(size: 15, weight: .bold)).foregroundStyle(p.onPrimary).frame(maxWidth: .infinity).padding(15)
            .background(RoundedRectangle(cornerRadius: 16).fill(p.primary))
        }.buttonStyle(.plain).padding(.top, 6)
        Text(tr("Testten sonra uygulamayı kapatıp telefonu kilitleyin; bildirim ezan sesiyle gelmeli.", "After tapping, close the app and lock the phone; the notification should arrive with the adhan sound."))
          .font(.system(size: 12)).foregroundStyle(p.onSurfaceVariant)
      }.padding(16)
    }
    .screen()
    .navigationTitle(t("Bildirim Sihirbazı"))
    .onAppear { refresh() }
  }

  private func refresh() {
    NotificationScheduler.authorizationStatus { status = $0 }
    UNUserNotificationCenter.current().getPendingNotificationRequests { r in DispatchQueue.main.async { pending = r.count } }
  }

  private func openSettings() { if let u = URL(string: UIApplication.openSettingsURLString) { UIApplication.shared.open(u) } }

  private func step(_ n: Int, _ title: String, _ detail: String, ok: Bool?, action: String?, perform: @escaping () -> Void) -> some View {
    HStack(alignment: .top, spacing: 12) {
      Text(ok == true ? "✓" : "\(n)").font(.system(size: 14, weight: .bold)).foregroundStyle(p.onPrimary)
        .frame(width: 28, height: 28).background(Circle().fill(ok == true ? Midnight.bright : (ok == false ? p.tertiary : p.primary)))
      VStack(alignment: .leading, spacing: 4) {
        Text(title).font(.system(size: 15, weight: .bold))
        Text(detail).font(.system(size: 13)).foregroundStyle(p.onSurfaceVariant)
        if let action {
          Button(action, action: perform).font(.system(size: 13, weight: .semibold)).buttonStyle(.bordered).padding(.top, 2)
        }
      }
      Spacer()
    }
    .padding(14).card(radius: 18)
  }
}

