extends SceneTree
const Scene=preload("res://scenes/counter.tscn")
const Model=preload("res://scripts/core/game_state.gd")
const Poster=preload("res://scripts/ui/share_poster.gd")
const Expansion=preload("res://scripts/core/expansion.gd")
var scene:Control
var out:String
var failed:=false
func _initialize()->void:call_deferred("run")
func shot(name:String)->void:
	for i in range(6):await process_frame
	await RenderingServer.frame_post_draw
	var im:=root.get_texture().get_image()
	if im==null or im.is_empty() or im.save_png(out.path_join(name+".png"))!=OK:failed=true;printerr("FAIL: screenshot ",name)
	else:print("CAPTURE: ",name," ",im.get_size())
func setup(day:int,lang:String="tr")->void:
	scene.game=Model.new(2026+day);scene.game.state.day=day;scene.game.state.language=lang
	for key in ["sound","music","voice"]:scene.game.state.engagement[key]=false
	scene.paused=false;scene.in_main_menu=false
func poster(kind:String,data:Dictionary,title_:String)->void:
	var vp:=SubViewport.new();vp.size=Vector2i(1080,1080);vp.render_target_update_mode=SubViewport.UPDATE_ALWAYS;root.add_child(vp)
	var p:=Poster.new();vp.add_child(p);p.setup(scene.game,kind,data,title_)
	for i in range(4):await process_frame
	await RenderingServer.frame_post_draw
	if vp.get_texture().get_image().save_png(out.path_join("Waffle-Ustasi-Paylasim-"+kind+".png"))!=OK:failed=true
	vp.queue_free()
func run()->void:
	var args:=OS.get_cmdline_user_args()
	if args.size()!=1 or DisplayServer.get_name()=="headless":quit(2);return
	out=args[0];DirAccess.make_dir_recursive_absolute(out)
	root.size=Vector2i(1920,1080)
	scene=Scene.instantiate();root.add_child(scene);scene.set_process(false)
	setup(1);scene.shop_tab="home";scene.build();await shot("Waffle-Ustasi-01-Dukkan")
	scene.game.start_day("2026-03-01");scene.build();await shot("Waffle-Ustasi-02-Ilk-Gun")
	setup(101);scene.game.state.gold=8000
	for item in scene.game.catalog.upgrades:
		if int(item.day)<=101:scene.game.state.upgrades.append(item.id)
	scene.game.state.expansion.signature=Expansion.signature("İstanbul Rüyası",{"kind":"waffle","base":true,"items":["milk_choc","banana","strawberry","caramel"],"sauce_paths":{}},scene.game)
	scene.shop_tab="studio";scene.build();await shot("Waffle-Ustasi-03-Atolye")
	scene.shop_tab="settings";scene.game.state.language="ar";scene.build();await shot("Waffle-Ustasi-04-Arabic")
	scene.game.state.language="es";scene.build();await shot("Waffle-Ustasi-05-Espanol")
	scene.game.state.language="tr";scene.shop_tab="upgrades";scene.build();await shot("Waffle-Ustasi-06-Gelistirmeler")
	scene.start_extra_mode("relax")
	scene.game.mix();scene.game.pour(0);scene.game.begin_cook(0);scene.game.tick(12);scene.game.plate_base(0,0)
	for id in ["milk_choc","banana","strawberry","caramel"]:scene.game.add_topping(id,0)
	scene.update_hud();await shot("Waffle-Ustasi-07-Rahat-Mutfak")
	await poster("waffle",scene.game.state.plates[0],"İstanbul Rüyası")
	scene.finish_mode()
	await poster("growth",{},"Dükkânım büyüyor")
	await poster("score",{"day":101,"sales":320,"served":12,"satisfaction":96},"Meydan okuma") # QA display fixture
	scene.sound_bank.shutdown()
	await create_timer(.5).timeout
	scene.queue_free()
	for i in range(8):await process_frame
	await create_timer(.5).timeout
	quit(1 if failed else 0)
