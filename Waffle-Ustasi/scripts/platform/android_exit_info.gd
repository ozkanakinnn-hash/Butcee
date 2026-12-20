extends RefCounted
## Reads Android's own record of why this app's previous processes ended
## (ActivityManager.getHistoricalProcessExitReasons, Android 11+): native crash,
## ANR, low-memory kill, etc. Local only; nothing is sent anywhere.
##
## JNI reflection is guarded by a marker file: if a probe ever fails to finish
## (the process dies inside it), the probe is never attempted again.
const MARKER_SUFFIX:=".exitprobe"
const REASONS:={0:"UNKNOWN",1:"EXIT_SELF",2:"SIGNALED",3:"LOW_MEMORY",4:"CRASH (Java)",5:"CRASH_NATIVE",6:"ANR",
	7:"INITIALIZATION_FAILURE",8:"PERMISSION_CHANGE",9:"EXCESSIVE_RESOURCE_USAGE",10:"USER_REQUESTED",11:"USER_STOPPED",
	12:"DEPENDENCY_DIED",13:"OTHER",14:"FREEZER",15:"PACKAGE_STATE_CHANGE",16:"PACKAGE_UPDATED"}

static func marker_path(save_path:String)->String:
	return save_path+MARKER_SUFFIX

static func probe_state(save_path:String)->String:
	var path:=marker_path(save_path)
	if not FileAccess.file_exists(path):return ""
	return FileAccess.get_file_as_string(path).strip_edges()

static func _mark(save_path:String,value:String)->void:
	var f:=FileAccess.open(marker_path(save_path),FileAccess.WRITE)
	if f!=null:f.store_string(value);f.close()

## Printable runs (>=6 chars) from a binary tombstone, like the `strings` tool.
static func printable_strings(bytes:PackedByteArray,limit:int=120)->String:
	var out:PackedStringArray=[]
	var run:=PackedByteArray()
	for b in bytes:
		if b>=32 and b<127:run.append(b)
		else:
			if run.size()>=6:out.append(run.get_string_from_ascii())
			run=PackedByteArray()
			if out.size()>=limit:break
	if run.size()>=6 and out.size()<limit:out.append(run.get_string_from_ascii())
	return "\n".join(out)

static func collect(save_path:String)->String:
	if not OS.has_feature("android"):return "(not Android)"
	if not Engine.has_singleton("AndroidRuntime"):return "(AndroidRuntime unavailable)"
	var state:=probe_state(save_path)
	if state=="started":return "(skipped: an earlier probe did not finish)"
	_mark(save_path,"started")
	var text:=_collect_unchecked()
	_mark(save_path,"done")
	return text

static func _collect_unchecked()->String:
	var version:Variant=JavaClassWrapper.wrap("android.os.Build$VERSION")
	if version==null:return "(Build.VERSION unavailable)"
	var sdk:=int(version.SDK_INT)
	if sdk<30:return "(Android SDK %d has no exit reasons; needs 30+)" % sdk
	var activity:Variant=Engine.get_singleton("AndroidRuntime").getActivity()
	if activity==null:return "(no activity)"
	var manager:Variant=activity.getSystemService("activity")
	if manager==null:return "(no ActivityManager)"
	var list:Variant=manager.getHistoricalProcessExitReasons(str(activity.getPackageName()),0,3)
	if list==null:return "(no exit reasons)"
	var lines:PackedStringArray=["sdk "+str(sdk)]
	var count:=int(list.size())
	for i in range(count):
		var info:Variant=list.get(i)
		if info==null:continue
		var reason:=int(info.getReason())
		var when:=int(info.getTimestamp())
		lines.append("#%d reason=%s(%d) status=%d importance=%d pss=%dKB rss=%dKB time=%s desc=%s" % [i,REASONS.get(reason,"?"),reason,int(info.getStatus()),int(info.getImportance()),
			int(info.getPss()),int(info.getRss()),Time.get_datetime_string_from_unix_time(int(when/1000)),str(info.getDescription())])
		# Native-crash tombstones (Android 12+) and ANR traces carry the failing thread and stack.
		if i==0 and (reason==5 or reason==6) and sdk>=33:
			var stream:Variant=info.getTraceInputStream()
			if stream!=null:
				var bytes:Variant=stream.readAllBytes()
				stream.close()
				if bytes is PackedByteArray:
					var data:PackedByteArray=bytes
					lines.append("-- trace (%d bytes) --" % data.size())
					lines.append(data.slice(0,6000).get_string_from_utf8() if reason==6 else printable_strings(data))
	return "\n".join(lines)
