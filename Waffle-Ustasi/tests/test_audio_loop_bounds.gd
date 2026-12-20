extends SceneTree
## Regression: 1.0.14 crashed on Android (SIGSEGV in the AudioTrack thread)
## because looped WAV music had loop_end == frame count; Godot's mixer reads
## the frame at loop_end, one frame past the buffer.
const Sound=preload("res://scripts/ui/sound_bank.gd")
var passed:=0
var failed:=0
func check(ok:bool,label:String)->void:
	if ok:passed+=1
	else:failed+=1;print("FAIL: ",label)
func frames(s:AudioStreamWAV)->int:
	return s.data.size()/((2 if s.format==AudioStreamWAV.FORMAT_16_BITS else 1)*(2 if s.stereo else 1))
func _initialize()->void:
	for mode in ["menu","service","rush"]:
		var baked:AudioStreamWAV=Sound.baked("music_"+mode,Sound.make_music.bind(mode!="menu",mode=="rush"))
		check(baked.loop_mode==AudioStreamWAV.LOOP_FORWARD,mode+" loops")
		check(baked.loop_end<=frames(baked)-1,mode+" loop_end inside data (%d < %d)" % [baked.loop_end,frames(baked)])
		var raw:AudioStreamWAV=load(Sound.BAKED_DIR+"music_"+mode+".res")
		check(raw.loop_end<=frames(raw)-1,mode+" baked file already padded")
	var live:=Sound.make_music(true,false)
	check(live.loop_end<=frames(live)-1,"live synthesis padded")
	var bytes:=live.data
	check(bytes.decode_s16(bytes.size()-2)==bytes.decode_s16(live.loop_begin*2),"pad frame equals loop start (seamless)")
	for key in Sound.FOLEY_KEYS:
		var f:AudioStreamWAV=Sound.baked("foley_"+key,Sound.make_soft_foley.bind(key))
		if f.loop_mode!=AudioStreamWAV.LOOP_DISABLED:check(f.loop_end<=frames(f)-1,key+" loop inside")
	print("AUDIO LOOP BOUNDS RESULT: ",passed," passed, ",failed," failed")
	quit(1 if failed else 0)
