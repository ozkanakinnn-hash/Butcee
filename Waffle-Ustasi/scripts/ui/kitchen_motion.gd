extends RefCounted
## Frame-rate independent, bounded visual tracks. Never mutates GameState.
const LID_SECONDS:=0.32
const DURATIONS:Dictionary={"mix":0.62,"pour":0.66,"slice":0.52,"topping":0.50,"spread":0.92,"pack":0.82,"clean":0.36,"special":0.85}
const MAX_TRACKS:=24
# Sound contacts share the same normalized positions as the drawn movement.
const CUES:Dictionary={"mix":[0.06,"mix"],"pour":[0.27,"pour"],"slice":[0.36,"slice"],
	"topping":[0.31,"topping"],"spread":[0.16,"spread"],"pack":[0.72,"pack"],
	"clean":[0.23,"clean"],"special":[0.46,"special"]}
var cues:Array[String]=[]
var tracks:Dictionary={}
var lids:Dictionary={}
var phases:Dictionary={}

static func tween_curve(p:float)->float:
	return smoothstep(0.0,1.0,clampf(p,0.0,1.0))

static func arc(from:Vector2,to:Vector2,p:float,height:float=0.0)->Vector2:
	var u:=tween_curve(p)
	return from.lerp(to,u)-Vector2(0,sin(u*PI)*height)

func start(channel:String,kind:String,payload:Dictionary={}) -> void:
	var duration:float=DURATIONS.get(kind,0.35)
	# Tracks are keyed by station/item so quick actions cannot overwrite other stations.
	if not tracks.has(channel) and tracks.size()>=MAX_TRACKS:
		tracks.erase(tracks.keys()[0])
	tracks[channel]={"kind":kind,"age":0.0,"duration":duration,"payload":payload.duplicate(true)}

func active(channel:String)->bool:
	return tracks.has(channel)

func progress(channel:String)->float:
	if not tracks.has(channel):return 1.0
	var a:Dictionary=tracks[channel]
	return clampf(float(a.age)/maxf(0.001,float(a.duration)),0.0,1.0)

func payload(channel:String)->Dictionary:
	return tracks.get(channel,{}).get("payload",{})

func cancel_plate(index:int)->void:
	for key in tracks.keys():
		if str(key).begins_with("topping:"+str(index)+":") or key=="pack:"+str(index) or key=="special:"+str(index):
			tracks.erase(key)

func reset(irons:Array)->void:
	tracks.clear()
	cues.clear()
	lids.clear()
	phases.clear()
	for i in range(irons.size()):
		var phase:String=irons[i].phase
		phases[i]=phase
		lids[i]=0.0 if phase=="cooking" else 1.0

func advance(delta:float,irons:Array)->void:
	var dt:=maxf(0.0,delta)
	var pour_remaining:Dictionary={}
	for i in range(irons.size()):
		var channel:="pour:"+str(i)
		if tracks.has(channel):
			var info:Dictionary=tracks[channel]
			pour_remaining[i]=maxf(0.0,float(info.duration)-float(info.age))
	for key in tracks.keys():
		var a:Dictionary=tracks[key]
		var old_age:=float(a.age)
		# A pour interrupted by a completed/reset iron must not emit a delayed sound.
		if str(key).begins_with("pour:"):
			var iron_index:=int(str(key).get_slice(":",1))
			if iron_index>=irons.size() or not irons[iron_index].phase in ["batter","cooking"]:
				tracks.erase(key);continue
		if str(key).begins_with("clean:"):
			var iron_index:=int(str(key).get_slice(":",1))
			if iron_index>=irons.size() or irons[iron_index].phase!="empty":
				tracks.erase(key);continue
		a.age=minf(float(a.duration),old_age+dt)
		var cue:Array=CUES.get(a.kind,[])
		if not cue.is_empty() and not a.payload.get("silent",false):
			var at:=float(cue[0])*float(a.duration)
			if old_age<at and float(a.age)>=at:cues.append(str(a.payload.get("station",cue[1])) if a.kind=="special" else str(cue[1]))
		if float(a.age)>=float(a.duration):tracks.erase(key)
	for i in range(irons.size()):
		var phase:String=irons[i].phase
		var old:String=phases.get(i,phase)
		var pour_key:="pour:"+str(i)
		# Automation can pour and begin heating in a single model tick.
		if old in ["empty","ready","burnt"] and phase in ["batter","cooking"] and not tracks.has(pour_key):
			start(pour_key,"pour",{"iron":i,"from":Vector2(122,520),"automatic":true})
		if phase not in ["batter","cooking"]:tracks.erase(pour_key)
		if phase!="empty":tracks.erase("clean:"+str(i))
		var target:=0.0 if phase=="cooking" and not active(pour_key) else 1.0
		var lid_delta:=maxf(0.0,dt-float(pour_remaining.get(i,0.0))) if target==0.0 else dt
		var old_lid:=float(lids.get(i,target))
		lids[i]=move_toward(old_lid,target,lid_delta/LID_SECONDS)
		if old_lid>0.15 and float(lids[i])<=0.15:cues.append("lid_close")
		if old_lid<0.85 and float(lids[i])>=0.85:cues.append("lid_open")
		if phase=="ready" and old!="ready":cues.append("ready")
		phases[i]=phase
	for i in lids.keys():
		if int(i)>=irons.size():
			lids.erase(i);phases.erase(i);tracks.erase("pour:"+str(i));tracks.erase("clean:"+str(i))

func opening(i:int,phase:String)->float:
	return tween_curve(float(lids.get(i,0.0 if phase=="cooking" else 1.0)))


func take_cues()->Array[String]:
	var out:Array[String]=[]
	# A large render step or simultaneous stations can cross several contacts.
	# No duplicate cue in one frame, no unbounded burst.
	for cue in cues:
		if not cue in out and out.size()<8:out.append(cue)
	cues.clear()
	return out
