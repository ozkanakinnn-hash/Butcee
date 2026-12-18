extends RefCounted
## Visual projection utility; no writes to stock, recipe or saved game.
const FOOD_DIAMETER:=172.0
const SAUCE_FRACTION:=0.30
const SURFACE_FRACTION:=0.40
const SAUCE_ASPECT:=0.75
const SAUCE_RAD:=FOOD_DIAMETER*SAUCE_FRACTION
const TRAY_IDS:=["milk_choc","strawberry","banana","caramel","sprinkles","kiwi","blueberry","white_choc"]

static func waffle_rect(center:Vector2,diameter:float)->Rect2:
	var extent:=Vector2(diameter*1.12,diameter*0.84)
	return Rect2(center-extent/2,extent)

static func sauce_coords(center:Vector2,point:Vector2)->Vector2:
	return (point-center)/Vector2(SAUCE_RAD,SAUCE_RAD*SAUCE_ASPECT)

static func sauce_contact(center:Vector2,normalized:Vector2)->Vector2:
	return center+normalized*Vector2(SAUCE_RAD,SAUCE_RAD*SAUCE_ASPECT)

static func tray_well(r:Rect2)->Rect2:
	return Rect2(r.position+Vector2(9,8),Vector2(maxf(1,r.size.x-18),maxf(1,r.size.y-24)))

static func tray_surface_region(texture_size:Vector2,id:String,fraction:float)->Rect2:
	var i:=TRAY_IDS.find(id)
	if i<0:return Rect2()
	var cell:=texture_size/Vector2(4,2)
	var base:=Vector2(i%4,floori(i/4.0))*cell
	# Inside the illustrated food, never including steel or adjacent tiles.
	return Rect2(base+cell*Vector2(0.11,0.235),cell*Vector2(0.78*clampf(fraction,0,1),0.45))

static func piece_pose(center:Vector2,diameter:float,n:int,front:bool)->Dictionary:
	var d:=diameter*(1.04 if front else 0.90)
	var y:=diameter*0.23 if front else -diameter*0.21
	var angle:=(-0.24 if n%2==0 else 0.18)+(-0.08 if front else 0.10)
	return {"center":center+Vector2(0,y),"diameter":d,"angle":angle,"aspect":0.81 if front else 0.76}

static func soft_shadow()->GradientTexture2D:
	var gradient:=Gradient.new()
	gradient.offsets=PackedFloat32Array([0.0,0.36,0.74,1.0])
	gradient.colors=PackedColorArray([Color(0.14,0.065,0.035,1),Color(0.14,0.065,0.035,0.80),Color(0.14,0.065,0.035,0.24),Color(0.14,0.065,0.035,0)])
	var texture:=GradientTexture2D.new()
	texture.width=96;texture.height=96;texture.gradient=gradient
	texture.fill=GradientTexture2D.FILL_RADIAL
	texture.fill_from=Vector2(0.5,0.5);texture.fill_to=Vector2(1,0.5)
	return texture



## Equal-area deterministic distribution across the intact waffle's top ellipse.
static func fruit_slot_count(types:int)->int:
	return 0 if types<=0 else maxi(types,mini(types*7,28))

static func surface_sample(index:int,total:int,phase:float=0.0,radius:float=0.77)->Vector2:
	if total<=0:return Vector2.ZERO
	var r:=radius*sqrt((float(index)+0.5)/float(total))
	var a:=float(index)*2.39996323+phase
	return Vector2(cos(a),sin(a)*0.72)*r
