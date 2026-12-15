extends SceneTree
const Field=preload("res://scripts/ui/playfield.gd")
const Art=preload("res://scripts/ui/kitchen_art.gd")
const Motion=preload("res://scripts/ui/character_motion.gd")
const Game=preload("res://scripts/core/game_state.gd")
var passed:=0
var failed:=0
func _initialize()->void:call_deferred("run")
func check(ok:bool,label:String)->void:
	if ok:
		passed+=1; print("PASS: ",label)
	else:
		failed+=1;printerr("FAIL: ",label)
func run()->void:
	check(Art.BACKGROUND.resource_path.ends_with("shop-background.png"),"approved classic colorful interior restored")
	check(Art.BACKGROUND.get_size()==Vector2(1672,941),"approved classic landscape asset")
	var g:=Game.new(302)
	g.start_day()
	var f:=Field.new()
	root.add_child(f)
	f.configure(g)
	f.set_process(false)
	for count in range(1,5):
		var spacing:=f.customer_spacing(count)
		var prev:=Rect2()
		for i in range(count):
			var cx:=f.customer_x(i,count)
			var card:=f.order_card_rect(cx,spacing)
			check(Rect2(0,0,Field.W,370).encloses(card),"card contained "+str(count)+":"+str(i))
			check(i==0 or not prev.intersects(card),"card separation "+str(count)+":"+str(i))
			check(card.size.x>=300 and card.size.y>=100,"readable card geometry")
			prev=card
			var v:=Motion.new_customer({"id":i+1,"voice":"adult_m"},cx)
			var initial:=Motion.customer_pose(v,1.0)
			check(is_equal_approx(initial.center.x,Motion.ENTRY_X) and initial.stage=="enter","entry begins at actual doorway")
			Motion.update_customer(v,cx,Motion.ENTER)
			var settled:=Motion.customer_pose(v,1.0)
			check(is_equal_approx(settled.center.x,cx) and settled.stage=="order" and is_equal_approx(settled.scale,1.0),"walk arrives at assigned customer lane")
	var before:Dictionary=g.state.duplicate(true)
	for size_ in [Vector2(1800,900),Vector2(2100,900),Vector2(1500,1000)]:
		f.size=size_
		f.queue_redraw()
		await process_frame;await process_frame
		var inside:=true
		for z in f.zones:
			inside=inside and Rect2(0,0,Field.W,Field.H).encloses(z.rect)
		check(inside,"touch layout fits "+str(size_))
		check(f.zones.filter(func(z):return z.kind=="ingredient").size()==g.active_menu().size(),"visible stock stays consistent")
	check(g.state==before,"drawing does not mutate saved gameplay")
	f.free()
	print("GDD2 VISUAL RESULT: ",passed," passed, ",failed," failed")
	quit(1 if failed else 0)
