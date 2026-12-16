extends SceneTree
const Scene=preload("res://scenes/counter.tscn")
const Model=preload("res://scripts/core/game_state.gd")
var scene:Control
var failed:=false
var out:String
func _initialize()->void:call_deferred("run")
func shot(name:String,res:Vector2i,english:bool)->void:
	root.size=res
	scene.game.state.language="en" if english else "tr"
	scene.build()
	for i in range(5):await process_frame
	await RenderingServer.frame_post_draw
	var im:=root.get_texture().get_image()
	if im==null or im.is_empty() or im.save_png(out.path_join(name+".png"))!=OK:
		failed=true;printerr("FAIL: render ",name)
	else:print("CAPTURE: ",name," ",im.get_size())
func run()->void:
	var args:=OS.get_cmdline_user_args()
	if args.size()!=1 or DisplayServer.get_name()=="headless":quit(2);return
	out=args[0];DirAccess.make_dir_recursive_absolute(out)
	scene=Scene.instantiate();root.add_child(scene);scene.set_process(false)
	scene.game=Model.new(892);scene.shop_tab="settings";scene.paused=false;scene.in_main_menu=false
	scene.game.state.engagement.voice=true
	scene.sound_bank.apply_preferences(scene.game.state.engagement)
	await shot("Waffle-Ustasi-A4-Ses-Ayarlari-16x9",Vector2i(1920,1080),false)
	await shot("Waffle-Ustasi-A4-Ses-Ayarlari-20x9",Vector2i(1600,720),true)
	await shot("Waffle-Ustasi-A4-Ses-Ayarlari-4x3",Vector2i(1440,1080),false)
	# Exercise real playback nodes under the virtual audio driver.
	var bank:Node=scene.sound_bank
	bank.set_service_music(true)
	bank.update_intensity(1.0,1.6)
	await create_timer(1.45).timeout
	if bank.music_mode!="rush" or not bank.music_player.playing or bank.music_fade_player.playing:
		failed=true;printerr("FAIL: actual rush crossfade")
	bank.play_persona_voice("regular","greeting",false,false)
	if not bank.voice_player.playing or bank.voice_remaining<=0.0:
		failed=true;printerr("FAIL: real TR clip playback")
	bank.play_persona_voice("quick","wrong",true,true)
	if not bank.voice_player.playing or bank.voice_priority!=2:
		failed=true;printerr("FAIL: urgent bilingual clip")
	bank.suspend(true)
	if bank.voice_player.playing or not bank.music_suspended:
		failed=true;printerr("FAIL: suspend cancels voice and pauses music")
	bank.suspend(false);bank.set_service_music(false)
	if not bank.start_theme_preview():
		failed=true;printerr("FAIL: theme song preview")
	await create_timer(.2).timeout
	if not bank.preview_player.playing:
		failed=true;printerr("FAIL: real song playback")
	bank.stop_theme_preview()
	if bank.preview_player.playing:
		failed=true;printerr("FAIL: theme stop")
	print("Playback-node checks completed (Dummy driver, no acoustic evaluation).")
	# AudioServer releases stream playback objects asynchronously. Allow
	# the mixer thread to process stop/detach before destroying the scene.
	bank.set_process(false)
	bank.shutdown()
	await create_timer(.8).timeout
	scene.queue_free()
	bank=null;scene=null
	for i in range(8):await process_frame
	await create_timer(.5).timeout
	quit(1 if failed else 0)
