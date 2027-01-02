extends Node
## Yalnız CI "deneme" kopyasına autoload olarak eklenir. Her açılışta sıradaki Google örnek
## reklamını gösterir (ödüllü, geçiş, açılış) ve aşamaları yazar; simülatörde dokunma olmadığı için kapatmaz.
## Dördüncü açılış "oyun": günü başlatır, reklam istemez; arka plan gidiş dönüşlerini iş akışı yapar.
const KINDS:=["rewarded","interstitial","open","oyun"]
var game:Node
var kind:=""
var asked:=false
var forced:=false
var beat:=-1
var pulse:=-1
func _exit_tree()->void:
	# iOS applicationWillTerminate → motor sökülüyor. Günlük bu anda kapalıdır, ayrı dosyaya yazılır.
	var file:=FileAccess.open("user://kapanis.txt",FileAccess.READ_WRITE if FileAccess.file_exists("user://kapanis.txt") else FileAccess.WRITE)
	file.seek_end();file.store_line("%s tur=%s reklam=%s/%s sdk=%s" % [Time.get_datetime_string_from_system(true),kind,game.ads.phase if is_instance_valid(game) else "-",game.auto_ads.showing if is_instance_valid(game) else "-",game.ads.bridge.sdk_ready if is_instance_valid(game) else "-"])
	file.close()
var clock:=0.0
var started:=0
func _ready()->void:
	process_mode=Node.PROCESS_MODE_ALWAYS
	started=Time.get_ticks_msec()
	var turn:=0
	if FileAccess.file_exists("user://deneme.txt"):turn=int(FileAccess.get_file_as_string("user://deneme.txt"))
	kind=KINDS[turn%4]
	for arg in OS.get_cmdline_user_args():
		if arg.begins_with("tur="):kind=arg.trim_prefix("tur=")
	var file:=FileAccess.open("user://deneme.txt",FileAccess.WRITE)
	file.store_string(str(turn+1));file.close()
	print("REKLAM tur ",kind)
	# Yarım kalan gün menüyü atlatır; reklam hazırlığı yalnız menüde başlar. Sahne yüklenmeden temiz kayıt.
	if kind!="oyun":
		for name in DirAccess.get_files_at("user://"):
			if name.begins_with("waffle-save"):DirAccess.remove_absolute("user://"+name)
func _process(_delta:float)->void:
	# Gerçek saat: yavaş simülatörde Godot delta değerini kısar, oyun saati geri kalır.
	clock=(Time.get_ticks_msec()-started)/1000.0
	if game==null:
		var scene:=get_tree().current_scene
		var found:Array=[scene]+scene.find_children("*","",true,false) if scene!=null else []
		for node in found:
			if node.get("auto_ads")!=null:
				game=node
				game.auto_ads.log_line=func(line):print("REKLAM ",line)
				game.ads.changed.connect(func():print("REKLAM asama ",game.ads.phase," ",game.ads.last_error," ",game.ads.bridge.detail," izin=",game.ads.bridge.ump.consent_information.get_consent_status() if game.ads.bridge.ump!=null else -1," sdk=",game.ads.bridge.sdk_ready," on=",game.ads.foreground))
				print("REKLAM birimler ",game.ads.bridge.current_unit()," ",game.ads.bridge.current_unit("interstitial")," ",game.ads.bridge.current_unit("open")," debug=",OS.is_debug_build())
				print("REKLAM hazir ",game.ads.available()," kare/sn ",Engine.get_frames_per_second())
		return
	# Önceki deneme zorla kapatıldığı için açılan çökme penceresi dönüş reklamını engellemesin.
	for dialog in game.get_children():
		if dialog is AcceptDialog and dialog.visible:print("REKLAM pencere kapatıldı ",dialog.name);dialog.queue_free()
	if int(clock/10.0)!=pulse:
		pulse=int(clock/10.0)
		print("REKLAM durum ",pulse*10," sn tur=",kind," reklam=",game.ads.phase,"/",game.auto_ads.showing," token=",game.game.state.tokens," ön=",game.foreground," ekran=",get_window().size," kare=",Engine.get_frames_per_second())
	if kind=="bekle":return
	if clock<14.0:return
	if kind=="oyun":
		if not asked:
			asked=true;game.start_from_room();print("REKLAM gün başladı, evre=",game.game.state.phase)
		elif int(clock/10.0)!=beat:
			beat=int(clock/10.0)
			print("REKLAM nabız ",beat," evre=",game.game.state.phase," sn=",int(game.game.state.time)," ön=",game.foreground," duraklat=",game.paused," bellek=",int(Performance.get_monitor(Performance.MEMORY_STATIC)/1048576.0))
			if game.paused and game.foreground and not game.ads.busy():game.toggle_pause()
		return
	if kind=="rewarded":
		# Simülatör saniyede 1-3 kare çizer; Google isteği zaman aşımına uğrayabilir. Süreyi uzat, olmazsa yeniden iste.
		if game.ads.phase=="loading":game.ads.deadline_ms=Time.get_ticks_msec()+30000
		if asked and not game.ads.busy():
			asked=false;print("REKLAM yeniden denenecek: ",game.ads.last_error," ",game.ads.bridge.detail)
	if not asked:
		if kind in ["rewarded","izin"]:
			if game.ads.can_request():asked=true;game._request_ad();print("REKLAM istek ",game.ads.busy())
		elif game.auto_ads.ready(kind):
			asked=true
			# Eklenti 5.1.0 iPhone'da açılış reklamı için "gösterildi" olayını hiç göndermez; gösterim (impression) gelir.
			if kind=="open":game.auto_ads.slots[kind].ad.full_screen_content_callback.on_ad_impression=func():print("REKLAM ad open showing")
			print("REKLAM istek ",game.auto_ads.show(kind))
	# Örnek uygulama kimliğinde izin formu yoksa izin adımı hata verir; yalnız bu denemede atlanır.
	if OS.is_debug_build() and not forced and clock>90.0 and game.ads.phase=="idle" and not game.ads.bridge.sdk_ready:
		forced=true
		print("REKLAM izin adımı geçilemedi: ",game.ads.last_error," ",game.ads.bridge.detail)
		var ads:RefCounted=game.ads
		var bridge:RefCounted=ads.bridge
		bridge.mobile=load(bridge.SRC+"api/MobileAds.gd")
		if kind=="rewarded":
			asked=true;ads._begin("admob");bridge.callback=ads._native_event
		else:
			ads.serial+=1;ads.phase="prepare";ads.deadline_ms=Time.get_ticks_msec()+30000;bridge.callback=ads._prepare_event
		bridge.only_prepare=kind!="rewarded"
		bridge.active=ads.serial
		bridge._start(ads.serial)
