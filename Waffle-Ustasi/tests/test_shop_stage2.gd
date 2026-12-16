extends SceneTree
const Model=preload("res://scripts/core/game_state.gd")
const Field=preload("res://scripts/ui/playfield.gd")
const Atmos=preload("res://scripts/ui/shop_atmosphere.gd")
const Food=preload("res://scripts/ui/food_look.gd")
const Art=preload("res://scripts/ui/kitchen_art.gd")
var passed:=0
var failed:=0
func _initialize()->void:call_deferred("run")
func check(ok:bool,label:String)->void:
	if ok:passed+=1;print("PASS: ",label)
	else:failed+=1;printerr("FAIL: ",label)
func redraw(f:Control)->void:
	f.queue_redraw();await process_frame;await process_frame
func run()->void:
	check(Art.BACKGROUND.resource_path.ends_with("shop-background.png"),"approved original backdrop preserved")
	var dawn:=Atmos.profile(1,0)
	var noon:=Atmos.profile(1,50)
	var dusk:=Atmos.profile(1,120)
	check(dawn.phase=="morning" and dawn.morning>0.99,"morning starts naturally")
	check(noon.phase=="afternoon" and noon.morning<0.01 and noon.evening<0.01,"midday neutral")
	check(dusk.phase=="evening" and dusk.evening>0.99 and dusk.lamp>dawn.lamp,"evening warm interior light")
	check(Atmos.weather(1)=="clear" and Atmos.weather(2)=="cloudy" and Atmos.weather(4)=="rain","three weather profiles")
	check(Atmos.profile(4,50).cloud>Atmos.profile(2,50).cloud,"rain versus cloudy contrast")
	check(Atmos.profile(4,18)==Atmos.profile(4,18),"deterministic reload-safe atmosphere")
	check(Atmos.elapsed({"phase":"day","time":95})==25,"day visual time follows game clock")
	check(Atmos.elapsed({"phase":"closing","closing":4})==116,"closing belongs to original 120-second day")
	check(Atmos.elapsed({"phase":"day","time":130})==0 and Atmos.elapsed({"phase":"day","time":-5})==120,"bounded invalid visual time")
	var continuous:=true
	var last:=Atmos.profile(1,0)
	for i in range(1,1201):
		var p:=Atmos.profile(1,float(i)/10.0)
		continuous=continuous and absf(float(p.morning)-float(last.morning))<0.02 and absf(float(p.evening)-float(last.evening))<0.02
		last=p
	check(continuous,"continuous daylight transition without jumps")
	check(Atmos.budget("low").rain<Atmos.budget("medium").rain and Atmos.budget("medium").rain<Atmos.budget("high").rain,"performance-aware rain budget")
	check(Atmos.budget("high").birds<=5 and Atmos.budget("high").rain<=50 and Atmos.budget("high").water<=11,"bounded per-frame scenery")
	var ferry1:=Atmos.ferry_pose(8,1);var ferry2:=Atmos.ferry_pose(10,1)
	check(ferry1.center.distance_to(ferry2.center)>10 and ferry1.alpha>0.9,"moving ferry visible in water lane")
	var bird1:=Atmos.bird_pose(9,0,1);var bird2:=Atmos.bird_pose(9.2,0,1)
	check(bird1.center!=bird2.center and bird1.wing!=bird2.wing,"bird flight and wing animation")
	var in_window:=true
	for i in range(50):
		for t in [0.0,9.1,59.3,119.9]:
			var line:=Atmos.rain_segment(t,i)
			in_window=in_window and Atmos.WINDOW.has_point(line[0]) and Atmos.WINDOW.has_point(line[1])
	check(in_window,"rain limited to the pane, never interior controls")
	for extent in [Vector2(1920,1080),Vector2(2400,1000),Vector2(1400,1000)]:
		var sill:float=extent.y*0.38
		var m:=Atmos.source_transform(extent,sill)
		var top_left:=m*Atmos.WINDOW.position
		var bottom_right:=m*Atmos.WINDOW.end
		check(top_left.x>0 and top_left.y>0 and bottom_right.x<extent.x and bottom_right.y<sill,"scenery scales with source pane "+str(extent))
	var c:=Vector2(700,740)
	var food:=Food.waffle_rect(c,Food.FOOD_DIAMETER)
	check(food.get_center()==c and food.size.x>food.size.y and food.size.x<250 and food.size.y<160,"waffle perspective fits plate")
	for normalized in [Vector2.ZERO,Vector2(0.9,0.0),Vector2(-0.5,0.7),Vector2(0,-1)]:
		check(Food.sauce_coords(c,Food.sauce_contact(c,normalized)).is_equal_approx(normalized),"sauce input and rendering share projection")
	var well:=Food.tray_well(Rect2(0,0,144,80))
	check(Rect2(0,0,144,80).encloses(well) and well.end.y<80-10,"recessed tray with visible steel front")
	for id in Food.TRAY_IDS:
		var full:=Food.tray_surface_region(Art.INGREDIENT_TRAYS.get_size(),id,1)
		var half:=Food.tray_surface_region(Art.INGREDIENT_TRAYS.get_size(),id,0.5)
		check(Rect2(Vector2.ZERO,Art.INGREDIENT_TRAYS.get_size()).encloses(full) and full.encloses(half) and is_equal_approx(half.size.x*2,full.size.x),"illustrated fill crops without squeezing "+id)
	var shadow:=Food.soft_shadow()
	check(shadow.width==96 and shadow.gradient.colors[0].a==1 and shadow.gradient.colors[-1].a==0,"soft radial shadow reusable texture")
	var g:=Model.new(29)
	g.state.day=4;g.start_day()
	var f:=Field.new();root.add_child(f);f.configure(g);f.set_process(false)
	var baseline:Array=[]
	for extent in [Vector2(1800,900),Vector2(2100,900),Vector2(1500,1000)]:
		f.size=extent
		for quality in ["low","medium","high"]:
			g.state.engagement.quality=quality
			for time in [120.0,65.0,15.0]:
				g.state.time=time
				var saved:Dictionary=g.state.duplicate(true)
				await redraw(f)
				check(g.state==saved,"drawing does not alter model "+str(extent)+" "+quality+" "+str(time))
				if baseline.is_empty():baseline=f.zones.duplicate(true)
				else:check(f.zones==baseline,"visual weather/scale never changes touch targets")
	check(f.atmosphere_profile.weather=="rain" and f.atmosphere_profile.evening>0.4,"actual playfield consumes current profile")
	var stock:int=g.state.stock.milk_choc
	g.state.plates[0]={"base":true,"kind":"waffle","items":[],"packed":false,"folded":false,"placed":true}
	await redraw(f)
	var source:Vector2
	for z in f.zones:
		if z.kind=="ingredient" and z.id=="milk_choc":source=z.rect.get_center()
	var plate:Vector2=f.plate_rect(0).get_center()
	f.press(source,6);f.move(Food.sauce_contact(plate,Vector2(-0.8,0)),6)
	f.move(Food.sauce_contact(plate,Vector2(0.0,0.7)),6)
	f.release(Food.sauce_contact(plate,Vector2(0.8,0)),6)
	check(g.state.stock.milk_choc==stock-1 and Model.valid_sauce_path(g.state.plates[0].sauce_paths.milk_choc),"rainy evening touch path uses real projection and consumes once")
	f.free()
	print("SHOP STAGE 2 RESULT: ",passed," passed, ",failed," failed")
	quit(1 if failed else 0)
