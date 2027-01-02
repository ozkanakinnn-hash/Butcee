import XCTest

/// Oyunu yeniden başlatmadan önce ve sonra hayatta mı bakar; çökme raporlarını iş akışı toplar.
final class DokunmaTests: XCTestCase {
    let app = XCUIApplication(bundleIdentifier: "akin.ai4")
    let ana = XCUIApplication(bundleIdentifier: "com.apple.springboard")

    override func setUp() { continueAfterFailure = true; XCUIDevice.shared.orientation = .landscapeLeft }

    func yaz(_ s: String) { print("DURUM [\(name)] \(s)") }
    func cek(_ ad: String) {
        let a = XCTAttachment(screenshot: XCUIScreen.main.screenshot()); a.name = ad; a.lifetime = .keepAlways; add(a)
    }
    func ac(_ tur: String) {
        app.launchArguments = ["--", "tur=" + tur]
        app.launch(); yaz("açıldı tur=\(tur)")
    }
    func yasiyor(_ nerede: String) {
        let ok = app.state == .runningForeground
        yaz("\(nerede): \(ok ? "çalışıyor" : "KAPALI durum=\(app.state.rawValue)")"); cek(nerede)
        XCTAssertTrue(ok, nerede)
    }
    func reklamBekle(_ sure: Double) -> Bool {
        let var_ = app.webViews.firstMatch.waitForExistence(timeout: sure); yaz("reklam ekranda: \(var_)"); return var_
    }
    /// Google'ın kapatma düğmesi reklama göre değişir: önce etiketle, olmazsa sağ üst köşeye dokun.
    func reklamKapat(_ ad: String) {
        cek(ad + "-reklam"); sleep(35)
        for n in 1...9 {
            if !app.webViews.firstMatch.exists { break }
            let p = NSPredicate(format: "label CONTAINS[c] 'close' OR label CONTAINS[c] 'continue to app' OR label CONTAINS[c] 'dismiss'")
            let b = app.buttons.matching(p).firstMatch
            if n % 3 == 1 && b.exists && b.isHittable { yaz("düğme: \(b.label) \(b.frame)"); b.tap() }
            else { app.coordinate(withNormalizedOffset: CGVector(dx: n % 3 == 2 ? 0.972 : 0.913, dy: 0.065)).tap() }
            sleep(6)
        }
        let kapandi = !app.webViews.firstMatch.exists
        yaz("\(ad) kapandı: \(kapandi)")
        if !kapandi { yaz("düğmeler: " + app.buttons.allElementsBoundByIndex.prefix(12).map { $0.label }.joined(separator: " | ")) }
        sleep(15); yasiyor(ad + "-sonra")
    }

    func testA_odullu() { ac("rewarded"); if reklamBekle(200) { reklamKapat("odullu") }; yasiyor("odullu-son") }
    func testB_gecis() {
        ac("interstitial"); if reklamBekle(200) {
            XCUIDevice.shared.orientation = .landscapeRight; sleep(4); XCUIDevice.shared.orientation = .portrait; sleep(4)
            XCUIDevice.shared.orientation = .landscapeLeft; sleep(4); yasiyor("reklamda-dondurme"); reklamKapat("gecis")
        }; yasiyor("gecis-son")
    }
    /// Menüde arka plandan dönüş: açılış reklamı çıkar, kapatılınca oyun sürer.
    func testC1_donusReklami() {
        ac("bekle"); sleep(170); yasiyor("menu")
        for n in 1...2 {
            XCUIDevice.shared.press(.home); sleep(12); app.activate(); sleep(3)
            if reklamBekle(25) { reklamKapat("acilis\(n)") }; sleep(70); yasiyor("acilis\(n)-son")
        }
    }
    func testC2_gunIciDonus() {
        ac("oyun"); sleep(75); yasiyor("gun")
        for n in 1...3 {
            XCUIDevice.shared.press(.home); sleep(12); app.activate(); sleep(3)
            if reklamBekle(12) { reklamKapat("donus\(n)") }
            XCUIDevice.shared.orientation = n % 2 == 1 ? .portrait : .landscapeRight; sleep(5); yasiyor("donus\(n)-dondurme")
        }
    }
    /// Uygulama geçişinden yukarı atma: iOS applicationWillTerminate çağırır, Godot motoru söker.
    func at(_ tur: String, _ sure: Double) {
        ac(tur)
        if tur == "interstitial" { _ = reklamBekle(200); sleep(5) } else { Thread.sleep(forTimeInterval: sure) }
        let ipad = UIDevice.current.userInterfaceIdiom == .pad
        if ipad { XCUIDevice.shared.orientation = .portrait; sleep(3) }
        let kart = ana.otherElements.matching(NSPredicate(format: "identifier BEGINSWITH 'card:akin.ai4'")).firstMatch
        let tam = ana.frame
        func gecisAcik() -> Bool { kart.exists && kart.frame.width < tam.width * 0.9 && kart.frame.height < tam.height * 0.9 && kart.frame.midX > 0 && kart.frame.midX < tam.width }
        // Oyun alt kenar hareketini geciktirir: iPhone'da önce ana ekrana in, hareketi orada yap.
        if !ipad { XCUIDevice.shared.press(.home); XCUIDevice.shared.orientation = .portrait }
        for n in 1...3 {
            ana.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.999)).press(forDuration: 0.05, thenDragTo: ana.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.5)), withVelocity: .slow, thenHoldForDuration: 1.5)
            if gecisAcik() { yaz("geçiş ekranı \(n). kaydırmada açıldı"); break }
            sleep(2); if gecisAcik() { yaz("geçiş ekranı \(n). kaydırmada açıldı"); break }
        }
        cek("gecis-ekrani-\(tur)"); yaz("kart \(kart.exists ? "\(kart.frame)" : "yok") ekran \(tam.size)")
        if kart.exists { kart.swipeUp(velocity: .fast) }
        sleep(10); yaz("\(tur) yukarı atıldı, kart=\(kart.exists) durum=\(app.state.rawValue)"); cek("atildi-\(tur)")
        XCUIDevice.shared.press(.home); sleep(2)
    }
    func testD1_gun() { at("oyun", 45) }
    func testD2_menu() { at("bekle", 170) }
    func testD3_reklam() { at("interstitial", 0) }
    func testD4_gun() { at("oyun", 45) }
    func testE_izin() {
        ac("izin"); if reklamBekle(200) {
            sleep(25); cek("izin-formu")
            let b = app.webViews.descendants(matching: .any).matching(NSPredicate(format: "label IN {'Consent', 'İzin ver'}")).firstMatch
            yaz("izin düğmesi: \(b.exists)")
            if b.exists { b.tap() } else { app.coordinate(withNormalizedOffset: CGVector(dx: 0.66, dy: 0.76)).tap() }
            sleep(60); yaz("form kapandı: \(!app.webViews.firstMatch.exists)")
        }; yasiyor("izin-sonra")
    }
}
