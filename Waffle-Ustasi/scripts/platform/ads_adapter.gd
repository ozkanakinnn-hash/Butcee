extends RefCounted
## Prototype only: no SDK, tracking, network, or live ad. UI labels mock explicitly.
signal finished(receipt: String, completed: bool)
var pending := ""
var serial := 0

func request_test() -> bool:
	if not pending.is_empty():
		return false
	serial += 1
	pending = "mock-%s-%s-%s" % [Time.get_unix_time_from_system(),Time.get_ticks_usec(),serial]
	return true

func finish_test(completed: bool) -> void:
	if pending.is_empty():
		return
	var receipt := pending
	pending = ""
	finished.emit(receipt,completed)
