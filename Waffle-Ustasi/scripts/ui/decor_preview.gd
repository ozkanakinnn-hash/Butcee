extends Control
const BACKGROUND=preload("res://assets/art/shop-background.png")
const Decor=preload("res://scripts/ui/decor_layer.gd")
var engagement:Dictionary={}
func _ready() -> void:
	mouse_filter=Control.MOUSE_FILTER_IGNORE
	resized.connect(queue_redraw)
func _draw() -> void:
	if engagement.is_empty():return
	var w:=minf(size.x,size.y*16.0/9.0)
	var h:=w*9.0/16.0
	var pos:=(size-Vector2(w,h))*0.5
	draw_set_transform(pos)
	draw_texture_rect(BACKGROUND,Rect2(0,0,w,h),false)
	Decor.draw(self,engagement,w,h)
	draw_set_transform(Vector2.ZERO)
