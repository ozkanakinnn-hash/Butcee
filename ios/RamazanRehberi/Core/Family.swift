import Foundation

// MARK: - Aile ve çocuk (tek cihaz; hesap, sunucu, paylaşım yok — veri telefondan çıkmaz)

struct FamilyMember: Codable, Identifiable, Hashable {
  var id: String
  var name: String
  var emoji: String
  var isChild: Bool
}

struct FamilyGoal: Codable, Identifiable, Hashable {
  var id: String
  var title: String
  var emoji: String
}

struct KidBadge: Identifiable {
  let stars: Int
  let emoji: String
  let title: String
  var id: Int { stars }
}

enum Family {
  static let membersKey = "family_members_v1"
  static let goalsKey = "family_goals_v1"
  static let progressKey = "family_progress_v1"   // [dateKey: [memberId: [goalId]]]
  static let starsKey = "kids_stars_v1"           // [memberId: [dateKey]]
  static var d: UserDefaults { .standard }

  // Üyeler
  static var members: [FamilyMember] {
    guard let data = d.data(forKey: membersKey), let l = try? JSONDecoder().decode([FamilyMember].self, from: data) else { return [] }
    return l
  }
  static var children: [FamilyMember] { members.filter(\.isChild) }

  static func saveMembers(_ l: [FamilyMember]) {
    if let data = try? JSONEncoder().encode(l) { d.set(data, forKey: membersKey) }
    changed()
  }
  static func addMember(name: String, emoji: String, isChild: Bool) {
    let n = name.trimmingCharacters(in: .whitespacesAndNewlines)
    guard !n.isEmpty else { return }
    saveMembers(members + [FamilyMember(id: UUID().uuidString, name: String(n.prefix(24)), emoji: emoji, isChild: isChild)])
  }
  /// Üyeyi listeden kaldırır; geçmiş işaretleri silinmez (yeniden eklenirse veri kaybı olmaz diye ayrı tutulur).
  static func removeMember(_ id: String) { saveMembers(members.filter { $0.id != id }) }

  // Aile hedefleri
  static var presetGoals: [FamilyGoal] {
    let en = L10n.isEnglish
    return [
      FamilyGoal(id: "iftar", title: en ? "Iftar together" : "Birlikte iftar", emoji: "🍽️"),
      FamilyGoal(id: "namaz", title: en ? "Pray together" : "Birlikte namaz", emoji: "🕌"),
      FamilyGoal(id: "okuma", title: en ? "Read / talk together" : "Ailece okuma & sohbet", emoji: "📖"),
      FamilyGoal(id: "iyilik", title: en ? "A good deed" : "Bir iyilik", emoji: "🌱"),
    ]
  }
  static var goals: [FamilyGoal] {
    guard let data = d.data(forKey: goalsKey), let l = try? JSONDecoder().decode([FamilyGoal].self, from: data) else { return presetGoals }
    return l
  }
  static func saveGoals(_ l: [FamilyGoal]) {
    if let data = try? JSONEncoder().encode(l) { d.set(data, forKey: goalsKey) }
    changed()
  }

  private static var progressMap: [String: [String: [String]]] {
    (d.dictionary(forKey: progressKey) as? [String: [String: [String]]]) ?? [:]
  }
  static func done(_ goal: String, member: String, on key: String) -> Bool {
    progressMap[key]?[member]?.contains(goal) ?? false
  }
  static func toggle(_ goal: String, member: String, on key: String) {
    var m = progressMap
    var day = m[key] ?? [:]
    var list = day[member] ?? []
    if let i = list.firstIndex(of: goal) { list.remove(at: i) } else { list.append(goal) }
    day[member] = list.isEmpty ? nil : list
    m[key] = day.isEmpty ? nil : day
    d.set(m, forKey: progressKey)
    changed()
  }
  /// O gün işaretlenen / toplam (üye × hedef).
  static func dayProgress(on key: String) -> (done: Int, total: Int) {
    let ms = members, gs = goals
    let n = ms.reduce(0) { acc, m in acc + gs.filter { g in Family.done(g.id, member: m.id, on: key) }.count }
    return (n, ms.count * gs.count)
  }

  // Çocuk etkinlikleri ve yıldızlar
  private static var starMap: [String: [String]] { (d.dictionary(forKey: starsKey) as? [String: [String]]) ?? [:] }
  static func stars(_ member: String) -> Int { starMap[member]?.count ?? 0 }
  static func hasStar(_ member: String, on key: String) -> Bool { starMap[member]?.contains(key) ?? false }
  static func toggleStar(_ member: String, on key: String) {
    var m = starMap
    var l = m[member] ?? []
    if let i = l.firstIndex(of: key) { l.remove(at: i) } else { l.append(key) }
    m[member] = l.isEmpty ? nil : l
    d.set(m, forKey: starsKey)
    changed()
  }

  static var badges: [KidBadge] {
    let en = L10n.isEnglish
    return [
      KidBadge(stars: 5, emoji: "⭐️", title: en ? "Little Star" : "Yıldız Çırak"),
      KidBadge(stars: 10, emoji: "🌙", title: en ? "Crescent" : "Hilal"),
      KidBadge(stars: 15, emoji: "🏮", title: en ? "Lantern" : "Fener"),
      KidBadge(stars: 20, emoji: "✨", title: en ? "Mahya Lights" : "Mahya"),
      KidBadge(stars: 30, emoji: "🏆", title: en ? "Ramadan Star" : "Ramazan Yıldızı"),
    ]
  }

  /// 30 günlük çocuk etkinlikleri (dinî bilgi iddiası içermeyen, aileyle yapılacak basit iyilikler).
  static func activity(day: Int) -> (emoji: String, text: String) {
    let l = L10n.isEnglish ? kidsEN : kidsTR
    return l[((day - 1) % l.count + l.count) % l.count]
  }

  static let kidsTR: [(String, String)] = [
    ("☀️", "Sahura kalkan ailene güler yüzle 'Hayırlı sahurlar' de."),
    ("🍽️", "İftar sofrasını kurmaya yardım et."),
    ("💌", "Bir arkadaşına ya da öğretmenine teşekkür et."),
    ("🧸", "Odanı topla, oyuncaklarını yerine koy."),
    ("👵", "Büyüklerine bugün nasıl olduklarını sor."),
    ("🌴", "İftarda hurmanı ailenle paylaş."),
    ("🎨", "Ramazan için bir resim çiz."),
    ("🤲", "Ailenle birlikte kısa bir dua öğren."),
    ("🪴", "Evdeki çiçekleri sula."),
    ("🥘", "Ailenle birlikte bir komşuya iftarlık götür."),
    ("😊", "Bugün hiç şikâyet etmeden gününü geçir."),
    ("🪙", "Kumbarana ihtiyaç sahipleri için bir bozuk para at."),
    ("📚", "Bir kitap oku ya da birinden dinle."),
    ("🤝", "Kardeşine ya da arkadaşına oyuncağını ödünç ver."),
    ("🤗", "Ailene sarıl ve onları sevdiğini söyle."),
    ("💧", "İftardan sonra ailene su içmeyi hatırlat."),
    ("🧽", "Sofradan tabakları toplamaya yardım et."),
    ("🕌", "Ailenle birlikte namaz kıl."),
    ("💡", "Bugün öğrendiğin güzel bir şeyi ailene anlat."),
    ("✉️", "Dedene, ninene ya da bir akrabana mektup yaz."),
    ("🍞", "İsraf etme: tabağındaki yemeği bitir."),
    ("🐦", "Kuşlar ya da sokak hayvanları için bir kap su koy."),
    ("👋", "Yaşlı bir komşuna selam ver, hâlini sor."),
    ("🏮", "Kağıttan bir Ramazan feneri yap."),
    ("👂", "Ezan okunurken sessizce dinle."),
    ("🎁", "Bayram için bir oyuncağını ya da kıyafetini ihtiyacı olan bir çocukla paylaş."),
    ("✨", "Kadir Gecesi: ailenle birlikte dua et."),
    ("🖍️", "Büyüklerin için bir bayram kartı hazırla."),
    ("👟", "Bayram sabahı için ayakkabılarını temizle."),
    ("🤲", "Bayramda büyüklerinin elini öp, bayramlaş."),
  ]

  static let kidsEN: [(String, String)] = [
    ("☀️", "Greet your family warmly at suhoor."),
    ("🍽️", "Help set the iftar table."),
    ("💌", "Say thank you to a friend or teacher."),
    ("🧸", "Tidy your room and put your toys away."),
    ("👵", "Ask your elders how they are today."),
    ("🌴", "Share your date with your family at iftar."),
    ("🎨", "Draw a picture for Ramadan."),
    ("🤲", "Learn a short prayer with your family."),
    ("🪴", "Water the plants at home."),
    ("🥘", "Take an iftar dish to a neighbor with your family."),
    ("😊", "Spend the whole day without complaining."),
    ("🪙", "Put a coin in your charity box."),
    ("📚", "Read a book or listen to someone read."),
    ("🤝", "Lend your toy to a sibling or friend."),
    ("🤗", "Hug your family and tell them you love them."),
    ("💧", "Remind your family to drink water after iftar."),
    ("🧽", "Help clear the plates from the table."),
    ("🕌", "Pray together with your family."),
    ("💡", "Tell your family something nice you learned today."),
    ("✉️", "Write a letter to a grandparent or relative."),
    ("🍞", "No waste: finish the food on your plate."),
    ("🐦", "Put out a bowl of water for birds or street animals."),
    ("👋", "Greet an elderly neighbor and ask how they are."),
    ("🏮", "Make a paper Ramadan lantern."),
    ("👂", "Listen quietly while the adhan is called."),
    ("🎁", "Share a toy or clothes with a child in need for Eid."),
    ("✨", "Night of Qadr: pray together with your family."),
    ("🖍️", "Make an Eid card for your elders."),
    ("👟", "Clean your shoes for Eid morning."),
    ("🤲", "Greet your elders on Eid and kiss their hands."),
  ]

  #if DEBUG
  /// Ekran görüntüleri için örnek aile (-debug_seed_family YES). Yalnız liste boşsa eklenir.
  static func seedSample(today: Date = AppClock.now()) {
    guard members.isEmpty else { return }
    let l = [FamilyMember(id: "m1", name: "Özkan", emoji: "👨", isChild: false),
             FamilyMember(id: "m2", name: "Ayşe", emoji: "👩", isChild: false),
             FamilyMember(id: "k1", name: "Elif", emoji: "👧", isChild: true),
             FamilyMember(id: "k2", name: "Ömer", emoji: "👦", isChild: true)]
    if let data = try? JSONEncoder().encode(l) { d.set(data, forKey: membersKey) }
    let key = DateUtil.dateKey(today)
    d.set([key: ["m1": ["iftar", "namaz"], "m2": ["iftar"], "k1": ["iftar", "iyilik"]]], forKey: progressKey)
    var stars: [String: [String]] = ["k1": [], "k2": []]
    for i in 1...12 { stars["k1"]!.append(DateUtil.dateKey(DateUtil.addDays(-i, to: today))) }
    for i in [1, 2, 4, 5, 7] { stars["k2"]!.append(DateUtil.dateKey(DateUtil.addDays(-i, to: today))) }
    d.set(stars, forKey: starsKey)
    changed()
  }
  #endif

  private static func changed() {
    if Thread.isMainThread { AppData.shared.dailyLogVersion += 1 }
    else { DispatchQueue.main.async { AppData.shared.dailyLogVersion += 1 } }
  }
}
