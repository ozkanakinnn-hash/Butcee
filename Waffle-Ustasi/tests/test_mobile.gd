extends SceneTree
const Model=preload("res://scripts/core/game_state.gd")
const Counter=preload("res://scripts/counter.gd")
const Field=preload("res://scripts/ui/playfield.gd")
const Store=preload("res://scripts/core/save_store.gd")
const Sound=preload("res://scripts/ui/sound_bank.gd")
const Ads=preload("res://scripts/platform/ads_adapter.gd")
var passed:=0
var failed:=0
var outcomes:Array=[]
func check(ok:bool,title:String) -> void:
	if ok:passed+=1;print("PASS: ",title)
	else:failed+=1;printerr("FAIL: ",title)
func _initialize() -> void:call_deferred("run")
func center(field:Control,kind:String,id:Variant) -> Vector2:
	for z in field.zones:
		if z.kind==kind and z.id==id:return field.offset+z.rect.get_center()*field.field_scale
	return Vector2(-999,-999)
func touch(p:Vector2,index:int,pressed:bool,canceled:bool=false) -> InputEventScreenTouch:
	var e:=InputEventScreenTouch.new()
	e.position=p;e.index=index;e.pressed=pressed;e.canceled=canceled
	return e
func run() -> void:
	var snapshots:Array=[]
	for fps in [30,45,60,120]:
		var c:=Counter.new()
		c.game=Model.new(55)
		c.game.state.day=25;c.game.state.gold=100000
		for id in ["fast_cook","second_iron","auto_batter","auto_cook","auto_fruit"]:c.game.buy(id,"gold")
		c.game.start_day("2026-12-15")
		for i in range(fps*20):c.advance_simulation(1.0/fps)
		snapshots.append(JSON.stringify(c.game.state))
		c.free()
	check(snapshots.all(func(x):return x==snapshots[0]),"fixed-step results match at 30/45/60/120 FPS")
	var c:=Counter.new()
	c.game=Model.new(12);c.game.start_day("2026-12-15")
	var before:float=c.game.state.time
	check(c.advance_simulation(10.0)==5 and absf(c.game.state.time-(before-0.25))<0.0001,"10s stalled frame has bounded 250ms simulation")
	before=c.game.state.time;c.foreground=false
	check(c.advance_simulation(1.0)==0 and c.game.state.time==before,"background gameplay frozen")
	c.foreground=true;c.paused=true
	check(c.advance_simulation(1.0)==0 and c.game.state.time==before,"paused gameplay frozen")
	c.free()
	# Payment settlement must survive process death before the regular autosave.
	var settlement:=Counter.new()
	settlement.game=Model.new(55)
	settlement.store=Store.new("user://payment-checkpoint-regression.json")
	settlement.game.start_day()
	var sg:=settlement.game
	sg.mix();sg.pour(0);sg.begin_cook(0);sg.tick(sg.cook_time());sg.tick(0.05);sg.tick(Model.ARRIVAL_SECONDS)
	sg.plate_base(0,0)
	var sale:Dictionary=sg.state.orders[0]
	for topping in sg.recipe(sale.recipe).items:sg.add_topping(topping,0)
	check(sg.serve(int(sale.id),0),"first service succeeds in payment regression")
	check(settlement.commit_save(),"pending payment committed")
	var unpaid_gold:int=sg.state.gold
	var frames:=ceili(Model.PAYMENT_DELAY/0.05)+1
	for i in range(frames):settlement._process(0.05)
	var checkpoint:=settlement.store.load_state()
	check(settlement.save_clock<1.0 and sg.state.gold>unpaid_gold and not checkpoint.is_empty() and checkpoint.meal_payments.is_empty() and int(checkpoint.gold)==sg.state.gold,"payment persisted immediately before five-second autosave")
	settlement.free()
	var m:=Counter.safe_margins(Vector2(1920,1080),Vector2(2400,1080),Rect2(120,40,2220,1000))
	check(m==Vector4(132,64,84,24+40),"notch and system gesture insets scaled on every side")
	check(Counter.safe_margins(Vector2(1920,1080),Vector2.ZERO,Rect2())==Vector4(36,24,36,24),"missing device safe area defaults safely")
	var g:=Model.new(31);g.start_day("2026-12-15")
	var field:=Field.new();root.add_child(field);field.size=Vector2(1200,600);field.configure(g)
	await process_frame;await process_frame
	var p:=center(field,"bowl",0)
	field._gui_input(touch(p,7,true))
	var duplicate:=InputEventMouseButton.new();duplicate.device=InputEvent.DEVICE_ID_EMULATION;duplicate.button_index=MOUSE_BUTTON_LEFT;duplicate.position=p;duplicate.pressed=true
	field._gui_input(duplicate)
	field._gui_input(touch(p,8,true));field._gui_input(touch(p,8,false))
	check(field.pointer==7 and g.state.batter==0,"second touch and emulated mouse cannot affect captured finger")
	field._gui_input(touch(p,7,false,true))
	check(field.pointer==-2 and g.state.batter==0,"native canceled touch never mixes")
	field._gui_input(touch(p,7,true));field._gui_input(touch(p,7,false))
	duplicate.pressed=false;field._gui_input(duplicate)
	check(g.state.batter==1 and field.pointer==-2,"native tap and duplicate mouse release transact once")
	field._gui_input(touch(p,7,true))
	field.size=Vector2(1300,650);await process_frame
	field._gui_input(touch(p,7,false))
	check(field.pointer==-2 and g.state.batter==1,"resize cancels active touch")
	await process_frame
	p=center(field,"bowl",0)
	field._gui_input(touch(p,8,true))
	field._input(touch(Vector2(-300,-300),8,false))
	check(field.pointer==-2 and g.state.batter==1,"outside-control release cancels capture without spending stock")
	for resolution in [Vector2(960,540),Vector2(1280,720),Vector2(1600,720),Vector2(1024,768),Vector2(2340,1080)]:
		field.size=resolution;await process_frame;await process_frame
		var fits:=field.zones.size()>=11
		for z in field.zones:
			var a:Vector2=field.offset+z.rect.position*field.field_scale
			var b:Vector2=field.offset+z.rect.end*field.field_scale
			fits=fits and a.x>=-1 and a.y>=-1 and b.x<=resolution.x+1 and b.y<=resolution.y+1
		check(fits,"live controls fit "+str(resolution))
	field.queue_free();await process_frame
	var bank:=Sound.new();root.add_child(bank)
	g.state.engagement.sfx_volume=0;g.state.engagement.music_volume=0;g.state.engagement.voice_volume=0
	g.state.engagement.voice=true;bank.apply_preferences(g.state.engagement)
	check(bank.sfx_muted and bank.music_muted and bank.voice_muted and not bank.voice_enabled,"zero-volume independent mute, spoken audio disabled")
	g.state.engagement.sfx_volume=15;bank.apply_preferences(g.state.engagement)
	check(not bank.sfx_muted and bank.music_muted and bank.voice_muted,"unmuting effects leaves music/voice untouched")
	bank.queue_free();await process_frame
	var a:=Ads.new()
	a.finished.connect(func(r,paid):outcomes.append([r,paid]))
	a._begin("admob-test");var id:=a.serial
	a._native_event(id,"showing");a._native_event(id,"loading")
	check(a.phase=="showing","late duplicate loading cannot regress ad state")
	a._native_event(id,"earned");a._native_event(id,"form");a._native_event(id,"dismissed")
	check(outcomes.size()==1 and outcomes[0][1],"late form ignored, completed video awarded once")
	a._begin("admob-test");a._native_event(a.serial,"form");a._native_event(a.serial,"showing");a._native_event(a.serial,"earned");a._native_event(a.serial,"dismissed")
	check(outcomes.size()==2 and not outcomes[1][1],"consent without readiness cannot claim video")
	var wallet:=Model.new(33)
	check(wallet.ad_remaining("2026-99-01")==0 and not wallet.reward_ad("bad","2026-99-01",true),"invalid date cannot grant advertising tokens")
	# corrupt nested save is detected and prior known-good backup retained
	var path:="user://mobile-check-"+str(Time.get_ticks_usec())+".json"
	var store:=Store.new(path)
	wallet.state.gold=321;check(store.save(wallet.state),"write original save")
	wallet.start_day("2026-12-15");check(store.save(wallet.state),"write valid active save")
	var bad:Dictionary=wallet.state.duplicate(true);bad.plates=[42]
	var f:=FileAccess.open(path,FileAccess.WRITE);f.store_string(JSON.stringify(bad));f.close()
	var restored:=store.load_state()
	check(not restored.is_empty() and restored.gold==321 and restored.phase=="shop","bad nested active save recovers known good backup")
	for suffix in ["",".bak",".tmp"]:DirAccess.remove_absolute(ProjectSettings.globalize_path(path+suffix))
	print("MOBILE RESULT: ",passed," passed, ",failed," failed")
	quit(0 if failed==0 else 1)

