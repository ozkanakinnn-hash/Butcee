extends RefCounted
## Original GDD v2.0 art direction. Keep source art separated from touch zones and GameState.
const Premium=preload("res://scripts/ui/premium_art.gd")
const BACKGROUND = preload("res://assets/art/shop-background.png")
const CLASSIC_SPRITES = preload("res://assets/art/waffle-sprites.png")
const ROUND_FOOD = preload("res://assets/art/waffle-round-classic.webp")
const WORKSTATION = preload("res://assets/art/workstation-v08.webp")
const INGREDIENT_TRAYS = preload("res://assets/art/ingredients-v08.webp")
const WAFFLE_STATES = preload("res://assets/art/waffle-states-v08.webp")
const BASE_IDS = ["milk_choc","strawberry","banana","caramel","sprinkles","kiwi","blueberry","white_choc"]
# Tight source bounds for each original prop. Full alpha and small contact shadows are retained.
const PROP_REGIONS = [
	Rect2(12,29,490,483), # bowl
	Rect2(582,2,364,511), # open iron
	Rect2(1065,175,405,341), # closed iron
	Rect2(0,610,512,359), # cutting board
	Rect2(529,602,486,368), # plate
	Rect2(1040,525,482,496), # register
]
const FOOD_REGIONS = [
	Rect2(19,29,585,545), # baked
	Rect2(649,29,584,545), # burnt
	Rect2(18,680,590,533), # batter
	Rect2(650,604,582,637), # open box
]
static func fit_region(canvas:CanvasItem,texture:Texture2D,src:Rect2,target:Rect2,tint:Color=Color.WHITE,stretch:bool=false) -> void:
	var dest:=target
	if not stretch:
		var s:=minf(target.size.x/src.size.x,target.size.y/src.size.y)
		var actual:=src.size*s
		dest=Rect2(target.get_center()-actual*0.5,actual)
	canvas.draw_texture_rect_region(texture,dest,src,tint)

static func backdrop(canvas:CanvasItem,w:float,h:float) -> void:
	window(canvas,w,h)
	foreground(canvas,w,h)

# The approved red awning / pink brick / warm wood artwork is composed
# from slices so the window-sill always lines up with the customer plane.
# Only scenery stretches to the outside of the safe interactive rectangle.
static func window(canvas:CanvasItem,w:float,h:float,parallax:float=0.0) -> void:
	full_window(canvas,Vector2(w,h),h*370.0/900.0)

static func foreground(canvas:CanvasItem,w:float,h:float) -> void:
	full_foreground(canvas,Vector2(w,h),h*370.0/900.0,h*390.0/900.0,h*837.0/900.0)

static func full_window(canvas:CanvasItem,extent:Vector2,sill:float)->void:
	var sx:=float(Premium.BACKDROP.get_width())
	var sy:=float(Premium.BACKDROP.get_height())
	canvas.draw_texture_rect_region(Premium.BACKDROP,Rect2(0,0,extent.x,sill),Rect2(0,sy*0.075,sx,sy*0.375))

static func full_foreground(canvas:CanvasItem,extent:Vector2,sill:float,worktop:float,_base:float)->void:
	var sx:=float(Premium.BACKDROP.get_width())
	var sy:=float(Premium.BACKDROP.get_height())
	canvas.draw_texture_rect_region(Premium.BACKDROP,Rect2(0,sill,extent.x,worktop-sill),Rect2(0,sy*0.45,sx,sy*0.045))
	canvas.draw_texture_rect_region(Premium.BACKDROP,Rect2(0,worktop,extent.x,extent.y-worktop),Rect2(0,sy*0.495,sx,sy*0.505))

static func prop(canvas:CanvasItem,index:int,target:Rect2,tint:Color=Color.WHITE,stretch:bool=false) -> void:
	fit_region(canvas,WORKSTATION,PROP_REGIONS[index],target,tint,stretch)

static func tray(canvas:CanvasItem,id:String,target:Rect2,tint:Color=Color.WHITE) -> bool:
	var index:=BASE_IDS.find(id)
	if index<0:return false
	var cell:=CLASSIC_SPRITES.get_size()/Vector2(4,4)
	var sprite_index:=index+8
	var src:=Rect2(Vector2(sprite_index%4,floori(float(sprite_index)/4.0))*cell+Vector2(2,18),cell-Vector2(4,36))
	fit_region(canvas,CLASSIC_SPRITES,src,target,tint)
	return true

static func food(canvas:CanvasItem,index:int,target:Rect2,tint:Color=Color.WHITE,stretch:bool=false) -> void:
	if index>=0 and index<3:
		var cell:=ROUND_FOOD.get_size()/Vector2(3,1)
		fit_region(canvas,ROUND_FOOD,Rect2(Vector2(index*cell.x,0),cell),target,tint,stretch)
	else:fit_region(canvas,WAFFLE_STATES,FOOD_REGIONS[index],target,tint,stretch)

