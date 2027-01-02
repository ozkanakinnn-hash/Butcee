extends SceneTree
## Closing the game must not crash while the ad library still holds callbacks.
func _initialize()->void:
	if not FileAccess.file_exists("res://addons/admob/plugin.cfg"):
		print("EXIT ADS: SKIP (run tools/install_admob.py --native)");quit(0);return
	var bad:=0
	for turn in 3:
		var out:=[]
		var code:=OS.execute(OS.get_executable_path(),["--headless","--path",ProjectSettings.globalize_path("res://"),"--audio-driver","Dummy","--script","tests/exit_ads_probe.gd"],out,true)
		var text:=str(out[0])
		if code!=0 or not "PROBE refreshed" in text or not "PROBE quit" in text or "ERROR" in text:
			bad+=1;printerr("FAIL: clean exit, code ",code,"\n",text.right(600))
	print("EXIT ADS: ",3-bad,"/3");quit(bad)
