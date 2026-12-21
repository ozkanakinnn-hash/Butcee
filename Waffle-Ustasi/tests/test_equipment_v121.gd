extends SceneTree
const Model=preload("res://scripts/core/game_state.gd")
const Field=preload("res://scripts/ui/playfield.gd")
var passed:=0
var failed:=0
func _initialize()->void:call_deferred("run")
func check(ok:bool,label:String)->void:
	if ok:passed+=1;print("PASS: ",label)
	else:failed+=1;printerr("FAIL: ",label)
func buy_with_requirements(g:RefCounted,id:String)->bool:
	for required in g.upgrade(id).requires:
		if not g.owned(required) and not buy_with_requirements(g,required):return false
	return g.buy(id,"gold")
func order(id:int,recipe:String)->Dictionary:
	return {"id":id,"recipe":recipe,"patience":90.0,"max_patience":90.0,"arrival":0.0,"portrait":0,"voice":"adult_m","kind":"","delivered":{}}
func quiet(g:RefCounted)->void:
	g.state.orders=[];g.state.spawn_in=99999;g.state.incident_in=99999
func zone(f:Control,kind:String,id:Variant)->Dictionary:
	for z in f.zones:
		if z.kind==kind and z.id==id:return z
	return {}
func tap(f:Control,kind:String,id:Variant)->bool:
	var z:=zone(f,kind,id)
	if z.is_empty():return false
	var at:Vector2=z.rect.get_center()
	if f.zone_at(at).get("kind","")!=kind or f.zone_at(at).get("id")!=id:return false
	f.press(at,7);f.release(at,7)
	return true
func redraw(f:Control)->void:
	f.queue_redraw();await process_frame;await process_frame
func exercise(g:RefCounted,id:String,f:Control)->bool:
	match id:
		"fast_cook":return g.cook_time()==7.0 and g.mix() and g.pour(0) and g.begin_cook(0)
		"second_iron":return g.state.irons.size()==2 and g.mix() and tap(f,"iron",1) and g.state.irons[1].phase=="batter"
		"second_plate":return g.state.plates.size()==2 and tap(f,"plate",1) and f.selected_plate==1
		"auto_batter":g.tick(2.1);return g.state.batter>=1
		"batter_capacity":
			for n in range(4):g.mix()
			return g.state.batter==4 and not g.mix()
		"fast_batter":g.tick(1.1);return g.state.batter>=1
		"auto_cook","cook_pro":
			g.tick(2.1);g.tick(g.cook_time()+0.1)
			return g.state.irons[0].phase=="ready" and (id!="cook_pro" or g.cook_time()==5.0)
		"fruit_fast":
			g.state.stock.strawberry=0
			return g.begin_fruit("strawberry") and g.cut_fruit() and not g.fruit_ready() and g.cut_fruit() and g.transfer_fruit("strawberry") and g.state.stock.strawberry==1
		"auto_fruit","fruit_pro":
			g.state.stock.strawberry=0
			g.tick(1.6 if id=="fruit_pro" else 3.1)
			if g.state.stock.strawberry!=1:return false
			return tap(f,"cut_board",0) and g.state.stock.strawberry==2
		"spread_pump","sauce_pump","auto_bins":
			var ingredient:String={"spread_pump":"milk_choc","sauce_pump":"caramel","auto_bins":"sprinkles"}[id]
			var group:String=g.ingredient(ingredient).group
			g.state.stock[ingredient]=0;g.tick(3.1)
			if g.state.stock[ingredient]!=g.stock_cap():return false
			g.state.stock[ingredient]=0
			return tap(f,"refill_station",group) and g.state.stock[ingredient]==g.stock_cap()
		"large_bins":return g.stock_cap()==10 and g.state.stock.strawberry==10
		"shake_station","auto_shake","ice_station","auto_ice":
			var shake:bool=id in ["shake_station","auto_shake"]
			var kind:="drink" if shake else "sundae"
			var flavor:="vanilla_shake" if shake else "vanilla_ice"
			var recipe:="recipe_vanilla_shake" if shake else "sundae_vanilla_ice"
			if not g.eligible_recipes(true).any(func(r):return r.id==recipe):return false
			g.state.orders=[order(777,recipe)];f.selected_order=777
			var initial:int=g.state.stock[flavor]
			if not tap(f,"station",kind) or not flavor in g.state.plates[0].items or g.state.stock[flavor]!=initial-1:return false
			if not shake and not "sprinkles" in g.state.plates[0].items:
				if not g.add_topping("sprinkles",0):return false
			if not g.serve(777,0):return false
			if id in ["auto_shake","auto_ice"]:
				g.state.stock[flavor]=0;g.tick(3.1)
				return g.state.stock[flavor]==g.stock_cap()
			return true
		"pack_station","auto_pack":
			g.state.orders=[order(777,"packed_classic")]
			g.state.plates[0]={"base":true,"items":["milk_choc","strawberry"],"kind":"waffle","packed":false,"placed":true}
			if id=="pack_station":
				if not tap(f,"station","pack") or not g.state.plates[0].packed:return false
			return g.serve(777,0)
		"register_pro":
			return g.customer_tip(order(777,"classic"))==16
		"safe_register":
			g.state.gold=1000;g.state.incident={"kind":"thief","time":0.1,"max_time":1.0}
			g._expire_incident();return g.state.stolen==90 and g.state.gold==910
		"auto_waste":
			g.state.irons[0]={"phase":"burnt","elapsed":50.0}
			g.tick(0.1);return g.state.irons[0].phase=="empty" and g.state.waste==1
		"tray_auto":
			g.state.orders=[order(777,"classic")]
			g.state.irons[0]={"phase":"ready","elapsed":g.cook_time()}
			g.tick(0.1);return g.state.plates[0].base and g.state.irons[0].phase=="empty"
		"alarm_discount":
			g.state.incident={"kind":"thief","time":10.0,"max_time":10.0,"alarm_delay":1.0}
			g.tick(1.1);return g.state.incident.is_empty() and g.state.stolen==0
		"municipal_discount":
			g.state.incident={"kind":"payment","price":40,"time":10.0,"max_time":10.0}
			var cost:int=g.state.security_cost
			return g.incident_action("municipal") and g.state.security_cost==cost+6
	return false
func run()->void:
	var catalog:=Model.new(1)
	var equipment:Array=catalog.catalog.upgrades.filter(func(u):return u.station!="material")
	var f:=Field.new();root.add_child(f);f.size=Vector2(1800,900);f.configure(catalog);f.set_process(false)
	for item in equipment:
		var g:=Model.new(121);g.state.gold=1000000;g.state.tokens=9999
		check(buy_with_requirements(g,str(item.id)) and g.owned(item.id),"day 1 paid purchase "+str(item.id))
		check(not g.buy(item.id,"gold"),"no duplicate charge "+str(item.id))
		g.start_day("2026-12-21");quiet(g);g.ensure_station_stock()
		f.game=g;f.selected_plate=0;f.selected_order=-1;await redraw(f)
		check(exercise(g,item.id,f),"real installed functionality "+str(item.id))
	# Progress through every actual day, purchasing equipment at its original
	# suggested milestone with deliberately synthetic QA funds, not play rewards.
	var g:=Model.new(2121);g.state.gold=100000000;g.state.tokens=0
	for day in range(1,101):
		for n in range(4):
			for u in g.catalog.upgrades:
				if int(u.day)<=day and not g.owned(u.id):g.buy(u.id,"gold")
		check(g.start_day("2026-12-21"),"progression starts day "+str(day))
		quiet(g)
		if day%10==0:
			f.game=g;f.selected_plate=0;f.selected_order=-1;await redraw(f)
			var expected:Array=["bowl","iron","ingredient","plate","plate_stack","cash","chef"]
			for k in expected:check(f.zones.any(func(z):return z.kind==k),"day %d reachable %s"%[day,k])
			for z in f.zones:
				if z.kind in ["station","station_flavor","refill_station","plate","plate_stack","ingredient","iron","bowl","cash"]:
					var center:Vector2=z.rect.get_center()
					var hit:Dictionary=f.zone_at(center)
					check(hit.get("kind")==z.kind and hit.get("id")==z.id,"day %d touch %s %s"%[day,z.kind,str(z.id)])
			for spec in [["drink","shake_station","vanilla_shake"],["sundae","ice_station","vanilla_ice"]]:
				if g.owned(spec[1]):
					g.state.plates[0]=g.empty_plate()
					if zone(f,"station_flavor",spec[2]).is_empty():
						check(tap(f,"station_choose",spec[0]),"day %d open large flavor picker %s"%[day,spec[0]])
						await redraw(f)
					check(tap(f,"station_flavor",spec[2]) and spec[2] in g.state.plates[0].items,"day %d produce %s"%[day,spec[0]])
					await redraw(f)
			print("MILESTONE ",day," equipment=",equipment.filter(func(u):return g.owned(u.id)).size()," stock=",g.state.stock.size())
		g.tick(float(g.state.time))
		if g.active():g.tick(1.0)
		check(g.state.phase=="summary" and g.next_day(),"progression closes day "+str(day))
	check(g.state.day==101 and equipment.all(func(u):return g.owned(u.id)),"all 27 installed by day 100")
	f.free();await process_frame
	print("EQUIPMENT V121 RESULT: ",passed," passed, ",failed," failed")
	quit(0 if failed==0 else 1)

