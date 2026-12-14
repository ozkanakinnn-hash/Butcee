import SwiftUI
import StoreKit
import GoogleMobileAds
import UserMessagingPlatform

// MARK: - Premium (StoreKit 2): aylık / yıllık abonelik ve ömür boyu

@MainActor
final class PremiumManager: ObservableObject {
  static let shared = PremiumManager()
  static let productIds = ["premium_monthly", "premium_yearly", "premium_lifetime"]
  /// İlk App Store sürümü Premium'suz yayınlanır (ürünler App Store Connect'te henüz yok).
  /// Ürünler oluşturulup sürümle birlikte incelemeye gönderildiğinde true yapın.
  static let enabled = false

  @Published var products: [Product] = []
  @Published var purchasing = false
  @Published var message: String?
  private var updates: Task<Void, Never>?

  func start() {
    updates?.cancel()
    updates = Task {
      for await result in Transaction.updates {
        if case .verified(let tr) = result { await tr.finish() }
        await refresh()
      }
    }
    Task {
      await refresh()
      products = ((try? await Product.products(for: Self.productIds)) ?? []).sorted { $0.price < $1.price }
    }
  }

  func refresh() async {
    var active = false
    for await result in Transaction.currentEntitlements {
      if case .verified(let tr) = result, Self.productIds.contains(tr.productID), tr.revocationDate == nil { active = true }
    }
    AppData.shared.isPremium = active
  }

  func buy(_ product: Product) async {
    purchasing = true
    defer { purchasing = false }
    do {
      let r = try await product.purchase()
      if case .success(let v) = r, case .verified(let tr) = v {
        await tr.finish()
        await refresh()
        message = t("Teşekkürler! Premium etkin.")
      }
    } catch {
      message = error.localizedDescription
    }
  }

  func restore() async {
    try? await StoreKit.AppStore.sync()
    await refresh()
    message = AppData.shared.isPremium ? t("Premium geri yüklendi.") : t("Geri yüklenecek satın alım bulunamadı.")
  }
}

// MARK: - Reklam (AdMob + UMP onayı)

enum Ads {
  /// iOS reklamları kapalı: AdMob iOS uygulaması App Store yayınından sonra bağlanıp gerçek kimlikle açılacak.
  static let enabled = false
  static var started = false
  static var bannerId: String { Bundle.main.object(forInfoDictionaryKey: "AdMobBannerId") as? String ?? "ca-app-pub-3940256099942544/2934735716" }

  static func gatherConsentAndStart() {
    guard enabled else { return }
    let params = UMPRequestParameters()
    params.tagForUnderAgeOfConsent = false
    UMPConsentInformation.sharedInstance.requestConsentInfoUpdate(with: params) { _ in
      DispatchQueue.main.async {
        if let root = UIApplication.shared.connectedScenes.compactMap({ ($0 as? UIWindowScene)?.keyWindow?.rootViewController }).first {
          UMPConsentForm.loadAndPresentIfRequired(from: root) { _ in startIfAllowed() }
        } else {
          startIfAllowed()
        }
      }
    }
    startIfAllowed()
  }

  /** GDPR vb.: kullanıcının reklam onayını sonradan değiştirebilmesi için gerekli mi? */
  static var privacyOptionsRequired: Bool {
    enabled && UMPConsentInformation.sharedInstance.privacyOptionsRequirementStatus == .required
  }

  static func showPrivacyOptions() {
    guard let root = UIApplication.shared.connectedScenes.compactMap({ ($0 as? UIWindowScene)?.keyWindow?.rootViewController }).first else { return }
    var top = root
    while let presented = top.presentedViewController { top = presented }
    UMPConsentForm.presentPrivacyOptionsForm(from: top) { _ in }
  }

  private static func startIfAllowed() {
    guard !started, UMPConsentInformation.sharedInstance.canRequestAds else { return }
    started = true
    GADMobileAds.sharedInstance().requestConfiguration.maxAdContentRating = .parentalGuidance
    GADMobileAds.sharedInstance().start { _ in Task { @MainActor in InterstitialAds.preload() } }
  }
}

/// Geçiş reklamı (Android ile aynı kurallar): yalnız nötr ekran geçişlerinde, en az 4 dakika arayla,
/// uygulama açılışında / dini ekranlarda / vakit sayacında asla. `Ads.enabled` ve `interstitialEnabled` kapalıyken hiçbir şey yapmaz.
@MainActor
enum InterstitialAds {
  static let interstitialEnabled = false
  static let minInterval: TimeInterval = 240
  static var unitId: String { Bundle.main.object(forInfoDictionaryKey: "AdMobInterstitialId") as? String ?? "ca-app-pub-3940256099942544/4411468910" }
  private static var ad: GADInterstitialAd?
  private static var lastShown = Date()   // açılıştan hemen sonra gösterilmez

  static func preload() {
    guard Ads.enabled, interstitialEnabled, Ads.started, ad == nil, !AppData.shared.isPremium else { return }
    GADInterstitialAd.load(withAdUnitID: unitId, request: GADRequest()) { a, _ in ad = a }
  }

  /// Nötr bir geçişte çağrılır (ör. Ayarlar kapanınca). Koşullar uymazsa sessizce geçer.
  static func showIfDue() {
    guard Ads.enabled, interstitialEnabled, !AppData.shared.isPremium,
          Date().timeIntervalSince(lastShown) >= minInterval else { return }
    guard let a = ad, let root = UIApplication.shared.connectedScenes
      .compactMap({ ($0 as? UIWindowScene)?.keyWindow?.rootViewController }).first else { preload(); return }
    var top = root
    while let presented = top.presentedViewController { top = presented }
    ad = nil
    lastShown = Date()
    a.present(fromRootViewController: top)
    preload()
  }
}

/// AdMob banner'ı. Yükleme sonucunu `loaded` ile bildirir; yer yalnız reklam gerçekten gelince açılır.
struct BannerAdView: UIViewRepresentable {
  @Binding var loaded: Bool

  func makeCoordinator() -> Coordinator { Coordinator(loaded: $loaded) }

  final class Coordinator: NSObject, GADBannerViewDelegate {
    let loaded: Binding<Bool>
    init(loaded: Binding<Bool>) { self.loaded = loaded }
    func bannerViewDidReceiveAd(_ bannerView: GADBannerView) { loaded.wrappedValue = true }
    func bannerView(_ bannerView: GADBannerView, didFailToReceiveAdWithError error: Error) { loaded.wrappedValue = false }
  }

  func makeUIView(context: Context) -> GADBannerView {
    let v = GADBannerView(adSize: GADAdSizeBanner)
    v.adUnitID = Ads.bannerId
    v.delegate = context.coordinator
    v.rootViewController = UIApplication.shared.connectedScenes.compactMap { ($0 as? UIWindowScene)?.keyWindow?.rootViewController }.first
    v.load(GADRequest())
    return v
  }
  func updateUIView(_ uiView: GADBannerView, context: Context) {}
}

/// Premium değilse banner reklam gösterir. Reklam yüklenmezse (onay yok, internet yok, doluluk yok)
/// sayfada boş 50 pt'lik kutu bırakmaz.
struct AdBanner: View {
  @EnvironmentObject var store: AppData
  @State private var loaded = false
  var body: some View {
    if Ads.enabled && !store.isPremium {
      BannerAdView(loaded: $loaded)
        .frame(width: 320, height: loaded ? 50 : 1)
        .opacity(loaded ? 1 : 0)
        .frame(maxWidth: .infinity)
        .padding(.vertical, loaded ? 8 : 0)
        .accessibilityHidden(!loaded)
    }
  }
}
