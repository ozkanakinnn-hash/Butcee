extends "res://scripts/ui/playfield.gd"
## Reuses the game's actual waffle renderer, not an AI or placeholder food image.
const DIM:=Vector2(1080,1080)
var poster_kind:="waffle"
var poster_data:Dictionary={}
var poster_title:=""
func setup(m:RefCounted,kind:String,data:Dictionary,title_:String)->void:
	game=m;poster_kind=kind;poster_data=data.duplicate(true);poster_title=title_
	size=DIM;input_enabled=false;set_process(false);mouse_filter=Control.MOUSE_FILTER_IGNORE
	queue_redraw()
func poster_text(value:String,y:float,fs:int,col:Color=Color("fff2db"))->void:
	var font:=ThemeDB.fallback_font
	while fs>28 and font.get_string_size(value,HORIZONTAL_ALIGNMENT_LEFT,-1,fs).x>960:fs-=2
	draw_string(font,Vector2(60,y),value,HORIZONTAL_ALIGNMENT_CENTER,960,fs,col)
func _draw()->void:
	if game==null:return
	draw_rect(Rect2(Vector2.ZERO,DIM),Color("6c3524"))
	draw_rect(Rect2(24,24,1032,1032),Color("a86a37"))
	draw_rect(Rect2(35,35,1010,1010),Color("48281d"))
	var logo:=Brand.logo(str(game.state.language))
	Art.fit_region(self,logo,Rect2(Vector2.ZERO,logo.get_size()),Rect2(400,40,280,145))
	poster_text(poster_title,221,52)
	if poster_kind=="waffle":
		draw_circle(Vector2(540,570),358,Color("e9c89d"))
		draw_circle(Vector2(540,570),335,Color("fff2da"))
		draw_plate_food(poster_data,Vector2(540,570),600)
		poster_text(t("Benim waffle'ım","My waffle"),975,45)
	elif poster_kind=="score":
		poster_text("%s %s" % [t("Gün","Day"),poster_data.get("day",1)],342,58)
		poster_text("%s %s G" % [t("Satış","Sales"),poster_data.get("sales",0)],500,68,Color("ffe49e"))
		poster_text("%s %s" % [t("Teslimat","Served"),poster_data.get("served",0)],625,60,Color("a3e5ab"))
		poster_text("%s %s%%" % [t("Memnuniyet","Satisfaction"),poster_data.get("satisfaction",0)],735,48)
		poster_text("120 s • "+t("Kişisel rekor","Personal best"),925,44)
	else:
		poster_text(t("İlk gün → Bugün","First day → Today"),345,58)
		poster_text("%s 1 → %s" % [t("Demir","Irons"),2 if game.owned("second_iron") else 1],488,56)
		poster_text("%s 1 → %s" % [t("Tabak","Plates"),2 if game.owned("second_plate") else 1],610,56)
		poster_text("%s 0 → %s" % [t("Geliştirmeler","Upgrades"),game.state.upgrades.size()],733,56)
		poster_text("%s %d" % [t("Gün","Day"),game.state.day],925,49,Color("ffce79"))
