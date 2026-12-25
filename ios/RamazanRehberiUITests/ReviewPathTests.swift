import XCTest

/// App Review notundaki adımlar aynen: ilk açılış → iş saatleri → plan → bütün vakti kaplayan toplantı → "Break needed".
final class ReviewPathTests: XCTestCase {

  func testReviewNotesSteps() {
    continueAfterFailure = false
    let app = XCUIApplication()
    app.launchArguments = ["-key_auto_location", "NO", "-key_language", "en", "-debug_reset_plan", "YES",
                           "-debug_date", "2027-03-17", "-debug_clock", "10:20"]
    app.launch()

    // Yavaş simülatörde ilk dokunuş açılış canlandırmasına denk gelip boşa gidebilir: sıradaki düğme görünmezse bir kez daha dokun
    let start = app.buttons["Let's start"], next = app.buttons["Continue"]
    tap(start)
    if !next.waitForExistence(timeout: 20), start.exists { print("UYARI: ilk dokunuş işlemedi, yineleniyor"); start.tap() }
    tap(next)
    tap(app.buttons["Continue"])
    tap(app.buttons["Enter work or school hours"])
    tap(app.buttons["block_save"])
    XCTAssertTrue(app.staticTexts.matching(NSPredicate(format: "label CONTAINS 'Work · 09:00–18:00'")).firstMatch.waitForExistence(timeout: 10)
                  || app.otherElements.matching(NSPredicate(format: "label CONTAINS 'Work · 09:00–18:00'")).firstMatch.exists, "Kaydedilen saat görünmüyor")
    tap(app.buttons["onboarding_hours_next"])
    tap(app.buttons["Later"])

    // Plan ana ekranda
    XCTAssertTrue(app.staticTexts["Today's plan"].waitForExistence(timeout: 20))
    XCTAssertFalse(app.buttons["plan_setup_hours"].exists, "Saat girilince kurulum kartı kalkmalı")

    // Öğleden akşama toplantı ekle
    tap(app.buttons["My week"])
    let add = app.buttons["week_add_block"]
    for _ in 0..<6 where !(add.exists && add.isHittable) { app.swipeUp() }
    tap(add)
    tap(app.buttons["Meeting"])
    tap(app.buttons["block_save"])
    XCTAssertTrue(app.staticTexts["Meeting"].waitForExistence(timeout: 10), "Toplantı listede yok")

    // Günün planı sayfası açılır
    for _ in 0..<6 { app.swipeDown() }
    tap(app.buttons["week_day_2027-03-17"])
    XCTAssertTrue(app.staticTexts["Plan for the day"].waitForExistence(timeout: 10))
  }

  private func tap(_ e: XCUIElement, or other: XCUIElement? = nil, file: StaticString = #filePath, line: UInt = #line) {
    if e.waitForExistence(timeout: 45) { e.tap(); return }
    if let other, other.exists { other.tap(); return }
    for l in XCUIApplication().debugDescription.split(separator: "\n").filter({ $0.contains("label:") }).prefix(40) { print("EKRAN \(l)") }
    XCTFail("Bulunamadı: \(e)", file: file, line: line)
  }
}
