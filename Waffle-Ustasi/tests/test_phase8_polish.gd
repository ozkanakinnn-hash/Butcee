extends SceneTree
const Motion=preload("res://scripts/ui/kitchen_motion.gd")
const Flight=preload("res://scripts/ui/flight_motion.gd")
const Field=preload("res://scripts/ui/playfield.gd")
const Model=preload("res://scripts/core/game_state.gd")
const Bank=preload("res://scripts/ui/sound_bank.gd")
var passed:=0
var failed:=0
var field:Control
var game:RefCounted
var audio:Array[String]=[]
func _initialize()->void:call_deferred("run")
func check(ok:bool,label:String)->void:
	if ok:passed+=1;print("PASS: ",label)
	else:failed+=1;printerr("FAIL: ",label)
func redraw()->void:
	field.queue_redraw()
	await process_frame;await process_frame
func zone(kind:String,id:Variant)->Dictionary:
	for z in field.zones:
		if z.kind==kind and z.id==id:return z
	return {}
func tap(kind:String,id:Variant)->void:
	var z:=zone(kind,id)
	var p:Vector2=z.rect.get_center()
	field.press(p,7);field.release(p,7)
func drag(kind:String,id:Variant,to:String,to_id:Variant)->void:
	var a:Vector2=zone(kind,id).rect.get_center()
	var b:Vector2=zone(to,to_id).rect.get_center()
	field.press(a,7);field.move(a.lerp(b,0.5),7);field.release(b,7)
func run()->void:
	# Sound contacts are triggered by the same animation timeline at every frame rate.
	for fps in [30,60,120]:
		var m:=Motion.new()
		var irons:=[{"phase":"empty"}]
		m.reset(irons)
		m.start("mix","mix")
		var count:=0
		var first:=-1.0
		for frame in range(fps):
			m.advance(1.0/fps,irons)
			var cues:=m.take_cues()
			if "mix" in cues:count+=1;first=float(frame+1)/fps
		check(count==1 and first>=float(Motion.DURATIONS.mix)*0.06 and first<=float(Motion.DURATIONS.mix)*0.06+1.0/fps+0.001,"single frame-independent mix contact "+str(fps))
	for kind in ["pour","slice","topping","spread","pack","clean","special"]:
		var m:=Motion.new()
		var irons:=[{"phase":"batter"}] if kind=="pour" else [{"phase":"empty"}]
		m.reset(irons)
		var key:String="pour:0" if kind=="pour" else "clean:0" if kind=="clean" else kind
		m.start(key,kind)
		var when:float=float(Motion.DURATIONS[kind])*float(Motion.CUES[kind][0])
		m.advance(when*0.9,irons)
		check(not kind in m.take_cues(),"no early "+kind+" contact")
		m.advance(when*0.12,irons)
		check(kind in m.take_cues(),"crossing actual "+kind+" contact")
		m.advance(2.0,irons)
		check(not kind in m.take_cues(),"no repeated "+kind+" contact")
	var m:=Motion.new()
	var irons:=[{"phase":"batter"},{"phase":"batter"}]
	m.reset(irons)
	m.start("pour:0","pour")
	m.start("pour:1","pour")
	m.advance(0.3,irons)
	check(m.take_cues().count("pour")==1,"simultaneous contacts deduplicated")
	m.start("topping:0:banana","topping")
	m.cancel_plate(0);m.advance(1.0,irons)
	check(not "topping" in m.take_cues(),"discard cancels delayed topping sound")
	m.start("pour:0","pour");irons[0].phase="ready"
	m.advance(0.3,irons)
	var cues:=m.take_cues()
	check(not "pour" in cues and "ready" in cues,"ready cancels stale pour and alerts once")
	m.advance(0.4,irons)
	check(not "ready" in m.take_cues(),"ready alert not repeated")
	m.reset([{"phase":"empty"}]);irons=[{"phase":"cooking"}]
	m.advance(0.01,irons)
	check(m.active("pour:0"),"automated pour starts its own visual track")
	m.advance(0.23,irons)
	check("pour" in m.take_cues(),"automatic pour also synchronized")
	m.advance(0.8,irons)
	check("lid_close" in m.take_cues(),"lid closes audibly at contact")
	irons[0].phase="ready";m.advance(0.4,irons)
	cues=m.take_cues()
	check("lid_open" in cues and "ready" in cues,"ready lid opens audibly")
	var f:=Flight.new()
	var key_a:=f.start("base",{"plate":0},Vector2(0,0),Vector2(100,0),0.4)
	var key_b:=f.start("base",{"plate":1},Vector2(50,0),Vector2(250,0),0.4)
	var key_s:=f.start("serve",{"base":true,"items":["banana"]},Vector2(50,50),Vector2(100,100),0.48)
	check(f.flights.size()==3 and key_a!=key_b and key_b!=key_s,"independent simultaneous two plates and service")
	f.advance(0.2)
	var pose:=Flight.pose(f.flights[key_a])
	check(pose.position.is_equal_approx(Vector2(50,-40)) and pose.shadow.x==50,"arched path and resting shadow")
	f.cancel_plate(0)
	check(not f.has_plate(0,"base") and f.has_plate(1,"base") and f.flights.has(key_s),"one plate cancellation leaves other flights")
	f.advance(0.22)
	check("plate_land" in f.take_cues() and f.flights.has(key_s),"land contact on remaining plate")
	f.advance(0.08)
	check("serve_land" in f.take_cues() and f.flights.is_empty(),"service land contact once")
	for i in range(30):f.start("serve",{},Vector2.ZERO,Vector2.ONE,0.5)
	check(f.flights.size()==Flight.MAX_FLIGHTS,"bounded transfer storage")
	f.clear();check(f.flights.is_empty() and f.take_cues().is_empty(),"reset clears all transfer audio")
	# Verify real project recordings, normalized duration and independent audio channels.
	var bank:=Bank.new();root.add_child(bank);bank.prepare()
	for kind in ["mix","pour","slice","bite"]:
		var clip:AudioStream=bank.sync_effects.get(kind)
		check(clip is AudioStreamWAV and clip.get_length()>0.12 and clip.get_length()<0.9 and clip.mix_rate==Bank.RATE,"bounded original soft foley "+kind)
	check(bank.cooking_player.stream is AudioStreamWAV and bank.cooking_player.stream.loop_mode==AudioStreamWAV.LOOP_FORWARD,"quiet seamless cooking WAV loop enabled")
	for kind in ["lid_open","lid_close","spread","pack","clean","special","plate_land","serve_land","topping"]:
		var clip:AudioStream=bank.sync_effects.get(kind)
		check(clip is AudioStreamWAV and clip.get_length()>0.1 and clip.get_length()<0.85,"short original contact "+kind)
	check(bank.kitchen_players.size()==Bank.MAX_KITCHEN_PLAYERS and bank.ready_player!=bank.warning_player and bank.bite_player!=bank.warning_player and bank.security_player!=bank.player and bank.security_player!=bank.warning_player and bank.effects.alarm.get_length()>0.9,"bounded channels and separate alarm")
	game=Model.new(71);game.start_day()
	game.state.engagement.sfx_volume=0
	bank.apply_preferences(game.state.engagement)
	check(bank.sfx_muted and not bank.music_muted,"effects volume independent from music")
	bank.suspend(true)
	check(bank.music_suspended and bank.voice_remaining==0.0,"suspend clears voices and effects")
	bank.queue_free()
	field=Field.new();root.add_child(field);field.size=Vector2(1800,840);field.configure(game);field.set_process(false)
	field.sound_requested.connect(func(key):audio.append(key))
	await redraw()
	tap("bowl",0)
	check(game.state.batter==1 and not "mix" in audio,"mix transaction precedes contact sound")
	field.observe(0.05)
	check(audio.count("mix")==1,"mix sound at actual movement")
	drag("bowl",0,"iron",0)
	check(game.state.irons[0].phase=="batter" and not "pour" in audio,"pour transaction not premature sound")
	field.observe(0.1);check(not "pour" in audio,"pour still approaching")
	field.observe(0.12);check(audio.count("pour")==1,"pour stream sound starts")
	tap("iron",0);check(not field.audible_cooking(),"no sizzle while lid is open for pour")
	field.observe(0.8);check(field.audible_cooking() and audio.count("lid_close")==1,"sizzle begins after lid closes")
	game.tick(10);game.tick(Model.ARRIVAL_SECONDS);field.observe(0.4);await redraw()
	check(audio.count("ready")==1 and audio.count("lid_open")==1,"one ready and physical lid event")
	check(not field.audible_cooking(),"stop sizzle when ready")
	var before:Dictionary=game.state.duplicate(true)
	check(field.drop_status(zone("iron",0),zone("plate",0))=="valid","ready iron preview valid")
	check(game.state==before,"drop preview does not mutate model")
	drag("iron",0,"plate",0)
	check(field.flight_motion.has_plate(0,"base") and game.state.plates[0].base and not "plate_land" in audio,"plating starts flight")
	field.observe(0.4);check(audio.count("plate_land")==1,"plate landing synced")
	await redraw()
	var order:Dictionary=game.state.orders[0]
	var recipe:Dictionary=game.recipe(order.recipe)
	if recipe.items.size()>1:
		check(field.drop_status(zone("plate",0),zone("order",int(order.id)))!="valid","plain waffle is never a full order")
	for id in recipe.items:
		drag("ingredient",id,"plate",0)
	field.observe(0.3)
	check(field.drop_status(zone("plate",0),zone("order",int(order.id)))=="valid","correct exact recipe preview green")
	var stock_before:Dictionary=game.state.stock.duplicate()
	var errors:=audio.count("error")
	drag("ingredient",recipe.items[0],"plate",0)
	check(game.state.stock==stock_before and audio.count("error")==errors+1,"duplicate drop invalid without stock loss")
	# Assisted release only operates in a small empty gap, not on a different explicit target.
	var explicit_zones:Array[Dictionary]=field.zones.duplicate()
	var source:=zone("plate",0)
	var actual:=zone("order",int(order.id))
	var r:Rect2=actual.rect
	field.zones.assign([actual])
	var near:=Vector2(r.get_center().x,r.end.y+8.0)
	check(field.assisted_target(source,near)==actual,"near miss snaps only to compatible target")
	check(field.assisted_target(source,Vector2(r.get_center().x,r.end.y+35.0)).is_empty(),"distant invalid drop not snapped")
	var blocker:Dictionary={"kind":"cash","id":0,"rect":Rect2(near-Vector2(5,5),Vector2(10,10))}
	field.zones.assign([actual,blocker])
	check(field.assisted_target(source,near)==blocker,"explicit other control never redirected")
	field.zones=explicit_zones
	var old_cash:int=game.state.gold
	drag("plate",0,"order",int(order.id))
	check(game.state.gold==old_cash and not game.state.plates[0].base and not "serve_land" in audio,"serve accepted once before visual landing")
	field.observe(0.5)
	check(audio.count("serve_land")==1 and audio.count("bite")==1,"landing and bite both synchronized")
	game.settle_payments(Model.PAYMENT_DELAY)
	var earned:int=game.state.gold
	check(earned>old_cash,"payment only after meal timer")
	field.observe(3.0)
	check(game.state.gold==earned and audio.count("bite")==1,"no double reward or bite")
	for dims in [Vector2(1800,840),Vector2(2100,840),Vector2(1380,1000)]:
		field.size=dims
		for quality in ["low","medium","high"]:
			game.state.engagement.quality=quality
			before=game.state.duplicate(true)
			await redraw()
			check(game.state==before,"draw effects maintain state "+str(dims)+" "+quality)
			check(field.styles.size()<=Field.MAX_STYLE_CACHE and field.topping_order_cache.size()<=Field.MAX_TOPPING_CACHE,"bounded drawing cache "+quality)
	check(field.shadow_units.size()<=2,"only two reusable shadow meshes")
	check(Field.QUALITY_INTERVAL.low>Field.QUALITY_INTERVAL.medium and Field.QUALITY_INTERVAL.medium>Field.QUALITY_INTERVAL.high,"quality draw ceilings ordered")
	field.free()
	print("PHASE8 POLISH RESULT: ",passed," passed, ",failed," failed")
	quit(1 if failed>0 else 0)

