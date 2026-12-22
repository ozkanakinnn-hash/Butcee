#!/usr/bin/env python3
"""Firebase projesini hazırlar (ücretsiz Spark planı yeter): API'ler, Firestore, girişler, web uygulaması, sayfalardaki destek adresi, shared/.../firebase.json.
Ortam: SA (hizmet hesabı JSON'u), DESTEK (herkese açık destek e-postası), SA_OUT (onarılmış anahtarın yazılacağı geçici dosya). Anahtarın içeriğini yazdırmaz.
  firebase_kur.py hazirla | dene"""
import glob, json, os, re, sys, textwrap, time, urllib.error, urllib.request

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__))); CONFIG = f"{ROOT}/shared/src/commonMain/composeResources/files/firebase.json"


def fail(m): print(f"::error::{m}"); sys.exit(1)


def service_account(text):
    """Telefonda kopyalanan anahtar sık bozulur (satır sonları, akıllı tırnak); onarılabileni onarır."""
    t = text.strip().replace("“", '"').replace("”", '"'); t = re.sub(r"\\\r?\n\s*n", r"\\n", t)
    try: d = json.loads(t, strict=False)
    except ValueError as e: fail(f"TESRIF_FIREBASE_SERVICE_ACCOUNT okunamadı ({len(t)} karakter, '{{' ile başlıyor: {t.startswith('{')}, '}}' ile bitiyor: {t.endswith('}')}): {e.msg}. JSON dosyasının tamamını yapıştır.")
    d = {k: re.sub(r"[\r\n]\s*", "", v) if isinstance(v, str) and k != "private_key" else v for k, v in d.items()}
    body = re.sub(r"[^A-Za-z0-9+/=]", "", re.sub(r"-----(BEGIN|END)[A-Z ]*-----", "", d.get("private_key", "")))
    if len(body) < 1000 or not d.get("client_email") or not d.get("project_id"): fail("Anahtar eksik kopyalanmış: private_key, client_email ya da project_id yok.")
    d["private_key"] = "-----BEGIN PRIVATE KEY-----\n" + "\n".join(textwrap.wrap(body, 64)) + "\n-----END PRIVATE KEY-----\n"
    return d


def request(method, url, body=None, token=None):
    r = urllib.request.Request(url, method=method, data=None if body is None else json.dumps(body).encode(), headers={"Content-Type": "application/json", **({"Authorization": "Bearer " + token} if token else {})})
    try:
        with urllib.request.urlopen(r, timeout=60) as x: return x.status, json.loads(x.read() or b"{}")
    except urllib.error.HTTPError as e:
        raw = e.read().decode(errors="replace")
        try: return e.code, json.loads(raw)
        except ValueError: return e.code, {"error": {"message": raw[:300]}}


def prepare():
    from google.auth.transport.requests import Request
    from google.oauth2 import service_account as g
    mail = os.environ.get("DESTEK", "").strip()
    if not re.fullmatch(r"[^@\s\"'<>]+@[^@\s\"'<>]+\.[a-z]{2,}", mail, re.I): fail("TESRIF_DESTEK_EPOSTA değişkeni boş ya da hatalı. Settings > Secrets and variables > Actions > Variables bölümüne ekle.")
    d = service_account(os.environ.get("SA", "")); p = d["project_id"]
    with open(os.open(os.environ["SA_OUT"], os.O_WRONLY | os.O_CREAT | os.O_TRUNC, 0o600), "w") as f: json.dump(d, f)
    cred = g.Credentials.from_service_account_info(d, scopes=["https://www.googleapis.com/auth/cloud-platform"])
    try: cred.refresh(Request())
    except Exception as e: fail(f"Google anahtarı kabul etmedi ({type(e).__name__}). Yeni bir anahtar oluşturup sırrı güncelle.")

    def api(method, url, body=None): return request(method, url, body, cred.token)
    def msg(r): return (r[1].get("error") or {}).get("message", "")[:300]
    def wait(name, base):
        for _ in range(60):
            o = api("GET", f"{base}/{name}")[1]
            if o.get("done"): return o
            time.sleep(3)
        fail("Google işlemi zamanında bitmedi; iş akışını yeniden çalıştır.")

    print("Proje:", p)
    r = api("POST", f"https://serviceusage.googleapis.com/v1/projects/{p}/services:batchEnable", {"serviceIds": [f"{s}.googleapis.com" for s in ("firebase", "firestore", "firebaserules", "firebasehosting", "identitytoolkit", "securetoken")]})
    if r[0] != 200: print("::warning::API'ler otomatik açılamadı:", msg(r))
    elif not r[1].get("done"): wait(r[1]["name"], "https://serviceusage.googleapis.com/v1")

    db = f"https://firestore.googleapis.com/v1/projects/{p}/databases"
    r = api("GET", f"{db}/(default)")
    if r[0] == 404:
        r = api("POST", f"{db}?databaseId=(default)", {"locationId": "europe-west1", "type": "FIRESTORE_NATIVE"})
        if r[0] != 200: fail(f"Firestore açılamadı: {msg(r)}. Firebase konsolunda Firestore Database > Create database ile europe-west1 seçip aç.")
        wait(r[1]["name"], "https://firestore.googleapis.com/v1"); print("Firestore oluşturuldu: europe-west1")
    elif r[0] != 200: fail(f"Firestore okunamadı: {msg(r)}")
    else: print("Firestore:", r[1].get("locationId"))

    auth = f"https://identitytoolkit.googleapis.com/admin/v2/projects/{p}/config"
    r = api("PATCH", f"{auth}?updateMask=signIn.anonymous.enabled,signIn.email.enabled,signIn.email.passwordRequired", {"signIn": {"anonymous": {"enabled": True}, "email": {"enabled": True, "passwordRequired": True}}})
    if r[0] != 200: fail(f"Girişler açılamadı: {msg(r)}. Firebase konsolunda Authentication > Get started düğmesine bir kez dokun, sonra bu iş akışını yeniden çalıştır.")
    print("Anonim ve e-posta girişi açık")

    base = f"https://firebase.googleapis.com/v1beta1/projects/{p}/webApps"; r = api("GET", base)
    if r[0] != 200: fail(f"Firebase projesi okunamadı: {msg(r)}")
    apps = r[1].get("apps") or []
    if not apps: wait(api("POST", base, {"displayName": "Tesrif"})[1]["name"], "https://firebase.googleapis.com/v1beta1"); apps = api("GET", base)[1]["apps"]
    key = api("GET", f"{base}/{apps[0]['appId']}/config")[1]["apiKey"]
    json.dump({"projectId": p, "apiKey": key, "site": f"https://{p}.web.app"}, open(CONFIG, "w"), separators=(",", ":"))
    n = 0
    for f in glob.glob(f"{ROOT}/web/public/*.html"):
        s = open(f, encoding="utf-8").read(); n += s.count("DESTEK_EPOSTA"); open(f, "w", encoding="utf-8").write(s.replace("DESTEK_EPOSTA", mail))
    print("Destek adresi", n, "yere yazıldı"); assert n


def test():
    """Yayındaki sunucuyu gerçek isteklerle dener; açtığı deneme hesabını siler."""
    c = json.load(open(CONFIG)); site = c["site"]
    for path in ("/", "/gizlilik", "/kosullar", "/destek", "/hesap-silme", "/designs.json"):
        with urllib.request.urlopen(site + path, timeout=40) as x: assert x.status == 200 and b"DESTEK_EPOSTA" not in x.read(), path
    assert json.load(urllib.request.urlopen(site + "/__/firebase/init.json", timeout=40))["projectId"] == c["projectId"], "init.json"
    a = "https://identitytoolkit.googleapis.com/v1/accounts"; code, j = request("POST", f"{a}:signUp?key={c['apiKey']}", {"returnSecureToken": True}); assert code == 200, j
    doc = f"projects/{c['projectId']}/databases/(default)/documents"; name = f"{doc}/invites/DenemeDavt"; fs = f"https://firestore.googleapis.com/v1/{doc}"
    field = lambda owner: {"writes": [{"update": {"name": name, "fields": {"owner": {"stringValue": owner}, "json": {"stringValue": "{}"}, "open": {"booleanValue": False}, "rsvp": {"booleanValue": False}}}, "updateTransforms": [{"fieldPath": "at", "setToServerValue": "REQUEST_TIME"}]}]}
    try:
        assert request("POST", f"{fs}:commit", field("baskasi"), j["idToken"])[0] == 403, "kurallar başkası adına yazmayı engellemedi"
        r = request("POST", f"{fs}:commit", field(j["localId"]), j["idToken"]); assert r[0] == 200, r
        assert request("GET", f"{fs}/invites/DenemeDavt")[0] == 403, "kapalı davet herkese açık"
        assert request("POST", f"{fs}:commit", {"writes": [{"delete": name}]}, j["idToken"])[0] == 200
    finally: request("POST", f"{a}:delete?key={c['apiKey']}", {"idToken": j["idToken"]})
    print("Sunucu denemesi geçti:", site)


if __name__ == "__main__": {"hazirla": prepare, "dene": test}[sys.argv[1]]()
