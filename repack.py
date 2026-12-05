import zipfile, os, glob, sys
no_libs = os.environ.get("GRAB_NO_LIBS") == "1"
# self-healing: jni libs live in /tmp/ydl/jni, rebuild from the AARs if that scratch dir was wiped
if not glob.glob("/tmp/ydl/jni/arm64-v8a/*.so"):
    os.makedirs("/tmp/ydl/jni/arm64-v8a", exist_ok=True)
    for a in ["deps/library.aar", "deps/ffmpeg.aar"]:
        for n in zipfile.ZipFile(a).namelist():
            if n.startswith("jni/arm64-v8a/") and n.endswith(".so"):
                open("/tmp/ydl/jni/arm64-v8a/" + n.split("/")[-1], "wb").write(zipfile.ZipFile(a).read(n))
src = zipfile.ZipFile("base.apk")
out = zipfile.ZipFile("unsigned.apk", "w")
for item in src.infolist():
    if item.filename == "classes.dex":
        continue
    out.writestr(item, src.read(item.filename))
for dex in sorted(glob.glob("dexout/*.dex")):
    zi = zipfile.ZipInfo(os.path.basename(dex))
    zi.compress_type = zipfile.ZIP_STORED
    out.writestr(zi, open(dex, "rb").read())
if no_libs:
    out.close()
    print("packed unsigned.apk (lite, no native libs)", os.path.getsize("unsigned.apk"))
else:
    libs = sorted(glob.glob("/tmp/ydl/jni/arm64-v8a/*.so"))
    if not libs:
        sys.exit("repack: no jni libs found, aborting")
    for lp in libs:
        zi = zipfile.ZipInfo("lib/arm64-v8a/" + os.path.basename(lp))
        zi.compress_type = zipfile.ZIP_STORED if lp.endswith(".zip.so") else zipfile.ZIP_DEFLATED
        zi.external_attr = 0o644 << 16
        out.writestr(zi, open(lp, "rb").read())
    out.close()
    print("packed unsigned.apk", os.path.getsize("unsigned.apk"), "with", len(libs), "native libs")
