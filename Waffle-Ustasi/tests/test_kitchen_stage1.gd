extends SceneTree
const Model=preload("res://scripts/core/game_state.gd")
const Field=preload("res://scripts/ui/playfield.gd")
const Feel=preload("res://scripts/ui/kitchen_feel.gd")
const Flight=preload("res://scripts/ui/flight_motion.gd")
var passed:=0
var failed:=0
func _initialize()->void:call_deferred("run")
func check(ok:bool,label:String)->void:
	if ok:passed+=1;print("PASS: ",label)
	else:failed+=1;printerr("FAIL: ",label)
func zone(f:Control,k:String,id:Variant)->Vector2:
	for z in f.zones:
		if z.kind==k and z.id==id:return z.rect.get_center()
	return Vector2(-999,-999)
func redraw(f:Control)->void:
	f.queue_redraw();await process_frame;await process_frame
func touch(f:Control,id:int,point:Vector2,pressed:bool,canceled:bool=false)->void:
	var ev:=InputEventScreenTouch.new()
	ev.index=id;ev.position=point*f.field_scale+f.offset;ev.pressed=pressed;ev.canceled=canceled
	f._gui_input(ev)
func motion(f:Control,id:int,point:Vector2)->void:
	var ev:=InputEventScreenDrag.new()
	ev.index=id;ev.position=point*f.field_scale+f.offset
	f._gui_input(ev)
func tap(f:Control,k:String,id:Variant)->void:
	var p:=zone(f,k,id);touch(f,4,p,true);touch(f,4,p,false)
func run()->void:
	var center:=Feel.BOWL_CENTER
	check(Feel.stir_step(center,center+Vector2(0,50))==0,"straight crossing center is not circular stirring")
	check(Feel.stir_step(center+Vector2(45,0),center+Vector2(0,45))>1.5,"quarter-turn tracked from real touch position")
	check(Feel.stir_step(center+Vector2(45,0),center+Vector2(100,0))==0,"outside-vessel motion ignored")
	var source:=Vector2(122,520);var target:=Vector2(321,540)
	var previous_fill:=0.0
	var valid:=true
	for n in range(101):
		var u:=float(n)/100.0;var pose:=Feel.pour_pose(source,target,u)
		valid=valid and pose.fill>=previous_fill and pose.fill>=0 and pose.fill<=1 and pose.front>=pose.tail
		previous_fill=pose.fill
	check(valid and previous_fill==1.0,"pour progresses monotonically and stream drains after front")
	var mid:=Feel.pour_pose(source,target,0.5)
	check(mid.lip.distance_to(target)>20 and mid.tilt<0 and mid.front>mid.tail,"tilted ladle and connected fluid during pour")
	check(Feel.stream_point(mid.lip,target,0.0,0.5)==mid.lip and Feel.stream_point(mid.lip,target,1.0,0.5).is_equal_approx(target),"stream begins at tip and ends on hot plate")
	var trace:Array=[]
	Feel.append_sauce(trace,Vector2(-0.9,0));Feel.append_sauce(trace,Vector2(0.9,0))
	check(trace.size()>15 and Model.valid_sauce_path(trace),"sampled low-FPS touch path stays continuous inside waffle")
	for n in range(200):Feel.append_sauce(trace,Vector2(cos(n),sin(n))*0.95)
	check(trace.size()==64 and Model.valid_sauce_path(trace),"sauce sample buffer bounded, JSON safe")
	Feel.append_sauce(trace,Vector2(5,5))
	check(trace.size()==64,"out-of-waffle samples rejected")
	check(not Feel.fold_pose(0.0).front and Feel.fold_pose(1.0).front and Feel.fold_pose(0.5).height<0.02,"fold hinges through edge-on position")
	var flights:=Flight.new()
	var a:=flights.start("return_ingredient",{"id":"banana"},Vector2.ZERO,Vector2(90,0),0.32)
	var b:=flights.start("return_ingredient",{"id":"strawberry"},Vector2.ZERO,Vector2(90,90),0.32)
	check(a!=b and flights.flights.size()==2,"two simultaneous return motions never overwrite each other")
	flights.advance(0.5);check(flights.flights.is_empty(),"return tracks expire")
	var handoff:={"kind":"serve","from":Vector2(100,440),"to":Vector2(100,340),"age":0.24,"duration":0.48}
	check(Flight.pose(handoff).position.y>340,"handoff does not overshoot hand anchor into face")
	handoff.age=0.48
	check(is_equal_approx(float(Flight.pose(handoff).scale),68.0/160.0),"flight lands at exact held serving size")
	var g:=Model.new(631);g.state.day=12;g.state.gold=5000
	g.buy("fast_cook","gold");g.buy("second_iron","gold");g.buy("second_plate","gold");g.start_day()
	g.state.stock.strawberry=0;g.begin_fruit("strawberry")
	var f:=Field.new();root.add_child(f);f.size=Vector2(1800,900);f.configure(g);f.set_process(false)
	await redraw(f)
	# Exercise actual InputEventScreenTouch/Drag ingress, including parked finger.
	touch(f,7,Vector2(122,510),true)
	touch(f,11,zone(f,"knife",0),true)
	motion(f,11,Vector2(94,743))
	motion(f,7,Vector2(159,540))
	check(f.gesture_for("bowl").pointer==7 and f.knife_gesture().pointer==11,"rendering sees both finger contexts")
	motion(f,11,Vector2(205,743));motion(f,7,Vector2(122,575))
	motion(f,11,Vector2(94,743));motion(f,7,Vector2(86,540));motion(f,7,Vector2(122,510))
	check(g.fruit_ready() and g.state.batter==1,"interleaved cutting and circular stirring both complete once")
	touch(f,11,Vector2(94,743),false);touch(f,7,Vector2(122,510),false)
	check(not f.has_gesture(7) and not f.has_gesture(11) and g.state.batter==1,"reverse release order preserves model and clears both captures")
	# Reverse primary/secondary ownership.
	var from:=zone(f,"bowl",0);var iron:=zone(f,"iron",0)
	touch(f,6,iron,true);touch(f,8,from,true);motion(f,8,iron)
	check(f.gesture_for("bowl").pointer==8,"secondary bowl visual follows secondary finger")
	touch(f,8,iron,false)
	check(g.state.batter==1 and g.state.irons[0].phase=="empty","locked iron blocks secondary pour")
	touch(f,6,iron,false,true)
	check(not f.has_gesture(6) and g.state.batter==1,"cancelled native touch cannot commit")
	touch(f,9,from,true);motion(f,9,iron);touch(f,9,iron,false)
	check(g.state.batter==0 and g.state.irons[0].phase=="batter","pour commits exactly once")
	tap(f,"iron",0);f.observe(0.32)
	check(g.state.irons[0].phase=="cooking" and f.equipment_motion.opening(0,"cooking")==1,"lid waits for flowing batter")
	g.tick(g.cook_time());f.observe(0.5);await redraw(f)
	check(g.state.irons[0].phase=="ready","golden waffle at original cooking time")
	tap(f,"iron",0);await redraw(f)
	var plate:=zone(f,"plate",0);var choc:=zone(f,"ingredient","milk_choc")
	var stock:int=g.state.stock.milk_choc
	touch(f,7,choc,true);motion(f,7,plate-Vector2(27,0));motion(f,7,plate+Vector2(27,0))
	check(f.sauce_trace.size()>8 and g.state.stock.milk_choc==stock,"visible continuous sauce is only preview until release")
	touch(f,7,plate+Vector2(27,0),false)
	check(g.state.stock.milk_choc==stock-1 and Model.valid_sauce_path(g.state.plates[0].sauce_paths.milk_choc),"sauce saved exactly once")
	touch(f,7,plate,true);touch(f,9,zone(f,"ingredient","banana"),true)
	motion(f,9,plate);touch(f,9,plate,false);touch(f,7,plate,false,true)
	check(not "banana" in g.state.plates[0].items,"locked plate rejects another finger's topping")
	# Resize invalidates captures; no phantom action after changed coordinates.
	touch(f,7,from,true);touch(f,9,zone(f,"iron",0),true)
	f.size=Vector2(2200,900);await redraw(f)
	check(not f.has_gesture(7) and not f.has_gesture(9),"resize cancels all native finger captures")
	var before:=g.state.duplicate(true)
	f.observe(0.8);await redraw(f)
	check(g.state==before,"animation advances and renders without modifying model")
	g.state.upgrades.append("pack_station")
	await redraw(f)
	f.selected_plate=0
	f.perform_tap({"kind":"chef","id":0});await redraw(f)
	f.pack_selected(zone(f,"station","pack"))
	check(g.state.plates[0].packed and f.packing_station_active(0),"station-bound packing owns foreground rendering")
	f.observe(0.95);await redraw(f)
	check(not f.packing_station_active(0) and g.state.plates[0].packed,"finished box returns to plate without duplicate")
	f.free()
	print("KITCHEN STAGE 1 RESULT: ",passed," passed, ",failed," failed")
	quit(1 if failed>0 else 0)

