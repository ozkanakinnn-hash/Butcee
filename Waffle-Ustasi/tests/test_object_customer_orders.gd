extends SceneTree
const Model=preload("res://scripts/core/game_state.gd")
const Field=preload("res://scripts/ui/playfield.gd")
class Trace extends Field:
	var labels:Array[String]=[]
	func txt(value:String,rect:Rect2,fs:int=26,color:Color=CREAM,align:HorizontalAlignment=HORIZONTAL_ALIGNMENT_CENTER)->void:
		labels.append(value)
		super.txt(value,rect,fs,color,align)
	func _draw()->void:
		if game==null:return
		labels.clear();zones.clear()
		draw_customers(customer_layout());draw_counter();draw_security();draw_incident_confirmation()
var passed:=0
var failed:=0
func _initialize()->void:call_deferred("run")
func check(ok:bool,msg:String)->void:
	if ok:passed+=1;print("PASS: ",msg)
	else:failed+=1;printerr("FAIL: ",msg)
func redraw(f:Control)->void:
	f.queue_redraw();await process_frame;await process_frame
func at(f:Control,k:String,id:Variant)->Vector2:
	for z in f.zones:
		if z.kind==k and z.id==id:return z.rect.get_center()
	return Vector2(-10000,-10000)
func tap(f:Control,k:String,id:Variant)->void:
	var p:=at(f,k,id);f.press(p,7);f.release(p,7)
func drag(f:Control,a:Vector2,b:Vector2)->void:
	f.press(a,7);f.move(a.lerp(b,0.5),7);f.release(b,7)
func run()->void:
	var g:=Model.new(234)
	g.start_day();g.tick(1)
	check(g.state.orders.is_empty(),"no guest before waffle day one")
	check(g.mix() and g.pour(0) and g.begin_cook(0),"preparation before guest")
	g.tick(g.cook_time()-0.1);check(g.state.orders.is_empty(),"raw waffle cannot summon guest")
	g.tick(0.1);check(g.state.orders.size()==1,"baked waffle summons first guest")
	var o:Dictionary=g.state.orders[0];var oid:int=o.id
	check(not g.order_ready(o),"walking customer not ready")
	check(g.plate_base(0,0),"advance prepared waffle to plate")
	var f:=Trace.new();root.add_child(f);f.size=Vector2(1800,900);f.configure(g);f.set_process(false)
	f.observe(0);await redraw(f)
	check(at(f,"order",oid).x<0,"walking customer cannot be targeted")
	g.tick(Model.ARRIVAL_SECONDS);f.observe(Model.ARRIVAL_SECONDS);await redraw(f)
	check(at(f,"order",oid).x>0 and f.labels.is_empty(),"ready customer has image only order and no text controls")
	check(at(f,"serve",0).x<0 and at(f,"discard_plate",0).x>0,"no serve button, physical trash hit")
	for id in g.recipe(o.recipe).items:check(g.add_topping(id,0),"prepared topping "+id)
	drag(f,at(f,"plate",0),at(f,"fold",0))
	drag(f,at(f,"plate",0),at(f,"order",oid))
	check(not g.state.plates[0].base and g.state.served==1 and g.state.cash_due==0,"drag serves once before payment")
	f.observe(0.1);check(f.departures.size()==1 and f.departures[0].served,"customer eats real served dish")
	var before_payment:int=g.state.gold
	g.tick(Model.PAYMENT_DELAY);f.observe(Model.PAYMENT_DELAY);check(g.state.cash_due==0 and g.state.gold>before_payment,"payment after meal")
	g=Model.new(235);g.state.day=18;g.state.gold=100;g.start_day();g.state.orders.clear();g.spawn_incident("thief")
	f.game=g;f.visuals.clear();f.departures.clear();f.character_motion.reset(g.state);await redraw(f)
	var gold:int=g.state.gold
	tap(f,"incident","alarm");await redraw(f)
	check(f.incident_confirmation=="alarm" and g.state.gold==gold and f.labels.has(str(g.alarm_cost())+" G"),"bell displays fee without charging")
	tap(f,"incident_cancel",0);await redraw(f)
	check(g.state.gold==gold and g.state.incident.kind=="thief","cancel does not charge")
	tap(f,"incident","alarm");f.observe(5.1);await redraw(f)
	check(f.incident_confirmation.is_empty() and g.state.gold==gold,"confirmation expires without charge")
	tap(f,"incident","alarm");await redraw(f);tap(f,"incident_confirm","alarm")
	check(g.state.gold==gold-g.alarm_cost() and g.state.incident.is_empty(),"confirmation pays exactly once")
	g.state.plates[0]={"base":true,"items":[],"kind":"waffle","packed":false}
	await redraw(f);drag(f,at(f,"plate",0),at(f,"discard_plate",0))
	check(not g.state.plates[0].base,"trash discards dragged food")
	f.free()
	print("OBJECT CUSTOMER ORDERS RESULT: ",passed," passed, ",failed," failed")
	quit(1 if failed else 0)
