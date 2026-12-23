extends SceneTree
## AdMob eklentisinin Xcode proje yamasını (Google Swift paketleri) doğrudan uygular.
func _initialize()->void:
	load("res://addons/admob/internal/services/pbxproj_service.gd").patch(OS.get_cmdline_user_args()[0])
	quit()
