#!/usr/bin/env bash
# builds Grab: aapt2 -> javac -> d8 (app + ytdl deps) -> zip pack (+libs) -> zipalign -> apksigner
set -euo pipefail
SDK="${ANDROID_SDK:?set ANDROID_SDK}"
BT="$SDK/build-tools/34.0.0"
AJ="$SDK/platforms/android-34/android.jar"
VERSION="${1:-0.5}"
VC="${2:-5}"
export JAVA_HOME="${JAVA_HOME:?set JAVA_HOME}"
PATH="$JAVA_HOME/bin:$PATH"
rm -rf classes dexout gen base.apk unsigned.apk aligned.apk res.zip
mkdir -p classes dexout
"$BT/aapt2" compile --dir res -o res.zip
"$BT/aapt2" compile --dir res_lib -o res_lib.zip
RESLIB=res_lib.zip
if [ "${GRAB_NO_LIBS:-}" = "1" ]; then
python3 -c "import zipfile; src=zipfile.ZipFile('res_lib.zip'); out=zipfile.ZipFile('res_lib_lite.zip','w'); [out.writestr(i, src.read(i.filename)) for i in src.infolist() if 'ytdlp' not in i.filename]; out.close()"
RESLIB=res_lib_lite.zip
fi
"$BT/aapt2" link -o base.apk -I "$AJ" --manifest AndroidManifest.xml --java gen --extra-packages com.yausername.youtubedl_android res.zip "$RESLIB"
CP="$AJ:deps/kotlin-stdlib.jar:deps/annotations.jar:deps/commons-io.jar:deps/commons-compress.jar:deps/jackson-databind.jar:deps/jackson-core.jar:deps/jackson-annotations.jar:deps/ytdl-lib.jar:deps/ytdl-ffmpeg.jar:deps/ytdl-common.jar"
javac -source 1.8 -target 1.8 -classpath "$CP" -nowarn \
  -d classes $(find gen src -name '*.java')
"$BT/d8" --release --lib "$AJ" --min-api 29 --output dexout $(find classes -name '*.class') deps/*.jar
python3 repack.py
"$BT/zipalign" -f 4 unsigned.apk aligned.apk
PW=$(grep -i storepass signing.properties | head -1 | cut -d= -f2)
"$BT/apksigner" sign --ks grab.keystore --ks-key-alias grabkey \
  --ks-pass pass:"$PW" --key-pass pass:"$PW" \
  --out "Grab-$VERSION.apk" aligned.apk
echo "built Grab-$VERSION.apk"
