#!/usr/bin/env bash
# pulls build deps into deps/ (run once before build.sh)
# youtubedl-android 0.18.1 + its transitive jars, from Maven Central
set -e
mkdir -p deps
cd deps
for A in library common ffmpeg; do
  curl -fsSL -o $A.aar https://repo1.maven.org/maven2/io/github/junkfood02/youtubedl-android/$A/0.18.1/$A-0.18.1.aar
done
for A in library common ffmpeg; do
  python3 -c "
import zipfile
z = zipfile.ZipFile('$A.aar')
open('ytdl-$A.jar','wb').write(z.read('classes.jar'))
"
done
for U in \
  org/jetbrains/kotlin/kotlin-stdlib/1.9.24/kotlin-stdlib-1.9.24.jar \
  org/jetbrains/annotations/24.0.1/annotations-24.0.1.jar \
  commons-io/commons-io/2.5/commons-io-2.5.jar \
  org/apache/commons/commons-compress/1.12/commons-compress-1.12.jar \
  com/fasterxml/jackson/core/jackson-databind/2.11.1/jackson-databind-2.11.1.jar \
  com/fasterxml/jackson/core/jackson-core/2.11.1/jackson-core-2.11.1.jar \
  com/fasterxml/jackson/core/jackson-annotations/2.11.1/jackson-annotations-2.11.1.jar; do
  F=$(basename $U)
  curl -fsSL -o $F https://repo1.maven.org/maven2/$U
done
echo "deps ready"
