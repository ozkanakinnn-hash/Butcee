extends SceneTree
const Model=preload("res://scripts/core/game_state.gd")
var passed:=0
var failed:=0
func _initialize() -> void:
	call_deferred("run")
func check(ok:bool,title:String) -> void:
	if ok:
		passed+=1
		print("PASS: ",title)
	else:
		failed+=1
		printerr("FAIL: ",title)
func run() -> void:
	var g:=Model.new(123)
	# Run every day in order, use model phase transitions; never grant ad rewards.
	for d in range(1,101):
		var ok:bool=g.state.day==d and g.start_day("2026-12-15")
		ok=ok and g.mix() and g.pour(0) and g.begin_cook(0)
		for i in range(10): g.tick(1.0)
		ok=ok and g.plate_base(0,0)
		g.tick(Model.ARRIVAL_SECONDS)
		var order:Dictionary=g.state.orders[0]
		var rec:=g.recipe(order.recipe)
		ok=ok and rec.get("kind","waffle")=="waffle"
		for id in rec.items:
			ok=ok and g.add_topping(id,0)
		ok=ok and g.fold_plate(0) and g.serve(int(order.id),0)
		# Continue until summary, approving no ads and ignoring special incidents.
		for i in range(310):
			if not g.active(): break
			g.tick(1.0)
		ok=ok and g.state.phase=="summary" and g.state.gold>=0 and g.next_day()
		check(ok,"day "+str(d)+" completes without ads or purchases")
	check(g.state.day==101 and g.state.tokens==0,"100 consecutive days reach endless offline")
	# Auto tray must not crowd milkshake/sundae work when there is no waffle demand.
	g.state.gold=999999
	for i in range(4):
		for u in g.catalog.upgrades: g.buy(u.id,"gold")
	g.start_day("2026-12-15"); g.state.orders=[]
	g.state.orders.append({"id":99999,"recipe":"recipe_vanilla_shake","name":"Test","en":"Test","portrait":0,"patience":60.0,"max_patience":60.0})
	g.state.spawn_in=999
	for i in range(10):g.tick(1.0)
	check(not g.state.plates[0].base and not g.state.plates[1].base,"auto tray respects non-waffle order demand")
	check(g.make_special("drink",0),"drink station remains usable with auto tray")
	print("PROGRESSION RESULT: ",passed," passed, ",failed," failed")
	quit(0 if failed==0 else 1)

