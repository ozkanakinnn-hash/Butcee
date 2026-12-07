import Foundation
import UserNotifications

/// Teslimattan 2 saat önce yerel bildirim.
enum ReminderService {
    private static func identifier(_ order: Order) -> String { "order-\(order.number)" }

    static func requestPermission() async -> Bool {
        let center = UNUserNotificationCenter.current()
        let granted = try? await center.requestAuthorization(options: [.alert, .sound, .badge])
        return granted ?? false
    }

    static func schedule(order: Order) {
        let center = UNUserNotificationCenter.current()
        center.removePendingNotificationRequests(withIdentifiers: [identifier(order)])
        guard order.reminderEnabled, order.status.isActive else { return }
        let fire = order.deliveryAt.addingTimeInterval(-2 * 3600)
        guard fire > Date() else { return }

        let content = UNMutableNotificationContent()
        content.title = Lf("reminder_title_fmt", order.number)
        let customer = order.customerName.isEmpty ? L("customer") : order.customerName
        content.body = Lf("reminder_body_fmt", customer, Fmt.dateTime(order.deliveryAt))
        content.sound = .default
        let comps = Calendar.current.dateComponents([.year, .month, .day, .hour, .minute], from: fire)
        let trigger = UNCalendarNotificationTrigger(dateMatching: comps, repeats: false)
        center.add(UNNotificationRequest(identifier: identifier(order), content: content, trigger: trigger))
    }

    static func cancel(order: Order) {
        UNUserNotificationCenter.current().removePendingNotificationRequests(withIdentifiers: [identifier(order)])
    }
}
