extends SceneTree
const Counter = preload("res://scenes/counter.tscn")
const Store = preload("res://scripts/core/save_store.gd")
var failed := 0
func _initialize() -> void:
	call_deferred("run")
func run() -> void:
	var counter := Counter.instantiate()
	counter.store=Store.new("user://ui-phase5-"+str(Time.get_ticks_usec())+".json")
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
		for tab in ["menu","upgrades","rewards","decor","settings"]:
			counter.shop_tab=tab
			counter.build()
			await process_frame
			await process_frame
			check_bounds(counter,tab+" "+str(ratio))
			check_scroll(counter.root,tab+" "+str(ratio))
		counter.shop_tab="upgrades"
		counter.game.state.phase="summary"
		counter.build()
		await process_frame
		await process_frame
		check_bounds(counter,"summary "+str(ratio))
		check_summary(counter.root,"summary "+str(ratio))
		counter.summary_rewards=true;counter.build()
		await process_frame
		await process_frame
		check_bounds(counter,"summary rewards "+str(ratio))
		counter.summary_rewards=false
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
	# Exercise actual new buttons; no live store purchasing.
	counter.game.state=counter.game.fresh()
	counter.game.state.gold=1000
	counter.shop_tab="rewards";counter.build()
	await process_frame
	var claim:=find_button(counter.root,"Giriş ödülünü al")
	if claim==null or claim.disabled:
		failed+=1;printerr("FAIL login button missing")
	else:
		claim.pressed.emit()
		if counter.game.state.gold!=1100:failed+=1;printerr("FAIL login button reward")
	counter.shop_tab="decor";counter.decor_filter="wall";counter.build()
	await process_frame
	var buy:=find_button(counter.root,"220 G")
	if buy==null or buy.disabled:
		failed+=1;printerr("FAIL cosmetic purchase button missing")
	else:
		buy.pressed.emit()
		if not "wall_rose" in counter.game.state.engagement.owned:failed+=1;printerr("FAIL cosmetic purchase")
	var equip:=find_button(counter.root,"Kullan")
	if equip==null or equip.disabled:failed+=1;printerr("FAIL equip button missing")
	else:
		equip.pressed.emit()
		if counter.game.state.engagement.equipped.wall!="wall_rose":failed+=1;printerr("FAIL cosmetic equip")
	counter.shop_tab="settings";counter.build()
	await process_frame
	var sound:=find_button(counter.root,"Ses efektleri • Açık")
	if sound==null:failed+=1;printerr("FAIL sound setting missing")
	else:
		sound.pressed.emit()
		if counter.game.state.engagement.sound:failed+=1;printerr("FAIL sound toggle")
	var voices:=find_button(counter.root,"Müşteri replikleri • Kapalı")
	if voices==null:failed+=1;printerr("FAIL customer voice toggle missing")
	else:
		voices.pressed.emit()
		if not counter.game.state.engagement.voice:failed+=1;printerr("FAIL voice enable")
		var enabled:=find_button(counter.root,"Müşteri replikleri • Açık")
		if enabled==null:failed+=1;printerr("FAIL voice toggle label")
		else:enabled.pressed.emit()
		if counter.game.state.engagement.voice:failed+=1;printerr("FAIL voice disable")
	counter.shop_tab="upgrades"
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
	var path:String=counter.store.path
	counter.queue_free()
	await process_frame
	for suffix in ["",".bak",".tmp"]:
		DirAccess.remove_absolute(ProjectSettings.globalize_path(path+suffix))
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

func find_button(node:Node,title:String) -> Button:
	if node is Button and node.text==title:return node
	for child in node.get_children():
		var found:=find_button(child,title)
		if found!=null:return found
	return null

func check_scroll(node:Node,title:String) -> void:
	if node is ScrollContainer:
		var child:=node.get_child(0) if node.get_child_count()>0 else null
		if child is VBoxContainer and child.size.x>node.size.x+1:
			failed+=1
			printerr("FAIL horizontal content overflow: ",title," ",child.size.x," > ",node.size.x)
	for child in node.get_children():check_scroll(child,title)

func check_summary(node:Node,title:String)->void:
	var net:=find_label(node,"Net kazanç")
	var sales:=find_label(node,"Satış")
	if net==null or sales==null:
		failed+=1;printerr("FAIL missing summary content: ",title);return
	var font:=net.get_theme_font("font")
	var width:=font.get_string_size(net.text,HORIZONTAL_ALIGNMENT_LEFT,-1,net.get_theme_font_size("font_size")).x
	var scroll:Node=sales
	while scroll!=null and not scroll is ScrollContainer:scroll=scroll.get_parent()
	if net.size.x<width-1 or net.size.y>net.get_theme_font_size("font_size")*2 or scroll==null or scroll.size.y<300:
		failed+=1;printerr("FAIL unreadable summary: ",title," net=",net.size," scroll=",scroll.size if scroll!=null else Vector2.ZERO)
	else:print("PASS readable summary: ",title)
	check_scroll(node,title)

func find_label(node:Node,prefix:String)->Label:
	if node is Label and node.text.begins_with(prefix):return node
	for child in node.get_children():
		var found:=find_label(child,prefix)
		if found!=null:return found
	return null
