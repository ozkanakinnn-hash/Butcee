extends SceneTree
## Fewer fruit varieties (8 playable) with safe save migration, and more
## frequent customers (shorter interval, a full counter wastes no visitor).
const Model=preload("res://scripts/core/game_state.gd")
const Store=preload("res://scripts/core/save_store.gd")
var passed:=0
var failed:=0
func check(ok:bool,label:String)->void:
	if ok:passed+=1
	else:failed+=1;print("FAIL: ",label)
func _initialize()->void:
	var g:=Model.new(7)
	var fruits:Array=g.catalog.ingredients.filter(func(i):return i.group=="fruit").map(func(i):return i.id)
	check(fruits==["strawberry","banana","kiwi","blueberry","raspberry","mango","peach","cherry"],"eight playable fruits")
	check(not g.catalog.recipes.any(func(r):return r.items.any(func(id):return id in Model.RETIRED_FRUITS)),"no recipe asks for a retired fruit")
	check(g.upgrade("mat_pineapple").is_empty() and not g.upgrade("mat_mango").is_empty(),"retired fruit not sold, kept fruit still sold")
	var raw:Dictionary=JSON.parse_string(FileAccess.get_file_as_string(Model.CATALOG_PATH))
	check(raw.ingredients.size()==50,"data file keeps the full 50-item catalog")
	# Old save that bought pineapple and blackberry.
	var old:Dictionary=g.state.duplicate(true)
	old.upgrades.append_array(["mat_pineapple","mat_blackberry","mat_mango"])
	old.stock["pineapple"]=3;old.stock["blackberry"]=0;old.stock["mango"]=2
	old.fruit_work["pineapple"]=1;old.fruit_work["blackberry"]=0
	old.counter_menu=["milk_choc","strawberry","pineapple"]
	old.gold=100
	var path:="user://variety-migration-test.json"
	var f:=FileAccess.open(path,FileAccess.WRITE);f.store_string(JSON.stringify(old));f.close()
	var store:=Store.new(path)
	var loaded:Dictionary=store.load_state()
	check(not loaded.is_empty(),"old save with retired fruits still loads")
	var refund:int=int(g.retired_refunds["mat_pineapple"])+int(g.retired_refunds["mat_blackberry"])
	check(int(loaded.get("gold",0))==100+refund,"retired unlocks refunded once (%d)" % refund)
	check(not "mat_pineapple" in loaded.get("upgrades",[]) and "mat_mango" in loaded.get("upgrades",[]),"kept purchases stay owned")
	check(not loaded.get("stock",{}).has("pineapple") and int(loaded.get("stock",{}).get("mango",0))==2,"retired stock dropped, kept stock intact")
	check(loaded.get("counter_menu",[])==["milk_choc","strawberry"],"retired fruit leaves the counter menu")
	DirAccess.remove_absolute(ProjectSettings.globalize_path(path))
	# Customer frequency.
	var t:=Model.new(11)
	t.state.day=5;t.start_day()
	var longest:=0.0
	for i in 40:longest=maxf(longest,t.traffic_interval())
	check(longest<=18.0*Model.CUSTOMER_INTERVAL_SCALE*1.12*1.33+0.01 and longest<18.0,"customers arrive more often than the 18 s table value")
	var day1:=Model.new(3);day1.start_day()
	check(int(day1.state.traffic.target)==9,"day one brings nine guests")
	t.state.traffic.attempted=0
	while t.occupied_customer_slots()<t.max_customers():t.state.meal_payments.append({"order_id":900+t.state.meal_payments.size(),"amount":1,"time":1.0})
	t.state.time=100.0;t.state.phase="day"
	t._spawn()
	check(int(t.state.traffic.attempted)==0 and is_equal_approx(float(t.state.spawn_in),Model.BLOCKED_RETRY_SECONDS),"full counter keeps the visitor for the next free place")
	print("VARIETY TRAFFIC RESULT: ",passed," passed, ",failed," failed")
	quit(1 if failed else 0)
