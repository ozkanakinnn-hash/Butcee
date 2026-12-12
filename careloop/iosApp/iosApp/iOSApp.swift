import SwiftUI
import UIKit
import UserNotifications
import FirebaseCore
import FirebaseMessaging
import GoogleSignIn
import Shared

/// CareLoop iPhone giriş noktası. Arayüzün tamamı Kotlin/Compose ortak modülündedir (shared).
@main
struct CareLoopApp: App {
    @UIApplicationDelegateAdaptor(AppDelegate.self) var appDelegate

    var body: some Scene {
        WindowGroup {
            ComposeView()
                .ignoresSafeArea(.all)
                .onOpenURL { url in
                    if GIDSignIn.sharedInstance.handle(url) { return }
                    Host.shared.offerDeepLink(url: url.absoluteString)
                }
        }
    }
}

struct ComposeView: UIViewControllerRepresentable {
    func makeUIViewController(context: UIViewControllerRepresentableContext<ComposeView>) -> UIViewController {
        MainViewControllerKt.MainViewController()
    }
    func updateUIViewController(_ uiViewController: UIViewController, context: UIViewControllerRepresentableContext<ComposeView>) {}
}

final class AppDelegate: NSObject, UIApplicationDelegate, UNUserNotificationCenterDelegate, MessagingDelegate {
    func application(_ application: UIApplication,
                     didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil) -> Bool {
        FirebaseApp.configure()
        AppInfo.shared.versionName = Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? "1.0"
        Host.shared.bridge = HostBridgeImpl()
        UNUserNotificationCenter.current().delegate = self
        Messaging.messaging().delegate = self
        // Uzak bildirim kaydı izin istemez; görünür bildirim izni ayarlar ekranından istenir.
        application.registerForRemoteNotifications()
        return true
    }

    func application(_ application: UIApplication, didRegisterForRemoteNotificationsWithDeviceToken deviceToken: Data) {
        Messaging.messaging().apnsToken = deviceToken
    }

    func messaging(_ messaging: Messaging, didReceiveRegistrationToken fcmToken: String?) {
        guard let token = fcmToken, !token.isEmpty else { return }
        FcmTokenRegistrar.shared.saveTokenForCurrentUser(context: Shared.Context(), token: token) { _ in }
    }

    // Uygulama açıkken de bildirim gösterilir.
    func userNotificationCenter(_ center: UNUserNotificationCenter, willPresent notification: UNNotification,
                                withCompletionHandler completionHandler: @escaping (UNNotificationPresentationOptions) -> Void) {
        completionHandler([.banner, .sound, .list])
    }

    // Bildirime dokununca ilgili ekran açılır (careloop:// bağlantısı ortak koda iletilir).
    func userNotificationCenter(_ center: UNUserNotificationCenter, didReceive response: UNNotificationResponse,
                                withCompletionHandler completionHandler: @escaping () -> Void) {
        let info = response.notification.request.content.userInfo
        func s(_ k: String) -> String { (info[k] as? String) ?? "" }
        var comps = URLComponents()
        comps.scheme = "careloop"
        if !s("medId").isEmpty {
            comps.host = "reminder"
            comps.queryItems = [URLQueryItem(name: "medId", value: s("medId")),
                                URLQueryItem(name: "patientId", value: s("patientId")),
                                URLQueryItem(name: "time", value: s("timeStr"))]
        } else if !s("apptId").isEmpty {
            comps.host = "appointment"
            comps.queryItems = [URLQueryItem(name: "patientId", value: s("patientId"))]
        } else if !s("caregiverPatientId").isEmpty || !s("open_caregiver_patient_id").isEmpty {
            comps.host = "caregiver"
            let pid = s("caregiverPatientId").isEmpty ? s("open_caregiver_patient_id") : s("caregiverPatientId")
            comps.queryItems = [URLQueryItem(name: "patientId", value: pid)]
        }
        if comps.host != nil, let url = comps.url?.absoluteString {
            Host.shared.offerDeepLink(url: url)
        }
        completionHandler()
    }
}
