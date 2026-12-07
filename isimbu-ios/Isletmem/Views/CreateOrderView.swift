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
    /// Yalnızca DEBUG ekran görüntüsü: açılışta bu mesajı "mesajdan doldur" ile uygular.
    var demoMessage: String? = nil

    @Environment(\.modelContext) private var context
    @AppStorage(AppSettings.defaultReminderKey) private var defaultReminder = true
    @State private var didPrefill = false
    @Environment(\.dismiss) private var dismiss
    @Query(sort: \Customer.name) private var customers: [Customer]
    @Query(sort: \ProductTemplate.name) private var templates: [ProductTemplate]
    @Query private var allOrders: [Order]
    @AppStorage(AppSettings.dailyCapacityKey) private var dailyCapacity = 0
    @State private var showImport = false
    @ObservedObject private var pro = ProStore.shared
    /// Açıldığı andaki sınır durumu (kaydedince sayaç artınca ekran değişmesin).
    @State private var openedBlocked: Bool?
    @State private var imported = false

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

    private var activeCount: Int { allOrders.filter { !$0.isArchived && $0.status.isActive }.count }

    private var blocked: Bool {
        editing == nil && !pro.isPro && (openedBlocked ?? !pro.canAddOrder(activeCount: activeCount))
    }

    var body: some View {
        if blocked {
            PaywallView(reason: Lf("pro_reason_orders_fmt", "\(ProStore.freeActiveOrders)"))
        } else {
            form.onAppear { if openedBlocked == nil { openedBlocked = false } }
        }
    }

    private var form: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 14) {
                    if editing == nil { importCard }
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
            .task {
                if let demoMessage, !imported { applyMessage(demoMessage) }
            }
            .sheet(isPresented: $showImport) {
                MessageImportSheet { text in applyMessage(text) }
            }
        }
    }

    // MARK: Mesajdan doldur

    private var importCard: some View {
        Button { showImport = true } label: {
            HStack(spacing: 12) {
                Image(systemName: imported ? "checkmark.circle.fill" : "text.bubble")
                    .font(.title3).foregroundStyle(Palette.primary)
                VStack(alignment: .leading, spacing: 2) {
                    Text(imported ? L("import_banner_title") : L("import_message_title"))
                        .font(.subheadline.weight(.semibold)).foregroundStyle(Palette.textPrimary)
                    Text(imported ? L("import_banner_desc") : L("import_message_desc"))
                        .font(.caption).foregroundStyle(Palette.textSecondary)
                        .multilineTextAlignment(.leading)
                }
                Spacer(minLength: 0)
            }
            .padding(14)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(Palette.primarySoft)
            .clipShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
        }
        .buttonStyle(.plain)
        .accessibilityIdentifier("import_message_button")
    }

    private func applyMessage(_ text: String) {
        let parsed = OrderMessageParser.parse(text, templateNames: templates.map(\.name))
        guard !parsed.isEmpty else { error = L("import_nothing_found"); return }
        error = nil
        if customerName.nilIfBlank == nil, let name = parsed.customerName { customerName = name }
        if customerPhone.nilIfBlank == nil, let phone = parsed.phone { customerPhone = phone }
        if !parsed.items.isEmpty {
            let drafts: [ItemDraft] = parsed.items.map { p in
                let t = templates.first { $0.name == p.templateName }
                return ItemDraft(name: p.name, quantity: p.quantity, price: t.map { Fmt.plain($0.defaultPriceKurus) } ?? "")
            }
            let existing = items.filter { $0.name.nilIfBlank != nil }
            items = existing + drafts
        }
        let cal = Calendar.current
        if let day = parsed.date {
            let comps = cal.dateComponents([.hour, .minute], from: deliveryAt)
            deliveryAt = cal.date(bySettingHour: parsed.hour ?? comps.hour ?? 12, minute: parsed.minute ?? comps.minute ?? 0,
                                  second: 0, of: day) ?? day
        } else if let h = parsed.hour {
            deliveryAt = cal.date(bySettingHour: h, minute: parsed.minute ?? 0, second: 0, of: deliveryAt) ?? deliveryAt
        }
        if let a = parsed.address, address.nilIfBlank == nil {
            address = a
            if method == .hand { method = .courier }
        }
        let note = L("import_message_prefix") + ":\n" + parsed.body
        requests = requests.nilIfBlank.map { $0 + "\n\n" + note } ?? note
        imported = true
    }

    // MARK: Kapasite

    @ViewBuilder
    private var capacityNotice: some View {
        if let load = CapacityPlanner.dayLoad(allOrders, day: deliveryAt, capacity: dailyCapacity,
                                              excluding: editing?.persistentModelID) {
            let level = CapacityPlanner.level(count: load.count, capacity: dailyCapacity)
            let color: Color = level == .full ? Palette.error : (level == .near ? Palette.warning : Palette.textSecondary)
            VStack(alignment: .leading, spacing: 6) {
                Text(level == .full ? Lf("capacity_full_fmt", "\(load.count)", "\(dailyCapacity)")
                     : level == .near ? Lf("capacity_near_fmt", "\(load.count)", "\(dailyCapacity)")
                     : Lf("capacity_ok_fmt", "\(load.count)", "\(dailyCapacity)"))
                    .font(.caption.weight(.semibold)).foregroundStyle(color)
                if level == .full, let next = load.next {
                    Button {
                        let comps = Calendar.current.dateComponents([.hour, .minute], from: deliveryAt)
                        deliveryAt = Calendar.current.date(bySettingHour: comps.hour ?? 12, minute: comps.minute ?? 0, second: 0, of: next) ?? next
                    } label: {
                        Label(Lf("capacity_next_free_fmt", Fmt.dateLong(next)), systemImage: "calendar.badge.checkmark")
                            .font(.caption.weight(.semibold))
                    }
                    .accessibilityIdentifier("capacity_next_free_day")
                }
            }
            .padding(10)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(color.opacity(0.1))
            .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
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
                capacityNotice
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
        MaterialService.consume(orderNumber: order.number, items: prepared.map { ($0.0, $0.1) }, context: context)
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
        MaterialService.revert(orderNumber: order.number, context: context)
        if order.status != .cancelled {
            MaterialService.consume(orderNumber: order.number, items: prepared.map { ($0.0, $0.1) }, context: context)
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

/// "Mesajdan doldur" penceresi: metni yapıştır, cihaz üstünde ayrıştır.
struct MessageImportSheet: View {
    var onImport: (String) -> Void
    @Environment(\.dismiss) private var dismiss
    @State private var text = ""

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 12) {
                    Text(L("import_dialog_hint")).font(.caption).foregroundStyle(Palette.textSecondary)
                    PasteButton(payloadType: String.self) { strings in
                        if let first = strings.first {
                            Task { @MainActor in text = String(first.prefix(OrderMessageParser.maxInput)) }
                        }
                    }
                    .tint(Palette.primary)
                    TextField(L("import_dialog_placeholder"), text: $text, axis: .vertical)
                        .lineLimit(6...14)
                        .padding(12)
                        .background(Palette.surfaceSecondary)
                        .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                        .onChange(of: text) { _, new in
                            if new.count > OrderMessageParser.maxInput { text = String(new.prefix(OrderMessageParser.maxInput)) }
                        }
                    PrimaryButton(title: L("import_fill"), systemImage: "wand.and.stars") {
                        onImport(text)
                        dismiss()
                    }
                    .disabled(text.nilIfBlank == nil)
                    .opacity(text.nilIfBlank == nil ? 0.5 : 1)
                }
                .padding(16)
            }
            .screenBackground()
            .navigationTitle(L("import_message_title"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarLeading) { Button(L("action_cancel")) { dismiss() } }
            }
        }
    }
}
