extends RefCounted
## Optional bounded progression metadata. No client upload, purchase or ad grant.
const MAX_RECIPES:=80
const MAX_NAME:=24
const CHALLENGES:={
	"classic":{"day":1,"seed":27451,"unlock":1,"tr":"Klasik 120 saniye","en":"Classic 120 seconds"},
	"rush":{"day":22,"seed":81915,"unlock":12,"tr":"Yoğun servis","en":"Rush hour"},
	"master":{"day":100,"seed":102044,"unlock":101,"tr":"Usta sınavı","en":"Master trial"}
}
const BADGES:={
	"five":{"tr":"Beş kusursuz servis","en":"Five perfect orders"},
	"festival":{"tr":"Festival ustası","en":"Festival master"},
	"collector":{"tr":"Tarif kâşifi","en":"Recipe explorer"},
	"master":{"tr":"Yüz gün ustası","en":"100-day master"},
	"record":{"tr":"Rekor sahibi","en":"Record holder"},
	"artist":{"tr":"İmza waffle","en":"Signature waffle"}
}
static func fresh()->Dictionary:
	return {"signature":{},"collection":{},"best":{"sales":0,"served":0,"net":0},"badges":[],"challenges":{},"mastery":0,"festival_days":0}
static func whole(x:Variant,hi:int=1000000000)->bool:
	return typeof(x) in [TYPE_INT,TYPE_FLOAT] and is_finite(float(x)) and x>=0 and x<=hi and float(x)==floorf(float(x))
static func signature(name_:String,food:Dictionary,model:RefCounted)->Dictionary:
	var name:=name_.strip_edges().replace("\n"," ").replace("\r"," ").replace("\t"," ")
	if name.is_empty() or name.length()>MAX_NAME or food.get("kind","")!="waffle" or not food.get("base",false):return {}
	var ids:Array=[]
	for id in food.get("items",[]):
		var item:Dictionary=model.ingredient(str(id))
		if item.is_empty() or not model.unlocked(item) or id in ids or not item.group in ["fruit","spread","sauce","extra"]:return {}
		ids.append(id)
	if ids.is_empty() or ids.size()>4:return {}
	var paths:Dictionary={}
	var source:Variant=food.get("sauce_paths",{})
	if not source is Dictionary:source={}
	for id in source:
		if not id in ids:continue
		var raw:Variant=source[id]
		if not raw is Array:continue
		var points:Array=[]
		for pair in raw.slice(0,32):
			if pair is Array and pair.size()==2 and typeof(pair[0]) in [TYPE_INT,TYPE_FLOAT] and typeof(pair[1]) in [TYPE_INT,TYPE_FLOAT] and is_finite(float(pair[0])) and is_finite(float(pair[1])):
				points.append([clampf(float(pair[0]),-1,1),clampf(float(pair[1]),-1,1)])
		if not points.is_empty():paths[id]=points
	return {"name":name,"items":ids,"sauce_paths":paths}
static func badge(p:Dictionary,id:String)->void:
	if id in BADGES and not id in p.badges:p.badges.append(id)
static func collect(p:Dictionary,id:String)->void:
	if id.is_empty():return
	if p.collection.has(id):p.collection[id]=mini(999999,int(p.collection[id])+1)
	elif p.collection.size()<MAX_RECIPES:p.collection[id]=1
	if p.collection.size()>=10:badge(p,"collector")
static func record_day(p:Dictionary,s:Dictionary,report:Dictionary)->void:
	var new_record:=false
	for key in ["sales","served","net"]:
		if int(report[key])>int(p.best[key]):p.best[key]=int(report[key]);new_record=true
	if new_record and int(report.served)>0:badge(p,"record")
	if int(s.engagement.lifetime.best_streak)>=5:badge(p,"five")
	if not str(s.engagement.active_event).is_empty() and int(report.served)>0:
		p.festival_days=mini(999999,int(p.festival_days)+1)
		if p.festival_days>=3:badge(p,"festival")
	if int(s.day)>=100:
		p.mastery=mini(999999,int(s.day)-99);badge(p,"master")
static func record_challenge(p:Dictionary,id:String,report:Dictionary)->bool:
	if not CHALLENGES.has(id):return false
	var score:=maxi(0,int(report.served)*100+int(report.sales)+int(report.satisfaction)-int(report.missed)*25-int(report.waste)*10)
	var previous:Dictionary=p.challenges.get(id,{})
	if not previous.is_empty() and score<=int(previous.score):return false
	p.challenges[id]={"score":score,"served":int(report.served),"sales":int(report.sales),"satisfaction":int(report.satisfaction)}
	return true
static func festival_for(day:int,calendar_event:String)->String:
	if not calendar_event.is_empty():return calendar_event
	if day>=14 and day%14==0:return ["love","summer","winter"][(int(day/14)-1)%3]
	return ""
static func normalize(value:Variant,model:RefCounted)->Dictionary:
	var p:=fresh()
	if not value is Dictionary:return p
	var sig:Variant=value.get("signature",{})
	if sig is Dictionary and sig.get("name",null) is String and sig.get("items",null) is Array:
		p.signature=signature(sig.name,{"kind":"waffle","base":true,"items":sig.items,"sauce_paths":sig.get("sauce_paths",{})},model)
	if not p.signature.is_empty():badge(p,"artist")
	var collection:Variant=value.get("collection",{})
	if collection is Dictionary:
		for id in collection:
			if p.collection.size()>=MAX_RECIPES:break
			if id is String and (id=="signature" or not model.recipe(id).is_empty()) and whole(collection[id],999999):p.collection[id]=int(collection[id])
	var best:Variant=value.get("best",{})
	if best is Dictionary:
		for key in p.best:
			if whole(best.get(key,-1)):p.best[key]=int(best[key])
	var badges:Variant=value.get("badges",[])
	if badges is Array:
		for id in badges:
			if id is String:badge(p,id)
	var ch:Variant=value.get("challenges",{})
	if ch is Dictionary:
		for id in CHALLENGES:
			var record:Variant=ch.get(id,{})
			if record is Dictionary and not record.is_empty() and ["score","served","sales","satisfaction"].all(func(k):return whole(record.get(k,-1))):
				p.challenges[id]={"score":int(record.score),"served":int(record.served),"sales":int(record.sales),"satisfaction":clampi(int(record.satisfaction),0,100)}
	for key in ["mastery","festival_days"]:
		if whole(value.get(key,-1),999999):p[key]=int(value[key])
	return p
