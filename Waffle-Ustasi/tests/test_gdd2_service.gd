extends SceneTree
const Model=preload("res://scripts/core/game_state.gd")
const Field=preload("res://scripts/ui/playfield.gd")
const Store=preload("res://scripts/core/save_store.gd")
const Motion=preload("res://scripts/ui/character_motion.gd")
var passed:=0
var failed:=0
func _initialize()->void:call_deferred("run")
func check(ok:bool,label:String)->void:
	if ok:passed+=1;print("PASS: ",label)
	else:failed+=1;printerr("FAIL: ",label)
func order(id:int,side:String="",rec:String="classic")->Dictionary:
	return {"id":id,"recipe":rec,"side_recipe":side,"delivered":{},"patience":60.0,"max_patience":60.0,"portrait":2,"voice":"adult_f","mistakes":0}
func plate(g:RefCounted,idx:int,kind:String,items:Array,packed:bool=false)->void:
	g.state.plates[idx]={"base":true,"kind":kind,"items":items.duplicate(),"packed":packed,"folded":kind=="waffle" and not packed}
func zone(f:Control,kind:String,id:Variant)->Dictionary:
	for z in f.zones:
		if z.kind==kind and z.id==id:return z
	return {}
func drag(f:Control,a:Dictionary,b:Dictionary)->void:
	var p:Vector2=a.rect.get_center()
	var q:Vector2=b.rect.get_center()
	f.press(p,7);f.move(p.lerp(q,0.5),7);f.release(q,7)
func redraw(f:Control)->void:
	f.queue_redraw();await process_frame;await process_frame
func run()->void:
	var g:=Model.new(2026)
	g.state.day=34;g.state.gold=20000
	for id in ["second_plate","shake_station","ice_station","pack_station"]:
		check(g.buy(id,"gold"),"unlock "+id)
	check(g.set_counter_menu(["milk_choc","strawberry","banana","sprinkles","vanilla_shake","vanilla_ice"]),"select sides in visible menu")
	g.start_day()
	g.state.spawn_in=99999;g.state.incident_in=99999
	var combo_count:=0
	var eligible:=true
	for i in range(120):
		g.state.orders.clear();g.state.traffic.attempted=0;g.state.traffic.arrived=0;g.state.traffic.blocked=0;g._spawn()
		var o:Dictionary=g.state.orders[0]
		if o.get("side_recipe","")!="":
			combo_count+=1
			eligible=eligible and g.recipe(o.recipe).get("kind","waffle")=="waffle" and g.recipe(o.side_recipe).items.all(func(id):return id in g.active_menu())
	check(combo_count>0 and eligible,"real spawn produces available combined orders")
	g.state.orders=[order(500,"recipe_vanilla_shake")]
	g.state.orders[0].arrival=Model.ARRIVAL_SECONDS
	plate(g,0,"waffle",["milk_choc","strawberry"])
	check(not g.serve(500,0) and g.state.plates[0].base and g.state.cash_due==0,"walking customer cannot receive product")
	g.tick(Model.ARRIVAL_SECONDS/2.0)
	check(not g.order_ready(g.state.orders[0]) and g.state.orders[0].patience==60,"waiting starts after entrance")
	g.tick(Model.ARRIVAL_SECONDS/2.0)
	check(g.order_ready(g.state.orders[0]),"arrival completes")
	var offer:=g.delivery_offer(500,0)
	var before:=g.state.duplicate(true)
	check(offer.status=="valid" and offer.component=="main" and g.state==before,"delivery preview pure")
	check(g.serve(500,0) and g.state.orders[0].delivered.has("main") and not g.last_service.complete and g.state.cash_due==0 and g.state.served==0,"first item delivered, no premature payment")
	plate(g,0,"waffle",["milk_choc","strawberry"])
	before=g.state.duplicate(true)
	check(not g.serve(500,0) and g.state==before,"duplicate already delivered component never spends or changes order")
	var store:=Store.new("user://gdd2-service-test.json")
	check(store.save(g.state),"partial basket saved")
	var saved:=store.load_state()
	check(not saved.is_empty() and saved.orders[0].delivered.main.price==45 and saved.cash_due==0,"partial basket restored")
	g.state=saved
	plate(g,1,"drink",["vanilla_shake"])
	check(g.serve(500,1) and g.last_service.complete and g.state.served==1 and g.state.sales==117 and g.state.cash_due==0,"second item completes basket, waits to pay")
	g.settle_payments(Model.PAYMENT_DELAY)
	check(g.state.cash_due==0 and g.state.gold>=129,"price plus one tip automatically credited after meal")
	check(g.collect_cash()==0 and g.collect_cash()==0 and not g.serve(500,0),"receipt and cash cannot replay")
	g.state.orders=[order(501,"recipe_vanilla_shake")]
	plate(g,0,"drink",["vanilla_shake"])
	check(g.serve(501,0) and g.state.orders[0].delivered.has("side") and g.state.cash_due==0,"side first is supported")
	plate(g,0,"waffle",["milk_choc"])
	check(g.delivery_offer(501,0).discount==50,"missing topping discount follows the missing share")
	var sales:int=g.state.sales
	var tips:int=g.state.tips
	check(g.serve(501,0) and g.state.sales==sales+72+23 and g.state.tips==tips and g.state.cash_due==0,"discounted basket uses actual component price and no tip")
	g.settle_payments(Model.PAYMENT_DELAY)
	check(g.state.cash_due==0 and g.state.meal_payments.is_empty(),"discounted payment after meal")
	g.collect_cash()
	g.state.orders=[order(502)]
	plate(g,0,"waffle",["banana"])
	check(g.delivery_offer(502,0).status=="blocked","waffle with none of the ordered toppings is refused")
	plate(g,0,"waffle",["milk_choc","strawberry","banana"])
	check(g.delivery_offer(502,0).discount==40,"unordered extra topping discount")
	check(g.serve(502,0) and g.state.cash_due==0 and g.last_service.discounted,"wrong edible waffle accepted at 60 percent")
	g.settle_payments(Model.PAYMENT_DELAY)
	check(g.state.cash_due==0 and g.state.meal_payments.is_empty(),"discounted payment after consumption")
	g.collect_cash()
	g.state.orders=[order(503,"","packed_classic")]
	plate(g,0,"waffle",["milk_choc","strawberry"])
	check(not g.serve(503,0) and g.state.plates[0].base and g.state.cash_due==0,"required package absent rejected")
	g.pack_plate(0)
	check(g.serve(503,0) and g.state.cash_due==0,"required package accepted")
	g.settle_payments(Model.PAYMENT_DELAY)
	check(g.state.cash_due==0 and g.state.meal_payments.is_empty(),"packed order pays after handoff interval")
	g.collect_cash()
	g.state.orders=[order(504,"","recipe_vanilla_shake")]
	plate(g,0,"drink",[])
	check(not g.serve(504,0) and g.state.plates[0].base and g.state.cash_due==0,"empty cup not edible")
	g.state.orders=[order(505,"","sundae_vanilla_ice")]
	plate(g,0,"sundae",["sprinkles"])
	check(not g.serve(505,0),"empty sundae without ice not edible")
	g.state.orders=[order(506,"recipe_vanilla_shake")]
	plate(g,0,"waffle",["milk_choc","strawberry"])
	g.serve(506,0)
	g.state.orders[0].patience=0.01
	var old_missed:int=g.state.missed
	g.tick(0.05)
	check(g.state.orders.is_empty() and g.state.missed==old_missed+1 and g.state.cash_due==0,"expired partial basket never pays")
	g.state.orders=[order(507)]
	var legacy:=g.state.duplicate(true)
	legacy.orders[0].erase("side_recipe");legacy.orders[0].erase("delivered")
	check(store.save(legacy) and store.load_state().orders[0].recipe=="classic","old schema3 single order remains usable")
	var bad:=g.state.duplicate(true)
	bad.orders[0].delivered={"main":{"price":99999,"discount":0}}
	check(store.save(bad) and store.load_state().orders[0].get("delivered",{}).is_empty(),"impossible completed receipt rejected, backup restored")
	g.state.orders.clear()
	g.state.cash_due=60;g.state.gold=200
	check(g.spawn_incident("thief"),"thief event")
	var gold:int=g.state.gold
	check(g.incident_action("shoo") and g.incident_action("shoo") and g.incident_action("shoo") and g.state.gold==gold and g.state.cash_due==60 and not g.incident_action("alarm"),"manual taps preserve loose cash")
	g.spawn_incident("thief");gold=g.state.gold;g._expire_incident()
	check(g.state.stolen>0 and g.state.cash_due<60 and g.state.gold==gold,"thief targets loose register money first")
	g.collect_cash()
	g.state.orders.clear();g.spawn_incident("nonpayer")
	var oid:int=g.pending_nonpayer()
	g.tick(Model.ARRIVAL_SECONDS)
	var nr:=g.recipe(g.state.orders[0].recipe)
	plate(g,0,"waffle",nr.items)
	check(g.serve(oid,0) and g.state.cash_due==0 and g.state.incident.kind=="payment","unpaid food creates no income")
	g._expire_incident()
	check(g.state.unpaid==int(nr.price) and g.state.cash_due==0,"escape writes unpaid loss only")
	g.state.orders.clear();g.spawn_incident("nonpayer");oid=g.pending_nonpayer();g.tick(Model.ARRIVAL_SECONDS)
	nr=g.recipe(g.state.orders[0].recipe);plate(g,0,"waffle",nr.items)
	g.serve(oid,0);gold=g.state.gold
	var old_bonus:int=g.state.goal_bonus
	var municipal_ok:=g.incident_action("municipal")
	check(municipal_ok and g.state.gold==gold-g.municipal_cost()+int(g.state.goal_bonus)-old_bonus+int(nr.price) and g.state.cash_due==0 and not g.incident_action("municipal"),"paid municipal recovery exactly once")
	g.collect_cash()
	# Real playfield hit zones and visual actor path, with voices disabled.
	g.state.orders=[order(600,"recipe_vanilla_shake")]
	g.state.engagement.voice=false
	plate(g,0,"waffle",["milk_choc","strawberry"])
	plate(g,1,"drink",["vanilla_shake"])
	var f:=Field.new();root.add_child(f);f.size=Vector2(1800,900);f.configure(g);f.set_process(false)
	var audio:Array=[]
	f.sound_requested.connect(func(key):audio.append(key))
	f.observe(1.0);await redraw(f)
	var source:=zone(f,"plate",0);var target:=zone(f,"order",600)
	check(not target.is_empty() and f.drop_status(source,target)=="valid","combo visual target green")
	drag(f,source,target)
	check(g.state.orders[0].delivered.has("main") and f.visuals[600].partial_food.kind=="waffle" and not f.visuals[600].served,"partial actual handoff keeps same customer")
	f.observe(Motion.HANDOFF+0.1);await redraw(f)
	check(audio.count("bite")==1 and not Motion.partial_pose(f.visuals[600],Vector2(900,215)).is_empty(),"partial item eaten only after handoff")
	f.observe(Motion.EAT);await redraw(f)
	check(f.visuals[600].partial_food.is_empty() and not zone(f,"order",600).is_empty(),"partial meal returns to waiting")
	drag(f,zone(f,"plate",1),zone(f,"order",600))
	check(g.state.orders.is_empty() and g.state.cash_due==0 and f.visuals[600].served,"final side closes customer")
	f.observe(0.1);await redraw(f)
	check(f.departures.size()==1 and f.departures[0].food.kind=="drink","one final actor, actual side")
	g.settle_payments(Model.PAYMENT_DELAY);f.observe(4.0);g.collect_cash()
	g.state.orders=[order(601)];g.state.orders[0].patience=10.0
	plate(g,0,"waffle",["milk_choc"])
	f.observe(0.1);await redraw(f)
	check(audio.count("order_warning")>=1 and f.drop_status(zone(f,"plate",0),zone(f,"order",601))=="wrong","urgent sound and amber discount preview")
	drag(f,zone(f,"plate",0),zone(f,"order",601))
	f.observe(0.1);await redraw(f)
	check(f.departures[-1].discounted and g.state.cash_due==0,"actual wrong product animation before payment")
	g.settle_payments(Model.PAYMENT_DELAY)
	check(g.state.cash_due==0 and g.state.meal_payments.is_empty(),"reduced cash after meal")
	var d:Dictionary=f.departures[-1].duplicate(true);d.age=Motion.HANDOFF+Motion.EAT+0.1
	check(Motion.departure_pose(d).pose==Motion.POSE_ANGRY,"discounted service has disappointed reaction")
	f.free()
	for suffix in ["",".bak",".tmp"]:DirAccess.remove_absolute(ProjectSettings.globalize_path(store.path+suffix))
	print("GDD2 SERVICE RESULT: ",passed," passed, ",failed," failed")
	quit(1 if failed else 0)

