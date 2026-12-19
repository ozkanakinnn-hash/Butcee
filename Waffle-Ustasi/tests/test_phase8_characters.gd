extends SceneTree
const Motion=preload("res://scripts/ui/character_motion.gd")
const Art=preload("res://scripts/ui/character_art.gd")
const Model=preload("res://scripts/core/game_state.gd")
const Field=preload("res://scripts/ui/playfield.gd")
var passed:=0
var failed:=0
var g:RefCounted
var field:Control
var audio:Array=[]
var dialogue:Array=[]
func _initialize()->void:call_deferred("run")
func check(ok:bool,label:String)->void:
	if ok:passed+=1;print("PASS: ",label)
	else:failed+=1;printerr("FAIL: ",label)
func atlas(texture:Texture2D,cols:int,rows:int,label:String)->void:
	check(texture.get_size()==Vector2(cols*320,rows*320),label+" atlas dimensions")
	var img:=texture.get_image()
	if img.is_compressed():img.decompress()
	check(img.detect_alpha()!=Image.ALPHA_NONE,label+" transparent")
	var fingerprints:Dictionary={}
	for row in range(rows):
		for col in range(cols):
			var r:=Rect2i(col*320,row*320,320,320)
			var frame:=img.get_region(r)
			var used:=frame.get_used_rect()
			check(used.size.x>80 and used.size.y>100 and used.position.x>=0 and used.end.x<=320 and used.end.y<=320,label+" filled independent frame "+str(row)+":"+str(col))
			fingerprints[hash(frame.get_data())]=true
	check(fingerprints.size()==cols*rows,label+" all frames are distinct")
func redraw()->void:
	field.queue_redraw()
	await process_frame;await process_frame
func order(id:int,portrait:int,voice:String,kind:String="")->Dictionary:
	return {"id":id,"recipe":"classic","patience":50.0,"max_patience":50.0,"portrait":portrait,"voice":voice,"kind":kind,"behavior":"loyal"}
func run()->void:
	atlas(Art.ADULT,3,6,"adult")
	atlas(Art.YOUNG,3,6,"young")
	atlas(Art.SECURITY,4,3,"security")
	var mapped:Dictionary={}
	for idx in range(Motion.PROFILES.size()):
		var profile:String=Motion.PROFILES[idx]
		var spec:=Art.location(profile,Motion.POSE_HAPPY)
		check(Motion.profile({"portrait":idx,"voice":profile})==profile and spec.rect.position.y==1600,"profile and expression "+profile)
		mapped[str(spec.path)+str(spec.rect)]=true
	check(mapped.size()==6,"six character rig identities")
	check(Motion.profile({"kind":"nonpayer","voice":"adult_m"})=="nonpayer","nonpayer has separate actor")
	var seen:Dictionary={}
	for profile in ["help","nonpayer","thief","municipal"]:
		var spec:=Art.security_location(profile,2)
		seen[spec.rect.position.x]=true
	check(seen.size()==4,"four security identities")
	var v:=Motion.new_customer(order(10,0,"elder_f"),900)
	check(Motion.customer_pose(v,1.0).stage=="enter","arrival state")
	var first:int=Motion.customer_pose(v,1.0).pose
	Motion.update_customer(v,900,0.17)
	check(Motion.customer_pose(v,1.0).pose!=first,"walk swaps actual frame")
	for fps in [30,60,120]:
		var a:=Motion.new_customer(order(10,0,"elder_f"),900)
		for n in range(fps):Motion.update_customer(a,700,1.0/fps)
		check(absf(float(a.cx)-700)<0.1 and Motion.customer_pose(a,1.0).stage=="order","frame independent arrival "+str(fps))
		check(Motion.customer_pose(a,0.2).pose==Motion.POSE_ANGRY,"impatience distinct pose "+str(fps))
	v.age=1.0;v.wrong_left=0.9
	check(Motion.customer_pose(v,1.0).pose==Motion.POSE_ANGRY,"wrong delivery expresses disappointment")
	Motion.update_customer(v,900,1.0)
	check(Motion.customer_pose(v,1.0).pose==Motion.POSE_ORDER,"wrong reaction expires")
	v.served=true;v.food={"base":true,"items":["milk_choc","strawberry"],"kind":"waffle","packed":false}
	var d:=Motion.departure(v)
	check(Motion.departure_pose(d).stage=="receive","handoff sequence")
	d.age=Motion.HANDOFF+0.1
	var first_bite:=Motion.departure_pose(d)
	check(first_bite.stage=="eat" and first_bite.pose==Motion.POSE_EAT,"eating pose after transfer")
	for profile in Motion.PROFILES:
		var anchor:=Motion.meal_offset({"profile":profile},0.16,d.food)
		check(anchor.x>15 and anchor.y>40 and anchor.y<120,"visible meal at hand and mouth "+profile)
	check(Motion.meal_scale({"kind":"drink"},0.1)==Motion.meal_scale({"kind":"drink"},0.8),"drink cup remains intact while sipping")
	d.age=Motion.HANDOFF+0.69
	check(Motion.departure_pose(d).food_scale<first_bite.food_scale,"bite portions decrease")
	d.age=Motion.HANDOFF+Motion.EAT+0.1
	check(Motion.departure_pose(d).stage=="thanks" and Motion.departure_pose(d).pose==Motion.POSE_HAPPY,"thank-you expression")
	d.age=d.duration
	check(Motion.departure_pose(d).alpha==0.0,"exit fade completes")
	d.food.packed=true;d.age=Motion.HANDOFF+0.2
	check(Motion.departure_pose(d).stage=="carry" and Motion.departure_pose(d).pose!=Motion.POSE_EAT and Motion.departure_pose(d).food_scale==1,"packed product carried not eaten")
	var no_service:=Motion.new_customer(order(11,1,"adult_m"),700)
	no_service=Motion.departure(no_service)
	check(Motion.departure_pose(no_service).pose==Motion.POSE_ANGRY,"unserved guest leaves disappointed")
	var security:=Motion.new()
	var state:Dictionary={"stolen":0,"unpaid":0,"incident":{}}
	security.reset(state)
	state.incident={"kind":"thief"}
	security.observe_security(state,0.1)
	check(security.incident_pose().pose==0,"thief arrives")
	security.observe_security(state,0.6)
	check(security.incident_pose().pose==1,"thief active pose")
	state.incident={};state.stolen=31
	security.observe_security(state,0.03)
	check(security.resolution_pose().action=="stolen" and security.resolution_pose().amount==31,"theft feedback reflects real loss")
	security.observe_security(state,2.0)
	check(security.resolution_pose().is_empty(),"event expires")
	state.unpaid=40;security.observe_security(state,0.03)
	check(security.resolution_pose().action=="unpaid" and security.resolution_pose().amount==40,"unobserved missed payment detected")
	g=Model.new(23)
	g.state.day=15;g.state.gold=500
	g.start_day()
	g.state.orders=[order(101,0,"elder_f"),order(102,3,"young_m")]
	g.state.engagement.voice=false
	field=Field.new();root.add_child(field);field.size=Vector2(1800,840);field.configure(g);field.set_process(false)
	field.sound_requested.connect(func(key):audio.append(key))
	field.voice_requested.connect(func(c,v,u,e,p):dialogue.append(p))
	field.observe(0.1);await redraw()
	check(field.visuals.size()==2 and field.visuals[101].profile=="elder_f" and field.visuals[102].profile=="young_m","two profiles drawn from model")
	check(dialogue.is_empty(),"visual order independent of voice toggle")
	g.state.orders[0].patience=8.0;field.observe(0.1)
	check(audio.count("order_warning")==1 and field.visuals[101].impatient,"red warning remains independent")
	g.state.orders[0].patience=40.0
	g.state.plates[0]={"base":true,"items":[],"kind":"drink","packed":false}
	field.selected_order=101;field.selected_plate=0
	var wallet:int=g.state.gold
	field.serve()
	check(g.state.plates[0].base and g.state.gold==wallet and field.visuals[101].wrong_left>0,"wrong product kind not paid; emotional response")
	var rec:Dictionary=g.recipe("classic")
	g.state.plates[0].kind="waffle"
	g.state.plates[0].items=rec.items.duplicate()
	g.fold_plate(0);field.selected_order=101;field.serve()
	check(field.motion_kind=="serve" and field.visuals[101].food.items==rec.items and not g.state.plates[0].base,"accepted dish snapshot preserves true recipe")
	var cash_before:int=g.state.gold
	check(cash_before==wallet,"meal has not been paid at delivery")
	field.observe(0.12);await redraw()
	check(field.departures.size()==1 and field.departures[0].served and not field.visuals.has(101),"served actor transferred to departure")
	check(audio.count("bite")==0,"bite not before dish reaches actor")
	field.observe(Motion.HANDOFF);await redraw()
	check(audio.count("bite")==1 and Motion.departure_pose(field.departures[0]).stage=="eat","bite foley synced with visual eating")
	var before:Dictionary=g.state.duplicate(true)
	for dims in [Vector2(1800,840),Vector2(2100,840),Vector2(1380,1000)]:
		field.size=dims
		for quality in ["low","medium","high"]:
			g.state.engagement.quality=quality
			before=g.state.duplicate(true)
			await redraw()
			check(g.state==before,"render leaves model unchanged "+str(dims)+" "+quality)
	g.settle_payments(Model.PAYMENT_DELAY)
	var cash:int=g.state.gold
	field.observe(3.0)
	check(cash>cash_before and field.departures.is_empty() and g.state.gold==cash and audio.count("bite")==1,"served motion expires with one payment and one bite")
	check(audio.count("cash")==1,"payment and automatic collection play only one cash cue")
	g.state.orders.clear();field.observe(0.1)
	check(field.departures.size()==1 and not field.departures[0].served,"unserved departure")
	field.observe(2.0)
	check(field.departures.is_empty(),"unserved departure removed")
	g.state.incident={};g.state.orders.clear()
	check(g.spawn_incident("thief"),"thief event spawned")
	field.observe(0.1);await redraw()
	var gold:int=g.state.gold
	field.perform_tap({"kind":"incident","id":"municipal"});field.perform_tap({"kind":"incident_confirm","id":"municipal"})
	check(g.state.gold==gold and field.character_motion.resolution.is_empty(),"wrong event button not charged or animated")
	field.perform_tap({"kind":"incident","id":"alarm"});field.perform_tap({"kind":"incident_confirm","id":"alarm"})
	check(g.state.gold==gold and g.state.incident.kind=="thief","unowned alarm cannot charge or dismiss")
	var cost_after:int=g.state.gold
	field.perform_tap({"kind":"incident","id":"alarm"});field.perform_tap({"kind":"incident_confirm","id":"alarm"})
	check(g.state.gold==cost_after,"no repeat payment")
	await redraw();field.observe(2.0)
	g.spawn_incident("thief");field.observe(0.1);g._expire_incident();field.observe(0.1);await redraw()
	check(field.character_motion.resolution.action=="stolen" and g.state.stolen>0,"expired thief animation")
	field.observe(2.0)
	g.spawn_incident("help");field.observe(0.1);field.perform_tap({"kind":"incident","id":"help"});field.perform_tap({"kind":"incident_confirm","id":"help"})
	check(field.character_motion.resolution.action=="help" and g.state.gifts>0,"help event response")
	field.observe(2.0)
	g.state.orders.clear();check(g.spawn_incident("nonpayer"),"nonpayer order spawned")
	field.observe(0.1);await redraw()
	var oid:int=g.pending_nonpayer()
	check(field.visuals[oid].profile=="nonpayer","separate customer art")
	var poor_gold:int=g.state.gold
	g.state.gold=0
	field.perform_tap({"kind":"incident","id":"municipal"});field.perform_tap({"kind":"incident_confirm","id":"municipal"})
	check(g.pending_nonpayer()==oid and field.character_motion.resolution.is_empty(),"unaffordable support does not animate")
	g.state.gold=poor_gold
	field.perform_tap({"kind":"incident","id":"municipal"});field.perform_tap({"kind":"incident_confirm","id":"municipal"})
	check(g.pending_nonpayer()==-1 and field.character_motion.resolution.action=="municipal" and g.state.gold==poor_gold-g.municipal_cost(),"paid support dismisses nonpayer")
	field.observe(0.1);await redraw()
	check(field.departures.size()==1 and field.departures[0].dismissed,"dismissed guest departure marked")
	field.observe(2.0)
	check(g.spawn_incident("nonpayer"),"second nonpayer event")
	field.observe(0.1)
	var nonpayer:Dictionary=g.state.orders[0]
	g.tick(Model.ARRIVAL_SECONDS)
	var recipe:Dictionary=g.recipe(nonpayer.recipe)
	g.state.plates[0]={"base":true,"items":recipe.items.duplicate(),"kind":"waffle","packed":false}
	g.fold_plate(0);field.selected_order=int(nonpayer.id);field.selected_plate=0;field.serve();field.observe(0.15)
	check(g.state.incident.kind=="payment" and field.departures[0].profile=="nonpayer","served nonpayer progresses to payment risk")
	field.observe(0.7);await redraw()
	var unpaid_before:int=g.state.unpaid
	g._expire_incident();field.observe(0.1)
	check(g.state.unpaid>unpaid_before and field.character_motion.resolution.action=="unpaid","unpaid escape reflects real receivable loss")
	for n in range(10):
		g.state.orders=[order(300+n,0,"elder_f")]
		field.observe(0.01)
	g.state.orders.clear();field.observe(0.01)
	check(field.departures.size()<=Motion.MAX_DEPARTURES,"departure count bounded")
	field.free()
	print("PHASE8 CHARACTERS RESULT: ",passed," passed, ",failed," failed")
	quit(1 if failed>0 else 0)

