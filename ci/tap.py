import re, subprocess, sys

def dump():
    subprocess.run(['adb', 'shell', 'uiautomator', 'dump', '/sdcard/ui.xml'], capture_output=True)
    return subprocess.run(['adb', 'shell', 'cat', '/sdcard/ui.xml'], capture_output=True, text=True).stdout

want = sys.argv[1]
x = dump()
hits = []
for n in re.findall(r'<node[^>]*>', x):
    t = re.search(r' text="([^"]*)"', n)
    c = re.search(r' class="([^"]*)"', n)
    ok = (want.startswith('class:') and c and c.group(1) == want[6:]) or (t and t.group(1) == want)
    if not ok:
        continue
    b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n)
    if b:
        x1, y1, x2, y2 = map(int, b.groups())
        hits.append(((x1 + x2) // 2, (y1 + y2) // 2))
if not hits:
    print('no match for', want)
    sys.exit(0)
hits.sort(key=lambda h: h[1])
h = hits[-1] if (len(sys.argv) > 2 and sys.argv[2] == 'last') else hits[0]
print('tap', want, h)
subprocess.run(['adb', 'shell', 'input', 'tap', str(h[0]), str(h[1])])
