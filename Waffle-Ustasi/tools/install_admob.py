#!/usr/bin/env python3
"""Install exactly the reviewed Poing v5.1.0 editor package; no live credentials.
Run from any directory on a development machine with GitHub HTTPS access.
Optional --archive accepts the original downloaded ZIP for offline installation.
Native libraries are installed by the plugin's documented AdMob Manager.
"""
import argparse
import hashlib
import io
from pathlib import Path, PurePosixPath
import shutil
import tempfile
import urllib.request
import zipfile

VERSION = "5.1.0"
ARCHIVE_SHA = "8c53ff52719edf6a81cc7d32a9cdaad2d9e11693c85faca25008a1c19355726f"
URL = f"https://github.com/poingstudios/godot-admob-plugin/releases/download/v{VERSION}/poing-godot-admob-v{VERSION}.zip"
ROOT = Path(__file__).resolve().parents[1]
parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("--archive", type=Path)
args = parser.parse_args()
target = ROOT / "addons" / "admob"
if target.exists():
    raise SystemExit("addons/admob already exists; back it up and remove it manually before reinstalling.")
data = args.archive.read_bytes() if args.archive else urllib.request.urlopen(URL, timeout=60).read()
if hashlib.sha256(data).hexdigest() != ARCHIVE_SHA:
    raise SystemExit("Unexpected SHA-256; refusing to install.")
with zipfile.ZipFile(io.BytesIO(data)) as z, tempfile.TemporaryDirectory(dir=ROOT) as temp:
    staging = Path(temp) / "admob"
    for member in z.infolist():
        parts = PurePosixPath(member.filename).parts
        if ".." in parts or member.filename.startswith("/") or "\\" in member.filename:
            raise SystemExit("Unsafe archive path.")
        try:
            i = parts.index("addons")
        except ValueError:
            continue
        if parts[i:i+2] != ("addons", "admob") or member.is_dir():
            continue
        file = staging.joinpath(*parts[i+2:])
        file.parent.mkdir(parents=True, exist_ok=True)
        file.write_bytes(z.read(member))
    required = ["plugin.cfg", "gdscript/src/api/MobileAds.gd", "gdscript/src/ump/api/UserMessagingPlatform.gd"]
    if not all((staging / f).is_file() for f in required):
        raise SystemExit("Expected addon layout missing.")
    target.parent.mkdir(exist_ok=True)
    shutil.move(str(staging), str(target))
print(f"Installed Poing AdMob {VERSION}: {target}")
print("Enable AdMob in Godot Project Settings > Plugins, install matching native libraries, then export DEBUG only.")
