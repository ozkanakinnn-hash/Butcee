import Foundation
import Shared
import StoreKit

/// Tam Sürüm: tek ödemeli (non-consumable) ürün. StoreKit 2; sunucu yok, doğrulamayı cihaz yapar.
/// Ürün kimliği App Store Connect'tekiyle aynı olmalı.
final class Store: NSObject, Shop {
  static let productID = "akin.ai6.tam"
  private var listener: ShopListener?
  private var product: Product?
  private var updates: Task<Void, Never>?

  func start(listener: ShopListener) {
    self.listener = listener
    // Başka cihazda alınan ya da aile onayından sonra gelen satın alma
    updates = Task { @MainActor [weak self] in
      for await update in StoreKit.Transaction.updates { await self?.accept(update) }
    }
    Task { @MainActor in _ = await self.checkOwned(); await self.load() }
  }

  func refresh() { Task { @MainActor in if await self.load() == false { self.listener?.onEnded(note: .failed) } } }

  func buy() {
    Task { @MainActor in
      guard let product = self.product else { self.listener?.onEnded(note: .failed); return }
      do {
        NSLog("BUKA_MAGAZA satın alma başladı")
        let outcome = try await product.purchase()
        NSLog("BUKA_MAGAZA satın alma döndü")
        switch outcome {
        case .success(let result): if await self.accept(result) == false { self.listener?.onEnded(note: .failed) }
        case .pending: self.listener?.onEnded(note: .waiting)
        case .userCancelled: self.listener?.onEnded(note: .cancelled)
        @unknown default: self.listener?.onEnded(note: .failed)
        }
      } catch { NSLog("BUKA_MAGAZA hata: \(type(of: error))"); self.listener?.onEnded(note: .failed) }
    }
  }

  func restore() {
    Task { @MainActor in
      if await self.checkOwned() { return }
      do { try await AppStore.sync() } catch { self.listener?.onEnded(note: .cancelled); return }
      if await self.checkOwned() == false { self.listener?.onEnded(note: .nothing) }
    }
  }

  @MainActor @discardableResult private func load() async -> Bool {
    guard let found = try? await Product.products(for: [Self.productID]).first else { return false }
    product = found; listener?.onPrice(price: found.displayPrice)
    return true
  }

  @MainActor private func checkOwned() async -> Bool {
    for await result in StoreKit.Transaction.currentEntitlements { if await accept(result) { return true } }
    return false
  }

  /// İmzası doğrulanmış ve iade edilmemiş satın almayı oyuna bildirir.
  @MainActor @discardableResult private func accept(_ result: VerificationResult<StoreKit.Transaction>) async -> Bool {
    guard case .verified(let transaction) = result, transaction.productID == Self.productID, transaction.revocationDate == nil else { return false }
    // Önce resimler açılır: finish() gecikirse ödeyen kişi beklemesin
    listener?.onOwned(); NSLog("BUKA_MAGAZA açıldı")
    await transaction.finish(); NSLog("BUKA_MAGAZA işlem kapandı")
    return true
  }
}
