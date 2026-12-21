extends SceneTree
## Actual rendering, menu inputs, closing and persisted state; no player save.
const Scene=preload("res://scenes/counter.tscn")
const Model=preload("res://scripts/core/game_state.gd")
const Store=preload("res://scripts/core/save_store.gd")
var scene:Control
var failures:=0
var checks:=0
var cycle:=0
func _initialize()->void:call_deferred("run")
func check(ok:bool,title:String)->void:
	checks+=1
	if not ok:failures+=1
	print("CHECK ",ok," day cycle=",cycle," ",title)
func frames(n:int=3)->void:
	for i in range(n):await process_frame
func find_button(node:Node,title:String)->Button:
	if node is Button and (node.text.begins_with(title) or node.text.begins_with("▶  "+title)):return node
	for child in node.get_children():
		var found:=find_button(child,title)
		if found!=null:return found
	return null
func find_scroll(node:Node)->ScrollContainer:
	if node is ScrollContainer:return node
	for child in node.get_children():
		var found:=find_scroll(child)
		if found!=null:return found
	return null
func click(title:String)->void:
	var button:=find_button(scene.root,title)
	if button==null or button.disabled:
		check(false,"missing enabled button "+title)
		return
	var p:=button.get_global_rect().get_center()
	for pressed in [true,false]:
		var event:=InputEventMouseButton.new()
		event.button_index=MOUSE_BUTTON_LEFT
		event.pressed=pressed
		event.position=p
		event.global_position=p
		root.push_input(event,true)
		await frames(1)
	await frames(3)
func swipe_scroll()->void:
	var scroll:=find_scroll(scene.root)
	check(is_instance_valid(scroll),"scroll exists")
	if not is_instance_valid(scroll):return
	var max_scroll:=scroll.get_v_scroll_bar().max_value-scroll.get_v_scroll_bar().page
	var p:=scroll.get_global_rect().get_center()
	if scroll.has_method("_emit_tap"):
		var down:=InputEventScreenTouch.new()
		down.index=4;down.position=p;down.pressed=true
		scroll._input(down)
		var motion:=InputEventScreenDrag.new()
		motion.index=4;motion.position=p-Vector2(0,250);motion.relative=Vector2(0,-250)
		scroll._input(motion)
		var up:=InputEventScreenTouch.new()
		up.index=4;up.position=motion.position;up.pressed=false
		scroll._input(up)
	else:scroll.scroll_vertical=roundi(max_scroll)
	await frames(2)
	check(scroll.scroll_vertical>=0 and scroll.scroll_vertical<=maxf(0,max_scroll)+1,"scroll remains in bounds")
	await click("▲")
	await click("▼")
func run()->void:
	root.size=Vector2i(768,432)
	scene=Scene.instantiate()
	scene.store=Store.new("user://menu-stability-qa.json")
	for suffix in ["",".tmp",".bak",".bak.tmp"]:
		var path:=ProjectSettings.globalize_path(scene.store.path+suffix)
		if FileAccess.file_exists(path):DirAccess.remove_absolute(path)
	root.add_child(scene)
	scene.set_process(false)
	var game=scene.game
	game.state.language="tr"
	DirAccess.make_dir_recursive_absolute("user://shares")
	var baseline_nodes:=0.0
	var baseline_resources:=0.0
	for i in range(16):
		cycle=i+1
		if i==8:
			game.state.day=100
			game.state.gold=9999999
			for upgrade in game.catalog.upgrades:game.buy(upgrade.id,"gold")
			root.size=Vector2i(900,405)
		if i==12:
			game.state.engagement.sound=false
			game.state.engagement.music=false
			scene.sound_bank.apply_preferences(game.state.engagement)
			root.size=Vector2i(768,576)
		check(game.start_day(),"production start_day")
		scene.paused=false
		scene.shop_tab="upgrades"
		scene.build()
		await frames(4)
		if i in [0,8,12]:
			scene._notification(Node.NOTIFICATION_APPLICATION_PAUSED)
			await frames(4)
			check(scene.paused and not scene.foreground,"background pauses and saves")
			scene._notification(Node.NOTIFICATION_APPLICATION_RESUMED)
			await frames(3)
			check(scene.foreground and scene.paused,"foreground restores paused state")
			await click("Mutfağa dön")
			check(not scene.paused and is_instance_valid(scene.playfield),"resumed active kitchen")
		game.state.phase="closing"
		game.state.time=0.0
		game.state.closing=0.05
		scene._process(0.05)
		await frames(5)
		check(game.state.phase=="summary" and not is_instance_valid(scene.playfield),"closed day and retired kitchen")
		check(scene.store.load_state().get("phase","")=="summary","saved closing state")
		await swipe_scroll()
		if i in [0,8]:
			var images_before:=DirAccess.get_files_at("user://shares").size()
			await click("Skor kartı")
			await frames(10)
			check(not scene.exporting_share and DirAccess.get_files_at("user://shares").size()>images_before,"score PNG export completed")
			check(scene.diagnostic_trace.report().contains("poster_complete:score"),"score stage diagnostic recorded")
			for child in scene.get_children():
				if child is AcceptDialog:
					child.hide()
					child.queue_free()
			await frames(4)
		await click("Ödüller ve görevler")
		check(scene.summary_rewards,"reward screen opened")
		await swipe_scroll()
		await click("Gün sonuna dön")
		check(not scene.summary_rewards,"summary reopened")
		await frames(5)
		var n:=Performance.get_monitor(Performance.OBJECT_NODE_COUNT)
		var r:=Performance.get_monitor(Performance.OBJECT_RESOURCE_COUNT)
		if i in [3,11]:
			baseline_nodes=n;baseline_resources=r
		if i in [7,15]:
			check(n<=baseline_nodes+15 and r<=baseline_resources+30,"bounded live nodes/resources on repeated menus")
		print("MEMORY cycle=",cycle," nodes=",n," resources=",r," static=",Performance.get_monitor(Performance.MEMORY_STATIC))
		var prev:int=game.state.day
		await click("Yeni gün")
		check(game.state.phase=="shop" and game.state.day==prev+1,"next day exactly once")
		var old:=find_button(scene.root,"Ayarlar")
		await click("Ayarlar")
		check(scene.shop_tab=="settings","settings opened")
		if is_instance_valid(old):old.pressed.emit()
		await frames(2)
		await click("Geliştirmeler")
		check(scene.shop_tab=="upgrades","upgrade list returned")
		await frames(3)
		if failures>8:break
	scene.sound_bank.shutdown()
	var drain_until:=Time.get_ticks_msec()+600
	while Time.get_ticks_msec()<drain_until:await process_frame
	scene.queue_free()
	await frames(8)
	print("RESULT checks=",checks," failures=",failures)
	quit(1 if failures else 0)
