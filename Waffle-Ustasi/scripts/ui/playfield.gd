extends Control
## Original visual layer and touch gestures. GameState remains the authority.
signal action_finished(ok: bool, feedback: String)
signal sound_requested(key: String)
signal voice_requested(category: String, variant: int, urgent: bool, english: bool, profile: String)
signal persona_voice_requested(persona:String,event:String,urgent:bool,english:bool)
signal localized_voice_requested(persona:String,event:String,urgent:bool,locale:String)
const CafeTheme=preload("res://scripts/ui/theme_v123.gd")
const L10N=preload("res://scripts/core/locale.gd")
const Model = preload("res://scripts/core/game_state.gd")
const Decor = preload("res://scripts/ui/decor_layer.gd")
const Engagement = preload("res://scripts/core/engagement.gd")
const ENDGAME_CABINET=preload("res://assets/art/preview100-cabinet.webp")
const ENDGAME_CUTTER=preload("res://assets/art/preview100-cutter.webp")
const HELP_VISITOR=preload("res://assets/art/help-visitor-v106.webp")
const StockArt=preload("res://scripts/ui/stock_art.gd")
const Premium=preload("res://scripts/ui/premium_art.gd")
const REFERENCE=preload("res://assets/art/reference-counter.webp")
const WAFFLE_BASE=preload("res://assets/art/waffle-base-v122.webp")
const CHOCOLATE_SPREAD=preload("res://assets/art/premium-waffle-chocolate.webp")
const CREAM_SPREAD=preload("res://assets/art/premium-waffle-cream.webp")
const Art = preload("res://scripts/ui/kitchen_art.gd")
const Atmosphere = preload("res://scripts/ui/shop_atmosphere.gd")
const FoodLook = preload("res://scripts/ui/food_look.gd")
const Motion = preload("res://scripts/ui/kitchen_motion.gd")
const Feel = preload("res://scripts/ui/kitchen_feel.gd")
const MotionArt = preload("res://scripts/ui/motion_art.gd")
const Flight = preload("res://scripts/ui/flight_motion.gd")
const CharacterMotion = preload("res://scripts/ui/character_motion.gd")
const CharacterArt = preload("res://scripts/ui/character_art.gd")
const Personas = preload("res://scripts/core/customer_personas.gd")
const BACKGROUND = Art.BACKGROUND # compatibility for existing scene tests
const SPRITES = preload("res://assets/art/waffle-sprites.png")
const TOPPINGS_A = preload("res://assets/art/toppings-a.png")
const TOPPINGS_B = preload("res://assets/art/toppings-machines-b.png")
const CUSTOMERS = preload("res://assets/art/customers-v3.png")
const Brand=preload("res://scripts/ui/brand.gd")
const CLASSIC_SIGN=Brand.TURKISH
const W := 1800.0
const H := 900.0
const CREAM := Color("fff2cf")
const BROWN := Color("54281c")
const GOLD := Color("ffcc64")
const GREEN := Color("4ba66a")
const INGREDIENTS := ["milk_choc","strawberry","banana","caramel","sprinkles","kiwi","blueberry","white_choc"]
var game: RefCounted
var selected_plate := 0
var selected_order := -1
var pointer := -2
# Foreground gesture remains compatible with tested legacy single-touch APIs.
# Other native fingers retain independent source, path, cut/stir counters and plate snapshot.
var parked_gestures:Dictionary={}
const MAX_FINGERS:=2
const GESTURE_FIELDS:=["pointer","origin","start_pos","last_pos","travel","max_displacement","cut_gesture","cut_axis","cut_side","held_cuts","stir_distance","stir_segments","stir_angle","stirred","drag_plate","sauce_trace","sauce_plate","drag_display","gesture_plate"]
var origin: Dictionary = {}
var start_pos := Vector2.ZERO
var last_pos := Vector2.ZERO
var travel := 0.0
var max_displacement:=0.0
# A single held knife gesture can complete several actual cuts. No finish
# action is repeated on release after a successful crossing.
const CUT_WORK_RECT:=Rect2(35,662,300,170)
const CUT_CENTER:=Vector2(139,743)
var cut_gesture:=false
var cut_axis:=Vector2.RIGHT
var cut_side:=0
var held_cuts:=0
var stir_distance:=0.0
var stir_segments:=0
var stir_angle:=0.0
var stirred:=false
var redraw_elapsed:=0.0
var moved_since_draw:=false
var clock := 0.0
var bounce := 0.0
var bounce_target := ""
var toast := ""
var toast_time := 0.0
var toast_ok := true
var field_scale := Vector2.ONE
var offset := Vector2.ZERO
var zones: Array[Dictionary] = []
var input_enabled := true
var station_picker:=""
var incident_confirmation: String=""
var confirmation_left:=0.0
var styles: Dictionary = {}
var ingredient_page := 0
var recipe_focus := false
var sparkle_time:=0.0
var sparkle_position:=Vector2.ZERO
var visuals:Dictionary={}
var departures:Array[Dictionary]=[]
var dialogue:Dictionary={}
var speech_cooldown:=0.0
var last_incident:=""
var last_stock:Dictionary={}
var last_batter:=-1
var auto_flash:=0.0
var automation_cursor:=0
var machine_flashes:Dictionary={}
var auto_cash:int=0
var gold_target:=Vector2(1530,-42)
var chef_open:=false
var chef_slide:=0.0
var chef_mood:=0.0
var chef_refill_id:=""
var action_fx:=""
var action_time:=0.0
var drag_plate:Dictionary={}
var sauce_trace:Array=[]
var sauce_plate:=-1
const RAW_FRUIT=preload("res://assets/art/whole-fruit-gdd2.webp")
const SLICED_FRUIT=preload("res://assets/art/sliced-fruit-gdd2.webp")
const RAW_FRUIT_IDS:=["strawberry","banana","kiwi","blueberry","raspberry","blackberry","mango","pineapple","peach","cherry","apple","pear","grape","orange","lemon","coconut","pomegranate","fig","watermelon","passionfruit"]
var motion_payload:Dictionary={}
var motion_from:=Vector2.ZERO
var motion_to:=Vector2.ZERO
var motion_kind:=""
var motion_left:=0.0
var motion_duration:=0.34
var warning_left:=0.0
var alert_active:=false
var equipment_motion:=Motion.new()
var flight_motion:=Flight.new()
var drag_display:=Vector2.ZERO
var scenery_shift:=0.0
var last_flight_key:=""
const DROP_ASSIST:=19.0
const QUALITY_INTERVAL={"low":1.0/20.0,"medium":1.0/30.0,"high":1.0/60.0}
const MAX_STYLE_CACHE:=160
var shadow_units:Dictionary={}
var contact_texture:=FoodLook.soft_shadow()
var atmosphere_profile:Dictionary={}
var topping_order_cache:Dictionary={}
const MAX_TOPPING_CACHE:=64

var character_motion:=CharacterMotion.new()
const RED_THRESHOLD:=0.25
const ACTOR_SIZE:=280.0
const CUSTOMER_CENTER_Y:=254.0
const CUSTOMER_LANE_CENTER:=925.0
const CUSTOMER_LANE_WIDTH:=1320.0
const CUSTOMER_CAPACITY:=4
const MAX_ASPECT_STRETCH:=1.18
const CARD_HEIGHT:=150.0
const WARNING_INTERVAL:=4.0

func speak(_category: String, _urgent: bool=false, _profile: String="adult_m") -> void:
	pass

# Named customers speak the exact authored line in both locales. The
# first day stays image-only; the optional voice toggle is independent.
func set_customer_caption(v:Dictionary,event:String)->bool:
	var persona:=str(v.get("persona",""))
	if persona.is_empty():return false
	if int(game.state.day)!=1:
		v.caption=event
		v.caption_left=3.2 if event in ["greeting","return"] else 2.6
	return true

func draw_customer_caption(v:Dictionary,cx:float,spacing:float,alpha:float=1.0)->void:
	if float(v.get("caption_left",0.0))<=0.0 or alpha<0.55:return
	var line:=Personas.localized_line(str(v.get("persona","")),str(v.get("caption","")),str(game.state.language))
	if line.is_empty():return
	var card:=minf(430.0,spacing-20.0)
	var w:=card-44.0
	var r:=Rect2(cx-card*0.5-6.0,20.0 if v.get("served",false) else 326.0,w,36.0)
	var color:=Color("fff2d9")
	var border:=Color("985d37") if v.caption!="return" else Color("57914f")
	style(r,color,border,14,2)
	var fs:=20
	var font:=get_theme_default_font()
	while fs>13 and font.get_string_size(line,HORIZONTAL_ALIGNMENT_LEFT,-1,fs).x>w-20:fs-=1
	txt(line,r.grow(-6),fs,Color("54281c"))

func draw_persona_reaction(v:Dictionary,center:Vector2,pose:int,alpha:float=1.0)->void:
	if alpha<0.55 or str(v.get("persona","")).is_empty():return
	var persona:=Personas.get_persona(str(v.persona))
	var mark:=""
	var color:=Color("f9c65c")
	if pose==CharacterMotion.POSE_ANGRY:
		mark="!";color=Color("df5343")
	elif pose==CharacterMotion.POSE_HAPPY:
		match str(persona.reaction):
			"heart":mark="♥";color=Color("e85f68")
			"clock":mark="✓";color=Color("67be79")
			"flower":mark="✿";color=Color("ec7b75")
			"star":mark="★"
			_:mark="✦"
	if mark.is_empty():return
	var c:=center+Vector2(87,-55)
	draw_circle(c,18,Color(1,0.96,0.88,0.88*alpha))
	txt(mark,Rect2(c-Vector2(19,18),Vector2(38,36)),25,color)

func customer_x(i:int,count:int) -> float:
	var lane_center:=825.0 if endgame_layout() else CUSTOMER_LANE_CENTER
	return (lane_center-100.0 if game!=null and game.state.incident.get("kind","") in ["help","thief"] else lane_center)+(float(i)-(float(count)-1.0)/2.0)*customer_spacing(count)

func customer_spacing(count:int)->float:
	var lane_width:=1120.0 if endgame_layout() else CUSTOMER_LANE_WIDTH
	return minf(425.0,(lane_width-240.0 if game!=null and game.state.incident.get("kind","") in ["help","thief"] else lane_width)/maxf(1.0,float(count)))

# Active orders always have first claim on the four display lanes. Recent
# departures can eat/fade in unused lanes; they never draw over a live order.
# Reflow uses a single position per order, rather than interpolating across
# neighbouring faces as guests arrive/leave simultaneously.
func customer_layout()->Dictionary:
	var entries:Array[Dictionary]=[]
	var active_ids:Dictionary={}
	var count:int=game.state.orders.size()
	for i in range(count):
		var id:=int(game.state.orders[i].id)
		active_ids[id]=true
		entries.append({"id":id,"x":float(visuals.get(id,{}).get("cx",customer_x(i,count))),"active":true})
	for i in range(departures.size()-1,-1,-1):
		if entries.size()>=CUSTOMER_CAPACITY:break
		var d:Dictionary=departures[i]
		var id:=int(d.id)
		if active_ids.has(id):continue
		entries.append({"id":id,"x":float(d.cx),"active":false})
		active_ids[id]=true
	entries.sort_custom(func(a,b):return float(a.x)<float(b.x) or (is_equal_approx(float(a.x),float(b.x)) and int(a.id)<int(b.id)))
	var layout:Dictionary={}
	var spacing:=customer_spacing(entries.size())
	for i in range(entries.size()):
		var cx:=customer_x(i,entries.size())
		var actor:=minf(ACTOR_SIZE,spacing-72.0)
		layout[entries[i].id]={"cx":cx,"spacing":spacing,"actor":actor,"active":entries[i].active,
			"rect":Rect2(cx-spacing*0.5+3.0,0,spacing-6.0,370.0)}
	return layout

# The entire actor/food assembly moves only inside the allocated lane.
# Entry animation keeps the original walking frames, but it no longer
# sweeps sideways through the already-standing customers.
func lane_pose(v:Dictionary,lane:Dictionary,ratio:float,low:bool=false)->Dictionary:
	var pose:=CharacterMotion.customer_pose(v,ratio,low)
	var progress:=smoothstep(0.0,CharacterMotion.ENTER,minf(float(v.age),CharacterMotion.ENTER))
	var shift:=65.0*(1.0-progress)*float(v.get("direction",1.0))
	# Perspective entry from the visible street behind each free serving bay.
	pose.scale=lerpf(0.38,1.0,progress)
	pose.center=Vector2(float(lane.cx)-12.0+shift,CUSTOMER_CENTER_Y-104.0*(1.0-progress)+float(pose.center.y)-CharacterMotion.WAIT_CENTER_Y)
	return pose

func lane_actor_rect(lane:Dictionary,pose:Dictionary)->Rect2:
	var extent:=Vector2.ONE*float(lane.actor)*float(pose.get("scale",1.0))
	return Rect2(Vector2(pose.center)-extent*0.5,extent)

func voice_for(order:Dictionary) -> String:
	var portrait:=int(order.get("portrait",0))
	return str(order.get("voice",["elder_f","adult_m","adult_f","young_m","young_f","elder_m"][posmod(portrait,6)]))

func observe(delta:float) -> void:
	if game==null or not input_enabled:return
	confirmation_left=maxf(0.0,confirmation_left-delta)
	if confirmation_left<=0.0:incident_confirmation=""
	equipment_motion.advance(delta,game.state.irons)
	flight_motion.advance(delta)
	for cue in equipment_motion.take_cues():sound_requested.emit(cue)
	for cue in flight_motion.take_cues():sound_requested.emit(cue)
	character_motion.observe_security(game.state,delta)
	speech_cooldown=maxf(0.0,speech_cooldown-delta)
	action_time=maxf(0.0,action_time-delta)
	chef_mood=maxf(0.0,chef_mood-delta)
	motion_left=maxf(0.0,motion_left-delta)
	auto_flash=maxf(0.0,auto_flash-delta)
	var seen:Dictionary={}
	for order in game.state.orders:seen[int(order.id)]=true
	for id in visuals.keys():
		if not seen.has(id):
			var v:Dictionary=CharacterMotion.departure(visuals[id])
			departures.append(v)
			if not v.served and not v.get("dismissed",false):
				if not set_customer_caption(v,"leave"):speak("leave",false,str(v.get("voice","adult_m")))
			visuals.erase(id)
	var layout:=customer_layout()
	var count:int=game.state.orders.size()
	var any_red:=false
	warning_left=maxf(0.0,warning_left-delta)
	for i in range(count):
		var order:Dictionary=game.state.orders[i]
		var id:=int(order.id)
		var cx:float=layout[id].cx
		if not visuals.has(id):
			visuals[id]=CharacterMotion.new_customer(order,cx)
			visuals[id].voice=voice_for(order)
			if order.has("arrival"):visuals[id].age=CharacterMotion.ENTER-float(order.arrival)
		var v:Dictionary=visuals[id]
		CharacterMotion.update_customer(v,cx,delta)
		v.cx=cx
		if order.has("arrival"):
			if float(order.arrival)>0.0:v.age=CharacterMotion.ENTER-float(order.arrival)
			else:v.age=maxf(v.age,CharacterMotion.ENTER)
		if game.order_ready(order) and not v.get("announced",false):
			v.announced=true
			if not set_customer_caption(v,"return" if v.get("returning",false) else "greeting"):
				var category:String=order.get("behavior","regular")
				if category=="quick":category="hurry"
				speak(category if dialogue.has(category) else "regular",false,voice_for(order))
		advance_partial(v,delta)
		if game.order_ready(order) and float(order.patience)/maxf(1.0,float(order.max_patience))<=RED_THRESHOLD:
			any_red=true
			if not v.impatient:
				v.impatient=true
				if not set_customer_caption(v,"wait"):speak("impatient",false,voice_for(order))
	# Independent sound event; shared cooldown avoids overlapping customer beeps.
	if any_red and warning_left<=0:
		sound_requested.emit("order_warning")
		warning_left=WARNING_INTERVAL
	alert_active=any_red
	for i in range(departures.size()-1,-1,-1):
		var d:Dictionary=departures[i]
		var old_age:float=d.age
		d.age+=maxf(0.0,delta)
		d.caption_left=maxf(0.0,float(d.get("caption_left",0.0))-delta)
		advance_partial(d,delta)
		if d.get("served",false) and not d.get("food",{}).is_empty() and not d.food.get("packed",false) and old_age<CharacterMotion.HANDOFF and d.age>=CharacterMotion.HANDOFF:
			sound_requested.emit("bite")
		var thanks_at:=CharacterMotion.HANDOFF+CharacterMotion.EAT
		if d.get("served",false) and not d.get("food",{}).is_empty() and old_age<thanks_at and d.age>=thanks_at and d.get("profile","")!="nonpayer":
			var has_persona:=set_customer_caption(d,"wrong" if d.get("discounted",false) else "happy")
			if not has_persona and not d.get("discounted",false):speak("happy",false,str(d.get("voice","adult_m")))
		if d.age>=float(d.duration):departures.remove_at(i)
	while departures.size()>CharacterMotion.MAX_DEPARTURES:departures.pop_front()
	var kind:String=game.state.incident.get("kind","")
	if kind!=last_incident:
		if not kind.is_empty():speak(kind,true)
		last_incident=kind
	# The model emits the actual completed operation. Effects never infer a
	# purchase, refill or transfer merely from a changed wallet or inventory.
	for key in machine_flashes.keys():
		machine_flashes[key]=maxf(0.0,float(machine_flashes[key])-delta)
		if machine_flashes[key]<=0.0:machine_flashes.erase(key)
	var cash_cue_pending:=false
	for event in game.automation_events:
		var serial:int=event.serial
		if serial<=automation_cursor:continue
		automation_cursor=serial
		match str(event.kind):
			"alarm","shoo","help":
				character_motion.resolve(str(event.kind),"help" if event.kind=="help" else "thief")
				if event.kind=="alarm":sound_requested.emit("alarm")
			"mix":
				machine_flashes["batter"]=0.65
				if not equipment_motion.active("mix"):equipment_motion.start("mix","mix")
			"pour":machine_flashes["iron:"+str(event.iron)]=0.65
			"refill":
				var id:String=event.id
				chef_refill_id=id;chef_mood=0.9
				machine_flashes["stock:"+id]=0.65
				# Instant stock requests are already complete. The bin flash is
				# feedback only; no flight or "preparing" animation delays them.
				if event.station=="fruit":
					machine_flashes["fruit"]=0.65
					if not equipment_motion.active("slice"):equipment_motion.start("slice","slice",{"id":id,"from":Vector2(139,743)})
			"plate":
				var i:int=event.plate
				if i<game.state.plates.size() and not game.state.plates[i].base:begin_motion("plate_pickup",{"plate":i},Vector2(1495,840),plate_rect(i).get_center(),0.34)
			"tray":
				var i:int=event.plate
				if i>=0 and i<game.state.plates.size() and game.state.plates[i].base and game.state.plates[i].items.is_empty():
					begin_motion("base",{"plate":i},Vector2(321+int(event.iron)*197,540),plate_rect(i).get_center(),0.38)
					machine_flashes["tray:"+str(i)]=0.65
			"clean":
				machine_flashes["waste"]=0.65
				equipment_motion.start("clean:"+str(event.iron),"clean",{"iron":event.iron})
			"payment":
				var from:=Vector2(900,347)
				var paid_id:=int(event.order_id)
				if layout.has(paid_id):from.x=float(layout[paid_id].cx)
				for d in departures:
					if int(d.id)==paid_id:from.x=float(d.cx);break
				begin_motion("payment",{"amount":int(event.amount)},from,gold_target,0.68)
				cash_cue_pending=true
			"cash":
				auto_cash=int(event.amount)
				machine_flashes["cash"]=0.9
				cash_cue_pending=true
			"special":machine_flashes[str(event.station)]=0.65
			"pack":machine_flashes["pack"]=0.65
		# Payment and automatic till collection describe the same transaction.
	# Never restart a native audio stream twice in one render frame.
	if cash_cue_pending:sound_requested.emit("cash")
	auto_flash=0.65
	last_batter=game.state.batter


func advance_partial(v:Dictionary,delta:float)->void:
	var meal:Dictionary=v.get("partial_food",{})
	if meal.is_empty():return
	var old:float=v.get("partial_age",0.0)
	v.partial_age=old+maxf(0.0,delta)
	if old<CharacterMotion.HANDOFF and v.partial_age>=CharacterMotion.HANDOFF:
		if meal.get("packed",false):v.carried=meal.duplicate(true)
		else:sound_requested.emit("bite")
	if v.partial_age>=CharacterMotion.HANDOFF+CharacterMotion.EAT:
		v.partial_food={}

func draw_partial(v:Dictionary,c:Vector2,alpha:float=1.0)->void:
	var partial:=CharacterMotion.partial_pose(v,c)
	if not partial.is_empty():
		draw_plate_food(v.partial_food,partial.center,68.0*float(partial.scale),Color(1,1,1,alpha))
	var carried:Dictionary=v.get("carried",{})
	if not carried.is_empty():draw_plate_food(carried,c+Vector2(-43,103),72.0,Color(1,1,1,alpha))

func draw_actor(v:Dictionary,pose:int,c:Vector2,dimensions:Vector2,alpha:float=1.0,flip:bool=false)->void:
	var tint:=Color(1,1,1,clampf(alpha,0.0,1.0))
	var persona:=str(v.get("persona",""))
	var gesture:=CharacterArt.gesture(persona,pose,float(v.get("age",0.0)),game.state.engagement.quality=="low")
	var scale:Vector2=gesture.scale
	if flip:scale.x*=-1.0
	draw_set_transform_matrix(field_transform()*Transform2D(float(gesture.angle),scale,0.0,c))
	var identity:=Personas.get_persona(persona)
	var profile:=str(identity.get("rig",v.get("profile","")))
	var featured:=false
	if persona.is_empty() or identity.has("rig"):
		featured=Premium.customer(self,profile,Rect2(-dimensions*0.5,dimensions),tint,-1 if pose==CharacterMotion.POSE_ANGRY else 1 if pose in [CharacterMotion.POSE_EAT,CharacterMotion.POSE_HAPPY] else 0)
	if not featured and not CharacterArt.draw_persona(self,persona,pose,Vector2.ZERO,dimensions,tint,float(v.get("age",0.0)),game.state.engagement.quality=="low"):
		if not CharacterArt.draw_customer(self,str(v.get("profile","adult_m")),pose,Vector2.ZERO,dimensions,tint):
			portrait_sprite(int(v.get("portrait",0)),Rect2(-dimensions*0.5,dimensions),tint)
	if identity.has("accent"):
		var pin:=Vector2(dimensions.x*0.18,dimensions.y*0.23)
		draw_circle(pin,dimensions.x*0.065,Color.html(identity.accent),true)
		draw_circle(pin,dimensions.x*0.033,Color("fff3d4"),true)
	draw_set_transform_matrix(field_transform())

func draw_departures(layout:Dictionary) -> void:
	var low:bool=game.state.engagement.quality=="low"
	for v in departures:
		var id:=int(v.id)
		if not layout.has(id):continue
		var lane:Dictionary=layout[id]
		var p:=CharacterMotion.departure_pose(v,low)
		var c:=Vector2(float(lane.cx)-12.0,CUSTOMER_CENTER_Y+float(p.center.y)-CharacterMotion.WAIT_CENTER_Y)
		if p.stage=="leave":
			# Reserve the same lane until the fade completes. Long cross-traffic
			# used to cover other customers, their meals and the security area.
			var dx:=float(p.center.x)-float(v.cx)
			c.x+=clampf(dx,-55.0,55.0)
			c.y-=75.0*(1.0-float(p.alpha))
		draw_actor(v,int(p.pose),c,Vector2.ONE*float(lane.actor)*(lerpf(0.45,1.0,float(p.alpha)) if p.stage=="leave" else 1.0),float(p.alpha),p.stage=="leave" and float(v.get("direction",1.0))<0.0 and v.get("profile","")!="nonpayer")
		var food:Dictionary=v.get("food",{})
		if not food.is_empty() and float(p.food_scale)>0.01:
			var dish_pos:Vector2=p.food_pos+(c-p.center)
			draw_plate_food(food,dish_pos,68.0*float(p.food_scale),Color(1,1,1,float(p.alpha)))
		draw_partial(v,c,float(p.alpha))
		if p.stage=="thanks" and v.get("discounted",false):
			badge(t("İndirimli","Discounted"),Rect2(c+Vector2(-64,-90),Vector2(128,33)),Color("ad672c"),17)
		if p.stage=="thanks" and v.get("profile","")!="nonpayer":
			if str(v.get("persona","")).is_empty() and not v.get("discounted",false):
				txt("♥",Rect2(c+Vector2(63,-78),Vector2(42,46)),36,Color(1,0.40,0.37,float(p.alpha)))
			else:draw_persona_reaction(v,c,int(p.pose),float(p.alpha))

func draw_security_scene(layout:Dictionary)->void:
	var low:bool=game.state.engagement.quality=="low"
	var p:=character_motion.incident_pose(low)
	if not p.is_empty():
		var actor_kind: String="nonpayer" if p.kind=="payment" else p.kind
		var guest_in_motion:=false
		if p.kind=="payment":
			for v in departures:
				if layout.has(int(v.id)) and v.get("profile","")=="nonpayer" and v.get("served",false):guest_in_motion=true;break
		if not guest_in_motion:
			if p.kind in ["thief","help"]:
				var actor_center:=Vector2(1320,250) if endgame_layout() else Vector2(1615,250)
				var actor_rect:=Rect2(actor_center-Vector2(155,142),Vector2(310,282))
				hit("thief_actor" if p.kind=="thief" else "help_actor",0,actor_rect)
				if p.kind=="help":
					var bob:=sin(clock*2.8)*3.0
					draw_texture_rect(HELP_VISITOR,Rect2(actor_center-Vector2(145,145)+Vector2(0,bob),Vector2(290,294)),false,Color(1,1,1,float(p.alpha)))
				else:CharacterArt.draw_security(self,actor_kind,int(p.pose),actor_center,Vector2(300,300),Color(1,1,1,float(p.alpha)))
				var bubble:=Rect2(1115,30,350,76) if endgame_layout() else Rect2(1410,30,365,76)
				style(bubble,Color("fff3db"),Color("ae372d") if p.kind=="thief" else Color("94613b"),15,3)
				var words:=t("HIRSIZ! • %d dokunuş kaldı","THIEF! • %d taps left") % (3-int(game.state.incident.get("taps",0))) if p.kind=="thief" else t("Bir waffle ikram eder misin?","Could I have a waffle?")
				txt(words,bubble.grow(-8),21,Color("592b20"))
			else:
				CharacterArt.draw_security(self,actor_kind,int(p.pose),Vector2(1320 if endgame_layout() else 1700,p.center.y),Vector2(178,210),Color(1,1,1,float(p.alpha)))

	var response:=character_motion.resolution_pose()
	if response.is_empty():return
	var kind:String="nonpayer" if response.kind in ["payment","nonpayer"] else response.kind
	var center:=Vector2(1740.0 if response.action=="municipal" else clampf(float(response.center.x),1695,1740),float(response.center.y))
	if endgame_layout():center.x=1320+35*float(response.progress)
	var dismissed_guest_in_lane:=false
	if kind=="nonpayer" and response.action=="municipal":
		for v in departures:
			if layout.has(int(v.id)) and v.get("profile","")=="nonpayer" and v.get("dismissed",false):dismissed_guest_in_lane=true;break
	if kind in CharacterArt.SECURITY_KINDS and not dismissed_guest_in_lane:
		if kind=="help":
			draw_texture_rect(HELP_VISITOR,Rect2(center-Vector2(100,110),Vector2(200,220)),false,Color(1,1,1,float(response.alpha)))
		else:CharacterArt.draw_security(self,kind,2,center,Vector2(160,200),Color(1,1,1,float(response.alpha)))
	if response.action=="municipal":
		CharacterArt.draw_security(self,"municipal",1 if float(response.progress)<0.55 else 2,Vector2(1220 if endgame_layout() else 1636,262),Vector2(96,180),Color(1,1,1,float(response.officer_alpha)))
	if response.action=="shoo":
		var u:float=response.progress
		draw_arc(Vector2(1320 if endgame_layout() else 1703,181),22+u*32,0,TAU,22,Color(1,0.73,0.35,(1-u)*0.7),3,true)
	if response.action=="alarm":
		var u:float=response.progress
		draw_arc(Vector2(1320 if endgame_layout() else 1703,181),25+u*53,0,TAU,30,Color(1,0.22,0.12,(1-u)*0.85),5,true)
		draw_arc(Vector2(1320 if endgame_layout() else 1703,181),14+u*45,0,TAU,26,Color(1,0.66,0.23,(1-u)*0.75),3,true)

func configure(g: RefCounted) -> void:
	cancel_all()
	game = g
	station_picker=""
	automation_cursor=game.automation_serial
	machine_flashes.clear()
	auto_cash=0
	equipment_motion.reset(game.state.irons)
	flight_motion.clear()
	character_motion.reset(game.state)
	visuals.clear();departures.clear()
	incident_confirmation="";confirmation_left=0.0
	for receipt in game.state.meal_payments:
		var actor:Dictionary=receipt.get("actor",{})
		var food:Dictionary=receipt.get("food",{})
		if actor.is_empty() or food.is_empty():continue
		var v:=CharacterMotion.new_customer(actor,CUSTOMER_LANE_CENTER)
		v.voice=voice_for(actor);v.served=true;v.food=food.duplicate(true)
		v.discounted=receipt.get("discounted",false)
		v.satisfaction=int(receipt.get("satisfaction",75 if v.discounted else 100))
		var d:=CharacterMotion.departure(v)
		d.age=clampf(Model.PAYMENT_DELAY-float(receipt.time),0.0,Model.PAYMENT_DELAY)
		departures.append(d)
	dialogue=JSON.parse_string(FileAccess.get_file_as_string("res://data/dialogue.json"))
	mouse_filter = Control.MOUSE_FILTER_STOP
	size_flags_vertical = Control.SIZE_EXPAND_FILL
	size_flags_horizontal = Control.SIZE_EXPAND_FILL
	focus_mode = Control.FOCUS_ALL
	resized.connect(_geometry_changed)
	_geometry_changed()

func t(tr: String, en: String) -> String:
	return L10N.pick(str(game.state.language),tr,en)

func _process(delta: float) -> void:
	if not input_enabled:return
	clock += delta
	chef_slide=move_toward(chef_slide,1.0 if chef_open else 0.0,delta*5.0)
	observe(delta)
	drag_display=drag_display.lerp(last_pos,1.0-exp(-27.0*maxf(0.0,delta)))
	for id in parked_gestures:
		var g:Dictionary=parked_gestures[id]
		g.drag_display=Vector2(g.drag_display).lerp(Vector2(g.last_pos),1.0-exp(-27.0*maxf(0.0,delta)))
	var drift:=clampf((last_pos.x-W*0.5)/W,-0.5,0.5)*12.0 if pointer!=-2 and game.state.engagement.quality=="high" else 0.0
	scenery_shift=lerpf(scenery_shift,drift,1.0-exp(-4.5*maxf(0.0,delta)))
	bounce = maxf(0.0,bounce-delta)
	toast_time = maxf(0.0,toast_time-delta)
	sparkle_time=maxf(0.0,sparkle_time-delta)
	# Limit passive redraw work, but dragging always redraws immediately.
	redraw_elapsed+=delta
	var interval:float=QUALITY_INTERVAL.get(game.state.engagement.quality,1.0/30.0)
	if pointer!=-2 or redraw_elapsed>=interval:
		redraw_elapsed=fmod(redraw_elapsed,interval)
		queue_redraw()

static func responsive_transform(extent:Vector2)->Dictionary:
	# Fill standard phones in both directions. On unusual/tablet ratios
	# cap distortion; the artwork still bleeds all the way to every edge.
	var scale_=Vector2(maxf(0.001,extent.x/W),maxf(0.001,extent.y/H))
	if scale_.x>scale_.y*MAX_ASPECT_STRETCH:scale_.x=scale_.y*MAX_ASPECT_STRETCH
	if scale_.y>scale_.x*MAX_ASPECT_STRETCH:scale_.y=scale_.x*MAX_ASPECT_STRETCH
	return {"scale":scale_,"offset":(extent-Vector2(W,H)*scale_)*0.5}

func _geometry_changed() -> void:
	cancel_all() # never commit any drag after a screen/coordinate change
	var geometry:=responsive_transform(size)
	field_scale=geometry.scale
	offset=geometry.offset
	zones.clear()
	queue_redraw()

## Left edge of the whole screen in logical field coordinates (negative when
## safe-area insets or aspect fitting move the field to the right).
func screen_left_field()->float:
	if not is_inside_tree():return 0.0
	var screen_x:=-get_global_transform_with_canvas().origin.x
	return (screen_x-offset.x)/maxf(0.001,field_scale.x)

func field_transform()->Transform2D:
	return Transform2D(Vector2(field_scale.x,0),Vector2(0,field_scale.y),offset)

func _draw() -> void:
	if game == null or size.x <= 0 or size.y <= 0:return
	var geometry:=responsive_transform(size)
	field_scale=geometry.scale
	offset=geometry.offset
	# The scenery bands are drawn in whole-screen space, not in this control's
	# rect: safe-area insets (camera cutout, HUD) move the control, and the
	# backdrop must still cover the entire screen as one continuous picture.
	var screen_origin:=-get_global_transform_with_canvas().origin
	var screen:=get_viewport_rect().size
	if screen.x<=0 or screen.y<=0:screen_origin=Vector2.ZERO;screen=size
	var lift:=-screen_origin.y
	var sill:=lift+offset.y+370.0*field_scale.y
	var worktop:=lift+offset.y+390.0*field_scale.y
	var base:=lift+offset.y+837.0*field_scale.y
	draw_set_transform(screen_origin)
	Art.full_window(self,screen,sill)
	var seconds:=Atmosphere.elapsed(game.state)
	atmosphere_profile=Atmosphere.profile(int(game.state.day),seconds)
	Atmosphere.draw_exterior(self,screen,sill,int(game.state.day),seconds,str(game.state.engagement.quality),false,screen_origin)
	draw_set_transform_matrix(field_transform())
	zones.clear()
	Decor.draw_stars(self,game.state.engagement,W,H)
	var layout:=customer_layout()
	draw_departures(layout)
	draw_customers(layout)
	for d in departures:
		if d.get("served",false) and d.age<2.2 and d.has("satisfaction"):
			badge("%"+str(d.satisfaction),Rect2(float(d.cx)-48,118,96,34),Color("4d8244") if int(d.satisfaction)==100 else Color("b36e2b"),22)
	draw_security_scene(layout)
	draw_set_transform(screen_origin)
	Art.full_foreground(self,screen,sill,worktop,base)
	draw_set_transform_matrix(field_transform())
	Decor.draw(self,game.state.engagement,W,H,game.state.language=="en",false)
	Atmosphere.draw_counter_light(self,atmosphere_profile,str(game.state.engagement.quality))
	if game.state.engagement.equipped.sign=="sign_classic":
		Art.fit_region(self,Brand.logo(str(game.state.language)),Rect2(Vector2.ZERO,Brand.logo(str(game.state.language)).get_size()),Rect2(48,15,260,203))
	draw_counter()
	draw_security()
	draw_footer()
	draw_feedback_effects()
	draw_tutorial()
	draw_motion()
	draw_drag()
	# Captions are legible above a brief payment effect; departing guests occupy
	# only their own free lane, and a served guest's former card area is empty.
	for d in departures:
		if not layout.has(int(d.id)):continue
		var lane:Dictionary=layout[int(d.id)]
		var pose:=CharacterMotion.departure_pose(d,game.state.engagement.quality=="low")
		if pose.stage in ["thanks","leave"]:draw_customer_caption(d,float(lane.cx),float(lane.spacing),float(pose.alpha))
	var primary:=gesture_snapshot()
	for id in parked_gestures.keys():
		var secondary:Dictionary=parked_gestures[id]
		parked_gestures.erase(id)
		if int(primary.pointer)!=-2:parked_gestures[int(primary.pointer)]=primary
		gesture_restore(secondary)
		draw_drag()
		parked_gestures.erase(int(primary.pointer))
		parked_gestures[id]=secondary
		gesture_restore(primary)
	draw_chef_drawer()
	if chef_open:draw_footer()
	if incident_confirmation.is_empty() and not chef_open:draw_station_picker()
	else:station_picker=""
	draw_incident_confirmation()
	draw_set_transform(Vector2.ZERO)

func style(rect: Rect2, color: Color, border: Color = Color("a75b35"), radius: int = 18, line_width: int = 3) -> void:
	var key := str([color.to_html(),border.to_html(),radius,line_width])
	if not styles.has(key):
		if styles.size()>=MAX_STYLE_CACHE:styles.erase(styles.keys()[0])
		var sb := StyleBoxFlat.new()
		sb.bg_color = color
		sb.border_color = border
		sb.set_corner_radius_all(radius)
		sb.set_border_width_all(line_width)
		styles[key]=sb
	draw_style_box(styles[key],rect)

func txt(value: String, rect: Rect2, fs: int=26, color: Color=CREAM, align: HorizontalAlignment=HORIZONTAL_ALIGNMENT_CENTER) -> void:
	var font := get_theme_default_font()
	# Translations may be longer than the original label: shrink, never spill.
	while fs>12 and rect.size.x>24 and font.get_string_size(value,HORIZONTAL_ALIGNMENT_LEFT,-1,fs).x>rect.size.x-4:fs-=1
	var baseline := rect.position.y+(rect.size.y-font.get_height(fs))*0.5+font.get_ascent(fs)
	draw_string(font,Vector2(rect.position.x,baseline),value,align,rect.size.x,fs,color)

func atlas_sprite(texture: Texture2D, columns: int, index: int, rect: Rect2, tint: Color=Color.WHITE) -> void:
	var cell:=texture.get_size()/float(columns)
	var row_index:=floori(float(index)/columns)
	var src:=Rect2(Vector2(index%columns,row_index)*cell,cell).grow(-1.5)
	if texture==TOPPINGS_B:
		var edges:Array=[0.0,239.0,466.0,696.0,944.0,1254.0]
		var sy:float=texture.get_height()/1254.0
		src.position.y=edges[row_index]*sy+2
		src.size.y=(edges[row_index+1]-edges[row_index])*sy-4
	elif texture==SPRITES and index>=8:
		src.position.y+=cell.y*0.08
		src.size.y-=cell.y*0.17
	var aspect_scale:=minf(rect.size.x/src.size.x,rect.size.y/src.size.y)
	var target_size:=src.size*aspect_scale
	draw_texture_rect_region(texture,Rect2(rect.get_center()-target_size/2.0,target_size),src,tint)

func sprite(index: int, rect: Rect2, tint: Color=Color.WHITE) -> void:
	atlas_sprite(SPRITES,4,index,rect,tint)

func ingredient_sprite(id: String, rect: Rect2, tint: Color=Color.WHITE) -> void:
	var item: Dictionary=game.ingredient(id)
	if item.is_empty(): return
	if Art.tray(self,id,rect,tint):return
	match item.get("atlas","base"):
		"a": atlas_sprite(TOPPINGS_A,5,int(item.cell),rect,tint)
		"b": atlas_sprite(TOPPINGS_B,5,int(item.cell),rect,tint)
		_: sprite(int(item.cell),rect,tint)

func portrait_sprite(index: int, rect: Rect2, tint:Color=Color.WHITE) -> void:
	if index<4: sprite(index,rect,tint)
	else: atlas_sprite(CUSTOMERS,5,clampi(index-4,0,24),rect,tint)

func selected_recipe() -> Dictionary:
	for order in game.state.orders:
		if int(order.id)==selected_order:
			var pending:Array=game.pending_recipes(order)
			return game.recipe(pending[0]) if not pending.is_empty() else {}
	return {}

func visible_ingredients() -> Array:
	var ids:Array=game.active_menu().duplicate()
	# Only for a historical in-progress save: prior-day orders remain fulfillable.
	if game.state.legacy_counter:
		var rec:=selected_recipe()
		if rec.is_empty() and not game.state.orders.is_empty():rec=game.recipe(game.state.orders[0].recipe)
		if not rec.is_empty():
			var merged:Array=rec.items.duplicate()
			for id in ids:
				if not id in merged and merged.size()<Model.MENU_LIMIT:merged.append(id)
			ids=merged.slice(0,Model.MENU_LIMIT)
	return ids.map(func(id):return game.ingredient(id))

func hit(kind: String, value: Variant, rect: Rect2) -> void:
	zones.append({"kind":kind,"id":value,"rect":rect})

func zone_at(point: Vector2) -> Dictionary:
	for i in range(zones.size()-1,-1,-1):
		if zones[i].rect.has_point(point):
			return zones[i]
	return {}

func progress(rect: Rect2, ratio: float, fg: Color) -> void:
	style(rect,Color("3a2529"),Color("a86c43"),8,2)
	var fill := Rect2(rect.position+Vector2(3,3),Vector2(maxf(0.0,(rect.size.x-6)*clampf(ratio,0,1)),rect.size.y-6))
	if fill.size.x > 1:
		style(fill,fg,fg,5,0)

func badge(value: String, rect: Rect2, color: Color=Color("5d3324"), fs: int=25) -> void:
	style(rect,color,Color("ecd2a0"),10,2)
	txt(value,rect,fs)

func classic_button(value:String,rect:Rect2,color:Color,fs:int=24)->void:
	draw_style_box(CafeTheme.frame(CafeTheme.kind(color)),rect)
	if not value.is_empty():txt(value,rect.grow(-7),fs,Color("fffff1"))

## Compact picture-first order cards, with integrated patience, price and selection.
func order_card_rect(cx:float,spacing:float)->Rect2:
	var width:=minf(430.0,spacing-20.0)
	return Rect2(cx-width*0.5,24,width,CARD_HEIGHT)

func draw_order_bubble(r:Rect2, recipe:Dictionary, selected:bool, payment_risk:bool=false, urgent:bool=false, ratio:float=1.0) -> void:
	var border:=Color("d84c3a").lerp(Color("ffad88"),roundf((0.35+0.35*sin(clock*7.5))*8.0)/8.0) if urgent else Color("e6a12b") if selected else Color("754026")
	var fill:=Color("fff5e9")
	var cx:=r.get_center().x
	style(Rect2(r.position+Vector2(0,5),r.size),Color(0.12,0.14,0.10,0.26),Color.TRANSPARENT,18,0)
	draw_colored_polygon(PackedVector2Array([Vector2(cx-16,r.end.y-3),Vector2(cx+16,r.end.y-3),Vector2(cx,r.end.y+15)]),border)
	style(r,fill,border,28,5 if urgent or selected else 3)
	draw_colored_polygon(PackedVector2Array([Vector2(cx-11,r.end.y-4),Vector2(cx+11,r.end.y-4),Vector2(cx,r.end.y+9)]),fill)
	var product_rect:=Rect2(r.position+Vector2(9,8),Vector2(minf(184.0,r.size.x*0.44),r.size.y-18.0))
	var items:Array=recipe.items
	match str(recipe.get("kind","waffle")):
		"drink":
			if items.is_empty():ingredient_sprite("vanilla_shake",product_rect)
			else:ingredient_sprite(str(items[0]),product_rect)
		"sundae":
			var flavor:Array=items.filter(func(id):return game.ingredient(str(id)).get("group","")=="ice")
			ingredient_sprite(str(flavor[0]) if not flavor.is_empty() else "vanilla_ice",product_rect)
		_:
			Premium.tool(self,8,product_rect.grow(-2),Color.WHITE,true)
			draw_toppings(items,product_rect.get_center(),product_rect.size.x*0.36,product_rect.size.x/180.0)
			if recipe.get("packed",false):
				atlas_sprite(TOPPINGS_B,5,19,Rect2(product_rect.position+Vector2(55,47),Vector2(36,36)))
	var icon_left:=product_rect.end.x+12.0
	var icon_area:=r.end.x-icon_left-10.0
	var step:=minf(84.0,icon_area/maxf(1.0,float(items.size())))
	for j in range(items.size()):
		var ir:=Rect2(icon_left+j*step,r.position.y+(r.size.y-step)*0.5,step-2,step-2)
		# Whole fruit/portion imagery, not a duplicate stock container, where available.
		if not Premium.icon(self,str(items[j]),ir) and not MotionArt.piece(self,str(items[j]),ir):
			ingredient_sprite(str(items[j]),ir)
	# Classic picture bubble, with visible vertical patience in its own lane.
	draw_line(Vector2(icon_left-7,r.position.y+13),Vector2(icon_left-7,r.end.y-13),Color("d8b18f"),2.0,true)
	if selected:
		var mark:=r.position+Vector2(13,12)
		draw_polyline(PackedVector2Array([mark,mark+Vector2(5,6),mark+Vector2(15,-5)]),Color("258852"),3,true)

func draw_combo_card(r:Rect2,order:Dictionary,ratio:float,selected:bool)->void:
	var border:=Color("d84c3a").lerp(Color("ffad88"),roundf((0.35+0.35*sin(clock*7.5))*8.0)/8.0) if ratio<=RED_THRESHOLD else Color("e6a12b") if selected else Color("754026")
	style(r,Color("fff8e7"),border,14,4 if selected or ratio<=RED_THRESHOLD else 2)
	var parts:Dictionary=game.order_components(order)
	var delivered:Dictionary=order.get("delivered",{})
	var row_index:=0
	for key in parts:
		var rec:Dictionary=game.recipe(parts[key])
		var done:bool=delivered.has(key)
		var row_h:=(r.size.y-14.0)/maxf(1.0,float(parts.size()))
		var row:=Rect2(r.position+Vector2(8,7+row_index*row_h),Vector2(r.size.x-16,row_h-4))
		style(row,Color("dcebd4") if done else Color("f1e3c7"),Color.TRANSPARENT,8,0)
		var icon:=Rect2(row.position+Vector2(2,0),Vector2(row.size.y*1.15,row.size.y))
		var item_plate:Dictionary={"base":true,"kind":rec.get("kind","waffle"),"items":rec.items,"packed":rec.get("packed",false)}
		var items:Array=rec.items
		var cup:bool=str(rec.get("kind","waffle")) in ["drink","sundae"]
		if cup and not items.is_empty():
			ingredient_sprite(str(items[0]),icon.grow(row.size.y*0.12))
			items=items.slice(1)
		else:draw_plate_food(item_plate,icon.get_center(),row.size.y)
		var piece:=minf(row.size.y-6.0,(row.size.x-icon.size.x-40.0)/maxf(1.0,float(items.size())))
		for j in range(items.size()):
			var ir:=Rect2(row.position+Vector2(icon.size.x+8+j*(piece+4),(row.size.y-piece)*0.5),Vector2(piece,piece))
			if game.ingredient(str(items[j])).get("group","") in ["drink","ice"]:ir=ir.grow(piece*0.10)
			if not MotionArt.piece(self,str(items[j]),ir):ingredient_sprite(str(items[j]),ir)
		if done:
			var mark:=Vector2(row.end.x-15,row.get_center().y)
			draw_polyline(PackedVector2Array([mark-Vector2(9,0),mark-Vector2(4,-5),mark+Vector2(5,-7)]),Color("338451"),3,true)
		row_index+=1

func draw_customers(layout:Dictionary) -> void:
	var count:int=game.state.orders.size()
	var present:=false
	for order in game.state.orders:
		if int(order.id)==selected_order:present=true
	if not present:selected_order=-1
	if count==0:return
	var spacing:=customer_spacing(layout.size())
	var entries:Array[Dictionary]=[]
	for i in range(count):
		var order:Dictionary=game.state.orders[i]
		var lane:Dictionary=layout[int(order.id)]
		var cx:float=lane.cx
		var ratio:=clampf(float(order.patience)/maxf(1.0,float(order.max_patience)),0.0,1.0)
		var v:Dictionary=visuals.get(int(order.id),{})
		if v.is_empty():
			v=CharacterMotion.new_customer(order,cx)
			v.age=CharacterMotion.ENTER-float(order.get("arrival",0.0))
		var pose:=lane_pose(v,lane,ratio,game.state.engagement.quality=="low")
		entries.append({"order":order,"cx":cx,"ratio":ratio,"v":v,"pose":pose,"lane":lane})
	# Walking guests traverse the doorway path behind stationary guests.
	for walking in [true,false]:
		for e in entries:
			var pose:Dictionary=e.pose
			if (pose.stage=="enter")!=walking:continue
			var partial:=CharacterMotion.partial_pose(e.v,pose.center)
			var actor_pose:int=CharacterMotion.POSE_EAT if not partial.is_empty() else int(pose.pose)
			draw_actor(e.v,actor_pose,pose.center,Vector2.ONE*float(e.lane.actor)*float(pose.scale),float(pose.alpha),false)
			draw_partial(e.v,pose.center,float(pose.alpha))
			if not walking and partial.is_empty():
				if pose.stage=="impatient" and (float(e.v.get("caption_left",0.0))>0.0 or float(e.v.get("wrong_left",0.0))>0.0):draw_persona_reaction(e.v,pose.center,actor_pose)
				draw_customer_caption(e.v,float(e.cx),float(e.lane.spacing))
	for e in entries:
		var order:Dictionary=e.order
		var cx:float=e.cx
		var ratio:float=e.ratio
		var selected:=selected_order==int(order.id)
		var bubble:=order_card_rect(cx,spacing)
		if not game.order_ready(order):continue
		if not str(order.get("side_recipe","")).is_empty():draw_combo_card(bubble,order,ratio,selected)
		else:draw_order_bubble(bubble,game.recipe(order.recipe),selected,order.get("kind","")=="nonpayer",ratio<=RED_THRESHOLD,ratio)
		draw_patience(bubble,ratio)
		if int(order.get("group_id",0))>0:
			var mark:=bubble.end+Vector2(-20,13)
			draw_line(mark-Vector2(10,0),mark+Vector2(5,0),Color("548487"),3,true)
			draw_circle(mark-Vector2(10,0),5,Color("548487"));draw_circle(mark+Vector2(5,0),5,Color("548487"))
		# No lane shares a touch target with another player-facing order.
		hit("order",int(order.id),e.lane.rect)

func draw_patience(bubble:Rect2,ratio:float)->void:
	var r:=Rect2(bubble.end.x-29,bubble.end.y+15,32,146)
	style(r,Color("4a3945"),Color("fff5e9"),16,5)
	style(r.grow(-6),Color("77747c"),Color("cdbfc0"),10,2)
	var h:=maxf(0.0,(r.size.y-14)*clampf(ratio,0,1))
	var color:=Color("f62c30") if ratio<=RED_THRESHOLD else Color("ffcd24") if ratio<=0.6 else Color("48d92d")
	if h>0:
		style(Rect2(r.position.x+8,r.end.y-7-h,16,h),color,color.lightened(.25),7,1)
	var c:=r.get_center()+Vector2(0,70)
	draw_circle(c,23,Color("fff8e9"))
	draw_circle(c,19,Color("8c2433"))
	var heart:=PackedVector2Array()
	for i in range(41):
		var a:=float(i)*TAU/40.0
		heart.append(c+Vector2(16.0*pow(sin(a),3.0),-13.0*cos(a)+5.0*cos(2.0*a)+2.0*cos(3.0*a)+cos(4.0*a)))
	draw_colored_polygon(heart,Color("ff353e"))
	draw_polyline(heart,Color("731b2c"),2,true)

func machine_light(center:Vector2,working:bool=false)->void:
	draw_circle(center,7,Color("243a38"))
	draw_circle(center,4,Color("a0f1a4") if working else Color("d3a469"))
	if working:draw_circle(center,11,Color(0.44,0.95,0.49,0.20))

func machine_base(r:Rect2,working:bool=false)->void:
	style(r,Color("39514e"),Color("c9aa76"),6,2)
	style(Rect2(r.position+Vector2(5,4),Vector2(maxf(1.0,r.size.x-10),5)),Color("a2b6ad"),Color.TRANSPARENT,2,0)
	machine_light(r.end-Vector2(13,r.size.y/2.0),working)

func endgame_layout()->bool:
	return game!=null and ["shake_station","ice_station","pack_station","spread_pump","sauce_pump","auto_bins"].any(func(id):return game.owned(id))

func draw_security() -> void:
	if endgame_layout():
		draw_endgame_security()
		return
	var incident:Dictionary=game.state.incident
	var kind:String=incident.get("kind","")
	var nonpayer:bool=game.pending_nonpayer()>=0
	var cash_r:=Rect2(1518,368,252,199)
	if game.equipment_tier("register")>0:
		reference_piece(Rect2(1270,372,247,210),Rect2(1490,350,285,217),[Vector2(1354,376),Vector2(1455,376),Vector2(1473,386),Vector2(1472,425),Vector2(1510,448),Vector2(1510,550),Vector2(1477,577),Vector2(1282,568),Vector2(1276,549),Vector2(1277,479),Vector2(1320,430),Vector2(1347,421)])
		if game.owned("safe_register"):
			machine_base(Rect2(1574,494,167,27),machine_flashes.has("cash"))
			draw_rect(Rect2(1641,497,21,17),Color("d4b278"))
			draw_arc(Vector2(1651,498),8,PI,TAU,12,Color("f3d99b"),3,true)
	else:reference_piece(Rect2(1270,372,247,210),Rect2(1490,350,285,217),[Vector2(1354,376),Vector2(1455,376),Vector2(1473,386),Vector2(1472,425),Vector2(1510,448),Vector2(1510,550),Vector2(1477,577),Vector2(1282,568),Vector2(1276,549),Vector2(1277,479),Vector2(1320,430),Vector2(1347,421)])
	if game.state.cash_due>0:
		var coin_r:=Rect2(1552,494,207,71)
		if not (pointer!=-2 and origin.get("kind","")=="cash_coins" and travel>18):
			for i in range(3):draw_coin(Vector2(1583+i*32,505+sin(clock*4+i)*3),13)
		badge("+"+str(game.state.cash_due)+" G",Rect2(1552,527,207,38),Color("4d8244"),23)
	elif machine_flashes.has("cash"):
		badge("+"+str(auto_cash)+" G • "+t("Oto","Auto"),Rect2(1552,521,207,44),Color("4d8244"),21)
	elif game.owned("register_pro"):machine_light(Vector2(1725,531),false)
	hit("cash",0,cash_r)
	if game.state.cash_due>0:hit("cash_coins",0,Rect2(1552,494,207,71))
	var risk_r:=Rect2(1270,548,235,95)
	if kind=="thief" or kind=="payment" or nonpayer or kind=="help":
		style(risk_r,Color("59372a"),Color("e8ae70"),12,2)
		if kind=="help":draw_texture_rect(HELP_VISITOR,Rect2(1275,552,72,72),false)
		else:portrait_sprite(27 if kind=="thief" else 26,Rect2(1275,552,72,72))
		var line:=t("Dokun: ","Tap: ")+str(3-int(incident.get("taps",0))) if kind=="thief" else t("İkram et","Offer food") if kind=="help" else t("Ödeme riski","Payment risk")
		txt(line,Rect2(1346,553,151,44),21,GOLD)
		if kind=="help":
			Art.food(self,0,Rect2(1380,589,56,48))
			hit("incident","help",risk_r)
		elif not kind.is_empty():
			progress(Rect2(1351,611,140,19),float(incident.get("time",0))/maxf(1.0,float(incident.get("max_time",1))),Color("e35d51"))
	var response:=character_motion.resolution_pose()
	if not response.is_empty() and kind.is_empty() and not nonpayer:
		var action:String=response.action
		var label_:String=t("Alarm! Hırsız uzaklaştı","Alarm! Thief left") if action=="alarm" else t("Hırsız uzaklaştı","Thief fled") if action=="shoo" else t("Zabıta müdahale etti","Municipal support") if action=="municipal" else t("İkram edildi","Help offered") if action=="help" else t("Kayıp","Loss")+" −"+str(response.amount)+" G" if action in ["stolen","unpaid"] else t("Misafir ayrıldı","Guest left")
		style(risk_r,Color("59372a"),Color("e8ae70"),12,2)
		txt(label_,risk_r.grow(-7),20,Color("ffad94") if action in ["stolen","unpaid"] else Color("c9f6a7"))
	# Wall-mounted physical bell and rotary telephone. The wall's lower left
	# has no customer/ingredient hit zones.
	var alarm_r:=Rect2(1565,600,222,119)
	var phone_r:=Rect2(1565,733,222,119)
	premium_security_button(alarm_r,3,t("Alarm","Alarm") if game.owned("alarm_discount") else t("Alarm kilitli","Alarm locked"),Color("c52224") if game.owned("alarm_discount") else Color("8d6653"),kind=="thief" and game.owned("alarm_discount"))
	premium_security_button(phone_r,4,t("Zabıta","Security"),Color("1475b9"),kind=="payment" or nonpayer)
	hit("incident","alarm",alarm_r)
	hit("incident","municipal",phone_r)

func draw_endgame_security() -> void:
	var incident:Dictionary=game.state.incident
	var kind:String=incident.get("kind","")
	var cash_r:=Rect2(1185,400,250,199)
	reference_piece(Rect2(1270,372,247,210),cash_r,[Vector2(1354,376),Vector2(1455,376),Vector2(1473,386),Vector2(1472,425),Vector2(1510,448),Vector2(1510,550),Vector2(1477,577),Vector2(1282,568),Vector2(1276,549),Vector2(1277,479),Vector2(1320,430),Vector2(1347,421)])
	if game.owned("safe_register"):machine_base(Rect2(1232,546,156,24),machine_flashes.has("cash"))
	if game.state.cash_due>0:badge("+"+str(game.state.cash_due)+" G",Rect2(1200,565,217,39),Color("4d8244"),23)
	elif machine_flashes.has("cash"):badge("+"+str(auto_cash)+" G",Rect2(1200,565,217,39),Color("4d8244"),23)
	hit("cash",0,cash_r)
	draw_equipment_cabinet()
	if game.state.cash_due>0:hit("cash_coins",0,Rect2(1200,530,217,70))
	var response:=character_motion.resolution_pose()
	# The cabinet stays visible even during security events.
	var alarm_r:=Rect2(1455,710,158,150)
	var phone_r:=Rect2(1628,710,158,150)
	classic_button("",alarm_r,Color("c52224") if game.owned("alarm_discount") else Color("7d6455"),30)
	if kind=="thief" and game.owned("alarm_discount") or response.get("action","")=="alarm":
		draw_arc(alarm_r.get_center(),65,0,TAU,32,Color(1,0.79,0.23,0.82),4,true)
	classic_button("",phone_r,Color("1475b9"),29)
	Premium.hud(self,3,Rect2(alarm_r.position+Vector2(40,8),Vector2(78,58)))
	txt(t("Alarm","Alarm") if game.owned("alarm_discount") else t("Kilitli","Locked"),Rect2(alarm_r.position+Vector2(0,77),Vector2(158,54)),26)
	Premium.hud(self,4,Rect2(phone_r.position+Vector2(40,8),Vector2(78,58)))
	txt(t("Zabıta","Security"),Rect2(phone_r.position+Vector2(0,77),Vector2(158,54)),30)
	hit("incident","alarm",alarm_r);hit("incident","municipal",phone_r)
func premium_security_button(r:Rect2,icon:int,title_:String,color:Color,active:bool)->void:
	classic_button("",r,color)
	var region:Rect2=Premium.HUD_REGIONS[icon]
	var uv:=Rect2(0.19,0.12,0.62,0.66)
	var inner:=Rect2(region.position+region.size*uv.position,region.size*uv.size)
	Premium.draw(self,Premium.HUD,inner,Rect2(r.position+Vector2(69,8),Vector2(84,63)),Color.WHITE,true)
	var font:=get_theme_default_font()
	var pos:=r.position+Vector2(0,93)
	draw_string_outline(font,pos,title_,HORIZONTAL_ALIGNMENT_CENTER,r.size.x,28,6,Color("512029") if icon==3 else Color("163b66"))
	draw_string(font,pos,title_,HORIZONTAL_ALIGNMENT_CENTER,r.size.x,28,Color.WHITE)
	if active:draw_arc(r.get_center(),49,0,TAU,32,Color(1,.92,.3,.78),4,true)

func draw_wall_bell(r:Rect2,active:bool)->void:
	var c:=r.get_center()
	style(r.grow(-6),Color("875535"),Color("e8bf83"),12,3)
	draw_circle(c+Vector2(2,4),33,Color("713326"))
	draw_circle(c,31,Color("c73932"))
	draw_circle(c-Vector2(6,7),22,Color("f26b50"))
	draw_arc(c,27,PI,TAU,26,Color("ffd2a5"),3,true)
	draw_circle(c+Vector2(0,10),7,Color("eabe73"))
	draw_line(c+Vector2(-27,21),c+Vector2(27,21),Color("85392c"),6,true)
	if active:draw_arc(c,40,0,TAU,32,Color(1,0.85,0.25,0.6+0.3*sin(clock*9)),3,true)

func draw_wall_phone(r:Rect2,active:bool)->void:
	var c:=r.get_center()
	style(r.grow(-7),Color("704b30"),Color("e8bf83"),12,3)
	style(Rect2(c-Vector2(27,26),Vector2(54,63)),Color("30685f"),Color("183c39"),9,3)
	draw_circle(c+Vector2(0,12),18,Color("e1c497"))
	draw_circle(c+Vector2(0,12),9,Color("39736c"))
	for i in range(8):draw_circle(c+Vector2(0,12)+Vector2.from_angle(i*TAU/8)*13,3,Color("244943"))
	style(Rect2(c-Vector2(35,33),Vector2(70,20)),Color("387b70"),Color("183c39"),8,3)
	style(Rect2(c-Vector2(36,28),Vector2(16,22)),Color("387b70"),Color("183c39"),5,2)
	style(Rect2(c+Vector2(20,-28),Vector2(16,22)),Color("387b70"),Color("183c39"),5,2)
	if active:draw_arc(c,40,0,TAU,32,Color(1,0.85,0.25,0.6+0.3*sin(clock*9)),3,true)

func draw_incident_confirmation()->void:
	if incident_confirmation.is_empty():return
	var fee:int=game.alarm_cost() if incident_confirmation=="alarm" else game.municipal_cost() if incident_confirmation=="municipal" else game.help_cost()
	var r:=Rect2(1320,568,300,146)
	style(r,Color("fff3da"),Color("784529"),18,4)
	txt(str(fee)+" G",Rect2(r.position+Vector2(10,8),Vector2(280,42)),29,Color("704124"))
	var yes:=Rect2(r.position+Vector2(19,61),Vector2(117,65))
	var no:=Rect2(r.position+Vector2(164,61),Vector2(117,65))
	style(yes,Color("458d52"),Color("255a34"),12,3)
	style(no,Color("a94833"),Color("75301e"),12,3)
	var c:=yes.get_center()
	draw_polyline(PackedVector2Array([c+Vector2(-18,0),c+Vector2(-5,13),c+Vector2(20,-14)]),CREAM,6,true)
	c=no.get_center()
	draw_line(c-Vector2(15,15),c+Vector2(15,15),CREAM,6,true)
	draw_line(c+Vector2(-15,15),c+Vector2(15,-15),CREAM,6,true)
	hit("incident_confirm",incident_confirmation,yes)
	hit("incident_cancel",0,no)

# Source artwork supplies only stationary objects; orders, stock and food are live.
func reference_piece(source:Rect2,target:Rect2,outline:Array=[])->void:
	if outline.is_empty():
		draw_texture_rect_region(REFERENCE,target,source)
		return
	var points:=PackedVector2Array()
	var uvs:=PackedVector2Array()
	for point in outline:
		var q:Vector2=point
		points.append(target.position+(q-source.position)/source.size*target.size)
		uvs.append(q/REFERENCE.get_size())
	draw_polygon(points,PackedColorArray([Color.WHITE]),uvs,REFERENCE)

func draw_counter() -> void:
	if endgame_layout():
		draw_endgame_counter()
		return
	# Full physical wooden surface, no nested menu or ingredient pages.
	draw_bowl()
	draw_irons()
	draw_ingredients()
	draw_plates()
	# The reference's red checked cloth is the discreet chef drawer handle. It lies
	# under the cutting board so fruit and slices on the board are never hidden.
	# Anchored to the physical screen edge, so a camera-cutout inset never shows its cut side.
	reference_piece(Rect2(0,650,124,214),Rect2(minf(0.0,screen_left_field()),681,123,219),[Vector2(0,650),Vector2(40,656),Vector2(82,668),Vector2(111,683),Vector2(122,695),Vector2(113,710),Vector2(88,744),Vector2(54,787),Vector2(15,847),Vector2(0,864)])
	draw_cutting_board()
	draw_plate_stack()
	if not chef_open:
		var tab:=Rect2(0,234,86,148)
		style(tab,Color("a92a32"),Color("f7d69d"),13,3)
		Premium.hud(self,0,Rect2(7,239,72,76))
		draw_string(get_theme_default_font(),Vector2(10,335),t("Mutfak","Kitchen"),HORIZONTAL_ALIGNMENT_LEFT,-1,18,CREAM)
		draw_line(Vector2(32,351),Vector2(51,361),CREAM,4,true)
		draw_line(Vector2(51,361),Vector2(32,371),CREAM,4,true)
		hit("chef",0,tab)

func draw_endgame_counter() -> void:
	# Three organized work bays, with no extra appliances stacked on the worktop.
	style(Rect2(10,391,610,250),Color("946033"),Color("e4af54"),24,5)
	style(Rect2(19,403,592,228),Color("bd7934"),Color("7b421e"),18,2)
	style(Rect2(629,385,540,244),Color("965c2c"),Color("edac55"),19,4)
	draw_bowl()
	draw_irons()
	draw_ingredients()
	draw_plates()
	# Fruit cutting is the only machine in the left-front prep area.
	if game.owned("auto_fruit"):
		style(Rect2(30,665,236,192),Color("9c5e2c"),Color("ecc17a"),20,4)
		draw_texture_rect(ENDGAME_CUTTER,Rect2(52,650,186,207),false)
		machine_light(Vector2(239,824),machine_flashes.has("fruit") or equipment_motion.active("slice"))
		hit("cut_board",0,Rect2(30,650,236,210))
		if not game.board_id().is_empty():
			draw_cut_fruit(game.board_id(),Vector2(139,743),85,int(game.state.fruit_work.get(game.board_id(),0)))
	else:draw_cutting_board()
	draw_plate_stack()
	if not chef_open:
		var tab:=Rect2(0,234,86,148)
		style(tab,Color("a92a32"),Color("f7d69d"),13,3)
		Premium.hud(self,0,Rect2(7,239,72,76))
		txt(t("Mutfak","Kitchen"),Rect2(0,314,86,37),20)
		hit("chef",0,tab)

func draw_plate_stack()->void:
	# One spare plate, rather than a visible stack of dishes.
	var r:=Rect2(1182,606,245,102) if endgame_layout() else Rect2(1240,745,290,145)
	Premium.tool(self,7,r,Color.WHITE,true)
	hit("plate_stack",0,r)

func draw_chef_drawer()->void:
	if chef_slide<=0.0 and not chef_open:return
	var x:=lerpf(-465.0,0.0,chef_slide)
	var drawer:=Rect2(x,75,465,800)
	draw_rect(Rect2(0,0,W,H),Color(0.09,0.04,0.02,0.30*chef_slide))
	zones.clear()
	style(drawer,Color("54281c"),Color("f5c981"),22,4)
	Premium.hud(self,0,Rect2(x+16,90,132,150))
	txt(t("Usta","Chef"),Rect2(x+157,103,205,65),38)
	var close:=Rect2(x+386,89,64,62)
	classic_button("×",close,Color("ac2630"),35)
	hit("chef",0,close)
	txt(t("Malzeme iste • anında dolar","Request stock • fills instantly"),Rect2(x+16,244,429,52),26)
	var index:=0
	# Match the actual visible counter slots, including dry toppings such as
	# sprinkles. No fruit preparation is routed through the chef drawer.
	for item in counter_slots():
		if item.is_empty() or item.get("group","")=="fruit" or index>=8:continue
		var id:String=item.id
		var available:bool=game.can_kitchen_refill(id)
		var pos:=Vector2(x+18+(index%2)*218,306+floori(index/2.0)*111)
		var r:=Rect2(pos,Vector2(211,103))
		style(r,Color("855037"),Color("d8a675"),12,2)
		ingredient_sprite(id,Rect2(pos+Vector2(7,3),Vector2(56,56)))
		txt(str(game.state.stock.get(id,0))+"/"+str(game.stock_cap()),Rect2(pos+Vector2(69,3),Vector2(126,50)),24)
		var request:=Rect2(pos+Vector2(7,56),Vector2(197,41))
		classic_button(t("Doldur","Refill") if available else t("Dolu","Full"),request,Color("45894b") if available else Color("725e4b"),22)
		hit("chef_request",id,r)
		index+=1
	# Legacy waste/pack gameplay remains accessible off the main reference counter.
	var discard:=Rect2(x+18,775,204,65)
	classic_button(t("Tablayı temizle","Clear plate"),discard,Color("994839"),22)
	hit("discard_plate",0,discard)
	if game.owned("pack_station"):
		var pack:=Rect2(x+236,775,209,65)
		classic_button(t("Paketle","Pack"),pack,Color("a06832"),24)
		hit("station","pack",pack)

## Step-by-step guidance until the very first order of day one is served.
func tutorial_step()->Dictionary:
	if game==null or game.run_mode!="campaign" or int(game.state.day)!=1 or int(game.state.served)>0 or not game.active():return {}
	var bowl:=zone_center("bowl",0,Vector2(120,540))
	var iron:=zone_center("iron",0,Vector2(321,540))
	var plate:=plate_rect(0).get_center()
	var ready_order:Dictionary={}
	for order in game.state.orders:
		if game.order_ready(order):ready_order=order;break
	if game.state.plates[0].base:
		if ready_order.is_empty():return {"text":t("Müşteri geliyor…","A customer is coming…"),"at":plate}
		var pending:Array=game.pending_recipes(ready_order)
		if pending.is_empty():return {}
		for id in game.recipe(pending[0]).items:
			if not id in game.state.plates[0].items:
				return {"text":t("Sipariş kartındaki malzemeleri ekle","Add the toppings on the order card"),"at":zone_center("ingredient",id,plate),"to":plate}
		return {"text":t("Tabağı müşteriye sürükle","Drag the plate to the customer"),"at":plate,"to":zone_center("order",int(ready_order.id),Vector2(900,200))}
	match str(game.state.irons[0].phase):
		"ready":return {"text":t("Waffle'ı tabağa sürükle","Drag the waffle to the plate"),"at":iron,"to":plate}
		"batter":return {"text":t("Makineye dokun, pişir","Tap the iron to bake"),"at":iron}
		"empty":
			if int(game.state.batter)>0:return {"text":t("Hamuru makineye sürükle","Drag the batter to the iron"),"at":bowl,"to":iron}
			return {"text":t("Hamur kasesine dokun","Tap the batter bowl"),"at":bowl}
		"burnt":return {}
	return {"text":t("Pişiyor…","Baking…"),"at":iron}

func zone_center(kind:String,id:Variant,fallback:Vector2)->Vector2:
	for zone in zones:
		if zone.kind==kind and zone.id==id:return zone.rect.get_center()
	return fallback

func draw_tutorial()->void:
	var step:=tutorial_step()
	if step.is_empty():return
	var banner:=Rect2(1130,232,590,72) if not game.state.orders.is_empty() else Rect2(615,106,570,75)
	style(banner,Color("fff5e9"),Color("875130"),24,3)
	var fs:=32
	while fs>18 and get_theme_default_font().get_string_size(step.text,HORIZONTAL_ALIGNMENT_LEFT,-1,fs).x>banner.size.x-30:fs-=1
	txt(step.text,banner,fs,Color("5b2b22"))
	if pointer!=-2:return
	var at:Vector2=step.at
	draw_arc(at,78+sin(clock*4)*6,0,TAU,64,Color(1,1,1,0.85),5,true)
	if step.has("to"):
		var u:=fmod(clock,1.7)/1.7
		var p:Vector2=at.lerp(step.to,smoothstep(0.1,0.8,u))
		for n in range(1,9):draw_circle(at.lerp(step.to,n/9.0),5,Color(1,1,1,0.55))
		draw_circle(p,24,Color(1,1,1,0.9));draw_circle(p,17,Color("e8963e"))

func draw_whole_fruit(id:String,c:Vector2,diameter:float,tint:Color=Color.WHITE)->void:
	var i:=RAW_FRUIT_IDS.find(id)
	if i>=0:
		var cell:=RAW_FRUIT.get_size()/Vector2(5,4)
		var region:=Rect2(Vector2(i%5,floori(i/5.0))*cell,cell)
		Art.fit_region(self,RAW_FRUIT,region,Rect2(c-Vector2.ONE*diameter/2.0,Vector2.ONE*diameter),tint,true)
	else:draw_piece(id,c,diameter)

# One visibly separated portion per completed knife crossing.
static func slice_centers(c:Vector2,diameter:float,cuts:int)->Array[Vector2]:
	var positions:Array[Vector2]=[]
	var count:=clampi(cuts,0,3)
	for n in range(count):
		positions.append(c+Vector2((float(n)-float(count-1)*0.5)*diameter*1.05,4.0*sin(float(n)*2.2)))
	return positions

func draw_cut_fruit(id:String,c:Vector2,diameter:float,cuts:int)->void:
	for pos in slice_centers(c,diameter,cuts):
		draw_piece(id,pos,diameter)

func draw_cutting_board() -> void:
	var r:=Rect2(35,670,567,190)
	if game.owned("auto_fruit"):
		draw_contact_shadow(Vector2(174,801),Vector2(116,19),0.23)
		draw_texture_rect(ENDGAME_CUTTER,Rect2(54,650,186,207),false)
		machine_light(Vector2(238,824),machine_flashes.has("fruit") or equipment_motion.active("slice"))
		if equipment_motion.active("slice"):
			var data:=equipment_motion.payload("slice")
			var refilled:=str(data.get("id",""))
			if not refilled.is_empty():draw_cut_fruit(refilled,Motion.arc(Vector2(173,747),Vector2(274,781),equipment_motion.progress("slice"),12),38,2)
		hit("cut_board",0,r)
		return
	var id:String=game.board_id()
	if id.is_empty():
		# Faint preview of the fruit a tap on the board will fetch.
		var hint:=suggested_fruit()
		if not hint.is_empty():
			var pulse:=0.5 if game.state.engagement.quality=="low" else 0.42+0.16*sin(clock*3.2)
			draw_whole_fruit(hint,Vector2(139,743),78,Color(1,1,1,pulse))
	if id.is_empty():reference_piece(Rect2(78,682,442,173),Rect2(87,681,515,209),[Vector2(79,817),Vector2(85,794),Vector2(124,727),Vector2(131,696),Vector2(145,691),Vector2(159,691),Vector2(170,686),Vector2(185,684),Vector2(202,685),Vector2(217,691),Vector2(452,690),Vector2(473,700),Vector2(484,725),Vector2(487,750),Vector2(505,786),Vector2(510,805),Vector2(503,826),Vector2(487,842),Vector2(466,847),Vector2(102,847),Vector2(85,839)])
	else:MotionArt.tool(self,2,Rect2(35,670,286,151),Color.WHITE,true)
	var cuts:int=int(game.state.fruit_work.get(id,0))
	var ready:bool=game.fruit_ready()
	var center:=Vector2(139,743)
	var board_touch:=gesture_for("cut_board")
	var moving:bool=ready and not board_touch.get("cut_gesture",false) and float(board_touch.get("max_displacement",0))>35
	var p:=equipment_motion.progress("slice")
	var slicing:=equipment_motion.active("slice")
	if not id.is_empty() and not moving:
		if cuts==0:draw_whole_fruit(id,center,99)
		else:
			# The uncut portion remains on the board until the final crossing.
			var portion_size:=43.0
			var locations:=slice_centers(center,portion_size,cuts)
			for n in range(locations.size()):
				var at:=locations[n]
				if slicing and n==locations.size()-1:
					at=Motion.arc(center,at,Motion.tween_curve(p/0.68),9)
				draw_piece(id,at,portion_size)
			if not ready:
				var remainder:=center+Vector2(83,0)
				draw_whole_fruit(id,remainder,lerpf(53,37,float(cuts)/game.slice_goal()))
			if slicing and p<0.5:
				draw_arc(center,18+16*p,0.1,2.9,16,Color(1,0.91,0.75,0.5*(1-p*2)),2,true)
	elif slicing and not moving:
		var data:=equipment_motion.payload("slice")
		draw_cut_fruit(str(data.id),Motion.arc(data.get("from",center),center,clampf(p/0.3,0.0,1.0),19),42,2)
	var cut:=sin(clampf((p-0.12)/0.60,0.0,1.0)*PI) if slicing else 0.0
	var knife_held:bool=float(knife_gesture().get("travel",0))>8
	if not knife_held and not id.is_empty():rotated_tool(3,Vector2(235,716)+Vector2(-61,22)*cut,Vector2(130,73) if game.owned("fruit_fast") else Vector2(112,64),-0.36+0.44*cut)
	if slicing and game.state.engagement.quality!="low":
		rotated_tool(11,Vector2(273,720)+Vector2(-61,22)*cut,Vector2(57,48),-0.32)
	hit("cut_board",0,r)
	if not id.is_empty():
		if not ready:hit("knife",0,Rect2(210,679,83,80))
		var clear_rect:=Rect2(512,782,60,34)
		style(clear_rect,Color("875235"),Color("ecd2a0"),8,2)
		var center_clear:=clear_rect.get_center()
		draw_line(center_clear-Vector2(8,8),center_clear+Vector2(8,8),CREAM,3,true)
		draw_line(center_clear+Vector2(8,-8),center_clear+Vector2(-8,8),CREAM,3,true)
		hit("board_clear",0,clear_rect)

func rotated_tool(i:int,c:Vector2,dimensions:Vector2,angle:float,tint:Color=Color.WHITE)->void:
	# Rotation is in logical counter coordinates, always restore the field transform.
	draw_set_transform_matrix(field_transform()*Transform2D(angle,c))
	MotionArt.tool(self,i,Rect2(-dimensions/2.0,dimensions),tint)
	draw_set_transform_matrix(field_transform())

func draw_piece(id:String,c:Vector2,diameter:float,tint:Color=Color.WHITE)->void:
	var item:Dictionary=game.ingredient(id)
	if item.is_empty():return
	var dst:=Rect2(c-Vector2.ONE*diameter/2.0,Vector2.ONE*diameter)
	if tint==Color.WHITE:
		match id:
			"strawberry":
				reference_piece(Rect2(198,748,70,54),dst,[Vector2(199,781),Vector2(207,765),Vector2(225,750),Vector2(244,751),Vector2(258,758),Vector2(265,770),Vector2(260,782),Vector2(243,790),Vector2(219,799),Vector2(205,795)])
				return
			"banana":
				reference_piece(Rect2(300,722,58,47),dst,[Vector2(303,744),Vector2(308,732),Vector2(321,725),Vector2(338,724),Vector2(350,730),Vector2(356,740),Vector2(353,753),Vector2(342,764),Vector2(325,767),Vector2(310,761),Vector2(302,752)])
				return
	var idx:=RAW_FRUIT_IDS.find(id)
	if idx>=0:
		var cell:=SLICED_FRUIT.get_size()/Vector2(5,4)
		var region:=Rect2(Vector2(idx%5,floori(idx/5.0))*cell,cell)
		Art.fit_region(self,SLICED_FRUIT,region,Rect2(c-Vector2.ONE*diameter/2.0,Vector2.ONE*diameter),tint,true)
		return
	if not MotionArt.piece(self,id,Rect2(c-Vector2.ONE*diameter/2.0,Vector2.ONE*diameter),tint):
		var color:=Color(Color.html(item.color),tint.a)
		draw_circle(c,diameter*0.39,color.darkened(0.15))
		draw_circle(c-Vector2(1,2),diameter*0.33,color)
		draw_circle(c-Vector2(2,3),diameter*0.12,color.lightened(0.32))

func draw_bowl() -> void:
	var r:=Rect2(28,407,188,255)
	draw_contact_shadow(Vector2(122,591),Vector2(83,16),0.22)
	var tier:int=game.equipment_tier("batter")
	var touch:=gesture_for("bowl")
	var held:bool=not touch.is_empty() and Vector2(touch.last_pos).distance_to(Feel.BOWL_CENTER)<100 and float(touch.travel)>12
	var mixing:bool=equipment_motion.active("mix") or held
	var a:=equipment_motion.progress("mix")*TAU*2.0 if equipment_motion.active("mix") else clock*14.0
	if held:a=(Vector2(touch.drag_display)-Feel.BOWL_CENTER).angle()
	var swish:=Vector2(cos(a)*18,sin(a)*10) if mixing else Vector2.ZERO
	if tier>0:
		# The installed powered mixer and its larger metal bowl occupy the
		# same physical work zone as the starter bowl (no lost touch area).
		atlas_sprite(TOPPINGS_B,5,17,Rect2(42,404,160,138))
		machine_base(Rect2(41,588,162,25),mixing)
		if tier>=2:Art.prop(self,0,Rect2(30,489,188,125))
		else:MotionArt.effect(self,0,Rect2(43,487,159,126))
		var axle:=Vector2(122,522)+Vector2(sin(a)*5,0) if mixing else Vector2(122,522)
		draw_line(axle-Vector2(0,48),axle,Color("d9dcd5"),7,true)
		if tier>=3:machine_light(Vector2(184,474),mixing)
	else:
		# The premium idle sprite has a baked-in ladle; use independent bowl and
		# whisk during stirring so that the utensil follows the player's gesture.
		MotionArt.effect(self,0,Rect2(15,454,214,160),Color.WHITE,true)
		if not mixing:rotated_tool(1,Feel.BOWL_CENTER+Vector2(15,-48),Vector2(121,139),-0.28)
	if mixing:
		var surface:=Feel.BOWL_CENTER
		for n in range(3 if game.state.engagement.quality!="low" else 2):
			var spiral:=PackedVector2Array()
			for k in range(19):
				var q:=float(k)/18.0
				var angle:=a+q*3.5+n*1.9
				var radius:=8+q*35
				spiral.append(surface+Vector2(cos(angle)*radius,sin(angle)*radius*0.43))
			draw_polyline(spiral,Color(1,0.94,0.72,0.52-float(n)*0.10),3.0,true)
		if game.state.engagement.quality!="low":
			for n in range(3):
				var bubble:=surface+Vector2(cos(a+n*2.1)*31,sin(a+n*2.1)*12)
				draw_circle(bubble,2.5+sin(a+n)*0.7,Color(1,0.96,0.79,0.65))
		if tier==0:
			# The whisk head moves through the batter, with its handle above the bowl.
			rotated_tool(1,surface+swish+Vector2(15,-48),Vector2(121,139),-0.28+0.48*cos(a))
	if tier>0:machine_light(Vector2(187,426),mixing)
	hit("bowl",0,r)

func draw_irons() -> void:
	for i in range(game.state.irons.size()):
		var r:=Rect2(224+i*197,397,193,270)
		var iron:Dictionary=game.state.irons[i]
		var phase:String=iron.phase
		var lid:=equipment_motion.opening(i,phase)
		var pose:=MotionArt.hinge_pose(r,lid)
		draw_contact_shadow(Vector2(r.position.x+96.5,r.position.y+208),Vector2(80,16),0.27)
		var premium_stable:=lid<=0.06 or lid>=0.94
		if not premium_stable:MotionArt.iron_body(self,pose)
		var dragging_iron:bool=gesture_dragging("iron",i,18.0) and phase=="ready"
		var pour_key:="pour:"+str(i)
		if phase in ["batter","cooking","ready","burnt"] and not dragging_iron and not premium_stable:
			var c:=Vector2(r.position.x+96.5,r.position.y+143)
			var state:=2 if phase in ["batter","cooking"] else 1 if phase=="burnt" else 0
			var fill:float=Feel.pour_pose(Vector2.ZERO,c,equipment_motion.progress(pour_key)).fill if state==2 else 1.0
			if fill>0.01:
				var size_:=Vector2(124,54)*sqrt(fill)
				var browning:=clampf(float(iron.elapsed)/game.cook_time(),0,1)
				var tint:=Color.WHITE.lerp(Color("e2ac6b"),browning*0.42) if phase=="cooking" else Color.WHITE
				Art.food(self,state,Rect2(c-size_/2.0,size_),tint,true)
				if equipment_motion.active(pour_key) and fill<0.98:
					draw_ellipse_ring(c,Vector2(15+37*fill,5+12*fill),Color(1,0.94,0.71,0.65*(1-fill)),2.0)
		if premium_stable:
			var asset:=1 if lid<=0.06 else 3 if phase=="ready" and not dragging_iron else 2
			var target:=Rect2(r.position+Vector2(-6,-3),Vector2(207,239))
			if asset==1:target=Rect2(r.position+Vector2(-6,33),Vector2(207,220))
			Premium.tool(self,asset,target,Color("ad8275") if phase=="burnt" else Color.WHITE,true)
			if phase=="burnt" and lid>=0.94:Art.food(self,1,Rect2(r.position+Vector2(35,147),Vector2(124,62)),Color.WHITE,true)
			elif phase=="batter" and lid>=0.94:
				var fill:float=Feel.pour_pose(Vector2.ZERO,Vector2.ZERO,equipment_motion.progress(pour_key)).fill
				if fill>0.01:
					var batter_size:=Vector2(124,62)*sqrt(fill)
					var batter_center:=r.position+Vector2(97,178)
					Art.food(self,2,Rect2(batter_center-batter_size/2,batter_size),Color.WHITE,true)
					if fill<0.99:draw_ellipse_ring(batter_center,Vector2(15+37*fill,5+12*fill),Color(1,0.94,0.71,0.7*(1-fill)),2.0)
		else:MotionArt.iron_lid(self,pose)
		var tier:int=game.equipment_tier("cook")
		if tier>0:
			# A fitted controller (and a larger pro face) becomes part of the
			# physical cooking machine rather than a floating upgrade badge.
			var face:=Rect2(r.position+Vector2(42,190),Vector2(109,24))
			if tier>=3:face=Rect2(r.position+Vector2(19,186),Vector2(156,28))
			machine_base(face,phase=="cooking" or phase=="ready")

		if phase in ["ready","burnt"] or (phase=="cooking" and not equipment_motion.active(pour_key) and lid<0.75):
			draw_steam(Vector2(r.position.x+96.5,r.position.y+135),phase,i,float(iron.elapsed)/game.cook_time())
		if equipment_motion.active("clean:"+str(i)):
			var u:=equipment_motion.progress("clean:"+str(i))
			rotated_tool(9,Vector2(r.position.x+45+112*u,r.position.y+139),Vector2(85,44),-0.2)
		if phase=="cooking":
			draw_arc(r.position+Vector2(96,100),31,-PI/2,-PI/2+TAU*clampf(float(iron.elapsed)/game.cook_time(),0,1),32,GREEN,5,true)
		# Actual cooking phase is visible via lid, food, steam and indicator light.
		var light:=r.position+Vector2(96.5,216 if lid<0.06 else 220)
		var lamp:=GREEN if phase=="ready" else Color("ef6048") if phase=="burnt" else GOLD if phase=="cooking" else Color("bda181")
		if not premium_stable:
			draw_circle(light,8,Color("303737"))
			draw_circle(light,5,lamp)
		if phase=="ready" or phase=="burnt":
			var pulse:=0.5+0.5*sin(clock*9.0)
			draw_circle(light,10+5*pulse,Color(lamp,0.16+0.14*pulse))
		hit("iron",i,r)

func draw_ellipse_ring(c:Vector2,radii:Vector2,color:Color,width:float)->void:
	var points:=PackedVector2Array()
	for k in range(25):
		var angle:=float(k)*TAU/24.0
		points.append(c+Vector2(cos(angle),sin(angle))*radii)
	draw_polyline(points,color,width,true)

func draw_steam(c:Vector2,phase:String,index:int,cook_progress:float=1.0)->void:
	var quality:String=game.state.engagement.quality
	var count:=2 if quality=="low" else 3 if quality=="medium" else 5
	for n in range(count):
		var speed:=1.15 if phase=="burnt" else 0.68 if phase=="ready" else lerpf(0.46,0.9,clampf(cook_progress,0,1))
		var u:=fposmod(clock*speed+float(n)/count+0.17*index,1.0)
		var x:=float(n-(count-1)/2.0)*16.0+sin(u*TAU+n)*12.0
		var center:=c+Vector2(x,-26-u*92)
		var dimensions:=Vector2(29+u*13,42+u*24)
		var heat:=clampf(cook_progress,0,1)
		var alpha:=sin(u*PI)*(0.56 if phase=="ready" else 0.72 if phase=="burnt" else lerpf(0.29,0.65,heat))
		var tint:=Color(0.29,0.25,0.22,alpha) if phase=="burnt" else Color(1.0,0.98,0.94,alpha)
		MotionArt.effect(self,2+n%2,Rect2(center-dimensions/2.0,dimensions),tint)

# A progressive cabinet: only paid machines and their working controls are
# drawn. The shelf is independent of the plating and customer hit regions.
## Space-efficient two-column shelf: six independently tappable equipment slots.
func equipment_tiles()->Array:
	var entries:Array=[]
	for entry in [["extra","auto_bins",24],["spread","spread_pump",22],["sauce","sauce_pump",23],["drink","shake_station",17],["sundae","ice_station",18],["pack","pack_station",19]]:
		if game.owned(entry[1]):entries.append(entry)
	var result:Array=[]
	var columns:=mini(2,entries.size())
	var rows:=ceili(float(entries.size())/2.0)
	var cell_h:=166.0
	for i in range(entries.size()):
		var w:float=318.0/columns-4.0
		var r:=Rect2(1451+(i%columns)*(w+8),692-rows*cell_h-5+floori(i/float(columns))*cell_h,w,cell_h-8)
		result.append({"id":entries[i][0],"sprite":entries[i][2],"rect":r})
	return result

func draw_equipment_cabinet()->void:
	var tiles:=equipment_tiles()
	if tiles.is_empty():return
	var top:float=tiles[0].rect.position.y
	var cabinet:=Rect2(1441,top-9,343,702-top)
	draw_style_box(CafeTheme.frame("panel"),cabinet)
	for item in tiles:
		var r:Rect2=item.rect
		var id:String=item.id
		draw_style_box(CafeTheme.frame("wood"),r)
		var special:=id in ["drink","sundae"]
		var area:=Rect2(r.position+Vector2(7,3),Vector2(r.size.x-14,r.size.y-52)) if special else r.grow(-6)
		atlas_sprite(TOPPINGS_B,5,int(item.sprite),area.grow(-4))
		if id in ["extra","spread","sauce"] or (id=="pack" and game.owned("auto_pack")) or (special and game.equipment_tier("shake" if id=="drink" else "ice")>=2):
			machine_light(area.end-Vector2(10,11),machine_flashes.has(id))
		if id in ["extra","spread","sauce"]:hit("refill_station",id,r.grow(-2))
		elif id=="pack":hit("station","pack",r.grow(-2))
		else:
			hit("station",id,area)
			var flavors:Array=game.station_flavors(id)
			var fr:=Rect2(r.position+Vector2(5,r.size.y-49),Vector2(r.size.x-10,44))
			fr=Rect2(r.position+Vector2(15,r.size.y-47),Vector2(r.size.x-30,34))
			style(fr,Color("3f7a45") if not flavors.is_empty() else Color("6d6258"),Color("f3cf85"),12,2)
			if flavors.size()==1:
				var flavor:String=flavors[0]
				ingredient_sprite(flavor,Rect2(fr.position+Vector2(12,-3),Vector2(42,40)))
				txt(str(game.state.stock.get(flavor,0)),Rect2(fr.position+Vector2(60,0),Vector2(fr.size.x-65,fr.size.y)),25)
				hit("station_flavor",flavor,fr)
			elif flavors.size()>1:
				txt(t("Çeşit seç","Flavors")+" "+str(flavors.size()),fr,18)
				hit("station_choose",id,fr)

func draw_station_picker()->void:
	if station_picker.is_empty():return
	var flavors:Array=game.station_flavors(station_picker)
	if flavors.is_empty():station_picker="";return
	# Modal hit layer prevents taps from falling through to food or cash.
	hit("station_picker_close",0,Rect2(0,0,W,H))
	draw_rect(Rect2(0,0,W,H),Color(0.07,0.03,0.01,.32))
	var box:=Rect2(870,360,550,330)
	draw_style_box(CafeTheme.frame("panel"),box)
	txt(t("İçecek seç","Choose drink") if station_picker=="drink" else t("Dondurma seç","Choose ice cream"),Rect2(box.position+Vector2(14,12),Vector2(442,54)),29)
	var close:=Rect2(box.end.x-86,box.position.y+10,73,60)
	classic_button("×",close,Color("c2463f"),39)
	hit("station_picker_close",0,close)
	for i in range(flavors.size()):
		var id:String=flavors[i]
		var fr:=Rect2(box.position+Vector2(16+(i%2)*262,84+floori(i/2.0)*114),Vector2(250,106))
		draw_style_box(CafeTheme.frame("wood" if int(game.state.stock.get(id,0))>0 else "disabled"),fr)
		ingredient_sprite(id,Rect2(fr.position+Vector2(9,5),Vector2(100,96)))
		var name:Dictionary=game.ingredient(id)
		var name_text:String=t(str(name.name),str(name.en))
		var fs:=21
		while fs>14 and get_theme_default_font().get_string_size(name_text,HORIZONTAL_ALIGNMENT_LEFT,-1,fs).x>132:fs-=1
		txt(name_text,Rect2(fr.position+Vector2(112,12),Vector2(130,38)),fs)
		txt(str(game.state.stock.get(id,0)),Rect2(fr.position+Vector2(112,50),Vector2(130,44)),28)
		hit("station_flavor",id,fr)

func ingredient_rect(index: int) -> Rect2:
	if endgame_layout():return Rect2(636.0+float(index%4)*132.0,391.0+floorf(float(index)/4.0)*116.0,130,112)
	return Rect2(650.0+float(index%4)*155.0,390.0+floorf(float(index)/4.0)*118.0,150,114)

# Stock is the model's actual count, not a timer, label, or decorative bar.
# A partially filled tray exposes the same recessed metal surface.
static func stock_fill_rect(interior:Rect2,stock:int,capacity:int)->Rect2:
	var fraction:=clampf(float(stock)/maxi(1,capacity),0,1)
	return Rect2(interior.position,Vector2(interior.size.x*fraction,interior.size.y))

static func stock_grade(stock:int,capacity:int)->int:
	return StockArt.grade(stock,capacity)

static func stock_piece_centers(interior:Rect2,stock:int,capacity:int)->Array[Vector2]:
	var candidates:Array[Vector2]=[]
	for y in range(5):
		for x in range(6):
			var uv:=Vector2((x+0.5)/6.0,(y+0.5)/5.0)
			uv+=Vector2(sin(x*13.0+y*7.0)*0.025,cos(x*5.0+y*11.0)*0.025)
			candidates.append(interior.position+interior.size*uv)
	var center:=interior.get_center()
	candidates.sort_custom(func(a,b):return a.distance_squared_to(center)<b.distance_squared_to(center))
	var result:Array[Vector2]=[]
	for i in range(stock_grade(stock,capacity)*6):result.append(candidates[i])
	result.sort_custom(func(a,b):return a.y<b.y)
	return result

func draw_stock_tray(item:Dictionary,r:Rect2,stock:int,capacity:int)->void:
	var id:String=item.id
	var level:=stock_grade(stock,capacity)
	# Render the actual full-to-empty art as a single matching physical tray.
	if StockArt.draw(self,id,r,level):return
	# Later unlocks share the same pan and five real levels. Their own distinct
	# ingredient art is layered front-to-back, rather than swapped for icons.
	StockArt.draw(self,"",r,0)
	var well:=Rect2(r.position+r.size*Vector2(0.075,0.12),r.size*Vector2(0.85,0.69))
	if item.group in ["fruit","extra"]:
		var diameter:=minf(well.size.x/5.2,well.size.y/3.4)
		var centers:=organic_stock_centers(well,level,id)
		for k in range(centers.size()):
			var c:Vector2=centers[k]
			var angle:=sin(k*4.13+id.hash()%31)*0.9
			draw_contact_shadow(c+Vector2(0,diameter*0.12),Vector2(diameter*0.40,3),0.32)
			draw_projected_piece(id,c,diameter,angle,0.85)
	else:
		var extent:=Vector2(well.size.x*lerpf(0.52,1.0,float(level)/5.0),well.size.y*lerpf(0.22,0.93,float(level)/5.0))
		var center:=Vector2(well.get_center().x,well.end.y-extent.y*0.5-2)
		draw_full_spread(center,minf(extent.x/2.05,extent.y/1.39),1.0,Color.html(item.color),id)

static func organic_stock_centers(well:Rect2,level:int,id:String)->Array[Vector2]:
	var random:=RandomNumberGenerator.new()
	random.seed=absi(id.hash())
	var points:Array[Vector2]=[]
	var n:=clampi(level,0,5)*6
	# Seeded, overlapping food pieces keep their positions as the stock
	# declines. The front of the pan remains occupied until the last portion.
	for k in range(n):
		var band:=floori(float(k)/6.0)
		var x:float=(float(k%6)+0.5)/6.0+random.randf_range(-0.035,0.035)
		var y:float=0.87-float(band)*0.17+random.randf_range(-0.065,0.065)
		points.append(well.position+well.size*Vector2(clampf(x,0.10,0.90),clampf(y,0.10,0.90)))
	points.sort_custom(func(a,b):return a.y<b.y)
	return points

func draw_projected_piece(id:String,c:Vector2,d:float,angle:float,aspect:float,tint:Color=Color.WHITE)->void:
	draw_set_transform_matrix(field_transform()*Transform2D(angle,Vector2(1,aspect),0,c))
	draw_piece(id,Vector2.ZERO,d,tint)
	draw_set_transform_matrix(field_transform())

## Lowest-stocked unlocked fruit on the counter that can go on the board now.
func suggested_fruit()->String:
	if game==null or game.owned("auto_fruit") or not game.board_id().is_empty():return ""
	var best:="";var best_stock:=1<<30
	for item in counter_slots():
		if item.is_empty() or str(item.get("group",""))!="fruit" or not game.unlocked(item):continue
		var id:String=item.id
		if not game.can_begin_fruit(id):continue
		var stock:=int(game.state.stock.get(id,0))
		if stock<best_stock:best=id;best_stock=stock
	return best

func counter_slots()->Array:
	var slots:Array=[{},{},{},{},{},{},{},{}]
	var canonical:=["strawberry","banana","kiwi","blueberry","milk_choc","white_choc","hazelnut","sprinkles"]
	var other:Array=[]
	for item in visible_ingredients():
		var pos:=canonical.find(item.id)
		if pos>=0:slots[pos]=item
		else:other.append(item)
	for item in other:
		for i in range(slots.size()):
			if slots[i].is_empty():slots[i]=item;break
	return slots

func draw_ingredients() -> void:
	var items:=counter_slots()
	for i in range(items.size()):
		var r:=ingredient_rect(i)
		var item:Dictionary=items[i]
		if item.is_empty():
			StockArt.draw(self,"",r,0)
			continue
		var id:String=item.id
		var stock:int=int(game.state.stock.get(id,0))
		draw_stock_tray(item,r,stock,game.stock_cap())
		if game.unlocked(item):hit("ingredient",id,r)

func plate_diameter(i:int)->float:
	return FoodLook.FOOD_DIAMETER*(1.95 if i==0 else 1.22)

func plate_rect(i:int) -> Rect2:
	if endgame_layout():return Rect2(610,631,500,252) if i==0 else Rect2(1120,716,290,146)
	return Rect2(621,631,580,252) if i==0 else Rect2(1240,587,290,146)

func draw_plate_food(plate:Dictionary,center:Vector2,diameter:float,tint:Color=Color.WHITE,plate_index:int=-1) -> void:
	if not plate.get("base",false):return
	if plate_index>=0 and equipment_motion.active("special:"+str(plate_index)):
		var u:=equipment_motion.progress("special:"+str(plate_index))
		var from:Vector2=equipment_motion.payload("special:"+str(plate_index)).get("from",center)
		center=Motion.arc(from,center,u,32.0)
		diameter*=lerpf(0.38,1.0,Motion.tween_curve(u))
	var target:=Rect2(center-Vector2.ONE*diameter/2.0,Vector2.ONE*diameter)
	if plate.get("packed",false):
		var channel:="pack:"+str(plate_index)
		if plate_index>=0 and equipment_motion.active(channel):
			var p:=equipment_motion.progress(channel)
			var from:Vector2=equipment_motion.payload(channel).get("station",center)
			var travel_:float=Motion.tween_curve((p-0.72)/0.28)
			var position_:=Motion.arc(from-Vector2(0,24) if from!=center else from,center,travel_,20)
			draw_packing(plate,position_,diameter*lerpf(0.79,1.0,travel_) if from!=center else diameter,clampf(p/0.75,0.0,1.0) if from!=center else p,tint)
		else:draw_branded_box(target,tint)
	elif plate.get("kind","waffle")=="drink":
		var cup:=Rect2(center-Vector2.ONE*diameter*0.29,Vector2.ONE*diameter*0.58)
		ingredient_sprite(str(plate.items[0]) if not plate.items.is_empty() else "vanilla_shake",cup,tint)
	elif plate.get("kind","waffle")=="sundae":
		var ice:Array=plate.items.filter(func(id):return game.ingredient(id).get("group","")=="ice")
		var cup:=Rect2(center-Vector2.ONE*diameter*0.29,Vector2.ONE*diameter*0.58)
		ingredient_sprite(str(ice[0]) if not ice.is_empty() else "vanilla_ice",cup,tint)
		for j in range(plate.items.size()):
			var id:String=plate.items[j]
			if not id in ice:draw_piece(id,center+Vector2((j-1)*diameter*0.12,-diameter*0.15),diameter*0.16,tint)
	else:
		draw_contact_shadow(center+Vector2(0,diameter*0.27),Vector2(diameter*0.48,diameter*0.12),0.30*tint.a)
		draw_whole_waffle(plate,center,diameter,tint,plate_index)

func draw_whole_waffle(plate:Dictionary,c:Vector2,d:float,tint:Color,plate_index:int=-1)->void:
	# Plate and waffle are separate layers; recipe toppings stay dynamic.
	Premium.tool(self,7,FoodLook.waffle_rect(c,d),tint,true)
	draw_waffle_base(c,d,tint)
	draw_toppings(plate.items,c,d*FoodLook.SURFACE_FRACTION,d/160.0,tint.a,plate_index,plate.get("sauce_paths",{}))

func draw_waffle_base(center:Vector2,d:float,tint:Color=Color.WHITE)->void:
	var extent:=Vector2(d*1.01,d*0.755)
	draw_texture_rect(WAFFLE_BASE,Rect2(center-extent/2.0-Vector2(0,d*0.035),extent),false,tint)

func draw_folding(plate:Dictionary,c:Vector2,d:float,p:float,tint:Color)->void:
	# Preserve the existing finish/serve state, but the paper wraps underneath
	# an intact round waffle; never split, hinge or hide any of its toppings.
	var u:=Motion.tween_curve(p)
	var paper:=Rect2(c+Vector2(-d*0.46,-d*0.27+(1-u)*d*0.24),Vector2(d*0.92,d*0.65))
	style(paper,Color(0.99,0.91,0.76,tint.a*u),Color(0.73,0.55,0.34,tint.a*u),8,2)
	draw_whole_waffle(plate,c,d,tint)
	if p<0.97:draw_ellipse_ring(c,Vector2(d*0.51,d*0.38),Color(1,0.86,0.42,0.7*sin(p*PI)*tint.a),3.0)


func draw_branded_box(target:Rect2,tint:Color)->void:
	MotionArt.tool(self,10,target,tint)
	Art.fit_region(self,Brand.logo(str(game.state.language)),Rect2(Vector2.ZERO,Brand.logo(str(game.state.language)).get_size()),Rect2(target.get_center()-target.size*0.18,target.size*0.36),tint)

func draw_packing(plate:Dictionary,center:Vector2,diameter:float,p:float,tint:Color)->void:
	if p>=0.94:
		draw_branded_box(Rect2(center-Vector2.ONE*diameter/2.0,Vector2.ONE*diameter),tint)
		return
	var scale_:=diameter/141.0
	var box_center:=center+Vector2(0,12)*scale_
	var base:=Rect2(box_center-Vector2(66,27)*scale_,Vector2(132,72)*scale_)
	Art.fit_region(self,Art.WAFFLE_STATES,MotionArt.BOX_BASE,base,tint,true)
	# The decorated waffle settles into the box before the lid folds around its hinge.
	var food_c:=box_center-Vector2(0,14*(1-Motion.tween_curve(p/0.30)))*scale_
	draw_waffle_base(food_c,94.0*scale_,tint)
	draw_toppings(plate.items,food_c,36*scale_,0.58*scale_,tint.a,-1,plate.get("sauce_paths",{}))
	var closing:=Motion.tween_curve((p-0.42)/0.53)
	var extension:=-cos(closing*PI)*65.0*scale_
	if extension<0:
		Art.fit_region(self,Art.WAFFLE_STATES,MotionArt.BOX_LID,Rect2(base.position.x,base.position.y+extension,base.size.x,maxf(3.0,-extension)),tint,true)
	else:
		# The lid swings forward; use the closed box face as it reaches the front.
		MotionArt.tool(self,10,Rect2(base.position.x,base.position.y,base.size.x,maxf(3.0,extension)),tint,true)

func draw_plates() -> void:
	for i in range(game.state.plates.size()):
		var r:=plate_rect(i)
		var plate:Dictionary=game.state.plates[i]
		var c:=r.get_center()
		if i==0:
			draw_contact_shadow(c+Vector2(0,95),Vector2(232,24),0.35)
			# Draw the reference serving board and plate rim as one isolated
			# silhouette. The source food is fully obscured by an opaque
			# empty plate every frame, including drag/transfer states.
			var board:=Rect2(c-Vector2(258,119),Vector2(516,236))
			reference_piece(Rect2(523,625,510,229),board,[Vector2(524,817),Vector2(542,751),Vector2(560,683),Vector2(580,664),Vector2(610,659),Vector2(646,643),Vector2(707,631),Vector2(766,628),Vector2(829,632),Vector2(894,645),Vector2(927,658),Vector2(982,658),Vector2(1000,672),Vector2(1018,736),Vector2(1031,815),Vector2(1027,839),Vector2(1009,851),Vector2(543,850),Vector2(528,839)])
			var live_waffle:bool=plate.base and not plate.get("packed",false) and plate.get("kind","waffle")=="waffle" and not gesture_dragging("plate",i,18.0) and not (flight_motion.has_plate(i,"base") and plate.items.is_empty()) and not flight_motion.has_plate(i,"return_plate")
			if not live_waffle:Premium.tool(self,7,Rect2(c-Vector2(216,126),Vector2(432,252)),Color.WHITE,true)
		# The paid transfer upgrade adds a physical roller support beneath each plate.
		if game.owned("tray_auto") and i!=0:
			var rail:=Rect2(c-Vector2(132,61),Vector2(264,135))
			machine_base(rail,machine_flashes.has("tray:"+str(i)))
			for n in range(6):
				var x:=rail.position.x+15+n*47
				style(Rect2(x,rail.position.y+5,9,rail.size.y-10),Color("7d9993"),Color("c0ccbb"),3,1)
		# Real plate sprite with an unobtrusive, physical selection rim.
		draw_contact_shadow(c+Vector2(0,48),Vector2(110,25),0.24)
		if i!=0 and (not plate.base or (plate.base and (plate.get("packed",false) or plate.get("kind","waffle")!="waffle"))):Premium.tool(self,7,Rect2(c-Vector2(216,116),Vector2(432,232)) if i==0 else Rect2(c-Vector2(137,77),Vector2(274,154)),Color.WHITE,true)
		if selected_plate==i and i!=0 and (plate.base or plate.get("placed",false)):
			var ellipse:=PackedVector2Array()
			for k in range(65):
				var angle:=TAU*float(k)/64.0
				ellipse.append(c+Vector2(cos(angle)*(201 if i==0 else 128),sin(angle)*(111 if i==0 else 75)))
			for glow in [15.0,9.0,5.0]:draw_polyline(ellipse,Color(1.0,0.8,0.18,0.13 if glow>5 else 0.85),glow,true)
			draw_polyline(ellipse,Color("fff6c7"),3,true)
		var dragging:bool=gesture_dragging("plate",i,18.0)
		var transferring:bool=flight_motion.has_plate(i,"base") and plate.items.is_empty()
		var returning:=flight_motion.has_plate(i,"return_plate")
		var station_pack:bool=packing_station_active(i)
		if not dragging and not transferring and not returning and not station_pack:draw_plate_food(plate,c,plate_diameter(i),Color.WHITE,i)
		hit("plate",i,r)

func draw_toppings(items:Array,center:Vector2,rad:float,marker_scale:float=1.0,alpha:float=1.0,plate_index:int=-1,paths:Dictionary={}) -> void:
	# Each real ingredient is rendered independently for ALL recipes, including
	# customer previews, drag/serve flights, finished and boxed waffles.
	var surface:=center-Vector2(0,rad*0.15)
	var spreads:Array[String]=[]
	var sauces:Array[String]=[]
	var fruits:Array[String]=[]
	var extras:Array[String]=[]
	for value in items:
		var id:=str(value)
		match str(game.ingredient(id).get("group","")):
			"spread":spreads.append(id)
			"sauce":sauces.append(id)
			"fruit":fruits.append(id)
			"extra","ice":extras.append(id)
	for j in range(spreads.size()):
		var id:=spreads[j]
		var color:=Color(Color.html(game.ingredient(id).color),alpha)
		var u:=topping_progress(plate_index,id)
		var coverage:=Motion.tween_curve((u-0.10)/0.82)
		if coverage<=0.001:continue
		if j==0:draw_full_spread(surface,rad,coverage,color,id)
		else:
			# Additional spreads remain visible as broad contrasting ribbons.
			draw_drizzle(surface,rad,marker_scale,color,coverage,j,1.5)
		var path:Array=paths.get(id,[])
		if path.size()>=2 and j>0:draw_sauce_path(path,center,rad*FoodLook.SAUCE_FRACTION/FoodLook.SURFACE_FRACTION,marker_scale,color)
	for j in range(sauces.size()):
		var id:=sauces[j]
		var color:=Color(Color.html(game.ingredient(id).color),alpha)
		var u:=topping_progress(plate_index,id)
		var path:Array=paths.get(id,[])
		if j==0 and spreads.is_empty():draw_full_spread(surface,rad,Motion.tween_curve((u-0.10)/0.82),color,id)
		elif id=="caramel":draw_full_spread(surface,rad,Motion.tween_curve((u-0.10)/0.82),Color(color,alpha*0.68),id)
		if path.size()>=2 and (j>0 or not spreads.is_empty()) and id!="caramel":draw_sauce_path(path,center,rad*FoodLook.SAUCE_FRACTION/FoodLook.SURFACE_FRACTION,marker_scale,color)
		elif (j>0 or not spreads.is_empty()) and id!="caramel":draw_drizzle(surface,rad,marker_scale,color,Motion.tween_curve((u-0.10)/0.82),j,2.0 if id=="caramel" else 1.0)
	# Draw small extras underneath fruit so entire distinct slices stay legible.
	for j in range(extras.size()):
		var id:=extras[j]
		var u:=topping_progress(plate_index,id)
		for k in range(11):
			var pos:=FoodLook.surface_sample(k,11,float(j)*1.7,0.88)
			var arrive:=clampf((u-0.20-float(k)*0.018)/0.55,0,1)
			if arrive<=0:continue
			var c:=surface+pos*rad-Vector2(0,(1-Motion.tween_curve(arrive))*32*marker_scale)
			var d:=rad*0.20
			var target:=Rect2(c-Vector2.ONE*d/2,Vector2.ONE*d)
			if not Premium.icon(self,id,target,Color(1,1,1,alpha)):ingredient_sprite(id,target,Color(1,1,1,alpha))
	# Interleave slots: no fruit type is confined to one half of the waffle.
	var total:=FoodLook.fruit_slot_count(fruits.size())
	for k in range(total):
		var id:=fruits[k%fruits.size()]
		var u:=topping_progress(plate_index,id)
		var arrive:=clampf((u-0.18-float(k%7)*0.035)/0.54,0,1)
		if arrive<=0:continue
		var pos:=FoodLook.surface_sample(k,total,0.22,0.82)
		var landing:=surface+pos*rad
		var d:=rad*clampf(0.79-sqrt(float(total))*0.05,0.38,0.64)
		if id=="blueberry":d*=0.62
		var c:=landing-Vector2(0,(1-Motion.tween_curve(arrive))*36*marker_scale)
		if marker_scale>=0.7:draw_contact_shadow(landing+Vector2(0,d*0.19),Vector2(d*0.38,d*0.15),0.25*alpha*arrive)
		draw_projected_piece(id,c,d,0.19*sin(k*1.7),0.91,Color(1,1,1,alpha))

func topping_progress(plate_index:int,id:String)->float:
	return equipment_motion.progress("topping:"+str(plate_index)+":"+id) if plate_index>=0 else 1.0

func draw_full_spread(center:Vector2,rad:float,u:float,color:Color,id:String)->void:
	# Genuine isolated glossy surface, not a baked recipe. It grows from the
	# center while the spatula moves and leaves the entire golden crust intact.
	var radius:=rad*sqrt(u)
	var dims:=Vector2(radius*2.05,radius*1.39)
	var texture:Texture2D=CHOCOLATE_SPREAD if id in ["milk_choc","dark_choc","chocolate_sauce"] else CREAM_SPREAD
	var tint:=Color(1,1,1,color.a)
	if id=="dark_choc":tint=Color(0.60,0.59,0.57,color.a)
	elif not id in ["milk_choc","white_choc","chocolate_sauce"]:tint=Color(color.lightened(0.22),color.a)
	draw_texture_rect(texture,Rect2(center-dims/2.0,dims),false,tint)


func draw_drizzle(center:Vector2,rad:float,marker_scale:float,color:Color,u:float,index:int,width_scale:float=1.0)->void:
	if u<=0.01:return
	var points:Array=[]
	var count:=clampi(ceili(u*31),2,31)
	for k in range(count):
		var x:float=lerpf(-0.91,0.91,float(k)/30.0)
		var y:float=sin(float(k)*0.40+float(index)*1.35)*sqrt(maxf(0.0,0.92-x*x))*0.88
		points.append([x,y])
	draw_sauce_path(points,center,rad,marker_scale*width_scale,color)


func draw_sauce_path(path:Array,center:Vector2,rad:float,marker_scale:float,color:Color)->void:
	if path.is_empty():return
	var pts:=PackedVector2Array()
	for pt in path:pts.append(center+Vector2(float(pt[0]),float(pt[1])*FoodLook.SAUCE_ASPECT)*rad)
	# Round caps and joins prevent sharp miter spikes on a zig-zag or touch path.
	for layer in range(3):
		var width:float=[14.0,10.5,2.2][layer]*marker_scale
		var tone:Color=[color.darkened(0.30),color,color.lightened(0.34)][layer]
		var shift:=Vector2(0,-1.8*marker_scale) if layer==2 else Vector2.ZERO
		for j in range(pts.size()):
			var point:=pts[j]+shift
			if j>0:draw_line(pts[j-1]+shift,point,tone,width,true)
			draw_circle(point,width*0.5,tone,true)


func draw_footer() -> void:
	if toast_time<=0.0:return
	badge(toast,Rect2(40,857,W-80,36),Color("337b48") if toast_ok else Color("913e32"),22)

func packing_station_active(i:int)->bool:
	var key:="pack:"+str(i)
	return i>=0 and i<game.state.plates.size() and game.state.plates[i].get("packed",false) and equipment_motion.active(key) and Vector2(equipment_motion.payload(key).get("station",plate_rect(i).get_center()))!=plate_rect(i).get_center()

func draw_feedback_effects() -> void:
	# Render station-bound box on top of the physical supply pile, not underneath it.
	for i in range(game.state.plates.size()):
		if packing_station_active(i) and not gesture_dragging("plate",i,18.0):
			draw_plate_food(game.state.plates[i],plate_rect(i).get_center(),plate_diameter(i),Color.WHITE,i)
	for i in range(game.state.irons.size()):
		var key:="pour:"+str(i)
		if equipment_motion.active(key):
			var u:=equipment_motion.progress(key)
			var data:=equipment_motion.payload(key)
			var from:Vector2=data.get("from",Vector2(122,520))
			var target:=Vector2(321+i*197,540)
			var pose:=Feel.pour_pose(from,target,u)
			var pos:Vector2=pose.center
			var tilt:float=pose.tilt
			if float(pose.front)>float(pose.tail):
				draw_batter_stream(pose.lip,target,u,pose)
			rotated_tool(0,pos+Vector2(22,-18),Vector2(118,118),tilt)
			if game.state.engagement.quality=="high":
				rotated_tool(11,pos+Vector2(63,-47),Vector2(62,51),tilt)
	for key in equipment_motion.tracks:
		if not str(key).begins_with("topping:"):continue
		var data:=equipment_motion.payload(key)
		var id:=str(data.get("id",""))
		var item:Dictionary=game.ingredient(id)
		if item.is_empty():continue
		var i:=int(data.get("plate",-1))
		if i<0 or i>=game.state.plates.size() or not game.state.plates[i].base or not id in game.state.plates[i].items:continue
		var p:=equipment_motion.progress(key)
		var c:=plate_rect(i).get_center()
		if item.group in ["spread","sauce"] and p<0.92:
			var radius:=plate_diameter(i)*FoodLook.SURFACE_FRACTION
			var x:=lerpf(-0.72,0.72,Motion.tween_curve((p-0.1)/0.82))*radius
			var onto:=c+Vector2(x,sin(p*16)*radius*0.28)
			if data.get("pump",false):
				var from:Vector2=data.get("from",onto+Vector2(0,-90))
				var nozzle:=Motion.arc(from,onto+Vector2(0,-48),clampf(p/0.35,0,1),25)
				MotionArt.effect(self,1,Rect2(nozzle-Vector2(19,57),Vector2(38,69)))
				if p>0.22:draw_line(nozzle+Vector2(0,12),onto,Color.html(item.color),7,true)
			elif item.group=="sauce":
				MotionArt.effect(self,1,Rect2(onto+Vector2(-24,-101),Vector2(48,87)))
				draw_line(onto+Vector2(0,-15),onto,Color.html(item.color),5,true)
			else:
				rotated_tool(9,onto+Vector2(32,-13),Vector2(104,58),-0.28)
		elif p<0.32:
			var source:Vector2=data.get("from",c+Vector2(0,-90))
			draw_portion(id,Motion.arc(source,c,clampf(p/0.32,0.0,1.0),44),27)
	if sparkle_time>0.0:
		var age:=0.7-sparkle_time
		for i in range(3 if game.state.engagement.quality=="low" else 9):
			var p:=sparkle_position+Vector2(cos(i*TAU/7.0)*age*110.0,-age*120.0+sin(i*TAU/7.0)*age*60.0)
			draw_circle(p,6.0+2.0*sin(age*11+i),Color(1.0,0.81,0.35,sparkle_time/0.7))

func draw_batter_stream(from:Vector2,to:Vector2,u:float,pose:Dictionary={}) -> void:
	if pose.is_empty():pose=Feel.pour_pose(from,to,u)
	var points:=PackedVector2Array()
	var count:=8 if game.state.engagement.quality=="low" else 15
	for k in range(count+1):
		var f:=lerpf(float(pose.tail),float(pose.front),float(k)/count)
		points.append(Feel.stream_point(from,to,f,clock))
	var width:=maxf(2.5,15.0*float(pose.width))
	draw_polyline(points,Color("cc9e57"),width+3,true)
	draw_polyline(points,Color("f7d99b"),width,true)
	draw_polyline(points,Color("fff0c7"),maxf(2.0,width*0.24),true)
	if float(pose.front)>0.98 and float(pose.tail)<0.96:
		for n in range(3 if game.state.engagement.quality!="low" else 1):
			var q:=fposmod(u*6+n*0.32,1)
			draw_circle(to+Vector2((n-1)*q*23,-sin(q*PI)*8),2.5*(1-q)+1,Color("f8da9e"))

func draw_contact_shadow(center:Vector2,radii:Vector2,opacity:float)->void:
	if radii.x<=0 or radii.y<=0 or opacity<=0:return
	var shift:Vector2=atmosphere_profile.get("shadow_shift",Vector2(3,3))
	var outer:=radii*1.28
	draw_texture_rect(contact_texture,Rect2(center+shift-outer,outer*2.0),false,Color(1,1,1,clampf(opacity,0,1)))
	if game.state.engagement.quality!="low" and radii.x>30:
		var core:=radii*Vector2(0.85,0.70)
		draw_texture_rect(contact_texture,Rect2(center-core,core*2.0),false,Color(1,1,1,clampf(opacity*0.45,0,1)))

func draw_motion() -> void:
	for key in flight_motion.flights:
		var f:Dictionary=flight_motion.flights[key]
		var p:=Flight.pose(f)
		var c:Vector2=p.position
		var scale_:float=p.scale
		var tint:=Color(1,1,1,float(p.alpha))
		if f.kind in ["base","return_plate"] or f.kind=="serve" and c.y>380:
			draw_contact_shadow(p.shadow,Vector2(52,13)*scale_,0.16)
		match str(f.kind):
			"serve","return_plate":draw_plate_food(f.payload,c,160.0*scale_,tint)
			"base","return_iron":draw_waffle_base(c,140.0*scale_,tint)
			"return_ingredient":draw_portion(str(f.payload.id),c,42*scale_)
			"fruit_transfer":draw_cut_fruit(str(f.payload.id),c,37*scale_,game.slice_goal())
			"return_raw":draw_whole_fruit(str(f.payload.id),c,68*scale_)
			"return_bowl":draw_ladle(c)
			"plate_pickup":Art.prop(self,4,Rect2(c-Vector2(86,50),Vector2(172,100)),tint)
			"payment":
				for i in range(3):draw_coin(c+Vector2((i-1)*20,0),12)
				badge("+"+str(f.payload.amount)+" G",Rect2(c-Vector2(70,49),Vector2(140,30)),Color("4d8244"),19)

func draw_coin(c:Vector2,r:float)->void:
	draw_circle(c,r,Color("f9c64b"))
	draw_arc(c,r-2,0,TAU,24,Color("9c6326"),2,true)
	draw_arc(c,r-5,0,TAU,20,Color("ffe59b"),1.5,true)
	txt("G",Rect2(c-Vector2(r,r),Vector2.ONE*r*2),int(r*1.25),Color("8c5924"))

func begin_motion(kind:String,payload:Dictionary,from:Vector2,to:Vector2,duration:float=0.32) -> void:
	motion_kind=kind;motion_payload=payload.duplicate(true);motion_from=from;motion_to=to
	motion_duration=duration;motion_left=duration
	last_flight_key=flight_motion.start(kind,payload,from,to,duration)

func cancel_plate_flight(i:int)->void:
	flight_motion.cancel_plate(i)
	if last_flight_key=="plate:"+str(i):motion_left=0.0

func draw_drag() -> void:
	if pointer==-2 or travel<14.0:return
	var kind:String=origin.get("kind","")
	var target:=assisted_target(origin,last_pos)
	var status:=drop_status(origin,target)
	if status!="none":
		var color:=Color("91f1a7") if status=="valid" else Color("ffbc66") if status=="wrong" else Color("ff8281")
		var r:Rect2=target.rect
		# Corner brackets leave the order picture, product and timers unobstructed.
		for k in range(4):
			var sx:=1.0 if k%2==0 else -1.0
			var sy:=1.0 if k<2 else -1.0
			var c_:=Vector2(r.position.x+7 if sx>0 else r.end.x-7,r.position.y+7 if sy>0 else r.end.y-7)
			draw_line(c_,c_+Vector2(19*sx,0),color,4,true)
			draw_line(c_,c_+Vector2(0,19*sy),color,4,true)
	if kind=="plate" and target.get("kind","")=="order" and status=="wrong":
		var offer:Dictionary=game.delivery_offer(int(target.id),int(origin.id))
		badge(t("İndirim","Discount")+" %"+str(offer.get("discount",0)),Rect2(target.rect.get_center().x-75,322,150,35),Color("b36e2b"),20)
	var c:=drag_display+Vector2(0,-35)
	if kind=="plate" and drag_plate.get("base",false):
		draw_contact_shadow(drag_display+Vector2(0,10),Vector2(62,18),0.26)
		draw_plate_food(drag_plate,c,174,Color(1,1,1,0.98))
	elif kind=="iron" and int(origin.id)<game.state.irons.size() and game.state.irons[int(origin.id)].phase=="ready":
		draw_contact_shadow(drag_display+Vector2(0,10),Vector2(54,16),0.22)
		draw_waffle_base(c,150.0)
	elif kind=="ingredient":
		if target.get("kind","")=="cut_board" and game.ingredient(str(origin.id)).group=="fruit":draw_whole_fruit(str(origin.id),c,69)
		else:draw_portion(str(origin.id),c,43)
	elif kind=="prep":
		if game.ingredient(str(origin.id)).get("group","")=="fruit":draw_whole_fruit(str(origin.id),c,69)
		else:ingredient_sprite(str(origin.id),Rect2(c-Vector2(35,35),Vector2(70,70)))
	elif kind=="plate_stack":Art.prop(self,4,Rect2(c-Vector2(65,40),Vector2(130,80)))
	elif kind=="cut_board" and game.fruit_ready() and not cut_gesture:draw_cut_fruit(game.board_id(),c,37,game.slice_goal())
	if cut_gesture:
		rotated_tool(3,drag_display+Vector2(33,-22),Vector2(120,73),clampf(cut_axis.angle()*0.32-0.1,-0.3,0.6))
	elif kind=="cash_coins":
		for i in range(3):draw_coin(c+Vector2(i*17-17,0),13)
	elif kind=="station" and origin.id in ["drink","sundae"]:
		ingredient_sprite("vanilla_shake" if origin.id=="drink" else "vanilla_ice",Rect2(c-Vector2(48,48),Vector2(96,96)))
	elif kind=="station_flavor":
		ingredient_sprite(str(origin.id),Rect2(c-Vector2(45,45),Vector2(90,90)))
	if kind=="ingredient" and sauce_plate>=0 and not sauce_trace.is_empty():
		var plate:Dictionary=game.state.plates[sauce_plate]
		var ingredient_id:=str(origin.id)
		if plate.base and not plate.get("packed",false) and not ingredient_id in plate.items and not resource_busy("plate:"+str(sauce_plate)):
			var sauce_color:=Color.html(game.ingredient(ingredient_id).color)
			var d:=plate_diameter(sauce_plate)
			var progress_:=clampf(float(sauce_trace.size())/20.0,0.045,0.92)
			draw_full_spread(plate_rect(sauce_plate).get_center()-Vector2(0,d*FoodLook.SURFACE_FRACTION*0.15),d*FoodLook.SURFACE_FRACTION,progress_,sauce_color,ingredient_id)
			var last: Array=sauce_trace[-1]
			var contact:=FoodLook.sauce_contact(plate_rect(sauce_plate).get_center(),Vector2(float(last[0]),float(last[1])))*(1.0)
			contact=plate_rect(sauce_plate).get_center()+(contact-plate_rect(sauce_plate).get_center())*plate_diameter(sauce_plate)/FoodLook.FOOD_DIAMETER
			if last_pos.distance_to(contact)<15:
				draw_circle(contact,4.8,sauce_color.lightened(0.08))
	elif kind=="bowl" and drag_display.distance_to(Feel.BOWL_CENTER)>100:draw_ladle(c)

func relevant_drop(source:Dictionary,target:Dictionary)->bool:
	if source.is_empty() or target.is_empty():return false
	match str(source.kind):
		"bowl":return target.kind=="iron"
		"iron":return target.kind=="plate" or (target.kind=="iron" and source.id==target.id)
		"ingredient":return target.kind in ["plate","cut_board"]
		"prep":return target.kind in ["cut_board","melter"]
		"plate_stack":return target.kind=="plate"
		"cut_board":return target.kind in ["cut_board","ingredient","prep"]
		"plate":return target.kind in ["order","discard_plate","fold","help_actor"] or (target.kind=="station" and target.id=="pack")
		"knife":return target.kind in ["knife","cut_board"]
		"cash_coins":return target.kind=="cash"
		"station":return target.kind=="plate" and source.id in ["drink","sundae"]
		"station_flavor":return target.kind=="plate"
	return false

func drop_status(source:Dictionary,target:Dictionary)->String:
	if not relevant_drop(source,target):return "none"
	if not game.active():return "blocked"
	if resource_busy(resource_key(target)):return "blocked"
	match str(source.kind):
		"bowl":
			var i:=int(target.id)
			return "valid" if i>=0 and i<game.state.irons.size() and game.state.batter>0 and game.state.irons[i].phase=="empty" else "blocked"
		"iron":
			var i:=int(source.id);var p:=int(target.id)
			if target.kind=="iron":return "valid" if game.state.irons[i].phase=="batter" else "blocked"
			return "valid" if i>=0 and i<game.state.irons.size() and p>=0 and p<game.state.plates.size() and game.state.irons[i].phase=="ready" and not game.state.plates[p].base else "blocked"
		"ingredient":
			var id:=str(source.id)
			var item:Dictionary=game.ingredient(id)
			if item.is_empty():return "blocked"
			var group:String=item.group
			if target.kind=="cut_board":return "valid" if game.can_begin_fruit(id) else "blocked"
			var i:=int(target.id)
			if i<0 or i>=game.state.plates.size():return "blocked"
			var p:Dictionary=game.state.plates[i]
			return "valid" if game.topping_block_reason(id,i).is_empty() else "blocked"
		"prep":return "valid" if (game.can_melt(str(source.id)) if target.kind=="melter" else game.can_begin_fruit(str(source.id))) else "blocked"
		"plate_stack":return "valid" if not game.state.plates[int(target.id)].base and not game.state.plates[int(target.id)].get("placed",false) else "blocked"
		"cut_board":
			if target.kind=="cut_board":return "valid" if not game.board_id().is_empty() and not game.fruit_ready() else "blocked"
			return "valid" if game.can_transfer_fruit(str(target.id)) else "blocked"
		"knife":return "valid" if cut_gesture else "blocked"
		"cash_coins":return "valid" if game.state.cash_due>0 else "blocked"
		"station","station_flavor":
			if int(target.id)>=game.state.plates.size():return "blocked"
			var plate:Dictionary=game.state.plates[int(target.id)]
			return "valid" if not plate.base or source.kind=="station_flavor" and game.ingredient(str(source.id)).group=="ice" and plate.get("kind","")=="waffle" else "blocked"
		"plate":
			var i:=int(source.id)
			if target.kind in ["discard_plate","help_actor"]:return "valid" if game.state.plates[i].base else "blocked"
			if target.kind=="station":return "valid" if game.can_pack_plate(i) else "blocked"
			if target.kind=="fold":return "valid" if game.can_fold_plate(i) else "blocked"
			var offer:Dictionary=game.delivery_offer(int(target.id),i)
			return str(offer.status)
	return "none"

func can_preview_drop(source:Dictionary,target:Dictionary)->bool:
	return drop_status(source,target)=="valid"

func assisted_target(source:Dictionary,position:Vector2)->Dictionary:
	var exact:=zone_at(position)
	# Never redirect an explicit wrong customer or a press on a different control.
	if not exact.is_empty():return exact
	var best:Dictionary={}
	var nearest:=DROP_ASSIST+1.0
	var second:=INF
	for target in zones:
		if drop_status(source,target)!="valid":continue
		var r:Rect2=target.rect
		var edge:=Vector2(clampf(position.x,r.position.x,r.end.x),clampf(position.y,r.position.y,r.end.y))
		var distance:=position.distance_to(edge)
		if distance<nearest:
			second=nearest;nearest=distance;best=target
		elif distance<second:second=distance
	if nearest<=DROP_ASSIST and (second-nearest>3.0 or second>DROP_ASSIST):return best
	return {}

func audible_cooking()->bool:
	for i in range(game.state.irons.size()):
		if game.state.irons[i].phase=="cooking" and not equipment_motion.active("pour:"+str(i)) and equipment_motion.opening(i,"cooking")<0.80:return true
	return false

func draw_ladle(c:Vector2) -> void:
	rotated_tool(0,c+Vector2(29,-28),Vector2(124,124),-0.12)

func draw_portion(id:String,c:Vector2,rad:float) -> void:
	var item:Dictionary=game.ingredient(id)
	if item.is_empty():return
	if item.group in ["spread","sauce"]:
		if item.group=="spread":
			rotated_tool(9,c+Vector2(22,-8),Vector2(rad*2.5,rad*1.45),-0.2)
		else:
			MotionArt.effect(self,1,Rect2(c-Vector2(rad*0.5,rad),Vector2(rad,rad*1.75)))
	else:draw_piece(id,c,rad)

func logical_position(p: Vector2) -> Vector2:
	return (p-offset)/field_scale

func _gui_input(event: InputEvent) -> void:
	if not input_enabled or game==null or not game.active():return
	# Real touch indices and cancellation; use synthesized mouse only for
	# standard controls outside the playfield. Ignore duplicate emulation.
	if event.device==InputEvent.DEVICE_ID_EMULATION:return
	if event is InputEventScreenTouch:
		if event.canceled:cancel(event.index)
		elif event.pressed:press(logical_position(event.position),event.index)
		else:release(logical_position(event.position),event.index)
		accept_event()
	elif event is InputEventScreenDrag:
		move(logical_position(event.position),event.index)
		accept_event()
	elif event is InputEventMouseButton and event.button_index==MOUSE_BUTTON_LEFT:
		if event.pressed:press(logical_position(event.position),-1)
		else:release(logical_position(event.position),-1)
		accept_event()
	elif event is InputEventMouseMotion:
		move(logical_position(event.position),-1)

# Once a gesture starts, capture movement/release beyond Control bounds.
# Input events here are viewport coordinates, not Control-local coordinates.
func _input(event:InputEvent) -> void:
	if event.device==InputEvent.DEVICE_ID_EMULATION or game==null:return
	if not input_enabled or not game.active():
		cancel_all()
		return
	if event is InputEventScreenTouch and event.pressed and not event.canceled:
		var p:=logical_position(get_global_transform_with_canvas().affine_inverse()*event.position)
		if zone_at(p).is_empty():return
		press(p,event.index)
		if not has_gesture(event.index):return
	elif event is InputEventScreenDrag and has_gesture(event.index):
		move(logical_position(get_global_transform_with_canvas().affine_inverse()*event.position),event.index)
	elif event is InputEventScreenTouch and has_gesture(event.index) and not event.pressed:
		if event.canceled:cancel(event.index)
		else:release(logical_position(get_global_transform_with_canvas().affine_inverse()*event.position),event.index)
	elif event is InputEventMouseMotion and has_gesture(-1):
		move(logical_position(get_global_transform_with_canvas().affine_inverse()*event.position),-1)
	elif event is InputEventMouseButton and has_gesture(-1) and event.button_index==MOUSE_BUTTON_LEFT and not event.pressed:
		release(logical_position(get_global_transform_with_canvas().affine_inverse()*event.position),-1)
	else:return
	get_viewport().set_input_as_handled()

var gesture_plate:=0

func press_active(p: Vector2, id: int) -> void:
	if pointer!=-2 or not input_enabled or game==null or not game.active():
		return
	if not incident_confirmation.is_empty() and zone_at(p).get("kind","") not in ["incident_confirm","incident_cancel"]:
		incident_confirmation="";confirmation_left=0.0;queue_redraw();return
	var z:=zone_at(p)
	if z.is_empty():
		return
	if z.kind=="plate" and flight_motion.has_plate(int(z.id),"return_plate"):cancel_plate_flight(int(z.id))
	pointer=id
	gesture_plate=selected_plate
	origin=z
	drag_plate=game.state.plates[int(z.id)].duplicate(true) if z.kind=="plate" else {}
	start_pos=p
	last_pos=p
	drag_display=p
	travel=0.0
	max_displacement=0.0
	cut_gesture=z.kind in ["cut_board","knife"] and not game.board_id().is_empty() and not game.fruit_ready() and CUT_WORK_RECT.has_point(p)
	cut_axis=Vector2.RIGHT
	cut_side=cut_side_at(p,cut_axis)
	held_cuts=0
	stir_distance=0.0;stir_segments=0;stir_angle=0.0;stirred=false
	sauce_trace=[];sauce_plate=-1
	queue_redraw()

func gesture_snapshot()->Dictionary:
	var data:Dictionary={}
	for key in GESTURE_FIELDS:data[key]=get(key)
	return data

func gesture_restore(data:Dictionary)->void:
	for key in GESTURE_FIELDS:set(key,data[key])

func has_gesture(id:int)->bool:
	return pointer==id or parked_gestures.has(id)

func gesture_for(kind:String)->Dictionary:
	if pointer!=-2 and origin.get("kind","")==kind:return gesture_snapshot()
	for g in parked_gestures.values():
		if g.origin.get("kind","")==kind:return g
	return {}

func knife_gesture()->Dictionary:
	var g:=gesture_for("knife")
	if g.is_empty():g=gesture_for("cut_board")
	return g if g.get("cut_gesture",false) else {}

func gesture_dragging(kind:String,id:Variant,threshold:float)->bool:
	if pointer!=-2 and origin.get("kind","")==kind and origin.get("id")==id and max_displacement>threshold:return true
	for g in parked_gestures.values():
		if g.origin.get("kind","")==kind and g.origin.get("id")==id and float(g.max_displacement)>threshold:return true
	return false

func resource_key(zone:Dictionary)->String:
	var kind:=str(zone.get("kind",""))
	match kind:
		"knife","cut_board","board_clear":return "board"
		"bowl":return "bowl"
		"ingredient","prep","station_flavor":return "ingredient:"+str(zone.id)
		"plate","iron","station","order":return kind+":"+str(zone.id)
		"cash","cash_coins":return "cash"
		_:return kind

func resource_busy(key:String)->bool:
	if key.is_empty():return false
	for g in parked_gestures.values():
		if resource_key(g.origin)==key:return true
	return false

func press(p:Vector2,id:int)->void:
	if id==-2 or has_gesture(id) or not input_enabled or game==null or not game.active():return
	var z:=zone_at(p)
	if z.is_empty():return
	if pointer==-2:
		press_active(p,id)
		return
	if parked_gestures.size()+1>=MAX_FINGERS:return
	# Real multitouch only, never combine simulated mouse and a native finger.
	if id<0 or pointer<0 or resource_key(z)==resource_key(origin) or resource_busy(resource_key(z)):return
	var primary:=gesture_snapshot()
	pointer=-2
	press_active(p,id)
	if pointer==id:parked_gestures[id]=gesture_snapshot()
	gesture_restore(primary)
	queue_redraw()

func move(p:Vector2,id:int)->void:
	if pointer==id:
		move_active(p,id)
	elif parked_gestures.has(id):
		var primary:=gesture_snapshot()
		var other:Dictionary=parked_gestures[id]
		parked_gestures.erase(id)
		if pointer!=-2:parked_gestures[pointer]=primary
		gesture_restore(other)
		move_active(p,id)
		parked_gestures[id]=gesture_snapshot()
		parked_gestures.erase(int(primary.pointer))
		gesture_restore(primary)

func cancel_all()->void:
	parked_gestures.clear()
	cancel_active(pointer)

func promote_finger()->void:
	if pointer==-2 and not parked_gestures.is_empty():
		var id:Variant=parked_gestures.keys()[0]
		var other:Dictionary=parked_gestures[id]
		parked_gestures.erase(id)
		gesture_restore(other)

func cancel(id:int)->void:
	if parked_gestures.has(id):parked_gestures.erase(id);queue_redraw()
	elif pointer==id:
		cancel_active(id)
		promote_finger()

func release(p:Vector2,id:int)->void:
	if pointer==id:
		release_active(p,id)
		promote_finger()
	elif parked_gestures.has(id):
		var primary:=gesture_snapshot()
		var other:Dictionary=parked_gestures[id]
		parked_gestures.erase(id)
		if pointer!=-2:parked_gestures[pointer]=primary
		gesture_restore(other)
		release_active(p,id)
		parked_gestures.erase(int(primary.pointer))
		gesture_restore(primary)

func cut_side_at(p:Vector2,axis:Vector2)->int:
	var displacement:float=(p-CUT_CENTER).dot(axis)
	return 1 if displacement>=24 else -1 if displacement<=-24 else 0

func held_action(previous:Vector2,p:Vector2)->void:
	# A stroke needs opposite sides of the fruit, not jitter or motion off the board.
	if cut_gesture and not game.fruit_ready():
		if held_cuts==0 and travel<165.0 and (p-start_pos).length()>25.0:
			var d:=p-start_pos
			var axis:=Vector2.RIGHT if absf(d.x)>=absf(d.y) else Vector2.DOWN
			if axis!=cut_axis:
				cut_axis=axis
				cut_side=cut_side_at(start_pos,axis)
		var side:=cut_side_at(p,cut_axis)
		var closest:=Geometry2D.get_closest_point_to_segment(CUT_CENTER,previous,p) if previous.distance_squared_to(p)>0.01 else p
		if side!=0:
			# A stroke that starts on the fruit (side 0) cuts when it leaves the fruit;
			# later cuts need a crossing to the opposite side, so jitter cannot cut.
			if side!=cut_side and closest.distance_to(CUT_CENTER)<=56.0:
				var fruit:String=game.board_id()
				if game.cut_fruit():
					held_cuts+=1
					equipment_motion.start("slice","slice",{"id":fruit,"from":CUT_CENTER,"silent":true})
					sound_requested.emit("slice")
					if game.fruit_ready():report(true,t("Dilimler hazır • kaba taşı","Slices ready • transfer"),"","slice",true)
			cut_side=side
	if origin.get("kind","")=="bowl" and not stirred:
		var angular:=Feel.stir_step(previous,p)
		if angular>0:
			stir_distance+=previous.distance_to(p)
			stir_angle+=angular
			stir_segments+=1
			if stir_distance>=155.0 and stir_angle>=3.8 and stir_segments>=3 and game.mix():
				stirred=true
				equipment_motion.start("mix","mix")
				report(true,t("Hamur hazır","Batter ready"),"bowl","mix",true)

func move_active(p: Vector2, id: int) -> void:
	if pointer!=id:
		return
	travel+=last_pos.distance_to(p)
	max_displacement=maxf(max_displacement,start_pos.distance_to(p))
	var previous:=last_pos
	last_pos=p
	held_action(previous,p)
	record_sauce(p)
	var displacement:=drag_display-p
	if displacement.length()>28.0:drag_display=p+displacement.normalized()*28.0
	queue_redraw()

func record_sauce(p:Vector2)->void:
	if origin.get("kind","")!="ingredient":return
	var id:=str(origin.id)
	if game.ingredient(id).get("group","") not in ["spread","sauce"]:return
	for i in range(game.state.plates.size()):
		var plate:Dictionary=game.state.plates[i]
		if not plate.base or plate.get("packed",false) or resource_busy("plate:"+str(i)) or plate.get("kind","waffle")!="waffle" or id in plate.items or int(game.state.stock.get(id,0))<=0:continue
		var delta:=p-plate_rect(i).get_center()
		var pt:=FoodLook.sauce_coords(Vector2.ZERO,delta*FoodLook.FOOD_DIAMETER/plate_diameter(i))
		if pt.length_squared()>1.0:continue
		if sauce_plate!=i:sauce_plate=i;sauce_trace=[]
		Feel.append_sauce(sauce_trace,pt,plate_diameter(i)/FoodLook.FOOD_DIAMETER)
		return

func cancel_active(id: int) -> void:
	if pointer==id:
		pointer=-2
		origin={}
		sauce_trace=[];sauce_plate=-1
		travel=0.0
		max_displacement=0.0
		cut_gesture=false;held_cuts=0;stirred=false
		queue_redraw()

func release_active(p: Vector2, id: int) -> void:
	if pointer!=id:
		return
	move_active(p,id)
	var source:=origin
	var target:=zone_at(p)
	# A long stir/cut can return to its starting position; other controls
	# should not turn shaky taps into drag actions.
	var circular:bool=source.get("kind","") in ["bowl","prep","cut_board"] or (source.get("kind","")=="ingredient" and game.ingredient(str(source.id)).get("group","")=="fruit")
	var moved:=max_displacement>=35.0 or (circular and travel>=60.0)
	if moved:target=assisted_target(source,p)
	if target.get("kind","")=="knife" and source.get("kind","") in ["ingredient","prep"]:target={"kind":"cut_board","id":0,"rect":target.rect}
	# A held resource belongs to its finger. Do not add, remove or serve a
	# plate while another finger is carrying it; similarly for cutting and pouring.
	var tap_target:=resource_key(target)
	var tap_plate:bool=not moved and source.get("kind","") in ["ingredient","fold","station","station_flavor","plate_stack","discard_plate"]
	if not moved and source.get("kind","")=="iron" and game.state.irons[int(source.id)].phase=="ready":tap_plate=true
	if resource_busy(tap_target) or (tap_plate and resource_busy("plate:"+str(gesture_plate))) or (not moved and source.get("kind","")=="prep" and resource_busy("board")):
		cancel_active(id)
		return
	var was_cut:=cut_gesture
	var action_done:=held_cuts>0
	var was_stirred:=stirred
	cut_gesture=false;held_cuts=0;stirred=false
	pointer=-2
	origin={}
	if not game.active() or not input_enabled or source.is_empty():
		return
	if was_cut:
		# Releasing a held knife cannot move the finished slices or cut again.
		if not moved and not action_done and source.kind in ["knife","cut_board"]:cut_board()
		elif moved and not action_done:report(false,t("Bıçağı meyvenin üzerinden geçir","Move the knife across the fruit"))
	elif was_stirred and target.get("kind","")!="iron":pass
	elif moved:
		perform_drag(source,target)
	elif not target.is_empty() and source.kind==target.kind and source.id==target.id:
		if tap_plate:selected_plate=gesture_plate
		perform_tap(source)
	# A tap released outside its original hit region is cancelled.
	sauce_trace=[];sauce_plate=-1
	travel=0.0
	max_displacement=0.0
	queue_redraw()

func report(ok: bool, message: String, target: String="", sound_key: String="tap", timed_sound:bool=false) -> void:
	toast=message
	toast_ok=ok
	toast_time=2.3
	bounce=0.36
	bounce_target=target
	if ok:action_fx=sound_key;action_time=1.0
	if not ok:sound_requested.emit("error")
	elif not timed_sound:sound_requested.emit(sound_key)
	action_finished.emit(ok,message)

func perform_drag(source: Dictionary, target: Dictionary) -> void:
	var src: String=source.kind
	var dst: String=target.get("kind","")
	if src=="plate_stack" and dst=="plate":
		selected_plate=int(target.id);report(game.take_plate(selected_plate),t("Tabak hazır","Plate ready"))
	elif src=="prep" and dst=="melter":
		var refilled:bool=game.begin_melt(str(source.id))
		report(refilled,t("Kap dolduruldu","Bin refilled") if refilled else t("Kap zaten dolu","Bin already full"),str(source.id))
		queue_redraw()
	elif src=="bowl" and dst=="iron":
		var i:=int(target.id)
		var ok: bool=game.pour(i)
		if ok:start_pour(i,last_pos+Vector2(0,-26))
		report(ok,t("Hamur döküldü","Batter poured") if ok else t("Makine dolu veya hamur yok","Iron occupied or no batter"),"iron"+str(i),"pour",ok)
	elif src=="bowl" and dst=="bowl":
		var ok: bool=game.mix()
		if ok:equipment_motion.start("mix","mix")
		report(ok,t("Hamur hazır","Batter ready") if ok else t("Hamur tamponu dolu","Batter buffer full"),"bowl","mix",ok)
	elif src=="iron" and dst=="iron" and source.id==target.id and game.state.irons[int(source.id)].phase=="batter":
		perform_tap(source)
	elif src=="cash_coins" and dst=="cash":
		perform_tap({"kind":"cash","id":0})
	elif dst=="plate" and (src=="station_flavor" or src=="station" and source.id in ["drink","sundae"]):
		selected_plate=int(target.id)
		perform_tap(source)
	elif src=="plate" and dst=="discard_plate":
		selected_plate=int(source.id)
		perform_tap(target)
	elif src=="iron" and dst=="plate":
		selected_plate=int(target.id)
		var ok: bool=game.plate_base(int(source.id),selected_plate)
		if ok:begin_motion("base",{"plate":selected_plate},last_pos+Vector2(0,-26),plate_rect(selected_plate).get_center())
		elif game.state.irons[int(source.id)].phase=="ready":begin_motion("return_iron",{},last_pos,source.rect.get_center())
		report(ok,t("Waffle tablaya alındı","Waffle plated") if ok else t("İdeal pişirme veya boş tabla gerekli","Ideal cook or empty plate required"),"iron"+str(source.id),"plate_land",ok)
	elif src=="ingredient" and dst=="plate":
		selected_plate=int(target.id)
		var path:=sauce_trace if sauce_plate==selected_plate and Model.valid_sauce_path(sauce_trace) else []
		if not add_ingredient(str(source.id),last_pos+Vector2(0,-26),path):begin_motion("return_ingredient",{"id":source.id},last_pos,source.rect.get_center())
	elif src in ["ingredient","prep"] and dst=="cut_board":
		var ok:bool=game.begin_fruit(str(source.id))
		report(ok,t("Meyve tahtada • kes","Fruit on board • slice") if ok else t("Tahta meşgul veya kap dolu","Board busy or bin full"))
	elif src=="ingredient" and dst=="ingredient" and source.id==target.id and game.ingredient(str(source.id)).group=="fruit":
		prepare(str(source.id),source.rect.get_center())
	elif src=="cut_board" and dst=="cut_board":
		cut_board()
	elif src=="cut_board" and dst in ["ingredient","prep"]:
		var fruit:String=game.board_id()
		var ok:bool=game.transfer_fruit(str(target.id))
		if ok:
			equipment_motion.tracks.erase("slice")
			begin_motion("fruit_transfer",{"id":fruit},last_pos,target.rect.get_center(),0.4)
		elif not fruit.is_empty():begin_motion("fruit_transfer" if game.fruit_ready() else "return_raw",{"id":fruit},last_pos,Vector2(139,743),0.32)
		report(ok,t("Dilimler kaba aktarıldı","Slices transferred") if ok else t("Doğru kaba bırak • önce kes","Slice first • use matching bin"),"","plate_land")
	elif src=="plate" and dst=="fold":
		selected_plate=int(source.id);perform_tap(target)
	elif src=="plate" and dst=="station" and target.id=="pack":
		selected_plate=int(source.id)
		pack_selected(target.rect.get_center())
	elif src=="plate" and dst=="help_actor":
		var donated:Dictionary=game.state.plates[int(source.id)].duplicate(true)
		var ok:bool=game.donate_plate(int(source.id))
		if ok:
			equipment_motion.cancel_plate(int(source.id))
			begin_motion("serve",donated,last_pos,target.rect.get_center(),0.42)
		report(ok,t("İkram edildi","Waffle donated"),"","gift")
	elif src=="plate" and dst=="order":
		selected_plate=int(source.id)
		selected_order=int(target.id)
		serve(true)
	elif src=="prep" and dst=="prep" and source.id==target.id:
		prepare(str(source.id),source.rect.get_center())
	else:
		if src=="plate" and not drag_plate.is_empty():begin_motion("return_plate",drag_plate.merged({"_plate":int(source.id)},true),last_pos,source.rect.get_center())
		elif src=="ingredient":begin_motion("return_ingredient",{"id":source.id},last_pos,source.rect.get_center())
		elif src=="prep" and game.ingredient(str(source.id)).get("group","")=="fruit":begin_motion("return_raw",{"id":source.id},last_pos,source.rect.get_center())
		elif src=="cut_board" and not game.board_id().is_empty():
			begin_motion("fruit_transfer" if game.fruit_ready() else "return_raw",{"id":game.board_id()},last_pos,Vector2(139,743))
		elif src=="bowl":begin_motion("return_bowl",{},last_pos,source.rect.get_center())
		elif src=="iron" and game.state.irons[int(source.id)].phase=="ready":begin_motion("return_iron",{},last_pos,source.rect.get_center())
		report(false,t("Geçersiz bırakma • malzeme harcanmadı","Invalid drop • nothing consumed"))

func perform_tap(z: Dictionary) -> void:
	match str(z.kind):
		"refill_station":
			var ok:=false
			for id in game.refill_candidates():
				if game.ingredient(str(id)).get("group","")==z.id and game.kitchen_refill(str(id),str(z.id)):ok=true
			report(ok,t("Kaplar dolduruldu","Bins refilled") if ok else t("Kaplar dolu","Bins full"))
		"station_choose":
			station_picker=str(z.id)
			queue_redraw()
		"station_picker_close":
			station_picker=""
			queue_redraw()
		"station_flavor":
			station_picker=""
			var flavor:=str(z.id)
			prepare_special_station("drink" if game.ingredient(flavor).group=="drink" else "sundae",flavor,z)
		"dry_dispenser":
			var ok:=false
			for id in ["sprinkles","hazelnut"]:
				if game.prep(id):ok=true
			report(ok,t("Kuru malzeme ikmali","Dry stock refill"))
		"pump":
			chef_open=true
			if not is_processing():chef_slide=1.0
			queue_redraw()
		"bowl":
			var ok: bool=game.mix()
			if ok:equipment_motion.start("mix","mix")
			report(ok,t("Hamur hazır","Batter ready") if ok else t("Hamur tamponu dolu","Batter buffer full"),"bowl","mix",ok)
		"iron":
			var i:=int(z.id)
			var iron: Dictionary=game.state.irons[i]
			var previous_phase:String=iron.phase
			var ok:=false
			var msg:=""
			match previous_phase:
				"empty": ok=game.pour(i);msg=t("Hamur döküldü","Batter poured")
				"batter": ok=game.begin_cook(i);msg=t("Pişirme başladı","Cooking started")
				"ready": ok=game.plate_base(i,selected_plate);msg=t("Waffle tablaya alındı","Waffle plated")
				"burnt": ok=game.discard_iron(i);msg=t("Makine temiz","Iron cleaned")
				"cooking": msg=t("İdeal rengi bekle","Wait for golden color")
			if ok:
				match previous_phase:
					"empty":start_pour(i,Vector2(122,520))
					"ready":begin_motion("base",{"plate":selected_plate},Vector2(321+i*197,540),plate_rect(selected_plate).get_center(),0.40)
					"burnt":equipment_motion.start("clean:"+str(i),"clean")
			var cue:String={"empty":"pour","batter":"lid_close","ready":"plate_land","burnt":"clean"}.get(previous_phase,"tap")
			report(ok,msg if ok else t("Önce gerekli hazırlığı yap","Complete the required step first"),"iron"+str(i),cue,ok)
		"ingredient":
			var id:=str(z.id)
			if int(game.state.stock.get(id,0))<=0 and game.ingredient(id).get("group","")=="fruit":prepare(id)
			# Empty non-fruit bin: refill instantly; if a waffle is waiting, the same tap tops it.
			elif int(game.state.stock.get(id,0))<=0 and game.topping_block_reason(id,selected_plate)!="stock":prepare(id)
			else:add_ingredient(id)
		"prep": prepare(str(z.id))
		"cut_board","knife":
			if game.owned("auto_fruit"):
				var ok:=false
				for id in game.refill_candidates():
					if game.ingredient(str(id)).get("group","")=="fruit" and game.prep(str(id)):
						equipment_motion.start("slice","slice",{"id":id,"from":Vector2(139,743)})
						ok=true;break
				report(ok,t("Meyve ikmal edildi","Fruit refilled") if ok else t("Meyve kapları dolu","Fruit bins full"),"","slice",ok)
				return
			# An empty board fetches the fruit that is running lowest, so cutting
			# never depends on discovering the bin-to-board drag.
			if game.board_id().is_empty():
				var fruit:=suggested_fruit()
				if fruit.is_empty():report(false,t("Meyve kapları dolu","Fruit bins are full"))
				else:prepare(fruit)
			else:cut_board()
		"board_clear":
			var ok:bool=game.clear_fruit()
			if ok:equipment_motion.tracks.erase("slice")
			report(ok,t("Tahta temizlendi","Board cleared"))
		"plate":
			selected_plate=int(z.id)
		"fold":
			if game.can_fold_plate(selected_plate):
				if game.fold_plate(selected_plate):
					equipment_motion.cancel_plate(selected_plate)
					equipment_motion.start("pack:"+str(selected_plate),"pack",{"plate":selected_plate})
					report(true,t("Waffle servise hazır","Waffle ready to serve"),"","pack",true)
		"plate_stack":
			report(game.take_plate(selected_plate),t("Tabak hazır","Plate ready"))
		"chef":
			chef_open=not chef_open
			if not is_processing():chef_slide=1.0 if chef_open else 0.0
			queue_redraw()
		"chef_request":
			var id:=str(z.id)
			var ok:bool=game.kitchen_refill(id)
			report(ok,t("Kap dolduruldu","Bin refilled") if ok else t("Kap zaten dolu","Bin already full"),id)
			queue_redraw()
		"melter":
			var ok:=false
			for id in game.active_menu():
				if game.begin_melt(id):ok=true;break
			report(ok,t("Kap dolduruldu","Bin refilled") if ok else t("Kap zaten dolu","Bin already full"))
			queue_redraw()
		"order":
			selected_order=int(z.id)
		"cash","cash_coins":
			var amount:int=game.collect_cash()
			if amount>0:report(true,"+"+str(amount)+" G","","cash")
		"station":
			if z.id=="pack":
				pack_selected(z.rect.get_center() if z.has("rect") else Vector2.INF)
				if chef_open:
					chef_open=false
					if not is_processing():chef_slide=0.0
			else:prepare_special_station(str(z.id),"",z)
		"thief_actor":
			if game.incident_action("shoo"):
				report(true,t("Hırsız uzaklaşıyor","Thief is backing away"),"","tap")
		"help_actor":
			incident_confirmation="help";confirmation_left=5.0
		"incident":
			if z.id=="alarm":
				if game.owned("alarm_discount"):resolve_incident("alarm")
				else:report(false,t("Alarmı mağazadan satın al • hırsıza dokun","Buy alarm in shop • tap thief"))
			else:
				incident_confirmation=str(z.id)
				confirmation_left=5.0
		"incident_confirm":
			if incident_confirmation==str(z.id) and confirmation_left>0.0:
				var action:=incident_confirmation
				incident_confirmation="";confirmation_left=0.0
				resolve_incident(action)
		"incident_cancel":
			incident_confirmation="";confirmation_left=0.0
		"discard_plate":
			var ok: bool=game.discard_plate(selected_plate)
			if ok:
				chef_open=false
				if not is_processing():chef_slide=0.0
				equipment_motion.cancel_plate(selected_plate)
				cancel_plate_flight(selected_plate)
			report(ok,t("Tabla temizlendi","Plate cleared") if ok else t("Tabla zaten boş","Plate already empty"))

func prepare_special_station(kind:String,flavor:String,z:Dictionary)->void:
	if selected_plate<0 or selected_plate>=game.state.plates.size():return
	var auto_recipe:Dictionary=game.selected_special_recipe(kind,selected_order) if flavor.is_empty() else {}
	var was_empty:bool=not game.state.plates[selected_plate].base
	var ok:bool=game.prepare_order_special(kind,selected_plate,selected_order) if not auto_recipe.is_empty() and was_empty else game.make_station_product(kind,selected_plate,flavor,selected_order)
	if ok and was_empty:
		equipment_motion.cancel_plate(selected_plate)
		equipment_motion.start("special:"+str(selected_plate),"special",{"plate":selected_plate,"station":kind,"from":z.rect.get_center() if z.has("rect") else plate_rect(selected_plate).get_center()})
	report(ok,t("Ürün hazır","Product ready") if ok else t("Boş veya uygun tabla gerekli","Empty or suitable plate required"),"","special",ok)

func resolve_incident(action:String)->void:
	var kind:String=game.state.incident.get("kind","")
	var nonpayer_id:int=game.pending_nonpayer()
	var ok: bool=game.incident_action(action)
	if ok:
		if kind.is_empty() and nonpayer_id>=0:kind="nonpayer"
		character_motion.resolve(action,kind)
		if action=="municipal":
			if visuals.has(nonpayer_id):visuals[nonpayer_id].dismissed=true
			# End an ongoing unpaid meal without duplicating the person on screen.
			for n in range(departures.size()-1,-1,-1):
				if departures[n].get("profile","")=="nonpayer":departures.remove_at(n)
		speak("support",true)
	report(ok,t("Olay çözüldü","Incident resolved") if ok else t("Uygun olay veya yeterli altın yok","No matching incident or insufficient gold"),"", "alarm" if action=="alarm" else "support" if action=="municipal" else "gift",ok and action=="alarm")

func add_ingredient(id: String,source:Vector2=Vector2.INF,path:Array=[]) -> bool:
	var reason:String=game.topping_block_reason(id,selected_plate)
	# An empty non-fruit bin refills instantly on tap, then the topping goes on.
	if reason=="stock" and game.kitchen_refill(id,"tap"):
		reason=game.topping_block_reason(id,selected_plate)
	var ok: bool=game.add_topping(id,selected_plate,path)
	if ok:
		var group:String=game.ingredient(id).group
		var c:=plate_rect(selected_plate).get_center()
		if source==Vector2.INF:
			source=c+Vector2(0,-98)
			for z in zones:
				if z.kind=="ingredient" and z.id==id:source=z.rect.get_center();break
		var pump:bool=group=="spread" and game.owned("spread_pump") or group=="sauce" and game.owned("sauce_pump")
		equipment_motion.start("topping:"+str(selected_plate)+":"+id,"spread" if group in ["spread","sauce"] else "topping",{"id":id,"plate":selected_plate,"from":source,"pump":pump})
		cancel_plate_flight(selected_plate)
	var msg:=t("Malzeme eklendi","Topping added")
	if not ok:
		match reason:
			"base":msg=t("Önce waffle tabanını koy","Place a waffle first")
			"duplicate":msg=t("Bu malzeme zaten eklendi","Already added")
			"packed":msg=t("Paketlenmiş waffle değiştirilemez","Boxed waffle cannot be changed")
			"stock":
				msg=t("Malzeme bitti • kaba dokun","Ingredient empty • tap the bin")
			"kind":msg=t("Bu ürün ile uyumsuz","Incompatible product")
			_:msg=t("Malzeme eklenemedi","Cannot add topping")
	report(ok,msg,id,"topping",ok)
	return ok

func cut_board()->void:
	var id:String=game.board_id()
	var ok:bool=game.cut_fruit()
	if ok:equipment_motion.start("slice","slice",{"id":id,"from":Vector2(139,743)})
	report(ok,t("Dilimler hazır • kaba taşı","Slices ready • transfer") if game.fruit_ready() else t("Meyveyi kes","Slice fruit"),"","slice",ok)

func pack_selected(station:Vector2=Vector2.INF)->void:
	var ok:bool=game.pack_plate(selected_plate)
	if ok:
		equipment_motion.cancel_plate(selected_plate)
		cancel_plate_flight(selected_plate)
		equipment_motion.start("pack:"+str(selected_plate),"pack",{"plate":selected_plate,"station":station if station!=Vector2.INF else plate_rect(selected_plate).get_center()})
	report(ok,t("Waffle kutulandı","Waffle boxed") if ok else t("Uygun waffle ve paket istasyonu gerekli","Valid waffle and packing station required"),"","pack",ok)

func prepare(id: String,source:Vector2=Vector2.INF) -> void:
	if game.ingredient(id).get("group","")=="fruit" and not game.owned("auto_fruit"):
		var ok:bool=false
		if game.board_id().is_empty():
			ok=game.begin_fruit(id)
			report(ok,t("Meyve tahtada • kes","Fruit on board • slice") if ok else t("Kap dolu","Bin full"))
		elif game.board_id()==id and game.fruit_ready():
			ok=game.transfer_fruit(id)
			if ok:equipment_motion.tracks.erase("slice")
			report(ok,t("Dilimler kaba aktarıldı","Slices transferred") if ok else t("Kap dolu","Bin full"),id,"plate_land")
		elif game.board_id()==id:cut_board()
		else:report(false,t("Önce tahtadaki meyveyi bitir","Finish fruit already on board"))
		return
	var ok:bool=game.kitchen_refill(id,"tap")
	report(ok,t("Kap yenilendi","Bin refilled") if ok else t("Kap dolu","Bin full"),id)

func start_pour(i:int,source:Vector2)->void:
	equipment_motion.start("pour:"+str(i),"pour",{"iron":i,"from":source})
	equipment_motion.phases[i]="batter"

func serve(from_drag:bool=false) -> void:
	if selected_plate<0 or selected_plate>=game.state.plates.size():return
	var served_id:=selected_order
	var was_nonpayer:=false
	var profile:="adult_m"
	var served_order:Dictionary={}
	var plate:Dictionary=game.state.plates[selected_plate].duplicate(true)
	for order in game.state.orders:
		if int(order.id)==served_id:
			was_nonpayer=order.get("kind","")=="nonpayer"
			profile=voice_for(order)
			served_order=order.duplicate(true)
	for z in zones:
		if z.kind=="order" and z.id==selected_order:sparkle_position=z.rect.get_center()
	var ok:bool=game.serve(selected_order,selected_plate)
	if ok:
		var result:Dictionary=game.last_service
		if result.get("auto_packed",false):plate.packed=true
		equipment_motion.cancel_plate(selected_plate)
		cancel_plate_flight(selected_plate)
		var target_x:=sparkle_position.x
		if target_x<1.0:target_x=900.0
		if not visuals.has(served_id) and not served_order.is_empty():
			visuals[served_id]=CharacterMotion.new_customer(served_order,target_x)
			visuals[served_id].age=CharacterMotion.ENTER
			visuals[served_id].voice=profile
		if visuals.has(served_id):
			var v:Dictionary=visuals[served_id]
			target_x=float(v.cx)
			if result.complete:
				v.served=true
				v.caption_left=0.0
				v.food=plate.duplicate(true)
				v.discounted=result.get("discounted",false)
				v.satisfaction=int(result.get("satisfaction",100))
				chef_mood=1.1
			else:
				v.partial_food=plate.duplicate(true)
				v.partial_age=0.0
				if int(result.discount)>0:
					v.wrong_left=1.2
					set_customer_caption(v,"wrong")
		var meal_target:=Vector2(target_x-12.0,CUSTOMER_CENTER_Y)+CharacterMotion.meal_offset(visuals.get(served_id,{}),0.0,plate)
		# Releasing on a customer's card must not route the dish through their face.
		# Finish the lifted drag below the facial plane, then hand it to the actual hand anchor.
		var handoff_from:=drag_display+Vector2(0,-35) if from_drag else plate_rect(selected_plate).get_center()
		handoff_from.y=maxf(handoff_from.y,meal_target.y+55)
		begin_motion("serve",plate,handoff_from,meal_target,CharacterMotion.HANDOFF)
		if not result.complete:
			var msg:=t("Ürün teslim edildi • diğer ürün bekleniyor","Item delivered • other item pending")
			if int(result.discount)>0:msg=t("İndirimli ürün • diğer ürün bekleniyor","Discounted item • other item pending")
			report(true,msg,"","serve_land",true)
			if int(result.discount)>0 and str(visuals.get(served_id,{}).get("persona","")).is_empty():speak("wrong",false,profile)
			return
		selected_order=-1
		if was_nonpayer:report(true,t("Ödeme riski • zabıta","Payment risk • support"),"","serve_land",true)
		elif result.get("discounted",false):
			report(true,t("İndirimli servis • ödeme bekleniyor","Discounted service • payment pending"),"","serve_land",true)
			if str(visuals.get(served_id,{}).get("persona","")).is_empty():speak("wrong",false,profile)
		else:
			sparkle_time=0.7
			report(true,t("Kusursuz seri! +25 G","Perfect combo! +25 G") if result.has("combo") else t("Sipariş teslim edildi • ödeme bekleniyor","Order delivered • payment pending"),"","serve_land",true)
	else:
		if visuals.has(served_id):
			visuals[served_id].wrong_left=0.90
			set_customer_caption(visuals[served_id],"wrong")
		if from_drag and plate.get("base",false):begin_motion("return_plate",plate.merged({"_plate":selected_plate},true),last_pos,plate_rect(selected_plate).get_center())
		report(false,t("Ürün türünü, paketini ve müşteriyi kontrol et","Check product type, packaging and customer"))
		if str(visuals.get(served_id,{}).get("persona","")).is_empty():speak("wrong",false,profile)

