import SwiftUI

private func tr(_ a: String, _ b: String) -> String { L10n.isEnglish ? b : a }

/// Şu anki (yoksa bir sonraki / son) Ramazan dönemi.
private func currentRamadanRange() -> RamadanRange? {
  let today = DateUtil.dateKey(AppClock.now())
  let r = RamadanCalendar.ranges
  return r.first { today >= $0.start && today <= $0.end } ?? r.first { $0.start > today } ?? r.last
}

// MARK: - Aile ekranı

struct FamilyView: View {
  @Environment(\.palette) var p
  @EnvironmentObject var store: AppData
  @State private var showMembers = false
  @State private var showGoals = false

  var body: some View {
    let _ = store.dailyLogVersion
    let now = AppClock.now()
    let key = DateUtil.dateKey(now)
    let members = Family.members
    let goals = Family.goals
    let ramadanDay = RamadanCalendar.dayOfRamadan(now)
    ScrollView {
      VStack(alignment: .leading, spacing: 14) {
        // Üyeler
        VStack(alignment: .leading, spacing: 12) {
          HStack {
            Text(tr("Ailem", "My Family")).font(.system(size: 18, weight: .bold))
            Spacer()
            Button(tr("Düzenle", "Edit")) { showMembers = true }.font(.system(size: 14, weight: .semibold)).foregroundStyle(Midnight.light)
              .accessibilityIdentifier("family_edit_members")
          }
          if members.isEmpty {
            Text(tr("Aile üyelerini ekleyin; hedefleri herkes için ayrı ayrı işaretleyebilirsiniz. Bilgiler yalnız bu telefonda kalır.",
                    "Add family members to track goals for each person. Everything stays on this phone."))
              .font(.system(size: 14)).foregroundStyle(p.onSurfaceVariant)
            Button { showMembers = true } label: { pill(tr("Üye ekle", "Add member"), icon: "person.badge.plus") }.buttonStyle(.plain)
          } else {
            ScrollView(.horizontal, showsIndicators: false) {
              HStack(alignment: .top, spacing: 12) {
                ForEach(members) { m in
                  VStack(spacing: 4) {
                    Text(m.emoji).font(.system(size: 30)).frame(width: 54, height: 54).background(Circle().fill(Midnight.well))
                    Text(m.name).font(.system(size: 12, weight: .semibold)).lineLimit(1)
                    if m.isChild {
                      Text("⭐️ \(Family.stars(m.id))").font(.system(size: 11, weight: .bold)).foregroundStyle(Midnight.light)
                    }
                  }
                  .frame(width: 70)
                }
              }
            }
          }
        }
        .padding(16).card()

        // Bugün ailece
        if !members.isEmpty {
          let prog = Family.dayProgress(on: key)
          VStack(alignment: .leading, spacing: 12) {
            HStack {
              VStack(alignment: .leading, spacing: 2) {
                Text(tr("Bugün Ailece", "Together Today")).font(.system(size: 18, weight: .bold))
                Text(tr("\(prog.done)/\(prog.total) işaretlendi", "\(prog.done)/\(prog.total) checked")).font(.system(size: 12, weight: .semibold)).foregroundStyle(p.onSurfaceVariant)
              }
              Spacer()
              Button(tr("Hedefler", "Goals")) { showGoals = true }.font(.system(size: 14, weight: .semibold)).foregroundStyle(Midnight.light)
            }
            ForEach(goals) { g in
              VStack(alignment: .leading, spacing: 8) {
                Text("\(g.emoji) \(g.title)").font(.system(size: 15, weight: .semibold))
                LazyVGrid(columns: [GridItem(.adaptive(minimum: 62), spacing: 8)], spacing: 8) {
                    ForEach(members) { m in
                      let on = Family.done(g.id, member: m.id, on: key)
                      Button {
                        Family.toggle(g.id, member: m.id, on: key)
                        UIImpactFeedbackGenerator(style: .light).impactOccurred()
                      } label: {
                        VStack(spacing: 3) {
                          Text(m.emoji).font(.system(size: 22))
                            .frame(width: 42, height: 42)
                            .background(Circle().fill(on ? AnyShapeStyle(Midnight.selectedFill) : AnyShapeStyle(Midnight.well)))
                            .overlay(alignment: .bottomTrailing) {
                              if on {
                                Image(systemName: "checkmark.circle.fill").font(.system(size: 15, weight: .bold))
                                  .foregroundStyle(.white, Color.green).offset(x: 3, y: 3)
                              }
                            }
                          Text(m.name).font(.system(size: 11, weight: .semibold)).lineLimit(1)
                            .foregroundStyle(on ? Midnight.light : p.onSurfaceVariant)
                        }
                        .frame(maxWidth: .infinity)
                      }
                      .buttonStyle(.plain)
                      .accessibilityLabel(Text("\(g.title), \(m.name)"))
                      .accessibilityValue(Text(on ? tr("işaretli", "checked") : tr("işaretsiz", "unchecked")))
                    }
                }
              }
            }
          }
          .padding(16).card()
        }

        // Çocuklar
        let kids = Family.children
        VStack(alignment: .leading, spacing: 12) {
          Text(tr("Çocuk Köşesi", "Kids' Corner")).font(.system(size: 18, weight: .bold))
          let act = Family.activity(day: ramadanDay ?? DateUtil.dayOfYear(now))
          HStack(alignment: .top, spacing: 12) {
            Text(act.emoji).font(.system(size: 34)).frame(width: 56, height: 56)
              .background(RoundedRectangle(cornerRadius: 16).fill(Midnight.well))
            VStack(alignment: .leading, spacing: 4) {
              Text(tr("Bugünün etkinliği", "Today's activity")).font(.system(size: 11, weight: .bold)).tracking(1).foregroundStyle(Midnight.light)
              Text(act.text).font(.system(size: 15, weight: .semibold))
            }
          }
          if kids.isEmpty {
            Text(tr("Çocuk üye eklediğinizde her etkinlik için yıldız toplayabilir ve rozet kazanabilir.",
                    "Add a child member to collect stars and earn badges for each activity."))
              .font(.system(size: 13)).foregroundStyle(p.onSurfaceVariant)
          }
          ForEach(kids) { k in
            let on = Family.hasStar(k.id, on: key)
            HStack(spacing: 10) {
              Text(k.emoji).font(.system(size: 24))
              VStack(alignment: .leading, spacing: 2) {
                Text(k.name).font(.system(size: 15, weight: .bold))
                Text(tr("⭐️ \(Family.stars(k.id)) yıldız", "⭐️ \(Family.stars(k.id)) stars")).font(.system(size: 12)).foregroundStyle(p.onSurfaceVariant)
              }
              Spacer()
              Button {
                Family.toggleStar(k.id, on: key)
                if !on { UINotificationFeedbackGenerator().notificationOccurred(.success) }
              } label: {
                Text(on ? tr("Yaptı ⭐️", "Done ⭐️") : tr("Yaptı mı?", "Done?"))
                  .font(.system(size: 13, weight: .bold)).foregroundStyle(on ? Color.white : Midnight.light)
                  .padding(.horizontal, 12).padding(.vertical, 8)
                  .background(Capsule().fill(on ? AnyShapeStyle(Midnight.selectedFill) : AnyShapeStyle(Midnight.well)))
              }
              .buttonStyle(.plain)
              .accessibilityIdentifier("kid_star_\(k.name)")
              NavigationLink(value: Route.kids(memberId: k.id)) {
                Image(systemName: "calendar").font(.system(size: 15, weight: .semibold)).foregroundStyle(Midnight.light)
                  .frame(width: 36, height: 36).background(Circle().fill(Midnight.well))
              }
              .buttonStyle(.plain)
              .accessibilityLabel(Text(tr("\(k.name) takvimi", "\(k.name)'s calendar")))
            }
          }
        }
        .padding(16).card()

        Label(tr("Aile bilgileri yalnız bu cihazda saklanır; hesap, paylaşım ya da reklam takibi yoktur.",
                 "Family data stays on this device; no accounts, sharing or ad tracking."), systemImage: "lock.shield")
          .font(.system(size: 12)).foregroundStyle(p.onSurfaceVariant)
      }
      .padding(16)
    }
    .screen()
    .navigationTitle(tr("Aile & Çocuk", "Family & Kids"))
    .sheet(isPresented: $showMembers) { FamilyMembersEditor() }
    .sheet(isPresented: $showGoals) { FamilyGoalsEditor() }
  }

  private func pill(_ t: String, icon: String) -> some View {
    Label(t, systemImage: icon).font(.system(size: 14, weight: .bold)).foregroundStyle(.white)
      .padding(.horizontal, 16).padding(.vertical, 10)
      .background(Capsule().fill(Midnight.selectedFill))
  }
}

// MARK: - Çocuk takvimi (30 gün, yıldız, rozet)

struct KidsCalendarView: View {
  @Environment(\.palette) var p
  @EnvironmentObject var store: AppData
  let memberId: String
  @State private var detail: RDay?

  var body: some View {
    let _ = store.dailyLogVersion
    let member = Family.members.first { $0.id == memberId }
    let stars = Family.stars(memberId)
    let today = DateUtil.dateKey(AppClock.now())
    let days = currentRamadanRange().map { RamadanCalendarView.days(of: $0) } ?? []
    ScrollView {
      VStack(alignment: .leading, spacing: 14) {
        HStack(spacing: 14) {
          Text(member?.emoji ?? "🧒").font(.system(size: 40)).frame(width: 70, height: 70).background(Circle().fill(Midnight.well))
          VStack(alignment: .leading, spacing: 4) {
            Text(member?.name ?? "").font(.system(size: 22, weight: .bold))
            Text(tr("⭐️ \(stars) yıldız", "⭐️ \(stars) stars")).font(.system(size: 15, weight: .semibold)).foregroundStyle(Midnight.light)
          }
          Spacer()
        }
        .padding(16).card()

        // Rozetler
        VStack(alignment: .leading, spacing: 10) {
          Text(tr("Rozetler", "Badges")).font(.system(size: 17, weight: .bold))
          HStack(spacing: 8) {
            ForEach(Family.badges) { b in
              let won = stars >= b.stars
              VStack(spacing: 4) {
                Text(b.emoji).font(.system(size: 26)).grayscale(won ? 0 : 1).opacity(won ? 1 : 0.35)
                Text(b.title).font(.system(size: 10, weight: .semibold)).multilineTextAlignment(.center).lineLimit(2)
                Text("\(b.stars)").font(.system(size: 10).monospacedDigit()).foregroundStyle(p.onSurfaceVariant)
              }
              .frame(maxWidth: .infinity)
              .padding(.vertical, 8)
              .background(RoundedRectangle(cornerRadius: 12).fill(won ? AnyShapeStyle(Midnight.well) : AnyShapeStyle(Color.clear)))
              .accessibilityElement(children: .combine)
            }
          }
        }
        .padding(16).card()

        // 30 gün
        VStack(alignment: .leading, spacing: 10) {
          Text(tr("Ramazan Etkinlik Takvimi", "Ramadan Activity Calendar")).font(.system(size: 17, weight: .bold))
          let cols = Array(repeating: GridItem(.flexible(), spacing: 8), count: 5)
          LazyVGrid(columns: cols, spacing: 8) {
            ForEach(days, id: \.key) { d in
              let on = Family.hasStar(memberId, on: d.key)
              let future = d.key > today
              Button { detail = d } label: {
                VStack(spacing: 2) {
                  Text("\(d.day)").font(.system(size: 15, weight: .bold))
                  Text(on ? "⭐️" : Family.activity(day: d.day).emoji).font(.system(size: 16)).opacity(future && !on ? 0.4 : 1)
                }
                .frame(maxWidth: .infinity, minHeight: 58)
                .background(RoundedRectangle(cornerRadius: 14).fill(on ? AnyShapeStyle(Midnight.selectedFill.opacity(0.85)) : AnyShapeStyle(Midnight.well)))
                .overlay(RoundedRectangle(cornerRadius: 14).stroke(d.key == today ? Midnight.light : .clear, lineWidth: 2))
                .foregroundStyle(on ? Color.white : p.onBackground.opacity(future ? 0.5 : 1))
              }
              .buttonStyle(.plain)
            }
          }
        }
        .padding(16).card()
      }
      .padding(16)
    }
    .screen()
    .navigationTitle(member?.name ?? tr("Çocuk", "Kid"))
    .navigationBarTitleDisplayMode(.inline)
    .sheet(item: $detail) { d in KidDaySheet(memberId: memberId, day: d).presentationDetents([.medium]) }
  }
}

extension RDay: Identifiable { var id: String { key } }

private struct KidDaySheet: View {
  @Environment(\.dismiss) private var dismiss
  @Environment(\.palette) var p
  @EnvironmentObject var store: AppData
  let memberId: String
  let day: RDay

  var body: some View {
    let _ = store.dailyLogVersion
    let act = Family.activity(day: day.day)
    let on = Family.hasStar(memberId, on: day.key)
    let future = day.key > DateUtil.dateKey(AppClock.now())
    VStack(spacing: 16) {
      Text(tr("\(day.day). gün", "Day \(day.day)") + " • " + DateUtil.trDate(day.date)).font(.system(size: 13, weight: .semibold)).foregroundStyle(p.onSurfaceVariant)
      Text(act.emoji).font(.system(size: 56))
      Text(act.text).font(.system(size: 18, weight: .bold)).multilineTextAlignment(.center)
      if future {
        Text(tr("Bu gün henüz gelmedi.", "This day hasn't come yet.")).font(.system(size: 13)).foregroundStyle(p.onSurfaceVariant)
      } else {
        Button {
          Family.toggleStar(memberId, on: day.key)
          if !on { UINotificationFeedbackGenerator().notificationOccurred(.success) }
          dismiss()
        } label: {
          Text(on ? tr("Yıldızı geri al", "Remove star") : tr("Yaptı ⭐️ Yıldız ver", "Done ⭐️ Give a star"))
            .font(.system(size: 16, weight: .bold)).foregroundStyle(.white)
            .frame(maxWidth: .infinity).padding(.vertical, 14)
            .background(Capsule().fill(Midnight.selectedFill))
        }
        .buttonStyle(.plain)
      }
    }
    .padding(24)
    .frame(maxWidth: .infinity, maxHeight: .infinity)
    .background(MidnightBackdrop())
  }
}

// MARK: - Düzenleyiciler

struct FamilyMembersEditor: View {
  @Environment(\.dismiss) private var dismiss
  @State private var members = Family.members
  @State private var name = ""
  @State private var emoji = "👦"
  @State private var isChild = true
  @State private var confirmRemove: FamilyMember?
  private let emojis = ["👨", "👩", "👴", "👵", "👦", "👧", "🧒", "👶", "🧕", "🧔"]

  var body: some View {
    NavigationStack {
      Form {
        Section(tr("Üyeler", "Members")) {
          if members.isEmpty { Text(tr("Henüz üye yok.", "No members yet.")).foregroundStyle(.secondary) }
          ForEach(members) { m in
            HStack {
              Text(m.emoji)
              Text(m.name)
              if m.isChild { Text(tr("Çocuk", "Child")).font(.caption).foregroundStyle(.secondary) }
              Spacer()
              Button(role: .destructive) { confirmRemove = m } label: { Image(systemName: "minus.circle.fill").foregroundStyle(.red) }
                .buttonStyle(.borderless)
                .accessibilityLabel(Text(tr("\(m.name) kaldır", "Remove \(m.name)")))
            }
          }
        }
        .midnightRows()
        Section(tr("Yeni üye", "New member")) {
          TextField(tr("Ad", "Name"), text: $name).accessibilityIdentifier("family_member_name")
          ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 8) {
              ForEach(emojis, id: \.self) { e in
                Text(e).font(.system(size: 26)).padding(6)
                  .background(Circle().fill(e == emoji ? Midnight.well : .clear))
                  .onTapGesture { emoji = e }
              }
            }
          }
          Toggle(tr("Çocuk (yıldız toplar)", "Child (collects stars)"), isOn: $isChild)
          Button(tr("Ekle", "Add")) {
            Family.addMember(name: name, emoji: emoji, isChild: isChild)
            members = Family.members
            name = ""
          }
          .disabled(name.trimmingCharacters(in: .whitespaces).isEmpty || members.count >= 12)
          .accessibilityIdentifier("family_member_add")
        }
        .midnightRows()
      }
      .scrollContentBackground(.hidden)
      .background(MidnightBackdrop())
      .navigationTitle(tr("Aile Üyeleri", "Family Members"))
      .navigationBarTitleDisplayMode(.inline)
      .toolbar { ToolbarItem(placement: .confirmationAction) { Button(tr("Tamam", "Done")) { dismiss() } } }
      .confirmationDialog(tr("Üye kaldırılsın mı?", "Remove member?"), isPresented: Binding(get: { confirmRemove != nil }, set: { if !$0 { confirmRemove = nil } }), titleVisibility: .visible) {
        Button(tr("Kaldır", "Remove"), role: .destructive) {
          if let m = confirmRemove { Family.removeMember(m.id); members = Family.members }
          confirmRemove = nil
        }
      } message: {
        Text(tr("Üye listeden çıkarılır.", "The member is removed from the list."))
      }
    }
  }
}

struct FamilyGoalsEditor: View {
  @Environment(\.dismiss) private var dismiss
  @State private var goals = Family.goals
  @State private var title = ""
  @State private var emoji = "⭐️"
  private let emojis = ["⭐️", "🍽️", "🕌", "📖", "🌱", "🤲", "💝", "🏃", "🧹", "📵"]

  var body: some View {
    NavigationStack {
      Form {
        Section {
          ForEach(goals) { g in Text("\(g.emoji) \(g.title)") }
            .onDelete { goals.remove(atOffsets: $0); Family.saveGoals(goals) }
            .onMove { goals.move(fromOffsets: $0, toOffset: $1); Family.saveGoals(goals) }
        } header: {
          Text(tr("Aile hedefleri", "Family goals"))
        } footer: {
          Text(tr("Silmek için sola kaydırın. Geçmiş işaretler silinmez.", "Swipe left to delete. Past checks are kept."))
        }
        .midnightRows()
        Section(tr("Yeni hedef", "New goal")) {
          TextField(tr("Ör. Ekransız bir saat", "e.g. One screen-free hour"), text: $title)
          ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 8) {
              ForEach(emojis, id: \.self) { e in
                Text(e).font(.system(size: 24)).padding(6)
                  .background(Circle().fill(e == emoji ? Midnight.well : .clear))
                  .onTapGesture { emoji = e }
              }
            }
          }
          Button(tr("Ekle", "Add")) {
            let t = title.trimmingCharacters(in: .whitespacesAndNewlines)
            guard !t.isEmpty else { return }
            goals.append(FamilyGoal(id: UUID().uuidString, title: String(t.prefix(40)), emoji: emoji))
            Family.saveGoals(goals)
            title = ""
          }
          .disabled(title.trimmingCharacters(in: .whitespaces).isEmpty || goals.count >= 10)
        }
        .midnightRows()
      }
      .scrollContentBackground(.hidden)
      .background(MidnightBackdrop())
      .navigationTitle(tr("Aile Hedefleri", "Family Goals"))
      .navigationBarTitleDisplayMode(.inline)
      .toolbar {
        ToolbarItem(placement: .cancellationAction) { EditButton() }
        ToolbarItem(placement: .confirmationAction) { Button(tr("Tamam", "Done")) { dismiss() } }
      }
    }
  }
}
