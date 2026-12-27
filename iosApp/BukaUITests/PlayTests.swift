import StoreKitTest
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
    try? XCUIScreen.main.screenshot().pngRepresentation.write(to: dir.appendingPathComponent("\(name)\(ProcessInfo.processInfo.environment["DENEME"] ?? "").png"))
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

  /// 11. resim kilitli, çocuk fiyat görmez; ebeveyn sorusu, satın alma, açılma ve yeniden açılışta kalıcılık.
  func testFullVersion() throws {
    continueAfterFailure = false
    let session = try SKTestSession(configurationFileNamed: "Tam")
    session.resetToDefaultState(); session.clearTransactions(); session.disableDialogs = true
    app.launchArguments = ["-AppleLanguages", "(tr)", "-AppleLocale", "tr_TR"]
    app.launch()
    _ = find("play", 120); find("home_album").tap(); _ = find("level_elma")
    let locked = app.descendants(matching: .any).matching(identifier: "level_cicek").firstMatch
    for _ in 0..<8 where !(locked.exists && locked.isHittable) { app.swipeUp(velocity: .slow); Thread.sleep(forTimeInterval: 1) }
    XCTAssertTrue(locked.exists && locked.isHittable, "11. resim görünmedi"); shot("7-kilit"); locked.tap()
    _ = find("grown_ups"); XCTAssertFalse(app.descendants(matching: .any).matching(identifier: "buy").firstMatch.exists, "çocuk fiyat görmemeli")
    find("grown_ups").tap()
    let q = find("gate_question"); let text = q.label.isEmpty ? (q.value as? String ?? "") : q.label
    let n = text.split(whereSeparator: { !$0.isNumber }).compactMap { Int($0) }
    XCTAssertGreaterThanOrEqual(n.count, 2, "soru okunamadı: \(text)"); let answer = n[0] * n[1]
    find("key_\(answer / 10)").tap(); find("key_\(answer % 10)").tap()
    let buy = find("buy"); let priced = expectation(for: NSPredicate(format: "label CONTAINS '199'"), evaluatedWith: buy)
    if XCTWaiter.wait(for: [priced], timeout: 60) != .completed { shot("8-hata"); XCTFail("fiyat gelmedi: \(buy.label)") }
    shot("8-tam"); buy.tap()
    let thanks = app.descendants(matching: .any).matching(identifier: "thanks").firstMatch
    if !thanks.waitForExistence(timeout: 60) {
      shot("9-hata"); let note = app.descendants(matching: .any).matching(identifier: "shop_note").firstMatch
      XCTFail("satın alma bitmedi: düğme '\(buy.exists ? buy.label : "yok")', not '\(note.exists ? note.label : "yok")', işlem \(session.allTransactions().count)")
    }
    shot("9-tesekkur")
    XCTAssertEqual(session.allTransactions().count, 1)
    app.terminate(); app.launch(); _ = find("play", 120); find("home_album").tap(); _ = find("level_elma")
    for _ in 0..<8 where !(locked.exists && locked.isHittable) { app.swipeUp(velocity: .slow); Thread.sleep(forTimeInterval: 1) }
    locked.tap(); _ = find("sheet"); Thread.sleep(forTimeInterval: 2); shot("10-onbir")
  }
}
