extends SceneTree
const Model=preload("res://scripts/core/game_state.gd")
const Field=preload("res://scripts/ui/playfield.gd")
const Scene=preload("res://scenes/counter.tscn")
const Store=preload("res://scripts/core/save_store.gd")
var passed:=0
var failed:=0
func _initialize()->void:call_deferred("run")
func check(ok:bool,desc:String)->void:
	if ok:passed+=1;print("PASS: ",desc)
	else:failed+=1;printerr("FAIL: ",desc)
func zone(f:Control,k:String,id:Variant)->Vector2:
	for z in f.zones:
		if z.kind==k and z.id==id:return z.rect.get_center()
	return Vector2(-100,-100)
func tap(f:Control,k:String,id:Variant)->void:
	var p:=zone(f,k,id);f.press(p,7);f.release(p,7)
func drag(f:Control,a:Vector2,b:Vector2)->void:
	f.press(a,7);f.move(a.lerp(b,0.5),7);f.release(b,7)
func redraw(f:Control)->void:
	f.queue_redraw();await process_frame;await process_frame
func run()->void:
	var g:=Model.new(512)
	g.start_day();g.state.stock.milk_choc=0;g.state.stock.strawberry=0
	check(g.begin_melt("milk_choc") and not g.begin_melt("milk_choc"),"one chocolate block per melt")
	g.tick(0.8);check(g.state.stock.milk_choc==0,"no stock before melting")
	var store:=Store.new("user://waffle-full-revision-test.json")
	check(store.save(g.state),"persist mid-melt")
	g.state=store.load_state()
	g.tick(0.8);check(g.state.stock.milk_choc==1 and g.state.melt.id=="","melt restored and each portion settles once")
	g.tick(0.2);check(g.state.stock.milk_choc==1,"no duplicate melt")
	check(g.assistant_refill("strawberry") and not g.assistant_refill("strawberry") and g.state.stock.strawberry==1,"chef refill empty bin once")
	check(g.take_plate(0) and not g.take_plate(0),"single plate from stack")
	g.mix();g.pour(0);g.begin_cook(0);g.tick(g.cook_time())
	g.plate_base(0,0);g.tick(Model.ARRIVAL_SECONDS)
	g.state.orders=[{"id":900,"recipe":"classic","patience":60.0,"max_patience":60.0,"portrait":0}]
	var f:=Field.new();root.add_child(f);f.size=Vector2(1800,900);f.configure(g);f.set_process(false);f.observe(1.0);await redraw(f)
	check(zone(f,"chef",0).x>=0 and zone(f,"plate_stack",0).x>0 and zone(f,"melter",0).x>0,"chef stack and melter physical targets")
	tap(f,"ingredient","milk_choc")
	drag(f,zone(f,"ingredient","milk_choc"),zone(f,"plate",0))
	check(g.state.stock.milk_choc==0 and g.state.plates[0].items==["milk_choc"],"tap and drag cannot double spend")
	tap(f,"ingredient","strawberry")
	check(g.delivery_offer(900,0).status=="blocked","unfolded waffle cannot serve")
	tap(f,"fold",0)
	check(g.state.plates[0].folded and f.equipment_motion.active("pack:0") and not g.fold_plate(0),"fold animation and atomic finish")
	check(not g.add_topping("banana",0),"folded product cannot change contents")
	var before:int=g.state.gold
	drag(f,zone(f,"plate",0),zone(f,"order",900))
	var earned:int=g.state.meal_payments[0].amount
	check(g.state.served==1 and g.state.gold==before and g.last_service.satisfaction==100,"perfect meal receives satisfaction and pending receipt")
	g.tick(Model.PAYMENT_DELAY);f.observe(Model.PAYMENT_DELAY)
	check(g.state.gold==before+earned and g.state.cash_due==0 and g.collect_cash()==0,"automatic exact gold once")
	check(not g.serve(900,0) and g.state.gold==before+earned,"cannot replay payment")
	g.state.orders=[{"id":901,"recipe":"classic","patience":60.0,"max_patience":60.0}]
	g.state.plates[0]={"base":true,"items":["milk_choc"],"kind":"waffle","packed":false,"folded":true,"placed":true}
	check(g.serve(901,0) and g.last_service.satisfaction==75,"missing topping satisfaction 75")
	f.free()
	var c:=Scene.instantiate();c.store=Store.new("user://waffle-full-room-test.json");root.add_child(c);c.set_process(false)
	c.game=Model.new(513);c.build();await process_frame;await process_frame
	var room=c.root.get_node_or_null("Object_start")
	var found:=false
	for child in c.root.get_children():
		if child.has_node("Object_start") and child.has_node("Object_upgrades") and child.has_node("Object_rewards") and child.has_node("Object_settings"):found=true;child.get_node("Object_start").pressed.emit()
	check(found and c.game.active(),"object room starts actual game")
	check(is_instance_valid(c.gold_hud) and is_instance_valid(c.token_hud) and c.token_hud.text==str(c.game.state.tokens),"approved HUD displays the actual token balance")
	c.toggle_pause();check(c.paused and "Token" in c.hud.text,"pause contains token and stops clock")
	c.free()
	print("FULL REVISION RESULT: ",passed," passed, ",failed," failed")
	quit(1 if failed else 0)

