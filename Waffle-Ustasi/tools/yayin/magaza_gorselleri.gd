extends SceneTree
## Real game screens for the store listing. Args: <out dir> <tr|en> [ios]
const Scene=preload("res://scenes/counter.tscn")
const Model=preload("res://scripts/core/game_state.gd")
const Store=preload("res://scripts/core/save_store.gd")
var scene:Control
var out:String
var lang:String
func _initialize()->void:call_deferred("run")
func shot(name:String)->void:
	# The desktop has no ad SDK: show the button exactly as the store build does.
	if is_instance_valid(scene.ad_button):
		scene.ad_button.text=("Reklam izle • +3 token" if lang=="tr" else "Watch ad • +3 tokens")+" (5/5)"
		scene.ad_button.disabled=false
		if scene.ad_button.get_parent() is Control:scene.ad_button.get_parent().queue_redraw()
	for i in 8:await process_frame
	await RenderingServer.frame_post_draw
	var im:=root.get_texture().get_image();im.convert(Image.FORMAT_RGB8)
	im.save_png(out.path_join(lang+"-"+name+".png"))
func setup(day:int,gold:int,tokens:int,count:int)->RefCounted:
	scene.game=Model.new(40+day);var g=scene.game
	g.state.language=lang;g.state.day=day
	for key in ["sound","music","voice"]:g.state.engagement[key]=false
	g.state.gold=100000000
	var sorted:Array=g.catalog.upgrades.duplicate()
	sorted.sort_custom(func(a,b):return int(a.day)<int(b.day))
	for pass_ in 5:
		for u in sorted:
			if g.state.upgrades.size()<count and not g.owned(u.id) and int(u.day)<=day:g.buy(u.id,"gold")
	g.state.gold=gold;g.state.tokens=tokens
	scene.paused=false
	return g
func service(g:RefCounted,recipes:Array,plate:Array)->void:
	g.start_day("2027-04-10");g.state.spawn_in=99999.0;g.state.incident_in=99999.0
	g.state.orders=[]
	var people:=["student","tourist","courier","artist"]
	for i in recipes.size():
		g._spawn()
	for i in g.state.orders.size():
		var o:Dictionary=g.state.orders[i]
		o.recipe=recipes[i];o.arrival=0.0;o.side_recipe="";o.patience=float(o.max_patience)*[0.95,0.8,0.62,0.9][i]
	g.state.plates[0]={"base":true,"items":plate,"kind":"waffle","packed":false,"placed":true,"folded":false}
	g.state.spawn_in=99999.0
	g.state.time=float(g.state.day_duration)*0.62
	scene.build();await process_frame;await process_frame
	scene.playfield.set_process(false);scene.playfield.observe(4.0);scene.playfield.clock=1.0;scene.playfield.queue_redraw()
func run()->void:
	var a:=OS.get_cmdline_user_args();out=a[0];lang=a[1]
	scene=Scene.instantiate();scene.store=Store.new("user://store-%d.json"%Time.get_ticks_usec());root.add_child(scene);scene.set_process(false)
	if a.size()>2 and a[2]=="ios":scene.ads.offered=false
	var g=setup(3,640,3,0);await service(g,["classic","party"],["milk_choc","strawberry"]);await shot("1-servis")
	g=setup(18,3480,12,12);await service(g,["party","banana","classic"],["milk_choc","strawberry","banana"]);await shot("2-yogun")
	g=setup(60,18250,34,99);await service(g,["party","banana","classic","party"],["milk_choc","strawberry","banana","sprinkles"]);await shot("3-buyuk-dukkan")
	g=setup(12,2500,9,4);scene.shop_tab="upgrades";scene.shop_filter="available";scene.build();await shot("4-gelistirmeler")
	scene.shop_tab="rewards";scene.build();await shot("5-oduller")
	scene.shop_tab="home";scene.build();await shot("6-ana-menu")
	scene.sound_bank.shutdown();quit()
