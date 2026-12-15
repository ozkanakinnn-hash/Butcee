extends SceneTree
const Counter = preload("res://scenes/counter.tscn")
var failed := 0
func _initialize() -> void:
	call_deferred("run")
func run() -> void:
	var counter := Counter.instantiate()
	root.add_child(counter)
	counter.game.state=counter.game.fresh()
	counter.corrupt_save=false
	counter.game.state.language="tr"
	for ratio in [Vector2i(1920,1080),Vector2i(2160,1080),Vector2i(1440,1080)]:
		root.size=ratio
		counter.game.state=counter.game.fresh()
		counter.build()
		await process_frame
		await process_frame
		check_bounds(counter,"shop "+str(ratio))
		counter.game.state.phase="summary"
		counter.build()
		await process_frame
		await process_frame
		check_bounds(counter,"summary "+str(ratio))
		counter.game.state.phase="shop"
		counter.game.start_day()
		counter.build()
		await process_frame
		await process_frame
		check_bounds(counter,"counter "+str(ratio))
		counter.game.state.phase="shop"
		counter.game.state.day=21
		counter.game.state.gold=99999
		for id in ["kiwi","fast_cook","second_iron","second_plate","white_choc","blueberry","auto_batter","auto_cook","auto_fruit"]:
			counter.game.buy(id,"gold")
		counter.game.start_day()
		counter.build()
		await process_frame
		await process_frame
		check_bounds(counter,"expanded counter "+str(ratio))
	# Explicit mock enables opt-in button; closing the dialog leaves the wallet alone.
	counter.game.state=counter.game.fresh()
	counter.ads.mock_enabled=true
	counter.build()
	await process_frame
	if counter.ad_button.disabled:
		failed+=1
	counter._request_ad()
	if not counter.ads.busy(): failed+=1
	counter.ads.finish_test(false)
	if counter.ads.busy() or counter.game.state.tokens!=0: failed+=1
	counter.queue_free()
	await process_frame
	print("UI RESULT: ",failed," failed")
	quit(0 if failed==0 else 1)
func check_bounds(counter: Control, title: String) -> void:
	var bounds: Rect2=counter.root.get_global_rect()
	var parent_rect: Rect2=counter.get_global_rect()
	if bounds.end.x>parent_rect.end.x+1 or bounds.end.y>parent_rect.end.y+1:
		failed+=1
		printerr("FAIL ",title,": ",bounds," outside ",parent_rect)
	else:
		print("PASS ",title,": ",bounds)
