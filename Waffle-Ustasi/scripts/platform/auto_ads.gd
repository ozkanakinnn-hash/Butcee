extends RefCounted
## Full-screen ads the player did not ask for: after every third finished day
## ("interstitial") and when coming back from the background ("open").
## They share the adapter's phase, so the game, sounds and buttons wait exactly
## as they do for a rewarded video. Nothing here can grant a reward.
const DAYS := 3
const GAP_MS := 60000
const AWAY_SECONDS := 5.0
const LIFE_SECONDS := 3300.0
const RETRY_MS := 60000
const SHOW_TIMEOUT_MS := 180000
const LOAD_TIMEOUT_MS := 45000
const KINDS := ["interstitial","open"]
var ads: RefCounted
var slots := {}
var showing := ""
var serial := 0
var deadline_ms := 0
var prepare_after_ms := 0
var done: Callable
var log_line := Callable()

func _init(adapter: RefCounted) -> void:
	ads = adapter
	for kind in KINDS:slots[kind] = _empty()

func _empty(retry_ms: int=0) -> Dictionary:
	return {"ad":null,"loader":null,"loaded_at":0.0,"retry_ms":retry_ms,"load_deadline":0}

## Also clears the loader: its callbacks refer back to the slot.
func _drop(kind: String, retry_ms: int=0) -> void:
	if slots[kind].ad!=null:slots[kind].ad.destroy()
	slots[kind].ad = null
	slots[kind].loader = null
	slots[kind] = _empty(retry_ms)

static func day_due(finished_day: int) -> bool:
	return finished_day>0 and finished_day%DAYS==0

func enabled(kind: String="") -> bool:
	if not ads.bridge.available():return false
	if kind.is_empty():return KINDS.any(func(k):return not ads.bridge.current_unit(k).is_empty())
	return not ads.bridge.current_unit(kind).is_empty()

func ready(kind: String) -> bool:
	var slot: Dictionary = slots[kind]
	return slot.ad!=null and not _expired(slot) and showing.is_empty() and not ads.busy() and ads.foreground \
		and (ads.last_full_ms<0 or Time.get_ticks_msec()-ads.last_full_ms>=GAP_MS)

func _expired(slot: Dictionary) -> bool:
	return Time.get_unix_time_from_system()-float(slot.loaded_at)>LIFE_SECONDS

## Called about four times a second. Consent may need a form, so the first
## preparation happens only on a menu screen, never while customers wait.
func tick(menu_screen: bool) -> void:
	if not ads.foreground:return
	var now := Time.get_ticks_msec()
	if not showing.is_empty():
		if now>=deadline_ms:_finish(serial,"timeout")
		return
	if ads.busy() or not enabled():return
	if not ads.bridge.sdk_ready:
		if menu_screen and now>=prepare_after_ms and ads.prepare():prepare_after_ms = now+RETRY_MS
		return
	for kind in KINDS:
		var slot: Dictionary = slots[kind]
		if slot.ad!=null and _expired(slot):_drop(kind)
		elif slot.loader!=null and now>=int(slot.load_deadline):_drop(kind,now+RETRY_MS)
		elif slot.ad==null and slot.loader==null and now>=int(slot.retry_ms) and enabled(kind):_load(kind)

func _load(kind: String) -> void:
	var slot := _empty()
	slot.load_deadline = Time.get_ticks_msec()+LOAD_TIMEOUT_MS
	slots[kind] = slot
	slot.loader = ads.bridge.load_auto(kind,
		func(loaded):
			if not is_same(slots[kind],slot) or slot.ad!=null:
				loaded.destroy()
				return
			accept(kind,loaded),
		func():
			_log(kind+" failed "+ads.bridge.detail)
			if is_same(slots[kind],slot):_drop(kind,Time.get_ticks_msec()+RETRY_MS))

func accept(kind: String, loaded: RefCounted) -> void:
	slots[kind].loader = null
	slots[kind].ad = loaded
	slots[kind].loaded_at = Time.get_unix_time_from_system()
	_log(kind+" loaded")

func show(kind: String, after: Callable=Callable()) -> bool:
	if not ready(kind):return false
	serial += 1
	var id := serial
	showing = kind
	done = after
	deadline_ms = Time.get_ticks_msec()+SHOW_TIMEOUT_MS
	var ad: RefCounted = slots[kind].ad
	var full = ad.full_screen_content_callback
	full.on_ad_showed_full_screen_content = func():_log(kind+" showing")
	full.on_ad_dismissed_full_screen_content = func():_finish(id,"dismissed")
	full.on_ad_failed_to_show_full_screen_content = func(_err):_finish(id,"show_error")
	ads.set_auto(true)
	ad.show()
	return true

func _finish(id: int, result: String) -> void:
	if id!=serial or showing.is_empty():return
	var kind := showing
	showing = ""
	_log(kind+" "+result)
	_drop(kind,Time.get_ticks_msec()+1000)
	ads.last_full_ms = Time.get_ticks_msec()
	ads.set_auto(false)
	var after := done
	done = Callable()
	if after.is_valid():after.call()

func shutdown() -> void:
	serial += 1
	showing = ""
	done = Callable()
	for kind in KINDS:_drop(kind)

func _log(line: String) -> void:
	if log_line.is_valid():log_line.call("ad "+line)
