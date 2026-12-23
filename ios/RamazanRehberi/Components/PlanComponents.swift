import SwiftUI
import EventKit
import EventKitUI

private func tr(_ a: String, _ b: String) -> String { L10n.isEnglish ? b : a }

extension SlotState {
  var color: Color {
    switch self {
    case .free: return Midnight.light
    case .tight: return Color.adaptive(dark: 0xFFC857, light: 0x9A6200)
    case .conflict: return Midnight.danger
    case .passed: return Midnight.text2
    }
  }
  var icon: String {
    switch self {
    case .free: return "checkmark.circle"
    case .tight: return "hourglass"
    case .conflict: return "exclamationmark.triangle"
    case .passed: return "clock.badge.xmark"
    }
  }
}

// MARK: - Ekran modeli

/// Ana sayfadaki plan. Saniyede bir değil, dakikada bir ve veri değişince hesaplanır.
final class PlanModel: ObservableObject {
  @Published private(set) var day = AppClock.now()
  @Published private(set) var plan = DayPlan(slots: [], busy: [])
  @Published private(set) var next: PlanSlot?
  @Published private(set) var nextDay = AppClock.now()
  @Published private(set) var prayed: Set<FarzVakit> = []
  @Published private(set) var minute = 0

  func refresh(_ now: Date = AppClock.now()) {
    day = PlanStore.planDay(now: now)
    minute = DayPlanner.minute(now, on: day)
    plan = PlanStore.plan(for: day, now: now)
    prayed = PrayerLog.prayed(on: DateUtil.dateKey(day))
    if let n = PlanStore.next(now: now) { next = n.slot; nextDay = n.day }
  }
}

// MARK: - Durum etiketi

struct SlotChip: View {
  let slot: PlanSlot
  var done = false
  var body: some View {
    let c = done ? Midnight.light : slot.state.color
    HStack(spacing: 4) {
      Image(systemName: done ? "checkmark" : slot.state.icon).font(.system(size: 10, weight: .bold))
      Text(done ? t("Kılındı") : PlanText.state(slot)).font(.system(size: 11, weight: .bold))
    }
    .foregroundStyle(c)
    .padding(.horizontal, 8).padding(.vertical, 4)
    .background(Capsule().fill(c.opacity(0.14)))
    .overlay(Capsule().stroke(c.opacity(0.45), lineWidth: 1))
    .fixedSize()
  }
}

// MARK: - Vakit çubuğu

/// Bir vaktin başından sonuna: boş zaman açık, dolu zaman çizgili, önerilen saat parlak.
struct WindowBar: View {
  let slot: PlanSlot
  var now: Int?
  var done = false

  var body: some View {
    let w = slot.window
    // Yatsı imsaka kadar sürer; çubukta gece yarısına kadarı gösterilir, öneri okunabilsin
    let end = w.vakit == .yatsi ? max(min(w.end, 1440), slot.end + 10) : w.end
    let len = CGFloat(max(1, end - w.start))
    VStack(spacing: 4) {
      GeometryReader { g in
        let x: (Int) -> CGFloat = { CGFloat(min(max($0, w.start), end) - w.start) / len * g.size.width }
        ZStack(alignment: .leading) {
          Capsule().fill(Midnight.light.opacity(0.22))
          ForEach(slot.busy) { b in
            HatchedBlock().frame(width: max(0, x(b.end) - x(b.start))).offset(x: x(b.start))
          }
          RoundedRectangle(cornerRadius: 4)
            .fill(done ? Midnight.light : slot.state.color)
            .frame(width: max(6, x(slot.end) - x(slot.start)), height: 14)
            .offset(x: min(x(slot.start), g.size.width - 6))
          if let now, now > w.start, now < end {
            Rectangle().fill(Midnight.text).frame(width: 2, height: 18).offset(x: x(now))
          }
        }
        .clipShape(Capsule())
      }
      .frame(height: 14)
      HStack {
        Text(DayPlanner.clock(w.start))
        Spacer()
        Text(DayPlanner.clock(end))
      }
      .font(.system(size: 10, weight: .semibold).monospacedDigit()).foregroundStyle(Midnight.text2)
    }
    .accessibilityHidden(true)
  }
}

/// Dolu zaman: koyu zemin üstünde eğik çizgiler (yalnız renge güvenilmez).
struct HatchedBlock: View {
  var body: some View {
    Canvas { ctx, size in
      ctx.fill(Path(CGRect(origin: .zero, size: size)), with: .color(Midnight.well))
      var x: CGFloat = -size.height
      while x < size.width {
        var line = Path()
        line.move(to: CGPoint(x: x, y: size.height))
        line.addLine(to: CGPoint(x: x + size.height, y: 0))
        ctx.stroke(line, with: .color(Midnight.text2.opacity(0.55)), lineWidth: 1.2)
        x += 6
      }
    }
  }
}

// MARK: - Gün şeridi

/// Bütün gün tek çubukta: dolu saatler ve beş namazın yeri.
struct DayStrip: View {
  let plan: DayPlan
  let prayed: Set<FarzVakit>
  var now: Int?

  var body: some View {
    let from = max(0, ((plan.slots.first?.window.start ?? 300) / 60) * 60)
    let to = max(1440, plan.slots.last?.end ?? 1440)
    let len = CGFloat(to - from)
    VStack(spacing: 6) {
      GeometryReader { g in
        let x: (Int) -> CGFloat = { CGFloat(min(max($0, from), to) - from) / len * g.size.width }
        ZStack(alignment: .leading) {
          RoundedRectangle(cornerRadius: 10).fill(Midnight.light.opacity(0.14))
          ForEach(plan.busy) { b in
            HatchedBlock().frame(width: max(0, x(b.end) - x(b.start))).offset(x: x(b.start))
          }
          ForEach(plan.slots) { s in
            let done = prayed.contains(s.vakit)
            RoundedRectangle(cornerRadius: 3)
              .fill(done ? Midnight.light.opacity(0.55) : s.state.color)
              .frame(width: max(7, x(s.end) - x(s.start)), height: 34)
              .offset(x: min(x(s.start), g.size.width - 7))
          }
          if let now, now > from, now < to {
            Rectangle().fill(Midnight.text).frame(width: 2, height: 34).offset(x: x(now))
          }
        }
        .clipShape(RoundedRectangle(cornerRadius: 10))
      }
      .frame(height: 34)
      HStack {
        ForEach(0..<5, id: \.self) { i in
          Text(DayPlanner.clock(from + (to - from) * i / 4 / 30 * 30))
          if i < 4 { Spacer() }
        }
      }
      .font(.system(size: 10, weight: .semibold).monospacedDigit()).foregroundStyle(Midnight.text2)
    }
    .accessibilityElement(children: .ignore)
    .accessibilityLabel(Text(PlanText.summary(plan)))
  }
}

// MARK: - Ana kart: sıradaki namazın yeri

struct PlanNowCard: View {
  @Environment(\.palette) var p
  @ObservedObject var model: PlanModel
  @State private var adding: PlanSlot?

  var body: some View {
    VStack(alignment: .leading, spacing: 14) {
      if let s = model.next {
        let tomorrow = DateUtil.dateKey(model.nextDay) != DateUtil.dateKey(model.day)
        HStack(alignment: .firstTextBaseline) {
          Text(tomorrow ? tr("Yarın ilk namaz", "First prayer tomorrow") : tr("Sıradaki namazın yeri", "Your next prayer slot"))
            .font(.system(size: 13, weight: .semibold)).foregroundStyle(p.onSurfaceVariant)
          Spacer()
          SlotChip(slot: s)
        }
        VStack(alignment: .leading, spacing: 4) {
          Text(PlanText.name(s)).font(.system(size: 22, weight: .bold)).foregroundStyle(p.onBackground)
          HStack(alignment: .firstTextBaseline, spacing: 8) {
            Text(PlanText.time(s)).font(.system(size: 38, weight: .heavy).monospacedDigit()).foregroundStyle(s.state.color)
              .lineLimit(1).minimumScaleFactor(0.6)
            if let q = PlanText.qada(s) { Text(q).font(.system(size: 14, weight: .bold)).foregroundStyle(p.onSurfaceVariant) }
          }
          Text(PlanText.reason(s)).font(.system(size: 14)).foregroundStyle(p.onBackground)
            .fixedSize(horizontal: false, vertical: true)
        }
        .accessibilityElement(children: .combine)
        DayStrip(plan: model.plan, prayed: model.prayed, now: model.minute)
        HStack(spacing: 10) {
          let entered = !tomorrow && model.minute >= s.window.start
          Button {
            PrayerLog.set(s.vakit, on: DateUtil.dateKey(model.nextDay), prayed: true)
            UINotificationFeedbackGenerator().notificationOccurred(.success)
          } label: {
            Label(t("Kıldım"), systemImage: "checkmark").font(.system(size: 15, weight: .bold))
              .foregroundStyle(entered ? Color.white : p.onSurfaceVariant)
              .frame(maxWidth: .infinity, minHeight: 46)
              .background(Capsule().fill(entered ? AnyShapeStyle(Midnight.selectedFill) : AnyShapeStyle(Midnight.well)))
          }
          .buttonStyle(.plain).disabled(!entered)
          .accessibilityIdentifier("plan_mark_prayed")
          Button { adding = s } label: {
            Label(s.state == .conflict ? tr("Ara ekle", "Add break") : tr("Takvime ekle", "Add to calendar"), systemImage: "calendar.badge.plus")
              .font(.system(size: 15, weight: .bold)).foregroundStyle(Midnight.light)
              .lineLimit(1).minimumScaleFactor(0.7)
              .frame(maxWidth: .infinity, minHeight: 46)
              .background(Capsule().fill(Midnight.well)).overlay(Capsule().stroke(Midnight.border, lineWidth: 1))
          }
          .buttonStyle(.plain)
          .accessibilityIdentifier("plan_add_calendar")
        }
      }
    }
    .padding(18).frame(maxWidth: .infinity, alignment: .leading).card(radius: 28, glow: true)
    .accessibilityIdentifier("plan_now_card")
    .addToCalendar($adding, day: model.nextDay)
  }
}

// MARK: - Günün planı

/// Dolu saatler ve namazlar, zaman sırasıyla.
struct PlanTimelineCard: View {
  @Environment(\.palette) var p
  let plan: DayPlan
  let day: Date
  let prayed: Set<FarzVakit>
  /// Bugünse şu anki dakika
  var now: Int?
  var title: String
  @State private var adding: PlanSlot?

  private enum Row: Identifiable {
    case slot(PlanSlot), busy(BusyBlock)
    var id: String { switch self { case .slot(let s): return "s\(s.id)"; case .busy(let b): return "b\(b.id)" } }
    var start: Int { switch self { case .slot(let s): return s.start; case .busy(let b): return b.start } }
  }

  private var rows: [Row] {
    let busy = plan.busy.filter { $0.end > (plan.slots.first?.window.start ?? 0) && $0.start < 1440 }
    return (plan.slots.map(Row.slot) + busy.map(Row.busy)).sorted { $0.start < $1.start }
  }

  var body: some View {
    VStack(alignment: .leading, spacing: 0) {
      Text(title).font(.system(size: 18, weight: .bold)).foregroundStyle(p.onBackground).padding(.bottom, 12)
      ForEach(rows) { r in
        switch r {
        case .slot(let s): slotRow(s)
        case .busy(let b): busyRow(b)
        }
      }
    }
    .padding(16).frame(maxWidth: .infinity, alignment: .leading).card()
    .addToCalendar($adding, day: day)
  }

  private func rail(_ node: some View) -> some View {
    ZStack(alignment: .top) {
      Rectangle().fill(Midnight.border.opacity(0.6)).frame(width: 2)
      node
    }
    .frame(width: 26)
  }

  private func timeColumn(_ m: Int, strong: Bool) -> some View {
    Text(DayPlanner.clock(m)).font(.system(size: strong ? 15 : 13, weight: strong ? .heavy : .medium).monospacedDigit())
      .foregroundStyle(strong ? p.onBackground : p.onSurfaceVariant)
      .lineLimit(1).minimumScaleFactor(0.8).frame(width: 52, alignment: .leading)
  }

  private func slotRow(_ s: PlanSlot) -> some View {
    let done = prayed.contains(s.vakit)
    let canMark = now == nil ? DateUtil.dateKey(day) < DateUtil.dateKey(AppClock.now()) : (now ?? 0) >= s.window.start
    return HStack(alignment: .top, spacing: 8) {
      timeColumn(s.start, strong: true).padding(.top, 5)
      rail(
        Button {
          PrayerLog.toggle(s.vakit, on: DateUtil.dateKey(day))
          UIImpactFeedbackGenerator(style: .light).impactOccurred()
        } label: {
          Image(systemName: done ? "checkmark.circle.fill" : "circle").font(.system(size: 24, weight: .semibold))
            .foregroundStyle(done ? Midnight.accent : (canMark ? s.state.color : p.onSurfaceVariant.opacity(0.6)))
            .background(Circle().fill(Midnight.card))
        }
        .buttonStyle(.plain).disabled(!canMark)
        .accessibilityLabel(Text("\(PlanText.name(s)), " + (done ? t("Kılındı") : t("Kıldım"))))
        .accessibilityIdentifier("plan_mark_\(s.vakit.rawValue)")
      )
      VStack(alignment: .leading, spacing: 7) {
        HStack(spacing: 6) {
          Text(PlanText.name(s)).font(.system(size: 17, weight: .bold)).foregroundStyle(p.onBackground)
          if let q = PlanText.qada(s) { Text(q).font(.system(size: 12, weight: .bold)).foregroundStyle(p.onSurfaceVariant) }
          Spacer(minLength: 4)
          SlotChip(slot: s, done: done)
        }
        if !done {
          Text(PlanText.reason(s)).font(.system(size: 13)).foregroundStyle(p.onSurfaceVariant)
            .fixedSize(horizontal: false, vertical: true)
        }
        WindowBar(slot: s, now: now, done: done)
        if s.state == .conflict && !done {
          Button { adding = s } label: {
            Label(tr("Takvime \(s.end - s.start) dk ara ekle", "Add a \(s.end - s.start)-min break to calendar"), systemImage: "calendar.badge.plus")
              .font(.system(size: 13, weight: .semibold)).foregroundStyle(Midnight.light)
              .frame(minHeight: 32)
          }.buttonStyle(.plain)
        }
      }
      .padding(.top, 2).padding(.bottom, 18)
    }
    .fixedSize(horizontal: false, vertical: true)
  }

  private func busyRow(_ b: BusyBlock) -> some View {
    HStack(alignment: .top, spacing: 8) {
      timeColumn(b.start, strong: false)
      rail(Circle().fill(Midnight.border).frame(width: 10, height: 10).padding(.top, 4))
      HStack(spacing: 6) {
        Image(systemName: b.source == .calendar ? "calendar" : "briefcase").font(.system(size: 11, weight: .semibold))
        Text(b.title).font(.system(size: 14, weight: .medium)).lineLimit(1)
        Spacer(minLength: 4)
        Text(tr("bitiş \(DayPlanner.clock(b.end))", "until \(DayPlanner.clock(b.end))")).font(.system(size: 12).monospacedDigit())
      }
      .foregroundStyle(p.onSurfaceVariant)
      .padding(.bottom, 16)
    }
    .fixedSize(horizontal: false, vertical: true)
    .accessibilityElement(children: .combine)
  }
}

// MARK: - Kurulum kartı

/// Henüz dolu saat yoksa: planın çalışması için iki kısa yol.
struct PlanSetupCard: View {
  @Environment(\.palette) var p
  @ObservedObject private var calendar = CalendarSource.shared
  @State private var editing: PlanBlock?

  var body: some View {
    VStack(alignment: .leading, spacing: 12) {
      Text(tr("Günün ne zaman dolu?", "When are you busy?")).font(.system(size: 18, weight: .bold)).foregroundStyle(p.onBackground)
      Text(tr("Saatlerini söyle, beş vakte aradaki boşluklardan yer bulalım.", "Tell us your hours and we'll find room for all five prayers in between."))
        .font(.system(size: 14)).foregroundStyle(p.onSurfaceVariant).fixedSize(horizontal: false, vertical: true)
      button(tr("İş veya okul saatimi gir", "Enter work or school hours"), icon: "briefcase", filled: true) { editing = .work }
        .accessibilityIdentifier("plan_setup_hours")
      button(tr("Telefon takvimimi bağla", "Connect my iPhone calendar"), icon: "calendar", filled: false) { calendar.connect() }
        .accessibilityIdentifier("plan_setup_calendar")
      if calendar.denied { CalendarDeniedNote() }
    }
    .padding(18).frame(maxWidth: .infinity, alignment: .leading).card()
    .sheet(item: $editing) { BlockEditor(block: $0, isNew: true) }
  }

  private func button(_ s: String, icon: String, filled: Bool, action: @escaping () -> Void) -> some View {
    Button(action: action) {
      Label(s, systemImage: icon).font(.system(size: 15, weight: .bold))
        .foregroundStyle(filled ? Color.white : Midnight.light)
        .frame(maxWidth: .infinity, minHeight: 48)
        .background(Capsule().fill(filled ? AnyShapeStyle(Midnight.selectedFill) : AnyShapeStyle(Midnight.well)))
        .overlay(Capsule().stroke(Midnight.border.opacity(filled ? 0 : 1), lineWidth: 1))
    }.buttonStyle(.plain)
  }
}

struct CalendarDeniedNote: View {
  @Environment(\.palette) var p
  var body: some View {
    VStack(alignment: .leading, spacing: 6) {
      Text(tr("Takvim izni kapalı. Plan, elle girdiğin saatlerle çalışır; istersen izni Ayarlar'dan açabilirsin.",
              "Calendar access is off. The plan still works with the hours you enter; you can allow access in Settings."))
        .font(.system(size: 12)).foregroundStyle(p.onSurfaceVariant).fixedSize(horizontal: false, vertical: true)
      Button(tr("Ayarları aç", "Open Settings")) {
        if let u = URL(string: UIApplication.openSettingsURLString) { UIApplication.shared.open(u) }
      }.font(.system(size: 13, weight: .semibold)).foregroundStyle(Midnight.light)
    }
  }
}

// MARK: - Kaza planı

struct QadaPlanCard: View {
  @Environment(\.palette) var p
  @EnvironmentObject var store: AppData
  var openKaza = false

  var body: some View {
    let left = store.kazaTotalRemaining
    let days = DayPlanner.qadaDays(remaining: left, perDay: store.planQadaPace)
    VStack(alignment: .leading, spacing: 10) {
      HStack {
        Text(tr("Kaza planı", "Qada plan")).font(.system(size: 17, weight: .bold)).foregroundStyle(p.onBackground)
        Spacer()
        Text(tr("\(left) kaldı", "\(left) left")).font(.system(size: 14, weight: .bold)).foregroundStyle(Midnight.light)
      }
      Text(text(days)).font(.system(size: 13)).foregroundStyle(p.onSurfaceVariant).fixedSize(horizontal: false, vertical: true)
      Stepper(value: $store.planQadaPace, in: 0...5) {
        Text(store.planQadaPace == 0 ? tr("Plana ekleme", "Not in plan") : tr("Günde \(store.planQadaPace) kaza", "\(store.planQadaPace) qada a day"))
          .font(.system(size: 15, weight: .semibold)).foregroundStyle(p.onBackground)
      }
      .accessibilityIdentifier("plan_qada_pace")
      if openKaza {
        NavigationLink(value: Route.kaza) {
          Text(tr("Kaza listesini aç", "Open qada list") + " ›").font(.system(size: 14, weight: .semibold)).foregroundStyle(Midnight.light).frame(minHeight: 32)
        }.buttonStyle(.plain)
      }
    }
    .padding(16).card()
  }

  private func text(_ days: Int?) -> String {
    guard let days else {
      return tr("Günde kaç kaza kılmak istediğini seç; günün geniş boşluklarına yerleştirelim.",
                "Choose how many to pray a day and we'll place them in the wide gaps of your day.")
    }
    let end = DateUtil.trDate(DateUtil.addDays(days, to: AppClock.now()))
    return tr("Bu tempoyla \(days) günde, \(end) tarihinde biter.", "At this pace you finish in \(days) \(days == 1 ? "day" : "days"), on \(end).")
  }
}

// MARK: - Dolu saat düzenleme

extension PlanBlock {
  /// Yeni haftalık iş kaydı için hazır değerler
  static var work: PlanBlock {
    PlanBlock(title: tr("İş", "Work"), start: 9 * 60, end: 18 * 60, breakStart: 12 * 60 + 30, breakEnd: 13 * 60 + 30, weekdays: [2, 3, 4, 5, 6])
  }

  var timeText: String {
    var s = "\(DayPlanner.clock(start))–\(DayPlanner.clock(end))"
    if let a = breakStart, let b = breakEnd { s += tr(" · mola \(DayPlanner.clock(a))–\(DayPlanner.clock(b))", " · break \(DayPlanner.clock(a))–\(DayPlanner.clock(b))") }
    return s
  }

  var dayText: String {
    if let date { return DateUtil.date(fromKey: date).map(DateUtil.trDate) ?? date }
    let order = [2, 3, 4, 5, 6, 7, 1], names = DateUtil.weekdaysShort
    if Set(weekdays) == Set(order) { return tr("Her gün", "Every day") }
    return order.enumerated().filter { weekdays.contains($0.element) }.map { names[$0.offset] }.joined(separator: " ")
  }
}

struct BlockEditor: View {
  @Environment(\.palette) var p
  @Environment(\.dismiss) private var dismiss
  @EnvironmentObject var store: AppData
  @State var block: PlanBlock
  let isNew: Bool

  private var valid: Bool {
    !block.title.trimmingCharacters(in: .whitespaces).isEmpty && block.start != block.end && (block.date != nil || !block.weekdays.isEmpty)
  }

  var body: some View {
    NavigationStack {
      Form {
        Group {
          Section(tr("Ne var?", "What is it?")) {
            TextField(tr("Başlık", "Title"), text: $block.title).accessibilityIdentifier("block_title")
            HStack(spacing: 8) {
              ForEach([tr("İş", "Work"), tr("Okul", "School"), tr("Kurs", "Course"), tr("Toplantı", "Meeting")], id: \.self) { s in
                Button { block.title = s } label: {
                  Text(s).font(.system(size: 13, weight: .semibold)).lineLimit(1).minimumScaleFactor(0.7)
                    .foregroundStyle(block.title == s ? Color.white : p.onBackground)
                    .frame(maxWidth: .infinity, minHeight: 34)
                    .background(Capsule().fill(block.title == s ? Midnight.accent : Midnight.well))
                }.buttonStyle(.plain)
              }
            }
          }
          Section(tr("Ne zaman?", "When?")) {
            Picker("", selection: Binding(get: { block.date == nil }, set: { weekly in
              block.date = weekly ? nil : DateUtil.dateKey(AppClock.now())
            })) {
              Text(tr("Her hafta", "Every week")).tag(true)
              Text(tr("Tek gün", "One day")).tag(false)
            }.pickerStyle(.segmented)
            if block.date == nil { weekdayRow } else {
              DatePicker(tr("Gün", "Day"), selection: Binding(
                get: { block.date.flatMap(DateUtil.date(fromKey:)) ?? AppClock.now() }, set: { block.date = DateUtil.dateKey($0) }), displayedComponents: .date)
            }
            timePicker(tr("Başlangıç", "Starts"), $block.start)
            timePicker(tr("Bitiş", "Ends"), $block.end)
          }
          Section {
            Toggle(tr("Arada mola var", "There is a break"), isOn: Binding(get: { block.breakStart != nil }, set: { on in
              block.breakStart = on ? 12 * 60 + 30 : nil
              block.breakEnd = on ? 13 * 60 + 30 : nil
            }))
            if block.breakStart != nil {
              timePicker(tr("Mola başlangıcı", "Break starts"), Binding(get: { block.breakStart ?? 750 }, set: { block.breakStart = $0 }))
              timePicker(tr("Mola bitişi", "Break ends"), Binding(get: { block.breakEnd ?? 810 }, set: { block.breakEnd = $0 }))
            }
          }
          if !isNew {
            Section {
              Button(role: .destructive) { store.planBlocks.removeAll { $0.id == block.id }; dismiss() } label: { Text(tr("Bu saati sil", "Delete these hours")) }
            }
          }
        }
        .midnightRows()
      }
      .scrollContentBackground(.hidden)
      .background(MidnightBackdrop())
      .navigationTitle(isNew ? tr("Dolu saat ekle", "Add busy hours") : tr("Dolu saati düzenle", "Edit busy hours"))
      .navigationBarTitleDisplayMode(.inline)
      .toolbar {
        ToolbarItem(placement: .cancellationAction) { Button(tr("Vazgeç", "Cancel")) { dismiss() } }
        ToolbarItem(placement: .confirmationAction) { Button(t("Kaydet")) { save() }.disabled(!valid).accessibilityIdentifier("block_save") }
      }
    }
    .tint(Midnight.accent)
  }

  private func save() {
    block.title = block.title.trimmingCharacters(in: .whitespaces)
    if let i = store.planBlocks.firstIndex(where: { $0.id == block.id }) { store.planBlocks[i] = block } else { store.planBlocks.append(block) }
    dismiss()
  }

  private var weekdayRow: some View {
    let order = [2, 3, 4, 5, 6, 7, 1]
    return HStack(spacing: 6) {
      ForEach(order.indices, id: \.self) { i in
        let on = block.weekdays.contains(order[i])
        Button {
          if on { block.weekdays.removeAll { $0 == order[i] } } else { block.weekdays.append(order[i]) }
        } label: {
          Text(DateUtil.weekdaysShort[i]).font(.system(size: 12, weight: .bold)).lineLimit(1).minimumScaleFactor(0.6)
            .foregroundStyle(on ? Color.white : p.onSurfaceVariant)
            .frame(maxWidth: .infinity, minHeight: 38)
            .background(RoundedRectangle(cornerRadius: 10).fill(on ? Midnight.accent : Midnight.well))
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(on ? .isSelected : [])
      }
    }
  }

  private func timePicker(_ title: String, _ minute: Binding<Int>) -> some View {
    DatePicker(title, selection: Binding(
      get: { DayPlanner.date(minute.wrappedValue % 1440, on: Date()) },
      set: { minute.wrappedValue = DayPlanner.minute($0, on: $0) }), displayedComponents: .hourAndMinute)
  }
}

// MARK: - Takvime ekleme (sistem ekranı)

private struct EventEditor: UIViewControllerRepresentable {
  let event: EKEvent
  let done: () -> Void

  func makeCoordinator() -> Coordinator { Coordinator(done: done) }

  func makeUIViewController(context: Context) -> EKEventEditViewController {
    let vc = EKEventEditViewController()
    vc.eventStore = CalendarSource.shared.store
    vc.event = event
    vc.editViewDelegate = context.coordinator
    return vc
  }

  func updateUIViewController(_ vc: EKEventEditViewController, context: Context) {}

  final class Coordinator: NSObject, EKEventEditViewDelegate {
    let done: () -> Void
    init(done: @escaping () -> Void) { self.done = done }
    func eventEditViewController(_ controller: EKEventEditViewController, didCompleteWith action: EKEventEditViewAction) { done() }
  }
}

private struct AddToCalendar: ViewModifier {
  @Binding var slot: PlanSlot?
  let day: Date
  @State private var shown: PlanSlot?
  @State private var refused = false

  func body(content: Content) -> some View {
    content
      .onChange(of: slot) { s in
        guard let s else { return }
        slot = nil
        // iOS 17+: sistem ekranı izin istemeden açılır. iOS 16: önce takvim izni gerekir.
        if #available(iOS 17.0, *) { shown = s; return }
        CalendarSource.shared.store.requestAccess(to: .event) { ok, _ in
          DispatchQueue.main.async { if ok { shown = s } else { refused = true } }
        }
      }
      .sheet(item: $shown) { s in
        EventEditor(event: CalendarSource.shared.event(for: s, day: day)) { shown = nil }.ignoresSafeArea()
      }
      .alert(tr("Takvim izni kapalı", "Calendar access is off"), isPresented: $refused) {
        Button("OK", role: .cancel) {}
      } message: { Text(tr("Etkinlik eklemek için Ayarlar'dan takvim iznini açın.", "Allow calendar access in Settings to add events.")) }
  }
}

extension View {
  /// [slot] dolunca önerilen saati takvime ekleme ekranını açar.
  func addToCalendar(_ slot: Binding<PlanSlot?>, day: Date) -> some View { modifier(AddToCalendar(slot: slot, day: day)) }
}
