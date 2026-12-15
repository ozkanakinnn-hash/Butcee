extends RefCounted
## New original separated utensils, fruit and prop parts.
const Art=preload("res://scripts/ui/kitchen_art.gd")
const TOOLS=preload("res://assets/art/motion-tools-v082.webp")
const FX=preload("res://assets/art/motion-fx-v082.webp")
const TOOL_REGIONS=[
	Rect2(41,42,304,308), # ladle
	Rect2(392,41,314,312), # whisk
	Rect2(741,82,326,249), # bare cut board
	Rect2(1100,120,321,172), # knife
	Rect2(55,394,279,293), # strawberry
	Rect2(414,423,259,248), # banana
	Rect2(759,410,291,273), # kiwi
	Rect2(1146,435,238,226), # blueberry
	Rect2(38,804,297,200), # sprinkles
	Rect2(384,808,325,176), # spatula
	Rect2(733,785,329,251), # closed box
	Rect2(1102,786,319,233), # cook's glove
]
const FX_REGIONS=[
	Rect2(76,110,476,438), # bowl without utensil
	Rect2(828,73,225,491), # squeeze bottle
	Rect2(219,764,191,352), # steam curl
	Rect2(826,682,213,488), # steam curl 2
]
const FRUIT_INDEX={"strawberry":4,"banana":5,"kiwi":6,"blueberry":7,"sprinkles":8}
# Separate original iron's lower fixed body, inner plate of the moving lid and
# the outer steel face. Both faces project against the same back hinge.
const IRON_BODY=Rect2(584,281,361,233)
const IRON_INNER=Rect2(585,2,359,280)
const IRON_OUTER=Rect2(1065,175,405,245)
# Classic rounded purple-steel waffle iron, cut into the same physical hinge
# planes as the GDD2 animation. Original square-art regions remain available.
const CLASSIC_IRON_BODY=Rect2(351,471,258,151)
const CLASSIC_IRON_INNER=Rect2(353,321,253,164)
const CLASSIC_IRON_OUTER=Rect2(24,380,265,143)
const BOX_BASE=Rect2(660,854,568,378)
const BOX_LID=Rect2(650,604,582,265)

static func tool(canvas:CanvasItem,i:int,target:Rect2,tint:Color=Color.WHITE,stretch:bool=false)->void:
	Art.fit_region(canvas,TOOLS,TOOL_REGIONS[i],target,tint,stretch)

static func effect(canvas:CanvasItem,i:int,target:Rect2,tint:Color=Color.WHITE,stretch:bool=false)->void:
	Art.fit_region(canvas,FX,FX_REGIONS[i],target,tint,stretch)

static func piece(canvas:CanvasItem,id:String,target:Rect2,tint:Color=Color.WHITE)->bool:
	if not FRUIT_INDEX.has(id):return false
	tool(canvas,int(FRUIT_INDEX[id]),target,tint)
	return true

static func hinge_pose(r:Rect2,opening:float)->Dictionary:
	var a:=clampf(opening,0.0,1.0)*PI/2.0
	var hinge:=r.position+Vector2(96.5,110)
	# Project the edge of a physical lid onto the screen; the near face flips
	# exactly when the lid is seen edge-on. There is no whole-sprite crossfade.
	var extension:=76.0*cos(a)-126.0*sin(a)
	var h:=maxf(4.0,absf(extension))
	return {"hinge":hinge,"inside":extension<0.0,"lid":Rect2(hinge.x-83.0,hinge.y+minf(0.0,extension),166.0,h),"body":Rect2(r.position+Vector2(13,107),Vector2(167,106))}

static func iron_body(canvas:CanvasItem,pose:Dictionary)->void:
	Art.fit_region(canvas,Art.CLASSIC_SPRITES,CLASSIC_IRON_BODY,pose.body,Color.WHITE,true)

static func iron_lid(canvas:CanvasItem,pose:Dictionary)->void:
	Art.fit_region(canvas,Art.CLASSIC_SPRITES,CLASSIC_IRON_INNER if pose.inside else CLASSIC_IRON_OUTER,pose.lid,Color.WHITE,true)
