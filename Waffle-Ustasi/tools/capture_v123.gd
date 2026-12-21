extends SceneTree
const Scene=preload("res://scenes/counter.tscn")
const Model=preload("res://scripts/core/game_state.gd")
const Store=preload("res://scripts/core/save_store.gd")
var scene:Control
var out:String
func _initialize()->void:call_deferred("run")
func capture(name:String)->bool:
	for n in range(8):await process_frame
	await RenderingServer.frame_post_draw
	var img:=root.get_texture().get_image()
	if img==null or img.is_empty():return false
	var ok:=img.save_png(out.path_join(name))==OK
	print("CAPTURE: ",name," ",img.get_size())
	return ok
func run()->void:
	var args:=OS.get_cmdline_user_args()
	if args.size()<1 or DisplayServer.get_name()=="headless":quit(2);return
	out=args[0];DirAccess.make_dir_recursive_absolute(out)
	root.size=Vector2i(1600,720)
	scene=Scene.instantiate();scene.store=Store.new("user://v123-visual-"+str(Time.get_ticks_usec())+".json")
	root.add_child(scene);scene.set_process(false)
	scene.game=Model.new(123);scene.game.state.language="tr"
	scene.game.state.day=15;scene.game.state.gold=4825;scene.game.state.tokens=20000
	scene.game.state.engagement.music=false;scene.game.state.engagement.sound=false
	scene.shop_tab="home";scene.paused=false;scene.build()
	if not await capture("Waffle-Ustasi-Yeni-Ana-Menu.png"):quit(3);return
	scene.shop_tab="rewards";scene.build()
	if not await capture("Waffle-Ustasi-Oduller.png"):quit(3);return
	scene.shop_tab="upgrades";scene.shop_filter="machines";scene.build()
	if not await capture("Waffle-Ustasi-Gelistirmeler-v123.png"):quit(3);return
	scene.game.state.day=100;scene.game.state.gold=100000000
	for n in range(6):
		for u in scene.game.catalog.upgrades:
			if not scene.game.owned(u.id):scene.game.buy(u.id,"gold")
	scene.game.start_day("2026-12-21")
	scene.game.state.plates[0]={"base":true,"items":["milk_choc","strawberry","banana","sprinkles"],"kind":"waffle","packed":false,"placed":true,"folded":false}
	scene.game.state.spawn_in=99999;scene.game.state.incident_in=99999
	for n in range(3):scene.game._spawn()
	for order in scene.game.state.orders:order.arrival=0.0
	scene.build()
	await process_frame;await process_frame
	scene.playfield.set_process(false);scene.playfield.observe(1.0);scene.playfield.queue_redraw()
	if not await capture("Waffle-Ustasi-Makineler-v123.png"):quit(3);return
	scene.paused=true;scene.build()
	if not await capture("Waffle-Ustasi-Duraklatma-v123.png"):quit(3);return
	scene.sound_bank.shutdown()
	var end:=Time.get_ticks_msec()+600
	while Time.get_ticks_msec()<end:await process_frame
	scene.queue_free()
	for n in range(12):await process_frame
	quit(0)

