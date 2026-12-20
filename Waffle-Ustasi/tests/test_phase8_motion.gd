extends SceneTree
const Motion=preload("res://scripts/ui/kitchen_motion.gd")
const MotionArt=preload("res://scripts/ui/motion_art.gd")
const Art=preload("res://scripts/ui/kitchen_art.gd")
const Field=preload("res://scripts/ui/playfield.gd")
const Model=preload("res://scripts/core/game_state.gd")
var passed:=0
var failed:=0
var field:Control
var game:RefCounted
func _initialize()->void:call_deferred("run")
func check(ok:bool,label:String)->void:
	if ok:passed+=1;print("PASS: ",label)
	else:failed+=1;printerr("FAIL: ",label)
func regions(texture:Texture2D,rects:Array,label:String)->void:
	check(_alpha_of(texture)!=Image.ALPHA_NONE,label+" alpha")
	for i in range(rects.size()):
		check(Rect2(Vector2.ZERO,texture.get_size()).encloses(rects[i]),label+" crop "+str(i))
func center(kind:String,id:Variant)->Vector2:
	for z in field.zones:
		if z.kind==kind and z.id==id:return z.rect.get_center()
	return Vector2(-300,-300)
func tap(kind:String,id:Variant)->void:
	var p:=center(kind,id)
	field.press(p,3);field.release(p,3)
func drag(kind:String,id:Variant,target:String,to:Variant)->void:
	var a:=center(kind,id);var b:=center(target,to)
	field.press(a,3);field.move(a.lerp(b,0.5),3);field.release(b,3)
func redraw()->void:
	field.queue_redraw()
	await process_frame;await process_frame
func run()->void:
	regions(MotionArt.TOOLS,MotionArt.TOOL_REGIONS,"utensils")
	regions(MotionArt.FX,MotionArt.FX_REGIONS,"effects")
	regions(Art.WORKSTATION,[MotionArt.IRON_BODY,MotionArt.IRON_INNER,MotionArt.IRON_OUTER],"previous iron")
	regions(Art.CLASSIC_SPRITES,[MotionArt.CLASSIC_IRON_BODY,MotionArt.CLASSIC_IRON_INNER,MotionArt.CLASSIC_IRON_OUTER],"classic iron")
	regions(Art.WAFFLE_STATES,[MotionArt.BOX_BASE,MotionArt.BOX_LID],"box")
	var r:=Rect2(224,397,193,270)
	var closed:=MotionArt.hinge_pose(r,0.0)
	var opened:=MotionArt.hinge_pose(r,1.0)
	check(not closed.inside and opened.inside,"lid flips physical faces")
	for p in [0.0,0.2,0.5,0.8,1.0]:
		var pose:=MotionArt.hinge_pose(r,p)
		check(pose.hinge==closed.hinge and pose.body==closed.body,"fixed hinge and base "+str(p))
		check(pose.lid.size.x>0 and pose.lid.size.y>=4 and Rect2(0,0,Field.W,Field.H).encloses(pose.lid),"valid lid geometry "+str(p))
	check(Motion.arc(Vector2.ZERO,Vector2(100,0),0.0,20)==Vector2.ZERO,"arc begins at origin")
	check(Motion.arc(Vector2.ZERO,Vector2(100,0),0.5,20).is_equal_approx(Vector2(50,-20)),"arc rises during travel")
	check(Motion.arc(Vector2.ZERO,Vector2(100,0),1.0,20).is_equal_approx(Vector2(100,0)),"arc ends at target")
	for fps in [30,60,120]:
		var m:=Motion.new()
		var irons:=[{"phase":"empty"},{"phase":"empty"}]
		m.reset(irons)
		m.start("pour:0","pour")
		irons[0].phase="cooking"
		# Start-pour already knows the current model phase.
		m.phases[0]="batter"
		for n in range(int(fps*0.5)):m.advance(1.0/fps,irons)
		check(is_equal_approx(m.opening(0,"cooking"),1.0),"open during pour at "+str(fps))
		for n in range(int(fps*0.4)):m.advance(1.0/fps,irons)
		check(m.opening(0,"cooking")>0 and m.opening(0,"cooking")<0.3,"residual lid closure at "+str(fps))
		for n in range(int(fps*0.2)):m.advance(1.0/fps,irons)
		check(is_zero_approx(m.opening(0,"cooking")) and m.opening(1,"empty")==1,"independent irons "+str(fps))
		irons[0].phase="ready"
		m.advance(0.32,irons)
		check(is_equal_approx(m.opening(0,"ready"),1.0),"lid reopens when ready "+str(fps))
	var motion:=Motion.new()
	motion.reset([{"phase":"cooking"}])
	check(motion.opening(0,"cooking")==0,"restoring saved cooking state keeps lid closed")
	motion.start("topping:0:banana","topping",{"id":"banana"})
	motion.start("topping:1:banana","topping",{"id":"banana"})
	motion.start("pack:0","pack")
	motion.cancel_plate(0)
	check(not motion.active("topping:0:banana") and not motion.active("pack:0") and motion.active("topping:1:banana"),"clear one plate without affecting another")
	for n in range(40):motion.start("track"+str(n),"mix")
	check(motion.tracks.size()==Motion.MAX_TRACKS,"bounded animation allocation")
	motion.advance(2.0,[{"phase":"cooking"}])
	check(motion.tracks.is_empty(),"expired tracks are released")
	game=Model.new(55)
	game.start_day()
	field=Field.new()
	root.add_child(field);field.size=Vector2(1800,840);field.configure(game);field.set_process(false)
	await redraw()
	tap("bowl",0)
	check(game.state.batter==1 and field.equipment_motion.active("mix"),"mix action starts motion")
	drag("bowl",0,"iron",0)
	check(game.state.batter==0 and field.equipment_motion.active("pour:0"),"pour only on accepted action")
	var before:Dictionary=game.state.duplicate(true)
	drag("bowl",0,"iron",0)
	check(game.state==before,"invalid duplicate pour leaves model unchanged")
	tap("iron",0)
	field.observe(0.2);await redraw()
	check(field.equipment_motion.opening(0,"cooking")==1,"tap cook waits for visible pour before closing lid")
	drag("iron",0,"plate",0)
	check(not game.state.plates[0].base,"cooking waffle cannot transfer")
	game.tick(10);field.observe(0.8);await redraw()
	drag("iron",0,"plate",0)
	check(game.state.plates[0].base and field.motion_kind=="base","ready waffle travels to plate")
	await redraw()
	for id in ["milk_choc","strawberry"]:
		var stock:int=game.state.stock[id]
		drag("ingredient",id,"plate",0)
		var key:="topping:0:"+str(id)
		check(game.state.stock[id]==stock-1 and field.equipment_motion.active(key),"successful ingredient starts visual "+id)
		field.observe(0.1)
		var age:float=field.equipment_motion.progress(key)
		drag("ingredient",id,"plate",0)
		check(game.state.stock[id]==stock-1 and field.equipment_motion.progress(key)==age,"duplicate ingredient does not restart/spend "+id)
	before=game.state.duplicate(true)
	field.observe(0.12);await redraw()
	check(game.state==before,"visual advancement and draw do not mutate state")
	game.state.stock.strawberry=0
	await redraw()
	drag("ingredient","strawberry","cut_board",0)
	check(game.board_id()=="strawberry" and game.state.stock.strawberry==0,"raw fruit loaded without stock")
	for n in range(3):
		field.press(Vector2(95,742),3);field.move(Vector2(195,742),3);field.release(Vector2(195,742),3)
		check(field.equipment_motion.active("slice"),"fruit cutting motion "+str(n))
	check(game.fruit_ready() and game.state.stock.strawberry==0,"three cuts ready before transfer")
	drag("cut_board",0,"ingredient","strawberry")
	check(game.state.stock.strawberry==1 and game.board_id().is_empty(),"transfer produces exactly one portion")
	field.perform_tap({"kind":"station","id":"pack"})
	check(not game.state.plates[0].packed and not field.equipment_motion.active("pack:0"),"locked packing produces no animation")
	game.state.phase="shop";game.state.day=100;game.state.gold=10000000
	for n in range(4):
		for upgrade in game.catalog.upgrades:game.buy(upgrade.id,"gold")
	game.start_day()
	field.equipment_motion.reset(game.state.irons)
	field.selected_plate=0
	await redraw()
	field.perform_tap({"kind":"station","id":"pack"})
	check(not field.equipment_motion.active("pack:0"),"empty plate cannot pack")
	game.state.plates[0]={"base":true,"kind":"waffle","items":["milk_choc","strawberry"],"packed":false}
	field.perform_tap({"kind":"station","id":"pack"})
	check(game.state.plates[0].packed and field.equipment_motion.active("pack:0"),"unlocked box closes on packed waffle")
	field.observe(0.12)
	var pack_progress:float=field.equipment_motion.progress("pack:0")
	field.perform_tap({"kind":"station","id":"pack"})
	check(field.equipment_motion.progress("pack:0")==pack_progress,"repeat pack does not restart")
	for dimensions in [Vector2(1800,840),Vector2(2100,840),Vector2(1380,1000)]:
		field.size=dimensions
		for quality in ["low","medium","high"]:
			game.state.engagement.quality=quality
			before=game.state.duplicate(true)
			await redraw()
			check(game.state==before,"render without mutation "+str(dimensions)+" "+quality)
	field.perform_tap({"kind":"discard_plate","id":0})
	check(not field.equipment_motion.active("pack:0") and not game.state.plates[0].base,"discard clears active animation")
	# Simulated model automation must activate the corresponding visual track.
	game.state.irons[0].phase="empty";field.equipment_motion.reset(game.state.irons)
	game.state.irons[0].phase="cooking";field.observe(0.01)
	check(field.equipment_motion.active("pour:0"),"automated pour starts motion")
	game.state.irons[0].phase="ready";field.observe(0.01)
	check(not field.equipment_motion.active("pour:0"),"ready state cancels stale pour")
	field.free()
	print("PHASE8 MOTION RESULT: ",passed," passed, ",failed," failed")
	quit(1 if failed>0 else 0)

# VRAM-compressed (ASTC/BPTC) imports must be decompressed before alpha inspection.
func _alpha_of(texture:Texture2D)->int:
	var img:=texture.get_image()
	if img.is_compressed():img.decompress()
	return img.detect_alpha()
