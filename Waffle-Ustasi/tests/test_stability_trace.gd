extends SceneTree
const Trace=preload("res://scripts/core/stability_trace.gd")
const Scene=preload("res://scenes/counter.tscn")
const Store=preload("res://scripts/core/save_store.gd")
const ExitInfo=preload("res://scripts/platform/android_exit_info.gd")
var passed:=0
var failed:=0
func _initialize()->void:call_deferred("run")
func check(ok:bool,label:String)->void:
	if ok:passed+=1;print("PASS: ",label)
	else:failed+=1;printerr("FAIL: ",label)
func run()->void:
	var path:="user://trace-test-"+str(Time.get_ticks_usec())
	var first:=Trace.new(path)
	for i in range(Trace.LIMIT+13):first.record("stage"+str(i),1,"summary")
	var second:=Trace.new(path)
	second.record("after_restart",2,"shop")
	check(first.entries.size()==Trace.LIMIT,"journal is bounded")
	check(second.previous.contains("stage"+str(Trace.LIMIT+12)) and not second.previous.contains("stage0 |"),"previous session keeps the newest entries")
	check(second.previous_crashed(),"session ending mid-play is reported as unexpected")
	var report:=second.report()
	check(report.contains("after_restart") and report.contains("DEVICE") and report.contains("PREVIOUS ENGINE LOG") and report.contains("ENDED UNEXPECTEDLY"),"crash report has device, journal and engine log sections")
	second.record("background",2,"day")
	var third:=Trace.new(path)
	check(not third.previous_crashed(),"background or quit is a clean end, not a crash")
	check(Trace.stage_of("12ms | service t=3 | day=2 | day")=="service t=3","stage parser")
	for suffix in [".stability.txt",".stability.txt.tmp"]:
		DirAccess.remove_absolute(ProjectSettings.globalize_path(path+suffix))
	# The real game shows the copy dialog once after an unexpected end.
	var store_path:="user://trace-scene-test.json"
	var journal:=FileAccess.open(store_path+".stability.txt",FileAccess.WRITE)
	journal.store_string("10ms | launch | day=2 | shop\n900ms | service t=110 orders=1 incident=help mem=50MB tex=80MB | day=2 | day")
	journal.close()
	var scene:=Scene.instantiate()
	scene.store=Store.new(store_path)
	root.add_child(scene)
	await process_frame;await process_frame
	var dialog:=scene.get_node_or_null("CrashReport")
	check(dialog!=null and dialog.visible,"crash report dialog appears after unexpected end")
	if dialog!=null:dialog.custom_action.emit("copy")
	check(DisplayServer.get_name()=="headless" or DisplayServer.clipboard_get().contains("ENDED UNEXPECTEDLY"),"copy puts the report on the clipboard")
	scene.queue_free();await process_frame
	for suffix in ["",".bak",".tmp",".bak.tmp",".stability.txt",".stability.txt.tmp"]:
		var fp:=ProjectSettings.globalize_path(store_path+suffix)
		if FileAccess.file_exists(fp):DirAccess.remove_absolute(fp)
	var blob:=PackedByteArray([0,1,2])+"Fatal signal 11".to_ascii_buffer()+PackedByteArray([0,9])+"libGLES_mali.so".to_ascii_buffer()+PackedByteArray([7])+"ab".to_ascii_buffer()
	var found:=ExitInfo.printable_strings(blob)
	check(found.contains("Fatal signal 11") and found.contains("libGLES_mali.so") and not found.contains("ab\n"),"tombstone strings extracted")
	check(ExitInfo.REASONS[5]=="CRASH_NATIVE" and ExitInfo.REASONS[6]=="ANR" and ExitInfo.REASONS[3]=="LOW_MEMORY","exit reason names")
	check(ExitInfo.collect("user://exit-probe-test")=="(not Android)","desktop never touches JNI")
	var tomb:=ExitInfo.summarize_tombstone(Marshalls.base64_to_raw("KKAfMJIhoAEWUh0SB1NJR1NFR1YiC1NFR1ZfQUNDRVJSQAFIgIKAOHo/Cj1wb3NzaWJsZSBidWZmZXIgb3ZlcmZsb3cgYWNjZXNzaW5nIGFmdGVyIHNlY29uZGFyeSBhbGxvY2F0aW9uggEYCKAfEhMIoB8SDldvcmtlclRocmVhZCA3ggGPAQiSIRKJAQiSIRIKQXVkaW9UcmFjaxoJCgJwYxC0pOgDIkEIvNZoIgAoDDIpL2RhdGEvYXBwL3gvbGliL2FybTY0L2xpYmdvZG90X2FuZHJvaWQuc29CDDM3OWNjNTJlNzNkMyIqCJkBIgZtZW1jcHkoDDINL2FwZXgvbGliYy5zb0IMMzc5Y2M1MmU3M2QzigEmCICA/DcQgICAOCABKAE6Flthbm9uOnNjdWRvOnNlY29uZGFyeV2KARYIgKCAOBCAwIA4IAE6CFthbm9uOnhdkgExCgRtYWluEikKEjEyLTIxIDAwOjU4OjQ0LjYxMBiSISoFZ29kb3QyCWhlbGxvIGxvZw=="))
	check("CRASHING THREAD 4242 'AudioTrack'" in tomb and "fault_addr 0x7000100" in tomb and "#00 pc 0x1a2b3c libgodot_android.so" in tomb and "scudo:secondary" in tomb and "godot: hello log" in tomb,"tombstone summary")
	print("STABILITY TRACE RESULT: ",passed," passed, ",failed," failed")
	quit(0 if failed==0 else 1)
