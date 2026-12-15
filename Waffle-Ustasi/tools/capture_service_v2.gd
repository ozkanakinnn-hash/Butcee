extends SceneTree
## Deterministic service-stage recording through the game's actual touch handler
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
func prepare_fixture(index:int,items:Array)->void:
	# Use actual cook and stock rules off-camera for a prepared service fixture.
	check(scene.game.mix() and scene.game.pour(0) and scene.game.begin_cook(0),"fixture batter and cook")
	scene.game.tick(scene.game.cook_time())
	check(scene.game.plate_base(0,index),"fixture cooked base")
	for id in items:check(scene.game.add_topping(id,index),"fixture topping "+str(id))

func run()->void:
	var args:=OS.get_cmdline_user_args()
	if args.size()!=1 or DisplayServer.get_name()=="headless":quit(2);return
	out=args[0]
	if not out.is_absolute_path():quit(2);return
	DirAccess.make_dir_recursive_absolute(out)
	scene=Scene.instantiate();root.add_child(scene);scene.set_process(false)
	scene.game=Model.new(20261215)
	scene.game.state.day=34;scene.game.state.gold=10000
	for id in ["fast_cook","second_plate","shake_station","mat_vanilla_shake"]:
		check(scene.game.buy(id,"gold"),"fixture unlock "+id)
	check(scene.game.set_counter_menu(["milk_choc","strawberry","banana","caramel","sprinkles","vanilla_shake"]),"fixture visible menu")
	scene.game.start_day()
	scene.game.state.orders=[];scene.game.state.spawn_in=99999;scene.game.state.incident_in=99999
	prepare_fixture(0,["milk_choc","strawberry"])
	prepare_fixture(1,["banana"])
	scene.game.state.time=150
	scene.game.state.engagement.quality="high"
	scene.game.state.engagement.sound=false
	scene.game.state.engagement.voice=false
	scene.game.state.engagement.music=false
	scene.game.state.orders=[
		{"id":101,"recipe":"classic","side_recipe":"recipe_vanilla_shake","delivered":{},"arrival":Model.ARRIVAL_SECONDS,"patience":70.0,"max_patience":70.0,"portrait":2,"voice":"adult_f","kind":"","behavior":"regular"},
		{"id":102,"recipe":"classic","arrival":Model.ARRIVAL_SECONDS,"patience":70.0,"max_patience":70.0,"portrait":1,"voice":"adult_m","kind":"","behavior":"regular"}]
	scene.paused=false;scene.selected_order=101;scene.build()
	await process_frame;await process_frame
	field=scene.playfield;field.set_process(false)
	await hold(24)
	await screenshot("Waffle-Ustasi-GDD2-Birlesik-Siparis.png")
	await drag(pos("plate",0),pos("order",101))
	check(scene.game.state.orders[0].delivered.has("main") and scene.game.state.cash_due==0,"first delivery no payment")
	await hold(19);await screenshot("Waffle-Ustasi-GDD2-Kismi-Teslim.png")
	await hold(37)
	await tap(pos("plate",0));await tap(pos("station","drink"));await hold(17)
	await drag(pos("ingredient","vanilla_shake"),pos("plate",0));await hold(18)
	await drag(pos("plate",0),pos("order",101));await hold(24)
	check(scene.game.state.served==1 and scene.game.state.cash_due>=117,"single combined payment")
	await screenshot("Waffle-Ustasi-GDD2-Sepet-Tamamlandi.png")
	await hold(45)
	await tap(pos("cash",0))
	check(scene.game.state.cash_due==0,"collected receipt")
	await hold(12)
	await drag(pos("plate",1),pos("order",102));await hold(34)
	check(scene.game.last_service.discount==40 and scene.game.state.cash_due==27,"wrong edible order paid 60 percent")
	await screenshot("Waffle-Ustasi-GDD2-Indirimli-Servis.png")
	await hold(43)
	check(scene.game.spawn_incident("thief"),"thief active")
	await hold(18)
	var gold:int=scene.game.state.gold
	await tap(pos("incident","alarm"));await hold(10)
	check(scene.game.state.gold==gold-scene.game.alarm_cost() and scene.game.state.cash_due==27,"alarm paid once")
	await screenshot("Waffle-Ustasi-GDD2-Alarm.png")
	await hold(37)
	await tap(pos("cash",0));await hold(7)
	# Prepared product for a separate payment-risk demonstration.
	prepare_fixture(0,["milk_choc","strawberry"])
	check(scene.game.spawn_incident("nonpayer"),"payment-risk customer")
	var oid:int=scene.game.pending_nonpayer()
	await hold(24)
	await drag(pos("plate",0),pos("order",oid));await hold(24)
	check(scene.game.state.incident.kind=="payment" and scene.game.state.cash_due==0,"unpaid order has no revenue")
	await screenshot("Waffle-Ustasi-GDD2-Odeme-Riski.png")
	await hold(33)
	gold=scene.game.state.gold
	await tap(pos("incident","municipal"));await hold(13)
	check(scene.game.state.incident.is_empty() and scene.game.state.cash_due>0 and scene.game.state.gold<=gold,"municipal action recovered payment")
	await screenshot("Waffle-Ustasi-GDD2-Zabita.png")
	await hold(34)
	scene.free()
	quit(1 if failed else 0)
