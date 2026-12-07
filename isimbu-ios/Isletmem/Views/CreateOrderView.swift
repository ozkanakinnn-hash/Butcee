import SwiftUI
import SwiftData

private struct ItemDraft: Identifiable {
    let id = UUID()
    var name = ""
    var quantity = 1
    var price = ""
}

struct CreateOrderView: View {
    var editing: Order? = nil
    var repeating: Order? = nil
    var presetCustomer: Customer? = nil
    var presetDate: Date? = nil

    @Environment(\.modelContext) private var context
    @AppStorage(AppSettings.defaultReminderKey) private var defaultReminder = true
    @State private var didPrefill = false
    @Environment(\.dismiss) private var dismiss
    @Query(sort: \Customer.name) private var customers: [Customer]
    @Query(sort: \ProductTemplate.name) private var templates: [ProductTemplate]

    @State private var customerName = ""
    @State private var customerPhone = ""
    @State private var items: [ItemDraft] = [ItemDraft()]
    @State private var color = ""
    @State private var size = ""
    @State private var design = ""
    @State private var customText = ""
    @State private var requests = ""
    @State private var productionNotes = ""
    @State private var deliveryAt = Calendar.current.date(byAdding: .day, value: 1, to: Date()) ?? Date()
    @State private var method: DeliveryMethod = .hand
    @State private var address = ""
    @State private var tracking = ""
    @State private var reminder = true
    @State private var deposit = ""
    @State private var paidInFull = false
    @State private var error: String?

    private var totalKurus: Int64 {
        items.reduce(Int64(0)) { sum, item in
            sum + Int64(item.quantity) * (Fmt.parseTl(item.price) ?? 0)
        }
    }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 14) {
                    customerCard
                    itemsCard
                    detailsCard
                    deliveryCard
                    if editing == nil { paymentCard }
                    if let error {
                        Text(error).font(.footnote).foregroundStyle(Palette.error)
                    }
                    PrimaryButton(title: editing == nil ? L("create_save") : L("create_update"), action: save)
                }
                .padding(16)
            }
            .screenBackground()
            .navigationTitle(editing != nil ? L("create_edit_title") : (repeating != nil ? L("create_repeat_title") : L("orders_new")))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarLeading) { Button(L("action_cancel")) { dismiss() } }
            }
            .onAppear(perform: prefill)
        }
    }

    private func prefill() {
        guard !didPrefill else { return }
        didPrefill = true
        reminder = defaultReminder
        if let c = presetCustomer {
            customerName = c.name
            customerPhone = c.phone ?? ""
        }
        if let d = presetDate {
            deliveryAt = Calendar.current.date(bySettingHour: 12, minute: 0, second: 0, of: d) ?? d
        }
        guard let source = editing ?? repeating else { return }
        customerName = source.customerName
        customerPhone = source.customer?.phone ?? ""
        items = source.items.sorted { $0.sortOrder < $1.sortOrder }.map {
            ItemDraft(name: $0.productName, quantity: $0.quantity, price: Fmt.plain($0.unitPriceKurus))
        }
        if items.isEmpty { items = [ItemDraft()] }
        color = source.productColor ?? ""
        size = source.dimensions ?? ""
        design = source.designModel ?? ""
        customText = source.customText ?? ""
        requests = source.specialRequests ?? ""
        productionNotes = source.productionNotes ?? ""
        method = source.deliveryMethod
        address = source.deliveryAddress ?? ""
        tracking = source.trackingCode ?? ""
        if editing != nil {
            deliveryAt = source.deliveryAt
            reminder = source.reminderEnabled
        }
    }

    private var customerCard: some View {
        SoftCard {
            VStack(alignment: .leading, spacing: 10) {
                Text(L("create_customer")).font(.headline)
                FieldRow(title: L("create_customer_name"), text: $customerName)
                    .disabled(editing != nil)
                FieldRow(title: L("customers_phone"), text: $customerPhone, keyboard: .phonePad)
                    .disabled(editing != nil)
                if editing != nil {
                    Text(L("create_edit_customer_note")).font(.caption).foregroundStyle(Palette.textSecondary)
                } else if !customers.isEmpty {
                    Menu {
                        ForEach(customers) { c in
                            Button(c.name) {
                                customerName = c.name
                                customerPhone = c.phone ?? ""
                            }
                        }
                    } label: {
                        Label(L("create_saved_customers"), systemImage: "person.crop.circle.badge.plus")
                            .font(.subheadline.weight(.semibold))
                    }
                }
            }
        }
    }

    private var itemsCard: some View {
        SoftCard {
            VStack(alignment: .leading, spacing: 10) {
                Text(L("create_contents")).font(.headline)
                if !templates.isEmpty {
                    Menu {
                        ForEach(templates) { t in
                            Button("\(t.name) • \(Fmt.tl(t.defaultPriceKurus))") {
                                let draft = ItemDraft(name: t.name, quantity: 1, price: Fmt.plain(t.defaultPriceKurus))
                                if items.count == 1, items[0].name.isEmpty, items[0].price.isEmpty {
                                    items = [draft]
                                } else {
                                    items.append(draft)
                                }
                            }
                        }
                    } label: {
                        Label(L("create_template"), systemImage: "square.stack").font(.subheadline.weight(.semibold))
                    }
                }
                ForEach($items) { $item in
                    VStack(alignment: .leading, spacing: 8) {
                        FieldRow(title: L("create_product_name"), text: $item.name)
                        HStack(spacing: 10) {
                            Stepper(value: $item.quantity, in: 1...100_000) {
                                Text("×\(item.quantity)").monospacedDigit().fontWeight(.semibold)
                            }
                            FieldRow(title: L("create_unit_price"), text: $item.price, keyboard: .decimalPad)
                        }
                        if items.count > 1 {
                            Button(role: .destructive) {
                                items.removeAll { $0.id == item.id }
                            } label: { Label(L("create_remove_item"), systemImage: "trash").font(.footnote) }
                        }
                    }
                    Divider()
                }
                Button { items.append(ItemDraft()) } label: {
                    Label(L("create_add_item"), systemImage: "plus.circle").font(.subheadline.weight(.semibold))
                }
                HStack {
                    Text(L("create_items_total")).foregroundStyle(Palette.textSecondary)
                    Spacer()
                    Text(Fmt.tl(totalKurus)).font(.headline).monospacedDigit()
                }
            }
        }
    }

    private var detailsCard: some View {
        SoftCard {
            VStack(alignment: .leading, spacing: 10) {
                Text(L("create_custom_details")).font(.headline)
                FieldRow(title: L("create_color"), text: $color)
                FieldRow(title: L("create_size"), text: $size)
                FieldRow(title: L("create_design"), text: $design)
                FieldRow(title: L("create_custom_text"), text: $customText)
                FieldRow(title: L("create_requests"), text: $requests, axis: .vertical)
                FieldRow(title: L("create_production_notes"), text: $productionNotes, axis: .vertical)
            }
        }
    }

    private var deliveryCard: some View {
        SoftCard {
            VStack(alignment: .leading, spacing: 10) {
                Text(L("create_delivery")).font(.headline)
                DatePicker(L("create_delivery_time"), selection: $deliveryAt)
                Picker(L("create_delivery_method"), selection: $method) {
                    ForEach(DeliveryMethod.allCases, id: \.self) { Text($0.title).tag($0) }
                }
                .pickerStyle(.segmented)
                FieldRow(title: L("create_delivery_address"), text: $address, axis: .vertical)
                if method != .hand {
                    FieldRow(title: L("create_tracking"), text: $tracking)
                }
                Toggle(L("create_reminder"), isOn: $reminder).tint(Palette.primary)
            }
        }
    }

    private var paymentCard: some View {
        SoftCard {
            VStack(alignment: .leading, spacing: 10) {
                Text(L("create_payment")).font(.headline)
                HStack {
                    Text(L("create_order_total")).foregroundStyle(Palette.textSecondary)
                    Spacer()
                    Text(Fmt.tl(totalKurus)).fontWeight(.semibold).monospacedDigit()
                }
                Toggle(L("create_paid_in_full"), isOn: $paidInFull).tint(Palette.primary)
                if !paidInFull {
                    FieldRow(title: L("create_deposit"), text: $deposit, keyboard: .decimalPad)
                }
            }
        }
    }

    private func save() {
        let name = customerName.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !name.isEmpty else { error = L("err_customer_name"); return }
        let valid = items.filter { !$0.name.trimmingCharacters(in: .whitespaces).isEmpty }
        guard !valid.isEmpty else { error = L("err_no_items"); return }
        var prepared: [(String, Int, Int64)] = []
        for item in valid {
            guard let price = Fmt.parseTl(item.price) else { error = L("err_price"); return }
            prepared.append((item.name.trimmingCharacters(in: .whitespaces), item.quantity, price))
        }
        let total = prepared.reduce(Int64(0)) { $0 + Int64($1.1) * $1.2 }
        var depositKurus: Int64 = 0
        if paidInFull {
            depositKurus = total
        } else if !deposit.trimmingCharacters(in: .whitespaces).isEmpty {
            guard let d = Fmt.parseTl(deposit) else { error = L("err_deposit"); return }
            guard d <= total else { error = L("err_deposit_exceeds"); return }
            depositKurus = d
        }

        if let order = editing {
            update(order, prepared: prepared)
            return
        }
        let customer = OrderService.findOrCreateCustomer(name: name, phone: customerPhone, context: context)
        let order = Order(number: OrderService.nextOrderNumber(), deliveryAt: deliveryAt)
        order.customer = customer
        order.productColor = color.nilIfBlank
        order.dimensions = size.nilIfBlank
        order.designModel = design.nilIfBlank
        order.customText = customText.nilIfBlank
        order.specialRequests = requests.nilIfBlank
        order.productionNotes = productionNotes.nilIfBlank
        order.deliveryMethod = method
        order.deliveryAddress = address.nilIfBlank
        order.trackingCode = tracking.nilIfBlank
        order.reminderEnabled = reminder
        context.insert(order)

        for (index, p) in prepared.enumerated() {
            let item = OrderItem(productName: p.0, quantity: p.1, unitPriceKurus: p.2, sortOrder: index)
            item.order = order
            context.insert(item)
        }
        let first = StatusEvent(from: nil, to: .new)
        first.order = order
        context.insert(first)
        if depositKurus > 0 {
            OrderService.addPayment(order, amount: depositKurus, method: paidInFull ? .cash : .deposit, note: nil, context: context)
        }
        try? context.save()
        if reminder {
            Task {
                _ = await ReminderService.requestPermission()
                ReminderService.schedule(order: order)
            }
        }
        dismiss()
    }

    private func applyDetails(_ order: Order) {
        order.productColor = color.nilIfBlank
        order.dimensions = size.nilIfBlank
        order.designModel = design.nilIfBlank
        order.customText = customText.nilIfBlank
        order.specialRequests = requests.nilIfBlank
        order.productionNotes = productionNotes.nilIfBlank
        order.deliveryMethod = method
        order.deliveryAddress = address.nilIfBlank
        order.trackingCode = tracking.nilIfBlank
        order.reminderEnabled = reminder
        order.deliveryAt = deliveryAt
        order.updatedAt = Date()
    }

    private func update(_ order: Order, prepared: [(String, Int, Int64)]) {
        applyDetails(order)
        for old in order.items { context.delete(old) }
        for (index, p) in prepared.enumerated() {
            let item = OrderItem(productName: p.0, quantity: p.1, unitPriceKurus: p.2, sortOrder: index)
            item.order = order
            context.insert(item)
        }
        try? context.save()
        if reminder {
            Task { _ = await ReminderService.requestPermission(); ReminderService.schedule(order: order) }
        } else {
            ReminderService.cancel(order: order)
        }
        dismiss()
    }
}

extension String {
    var nilIfBlank: String? {
        let t = trimmingCharacters(in: .whitespacesAndNewlines)
        return t.isEmpty ? nil : t
    }
}
