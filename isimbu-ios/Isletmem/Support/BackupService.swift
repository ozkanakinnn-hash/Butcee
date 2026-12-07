import Foundation
import SwiftData
import SwiftUI
import UniformTypeIdentifiers

/// JSON yedek biçimi (sürümlü). Satın alma durumu yedeğe girmez.
struct BackupFile: Codable {
    struct CustomerDTO: Codable { var key: Int; var name: String; var phone: String?; var address: String?; var notes: String?; var createdAt: Date }
    struct ItemDTO: Codable { var productName: String; var quantity: Int; var unitPriceKurus: Int64; var sortOrder: Int }
    struct PaymentDTO: Codable { var amountKurus: Int64; var date: Date; var method: String; var note: String? }
    struct CostDTO: Codable { var category: String; var amountKurus: Int64; var note: String?; var createdAt: Date }
    struct StepDTO: Codable { var title: String; var isDone: Bool; var sortOrder: Int }
    struct EventDTO: Codable { var from: String?; var to: String; var changedAt: Date }
    struct OrderDTO: Codable {
        var number: String; var customerKey: Int?; var status: String; var deliveryAt: Date; var reminderEnabled: Bool
        var notes: String?; var isArchived: Bool; var createdAt: Date; var updatedAt: Date
        var productColor: String?; var dimensions: String?; var designModel: String?; var customText: String?
        var specialRequests: String?; var productionNotes: String?; var deliveryMethod: String
        var deliveryAddress: String?; var trackingCode: String?
        var items: [ItemDTO]; var payments: [PaymentDTO]; var costs: [CostDTO]; var checklist: [StepDTO]; var history: [EventDTO]
    }
    struct TemplateDTO: Codable { var name: String; var defaultPriceKurus: Int64 }

    var format = "isletmem-ios-backup"
    var version = 1
    var exportedAt = Date()
    var orderSequence: Int
    var customers: [CustomerDTO]
    var orders: [OrderDTO]
    var templates: [TemplateDTO]
}

enum BackupError: Error { case invalidFormat }

enum BackupService {
    private static var encoder: JSONEncoder {
        let e = JSONEncoder()
        e.dateEncodingStrategy = .iso8601
        e.outputFormatting = [.prettyPrinted, .sortedKeys]
        return e
    }

    private static var decoder: JSONDecoder {
        let d = JSONDecoder()
        d.dateDecodingStrategy = .iso8601
        return d
    }

    static func export(context: ModelContext) throws -> Data {
        let customers = try context.fetch(FetchDescriptor<Customer>())
        let orders = try context.fetch(FetchDescriptor<Order>())
        let templates = try context.fetch(FetchDescriptor<ProductTemplate>())
        var keys: [PersistentIdentifier: Int] = [:]
        let cDTO = customers.enumerated().map { i, c -> BackupFile.CustomerDTO in
            keys[c.persistentModelID] = i
            return .init(key: i, name: c.name, phone: c.phone, address: c.address, notes: c.notes, createdAt: c.createdAt)
        }
        let oDTO: [BackupFile.OrderDTO] = orders.map { o in
            BackupFile.OrderDTO(
                number: o.number, customerKey: o.customer.flatMap { keys[$0.persistentModelID] }, status: o.statusRaw,
                deliveryAt: o.deliveryAt, reminderEnabled: o.reminderEnabled, notes: o.notes, isArchived: o.isArchived,
                createdAt: o.createdAt, updatedAt: o.updatedAt, productColor: o.productColor, dimensions: o.dimensions,
                designModel: o.designModel, customText: o.customText, specialRequests: o.specialRequests,
                productionNotes: o.productionNotes, deliveryMethod: o.deliveryMethodRaw, deliveryAddress: o.deliveryAddress,
                trackingCode: o.trackingCode,
                items: o.items.map { BackupFile.ItemDTO(productName: $0.productName, quantity: $0.quantity, unitPriceKurus: $0.unitPriceKurus, sortOrder: $0.sortOrder) },
                payments: o.payments.map { BackupFile.PaymentDTO(amountKurus: $0.amountKurus, date: $0.date, method: $0.methodRaw, note: $0.note) },
                costs: o.costs.map { BackupFile.CostDTO(category: $0.categoryRaw, amountKurus: $0.amountKurus, note: $0.note, createdAt: $0.createdAt) },
                checklist: o.checklist.map { BackupFile.StepDTO(title: $0.title, isDone: $0.isDone, sortOrder: $0.sortOrder) },
                history: o.history.map { BackupFile.EventDTO(from: $0.fromRaw, to: $0.toRaw, changedAt: $0.changedAt) }
            )
        }
        let file = BackupFile(
            orderSequence: UserDefaults.standard.integer(forKey: "order_sequence"),
            customers: cDTO, orders: oDTO,
            templates: templates.map { BackupFile.TemplateDTO(name: $0.name, defaultPriceKurus: $0.defaultPriceKurus) }
        )
        return try encoder.encode(file)
    }

    /// Mevcut verileri yedektekilerle değiştirir.
    static func restore(_ data: Data, context: ModelContext) throws {
        let file = try decoder.decode(BackupFile.self, from: data)
        guard file.format == "isletmem-ios-backup", file.version <= 1 else { throw BackupError.invalidFormat }

        for o in try context.fetch(FetchDescriptor<Order>()) { ReminderService.cancel(order: o); context.delete(o) }
        for c in try context.fetch(FetchDescriptor<Customer>()) { context.delete(c) }
        for t in try context.fetch(FetchDescriptor<ProductTemplate>()) { context.delete(t) }

        var customers: [Int: Customer] = [:]
        for dto in file.customers {
            let c = Customer(name: dto.name, phone: dto.phone, address: dto.address, notes: dto.notes)
            c.createdAt = dto.createdAt
            context.insert(c)
            customers[dto.key] = c
        }
        for dto in file.orders {
            let o = Order(number: dto.number, deliveryAt: dto.deliveryAt)
            o.statusRaw = dto.status
            o.reminderEnabled = dto.reminderEnabled
            o.notes = dto.notes
            o.isArchived = dto.isArchived
            o.createdAt = dto.createdAt
            o.updatedAt = dto.updatedAt
            o.productColor = dto.productColor
            o.dimensions = dto.dimensions
            o.designModel = dto.designModel
            o.customText = dto.customText
            o.specialRequests = dto.specialRequests
            o.productionNotes = dto.productionNotes
            o.deliveryMethodRaw = dto.deliveryMethod
            o.deliveryAddress = dto.deliveryAddress
            o.trackingCode = dto.trackingCode
            context.insert(o)
            o.customer = dto.customerKey.flatMap { customers[$0] }
            for i in dto.items {
                let item = OrderItem(productName: i.productName, quantity: i.quantity, unitPriceKurus: i.unitPriceKurus, sortOrder: i.sortOrder)
                context.insert(item); item.order = o
            }
            for p in dto.payments {
                let pay = Payment(amountKurus: p.amountKurus, date: p.date, method: PaymentMethod(rawValue: p.method) ?? .other, note: p.note)
                context.insert(pay); pay.order = o
            }
            for c in dto.costs {
                let cost = CostEntry(category: CostCategory(rawValue: c.category) ?? .other, amountKurus: c.amountKurus, note: c.note)
                cost.createdAt = c.createdAt
                context.insert(cost); cost.order = o
            }
            for s in dto.checklist {
                let step = ChecklistItem(title: s.title, sortOrder: s.sortOrder)
                step.isDone = s.isDone
                context.insert(step); step.order = o
            }
            for e in dto.history {
                let ev = StatusEvent(from: e.from.flatMap(OrderStatus.init(rawValue:)), to: OrderStatus(rawValue: e.to) ?? .new)
                ev.changedAt = e.changedAt
                context.insert(ev); ev.order = o
            }
        }
        for t in file.templates { context.insert(ProductTemplate(name: t.name, defaultPriceKurus: t.defaultPriceKurus)) }
        let seq = UserDefaults.standard.integer(forKey: "order_sequence")
        UserDefaults.standard.set(max(seq, file.orderSequence), forKey: "order_sequence")
        try context.save()
        for o in try context.fetch(FetchDescriptor<Order>()) where !o.isArchived { ReminderService.schedule(order: o) }
    }
}

/// "Dosyalara kaydet" için yedek belgesi.
struct BackupDocument: FileDocument {
    static var readableContentTypes: [UTType] { [.json] }
    var data: Data
    init(data: Data) { self.data = data }
    init(configuration: ReadConfiguration) throws {
        guard let d = configuration.file.regularFileContents else { throw BackupError.invalidFormat }
        data = d
    }
    func fileWrapper(configuration: WriteConfiguration) throws -> FileWrapper { FileWrapper(regularFileWithContents: data) }
}
