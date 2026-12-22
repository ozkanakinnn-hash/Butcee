extends SceneTree
const Model=preload("res://scripts/core/game_state.gd")
const Store=preload("res://scripts/core/save_store.gd")
const Scene=preload("res://scenes/counter.tscn")
const Field=preload("res://scripts/ui/playfield.gd")
var passed:=0
var failed:=0
func _initialize()->void:call_deferred("run")
func check(ok:bool,title:String)->void:
	if ok:passed+=1;print("PASS: ",title)
	else:failed+=1;printerr("FAIL: ",title)
func order(id:int,main:String,side:String="")->Dictionary:
	return {"id":id,"recipe":main,"side_recipe":side,"delivered":{},"arrival":0.0,"patience":120.0,"max_patience":120.0,"portrait":2,"voice":"adult_f","kind":""}
func rich()->RefCounted:
	var g:=Model.new(86)
	g.state.day=70;g.state.gold=10000000;g.state.tokens=1000
	for n in range(4):
		for item in g.catalog.upgrades:g.buy(item.id,"gold")
	return g
func run()->void:
	var g:=Model.new(5)
	check(g.catalog.ingredients.size()==38 and g.catalog.upgrades.size()==60,"playable catalog: 8 fruits kept, 12 retired")
	check(g.active_menu().size()==5 and g.equipment_tier("batter")==0 and g.equipment_tier("register")==0,"starter counter has five ingredients and manual stations")
	g.state.day=70;g.state.gold=50000;g.state.tokens=100
	check(not g.buy("cook_pro","gold"),"prerequisites still enforced")
	var gold:int=g.state.gold;var tokens:int=g.state.tokens
	check(g.buy("kiwi","tokens") and g.state.tokens==tokens-int(g.upgrade("kiwi").tokens) and g.state.gold==gold,"token purchase keeps gold unchanged")
	check(g.buy("fast_cook","gold") and g.state.gold==gold-int(g.upgrade("fast_cook").gold),"gold purchase exact original cost")
	check(not g.buy("fast_cook","gold"),"duplicate upgrade cannot charge")
	check(g.equipment_tier("cook")==1 and g.cook_time()==7,"accelerated tier not automatic")
	var full:=rich()
	check(full.equipment_tier("batter")==3 and full.batter_cap()==4 and full.cook_time()==5,"advanced mixer and pro oven capacities")
	check(full.equipment_tier("fruit")==3 and full.stock_cap()==10 and full.equipment_tier("register")==2,"advanced fruit stock and safe register")
	var ids:Array=["milk_choc","strawberry","banana","caramel","sprinkles","vanilla_shake","vanilla_ice","kiwi"]
	check(full.set_counter_menu(ids) and full.active_menu().size()==8,"eight explicit slots")
	check(full.replace_counter_ingredient("kiwi","mango") and full.active_menu().size()==8 and "mango" in full.active_menu(),"atomic swap at full capacity")
	check(not full.replace_counter_ingredient("mango","unavailable") and "mango" in full.active_menu(),"invalid swap preserves selection")
	check(full.menu_recipes(full.active_menu()).any(func(r):return r.get("kind","")=="drink"),"menu reports available drink recipes")
	var before:Dictionary=full.state.duplicate(true)
	full.tick(10000)
	check(full.state==before,"no automation while shop closed")
	full.start_day("2026-12-15")
	var opening:int=full.state.gold
	check(full.day_report().opening_gold==opening and full.day_report().closing_gold==-1,"day opening ledger")
	check(not full.replace_counter_ingredient("mango","kiwi") and not full.buy("kiwi","tokens"),"no live menu or shop mutation")
	full.state.orders=[order(11,"classic","recipe_vanilla_shake")]
	full.state.spawn_in=9999;full.state.incident_in=9999
	full.state.irons=[{"phase":"ready","elapsed":5.0},{"phase":"ready","elapsed":5.0}]
	full.tick(0.1)
	check(full.state.plates[0].base and not full.state.plates[1].base,"auto tray reserves empty side workspace")
	check(full.automation_events.any(func(e):return e.kind=="tray" and e.plate==0),"real tray movement notice")
	var cash:int=full.state.gold
	var shake:int=full.state.stock.vanilla_shake
	full.state.stock.vanilla_shake=0
	check(not full.prepare_order_special("drink",1,11) and not full.state.plates[1].base,"empty side stock fails without mutating plate")
	full.state.stock.vanilla_shake=shake
	check(full.prepare_order_special("drink",1,11) and full.state.stock.vanilla_shake==shake-1 and full.state.plates[1].items==["vanilla_shake"],"selected auto side uses exact stock")
	check(full.state.gold==cash and full.state.served==0,"side preparation never delivers or pays")
	check(not full.prepare_order_special("drink",1,11) and full.state.stock.vanilla_shake==shake-1,"occupied plate prevents duplicate consumption")
	check(full.serve(11,1) and full.state.gold==cash and full.state.served==0,"partial side delivery no payment")
	check(full.selected_special_recipe("drink",11).is_empty(),"already delivered side not manufactured again")
	for id in ["milk_choc","strawberry"]:full.add_topping(id,0)
	check(full.serve(11,0) and full.state.served==1 and full.state.cash_due==0,"automatic register completes combined receipt")
	full.settle_payments(Model.PAYMENT_DELAY)
	check(full.automation_events.any(func(e):return e.kind=="cash"),"automatic cash movement notice after eating")
	full.state.stock.milk_choc=0;full.state.stock.dark_choc=0
	full.state.stock.strawberry=0
	full.state.auto_refill_time=2.99;full.state.auto_fruit_time=1.49
	full.tick(0.1)
	check(full.state.stock.milk_choc==full.stock_cap() and full.state.stock.strawberry==1,"active storage and fruit auto refill")
	check(full.state.stock.dark_choc==0,"visible stock prioritized over off-menu stock")
	check(full.automation_events.any(func(e):return e.kind=="refill" and e.id=="milk_choc"),"actual pump refill notice")
	full.state.irons[0]={"phase":"burnt","elapsed":50.0}
	var waste:int=full.state.waste
	full.tick(0.1)
	check(full.state.irons[0].phase=="empty" and full.state.waste==waste+1,"automatic waste clears once")
	check(full.automation_events.any(func(e):return e.kind=="clean"),"automatic cleaning notice")
	full.state.orders=[order(12,"sundae_vanilla_ice")]
	full.state.stock.vanilla_ice=3;full.state.stock.sprinkles=0
	var ice:int=full.state.stock.vanilla_ice
	check(not full.prepare_order_special("sundae",0,12) and full.state.stock.vanilla_ice==ice,"multi-ingredient sundae atomic missing input")
	full.state.stock.sprinkles=2
	check(full.prepare_order_special("sundae",0,12) and full.state.stock.sprinkles==1 and full.state.stock.vanilla_ice==ice-1,"auto sundae consumes both ingredients once")
	full.serve(12,0)
	full.state.orders=[]
	check(full.spawn_incident("thief") and full.incident_action("alarm"),"purchased alarm resolves without a fee")
	check(full.spawn_incident("help") and full.incident_action("help"),"paid gift cost")
	check(full.spawn_incident("thief"),"second risk for ledger");full._expire_incident()
	full.state.incident={"kind":"payment","price":45,"time":0.1,"max_time":8.0};full._expire_incident()
	full._end_day()
	var report:Dictionary=full.day_report()
	check(report.net==report.sales+report.tips+report.goal_bonus-report.security-report.gifts-report.stolen,"net ledger exact and unpaid not double counted")
	check(report.unpaid==45 and report.closing_gold==opening+report.net and report.cash_due==0,"closing wallet reconciles and unpaid excluded")
	var days:int=full.state.engagement.lifetime.days;var closed:int=report.closing_gold
	full._end_day()
	check(full.state.engagement.lifetime.days==days and full.day_report().closing_gold==closed,"closing idempotent")
	Model.Engagement.claim_login(full.state,"2026-12-15")
	check(full.state.gold>closed and full.day_report().closing_gold==closed and full.day_report().net==report.net,"post-close reward cannot rewrite ledger")
	var store:=Store.new("user://gdd2-progression-"+str(Time.get_ticks_usec())+".json")
	check(store.save(full.state),"summary save")
	var reopened:=Model.new(3);reopened.state=store.load_state()
	check(reopened.day_report().closing_gold==closed and reopened.day_report().net==report.net,"reopened summary stable")
	check(reopened.next_day() and not reopened.next_day() and reopened.state.day_ledger.is_empty(),"one next day transition, clean ledger")
	var legacy:Dictionary=full.state.duplicate(true);legacy.erase("day_ledger")
	check(store.save(legacy),"legacy schema 3 snapshot write")
	reopened.state=store.load_state()
	check(reopened.day_report().closing_gold==-1 and reopened.day_report().net==report.net,"legacy report avoids invented closing wallet")
	var old_active:=rich();old_active.start_day("2026-12-15")
	legacy=old_active.state.duplicate(true);legacy.erase("day_ledger")
	check(store.save(legacy),"legacy active day snapshot")
	reopened.state=store.load_state()
	check(reopened.active() and reopened.day_report().opening_gold==-1,"old active order preserved without invented opening balance")
	reopened._end_day()
	check(reopened.day_report().opening_gold==-1 and reopened.day_report().closing_gold>=0,"old day records real closing wallet")
	for k in range(100):full.automation_notice("mix")
	check(full.automation_events.size()==Model.AUTO_EVENT_LIMIT,"animation queue bounded")
	for suffix in ["",".bak",".tmp"]:DirAccess.remove_absolute(ProjectSettings.globalize_path(store.path+suffix))
	# Actual scene and touch controls: eight slots, installed stations, selected
	# automatic side and tray notice observed in the real field (not only model).
	var scene:=Scene.instantiate();scene.store=Store.new("user://gdd2-progress-ui-"+str(Time.get_ticks_usec())+".json")
	root.add_child(scene);scene.set_process(false)
	scene.game=rich();scene.game.set_counter_menu(ids);scene.game.start_day("2026-12-15")
	scene.game.state.orders=[order(100,"classic","recipe_vanilla_shake")];scene.game.state.spawn_in=9999
	scene.paused=false;scene.selected_order=100;scene.selected_plate=1;scene.build()
	await process_frame;await process_frame
	var field:Control=scene.playfield;field.set_process(false)
	check(field.zones.filter(func(z):return z.kind=="ingredient").size()==8 and field.zones.filter(func(z):return z.kind=="station").size()==3 and field.endgame_layout(),"eight visual bins and three installed cabinet stations, including pack")
	var zone:Dictionary=field.zones.filter(func(z):return z.kind=="station" and z.id=="drink")[0]
	field.press(zone.rect.get_center(),7);field.release(zone.rect.get_center(),7)
	check(scene.game.state.plates[1].items==["vanilla_shake"] and field.equipment_motion.active("special:1"),"actual station tap prepares selected side with motion")
	scene.game.state.irons[0]={"phase":"ready","elapsed":5.0}
	scene.game.tick(0.1);field.observe(0.1)
	check(field.flight_motion.has_plate(0,"base") and scene.game.state.plates[0].base,"automatic tray visual flight from actual transition")
	scene.game.state.orders=[]
	scene.game._end_day();scene.build()
	await process_frame;await process_frame
	check(scene.game.state.phase=="summary" and scene.root.get_global_rect().end.y<=scene.get_global_rect().end.y+1,"real summary screen within viewport")
	var path:String=scene.store.path
	scene.free()
	for suffix in ["",".bak",".tmp"]:DirAccess.remove_absolute(ProjectSettings.globalize_path(path+suffix))
	print("GDD2 PROGRESSION RESULT: ",passed," passed, ",failed," failed")
	quit(0 if failed==0 else 1)

