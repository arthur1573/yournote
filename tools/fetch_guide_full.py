#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Refresh the bundled guide snapshots from the upstream repos.

The bundled guide is a snapshot of two upstream repositories (Chinese and
English editions). Upstream keeps growing, so the APK's copy goes stale; run
this to re-snapshot both editions.

Usage:
    GITHUB_TOKEN=... python3 tools/fetch_guide_full.py

The token is optional (anonymous works for a public repo, but rate-limits fast).

Output per edition:
  - content/<asset_dir>/<NN>.md   bundled chapter bodies (shipped in the APK)
  - assets/<chapters_json>        chapter list consumed by ImportSources

The chapter bodies live under content/ (merged into the APK assets by
build.gradle), NOT assets/book — that directory only holds the JSON lists.
"""

import base64
import json
import os
import pathlib
import re
import time
import urllib.parse
import urllib.request

ROOT = pathlib.Path(__file__).resolve().parent.parent

# One entry per bundled edition.
EDITIONS = [
    {
        "repo": "eternity4719/HowToLiveBetter",
        "branch": "main",
        "dir": "book",
        "body_dir": "content/book",
        "chapters_json": "assets/guide_full.json",
        "asset_dir": "book",
    },
    {
        "repo": "parveen0029/The-Evidence-Based-Life",
        "branch": "main",
        "dir": "book",
        "body_dir": "content/book_en",
        "chapters_json": "assets/guide_en.json",
        "asset_dir": "book_en",
    },
]


def _token() -> str:
    return os.environ.get("GITHUB_TOKEN", "").strip()


def api(url: str) -> bytes:
    req = urllib.request.Request(url)
    token = _token()
    if token:
        req.add_header("Authorization", f"token {token}")
    req.add_header("Accept", "application/vnd.github+json")
    with urllib.request.urlopen(req, timeout=60) as resp:
        return resp.read()


def fetch_chapter(owner: str, repo: str, branch: str, path: str,
                  download_url: str) -> str:
    """Fetch one chapter: Contents API base64 first, raw download_url as fallback."""
    api_url = (f"https://api.github.com/repos/{owner}/{repo}/contents/{path}"
               f"?ref={branch}")
    try:
        data = json.loads(api(api_url))
        b64 = (data.get("content") or "").replace("\n", "")
        if b64:
            return base64.b64decode(b64).decode("utf-8")
    except Exception:
        pass

    # Raw fallback (retry a couple of times against the occasional 503).
    url = urllib.parse.quote(download_url, safe=":/?&=%")
    req = urllib.request.Request(url)
    token = _token()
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
    """Drop the upstream "back to index" navigation line(s) from the top."""
    nav_markers = ("回总目录", "Back to Table of Contents", "Back to index")
    lines = text.splitlines()
    while lines:
        head = lines[0].strip()
        if any(mark in head for mark in nav_markers) or head.startswith("[←"):
            lines.pop(0)
        else:
            break
    return "\n".join(lines).strip() + "\n"


def refresh(edition: dict) -> int:
    owner, repo = edition["repo"].split("/")
    branch, dir_name = edition["branch"], edition["dir"]
    listing = json.loads(
        api(f"https://api.github.com/repos/{edition['repo']}/contents/{dir_name}"
            f"?ref={branch}")
    )
    files = [x for x in listing if x["name"].endswith(".md")]
    files.sort(key=lambda x: x["name"])

    out_dir = ROOT / edition["body_dir"]
    out_dir.mkdir(parents=True, exist_ok=True)

    chapters = []
    total = 0
    for f in files:
        name = f["name"]
        num = name.split("-")[0]
        text = clean(fetch_chapter(owner, repo, branch, f["path"],
                                   f.get("download_url", "")))
        target = out_dir / f"{num}.md"
        target.write_text(text, encoding="utf-8")
        total += len(text.encode("utf-8"))
        chapters.append(
            {
                "num": num,
                "file": target.name,
                "title": chapter_title(name, text),
                "url": f"asset://{edition['asset_dir']}/{target.name}",
            }
        )
        print(f"  {num}.md  {len(text.encode('utf-8')):>8,} B  "
              f"{chapters[-1]['title']}")

    payload = {
        "version": 1,
        "source": f"https://github.com/{edition['repo']}",
        "chapters": chapters,
    }
    (ROOT / edition["chapters_json"]).write_text(
        json.dumps(payload, ensure_ascii=False, indent=4) + "\n",
        encoding="utf-8",
    )
    print(f"[ok] {len(chapters)} chapters, {total:,} B total -> "
          f"{edition['body_dir']} + {edition['chapters_json']}")
    return 0


def main() -> int:
    for edition in EDITIONS:
        print(f"== {edition['repo']} ({edition['body_dir']}) ==")
        refresh(edition)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
