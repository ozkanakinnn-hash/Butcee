extends SceneTree
const Brand=preload("res://scripts/ui/brand.gd")
const Intro=preload("res://scripts/ui/studio_intro.gd")
const IntroScene=preload("res://scenes/studio_intro.tscn")
var passed:=0
var failed:=0
func check(ok:bool,description:String)->void:
	if ok:passed+=1
	else:failed+=1;printerr("FAIL: ",description)
func _initialize()->void:call_deferred("run")
func run()->void:
	check(Brand.title("tr")=="Waffle Ustası","Turkish title")
	check(Brand.title("en")=="Waffle Master","international title")
	check(Brand.logo("tr")!=Brand.logo("en"),"separate approved logo textures")
	for lang in ["en","es","de","fr","pt_BR","ar"]:
		check(Brand.logo(lang)==Brand.GLOBAL and Brand.title(lang)=="Waffle Master","international branding "+lang)
	check(Brand.TURKISH.get_width()>500 and Brand.GLOBAL.get_width()>500,"high resolution logo resources")
	check(Brand.default_language("tr_TR")=="tr","Turkish device locale")
	check(Brand.default_language("pt-BR")=="pt_BR","Brazilian Portuguese locale")
	check(Brand.default_language("ja_JP")=="en","unsupported locale fallback")
	check(ProjectSettings.get_setting("application/run/main_scene")=="res://scenes/studio_intro.tscn","custom startup scene")
	check(ProjectSettings.get_setting("application/boot_splash/show_image")==false,"disable Godot logo")
	check(Intro.STUDIO=="Akın AI Games","publisher branding")
	check(ResourceLoader.exists(Intro.TARGET),"intro target available")
	var intro:=IntroScene.instantiate()
	intro.auto_advance=false
	root.add_child(intro)
	await process_frame
	check(is_instance_valid(intro) and not intro.advancing,"intro display")
	intro.queue_free()
	await process_frame
	print("BRANDING RESULT: ",passed," passed, ",failed," failed")
	quit(1 if failed else 0)
