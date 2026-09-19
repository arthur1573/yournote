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
        "id": "life-guide",
        "title": "高性价比人生指南（精选）",
        "title_en": "Cost-effective Life Guide (curated)",
        "desc": "开源书《高性价比人生指南》528 条中证据等级 A 的代表条目精选（32 章、94 条），公有领域。",
        "desc_en": "Curated A-grade picks from the public-domain book 'High Cost-Performance Life Guide' (32 chapters, 94 items).",
        "type": "builtin",
        "file": "guide.txt",
        "size_est": 16,
        "order": 1,
    },
    {
        "id": "how-to-live-better",
        "title": "高性价比人生指南（完整版 README）",
        "title_en": "HowToLiveBetter (full README)",
        "desc": "原书主仓库 README：528 条建议总目录与章节地图。",
        "desc_en": "Original repo README: the full 528-item table of contents.",
        "type": "github_readme",
        "owner": "eternity4719",
        "repo": "HowToLiveBetter",
        "branch": "main",
        "path": "README.md",
        "size_est": 30,
        "order": 2,
    },
    {
        "id": "yournote-readme",
        "title": "yournote README（示例：导入其他仓库）",
        "title_en": "yournote README (example: other repo)",
        "desc": "导入本仓库自己的 README 作示例，验证任意 GitHub 仓库导入。",
        "desc_en": "Imports this repo's own README as an example of importing any GitHub repo.",
        "type": "github_readme",
        "owner": "arthur1573",
        "repo": "yournote",
        "branch": "0.6",
        "path": "README.md",
        "size_est": 10,
        "order": 3,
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
