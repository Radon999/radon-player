"""Makes the one file the owner double-clicks (Radon Player listening.cmd) from Listen.cs, head.cmd and the songs in
docs/mood-examples.tsv. Usage: python3 android/tools/listen/build.py OUT.cmd"""
import re, sys, os
here = os.path.dirname(os.path.abspath(__file__))
key = lambda s: re.sub(r"[^a-z0-9]", "", re.sub(r"\(.*?\)|\[.*?\]", "", s.lower()))
songs = set()
for l in open(os.path.join(here, "../../../docs/mood-examples.tsv"), encoding="utf8"):
    c = l.rstrip("\n").split("\t")
    if len(c) > 3 and l[0] != "#" and key(c[0]) and key(c[1]): songs.add(key(c[0]) + "|" + key(re.split("[,&]", c[1])[0]))
head = open(os.path.join(here, "head.cmd"), encoding="utf8").read()
code = open(os.path.join(here, "Listen.cs"), encoding="utf8").read()
assert "\n'@" not in code
a, b = head.split("#START#\n", 1)
# the script starts at the last #START#: only the one line has it
text = a + "#START#\n$LIST = @'\n" + "\n".join(sorted(songs)) + "\n'@\n$CODE = @'\n" + code + "'@\n" + b
open(sys.argv[1], "w", encoding="utf8", newline="").write(text.replace("\r", "").replace("\n", "\r\n"))
