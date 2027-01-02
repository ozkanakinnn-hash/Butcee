extends RefCounted
## One request at a time. The mock is a desktop developer-only test path.
const Bridge = preload("res://scripts/platform/admob_bridge.gd")
const COOLDOWN_MS := 45000
const LOAD_TIMEOUT_MS := 30000
const FULLSCREEN_TIMEOUT_MS := 180000
const RETURN_GRACE_MS := 15000
signal finished(receipt: String, completed: bool)
signal changed
var pending := ""
var serial := 0
var phase := "idle"
var last_error := ""
var next_request_ms := 0
var deadline_ms := 0
var earned := false
var foreground := true
var privacy_serial := 0
var bridge := Bridge.new()
## End of the latest full-screen ad of any kind, for the gap before automatic ones.
var last_full_ms := -1
var mock_enabled := OS.is_debug_build() and ((OS.has_feature("waffle_qa") and OS.has_feature("waffle_qa_mock")) or (not OS.has_feature("mobile") and "--waffle-mock-ads" in OS.get_cmdline_user_args()))

## A store build without an ad unit shows no ad buttons at all.
var offered := OS.is_debug_build() or not OS.has_feature("mobile") or not bridge.current_unit().is_empty()

func available() -> bool:
	return mock_enabled or bridge.available()

func busy() -> bool:
	return not pending.is_empty() or phase in ["privacy","auto","auto_form"]

func can_request() -> bool:
	return foreground and available() and not busy() and phase!="prepare" and Time.get_ticks_msec() >= next_request_ms

func cooldown_seconds() -> int:
	return maxi(0,ceili(float(next_request_ms-Time.get_ticks_msec())/1000.0))

func _begin(prefix: String) -> void:
	serial += 1
	pending = "%s-%s-%s-%s" % [prefix, Time.get_unix_time_from_system(),Time.get_ticks_usec(),serial]
	earned = false
	last_error = ""
	phase = "loading"
	deadline_ms = Time.get_ticks_msec()+LOAD_TIMEOUT_MS

func request() -> bool:
	if not can_request():
		return false
	if mock_enabled:
		return request_test()
	_begin("admob")
	changed.emit()
	bridge.begin(serial,_native_event)
	return true

## Consent + SDK start for automatic ads. Only a consent form blocks the game.
func prepare() -> bool:
	if mock_enabled or phase!="idle" or busy() or not foreground:return false
	serial += 1
	phase = "prepare"
	deadline_ms = Time.get_ticks_msec()+LOAD_TIMEOUT_MS
	bridge.prepare(serial,_prepare_event)
	return true

func _prepare_event(request_id: int, event: String) -> void:
	if request_id!=serial or not phase in ["prepare","auto_form"]:return
	match event:
		"form":
			phase = "auto_form"
			deadline_ms = Time.get_ticks_msec()+FULLSCREEN_TIMEOUT_MS
			changed.emit()
		"loading":
			# Form closed; the SDK starts without blocking the menu.
			var had_form := phase=="auto_form"
			phase = "prepare"
			deadline_ms = Time.get_ticks_msec()+LOAD_TIMEOUT_MS
			if had_form:changed.emit()
		_:
			phase = "idle"
			deadline_ms = 0
			if event!="prepared":last_error = event
			changed.emit()

func set_auto(on: bool) -> void:
	phase = "auto" if on else "idle"
	deadline_ms = Time.get_ticks_msec()+FULLSCREEN_TIMEOUT_MS+RETURN_GRACE_MS if on else 0
	changed.emit()

func request_test() -> bool:
	# Direct use is only for debug desktop tests; never a mobile/release reward path.
	if not OS.is_debug_build() or (OS.has_feature("mobile") and not mock_enabled) or busy() or not foreground:
		return false
	_begin("mock")
	phase = "showing"
	changed.emit()
	return true

func finish_test(completed: bool) -> void:
	if not pending.begins_with("mock-") or phase != "showing":
		return
	_settle(completed)

func _native_event(request_id: int, event: String) -> void:
	if request_id != serial or pending.is_empty() or pending.begins_with("mock-"):
		return
	match event:
		"form":
			if phase!="loading":return
			phase = "consent"
			deadline_ms = Time.get_ticks_msec()+FULLSCREEN_TIMEOUT_MS
		"loading":
			if not phase in ["loading","consent"]:return
			phase = "loading"
			deadline_ms = Time.get_ticks_msec()+LOAD_TIMEOUT_MS
		"presenting":
			if phase!="loading":return
			phase="presenting"
			deadline_ms=Time.get_ticks_msec()+LOAD_TIMEOUT_MS
		"showing":
			if not phase in ["loading","presenting"]:return
			phase = "showing"
			deadline_ms = Time.get_ticks_msec()+FULLSCREEN_TIMEOUT_MS
		"earned":
			if phase == "showing":earned = true
			else:return
		"dismissed":
			_settle(phase=="showing" and earned)
			return
		_:
			last_error = event
			_settle(false)
			return
	changed.emit()

func _settle(completed: bool) -> void:
	if pending.is_empty():
		return
	var receipt := pending
	if phase=="showing":last_full_ms = Time.get_ticks_msec()
	pending = ""
	phase = "idle"
	deadline_ms = 0
	earned = false
	next_request_ms = Time.get_ticks_msec()+COOLDOWN_MS
	finished.emit(receipt,completed)
	changed.emit()

func set_foreground(value: bool) -> void:
	if foreground==value:return
	foreground=value
	bridge.foreground=value
	# Native full-screen UI can send focus-out. Never time out a video
	# behind it; allow callbacks to drain when the player returns.
	if foreground and busy():
		deadline_ms=maxi(deadline_ms,Time.get_ticks_msec()+RETURN_GRACE_MS)

func poll() -> void:
	if phase=="auto" or not foreground or (not busy() and phase!="prepare") or Time.get_ticks_msec()<deadline_ms:return
	if pending.begins_with("mock-"):return
	if phase in ["prepare","auto_form"]:
		bridge.timeout(serial)
		serial += 1
		phase = "idle"
		deadline_ms = 0
		changed.emit()
		return
	last_error="timeout"
	if phase=="privacy":
		privacy_serial+=1
		bridge.suspended=true
		phase="idle"
		deadline_ms=0
		changed.emit()
		return
	bridge.timeout(serial)
	_settle(false)

func privacy_available() -> bool:
	return bridge.available() and bridge.privacy_required()

func refresh_consent() -> void:
	if not mock_enabled:bridge.refresh_consent(func():changed.emit())

func open_privacy() -> void:
	if not foreground or busy() or not privacy_available():
		return
	privacy_serial+=1
	var id:=privacy_serial
	phase = "privacy"
	deadline_ms=Time.get_ticks_msec()+FULLSCREEN_TIMEOUT_MS
	changed.emit()
	bridge.open_privacy(_privacy_done.bind(id))

func _privacy_done(id:int)->void:
	if id!=privacy_serial or phase!="privacy":return
	phase="idle"
	deadline_ms=0
	changed.emit()

func shutdown()->void:
	# Invalidate any outstanding callbacks without granting a reward.
	bridge.cancel(serial)
	bridge.shutdown()
	pending=""
	earned=false
	phase="idle"
	deadline_ms=0
	serial+=1
	privacy_serial+=1
