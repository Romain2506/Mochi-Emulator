#!/usr/bin/env bash
# Only run on the disposable GitHub Actions emulator.
set -euo pipefail
[[ "${GITHUB_ACTIONS:-}" == true && "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" == 1 ]]
pkg=com.mochi.emulator.debug
mkdir -p smoke
trap 'adb logcat -b crash -d > smoke/crash.txt' EXIT
apk=app/build/outputs/apk/debug/app-debug.apk
unzip -Z1 "$apk" | grep "^lib/" | tee smoke/libraries.txt
for abi in arm64-v8a armeabi-v7a x86_64; do
    for core in gambatte mgba melonds; do
        grep -Fx "lib/$abi/lib$core-jni.so" smoke/libraries.txt
    done
done
adb shell getprop ro.product.cpu.abilist | tee smoke/abi.txt
# Exercise an in-place update with a lower version and the runner's ephemeral debug certificate.
tools="$ANDROID_HOME/build-tools/35.0.0"
fixture=$(mktemp -d)
cat > "$fixture/AndroidManifest.xml" <<XML
<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="$pkg" android:versionCode="1">
    <uses-sdk android:minSdkVersion="24" android:targetSdkVersion="35"/>
    <application android:hasCode="false" android:debuggable="true"/>
</manifest>
XML
"$tools/aapt2" link -I "$ANDROID_HOME/platforms/android-35/android.jar" --manifest "$fixture/AndroidManifest.xml" -o "$fixture/base.apk"
"$tools/apksigner" sign --ks "${MOCHI_CI_DEBUG_KEYSTORE:?Missing disposable test signer}" --ks-pass pass:android --key-pass pass:android "$fixture/base.apk"
adb install "$fixture/base.apk" 2>&1 | tee smoke/baseline.txt
# Populate the private paths used by cartridge, quick and automatic saves before updating.
id=0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef
adb shell run-as "$pkg" mkdir -p no_backup
for suffix in .sav .mgba.state .mgba.state.2 .mgba.state.auto .mgba.state.png; do
    printf 'Mochi update probe %s\n' "$suffix" | adb shell -T "run-as $pkg tee no_backup/$id$suffix" > "$fixture/$suffix"
done
adb install -r "$apk" 2>&1 | tee smoke/install.txt
for suffix in .sav .mgba.state .mgba.state.2 .mgba.state.auto .mgba.state.png; do
    adb exec-out run-as "$pkg" cat "no_backup/$id$suffix" | cmp "$fixture/$suffix" -
    printf 'Unchanged after update: %s\n' "$suffix"
done | tee smoke/update-saves.txt
adb shell dumpsys package "$pkg" > smoke/package.txt
grep -F "primaryCpuAbi=x86_64" smoke/package.txt
adb shell settings put system accelerometer_rotation 1
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard

rotate() {
    if [[ "$1" == 1 ]]; then
        adb emu sensor set acceleration 9.8:0:0
    else
        adb emu sensor set acceleration 0:9.8:0
    fi
    sleep 3
}

check_home() {
    local name=$1
    for attempt in {1..8}; do
        sleep 1
        adb shell uiautomator dump /sdcard/home.xml >/dev/null || continue
        adb exec-out cat /sdcard/home.xml > "smoke/$name.xml"
        if grep -q "package=\"$pkg\"" "smoke/$name.xml" && grep -q 'Ta bibliothèque' "smoke/$name.xml"; then
            break
        fi
    done
    adb shell dumpsys window displays > "smoke/$name-display.txt"
    adb exec-out screencap -p > "smoke/$name.png"
    python3 - "$name" <<'PY'
import struct, sys, xml.etree.ElementTree as ET
name = sys.argv[1]
root = ET.parse(f"smoke/{name}.xml")
assert any(n.get("package") == "com.mochi.emulator.debug" and "Ta bibliothèque" in n.get("text", "") for n in root.iter()), "Home screen missing"
with open(f"smoke/{name}.png", "rb") as f:
    width, height = struct.unpack(">II", f.read(24)[16:])
assert (width > height if "landscape" in name else height > width), (name, width, height)
print(name, width, height)
PY
}

rotate 0
adb shell am start -W -S -n "$pkg/com.mochi.emulator.MainActivity"
check_home portrait
rotate 1
check_home rotated-landscape
adb shell am start -W -S -n "$pkg/com.mochi.emulator.MainActivity"
check_home landscape
rotate 0
check_home rotated-portrait
adb install app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w "$pkg.test/androidx.test.runner.AndroidJUnitRunner" | tee smoke/instrumentation.txt
for screen in settings menu-portrait menu-landscape; do
    if adb shell run-as "$pkg" test -s "cache/$screen.png"; then
        adb exec-out run-as "$pkg" cat "cache/$screen.png" > "smoke/$screen.png"
    fi
done
grep -Eq 'OK \([1-9][0-9]* tests?\)' smoke/instrumentation.txt
