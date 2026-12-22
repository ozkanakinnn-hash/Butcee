extends RefCounted
const Art=preload("res://scripts/ui/kitchen_art.gd")
const ATLAS=preload("res://assets/art/menu-icons-v107.webp")
static func icon(canvas:CanvasItem,index:int,target:Rect2)->void:
	var region:=Rect2(Vector2(index%4,floori(index/4.0))*320,Vector2(320,320)).grow(-14)
	Art.fit_region(canvas,ATLAS,region,target)
