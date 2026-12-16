extends SceneTree
const Scene=preload("res://scenes/counter.tscn")
const Model=preload("res://scripts/core/game_state.gd")
func _initialize()->void:call_deferred("run")
func shot(out:String,name:String)->bool:
	for i in range(5):await process_frame
	await RenderingServer.frame_post_draw
	var img:=root.get_texture().get_image()
	if img==null or img.is_empty() or img.get_size()!=Vector2i(1920,1080):return false
	if img.save_png(out.path_join(name+".png"))!=OK:return false
	print("CAPTURE: ",name," ",img.get_size()," / ",RenderingServer.get_video_adapter_name())
	return true
func run()->void:
	var args:=OS.get_cmdline_user_args()
	if args.size()!=1 or DisplayServer.get_name()=="headless":quit(2);return
	var out:=args[0];DirAccess.make_dir_recursive_absolute(out);root.size=Vector2i(1920,1080)
	var scene:=Scene.instantiate();root.add_child(scene);scene.set_process(false)
	var g:=Model.new(512);scene.game=g
	g.state.engagement.voice=false;g.state.engagement.music=false;g.state.engagement.sound=false
	scene.sound_bank.apply_preferences(g.state.engagement);scene.build()
	if not await shot(out,"Waffle-Ustasi-12-Arka-Oda"):quit(3);return
	g.start_day();scene.build();await process_frame;await process_frame
	var f:Control=scene.playfield;f.set_process(false);f.observe(0.1);f.queue_redraw()
	if not await shot(out,"Waffle-Ustasi-5-7-Usta-Tabak"):quit(4);return
	g.state.stock.milk_choc=0;g.begin_melt("milk_choc");g.tick(0.6);f.observe(0.6);f.queue_redraw()
	if not await shot(out,"Waffle-Ustasi-6-Cikolata-Kazani"):quit(5);return
	g.tick(1.0);g.take_plate(0);g.mix();g.pour(0);g.begin_cook(0);g.tick(g.cook_time());g.plate_base(0,0);g.tick(Model.ARRIVAL_SECONDS);f.observe(0.8)
	var order:Dictionary=g.state.orders[0]
	for id in g.recipe(order.recipe).items:g.add_topping(id,0)
	g.fold_plate(0);f.equipment_motion.start("pack:0","pack",{"plate":0});f.observe(0.65);f.queue_redraw()
	if not await shot(out,"Waffle-Ustasi-9-Katlama"):quit(6);return
	f.selected_plate=0;f.selected_order=int(order.id);f.serve();f.observe(0.6);f.queue_redraw()
	if not await shot(out,"Waffle-Ustasi-10-Memnuniyet"):quit(7);return
	g.tick(Model.PAYMENT_DELAY);f.observe(0.15);f.queue_redraw();scene.update_hud()
	if not await shot(out,"Waffle-Ustasi-10-Otomatik-Odeme"):quit(8);return
	g=Model.new(513);g.state.day=45;g.state.gold=1000000
	for n in range(4):
		for u in g.catalog.upgrades:g.buy(u.id,"gold")
	g.start_day();g.state.orders.clear();g.state.gold=1250
	for i in range(4):g.state.orders.append({"id":100+i,"recipe":"classic" if i%2==0 else "banana","patience":50.0-i*10,"max_patience":50.0,"portrait":i,"voice":["elder_f","adult_m","adult_f","young_m"][i]})
	g.state.plates[0]={"base":true,"items":["milk_choc","strawberry"],"kind":"waffle","packed":false,"folded":false,"placed":true}
	g.pack_plate(0);scene.game=g;scene.build();await process_frame;await process_frame
	f=scene.playfield;f.set_process(false);f.observe(1.0);f.queue_redraw()
	if not await shot(out,"Waffle-Ustasi-9-11-Tam-Tezgah"):quit(9);return
	scene.sound_bank.shutdown();scene.queue_free();await process_frame;quit(0)
