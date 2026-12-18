import Foundation
import StoreKit
import Shared

/// CareLoop Plus için StoreKit 2. İmzalı işlem (JWS) Kotlin'e verilir; hak yalnızca sunucuda doğrulanınca açılır.
extension HostBridgeImpl {
    private static var updatesTask: Task<Void, Never>?
    private static let sep = "\u{1F}"

    private static func startUpdatesListener() {
        guard updatesTask == nil else { return }
        updatesTask = Task.detached {
            for await result in Transaction.updates {
                // Yenileme/aile onayı gibi sonradan gelen işlemler kapatılır; sunucu doğrulaması
                // uygulama açılışında storeEntitlements ile yapılır.
                if case .verified(let t) = result { await t.finish() }
            }
        }
    }

    private static func days(_ p: Product.SubscriptionPeriod) -> Int {
        switch p.unit {
        case .day: return p.value
        case .week: return p.value * 7
        case .month: return p.value * 30
        case .year: return p.value * 365
        @unknown default: return p.value
        }
    }

    func storeProducts(ids: [String], onResult: @escaping ([String]) -> Void) {
        HostBridgeImpl.startUpdatesListener()
        Task {
            var rows: [String] = []
            if let products = try? await Product.products(for: ids) {
                for p in products {
                    guard let sub = p.subscription else { continue }
                    let period = sub.subscriptionPeriod.unit == .year ? "year" : "month"
                    var trial = 0
                    if let offer = sub.introductoryOffer, offer.paymentMode == .freeTrial,
                       await sub.isEligibleForIntroOffer {
                        trial = HostBridgeImpl.days(offer.period) * max(offer.periodCount, 1)
                    }
                    rows.append([p.id, p.displayName, p.displayPrice, period, String(trial)].joined(separator: HostBridgeImpl.sep))
                }
            }
            let out = rows
            DispatchQueue.main.async { onResult(out) }
        }
    }

    func storePurchase(productId: String, onResult: @escaping (String?, String?) -> Void) {
        HostBridgeImpl.startUpdatesListener()
        Task {
            var jws: String? = nil
            var err: String? = nil
            do {
                guard let product = try await Product.products(for: [productId]).first else {
                    throw NSError(domain: "store", code: 1, userInfo: [NSLocalizedDescriptionKey: "product_not_found"])
                }
                switch try await product.purchase() {
                case .success(let verification):
                    switch verification {
                    case .verified(let t):
                        jws = verification.jwsRepresentation
                        await t.finish()
                    case .unverified:
                        err = "unverified"
                    }
                case .userCancelled: err = "cancelled"
                case .pending: err = "pending"
                @unknown default: err = "unknown"
                }
            } catch {
                err = error.localizedDescription
            }
            let j = jws, e = err
            DispatchQueue.main.async { onResult(j, e) }
        }
    }

    func storeEntitlements(onResult: @escaping ([String]) -> Void) {
        HostBridgeImpl.startUpdatesListener()
        Task {
            var rows: [String] = []
            for await result in Transaction.currentEntitlements {
                if case .verified(let t) = result, t.productType == .autoRenewable, t.revocationDate == nil {
                    rows.append(t.productID + HostBridgeImpl.sep + result.jwsRepresentation)
                }
            }
            let out = rows
            DispatchQueue.main.async { onResult(out) }
        }
    }

    func storeSync(onResult: @escaping (KotlinBoolean) -> Void) {
        Task {
            let ok: Bool
            do { try await AppStore.sync(); ok = true } catch { ok = false }
            DispatchQueue.main.async { onResult(KotlinBoolean(bool: ok)) }
        }
    }
}
