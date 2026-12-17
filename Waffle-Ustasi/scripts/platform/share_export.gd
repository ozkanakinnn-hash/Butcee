extends RefCounted
## All images are generated locally. No account/social API, upload, or identity.
static func save_png(im:Image,kind:String)->String:
	if im==null or im.is_empty() or not kind in ["waffle","score","growth"]:return ""
	var dir:="user://shares"
	DirAccess.make_dir_recursive_absolute(dir)
	var path:="%s/waffle-%s-%d-%d.png" % [dir,kind,Time.get_ticks_msec(),int(Time.get_unix_time_from_system())]
	return path if im.save_png(path)==OK else ""
static func try_android_share(path:String)->bool:
	if not OS.has_feature("android") or not Engine.has_singleton("AndroidRuntime"):return false
	# Android 10+ MediaStore URI grants read permission to a receiving app.
	# Never expose application-internal file:// URIs or require broad storage access.
	var runtime:Variant=Engine.get_singleton("AndroidRuntime")
	var activity:Variant=runtime.getActivity()
	if activity==null:return false
	var version:Variant=JavaClassWrapper.wrap("android.os.Build$VERSION")
	if version==null or int(version.SDK_INT)<29:return false
	var Values:Variant=JavaClassWrapper.wrap("android.content.ContentValues")
	var Media:Variant=JavaClassWrapper.wrap("android.provider.MediaStore$Images$Media")
	var Intent:Variant=JavaClassWrapper.wrap("android.content.Intent")
	if Values==null or Media==null or Intent==null:return false
	var values:Variant=Values.new()
	values.put("_display_name",path.get_file())
	values.put("mime_type","image/png")
	values.put("relative_path","Pictures/WaffleUstasi")
	var resolver:Variant=activity.getContentResolver()
	var uri:Variant=resolver.insert(Media.EXTERNAL_CONTENT_URI,values)
	if uri==null:return false
	var output:Variant=resolver.openOutputStream(uri)
	if output==null:
		resolver.delete(uri,null,null)
		return false
	output.write(FileAccess.get_file_as_bytes(path))
	output.close()
	var intent:Variant=Intent.new("android.intent.action.SEND")
	intent.setType("image/png")
	intent.putExtra("android.intent.extra.STREAM",uri)
	intent.addFlags(1)
	activity.startActivity(Intent.createChooser(intent,"Waffle Ustası"))
	return true
