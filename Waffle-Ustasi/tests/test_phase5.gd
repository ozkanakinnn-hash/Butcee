extends SceneTree
const Model=preload("res://scripts/core/game_state.gd")
const E=preload("res://scripts/core/engagement.gd")
const Store=preload("res://scripts/core/save_store.gd")
const Sound=preload("res://scripts/ui/sound_bank.gd")
var passed:=0
var failed:=0
func check(ok:bool,title:String) -> void:
	if ok:
		passed+=1
		print("PASS: ",title)
	else:
		failed+=1
		printerr("FAIL: ",title)
func _initialize() -> void:
	call_deferred("run")
func run() -> void:
	var g:=Model.new(19)
	var s:Dictionary=g.state
	var e:Dictionary=s.engagement
	check(E.valid_date("2028-02-29") and not E.valid_date("2026-02-29") and not E.valid_date("2026-13-01") and not E.valid_date("2026-+1-01"),"strict leap year/calendar validation")
	check(E.week_key("2026-12-14")=="2026-12-14" and E.week_key("2026-12-20")=="2026-12-14","Monday-Sunday weekly key")
	check(E.claim_login(s,"2026-12-14") and s.gold==200 and e.login_cycle==1,"first login gives 100 gold")
	check(not E.claim_login(s,"2026-12-14") and s.gold==200,"duplicate daily login cannot pay")
	check(not E.claim_login(s,"2026-12-13"),"backwards date cannot pay")
	check(E.claim_login(s,"2026-12-17") and s.gold==350 and e.login_cycle==2,"gap does not reset login progress")
	for date in ["2026-12-18","2026-12-19","2026-12-21","2026-12-23","2026-12-24"]:
		check(E.claim_login(s,date),"login cycle "+date)
	check(e.login_cycle==0 and s.gold==1000 and s.tokens==8 and "sign_gift" in e.owned,"seven-day cycle grants sign and correct currencies")
	check(not E.purchase(s,"sign_gift","gold"),"gift-only sign never sold for free")
	check(E.equip(s,"sign_gift") and e.equipped.sign=="sign_gift","gift can be equipped")
	check(not E.equip(s,"wall_rose"),"cannot equip locked cosmetic")
	var balance:int=s.gold
	check(E.purchase(s,"wall_rose","gold") and s.gold==balance-220,"cosmetic purchase charges once")
	check(not E.purchase(s,"wall_rose","gold") and s.gold==balance-220,"duplicate cosmetic purchase blocked")
	check(E.equip(s,"wall_rose") and e.equipped.wall=="wall_rose","equipped wall persists")
	check(not E.purchase(s,"counter_marble","tokens") and not E.purchase(s,"counter_walnut","cash"),"insufficient and unknown currency blocked")
	check(E.purchase(s,"light_pink","tokens") and s.tokens==3 and E.equip(s,"light_pink"),"token cosmetics use gameplay tokens only")
	check(E.validate(e),"valid cosmetics and reward record")
	check(g.start_day("2026-12-24"),"event date starts shop day")
	check(not E.claim_login(s,"2026-12-25") and not E.equip(s,"wall_classic") and not E.purchase(s,"decor_bunting","gold"),"rewards and cosmetics locked during service")
	check(not g.sync_calendar("2026-12-25") and e.date=="2026-12-24","active game anchored to starting calendar day")
	g.state.day=20
	check(E.event_for("2026-12-20")=="winter" and E.event_for("2027-01-07")=="winter" and E.event_for("2027-01-08")=="","winter event boundaries")
	check(E.event_for("2027-02-10")=="love" and E.event_for("2027-02-17")=="love" and E.event_for("2027-02-18")=="","love event boundaries")
	check(E.event_for("2027-06-20")=="summer" and E.event_for("2027-08-31")=="summer" and E.event_for("2027-09-01")=="","summer event boundaries")
	var event_ids:=g.eligible_recipes().filter(func(r):return r.has("event")).map(func(r):return r.id)
	check("event_warm_caramel" in event_ids and not "event_snow_waffle" in event_ids and not "event_berry_heart" in event_ids,"event respects season and locked materials")
	var vip:Dictionary=g.catalog.customers.filter(func(p):return p.id=="vip")[0]
	check(g.catalog.customers.size()==30 and vip.tip_bonus==6,"30 profiles and distinct VIP tip behavior")
	check(g.customer_tip({"patience":50.0,"max_patience":50.0,"tip_bonus":6})>g.customer_tip({"patience":50.0,"max_patience":50.0,"tip_bonus":1}),"VIP earns greater tip at same wait")
	check(g.customer_tip({"patience":10.0,"max_patience":50.0,"tip_bonus":6})<g.customer_tip({"patience":50.0,"max_patience":50.0,"tip_bonus":6}),"tip decreases as patience drops")
	g.state.orders=[]
	var rec:=g.recipe("event_warm_caramel")
	g.state.orders.append({"id":200,"recipe":rec.id,"patience":50.0,"max_patience":50.0,"tip_bonus":6,"mistakes":0})
	g.state.plates[0]={"base":true,"items":rec.items.duplicate(),"kind":"waffle","packed":false}
	g.fold_plate(0)
	check(g.serve(200,0) and e.lifetime.event_served==1 and e.streak==1 and e.daily.perfect==1 and e.daily.served==1,"correct first-time event service counts once")
	check(not g.serve(200,0) and e.daily.served==1,"duplicate service cannot inflate tasks")
	g.state.orders.append({"id":201,"recipe":"classic","patience":50.0,"max_patience":50.0,"mistakes":0})
	g.state.plates[0]={"base":true,"items":["banana"],"kind":"drink","packed":false}
	check(not g.serve(201,0) and e.streak==0 and g.state.orders[0].mistakes==1,"wrong order breaks perfect streak")
	g.state.plates[0].kind="waffle"
	g.state.plates[0].items=["milk_choc","strawberry"]
	g.fold_plate(0)
	check(g.serve(201,0) and e.daily.served==2 and e.daily.perfect==1,"corrected order pays but not perfect")
	for i in range(5):g._pay(45,10,true)
	check(e.lifetime.best_streak==5 and e.daily.perfect==6 and e.weekly.served==7,"quest and streak trackers")
	check(not E.claim_task(s,"d_serve","2026-12-24"),"no task claims in active day")
	g._end_day()
	check(e.lifetime.days==1 and e.weekly.days==1,"finished day increments tasks")
	g._end_day()
	check(e.lifetime.days==1,"day cannot count twice")
	balance=int(s.gold)
	check(E.claim_task(s,"d_serve","2026-12-24") and s.gold==balance+50,"claim daily task once")
	check(not E.claim_task(s,"d_serve","2026-12-24") and s.gold==balance+50,"task claim replay denied")
	check(E.claim_task(s,"a_streak","2026-12-24") and s.tokens==5,"achievement currency reward")
	balance=int(s.gold)
	check(g.sync_calendar("2026-12-25") and s.gold==balance+65 and e.daily.served==0 and e.weekly.served==7,"completed unclaimed daily rewards banked, daily reset, weekly retained")
	check(not g.sync_calendar("2026-12-25") and s.gold==balance+65,"rollover cannot bank twice")
	E.record(e,"served",35)
	check(g.sync_calendar("2026-12-28") and e.weekly.served==0 and e.lifetime.served==42,"weekly resets without losing lifetime")
	check(g.next_day() and g.start_day("2026-12-23") and e.active_event=="","backdated play remains playable without seasonal access")
	g._end_day();g.next_day()
	# New save migration from actual v2 structure, including a packed plate.
	var store:=Store.new("user://phase5-"+str(Time.get_ticks_usec())+".json")
	var old:Dictionary=s.duplicate(true);old.schema=2;old.erase("engagement")
	old.phase="day";old.plates=[{"base":true,"items":["milk_choc"],"kind":"waffle","packed":true}]
	old.ad_receipts=["earlier"];old.ad_count=1;old.ad_date="2026-12-24"
	check(store.save(old),"v2 fixture saved")
	var restored:=store.load_state()
	check(restored.schema==Model.SCHEMA and restored.gold==old.gold and restored.plates[0].packed and restored.ad_receipts==old.ad_receipts and restored.engagement.owned.size()==5,"v2 migration preserves packed plates, wallet and ad receipts")
	check(store.save(s),"v3 save committed")
	restored=store.load_state()
	check(restored.engagement.equipped==e.equipped and restored.engagement.login_cycle==e.login_cycle and restored.engagement.lifetime==e.lifetime and restored.engagement.lifetime_claimed==e.lifetime_claimed,"new rewards, lifetime claims and cosmetics survive restart")
	var corrupt:=s.duplicate(true);corrupt.engagement.equipped.wall="invalid_skin"
	check(not E.validate(corrupt.engagement),"invalid equipped item rejected")
	var musical:=Sound.make_music()
	check(musical.get_length()>8.0 and musical.loop_mode==AudioStreamWAV.LOOP_FORWARD and musical.data.size()>100000,"original music loop PCM generated")
	for key in ["mix","pour","cook","ready","topping","cash","error","gift"]:
		var stream:=Sound.make_effect(key)
		check(stream.get_length()>0.1 and stream.data.size()>1000,"original sound "+key)
	for suffix in ["",".bak",".tmp"]:
		DirAccess.remove_absolute(ProjectSettings.globalize_path(store.path+suffix))
	print("PHASE5 RESULT: ",passed," passed, ",failed," failed")
	quit(0 if failed==0 else 1)

