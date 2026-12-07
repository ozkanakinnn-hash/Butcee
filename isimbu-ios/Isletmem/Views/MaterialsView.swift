import SwiftUI
import SwiftData

/// Malzemeler: stok, alış/fire hareketleri ve alışveriş listesi.
struct MaterialsView: View {
    @Environment(\.modelContext) private var context
    @Query(sort: \Material.name) private var materials: [Material]
    @State private var showNew = false
    @State private var editing: Material?
    @State private var moving: Material?
    @State private var deleting: Material?

    var body: some View {
        let shopping = MaterialService.shoppingList(materials)
        ScrollView {
            LazyVStack(spacing: 10) {
                Text(L("materials_desc")).font(.footnote).foregroundStyle(Palette.textSecondary)
                    .frame(maxWidth: .infinity, alignment: .leading)
                if !shopping.isEmpty { shoppingCard(shopping) }
                if materials.isEmpty {
                    EmptyStateView(symbol: "shippingbox", title: L("materials_empty_title"), message: L("materials_empty_desc"))
                }
                ForEach(materials) { m in
                    SoftCard {
                        HStack(alignment: .top) {
                            VStack(alignment: .leading, spacing: 3) {
                                Text(m.name).font(.subheadline.weight(.semibold))
                                Text(Lf("materials_stock_fmt", MaterialService.formatQuantity(m.stock), m.unit))
                                    .font(.subheadline.weight(.semibold)).monospacedDigit()
                                    .foregroundStyle(m.isLowStock ? Palette.error : Palette.primary)
                                HStack(spacing: 6) {
                                    if m.unitCostKurus > 0 { Text("\(Fmt.tl(m.unitCostKurus)) / \(m.unit)") }
                                    if !m.recipeLines.isEmpty { Text(Lf("materials_used_in_fmt", "\(m.recipeLines.count)")) }
                                }
                                .font(.caption).foregroundStyle(Palette.textSecondary)
                            }
                            Spacer()
                            Button { moving = m } label: { Image(systemName: "plusminus.circle") }
                                .buttonStyle(.borderless).accessibilityLabel(L("materials_move"))
                            Button { editing = m } label: { Image(systemName: "pencil") }
                                .buttonStyle(.borderless).accessibilityLabel(L("materials_edit"))
                            Button { deleting = m } label: { Image(systemName: "trash").foregroundStyle(Palette.error) }
                                .buttonStyle(.borderless).accessibilityLabel(L("materials_delete"))
                        }
                    }
                }
                PrimaryButton(title: L("materials_add"), systemImage: "plus") { showNew = true }
            }
            .padding(16)
        }
        .screenBackground()
        .navigationTitle(L("materials_title"))
        .navigationBarTitleDisplayMode(.inline)
        .sheet(isPresented: $showNew) { MaterialSheet(material: nil) }
        .sheet(item: $editing) { MaterialSheet(material: $0) }
        .sheet(item: $moving) { MaterialMovementSheet(material: $0) }
        .alert(L("materials_delete"), isPresented: Binding(get: { deleting != nil }, set: { if !$0 { deleting = nil } })) {
            Button(L("materials_delete"), role: .destructive) {
                if let m = deleting {
                    context.delete(m)
                    MaterialService.recomputeCosts(context: context)
                    try? context.save()
                }
                deleting = nil
            }
            Button(L("action_cancel"), role: .cancel) { deleting = nil }
        } message: { Text(Lf("materials_delete_message_fmt", deleting?.name ?? "")) }
    }

    private func shoppingCard(_ items: [MaterialService.ShoppingItem]) -> some View {
        SoftCard {
            VStack(alignment: .leading, spacing: 8) {
                Label(L("materials_shopping_title"), systemImage: "cart").font(.headline)
                Text(L("materials_shopping_desc")).font(.caption).foregroundStyle(Palette.textSecondary)
                ForEach(items) { item in
                    HStack {
                        Text(item.material.name).font(.subheadline)
                        Spacer()
                        Text(item.suggested > 0
                             ? "\(MaterialService.formatQuantity(item.suggested)) \(item.material.unit)"
                             : L("materials_out_of_stock"))
                            .font(.subheadline.weight(.semibold)).foregroundStyle(Palette.error)
                    }
                }
                ShareLink(item: MaterialService.shoppingText(items)) {
                    Label(L("materials_shopping_share"), systemImage: "square.and.arrow.up").font(.subheadline.weight(.semibold))
                }
            }
        }
    }
}

struct MaterialSheet: View {
    let material: Material?
    @Environment(\.modelContext) private var context
    @Environment(\.dismiss) private var dismiss
    @State private var name = ""
    @State private var unit = "kg"
    @State private var cost = ""
    @State private var threshold = ""
    @State private var initial = ""
    @State private var error: String?

    var body: some View {
        SheetScaffold(title: material == nil ? L("materials_add") : L("materials_edit"),
                      canSave: name.nilIfBlank != nil, onSave: save) {
            SoftCard {
                VStack(alignment: .leading, spacing: 10) {
                    FieldRow(title: L("materials_name"), text: $name)
                    Text(L("materials_unit")).font(.caption).foregroundStyle(Palette.textSecondary)
                    Picker(L("materials_unit"), selection: $unit) {
                        ForEach(MaterialService.units, id: \.self) { Text($0).tag($0) }
                    }
                    .pickerStyle(.segmented)
                    FieldRow(title: Lf("materials_unit_cost_fmt", unit), text: $cost, keyboard: .decimalPad)
                    FieldRow(title: L("materials_threshold"), text: $threshold, keyboard: .decimalPad)
                    if material == nil {
                        FieldRow(title: L("materials_initial_stock"), text: $initial, keyboard: .decimalPad)
                    }
                    if let error { Text(error).font(.footnote).foregroundStyle(Palette.error) }
                }
            }
        }
        .onAppear {
            guard let m = material else { return }
            name = m.name
            unit = MaterialService.units.contains(m.unit) ? m.unit : "adet"
            cost = m.unitCostKurus > 0 ? Fmt.plain(m.unitCostKurus) : ""
            threshold = m.lowThreshold.map(MaterialService.formatQuantity) ?? ""
        }
    }

    private func save() {
        guard let clean = name.nilIfBlank else { return }
        guard let costKurus = Fmt.parseTl(cost) else { error = L("err_price"); return }
        var limit: Double?
        if threshold.nilIfBlank != nil {
            guard let t = MaterialService.parseQuantity(threshold), t >= 0 else { error = L("err_quantity"); return }
            limit = t > 0 ? t : nil
        }
        if let m = material {
            let costChanged = m.unitCostKurus != costKurus
            m.name = String(clean.prefix(80))
            m.unit = unit
            m.unitCostKurus = costKurus
            m.lowThreshold = limit
            if costChanged { MaterialService.recomputeCosts(context: context) }
        } else {
            var stock = 0.0
            if initial.nilIfBlank != nil {
                guard let s = MaterialService.parseQuantity(initial), s >= 0 else { error = L("err_quantity"); return }
                stock = s
            }
            let m = Material(name: String(clean.prefix(80)), unit: unit, stock: 0, lowThreshold: limit, unitCostKurus: costKurus)
            context.insert(m)
            if stock > 0 { MaterialService.record(m, type: .adjustment, quantity: stock, unitCostKurus: costKurus, context: context) }
        }
        try? context.save()
        dismiss()
    }
}

struct MaterialMovementSheet: View {
    let material: Material
    @Environment(\.modelContext) private var context
    @Environment(\.dismiss) private var dismiss
    @State private var type: MaterialMovementType = .purchase
    @State private var quantity = ""
    @State private var cost = ""
    @State private var note = ""
    @State private var error: String?

    var body: some View {
        SheetScaffold(title: Lf("materials_movement_title_fmt", material.name),
                      canSave: quantity.nilIfBlank != nil, onSave: save) {
            SoftCard {
                VStack(alignment: .leading, spacing: 10) {
                    Text(Lf("materials_stock_fmt", MaterialService.formatQuantity(material.stock), material.unit))
                        .font(.headline).monospacedDigit()
                    Picker("", selection: $type) {
                        ForEach(MaterialMovementType.manual, id: \.self) { Text($0.title).tag($0) }
                    }
                    .pickerStyle(.segmented)
                    FieldRow(title: Lf("materials_qty_fmt", material.unit), text: $quantity, keyboard: .numbersAndPunctuation)
                    if type == .purchase {
                        FieldRow(title: Lf("materials_unit_cost_fmt", material.unit), text: $cost, keyboard: .decimalPad)
                    }
                    FieldRow(title: L("materials_note"), text: $note)
                    if let error { Text(error).font(.footnote).foregroundStyle(Palette.error) }
                }
            }
        }
    }

    private func save() {
        guard let q = MaterialService.parseQuantity(quantity), q != 0, type == .adjustment || q > 0 else {
            error = L("err_quantity"); return
        }
        guard let c = Fmt.parseTl(cost) else { error = L("err_price"); return }
        MaterialService.record(material, type: type, quantity: q, unitCostKurus: type == .purchase ? c : 0,
                               note: note, context: context)
        try? context.save()
        dismiss()
    }
}

/// Ürün reçetesi: 1 adet için malzeme miktarları; maliyet reçeteden hesaplanır.
struct RecipeSheet: View {
    let template: ProductTemplate
    @Environment(\.modelContext) private var context
    @Environment(\.dismiss) private var dismiss
    @Query(sort: \Material.name) private var materials: [Material]
    @State private var amounts: [PersistentIdentifier: String] = [:]
    @State private var loaded = false

    private var lines: [(Material, Double)] {
        materials.compactMap { m in
            guard let raw = amounts[m.persistentModelID], let q = MaterialService.parseQuantity(raw), q > 0 else { return nil }
            return (m, q)
        }
    }

    private var cost: Int64 {
        lines.reduce(Int64(0)) { $0 + Int64(($1.1 * Double($1.0.unitCostKurus)).rounded()) }
    }

    var body: some View {
        SheetScaffold(title: Lf("recipe_title_fmt", template.name), canSave: !materials.isEmpty, onSave: save) {
            SoftCard {
                VStack(alignment: .leading, spacing: 10) {
                    Text(L("recipe_desc")).font(.caption).foregroundStyle(Palette.textSecondary)
                    if materials.isEmpty {
                        Text(L("recipe_no_materials")).font(.subheadline).foregroundStyle(Palette.warning)
                    }
                    ForEach(materials) { m in
                        HStack {
                            VStack(alignment: .leading, spacing: 2) {
                                Text(m.name).font(.subheadline.weight(.semibold))
                                Text(m.unitCostKurus > 0 ? "\(Fmt.tl(m.unitCostKurus)) / \(m.unit)" : m.unit)
                                    .font(.caption).foregroundStyle(Palette.textSecondary)
                            }
                            Spacer()
                            TextField("0", text: Binding(
                                get: { amounts[m.persistentModelID] ?? "" },
                                set: { amounts[m.persistentModelID] = $0 }))
                                .keyboardType(.decimalPad)
                                .multilineTextAlignment(.trailing)
                                .frame(width: 80)
                                .padding(8)
                                .background(Palette.surfaceSecondary)
                                .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
                            Text(m.unit).font(.caption).foregroundStyle(Palette.textSecondary).frame(width: 40, alignment: .leading)
                        }
                    }
                    if !materials.isEmpty {
                        Divider()
                        HStack {
                            Text(Lf("recipe_cost_fmt", Fmt.tl(cost))).font(.headline).monospacedDigit()
                            Spacer()
                        }
                        Text(L("recipe_cost_note")).font(.caption).foregroundStyle(Palette.textSecondary)
                    }
                }
            }
        }
        .onAppear {
            guard !loaded else { return }
            loaded = true
            for line in template.recipe {
                if let m = line.material { amounts[m.persistentModelID] = MaterialService.formatQuantity(line.quantity) }
            }
        }
    }

    private func save() {
        MaterialService.saveRecipe(template, lines: lines, context: context)
        try? context.save()
        dismiss()
    }
}
