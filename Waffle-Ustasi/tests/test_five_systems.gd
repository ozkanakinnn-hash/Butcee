extends SceneTree
const Model=preload("res://scripts/core/game_state.gd")
const Store=preload("res://scripts/core/save_store.gd")
const Field=preload("res://scripts/ui/playfield.gd")
const Sound=preload("res://scripts/ui/sound_bank.gd")
var passed:=0
var failed:=0
func _initialize()->void:call_deferred("run")
func check(ok:bool,title:String)->void:
	if ok:passed+=1;print("PASS: ",title)
	else:failed+=1;printerr("FAIL: ",title)

func action(g:RefCounted)->void:
	if g.state.incident.get("kind","")=="payment":
		g.incident_action("municipal");return
	for i in range(g.state.irons.size()):
		if g.state.irons[i].phase=="burnt":g.discard_iron(i);return
	# Serve the oldest customer. Use actual model methods and stock.
	var wanted:Dictionary={}
	var oid:int=-1
	for order in g.state.orders:
		if g.order_ready(order):
			var pending:Array=g.pending_recipes(order)
			if not pending.is_empty():wanted=g.recipe(pending[0]);oid=int(order.id);break
	if not wanted.is_empty():
		var k:String=wanted.get("kind","waffle")
		var plate:Dictionary=g.state.plates[0]
		if plate.base:
			if plate.kind!=k or plate.items.any(func(id):return not id in wanted.items):
				g.discard_plate(0);return
			for id in wanted.items:
				if not id in plate.items:
					if int(g.state.stock[id])==0:
						if not g.assistant_refill(id):g.prep(id)
					else:g.add_topping(id,0)
					return
			if wanted.get("packed",false):
				if not plate.packed and not g.owned("auto_pack"):g.pack_plate(0);return
			elif k=="waffle" and not plate.folded:g.fold_plate(0);return
			g.serve(oid,0);return
		if k!="waffle":
			g.make_special(k,0);return
		for i in range(g.state.irons.size()):
			if g.state.irons[i].phase=="ready":g.plate_base(i,0);return
	# Even without a customer, make the first tutorial waffle.
	for i in range(g.state.irons.size()):
		if g.state.irons[i].phase=="batter":g.begin_cook(i);return
		if g.state.irons[i].phase=="empty":
			if g.state.batter>0:g.pour(i)
			else:g.mix()
			return
		if g.state.irons[i].phase=="ready" and not g.state.plates[0].base:
			g.plate_base(i,0);return

func simulate(seed:int,step:float)->Dictionary:
	var g:=Model.new(seed)
	var rows:Array=[]
	var valid:=true
	var prior:int=0
	var priorities:=["kiwi","fast_cook","second_iron","second_plate","auto_batter","fruit_fast","auto_cook","large_bins","auto_fruit","spread_pump","cook_pro"]
	for day in range(1,101):
		for id in priorities:
			if g.can_buy(id,"gold"):g.buy(id,"gold")
		valid=valid and g.start_day("2026-12-15")
		var action_due:=0.0
		while g.active():
			if action_due<=0.00001:action(g);action_due=step
			g.tick(0.1)
			action_due-=0.1
			valid=valid and g.occupied_customer_slots()<=g.max_customers() and g.state.gold>=0 and g.state.tokens==0
			if g.state.phase=="closing":valid=valid and g.state.time==0.0
		var r:Dictionary=g.day_report()
		rows.append([day,r.arrived,r.served,r.blocked,r.demand,r.reputation,g.state.gold,g.state.upgrades.size()])
		valid=valid and r.arrived<=r.demand+2 and r.blocked<=r.demand and g.state.reputation>=0 and g.state.reputation<=100
		if day<=22:prior+=r.arrived
		g.next_day()
	return {"valid":valid,"rows":rows,"first22":prior}

func hit(field:Control,kind:String,id:Variant)->Vector2:
	for z in field.zones:
		if z.kind==kind and z.id==id:return z.rect.get_center()
	return Vector2(-500,-500)

func run()->void:
	var samples:Array=[]
	for i in range(3):
		var result:=simulate(401+i,[1.6,0.9,0.45][i])
		check(result.valid,"100 consecutive offline days with normal model actions, speed profile "+str(i))
		var rows:Array=result.rows
		var early:=0.0
		var later:=0.0
		var distinct:Dictionary={}
		for r in rows.slice(0,22):distinct[r[1]]=true
		for r in rows.slice(0,5):early+=r[1]/5.0
		for r in rows.slice(15,22):later+=r[1]/7.0
		check(distinct.size()>=3 and later>early,"first 22 days vary and late arrivals exceed opening days")
		print("SIM PROFILE ",i," early=",early," late=",later," days 1/10/22/100=",rows[0],rows[9],rows[21],rows[99])
		samples.append({"profile":i,"rows":rows})
	var file:=FileAccess.open("user://five-simulation.json",FileAccess.WRITE)
	file.store_string(JSON.stringify(samples));file.close()
	var g:=Model.new(77);g.state.day=12;g.state.gold=10000
	for id in ["fast_cook","second_iron","second_plate"]:check(g.buy(id,"gold"),"equipment purchased "+id)
	g.start_day()
	g.state.stock.strawberry=0
	g.begin_fruit("strawberry")
	var f:=Field.new();root.add_child(f);f.size=Vector2(1800,900);f.configure(g)
	await process_frame;await process_frame
	var bowl:=hit(f,"bowl",0)
	var iron:=hit(f,"iron",0)
	f.press(bowl,1);f.press(iron,2)
	check(f.has_gesture(1) and f.has_gesture(2),"two independent native finger captures")
	f.release(bowl,1)
	check(g.state.batter==1 and f.has_gesture(2),"one finger released while other remains captured")
	f.release(iron,2)
	check(g.state.irons[0].phase=="batter" and g.state.batter==0,"other finger independently pours")
	f.press(bowl,1);f.press(bowl,2)
	check(not f.has_gesture(2),"same resource cannot be captured twice")
	f.cancel_all()
	f.press(bowl,1);f.press(iron,2);f.cancel_all()
	f.release(bowl,1);f.release(iron,2)
	check(g.state.batter==0 and g.state.irons[0].phase=="batter","cancel all prevents accidental transactions")
	# Real held stir/cut gestures interleave in both directions.
	var knife:=hit(f,"knife",0)
	f.press(Vector2(122,510),1)
	f.press(knife,2)
	f.move(Vector2(159,540),1)
	f.move(Vector2(94,743),2)
	f.move(Vector2(122,575),1)
	f.move(Vector2(205,743),2)
	f.move(Vector2(86,540),1)
	f.move(Vector2(94,743),2)
	f.move(Vector2(122,510),1)
	check(g.state.batter==1 and g.fruit_ready(),"simultaneous held stirring and fruit cutting each commit independently")
	f.release(Vector2(122,510),1);f.release(Vector2(94,743),2)
	check(g.state.batter==1 and g.fruit_ready() and g.state.stock.strawberry==0,"no double action on either release")
	# A carried waffle is locked against topping and serving by another finger.
	g.state.plates[0]={"base":true,"items":[],"kind":"waffle","packed":false,"folded":false,"placed":true}
	await process_frame;await process_frame
	var plate:=hit(f,"plate",0)
	var chocolate:=hit(f,"ingredient","milk_choc")
	var stock:int=g.state.stock.milk_choc
	f.press(plate,1)
	f.press(chocolate,2)
	f.move(plate,2);f.release(plate,2)
	check(g.state.stock.milk_choc==stock and g.state.plates[0].items.is_empty(),"carried plate rejects concurrent topping")
	f.cancel_all()
	f.queue_free()
	var store:=Store.new("user://five-traffic-test.json")
	check(store.save(g.state),"traffic and counters saved")
	var restored:=store.load_state()
	check(not restored.is_empty() and restored.traffic==g.state.traffic and restored.reputation==g.state.reputation,"existing save preserves traffic and reputation")
	var old:=g.state.duplicate(true)
	for key in ["traffic","service_history","reputation"]:old.erase(key)
	check(store.save(old) and not store.load_state().is_empty(),"old schema-3 save automatically migrates")
	var menu:=Sound.make_music(false);var service:=Sound.make_music(true)
	check(menu.data!=service.data and menu.loop_mode==AudioStreamWAV.LOOP_FORWARD and service.loop_mode==AudioStreamWAV.LOOP_FORWARD,"distinct original menu/service music")
	for suffix in ["",".tmp",".bak"]:DirAccess.remove_absolute(ProjectSettings.globalize_path(store.path+suffix))
	print("FIVE SYSTEMS RESULT: ",passed," passed, ",failed," failed")
	quit(0 if failed==0 else 1)

