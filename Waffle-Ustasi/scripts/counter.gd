extends Control
const Model = preload("res://scripts/core/game_state.gd")
const Store = preload("res://scripts/core/save_store.gd")
const Ads = preload("res://scripts/platform/ads_adapter.gd")
const Playfield = preload("res://scripts/ui/playfield.gd")
const ART_BACKGROUND = preload("res://assets/art/shop-background.png")
var game := Model.new()
var store := Store.new()
var ads := Ads.new()
var paused := false
var selected_plate := 0
var selected_order := -1
var status := ""
var root: VBoxContainer
var hud: Label
var message: Label
var save_clock := 0.0
var refresh_clock := 0.0
var corrupt_save := false
var ad_dialog: ConfirmationDialog
var last_shape := ""
var playfield: Control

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
		if is_instance_valid(playfield):
			playfield.input_enabled=false
			playfield.cancel(playfield.pointer)
		if is_instance_valid(root) and game.active():
			build.call_deferred()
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
	playfield = null
	if not has_node("Background"):
		var back := TextureRect.new()
		back.texture = ART_BACKGROUND
		back.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
		back.stretch_mode = TextureRect.STRETCH_KEEP_ASPECT_COVERED
		back.modulate = Color(0.35,0.28,0.24)
		back.mouse_filter = Control.MOUSE_FILTER_IGNORE
		back.name = "Background"
		add_child(back)
		move_child(back,0)
		back.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	root = VBoxContainer.new()
	root.add_theme_constant_override("separation",12)
	add_child(root)
	root.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	_apply_safe_area()
	var bar := row(root)
	hud = label(bar,"",32)
	hud.add_theme_color_override("font_shadow_color",Color("29120b"))
	hud.add_theme_constant_override("shadow_offset_x",2)
	hud.add_theme_constant_override("shadow_offset_y",3)
	hud.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	button(bar,"TR / EN",toggle_language)
	if game.active():
		button(bar,trn("Devam","Resume") if paused else trn("Duraklat","Pause"),toggle_pause)
	update_hud()
	message = label(root,status if not game.active() else "",24)
	message.visible = not game.active()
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
	playfield = Playfield.new()
	root.add_child(playfield)
	playfield.configure(game)
	playfield.selected_order=selected_order
	playfield.selected_plate=clampi(selected_plate,0,game.state.plates.size()-1)
	playfield.action_finished.connect(_field_action)

func _field_action(ok: bool, feedback: String) -> void:
	status=feedback
	selected_order=playfield.selected_order
	selected_plate=playfield.selected_plate
	if ok:
		commit_save()
	update_hud()

func build_summary() -> void:
	var box := panel(root,Color("70422a"))
	label(box,trn("Gün sonu","Day summary"),52)
	label(box,"%s: %s\n%s: %s\n%s: %s\n%s: %s\n%s: %s" % [
		trn("Teslimat","Orders served"),game.state.served,trn("Satış","Sales"),game.state.sales,
		trn("Bahşiş","Tips"),game.state.tips,trn("Kaçan müşteri","Missed customers"),game.state.missed,
		trn("İsraf","Waste"),game.state.waste],38)
	button(box,trn("Geliştirmelere devam et","Continue to upgrades"),func(): tx(game.next_day()),true,Color("41754b"))

func shape_key() -> String:
	return str(game.state.phase)

func _process(delta: float) -> void:
	if paused or corrupt_save or not game.active():
		return
	game.tick(delta)
	refresh_clock += delta
	save_clock += delta
	if not game.active():
		commit_save()
		build()
		return
	if refresh_clock >= 0.15:
		refresh_clock = 0.0
		update_hud()
	if save_clock >= 5.0:
		save_clock = 0.0
		commit_save()
