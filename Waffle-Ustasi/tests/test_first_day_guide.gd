extends SceneTree
## A new player is told each next action until the first waffle is served.
const Model=preload("res://scripts/core/game_state.gd")
const Field=preload("res://scripts/ui/playfield.gd")
var passed:=0
var failed:=0
var f:Control
func _initialize()->void:call_deferred("run")
func check(ok:bool,title:String)->void:
	if ok:passed+=1
	else:failed+=1;printerr("FAIL: ",title)
func step()->String:
	f.queue_redraw();await process_frame;await process_frame
	return str(f.tutorial_step().get("text",""))
func shot(n:String)->void:
	if OS.get_cmdline_user_args().is_empty():return
	f.clock=1.0;f.queue_redraw()
	await process_frame;await RenderingServer.frame_post_draw
	root.get_texture().get_image().save_jpg(OS.get_cmdline_user_args()[0]+"/guide-"+n+".jpg")
func run()->void:
	var g:=Model.new(5);g.start_day("2026-05-05")
	f=Field.new();root.add_child(f);f.size=root.get_visible_rect().size;f.configure(g);f.set_process(false)
	check(await step()=="Hamur kasesine dokun","starts with the batter")
	g.mix();check(await step()=="Hamuru makineye sürükle","then pour");await shot("1")
	g.pour(0);check(await step()=="Makineye dokun, pişir","then bake")
	g.begin_cook(0);check(await step()=="Pişiyor…","wait while baking")
	g.tick(g.cook_time());check(await step()=="Waffle'ı tabağa sürükle","then plate")
	g.plate_base(0,0)
	for i in 80:
		if g.state.orders.any(func(o):return g.order_ready(o)):break
		g.tick(0.1)
	f.observe(3.0)
	check(await step()=="Sipariş kartındaki malzemeleri ekle","then toppings");await shot("2")
	var order:Dictionary=g.state.orders[0]
	for id in g.recipe(order.recipe).items:g.add_topping(id,0)
	check(await step()=="Tabağı müşteriye sürükle","then serve");await shot("3")
	check(g.serve(int(order.id),0),"guided order is accepted")
	check(await step()=="","guide ends after the first sale")
	g.state.served=0;g.state.day=2
	check(await step()=="","guide only on day one")
	f.queue_free();await process_frame
	print("FIRST DAY GUIDE RESULT: %d passed, %d failed"%[passed,failed])
	quit(1 if failed else 0)
