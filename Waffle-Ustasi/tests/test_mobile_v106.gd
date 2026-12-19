extends SceneTree
const G=preload("res://scripts/core/game_state.gd")
const F=preload("res://scripts/ui/playfield.gd")
const Scroll=preload("res://scripts/ui/touch_scroll.gd")
var failures:=0
var passes:=0
func _initialize()->void:call_deferred("run")
func check(ok:bool,description:String)->void:
	if ok:passes+=1;print("PASS: ",description)
	else:failures+=1;printerr("FAIL: ",description)
func run()->void:
	var well:=Rect2(0,0,120,60)
	for n in range(6):
		check(F.stock_grade(n,5)==n and F.stock_piece_centers(well,n,5).size()==n*6,"five visual stock levels plus empty: "+str(n))
		check(F.stock_piece_centers(well,n*2,10).size()==n*6,"expanded bin preserves visual level "+str(n))
	for day in [2,3]:
		var g:=G.new(24);g.state.day=day;g.start_day();g.state.spawn_in=999
		g.tick(25.1)
		check(g.state.incident.get("kind","")==("help" if day==2 else "thief"),"predictable real early incident day "+str(day))
	var g:=G.new(73);g.start_day();g.state.day=3
	var seen:Dictionary={}
	for i in range(18):
		g.state.orders=[];g.state.traffic.attempted=0;g.state.traffic.type="steady";g._spawn()
		if not g.state.orders.is_empty():seen[g.state.orders[0].profile]=true
	check(seen.size()>=15,"at least 15 distinct customers in 18 arrivals")
	var scroll:=Scroll.new();scroll.size=Vector2(800,450);root.add_child(scroll)
	var box:=VBoxContainer.new();scroll.add_child(box)
	box.custom_minimum_size=Vector2(750,1600)
	var purchase:=Button.new();purchase.text="Purchase";purchase.custom_minimum_size=Vector2(720,110);box.add_child(purchase)
	var taps:=[0];purchase.pressed.connect(func():taps[0]+=1)
	await process_frame;await process_frame
	var down:=InputEventScreenTouch.new();down.index=1;down.position=Vector2(100,80);down.pressed=true
	scroll._input(down)
	var drag:=InputEventScreenDrag.new();drag.index=1;drag.position=Vector2(100,-250);scroll._input(drag)
	down.position=drag.position;down.pressed=false;scroll._input(down)
	check(scroll.scroll_vertical>=300 and taps[0]==0,"native swipe over purchase button scrolls without buying")
	scroll.scroll_vertical=0;await process_frame
	down.position=Vector2(100,50);down.pressed=true;scroll._input(down);down.pressed=false;scroll._input(down)
	check(taps[0]==0,"touch press waits for input callback to return")
	await process_frame
	check(taps[0]==1,"native tap buys once")
	down.pressed=true;scroll._input(down);down.pressed=false;scroll._input(down)
	scroll.hide();await process_frame
	check(taps[0]==1,"retired scroll cannot invoke deferred purchase")
	scroll.show()
	down.pressed=true;scroll._input(down);down.pressed=false;scroll._input(down)
	scroll._notification(Node.NOTIFICATION_APPLICATION_PAUSED);await process_frame
	check(taps[0]==1,"background cancels queued tap")
	scroll.queue_free();await process_frame
	print("MOBILE V106 RESULT: ",passes," passed, ",failures," failed")
	quit(0 if failures==0 else 1)

