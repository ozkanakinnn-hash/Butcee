extends Control
## Original visual layer and touch gestures. GameState remains the authority.
signal action_finished(ok: bool, feedback: String)
signal sound_requested(key: String)
signal voice_requested(category: String, variant: int, urgent: bool, english: bool)
const Model = preload("res://scripts/core/game_state.gd")
const Decor = preload("res://scripts/ui/decor_layer.gd")
const Engagement = preload("res://scripts/core/engagement.gd")
const BACKGROUND = preload("res://assets/art/shop-background.png")
const SPRITES = preload("res://assets/art/waffle-sprites.png")
const TOPPINGS_A = preload("res://assets/art/toppings-a.png")
const TOPPINGS_B = preload("res://assets/art/toppings-machines-b.png")
const CUSTOMERS = preload("res://assets/art/customers-v3.png")
const W := 1800.0
const H := 840.0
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
var redraw_elapsed:=0.0
var moved_since_draw:=false
var clock := 0.0
var bounce := 0.0
var bounce_target := ""
var toast := ""
var toast_time := 0.0
var toast_ok := true
var field_scale := 1.0
var offset := Vector2.ZERO
var zones: Array[Dictionary] = []
var input_enabled := true
var styles: Dictionary = {}
var ingredient_page := 0
var recipe_focus := false
var sparkle_time:=0.0
var sparkle_position:=Vector2.ZERO
var topping_time:=0.0
var topping_position:=Vector2.ZERO
var topping_color:=Color.WHITE
var topping_id:=""
var visuals:Dictionary={}
var departures:Array[Dictionary]=[]
var dialogue:Dictionary={}
var speech_cooldown:=0.0
var last_incident:=""
var last_stock:Dictionary={}
var last_batter:=-1
var auto_flash:=0.0
var action_fx:=""
var action_time:=0.0

func speak(category: String, urgent: bool=false) -> void:
	if not game.state.engagement.voice or game.state.language=="en":return
	if dialogue.is_empty() or not dialogue.has(category) or (speech_cooldown>0.0 and not urgent):return
	var lines:Array=dialogue[category]
	var index:=int(clock*10.0)%lines.size()
	speech_cooldown=3.4
	voice_requested.emit(category,index,urgent,game.state.language=="en")

func observe(delta:float) -> void:
	if game==null or not input_enabled:return
	speech_cooldown=maxf(0.0,speech_cooldown-delta)
	action_time=maxf(0.0,action_time-delta)
	auto_flash=maxf(0.0,auto_flash-delta)
	var seen:Dictionary={}
	var count:int=game.state.orders.size()
	for i in range(count):
		var order:Dictionary=game.state.orders[i]
		var id:=int(order.id)
		seen[id]=true
		var cx:=670.0+(float(i)-(float(count)-1.0)/2.0)*minf(320.0,1300.0/float(count))
		if not visuals.has(id):
			visuals[id]={"age":0.0,"cx":cx,"portrait":int(order.get("portrait",(id-1)%4)),"impatient":false,"served":false}
			var category:String=order.get("behavior","regular")
			if category=="quick":category="hurry"
			speak(category if dialogue.has(category) else "regular")
		var v:Dictionary=visuals[id]
		v.age+=delta
		v.cx=lerpf(float(v.cx),cx,minf(1.0,delta*9.0))
		if not v.impatient and float(order.patience)/maxf(1.0,float(order.max_patience))<0.25:
			v.impatient=true;speak("impatient")
	for id in visuals.keys():
		if not seen.has(id):
			var v:Dictionary=visuals[id].duplicate()
			v.age=0.0;departures.append(v)
			if not v.served:speak("leave")
			visuals.erase(id)
	for i in range(departures.size()-1,-1,-1):
		departures[i].age+=delta
		if departures[i].age>1.25:departures.remove_at(i)
	while departures.size()>5:departures.pop_front()
	var kind:String=game.state.incident.get("kind","")
	if kind!=last_incident:
		if not kind.is_empty():speak(kind,true)
		last_incident=kind
	if last_batter>=0 and game.state.batter>last_batter and game.owned("auto_batter"):
		auto_flash=0.65
	for id in game.state.stock:
		if last_stock.has(id) and game.state.stock[id]>last_stock[id]:
			auto_flash=0.65
	last_stock=game.state.stock.duplicate()
	last_batter=game.state.batter

func draw_departures() -> void:
	for v in departures:
		var a:=float(v.age)/1.25
		var center:=Vector2(float(v.cx)+a*120.0,218.0-a*35.0)
		var tint:=Color(1,1,1,1.0-a)
		portrait_sprite(int(v.portrait),Rect2(center-Vector2(105,103),Vector2(210,207)),tint)
		if v.served:
			sprite(7,Rect2(center+Vector2(-26,28-a*58),Vector2(65,65)*(1.0-a*0.5)),tint)
			txt("♥",Rect2(center+Vector2(65,-55),Vector2(50,48)),38,Color(1,0.5,0.4,1.0-a))
		else:
			txt("…",Rect2(center+Vector2(65,-55),Vector2(50,48)),38,Color(1,0.8,0.4,1.0-a))


func configure(g: RefCounted) -> void:
	game = g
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
	bounce = maxf(0.0,bounce-delta)
	toast_time = maxf(0.0,toast_time-delta)
	sparkle_time=maxf(0.0,sparkle_time-delta)
	topping_time=maxf(0.0,topping_time-delta)
	# Limit passive redraw work, but dragging always redraws immediately.
	redraw_elapsed+=delta
	var interval:=1.0/20.0 if game.state.engagement.quality=="low" else 1.0/30.0 if game.state.engagement.quality=="medium" else 0.0
	if pointer!=-2 or redraw_elapsed>=interval:
		redraw_elapsed=0.0
		queue_redraw()

func _geometry_changed() -> void:
	cancel(pointer) # never commit a drag after a screen/coordinate change
	field_scale=maxf(0.001,minf(size.x/W,size.y/H))
	offset=(size-Vector2(W,H)*field_scale)/2.0
	zones.clear()
	queue_redraw()

func _draw() -> void:
	if game == null or size.x <= 0 or size.y <= 0:
		return
	field_scale = minf(size.x/W,size.y/H)
	offset = (size-Vector2(W,H)*field_scale)/2.0
	draw_set_transform(offset,0.0,Vector2.ONE*field_scale)
	draw_texture_rect(BACKGROUND,Rect2(0,0,W,H),false)
	if game.state.engagement.quality!="low":
		var dusk:=1.0-clampf(float(game.state.time)/maxf(1.0,float(game.day_rules().seconds)),0.0,1.0)
		draw_rect(Rect2(0,0,W,340),Color(0.30,0.13,0.28,dusk*0.17))
	Decor.draw(self,game.state.engagement,W,H,game.state.language=="en")
	zones.clear()
	draw_departures()
	draw_customers()
	draw_security()
	draw_counter()
	draw_footer()
	draw_feedback_effects()
	draw_drag()
	draw_set_transform(Vector2.ZERO)

func style(rect: Rect2, color: Color, border: Color = Color("a75b35"), radius: int = 18, line_width: int = 3) -> void:
	var key := str([color.to_html(),border.to_html(),radius,line_width])
	if not styles.has(key):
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
	var cell := texture.get_size()/float(columns)
	var src := Rect2(Vector2(index%columns,floori(float(index)/columns))*cell,cell).grow(-1.5)
	var target_size := Vector2.ONE*minf(rect.size.x,rect.size.y)
	var dest := Rect2(rect.get_center()-target_size/2.0,target_size)
	draw_texture_rect_region(texture,dest,src,tint)

func sprite(index: int, rect: Rect2, tint: Color=Color.WHITE) -> void:
	atlas_sprite(SPRITES,4,index,rect,tint)

func ingredient_sprite(id: String, rect: Rect2, tint: Color=Color.WHITE) -> void:
	var item: Dictionary=game.ingredient(id)
	if item.is_empty(): return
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
			return game.recipe(order.recipe)
	return {}

func visible_ingredients() -> Array:
	var rec:=selected_recipe()
	if recipe_focus and not rec.is_empty():
		var focused: Array=[]
		for id in rec.items: focused.append(game.ingredient(id))
		return focused
	var count: int=game.catalog.ingredients.size()
	ingredient_page=clampi(ingredient_page,0,maxi(0,ceili(count/8.0)-1))
	return game.catalog.ingredients.slice(ingredient_page*8,mini(count,ingredient_page*8+8))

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
	style(rect,color,Color("f5bd74"),12,2)
	txt(value,rect,fs)

## Visual order remains available regardless of voice preference.
func draw_order_bubble(r:Rect2, recipe:Dictionary, selected:bool, payment_risk:bool=false) -> void:
	var border:=Color("53b875") if selected else Color("824823")
	var fill:=Color("fff9e8")
	var cx:=r.get_center().x
	var tail:=PackedVector2Array([Vector2(cx-19,r.end.y-3),Vector2(cx+19,r.end.y-3),Vector2(cx+5,r.end.y+18)])
	draw_colored_polygon(tail,border)
	draw_colored_polygon(PackedVector2Array([Vector2(cx-14,r.end.y-7),Vector2(cx+14,r.end.y-7),Vector2(cx+4,r.end.y+12)]),fill)
	style(r,fill,border,22,5 if selected else 3)
	# A finished product image, plus the exact ingredient icons for every recipe.
	var product_rect:=Rect2(r.position+Vector2(7,5),Vector2(112,108))
	var items:Array=recipe.items
	match str(recipe.get("kind","waffle")):
		"drink":
			if items.is_empty():atlas_sprite(TOPPINGS_B,5,17,product_rect)
			else:ingredient_sprite(str(items[0]),product_rect)
		"sundae":
			atlas_sprite(TOPPINGS_B,5,18,product_rect)
		_:
			sprite(7,product_rect)
			draw_toppings(items,product_rect.get_center()+Vector2(0,3),26.0,0.5)
			if recipe.get("packed",false):
				atlas_sprite(TOPPINGS_B,5,19,Rect2(product_rect.position+Vector2(68,62),Vector2(42,42)))
	var icon_left:=r.position.x+119
	var icon_area:=r.end.x-icon_left-9.0
	var step:=minf(66.0,icon_area/maxf(1.0,float(items.size())))
	for j in range(items.size()):
		var ir:=Rect2(icon_left+j*step,r.position.y+10,step,step)
		ingredient_sprite(str(items[j]),ir)
	var price_rect:=Rect2(r.end.x-88,r.end.y-40,76,30)
	badge(str(recipe.price)+" G",price_rect,Color("80501f"),18)
	if recipe.has("event"):txt("★",Rect2(icon_left,r.end.y-42,27,32),24,Color("c88a22"))
	if payment_risk:txt("!",Rect2(icon_left+28,r.end.y-42,27,32),28,Color("c14635"))
	if selected:txt("✓",Rect2(r.position.x+9,r.position.y+6,27,28),23,Color("258852"))

func draw_customers() -> void:
	var order_count: int = game.state.orders.size()
	var present := false
	for order in game.state.orders:
		if int(order.id)==selected_order:
			present=true
	if not present:
		selected_order=-1
	if order_count==0:
		badge(t("Yeni müşteri yolda","New customer coming"),Rect2(390,118,580,64),Color("77432d"),31)
		return
	var spacing := minf(320.0,1300.0/float(order_count))
	for key in range(order_count):
		var order: Dictionary=game.state.orders[key]
		var recipe: Dictionary=game.recipe(order.recipe)
		var cx: float=670.0+(float(key)-(float(order_count)-1.0)/2.0)*spacing
		var selected: bool=selected_order==int(order.id)
		var ratio:float=clampf(float(order.patience)/maxf(1.0,float(order.max_patience)),0.0,1.0)
		var motion:=0.0 if game.state.engagement.quality=="low" else sin(clock*(4.0 if ratio<0.2 else 2.0)+key)*(6.0 if ratio<0.2 else 4.0)
		var body_rect:=Rect2(cx-95,139+motion,190,174)
		var portrait_id:int=int(order.get("portrait",int(order.id-1)%4))
		var bubble:=Rect2(cx-spacing/2.0+12,9,spacing-24,118)
		draw_order_bubble(bubble,recipe,selected,order.get("kind","")=="nonpayer")
		var age:float=visuals.get(int(order.id),{}).get("age",1.0)
		var enter:=clampf(age/0.55,0.0,1.0)
		body_rect.position.x+=(1.0-enter)*82.0
		portrait_sprite(portrait_id,body_rect,Color(1,1,1,0.35+0.65*enter))
		if ratio<0.25:txt("!",Rect2(cx+69,137,36,45),38,Color("ff7659"))
		var bar:=Rect2(cx-102,316,204,20)
		var behavior:String=order.get("behavior","")
		var profile:String=order.get("name","") if game.state.language=="tr" else order.get("en","")
		if not profile.is_empty():
			badge(profile,Rect2(cx-112,283,224,30),Color("815334") if behavior!="vip" else Color("91691f"),17)
		progress(bar,ratio,GREEN if ratio>0.45 else GOLD if ratio>0.2 else Color("df514d"))
		hit("order",int(order.id),Rect2(cx-spacing/2,0,spacing,338))

func draw_security() -> void:
	var r:=Rect2(1345,7,426,325)
	style(r,Color(0.21,0.11,0.08,0.88),Color("f0bf73"),18,3)
	txt(t("KASA & GÜVENLİK","REGISTER & SAFETY"),Rect2(1353,13,408,35),25)
	var incident: Dictionary=game.state.incident
	var kind: String=incident.get("kind","")
	var nonpayer: bool=game.pending_nonpayer()>=0
	if kind=="thief":
		portrait_sprite(27,Rect2(1357+sin(clock*10)*7,50,126,126))
		draw_circle(Vector2(1370,60),9+sin(clock*12)*3,Color("ff644e"))
		txt(t("Hırsız kasaya yaklaştı!","Thief near the till!"),Rect2(1483,58,279,44),24,GOLD)
		progress(Rect2(1487,110,265,22),float(incident.time)/float(incident.max_time),Color("eb6652"))
	elif kind=="payment" or nonpayer:
		portrait_sprite(26,Rect2(1357,50,126,126))
		txt(t("Dilenci • ödeme riski","Payment risk"),Rect2(1483,55,278,36),23,GOLD)
		if kind=="payment":
			txt(t("Alacak: ","Due: ")+str(int(incident.price))+" G",Rect2(1484,92,266,30),22)
			progress(Rect2(1487,127,265,18),float(incident.time)/float(incident.max_time),Color("eb6652"))
	elif kind=="help":
		portrait_sprite(25,Rect2(1357,50,126,124))
		txt(t("Evsiz misafir","Guest needs help"),Rect2(1483,54,275,34),22)
		badge(t("İkram et","Offer help")+" • "+str(game.help_cost())+" G",Rect2(1487,98,264,45),Color("41754b"),22)
		hit("incident","help",Rect2(1487,98,264,45))
	else:
		atlas_sprite(TOPPINGS_B,5,20,Rect2(1357,51,126,126))
		txt(t("Kasa güvende","Register safe"),Rect2(1478,65,280,36),24,GREEN)
		txt(t("Günlük hedef","Daily goal")+" "+str(game.state.served)+"/"+str(game.goal_target()),Rect2(1480,106,277,34),22)
		progress(Rect2(1487,146,265,17),float(game.state.served)/float(game.goal_target()),GREEN)
	if action_fx in ["alarm","support","gift"] and action_time>0.0:
		portrait_sprite(28,Rect2(1357+action_time*30,50,126,126),Color(1,1,1,minf(1.0,action_time*2)))
	var alarm_r:=Rect2(1357,184,402,60)
	var municipal_r:=Rect2(1357,252,402,60)
	badge(t("ALARM","ALARM")+" • "+str(game.alarm_cost())+" G",alarm_r,Color("b95237") if kind=="thief" and game.state.gold>=game.alarm_cost() else Color("514238"),25)
	badge(t("ZABITA","SUPPORT")+" • "+str(game.municipal_cost())+" G",municipal_r,Color("447b91") if (kind=="payment" or nonpayer) and game.state.gold>=game.municipal_cost() else Color("514238"),25)
	hit("incident","alarm",alarm_r)
	hit("incident","municipal",municipal_r)

func draw_counter() -> void:
	var section := Rect2(28,340,W-56,445)
	style(section,Color(0.34,0.15,0.08,0.25),Color("f5bd74"),25,3)
	badge(t("HAMUR + PİŞİRME","BATTER + COOK"),Rect2(42,347,520,48),Color("713e28"),25)
	var pages: int=ceili(game.catalog.ingredients.size()/8.0)
	badge("◀",Rect2(580,347,72,48),Color("713e28"),26)
	hit("page","prev",Rect2(580,347,72,48))
	badge(t("Tarif","Recipe") if recipe_focus else t("Malzemeler","Toppings")+" "+str(ingredient_page+1)+"/"+str(pages),Rect2(659,347,474,48),Color("815332"),25)
	hit("page","focus",Rect2(659,347,474,48))
	badge("▶",Rect2(1140,347,72,48),Color("713e28"),26)
	hit("page","next",Rect2(1140,347,72,48))
	badge(t("Tarif","Recipe"),Rect2(1219,347,96,48),Color("41734b") if recipe_focus else Color("775036"),21)
	hit("page","focus",Rect2(1219,347,96,48))
	badge(t("SERVİS","SERVE"),Rect2(1333,347,424,48),Color("713e28"),25)
	draw_bowl()
	draw_irons()
	draw_ingredients()
	draw_plates()
	draw_special_stations()

func draw_bowl() -> void:
	var r:=Rect2(44,403,172,291)
	style(r,Color(0.25,0.10,0.04,0.46),Color("dc9a5c"),20,2)
	var image_rect:=Rect2(52,435,156,170)
	if pointer != -2 and origin.get("kind","")=="bowl" and travel>12:
		image_rect.position+=Vector2(sin(clock*25)*4,cos(clock*20)*4)
	sprite(6,image_rect)
	badge(str(game.state.batter)+"/"+str(game.batter_cap()),Rect2(84,603,94,42),Color("83502a"))
	txt(t("Karıştır","Mix"),Rect2(45,650,170,40),25)
	if game.owned("auto_batter"):
		badge(t("OTOMATİK","AUTO"),Rect2(52,409,156,33),Color("26754d"),21)
	hit("bowl",0,r)

func draw_irons() -> void:
	var count: int=game.state.irons.size()
	var grid_x := 226.0
	var cell_w := 164.0
	for i in range(2):
		var r:=Rect2(grid_x+i*(cell_w+7),403,cell_w,291)
		style(r,Color(0.24,0.10,0.04,0.47),Color("dc9a5c"),20,2)
		if i>=count:
			sprite(4,Rect2(r.position+Vector2(6,44),Vector2(152,152)),Color(0.55,0.55,0.55,0.8))
			badge(t("Kilitli","Locked"),Rect2(r.position+Vector2(12,203),Vector2(140,42)),Color("4b3e3a"),23)
			continue
		var iron: Dictionary=game.state.irons[i]
		var phase: String=iron.phase
		var title := ""
		var tint := Color.WHITE
		var img := 5
		match phase:
			"empty": title=t("Hamur dök","Pour")
			"batter": title=t("Pişir","Cook")
			"cooking": title=t("Pişiyor","Cooking");img=4
			"ready": title=t("Tabağa al","Plate")
			"burnt": title=t("Temizle","Clean");tint=Color("b88362")
		var sr:=Rect2(r.position+Vector2(5,43),Vector2(154,154))
		if bounce_target=="iron"+str(i) and bounce>0:
			sr.position.y-=sin(bounce*14.0)*7.0
		sprite(img,sr,tint)
		if phase in ["ready","burnt","batter"]:
			if phase=="batter":
				draw_circle(sr.get_center()+Vector2(0,26),37,Color("f5dc9d"))
			else:
				sprite(7,Rect2(sr.get_center()+Vector2(-50,-1),Vector2(100,100)),Color("61443a") if phase=="burnt" else Color.WHITE)
		if phase=="cooking":
			for j in range(1 if game.state.engagement.quality=="low" else 5):
				var p:=sr.get_center()+Vector2(-24+j*24,-40-fmod(clock*34+j*20,63))
				draw_circle(p,8.0+4.0*sin(clock*3+j),Color(1,0.95,0.82,0.42))
		txt(str(i+1),Rect2(r.position+Vector2(4,5),Vector2(155,33)),24)
		progress(Rect2(r.position+Vector2(10,201),Vector2(144,16)),iron.elapsed/(game.cook_time()+Model.IDEAL_WINDOW),GREEN if phase=="ready" else GOLD)
		badge(title,Rect2(r.position+Vector2(5,232),Vector2(154,47)),Color("2e8d54") if phase=="ready" else Color("80522f"),22)
		hit("iron",i,r)
func draw_special_stations() -> void:
	var entries: Array=[["drink","shake_station",17,t("Shake","Shake")],["sundae","ice_station",18,t("Dondurma","Sundae")],["pack","pack_station",19,t("Paketle","Pack")]]
	for i in range(entries.size()):
		var item: Array=entries[i]
		var r:=Rect2(44+i*173,710,166,62)
		var enabled: bool=game.owned(item[1])
		style(r,Color("41754b") if enabled else Color("60473b"),Color("e8ae70"),12,2)
		atlas_sprite(TOPPINGS_B,5,int(item[2]),Rect2(r.position+Vector2(2,3),Vector2(54,54)),Color.WHITE if enabled else Color(0.5,0.5,0.5,0.8))
		txt(str(item[3]),Rect2(r.position+Vector2(53,0),Vector2(110,62)),21)
		if enabled: hit("station",item[0],r)

func ingredient_rect(index: int) -> Rect2:
	var x:=583.0+float(index%4)*182.0
	var y:=403.0+floorf(float(index)/4.0)*181.0
	return Rect2(x,y,174,176)

func draw_ingredients() -> void:
	var items:=visible_ingredients()
	for i in range(items.size()):
		var item: Dictionary=items[i]
		var id: String=item.id
		var r:=ingredient_rect(i)
		var unlocked: bool=game.unlocked(item)
		var stock: int=int(game.state.stock.get(id,0))
		style(r,Color(0.23,0.11,0.05,0.55),Color("e8ae70"),16,2)
		var image_rect:=Rect2(r.position+Vector2(7,2),Vector2(160,112))
		if bounce_target==id and bounce>0.0:
			image_rect.position.y-=8*sin(bounce*16)
		ingredient_sprite(id,image_rect,Color.WHITE if unlocked and stock>0 else Color(0.5,0.48,0.46,0.85))
		var title: String=t(item.name,item.en)
		txt(title,Rect2(r.position+Vector2(3,99),Vector2(168,29)),21)
		if not unlocked:
			badge(t("KİLİTLİ","LOCKED"),Rect2(r.position+Vector2(13,133),Vector2(148,34)),Color("534443"),20)
			continue
		badge(str(stock)+"/"+str(game.stock_cap()),Rect2(r.position+Vector2(116,6),Vector2(52,28)),Color("683d26"),20)
		hit("ingredient",id,Rect2(r.position,Vector2(174,129)))
		var prep_rect:=Rect2(r.position+Vector2(7,133),Vector2(160,35))
		var prep_text:=t("İkmal","Refill")
		if item.group=="fruit" and not game.owned("auto_fruit"):
			prep_text=t("Kes","Slice")+" "+str(game.state.fruit_work.get(id,0))+"/"+str(game.slice_goal())
		var auto_groups := {"fruit":"auto_fruit","spread":"spread_pump","sauce":"sauce_pump","extra":"auto_bins","drink":"auto_shake","ice":"auto_ice"}
		if auto_groups.has(item.group) and game.owned(auto_groups[item.group]):
			prep_text=t("Otomatik","Auto")
		badge(prep_text,prep_rect,Color("76532f") if stock<game.stock_cap() else Color("514738"),21)
		hit("prep",id,prep_rect)

func draw_plates() -> void:
	var count: int=game.state.plates.size()
	for i in range(count):
		var r:=Rect2(1335+i*209,408,414 if count==1 else 202,255)
		var plate: Dictionary=game.state.plates[i]
		style(r,Color(0.28,0.11,0.035,0.5),GREEN if selected_plate==i else Color("d8a366"),18,5 if selected_plate==i else 2)
		var center := r.get_center()+Vector2(0,-17)
		var rad := minf(r.size.x*0.39,100.0)
		draw_circle(center,rad,Color("b98459"))
		draw_circle(center,rad-5,Color("fff0d3"))
		draw_circle(center,rad-14,Color("f8d8b3"))
		if plate.base:
			var target:=Rect2(center-Vector2(rad,rad),Vector2(rad*2,rad*2))
			if plate.get("packed",false):
				atlas_sprite(TOPPINGS_B,5,19,target)
			elif plate.get("kind","waffle")=="drink":
				if plate.items.is_empty(): atlas_sprite(TOPPINGS_B,5,17,target)
				else: ingredient_sprite(str(plate.items[0]),target)
			elif plate.get("kind","waffle")=="sundae":
				if plate.items.is_empty(): atlas_sprite(TOPPINGS_B,5,18,target)
				else: ingredient_sprite(str(plate.items[0]),target)
			else:
				sprite(7,target)
				draw_toppings(plate.items,center,rad*0.55)
		else:
			txt(t("BOŞ","EMPTY"),Rect2(center-Vector2(rad*0.75,24),Vector2(rad*1.5,48)),24,BROWN)
		txt(t("Tabla","Plate")+" "+str(i+1),Rect2(r.position+Vector2(0,211),Vector2(r.size.x,35)),25)
		hit("plate",i,r)
	var serve_r:=Rect2(1335,676,414,54)
	var clear_r:=Rect2(1335,738,414,42)
	badge(t("Teslim et","Serve"),serve_r,Color("26814b") if selected_order>=0 else Color("654d35"),29)
	hit("serve",0,serve_r)
	badge(t("Tablayı temizle","Clear plate"),clear_r,Color("8b4e33"),23)
	hit("discard_plate",0,clear_r)

func draw_toppings(items: Array, center: Vector2, rad: float, marker_scale:float=1.0) -> void:
	# Deterministic topping marks on cooked lattice. Each ingredient has its own color/pattern.
	for j in range(items.size()):
		var item: Dictionary=game.ingredient(items[j])
		var color := Color.html(item.color)
		for k in range(6):
			var angle:=float(k)*TAU/6.0+float(j)*0.58
			var p:=center+Vector2(cos(angle),sin(angle))*rad*(0.45+0.18*(k%2))
			if item.group in ["spread","sauce"]:
				draw_line(p,p+Vector2(13,9)*marker_scale,color,7*marker_scale,true)
			elif item.group=="extra":
				draw_line(p,p+Vector2(9,-6)*marker_scale,color.lightened(0.3),5*marker_scale,true)
			else:
				draw_circle(p,9*marker_scale,color)
				draw_circle(p+Vector2(-2,-2)*marker_scale,3*marker_scale,color.lightened(0.4))

func draw_footer() -> void:
	var feedback: String
	if toast_time>0.0:
		feedback=toast
	else:
		feedback=t("Karıştır → dök → pişir → süsle → müşteriye sürükle","Mix → pour → cook → top → drag to customer")
		if game.state.plates[selected_plate].base and selected_order>=0:
			feedback=t("Tarif kartındaki malzemeleri tablaya sürükle","Drag toppings from the order card onto the plate")
	var color := Color("337b48") if toast_time>0 and toast_ok else Color("913e32") if toast_time>0 else Color("653720")
	badge(feedback,Rect2(28,790,W-56,45),color,25)

func draw_feedback_effects() -> void:
	if action_time>0.0:
		var a:=1.0-action_time
		if action_fx=="mix":
			var c:=Vector2(130,528)
			draw_arc(c,38,clock*12,clock*12+4.0,22,Color("fff1c9"),7,true)
			draw_line(c+Vector2(cos(clock*18),sin(clock*18))*30,c+Vector2(12,-55),Color("c5d2d6"),9,true)
		elif action_fx=="pour":
			var i:=int(bounce_target.trim_prefix("iron")) if bounce_target.begins_with("iron") else 0
			var end:=Vector2(305+i*171,543)
			var pos:=Vector2(130,480).lerp(end,a)
			draw_circle(pos,12,Color("ffe9ab"))
			draw_line(pos-Vector2(20,15),pos,Color("ffe2a5"),9,true)
		elif action_fx=="slice":
			for z in zones:
				if z.kind=="ingredient" and str(z.id)==bounce_target:
					var c:Vector2=z.rect.get_center()
					draw_line(c+Vector2(-32,-35+sin(a*18)*19),c+Vector2(28,12+sin(a*18)*19),Color("e4e9ea"),10,true)
		if action_fx=="topping" and topping_id!="":
			ingredient_sprite(topping_id,Rect2(topping_position+Vector2(-27,-110+a*100),Vector2(54,54)),Color(1,1,1,action_time))
	if auto_flash>0.0:
		var c:=Color(0.39,0.94,0.57,auto_flash)
		draw_arc(Vector2(130,518),73,0,TAU,32,c,5,true)
		badge(t("Hazırlık yenilendi","Preparation replenished"),Rect2(730,369,320,30),Color("34764e"),18)
	if sparkle_time>0.0:
		var age:=0.7-sparkle_time
		for i in range(3 if game.state.engagement.quality=="low" else 9):
			var p:=sparkle_position+Vector2(cos(i*TAU/7.0)*age*110.0,-age*120.0+sin(i*TAU/7.0)*age*60.0)
			draw_circle(p,6.0+2.0*sin(age*11+i),Color(1.0,0.81,0.35,sparkle_time/0.7))
	if topping_time>0.0:
		var age:=0.48-topping_time
		for i in range(5):
			var p:=topping_position+Vector2((i-2)*15.0, -60.0+age*120.0+sin(i*2.0)*9.0)
			draw_circle(p,5.0,Color(topping_color,topping_time/0.48))

func draw_drag() -> void:
	if pointer==-2 or travel<14.0:
		return
	var kind: String=origin.get("kind","")
	var index: int=-1
	match kind:
		"bowl": index=6
		"iron":
			if int(origin.id)<game.state.irons.size() and game.state.irons[int(origin.id)].phase=="ready":
				index=7
		"ingredient": index=8
		"plate": index=7 if game.state.plates[int(origin.id)].base else -1
	if index>=0:
		var target:=zone_at(last_pos)
		if not target.is_empty() and target.kind!=kind:
			style(target.rect,Color(1,1,1,0.10),Color("ffe58c"),15,4)
		draw_line(start_pos,last_pos,Color(1,0.94,0.66,0.6),4,true)
		var drag_r:=Rect2(last_pos-Vector2(70,70),Vector2(140,140))
		if kind=="ingredient": ingredient_sprite(str(origin.id),drag_r,Color(1,1,1,0.9))
		elif kind=="plate" and game.state.plates[int(origin.id)].get("packed",false): atlas_sprite(TOPPINGS_B,5,19,drag_r)
		else: sprite(index,drag_r,Color(1,1,1,0.9))

func logical_position(p: Vector2) -> Vector2:
	return (p-offset)/maxf(field_scale,0.001)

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
	pointer=id
	origin=z
	start_pos=p
	last_pos=p
	travel=0.0
	max_displacement=0.0
	queue_redraw()

func move(p: Vector2, id: int) -> void:
	if pointer!=id:
		return
	travel+=last_pos.distance_to(p)
	max_displacement=maxf(max_displacement,start_pos.distance_to(p))
	last_pos=p
	queue_redraw()

func cancel(id: int) -> void:
	if pointer==id:
		pointer=-2
		origin={}
		travel=0.0
		max_displacement=0.0
		queue_redraw()

func release(p: Vector2, id: int) -> void:
	if pointer!=id:
		return
	move(p,id)
	var source:=origin
	var target:=zone_at(p)
	# A long stir/cut can return to its starting position; other controls
	# should not turn shaky taps into drag actions.
	var circular:bool=source.get("kind","") in ["bowl","prep"] or (source.get("kind","")=="ingredient" and game.ingredient(str(source.id)).get("group","")=="fruit")
	var moved:=max_displacement>=35.0 or (circular and travel>=60.0)
	pointer=-2
	origin={}
	if not game.active() or not input_enabled or source.is_empty():
		return
	if moved:
		perform_drag(source,target)
	elif not target.is_empty() and source.kind==target.kind and source.id==target.id:
		perform_tap(source)
	# A tap released outside its original hit region is cancelled.
	travel=0.0
	max_displacement=0.0
	queue_redraw()

func report(ok: bool, message: String, target: String="", sound_key: String="tap") -> void:
	toast=message
	toast_ok=ok
	toast_time=2.3
	bounce=0.36
	bounce_target=target
	if ok:action_fx=sound_key;action_time=1.0
	sound_requested.emit(sound_key if ok else "error")
	action_finished.emit(ok,message)

func perform_drag(source: Dictionary, target: Dictionary) -> void:
	var src: String=source.kind
	var dst: String=target.get("kind","")
	if src=="bowl" and dst=="iron":
		var i:=int(target.id)
		var ok: bool=game.pour(i)
		report(ok,t("Hamur döküldü","Batter poured") if ok else t("Makine dolu veya hamur yok","Iron occupied or no batter"),"iron"+str(i),"pour")
	elif src=="bowl" and dst=="bowl":
		var ok: bool=game.mix()
		report(ok,t("Hamur hazır","Batter ready") if ok else t("Hamur tamponu dolu","Batter buffer full"),"bowl","mix")
	elif src=="iron" and dst=="plate":
		selected_plate=int(target.id)
		var ok: bool=game.plate_base(int(source.id),selected_plate)
		report(ok,t("Waffle tablaya alındı","Waffle plated") if ok else t("İdeal pişirme veya boş tabla gerekli","Ideal cook or empty plate required"),"iron"+str(source.id))
	elif src=="ingredient" and dst=="plate":
		selected_plate=int(target.id)
		add_ingredient(str(source.id))
	elif src=="ingredient" and dst=="ingredient" and source.id==target.id and game.ingredient(str(source.id)).group=="fruit":
		prepare(str(source.id))
	elif src=="plate" and dst=="order":
		selected_plate=int(source.id)
		selected_order=int(target.id)
		serve()
	elif src=="prep" and dst=="prep" and source.id==target.id:
		prepare(str(source.id))
	else:
		report(false,t("Geçersiz bırakma • malzeme harcanmadı","Invalid drop • nothing consumed"))

func perform_tap(z: Dictionary) -> void:
	match str(z.kind):
		"bowl":
			var ok: bool=game.mix()
			report(ok,t("Hamur hazır","Batter ready") if ok else t("Hamur tamponu dolu","Batter buffer full"),"bowl","mix")
		"iron":
			var i:=int(z.id)
			var iron: Dictionary=game.state.irons[i]
			var ok:=false
			var msg:=""
			match iron.phase:
				"empty": ok=game.pour(i);msg=t("Hamur döküldü","Batter poured")
				"batter": ok=game.begin_cook(i);msg=t("Pişirme başladı","Cooking started")
				"ready": ok=game.plate_base(i,selected_plate);msg=t("Waffle tablaya alındı","Waffle plated")
				"burnt": ok=game.discard_iron(i);msg=t("Makine temiz","Iron cleaned")
				"cooking": msg=t("İdeal rengi bekle","Wait for golden color")
			report(ok,msg if ok else t("Önce gerekli hazırlığı yap","Complete the required step first"),"iron"+str(i),"pour" if iron.phase=="batter" else "tap")
		"ingredient": add_ingredient(str(z.id))
		"prep": prepare(str(z.id))
		"plate": selected_plate=int(z.id)
		"order":
			selected_order=int(z.id)
			var rec:=selected_recipe()
			if not rec.is_empty():
				var visible_ids:=visible_ingredients().map(func(x):return x.id)
				for item in rec.items:
					if not item in visible_ids:
						recipe_focus=true
						break
		"page":
			match str(z.id):
				"prev": recipe_focus=false;ingredient_page=maxi(0,ingredient_page-1)
				"next": recipe_focus=false;ingredient_page=mini(ceili(game.catalog.ingredients.size()/8.0)-1,ingredient_page+1)
				"focus":
					if not selected_recipe().is_empty(): recipe_focus=not recipe_focus
		"station":
			var ok: bool=game.pack_plate(selected_plate) if z.id=="pack" else game.make_special(str(z.id),selected_plate)
			report(ok,t("İstasyon hazır","Station ready") if ok else t("Boş tabla veya uygun ürün gerekli","Empty plate or suitable product required"))
		"incident":
			var ok: bool=game.incident_action(str(z.id))
			report(ok,t("Olay çözüldü","Incident resolved") if ok else t("Uygun olay veya yeterli altın yok","No matching incident or insufficient gold"),"", "alarm" if z.id=="alarm" else "support" if z.id=="municipal" else "gift")
			if ok:speak("support",true)
		"serve": serve()
		"discard_plate":
			var ok: bool=game.discard_plate(selected_plate)
			report(ok,t("Tabla temizlendi","Plate cleared") if ok else t("Tabla zaten boş","Plate already empty"))

func add_ingredient(id: String) -> void:
	var ok: bool=game.add_topping(id,selected_plate)
	if ok:
		topping_time=0.48
		topping_id=id
		topping_position=Vector2(1542,518) if game.state.plates.size()==1 else Vector2(1436+selected_plate*209,518)
		topping_color=Color(game.ingredient(id).get("color","ffffff"))
	report(ok,t("Malzeme eklendi","Topping added") if ok else t("Taban, stok veya boş malzeme alanı gerekli","Base, stock or unused topping required"),id,"topping")

func prepare(id: String) -> void:
	var ok: bool=game.prep(id)
	report(ok,t("Hazırlık ilerledi","Preparation advanced") if ok else t("Kap dolu","Bin full"),id,"slice" if game.ingredient(id).group=="fruit" else "tap")

func serve() -> void:
	var before: int=game.state.gold
	var served_id:=selected_order
	var was_nonpayer:=false
	for order in game.state.orders:
		if int(order.id)==served_id:was_nonpayer=order.get("kind","")=="nonpayer"
	for z in zones:
		if z.kind=="order" and z.id==selected_order:sparkle_position=z.rect.get_center()
	var ok: bool=game.serve(selected_order,selected_plate)
	if ok:
		if visuals.has(served_id):visuals[served_id].served=true
		var earned: int=game.state.gold-before
		selected_order=-1
		if was_nonpayer:
			report(true,t("Misafir yedi ama ödemedi!","Guest ate but has not paid!"),"","bite")
			speak("payment",true)
		else:
			sparkle_time=0.7
			report(true,t("Harika servis! +","Great service! +")+str(earned)+" G","","cash")
			sound_requested.emit("bite")
			speak("happy",true)
	else:
		report(false,t("Siparişi ve malzemeleri kontrol et","Check order and toppings"))
		speak("wrong")
