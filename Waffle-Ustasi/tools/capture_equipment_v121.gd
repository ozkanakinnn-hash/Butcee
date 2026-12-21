extends SceneTree
const Scene=preload("res://scenes/counter.tscn")
const Model=preload("res://scripts/core/game_state.gd")
const Store=preload("res://scripts/core/save_store.gd")
func _initialize()->void:call_deferred("run")
func run()->void:
	var args:=OS.get_cmdline_user_args()
	if args.size()!=1 or DisplayServer.get_name()=="headless":quit(2);return
	var out:String=args[0]
	DirAccess.make_dir_recursive_absolute(out)
	root.size=Vector2i(1600,720)
	var scene:=Scene.instantiate()
	scene.store=Store.new("user://equipment-qa-"+str(Time.get_ticks_usec())+".json")
	root.add_child(scene);scene.set_process(false)
	for day in range(10,101,10):
		var g:=Model.new(121+day);g.state.day=day;g.state.gold=100000000
		for n in range(4):
			for u in g.catalog.upgrades:
				if int(u.day)<=day and not g.owned(u.id):g.buy(u.id,"gold")
		g.start_day("2026-12-21")
		g.state.gold=day*1250;g.state.tokens=day/2
		g.state.engagement.quality="high";g.state.engagement.voice=false;g.state.engagement.music=false;g.state.engagement.sound=false
		g.state.spawn_in=99999;g.state.incident_in=99999
		for i in range(mini(4,g.max_customers())):
			g._spawn()
		for o in g.state.orders:o.arrival=0.0
		g.state.irons[0].phase="ready";g.state.irons[0].elapsed=g.cook_time()
		g.state.plates[0]={"base":true,"items":["milk_choc","strawberry"],"kind":"waffle","packed":false,"placed":true}
		if g.owned("ice_station") and g.state.plates.size()>1:g.make_station_product("sundae",1,"vanilla_ice")
		scene.game=g;scene.paused=false;scene.selected_order=-1;scene.selected_plate=0;scene.build()
		await process_frame;await process_frame
		scene.playfield.set_process(false);scene.playfield.observe(1.0);scene.playfield.queue_redraw()
		for n in range(5):await process_frame
		await RenderingServer.frame_post_draw
		var img:=root.get_texture().get_image()
		if img==null or img.is_empty() or img.get_size()!=Vector2i(1600,720):printerr("FAIL: milestone render ",day);quit(3);return
		var name:="Waffle-Ustasi-Gun-%03d.png"%day
		if img.save_png(out.path_join(name))!=OK:quit(4);return
		print("CAPTURE: ",name," equipment ",g.catalog.upgrades.filter(func(u):return u.station!="material" and g.owned(u.id)).size())
	scene.sound_bank.shutdown()
	var drain_until:=Time.get_ticks_msec()+600
	while Time.get_ticks_msec()<drain_until:await process_frame
	scene.queue_free()
	for n in range(12):await process_frame
	quit(0)
