extends SceneTree
## Exact game scene; no mockup or composited screenshot. Setup is QA-only.
const Scene=preload("res://scenes/counter.tscn")
const Model=preload("res://scripts/core/game_state.gd")
const Art=preload("res://scripts/ui/kitchen_art.gd")
const Atmos=preload("res://scripts/ui/shop_atmosphere.gd")
var scene:Control
var field:Control
var game:RefCounted
var out:String
var failed:=false
func _initialize()->void:call_deferred("run")
func check(ok:bool,label:String)->void:
	if not ok:failed=true;printerr("FAIL: ",label)
	else:print("PASS: ",label)
func shot(name:String)->void:
	scene.update_hud();field.queue_redraw()
	for i in range(4):await process_frame
	await RenderingServer.frame_post_draw
	var im:=root.get_texture().get_image()
	if im==null or im.is_empty() or im.get_size()!=Vector2i(1920,1080) or im.save_png(out.path_join(name+".png"))!=OK:
		failed=true;printerr("FAIL: screenshot ",name)
	else:print("CAPTURE: ",name," ",im.get_size())
func order(id:int,recipe:String,profile:String)->Dictionary:
	return {"id":id,"recipe":recipe,"patience":45.0,"max_patience":50.0,"portrait":id%6,"voice":profile,"kind":"","behavior":"regular"}
func update(seconds:float,count:int=1)->void:
	game.state.orders.clear()
	var advance:=maxf(0.0,seconds-Atmos.elapsed(game.state))
	if advance>0:game.tick(advance)
	for i in range(count):game.state.orders.append(order(901+i,["classic","banana","kiwi","classic"][i],["adult_f","elder_f","young_m","adult_m"][i]))
	field.clock=seconds;field.observe(0.8);field.toast_time=0.0
	field.queue_redraw();await process_frame;await process_frame
func setup(day:int,quality:String)->void:
	game=Model.new(762+day);game.state.day=day;game.state.gold=18000
	for id in ["fast_cook","second_iron","second_plate","kiwi","white_choc","blueberry","large_bins","pack_station"]:
		check(game.buy(id,"gold"),"capture equipment "+id)
	check(game.set_counter_menu(Art.BASE_IDS.duplicate()),"all eight ingredients in captured shop")
	game.start_day();game.state.orders.clear();game.state.spawn_in=99999;game.state.incident_in=99999
	game.state.engagement.voice=false;game.state.engagement.sound=false;game.state.engagement.music=false;game.state.engagement.quality=quality
	# Real cooking and topping actions to put a fresh finished waffle on the plate.
	check(game.mix() and game.pour(0) and game.begin_cook(0),"prepared batter")
	game.tick(game.cook_time())
	check(game.plate_base(0,0),"cooked waffle plated")
	for id in ["milk_choc","strawberry","banana","kiwi","blueberry","sprinkles"]:
		check(game.add_topping(id,0),"added "+id)
	game.state.stock.strawberry=2;game.state.stock.banana=4;game.state.stock.milk_choc=3;game.state.stock.caramel=0
	game.begin_fruit("strawberry");game.cut_fruit()
	scene.game=game;scene.paused=false;scene.sound_bank.apply_preferences(game.state.engagement);scene.build()
	await process_frame;await process_frame
	field=scene.playfield;field.set_process(false)
func run()->void:
	var args:=OS.get_cmdline_user_args()
	if args.size()!=1 or DisplayServer.get_name()=="headless":quit(2);return
	out=args[0];DirAccess.make_dir_recursive_absolute(out);root.size=Vector2i(1920,1080)
	scene=Scene.instantiate();root.add_child(scene);scene.set_process(false)
	await setup(35,"high")
	await update(8.0,1);check(field.atmosphere_profile.phase=="morning","morning profile")
	await shot("Waffle-Ustasi-A2-01-Sabah")
	await update(12.0,1)
	await shot("Waffle-Ustasi-A2-02-Vapur-Hareketi")
	await update(51.0,4);check(field.atmosphere_profile.phase=="afternoon","midday profile")
	await shot("Waffle-Ustasi-A2-03-Ogle-Tam-Tezgah")
	await update(101.0,2);check(field.atmosphere_profile.phase=="evening","evening profile")
	await shot("Waffle-Ustasi-A2-04-Aksam")
	await setup(37,"high");await update(50.0,2)
	check(field.atmosphere_profile.weather=="cloudy","cloudy profile")
	await shot("Waffle-Ustasi-A2-05-Bulutlu")
	await setup(39,"high");await update(48.0,1)
	check(field.atmosphere_profile.weather=="rain","rain profile")
	await shot("Waffle-Ustasi-A2-06-Yagmur")
	await update(105.0,2)
	await shot("Waffle-Ustasi-A2-07-Yagmurlu-Aksam")
	game.state.engagement.quality="low";field.queue_redraw()
	await shot("Waffle-Ustasi-A2-08-Dusuk-Grafik")
	scene.sound_bank.shutdown();scene.queue_free();await process_frame;quit(1 if failed else 0)
