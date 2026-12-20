extends SceneTree
const Model = preload("res://scripts/core/game_state.gd")
const Field = preload("res://scripts/ui/playfield.gd")
var passed := 0
var failed := 0
var field: Control
var game: RefCounted
func _initialize() -> void:
	call_deferred("run")

func check(ok: bool, title: String) -> void:
	if ok:
		passed += 1
		print("PASS: ",title)
	else:
		failed += 1
		printerr("FAIL: ",title)

func center(kind: String,id: Variant) -> Vector2:
	for zone in field.zones:
		if zone.kind==kind and zone.id==id:
			return zone.rect.get_center()
	return Vector2(-100,-100)

func tap(kind: String,id: Variant) -> void:
	var p:=center(kind,id)
	field.press(p,3)
	field.release(p,3)

func drag(a: String,a_id: Variant,b: String,b_id: Variant) -> void:
	var start:=center(a,a_id)
	var end:=center(b,b_id)
	field.press(start,3)
	field.move(start.lerp(end,0.5),3)
	field.release(end,3)

func redraw() -> void:
	field.queue_redraw()
	await process_frame
	await process_frame

func run() -> void:
	game=Model.new(55)
	game.start_day()
	field=Field.new()
	root.add_child(field)
	field.size=Vector2(1800,840)
	field.configure(game)
	await redraw()
	check(field.zones.size()>=11,"scene produces live hit regions")
	check(Field.SPRITES.get_width()>1000 and _alpha_of(Field.SPRITES)!=Image.ALPHA_NONE,"transparent sprite atlas available")
	check(Field.BACKGROUND.get_width()>1500,"original scene background available")
	check(center("ingredient","kiwi").x<0,"locked ingredient cannot receive input")
	var bowl:=center("bowl",0)
	field.press(bowl,3)
	field.move(bowl+Vector2(25,25),3)
	field.move(bowl+Vector2(-25,25),3)
	field.release(bowl,3)
	check(game.state.batter==1,"stir gesture creates one batter")
	tap("bowl",0)
	check(game.state.batter==2,"tap alternate creates batter")
	drag("bowl",0,"iron",0)
	check(game.state.batter==1 and game.state.irons[0].phase=="batter","drag pour performs one transaction")
	drag("bowl",0,"iron",0)
	check(game.state.batter==1,"occupied iron rejects duplicate batter")
	tap("iron",0)
	check(game.state.irons[0].phase=="cooking","tap initiates timed cook")
	drag("iron",0,"plate",0)
	check(not game.state.plates[0].base,"raw waffle rejected on drag")
	game.tick(10)
	game.tick(Model.ARRIVAL_SECONDS)
	await redraw()
	drag("iron",0,"plate",0)
	check(game.state.plates[0].base and game.state.irons[0].phase=="empty","ideal waffle drag onto plate")
	await redraw()
	var order: Dictionary=game.state.orders[0]
	var rec: Dictionary=game.recipe(order.recipe)
	for ingredient_id in rec.items:
		var old_stock: int=game.state.stock[ingredient_id]
		drag("ingredient",ingredient_id,"plate",0)
		check(game.state.stock[ingredient_id]==old_stock-1 and ingredient_id in game.state.plates[0].items,"drag topping "+ingredient_id)
		drag("ingredient",ingredient_id,"plate",0)
		check(game.state.stock[ingredient_id]==old_stock-1,"duplicate topping not spent "+ingredient_id)
	var old_gold: int=game.state.gold
	drag("plate",0,"order",int(order.id))
	check(game.state.cash_due==0 and game.state.served==1,"exact order drag serves before payment")
	game.tick(Model.PAYMENT_DELAY);field.observe(Model.PAYMENT_DELAY);await redraw()
	check(game.state.cash_due==0 and game.state.gold>=old_gold+int(rec.price),"meal payment reaches counter")
	tap("cash",0)
	check(game.state.gold>=old_gold+int(rec.price) and game.state.cash_due==0,"cash tap deposits earned payment")
	check(not game.state.plates[0].base,"plate clears after successful service")
	drag("plate",0,"order",int(order.id))
	check(game.state.served==1,"repeat drop cannot pay again")
	await redraw()
	var fruit: String="strawberry"
	game.state.stock[fruit]=0
	await redraw()
	var fruit_center:=center("ingredient",fruit)
	field.press(fruit_center-Vector2(35,0),3)
	field.move(fruit_center,3)
	field.release(fruit_center+Vector2(35,0),3)
	check(game.board_id()==fruit and game.state.fruit_work[fruit]==0,"swipe across fruit loads raw fruit")
	for n in range(3):tap("cut_board",0)
	check(game.state.stock[fruit]==0 and game.fruit_ready(),"three cut movements still need transfer")
	drag("cut_board",0,"ingredient",fruit)
	check(game.state.stock[fruit]==1 and game.board_id().is_empty(),"tap transfer restocks exactly one portion")
	field.press(bowl,3)
	field.cancel(3)
	field.release(bowl,3)
	check(game.state.batter==1,"cancelled touch does not transact")
	field.press(bowl,3)
	field.press(bowl,4)
	field.release(bowl,4)
	field.release(bowl,3)
	check(game.state.batter==2,"secondary pointer ignored")
	var invalid:=Vector2(-200,-200)
	field.press(bowl,3)
	field.release(invalid,3)
	check(game.state.batter==2,"drop outside is non-destructive")
	game.state.phase="summary"
	tap("bowl",0)
	check(game.state.batter==2,"input outside active day ignored")
	game.state.phase="shop"
	game.state.day=21
	game.state.gold=99999
	for id in ["kiwi","fast_cook","second_iron","second_plate","white_choc","blueberry","auto_batter","auto_cook","auto_fruit"]:
		game.buy(id,"gold")
	game.start_day()
	for i in range(20):
		game.tick(1.0)
	await redraw()
	check(center("iron",1).x>0 and center("plate",1).x>0,"upgraded second iron and plate have hit regions")
	check(center("ingredient","kiwi").x>0 and center("ingredient","blueberry").x>0,"upgraded ingredients unlocked graphically")
	check(game.state.irons[0].phase=="ready" and game.state.irons[1].phase=="ready","auto cook reflected in live field")
	for ratio in [Vector2(1800,840),Vector2(2100,840),Vector2(1380,1000)]:
		field.size=ratio
		await redraw()
		var contained:=true
		for z in field.zones:
			var p:Vector2=field.offset+z.rect.position*field.field_scale
			var end:Vector2=field.offset+z.rect.end*field.field_scale
			contained=contained and p.x>=-1 and p.y>=-1 and end.x<=ratio.x+1 and end.y<=ratio.y+1
		check(contained,"all interactive regions fit "+str(ratio))
	field.queue_free()
	await process_frame
	print("PLAYFIELD RESULT: ",passed," passed, ",failed," failed")
	quit(0 if failed==0 else 1)


# VRAM-compressed (ASTC/BPTC) imports must be decompressed before alpha inspection.
func _alpha_of(texture:Texture2D)->int:
	var img:=texture.get_image()
	if img.is_compressed():img.decompress()
	return img.detect_alpha()
