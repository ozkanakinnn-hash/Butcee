extends RefCounted
## Turkish identity is retained; every other supported locale uses the international brand.
const TURKISH=preload("res://assets/art/brand-logo-tr.webp")
const GLOBAL=preload("res://assets/art/brand-logo-en.webp")
static func logo(language:String)->Texture2D:
	return TURKISH if language=="tr" else GLOBAL
static func title(language:String)->String:
	return "Waffle Ustası" if language=="tr" else "Waffle Master"
static func default_language(locale:String)->String:
	var normalized:=locale.replace("-","_").to_lower()
	var base:=normalized.get_slice("_",0)
	if base=="pt":return "pt_BR"
	return base if base in ["tr","en","es","de","fr","ar"] else "en"

const SITE:="https://ozkanakinnn-hash.github.io/Butcee/waffle-ustasi/"
static func privacy_url(lang:String)->String:
	return SITE+("gizlilik.html" if lang=="tr" else "privacy.html")
