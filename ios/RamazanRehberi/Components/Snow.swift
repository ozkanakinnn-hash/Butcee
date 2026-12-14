import SwiftUI

// Ocak ayı kar efekti (Android `Snow.kt` ile aynı): ekranda yavaş yağan kar ve kart/düğme üstünde ince kar birikintisi.

private struct Flake { let x, speed, r, drift, phase, alpha, y0: Double }

private struct SeededRandom {
  var state: UInt64
  mutating func next() -> Double {
    state = state &* 6364136223846793005 &+ 1442695040888963407
    return Double((state >> 33) & 0xFFFFFF) / Double(0xFFFFFF)
  }
}

/// Dokunmaları engellemez. "Hareketi Azalt" açıksa taneler hareketsiz durur.
struct SnowfallOverlay: View {
  @Environment(\.accessibilityReduceMotion) private var reduceMotion
  var count = 55
  private let flakes: [Flake]

  init(count: Int = 55) {
    self.count = count
    var rnd = SeededRandom(state: 7)
    flakes = (0..<count).map { _ in
      Flake(x: rnd.next(), speed: 0.025 + rnd.next() * 0.035, r: 1.2 + rnd.next() * 2.4, drift: 0.008 + rnd.next() * 0.018,
            phase: rnd.next() * 6.28, alpha: 0.45 + rnd.next() * 0.5, y0: rnd.next())
    }
  }

  var body: some View {
    TimelineView(.animation(minimumInterval: 1.0 / 30, paused: reduceMotion)) { ctx in
      Canvas { g, size in
        let sec = reduceMotion ? 0 : ctx.date.timeIntervalSinceReferenceDate.truncatingRemainder(dividingBy: 10_000)
        for f in flakes {
          let y = ((f.y0 + sec * f.speed).truncatingRemainder(dividingBy: 1)) * (size.height + 20) - 10
          let x = (f.x + sin(sec * 0.6 + f.phase) * f.drift) * size.width
          g.fill(Path(ellipseIn: CGRect(x: x - f.r, y: y - f.r, width: f.r * 2, height: f.r * 2)),
                 with: .color(.white.opacity(f.alpha)))
        }
      }
    }
    .allowsHitTesting(false)
    .accessibilityHidden(true)
  }
}

/// Kartın üst kenarında biriken kar: dalgalı beyaz şerit, kenarın biraz üstüne taşar.
struct SnowCapShape: Shape {
  var corner: CGFloat
  var seed: UInt64
  var thickness: CGFloat

  func path(in rect: CGRect) -> Path {
    var rnd = SeededRandom(state: seed &+ 11)
    let c = corner * 0.7, th = thickness, w = rect.width
    var p = Path()
    p.move(to: CGPoint(x: c, y: 2))
    var x = c
    while x < w - c {
      let step = max(1, min(CGFloat(18 + rnd.next() * 22), w - c - x))
      let peak = th * CGFloat(0.55 + rnd.next() * 0.6)
      p.addQuadCurve(to: CGPoint(x: x + step, y: -th * 0.25), control: CGPoint(x: x + step / 2, y: -peak))
      x += step
    }
    p.addLine(to: CGPoint(x: w - c, y: 2))
    var bx = w - c
    while bx > c {
      let step = max(1, min(CGFloat(14 + rnd.next() * 18), bx - c))
      let drip = 2 + CGFloat(rnd.next() * 3)
      p.addQuadCurve(to: CGPoint(x: bx - step, y: 2), control: CGPoint(x: bx - step / 2, y: drip + 2))
      bx -= step
    }
    p.closeSubpath()
    return p
  }
}

extension View {
  /// Yalnız `enabled` iken (Ocak) üst kenara ince kar ekler.
  @ViewBuilder
  func snowCap(_ enabled: Bool, radius: CGFloat = 24, seed: UInt64 = 1, thickness: CGFloat = 7) -> some View {
    if enabled {
      self.overlay(alignment: .top) {
        GeometryReader { g in
          let shape = SnowCapShape(corner: radius, seed: seed, thickness: thickness)
          ZStack {
            shape.fill(LinearGradient(colors: [.white, Color(red: 0.87, green: 0.92, blue: 0.98)], startPoint: .top, endPoint: .bottom))
            shape.stroke(Color.white.opacity(0.35), lineWidth: 0.8)
          }
          .frame(width: g.size.width, height: g.size.height, alignment: .top)
        }
        .allowsHitTesting(false)
        .accessibilityHidden(true)
      }
    } else {
      self
    }
  }
}
