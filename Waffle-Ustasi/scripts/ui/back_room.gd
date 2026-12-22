extends Control
## Original main-menu layout: large touch surfaces, separate icon sprites,
## translated live labels and actual saved amounts, not a baked mockup.
signal opened(destination:String)
const CafeTheme=preload("res://scripts/ui/theme_v123.gd")
const Art=preload("res://scripts/ui/kitchen_art.gd")
const L10N=preload("res://scripts/core/locale.gd")
const HOME=preload("res://assets/art/home-menu-v122.webp")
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
var reward_button:Button
func configure(model:RefCounted,paused_:bool=false,with_ads:bool=true)->void:
	game=model;paused_room=paused_
	size_flags_horizontal=Control.SIZE_EXPAND_FILL
	size_flags_vertical=Control.SIZE_EXPAND_FILL
	var specs:Array=[
		["start","Güne Başla","Start Day",Rect2(95,270,740,565),0],
		["upgrades","Geliştirmeler","Upgrades",Rect2(875,172,420,211),1],
		["menu","Malzemeler","Ingredients",Rect2(1323,172,420,211),2],
		["rewards","Ödüller","Rewards",Rect2(875,402,420,211),3],
		["decor","Dekorasyon","Decor",Rect2(1323,402,420,211),4],
		["studio","Atölye","Studio",Rect2(875,632,420,211),5],
		["settings","Ayarlar","Settings",Rect2(1323,632,420,211),6]
	]
	if not paused_room:
		specs=[
			["start","GÜNÜ BAŞLAT","START DAY",Rect2(900,162,844,134),0],
			["upgrades","Geliştirmeler","Upgrades",Rect2(900,318,410,174),1],
			["rewards","Ödüller","Rewards",Rect2(1334,318,410,174),3],
			["decor","Dekorasyon","Decor",Rect2(900,514,410,174),4],
			["settings","Ayarlar","Settings",Rect2(1334,514,410,174),6],
			["ad","Reklam izle","Watch ad",Rect2(900,718,844,104),7]
		]
		if not with_ads:
			specs.pop_back()
			var rects:=[Rect2(900,162,844,164),Rect2(900,352,410,216),Rect2(1334,352,410,216),Rect2(900,594,410,216),Rect2(1334,594,410,216)]
			for i in specs.size():specs[i][3]=rects[i]
	for spec in specs:
		if paused_room and spec[0] not in ["start","settings"]:continue
		var b:=Button.new()
		var caption:=trn("Mutfağa Dön","Resume") if paused_room and spec[0]=="start" else trn(spec[1],spec[2])
		captions.append(caption)
		icons.append(spec[4])
		b.tooltip_text=caption;b.name="Object_"+str(spec[0])
		b.flat=true;b.text=""
		b.focus_mode=Control.FOCUS_ALL
		if spec[0]=="ad":reward_button=b;b.add_theme_color_override("font_color",Color.TRANSPARENT);b.add_theme_color_override("font_hover_color",Color.TRANSPARENT);b.add_theme_color_override("font_pressed_color",Color.TRANSPARENT);b.add_theme_color_override("font_focus_color",Color.TRANSPARENT);b.add_theme_color_override("font_disabled_color",Color.TRANSPARENT)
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
	if icons[i]==7:
		var disabled:=buttons[i].disabled
		draw_style_box(CafeTheme.frame("disabled" if disabled else "gold"),r)
		label_center(buttons[i].text,r.grow(-9),34,Color("b1a18b") if disabled else Color("fff4d7"))
		return
	var active:=buttons[i].is_hovered() or buttons[i].has_focus()
	draw_style_box(CafeTheme.frame("green" if play else "wood","pressed" if buttons[i].button_pressed else "hover" if active else "normal"),r)
	var core:=r.grow(-18)
	draw_set_transform(Vector2.ZERO,0,size/SIZE)
	if play and not paused_room:
		MenuArt.icon(self,0,Rect2(core.position+Vector2(40,0),Vector2(115,core.size.y)))
		label_center(captions[i],Rect2(core.position+Vector2(172,0),Vector2(core.size.x-196,core.size.y)),52)
		return
	var icon_rect:=Rect2(core.position+Vector2(55,8),Vector2(core.size.x-110,core.size.y*0.72)) if play else Rect2(core.position+Vector2(42,0),Vector2(core.size.x-84,core.size.y*.56))
	MenuArt.icon(self,icons[i],icon_rect)
	label_center(captions[i],Rect2(core.position.x,core.end.y-core.size.y*(.29 if play else .47),core.size.x,core.size.y*(.24 if play else .36)),70 if play else 38)
func _draw()->void:
	if game==null or size.x<=0 or size.y<=0:return
	draw_set_transform(Vector2.ZERO,0,size/SIZE)
	if paused_room:draw_texture_rect(ROOM,Rect2(Vector2.ZERO,SIZE),false)
	if paused_room:draw_rect(Rect2(Vector2.ZERO,SIZE),Color(0.15,0.08,0.03,0.18))
	else:panel(Rect2(871,12,902,840),Color(0.20,0.09,0.035,0.82),Color("b57b43"),36,4)
	Art.fit_region(self,Brand.logo(str(game.state.language)),Rect2(Vector2.ZERO,Brand.logo(str(game.state.language)).get_size()),Rect2(36,5,310,254) if paused_room else Rect2(155,60,624,370))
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

