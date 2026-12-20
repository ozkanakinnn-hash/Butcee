extends SceneTree
const Premium=preload("res://scripts/ui/premium_art.gd")
const Field=preload("res://scripts/ui/playfield.gd")
const Model=preload("res://scripts/core/game_state.gd")
var passed:=0
var failed:=0
func check(ok:bool,l:String)->void:
	if ok:passed+=1
	else:failed+=1;printerr("FAIL: ",l)
func _initialize()->void:call_deferred("run")
func run()->void:
	check(Premium.BACKDROP.get_width()>1500,"full-resolution painted background")
	for spec in [[Premium.TOOLS,Premium.TOOLS_REGIONS,12],[Premium.INGREDIENTS,Premium.INGREDIENTS_REGIONS,12],[Premium.CUSTOMERS,Premium.CUSTOMERS_REGIONS,6],[Premium.HUD,Premium.HUD_REGIONS,8],[Premium.EXPRESSIONS,Premium.EXPRESSIONS_REGIONS,12],[Premium.ICONS,Premium.ICONS_REGIONS,8]]:
		var texture:Texture2D=spec[0]
		check(_alpha_of(texture)!=Image.ALPHA_NONE,"independently rendered transparent atlas")
		check(spec[1].size()==spec[2],"atlas contains every intended object")
		for r in spec[1]:
			check(Rect2(Vector2.ZERO,texture.get_size()).encloses(r),"sprite region inside texture")
	var g:=Model.new(101)
	g.start_day()
	var f:=Field.new();root.add_child(f);f.size=Vector2(1800,900);f.configure(g);f.set_process(false)
	f.queue_redraw();await process_frame;await process_frame
	check(f.zones.filter(func(z):return z.kind=="ingredient").size()==g.active_menu().size(),"decorative empty reserved pans have no interaction")
	check(f.plate_diameter(0)>Field.FoodLook.FOOD_DIAMETER,"larger working waffle")
	for k in ["alarm","municipal"]:
		var target:Dictionary={}
		for z in f.zones:
			if z.kind=="incident" and z.id==k:target=z
		check(not target.is_empty() and target.rect.position.x>=1500 and f.zone_at(target.rect.get_center()).id==k,"right side real security control "+k)
	f.queue_free();await process_frame
	print("PREMIUM THEME RESULT: ",passed," passed, ",failed," failed")
	quit(1 if failed else 0)

# VRAM-compressed (ASTC/BPTC) imports must be decompressed before alpha inspection.
func _alpha_of(texture:Texture2D)->int:
	var img:=texture.get_image()
	if img.is_compressed():img.decompress()
	return img.detect_alpha()
