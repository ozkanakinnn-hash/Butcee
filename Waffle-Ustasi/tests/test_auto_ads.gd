extends SceneTree
## Automatic ads: every third day, return from background, never during service; plus rating button.
const Bridge=preload("res://scripts/platform/admob_bridge.gd")
const Ads=preload("res://scripts/platform/ads_adapter.gd")
const AutoAds=preload("res://scripts/platform/auto_ads.gd")
const Brand=preload("res://scripts/ui/brand.gd")
const Counter=preload("res://scenes/counter.tscn")
class Content extends RefCounted:
	var on_ad_showed_full_screen_content:Callable
	var on_ad_dismissed_full_screen_content:Callable
	var on_ad_failed_to_show_full_screen_content:Callable
class FakeAd extends RefCounted:
	var full_screen_content_callback:=Content.new()
	var shown:=0
	var destroyed:=0
	func show()->void:shown+=1;full_screen_content_callback.on_ad_showed_full_screen_content.call()
	func destroy()->void:destroyed+=1
class FakeBridge extends Bridge:
	var loads:Array=[]
	func available()->bool:return not suspended
	func current_unit(kind:String="rewarded")->String:return "ca-app-pub-1234567890123456/1234567890" if kind!="off" else ""
	func begin(id:int,notify:Callable,_preparing:bool=false)->void:active=id;callback=notify
	func prepare(id:int,notify:Callable)->void:active=id;callback=notify
	func load_auto(kind:String,loaded:Callable,failed:Callable)->RefCounted:
		loads.append([kind,loaded,failed]);return RefCounted.new()
	func refresh_consent(_done:Callable)->void:pass
var passed:=0
var failed:=0
func _initialize()->void:call_deferred("run")
func check(ok:bool,title:String)->void:
	if ok:passed+=1
	else:failed+=1;printerr("FAIL: ",title)
func setup(a:RefCounted)->AutoAds:
	a.bridge=FakeBridge.new()
	return AutoAds.new(a)
func run()->void:
	check(not AutoAds.day_due(1) and not AutoAds.day_due(2) and AutoAds.day_due(3) and not AutoAds.day_due(4) and AutoAds.day_due(6),"ad after every third day")
	var cfg:={"interstitial":Bridge.DEMO.ios.interstitial}
	check(Bridge.unit_for("interstitial","ios",false,cfg)=="" and Bridge.unit_for("open","ios",false,{})=="","release never uses demo or missing units")
	check(Bridge.unit_for("open","ios",true,{})==Bridge.DEMO.ios.open and Bridge.unit_for("interstitial","android",true,{})==Bridge.DEMO.android.interstitial,"debug uses demo units")
	var a:=Ads.new()
	var auto:=setup(a)
	auto.tick(false)
	check(a.phase=="idle","consent is never prepared during service")
	auto.tick(true)
	check(a.phase=="prepare" and not a.busy() and not a.can_request(),"preparing leaves the menu usable")
	a._prepare_event(a.serial,"form");check(a.busy(),"consent form blocks the game")
	a._prepare_event(a.serial,"loading");check(not a.busy(),"menu usable after the form")
	a._prepare_event(a.serial,"prepared");check(a.phase=="idle","prepared")
	a.bridge.sdk_ready=true
	auto.tick(true);auto.tick(true)
	check(a.bridge.loads.size()==2,"each kind loaded once")
	check(not auto.show("interstitial"),"nothing shown before loading")
	var one:=FakeAd.new();var two:=FakeAd.new()
	a.bridge.loads[0][1].call(one);a.bridge.loads[1][1].call(two)
	var after:=[0]
	check(auto.show("interstitial",func():after[0]+=1) and one.shown==1 and a.busy(),"interstitial shown and game waits")
	check(not auto.show("open") and not a.request(),"one full-screen ad at a time")
	one.full_screen_content_callback.on_ad_dismissed_full_screen_content.call()
	one.full_screen_content_callback.on_ad_dismissed_full_screen_content.call()
	check(after[0]==1 and one.destroyed==1 and not a.busy(),"dismiss settles once")
	check(not auto.show("open"),"one minute between automatic ads")
	a.last_full_ms=-1
	a.set_foreground(false);check(not auto.show("open"),"never in background");a.set_foreground(true)
	auto.slots["open"].loaded_at-=4000.0
	check(not auto.ready("open"),"stale ad not shown")
	auto.tick(true);check(two.destroyed==1,"stale ad destroyed")
	auto.tick(true);a.bridge.loads[-1][2].call()
	var count:int=a.bridge.loads.size();auto.tick(true)
	check(not a.bridge.loads.slice(count).any(func(l):return l[0]=="open"),"failed load waits before retry")
	a.phase="prepare";a.deadline_ms=0;a.poll();check(a.phase=="idle" and a.bridge.suspended,"prepare timeout turns ads off, game continues")
	check("6850641240" in Brand.review_url("iOS") and "action=write-review" in Brand.review_url("iOS") and "akin.ai4" in Brand.review_url("Android"),"rating links")
	# Real scene
	var c:=Counter.instantiate()
	c.store=preload("res://scripts/core/save_store.gd").new("user://auto-ads-"+str(Time.get_ticks_usec())+".json")
	root.add_child(c);c.set_process(false)
	c.ads.bridge=FakeBridge.new();c.ads.bridge.sdk_ready=true
	var texts:=func()->Array:return c.root.find_children("*","Button",true,false).map(func(b):return b.text)
	for day in [2,3]:
		c.game.state.day=day;c.game.start_day();c.game.state.phase="summary";c.build();await process_frame
		var rate:bool=texts.call().any(func(t):return "değerlendir" in t)
		check(rate==(day==3),"rating offered from day 3, day %d"%day)
		var ad:=FakeAd.new();c.auto_ads.accept("interstitial",ad)
		for b in c.root.find_children("*","Button",true,false):
			if b.text.begins_with("Yeni gün"):b.pressed.emit()
		await process_frame
		check(c.game.state.phase=="shop" and ad.shown==(1 if day==3 else 0),"interstitial only after day 3, day %d"%day)
		if ad.shown:ad.full_screen_content_callback.on_ad_dismissed_full_screen_content.call()
	c.ads.last_full_ms=-1
	c.game.state.gold=0;c.game.state.tokens=0;c.shop_tab="upgrades";c.shop_filter="available";c.build();await process_frame
	check(not c.suggest_buttons.is_empty(),"ad suggested when an upgrade is not affordable")
	c._update_ad_offer();check(not c.suggest_buttons[0].disabled,"suggestion can be tapped")
	c.game.state.gold=9999999;c.game.state.tokens=99999;c.build();await process_frame
	check(c.suggest_buttons.is_empty(),"no suggestion when affordable")
	var back:=FakeAd.new();c.auto_ads.accept("open",back)
	c.notification(Node.NOTIFICATION_APPLICATION_PAUSED);c.away_since-=2.0;c.notification(Node.NOTIFICATION_APPLICATION_RESUMED)
	await create_timer(0.6).timeout
	check(back.shown==0,"very short trip: no ad")
	c.skip_return_ad=true
	c.notification(Node.NOTIFICATION_APPLICATION_PAUSED);c.away_since=maxf(0.0,c.away_since-20.0);c.notification(Node.NOTIFICATION_APPLICATION_RESUMED)
	await create_timer(0.6).timeout
	check(back.shown==0,"our own link or share: no ad on return")
	c.notification(Node.NOTIFICATION_APPLICATION_PAUSED);c.away_since-=20.0;c.notification(Node.NOTIFICATION_APPLICATION_RESUMED)
	await create_timer(0.6).timeout
	check(back.shown==1 and c.ads.busy(),"ad on return from background")
	back.full_screen_content_callback.on_ad_dismissed_full_screen_content.call()
	check(not c.ads.busy(),"game continues after the return ad")
	c.game.state.rate_opened=true;c.commit_save()
	check(c.store.load_state().get("rate_opened",false),"rating tap is remembered")
	# Same native event order as on an iPhone: presenting, showing, earned, dismissed.
	c.game.state.tokens=0
	for earned in [false,true]:
		c.ads.next_request_ms=0;c.ad_kind="tokens";c._request_ad()
		for event in ["loading","presenting","showing"]+(["earned"] if earned else [])+["dismissed"]:c.ads._native_event(c.ads.serial,event)
		check(c.game.state.tokens==(3 if earned else 0) and not c.ads.busy(),"rewarded video gives +3 tokens only when completed, %s"%earned)
	c.queue_free();await process_frame
	print("AUTO ADS RESULT: %d passed, %d failed"%[passed,failed])
	quit(1 if failed else 0)
