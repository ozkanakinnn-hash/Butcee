extends RefCounted
## Preserve the approved backdrop. Optional colors and hand-drawn accents sit
## behind the stations, never cover controls or change gameplay.
const Engagement = preload("res://scripts/core/engagement.gd")

static func draw(canvas: CanvasItem,e: Dictionary,w: float,h: float,english: bool=false,stars: bool=true) -> void:
	var wall:=Engagement.equipped_color(e,"wall")
	var counter:=Engagement.equipped_color(e,"counter")
	var light:=Engagement.equipped_color(e,"light")
	if e.equipped.wall!="wall_classic":
		canvas.draw_rect(Rect2(0,0,w*0.10,h*0.47),Color(wall,0.38))
		canvas.draw_rect(Rect2(w*0.90,0,w*0.10,h*0.47),Color(wall,0.38))
	if e.equipped.counter!="counter_classic":
		canvas.draw_rect(Rect2(0,h*0.48,w,h*0.52),Color(counter,0.32))
		for i in range(1,6):
			canvas.draw_line(Vector2(0,h*(0.48+i*0.075)),Vector2(w,h*(0.48+i*0.075)),Color(counter.darkened(0.3),0.30),2.0,true)
	if e.equipped.light!="light_classic":
		for i in range(3):
			var center:=Vector2(w*(0.28+0.22*i),h*0.12)
			for j in range(6,0,-1):
				canvas.draw_circle(center,18.0*j,Color(light,0.026))
	if e.equipped.sign!="sign_classic":
		var sign:=Engagement.equipped_color(e,"sign")
		var rect:=Rect2(w*0.015,h*0.17,w*0.095,h*0.085)
		canvas.draw_rect(rect,sign.darkened(0.4))
		canvas.draw_rect(rect.grow(-4),sign)
		var font:=ThemeDB.fallback_font
		canvas.draw_string(font,rect.position+Vector2(6,rect.size.y*0.67),"★ Waffle" if e.equipped.sign=="sign_gift" else "Waffle",HORIZONTAL_ALIGNMENT_CENTER,rect.size.x-12,clampi(int(w*0.015),12,25),Color("fff4da"))
	if e.equipped.decor=="decor_bunting":
		canvas.draw_line(Vector2(0,h*0.045),Vector2(w,h*0.045),Color("a86b40"),3,true)
		var colors:=[Color("e3a3bd"),Color("8fcea6"),Color("ffd58a")]
		for i in range(16):
			var x:=w*float(i)/16.0
			canvas.draw_colored_polygon(PackedVector2Array([Vector2(x+4,h*0.045),Vector2(x+w/16.0-4,h*0.045),Vector2(x+w/32.0,h*0.10)]),colors[i%3])
	elif e.equipped.decor=="decor_plants":
		for x in [w*0.035,w*0.965]:
			canvas.draw_rect(Rect2(x-18,h*0.43,36,29),Color("a96d40"))
			for i in range(5):
				var center:=Vector2(x+(i-2)*10,h*0.42-absf(i-2)*7)
				canvas.draw_circle(center,13,Color("75a963") if i%2==0 else Color("468458"))

	if stars:draw_stars(canvas,e,w,h)

## Seasonal and purchased accents hang behind guests and order cards.
static func draw_stars(canvas: CanvasItem,e: Dictionary,w: float,h: float) -> void:
	var season:=str(e.active_event)
	if e.equipped.decor=="decor_stars" or not season.is_empty():
		var colors:Dictionary={"love":Color("f38aa2"),"winter":Color("cedeeb"),"summer":Color("ffda72")}
		var tint:Color=colors.get(season,Color("ffd574"))
		for i in range(9):
			var p:=Vector2(w*(0.06+i*0.11),h*0.065)
			var pts:=PackedVector2Array()
			for n in range(10):
				var angle:float=-PI*0.5+n*PI/5.0
				pts.append(p+Vector2(cos(angle),sin(angle))*(15.0 if n%2==0 else 6.5))
			canvas.draw_colored_polygon(pts,tint)
