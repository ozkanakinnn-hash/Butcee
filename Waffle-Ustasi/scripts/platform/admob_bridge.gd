extends RefCounted
## Poing Studios Godot AdMob v5.1.0 API. Optional dependency; no native singleton,
## no requests. Debug mobile exports use ONLY Google's official demo units.
const SRC := "res://addons/admob/gdscript/src/"
const ANDROID_REWARDED := "ca-app-pub-3940256099942544/5224354917"
const IOS_REWARDED := "ca-app-pub-3940256099942544/1712485313"
const REQUIRED := ["PoingGodotAdMob","PoingGodotAdMobRewardedAd","PoingGodotAdMobConsentInformation","PoingGodotAdMobUserMessagingPlatform"]
var active := -1
var suspended := false
var foreground := true
var callback: Callable
var sdk_ready := false
var loader: RefCounted
var ad: RefCounted
var form: RefCounted
var ump: Script
var mobile: Script

func available() -> bool:
	if suspended or not OS.is_debug_build() or not OS.get_name() in ["Android","iOS"]:
		return false
	for singleton in REQUIRED:
		if not Engine.has_singleton(singleton):
			return false
	return ResourceLoader.exists(SRC+"api/MobileAds.gd") and ResourceLoader.exists(SRC+"ump/api/UserMessagingPlatform.gd")

func _script(path: String) -> Script:
	return load(SRC+path) as Script

func begin(id: int, notify: Callable) -> void:
	active = id
	callback = notify
	if not available():
		_fail(id,"unavailable")
		return
	ump = _script("ump/api/UserMessagingPlatform.gd")
	mobile = _script("api/MobileAds.gd")
	var params: RefCounted = _script("ump/core/ConsentRequestParameters.gd").new()
	# Request fresh consent state before advertising. Fail closed on any error.
	ump.consent_information.update(params,func(): _consent_updated(id),func(_err): _fail(id,"consent_error"))

func _consent_updated(id: int) -> void:
	if id != active:
		return
	var consent = ump.consent_information
	# v5.1.0 exposes UMP consent status, not canRequestAds: allow only
	# NOT_REQUIRED (1) or OBTAINED (3), after successful update/form.
	if consent.get_consent_status() == 2 and consent.get_is_consent_form_available():
		ump.load_consent_form(func(loaded): _show_consent(id,loaded),func(_err): _fail(id,"consent_error"))
	else:
		_after_consent(id)

func _show_consent(id: int, loaded: RefCounted) -> void:
	if id != active:
		return
	form = loaded
	callback.call(id,"form")
	form.show(func(err):
		form = null
		if err != null:
			_fail(id,"consent_error")
		else:
			_after_consent(id))

func _after_consent(id: int) -> void:
	if id != active:
		return
	var consent_status: int = ump.consent_information.get_consent_status()
	if not consent_status in [1,3]:
		_fail(id,"consent_required")
		return
	callback.call(id,"loading")
	if sdk_ready:
		_load_ad(id)
	else:
		var listener: RefCounted = _script("api/listeners/OnInitializationCompleteListener.gd").new()
		listener.on_initialization_complete = func(_result):
			sdk_ready = true
			_load_ad(id)
		mobile.initialize(listener)

func _load_ad(id: int) -> void:
	if id != active:
		return
	loader = _script("api/RewardedAdLoader.gd").new()
	var cb: RefCounted = _script("api/listeners/RewardedAdLoadCallback.gd").new()
	cb.on_ad_loaded = func(loaded): _show(id,loaded)
	cb.on_ad_failed_to_load = func(_err): _fail(id,"no_fill")
	var unit := ANDROID_REWARDED if OS.get_name()=="Android" else IOS_REWARDED
	loader.load(unit,_script("api/core/AdRequest.gd").new(),cb)

func _show(id: int, loaded: RefCounted) -> void:
	if id != active:
		loaded.destroy()
		return
	if not foreground:
		loaded.destroy()
		_fail(id,"background")
		return
	ad = loaded
	var full = ad.full_screen_content_callback
	full.on_ad_failed_to_show_full_screen_content = func(_err): _fail(id,"show_error")
	full.on_ad_dismissed_full_screen_content = func(): _dismiss(id)
	full.on_ad_showed_full_screen_content = func():
		if id == active:callback.call(id,"showing")
	var reward: RefCounted = _script("api/listeners/OnUserEarnedRewardListener.gd").new()
	reward.on_user_earned_reward = func(_item):
		if id == active:
			callback.call(id,"earned")
	callback.call(id,"presenting")
	ad.show(reward)

func _dismiss(id: int) -> void:
	if id != active:
		return
	var notify := callback
	cancel(id)
	notify.call(id,"dismissed")

func _fail(id: int, message: String) -> void:
	if id != active:
		return
	var notify := callback
	cancel(id)
	notify.call(id,message)

func timeout(id: int) -> void:
	# The plugin has shared UMP/initialization callbacks. Avoid reusing them
	# while a timed-out native operation may still be outstanding.
	suspended = true
	cancel(id)

func cancel(id: int) -> void:
	if id != active:
		return
	active = -1
	callback = Callable()
	if is_instance_valid(ad):
		ad.destroy()
	ad = null
	loader = null
	form = null

func privacy_required() -> bool:
	return ump != null and ump.consent_information.get_privacy_options_requirement_status() == 2

func open_privacy(done: Callable) -> void:
	if not privacy_required():
		done.call()
		return
	ump.show_privacy_options_form(func(_err): done.call())
