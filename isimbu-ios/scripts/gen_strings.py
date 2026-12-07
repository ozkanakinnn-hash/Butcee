#!/usr/bin/env python3
"""strings_source.py'dan tr/en Localizable.strings üretir ve kod ile eşliği denetler.

Kullanım:
  python3 ios/scripts/gen_strings.py          # dosyaları yaz + denetle
  python3 ios/scripts/gen_strings.py --check  # yalnızca denetle (dosyalar güncel değilse hata)
"""
import os
import re
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from strings_source import STRINGS  # noqa: E402

APP = os.path.join(HERE, "..", "Isletmem")
LANGS = {"tr": 0, "en": 1}
SPEC = re.compile(r"%(?:\d+\$)?[@dlf]+")


def escape(s):
    return s.replace("\\", "\\\\").replace('"', '\\"').replace("\n", "\\n")


def render(idx):
    lines = ["/* Bu dosya ios/scripts/gen_strings.py ile üretilir; elle düzenlemeyin. */", ""]
    for key in sorted(STRINGS):
        lines.append(f'"{key}" = "{escape(STRINGS[key][idx])}";')
    return "\n".join(lines) + "\n"


def swift_sources():
    for root, _, files in os.walk(APP):
        for f in files:
            if f.endswith(".swift"):
                path = os.path.join(root, f)
                with open(path, encoding="utf-8") as fh:
                    yield path, fh.read()


def check():
    errors = []
    enums = {}
    used = set()
    sources = list(swift_sources())
    for _, text in sources:
        for m in re.finditer(r"enum\s+(\w+)\s*:\s*String[^{]*\{\s*case\s+([^\n]+)", text):
            enums[m.group(1)] = [c.strip() for c in m.group(2).split(",")]
    for path, text in sources:
        rel = os.path.relpath(path, APP)
        for m in re.finditer(r'\bLf?\("([^"]*)"', text):
            key = m.group(1)
            if "\\(" in key:
                prefix = key.split("\\(")[0]
                ok = [e for e, cases in enums.items() if all(prefix + c in STRINGS for c in cases)]
                if not ok:
                    errors.append(f"{rel}: dinamik anahtar '{prefix}…' için hiçbir enum'un tüm durumları tanımlı değil")
                else:
                    used.update(prefix + c for c in enums[ok[0]])
            elif key not in STRINGS:
                errors.append(f"{rel}: eksik anahtar '{key}'")
            else:
                used.add(key)
        for m in re.finditer(r'"((?:csv|checklist_preset)_\w+)"', text):
            if m.group(1) not in STRINGS:
                errors.append(f"{rel}: eksik anahtar '{m.group(1)}'")
            used.add(m.group(1))
    for key, (tr, en) in STRINGS.items():
        if not tr.strip() or not en.strip():
            errors.append(f"boş çeviri: {key}")
        if sorted(SPEC.findall(tr)) != sorted(SPEC.findall(en)):
            errors.append(f"biçim belirteci uyuşmuyor: {key}")
        if key.endswith("_fmt") and not SPEC.search(tr):
            errors.append(f"_fmt anahtarında belirteç yok: {key}")
    unused = sorted(set(STRINGS) - used)
    if unused:
        print("Uyarı: kullanılmayan anahtarlar:", ", ".join(unused))
    return errors


def main():
    only_check = "--check" in sys.argv
    errors = check()
    for lang, idx in LANGS.items():
        path = os.path.join(APP, f"{lang}.lproj", "Localizable.strings")
        content = render(idx)
        current = open(path, encoding="utf-8").read() if os.path.exists(path) else ""
        if only_check:
            if current != content:
                errors.append(f"{lang}.lproj/Localizable.strings güncel değil; gen_strings.py çalıştırın")
        else:
            with open(path, "w", encoding="utf-8") as fh:
                fh.write(content)
    if errors:
        print("\n".join(errors))
        sys.exit(1)
    print(f"Tamam: {len(STRINGS)} anahtar, tr/en eşit.")


if __name__ == "__main__":
    main()
