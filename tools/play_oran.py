# play_oran.py sa.json <sürüm adı> <kesir> [--gonder] : yayındaki kademeli sürümün oranını değiştirir (1 = herkes). --gonder yoksa yalnız doğrular.
import sys,os,requests
sys.path.insert(0,os.path.dirname(os.path.abspath(__file__)))
from play_api import token,API
name,frac,go=sys.argv[2],float(sys.argv[3]),'--gonder' in sys.argv
s=requests.Session(); s.headers["Authorization"]="Bearer "+token(sys.argv[1])
def ok(r):
    if r.status_code>=300: print("HATA",r.status_code,r.text[:800]); sys.exit(1)
    return r.json() if r.text else {}
e=ok(s.post(API+"/edits"))["id"]
for track in("production","wear:production"):
    rel=ok(s.get(f"{API}/edits/{e}/tracks/{track}"))["releases"]
    cur=[r for r in rel if r.get("name")==name and r["status"]=="inProgress"]; assert len(cur)==1,(track,[(r.get("name"),r["status"]) for r in rel])
    r=cur[0]; old=r["userFraction"]; assert frac>old,(old,frac)
    if frac<1: r["userFraction"]=frac
    else: r.pop("userFraction"); r["status"]="completed"; rel=[r]
    ok(s.put(f"{API}/edits/{e}/tracks/{track}",json={"track":track,"releases":rel})); print(track,r["versionCodes"],old,"->",frac)
ok(s.post(f"{API}/edits/{e}:validate")); print("doğrulandı")
if go: ok(s.post(f"{API}/edits/{e}:commit")); print("GÖNDERİLDİ")
else: print("taslak silindi",s.delete(f"{API}/edits/{e}").status_code)
