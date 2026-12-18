extends SceneTree
## Real-engine preview of the actual counter.tscn. Run in a DISPLAY with an isolated
## XDG_DATA_HOME, never on a player's real saved data. This is a fixed QA fixture.
const Scene=preload("res://scenes/counter.tscn")
const Model=preload("res://scripts/core/game_state.gd")
const Motion=preload("res://scripts/ui/character_motion.gd")
func _initialize()->void:call_deferred("run")
func run()->void:
	var args:=OS.get_cmdline_user_args()
	if args.size()!=1:
		printerr("Usage: ... --script tools/capture_visual_v2.gd -- /absolute/output-directory");quit(2);return
	var out:=args[0]
	if not out.is_absolute_path() or DisplayServer.get_name()=="headless":
		printerr("Requires a real rendering display and an absolute output directory.");quit(2);return
	DirAccess.make_dir_recursive_absolute(out)
	root.size=Vector2i(1920,1080)
	var scene:=Scene.instantiate()
	root.add_child(scene)
	scene.set_process(false)
	scene.game=Model.new(20261215)
	scene.game.state.day=56
	scene.game.state.gold=10000000
	for n in range(3):
		for upgrade in scene.game.catalog.upgrades:
			if upgrade.id in ["fast_cook","second_iron","second_plate","shake_station","kiwi","blueberry","white_choc","mat_hazelnut"]:scene.game.buy(upgrade.id,"gold")
	scene.game.set_counter_menu(["strawberry","banana","kiwi","blueberry","milk_choc","white_choc","hazelnut","sprinkles"])
	scene.game.start_day()
	scene.game.state.gold=1250
	scene.game.state.tokens=5
	scene.game.state.time=150
	scene.game.state.cash_due=52
	scene.game.state.stock.strawberry=3;scene.game.state.stock.banana=2;scene.game.state.stock.milk_choc=1
	scene.game.state.engagement.quality="high"
	scene.game.state.engagement.active_event=""
	scene.game.state.engagement.voice=false
	scene.game.state.engagement.music=false
	scene.game.state.engagement.sound=false
	scene.sound_bank.apply_preferences(scene.game.state.engagement)
	scene.game.state.orders=[
		{"id":101,"recipe":"classic","patience":43.0,"max_patience":50.0,"portrait":0,"voice":"elder_f","kind":"","behavior":"regular"},
		{"id":102,"recipe":"white","patience":30.0,"max_patience":50.0,"portrait":3,"voice":"young_m","kind":"","behavior":"regular"},
		{"id":103,"recipe":"berry","patience":9.0,"max_patience":50.0,"portrait":2,"voice":"adult_f","kind":"","behavior":"regular"}]
	scene.game.state.plates[0]={"base":true,"items":["milk_choc","strawberry","banana","kiwi","blueberry","sprinkles","hazelnut"],"kind":"waffle","packed":false}
	scene.game.state.plates[1]={"base":true,"items":["white_choc","banana","hazelnut","milk_choc"],"kind":"waffle","packed":false}
	scene.game.state.irons[0].phase="cooking";scene.game.state.irons[0].elapsed=scene.game.cook_time()*0.55
	scene.game.state.irons[1].phase="ready"
	scene.paused=false
	scene.selected_order=101
	scene.build()
	await process_frame;await process_frame
	scene.playfield.set_process(false)
	scene.playfield.observe(1.0)
	scene.playfield.queue_redraw()
	if not await screenshot(out,"Waffle-Premium-Gelistirilmis-TR.png",Vector2i(1920,1080)):quit(3);return
	# Same actual viewport, different ingredient lists and no baked recipe art.
	var main_plate:Dictionary=scene.game.state.plates[0].duplicate(true)
	for fixture in [["Karamel",["caramel"]],["Cilek",["milk_choc","strawberry"]],["Muz",["white_choc","banana"]],["Karismis",main_plate.items]]:
		scene.game.state.plates[0].items=fixture[1].duplicate()
		scene.playfield.queue_redraw()
		if not await screenshot(out,"Waffle-Premium-"+str(fixture[0])+".png",Vector2i(1920,1080)):quit(7);return
	scene.game.state.plates[0]=main_plate
	scene.game.state.plates[0].folded=true
	scene.playfield.queue_redraw()
	if not await screenshot(out,"Waffle-Premium-Butun-Servis.png",Vector2i(1920,1080)):quit(7);return
	scene.game.state.plates[0].folded=false
	scene.playfield.equipment_motion.start("mix","mix")
	scene.playfield.queue_redraw()
	if not await screenshot(out,"Waffle-Premium-Hamur-Cirpma.png",Vector2i(1920,1080)):quit(7);return
	scene.playfield.equipment_motion.tracks.erase("mix")
	if OS.get_cmdline_user_args().size()==1:
		# A fourth guest enters while three are standing, plus a separate
		# security event. Capture both phone and tablet proportions.
		scene.game.state.orders.append({"id":104,"recipe":"classic","patience":28.0,"max_patience":50.0,"portrait":4,"voice":"young_f","kind":"","behavior":"regular","arrival":Model.ARRIVAL_SECONDS})
		scene.game.state.incident={"kind":"thief","time":8.0,"max_time":10.0}
		scene.playfield.observe(0.8)
		scene.playfield.queue_redraw()
		if not await screenshot(out,"Waffle-Premium-Genis-Telefon.png",Vector2i(1600,720)):quit(4);return
		scene.game.state.orders[3].arrival=0.0
		scene.playfield.observe(0.8)
		scene.playfield.queue_redraw()
		if not await screenshot(out,"Waffle-Premium-Tablet.png",Vector2i(1440,1080)):quit(5);return
	scene.game=Model.new(20261215);scene.game.state.language="tr"
	for key in ["sound","music","voice"]:scene.game.state.engagement[key]=false
	scene.game.start_day();scene.shop_tab="home";scene.paused=false;scene.in_main_menu=false;scene.build()
	scene.playfield.set_process(false)
	if not await screenshot(out,"Waffle-Premium-Ilk-Gun.png",Vector2i(1920,1080)):quit(6);return
	scene.game.mix();scene.game.pour(0);scene.game.begin_cook(0);scene.game.tick(scene.game.cook_time());scene.game.plate_base(0,0);scene.game.tick(Model.ARRIVAL_SECONDS)
	scene.playfield.observe(1.0);scene.playfield.queue_redraw()
	await process_frame;await process_frame
	for id in ["milk_choc","strawberry"]:
		for z in scene.playfield.zones:
			if z.kind=="ingredient" and z.id==id:
				var point:Vector2=z.rect.get_center()
				scene.playfield.press(point,7);scene.playfield.release(point,7);break
	scene.playfield.observe(1.0);scene.playfield.toast_time=0.0;scene.playfield.queue_redraw()
	if not await screenshot(out,"Waffle-Premium-Ilk-Gun-Cikolata.png",Vector2i(1920,1080)):quit(8);return
	scene.playfield.perform_tap({"kind":"chef","id":0})
	scene.playfield.toast_time=0.0;scene.playfield.queue_redraw()
	if not await screenshot(out,"Waffle-Premium-Usta.png",Vector2i(1920,1080)):quit(8);return
	scene.game.state.day=2;scene.update_hud()
	scene.game.state.incident={"kind":"help","time":23.0,"max_time":24.0}
	scene.playfield.chef_open=false;scene.playfield.chef_slide=0.0
	scene.playfield.observe(0.8);scene.playfield.queue_redraw()
	if not await screenshot(out,"Waffle-Premium-Yardim.png",Vector2i(1920,1080)):quit(8);return
	scene.game.state.day=3;scene.update_hud()
	scene.game.state.incident={"kind":"thief","time":20.0,"max_time":20.0,"taps":0}
	scene.playfield.observe(1.1);scene.playfield.queue_redraw()
	if not await screenshot(out,"Waffle-v106-Hirsiz.png",Vector2i(1536,708)):quit(8);return
	scene.game.state.incident={}
	scene.playfield.observe(1.1);scene.playfield.queue_redraw()
	if not await screenshot(out,"Waffle-v106-Kase-Sabit.png",Vector2i(1536,708)):quit(8);return
	scene.playfield.equipment_motion.start("mix","mix");scene.playfield.queue_redraw()
	if not await screenshot(out,"Waffle-v106-Kase-Cirpma.png",Vector2i(1536,708)):quit(8);return
	scene.status="";scene.game.state.phase="shop";scene.game.state.day=2;scene.shop_tab="upgrades";scene.shop_filter="machines";scene.build()
	if not await screenshot(out,"Waffle-v106-Magaza.png",Vector2i(1536,708)):quit(8);return
	scene.game.state.phase="shop";scene.shop_tab="home";scene.build()
	if not await screenshot(out,"Waffle-Premium-Ana-Menu.png",Vector2i(1920,1080)):quit(8);return
	scene.sound_bank.shutdown()
	var drain_until:=Time.get_ticks_msec()+350
	while Time.get_ticks_msec()<drain_until:await process_frame
	scene.queue_free()
	await process_frame
	quit(0)

func screenshot(out:String,name:String,dimensions:Vector2i)->bool:
	root.size=dimensions
	for i in range(5):await process_frame
	await RenderingServer.frame_post_draw
	var img:=root.get_texture().get_image()
	if img==null or img.is_empty() or img.get_size()!=dimensions:
		printerr("FAIL: viewport capture size expected ",dimensions," actual ",img.get_size() if img!=null else Vector2i.ZERO)
		return false
	if img.save_png(out.path_join(name))!=OK:
		printerr("FAIL: screenshot save ",name);return false
	print("CAPTURE: ",name," ",img.get_size()," / ",RenderingServer.get_video_adapter_name())
	return true

