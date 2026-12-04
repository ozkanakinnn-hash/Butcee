import SwiftUI
import AVFoundation

/// Kısa sesler (iftar topu, ezan önizleme).
enum SoundPlayer {
  private static var player: AVAudioPlayer?
  static func play(_ name: String) {
    guard let url = Bundle.main.url(forResource: name, withExtension: "caf") else { return }
    try? AVAudioSession.sharedInstance().setCategory(.playback, options: .mixWithOthers)
    player = try? AVAudioPlayer(contentsOf: url)
    player?.play()
  }
  static func stop() { player?.stop() }
}

// MARK: - Renkli süsler (Ramazan / bayram)

/// Süs renkleri: Ramazan'da geleneksel fener renkleri (yakut, zümrüt, kehribar, turkuaz, mor),
/// bayramda şeker renkleri. Gece mavisi zeminde parlak durur.
enum FestiveColors {
  static let ramadan: [Color] = [Color(hex: 0xE0475B), Color(hex: 0x2BB673), Color(hex: 0xF5B841), Color(hex: 0x2EC4D6), Color(hex: 0x8E6CEF)]
  static let bayram: [Color] = [Color(hex: 0xFF7EB6), Color(hex: 0xFFD166), Color(hex: 0x5EEAD4), Color(hex: 0x55C8FF), Color(hex: 0xB794F6), Color(hex: 0xFF9F5A)]
  static let gold = Color(hex: 0xF5C451)
  static let warmLight = Color(hex: 0xFFE7A3)
  /// Bayram kartı başlığı: koyu modda sıcak ışık → pembe, açık modda koyu altın → koyu pembe (beyaz kartta okunur).
  /// Hilal-yıldız: açık modda koyu altın (beyaz kartta görünür).
  static let moonTop = Color.adaptive(dark: 0xFFE7A3, light: 0xE0A526)
  static let moonBottom = Color.adaptive(dark: 0xF5C451, light: 0xA86F0C)
  static let titleA = Color.adaptive(dark: 0xFFE7A3, light: 0x9A6400)
  static let titleB = Color.adaptive(dark: 0xFFB8D9, light: 0xB3245F)

  /// Açık ton (fener gövdesinin ışıklı üst kısmı için).
  static func light(_ c: Color) -> Color { c.opacity(0.55) }
}

/// İp üzerinde renkli ampuller (sarkık eğri boyunca).
struct BulbString: View {
  var colors: [Color] = FestiveColors.ramadan
  var count = 18
  var sag: CGFloat = 0.5
  var body: some View {
    Canvas { ctx, size in
      let w = size.width, h = size.height
      let y0 = h * 0.2
      func pt(_ t: CGFloat) -> CGPoint { CGPoint(x: w * t, y: y0 + (1 - pow(2 * t - 1, 2)) * h * sag) }
      var rope = Path(); rope.move(to: pt(0))
      for i in 1...40 { rope.addLine(to: pt(CGFloat(i) / 40)) }
      ctx.stroke(rope, with: .color(FestiveColors.gold.opacity(0.55)), lineWidth: 1)
      for i in 0..<count {
        let t = (CGFloat(i) + 0.5) / CGFloat(count)
        let c = pt(t), col = colors[i % colors.count]
        ctx.fill(Path(ellipseIn: CGRect(x: c.x - 7, y: c.y - 3, width: 14, height: 14)), with: .color(col.opacity(0.22)))
        ctx.fill(Path(ellipseIn: CGRect(x: c.x - 3.2, y: c.y + 1, width: 6.4, height: 7.5)), with: .color(col))
        ctx.fill(Path(ellipseIn: CGRect(x: c.x - 1.3, y: c.y + 2.2, width: 2, height: 2.6)), with: .color(Color.white.opacity(0.75)))
      }
    }
    .allowsHitTesting(false)
  }
}

/// Fener dizisi: renkli Osmanlı fenerleri + aralarda renkli ampuller.
struct RamadanLanternGarland: View {
  var colors: [Color] = FestiveColors.ramadan
  var body: some View {
    Canvas { ctx, size in
      let w = size.width, h = size.height
      var rnd = SeededRandom(seed: 11)
      for _ in 0..<22 {
        let x = rnd.next() * w, y = rnd.next() * h * 0.9
        ctx.fill(Path(ellipseIn: CGRect(x: x, y: y, width: 2, height: 2)), with: .color(Color.white.opacity(0.25 + rnd.next() * 0.4)))
      }
      func ropeY(_ t: CGFloat) -> CGFloat { h * 0.12 + (1 - pow(2 * t - 1, 2)) * h * 0.15 }
      var rope = Path(); rope.move(to: CGPoint(x: 0, y: ropeY(0)))
      for i in 1...40 { let t = CGFloat(i) / 40; rope.addLine(to: CGPoint(x: w * t, y: ropeY(t))) }
      ctx.stroke(rope, with: .color(FestiveColors.gold.opacity(0.7)), lineWidth: 1)
      // ip üzerindeki küçük ampuller
      for i in 0..<16 {
        let t = (CGFloat(i) + 0.5) / 16, x = w * t, y = ropeY(t)
        let col = colors[(i + 2) % colors.count]
        ctx.fill(Path(ellipseIn: CGRect(x: x - 5, y: y - 4, width: 10, height: 10)), with: .color(col.opacity(0.25)))
        ctx.fill(Path(ellipseIn: CGRect(x: x - 2, y: y - 1, width: 4, height: 4)), with: .color(col))
      }
      let xs: [CGFloat] = [0.12, 0.31, 0.5, 0.69, 0.88]
      for (i, fx) in xs.enumerated() {
        let x = w * fx, top0 = ropeY(fx)
        let col = colors[i % colors.count]
        let chain: CGFloat = i == 2 ? 18 : (i % 2 == 0 ? 6 : 12)
        let s: CGFloat = i == 2 ? 1.15 : 0.95
        var c = Path(); c.move(to: CGPoint(x: x, y: top0)); c.addLine(to: CGPoint(x: x, y: top0 + chain))
        ctx.stroke(c, with: .color(FestiveColors.gold.opacity(0.85)), lineWidth: 1)
        let top = top0 + chain
        let lw = 12 * s, lh = 22 * s
        // renkli ışıma
        ctx.fill(Path(ellipseIn: CGRect(x: x - lw * 1.5, y: top - 6, width: lw * 3, height: lh * 1.7)), with: .radialGradient(Gradient(colors: [col.opacity(0.45), col.opacity(0)]), center: CGPoint(x: x, y: top + lh * 0.6), startRadius: 0, endRadius: lw * 1.6))
        // altın başlık, renkli cam gövde, altın taban
        ctx.fill(Path(CGRect(x: x - lw * 0.35, y: top, width: lw * 0.7, height: 3 * s)), with: .color(FestiveColors.gold))
        let body = Path(roundedRect: CGRect(x: x - lw / 2, y: top + 3 * s, width: lw, height: lh), cornerRadius: lw / 2)
        ctx.fill(body, with: .linearGradient(Gradient(colors: [FestiveColors.warmLight, col, col.opacity(0.85)]), startPoint: CGPoint(x: x, y: top), endPoint: CGPoint(x: x, y: top + lh)))
        ctx.stroke(body, with: .color(FestiveColors.gold), lineWidth: 1)
        // gövde üzerindeki dikey altın çizgiler (fener kafesi)
        var ribs = Path()
        ribs.move(to: CGPoint(x: x, y: top + 4 * s)); ribs.addLine(to: CGPoint(x: x, y: top + 2 * s + lh))
        ctx.stroke(ribs, with: .color(FestiveColors.gold.opacity(0.55)), lineWidth: 0.7)
        ctx.fill(Path(CGRect(x: x - lw * 0.3, y: top + 3 * s + lh, width: lw * 0.6, height: 3 * s)), with: .color(FestiveColors.gold))
        ctx.fill(Path(ellipseIn: CGRect(x: x - 1.5, y: top + 6 * s + lh, width: 3, height: 3)), with: .color(FestiveColors.gold))
      }
    }
    .frame(height: 64)
    .allowsHitTesting(false)
  }
}

struct SeededRandom {
  var state: UInt64
  init(seed: UInt64) { state = seed &* 6364136223846793005 &+ 1442695040888963407 }
  mutating func next() -> CGFloat {
    state = state &* 6364136223846793005 &+ 1442695040888963407
    return CGFloat((state >> 33) % 10000) / 10000
  }
}

struct RamadanDayBadge: View {
  @Environment(\.palette) var p
  let day: Int
  var body: some View {
    Text(L10n.isEnglish ? "🌙 Day \(day) of Ramadan" : "🌙 Ramazan'ın \(day). günü")
      .font(.system(size: 15, weight: .bold)).foregroundStyle(p.onPrimary)
      .padding(.horizontal, 16).padding(.vertical, 9)
      .background(Capsule().fill(p.primary))
      .frame(maxWidth: .infinity, alignment: .leading)
  }
}

struct RamadanMahyaBar: View {
  @Environment(\.palette) var p
  let day: Int
  var totalDays = 30

  var text: String {
    let en = L10n.isEnglish
    if day <= 3 { return en ? "WELCOME, O MONTH OF RAMADAN" : "HOŞ GELDİN YA ŞEHR-İ RAMAZAN" }
    if day >= totalDays - 2 { return en ? "FAREWELL, O MONTH OF RAMADAN" : "ELVEDA YA ŞEHR-İ RAMAZAN" }
    let list = en ? ["SULTAN OF ELEVEN MONTHS", "RAMADAN IS BLESSING", "FASTING IS PATIENCE", "THE MONTH OF THE QURAN", "SHARE AND BE BLESSED"]
                  : ["ON BİR AYIN SULTANI", "RAMAZAN BEREKETTİR", "ORUÇ SABIRDIR", "KUR'AN AYI RAMAZAN", "PAYLAŞTIKÇA BEREKET"]
    return list[day % list.count]
  }

  var body: some View {
    ZStack {
      RoundedRectangle(cornerRadius: 20)
        .fill(LinearGradient(colors: [Color(hex: 0x0B2449), Color(hex: 0x06152F)], startPoint: .top, endPoint: .bottom))  // mahya her modda gece
      RoundedRectangle(cornerRadius: 20).stroke(FestiveColors.gold.opacity(0.55), lineWidth: 1)
      // minareler arası mahya ipleri: üst ve altta renkli ampuller
      VStack(spacing: 0) {
        BulbString(colors: FestiveColors.ramadan, count: 22, sag: 0.0).frame(height: 12)
        Spacer()
        BulbString(colors: FestiveColors.ramadan.reversed(), count: 22, sag: 0.0).frame(height: 12)
      }.padding(.horizontal, 18).padding(.vertical, 1)
      HStack {
        Capsule().fill(FestiveColors.gold.opacity(0.8)).frame(width: 3)
        Spacer()
        Capsule().fill(FestiveColors.gold.opacity(0.8)).frame(width: 3)
      }.padding(.horizontal, 10).padding(.vertical, 6)
      Text(text)
        .font(.system(size: 16, weight: .heavy)).tracking(3)
        .foregroundStyle(FestiveColors.warmLight)
        .shadow(color: FestiveColors.gold.opacity(0.9), radius: 6)
        .shadow(color: Color(hex: 0xFF9F5A).opacity(0.5), radius: 12)
        .lineLimit(1).minimumScaleFactor(0.6).padding(.horizontal, 26)
    }
    .frame(height: 56)
  }
}

/// İftar sayacının köşesinde soluk hilal (yazıları örtmez).
struct CrescentWatermark: View {
  @Environment(\.palette) var p
  var body: some View {
    Canvas { ctx, size in
      let r = min(size.width, size.height) * 0.42
      let c = CGPoint(x: size.width - r * 0.55, y: size.height - r * 0.55)
      ctx.fillCrescent(center: c, radius: r, innerOffset: CGSize(width: r * 0.42, height: -r * 0.24), innerRadius: r * 0.86,
                       with: .color(p.primary.opacity(0.08)))
    }
    .allowsHitTesting(false)
  }
}

// MARK: - Oruç ilerleme çubuğu

private let fastingQuotes: [(Bi, String)] = [
  (Bi(tr: "Oruç bir kalkandır.", en: "Fasting is a shield."), "Buhârî, Savm 2"),
  (Bi(tr: "Oruçlu için iki sevinç vardır: iftar ettiği an ve Rabbine kavuştuğu an.", en: "The fasting person has two joys: when he breaks his fast and when he meets his Lord."), "Buhârî, Savm 9"),
  (Bi(tr: "Cennette Reyyân denilen bir kapı vardır; oradan yalnızca oruçlular girer.", en: "In Paradise there is a gate called Rayyan; only those who fast enter through it."), "Buhârî, Savm 4"),
  (Bi(tr: "Oruç sizden öncekilere farz kılındığı gibi size de farz kılındı; umulur ki korunursunuz.", en: "Fasting is prescribed for you as it was for those before you, so that you may be mindful of God."), "Bakara, 2/183"),
  (Bi(tr: "Oruçlunun ağız kokusu Allah katında misk kokusundan daha hoştur.", en: "The breath of the fasting person is sweeter to God than the scent of musk."), "Buhârî, Savm 2"),
  (Bi(tr: "Kim inanarak ve karşılığını Allah'tan bekleyerek Ramazan orucunu tutarsa geçmiş günahları bağışlanır.", en: "Whoever fasts Ramadan with faith and hope of reward, his past sins are forgiven."), "Buhârî, Îmân 28"),
  (Bi(tr: "Sabredenlere mükâfatları hesapsız ödenecektir.", en: "Those who are patient will be given their reward without measure."), "Zümer, 39/10"),
  (Bi(tr: "Allah size kolaylık diler, zorluk dilemez.", en: "God wants ease for you, not hardship."), "Bakara, 2/185"),
  (Bi(tr: "Kullarım sana beni sorduklarında, bilsinler ki ben onlara çok yakınım.", en: "When My servants ask you about Me, I am indeed near."), "Bakara, 2/186"),
  (Bi(tr: "Şüphesiz zorlukla beraber bir kolaylık vardır.", en: "Indeed, with hardship comes ease."), "İnşirâh, 94/6"),
  (Bi(tr: "Kim bir oruçluya iftar ettirirse, onun sevabı kadar sevap kazanır.", en: "Whoever gives iftar to a fasting person earns the same reward."), "Tirmizî, Savm 82"),
]

struct FastingProgressCard: View {
  @Environment(\.palette) var p
  let times: PrayerTimes
  let now: Date

  var body: some View {
    let c = DateUtil.cal.dateComponents([.hour, .minute, .second], from: now)
    let nowSec = c.hour! * 3600 + c.minute! * 60 + c.second!
    let start = PrayerTimeUtils.minutes(times.imsak) * 60
    let end = PrayerTimeUtils.minutes(times.aksam) * 60
    if end > start && nowSec >= start && nowSec < end {
      let progress = Double(nowSec - start) / Double(end - start)
      let remain = end - nowSec
      let pct = Int(progress * 100)
      let idx = (DateUtil.dayOfYear(now) * 4 + min(3, Int(progress * 4))) % fastingQuotes.count
      let q = fastingQuotes[idx]
      let en = L10n.isEnglish
      VStack(spacing: 10) {
        HStack {
          Text(en ? "Fast completed: \(pct)%" : "Orucun tamamlanan kısmı: %\(pct)").font(.system(size: 16, weight: .bold))
          Spacer()
          Text((en ? "Iftar in " : "İftara ") + "\(remain / 3600) \(en ? "h" : "sa") \((remain % 3600) / 60) \(en ? "min" : "dk")")
            .font(.system(size: 13, weight: .bold)).foregroundStyle(Midnight.light)
        }
        GeometryReader { g in
          let wd = g.size.width - 30
          ZStack(alignment: .leading) {
            Capsule().fill(p.surfaceVariant).frame(width: wd, height: 12)
            Capsule().fill(LinearGradient(colors: [p.primary.mix(.white, 0.25), p.primary], startPoint: .leading, endPoint: .trailing))
              .frame(width: max(12, wd * progress), height: 12)
            ZStack {
              Circle().fill(p.primary.opacity(0.3)).frame(width: 30, height: 30)
              Image(systemName: "moon.fill").font(.system(size: 14)).foregroundStyle(p.onPrimary)
                .padding(4).background(Circle().fill(p.primary))
            }
            .offset(x: max(0, wd * progress - 15))
            Image(systemName: "lamp.ceiling.fill").font(.system(size: 18)).foregroundStyle(Midnight.bright)
              .offset(x: wd + 6)
          }
          .frame(height: 30)
        }
        .frame(height: 30)
        HStack {
          Text((en ? "Imsak " : "İmsak ") + times.imsak).font(.system(size: 11)).foregroundStyle(p.onSurfaceVariant)
          Spacer()
          Text((en ? "Iftar " : "İftar ") + times.aksam).font(.system(size: 11)).foregroundStyle(p.onSurfaceVariant)
        }
        Text("“\(q.0.text)”").font(.system(size: 14.5, weight: .medium)).multilineTextAlignment(.center).padding(.top, 4)
        Text("— \(q.1)").font(.system(size: 11)).foregroundStyle(p.onSurfaceVariant)
      }
      .padding(16)
      .card(radius: 20)
    }
  }
}

// MARK: - Mihrap kemerli menü kartları (iftar & sahur)

struct MihrabShape: Shape {
  func path(in rect: CGRect) -> Path {
    var path = Path()
    let w = rect.width, h = rect.height, side = w * 0.42
    path.move(to: CGPoint(x: 0, y: h - 24))
    path.addLine(to: CGPoint(x: 0, y: side))
    path.addCurve(to: CGPoint(x: w / 2, y: 0), control1: CGPoint(x: 0, y: side * 0.45), control2: CGPoint(x: w * 0.34, y: side * 0.18))
    path.addCurve(to: CGPoint(x: w, y: side), control1: CGPoint(x: w * 0.66, y: side * 0.18), control2: CGPoint(x: w, y: side * 0.45))
    path.addLine(to: CGPoint(x: w, y: h - 24))
    path.addQuadCurve(to: CGPoint(x: w - 24, y: h), control: CGPoint(x: w, y: h))
    path.addLine(to: CGPoint(x: 24, y: h))
    path.addQuadCurve(to: CGPoint(x: 0, y: h - 24), control: CGPoint(x: 0, y: h))
    path.closeSubpath()
    return path
  }
}

struct MenuMihrabCard: View {
  @Environment(\.palette) var p
  let heading: String      // "İftar" / "Sahur"
  let ramadanDay: Int?
  let courses: [(String, String)]
  let footer: String
  var night = false

  var body: some View {
    let skyTop = p.primary.mix(.black, p.dark ? 0.55 : 0.62)
    let skyBottom = p.primary.mix(.black, p.dark ? 0.78 : 0.82)
    let gold = p.dark ? p.primary : p.primary.mix(.white, 0.45)
    let ink = Color(hex: 0xF4F8FF)   // sahne her modda gece: yazı açık renk kalır
    VStack(spacing: 0) {
      ZStack {
        Circle().fill(skyBottom.opacity(0.6)).frame(width: 124, height: 124)
        Circle().stroke(gold.opacity(0.8), lineWidth: 1).frame(width: 124, height: 124)
        Circle().stroke(gold.opacity(0.45), lineWidth: 0.5).frame(width: 112, height: 112)
        VStack(spacing: 0) {
          Text(t("Günün")).font(.system(size: 11, weight: .semibold)).tracking(2).foregroundStyle(gold)
          Text(heading).font(.custom("Snell Roundhand", size: 32).bold()).foregroundStyle(ink)
          Text(t("Menü Önerisi") + (ramadanDay.map { L10n.isEnglish ? " • Day \($0)" : " • \($0). Gün" } ?? ""))
            .font(.system(size: 10)).foregroundStyle(ink.opacity(0.72))
        }
      }
      .padding(.top, 34)
      Spacer().frame(height: 16)
      ForEach(courses.indices, id: \.self) { i in
        VStack(spacing: 2) {
          Text(courses[i].0).font(.system(size: 11, weight: .bold)).italic().tracking(1.5).foregroundStyle(gold)
          Text(courses[i].1).font(.system(size: 17, design: .serif)).italic().foregroundStyle(ink).multilineTextAlignment(.center)
        }.padding(.vertical, 6)
      }
      Text(footer).font(.system(size: 11)).foregroundStyle(ink.opacity(0.72)).multilineTextAlignment(.center)
        .padding(.horizontal, 10).padding(.vertical, 6)
        .background(RoundedRectangle(cornerRadius: 10).fill(Color.white.opacity(0.06)))
        .padding(.top, 8).padding(.bottom, 20).padding(.horizontal, 22)
    }
    .frame(maxWidth: .infinity)
    .background(
      ZStack {
        LinearGradient(colors: [skyTop, skyBottom], startPoint: .top, endPoint: .bottom)
        Canvas { ctx, size in
          var rnd = SeededRandom(seed: 27)
          for _ in 0..<38 {
            let x = rnd.next() * size.width, y = rnd.next() * size.height * 0.55, r = 0.8 + rnd.next() * 1.8
            ctx.fill(Path(ellipseIn: CGRect(x: x, y: y, width: r, height: r)), with: .color(ink.opacity(0.25 + rnd.next() * 0.5)))
          }
          let c = CGPoint(x: size.width * 0.84, y: size.width * 0.36), r = size.width * 0.055
          ctx.fill(Path(ellipseIn: CGRect(x: c.x - r * 2.2, y: c.y - r * 2.2, width: r * 4.4, height: r * 4.4)), with: .color(gold.opacity(0.18)))
          ctx.fillCrescent(center: c, radius: r, innerOffset: CGSize(width: r * 0.42, height: -r * 0.18), innerRadius: r * 0.86, with: .color(gold))
        }
      }
    )
    .clipShape(MihrabShape())
    .overlay(MihrabShape().stroke(gold.opacity(0.7), lineWidth: 1.5))
    .shadow(color: .black.opacity(0.25), radius: 6, y: 3)
    .padding(.horizontal, 16)
  }
}

struct IftarMenuCard: View {
  @EnvironmentObject var store: AppData
  let ramadanDay: Int?
  var body: some View {
    let _ = store.dailyLogVersion
    let dishes = MenuPlanner.iftar(day: ramadanDay ?? DateUtil.dayOfYear(AppClock.now()), key: DateUtil.dateKey(AppClock.now()))
    let labels = [t("ÇORBA"), t("ANA YEMEK"), t("YAN YEMEK & SALATA"), t("TATLI")]
    MenuMihrabCard(heading: L10n.isEnglish ? "Iftar" : "İftar", ramadanDay: ramadanDay,
                   courses: dishes.enumerated().map { (labels[min($0.offset, labels.count - 1)], $0.element.name) },
                   footer: t("Orucunuzu hurma veya suyla açın • Afiyet olsun"))
  }
}

struct SahurMenuCard: View {
  let ramadanDay: Int?
  let imsak: String
  var body: some View {
    let m = AppContent.shared.sahurMenu(day: ramadanDay ?? DateUtil.dayOfYear(Date()))
    MenuMihrabCard(heading: t("Sahur"), ramadanDay: ramadanDay,
                   courses: [(t("SICAK BAŞLANGIÇ"), m.warm.text), (t("PROTEİN"), m.protein.text), (t("TAM TAHIL & SEBZE"), m.grain.text), (t("İÇECEK & MEYVE"), m.drink.text)],
                   footer: (L10n.isEnglish ? "Finish before imsak (\(imsak))" : "İmsaktan (\(imsak)) önce bitirin") + " • " + t("Bol su için, tuzludan kaçının"),
                   night: true)
  }
}
