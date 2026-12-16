extends SceneTree
const Model = preload("res://scripts/core/game_state.gd")
const Store = preload("res://scripts/core/save_store.gd")
const Ads = preload("res://scripts/platform/ads_adapter.gd")
var passed := 0
var failed := 0

func check(condition: bool, name: String) -> void:
	if condition:
		passed += 1
		print("PASS: ",name)
	else:
		failed += 1
		printerr("FAIL: ",name)

func _initialize() -> void:
	var g := Model.new(42)
	check(g.state.gold == 100 and g.state.tokens == 0,"initial wallet")
	check(not g.buy("kiwi","gold"),"day / funds gate")
	g.state.day = 2
	g.state.gold = 400
	check(g.buy("kiwi","gold") and g.state.gold == 150 and g.state.tokens==0,"gold only payment")
	check(not g.buy("kiwi","gold"),"duplicate purchase rejected")
	g.state.day = 11
	g.state.tokens = 20
	check(g.buy("white_choc","tokens") and g.state.tokens==8 and g.state.gold==150,"token only payment")
	check(not g.buy("second_iron","tokens"),"missing prerequisite blocks purchase")
	check(not g.buy("kiwi","cash"),"invalid currency rejected")
	check(not g.reward_ad("cancel","2026-12-15",false),"cancelled ad earns zero")
	check(g.reward_ad("one","2026-12-15",true) and g.state.tokens==11,"completed ad awards three")
	check(not g.reward_ad("one","2026-12-15",true),"duplicate callback ignored")
	for i in range(4):
		check(g.reward_ad("unique"+str(i),"2026-12-15",true),"distinct reward "+str(i))
	check(not g.reward_ad("too-many","2026-12-15",true),"daily reward cap")
	check(g.reward_ad("tomorrow","2026-12-16",true),"new calendar day quota")
	check(g.start_day(),"start day")
	check(not g.start_day(),"cannot start an already active day")
	check(not g.reward_ad("during","2026-12-16",true),"no ads during day")
	check(not g.buy("fast_cook","gold"),"no upgrades during day")
	check(g.state.stock.has("kiwi") and not g.state.stock.has("blueberry"),"locked ingredient unavailable")
	for rec in g.eligible_recipes():
		check(not "blueberry" in rec.items,"no recipe with locked berries")
	check(not g.plate_base(0,0),"empty iron cannot serve")
	check(g.mix() and g.pour(0) and g.begin_cook(0),"manual batter, pour, cook")
	check(not g.plate_base(0,0),"raw waffle rejected")
	g.tick(10.0)
	check(g.state.irons[0].phase=="ready","ideal window")
	check(g.plate_base(0,0),"transfer ideal base once")
	check(not g.plate_base(0,0),"cannot duplicate base")
	g.tick(Model.ARRIVAL_SECONDS)
	var order: Dictionary = g.state.orders[0]
	var recipe := g.recipe(order.recipe)
	var initial: int = g.state.gold
	g.state.plates[0].kind="drink"
	check(not g.serve(int(order.id),0) and g.state.gold==initial,"incompatible product kind rejected")
	g.state.plates[0].kind="waffle"
	for id in recipe.items:
		check(g.add_topping(id,0),"add correct topping "+id)
		check(not g.add_topping(id,0),"duplicate topping blocked "+id)
	g.fold_plate(0)
	check(g.serve(int(order.id),0) and g.state.cash_due==0,"correct order awaits meal payment")
	g.tick(Model.PAYMENT_DELAY)
	check(g.state.cash_due==0 and g.state.gold>=initial+int(recipe.price),"meal payment reaches gold counter")
	g.collect_cash()
	check(not g.serve(int(order.id),0),"cannot replay service")
	check(g.mix() and g.pour(0) and g.begin_cook(0),"second manual waffle")
	g.tick(14.0)
	check(g.state.irons[0].phase=="burnt" and not g.plate_base(0,0),"overcooked waffle rejected")
	check(g.discard_iron(0) and g.state.waste==1,"waste counter")
	g.state.orders=[{"id":999,"recipe":"classic","patience":1.0,"max_patience":50.0}]
	g.tick(1.1)
	check(g.state.missed>=1,"patient customer expires")
	g.state.time=10.1
	g.tick(1.0)
	check(g.state.phase=="closing","day enters closing")
	g.tick(10.0)
	check(g.state.phase=="summary" and g.next_day() and g.state.phase=="shop","summary and next day")
	var auto := Model.new(123)
	auto.state.day=21
	auto.state.gold=20000
	for id in ["kiwi","fast_cook","second_iron","second_plate","auto_batter","auto_cook","auto_fruit"]:
		check(auto.buy(id,"gold"),"automation unlock "+id)
	check(auto.start_day() and auto.state.irons.size()==2 and auto.state.plates.size()==2,"expanded station capacity")
	for i in range(16):
		auto.tick(1)
	check(auto.state.irons[0].phase=="ready" and auto.state.irons[1].phase=="ready","auto cook reaches ideal")
	check(auto.state.batter==2,"batter buffer limited")
	auto.tick(5)
	check(auto.state.irons[0].phase=="ready","auto cooking avoids burning")
	check(auto.plate_base(0,0) and auto.add_topping("strawberry",0),"automatic waffle still needs player choice")
	check(auto.state.stock.strawberry==2,"topping consumes one portion")
	auto.tick(3)
	check(auto.state.stock.strawberry==3,"automatic fruit refills depleted stock")
	auto.tick(3)
	check(auto.state.stock.strawberry==3,"stock cap respected")
	check(not auto.add_topping("blueberry",0),"no locked topping")
	var storage := Store.new("user://waffle-test-%s.json" % Time.get_ticks_usec())
	check(storage.save(auto.state),"save file written")
	var loaded := storage.load_state()
	check(loaded.gold==auto.state.gold and loaded.plates==auto.state.plates,"save roundtrip")
	auto.state.gold+=7
	check(storage.save(auto.state),"second save")
	var corrupted := FileAccess.open(storage.path,FileAccess.WRITE)
	corrupted.store_string("{")
	corrupted.close()
	check(storage.load_state().gold==loaded.gold,"corrupt primary restores previous backup")
	for suffix in ["",".bak",".tmp"]:
		DirAccess.remove_absolute(ProjectSettings.globalize_path(storage.path+suffix))
	var adapter := Ads.new()
	check(adapter.request_test() and not adapter.request_test(),"one pending mock at a time")
	adapter.finish_test(false)
	check(adapter.pending.is_empty(),"cancel clears pending")
	print("RESULT: ",passed," passed, ",failed," failed")
	quit(0 if failed==0 else 1)
