extends SceneTree
const Model=preload("res://scripts/core/game_state.gd")
const Field=preload("res://scripts/ui/playfield.gd")
const Store=preload("res://scripts/core/save_store.gd")
const Counter=preload("res://scenes/counter.tscn")
const Sound=preload("res://scripts/ui/sound_bank.gd")
var passed:=0
var failed:=0
var audio_events:Array=[]
var voices:Array=[]
func _initialize()->void:call_deferred("run")
func check(ok:bool,title:String)->void:
	if ok:passed+=1;print("PASS: ",title)
	else:failed+=1;printerr("FAIL: ",title)
func run()->void:
	var g:=Model.new(792)
	check(g.active_menu().size()==5,"five initial ingredients retained")
	check(not g.set_counter_menu(["banana"]),"unplayable menu rejected")
	check(not g.set_counter_menu(["milk_choc","strawberry","kiwi"]),"locked ingredient selection rejected")
	g.state.day=100;g.state.gold=10000000
	for n in range(4):
		for item in g.catalog.upgrades:g.buy(item.id,"gold")
	check(g.active_menu().size()==8 and g.active_menu()==Model.MENU_PRIORITY.slice(0,8),"approved eight-slot recommended layout")
	check(not g.set_counter_menu(Model.MENU_PRIORITY.duplicate()),"nine ingredients rejected")
	check(not g.set_counter_menu(["milk_choc","strawberry","strawberry"]),"duplicate ingredient rejected")
	check(g.set_counter_menu(["milk_choc","strawberry","banana","caramel","sprinkles","vanilla_shake","vanilla_ice","hazelnut"]),"custom menu saves alternate flavors and specials")
	g.start_day("2026-12-15")
	check(not g.set_counter_menu([]),"live menu frozen")
	var compatible:=true
	for i in range(50):
		g.state.orders.clear();g._spawn()
		for order in g.state.orders:
			compatible=compatible and g.recipe(order.recipe).items.all(func(id):return id in g.active_menu())
	check(compatible,"50 generated orders always constructible from visible slots")
	var field:=Field.new();root.add_child(field);field.size=Vector2(1800,840);field.configure(g);field.set_process(false)
	field.sound_requested.connect(func(key):audio_events.append(key))
	field.voice_requested.connect(func(category,variant,urgent,english,profile):voices.append([category,profile]))
	await process_frame;await process_frame
	check(field.visible_ingredients().size()==8 and field.zones.filter(func(z):return z.kind=="page").is_empty(),"eight visible ingredients, no page controls")
	check(field.zones.filter(func(z):return z.kind=="cash").is_empty() and field.zones.filter(func(z):return z.kind=="melter").size()==1 and field.zones.filter(func(z):return z.kind=="cut_board").size()==1,"automatic payment, melter and cutting board active")
	g.state.engagement.voice=false
	g.state.orders=[{"id":101,"recipe":"classic","patience":10.0,"max_patience":50.0,"portrait":0,"voice":"elder_f"}]
	field.observe(0.1)
	check(audio_events.count("order_warning")==1 and voices.is_empty(),"red warning sounds independently of disabled voices")
	field.observe(1.0);field.observe(1.0)
	check(audio_events.count("order_warning")==1,"warning cooldown prevents repetitive beeps")
	g.state.orders.append({"id":102,"recipe":"classic","patience":10.0,"max_patience":50.0,"portrait":1,"voice":"adult_m"})
	field.observe(0.1)
	check(audio_events.count("order_warning")==1,"multiple red customers share cooldown")
	field.observe(4.0)
	check(audio_events.count("order_warning")==2,"urgent reminder repeats with interval")
	g.state.orders.clear();field.observe(0.1);field.observe(7.0)
	check(not field.alert_active and audio_events.count("order_warning")==2,"all warnings stop after customers leave")
	g.state.engagement.voice=true;field.speech_cooldown=0;g.state.orders=[{"id":103,"recipe":"classic","patience":50.0,"max_patience":50.0,"portrait":0,"voice":"elder_f","behavior":"regular"}]
	field.observe(0.1)
	check(voices.size()>0 and voices[-1][1]=="elder_f","customer voice selected by profile")
	g.state.plates[0]={"base":true,"items":["milk_choc","strawberry"],"kind":"waffle","packed":false}
	field.queue_redraw();await process_frame;await process_frame
	var c:=field.plate_rect(0).get_center()
	field.press(c,3);field.move(c+Vector2(50,-25),3)
	check(field.drag_plate.items==["milk_choc","strawberry"],"drag carries real decorated product")
	field.release(Vector2(-100,-100),3)
	check(field.motion_kind=="return_plate" and g.state.plates[0].base,"invalid drop returns intact plate")
	field.selected_plate=0;field.selected_order=103;field.serve()
	check(field.motion_kind=="serve" and field.motion_payload.items==["milk_choc","strawberry"] and not g.state.plates[0].base,"served animated payload preserves ingredients")
	field.free()
	var wallet:=Model.new(14);wallet.start_day()
	var base:int=wallet.state.gold
	wallet._pay(45,5)
	check(wallet.state.gold==base and wallet.state.cash_due==50,"uncollected coins remain on counter")
	check(wallet.collect_cash()==50 and wallet.collect_cash()==0 and wallet.state.gold==base+50,"cash collection exactly once")
	wallet.state.upgrades.append("register_pro");wallet._pay(30,4)
	check(wallet.state.cash_due==0 and wallet.state.gold==base+84,"register upgrade automatically collects")
	wallet.state.upgrades.erase("register_pro");wallet._pay(25,0)
	wallet.state.day=10;wallet.spawn_incident("thief");wallet._expire_incident()
	check(wallet.state.cash_due==0 and wallet.state.stolen>=25 and wallet.state.gold>=0,"theft prioritizes loose coins without negative balance")
	var path:="user://phase7-"+str(Time.get_ticks_usec())+".json"
	var store:=Store.new(path)
	g.state.cash_due=37
	check(store.save(g.state),"v0.7 state saved")
	var recovered:=store.load_state()
	check(recovered.counter_menu==g.state.counter_menu and recovered.cash_due==37,"selected menu and pending coins persist")
	var legacy:Dictionary=g.state.duplicate(true)
	for k in ["counter_menu","cash_due","legacy_counter"]:legacy.erase(k)
	var f:=FileAccess.open(path,FileAccess.WRITE);f.store_string(JSON.stringify(legacy));f.close()
	recovered=store.load_state()
	check(recovered.legacy_counter and recovered.cash_due==0 and recovered.gold==legacy.gold,"v0.6 active-day save migration retains gold")
	for suffix in ["",".bak",".tmp"]:DirAccess.remove_absolute(ProjectSettings.globalize_path(path+suffix))
	var bank:=Sound.new();root.add_child(bank)
	check(bank.persona_index.size()==6,"six voice banks")
	for profile in bank.persona_index:
		var stream:AudioStream=load("res://assets/audio/voice/personas/"+profile+".ogg")
		var clips:Dictionary=bank.persona_index[profile].clips
		var valid:=stream!=null and clips.size()==7
		for key in clips:
			var clip:Dictionary=clips[key]
			valid=valid and clip.duration>0.3 and clip.start+clip.duration<=stream.get_length()+0.05 and not clip.tr.is_empty()
		check(valid,"seven unique recorded phrases and seek bounds: "+profile)
	bank.prepare();check(bank.effects.has("order_warning") and bank.effects.order_warning.get_length()>0.1,"separate short warning effect asset")
	bank.queue_free();await process_frame
	var counter:=Counter.instantiate();counter.store=Store.new("user://phase7-menu-"+str(Time.get_ticks_usec())+".json");root.add_child(counter)
	counter.game.state=counter.game.fresh();counter.game.start_day();counter.build()
	var time:float=counter.game.state.time
	counter.toggle_pause()
	check(counter.paused and counter.in_main_menu and counter.advance_simulation(1.0)==0 and counter.game.state.time==time,"main menu pauses and saves active day")
	counter.toggle_pause()
	check(not counter.paused and counter.game.active(),"return from main menu resumes same day")
	var counter_path:String=counter.store.path
	counter.queue_free();await process_frame
	for suffix in ["",".bak",".tmp"]:DirAccess.remove_absolute(ProjectSettings.globalize_path(counter_path+suffix))
	print("PHASE7 RESULT: ",passed," passed, ",failed," failed")
	quit(0 if failed==0 else 1)
