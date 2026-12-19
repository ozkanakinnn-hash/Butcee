extends RefCounted
## Each of nine approved ingredient types has five individually illustrated
## fill levels and a matching empty pan. No resize/crop of the food quantity.
const ATLAS=preload("res://assets/art/stock-trays-v107.webp")
const CELL=Vector2(240,180)
const IDS=["strawberry","banana","kiwi","blueberry","hazelnut","sprinkles","milk_choc","white_choc","caramel"]

static func grade(stock:int,capacity:int)->int:
	return clampi(ceili(5.0*stock/maxi(1,capacity)),0,5)

static func region(id:String,level:int)->Rect2:
	var row:=IDS.find(id)
	if row<0:row=0
	return Rect2(Vector2(5-clampi(level,0,5),row)*CELL,CELL)

static func draw(canvas:CanvasItem,id:String,target:Rect2,level:int)->bool:
	if not id in IDS and level>0:return false
	canvas.draw_texture_rect_region(ATLAS,target,region(id,level))
	return true
