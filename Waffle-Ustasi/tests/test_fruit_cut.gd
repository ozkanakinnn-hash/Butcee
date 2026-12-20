extends SceneTree
## Real swipe shapes on the cutting board: every natural stroke across the fruit cuts once.
const Model=preload("res://scripts/core/game_state.gd")
const Field=preload("res://scripts/ui/playfield.gd")
var ok_count:=0
var failed:=0
func _initialize()->void:call_deferred("run")
func check(ok:bool,label:String)->void:
	if ok:ok_count+=1;print("PASS: ",label)
	else:failed+=1;printerr("FAIL: ",label)
func stroke(f,a:Vector2,b:Vector2,steps:int)->void:
	f.press(a,7)
	for i in range(1,steps+1):f.move(a.lerp(b,float(i)/steps),7)
	f.release(b,7)
func run()->void:
	var g:=Model.new(61);g.start_day();g.state.spawn_in=9999;g.state.stock.strawberry=0
	var f:=Field.new();root.add_child(f);f.size=Vector2(1800,900);f.configure(g);f.set_process(false)
	await process_frame
	var cases:={
		"stroke starting on the fruit":[Vector2(139,743),Vector2(270,743),6],
		"stroke from left edge":[Vector2(70,743),Vector2(270,743),6],
		"stroke from right side of board":[Vector2(300,743),Vector2(60,743),6],
		"fast single-event swipe":[Vector2(60,743),Vector2(280,743),1],
		"vertical stroke":[Vector2(139,690),Vector2(139,810),5],
		"diagonal stroke":[Vector2(80,690),Vector2(200,800),5],
	}
	for name in cases:
		g.state.fruit_board={"id":""};g.state.fruit_work.strawberry=0
		g.begin_fruit("strawberry");f.queue_redraw();await process_frame
		var c:Array=cases[name]
		stroke(f,c[0],c[1],c[2])
		check(int(g.state.fruit_work.strawberry)==1,name+" cuts exactly once")
	# Small jitter on the fruit must not produce repeated cuts.
	g.state.fruit_board={"id":""};g.state.fruit_work.strawberry=0;g.begin_fruit("strawberry")
	f.press(Vector2(139,743),7)
	for i in 12:f.move(Vector2(139+(10 if i%2==0 else -10),743),7)
	f.release(Vector2(139,743),7)
	check(int(g.state.fruit_work.strawberry)<=1,"jitter on fruit cannot multi-cut")
	# Tapping the empty board fetches the lowest fruit even while bins still hold fruit.
	g.state.fruit_board={"id":""};g.state.fruit_work.strawberry=0
	g.state.stock.strawberry=3;g.state.stock.banana=1
	f.queue_redraw();await process_frame
	check(f.suggested_fruit()=="banana","lowest partially-filled fruit is suggested")
	var board:=Vector2(139,743)
	f.press(board,7);f.release(board,7)
	check(g.board_id()=="banana","tap on empty board puts the lowest fruit on it")
	f.press(board,7);f.release(board,7)
	check(int(g.state.fruit_work.banana)==1,"next tap on the board cuts")
	g.clear_fruit()
	g.state.stock.strawberry=g.stock_cap();g.state.stock.banana=g.stock_cap()
	check(f.suggested_fruit()=="","no suggestion when every fruit bin is full")
	print("FRUIT CUT RESULT: ",ok_count," passed, ",failed," failed")
	quit(1 if failed>0 else 0)
