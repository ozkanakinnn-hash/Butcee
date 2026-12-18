extends SceneTree
const G=preload("res://scripts/core/game_state.gd")
const F=preload("res://scripts/ui/playfield.gd")
const S=preload("res://scripts/core/save_store.gd")
var passed:=0
var failed:=0
func check(ok:bool,label:String)->void:
	if ok:passed+=1;print("PASS: ",label)
	else:failed+=1;printerr("FAIL: ",label)
func _initialize()->void:call_deferred("run")
func touch(f:Control,index:int,p:Vector2,pressed:bool)->void:
	var e:=InputEventScreenTouch.new();e.index=index;e.pressed=pressed
	e.position=f.get_global_transform_with_canvas()*(p*f.field_scale+f.offset)
	f._input(e)
func drag(f:Control,index:int,p:Vector2)->void:
	var e:=InputEventScreenDrag.new();e.index=index
	e.position=f.get_global_transform_with_canvas()*(p*f.field_scale+f.offset)
	f._input(e)
func run()->void:
	var g:=G.new(111);g.state.day=12;g.state.gold=100000
	g.buy("second_iron","gold");g.buy("second_plate","gold")
	g.start_day();g.state.orders=[];g.state.spawn_in=999
	check(g.stock_cap()==4 and g.state.stock.milk_choc==4,"four full stock portions")
	check(g.state.time==180,"day 12 is three minutes")
	g.state.plates[0].base=true;g.state.plates[1].base=true
	var f:=F.new();root.add_child(f);f.size=Vector2(1800,900);f.configure(g);f.set_process(false)
	await process_frame;await process_frame
	var ch:Dictionary=f.zones.filter(func(z):return z.kind=="ingredient" and z.id=="milk_choc")[0]
	var fruit:Dictionary=f.zones.filter(func(z):return z.kind=="ingredient" and z.id=="strawberry")[0]
	touch(f,0,ch.rect.get_center(),true);touch(f,1,fruit.rect.get_center(),true)
	check(f.has_gesture(0) and f.has_gesture(1),"native screen touches captured simultaneously")
	drag(f,0,f.plate_rect(0).get_center());drag(f,1,f.plate_rect(1).get_center())
	touch(f,1,f.plate_rect(1).get_center(),false);touch(f,0,f.plate_rect(0).get_center(),false)
	check(g.state.plates[0].items==["milk_choc"] and g.state.plates[1].items==["strawberry"],"out-of-order touch release preserves independent targets")
	check(g.state.stock.milk_choc==3 and g.state.stock.strawberry==3,"both consumptions exactly once")
	g.state.stock.banana=0;g.begin_fruit("banana")
	f.zones=[{"kind":"knife","id":0,"rect":Rect2(45,683,248,130)}]
	touch(f,2,Vector2(95,743),true)
	for x in [185,95,185]:drag(f,2,Vector2(x,743))
	touch(f,2,Vector2(185,743),false)
	check(g.fruit_ready() and g.transfer_fruit("banana") and g.state.stock.banana==1,"three swept knife strokes slice fruit")
	g.state.incident={};g.spawn_incident("thief");var gold:int=g.state.gold
	check(not g.incident_action("alarm"),"unowned alarm unavailable")
	for i in range(3):g.incident_action("shoo")
	check(g.state.incident.is_empty() and g.state.gold==gold,"three taps, no theft or fee")
	g.state.upgrades.append("alarm_discount");g.spawn_incident("thief");g.tick(1.1)
	check(g.state.incident.is_empty() and g.state.gold==gold and g.automation_events.any(func(e):return e.kind=="alarm"),"purchased alarm auto-dismisses and sounds")
	g.spawn_incident("help");check(g.donate_plate(0) and not g.state.plates[0].base and g.state.incident.is_empty(),"donate real waffle, not a fake cash sale")
	g.state.day=70;g.state.phase="shop";g.state.gold=1000000;g.buy("large_bins","gold");g.start_day()
	check(g.stock_cap()==8 and g.state.time==300,"expanded bins and 5-minute late game")
	var store:=S.new("user://v105-test-"+str(Time.get_ticks_usec())+".json")
	check(store.save(g.state) and store.load_state().get("time",0)==300 and store.load_state().stock.milk_choc==8,"long day and eight-unit stock persist")
	for suffix in ["",".bak",".tmp"]:DirAccess.remove_absolute(ProjectSettings.globalize_path(store.path+suffix))
	f.queue_free();await process_frame
	print("PLAYABILITY RESULT: ",passed," passed, ",failed," failed")
	quit(0 if failed==0 else 1)
