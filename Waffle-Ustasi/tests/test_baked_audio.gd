extends SceneTree
## Baked launch audio must equal the live synthesis and load quickly.
const Sound=preload("res://scripts/ui/sound_bank.gd")
var passed:=0
var failed:=0
func check(ok:bool,label:String)->void:
	if ok:passed+=1;print("PASS: ",label)
	else:failed+=1;printerr("FAIL: ",label)
func same(a:AudioStreamWAV,b:AudioStreamWAV)->bool:
	return a!=null and b!=null and a.data==b.data and a.mix_rate==b.mix_rate and a.format==b.format and a.loop_mode==b.loop_mode and a.loop_end==b.loop_end
func _initialize()->void:
	for key in Sound.FOLEY_KEYS:
		var path:String=Sound.BAKED_DIR+"foley_"+key+".res"
		check(ResourceLoader.exists(path) and same(load(path),Sound.make_soft_foley(key)),"baked foley matches synthesis: "+key)
	for mode in ["menu","service","rush"]:
		var path:String=Sound.BAKED_DIR+"music_"+mode+".res"
		var stream:AudioStreamWAV=load(path) if ResourceLoader.exists(path) else null
		check(same(stream,Sound.make_music(mode!="menu",mode=="rush")),"baked music matches synthesis: "+mode)
		check(stream!=null and stream.loop_mode==AudioStreamWAV.LOOP_FORWARD,"music loops: "+mode)
	var t:=Time.get_ticks_msec()
	for key in Sound.FOLEY_KEYS:Sound.baked("foley_"+key,func():return null)
	for mode in ["menu","service","rush"]:Sound.baked("music_"+mode,func():return null)
	var elapsed:=Time.get_ticks_msec()-t
	print("baked load ms=",elapsed)
	check(elapsed<250,"all launch audio loads without live synthesis")
	print("BAKED AUDIO RESULT: ",passed," passed, ",failed," failed")
	quit(1 if failed else 0)
