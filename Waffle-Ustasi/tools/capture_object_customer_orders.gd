extends SceneTree
const Scene=preload("res://scenes/counter.tscn")
const Model=preload("res://scripts/core/game_state.gd")
func _initialize()->void:call_deferred("run")
func shot(out:String,name:String)->bool:
	for i in range(5):await process_frame
	await RenderingServer.frame_post_draw
	var img:=root.get_texture().get_image()
	if img==null or img.is_empty():return false
	var ok:=img.save_png(out.path_join(name+".png"))==OK
	if ok:print("CAPTURE: ",name," ",img.get_size()," / ",RenderingServer.get_video_adapter_name())
	return ok
func run()->void:
	var args:=OS.get_cmdline_user_args()
	if args.size()!=1 or DisplayServer.get_name()=="headless":quit(2);return
	var out:=args[0]
	DirAccess.make_dir_recursive_absolute(out)
	root.size=Vector2i(1920,1080)
	var scene:=Scene.instantiate();root.add_child(scene);scene.set_process(false)
	scene.game=Model.new(234)
	var g=scene.game
	g.state.engagement.voice=false;g.state.engagement.music=false;g.state.engagement.sound=false
	scene.sound_bank.apply_preferences(g.state.engagement)
	g.start_day();g.mix();g.pour(0);g.begin_cook(0);g.tick(5.0)
	scene.paused=false;scene.build();await process_frame;await process_frame
	var f:Control=scene.playfield;f.set_process(false);f.observe(0.0);f.queue_redraw()
	if not await shot(out,"Waffle-Ustasi-Madde4-On-Hazirlik"):quit(3);return
	g.tick(5.0);g.plate_base(0,0);g.tick(Model.ARRIVAL_SECONDS*0.45)
	f.observe(Model.ARRIVAL_SECONDS*0.45);f.queue_redraw();scene.update_hud()
	if not await shot(out,"Waffle-Ustasi-Madde3-Musteri-Geliyor"):quit(4);return
	g.tick(Model.ARRIVAL_SECONDS);f.observe(Model.ARRIVAL_SECONDS)
	var oid:int=g.state.orders[0].id
	for id in g.recipe(g.state.orders[0].recipe).items:g.add_topping(id,0)
	f.queue_redraw();scene.update_hud()
	if not await shot(out,"Waffle-Ustasi-Madde4-Resimli-Siparis"):quit(5);return
	g.fold_plate(0)
	var source:Vector2=f.plate_rect(0).get_center()
	var target:Vector2=f.customer_layout()[oid].rect.get_center()
	f.press(source,7);f.move(source.lerp(target,0.5),7);f.release(target,7)
	if g.state.served!=1:printerr("FAIL: actual delivery");quit(6);return
	f.observe(0.65);f.queue_redraw()
	if not await shot(out,"Waffle-Ustasi-Madde3-Yeme"):quit(7);return
	g=Model.new(235);g.state.day=45;g.state.gold=100000
	for n in range(4):
		for u in g.catalog.upgrades:g.buy(u.id,"gold")
	g.start_day();g.state.orders.clear();g.state.gold=1250;g.state.tokens=5
	for i in range(4):g.state.orders.append({"id":100+i,"recipe":"classic" if i%2==0 else "banana","patience":50.0-i*11,"max_patience":50.0,"portrait":i,"voice":["elder_f","adult_m","adult_f","young_m"][i]})
	g.spawn_incident("thief")
	g.state.stock.strawberry=2;g.state.stock.banana=0;g.state.stock.milk_choc=3
	scene.game=g;scene.build();await process_frame;await process_frame
	f=scene.playfield;f.set_process(false);f.observe(1.0);f.queue_redraw()
	if not await shot(out,"Waffle-Ustasi-Madde234-Tezgah"):quit(8);return
	f.perform_tap({"kind":"incident","id":"alarm"});f.queue_redraw()
	if not await shot(out,"Waffle-Ustasi-Madde2-Alarm-Onayi"):quit(9);return
	scene.sound_bank.shutdown()
	var deadline:=Time.get_ticks_msec()+400
	while Time.get_ticks_msec()<deadline:await process_frame
	scene.queue_free();await process_frame;quit(0)
