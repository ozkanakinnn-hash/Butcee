"""Simülatör .ips çökme raporlarının nedenini ve çöken iş parçacığını yazar: cokme_ozeti.py KLASÖR"""
import glob, json, sys
fs = sorted(glob.glob(sys.argv[1] + "/*waffle*.ips")); print("DURUM çökme raporu:", len(fs))
if fs: print("::error::Oyun çöktü")
for f in fs:
    d = json.loads(open(f).read().split("\n", 1)[1]); im = d["usedImages"]
    print("DURUM", d.get("captureTime"), d.get("exception"), d.get("termination"), d.get("asi"))
    for fr in (d.get("lastExceptionBacktrace") or [])[:12] + d["threads"][d.get("faultingThread", 0)]["frames"][:25]:
        print("DURUM   ", im[fr["imageIndex"]].get("name"), fr.get("symbol"), fr.get("sourceFile"), fr.get("sourceLine"))
sys.exit(bool(fs))
