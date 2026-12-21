extends SceneTree
const Art=preload("res://scripts/ui/kitchen_art.gd")
const Field=preload("res://scripts/ui/playfield.gd")
const Model=preload("res://scripts/core/game_state.gd")
var passed:=0
var failed:=0
func _initialize()->void:call_deferred("run")
func check(ok:bool,message:String)->void:
	if ok:
		passed+=1;print("PASS: ",message)
	else:
		failed+=1;printerr("FAIL: ",message)
func check_regions(texture:Texture2D,regions:Array,label:String)->void:
	var limits:=Rect2(Vector2.ZERO,texture.get_size())
	for idx in range(regions.size()):
		check(limits.encloses(regions[idx]),label+" region "+str(idx)+" within alpha atlas")
func run()->void:
	check(Art.BACKGROUND.get_size()==Vector2(1672,941),"approved original 16:9 backdrop")
	check(Art.WORKSTATION.get_size()==Vector2(1536,1024),"six physical props loaded")
	check(Art.WAFFLE_STATES.get_size()==Vector2(1254,1254),"waffle state atlas loaded")
	check_regions(Art.WORKSTATION,Art.PROP_REGIONS,"prop")
	check_regions(Art.WAFFLE_STATES,Art.FOOD_REGIONS,"food")
	var game:=Model.new(1129)
	game.state.day=100;game.state.gold=10000000
	for n in range(4):
		for item in game.catalog.upgrades:game.buy(item.id,"gold")
	check(game.set_counter_menu(Art.BASE_IDS.duplicate()),"all eight revised ingredients remain selectable")
	game.start_day()
	var field:=Field.new()
	root.add_child(field)
	field.configure(game)
	field.set_process(false)
	for dimensions in [Vector2(1800,900),Vector2(2160,900),Vector2(1400,900)]:
		field.size=dimensions
		for quality in ["low","medium","high"]:
			game.state.engagement.quality=quality
			game.state.irons[0].phase="ready"
			game.state.irons[1].phase="burnt"
			game.state.plates[0]={"base":true,"items":["milk_choc","strawberry"],"kind":"waffle","packed":false}
			field.queue_redraw()
			await process_frame;await process_frame
			var ids:=field.zones.filter(func(z):return z.kind=="ingredient").map(func(z):return z.id)
			check(ids.size()==Art.BASE_IDS.size() and ids.all(func(id):return id in Art.BASE_IDS),"all visible touch zones at "+str(dimensions)+" "+quality)
			var all_inside:=true
			for z in field.zones:
				all_inside=all_inside and Rect2(0,0,Field.W,Field.H).encloses(z.rect)
			check(all_inside,"all touch zones stay within logical viewport")
			var pack_zones:=field.zones.filter(func(z):return z.kind=="station" and z.id=="pack")
			var pack_ok:bool=pack_zones.size()==1 and pack_zones[0].rect.size.x>=145 and pack_zones[0].rect.size.y>=145 and field.zone_at(pack_zones[0].rect.get_center()).get("id")=="pack"
			check(field.zone_at(Vector2(120,745)).kind=="cut_board" and field.zone_at(Vector2(1310,480)).kind=="cash" and pack_ok,"board, relocated register and enlarged cabinet retain tap targets")
	# Changing the art does not restrict catalog expansion.
	game.state.phase="shop"
	check(game.set_counter_menu(["milk_choc","strawberry","banana","caramel","sprinkles","vanilla_shake","vanilla_ice","hazelnut"]),"other catalog flavors retain old-atlas fallback")
	game.start_day();field.queue_redraw()
	await process_frame;await process_frame
	check(field.zones.filter(func(z):return z.kind=="ingredient").size()==8,"alternate ingredients retain live touch zones")
	field.free()
	print("PHASE8 ART RESULT: ",passed," passed, ",failed," failed")
	quit(1 if failed>0 else 0)


