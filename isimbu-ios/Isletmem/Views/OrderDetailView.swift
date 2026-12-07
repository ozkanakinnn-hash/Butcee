import SwiftUI
import SwiftData

struct OrderDetailView: View {
    @Environment(\.modelContext) private var context
    @Environment(\.dismiss) private var dismiss
    @Environment(\.openURL) private var openURL
    @AppStorage(AppSettings.businessNameKey) private var businessName = ""
    @Bindable var order: Order

    @State private var pendingStatus: OrderStatus?
    @State private var showStatusPicker = false
    @State private var showPayment = false
    @State private var showCost = false
    @State private var showStep = false
    @State private var showDelivery = false
    @State private var showMessage = false
    @State private var showEdit = false
    @State private var showRepeat = false
    @State private var confirmCancel = false
    @State private var confirmDelete = false
    @State private var confirmArchive = false
    @State private var paymentToDelete: Payment?
    @State private var costToDelete: CostEntry?
    @State private var toast: String?

    var body: some View {
        ScrollView {
            VStack(spacing: 14) {
                headerCard
                statusCard
                itemsCard
                paymentsCard
                profitCard
                checklistCard
                if hasPersonalization { personalizationCard }
                deliveryCard
                historyCard
                actionsCard
            }
            .padding(16)
        }
        .screenBackground()
        .navigationTitle(order.number)
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                Menu {
                    Button { showEdit = true } label: { Label(L("detail_edit"), systemImage: "pencil") }
                    Button { showRepeat = true } label: { Label(L("detail_repeat"), systemImage: "arrow.triangle.2.circlepath") }
                    if order.isArchived {
                        Button { OrderService.setArchived(order, false); save() } label: {
                            Label(L("archive_unarchive"), systemImage: "tray.and.arrow.up")
                        }
                    } else {
                        Button { confirmArchive = true } label: { Label(L("detail_archive"), systemImage: "archivebox") }
                    }
                    if order.status != .cancelled {
                        Button(role: .destructive) { confirmCancel = true } label: {
                            Label(L("detail_cancel_order"), systemImage: "xmark.circle")
                        }
                    }
                    Button(role: .destructive) { confirmDelete = true } label: { Label(L("detail_delete"), systemImage: "trash") }
                } label: { Image(systemName: "ellipsis.circle") }
            }
        }
        .sheet(isPresented: $showPayment) { PaymentSheet(order: order) }
        .sheet(isPresented: $showCost) { CostSheet(order: order) }
        .sheet(isPresented: $showStep) { ChecklistStepSheet(order: order) }
        .sheet(isPresented: $showDelivery) { DeliveryEditSheet(order: order) }
        .sheet(isPresented: $showMessage) { MessageSheet(order: order) }
        .sheet(isPresented: $showEdit) { CreateOrderView(editing: order) }
        .sheet(isPresented: $showRepeat) { CreateOrderView(repeating: order) }
        .confirmationDialog(L("detail_pick_status"), isPresented: $showStatusPicker, titleVisibility: .visible) {
            ForEach(OrderStatus.workflow.filter { $0 != order.status }, id: \.self) { status in
                Button("\(status.step). \(status.title)") { pendingStatus = status }
            }
        }
        .alert(L("detail_status_change"), isPresented: Binding(get: { pendingStatus != nil }, set: { if !$0 { pendingStatus = nil } })) {
            Button(L("action_confirm")) {
                if let s = pendingStatus { OrderService.advance(order, to: s, context: context); save() }
                pendingStatus = nil
            }
            Button(L("action_cancel"), role: .cancel) { pendingStatus = nil }
        } message: {
            Text(Lf("detail_status_confirm_fmt", order.number, pendingStatus?.title ?? ""))
        }
        .alert(L("detail_cancel_order"), isPresented: $confirmCancel) {
            Button(L("detail_cancel_yes"), role: .destructive) {
                OrderService.advance(order, to: .cancelled, context: context); save()
            }
            Button(L("detail_cancel_no"), role: .cancel) {}
        } message: {
            Text(Lf("detail_cancel_confirm_fmt", order.customerName, order.number))
        }
        .alert(L("detail_archive_title"), isPresented: $confirmArchive) {
            Button(L("detail_archive")) { OrderService.setArchived(order, true); save() }
            Button(L("action_cancel"), role: .cancel) {}
        } message: { Text(L("detail_archive_desc")) }
        .alert(L("detail_delete_title"), isPresented: $confirmDelete) {
            Button(L("detail_delete"), role: .destructive) {
                OrderService.delete(order, context: context); save(); dismiss()
            }
            Button(L("action_cancel"), role: .cancel) {}
        } message: { Text(Lf("detail_delete_confirm_fmt", order.number)) }
        .alert(L("detail_delete_payment"), isPresented: Binding(get: { paymentToDelete != nil }, set: { if !$0 { paymentToDelete = nil } })) {
            Button(L("detail_delete"), role: .destructive) {
                if let p = paymentToDelete { context.delete(p); order.updatedAt = Date(); save() }
                paymentToDelete = nil
            }
            Button(L("action_cancel"), role: .cancel) { paymentToDelete = nil }
        } message: { Text(Lf("detail_delete_payment_fmt", Fmt.tl(paymentToDelete?.amountKurus ?? 0))) }
        .alert(L("detail_delete_cost"), isPresented: Binding(get: { costToDelete != nil }, set: { if !$0 { costToDelete = nil } })) {
            Button(L("detail_delete"), role: .destructive) {
                if let c = costToDelete { context.delete(c); order.updatedAt = Date(); save() }
                costToDelete = nil
            }
            Button(L("action_cancel"), role: .cancel) { costToDelete = nil }
        } message: {
            Text(Lf("detail_delete_cost_fmt", costToDelete?.category.title ?? "", Fmt.tl(costToDelete?.amountKurus ?? 0)))
        }
        .overlay(alignment: .bottom) {
            if let toast {
                Text(toast)
                    .font(.footnote.weight(.semibold))
                    .padding(.horizontal, 16).padding(.vertical, 10)
                    .background(.ultraThinMaterial, in: Capsule())
                    .padding(.bottom, 20)
                    .transition(.move(edge: .bottom).combined(with: .opacity))
            }
        }
    }

    private func save() { try? context.save() }

    private func copy(_ text: String, message: String) {
        UIPasteboard.general.string = text
        withAnimation { toast = message }
        Task {
            try? await Task.sleep(nanoseconds: 1_800_000_000)
            withAnimation { toast = nil }
        }
    }

    // MARK: Kartlar

    private var headerCard: some View {
        SoftCard {
            VStack(alignment: .leading, spacing: 10) {
                HStack(spacing: 12) {
                    InitialsAvatar(name: order.customerName)
                    VStack(alignment: .leading, spacing: 2) {
                        Text(order.customerName).font(.headline).foregroundStyle(Palette.textPrimary)
                        Text(order.customer?.phone ?? L("customers_no_phone"))
                            .font(.subheadline).foregroundStyle(Palette.textSecondary)
                    }
                    Spacer()
                    BadgeView(text: order.status.title, kind: order.status.badgeKind)
                }
                HStack(spacing: 8) {
                    Label(Fmt.dateTime(order.deliveryAt), systemImage: "calendar")
                        .font(.subheadline).foregroundStyle(order.isOverdue ? Palette.error : Palette.textSecondary)
                    if order.isArchived { BadgeView(text: L("archive_badge"), kind: .neutral) }
                    if order.isOverdue { BadgeView(text: L("badge_overdue"), kind: .error) }
                }
                if order.customer?.phone?.nilIfBlank != nil {
                    HStack(spacing: 10) {
                        SmallActionButton(title: L("cdetail_call"), systemImage: "phone") {
                            if let url = MessageService.phoneURL(order.customer?.phone) { openURL(url) }
                        }
                        SmallActionButton(title: L("cdetail_whatsapp"), systemImage: "message") { showMessage = true }
                    }
                }
            }
        }
    }

    private var statusCard: some View {
        SoftCard {
            VStack(alignment: .leading, spacing: 12) {
                Text(L("detail_status")).font(.headline)
                if order.status == .cancelled {
                    Text(L("detail_cancelled_note")).foregroundStyle(Palette.error).font(.subheadline)
                } else {
                    StatusProgress(status: order.status)
                    if let next = order.status.next, let title = order.status.nextActionTitle {
                        PrimaryButton(title: title, systemImage: "arrow.right.circle") {
                            OrderService.advance(order, to: next, context: context); save()
                        }
                    }
                    Button { showStatusPicker = true } label: {
                        Label(L("detail_pick_status"), systemImage: "list.number").font(.subheadline.weight(.semibold))
                    }
                }
            }
        }
    }

    private var itemsCard: some View {
        SoftCard {
            VStack(alignment: .leading, spacing: 10) {
                Text(L("detail_items")).font(.headline)
                ForEach(order.items.sorted { $0.sortOrder < $1.sortOrder }) { item in
                    HStack(alignment: .top) {
                        VStack(alignment: .leading, spacing: 2) {
                            Text(item.productName).font(.subheadline.weight(.semibold))
                            Text(Lf("detail_qty_price_fmt", "\(item.quantity)", Fmt.tl(item.unitPriceKurus)))
                                .font(.caption).foregroundStyle(Palette.textSecondary).monospacedDigit()
                        }
                        Spacer()
                        Text(Fmt.tl(item.lineTotalKurus)).font(.subheadline.weight(.semibold)).monospacedDigit()
                    }
                }
                Divider()
                AmountRow(title: L("detail_total"), value: order.totalKurus, bold: true)
                AmountRow(title: L("detail_collected"), value: order.paidKurus, color: Palette.success)
                AmountRow(title: L("detail_remaining"), value: order.remainingKurus,
                          color: order.remainingKurus > 0 ? Palette.warning : Palette.success)
                if order.overpaidKurus > 0 {
                    Text(Lf("detail_overpaid_fmt", Fmt.tl(order.overpaidKurus)))
                        .font(.footnote.weight(.semibold)).foregroundStyle(Palette.error)
                }
            }
        }
    }

    private var paymentsCard: some View {
        SoftCard {
            VStack(alignment: .leading, spacing: 10) {
                Text(L("detail_payments")).font(.headline)
                let payments = order.payments.sorted { $0.date > $1.date }
                if payments.isEmpty {
                    Text(L("detail_no_payments")).font(.subheadline).foregroundStyle(Palette.textSecondary)
                }
                ForEach(payments) { p in
                    HStack {
                        VStack(alignment: .leading, spacing: 2) {
                            Text(p.method.title).font(.subheadline.weight(.semibold))
                            Text([Fmt.dateLong(p.date), p.note].compactMap { $0 }.joined(separator: " • "))
                                .font(.caption).foregroundStyle(Palette.textSecondary)
                        }
                        Spacer()
                        Text(Fmt.tl(p.amountKurus)).font(.subheadline.weight(.semibold)).monospacedDigit()
                            .foregroundStyle(Palette.success)
                        Button { paymentToDelete = p } label: { Image(systemName: "trash").foregroundStyle(Palette.error) }
                            .buttonStyle(.borderless)
                            .accessibilityLabel(L("detail_delete_payment"))
                    }
                }
                Button { showPayment = true } label: {
                    Label(L("detail_add_payment"), systemImage: "plus.circle").font(.subheadline.weight(.semibold))
                }
            }
        }
    }

    private var profitCard: some View {
        let sales = order.totalKurus
        let gross = sales - order.directCostKurus
        let net = sales - order.costKurus
        return SoftCard {
            VStack(alignment: .leading, spacing: 10) {
                HStack {
                    Text(L("detail_profit")).font(.headline)
                    Spacer()
                    if !order.costs.isEmpty {
                        BadgeView(text: net >= 0 ? L("detail_profitable") : L("detail_loss"), kind: net >= 0 ? .success : .error)
                    }
                }
                AmountRow(title: L("detail_sales"), value: sales)
                AmountRow(title: L("detail_total_cost"), value: order.costKurus, color: Palette.error)
                if order.costs.isEmpty {
                    Text(L("detail_no_costs")).font(.footnote).foregroundStyle(Palette.textSecondary)
                } else {
                    AmountRow(title: L("detail_gross_profit"), value: gross, color: gross >= 0 ? Palette.success : Palette.error)
                    AmountRow(title: L("detail_net_profit"), value: net, bold: true, color: net >= 0 ? Palette.success : Palette.error)
                    ForEach(order.costs.sorted { $0.createdAt < $1.createdAt }) { c in
                        HStack {
                            VStack(alignment: .leading, spacing: 2) {
                                Text(c.category.title).font(.subheadline)
                                if let note = c.note { Text(note).font(.caption).foregroundStyle(Palette.textSecondary) }
                            }
                            Spacer()
                            Text(Fmt.tl(c.amountKurus)).font(.subheadline).monospacedDigit()
                            Button { costToDelete = c } label: { Image(systemName: "trash").foregroundStyle(Palette.error) }
                                .buttonStyle(.borderless)
                                .accessibilityLabel(L("detail_delete_cost"))
                        }
                    }
                }
                Button { showCost = true } label: {
                    Label(L("detail_add_cost"), systemImage: "plus.circle").font(.subheadline.weight(.semibold))
                }
            }
        }
    }

    private var checklistCard: some View {
        SoftCard {
            VStack(alignment: .leading, spacing: 10) {
                let items = order.checklist.sorted { $0.sortOrder < $1.sortOrder }
                HStack {
                    Text(L("detail_checklist")).font(.headline)
                    Spacer()
                    if !items.isEmpty {
                        Text("\(items.filter(\.isDone).count)/\(items.count)")
                            .font(.subheadline.weight(.semibold)).monospacedDigit().foregroundStyle(Palette.primary)
                    }
                }
                if items.isEmpty {
                    Text(L("detail_checklist_desc")).font(.footnote).foregroundStyle(Palette.textSecondary)
                    Button { OrderService.addChecklistPreset(order, context: context); save() } label: {
                        Label(L("detail_checklist_preset"), systemImage: "wand.and.stars").font(.subheadline.weight(.semibold))
                    }
                }
                ForEach(items) { item in
                    HStack {
                        Button {
                            item.isDone.toggle(); order.updatedAt = Date(); save()
                        } label: {
                            HStack {
                                Image(systemName: item.isDone ? "checkmark.circle.fill" : "circle")
                                    .foregroundStyle(item.isDone ? Palette.success : Palette.textSecondary)
                                Text(item.title)
                                    .strikethrough(item.isDone)
                                    .foregroundStyle(item.isDone ? Palette.textSecondary : Palette.textPrimary)
                                    .multilineTextAlignment(.leading)
                            }
                        }
                        .buttonStyle(.plain)
                        Spacer()
                        Button { context.delete(item); save() } label: {
                            Image(systemName: "xmark").font(.caption).foregroundStyle(Palette.textSecondary)
                        }
                        .buttonStyle(.borderless)
                        .accessibilityLabel(L("detail_delete_step"))
                    }
                }
                Button { showStep = true } label: {
                    Label(L("detail_add_step"), systemImage: "plus.circle").font(.subheadline.weight(.semibold))
                }
            }
        }
    }

    private var hasPersonalization: Bool {
        [order.productColor, order.dimensions, order.designModel, order.customText, order.specialRequests, order.productionNotes]
            .contains { $0?.nilIfBlank != nil }
    }

    private var personalizationCard: some View {
        SoftCard {
            VStack(alignment: .leading, spacing: 8) {
                Text(L("detail_personalization")).font(.headline)
                InfoLine(title: L("create_color"), value: order.productColor)
                InfoLine(title: L("create_size"), value: order.dimensions)
                InfoLine(title: L("create_design"), value: order.designModel)
                InfoLine(title: L("create_custom_text"), value: order.customText)
                InfoLine(title: L("create_requests"), value: order.specialRequests)
                InfoLine(title: L("create_production_notes"), value: order.productionNotes)
            }
        }
    }

    private var deliveryCard: some View {
        SoftCard {
            VStack(alignment: .leading, spacing: 10) {
                HStack {
                    Text(L("detail_delivery")).font(.headline)
                    Spacer()
                    Button { showDelivery = true } label: { Image(systemName: "pencil") }
                        .accessibilityLabel(L("detail_edit_delivery"))
                }
                InfoLine(title: L("create_delivery_method"), value: order.deliveryMethod.title)
                InfoLine(title: L("create_delivery_time"), value: Fmt.dateTime(order.deliveryAt))
                if let address = order.deliveryAddress?.nilIfBlank {
                    HStack(alignment: .top) {
                        InfoLine(title: L("create_delivery_address"), value: address)
                        Button { copy(address, message: L("detail_address_copied")) } label: { Image(systemName: "doc.on.doc") }
                            .buttonStyle(.borderless).accessibilityLabel(L("detail_copy_address"))
                    }
                }
                if let tracking = order.trackingCode?.nilIfBlank {
                    HStack(alignment: .top) {
                        InfoLine(title: L("create_tracking"), value: tracking)
                        Button { copy(tracking, message: L("detail_tracking_copied")) } label: { Image(systemName: "doc.on.doc") }
                            .buttonStyle(.borderless).accessibilityLabel(L("detail_copy_tracking"))
                    }
                }
                Toggle(L("create_reminder"), isOn: Binding(
                    get: { order.reminderEnabled },
                    set: { value in
                        order.reminderEnabled = value
                        save()
                        if value {
                            Task { _ = await ReminderService.requestPermission(); ReminderService.schedule(order: order) }
                        } else {
                            ReminderService.cancel(order: order)
                        }
                    }
                ))
                .tint(Palette.primary)
                .disabled(!order.status.isActive || order.isArchived)
            }
        }
    }

    private var historyCard: some View {
        SoftCard {
            VStack(alignment: .leading, spacing: 8) {
                Text(L("detail_history")).font(.headline)
                let events = order.history.sorted { $0.changedAt > $1.changedAt }
                if events.isEmpty {
                    Text(L("detail_no_history")).font(.footnote).foregroundStyle(Palette.textSecondary)
                }
                ForEach(events) { e in
                    HStack(alignment: .top, spacing: 10) {
                        Circle().fill(Palette.primary).frame(width: 8, height: 8).padding(.top, 6)
                        VStack(alignment: .leading, spacing: 2) {
                            Text(e.to.title).font(.subheadline.weight(.semibold))
                            Text(e.changedAt.formatted(date: .abbreviated, time: .shortened))
                                .font(.caption).foregroundStyle(Palette.textSecondary)
                        }
                    }
                }
            }
        }
    }

    private var actionsCard: some View {
        SoftCard {
            VStack(alignment: .leading, spacing: 10) {
                Text(L("detail_actions")).font(.headline)
                Button { showMessage = true } label: {
                    Label(L("detail_send_message"), systemImage: "message").font(.subheadline.weight(.semibold))
                }
                ShareLink(item: MessageService.receipt(order: order, businessName: businessName)) {
                    Label(L("detail_share_receipt"), systemImage: "square.and.arrow.up").font(.subheadline.weight(.semibold))
                }
                ShareLink(item: StatusCardData(order: order, businessName: businessName),
                          preview: SharePreview(L("status_card_share"), image: Image(systemName: "photo"))) {
                    Label(L("status_card_share"), systemImage: "photo.on.rectangle").font(.subheadline.weight(.semibold))
                }
                .accessibilityIdentifier("share_status_card_button")
            }
        }
    }
}

// MARK: - Yardımcı görünümler

struct StatusProgress: View {
    let status: OrderStatus
    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            HStack(spacing: 4) {
                ForEach(OrderStatus.workflow, id: \.self) { s in
                    Capsule()
                        .fill(s.step <= status.step ? Palette.primary : Palette.surfaceSecondary)
                        .frame(height: 6)
                }
            }
            Text("\(status.step)/\(OrderStatus.workflow.count) • \(status.title)")
                .font(.caption.weight(.semibold)).foregroundStyle(Palette.textSecondary)
        }
        .animation(.easeInOut, value: status)
    }
}

struct AmountRow: View {
    let title: String
    let value: Int64
    var bold = false
    var color: Color = Palette.textPrimary
    var body: some View {
        HStack {
            Text(title).foregroundStyle(Palette.textSecondary).font(.subheadline)
            Spacer()
            Text(Fmt.tl(value)).font(bold ? .headline : .subheadline.weight(.semibold))
                .foregroundStyle(color).monospacedDigit()
        }
    }
}

struct InfoLine: View {
    let title: String
    let value: String?
    var body: some View {
        if let value = value?.nilIfBlank {
            VStack(alignment: .leading, spacing: 2) {
                Text(title).font(.caption).foregroundStyle(Palette.textSecondary)
                Text(value).font(.subheadline).foregroundStyle(Palette.textPrimary).textSelection(.enabled)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        }
    }
}

struct SmallActionButton: View {
    let title: String
    let systemImage: String
    let action: () -> Void
    var body: some View {
        Button(action: action) {
            Label(title, systemImage: systemImage)
                .font(.subheadline.weight(.semibold))
                .frame(maxWidth: .infinity, minHeight: 40)
                .foregroundStyle(Palette.primary)
                .background(Palette.primarySoft)
                .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
        }
        .buttonStyle(.plain)
    }
}
