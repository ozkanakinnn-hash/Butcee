import SwiftUI
import StoreKit

/// İşimBu Pro satın alma ekranı. Apple 3.1.2: plan adı, süre, fiyat, otomatik yenileme metni,
/// Kullanım Koşulları (EULA) ve Gizlilik bağlantıları, Satın Alımları Geri Yükle ve Aboneliği Yönet.
struct PaywallView: View {
    /// Ekranı açan sınır (ör. 15 aktif sipariş). Ayarlar'dan açılınca nil.
    var reason: String? = nil
    /// Sayfa olarak değil, başka bir görünümün içinde gösteriliyorsa "Kapat" düğmesi bu kapatıcıyı çağırır.
    var onClose: (() -> Void)? = nil

    @ObservedObject private var store = ProStore.shared
    @Environment(\.dismiss) private var dismiss
    @State private var selected = ProStore.yearlyId
    @State private var showManage = false

    static let eulaURL = URL(string: "https://www.apple.com/legal/internet-services/itunes/dev/stdeula/")!
    static let privacyURL = URL(string: "https://ozkanakinnn-hash.github.io/Butcee/isimbu/privacy-policy.html")!

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 16) {
                    header
                    if let reason {
                        Text(reason)
                            .font(.subheadline.weight(.semibold))
                            .foregroundStyle(Palette.warning)
                            .multilineTextAlignment(.center)
                            .frame(maxWidth: .infinity)
                            .accessibilityIdentifier("paywall_reason")
                    }
                    features
                    if store.isPro && !demoShowsPlans {
                        activeCard
                    } else {
                        plans
                        buyButton
                    }
                    footer
                }
                .padding(16)
                .frame(maxWidth: 560)
                .frame(maxWidth: .infinity)
            }
            .screenBackground()
            .navigationTitle(L("pro_title"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarLeading) {
                    Button(L("action_close")) { if let onClose { onClose() } else { dismiss() } }
                }
            }
            .task { store.start(); await store.loadProducts() }
            .manageSubscriptionsSheet(isPresented: $showManage)
            .alert(store.message ?? "", isPresented: Binding(get: { store.message != nil }, set: { if !$0 { store.message = nil } })) {
                Button(L("action_ok")) { store.message = nil }
            }
        }
    }

    /// DEBUG demo verisinde Pro açık olsa da mağaza inceleme görüntüsü için planlar gösterilir.
    private var demoShowsPlans: Bool {
        #if DEBUG
        return DebugFlags.demo
        #else
        return false
        #endif
    }

    private var header: some View {
        VStack(spacing: 8) {
            Image(systemName: "crown.fill")
                .font(.system(size: 40))
                .foregroundStyle(Palette.primary)
                .padding(18)
                .background(Palette.primarySoft, in: Circle())
            Text(L("pro_title")).font(.title2.weight(.bold))
            Text(L("pro_subtitle"))
                .font(.subheadline)
                .foregroundStyle(Palette.textSecondary)
                .multilineTextAlignment(.center)
        }
        .padding(.top, 8)
    }

    private var features: some View {
        SoftCard {
            VStack(alignment: .leading, spacing: 12) {
                feature("doc.on.doc", L("pro_feature_orders"))
                feature("square.stack", L("pro_feature_templates"))
                feature("tablecells", L("pro_feature_csv"))
                feature("heart", L("pro_feature_support"))
                Text(Lf("pro_free_limits_fmt", "\(ProStore.freeActiveOrders)", "\(ProStore.freeTemplates)"))
                    .font(.caption)
                    .foregroundStyle(Palette.textSecondary)
            }
        }
    }

    private func feature(_ symbol: String, _ text: String) -> some View {
        HStack(spacing: 12) {
            Image(systemName: symbol).foregroundStyle(Palette.primary).frame(width: 24)
            Text(text).font(.subheadline.weight(.medium))
            Spacer(minLength: 0)
        }
    }

    private var activeCard: some View {
        SoftCard {
            VStack(alignment: .leading, spacing: 8) {
                Label(L("pro_active"), systemImage: "checkmark.seal.fill")
                    .font(.headline)
                    .foregroundStyle(Palette.success)
                if !store.purchased, let until = store.giftUntil {
                    Text(Lf("pro_gift_until_fmt", until.formatted(date: .long, time: .omitted)))
                        .font(.subheadline)
                        .foregroundStyle(Palette.textSecondary)
                }
            }
        }
    }

    private struct PlanInfo: Identifiable {
        let id: String
        let title: String
        let price: String
        let period: String
        let trial: Bool
    }

    private var planInfos: [PlanInfo] {
        var list = store.products.map { p in
            PlanInfo(id: p.id,
                     title: p.id == ProStore.yearlyId ? L("pro_plan_yearly") : L("pro_plan_monthly"),
                     price: p.displayPrice,
                     period: p.id == ProStore.yearlyId ? L("pro_per_year") : L("pro_per_month"),
                     trial: p.id == ProStore.yearlyId && store.trialEligible && p.subscription?.introductoryOffer != nil)
        }
        #if DEBUG
        if list.isEmpty && DebugFlags.demo {
            // Simülatörde mağaza ürünü yok: inceleme görüntüsü için mağazadaki fiyatlar
            let tr = AppCurrency.current.code == "TRY"
            list = [PlanInfo(id: ProStore.yearlyId, title: L("pro_plan_yearly"), price: tr ? "₺1.399,00" : "$34.99",
                             period: L("pro_per_year"), trial: true),
                    PlanInfo(id: ProStore.monthlyId, title: L("pro_plan_monthly"), price: tr ? "₺149,99" : "$4.99",
                             period: L("pro_per_month"), trial: false)]
        }
        #endif
        return list
    }

    @ViewBuilder private var plans: some View {
        let infos = planInfos
        if infos.isEmpty {
            SoftCard {
                VStack(spacing: 10) {
                    if store.loading {
                        ProgressView()
                    } else {
                        Text(L("pro_unavailable")).font(.subheadline).foregroundStyle(Palette.textSecondary)
                        Button(L("pro_retry")) { Task { await store.loadProducts() } }.font(.subheadline.weight(.semibold))
                    }
                }
                .frame(maxWidth: .infinity)
            }
        } else {
            VStack(spacing: 10) {
                ForEach(infos) { info in
                    Button { selected = info.id } label: { planRow(info) }
                        .buttonStyle(.plain)
                        .accessibilityIdentifier("plan_\(info.id)")
                }
            }
        }
    }

    private func planRow(_ info: PlanInfo) -> some View {
        let on = selected == info.id
        return HStack(spacing: 12) {
            Image(systemName: on ? "largecircle.fill.circle" : "circle")
                .font(.title3)
                .foregroundStyle(on ? Palette.primary : Palette.textSecondary)
            VStack(alignment: .leading, spacing: 3) {
                Text(info.title).font(.headline)
                if info.trial {
                    Text(L("pro_trial_badge"))
                        .font(.caption.weight(.bold))
                        .foregroundStyle(Palette.primary)
                        .padding(.horizontal, 8).padding(.vertical, 3)
                        .background(Palette.primarySoft, in: Capsule())
                }
            }
            Spacer()
            VStack(alignment: .trailing, spacing: 2) {
                Text(info.price).font(.headline).monospacedDigit()
                Text(info.period).font(.caption).foregroundStyle(Palette.textSecondary)
            }
        }
        .padding(16)
        .background(Palette.surface)
        .clipShape(RoundedRectangle(cornerRadius: 20, style: .continuous))
        .overlay(RoundedRectangle(cornerRadius: 20, style: .continuous)
            .stroke(on ? Palette.primary : Palette.border, lineWidth: on ? 2 : 0.75))
    }

    private var buyButton: some View {
        let product = store.products.first { $0.id == selected }
        let trial = selected == ProStore.yearlyId && planInfos.first(where: { $0.id == selected })?.trial == true
        return VStack(spacing: 8) {
            PrimaryButton(title: trial ? L("pro_start_trial") : L("pro_subscribe")) {
                guard let product else { return }
                Task { await store.purchase(product) }
            }
            .disabled(store.busy || product == nil)
            .opacity(store.busy ? 0.6 : 1)
            .accessibilityIdentifier("pro_buy")
            if trial, let product {
                Text(Lf("pro_trial_then_fmt", product.displayPrice))
                    .font(.caption).foregroundStyle(Palette.textSecondary)
            }
            if store.busy { ProgressView() }
        }
    }

    private var footer: some View {
        VStack(spacing: 12) {
            HStack(spacing: 20) {
                Button(L("pro_restore")) { Task { await store.restore() } }
                    .accessibilityIdentifier("pro_restore")
                Button(L("pro_manage")) { showManage = true }
                    .accessibilityIdentifier("pro_manage")
            }
            .font(.subheadline.weight(.semibold))
            .disabled(store.busy)
            Text(L("pro_terms"))
                .font(.caption2)
                .foregroundStyle(Palette.textSecondary)
                .multilineTextAlignment(.center)
            HStack(spacing: 20) {
                Link(L("pro_eula"), destination: Self.eulaURL)
                Link(L("settings_privacy"), destination: Self.privacyURL)
            }
            .font(.caption.weight(.semibold))
        }
        .padding(.top, 4)
    }
}

/// Ayarlar'ın en üstündeki Pro kartı.
struct ProSettingsCard: View {
    @ObservedObject private var store = ProStore.shared
    let activeOrders: Int
    let templates: Int
    @State private var showPaywall = false

    var body: some View {
        SoftCard {
            VStack(alignment: .leading, spacing: 10) {
                HStack {
                    Label(L("pro_title"), systemImage: "crown.fill")
                        .font(.headline)
                        .foregroundStyle(Palette.primary)
                    Spacer()
                    if store.isPro {
                        Text(L("pro_active_short"))
                            .font(.caption.weight(.bold))
                            .foregroundStyle(Palette.success)
                    }
                }
                if store.isPro {
                    if !store.purchased, let until = store.giftUntil, store.giftActive {
                        Text(Lf("pro_gift_until_fmt", until.formatted(date: .long, time: .omitted)))
                            .font(.caption).foregroundStyle(Palette.textSecondary)
                    } else {
                        Text(L("pro_active_desc")).font(.caption).foregroundStyle(Palette.textSecondary)
                    }
                } else {
                    Text(Lf("pro_usage_fmt", "\(activeOrders)", "\(ProStore.freeActiveOrders)",
                            "\(templates)", "\(ProStore.freeTemplates)"))
                        .font(.caption).foregroundStyle(Palette.textSecondary)
                }
                Button { showPaywall = true } label: {
                    Text(store.isPro ? L("pro_details") : L("pro_see_plans")).font(.subheadline.weight(.semibold))
                }
                .accessibilityIdentifier("pro_settings_button")
            }
        }
        .sheet(isPresented: $showPaywall) { PaywallView() }
    }
}
