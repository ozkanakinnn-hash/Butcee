extends SceneTree
## Real counter scene, deterministic actions through the same touch handlers.
const Scene=preload("res://scenes/counter.tscn")
const Model=preload("res://scripts/core/game_state.gd")
var scene:Control
var f:Control
var out:String
var failed:=false
func _initialize()->void:call_deferred("run")
func check(ok:bool,label:String)->void:
	if not ok:failed=true;printerr("FAIL: ",label)
	else:print("PASS: ",label)
func pos(k:String,id:Variant)->Vector2:
	for z in f.zones:
		if z.kind==k and z.id==id:return z.rect.get_center()
	failed=true;printerr("FAIL: zone ",k," ",id);return Vector2(-999,-999)
func update(dt:float)->void:
	f.clock+=dt;f.observe(dt);f.drag_display=f.last_pos
	for g in f.parked_gestures.values():g.drag_display=g.last_pos
	scene.update_hud();f.queue_redraw()
	await process_frame;await process_frame
func shot(name:String)->void:
	await update(0)
	await RenderingServer.frame_post_draw
	var img:=root.get_texture().get_image()
	if img==null or img.is_empty() or img.get_size()!=Vector2i(1920,1080) or img.save_png(out.path_join(name+".png"))!=OK:
		failed=true;printerr("FAIL: screenshot ",name)
	else:print("CAPTURE: ",name," ",img.get_size())
func tap(k:String,id:Variant)->void:
	var p:=pos(k,id);f.press(p,1);f.release(p,1)
func drag(a:Vector2,b:Vector2)->void:
	f.press(a,1);f.move(a.lerp(b,0.5),1);f.release(b,1)
func run()->void:
	var args:=OS.get_cmdline_user_args()
	if args.size()!=1 or DisplayServer.get_name()=="headless":quit(2);return
	out=args[0];DirAccess.make_dir_recursive_absolute(out);root.size=Vector2i(1920,1080)
	scene=Scene.instantiate();root.add_child(scene);scene.set_process(false)
	var g:=Model.new(932);scene.game=g;g.state.day=34;g.state.gold=5000
	for id in ["fast_cook","second_iron","second_plate","pack_station"]:check(g.buy(id,"gold"),"capture equipment "+id)
	g.start_day();g.state.orders=[{"id":101,"recipe":"classic","patience":46.0,"max_patience":50.0,"portrait":2,"voice":"adult_f","kind":"","behavior":"regular"}]
	g.state.spawn_in=99999;g.state.incident_in=99999;g.state.stock.strawberry=0
	g.state.engagement.voice=false;g.state.engagement.sound=false;g.state.engagement.music=false;g.state.engagement.quality="high"
	scene.sound_bank.apply_preferences(g.state.engagement);scene.paused=false;scene.build()
	await process_frame;await process_frame;f=scene.playfield;f.set_process(false)
	await update(0.8)
	drag(pos("prep","strawberry"),Vector2(139,743));await update(0.1)
	f.press(Vector2(122,510),1);f.press(pos("knife",0),2)
	f.move(Vector2(159,540),1);f.move(Vector2(94,743),2);await update(0.12)
	check(g.state.fruit_work.strawberry==1 and f.has_gesture(1) and f.has_gesture(2),"two finger cut and stir")
	await shot("Waffle-Ustasi-A1-01-Karistirma-ve-Kesme")
	f.move(Vector2(122,575),1);f.move(Vector2(205,743),2)
	f.move(Vector2(86,540),1);f.move(Vector2(94,743),2);f.move(Vector2(122,510),1)
	f.release(Vector2(94,743),2);f.release(Vector2(122,510),1);await update(0.55)
	check(g.fruit_ready() and g.state.batter==1,"prepared fruit and batter")
	await shot("Waffle-Ustasi-A1-02-Dilim-ve-Hamur")
	drag(Vector2(139,743),pos("ingredient","strawberry"));await update(0.42)
	drag(pos("bowl",0),pos("iron",0));await update(0.31)
	check(g.state.irons[0].phase=="batter","pour")
	await shot("Waffle-Ustasi-A1-03-Hamur-Akisi")
	tap("iron",0);await update(0.75);g.tick(g.cook_time()*0.70);await update(0.35)
	await shot("Waffle-Ustasi-A1-04-Pisirme")
	tap("bowl",0);tap("iron",1);tap("iron",1);await update(1.0)
	g.tick(g.cook_time()*0.30);await update(0.4)
	check(g.state.irons[0].phase=="ready","golden waffle ready")
	await shot("Waffle-Ustasi-A1-05-Hazir")
	tap("iron",0);await update(0.45)
	g.tick(g.cook_time()+4);await update(0.5)
	check(g.state.irons[1].phase=="burnt","second cooking progresses without interfering")
	await shot("Waffle-Ustasi-A1-06-Pisirme-Renkleri")
	var plate:=pos("plate",0)
	f.press(pos("ingredient","milk_choc"),1)
	for point in [Vector2(-29,0),Vector2(-14,17),Vector2(0,-14),Vector2(15,16),Vector2(29,0)]:f.move(plate+point,1)
	await update(0.04);await shot("Waffle-Ustasi-A1-07-Sos-Surme")
	f.release(plate+Vector2(29,0),1);tap("ingredient","strawberry");await update(0.62)
	check(g.state.plates[0].items.size()==2,"recorded decorated waffle")
	await shot("Waffle-Ustasi-A1-08-Stok-ve-Waffle")
	tap("fold",0);await update(0.31);check(g.state.plates[0].folded,"fold")
	await shot("Waffle-Ustasi-A1-09-Katlama")
	await update(0.3)
	drag(plate,pos("station","pack"));await update(0.22)
	check(g.state.plates[0].packed,"packing")
	await shot("Waffle-Ustasi-A1-10-Kutulama")
	await update(0.4);await shot("Waffle-Ustasi-A1-11-Kapali-Kutu")
	# Separate unpackaged classic dish for its real accepted service animation.
	g.state.plates[0]={"base":true,"items":["milk_choc","strawberry"],"kind":"waffle","packed":false,"folded":true,"placed":true,"sauce_paths":{}}
	g.state.orders=[{"id":102,"recipe":"classic","patience":50.0,"max_patience":50.0,"portrait":2,"voice":"adult_f","kind":"","behavior":"regular"}]
	await update(0.8)
	drag(plate,pos("order",102));await update(0.24)
	check(g.state.plates[0].base==false,"actual handoff")
	await shot("Waffle-Ustasi-A1-12-Teslim")
	scene.sound_bank.shutdown();scene.queue_free();await process_frame;quit(1 if failed else 0)
