#!/usr/bin/env python3
"""Google Play mağaza sayfası: metinler + görseller. Sürüm yayınlamaz, incelemeye göndermez.
  play_magaza.py kontrol | durum | magaza     Ortam: PLAY_SERVICE_ACCOUNT (JSON), PACKAGE_NAME
API'nin YAPAMADIĞI (yalnız Play Console): uygulama açma, ilk .aab yüklemesi, içerik derecelendirmesi, hedef kitle, reklam beyanı.
Günlük herkese açıktır: hesap e-postası veya iletişim bilgisi yazdırılmaz."""
import json, os, re, struct, sys, time, urllib.error, urllib.parse, urllib.request

HERE = os.path.dirname(os.path.abspath(__file__)); PKG = os.environ.get("PACKAGE_NAME", "akin.ai4")
META = json.load(open(os.path.join(HERE, "metin.json"), encoding="utf-8")); LOCALES = ("tr-TR", "en-US")
HOST = "https://androidpublisher.googleapis.com"; BASE = f"/androidpublisher/v3/applications/{PKG}/edits"
LIMITS = {"title": 30, "shortDescription": 80, "fullDescription": 4000}


def images(loc):
    d = os.path.join(HERE, loc)
    return {"icon": [os.path.join(HERE, "ikon-512.png")], "featureGraphic": [os.path.join(d, "tanitim.png")],
            "phoneScreenshots": [os.path.join(d, f"{n}.png") for n in range(1, 7)]}


def check():
    bad = []
    for loc in LOCALES:
        for k, n in LIMITS.items():
            if not 0 < len(META[loc][k]) <= n: bad.append(f"{loc} {k}: {len(META[loc][k])}/{n}")
        for kind, files in images(loc).items():
            for f in files:
                w, h = struct.unpack(">II", open(f, "rb").read(24)[16:24])
                ok = (w, h) == {"icon": (512, 512), "featureGraphic": (1024, 500)}.get(kind, (1920, 1080))
                if not ok or os.path.getsize(f) > (1 if kind == "icon" else 8) * 2**20: bad.append(f"{f}: {w}x{h}")
    print("DURUM yerel kontrol:", bad or "tamam")
    if bad: sys.exit(1)


def account(raw):
    """Telefondan yapıştırılan JSON'daki sarılmış satırları ve anahtarı onarır."""
    try: d = json.loads(raw)
    except ValueError: d = {k: m[1] for k in ("client_email", "private_key") if (m := re.search(rf'"{k}"\s*:\s*"([^"]+)"', raw))}
    if not d.get("client_email") or not d.get("private_key"): sys.exit("PLAY_SERVICE_ACCOUNT okunamadı: JSON dosyasının tamamını yapıştırın")
    mail = re.sub(r"\s", "", d["client_email"])
    core = re.sub(r"-----[A-Z ]+-----", "", d["private_key"]); core = re.sub(r"\\\s*n|\s", "", core)
    pem = "-----BEGIN PRIVATE KEY-----\n" + "\n".join(core[i:i + 64] for i in range(0, len(core), 64)) + "\n-----END PRIVATE KEY-----\n"
    return mail, pem


def token():
    import jwt
    mail, pem = account(os.environ["PLAY_SERVICE_ACCOUNT"]); now = int(time.time()); aud = "https://oauth2.googleapis.com/token"
    a = jwt.encode({"iss": mail, "scope": "https://www.googleapis.com/auth/androidpublisher", "aud": aud, "iat": now, "exp": now + 3000}, pem, algorithm="RS256")
    data = urllib.parse.urlencode({"grant_type": "urn:ietf:params:oauth:grant-type:jwt-bearer", "assertion": a}).encode()
    try: return json.load(urllib.request.urlopen(aud, data))["access_token"]
    except urllib.error.HTTPError as e: sys.exit(f"Anahtar kabul edilmedi ({e.code}): {json.load(e).get('error')}")


class Api:
    def __init__(self): self.tok = token()

    def __call__(self, method, path, body=None, png=None, soft=False):
        data = png if png is not None else json.dumps(body).encode() if body is not None else (b"" if method == "POST" else None)
        r = urllib.request.Request(HOST + path, data=data, method=method, headers={"Authorization": "Bearer " + self.tok,
                                   "Content-Type": "image/png" if png is not None else "application/json"})
        try:
            with urllib.request.urlopen(r) as f: out = f.read(); return json.loads(out) if out else {}
        except urllib.error.HTTPError as e:
            msg = e.read().decode(errors="replace")
            try: msg = json.loads(msg)["error"]["message"]
            except (ValueError, KeyError): pass
            if soft: return {"hata": msg}
            hint = {404: " | Uygulama açılmamış ya da ilk .aab Play Console'dan yüklenmemiş", 401: "", 403: " | Hizmet hesabı Play Console'a davet edilmemiş ya da izni eksik"}.get(e.code, "")
            sys.exit(f"API {e.code} {method} {path.split('/edits')[-1]}: {msg}{hint}")


def commit(api, eid):
    """Önce 'incelemeye gönderme' seçeneğiyle; taslak uygulamada bu seçenek yoksa düz kaydeder (taslak zaten gönderilmez)."""
    r = api("POST", f"{BASE}/{eid}:commit?changesNotSentForReview=true", soft=True)
    if "hata" in r and "changesNotSentForReview" in r["hata"]:
        tracks = api("GET", f"{BASE}/{eid}/tracks").get("tracks", [])
        if any(x.get("status") in ("completed", "inProgress") for t in tracks for x in t.get("releases", [])):
            sys.exit("Yayında sürüm var: kaydetmek incelemeye gönderir. Durduruldu, hiçbir şey değişmedi.")
        r = api("POST", f"{BASE}/{eid}:commit", soft=True)
    if "hata" in r: sys.exit("Kaydedilemedi: " + r["hata"])


def main(mode):
    check()
    if mode == "kontrol": return
    api = Api(); eid = api("POST", BASE, {})["id"]
    if mode == "durum":
        for t in api("GET", f"{BASE}/{eid}/tracks").get("tracks", []):
            print("DURUM kanal", t["track"], [(x.get("name"), x.get("status"), x.get("versionCodes")) for x in t.get("releases", [])])
        print("DURUM metinler:", [(l["language"], l.get("title")) for l in api("GET", f"{BASE}/{eid}/listings").get("listings", [])])
        api("DELETE", f"{BASE}/{eid}"); return
    for loc in LOCALES:
        api("PUT", f"{BASE}/{eid}/listings/{loc}", dict(META[loc], language=loc))
        for kind, files in images(loc).items():
            api("DELETE", f"{BASE}/{eid}/listings/{loc}/{kind}")
            for f in files: api("POST", f"/upload{BASE}/{eid}/listings/{loc}/{kind}?uploadType=media", png=open(f, "rb").read())
            print("DURUM", loc, kind, len(files))
    commit(api, eid); print("DURUM mağaza sayfası kaydedildi | Sürüm yayınlanmadı")


if __name__ == "__main__": main(sys.argv[1])
