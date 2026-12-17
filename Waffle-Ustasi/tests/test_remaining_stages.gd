extends SceneTree
const Model=preload("res://scripts/core/game_state.gd")
const Expansion=preload("res://scripts/core/expansion.gd")
const Store=preload("res://scripts/core/save_store.gd")
const L10N=preload("res://scripts/core/locale.gd")
const Personas=preload("res://scripts/core/customer_personas.gd")
const Sound=preload("res://scripts/ui/sound_bank.gd")
const Scene=preload("res://scenes/counter.tscn")
const Share=preload("res://scripts/platform/share_export.gd")
var passed:=0
var failed:=0
func _initialize()->void:call_deferred("run")
func check(ok:bool,what:String)->void:
	if ok:passed+=1
	else:failed+=1;printerr("FAIL: ",what)
func run()->void:
	var g:=Model.new(101)
	var sig:=Expansion.signature("Çilekli Rüya",{"base":true,"kind":"waffle","items":["milk_choc","strawberry"],"sauce_paths":{"milk_choc":[[2,-2],[0.1,0.5]]}},g)
	check(not sig.is_empty() and sig.sauce_paths.milk_choc[0]==[1.0,-1.0],"bounded signature and drawing")
	check(Expansion.signature("X",{"base":true,"kind":"waffle","items":["bad"]},g).is_empty(),"reject unknown ingredients")
	check(Expansion.signature("X",{"base":true,"kind":"waffle","items":["strawberry","strawberry"]},g).is_empty(),"reject repeated ingredients")
	g.state.day=5;g.state.expansion.signature=sig
	check(g.eligible_recipes().any(func(r):return r.id=="signature"),"signature in career menu")
	var store:=Store.new("user://release-test.json")
	g.state.language="ar";check(store.save(g.state),"save global language and signature")
	var saved:=store.load_state()
	check(saved.get("language","")=="ar" and saved.get("expansion",{}).get("signature",{})==sig,"round trip signature name, recipe and design")
	g.state.expansion.signature={}
	var legacy:=g.state.duplicate(true);legacy.erase("expansion")
	check(store.save(legacy) and store.load_state().get("expansion",{}).has("collection"),"legacy save migrates")
	for suffix in ["",".tmp",".bak"]:DirAccess.remove_absolute(ProjectSettings.globalize_path(store.path+suffix))
	for i in [14,28,42,56,70,84,98]:
		check(not Expansion.festival_for(i,"").is_empty(),"festival "+str(i))
	check(Expansion.festival_for(13,"").is_empty(),"normal day")
	g.state.day=100;g.start_day("2026-03-01");g.tick(120);g.tick(1)
	while g.active():g.tick(1)
	check(g.state.expansion.mastery==1 and "master" in g.state.expansion.badges,"day 100 mastery")
	var report:=g.day_report()
	check(Expansion.record_challenge(g.state.expansion,"classic",report),"challenge first record")
	check(not Expansion.record_challenge(g.state.expansion,"classic",report),"same score not a new record")
	var scene:Control=Scene.instantiate();root.add_child(scene);scene.set_process(false)
	scene.game=Model.new(202);scene.game.state.day=101;scene.game.state.gold=1234
	scene.game.state.tokens=7;scene.shop_tab="studio";scene.paused=false;scene.build()
	var campaign:RefCounted=scene.game
	var snapshot:Dictionary=campaign.state.duplicate(true)
	scene.start_extra_mode("relax")
	check(scene.game!=campaign and scene.game.run_mode=="relax" and scene.game.state.orders.is_empty(),"relaxed kitchen independent")
	scene.game.mix();scene.game.pour(0);scene.game.begin_cook(0);scene.game.tick(200);scene.game.plate_base(0,0)
	scene.game.add_topping("strawberry",0)
	check(scene.game.state.time==120 and scene.game.state.plates[0].base and scene.game.state.plates[0].items.has("strawberry"),"real relaxed production without time limit")
	scene.finish_mode()
	check(scene.game==campaign and scene.game.state.day==snapshot.day and scene.game.state.gold==snapshot.gold and scene.game.state.tokens==snapshot.tokens,"relaxed mode does not alter campaign finances")
	for id in Expansion.CHALLENGES:
		scene.start_extra_mode(id)
		check(scene.game.run_mode=="challenge" and scene.game.state.day==Expansion.CHALLENGES[id].day and scene.game.state.gold==200 and scene.game.state.tokens==0,"fixed seed and independent wallet "+id)
		var first:Dictionary=scene.game.state.orders[0].duplicate(true) if not scene.game.state.orders.is_empty() else {}
		scene.game.state.gold=9999;scene.finish_mode()
		scene.start_extra_mode(id)
		check(scene.game.state.orders[0]==first if not scene.game.state.orders.is_empty() else first.is_empty(),"replay identical starting order "+id)
		scene.finish_mode()
		check(scene.game==campaign and scene.game.state.gold==1234 and scene.game.state.tokens==7,"no free gold from challenge "+id)
	var bank:Node=scene.sound_bank
	for lang in L10N.LANGS:
		check(not L10N.display_name(lang).is_empty(),"named locale "+lang)
		check(L10N.pick(lang,"Ana Menü","Main Menu")!="Main Menu" or lang=="en","translated menus "+lang)
		for id in Personas.definitions:
			for event in ["greeting","wait","wrong","happy","leave","return"]:
				# Clip keys are defined by the generated bank, including all six event types.
				var clip:Dictionary=bank.locale_clip(id,event,lang)
				if not clip.is_empty():
					check(ResourceLoader.exists(clip.path) and float(clip.duration)>0.0 and not Personas.localized_line(id,event,lang).is_empty(),"voice "+lang+" "+id+" "+event)
		var path:String="res://assets/audio/music/theme_song.ogg" if lang=="tr" else "res://assets/audio/music/global/"+lang+".ogg"
		check(ResourceLoader.exists(path),"theme "+lang)
		if ResourceLoader.exists(path):
			var song:AudioStream=load(path);check(song.get_length()>5.0,"song audio duration "+lang)
	# Every generated metadata entry is checked against its real OGG duration.
	var banks:int=0;var clips:int=0
	for id in Personas.global_voice_index.get("profiles",{}):
		for lang in Personas.global_voice_index.profiles[id]:
			var data:Dictionary=Personas.global_voice_index.profiles[id][lang]
			var a:AudioStream=load(data.path);banks+=1
			for event in data.clips:
				var clip:Dictionary=data.clips[event];clips+=1
				check(float(clip.start)>=0.0 and float(clip.duration)>0.0 and float(clip.start)+float(clip.duration)<=a.get_length()+0.08 and not str(clip.text).is_empty(),"bank slice "+id+" "+lang+" "+event)
	check(banks==140 and clips==840,"global audio coverage")
	check(L10N.rtl("ar") and not L10N.rtl("en") and L10N.strings.size()>=400,"RTL + translation coverage")
	var im:=Image.create_empty(16,16,false,Image.FORMAT_RGB8);im.fill(Color.BROWN)
	var path:=Share.save_png(im,"waffle")
	check(not path.is_empty() and FileAccess.file_exists(path),"local PNG output")
	if not path.is_empty():DirAccess.remove_absolute(ProjectSettings.globalize_path(path))
	scene.queue_free();await process_frame
	print("REMAINING STAGES RESULT: ",passed," passed, ",failed," failed")
	quit(0 if failed==0 else 1)
