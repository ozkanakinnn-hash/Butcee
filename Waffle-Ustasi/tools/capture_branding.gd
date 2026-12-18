extends SceneTree
const Scene=preload("res://scenes/counter.tscn")
const Intro=preload("res://scenes/studio_intro.tscn")
const Model=preload("res://scripts/core/game_state.gd")
var out:String
var failed:=false
func _initialize()->void:call_deferred("run")
func shot(name:String)->void:
	for i in range(6):await process_frame
	await RenderingServer.frame_post_draw
	var im:=root.get_texture().get_image()
	if im==null or im.is_empty() or im.save_png(out.path_join(name+".png"))!=OK:
		failed=true;printerr("FAIL: screenshot ",name)
	else:print("CAPTURE: ",name," ",im.get_size())
func run()->void:
	var args:=OS.get_cmdline_user_args()
	if args.size()!=1 or DisplayServer.get_name()=="headless":quit(2);return
	out=args[0];DirAccess.make_dir_recursive_absolute(out)
	root.size=Vector2i(1920,1080)
	var intro:=Intro.instantiate();intro.auto_advance=false;root.add_child(intro)
	await shot("Waffle-101-01-Akin-AI-Games")
	intro.queue_free()
	await process_frame
	var scene:=Scene.instantiate()
	root.add_child(scene);scene.set_process(false)
	for lang in ["tr","en"]:
		scene.game=Model.new(2026);scene.game.state.language=lang;scene.game.state.day=1
		for key in ["sound","music","voice"]:scene.game.state.engagement[key]=false
		scene.paused=false;scene.in_main_menu=false;scene.shop_tab="home"
		scene.build();await shot("Waffle-101-Dukkan-"+lang)
		scene.game.start_day("2026-03-01");scene.build()
		await shot("Waffle-101-Mutfak-"+lang)
	scene.sound_bank.shutdown()
	await create_timer(.5).timeout
	scene.queue_free()
	for i in range(8):await process_frame
	await create_timer(.5).timeout
	quit(1 if failed else 0)
