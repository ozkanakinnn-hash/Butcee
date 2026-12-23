extends SceneTree
## Release advertising uses only the owner's units; debug uses only demo units.
const Bridge=preload("res://scripts/platform/admob_bridge.gd")
const Counter=preload("res://scenes/counter.tscn")
var passed:=0
var failed:=0
func _initialize()->void:call_deferred("run")
func check(ok:bool,title:String)->void:
	if ok:passed+=1
	else:failed+=1;printerr("FAIL: ",title)
func run()->void:
	var mine:={"rewarded":"ca-app-pub-1234567890123456/1234567890"}
	check(Bridge.rewarded_unit("android",true,mine)==Bridge.ANDROID_REWARDED,"debug Android always demo")
	check(Bridge.rewarded_unit("ios",true,mine)==Bridge.IOS_REWARDED,"debug iOS always demo")
	check(Bridge.rewarded_unit("android",false,mine)==mine.rewarded,"release uses owner unit")
	check(Bridge.rewarded_unit("android",false,{})=="","release without a unit stays off")
	check(Bridge.rewarded_unit("android",false,{"rewarded":Bridge.ANDROID_REWARDED})=="","demo unit never ships")
	check(Bridge.rewarded_unit("ios",false,{"rewarded":"ca-app-pub-1234567890123456~1234567890"})=="","app id pasted as unit rejected")
	for platform in ["android","ios"]:
		var config:=Bridge.read_config(platform)
		check(config.has("app_id") and config.has("rewarded"),platform+" config fields present")
		check(str(config.get("rewarded","")).is_empty() or Bridge.valid_unit(str(config.rewarded)),platform+" unit empty or valid")
	check(Bridge.read_config("android","res://data/none.json").is_empty(),"missing file is safe")
	if ResourceLoader.exists(Bridge.SRC+"api/core/AdRequest.gd"):
		check(Bridge.new()._ad_request("iOS").extras.get("npa")=="1","iPhone asks for non-personalized ads only")
		check(Bridge.new()._ad_request("Android").extras.is_empty(),"Android follows the consent choice")
	check(not Bridge.new().available(),"no native plugin: unavailable")
	var c:=Counter.instantiate()
	c.store=preload("res://scripts/core/save_store.gd").new("user://release-ads-"+str(Time.get_ticks_usec())+".json")
	root.add_child(c);c.set_process(false)
	c.shop_tab="settings";c.build();await process_frame
	var texts:Array=[]
	for node in c.root.find_children("*","Button",true,false):texts.append(node.text)
	check("Gizlilik politikası" in texts,"privacy policy reachable in settings")
	check(not texts.any(func(t):return "kupon" in t.to_lower() or "WAFFLE-TEST" in t),"no QA coupon without QA feature")
	c.ads.offered=false
	for tab in ["home","upgrades","rewards","settings"]:
		c.shop_tab=tab;c.build();await process_frame
		check(not is_instance_valid(c.ad_button) and not c.root.find_children("*","Button",true,false).any(func(b):return b.name=="Object_ad" or "eklam" in b.text),"no ad button without a unit: "+tab)
	c.queue_free();await process_frame
	print("RELEASE ADS RESULT: %d passed, %d failed"%[passed,failed])
	quit(1 if failed else 0)
