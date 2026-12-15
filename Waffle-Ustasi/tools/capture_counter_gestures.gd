extends SceneTree
## Deterministic single-order recording through the game's actual touch handler
## functions; no mockup, no external video assets. Run in an isolated display.
const Scene=preload("res://scenes/counter.tscn")
const Model=preload("res://scripts/core/game_state.gd")
var scene:Control
var field:Control
var out:String
var failed:=false
const DT:=1.0/24.0
func _initialize()->void:call_deferred("run")
func check(ok:bool,message:String)->void:
	if not ok:failed=true;printerr("FAIL: ",message)
	else:print("PASS: ",message)
func pos(kind:String,id:Variant)->Vector2:
	for z in field.zones:
		if z.kind==kind and z.id==id:return z.rect.get_center()
	failed=true;printerr("FAIL: missing zone ",kind," ",id)
	return Vector2(-100,-100)
func step()->void:
	scene.game.tick(DT)
	field.clock+=DT
	field.observe(DT)
	field.drag_display=field.drag_display.lerp(field.last_pos,0.78)
	field.toast_time=maxf(0.0,field.toast_time-DT)
	field.sparkle_time=maxf(0.0,field.sparkle_time-DT)
	scene.update_hud()
	field.queue_redraw()
	await process_frame
func hold(n:int)->void:
	for i in range(n):await step()
func tap(p:Vector2)->void:
	field.press(p,7);await step();field.release(p,7);await step()
func drag(a:Vector2,b:Vector2,n:int=12)->void:
	field.press(a,7)
	for j in range(1,n+1):
		field.move(a.lerp(b,float(j)/n),7);await step()
	field.release(b,7);await step()
func screenshot(name:String)->void:
	await RenderingServer.frame_post_draw
	var im:=root.get_texture().get_image()
	if im==null or im.is_empty() or im.save_png(out.path_join(name))!=OK:
		failed=true;printerr("FAIL: screenshot ",name)
	else:print("CAPTURE: ",name," ",im.get_size())
func run()->void:
	var args:=OS.get_cmdline_user_args()
	if args.size()!=1 or DisplayServer.get_name()=="headless":
		quit(2);return
	out=args[0]
	if not out.is_absolute_path():quit(2);return
	DirAccess.make_dir_recursive_absolute(out)
	scene=Scene.instantiate()
	root.add_child(scene);scene.set_process(false)
	scene.game=Model.new(20261215)
	scene.game.state.day=34
	scene.game.state.gold=5000
	scene.game.buy("fast_cook","gold")
	scene.game.set_counter_menu(["milk_choc","strawberry","banana","caramel","sprinkles"])
	scene.game.start_day()
	scene.game.state.stock.strawberry=0
	scene.game.state.time=120
	scene.game.state.spawn_in=9999
	scene.game.state.incident_in=9999
	scene.game.state.engagement.quality="high"
	scene.game.state.engagement.sound=false
	scene.game.state.engagement.voice=false
	scene.game.state.engagement.music=false
	scene.game.state.orders=[{"id":101,"recipe":"classic","arrival":0.72,"patience":27.0,"max_patience":40.0,"portrait":2,"voice":"adult_f","kind":"","behavior":"regular"}]
	scene.paused=false;scene.selected_order=101;scene.build()
	await process_frame;await process_frame
	field=scene.playfield;field.set_process(false)
	await hold(20)
	await drag(pos("prep","strawberry"),Vector2(139,743))
	check(scene.game.board_id()=="strawberry","loaded whole fruit")
	await hold(10);await screenshot("Waffle-Ustasi-GDD2-Butun-Meyve.png")
	var knife:=pos("knife",0)
	field.press(knife,7)
	var a:=knife
	for n in range(scene.game.slice_goal()):
		var b:=Vector2(94,743) if n%2==0 else Vector2(205,743)
		for j in range(1,10):
			field.move(a.lerp(b,float(j)/9.0),7);await step()
		a=b
		if n==0:await screenshot("Waffle-Ustasi-Beta3-Bicak-Tutma.png")
		await hold(3)
	check(field.pointer==7 and scene.game.fruit_ready(),"all cuts performed with one touch held")
	field.release(a,7);await hold(6)
	check(scene.game.fruit_ready() and scene.game.state.stock.strawberry==0,"cut before restock")
	await screenshot("Waffle-Ustasi-GDD2-Dilimler.png")
	await drag(Vector2(139,743),pos("ingredient","strawberry"))
	check(scene.game.state.stock.strawberry==1,"restocked correct tray")
	await hold(7)
	field.press(Vector2(122,510),7)
	var stir_from:=Vector2(122,510)
	for b in [Vector2(159,540),Vector2(122,575),Vector2(86,540),Vector2(122,510)]:
		for j in range(1,6):
			field.move(stir_from.lerp(b,float(j)/5.0),7);await step()
		stir_from=b
	check(scene.game.state.batter==1,"held stirring made actual batter")
	field.release(stir_from,7);await hold(8)
	await drag(pos("bowl",0),pos("iron",0));await hold(15)
	var iron:=pos("iron",0)
	await drag(iron-Vector2(0,48),iron+Vector2(0,46))
	check(scene.game.state.irons[0].phase=="cooking","held lid motion starts actual cook")
	# Use the real cook timer without changing the cooking rules.
	await hold(ceili(scene.game.cook_time()*24.0)+3)
	check(scene.game.state.irons[0].phase=="ready","existing cook completed")
	await drag(pos("iron",0),pos("plate",0));await hold(9)
	check(scene.game.state.plates[0].base,"real waffle moved to plate")
	var c:=pos("plate",0)
	field.press(pos("ingredient","milk_choc"),7)
	for j in range(1,13):
		field.move(pos("ingredient","milk_choc").lerp(c+Vector2(-26,-8),float(j)/12.0),7)
		await step()
	for n in range(25):
		var x:float=lerpf(-27,27,float(n)/24.0)
		field.move(c+Vector2(x,sin(n*0.43)*14),7)
		await step()
	await screenshot("Waffle-Ustasi-GDD2-Sos-Surme.png")
	field.release(c+Vector2(25,0),7);await hold(7)
	check(scene.game.state.plates[0].get("sauce_paths",{}).has("milk_choc"),"sauce swipe recorded")
	await drag(pos("ingredient","strawberry"),c);await hold(17)
	check(scene.game.state.plates[0].items.size()==2,"recipe ready")
	await screenshot("Waffle-Ustasi-GDD2-Hazir-Waffle.png")
	check(field.alert_active,"urgent waiting guest visible")
	await screenshot("Waffle-Ustasi-Beta3-Sabir.png")
	await drag(c,pos("order",101));await hold(22)
	check(scene.game.state.served==1 and scene.game.state.cash_due==0 and scene.game.state.meal_payments.size()==1,"real delivery before payment")
	await screenshot("Waffle-Ustasi-Beta3-Musteri-Yiyor.png")
	await hold(30)
	check(scene.game.state.cash_due>0 and scene.game.state.meal_payments.is_empty(),"meal paid after eating")
	await screenshot("Waffle-Ustasi-Beta3-Odeme.png")
	var cash:int=scene.game.state.cash_due
	var gold:int=scene.game.state.gold
	await drag(pos("cash_coins",0),pos("cash",0));await hold(20)
	check(scene.game.state.cash_due==0 and scene.game.state.gold==gold+cash,"physical cash drag deposits receipt once")
	await screenshot("Waffle-Ustasi-Beta3-Tahsilat.png")
	scene.sound_bank.shutdown()
	var drain_until:=Time.get_ticks_msec()+350
	while Time.get_ticks_msec()<drain_until:await process_frame
	scene.free()
	quit(1 if failed else 0)
