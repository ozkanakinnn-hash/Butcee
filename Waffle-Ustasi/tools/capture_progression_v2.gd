extends SceneTree
## Actual Godot day progression fixture: first day, equipment purchases, menu,
## visible automation, service and reconciled closing report. No mobile claim.
const Scene=preload("res://scenes/counter.tscn")
const Model=preload("res://scripts/core/game_state.gd")
const Store=preload("res://scripts/core/save_store.gd")
var scene:Control
var field:Control
var out:String
var failed:=false
const DT:=1.0/24.0
func _initialize()->void:call_deferred("run")
func check(ok:bool,message:String)->void:
	if not ok:failed=true;printerr("FAIL: ",message)
	else:print("PASS: ",message)
func screenshot(name:String)->void:
	await RenderingServer.frame_post_draw
	var im:=root.get_texture().get_image()
	if im==null or im.is_empty() or im.save_png(out.path_join(name))!=OK:
		failed=true;printerr("FAIL: screenshot ",name)
	else:print("CAPTURE: ",name," ",im.get_size())
func frames(n:int)->void:
	for i in range(n):await process_frame
func pos(kind:String,id:Variant)->Vector2:
	for z in field.zones:
		if z.kind==kind and z.id==id:return z.rect.get_center()
	failed=true;printerr("FAIL: missing zone ",kind," ",id)
	return Vector2(-100,-100)
func step()->void:
	scene.game.tick(DT)
	field.clock+=DT;field.observe(DT)
	field.drag_display=field.drag_display.lerp(field.last_pos,0.78)
	field.toast_time=maxf(0.0,field.toast_time-DT)
	field.sparkle_time=maxf(0.0,field.sparkle_time-DT)
	scene.update_hud();field.queue_redraw()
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
func orders(id:int,main:String,side:String,portrait:int)->Dictionary:
	return {"id":id,"recipe":main,"side_recipe":side,"delivered":{},"arrival":Model.ARRIVAL_SECONDS,"patience":100.0,"max_patience":100.0,"portrait":portrait,"voice":"adult_f" if portrait==2 else "adult_m","kind":"","behavior":"regular"}
func prepare_capture()->void:
	scene.build();await frames(3)
	field=scene.playfield;field.set_process(false)
func quiet()->void:
	scene.game.state.engagement.quality="high"
	scene.game.state.engagement.sound=false
	scene.game.state.engagement.voice=false
	scene.game.state.engagement.music=false
	scene.sound_bank.apply_preferences(scene.game.state.engagement)

func run()->void:
	var args:=OS.get_cmdline_user_args()
	if args.size()!=1 or DisplayServer.get_name()=="headless":quit(2);return
	out=args[0]
	if not out.is_absolute_path():quit(2);return
	DirAccess.make_dir_recursive_absolute(out)
	scene=Scene.instantiate()
	scene.store=Store.new("user://stage4-capture-isolated-"+str(Time.get_ticks_usec())+".json")
	root.add_child(scene);scene.set_process(false)
	scene.game=Model.new(20261215);quiet()
	check(scene.game.start_day("2026-12-15"),"starter day opens")
	scene.game.state.orders=[orders(1,"classic","",2)]
	scene.game.state.spawn_in=99999
	scene.paused=false;scene.selected_order=1;scene.selected_plate=0
	await prepare_capture();await hold(24)
	await screenshot("Waffle-Ustasi-GDD2-Ilk-Tezgah.png")
	# Funded late-day QA fixture, not a simulated claim of 60 days of earnings.
	scene.game=Model.new(20261215);scene.game.state.day=60;scene.game.state.gold=500000;scene.game.state.tokens=1000
	quiet()
	check(scene.game.buy("kiwi","tokens"),"real token purchase")
	check(scene.game.buy("fast_cook","gold"),"real gold purchase")
	scene.shop_tab="upgrades";scene.shop_filter="machines";scene.build();await frames(4)
	await screenshot("Waffle-Ustasi-GDD2-Gelistirme-Magazasi.png")
	for id in ["second_iron","second_plate","auto_batter","auto_cook","batter_capacity","fast_batter","cook_pro","fruit_fast","auto_fruit","fruit_pro","spread_pump","sauce_pump","large_bins","auto_bins","shake_station","mat_vanilla_shake","auto_shake","ice_station","mat_vanilla_ice","auto_ice","pack_station","auto_pack","register_pro","safe_register","alarm_discount","auto_waste","tray_auto"]:
		# Starter vanilla flavors are bundled with their machines.
		check(scene.game.owned(id) or scene.game.buy(id,"gold"),"fixture purchased "+id)
	check(scene.game.set_counter_menu(["milk_choc","strawberry","banana","caramel","sprinkles","vanilla_shake","vanilla_ice","kiwi"]),"eight active ingredients")
	scene.shop_tab="menu";scene.menu_filter="all";scene.build();await frames(4)
	await screenshot("Waffle-Ustasi-GDD2-Malzeme-Secimi.png")
	var opened:int=scene.game.state.gold
	check(scene.game.start_day("2026-12-15"),"advanced day opens")
	scene.game.state.orders=[orders(101,"classic","recipe_vanilla_shake",2),orders(102,"classic","",1)]
	scene.game.state.spawn_in=99999;scene.game.state.incident_in=99999
	scene.game.state.stock.strawberry=1
	scene.game.state.stock.milk_choc=1
	scene.game.state.time=120
	scene.selected_order=101;scene.selected_plate=0
	await prepare_capture();await hold(24)
	await screenshot("Waffle-Ustasi-GDD2-Otomatik-Tezgah.png")
	# Real auto batter, pour, cooking and ready transfer, with one plate reserved.
	await hold(160)
	check(scene.game.state.plates[0].base and not scene.game.state.plates[1].base,"auto waffle and reserved side plate")
	await screenshot("Waffle-Ustasi-GDD2-Otomatik-Tabla.png")
	await tap(pos("plate",0))
	await drag(pos("ingredient","milk_choc"),pos("plate",0))
	await drag(pos("ingredient","strawberry"),pos("plate",0))
	await tap(pos("plate",1))
	await tap(pos("station","drink"))
	check(scene.game.state.plates[1].items==["vanilla_shake"],"one-touch selected side production")
	await hold(15)
	await screenshot("Waffle-Ustasi-GDD2-Yan-Urun-Otomasyonu.png")
	await drag(pos("plate",0),pos("order",101));await hold(23)
	await drag(pos("plate",1),pos("order",101));await hold(44)
	check(scene.game.state.served==1 and scene.game.state.cash_due==0 and scene.game.state.gold>opened,"complete sale automatically collected")
	var second:=0
	if not scene.game.state.plates[0].base:second=1
	check(scene.game.state.plates[second].base,"second waffle transferred")
	await drag(pos("ingredient","milk_choc"),pos("plate",second))
	await drag(pos("ingredient","strawberry"),pos("plate",second))
	await drag(pos("plate",second),pos("order",102))
	await hold(26)
	check(scene.game.state.served==2,"second sale")
	check(scene.game.spawn_incident("thief"),"security event")
	await hold(20);await tap(pos("incident","alarm"));await hold(28)
	check(scene.game.state.incident.is_empty(),"purchased alarm stops the thief")
	# Actual close transition. No force-granted earnings or test ads.
	scene.game.state.time=0.01
	scene.game.tick(0.1);scene.game.tick(0.1)
	check(scene.game.state.phase=="summary","day closes normally")
	var report:Dictionary=scene.game.day_report()
	check(report.closing_gold==opened+report.net and report.security==0,"closing ledger reconciles")
	scene.build();await frames(20)
	await screenshot("Waffle-Ustasi-GDD2-Gun-Sonu.png")
	var path:String=scene.store.path
	scene.sound_bank.shutdown()
	# The mixer runs on a different thread. Wait real time, not simulated
	# fixed movie frames, before disposing the capture scene.
	var drain_until:=Time.get_ticks_msec()+350
	while Time.get_ticks_msec()<drain_until:await process_frame
	scene.queue_free()
	await frames(5)
	for suffix in ["",".bak",".tmp"]:DirAccess.remove_absolute(ProjectSettings.globalize_path(path+suffix))
	quit(1 if failed else 0)
