import Foundation
import EventKit

/// Telefon takvimi (isteğe bağlı). Yalnızca dolu saatleri okur; hiçbir şey cihazdan çıkmaz.
/// İzin verilmezse plan, elle girilen saatlerle aynen çalışır.
final class CalendarSource: ObservableObject {
  static let shared = CalendarSource()
  static let onKey = PlanStore.calendarOnKey

  let store = EKEventStore()
  /// Kullanıcı bağlamak istedi ama sistem izni kapalı
  @Published private(set) var denied = false
  @Published private(set) var isOn = Shared.defaults.bool(forKey: CalendarSource.onKey)

  private init() {
    NotificationCenter.default.addObserver(forName: .EKEventStoreChanged, object: store, queue: .main) { [weak self] _ in self?.refresh() }
  }

  var hasAccess: Bool {
    let s = EKEventStore.authorizationStatus(for: .event)
    if #available(iOS 17.0, *) { return s == .fullAccess }
    return s == .authorized
  }

  /// İzin ister ve bağlar.
  func connect() {
    let done: (Bool, Error?) -> Void = { ok, _ in
      DispatchQueue.main.async {
        self.denied = !ok
        self.set(on: ok)
      }
    }
    if #available(iOS 17.0, *) { store.requestFullAccessToEvents(completion: done) }
    else { store.requestAccess(to: .event, completion: done) }
  }

  func disconnect() { denied = false; set(on: false) }

  private func set(on: Bool) {
    isOn = on
    Shared.defaults.set(on, forKey: Self.onKey)
    if on { refresh() } else { PlanStore.calendarBusy = [:] }
    AppData.shared.planChanged()
  }

  /// Dünden 9 gün sonrasına kadar dolu saatleri yeniden okur.
  func refresh() {
    guard isOn else { return }
    guard hasAccess else {
      // İzin Ayarlar'dan geri alınmış: eski etkinlikler planda kalmasın
      denied = true
      set(on: false)
      return
    }
    let from = DateUtil.addDays(-1, to: DateUtil.startOfDay(Date()))
    let to = DateUtil.addDays(10, to: from)
    let events = store.events(matching: store.predicateForEvents(withStart: from, end: to, calendars: nil))
    var out: [String: [BusyBlock]] = [:]
    for (i, e) in events.enumerated() where Self.isBusy(e) {
      guard let s = e.startDate, let f = e.endDate else { continue }
      let title: String = e.title ?? ""
      let start = DayPlanner.minute(s, on: s), end = DayPlanner.minute(f, on: s)
      out[DateUtil.dateKey(s), default: []].append(
        BusyBlock(id: "cal\(i)", title: title.isEmpty ? (L10n.isEnglish ? "Event" : "Etkinlik") : title, start: start, end: end, source: .calendar))
    }
    if out != PlanStore.calendarBusy {
      PlanStore.calendarBusy = out
      AppData.shared.planChanged()
    }
  }

  /// Tüm gün süren, "müsait" işaretli, iptal/reddedilmiş, 14 saatten uzun etkinlikler ve planın kendi eklediği
  /// namaz etkinlikleri dolu sayılmaz.
  static func isBusy(_ e: EKEvent) -> Bool {
    if e.isAllDay || e.availability == .free || e.status == .canceled { return false }
    if e.url?.scheme == planURL.scheme { return false }
    if e.attendees?.first(where: { $0.isCurrentUser })?.participantStatus == .declined { return false }
    let len = e.endDate.timeIntervalSince(e.startDate)
    return len > 0 && len <= 14 * 3600
  }

  static let planURL = URL(string: "ezanvakit://plan")!

  /// Önerilen saati takvime yazmak için hazır etkinlik (kullanıcı sistem ekranında onaylar).
  func event(for slot: PlanSlot, day: Date) -> EKEvent {
    let e = EKEvent(eventStore: store)
    e.title = L10n.isEnglish ? "\(PlanText.name(slot)) prayer" : "\(PlanText.name(slot)) namazı"
    e.startDate = DayPlanner.date(slot.start, on: day)
    e.endDate = DayPlanner.date(slot.end, on: day)
    e.availability = .busy
    e.url = Self.planURL
    return e
  }
}
