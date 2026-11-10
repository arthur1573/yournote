#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Refresh assets/book/*.md and assets/guide_full.json from the upstream repo.

The bundled guide is a snapshot of https://github.com/eternity4719/HowToLiveBetter.
Upstream keeps growing, so the APK's copy goes stale; run this to re-snapshot.

Usage:
    GITHUB_TOKEN=... python3 tools/fetch_guide_full.py

The token is optional (anonymous works for a public repo, but rate-limits fast).
Output: assets/book/<NN>.md (one per chapter, stable two-digit names) plus
assets/guide_full.json listing every chapter for ImportSources`.
"""

import json
import os
import time
import pathlib
import re
import urllib.parse
import urllib.request

REPO = "eternity4719/HowToLiveBetter"
BRANCH = "main"
BOOK_DIR = "book"
ROOT = pathlib.Path(__file__).resolve().parent.parent
ASSETS = ROOT / "assets"


def api(url: str) -> bytes:
    req = urllib.request.Request(url)
    token = os.environ.get("GITHUB_TOKEN", "").strip()
    if token:
        req.add_header("Authorization", f"token {token}")
    req.add_header("Accept", "application/vnd.github+json")
    with urllib.request.urlopen(req, timeout=60) as resp:
        return resp.read()


def download(url: str) -> str:
    # Upstream file names are Chinese; the raw host wants them percent-encoded.
    url = urllib.parse.quote(url, safe=":/?&=%")
    req = urllib.request.Request(url)
    token = os.environ.get("GITHUB_TOKEN", "").strip()
    if token:
        req.add_header("Authorization", f"token {token}")
    last = None
    for attempt in range(4):
        try:
            with urllib.request.urlopen(req, timeout=120) as resp:
                return resp.read().decode("utf-8")
        except Exception as e:  # raw.githubusercontent returns 503 occasionally
            last = e
            time.sleep(1.5 * (attempt + 1))
    raise last


def chapter_title(name: str, text: str) -> str:
    """Prefer the first `# ` heading; fall back to the file name."""
    for line in text.splitlines():
        if line.startswith("# "):
            heading = line[2:].strip()
            heading = re.sub(r"^\d+\s*[.、]\s*", "", heading)
            if heading:
                return heading
    stem = re.sub(r"^\d+-", "", name)[:-3]
    return stem.strip()


def clean(text: str) -> str:
    """Drop the upstream "back to index" line: the note has its own TOC link."""
    lines = text.splitlines()
    while lines and ("回总目录" in lines[0] or lines[0].strip().startswith("[←")):
        lines.pop(0)
    return "\n".join(lines).strip() + "\n"


def main() -> int:
    listing = json.loads(
        api(f"https://api.github.com/repos/{REPO}/contents/{BOOK_DIR}?ref={BRANCH}")
    )
    files = [x for x in listing if x["name"].endswith(".md")]
    files.sort(key=lambda x: x["name"])

    out_dir = ASSETS / "book"
    out_dir.mkdir(parents=True, exist_ok=True)

    chapters = []
    total = 0
    for f in files:
        num = f["name"].split("-")[0]
        target = out_dir / f"{num}.md"
        text = clean(download(f["download_url"]))
        target.write_text(text, encoding="utf-8")
        total += len(text.encode("utf-8"))
        chapters.append(
            {
                "num": num,
                "file": target.name,
                "title": chapter_title(f["name"], text),
                "url": f"asset://book/{target.name}",
            }
        )
        print(f"  {num}.md  {len(text.encode('utf-8')):>8,} B  {chapters[-1]['title']}")

    payload = {"version": 1, "source": f"https://github.com/{REPO}", "chapters": chapters}
    (ASSETS / "guide_full.json").write_text(
        json.dumps(payload, ensure_ascii=False, indent=4) + "\n", encoding="utf-8"
    )
    print(f"[ok] {len(chapters)} chapters, {total:,} B total -> assets/book + guide_full.json")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
