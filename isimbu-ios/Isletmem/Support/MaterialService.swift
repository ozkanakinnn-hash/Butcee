import Foundation
import SwiftData

/// Malzeme, reçete ve sipariş başına malzeme tüketimi (Android `LedgerRepository` malzeme bölümünün karşılığı).
enum MaterialService {
    static let maxQuantity = 10_000_000.0
    static let units = ["kg", "g", "lt", "ml", "adet", "paket"]

    /// "0,5" / "1.25" / "2" → Double. Geçersiz ya da sınır dışıysa nil.
    static func parseQuantity(_ raw: String) -> Double? {
        let s = raw.trimmingCharacters(in: .whitespaces).replacingOccurrences(of: ",", with: ".")
        guard !s.isEmpty, let v = Double(s), v.isFinite, abs(v) < maxQuantity else { return nil }
        return v
    }

    static func formatQuantity(_ v: Double) -> String {
        let rounded = (v * 1000).rounded() / 1000
        if rounded == rounded.rounded() { return String(Int64(rounded)) }
        let nf = NumberFormatter()
        nf.locale = Locale(identifier: "tr_TR")
        nf.minimumFractionDigits = 0
        nf.maximumFractionDigits = 3
        return nf.string(from: NSNumber(value: rounded)) ?? String(rounded)
    }

    /// Reçetenin 1 adet malzeme maliyeti (kuruş).
    static func recipeCost(_ template: ProductTemplate) -> Int64 {
        template.recipe.reduce(Int64(0)) { sum, line in
            sum + Int64((line.quantity * Double(line.material?.unitCostKurus ?? 0)).rounded())
        }
    }

    /// Reçetesi olan her ürünün birim maliyetini malzeme fiyatlarından yeniden hesaplar.
    static func recomputeCosts(context: ModelContext) {
        guard let templates = try? context.fetch(FetchDescriptor<ProductTemplate>()) else { return }
        for t in templates where !t.recipe.isEmpty {
            let cost = recipeCost(t)
            if cost > 0, t.unitCostKurus != cost { t.unitCostKurus = cost }
        }
    }

    /// Ürünün reçetesini baştan yazar (aynı malzeme birden fazla verilirse toplanır).
    static func saveRecipe(_ template: ProductTemplate, lines: [(Material, Double)], context: ModelContext) {
        for old in template.recipe { context.delete(old) }
        template.recipe = []
        var merged: [PersistentIdentifier: (Material, Double)] = [:]
        for (m, q) in lines where q > 0 && q < maxQuantity {
            let prev = merged[m.persistentModelID]?.1 ?? 0
            merged[m.persistentModelID] = (m, prev + q)
        }
        for (m, q) in merged.values {
            let line = RecipeLine(quantity: q)
            context.insert(line)
            line.template = template
            line.material = m
        }
        template.unitCostKurus = merged.isEmpty ? 0 : recipeCost(template)
    }

    /// Elle hareket: alış/iade +, fire −, sayım ±. Maliyetli alış birim fiyatı ve reçete maliyetlerini günceller.
    @discardableResult
    static func record(_ material: Material, type: MaterialMovementType, quantity: Double, unitCostKurus: Int64 = 0,
                       note: String? = nil, context: ModelContext) -> Bool {
        guard quantity != 0, quantity.isFinite, abs(quantity) < maxQuantity else { return false }
        let delta: Double
        switch type {
        case .purchase, .returned: delta = abs(quantity)
        case .loss, .sale: delta = -abs(quantity)
        case .adjustment: delta = quantity
        }
        material.stock += delta
        let move = MaterialMovement(type: type, delta: delta, unitCostKurus: max(0, unitCostKurus), note: note?.nilIfBlank)
        context.insert(move)
        move.material = material
        if type == .purchase, unitCostKurus > 0 {
            material.unitCostKurus = unitCostKurus
            recomputeCosts(context: context)
        }
        return true
    }

    /// Siparişe ait satış hareketlerini geri alır (stok iade edilir, hareketler silinir).
    static func revert(orderNumber: String, context: ModelContext) {
        let descriptor = FetchDescriptor<MaterialMovement>(predicate: #Predicate { $0.orderNumber == orderNumber })
        guard let moves = try? context.fetch(descriptor) else { return }
        for move in moves {
            move.material?.stock -= move.delta
            context.delete(move)
        }
    }

    /// Siparişin kalemlerine göre reçeteli ürünlerin malzemelerini stoktan düşer. Önce eski hareketleri geri alır.
    /// İptal edilmiş siparişte yalnızca geri alır.
    static func sync(order: Order, context: ModelContext) {
        revert(orderNumber: order.number, context: context)
        guard order.status != .cancelled else { return }
        let lines = order.items.map { ($0.productName, $0.quantity) }
        consume(orderNumber: order.number, items: lines, context: context)
    }

    static func consume(orderNumber: String, items: [(String, Int)], context: ModelContext) {
        guard let templates = try? context.fetch(FetchDescriptor<ProductTemplate>()) else { return }
        let tr = Locale(identifier: "tr_TR")
        func key(_ s: String) -> String { s.trimmingCharacters(in: .whitespacesAndNewlines).lowercased(with: tr) }
        var byName: [String: ProductTemplate] = [:]
        for t in templates where !t.recipe.isEmpty { byName[key(t.name)] = t }
        guard !byName.isEmpty else { return }
        var usage: [PersistentIdentifier: (Material, Double)] = [:]
        for (name, qty) in items where qty > 0 {
            guard let t = byName[key(name)] else { continue }
            for line in t.recipe {
                guard let m = line.material else { continue }
                let prev = usage[m.persistentModelID]?.1 ?? 0
                usage[m.persistentModelID] = (m, prev + line.quantity * Double(qty))
            }
        }
        for (m, amount) in usage.values where amount > 0 {
            m.stock -= amount
            let move = MaterialMovement(type: .sale, delta: -amount, orderNumber: orderNumber)
            context.insert(move)
            move.material = m
        }
    }

    struct ShoppingItem: Identifiable {
        let material: Material
        let suggested: Double
        var id: PersistentIdentifier { material.persistentModelID }
    }

    /// Stoğu azalan malzemeler; öneri: eşiğin iki katına tamamla.
    static func shoppingList(_ materials: [Material]) -> [ShoppingItem] {
        materials.filter(\.isLowStock).map { m in
            let target = (m.lowThreshold ?? 0) * 2
            return ShoppingItem(material: m, suggested: max(target - m.stock, m.stock < 0 ? -m.stock : 0))
        }
    }

    static func shoppingText(_ items: [ShoppingItem]) -> String {
        ([L("materials_shopping_title")] + items.map { item in
            let qty = item.suggested > 0 ? "\(formatQuantity(item.suggested)) \(item.material.unit)" : L("materials_out_of_stock")
            return "- \(item.material.name): \(qty)"
        }).joined(separator: "\n")
    }
}

enum CapacityLevel { case none, ok, near, full }

/// Günlük kapasite hesabı (Android `CapacityPlanner` ile aynı kurallar).
enum CapacityPlanner {
    static let searchDays = 60

    static func level(count: Int, capacity: Int) -> CapacityLevel {
        if capacity <= 0 { return .none }
        if count >= capacity { return .full }
        if count > 0 && (count >= capacity - 1 || count * 10 >= capacity * 8) { return .near }
        return .ok
    }

    /// Gün başına sipariş sayısı (iptal ve `excluding` hariç).
    static func counts(_ orders: [Order], excluding: PersistentIdentifier? = nil) -> [Date: Int] {
        let cal = Calendar.current
        var result: [Date: Int] = [:]
        for o in orders where o.status != .cancelled && o.persistentModelID != excluding {
            result[cal.startOfDay(for: o.deliveryAt), default: 0] += 1
        }
        return result
    }

    /// Seçilen günün yükü; doluysa ileriye doğru ilk boş gün.
    static func dayLoad(_ orders: [Order], day: Date, capacity: Int, excluding: PersistentIdentifier? = nil,
                        now: Date = Date()) -> (count: Int, next: Date?)? {
        guard capacity > 0 else { return nil }
        let cal = Calendar.current
        let map = counts(orders, excluding: excluding)
        let start = cal.startOfDay(for: day)
        let count = map[start] ?? 0
        guard count >= capacity else { return (count, nil) }
        var cursor = max(start, cal.startOfDay(for: now))
        for _ in 0..<searchDays {
            guard let next = cal.date(byAdding: .day, value: 1, to: cursor) else { break }
            cursor = next
            if (map[cursor] ?? 0) < capacity { return (count, cursor) }
        }
        return (count, nil)
    }
}
