extends Control
## Diegetic HUD pieces: calendar page, wall clock, coin counter, pause button.
signal pressed
var kind:="calendar"
var caption:="Gün"
var text:="":
	set(value):
		if text!=value:
			text=value
			queue_redraw()

func setup(k:String,min_size:Vector2,label_:String="")->Control:
	kind=k;caption=label_;custom_minimum_size=min_size
	mouse_filter=Control.MOUSE_FILTER_STOP if kind=="pause" else Control.MOUSE_FILTER_IGNORE
	return self

func _gui_input(event:InputEvent)->void:
	if kind!="pause":return
	var released:bool=(event is InputEventMouseButton and event.button_index==MOUSE_BUTTON_LEFT and not event.pressed) or (event is InputEventScreenTouch and not event.pressed)
	if released:
		accept_event()
		pressed.emit()

func _box(fill:Color,border:Color,radius:int,width:int)->StyleBoxFlat:
	var s:=StyleBoxFlat.new();s.bg_color=fill;s.border_color=border
	s.set_border_width_all(width);s.set_corner_radius_all(radius);s.anti_aliasing=true
	s.shadow_color=Color(0.25,0.10,0.05,0.45);s.shadow_size=5;s.shadow_offset=Vector2(0,3)
	return s

func _text(value:String,pos:Vector2,width:float,font_size:int,color:Color,outline:int=0)->void:
	var font:=get_theme_default_font()
	if outline>0:draw_string_outline(font,pos,value,HORIZONTAL_ALIGNMENT_CENTER,width,font_size,outline,Color("562719"))
	draw_string(font,pos,value,HORIZONTAL_ALIGNMENT_CENTER,width,font_size,color)

func _draw()->void:
	var r:=Rect2(Vector2.ZERO,size)
	match kind:
		"calendar":
			var page:=Rect2(r.position+Vector2(4,4),r.size-Vector2(8,8))
			draw_style_box(_box(Color("fffdf7"),Color("5b3a28"),10,3),page)
			draw_style_box(_box(Color("d8453a"),Color("5b3a28"),10,3),Rect2(page.position,Vector2(page.size.x,page.size.y*0.32)))
			_text(caption,page.position+Vector2(0,page.size.y*0.25),page.size.x,int(page.size.y*0.2),Color.WHITE,3)
			_text(text,page.position+Vector2(0,page.size.y*0.88),page.size.x,int(page.size.y*0.5),Color("3b2318"))
		"clock":
			var c:=r.get_center()
			var rad:=minf(r.size.x,r.size.y)*0.46
			draw_circle(c+Vector2(0,3),rad+2,Color(0.25,0.10,0.05,0.4))
			draw_circle(c,rad,Color("6b3e22"))
			draw_circle(c,rad*0.86,Color("fff6e2"))
			for k_ in range(12):
				var a:=TAU*k_/12.0
				draw_line(c+Vector2(cos(a),sin(a))*rad*0.72,c+Vector2(cos(a),sin(a))*rad*0.82,Color("5b3a28"),2.5)
			_text(text,c+Vector2(-rad,rad*0.22),rad*2,int(rad*0.6),Color("3b2318"))
		"coins":
			draw_style_box(_box(Color(0.17,0.09,0.05,0.85),Color("ffcc64"),int(r.size.y*0.5),3),r)
			var c:=Vector2(r.size.y*0.5,r.size.y*0.5)
			draw_circle(c,r.size.y*0.36,Color("c98a1c"))
			draw_circle(c,r.size.y*0.27,Color("ffd25a"))
			var font:=get_theme_default_font()
			var fs:=int(r.size.y*0.52)
			draw_string_outline(font,Vector2(r.size.y*0.98,r.size.y*0.7),text,HORIZONTAL_ALIGNMENT_LEFT,-1,fs,4,Color("562719"))
			draw_string(font,Vector2(r.size.y*0.98,r.size.y*0.7),text,HORIZONTAL_ALIGNMENT_LEFT,-1,fs,Color("fff2cf"))
		"pause":
			var c:=r.get_center()
			var rad:=minf(r.size.x,r.size.y)*0.46
			draw_circle(c+Vector2(0,3),rad,Color(0.25,0.10,0.05,0.45))
			draw_circle(c,rad,Color("3b2318"))
			draw_circle(c,rad*0.84,Color("fff2cf"))
			draw_rect(Rect2(c+Vector2(-rad*0.36,-rad*0.42),Vector2(rad*0.24,rad*0.84)),Color("3b2318"))
			draw_rect(Rect2(c+Vector2(rad*0.12,-rad*0.42),Vector2(rad*0.24,rad*0.84)),Color("3b2318"))
