extends SceneTree
const Ads = preload("res://scripts/platform/ads_adapter.gd")
const Model = preload("res://scripts/core/game_state.gd")
const Store = preload("res://scripts/core/save_store.gd")
const Bridge = preload("res://scripts/platform/admob_bridge.gd")
var passed := 0
var failed := 0
var settled: Array = []

func check(ok: bool, name: String) -> void:
	if ok:
		passed += 1
		print("PASS: ",name)
	else:
		failed += 1
		printerr("FAIL: ",name)

func _initialize() -> void:
	var g := Model.new(7)
	var a := Ads.new()
	a.finished.connect(func(receipt, completed): settled.append([receipt,completed]))
	check(not a.available() and not a.request(),"desktop default: no simulated ad or real request")
	check(Bridge.ANDROID_REWARDED.ends_with("/5224354917") and Bridge.IOS_REWARDED.ends_with("/1712485313"),"platform demo IDs")
	check(a.request_test() and not a.request_test(),"one pending developer simulation")
	a.finish_test(false)
	a.finish_test(true)
	check(settled.size()==1 and not settled[0][1],"cancel and duplicate completion: no reward")
	# Drive the exact adapter callbacks used by the native bridge; not a device SDK test.
	a._begin("admob-test")
	var id := a.serial
	a._native_event(id,"earned")
	a._native_event(id,"showing")
	a._native_event(id,"dismissed")
	check(settled.size()==2 and not settled[-1][1],"reward before showing rejected")
	a._begin("admob-test")
	id = a.serial
	a._native_event(id-1,"showing")
	a._native_event(id,"showing")
	a._native_event(id,"earned")
	a._native_event(id,"earned")
	a._native_event(id,"dismissed")
	a._native_event(id,"dismissed")
	check(settled.size()==3 and settled[-1][1] and not a.busy(),"one earned reward despite duplicate SDK callback")
	check(a.cooldown_seconds()>0 and not a.can_request(),"45s session cooldown after settlement")
	for cause in ["no_fill","consent_error","consent_required","show_error"]:
		a._begin("admob-test")
		a._native_event(a.serial,cause)
		check(not settled[-1][1] and not a.busy() and a.last_error==cause,"fail closed: "+cause)
	a._begin("admob-test")
	a.deadline_ms = 0
	a.poll()
	check(a.last_error=="timeout" and not a.busy() and not settled[-1][1],"timeout restores game access")
	check(a.bridge.suspended,"no reuse of outstanding native operation after timeout")
	var date := "2026-12-15"
	check(g.reward_ad("shop-1",date,true),"shop reward")
	g.state.phase = "summary"
	check(g.reward_ad("summary-1",date,true),"summary reward")
	check(not g.reward_ad("shop-1",date,true),"duplicate blocked across placements")
	for i in range(3):
		check(g.reward_ad("more-"+str(i),date,true),"combined quota "+str(i))
	check(g.state.tokens==15 and g.ad_remaining(date)==0,"five completed ads, fifteen tokens")
	check(not g.reward_ad("over",date,true),"summary cannot bypass cap")
	check(g.ad_remaining("2026-12-14")==0 and not g.reward_ad("rollback","2026-12-14",true),"date rollback blocked")
	var store := Store.new("user://waffle-ad-test-"+str(Time.get_ticks_usec())+".json")
	check(store.save(g.state),"reward receipt saved")
	var restored := Model.new(8)
	restored.state = store.load_state()
	check(restored.state.tokens==15 and restored.ad_remaining(date)==0,"quota and token survive reload")
	check(not restored.reward_ad("summary-1","2026-12-16",true),"receipt still protected after day change")
	check(restored.reward_ad("newday","2026-12-16",true) and restored.state.tokens==18,"new calendar day")
	restored.state.phase = "day"
	check(not restored.reward_ad("during","2026-12-16",true),"no ad rewards while serving")
	restored.state.phase = "closing"
	check(not restored.reward_ad("closing","2026-12-16",true),"no ad rewards while closing")
	DirAccess.remove_absolute(ProjectSettings.globalize_path(store.path))
	print("ADS RESULT: ",passed," passed, ",failed," failed")
	quit(0 if failed==0 else 1)
