#!/usr/bin/env bash
# runs inside the emulator: installs the APK, walks both designs, saves screenshots to shots/
mkdir -p shots
APK="$1"
cp "$APK" t.apk && zip -qd t.apk 'lib/*' ; "$ANDROID_HOME/build-tools/34.0.0/zipalign" -f 4 t.apk a.apk
"$ANDROID_HOME/build-tools/34.0.0/apksigner" sign --ks grab.keystore --ks-key-alias grabkey --ks-pass pass:grabbuild123 a.apk
adb install a.apk
adb shell pm grant work.ariful.grab android.permission.POST_NOTIFICATIONS || true
adb shell monkey -p work.ariful.grab -c android.intent.category.LAUNCHER 1
sleep 25
shot() { adb exec-out screencap -p > "shots/$1.png"; }
tap() { python3 ci/tap.py "$@"; sleep 3; }
shot oneui-home
tap Settings last
shot oneui-settings
tap Material
shot m3e-settings
adb shell input swipe 160 500 160 120; sleep 2
shot m3e-settings-2
tap Home last
shot m3e-home
tap Library last
shot m3e-library
tap Settings last
adb shell input swipe 160 150 160 600; sleep 1
adb shell input swipe 160 150 160 600; sleep 1
tap class:android.widget.Switch
shot m3e-dark-settings
tap Home last
shot m3e-dark-home
tap Library last
shot m3e-dark-library
