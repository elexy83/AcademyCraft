"""Summarize javac errors of the last compile log. Usage: python -I tools/errs.py [filter] [--count]"""
import os, re, sys
log = os.path.join(os.environ.get("TEMP", "/tmp"), "ac_compile.log")
args = [a for a in sys.argv[1:] if not a.startswith("--")]
count = "--count" in sys.argv
flt = args[0] if args else None
lines = open(log, encoding="utf-8", errors="replace").read().splitlines()
out = []
for i, l in enumerate(lines):
    if "error:" in l and ".java" in l:
        l2 = re.sub(r"^.*?src.main.java.", "", l).replace(chr(92), "/")
        nxt = lines[i + 1].strip() if i + 1 < len(lines) else ""
        if flt and flt not in l2:
            continue
        out.append((l2, nxt))
if count:
    from collections import Counter
    c = Counter(o[0].split(":")[0] for o in out)
    for f, n in c.most_common():
        print(n, f)
else:
    for l2, nxt in out:
        print(l2 + " | " + nxt)
print("TOTAL:", len(out), file=sys.stderr)
