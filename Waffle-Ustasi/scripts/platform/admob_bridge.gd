extends RefCounted
## Poing Studios Godot AdMob v5.1.0 API. Optional dependency; no native singleton,
## no requests. Debug mobile exports use ONLY Google's official demo units.
## Release exports use ONLY the owner's units from data/ads.json; while that
## file is empty (or still holds a demo unit) ads stay completely off.
const SRC := "res://addons/admob/gdscript/src/"
const ANDROID_REWARDED := "ca-app-pub-3940256099942544/5224354917"
const IOS_REWARDED := "ca-app-pub-3940256099942544/1712485313"
const DEMO := {
	"android":{"rewarded":ANDROID_REWARDED,"interstitial":"ca-app-pub-3940256099942544/1033173712","open":"ca-app-pub-3940256099942544/9257395921"},
	"ios":{"rewarded":IOS_REWARDED,"interstitial":"ca-app-pub-3940256099942544/4411468910","open":"ca-app-pub-3940256099942544/5575463023"},
}
const CONFIG := "res://data/ads.json"
const DEMO_PUBLISHER := "ca-app-pub-3940256099942544"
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
var refreshing := false
var queued: Callable
var consent_checked := false

static func read_config(platform: String, path: String=CONFIG) -> Dictionary:
	var parsed: Variant = JSON.parse_string(FileAccess.get_file_as_string(path)) if FileAccess.file_exists(path) else null
	if typeof(parsed)!=TYPE_DICTIONARY or typeof(parsed.get(platform))!=TYPE_DICTIONARY:
		return {}
	return parsed[platform]

static func valid_unit(unit: String) -> bool:
	var pattern := RegEx.create_from_string("^ca-app-pub-[0-9]{16}/[0-9]{8,12}$")
	return pattern.search(unit)!=null and not unit.begins_with(DEMO_PUBLISHER)

## Demo unit in every debug build, the owner's own unit in release, else "".
static func unit_for(kind: String, platform: String, debug: bool, config: Dictionary) -> String:
	if debug:
		return DEMO["android" if platform=="android" else "ios"][kind]
	var unit := str(config.get(kind,"")).strip_edges()
	return unit if valid_unit(unit) else ""

static func rewarded_unit(platform: String, debug: bool, config: Dictionary) -> String:
	return unit_for("rewarded",platform,debug,config)

var units := {}
func current_unit(kind: String="rewarded") -> String:
	if not units.has(kind):
		var platform := OS.get_name().to_lower()
		units[kind] = unit_for(kind,platform,OS.is_debug_build(),read_config(platform))
	return units[kind]

func available() -> bool:
	if suspended or not OS.get_name() in ["Android","iOS"] or current_unit().is_empty():
		return false
	for singleton in REQUIRED:
		if not Engine.has_singleton(singleton):
			return false
	return ResourceLoader.exists(SRC+"api/MobileAds.gd") and ResourceLoader.exists(SRC+"ump/api/UserMessagingPlatform.gd")

func _script(path: String) -> Script:
	return load(SRC+path) as Script

var only_prepare := false
func begin(id: int, notify: Callable, preparing: bool=false) -> void:
	only_prepare = preparing
	active = id
	callback = notify
	if not available():
		_fail(id,"unavailable")
		return
	if refreshing:
		# UMP callbacks are shared: let the launch refresh finish first.
		queued = func():
			if id==active:_request_consent(id)
		return
	_request_consent(id)

## Google asks for a consent-status update on every launch. No form and no ad
## request here; it only makes the privacy choices entry point available.
func refresh_consent(done: Callable) -> void:
	if not available() or refreshing or active!=-1:
		return
	refreshing = true
	ump = _script("ump/api/UserMessagingPlatform.gd")
	var finish := func(ok: bool):
		refreshing = false
		consent_checked = ok
		done.call()
		var next := queued
		queued = Callable()
		if next.is_valid():next.call()
	ump.consent_information.update(_script("ump/core/ConsentRequestParameters.gd").new(),func():finish.call(true),func(_err):finish.call(false))

## Consent and SDK start only; no ad is requested. Reports "prepared".
func prepare(id: int, notify: Callable) -> void:
	begin(id,notify,true)

## One automatic ad in the background. The caller keeps the returned loader alive.
func load_auto(kind: String, loaded: Callable, failed: Callable) -> RefCounted:
	var interstitial := kind=="interstitial"
	var cb: RefCounted = _script("api/listeners/%sAdLoadCallback.gd" % ("Interstitial" if interstitial else "AppOpen")).new()
	cb.on_ad_loaded = func(result):loaded.call(result)
	cb.on_ad_failed_to_load = func(err):
		detail = describe(err)
		failed.call()
	var auto_loader: RefCounted = _script("api/%sAdLoader.gd" % ("Interstitial" if interstitial else "AppOpen")).new()
	auto_loader.load(current_unit(kind),_ad_request(OS.get_name()),cb)
	return auto_loader

func _request_consent(id: int) -> void:
	ump = _script("ump/api/UserMessagingPlatform.gd")
	mobile = _script("api/MobileAds.gd")
	var params: RefCounted = _script("ump/core/ConsentRequestParameters.gd").new()
	# Request fresh consent state before advertising. Fail closed on any error.
	ump.consent_information.update(params,func(): _consent_updated(id),func(err): _fail(id,"consent_error",err))

func _consent_updated(id: int) -> void:
	if id != active:
		return
	consent_checked = true
	var consent = ump.consent_information
	# v5.1.0 exposes UMP consent status, not canRequestAds: allow only
	# NOT_REQUIRED (1) or OBTAINED (3), after successful update/form.
	if consent.get_consent_status() == 2 and consent.get_is_consent_form_available():
		ump.load_consent_form(func(loaded): _show_consent(id,loaded),func(err): _fail(id,"consent_error",err))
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
			_fail(id,"consent_error",err)
		else:
			_after_consent(id))

func _after_consent(id: int) -> void:
	if id != active:
		return
	var consent_status: int = ump.consent_information.get_consent_status()
	if not consent_status in [1,3]:
		_fail(id,"consent_required")
		return
	_start(id)

func _start(id: int) -> void:
	callback.call(id,"loading")
	if sdk_ready:
		_load_ad(id)
	else:
		var listener: RefCounted = _script("api/listeners/OnInitializationCompleteListener.gd").new()
		listener.on_initialization_complete = func(_result):
			sdk_ready = true
			_load_ad(id)
		# Cartoon game: request general-audience advertising only.
		var limits: RefCounted = _script("api/core/RequestConfiguration.gd").new()
		limits.max_ad_content_rating = "G"
		mobile.set_request_configuration(limits)
		mobile.initialize(listener)

## iPhone: the game never asks for tracking permission, so it requests only
## non-personalized ads. Android follows the player's consent choice.
func _ad_request(platform: String) -> RefCounted:
	var request: RefCounted = _script("api/core/AdRequest.gd").new()
	if platform=="iOS":request.extras = {"npa":"1"}
	return request

func _load_ad(id: int) -> void:
	if id != active:
		return
	if only_prepare:
		_fail(id,"prepared")
		return
	loader = _script("api/RewardedAdLoader.gd").new()
	var cb: RefCounted = _script("api/listeners/RewardedAdLoadCallback.gd").new()
	cb.on_ad_loaded = func(loaded): _show(id,loaded)
	cb.on_ad_failed_to_load = func(err): _fail(id,"no_fill",err)
	loader.load(current_unit(),_ad_request(OS.get_name()),cb)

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
	full.on_ad_failed_to_show_full_screen_content = func(err): _fail(id,"show_error",err)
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

## SDK reason of the last failure, for the diagnostic log only.
var detail := ""
static func describe(err: Variant) -> String:
	if not err is Object:return ""
	var code: Variant = err.get("error_code") if err.get("error_code")!=null else err.get("code")
	return ("%s: %s" % [code,err.get("message")]).left(200)

func _fail(id: int, message: String, err: Variant=null) -> void:
	if id != active:
		return
	detail = describe(err)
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

## The game is closing. The plugin keeps our callbacks in static variables; the
## engine would free them after this script is gone and crash (iPhone/iPad 1.1.1:
## swiping the game away in the app switcher). Let go of them while it is safe.
func shutdown() -> void:
	cancel(active)
	refreshing = false
	queued = Callable()
	if ump != null:
		ump.consent_information._on_consent_info_updated_success_callback = Callable()
		ump.consent_information._on_consent_info_updated_failure_callback = Callable()
		ump._on_consent_form_load_success_listener_callback = Callable()
		ump._on_consent_form_load_failure_listener_callback = Callable()
		ump._on_privacy_options_form_dismissed_callback = Callable()
		ump.active_consent_form = null
	if mobile != null:
		mobile._current_on_initialization_complete_listener = null

func privacy_required() -> bool:
	return ump != null and consent_checked and ump.consent_information.get_privacy_options_requirement_status() == 2

func open_privacy(done: Callable) -> void:
	if not privacy_required():
		done.call()
		return
	ump.show_privacy_options_form(func(_err): done.call())
