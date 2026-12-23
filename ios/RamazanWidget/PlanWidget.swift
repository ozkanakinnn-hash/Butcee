import WidgetKit
import SwiftUI

// MARK: - "Günün Planı": namaz için sıradaki boşluk

struct PlanEntry: TimelineEntry {
  let date: Date
  let next: PlanSlot?
  let plan: DayPlan
  let prayed: Set<FarzVakit>
}

struct PlanProvider: TimelineProvider {
  func placeholder(in context: Context) -> PlanEntry { entry(at: Date()) }
  func getSnapshot(in context: Context, completion: @escaping (PlanEntry) -> Void) { completion(entry(at: Date())) }

  func getTimeline(in context: Context, completion: @escaping (Timeline<PlanEntry>) -> Void) {
    // Plan şu ana göre kayar (kılınmayan namaz için sonraki boşluk): 20 dakikada bir giriş
    let now = Date()
    let entries = (0..<24).map { entry(at: now.addingTimeInterval(Double($0) * 20 * 60)) }
    completion(Timeline(entries: entries, policy: .after(now.addingTimeInterval(8 * 3600))))
  }

  private func entry(at d: Date) -> PlanEntry {
    L10n.current = Shared.defaults.string(forKey: "key_language") ?? "tr"
    let day = PlanStore.planDay(now: d)
    return PlanEntry(date: d, next: PlanStore.next(now: d)?.slot, plan: PlanStore.plan(for: day, now: d),
                     prayed: PrayerLog.prayed(on: DateUtil.dateKey(day)))
  }
}

struct PlanWidgetView: View {
  @Environment(\.widgetFamily) var family
  @Environment(\.colorScheme) var scheme
  let e: PlanEntry

  var body: some View {
    let p = WPalette.current(scheme)
    let en = L10n.isEnglish
    switch family {
    case .accessoryRectangular:
      VStack(alignment: .leading, spacing: 1) {
        Text(e.next.map(PlanText.name) ?? "").font(.headline)
        Text(e.next.map(PlanText.time) ?? "").font(.title3.monospacedDigit())
        Text(e.next.map(PlanText.state) ?? "").font(.caption)
      }
      .frame(maxWidth: .infinity, alignment: .leading)
      .widgetBackground(p)
    case .accessoryInline:
      Text(e.next.map { "\(PlanText.name($0)) \(PlanText.time($0))" } ?? "").widgetBackground(p)
    case .systemSmall:
      next(p, en: en).widgetBackground(p)
    default:
      HStack(spacing: 14) {
        next(p, en: en).frame(maxWidth: .infinity)
        VStack(spacing: 5) {
          ForEach(e.plan.slots) { s in
            let done = e.prayed.contains(s.vakit)
            HStack(spacing: 6) {
              Image(systemName: done ? "checkmark.circle.fill" : (s.state == .conflict ? "exclamationmark.triangle" : "circle"))
                .font(.system(size: 11, weight: .bold)).foregroundStyle(color(s, p))
              Text(PlanText.name(s)).font(.system(size: 12, weight: .semibold)).foregroundStyle(p.ink).lineLimit(1).minimumScaleFactor(0.7)
              Spacer(minLength: 2)
              Text(DayPlanner.clock(s.start)).font(.system(size: 12, weight: .bold).monospacedDigit()).foregroundStyle(done ? p.muted : color(s, p))
            }
          }
        }
        .frame(maxWidth: .infinity)
      }
      .widgetBackground(p)
    }
  }

  private func color(_ s: PlanSlot, _ p: WPalette) -> Color {
    switch s.state {
    case .tight: return Color(.sRGB, red: 1, green: 0.784, blue: 0.341, opacity: 1)
    case .conflict: return Color(.sRGB, red: 1, green: 0.541, blue: 0.502, opacity: 1)
    default: return p.accentLight
    }
  }

  private func next(_ p: WPalette, en: Bool) -> some View {
    VStack(alignment: .leading, spacing: 3) {
      Text(en ? "Next slot" : "Sıradaki boşluk").font(.system(size: 11, weight: .semibold)).foregroundStyle(p.muted)
      if let s = e.next {
        Text(PlanText.name(s)).font(.system(size: 17, weight: .bold)).foregroundStyle(p.ink)
        Text(DayPlanner.clock(s.start)).font(.system(size: 30, weight: .heavy).monospacedDigit()).foregroundStyle(color(s, p))
        Spacer(minLength: 0)
        Text(PlanText.reason(s)).font(.system(size: 11)).foregroundStyle(p.ink.opacity(0.9)).lineLimit(3).minimumScaleFactor(0.8)
      }
    }
    .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
  }
}

struct PlanWidget: Widget {
  var body: some WidgetConfiguration {
    StaticConfiguration(kind: "DayPlan", provider: PlanProvider()) { e in PlanWidgetView(e: e) }
      .configurationDisplayName("Günün Planı")
      .description("Dolu saatlerine göre namaz için sıradaki boşluk / Your next free slot for prayer")
      .supportedFamilies([.systemSmall, .systemMedium, .accessoryRectangular, .accessoryInline])
  }
}
