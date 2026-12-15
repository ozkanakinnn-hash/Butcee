extends RefCounted
const MODEL = preload("res://scripts/core/game_state.gd")
const PATH := "user://waffle-save.json"
var path: String

func _init(custom_path: String = PATH) -> void:
	path = custom_path

func save(state: Dictionary) -> bool:
	var temp := path + ".tmp"
	var file := FileAccess.open(temp,FileAccess.WRITE)
	if file == null:
		return false
	file.store_string(JSON.stringify(state))
	file.flush()
	file.close()
	var target := ProjectSettings.globalize_path(path)
	var backup := target + ".bak"
	# Keep previous complete file until new content has been closed.
	if not _decode(path).is_empty():
		if DirAccess.copy_absolute(target,backup) != OK:
			return false
	return DirAccess.rename_absolute(ProjectSettings.globalize_path(temp),target) == OK

func _decode(candidate: String) -> Dictionary:
	if not FileAccess.file_exists(candidate):
		return {}
	var json := JSON.new()
	if json.parse(FileAccess.get_file_as_string(candidate)) != OK:
		return {}
	var parsed: Variant = json.data
	if not parsed is Dictionary or int(parsed.get("schema",0)) not in [1,2,MODEL.SCHEMA]:
		return {}
	var defaults: Dictionary = MODEL.new().fresh()
	if int(parsed.schema)<MODEL.SCHEMA:
		for key in defaults:
			if not parsed.has(key):
				parsed[key]=defaults[key]
		if int(parsed.schema)==1:
			for plate in parsed.get("plates",[]):
				if plate is Dictionary:
					plate["kind"]="waffle"
					plate["packed"]=false
		# Backfill historically known unlocks and completed days, not unknown sales.
		if not parsed.get("upgrades",[]) is Array:return {}
		parsed.engagement=defaults.engagement
		parsed.engagement.lifetime.upgrades=parsed.upgrades.size()
		parsed.engagement.lifetime.days=maxi(0,int(parsed.get("day",1))-1+(1 if parsed.get("phase","")=="summary" else 0))
		parsed.schema=MODEL.SCHEMA
	for key in defaults:
		if not parsed.has(key) or typeof(parsed[key]) != typeof(defaults[key]) and not (typeof(parsed[key]) in [TYPE_FLOAT,TYPE_INT] and typeof(defaults[key]) in [TYPE_FLOAT,TYPE_INT]):
			return {}
		if typeof(defaults[key]) == TYPE_INT:
			parsed[key] = int(parsed[key])
	if parsed.gold < 0 or parsed.tokens < 0 or parsed.day < 1 or not parsed.phase in ["day","shop","closing","summary"]:
		return {}
	for key in ["voice","sfx_volume","music_volume","voice_volume","quality"]:
		if not parsed.engagement.has(key):parsed.engagement[key]=defaults.engagement[key]
	if not MODEL.Engagement.validate(parsed.engagement):
		return {}
	return parsed

func load_state() -> Dictionary:
	var primary := _decode(path)
	if not primary.is_empty():
		return primary
	return _decode(path+".bak")

func exists() -> bool:
	return FileAccess.file_exists(path) or FileAccess.file_exists(path+".bak")
