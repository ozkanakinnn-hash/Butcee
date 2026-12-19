extends SceneTree
const Trace=preload("res://scripts/core/stability_trace.gd")
func _initialize()->void:call_deferred("run")
func run()->void:
	var path:="user://trace-test-"+str(Time.get_ticks_usec())
	var first:=Trace.new(path)
	for i in range(45):first.record("stage"+str(i),1,"summary")
	var second:=Trace.new(path)
	second.record("after_restart",2,"shop")
	var ok:=first.entries.size()==Trace.LIMIT and second.previous.contains("stage44") and not second.previous.contains("stage0 |") and second.report().contains("after_restart")
	for suffix in [".stability.txt",".stability.txt.tmp"]:
		DirAccess.remove_absolute(ProjectSettings.globalize_path(path+suffix))
	print("STABILITY TRACE RESULT: ",1 if ok else 0," passed, ",0 if ok else 1," failed")
	quit(0 if ok else 1)
