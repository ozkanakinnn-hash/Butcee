import SwiftUI
import WidgetKit

/// Yalnız CI'da çalışan widget önizleme uygulaması: gerçek widget görünümlerini (Generated/ kopyaları)
/// örnek verilerle iPhone 16 widget boyutlarında çizer ve Documents/ içine PNG yazar.
@main
struct WidgetGalleryApp: App {
  init() {
    let s = Shared.defaults
    s.set("tr", forKey: "key_language")
    s.set("Manisa", forKey: "key_province")
    s.set("Saruhanlı", forKey: "key_district")
    L10n.current = "tr"
    #if DEBUG
    PrayerLog.seedSample()   // bugün 3/5 kılındı + geçmiş günler (uygulama ekran görüntüleriyle aynı)
    #endif
  }

  var body: some Scene {
    WindowGroup {
      ScrollView { GallerySheet(now: Date()) }
        .background(Color.black)
        .task { await MainActor.run { GalleryExport.run() } }
    }
  }
}

enum GalleryExport {
  @MainActor static func run() {
    let docs = FileManager.default.urls(for: .documentDirectory, in: .userDomainMask)[0]
    let now = Date()
    func save<V: View>(_ v: V, _ name: String, width: CGFloat) {
      let r = ImageRenderer(content: v.environment(\.colorScheme, .dark))
      r.scale = 3
      r.proposedSize = ProposedViewSize(width: width, height: nil)
      if let data = r.uiImage?.pngData() { try? data.write(to: docs.appendingPathComponent(name)) }
    }
    save(GallerySheet(now: now), "widget_galeri_midnight.png", width: 400)
    try? "ok".write(to: docs.appendingPathComponent("done"), atomically: true, encoding: .utf8)
  }
}

/// Örnek girişler: sağlayıcıyla aynı hesap (PrayerCache + PrayerTimeUtils.countdown).
enum Sample {
  static func entry(_ now: Date, fasting: Bool = false) -> PrayerEntry {
    let times = PrayerCache.timesFor(date: now)
    let set: Set<String> = fasting ? [DateUtil.dateKey(now)] : []
    let cd = PrayerTimeUtils.countdown(times, fastingDates: set, now: now)
    return PrayerEntry(date: now, times: times, countdown: cd, place: "Manisa / Saruhanlı", fastingDates: set, periodProgress: cd.progress)
  }
  static func spiritual(_ now: Date) -> SpiritualEntry { SpiritualEntry(date: now, item: AppContent.shared.spiritualToday(now)) }
}

struct GallerySheet: View {
  let now: Date
  // iPhone 16 widget ölçüleri (pt)
  private let small = CGSize(width: 170, height: 170)
  private let medium = CGSize(width: 364, height: 170)

  var body: some View {
    let e = Sample.entry(now)
    let ef = Sample.entry(now, fasting: true)
    let se = Sample.spiritual(now)
    VStack(alignment: .leading, spacing: 14) {
      Text("Ezan & Vakit • Widget'lar").font(.system(size: 22, weight: .bold)).foregroundStyle(.white)
      Text("Midnight Blue • örnek veri: Manisa / Saruhanlı, bugün 3/5 kılındı").font(.system(size: 12)).foregroundStyle(Color.white.opacity(0.6))

      label("Ana ekran")
      HStack(spacing: 24) {
        cell(NextPrayerView(family: .systemSmall, e: e), small, "Sıradaki Namaz")
        cell(MarkPrayedView(family: .systemSmall, e: e), small, "Kıldım")
      }
      cell(FiveTimesView(e: e), medium, "Günün Vakitleri")
      cell(SpiritualWidgetView(family: .systemMedium, e: se), medium, "Günün Manevi İklimi (orta)")
      HStack(spacing: 24) {
        cell(SpiritualWidgetView(family: .systemSmall, e: se), small, "Günün Manevi İklimi (küçük)")
        cell(FastingView(e: ef), small, "Oruç & İftar (oruçlu gün)")
      }
      HStack(spacing: 24) {
        cell(FastingView(e: e), small, "Oruç & İftar (diğer günler)")
        Spacer()
      }

      label("Kilit ekranı (iOS bunları duvar kâğıdına göre tek renge çevirir)")
      VStack(alignment: .leading, spacing: 14) {
        HStack(spacing: 16) {
          lock(NextPrayerView(family: .accessoryCircular, e: e), CGSize(width: 76, height: 76))
          lock(MarkPrayedView(family: .accessoryCircular, e: e), CGSize(width: 76, height: 76))
          lock(NextPrayerView(family: .accessoryRectangular, e: e), CGSize(width: 172, height: 76))
        }
        lock(NextPrayerView(family: .accessoryInline, e: e), CGSize(width: 260, height: 26))
      }
      .padding(16)
      .frame(width: 364, alignment: .leading)
      .background(RoundedRectangle(cornerRadius: 22).fill(LinearGradient(colors: [Color(red: 0.10, green: 0.16, blue: 0.32), Color(red: 0.03, green: 0.05, blue: 0.12)], startPoint: .top, endPoint: .bottom)))
    }
    .padding(18)
    .frame(width: 400, alignment: .leading)
    .background(Color(red: 0.02, green: 0.03, blue: 0.07))
  }

  private func label(_ s: String) -> some View {
    Text(s.uppercased()).font(.system(size: 11, weight: .bold)).tracking(1).foregroundStyle(Color.white.opacity(0.55)).padding(.top, 6)
  }

  private func cell<V: View>(_ v: V, _ size: CGSize, _ title: String) -> some View {
    VStack(alignment: .leading, spacing: 6) {
      v.frame(width: size.width, height: size.height)
        .clipShape(RoundedRectangle(cornerRadius: 22, style: .continuous))
        .shadow(color: Color.black.opacity(0.5), radius: 8, y: 4)
      Text(title).font(.system(size: 11, weight: .medium)).foregroundStyle(Color.white.opacity(0.75))
    }
  }

  private func lock<V: View>(_ v: V, _ size: CGSize) -> some View {
    v.frame(width: size.width, height: size.height).foregroundStyle(.white)
  }
}
