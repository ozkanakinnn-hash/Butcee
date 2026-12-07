import SwiftUI
import SwiftData

struct CustomersView: View {
    @Environment(\.modelContext) private var context
    @Query(sort: \Customer.name) private var customers: [Customer]
    @State private var search = ""
    @State private var showAdd = false

    private var filtered: [Customer] {
        let q = search.trimmingCharacters(in: .whitespaces).lowercased()
        guard !q.isEmpty else { return customers }
        let digits = q.filter { $0.isNumber }
        return customers.filter {
            $0.name.lowercased().contains(q) || (!digits.isEmpty && ($0.normalizedPhone ?? "").contains(digits))
        }
    }

    var body: some View {
        NavigationStack {
            ScrollView {
                LazyVStack(spacing: 10) {
                    if customers.isEmpty {
                        EmptyStateView(symbol: "person.2", title: L("customers_empty_title"), message: L("customers_empty_desc"))
                        PrimaryButton(title: L("customers_add"), systemImage: "person.badge.plus") { showAdd = true }
                    } else if filtered.isEmpty {
                        EmptyStateView(symbol: "magnifyingglass", title: L("customers_empty_search_title"), message: L("customers_empty_search_desc"))
                    } else {
                        SectionTitle(text: Lf("customers_total_fmt", "\(customers.count)"))
                        ForEach(filtered) { c in
                            NavigationLink(value: c) { CustomerRow(customer: c) }.buttonStyle(.plain)
                        }
                    }
                }
                .padding(.horizontal, 16)
                .padding(.bottom, 24)
            }
            .screenBackground()
            .navigationTitle(L("customers_title"))
            .searchable(text: $search, prompt: L("customers_search_hint"))
            .navigationDestination(for: Customer.self) { CustomerDetailView(customer: $0) }
            .navigationDestination(for: Order.self) { OrderDetailView(order: $0) }
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button { showAdd = true } label: { Image(systemName: "person.badge.plus") }
                        .accessibilityLabel(L("customers_add"))
                }
            }
            .sheet(isPresented: $showAdd) { CustomerEditSheet(customer: nil) }
        }
    }
}

struct CustomerRow: View {
    let customer: Customer
    var body: some View {
        let open = customer.orders.filter { $0.status != .cancelled }.reduce(Int64(0)) { $0 + $1.remainingKurus }
        SoftCard {
            HStack(spacing: 12) {
                InitialsAvatar(name: customer.name)
                VStack(alignment: .leading, spacing: 2) {
                    Text(customer.name).font(.subheadline.weight(.semibold)).foregroundStyle(Palette.textPrimary)
                    Text(customer.phone?.nilIfBlank ?? L("customers_no_phone"))
                        .font(.caption).foregroundStyle(Palette.textSecondary)
                }
                Spacer()
                VStack(alignment: .trailing, spacing: 2) {
                    Text(Lf("customers_order_count_fmt", "\(customer.orders.count)"))
                        .font(.caption).foregroundStyle(Palette.textSecondary)
                    if open > 0 {
                        Text(Fmt.tl(open)).font(.footnote.weight(.semibold)).foregroundStyle(Palette.warning).monospacedDigit()
                    }
                }
            }
        }
    }
}

struct CustomerEditSheet: View {
    let customer: Customer?
    @Environment(\.modelContext) private var context
    @Environment(\.dismiss) private var dismiss
    @Query private var all: [Customer]
    @State private var name = ""
    @State private var phone = ""
    @State private var address = ""
    @State private var notes = ""
    @State private var error: String?

    var body: some View {
        SheetScaffold(title: customer == nil ? L("customers_new") : L("cdetail_edit_title"),
                      canSave: name.nilIfBlank != nil, onSave: save) {
            SoftCard {
                VStack(alignment: .leading, spacing: 10) {
                    FieldRow(title: L("customers_field_name"), text: $name)
                    FieldRow(title: L("customers_field_phone"), text: $phone, keyboard: .phonePad)
                    FieldRow(title: L("customers_field_address"), text: $address, axis: .vertical)
                    FieldRow(title: L("customers_field_notes"), text: $notes, axis: .vertical)
                    if let error { Text(error).font(.footnote).foregroundStyle(Palette.error) }
                }
            }
        }
        .onAppear {
            if let customer {
                name = customer.name
                phone = customer.phone ?? ""
                address = customer.address ?? ""
                notes = customer.notes ?? ""
            }
        }
    }

    private func save() {
        guard let cleanName = name.nilIfBlank else { return }
        let digits = phone.filter { $0.isNumber }
        if !digits.isEmpty,
           let other = all.first(where: { $0.normalizedPhone == digits && $0.persistentModelID != customer?.persistentModelID }) {
            error = Lf("customers_duplicate_phone_fmt", other.name)
            return
        }
        let target = customer ?? {
            let c = Customer(name: cleanName)
            context.insert(c)
            return c
        }()
        target.name = cleanName
        target.phone = phone.nilIfBlank
        target.address = address.nilIfBlank
        target.notes = notes.nilIfBlank
        try? context.save()
        dismiss()
    }
}

struct CustomerDetailView: View {
    @Environment(\.openURL) private var openURL
    let customer: Customer
    @State private var tab = 0
    @State private var showEdit = false
    @State private var showCreate = false

    private var orders: [Order] { customer.orders.sorted { $0.deliveryAt > $1.deliveryAt } }
    private var payments: [Payment] { customer.orders.flatMap(\.payments).sorted { $0.date > $1.date } }

    var body: some View {
        ScrollView {
            VStack(spacing: 14) {
                SoftCard {
                    VStack(alignment: .leading, spacing: 10) {
                        HStack(spacing: 12) {
                            InitialsAvatar(name: customer.name)
                            VStack(alignment: .leading, spacing: 2) {
                                Text(customer.name).font(.headline)
                                Text(customer.phone?.nilIfBlank ?? L("cdetail_no_phone"))
                                    .font(.subheadline).foregroundStyle(Palette.textSecondary)
                            }
                        }
                        InfoLine(title: L("customers_field_address"), value: customer.address)
                        InfoLine(title: L("customers_field_notes"), value: customer.notes)
                        if customer.phone?.nilIfBlank != nil {
                            HStack(spacing: 10) {
                                SmallActionButton(title: L("cdetail_call"), systemImage: "phone") {
                                    if let url = MessageService.phoneURL(customer.phone) { openURL(url) }
                                }
                                SmallActionButton(title: L("cdetail_whatsapp"), systemImage: "message") {
                                    if let url = MessageService.whatsAppURL(phone: customer.phone, text: "") { openURL(url) }
                                }
                            }
                        }
                    }
                }
                HStack(spacing: 8) {
                    KpiTile(label: L("cdetail_total_orders"), value: "\(customer.orders.count)")
                    KpiTile(label: L("cdetail_total_collected"), value: Fmt.tl(payments.reduce(Int64(0)) { $0 + $1.amountKurus }),
                            color: Palette.success)
                }
                PrimaryButton(title: L("orders_new"), systemImage: "plus") { showCreate = true }
                Picker("", selection: $tab) {
                    Text(Lf("cdetail_orders_tab_fmt", "\(orders.count)")).tag(0)
                    Text(Lf("cdetail_payments_tab_fmt", "\(payments.count)")).tag(1)
                }
                .pickerStyle(.segmented)
                if tab == 0 {
                    if orders.isEmpty {
                        EmptyStateView(symbol: "doc.text", title: L("cdetail_no_orders_title"), message: L("cdetail_no_orders_desc"))
                    }
                    ForEach(orders) { o in
                        NavigationLink(value: o) { OrderRow(order: o) }.buttonStyle(.plain)
                    }
                } else {
                    if payments.isEmpty {
                        EmptyStateView(symbol: "banknote", title: L("cdetail_no_payments_title"), message: L("cdetail_no_payments_desc"))
                    }
                    ForEach(payments) { p in
                        SoftCard {
                            HStack {
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(p.order?.number ?? "-").font(.subheadline.weight(.semibold))
                                    Text("\(p.method.title) • \(Fmt.dateLong(p.date))").font(.caption).foregroundStyle(Palette.textSecondary)
                                }
                                Spacer()
                                Text(Fmt.tl(p.amountKurus)).font(.subheadline.weight(.semibold)).foregroundStyle(Palette.success).monospacedDigit()
                            }
                        }
                    }
                }
            }
            .padding(16)
        }
        .screenBackground()
        .navigationTitle(L("cdetail_title"))
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                Button(L("cdetail_edit")) { showEdit = true }
            }
        }
        .sheet(isPresented: $showEdit) { CustomerEditSheet(customer: customer) }
        .sheet(isPresented: $showCreate) { CreateOrderView(presetCustomer: customer) }
    }
}
