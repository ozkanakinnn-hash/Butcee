extends RefCounted
## Pure, deterministic visual atmosphere. The approved background remains unchanged.
## Coordinates below are the original 1672x941 painted source, not screen pixels.
const SOURCE:=Vector2(1672,941)
const WINDOW:=Rect2(231,145,1287,289)
const WINDOW_SLICE_Y:=65.0
const WINDOW_SLICE_H:=373.0
const DAY_SECONDS:=120.0

static func elapsed(state:Dictionary)->float:
	var remaining:=float(state.get("closing",0.0)) if state.get("phase","day")=="closing" else float(state.get("time",DAY_SECONDS))
	var duration:=maxf(DAY_SECONDS,float(state.get("day_duration",DAY_SECONDS)))
	return clampf((duration-remaining)*DAY_SECONDS/duration,0.0,DAY_SECONDS)

static func weather(day:int)->String:
	# A visual-only calendar. Stable on reload; never consumes the model RNG.
	match posmod(maxi(day,1),7):
		2,6:return "cloudy"
		4:return "rain"
		_:return "clear"

static func profile(day:int,seconds:float)->Dictionary:
	var u:=clampf(seconds/DAY_SECONDS,0,1)
	var morning:=1.0-smoothstep(0.02,0.40,u)
	var evening:=smoothstep(0.57,0.98,u)
	var w:=weather(day)
	var cloud:=0.0 if w=="clear" else 0.56 if w=="cloudy" else 1.0
	return {"morning":morning,"evening":evening,"cloud":cloud,"weather":w,
		"phase":"morning" if u<0.30 else "afternoon" if u<0.68 else "evening",
		"outdoor":Color("fff2d7").lerp(Color("bfccdc"),cloud*0.65).lerp(Color("979dc8"),evening*0.65),
		"shadow_shift":Vector2(5.0-8.0*evening,3.0),
		"lamp":0.22+evening*0.65+cloud*0.16}

static func budget(quality:String)->Dictionary:
	match quality:
		"low":return {"birds":2,"rain":18,"water":4,"lamps":1}
		"medium":return {"birds":3,"rain":32,"water":7,"lamps":2}
		_:return {"birds":5,"rain":50,"water":11,"lamps":3}

static func source_transform(extent:Vector2,sill:float,origin:Vector2=Vector2.ZERO)->Transform2D:
	var sy:=maxf(0.001,sill/WINDOW_SLICE_H)
	return Transform2D(Vector2(maxf(0.001,extent.x/SOURCE.x),0),Vector2(0,sy),origin+Vector2(0,-WINDOW_SLICE_Y*sy))

static func ferry_pose(seconds:float,day:int)->Dictionary:
	var u:=fposmod((seconds+float(day%5)*3.4)/26.0,1.0)
	var direction:=1.0 if posmod(floori((seconds+float(day%5)*3.4)/26.0),2)==0 else -1.0
	var x:=lerpf(805,1050,u if direction>0 else 1.0-u)
	var opacity:=smoothstep(0.0,0.11,u)*(1.0-smoothstep(0.89,1.0,u))
	return {"center":Vector2(x,360+sin(seconds*2.0)*0.9),"direction":direction,"alpha":opacity}

static func bird_pose(seconds:float,index:int,day:int)->Dictionary:
	var u:=fposmod((seconds+float(day%6)*2.0-float(index)*0.47)/19.0,1.0)
	var x:=lerpf(565,1300,u)
	var y:=207.0+16.0*sin(u*TAU+0.4)+float(index%3)*14.0
	return {"center":Vector2(x,y),"wing":sin(seconds*8.8+float(index)*0.92),
		"alpha":smoothstep(0.0,0.08,u)*(1.0-smoothstep(0.90,1.0,u))}

static func rain_segment(seconds:float,index:int)->PackedVector2Array:
	var x:=WINDOW.position.x+12+fposmod(float(index)*131.77+seconds*57.0,WINDOW.size.x-30)
	var y:=WINDOW.position.y+25+fposmod(float(index)*79.19+seconds*154.0,WINDOW.size.y-54)
	var a:=Vector2(x,y)
	var tail:=Vector2(minf(x+5.0,WINDOW.end.x-3.0),minf(y+14.0,WINDOW.end.y-4.0))
	return PackedVector2Array([a,tail])

static func quad(canvas:CanvasItem,r:Rect2,top:Color,bottom:Color)->void:
	if not r.has_area():return
	canvas.draw_polygon(PackedVector2Array([r.position,Vector2(r.end.x,r.position.y),r.end,Vector2(r.position.x,r.end.y)]),PackedColorArray([top,top,bottom,bottom]))

static func draw_ferry(canvas:CanvasItem,p:Dictionary,seconds:float,tint:Color)->void:
	var c:Vector2=p.center
	var a:float=p.alpha
	if a<=0.01:return
	var d:float=p.direction
	# A small moving city ferry on the clear water lane, distinct from the
	# original painted ferry farther along the quay.
	var wake:=Color("d4f5ff").lerp(tint,0.35);wake.a=a*0.65
	for n in range(3):
		var k:=float(n)
		var origin:=c-Vector2(d*(19+k*7),-5+k*1.8)
		canvas.draw_line(origin,origin-Vector2(d*(17-k*2),0)+Vector2(0,sin(seconds*3+k)*1.0),Color(wake,wake.a*(1-k*0.18)),1.3,true)
	var hull:=PackedVector2Array([c+Vector2(-27,-5),c+Vector2(28,-5),c+Vector2(21,4),c+Vector2(-20,4)])
	canvas.draw_colored_polygon(hull,Color(Color("20374a").lerp(tint,0.18),a))
	canvas.draw_colored_polygon(PackedVector2Array([c+Vector2(-25,-5),c+Vector2(27,-5),c+Vector2(22,0),c+Vector2(-21,0)]),Color(Color("fff6dd").lerp(tint,0.24),a))
	canvas.draw_rect(Rect2(c+Vector2(-19,-15),Vector2(37,11)),Color(Color("f6edda").lerp(tint,0.24),a))
	canvas.draw_rect(Rect2(c+Vector2(-12,-20),Vector2(24,5)),Color(Color("e1a34c").lerp(tint,0.22),a))
	canvas.draw_rect(Rect2(c+Vector2(-7,-24),Vector2(6,5)),Color(Color("cf633b").lerp(tint,0.24),a))
	for i in range(5):canvas.draw_rect(Rect2(c+Vector2(-16+i*7,-12),Vector2(4,5)),Color(Color("31566c").lerp(tint,0.23),a))
	canvas.draw_line(c+Vector2(-23,-5),c+Vector2(23,-5),Color(1,0.97,0.79,a*0.85),1.0,true)

static func draw_bird(canvas:CanvasItem,p:Dictionary,evening:float)->void:
	var c:Vector2=p.center
	var wing:float=p.wing
	var alpha:float=p.alpha
	if alpha<=0.01:return
	var col:=Color(Color("f5f4e9").lerp(Color("bdb8cc"),evening*0.63),alpha*0.88)
	var shade:=Color(0.19,0.28,0.37,alpha*0.56)
	var left:=c+Vector2(-10.0,-wing*6.0)
	var right:=c+Vector2(10.0,-wing*6.0)
	canvas.draw_polyline(PackedVector2Array([left,c+Vector2(-5,-2-wing*2),c,c+Vector2(5,-2-wing*2),right]),shade,3.3,true)
	canvas.draw_polyline(PackedVector2Array([left,c+Vector2(-5,-3-wing*2),c-Vector2(0,1),c+Vector2(5,-3-wing*2),right]),col,2.0,true)

static func draw_exterior(canvas:CanvasItem,extent:Vector2,sill:float,day:int,seconds:float,quality:String,has_water:bool=true,origin:Vector2=Vector2.ZERO)->void:
	if sill<=0 or extent.x<=0:return
	var p:=profile(day,seconds)
	var b:=budget(quality)
	canvas.draw_set_transform_matrix(source_transform(extent,sill,origin))
	# Only the outdoor window pane receives sky colour. The approved awning,
	# frame, lamp fixtures and indoor counter are never replaced.
	var morning:float=p.morning
	var evening:float=p.evening
	var cloud:float=p.cloud
	var sky_top:=Color(0.98,0.71,0.42,0.10*morning)
	var sky_bottom:=Color(1.0,0.73,0.40,0.20*morning)
	if evening>0:
		sky_top=Color(0.30,0.33,0.55,0.40*evening)
		sky_bottom=Color(0.92,0.49,0.29,0.25*evening)
	var sky:=Rect2(WINDOW.position,Vector2(WINDOW.size.x,211))
	quad(canvas,Rect2(sky.position,Vector2(sky.size.x,28)),Color(sky_top,0.0),sky_top)
	quad(canvas,Rect2(sky.position+Vector2(0,28),Vector2(sky.size.x,sky.size.y-28)),sky_top,sky_bottom)
	quad(canvas,Rect2(Vector2(WINDOW.position.x,356),Vector2(WINDOW.size.x,78)),sky_bottom,Color(sky_bottom,sky_bottom.a*0.62))
	if cloud>0:
		quad(canvas,Rect2(WINDOW.position+Vector2(0,16),Vector2(WINDOW.size.x,WINDOW.size.y-16)),Color(0.33,0.43,0.56,cloud*0.25),Color(0.53,0.62,0.65,cloud*0.16))
	# Animated, bounded reflections stay inside the water and away from the
	# foreground arches/lamps. They are painted before customers and HUD.
	if has_water:
		for i in range(int(b.water)):
			var x:=835+fposmod(float(i)*41.7+seconds*10.5,397)
			var y:=363+float(i%3)*5.0
			var glow:=(0.3+0.7*absf(sin(seconds*2+float(i)*1.75)))*(1.0-cloud*0.45)
			canvas.draw_line(Vector2(x,y),Vector2(minf(x+8+(i%3)*5,1238),y),Color(0.94,0.98,1.0,glow*0.36),1.5,true)
		draw_ferry(canvas,ferry_pose(seconds,day),seconds,p.outdoor)
	for i in range(int(b.birds)):
		var bird:=bird_pose(seconds,i,day)
		bird.alpha=float(bird.alpha)*(1.0-cloud*0.5)
		draw_bird(canvas,bird,evening)
	if p.weather=="rain":
		for i in range(int(b.rain)):
			var line:=rain_segment(seconds,i)
			canvas.draw_line(line[0],line[1],Color(0.83,0.91,1.0,0.22+0.10*float(i%3)/2.0),1.4,true)
	canvas.draw_set_transform(Vector2.ZERO)

static func draw_counter_light(canvas:CanvasItem,p:Dictionary,quality:String)->void:
	# Subtle warm pools across wood, behind all equipment. No dark overlay on
	# order icons, timers, ingredients, customers or touch targets.
	var evening:float=p.evening
	var cloud:float=p.cloud
	if evening>0.001 or cloud>0.001:
		quad(canvas,Rect2(0,390,1800,510),Color(0.32,0.24,0.35,0.075*evening+0.045*cloud),Color(0.42,0.26,0.19,0.035*evening+0.018*cloud))
	var lamp:float=p.lamp
	var layers:=int(budget(quality).lamps)
	for x in [500.0,934.0,1375.0]:
		for n in range(layers):
			var k:=float(n)
			var r:=Rect2(x-120-k*25,392+k*12,240+k*50,101+k*30)
			quad(canvas,r,Color(1.0,0.85,0.48,lamp*0.032/float(layers)),Color(1.0,0.72,0.4,0.0))

