#!/usr/bin/env python3
"""A release's notes, each change folded into a drop-down (GitHub shows <details> in release notes).
A top-level bullet "- **Title (where):** the text" becomes a closed drop-down named by its title; the lines under it
(indented) go inside with it. Anything else (a heading, a plain paragraph, a bullet with no bold title, how to install) stays as it is.
Run twice, it changes nothing the second time.   usage: notes-dropdowns.py notes.md   (rewrites the file)"""
import re, sys

# How to install is never folded away: a bullet named for a platform, or one under "Install or update" / "Good to know"
PLATFORM = re.compile(r"^(android|windows|linux|the phone|the pc|phone|pc|mac|macos)\s*:?\s*$", re.I)
INSTALL = re.compile(r"install|good to know", re.I)
NEWS = re.compile(r"new|changed|fix", re.I)
LEAD = re.compile(r"^[-*] \*\*(.+?)\*\*(.*)$")

def summary(title):
    title = title.strip()
    colon = title.endswith(":")
    if colon: title = title[:-1].rstrip()
    m = re.match(r"^(.*\S)\s*(\([^()]*\))$", title)      # "(the phone and the PC)" after the name, in plain letters
    name, where = (m.group(1), " " + m.group(2)) if m else (title, "")
    return "<b>" + name + "</b>" + where

def fold(text):
    if "<details>" in text: return text
    lines, out, i, section = text.split("\n"), [], 0, ""
    while i < len(lines):
        m = LEAD.match(lines[i])
        if not m:
            if lines[i].strip() and not lines[i].startswith((" ", "\t", "- ", "* ")): section = lines[i]
            out.append(lines[i]); i += 1; continue
        if INSTALL.search(section) or (PLATFORM.match(m.group(1).strip()) and not NEWS.search(section)):
            out.append(lines[i]); i += 1; continue
        body = [m.group(2).lstrip(" :").strip()]
        i += 1
        while i < len(lines) and (lines[i].startswith("  ") or lines[i].startswith("\t")):
            body.append(lines[i]); i += 1
        body = [b for k, b in enumerate(body) if b or k]
        if body and body[0][:1].islower(): body[0] = body[0][0].upper() + body[0][1:]
        if not body or not any(b.strip() for b in body):     # only a title: nothing to open, so it stays a bullet
            out.append("- **" + m.group(1) + "**"); continue
        if out and out[-1].strip() and out[-1] != "</details>": out.append("")
        out += ["<details>", "<summary>" + summary(m.group(1)) + "</summary>", ""] + body + ["", "</details>", ""]
    return re.sub(r"\n{3,}", "\n\n", "\n".join(out)).strip("\n") + "\n"

if __name__ == "__main__":
    p = sys.argv[1]; s = open(p, encoding="utf-8").read()
    open(p, "w", encoding="utf-8").write(fold(s))
