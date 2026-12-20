extends RefCounted
## Local bounded lifecycle journal and crash report; no identity or network requests.
## The previous session's journal and engine log survive a crash, so the next launch
## can show what happened last and let the player copy it.
const LIMIT:=120
const CLEAN_END:=["background","quit"]
const LOG_TAIL_LINES:=80
var path:String
var entries:Array[String]=[]
var previous:=""
func _init(save_path:String)->void:
	path=save_path+".stability.txt"
	if FileAccess.file_exists(path):
		var f:=FileAccess.open(path,FileAccess.READ)
		if f!=null:
			var length:=f.get_length()
			f.seek(maxi(0,length-16384))
			previous=f.get_buffer(mini(16384,length)).get_string_from_utf8()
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
static func stage_of(line:String)->String:
	var parts:=line.split(" | ")
	return parts[1].strip_edges() if parts.size()>=2 else ""
## True when the previous session ended in the foreground without a clean quit:
## a crash, a freeze the system killed, or an out-of-memory kill.
func previous_crashed()->bool:
	var lines:=previous.strip_edges().split("\n",false)
	if lines.is_empty():return false
	return not stage_of(lines[-1]) in CLEAN_END
## The rotated engine log of the previous run (Godot keeps max_log_files).
static func previous_engine_log()->String:
	var dir:="user://logs"
	if not DirAccess.dir_exists_absolute(dir):return "(no engine log folder)"
	var newest:="";var newest_time:=-1
	for name in DirAccess.get_files_at(dir):
		if name=="godot.log" or not name.ends_with(".log"):continue
		var t:=FileAccess.get_modified_time(dir+"/"+name)
		if t>newest_time:newest_time=t;newest=name
	if newest.is_empty():return "(no previous engine log)"
	var text:=FileAccess.get_file_as_string(dir+"/"+newest)
	var lines:=text.split("\n")
	var important:Array[String]=[]
	for line in lines:
		var u:=line.to_upper()
		if u.contains("ERROR") or u.contains("SCRIPT") or u.contains("CRASH") or u.contains("SIGNAL") or u.contains("OUT OF MEMORY") or u.contains("WARNING"):
			important.append(line)
	while important.size()>40:important.pop_front()
	var tail:=lines.slice(maxi(0,lines.size()-LOG_TAIL_LINES))
	return "file: "+newest+"\n-- errors/warnings --\n"+"\n".join(important)+"\n-- last lines --\n"+"\n".join(tail)
static func device_info()->String:
	var mem:=OS.get_memory_info()
	return "app %s | %s %s | model %s | cpu x%d | gpu %s / %s / %s | ram %dMB free %dMB | static %dMB | tex %dMB | screen %s" % [
		str(ProjectSettings.get_setting("application/config/version","")),OS.get_name(),OS.get_version(),OS.get_model_name(),OS.get_processor_count(),
		RenderingServer.get_video_adapter_vendor(),RenderingServer.get_video_adapter_name(),RenderingServer.get_video_adapter_api_version(),
		int(mem.get("physical",-1))/1048576,int(mem.get("available",-1))/1048576,
		int(Performance.get_monitor(Performance.MEMORY_STATIC)/1048576.0),int(Performance.get_monitor(Performance.RENDER_TEXTURE_MEM_USED)/1048576.0),
		str(DisplayServer.screen_get_size())]
func report()->String:
	return "Waffle Ustasi local diagnostics\nDEVICE\n"+device_info()+"\nPREVIOUS SESSION"+(" (ENDED UNEXPECTEDLY)" if previous_crashed() else "")+"\n"+previous+"\nCURRENT SESSION\n"+"\n".join(entries)+"\nPREVIOUS ENGINE LOG\n"+previous_engine_log()
