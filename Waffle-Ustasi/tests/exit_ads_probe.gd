extends SceneTree
## Child process of test_exit_ads.gd: consent callbacks are registered, then the engine quits.
## "-- leak" skips the release step and reproduces the iPhone/iPad crash of version 1.1.1.
class Probe extends "res://scripts/platform/admob_bridge.gd":
	func available() -> bool:return true
## Stands in for the native iOS library, which answers a moment later.
class FakeConsent extends Object:
	signal on_consent_info_updated_success
	signal on_consent_info_updated_failure(error)
	func update(_params:Dictionary)->void:_answer.call_deferred()
	func _answer()->void:on_consent_info_updated_success.emit()
	func get_consent_status()->int:return 1
	func get_privacy_options_requirement_status()->int:return 1
var holder:Node
class Holder extends Node:
	var bridge:=Probe.new()
	var leak:=false
	func _ready()->void:
		bridge.refresh_consent(func():print("PROBE refreshed"))
	func _exit_tree()->void:
		if not leak:bridge.shutdown()
func _initialize()->void:
	Engine.register_singleton("PoingGodotAdMobConsentInformation",FakeConsent.new())
	holder=Holder.new()
	holder.leak="leak" in OS.get_cmdline_user_args()
	root.add_child(holder)
	create_timer(0.8).timeout.connect(func():print("PROBE quit");quit())
