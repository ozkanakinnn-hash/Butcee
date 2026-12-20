extends SceneTree
## Android back button / edge-swipe must never close the game silently.
const Scene=preload("res://scenes/counter.tscn")
const Store=preload("res://scripts/core/save_store.gd")
var passed:=0
var failed:=0
func check(ok:bool,label:String)->void:
	if ok:passed+=1;print("PASS: ",label)
	else:failed+=1;printerr("FAIL: ",label)
func frames(n:int=3)->void:
	for i in range(n):await process_frame
func quit_dialog(scene:Node)->ConfirmationDialog:
	for child in scene.get_children():
		if child is ConfirmationDialog and child.name.begins_with("QuitConfirm") and not child.is_queued_for_deletion():return child
	return null
func _initialize()->void:call_deferred("run")
func run()->void:
	check(ProjectSettings.get_setting("application/config/quit_on_go_back")==false and not is_quit_on_go_back(),"engine does not quit on Android back")
	var scene=Scene.instantiate()
	scene.store=Store.new("user://back-button-qa.json")
	for suffix in ["",".tmp",".bak",".bak.tmp"]:
		var path:=ProjectSettings.globalize_path(scene.store.path+suffix)
		if FileAccess.file_exists(path):DirAccess.remove_absolute(path)
	root.add_child(scene)
	scene.set_process(false)
	await frames()
	# Shop sub-screen -> home, without a quit prompt.
	scene.shop_tab="upgrades";scene.build();await frames()
	scene.propagate_notification(Node.NOTIFICATION_WM_GO_BACK_REQUEST);await frames()
	check(scene.shop_tab=="home" and quit_dialog(scene)==null,"back from a shop screen returns to the main menu")
	# Active day -> paused and saved, game keeps running.
	check(scene.game.start_day(),"day started")
	scene.paused=false;scene.build();await frames()
	scene.propagate_notification(Node.NOTIFICATION_WM_GO_BACK_REQUEST);await frames()
	check(scene.paused and scene.game.active() and quit_dialog(scene)==null,"back during service pauses instead of quitting")
	check(scene.store.load_state().get("phase","") in ["day","closing"],"paused day is saved")
	# Paused -> asks before quitting; a second back closes the prompt.
	scene.propagate_notification(Node.NOTIFICATION_WM_GO_BACK_REQUEST);await frames()
	var dialog:=quit_dialog(scene)
	check(dialog!=null and dialog.visible,"quit asks for confirmation")
	scene.propagate_notification(Node.NOTIFICATION_WM_GO_BACK_REQUEST);await frames()
	check(quit_dialog(scene)==null,"back again dismisses the confirmation")
	check(is_instance_valid(scene) and scene.is_inside_tree(),"game still running")
	scene.queue_free();await frames()
	for suffix in ["",".tmp",".bak",".bak.tmp",".stability.txt"]:
		var path:=ProjectSettings.globalize_path("user://back-button-qa.json"+suffix)
		if FileAccess.file_exists(path):DirAccess.remove_absolute(path)
	print("BACK BUTTON RESULT: ",passed," passed, ",failed," failed")
	quit(1 if failed else 0)
