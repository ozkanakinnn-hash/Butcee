#!/bin/bash
# Emülatörde ekran akışı testi. android-emulator-runner her satırı `sh -c` ile çalıştırır; pipefail bash ister.
set -o pipefail
mkdir -p build/screens
adb logcat -c || true
flutter drive --driver=test_driver/integration_test.dart --target=integration_test/android_smoke_test.dart "$@" 2>&1 | tee build/screens/test-kaydi.txt
sonuc=$?
# Emülatör adım bitince kapanır: çökme kaydı burada alınır
timeout 30 adb logcat -d -b crash > build/screens/crash.txt 2>/dev/null
timeout 30 adb logcat -d -s flutter:I | tail -400 > build/screens/flutter.txt 2>/dev/null
echo "--- cokme kaydi"; tail -60 build/screens/crash.txt
exit $sonuc
