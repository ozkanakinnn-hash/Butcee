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

## --- Minimal protobuf reader for Android tombstones (tombstone.proto) ---
## parse() returns {field_number: [values]}; varints are int, length-delimited are PackedByteArray.
static func parse(bytes:PackedByteArray)->Dictionary:
	var out:={}
	var pos:=0
	var n:=bytes.size()
	while pos<n:
		var r:=_varint(bytes,pos)
		if r[1]<0:break
		var key:int=r[0];pos=r[1]
		var field:=key>>3
		var wire:=key&7
		var value:Variant
		if wire==0:
			r=_varint(bytes,pos)
			if r[1]<0:break
			value=r[0];pos=r[1]
		elif wire==2:
			r=_varint(bytes,pos)
			if r[1]<0 or r[0]<0 or r[1]+r[0]>n:break
			value=bytes.slice(r[1],r[1]+r[0]);pos=r[1]+r[0]
		elif wire==1:
			if pos+8>n:break
			value=bytes.decode_u64(pos);pos+=8
		elif wire==5:
			if pos+4>n:break
			value=bytes.decode_u32(pos);pos+=4
		else:break
		if not out.has(field):out[field]=[]
		out[field].append(value)
	return out

static func _varint(bytes:PackedByteArray,pos:int)->Array:
	var result:=0
	var shift:=0
	while pos<bytes.size() and shift<70:
		var b:=bytes[pos];pos+=1
		result|=(b&0x7f)<<shift
		if b<0x80:return [result,pos]
		shift+=7
	return [0,-1]

static func _s(msg:Dictionary,field:int)->String:
	var v:Variant=msg.get(field,[PackedByteArray()])[0]
	return (v as PackedByteArray).get_string_from_utf8() if v is PackedByteArray else str(v)

static func _i(msg:Dictionary,field:int)->int:
	var v:Variant=msg.get(field,[0])[0]
	return int(v) if not (v is PackedByteArray) else 0

static func _hex(v:int)->String:
	return "0x%x" % v

static func _frame(bytes:PackedByteArray,index:int)->String:
	var f:=parse(bytes)
	var file:=_s(f,6).get_file()
	var fn:=_s(f,4)
	var bid:=_s(f,8)
	return "#%02d pc %s %s%s%s" % [index,_hex(_i(f,1)),file,(" ("+fn+"+"+str(_i(f,5))+")") if fn!="" else "",(" bid "+bid.substr(0,8)) if bid!="" else ""]

static func _frames(list:Array,max_frames:int)->PackedStringArray:
	var out:PackedStringArray=[]
	for i in mini(list.size(),max_frames):out.append("  "+_frame(list[i],i))
	return out

## Human-readable summary of a native-crash tombstone: signal, cause, the crashing
## thread's stack and registers, the faulting mapping and the app's last log lines.
static func summarize_tombstone(data:PackedByteArray)->String:
	var t:=parse(data)
	if not t.has(16):return "(tombstone not parsed)\n"+printable_strings(data,60)
	var lines:PackedStringArray=[]
	var tid:=_i(t,6)
	lines.append("pid %d tid %d uptime %ds abort=%s" % [_i(t,5),tid,_i(t,20),_s(t,14)])
	var fault:=0
	if t.has(10):
		var sig:=parse(t[10][0])
		fault=_i(sig,9)
		lines.append("signal %s %s fault_addr %s" % [_s(sig,2),_s(sig,4),_hex(fault) if _i(sig,8)!=0 else "-"])
	for c in t.get(15,[]):
		var cause:=parse(c)
		lines.append("cause: "+_s(cause,1))
		if cause.has(2):
			var me:=parse(cause[2][0])
			lines.append("  memory_error tool=%d type=%d" % [_i(me,1),_i(me,2)])
			if me.has(3):
				var heap:=parse(me[3][0])
				lines.append("  heap addr %s size %d alloc_tid %d free_tid %d" % [_hex(_i(heap,1)),_i(heap,2),_i(heap,3),_i(heap,5)])
				if heap.has(4):lines.append("  allocated at:");lines.append_array(_frames(heap[4],24))
				if heap.has(6):lines.append("  freed at:");lines.append_array(_frames(heap[6],24))
	var names:PackedStringArray=[]
	for entry in t.get(16,[]):
		var kv:=parse(entry)
		if not kv.has(2):continue
		var th:=parse(kv[2][0])
		names.append("%d:%s" % [_i(th,1),_s(th,2)])
		if _i(th,1)!=tid:continue
		lines.append("CRASHING THREAD %d '%s'" % [tid,_s(th,2)])
		for note in th.get(7,[]):lines.append("  note: "+(note as PackedByteArray).get_string_from_utf8())
		lines.append_array(_frames(th.get(4,[]),40))
		var regs:PackedStringArray=[]
		for rb in th.get(3,[]):
			var reg:=parse(rb)
			regs.append(_s(reg,1)+"="+_hex(_i(reg,2)))
		lines.append("  regs "+" ".join(regs))
	lines.append("threads: "+", ".join(names))
	if fault!=0:
		var previous:=""
		for mb in t.get(17,[]):
			var m:=parse(mb)
			var begin:=_i(m,1)
			var end:=_i(m,2)
			var desc:="%s-%s %s%s%s %s" % [_hex(begin),_hex(end),"r" if _i(m,4) else "-","w" if _i(m,5) else "-","x" if _i(m,6) else "-",_s(m,7)]
			if fault>=begin and fault<end:lines.append("fault map: "+desc);previous="";break
			if begin>fault:lines.append("fault between: "+previous+"  |  "+desc);break
			previous=desc
	for lb in t.get(18,[]):
		var buffer:=parse(lb)
		var logs:Array=buffer.get(2,[])
		lines.append("log '%s' (last %d of %d):" % [_s(buffer,1),mini(45,logs.size()),logs.size()])
		for i in range(maxi(0,logs.size()-45),logs.size()):
			var lm:=parse(logs[i])
			lines.append("  %s %d %s: %s" % [_s(lm,1).substr(6,12),_i(lm,3),_s(lm,5),_s(lm,6).strip_edges().substr(0,220)])
	return "\n".join(lines)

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
	var list:Variant=manager.getHistoricalProcessExitReasons(str(activity.getPackageName()),0,6)
	if list==null:return "(no exit reasons)"
	var lines:PackedStringArray=["sdk "+str(sdk)]
	var count:=int(list.size())
	var traced:=false
	for i in range(count):
		var info:Variant=list.get(i)
		if info==null:continue
		var reason:=int(info.getReason())
		var when:=int(info.getTimestamp())
		lines.append("#%d reason=%s(%d) status=%d importance=%d pss=%dKB rss=%dKB time=%s desc=%s" % [i,REASONS.get(reason,"?"),reason,int(info.getStatus()),int(info.getImportance()),
			int(info.getPss()),int(info.getRss()),Time.get_datetime_string_from_unix_time(int(when/1000)),str(info.getDescription())])
		# Native-crash tombstones (Android 12+) and ANR traces carry the failing thread and stack.
		# The newest entry may be the update itself, so trace the newest crash/ANR.
		if not traced and (reason==5 or reason==6) and sdk>=33:
			traced=true
			var stream:Variant=info.getTraceInputStream()
			if stream!=null:
				var bytes:Variant=stream.readAllBytes()
				stream.close()
				if bytes is PackedByteArray:
					var data:PackedByteArray=bytes
					lines.append("-- trace (%d bytes) --" % data.size())
					lines.append(data.slice(0,6000).get_string_from_utf8() if reason==6 else summarize_tombstone(data))
	return "\n".join(lines)
