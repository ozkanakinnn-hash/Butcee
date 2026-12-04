import Foundation

// MARK: - Tarif verisi (Resources/Data/recipes.json, çevrimdışı)

enum Course: String, Codable, CaseIterable, Identifiable {
  case soup, main, side, dessert
  var id: String { rawValue }
  var title: String {
    let en = L10n.isEnglish
    switch self {
    case .soup: return en ? "Soup" : "Çorba"
    case .main: return en ? "Main dish" : "Ana yemek"
    case .side: return en ? "Side & salad" : "Yan yemek & salata"
    case .dessert: return en ? "Dessert" : "Tatlı"
    }
  }
  var plural: String {
    let en = L10n.isEnglish
    switch self {
    case .soup: return en ? "Soups" : "Çorbalar"
    case .main: return en ? "Main dishes" : "Ana yemekler"
    case .side: return en ? "Sides & salads" : "Yan yemekler & salatalar"
    case .dessert: return en ? "Desserts" : "Tatlılar"
    }
  }
}

/// Diyet tercihleri (kullanıcı kapatırsa o etiketli yemekler önerilmez).
enum DietTag: String, CaseIterable, Identifiable {
  case et, tavuk, balik, sut, yumurta, kuruyemis
  var id: String { rawValue }
  var title: String {
    let en = L10n.isEnglish
    switch self {
    case .et: return en ? "Red meat" : "Kırmızı et"
    case .tavuk: return en ? "Chicken" : "Tavuk"
    case .balik: return en ? "Fish" : "Balık"
    case .sut: return en ? "Dairy" : "Süt ürünleri"
    case .yumurta: return en ? "Egg" : "Yumurta"
    case .kuruyemis: return en ? "Nuts" : "Kuruyemiş"
    }
  }
  var emoji: String {
    switch self {
    case .et: return "🥩"
    case .tavuk: return "🍗"
    case .balik: return "🐟"
    case .sut: return "🥛"
    case .yumurta: return "🥚"
    case .kuruyemis: return "🌰"
    }
  }
}

struct Ingredient: Hashable {
  let amount: Double?
  let unit: String
  let name: String

  init(raw: String) {
    let parts = raw.split(separator: "|", omittingEmptySubsequences: false).map { $0.trimmingCharacters(in: .whitespaces) }
    if parts.count >= 3 {
      amount = Ingredient.parse(parts[0])
      unit = parts[1]
      name = parts[2...].joined(separator: " ")
    } else {
      amount = nil; unit = ""; name = raw.trimmingCharacters(in: .whitespaces)
    }
  }

  static func parse(_ s: String) -> Double? {
    if s.isEmpty { return nil }
    if s.contains("/") {
      let f = s.split(separator: "/").compactMap { Double($0) }
      return f.count == 2 && f[1] != 0 ? f[0] / f[1] : nil
    }
    return Double(s)
  }

  /// Porsiyona göre ölçeklenmiş, okunur miktar ("1 ½ su bardağı").
  func text(scale: Double) -> String {
    guard let a = amount else { return name + (L10n.isEnglish ? " (to taste)" : " (kararınca)") }
    let q = Ingredient.format(a * scale, grams: unit == "gram" || unit == "litre")
    return "\(q) \(unit) \(name)"
  }

  static func format(_ v: Double, grams: Bool) -> String {
    if grams {
      if v >= 50 { return String(Int((v / 10).rounded() * 10)) }
      return v == v.rounded() ? String(Int(v)) : String(format: "%.1f", v).replacingOccurrences(of: ".", with: ",")
    }
    // En yakın çeyreğe yuvarla, kesirleri simgeyle göster
    let q = (v * 4).rounded() / 4
    let whole = Int(q), frac = q - Double(whole)
    let sym: String
    switch frac {
    case 0.25: sym = "¼"
    case 0.5: sym = "½"
    case 0.75: sym = "¾"
    default: sym = ""
    }
    if whole == 0 { return sym.isEmpty ? "¼" : sym }
    return sym.isEmpty ? "\(whole)" : "\(whole) \(sym)"
  }
}

struct Recipe: Identifiable, Hashable, Decodable {
  let id: String
  let name: String
  let course: Course
  let minutes: Int
  let servings: Int
  let tags: [String]
  let aliases: [String]
  let rawIngredients: [String]
  let steps: [String]

  enum CodingKeys: String, CodingKey { case id, name, course, minutes, servings, tags, aliases, steps; case rawIngredients = "ingredients" }

  var ingredients: [Ingredient] { rawIngredients.map(Ingredient.init(raw:)) }
  var dietTags: Set<DietTag> { Set(tags.compactMap(DietTag.init(rawValue:))) }
  var isVegetarian: Bool { dietTags.isDisjoint(with: [.et, .tavuk, .balik]) }
  /// Ekranda görünen ad (İngilizcede çeviri sözlüğünde varsa).
  var displayName: String { L10n.isEnglish ? AppContent.shared.english.dish(name) : name }
}

enum RecipeBook {
  private struct File: Decodable { let recipes: [Recipe] }

  static let all: [Recipe] = {
    guard let url = Bundle.main.url(forResource: "recipes", withExtension: "json"),
          let data = try? Data(contentsOf: url),
          let f = try? JSONDecoder().decode(File.self, from: data) else { return [] }
    return f.recipes
  }()

  private static let byId: [String: Recipe] = Dictionary(uniqueKeysWithValues: all.map { ($0.id, $0) })
  private static let byAlias: [String: Recipe] = {
    var m: [String: Recipe] = [:]
    for r in all { for a in r.aliases + [r.name] { m[norm(a)] = m[norm(a)] ?? r } }
    return m
  }()

  static func recipe(_ id: String) -> Recipe? { byId[id] }
  static func list(_ c: Course) -> [Recipe] { all.filter { $0.course == c } }

  static func norm(_ s: String) -> String {
    s.lowercased(with: Locale(identifier: "tr_TR")).trimmingCharacters(in: .whitespaces)
  }

  /// Menüdeki bir yemek adına karşılık gelen tarif (yalnız tam eşleşme ya da kayıtlı takma ad; yanlış tarif gösterilmez).
  static func match(_ dish: String) -> Recipe? { byAlias[norm(dish)] }

  /// "Cacık & Şehriyeli Pirinç Pilavı" gibi bileşik adları parçalara ayırır.
  static func parts(_ dish: String) -> [String] {
    dish.components(separatedBy: "&").map { $0.trimmingCharacters(in: .whitespaces) }.filter { !$0.isEmpty }
  }

  /// Ada bakarak kaba etiket tahmini (tarifi olmayan menü yemekleri için diyet kontrolü).
  static func inferTags(_ dish: String) -> Set<DietTag> {
    if let r = match(dish) { return r.dietTags }
    let n = norm(dish)
    var t = Set<DietTag>()
    let red = ["köfte", "kebab", "kebap", "kıyma", "kuzu", "etli", "et ", "gerdan", "güveç", "tandır", "ızgara", "sarma", "dolma", "kilis tava", "hünkar", "çeltik"]
    if red.contains(where: n.contains) && !n.contains("zeytinyağlı") { t.insert(.et) }
    if ["tavuk", "piliç", "tavukgöğsü"].contains(where: n.contains) { t.insert(.tavuk) }
    if ["somon", "balık", "levrek", "hamsi"].contains(where: n.contains) { t.insert(.balik) }
    if ["yoğurt", "süt", "krema", "kaşar", "peynir", "cacık", "haydari", "ayran", "muhallebi", "kazandibi", "sütlaç", "güllaç", "trileçe", "magnolia", "cheesecake", "künefe", "beşamel", "beğendi", "lebeniye", "yayla", "tarhana", "kaymak"].contains(where: n.contains) { t.insert(.sut) }
    if ["fıstık", "ceviz", "fındık", "badem", "baklava", "kadayıf", "katmer"].contains(where: n.contains) { t.insert(.kuruyemis) }
    return t
  }
}

// MARK: - Kullanıcı verisi: favori, geçmiş, not (yalnız cihazda, yalnız eklenir)

enum RecipeStore {
  static let favoritesKey = "recipe_favorites_v1"
  static let historyKey = "recipe_history_v1"
  static let notesKey = "recipe_notes_v1"
  static var d: UserDefaults { .standard }

  static var favorites: [String] { d.stringArray(forKey: favoritesKey) ?? [] }
  static func isFavorite(_ id: String) -> Bool { favorites.contains(id) }
  static func toggleFavorite(_ id: String) {
    var f = favorites
    if let i = f.firstIndex(of: id) { f.remove(at: i) } else { f.insert(id, at: 0) }
    d.set(f, forKey: favoritesKey)
    changed()
  }

  /// Pişirme geçmişi: ["id|YYYY-MM-DD"], en yeni başta, en fazla 200 kayıt.
  static var history: [(id: String, key: String)] {
    (d.stringArray(forKey: historyKey) ?? []).compactMap {
      let p = $0.split(separator: "|"); return p.count == 2 ? (String(p[0]), String(p[1])) : nil
    }
  }
  static func markCooked(_ id: String, on key: String = DateUtil.dateKey(AppClock.now())) {
    var h = d.stringArray(forKey: historyKey) ?? []
    let entry = "\(id)|\(key)"
    if h.first == entry { return }
    h.insert(entry, at: 0)
    d.set(Array(h.prefix(200)), forKey: historyKey)
    changed()
  }
  static func cookedCount(_ id: String) -> Int { history.filter { $0.id == id }.count }

  static func note(_ id: String) -> String { (d.dictionary(forKey: notesKey) as? [String: String])?[id] ?? "" }
  static func setNote(_ text: String, for id: String) {
    var m = (d.dictionary(forKey: notesKey) as? [String: String]) ?? [:]
    let t = text.trimmingCharacters(in: .whitespacesAndNewlines)
    m[id] = t.isEmpty ? nil : t
    d.set(m, forKey: notesKey)
  }

  static func changed() {
    if Thread.isMainThread { AppData.shared.dailyLogVersion += 1 }
    else { DispatchQueue.main.async { AppData.shared.dailyLogVersion += 1 } }
  }
}

// MARK: - Menü kişiselleştirme

/// Günün iftar menüsü: varsayılan menü + diyet uyarlaması + kullanıcının o gün için seçtiği değişiklik.
enum MenuPlanner {
  static let excludedKey = "menu_diet_excluded_v1"
  static let overridesKey = "menu_overrides_v1"
  static var d: UserDefaults { .standard }

  struct Dish: Hashable {
    let course: Course
    /// Varsayılan menüdeki ad (Türkçe; bileşik olabilir)
    let original: String
    /// Gösterilecek ad
    let name: String
    /// Tarifi varsa (bileşik adlarda ilk eşleşen)
    let recipe: Recipe?
    /// Kullanıcı değiştirdi
    let custom: Bool
    /// Diyet tercihine göre otomatik değiştirildi
    let adapted: Bool
  }

  static var excluded: Set<DietTag> {
    Set((d.stringArray(forKey: excludedKey) ?? []).compactMap(DietTag.init(rawValue:)))
  }
  static func setExcluded(_ s: Set<DietTag>) {
    d.set(s.map(\.rawValue).sorted(), forKey: excludedKey)
    RecipeStore.changed()
  }

  static func fits(_ tags: Set<DietTag>) -> Bool { tags.isDisjoint(with: excluded) }

  /// O tarihteki değişiklikler: [course: recipeId]
  static func overrides(on key: String) -> [String: String] {
    ((d.dictionary(forKey: overridesKey) as? [String: [String: String]]) ?? [:])[key] ?? [:]
  }
  static func setOverride(_ recipeId: String?, course: Course, on key: String) {
    var m = (d.dictionary(forKey: overridesKey) as? [String: [String: String]]) ?? [:]
    var day = m[key] ?? [:]
    day[course.rawValue] = recipeId
    m[key] = day.isEmpty ? nil : day
    d.set(m, forKey: overridesKey)
    RecipeStore.changed()
  }

  /// Aynı öğün türünde diyete uyan seçenekler (sıra güne göre döner, her gün aynı ilk öneri gelmez).
  static func alternatives(_ c: Course, day: Int, excluding id: String? = nil) -> [Recipe] {
    let list = RecipeBook.list(c).filter { fits($0.dietTags) && $0.id != id }
    guard !list.isEmpty else { return [] }
    let s = ((day - 1) % list.count + list.count) % list.count
    return Array(list[s...] + list[..<s])
  }

  /// Ramazan'ın `day`. günü (tarih anahtarı `key`) için menü.
  static func iftar(day: Int, key: String) -> [Dish] {
    let n = AppContent.shared.iftarMenus.count
    guard n > 0 else { return [] }
    let m = AppContent.shared.iftarMenus[((day - 1) % n + n) % n]
    let base: [(Course, String)] = [(.soup, m.soup), (.main, m.mainDish), (.side, m.sideDish), (.dessert, m.dessert)]
    let ov = overrides(on: key)
    return base.map { c, orig in
      if let id = ov[c.rawValue], let r = RecipeBook.recipe(id) {
        return Dish(course: c, original: orig, name: r.displayName, recipe: r, custom: true, adapted: false)
      }
      let parts = RecipeBook.parts(orig)
      let tags = parts.reduce(into: Set<DietTag>()) { $0.formUnion(RecipeBook.inferTags($1)) }
      if !fits(tags), let alt = alternatives(c, day: day).first {
        return Dish(course: c, original: orig, name: alt.displayName, recipe: alt, custom: false, adapted: true)
      }
      let shown = L10n.isEnglish ? AppContent.shared.english.dish(orig) : orig
      return Dish(course: c, original: orig, name: shown, recipe: parts.lazy.compactMap(RecipeBook.match).first, custom: false, adapted: false)
    }
  }
}
