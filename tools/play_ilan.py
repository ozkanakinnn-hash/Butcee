# ilan.py sa.json [--gonder] : mağaza metni, öne çıkan görsel ve 8 telefon görseli (tr+en). Başlık ve saat görselleri değişmez.
import sys,glob,re,requests
sys.path.insert(0,'/home/user/Butcee/tools')
from play_api import token,API,UP
R='/home/user/Butcee/docs/store/'; go='--gonder' in sys.argv
s=requests.Session(); s.headers["Authorization"]="Bearer "+token(sys.argv[1])
def ok(r):
    if r.status_code>=300: print("HATA",r.status_code,r.text[:600]); sys.exit(1)
    return r.json() if r.text else {}
aso=open(R+'aso-plan.md',encoding='utf8').read()
short={'tr-TR':re.search(r'\*\*Kısa açıklama \(\d+\):\*\* (.+)',aso)[1].strip(),'en-US':re.search(r'\*\*Short description \(\d+\):\*\* (.+)',aso)[1].strip()}
e=ok(s.post(API+"/edits"))["id"]
for l,d,g in(('tr-TR','tr','feature_graphic_1024x500.png'),('en-US','en','feature_graphic_1024x500_en.png')):
    u=f"{API}/edits/{e}/listings/{l}"; cur=ok(s.get(u))
    full=open(f"{R}listing/{l}.txt",encoding='utf8').read().strip(); assert len(full)<=4000 and len(short[l])<=80
    ok(s.put(u,json={"language":l,"title":cur["title"],"shortDescription":short[l],"fullDescription":full,"video":cur.get("video","")}))
    for k,fs in(("featureGraphic",[R+g]),("phoneScreenshots",sorted(glob.glob(f"{R}screens/{d}/0*.png")))):
        assert len(fs)==(1 if k=="featureGraphic" else 8)
        ok(s.delete(f"{u}/{k}"))
        for f in fs: ok(s.post(f"{UP}/edits/{e}/listings/{l}/{k}?uploadType=media",headers={"Content-Type":"image/png"},data=open(f,'rb')))
        print(l,k,len(ok(s.get(f"{u}/{k}"))["images"]))
ok(s.post(f"{API}/edits/{e}:validate")); print("doğrulandı")
if go: ok(s.post(f"{API}/edits/{e}:commit")); print("GÖNDERİLDİ")
else: print("taslak silindi",s.delete(f"{API}/edits/{e}").status_code)
