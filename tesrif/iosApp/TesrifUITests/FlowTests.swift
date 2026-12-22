import XCTest

/// Gerçek iOS derlemesinde baştan sona akış: davet oluşturma, tasarım, tarih, davetli, hazırlık, ayarlar. Etiketler Compose testTag'leridir.
final class FlowTests: XCTestCase {
  private let app = XCUIApplication()

  private func find(_ tag: String, _ wait: TimeInterval = 40) -> XCUIElement {
    let e = app.descendants(matching: .any).matching(identifier: tag).firstMatch
    XCTAssertTrue(e.waitForExistence(timeout: wait), "\(tag) görünmedi")
    return e
  }
  private func tap(_ tag: String) { find(tag).tap(); Thread.sleep(forTimeInterval: 0.8) }
  private func write(_ tag: String, _ text: String) { find(tag).tap(); Thread.sleep(forTimeInterval: 0.8); app.typeText(text) }

  private func shot(_ name: String) {
    Thread.sleep(forTimeInterval: 2.5)
    let dir = URL(fileURLWithPath: "/tmp/tesrif-ios")
    try? FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
    try? XCUIScreen.main.screenshot().pngRepresentation.write(to: dir.appendingPathComponent("\(name).png"))
  }

  func testInvitationFlow() {
    continueAfterFailure = false
    app.launch()
    _ = find("new_event", 120); shot("1-ilk")
    tap("new_event"); tap("type_dugun")
    write("name_a", "Elif"); write("name_b", "Can"); shot("2-isimler"); tap("done")
    _ = find("card"); shot("3-davetiye")
    tap("change_design"); shot("4-tasarimlar"); tap("designs_done")
    tap("edit_place"); tap("pick_date"); tap("next_month"); tap("day_15"); tap("pick_start"); shot("5-saat"); tap("hour_20"); tap("time_done"); tap("done")
    tap("tab_guests"); tap("add_guests"); tap("add_one"); write("guest_name", "Zeynep"); app.typeText("\n"); tap("guest_add"); tap("back")
    _ = find("person"); shot("6-davetliler")
    tap("tab_plan"); tap("todo"); shot("7-hazirlik")
    tap("back"); tap("settings"); shot("8-ayarlar")
    XCTAssertEqual(app.state, .runningForeground)
  }
}
