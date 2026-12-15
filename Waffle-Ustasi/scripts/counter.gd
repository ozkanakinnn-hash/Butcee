extends Control
const Model = preload("res://scripts/core/game_state.gd")
const Store = preload("res://scripts/core/save_store.gd")
const Ads = preload("res://scripts/platform/ads_adapter.gd")
const Playfield = preload("res://scripts/ui/playfield.gd")
const Engagement = preload("res://scripts/core/engagement.gd")
const SoundBank = preload("res://scripts/ui/sound_bank.gd")
const DecorPreview = preload("res://scripts/ui/decor_preview.gd")
const ART_BACKGROUND = preload("res://assets/art/shop-background-v08.webp")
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
var install_notice:=""
var save_clock := 0.0
var refresh_clock := 0.0
var corrupt_save := false
var ad_dialog: ConfirmationDialog
var ad_button: Button
var last_shape := ""
var playfield: Control
var shop_filter := "available"
var shop_tab := "home"
var in_main_menu:=false
var summary_rewards:=false
var task_filter:="daily"
var decor_filter:="wall"
var sound_bank:Node
var iron_phases:Array=[]
var date_clock:=0.0
const SIM_STEP:=0.05
const MAX_FRAME_DELTA:=0.25
var sim_accumulator:=0.0
var preference_save_delay:=-1.0
var foreground:=true
var ad_ui_clock:=0.0
var ui_theme_cache:Dictionary={}
var upgrade_icon_cache:Dictionary={}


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
	ads.changed.connect(_ad_changed)
	sound_bank=SoundBank.new()
	sound_bank.sound_enabled=game.state.engagement.sound
	sound_bank.music_enabled=game.state.engagement.music
	add_child(sound_bank)
	sound_bank.apply_preferences(game.state.engagement)
	if not corrupt_save and game.sync_calendar():commit_save()
	if corrupt_save:
		status = trn("Kayıt okunamadı. Yeni kayıt için onay gerekli.","Save unreadable. Confirm before starting a new save.")
	build()

func _notification(what: int) -> void:
	if what == NOTIFICATION_APPLICATION_PAUSED or what == NOTIFICATION_APPLICATION_FOCUS_OUT:
		foreground=false
		paused = true
		sim_accumulator=0.0
		if is_instance_valid(sound_bank):sound_bank.suspend(true)
		if is_instance_valid(playfield):
			playfield.input_enabled=false
			playfield.cancel(playfield.pointer)
		if is_instance_valid(root) and game.active():
			build.call_deferred()
		commit_save()
	if what in [NOTIFICATION_APPLICATION_RESUMED,NOTIFICATION_APPLICATION_FOCUS_IN]:
		foreground=true
		if is_instance_valid(sound_bank):sound_bank.suspend(paused and game.active())
	if what == NOTIFICATION_WM_CLOSE_REQUEST:
		commit_save()

func commit_save() -> void:
	preference_save_delay=-1.0
	if not corrupt_save and not store.save(game.state):
		status = trn("Kayıt başarısız!","Save failed!")
		if is_instance_valid(message):
			message.text = status

func theme_style(color: Color, border_color: Color = Color("ba7947")) -> StyleBoxFlat:
	var key:=str([color.to_html(),border_color.to_html()])
	if ui_theme_cache.has(key):return ui_theme_cache[key]
	var s := StyleBoxFlat.new()
	s.bg_color = color
	s.border_color = border_color
	s.set_border_width_all(3)
	s.set_corner_radius_all(16)
	s.content_margin_left = 16
	s.content_margin_right = 16
	s.content_margin_top = 6
	s.content_margin_bottom = 6
	ui_theme_cache[key]=s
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
	in_main_menu=paused
	sim_accumulator=0.0
	if is_instance_valid(sound_bank):sound_bank.suspend(paused)
	commit_save()
	build()

func build() -> void:
	if preference_save_delay>=0:commit_save()
	if is_instance_valid(root):
		remove_child(root)
		root.queue_free()
	ad_button = null
	playfield = null
	if not has_node("KitchenBackdrop"):
		var dark:=ColorRect.new()
		dark.name="KitchenBackdrop"
		dark.color=Color("29342e")
		dark.mouse_filter=Control.MOUSE_FILTER_IGNORE
		add_child(dark);move_child(dark,0)
		dark.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	if not has_node("Background"):
		var back := TextureRect.new()
		back.texture = ART_BACKGROUND
		back.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
		back.stretch_mode = TextureRect.STRETCH_KEEP_ASPECT_COVERED
		back.modulate = Color(0.35,0.28,0.24)
		back.mouse_filter = Control.MOUSE_FILTER_IGNORE
		back.name = "Background"
		add_child(back)
		move_child(back,1)
		back.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	get_node("Background").visible=not game.active() or paused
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
	if not game.active():button(bar,"TR / EN",toggle_language)
	if game.active():
		var menu_button:=button(bar,trn("Devam","Resume") if paused else trn("⌂ Ana Menü","⌂ Main Menu"),toggle_pause,not ads.busy(),Color("9c3d34"))
		menu_button.size_flags_horizontal=Control.SIZE_SHRINK_END
		menu_button.custom_minimum_size.x=260
	elif game.state.phase=="shop" and shop_tab!="home":
		button(bar,trn("⌂ Ana Menü","⌂ Main Menu"),func():shop_tab="home";build(),not ads.busy(),Color("9c3d34"))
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

static func safe_margins(view_size:Vector2,screen_size:Vector2,safe:Rect2) -> Vector4:
	var margin:=Vector4(36.0,24.0,36.0,24.0)
	if screen_size.x<=0 or screen_size.y<=0 or safe.size.x<=0 or safe.size.y<=0:return margin
	var scale:=view_size/screen_size
	margin.x+=clampf(safe.position.x*scale.x,0,view_size.x*0.2)
	margin.y+=clampf(safe.position.y*scale.y,0,view_size.y*0.2)
	margin.z+=clampf((screen_size.x-safe.end.x)*scale.x,0,view_size.x*0.2)
	margin.w+=clampf((screen_size.y-safe.end.y)*scale.y,0,view_size.y*0.2)
	return margin

func _apply_safe_area() -> void:
	if not is_instance_valid(root):
		return
	var margin := Vector4(36.0,24.0,36.0,24.0)
	if OS.has_feature("mobile"):
		margin=safe_margins(size,Vector2(DisplayServer.screen_get_size()),Rect2(DisplayServer.get_display_safe_area()))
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
	if game.active():
		hud.text="%s %d  •  %02d:%02d  •  %d G  •  %d Token" % [trn("Gün","Day"),game.state.day,clock/60,clock%60,game.state.gold,game.state.tokens]
		return
	hud.text = "%s %s  •  %s %s  •  %s %s%%  •  %s %s  •  %s %s" % [
		trn("Sonsuz","Endless") if game.state.day>100 else trn("Gün","Day"),game.state.day,trn("Süre","Time"),"%02d:%02d" % [clock/60,clock%60],
		trn("Memnuniyet","Satisfaction"),game.state.satisfaction,trn("Altın","Gold"),game.state.gold,
		trn("Token","Tokens"),game.state.tokens]

func buy_upgrade(item:Dictionary,currency:String) -> void:
	var ok:bool=game.buy(item.id,currency)
	if ok:
		install_notice=trn(item.name,item.en)
		sound_bank.play_event("gift")
	tx(ok)

func build_shop() -> void:
	if shop_tab=="home":
		var home:=panel(root,Color("71412c"))
		label(home,"Waffle Ustası",52)
		label(home,trn("Dükkânı hazırlayıp yeni güne başla.","Prepare your shop and open for the day."),29)
		for entry in [["menu",trn("Tezgâh malzemeleri","Counter ingredients")],["upgrades",trn("Geliştirmeler","Upgrades")],["rewards",trn("Ödüller ve görevler","Rewards and quests")],["decor",trn("Dekorasyon","Decor")],["settings",trn("Ayarlar","Settings")]]:
			button(home,entry[1],func():shop_tab=entry[0];build(),not ads.busy(),Color("936039"))
		_build_shop_bottom()
		return
	var navigation:=row(root)
	for entry in [["menu",trn("Tezgâh","Counter")],["upgrades",trn("Geliştirmeler","Upgrades")],["rewards",trn("Ödüller","Rewards")],["decor",trn("Dekorasyon","Decor")],["settings",trn("Ayarlar","Settings")]]:
		button(navigation,entry[1],func():shop_tab=entry[0];build(),not ads.busy(),Color("41754b") if shop_tab==entry[0] else Color("75432e"))
	if shop_tab=="menu":
		build_counter_menu(root)
		_build_shop_bottom()
		return
	if shop_tab=="rewards":
		build_rewards(root)
		_build_shop_bottom()
		return
	if shop_tab=="decor":
		build_decor(root)
		_build_shop_bottom()
		return
	if shop_tab=="settings":
		build_settings(root)
		_build_shop_bottom()
		return
	label(root,trn("Waffle Ustası • Tezgâhı geliştir","Waffle Master • Upgrade the counter"),40)
	label(root,trn("Altın veya token ile satın al. Reklam zorunlu değil.","Buy with gold or tokens. Ads are optional."),27)
	if not install_notice.is_empty():
		var notice:=label(root,trn("✓ Kuruldu: ","✓ Installed: ")+install_notice,28)
		notice.modulate.a=0.05
		var tween:=notice.create_tween()
		tween.tween_property(notice,"modulate:a",1.0,0.3)
		tween.tween_interval(1.4)
		tween.tween_property(notice,"modulate:a",0.0,0.35)
		install_notice=""
	var filters:=row(root)
	for entry in [["available",trn("Yakındaki","Upcoming")],["machines",trn("Makineler","Machines")],["materials",trn("Malzemeler","Materials")],["all",trn("Tümü","All")]]:
		button(filters,entry[1],func():shop_filter=entry[0];build(),true,Color("41754b") if shop_filter==entry[0] else Color("75432e"))
	label(root,trn("Günlük hedef","Daily goal")+" "+str(game.goal_target())+" • "+str(game.day_rules().goal_gold)+" G",26)
	var scroll := ScrollContainer.new()
	scroll.size_flags_vertical = Control.SIZE_EXPAND_FILL
	root.add_child(scroll)
	var grid := GridContainer.new()
	grid.columns = 2 if size.x<1600.0 else 3
	scroll.horizontal_scroll_mode=ScrollContainer.SCROLL_MODE_DISABLED
	grid.add_theme_constant_override("h_separation",12)
	grid.add_theme_constant_override("v_separation",12)
	grid.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	scroll.add_child(grid)
	var upgrades: Array=game.catalog.upgrades.duplicate()
	upgrades.sort_custom(func(a,b):return int(a.day)<int(b.day))
	for item in upgrades:
		if shop_filter=="available" and (game.owned(item.id) or int(item.day)>game.state.day+3):
			continue
		if shop_filter=="machines" and item.get("station","")=="material":
			continue
		if shop_filter=="materials" and item.get("station","")!="material":
			continue
		var card := panel(grid,Color("6a3a29"))
		var heading:=row(card)
		var art:=TextureRect.new()
		art.custom_minimum_size=Vector2(92,82)
		art.expand_mode=TextureRect.EXPAND_IGNORE_SIZE
		art.stretch_mode=TextureRect.STRETCH_KEEP_ASPECT_CENTERED
		art.texture=upgrade_icon(item)
		heading.add_child(art)
		var name_label:=label(heading,trn(item.name,item.en),29)
		name_label.size_flags_horizontal=Control.SIZE_EXPAND_FILL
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
			button(buttons,"%s %s" % [item.gold,trn("altın","gold")],func(): buy_upgrade(item,"gold"),game.can_buy(item.id,"gold"),Color("8d642a"))
			button(buttons,"%s token" % item.tokens,func(): buy_upgrade(item,"tokens"),game.can_buy(item.id,"tokens"),Color("64538e"))
	_build_shop_bottom()

func build_counter_menu(parent:Node) -> void:
	var chosen:Array=game.active_menu()
	label(parent,trn("Tezgâh malzemeleri","Counter ingredients")+" • "+str(chosen.size())+"/8",38)
	label(parent,trn("Gün başlamadan aktif malzemeleri seç. Müşteriler bu malzemelerle hazırlanabilen tarifleri ister.","Choose active ingredients before opening. Orders only use these ingredients."),24)
	button(parent,trn("Önerilen seçime dön","Restore recommended selection"),func():tx(game.set_counter_menu([])),not ads.busy(),Color("41754b"))
	var body:=scroll_body(parent)
	var grid:=GridContainer.new()
	grid.columns=3 if size.x>=1600 else 2
	grid.size_flags_horizontal=Control.SIZE_EXPAND_FILL
	body.add_child(grid)
	for item in game.catalog.ingredients:
		var id:String=item.id
		if not game.unlocked(item):continue
		var marked:bool=id in chosen
		var card:=panel(grid,Color("64422f"))
		var text:=trn(item.name,item.en)+(" ✓" if marked else "")
		button(card,text,func():
			var next:Array=game.active_menu().duplicate()
			if id in next:next.erase(id)
			else:next.append(id)
			if next.is_empty():
				status=trn("En az bir waffle tarifi gerekli.","At least one waffle recipe is required.")
				build()
				return
			tx(game.set_counter_menu(next),trn("8 malzeme sınırı veya en az bir geçerli waffle tarifi gerekli.","Maximum 8 ingredients and at least one valid waffle recipe.")),marked or chosen.size()<Model.MENU_LIMIT,Color("41754b") if marked else Color("8b5b3e"))

func _build_shop_bottom() -> void:
	var bottom := row(root)
	_build_ad_offer(bottom)
	button(bottom,trn("Günü başlat","Start day"),func():
		if ads.busy(): return
		paused = false
		if is_instance_valid(sound_bank):sound_bank.suspend(false)
		selected_order = -1
		selected_plate = 0
		iron_phases=[]
		tx(game.start_day()),not ads.busy(),Color("487441"))

func scroll_body(parent: Node) -> VBoxContainer:
	var scroll:=ScrollContainer.new()
	scroll.size_flags_vertical=Control.SIZE_EXPAND_FILL
	scroll.horizontal_scroll_mode=ScrollContainer.SCROLL_MODE_DISABLED
	parent.add_child(scroll)
	var body:=VBoxContainer.new()
	body.size_flags_horizontal=Control.SIZE_EXPAND_FILL
	body.add_theme_constant_override("separation",12)
	scroll.add_child(body)
	return body

func build_rewards(parent: Node) -> void:
	var e:Dictionary=game.state.engagement
	var date:=Time.get_date_string_from_system()
	var body:=scroll_body(parent)
	var event_name:=Engagement.event_name(str(e.active_event),game.state.language=="en")
	label(body,trn("Günlük giriş • ","Daily login • ")+event_name,34)
	var reward_row:=row(body)
	for i in range(7):
		var card:=panel(reward_row,Color("47774f") if i<int(e.login_cycle) else Color("715039") if i==int(e.login_cycle) else Color("4d332b"))
		label(card,trn("Gün ","Day ")+str(i+1),21)
		var reward:=str(Engagement.LOGIN_GOLD[i])+" G" if Engagement.LOGIN_GOLD[i]>0 else str(Engagement.LOGIN_TOKEN[i])+" token" if Engagement.LOGIN_TOKEN[i]>0 else trn("Özel tabela*","Special sign*")
		label(card,reward,22)
	button(body,trn("Giriş ödülünü al","Claim login reward") if Engagement.login_available(game.state,date) else trn("Bugünkü ödül alındı / kullanılamıyor","Today's reward claimed / unavailable"),
		func():_reward_tx(Engagement.claim_login(game.state,Time.get_date_string_from_system())),Engagement.login_available(game.state,date) and not ads.busy(),Color("47774f"))
	label(body,trn("Kaçırılan gün seriyi sıfırlamaz. *Tabela tekrar kazanılırsa 200 altın.","Missed days do not reset the cycle. *Repeat sign reward: 200 gold."),22)
	var filters:=row(body)
	for entry in [["daily",trn("Günlük görevler","Daily quests")],["weekly",trn("Haftalık görevler","Weekly quests")],["lifetime",trn("Başarımlar","Achievements")]]:
		button(filters,entry[1],func():task_filter=entry[0];build(),true,Color("41754b") if task_filter==entry[0] else Color("75432e"))
	label(body,trn("Kusursuz: ilk doğru teslimat, kalan süre en az %45. En iyi seri: ","Perfect: correct on first try, at least 45% time left. Best streak: ")+str(int(e.lifetime.best_streak)),23)
	for item in Engagement.TASKS:
		if item.period!=task_filter:continue
		var task_card:=panel(body,Color("65412e"))
		var line:=row(task_card)
		label(line,trn(item.tr,item.en)+"  %s/%s"%[mini(Engagement.progress(e,item),int(item.goal)),item.goal],26).size_flags_horizontal=Control.SIZE_EXPAND_FILL
		var is_paid:=Engagement.claimed(e,item)
		var reward_text:="%s G"%item.gold+(" +%s token"%item.tokens if item.tokens>0 else "")
		button(line,trn("Alındı","Claimed") if is_paid else trn("Al: ","Claim: ")+reward_text,func():_reward_tx(Engagement.claim_task(game.state,item.id,Time.get_date_string_from_system())),
			not is_paid and Engagement.progress(e,item)>=int(item.goal) and not ads.busy(),Color("47774f"))
		var progress:=ProgressBar.new()
		progress.max_value=float(item.goal);progress.value=float(Engagement.progress(e,item))
		progress.show_percentage=false;progress.custom_minimum_size=Vector2(0,14)
		task_card.add_child(progress)

func _reward_tx(ok: bool) -> void:
	if ok and is_instance_valid(sound_bank):sound_bank.play_event("gift")
	if not ok:commit_save() # rollover may have banked a completed quest
	tx(ok,trn("Ödül şu an alınamaz","Reward unavailable now"))

func build_decor(parent: Node) -> void:
	var e:Dictionary=game.state.engagement
	var heading:=row(parent)
	var info:=panel(heading)
	label(info,trn("Dükkânını kişiselleştir","Personalize your shop"),32)
	label(info,trn("Görünüm değişir; gelir ve oyun kuralları değişmez.","Visual changes only; no income or gameplay bonus."),22)
	var preview:=DecorPreview.new()
	preview.engagement=e
	preview.size_flags_horizontal=Control.SIZE_EXPAND_FILL
	preview.custom_minimum_size=Vector2(400,215)
	heading.add_child(preview)
	var filters:=row(parent)
	for entry in [["wall",trn("Duvar","Wall")],["counter",trn("Tezgâh","Counter")],["light",trn("Işık","Lighting")],["sign",trn("Tabela","Sign")],["decor",trn("Süs","Decor")]]:
		button(filters,entry[1],func():decor_filter=entry[0];build(),true,Color("41754b") if decor_filter==entry[0] else Color("75432e"))
	var body:=scroll_body(parent)
	for item in Engagement.COSMETICS:
		if item.group!=decor_filter:continue
		var card:=panel(body,Color("65412e"))
		var line:=row(card)
		var swatch:=ColorRect.new();swatch.color=Color(item.color);swatch.custom_minimum_size=Vector2(56,56);line.add_child(swatch)
		label(line,trn(item.tr,item.en),26).size_flags_horizontal=Control.SIZE_EXPAND_FILL
		var owned:bool=item.id in e.owned
		if owned:
			var equipped:bool=e.equipped.get(item.group)==item.id
			button(line,trn("Kullanılıyor","Equipped") if equipped else trn("Kullan","Equip"),func():tx(Engagement.equip(game.state,item.id)),not equipped and not ads.busy(),Color("47774f"))
		elif item.get("gift",false):
			label(line,trn("7. giriş ödülü","7th login reward"),22)
		else:
			button(line,str(item.gold)+" G",func():tx(Engagement.purchase(game.state,item.id,"gold")),Engagement.can_buy(game.state,item.id,"gold") and not ads.busy(),Color("8d642a"))
			button(line,str(item.tokens)+" token",func():tx(Engagement.purchase(game.state,item.id,"tokens")),Engagement.can_buy(game.state,item.id,"tokens") and not ads.busy(),Color("64538e"))

func build_settings(parent: Node) -> void:
	var body:=scroll_body(parent)
	button(body,"TR / EN",toggle_language)
	label(body,trn("Ses ve müzik","Sound and music"),38)
	for entry in [["sound",trn("Ses efektleri","Sound effects")],["music",trn("Arka plan müziği","Background music")],["voice",trn("Müşteri replikleri","Customer voices")]]:
		var key:String=entry[0]
		button(body,entry[1]+" • "+(trn("Açık","On") if game.state.engagement[key] else trn("Kapalı","Off")),func():
			game.state.engagement[key]=not game.state.engagement[key]
			sound_bank.apply_preferences(game.state.engagement)
			tx(true),not ads.busy())
	for entry in [["sfx_volume",trn("Efekt seviyesi","Effect volume")],["music_volume",trn("Müzik seviyesi","Music volume")],["voice_volume",trn("Konuşma seviyesi","Voice volume")]]:
		var key:String=entry[0]
		label(body,entry[1],24)
		var slider:=HSlider.new()
		slider.min_value=0;slider.max_value=100;slider.step=5;slider.value=game.state.engagement[key]
		slider.custom_minimum_size.y=46
		body.add_child(slider)
		slider.value_changed.connect(func(value:float):
			game.state.engagement[key]=int(value)
			sound_bank.apply_preferences(game.state.engagement)
			preference_save_delay=0.4)
	label(body,trn("Grafik kalitesi / FPS","Graphics quality / FPS"),28)
	for entry in [["low","30 FPS"],["medium","45 FPS"],["high","60 FPS"]]:
		var key:String=entry[0]
		button(body,entry[1]+(" ✓" if game.state.engagement.quality==key else ""),func():
			game.state.engagement.quality=key
			sound_bank.apply_preferences(game.state.engagement)
			tx(true),not ads.busy())
	label(body,trn("Reklam sadece isteğe bağlıdır. Kozmetik gerçek para satışı bu sürümde kapalı.","Ads are optional. Real-money cosmetic sales are disabled in this version."),24)

func upgrade_icon(item: Dictionary) -> AtlasTexture:
	if upgrade_icon_cache.has(item.id):return upgrade_icon_cache[item.id]
	var source: Texture2D=Playfield.SPRITES
	var columns:=4
	var cell:=6
	if item.get("station","")=="material":
		for ingredient in game.catalog.ingredients:
			if ingredient.unlock==item.id:
				cell=int(ingredient.cell)
				match ingredient.atlas:
					"a": source=Playfield.TOPPINGS_A;columns=5
					"b": source=Playfield.TOPPINGS_B;columns=5
				break
	else:
		for station in game.catalog.stations:
			if station.id==item.get("station",""):
				cell=int(station.icon)
				if station.atlas=="b": source=Playfield.TOPPINGS_B;columns=5
				break
	var unit:=source.get_size()/float(columns)
	var atlas:=AtlasTexture.new()
	atlas.atlas=source
	atlas.region=Rect2(Vector2(cell%columns,floori(float(cell)/columns))*unit,unit).grow(-1.5)
	upgrade_icon_cache[item.id]=atlas
	return atlas

func _build_ad_offer(parent: Node) -> void:
	ad_button = button(parent,"",_request_ad,false,Color("62538c"))
	if ads.privacy_available():
		button(parent,trn("Reklam gizliliği","Ad privacy"),ads.open_privacy,not ads.busy())
	_update_ad_offer()

func _update_ad_offer() -> void:
	if not is_instance_valid(ad_button) or not game.state.phase in ["shop","summary"]:
		return
	var remaining := game.ad_remaining(Time.get_date_string_from_system())
	var title := trn("İsteğe bağlı video +3 token","Optional video +3 tokens")
	if ads.mock_enabled:
		title = trn("Simülasyon +3 token","Mock +3 tokens")
	elif ads.available():
		title = trn("Test videosu +3 token","Test video +3 tokens")
	elif not ads.available():
		title = trn("Reklam şu an yok","Ads unavailable")
	if ads.busy():
		title = trn("Reklam işlemi sürüyor…","Ad in progress…")
	elif remaining <= 0:
		title = trn("Günlük reklam hakkı doldu","Daily reward limit reached")
	elif ads.cooldown_seconds()>0:
		title = trn("Sonraki video","Next video")+" %ss" % ads.cooldown_seconds()
	else:
		title += " (%s/5)" % remaining
	if ad_button.text!=title:ad_button.text = title
	var disabled:=not ads.can_request() or remaining<=0 or corrupt_save
	if ad_button.disabled!=disabled:ad_button.disabled=disabled

func _ad_changed() -> void:
	if not is_instance_valid(root):
		return
	if game.state.phase in ["shop","summary"]:
		build()

func _request_ad() -> void:
	if corrupt_save or game.state.phase not in ["shop","summary"] or game.ad_remaining(Time.get_date_string_from_system())<=0:
		return
	if not ads.request():
		return
	if not ads.mock_enabled:
		return
	ad_dialog = ConfirmationDialog.new()
	ad_dialog.title = trn("Reklam simülasyonu","Mock advertisement")
	ad_dialog.dialog_text = trn("Gerçek reklam değildir. Tamamla: +3 token; İptal: ödül yok.","No live ad. Complete: +3 tokens; Cancel: no reward.")
	ad_dialog.ok_button_text = trn("Testi tamamla","Complete test")
	add_child(ad_dialog)
	ad_dialog.confirmed.connect(func(): ads.finish_test(true))
	ad_dialog.canceled.connect(func(): ads.finish_test(false))
	ad_dialog.close_requested.connect(func(): ads.finish_test(false))
	ad_dialog.popup_centered(Vector2i(720,300))

func _ad_finished(receipt: String, complete: bool) -> void:
	if is_instance_valid(ad_dialog):
		ad_dialog.queue_free()
	var ok := game.reward_ad(receipt,Time.get_date_string_from_system(),complete)
	status = trn("+3 token eklendi","+3 tokens added") if ok else trn("Ödül yok; reklam tamamlanmadı veya kullanılamıyor. Oyuna devam edebilirsin.","No reward; ad incomplete or unavailable. You can keep playing.")
	if ok:
		commit_save()
	build()

func build_counter() -> void:
	if paused:
		label(root,trn("Ana Menü • Oyun kaydedildi","Main Menu • Game saved"),52)
		build_settings(root)
		button(root,trn("Mutfağa dön","Return to kitchen"),toggle_pause)
		return
	playfield = Playfield.new()
	root.add_child(playfield)
	playfield.configure(game)
	playfield.selected_order=selected_order
	playfield.selected_plate=clampi(selected_plate,0,game.state.plates.size()-1)
	playfield.action_finished.connect(_field_action)
	if is_instance_valid(sound_bank):
		playfield.sound_requested.connect(sound_bank.play_event)
		playfield.voice_requested.connect(sound_bank.play_voice)

func _field_action(ok: bool, feedback: String) -> void:
	status=feedback
	selected_order=playfield.selected_order
	selected_plate=playfield.selected_plate
	if ok:
		commit_save()
	update_hud()

func build_summary() -> void:
	if summary_rewards:
		button(root,trn("Gün sonuna dön","Back to day summary"),func():summary_rewards=false;build())
		build_rewards(root)
		return
	var box := panel(root,Color("70422a"))
	label(box,trn("Gün sonu","Day summary"),52)
	label(box,"%s: %s\n%s: %s\n%s: %s\n%s: %s\n%s: %s" % [
		trn("Teslimat","Orders served"),game.state.served,trn("Satış","Sales"),game.state.sales,
		trn("Bahşiş","Tips"),game.state.tips,trn("Kaçan müşteri","Missed customers"),game.state.missed,
		trn("İsraf","Waste"),game.state.waste],38)
	label(box,trn("Çalınan altın","Stolen gold")+": "+str(game.state.stolen)+"  •  "+trn("Ödenmeyen satış","Unpaid sales")+": "+str(game.state.unpaid),30)
	label(box,trn("Güvenlik gideri","Safety fees")+": "+str(game.state.security_cost)+"  •  "+trn("İkram","Help")+": "+str(game.state.gifts)+"  •  "+trn("Görev bonusu","Goal bonus")+": "+str(game.state.goal_bonus),30)
	label(box,trn("En iyi kusursuz seri","Best perfect streak")+": "+str(game.state.engagement.lifetime.best_streak),25)
	button(box,trn("Ödüller ve görevler","Rewards and quests"),func():summary_rewards=true;build(),not ads.busy(),Color("8e6540"))
	_build_ad_offer(row(box))
	button(box,trn("Geliştirmelere devam et","Continue to upgrades"),func():
		if not ads.busy():
			summary_rewards=false
			shop_tab="home"
			tx(game.next_day()),not ads.busy(),Color("41754b"))

func shape_key() -> String:
	return str(game.state.phase)

func advance_simulation(delta:float) -> int:
	if paused or not foreground or corrupt_save or ads.busy() or not game.active():
		sim_accumulator=0.0
		return 0
	sim_accumulator+=clampf(delta,0.0,MAX_FRAME_DELTA)
	var steps:=0
	while sim_accumulator+0.0000001>=SIM_STEP and game.active():
		sim_accumulator=maxf(0.0,sim_accumulator-SIM_STEP)
		game.tick(SIM_STEP)
		steps+=1
	return steps

func _process(delta: float) -> void:
	ads.poll()
	if preference_save_delay>=0:
		preference_save_delay-=delta
		if preference_save_delay<=0:commit_save()
	date_clock+=delta
	if date_clock>=1.0:
		date_clock=0.0
		if not corrupt_save and not ads.busy() and game.sync_calendar():
			commit_save()
			build()
	ad_ui_clock+=delta
	if ad_ui_clock>=0.25:
		ad_ui_clock=0.0
		_update_ad_offer()
	if paused or not foreground or corrupt_save or ads.busy() or not game.active():
		sim_accumulator=0.0
		if is_instance_valid(sound_bank):sound_bank.set_cooking(false)
		return
	advance_simulation(delta)
	for i in range(game.state.irons.size()):
		var phase:String=game.state.irons[i].phase
		if i>=iron_phases.size():iron_phases.append("")
		# Playfield emits the ready cue from the same visual phase transition.
		if phase!=iron_phases[i] and phase=="ready" and is_instance_valid(sound_bank) and not is_instance_valid(playfield):
			sound_bank.play_event("ready")
		iron_phases[i]=phase
	if is_instance_valid(sound_bank):
		var audible:bool=playfield.audible_cooking() if is_instance_valid(playfield) else game.state.irons.any(func(iron):return iron.phase=="cooking")
		sound_bank.set_cooking(audible)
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
