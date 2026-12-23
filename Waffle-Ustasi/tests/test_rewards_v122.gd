extends SceneTree
const Model=preload("res://scripts/core/game_state.gd")
const Store=preload("res://scripts/core/save_store.gd")
const Field=preload("res://scripts/ui/playfield.gd")
var passed:=0
var failed:=0
func check(ok:bool,what:String)->void:
	if ok:passed+=1
	else:failed+=1;printerr("FAIL: ",what)
func _initialize()->void:
	var g:=Model.new(122)
	var date:="2026-12-21"
	check(not g.has_method("claim_test_coupon") and not g.has_method("qa_day_100"),"test coupon is gone")
	check(g.state.tokens==0,"no normal free coupon")
	g.state.day=100;g.state.tokens=20000
	var total:=0
	for item in g.catalog.upgrades:total+=int(item.tokens)
	check(total<=20000,"20,000 tokens cover the entire catalog")
	for n in range(8):
		for item in g.catalog.upgrades:
			if not g.owned(item.id):g.buy(item.id,"tokens")
	for item in g.catalog.upgrades:check(g.owned(item.id),"token purchase "+str(item.id))
	g=Model.new(123);g.state.day=100;g.state.gold=20000;g.state.tokens=100
	var chosen:Dictionary={}
	for item in g.catalog.upgrades:
		if g.can_buy(item.id,"mixed"):chosen=item;break
	check(not chosen.is_empty(),"mixed offer found")
	if not chosen.is_empty():
		var cost:=g.mixed_cost(chosen.id)
		check(cost.tokens*90<=float(chosen.gold)*0.30 and cost.gold+cost.tokens*90==chosen.gold,"30 percent cap and exact value")
		var old_gold:int=g.state.gold;var old_tokens:int=g.state.tokens
		check(g.buy(chosen.id,"mixed"),"mixed purchase")
		check(g.state.gold==old_gold-cost.gold and g.state.tokens==old_tokens-cost.tokens,"both currencies charged once")
		check(not g.buy(chosen.id,"mixed"),"duplicate ownership blocked")
	g=Model.new(124)
	check(Model.Engagement.claim_login(g.state,date),"first daily login")
	check(not Model.Engagement.claim_login(g.state,date),"login cannot repeat")
	check(g.ad_gold_reward("login",date)==100,"login ad duplicates actual gold only")
	check(not g.reward_ad("cancel",date,false,"login"),"cancel grants nothing")
	check(g.reward_ad("login1",date,true,"login") and g.state.gold==300,"double daily gold")
	check(not g.reward_ad("login2",date,true,"login"),"duplicate login bonus blocked")
	g.state.phase="summary";g.state.sales=501
	check(g.ad_gold_reward("sales",date)==250,"50 percent sales rounded down")
	check(g.reward_ad("summary1",date,true,"sales") and g.state.gold==550,"sales reward")
	check(not g.reward_ad("summary2",date,true,"sales"),"once per game day")
	check(not g.reward_ad("summary3","2026-12-22",true,"sales"),"calendar rollover cannot duplicate same day bonus")
	for i in range(3):check(g.reward_ad("token-"+str(i),date,true),"shared reward quota "+str(i))
	check(g.state.tokens==9 and g.ad_remaining(date)==0,"shared limit, not independent quotas")
	check(not g.reward_ad("too-many",date,true),"quota blocked")
	var store:=Store.new("user://v122-"+str(Time.get_ticks_usec())+".json")
	check(store.save(g.state),"save reward state")
	var restored:=store.load_state()
	check(not restored.is_empty() and restored.ad_bonus_day==g.state.day and restored.engagement.login_bonus_date==date,"reward markers persist")
	DirAccess.remove_absolute(ProjectSettings.globalize_path(store.path))
	g.next_day();check(g.state.phase=="shop","normal day transition")
	check(not g.reward_ad("no-sales","2026-12-22",true,"sales"),"no sales ad in shop")
	g.state.phase="day"
	check(not g.reward_ad("during","2026-12-22",true),"no service ad")
	check(Field.WAFFLE_BASE.get_width()>=500,"new waffle asset imported")
	print("REWARDS V122 RESULT: ",passed," passed, ",failed," failed")
	quit(0 if failed==0 else 1)
