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
	var styles:Dictionary={}
	var rig_by_id:Dictionary={}
	var catalog_model:=Model.new(22)
	for profile in catalog_model.catalog.customers:rig_by_id[profile.id]=profile.voice
	var paths:Dictionary={}
	for id in Personas.definitions:
		for english in [false,true]:
			var language:="en" if english else "tr"
			var entry:Dictionary=bank.stage4_index.profiles[id][language]
			var stream:AudioStream=load(entry.path)
			check(stream is AudioStreamOggVorbis and stream.get_length()>4.0,"real voice bank "+id+" "+language)
			paths[entry.path]=true
			if not english:styles[str(entry.style)+"/"+str(entry.pitch)+"/"+str(entry.speed)]=true
			check(entry.voice_rig==rig_by_id[id] and str(entry.style).begins_with("f" if str(rig_by_id[id]).ends_with("_f") else "m"),"catalog-matched voice character "+id+"/"+language)
			var prev_end:=0.0
			for event in ["greeting","wait","wrong","happy","leave","return"]:
				var c:Dictionary=bank.persona_clip(id,event,english)
				check(c.text==Personas.line(id,event,english) and c.start>=prev_end-0.001 and c.duration>0.3 and c.start+c.duration<=stream.get_length()+0.01,"matching line and bounded audio "+id+"/"+language+"/"+event)
				prev_end=c.start+c.duration
	check(paths.size()==56 and styles.size()==28,"56 distinct files and 28 unique speech profiles")
	for mode in ["menu","service","rush"]:
		var track:AudioStream=bank.theme_tracks[mode]
		check(track is AudioStreamOggVorbis and track.loop and absf(track.get_length()-19.2)<0.02,"phase-aligned stereo loop "+mode)
	check(bank.theme_tracks.menu!=bank.theme_tracks.service and bank.theme_tracks.rush!=bank.theme_tracks.service,"distinct arrangement streams")
	var song:AudioStream=load("res://assets/audio/music/theme_song.ogg")
	check(song is AudioStreamOggVorbis and absf(song.get_length()-38.4)<0.02,"full original theme song")
	bank.set_service_music(true)
	check(bank.music_mode=="service","service starts correct mood")
	bank.update_intensity(.85,1.0);check(bank.music_mode=="service","no immediate rush on brief spike")
	bank.update_intensity(.5,.3);bank.update_intensity(.85,1.45)
	check(bank.music_mode=="service","rush hold resets after spike")
	bank.update_intensity(.85,.1);check(bank.music_mode=="rush","sustained demand triggers rush")
	bank.update_intensity(.35,2.9);check(bank.music_mode=="rush","calm requires hold")
	bank.update_intensity(.35,.15);check(bank.music_mode=="service","sustained calm restores service")
	bank.suspend(true);bank.update_intensity(1.0,5.0);check(bank.music_mode=="service","suspended audio ignores intensity")
	bank.suspend(false);bank.set_service_music(false)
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
	check(requested.size()==6 and requested[2]==["regular","wrong",true,true],"English voice requests follow persona and event")
	g.state.engagement.voice=false;field.set_customer_caption(actor,"happy")
	check(requested.size()==6 and actor.caption=="happy","mute does not hide captions or request voice")
	g.state.day=1;g.state.engagement.voice=true;actor.caption="";actor.caption_left=0.0
	field.set_customer_caption(actor,"greeting")
	check(actor.caption=="" and actor.caption_left==0.0 and requested.size()==7,"first-day image-only text rule preserved with optional voice")
	bank.shutdown()
	check(bank.music_player.stream==null and bank.music_fade_player.stream==null and bank.preview_player.stream==null,"shutdown frees all new audio streams")
	field.queue_free();bank.queue_free();await process_frame
	print("RESULT: ",passed," passed; ",failed," failed")
	quit(1 if failed else 0)
