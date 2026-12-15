extends RefCounted
## One request at a time. The mock is a desktop developer-only test path.
const Bridge = preload("res://scripts/platform/admob_bridge.gd")
const COOLDOWN_MS := 45000
const LOAD_TIMEOUT_MS := 30000
signal finished(receipt: String, completed: bool)
signal changed
var pending := ""
var serial := 0
var phase := "idle"
var last_error := ""
var next_request_ms := 0
var deadline_ms := 0
var earned := false
var bridge := Bridge.new()
var mock_enabled := OS.is_debug_build() and not OS.has_feature("mobile") and "--waffle-mock-ads" in OS.get_cmdline_user_args()

func available() -> bool:
	return mock_enabled or bridge.available()

func busy() -> bool:
	return not pending.is_empty() or phase == "privacy"

func can_request() -> bool:
	return available() and not busy() and Time.get_ticks_msec() >= next_request_ms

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
	_begin("admob-test")
	changed.emit()
	bridge.begin(serial,_native_event)
	return true

func request_test() -> bool:
	# Direct use is only for debug desktop tests; never a mobile/release reward path.
	if not OS.is_debug_build() or OS.has_feature("mobile") or busy():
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
		"loading":
			if not phase in ["loading","consent"]:return
			phase = "loading"
			deadline_ms = Time.get_ticks_msec()+LOAD_TIMEOUT_MS
		"showing":
			if phase!="loading":return
			phase = "showing"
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
	pending = ""
	phase = "idle"
	deadline_ms = 0
	earned = false
	next_request_ms = Time.get_ticks_msec()+COOLDOWN_MS
	finished.emit(receipt,completed)
	changed.emit()

func poll() -> void:
	if phase == "loading" and Time.get_ticks_msec() >= deadline_ms:
		bridge.timeout(serial)
		last_error = "timeout"
		_settle(false)

func privacy_available() -> bool:
	return bridge.available() and bridge.privacy_required()

func open_privacy() -> void:
	if busy() or not privacy_available():
		return
	phase = "privacy"
	changed.emit()
	bridge.open_privacy(func(): phase = "idle"; changed.emit())
