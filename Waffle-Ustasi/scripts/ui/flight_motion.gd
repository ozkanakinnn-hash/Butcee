extends RefCounted
## Independent, bounded transfer paths. Visual snapshots never transact.
const MAX_FLIGHTS:=8
var flights:Dictionary={}
var serial:=0
var cues:Array[String]=[]

func start(kind:String,payload:Dictionary,from:Vector2,to:Vector2,duration:float)->String:
	var key:="return"
	if kind=="base" or kind=="return_plate":key="plate:"+str(payload.get("plate",payload.get("_plate",-1)))
	elif kind=="place_plate":key="place:"+str(payload.get("plate",-1))
	elif kind in ["serve","payment","usta_throw","melt_pour","usta_block"]:
		serial+=1;key=kind+":"+str(serial)
	if flights.size()>=MAX_FLIGHTS and not flights.has(key):flights.erase(flights.keys()[0])
	flights[key]={"kind":kind,"payload":payload.duplicate(true),"from":from,"to":to,"age":0.0,"duration":maxf(0.06,duration)}
	return key

func cancel_plate(i:int)->void:
	flights.erase("plate:"+str(i))

func has_plate(i:int,kind:String)->bool:
	return flights.get("plate:"+str(i),{}).get("kind","")==kind

func clear()->void:
	flights.clear();cues.clear()

func advance(delta:float)->void:
	var dt:=maxf(0.0,delta)
	for key in flights.keys():
		var f:Dictionary=flights[key]
		f.age=minf(float(f.duration),float(f.age)+dt)
		if f.age>=f.duration:
			if f.kind=="base":cues.append("plate_land")
			elif f.kind=="serve":cues.append("serve_land")
			flights.erase(key)

func take_cues()->Array[String]:
	var out:Array[String]=[]
	for cue in cues:
		if not cue in out:out.append(cue)
	cues.clear()
	return out

static func pose(f:Dictionary)->Dictionary:
	var u:=clampf(float(f.age)/maxf(0.001,float(f.duration)),0,1)
	var eased:=smoothstep(0.0,1.0,u)
	var from:Vector2=f.from
	var to:Vector2=f.to
	var travel:=from.lerp(to,eased)
	var height:=40.0 if f.kind in ["base","serve"] else 19.0
	var lift:=sin(eased*PI)*height
	var scale_:=lerpf(1.0,0.63,eased) if f.kind=="serve" else 1.0+0.08*sin(eased*PI)
	return {"position":travel-Vector2(0,lift),"shadow":travel+Vector2(0,11),"scale":scale_,"lift":lift,"alpha":1.0 if f.kind!="serve" else lerpf(1.0,0.88,eased)}
