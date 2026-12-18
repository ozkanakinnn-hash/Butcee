extends RefCounted
## Approved art direction layer. Assets are isolated, never a baked gameplay mockup.
const BACKDROP=preload("res://assets/art/premium-background.webp")
const TOOLS=preload("res://assets/art/premium-tools.webp")
const INGREDIENTS=preload("res://assets/art/premium-ingredients.webp")
const CUSTOMERS=preload("res://assets/art/premium-customers.webp")
const EXPRESSIONS=preload("res://assets/art/premium-expressions.webp")
const EXPRESSIONS_REGIONS=[Rect2(19,5,306,316),Rect2(355,7,281,314),Rect2(653,2,316,319),Rect2(3,329,322,317),Rect2(325,328,316,318),Rect2(650,329,323,317),Rect2(28,656,297,315),Rect2(325,655,312,316),Rect2(654,650,315,321),Rect2(4,978,321,317),Rect2(325,975,317,320),Rect2(650,977,323,318)]
const ICONS=preload("res://assets/art/premium-food-icons.webp")
const ICONS_REGIONS=[Rect2(74,58,205,244),Rect2(356,80,249,217),Rect2(664,61,263,248),Rect2(987,88,242,217),Rect2(26,351,281,247),Rect2(344,349,271,249),Rect2(646,362,280,222),Rect2(961,367,289,221)]
const HUD=preload("res://assets/art/premium-hud.webp")
const TOOLS_REGIONS=[Rect2(55,19,259,326),Rect2(398,57,255,281),Rect2(760,13,229,329),Rect2(1111,13,229,329),Rect2(90,363,211,314),Rect2(364,382,336,291),Rect2(700,442,350,177),Rect2(1065,432,319,209),Rect2(7,763,336,235),Rect2(357,759,336,239),Rect2(707,747,336,251),Rect2(1057,747,336,251)]
const INGREDIENTS_REGIONS=[Rect2(11,54,286,228),Rect2(308,56,286,226),Rect2(607,56,286,226),Rect2(904,56,286,226),Rect2(10,334,287,227),Rect2(309,334,287,227),Rect2(607,334,286,227),Rect2(904,334,286,226),Rect2(10,618,287,227),Rect2(308,618,287,227),Rect2(607,618,285,227),Rect2(903,618,287,227)]
const CUSTOMERS_REGIONS=[Rect2(35,7,415,443),Rect2(450,7,450,443),Rect2(900,4,418,446),Rect2(8,450,442,436),Rect2(450,450,438,436),Rect2(900,450,447,436)]
const HUD_REGIONS=[Rect2(39,8,284,342),Rect2(386,55,272,277),Rect2(716,79,313,224),Rect2(1061,89,326,217),Rect2(10,350,330,291),Rect2(350,439,348,182),Rect2(736,379,314,281),Rect2(1050,451,350,156)]
const BIN_IDS=["strawberry","banana","kiwi","blueberry","milk_choc","white_choc","hazelnut","sprinkles","caramel","","dark_choc","pink_cream"]
const CUSTOMER_IDS=["elder_f","young_m","adult_f","adult_m","young_f","elder_m"]
static func draw(canvas:CanvasItem,texture:Texture2D,region:Rect2,target:Rect2,tint:Color=Color.WHITE,stretch:bool=false)->void:
	var dst:=target
	if not stretch:
		var s:=minf(target.size.x/region.size.x,target.size.y/region.size.y)
		var extent:=region.size*s
		dst=Rect2(target.get_center()-extent*0.5,extent)
	canvas.draw_texture_rect_region(texture,dst,region,tint)
static func tool(canvas:CanvasItem,index:int,target:Rect2,tint:Color=Color.WHITE,stretch:bool=false)->void:
	draw(canvas,TOOLS,TOOLS_REGIONS[index],target,tint,stretch)
static func hud(canvas:CanvasItem,index:int,target:Rect2,tint:Color=Color.WHITE,stretch:bool=false)->void:
	draw(canvas,HUD,HUD_REGIONS[index],target,tint,stretch)
static func hud_texture(index:int)->AtlasTexture:
	var t:=AtlasTexture.new()
	t.atlas=HUD;t.region=HUD_REGIONS[index];t.filter_clip=true
	return t
static func customer(canvas:CanvasItem,profile:String,target:Rect2,tint:Color=Color.WHITE,emotion:int=0)->bool:
	var index:=CUSTOMER_IDS.find(profile)
	if index<0:return false
	if emotion==0:draw(canvas,CUSTOMERS,CUSTOMERS_REGIONS[index],target,tint)
	else:draw(canvas,EXPRESSIONS,EXPRESSIONS_REGIONS[index+(6 if emotion>0 else 0)],target,tint)
	return true
static func tray(canvas:CanvasItem,id:String,target:Rect2,stock:int,capacity:int)->bool:
	var i:=BIN_IDS.find(id)
	if i<0:return false
	var ratio:=clampf(float(stock)/maxi(1,capacity),0,1)
	if ratio>=0.999:
		draw(canvas,INGREDIENTS,INGREDIENTS_REGIONS[i],target,Color.WHITE,true)
	else:
		draw(canvas,INGREDIENTS,INGREDIENTS_REGIONS[9],target,Color.WHITE,true)
		if ratio>0.0:
			# Reveal only food inside the rim, with the recessed empty steel still visible.
			var source:Rect2=INGREDIENTS_REGIONS[i]
			var uv:=Rect2(0.09,0.06,0.82*ratio,0.71)
			var src:=Rect2(source.position+source.size*uv.position,source.size*uv.size)
			var dest:=Rect2(target.position+target.size*uv.position,target.size*uv.size)
			draw(canvas,INGREDIENTS,src,dest,Color.WHITE,true)
	return true
static func icon(canvas:CanvasItem,id:String,target:Rect2,tint:Color=Color.WHITE)->bool:
	var i:=BIN_IDS.find(id)
	if i<0 or i>=8:return false
	draw(canvas,ICONS,ICONS_REGIONS[i],target,tint)
	return true
static func preview_recipe(canvas:CanvasItem,items:Array,target:Rect2,tint:Color=Color.WHITE)->bool:
	# Only use a composed recipe texture for an exact ingredient combination.
	# All other recipes retain the original independently drawn ingredient layers.
	var ids:=items.duplicate();ids.sort()
	if ids==["banana","hazelnut","milk_choc","sprinkles","strawberry"]:
		tool(canvas,9,target,tint,true);return true
	if ids==["banana","hazelnut","milk_choc","white_choc"]:
		tool(canvas,10,target,tint,true);return true
	if ids==["blueberry","sprinkles","strawberry","white_choc"]:
		tool(canvas,11,target,tint,true);return true
	return false
