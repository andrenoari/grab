#!/usr/bin/env bash
# builds the Grab Engine companion apk: manifest + native libs only (no code, no launcher icon)
set -euo pipefail
SDK="${ANDROID_SDK:?set ANDROID_SDK}"
BT="$SDK/build-tools/34.0.0"
AJ="$SDK/platforms/android-34/android.jar"
export JAVA_HOME="${JAVA_HOME:?set JAVA_HOME}"
PATH="$JAVA_HOME/bin:$PATH"
rm -rf engine-src unsigned-engine.apk engine-aligned.apk
mkdir -p engine-src/lib/arm64-v8a
python3 - <<'PY'
import zipfile, os
z = zipfile.ZipFile("Grab-1.1.apk")
for n in z.namelist():
    if n.startswith("lib/arm64-v8a/") and n.endswith(".so"):
        open("engine-src/lib/arm64-v8a/" + n.split("/")[-1], "wb").write(z.read(n))
raw = z.read("res/raw/ytdlp")
open("engine-src/lib/arm64-v8a/libytdlp.so", "wb").write(raw)
print("engine libs staged:", sorted(os.listdir("engine-src/lib/arm64-v8a")))
PY
cat > engine-src/AndroidManifest.xml <<'XML'
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android"
    package="work.ariful.grab.engine"
    android:versionCode="1" android:versionName="1.0">
  <uses-sdk android:minSdkVersion="29" android:targetSdkVersion="34"/>
  <application android:label="Grab Engine" android:hasCode="false" android:extractNativeLibs="true"/>
</manifest>
XML
"$BT/aapt2" link -o engine-base.apk -I "$AJ" --manifest engine-src/AndroidManifest.xml
python3 - <<'PY'
import zipfile, os
src = zipfile.ZipFile("engine-base.apk")
out = zipfile.ZipFile("unsigned-engine.apk", "w")
for item in src.infolist():
    out.writestr(item, src.read(item.filename))
for lp in sorted(os.listdir("engine-src/lib/arm64-v8a")):
    zi = zipfile.ZipInfo("lib/arm64-v8a/" + lp)
    zi.compress_type = zipfile.ZIP_DEFLATED
    zi.external_attr = 0o644 << 16
    out.writestr(zi, open("engine-src/lib/arm64-v8a/" + lp, "rb").read())
out.close()
print("packed unsigned-engine.apk", os.path.getsize("unsigned-engine.apk"))
PY
"$BT/zipalign" -f 4 unsigned-engine.apk engine-aligned.apk
PW=$(grep -i storepass signing.properties | head -1 | cut -d= -f2)
"$BT/apksigner" sign --ks grab.keystore --ks-key-alias grabkey \
  --ks-pass pass:"$PW" --key-pass pass:"$PW" \
  --out grab-engine-1.0.apk engine-aligned.apk
echo "built grab-engine-1.0.apk"
