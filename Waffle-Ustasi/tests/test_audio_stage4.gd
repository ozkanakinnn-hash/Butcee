extends SceneTree
const Bank=preload("res://scripts/ui/sound_bank.gd")
const Personas=preload("res://scripts/core/customer_personas.gd")
const Model=preload("res://scripts/core/game_state.gd")
const Field=preload("res://scripts/ui/playfield.gd")
var passed:=0
var failed:=0
var requested:Array=[]
func _initialize()->void:call_deferred("run")
func check(ok:bool,label:String)->void:
	if ok:passed+=1;print("PASS: ",label)
	else:failed+=1;printerr("FAIL: ",label)
func run()->void:
	var bank:=Bank.new();root.add_child(bank);bank.prepare()
	for mode in ["menu","service","rush"]:
		var track:AudioStream=bank.theme_tracks[mode]
		check(track is AudioStreamWAV and track.loop_mode!=AudioStreamWAV.LOOP_DISABLED and absf(track.get_length()-19.2)<0.02,"original instrumental loop "+mode)
	check(bank.theme_tracks.menu.data!=bank.theme_tracks.service.data and bank.theme_tracks.rush.data!=bank.theme_tracks.service.data,"distinct instrumental arrangements")
	check(bank.effects.mix.data!=bank.effects.pour.data,"distinct thick batter mixing and pouring")
	bank.set_service_music(true)
	check(bank.music_mode=="service","service starts correct mood")
	bank.update_intensity(.85,1.0);check(bank.music_mode=="service","no immediate rush on brief spike")
	bank.update_intensity(.5,.3);bank.update_intensity(.85,1.45)
	check(bank.music_mode=="service","rush hold resets after spike")
	bank.update_intensity(.85,.1);check(bank.music_mode=="rush","sustained demand triggers rush")
	bank.update_intensity(.35,2.9);check(bank.music_mode=="rush","calm requires hold")
	bank.update_intensity(.35,.15);check(bank.music_mode=="service","sustained calm restores service")
	bank.suspend(true);bank.update_intensity(1.0,5.0);check(bank.music_mode=="service","suspended audio ignores intensity")
	bank.suspend(false);bank.update_countdown(9.0,1.0)
	check(bank.music_player.pitch_scale>1.2,"last ten seconds accelerates music")
	bank.set_service_music(false)
	check(bank.music_mode=="menu","return to menu restores menu music")
	check(Bank.service_pressure(0,0,0)==0.0 and Bank.service_pressure(4,2,2)>.68,"pressure maps queue, urgency and grill")
	var g:=Model.new(615);g.state.day=2;g.start_day()
	g.state.engagement.voice=true
	bank.apply_preferences(g.state.engagement)
	check(bank.start_theme_preview() and bank.preview_player.stream!=null,"preview uses bundled full song")
	bank.stop_theme_preview();check(bank.preview_player.stream==null,"preview stop frees song")
	for key in ["sfx_volume","music_volume","voice_volume"]:
		g.state.engagement.sfx_volume=80;g.state.engagement.music_volume=50;g.state.engagement.voice_volume=85
		g.state.engagement[key]=0;bank.apply_preferences(g.state.engagement)
		check(bank.sfx_muted==(key=="sfx_volume") and bank.music_muted==(key=="music_volume") and bank.voice_muted==(key=="voice_volume"),"independent zero volume "+key)
	g.state.engagement.voice_volume=85
	g.state.language="en"
	var field:=Field.new();root.add_child(field);field.configure(g);field.set_process(false)
	field.persona_voice_requested.connect(func(id,event,urgent,english):requested.append([id,event,urgent,english]))
	var actor:Dictionary={"persona":"regular","caption":"","caption_left":0.0}
	for event in ["greeting","wait","wrong","happy","leave","return"]:field.set_customer_caption(actor,event)
	check(requested.is_empty() and actor.caption=="return" and not bank.voice_enabled,"spoken lines removed, written captions remain")
	g.state.engagement.voice=false;field.set_customer_caption(actor,"happy")
	check(requested.is_empty() and actor.caption=="happy","mute does not hide captions or request voice")
	g.state.day=1;g.state.engagement.voice=true;actor.caption="";actor.caption_left=0.0
	field.set_customer_caption(actor,"greeting")
	check(actor.caption=="" and actor.caption_left==0.0 and requested.is_empty(),"first-day image-only text rule preserved without speech")
	bank.shutdown()
	check(bank.music_player.stream==null and bank.music_fade_player.stream==null and bank.preview_player.stream==null,"shutdown frees all new audio streams")
	field.queue_free();bank.queue_free();await process_frame
	print("RESULT: ",passed," passed; ",failed," failed")
	quit(1 if failed else 0)

