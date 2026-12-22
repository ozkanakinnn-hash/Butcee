extends SceneTree
const Model=preload("res://scripts/core/game_state.gd")
const Store=preload("res://scripts/core/save_store.gd")
const Personas=preload("res://scripts/core/customer_personas.gd")
const Motion=preload("res://scripts/ui/character_motion.gd")
const Art=preload("res://scripts/ui/character_art.gd")
const Field=preload("res://scripts/ui/playfield.gd")
var passed:=0
var failed:=0
func _initialize()->void:call_deferred("run")
func check(ok:bool,label:String)->void:
	if ok:passed+=1;print("PASS: ",label)
	else:failed+=1;printerr("FAIL: ",label)
func fixture(g:RefCounted,id:String,order_id:int,recipe:String="classic")->Dictionary:
	var profile:Dictionary=g.catalog.customers.filter(func(p):return p.id==id)[0]
	return {"id":order_id,"recipe":recipe,"profile":id,"portrait":profile.portrait,"name":profile.name,"en":profile.en,"behavior":profile.behavior,"voice":profile.voice,"arrival":0.0,"patience":50.0,"max_patience":50.0,"mistakes":0,"tip_bonus":profile.tip_bonus,"returning":false,"group_id":0}
func plate(g:RefCounted,recipe_id:String,wrong:bool=false)->void:
	var rec:Dictionary=g.recipe(recipe_id)
	g.state.plates[0]={"base":true,"kind":"waffle","packed":false,"placed":true,"folded":true,"items":rec.items.duplicate() if not wrong else rec.items.slice(0,1)}
func run()->void:
	var g:=Model.new(352)
	check(g.catalog.customers.size()==30 and Personas.definitions.size()==30,"30 distinct customer personas")
	var art_ids:Dictionary={}
	var motion_types:Dictionary={}
	var eats:Dictionary={}
	var greetings:Dictionary={}
	for profile in g.catalog.customers:
		var id:String=profile.id
		var persona:=Personas.get_persona(id)
		var location:=Art.persona_location(id,Motion.POSE_ORDER)
		var key:=str(location.get("path",""))+str(location.get("rect",Rect2()))+str(persona.get("accent",""))
		art_ids[key]=true
		motion_types[persona.motion]=true
		eats[persona.eat]=true
		greetings[Personas.line(id,"greeting")]=true
		check(not location.is_empty() and location.rect.size.x>100.0,"individual original identity "+id)
		var valid_lines:=true
		for event in ["greeting","wait","wrong","happy","leave","return"]:
			for english in [false,true]:valid_lines=valid_lines and not Personas.line(id,event,english).is_empty()
		check(valid_lines,"six bilingual situational lines "+id)
		var actor:=Motion.new_customer(fixture(g,id,100+int(profile.portrait)),900)
		check(actor.persona==id,"profile identity stable "+id)
		actor.age=1.0
		check(Motion.customer_pose(actor,0.1).pose==Motion.POSE_ANGRY,"impatient reaction "+id)
		actor.served=true;actor.food={"kind":"waffle","items":["strawberry"],"base":true,"packed":false}
		var d:=Motion.departure(actor)
		d.age=Motion.HANDOFF+0.4
		check(Motion.departure_pose(d).stage=="eat" and Motion.departure_pose(d).food_scale>0.0,"meal sequence "+id)
		d.age=Motion.HANDOFF+Motion.EAT+0.1
		check(Motion.departure_pose(d).stage=="thanks" and Motion.departure_pose(d).pose==Motion.POSE_HAPPY,"happy expression "+id)
		d.age=d.duration
		check(Motion.departure_pose(d).alpha==0.0,"bounded exit "+id)
	check(art_ids.size()==30 and greetings.size()==30,"all 30 identities and greetings distinct")
	check(motion_types.size()==4 and eats.size()==5,"four personality motions and five meal cadences")
	check(g.catalog.customers.filter(func(p):return p.id=="vip")[0].name=="Tatlı eleştirmeni","critic retains stable vip ID")
	check(g.catalog.customers.filter(func(p):return p.id=="special_guest")[0].name=="Yemek fenomeni","creator retains stable special guest ID")
	for d in [9,16,27,39]:
		var featured:=Model.new(9);featured.state.day=d;featured.start_day("2026-12-16")
		check(featured.state.orders[0].profile==Personas.featured(d),"featured guest in first ordinary demand slot "+str(d))
		check(featured.state.traffic.arrived==1 and featured.state.traffic.attempted==1,"featured visit uses existing demand "+str(d))
	for event in ["after_school","tour_group"]:
		var q:=Model.new(67);q.state.day=22 if event=="after_school" else 30
		q.start_day("2026-12-16");q.state.orders.clear();q.state.time=85.0
		q.state.traffic.type=event;q.state.traffic.target=8;q.state.traffic.attempted=1
		q._spawn()
		check(q.state.orders.size()==1 and q.state.orders[0].group_id==1 and q.state.traffic.group_pending==1 and q.state.spawn_in>=4.0 and q.state.spawn_in<=5.0,"first group guest and short next interval "+event)
		q._spawn()
		check(q.state.orders.size()==2 and q.state.orders[1].group_id==1 and q.state.traffic.attempted==3 and q.state.traffic.group_pending==0,"second independent order within normal budget "+event)
		check(q.state.orders[0].profile in Personas.group_ids(event) and q.state.orders[1].profile in Personas.group_ids(event) and q.state.orders[0].profile!=q.state.orders[1].profile,"appropriate distinct group identities "+event)
		q.state.traffic.attempted=q.state.traffic.target;q._spawn()
		check(q.state.orders.size()==2,"group never bypasses demand cap "+event)
		q.state.orders.clear()
	g.state.day=12;g.start_day("2026-12-16");g.state.orders.clear()
	for n in range(2):
		var visit:=fixture(g,"regular",800+n)
		Personas.record_visit(g.state.customer_history,"regular",int(g.state.day))
		g.state.orders=[visit];plate(g,"classic")
		var gold:int=g.state.gold
		check(g.serve(800+n,0) and g.state.gold==gold and g.state.meal_payments.size()==1,"normal service waits for payment "+str(n))
		g.settle_payments(Model.PAYMENT_DELAY)
		check(g.state.gold>gold and g.state.meal_payments.is_empty(),"single payment "+str(n))
	check(g.state.customer_history.regular.affinity==2 and Personas.favorite(g.state.customer_history,"regular")=="classic","correct services build relationship")
	check(not Personas.record_visit(g.state.customer_history,"regular",12) and Personas.record_visit(g.state.customer_history,"regular",13),"return greeting only on a later day")
	var candidates:Array=g.eligible_recipes(true).filter(func(r):return r.id!="classic")
	check(not candidates.is_empty(),"other eligible recipes available")
	var profile:Dictionary=g.catalog.customers[0]
	for n in range(20):check(g.choose_recipe(profile,candidates).id!="classic","unavailable favorite never requested "+str(n))
	g.state.day=13
	g.state.orders=[fixture(g,"regular",804)];plate(g,"classic",true)
	check(g.serve(804,0) and g.state.customer_history.regular.affinity==1 and g.state.customer_history.regular.served==2,"discounted basket does not gain familiarity")
	g.settle_payments(Model.PAYMENT_DELAY)
	g.state.orders=[fixture(g,"regular",805)];g.state.orders[0].patience=0.1;g.state.spawn_in=99999;g.tick(0.2)
	check(g.state.customer_history.regular.affinity==0,"missed customer reduces familiarity, never below zero")
	# Verify old schema-3 saves and exact valid state restoration.
	g.state.orders.clear();g.state.traffic={};g.state.day_ledger={}
	var store:=Store.new("user://customer-stage3.json")
	check(store.save(g.state),"relationship saved")
	var restored:=store.load_state()
	check(not restored.is_empty() and restored.customer_history==g.state.customer_history and restored.gold==g.state.gold,"relationship and wallet resume")
	var old:=g.state.duplicate(true);old.erase("customer_history")
	check(store.save(old) and store.load_state().get("customer_history",null)=={},"old schema-3 saves migrate")
	old.customer_history={"regular":{"affinity":99999},"unknown":{"visits":8}}
	check(store.save(old) and store.load_state().get("customer_history",null)=={} and store.load_state().gold==old.gold,"invalid optional cosmetics isolated")
	# Actual view captions and rendering never mutate gameplay or require audio.
	var f:=Field.new();root.add_child(f);f.size=Vector2(1800,900);f.configure(g);f.set_process(false)
	g.state.orders=[fixture(g,"vip",950),fixture(g,"child",951)]
	g.state.orders[0].returning=true;g.state.engagement.voice=false
	f.observe(0.8);await process_frame
	check(f.visuals[950].caption=="return" and f.visuals[951].caption=="greeting","return and greeting displayed without voice")
	g.state.orders[1].patience=4.0;f.observe(0.1)
	check(f.visuals[951].caption=="wait","late guest reacts with authored line")
	var before:Dictionary=g.state.duplicate(true)
	for quality in ["low","medium","high"]:
		g.state.engagement.quality=quality;before=g.state.duplicate(true)
		f.queue_redraw();await process_frame;await process_frame
		check(g.state==before,"render is view-only "+quality)
	f.queue_free()
	for suffix in ["",".tmp",".bak"]:DirAccess.remove_absolute(ProjectSettings.globalize_path(store.path+suffix))
	print("CUSTOMER STAGE3 RESULT: ",passed," passed, ",failed," failed")
	quit(1 if failed>0 else 0)

