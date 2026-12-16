extends RefCounted
## Normalized independent animation frames in original transparent atlases.
const Art=preload("res://scripts/ui/kitchen_art.gd")
const Motion=preload("res://scripts/ui/character_motion.gd")
const ADULT_PATH="res://assets/art/characters-adult-v083.webp"
const YOUNG_PATH="res://assets/art/characters-young-v083.webp"
const SECURITY_PATH="res://assets/art/characters-security-v083.webp"
const FRAME:=Vector2(320,320)
const COLUMNS:=3
const SECURITY_COLUMNS:=4
const SECURITY_KINDS=["help","nonpayer","thief","municipal"]
const ADULT=preload("res://assets/art/characters-adult-v083.webp")
const YOUNG=preload("res://assets/art/characters-young-v083.webp")
const SECURITY=preload("res://assets/art/characters-security-v083.webp")

static func texture(path:String)->Texture2D:
	match path:
		ADULT_PATH:return ADULT
		YOUNG_PATH:return YOUNG
		SECURITY_PATH:return SECURITY
	return null

static func location(profile:String,pose:int)->Dictionary:
	var idx:=Motion.PROFILES.find(profile)
	if idx<0:return {}
	var path:=ADULT_PATH if idx<3 else YOUNG_PATH
	return {"path":path,"rect":Rect2(Vector2(idx%3,clampi(pose,0,5))*FRAME,FRAME)}

static func security_location(kind:String,pose:int)->Dictionary:
	var idx:=SECURITY_KINDS.find(kind)
	if idx<0:return {}
	return {"path":SECURITY_PATH,"rect":Rect2(Vector2(idx,clampi(pose,0,2))*FRAME,FRAME)}

static func draw_customer(canvas:CanvasItem,profile:String,pose:int,center:Vector2,dimensions:Vector2,tint:Color=Color.WHITE)->bool:
	if profile=="nonpayer":
		return draw_security(canvas,"nonpayer",1 if pose==Motion.POSE_EAT else 2 if pose==Motion.POSE_ANGRY or pose==Motion.POSE_HAPPY else 0,center,dimensions,tint)
	var spec:=location(profile,pose)
	if spec.is_empty():return false
	var atlas:=texture(spec.path)
	if atlas==null:return false
	Art.fit_region(canvas,atlas,spec.rect,Rect2(center-dimensions*0.5,dimensions),tint)
	return true

static func draw_security(canvas:CanvasItem,kind:String,pose:int,center:Vector2,dimensions:Vector2,tint:Color=Color.WHITE)->bool:
	var spec:=security_location(kind,pose)
	if spec.is_empty():return false
	var atlas:=texture(spec.path)
	if atlas==null:return false
	Art.fit_region(canvas,atlas,spec.rect,Rect2(center-dimensions*0.5,dimensions),tint)
	return true

# The remaining 22 identities use their own original portrait instead of sharing
# a mismatched rig. Animate layers in canvas space; the original sheet is unchanged.
const PORTRAITS=preload("res://assets/art/customers-v3.png")
const Personas=preload("res://scripts/core/customer_personas.gd")

static func persona_location(id:String,pose:int)->Dictionary:
	var persona:=Personas.get_persona(id)
	if persona.has("rig"):return location(str(persona.rig),pose)
	if not persona.has("cell"):return {}
	var cell:int=persona.cell
	var extent:=PORTRAITS.get_size()/5.0
	return {"path":"res://assets/art/customers-v3.png","rect":Rect2(Vector2(cell%5,floori(cell/5.0))*extent,extent).grow(-1.5)}

static func portrait_rect(center:Vector2,dimensions:Vector2)->Rect2:
	var extent:=dimensions*0.79
	return Rect2(center-extent*0.5+Vector2(0,dimensions.y*0.06),extent)

static func draw_persona(canvas:CanvasItem,id:String,pose:int,center:Vector2,dimensions:Vector2,tint:Color,age:float,low:bool)->bool:
	var persona:=Personas.get_persona(id)
	if persona.is_empty():return false
	if persona.has("rig"):return draw_customer(canvas,str(persona.rig),pose,center,dimensions,tint)
	var spec:=persona_location(id,pose)
	var target:=portrait_rect(center,dimensions)
	var src:Rect2=spec.rect
	Art.fit_region(canvas,PORTRAITS,src,target,tint,true)
	if not low and pose in [Motion.POSE_ANGRY,Motion.POSE_EAT,Motion.POSE_HAPPY]:
		# Local mouth deformation samples the portrait's own pixels (not another
		# customer). The cheek, jaw and background outside the small patch stay intact.
		var mouth:Vector2=Motion.MOUTH[int(persona.cell)]
		var region:=Rect2(mouth-Vector2(.115,.08),Vector2(.23,.16))
		var patch_src:=Rect2(src.position+region.position*src.size,region.size*src.size)
		var patch_target:=Rect2(target.position+region.position*target.size,region.size*target.size)
		var deform:=1.03 if pose==Motion.POSE_HAPPY else 1.22 if pose==Motion.POSE_ANGRY else 1.08+0.16*absf(sin(age*10.0))
		var new_h:=patch_src.size.y*deform
		patch_src.position.y-=(new_h-patch_src.size.y)*0.5
		patch_src.size.y=new_h
		canvas.draw_texture_rect_region(PORTRAITS,patch_target,patch_src,tint)
	return true

static func gesture(id:String,pose:int,age:float,low:bool)->Dictionary:
	var persona:=Personas.get_persona(id)
	if persona.is_empty() or low:return {"angle":0.0,"scale":Vector2.ONE}
	var motion:=str(persona.motion)
	var angle:=0.0
	var scale:=Vector2.ONE
	if pose in [Motion.POSE_WALK_A,Motion.POSE_WALK_B]:
		angle=sin(age*18.0)*(0.043 if motion=="fidget" else 0.026)
		scale.y=1.0+0.025*absf(sin(age*18.0))
	elif pose==Motion.POSE_ANGRY:
		angle=sin(age*10.5)*0.025 if motion=="fidget" else -0.035
		scale=Vector2(1.025,0.985)
	elif pose==Motion.POSE_EAT:
		scale=Vector2(1.0+0.017*sin(age*12.0),1.0-0.017*sin(age*12.0))
	elif pose==Motion.POSE_HAPPY:
		angle=sin(age*7.5)*0.025
		scale=Vector2(0.98,1.025)
	else:
		match motion:
			"look":angle=sin(age*2.8)*0.042
			"gentle":angle=sin(age*1.8)*0.014
			"bounce":scale=Vector2(1.0+0.02*sin(age*5.0),1.0-0.02*sin(age*5.0))
			"fidget":angle=sin(age*8.2)*0.022
	return {"angle":angle,"scale":scale}
