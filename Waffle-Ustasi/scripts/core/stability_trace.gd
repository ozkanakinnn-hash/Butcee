extends RefCounted
## Local bounded lifecycle journal; no identity or network requests.
const LIMIT:=32
var path:String
var entries:Array[String]=[]
var previous:=""
func _init(save_path:String)->void:
	path=save_path+".stability.txt"
	if FileAccess.file_exists(path):
		var f:=FileAccess.open(path,FileAccess.READ)
		if f!=null:
			previous=f.get_buffer(mini(8192,f.get_length())).get_string_from_utf8()
			f.close()
func record(stage:String,day:int,phase:String)->void:
	entries.append("%dms | %s | day=%d | %s" % [Time.get_ticks_msec(),stage,day,phase])
	while entries.size()>LIMIT:entries.pop_front()
	var tmp:=path+".tmp"
	var file:=FileAccess.open(tmp,FileAccess.WRITE)
	if file==null:return
	file.store_string("\n".join(entries))
	file.close()
	DirAccess.rename_absolute(ProjectSettings.globalize_path(tmp),ProjectSettings.globalize_path(path))
func report()->String:
	return "Waffle Ustasi local diagnostics\nPREVIOUS SESSION\n"+previous+"\nCURRENT SESSION\n"+"\n".join(entries)
