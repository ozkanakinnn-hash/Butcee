#!/usr/bin/env python3
"""Install the pinned Poing v5.1.0 package and optional Godot 4.7.2 native files.
No account credentials. --archive/--native-dir support verified offline archives.
Use --enable only on a development checkout to activate the editor plugin.
"""
import argparse
import hashlib
import io
from pathlib import Path, PurePosixPath
import re
import shutil
import tempfile
import urllib.request
import zipfile

VERSION = "5.1.0"
GODOT_VERSION = "4.7.2"
RELEASE = f"https://github.com/poingstudios/godot-admob-plugin/releases/download/v{VERSION}/"
EDITOR = (f"poing-godot-admob-v{VERSION}.zip", "8c53ff52719edf6a81cc7d32a9cdaad2d9e11693c85faca25008a1c19355726f")
NATIVE = {
    "android": (f"android-template-v{GODOT_VERSION}.zip", "f7fdf644d50c0e231d8f02ae044057e489d0bcafcf50e908a4858477e7ee05ee"),
    "ios": (f"ios-template-v{GODOT_VERSION}.zip", "6e7f1c807761f9c0ad45d335ac4c74acd4bba7a31f9e1c7cd16a5220010cce71"),
}
ROOT = Path(__file__).resolve().parents[1]
TARGET = ROOT / "addons" / "admob"


def archive(spec, local=None):
    name, digest = spec
    if local:
        data = local.read_bytes()
    else:
        with urllib.request.urlopen(RELEASE + name, timeout=60) as response:
            data = response.read()
    if hashlib.sha256(data).hexdigest() != digest:
        raise SystemExit(f"Unexpected SHA-256 for {name}; refusing to install.")
    return data


def extract(data, staging, prefix=None):
    with zipfile.ZipFile(io.BytesIO(data)) as z:
        for member in z.infolist():
            parts = PurePosixPath(member.filename).parts
            if ".." in parts or member.filename.startswith("/") or "\\" in member.filename:
                raise SystemExit("Unsafe archive path.")
            if member.is_dir():
                continue
            if prefix:
                try:
                    i = parts.index(prefix[0])
                except ValueError:
                    continue
                if parts[i:i+len(prefix)] != prefix:
                    continue
                parts = parts[i+len(prefix):]
            if not parts:
                continue
            file = staging.joinpath(*parts)
            file.parent.mkdir(parents=True, exist_ok=True)
            file.write_bytes(z.read(member))


def install_editor(local):
    if TARGET.exists():
        raise SystemExit("addons/admob already exists; use --native-only to add native files.")
    data = archive(EDITOR, local)
    with tempfile.TemporaryDirectory(dir=ROOT) as temp:
        staging = Path(temp) / "admob"
        extract(data, staging, ("addons", "admob"))
        required = ["plugin.cfg", "gdscript/src/api/MobileAds.gd", "gdscript/src/ump/api/UserMessagingPlatform.gd"]
        if not all((staging / f).is_file() for f in required):
            raise SystemExit("Expected addon layout missing.")
        TARGET.parent.mkdir(exist_ok=True)
        shutil.move(str(staging), str(TARGET))
    print(f"Installed verified editor plugin {VERSION}: {TARGET}")


def install_native(local_dir, selected="both"):
    cfg = TARGET / "plugin.cfg"
    if not cfg.is_file() or f'version="{VERSION}"' not in cfg.read_text(encoding="utf-8"):
        raise SystemExit("Install the pinned editor version first.")
    for platform, spec in NATIVE.items():
        if selected != "both" and selected != platform:
            continue
        dest = TARGET / platform / "bin"
        if dest.exists():
            print(f"{platform}: bin already exists; left unchanged (remove manually to reinstall).")
            continue
        data = archive(spec, local_dir / spec[0] if local_dir else None)
        with tempfile.TemporaryDirectory(dir=ROOT) as temp:
            staging = Path(temp) / "bin"
            extract(data, staging)
            marker = staging / "package.gd"
            pattern = "*.aar" if platform == "android" else "*.a"
            if not marker.is_file() or VERSION not in marker.read_text() or not any(staging.rglob(pattern)):
                raise SystemExit(f"Expected {platform} package and native library files missing.")
            dest.parent.mkdir(exist_ok=True)
            shutil.move(str(staging), str(dest))
        print(f"Installed verified {platform} binaries for Godot {GODOT_VERSION}: {dest}")


def enable_editor():
    cfg = ROOT / "project.godot"
    text = cfg.read_text(encoding="utf-8")
    plugin = '"res://addons/admob/plugin.cfg"'
    if plugin in text:
        print("Editor plugin already enabled.")
        return
    if "[editor_plugins]" in text:
        pattern = r"(?ms)(^\[editor_plugins\]\s*\n.*?^enabled=PackedStringArray\()(.*?)(\))"
        match = re.search(pattern, text)
        if not match:
            raise SystemExit("Custom editor_plugins section found; enable AdMob manually in Godot.")
        body = match.group(2).strip()
        text = text[:match.start(2)] + (body + ", " if body else "") + plugin + text[match.end(2):]
    else:
        text += "\n[editor_plugins]\n\nenabled=PackedStringArray(" + plugin + ")\n"
    cfg.write_text(text, encoding="utf-8")
    print("Enabled editor plugin locally. Keep this setting only in checkouts with AdMob installed.")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--archive", type=Path)
    parser.add_argument("--native", action="store_true", help="Install both verified Godot 4.7.2 plugin binary archives.")
    parser.add_argument("--native-only", action="store_true", help="Use the already installed pinned editor plugin.")
    parser.add_argument("--native-dir", type=Path, help="Directory containing both original native ZIPs.")
    parser.add_argument("--platform", choices=["both", "android", "ios"], default="both",
                        help="Install only the requested verified native platform (default: both).")
    parser.add_argument("--enable", action="store_true", help="Enable AdMob in local project.godot.")
    args = parser.parse_args()
    if not args.native_only:
        install_editor(args.archive)
    if args.native or args.native_only:
        install_native(args.native_dir, args.platform)
    if args.enable:
        enable_editor()
    print("Next: verify Android SDK / Godot export templates or macOS Xcode and export DEBUG only.")
