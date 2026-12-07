import Foundation
import StoreKit
import SwiftData

/// İşimBu Pro: aylık / yıllık otomatik yenilenen abonelik (StoreKit 2).
/// Ücretsiz sürüm: 15 aktif sipariş, 3 ürün şablonu. Mevcut veriler hiçbir zaman kilitlenmez.
@MainActor
final class ProStore: ObservableObject {
    static let shared = ProStore()

    static let yearlyId = "siparis_defteri_pro_yearly"
    static let monthlyId = "siparis_defteri_pro_monthly"
    static let productIds = [yearlyId, monthlyId]
    static let freeActiveOrders = 15
    static let freeTemplates = 3

    static let giftUntilKey = "pro_gift_until"
    static let gateInitKey = "pro_gate_initialized"

    @Published private(set) var products: [Product] = []
    @Published private(set) var purchased = false
    @Published private(set) var loading = false
    @Published private(set) var trialEligible = true
    @Published var busy = false
    @Published var message: String?

    private var updates: Task<Void, Never>?
    private var started = false

    var giftUntil: Date? {
        let t = UserDefaults.standard.double(forKey: Self.giftUntilKey)
        return t > 0 ? Date(timeIntervalSince1970: t) : nil
    }

    var giftActive: Bool { (giftUntil ?? .distantPast) > Date() }

    var isPro: Bool {
        #if DEBUG
        if DebugFlags.demo { return true }
        #endif
        return purchased || giftActive
    }

    func start() {
        guard !started else { return }
        started = true
        updates = Task { [weak self] in
            for await result in Transaction.updates {
                if case .verified(let t) = result { await t.finish() }
                await self?.refresh()
            }
        }
        Task { await refresh(); await loadProducts() }
    }

    func loadProducts() async {
        guard products.isEmpty, !loading else { return }
        loading = true
        defer { loading = false }
        if let list = try? await Product.products(for: Self.productIds) {
            products = list.sorted { (Self.productIds.firstIndex(of: $0.id) ?? 9) < (Self.productIds.firstIndex(of: $1.id) ?? 9) }
            if let yearly = list.first(where: { $0.id == Self.yearlyId }), let sub = yearly.subscription {
                trialEligible = await sub.isEligibleForIntroOffer
            }
        }
    }

    func refresh() async {
        var has = false
        for await result in Transaction.currentEntitlements {
            if case .verified(let t) = result, Self.productIds.contains(t.productID), t.revocationDate == nil {
                has = true
            }
        }
        purchased = has
    }

    func purchase(_ product: Product) async {
        busy = true
        defer { busy = false }
        do {
            switch try await product.purchase() {
            case .success(let verification):
                if case .verified(let t) = verification {
                    await t.finish()
                    await refresh()
                    message = L("pro_thanks")
                } else {
                    message = L("pro_error")
                }
            case .pending:
                message = L("pro_pending")
            case .userCancelled:
                break
            @unknown default:
                break
            }
        } catch {
            message = L("pro_error")
        }
    }

    func restore() async {
        busy = true
        defer { busy = false }
        try? await AppStore.sync()
        await refresh()
        message = purchased ? L("pro_restored") : L("pro_restore_none")
    }

    // MARK: Ücretsiz sınırlar

    func canAddOrder(activeCount: Int) -> Bool { isPro || activeCount < Self.freeActiveOrders }
    func canAddTemplate(count: Int) -> Bool { isPro || count < Self.freeTemplates }

    // MARK: Erken kullanıcı hediyesi

    /// 1.1'in ilk açılışında bir kez çalışır: 1.0'dan kalan veri varsa 1 ay Pro hediye edilir.
    /// Yeni kurulumda (veri yok) hediye verilmez; sonradan yedek yüklemek hediye doğurmaz.
    func initGate(context: ModelContext) {
        let d = UserDefaults.standard
        guard !d.bool(forKey: Self.gateInitKey) else { return }
        let hasData = ((try? context.fetchCount(FetchDescriptor<Order>())) ?? 0) > 0
            || ((try? context.fetchCount(FetchDescriptor<ProductTemplate>())) ?? 0) > 0
            || ((try? context.fetchCount(FetchDescriptor<Customer>())) ?? 0) > 0
        if let until = Self.giftDecision(hasData: hasData, now: Date()) {
            d.set(until.timeIntervalSince1970, forKey: Self.giftUntilKey)
        }
        d.set(true, forKey: Self.gateInitKey)
        objectWillChange.send()
    }

    nonisolated static func giftDecision(hasData: Bool, now: Date) -> Date? {
        hasData ? Calendar.current.date(byAdding: .day, value: 30, to: now) : nil
    }
}
