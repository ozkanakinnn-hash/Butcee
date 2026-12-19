extends SceneTree
## Fixed real-engine QA scenario: no APK, no player's save.
const Scene=preload("res://scenes/counter.tscn")
const Model=preload("res://scripts/core/game_state.gd")
var scene:Control
var field:Control
var frame_no:=0
var events:Array=[]
var failures:=0
func _initialize()->void:call_deferred("run")
func check(ok:bool,label:String)->void:
	print("CHECK ",ok," ",label," at ",float(frame_no)/20.0)
	if not ok:failures+=1
func mark(label:String)->void:print("CHAPTER ",float(frame_no)/20.0," ",label)
func frames(n:int)->void:
	for i in range(n):
		scene.game.tick(0.05)
		scene.update_hud()
		scene.sound_bank.set_cooking(field.audible_cooking())
		scene.sound_bank.update_countdown(float(scene.game.state.time),0.05)
		frame_no+=1
		await process_frame
func zone(kind:String,id:Variant)->Vector2:
	for z in field.zones:
		if z.kind==kind and z.id==id:return z.rect.get_center()
	printerr("ZONE MISSING ",kind," ",id)
	failures+=1
	return Vector2(-1,-1)
func drag(kind:String,id:Variant,dst:String,did:Variant)->void:
	var p:=zone(kind,id)
	var q:=zone(dst,did)
	if p.x<0 or q.x<0:return
	field.press(p,7)
	await frames(2)
	for n in range(1,15):
		field.move(p.lerp(q,float(n)/14.0),7)
		await frames(1)
	field.release(q,7)
	await frames(22)
func tap(kind:String,id:Variant,wait:int=9)->void:
	var p:=zone(kind,id)
	if p.x<0:return
	field.press(p,7)
	await frames(2)
	field.release(p,7)
	await frames(wait)
func order(id:int,recipe:String,portrait:int,kind:String="")->Dictionary:
	return {"id":id,"recipe":recipe,"patience":110.0,"max_patience":115.0,"portrait":portrait,"voice":["elder_f","adult_m","adult_f","young_m","young_f","elder_m"][posmod(portrait,6)],"kind":kind,"behavior":"regular","arrival":0.0}
func run()->void:
	root.size=Vector2i(1280,720)
	scene=Scene.instantiate();root.add_child(scene);scene.set_process(false)
	scene.game=Model.new(20261219)
	var g=scene.game
	g.state.day=100;g.state.gold=10000000;g.state.tokens=10000
	for n in range(7):
		for upgrade in g.catalog.upgrades:g.buy(upgrade.id,"gold")
	check(g.state.upgrades.size()==g.catalog.upgrades.size(),"all upgrades bought")
	g.set_counter_menu(["strawberry","banana","milk_choc","caramel","sprinkles","hazelnut","strawberry_shake","vanilla_ice"])
	g.start_day()
	g.state.gold=125000;g.state.tokens=80;g.state.time=300.0;g.state.day_duration=300.0
	g.state.spawn_in=9999.0;g.state.incident_in=9999.0
	g.state.engagement.quality="high";g.state.engagement.voice=false;g.state.engagement.music=true;g.state.engagement.sound=true
	g.state.engagement.active_event=""
	scene.sound_bank.apply_preferences(g.state.engagement)
	scene.sound_bank.set_service_music(true)
	g.state.orders=[order(101,"packed_classic",2),order(102,"recipe_strawberry_shake",3),order(103,"sundae_vanilla_ice",4),order(104,"classic",5,"nonpayer")]
	g.state.next_order=105
	g.state.irons[0].phase="cooking";g.state.irons[0].elapsed=g.cook_time()-1.2
	scene.paused=false;scene.selected_order=101
	scene.build();field=scene.playfield
	field.sound_requested.connect(func(key):events.append(key))
	await frames(42)
	check(field.endgame_layout() and g.state.plates[0].base,"cabinet and automatic tray")
	mark("SOS VE PAKET")
	await drag("ingredient","milk_choc","plate",0)
	await drag("ingredient","strawberry","plate",0)
	check(g.state.plates[0].items==["milk_choc","strawberry"],"waffle correct ingredients")
	await drag("plate",0,"station","pack")
	check(g.state.plates[0].packed,"pack real transaction")
	await drag("plate",0,"order",101)
	check(g.state.served==1,"packed customer served")
	mark("ICECEK")
	await tap("order",102)
	await drag("station","drink","plate",1)
	check(g.state.plates[1].kind=="drink" and g.state.plates[1].items==["strawberry_shake"],"shake consumed correct inputs")
	await drag("plate",1,"order",102)
	check(g.state.served==2,"shake served")
	mark("DONDURMA")
	await tap("order",103)
	await drag("station","sundae","plate",1)
	check(g.state.plates[1].kind=="sundae" and g.state.plates[1].items.has("vanilla_ice"),"sundae prepared")
	await drag("plate",1,"order",103)
	check(g.state.served==3,"sundae served")
	mark("ZABITA")
	await drag("ingredient","milk_choc","plate",0)
	await drag("ingredient","strawberry","plate",0)
	await drag("plate",0,"order",104)
	check(g.state.incident.get("kind","")=="payment","nonpayer refuses payment")
	await tap("incident","municipal")
	await tap("incident_confirm","municipal",30)
	check(g.state.incident.is_empty() and g.state.security_cost>0,"municipal confirmed, fee paid")
	mark("IKRAM")
	check(g.spawn_incident("help"),"help visitor spawned")
	await frames(15)
	if not g.state.plates[0].base:
		for i in range(g.state.irons.size()):
			if g.state.irons[i].phase=="ready":
				await drag("iron",i,"plate",0)
				break
	if g.state.plates[0].base:
		await drag("ingredient","caramel","plate",0)
		await drag("ingredient","banana","plate",0)
		await drag("plate",0,"help_actor",0)
	else:
		await tap("help_actor",0)
		await tap("incident_confirm","help")
	check(g.state.incident.is_empty(),"visitor receives donation")
	await frames(15)
	mark("OTOMATIK ALARM")
	var start_alarm:int=scene.sound_bank.alarm_play_count
	check(g.spawn_incident("thief"),"thief appears with alarm")
	await frames(57)
	check(g.state.incident.is_empty() and events.count("alarm")==1 and scene.sound_bank.alarm_play_count==start_alarm+1,"automatic alarm played exactly once")
	check(zone("station","drink").x>0 and zone("station","pack").x>0,"cabinet stays interactive during alarm")
	mark("ELLE KOVMA")
	# Explicit QA fixture for the pre-purchase variant, not a sale or real save.
	g.state.upgrades.erase("alarm_discount")
	check(g.spawn_incident("thief"),"thief without alarm")
	await frames(14)
	await tap("thief_actor",0,4);await tap("thief_actor",0,4);await tap("thief_actor",0,19)
	check(g.state.incident.is_empty(),"three real taps repel thief")
	await frames(20)
	print("RESULT failures=",failures," events=",events)
	scene.sound_bank.shutdown()
	quit(1 if failures else 0)
