extends SceneTree
const Model=preload("res://scripts/core/game_state.gd")
const Store=preload("res://scripts/core/save_store.gd")
const E=preload("res://scripts/core/engagement.gd")
const Field=preload("res://scripts/ui/playfield.gd")
const Sound=preload("res://scripts/ui/sound_bank.gd")
var passed:=0
var failed:=0
var spoken:Array=[]
func check(ok:bool,name:String) -> void:
	if ok:
		passed+=1;print("PASS: ",name)
	else:
		failed+=1;printerr("FAIL: ",name)
func _initialize() -> void:
	call_deferred("run")
func run() -> void:
	var g:=Model.new(51)
	var store:=Store.new("user://quality-"+str(Time.get_ticks_usec())+".json")
	var old:Dictionary=g.state.duplicate(true)
	for key in ["voice","sfx_volume","music_volume","voice_volume","quality"]:old.engagement.erase(key)
	check(store.save(old),"save from v0.5.0")
	var restored:=store.load_state()
	check(not restored.engagement.voice and restored.engagement.quality=="high" and restored.gold==old.gold,"same-schema migration preserves wallet")
	var s:Dictionary=g.state
	s.engagement.quality="low";s.engagement.sfx_volume=0;s.engagement.voice_volume=60;s.engagement.voice=false
	check(store.save(s),"quality preferences saved")
	restored=store.load_state()
	check(restored.engagement.quality=="low" and restored.engagement.sfx_volume==0 and restored.engagement.voice_volume==60 and not restored.engagement.voice,"settings survive restart")
	var bad:Dictionary=s.engagement.duplicate(true);bad.music_volume=101
	check(not E.validate(bad),"invalid volume rejected")
	bad=s.engagement.duplicate(true);bad.quality="ultra"
	check(not E.validate(bad),"invalid graphic option rejected")
	var d:Dictionary=JSON.parse_string(FileAccess.get_file_as_string("res://data/dialogue.json"))
	var count:=0
	for category in d:
		for i in range(d[category].size()):
			var line:Dictionary=d[category][i]
			var path:="res://assets/audio/voice/%s_%d.ogg" % [category,i]
			var stream:AudioStream=load(path)
			check(stream!=null and stream.get_length()>0.3 and not line.tr.is_empty() and not line.en.is_empty(),"voice + subtitles "+category+" "+str(i))
			count+=1
	check(count==23 and d.size()==14,"complete Turkish dialogue bank")
	for key in ["cook","mix","pour","slice","bite"]:
		var stream:AudioStream=load("res://assets/audio/foley/"+key+".ogg")
		check(stream!=null and stream.get_length()>0.3,"recorded foley "+key)
	var music:=Sound.make_music()
	check(music.get_length()>18.0 and music.loop_mode==AudioStreamWAV.LOOP_FORWARD,"32-beat original music")
	var bank:=Sound.new();root.add_child(bank)
	bank.prepare()
	check(bank.effects.mix is AudioStreamWAV and bank.effects.bite is AudioStreamWAV and bank.effects.bite.data!=bank.effects.slice.data,"distinct soft batter and bite sounds used by sound bank")
	bank.apply_preferences(s.engagement)
	check(Engine.max_fps==30 and not bank.voice_enabled,"low quality and voice toggle applied")
	bank.set_cooking(true);bank.suspend(true)
	check(not bank.cooking_player.playing and bank.music_suspended,"cooking ambience suspended")
	bank.apply_settings(false,false)
	bank.queue_free()
	await process_frame
	await process_frame
	g.start_day("2026-12-15")
	s.engagement.voice=true
	g.state.orders=[{"id":42,"recipe":"classic","patience":50.0,"max_patience":50.0,"behavior":"vip","portrait":4}]
	var field:=Field.new();root.add_child(field);field.configure(g);field.set_process(false)
	field.voice_requested.connect(func(category,variant,urgent,english,profile):spoken.append([category,variant,urgent,english,profile]))
	field.observe(0.1)
	check(field.visuals.has(42) and spoken.is_empty(),"arrival visual without voice")
	field.observe(4.0);g.state.orders[0].patience=8.0;field.observe(0.1)
	check(field.visuals[42].impatient and spoken.is_empty(),"impatience triggers once")
	field.observe(4.0);field.observe(0.1)
	check(spoken.is_empty(),"no repeat impatience")
	field.visuals[42].served=true;g.state.orders.clear();field.observe(0.1)
	check(field.departures.size()==1 and field.departures[0].served,"served departure animation")
	field.observe(1.4)
	check(field.departures.is_empty(),"departures expire")
	g.state.incident={"kind":"thief","time":5.0,"max_time":5.0};field.observe(0.1)
	check(spoken.is_empty(),"security alert does not trigger speech")
	s.engagement.voice=false
	var before:=spoken.size()
	field.speak("happy",true)
	check(spoken.size()==before,"muted customer does not request voice")
	s.engagement.voice=true
	field.speak("happy",true)
	check(spoken.size()==before,"legacy voice setting cannot re-enable speech")
	field.report(true,"ok","iron0","pour")
	check(field.action_fx=="pour" and field.action_time>0.0,"successful pour triggers effect")
	field.free()
	for suffix in ["",".bak",".tmp"]:DirAccess.remove_absolute(ProjectSettings.globalize_path(store.path+suffix))
	print("QUALITY RESULT: %d passed, %d failed" % [passed,failed])
	quit(1 if failed else 0)

