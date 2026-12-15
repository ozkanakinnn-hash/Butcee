extends SceneTree
const Scene=preload("res://scenes/counter.tscn")
const Model=preload("res://scripts/core/game_state.gd")
func _initialize()->void:call_deferred("run")
func screenshot(out:String,name:String,dimensions:Vector2i)->bool:
	root.size=dimensions
	for i in range(5):await process_frame
	await RenderingServer.frame_post_draw
	var img:=root.get_texture().get_image()
	if img==null or img.is_empty() or img.get_size()!=dimensions:return false
	var ok:=img.save_png(out.path_join(name))==OK
	if ok:print("CAPTURE: ",name," ",dimensions," / ",RenderingServer.get_video_adapter_name())
	return ok
func run()->void:
	var args:=OS.get_cmdline_user_args()
	if args.size()!=1 or DisplayServer.get_name()=="headless":quit(2);return
	var out:=args[0]
	DirAccess.make_dir_recursive_absolute(out)
	root.size=Vector2i(1920,1080)
	var scene:=Scene.instantiate()
	root.add_child(scene);scene.set_process(false)
	scene.game=Model.new(20261215)
	var g=scene.game
	g.state.day=18
	g.state.gold=100000
	for id in ["kiwi","second_iron","second_plate","white_choc","blueberry"]:g.buy(id,"gold")
	g.start_day()
	g.state.time=120
	g.state.gold=1250;g.state.tokens=5
	g.state.engagement.voice=false;g.state.engagement.music=false;g.state.engagement.sound=false
	scene.sound_bank.apply_preferences(g.state.engagement)
	g.state.orders=[
		{"id":101,"recipe":"classic","patience":43.0,"max_patience":50.0,"portrait":0,"voice":"elder_f","kind":"","behavior":"regular"},
		{"id":102,"recipe":"banana","patience":30.0,"max_patience":50.0,"portrait":3,"voice":"young_m","kind":"","behavior":"regular"},
		{"id":103,"recipe":"party","patience":9.0,"max_patience":50.0,"portrait":2,"voice":"adult_f","kind":"","behavior":"regular"}]
	g.state.stock.milk_choc=3;g.state.stock.strawberry=2;g.state.stock.banana=0;g.state.stock.caramel=1;g.state.stock.sprinkles=3
	g.state.stock.kiwi=1;g.state.stock.blueberry=2;g.state.stock.white_choc=0
	if not g.begin_fruit("banana") or not g.cut_fruit():printerr("FAIL: cut fixture");quit(3);return
	g.state.plates[0]={"base":true,"items":["milk_choc","strawberry"],"kind":"waffle","packed":false}
	g.state.irons[0].phase="cooking";g.state.irons[0].elapsed=g.cook_time()*0.55
	if g.state.irons.size()>1:g.state.irons[1].phase="ready"
	scene.paused=false;scene.selected_order=101;scene.build()
	await process_frame;await process_frame
	scene.playfield.set_process(false);scene.playfield.observe(1.0);scene.playfield.queue_redraw()
	if not await screenshot(out,"Waffle-Ustasi-Madde1-Ilk-Dilim.png",Vector2i(1920,1080)):quit(4);return
	if not g.cut_fruit() or not g.cut_fruit() or not g.fruit_ready():printerr("FAIL: completed slices fixture");quit(5);return
	scene.playfield.queue_redraw()
	if not await screenshot(out,"Waffle-Ustasi-Madde1-Yazisiz-Tezgah.png",Vector2i(1920,1080)):quit(6);return
	if not g.transfer_fruit("banana"):printerr("FAIL: transfer fixture");quit(7);return
	scene.playfield.queue_redraw()
	if not await screenshot(out,"Waffle-Ustasi-Madde1-Aktarim.png",Vector2i(1600,720)):quit(8);return
	scene.sound_bank.shutdown()
	var deadline:=Time.get_ticks_msec()+350
	while Time.get_ticks_msec()<deadline:await process_frame
	scene.queue_free();await process_frame;quit(0)
