extends Control
const CafeTheme=preload("res://scripts/ui/theme_v123.gd")
const TouchScroll=preload("res://scripts/ui/touch_scroll.gd")
const Model = preload("res://scripts/core/game_state.gd")
const Store = preload("res://scripts/core/save_store.gd")
const Trace=preload("res://scripts/core/stability_trace.gd")
const ExitInfo=preload("res://scripts/platform/android_exit_info.gd")
const Ads = preload("res://scripts/platform/ads_adapter.gd")
const AutoAds = preload("res://scripts/platform/auto_ads.gd")
const Playfield = preload("res://scripts/ui/playfield.gd")
const Engagement = preload("res://scripts/core/engagement.gd")
const SoundBank = preload("res://scripts/ui/sound_bank.gd")
const DecorPreview = preload("res://scripts/ui/decor_preview.gd")
const BackRoom=preload("res://scripts/ui/back_room.gd")
const Premium=preload("res://scripts/ui/premium_art.gd")
const Brand=preload("res://scripts/ui/brand.gd")
const L10N=preload("res://scripts/core/locale.gd")
const Expansion=preload("res://scripts/core/expansion.gd")
const SharePoster=preload("res://scripts/ui/share_poster.gd")
const ShareExport=preload("res://scripts/platform/share_export.gd")
var campaign:Model
var mode_id:=""
var challenge_new_record:=false
var exporting_share:=false
var signature_edit:LineEdit
const ART_BACKGROUND = preload("res://assets/art/shop-background.png")
var game := Model.new()
var store := Store.new()
var diagnostic_trace:RefCounted
var ads := Ads.new()
var auto_ads := AutoAds.new(ads)
var away_since := 0.0
var skip_return_ad := false
var suggest_buttons: Array[Button] = []
var paused := false
var selected_plate := 0
var selected_order := -1
var status := ""
var root: VBoxContainer
var event_hud:Label
var hud: Label
var time_hud:Label
var gold_hud:Label
var token_hud:Label
var active_hud:=false
var message: Label
var install_notice:=""
var save_clock := 0.0
var refresh_clock := 0.0
var corrupt_save := false
var ad_dialog: ConfirmationDialog
var ad_button: Button
var ad_kind:="tokens"
var pending_ad_kind:="tokens"
var pending_ad_date:=""
var last_shape := ""
var playfield: Control
var shop_filter := "available"
var shop_tab := "home"
var menu_filter:="unlocked"
var menu_replace_id:=""
var ingredient_icon_cache:Dictionary={}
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
var app_resumed:=true
var app_focused:=true
var save_retry_pending:=false
var save_retry_clock:=0.0
var reward_save_pending:=false
var ad_ui_clock:=0.0
var ui_theme_cache:Dictionary={}
var upgrade_icon_cache:Dictionary={}
var ui_generation:=0
var building_ui:=false
var deferred_build_pending:=false


func trn(turkish: String, english: String) -> String:
	return L10N.pick(str(game.state.language),turkish,english)

func _ready() -> void:
	if OS.has_feature("android"):
		# Full-screen mode activates immersive system UI on Android. iOS
		# uses its app window; safe insets protect the home indicator/camera.
		DisplayServer.window_set_mode(DisplayServer.WINDOW_MODE_FULLSCREEN)
	resized.connect(_apply_safe_area)
	diagnostic_trace=Trace.new(store.path)
	trace_stage("launch")
	var loaded := store.load_state()
	if not loaded.is_empty():
		game.state = loaded
	elif store.exists():
		corrupt_save = true
	elif OS.has_feature("mobile"):
		game.state.language=Brand.default_language(OS.get_locale())
	trace_stage("save_loaded")
	# Frame rate is fixed (see SoundBank.STABLE_FPS); keep full visual effects.
	game.state.engagement.quality="high"
	if diagnostic_trace.previous_crashed():show_crash_report.call_deferred()
	ads.finished.connect(_ad_finished)
	auto_ads.log_line=trace_stage
	ads.changed.connect(_ad_changed)
	sound_bank=SoundBank.new()
	sound_bank.sound_enabled=game.state.engagement.sound
	sound_bank.music_enabled=game.state.engagement.music
	add_child(sound_bank)
	sound_bank.apply_preferences(game.state.engagement)
	ads.set_foreground(foreground)
	_sync_audio_suspend()
	ads.refresh_consent()
	if not corrupt_save and game.sync_calendar():commit_save()
	if corrupt_save:
		status = trn("Kayıt okunamadı. Yeni kayıt için onay gerekli.","Save unreadable. Confirm before starting a new save.")
	build()

func _notification(what: int) -> void:
	match what:
		NOTIFICATION_APPLICATION_PAUSED:
			app_resumed=false
			# Only a real trip to another app counts: not an ad, share sheet or link we opened.
			away_since=0.0 if ads.busy() or skip_return_ad else Time.get_unix_time_from_system()
			skip_return_ad=false
		NOTIFICATION_APPLICATION_FOCUS_OUT:app_focused=false
		NOTIFICATION_APPLICATION_RESUMED:app_resumed=true
		NOTIFICATION_APPLICATION_FOCUS_IN:app_focused=true
		NOTIFICATION_WM_CLOSE_REQUEST:
			if is_node_ready():
				commit_save()
				if is_instance_valid(sound_bank):sound_bank.shutdown()
			return
		NOTIFICATION_OS_MEMORY_WARNING:
			# Android onLowMemory: leave a trace so a later system kill is diagnosable.
			if is_node_ready():trace_stage("memory_warning")
			return
		NOTIFICATION_WM_GO_BACK_REQUEST:
			# Android back button / edge swipe: never quit silently (quit_on_go_back is off).
			# Deferred: the engine propagates this notification, so children cannot be added now.
			if is_node_ready():handle_back.call_deferred()
			return
		_:return
	var was_foreground:=foreground
	foreground=app_resumed and app_focused
	ads.set_foreground(foreground)
	if not is_node_ready():return
	if not foreground and was_foreground:
		trace_stage("background")
		if game.active():paused=true
		sim_accumulator=0.0
		if is_instance_valid(playfield):
			playfield.input_enabled=false
			playfield.cancel_all()
		if is_instance_valid(root) and game.active():
			build.call_deferred()
		commit_save()
	_sync_audio_suspend()
	if foreground and not was_foreground:
		trace_stage("foreground")
		if OS.has_feature("android"):DisplayServer.window_set_mode(DisplayServer.WINDOW_MODE_FULLSCREEN)
		_apply_safe_area()
		_update_ad_offer()
		var away:=Time.get_unix_time_from_system()-away_since if away_since>0.0 else 0.0
		away_since=0.0
		if away>=AutoAds.AWAY_SECONDS:get_tree().create_timer(0.4).timeout.connect(_return_ad)

func _return_ad()->void:
	if foreground and not corrupt_save and not _dialog_open():auto_ads.show("open")

func _dialog_open()->bool:
	return get_children().any(func(child):return child is AcceptDialog and child.visible)

var checkpoint_clock:=0.0
## Mid-service journal entries (every 5 s, plus incidents) so a crash during a day
## shows how far the day got and how much memory was in use.
func service_checkpoint(delta:float)->void:
	if not game.active():checkpoint_clock=0.0;return
	checkpoint_clock+=delta
	var incident:String=str(game.state.incident.get("kind",""))
	if checkpoint_clock<5.0 and incident==last_traced_incident:return
	checkpoint_clock=0.0;last_traced_incident=incident
	trace_stage("service t=%d orders=%d incident=%s mem=%dMB tex=%dMB" % [int(game.state.time),game.state.orders.size(),incident if not incident.is_empty() else "-",int(Performance.get_monitor(Performance.MEMORY_STATIC)/1048576.0),int(Performance.get_monitor(Performance.RENDER_TEXTURE_MEM_USED)/1048576.0)])
var last_traced_incident:=""
func trace_stage(stage:String)->void:
	if is_instance_valid(diagnostic_trace):
		diagnostic_trace.record(stage,int(game.state.day),str(game.state.phase))

func _sync_audio_suspend()->void:
	if is_instance_valid(sound_bank):
		sound_bank.suspend(not foreground or ads.busy() or (paused and game.active()))

func _exit_tree()->void:
	auto_ads.shutdown()
	ads.shutdown()
	if is_instance_valid(sound_bank):sound_bank.shutdown()

func commit_save() -> bool:
	preference_save_delay=-1.0
	if corrupt_save:return false
	if not store.save(campaign.state if is_instance_valid(campaign) else game.state):
		save_retry_pending=true
		save_retry_clock=2.0
		status = trn("Kayıt yapılamadı, tekrar denenecek.","Save failed; retrying.")
		if reward_save_pending:
			status=trn("Ödül bellekte; kaydedilene kadar yeni reklam kapalı.","Reward in memory; new ads paused until saved.")
		if is_instance_valid(message):
			message.text = status
		return false
	var recovered:=save_retry_pending
	save_retry_pending=false
	if reward_save_pending:
		reward_save_pending=false
		status=trn("Ödül kaydedildi","Reward saved")
		if is_instance_valid(message):message.text=status
	elif recovered:
		status=trn("Kayıt tamamlandı.","Save completed.")
		if is_instance_valid(message):message.text=status
	return true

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
	l.add_theme_font_size_override("font_size",maxi(font_size,30) if game != null and not game.active() else font_size)
	var light:=false
	var ancestor:=parent
	while ancestor!=null:
		if ancestor.has_meta("light_card"):light=true;break
		ancestor=ancestor.get_parent()
	l.add_theme_color_override("font_color",Color("502a18") if light else Color("fff5dc"))
	l.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	parent.add_child(l)
	return l

func button(parent: Node, title: String, call: Callable, enabled: bool = true, color: Color = Color("935334")) -> Button:
	var b := Button.new()
	b.text = title
	b.mouse_filter=Control.MOUSE_FILTER_PASS
	b.action_mode=BaseButton.ACTION_MODE_BUTTON_RELEASE
	b.custom_minimum_size = Vector2(0,84)
	b.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	b.add_theme_font_size_override("font_size",34)
	CafeTheme.apply_button(b,color)
	b.resized.connect(fit_button.bind(b))
	b.disabled = not enabled
	var generation:=ui_generation
	b.pressed.connect(func():
		if generation!=ui_generation or not is_instance_valid(b) or b.is_queued_for_deletion() or b.disabled:return
		call.call())
	parent.add_child(b)
	return b

## Long translations shrink to fit instead of ending in an ellipsis.
func fit_button(b:Button)->void:
	if not is_instance_valid(b) or b.text.is_empty():return
	var base:int=b.get_meta("base_font",b.get_theme_font_size("font_size"))
	b.set_meta("base_font",base)
	var room:=b.size.x-b.get_theme_stylebox("normal").get_minimum_size().x
	if b.icon!=null:room-=b.get_theme_constant("icon_max_width")+b.get_theme_constant("h_separation")
	var fs:=base
	while fs>18 and b.get_theme_font("font").get_string_size(b.text,HORIZONTAL_ALIGNMENT_LEFT,-1,fs).x>room:fs-=1
	if fs!=b.get_theme_font_size("font_size"):b.add_theme_font_size_override("font_size",fs)

func panel(parent: Node, color: Color = Color("71412c")) -> VBoxContainer:
	var p := PanelContainer.new()
	p.mouse_filter=Control.MOUSE_FILTER_PASS
	p.add_theme_stylebox_override("panel",CafeTheme.frame("panel"))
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
	game.state.language = L10N.LANGS[(L10N.LANGS.find(game.state.language)+1)%L10N.LANGS.size()]
	status = ""
	commit_save()
	build()

func toggle_pause() -> void:
	paused = not paused
	in_main_menu=paused
	sim_accumulator=0.0
	_sync_audio_suspend()
	commit_save()
	build()

# Retire obsolete screens without removing them in input/layout callbacks.
func request_build()->void:
	if deferred_build_pending or not is_inside_tree():return
	deferred_build_pending=true
	_flush_build.call_deferred()

func _flush_build()->void:
	if not deferred_build_pending:return
	deferred_build_pending=false
	if is_inside_tree() and not is_queued_for_deletion():build()

func build() -> void:
	if building_ui:
		request_build()
		return
	building_ui=true
	deferred_build_pending=false
	ui_generation+=1
	trace_stage("screen_begin:"+shop_tab+(":rewards" if summary_rewards else ""))
	if DisplayServer.get_name()!="headless":DisplayServer.window_set_title(Brand.title(str(game.state.language)))
	if is_instance_valid(sound_bank):
		sound_bank.stop_theme_preview()
		sound_bank.set_service_music(game.active() and not paused)
	if preference_save_delay>=0:commit_save()
	if is_instance_valid(playfield):
		playfield.input_enabled=false
		playfield.cancel_all()
	if is_instance_valid(root):
		root.hide()
		root.process_mode=Node.PROCESS_MODE_DISABLED
		root.queue_free()
	ad_button=null
	ad_kind="tokens"
	playfield=null
	hud=null;time_hud=null;gold_hud=null;token_hud=null;event_hud=null;message=null
	if not has_node("KitchenBackdrop"):
		var dark:=ColorRect.new()
		dark.name="KitchenBackdrop"
		dark.color=Color("763817")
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
	active_hud=game.active() and not paused and not corrupt_save
	var back_node:TextureRect=get_node("Background")
	back_node.visible=true
	back_node.texture=Premium.BACKDROP if active_hud else BackRoom.HOME if game.state.phase=="shop" and shop_tab=="home" and not corrupt_save else ART_BACKGROUND
	back_node.modulate=Color.WHITE if active_hud or (game.state.phase=="shop" and shop_tab=="home" and not corrupt_save) else Color(0.35,0.28,0.24)
	back_node.stretch_mode=TextureRect.STRETCH_SCALE if active_hud or (game.state.phase=="shop" and shop_tab=="home" and not corrupt_save) else TextureRect.STRETCH_KEEP_ASPECT_COVERED
	# No outer gameplay margin or empty HUD ribbon: backdrop runs under the
	# entire screen, including actual safe insets. Menus keep normal padding.
	root = VBoxContainer.new()
	root.add_theme_constant_override("separation",0 if active_hud else 12)
	add_child(root)
	root.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	# Keep the physical kitchen coordinates unchanged in RTL; menus use native direction.
	root.layout_direction=Control.LAYOUT_DIRECTION_RTL if L10N.rtl(game.state.language) and not active_hud and shop_tab!="home" else Control.LAYOUT_DIRECTION_LTR
	_apply_safe_area()
	if active_hud:
		build_classic_hud()
	elif game.state.phase=="shop" and shop_tab=="home" and not corrupt_save:
		hud=null
	else:
		var bar := row(root)
		hud = label(bar,"",30)
		hud.add_theme_color_override("font_shadow_color",Color("29120b"))
		hud.add_theme_constant_override("shadow_offset_x",2)
		hud.add_theme_constant_override("shadow_offset_y",3)
		hud.size_flags_horizontal = Control.SIZE_EXPAND_FILL
		if not game.active():
			var language_button:=button(bar,L10N.display_name(game.state.language),toggle_language)
			language_button.size_flags_horizontal=Control.SIZE_SHRINK_END
			language_button.custom_minimum_size.x=230
		if game.active():
			var menu_button:=button(bar,trn("Devam","Resume") if paused else trn("⌂ Ana Menü","⌂ Main Menu"),toggle_pause,not ads.busy(),Color("285a58"))
			menu_button.size_flags_horizontal=Control.SIZE_SHRINK_END
			menu_button.custom_minimum_size.x=260
		elif game.state.phase=="shop" and shop_tab!="home":
			var home_button:=button(bar,trn("⌂ Ana Menü","⌂ Main Menu"),func():shop_tab="home";build(),not ads.busy(),Color("9c3d34"))
			home_button.size_flags_horizontal=Control.SIZE_SHRINK_END
			home_button.custom_minimum_size.x=245
	update_hud()
	message = label(root,status if not game.active() else "",24)
	message.visible = not game.active() and (corrupt_save or (not status.is_empty() and status!=trn("Tamamlandı","Done") and shop_tab!="home"))
	if corrupt_save:
		button(root,trn("Yeni kayıt başlat (onayla)","Start new save (confirm)"),_confirm_reset)
		building_ui=false
		return
	if game.state.phase == "shop":
		build_shop()
	elif game.state.phase == "summary":
		build_summary()
	else:
		build_counter()
	last_shape = shape_key()
	building_ui=false
	trace_stage("screen_ready:"+shop_tab+(":rewards" if summary_rewards else ""))

func classic_hud_pill(parent:Node,value:String,width:float,color:Color)->Label:
	var panel_:=PanelContainer.new()
	panel_.custom_minimum_size=Vector2(width,68)
	var frame:=theme_style(color,Color("ffd58a")).duplicate() as StyleBoxFlat
	frame.set_corner_radius_all(24)
	frame.set_border_width_all(4)
	frame.shadow_color=Color("60271e")
	frame.shadow_size=6
	frame.shadow_offset=Vector2(0,4)
	panel_.add_theme_stylebox_override("panel",frame)
	parent.add_child(panel_)
	var l:=label(panel_,value,31)
	l.horizontal_alignment=HORIZONTAL_ALIGNMENT_CENTER
	l.vertical_alignment=VERTICAL_ALIGNMENT_CENTER
	l.autowrap_mode=TextServer.AUTOWRAP_OFF
	l.add_theme_color_override("font_outline_color",Color("562719"))
	l.add_theme_constant_override("outline_size",3)
	return l

func premium_frame(index:int,left:float=0.0)->StyleBoxTexture:
	var frame:=StyleBoxTexture.new()
	frame.texture=Premium.hud_texture(index)
	frame.content_margin_left=left;frame.content_margin_right=10
	frame.content_margin_top=25 if index==6 else 4;frame.content_margin_bottom=4
	return frame

func premium_hud_label(parent:Node,index:int,width:float,left:float=0.0,fs:int=34,dark:bool=false)->Label:
	var panel_:=PanelContainer.new()
	panel_.custom_minimum_size=Vector2(width,88)
	panel_.add_theme_stylebox_override("panel",premium_frame(index,left))
	parent.add_child(panel_)
	var value:=label(panel_,"",fs)
	value.horizontal_alignment=HORIZONTAL_ALIGNMENT_CENTER
	value.vertical_alignment=VERTICAL_ALIGNMENT_CENTER
	value.autowrap_mode=TextServer.AUTOWRAP_OFF
	value.add_theme_color_override("font_color",Color("42271c") if dark else Color.WHITE)
	if not dark:
		value.add_theme_color_override("font_outline_color",Color("211619"))
		value.add_theme_constant_override("outline_size",5)
	return value

func premium_currency(parent:Node,index:int,width:float)->Label:
	var panel_:=PanelContainer.new()
	panel_.custom_minimum_size=Vector2(width,72)
	var frame:=theme_style(Color("24212e"),Color("ffe2a5")).duplicate() as StyleBoxFlat
	frame.set_corner_radius_all(30);frame.set_border_width_all(4)
	frame.shadow_color=Color("50231c");frame.shadow_size=6
	panel_.add_theme_stylebox_override("panel",frame);parent.add_child(panel_)
	var inner:=HBoxContainer.new();inner.add_theme_constant_override("separation",8);panel_.add_child(inner)
	var icon:=TextureRect.new();icon.texture=Premium.hud_texture(index);icon.expand_mode=TextureRect.EXPAND_IGNORE_SIZE
	icon.stretch_mode=TextureRect.STRETCH_KEEP_ASPECT_CENTERED;icon.custom_minimum_size=Vector2(94,80)
	inner.add_child(icon)
	var l:=label(inner,"",37);l.size_flags_horizontal=Control.SIZE_EXPAND_FILL;l.vertical_alignment=VERTICAL_ALIGNMENT_CENTER
	l.horizontal_alignment=HORIZONTAL_ALIGNMENT_CENTER;l.autowrap_mode=TextServer.AUTOWRAP_OFF
	l.add_theme_color_override("font_outline_color",Color("20121b"));l.add_theme_constant_override("outline_size",5)
	return l

func build_classic_hud()->void:
	var inset:=MarginContainer.new()
	for side in ["left","right"]:inset.add_theme_constant_override("margin_"+side,12)
	inset.add_theme_constant_override("margin_top",2)
	inset.add_theme_constant_override("margin_bottom",0)
	# The playfield paints its scenery across the whole screen; keep the HUD above it.
	inset.z_index=1
	root.add_child(inset)
	var bar:=row(inset)
	bar.add_theme_constant_override("separation",16)
	hud=premium_hud_label(bar,6,124,4,25,true)
	time_hud=premium_hud_label(bar,7,252,78,39)
	event_hud=Label.new()
	event_hud.horizontal_alignment=HORIZONTAL_ALIGNMENT_CENTER
	event_hud.vertical_alignment=VERTICAL_ALIGNMENT_CENTER
	event_hud.clip_text=true
	event_hud.size_flags_horizontal=Control.SIZE_EXPAND_FILL
	event_hud.add_theme_font_size_override("font_size",24)
	event_hud.add_theme_color_override("font_color",Color("fff2cf"))
	event_hud.add_theme_color_override("font_outline_color",Color("663121"))
	event_hud.add_theme_constant_override("outline_size",6)
	bar.add_child(event_hud)
	gold_hud=premium_currency(bar,1,238)
	token_hud=premium_currency(bar,2,165)
	var menu:=button(bar,trn("Ana Menü","Main Menu"),toggle_pause,not ads.busy(),Color("b42d26"))
	menu.custom_minimum_size=Vector2(278,82)
	menu.tooltip_text=trn("Duraklat","Pause")
	menu.size_flags_horizontal=Control.SIZE_SHRINK_END
	menu.add_theme_font_size_override("font_size",29)
	menu.add_theme_color_override("font_outline_color",Color("4a151b"))
	menu.add_theme_constant_override("outline_size",5)
	for state in ["normal","hover","pressed","disabled"]:
		menu.add_theme_stylebox_override(state,premium_frame(5,116))

# Screen-safe insets are converted from real window pixels into the actual
# canvas dimensions. Multi-window/split-screen intersects its own rectangle,
# never treats other applications' portions of the display as cutouts.
static func device_insets(view_size:Vector2,window_rect:Rect2,safe:Rect2)->Vector4:
	if window_rect.size.x<=0 or window_rect.size.y<=0 or safe.size.x<=0 or safe.size.y<=0:return Vector4.ZERO
	var usable:=window_rect.intersection(safe)
	if not usable.has_area():return Vector4.ZERO
	var scale_:Vector2=view_size/window_rect.size
	return Vector4(maxf(0.0,usable.position.x-window_rect.position.x)*scale_.x,maxf(0.0,usable.position.y-window_rect.position.y)*scale_.y,
		maxf(0.0,window_rect.end.x-usable.end.x)*scale_.x,maxf(0.0,window_rect.end.y-usable.end.y)*scale_.y)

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
	if not is_instance_valid(root):return
	var margin:=Vector4.ZERO if active_hud else Vector4(36.0,24.0,36.0,24.0)
	if OS.has_feature("mobile"):
		var rect:=Rect2(Vector2(DisplayServer.window_get_position()),Vector2(DisplayServer.window_get_size()))
		if rect.size.x<=0 or rect.size.y<=0:rect=Rect2(Vector2.ZERO,Vector2(DisplayServer.screen_get_size()))
		margin+=device_insets(size,rect,Rect2(DisplayServer.get_display_safe_area()))
	if not is_equal_approx(root.offset_left,margin.x):root.offset_left=margin.x
	if not is_equal_approx(root.offset_top,margin.y):root.offset_top=margin.y
	if not is_equal_approx(root.offset_right,-margin.z):root.offset_right=-margin.z
	if not is_equal_approx(root.offset_bottom,-margin.w):root.offset_bottom=-margin.w

## Basic report goes to the clipboard first; Android's own exit record is then
## appended (if the guarded JNI probe fails, the basic report is already copied).
func copy_diagnostics()->void:
	var report:String=diagnostic_trace.report()+"\nSETTINGS sound=%s music=%s quality=%s" % [str(game.state.engagement.get("sound","")),str(game.state.engagement.get("music","")),str(game.state.engagement.get("quality",""))]
	DisplayServer.clipboard_set(report)
	trace_stage("exit_probe")
	DisplayServer.clipboard_set(report+"\nANDROID EXIT REASONS\n"+ExitInfo.collect(store.path))
## Shown once after a session that ended unexpectedly (crash, freeze or system kill).
func show_crash_report()->void:
	var d:=AcceptDialog.new()
	d.name="CrashReport"
	d.title=trn("Oyun beklenmedik şekilde kapandı","The game closed unexpectedly")
	d.dialog_text=trn("Son oturum beklenmedik şekilde kapandı. İlerlemen kaydedildi.\nRaporu kopyalayıp geliştiriciye gönderirsen nedeni bulunabilir.","The last session closed unexpectedly. Your progress is saved.\nCopy the report and send it to the developer to find the cause.")
	d.ok_button_text=trn("Kapat","Close")
	d.add_button(trn("Raporu kopyala","Copy report"),true,"copy")
	d.custom_action.connect(func(action):
		if action=="copy":
			copy_diagnostics()
			d.dialog_text=trn("Rapor kopyalandı. E-postaya yapıştırıp gönderebilirsin.","Report copied. You can paste it into an e-mail."))
	d.confirmed.connect(d.queue_free);d.canceled.connect(d.queue_free)
	add_child(d)
	d.popup_centered(Vector2i(760,260))
## Android back: close a dialog, pause and save an active day, step back a
## menu level, and only then ask before quitting. Never a silent exit.
func handle_back()->void:
	trace_stage("back")
	for child in get_children():
		if child is AcceptDialog and child.visible:
			child.hide()
			child.queue_free()
			return
	if ads.busy():return
	if game.active() and not paused:
		toggle_pause()
		return
	if game.state.phase=="summary" and summary_rewards:
		summary_rewards=false
		build()
		return
	if game.state.phase=="shop" and shop_tab!="home" and not is_instance_valid(campaign):
		shop_tab="home"
		build()
		return
	_confirm_quit()

func _confirm_quit()->void:
	commit_save()
	var confirm:=ConfirmationDialog.new()
	confirm.name="QuitConfirm"
	confirm.dialog_text=trn("Oyundan çıkılsın mı? İlerlemen kaydedildi.","Quit the game? Your progress is saved.")
	confirm.ok_button_text=trn("Çık","Quit")
	confirm.cancel_button_text=trn("Oyuna dön","Keep playing")
	add_child(confirm)
	confirm.confirmed.connect(func():
		commit_save()
		trace_stage("quit")
		if is_instance_valid(sound_bank):sound_bank.shutdown()
		get_tree().quit())
	confirm.canceled.connect(confirm.queue_free)
	confirm.popup_centered()

func _confirm_reset() -> void:
	var confirm := ConfirmationDialog.new()
	confirm.dialog_text = trn("Bozuk kayıt yerine yeni ilerleme oluşturulsun mu?","Replace unreadable save with new progress?")
	add_child(confirm)
	confirm.confirmed.connect(func():
		corrupt_save = false
		tx(true))
	confirm.popup_centered()

func format_gold(value:int)->String:
	var digits:=str(absi(value))
	var suffix:="" 
	var separator:="." if game.state.language=="tr" else ","
	while digits.length()>3:
		suffix=separator+digits.right(3)+suffix
		digits=digits.left(digits.length()-3)
	return ("-" if value<0 else "")+digits+suffix

func update_hud() -> void:
	if not is_instance_valid(hud):return
	var clock := int(ceil(game.state.closing if game.state.phase == "closing" else game.state.time))
	if active_hud:
		hud.text="%s\n%d" % [trn("Gün","Day"),game.state.day]
		time_hud.text="∞" if mode_id=="relax" else "%02d:%02d" % [clock/60,clock%60]
		time_hud.modulate=Color("ffad77") if clock<=10 or game.rush_active() else Color.WHITE
		gold_hud.text=format_gold(int(game.state.gold))
		if is_instance_valid(token_hud):token_hud.text=str(game.state.tokens)
		if is_instance_valid(event_hud):event_hud.text=""
		return
	if game.active():
		hud.text="%s %d  •  %02d:%02d  •  %d G  •  %d Token" % [trn("Gün","Day"),game.state.day,clock/60,clock%60,game.state.gold,game.state.tokens]
		return
	if game.state.phase=="shop":
		hud.text="%s %d  •  %s %d  •  Token %d" % [trn("Gün","Day"),game.state.day,trn("Altın","Gold"),game.state.gold,game.state.tokens]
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
	suggest_buttons.clear()
	if shop_tab=="home":
		var room:=BackRoom.new()
		root.add_child(room)
		room.configure(game,false,ads.offered)
		var generation:=ui_generation
		room.opened.connect(func(dest:String):
			if generation!=ui_generation or ads.busy() or not is_instance_valid(room) or room.is_queued_for_deletion():return
			if dest=="start":start_from_room()
			elif dest=="ad":_request_ad()
			else:shop_tab=dest;build())
		ad_button=room.reward_button
		_update_ad_offer()
		return
	var navigation:=row(root)
	for entry in [["menu",trn("Tezgâh","Counter")],["upgrades",trn("Geliştirmeler","Upgrades")],["rewards",trn("Ödüller","Rewards")],["decor",trn("Dekorasyon","Decor")],["settings",trn("Ayarlar","Settings")],["studio",trn("Atölye","Studio")]]:
		var nav:=button(navigation,entry[1],func():shop_tab=entry[0];build(),not ads.busy(),Color("41754b") if shop_tab==entry[0] else Color("75432e"))
		nav.add_theme_font_size_override("font_size",28)
		CafeTheme.decorate(nav,{"menu":2,"upgrades":1,"rewards":3,"decor":4,"settings":6,"studio":5}[entry[0]],36)
	if shop_tab=="studio":
		build_studio(root)
		return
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
	if not install_notice.is_empty():
		var notice:=label(root,trn("✓ Kuruldu: ","✓ Installed: ")+install_notice,28)
		notice.modulate.a=0.05
		var tween:=notice.create_tween()
		tween.tween_property(notice,"modulate:a",1.0,0.3)
		tween.tween_interval(1.4)
		tween.tween_property(notice,"modulate:a",0.0,0.35)
		install_notice=""
	var filters:=row(root)
	for entry in [["available",trn("Hazır","Ready")],["machines",trn("Makineler","Machines")],["materials",trn("Malzemeler","Materials")],["all",trn("Tümü","All")]]:
		button(filters,entry[1],func():shop_filter=entry[0];build(),true,Color("41754b") if shop_filter==entry[0] else Color("75432e"))
	var scroll := touch_scroll(root)
	var grid := GridContainer.new()
	grid.columns = 2
	grid.add_theme_constant_override("h_separation",18)
	grid.add_theme_constant_override("v_separation",18)
	grid.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	scroll.add_child(grid)
	var upgrades: Array=game.catalog.upgrades.duplicate()
	upgrades.sort_custom(func(a,b):return int(a.day)<int(b.day))
	for item in upgrades:
		if shop_filter=="available" and (game.owned(item.id) or game.upgrade_day_locked(item) or not game.missing_upgrade_requirements(item).is_empty()):
			continue
		if shop_filter=="machines" and item.get("station","")=="material":
			continue
		if shop_filter=="materials" and item.get("station","")!="material":
			continue
		var card := panel(grid,Color("6a3a29"))
		card.get_parent().add_theme_stylebox_override("panel",CafeTheme.frame("cream"))
		card.set_meta("light_card",true)
		var heading:=row(card)
		var art:=TextureRect.new()
		art.custom_minimum_size=Vector2(155,203)
		art.expand_mode=TextureRect.EXPAND_IGNORE_SIZE
		art.stretch_mode=TextureRect.STRETCH_KEEP_ASPECT_CENTERED
		art.texture=upgrade_icon(item)
		heading.add_child(art)
		var details:=VBoxContainer.new()
		details.size_flags_horizontal=Control.SIZE_EXPAND_FILL
		details.add_theme_constant_override("separation",6)
		heading.add_child(details)
		var name_label:=label(details,trn(item.name,item.en),35)
		name_label.size_flags_horizontal=Control.SIZE_EXPAND_FILL
		label(details,localized_upgrade_effect(item),30)
		
		if item.get("station","")!="material":
			var station:String=item.get("station","")
			var tier:int=game.equipment_tier(station)
			if game.owned(item.id):
				label(details,trn("Takılı • seviye ","Installed • tier ")+str(tier),20)
			else:
				pass
		var prerequisites: Array = []
		for req in game.missing_upgrade_requirements(item):
			var r := game.upgrade(req)
			prerequisites.append(trn(r.name,r.en))
		if game.owned(item.id):
			label(details,trn("Makineyle birlikte açık","Included with machine") if item.id in ["mat_vanilla_ice","mat_vanilla_shake"] else trn("Açıldı","Unlocked"),24)
		else:
			if game.upgrade_day_locked(item):
				label(details,trn("Gün ","Day ")+str(int(item.day)),23)
			if not prerequisites.is_empty():
				var requirement:=label(details,trn("Önce satın al: ","Buy first: ")+", ".join(prerequisites),23)
				requirement.autowrap_mode=TextServer.AUTOWRAP_WORD_SMART
			elif not game.upgrade_day_locked(item):
				var affordable:bool=["gold","tokens","mixed"].any(func(c):return game.can_buy(item.id,c))
				label(details,trn("Satın alınabilir","Available to buy") if affordable else trn("Altın / token yetersiz","Not enough gold / tokens"),23)
				if not affordable and ads.offered:
					suggest_buttons.append(button(details,trn("Yetmiyor mu? Reklam izle • ","Not enough? Watch ad • ")+trn("+3 token","+3 tokens"),_request_ad,false,Color("62538c")))
			var buttons := row(details)
			var gold_button:=button(buttons,"%s %s" % [int(item.gold),trn("altın","gold")],func(): buy_upgrade(item,"gold"),game.can_buy(item.id,"gold"),Color("d39732"))
			var token_button:=button(buttons,"%s token" % int(item.tokens),func(): buy_upgrade(item,"tokens"),game.can_buy(item.id,"tokens"),Color("d39732"))
			gold_button.add_theme_font_size_override("font_size",28)
			token_button.add_theme_font_size_override("font_size",28)
			var mix:Dictionary=game.mixed_cost(item.id)
			if int(mix.tokens)>0:
				button(details,"%s G + %s token"%[mix.gold,mix.tokens],func():buy_upgrade(item,"mixed"),game.can_buy(item.id,"mixed"),Color("47774f"))
	_build_shop_bottom()

func menu_category(item:Dictionary)->String:
	var group:String=item.group
	if group in ["spread","sauce"]:return "sauce"
	if group in ["drink","ice"]:return "side"
	return group

func ingredient_icon(item:Dictionary)->AtlasTexture:
	if ingredient_icon_cache.has(item.id):return ingredient_icon_cache[item.id]
	var source:Texture2D=Playfield.SPRITES
	var columns:=4
	if item.atlas=="a":source=Playfield.TOPPINGS_A;columns=5
	elif item.atlas=="b":source=Playfield.TOPPINGS_B;columns=5
	var cell:=source.get_size()/float(columns)
	var index:=int(item.cell)
	var icon:=AtlasTexture.new()
	icon.atlas=source
	icon.region=Rect2(Vector2(index%columns,floori(float(index)/columns))*cell,cell).grow(-1.5)
	ingredient_icon_cache[item.id]=icon
	return icon

func choose_counter_item(id:String)->void:
	var current:Array=game.active_menu()
	if id in current:
		menu_replace_id="" if menu_replace_id==id else id
		build()
		return
	if not menu_replace_id.is_empty():
		var ok:bool=game.replace_counter_ingredient(menu_replace_id,id)
		if ok:menu_replace_id=""
		tx(ok,trn("Değişimden sonra en az bir waffle tarifi kalmalı.","Keep at least one waffle recipe after swapping."))
		return
	current.append(id)
	tx(game.set_counter_menu(current),trn("En çok 8 malzeme ve geçerli waffle tarifi gerekli.","Maximum 8 ingredients and a valid waffle recipe."))

func remove_counter_item()->void:
	var current:Array=game.active_menu()
	if menu_replace_id.is_empty():return
	current.erase(menu_replace_id)
	var ok:bool=not current.is_empty() and game.set_counter_menu(current)
	if ok:menu_replace_id=""
	tx(ok,trn("En az bir waffle tarifi gerekli.","At least one waffle recipe is required."))

func build_counter_menu(parent:Node) -> void:
	var chosen:Array=game.active_menu()
	if not menu_replace_id in chosen:menu_replace_id=""
	var recipes:Array=game.menu_recipes(chosen)
	var waffles:=recipes.filter(func(r):return r.get("kind","waffle")=="waffle").size()
	var side_count:=recipes.size()-waffles
	var heading:=row(parent)
	var headline:=label(heading,trn("Tezgâh","Counter")+"  "+str(chosen.size())+"/8  •  "+str(waffles)+trn(" waffle"," waffles")+"  /  "+str(side_count)+trn(" yan ürün"," sides"),32)
	headline.size_flags_horizontal=Control.SIZE_EXPAND_FILL
	button(heading,trn("Önerilen","Recommended"),func():menu_replace_id="";tx(game.set_counter_menu([])),not ads.busy(),Color("41754b"))
	var chosen_grid:=GridContainer.new()
	chosen_grid.columns=4
	chosen_grid.size_flags_horizontal=Control.SIZE_EXPAND_FILL
	chosen_grid.add_theme_constant_override("h_separation",6)
	chosen_grid.add_theme_constant_override("v_separation",5)
	parent.add_child(chosen_grid)
	for id in chosen:
		var item:Dictionary=game.ingredient(id)
		var selected:bool=id==menu_replace_id
		var b:=button(chosen_grid,trn(item.name,item.en),func():choose_counter_item(id),not ads.busy(),Color("a96d32") if selected else Color("41754b"))
		b.icon=ingredient_icon(item);b.expand_icon=true;b.add_theme_constant_override("icon_max_width",48);b.add_theme_font_size_override("font_size",25)
		b.custom_minimum_size.y=76
	for i in range(chosen.size(),Model.MENU_LIMIT):
		var empty:=label(chosen_grid,"—",22)
		empty.horizontal_alignment=HORIZONTAL_ALIGNMENT_CENTER
		empty.custom_minimum_size.y=76
	var edit:=row(parent)
	var hint:=label(edit,trn("Seçili malzemeye dokun, sonra yenisiyle değiştir.","Tap a selected ingredient, then swap it.") if menu_replace_id.is_empty() else trn("Değiştirilecek: ","Swap: ")+trn(game.ingredient(menu_replace_id).name,game.ingredient(menu_replace_id).en),22)
	hint.size_flags_horizontal=Control.SIZE_EXPAND_FILL
	button(edit,trn("Çıkar","Remove"),remove_counter_item,not menu_replace_id.is_empty() and not ads.busy(),Color("8b4435")).custom_minimum_size.x=150
	var filters:=row(parent)
	for entry in [["unlocked",trn("Açık","Unlocked")],["fruit",trn("Meyve","Fruit")],["sauce",trn("Sos","Sauces")],["extra",trn("Ekstra","Extras")],["side",trn("Yan ürün","Sides")],["all",trn("Tümü","All")]]:
		var b:=button(filters,entry[1],func():menu_filter=entry[0];build(),true,Color("41754b") if menu_filter==entry[0] else Color("75432e"))
		b.add_theme_font_size_override("font_size",23)
	var body:=scroll_body(parent)
	var grid:=GridContainer.new()
	grid.columns=2
	grid.size_flags_horizontal=Control.SIZE_EXPAND_FILL
	grid.add_theme_constant_override("h_separation",8)
	grid.add_theme_constant_override("v_separation",8)
	body.add_child(grid)
	var count:=0
	for item in game.catalog.ingredients:
		var id:String=item.id
		var unlocked:bool=game.unlocked(item)
		if menu_filter=="unlocked" and not unlocked:continue
		if not menu_filter in ["unlocked","all"] and menu_category(item)!=menu_filter:continue
		count+=1
		var marked:bool=id in chosen
		var card:=panel(grid,Color("64422f") if unlocked else Color("4d3931"))
		var title:=row(card)
		var art:=TextureRect.new()
		art.texture=ingredient_icon(item);art.custom_minimum_size=Vector2(150,104);art.expand_mode=TextureRect.EXPAND_IGNORE_SIZE;art.stretch_mode=TextureRect.STRETCH_KEEP_ASPECT_CENTERED
		title.add_child(art)
		var name_label:=label(title,trn(item.name,item.en),36)
		name_label.size_flags_horizontal=Control.SIZE_EXPAND_FILL
		if unlocked:
			var action:=trn("Seçili • değiştir","Selected • swap") if marked else trn("Değiştir","Swap") if not menu_replace_id.is_empty() else trn("Ekle","Add")
			button(card,action,func():choose_counter_item(id),not ads.busy() and (marked or not menu_replace_id.is_empty() or chosen.size()<Model.MENU_LIMIT),Color("41754b") if marked else Color("8b5b3e"))
		else:
			var unlock:Dictionary=game.upgrade(item.unlock)
			label(card,trn("Gün ","Day ")+str(unlock.day)+" • "+str(unlock.gold)+" G / "+str(unlock.tokens)+trn(" token"," tokens"),20)
			button(card,trn("Geliştirmelerde aç","Unlock in upgrades"),func():shop_filter="materials";shop_tab="upgrades";build(),not ads.busy(),Color("75432e"))
	if count==0:label(body,trn("Bu kategoride açık malzeme yok.","No unlocked ingredients in this category."),24)

func start_from_room()->void:
	if ads.busy():return
	paused=false
	if is_instance_valid(sound_bank):sound_bank.suspend(false)
	selected_order=-1;selected_plate=0;menu_replace_id="";iron_phases=[]
	tx(game.start_day())

func _build_shop_bottom() -> void:
	var bottom := row(root)
	_build_ad_offer(bottom,"login" if shop_tab=="rewards" and game.ad_gold_reward("login",Time.get_date_string_from_system())>0 else "tokens")
	button(bottom,trn("Günü başlat","Start day"),func():
		if ads.busy(): return
		paused = false
		if is_instance_valid(sound_bank):sound_bank.suspend(false)
		selected_order = -1
		menu_replace_id=""
		selected_plate = 0
		iron_phases=[]
		tx(game.start_day()),not ads.busy(),Color("487441"))

func touch_scroll(parent:Node)->ScrollContainer:
	var line:=row(parent)
	line.size_flags_vertical=Control.SIZE_EXPAND_FILL
	var scroll:ScrollContainer=TouchScroll.new() if shop_tab in ["upgrades","menu"] and not paused else ScrollContainer.new()
	scroll.size_flags_vertical=Control.SIZE_EXPAND_FILL
	scroll.size_flags_horizontal=Control.SIZE_EXPAND_FILL
	scroll.horizontal_scroll_mode=ScrollContainer.SCROLL_MODE_DISABLED
	scroll.scroll_deadzone=8
	line.add_child(scroll)
	var bar:=scroll.get_v_scroll_bar()
	bar.custom_minimum_size.x=38
	bar.add_theme_stylebox_override("scroll",theme_style(Color("3d241b"),Color("b78b53")))
	bar.add_theme_stylebox_override("grabber",theme_style(Color("eeb65d"),Color("ffd990")))
	bar.add_theme_stylebox_override("grabber_highlight",theme_style(Color("ffd078")))
	var pager:=VBoxContainer.new()
	pager.custom_minimum_size.x=110
	line.add_child(pager)
	button(pager,"▲",func():scroll.scroll_vertical-=roundi(scroll.size.y*0.78)).custom_minimum_size.y=115
	var spacer:=Control.new()
	spacer.size_flags_vertical=Control.SIZE_EXPAND_FILL
	pager.add_child(spacer)
	button(pager,"▼",func():scroll.scroll_vertical+=roundi(scroll.size.y*0.78)).custom_minimum_size.y=115
	return scroll

func scroll_body(parent: Node) -> VBoxContainer:
	var scroll:=touch_scroll(parent)
	var body:=VBoxContainer.new()
	body.size_flags_horizontal=Control.SIZE_EXPAND_FILL
	body.add_theme_constant_override("separation",16)
	scroll.add_child(body)
	return body

func build_rewards(parent: Node) -> void:
	var e:Dictionary=game.state.engagement
	var date:=Time.get_date_string_from_system()
	var body:=scroll_body(parent)
	label(body,trn("Günlük giriş","Daily login"),34)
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

## Large-button pause menu styled as a waffle-shop menu board.
const MENU_INK:=Color("3b2114")
func waffle_style(fill:Color,radius:int=24,edge:Color=Color("4a2a18"))->StyleBoxFlat:
	var st:=StyleBoxFlat.new()
	st.bg_color=fill
	st.set_corner_radius_all(radius)
	st.border_color=edge
	st.set_border_width_all(4)
	st.border_width_bottom=10
	st.shadow_color=Color(0,0,0,0.28);st.shadow_size=6;st.shadow_offset=Vector2(0,5)
	st.content_margin_left=18;st.content_margin_right=18;st.content_margin_top=8;st.content_margin_bottom=12
	return st

func big_button(parent:Node,title:String,call:Callable,color:Color=Color("935334"),enabled:bool=true,icon:int=-1)->Button:
	var b:=button(parent,title,call,enabled,color)
	b.custom_minimum_size=Vector2(0,124)
	b.size_flags_vertical=Control.SIZE_EXPAND_FILL
	b.add_theme_font_size_override("font_size",40)
	if icon>=0:CafeTheme.pause_icon(b,icon)
	return b

func waffle_grabber()->ImageTexture:
	var img:=Image.create(56,56,false,Image.FORMAT_RGBA8)
	for y in 56:
		for x in 56:
			var d:=Vector2(x-27.5,y-27.5).length()
			if d<=26.0:img.set_pixel(x,y,MENU_INK if d>21.0 else Color("f0b54d"))
	return ImageTexture.create_from_image(img)

func style_slider(slider:HSlider)->void:
	slider.custom_minimum_size.y=64
	var track:=StyleBoxFlat.new();track.bg_color=Color("2e190f");track.set_corner_radius_all(10);track.content_margin_top=7;track.content_margin_bottom=7
	var fill:=StyleBoxFlat.new();fill.bg_color=Color("f0b54d");fill.set_corner_radius_all(10);fill.content_margin_top=7;fill.content_margin_bottom=7
	slider.add_theme_stylebox_override("slider",track)
	slider.add_theme_stylebox_override("grabber_area",fill)
	slider.add_theme_stylebox_override("grabber_area_highlight",fill)
	var grabber:=waffle_grabber()
	for icon in ["grabber","grabber_highlight"]:slider.add_theme_icon_override(icon,grabber)

func open_main_menu_from_pause()->void:
	if not is_instance_valid(root):return
	for child in root.get_children():
		if child is CanvasItem:child.hide()
		child.process_mode=Node.PROCESS_MODE_DISABLED
		child.queue_free()
	var room:=BackRoom.new();root.add_child(room);room.configure(game,true)
	var generation:=ui_generation
	room.opened.connect(func(dest:String):
		if generation!=ui_generation or not is_instance_valid(room) or room.is_queued_for_deletion():return
		if dest=="start":toggle_pause()
		else:build())

func build_pause_menu(parent:Node)->void:
	var board:=PanelContainer.new()
	board.size_flags_horizontal=Control.SIZE_EXPAND_FILL
	board.size_flags_vertical=Control.SIZE_EXPAND_FILL
	board.add_theme_stylebox_override("panel",CafeTheme.frame("panel"))
	parent.add_child(board)
	var body:=VBoxContainer.new()
	body.add_theme_constant_override("separation",18)
	board.add_child(body)
	var ribbon:=PanelContainer.new()
	ribbon.size_flags_horizontal=Control.SIZE_SHRINK_CENTER
	ribbon.add_theme_stylebox_override("panel",CafeTheme.frame("cream", "normal", true))
	body.add_child(ribbon)
	var title:=label(ribbon,"❚❚  "+trn("Duraklatıldı","Paused")+"  •  "+trn("Oyun kaydedildi","Game saved"),40)
	title.horizontal_alignment=HORIZONTAL_ALIGNMENT_CENTER
	title.add_theme_color_override("font_color",MENU_INK)
	title.autowrap_mode=TextServer.AUTOWRAP_OFF
	title.add_theme_constant_override("outline_size",0)
	var grid:=GridContainer.new()
	grid.columns=2
	grid.size_flags_horizontal=Control.SIZE_EXPAND_FILL
	grid.size_flags_vertical=Control.SIZE_EXPAND_FILL
	grid.add_theme_constant_override("h_separation",24)
	grid.add_theme_constant_override("v_separation",20)
	body.add_child(grid)
	big_button(grid,trn("Mutfağa dön","Back to kitchen"),toggle_pause,Color("41754b"),not ads.busy(),0)
	big_button(grid,trn("Ana Menü","Main Menu"),open_main_menu_from_pause,Color("c2463f"),not ads.busy(),1)
	for entry in [["sound",trn("Ses efektleri","Sound effects")],["music",trn("Müzik","Music")]]:
		var key:String=entry[0]
		var on:bool=game.state.engagement[key]
		big_button(grid,entry[1]+": "+(trn("Açık","On") if on else trn("Kapalı","Off")),func():
			game.state.engagement[key]=not game.state.engagement[key]
			sound_bank.apply_preferences(game.state.engagement)
			tx(true),Color("41754b") if on else Color("895637"),not ads.busy(),3 if key=="music" else 2)
	var lang_index:=maxi(0,L10N.LANGS.find(game.state.language))
	big_button(grid,trn("Dil","Language")+": "+L10N.NAMES[lang_index],func():
		game.state.language=L10N.LANGS[(lang_index+1)%L10N.LANGS.size()];commit_save();build(),Color("935334"),not ads.busy(),4)
	big_button(grid,trn("Tanılama kaydını kopyala","Copy diagnostic log"),func():
		if is_instance_valid(diagnostic_trace):
			copy_diagnostics()
			status=trn("Tanılama kaydı kopyalandı.","Diagnostic log copied.")
			if is_instance_valid(message):message.text=status;message.show(),Color("935334"),true,5)
	var volumes:=row(body)
	volumes.add_theme_constant_override("separation",40)
	for entry in [["sfx_volume",trn("Efekt sesi","Effect volume")],["music_volume",trn("Müzik sesi","Music volume")]]:
		var key:String=entry[0]
		var box:=HBoxContainer.new();box.size_flags_horizontal=Control.SIZE_EXPAND_FILL
		box.add_theme_constant_override("separation",18)
		volumes.add_child(box)
		var name_label:=label(box,entry[1],30)
		name_label.add_theme_color_override("font_color",Color("f6e2b8"))
		name_label.autowrap_mode=TextServer.AUTOWRAP_OFF
		name_label.size_flags_horizontal=Control.SIZE_SHRINK_BEGIN
		var slider:=HSlider.new()
		slider.min_value=0;slider.max_value=100;slider.step=5;slider.value=game.state.engagement[key]
		style_slider(slider)
		slider.size_flags_horizontal=Control.SIZE_EXPAND_FILL
		slider.size_flags_vertical=Control.SIZE_SHRINK_CENTER
		box.add_child(slider)
		slider.value_changed.connect(func(value:float):
			game.state.engagement[key]=int(value)
			sound_bank.apply_preferences(game.state.engagement)
			preference_save_delay=0.4)

func build_settings(parent: Node) -> void:
	var body:=scroll_body(parent)
	if game.qa_available():
		var qa:=panel(body,Color("285a58"))
		label(qa,trn("TEST SÜRÜMÜ • ayrı kayıt","TEST BUILD • separate save"),30)
		button(qa,trn("WAFFLE-TEST-122 • +20.000 token","WAFFLE-TEST-122 • +20,000 tokens") if not game.state.qa_coupon_used else trn("Test kuponu kullanıldı","Test coupon redeemed"),func():tx(game.claim_test_coupon()),not game.state.qa_coupon_used and not ads.busy(),Color("47774f"))
		button(qa,trn("100. gün test senaryosu","Day 100 test scenario"),func():tx(game.qa_day_100()),int(game.state.day)<100 and not ads.busy(),Color("8d642a"))
	label(body,trn("Dil","Language"),26)
	var selector:=OptionButton.new();selector.custom_minimum_size.y=84
	CafeTheme.apply_button(selector,Color("75432e"))
	selector.add_theme_font_size_override("font_size",34)
	# Right-to-left languages read OptionButton's separate mirrored styles.
	for style_name in ["normal","hover","pressed","disabled"]:
		selector.add_theme_stylebox_override(style_name+"_mirrored",selector.get_theme_stylebox(style_name))
	selector.get_popup().add_theme_font_size_override("font_size",36)
	selector.get_popup().add_theme_constant_override("v_separation",22)
	for i in range(L10N.LANGS.size()):selector.add_item(L10N.NAMES[i],i)
	selector.select(maxi(0,L10N.LANGS.find(game.state.language)))
	body.add_child(selector)
	selector.item_selected.connect(func(index:int):
		game.state.language=L10N.LANGS[index];commit_save();build())
	label(body,trn("Ses ve müzik","Sound and music"),38)
	for entry in [["sound",trn("Ses efektleri","Sound effects")],["music",trn("Arka plan müziği","Background music")]]:
		var key:String=entry[0]
		button(body,entry[1]+" • "+(trn("Açık","On") if game.state.engagement[key] else trn("Kapalı","Off")),func():
			game.state.engagement[key]=not game.state.engagement[key]
			sound_bank.apply_preferences(game.state.engagement)
			tx(true),not ads.busy())
	for entry in [["sfx_volume",trn("Efekt seviyesi","Effect volume")],["music_volume",trn("Müzik seviyesi","Music volume")]]:
		var key:String=entry[0]
		label(body,entry[1],24)
		var slider:=HSlider.new()
		slider.min_value=0;slider.max_value=100;slider.step=5;slider.value=game.state.engagement[key]
		style_slider(slider)
		body.add_child(slider)
		slider.value_changed.connect(func(value:float):
			game.state.engagement[key]=int(value)
			sound_bank.apply_preferences(game.state.engagement)
			preference_save_delay=0.4)
	var preview:=button(body,trn("Tema şarkısı • Başlat / Durdur","Theme song • Play / Stop"),func():
		if sound_bank.preview_player.playing:sound_bank.stop_theme_preview()
		else:sound_bank.start_theme_preview(game.state.language),not paused and not ads.busy() and game.state.engagement.music and game.state.engagement.music_volume>0)
	preview.tooltip_text=trn("Başlat / durdur","Play / stop")
	button(body,trn("Tanılama kaydını kopyala","Copy diagnostic log"),func():
		if is_instance_valid(diagnostic_trace):
			copy_diagnostics()
			status=trn("Tanılama kaydı kopyalandı.","Diagnostic log copied.")
			if is_instance_valid(message):message.text=status;message.show())
	if ads.privacy_available():
		button(body,trn("Reklam gizliliği","Ad privacy"),ads.open_privacy,not ads.busy())
	button(body,trn("Gizlilik politikası","Privacy policy"),func():
		skip_return_ad=true
		OS.shell_open(Brand.privacy_url(str(game.state.language))))
	if can_rate():button(body,trn("★ Bizi değerlendir","★ Rate us"),open_rating,not ads.busy(),Color("a8701f"))
	label(body,trn("Ödüllü videolar isteğe bağlıdır; oyunda gerçek parayla satış yoktur.","Rewarded videos are optional; nothing in the game is sold for real money.") if ads.offered else trn("Oyunda reklam ve gerçek parayla satış yoktur.","The game has no ads and nothing is sold for real money."),24)
	label(body,"Waffle Ustası "+str(ProjectSettings.get_setting("application/config/version","")),20)

func upgrade_icon(item: Dictionary) -> AtlasTexture:
	if upgrade_icon_cache.has(item.id):return upgrade_icon_cache[item.id]
	# Tier one is a sharper HAND KNIFE, not the automatic slicer shown at
	# tier two. Reuse the exact same knife art used during manual cutting.
	if item.id=="fruit_fast":
		var knife:=AtlasTexture.new()
		knife.atlas=Playfield.MotionArt.TOOLS
		knife.region=Playfield.MotionArt.TOOL_REGIONS[3]
		upgrade_icon_cache[item.id]=knife
		return knife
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

func _build_ad_offer(parent: Node,kind:String="tokens") -> void:
	ad_kind=kind
	if not ads.offered:return
	ad_button = button(parent,"",_request_ad,false,Color("62538c"))
	if ads.privacy_available():
		button(parent,trn("Reklam gizliliği","Ad privacy"),ads.open_privacy,not ads.busy())
	_update_ad_offer()

func _update_ad_offer() -> void:
	for offer in suggest_buttons:
		if is_instance_valid(offer):
			offer.visible=ads.available() and game.can_ad_reward("tokens",Time.get_date_string_from_system())
			offer.disabled=not ads.can_request() or not game.can_ad_reward("tokens",Time.get_date_string_from_system()) or corrupt_save or reward_save_pending
	if not is_instance_valid(ad_button) or not game.state.phase in ["shop","summary"]:
		return
	var remaining := game.ad_remaining(Time.get_date_string_from_system())
	var amount:=game.ad_gold_reward(ad_kind,Time.get_date_string_from_system())
	var reward:=trn("+3 token","+3 tokens") if ad_kind=="tokens" else "+%d G"%amount
	var title:=trn("Reklam izle • ","Watch ad • ")+reward
	if ads.mock_enabled:title=trn("Test reklamı • ","Mock ad • ")+reward
	elif ads.available() and OS.is_debug_build():title=trn("Test videosu • ","Test video • ")+reward
	elif ads.available():pass
	else:title=trn("Reklam şu an yok","Ads unavailable")
	if reward_save_pending:
		title=trn("Ödül kaydediliyor…","Saving reward…")
	elif ads.busy():
		title = trn("Reklam işlemi sürüyor…","Ad in progress…")
	elif remaining <= 0:
		title = trn("Günlük reklam hakkı doldu","Daily reward limit reached")
	elif ads.cooldown_seconds()>0:
		title = trn("Sonraki video","Next video")+" %ss" % ads.cooldown_seconds()
	else:
		title += " (%s/5)" % remaining
	if ad_button.text!=title:
		ad_button.text=title
		if ad_button.get_parent() is BackRoom:ad_button.get_parent().queue_redraw()
	var disabled:=not ads.can_request() or not game.can_ad_reward(ad_kind,Time.get_date_string_from_system()) or corrupt_save or reward_save_pending
	if ad_button.disabled!=disabled:
		ad_button.disabled=disabled
		if ad_button.get_parent() is BackRoom:ad_button.get_parent().queue_redraw()

func _ad_changed() -> void:
	_sync_audio_suspend()
	if not ads.busy() and ads.last_error=="timeout" and not reward_save_pending:
		status=trn("Reklam yanıt vermedi. Oyun devam eder; yeniden açarak tekrar deneyebilirsin.","Ad timed out. Keep playing; restart to try again.")
	if not is_instance_valid(root):
		return
	if game.state.phase in ["shop","summary"]:
		request_build()

func _request_ad() -> void:
	if corrupt_save or reward_save_pending or not foreground or game.state.phase not in ["shop","summary"] or game.ad_remaining(Time.get_date_string_from_system())<=0:
		return
	pending_ad_kind=ad_kind
	pending_ad_date=Time.get_date_string_from_system()
	if not game.can_ad_reward(pending_ad_kind,pending_ad_date) or not ads.request():
		return
	if not ads.mock_enabled:
		return
	ad_dialog = ConfirmationDialog.new()
	ad_dialog.title = trn("Reklam simülasyonu","Mock advertisement")
	var reward:=trn("+3 token","+3 tokens") if pending_ad_kind=="tokens" else "+%d G"%game.ad_gold_reward(pending_ad_kind,pending_ad_date)
	ad_dialog.dialog_text=trn("Gerçek reklam değildir. Tamamla: ","No live ad. Complete: ")+reward+trn("; İptal: ödül yok.","; Cancel: no reward.")
	ad_dialog.ok_button_text = trn("Testi tamamla","Complete test")
	add_child(ad_dialog)
	ad_dialog.confirmed.connect(func(): ads.finish_test(true))
	ad_dialog.canceled.connect(func(): ads.finish_test(false))
	ad_dialog.close_requested.connect(func(): ads.finish_test(false))
	ad_dialog.popup_centered(Vector2i(720,300))

func _ad_finished(receipt: String, complete: bool) -> void:
	if is_instance_valid(ad_dialog):
		ad_dialog.queue_free()
	var amount:=game.ad_gold_reward(pending_ad_kind,pending_ad_date)
	var reward:=trn("+3 token","+3 tokens") if pending_ad_kind=="tokens" else "+%d G"%amount
	var ok:=game.reward_ad(receipt,pending_ad_date,complete,pending_ad_kind)
	status = reward+trn(" eklendi"," added") if ok else trn("Ödül yok; reklam tamamlanmadı veya kullanılamıyor. Oyuna devam edebilirsin.","No reward; ad incomplete or unavailable. You can keep playing.")
	if ok:
		reward_save_pending=true
		commit_save()

func build_counter() -> void:
	if is_instance_valid(campaign):
		var modebar:=row(root)
		label(modebar,trn("Rahat mutfak • Kariyere etki etmez","Relaxed kitchen • No career changes") if mode_id=="relax" else trn("Rekor yarışması • 120 saniye","Record challenge • 120 seconds"),23).size_flags_horizontal=Control.SIZE_EXPAND_FILL
		if mode_id=="relax" and not paused:
			button(modebar,trn("İmza Kaydet","Save signature"),save_signature_dialog)
			button(modebar,trn("Waffle görseli","Waffle photo"),share_current_plate)
		button(modebar,trn("Atölyeye dön","Return to studio"),finish_mode,true,Color("41754b"))
	if paused:
		build_pause_menu(root)
		return
	playfield = Playfield.new()
	root.add_child(playfield)
	playfield.configure(game)
	var field:=playfield
	field.resized.connect(func():
		if is_instance_valid(field) and field==playfield and not field.is_queued_for_deletion() and is_instance_valid(gold_hud):
			field.gold_target=field.logical_position(gold_hud.get_global_rect().get_center()-field.global_position))
	playfield.selected_order=selected_order
	playfield.selected_plate=clampi(selected_plate,0,game.state.plates.size()-1)
	field.action_finished.connect(func(ok:bool,feedback:String):
		trace_stage(("act ok: " if ok else "act fail: ")+feedback+(" ["+str(field.bounce_target)+"]" if not str(field.bounce_target).is_empty() else ""))
		if field==playfield and is_instance_valid(field) and field.input_enabled:_field_action(ok,feedback))
	if is_instance_valid(sound_bank):
		playfield.sound_requested.connect(sound_bank.play_event)

func _field_action(ok: bool, feedback: String) -> void:
	status=feedback
	selected_order=playfield.selected_order
	selected_plate=playfield.selected_plate
	if ok:
		commit_save()
	update_hud()

func report_line(parent:Node,title:String,value:String,accent:Color=Color("fff5dc"))->void:
	var line:=row(parent)
	var key:=label(line,title,26);key.size_flags_horizontal=Control.SIZE_EXPAND_FILL
	var amount:=label(line,value,26)
	amount.autowrap_mode=TextServer.AUTOWRAP_OFF
	amount.add_theme_color_override("font_color",accent)
	amount.horizontal_alignment=HORIZONTAL_ALIGNMENT_RIGHT

func build_summary() -> void:
	if is_instance_valid(campaign):
		var r:=game.day_report()
		label(root,trn("Rekor yarışması sonucu","Challenge result"),44)
		label(root,"%s %d  •  %s %d G  •  %s %d%%" % [trn("Teslimat","Served"),r.served,trn("Satış","Sales"),r.sales,trn("Memnuniyet","Satisfaction"),r.satisfaction],32)
		if challenge_new_record:label(root,trn("Yeni kişisel rekor!","New personal record!"),38)
		button(root,trn("Skor kartını paylaş","Share score card"),func():export_poster("score",r,trn("120 saniye rekoru","120-second record")))
		button(root,trn("Atölyeye dön","Return to studio"),finish_mode)
		return
	if summary_rewards:
		button(root,trn("Gün sonuna dön","Back to day summary"),func():summary_rewards=false;build())
		build_rewards(root)
		_build_ad_offer(root,"login" if game.ad_gold_reward("login",Time.get_date_string_from_system())>0 else "tokens")
		return
	var report:Dictionary=game.day_report()
	var header:=row(root)
	var heading:=label(header,trn("Gün ","Day ")+str(report.day)+trn(" • Kapanış"," • Closing"),44)
	heading.size_flags_horizontal=Control.SIZE_EXPAND_FILL
	var net:=label(header,trn("Net kazanç","Net earnings")+"  "+("+" if report.net>=0 else "")+str(report.net)+" G",38)
	net.autowrap_mode=TextServer.AUTOWRAP_OFF
	net.add_theme_color_override("font_color",Color("b9f2a1") if report.net>=0 else Color("ffb19d"))
	var body:=scroll_body(root)
	var columns:=row(body)
	columns.size_flags_vertical=Control.SIZE_EXPAND_FILL
	var income:=panel(columns,Color("31564a"))
	label(income,trn("Gelirler","Income"),34)
	report_line(income,trn("Satış","Sales"),str(report.sales)+" G")
	report_line(income,trn("Bahşiş","Tips"),str(report.tips)+" G")
	report_line(income,trn("Hedef bonusu","Goal bonus"),str(report.goal_bonus)+" G")
	report_line(income,trn("Toplam gelir","Total income"),"+"+str(report.income)+" G",Color("b9f2a1"))
	var expenses:=panel(columns,Color("70422a"))
	label(expenses,trn("Giderler","Expenses"),34)
	report_line(expenses,trn("Güvenlik","Security"),str(report.security)+" G")
	report_line(expenses,trn("İkram","Help"),str(report.gifts)+" G")
	report_line(expenses,trn("Çalınan altın","Stolen gold"),str(report.stolen)+" G")
	report_line(expenses,trn("Toplam gider","Total expenses"),"−"+str(report.costs)+" G",Color("ffb19d"))
	var balance:=panel(body,Color("263f40"))
	var balances:=row(balance)
	for entry in [[trn("Açılış kasası","Opening balance"),report.opening_gold],[trn("Kapanış kasası","Closing balance"),report.closing_gold],[trn("Mevcut altın","Current gold"),report.current_gold]]:
		var card:=panel(balances,Color("31564a"))
		label(card,entry[0],22)
		label(card,str(entry[1])+" G" if entry[1]>=0 else trn("Eski kayıt","Legacy save"),30)
	var service:=panel(body,Color("70422a"))
	var stats:=row(service)
	for entry in [[trn("Teslimat","Served"),report.served],[trn("Kaçan","Missed"),report.missed],[trn("İsraf","Waste"),report.waste],[trn("Memnuniyet","Satisfaction"),str(report.satisfaction)+"%"]]:
		var card:=panel(stats,Color("68442f"))
		label(card,entry[0],23)
		label(card,str(entry[1]),32)
	report_line(service,trn("Gelen / hedef müşteri","Arrived / target"),str(report.arrived)+" / "+str(report.demand))
	report_line(service,trn("Kapasite dolu","Capacity blocked"),str(report.blocked))
	report_line(service,trn("Dükkân itibarı","Shop reputation"),str(report.reputation)+" / 100")
	report_line(service,trn("Tahsil edilemeyen sipariş (gelire dahil değil)","Unpaid orders (excluded from income)"),str(report.unpaid)+" G")
	if int(game.state.day)>=RATE_DAY and not game.state.rate_opened and can_rate():
		button(root,trn("★★★★★  Oyunu sevdin mi? Bizi değerlendir","★★★★★  Enjoying the game? Rate us"),open_rating,not ads.busy(),Color("a8701f"))
	var buttons:=row(root)
	button(buttons,trn("Skor kartı","Score card"),func():export_poster("score",report,trn("Gün sonu","Day summary")))
	button(buttons,trn("Ödüller ve görevler","Rewards and quests"),func():summary_rewards=true;build(),not ads.busy(),Color("8e6540"))
	_build_ad_offer(buttons,"sales" if game.ad_gold_reward("sales",Time.get_date_string_from_system())>0 else "tokens")
	button(buttons,trn("Yeni gün • Geliştirmeler","Next day • Upgrades"),func():
		if not ads.busy():
			summary_rewards=false
			shop_tab="upgrades"
			var finished:=int(game.state.day)
			tx(game.next_day())
			if AutoAds.day_due(finished):auto_ads.show("interstitial"),not ads.busy(),Color("41754b"))

const RATE_DAY:=3
func can_rate()->bool:
	return not is_instance_valid(campaign) and not Brand.review_url(OS.get_name()).is_empty()

## Opens the store's own rating page. No reward and no "happy?" filter: store rules.
func open_rating()->void:
	if ads.busy():return
	skip_return_ad=true
	game.state.rate_opened=true
	commit_save()
	OS.shell_open(Brand.review_url(OS.get_name()))
	request_build()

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
	if save_retry_pending and foreground:
		save_retry_clock-=delta
		if save_retry_clock<=0:commit_save()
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
		auto_ads.tick(game.state.phase in ["shop","summary"] and not corrupt_save)
		if OS.has_feature("mobile") and foreground:_apply_safe_area()
	if paused or not foreground or corrupt_save or ads.busy() or not game.active():
		sim_accumulator=0.0
		if is_instance_valid(sound_bank):sound_bank.set_cooking(false)
		return
	var pending_before:int=game.state.meal_payments.size()
	advance_simulation(delta)
	service_checkpoint(delta)
	if not game.active():
		trace_stage("day_closing")
		if is_instance_valid(playfield):
			playfield.input_enabled=false
			playfield.cancel_all()
		if is_instance_valid(sound_bank):sound_bank.set_cooking(false)
		if is_instance_valid(campaign) and mode_id!="relax":
			challenge_new_record=Expansion.record_challenge(campaign.state.expansion,mode_id,game.day_report())
		commit_save()
		trace_stage("closing_saved")
		save_clock=0.0
		request_build()
		return
	# Settlement is a durable transaction, not a five-second autosave.
	# A process death immediately after payment must not roll it back.
	if game.state.meal_payments.size()<pending_before:
		commit_save()
		save_clock=0.0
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
		var ready:=0
		var urgent:=0
		for order in game.state.orders:
			if game.order_ready(order):
				ready+=1
				if float(order.patience)/maxf(1.0,float(order.max_patience))<=0.25:urgent+=1
		var hot:int=game.state.irons.filter(func(iron):return iron.phase=="cooking").size()
		sound_bank.update_intensity(maxf(SoundBank.service_pressure(ready,urgent,hot),0.8 if game.rush_active() else 0.0),delta)
		sound_bank.update_countdown(float(game.state.closing if game.state.phase=="closing" else game.state.time),delta)
	refresh_clock += delta
	save_clock += delta
	if refresh_clock >= 0.15:
		refresh_clock = 0.0
		update_hud()
	if save_clock >= 5.0:
		save_clock = 0.0
		commit_save()

func upgrade_focus(id:String)->String:
	if id in ["fast_cook","cook_pro","fruit_fast","fruit_pro","fast_batter","auto_batter","auto_fruit"]:return trn("Hız ve hazırlık süresi","Speed and prep time")
	if id in ["second_iron","second_plate","batter_capacity","large_bins","tray_auto"]:return trn("Kapasite ve paralel üretim","Capacity and parallel service")
	if id in ["shake_station","ice_station","pack_station"]:return trn("Yeni ürün ve sipariş türü","New product and order type")
	if id in ["safe_register","alarm_discount","municipal_discount","register_pro"]:return trn("Kasa ve güvenlik","Register and security")
	return trn("Daha az manuel işlem","Less manual work")

func build_studio(parent:Node)->void:
	var body:=scroll_body(parent)
	var p:Dictionary=game.state.expansion
	label(body,trn("Waffle Atölyesi","Waffle Studio"),40)
	var modes:=row(body)
	button(modes,trn("Rahat mutfak","Relaxed kitchen"),func():start_extra_mode("relax"),not ads.busy(),Color("41754b"))
	for id in Expansion.CHALLENGES:
		var spec:Dictionary=Expansion.CHALLENGES[id]
		button(modes,trn(spec.tr,spec.en),func():start_extra_mode(id),int(game.state.day)>=int(spec.unlock) and not ads.busy())
	label(body,trn("İmza tarif","Signature recipe"),30)
	if p.signature.is_empty():label(body,trn("Rahat mutfakta waffle hazırla, isim ver ve kaydet.","Prepare a waffle in relaxed kitchen, name it and save it."),23)
	else:
		label(body,str(p.signature.name)+" • "+", ".join(p.signature.items.map(func(id):return trn(game.ingredient(id).name,game.ingredient(id).en))),24)
		button(body,trn("İmza görseli oluştur","Create signature photo"),func():export_poster("waffle",{"base":true,"kind":"waffle","items":p.signature.items,"sauce_paths":p.signature.get("sauce_paths",{})},p.signature.name))
	label(body,trn("Kişisel rekorlar","Personal records"),30)
	label(body,"%s %d G   •   %s %d   •   %s %d G" % [trn("Satış","Sales"),p.best.sales,trn("Teslimat","Served"),p.best.served,trn("Net","Net"),p.best.net],25)
	for id in p.challenges:
		var spec:Dictionary=Expansion.CHALLENGES[id]
		label(body,trn(spec.tr,spec.en)+"  •  "+str(p.challenges[id].score),24)
	label(body,trn("Koleksiyon","Collection")+" "+str(p.collection.size())+" / "+str(game.catalog.recipes.size()+1),30)
	var items:=GridContainer.new();items.columns=3;body.add_child(items)
	for id in p.collection:
		var rec:Dictionary=game.recipe(id)
		if not rec.is_empty():label(items,trn(rec.name,rec.en)+" ×"+str(p.collection[id]),21)
	label(body,trn("Başarımlar","Achievements"),30)
	for id in Expansion.BADGES:
		var item:Dictionary=Expansion.BADGES[id]
		label(body,("✓ " if id in p.badges else "○ ")+trn(item.tr,item.en),24)
	button(body,trn("İlk gün / bugün kartı","First day / today card"),func():export_poster("growth",{},trn("Dükkânım büyüyor","My shop is growing")))
	button(parent,trn("Ana Menü","Main Menu"),func():shop_tab="home";build())

func start_extra_mode(id:String)->void:
	if game.state.phase!="shop" or is_instance_valid(campaign) or ads.busy():return
	if id!="relax" and (not Expansion.CHALLENGES.has(id) or int(game.state.day)<int(Expansion.CHALLENGES[id].unlock)):return
	if not commit_save():return
	campaign=game
	mode_id=id;challenge_new_record=false;paused=false
	var spec:Dictionary=Expansion.CHALLENGES.get(id,{})
	game=Model.new(int(spec.get("seed",18519)))
	game.state=campaign.state.duplicate(true)
	game.state.phase="shop";game.run_mode="relax" if id=="relax" else "challenge"
	if id!="relax":
		game.state.day=int(spec.day);game.state.upgrades=[]
		for item in game.catalog.upgrades:
			if int(item.day)<=int(spec.day):game.state.upgrades.append(item.id)
		game.state.counter_menu=[]
		game.state.gold=200;game.state.tokens=0;game.state.ad_count=0
		game.state.engagement=Engagement.fresh()
		for key in ["sound","music","voice","sfx_volume","music_volume","voice_volume","quality"]:
			game.state.engagement[key]=campaign.state.engagement[key]
		game.state.next_order=1;game.state.reputation=50;game.state.service_history=[];game.state.customer_history={}
		game.state.engagement.date="2026-03-01";game.state.engagement.week=Engagement.week_key("2026-03-01")
		game.state.expansion.signature={}
		game.start_day("2026-03-01")
	else:
		game.start_day()
		game.state.orders=[];game.state.meal_payments=[];game.state.incident={}
		game.state.traffic={}
	selected_order=-1;selected_plate=0;iron_phases.clear()
	build()

func finish_mode()->void:
	if not is_instance_valid(campaign):return
	if is_instance_valid(playfield):playfield.cancel_all()
	# Settings are allowed in a practice session but wallet/day/order state is not copied.
	for key in ["sound","music","voice","sfx_volume","music_volume","voice_volume","quality"]:
		campaign.state.engagement[key]=game.state.engagement[key]
	campaign.state.language=game.state.language
	game=campaign;campaign=null;mode_id="";paused=false
	selected_order=-1;selected_plate=0;iron_phases.clear();shop_tab="studio"
	_sync_audio_suspend();commit_save();build()

func save_signature_dialog()->void:
	if not is_instance_valid(campaign) or mode_id!="relax" or game.state.plates.is_empty():return
	var plate:Dictionary=game.state.plates[clampi(selected_plate,0,game.state.plates.size()-1)].duplicate(true)
	if plate.items.is_empty() or not plate.base:return
	var dlg:=ConfirmationDialog.new();dlg.title=trn("İmza waffle ismi","Signature waffle name")
	signature_edit=LineEdit.new();signature_edit.max_length=Expansion.MAX_NAME
	signature_edit.placeholder_text=trn("Tarif ismi","Recipe name");signature_edit.custom_minimum_size.x=420
	dlg.add_child(signature_edit);add_child(dlg)
	dlg.confirmed.connect(func():
		var sig:=Expansion.signature(signature_edit.text,plate,campaign)
		if not sig.is_empty():
			campaign.state.expansion.signature=sig
			Expansion.badge(campaign.state.expansion,"artist")
			Expansion.collect(campaign.state.expansion,"signature")
			commit_save()
		dlg.queue_free())
	dlg.canceled.connect(dlg.queue_free);dlg.popup_centered(Vector2i(530,150))

func share_current_plate()->void:
	if game.state.plates.is_empty():return
	var food:Dictionary=game.state.plates[clampi(selected_plate,0,game.state.plates.size()-1)]
	if food.base:export_poster("waffle",food,trn("Benim tarifim","My recipe"))

func export_poster(kind:String,data:Dictionary,title_:String)->void:
	if exporting_share or DisplayServer.get_name()=="headless":return
	exporting_share=true
	trace_stage("poster_begin:"+kind)
	var vp:=SubViewport.new()
	vp.size=Vector2i(1080,1080)
	vp.disable_3d=true
	vp.render_target_update_mode=SubViewport.UPDATE_DISABLED
	add_child(vp)
	var poster:=SharePoster.new();vp.add_child(poster);poster.setup(game,kind,data,title_)
	vp.render_target_update_mode=SubViewport.UPDATE_ONCE
	await RenderingServer.frame_post_draw
	if not is_instance_valid(vp) or not is_inside_tree():exporting_share=false;return
	var texture:=vp.get_texture()
	var im:=texture.get_image() if is_instance_valid(texture) else null
	var path:=ShareExport.save_png(im,kind)
	vp.queue_free();exporting_share=false
	trace_stage("poster_complete:"+kind if not path.is_empty() else "poster_failed:"+kind)
	if path.is_empty():return
	var d:=AcceptDialog.new();d.title=trn("Görsel hazır","Image ready")
	d.dialog_text=trn("PNG cihazda kaydedildi.","PNG saved on device.")+"\n"+path
	if OS.has_feature("ios"):
		# The Documents folder is visible in Apple's Files app.
		d.dialog_text=trn("PNG cihazda kaydedildi.","PNG saved on device.")+"\n"+trn("Dosyalar uygulaması → Waffle Ustası → shares","Files app → Waffle Ustası → shares")
	add_child(d)
	# Do not invoke unverified Android JNI reflection from a render callback.
	if not OS.has_feature("mobile"):d.add_button(trn("Dosyayı aç","Open file"),true,"open")
	d.custom_action.connect(func(action):
		if action=="open":OS.shell_open(ProjectSettings.globalize_path(path)))
	d.confirmed.connect(d.queue_free);d.canceled.connect(d.queue_free);d.popup_centered(Vector2i(640,190))

func localized_upgrade_effect(item:Dictionary)->String:
	if item.get("station","")=="material":return trn("Yeni malzeme ve tarif","New ingredient and recipe")
	var exact:=str(item.effect)
	if game.state.language in ["tr","en"]:
		var halves:=exact.split(" / ")
		if halves.size()==2:return halves[0] if game.state.language=="tr" else halves[1]
		if game.state.language=="tr":return exact
	var numbers:Dictionary={"fast_cook":"10 s → 7 s","second_iron":"1 → 2","second_plate":"1 → 2","batter_capacity":"2 → 4","fast_batter":"2 s → 1 s","cook_pro":"7 s → 5 s","fruit_fast":"3 → 2","fruit_pro":"3 s → 1.5 s","large_bins":"5 → 10","alarm_discount":trn("Otomatik alarm","Automatic alarm"),"municipal_discount":"10 G → 6 G"}
	var detail:=upgrade_focus(item.id)
	return detail+" • "+numbers[item.id] if numbers.has(item.id) else detail


