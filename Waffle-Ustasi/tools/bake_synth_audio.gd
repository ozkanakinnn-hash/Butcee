extends SceneTree
## Regenerates res://assets/audio/synth/*.res from SoundBank's deterministic
## synthesis. Run after changing make_soft_foley/make_music:
##   godot --headless --path . --script tools/bake_synth_audio.gd
const Sound=preload("res://scripts/ui/sound_bank.gd")
func _initialize()->void:
	DirAccess.make_dir_recursive_absolute(ProjectSettings.globalize_path(Sound.BAKED_DIR))
	var count:=0
	for key in Sound.FOLEY_KEYS:
		count+=int(ResourceSaver.save(Sound.make_soft_foley(key),Sound.BAKED_DIR+"foley_"+key+".res")==OK)
	for mode in ["menu","service","rush"]:
		count+=int(ResourceSaver.save(Sound.make_music(mode!="menu",mode=="rush"),Sound.BAKED_DIR+"music_"+mode+".res")==OK)
	print("BAKED ",count," of ",Sound.FOLEY_KEYS.size()+3)
	quit(0 if count==Sound.FOLEY_KEYS.size()+3 else 1)
