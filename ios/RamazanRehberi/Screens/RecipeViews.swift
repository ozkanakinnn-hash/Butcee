import SwiftUI

private func tr(_ a: String, _ b: String) -> String { L10n.isEnglish ? b : a }

// MARK: - Kategori simgesi (B seçeneği: tutarlı çizim simgeleri, fotoğraf yok)

struct RecipeIcon: View {
  let course: Course
  var tags: Set<DietTag> = []
  var size: CGFloat = 44

  var body: some View {
    let (symbol, a, b) = style
    ZStack {
      RoundedRectangle(cornerRadius: size * 0.3, style: .continuous)
        .fill(LinearGradient(colors: [a, b], startPoint: .topLeading, endPoint: .bottomTrailing))
      // Hafif desen: köşede küçük yıldız
      Image(systemName: "sparkle").font(.system(size: size * 0.18, weight: .bold))
        .foregroundStyle(.white.opacity(0.35))
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topTrailing)
        .padding(size * 0.1)
      Image(systemName: symbol).font(.system(size: size * 0.44, weight: .semibold)).foregroundStyle(.white)
        .shadow(color: .black.opacity(0.2), radius: 1, y: 1)
    }
    .frame(width: size, height: size)
    .accessibilityHidden(true)
  }

  private var style: (String, Color, Color) {
    switch course {
    case .soup: return ("cup.and.saucer.fill", Color(hex: 0xF5A524), Color(hex: 0xE2611B))
    case .side: return ("leaf.fill", Color(hex: 0x34C38F), Color(hex: 0x16876A))
    case .dessert: return ("birthday.cake.fill", Color(hex: 0xF06BA8), Color(hex: 0xB43E8F))
    case .main:
      if tags.contains(.balik) { return ("fish.fill", Color(hex: 0x3FA9F5), Color(hex: 0x1D5FC4)) }
      if tags.contains(.et) || tags.contains(.tavuk) { return ("flame.fill", Color(hex: 0xF0624D), Color(hex: 0xB8323A)) }
      return ("carrot.fill", Color(hex: 0x8BC34A), Color(hex: 0x4E8A2B))
    }
  }
}

// MARK: - Tarif kitabı

struct RecipeBookView: View {
  @Environment(\.palette) var p
  @EnvironmentObject var store: AppData
  @State private var tab = 0
  @State private var query = ""
  @State private var showDiet = false

  var body: some View {
    let _ = store.dailyLogVersion
    let excluded = MenuPlanner.excluded
    ScrollView {
      VStack(alignment: .leading, spacing: 14) {
        PillTabs(items: [tr("Tümü", "All"), tr("Favoriler", "Favorites"), tr("Geçmiş", "History")], selection: $tab)
        if !excluded.isEmpty {
          Button { showDiet = true } label: {
            HStack(spacing: 8) {
              Image(systemName: "line.3.horizontal.decrease.circle.fill").foregroundStyle(Midnight.light)
              Text(tr("Hariç: ", "Excluded: ") + excluded.sorted { $0.rawValue < $1.rawValue }.map(\.title).joined(separator: ", "))
                .font(.system(size: 13, weight: .semibold)).foregroundStyle(p.onBackground)
              Spacer()
            }
            .padding(12).background(RoundedRectangle(cornerRadius: 14).fill(Midnight.well))
          }.buttonStyle(.plain)
        }
        if L10n.isEnglish {
          Text("Recipes are written in Turkish.").font(.system(size: 12)).foregroundStyle(p.onSurfaceVariant)
        }
        switch tab {
        case 1: favorites
        case 2: history
        default: all
        }
        PrivacyFooter()
      }
      .padding(16)
    }
    .screen()
    .searchable(text: $query, prompt: tr("Tarif ara", "Search recipes"))
    .navigationTitle(tr("Tarifler", "Recipes"))
    .toolbar {
      ToolbarItem(placement: .primaryAction) {
        Button { showDiet = true } label: { Image(systemName: "slider.horizontal.3") }
          .accessibilityLabel(Text(tr("Beslenme tercihleri", "Diet preferences")))
      }
    }
    .sheet(isPresented: $showDiet) { DietSettingsSheet().presentationDetents([.medium, .large]) }
  }

  private func filtered(_ list: [Recipe]) -> [Recipe] {
    let q = RecipeBook.norm(query)
    guard !q.isEmpty else { return list }
    return list.filter { r in
      RecipeBook.norm(r.displayName).contains(q) || r.rawIngredients.contains { RecipeBook.norm($0).contains(q) }
    }
  }

  @ViewBuilder private var all: some View {
    ForEach(Course.allCases) { c in
      let list = filtered(RecipeBook.list(c))
      if !list.isEmpty {
        Text(c.plural).font(.system(size: 18, weight: .bold)).padding(.top, 4)
        VStack(spacing: 0) {
          ForEach(Array(list.enumerated()), id: \.element.id) { i, r in
            if i > 0 { Divider().overlay(Midnight.border.opacity(0.5)).padding(.leading, 70) }
            RecipeRow(recipe: r)
          }
        }
        .card(radius: 20)
      }
    }
  }

  @ViewBuilder private var favorites: some View {
    let list = filtered(RecipeStore.favorites.compactMap(RecipeBook.recipe))
    if list.isEmpty {
      empty("heart", tr("Henüz favori yok. Tarifteki kalbe dokunarak ekleyin.", "No favorites yet. Tap the heart on a recipe."))
    } else {
      VStack(spacing: 0) { ForEach(list) { RecipeRow(recipe: $0) } }.card(radius: 20)
    }
  }

  @ViewBuilder private var history: some View {
    let h = RecipeStore.history.filter { e in RecipeBook.recipe(e.id).map { filtered([$0]).count == 1 } ?? false }
    if h.isEmpty {
      empty("clock", tr("Pişirdiğiniz tarifler burada listelenir ('Pişirdim' düğmesi).", "Recipes you cook appear here ('I cooked this')."))
    } else {
      VStack(spacing: 0) {
        ForEach(Array(h.prefix(60).enumerated()), id: \.offset) { _, e in
          if let r = RecipeBook.recipe(e.id) {
            RecipeRow(recipe: r, subtitle: DateUtil.date(fromKey: e.key).map { DateUtil.trDate($0) } ?? e.key)
          }
        }
      }.card(radius: 20)
    }
  }

  private func empty(_ icon: String, _ text: String) -> some View {
    VStack(spacing: 10) {
      Image(systemName: icon).font(.system(size: 30)).foregroundStyle(Midnight.light)
      Text(text).font(.system(size: 14)).foregroundStyle(p.onSurfaceVariant).multilineTextAlignment(.center)
    }
    .frame(maxWidth: .infinity).padding(24).card(radius: 20)
  }
}

struct RecipeRow: View {
  @Environment(\.palette) var p
  let recipe: Recipe
  var subtitle: String? = nil

  var body: some View {
    let fits = MenuPlanner.fits(recipe.dietTags)
    NavigationLink(value: Route.recipe(id: recipe.id)) {
      HStack(spacing: 12) {
        RecipeIcon(course: recipe.course, tags: recipe.dietTags)
        VStack(alignment: .leading, spacing: 3) {
          Text(recipe.displayName).font(.system(size: 15, weight: .bold)).foregroundStyle(p.onBackground)
          Text(subtitle ?? meta).font(.system(size: 12)).foregroundStyle(p.onSurfaceVariant)
        }
        Spacer()
        if RecipeStore.isFavorite(recipe.id) { Image(systemName: "heart.fill").font(.system(size: 13)).foregroundStyle(Color(hex: 0xF06BA8)) }
        Image(systemName: "chevron.right").font(.system(size: 11, weight: .bold)).foregroundStyle(p.onSurfaceVariant)
      }
      .padding(.horizontal, 14).padding(.vertical, 10)
      .opacity(fits ? 1 : 0.5)
      .contentShape(Rectangle())
    }
    .buttonStyle(.plain)
    .accessibilityIdentifier("recipe_\(recipe.id)")
  }

  private var meta: String {
    var s = tr("\(recipe.minutes) dk", "\(recipe.minutes) min")
    if recipe.isVegetarian && recipe.course == .main { s += tr(" • Etsiz", " • Meatless") }
    if !MenuPlanner.fits(recipe.dietTags) { s += tr(" • Tercihinize uymuyor", " • Not in your diet") }
    return s
  }
}

// MARK: - Tarif detayı

struct RecipeDetailView: View {
  @Environment(\.palette) var p
  @EnvironmentObject var store: AppData
  let recipe: Recipe
  @State private var servings: Int
  @State private var haveIngredients: Set<Int> = []
  @State private var doneSteps: Set<Int> = []
  @State private var note = ""
  @State private var cookedFlash = false

  init(recipe: Recipe) {
    self.recipe = recipe
    _servings = State(initialValue: recipe.servings)
  }

  var body: some View {
    let _ = store.dailyLogVersion
    let scale = Double(servings) / Double(max(1, recipe.servings))
    let fav = RecipeStore.isFavorite(recipe.id)
    let cooked = RecipeStore.cookedCount(recipe.id)
    ScrollView {
      VStack(alignment: .leading, spacing: 14) {
        // Başlık
        HStack(alignment: .top, spacing: 14) {
          RecipeIcon(course: recipe.course, tags: recipe.dietTags, size: 68)
          VStack(alignment: .leading, spacing: 4) {
            Text(recipe.displayName).font(.system(size: 22, weight: .bold))
            Text(recipe.course.title + " • " + tr("\(recipe.minutes) dk", "\(recipe.minutes) min"))
              .font(.system(size: 13, weight: .semibold)).foregroundStyle(p.onSurfaceVariant)
            if !recipe.dietTags.isEmpty {
              Text(recipe.dietTags.sorted { $0.rawValue < $1.rawValue }.map { "\($0.emoji) \($0.title)" }.joined(separator: "  "))
                .font(.system(size: 12)).foregroundStyle(p.onSurfaceVariant)
            }
            if cooked > 0 {
              Text(tr("\(cooked) kez pişirdiniz", "Cooked \(cooked) times")).font(.system(size: 12, weight: .semibold)).foregroundStyle(Midnight.light)
            }
          }
          Spacer(minLength: 0)
        }
        .padding(16).card()

        if !MenuPlanner.fits(recipe.dietTags) {
          Label(tr("Bu tarif beslenme tercihlerinize uymuyor.", "This recipe doesn't match your diet preferences."), systemImage: "exclamationmark.triangle.fill")
            .font(.system(size: 13, weight: .semibold)).foregroundStyle(Midnight.danger)
            .padding(12).frame(maxWidth: .infinity, alignment: .leading)
            .background(RoundedRectangle(cornerRadius: 14).fill(Midnight.well))
        }

        // Porsiyon
        HStack {
          Image(systemName: "person.2.fill").foregroundStyle(Midnight.light)
          Text(tr("Porsiyon", "Servings")).font(.system(size: 15, weight: .semibold))
          Spacer()
          Stepper(value: $servings, in: 1...16) {
            Text("\(servings)").font(.system(size: 17, weight: .bold).monospacedDigit())
          }
          .fixedSize()
          .accessibilityIdentifier("recipe_servings")
        }
        .padding(14).card(radius: 18)

        // Malzemeler
        block(tr("Malzemeler", "Ingredients"), trailing: "\(haveIngredients.count)/\(recipe.ingredients.count)") {
          ForEach(Array(recipe.ingredients.enumerated()), id: \.offset) { i, ing in
            Button { toggle(&haveIngredients, i) } label: {
              checkLine(on: haveIngredients.contains(i), text: ing.text(scale: scale))
            }.buttonStyle(.plain)
          }
          if servings != recipe.servings {
            Text(tr("Miktarlar \(servings) kişiye göre yaklaşık hesaplandı.", "Amounts are approximated for \(servings) servings."))
              .font(.system(size: 11)).foregroundStyle(p.onSurfaceVariant)
          }
        }

        // Adımlar
        block(tr("Hazırlanışı", "Method"), trailing: "\(doneSteps.count)/\(recipe.steps.count)") {
          ForEach(Array(recipe.steps.enumerated()), id: \.offset) { i, s in
            Button { toggle(&doneSteps, i) } label: {
              HStack(alignment: .top, spacing: 12) {
                Text("\(i + 1)").font(.system(size: 13, weight: .bold)).foregroundStyle(.white)
                  .frame(width: 26, height: 26)
                  .background(Circle().fill(doneSteps.contains(i) ? AnyShapeStyle(Color.green.opacity(0.8)) : AnyShapeStyle(Midnight.selectedFill)))
                Text(s).font(.system(size: 15)).foregroundStyle(p.onBackground.opacity(doneSteps.contains(i) ? 0.5 : 1))
                  .strikethrough(doneSteps.contains(i)).multilineTextAlignment(.leading)
                Spacer(minLength: 0)
              }
              .contentShape(Rectangle())
            }.buttonStyle(.plain)
          }
        }

        // Not
        block(tr("Notum", "My note"), trailing: nil) {
          TextField(tr("Ör. tuzu azalttım, 5 dk fazla pişirdim…", "e.g. less salt, cooked 5 min longer…"), text: $note, axis: .vertical)
            .lineLimit(2...6).padding(12)
            .background(RoundedRectangle(cornerRadius: 12).fill(Midnight.well))
            .onChange(of: note) { RecipeStore.setNote($0, for: recipe.id) }
        }

        // Eylemler
        HStack(spacing: 10) {
          Button {
            RecipeStore.markCooked(recipe.id)
            UINotificationFeedbackGenerator().notificationOccurred(.success)
            cookedFlash = true
          } label: {
            Label(cookedFlash ? tr("Kaydedildi", "Saved") : tr("Pişirdim", "I cooked this"), systemImage: cookedFlash ? "checkmark" : "fork.knife")
              .font(.system(size: 15, weight: .bold)).foregroundStyle(.white)
              .frame(maxWidth: .infinity).padding(.vertical, 13)
              .background(Capsule().fill(Midnight.selectedFill))
          }
          .buttonStyle(.plain)
          .accessibilityIdentifier("recipe_cooked")
          ShareLink(item: shareText) {
            Image(systemName: "square.and.arrow.up").font(.system(size: 17, weight: .bold)).foregroundStyle(Midnight.light)
              .frame(width: 50, height: 48).background(Capsule().fill(Midnight.well))
          }
        }
      }
      .padding(16)
    }
    .screen()
    .navigationTitle(recipe.displayName)
    .navigationBarTitleDisplayMode(.inline)
    .toolbar {
      ToolbarItem(placement: .primaryAction) {
        Button { RecipeStore.toggleFavorite(recipe.id) } label: {
          Image(systemName: fav ? "heart.fill" : "heart").foregroundStyle(fav ? Color(hex: 0xF06BA8) : Midnight.light)
        }
        .accessibilityLabel(Text(fav ? tr("Favorilerden çıkar", "Remove favorite") : tr("Favorilere ekle", "Add to favorites")))
        .accessibilityIdentifier("recipe_favorite")
      }
    }
    .onAppear { note = RecipeStore.note(recipe.id) }
  }

  private var shareText: String {
    let scale = Double(servings) / Double(max(1, recipe.servings))
    var s = "🍽️ \(recipe.displayName) (\(tr("\(servings) kişilik", "\(servings) servings")))\n\n"
    s += tr("Malzemeler", "Ingredients") + ":\n" + recipe.ingredients.map { "• " + $0.text(scale: scale) }.joined(separator: "\n")
    s += "\n\n" + tr("Hazırlanışı", "Method") + ":\n" + recipe.steps.enumerated().map { "\($0.offset + 1). \($0.element)" }.joined(separator: "\n")
    return s + "\n\nEzan & Vakit"
  }

  private func toggle(_ set: inout Set<Int>, _ i: Int) {
    if set.contains(i) { set.remove(i) } else { set.insert(i) }
    UIImpactFeedbackGenerator(style: .light).impactOccurred()
  }

  private func block<C: View>(_ title: String, trailing: String?, @ViewBuilder _ content: () -> C) -> some View {
    VStack(alignment: .leading, spacing: 10) {
      HStack {
        Text(title).font(.system(size: 17, weight: .bold))
        Spacer()
        if let t = trailing { Text(t).font(.system(size: 13, weight: .semibold).monospacedDigit()).foregroundStyle(p.onSurfaceVariant) }
      }
      content()
    }
    .padding(16).frame(maxWidth: .infinity, alignment: .leading).card()
  }

  private func checkLine(on: Bool, text: String) -> some View {
    HStack(alignment: .top, spacing: 10) {
      Image(systemName: on ? "checkmark.circle.fill" : "circle").font(.system(size: 20, weight: .semibold))
        .foregroundStyle(on ? Midnight.accent : p.onSurfaceVariant)
      Text(text).font(.system(size: 15)).foregroundStyle(p.onBackground.opacity(on ? 0.55 : 1)).multilineTextAlignment(.leading)
      Spacer(minLength: 0)
    }
    .contentShape(Rectangle())
  }
}

/// Bilinmeyen id için güvenli ekran.
struct RecipeRouteView: View {
  let id: String
  var body: some View {
    if let r = RecipeBook.recipe(id) { RecipeDetailView(recipe: r) }
    else { Text(tr("Tarif bulunamadı", "Recipe not found")).screen() }
  }
}

// MARK: - Beslenme tercihleri

struct DietSettingsSheet: View {
  @Environment(\.dismiss) private var dismiss
  @State private var excluded = MenuPlanner.excluded

  var body: some View {
    NavigationStack {
      Form {
        Section {
          ForEach(DietTag.allCases) { t in
            Toggle(isOn: Binding(get: { !excluded.contains(t) }, set: { on in
              if on { excluded.remove(t) } else { excluded.insert(t) }
              MenuPlanner.setExcluded(excluded)
            })) { Text("\(t.emoji) \(t.title)") }
          }
        } header: {
          Text(tr("Menüde yer alsın", "Include in menus"))
        } footer: {
          Text(tr("Kapattığınız malzemeleri içeren yemekler günlük iftar menüsünde benzer bir tarifle değiştirilir. Tercihler yalnız bu cihazda saklanır.",
                  "Dishes with ingredients you turn off are replaced with a similar recipe in the daily iftar menu. Preferences stay on this device."))
        }
        .midnightRows()
      }
      .scrollContentBackground(.hidden)
      .background(MidnightBackdrop())
      .navigationTitle(tr("Beslenme Tercihleri", "Diet Preferences"))
      .navigationBarTitleDisplayMode(.inline)
      .toolbar { ToolbarItem(placement: .confirmationAction) { Button(tr("Tamam", "Done")) { dismiss() } } }
    }
  }
}

// MARK: - Menüde yemek değiştir

struct DishSwap: Identifiable { let course: Course; var id: String { course.rawValue } }

struct MenuSwapSheet: View {
  @Environment(\.palette) var p
  @Environment(\.dismiss) private var dismiss
  let course: Course
  let day: Int
  let dateKey: String
  let current: MenuPlanner.Dish?

  var body: some View {
    NavigationStack {
      List {
        if current?.custom == true {
          Section {
            Button {
              MenuPlanner.setOverride(nil, course: course, on: dateKey); dismiss()
            } label: {
              Label(tr("Önerilen menüye dön", "Back to suggested menu"), systemImage: "arrow.uturn.backward")
            }
          }
          .midnightRows()
        }
        Section {
          ForEach(MenuPlanner.alternatives(course, day: day, excluding: current?.recipe?.id)) { r in
            Button {
              MenuPlanner.setOverride(r.id, course: course, on: dateKey)
              UIImpactFeedbackGenerator(style: .light).impactOccurred()
              dismiss()
            } label: {
              HStack(spacing: 12) {
                RecipeIcon(course: r.course, tags: r.dietTags, size: 36)
                VStack(alignment: .leading, spacing: 2) {
                  Text(r.displayName).font(.system(size: 15, weight: .semibold)).foregroundStyle(p.onBackground)
                  Text(tr("\(r.minutes) dk", "\(r.minutes) min")).font(.system(size: 12)).foregroundStyle(p.onSurfaceVariant)
                }
                Spacer()
                if RecipeStore.isFavorite(r.id) { Image(systemName: "heart.fill").foregroundStyle(Color(hex: 0xF06BA8)) }
              }
            }
          }
        } footer: {
          Text(tr("Yalnız beslenme tercihlerinize uyan tarifler listelenir.", "Only recipes matching your diet preferences are listed."))
        }
        .midnightRows()
      }
      .scrollContentBackground(.hidden)
      .background(MidnightBackdrop())
      .navigationTitle(course.title)
      .navigationBarTitleDisplayMode(.inline)
      .toolbar { ToolbarItem(placement: .cancellationAction) { Button(tr("Vazgeç", "Cancel")) { dismiss() } } }
    }
  }
}

// MARK: - Gün detayında iftar menüsü (değiştirilebilir, tariflere bağlı)

struct IftarMenuEditor: View {
  @Environment(\.palette) var p
  @EnvironmentObject var store: AppData
  let day: Int
  let dateKey: String
  @State private var swap: DishSwap?

  var body: some View {
    let _ = store.dailyLogVersion
    let dishes = MenuPlanner.iftar(day: day, key: dateKey)
    VStack(spacing: 8) {
      ForEach(dishes, id: \.course) { d in
        HStack(spacing: 10) {
          Group {
            if let r = d.recipe {
              NavigationLink(value: Route.recipe(id: r.id)) { label(d) }
            } else {
              label(d)
            }
          }
          .buttonStyle(.plain)
          Button { swap = DishSwap(course: d.course) } label: {
            Image(systemName: "arrow.triangle.2.circlepath").font(.system(size: 14, weight: .bold)).foregroundStyle(Midnight.light)
              .frame(width: 36, height: 36).background(Circle().fill(Midnight.well))
          }
          .buttonStyle(.plain)
          .accessibilityLabel(Text(tr("Değiştir", "Swap")))
          .accessibilityIdentifier("menu_swap_\(d.course.rawValue)")
        }
      }
      if dishes.contains(where: \.adapted) {
        Text(tr("✱ Beslenme tercihinize göre uyarlandı.", "✱ Adapted to your diet preferences."))
          .font(.system(size: 11)).foregroundStyle(p.onSurfaceVariant).frame(maxWidth: .infinity, alignment: .leading)
      }
    }
    .sheet(item: $swap) { s in
      MenuSwapSheet(course: s.course, day: day, dateKey: dateKey, current: dishes.first { $0.course == s.course })
        .presentationDetents([.medium, .large])
    }
  }

  private func label(_ d: MenuPlanner.Dish) -> some View {
    HStack(spacing: 12) {
      RecipeIcon(course: d.course, tags: d.recipe?.dietTags ?? RecipeBook.inferTags(d.original), size: 38)
      VStack(alignment: .leading, spacing: 2) {
        Text(d.course.title.uppercased(with: Locale(identifier: "tr_TR"))).font(.system(size: 10, weight: .bold)).tracking(1).foregroundStyle(Midnight.light)
        Text(d.name + (d.adapted ? " ✱" : "") + (d.custom ? " •" : "")).font(.system(size: 14, weight: .semibold)).foregroundStyle(p.onBackground)
          .multilineTextAlignment(.leading)
      }
      Spacer(minLength: 4)
      if d.recipe != nil {
        Text(tr("Tarif", "Recipe")).font(.system(size: 11, weight: .bold)).foregroundStyle(Midnight.light)
          .padding(.horizontal, 8).padding(.vertical, 4).background(Capsule().stroke(Midnight.light.opacity(0.6)))
      }
    }
    .contentShape(Rectangle())
  }
}
