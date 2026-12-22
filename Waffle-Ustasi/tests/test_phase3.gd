extends SceneTree
const Model=preload("res://scripts/core/game_state.gd")
const Store=preload("res://scripts/core/save_store.gd")
const Field=preload("res://scripts/ui/playfield.gd")
var passed:=0
var failed:=0
func _initialize() -> void:
	call_deferred("run")
func check(ok: bool,title: String) -> void:
	if ok:
		passed+=1
		print("PASS: ",title)
	else:
		failed+=1
		printerr("FAIL: ",title)
func make_order(g: RefCounted,recipe_id: String,kind: String="normal") -> int:
	var id:int=g.state.next_order
	g.state.next_order+=1
	g.state.orders.append({"id":id,"recipe":recipe_id,"name":"Test","en":"Test","portrait":0,"patience":60.0,"max_patience":60.0,"kind":kind})
	return id
func ready_plate(g: RefCounted,recipe_id: String) -> void:
	var recipe: Dictionary=g.recipe(recipe_id)
	g.state.plates[0]={"base":true,"items":[],"kind":recipe.get("kind","waffle"),"packed":false}
	for id in recipe.items:
		g.add_topping(id,0)
func run() -> void:
	var g:=Model.new(312)
	check(g.catalog.ingredients.size()==38,"38 playable ingredients (8 fruits)")
	check(g.catalog.upgrades.size()>=60,"72 upgrades")
	check(g.catalog.stations.size()==12,"12 functional station categories")
	check(g.catalog.customers.size()>=25,"25+ normal profiles plus special guests")
	check(g.catalog.days.size()==100,"100 day descriptors")
	var ids:Dictionary={}
	var products:Dictionary={}
	var used:Dictionary={}
	var invalid:=false
	for item in g.catalog.ingredients:
		if ids.has(item.id) or (item.unlock!="" and g.upgrade(item.unlock).is_empty()): invalid=true
		ids[item.id]=true
	for recipe in g.catalog.recipes:
		products[recipe.product]=true
		for ingredient in recipe.items:
			used[ingredient]=true
			if not ids.has(ingredient): invalid=true
	check(not invalid and used.size()==38,"every material has valid unlock and recipe")
	check(products.size()>=10,"10+ recipe families")
	g.state.day=100
	g.state.gold=9999999
	var purchased:=0
	for round in range(4):
		for u in g.catalog.upgrades:
			if g.buy(u.id,"gold"): purchased+=1
	check(purchased==g.catalog.upgrades.size()-2 and g.catalog.upgrades.all(func(u):return g.owned(u.id)),"all upgrades reachable with prerequisite ordering")
	check(g.eligible_recipes().size()==g.catalog.recipes.filter(func(r):return not r.has("event")).size(),"all permanent recipes become available")
	g.start_day("2026-12-15")
	check(g.stock_cap()==10 and g.batter_cap()==4 and g.cook_time()==5.0,"capacity and speed improvements")
	check(g.max_customers()==4,"four customer capacity")
	check(g.state.stock.size()==38,"all 38 ingredients accessible in late game")
	g.state.orders=[]
	var order_id:=make_order(g,"recipe_vanilla_shake")
	check(g.make_special("drink",0),"blender prepares drink vessel")
	check(not g.add_topping("banana",0),"drink cannot receive wrong topping")
	check(g.add_topping("vanilla_shake",0) and g.serve(order_id,0),"milkshake served")
	order_id=make_order(g,"sundae_vanilla_ice")
	check(g.make_special("sundae",0),"ice station prepares sundae")
	check(g.add_topping("vanilla_ice",0) and g.add_topping("sprinkles",0) and g.serve(order_id,0),"sundae served")
	order_id=make_order(g,"packed_classic")
	ready_plate(g,"packed_classic")
	check(g.pack_plate(0),"packing station packages waffle")
	check(not g.add_topping("banana",0),"packed plate cannot accept extra")
	check(g.serve(order_id,0),"packaged order delivered")
	# automated machine groups
	for id in ["milk_choc","caramel","sprinkles","vanilla_shake","vanilla_ice"]:
		g.state.stock[id]=0
	g.tick(3.1)
	for id in ["milk_choc","caramel","sprinkles","vanilla_shake","vanilla_ice"]:
		check(g.state.stock[id]==g.stock_cap(),"automatic refill "+id)
	var old_gold:int=g.state.gold
	g.state.goal_paid=false
	g.state.served=g.goal_target()-1
	g._pay(45,0)
	check(g.state.goal_paid and g.state.goal_bonus>0 and g.state.gold==old_gold+45+g.state.goal_bonus,"daily goal pays once")
	old_gold=g.state.gold
	g._pay(45,0)
	check(g.state.gold==old_gold+45,"daily bonus not repeated")
	g.state.phase="summary";g.next_day();check(g.state.day==101 and g.day_rules().day==100,"endless after day 100")
	var ev:=Model.new(5)
	ev.state.day=15;ev.state.gold=100;ev.start_day();ev.state.orders=[]
	check(ev.spawn_incident("thief"),"thief event starts")
	check(ev.incident_action("shoo") and ev.incident_action("shoo") and ev.incident_action("shoo") and ev.state.gold==100 and ev.state.incident.is_empty(),"three manual taps prevent theft without alarm")
	check(not ev.incident_action("alarm") and ev.state.gold==100,"no charge for inactive alarm")
	check(ev.spawn_incident("thief"),"next thief can arrive")
	ev.tick(20.1)
	check(ev.state.stolen==25 and ev.state.gold==75,"ignored thief steals bounded cash")
	ev.state.gold=5
	check(ev.spawn_incident("thief"),"low balance thief")
	check(not ev.incident_action("alarm") and ev.state.gold==5,"insufficient alarm funds unchanged")
	ev.tick(20.1)
	check(ev.state.gold==0 and ev.state.stolen==30,"theft cannot make balance negative")
	ev.state.gold=100
	ev.state.orders=[]
	check(ev.spawn_incident("nonpayer"),"specific nonpaying guest appears")
	var oid:=ev.pending_nonpayer()
	var guest:Dictionary=ev.state.orders[0]
	ready_plate(ev,guest.recipe)
	ev.tick(Model.ARRIVAL_SECONDS)
	ev.fold_plate(0)
	check(ev.serve(oid,0) and ev.state.gold==100 and ev.state.incident.kind=="payment","guest eats without paying")
	ev.tick(8.1)
	check(ev.state.unpaid==45 and ev.state.gold==100,"guest escapes without paying")
	ev.state.orders=[]
	check(ev.spawn_incident("nonpayer"),"second nonpayer")
	guest=ev.state.orders[0];oid=int(guest.id);ready_plate(ev,guest.recipe)
	ev.tick(Model.ARRIVAL_SECONDS)
	ev.fold_plate(0)
	ev.serve(oid,0)
	check(ev.incident_action("municipal") and ev.state.cash_due==0 and ev.state.gold==135 and ev.state.security_cost==10,"paid municipal call recovers food payment exactly once")
	ev.collect_cash()
	check(not ev.incident_action("municipal") and ev.state.gold==135,"duplicate municipal call has no cost")
	ev.state.orders=[]
	ev.spawn_incident("nonpayer")
	check(ev.incident_action("municipal") and ev.pending_nonpayer()==-1 and ev.state.gold==125,"paid preventive call cancels risky order")
	check(ev.spawn_incident("help") and ev.incident_action("help") and ev.state.gold==120 and ev.state.gifts==5,"unhoused guest optional help, distinct from thief")
	ev.spawn_incident("help");ev.tick(24.1)
	check(ev.state.gold==120,"ignoring help does not lose money")
	# old schema migration
	var store:=Store.new("user://phase3-migration-"+str(Time.get_ticks_usec())+".json")
	var old:Dictionary=ev.state.duplicate(true)
	old.schema=1
	for key in ["incident","incident_in","incident_count","stolen","unpaid","security_cost","gifts","goal_paid","goal_bonus","auto_refill_time"]:old.erase(key)
	var file:=FileAccess.open(store.path,FileAccess.WRITE); file.store_string(JSON.stringify(old));file.close()
	var migrated:=store.load_state()
	check(migrated.get("schema")==Model.SCHEMA and migrated.get("gold")==old.gold and migrated.has("incident"),"v1 saves migrate without losing balances")
	DirAccess.remove_absolute(ProjectSettings.globalize_path(store.path))
	# rendered interaction zones at late game: all shelf pages, safety and special station controls
	g.state.phase="shop";g.start_day("2026-12-15")
	var field:=Field.new();root.add_child(field);field.size=Vector2(1800,840);field.configure(g)
	await process_frame;await process_frame
	# All ingredients are still usable in different pre-day menus, not via live paging.
	var seen:Dictionary={}
	for item in g.catalog.ingredients:
		g.state.phase="shop"
		var selection:Array=["milk_choc","strawberry"]
		if not item.id in selection:selection.append(item.id)
		if not g.set_counter_menu(selection):continue
		g.start_day("2026-12-15")
		field.queue_redraw()
		await process_frame;await process_frame
		for z in field.zones:
			if z.kind=="ingredient":seen[z.id]=true
	check(seen.size()==38,"all 38 materials reachable through day menu choices")
	check(field.zones.filter(func(z):return z.kind=="page").is_empty(),"no live ingredient paging")
	var station_zones:=field.zones.filter(func(z):return z.kind=="station")
	check(station_zones.size()==(3 if field.endgame_layout() else 2) and station_zones.any(func(z):return z.id=="drink") and station_zones.any(func(z):return z.id=="sundae") and station_zones.any(func(z):return z.id=="pack")==field.endgame_layout(),"drinks and ice available; packaging in installed cabinet only")
	field.perform_tap({"kind":"chef","id":0});field.chef_slide=1.0
	field.queue_redraw();await process_frame;await process_frame
	check(field.zones.any(func(z):return z.kind=="station" and z.id=="pack"),"packaging reachable from side drawer")
	field.perform_tap({"kind":"chef","id":0});field.chef_slide=0.0
	g.state.incident={}
	g.state.orders=[]
	g.spawn_incident("thief")
	field.queue_redraw();await process_frame;await process_frame
	var alarm:Dictionary=field.zones.filter(func(z):return z.kind=="incident" and z.id=="alarm")[0]
	old_gold=g.state.gold
	field.press(alarm.rect.get_center(),0);field.release(alarm.rect.get_center(),0)
	check(g.state.gold==old_gold and g.state.incident.is_empty(),"owned alarm can dismiss thief immediately")
	field.queue_redraw();await process_frame;await process_frame
	field.perform_tap({"kind":"incident","id":"alarm"})
	check(g.state.incident.is_empty() and g.state.gold==old_gold,"alarm does not charge again")
	field.queue_free();await process_frame
	print("PHASE3 RESULT: ",passed," passed, ",failed," failed")
	quit(0 if failed==0 else 1)

