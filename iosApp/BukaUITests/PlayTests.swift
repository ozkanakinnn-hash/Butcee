import XCTest

/// Gerçek iOS derlemesinde ilk seviyeyi parmakla oynar: iz sürme, boyama, kutlama, albüm.
final class PlayTests: XCTestCase {
  private let app = XCUIApplication()

  private func find(_ tag: String, _ wait: TimeInterval = 40) -> XCUIElement {
    let e = app.descendants(matching: .any).matching(identifier: tag).firstMatch
    XCTAssertTrue(e.waitForExistence(timeout: wait), "\(tag) görünmedi")
    return e
  }
  private func shot(_ name: String) {
    let dir = URL(fileURLWithPath: "/tmp/buka-ios")
    try? FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
    try? XCUIScreen.main.screenshot().pngRepresentation.write(to: dir.appendingPathComponent("\(name).png"))
  }
  /// Kağıdı yatay çizgilerle tarar; `until` görününce durur.
  private func scribble(from y0: Double, to y1: Double, x0: Double, x1: Double, step: Double = 0.075, until: String? = nil) {
    let sheet = find("sheet")
    var y = y0
    while y <= y1 {
      if let u = until, app.descendants(matching: .any).matching(identifier: u).firstMatch.exists { return }
      sheet.coordinate(withNormalizedOffset: CGVector(dx: x0, dy: y)).press(forDuration: 0.02, thenDragTo: sheet.coordinate(withNormalizedOffset: CGVector(dx: x1, dy: y)))
      y += step
    }
  }

  func testFirstLevel() {
    continueAfterFailure = false
    app.launch()
    _ = find("play", 120)
    Thread.sleep(forTimeInterval: 2); shot("1-ana")
    find("play").tap()
    _ = find("sheet"); Thread.sleep(forTimeInterval: 2); shot("2-iz")
    for _ in 0..<2 { scribble(from: 0.06, to: 0.94, x0: 0.05, x1: 0.95, until: "color_kirmizi") }
    find("color_kirmizi").tap(); Thread.sleep(forTimeInterval: 1); shot("3-renk")
    scribble(from: 0.40, to: 0.86, x0: 0.45, x1: 0.80); scribble(from: 0.40, to: 0.86, x0: 0.55, x1: 0.18); shot("4-govde")
    find("color_yesil").tap()
    scribble(from: 0.13, to: 0.26, x0: 0.68, x1: 0.80, step: 0.03, until: "next"); scribble(from: 0.13, to: 0.26, x0: 0.66, x1: 0.55, step: 0.03, until: "next")
    find("color_kahve").tap()
    scribble(from: 0.16, to: 0.34, x0: 0.47, x1: 0.51, step: 0.03, until: "next")
    _ = find("next"); Thread.sleep(forTimeInterval: 1); shot("5-bitti")
    find("album").tap(); _ = find("level_elma"); Thread.sleep(forTimeInterval: 1); shot("6-album")
    XCTAssertEqual(app.state, .runningForeground)
  }
}
