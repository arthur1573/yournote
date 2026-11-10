#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Generate assets/import_sources.json — the optional import library for yournote.

Every entry is a *curated, user-selectable* import source. The user opens
Settings → Import content and picks what to bring in as a note; nothing is
forced on them.

Source types:
  builtin        content shipped inside the APK (assets/<file>), zero network
  github_readme  fetch <owner>/<repo> raw README (needs network, user-triggered)
  markdown_url   fetch an arbitrary Markdown / article URL (needs network)
  github_multi   fetch many chapters from a repo (assets/<chapters>.json list),
                 one note per chapter + a TOC note with backlinks

To add a source, add a dict below and re-run this script; the JSON is
regenerated deterministically (sorted by order field).
"""

import json
import os
import urllib.request
import sys

REPO_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(REPO_ROOT, "assets")
OUT = os.path.join(ASSETS, "import_sources.json")

# ---------------------------------------------------------------------------
# 源配置：在此添加新导入源（可导入其他仓库 / 他人的笔记 / 文章）
# ---------------------------------------------------------------------------
SOURCES = [
    {
        "source_url": "https://github.com/eternity4719/HowToLiveBetter",
        "id": "guide-full",
        "title": "高性价比人生指南（完整版·32 章）",
        "title_en": "Cost-effective Life Guide (full, 32 chapters)",
        "desc": "完整版全书 32 章，每章导入为一条笔记，共 32 条 + 1 条目录笔记，可互相跳转。需联网逐章下载。",
        "desc_en": "All 32 chapters, one note each (32 notes + a TOC note with cross-navigation). Downloaded chapter by chapter.",
        "type": "github_multi",
        "chapters": "guide_full.json",
        "order": 0,
    },
    {
        "source_url": "https://github.com/arthur1573/yournote",
        "id": "yournote-readme",
        "title": "yournote 项目 README",
        "title_en": "yournote project README",
        "desc": "直接从 GitHub 拉取本仓库的 README，导入后点「同步」即可获取最新版本。",
        "desc_en": "Pulls this repo's README straight from GitHub; tap Sync afterwards to pick up the latest version.",
        "type": "github_readme",
        "owner": "arthur1573",
        "repo": "yournote",
        "branch": "0.8",
        "path": "README.md",
        "size_est": 10,
        "order": 1,
    },
]


def fetch_github_raw(owner: str, repo: str, branch: str, path: str) -> str:
    url = f"https://raw.githubusercontent.com/{owner}/{repo}/{branch}/{path}"
    with urllib.request.urlopen(url, timeout=20) as resp:
        data = resp.read()
    for enc in ("utf-8", "utf-8-sig"):
        try:
            return data.decode(enc)
        except UnicodeDecodeError:
            continue
    return data.decode("utf-8", errors="replace")


def main() -> None:
    os.makedirs(ASSETS, exist_ok=True)
    sources = sorted(SOURCES, key=lambda s: s["order"])

    # builtin 源：校验文件存在
    for src in sources:
        if src["type"] == "builtin":
            f = os.path.join(ASSETS, src["file"])
            if not os.path.exists(f):
                print(f"[error] builtin file missing: {src['file']}")
                sys.exit(1)

    # 可选：`--refresh` 时重新拉取所有 github_readme 的 README 到 assets/cache/
    if "--refresh" in sys.argv:
        os.makedirs(os.path.join(ASSETS, "cache"), exist_ok=True)
        for src in sources:
            if src["type"] != "github_readme":
                continue
            try:
                text = fetch_github_raw(src["owner"], src["repo"], src["branch"], src["path"])
                cache_path = os.path.join(ASSETS, "cache", f"{src['id']}.md")
                with open(cache_path, "w", encoding="utf-8") as f:
                    f.write(text)
                print(f"[ok] refreshed {src['id']} ({len(text)} chars)")
            except Exception as e:  # noqa: BLE001
                print(f"[warn] refresh {src['id']} failed: {e}")

    with open(OUT, "w", encoding="utf-8") as f:
        json.dump({"version": 1, "sources": sources}, f, ensure_ascii=False, indent=2)
    print(f"[ok] wrote {OUT} ({len(sources)} sources)")


if __name__ == "__main__":
    main()
