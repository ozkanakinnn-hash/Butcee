import SwiftUI

private func tr(_ a: String, _ b: String) -> String { L10n.isEnglish ? b : a }

/// Haftam: önümüzdeki 7 günün namaz planı, dolu saatler, takvim bağlantısı ve plan ayarları.
struct WeekPlanView: View {
  @Environment(\.palette) var p
  @EnvironmentObject var store: AppData
  @EnvironmentObject var prayers: PrayerService
  @ObservedObject private var calendar = CalendarSource.shared
  @State private var days: [PlanDay] = []
  @State private var open: PlanDay?
  @State private var editing: EditTarget?

  struct PlanDay: Identifiable { let id: String; let date: Date; let plan: DayPlan }
  struct EditTarget: Identifiable { let block: PlanBlock; let isNew: Bool; var id: String { block.id } }

  var body: some View {
    ScrollViewReader { proxy in
    ScrollView {
      VStack(alignment: .leading, spacing: 14) {
        ScreenHeader(title: tr("Haftam", "My week"), subtitle: summary)
        weekCard
        hoursCard.id("hours")
        settingsCard
        rhythmCard
      }
      .padding(16)
    }
    .debugScroll(proxy)
    }
    .statusBarScrim()
    .screen()
    .toolbar(.hidden, for: .navigationBar)
    .onAppear(perform: rebuild)
    .onChange(of: store.planVersion) { _ in rebuild() }
    .onChange(of: store.prayerLogVersion) { _ in rebuild() }
    .onChange(of: prayers.today) { _ in rebuild() }
    .sheet(item: $open) { d in WeekDayPlanSheet(day: d) }
    .sheet(item: $editing) { BlockEditor(block: $0.block, isNew: $0.isNew) }
  }

  private func rebuild() {
    let now = AppClock.now()
    days = (0..<7).map { i in
      let d = DateUtil.addDays(i, to: now)
      return PlanDay(id: DateUtil.dateKey(d), date: d, plan: PlanStore.plan(for: d, now: i == 0 ? now : nil))
    }
  }

  private var summary: String {
    let n = days.reduce(0) { $0 + $1.plan.conflicts.count }
    if !PlanStore.isSetUp { return tr("Dolu saatlerini ekle, haftanı görelim", "Add your busy hours to see your week") }
    return n == 0 ? tr("Bu hafta her vakte yer var", "There is room for every prayer this week")
                  : tr("Bu hafta \(n) vakit için ara gerekiyor", n == 1 ? "1 prayer needs a break this week" : "\(n) prayers need a break this week")
  }

  // MARK: Hafta tablosu

  private var weekCard: some View {
    VStack(spacing: 0) {
      HStack(spacing: 4) {
        Color.clear.frame(width: 46, height: 1)
        ForEach(FarzVakit.allCases) { v in
          Text(v.name).font(.system(size: 11, weight: .bold)).lineLimit(1).minimumScaleFactor(0.6)
            .foregroundStyle(p.onSurfaceVariant).frame(maxWidth: .infinity)
        }
      }
      .padding(.bottom, 8)
      ForEach(days) { d in
        Button { open = d } label: { dayRow(d) }.buttonStyle(.plain)
          .accessibilityIdentifier("week_day_\(d.id)")
        if d.id != days.last?.id { Rectangle().fill(Midnight.border.opacity(0.35)).frame(height: 1) }
      }
      HStack(spacing: 14) {
        legend(.free, tr("Uygun", "Free")); legend(.tight, tr("Dar", "Tight")); legend(.conflict, tr("Ara gerek", "Break needed"))
        Spacer()
      }
      .padding(.top, 12)
    }
    .padding(14).card()
  }

  private func dayRow(_ d: PlanDay) -> some View {
    let i = (DateUtil.cal.component(.weekday, from: d.date) + 5) % 7
    let today = d.id == days.first?.id
    return HStack(spacing: 4) {
      VStack(alignment: .leading, spacing: 1) {
        Text(today ? t("Bugün") : DateUtil.weekdaysShort[i]).font(.system(size: 13, weight: .heavy)).lineLimit(1).minimumScaleFactor(0.6)
          .foregroundStyle(today ? Midnight.light : p.onBackground)
        Text("\(DateUtil.cal.component(.day, from: d.date))").font(.system(size: 11)).foregroundStyle(p.onSurfaceVariant)
      }
      .frame(width: 46, alignment: .leading)
      ForEach(d.plan.slots) { s in
        VStack(spacing: 3) {
          Text(DayPlanner.clock(s.start)).font(.system(size: 12, weight: .bold).monospacedDigit()).lineLimit(1).minimumScaleFactor(0.7)
          Image(systemName: s.state.icon).font(.system(size: 10, weight: .bold))
        }
        .foregroundStyle(s.state.color)
        .frame(maxWidth: .infinity).padding(.vertical, 7)
        .background(RoundedRectangle(cornerRadius: 9).fill(s.state.color.opacity(s.state == .free ? 0.08 : 0.16)))
        .accessibilityLabel(Text("\(PlanText.name(s)) \(DayPlanner.clock(s.start)), \(PlanText.state(s))"))
      }
    }
    .padding(.vertical, 6)
    .contentShape(Rectangle())
  }

  private func legend(_ s: SlotState, _ text: String) -> some View {
    HStack(spacing: 4) {
      Image(systemName: s.icon).font(.system(size: 10, weight: .bold)).foregroundStyle(s.color)
      Text(text).font(.system(size: 11, weight: .semibold)).foregroundStyle(p.onSurfaceVariant)
    }
  }

  // MARK: Dolu saatler

  private var hoursCard: some View {
    VStack(alignment: .leading, spacing: 12) {
      Text(tr("Dolu saatlerim", "My busy hours")).font(.system(size: 18, weight: .bold)).foregroundStyle(p.onBackground)
      if store.planBlocks.isEmpty {
        Text(tr("İş, okul, kurs veya toplantı saatlerini ekle. Namazlar aradaki boşluklara yerleşir.",
                "Add work, school, course or meeting hours. Prayers are placed in the gaps between them."))
          .font(.system(size: 13)).foregroundStyle(p.onSurfaceVariant).fixedSize(horizontal: false, vertical: true)
      }
      ForEach(store.planBlocks) { b in
        Button { editing = EditTarget(block: b, isNew: false) } label: {
          HStack(spacing: 10) {
            Image(systemName: b.date == nil ? "briefcase" : "calendar.badge.clock").foregroundStyle(Midnight.light).frame(width: 24)
            VStack(alignment: .leading, spacing: 2) {
              Text(b.title).font(.system(size: 15, weight: .bold)).foregroundStyle(p.onBackground)
              Text(b.dayText).font(.system(size: 12)).foregroundStyle(p.onSurfaceVariant)
              Text(b.timeText).font(.system(size: 12).monospacedDigit()).foregroundStyle(p.onSurfaceVariant)
            }
            Spacer()
            Image(systemName: "chevron.right").font(.system(size: 12, weight: .bold)).foregroundStyle(p.onSurfaceVariant)
          }
          .padding(12).background(RoundedRectangle(cornerRadius: 14).fill(Midnight.well))
          .contentShape(Rectangle())
        }.buttonStyle(.plain)
      }
      Button { editing = EditTarget(block: store.planBlocks.isEmpty ? .work : PlanBlock(title: "", start: 14 * 60, end: 15 * 60, date: DateUtil.dateKey(AppClock.now())), isNew: true) } label: {
        Label(tr("Dolu saat ekle", "Add busy hours"), systemImage: "plus").font(.system(size: 15, weight: .bold)).foregroundStyle(.white)
          .frame(maxWidth: .infinity, minHeight: 46).background(Capsule().fill(Midnight.selectedFill))
      }
      .buttonStyle(.plain).accessibilityIdentifier("week_add_block")
      Rectangle().fill(Midnight.border.opacity(0.35)).frame(height: 1)
      Toggle(isOn: Binding(get: { calendar.isOn }, set: { $0 ? calendar.connect() : calendar.disconnect() })) {
        VStack(alignment: .leading, spacing: 2) {
          Text(tr("Telefon takvimi", "iPhone calendar")).font(.system(size: 15, weight: .semibold)).foregroundStyle(p.onBackground)
          Text(tr("Toplantı ve etkinliklerin dolu sayılır. Yalnızca bu telefonda okunur.", "Your events count as busy. Read only on this iPhone."))
            .font(.system(size: 12)).foregroundStyle(p.onSurfaceVariant).fixedSize(horizontal: false, vertical: true)
        }
      }
      .accessibilityIdentifier("week_calendar_toggle")
      if calendar.denied { CalendarDeniedNote() }
    }
    .tint(p.primary)
    .padding(16).card()
  }

  // MARK: Ayarlar

  private var settingsCard: some View {
    VStack(alignment: .leading, spacing: 12) {
      Text(tr("Plan ayarları", "Plan settings")).font(.system(size: 18, weight: .bold)).foregroundStyle(p.onBackground)
      Stepper(value: $store.planDuration, in: 10...45, step: 5) {
        row(tr("Her namaza \(store.planDuration) dakika", "\(store.planDuration) minutes per prayer"), tr("Abdest ve hazırlık dahil", "Including wudu and preparation"))
      }
      Toggle(isOn: $store.planFriday) {
        row(tr("Cumaya camiye giderim", "I go to the mosque for Jumu'ah"), tr("Cuma günü öğle vaktinde 45 dakika ayrılır", "Reserves 45 minutes at Friday noon"))
      }
      Toggle(isOn: $store.planReminders) {
        row(tr("Önerilen saatte hatırlat", "Remind me at the suggested time"), tr("Ezan bildiriminden ayrı, boşluğun başlayınca", "Separate from the adhan, when your gap starts"))
      }
      Toggle(isOn: $store.planMorning) {
        row(tr("Sabah özeti", "Morning summary"), tr("Her gün 08:00'de günün planı", "Today's plan at 08:00 every day"))
      }
      if !store.notificationsEnabled && (store.planReminders || store.planMorning) {
        NavigationLink(value: Route.notificationWizard) {
          Text(tr("Hatırlatmalar için bildirimleri aç", "Turn on notifications for reminders") + " ›")
            .font(.system(size: 13, weight: .semibold)).foregroundStyle(Midnight.light).frame(minHeight: 32)
        }.buttonStyle(.plain)
      }
    }
    .tint(p.primary)
    .padding(16).card()
  }

  private func row(_ a: String, _ b: String) -> some View {
    VStack(alignment: .leading, spacing: 2) {
      Text(a).font(.system(size: 15, weight: .semibold)).foregroundStyle(p.onBackground)
      Text(b).font(.system(size: 12)).foregroundStyle(p.onSurfaceVariant)
    }
    .fixedSize(horizontal: false, vertical: true)
  }

  // MARK: Kişisel ritim

  private var rhythmCard: some View {
    let _ = store.prayerLogVersion
    let known = PlanStore.usualDelays()
    return VStack(alignment: .leading, spacing: 10) {
      Text(tr("Alışkanlığın", "Your rhythm")).font(.system(size: 18, weight: .bold)).foregroundStyle(p.onBackground)
      Text(known.isEmpty
           ? tr("Namazları kıldıkça işaretle. Bir vakti beş kez işaretleyince, öneri senin alıştığın saate göre kurulur.",
                "Mark prayers as you pray. After five marks for a prayer, suggestions follow the time you usually pray.")
           : tr("Öneriler, son işaretlerinden çıkan bu saatlere göre kuruluyor.", "Suggestions follow these times, learned from your recent marks."))
        .font(.system(size: 13)).foregroundStyle(p.onSurfaceVariant).fixedSize(horizontal: false, vertical: true)
      ForEach(FarzVakit.allCases.filter { known[$0] != nil }) { v in
        HStack {
          Text(v.name).font(.system(size: 14, weight: .semibold))
          Spacer()
          Text(tr("vakit girince +\(known[v] ?? 0) dk", "+\(known[v] ?? 0) min after it begins")).font(.system(size: 13).monospacedDigit()).foregroundStyle(p.onSurfaceVariant)
        }
        .foregroundStyle(p.onBackground)
      }
    }
    .frame(maxWidth: .infinity, alignment: .leading)
    .padding(16).card()
  }
}

/// Haftadan seçilen günün planı.
struct WeekDayPlanSheet: View {
  @Environment(\.dismiss) private var dismiss
  @EnvironmentObject var store: AppData
  let day: WeekPlanView.PlanDay

  var body: some View {
    let _ = store.prayerLogVersion
    let now = AppClock.now()
    let today = DateUtil.dateKey(now) == day.id
    NavigationStack {
      ScrollView {
        VStack(spacing: 14) {
          DayStrip(plan: day.plan, prayed: PrayerLog.prayed(on: day.id), now: today ? DayPlanner.minute(now, on: now) : nil)
            .padding(16).card()
          PlanTimelineCard(plan: day.plan, day: day.date, prayed: PrayerLog.prayed(on: day.id),
                           now: today ? DayPlanner.minute(now, on: now) : nil, title: tr("Günün planı", "Plan for the day"))
        }
        .padding(16)
      }
      .screen()
      .navigationTitle(DateUtil.trDate(day.date))
      .navigationBarTitleDisplayMode(.inline)
      .toolbar { ToolbarItem(placement: .cancellationAction) { Button(t("Kapat")) { dismiss() } } }
    }
  }
}
