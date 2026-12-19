extends ScrollContainer
## Card lists: catch native touch swipes over the entire card, not only the
## narrow scrollbar. A drag never activates a purchase button.
var finger:=-1
var origin:=Vector2.ZERO
var initial_scroll:=0
var moved:=false
var tap_button:Button
var suppress_until:=0
var capture_epoch:=0

func find_button(node:Node,p:Vector2)->Button:
	for child in node.get_children():
		if child is Button and child.is_visible_in_tree() and child.get_global_rect().has_point(p):
			return child
		var found:=find_button(child,p)
		if found!=null:return found
	return null

func _notification(what:int)->void:
	if what in [NOTIFICATION_APPLICATION_PAUSED,NOTIFICATION_APPLICATION_FOCUS_OUT,NOTIFICATION_EXIT_TREE]:
		finger=-1
		tap_button=null
		moved=false
		capture_epoch+=1

func _input(event:InputEvent)->void:
	if is_queued_for_deletion() or not is_visible_in_tree():return
	if event is InputEventMouse and event.device==InputEvent.DEVICE_ID_EMULATION and (finger>=0 or Time.get_ticks_msec()<suppress_until):
		get_viewport().set_input_as_handled()
		return
	if event is InputEventScreenTouch:
		var p:Vector2=event.position
		if event.pressed and finger<0 and get_global_rect().has_point(p) and not get_v_scroll_bar().get_global_rect().has_point(p):
			finger=event.index;origin=p;initial_scroll=scroll_vertical;moved=false
			tap_button=find_button(self,p)
			get_viewport().set_input_as_handled()
		elif not event.pressed and event.index==finger:
			finger=-1;suppress_until=Time.get_ticks_msec()+100
			get_viewport().set_input_as_handled()
			var target:=tap_button
			tap_button=null
			if not moved and not event.canceled and is_instance_valid(target) and not target.disabled and get_global_rect().has_point(p) and target.get_global_rect().has_point(p):
				_emit_tap.call_deferred(target,capture_epoch)
	elif event is InputEventScreenDrag and event.index==finger:
		var delta:Vector2=event.position-origin
		if absf(delta.y)>8.0 or delta.length()>14.0:moved=true
		if moved:
			scroll_vertical=initial_scroll-roundi(delta.y)
			tap_button=null
		get_viewport().set_input_as_handled()



func _emit_tap(target:Button,epoch:int)->void:
	if epoch!=capture_epoch or is_queued_for_deletion() or not is_visible_in_tree() or not is_instance_valid(target) or target.is_queued_for_deletion() or target.disabled or not target.is_visible_in_tree():return
	target.pressed.emit()
