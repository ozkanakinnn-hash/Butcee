extends RefCounted
const LANGS:=["tr","en","es","de","pt_BR","fr","ar"]
const NAMES:=["Türkçe","English","Español","Deutsch","Português (Brasil)","Français","العربية"]
static var strings:Dictionary=JSON.parse_string(FileAccess.get_file_as_string("res://data/locale_translations.json"))
static func pick(lang:String,a:String,b:String)->String:
	if lang=="tr":return a
	if lang=="en":return b
	return str(strings.get(b,{}).get(lang,b))
static func rtl(lang:String)->bool:return lang=="ar"
static func display_name(lang:String)->String:
	var index:=LANGS.find(lang)
	return NAMES[index] if index>=0 else NAMES[0]
