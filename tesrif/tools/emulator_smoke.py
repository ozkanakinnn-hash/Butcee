#!/usr/bin/env python3
"""Emülatörde küçültülmüş yayın APK'sını baştan sona dener. Kullanım: emulator_smoke.py <apk> <çıktı klasörü>"""
import os, re, subprocess, sys, time
import xml.etree.ElementTree as ET

APK, OUT = sys.argv[1], sys.argv[2]
os.makedirs(OUT, exist_ok=True)


def adb(*a, binary=False):
    r = subprocess.run(["adb", *a], capture_output=True, timeout=120)
    return r.stdout if binary else r.stdout.decode(errors="replace")


def nodes():
    adb("shell", "uiautomator", "dump", "/sdcard/ui.xml")
    xml = adb("exec-out", "cat", "/sdcard/ui.xml")
    try:
        return list(ET.fromstring(xml[xml.index("<?xml"):]).iter("node"))
    except (ValueError, ET.ParseError):
        return []


def find(tag, wait=60):
    end = time.time() + wait
    while time.time() < end:
        for n in nodes():
            if n.get("text") == "Wait" and "isn't responding" in "".join(m.get("text", "") for m in nodes()):
                tap(n)
            if n.get("resource-id") == tag:
                return n
        time.sleep(1)
    shot("HATA")
    sys.exit(f"'{tag}' görünmedi\n" + adb("logcat", "-d", "-b", "crash")[-6000:])


def tap(n):
    x1, y1, x2, y2 = map(int, re.findall(r"\d+", n.get("bounds")))
    adb("shell", "input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2))
    time.sleep(1.2)


def shot(name):
    time.sleep(2.5)
    open(f"{OUT}/{name}.png", "wb").write(adb("exec-out", "screencap", "-p", binary=True))


APP = "akin.ai6/akin.tesrif.MainActivity"


def write(tag, text):
    """Emülatörün "yanıt vermiyor" penceresi yazıyı yutabilir: girildiği görülene dek yinelenir."""
    for _ in range(4):
        tap(find(tag)); adb("shell", "input", "text", text); time.sleep(1)
        ok = any(n.get("text") == text for n in nodes())
        adb("shell", "input", "keyevent", "BACK"); time.sleep(1)
        if ok: return
    shot("HATA"); sys.exit(f"'{tag}' alanına yazılamadı")


print(adb("install", "-r", APK))
adb("logcat", "-c")
adb("shell", "am", "start", "-W", "-n", APP)
find("new_event"); shot("1-ilk"); tap(find("new_event")); tap(find("type_dugun"))
write("name_a", "Elif"); write("name_b", "Can"); tap(find("done")); find("card"); shot("2-davetiye")
tap(find("change_design")); find("designs_done"); shot("3-tasarimlar"); tap(find("designs_done"))
tap(find("edit_place")); tap(find("pick_date")); tap(find("next_month")); tap(find("day_15")); tap(find("pick_start")); tap(find("hour_20")); tap(find("time_done")); shot("4-toren"); tap(find("done"))
tap(find("tab_guests")); tap(find("add_guests")); tap(find("add_one")); write("guest_name", "Zeynep"); tap(find("guest_add")); tap(find("back")); find("person"); shot("5-davetliler")
tap(find("tab_plan")); tap(find("todo")); shot("6-hazirlik")
# Kapanıp açılınca davet durmalı
adb("shell", "am", "force-stop", "akin.ai6")
adb("shell", "am", "start", "-W", "-n", APP)
tap(find("event")); find("card"); shot("7-yeniden")
crash = adb("logcat", "-d", "-b", "crash")
if "akin.ai6" in crash:
    sys.exit("ÇÖKME\n" + crash[-6000:])
print("EMÜLATÖR DENEMESİ GEÇTİ")
