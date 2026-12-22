extends SceneTree
## Stage E: exercise exact runtime functions, not a native SDK or hardware test.
const Counter=preload("res://scenes/counter.tscn")
const Ads=preload("res://scripts/platform/ads_adapter.gd")
const Bridge=preload("res://scripts/platform/admob_bridge.gd")
const Store=preload("res://scripts/core/save_store.gd")
const Model=preload("res://scripts/core/game_state.gd")
const Sound=preload("res://scripts/ui/sound_bank.gd")
const Field=preload("res://scripts/ui/playfield.gd")
class FlakyStore extends Store:
	var fail_write:=false
	func save(state:Dictionary)->bool:
		return false if fail_write else super.save(state)
var passed:=0
var failed:=0
var outcomes:Array=[]
var warnings:=0
func _initialize()->void:call_deferred("run")
func check(ok:bool,title:String)->void:
	if ok:passed+=1;print("PASS: ",title)
	else:failed+=1;printerr("FAIL: ",title)
func remove_store(store:Store)->void:
	for suffix in ["",".bak",".tmp",".bak.tmp"]:
		DirAccess.remove_absolute(ProjectSettings.globalize_path(store.path+suffix))
func corrupt(store:Store,state:Dictionary)->void:
	var file:=FileAccess.open(store.path,FileAccess.WRITE)
	file.store_string(JSON.stringify(state));file.close()
func run()->void:
	var a:=Ads.new()
	a.finished.connect(func(receipt,paid):outcomes.append([receipt,paid]))
	a._begin("admob-test")
	var id:=a.serial
	a._native_event(id,"presenting")
	a._native_event(id,"earned")
	a._native_event(id,"dismissed")
	check(outcomes.size()==1 and not outcomes[-1][1],"presentation request without real show callback cannot earn")
	a._begin("admob-test");id=a.serial
	a._native_event(id,"presenting");a._native_event(id,"showing")
	a._native_event(id,"earned");a._native_event(id,"earned");a._native_event(id,"dismissed");a._native_event(id,"dismissed")
	check(outcomes.size()==2 and outcomes[-1][1],"shown, earned, closed: exactly one completion")
	for phase in ["loading","consent","presenting","showing"]:
		a._begin("admob-test");id=a.serial
		match phase:
			"consent":a._native_event(id,"form")
			"presenting":a._native_event(id,"presenting")
			"showing":a._native_event(id,"showing")
		a.deadline_ms=Time.get_ticks_msec()-1
		a.set_foreground(false);a.poll()
		check(a.busy() and a.phase==phase,"background never times out "+phase)
		a.set_foreground(true)
		check(a.deadline_ms>=Time.get_ticks_msec()+Ads.RETURN_GRACE_MS-5,"return callback grace "+phase)
		a.deadline_ms=Time.get_ticks_msec()-1;a.poll()
		check(not a.busy() and not outcomes[-1][1] and a.last_error=="timeout","expired "+phase+" unlocks game, no reward")
		var count:=outcomes.size()
		a._native_event(id,"earned");a._native_event(id,"dismissed")
		check(outcomes.size()==count,"late native callback cannot resurrect "+phase)
	a.phase="privacy";a.privacy_serial=4;a.deadline_ms=Time.get_ticks_msec()-1
	a.poll()
	check(not a.busy() and a.privacy_serial==5 and a.bridge.suspended,"stalled privacy screen recovers without reusing SDK")
	a._privacy_done(4)
	check(a.phase=="idle","stale privacy callback ignored")
	a._begin("admob-test");id=a.serial;a.shutdown();a._native_event(id,"earned");a._native_event(id,"dismissed")
	check(not a.busy() and outcomes.size()==6,"shutdown invalidates pending reward")
	check(Bridge.ANDROID_REWARDED=="ca-app-pub-3940256099942544/5224354917" and Bridge.IOS_REWARDED=="ca-app-pub-3940256099942544/1712485313","official demo IDs fixed")
	var c:=Counter.instantiate()
	var store:=FlakyStore.new("user://stage-e-wallet-"+str(Time.get_ticks_usec())+".json")
	c.store=store
	root.add_child(c);c.set_process(false)
	check(c.store.save(c.game.state),"baseline wallet durable")
	var initial:=int(c.game.state.tokens)
	store.fail_write=true
	c.pending_ad_kind="tokens";c.pending_ad_date=Time.get_date_string_from_system()
	c.ads._begin("admob-test");id=c.ads.serial;c.ads.changed.emit()
	check(c.sound_bank.music_suspended,"game audio suspended during requested advert")
	c.ads._native_event(id,"presenting");c.ads._native_event(id,"showing")
	c.ads._native_event(id,"earned");c.ads._native_event(id,"dismissed")
	check(c.game.state.tokens==initial+3 and c.reward_save_pending and c.save_retry_pending,"earned tokens retained in memory when storage fails")
	c.shop_tab="rewards";c.build()
	check(c.ad_button.disabled and "kaydediliyor" in c.ad_button.text.to_lower(),"new ads blocked while reward save pending")
	c.ads._native_event(id,"dismissed")
	check(c.game.state.tokens==initial+3,"duplicate close never adds another reward")
	store.fail_write=false;c._process(2.1)
	check(not c.reward_save_pending and not c.save_retry_pending,"foreground retry durably records reward")
	var restored:Dictionary=store.load_state()
	check(restored.tokens==initial+3 and restored.ad_receipts.size()==1,"reload finds exactly one completed receipt")
	check(not c.sound_bank.music_suspended,"ad dismissal restores audio in foreground")
	c.game.start_day()
	c.build();var t:float=c.game.state.time
	c._notification(Node.NOTIFICATION_APPLICATION_PAUSED)
	c._notification(Node.NOTIFICATION_APPLICATION_FOCUS_OUT)
	c._notification(Node.NOTIFICATION_APPLICATION_FOCUS_IN)
	check(not c.foreground and c.sound_bank.music_suspended and c.advance_simulation(1.0)==0,"focus-in without resume cannot resume simulation")
	c._notification(Node.NOTIFICATION_APPLICATION_RESUMED)
	check(c.foreground and c.paused and c.game.state.time==t and c.sound_bank.music_suspended,"return keeps paused kitchen until player resumes")
	c.toggle_pause()
	check(not c.paused and not c.sound_bank.music_suspended and c.advance_simulation(0.1)==2,"manual resume after returning")
	c.queue_free();await process_frame;await process_frame
	remove_store(store)
	var m:=Model.new(31)
	store=FlakyStore.new("user://stage-e-corrupt-"+str(Time.get_ticks_usec())+".json")
	m.state.gold=271;check(store.save(m.state),"known good save")
	m.start_day();check(store.save(m.state),"valid active save and backup")
	var malformed:Dictionary=m.state.duplicate(true)
	malformed.stock.milk_choc="broken";corrupt(store,malformed)
	check(store.load_state().gold==271 and store.load_state().phase=="shop","invalid stock falls back rather than arithmetic crash")
	malformed=m.state.duplicate(true);malformed.gold=4.9;corrupt(store,malformed)
	check(store.load_state().gold==271,"fractional wallet rejected, not silently rounded")
	malformed=m.state.duplicate(true);malformed.incident={"kind":"payment","time":5,"max_time":8,"price":"bad"};corrupt(store,malformed)
	check(store.load_state().phase=="shop","corrupt payment event rejected")
	malformed=m.state.duplicate(true);malformed.ad_receipts=["same","same"];corrupt(store,malformed)
	check(store.load_state().phase=="shop","duplicate persisted receipt list rejected")
	remove_store(store)
	var bank:=Sound.new();root.add_child(bank);bank.prepare()
	var bus:=AudioServer.get_bus_index(Sound.MIX_BUS)
	check(bus>=0 and AudioServer.get_bus_effect_count(bus)==1 and AudioServer.get_bus_effect(bus,0) is AudioEffectHardLimiter,"dedicated peak limiter exists")
	check(is_equal_approx(AudioServer.get_bus_effect(bus,0).ceiling_db,-1.5),"mix headroom ceiling -1.5 dB")
	for player in [bank.player,bank.music_player,bank.voice_player,bank.cooking_player,bank.warning_player,bank.bite_player,bank.ready_player]+bank.kitchen_players:
		check(player.bus==Sound.MIX_BUS,"audio channel routed into game mixer")
	var another:=Sound.new();root.add_child(another)
	check(AudioServer.get_bus_index(Sound.MIX_BUS)==bus and AudioServer.get_bus_effect_count(bus)==1,"no repeated bus effects on scene rebuild")
	m.state.engagement.voice=true
	m.state.engagement.sfx_volume=0;m.state.engagement.music_volume=50;m.state.engagement.voice_volume=70
	bank.apply_preferences(m.state.engagement)
	check(bank.sfx_muted and not bank.music_muted and not bank.voice_muted,"independent FX/music/voice switches")
	bank.voice_remaining=2.0;m.state.engagement.voice=false;bank.apply_preferences(m.state.engagement)
	check(bank.voice_remaining==0.0 and not bank.voice_player.playing,"voice mute clears pending segment")
	bank.shutdown()
	check(bank.music_player.stream==null and bank.kitchen_players.all(func(p):return p.stream==null),"final shutdown detaches looping music and kitchen streams")
	check(bank.effects.is_empty() and bank.voice_cache.is_empty() and not bank.music_player.playing,"shutdown clears cached audio and actually stops music")
	bank.queue_free();another.queue_free()
	var field:=Field.new();root.add_child(field);field.configure(m);field.set_process(false)
	field.sound_requested.connect(func(key):if key=="order_warning":warnings+=1)
	m.state.orders=[{"id":101,"recipe":"classic","patience":2.0,"max_patience":40.0,"portrait":0}]
	field.observe(0.1)
	m.state.orders=[];field.observe(0.2)
	m.state.orders=[{"id":102,"recipe":"classic","patience":2.0,"max_patience":40.0,"portrait":1}]
	field.observe(0.2)
	check(warnings==1,"switching red customers cannot bypass global four-second warning cooldown")
	field.observe(4.0)
	check(warnings==2,"red warning repeats after cooldown")
	field.queue_free();await process_frame;await process_frame
	print("GDD2 RELEASE QUALITY RESULT: ",passed," passed, ",failed," failed")
	quit(1 if failed>0 else 0)
