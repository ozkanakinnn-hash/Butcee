extends RefCounted
const MODEL = preload("res://scripts/core/game_state.gd")
const PATH := "user://waffle-save.json"
var path: String
var validator:=MODEL.new()
var defaults:Dictionary=validator.fresh()

static func whole(value:Variant,minimum:int=0)->bool:
	return typeof(value) in [TYPE_INT,TYPE_FLOAT] and is_finite(float(value)) and float(value)==floorf(float(value)) and value>=minimum and float(value)<9007199254740992.0

func _init(custom_path: String = PATH) -> void:
	path = custom_path

func save(state: Dictionary) -> bool:
	var temp := path + ".tmp"
	var file := FileAccess.open(temp,FileAccess.WRITE)
	if file == null:
		return false
	file.store_string(JSON.stringify(state))
	file.flush()
	file.close()
	var target := ProjectSettings.globalize_path(path)
	var backup := target + ".bak"
	# Keep previous complete file until new content has been closed.
	if not _decode(path).is_empty():
		var backup_temp:=backup+".tmp"
		if DirAccess.copy_absolute(target,backup_temp) != OK:
			return false
		if DirAccess.rename_absolute(backup_temp,backup) != OK:
			return false
	return DirAccess.rename_absolute(ProjectSettings.globalize_path(temp),target) == OK

func _decode(candidate: String) -> Dictionary:
	if not FileAccess.file_exists(candidate):
		return {}
	var json := JSON.new()
	if json.parse(FileAccess.get_file_as_string(candidate)) != OK:
		return {}
	var parsed: Variant = json.data
	if not parsed is Dictionary or not whole(parsed.get("schema",0),1) or int(parsed.get("schema",0)) not in [1,2,MODEL.SCHEMA]:
		return {}
	var historical_menu:bool=not parsed.has("counter_menu")
	var defaults_copy:Dictionary=defaults.duplicate(true)
	if int(parsed.schema)<MODEL.SCHEMA:
		for key in defaults_copy:
			if not parsed.has(key):
				parsed[key]=defaults_copy[key]
		if int(parsed.schema)==1:
			for plate in parsed.get("plates",[]):
				if plate is Dictionary:
					plate["kind"]="waffle"
					plate["packed"]=false
		# Backfill historically known unlocks and completed days, not unknown sales.
		if not parsed.get("upgrades",[]) is Array:return {}
		parsed.engagement=defaults_copy.engagement
		parsed.engagement.lifetime.upgrades=parsed.upgrades.size()
		parsed.engagement.lifetime.days=maxi(0,int(parsed.get("day",1))-1+(1 if parsed.get("phase","")=="summary" else 0))
		parsed.schema=MODEL.SCHEMA
	# v0.7 fields are optional in historical schema-3 saves; preserve active orders.
	if historical_menu:
		parsed.counter_menu=[]
		parsed.legacy_counter=parsed.get("phase","") in ["day","closing"]
	for key in ["cash_due","legacy_counter","fruit_board","day_ledger","meal_payments","melt","reputation","traffic","service_history","customer_history","expansion","day_duration","ad_bonus_day","qa_coupon_used"]:
		if not parsed.has(key):parsed[key]=defaults_copy[key]
	if not parsed.get("customer_history",{}) is Dictionary:parsed.customer_history={}
	validator.migrate_retired(parsed)
	validator.state=parsed
	parsed.expansion=MODEL.Expansion.normalize(parsed.expansion,validator)
	for key in defaults_copy:
		if not parsed.has(key) or typeof(parsed[key]) != typeof(defaults_copy[key]) and not (typeof(parsed[key]) in [TYPE_FLOAT,TYPE_INT] and typeof(defaults_copy[key]) in [TYPE_FLOAT,TYPE_INT]):
			return {}
		if typeof(defaults_copy[key]) == TYPE_INT:
			if not whole(parsed[key]):return {}
			parsed[key] = int(parsed[key])
		elif typeof(defaults_copy[key])==TYPE_FLOAT and not is_finite(float(parsed[key])):
			return {}
	if parsed.ad_bonus_day>parsed.day:return {}
	if parsed.cash_due<0 or parsed.counter_menu.size()>MODEL.MENU_LIMIT or parsed.gold < 0 or parsed.tokens < 0 or parsed.day < 1 or not parsed.phase in ["day","shop","closing","summary"]:
		return {}
	if parsed.reputation>100 or parsed.service_history.size()>3:return {}
	for value in parsed.service_history:
		if not typeof(value) in [TYPE_FLOAT,TYPE_INT] or not is_finite(float(value)) or value<0 or value>1:return {}
	# Optional schema-3 relationship metadata. Malformed cosmetic data is discarded,
	# never a reason to erase an otherwise valid wallet or active order.
	var history:Dictionary={}
	for id in parsed.customer_history:
		var record:Variant=parsed.customer_history[id]
		if not MODEL.Personas.definitions.has(id) or not record is Dictionary:continue
		var valid:=true
		for key in ["visits","served","affinity","last_day"]:
			if not whole(record.get(key,-1)):valid=false
		if not valid or record.served>record.visits or record.visits>MODEL.Personas.MAX_COUNT or record.affinity>MODEL.Personas.MAX_AFFINITY or record.last_day>parsed.day:continue
		var favorite:Variant=record.get("favorite","")
		if not favorite is String or (not favorite.is_empty() and validator.recipe(favorite).is_empty()):continue
		history[id]={"visits":int(record.visits),"served":int(record.served),"affinity":int(record.affinity),"last_day":int(record.last_day),"favorite":favorite}
	parsed.customer_history=history
	if not parsed.traffic.is_empty():
		for key in ["target","arrived","blocked","attempted"]:
			if not whole(parsed.traffic.get(key,-1)) or parsed.traffic[key]>64:return {}
			parsed.traffic[key]=int(parsed.traffic[key])
		if parsed.traffic.target<4 or parsed.traffic.target>48 or parsed.traffic.attempted>parsed.traffic.target or parsed.traffic.blocked>parsed.traffic.attempted:return {}
		if not parsed.traffic.get("type","") in MODEL.TRAFFIC_TYPES:return {}
		for key in ["group_pending","group_serial"]:
			if not whole(parsed.traffic.get(key,0)) or int(parsed.traffic.get(key,0))>1:parsed.traffic[key]=0
			elif parsed.traffic.has(key):parsed.traffic[key]=int(parsed.traffic[key])
		for key in ["last_profile","last_recipe","last_incident"]:
			if not parsed.traffic.get(key,null) is String:return {}
	# Earlier versions could run longer days. Never grant extra time during migration.
	parsed.day_duration=clampf(float(parsed.get("day_duration",MODEL.DAY_SECONDS)),MODEL.DAY_SECONDS,300.0)
	parsed.time=clampf(float(parsed.time),0.0,parsed.day_duration)
	parsed.closing=clampf(float(parsed.closing),0.0,MODEL.LAST_ORDERS_SECONDS)
	if parsed.phase=="day" and parsed.time<=MODEL.LAST_ORDERS_SECONDS:
		parsed.phase="closing"
		parsed.closing=parsed.time
		parsed.time=0.0
	if parsed.meal_payments.size()>4 or (not parsed.meal_payments.is_empty() and not parsed.phase in ["day","closing"]):return {}
	var receipt_ids:Dictionary={}
	for receipt in parsed.meal_payments:
		if not receipt is Dictionary or not whole(receipt.get("order_id",0),1) or not whole(receipt.get("amount",-1),1):return {}
		var oid:=int(receipt.order_id)
		var timer:Variant=receipt.get("time",null)
		if receipt_ids.has(oid) or not typeof(timer) in [TYPE_FLOAT,TYPE_INT] or not is_finite(float(timer)) or timer<=0 or timer>MODEL.PAYMENT_DELAY+0.0001:return {}
		receipt_ids[oid]=true
		receipt.order_id=oid
		receipt.amount=int(receipt.amount)
		# Optional view data is never allowed to change the receipt or its amount.
		var actor:Variant=receipt.get("actor",{})
		var food:Variant=receipt.get("food",{})
		if not actor is Dictionary or not whole(actor.get("portrait",-1)) or not actor.get("voice",null) is String or not food is Dictionary or not food.get("base",false) is bool or not food.get("items",null) is Array or not food.get("kind","") in ["waffle","drink","sundae"] or not food.get("packed",null) is bool:
			receipt.erase("actor");receipt.erase("food")
		else:
			actor.id=oid
			actor.portrait=clampi(int(actor.portrait),0,27)
			if actor.has("profile"):actor.profile=MODEL.Personas.from_order(actor)
			if actor.has("returning") and not actor.returning is bool:actor.returning=false
			if not food.items.all(func(id):return id is String and not validator.ingredient(id).is_empty()):
				receipt.erase("food");receipt.erase("actor")
			elif food.has("sauce_paths"):
				# Standard render is enough when resuming; custom paths are not monetary data.
				food.erase("sauce_paths")
	# Older saves carry no opening/closing balance snapshot. Do not fabricate one.
	var ledger:Dictionary=parsed.day_ledger
	if not ledger.is_empty():
		for key in ["day","opening_gold","closing_gold"]:
			var value:Variant=ledger.get(key,null)
			if not typeof(value) in [TYPE_INT,TYPE_FLOAT] or not is_finite(float(value)) or float(value)!=floorf(float(value)) or value<(-1 if key!="day" else 1):return {}
			ledger[key]=int(value)
		if ledger.day!=parsed.day or parsed.phase=="shop" or (parsed.phase=="summary" and ledger.closing_gold<0) or (parsed.phase in ["day","closing"] and ledger.closing_gold!=-1):return {}
	for key in ["voice","sfx_volume","music_volume","voice_volume","quality","login_gold_claimed","login_bonus_date"]:
		if not parsed.engagement.has(key):parsed.engagement[key]=defaults_copy.engagement[key]
	if not parsed.language in ["tr","en","es","de","pt_BR","fr","ar"] or parsed.satisfaction<0 or parsed.satisfaction>100 or parsed.ad_count<0 or parsed.ad_count>MODEL.AD_LIMIT:return {}
	if (not parsed.ad_date.is_empty() and not MODEL.Engagement.valid_date(parsed.ad_date)) or (parsed.ad_date.is_empty() and parsed.ad_count>0):return {}
	var receipts:Dictionary={}
	for receipt in parsed.ad_receipts:
		if not receipt is String or receipt.is_empty() or receipts.has(receipt):return {}
		receipts[receipt]=true
	var known_upgrades:Dictionary={}
	for id in parsed.upgrades:
		if not id is String or validator.upgrade(id).is_empty() or known_upgrades.has(id):return {}
		known_upgrades[id]=true
	# JSON numbers can be fractional or malformed. Reject corrupt inventory
	# before any arithmetic, rather than silently losing gold or crashing prep.
	for id in parsed.stock:
		if not id is String or validator.ingredient(id).is_empty() or not whole(parsed.stock[id]) or parsed.stock[id]>10:return {}
		parsed.stock[id]=int(parsed.stock[id])
		if not parsed.fruit_work.has(id):parsed.fruit_work[id]=0
	for id in parsed.fruit_work:
		if not id is String or validator.ingredient(id).is_empty() or not whole(parsed.fruit_work[id]) or parsed.fruit_work[id]>3:return {}
		parsed.fruit_work[id]=int(parsed.fruit_work[id])
	if not parsed.incident.is_empty():
		var incident:Dictionary=parsed.incident
		if not incident.get("kind","") in ["help","thief","payment"]:return {}
		for key in ["time","max_time"]:
			var value:Variant=incident.get(key,null)
			if not typeof(value) in [TYPE_INT,TYPE_FLOAT] or not is_finite(float(value)) or value<=0:return {}
		if incident.time>incident.max_time:return {}
		if incident.kind=="payment" and (not whole(incident.get("price",-1)) or not whole(incident.get("tip",0)) or not incident.get("discounted",false) is bool):return {}
	if parsed.phase in ["day","closing"]:
		if parsed.plates.size()<1 or parsed.plates.size()>2 or parsed.irons.size()<1 or parsed.irons.size()>2:return {}
		for plate in parsed.plates:
			if not plate is Dictionary or not plate.get("base",null) is bool or not plate.get("items",null) is Array or not plate.get("kind","") in ["waffle","drink","sundae"] or not plate.get("packed",null) is bool:return {}
		for plate in parsed.plates:
			if not plate.has("placed"):plate.placed=plate.base
			if not plate.has("folded"):plate.folded=false
			if not plate.placed is bool or not plate.folded is bool:return {}
			if plate.folded and (not plate.base or plate.packed or plate.kind!="waffle"):return {}
			var paths:Variant=plate.get("sauce_paths",{})
			if not paths is Dictionary:return {}
			for id in paths:
				if not id in plate.items or validator.ingredient(str(id)).get("group","") not in ["spread","sauce"] or not paths[id] is Array or not MODEL.valid_sauce_path(paths[id]):return {}
		for iron in parsed.irons:
			if not iron is Dictionary or not iron.get("phase","") in ["empty","batter","cooking","ready","burnt"] or not typeof(iron.get("elapsed",null)) in [TYPE_FLOAT,TYPE_INT]:return {}
		for order in parsed.orders:
			if not order is Dictionary or not order.has("id") or not order.has("recipe") or not typeof(order.get("patience",null)) in [TYPE_FLOAT,TYPE_INT] or not typeof(order.get("max_patience",null)) in [TYPE_FLOAT,TYPE_INT]:return {}
		var order_ids:Dictionary={}
		for order in parsed.orders:
			var oid:Variant=order.id
			if not typeof(oid) in [TYPE_INT,TYPE_FLOAT] or not is_finite(float(oid)) or float(oid)!=floorf(float(oid)) or oid<=0 or order_ids.has(int(oid)) or receipt_ids.has(int(oid)):return {}
			order_ids[int(oid)]=true
			if not order.get("recipe",null) is String or validator.recipe(order.recipe).is_empty():return {}
			var side:Variant=order.get("side_recipe","")
			if not side is String:return {}
			if not side.is_empty():
				var main:=validator.recipe(order.recipe)
				var secondary:=validator.recipe(side)
				if main.get("kind","waffle")!="waffle" or secondary.get("kind","") not in ["drink","sundae"] or order.get("kind","")=="nonpayer":return {}
			if order.has("profile") and not order.get("profile","") is String:order.erase("profile")
			if order.has("returning") and not order.returning is bool:order.returning=false
			if order.has("group_id") and (not whole(order.group_id) or int(order.group_id)>1):order.group_id=0
			var arrival:Variant=order.get("arrival",0.0)
			if not typeof(arrival) in [TYPE_INT,TYPE_FLOAT] or not is_finite(float(arrival)) or arrival<0 or arrival>MODEL.ARRIVAL_SECONDS+0.0001:return {}
			var delivered:Variant=order.get("delivered",{})
			if not delivered is Dictionary:return {}
			var parts:=validator.order_components(order)
			if delivered.size()>=parts.size():return {}
			for key in delivered:
				if not parts.has(key) or not delivered[key] is Dictionary:return {}
				var entry:Dictionary=delivered[key]
				var discount:Variant=entry.get("discount",-1)
				var price:Variant=entry.get("price",-1)
				if not typeof(discount) in [TYPE_INT,TYPE_FLOAT] or float(discount)!=floorf(float(discount)) or int(discount) not in [0,MODEL.MISSING_DISCOUNT,MODEL.INCORRECT_DISCOUNT]:return {}
				if not typeof(price) in [TYPE_INT,TYPE_FLOAT] or price!=MODEL.discounted_price(int(validator.recipe(parts[key]).price),int(discount)):return {}
	validator.state=parsed
	if parsed.phase in ["day","closing"]:
		for order in parsed.orders:
			var side:String=str(order.get("side_recipe",""))
			if not side.is_empty():
				var rec:=validator.recipe(side)
				for required in rec.get("requires",[]):
					if not validator.owned(required):return {}
				for id in rec.items:
					if not validator.unlocked(validator.ingredient(id)):return {}
	var melt_id:Variant=parsed.melt.get("id",null)
	var melt_time:Variant=parsed.melt.get("time",null)
	if not melt_id is String or not typeof(melt_time) in [TYPE_FLOAT,TYPE_INT] or not is_finite(float(melt_time)) or melt_time<0 or melt_time>1.6:return {}
	if not melt_id.is_empty() and (not parsed.stock.has(melt_id) or validator.ingredient(melt_id).get("group","") not in ["spread","sauce"]):return {}
	var board:Variant=parsed.fruit_board.get("id",null)
	if not board is String:return {}
	if not board.is_empty():
		if validator.ingredient(board).get("group","")!="fruit" or not parsed.stock.has(board) or validator.owned("auto_fruit"):return {}
		var cuts:Variant=parsed.fruit_work.get(board,-1)
		if not typeof(cuts) in [TYPE_INT,TYPE_FLOAT] or float(cuts)!=floorf(float(cuts)) or cuts<0 or cuts>validator.slice_goal():return {}
	var chosen:Array=parsed.counter_menu
	var seen:Dictionary={}
	for id in chosen:
		if not id is String or seen.has(id) or validator.ingredient(id).is_empty() or not validator.unlocked(validator.ingredient(id)):return {}
		seen[id]=true
	if not MODEL.Engagement.validate(parsed.engagement):
		return {}
	return parsed

func load_state() -> Dictionary:
	var primary := _decode(path)
	if not primary.is_empty():
		return primary
	return _decode(path+".bak")

func exists() -> bool:
	return FileAccess.file_exists(path) or FileAccess.file_exists(path+".bak")
