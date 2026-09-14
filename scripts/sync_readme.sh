#!/usr/bin/env bash
# Sync README download links with the current build.
#
# Usage:
#   bash scripts/sync_readme.sh [VERSION] [SHORTSHA]
#   VERSION   branch name / version tag, defaults to current branch
#   SHORTSHA  short git hash for the hash-named Pages link, defaults to HEAD
#
# Updates three kinds of links in README.md, line-by-line so each kind is
# preserved:
#   1. Pages hash-named  .../yournote-<ver>-<sha>.apk   -> newest hash
#   2. Pages fixed-name  .../yournote-<ver>.apk         -> newest version
#   3. R2 fixed-name     .../yournote-<ver>.apk         -> newest version
# Only rewrites the README file; committing is left to the caller.
set -euo pipefail

VERSION="${1:-$(git rev-parse --abbrev-ref HEAD)}"
SHORTSHA="${2:-$(git rev-parse --short=7 HEAD)}"
export VERSION SHORTSHA

python3 - <<'PY'
import os, re, pathlib

VERSION = os.environ["VERSION"]
SHORTSHA = os.environ["SHORTSHA"]

def new_hash_name(name: str) -> str:
    return f"yournote-{VERSION}-{SHORTSHA}.apk"

def new_fixed_name(name: str) -> str:
    return f"yournote-{VERSION}.apk"

def sync_one(path: str) -> int:
    p = pathlib.Path(path)
    if not p.exists():
        return 0
    s = p.read_text(encoding="utf-8")
    lines = s.splitlines()
    out = []
    changed = 0
    for line in lines:
        if "yournote-4v0.pages.dev" in line:
            m = re.search(r"(yournote-[0-9.]+(?:-[0-9a-f]+)?\.apk)", line)
            if m:
                name = m.group(1)
                if re.search(r"-[0-9a-f]{7}\.apk$", name):
                    if name != new_hash_name(name):
                        line = line.replace(name, new_hash_name(name)); changed += 1
                else:
                    if name != new_fixed_name(name):
                        line = line.replace(name, new_fixed_name(name)); changed += 1
        elif "r2.dev" in line:
            m = re.search(r"(yournote-[0-9.]+\.apk)", line)
            if m:
                name = m.group(1)
                if name != new_fixed_name(name):
                    line = line.replace(name, new_fixed_name(name)); changed += 1
        out.append(line)
    p.write_text("\n".join(out) + "\n", encoding="utf-8")
    return changed

changed = sync_one("README.md") + sync_one("README_EN.md")
print(f"README links updated ({changed} change(s)): "
      f"https://yournote-4v0.pages.dev/{new_hash_name('')} | "
      f"https://yournote-4v0.pages.dev/{new_fixed_name('')} | "
      f"https://pub-a307354ef46d491a977537361a335951.r2.dev/{new_fixed_name('')}")
PY
