extends SceneTree
## Optional installation validation, never calls Google or initializes mobile ads.
const ROOT:="res://addons/admob/"
const Bridge=preload("res://scripts/platform/admob_bridge.gd")
var passed:=0
var failed:=0
func check(ok:bool,title:String) -> void:
	if ok:passed+=1;print("PASS: ",title)
	else:failed+=1;printerr("FAIL: ",title)
func _initialize() -> void:
	if not FileAccess.file_exists(ROOT+"plugin.cfg"):
		print("ADMOB PACKAGE: SKIP (run tools/install_admob.py --native)");quit(0);return
	var cfg:=ConfigFile.new()
	check(cfg.load(ROOT+"plugin.cfg")==OK and cfg.get_value("plugin","version","")=="5.1.0","pinned plugin 5.1.0")
	var methods:Dictionary={
		"api/MobileAds.gd":["initialize"],
		"api/RewardedAdLoader.gd":["load"],
		"api/RewardedAd.gd":["show","destroy"],
		"ump/api/UserMessagingPlatform.gd":["load_consent_form","show_privacy_options_form"],
		"ump/api/ConsentInformation.gd":["update","get_consent_status","get_is_consent_form_available","get_privacy_options_requirement_status"]
	}
	for file in methods:
		var script:=load(ROOT+"gdscript/src/"+file) as Script
		var names:Array=[] if script==null else script.get_script_method_list().map(func(m):return m.name)
		for method in methods[file]:
			check(method in names,file+"::"+method)
	for file in ["api/listeners/RewardedAdLoadCallback.gd","api/listeners/OnUserEarnedRewardListener.gd","api/listeners/OnInitializationCompleteListener.gd","api/core/AdRequest.gd","ump/core/ConsentRequestParameters.gd"]:
		check(load(ROOT+"gdscript/src/"+file) is Script,"real SDK script "+file)
	# Native artifacts are not executable here; only presence/version/content length is checked.
	var native_files:=[
		"android/bin/ads/libs/poing-godot-admob-ads-debug.aar",
		"android/bin/ads/libs/poing-godot-admob-core-debug.aar",
		"ios/bin/ads/libs/poing-godot-admob-ads.debug.xcframework/ios-arm64/libpoing-godot-admob-ads.arm64-ios.release_debug.a"
	]
	for file in native_files:
		# Only the platforms installed on this machine can be checked.
		if not DirAccess.dir_exists_absolute(ProjectSettings.globalize_path(ROOT+file.get_slice("/",0)+"/bin")):continue
		var f:=FileAccess.open(ROOT+file,FileAccess.READ)
		check(f!=null and f.get_length()>1000,"local native package "+file)
	check(not Bridge.new().available(),"desktop never requests real ads even with plugin installed")
	print("ADMOB PACKAGE RESULT: ",passed," passed, ",failed," failed")
	quit(0 if failed==0 else 1)
