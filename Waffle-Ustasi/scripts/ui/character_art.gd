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
