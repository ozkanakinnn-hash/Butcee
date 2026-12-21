extends RefCounted
## Offline calendar, quests, achievements and cosmetic inventory. All rewards
## are gameplay currency only, and do not touch the advertising receipt ledger.
const LOGIN_GOLD := [100,150,0,250,0,400,0]
const LOGIN_TOKEN := [0,0,3,0,5,0,0]
const METRICS := ["served","tips","perfect","event_served","days","upgrades","best_streak"]
const TASKS := [
	{"id":"d_serve","period":"daily","metric":"served","goal":5,"gold":50,"tokens":0,"tr":"5 siparişi teslim et","en":"Serve 5 orders"},
	{"id":"d_perfect","period":"daily","metric":"perfect","goal":3,"gold":35,"tokens":0,"tr":"3 kusursuz sipariş","en":"3 perfect orders"},
	{"id":"d_tips","period":"daily","metric":"tips","goal":30,"gold":30,"tokens":0,"tr":"30 altın bahşiş","en":"Earn 30 gold in tips"},
	{"id":"w_serve","period":"weekly","metric":"served","goal":35,"gold":200,"tokens":0,"tr":"35 siparişi teslim et","en":"Serve 35 orders"},
	{"id":"w_days","period":"weekly","metric":"days","goal":5,"gold":150,"tokens":0,"tr":"5 oyun günü bitir","en":"Finish 5 shop days"},
	{"id":"w_perfect","period":"weekly","metric":"perfect","goal":20,"gold":100,"tokens":2,"tr":"20 kusursuz sipariş","en":"20 perfect orders"},
	{"id":"a_serve","period":"lifetime","metric":"served","goal":100,"gold":300,"tokens":0,"tr":"Waffle ustası: 100 teslimat","en":"Waffle master: 100 orders"},
	{"id":"a_streak","period":"lifetime","metric":"best_streak","goal":5,"gold":100,"tokens":2,"tr":"Kusursuz seri: 5","en":"Perfect streak: 5"},
	{"id":"a_upgrade","period":"lifetime","metric":"upgrades","goal":12,"gold":250,"tokens":0,"tr":"12 geliştirme aç","en":"Unlock 12 upgrades"},
	{"id":"a_event","period":"lifetime","metric":"event_served","goal":10,"gold":150,"tokens":2,"tr":"10 etkinlik siparişi","en":"10 event orders"},
	{"id":"a_days","period":"lifetime","metric":"days","goal":50,"gold":400,"tokens":3,"tr":"50 oyun günü tamamla","en":"Complete 50 shop days"},
	{"id":"a_master","period":"lifetime","metric":"days","goal":100,"gold":600,"tokens":5,"tr":"100 günlük waffle ustası","en":"100-day waffle master"}
]
# Free base theme and purchasable cosmetic groups. No gameplay bonuses or
# real-money billing; future store SKUs intentionally unconfigured.
const COSMETICS := [
	{"id":"wall_classic","group":"wall","tr":"Klasik duvar","en":"Classic wall","gold":0,"tokens":0,"color":"ffffff"},
	{"id":"wall_rose","group":"wall","tr":"Gül pembesi","en":"Rose wall","gold":220,"tokens":6,"color":"d98187"},
	{"id":"wall_mint","group":"wall","tr":"Nane yeşili","en":"Mint wall","gold":260,"tokens":7,"color":"8ed7b0"},
	{"id":"counter_classic","group":"counter","tr":"Bal rengi ahşap","en":"Honey oak","gold":0,"tokens":0,"color":"ffffff"},
	{"id":"counter_walnut","group":"counter","tr":"Ceviz tezgâh","en":"Walnut counter","gold":320,"tokens":8,"color":"764b3c"},
	{"id":"counter_berry","group":"counter","tr":"Çilek kreması","en":"Berry cream counter","gold":350,"tokens":9,"color":"e0a0a3"},
	{"id":"light_classic","group":"light","tr":"Sıcak ışık","en":"Warm light","gold":0,"tokens":0,"color":"ffd58a"},
	{"id":"light_pink","group":"light","tr":"Pembe ambiyans","en":"Pink glow","gold":180,"tokens":5,"color":"ffc4df"},
	{"id":"light_blue","group":"light","tr":"Serin ambiyans","en":"Cool glow","gold":200,"tokens":5,"color":"b3e3ff"},
	{"id":"sign_classic","group":"sign","tr":"Waffle Ustası","en":"Waffle Master","gold":0,"tokens":0,"color":"d28743"},
	{"id":"sign_garden","group":"sign","tr":"Bahçe tabelası","en":"Garden sign","gold":240,"tokens":6,"color":"4f9368"},
	{"id":"sign_gift","group":"sign","tr":"Altın yıldız tabelası","en":"Golden star sign","gold":0,"tokens":0,"color":"edb943","gift":true},
	{"id":"decor_plain","group":"decor","tr":"Sade","en":"Plain","gold":0,"tokens":0,"color":"ffffff"},
	{"id":"decor_bunting","group":"decor","tr":"Festival süsleri","en":"Festival garland","gold":160,"tokens":4,"color":"e8a7cf"},
	{"id":"decor_plants","group":"decor","tr":"Bitki köşeleri","en":"Green corners","gold":180,"tokens":5,"color":"80b782"},
	{"id":"wall_amber","group":"wall","tr":"Kehribar duvar","en":"Amber wall","gold":300,"tokens":8,"color":"e6b46d"},
	{"id":"counter_marble","group":"counter","tr":"Krem mermer","en":"Cream marble","gold":420,"tokens":10,"color":"eee4d3"},
	{"id":"light_gold","group":"light","tr":"Altın lambalar","en":"Golden lamps","gold":260,"tokens":7,"color":"ffe3a1"},
	{"id":"sign_cocoa","group":"sign","tr":"Kakao tabelası","en":"Cocoa sign","gold":310,"tokens":8,"color":"5b3023"},
	{"id":"decor_stars","group":"decor","tr":"Yıldız süsleri","en":"Star garland","gold":240,"tokens":6,"color":"ffd574"}
]
const BASE := {"wall":"wall_classic","counter":"counter_classic","light":"light_classic","sign":"sign_classic","decor":"decor_plain"}

static func metrics() -> Dictionary:
	var result := {}
	for key in METRICS:
		result[key]=0
	return result

static func fresh() -> Dictionary:
	return {"date":"","week":"","login_date":"","login_cycle":0,"login_gold_claimed":0,"login_bonus_date":"",
		"daily":metrics(),"weekly":metrics(),"lifetime":metrics(),
		"daily_claimed":[],"weekly_claimed":[],"lifetime_claimed":[],
		"streak":0,"owned":BASE.values(),"equipped":BASE.duplicate(true),
		"sound":true,"music":true,"voice":false,"sfx_volume":80,"music_volume":45,"voice_volume":85,"quality":"high","active_event":""}

static func valid_date(date: String) -> bool:
	if date.length()!=10 or date.substr(4,1)!="-" or date.substr(7,1)!="-":
		return false
	var parts:=date.split("-")
	if parts.size()!=3 or not parts[0].is_valid_int() or not parts[1].is_valid_int() or not parts[2].is_valid_int():
		return false
	var y:=int(parts[0]); var m:=int(parts[1]); var d:=int(parts[2])
	if y<1970 or y>2199 or m<1 or m>12 or d<1:
		return false
	var days: Array=[31,29 if y%4==0 and (y%100!=0 or y%400==0) else 28,31,30,31,30,31,31,30,31,30,31]
	return d<=int(days[m-1]) and date=="%04d-%02d-%02d" % [y,m,d]

static func week_key(date: String) -> String:
	if not valid_date(date): return ""
	var seconds:=int(Time.get_unix_time_from_datetime_string(date+"T00:00:00"))
	var weekday:=int(Time.get_datetime_dict_from_unix_time(seconds).weekday)
	return Time.get_date_string_from_unix_time(seconds-((weekday+6)%7)*86400)

static func event_for(date: String) -> String:
	if not valid_date(date): return ""
	var month:=int(date.substr(5,2));var day:=int(date.substr(8,2))
	if month==12 and day>=20 or month==1 and day<=7: return "winter"
	if month==2 and day>=10 and day<=17: return "love"
	if month==6 and day>=20 or month in [7,8]: return "summer"
	return ""

static func event_name(event: String, english: bool) -> String:
	match event:
		"winter": return "Winter celebration" if english else "Kış şenliği"
		"love": return "Berry hearts festival" if english else "Sevgi festivali"
		"summer": return "Summer festival" if english else "Yaz festivali"
	return "No seasonal event" if english else "Etkinlik yok"

static func task(id: String) -> Dictionary:
	for item in TASKS:
		if item.id==id: return item
	return {}

static func progress(e: Dictionary, item: Dictionary) -> int:
	return int(e[item.period].get(item.metric,0))

static func claimed(e: Dictionary, item: Dictionary) -> bool:
	return item.id in e[item.period+"_claimed"]

static func _grant_task(s: Dictionary, item: Dictionary) -> bool:
	var e: Dictionary=s.engagement
	if claimed(e,item) or progress(e,item)<int(item.goal):
		return false
	e[item.period+"_claimed"].append(item.id)
	s.gold+=int(item.gold)
	s.tokens+=int(item.tokens)
	return true

static func sync(s: Dictionary,date: String) -> bool:
	# Currency and calendar changes are blocked during service. A finished
	# unclaimed task is banked before its period is reset.
	var e: Dictionary=s.engagement
	if s.phase not in ["shop","summary"] or not valid_date(date) or date<=str(e.date):
		return false
	var week:=week_key(date)
	for item in TASKS:
		if item.period=="daily" or item.period=="weekly" and not str(e.week).is_empty() and week!=e.week:
			_grant_task(s,item)
	e.daily=metrics(); e.daily_claimed=[]
	if week!=e.week:
		e.weekly=metrics(); e.weekly_claimed=[]
	e.date=date; e.week=week
	e.active_event=event_for(date)
	return true

static func login_available(s: Dictionary,date: String) -> bool:
	var e: Dictionary=s.engagement
	return s.phase in ["shop","summary"] and valid_date(date) and date>=str(e.date) and date>str(e.login_date)

static func claim_login(s: Dictionary,date: String) -> bool:
	if not login_available(s,date): return false
	sync(s,date)
	var e: Dictionary=s.engagement
	var i:=int(e.login_cycle)%7
	var gold_reward:int=LOGIN_GOLD[i]
	s.gold+=gold_reward
	s.tokens+=LOGIN_TOKEN[i]
	if i==6:
		if not "sign_gift" in e.owned: e.owned.append("sign_gift")
		else: s.gold+=200;gold_reward+=200
	e.login_cycle=(i+1)%7
	e.login_date=date
	e.login_gold_claimed=gold_reward
	return true

static func claim_task(s: Dictionary,id: String,date: String) -> bool:
	if s.phase not in ["shop","summary"] or not valid_date(date) or date<str(s.engagement.date):
		return false
	sync(s,date)
	var item:=task(id)
	return not item.is_empty() and _grant_task(s,item)

static func record(e: Dictionary, metric: String, amount: int=1) -> void:
	if not metric in METRICS or amount<0: return
	for period in ["daily","weekly","lifetime"]:
		e[period][metric]=int(e[period][metric])+amount

static func reset_streak(e: Dictionary) -> void:
	e.streak=0

static func record_service(e: Dictionary, tip: int, perfect: bool, event_order: bool) -> void:
	record(e,"served");record(e,"tips",maxi(0,tip))
	if event_order: record(e,"event_served")
	if not perfect:
		reset_streak(e)
		return
	record(e,"perfect")
	e.streak+=1
	for period in ["daily","weekly","lifetime"]:
		e[period].best_streak=maxi(int(e[period].best_streak),int(e.streak))

static func cosmetic(id: String) -> Dictionary:
	for item in COSMETICS:
		if item.id==id:return item
	return {}

static func equipped_color(e: Dictionary,group: String) -> Color:
	var item:=cosmetic(str(e.equipped.get(group,"")))
	return Color(item.get("color","ffffff"))

static func can_buy(s: Dictionary,id: String,currency: String) -> bool:
	var item:=cosmetic(id)
	return s.phase=="shop" and currency in ["gold","tokens"] and not item.is_empty() and not item.get("gift",false) and not id in s.engagement.owned and int(item[currency])>0 and s[currency]>=int(item[currency])

static func purchase(s: Dictionary,id: String,currency: String) -> bool:
	if not can_buy(s,id,currency):return false
	var item:=cosmetic(id)
	s[currency]-=int(item[currency]);s.engagement.owned.append(id)
	return true

static func equip(s: Dictionary,id: String) -> bool:
	var item:=cosmetic(id)
	if s.phase!="shop" or item.is_empty() or not id in s.engagement.owned or s.engagement.equipped.get(item.group)==id:
		return false
	s.engagement.equipped[item.group]=id
	return true

static func validate(e: Dictionary) -> bool:
	var base:=fresh()
	for k in base:
		if not e.has(k):return false
		if typeof(e[k])!=typeof(base[k]) and not (typeof(base[k])==TYPE_INT and typeof(e[k])==TYPE_FLOAT):return false
	for k in ["sfx_volume","music_volume","voice_volume"]:
		if e[k]<0 or e[k]>100:return false
		e[k]=int(e[k])
	if not e.quality in ["low","medium","high"]:return false
	for k in ["date","login_date","week","login_bonus_date"]:
		if not str(e[k]).is_empty() and not valid_date(str(e[k])):return false
	if not str(e.login_date).is_empty() and str(e.login_date)>str(e.date):return false
	if not str(e.date).is_empty() and e.week!=week_key(str(e.date)):return false
	if int(e.login_gold_claimed) not in [0,100,150,200,250,400] or (not str(e.login_bonus_date).is_empty() and str(e.login_bonus_date)>str(e.login_date)):return false
	e.login_gold_claimed=int(e.login_gold_claimed)
	if int(e.login_cycle)<0 or int(e.login_cycle)>6 or int(e.streak)<0:return false
	if not str(e.active_event) in ["","winter","love","summer"]:return false
	for period in ["daily","weekly","lifetime"]:
		for metric in METRICS:
			var v:Variant=e[period].get(metric,-1)
			if not typeof(v) in [TYPE_INT,TYPE_FLOAT] or v<0:return false
			e[period][metric]=int(v)
		for id in e[period+"_claimed"]:
			var item:=task(str(id))
			if item.is_empty() or item.period!=period:return false
	for id in e.owned:
		if cosmetic(str(id)).is_empty():return false
	for group in BASE:
		var id:String=str(e.equipped.get(group,""))
		if not BASE[group] in e.owned or not id in e.owned or cosmetic(id).get("group","")!=group:return false
	e.login_cycle=int(e.login_cycle);e.streak=int(e.streak)
	return true
