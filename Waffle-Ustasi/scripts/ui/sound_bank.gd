extends Node
## Original synthesized sounds; no external audio files, licenses or network.
## Small mono PCM streams are generated once, then reused.
const RATE := 16000
var effects: Dictionary={}
var player: AudioStreamPlayer
var music_player: AudioStreamPlayer
var sound_enabled:=true
var music_enabled:=true
var music_suspended:=false

func _ready() -> void:
	player=AudioStreamPlayer.new();add_child(player)
	player.volume_db=-11.0
	music_player=AudioStreamPlayer.new();add_child(music_player)
	music_player.volume_db=-22.0
	if DisplayServer.get_name()=="headless":return
	prepare()

func prepare() -> void:
	if not effects.is_empty():return
	for key in ["tap","mix","pour","cook","ready","topping","cash","error","gift"]:
		effects[key]=make_effect(key)
	music_player.stream=make_music()
	if music_enabled and not music_suspended:music_player.play()

func apply_settings(sfx: bool, music: bool) -> void:
	sound_enabled=sfx;music_enabled=music
	if not is_instance_valid(music_player):return
	if not sound_enabled:player.stop()
	if not music_enabled:music_player.stop()
	elif not music_suspended and not music_player.playing and music_player.stream!=null:music_player.play()

func suspend(suspend_audio: bool) -> void:
	music_suspended=suspend_audio
	if not is_instance_valid(music_player):return
	music_player.stream_paused=suspend_audio
	if suspend_audio:player.stop()
	elif music_enabled and not music_player.playing and music_player.stream!=null:music_player.play()

func play_event(key: String) -> void:
	if not sound_enabled or music_suspended or not is_instance_valid(player) or not effects.has(key):return
	player.stream=effects[key];player.play()

static func pcm(samples: PackedFloat32Array, looped: bool=false) -> AudioStreamWAV:
	var bytes:=PackedByteArray()
	bytes.resize(samples.size()*2)
	for i in range(samples.size()):
		bytes.encode_s16(i*2,int(clampf(samples[i],-1.0,1.0)*32760.0))
	var stream:=AudioStreamWAV.new()
	stream.format=AudioStreamWAV.FORMAT_16_BITS;stream.mix_rate=RATE
	stream.stereo=false;stream.data=bytes
	if looped:
		stream.loop_mode=AudioStreamWAV.LOOP_FORWARD
		stream.loop_begin=0;stream.loop_end=samples.size()
	return stream

static func make_effect(key: String) -> AudioStreamWAV:
	var seconds:=0.18
	match key:
		"cook":seconds=0.55
		"cash","ready","gift":seconds=0.45
		"mix","pour":seconds=0.32
	var samples:=PackedFloat32Array()
	samples.resize(roundi(seconds*RATE))
	var rng:=RandomNumberGenerator.new();rng.seed=12345+key.hash()
	for i in range(samples.size()):
		var t:=float(i)/RATE
		var env:=minf(1.0,t/0.008)*pow(maxf(0.0,1.0-t/seconds),1.6)
		var n:=rng.randf_range(-1.0,1.0)
		var v:=0.0
		match key:
			"mix":v=(0.45*n+0.2*sin(TAU*170.0*t))*sin(TAU*11.0*t)
			"pour":v=0.35*n+0.2*sin(TAU*(210.0*t+140.0*t*t))
			"cook":v=0.38*n+0.08*sin(TAU*100.0*t)
			"topping":v=0.45*sin(TAU*(540.0*t-200.0*t*t))+0.1*n
			"cash":v=0.4*sin(TAU*(740.0 if t<0.14 else 990.0)*t)+0.18*sin(TAU*1480.0*t)
			"ready":v=0.38*sin(TAU*(660.0 if t<0.15 else 880.0)*t)
			"gift":v=0.35*sin(TAU*(520.0 if t<0.12 else 650.0 if t<0.24 else 780.0)*t)
			"error":v=0.4*sin(TAU*(210.0*t-80.0*t*t))
			_:v=0.35*sin(TAU*380.0*t)
		samples[i]=v*env
	return pcm(samples)

static func make_music() -> AudioStreamWAV:
	# Original 16-beat mellow loop. Soft plucks, bass and a gentle chord.
	const BEAT:=0.58
	var melody:=[64,67,69,67,62,65,69,65,60,64,67,64,62,65,67,62]
	var bass:=[48,48,48,48,50,50,50,50,53,53,53,53,55,55,55,55]
	var samples:=PackedFloat32Array();samples.resize(roundi(float(melody.size())*BEAT*RATE))
	for i in range(samples.size()):
		var t:=float(i)/RATE
		var beat:=mini(melody.size()-1,int(t/BEAT));var local:=fmod(t,BEAT)
		var env:=minf(local/0.018,1.0)*exp(-5.0*local)*minf((BEAT-local)/0.035,1.0)
		var f:=440.0*pow(2.0,(float(melody[beat])-69.0)/12.0)
		var low:=440.0*pow(2.0,(float(bass[beat])-69.0)/12.0)
		var chord:=440.0*pow(2.0,(float(bass[beat]+7)-69.0)/12.0)
		samples[i]=env*(0.25*sin(TAU*f*local)+0.07*sin(TAU*f*2.0*local)+0.16*sin(TAU*low*local)+0.08*sin(TAU*chord*local))
	return pcm(samples,true)
