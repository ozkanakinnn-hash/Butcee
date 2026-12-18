extends SceneTree
const Model=preload("res://scripts/core/game_state.gd")
const Field=preload("res://scripts/ui/playfield.gd")
const Store=preload("res://scripts/core/save_store.gd")
const Motion=preload("res://scripts/ui/character_motion.gd")
var ok_count:=0
var failed:=0
func _initialize()->void:call_deferred("run")
func check(ok:bool,label:String)->void:
	if ok:ok_count+=1;print("PASS: ",label)
	else:failed+=1;printerr("FAIL: ",label)
func redraw(f:Control)->void:
	f.queue_redraw();await process_frame;await process_frame
func zone(f:Control,k:String,id:Variant)->Vector2:
	for z in f.zones:
		if z.kind==k and z.id==id:return z.rect.get_center()
	return Vector2(-10000,-10000)
func drag(f:Control,a:Vector2,b:Vector2)->void:
	f.press(a,7);f.move(a.lerp(b,0.5),7);f.release(b,7)
func run()->void:
	var g:=Model.new(61)
	check(g.catalog.days[0].seconds==120 and g.catalog.days[49].seconds==240 and g.catalog.days[99].seconds==300,"campaign length increases from 120 to 300 seconds")
	g.start_day()
	check(g.state.time==120.0 and g.state.orders.is_empty(),"day begins with exactly 02:00 and no guest")
	check(g.mix() and g.pour(0) and g.begin_cook(0),"prepare before customer")
	g.tick(g.cook_time())
	check(g.state.orders.size()==1 and g.state.irons[0].phase=="ready","first guest arrives when waffle baked")
	g.state.irons[0]=g.reset_station()
	var patience:float=g.state.orders[0].patience
	g.tick(0.3)
	check(g.state.orders[0].patience==patience and not g.order_ready(g.state.orders[0]),"entrance does not waste patience")
	g.tick(0.42)
	check(g.order_ready(g.state.orders[0]),"order begins after entrance")
	g.tick(1.0)
	check(absf(g.state.orders[0].patience-(patience-1))<0.001,"guest own wait timer decreases")
	# Test exact full day in fixed simulation steps, independent of having customers.
	var timer:=Model.new(12);timer.start_day();timer.state.spawn_in=99999
	for i in range(2200):timer.tick(0.05)
	check(timer.state.phase=="closing" and absf(timer.state.closing-10)<0.0001,"last ten seconds are part of day")
	var next:int=timer.state.next_order
	for i in range(199):timer.tick(0.05)
	check(timer.active() and timer.state.next_order==next and timer.state.closing<0.051,"no new guests during closing; no early end")
	timer.tick(0.05)
	check(timer.state.phase=="summary" and timer.state.closing==0.0,"summary exactly at 120 seconds")
	# All actions below use the physical field's actual touch gesture handlers.
	g.state.orders=[{"id":101,"recipe":"classic","patience":60.0,"max_patience":60.0,"portrait":2,"voice":"adult_f"}]
	g.state.spawn_in=9999;g.state.stock.strawberry=0;g.state.stock.banana=0
	var f:=Field.new();root.add_child(f);f.size=Vector2(1800,900);f.configure(g);f.set_process(false)
	var audio:Array=[]
	f.sound_requested.connect(func(key):audio.append(key))
	f.observe(1.0);await redraw(f)
	var bowl:=zone(f,"bowl",0)
	f.press(Vector2(122,510),7)
	for p in [Vector2(159,540),Vector2(122,575),Vector2(86,540),Vector2(122,510)]:f.move(p,7)
	check(g.state.batter==1 and f.pointer==7,"held stirring creates batter before release")
	f.release(Vector2(122,510),7)
	check(g.state.batter==1,"stir release creates no duplicate batter")
	drag(f,bowl,zone(f,"iron",0))
	check(g.state.batter==0 and g.state.irons[0].phase=="batter","drag ladle pours exact portion")
	var iron:=zone(f,"iron",0)
	drag(f,iron-Vector2(0,48),iron+Vector2(0,46))
	check(g.state.irons[0].phase=="cooking","drag lid down to start cook")
	g.tick(g.cook_time());f.observe(g.cook_time());await redraw(f)
	drag(f,iron,zone(f,"plate",0))
	check(g.state.plates[0].base,"drag baked waffle onto plate")
	drag(f,zone(f,"ingredient","strawberry"),Vector2(139,743))
	await redraw(f)
	check(g.board_id()=="strawberry","whole fruit dragged to physical cutting board")
	var knife:=zone(f,"knife",0)
	f.press(knife,7)
	f.move(Vector2(94,743),7)
	check(g.state.fruit_work.strawberry==1 and not g.fruit_ready(),"first movement cuts while knife is held")
	f.move(Vector2(205,743),8)
	check(g.state.fruit_work.strawberry==1,"other finger ignored")
	f.move(Vector2(205,743),7);f.move(Vector2(94,743),7)
	check(g.fruit_ready() and audio.count("slice")==g.slice_goal() and g.state.stock.strawberry==0,"three held crossings cut three slices without creating stock")
	f.release(zone(f,"ingredient","strawberry"),7)
	check(g.fruit_ready() and g.state.stock.strawberry==0,"knife release cannot transfer fruit")
	await redraw(f)
	drag(f,Vector2(139,743),zone(f,"ingredient","banana"))
	check(g.fruit_ready() and g.state.stock.banana==0,"wrong fruit bin rejected")
	drag(f,Vector2(139,743),zone(f,"ingredient","strawberry"))
	check(g.state.stock.strawberry==1 and g.board_id().is_empty(),"finished slices lifted and transferred once")
	await redraw(f)
	var plate:=zone(f,"plate",0)
	drag(f,zone(f,"ingredient","strawberry"),plate)
	f.press(zone(f,"ingredient","milk_choc"),7)
	f.move(plate+Vector2(-20,0),7);f.move(plate+Vector2(0,15),7);f.release(plate+Vector2(20,0),7)
	check(g.state.plates[0].items.size()==2 and g.state.plates[0].get("sauce_paths",{}).has("milk_choc"),"drag fruit and draw actual sauce on waffle")
	g.state.orders[0].patience=8.0;f.observe(0.05);await redraw(f)
	check(f.alert_active and audio.count("order_warning")==1 and f.visuals[101].impatient,"red patience and warning independent of speech")
	drag(f,plate,zone(f,"order",101))
	check(g.state.served==1 and g.state.orders.is_empty() and g.state.cash_due==0 and g.state.meal_payments.size()==1,"drag meal accepted, no money before eating")
	check(g.occupied_customer_slots()==1 and not g.serve(101,0),"meal occupies guest slot and cannot be delivered twice")
	g.tick(0.7);f.observe(0.7)
	check(g.state.cash_due==0 and g.state.meal_payments.size()==1,"while eating no money to collect")
	var store:=Store.new("user://held-gesture-qa.json")
	check(store.save(g.state),"save before customer payment")
	var recovered:=store.load_state()
	check(not recovered.is_empty() and recovered.meal_payments.size()==1,"receipt survives reload")
	f.free();g.state=recovered
	f=Field.new();root.add_child(f);f.size=Vector2(1800,900);f.configure(g);f.set_process(false)
	check(f.departures.size()==1 and f.departures[0].food.items.size()==2,"resumed guest meal still visible")
	var before_payment:int=g.state.gold
	g.tick(Model.PAYMENT_DELAY-0.7);f.observe(Model.PAYMENT_DELAY-0.7);await redraw(f)
	var amount:int=g.state.gold-before_payment
	check(amount>=45 and g.state.meal_payments.is_empty() and g.occupied_customer_slots()==0,"earned payment posted once after eating")
	check(f.flight_motion.flights.values().any(func(x):return x.kind=="payment"),"coins animate from customer to gold counter")
	var gold:int=g.state.gold
	drag(f,zone(f,"cash_coins",0),zone(f,"cash",0))
	check(g.state.cash_due==0 and g.state.gold==gold,"drag physical coins into register")
	g.tick(1.0);check(g.collect_cash()==0 and g.state.gold==gold,"no duplicated receipt after further time")
	# Complete a delivered order at closing without losing earned receipt.
	g.state.phase="closing";g.state.closing=0.05
	g.state.orders=[{"id":102,"recipe":"classic","patience":60.0,"max_patience":60.0}]
	g.state.plates[0]={"base":true,"items":["milk_choc","strawberry"],"kind":"waffle","packed":false}
	g.fold_plate(0)
	check(g.serve(102,0) and g.state.meal_payments.size()==1,"final second service accepted")
	g.tick(0.05)
	var r:=g.day_report()
	check(g.state.phase=="summary" and g.state.meal_payments.is_empty() and g.state.cash_due==0 and r.closing_gold==r.opening_gold+r.net,"settlement at deadline reconciles exactly")
	f.free()
	for suffix in ["",".tmp",".bak"]:DirAccess.remove_absolute(ProjectSettings.globalize_path(store.path+suffix))
	print("COUNTER GESTURES RESULT: ",ok_count," passed, ",failed," failed")
	quit(1 if failed else 0)

