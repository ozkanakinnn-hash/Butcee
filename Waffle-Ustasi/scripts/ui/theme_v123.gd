extends RefCounted
## One original, nine-slice cafe button family shared by Control and canvas UI.
const SHEET=preload("res://assets/art/ui/cafe-buttons-v123.png")
const PAUSE_ICONS=preload("res://assets/art/ui/cafe-pause-icons-v123.png")
const ICONS=preload("res://assets/art/menu-icons-v107.webp")
const KINDS=["wood","green","red","gold","blue","disabled","cream","panel"]
static var frames:Dictionary={}
static var icons:Dictionary={}
static func kind(color:Color)->String:
	if color.get_luminance()>.67:return "cream"
	if color.r>0.60 and color.g>0.36 and color.b<color.g*.83:return "gold"
	if color.g>color.r*1.08 and color.g>color.b*1.08:return "green"
	if color.b>color.r*1.25 and color.b>color.g*1.04:return "blue"
	if color.r>.64 and color.r>color.g*1.55 and color.r>color.b*1.45 and color.g<.43:return "red"
	return "wood"
static func frame(name:String="wood",state:String="normal",compact:bool=false)->StyleBoxTexture:
	var key:=name+":"+state+":"+str(compact)
	if frames.has(key):return frames[key]
	var box:=StyleBoxTexture.new()
	box.texture=SHEET
	box.region_rect=Rect2(0,maxi(0,KINDS.find(name))*144,384,144)
	for side in [SIDE_LEFT,SIDE_TOP,SIDE_RIGHT,SIDE_BOTTOM]:
		box.set_texture_margin(side,35 if side in [SIDE_LEFT,SIDE_RIGHT] else ((15 if side==SIDE_TOP else 23) if compact else (23 if side==SIDE_TOP else 33)))
		box.set_content_margin(side,(20 if compact else 28) if side in [SIDE_LEFT,SIDE_RIGHT] else (4 if side==SIDE_TOP else 14) if compact else (18 if side==SIDE_TOP else 30))
	box.modulate_color=Color(.84,.78,.69) if state=="pressed" else Color(1.10,1.10,1.07) if state=="hover" else Color.WHITE
	frames[key]=box
	return box
static func apply_button(b:Button,color:Color)->void:
	var name:=kind(color)
	for state in ["normal","hover","pressed","disabled"]:
		b.add_theme_stylebox_override(state,frame("disabled" if state=="disabled" else name,state,true))
	var focus:=StyleBoxFlat.new()
	focus.bg_color=Color.TRANSPARENT;focus.border_color=Color("fff3c5")
	focus.set_border_width_all(3);focus.set_corner_radius_all(21)
	b.add_theme_stylebox_override("focus",focus)
	var ink:=Color("4b2514") if name in ["cream","gold"] else Color("fff7d9")
	for state in ["font_color","font_hover_color","font_pressed_color","font_focus_color"]:b.add_theme_color_override(state,ink)
	b.add_theme_color_override("font_disabled_color",Color("e4d6be"))
	b.add_theme_constant_override("outline_size",0)
	b.add_theme_constant_override("h_separation",10)
	b.text_overrun_behavior=TextServer.OVERRUN_TRIM_ELLIPSIS
static func menu_icon(i:int)->Texture2D:
	if not icons.has(i):
		var t:=AtlasTexture.new()
		t.atlas=ICONS;t.region=Rect2((i%4)*320,floori(i/4.0)*320,320,320)
		icons[i]=t
	return icons[i]
static func decorate(b:Button,i:int,width:int=58)->void:
	b.icon=menu_icon(i);b.expand_icon=true
	b.add_theme_constant_override("icon_max_width",width)

static func pause_icon(b:Button,i:int)->void:
	var key:="pause:"+str(i)
	if not icons.has(key):
		var t:=AtlasTexture.new()
		t.atlas=PAUSE_ICONS;t.region=Rect2((i%3)*192,floori(i/3.0)*192,192,192)
		icons[key]=t
	b.icon=icons[key];b.expand_icon=true;b.add_theme_constant_override("icon_max_width",100)
