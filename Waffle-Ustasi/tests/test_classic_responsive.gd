extends SceneTree
const Field=preload("res://scripts/ui/playfield.gd")
const Scene=preload("res://scenes/counter.tscn")
const Model=preload("res://scripts/core/game_state.gd")
const Counter=preload("res://scripts/counter.gd")
const Motion=preload("res://scripts/ui/character_motion.gd")
const Art=preload("res://scripts/ui/kitchen_art.gd")
var passed:=0
var failed:=0
func _initialize()->void:call_deferred("run")
func check(ok:bool,label:String)->void:
	if ok:passed+=1;print("PASS: ",label)
	else:failed+=1;printerr("FAIL: ",label)
func order(id:int)->Dictionary:
	return {"id":id,"recipe":"classic","patience":42.0,"max_patience":50.0,"portrait":posmod(id,6),"voice":Motion.PROFILES[posmod(id,6)],"kind":"","behavior":"regular"}
func verify_lanes(f:Control,layout:Dictionary,label:String)->void:
	var occupied:Array[Rect2]=[]
	var cards:Array[Rect2]=[]
	var lanes:Array[Rect2]=[]
	var valid:=true
	for key in layout:
		var lane:Dictionary=layout[key]
		var r:Rect2=lane.rect
		var card:Rect2=f.order_card_rect(float(lane.cx),float(lane.spacing))
		for previous in lanes:valid=valid and not previous.intersects(r)
		for previous in cards:valid=valid and not previous.intersects(card)
		for age in [0.0,0.08,0.30,0.71,0.72,1.2,2.5]:
			var v:=Motion.new_customer(order(int(key)),float(lane.cx))
			v.age=age
			var pose:Dictionary=f.lane_pose(v,lane,0.2)
			var actor:Rect2=f.lane_actor_rect(lane,pose)
			valid=valid and actor.position.x>=r.position.x and actor.end.x<=r.end.x
		var widest:=Rect2(float(lane.cx)-12.0-float(lane.actor)/2.0-14.0,0,float(lane.actor)+28.0,370)
		for previous in occupied:valid=valid and not previous.intersects(widest)
		valid=valid and r.encloses(card)
		occupied.append(widest);cards.append(card);lanes.append(r)
	check(valid,label)
func run()->void:
	check(Art.BACKGROUND.resource_path.ends_with("shop-background.png"),"original bright awning")
	check(Art.ROUND_FOOD.get_size()==Vector2(1152,384),"three classic round waffle states")
	check(_alpha_of(Art.ROUND_FOOD)!=Image.ALPHA_NONE,"round food transparency")
	check(_alpha_of(Field.CLASSIC_SIGN)!=Image.ALPHA_NONE,"classic shop sign transparency")
	# Actual viewport ratios of compact mobiles, Android 20:9/22:9, iPad,
	# Android tablets and low-resolution landscape. All controls remain reachable.
	var g:=Model.new(515)
	g.state.day=45;g.state.gold=1000000
	for n in range(4):
		for upgrade in g.catalog.upgrades:g.buy(upgrade.id,"gold")
	g.start_day()
	var f:=Field.new()
	root.add_child(f);f.size=Vector2(1800,900);f.configure(g);f.set_process(false)
	for count in range(1,5):
		g.state.orders=[]
		f.visuals.clear();f.departures.clear()
		for i in range(count):g.state.orders.append(order(100+i))
		f.observe(0.05)
		var layout:Dictionary=f.customer_layout()
		check(layout.size()==count,"active layout includes all "+str(count)+" orders")
		verify_lanes(f,layout,"independent entry/wait/exit lanes "+str(count))
		f.observe(0.9)
		f.queue_redraw();await process_frame;await process_frame
		var hits:=f.zones.filter(func(z):return z.kind=="order")
		check(hits.size()==count,"one live hit area per order "+str(count))
		var same_ids:=true
		for z in hits:same_ids=same_ids and f.zone_at(z.rect.get_center()).id==z.id
		check(same_ids,"touch selects the correct customer "+str(count))
	# Remove one; retain its eating/exit animation if there is room.
	g.state.orders.remove_at(0);f.observe(0.05)
	var layout:Dictionary=f.customer_layout()
	check(layout.size()==4 and layout.has(100) and not layout[100].active,"departing actor uses spare lane")
	verify_lanes(f,layout,"departing and waiting actors never share a lane")
	# Refill before the departure animation ends. A live order must never be hidden.
	g.state.orders.append(order(110));f.observe(0.05)
	layout=f.customer_layout()
	check(layout.size()==4 and not layout.has(100) and layout.has(110),"all active orders win over stale departing animation")
	verify_lanes(f,layout,"crowded simultaneous departing and arriving actors")
	for resolution in [Vector2(960,540),Vector2(1920,1080),Vector2(2400,1080),Vector2(2640,1080),Vector2(2048,1536),Vector2(1920,1200),Vector2(1024,768),Vector2(1800,840)]:
		f.size=resolution;f.queue_redraw();await process_frame;await process_frame
		var geometry:=Field.responsive_transform(resolution)
		var good:=true
		for z in f.zones:
			var p:Vector2=f.offset+z.rect.position*f.field_scale
			var q:Vector2=f.offset+z.rect.end*f.field_scale
			good=good and p.x>=-0.01 and p.y>=-0.01 and q.x<=resolution.x+0.01 and q.y<=resolution.y+0.01
			good=good and f.logical_position(f.offset+z.rect.get_center()*f.field_scale).is_equal_approx(z.rect.get_center())
		check(good and f.zones.size()>=11,"mapped touch zones at "+str(resolution))
		check(maxf(geometry.scale.x/geometry.scale.y,geometry.scale.y/geometry.scale.x)<=Field.MAX_ASPECT_STRETCH+0.0001,"bounded aspect distortion "+str(resolution))
	var notch:=Counter.device_insets(Vector2(2400,1080),Rect2(0,0,2400,1080),Rect2(90,30,2220,1010))
	check(notch==Vector4(90,30,90,40),"notch/home-indicator margins projected")
	check(Counter.device_insets(Vector2(1000,750),Rect2(500,0,1000,750),Rect2(90,0,2200,750))==Vector4.ZERO,"tablet window away from cutout has no fake padding")
	check(Counter.device_insets(Vector2(1920,1080),Rect2(0,0,2400,1080),Rect2())==Vector4.ZERO,"absent safe-area data does not add artificial bars")
	f.free()
	var scene:=Scene.instantiate()
	root.add_child(scene);scene.set_process(false)
	scene.game=g;scene.paused=false;scene.build()
	root.size=Vector2i(1920,1080)
	await process_frame;await process_frame
	check(scene.active_hud and scene.root.offset_left==0 and scene.root.offset_right==0 and scene.root.offset_top==0 and scene.root.offset_bottom==0,"desktop/safe viewport uses full root")
	check(scene.playfield.size.x>=scene.root.size.x-1 and scene.playfield.size.y>scene.root.size.y*0.85,"playfield fills width and remaining height")
	check(scene.hud.text.begins_with("Gün") and is_instance_valid(scene.time_hud) and is_instance_valid(scene.gold_hud) and is_instance_valid(scene.token_hud) and scene.token_hud.text==str(g.state.tokens),"live classic HUD separate values")
	scene.sound_bank.shutdown()
	scene.free()
	print("CLASSIC RESPONSIVE RESULT: ",passed," passed, ",failed," failed")
	quit(1 if failed else 0)



# VRAM-compressed (ASTC/BPTC) imports must be decompressed before alpha inspection.
func _alpha_of(texture:Texture2D)->int:
	var img:=texture.get_image()
	if img.is_compressed():img.decompress()
	return img.detect_alpha()
