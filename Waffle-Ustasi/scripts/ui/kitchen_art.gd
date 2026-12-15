extends RefCounted
## Original v0.8 art direction. Keep source art separated from touch zones and GameState.
const BACKGROUND = preload("res://assets/art/shop-background-v08.webp")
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

static func window(canvas:CanvasItem,w:float,h:float,parallax:float=0.0) -> void:
	# No objects are baked into the shop. Align the original 4 layers with
	# the gameplay logical geometry (customer window 0..370, counter 390..837).
	var sx:=float(BACKGROUND.get_width())
	canvas.draw_texture_rect_region(BACKGROUND,Rect2(0,0,w,h*370.0/900.0),Rect2(7.0+clampf(parallax,-6.0,6.0),0,sx-14.0,393))

static func foreground(canvas:CanvasItem,w:float,h:float) -> void:
	var sx:=float(BACKGROUND.get_width())
	canvas.draw_texture_rect_region(BACKGROUND,Rect2(0,h*370.0/900.0,w,h*20.0/900.0),Rect2(0,393,sx,41))
	canvas.draw_texture_rect_region(BACKGROUND,Rect2(0,h*390.0/900.0,w,h*447.0/900.0),Rect2(0,434,sx,324))
	canvas.draw_texture_rect_region(BACKGROUND,Rect2(0,h*837.0/900.0,w,h*63.0/900.0),Rect2(0,758,sx,129))

static func prop(canvas:CanvasItem,index:int,target:Rect2,tint:Color=Color.WHITE,stretch:bool=false) -> void:
	fit_region(canvas,WORKSTATION,PROP_REGIONS[index],target,tint,stretch)

static func tray(canvas:CanvasItem,id:String,target:Rect2,tint:Color=Color.WHITE) -> bool:
	var index:=BASE_IDS.find(id)
	if index<0:return false
	var cell:=INGREDIENT_TRAYS.get_size()/Vector2(4,2)
	var src:=Rect2(Vector2(index%4,floori(float(index)/4.0))*cell+Vector2(2,23),cell-Vector2(4,42))
	fit_region(canvas,INGREDIENT_TRAYS,src,target,tint)
	return true

static func food(canvas:CanvasItem,index:int,target:Rect2,tint:Color=Color.WHITE,stretch:bool=false) -> void:
	fit_region(canvas,WAFFLE_STATES,FOOD_REGIONS[index],target,tint,stretch)
