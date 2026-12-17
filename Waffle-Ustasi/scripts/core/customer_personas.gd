extends RefCounted
## Original profile definitions. Visual preferences and relationships never grant money.
static var definitions:Dictionary=JSON.parse_string(FileAccess.get_file_as_string("res://data/customer_personas.json"))
const MAX_COUNT:=1000000
const MAX_AFFINITY:=8
const EVENT_NAMES={"after_school":{"tr":"Okul çıkışı","en":"After school"},"tour_group":{"tr":"Turist grubu","en":"Tour group"}}
const GROUP_IDS={"after_school":["child","student","quick","parent"],"tour_group":["traveler","tourist","photographer","special_guest"]}
static func get_persona(id:String)->Dictionary:
	return definitions.get(id,{})
static func from_order(order:Dictionary)->String:
	var id:=str(order.get("profile",""))
	return id if definitions.has(id) and order.get("kind","")!="nonpayer" else ""
static func line(id:String,event:String,english:bool=false)->String:
	return str(get_persona(id).get("lines",{}).get(event,{}).get("en" if english else "tr",""))
static func fresh_record()->Dictionary:
	return {"visits":0,"served":0,"affinity":0,"favorite":"","last_day":0}
static func record_visit(history:Dictionary,id:String,day:int)->bool:
	if not definitions.has(id):return false
	var record:Dictionary=history.get(id,fresh_record())
	var returning:=int(record.affinity)>=2 and int(record.last_day)<day
	record.visits=mini(MAX_COUNT,int(record.visits)+1)
	record.last_day=day
	history[id]=record
	return returning
static func record_service(history:Dictionary,id:String,recipe_id:String,correct:bool)->void:
	if not definitions.has(id):return
	var record:Dictionary=history.get(id,fresh_record())
	if correct:
		record.served=mini(MAX_COUNT,int(record.served)+1)
		record.visits=maxi(int(record.visits),int(record.served))
		record.affinity=mini(MAX_AFFINITY,int(record.affinity)+1)
		record.favorite=recipe_id
	else:record.affinity=maxi(0,int(record.affinity)-1)
	history[id]=record
static func record_miss(history:Dictionary,id:String)->void:
	if history.has(id):history[id].affinity=maxi(0,int(history[id].affinity)-1)
static func favorite(history:Dictionary,id:String)->String:
	var record:Dictionary=history.get(id,{})
	return str(record.get("favorite","")) if int(record.get("affinity",0))>=2 else ""
static func event_name(style:String,english:bool=false)->String:
	return str(EVENT_NAMES.get(style,{}).get("en" if english else "tr",""))
static func group_ids(style:String)->Array:
	return GROUP_IDS.get(style,[])

static func featured(day:int)->String:
	if day>=9 and (day-9)%18==0:return "vip"
	if day>=16 and (day-16)%23==0:return "special_guest"
	return ""

static var global_voice_index:Dictionary=JSON.parse_string(FileAccess.get_file_as_string("res://data/voice_global.json")) if FileAccess.file_exists("res://data/voice_global.json") else {}
static func localized_line(id:String,event:String,locale:String)->String:
	if locale in ["tr","en"]:return line(id,event,locale=="en")
	var entry:Dictionary=global_voice_index.get("profiles",{}).get(id,{}).get(locale,{}).get("clips",{}).get(event,{})
	return str(entry.get("text",line(id,event,true)))
