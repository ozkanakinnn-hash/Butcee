extends RefCounted
## Deterministic simulation; all money, recipe and station rules live here.
const SCHEMA := 3
const Engagement = preload("res://scripts/core/engagement.gd")
const Personas = preload("res://scripts/core/customer_personas.gd")
const Expansion = preload("res://scripts/core/expansion.gd")
var run_mode:="campaign"
const MAX_STOCK := 5
const MENU_LIMIT := 8
const CUSTOMER_INTERVAL_SCALE := 0.7
const CUSTOMER_DEMAND_SCALE := 1.3
const BLOCKED_RETRY_SECONDS := 1.5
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
const TRAFFIC_TYPES := ["steady","after_school","tour_group","quiet_then_rush","weekend"]
const CATALOG_PATH := "res://data/catalog.json"
var catalog: Dictionary
var state: Dictionary
var rng := RandomNumberGenerator.new()
var last_service:Dictionary={}
# Bounded runtime-only animation notices; saves contain outcomes, not effects.
var automation_serial:=0
var automation_events:Array[Dictionary]=[]
const AUTO_EVENT_LIMIT:=32
# Immutable catalog indexes avoid dozens of scans per animation / refill.
## Fewer fruit varieties: these stay in data/catalog.json but are not part of
## the playable game (no shop unlock, no recipe, no bin). Eight fruits remain:
## strawberry, banana, kiwi, blueberry, raspberry, mango, peach, cherry.
const RETIRED_FRUITS:=["blackberry","pineapple","apple","pear","grape","orange","lemon","coconut","pomegranate","fig","watermelon","passionfruit"]
## Gold paid for a retired fruit unlock, refunded once when an old save loads.
var retired_refunds:Dictionary={}
var ingredient_index:Dictionary={}
var recipe_index:Dictionary={}
var upgrade_index:Dictionary={}


func _init(seed_value: int = 0) -> void:
	catalog = JSON.parse_string(FileAccess.get_file_as_string(CATALOG_PATH))
	_retire_fruits()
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
		"time":0.0,"day_duration":120.0,"closing":0.0,"spawn_in":0.0,"next_order":1,"orders":[],"irons":[],
		"plates":[],"batter":0,"stock":{},"fruit_work":{},"fruit_board":{"id":""},"melt":{"id":"","time":0.0},"auto_batter_time":0.0,
		"auto_fruit_time":0.0,"sales":0,"tips":0,"missed":0,"waste":0,"served":0,
		"satisfaction":100,"reputation":50,"traffic":{},"service_history":[],"customer_history":{},"ad_date":"","ad_count":0,"ad_receipts":[],"ad_bonus_day":0,"qa_coupon_used":false,"rate_opened":false,"language":"tr",
		"incident":{},"incident_in":40.0,"incident_count":0,"stolen":0,"unpaid":0,"security_cost":0,"gifts":0,
		"goal_paid":false,"goal_bonus":0,"auto_refill_time":0.0,"cash_due":0,"meal_payments":[],"counter_menu":[],"legacy_counter":false,"day_ledger":{},"engagement":Engagement.fresh(),"expansion":Expansion.fresh()}

func _retire_fruits()->void:
	var retired_unlocks:Array=RETIRED_FRUITS.map(func(id):return "mat_"+id)
	for item in catalog.upgrades:
		if item.id in retired_unlocks:retired_refunds[item.id]=int(item.get("gold",0))
	catalog.ingredients=catalog.ingredients.filter(func(x):return not x.id in RETIRED_FRUITS)
	catalog.recipes=catalog.recipes.filter(func(r):return not r.items.any(func(id):return id in RETIRED_FRUITS))
	catalog.upgrades=catalog.upgrades.filter(func(u):return not u.id in retired_unlocks)

## Old saves: refund retired fruit unlocks once and drop their stock, cuts, menu
## slots and any order/plate that used them, so the save still validates.
func migrate_retired(parsed:Dictionary)->void:
	if parsed.get("upgrades",null) is Array:
		var kept:Array=[]
		for id in parsed.upgrades:
			if id is String and retired_refunds.has(id):parsed.gold=int(parsed.get("gold",0))+int(retired_refunds[id])
			else:kept.append(id)
		parsed.upgrades=kept
	for key in ["stock","fruit_work"]:
		if parsed.get(key,null) is Dictionary:
			for id in RETIRED_FRUITS:parsed[key].erase(id)
	if parsed.get("counter_menu",null) is Array:
		parsed.counter_menu=parsed.counter_menu.filter(func(id):return not id in RETIRED_FRUITS)
	if parsed.get("fruit_board",null) is Dictionary and str(parsed.fruit_board.get("id","")) in RETIRED_FRUITS:
		parsed.fruit_board={"id":""}
	if parsed.get("plates",null) is Array:
		for plate in parsed.plates:
			if plate is Dictionary and plate.get("items",null) is Array:
				plate.items=plate.items.filter(func(id):return not id in RETIRED_FRUITS)
				if plate.get("sauce_paths",null) is Dictionary:
					for id in RETIRED_FRUITS:plate.sauce_paths.erase(id)
	if parsed.get("orders",null) is Array:
		parsed.orders=parsed.orders.filter(func(o):return not (o is Dictionary and (recipe(str(o.get("recipe",""))).is_empty() or (str(o.get("side_recipe",""))!="" and recipe(str(o.get("side_recipe",""))).is_empty()))))

func owned(id: String) -> bool:
	# The vanilla starter supply is bundled with its machine, including legacy saves.
	if id=="mat_vanilla_ice" and "ice_station" in state.upgrades:return true
	if id=="mat_vanilla_shake" and "shake_station" in state.upgrades:return true
	return id in state.upgrades

func unlocked(ingredient: Dictionary) -> bool:
	return not ingredient.is_empty() and (ingredient.get("unlock","__invalid__")=="" or owned(str(ingredient.get("unlock","__invalid__"))))

func ingredient(id: String) -> Dictionary:
	return ingredient_index.get(id,{})

func upgrade(id: String) -> Dictionary:
	return upgrade_index.get(id,{})

func recipe(id: String) -> Dictionary:
	if id=="signature" and state!=null:
		var sig:Dictionary=state.get("expansion",{}).get("signature",{})
		if not sig.is_empty():
			return {"id":"signature","name":sig.name,"en":sig.name,"items":sig.items.duplicate(),"kind":"waffle","day":5,"price":14+sig.items.size()*5,"requires":[]}
	return recipe_index.get(id,{})

## Empty choice means automatic selection with the core eight as priorities.
func active_menu() -> Array:
	var result:Array=[]
	var source:Array=state.counter_menu if not state.counter_menu.is_empty() else MENU_PRIORITY+catalog.ingredients.filter(func(x):return x.group not in ["ice","drink"]).map(func(x):return x.id)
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
	return eligible_recipes().filter(func(r):return r.items.all(func(id):return id in ids or id in station_flavors()))

func station_flavors(kind:String="")->Array:
	var ids:Array=[]
	for item in catalog.ingredients:
		if item.group not in ["ice","drink"] or not unlocked(item):continue
		if kind=="drink" and item.group!="drink" or kind=="sundae" and item.group!="ice":continue
		ids.append(item.id)
	return ids

# An existing active-day save may predate the included starter flavors.
# Only create absent bins; never overwrite the player's existing stock or balances.
func ensure_station_stock()->void:
	if not active():return
	for id in station_flavors():
		if not state.stock.has(id):
			state.stock[id]=stock_cap()
			state.fruit_work[id]=0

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
	for id in station_flavors():
		if not id in ids:ids.append(id)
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
	var menu:=active_menu()+station_flavors() if counter_only else []
	var available_recipes:Array=catalog.recipes.duplicate()
	var custom:=recipe("signature")
	if not custom.is_empty():available_recipes.append(custom)
	for item in available_recipes:
		# A purchased special station immediately introduces its recipes. Other
		# material unlocks and seasonal restrictions still apply.
		var kind:String=item.get("kind","waffle")
		var station_available:bool=kind=="drink" and owned("shake_station") or kind=="sundae" and owned("ice_station") or item.get("packed",false) and owned("pack_station")
		var ok: bool = station_available or state.day >= int(item.get("day",1))
		if item.has("event") and item.event!=state.engagement.active_event:
			continue
		for required in item.get("requires",[]):
			if not owned(required):
				ok = false
		for id in item.items:
			if not unlocked(ingredient(id)) or (counter_only and not id in menu):
				ok = false
		if ok and (station_available or state.day >= 3 or item.items.size() <= 2):
			result.append(item)
	return result

## Day milestones still pace ingredient unlocks; equipment is available whenever
## the player can afford it and owns its actual prerequisite upgrades.
func upgrade_day_locked(item:Dictionary)->bool:
	return item.get("station","")=="material" and int(state.day)<int(item.get("day",1))

func missing_upgrade_requirements(item:Dictionary)->Array:
	return item.get("requires",[]).filter(func(required):return not owned(str(required)))

# Mixed purchases supplement gold; never discount beyond 30%.
func mixed_cost(id:String)->Dictionary:
	var item:=upgrade(id)
	if item.is_empty():return {"gold":0,"tokens":0}
	var count:=mini(int(state.tokens),floori(float(item.gold)*0.30/90.0))
	return {"gold":int(item.gold)-count*90,"tokens":count}

func can_buy(id: String, currency: String) -> bool:
	var item := upgrade(id)
	if item.is_empty() or state.phase != "shop" or owned(id) or upgrade_day_locked(item):
		return false
	if not missing_upgrade_requirements(item).is_empty():return false
	if currency=="mixed":
		var cost:=mixed_cost(id)
		return cost.tokens>0 and state.gold>=cost.gold
	return currency in ["gold","tokens"] and state[currency] >= item[currency]

func buy(id: String, currency: String) -> bool:
	if not can_buy(id,currency):
		return false
	if currency=="mixed":
		var cost:=mixed_cost(id)
		state.gold-=int(cost.gold)
		state.tokens-=int(cost.tokens)
	else:state[currency] -= int(upgrade(id)[currency])
	state.upgrades.append(id)
	Engagement.record(state.engagement,"upgrades")
	return true

func reset_station() -> Dictionary:
	return {"phase":"empty","elapsed":0.0}

func empty_plate() -> Dictionary:
	return {"base":false,"items":[],"kind":"waffle","packed":false,"placed":false,"folded":false}

func day_rules() -> Dictionary:
	return catalog.days[clampi(int(state.day)-1,0,99)]

func stock_cap() -> int:
	return 10 if owned("large_bins") else MAX_STOCK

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
	return mini(int(day_rules().goal),maxi(3,int(state.traffic.get("target",day_rules().get("demand",7)))-1))


func sync_calendar(date: String = "") -> bool:
	return Engagement.sync(state,date if not date.is_empty() else Time.get_date_string_from_system())

func start_day(date: String = "") -> bool:
	if state.phase != "shop":
		return false
	var actual_date:=date if not date.is_empty() else Time.get_date_string_from_system()
	sync_calendar(actual_date)
	# On backwards clock, continue normal gameplay but do not advance event access.
	state.engagement.active_event=Expansion.festival_for(int(state.day),Engagement.event_for(actual_date) if actual_date>=str(state.engagement.date) else "")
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
	state.day_duration = float(day_rules().seconds) if run_mode=="campaign" else DAY_SECONDS
	state.time = state.day_duration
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
	state.melt={"id":"","time":0.0}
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
	state.incident_in=25.0 if state.day<=4 else minf(35.0,float(day_rules().event_delay))
	state.incident_count=0
	state.stolen=0
	state.unpaid=0
	state.security_cost=0
	state.gifts=0
	state.goal_paid=false
	state.goal_bonus=0
	state.auto_refill_time=0.0
	start_traffic()
	_spawn()
	return true

func cook_time() -> float:
	return 5.0 if owned("cook_pro") else 7.0 if owned("fast_cook") else 10.0

## Demand and counter capacity are separate: purchased machines reduce workload,
## not the number of visitors the shop can ever attract.
func max_customers() -> int:
	return mini(4,int(day_rules().customers))

func service_capacity() -> int:
	# Conservative 120-second planning budget; does not force extra purchases.
	var capacity:=10
	if owned("fast_cook"):capacity+=2
	if owned("second_iron"):capacity+=3
	if owned("second_plate"):capacity+=2
	if owned("auto_batter"):capacity+=2
	if owned("auto_cook"):capacity+=3
	if owned("auto_fruit"):capacity+=2
	if owned("fruit_fast"):capacity+=1
	if owned("spread_pump"):capacity+=1
	if owned("auto_pack"):capacity+=1
	return mini(48,roundi(capacity*float(state.get("day_duration",DAY_SECONDS))/DAY_SECONDS))

## Demand follows the player's own speed: whoever serves at least 85% of recent
## guests gets the full crowd; a slower player gets fewer, later arrivals.
func service_pace()->float:
	if run_mode!="campaign" or state.service_history.is_empty():return 1.0
	var recent:=0.0
	for value in state.service_history:recent+=float(value)
	return clampf(recent/state.service_history.size()/0.85,0.35,1.0)

## A struggling player also sees fewer guests waiting at the same time.
func comfortable_guests()->int:
	var pace:=service_pace()
	return max_customers() if pace>=0.92 else maxi(2,max_customers()-1) if pace>=0.72 else 2

func start_traffic() -> void:
	var d:int=int(state.day)
	var base:int=int(day_rules().get("demand",7))
	var recent:float=0.75
	if not state.service_history.is_empty():
		recent=0.0
		for value in state.service_history:recent+=float(value)
		recent/=state.service_history.size()
	# Small adjustment only. A poor day cannot erase progress; skill is rewarded.
	var factor:=clampf(0.90+float(state.reputation)*0.002+(recent-0.75)*0.18,0.85,1.12)
	var budget:=clampi(roundi(base*factor*CUSTOMER_DEMAND_SCALE*service_pace())+rng.randi_range(-1,1),4,service_capacity())
	if not str(state.engagement.active_event).is_empty() and d>=14:budget=mini(service_capacity(),budget+2)
	if d>=101:budget=mini(service_capacity(),budget+1)
	if d==1:budget=9
	var style:String=TRAFFIC_TYPES[0] if d<=2 else TRAFFIC_TYPES[rng.randi_range(0,TRAFFIC_TYPES.size()-1)]
	if d>2 and d%7==0:style="weekend";budget=mini(service_capacity(),budget+1)
	if d==6 or d==22 or (d>=16 and d%16==6):style="after_school"
	if d>=10 and d%10==0:style="tour_group"
	if d>=14 and not str(state.engagement.active_event).is_empty():style="weekend"
	state.traffic={"target":budget,"type":style,"arrived":0,"blocked":0,"attempted":0,"recent_profiles":[],"last_profile":"","last_recipe":"","last_incident":"","group_serial":0,"group_pending":0}

func traffic_interval() -> float:
	var target:int=maxi(4,int(state.traffic.get("target",day_rules().get("demand",7))))
	var elapsed:=(float(state.get("day_duration",DAY_SECONDS))-float(state.time))*DAY_SECONDS/float(state.get("day_duration",DAY_SECONDS))
	var wave:=1.0
	match str(state.traffic.get("type","steady")):
		"after_school":wave=1.18 if elapsed<30.0 else 0.77 if elapsed<78.0 else 1.22
		"tour_group":wave=0.78 if elapsed<30.0 or elapsed>76.0 else 1.28
		"quiet_then_rush":wave=1.32 if elapsed<45.0 else 0.76
		"weekend":wave=0.85 if elapsed>25.0 and elapsed<95.0 else 1.2
	# Customers come more often: 70% of the table interval (day 1: 18 s -> ~12.6 s).
	var base:=float(day_rules().spawn)*CUSTOMER_INTERVAL_SCALE
	if rush_active():wave*=0.75
	return clampf(base*wave*rng.randf_range(0.88,1.12)/service_pace(),3.0,30.0)

func rush_active()->bool:
	var remaining:=float(state.time)/maxf(1.0,float(state.get("day_duration",DAY_SECONDS)))
	return state.day>=6 and remaining<0.65 and remaining>0.35

func occupied_customer_slots()->int:
	# A guest remains at the counter until payment; arrivals cannot hide their meal.
	return state.orders.size()+state.meal_payments.size()

func _spawn() -> void:
	# The first guest of day one arrives only after a baked waffle exists.
	if state.day==1 and int(state.next_order)==1 and not state.irons.any(func(i):return i.phase=="ready") and not state.plates.any(func(p):return p.base and p.get("kind","waffle")=="waffle"):return
	if state.phase!="day" or state.time<=LAST_ORDERS_SECONDS:return
	if state.traffic.is_empty():start_traffic()
	if int(state.traffic.attempted)>=int(state.traffic.target):
		state.spawn_in=9999.0
		return
	# Count one demand opportunity, never a blocked frame. Do not queue an
	# impossible rush if all lanes are busy.
	# A full counter no longer uses up a visitor: the next guest arrives as soon
	# as a place frees up.
	if occupied_customer_slots() >= mini(max_customers(),comfortable_guests()):
		state.spawn_in=BLOCKED_RETRY_SECONDS
		state.traffic.group_pending=0
		return
	state.traffic.attempted+=1
	state.spawn_in=traffic_interval()
	var recipes := eligible_recipes(true)
	if recipes.is_empty():
		return
	var profiles: Array = catalog.customers.filter(func(p):return int(p.get("day",1))<=state.day)
	var diverse:Array=profiles.filter(func(p):return str(p.id)!=str(state.traffic.last_profile))
	if not diverse.is_empty():profiles=diverse
	var style:String=state.traffic.type
	var available_profiles:=profiles.duplicate()
	var group_pool:Array=Personas.group_ids(style)
	var group_member:=int(state.traffic.get("group_pending",0))>0
	# Adjacent group arrivals consume the existing budget, not extra visitor slots.
	var elapsed:=(float(state.get("day_duration",DAY_SECONDS))-float(state.time))*DAY_SECONDS/float(state.get("day_duration",DAY_SECONDS))
	var may_group:=not group_pool.is_empty() and elapsed>=20.0 and elapsed<=84.0 and max_customers()-occupied_customer_slots()>=2 and int(state.traffic.attempted)<int(state.traffic.target)
	var group_start:=not group_member and may_group and int(state.traffic.get("group_serial",0))==0
	var preferred:Array=profiles.filter(func(p):return p.behavior in ["hurry","quick","family"] if style=="after_school" else p.behavior in ["explorer","special","vip"] if style=="tour_group" else p.behavior in ["loyal","calm","casual"])
	if not preferred.is_empty() and rng.randf()<0.45:profiles=preferred
	if group_member or group_start:
		var members:Array=available_profiles.filter(func(p):return p.id in group_pool)
		if not members.is_empty():profiles=members
	elif int(state.day)>2:
		var known:Array=profiles.filter(func(p):return int(state.customer_history.get(p.id,{}).get("affinity",0))>=2 and int(state.customer_history.get(p.id,{}).get("last_day",0))<int(state.day))
		if not known.is_empty() and rng.randf()<0.25:profiles=known
	# Featured special customers take a normal demand slot on their debut
	# and occasional later days. No extra prices, rewards or forced orders.
	var featured:=Personas.featured(int(state.day))
	if int(state.traffic.attempted)==1 and not featured.is_empty():
		var guests:Array=available_profiles.filter(func(p):return p.id==featured)
		if not guests.is_empty():profiles=guests
	if not group_member and not group_start and not (int(state.traffic.attempted)==1 and not featured.is_empty() and available_profiles.any(func(p):return p.id==featured)):
		profiles=available_profiles.duplicate()
		var free:Array=profiles.filter(func(p):return not state.orders.any(func(o):return o.get("profile","")==p.id))
		if not free.is_empty():profiles=free
		var least:=999999
		for p in profiles:least=mini(least,int(state.customer_history.get(p.id,{}).get("visits",0)))
		var fresh:Array=profiles.filter(func(p):return int(state.customer_history.get(p.id,{}).get("visits",0))==least)
		if not fresh.is_empty():profiles=fresh
	# Do not duplicate a visible identity when another eligible profile exists.
	var unique:Array=profiles.filter(func(p):return not state.orders.any(func(o):return o.get("profile","")==p.id))
	if not unique.is_empty():profiles=unique
	var recent:Array=state.traffic.get("recent_profiles",[])
	var unseen:=profiles.filter(func(p):return not p.id in recent)
	if not unseen.is_empty():profiles=unseen
	var profile: Dictionary=profiles[rng.randi_range(0,profiles.size()-1)]
	recent.append(profile.id)
	if recent.size()>12:recent.pop_front()
	state.traffic.recent_profiles=recent
	if group_start and profile.id in group_pool:
		state.traffic.group_serial=int(state.traffic.get("group_serial",0))+1
		state.traffic.group_pending=1
		state.spawn_in=rng.randf_range(4.0,5.0)
	elif group_member:
		state.traffic.group_pending=0
	var group_id:=int(state.traffic.get("group_serial",0)) if (group_member or group_start) and profile.id in group_pool else 0
	var returning:=Personas.record_visit(state.customer_history,str(profile.id),int(state.day))
	state.traffic.last_profile=profile.id
	var chosen: Dictionary=choose_recipe(profile,recipes)
	var patience: float=float(profile.patience)*float(profile.get("patience_factor",1.0))
	# Rich baskets need time to complete; hurried customers get simple recipes.
	patience+=maxi(0,chosen.items.size()-2)*3.0
	if chosen.get("packed",false):patience+=5.0
	if profile.behavior in ["hurry","quick"]:patience*=0.90
	patience=clampf(patience,36.0,86.0)
	var side:Dictionary={}
	if chosen.get("kind","waffle")=="waffle" and owned("second_plate"):
		var sides:Array=recipes.filter(func(r):return r.get("kind","waffle") in ["drink","sundae"])
		if not sides.is_empty() and rng.randf()<COMBO_CHANCE:
			side=sides[rng.randi_range(0,sides.size()-1)]
			patience+=COMBO_EXTRA_PATIENCE
	state.orders.append({"id":state.next_order,"recipe":chosen.id,"side_recipe":str(side.get("id","")),"delivered":{},"arrival":ARRIVAL_SECONDS,"name":profile.name,
		"en":profile.en,"profile":profile.id,"portrait":int(profile.portrait),"patience":patience,"max_patience":patience,
		"voice":profile.get("voice","adult_m"),"behavior":profile.get("behavior","casual"),"tip_bonus":int(profile.get("tip_bonus",0)),"mistakes":0,"returning":returning,"group_id":group_id})
	state.next_order += 1
	state.traffic.arrived+=1
	state.traffic.last_recipe=chosen.id

func choose_recipe(profile: Dictionary, recipes: Array) -> Dictionary:
	# A remembered favorite is only considered while still cookable.
	var favorite:=Personas.favorite(state.customer_history,str(profile.get("id","")))
	var favorites:Array=recipes.filter(func(r):return r.id==favorite)
	if not favorites.is_empty() and (recipes.size()==1 or favorite!=str(state.traffic.get("last_recipe",""))) and rng.randf()<0.50:return favorites[0]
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
	var other:Array=pool.filter(func(r):return str(r.id)!=str(state.traffic.get("last_recipe","")))
	if not other.is_empty():pool=other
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
	if not state.plates[plate_index].get("placed",false):take_plate(plate_index)
	state.plates[plate_index] = {"base":true,"items":[],"kind":"waffle","packed":false,"placed":true,"folded":false}
	state.irons[index] = reset_station()
	return true

func take_plate(index:int)->bool:
	if not active() or index<0 or index>=state.plates.size():return false
	var plate:Dictionary=state.plates[index]
	if plate.base or plate.get("placed",false):return false
	plate.placed=true
	automation_notice("plate",{"plate":index})
	return true

func can_melt(id:String)->bool:
	return can_kitchen_refill(id) and ingredient(id).get("group","") in ["spread","sauce"]

## Kitchen restock: any non-fruit bin is filled to capacity at once (no waiting).
## Fruit keeps its cut-on-the-board mechanic.
func can_kitchen_refill(id:String)->bool:
	var item:=ingredient(id)
	return active() and unlocked(item) and state.stock.has(id) and int(state.stock[id])<stock_cap() and item.get("group","")!="fruit"

func kitchen_refill(id:String,station:String="chef")->bool:
	if not can_kitchen_refill(id):return false
	state.stock[id]=stock_cap()
	# Old in-progress saves can contain a melting timer. A direct request must
	# finish it now, without leaving a queued refill behind.
	if state.melt.id==id:state.melt={"id":"","time":0.0}
	automation_notice("refill",{"id":id,"station":station})
	return true

func begin_melt(id:String)->bool:
	if not can_melt(id):return false
	return kitchen_refill(id,"melt")

func finish_melt(_delta:float)->void:
	# Backward compatibility: complete any old pending sauce request on the
	# first update, filling the entire bin rather than waiting for its timer.
	var id:String=state.melt.id
	if id.is_empty():return
	state.melt={"id":"","time":0.0}
	kitchen_refill(id,"melt")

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

func assistant_refill(id:String)->bool:
	if not active() or not state.stock.has(id) or int(state.stock[id])!=0:return false
	var group:String=ingredient(id).group
	if group!="fruit":return kitchen_refill(id)
	if not board_id().is_empty():return false
	state.stock[id]=1
	automation_notice("refill",{"id":id,"station":"chef"})
	return true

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
	if item.group!="fruit":return kitchen_refill(id)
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

# Single validator for taps, drag previews and actual ingredient consumption.
func topping_block_reason(id:String,plate_index:int)->String:
	if not active():return "inactive"
	if plate_index<0 or plate_index>=state.plates.size():return "plate"
	var plate:Dictionary=state.plates[plate_index]
	if not plate.base:return "base"
	if plate.get("packed",false):return "packed"
	if id in plate.items:return "duplicate"
	if not state.stock.has(id):return "locked"
	if int(state.stock[id])<=0:return "stock"
	var group:String=ingredient(id).get("group","")
	var kind:String=plate.get("kind","waffle")
	if (kind=="drink")!=(group=="drink"):return "kind"
	return ""

func add_topping(id: String, plate_index: int, sauce_path:Array=[]) -> bool:
	if not topping_block_reason(id,plate_index).is_empty():return false
	var plate:Dictionary=state.plates[plate_index]
	var group:String=ingredient(id).group
	var kind:String=plate.get("kind","waffle")
	if not sauce_path.is_empty():
		if group not in ["spread","sauce"] or kind!="waffle" or not valid_sauce_path(sauce_path):return false
		if not plate.has("sauce_paths"):plate.sauce_paths={}
		plate.sauce_paths[id]=sauce_path.duplicate(true)
	plate.folded=false # Old save flags cannot lock an visibly open waffle.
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
	if not state.plates[plate_index].get("placed",false):take_plate(plate_index)
	state.plates[plate_index]={"base":true,"items":[],"kind":kind,"packed":false,"placed":true,"folded":false}
	return true

## A selected order is the player's explicit recipe choice. An upgraded
## side station can prepare it atomically, without serving it or charging.
func requested_special_recipe(kind:String,order_id:int)->Dictionary:
	for order in state.orders:
		if int(order.id)!=order_id or not order_ready(order):continue
		for rec_id in pending_recipes(order):
			var rec:=recipe(rec_id)
			if rec.get("kind","waffle")==kind:return rec
	return {}

# One machine press creates an actual edible product, not an empty cup or
# a copy of the appliance. The player can choose any installed flavor.
func make_station_product(kind:String,plate_index:int,flavor:String="",order_id:int=-1)->bool:
	if not active() or plate_index<0 or plate_index>=state.plates.size():return false
	var flavors:=station_flavors(kind)
	if flavors.is_empty() or kind not in ["drink","sundae"]:return false
	if flavor.is_empty():
		var rec:=requested_special_recipe(kind,order_id)
		for id in rec.get("items",[]):
			if id in flavors:flavor=id;break
		if flavor.is_empty():flavor=str(flavors[0])
	if not flavor in flavors:return false
	ensure_station_stock()
	var plate:Dictionary=state.plates[plate_index]
	if plate.base:
		# Ice cream can also be a waffle topping; a filled drink/sundae
		# cannot accidentally receive a second flavor.
		var group:String=ingredient(flavor).group
		if plate.get("kind","waffle")=="waffle" and group!="ice":return false
		if plate.get("kind","waffle")!="waffle" and plate.get("kind","waffle")!=kind:return false
		if plate.items.any(func(id):return ingredient(str(id)).get("group","")==group):return false
		if topping_block_reason(flavor,plate_index) not in ["","stock"]:return false
	if int(state.stock.get(flavor,0))<=0 and not kitchen_refill(flavor,"station"):return false
	if not plate.base and not make_special(kind,plate_index):return false
	return add_topping(flavor,plate_index)

func selected_special_recipe(kind:String,order_id:int)->Dictionary:
	if not kind in ["drink","sundae"] or not owned("auto_shake" if kind=="drink" else "auto_ice"):return {}
	return requested_special_recipe(kind,order_id)

func prepare_order_special(kind:String,plate_index:int,order_id:int)->bool:
	var rec:=selected_special_recipe(kind,order_id)
	if rec.is_empty() or not active() or plate_index<0 or plate_index>=state.plates.size() or state.plates[plate_index].base:return false
	if not owned("shake_station" if kind=="drink" else "ice_station"):return false
	for id in rec.items:
		if not state.stock.has(id) or not unlocked(ingredient(id)) or int(state.stock[id])<1 or not id in automation_menu():return false
	# All inputs checked before consuming even one.
	for id in rec.items:state.stock[id]-=1
	if not state.plates[plate_index].get("placed",false):take_plate(plate_index)
	state.plates[plate_index]={"base":true,"items":rec.items.duplicate(),"kind":kind,"packed":false,"placed":true,"folded":false}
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
	state.plates[plate_index].folded=false
	return true

func can_fold_plate(index:int)->bool:
	if not active() or index<0 or index>=state.plates.size():return false
	var p:Dictionary=state.plates[index]
	return p.base and p.get("kind","waffle")=="waffle" and not p.get("packed",false) and not p.get("folded",false)

func fold_plate(index:int)->bool:
	if not can_fold_plate(index):return false
	state.plates[index].folded=true
	return true

func receive_payment(amount:int,order_id:int=-1)->void:
	if amount<=0:return
	state.cash_due+=amount
	if order_id>=0:automation_notice("payment",{"amount":amount,"order_id":order_id})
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

## Completion follows what was actually added: each missing requested item
## takes its share of the price (at least the base 25% cut).
static func missing_discount(missing:int,total:int)->int:
	if missing<=0 or total<=0:return 0
	return clampi(roundi(100.0*float(missing)/float(total)),MISSING_DISCOUNT,90)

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
			if kind=="waffle" and not actual_pack and not owned("auto_pack") and needs_pack:return {"status":"blocked","reason":"pack"}
			# A cup/bowl without its actual drink/ice base is not edible.
			if kind=="drink" and not plate.items.any(func(id):return ingredient(str(id)).get("group","")=="drink"):return {"status":"blocked","reason":"empty"}
			if kind=="sundae" and not plate.items.any(func(id):return ingredient(str(id)).get("group","")=="ice"):return {"status":"blocked","reason":"empty"}
			var extra:bool=plate.items.any(func(id):return not id in item.items)
			var wanted:Array=item.items
			var missing_count:=wanted.filter(func(id):return not id in plate.items).size()
			# A bare base with none of the requested toppings is not the order.
			if not wanted.is_empty() and missing_count==wanted.size():return {"status":"blocked","reason":"empty"}
			var discount:=missing_discount(missing_count,wanted.size())
			if extra:discount=maxi(discount,INCORRECT_DISCOUNT)
			return {"status":"wrong" if discount>0 else "valid","component":key,"recipe":item.id,"discount":discount,"price":discounted_price(int(item.price),discount),"auto_packed":kind=="waffle" and not actual_pack and needs_pack and owned("auto_pack")}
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
		if discount==0:Expansion.collect(state.expansion,str(parts[offer.component]))
		if not complete:return true
		var price:=0
		var discounted:=false
		var event_order:=false
		for key in delivered:
			price+=int(delivered[key].price)
			discounted=discounted or int(delivered[key].discount)>0
			event_order=event_order or recipe(parts[key]).has("event")
		var tip:=0 if discounted else customer_tip(order)
		if not discounted and order.get("behavior","")=="vip":tip+=roundi(price*0.35)
		var perfect:bool=not discounted and int(order.get("mistakes",0))==0 and float(order.patience)/maxf(1.0,float(order.max_patience))>=0.45
		if perfect and (int(state.engagement.streak)+1)%3==0:
			tip+=25
			last_service.combo=25
		last_service.satisfaction=75 if discounted else 100
		last_service.total=price
		last_service.tip=tip
		last_service.discounted=discounted
		if order.get("kind","")=="nonpayer":
			state.incident={"kind":"payment","time":8.0,"max_time":8.0,"price":price,"tip":0,"discounted":discounted}
			last_service.tip=0
			Engagement.reset_streak(state.engagement)
		else:
			_pay(price,tip,perfect,event_order and not discounted,discounted,order_id)
			Personas.record_service(state.customer_history,Personas.from_order(order),str(order.recipe),not discounted and int(order.get("mistakes",0))==0)
			# The meal remains visible across a pause/resume or UI rebuild.
			state.meal_payments[-1].actor={"id":order_id,"portrait":int(order.get("portrait",0)),"voice":str(order.get("voice","adult_m")),"profile":Personas.from_order(order),"behavior":str(order.get("behavior","casual")),"returning":bool(order.get("returning",false))}
			state.meal_payments[-1].food=served_food
			state.meal_payments[-1].discounted=discounted
			state.meal_payments[-1].satisfaction=int(last_service.satisfaction)
		state.orders.remove_at(i)
		return true
	return false

func spawn_incident(kind: String) -> bool:
	if state.phase!="day" or not state.incident.is_empty() or pending_nonpayer()>=0:
		return false
	match kind:
		"help":
			if state.day<2: return false
			state.incident={"kind":"help","time":24.0,"max_time":24.0}
		"thief":
			if state.day<3: return false
			state.incident={"kind":"thief","time":20.0,"max_time":20.0,"taps":0,"alarm_delay":1.0}
		"nonpayer":
			if state.day<12 or occupied_customer_slots()>=max_customers(): return false
			var available: Array=eligible_recipes(true).filter(func(r): return r.get("kind","waffle")=="waffle" and not r.get("packed",false))
			if available.is_empty(): return false
			var rec: Dictionary=available[0]
			state.orders.append({"id":state.next_order,"recipe":rec.id,"name":"Ödeme riski olan müşteri","en":"Payment-risk customer","portrait":26,"kind":"nonpayer","arrival":ARRIVAL_SECONDS,"patience":52.0,"max_patience":52.0})
			state.next_order+=1
			if not state.traffic.is_empty():state.traffic.arrived+=1
		_: return false
	state.incident_count+=1
	return true

func _schedule_incident() -> void:
	if state.day<2 or state.incident_count >= (1 if state.day<=3 else 2):
		return
	var kind:String="help" if state.day==2 else "thief" if state.day==3 else "help" if (int(state.day)+int(state.incident_count))%2==0 else "thief"
	if state.day>=12 and state.incident_count==1 and state.day%3==0:kind="nonpayer"
	if spawn_incident(kind):
		state.traffic.last_incident=kind
		state.incident_in=40.0
	else:
		state.incident_in=5.0

func incident_action(action: String) -> bool:
	if not active():
		return false
	var kind: String=state.incident.get("kind","")
	if action=="alarm" and kind=="thief":
		if not owned("alarm_discount"):return false
		state.incident={}
		automation_notice("alarm")
		return true
	if action=="shoo" and kind=="thief":
		state.incident.taps=int(state.incident.get("taps",0))+1
		if state.incident.taps>=3:
			state.incident={}
			automation_notice("shoo")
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

func donate_plate(index:int)->bool:
	if not active() or state.incident.get("kind","")!="help" or index<0 or index>=state.plates.size():return false
	if not state.plates[index].base or state.plates[index].get("kind","")!="waffle":return false
	state.plates[index]=empty_plate()
	state.satisfaction=mini(100,int(state.satisfaction)+5)
	state.incident={}
	automation_notice("help")
	return true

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
		"current_gold":int(state.gold),"cash_due":int(state.cash_due),"satisfaction":int(state.satisfaction),
		"arrived":int(state.traffic.get("arrived",0)),"blocked":int(state.traffic.get("blocked",0)),"demand":int(state.traffic.get("target",0)),
		"traffic_type":str(state.traffic.get("type","steady")),"reputation":int(state.reputation)}

func _end_day() -> void:
	if not active():return
	if not state.incident.is_empty():
		_expire_incident()
	if not state.orders.is_empty():
		Engagement.reset_streak(state.engagement)
	for order in state.orders:Personas.record_miss(state.customer_history,Personas.from_order(order))
	state.missed += state.orders.size()
	state.satisfaction = maxi(0,int(state.satisfaction)-10*state.orders.size())
	state.orders = []
	settle_payments(INF) # finish the earned receipts even if served at the final second
	collect_cash() # close the register without losing honest earned revenue
	var ledger:Dictionary=state.get("day_ledger",{})
	var opening:int=int(ledger.get("opening_gold",-1)) if int(ledger.get("day",-1))==int(state.day) else -1
	state.day_ledger={"day":int(state.day),"opening_gold":opening,"closing_gold":int(state.gold)}
	if not state.traffic.is_empty():
		var actual:int=maxi(1,int(state.traffic.arrived))
		var ratio:=clampf(float(state.served)/actual,0.0,1.0)
		state.service_history.append(ratio)
		while state.service_history.size()>3:state.service_history.pop_front()
		state.reputation=clampi(int(state.reputation)+clampi(roundi((ratio-0.65)*8.0),-3,3),0,100)
	state.phase = "summary"
	Engagement.record(state.engagement,"days")
	if run_mode=="campaign":Expansion.record_day(state.expansion,state,day_report())

func next_day() -> bool:
	if state.phase != "summary":
		return false
	state.day += 1
	state.day_ledger={}
	state.phase = "shop"
	return true

func tick(delta: float) -> void:
	ensure_station_stock()
	if not active() or delta <= 0.0:
		return
	if run_mode=="relax":
		# Real preparation, no deadlines, spoilage, customers or financial effects.
		finish_melt(delta)
		for iron in state.irons:
			if iron.phase=="cooking":
				iron.elapsed=minf(cook_time(),float(iron.elapsed)+delta)
				if iron.elapsed>=cook_time():iron.phase="ready"
		for id in state.stock:
			if state.stock[id]<stock_cap():state.stock[id]=stock_cap()
		return
	# Closing is part of the 120 seconds, never an extra grace period.
	# Clamp to remaining time so oversized ticks cannot advance a new day.
	var remaining:float=float(state.time if state.phase=="day" else state.closing)
	delta=minf(delta,maxf(0.0,remaining))
	if delta<=0.0:
		_end_day()
		return
	settle_payments(delta)
	finish_melt(delta)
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
		if state.incident.kind=="thief" and owned("alarm_discount"):
			state.incident.alarm_delay=float(state.incident.get("alarm_delay",1.0))-delta
			if state.incident.alarm_delay<=0:incident_action("alarm")
		if not state.incident.is_empty() and state.incident.time<=0.0:
			_expire_incident()
	if state.phase=="day" and state.day>=2:
		state.incident_in-=delta
		if state.incident_in<=0:
			_schedule_incident()
	for i in range(state.orders.size()-1,-1,-1):
		var order: Dictionary = state.orders[i]
		var arrival:float=maxf(0.0,float(order.get("arrival",0.0)))
		if order.has("arrival"):order.arrival=maxf(0.0,arrival-delta)
		order.patience -= maxf(0.0,delta-arrival)
		if order.patience <= 0.0:
			Personas.record_miss(state.customer_history,Personas.from_order(order))
			state.orders.remove_at(i)
			state.missed += 1
			Engagement.reset_streak(state.engagement)
			state.satisfaction = maxi(0,int(state.satisfaction)-10)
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
	if state.day==1 and int(state.next_order)==1 and state.spawn_in<=0.0:_spawn()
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

func ad_gold_reward(kind:String,date:String)->int:
	if kind=="sales" and state.phase=="summary" and int(state.ad_bonus_day)!=int(state.day):
		return clampi(floori(float(state.sales)*0.50),0,100000)
	if kind=="login" and state.phase in ["shop","summary"] and state.engagement.login_date==date and state.engagement.login_bonus_date!=date:
		return int(state.engagement.login_gold_claimed)
	return 0

func can_ad_reward(kind:String,date:String)->bool:
	return run_mode=="campaign" and state.phase in ["shop","summary"] and ad_remaining(date)>0 and (kind=="tokens" or ad_gold_reward(kind,date)>0)

func reward_ad(receipt: String, date: String, completed: bool, kind:String="tokens") -> bool:
	if not completed or receipt.is_empty() or receipt in state.ad_receipts or not can_ad_reward(kind,date):
		return false
	var amount:=ad_gold_reward(kind,date)
	if state.ad_date != date:
		state.ad_date = date
		state.ad_count = 0
	state.ad_receipts.append(receipt)
	state.ad_count += 1
	if kind=="tokens":state.tokens += TOKEN_REWARD
	else:
		state.gold+=amount
		if kind=="sales":state.ad_bonus_day=int(state.day)
		elif kind=="login":state.engagement.login_bonus_date=date
	return true

func qa_available()->bool:
	return OS.is_debug_build() and OS.has_feature("waffle_qa") and run_mode=="campaign" and state.phase=="shop"

func claim_test_coupon()->bool:
	if not qa_available() or state.qa_coupon_used:return false
	state.tokens+=20000
	state.qa_coupon_used=true
	return true

func qa_day_100()->bool:
	if not qa_available() or int(state.day)>=100:return false
	state.day=100
	state.counter_menu=[]
	return true
