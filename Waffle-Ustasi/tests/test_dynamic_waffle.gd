extends SceneTree
const Model=preload("res://scripts/core/game_state.gd")
const Food=preload("res://scripts/ui/food_look.gd")
const Field=preload("res://scripts/ui/playfield.gd")
var passed:=0
var failed:=0
func _initialize()->void:call_deferred("run")
func check(ok:bool,label:String)->void:
	if ok:passed+=1;print("PASS: ",label)
	else:failed+=1;printerr("FAIL: ",label)
func run()->void:
	check(_alpha_of(Field.CHOCOLATE_SPREAD)!=Image.ALPHA_NONE and _alpha_of(Field.CREAM_SPREAD)!=Image.ALPHA_NONE,"independent transparent spread sprites")
	check(Food.SURFACE_FRACTION>Food.SAUCE_FRACTION,"full spread extends beyond swipe capture region")
	check(Food.fruit_slot_count(0)==0,"plain waffle has no fruit slots")
	for types in range(1,21):
		var total:=Food.fruit_slot_count(types)
		var left:Dictionary={}
		var right:Dictionary={}
		for k in range(total):
			var p:=Food.surface_sample(k,total)
			check(Vector2(p.x,p.y/0.72).length()<=0.77,"piece center remains inside round top")
			if p.x<0:left[k%types]=true
			else:right[k%types]=true
		check(total>=types,"each selected fruit type represented")
		if types<=4:check(left.size()==types and right.size()==types,"every common fruit type distributed across both halves")
	var g:=Model.new(42);g.start_day()
	g.state.plates[0]={"base":true,"kind":"waffle","packed":false,"items":[],"placed":true,"folded":false}
	var stock:int=g.state.stock.milk_choc
	check(g.add_topping("milk_choc",0),"spread placed")
	check(g.state.stock.milk_choc==stock-1 and g.state.plates[0].items==["milk_choc"],"only requested spread, one stock consumed")
	check(g.add_topping("strawberry",0),"strawberry added")
	check(g.state.plates[0].items==["milk_choc","strawberry"],"no unselected fruit")
	check(g.add_topping("banana",0),"banana added separately")
	var before:Array=g.state.plates[0].items.duplicate()
	check(g.fold_plate(0) and g.state.plates[0].items==before,"finish retains all desired ingredients")
	var f:=Field.new();root.add_child(f);f.size=Vector2(1800,900);f.configure(g);f.set_process(false)
	f.queue_redraw();await process_frame;await process_frame
	check(g.state.plates[0].items==before,"render has no recipe side effects")
	f.queue_free();await process_frame
	print("DYNAMIC WAFFLE RESULT: ",passed," passed, ",failed," failed")
	quit(1 if failed else 0)

# VRAM-compressed (ASTC/BPTC) imports must be decompressed before alpha inspection.
func _alpha_of(texture:Texture2D)->int:
	var img:=texture.get_image()
	if img.is_compressed():img.decompress()
	return img.detect_alpha()
