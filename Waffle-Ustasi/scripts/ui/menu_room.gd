extends Control
## Main menu as the shop's back room: a chalkboard with the day's stats and
## counter objects that are the menu choices (no plain button list).
signal chosen(id:String)
const Art=preload("res://scripts/ui/kitchen_art.gd")
const ROOM=preload("res://assets/art/shop-interior-v2.webp")
const TB=preload("res://assets/art/toppings-machines-b.png")
const SPR=preload("res://assets/art/waffle-sprites.png")
const DW:=1920.0
const DH:=1080.0
var game:RefCounted
var english:=false
var zones:Array[Dictionary]=[]
var view_scale:=1.0
var view_offset:=Vector2.ZERO
var pressed_id:=""
var clock:=0.0

func setup(g:RefCounted)->Control:
	game=g
	english=game.state.language=="en"
	mouse_filter=Control.MOUSE_FILTER_STOP
	size_flags_vertical=Control.SIZE_EXPAND_FILL
	size_flags_horizontal=Control.SIZE_EXPAND_FILL
	return self

func t(tr_:String,en:String)->String:
	return en if english else tr_

func _process(delta:float)->void:
	clock+=delta
	queue_redraw()

func _gui_input(event:InputEvent)->void:
	var pos:=Vector2.INF
	var down:=false
	if event is InputEventMouseButton and event.button_index==MOUSE_BUTTON_LEFT:
		pos=event.position;down=event.pressed
	elif event is InputEventScreenTouch:
		pos=event.position;down=event.pressed
	if pos==Vector2.INF:return
	var logical:=(pos-view_offset)/view_scale
	var id:=""
	for i in range(zones.size()-1,-1,-1):
		if zones[i].rect.has_point(logical):id=zones[i].id;break
	if down:pressed_id=id
	elif not id.is_empty() and id==pressed_id:
		pressed_id=""
		accept_event()
		chosen.emit(id)
	queue_redraw()

func _box(fill:Color,border:Color,radius:int,width:int)->StyleBoxFlat:
	var s:=StyleBoxFlat.new();s.bg_color=fill;s.border_color=border
	s.set_border_width_all(width);s.set_corner_radius_all(radius);s.anti_aliasing=true
	return s

func _shadow(c:Vector2,rx:float,ry:float)->void:
	var pts:=PackedVector2Array()
	for k in range(40):pts.append(c+Vector2(cos(TAU*k/40.0)*rx,sin(TAU*k/40.0)*ry))
	draw_colored_polygon(pts,Color(0.18,0.08,0.02,0.28))

func _sign(c:Vector2,text:String,col:Color,id:String)->void:
	var font:=get_theme_default_font()
	var lift:=-4.0 if pressed_id==id else sin(clock*2.2+c.x)*2.0
	var r:=Rect2(c-Vector2(140,38)+Vector2(0,lift),Vector2(280,76))
	draw_line(c+Vector2(-96,38+lift),c+Vector2(-96,74),Color("5b3a28"),6)
	draw_line(c+Vector2(96,38+lift),c+Vector2(96,74),Color("5b3a28"),6)
	draw_style_box(_box(col,Color("fff2cf"),18,5),r)
	var pos:=r.position+Vector2(0,52)
	draw_string_outline(font,pos,text,HORIZONTAL_ALIGNMENT_CENTER,r.size.x,38,6,Color(0.17,0.08,0.04,0.95))
	draw_string(font,pos,text,HORIZONTAL_ALIGNMENT_CENTER,r.size.x,38,Color("fff8ea"))

func _object(id:String,area:Rect2,sign_text:String,col:Color)->void:
	_sign(Vector2(area.get_center().x,area.position.y-44),sign_text,col,id)
	zones.append({"id":id,"rect":Rect2(area.position-Vector2(0,90),area.size+Vector2(0,90))})

func _draw()->void:
	zones.clear()
	if game==null:return
	# Background covers the whole control, the interactive set is centred.
	var src:=Rect2(Vector2.ZERO,ROOM.get_size())
	var cover:=maxf(size.x/src.size.x,size.y/src.size.y)
	var shown:=src.size*cover
	draw_texture_rect(ROOM,Rect2((size-shown)*0.5,shown),false)
	view_scale=minf(size.x/DW,size.y/DH)
	view_offset=(size-Vector2(DW,DH)*view_scale)*0.5
	draw_set_transform(view_offset,0.0,Vector2.ONE*view_scale)
	var font:=get_theme_default_font()
	# chalkboard with the day's info
	var bd:=Rect2(600,50,720,340)
	draw_style_box(_box(Color("7a4a2a"),Color("4a2a16"),14,6),bd.grow(16))
	draw_style_box(_box(Color("23362d"),Color("1a2822"),8,2),bd)
	var owned:int=game.state.upgrades.size()
	var total:int=game.catalog.upgrades.size()
	var progress_:=int(round(100.0*float(mini(int(game.state.day)-1,100))/100.0))
	var price:=0
	for r in game.eligible_recipes(true):
		if r.get("kind","waffle")=="waffle":price=int(r.price);break
	var lines:=[
		"• "+t("Para","Gold")+": "+str(int(game.state.gold))+" G      • "+t("Gün","Day")+": "+str(int(game.state.day)),
		"• "+t("Oyun ilerlemesi","Progress")+": %"+str(progress_),
		"• "+t("Dükkân geliştirmeleri","Shop upgrades")+": "+str(owned)+"/"+str(total),
		"• "+t("Token","Tokens")+": "+str(int(game.state.tokens))+"      • "+t("Çalışma süresi","Shift")+": 2:00",
		"• "+t("Waffle fiyatı","Waffle price")+": "+str(price)+" G"]
	for i in range(lines.size()):
		draw_string(font,bd.position+Vector2(36,66+i*60),lines[i],HORIZONTAL_ALIGNMENT_LEFT,bd.size.x-60,34,Color("f3efe0"))
	# Counter objects = menu choices
	_shadow(Vector2(330,900),170,32)
	Art.prop(self,2,Rect2(170,600,320,280))
	_object("start",Rect2(160,600,340,290),t("Güne Başla","Start Day"),Color("d8453a"))
	_shadow(Vector2(720,905),120,28)
	Art.tray(self,"strawberry",Rect2(610,700,220,190))
	_object("menu",Rect2(600,700,240,190),t("Tezgâh","Counter"),Color("8a5a2f"))
	_shadow(Vector2(1100,910),120,28)
	var bc:=TB.get_size()/Vector2(5,5)
	Art.fit_region(self,TB,Rect2(Vector2(4,3)*bc+Vector2(0,10),bc-Vector2(0,30)),Rect2(990,660,220,240))
	_object("upgrades",Rect2(980,660,240,240),t("Dükkân","Shop"),Color("2f7a5a"))
	_shadow(Vector2(1480,910),140,30)
	Art.prop(self,5,Rect2(1350,620,260,280))
	_object("rewards",Rect2(1340,620,280,280),t("Ödüller","Rewards"),Color("b0752a"))
	# Decor: a framed picture on the wall
	var frame:=Rect2(1440,120,200,230)
	draw_style_box(_box(Color("f4e3c3"),Color("8a5a2f"),6,12),frame)
	Art.food(self,0,Rect2(frame.position+Vector2(30,40),Vector2(140,140)))
	_sign(Vector2(frame.get_center().x,frame.end.y+44),t("Dekor","Decor"),Color("7b4d8e"),"decor")
	zones.append({"id":"decor","rect":Rect2(frame.position,frame.size+Vector2(0,90))})
	# Usta greeting by the side
	var c:=SPR.get_size()/Vector2(4,4)
	Art.fit_region(self,SPR,Rect2(Vector2(3*c.x,0),c),Rect2(1640,560,330,330))
	# Settings gear and language
	var g:=Vector2(90,90)
	draw_circle(g,46,Color("3b2318"));draw_circle(g,39,Color("fff2cf"))
	for k in range(8):
		var a:=TAU*k/8.0+clock*0.2
		draw_line(g+Vector2(cos(a),sin(a))*15,g+Vector2(cos(a),sin(a))*32,Color("3b2318"),10)
	draw_circle(g,15,Color("3b2318"));draw_circle(g,7,Color("fff2cf"))
	zones.append({"id":"settings","rect":Rect2(g-Vector2(56,56),Vector2(112,112))})
	draw_set_transform(Vector2.ZERO)
