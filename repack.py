import zipfile, os, glob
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
for lp in sorted(glob.glob("/tmp/ydl/jni/arm64-v8a/*.so")):
    zi = zipfile.ZipInfo("lib/arm64-v8a/" + os.path.basename(lp))
    zi.compress_type = zipfile.ZIP_STORED if lp.endswith(".zip.so") else zipfile.ZIP_DEFLATED
    zi.external_attr = 0o644 << 16
    out.writestr(zi, open(lp, "rb").read())
out.close()
print("packed unsigned.apk", os.path.getsize("unsigned.apk"))
