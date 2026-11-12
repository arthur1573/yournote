#!/usr/bin/env python3
"""Write content/book/manifest.json: chapter num -> sha256 of the published body.

The app fetches this single small file to answer "is there an update?" without
downloading the 34 chapters first. Run before deploying the book.
"""
import hashlib
import json
import os
import sys

root = sys.argv[1] if len(sys.argv) > 1 else "content/book"


def main() -> int:
    chapters = {}
    for name in sorted(os.listdir(root)):
        if not name.endswith(".md"):
            continue
        path = os.path.join(root, name)
        with open(path, "rb") as f:
            chapters[name[:-3]] = hashlib.sha256(f.read()).hexdigest()
    if not chapters:
        print(f"no .md files under {root}", file=sys.stderr)
        return 1
    out = os.path.join(root, "manifest.json")
    with open(out, "w", encoding="utf-8") as f:
        json.dump({"chapters": chapters}, f, ensure_ascii=False, indent=2, sort_keys=True)
        f.write("\n")
    print(f"{out}: {len(chapters)} chapters")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
