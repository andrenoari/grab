#!/usr/bin/env bash
# Grabs the runtime jars Grab needs (checked for reproducible builds).
# yt-dlp-android 0.17.4 + deps from Maven Central; build only needs their classes/jni.
set -e
mkdir -p deps
cd deps
for A in "library/youtubedl-android/0.17.4/youtubedl-android-library-0.17.4.aar" \
         "ffmpeg/youtubedl-android/0.17.4/youtubedl-android-ffmpeg-0.17.4.aar" \
         "org/jetbrains/kotlin/kotlin-stdlib/1.9.24/kotlin-stdlib-1.9.24.jar" \
         "org/jetbrains/annotations/24.0.1/annotations-24.0.1.jar" \
         "commons-io/commons-io/2.4/commons-io-2.4.jar" \
         "com/fasterxml/jackson/core/jackson-databind/2.11.1/jackson-databind-2.11.1.jar" \
         "com/fasterxml/jackson/core/jackson-core/2.11.1/jackson-core-2.11.1.jar" \
         "com/fasterxml/jackson/core/jackson-annotations/2.11.1/jackson-annotations-2.11.1.jar"; do
  URL="https://repo1.maven.org/maven2/$A"
  F=$(basename "$A")
  echo "fetching $F"
  curl -fsS --max-time 120 -o "$F" "$URL"
done
