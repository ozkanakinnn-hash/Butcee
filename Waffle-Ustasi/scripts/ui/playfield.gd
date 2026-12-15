extends Control
## Original visual layer and touch gestures. GameState remains the authority.
signal action_finished(ok: bool, feedback: String)
signal sound_requested(key: String)
signal voice_requested(category: String, variant: int, urgent: bool, english: bool, profile: String)
const Model = preload("res://scripts/core/game_state.gd")
const Decor = preload("res://scripts/ui/decor_layer.gd")
const Engagement = preload("res://scripts/core/engagement.gd")
const Art = preload("res://scripts/ui/kitchen_art.gd")
const Motion = preload("res://scripts/ui/kitchen_motion.gd")
const MotionArt = preload("res://scripts/ui/motion_art.gd")
const Flight = preload("res://scripts/ui/flight_motion.gd")
const CharacterMotion = preload("res://scripts/ui/character_motion.gd")
const CharacterArt = preload("res://scripts/ui/character_art.gd")
const BACKGROUND = Art.BACKGROUND # compatibility for existing scene tests
const SPRITES = preload("res://assets/art/waffle-sprites.png")
const TOPPINGS_A = preload("res://assets/art/toppings-a.png")
const TOPPINGS_B = preload("res://assets/art/toppings-machines-b.png")
const CUSTOMERS = preload("res://assets/art/customers-v3.png")
const CLASSIC_SIGN = preload("res://assets/art/waffle-sign-classic.webp")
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
var origin: Dictionary = {}
var start_pos := Vector2.ZERO
var last_pos := Vector2.ZERO
var travel := 0.0
var max_displacement:=0.0
# A single held knife gesture can complete several actual cuts. No finish
# action is repeated on release after a successful crossing.
const CUT_WORK_RECT:=Rect2(45,683,248,130)
const CUT_CENTER:=Vector2(139,743)
var cut_gesture:=false
var cut_axis:=Vector2.RIGHT
var cut_side:=0
var held_cuts:=0
var stir_distance:=0.0
var stir_segments:=0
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
var topping_order_cache:Dictionary={}
const MAX_TOPPING_CACHE:=64

var character_motion:=CharacterMotion.new()
const RED_THRESHOLD:=0.25
const ACTOR_SIZE:=278.0
const CUSTOMER_CENTER_Y:=240.0
const CUSTOMER_LANE_CENTER:=925.0
const CUSTOMER_LANE_WIDTH:=1320.0
const CUSTOMER_CAPACITY:=4
const MAX_ASPECT_STRETCH:=1.18
const CARD_HEIGHT:=107.0
const WARNING_INTERVAL:=4.0
## Döner-style counter: usta at the screen edge behind the worktop, one row of
## trays, physical objects instead of text buttons.
const USTA_RECT:=Rect2(-92,102,330,330)
const USTA_HAND:=Vector2(205,330)
const PLATE_STACK_RECT:=Rect2(338,686,206,146)
const TRASH_RECT:=Rect2(1292,690,112,140)
const PACK_RECT:=Rect2(1412,690,132,140)
const MELTER_RECT:=Rect2(1596,380,190,236)
const BELL_RECT:=Rect2(1628,112,146,112)
const PHONE_RECT:=Rect2(1652,236,104,128)
const RISK_RECT:=Rect2(1562,648,220,104)
const COIN_TARGET:=Vector2(1640,-46)
var plate_placed:Array=[false,false]
var popups:Array[Dictionary]=[]
var usta_action:=0.0
var usta_mood:=""
var usta_mood_left:=0.0

func speak(category: String, urgent: bool=false, profile: String="adult_m") -> void:
	if not game.state.engagement.voice or game.state.language=="en":return
	if dialogue.is_empty() or not dialogue.has(category) or (speech_cooldown>0.0 and not urgent):return
	var lines:Array=dialogue[category]
	var index:=int(clock*10.0)%lines.size()
	speech_cooldown=3.4
	voice_requested.emit(category,index,urgent,game.state.language=="en",profile)

func customer_x(i:int,count:int) -> float:
	return CUSTOMER_LANE_CENTER+(float(i)-(float(count)-1.0)/2.0)*customer_spacing(count)

func customer_spacing(count:int)->float:
	return minf(425.0,CUSTOMER_LANE_WIDTH/maxf(1.0,float(count)))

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
	var shift:=0.0 if float(v.age)>=CharacterMotion.ENTER else 24.0*(1.0-progress)*float(v.get("direction",1.0))
	pose.center=Vector2(float(lane.cx)-12.0+shift,CUSTOMER_CENTER_Y+float(pose.center.y)-CharacterMotion.WAIT_CENTER_Y)
	return pose

func lane_actor_rect(lane:Dictionary,pose:Dictionary)->Rect2:
	var extent:=Vector2.ONE*float(lane.actor)*float(pose.get("scale",1.0))
	return Rect2(Vector2(pose.center)-extent*0.5,extent)

func voice_for(order:Dictionary) -> String:
	var portrait:=int(order.get("portrait",0))
	return str(order.get("voice",["elder_f","adult_m","adult_f","young_m","young_f","elder_m"][posmod(portrait,6)]))

func observe(delta:float) -> void:
	if game==null or not input_enabled:return
	equipment_motion.advance(delta,game.state.irons)
	flight_motion.advance(delta)
	for cue in equipment_motion.take_cues():sound_requested.emit(cue)
	for cue in flight_motion.take_cues():sound_requested.emit(cue)
	character_motion.observe_security(game.state,delta)
	speech_cooldown=maxf(0.0,speech_cooldown-delta)
	action_time=maxf(0.0,action_time-delta)
	motion_left=maxf(0.0,motion_left-delta)
	auto_flash=maxf(0.0,auto_flash-delta)
	var seen:Dictionary={}
	for order in game.state.orders:seen[int(order.id)]=true
	for id in visuals.keys():
		if not seen.has(id):
			var v:Dictionary=CharacterMotion.departure(visuals[id])
			departures.append(v)
			if not v.served and not v.get("dismissed",false):speak("leave",false,str(v.get("voice","adult_m")))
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
		if order.has("arrival"):v.age=maxf(v.age,CharacterMotion.ENTER-float(order.arrival))
		if game.order_ready(order) and not v.get("announced",false):
			v.announced=true
			var category:String=order.get("behavior","regular")
			if category=="quick":category="hurry"
			speak(category if dialogue.has(category) else "regular",false,voice_for(order))
		advance_partial(v,delta)
		if game.order_ready(order) and float(order.patience)/maxf(1.0,float(order.max_patience))<=RED_THRESHOLD:
			any_red=true
			if not v.impatient:
				v.impatient=true
				speak("impatient",false,voice_for(order))
	# Independent sound event; shared cooldown avoids overlapping customer beeps.
	if any_red and warning_left<=0:
		sound_requested.emit("order_warning")
		warning_left=WARNING_INTERVAL
	alert_active=any_red
	for i in range(departures.size()-1,-1,-1):
		var d:Dictionary=departures[i]
		var old_age:float=d.age
		d.age+=maxf(0.0,delta)
		advance_partial(d,delta)
		if d.get("served",false) and not d.get("food",{}).is_empty() and not d.food.get("packed",false) and old_age<CharacterMotion.HANDOFF and d.age>=CharacterMotion.HANDOFF:
			sound_requested.emit("bite")
		var thanks_at:=CharacterMotion.HANDOFF+CharacterMotion.EAT
		if d.get("served",false) and not d.get("food",{}).is_empty() and old_age<thanks_at and d.age>=thanks_at and d.get("profile","")!="nonpayer" and not d.get("discounted",false):
			speak("happy",false,str(d.get("voice","adult_m")))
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
	for event in game.automation_events:
		var serial:int=event.serial
		if serial<=automation_cursor:continue
		automation_cursor=serial
		match str(event.kind):
			"mix":
				machine_flashes["batter"]=0.65
				if not equipment_motion.active("mix"):equipment_motion.start("mix","mix")
			"pour":machine_flashes["iron:"+str(event.iron)]=0.65
			"refill":
				var id:String=event.id
				machine_flashes["stock:"+id]=0.65
				if event.station=="melt":
					var slot:=visible_ingredients().map(func(x):return x.id).find(id)
					if slot>=0:begin_motion("melt_pour",{"id":id},MELTER_RECT.position+Vector2(70,150),ingredient_rect(slot).get_center(),0.45)
				if event.station=="fruit":
					machine_flashes["fruit"]=0.65
					if not equipment_motion.active("slice"):equipment_motion.start("slice","slice",{"id":id,"from":Vector2(139,743)})
			"tray":
				var i:int=event.plate
				if i>=0 and i<game.state.plates.size() and game.state.plates[i].base and game.state.plates[i].items.is_empty():
					begin_motion("base",{"plate":i},Vector2(321+int(event.iron)*197,540),plate_rect(i).get_center(),0.38)
					machine_flashes["tray:"+str(i)]=0.65
			"clean":
				machine_flashes["waste"]=0.65
				equipment_motion.start("clean:"+str(event.iron),"clean",{"iron":event.iron})
			"payment":
				var from:=Vector2(900,300)
				var paid_id:=int(event.order_id)
				if layout.has(paid_id):from.x=float(layout[paid_id].cx)
				# Payment flies straight into the coin counter; no register tap.
				game.collect_cash()
				begin_motion("payment",{"amount":int(event.amount)},from,COIN_TARGET,0.62)
				sound_requested.emit("cash")
			"cash":
				auto_cash=int(event.amount)
				machine_flashes["cash"]=0.9
				sound_requested.emit("cash")
			"special":machine_flashes[str(event.station)]=0.65
			"pack":machine_flashes["pack"]=0.65
		auto_flash=0.65
	last_batter=game.state.batter
	if game.state.cash_due>0 and game.state.meal_payments.is_empty():game.collect_cash()
	usta_action=maxf(0.0,usta_action-delta)
	usta_mood_left=maxf(0.0,usta_mood_left-delta)
	if usta_mood_left<=0.0:usta_mood=""
	for i in range(popups.size()-1,-1,-1):
		popups[i].age=float(popups[i].age)+delta
		if float(popups[i].age)>=1.4:popups.remove_at(i)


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
	var local_center:=c
	if flip:
		draw_set_transform_matrix(field_transform()*Transform2D(0.0,Vector2(-1,1),0.0,c))
		local_center=Vector2.ZERO
	if not CharacterArt.draw_customer(self,str(v.get("profile","adult_m")),pose,local_center,dimensions,tint):
		portrait_sprite(int(v.get("portrait",0)),Rect2(local_center-dimensions*0.5,dimensions),tint)
	if flip:draw_set_transform_matrix(field_transform())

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
			c.x+=clampf(dx,-14.0,14.0)
		draw_actor(v,int(p.pose),c,Vector2.ONE*float(lane.actor),float(p.alpha),p.stage=="leave" and float(v.get("direction",1.0))<0.0 and v.get("profile","")!="nonpayer")
		var food:Dictionary=v.get("food",{})
		if not food.is_empty() and float(p.food_scale)>0.01:
			var dish_pos:Vector2=p.food_pos+(c-p.center)
			draw_plate_food(food,dish_pos,68.0*float(p.food_scale),Color(1,1,1,float(p.alpha)))
		draw_partial(v,c,float(p.alpha))
		if p.stage=="thanks" and v.get("discounted",false):
			badge(t("İndirimli","Discounted"),Rect2(c+Vector2(-64,-90),Vector2(128,33)),Color("ad672c"),17)
		if p.stage=="thanks" and v.get("profile","")!="nonpayer" and not v.get("discounted",false):
			txt("♥",Rect2(c+Vector2(63,-78),Vector2(42,46)),36,Color(1,0.40,0.37,float(p.alpha)))
		if p.stage in ["receive","eat","carry"] and v.get("profile","")!="nonpayer":
			badge(t("Yiyor","Eating") if p.stage=="eat" else t("Teslim alıyor","Receiving"),Rect2(float(lane.cx)-76,24,152,36),Color("4d8244"),19)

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
			CharacterArt.draw_security(self,actor_kind,int(p.pose),Vector2(clampf(float(p.center.x),1695,1740),p.center.y),Vector2(108,190),Color(1,1,1,float(p.alpha)))
	var response:=character_motion.resolution_pose()
	if response.is_empty():return
	var kind:String="nonpayer" if response.kind in ["payment","nonpayer"] else response.kind
	var center:=Vector2(1740.0 if response.action=="municipal" else clampf(float(response.center.x),1695,1740),float(response.center.y))
	var dismissed_guest_in_lane:=false
	if kind=="nonpayer" and response.action=="municipal":
		for v in departures:
			if layout.has(int(v.id)) and v.get("profile","")=="nonpayer" and v.get("dismissed",false):dismissed_guest_in_lane=true;break
	if kind in CharacterArt.SECURITY_KINDS and not dismissed_guest_in_lane:
		CharacterArt.draw_security(self,kind,2,center,Vector2(104,185),Color(1,1,1,float(response.alpha)))
	if response.action=="municipal":
		CharacterArt.draw_security(self,"municipal",1 if float(response.progress)<0.55 else 2,Vector2(1636,262),Vector2(96,180),Color(1,1,1,float(response.officer_alpha)))
	if response.action=="alarm":
		var u:float=response.progress
		draw_arc(Vector2(1703,181),25+u*53,0,TAU,30,Color(1,0.22,0.12,(1-u)*0.85),5,true)
		draw_arc(Vector2(1703,181),14+u*45,0,TAU,26,Color(1,0.66,0.23,(1-u)*0.75),3,true)

func configure(g: RefCounted) -> void:
	game = g
	automation_cursor=game.automation_serial
	machine_flashes.clear()
	auto_cash=0
	equipment_motion.reset(game.state.irons)
	flight_motion.clear()
	character_motion.reset(game.state)
	visuals.clear();departures.clear()
	plate_placed=[false,false]
	for i in range(mini(2,game.state.plates.size())):plate_placed[i]=bool(game.state.plates[i].base)
	if game.state.cash_due>0 and game.active():game.collect_cash()
	for receipt in game.state.meal_payments:
		var actor:Dictionary=receipt.get("actor",{})
		var food:Dictionary=receipt.get("food",{})
		if actor.is_empty() or food.is_empty():continue
		var v:=CharacterMotion.new_customer(actor,CUSTOMER_LANE_CENTER)
		v.voice=voice_for(actor);v.served=true;v.food=food.duplicate(true)
		v.discounted=receipt.get("discounted",false)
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
	return en if game.state.language == "en" else tr

func _process(delta: float) -> void:
	if not input_enabled:return
	clock += delta
	observe(delta)
	drag_display=drag_display.lerp(last_pos,1.0-exp(-27.0*maxf(0.0,delta)))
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
	cancel(pointer) # never commit a drag after a screen/coordinate change
	var geometry:=responsive_transform(size)
	field_scale=geometry.scale
	offset=geometry.offset
	zones.clear()
	queue_redraw()

func field_transform()->Transform2D:
	return Transform2D(Vector2(field_scale.x,0),Vector2(0,field_scale.y),offset)

func _draw() -> void:
	if game == null or size.x <= 0 or size.y <= 0:return
	var geometry:=responsive_transform(size)
	field_scale=geometry.scale
	offset=geometry.offset
	var sill:=offset.y+370.0*field_scale.y
	var worktop:=offset.y+390.0*field_scale.y
	var base:=offset.y+837.0*field_scale.y
	# Fill every pixel even if the device's aspect ratio adds decorative space.
	draw_set_transform(Vector2.ZERO)
	Art.full_window(self,size,sill)
	draw_set_transform_matrix(field_transform())
	zones.clear()
	var layout:=customer_layout()
	draw_departures(layout)
	draw_customers(layout)
	draw_security_scene(layout)
	draw_usta()
	draw_set_transform(Vector2.ZERO)
	Art.full_foreground(self,size,sill,worktop,base)
	draw_set_transform_matrix(field_transform())
	Decor.draw(self,game.state.engagement,W,H,game.state.language=="en")
	draw_counter()
	draw_security()
	draw_tutorial()
	draw_footer()
	draw_feedback_effects()
	draw_motion()
	draw_drag()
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
	style(Rect2(rect.position+Vector2(0,6),rect.size),Color("4c2319"),Color("5c271e"),17,3)
	style(rect,color.darkened(0.18),Color("ffe0a0"),17,4)
	var inset:=rect.grow(-7)
	style(inset,color,Color(color.lightened(0.36),0.72),12,2)
	style(Rect2(inset.position+Vector2(6,3),Vector2(inset.size.x-12,inset.size.y*0.24)),Color(1,1,1,0.12),Color.TRANSPARENT,6,0)
	txt(value,inset,fs,Color("fffff1"))

## Compact picture-first order cards, with integrated patience, price and selection.
func order_card_rect(cx:float,spacing:float)->Rect2:
	var width:=minf(345.0,spacing-14.0)
	return Rect2(cx-width*0.5,12,width,CARD_HEIGHT)

func draw_order_bubble(r:Rect2, recipe:Dictionary, selected:bool, payment_risk:bool=false, urgent:bool=false, ratio:float=1.0) -> void:
	var border:=Color("d84c3a").lerp(Color("ffad88"),roundf((0.35+0.35*sin(clock*7.5))*8.0)/8.0) if urgent else Color("e6a12b") if selected else Color("754026")
	var fill:=Color("fff5e9")
	var cx:=r.get_center().x
	style(Rect2(r.position+Vector2(0,5),r.size),Color(0.12,0.14,0.10,0.26),Color.TRANSPARENT,18,0)
	draw_colored_polygon(PackedVector2Array([Vector2(cx-16,r.end.y-3),Vector2(cx+16,r.end.y-3),Vector2(cx,r.end.y+15)]),border)
	style(r,fill,border,18,5 if urgent or selected else 2)
	draw_colored_polygon(PackedVector2Array([Vector2(cx-11,r.end.y-4),Vector2(cx+11,r.end.y-4),Vector2(cx,r.end.y+9)]),fill)
	var product_rect:=Rect2(r.position+Vector2(9,7),Vector2(91,85))
	var items:Array=recipe.items
	match str(recipe.get("kind","waffle")):
		"drink":
			if items.is_empty():atlas_sprite(TOPPINGS_B,5,17,product_rect)
			else:ingredient_sprite(str(items[0]),product_rect)
		"sundae":
			atlas_sprite(TOPPINGS_B,5,18,product_rect)
		_:
			Art.food(self,0,product_rect)
			draw_toppings(items,product_rect.get_center()+Vector2(0,2),22.0,0.50)
			if recipe.get("packed",false):
				atlas_sprite(TOPPINGS_B,5,19,Rect2(product_rect.position+Vector2(55,47),Vector2(36,36)))
	var icon_left:=r.position.x+105.0
	var icon_area:=r.end.x-icon_left-10.0
	var step:=minf(55.0,icon_area/maxf(1.0,float(items.size())))
	for j in range(items.size()):
		var ir:=Rect2(icon_left+j*step,r.position.y+8,step-2,step-2)
		# Whole fruit/portion imagery, not a duplicate stock container, where available.
		if not MotionArt.piece(self,str(items[j]),ir):
			ingredient_sprite(str(items[j]),ir)
	# Classic picture bubble, with visible vertical patience in its own lane.
	draw_line(Vector2(icon_left-7,r.position.y+13),Vector2(icon_left-7,r.end.y-13),Color("d8b18f"),2.0,true)
	if recipe.has("event"):txt("★",Rect2(icon_left,r.end.y-42,24,23),20,Color("b07a21"))
	if payment_risk or urgent:txt("!",Rect2(icon_left+26,r.end.y-42,25,23),22,Color("c14635"))
	if selected:txt("✓",Rect2(r.position.x+5,r.position.y+4,25,26),22,Color("258852"))

func draw_combo_card(r:Rect2,order:Dictionary,ratio:float,selected:bool)->void:
	var border:=Color("d84c3a").lerp(Color("ffad88"),roundf((0.35+0.35*sin(clock*7.5))*8.0)/8.0) if ratio<=RED_THRESHOLD else Color("e6a12b") if selected else Color("754026")
	style(r,Color("fff8e7"),border,14,4 if selected or ratio<=RED_THRESHOLD else 2)
	var parts:Dictionary=game.order_components(order)
	var delivered:Dictionary=order.get("delivered",{})
	var total:int=0
	var row_index:=0
	for key in parts:
		var rec:Dictionary=game.recipe(parts[key])
		var done:bool=delivered.has(key)
		total+=int(delivered[key].price) if done else int(rec.price)
		var row:=Rect2(r.position+Vector2(8,5+row_index*43),Vector2(r.size.x-16,41))
		style(row,Color("dcebd4") if done else Color("f1e3c7"),Color.TRANSPARENT,8,0)
		var icon:=Rect2(row.position+Vector2(1,0),Vector2(45,41))
		var item_plate:Dictionary={"base":true,"kind":rec.get("kind","waffle"),"items":rec.items,"packed":rec.get("packed",false)}
		draw_plate_food(item_plate,icon.get_center(),43)
		var items:Array=rec.items
		for j in range(items.size()):
			var ir:=Rect2(row.position+Vector2(49+j*32,5),Vector2(29,30))
			if not MotionArt.piece(self,str(items[j]),ir):ingredient_sprite(str(items[j]),ir)
		var marker:=Rect2(row.end.x-57,row.position.y+2,55,37)
		txt("✓" if done else "○",marker,26,Color("338451") if done else Color("947448"))
		row_index+=1
	var meter:=Rect2(r.position+Vector2(10,r.size.y-10),r.size-Vector2(100,r.size.y-5))
	style(meter,Color("ddd5c2"),Color.TRANSPARENT,3,0)
	if ratio>0:style(Rect2(meter.position,Vector2(meter.size.x*ratio,meter.size.y)),Color("d84c3a") if ratio<=RED_THRESHOLD else Color("409b70"),Color.TRANSPARENT,3,0)

func draw_customers(layout:Dictionary) -> void:
	var count:int=game.state.orders.size()
	var present:=false
	for order in game.state.orders:
		if int(order.id)==selected_order:present=true
	if not present:selected_order=-1
	if count==0:
		# Do not paint an arrival banner over the last customer eating/paying.
		return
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
			v.age=CharacterMotion.ENTER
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
	for e in entries:
		var order:Dictionary=e.order
		var cx:float=e.cx
		var ratio:float=e.ratio
		var selected:=selected_order==int(order.id)
		var bubble:=order_card_rect(cx,spacing)
		if not game.order_ready(order):
			continue
		if not str(order.get("side_recipe","")).is_empty():draw_combo_card(bubble,order,ratio,selected)
		else:draw_order_bubble(bubble,game.recipe(order.recipe),selected,order.get("kind","")=="nonpayer",ratio<=RED_THRESHOLD,ratio)
		if order.get("behavior","")=="vip":
			txt("★",Rect2(cx-30,322,60,44),38,GOLD)
		draw_patience(cx,float(e.lane.actor),ratio)
		# No lane shares a touch target with another player-facing order.
		hit("order",int(order.id),e.lane.rect)

func draw_patience(cx:float,actor:float,ratio:float)->void:
	var x:=cx+actor*0.5+4.0
	var r:=Rect2(x,136,25,132)
	style(r,Color("482c38"),Color("fff4df"),13,3)
	var inner:=r.grow(-5)
	var height:=inner.size.y*clampf(ratio,0.0,1.0)
	var fill:=Color("e9383a") if ratio<=RED_THRESHOLD else Color("ffd24a") if ratio<=0.45 else Color("52d72e")
	if height>1:
		style(Rect2(inner.position.x,inner.end.y-height,inner.size.x,height),fill,fill,7,0)
	if ratio<=RED_THRESHOLD:
		draw_arc(r.get_center(),17,0,TAU,28,Color(1,0.20,0.14,0.30+0.25*sin(clock*9.0)),3,true)
	txt("!" if ratio<=RED_THRESHOLD else "♥",Rect2(x-10,r.end.y-4,45,44),40,Color("e22637"))

func machine_light(center:Vector2,working:bool=false)->void:
	draw_circle(center,7,Color("243a38"))
	draw_circle(center,4,Color("a0f1a4") if working else Color("d3a469"))
	if working:draw_circle(center,11,Color(0.44,0.95,0.49,0.20))

func machine_base(r:Rect2,working:bool=false)->void:
	style(r,Color("39514e"),Color("c9aa76"),6,2)
	style(Rect2(r.position+Vector2(5,4),Vector2(maxf(1.0,r.size.x-10),5)),Color("a2b6ad"),Color.TRANSPARENT,2,0)
	machine_light(r.end-Vector2(13,r.size.y/2.0),working)

func coin_tag(c:Vector2,amount:int,active:bool)->void:
	style(Rect2(c-Vector2(34,15),Vector2(68,30)),Color("2b1a12") if active else Color(0.17,0.11,0.08,0.75),GOLD if active else Color("9b7a52"),14,2)
	draw_coin(c+Vector2(-17,0),9)
	txt(str(amount),Rect2(c+Vector2(-6,-15),Vector2(38,30)),18,CREAM)

func draw_bell(r:Rect2,active:bool)->void:
	var c:=r.get_center()+Vector2(0,6)
	var swing:=sin(clock*18.0)*0.25 if active else 0.0
	style(Rect2(c.x-56,r.position.y,74,10),Color("5b3a28"),Color.TRANSPARENT,3,0)
	draw_set_transform_matrix(field_transform()*Transform2D(swing,c+Vector2(0,-36)))
	var pts:=PackedVector2Array([Vector2(-38,62),Vector2(-28,22),Vector2(-14,-4),Vector2(14,-4),Vector2(28,22),Vector2(38,62)])
	draw_colored_polygon(pts,Color("f0b733") if active else Color("d9a22f"))
	draw_rect(Rect2(-44,58,88,10),Color("b47d1d"))
	draw_circle(Vector2(0,76),9,Color("8a5a12"))
	draw_line(Vector2(-18,8),Vector2(-24,46),Color(1,1,1,0.5),5)
	draw_set_transform_matrix(field_transform())

func draw_phone(r:Rect2,active:bool)->void:
	var shake:=Vector2(sin(clock*30.0)*3.0,0) if active else Vector2.ZERO
	var body:=Rect2(r.position+Vector2(0,22)+shake,Vector2(r.size.x,r.size.y-22))
	style(body,Color("d2453a") if active else Color("b83b31"),Color("6d1d18"),14,3)
	style(Rect2(r.position+Vector2(10,4)+shake,Vector2(r.size.x-20,30)),Color("2e2a2a"),Color("111111"),12,2)
	for k in range(9):draw_circle(body.position+Vector2(26+(k%3)*26,30+floori(k/3.0)*26),7,CREAM)

## Security is handled with wall objects: bell = alarm, phone = municipal
## support. Each shows its price as a small coin tag; no text buttons.
func draw_security() -> void:
	var incident:Dictionary=game.state.incident
	var kind:String=incident.get("kind","")
	var nonpayer:bool=game.pending_nonpayer()>=0
	var thief:=kind=="thief"
	var support:=kind=="payment" or nonpayer
	draw_bell(BELL_RECT,thief)
	coin_tag(Vector2(BELL_RECT.get_center().x,BELL_RECT.end.y-2),game.alarm_cost(),thief and game.state.gold>=game.alarm_cost())
	draw_phone(PHONE_RECT,support)
	coin_tag(Vector2(PHONE_RECT.get_center().x,PHONE_RECT.end.y+6),game.municipal_cost(),support and game.state.gold>=game.municipal_cost())
	hit("incident","alarm",BELL_RECT)
	hit("incident","municipal",PHONE_RECT)
	var risk_r:=RISK_RECT
	if thief or support or kind=="help":
		style(risk_r,Color(0.35,0.22,0.16,0.92),Color("e8ae70"),14,2)
		portrait_sprite(27 if thief else 25 if kind=="help" else 26,Rect2(risk_r.position+Vector2(6,6),Vector2(88,88)))
		if kind=="help":
			coin_tag(risk_r.position+Vector2(156,52),game.help_cost(),game.state.gold>=game.help_cost())
			hit("incident","help",risk_r)
		elif not kind.is_empty():
			progress(Rect2(risk_r.position+Vector2(104,44),Vector2(104,18)),float(incident.get("time",0))/maxf(1.0,float(incident.get("max_time",1))),Color("e35d51"))
	var response:=character_motion.resolution_pose()
	if not response.is_empty() and kind.is_empty() and not nonpayer:
		var action:String=response.action
		var loss:bool=action in ["stolen","unpaid"]
		style(risk_r,Color(0.35,0.22,0.16,0.92),Color("e8ae70"),14,2)
		txt("−"+str(response.amount)+" G" if loss else "✓",risk_r.grow(-7),40,Color("ffad94") if loss else Color("c9f6a7"))

func draw_counter() -> void:
	# Full physical wooden surface, no nested menu or ingredient pages.
	draw_bowl()
	draw_irons()
	draw_ingredients()
	draw_melter()
	draw_plate_stack()
	draw_plates()
	draw_special_stations()
	draw_trash()
	draw_cutting_board()

func outlined(text:String,center:Vector2,font_size:int,color:Color,outline:int=10)->void:
	var font:=get_theme_default_font()
	var w_:=font.get_string_size(text,HORIZONTAL_ALIGNMENT_LEFT,-1,font_size).x
	var pos:=center+Vector2(-w_*0.5,font_size*0.35)
	draw_string_outline(font,pos,text,HORIZONTAL_ALIGNMENT_LEFT,-1,font_size,outline,Color(0.20,0.09,0.04,0.95))
	draw_string(font,pos,text,HORIZONTAL_ALIGNMENT_LEFT,-1,font_size,color)

## The usta stands at the left screen edge behind the worktop (the counter
## foreground covers the lower body), so it never takes counter space.
func draw_usta()->void:
	var r:=USTA_RECT
	var bob:=sin(clock*2.1)*4.0
	var angle:=sin(clock*0.9)*0.015
	if usta_action>0.0:
		var u:=1.0-usta_action/0.6
		angle=sin(u*PI)*0.16
		bob-=sin(u*PI)*10.0
	elif usta_mood=="happy":
		bob-=absf(sin(clock*12.0))*12.0
	elif usta_mood=="sad" or alert_active:
		angle=sin(clock*16.0)*0.03
	var pivot:=Vector2(r.position.x+r.size.x*0.5,r.end.y)
	draw_set_transform_matrix(field_transform()*Transform2D(angle,pivot+Vector2(0,bob)))
	sprite(3,Rect2(-r.size.x*0.5,-r.size.y,r.size.x,r.size.y))
	draw_set_transform_matrix(field_transform())

func find_zone(kind:String,id:Variant=null)->Rect2:
	for z in zones:
		if z.kind==kind and (id==null or z.id==id):return z.rect
	return Rect2()

func first_free_plate()->int:
	for i in range(game.state.plates.size()):
		if plate_ready_for_base(i):return i
	return -1

func plate_ready_for_base(i:int)->bool:
	return i>=0 and i<game.state.plates.size() and bool(plate_placed[i]) and not game.state.plates[i].base

## Tutorial: one title, then a pulsing ring on the next real step's object.
func tutorial_target()->Rect2:
	if not game.tutorial_active():return Rect2()
	if str(game.state.tutorial)=="serve":
		for order in game.state.orders:
			if game.order_ready(order):return find_zone("order",int(order.id))
		return Rect2()
	var rec:Dictionary=game.tutorial_recipe()
	for i in range(game.state.plates.size()):
		var plate:Dictionary=game.state.plates[i]
		if plate.base and plate.get("kind","waffle")=="waffle":
			for id in rec.get("items",[]):
				if not id in plate.items:
					var item:Dictionary=game.ingredient(str(id))
					if int(game.state.stock.get(id,0))<=0 and item.get("group","")=="fruit" and not game.board_id().is_empty():
						return find_zone("cut_board",0)
					return find_zone("ingredient",id)
			return Rect2()
	var phases:Array=game.state.irons.map(func(x):return str(x.phase))
	var has_plate:=first_free_plate()>=0
	if "ready" in phases or "cooking" in phases:
		if not has_plate:return PLATE_STACK_RECT
		return find_zone("iron",phases.find("ready")) if "ready" in phases else find_zone("iron",phases.find("cooking"))
	if "burnt" in phases:return find_zone("iron",phases.find("burnt"))
	if "batter" in phases:return find_zone("iron",phases.find("batter"))
	if int(game.state.batter)>0:return find_zone("iron",max(0,phases.find("empty")))
	return find_zone("bowl",0)

func draw_tutorial()->void:
	if not game.tutorial_active():return
	if str(game.state.tutorial)=="prep":
		outlined(t("Bir Waffle Yap","Make a Waffle"),Vector2(W*0.5,96),70,Color("fff8ea"),14)
	var r:=tutorial_target()
	if r.size==Vector2.ZERO:return
	var c:=r.get_center()
	var rad:=clampf(maxf(r.size.x,r.size.y)*0.55,48.0,150.0)
	var pulse:=0.5+0.5*sin(clock*5.0)
	draw_arc(c,rad+pulse*8.0,0,TAU,64,Color(1,1,1,0.55+0.4*pulse),6,true)
	draw_arc(c,rad+18.0+pulse*10.0,0,TAU,64,Color(1,1,1,0.25*pulse),4,true)

func draw_plate_stack()->void:
	var r:=PLATE_STACK_RECT
	draw_contact_shadow(r.get_center()+Vector2(0,52),Vector2(86,18),0.22)
	for k in range(3):
		Art.prop(self,4,Rect2(r.position+Vector2(4,30-k*13),Vector2(r.size.x-8,r.size.y-40)))
	hit("plate_stack",0,r)

func draw_trash()->void:
	var r:=TRASH_RECT
	draw_contact_shadow(r.get_center()+Vector2(0,58),Vector2(48,12),0.22)
	atlas_sprite(TOPPINGS_B,5,24,r)
	if game.owned("auto_waste"):machine_light(r.position+Vector2(r.size.x-14,r.size.y-18),machine_flashes.has("waste"))
	hit("discard_plate",0,r)

func draw_melter()->void:
	var r:=MELTER_RECT
	draw_contact_shadow(r.get_center()+Vector2(0,104),Vector2(82,18),0.24)
	atlas_sprite(TOPPINGS_B,5,22,r)
	var id:String=game.melter_id()
	if not id.is_empty():
		var left:=float(game.state.melter.get("time",0.0))
		progress(Rect2(r.position+Vector2(30,r.size.y-14),Vector2(r.size.x-60,12)),1.0-left/Model.MELT_SECONDS,GOLD)
		draw_steam(r.position+Vector2(r.size.x*0.48,40),"cooking",3)
	# raw chocolate blocks waiting next to the melter
	for k in range(2):
		var b:=Rect2(r.position+Vector2(-34+k*16,r.size.y-58-k*12),Vector2(42,26))
		style(b,Color("5a3020"),Color("2f170e"),5,2)
		draw_line(b.position+Vector2(14,3),b.position+Vector2(14,23),Color("7b4630"),2)
		draw_line(b.position+Vector2(28,3),b.position+Vector2(28,23),Color("7b4630"),2)
	hit("melter",0,r)

func draw_popups()->void:
	for p in popups:
		var u:=clampf(float(p.age)/1.4,0.0,1.0)
		var col:Color=p.color
		col.a=1.0-smoothstep(0.65,1.0,u)
		outlined(str(p.text),Vector2(p.pos)-Vector2(0,u*70.0),int(lerpf(40,62,minf(1.0,u*4.0))),col,9)

func draw_whole_fruit(id:String,c:Vector2,diameter:float)->void:
	var i:=RAW_FRUIT_IDS.find(id)
	if i>=0:
		var cell:=RAW_FRUIT.get_size()/Vector2(5,4)
		var region:=Rect2(Vector2(i%5,floori(i/5.0))*cell,cell)
		Art.fit_region(self,RAW_FRUIT,region,Rect2(c-Vector2.ONE*diameter/2.0,Vector2.ONE*diameter),Color.WHITE,true)
	else:draw_piece(id,c,diameter)

func draw_cut_fruit(id:String,c:Vector2,diameter:float,cuts:int)->void:
	for n in range(clampi(cuts+1,2,4)):
		draw_piece(id,c+Vector2((n-float(cuts)/2.0)*diameter*0.48,sin(n*2.2)*diameter*0.18),diameter)

func draw_cutting_board() -> void:
	if game.owned("auto_fruit"):
		draw_contact_shadow(Vector2(174,801),Vector2(116,19),0.23)
		atlas_sprite(TOPPINGS_B,5,21,Rect2(54,657,252,155))
		machine_base(Rect2(62,792,236,26),machine_flashes.has("fruit"))
		if equipment_motion.active("slice"):
			var data:=equipment_motion.payload("slice")
			var refilled:=str(data.get("id",""))
			if not refilled.is_empty():draw_cut_fruit(refilled,Motion.arc(Vector2(173,747),Vector2(274,781),equipment_motion.progress("slice"),12),38,2)
		hit("cut_board",0,Rect2(35,670,290,151))
		return
	MotionArt.tool(self,2,Rect2(35,670,286,151),Color.WHITE,true)
	var id:String=game.board_id()
	var cuts:int=int(game.state.fruit_work.get(id,0))
	var ready:bool=game.fruit_ready()
	var center:=Vector2(139,743)
	var moving:bool=pointer!=-2 and origin.get("kind","")=="cut_board" and ready and not cut_gesture and max_displacement>35
	var p:=equipment_motion.progress("slice")
	var slicing:=equipment_motion.active("slice")
	if not id.is_empty() and not moving:
		if cuts==0:draw_whole_fruit(id,center,99)
		else:draw_cut_fruit(id,center,48,cuts)
	elif slicing and not moving:
		var data:=equipment_motion.payload("slice")
		draw_cut_fruit(str(data.id),Motion.arc(data.get("from",center),center,clampf(p/0.3,0.0,1.0),19),42,2)
	var cut:=sin(clampf((p-0.12)/0.60,0.0,1.0)*PI) if slicing else 0.0
	var knife_held:bool=pointer!=-2 and cut_gesture and travel>8
	if not knife_held:rotated_tool(3,Vector2(235,716)+Vector2(-61,22)*cut,Vector2(130,73) if game.owned("fruit_fast") else Vector2(112,64),-0.36+0.44*cut)
	if slicing and game.state.engagement.quality!="low":
		rotated_tool(11,Vector2(273,720)+Vector2(-61,22)*cut,Vector2(57,48),-0.32)
	if not id.is_empty():
		progress(Rect2(60,826,236,14),float(cuts)/game.slice_goal(),Color("84ce80"))
	hit("cut_board",0,Rect2(35,670,290,151))
	if not id.is_empty():
		if not ready:hit("knife",0,Rect2(210,679,83,80))
		var clear_rect:=Rect2(270,780,46,34)
		badge("×",clear_rect,Color("875235"),22)
		hit("board_clear",0,clear_rect)

func rotated_tool(i:int,c:Vector2,dimensions:Vector2,angle:float,tint:Color=Color.WHITE)->void:
	# Rotation is in logical counter coordinates, always restore the field transform.
	draw_set_transform_matrix(field_transform()*Transform2D(angle,c))
	MotionArt.tool(self,i,Rect2(-dimensions/2.0,dimensions),tint)
	draw_set_transform_matrix(field_transform())

func draw_piece(id:String,c:Vector2,diameter:float,tint:Color=Color.WHITE)->void:
	var item:Dictionary=game.ingredient(id)
	if item.is_empty():return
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
	var mixing:bool=equipment_motion.active("mix") or (pointer!=-2 and origin.get("kind","")=="bowl" and last_pos.distance_to(Vector2(122,540))<100 and travel>12)
	var a:=equipment_motion.progress("mix")*TAU*2.0 if equipment_motion.active("mix") else clock*14.0
	var swish:=Vector2(cos(a)*12,sin(a)*7) if mixing else Vector2.ZERO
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
		MotionArt.effect(self,0,Rect2(27,455,188,168))
		rotated_tool(1,Vector2(139,504)+swish,Vector2(136,136),sin(a)*0.20 if mixing else -0.09)
	if mixing:
		draw_arc(Vector2(122,541),36,a,a+3.2,22,Color(1.0,0.93,0.69,0.60),2.5,true)
	# Batter portions are shown as small dollops, not numbers.
	for n in range(game.batter_cap()):
		var dot:=Vector2(122+(n-(game.batter_cap()-1)*0.5)*30,636)
		draw_circle(dot,10,Color("f4d79a") if n<int(game.state.batter) else Color(0.25,0.15,0.10,0.35))
		draw_arc(dot,10,0,TAU,16,Color("9b6a3a"),2,true)
	hit("bowl",0,r)

func draw_irons() -> void:
	for i in range(game.state.irons.size()):
		var r:=Rect2(224+i*197,397,193,270)
		var iron:Dictionary=game.state.irons[i]
		var phase:String=iron.phase
		var lid:=equipment_motion.opening(i,phase)
		var pose:=MotionArt.hinge_pose(r,lid)
		draw_contact_shadow(Vector2(r.position.x+96.5,r.position.y+208),Vector2(80,16),0.27)
		MotionArt.iron_body(self,pose)
		var dragging_iron:bool=pointer!=-2 and origin.get("kind","")=="iron" and int(origin.id)==i and max_displacement>18 and phase=="ready"
		var pour_key:="pour:"+str(i)
		if phase in ["batter","cooking","ready","burnt"] and not dragging_iron:
			var c:=Vector2(r.position.x+96.5,r.position.y+143)
			var state:=2 if phase in ["batter","cooking"] else 1 if phase=="burnt" else 0
			var fill:=Motion.tween_curve((equipment_motion.progress(pour_key)-0.28)/0.45) if state==2 else 1.0
			if fill>0.01:
				var size_:=Vector2(124,54)*lerpf(0.22,1.0,fill)
				Art.food(self,state,Rect2(c-size_/2.0,size_),Color.WHITE,true)
		MotionArt.iron_lid(self,pose)
		var tier:int=game.equipment_tier("cook")
		if tier>0:
			# A fitted controller (and a larger pro face) becomes part of the
			# physical cooking machine rather than a floating upgrade badge.
			var face:=Rect2(r.position+Vector2(42,190),Vector2(109,24))
			if tier>=3:face=Rect2(r.position+Vector2(19,186),Vector2(156,28))
			machine_base(face,phase=="cooking" or phase=="ready")
		if phase in ["cooking","ready","burnt"]:
			draw_steam(Vector2(r.position.x+96.5,r.position.y+135),phase,i)
		if equipment_motion.active("clean:"+str(i)):
			var u:=equipment_motion.progress("clean:"+str(i))
			rotated_tool(9,Vector2(r.position.x+45+112*u,r.position.y+139),Vector2(85,44),-0.2)
		var color:=GREEN if phase=="ready" else Color("d95340") if phase=="burnt" else GOLD
		progress(Rect2(r.position+Vector2(16,218),Vector2(161,15)),1.0 if phase=="ready" else float(iron.elapsed)/game.cook_time(),color)
		hit("iron",i,r)

func draw_steam(c:Vector2,phase:String,index:int)->void:
	var quality:String=game.state.engagement.quality
	var count:=2 if quality=="low" else 3 if quality=="medium" else 5
	for n in range(count):
		var u:=fposmod(clock*0.75+float(n)/count+0.17*index,1.0)
		var x:=float(n-(count-1)/2.0)*16.0+sin(u*TAU+n)*12.0
		var center:=c+Vector2(x,-26-u*92)
		var dimensions:=Vector2(29+u*13,42+u*24)
		var alpha:=sin(u*PI)*(0.34 if phase=="ready" else 0.48)
		var tint:=Color(0.35,0.31,0.27,alpha) if phase=="burnt" else Color(1.0,0.98,0.94,alpha)
		MotionArt.effect(self,2+n%2,Rect2(center-dimensions/2.0,dimensions),tint)

func draw_special_stations() -> void:
	var entries:Array=[["drink","shake_station",17,t("İçecek","Drink")],["sundae","ice_station",18,t("Dondurma","Sundae")],["pack","pack_station",19,t("Paketle","Pack")]]
	for i in range(entries.size()):
		var item:Array=entries[i]
		if not game.owned(item[1]):continue
		var r:=PACK_RECT if item[0]=="pack" else Rect2(1292+i*126,522,122,118)
		var station:String=["shake","ice","pack"][i]
		var automatic:bool=game.equipment_tier(station)>=2
		draw_contact_shadow(r.get_center()+Vector2(0,50),Vector2(50,11),0.2)
		atlas_sprite(TOPPINGS_B,5,int(item[2]),r)
		if automatic:
			machine_base(Rect2(r.position+Vector2(10,r.size.y-18),Vector2(r.size.x-20,17)),machine_flashes.has(item[0]))
		hit("station",item[0],r)

func ingredient_rect(index: int) -> Rect2:
	return Rect2(622.0+float(index)*121.0,398.0,117.0,104.0)

func draw_ingredients() -> void:
	var items:=visible_ingredients()
	for i in range(mini(items.size(),Model.MENU_LIMIT)):
		var r:=ingredient_rect(i)
		var item:Dictionary=items[i]
		var id:String=item.id
		var stock:int=int(game.state.stock.get(id,0))
		var cap:int=game.stock_cap()
		var group:String=item.group
		var pump:bool=game.owned("spread_pump") and group=="spread" or game.owned("sauce_pump") and group=="sauce"
		draw_contact_shadow(r.get_center()+Vector2(0,42),Vector2(54,11),0.18)
		if game.owned("large_bins"):
			machine_base(Rect2(r.position+Vector2(3,80),Vector2(r.size.x-6,20)),machine_flashes.has("stock:"+id))
		var inner:=Rect2(r.position+Vector2(12,22),Vector2(r.size.x-24,r.size.y-44))
		if stock>0:
			ingredient_sprite(id,r,Color.WHITE)
			if stock<cap:
				# Lower contents: cover the top part of the tray with its empty steel.
				var gone:=1.0-float(stock)/float(cap)
				style(Rect2(inner.position,Vector2(inner.size.x,inner.size.y*gone)),Color(0.43,0.47,0.46,0.88),Color.TRANSPARENT,7,0)
		else:
			style(Rect2(r.position+Vector2(6,16),r.size-Vector2(12,30)),Color("8a918d"),Color("d2d6ca"),12,4)
			style(inner,Color("4d5651"),Color("9aa59f"),9,2)
		if pump:
			atlas_sprite(TOPPINGS_B,5,22 if group=="spread" else 23,Rect2(r.position+Vector2(64,-14),Vector2(60,70)))
			machine_light(r.position+Vector2(104,58),machine_flashes.has("stock:"+id))
		if machine_flashes.has("stock:"+id):
			draw_arc(r.get_center(),56,0,TAU,24,Color("99e39a"),3,true)
		if not game.unlocked(item):continue
		hit("ingredient",id,r)

func plate_rect(i:int) -> Rect2:
	return Rect2(632,671,345,160) if i==0 else Rect2(990,671,277,160)

func draw_plate_food(plate:Dictionary,center:Vector2,diameter:float,tint:Color=Color.WHITE,plate_index:int=-1) -> void:
	if not plate.get("base",false):return
	if plate_index>=0 and equipment_motion.active("special:"+str(plate_index)):
		var u:=equipment_motion.progress("special:"+str(plate_index))
		diameter*=lerpf(0.35,1.0,Motion.tween_curve(u))+0.08*sin(u*PI)
		center-=Vector2(0,sin(u*PI)*15.0)
	var target:=Rect2(center-Vector2.ONE*diameter/2.0,Vector2.ONE*diameter)
	if plate.get("packed",false):
		var channel:="pack:"+str(plate_index)
		if plate_index>=0 and equipment_motion.active(channel):
			var p:=equipment_motion.progress(channel)
			var from:Vector2=equipment_motion.payload(channel).get("station",center)
			var travel_:float=Motion.tween_curve((p-0.72)/0.28)
			var position_:=Motion.arc(from,center,travel_,20)
			draw_packing(plate,position_,diameter*lerpf(0.79,1.0,travel_) if from!=center else diameter,clampf(p/0.75,0.0,1.0) if from!=center else p,tint)
		else:
			MotionArt.tool(self,10,target,tint)
			draw_box_logo(center,diameter,tint)
	elif plate.get("kind","waffle")=="drink":
		if plate.items.is_empty():atlas_sprite(TOPPINGS_B,5,17,target,tint)
		else:ingredient_sprite(str(plate.items[0]),target,tint)
	elif plate.get("kind","waffle")=="sundae":
		var ice:Array=plate.items.filter(func(id):return game.ingredient(id).get("group","")=="ice")
		if ice.is_empty():atlas_sprite(TOPPINGS_B,5,18,target,tint)
		else:ingredient_sprite(str(ice[0]),target,tint)
		for j in range(plate.items.size()):
			var id:String=plate.items[j]
			if not id in ice:draw_piece(id,center+Vector2((j-1)*diameter*0.12,-diameter*0.15),diameter*0.16,tint)
	else:
		Art.food(self,0,target,tint)
		draw_toppings(plate.items,center,diameter*0.24,diameter/160.0,tint.a,plate_index,plate.get("sauce_paths",{}))

func draw_box_logo(center:Vector2,diameter:float,tint:Color)->void:
	var logo:=Vector2(diameter*0.42,diameter*0.36)
	Art.fit_region(self,CLASSIC_SIGN,Rect2(Vector2.ZERO,CLASSIC_SIGN.get_size()),Rect2(center-logo*0.5+Vector2(0,diameter*0.04),logo),tint)

func draw_packing(plate:Dictionary,center:Vector2,diameter:float,p:float,tint:Color)->void:
	if p>=0.94:
		MotionArt.tool(self,10,Rect2(center-Vector2.ONE*diameter/2.0,Vector2.ONE*diameter),tint)
		draw_box_logo(center,diameter,tint)
		return
	var scale_:=diameter/141.0
	var box_center:=center+Vector2(0,12)*scale_
	var base:=Rect2(box_center-Vector2(66,27)*scale_,Vector2(132,72)*scale_)
	Art.fit_region(self,Art.WAFFLE_STATES,MotionArt.BOX_BASE,base,tint,true)
	# The decorated waffle settles into the box before the lid folds around its hinge.
	var food_c:=box_center-Vector2(0,14*(1-Motion.tween_curve(p/0.30)))*scale_
	Art.food(self,0,Rect2(food_c-Vector2(47,28)*scale_,Vector2(94,56)*scale_),tint,true)
	draw_toppings(plate.items,food_c,25*scale_,0.58*scale_,tint.a,-1,plate.get("sauce_paths",{}))
	var closing:=Motion.tween_curve((p-0.36)/0.64)
	var extension:=lerpf(-65.0,65.0,closing)*scale_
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
		# The paid transfer upgrade adds a physical roller support beneath each plate.
		if game.owned("tray_auto"):
			var rail:=Rect2(c-Vector2(132,61),Vector2(264,135))
			machine_base(rail,machine_flashes.has("tray:"+str(i)))
			for n in range(6):
				var x:=rail.position.x+15+n*47
				style(Rect2(x,rail.position.y+5,9,rail.size.y-10),Color("7d9993"),Color("c0ccbb"),3,1)
		if plate.base:plate_placed[i]=true
		if not bool(plate_placed[i]) and not flight_motion.flights.has("place:"+str(i)):
			# Empty work spot: a faint chalk outline, waiting for a plate from the stack.
			var spot:=PackedVector2Array()
			for k in range(41):spot.append(c+Vector2(cos(TAU*k/40.0)*112,sin(TAU*k/40.0)*60))
			draw_polyline(spot,Color(1,0.96,0.86,0.35),3,true)
			hit("plate",i,r)
			continue
		# Real plate sprite with an unobtrusive, physical selection rim.
		draw_contact_shadow(c+Vector2(0,48),Vector2(110,25),0.24)
		Art.prop(self,4,Rect2(c-Vector2(141,84),Vector2(282,168)))
		if selected_plate==i:
			var ellipse:=PackedVector2Array()
			for k in range(65):
				var angle:=TAU*float(k)/64.0
				ellipse.append(c+Vector2(cos(angle)*110,sin(angle)*79))
			draw_polyline(ellipse,Color("ffe0a2"),3,true)
		var dragging:bool=pointer!=-2 and origin.get("kind","")=="plate" and int(origin.id)==i and max_displacement>18
		var transferring:bool=flight_motion.has_plate(i,"base") and plate.items.is_empty()
		var returning:=flight_motion.has_plate(i,"return_plate")
		if not dragging and not transferring and not returning:draw_plate_food(plate,c,153.0,Color.WHITE,i)
		hit("plate",i,r)

func draw_toppings(items:Array,center:Vector2,rad:float,marker_scale:float=1.0,alpha:float=1.0,plate_index:int=-1,paths:Dictionary={}) -> void:
	# The visible layer follows the current animation progress; the recipe was already
	# committed once by GameState. Static order/drag previews use complete portions.
	var signature:=str(items)
	if not topping_order_cache.has(signature):
		var ordered_items:Array=items.duplicate()
		ordered_items.sort_custom(func(a,b):return int(game.ingredient(a).group=="extra")-int(game.ingredient(a).group in ["spread","sauce"])<int(game.ingredient(b).group=="extra")-int(game.ingredient(b).group in ["spread","sauce"]))
		if topping_order_cache.size()>=MAX_TOPPING_CACHE:topping_order_cache.erase(topping_order_cache.keys()[0])
		topping_order_cache[signature]=ordered_items
	var ordered:Array=topping_order_cache[signature]
	for j in range(ordered.size()):
		var id:String=ordered[j]
		var item:Dictionary=game.ingredient(id)
		if item.is_empty():continue
		var color:=Color(Color.html(item.color),alpha)
		var key:="topping:"+str(plate_index)+":"+id
		var u:=equipment_motion.progress(key) if plate_index>=0 else 1.0
		if item.group in ["spread","sauce"]:
			var path:Array=paths.get(id,[])
			if path.size()>=2:
				# A recorded swipe was already visible in the live preview.
				draw_sauce_path(path,center,rad,marker_scale,color)
			else:
				var count:=clampi(floori(Motion.tween_curve((u-0.15)/0.75)*25),0,25)
				if count<2:continue
				var points:Array=[]
				for k in range(count):
					points.append([-1.0+2.0*k/24.0,sin(k*0.72+j)*0.46])
				draw_sauce_path(points,center,rad,marker_scale,color)
		else:
			var total:=5 if item.group!="extra" else 10
			for k in range(total):
				var a:=k*TAU/float(total)+j*1.31
				var landing:=center+Vector2(cos(a),sin(a)*0.73)*rad*(0.55+0.31*(k%2))
				var delay:=0.27+0.18*float(k)/maxf(1.0,float(total-1))
				var arrive:=clampf((u-delay)/0.54,0.0,1.0)
				if arrive<=0.0:continue
				var c:=landing-Vector2(0,(1.0-Motion.tween_curve(arrive))*35.0*marker_scale)
				var diameter:=(23.0 if item.group!="extra" else 10.0)*marker_scale
				draw_piece(id,c,diameter,Color(1,1,1,alpha))

func draw_sauce_path(path:Array,center:Vector2,rad:float,marker_scale:float,color:Color)->void:
	if path.is_empty():return
	var pts:=PackedVector2Array()
	for pt in path:pts.append(center+Vector2(float(pt[0]),float(pt[1])*0.75)*rad)
	if pts.size()==1:
		draw_circle(pts[0],5*marker_scale,color)
		return
	draw_polyline(pts,color.darkened(0.16),13*marker_scale,true)
	draw_polyline(pts,color,10*marker_scale,true)
	draw_polyline(pts,color.lightened(0.28),2.8*marker_scale,true)

func draw_footer() -> void:
	if toast_time<=0.0:return
	badge(toast,Rect2(40,857,W-80,36),Color("337b48") if toast_ok else Color("913e32"),22)

func draw_feedback_effects() -> void:
	for i in range(game.state.irons.size()):
		var key:="pour:"+str(i)
		if equipment_motion.active(key):
			var u:=equipment_motion.progress(key)
			var data:=equipment_motion.payload(key)
			var from:Vector2=data.get("from",Vector2(122,520))
			var target:=Vector2(321+i*197,540)
			var tip:=target+Vector2(-9,-76)
			var pos:=Motion.arc(from,tip,clampf(u/0.29,0.0,1.0),27)
			var tilt:=sin(clampf((u-0.20)/0.71,0.0,1.0)*PI)*-0.93
			if u>0.26 and u<0.83:
				draw_batter_stream(pos+Vector2(-16,12),target,u)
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
		if item.group in ["spread","sauce"] and p<0.92 and not game.state.plates[i].get("sauce_paths",{}).has(id):
			var x:=lerpf(-35,35,Motion.tween_curve((p-0.1)/0.82))
			var onto:=c+Vector2(x,sin(p*16)*13)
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
	draw_popups()
	if sparkle_time>0.0:
		var age:=0.7-sparkle_time
		for i in range(3 if game.state.engagement.quality=="low" else 9):
			var p:=sparkle_position+Vector2(cos(i*TAU/7.0)*age*110.0,-age*120.0+sin(i*TAU/7.0)*age*60.0)
			draw_circle(p,6.0+2.0*sin(age*11+i),Color(1.0,0.81,0.35,sparkle_time/0.7))

func draw_batter_stream(from:Vector2,to:Vector2,u:float)->void:
	var points:=PackedVector2Array()
	var count:=8 if game.state.engagement.quality=="low" else 15
	for k in range(count+1):
		var f:=float(k)/count
		var c:=from.lerp(to,f)+Vector2(sin(f*PI*2+clock*13)*3.0*sin(f*PI),0)
		points.append(c)
	var width:=lerpf(6,15,sin(clampf((u-0.26)/0.57,0.0,1.0)*PI))
	draw_polyline(points,Color("cc9e57"),width+3,true)
	draw_polyline(points,Color("f7d99b"),width,true)
	draw_polyline(points,Color("fff0c7"),maxf(2.0,width*0.24),true)

func draw_contact_shadow(center:Vector2,radii:Vector2,opacity:float)->void:
	var quality:String=game.state.engagement.quality
	var layers:=1 if quality=="low" else 2 if quality=="medium" else 3
	var steps:=16 if quality=="low" else 24
	if not shadow_units.has(steps):
		var unit:=PackedVector2Array()
		for k in range(steps):
			var a:=float(k)*TAU/float(steps)
			unit.append(Vector2(cos(a),sin(a)))
		shadow_units[steps]=unit
	var unit:PackedVector2Array=shadow_units[steps]
	for j in range(layers):
		var points:=PackedVector2Array()
		var scale_:=1.0+float(j)*0.15
		for vertex in unit:points.append(center+vertex*radii*scale_)
		draw_colored_polygon(points,Color(0.19,0.09,0.06,opacity/float(layers)))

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
			"base","return_iron":Art.food(self,0,Rect2(c-Vector2(70,70)*scale_,Vector2(140,140)*scale_),tint)
			"return_ingredient":draw_portion(str(f.payload.id),c,42*scale_)
			"fruit_transfer":draw_cut_fruit(str(f.payload.id),c,37*scale_,game.slice_goal())
			"return_raw":draw_whole_fruit(str(f.payload.id),c,68*scale_)
			"return_bowl":draw_ladle(c)
			"payment":
				for i in range(3):draw_coin(c+Vector2((i-1)*20,sin(clock*9+i)*4),14)
			"usta_throw":draw_portion(str(f.payload.id),c,34*scale_)
			"usta_block":
				var b:=Rect2(c-Vector2(21,13),Vector2(42,26))
				style(b,Color("5a3020"),Color("2f170e"),5,2)
			"melt_pour":draw_portion(str(f.payload.id),c,30*scale_)
			"place_plate":Art.prop(self,4,Rect2(c-Vector2(141,84),Vector2(282,168)))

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
		Art.food(self,0,Rect2(c-Vector2(75,75),Vector2(150,150)))
	elif kind=="ingredient":
		if target.get("kind","")=="cut_board" and game.ingredient(str(origin.id)).group=="fruit":draw_whole_fruit(str(origin.id),c,69)
		else:draw_portion(str(origin.id),c,43)
	elif kind=="prep" and game.ingredient(str(origin.id)).get("group","")=="fruit":draw_whole_fruit(str(origin.id),c,69)
	elif kind=="cut_board" and game.fruit_ready() and not cut_gesture:draw_cut_fruit(game.board_id(),c,37,game.slice_goal())
	if cut_gesture:
		rotated_tool(3,drag_display+Vector2(33,-22),Vector2(120,73),0.15)
	elif kind=="cash_coins":
		for i in range(3):draw_coin(c+Vector2(i*17-17,0),13)
	elif kind=="station" and origin.id in ["drink","sundae"]:
		atlas_sprite(TOPPINGS_B,5,17 if origin.id=="drink" else 18,Rect2(c-Vector2(48,48),Vector2(96,96)))
	if kind=="ingredient" and sauce_plate>=0 and not sauce_trace.is_empty():
		draw_sauce_path(sauce_trace,plate_rect(sauce_plate).get_center(),153.0*0.24,153.0/160.0,Color.html(game.ingredient(str(origin.id)).color))
	elif kind=="bowl":draw_ladle(c)

func relevant_drop(source:Dictionary,target:Dictionary)->bool:
	if source.is_empty() or target.is_empty():return false
	match str(source.kind):
		"bowl":return target.kind=="iron"
		"iron":return target.kind=="plate" or (target.kind=="iron" and source.id==target.id)
		"ingredient":return target.kind in ["plate","cut_board","melter"]
		"plate_stack":return target.kind=="plate"
		"prep":return target.kind=="cut_board"
		"cut_board":return target.kind in ["cut_board","ingredient","prep"]
		"plate":return target.kind in ["order","discard_plate"] or (target.kind=="station" and target.id=="pack")
		"knife":return target.kind in ["knife","cut_board"]
		"cash_coins":return target.kind=="cash"
		"station":return target.kind=="plate" and source.id in ["drink","sundae"]
	return false

func drop_status(source:Dictionary,target:Dictionary)->String:
	if not relevant_drop(source,target):return "none"
	if not game.active():return "blocked"
	match str(source.kind):
		"bowl":
			var i:=int(target.id)
			return "valid" if i>=0 and i<game.state.irons.size() and game.state.batter>0 and game.state.irons[i].phase=="empty" else "blocked"
		"iron":
			var i:=int(source.id);var p:=int(target.id)
			if target.kind=="iron":return "valid" if game.state.irons[i].phase=="batter" else "blocked"
			return "valid" if i>=0 and i<game.state.irons.size() and plate_ready_for_base(p) and game.state.irons[i].phase=="ready" else "blocked"
		"ingredient":
			var id:=str(source.id)
			var item:Dictionary=game.ingredient(id)
			if item.is_empty():return "blocked"
			var group:String=item.group
			if target.kind=="cut_board":return "valid" if game.can_begin_fruit(id) else "blocked"
			if target.kind=="melter":return "valid" if game.can_melt(id) else "blocked"
			var i:=int(target.id)
			if i<0 or i>=game.state.plates.size():return "blocked"
			var p:Dictionary=game.state.plates[i]
			return "valid" if p.base and not p.get("packed",false) and not id in p.items and int(game.state.stock.get(id,0))>0 and ((p.get("kind","waffle")=="drink")== (group=="drink")) else "blocked"
		"prep":return "valid" if game.can_begin_fruit(str(source.id)) else "blocked"
		"plate_stack":
			var i:=int(target.id)
			return "valid" if i>=0 and i<game.state.plates.size() and not bool(plate_placed[i]) and not game.state.plates[i].base else "blocked"
		"cut_board":
			if target.kind=="cut_board":return "valid" if not game.board_id().is_empty() and not game.fruit_ready() else "blocked"
			return "valid" if game.can_transfer_fruit(str(target.id)) else "blocked"
		"knife":return "valid" if cut_gesture else "blocked"
		"cash_coins":return "valid" if game.state.cash_due>0 else "blocked"
		"station":
			return "valid" if int(target.id)<game.state.plates.size() and not game.state.plates[int(target.id)].base else "blocked"
		"plate":
			var i:=int(source.id)
			if target.kind=="discard_plate":return "valid" if game.state.plates[i].base else "blocked"
			if target.kind=="station":return "valid" if game.can_pack_plate(i) else "blocked"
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
	if pointer==-2 or event.device==InputEvent.DEVICE_ID_EMULATION:return
	if not input_enabled or not game.active():
		cancel(pointer)
		return
	if event is InputEventScreenDrag and event.index==pointer:
		move(logical_position(get_global_transform_with_canvas().affine_inverse()*event.position),pointer)
	elif event is InputEventScreenTouch and event.index==pointer and not event.pressed:
		if event.canceled:cancel(pointer)
		else:release(logical_position(get_global_transform_with_canvas().affine_inverse()*event.position),pointer)
	elif event is InputEventMouseMotion and pointer==-1:
		move(logical_position(get_global_transform_with_canvas().affine_inverse()*event.position),-1)
	elif event is InputEventMouseButton and pointer==-1 and event.button_index==MOUSE_BUTTON_LEFT and not event.pressed:
		release(logical_position(get_global_transform_with_canvas().affine_inverse()*event.position),-1)
	else:return
	get_viewport().set_input_as_handled()

func press(p: Vector2, id: int) -> void:
	if pointer!=-2 or not input_enabled or game==null or not game.active():
		return
	var z:=zone_at(p)
	if z.is_empty():
		return
	if z.kind=="plate" and flight_motion.has_plate(int(z.id),"return_plate"):cancel_plate_flight(int(z.id))
	pointer=id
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
	stir_distance=0.0;stir_segments=0;stirred=false
	sauce_trace=[];sauce_plate=-1
	queue_redraw()

func cut_side_at(p:Vector2,axis:Vector2)->int:
	var displacement:float=(p-CUT_CENTER).dot(axis)
	return 1 if displacement>=24 else -1 if displacement<=-24 else 0

func held_action(previous:Vector2,p:Vector2)->void:
	# A stroke needs opposite sides of the fruit, not jitter or motion off the board.
	if cut_gesture and not game.fruit_ready():
		if not CUT_WORK_RECT.has_point(p) or not CUT_WORK_RECT.has_point(previous):
			cut_side=0
		else:
			if held_cuts==0 and travel<135.0 and (p-start_pos).length()>25.0:
				var d:=p-start_pos
				var axis:=Vector2.RIGHT if absf(d.x)>=absf(d.y) else Vector2.DOWN
				if axis!=cut_axis:
					cut_axis=axis
					cut_side=cut_side_at(start_pos,axis)
			var side:=cut_side_at(p,cut_axis)
			if side!=0:
				if cut_side!=0 and side!=cut_side:
					var perpendicular:=Vector2(-cut_axis.y,cut_axis.x)
					if absf((previous-CUT_CENTER).dot(perpendicular))<=42 and absf((p-CUT_CENTER).dot(perpendicular))<=42:
						var fruit:String=game.board_id()
						if game.cut_fruit():
							held_cuts+=1
							equipment_motion.start("slice","slice",{"id":fruit,"from":CUT_CENTER,"silent":true})
							sound_requested.emit("slice")
							if game.fruit_ready():report(true,t("Dilimler hazır • kaba taşı","Slices ready • transfer"),"","slice",true)
				cut_side=side
	if origin.get("kind","")=="bowl" and not stirred:
		var center:=Vector2(122,540)
		if previous.distance_to(center)<74.0 and p.distance_to(center)<74.0 and previous.distance_to(p)>4.0:
			stir_distance+=previous.distance_to(p)
			stir_segments+=1
			if stir_distance>=155.0 and stir_segments>=3 and game.mix():
				stirred=true
				equipment_motion.start("mix","mix")
				report(true,t("Hamur hazır","Batter ready"),"bowl","mix",true)

func move(p: Vector2, id: int) -> void:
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
		if not plate.base or plate.get("packed",false) or plate.get("kind","waffle")!="waffle" or id in plate.items or int(game.state.stock.get(id,0))<=0:continue
		var delta:=p-plate_rect(i).get_center()
		var pt:=delta/Vector2(153.0*0.24,153.0*0.24*0.75)
		if pt.length_squared()>1.0:continue
		if sauce_plate!=i:sauce_plate=i;sauce_trace=[]
		if sauce_trace.size()>=64:return
		if sauce_trace.is_empty() or pt.distance_to(Vector2(float(sauce_trace[-1][0]),float(sauce_trace[-1][1])))>=0.045:
			sauce_trace.append([pt.x,pt.y])
		return

func cancel(id: int) -> void:
	if pointer==id:
		pointer=-2
		origin={}
		sauce_trace=[];sauce_plate=-1
		travel=0.0
		max_displacement=0.0
		cut_gesture=false;held_cuts=0;stirred=false
		queue_redraw()

func release(p: Vector2, id: int) -> void:
	if pointer!=id:
		return
	move(p,id)
	var source:=origin
	var target:=zone_at(p)
	# A long stir/cut can return to its starting position; other controls
	# should not turn shaky taps into drag actions.
	var circular:bool=source.get("kind","") in ["bowl","prep","cut_board"] or (source.get("kind","")=="ingredient" and game.ingredient(str(source.id)).get("group","")=="fruit")
	var moved:=max_displacement>=35.0 or (circular and travel>=60.0)
	if moved:target=assisted_target(source,p)
	if target.get("kind","")=="knife" and source.get("kind","") in ["ingredient","prep"]:target={"kind":"cut_board","id":0,"rect":target.rect}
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
		perform_tap(source)
	# A tap released outside its original hit region is cancelled.
	sauce_trace=[];sauce_plate=-1
	travel=0.0
	max_displacement=0.0
	queue_redraw()

func report(ok: bool, message: String, target: String="", sound_key: String="tap", timed_sound:bool=false) -> void:
	# Successful actions speak through motion and sound; only mistakes show a short hint.
	if not ok:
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
	if src=="bowl" and dst=="iron":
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
	elif src=="station" and dst=="plate" and source.id in ["drink","sundae"]:
		selected_plate=int(target.id)
		perform_tap(source)
	elif src=="plate" and dst=="discard_plate":
		selected_plate=int(source.id)
		perform_tap(target)
	elif src=="plate_stack" and dst=="plate":
		place_plate(int(target.id))
	elif src=="ingredient" and dst=="melter":
		melt(str(source.id))
	elif src=="iron" and dst=="plate":
		selected_plate=int(target.id)
		var ok: bool=plate_ready_for_base(selected_plate) and game.plate_base(int(source.id),selected_plate)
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
	elif src=="plate" and dst=="station" and target.id=="pack":
		selected_plate=int(source.id)
		pack_selected(target.rect.get_center())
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
				"ready":
					var target_plate:=selected_plate if plate_ready_for_base(selected_plate) else first_free_plate()
					if target_plate>=0:selected_plate=target_plate
					ok=target_plate>=0 and game.plate_base(i,target_plate)
					msg=t("Waffle tablaya alındı","Waffle plated") if ok else t("Önce tabak yığınından tabak al","Take a plate from the stack first")
				"burnt": ok=game.discard_iron(i);msg=t("Makine temiz","Iron cleaned")
				"cooking": msg=t("İdeal rengi bekle","Wait for golden color")
			if ok:
				match previous_phase:
					"empty":start_pour(i,Vector2(122,520))
					"ready":begin_motion("base",{"plate":selected_plate},Vector2(321+i*197,540),plate_rect(selected_plate).get_center(),0.40)
					"burnt":equipment_motion.start("clean:"+str(i),"clean")
			var cue:String={"empty":"pour","batter":"lid_close","ready":"plate_land","burnt":"clean"}.get(previous_phase,"tap")
			report(ok,msg if ok or previous_phase=="ready" else t("Önce gerekli hazırlığı yap","Complete the required step first"),"iron"+str(i),cue,ok)
		"ingredient": tray_tap(str(z.id))
		"plate_stack":
			var target_plate:=selected_plate if selected_plate>=0 and selected_plate<game.state.plates.size() and not bool(plate_placed[selected_plate]) else -1
			if target_plate<0:
				for i in range(game.state.plates.size()):
					if not bool(plate_placed[i]) and not game.state.plates[i].base:target_plate=i;break
			place_plate(target_plate)
		"melter":
			var pick:=""
			for item in visible_ingredients():
				if game.can_melt(str(item.id)):pick=str(item.id);break
			melt(pick)
		"prep": prepare(str(z.id))
		"cut_board","knife":cut_board()
		"board_clear":
			var ok:bool=game.clear_fruit()
			if ok:equipment_motion.tracks.erase("slice")
			report(ok,t("Tahta temizlendi","Board cleared"))
		"plate": selected_plate=int(z.id)
		"order":
			selected_order=int(z.id)
			# Tap-to-serve alternative to dragging the plate onto the guest.
			if selected_plate>=0 and selected_plate<game.state.plates.size() and game.state.plates[selected_plate].base:serve()
		"cash","cash_coins":
			var amount:int=game.collect_cash()
			if amount>0:report(true,"+"+str(amount)+" G","","cash")
		"station":
			var auto_recipe:Dictionary=game.selected_special_recipe(str(z.id),selected_order)
			var ok: bool=game.pack_plate(selected_plate) if z.id=="pack" else game.prepare_order_special(str(z.id),selected_plate,selected_order) if not auto_recipe.is_empty() else game.make_special(str(z.id),selected_plate)
			if ok:
				equipment_motion.cancel_plate(selected_plate)
				if z.id=="pack":
					cancel_plate_flight(selected_plate)
					equipment_motion.start("pack:"+str(selected_plate),"pack",{"plate":selected_plate})
				else:equipment_motion.start("special:"+str(selected_plate),"special",{"plate":selected_plate})
			report(ok,(t("Seçili ürün hazır","Selected product ready") if not auto_recipe.is_empty() else t("İstasyon hazır","Station ready")) if ok else t("Boş tabla, stok ve uygun ürün gerekli","Empty plate, stock and suitable product required"),"","pack" if z.id=="pack" else "special",ok)
		"incident":
			var kind:String=game.state.incident.get("kind","")
			var nonpayer_id:int=game.pending_nonpayer()
			var ok: bool=game.incident_action(str(z.id))
			if ok:
				if kind.is_empty() and nonpayer_id>=0:kind="nonpayer"
				character_motion.resolve(str(z.id),kind)
				if z.id=="municipal":
					if visuals.has(nonpayer_id):visuals[nonpayer_id].dismissed=true
					# End an ongoing unpaid meal without duplicating the person on screen.
					for n in range(departures.size()-1,-1,-1):
						if departures[n].get("profile","")=="nonpayer":departures.remove_at(n)
				speak("support",true)
			report(ok,t("Olay çözüldü","Incident resolved") if ok else t("Uygun olay veya yeterli altın yok","No matching incident or insufficient gold"),"", "alarm" if z.id=="alarm" else "support" if z.id=="municipal" else "gift")
		"serve": serve()
		"discard_plate":
			var ok: bool=game.discard_plate(selected_plate)
			if ok:
				plate_placed[selected_plate]=false
				equipment_motion.cancel_plate(selected_plate)
				cancel_plate_flight(selected_plate)
			report(ok,t("Tabla temizlendi","Plate cleared") if ok else t("Tabla zaten boş","Plate already empty"))

func add_ingredient(id: String,source:Vector2=Vector2.INF,path:Array=[]) -> bool:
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
	report(ok,t("Malzeme eklendi","Topping added") if ok else t("Taban, stok veya boş malzeme alanı gerekli","Base, stock or unused topping required"),id,"topping",ok)
	return ok

func place_plate(i:int)->void:
	var ok:bool=i>=0 and i<game.state.plates.size() and not bool(plate_placed[i]) and not game.state.plates[i].base and game.active()
	if ok:
		plate_placed[i]=true
		selected_plate=i
		begin_motion("place_plate",{"plate":i},PLATE_STACK_RECT.get_center(),plate_rect(i).get_center(),0.28)
	report(ok,t("Tabak tezgâhta","Plate set") if ok else t("Tabak yeri dolu","Plate spot is taken"),"","plate_land",ok)

## Tray tap: add to the selected waffle when possible, otherwise the usta
## refills the tray (fruit goes to the board, chocolate to the melter).
func tray_tap(id:String)->void:
	var item:Dictionary=game.ingredient(id)
	var stock:=int(game.state.stock.get(id,0))
	var plate:Dictionary=game.state.plates[selected_plate] if selected_plate>=0 and selected_plate<game.state.plates.size() else {}
	var addable:bool=stock>0 and plate.get("base",false) and not plate.get("packed",false) and not id in plate.get("items",[])
	if addable or stock>=game.stock_cap():
		add_ingredient(id)
		return
	if item.get("group","")=="fruit" and not game.owned("auto_fruit"):
		prepare(id)
		return
	if item.get("group","")=="spread":
		melt(id)
		return
	usta_refill(id)

func usta_refill(id:String)->void:
	var ok:bool=game.prep(id)
	if ok:
		usta_action=0.6
		var slot:=visible_ingredients().map(func(x):return x.id).find(id)
		if slot>=0:begin_motion("usta_throw",{"id":id},USTA_HAND,ingredient_rect(slot).get_center(),0.42)
	report(ok,t("Usta kabı doldurdu","The usta refilled the tray") if ok else t("Kap dolu","Tray full"),id,"topping",ok)

func melt(id:String)->void:
	var ok:bool=not id.is_empty() and game.start_melt(id)
	if ok:
		usta_action=0.6
		begin_motion("usta_block",{"id":id},USTA_HAND,MELTER_RECT.position+Vector2(95,40),0.45)
	report(ok,t("Çikolata eriyor","Chocolate melting") if ok else t("Eritme makinesi meşgul veya kap dolu","Melter busy or tray full"),"","pour",ok)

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
	var ok:bool=game.prep(id)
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
		plate_placed[selected_plate]=false
		var result:Dictionary=game.last_service
		if result.get("complete",false):
			var ratio:=clampf(float(served_order.get("patience",0.0))/maxf(1.0,float(served_order.get("max_patience",1.0))),0.0,1.0)
			var pct:=int(round((100-int(result.get("discount",0)))*lerpf(0.7,1.0,clampf(ratio/0.5,0.0,1.0))/5.0))*5
			var x:=float(visuals.get(served_id,{}).get("cx",CUSTOMER_LANE_CENTER))
			popups.append({"text":"%"+str(pct),"pos":Vector2(x,150),"age":0.0,"color":Color("7ee05a") if pct>=90 else Color("ffd24a") if pct>=65 else Color("ff8a6a")})
			usta_mood="happy" if pct>=90 else "sad";usta_mood_left=1.2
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
				v.food=plate.duplicate(true)
				v.discounted=result.get("discounted",false)
			else:
				v.partial_food=plate.duplicate(true)
				v.partial_age=0.0
				if int(result.discount)>0:v.wrong_left=1.2
		var meal_target:=Vector2(target_x-12.0,CUSTOMER_CENTER_Y)+CharacterMotion.meal_offset(visuals.get(served_id,{}),0.0,plate)
		begin_motion("serve",plate,last_pos if from_drag else plate_rect(selected_plate).get_center(),meal_target,CharacterMotion.HANDOFF)
		if not result.complete:
			var msg:=t("Ürün teslim edildi • diğer ürün bekleniyor","Item delivered • other item pending")
			if int(result.discount)>0:msg=t("İndirimli ürün • diğer ürün bekleniyor","Discounted item • other item pending")
			report(true,msg,"","serve_land",true)
			if int(result.discount)>0:speak("wrong",false,profile)
			return
		selected_order=-1
		if was_nonpayer:report(true,t("Ödeme riski • zabıta","Payment risk • support"),"","serve_land",true)
		elif result.get("discounted",false):
			report(true,t("İndirimli servis • ödeme bekleniyor","Discounted service • payment pending"),"","serve_land",true)
			speak("wrong",false,profile)
		else:
			sparkle_time=0.7
			report(true,t("Sipariş teslim edildi • ödeme bekleniyor","Order delivered • payment pending"),"","serve_land",true)
	else:
		if visuals.has(served_id):visuals[served_id].wrong_left=0.90
		if from_drag and plate.get("base",false):begin_motion("return_plate",plate.merged({"_plate":selected_plate},true),last_pos,plate_rect(selected_plate).get_center())
		report(false,t("Ürün türünü, paketini ve müşteriyi kontrol et","Check product type, packaging and customer"))
		speak("wrong",false,profile)
