extends Control
const Model = preload("res://scripts/core/game_state.gd")
const Store = preload("res://scripts/core/save_store.gd")
const Ads = preload("res://scripts/platform/ads_adapter.gd")
var game := Model.new()
var store := Store.new()
var ads := Ads.new()
var paused := false
var selected_plate := 0
var selected_order := -1
var status := ""
var root: VBoxContainer
var hud: Label
var dynamic_orders: HBoxContainer
var dynamic_irons: HBoxContainer
var message: Label
var save_clock := 0.0
var refresh_clock := 0.0
var corrupt_save := false
var ad_dialog: ConfirmationDialog
var last_shape := ""

func trn(turkish: String, english: String) -> String:
	return english if game.state.language == "en" else turkish

func _ready() -> void:
	resized.connect(_apply_safe_area)
	var loaded := store.load_state()
	if not loaded.is_empty():
		game.state = loaded
	elif store.exists():
		corrupt_save = true
	ads.finished.connect(_ad_finished)
	if corrupt_save:
		status = trn("Kayıt okunamadı. Yeni kayıt için onay gerekli.","Save unreadable. Confirm before starting a new save.")
	build()

func _notification(what: int) -> void:
	if what == NOTIFICATION_APPLICATION_PAUSED or what == NOTIFICATION_APPLICATION_FOCUS_OUT:
		paused = true
		commit_save()
	if what == NOTIFICATION_WM_CLOSE_REQUEST:
		commit_save()

func commit_save() -> void:
	if not corrupt_save and not store.save(game.state):
		status = trn("Kayıt başarısız!","Save failed!")
		if is_instance_valid(message):
			message.text = status

func theme_style(color: Color, border_color: Color = Color("ba7947")) -> StyleBoxFlat:
	var s := StyleBoxFlat.new()
	s.bg_color = color
	s.border_color = border_color
	s.set_border_width_all(3)
	s.set_corner_radius_all(16)
	s.content_margin_left = 16
	s.content_margin_right = 16
	s.content_margin_top = 6
	s.content_margin_bottom = 6
	return s

func label(parent: Node, value: String, font_size: int = 30) -> Label:
	var l := Label.new()
	l.text = value
	l.add_theme_font_size_override("font_size",font_size)
	l.add_theme_color_override("font_color",Color("fff5dc"))
	l.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	parent.add_child(l)
	return l

func button(parent: Node, title: String, call: Callable, enabled: bool = true, color: Color = Color("935334")) -> Button:
	var b := Button.new()
	b.text = title
	b.custom_minimum_size = Vector2(0,56)
	b.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	b.add_theme_font_size_override("font_size",27)
	b.add_theme_stylebox_override("normal",theme_style(color))
	b.add_theme_stylebox_override("pressed",theme_style(color.darkened(0.25)))
	b.add_theme_stylebox_override("hover",theme_style(color.lightened(0.1)))
	b.add_theme_stylebox_override("disabled",theme_style(Color("50382e"),Color("665247")))
	b.add_theme_color_override("font_color",Color("fff6e4"))
	b.disabled = not enabled
	b.pressed.connect(call)
	parent.add_child(b)
	return b

func panel(parent: Node, color: Color = Color("71412c")) -> VBoxContainer:
	var p := PanelContainer.new()
	p.add_theme_stylebox_override("panel",theme_style(color))
	p.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	p.size_flags_vertical = Control.SIZE_EXPAND_FILL
	parent.add_child(p)
	var box := VBoxContainer.new()
	box.add_theme_constant_override("separation",9)
	p.add_child(box)
	return box

func row(parent: Node) -> HBoxContainer:
	var r := HBoxContainer.new()
	r.add_theme_constant_override("separation",12)
	parent.add_child(r)
	return r

func tx(success: bool, fail: String = "") -> void:
	status = trn("Tamamlandı","Done") if success else fail
	if success:
		commit_save()
	build()

func toggle_language() -> void:
	game.state.language = "tr" if game.state.language == "en" else "en"
	status = ""
	commit_save()
	build()

func toggle_pause() -> void:
	paused = not paused
	commit_save()
	build()

func build() -> void:
	if is_instance_valid(root):
		remove_child(root)
		root.queue_free()
	var back := ColorRect.new()
	back.color = Color("3b2017")
	back.mouse_filter = Control.MOUSE_FILTER_IGNORE
	if not has_node("Background"):
		back.name = "Background"
		add_child(back)
		move_child(back,0)
		back.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	else:
		back.free()
	root = VBoxContainer.new()
	root.add_theme_constant_override("separation",12)
	add_child(root)
	root.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	_apply_safe_area()
	var bar := row(root)
	hud = label(bar,"",32)
	hud.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	button(bar,"TR / EN",toggle_language)
	if game.active():
		button(bar,trn("Devam","Resume") if paused else trn("Duraklat","Pause"),toggle_pause)
	update_hud()
	message = label(root,status,25)
	if corrupt_save:
		button(root,trn("Yeni kayıt başlat (onayla)","Start new save (confirm)"),_confirm_reset)
		return
	if game.state.phase == "shop":
		build_shop()
	elif game.state.phase == "summary":
		build_summary()
	else:
		build_counter()
	last_shape = shape_key()

func _apply_safe_area() -> void:
	if not is_instance_valid(root):
		return
	var margin := Vector4(36.0,24.0,36.0,24.0)
	if OS.has_feature("mobile"):
		var screen := DisplayServer.screen_get_size()
		var safe := DisplayServer.get_display_safe_area()
		if screen.x > 0 and screen.y > 0 and safe.size.x > 0 and safe.size.y > 0:
			var scale := size / Vector2(screen)
			margin.x += maxf(0.0,safe.position.x*scale.x)
			margin.y += maxf(0.0,safe.position.y*scale.y)
			margin.z += maxf(0.0,(screen.x-safe.end.x)*scale.x)
			margin.w += maxf(0.0,(screen.y-safe.end.y)*scale.y)
	root.offset_left = margin.x
	root.offset_top = margin.y
	root.offset_right = -margin.z
	root.offset_bottom = -margin.w

func _confirm_reset() -> void:
	var confirm := ConfirmationDialog.new()
	confirm.dialog_text = trn("Bozuk kayıt yerine yeni ilerleme oluşturulsun mu?","Replace unreadable save with new progress?")
	add_child(confirm)
	confirm.confirmed.connect(func():
		corrupt_save = false
		tx(true))
	confirm.popup_centered()

func update_hud() -> void:
	var clock := int(ceil(game.state.closing if game.state.phase == "closing" else game.state.time))
	hud.text = "%s %s  •  %s %s  •  %s %s%%  •  %s %s  •  %s %s" % [
		trn("Gün","Day"),game.state.day,trn("Süre","Time"),"%02d:%02d" % [clock/60,clock%60],
		trn("Memnuniyet","Satisfaction"),game.state.satisfaction,trn("Altın","Gold"),game.state.gold,
		trn("Token","Tokens"),game.state.tokens]

func build_shop() -> void:
	label(root,trn("Waffle Ustası • Tezgâhı geliştir","Waffle Master • Upgrade the counter"),45)
	label(root,trn("Altın veya token ile satın al. Reklam zorunlu değil.","Buy with gold or tokens. Ads are optional."),27)
	var scroll := ScrollContainer.new()
	scroll.size_flags_vertical = Control.SIZE_EXPAND_FILL
	root.add_child(scroll)
	var grid := GridContainer.new()
	grid.columns = 3
	grid.add_theme_constant_override("h_separation",12)
	grid.add_theme_constant_override("v_separation",12)
	grid.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	scroll.add_child(grid)
	for item in game.catalog.upgrades:
		var card := panel(grid,Color("6a3a29"))
		label(card,trn(item.name,item.en),31)
		label(card,item.effect,23)
		var prerequisites: Array = []
		for req in item.requires:
			var r := game.upgrade(req)
			if not game.owned(req):
				prerequisites.append(trn(r.name,r.en))
		if game.owned(item.id):
			label(card,trn("Açıldı","Unlocked"),24)
		else:
			label(card,"%s %s%s" % [trn("Gün","Day"),item.day,(" • "+", ".join(prerequisites)) if not prerequisites.is_empty() else ""],23)
			var buttons := row(card)
			button(buttons,"%s %s" % [item.gold,trn("altın","gold")],func(): tx(game.buy(item.id,"gold")),game.can_buy(item.id,"gold"),Color("8d642a"))
			button(buttons,"%s token" % item.tokens,func(): tx(game.buy(item.id,"tokens")),game.can_buy(item.id,"tokens"),Color("64538e"))
	var bottom := row(root)
	button(bottom,trn("Test reklamı (+3 token)","Mock ad (+3 tokens)")+"  %s/5" % game.ad_remaining(Time.get_date_string_from_system()),_request_ad,game.ad_remaining(Time.get_date_string_from_system())>0,Color("62538c"))
	button(bottom,trn("Günü başlat","Start day"),func():
		paused = false
		selected_order = -1
		selected_plate = 0
		tx(game.start_day()),true,Color("487441"))

func _request_ad() -> void:
	if not ads.request_test():
		return
	ad_dialog = ConfirmationDialog.new()
	ad_dialog.title = trn("Reklam simülasyonu","Mock advertisement")
	ad_dialog.dialog_text = trn("Gerçek reklam değildir. Tamamla: +3 token; İptal: ödül yok.","No live ad. Complete: +3 tokens; Cancel: no reward.")
	ad_dialog.ok_button_text = trn("Testi tamamla","Complete test")
	add_child(ad_dialog)
	ad_dialog.confirmed.connect(func(): ads.finish_test(true))
	ad_dialog.canceled.connect(func(): ads.finish_test(false))
	ad_dialog.popup_centered(Vector2i(720,300))

func _ad_finished(receipt: String, complete: bool) -> void:
	if is_instance_valid(ad_dialog):
		ad_dialog.queue_free()
	tx(game.reward_ad(receipt,Time.get_date_string_from_system(),complete),trn("Ödül verilmedi","No reward"))

func build_counter() -> void:
	if paused:
		label(root,trn("Oyun duraklatıldı","Game paused"),52)
		button(root,trn("Devam et","Resume"),toggle_pause)
		return
	var customer_heading := label(root,trn("Müşteri siparişleri • Bir müşteriyi seç","Customer orders • Select a customer"),29)
	customer_heading.custom_minimum_size.y = 34
	dynamic_orders = row(root)
	dynamic_orders.custom_minimum_size.y = 174
	orders_panel()
	var counter := row(root)
	counter.size_flags_vertical = Control.SIZE_EXPAND_FILL
	var left := panel(counter,Color("82472d"))
	left.size_flags_stretch_ratio = 1.1
	label(left,trn("HAMUR & PİŞİRME","BATTER & COOK"),31)
	button(left,trn("Hamur karıştır","Mix batter")+"  %s/2" % game.state.batter,func():tx(game.mix()),game.state.batter<2 and not game.owned("auto_batter"))
	if game.owned("auto_batter"):
		label(left,trn("Otomatik hamur etkin","Auto batter active"),24)
	dynamic_irons = row(left)
	irons_panel()
	var middle := panel(counter,Color("875036"))
	middle.size_flags_stretch_ratio = 1.65
	label(middle,trn("GENİŞ MALZEME TEZGÂHI","WIDE INGREDIENT COUNTER"),31)
	var ingredients := GridContainer.new()
	ingredients.columns = 2
	ingredients.add_theme_constant_override("v_separation",10)
	ingredients.add_theme_constant_override("h_separation",10)
	middle.add_child(ingredients)
	for item in game.catalog.ingredients:
		var slot := panel(ingredients,Color("5e3627"))
		var available := game.unlocked(item)
		var title := trn(item.name,item.en)
		if not available:
			label(slot,"🔒 "+title,24)
			label(slot,trn("Mağazadan aç","Unlock in shop"),21)
			continue
		var stock: int = game.state.stock.get(item.id,0)
		label(slot,"%s • %s/%s" % [title,stock,Model.MAX_STOCK],24)
		var actions := row(slot)
		button(actions,trn("Ekle","Add"),func():
			tx(game.add_topping(item.id,selected_plate),trn("Önce taban veya stok gerekli","Base or stock required")),stock>0 and game.state.plates[selected_plate].base,Color.html(item.color).darkened(0.27))
		var prep_text := trn("Hazırla","Prepare")
		if item.group == "fruit" and not game.owned("auto_fruit"):
			prep_text += " %s/3" % game.state.fruit_work.get(item.id,0)
		button(actions,prep_text,func():tx(game.prep(item.id)),stock<Model.MAX_STOCK)
	var right := panel(counter,Color("75432e"))
	right.size_flags_stretch_ratio = 0.9
	label(right,trn("SERVİS","SERVE"),31)
	for i in range(game.state.plates.size()):
		var plate: Dictionary = game.state.plates[i]
		var names: Array = []
		for id in plate.items:
			var entry := game.ingredient(id)
			names.append(trn(entry.name,entry.en))
		var details := trn("Boş","Empty") if not plate.base else trn("Waffle","Waffle")+"\n"+", ".join(names)
		button(right,("%s %s\n%s" % [trn("Tabla","Plate"),i+1,details]),func(): selected_plate=i; build(),true,Color("397a4c") if selected_plate==i else Color("9d663b"))
	button(right,trn("Seçili müşteriye ver","Serve selected customer"),func():
		var ok := game.serve(selected_order,selected_plate)
		if ok:
			selected_order = -1
		tx(ok,trn("Sipariş ile tabak eşleşmiyor","Order and plate do not match")),selected_order>=0 and game.state.plates[selected_plate].base,Color("537b3a"))
	button(right,trn("Tablayı boşalt","Clear plate"),func():tx(game.discard_plate(selected_plate)),game.state.plates[selected_plate].base)
	label(right,trn("Tarife göre malzemeyi seç; doğru müşteriye teslim et.","Choose toppings by recipe; serve the right customer."),22)

func orders_panel() -> void:
	for order in game.state.orders:
		var recipe := game.recipe(order.recipe)
		var names: Array = []
		for id in recipe.items:
			var ingredient := game.ingredient(id)
			names.append(trn(ingredient.name,ingredient.en))
		var box := panel(dynamic_orders,Color("385b47") if selected_order==int(order.id) else Color("673c31"))
		button(box,"%s • %s" % [trn(order.name,order.en),trn(recipe.name,recipe.en)],func():selected_order=int(order.id);build())
		label(box,", ".join(names)+" • "+str(recipe.price),25)
		var progress := ProgressBar.new()
		progress.name = "Patience"+str(int(order.id))
		progress.max_value = order.max_patience
		progress.value = order.patience
		progress.show_percentage = false
		progress.custom_minimum_size.y = 20
		box.add_child(progress)
	if game.state.orders.is_empty():
		label(dynamic_orders,trn("Yeni müşteri bekleniyor","Waiting for a customer"),30)

func irons_panel() -> void:
	for i in range(game.state.irons.size()):
		var iron: Dictionary = game.state.irons[i]
		var box := panel(dynamic_irons,Color("533529"))
		label(box,"%s %s" % [trn("Makine","Iron"),i+1],26)
		match iron.phase:
			"empty":
				button(box,trn("Hamur dök","Pour batter"),func():tx(game.pour(i)),game.state.batter>0)
			"batter":
				button(box,trn("Pişirmeye başla","Start cook"),func():tx(game.begin_cook(i)))
			"cooking":
				label(box,trn("Pişiyor","Cooking"),25)
				button(box,trn("Çiğ atık","Discard raw"),func():tx(game.discard_iron(i)))
			"ready":
				button(box,trn("İdeal • Tabağa al","Ideal • Plate"),func():tx(game.plate_base(i,selected_plate),trn("Tabla dolu","Plate occupied")),not game.state.plates[selected_plate].base,Color("477b43"))
			"burnt":
				button(box,trn("Yanmış • Temizle","Burnt • Clean"),func():tx(game.discard_iron(i)),true,Color("a4423c"))
		var progress := ProgressBar.new()
		progress.name = "Cook"+str(i)
		progress.max_value = game.cook_time()+Model.IDEAL_WINDOW
		progress.value = iron.elapsed
		progress.show_percentage = false
		progress.custom_minimum_size.y = 20
		box.add_child(progress)

func build_summary() -> void:
	var box := panel(root,Color("70422a"))
	label(box,trn("Gün sonu","Day summary"),52)
	label(box,"%s: %s\n%s: %s\n%s: %s\n%s: %s\n%s: %s" % [
		trn("Teslimat","Orders served"),game.state.served,trn("Satış","Sales"),game.state.sales,
		trn("Bahşiş","Tips"),game.state.tips,trn("Kaçan müşteri","Missed customers"),game.state.missed,
		trn("İsraf","Waste"),game.state.waste],38)
	button(box,trn("Geliştirmelere devam et","Continue to upgrades"),func(): tx(game.next_day()),true,Color("41754b"))

func shape_key() -> String:
	var order_ids: Array = []
	var iron_phases: Array = []
	for order in game.state.orders:
		order_ids.append(order.id)
	for iron in game.state.irons:
		iron_phases.append(iron.phase)
	return str([game.state.phase,order_ids,iron_phases,game.state.batter,game.state.stock])

func _process(delta: float) -> void:
	if paused or corrupt_save or not game.active():
		return
	game.tick(delta)
	refresh_clock += delta
	save_clock += delta
	if refresh_clock >= 0.15:
		refresh_clock = 0.0
		if last_shape != shape_key():
			if not game.active():
				commit_save()
			build()
		else:
			update_hud()
			for order in game.state.orders:
				var p := root.find_child("Patience"+str(int(order.id)),true,false) as ProgressBar
				if p:
					p.value = order.patience
			for i in range(game.state.irons.size()):
				var p := root.find_child("Cook"+str(i),true,false) as ProgressBar
				if p:
					p.value = game.state.irons[i].elapsed
	if save_clock >= 5.0:
		save_clock = 0.0
		commit_save()
