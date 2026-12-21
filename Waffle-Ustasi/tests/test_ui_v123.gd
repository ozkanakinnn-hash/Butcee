extends SceneTree
const Scene=preload("res://scenes/counter.tscn")
const Model=preload("res://scripts/core/game_state.gd")
const Field=preload("res://scripts/ui/playfield.gd")
const ThemeKit=preload("res://scripts/ui/theme_v123.gd")
const Store=preload("res://scripts/core/save_store.gd")
var passed:=0
var failed:=0
func _initialize()->void:call_deferred("run")
func check(ok:bool,msg:String)->void:
	if ok:passed+=1;print("PASS: ",msg)
	else:failed+=1;printerr("FAIL: ",msg)
func run()->void:
	var g:=Model.new(123);g.state.day=100;g.state.gold=100000000
	for n in range(6):
		for u in g.catalog.upgrades:
			if not g.owned(u.id):g.buy(u.id,"gold")
	g.start_day("2026-12-21")
	var f:=Field.new();root.add_child(f);f.size=Vector2(1800,900);f.configure(g);f.set_process(false)
	await process_frame;await process_frame
	var tiles:=f.equipment_tiles()
	check(tiles.size()==6,"all six shelf machines installed")
	for i in range(tiles.size()):
		var r:Rect2=tiles[i].rect
		check(r.size.x>=150 and r.size.y>=150,"large machine "+str(tiles[i].id))
		check(r.position.x>1435 and r.end.x<=1790 and r.end.y<=692,"shelf does not obstruct cash/plate/security "+str(tiles[i].id))
		for j in range(i+1,tiles.size()):
			check(not r.intersects(tiles[j].rect),"nonoverlap "+str(tiles[i].id)+" : "+str(tiles[j].id))
	for mode in ["drink","sundae"]:
		f.station_picker=mode;f.queue_redraw();await process_frame;await process_frame
		var zones:Array=f.zones.filter(func(z):return z.kind=="station_flavor" and z.rect.position.x<1440)
		check(zones.size()==g.station_flavors(mode).size(),"all unlocked flavors visible "+mode)
		for z in zones:
			check(z.rect.size.x>=240 and z.rect.size.y>=100 and f.zone_at(z.rect.get_center()).id==z.id,"large unambiguous flavor target "+str(z.id))
		f.station_picker="";f.queue_redraw();await process_frame;await process_frame
	f.free()
	var scene:Control=Scene.instantiate()
	scene.store=Store.new("user://v123-ui-"+str(Time.get_ticks_usec())+".json")
	root.add_child(scene);scene.set_process(false)
	scene.game=g;scene.paused=true;scene.build()
	await process_frame;await process_frame
	var buttons:=scene.find_children("*","Button",true,false)
	for b in buttons:
		if b.custom_minimum_size.y>=124:
			check(b.get_theme_stylebox("normal") is StyleBoxTexture,"shared pause texture "+b.text)
	check(buttons.size()>=6,"pause controls present")
	scene.sound_bank.shutdown();scene.queue_free();await process_frame
	print("RESULT: ",passed," passed; ",failed," failed")
	quit(1 if failed else 0)
