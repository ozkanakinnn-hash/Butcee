extends SceneTree
const Model=preload("res://scripts/core/game_state.gd")
const Field=preload("res://scripts/ui/playfield.gd")
var passed:=0
var failed:=0
func _initialize()->void:call_deferred("run")
func check(ok:bool,label:String)->void:
	if ok:passed+=1;print("PASS: ",label)
	else:failed+=1;printerr("FAIL: ",label)
func redraw(f:Control)->void:
	f.queue_redraw();await process_frame;await process_frame
func zone(f:Control,kind:String,id:Variant)->Vector2:
	for z in f.zones:
		if z.kind==kind and z.id==id:return z.rect.get_center()
	return Vector2(-1000,-1000)
func tap(f:Control,kind:String,id:Variant)->void:
	var p:=zone(f,kind,id);f.press(p,7);f.release(p,7)
func run()->void:
	var g:=Model.new(42);g.start_day()
	g.mix();g.pour(0);g.begin_cook(0);g.tick(g.cook_time());g.plate_base(0,0)
	var f:=Field.new();root.add_child(f);f.size=Vector2(1800,900);f.configure(g);f.set_process(false)
	await redraw(f)
	check(f.zones.all(func(z):return z.kind not in ["melter","prep","fold","discard_plate"]),"no exposed extras or invisible hit zones")
	check(zone(f,"chef",0).x>=0 and zone(f,"chef_request","milk_choc").x<0,"chef starts closed")
	var stock:int=g.state.stock.milk_choc
	g.state.plates[0].folded=true
	tap(f,"ingredient","milk_choc")
	check(g.state.stock.milk_choc==stock-1 and g.state.plates[0].items==["milk_choc"] and not g.state.plates[0].folded,"stocked chocolate applies on old visually open waffle")
	tap(f,"ingredient","milk_choc")
	check(g.state.stock.milk_choc==stock-1 and not f.chef_open,"duplicate does not spend stock or open chef")
	g.discard_plate(0);g.state.plates[0].base=true;g.state.stock.milk_choc=0
	tap(f,"ingredient","milk_choc");await redraw(f)
	check(not f.chef_open and g.state.stock.milk_choc==g.stock_cap()-1 and g.state.plates[0].items==["milk_choc"],"empty tray refills instantly on tap and tops the waffle")
	g.state.stock.sprinkles=0
	tap(f,"chef",0);await redraw(f)
	check(f.chef_open and zone(f,"chef_request","sprinkles").x>=0 and zone(f,"chef_request","milk_choc").x>=0,"kitchen drawer lists sprinkles and chocolate")
	check(zone(f,"chef_request","strawberry").x<0,"fruit stays a cutting job, not a kitchen request")
	tap(f,"chef_request","sprinkles")
	check(g.state.stock.sprinkles==g.stock_cap() and g.state.melt.id=="","sprinkles fill to capacity with no wait")
	tap(f,"chef",0);await redraw(f)
	check(not f.chef_open and zone(f,"ingredient","milk_choc").x>=0,"side drawer closes and counter input restored")
	tap(f,"ingredient","strawberry")
	check(g.state.plates[0].items==["milk_choc","strawberry"],"independent topping and no unrequested fruit")
	f.free();await process_frame
	print("REFERENCE COUNTER RESULT: ",passed," passed, ",failed," failed")
	quit(0 if failed==0 else 1)
