import SwiftUI
import SwiftData
import UniformTypeIdentifiers
import UserNotifications

struct SettingsView: View {
    @Environment(\.modelContext) private var context
    @Environment(\.openURL) private var openURL
    @AppStorage(AppSettings.themeKey) private var themeRaw = AppTheme.light.rawValue
    @AppStorage(AppSettings.businessNameKey) private var businessName = ""
    @AppStorage(AppSettings.defaultReminderKey) private var defaultReminder = true
    @AppStorage(AppSettings.currencyKey) private var currencyCode = AppCurrency.current.code
    @AppStorage(AppSettings.dailyCapacityKey) private var dailyCapacity = 0
    @State private var notificationsDenied = false
    @State private var exportDoc: BackupDocument?
    @State private var showExporter = false
    @State private var showImporter = false
    @State private var pendingRestore: Data?
    @State private var info: String?
    @Query private var allOrders: [Order]
    @Query private var allTemplates: [ProductTemplate]

    private var version: String {
        let v = Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String ?? "1.0"
        let b = Bundle.main.infoDictionary?["CFBundleVersion"] as? String ?? "1"
        return "\(v) (\(b))"
    }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 14) {
                    ProSettingsCard(activeOrders: allOrders.filter { !$0.isArchived && $0.status.isActive }.count,
                                    templates: allTemplates.count)
                    businessCard
                    themeCard
                    reminderCard
                    capacityCard
                    navigationCard
                    backupCard
                    aboutCard
                }
                .padding(16)
            }
            .screenBackground()
            .navigationTitle(L("settings_title"))
            .navigationDestination(for: Order.self) { OrderDetailView(order: $0) }
            .task { await refreshNotificationStatus() }
            .fileExporter(isPresented: $showExporter, document: exportDoc, contentType: .json,
                          defaultFilename: "isletmem-yedek-\(Date().formatted(.iso8601.year().month().day()))") { result in
                if case .success = result { info = L("backup_saved") }
            }
            .fileImporter(isPresented: $showImporter, allowedContentTypes: [.json]) { result in
                guard case .success(let url) = result else { return }
                let access = url.startAccessingSecurityScopedResource()
                defer { if access { url.stopAccessingSecurityScopedResource() } }
                if let data = try? Data(contentsOf: url) { pendingRestore = data } else { info = L("backup_invalid") }
            }
            .alert(L("backup_restore_dialog_title"), isPresented: Binding(get: { pendingRestore != nil }, set: { if !$0 { pendingRestore = nil } })) {
                Button(L("backup_restore_confirm"), role: .destructive) {
                    if let data = pendingRestore {
                        do { try BackupService.restore(data, context: context); info = L("backup_restored") }
                        catch { info = L("backup_invalid") }
                    }
                    pendingRestore = nil
                }
                Button(L("action_cancel"), role: .cancel) { pendingRestore = nil }
            } message: { Text(L("backup_restore_dialog_message")) }
            .alert(info ?? "", isPresented: Binding(get: { info != nil }, set: { if !$0 { info = nil } })) {
                Button(L("action_ok")) { info = nil }
            }
        }
    }

    private var businessCard: some View {
        SoftCard {
            VStack(alignment: .leading, spacing: 10) {
                Text(L("settings_business_title")).font(.headline)
                FieldRow(title: L("settings_business_name"), text: $businessName)
                Text(L("settings_business_desc")).font(.caption).foregroundStyle(Palette.textSecondary)
            }
        }
    }

    private var themeCard: some View {
        SoftCard {
            VStack(alignment: .leading, spacing: 10) {
                Text(L("settings_theme_title")).font(.headline)
                Picker(L("settings_theme_title"), selection: $themeRaw) {
                    ForEach(AppTheme.allCases) { Text($0.title).tag($0.rawValue) }
                }
                .pickerStyle(.segmented)
                Button {
                    if let url = URL(string: UIApplication.openSettingsURLString) { openURL(url) }
                } label: {
                    Label(L("settings_language_title"), systemImage: "globe").font(.subheadline.weight(.semibold))
                }
                Text(L("settings_language_ios_desc")).font(.caption).foregroundStyle(Palette.textSecondary)
                Divider()
                HStack {
                    Text(L("settings_currency_title")).font(.subheadline.weight(.semibold))
                    Spacer()
                    Picker(L("settings_currency_title"), selection: $currencyCode) {
                        ForEach(AppCurrency.all) { Text($0.displayName).tag($0.code) }
                    }
                    .pickerStyle(.menu)
                    .accessibilityIdentifier("currency_picker")
                }
                Text(L("settings_currency_desc")).font(.caption).foregroundStyle(Palette.textSecondary)
            }
        }
    }

    private var reminderCard: some View {
        SoftCard {
            VStack(alignment: .leading, spacing: 8) {
                Toggle(isOn: $defaultReminder) {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(L("settings_reminder_title")).font(.subheadline.weight(.semibold))
                        Text(L("settings_reminder_desc")).font(.caption).foregroundStyle(Palette.textSecondary)
                    }
                }
                .tint(Palette.primary)
                if notificationsDenied {
                    Text(L("settings_notif_permission_warning")).font(.caption).foregroundStyle(Palette.warning)
                    Button(L("settings_open")) {
                        if let url = URL(string: UIApplication.openSettingsURLString) { openURL(url) }
                    }
                    .font(.subheadline.weight(.semibold))
                }
            }
        }
    }

    private var capacityCard: some View {
        SoftCard {
            VStack(alignment: .leading, spacing: 8) {
                Text(L("capacity_settings_title")).font(.headline)
                Text(L("capacity_settings_desc")).font(.caption).foregroundStyle(Palette.textSecondary)
                Stepper(value: $dailyCapacity, in: 0...999) {
                    Text(dailyCapacity <= 0 ? L("capacity_off") : Lf("capacity_value_fmt", "\(dailyCapacity)"))
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(dailyCapacity <= 0 ? Palette.textSecondary : Palette.textPrimary)
                }
                .accessibilityIdentifier("capacity_stepper")
            }
        }
    }

    private var navigationCard: some View {
        SoftCard {
            VStack(alignment: .leading, spacing: 4) {
                NavRow(title: L("calendar_title"), symbol: "calendar") { CalendarView() }
                Divider()
                NavRow(title: L("archive_title"), symbol: "archivebox") { ArchiveView() }
                Divider()
                NavRow(title: L("templates_title"), symbol: "square.stack") { TemplatesView() }
                Divider()
                NavRow(title: L("materials_title"), symbol: "shippingbox") { MaterialsView() }
            }
        }
    }

    private var backupCard: some View {
        SoftCard {
            VStack(alignment: .leading, spacing: 10) {
                Text(L("backup_title")).font(.headline)
                Text(L("backup_info_ios")).font(.caption).foregroundStyle(Palette.textSecondary)
                SmallActionButton(title: L("backup_export_json"), systemImage: "square.and.arrow.up") {
                    do {
                        exportDoc = BackupDocument(data: try BackupService.export(context: context))
                        showExporter = true
                    } catch { info = L("backup_invalid") }
                }
                SmallActionButton(title: L("backup_restore"), systemImage: "square.and.arrow.down") { showImporter = true }
            }
        }
    }

    private var aboutCard: some View {
        SoftCard {
            VStack(alignment: .leading, spacing: 8) {
                Text(L("settings_about")).font(.headline)
                Text(L("app_slogan")).font(.subheadline).foregroundStyle(Palette.textSecondary)
                HStack {
                    Text(L("settings_version")).foregroundStyle(Palette.textSecondary)
                    Spacer()
                    Text(version).monospacedDigit()
                }
                .font(.subheadline)
                Link(L("settings_privacy"), destination: URL(string: "https://ozkanakinnn-hash.github.io/Butcee/isimbu/privacy-policy.html")!)
                    .font(.subheadline.weight(.semibold))
            }
        }
    }

    private func refreshNotificationStatus() async {
        let settings = await UNUserNotificationCenter.current().notificationSettings()
        notificationsDenied = settings.authorizationStatus == .denied
    }
}

struct NavRow<Destination: View>: View {
    let title: String
    let symbol: String
    @ViewBuilder var destination: () -> Destination
    var body: some View {
        NavigationLink {
            destination()
        } label: {
            HStack(spacing: 12) {
                Image(systemName: symbol).foregroundStyle(Palette.primary).frame(width: 24)
                Text(title).foregroundStyle(Palette.textPrimary)
                Spacer()
                Image(systemName: "chevron.right").font(.caption).foregroundStyle(Palette.textSecondary)
            }
            .padding(.vertical, 10)
        }
        .buttonStyle(.plain)
    }
}

struct ArchiveView: View {
    @Environment(\.modelContext) private var context
    @Query(sort: \Order.updatedAt, order: .reverse) private var allOrders: [Order]
    @State private var filter = 0
    @State private var repeatSource: Order?

    private var archived: [Order] { allOrders.filter { $0.isArchived } }
    private var cancelled: [Order] { allOrders.filter { $0.status == .cancelled && !$0.isArchived } }
    private var list: [Order] {
        switch filter {
        case 1: return archived
        case 2: return cancelled
        default: return archived + cancelled
        }
    }

    var body: some View {
        ScrollView {
            LazyVStack(spacing: 10) {
                Picker("", selection: $filter) {
                    Text(Lf("archive_filter_all_fmt", "\(archived.count + cancelled.count)")).tag(0)
                    Text(Lf("archive_filter_archived_fmt", "\(archived.count)")).tag(1)
                    Text(Lf("archive_filter_cancelled_fmt", "\(cancelled.count)")).tag(2)
                }
                .pickerStyle(.segmented)
                if list.isEmpty {
                    EmptyStateView(symbol: "archivebox", title: L("archive_empty_title"), message: L("archive_empty_desc"))
                }
                ForEach(list) { o in
                    VStack(spacing: 6) {
                        NavigationLink(value: o) { OrderRow(order: o) }.buttonStyle(.plain)
                        HStack(spacing: 10) {
                            if o.isArchived {
                                SmallActionButton(title: L("archive_unarchive"), systemImage: "tray.and.arrow.up") {
                                    OrderService.setArchived(o, false); try? context.save()
                                }
                            }
                            SmallActionButton(title: L("archive_repeat"), systemImage: "arrow.triangle.2.circlepath") { repeatSource = o }
                        }
                    }
                }
            }
            .padding(16)
        }
        .screenBackground()
        .navigationTitle(L("archive_title"))
        .navigationBarTitleDisplayMode(.inline)
        .sheet(item: $repeatSource) { CreateOrderView(repeating: $0) }
    }
}

struct TemplatesView: View {
    @Environment(\.modelContext) private var context
    @Query(sort: \ProductTemplate.name) private var templates: [ProductTemplate]
    @State private var editing: ProductTemplate?
    @State private var showNew = false
    @State private var recipeFor: ProductTemplate?

    var body: some View {
        ScrollView {
            LazyVStack(spacing: 10) {
                Text(L("templates_desc")).font(.footnote).foregroundStyle(Palette.textSecondary)
                    .frame(maxWidth: .infinity, alignment: .leading)
                if templates.isEmpty {
                    EmptyStateView(symbol: "square.stack", title: L("templates_empty_title"), message: L("templates_empty_desc"))
                }
                ForEach(templates) { t in
                    SoftCard {
                        HStack {
                            VStack(alignment: .leading, spacing: 2) {
                                Text(t.name).font(.subheadline.weight(.semibold))
                                Button { recipeFor = t } label: {
                                    Text(t.recipe.isEmpty ? L("recipe_add")
                                         : Lf("recipe_summary_fmt", "\(t.recipe.count)", Fmt.tl(t.unitCostKurus)))
                                        .font(.caption.weight(.semibold))
                                }
                                .buttonStyle(.borderless)
                                .accessibilityIdentifier("recipe_button")
                            }
                            Spacer()
                            Text(Fmt.tl(t.defaultPriceKurus)).monospacedDigit().foregroundStyle(Palette.textSecondary)
                            Button { editing = t } label: { Image(systemName: "pencil") }.buttonStyle(.borderless)
                                .accessibilityLabel(L("templates_edit"))
                            Button { context.delete(t); try? context.save() } label: {
                                Image(systemName: "trash").foregroundStyle(Palette.error)
                            }
                            .buttonStyle(.borderless)
                            .accessibilityLabel(L("templates_delete"))
                        }
                    }
                }
                PrimaryButton(title: L("templates_new"), systemImage: "plus") { showNew = true }
            }
            .padding(16)
        }
        .screenBackground()
        .navigationTitle(L("templates_title"))
        .navigationBarTitleDisplayMode(.inline)
        .sheet(isPresented: $showNew) { TemplateSheet(template: nil) }
        .sheet(item: $editing) { TemplateSheet(template: $0) }
        .sheet(item: $recipeFor) { RecipeSheet(template: $0) }
    }
}

struct TemplateSheet: View {
    let template: ProductTemplate?
    @Environment(\.modelContext) private var context
    @Environment(\.dismiss) private var dismiss
    @ObservedObject private var pro = ProStore.shared
    @Query private var allTemplates: [ProductTemplate]
    /// Açıldığı andaki sınır durumu (kaydedince sayaç artınca ekran değişmesin).
    @State private var openedBlocked: Bool?

    private var blocked: Bool {
        template == nil && !pro.isPro && (openedBlocked ?? !pro.canAddTemplate(count: allTemplates.count))
    }
    @State private var name = ""
    @State private var price = ""
    @State private var error: String?

    var body: some View {
        if blocked {
            PaywallView(reason: Lf("pro_reason_templates_fmt", "\(ProStore.freeTemplates)"))
        } else {
            form.onAppear { if openedBlocked == nil { openedBlocked = false } }
        }
    }

    private var form: some View {
        SheetScaffold(title: template == nil ? L("templates_new") : L("templates_edit"),
                      canSave: name.nilIfBlank != nil, onSave: save) {
            SoftCard {
                VStack(alignment: .leading, spacing: 10) {
                    FieldRow(title: L("templates_name"), text: $name)
                    FieldRow(title: L("templates_price"), text: $price, keyboard: .decimalPad)
                    if let error { Text(error).font(.footnote).foregroundStyle(Palette.error) }
                }
            }
        }
        .onAppear {
            if let template { name = template.name; price = Fmt.plain(template.defaultPriceKurus) }
        }
    }

    private func save() {
        guard let clean = name.nilIfBlank else { return }
        guard let value = Fmt.parseTl(price) else { error = L("err_price"); return }
        if let template {
            template.name = clean
            template.defaultPriceKurus = value
        } else {
            context.insert(ProductTemplate(name: clean, defaultPriceKurus: value))
        }
        try? context.save()
        dismiss()
    }
}
