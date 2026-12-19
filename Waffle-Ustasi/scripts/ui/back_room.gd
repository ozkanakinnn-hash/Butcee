extends Control
## Original main-menu layout: large touch surfaces, separate icon sprites,
## translated live labels and actual saved amounts, not a baked mockup.
signal opened(destination:String)
const Art=preload("res://scripts/ui/kitchen_art.gd")
const L10N=preload("res://scripts/core/locale.gd")
const ROOM=preload("res://assets/art/shop-interior-v2.webp")
const Premium=preload("res://scripts/ui/premium_art.gd")
const Brand=preload("res://scripts/ui/brand.gd")
const MenuArt=preload("res://scripts/ui/menu_art.gd")
const SIZE:=Vector2(1800,900)
var game:RefCounted
var buttons:Array[Button]=[]
var placements:Array[Rect2]=[]
var captions:Array[String]=[]
var icons:Array[int]=[]
var paused_room:=false
func configure(model:RefCounted,paused_:bool=false)->void:
	game=model;paused_room=paused_
	size_flags_horizontal=Control.SIZE_EXPAND_FILL
	size_flags_vertical=Control.SIZE_EXPAND_FILL
	for spec in [
		["start","Güne Başla","Start Day",Rect2(95,270,740,565),0],
		["upgrades","Geliştirmeler","Upgrades",Rect2(875,172,420,211),1],
		["menu","Malzemeler","Ingredients",Rect2(1323,172,420,211),2],
		["rewards","Ödüller","Rewards",Rect2(875,402,420,211),3],
		["decor","Dekorasyon","Decor",Rect2(1323,402,420,211),4],
		["studio","Atölye","Studio",Rect2(875,632,420,211),5],
		["settings","Ayarlar","Settings",Rect2(1323,632,420,211),6]
	]:
		if paused_room and spec[0] not in ["start","settings"]:continue
		var b:=Button.new()
		var caption:=trn("Mutfağa Dön","Resume") if paused_room and spec[0]=="start" else trn(spec[1],spec[2])
		captions.append(caption)
		icons.append(spec[4])
		b.tooltip_text=caption;b.name="Object_"+str(spec[0])
		b.flat=true;b.text=""
		b.focus_mode=Control.FOCUS_ALL
		b.pressed.connect(func():opened.emit(str(spec[0])))
		add_child(b);buttons.append(b)
		placements.append(Rect2(985,280,680,510) if paused_room and spec[0]=="settings" else spec[3])
		b.mouse_entered.connect(queue_redraw);b.mouse_exited.connect(queue_redraw)
		b.button_down.connect(queue_redraw);b.button_up.connect(queue_redraw)
	resized.connect(layout_objects)
	layout_objects()
func trn(a:String,b:String)->String:return L10N.pick(str(game.state.language),a,b)
func layout_objects()->void:
	var sc:=size/SIZE
	for i in range(buttons.size()):
		buttons[i].position=placements[i].position*sc
		buttons[i].size=placements[i].size*sc
	queue_redraw()
func label_center(value:String,r:Rect2,fs:int,color:Color=Color("fff4d7"))->void:
	var font:=ThemeDB.fallback_font
	while fs>20 and font.get_string_size(value,HORIZONTAL_ALIGNMENT_LEFT,-1,fs).x>r.size.x-12:fs-=1
	var pos:=Vector2(r.position.x,r.get_center().y+(font.get_ascent(fs)-font.get_descent(fs))*0.5)
	draw_string_outline(font,pos,value,HORIZONTAL_ALIGNMENT_CENTER,r.size.x,fs,7,Color("3f1f15"))
	draw_string(font,pos,value,HORIZONTAL_ALIGNMENT_CENTER,r.size.x,fs,color)
func panel(r:Rect2,color:Color,border:Color,rad:int=24,thickness:int=6)->void:
	var box:=StyleBoxFlat.new()
	box.bg_color=color;box.border_color=border;box.set_border_width_all(thickness);box.set_corner_radius_all(rad)
	box.shadow_color=Color(0,0,0,0.45);box.shadow_size=8;box.shadow_offset=Vector2(0,7)
	draw_style_box(box,r)
func menu_tile(r:Rect2,i:int)->void:
	var play:=icons[i]==0
	var active:=buttons[i].is_hovered() or buttons[i].has_focus()
	var color:=Color("26842e") if play else Color("864029")
	if buttons[i].button_pressed:color=color.darkened(.25)
	elif active:color=color.lightened(.12)
	panel(r,Color("59270d"),Color("e49525"),45 if play else 30,8)
	panel(r.grow(-8),color,Color("ffe5a1"),39 if play else 24,5)
	var core:=r.grow(-18)
	draw_set_transform(Vector2.ZERO,0,size/SIZE)
	var icon_rect:=Rect2(core.position+Vector2(55,8),Vector2(core.size.x-110,core.size.y*0.72)) if play else Rect2(core.position+Vector2(42,0),Vector2(core.size.x-84,core.size.y*.66))
	MenuArt.icon(self,icons[i],icon_rect)
	label_center(captions[i],Rect2(core.position.x,core.end.y-core.size.y*.25,core.size.x,core.size.y*.24),70 if play else 42)
func _draw()->void:
	if game==null or size.x<=0 or size.y<=0:return
	draw_set_transform(Vector2.ZERO,0,size/SIZE)
	draw_texture_rect(ROOM,Rect2(Vector2.ZERO,SIZE),false)
	draw_rect(Rect2(Vector2.ZERO,SIZE),Color(0.15,0.08,0.03,0.18))
	Art.fit_region(self,Brand.logo(str(game.state.language)),Rect2(Vector2.ZERO,Brand.logo(str(game.state.language)).get_size()),Rect2(36,5,310,254))
	var bar:=Rect2(876,22,868,113)
	panel(bar,Color("54281c"),Color("ffd585"),40,7)
	Premium.hud(self,0,Rect2(897,29,98,96))
	Premium.hud(self,1,Rect2(1188,36,84,84))
	Premium.hud(self,2,Rect2(1498,36,88,84))
	label_center(trn("Gün","Day")+" "+str(int(game.state.day)),Rect2(990,33,193,90),35)
	label_center(str(int(game.state.gold)),Rect2(1274,33,208,90),40)
	label_center(str(int(game.state.tokens)),Rect2(1591,33,140,90),40)
	for i in range(placements.size()):menu_tile(placements[i],i)
	draw_set_transform(Vector2.ZERO)
