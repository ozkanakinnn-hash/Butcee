# yukle.py sa.json <kesir> [--gonder]  : telefon + saat AAB, sürüm notu; kademeli. --gonder yoksa yalnız doğrular ve taslağı siler.
import sys,requests
sys.path.insert(0,'/home/user/Butcee/tools')
from play_api import token,API,UP
R='/home/user/Butcee/'; frac=float(sys.argv[2]); go='--gonder' in sys.argv
s=requests.Session(); s.headers["Authorization"]="Bearer "+token(sys.argv[1])
def ok(r):
    if r.status_code>=300: print("HATA",r.status_code,r.text[:800]); sys.exit(1)
    return r.json() if r.text else {}
e=ok(s.post(API+"/edits"))["id"]
notes=[{"language":l,"text":open(f"{R}docs/store/surum-notu/{l}.txt",encoding='utf8').read().strip()} for l in("tr-TR","en-US")]
for mod,track,want in(("app","production",16),("wear","wear:production",1000016)):
    import glob; f=glob.glob(f"{R}{mod}/build/outputs/bundle/release/*.aab"); assert len(f)==1,f
    b=ok(s.post(f"{UP}/edits/{e}/bundles?uploadType=media",headers={"Content-Type":"application/octet-stream"},data=open(f[0],'rb')))
    assert b["versionCode"]==want,b; print(mod,b["versionCode"],b["sha256"][:12])
    if mod=="app": ok(s.post(f"{UP}/edits/{e}/apks/{want}/deobfuscationFiles/proguard?uploadType=media",headers={"Content-Type":"application/octet-stream"},data=open(R+"app/build/outputs/mapping/release/mapping.txt",'rb'))); print("eşleme dosyası yüklendi")
    old=[r for r in ok(s.get(f"{API}/edits/{e}/tracks/{track}")).get("releases",[]) if r.get("status")=="completed"]
    new={"name":"1.3.0","versionCodes":[str(want)],"releaseNotes":notes}
    new.update({"status":"inProgress","userFraction":frac} if frac<1 else {"status":"completed"})
    ok(s.put(f"{API}/edits/{e}/tracks/{track}",json={"track":track,"releases":[new]+(old if frac<1 else [])}))
ok(s.post(f"{API}/edits/{e}:validate")); print("doğrulandı")
if go: print("GÖNDERİLDİ",ok(s.post(f"{API}/edits/{e}:commit")).get("id") is not None)
else: print("taslak silindi",s.delete(f"{API}/edits/{e}").status_code)
