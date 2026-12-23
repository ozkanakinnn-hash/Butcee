import SwiftUI

extension Color {
  init(hex: UInt32, alpha: Double = 1) {
    self.init(.sRGB, red: Double((hex >> 16) & 0xFF) / 255, green: Double((hex >> 8) & 0xFF) / 255, blue: Double(hex & 0xFF) / 255, opacity: alpha)
  }
  /// İki renk arası karışım (Compose lerp karşılığı).
  func mix(_ other: Color, _ t: Double) -> Color {
    let a = UIColor(self), b = UIColor(other)
    var r1: CGFloat = 0, g1: CGFloat = 0, b1: CGFloat = 0, a1: CGFloat = 0
    var r2: CGFloat = 0, g2: CGFloat = 0, b2: CGFloat = 0, a2: CGFloat = 0
    a.getRed(&r1, green: &g1, blue: &b1, alpha: &a1)
    b.getRed(&r2, green: &g2, blue: &b2, alpha: &a2)
    let k = CGFloat(t)
    return Color(.sRGB, red: Double(r1 + (r2 - r1) * k), green: Double(g1 + (g2 - g1) * k), blue: Double(b1 + (b2 - b1) * k), opacity: Double(a1 + (a2 - a1) * k))
  }
}

extension Color {
  /// Açık / koyu moda göre kendini değiştiren renk (UIKit trait'i ile çözülür; ayar değişince anında güncellenir).
  static func adaptive(dark: UInt32, light: UInt32) -> Color {
    func ui(_ h: UInt32) -> UIColor {
      UIColor(red: CGFloat((h >> 16) & 0xFF) / 255, green: CGFloat((h >> 8) & 0xFF) / 255, blue: CGFloat(h & 0xFF) / 255, alpha: 1)
    }
    let d = ui(dark), l = ui(light)
    return Color(UIColor { $0.userInterfaceStyle == .light ? l : d })
  }
}

/// MIDNIGHT BLUE tasarım sisteminin renkleri (tek kaynak). Koyu: gece mavisi; açık: "gün ışığı" mavisi.
/// Açık modda vurgu metinleri koyulaştırılır (beyaz zeminde okunurluk ≥ 4.5:1).
enum Midnight {
  static let bg = Color.adaptive(dark: 0x06152F, light: 0xEEF4FC)       // Ana arka plan
  static let bg2 = Color.adaptive(dark: 0x081C3B, light: 0xE2ECF9)      // İkincil arka plan
  static let card = Color.adaptive(dark: 0x102D55, light: 0xFFFFFF)     // Kart arka planı
  static let well = Color.adaptive(dark: 0x0B2246, light: 0xE9F1FC)     // Kart içi gömme alanlar
  static let border = Color.adaptive(dark: 0x1B5792, light: 0xC3D6EE)   // Kart kenarlıkları
  static let accent = Color(hex: 0x168BFA)                              // Ana vurgu (dolgu)
  static let light = Color.adaptive(dark: 0x55C8FF, light: 0x0B6FD8)    // Vurgu metni / ikon
  static let bright = Color.adaptive(dark: 0x16B9FF, light: 0x0A84F0)   // Parlak mavi
  static let text = Color.adaptive(dark: 0xF4F8FF, light: 0x0B1E3A)     // Ana metin
  static let text2 = Color.adaptive(dark: 0xA9C4E5, light: 0x4A6385)    // İkincil metin
  static let danger = Color.adaptive(dark: 0xFF8A80, light: 0xD93025)   // Hata / uyarı
  static let shadow = Color(UIColor { $0.userInterfaceStyle == .light ? UIColor(red: 0.12, green: 0.25, blue: 0.45, alpha: 0.12) : UIColor(white: 0, alpha: 0.30) })

  /// Seçili öğe dolgusu: parlak maviden ana vurguya.
  static var selectedFill: LinearGradient {
    LinearGradient(colors: [bright, accent], startPoint: .topLeading, endPoint: .bottomTrailing)
  }
}

/// Uygulama paleti. Eski Saray/İznik/Zümrüt × açık/koyu şemaları kaldırıldı; tüm ekranlar
/// tek MIDNIGHT BLUE paletini kullanır. (Kayıtlı tema tercihleri silinmez, yalnızca görünüm değişir.)
struct Palette {
  let dark: Bool
  let primary: Color
  let onPrimary: Color
  let secondary: Color
  let tertiary: Color
  let background: Color
  let surface: Color
  let surfaceVariant: Color
  let onBackground: Color
  let onSurfaceVariant: Color
  let outline: Color

  static let midnight = Palette(
    dark: true, primary: Midnight.accent, onPrimary: .white, secondary: Midnight.light, tertiary: Midnight.danger,
    background: Midnight.bg, surface: Midnight.card, surfaceVariant: Midnight.well,
    onBackground: Midnight.text, onSurfaceVariant: Midnight.text2, outline: Midnight.border)

  /// Eski çağrılarla uyumluluk: tema ve mod ne olursa olsun Midnight Blue döner.
  static func of(_ theme: AppColorTheme, dark: Bool) -> Palette { midnight }
}

private struct PaletteKey: EnvironmentKey {
  static let defaultValue = Palette.midnight
}

extension EnvironmentValues {
  var palette: Palette {
    get { self[PaletteKey.self] }
    set { self[PaletteKey.self] = newValue }
  }
}

enum AppFont {
  static func amiri(_ size: CGFloat, bold: Bool = false) -> Font { .custom(bold ? "Amiri-Bold" : "Amiri-Regular", size: size) }
  static func playfair(_ size: CGFloat) -> Font { .custom("PlayfairDisplay-Bold", size: size) }
  static func playfairItalic(_ size: CGFloat) -> Font {
    for n in ["PlayfairDisplay-Italic", "PlayfairDisplay-MediumItalic", "PlayfairDisplayItalic-Regular"] where UIFont(name: n, size: size) != nil {
      return .custom(n, size: size)
    }
    return .system(size: size, design: .serif).italic()
  }
}

/// Uygulamanın standart kart görünümü: hafif cam efekti (yarı saydam mavi gradyan),
/// üstten vuran ince ışık kenarı ve yumuşak gölge. Arka plan şekline uygulanır; içerik yeniden çizilmez.
struct CardBackground: ViewModifier {
  var radius: CGFloat = 24
  var glow: Bool = false
  func body(content: Content) -> some View {
    content.background(GlassShape(radius: radius, glow: glow))
  }
}

struct GlassShape: View {
  var radius: CGFloat = 24
  var glow: Bool = false
  var body: some View {
    let shape = RoundedRectangle(cornerRadius: radius, style: .continuous)
    shape
      .fill(LinearGradient(colors: [Midnight.card.opacity(0.92), Midnight.bg2.opacity(0.88)], startPoint: .topLeading, endPoint: .bottomTrailing))
      .overlay(
        shape.strokeBorder(LinearGradient(colors: [Midnight.light.opacity(glow ? 0.55 : 0.32), Midnight.border.opacity(0.55), Midnight.border.opacity(0.25)],
                                          startPoint: .topLeading, endPoint: .bottomTrailing), lineWidth: 1)
      )
      .shadow(color: glow ? Midnight.accent.opacity(0.28) : Midnight.shadow, radius: glow ? 16 : 12, x: 0, y: 6)
  }
}

/// Ekranların ortak zemini: gece mavisi gradyan + üstte hafif mavi ışık.
struct MidnightBackdrop: View {
  var body: some View {
    ZStack {
      LinearGradient(colors: [Midnight.bg2, Midnight.bg, Midnight.bg], startPoint: .top, endPoint: .bottom)
      RadialGradient(colors: [Midnight.accent.opacity(0.16), .clear], center: UnitPoint(x: 0.85, y: 0.0), startRadius: 10, endRadius: 420)
      RadialGradient(colors: [Midnight.bright.opacity(0.06), .clear], center: UnitPoint(x: 0.0, y: 0.75), startRadius: 10, endRadius: 360)
    }
    .ignoresSafeArea()
  }
}

/// UIKit tabanlı çubukların (gezinme, liste, segment) Midnight Blue görünümü. Uygulama açılışında bir kez çağrılır.
enum MidnightChrome {
  static func apply() {
    let text = UIColor(Midnight.text)
    let nav = UINavigationBarAppearance()
    nav.configureWithDefaultBackground()
    nav.backgroundEffect = UIBlurEffect(style: .systemUltraThinMaterial)
    nav.backgroundColor = UIColor(Midnight.bg).withAlphaComponent(0.72)
    nav.shadowColor = UIColor(Midnight.border).withAlphaComponent(0.35)
    nav.titleTextAttributes = [.foregroundColor: text]
    nav.largeTitleTextAttributes = [.foregroundColor: text]
    let edge = UINavigationBarAppearance()
    edge.configureWithTransparentBackground()
    edge.titleTextAttributes = [.foregroundColor: text]
    edge.largeTitleTextAttributes = [.foregroundColor: text]
    UINavigationBar.appearance().standardAppearance = nav
    UINavigationBar.appearance().compactAppearance = nav
    UINavigationBar.appearance().scrollEdgeAppearance = edge
    UINavigationBar.appearance().tintColor = UIColor(Midnight.light)
    let seg = UISegmentedControl.appearance()
    seg.selectedSegmentTintColor = UIColor(Midnight.accent)
    seg.backgroundColor = UIColor(Midnight.well)
    seg.setTitleTextAttributes([.foregroundColor: UIColor.white], for: .selected)
    seg.setTitleTextAttributes([.foregroundColor: UIColor(Midnight.text2)], for: .normal)
  }
}

extension View {
  func card(radius: CGFloat = 24, glow: Bool = false) -> some View { modifier(CardBackground(radius: radius, glow: glow)) }
  /// Form / List satırlarını cam kart rengine çevirir (sistem grisi yerine).
  func midnightRows() -> some View { listRowBackground(Midnight.card.opacity(0.78)) }
}

/// Sekiz köşeli yıldız (Dahası ikon çerçevesi, hatim rozetleri).
struct EightPointStar: Shape {
  var inner: CGFloat = 0.78
  func path(in rect: CGRect) -> Path {
    var path = Path()
    let c = CGPoint(x: rect.midX, y: rect.midY)
    let r = min(rect.width, rect.height) / 2
    for k in 0..<16 {
      let a = Double.pi / 8 * Double(k) - Double.pi / 2
      let rr = k % 2 == 0 ? r : r * inner
      let pt = CGPoint(x: c.x + rr * CGFloat(cos(a)), y: c.y + rr * CGFloat(sin(a)))
      if k == 0 { path.move(to: pt) } else { path.addLine(to: pt) }
    }
    path.closeSubpath()
    return path
  }
}

extension GraphicsContext {
  /// Hilal: dış daireden iç daire ÇIKARILIR. (eoFill kullanılmaz: iç daire dışa taştığında yanda ince bir halka çizer.)
  func fillCrescent(center c: CGPoint, radius r: CGFloat, innerOffset: CGSize, innerRadius ir: CGFloat, with shading: GraphicsContext.Shading) {
    drawLayer { l in
      l.fill(Path(ellipseIn: CGRect(x: c.x - r, y: c.y - r, width: 2 * r, height: 2 * r)), with: shading)
      l.blendMode = .destinationOut
      let ic = CGPoint(x: c.x + innerOffset.width, y: c.y + innerOffset.height)
      l.fill(Path(ellipseIn: CGRect(x: ic.x - ir, y: ic.y - ir, width: 2 * ir, height: 2 * ir)), with: .color(.black))
    }
  }
}
