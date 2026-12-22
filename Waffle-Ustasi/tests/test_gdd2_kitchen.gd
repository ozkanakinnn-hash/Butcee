extends SceneTree
const Model=preload("res://scripts/core/game_state.gd")
const Field=preload("res://scripts/ui/playfield.gd")
const Store=preload("res://scripts/core/save_store.gd")
var passed:=0
var failed:=0
func _initialize()->void:call_deferred("run")
func check(ok:bool,label:String)->void:
	if ok:passed+=1;print("PASS: ",label)
	else:failed+=1;printerr("FAIL: ",label)
func zone(f:Control,kind:String,id:Variant)->Vector2:
	for z in f.zones:
		if z.kind==kind and z.id==id:return z.rect.get_center()
	return Vector2(-200,-200)
func drag(f:Control,a:Vector2,b:Vector2)->void:
	f.press(a,7);f.move(a.lerp(b,0.5),7);f.release(b,7)
func run()->void:
	var g:=Model.new(42)
	g.start_day()
	var playable:Array=g.catalog.ingredients.filter(func(item):return item.group=="fruit").map(func(item):return item.id)
	check(playable.size()==8 and playable.all(func(id):return id in Field.RAW_FRUIT_IDS),"all 8 playable fruits have original atlas slots")
	for tex in [Field.RAW_FRUIT,Field.SLICED_FRUIT]:
		check(tex.get_size()==Vector2(1000,800) and _alpha_of(tex)!=Image.ALPHA_NONE,"transparent 5x4 fruit atlas")
	g.state.stock.strawberry=0;g.state.stock.banana=0
	check(not g.begin_fruit("milk_choc"),"non-fruit cannot enter board")
	check(g.begin_fruit("strawberry"),"whole fruit enters board")
	check(not g.begin_fruit("banana"),"one board cannot load two raw fruits")
	check(not g.transfer_fruit("strawberry"),"raw fruit cannot transfer")
	for n in range(g.slice_goal()):
		check(g.cut_fruit(),"cut "+str(n))
		check(g.state.stock.strawberry==0,"cut not stock "+str(n))
	check(g.fruit_ready() and not g.cut_fruit(),"ready cannot cut indefinitely")
	check(not g.transfer_fruit("banana"),"wrong bin cannot receive fruit")
	var store:=Store.new("user://gdd2-kitchen-test.json")
	check(store.save(g.state),"save sliced board")
	var restored:=store.load_state()
	check(restored.fruit_board.id=="strawberry" and restored.fruit_work.strawberry==g.slice_goal(),"save preserves ready board")
	g.state=restored
	check(g.transfer_fruit("strawberry") and g.state.stock.strawberry==1,"one portion transferred")
	check(not g.transfer_fruit("strawberry") and g.state.stock.strawberry==1,"duplicate transfer rejected")
	check(g.begin_fruit("banana") and g.cut_fruit() and g.clear_fruit() and g.state.stock.banana==0,"clear partial cuts creates nothing")
	g.state.erase("fruit_board")
	check(store.save(g.state) and store.load_state().fruit_board.id=="","historical schema 3 backfill")
	g.state=store.load_state()
	g.state.plates[0]={"base":true,"kind":"waffle","packed":false,"items":[]}
	var path:Array=[[-0.5,0.0],[0.0,0.6],[0.6,-0.2]]
	var stock:int=g.state.stock.milk_choc
	check(not g.add_topping("milk_choc",0,[[2,0],[0,0]]) and g.state.stock.milk_choc==stock,"invalid path rejected atomically")
	check(g.add_topping("milk_choc",0,path),"valid sauce path committed")
	check(g.state.stock.milk_choc==stock-1 and g.state.plates[0].sauce_paths.milk_choc==path,"path persisted and one portion consumed")
	check(not g.add_topping("milk_choc",0,path) and g.state.stock.milk_choc==stock-1,"repeated sauce cannot spend")
	check(store.save(g.state) and store.load_state().plates[0].sauce_paths.milk_choc==path,"JSON preserves actual path")
	g.state=store.load_state()
	g.state.plates[0]=g.empty_plate();g.state.plates[0].base=true
	var f=Field.new();root.add_child(f);f.size=Vector2(1800,900);f.configure(g);f.set_process(false)
	await process_frame;await process_frame
	var source:=zone(f,"ingredient","milk_choc")
	var plate:=zone(f,"plate",0)
	stock=g.state.stock.milk_choc
	f.press(source,7);f.move(plate+Vector2(-22,0),7);f.move(plate+Vector2(0,14),7)
	check(g.state.stock.milk_choc==stock and f.sauce_trace.size()>2 and Model.valid_sauce_path(f.sauce_trace),"live interpolated preview no expenditure")
	f.cancel(7)
	check(g.state.stock.milk_choc==stock and g.state.plates[0].items.is_empty() and f.sauce_trace.is_empty(),"cancel removes preview and no model mutation")
	f.press(source,7);f.move(plate+Vector2(-22,0),7);f.move(plate+Vector2(0,14),7);f.release(plate+Vector2(22,-6),7)
	var saved_path:Array=g.state.plates[0].sauce_paths.milk_choc
	var first:=Vector2(float(saved_path[0][0]),float(saved_path[0][1]))
	var last:=Vector2(float(saved_path[-1][0]),float(saved_path[-1][1]))
	check(g.state.stock.milk_choc==stock-1 and saved_path.size()>3 and Model.valid_sauce_path(saved_path) and first.is_equal_approx(Vector2(-22,0)/(Vector2(Field.FoodLook.SAUCE_RAD,Field.FoodLook.SAUCE_RAD*Field.FoodLook.SAUCE_ASPECT)*f.plate_diameter(0)/Field.FoodLook.FOOD_DIAMETER)) and last.is_equal_approx(Vector2(22,-6)/(Vector2(Field.FoodLook.SAUCE_RAD,Field.FoodLook.SAUCE_RAD*Field.FoodLook.SAUCE_ASPECT)*f.plate_diameter(0)/Field.FoodLook.FOOD_DIAMETER)),"real swipe retains its endpoints with interpolated samples and consumes once")
	g.state.stock.strawberry=0
	drag(f,zone(f,"ingredient","strawberry"),Vector2(139,743))
	check(g.board_id()=="strawberry","drag raw ingredient onto board")
	for n in range(g.slice_goal()):drag(f,Vector2(95,743),Vector2(195,743))
	check(g.fruit_ready() and g.state.stock.strawberry==0,"real board swipes produce slices")
	drag(f,Vector2(139,743),zone(f,"ingredient","banana"))
	check(g.fruit_ready() and g.state.stock.banana==0,"wrong visual bin rejected")
	drag(f,Vector2(139,743),zone(f,"ingredient","strawberry"))
	check(g.state.stock.strawberry==1 and g.board_id().is_empty(),"correct visual bin transfer")
	check(not g.can_pack_plate(0),"locked station rejected")
	g.state.upgrades.append("pack_station")
	f.queue_redraw();await process_frame;await process_frame
	var chef:=zone(f,"chef",0)
	f.press(chef,7);f.release(chef,7)
	f.queue_redraw();await process_frame;await process_frame
	var pack:=zone(f,"station","pack")
	f.press(pack,7);f.release(pack,7)
	check(g.state.plates[0].packed and f.equipment_motion.active("pack:0"),"drawer pack control packs and animates")
	check(not g.pack_plate(0),"cannot pack twice")
	f.free()
	for suffix in ["",".bak",".tmp"]:
		DirAccess.remove_absolute(ProjectSettings.globalize_path(store.path+suffix))
	print("GDD2 KITCHEN RESULT: ",passed," passed, ",failed," failed")
	quit(1 if failed>0 else 0)


# VRAM-compressed (ASTC/BPTC) imports must be decompressed before alpha inspection.
func _alpha_of(texture:Texture2D)->int:
	var img:=texture.get_image()
	if img.is_compressed():img.decompress()
	return img.detect_alpha()
