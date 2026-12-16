extends RefCounted
## View-only character state. All order, patience, money and security changes stay in GameState.
const Personas=preload("res://scripts/core/customer_personas.gd")
const PROFILES=["elder_f","adult_m","adult_f","young_m","young_f","elder_m"]
const ENTER:=0.72
const ENTRY_X:=260.0
const WAIT_CENTER_Y:=215.0
const HANDOFF:=0.48
const EAT:=1.24
const THANKS:=0.48
const EXIT:=0.72
const SERVED_DURATION:=HANDOFF+EAT+THANKS+EXIT
const UNSERVED_DURATION:=1.20
const MAX_DEPARTURES:=5
const SECURITY_DURATION:=1.30
const POSE_WALK_A:=0
const POSE_WALK_B:=1
const POSE_ORDER:=2
const POSE_ANGRY:=3
const POSE_EAT:=4
const POSE_HAPPY:=5

static func profile(order:Dictionary)->String:
	if order.get("kind","")=="nonpayer":return "nonpayer"
	var persona:=Personas.get_persona(Personas.from_order(order))
	if persona.has("rig"):return str(persona.rig)
	var name:=str(order.get("voice",""))
	if name in PROFILES:return name
	return PROFILES[posmod(int(order.get("portrait",0)),PROFILES.size())]

static func new_customer(order:Dictionary,cx:float)->Dictionary:
	var id:=int(order.id)
	var persona:=Personas.from_order(order)
	return {"id":id,"age":0.0,"cx":cx,"portrait":int(order.get("portrait",0)),
		"profile":profile(order),"persona":persona,"returning":bool(order.get("returning",false)),"group_id":int(order.get("group_id",0)),"caption":"","caption_left":0.0,"behavior":str(order.get("behavior","casual")),"impatient":false,"served":false,"wrong_left":0.0,
		"direction":1.0 if id%2==0 else -1.0,"food":{},"dismissed":false,"announced":false,"partial_food":{},"partial_age":0.0,"carried":{}}

static func update_customer(v:Dictionary,cx:float,delta:float)->void:
	var dt:=maxf(0.0,delta)
	v.age=float(v.age)+dt
	v.cx=lerpf(float(v.cx),cx,1.0-exp(-9.0*dt))
	v.wrong_left=maxf(0.0,float(v.get("wrong_left",0.0))-dt)
	v.caption_left=maxf(0.0,float(v.get("caption_left",0.0))-dt)

static func walk_frame(age:float,speed:float=1.0)->int:
	return POSE_WALK_A if posmod(floori(age*7.0*speed),2)==0 else POSE_WALK_B

static func customer_pose(v:Dictionary,ratio:float,low:bool=false)->Dictionary:
	var age:=maxf(0.0,float(v.get("age",ENTER)))
	var enter:=smoothstep(0.0,ENTER,minf(age,ENTER))
	var dir:=float(v.get("direction",1.0))
	var behavior:=str(v.get("behavior","casual"))
	var persona:=Personas.get_persona(str(v.get("persona","")))
	var style:=str(persona.get("motion",""))
	var pace:=1.22 if behavior in ["hurry","quick"] else 0.82 if behavior in ["calm","loyal"] else 1.0
	match style:
		"gentle":pace=0.78
		"look":pace=0.95
		"bounce":pace=1.20
		"fidget":pace=1.48
	var step:=sin(age*TAU*3.5*pace)
	var x:=lerpf(ENTRY_X,float(v.get("cx",900.0)),enter)
	var y:=WAIT_CENTER_Y-111.0-28.0*(1.0-enter)
	var pose:=POSE_ORDER
	var impatient:=ratio<=0.25 or float(v.get("wrong_left",0.0))>0.0
	if age<ENTER:
		pose=walk_frame(age,pace if not persona.is_empty() else 1.0)
		y-=absf(step)*(7.0 if style=="bounce" else 5.0) if not low else 0.0
	elif impatient:
		pose=POSE_ANGRY
		y+=sin(age*12.0)*2.5 if not low else 0.0
	else:
		y+=sin(age*2.7*pace)*(4.5 if style=="bounce" else 3.5 if style=="fidget" else 1.5 if style=="gentle" else 2.1) if not low else 0.0
		if style=="bounce" and not low:y-=absf(sin(age*3.0))*4.0
	return {"pose":pose,"center":Vector2(x,y+111.0),"alpha":lerpf(0.8,1.0,enter),"scale":lerpf(0.72,1.0,enter),"stage":"enter" if age<ENTER else "impatient" if impatient else "order"}

static func departure(v:Dictionary)->Dictionary:
	var d:=v.duplicate(true)
	d.age=0.0
	d.duration=SERVED_DURATION if d.served and not d.get("food",{}).is_empty() else UNSERVED_DURATION
	return d

# Atlas-specific hand/face anchors in the playfield coordinate system. Each
# atlas has a different silhouette; never anchor meal art to the head center.
const MOUTH=[Vector2(.55,.57),Vector2(.55,.55),Vector2(.55,.54),Vector2(.57,.59),Vector2(.50,.55),
	Vector2(.53,.52),Vector2(.54,.52),Vector2(.55,.55),Vector2(.54,.55),Vector2(.53,.55),
	Vector2(.52,.55),Vector2(.55,.58),Vector2(.52,.55),Vector2(.54,.55),Vector2(.56,.55),
	Vector2(.52,.49),Vector2(.53,.54),Vector2(.54,.59),Vector2(.54,.51),Vector2(.57,.55),
	Vector2(.52,.54),Vector2(.51,.56)]
static func meal_offset(v:Dictionary,u:float,food:Dictionary)->Vector2:
	var hold:=Vector2(42,103)
	var bite:=Vector2(70,54)
	match str(v.get("profile","")):
		"elder_f":hold=Vector2(61,105);bite=Vector2(78,57)
		"adult_m":hold=Vector2(46,106);bite=Vector2(78,63)
		"adult_f":hold=Vector2(47,107);bite=Vector2(75,54)
		"young_m":hold=Vector2(21,105);bite=Vector2(64,49)
		"young_f":hold=Vector2(31,109);bite=Vector2(88,52)
		"elder_m":hold=Vector2(41,104);bite=Vector2(76,63)
		"nonpayer":hold=Vector2(46,60);bite=Vector2(64,-10)
	var persona:=Personas.get_persona(str(v.get("persona","")))
	if persona.has("cell"):
		hold=Vector2(28,103)
		bite=(MOUTH[int(persona.cell)]-Vector2(.5,.5))*216.0+Vector2(5,12)
	if food.get("packed",false):return hold
	var style:=str(persona.get("eat",""))
	var cycles:=1.5
	match style:
		"slow":cycles=0.85
		"big":cycles=1.0
		"savor":cycles=1.25
		"nibble":cycles=2.0
		"fast":cycles=2.5
	if food.get("kind","")=="drink":cycles=1.0 if style in ["slow","savor"] else 1.5
	var lift:=smoothstep(0.0,1.0,absf(sin(u*TAU*cycles)))
	return hold.lerp(bite,lift)

static func meal_scale(food:Dictionary,u:float)->float:
	# A cup is held and sipped, not bitten into successively smaller cups.
	return 0.84 if food.get("kind","")=="drink" else 1.0-0.24*floorf(u*3.99)

static func portion_scale(v:Dictionary,food:Dictionary,u:float)->float:
	if food.get("kind","")=="drink" or str(v.get("persona","")).is_empty():return meal_scale(food,u)
	var style:=str(Personas.get_persona(str(v.get("persona",""))).get("eat",""))
	var bites:=5 if style in ["nibble","fast"] else 2 if style=="big" else 3 if style=="slow" else 4
	return 1.0-0.84*floorf(clampf(u,0.0,0.9999)*bites)/float(maxi(1,bites-1))

static func departure_pose(v:Dictionary,low:bool=false)->Dictionary:
	var a:=maxf(0.0,float(v.age))
	var cx:=float(v.cx)
	var direction:=float(v.get("direction",1.0))
	var has_food:bool=v.get("served",false) and not v.get("food",{}).is_empty()
	var nonpayer:bool=v.get("profile","")=="nonpayer"
	var discounted:bool=v.get("discounted",false)
	var stage:="leave"
	var pose:=POSE_ANGRY if not v.get("dismissed",false) else POSE_ORDER
	var alpha:=1.0
	var center:=Vector2(cx,WAIT_CENTER_Y)
	var food_scale:=0.0
	var food_pos:=center+Vector2(0,27)
	if has_food and a<HANDOFF:
		stage="receive";pose=POSE_ORDER
	elif has_food and a<HANDOFF+EAT:
		stage="carry" if v.food.get("packed",false) else "eat"
		pose=POSE_ORDER if stage=="carry" else POSE_EAT
		var u:=clampf((a-HANDOFF)/EAT,0,1)
		# Visible actual item moves up toward mouth and is consumed in steps.
		food_scale=portion_scale(v,v.food,u)
		food_pos=center+meal_offset(v,u,v.food)
		if v.food.get("packed",false):food_scale=1.0
	elif has_food and a<HANDOFF+EAT+THANKS:
		stage="thanks";pose=POSE_ANGRY if discounted else POSE_HAPPY if not nonpayer else POSE_ORDER
		center.y-=sin((a-HANDOFF-EAT)/THANKS*PI)*6.0 if not low else 0.0
		if v.food.get("packed",false):food_scale=1.0;food_pos=center+meal_offset(v,0.0,v.food)
	else:
		var start:=HANDOFF+EAT+THANKS if has_food else 0.0
		var duration:=EXIT if has_food else float(v.get("duration",UNSERVED_DURATION))
		var u:=clampf((a-start)/duration,0.0,1.0)
		pose=POSE_ANGRY if not has_food and not v.get("dismissed",false) and a<0.25 else walk_frame(a,1.25)
		# Depart toward nearest free edge, fading after the first half of movement.
		var style:=str(Personas.get_persona(str(v.get("persona",""))).get("motion",""))
		center.x+=direction*(185.0 if style=="fidget" else 120.0 if style=="gentle" else 150.0)*smoothstep(0,1,u)
		center.y-=absf(sin(a*TAU*4))*5.0 if not low else 0.0
		alpha=1.0-smoothstep(0.35,1.0,u)
		if has_food and v.food.get("packed",false):
			food_scale=0.9;food_pos=center+meal_offset(v,0.0,v.food)*Vector2(direction,1)
	return {"stage":stage,"pose":pose,"center":center,"alpha":alpha,"food_scale":food_scale,"food_pos":food_pos}

static func partial_pose(v:Dictionary,center:Vector2)->Dictionary:
	var food:Dictionary=v.get("partial_food",{})
	var age:float=float(v.get("partial_age",0.0))
	if food.is_empty() or age<HANDOFF or age>=HANDOFF+EAT or food.get("packed",false):return {}
	var u:=clampf((age-HANDOFF)/EAT,0.0,1.0)
	return {"center":center+meal_offset(v,u,food),"scale":portion_scale(v,food,u),"pose":POSE_EAT}

# Security animation state is deliberately separate from the game model and order lifecycle.
var security:Dictionary={}
var resolution:Dictionary={}
var last_stolen:=0
var last_unpaid:=0

func reset(state:Dictionary)->void:
	security.clear();resolution.clear()
	last_stolen=int(state.get("stolen",0));last_unpaid=int(state.get("unpaid",0))

func resolve(action:String,kind:String,amount:int=0)->void:
	resolution={"action":action,"kind":kind,"amount":amount,"age":0.0}
	security.clear()

func observe_security(state:Dictionary,delta:float)->void:
	var dt:=maxf(0.0,delta)
	if not resolution.is_empty():
		resolution.age=float(resolution.age)+dt
		if float(resolution.age)>=SECURITY_DURATION:resolution.clear()
	var kind:=str(state.get("incident",{}).get("kind",""))
	var stolen:=int(state.get("stolen",0))
	var unpaid:=int(state.get("unpaid",0))
	# A model tick may create and expire an event between two render frames.
	if stolen>last_stolen:resolve("stolen","thief",stolen-last_stolen)
	elif unpaid>last_unpaid:resolve("unpaid","payment",unpaid-last_unpaid)
	if kind!=security.get("kind",""):
		if kind.is_empty():
			var previous:=str(security.get("kind",""))
			if not previous.is_empty():resolve("leave",previous)
			else:security.clear()
		else:security={"kind":kind,"age":0.0}
	if not security.is_empty():security.age=float(security.age)+dt
	last_stolen=stolen;last_unpaid=unpaid

func incident_pose(low:bool=false)->Dictionary:
	if security.is_empty():return {}
	var age:=float(security.age)
	var u:=smoothstep(0.0,0.55,minf(age,0.55))
	return {"kind":security.kind,"pose":0 if age<0.55 else 1,
		"center":Vector2(1692+(1.0-u)*72.0,261.0-(absf(sin(age*18))*4.0 if age<0.55 and not low else 0.0)),
		"alpha":lerpf(0.4,1.0,u)}

func resolution_pose()->Dictionary:
	if resolution.is_empty():return {}
	var u:=clampf(float(resolution.age)/SECURITY_DURATION,0,1)
	return {"action":resolution.action,"kind":resolution.kind,"amount":resolution.amount,
		"center":Vector2(1690+110*smoothstep(0,1,u),261-8*sin(u*PI)),
		"alpha":1.0-smoothstep(0.40,1.0,u),"officer_alpha":sin(u*PI),"progress":u}
