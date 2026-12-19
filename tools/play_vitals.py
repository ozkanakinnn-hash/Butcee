"""Play Developer Reporting API: son 30 günün çökme/ANR kayıtları (sürüm koduna göre).
Kullanım: python3 tools/play_vitals.py <servis-hesabı.json> [paket] [sürüm_kodu]
Anahtar dosyası depoya girmez; kullandıktan sonra sil. Çıkış kodu 1 = o sürümde çökme var."""
import sys, datetime, requests
from google.oauth2 import service_account
from google.auth.transport.requests import Request

sa = sys.argv[1]; pkg = sys.argv[2] if len(sys.argv) > 2 else "akin.ai2"
only = sys.argv[3] if len(sys.argv) > 3 else None
c = service_account.Credentials.from_service_account_file(sa, scopes=["https://www.googleapis.com/auth/playdeveloperreporting"])
c.refresh(Request()); h = {"Authorization": "Bearer " + c.token}
B = f"https://playdeveloperreporting.googleapis.com/v1beta1/apps/{pkg}"
now = datetime.datetime.utcnow(); st = now - datetime.timedelta(days=30); en = now - datetime.timedelta(hours=2)
iv = {"interval.startTime.year": st.year, "interval.startTime.month": st.month, "interval.startTime.day": st.day,
      "interval.endTime.year": en.year, "interval.endTime.month": en.month, "interval.endTime.day": en.day, "interval.endTime.hours": en.hour}
r = requests.get(B + "/errorIssues:search", headers=h, params={"pageSize": 50, **iv}); r.raise_for_status()
bad = 0
for i in r.json().get("errorIssues", []):
    lo, hi = i["firstAppVersion"]["versionCode"], i["lastAppVersion"]["versionCode"]
    if only and not (int(lo) <= int(only) <= int(hi)): continue
    bad += 1
    print(f'{i["type"]} {i["errorReportCount"]} rapor / {i["distinctUsers"]} kişi  sürüm {lo}-{hi}  {i["location"]} | {i["cause"]} | son {i["lastErrorReportTime"]}')
    rr = requests.get(B + "/errorReports:search", headers=h, params={"pageSize": 1, "filter": f'errorIssueId = {i["name"].split("/")[-1]}', **iv}).json()
    for x in rr.get("errorReports", []): print("    " + "\n    ".join(x["reportText"].splitlines()[:6]))
print("TEMİZ" if bad == 0 else f"{bad} hata kaydı")
sys.exit(1 if bad else 0)
