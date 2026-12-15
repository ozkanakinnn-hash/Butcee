extends Control
const Art=preload("res://scripts/ui/kitchen_art.gd")
const Decor=preload("res://scripts/ui/decor_layer.gd")
var engagement:Dictionary={}
func _ready() -> void:
	mouse_filter=Control.MOUSE_FILTER_IGNORE
	resized.connect(queue_redraw)
func _draw() -> void:
	if engagement.is_empty():return
	var w:=minf(size.x,size.y*2.0)
	var h:=w/2.0
	var pos:=(size-Vector2(w,h))*0.5
	draw_set_transform(pos)
	Art.backdrop(self,w,h)
	Decor.draw(self,engagement,w,h)
	draw_set_transform(Vector2.ZERO)
