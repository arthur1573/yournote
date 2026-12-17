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
        "title": "高性价比人生指南（完整版）",
        "title_en": "Cost-effective Life Guide (full)",
        "desc": "完整版全书，每章导入为一条笔记 + 1 条目录笔记，可互相跳转。同步时直连上游仓库拉取最新章节，内置快照作离线兜底。",
        "desc_en": "The full guide, one note per chapter plus a TOC note with cross-navigation. Sync pulls the latest chapters straight from the upstream repo; the bundled snapshot is the offline fallback.",
        "type": "github_multi",
        "chapters": "guide_full.json",
        "owner": "eternity4719",
        "repo": "HowToLiveBetter",
        "branch": "main",
        "path": "book",
        "chapters_en": "guide_en.json",
        "en_owner": "parveen0029",
        "en_repo": "The-Evidence-Based-Life",
        "en_branch": "main",
        "en_path": "book",
        "order": 0,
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
        f.write("\n")
    print(f"[ok] wrote {OUT} ({len(sources)} sources)")


if __name__ == "__main__":
    main()
