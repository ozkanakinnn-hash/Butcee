extends Control
## Interactive shop room; all financial data comes from the saved game.
signal opened(destination:String)
const Art=preload("res://scripts/ui/kitchen_art.gd")
const L10N=preload("res://scripts/core/locale.gd")
const ROOM=preload("res://assets/art/shop-interior-v2.webp")
const Premium=preload("res://scripts/ui/premium_art.gd")
const Brand=preload("res://scripts/ui/brand.gd")
var game:RefCounted
var buttons:Array[Button]=[]
var placements:Array[Rect2]=[]
var captions:Array[String]=[]
var paused_room:=false
const SIZE:=Vector2(1800,900)
func configure(model:RefCounted,paused_:bool=false)->void:
	game=model
	paused_room=paused_
	size_flags_horizontal=Control.SIZE_EXPAND_FILL
	size_flags_vertical=Control.SIZE_EXPAND_FILL
	for spec in [
		["start","Güne Başla","Start Day",Rect2(100,540,310,200)],
		["upgrades","Dükkân","Shop",Rect2(460,540,310,200)],
		["rewards","Ödüller","Rewards",Rect2(825,540,310,200)],
		["settings","Ayarlar","Settings",Rect2(1190,540,310,200)],
		["menu","Malzemeler","Ingredients",Rect2(460,736,310,135)],
		["decor","Dekorasyon","Decor",Rect2(825,736,310,135)],
		["studio","Waffle Atölyesi","Waffle Studio",Rect2(1190,736,310,135)]
	]:
		if paused_room and spec[0] not in ["start","settings"]:continue
		var b:=Button.new()
		b.text=trn("Mutfağa Dön","Resume") if paused_room and spec[0]=="start" else trn(spec[1],spec[2])
		captions.append(b.text)
		b.tooltip_text=b.text
		b.name="Object_"+str(spec[0])
		b.text=""
		b.flat=true
		b.add_theme_color_override("font_color",Color("fff4db"))
		b.add_theme_color_override("font_outline_color",Color("4c271b"))
		b.add_theme_constant_override("outline_size",5)
		b.add_theme_font_size_override("font_size",35)
		b.alignment=HORIZONTAL_ALIGNMENT_CENTER
		b.pressed.connect(func():opened.emit(str(spec[0])))
		add_child(b);buttons.append(b);placements.append(spec[3])
	resized.connect(layout_objects)
	layout_objects()
func trn(a:String,b:String)->String:return L10N.pick(str(game.state.language),a,b)
func layout_objects()->void:
	var sc:=size/SIZE
	for i in range(buttons.size()):
		var r:=placements[i]
		buttons[i].position=r.position*sc
		buttons[i].size=r.size*sc
	queue_redraw()
func line(value:String,r:Rect2,fs:int=37,color:Color=Color("fff4d7"))->void:
	var font:=ThemeDB.fallback_font
	draw_string(font,r.position+Vector2(0,fs),value,HORIZONTAL_ALIGNMENT_CENTER,r.size.x,fs,color)
func panel(r:Rect2,color:Color,border:Color,rad:int=16)->void:
	var box:=StyleBoxFlat.new()
	box.bg_color=color;box.border_color=border;box.set_border_width_all(7);box.set_corner_radius_all(rad)
	box.shadow_color=Color(0,0,0,0.32);box.shadow_size=9;box.shadow_offset=Vector2(0,6)
	draw_style_box(box,r)
func _draw()->void:
	if game==null or size.x<=0 or size.y<=0:return
	draw_set_transform(Vector2.ZERO,0,size/SIZE)
	draw_texture_rect(ROOM,Rect2(Vector2.ZERO,SIZE),false)
	draw_rect(Rect2(Vector2.ZERO,SIZE),Color(0.15,0.08,0.03,0.13))
	Art.fit_region(self,Brand.logo(str(game.state.language)),Rect2(Vector2.ZERO,Brand.logo(str(game.state.language)).get_size()),Rect2(25,15,220,190))
	var board:=Rect2(390,44,1040,435)
	panel(board,Color("254237"),Color("a26339"),18)
	var worked_seconds:=maxi(0,int(game.state.engagement.lifetime.days)-100)*300
	for day in range(mini(100,int(game.state.engagement.lifetime.days))):
		worked_seconds+=int(game.catalog.days[mini(day,99)].seconds)
	var entries:Array=[
		trn("Altın","Gold")+"  "+str(game.state.gold)+" G    •    "+trn("Token","Tokens")+"  "+str(game.state.tokens),
		trn("Gün","Day")+"  "+str(game.state.day)+"    •    "+trn("İlerleme","Progress")+"  %"+str(clampi(int(game.state.day)-1,0,100)),
		trn("Geliştirmeler","Upgrades")+"  "+str(game.state.upgrades.size())+" / "+str(game.catalog.upgrades.size()),
		trn("Toplam çalışma","Shop time")+"  "+str(worked_seconds/60)+" "+trn("dk","min"),
		trn("Klasik waffle fiyatı","Classic waffle price")+"  "+str(game.recipe("classic").price)+" G"
	]
	line(Brand.title(str(game.state.language)),Rect2(410,65,1000,60),54,Color("ffce79"))
	for i in range(entries.size()):line(entries[i],Rect2(410,155+i*54,1000,48),35)
	# Appliances are the actual navigation surfaces.
	var start:=Rect2(117,490,276,250)
	Premium.tool(self,2,start)
	if not paused_room:
		Premium.tool(self,5,Rect2(470,470,292,235))
		Premium.hud(self,2,Rect2(850,480,258,221))
	var gear_c:=Vector2(1345,590)
	for n in range(12):
		var a:=TAU*n/12.0
		var v:=Vector2(cos(a),sin(a))
		draw_line(gear_c+v*59,gear_c+v*91,Color("e7bc83"),25,true)
	draw_circle(gear_c,72,Color("e7bc83"));draw_circle(gear_c,47,Color("78482e"));draw_circle(gear_c,29,Color("d4bc9f"))
	if not paused_room:
		Premium.icon(self,"strawberry",Rect2(485,731,88,85))
		Premium.icon(self,"banana",Rect2(574,731,88,85))
		Premium.icon(self,"milk_choc",Rect2(663,731,88,85))
		Premium.hud(self,0,Rect2(936,720,86,104))
		Art.food(self,0,Rect2(1290,722,108,98))
	for i in range(placements.size()):
		var r:=placements[i]
		panel(Rect2(r.position.x,r.end.y-52,r.size.x,58),Color("70402b"),Color("d5a16e"),12)
		line(captions[i],Rect2(r.position.x,r.end.y-43,r.size.x,44),32)
	draw_set_transform(Vector2.ZERO)
