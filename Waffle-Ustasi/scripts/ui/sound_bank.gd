extends Node
## Offline original music, recorded CC0 foley and Turkish character dialogue.
## Small mono PCM streams are generated once, then reused.
const RATE := 24000
const MIX_BUS:="WaffleMix"
var effects: Dictionary={}
var sync_effects:Dictionary={}
var kitchen_players:Array[AudioStreamPlayer]=[]
var next_kitchen_player:=0
var ready_player:AudioStreamPlayer
var security_player:AudioStreamPlayer
var alarm_play_count:=0
const KITCHEN_KEYS=["mix","pour","slice","topping","spread","pack","clean","special","lid_open","lid_close","plate_land","serve_land","drink","sundae"]
const MAX_KITCHEN_PLAYERS:=3
var voice_cache:Dictionary={}
var persona_index:Dictionary={}
var voice_remaining:float=0.0
const MAX_VOICES_CACHED:=5
var player: AudioStreamPlayer
var music_player: AudioStreamPlayer
var music_fade_player: AudioStreamPlayer
var music_channels:Dictionary={}
var cash_player:AudioStreamPlayer
var preview_player: AudioStreamPlayer
var stage4_index:Dictionary={}
var global_index:Dictionary={}
var music_mode:="menu"
var rush_hold:=0.0
var calm_hold:=0.0
var crossfade:=1.0
var mix_duck:=0.0
var voice_priority:=0
var last_foley:Dictionary={}
const CROSSFADE_SECONDS:=1.25
const RUSH_HOLD:=1.5
const CALM_HOLD:=3.0
const MUSIC_LOOP_SECONDS:=32.0

var voice_player: AudioStreamPlayer
var cooking_player: AudioStreamPlayer
var warning_player: AudioStreamPlayer
var bite_player: AudioStreamPlayer
var voice_enabled:=false
var sfx_muted:=false
var music_muted:=false
var voice_muted:=false
var cooking:=false
var sound_enabled:=true
var music_enabled:=true
var music_suspended:=false
var music_base_db:=-22.0
var service_music:=false
var theme_tracks:Dictionary={}
var shutting_down:=false


func _ready() -> void:
	player=AudioStreamPlayer.new();add_child(player)
	player.volume_db=-11.0
	music_player=AudioStreamPlayer.new();add_child(music_player)
	music_player.volume_db=-22.0
	music_fade_player=AudioStreamPlayer.new();add_child(music_fade_player)
	music_fade_player.volume_db=-80.0
	var rush_player:=AudioStreamPlayer.new();add_child(rush_player)
	rush_player.volume_db=-80.0
	music_channels={"menu":music_player,"service":music_fade_player,"rush":rush_player}
	cash_player=AudioStreamPlayer.new();add_child(cash_player)
	preview_player=AudioStreamPlayer.new();add_child(preview_player)
	preview_player.finished.connect(stop_theme_preview)
	voice_player=AudioStreamPlayer.new();add_child(voice_player)
	cooking_player=AudioStreamPlayer.new();add_child(cooking_player)
	bite_player=AudioStreamPlayer.new();add_child(bite_player)
	warning_player=AudioStreamPlayer.new();add_child(warning_player)
	ready_player=AudioStreamPlayer.new();add_child(ready_player)
	security_player=AudioStreamPlayer.new();add_child(security_player)
	for i in range(MAX_KITCHEN_PLAYERS):
		var channel:=AudioStreamPlayer.new()
		add_child(channel)
		kitchen_players.append(channel)
	# Independent channels can overlap. Route only this game's audio through
	# one shared peak limiter instead of raising the Master output/clipping.
	for channel in [player,cash_player,preview_player,voice_player,cooking_player,bite_player,warning_player,ready_player,security_player]+music_channels.values()+kitchen_players:
		channel.bus=MIX_BUS if ensure_mix_bus()>=0 else "Master"
	persona_index=JSON.parse_string(FileAccess.get_file_as_string("res://data/voice_personas.json"))
	var index:Variant=JSON.parse_string(FileAccess.get_file_as_string("res://data/voice_stage4.json")) if FileAccess.file_exists("res://data/voice_stage4.json") else {}
	stage4_index=index if index is Dictionary else {}
	var g:Variant=JSON.parse_string(FileAccess.get_file_as_string("res://data/voice_global.json")) if FileAccess.file_exists("res://data/voice_global.json") else {}
	global_index=g if g is Dictionary else {}
	if DisplayServer.get_name()=="headless":return
	prepare()

## The same deterministic sounds, generated once by tools/bake_synth_audio.gd.
## Loading them avoids seconds of per-sample GDScript work on the phone's main
## thread at launch (Android "not responding"). Falls back to live synthesis.
const STABLE_FPS:=30
const BAKED_DIR:="res://assets/audio/synth/"
const FOLEY_KEYS:=["tap","mix","pour","cook","ready","topping","cash","error","gift","slice","bite","alarm","support","order_warning","spread","pack","clean","special","lid_open","lid_close","plate_land","serve_land","drink","sundae"]
static func baked(name:String,fallback:Callable)->AudioStreamWAV:
	var path:=BAKED_DIR+name+".res"
	if ResourceLoader.exists(path):
		var stream:Resource=load(path)
		if stream is AudioStreamWAV and not (stream as AudioStreamWAV).data.is_empty():return safe_loop(stream)
	return safe_loop(fallback.call())

## Godot's WAV mixer reads the sample AT loop_end (inclusive) and keeps no padding
## after the data. A loop_end equal to the frame count therefore reads one frame
## past the buffer; on Android a large buffer ends at a guard page and the audio
## thread dies with SIGSEGV when the music reaches its loop point. Make sure the
## frame at loop_end exists by appending a copy of the loop-start frame
## (seamless, since playback jumps there next anyway).
static func safe_loop(stream:AudioStreamWAV)->AudioStreamWAV:
	if stream==null or stream.loop_mode==AudioStreamWAV.LOOP_DISABLED:return stream
	if stream.format!=AudioStreamWAV.FORMAT_16_BITS and stream.format!=AudioStreamWAV.FORMAT_8_BITS:return stream
	var frame_bytes:=(2 if stream.format==AudioStreamWAV.FORMAT_16_BITS else 1)*(2 if stream.stereo else 1)
	var data:=stream.data
	var frames:=data.size()/frame_bytes
	if frames<=0:return stream
	if stream.loop_end>frames:stream.loop_end=frames
	if stream.loop_end<=frames-1:return stream
	var start:=clampi(stream.loop_begin,0,frames-1)*frame_bytes
	data.append_array(data.slice(start,start+frame_bytes))
	stream.data=data
	return stream

static func ensure_mix_bus()->int:
	var index:=AudioServer.get_bus_index(MIX_BUS)
	if index>=0:return index
	AudioServer.add_bus()
	index=AudioServer.bus_count-1
	AudioServer.set_bus_name(index,MIX_BUS)
	AudioServer.set_bus_send(index,"Master")
	var limiter:=AudioEffectHardLimiter.new()
	limiter.ceiling_db=-1.5
	limiter.release=0.12
	AudioServer.add_bus_effect(index,limiter)
	return index

func prepare() -> void:
	if not effects.is_empty():return
	# No raw foley or high-frequency noise loops: each kitchen action is a
	# deliberately short, band-limited original sound with a smooth envelope.
	for key in FOLEY_KEYS:
		effects[key]=baked("foley_"+key,make_soft_foley.bind(key))
		sync_effects[key]=effects[key]
	cooking_player.stream=effects["cook"]
	cash_player.stream=effects["cash"]
	bite_player.stream=effects["bite"]
	warning_player.stream=effects["order_warning"]
	ready_player.stream=effects["ready"]
	security_player.stream=effects["alarm"]
	for mode in ["menu","service","rush"]:
		var path:String="res://assets/audio/cafe/music_"+str(mode)+".ogg"
		var track:AudioStream=load(path) if ResourceLoader.exists(path) else baked("music_"+mode,make_music.bind(mode!="menu",mode=="rush"))
		if track is AudioStreamOggVorbis:track.loop=true
		theme_tracks[mode]=track
		music_channels[mode].stream=track
	music_player=music_channels[music_mode]
	if DisplayServer.get_name()!="headless" and music_enabled and not music_muted and not music_suspended:music_player.play()

func set_service_music(active:bool)->void:
	if service_music==active:return
	service_music=active
	rush_hold=0.0;calm_hold=0.0
	if active:stop_theme_preview()
	select_music("service" if active else "menu")

func update_intensity(pressure:float,delta:float)->void:
	if not service_music or music_suspended:return
	if music_mode!="rush":
		rush_hold=rush_hold+delta if pressure>=0.68 else 0.0
		if rush_hold>=RUSH_HOLD:
			calm_hold=0.0;select_music("rush")
	else:
		calm_hold=calm_hold+delta if pressure<=0.40 else 0.0
		if calm_hold>=CALM_HOLD:
			rush_hold=0.0;select_music("service")

func update_countdown(_remaining:float,delta:float)->void:
	var speed:=1.0
	for channel in [music_player,music_fade_player]:
		if is_instance_valid(channel):channel.pitch_scale=move_toward(channel.pitch_scale,speed,delta*1.8)

func select_music(mode:String)->void:
	if music_mode==mode or not mode in ["menu","service","rush"]:return
	music_mode=mode
	if not is_instance_valid(music_player) or not theme_tracks.has(mode):return
	var phase:=fposmod(music_player.get_playback_position(),maxf(0.01,music_player.stream.get_length())) if music_player.playing else 0.0
	var next:AudioStreamPlayer=music_channels[mode]
	if music_fade_player!=next and music_fade_player.playing:music_fade_player.stop()
	var old:=music_player
	music_player=next
	music_fade_player=old
	music_player.stream_paused=music_suspended
	if mode=="menu":music_player.pitch_scale=1.0
	crossfade=0.0
	music_player.volume_db=-80.0
	if DisplayServer.get_name()!="headless" and music_enabled and not music_muted and not music_suspended and not preview_player.playing:
		if not music_player.playing:music_player.play(phase)
	else:
		if music_fade_player.playing:music_fade_player.stop()
		if music_player.playing:music_player.stop()
		crossfade=1.0

func start_theme_preview(locale:String="tr")->bool:
	if music_suspended or not music_enabled or music_muted or service_music:return false
	music_player.stop();music_fade_player.stop()
	preview_player.stream=theme_tracks.get("menu")
	preview_player.volume_db=music_base_db
	if DisplayServer.get_name()!="headless":preview_player.play()
	return true

func stop_theme_preview()->void:
	if not is_instance_valid(preview_player):return
	var was_playing:=preview_player.stream!=null
	if not was_playing:return
	if preview_player.playing:preview_player.stop()
	preview_player.stream=null
	if was_playing and not music_suspended and music_enabled and not music_muted and music_player.stream!=null and DisplayServer.get_name()!="headless":
		music_player.play()
		crossfade=1.0

static func service_pressure(ready:int,urgent:int,cooking_count:int)->float:
	return clampf(float(ready)*0.16+float(urgent)*0.13+float(cooking_count)*0.075,0.0,1.0)

func apply_settings(sfx: bool, music: bool) -> void:
	sound_enabled=sfx;music_enabled=music
	if not is_instance_valid(music_player):return
	if not sound_enabled or sfx_muted:stop_effects()
	if not music_enabled or music_muted:
		music_player.stop();music_fade_player.stop();stop_theme_preview()
	elif DisplayServer.get_name()!="headless" and not music_suspended and not music_player.playing and not preview_player.playing and music_player.stream!=null:music_player.play()

func apply_preferences(e: Dictionary) -> void:
	sfx_muted=float(e.sfx_volume)<=0.0
	music_muted=float(e.music_volume)<=0.0
	voice_muted=float(e.voice_volume)<=0.0
	apply_settings(e.sound,e.music)
	voice_enabled=false
	if not is_instance_valid(voice_player):return
	player.volume_db=linear_to_db(maxf(0.0001,float(e.sfx_volume)/100.0)*0.65)
	cash_player.volume_db=player.volume_db
	cooking_player.volume_db=player.volume_db-20.0
	bite_player.volume_db=player.volume_db-3.0
	warning_player.volume_db=player.volume_db-5.0
	ready_player.volume_db=player.volume_db-5.0
	security_player.volume_db=player.volume_db-1.5
	for channel in kitchen_players:channel.volume_db=player.volume_db-8.0
	music_base_db=linear_to_db(maxf(0.0001,float(e.music_volume)/100.0)*0.24)
	music_player.volume_db=music_base_db
	preview_player.volume_db=music_base_db
	voice_player.volume_db=linear_to_db(maxf(0.0001,float(e.voice_volume)/100.0)*0.8)
	if not voice_enabled or voice_muted:
		voice_player.stop()
		voice_remaining=0.0
		voice_priority=0
	if not sound_enabled:cooking_player.stop()
	# One fixed, steady frame rate for every device (no FPS menu): lighter GPU load.
	Engine.max_fps=STABLE_FPS

func set_cooking(active: bool) -> void:
	cooking=active
	if not is_instance_valid(cooking_player):return
	if not active or not sound_enabled or sfx_muted or music_suspended:
		if cooking_player.playing:cooking_player.stop()
	elif DisplayServer.get_name()!="headless" and not cooking_player.playing and cooking_player.stream!=null:cooking_player.play()

func play_voice(category: String, variant: int, urgent: bool, english: bool, profile:String="adult_m") -> void:
	if DisplayServer.get_name()=="headless" or english or not voice_enabled or voice_muted or music_suspended or not is_instance_valid(voice_player):return
	if voice_player.playing and not urgent:return
	var spoken_category:=category if category in ["regular","happy","impatient","leave","wrong","hurry","payment"] else "regular"
	var clip:Dictionary=persona_index.get(profile,{}).get("clips",{}).get(spoken_category,{})
	var path:="res://assets/audio/voice/personas/%s.ogg" % profile
	if category in ["thief","support","help"] or clip.is_empty() or not ResourceLoader.exists(path):
		path="res://assets/audio/voice/%s_%d.ogg" % [category,variant]
		clip={}
	if not ResourceLoader.exists(path):return
	if not voice_cache.has(path):
		if voice_cache.size()>=MAX_VOICES_CACHED:voice_cache.erase(voice_cache.keys()[0])
		voice_cache[path]=load(path)
	voice_player.stop()
	voice_player.stream=voice_cache[path]
	voice_player.pitch_scale=1.0
	voice_priority=3 if urgent else 1
	voice_remaining=float(clip.get("duration",0))
	voice_player.play(float(clip.get("start",0)))

func persona_clip(persona:String,event:String,english:bool)->Dictionary:
	return locale_clip(persona,event,"en" if english else "tr")

func locale_clip(persona:String,event:String,locale:String)->Dictionary:
	var source:Dictionary=stage4_index if locale in ["tr","en"] else global_index
	var bank:Dictionary=source.get("profiles",{}).get(persona,{}).get(locale,{})
	var clip:Dictionary=bank.get("clips",{}).get(event,{})
	if clip.is_empty():return {}
	return clip.merged({"path":bank.path})

func play_persona_voice(persona:String,event:String,urgent:bool,english:bool)->void:
	play_localized_voice(persona,event,urgent,"en" if english else "tr")

func play_localized_voice(persona:String,event:String,urgent:bool,locale:String)->void:
	if DisplayServer.get_name()=="headless" or not voice_enabled or voice_muted or music_suspended or not is_instance_valid(voice_player):return
	var priority:=2 if urgent else 1
	if voice_player.playing and priority<=voice_priority:return
	var clip:=locale_clip(persona,event,locale)
	if clip.is_empty():return
	var path:String=clip.path
	if not ResourceLoader.exists(path):return
	if not voice_cache.has(path):
		if voice_cache.size()>=MAX_VOICES_CACHED:voice_cache.erase(voice_cache.keys()[0])
		voice_cache[path]=load(path)
	voice_player.stop()
	voice_player.stream=voice_cache[path]
	voice_player.pitch_scale=1.0
	voice_priority=priority
	voice_remaining=float(clip.duration)
	voice_player.play(float(clip.start))

func _process(delta:float) -> void:
	if is_instance_valid(music_player) and is_instance_valid(voice_player) and not music_suspended:
		var duck:=6.0 if voice_player.playing or security_player.playing else 3.0 if warning_player.playing else 0.0
		mix_duck=lerpf(mix_duck,duck,1.0-exp(-9.0*maxf(0.0,delta)))
		crossfade=minf(1.0,crossfade+maxf(delta,0.0)/CROSSFADE_SECONDS)
		var base:=music_base_db-mix_duck
		music_player.volume_db=base+linear_to_db(maxf(0.0001,sin(crossfade*PI*0.5)))
		music_fade_player.volume_db=base+linear_to_db(maxf(0.0001,cos(crossfade*PI*0.5)))
		if crossfade>=1.0 and music_fade_player.playing:music_fade_player.stop()
	if voice_remaining>0:
		voice_remaining=maxf(0.0,voice_remaining-delta)
		if voice_remaining<=0 and is_instance_valid(voice_player):voice_player.stop();voice_priority=0

func suspend(suspend_audio: bool) -> void:
	if music_suspended==suspend_audio:return
	music_suspended=suspend_audio
	if not is_instance_valid(music_player):return
	music_player.stream_paused=suspend_audio
	music_fade_player.stream_paused=suspend_audio
	if suspend_audio:
		stop_theme_preview();stop_effects();voice_player.stop();voice_remaining=0.0;voice_priority=0
	elif DisplayServer.get_name()!="headless" and music_enabled and not music_muted and not music_player.playing and not preview_player.playing and music_player.stream!=null:music_player.play()

func stop_effects()->void:
	for channel in [player,cash_player,cooking_player,bite_player,warning_player,ready_player,security_player]:
		if is_instance_valid(channel) and channel.playing:channel.stop()
	for channel in kitchen_players:
		if channel.playing:channel.stop()

func shutdown()->void:
	if shutting_down:return
	shutting_down=true
	# Pause is intentionally reversible; final teardown must actually stop
	# the loop and detach all streams, including pending voice playback.
	music_suspended=true
	cooking=false
	voice_remaining=0.0
	for channel in [player,cash_player,preview_player,voice_player,cooking_player,bite_player,warning_player,ready_player,security_player]+music_channels.values()+kitchen_players:
		if is_instance_valid(channel):
			channel.stop()
			channel.stream=null
	effects.clear()
	sync_effects.clear()
	voice_cache.clear()
	theme_tracks.clear()

func _exit_tree()->void:
	shutdown()

func kitchen_channel()->AudioStreamPlayer:
	# Preserve other in-flight preparation sounds, with a fixed ceiling.
	for channel in kitchen_players:
		if not channel.playing:return channel
	# Skip a cosmetic effect instead of replacing an occupied native stream.
	return null

func play_event(key: String) -> void:
	if DisplayServer.get_name()=="headless" or not sound_enabled or sfx_muted or music_suspended or not is_instance_valid(player) or not effects.has(key):return
	var stream:AudioStream=sync_effects.get(key,effects[key])
	# Contact clips are triggered by impact/gesture cues, not by transaction time.
	# A deterministic small pitch variation avoids identical repeated strikes.
	var pitch:=1.0
	if key in KITCHEN_KEYS:
		var turn:=int(last_foley.get(key,0))+1
		last_foley[key]=turn
		pitch=[0.97,1.025,1.0,1.045,0.985][turn%5]
	if key=="alarm":
		if not security_player.playing:
			alarm_play_count+=1
			security_player.play()
	elif key=="order_warning":
		if not warning_player.playing:warning_player.play()
	elif key=="ready":
		if not ready_player.playing:ready_player.play()
	elif key=="bite":
		if not bite_player.playing:bite_player.play()
	elif key=="cash":
		if not cash_player.playing:cash_player.play()
	elif key in KITCHEN_KEYS:
		var channel:=kitchen_channel()
		if is_instance_valid(channel):
			if channel.stream!=stream:channel.stream=stream
			channel.pitch_scale=pitch;channel.play()
	else:
		# Duplicate settlement cues can arrive while the same clip is active.
		# Do not detach/restart the underlying native playback unnecessarily.
		if player.playing:return
		if player.stream!=stream:player.stream=stream
		player.play()

static func make_soft_foley(key:String)->AudioStreamWAV:
	# Warm, low-passed resonances rather than white noise. Smooth boundaries
	# prevent click artifacts; the only continuous kitchen bed is very quiet.
	var duration:float={"mix":0.68,"pour":0.66,"cook":1.0,"slice":0.18,"spread":0.52,"pack":0.32,"drink":0.72,"sundae":0.66,"alarm":0.96,"support":0.52,"gift":0.48,"cash":0.36,"ready":0.44,"bite":0.17,"special":0.55}.get(key,0.22)
	var rng:=RandomNumberGenerator.new();rng.seed=19730+key.hash()
	var samples:=PackedFloat32Array();samples.resize(roundi(duration*RATE))
	var low:=0.0
	var body:=0.0
	for i in range(samples.size()):
		var t:=float(i)/RATE
		var u:=t/duration
		low=lerpf(low,rng.randf_range(-1.0,1.0),0.07)
		body=lerpf(body,low,0.12)
		var env:=smoothstep(0.0,0.023,t)*smoothstep(0.0,0.075,duration-t)
		var v:=0.0
		match key:
			"mix":
				var motion:=pow(0.5+0.5*cos(TAU*5.0*t),2.0)
				v=(body*0.39+sin(TAU*96*t)*0.045+sin(TAU*183*t)*0.025)*motion
			"pour":
				var swell:=sin(PI*u)
				v=(body*0.42+sin(TAU*(78*t+24*t*t))*0.045)*swell
			"cook":
				v=0.012*sin(TAU*120*t)+0.005*sin(TAU*240*t)
				env=1.0
			"slice":
				v=(low*0.11+sin(TAU*188*t)*0.12+sin(TAU*345*t)*0.035)*exp(-13*t)
			"spread","clean":
				v=(body*0.30+sin(TAU*112*t)*0.035)*(0.55+0.45*sin(TAU*3*t))
			"pack":
				v=(body*0.20+sin(TAU*145*t)*0.14)*exp(-9*t)+sin(TAU*255*t)*0.04*exp(-16*t)
			"drink","sundae","special":
				var speed:=lerpf(86.0,167.0,sin(PI*u))
				v=(sin(TAU*speed*t)*0.08+sin(TAU*speed*t*2)*0.026+body*0.13)*sin(PI*u)
			"alarm":
				var local:=fmod(t,0.32)
				var f:=523.25 if t<0.32 or t>=0.64 else 659.25
				var bell:=smoothstep(0.0,0.025,local)*exp(-6.0*local)*smoothstep(0.0,0.06,0.32-local)
				v=bell*(0.50*sin(TAU*f*local)+0.10*sin(TAU*2*f*local)+0.035*sin(TAU*3*f*local))
			"cash","ready","gift","support":
				var step:=floori(t/(duration/3.0))
				var local:=fmod(t,duration/3.0)
				var f:float=[392.0,493.88,587.33][mini(2,step)]
				if key=="cash":f*=1.25
				v=(sin(TAU*f*local)*0.23+sin(TAU*2*f*local)*0.045)*smoothstep(0.0,0.014,local)*exp(-12*local)*smoothstep(0.0,0.025,duration/3.0-local)
			"error","order_warning":
				v=(sin(TAU*261.6*t)*0.13+sin(TAU*329.6*t)*0.04)*exp(-6*t)
			"lid_open","lid_close","plate_land","serve_land":
				v=(sin(TAU*182*t)*0.15+sin(TAU*320*t)*0.06+body*0.07)*exp(-14*t)
			"bite":
				v=body*0.12*exp(-13*t)
			_:
				v=(sin(TAU*225*t)*0.10+body*0.10)*exp(-15*t)
		samples[i]=clampf(v*env,-0.75,0.75)
	return pcm(samples,key=="cook")

static func make_contact(key:String)->AudioStreamWAV:
	# Original, deterministic foley-like contact synthesis. The cut recordings
	# remain separate. Soft filtered noise and damped resonances avoid harsh beeps.
	var duration:float={"spread":0.36,"pack":0.22,"clean":0.26,"special":0.20,
		"lid_open":0.18,"lid_close":0.14,"plate_land":0.17,"serve_land":0.20,"topping":0.15}.get(key,0.2)
	var rng:=RandomNumberGenerator.new();rng.seed=75831+key.hash()
	var samples:=PackedFloat32Array();samples.resize(roundi(duration*RATE))
	var slow:=0.0
	for i in range(samples.size()):
		var t:=float(i)/RATE
		var u:=t/duration
		var raw:=rng.randf_range(-1.0,1.0)
		slow=lerpf(slow,raw,0.16)
		var attack:=minf(t/0.006,1.0)
		var fade:=minf(1.0,(duration-t)/0.045)
		var v:=0.0
		match key:
			"spread","clean":v=slow*(0.65+0.35*sin(TAU*8*t))*0.52*pow(1-u,0.6)
			"pack":v=(raw-slow)*0.19*exp(-10*t)+sin(TAU*155*t)*0.11*exp(-18*t)
			"lid_open","lid_close":v=(slow*0.31+sin(TAU*215*t)*0.20+sin(TAU*493*t)*0.12)*exp(-19*t)
			"plate_land","serve_land":v=(sin(TAU*410*t)*0.19+sin(TAU*702*t)*0.08+slow*0.22)*exp(-21*t)
			"special":v=slow*0.35*exp(-12*t)+sin(TAU*(150+90*u)*t)*0.10*(1-u)
			_:v=slow*0.45*exp(-24*t)+sin(TAU*(170-50*u)*t)*0.15*exp(-18*t)
		samples[i]=clampf(v*attack*maxf(0.0,fade),-0.65,0.65)
	return pcm(samples)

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
	return safe_loop(stream)

static func make_effect(key: String) -> AudioStreamWAV:
	var seconds:=0.18
	match key:
		"cook":seconds=0.55
		"cash","ready","gift","alarm","support":seconds=0.45
		"mix","pour":seconds=0.32
		"order_warning":seconds=0.24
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
			"alarm":v=0.28*sin(TAU*(510.0*t+180.0*t*t))*sin(TAU*5.0*t)
			"support":v=0.28*sin(TAU*(440.0 if t<0.2 else 660.0)*t)
			"error":v=0.4*sin(TAU*(210.0*t-80.0*t*t))
			"order_warning":v=0.25*sin(TAU*(720.0 if t<0.12 else 530.0)*t)
			_:v=0.35*sin(TAU*380.0*t)
		samples[i]=v*env
	return pcm(samples)

static func make_music(service:bool=false,rush:bool=false) -> AudioStreamWAV:
	# "Çilekli Sabah" — original 8-bar refrain with pickup, repeated hook,
	# answering phrase and cadence. Two offline arrangements, not a reference song.
	var beat:=0.60
	var melody:=[72,76,79,76,74,77,81,79,72,76,79,76,74,72,69,71,72,76,79,84,83,79,77,74,76,79,81,77,74,71,72,72]
	var roots:=[48,48,48,48,50,50,55,55,48,48,48,48,53,53,55,55,57,57,57,57,55,55,55,55,53,53,53,53,55,55,48,48]
	var samples:=PackedFloat32Array();samples.resize(roundi(float(melody.size())*beat*RATE))
	var frequencies:Array=[]
	var lows:Array=[]
	for n in range(melody.size()):
		frequencies.append(440.0*pow(2.0,(float(melody[n])-69.0)/12.0))
		lows.append(440.0*pow(2.0,(float(roots[n])-69.0)/12.0))
	for i in range(samples.size()):
		var t:=float(i)/RATE
		var n:=mini(melody.size()-1,int(t/beat))
		var local:=fmod(t,beat)
		var envelope:=minf(local/0.018,1.0)*exp(-3.7*local)*minf((beat-local)/0.038,1.0)
		var f:float=frequencies[n]
		var low:float=lows[n]
		var pluck:=sin(TAU*f*local)+0.14*sin(TAU*f*2.0*local)*exp(-8.0*local)
		if service:pluck+=0.16*sin(TAU*f*1.5*local)*exp(-5.0*local)
		if rush:pluck+=0.14*sin(TAU*f*2.0*local)*exp(-12.0*local)
		var chord:=sin(TAU*low*2.0*local)+0.36*sin(TAU*low*3.0*local)
		var bass:=sin(TAU*low*local)
		var kick:=0.12*exp(-22.0*local)*sin(TAU*88.0*local)*minf(local/0.008,1.0) if n%2==0 else 0.0
		var tick:=0.018*exp(-22.0*local)*sin(TAU*440.0*local)*sin(TAU*660.0*local)
		samples[i]=envelope*((0.20 if service else 0.28)*pluck+0.11*bass+0.045*chord)+kick+tick
	return pcm(samples,true)


static func make_batter(key:String)->AudioStreamWAV:
	var duration:=0.72 if key=="pour" else 0.82
	var samples:=PackedFloat32Array()
	samples.resize(roundi(duration*RATE))
	var rng:=RandomNumberGenerator.new();rng.seed=87129
	var low:=0.0
	var slow:=0.0
	for i in range(samples.size()):
		var t:=float(i)/RATE
		var noise:=rng.randf_range(-1.0,1.0)
		low=lerpf(low,noise,0.035)
		slow=lerpf(slow,noise,0.12)
		var env:=minf(1.0,t/0.055)*minf(1.0,(duration-t)/0.09)
		var rhythm:=0.35+0.65*pow(0.5+0.5*sin(TAU*5.5*t),2.0)
		var viscosity:=low*2.1+slow*0.65+sin(TAU*85*t)*0.07
		samples[i]=clampf(env*(viscosity*(rhythm if key=="mix" else 0.8)+(0.15*(noise-slow)*rhythm if key=="mix" else 0.04*slow)),-0.8,0.8)
	return pcm(samples)


