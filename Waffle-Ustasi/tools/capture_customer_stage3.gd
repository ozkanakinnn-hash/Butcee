extends SceneTree
## Actual viewport and actual model/serve transitions; deterministic QA-only fixtures.
const Scene=preload("res://scenes/counter.tscn")
const Model=preload("res://scripts/core/game_state.gd")
const Motion=preload("res://scripts/ui/character_motion.gd")
var scene:Control
var game:RefCounted
var field:Control
var out:String
var failed:=false
func _initialize()->void:call_deferred("run")
func check(ok:bool,label:String)->void:
	if not ok:failed=true;printerr("FAIL: ",label)
	else:print("PASS: ",label)
func shot(name:String)->void:
	scene.update_hud();field.queue_redraw()
	for i in range(4):await process_frame
	await RenderingServer.frame_post_draw
	var im:=root.get_texture().get_image()
	if im==null or im.is_empty() or im.get_size()!=Vector2i(1920,1080) or im.save_png(out.path_join(name+".png"))!=OK:
		failed=true;printerr("FAIL: screenshot ",name)
	else:print("CAPTURE: ",name," ",im.get_size())
func setup(day:int,style:String="steady",english:bool=false)->void:
	game=Model.new(879+day);game.state.day=day;game.state.gold=19000
	for id in ["fast_cook","second_iron","second_plate","kiwi","white_choc","blueberry","large_bins"]:
		check(game.buy(id,"gold"),"capture upgrade "+id)
	if day>=33:check(game.buy("pack_station","gold"),"capture pack station after unlock")
	else:check(not game.owned("pack_station"),"early days respect pack unlock")
	game.start_day("2026-12-16");game.state.orders.clear();game.state.spawn_in=99999;game.state.incident_in=99999
	game.state.time=68.0;game.state.traffic.type=style
	game.state.language="en" if english else "tr"
	game.state.engagement.voice=false;game.state.engagement.sound=false;game.state.engagement.music=false;game.state.engagement.quality="high"
	scene.game=game;scene.paused=false;scene.sound_bank.apply_preferences(game.state.engagement);scene.build()
	await process_frame;await process_frame
	field=scene.playfield;field.set_process(false)
func add(id:String,oid:int,group:int=0,returning:bool=false)->void:
	var p:Dictionary=game.catalog.customers.filter(func(x):return x.id==id)[0]
	game.state.orders.append({"id":oid,"profile":id,"name":p.name,"en":p.en,"voice":p.voice,"portrait":p.portrait,"behavior":p.behavior,"recipe":"classic","patience":48.0,"max_patience":50.0,"arrival":0.0,"tip_bonus":p.tip_bonus,"group_id":group,"returning":returning})
func advance(dt:float)->void:
	field.clock+=dt;field.observe(dt);field.toast_time=0.0;field.queue_redraw()
	await process_frame;await process_frame
func run()->void:
	var args:=OS.get_cmdline_user_args()
	if args.size()!=1 or DisplayServer.get_name()=="headless":quit(2);return
	out=args[0];DirAccess.make_dir_recursive_absolute(out);root.size=Vector2i(1920,1080)
	scene=Scene.instantiate();root.add_child(scene);scene.set_process(false)
	# Seven roster screenshots cover all 28 real, distinct identities.
	await setup(100)
	for row in range(7):
		game.state.orders.clear();field.visuals.clear();field.departures.clear()
		for col in range(4):
			var p:Dictionary=game.catalog.customers[row*4+col]
			add(p.id,800+row*4+col)
		await advance(0.82)
		check(field.visuals.size()==4,"all four actor identities populated")
		await shot("Waffle-Ustasi-A3-%02d-Musteriler"%[row+1])
	await setup(22,"after_school")
	add("student",950,1);add("child",951,1);add("quick",952)
	await advance(.8)
	await shot("Waffle-Ustasi-A3-08-Okul-Cikisi")
	await setup(30,"tour_group",true)
	add("traveler",960,1,true);add("tourist",961,1);add("special_guest",962)
	await advance(.8)
	await shot("Waffle-Ustasi-A3-09-Turist-Grubu")
	# A real service with correctly folded waffle and an order from the actual model.
	await setup(35)
	add("vip",970);add("special_guest",971)
	await advance(.8)
	game.state.orders[1].patience=8.0
	await advance(.2)
	await shot("Waffle-Ustasi-A3-10-Sabirsiz-Fenomen")
	var rec:Dictionary=game.recipe("classic")
	game.state.plates[0]={"base":true,"kind":"waffle","packed":false,"placed":true,"folded":true,"items":rec.items.duplicate()}
	field.selected_order=970;field.selected_plate=0;field.serve()
	check(game.state.served==1 and game.state.meal_payments.size()==1,"critic served, payment waits for eating")
	await advance(.05);await advance(Motion.HANDOFF+.23)
	await shot("Waffle-Ustasi-A3-11-Eleştirmen-Yiyor")
	game.settle_payments(Model.PAYMENT_DELAY)
	await advance(Motion.EAT-.12)
	await shot("Waffle-Ustasi-A3-12-Memnuniyet")
	scene.sound_bank.shutdown();scene.queue_free();await process_frame;quit(1 if failed else 0)
