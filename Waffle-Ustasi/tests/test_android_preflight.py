"""Portable unit checks for the isolated debug build preflight (not an Android build)."""
import importlib.util
import os
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch
import zipfile

spec = importlib.util.spec_from_file_location(
    "builder", Path(__file__).resolve().parent.parent / "tools" / "build_android_alpha4.py"
)
builder = importlib.util.module_from_spec(spec)
spec.loader.exec_module(builder)

class AndroidPreflightTests(unittest.TestCase):
    def test_version_parsing(self):
        self.assertEqual(builder.version_tuple("36.1.0"), (36, 1, 0))
        self.assertEqual(builder.version_tuple("invalid"), (0, 0, 0))

    def test_missing_prerequisites(self):
        with tempfile.TemporaryDirectory() as directory, patch.object(builder, "find_sdk", return_value=None):
            results, issues, signer, align = builder.preflight(
                None, templates_arg=Path(directory), java_arg=Path(directory)
            )
            self.assertIsNone(signer)
            self.assertIsNone(align)
            self.assertTrue(any("Godot executable" in s for s in issues))
            self.assertTrue(any("export template" in s for s in issues))
            self.assertTrue(any("JDK missing" in s for s in issues))
            self.assertTrue(any("SDK not found" in s for s in issues))

    def test_sdk_detection_uses_explicit_root(self):
        with tempfile.TemporaryDirectory() as directory:
            self.assertEqual(builder.find_sdk(directory), Path(directory).resolve())

    def test_apk_requires_both_architectures_and_assets(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "sample.apk"
            with zipfile.ZipFile(path, "w") as f:
                f.writestr("AndroidManifest.xml", b"test")
                f.writestr("lib/arm64-v8a/libgodot_android.so", b"test")
            with self.assertRaises(ValueError):
                builder.inspect_apk(path)
            with zipfile.ZipFile(path, "a") as f:
                f.writestr("lib/armeabi-v7a/libgodot_android.so", b"test")
                f.writestr("assets/project.binary", b"test")
            builder.inspect_apk(path)  # Structural fixture only; never a signed or runnable APK.

    def test_bad_zip_not_accepted(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "bad.apk"
            path.write_bytes(b"not a zip")
            with self.assertRaises(zipfile.BadZipFile):
                builder.inspect_apk(path)

    def test_preflight_does_not_overwrite_old_build(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "old.apk"
            path.write_bytes(b"existing")
            with patch.object(builder, "preflight", return_value=({}, ["missing"], None, None)), patch("sys.argv", ["build", "--build", "--output", str(path)]):
                self.assertEqual(builder.main(), 2)
            self.assertEqual(path.read_bytes(), b"existing")

if __name__ == "__main__":
    unittest.main(verbosity=2)
