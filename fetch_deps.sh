#!/usr/bin/env bash
# pulls build deps into deps/ (run once before build.sh)
set -e
mkdir -p deps
curl -sL -o deps/kotlin-stdlib.jar https://repo1.maven.org/maven2/org/jetbrains/kotlin/kotlin-stdlib/1.9.24/kotlin-stdlib-1.9.24.jar
curl -sL -o deps/commons-io.jar https://repo1.maven.org/maven2/commons-io/commons-io/2.5/commons-io-2.5.jar
for a in library ffmpeg common; do
  curl -sL -o deps/$a.aar https://repo1.maven.org/maven2/io/github/junkfood02/youtubedl-android/$a/0.18.1/$a-0.18.1.aar
done
python3 - << 'PY'
import zipfile
for a, name in [("library","ytdl-lib.jar"), ("ffmpeg","ytdl-ffmpeg.jar"), ("common","ytdl-common.jar")]:
    z = zipfile.ZipFile("deps/%s.aar" % a)
    open("deps/"+name, "wb").write(z.read("classes.jar"))
print("deps ready")
PY
