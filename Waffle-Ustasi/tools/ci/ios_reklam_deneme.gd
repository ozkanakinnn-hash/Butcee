extends Node
## Yalnız CI "deneme" kopyasına autoload olarak eklenir: Google örnek reklamını ister, aşamaları yazar.
var ads:RefCounted
var last:=""
func _ready()->void:
	process_mode=Node.PROCESS_MODE_ALWAYS
	await get_tree().create_timer(12.0).timeout
	ads=load("res://scripts/platform/ads_adapter.gd").new()
	print("REKLAM birim ",ads.bridge.current_unit()," hazir ",ads.available())
	for singleton in ads.bridge.REQUIRED:print("REKLAM ",singleton," ",Engine.has_singleton(singleton))
	ads.finished.connect(func(_receipt,ok):print("REKLAM bitti odul=",ok," hata=",ads.last_error))
	print("REKLAM istek ",ads.request())
func _process(_delta:float)->void:
	if ads==null:return
	ads.poll()
	if ads.phase!=last:
		last=ads.phase
		print("REKLAM asama ",last)
