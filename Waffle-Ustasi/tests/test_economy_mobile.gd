extends SceneTree
const Model=preload("res://scripts/core/game_state.gd")
var passed:=0
var failed:=0
func check(ok:bool,title:String) -> void:
	if ok:passed+=1;print("PASS: ",title)
	else:failed+=1;printerr("FAIL: ",title)
func _initialize() -> void:call_deferred("run")
# A scripted, competent player performs at most one preparation action per
# quarter second plus paid incident response; not a measured human playtime.
func act(g:RefCounted) -> void:
	var s:Dictionary=g.state
	var kind:String=s.incident.get("kind","")
	if kind=="thief" and not g.owned("alarm_discount") and g.incident_action("shoo"):return
	if kind=="payment" and g.incident_action("municipal"):return
	if kind=="help" and g.incident_action("help"):return
	if s.orders.is_empty():
		if s.day!=1 or s.next_order!=1:return
		if s.irons[0].phase=="empty":
			if s.batter==0:g.mix()
			else:g.pour(0)
		elif s.irons[0].phase=="batter":g.begin_cook(0)
		return
	if g.pending_nonpayer()>=0 and g.incident_action("municipal"):return
	var o:Dictionary=s.orders[0]
	var pending:Array=g.pending_recipes(o)
	if pending.is_empty():return
	var r:Dictionary=g.recipe(pending[0])
	var want:String=r.get("kind","waffle")
	var plate_idx:=-1
	for j in range(s.plates.size()):
		if s.plates[j].base and s.plates[j].kind==want and s.plates[j].items.all(func(x):return x in r.items):
			plate_idx=j;break
	if plate_idx>=0:
		var plate:Dictionary=s.plates[plate_idx]
		for id in r.items:
			if not id in plate.items:
				if not g.add_topping(id,plate_idx):g.prep(id)
				return
		if r.get("packed",false) and not plate.packed and not g.owned("auto_pack"):g.pack_plate(plate_idx);return
		if want=="waffle" and not plate.packed and not plate.get("folded",false) and not g.owned("auto_pack"):g.fold_plate(plate_idx);return
		g.serve(int(o.id),plate_idx)
		return
	var empty:=-1
	for j in range(s.plates.size()):
		if not s.plates[j].base:empty=j;break
	if empty<0:g.discard_plate(0);return
	if want!="waffle":g.make_special(want,empty);return
	for i in range(s.irons.size()):
		var phase:String=s.irons[i].phase
		if phase=="ready":g.plate_base(i,empty);return
		if phase=="burnt":g.discard_iron(i);return
		if phase=="batter":g.begin_cook(i);return
		if phase=="empty":
			if s.batter<=0:g.mix()
			else:g.pour(i)
			return
func run() -> void:
	var g:=Model.new(4242)
	var total_sales:=0
	var upgrades_at_20:=0
	var total_services:=0
	for day in range(1,101):
		for item in g.catalog.upgrades:
			if g.can_buy(item.id,"gold"):g.buy(item.id,"gold")
		var start_gold:int=g.state.gold
		var ok:bool=g.start_day("2026-12-15")
		for i in range(1300):
			if not g.active():break
			act(g);g.tick(0.25)
		var s:Dictionary=g.state
		var expected:=start_gold+int(s.sales)+int(s.tips)+int(s.goal_bonus)-int(s.stolen)-int(s.security_cost)-int(s.gifts)
		total_sales+=int(s.sales);total_services+=int(s.served)
		var stock_ok:bool=s.stock.values().all(func(x):return int(x)>=0 and int(x)<=g.stock_cap())
		check(ok and s.phase=="summary" and s.gold==expected and s.gold>=0 and s.tokens==0 and stock_ok and s.served>0,"day %d ledger, stock, service and no ads" % day)
		if day==20:upgrades_at_20=s.upgrades.size()
		g.next_day()
	check(g.state.day==101 and total_services>=100,"100 days complete with repeat service")
	check(upgrades_at_20>0 and g.state.upgrades.size()>upgrades_at_20,"gold funds progressive upgrades")
	print("ECONOMY METRICS: services=",total_services,", sales=",total_sales,", upgrades day20=",upgrades_at_20,", final=",g.state.upgrades.size(),"/",g.catalog.upgrades.size(),", gold=",g.state.gold)
	print("ECONOMY RESULT: ",passed," passed, ",failed," failed")
	quit(0 if failed==0 else 1)

