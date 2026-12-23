import SwiftUI

/// Alt alt sekmelerden açılan alt ekranlar.
enum Route: Hashable {
  case qibla, zikirmatik, kaza, hatim, notificationWizard
  case ramadanGuide, notes, settings, widgets, calendar, spiritual, tracking
  case quranList(tab: Int)
  case quranReader(page: Int)
  case surah(Int)
  case ramadanCalendar
  case ramadanDay(key: String, day: Int)
  case recipes
  case recipe(id: String)
}

struct RootView: View {
  @EnvironmentObject var store: AppData
  @Environment(\.palette) var p
  // Test/ekran görüntüsü için başlatma argümanları: -debug_start_tab N, -debug_route qibla
  #if DEBUG
  @State private var tab = UserDefaults.standard.integer(forKey: "debug_start_tab")
  #else
  @State private var tab = 0
  #endif
  /// Her sekmenin gezinme yığını ayrı tutulur; sekme değişince açık alt ekran kaybolmaz.
  @State private var paths: [[Route]] = [RootView.debugRoute(), [], [], [], []]
  @State private var keyboardVisible = false

  static func debugRoute() -> [Route] {
    #if !DEBUG
    return []  // Yayın sürümünde test argümanları devre dışı
    #endif
    switch UserDefaults.standard.string(forKey: "debug_route") ?? "" {
    case "qibla": return [.qibla]
    case "zikirmatik": return [.zikirmatik]
    case "kaza": return [.kaza]
    case "calendar": return [.calendar]
    case "spiritual": return [.spiritual]
    case "hatim": return [.hatim]
    case "wizard": return [.notificationWizard]
    case "quran": return [.quranList(tab: 0)]
    case "guide": return [.ramadanGuide]
    case "settings": return [.settings]
    case "reader": return [.quranReader(page: 2)]
    case "rcalendar": return [.ramadanCalendar]
    case "recipes": return [.recipes]
    case "recipe": return [.recipes, .recipe(id: "karniyarik")]
    case "rday": return [.ramadanCalendar, .ramadanDay(key: DateUtil.dateKey(AppClock.now()), day: RamadanCalendar.dayOfRamadan() ?? 1)]
    default: return []
    }
  }

  static let trackingTab = 3

  private var tabs: [MidnightTabBar.Item] {
    [
      .init(title: t("Bugün"), icon: .system("calendar.day.timeline.left")),
      .init(title: L10n.isEnglish ? "My week" : "Haftam", icon: .system("calendar")),
      .init(title: L10n.isEnglish ? "Ramadan" : "Ramazan", icon: .asset("ic_ramadan_guide")),
      .init(title: t("Takip"), icon: .system("checkmark.circle.fill")),
      .init(title: t("Dahası"), icon: .system("ellipsis.circle.fill")),
    ]
  }

  var body: some View {
    // Yalnızca seçili sekme çizilir: sensörler (Kıble pusulası) arka planda çalışmaz (onAppear/onDisappear doğru tetiklenir).
    // Alt menü içeriğin ALTINDA durur (üstüne binmez): kaydırılan sayfanın son satırları her zaman görünür.
    VStack(spacing: 0) {
      ZStack {
        switch tab {
        case 1: NavigationStack(path: $paths[1]) { WeekPlanView().withRoutes() }
        case 2: NavigationStack(path: $paths[2]) { RamadanGuideView().withRoutes() }
        case Self.trackingTab: NavigationStack(path: $paths[3]) { TrackingView().withRoutes() }
        case 4: NavigationStack(path: $paths[4]) { MoreHubView().withRoutes() }
        default: NavigationStack(path: $paths[0]) { HomeView(selectTab: select).withRoutes() }
        }
      }
      .frame(maxWidth: .infinity, maxHeight: .infinity)
      if !keyboardVisible {
        MidnightTabBar(items: tabs, selection: tab, onSelect: select)
      }
    }
    .background(MidnightBackdrop())
    .onReceive(NotificationCenter.default.publisher(for: UIResponder.keyboardWillShowNotification)) { _ in keyboardVisible = true }
    .onReceive(NotificationCenter.default.publisher(for: UIResponder.keyboardWillHideNotification)) { _ in keyboardVisible = false }
  }

  /// Seçili sekmeye tekrar dokunmak o sekmenin başına döner.
  private func select(_ i: Int) {
    guard paths.indices.contains(i) else { return }
    if i == tab { paths[i] = [] } else { tab = i }
    UISelectionFeedbackGenerator().selectionChanged()
  }
}

/// Yuvarlatılmış, yarı saydam alt menü. Seçili sekme parlak mavi, diğerleri soluk mavi.
struct MidnightTabBar: View {
  enum Icon { case system(String), asset(String) }
  struct Item { let title: String; let icon: Icon }

  let items: [Item]
  let selection: Int
  let onSelect: (Int) -> Void

  var body: some View {
    HStack(spacing: 0) {
      ForEach(items.indices, id: \.self) { i in
        let sel = i == selection
        Button { onSelect(i) } label: {
          VStack(spacing: 4) {
            icon(items[i].icon)
              .frame(width: 22, height: 22)
              .shadow(color: sel ? Midnight.bright.opacity(0.5) : .clear, radius: 6)
            Text(items[i].title)
              .font(.system(size: 10.5, weight: sel ? .bold : .medium))
              .lineLimit(1).minimumScaleFactor(0.7)
          }
          .foregroundStyle(sel ? Midnight.bright : Midnight.text2.opacity(0.8))
          .frame(maxWidth: .infinity)
          .padding(.top, 7).padding(.bottom, 2)
          .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel(Text(items[i].title))
        .accessibilityAddTraits(sel ? [.isButton, .isSelected] : .isButton)
      }
    }
    .padding(.horizontal, 10)
    // Tam genişlik, üst köşeler yuvarlak; zemin ana ekran çubuğunun altına kadar uzanır
    .background(
      RoundedRectangle(cornerRadius: 22, style: .continuous)
        .fill(Midnight.bg2)
        .overlay(RoundedRectangle(cornerRadius: 22, style: .continuous)
          .strokeBorder(LinearGradient(colors: [Midnight.light.opacity(0.35), Midnight.border.opacity(0.25), .clear], startPoint: .top, endPoint: .bottom), lineWidth: 1))
        .shadow(color: Midnight.shadow, radius: 12, y: -2)
        .padding(.bottom, -40)
        .ignoresSafeArea(edges: .bottom)
    )
  }

  @ViewBuilder private func icon(_ i: Icon) -> some View {
    switch i {
    case .system(let n): Image(systemName: n).font(.system(size: 18, weight: .semibold))
    case .asset(let n): Image(n).resizable().renderingMode(.template).scaledToFit().frame(width: 20, height: 20)
    }
  }
}

extension View {
  func withRoutes() -> some View {
    navigationDestination(for: Route.self) { r in
      Group {
        switch r {
        case .qibla: QiblaView()
        case .zikirmatik: ZikirmatikView()
        case .kaza: KazaView()
        case .calendar: FastingCalendarView()
        case .spiritual: SpiritualView()
        case .tracking: TrackingView()
        case .hatim: QuranListView(initialTab: 1)
        case .notificationWizard: NotificationWizardView()
        case .ramadanGuide: RamadanGuideView()
        case .notes: NotesView()
        case .settings: SettingsView()
        case .widgets: WidgetsInfoView()
        case .quranList(let tab): QuranListView(initialTab: tab)
        case .quranReader(let page): QuranReaderView(startPage: page)
        case .surah(let n): QuranReaderView(startPage: QuranText.shared.firstPage(ofSurah: n))
        case .ramadanCalendar: RamadanCalendarView()
        case .ramadanDay(let key, let day): RamadanDayView(key: key, day: day)
        case .recipes: RecipeBookView()
        case .recipe(let id): RecipeRouteView(id: id)
        }
      }
    }
  }
}

/// Ekran arka planı + başlık stili.
struct ScreenBackground: ViewModifier {
  @Environment(\.palette) var p
  func body(content: Content) -> some View {
    content.background(MidnightBackdrop()).foregroundStyle(p.onBackground)
  }
}

extension View {
  func screen() -> some View { modifier(ScreenBackground()) }

  /// Gezinme çubuğu olmayan ekranlarda kaydırılan içerik saatin ve pilin altına girmesin.
  func statusBarScrim() -> some View {
    overlay(alignment: .top) {
      Color.clear.frame(height: 0).background(
        LinearGradient(stops: [.init(color: Midnight.bg2.opacity(0.94), location: 0), .init(color: Midnight.bg2.opacity(0.94), location: 0.8), .init(color: Midnight.bg2.opacity(0), location: 1)],
                       startPoint: .top, endPoint: .bottom).ignoresSafeArea(edges: .top))
        .allowsHitTesting(false)
    }
  }
}
