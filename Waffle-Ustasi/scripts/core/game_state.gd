extends RefCounted
## Deterministic simulation; all money, recipe and station rules live here.
const SCHEMA := 3
const Engagement = preload("res://scripts/core/engagement.gd")
const MAX_STOCK := 3
const MENU_LIMIT := 8
const ARRIVAL_SECONDS := 0.72
const DAY_SECONDS := 120.0
const LAST_ORDERS_SECONDS := 10.0
# Matches CharacterMotion.HANDOFF + EAT. Money is not collectible while eating.
const PAYMENT_DELAY := 1.72
const COMBO_CHANCE := 0.25
const COMBO_EXTRA_PATIENCE := 12.0
const MISSING_DISCOUNT := 25
const INCORRECT_DISCOUNT := 40
const MENU_PRIORITY := ["strawberry","banana","kiwi","blueberry","milk_choc","white_choc","hazelnut","sprinkles","caramel"]
const IDEAL_WINDOW := 3.0
const TOKEN_REWARD := 3
const AD_LIMIT := 5
const CATALOG_PATH := "res://data/catalog.json"
## Raw chocolate block -> melter -> spread tray (the fryer-style chain).
const MELT_SECONDS := 2.5
const TUTORIAL_STATES := ["","prep","serve"]
var catalog: Dictionary
var state: Dictionary
var rng := RandomNumberGenerator.new()
var last_service:Dictionary={}
# Bounded runtime-only animation notices; saves contain outcomes, not effects.
var automation_serial:=0
var automation_events:Array[Dictionary]=[]
const AUTO_EVENT_LIMIT:=32
# Immutable catalog indexes avoid dozens of scans per animation / refill.
var ingredient_index:Dictionary={}
var recipe_index:Dictionary={}
var upgrade_index:Dictionary={}


func _init(seed_value: int = 0) -> void:
	catalog = JSON.parse_string(FileAccess.get_file_as_string(CATALOG_PATH))
	for item in catalog.ingredients:ingredient_index[item.id]=item
	for item in catalog.recipes:recipe_index[item.id]=item
	for item in catalog.upgrades:upgrade_index[item.id]=item
	if seed_value == 0:
		rng.randomize()
	else:
		rng.seed = seed_value
	state = fresh()

func fresh() -> Dictionary:
	return {"schema":SCHEMA,"day":1,"gold":100,"tokens":0,"upgrades":[],"phase":"shop",
		"time":0.0,"closing":0.0,"spawn_in":0.0,"next_order":1,"orders":[],"irons":[],
		"plates":[],"batter":0,"stock":{},"fruit_work":{},"fruit_board":{"id":""},"auto_batter_time":0.0,
		"auto_fruit_time":0.0,"sales":0,"tips":0,"missed":0,"waste":0,"served":0,
		"satisfaction":100,"ad_date":"","ad_count":0,"ad_receipts":[],"language":"tr",
		"incident":{},"incident_in":40.0,"incident_count":0,"stolen":0,"unpaid":0,"security_cost":0,"gifts":0,
		"goal_paid":false,"goal_bonus":0,"auto_refill_time":0.0,"cash_due":0,"meal_payments":[],"counter_menu":[],"legacy_counter":false,"day_ledger":{},"tutorial":"","tutorial_done":false,"melter":{"id":"","time":0.0},"engagement":Engagement.fresh()}

func owned(id: String) -> bool:
	return id in state.upgrades

func unlocked(ingredient: Dictionary) -> bool:
	return not ingredient.is_empty() and (ingredient.get("unlock","__invalid__")=="" or owned(str(ingredient.get("unlock","__invalid__"))))

func ingredient(id: String) -> Dictionary:
	return ingredient_index.get(id,{})

func upgrade(id: String) -> Dictionary:
	return upgrade_index.get(id,{})

func recipe(id: String) -> Dictionary:
	return recipe_index.get(id,{})

## Empty choice means automatic selection with the core eight as priorities.
func active_menu() -> Array:
	var result:Array=[]
	var source:Array=state.counter_menu if not state.counter_menu.is_empty() else MENU_PRIORITY+catalog.ingredients.map(func(x):return x.id)
	for id in source:
		var item:=ingredient(str(id))
		if not item.is_empty() and unlocked(item) and not id in result:
			result.append(id)
			if result.size()>=MENU_LIMIT:break
	return result

func set_counter_menu(ids:Array) -> bool:
	if state.phase!="shop" or ids.size()>MENU_LIMIT:return false
	var unique:Array=[]
	for id in ids:
		var item:=ingredient(str(id))
		if item.is_empty() or not unlocked(item) or id in unique:return false
		unique.append(id)
	# Must allow at least one cookable waffle, even when choosing drinks/add-ons.
	if not unique.is_empty() and not eligible_recipes().any(func(r):return r.get("kind","waffle")=="waffle" and r.items.all(func(id):return id in unique)):
		return false
	state.counter_menu=unique
	return true

## Atomic exchange is useful when all eight visible slots are occupied.
func replace_counter_ingredient(old_id:String,new_id:String)->bool:
	if state.phase!="shop":return false
	var ids:=active_menu()
	var slot:=ids.find(old_id)
	if slot<0 or new_id in ids:return false
	ids[slot]=new_id
	return set_counter_menu(ids)

func menu_recipes(ids:Array)->Array:
	return eligible_recipes().filter(func(r):return r.items.all(func(id):return id in ids))

# Machine tiers are derived only from paid, installed upgrades. No additional
# economy or hidden progression requirements are introduced.
func equipment_tier(station:String)->int:
	match station:
		"batter":return 3 if owned("fast_batter") else 2 if owned("batter_capacity") else 1 if owned("auto_batter") else 0
		"cook":return 3 if owned("cook_pro") else 2 if owned("auto_cook") else 1 if owned("fast_cook") else 0
		"fruit":return 3 if owned("fruit_pro") else 2 if owned("auto_fruit") else 1 if owned("fruit_fast") else 0
		"spread":return 1 if owned("spread_pump") else 0
		"sauce":return 1 if owned("sauce_pump") else 0
		"storage":return 2 if owned("auto_bins") else 1 if owned("large_bins") else 0
		"shake":return 2 if owned("auto_shake") else 1 if owned("shake_station") else 0
		"ice":return 2 if owned("auto_ice") else 1 if owned("ice_station") else 0
		"pack":return 2 if owned("auto_pack") else 1 if owned("pack_station") else 0
		"register":return 2 if owned("safe_register") else 1 if owned("register_pro") else 0
		"tray":return 2 if owned("tray_auto") else 1 if owned("second_plate") else 0
		"waste":return 1 if owned("auto_waste") else 0
	return 0

func automation_notice(kind:String,data:Dictionary={})->void:
	automation_serial+=1
	automation_events.append(data.merged({"serial":automation_serial,"kind":kind},true))
	while automation_events.size()>AUTO_EVENT_LIMIT:automation_events.pop_front()

func automation_menu()->Array:
	var ids:=active_menu()
	if state.legacy_counter:
		for order in state.orders:
			for rec_id in pending_recipes(order):
				for id in recipe(rec_id).items:
					if not id in ids and state.stock.has(id) and unlocked(ingredient(id)):ids.append(id)
	return ids

# Prioritize visible ingredients, then preserve existing background refill of
# already unlocked bins. No locked or non-existent material can be replenished.
func refill_candidates()->Array:
	var ids:=automation_menu()
	for id in state.stock:
		if not id in ids and unlocked(ingredient(id)):ids.append(id)
	return ids

func eligible_recipes(counter_only:bool=false) -> Array:
	var result: Array = []
	var menu:=active_menu() if counter_only else []
	for item in catalog.recipes:
		var ok: bool = state.day >= int(item.get("day",1))
		if item.has("event") and item.event!=state.engagement.active_event:
			continue
		for required in item.get("requires",[]):
			if not owned(required):
				ok = false
		for id in item.items:
			if not unlocked(ingredient(id)) or (counter_only and not id in menu):
				ok = false
		if ok and (state.day >= 3 or item.items.size() <= 2):
			result.append(item)
	return result

func can_buy(id: String, currency: String) -> bool:
	var item := upgrade(id)
	if item.is_empty() or state.phase != "shop" or owned(id) or state.day < item.day:
		return false
	for required in item.requires:
		if not owned(required):
			return false
	return currency in ["gold","tokens"] and state[currency] >= item[currency]

func buy(id: String, currency: String) -> bool:
	if not can_buy(id,currency):
		return false
	state[currency] -= int(upgrade(id)[currency])
	state.upgrades.append(id)
	Engagement.record(state.engagement,"upgrades")
	return true

func reset_station() -> Dictionary:
	return {"phase":"empty","elapsed":0.0}

func empty_plate() -> Dictionary:
	return {"base":false,"items":[],"kind":"waffle","packed":false}

func day_rules() -> Dictionary:
	return catalog.days[clampi(int(state.day)-1,0,99)]

func stock_cap() -> int:
	return 5 if owned("large_bins") else MAX_STOCK

func batter_cap() -> int:
	return 4 if owned("batter_capacity") else 2

func slice_goal() -> int:
	return 2 if owned("fruit_fast") else 3

func alarm_cost() -> int:
	return 8 if owned("alarm_discount") else 15

func municipal_cost() -> int:
	return 6 if owned("municipal_discount") else 10

func help_cost() -> int:
	return 5

func pending_nonpayer() -> int:
	for order in state.orders:
		if order.get("kind","")=="nonpayer":
			return int(order.id)
	return -1

func goal_target() -> int:
	return int(day_rules().goal)


func sync_calendar(date: String = "") -> bool:
	return Engagement.sync(state,date if not date.is_empty() else Time.get_date_string_from_system())

func start_day(date: String = "") -> bool:
	if state.phase != "shop":
		return false
	var actual_date:=date if not date.is_empty() else Time.get_date_string_from_system()
	sync_calendar(actual_date)
	# On backwards clock, continue normal gameplay but do not advance event access.
	state.engagement.active_event=Engagement.event_for(actual_date) if actual_date>=str(state.engagement.date) else ""
	# A calendar rollover may retire the only valid seasonal waffle.
	if not eligible_recipes(true).any(func(r):return r.get("kind","waffle")=="waffle"):
		state.counter_menu=[]
	Engagement.reset_streak(state.engagement)
	state.phase = "day"
	state.day_ledger={"day":int(state.day),"opening_gold":int(state.gold),"closing_gold":-1}
	last_service={}
	automation_events.clear()
	state.legacy_counter=false
	state.cash_due=0
	state.meal_payments=[]
	state.time = DAY_SECONDS
	state.closing = 0.0
	state.spawn_in = 0.0
	state.orders = []
	state.irons = [reset_station()]
	if owned("second_iron"):
		state.irons.append(reset_station())
	state.plates = [empty_plate()]
	if owned("second_plate"):
		state.plates.append(empty_plate())
	state.batter = 0
	state.stock = {}
	state.fruit_work = {}
	state.fruit_board = {"id":""}
	for item in catalog.ingredients:
		if unlocked(item):
			state.stock[item.id] = stock_cap()
			state.fruit_work[item.id] = 0
	state.auto_batter_time = 0.0
	state.auto_fruit_time = 0.0
	state.sales = 0
	state.tips = 0
	state.missed = 0
	state.waste = 0
	state.served = 0
	state.satisfaction = 100
	state.incident={}
	state.incident_in=float(day_rules().event_delay)
	state.incident_count=0
	state.stolen=0
	state.unpaid=0
	state.security_cost=0
	state.gifts=0
	state.goal_paid=false
	state.goal_bonus=0
	state.auto_refill_time=0.0
	state.melter={"id":"","time":0.0}
	state.tutorial=""
	_spawn()
	return true

## First-day guided start: the clock and patience stay frozen and the first guest
## arrives only after the player has a topped waffle ready. Called by the UI.
func begin_tutorial()->bool:
	if state.phase!="day" or int(state.day)!=1 or bool(state.get("tutorial_done",false)):return false
	state.orders=[]
	state.tutorial="prep"
	return true

func tutorial_active()->bool:
	return active() and str(state.get("tutorial","")) in ["prep","serve"]

func tutorial_recipe()->Dictionary:
	for rec in eligible_recipes(true):
		if rec.get("kind","waffle")=="waffle" and not rec.get("packed",false):return rec
	return {}

func _spawn_tutorial_order(items:Array)->void:
	var chosen:=tutorial_recipe()
	for rec in eligible_recipes(true):
		if rec.get("kind","waffle")!="waffle" or rec.get("packed",false) or rec.items.size()!=items.size():continue
		if rec.items.all(func(id):return id in items):chosen=rec;break
	if chosen.is_empty():return
	var profiles:Array=catalog.customers.filter(func(p):return int(p.get("day",1))<=int(state.day))
	var profile:Dictionary=profiles[0]
	var patience:float=float(profile.patience)*float(profile.get("patience_factor",1.0))
	state.orders.append({"id":state.next_order,"recipe":chosen.id,"side_recipe":"","delivered":{},"arrival":ARRIVAL_SECONDS,"name":profile.name,
		"en":profile.en,"profile":profile.id,"portrait":int(profile.portrait),"patience":patience,"max_patience":patience,
		"voice":profile.get("voice","adult_m"),"behavior":profile.get("behavior","casual"),"tip_bonus":int(profile.get("tip_bonus",0)),"mistakes":0})
	state.next_order+=1

func _tutorial_tick(delta:float)->void:
	settle_payments(delta)
	for order in state.orders:
		if order.has("arrival"):order.arrival=maxf(0.0,float(order.arrival)-delta)
	_cook_irons(delta)
	_tick_melter(delta)
	if state.tutorial=="prep":
		for plate in state.plates:
			if plate.base and plate.get("kind","waffle")=="waffle" and not plate.items.is_empty():
				_spawn_tutorial_order(plate.items)
				state.tutorial="serve"
				break

func melter_id()->String:
	return str(state.get("melter",{}).get("id",""))

func can_melt(id:String)->bool:
	return active() and melter_id().is_empty() and state.stock.has(id) and int(state.stock[id])<stock_cap() and ingredient(id).get("group","")=="spread"

func start_melt(id:String)->bool:
	if not can_melt(id):return false
	state.melter={"id":id,"time":MELT_SECONDS}
	return true

func _tick_melter(delta:float)->void:
	var id:=melter_id()
	if id.is_empty():return
	state.melter.time=float(state.melter.get("time",0.0))-delta
	if float(state.melter.time)<=0.0:
		state.melter={"id":"","time":0.0}
		if state.stock.has(id):
			state.stock[id]=stock_cap()
			automation_notice("refill",{"id":id,"station":"melt"})

func cook_time() -> float:
	return 5.0 if owned("cook_pro") else 7.0 if owned("fast_cook") else 10.0

func max_customers() -> int:
	# Capacity limits demand. Unlocking a recipe never forces more concurrent customers.
	return mini(int(day_rules().customers),2 if not owned("second_iron") else 3 if not owned("auto_fruit") else 4)

func occupied_customer_slots()->int:
	# A guest remains at the counter until payment; arrivals cannot hide their meal.
	return state.orders.size()+state.meal_payments.size()

func _spawn() -> void:
	if occupied_customer_slots() >= max_customers():
		return
	if state.phase!="day" or state.time<=LAST_ORDERS_SECONDS:return
	var recipes := eligible_recipes(true)
	if recipes.is_empty():
		return
	var profiles: Array = catalog.customers.filter(func(p):return int(p.get("day",1))<=state.day)
	var profile: Dictionary=profiles[rng.randi_range(0,profiles.size()-1)]
	var chosen: Dictionary=choose_recipe(profile,recipes)
	var patience: float=float(profile.patience)*float(profile.get("patience_factor",1.0))
	var side:Dictionary={}
	if chosen.get("kind","waffle")=="waffle" and owned("second_plate"):
		var sides:Array=recipes.filter(func(r):return r.get("kind","waffle") in ["drink","sundae"])
		if not sides.is_empty() and rng.randf()<COMBO_CHANCE:
			side=sides[rng.randi_range(0,sides.size()-1)]
			patience+=COMBO_EXTRA_PATIENCE
	state.orders.append({"id":state.next_order,"recipe":chosen.id,"side_recipe":str(side.get("id","")),"delivered":{},"arrival":ARRIVAL_SECONDS,"name":profile.name,
		"en":profile.en,"profile":profile.id,"portrait":int(profile.portrait),"patience":patience,"max_patience":patience,
		"voice":profile.get("voice","adult_m"),"behavior":profile.get("behavior","casual"),"tip_bonus":int(profile.get("tip_bonus",0)),"mistakes":0})
	state.next_order += 1
	state.spawn_in = float(day_rules().spawn)*rng.randf_range(0.90,1.10)

func choose_recipe(profile: Dictionary, recipes: Array) -> Dictionary:
	# Prefer eligible recipes, never force an unavailable ingredient or station.
	var preferred: Array=[]
	var preference: String=profile.get("preference","classic")
	var seasonal: Array=recipes.filter(func(r):return r.has("event"))
	if not seasonal.is_empty() and (preference=="event" or rng.randf()<0.18):
		preferred=seasonal
	elif preference=="simple":
		preferred=recipes.filter(func(r):return r.items.size()<=2 and r.get("kind","waffle")=="waffle" and not r.get("packed",false))
	elif preference=="rich":
		preferred=recipes.filter(func(r):return r.items.size()>=3 or r.get("packed",false))
	elif preference=="fruit":
		preferred=recipes.filter(func(r):return "strawberry" in r.items or "banana" in r.items)
	elif preference=="classic":
		preferred=recipes.filter(func(r):return r.get("product","")=="classic")
	var pool:=preferred if not preferred.is_empty() and rng.randf()<0.8 else recipes
	return pool[rng.randi_range(0,pool.size()-1)]

func customer_tip(order: Dictionary) -> int:
	var ratio:=clampf(float(order.patience)/maxf(1.0,float(order.max_patience)),0.0,1.0)
	return clampi(int(12.0*ratio),0,12)+roundi(float(order.get("tip_bonus",0))*ratio)+(4 if owned("register_pro") else 0)

func _wrong_order(order: Dictionary) -> bool:
	order.mistakes=int(order.get("mistakes",0))+1
	Engagement.reset_streak(state.engagement)
	return false

func active() -> bool:
	return state.phase in ["day","closing"]

func mix() -> bool:
	if not active() or state.batter >= batter_cap():
		return false
	state.batter += 1
	return true

func pour(index: int) -> bool:
	if not active() or index < 0 or index >= state.irons.size() or state.batter <= 0:
		return false
	var iron: Dictionary = state.irons[index]
	if iron.phase != "empty":
		return false
	state.batter -= 1
	iron.phase = "batter"
	return true

func begin_cook(index: int) -> bool:
	if not active() or index < 0 or index >= state.irons.size():
		return false
	var iron: Dictionary = state.irons[index]
	if iron.phase != "batter":
		return false
	iron.phase = "cooking"
	iron.elapsed = 0.0
	return true

func plate_base(index: int, plate_index: int) -> bool:
	if not active() or index < 0 or index >= state.irons.size() or plate_index < 0 or plate_index >= state.plates.size():
		return false
	var iron: Dictionary = state.irons[index]
	if iron.phase != "ready" or state.plates[plate_index].base:
		return false
	state.plates[plate_index] = {"base":true,"items":[],"kind":"waffle","packed":false}
	state.irons[index] = reset_station()
	return true

func discard_iron(index: int) -> bool:
	if not active() or index < 0 or index >= state.irons.size() or state.irons[index].phase == "empty":
		return false
	state.irons[index] = reset_station()
	state.waste += 1
	return true

## A whole fruit is loaded, cut through discrete gestures, then placed into its
## own bin. Until transfer, no saleable stock is created.
func board_id() -> String:
	return str(state.get("fruit_board",{}).get("id",""))

func can_begin_fruit(id:String) -> bool:
	return active() and not owned("auto_fruit") and board_id().is_empty() and state.stock.has(id) and int(state.stock[id])<stock_cap() and ingredient(id).get("group","")=="fruit"

func begin_fruit(id:String) -> bool:
	if not can_begin_fruit(id):return false
	state.fruit_board={"id":id}
	return true

func fruit_ready() -> bool:
	return not board_id().is_empty() and int(state.fruit_work.get(board_id(),0))>=slice_goal()

func cut_fruit() -> bool:
	var id:=board_id()
	if not active() or id.is_empty() or fruit_ready():return false
	state.fruit_work[id]=int(state.fruit_work.get(id,0))+1
	return true

func can_transfer_fruit(id:String) -> bool:
	return active() and id==board_id() and fruit_ready() and int(state.stock.get(id,stock_cap()))<stock_cap()

func transfer_fruit(id:String) -> bool:
	if not can_transfer_fruit(id):return false
	state.stock[id]+=1
	state.fruit_work[id]=0
	state.fruit_board={"id":""}
	return true

func clear_fruit() -> bool:
	var id:=board_id()
	if not active() or id.is_empty():return false
	state.fruit_work[id]=0
	state.fruit_board={"id":""}
	return true

func prep(id: String) -> bool:
	if not active() or not state.stock.has(id) or state.stock[id] >= stock_cap():
		return false
	var item := ingredient(id)
	if id==board_id():return transfer_fruit(id) if fruit_ready() else cut_fruit()
	if item.group == "fruit" and not owned("auto_fruit"):
		state.fruit_work[id] += 1
		if state.fruit_work[id] < slice_goal():
			return true
	state.fruit_work[id] = 0
	state.stock[id] += 1
	return true

## JSON-safe, bounded normalized path; automation/tap use the standard pattern.
static func valid_sauce_path(path:Array) -> bool:
	if path.size()<2 or path.size()>64:return false
	for pt in path:
		if not pt is Array or pt.size()!=2:return false
		for v in pt:
			if not typeof(v) in [TYPE_INT,TYPE_FLOAT] or not is_finite(float(v)) or absf(float(v))>1.0:return false
		if Vector2(float(pt[0]),float(pt[1])).length_squared()>1.0001:return false
	return true

func add_topping(id: String, plate_index: int, sauce_path:Array=[]) -> bool:
	if not active() or plate_index < 0 or plate_index >= state.plates.size() or not state.stock.has(id) or state.stock[id] <= 0:
		return false
	var plate: Dictionary = state.plates[plate_index]
	if not plate.base or id in plate.items or plate.get("packed",false):
		return false
	var group: String=ingredient(id).group
	var kind: String=plate.get("kind","waffle")
	if (kind=="drink" and group!="drink") or (kind!="drink" and group=="drink"):
		return false
	if not sauce_path.is_empty():
		if group not in ["spread","sauce"] or kind!="waffle" or not valid_sauce_path(sauce_path):return false
		if not plate.has("sauce_paths"):plate.sauce_paths={}
		plate.sauce_paths[id]=sauce_path.duplicate(true)
	plate.items.append(id)
	state.stock[id] -= 1
	return true

func discard_plate(index: int) -> bool:
	if not active() or index < 0 or index >= state.plates.size() or not state.plates[index].base:
		return false
	state.plates[index] = empty_plate()
	state.waste += 1
	return true

func make_special(kind: String, plate_index: int) -> bool:
	if not active() or plate_index<0 or plate_index>=state.plates.size() or state.plates[plate_index].base:
		return false
	if kind not in ["drink","sundae"]:
		return false
	if not owned("shake_station" if kind=="drink" else "ice_station"):
		return false
	state.plates[plate_index]={"base":true,"items":[],"kind":kind,"packed":false}
	return true

## A selected order is the player's explicit recipe choice. An upgraded
## side station can prepare it atomically, without serving it or charging.
func selected_special_recipe(kind:String,order_id:int)->Dictionary:
	if not kind in ["drink","sundae"] or not owned("auto_shake" if kind=="drink" else "auto_ice"):return {}
	for order in state.orders:
		if int(order.id)!=order_id or not order_ready(order):continue
		for rec_id in pending_recipes(order):
			var rec:=recipe(rec_id)
			if rec.get("kind","waffle")==kind:return rec
	return {}

func prepare_order_special(kind:String,plate_index:int,order_id:int)->bool:
	var rec:=selected_special_recipe(kind,order_id)
	if rec.is_empty() or not active() or plate_index<0 or plate_index>=state.plates.size() or state.plates[plate_index].base:return false
	if not owned("shake_station" if kind=="drink" else "ice_station"):return false
	for id in rec.items:
		if not state.stock.has(id) or not unlocked(ingredient(id)) or int(state.stock[id])<1 or not id in automation_menu():return false
	# All inputs checked before consuming even one.
	for id in rec.items:state.stock[id]-=1
	state.plates[plate_index]={"base":true,"items":rec.items.duplicate(),"kind":kind,"packed":false}
	automation_notice("special",{"plate":plate_index,"station":kind})
	return true

func can_pack_plate(plate_index: int) -> bool:
	if not active() or not owned("pack_station") or plate_index<0 or plate_index>=state.plates.size():
		return false
	var plate: Dictionary=state.plates[plate_index]
	if not plate.base or plate.items.is_empty() or plate.get("packed",false) or plate.get("kind","waffle")!="waffle":
		return false
	return true

func pack_plate(plate_index:int) -> bool:
	if not can_pack_plate(plate_index):return false
	state.plates[plate_index].packed=true
	return true

func receive_payment(amount:int,order_id:int=-1)->void:
	if amount<=0:return
	state.cash_due+=amount
	if order_id>=0:automation_notice("payment",{"amount":amount,"order_id":order_id})
	if owned("register_pro"):
		var collected:=collect_cash()
		if collected>0:automation_notice("cash",{"amount":collected})

func settle_payments(delta:float)->void:
	# Stored receipts settle exactly once, even on resume or at closing.
	for i in range(state.meal_payments.size()-1,-1,-1):
		var receipt:Dictionary=state.meal_payments[i]
		receipt.time=maxf(0.0,float(receipt.time)-delta)
		if receipt.time<=0.000001:
			state.meal_payments.remove_at(i)
			receive_payment(int(receipt.amount),int(receipt.order_id))

func _pay(price: int, tip: int, perfect: bool=false, event_order: bool=false, discounted:bool=false, order_id:int=-1) -> void:
	if order_id>=0:
		state.meal_payments.append({"order_id":order_id,"amount":price+tip,"time":PAYMENT_DELAY})
	else:receive_payment(price+tip)
	state.sales += price
	state.tips += tip
	state.served += 1
	Engagement.record_service(state.engagement,tip,perfect,event_order)
	state.satisfaction = maxi(0,int(state.satisfaction)-3) if discounted else mini(100,int(state.satisfaction)+2)
	if not state.goal_paid and state.served>=goal_target():
		state.goal_paid=true
		state.goal_bonus=int(day_rules().goal_gold)
		state.gold+=state.goal_bonus

func collect_cash() -> int:
	var amount:int=state.cash_due
	if amount<=0:return 0
	state.cash_due=0
	state.gold+=amount
	return amount

## The optional side is a different product kind. Both components may be delivered
## in either order. Only a fully completed basket creates a single receivable.
func order_components(order:Dictionary)->Dictionary:
	var parts:Dictionary={"main":str(order.get("recipe",""))}
	var side:=str(order.get("side_recipe",""))
	if not side.is_empty():parts.side=side
	return parts

func pending_recipes(order:Dictionary)->Array:
	var result:Array=[]
	var delivered:Dictionary=order.get("delivered",{})
	var parts:=order_components(order)
	for key in parts:
		if not delivered.has(key):result.append(parts[key])
	return result

func order_ready(order:Dictionary)->bool:
	return float(order.get("patience",0.0))>0.0 and float(order.get("arrival",0.0))<=0.0

static func discounted_price(price:int,discount:int)->int:
	return maxi(0,roundi(price*(100-discount)/100.0))

func delivery_offer(order_id:int,plate_index:int)->Dictionary:
	if not active() or plate_index<0 or plate_index>=state.plates.size():return {"status":"blocked"}
	var plate:Dictionary=state.plates[plate_index]
	if not plate.base:return {"status":"blocked"}
	for order in state.orders:
		if int(order.id)!=order_id or not order_ready(order):continue
		if order.get("kind","")=="nonpayer" and not state.incident.is_empty():return {"status":"blocked"}
		var parts:=order_components(order)
		var delivered:Dictionary=order.get("delivered",{})
		for key in parts:
			if delivered.has(key):continue
			var item:=recipe(parts[key])
			if item.is_empty():continue
			var kind:=str(item.get("kind","waffle"))
			if plate.get("kind","waffle")!=kind:continue
			var needs_pack:bool=item.get("packed",false)
			var actual_pack:bool=plate.get("packed",false)
			if (needs_pack and not actual_pack and not owned("auto_pack")) or (not needs_pack and actual_pack):return {"status":"blocked","reason":"pack"}
			# A cup/bowl without its actual drink/ice base is not edible.
			if kind=="drink" and not plate.items.any(func(id):return ingredient(str(id)).get("group","")=="drink"):return {"status":"blocked","reason":"empty"}
			if kind=="sundae" and not plate.items.any(func(id):return ingredient(str(id)).get("group","")=="ice"):return {"status":"blocked","reason":"empty"}
			var extra:bool=plate.items.any(func(id):return not id in item.items)
			var missing:bool=item.items.any(func(id):return not id in plate.items)
			var discount:=INCORRECT_DISCOUNT if extra else MISSING_DISCOUNT if missing else 0
			return {"status":"wrong" if discount>0 else "valid","component":key,"recipe":item.id,"discount":discount,"price":discounted_price(int(item.price),discount),"auto_packed":needs_pack and not actual_pack}
		for key in delivered:
			if recipe(parts[key]).get("kind","waffle")==plate.get("kind","waffle"):return {"status":"blocked","reason":"already_delivered"}
		return {"status":"blocked","reason":"kind"}
	return {"status":"blocked","reason":"target"}

func serve(order_id: int, plate_index: int) -> bool:
	last_service={}
	var offer:=delivery_offer(order_id,plate_index)
	if offer.status=="blocked":
		# An attempted incompatible delivery can break the perfect streak, but
		# expired/absent customers, duplicate targets and invalid plates do not transact.
		if offer.get("reason","") in ["pack","kind","empty"]:
			for order in state.orders:
				if int(order.id)==order_id and order_ready(order):return _wrong_order(order)
		return false
	for i in range(state.orders.size()):
		var order:Dictionary=state.orders[i]
		if int(order.id)!=order_id:continue
		var parts:=order_components(order)
		var delivered:Dictionary=order.get("delivered",{}).duplicate(true)
		var discount:int=offer.discount
		delivered[offer.component]={"price":int(offer.price),"discount":discount}
		if discount>0:
			order.mistakes=int(order.get("mistakes",0))+1
			Engagement.reset_streak(state.engagement)
		order.delivered=delivered
		var served_food:Dictionary=state.plates[plate_index].duplicate(true)
		if offer.get("auto_packed",false):served_food.packed=true
		state.plates[plate_index]=empty_plate()
		var complete:bool=delivered.size()==parts.size()
		last_service=offer.merged({"complete":complete,"remaining":parts.size()-delivered.size(),"order_id":order_id,"total":0,"tip":0},true)
		if offer.get("auto_packed",false):automation_notice("pack",{"plate":plate_index})
		if not complete:return true
		var price:=0
		var discounted:=false
		var event_order:=false
		for key in delivered:
			price+=int(delivered[key].price)
			discounted=discounted or int(delivered[key].discount)>0
			event_order=event_order or recipe(parts[key]).has("event")
		var tip:=0 if discounted else customer_tip(order)
		var perfect:bool=not discounted and int(order.get("mistakes",0))==0 and float(order.patience)/maxf(1.0,float(order.max_patience))>=0.45
		last_service.total=price
		last_service.tip=tip
		last_service.discounted=discounted
		if order.get("kind","")=="nonpayer":
			state.incident={"kind":"payment","time":8.0,"max_time":8.0,"price":price,"tip":0,"discounted":discounted}
			last_service.tip=0
			Engagement.reset_streak(state.engagement)
		else:
			_pay(price,tip,perfect,event_order and not discounted,discounted,order_id)
			# The meal remains visible across a pause/resume or UI rebuild.
			state.meal_payments[-1].actor={"id":order_id,"portrait":int(order.get("portrait",0)),"voice":str(order.get("voice","adult_m"))}
			state.meal_payments[-1].food=served_food
			state.meal_payments[-1].discounted=discounted
		state.orders.remove_at(i)
		if str(state.get("tutorial",""))=="serve":
			state.tutorial=""
			state.tutorial_done=true
			state.spawn_in=4.0
		return true
	return false

func spawn_incident(kind: String) -> bool:
	if state.phase!="day" or not state.incident.is_empty() or pending_nonpayer()>=0:
		return false
	match kind:
		"help":
			if state.day<5: return false
			state.incident={"kind":"help","time":14.0,"max_time":14.0}
		"thief":
			if state.day<7: return false
			state.incident={"kind":"thief","time":10.0,"max_time":10.0}
		"nonpayer":
			if state.day<12 or occupied_customer_slots()>=max_customers(): return false
			var available: Array=eligible_recipes(true).filter(func(r): return r.get("kind","waffle")=="waffle" and not r.get("packed",false))
			if available.is_empty(): return false
			var rec: Dictionary=available[0]
			state.orders.append({"id":state.next_order,"recipe":rec.id,"name":"Ödeme riski olan müşteri","en":"Payment-risk customer","portrait":26,"kind":"nonpayer","arrival":ARRIVAL_SECONDS,"patience":52.0,"max_patience":52.0})
			state.next_order+=1
		_: return false
	state.incident_count+=1
	return true

func _schedule_incident() -> void:
	if state.day<5 or state.incident_count >= (1 if state.day<40 else 2):
		return
	var kinds: Array=["help"]
	if state.day>=7: kinds.append("thief")
	if state.day>=12: kinds.append("nonpayer")
	var kind: String=kinds[(int(state.day)+int(state.incident_count))%kinds.size()]
	if spawn_incident(kind):
		state.incident_in=float(day_rules().event_delay)
	else:
		state.incident_in=5.0

func incident_action(action: String) -> bool:
	if not active():
		return false
	var kind: String=state.incident.get("kind","")
	if action=="alarm" and kind=="thief":
		var cost:=alarm_cost()
		if state.gold<cost: return false
		state.gold-=cost
		state.security_cost+=cost
		state.incident={}
		return true
	if action=="municipal" and (kind=="payment" or pending_nonpayer()>=0):
		var cost:=municipal_cost()
		if state.gold<cost: return false
		state.gold-=cost
		state.security_cost+=cost
		if kind=="payment":
			var price: int=int(state.incident.price)
			var discounted:bool=state.incident.get("discounted",false)
			state.incident={}
			_pay(price,0,false,false,discounted)
		else:
			var oid:=pending_nonpayer()
			for i in range(state.orders.size()):
				if int(state.orders[i].id)==oid:
					state.orders.remove_at(i)
					break
		return true
	if action=="help" and kind=="help":
		if state.gold<help_cost(): return false
		state.gold-=help_cost()
		state.gifts+=help_cost()
		state.satisfaction=mini(100,int(state.satisfaction)+3)
		state.incident={}
		return true
	return false

func _expire_incident() -> void:
	var kind: String=state.incident.get("kind","")
	if kind=="thief":
		var total:int=state.gold+state.cash_due
		var amount:=mini(total,clampi(int(total*0.18),25,180))
		if owned("safe_register"): amount=ceili(amount/2.0)
		var loose:int=mini(amount,state.cash_due)
		state.cash_due-=loose
		state.gold-=amount-loose
		state.stolen+=amount
	elif kind=="payment":
		state.unpaid+=int(state.incident.price)
		state.satisfaction=maxi(0,int(state.satisfaction)-3)
	state.incident={}

## Pure daily ledger; unpaid sales were never credited, so don't subtract twice.
## Rewards claimed after closing are excluded from the frozen closing balance.
func day_report()->Dictionary:
	var ledger:Dictionary=state.get("day_ledger",{})
	var same:bool=int(ledger.get("day",-1))==int(state.day)
	var income:int=int(state.sales)+int(state.tips)+int(state.goal_bonus)
	var costs:int=int(state.stolen)+int(state.security_cost)+int(state.gifts)
	var opening:int=int(ledger.get("opening_gold",-1)) if same else -1
	var closing_:int=int(ledger.get("closing_gold",-1)) if same else -1
	return {"day":int(state.day),"served":int(state.served),"missed":int(state.missed),"waste":int(state.waste),
		"sales":int(state.sales),"tips":int(state.tips),"goal_bonus":int(state.goal_bonus),"income":income,
		"security":int(state.security_cost),"gifts":int(state.gifts),"stolen":int(state.stolen),"unpaid":int(state.unpaid),
		"costs":costs,"net":income-costs,"opening_gold":opening,"closing_gold":closing_,
		"current_gold":int(state.gold),"cash_due":int(state.cash_due),"satisfaction":int(state.satisfaction)}

func _end_day() -> void:
	if not active():return
	if not state.incident.is_empty():
		_expire_incident()
	if not state.orders.is_empty():
		Engagement.reset_streak(state.engagement)
	state.missed += state.orders.size()
	state.satisfaction = maxi(0,int(state.satisfaction)-10*state.orders.size())
	state.orders = []
	settle_payments(INF) # finish the earned receipts even if served at the final second
	collect_cash() # close the register without losing honest earned revenue
	var ledger:Dictionary=state.get("day_ledger",{})
	var opening:int=int(ledger.get("opening_gold",-1)) if int(ledger.get("day",-1))==int(state.day) else -1
	state.day_ledger={"day":int(state.day),"opening_gold":opening,"closing_gold":int(state.gold)}
	state.phase = "summary"
	Engagement.record(state.engagement,"days")

func next_day() -> bool:
	if state.phase != "summary":
		return false
	state.day += 1
	state.day_ledger={}
	state.phase = "shop"
	return true

func _cook_irons(delta:float)->void:
	for iron in state.irons:
		if iron.phase in ["cooking","ready"]:
			if iron.phase == "ready" and owned("auto_cook"):
				continue
			iron.elapsed += delta
			if iron.elapsed >= cook_time()+IDEAL_WINDOW and not owned("auto_cook"):
				iron.phase = "burnt"
			elif iron.elapsed >= cook_time():
				iron.phase = "ready"
				if owned("auto_cook"):
					iron.elapsed = cook_time()

func tick(delta: float) -> void:
	if not active() or delta <= 0.0:
		return
	if tutorial_active():
		_tutorial_tick(delta)
		return
	# Closing is part of the 120 seconds, never an extra grace period.
	# Clamp to remaining time so oversized ticks cannot advance a new day.
	var remaining:float=float(state.time if state.phase=="day" else state.closing)
	delta=minf(delta,maxf(0.0,remaining))
	if delta<=0.0:
		_end_day()
		return
	settle_payments(delta)
	if state.phase=="day":
		state.time=maxf(0.0,remaining-delta)
		if state.time<=LAST_ORDERS_SECONDS+0.000001:
			state.phase="closing"
			state.closing=state.time
			state.time=0.0
		else:
			state.spawn_in-=delta
			if state.spawn_in<=0.0:_spawn()
	else:
		state.closing=maxf(0.0,remaining-delta)
	if state.phase=="closing" and state.closing<=0.000001:
		state.closing=0.0
		_end_day()
		return
	if not state.incident.is_empty():
		state.incident.time-=delta
		if state.incident.time<=0.0:
			_expire_incident()
	if state.phase=="day" and state.day>=5:
		state.incident_in-=delta
		if state.incident_in<=0:
			_schedule_incident()
	for i in range(state.orders.size()-1,-1,-1):
		var order: Dictionary = state.orders[i]
		var arrival:float=maxf(0.0,float(order.get("arrival",0.0)))
		if order.has("arrival"):order.arrival=maxf(0.0,arrival-delta)
		order.patience -= maxf(0.0,delta-arrival)
		if order.patience <= 0.0:
			state.orders.remove_at(i)
			state.missed += 1
			Engagement.reset_streak(state.engagement)
			state.satisfaction = maxi(0,int(state.satisfaction)-10)
	_cook_irons(delta)
	_tick_melter(delta)
	if owned("auto_batter"):
		if state.batter >= batter_cap():
			state.auto_batter_time = 0.0
		else:
			state.auto_batter_time += delta
			if state.auto_batter_time >= (1.0 if owned("fast_batter") else 2.0):
				if mix():automation_notice("mix")
				state.auto_batter_time = 0.0
	if owned("auto_cook"):
		for i in range(state.irons.size()):
			if state.irons[i].phase == "empty":
				if pour(i):automation_notice("pour",{"iron":i})
			if state.irons[i].phase == "batter":
				begin_cook(i)
	if owned("auto_fruit"):
		state.auto_fruit_time += delta
		if state.auto_fruit_time >= (1.5 if owned("fruit_pro") else 3.0):
			for id in refill_candidates():
				if state.stock.has(id) and ingredient(id).group == "fruit" and state.stock[id] < stock_cap():
					if prep(id):automation_notice("refill",{"id":id,"station":"fruit"})
					break
			state.auto_fruit_time = 0.0

	if owned("auto_waste"):
		for i in range(state.irons.size()):
			if state.irons[i].phase=="burnt":
				if discard_iron(i):automation_notice("clean",{"iron":i})
	if owned("tray_auto"):
		var demand:={"waffle":0,"drink":0,"sundae":0}
		for order in state.orders:
			for rec_id in pending_recipes(order):
				var kind:String=recipe(rec_id).get("kind","waffle")
				demand[kind]=int(demand.get(kind,0))+1
		var free:=0
		for plate in state.plates:
			if plate.base:
				var kind:String=plate.get("kind","waffle")
				demand[kind]=int(demand.get(kind,0))-1
			else:free+=1
		# Keep one remaining work surface open for a pending side order.
		var reserve:=1 if demand.drink>0 or demand.sundae>0 else 0
		for i in range(state.irons.size()):
			if demand.waffle<=0 or free<=reserve:break
			if state.irons[i].phase=="ready":
				for j in range(state.plates.size()):
					if not state.plates[j].base:
						if plate_base(i,j):
							demand.waffle-=1
							free-=1
							automation_notice("tray",{"iron":i,"plate":j})
						break
	state.auto_refill_time+=delta
	if state.auto_refill_time>=3.0:
		var automated_groups={"spread":"spread_pump","sauce":"sauce_pump","extra":"auto_bins","drink":"auto_shake","ice":"auto_ice"}
		for group in automated_groups:
			if not owned(automated_groups[group]): continue
			for id in refill_candidates():
				if state.stock.has(id) and ingredient(id).group==group and state.stock[id]<stock_cap():
					if prep(id):automation_notice("refill",{"id":id,"station":group})
					break
		state.auto_refill_time=0.0

func ad_remaining(date: String) -> int:
	if not Engagement.valid_date(date) or (not str(state.ad_date).is_empty() and date < str(state.ad_date)):
		return 0
	return maxi(0, AD_LIMIT-int(state.ad_count)) if date == state.ad_date else AD_LIMIT

func reward_ad(receipt: String, date: String, completed: bool) -> bool:
	if state.phase not in ["shop","summary"] or not completed or receipt.is_empty() or receipt in state.ad_receipts or ad_remaining(date) <= 0:
		return false
	if state.ad_date != date:
		state.ad_date = date
		state.ad_count = 0
	state.ad_receipts.append(receipt)
	state.ad_count += 1
	state.tokens += TOKEN_REWARD
	return true
