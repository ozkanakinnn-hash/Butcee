extends Control
## Custom publisher splash, independent of the selected game language.
const TARGET="res://scenes/counter.tscn"
const STUDIO="Akın AI Games"
@export var duration:=1.6
@export var auto_advance:=true
var advancing:=false
func _ready()->void:
	resized.connect(queue_redraw)
	if auto_advance:
		await get_tree().create_timer(duration).timeout
		if is_inside_tree():start_game()
func start_game()->void:
	if advancing:return
	advancing=true
	get_tree().change_scene_to_file(TARGET)
func _draw()->void:
	draw_rect(Rect2(Vector2.ZERO,size),Color("1d1210"))
	var scale_:=minf(size.x/1920.0,size.y/1080.0)
	if scale_<=0:return
	var center:=size/2
	var gold:=Color("f6ba58")
	var font:=ThemeDB.fallback_font
	var fs:=maxi(1,roundi(108*scale_))
	var w:=minf(size.x,1500*scale_)
	draw_string(font,center+Vector2(-w/2,30*scale_),STUDIO,HORIZONTAL_ALIGNMENT_CENTER,w,fs,Color("fff0d2"))
	draw_line(center+Vector2(-190,75)*scale_,center+Vector2(190,75)*scale_,gold,4*scale_,true)
	draw_circle(center+Vector2(0,-120)*scale_,29*scale_,gold)
	draw_circle(center+Vector2(0,-120)*scale_,20*scale_,Color("1d1210"))
	for i in [-1,0,1]:
		draw_line(center+Vector2(i*10-15,-135)*scale_,center+Vector2(i*10+15,-105)*scale_,gold,2.5*scale_,true)
		draw_line(center+Vector2(i*10-15,-105)*scale_,center+Vector2(i*10+15,-135)*scale_,gold,2.5*scale_,true)
