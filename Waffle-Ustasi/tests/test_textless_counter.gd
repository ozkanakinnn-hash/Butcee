extends SceneTree
const Model=preload("res://scripts/core/game_state.gd")
const Field=preload("res://scripts/ui/playfield.gd")
class TraceField extends Field:
	var labels:Array[String]=[]
	func txt(value:String,rect:Rect2,fs:int=26,color:Color=CREAM,align:HorizontalAlignment=HORIZONTAL_ALIGNMENT_CENTER)->void:
		labels.append(value)
		super.txt(value,rect,fs,color,align)
	func _draw()->void:
		if game==null:return
		labels.clear()
		zones.clear()
		draw_counter()
		draw_security()

var passed:=0
var failed:=0
func _initialize()->void:call_deferred("run")
func check(ok:bool,label:String)->void:
	if ok:passed+=1;print("PASS: ",label)
	else:failed+=1;printerr("FAIL: ",label)
func redraw(f:Control)->void:
	f.queue_redraw();await process_frame;await process_frame
func run()->void:
	var inside:=Rect2(10,10,120,62)
	for cap in [3,5]:
		for stock in range(cap+1):
			var fill:=Field.stock_fill_rect(inside,stock,cap)
			var pieces:=Field.stock_piece_centers(inside,stock,cap)
			check(is_equal_approx(fill.size.x,120.0*stock/cap) and pieces.size()==stock,"stock geometry matches %d/%d"%[stock,cap])
			check(pieces.all(func(pos):return inside.has_point(pos)),"physical portions stay in bin")
	for n in range(4):
		var pieces:=Field.slice_centers(Vector2(139,743),48,n)
		check(pieces.size()==n,"cutting board has exactly %d portions"%n)
		for k in range(1,pieces.size()):
			check(pieces[k].distance_to(pieces[k-1])>=48,"separate, nonoverlapping cut portions")
	var g:=Model.new(12)
	g.start_day()
	g.state.stock.banana=0
	g.begin_fruit("banana")
	var f:=TraceField.new();root.add_child(f);f.size=Vector2(1800,900);f.configure(g);f.set_process(false)
	var expected:=["Teslim et","Temizle","Alarm • "+str(g.alarm_cost())+" G","Zabıta • "+str(g.municipal_cost())+" G"]
	for n in range(4):
		await redraw(f)
		check(f.labels==expected,"only retained stage-two buttons render text in manual counter (cut %d)"%n)
		check(Field.slice_centers(Vector2(139,743),48,int(g.state.fruit_work.banana)).size()==n,"actual work is displayed (%d)"%n)
		if n<3:check(g.cut_fruit(),"real cut accepted")
	check(g.fruit_ready() and g.transfer_fruit("banana") and g.state.stock.banana==1,"transfer restores one visible portion")
	g=Model.new(13);g.state.day=45;g.state.gold=10000000;g.state.tokens=100000
	for n in range(4):
		for u in g.catalog.upgrades:g.buy(u.id,"gold")
	g.set_counter_menu(["milk_choc","strawberry","banana","caramel","sprinkles","kiwi","blueberry","white_choc"])
	g.start_day()
	check(g.owned("auto_fruit") and g.owned("large_bins") and g.stock_cap()==5,"advanced automation and five-unit bins are actually installed")
	f.game=g
	g.state.language="en"
	await redraw(f)
	check(f.labels==["Serve","Clear","Alarm • "+str(g.alarm_cost())+" G","Support • "+str(g.municipal_cost())+" G"],"upgraded counter and English remain label-free apart from controls")
	for item in g.catalog.ingredients:
		var id:String=item.id
		if item.group=="fruit":check(id in Field.RAW_FRUIT_IDS,"fruit has real slice art: "+id)
		check(g.ingredient(id).has("atlas"),"ingredient has stock art: "+id)
	f.queue_free();await process_frame
	print("TEXTLESS COUNTER RESULT: ",passed," passed, ",failed," failed")
	quit(1 if failed else 0)
