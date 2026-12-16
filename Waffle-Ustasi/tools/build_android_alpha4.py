#!/usr/bin/env python3
"""Check prerequisites, then explicitly build and verify an isolated offline debug APK.
No downloads, credential requests, signature replacement or global editor-setting edits.
"""
import argparse
import hashlib
import os
import re
import shutil
import subprocess
import sys
import zipfile
from pathlib import Path

PROJECT = Path(__file__).resolve().parent.parent
VERSION = "4.7.2.stable"
PRESET = "Android Alpha 4 Offline Debug"
FINAL_PRESET = "Android Waffle Full Test Offline Debug"
GESTURE_PRESET = "Android Counter Gestures QA Offline Debug"
GESTURE_APK = PROJECT / "build" / "waffle-ustasi-v09-beta3-offline.apk"
CLASSIC_PRESET = "Android Classic Layout QA Offline Debug"
CLASSIC_APK = PROJECT / "build" / "waffle-ustasi-v09-beta2-offline.apk"
BETA_PRESET = "Android GDD2 Beta 1 Offline Debug"
DEFAULT_APK = PROJECT / "build" / "waffle-ustasi-v08-alpha4-debug.apk"
BETA_APK = PROJECT / "build" / "waffle-ustasi-v09-beta1-offline.apk"


def command(tool, *args):
    return subprocess.run([str(tool), *map(str, args)], text=True, capture_output=True, check=False)


def version_tuple(text):
    match = re.match(r"^(\d+)\.(\d+)\.(\d+)", text)
    return tuple(map(int, match.groups())) if match else (0, 0, 0)


def executable(path):
    path = Path(path)
    for p in [path, path.with_suffix(".exe"), path.with_suffix(".bat")]:
        if p.is_file() and (os.name == "nt" or os.access(p, os.X_OK)):
            return p
    return None


def default_template_dir():
    if sys.platform == "darwin":
        base = Path.home() / "Library" / "Application Support"
    elif os.name == "nt":
        base = Path(os.getenv("APPDATA", str(Path.home() / "AppData" / "Roaming")))
    else:
        base = Path(os.getenv("XDG_DATA_HOME", str(Path.home() / ".local" / "share")))
    return base / "godot" / "export_templates" / VERSION


def find_sdk(explicit):
    roots = [explicit, os.getenv("ANDROID_SDK_ROOT"), os.getenv("ANDROID_HOME"),
             Path.home() / "Android" / "Sdk", Path.home() / "Library" / "Android" / "sdk",
             Path(os.getenv("LOCALAPPDATA", str(Path.home() / "AppData" / "Local"))) / "Android" / "Sdk"]
    return next((Path(p).expanduser().resolve() for p in roots if p and Path(p).expanduser().is_dir()), None)


def preflight(godot, sdk_arg=None, templates_arg=None, java_arg=None):
    problems = []
    results = {}
    if not godot or not (shutil.which(str(godot)) or Path(godot).is_file()):
        problems.append("Godot executable missing")
    else:
        result = command(godot, "--version")
        results["godot"] = result.stdout.strip()
        if result.returncode or not results["godot"].startswith(VERSION + "."):
            problems.append("Godot version must be 4.7.2 stable")
    templates = Path(templates_arg).expanduser() if templates_arg else default_template_dir()
    results["templates"] = str(templates)
    if not (templates / "android_debug.apk").is_file():
        problems.append("Matching Godot 4.7.2 Android debug export template missing")
    java_home = Path(java_arg or os.getenv("JAVA_HOME", "")).expanduser() if (java_arg or os.getenv("JAVA_HOME")) else None
    java = executable(java_home / "bin" / "java") if java_home else shutil.which("java")
    javac = executable(java_home / "bin" / "javac") if java_home else shutil.which("javac")
    keytool = executable(java_home / "bin" / "keytool") if java_home else shutil.which("keytool")
    if java:
        output = command(java, "-version")
        results["java"] = (output.stderr or output.stdout).splitlines()[0] if (output.stderr or output.stdout) else ""
    if not (java and javac and keytool):
        problems.append("Complete JDK missing (java, javac, keytool; JDK 17 recommended)")
    elif not re.search(r'version "(?:17|18|19|2[0-9])(?:[.\-"]|$)', results.get("java", "")):
        problems.append("Java 17 or compatible newer JDK required")
    sdk = find_sdk(sdk_arg)
    results["sdk"] = str(sdk) if sdk else None
    signer = align = None
    if sdk is None:
        problems.append("Android SDK not found (ANDROID_SDK_ROOT / --sdk)")
    else:
        if not executable(sdk / "platform-tools" / "adb"):
            problems.append("SDK platform-tools/adb missing")
        build_tools = sorted((sdk / "build-tools").glob("*"), key=lambda p: version_tuple(p.name), reverse=True)
        for candidate in build_tools:
            if version_tuple(candidate.name) >= (35, 0, 1):
                a, b = executable(candidate / "apksigner"), executable(candidate / "zipalign")
                if a and b:
                    signer, align = a, b
                    break
        if not signer:
            problems.append("Android build-tools >=35.0.1 with apksigner and zipalign missing")
        if not any((p / "android.jar").is_file() and p.name.split("-")[-1].isdigit()
                   and int(p.name.split("-")[-1]) >= 35 for p in (sdk / "platforms").glob("android-*")):
            problems.append("Android SDK platform 35 or newer missing")
    return results, problems, signer, align


def inspect_apk(path):
    with zipfile.ZipFile(path) as apk:
        names = apk.namelist()
        if apk.testzip() is not None:
            raise ValueError("APK ZIP integrity check failed")
        required = ["AndroidManifest.xml", "lib/arm64-v8a/", "lib/armeabi-v7a/", "assets/"]
        if not all(any(n.startswith(prefix) for n in names) for prefix in required):
            raise ValueError("Manifest, assets or requested native architectures missing")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--godot", default=shutil.which("godot") or shutil.which("godot4"))
    parser.add_argument("--sdk")
    parser.add_argument("--templates")
    parser.add_argument("--java-home")
    parser.add_argument("--build", action="store_true", help="actually export after successful preflight")
    parser.add_argument("--preset", choices=[PRESET, BETA_PRESET, CLASSIC_PRESET, GESTURE_PRESET, FINAL_PRESET], default=PRESET)
    parser.add_argument("--output", type=Path)
    args = parser.parse_args()
    results, problems, signer, align = preflight(args.godot, args.sdk, args.templates, args.java_home)
    for key, value in results.items():
        print(f"{key}: {value}")
    if problems:
        for problem in problems:
            print(f"MISSING: {problem}")
        print("PRECHECK FAILED — no APK created or modified.")
        return 2
    print("PRECHECK PASSED")
    if not args.build:
        return 0
    output = (args.output or (GESTURE_APK if args.preset == GESTURE_PRESET else CLASSIC_APK if args.preset == CLASSIC_PRESET else BETA_APK if args.preset == BETA_PRESET else DEFAULT_APK)).expanduser().resolve()
    if output.exists() or output.suffix.lower() != ".apk":
        print("Refusing to overwrite an existing file or non-APK path.")
        return 2
    output.parent.mkdir(parents=True, exist_ok=True)
    # Configure Java SDK and Android SDK paths in the Godot Editor Settings once.
    # --sdk/--java-home/--templates are discovery overrides, not global configuration edits.
    imp = subprocess.run([args.godot, "--headless", "--path", str(PROJECT), "--editor", "--import", "--quit"], check=False)
    if imp.returncode:
        print("Resource import failed, no verified APK.")
        return 3
    exported = subprocess.run([args.godot, "--headless", "--path", str(PROJECT), "--export-debug", args.preset, str(output)], check=False)
    if exported.returncode or not output.is_file():
        print("Export failed, no verified APK.")
        return 3
    try:
        inspect_apk(output)
    except (OSError, ValueError, zipfile.BadZipFile) as exc:
        print(f"APK verification failed: {exc}")
        return 4
    signature = command(signer, "verify", "--verbose", str(output))
    alignment = command(align, "-c", "4", str(output))
    if signature.returncode or alignment.returncode:
        print("APK signature or alignment verification failed.")
        return 4
    digest = hashlib.sha256(output.read_bytes()).hexdigest()
    print(f"APK VERIFIED: {output}\nSHA256: {digest}")
    print("Physical-device installation and gameplay testing remain separate.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
