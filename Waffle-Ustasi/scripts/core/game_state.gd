extends RefCounted
## Deterministic simulation; all money, recipe and station rules live here.
const SCHEMA := 1
const MAX_STOCK := 3
const IDEAL_WINDOW := 3.0
const TOKEN_REWARD := 3
const AD_LIMIT := 5
const CATALOG_PATH := "res://data/catalog.json"
var catalog: Dictionary
var state: Dictionary
var rng := RandomNumberGenerator.new()

func _init(seed_value: int = 0) -> void:
	catalog = JSON.parse_string(FileAccess.get_file_as_string(CATALOG_PATH))
	if seed_value == 0:
		rng.randomize()
	else:
		rng.seed = seed_value
	state = fresh()

func fresh() -> Dictionary:
	return {"schema":SCHEMA,"day":1,"gold":100,"tokens":0,"upgrades":[],"phase":"shop",
		"time":0.0,"closing":0.0,"spawn_in":0.0,"next_order":1,"orders":[],"irons":[],
		"plates":[],"batter":0,"stock":{},"fruit_work":{},"auto_batter_time":0.0,
		"auto_fruit_time":0.0,"sales":0,"tips":0,"missed":0,"waste":0,"served":0,
		"satisfaction":100,"ad_date":"","ad_count":0,"ad_receipts":[],"language":"tr"}

func owned(id: String) -> bool:
	return id in state.upgrades

func unlocked(ingredient: Dictionary) -> bool:
	return ingredient.unlock == "" or owned(ingredient.unlock)

func ingredient(id: String) -> Dictionary:
	for item in catalog.ingredients:
		if item.id == id:
			return item
	return {}

func upgrade(id: String) -> Dictionary:
	for item in catalog.upgrades:
		if item.id == id:
			return item
	return {}

func recipe(id: String) -> Dictionary:
	for item in catalog.recipes:
		if item.id == id:
			return item
	return {}

func eligible_recipes() -> Array:
	var result: Array = []
	for item in catalog.recipes:
		var ok := true
		for id in item.items:
			if not unlocked(ingredient(id)):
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
	return true

func reset_station() -> Dictionary:
	return {"phase":"empty","elapsed":0.0}

func start_day() -> bool:
	if state.phase != "shop":
		return false
	state.phase = "day"
	state.time = 100.0 if state.day <= 5 else 120.0 if state.day <= 10 else 150.0
	state.closing = 0.0
	state.spawn_in = 0.0
	state.orders = []
	state.irons = [reset_station()]
	if owned("second_iron"):
		state.irons.append(reset_station())
	state.plates = [{"base":false,"items":[]}]
	if owned("second_plate"):
		state.plates.append({"base":false,"items":[]})
	state.batter = 0
	state.stock = {}
	state.fruit_work = {}
	for item in catalog.ingredients:
		if unlocked(item):
			state.stock[item.id] = MAX_STOCK
			state.fruit_work[item.id] = 0
	state.auto_batter_time = 0.0
	state.auto_fruit_time = 0.0
	state.sales = 0
	state.tips = 0
	state.missed = 0
	state.waste = 0
	state.served = 0
	state.satisfaction = 100
	_spawn()
	return true

func cook_time() -> float:
	return 7.0 if owned("fast_cook") else 10.0

func max_customers() -> int:
	# Capacity limits demand. Unlocking a recipe never forces more concurrent customers.
	return 1 if state.day == 1 else 2 if not owned("second_iron") else 3 if not owned("auto_fruit") else 4

func _spawn() -> void:
	if state.orders.size() >= max_customers():
		return
	var recipes := eligible_recipes()
	if recipes.is_empty():
		return
	var chosen: Dictionary = recipes[rng.randi_range(0,recipes.size()-1)]
	var profiles: Array = catalog.customers
	var profile_count := 2 if state.day<=5 else 3 if state.day<=10 else 4
	var profile: Dictionary=profiles[rng.randi_range(0,profile_count-1)]
	var patience: float=float(profile.patience)
	state.orders.append({"id":state.next_order,"recipe":chosen.id,"name":profile.name,
		"en":profile.en,"profile":profile.id,"portrait":int(profile.portrait),"patience":patience,"max_patience":patience})
	state.next_order += 1
	state.spawn_in = 23.0 if state.day <= 5 else 18.0

func active() -> bool:
	return state.phase in ["day","closing"]

func mix() -> bool:
	if not active() or state.batter >= 2:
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
	state.plates[plate_index] = {"base":true,"items":[]}
	state.irons[index] = reset_station()
	return true

func discard_iron(index: int) -> bool:
	if not active() or index < 0 or index >= state.irons.size() or state.irons[index].phase == "empty":
		return false
	state.irons[index] = reset_station()
	state.waste += 1
	return true

func prep(id: String) -> bool:
	if not active() or not state.stock.has(id) or state.stock[id] >= MAX_STOCK:
		return false
	var item := ingredient(id)
	if item.group == "fruit" and not owned("auto_fruit"):
		state.fruit_work[id] += 1
		if state.fruit_work[id] < 3:
			return true
	state.fruit_work[id] = 0
	state.stock[id] += 1
	return true

func add_topping(id: String, plate_index: int) -> bool:
	if not active() or plate_index < 0 or plate_index >= state.plates.size() or not state.stock.has(id) or state.stock[id] <= 0:
		return false
	var plate: Dictionary = state.plates[plate_index]
	if not plate.base or id in plate.items:
		return false
	plate.items.append(id)
	state.stock[id] -= 1
	return true

func discard_plate(index: int) -> bool:
	if not active() or index < 0 or index >= state.plates.size() or not state.plates[index].base:
		return false
	state.plates[index] = {"base":false,"items":[]}
	state.waste += 1
	return true

func serve(order_id: int, plate_index: int) -> bool:
	if not active() or plate_index < 0 or plate_index >= state.plates.size():
		return false
	var plate: Dictionary = state.plates[plate_index]
	if not plate.base:
		return false
	for i in range(state.orders.size()):
		var order: Dictionary = state.orders[i]
		if int(order.id) != order_id or order.patience <= 0:
			continue
		var item := recipe(order.recipe)
		if plate.items.size() != item.items.size():
			return false
		for id in item.items:
			if not id in plate.items:
				return false
		var tip := clampi(int(12.0 * order.patience / order.max_patience),0,12)
		state.gold += int(item.price) + tip
		state.sales += int(item.price)
		state.tips += tip
		state.served += 1
		state.satisfaction = mini(100,int(state.satisfaction)+2)
		state.orders.remove_at(i)
		state.plates[plate_index] = {"base":false,"items":[]}
		return true
	return false

func _end_day() -> void:
	state.missed += state.orders.size()
	state.satisfaction = maxi(0,int(state.satisfaction)-10*state.orders.size())
	state.orders = []
	state.phase = "summary"

func next_day() -> bool:
	if state.phase != "summary":
		return false
	state.day += 1
	state.phase = "shop"
	return true

func tick(delta: float) -> void:
	if not active() or delta <= 0.0:
		return
	if state.phase == "day":
		state.time = maxf(0.0,state.time-delta)
		if state.time <= 0.0:
			state.phase = "closing"
			state.closing = 15.0
		else:
			state.spawn_in -= delta
			if state.spawn_in <= 0.0:
				_spawn()
	else:
		state.closing = maxf(0.0,state.closing-delta)
		if state.closing <= 0.0 or state.orders.is_empty():
			_end_day()
			return
	for i in range(state.orders.size()-1,-1,-1):
		var order: Dictionary = state.orders[i]
		order.patience -= delta
		if order.patience <= 0.0:
			state.orders.remove_at(i)
			state.missed += 1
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
	if owned("auto_batter"):
		if state.batter >= 2:
			state.auto_batter_time = 0.0
		else:
			state.auto_batter_time += delta
			if state.auto_batter_time >= 2.0:
				mix()
				state.auto_batter_time = 0.0
	if owned("auto_cook"):
		for i in range(state.irons.size()):
			if state.irons[i].phase == "empty":
				pour(i)
			if state.irons[i].phase == "batter":
				begin_cook(i)
	if owned("auto_fruit"):
		state.auto_fruit_time += delta
		if state.auto_fruit_time >= 3.0:
			for id in state.stock.keys():
				if ingredient(id).group == "fruit" and state.stock[id] < MAX_STOCK:
					prep(id)
					break
			state.auto_fruit_time = 0.0

func ad_remaining(date: String) -> int:
	return AD_LIMIT-int(state.ad_count) if date == state.ad_date else AD_LIMIT

func reward_ad(receipt: String, date: String, completed: bool) -> bool:
	if state.phase != "shop" or not completed or receipt.is_empty() or receipt in state.ad_receipts or ad_remaining(date) <= 0:
		return false
	if state.ad_date != date:
		state.ad_date = date
		state.ad_count = 0
	state.ad_receipts.append(receipt)
	state.ad_count += 1
	state.tokens += TOKEN_REWARD
	return true
