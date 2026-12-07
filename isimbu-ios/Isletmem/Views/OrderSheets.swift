import SwiftUI
import SwiftData

/// Sayfa iskeleti: başlık, iptal ve kaydet düğmeleri.
struct SheetScaffold<Content: View>: View {
    let title: String
    var saveTitle: String = L("action_save")
    var canSave: Bool = true
    let onSave: () -> Void
    @ViewBuilder var content: () -> Content
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 14) { content() }.padding(16)
            }
            .screenBackground()
            .navigationTitle(title)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarLeading) { Button(L("action_cancel")) { dismiss() } }
                ToolbarItem(placement: .topBarTrailing) {
                    Button(saveTitle, action: onSave).fontWeight(.semibold).disabled(!canSave)
                }
            }
        }
        .presentationDetents([.medium, .large])
    }
}

struct PaymentSheet: View {
    let order: Order
    @Environment(\.modelContext) private var context
    @Environment(\.dismiss) private var dismiss
    @State private var amount = ""
    @State private var method: PaymentMethod = .cash
    @State private var note = ""
    @State private var error: String?
    @State private var overpayConfirmed = false

    private var parsed: Int64? { Fmt.parseTl(amount) }
    private var isOverpay: Bool { (parsed ?? 0) > order.remainingKurus }

    var body: some View {
        SheetScaffold(title: L("detail_add_payment"), onSave: save) {
            SoftCard {
                VStack(alignment: .leading, spacing: 10) {
                    FieldRow(title: L("detail_amount"), text: $amount, keyboard: .decimalPad)
                    if order.remainingKurus > 0 {
                        Button(Lf("detail_add_remaining_fmt", Fmt.tl(order.remainingKurus))) {
                            amount = Fmt.plain(order.remainingKurus)
                        }
                        .font(.subheadline.weight(.semibold))
                    }
                    Picker(L("detail_payment_method"), selection: $method) {
                        ForEach(PaymentMethod.allCases, id: \.self) { Text($0.title).tag($0) }
                    }
                    FieldRow(title: L("detail_note_optional"), text: $note)
                    if isOverpay, let p = parsed, p > 0 {
                        Text(Lf("detail_overpay_warning_fmt", Fmt.tl(p), Fmt.tl(order.remainingKurus)))
                            .font(.footnote).foregroundStyle(Palette.warning)
                        Toggle(L("detail_overpay_confirm"), isOn: $overpayConfirmed).tint(Palette.warning)
                    }
                    if let error { Text(error).font(.footnote).foregroundStyle(Palette.error) }
                }
            }
        }
    }

    private func save() {
        guard let value = parsed else { error = L("err_amount_invalid"); return }
        guard value > 0 else { error = L("err_amount_zero"); return }
        if isOverpay && !overpayConfirmed { error = L("err_overpay_confirm"); return }
        OrderService.addPayment(order, amount: value, method: method, note: note.nilIfBlank, context: context)
        try? context.save()
        dismiss()
    }
}

struct CostSheet: View {
    let order: Order
    @Environment(\.modelContext) private var context
    @Environment(\.dismiss) private var dismiss
    @State private var amount = ""
    @State private var category: CostCategory = .rawMaterial
    @State private var note = ""
    @State private var error: String?

    var body: some View {
        SheetScaffold(title: L("detail_add_cost"), onSave: save) {
            SoftCard {
                VStack(alignment: .leading, spacing: 10) {
                    Picker(L("detail_cost_category"), selection: $category) {
                        ForEach(CostCategory.allCases, id: \.self) { Text($0.title).tag($0) }
                    }
                    FieldRow(title: L("detail_amount"), text: $amount, keyboard: .decimalPad)
                    FieldRow(title: L("detail_note_optional"), text: $note)
                    if let error { Text(error).font(.footnote).foregroundStyle(Palette.error) }
                }
            }
        }
    }

    private func save() {
        guard let value = Fmt.parseTl(amount) else { error = L("err_amount_invalid"); return }
        guard value > 0 else { error = L("err_amount_zero"); return }
        OrderService.addCost(order, category: category, amount: value, note: note.nilIfBlank, context: context)
        try? context.save()
        dismiss()
    }
}

struct ChecklistStepSheet: View {
    let order: Order
    @Environment(\.modelContext) private var context
    @Environment(\.dismiss) private var dismiss
    @State private var title = ""

    var body: some View {
        SheetScaffold(title: L("detail_add_step"), saveTitle: L("action_add"), canSave: title.nilIfBlank != nil, onSave: {
            OrderService.addChecklistItem(order, title: title, context: context)
            try? context.save()
            dismiss()
        }) {
            SoftCard { FieldRow(title: L("detail_step_title"), text: $title) }
        }
    }
}

struct DeliveryEditSheet: View {
    let order: Order
    @Environment(\.modelContext) private var context
    @Environment(\.dismiss) private var dismiss
    @State private var deliveryAt = Date()
    @State private var method: DeliveryMethod = .hand
    @State private var address = ""
    @State private var tracking = ""

    var body: some View {
        SheetScaffold(title: L("detail_edit_delivery"), onSave: save) {
            SoftCard {
                VStack(alignment: .leading, spacing: 10) {
                    DatePicker(L("create_delivery_time"), selection: $deliveryAt)
                    Picker(L("create_delivery_method"), selection: $method) {
                        ForEach(DeliveryMethod.allCases, id: \.self) { Text($0.title).tag($0) }
                    }
                    .pickerStyle(.segmented)
                    FieldRow(title: L("create_delivery_address"), text: $address, axis: .vertical)
                    FieldRow(title: L("create_tracking"), text: $tracking)
                }
            }
        }
        .onAppear {
            deliveryAt = order.deliveryAt
            method = order.deliveryMethod
            address = order.deliveryAddress ?? ""
            tracking = order.trackingCode ?? ""
        }
    }

    private func save() {
        order.deliveryAt = deliveryAt
        order.deliveryMethod = method
        order.deliveryAddress = address.nilIfBlank
        order.trackingCode = tracking.nilIfBlank
        order.updatedAt = Date()
        try? context.save()
        ReminderService.schedule(order: order)
        dismiss()
    }
}

struct MessageSheet: View {
    let order: Order
    @Environment(\.dismiss) private var dismiss
    @Environment(\.openURL) private var openURL
    @State private var template: MessageTemplate = .received
    @State private var text = ""

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 14) {
                    Text(L("msg_pick_template")).font(.subheadline).foregroundStyle(Palette.textSecondary)
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 8) {
                            ForEach(MessageTemplate.allCases) { t in
                                ChipButton(title: t.title, selected: t == template) {
                                    template = t
                                    text = MessageService.message(t, order: order)
                                }
                            }
                        }
                    }
                    SoftCard {
                        VStack(alignment: .leading, spacing: 6) {
                            Text(L("msg_preview")).font(.caption).foregroundStyle(Palette.textSecondary)
                            TextField("", text: $text, axis: .vertical).lineLimit(4...16)
                        }
                    }
                    if let url = MessageService.whatsAppURL(phone: order.customer?.phone, text: text) {
                        PrimaryButton(title: L("msg_send_whatsapp"), systemImage: "paperplane") { openURL(url) }
                    } else {
                        Text(L("msg_no_phone")).font(.footnote).foregroundStyle(Palette.warning)
                    }
                    ShareLink(item: text) {
                        Label(L("msg_share"), systemImage: "square.and.arrow.up")
                            .font(.subheadline.weight(.semibold))
                            .frame(maxWidth: .infinity, minHeight: 44)
                    }
                }
                .padding(16)
            }
            .screenBackground()
            .navigationTitle(L("detail_send_message"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarLeading) { Button(L("action_close")) { dismiss() } }
            }
        }
        .onAppear {
            template = MessageTemplate.forStatus(order.status)
            text = MessageService.message(template, order: order)
        }
    }
}

struct ChipButton: View {
    let title: String
    let selected: Bool
    let action: () -> Void
    var body: some View {
        Button(action: action) {
            Text(title)
                .font(.subheadline.weight(selected ? .semibold : .medium))
                .padding(.horizontal, 14).padding(.vertical, 8)
                .foregroundStyle(selected ? Color.white : Palette.textPrimary)
                .background(selected ? Palette.primary : Palette.surface)
                .clipShape(Capsule())
                .overlay(Capsule().stroke(selected ? Palette.primary : Palette.border, lineWidth: 0.75))
        }
        .buttonStyle(.plain)
    }
}
