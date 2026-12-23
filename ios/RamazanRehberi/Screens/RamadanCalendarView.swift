import SwiftUI

private func tr(_ a: String, _ b: String) -> String { L10n.isEnglish ? b : a }

// MARK: - 30 günlük Ramazan takvimi

struct RDay: Hashable { let day: Int; let key: String; let date: Date }

/// Ramazan dönemi takvimi: her gün imsak/iftar, ibadet ilerlemesi ve tamamlanan hedefler.
/// Ramazan dışında geçmiş dönemler ve bir sonraki Ramazan görüntülenebilir (kayıtlar yıllara göre ayrı kalır).
struct RamadanCalendarView: View {
  @Environment(\.palette) var p
  @EnvironmentObject var store: AppData
  @State private var index: Int? = nil

  /// Görüntülenebilir dönemler: geçmiş + şu anki + bir sonraki.
  private var periods: [RamadanRange] {
    let today = DateUtil.dateKey(AppClock.now())
    let past = RamadanCalendar.ranges.filter { $0.start <= today }
    let next = RamadanCalendar.ranges.first { $0.start > today }
    return past + (next.map { [$0] } ?? [])
  }

  private var defaultIndex: Int {
    let today = DateUtil.dateKey(AppClock.now())
    if let i = periods.firstIndex(where: { today >= $0.start && today <= $0.end }) { return i }
    return max(0, periods.count - 1)
  }

  var body: some View {
    let _ = store.prayerLogVersion
    let _ = store.dailyLogVersion
    let i = min(index ?? defaultIndex, max(0, periods.count - 1))
    ScrollView {
      VStack(alignment: .leading, spacing: 14) {
        if periods.isEmpty {
          Text(tr("Ramazan tarihleri bulunamadı.", "No Ramadan dates found.")).padding(16).card()
        } else {
          let r = periods[i]
          let days = Self.days(of: r)
          header(r, i: i)
          grid(days)
          legend
          stats(days)
        }
      }
      .padding(16)
    }
    .screen()
    .navigationTitle(tr("Ramazan Takvimi", "Ramadan Calendar"))
    .navigationBarTitleDisplayMode(.inline)
  }

  static func days(of r: RamadanRange) -> [RDay] {
    guard let s = DateUtil.date(fromKey: r.start) else { return [] }
    var out: [RDay] = []
    var d = s, n = 1
    while DateUtil.dateKey(d) <= r.end && n <= 31 {
      out.append(RDay(day: n, key: DateUtil.dateKey(d), date: d))
      d = DateUtil.addDays(1, to: d); n += 1
    }
    return out
  }

  private func header(_ r: RamadanRange, i: Int) -> some View {
    let year = String(r.start.prefix(4))
    return HStack {
      Button { index = i - 1 } label: { Image(systemName: "chevron.left").frame(width: 44, height: 44) }
        .disabled(i == 0)
      Spacer()
      VStack(spacing: 2) {
        Text(tr("Ramazan \(year)", "Ramadan \(year)")).font(.system(size: 18, weight: .bold)).foregroundStyle(p.onBackground)
        Text(rangeText(r)).font(.system(size: 12)).foregroundStyle(p.onSurfaceVariant)
      }
      Spacer()
      Button { index = i + 1 } label: { Image(systemName: "chevron.right").frame(width: 44, height: 44) }
        .disabled(i >= periods.count - 1)
    }
    .foregroundStyle(Midnight.light)
    .padding(.horizontal, 4).card(radius: 20)
  }

  private func rangeText(_ r: RamadanRange) -> String {
    guard let a = DateUtil.date(fromKey: r.start), let b = DateUtil.date(fromKey: r.end) else { return "" }
    return "\(DateUtil.trDate(a)) – \(DateUtil.trDate(b))"
  }

  private func grid(_ days: [RDay]) -> some View {
    let today = DateUtil.dateKey(AppClock.now())
    let cols = Array(repeating: GridItem(.flexible(), spacing: 8), count: 5)
    return LazyVGrid(columns: cols, spacing: 8) {
      ForEach(days, id: \.key) { d in
        let future = d.key > today
        let score = RamadanDayScore(key: d.key)
        let kadir = d.day == 27
        NavigationLink(value: Route.ramadanDay(key: d.key, day: d.day)) {
          VStack(spacing: 3) {
            Text("\(d.day)").font(.system(size: 17, weight: .heavy))
            Text(shortDate(d.date)).font(.system(size: 9, weight: .semibold)).opacity(0.8)
            if kadir { Text("✨").font(.system(size: 9)) }
            else if !future && !score.isEmpty {
              Text(L10n.percent(Int((score.fraction * 100).rounded()))).font(.system(size: 9, weight: .bold))
            } else { Text(" ").font(.system(size: 9)) }
          }
          .foregroundStyle(cellText(score: score, future: future))
          .frame(maxWidth: .infinity, minHeight: 64)
          .background(RoundedRectangle(cornerRadius: 14, style: .continuous).fill(cellFill(score: score, future: future)))
          .overlay(RoundedRectangle(cornerRadius: 14, style: .continuous)
            .stroke(d.key == today ? Midnight.bright : (kadir ? FestiveColors.gold.opacity(0.8) : Midnight.border.opacity(0.4)), lineWidth: d.key == today ? 2 : 1))
          .opacity(future ? 0.55 : 1)
        }
        .buttonStyle(.plain)
        .accessibilityLabel(Text(tr("\(d.day). gün", "Day \(d.day)") + (future ? "" : ", " + L10n.percent(Int(score.fraction * 100)))))
      }
    }
    .padding(12).card(radius: 22)
  }

  private func shortDate(_ d: Date) -> String {
    let f = DateFormatter()
    f.locale = Locale(identifier: L10n.isEnglish ? "en_US" : "tr_TR")
    f.dateFormat = "d MMM"
    return f.string(from: d)
  }

  private func cellFill(score: RamadanDayScore, future: Bool) -> AnyShapeStyle {
    if future || score.isEmpty { return AnyShapeStyle(Midnight.well) }
    if score.fraction >= 0.999 { return AnyShapeStyle(Midnight.selectedFill) }
    return AnyShapeStyle(Midnight.accent.opacity(0.18 + 0.45 * score.fraction))
  }

  private func cellText(score: RamadanDayScore, future: Bool) -> Color {
    if !future && score.fraction >= 0.999 { return .white }
    return p.onBackground
  }

  private var legend: some View {
    HStack(spacing: 12) {
      item(AnyShapeStyle(Midnight.selectedFill), tr("Tamamlandı", "Complete"))
      item(AnyShapeStyle(Midnight.accent.opacity(0.4)), tr("Kısmen", "Partial"))
      item(AnyShapeStyle(Midnight.well), tr("Kayıt yok", "None"))
      HStack(spacing: 4) { Text("✨"); Text(tr("Kadir", "Qadr")) }
    }
    .font(.system(size: 11, weight: .semibold)).foregroundStyle(p.onSurfaceVariant)
  }

  private func item(_ s: AnyShapeStyle, _ t: String) -> some View {
    HStack(spacing: 4) { RoundedRectangle(cornerRadius: 3).fill(s).frame(width: 12, height: 12); Text(t) }
  }

  private func stats(_ days: [RDay]) -> some View {
    let today = DateUtil.dateKey(AppClock.now())
    let past = days.filter { $0.key <= today }
    let scores = past.map { RamadanDayScore(key: $0.key) }
    let complete = scores.filter { $0.fraction >= 0.999 }.count
    let avg = scores.isEmpty ? 0 : scores.map(\.fraction).reduce(0, +) / Double(scores.count)
    var best = 0, run = 0
    for s in scores { if s.fraction >= 0.999 { run += 1; best = max(best, run) } else { run = 0 } }
    let overall = days.isEmpty ? 0 : scores.map(\.fraction).reduce(0, +) / Double(days.count)
    let namaz = scores.map(\.namaz).reduce(0, +), pages = scores.map(\.pages).reduce(0, +), zikir = scores.map(\.zikir).reduce(0, +)
    let cols = [GridItem(.flexible(), spacing: 10), GridItem(.flexible(), spacing: 10)]
    return VStack(alignment: .leading, spacing: 10) {
      Text(tr("İSTATİSTİKLER", "STATISTICS")).font(.system(size: 12, weight: .bold)).tracking(1.2).foregroundStyle(p.onSurfaceVariant)
      LazyVGrid(columns: cols, spacing: 10) {
        kpi(tr("Tamamlanan gün", "Complete days"), "\(complete)/\(days.count)")
        kpi(tr("Ortalama günlük", "Daily average"), L10n.percent(Int((avg * 100).rounded())))
        kpi(tr("En uzun seri", "Longest streak"), tr("\(best) gün", "\(best) \(best == 1 ? "day" : "days")"))
        kpi(tr("Genel ilerleme", "Overall"), L10n.percent(Int((overall * 100).rounded())))
        kpi(tr("Kılınan vakit", "Prayers"), "\(namaz)")
        kpi(tr("Okunan sayfa", "Pages read"), "\(pages)")
      }
      Text(tr("Zikir toplamı: \(zikir) • Bir gün; namaz, Kur'an, zikir ve kişisel hedeflerin hepsi tamamlanınca 'tamamlandı' sayılır.",
              "Dhikr total: \(zikir) • A day counts as complete when prayers, Qur'an, dhikr and personal goals are all done."))
        .font(.system(size: 12)).foregroundStyle(p.onSurfaceVariant)
    }
    .padding(16).card()
  }

  private func kpi(_ title: String, _ value: String) -> some View {
    VStack(alignment: .leading, spacing: 4) {
      Text(title).font(.system(size: 12, weight: .semibold)).foregroundStyle(p.onSurfaceVariant)
      Text(value).font(.system(size: 22, weight: .heavy)).foregroundStyle(Midnight.light)
    }
    .frame(maxWidth: .infinity, alignment: .leading)
    .padding(12)
    .background(RoundedRectangle(cornerRadius: 14).fill(Midnight.well))
  }
}

// MARK: - Gün detayı

struct RamadanDayView: View {
  @Environment(\.palette) var p
  @EnvironmentObject var store: AppData
  let key: String
  let day: Int
  @State private var note = ""
  @State private var showGoals = false

  var body: some View {
    let _ = store.prayerLogVersion
    let _ = store.dailyLogVersion
    let now = AppClock.now()
    let todayKey = DateUtil.dateKey(now)
    let date = DateUtil.date(fromKey: key) ?? now
    let times = PrayerCache.timesFor(date: date)
    let future = key > todayKey
    let isToday = key == todayKey
    let entered = Set(isToday ? PrayerLog.enteredVakits(times, now: now) : (future ? [] : FarzVakit.allCases))
    let prayed = PrayerLog.prayed(on: key)
    let item = AppContent.shared.spiritualForDay(day)
    let sahur = AppContent.shared.sahurMenu(day: day)

    ScrollView {
      VStack(alignment: .leading, spacing: 14) {
        // Başlık + imsak / iftar
        VStack(alignment: .leading, spacing: 10) {
          Text(tr("Ramazan'ın \(day). günü", "Ramadan day \(day)")).font(.system(size: 22, weight: .bold))
          Text(DateUtil.trDate(date) + (day == 27 ? tr(" • Kadir Gecesi (önceki akşam)", " • Night of Qadr (previous evening)") : ""))
            .font(.system(size: 13)).foregroundStyle(p.onSurfaceVariant)
          HStack(spacing: 10) {
            chip("moon.haze", tr("İmsak", "Imsak"), times.imsak)
            chip("sunset", tr("İftar", "Iftar"), times.aksam)
          }
        }
        .padding(16).card()

        // Namaz
        section(tr("Namaz", "Prayers") + " \(prayed.count)/5") {
          ForEach(FarzVakit.allCases) { v in
            let can = entered.contains(v), on = prayed.contains(v)
            Button { if can { PrayerLog.toggle(v, on: key) } } label: {
              checkRow(on: on, enabled: can, title: v.name, trailing: times.all[v.timeIndex])
            }
            .buttonStyle(.plain).disabled(!can)
          }
        }

        // Kur'an + zikir (okuyucu ve zikirmatikten sayılır)
        section(tr("Kur'an ve Zikir", "Qur'an & Dhikr")) {
          valueRow("book.fill", tr("Okunan sayfa", "Pages read"), "\(DailyLog.pages(on: key))/\(DailyLog.quranGoal)")
          valueRow("circle.dotted", tr("Zikir", "Dhikr"), "\(DailyLog.zikir(on: key))/\(DailyLog.zikirGoal)")
          if isToday {
            HStack(spacing: 10) {
              NavigationLink(value: Route.quranReader(page: max(1, store.lastPage))) { pill(tr("Okumaya devam", "Continue reading")) }
              NavigationLink(value: Route.zikirmatik) { pill(tr("Zikirmatik", "Dhikr counter")) }
            }.buttonStyle(.plain)
          }
        }

        // Kişisel hedefler
        section(tr("Manevi Hedefler", "Spiritual Goals"), action: (tr("Düzenle", "Edit"), { showGoals = true })) {
          let goals = SpiritualGoals.active()
          if goals.isEmpty {
            Text(tr("Etkin hedef yok. 'Düzenle' ile ekleyin.", "No active goals. Add with 'Edit'.")).font(.system(size: 13)).foregroundStyle(p.onSurfaceVariant)
          }
          ForEach(goals) { g in
            let v = SpiritualGoals.progress(g.id, on: key)
            Button { if !future { SpiritualGoals.step(g, on: key); UIImpactFeedbackGenerator(style: .light).impactOccurred() } } label: {
              checkRow(on: v >= g.target, enabled: !future, title: "\(g.emoji) \(g.title)", trailing: g.target > 1 ? "\(v)/\(g.target)" : "")
            }
            .buttonStyle(.plain).disabled(future)
          }
        }

        // Menüler
        section(tr("Günün Menüsü", "Menu of the Day")) {
          Text(tr("İFTAR", "IFTAR")).font(.system(size: 11, weight: .bold)).tracking(1).foregroundStyle(Midnight.light)
          IftarMenuEditor(day: day, dateKey: key)
          menuLine(tr("Sahur", "Suhoor"), [sahur.warm.text, sahur.protein.text, sahur.grain.text, sahur.drink.text])
        }

        // Ayet ve dua (kaynaklarıyla)
        section(tr("Günün Ayeti, Hadisi ve Duası", "Verse, Hadith & Prayer of the Day")) {
          if !item.verseArabic.isEmpty {
            Text(item.verseArabic).font(AppFont.amiri(22)).frame(maxWidth: .infinity, alignment: .trailing).multilineTextAlignment(.trailing)
          }
          Text(item.verseTurkish).font(.system(size: 14))
          if !item.verseSource.isEmpty { Text("— \(item.verseSource)").font(.system(size: 11, weight: .semibold)).foregroundStyle(p.onSurfaceVariant) }
          if !item.hadithTurkish.isEmpty {
            Divider().overlay(Midnight.border)
            Text("💬 " + item.hadithTurkish).font(.system(size: 14))
            if !item.hadithSource.isEmpty { Text("— \(item.hadithSource)").font(.system(size: 11, weight: .semibold)).foregroundStyle(p.onSurfaceVariant) }
          }
          if !item.prayerTurkish.isEmpty {
            Divider().overlay(Midnight.border)
            Text("🤲 " + item.prayerTurkish).font(.system(size: 14))
            if !item.prayerSource.isEmpty { Text("— \(item.prayerSource)").font(.system(size: 11, weight: .semibold)).foregroundStyle(p.onSurfaceVariant) }
          }
        }

        // Günlük not
        section(tr("Günün Notu", "Note of the Day")) {
          TextField(tr("Bugün neler hissettiniz, neye şükrettiniz?", "How did you feel today, what are you grateful for?"), text: $note, axis: .vertical)
            .lineLimit(3...8)
            .padding(12)
            .background(RoundedRectangle(cornerRadius: 12).fill(Midnight.well))
            .onChange(of: note) { SpiritualGoals.setNote($0, on: key) }
        }
      }
      .padding(16)
    }
    .screen()
    .navigationTitle(tr("\(day). Gün", "Day \(day)"))
    .navigationBarTitleDisplayMode(.inline)
    .onAppear { note = SpiritualGoals.note(on: key) }
    .sheet(isPresented: $showGoals) { SpiritualGoalsEditor() }
  }

  // Yardımcı görünümler
  private func section<C: View>(_ title: String, action: (String, () -> Void)? = nil, @ViewBuilder _ content: () -> C) -> some View {
    VStack(alignment: .leading, spacing: 10) {
      HStack {
        Text(title).font(.system(size: 16, weight: .bold))
        Spacer()
        if let a = action { Button(a.0, action: a.1).font(.system(size: 14, weight: .semibold)).foregroundStyle(Midnight.light) }
      }
      content()
    }
    .padding(16).frame(maxWidth: .infinity, alignment: .leading).card()
  }

  private func checkRow(on: Bool, enabled: Bool, title: String, trailing: String) -> some View {
    HStack(spacing: 12) {
      Image(systemName: on ? "checkmark.circle.fill" : "circle").font(.system(size: 22, weight: .semibold))
        .foregroundStyle(on ? Midnight.accent : p.onSurfaceVariant.opacity(enabled ? 0.9 : 0.35))
      Text(title).font(.system(size: 15, weight: .semibold)).foregroundStyle(p.onBackground.opacity(enabled ? 1 : 0.5))
      Spacer()
      Text(trailing).font(.system(size: 13).monospacedDigit()).foregroundStyle(p.onSurfaceVariant)
    }
    .frame(minHeight: 36)
    .contentShape(Rectangle())
  }

  private func valueRow(_ icon: String, _ title: String, _ value: String) -> some View {
    HStack(spacing: 12) {
      Image(systemName: icon).foregroundStyle(Midnight.light).frame(width: 22)
      Text(title).font(.system(size: 15))
      Spacer()
      Text(value).font(.system(size: 15, weight: .bold).monospacedDigit())
    }
  }

  private func pill(_ t: String) -> some View {
    Text(t).font(.system(size: 13, weight: .bold)).foregroundStyle(.white)
      .padding(.horizontal, 14).padding(.vertical, 9)
      .background(Capsule().fill(Midnight.selectedFill))
  }

  private func chip(_ icon: String, _ label: String, _ value: String) -> some View {
    HStack(spacing: 8) {
      Image(systemName: icon).foregroundStyle(Midnight.light)
      Text(label).font(.system(size: 13, weight: .semibold)).foregroundStyle(p.onSurfaceVariant)
      Spacer(minLength: 2)
      Text(value).font(.system(size: 16, weight: .bold).monospacedDigit())
    }
    .padding(.horizontal, 12).padding(.vertical, 10).frame(maxWidth: .infinity)
    .background(RoundedRectangle(cornerRadius: 14).fill(Midnight.well))
  }

  private func menuLine(_ title: String, _ items: [String]) -> some View {
    VStack(alignment: .leading, spacing: 4) {
      Text(title.uppercased()).font(.system(size: 11, weight: .bold)).tracking(1).foregroundStyle(Midnight.light)
      Text(items.filter { !$0.isEmpty }.joined(separator: " • ")).font(.system(size: 14))
    }
  }
}

// MARK: - Hedef düzenleyici

struct SpiritualGoalsEditor: View {
  @Environment(\.dismiss) private var dismiss
  @State private var goals: [SpiritualGoal] = SpiritualGoals.all()
  @State private var newTitle = ""
  @State private var newEmoji = "⭐️"
  @State private var newTarget = 1

  var body: some View {
    NavigationStack {
      Form {
        Section {
          ForEach($goals) { $g in
            HStack {
              Text(g.emoji)
              VStack(alignment: .leading) {
                Text(g.title)
                Text(g.target > 1 ? tr("Günde \(g.target) kez", "\(g.target) times a day") : tr("Günde bir kez", "Once a day"))
                  .font(.caption).foregroundStyle(Midnight.text2)
              }
              Spacer()
              Toggle("", isOn: $g.active).labelsHidden()
            }
          }
          .onDelete { goals.remove(atOffsets: $0) }
        } header: {
          Text(tr("Hedefler", "Goals"))
        } footer: {
          Text(tr("Namaz, Kur'an ve zikir ayrıca sayılır; burada tekrar eklemenize gerek yok. Silmek için sola kaydırın.",
                  "Prayers, Qur'an and dhikr are counted separately. Swipe left to delete."))
        }
        .midnightRows()

        Section(tr("Yeni hedef", "New goal")) {
          HStack {
            TextField("⭐️", text: $newEmoji).frame(width: 44)
            TextField(tr("Ör. İftara misafir davet et", "e.g. Invite a guest to iftar"), text: $newTitle)
          }
          Stepper(value: $newTarget, in: 1...100) { Text(tr("Günlük adet: \(newTarget)", "Daily count: \(newTarget)")) }
          Button(tr("Ekle", "Add")) {
            let t = newTitle.trimmingCharacters(in: .whitespaces)
            guard !t.isEmpty else { return }
            goals.append(SpiritualGoal(id: "custom_\(UUID().uuidString.prefix(8))", title: t, emoji: String(newEmoji.prefix(2)), target: newTarget, active: true))
            newTitle = ""; newTarget = 1
          }
          .disabled(newTitle.trimmingCharacters(in: .whitespaces).isEmpty)
        }
        .midnightRows()
      }
      .scrollContentBackground(.hidden)
      .background(MidnightBackdrop())
      .navigationTitle(tr("Manevi Hedefler", "Spiritual Goals"))
      .navigationBarTitleDisplayMode(.inline)
      .toolbar {
        ToolbarItem(placement: .cancellationAction) { Button(tr("Vazgeç", "Cancel")) { dismiss() } }
        ToolbarItem(placement: .confirmationAction) { Button(tr("Kaydet", "Save")) { SpiritualGoals.save(goals); dismiss() } }
      }
    }
  }
}
