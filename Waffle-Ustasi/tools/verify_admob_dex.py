#!/usr/bin/env python3
"""Verify actual class definitions (not mere strings) in the pinned SDK APK."""
import pathlib
import struct
import sys
import zipfile

POING = "Lcom/poingstudios/godot/admob/ads/"
REQUIRED = {
    "Lcom/google/android/libraries/ads/mobile/sdk/rewarded/RewardedAd;",
    "Lcom/google/android/ump/ConsentInformation;",
    "Lcom/google/android/ump/UserMessagingPlatform;",
    *(POING + name + ";" for name in
      ("PoingGodotAdMob", "PoingGodotAdMobRewardedAd",
       "PoingGodotAdMobConsentInformation", "PoingGodotAdMobUserMessagingPlatform")),
}


def defined_classes(dex: bytes) -> set[str]:
    if len(dex) < 112 or not dex.startswith(b"dex\n"):
        raise ValueError("Invalid DEX header")
    u32 = lambda offset: struct.unpack_from("<I", dex, offset)[0]
    string_count, string_off = u32(56), u32(60)
    type_count, type_off = u32(64), u32(68)
    class_count, class_off = u32(96), u32(100)
    for count, offset, width in ((string_count, string_off, 4), (type_count, type_off, 4), (class_count, class_off, 32)):
        if offset + count * width > len(dex):
            raise ValueError("Invalid DEX table")
    result = set()
    for i in range(class_count):
        type_index = u32(class_off + 32 * i)
        if type_index >= type_count:
            raise ValueError("Invalid DEX class type")
        name_index = u32(type_off + 4 * type_index)
        if name_index >= string_count:
            raise ValueError("Invalid DEX name index")
        start = u32(string_off + 4 * name_index)
        for _ in range(5):  # UTF-16 length (ULEB128), then MUTF-8 content
            if start >= len(dex):
                raise ValueError("Invalid DEX string")
            byte = dex[start]
            start += 1
            if byte < 128:
                break
        else:
            raise ValueError("Invalid DEX string length")
        end = dex.index(b"\x00", start)
        result.add(dex[start:end].decode("ascii", errors="replace"))
    return result


def inspect(path: pathlib.Path) -> set[str]:
    classes: set[str] = set()
    with zipfile.ZipFile(path) as apk:
        if apk.testzip() is not None:
            raise ValueError("APK CRC failure")
        for name in apk.namelist():
            if name.startswith("classes") and name.endswith(".dex") and "/" not in name:
                classes.update(defined_classes(apk.read(name)))
    if not classes:
        raise ValueError("No DEX class definitions")
    return classes


if __name__ == "__main__":
    defined = inspect(pathlib.Path(sys.argv[1]))
    missing = REQUIRED - defined
    for name in sorted(REQUIRED):
        print(("MISSING" if name in missing else "VERIFIED CLASS"), name)
    if missing:
        sys.exit(4)
