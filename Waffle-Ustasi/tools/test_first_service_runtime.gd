extends SceneTree
## Exercises the actual first-day touch-to-service path, including every rendered
## handoff/eat/payment frame, audio and the real save/reload transaction.
const Scene=preload("res://scenes/counter.tscn")
const Model=preload("res://scripts/core/game_state.gd")
const Store=preload("res://scripts/core/save_store.gd")
var scene:Control
var field:Control
var failures:=0
var cues:Array=[]
var frame_no:=0
func _initialize()->void:call_deferred("run")
func check(ok:bool,label:String)->void:
	print("CHECK ",ok," ",label," frame=",frame_no)
	if not ok:failures+=1
func frames(n:int)->void:
	for i in range(n):
		scene._process(0.05)
		frame_no+=1
		await process_frame
func center(kind:String,id:Variant)->Vector2:
	for z in field.zones:
		if z.kind==kind and z.id==id:return z.rect.get_center()
	check(false,"missing zone "+kind+" "+str(id))
	return Vector2(-100,-100)
func touch(p:Vector2,down:bool)->void:
	var event:=InputEventScreenTouch.new()
	event.index=0
	event.position=field.offset+p*field.field_scale
	event.pressed=down
	field._gui_input(event)
func tap(kind:String,id:Variant)->void:
	var p:=center(kind,id)
	touch(p,true)
	await frames(1)
	touch(p,false)
	await frames(4)
func drag(kind:String,id:Variant,dst:String,did:Variant)->void:
	var p:=center(kind,id)
	var q:=center(dst,did)
	touch(p,true)
	await frames(1)
	for i in range(1,9):
		var event:=InputEventScreenDrag.new()
		event.index=0
		event.position=field.offset+p.lerp(q,float(i)/8.0)*field.field_scale
		event.relative=(q-p)*field.field_scale/8.0
		field._gui_input(event)
		await frames(1)
	touch(q,false)
	await frames(4)
func run()->void:
	root.size=Vector2i(768,354)
	for sound in [true,false]:
		scene=Scene.instantiate()
		scene.store=Store.new("user://first-service-qa-"+str(sound)+".json")
		for suffix in ["",".bak",".tmp",".bak.tmp"]:
			var path:=ProjectSettings.globalize_path(scene.store.path+suffix)
			if FileAccess.file_exists(path):DirAccess.remove_absolute(path)
		root.add_child(scene)
		scene.set_process(false)
		var g=scene.game
		cues.clear()
		g.state.engagement.sound=sound
		g.state.engagement.music=sound
		g.state.engagement.quality="high" if sound else "low"
		check(g.start_day(),"start fresh day")
		scene.paused=false
		scene.sound_bank.apply_preferences(g.state.engagement)
		scene.build()
		field=scene.playfield
		field.sound_requested.connect(func(cue):cues.append(cue))
		await frames(5)
		for k in range(2):
			await tap("bowl",0)
			await drag("bowl",0,"iron",0)
			await tap("iron",0)
			check(g.state.irons[0].phase=="cooking","actual touch cooking")
			await frames(ceil(g.cook_time()/0.05)+5)
			await drag("iron",0,"plate",0)
			check(g.state.plates[0].base,"actual touch plated")
			var retry:=0
			while g.state.orders.is_empty() and retry<500:
				await frames(10)
				retry+=10
			check(not g.state.orders.is_empty(),"real customer spawned")
			if g.state.orders.is_empty():break
			await frames(20)
			var order:Dictionary=g.state.orders[0]
			var recipe:Dictionary=g.recipe(order.recipe)
			for ingredient in recipe.items:
				await drag("ingredient",ingredient,"plate",0)
			check(g.state.plates[0].items.size()==recipe.items.size(),"exact ingredients")
			var previous:int=g.state.gold
			await drag("plate",0,"order",int(order.id))
			print("SERVICE COMMITTED sound=",sound," recipe=",recipe.id," order=",order.id)
			check(g.state.served==k+1,"served exactly once")
			check(not g.state.meal_payments.is_empty(),"payment pending")
			var saved:Dictionary=scene.store.load_state()
			check(not saved.is_empty() and int(saved.served)==k+1 and not saved.meal_payments.is_empty(),"pending payment saved")
			await frames(100)
			check(cues.count("cash")==k+1 and cues.count("bite")==k+1,"one cash and one bite per service")
			check(g.state.gold>previous and g.state.meal_payments.is_empty(),"payment credited once")
			check(field.departures.is_empty(),"departure animation finished")
			saved=scene.store.load_state()
			check(not saved.is_empty() and int(saved.gold)==g.state.gold and saved.meal_payments.is_empty(),"paid state automatically saved and reloaded")
		scene.queue_free()
		await process_frame
	print("RESULT failures=",failures," cues=",cues)
	quit(1 if failures else 0)
