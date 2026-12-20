extends SceneTree
const Model=preload("res://scripts/core/game_state.gd")
const Field=preload("res://scripts/ui/playfield.gd")
const Counter=preload("res://scripts/counter.gd")
var passed:=0
var failed:=0
func _initialize()->void:call_deferred("run")
func check(ok:bool,label:String)->void:
	if ok:passed+=1;print("PASS: ",label)
	else:failed+=1;printerr("FAIL: ",label)
func zone(f:Control,kind:String,id:Variant)->Vector2:
	for z in f.zones:
		if z.kind==kind and z.id==id:return z.rect.get_center()
	return Vector2(-1000,-1000)
func tap(f:Control,kind:String,id:Variant)->void:
	var p:=zone(f,kind,id);f.press(p,7);f.release(p,7)
func redraw(f:Control)->void:
	f.queue_redraw();await process_frame;await process_frame
func run()->void:
	var g:=Model.new(120)
	var knife_item:=g.upgrade("fruit_fast")
	g.state.gold=int(knife_item.gold)
	check(g.state.day==1 and not g.upgrade_day_locked(knife_item),"knife has no day gate")
	check(g.can_buy("fruit_fast","gold") and g.buy("fruit_fast","gold"),"exact-price equipment purchase works on day one")
	check(g.owned("fruit_fast") and g.state.gold==0 and g.slice_goal()==2,"paid knife cuts twice, charges exact gold")
	check(not g.buy("fruit_fast","gold"),"repeat purchase rejected")
	g.state.gold=1000000;g.state.tokens=1000
	check(not g.can_buy("auto_cook","gold") and "auto_batter" in g.missing_upgrade_requirements(g.upgrade("auto_cook")),"technical prerequisite identified even with sufficient funds")
	check(g.buy("fast_cook","gold") and g.buy("auto_batter","gold") and g.can_buy("auto_cook","gold"),"same-day prerequisites enable purchase")
	check(g.buy("auto_cook","gold") and g.equipment_tier("cook")==2,"automatic cooking usable immediately")
	var second:=g.upgrade("second_plate")
	var token_balance:int=g.state.tokens
	var gold_balance:int=g.state.gold
	check(g.buy("second_plate","tokens") and g.state.tokens==token_balance-int(second.tokens) and g.state.gold==gold_balance,"token equipment payment exact")
	check(g.upgrade_day_locked(g.upgrade("kiwi")) and not g.buy("kiwi","gold"),"ingredient day progression is unchanged")
	var other:=Model.new(121)
	other.state.gold=1000000
	check(other.can_buy("auto_fruit","gold") and not other.owned("kiwi"),"automatic cutter does not depend on unrelated ingredient")
	var poor:=Model.new(122)
	poor.state.gold=int(knife_item.gold)-1
	check(not poor.buy("fruit_fast","gold") and poor.state.gold==int(knife_item.gold)-1,"insufficient funds never charge")
	var c:=Counter.new()
	var knife:=c.upgrade_icon(knife_item)
	var machine:=c.upgrade_icon(g.upgrade("auto_fruit"))
	check(knife.atlas==Field.MotionArt.TOOLS and knife.region==Field.MotionArt.TOOL_REGIONS[3],"sharp knife card uses the real hand knife art")
	check(machine.atlas==Field.TOPPINGS_B and machine.atlas!=knife.atlas,"automatic machine keeps separate icon")
	c.free()
	# Verify actual input and zone rendering at day one, without advancing time.
	var h:=Model.new(123);h.state.gold=1000000;h.buy("fruit_fast","gold");h.start_day()
	check(not h.buy("second_iron","gold"),"purchases remain shop-only")
	h.state.stock.strawberry=0
	check(h.begin_fruit("strawberry") and h.cut_fruit() and not h.fruit_ready() and h.cut_fruit() and h.fruit_ready(),"two actual cuts finish manual fruit")
	check(h.transfer_fruit("strawberry"),"sharp knife transfers usable fruit")
	var f:=Field.new();root.add_child(f);f.size=Vector2(1800,900);f.configure(h);f.set_process(false)
	await redraw(f)
	h.state.stock.milk_choc=0;h.state.stock.caramel=0;h.state.stock.sprinkles=0
	h.state.melt={"id":"milk_choc","time":1.6}
	tap(f,"chef",0);await redraw(f)
	for id in ["milk_choc","caramel","sprinkles"]:
		check(zone(f,"chef_request",id).x>=0,"drawer shows counter bin "+id)
		tap(f,"chef_request",id)
		check(h.state.stock[id]==h.stock_cap(),"one request instantly fills "+id)
	check(h.state.melt.id=="","legacy melting state cleared without waiting")
	check(zone(f,"chef_request","strawberry").x<0,"manual fruit not exposed as instant refill")
	tap(f,"chef",0);await redraw(f)
	h.state.stock.sprinkles=0;h.state.plates[0]=h.empty_plate()
	tap(f,"ingredient","sprinkles")
	check(h.state.stock.sprinkles==h.stock_cap(),"empty sugar bin fills when tapped without waffle")
	h.state.stock.caramel=0;h.state.melt={"id":"caramel","time":1.6}
	h.finish_melt(0.01)
	check(h.state.stock.caramel==h.stock_cap() and h.state.melt.id=="","old pending request completes in first update")
	f.free();await process_frame
	print("PURCHASE REFILL V120 RESULT: ",passed," passed, ",failed," failed")
	quit(0 if failed==0 else 1)
