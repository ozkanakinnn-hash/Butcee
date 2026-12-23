extends Node
## Yalnız CI "deneme" kopyasına autoload olarak eklenir. Her açılışta sıradaki Google örnek
## reklamını gösterir (ödüllü, geçiş, açılış) ve aşamaları yazar; simülatörde dokunma olmadığı için kapatmaz.
const KINDS:=["rewarded","interstitial","open"]
var game:Node
var kind:=""
var asked:=false
var clock:=0.0
func _ready()->void:
	process_mode=Node.PROCESS_MODE_ALWAYS
	var turn:=0
	if FileAccess.file_exists("user://deneme.txt"):turn=int(FileAccess.get_file_as_string("user://deneme.txt"))
	kind=KINDS[turn%3]
	var file:=FileAccess.open("user://deneme.txt",FileAccess.WRITE)
	file.store_string(str(turn+1));file.close()
	print("REKLAM tur ",kind)
func _process(delta:float)->void:
	clock+=delta
	if game==null:
		var scene:=get_tree().current_scene
		var found:Array=[scene]+scene.find_children("*","",true,false) if scene!=null else []
		for node in found:
			if node.get("auto_ads")!=null:
				game=node
				game.auto_ads.log_line=func(line):print("REKLAM ",line)
				game.ads.changed.connect(func():print("REKLAM asama ",game.ads.phase," ",game.ads.last_error))
				print("REKLAM hazir ",game.ads.available())
		return
	if asked or clock<14.0:return
	if kind=="rewarded":
		if game.ads.can_request():asked=true;print("REKLAM istek ",game.ads.request())
	elif game.auto_ads.ready(kind):asked=true;print("REKLAM istek ",game.auto_ads.show(kind))
