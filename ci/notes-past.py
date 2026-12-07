#!/usr/bin/env python3
"""Once: every past release's notes folded into drop-downs (ci/notes-dropdowns.py), the originals kept first.
usage: notes-past.py save DIR   writes each release's notes as they are to DIR/<tag>.md
       notes-past.py fold       rewrites the notes of each release that changes; needs GH_TOKEN and GITHUB_REPOSITORY"""
import importlib.util, json, os, re, sys, urllib.request

REPO, TOKEN = os.environ["GITHUB_REPOSITORY"], os.environ["GH_TOKEN"]
spec = importlib.util.spec_from_file_location("fold", os.path.join(os.path.dirname(__file__), "notes-dropdowns.py"))
fold = importlib.util.module_from_spec(spec); spec.loader.exec_module(fold)

def call(path, body=None):
    req = urllib.request.Request("https://api.github.com/repos/" + REPO + path, method="PATCH" if body else "GET",
        data=json.dumps(body).encode() if body else None,
        headers={"Authorization": "Bearer " + TOKEN, "Accept": "application/vnd.github+json", "User-Agent": "radon-notes"})
    with urllib.request.urlopen(req, timeout=60) as r: return json.load(r)

def releases():
    out, page = [], 1
    while True:
        got = call("/releases?per_page=100&page=%d" % page)
        out += got; page += 1
        if len(got) < 100: return out

words = lambda x: re.sub(r"[^a-z0-9]", "", re.sub(r"<[^>]+>", "", x).lower())
rels = releases()
if sys.argv[1] == "save":
    os.makedirs(sys.argv[2], exist_ok=True)
    for r in rels: open(os.path.join(sys.argv[2], r["tag_name"] + ".md"), "w", encoding="utf-8", newline="").write(r["body"] or "")
    print("saved", len(rels))
else:
    done = same = 0
    for r in rels:
        old = (r["body"] or "").replace("\r\n", "\n"); new = fold.fold(old)
        if "<details>" not in new or new.strip() == old.strip(): same += 1; continue
        assert words(old) == words(new), r["tag_name"]          # not a word lost or added
        call("/releases/%d" % r["id"], {"body": new}); done += 1
    print("folded", done, "· left as they were", same)
