import SwiftUI

// MARK: - Günlük ilerleme kartı (Ramazan ana ekranı ve Ramazan Rehberi)

/// Bugünün ibadet ilerlemesi: namaz (PrayerLog), Kur'an sayfası ve zikir (DailyLog), imsak/iftar saatleri.
/// Bütün sayılar gerçek kayıtlardan gelir; her satır ilgili ekrana gider.
struct DailyProgressCard: View {
  @Environment(\.palette) var p
  @EnvironmentObject var store: AppData
  let times: PrayerTimes
  let now: Date
  var ramadanDay: Int?

  @AppStorage(DailyLog.quranGoalKey) private var pageGoal = 10
  @AppStorage(DailyLog.zikirGoalKey) private var zikirGoal = 99
  @State private var showMark = false
  @State private var showGoals = false
  @State private var showTodayGoals = false

  var body: some View {
    let _ = store.prayerLogVersion
    let _ = store.dailyLogVersion
    let key = DateUtil.dateKey(now)
    let namaz = PrayerLog.count(on: key)
    let pages = DailyLog.pages(on: key)
    let zikir = DailyLog.zikir(on: key)
    let goals = SpiritualGoals.completed(on: key)
    let done = [namaz >= 5, pages >= pageGoal, zikir >= zikirGoal, goals.total > 0 && goals.done >= goals.total].filter { $0 }.count

    VStack(alignment: .leading, spacing: 14) {
      HStack(alignment: .firstTextBaseline) {
        VStack(alignment: .leading, spacing: 2) {
          Text(L10n.isEnglish ? "Today's Goals" : "Bugünün Hedefleri").font(.system(size: 18, weight: .bold))
          Text(subtitle(done: done)).font(.system(size: 12, weight: .semibold)).foregroundStyle(p.onSurfaceVariant)
        }
        Spacer()
        Button { showGoals = true } label: {
          Image(systemName: "slider.horizontal.3").font(.system(size: 16, weight: .semibold))
            .foregroundStyle(Midnight.light).frame(width: 40, height: 40)
            .background(Circle().fill(Midnight.well))
        }
        .accessibilityLabel(Text(L10n.isEnglish ? "Edit goals" : "Hedefleri düzenle"))
      }

      Button { showMark = true } label: {
        row(icon: "checkmark.circle.fill", title: L10n.isEnglish ? "Prayers" : "Namaz", value: namaz, goal: 5, unit: "")
      }.buttonStyle(.plain)
      NavigationLink(value: Route.quranReader(page: max(1, store.lastPage))) {
        row(icon: "book.fill", title: L10n.isEnglish ? "Qur'an" : "Kur'an", value: pages, goal: pageGoal, unit: L10n.isEnglish ? "pages" : "sayfa")
      }.buttonStyle(.plain)
      NavigationLink(value: Route.zikirmatik) {
        row(icon: "circle.dotted", title: L10n.isEnglish ? "Dhikr" : "Zikir", value: zikir, goal: zikirGoal, unit: "")
      }.buttonStyle(.plain)
      Button { showTodayGoals = true } label: {
        row(icon: "star.fill", title: L10n.isEnglish ? "Spiritual goals" : "Manevi hedefler", value: goals.done, goal: max(goals.total, 1), unit: "")
      }.buttonStyle(.plain)

      HStack(spacing: 10) {
        timeChip(icon: "moon.haze", label: L10n.isEnglish ? "Imsak" : "İmsak", value: times.imsak)
        timeChip(icon: "sunset", label: L10n.isEnglish ? "Iftar" : "İftar", value: times.aksam)
      }
    }
    .padding(16)
    .card(radius: 26)
    .sheet(isPresented: $showMark) { DayMarkSheet(dateKey: key).presentationDetents([.medium, .large]) }
    .sheet(isPresented: $showGoals) { GoalSettingsSheet().presentationDetents([.medium]) }
    .sheet(isPresented: $showTodayGoals) { TodayGoalsSheet(dateKey: key).presentationDetents([.medium, .large]) }
  }

  private func subtitle(done: Int) -> String {
    let base = L10n.isEnglish ? "\(done)/4 completed" : "\(done)/4 tamamlandı"
    guard let d = ramadanDay else { return base }
    return (L10n.isEnglish ? "Ramadan day \(d) • " : "Ramazan'ın \(d). günü • ") + base
  }

  private func row(icon: String, title: String, value: Int, goal: Int, unit: String) -> some View {
    let frac = min(1, Double(value) / Double(max(1, goal)))
    let complete = value >= goal
    return HStack(spacing: 12) {
      Image(systemName: complete ? "checkmark.seal.fill" : icon)
        .font(.system(size: 17, weight: .semibold))
        .foregroundStyle(complete ? Color.white : Midnight.light)
        .frame(width: 38, height: 38)
        .background(Circle().fill(complete ? AnyShapeStyle(Midnight.selectedFill) : AnyShapeStyle(Midnight.well)))
      VStack(alignment: .leading, spacing: 6) {
        HStack {
          Text(title).font(.system(size: 15, weight: .bold)).foregroundStyle(p.onBackground)
          Spacer()
          Text("\(value)/\(goal)" + (unit.isEmpty ? "" : " \(unit)"))
            .font(.system(size: 14, weight: .bold).monospacedDigit())
            .foregroundStyle(complete ? Midnight.light : p.onSurfaceVariant)
        }
        GeometryReader { g in
          ZStack(alignment: .leading) {
            Capsule().fill(Midnight.well)
            Capsule().fill(Midnight.selectedFill).frame(width: max(6, g.size.width * frac))
          }
        }
        .frame(height: 6)
      }
      Image(systemName: "chevron.right").font(.system(size: 11, weight: .bold)).foregroundStyle(p.onSurfaceVariant)
    }
    .contentShape(Rectangle())
    .accessibilityElement(children: .combine)
    .accessibilityLabel(Text("\(title) \(value) / \(goal) \(unit)"))
  }

  private func timeChip(icon: String, label: String, value: String) -> some View {
    HStack(spacing: 8) {
      Image(systemName: icon).foregroundStyle(Midnight.light)
      Text(label).font(.system(size: 13, weight: .semibold)).foregroundStyle(p.onSurfaceVariant)
      Spacer(minLength: 2)
      Text(value).font(.system(size: 16, weight: .bold).monospacedDigit()).foregroundStyle(p.onBackground)
    }
    .padding(.horizontal, 12).padding(.vertical, 10)
    .frame(maxWidth: .infinity)
    .background(RoundedRectangle(cornerRadius: 14).fill(Midnight.well))
  }
}

// MARK: - Hedef ayarları

struct GoalSettingsSheet: View {
  @Environment(\.dismiss) private var dismiss
  @AppStorage(DailyLog.quranGoalKey) private var quranGoal = 10
  @AppStorage(DailyLog.zikirGoalKey) private var zikirGoal = 99

  var body: some View {
    NavigationStack {
      Form {
        Section {
          Stepper(value: $quranGoal, in: 1...60) {
            HStack { Text(L10n.isEnglish ? "Qur'an" : "Kur'an"); Spacer(); Text(L10n.isEnglish ? "\(quranGoal) pages" : "\(quranGoal) sayfa").bold() }
          }
        } footer: {
          Text(L10n.isEnglish ? "20 pages a day completes the Qur'an in a month. Pages you open in the reader are counted."
                              : "Günde 20 sayfa ile bir ayda hatim olur. Okuyucuda açtığınız sayfalar sayılır.")
        }
        .midnightRows()
        Section {
          Stepper(value: $zikirGoal, in: 33...4950, step: 33) {
            HStack { Text(L10n.isEnglish ? "Dhikr" : "Zikir"); Spacer(); Text("\(zikirGoal)").bold() }
          }
        } footer: {
          Text(L10n.isEnglish ? "Counted from the Dhikr counter." : "Zikirmatik'teki sayımlardan hesaplanır.")
        }
        .midnightRows()
      }
      .scrollContentBackground(.hidden)
      .background(MidnightBackdrop())
      .navigationTitle(L10n.isEnglish ? "Daily Goals" : "Günlük Hedefler")
      .navigationBarTitleDisplayMode(.inline)
      .toolbar { ToolbarItem(placement: .confirmationAction) { Button(L10n.isEnglish ? "Done" : "Tamam") { dismiss() } } }
    }
  }
}

// MARK: - Bugünün manevi hedefleri

struct TodayGoalsSheet: View {
  @Environment(\.palette) var p
  @Environment(\.dismiss) private var dismiss
  @EnvironmentObject var store: AppData
  let dateKey: String
  @State private var edit = false

  var body: some View {
    let _ = store.dailyLogVersion
    NavigationStack {
      List {
        Section {
          ForEach(SpiritualGoals.active()) { g in
            let v = SpiritualGoals.progress(g.id, on: dateKey)
            Button { SpiritualGoals.step(g, on: dateKey); UIImpactFeedbackGenerator(style: .light).impactOccurred() } label: {
              HStack(spacing: 12) {
                Image(systemName: v >= g.target ? "checkmark.circle.fill" : "circle").font(.system(size: 22, weight: .semibold))
                  .foregroundStyle(v >= g.target ? Midnight.accent : p.onSurfaceVariant)
                Text("\(g.emoji) \(g.title)").foregroundStyle(p.onBackground)
                Spacer()
                if g.target > 1 { Text("\(v)/\(g.target)").monospacedDigit().foregroundStyle(p.onSurfaceVariant) }
              }
              .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
          }
        } footer: {
          Text(L10n.isEnglish ? "Tap to mark. Goals with a count go up by one per tap." : "İşaretlemek için dokunun. Adetli hedefler her dokunuşta bir artar.")
        }
        .midnightRows()
      }
      .scrollContentBackground(.hidden)
      .background(MidnightBackdrop())
      .navigationTitle(L10n.isEnglish ? "Spiritual Goals" : "Manevi Hedefler")
      .navigationBarTitleDisplayMode(.inline)
      .toolbar {
        ToolbarItem(placement: .cancellationAction) { Button(L10n.isEnglish ? "Edit" : "Düzenle") { edit = true } }
        ToolbarItem(placement: .confirmationAction) { Button(L10n.isEnglish ? "Done" : "Tamam") { dismiss() } }
      }
      .sheet(isPresented: $edit) { SpiritualGoalsEditor() }
    }
  }
}
