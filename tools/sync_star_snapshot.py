#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Fetch the repo's current stars/watchers/forks/issues, refresh docs/stars.csv
and regenerate docs/star-history.svg.

Run locally with a token in GH_TOKEN, or in CI where GH_TOKEN maps to the
workflow's github.token. The CSV keeps one row per day; re-running on the same
day updates that row instead of appending a duplicate.

Usage:
    GH_TOKEN=xxx python3 tools/sync_star_snapshot.py
"""

import csv
import datetime
import json
import os
import sys
import urllib.error
import urllib.request

REPO_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
CSV_PATH = os.path.join(REPO_ROOT, "docs", "stars.csv")
FIELDS = ["date", "stars", "watchers", "forks", "issues"]


def fetch_repo(repo, token):
    req = urllib.request.Request(
        f"https://api.github.com/repos/{repo}",
        headers={
            "Authorization": f"Bearer {token}",
            "Accept": "application/vnd.github+json",
            "X-GitHub-Api-Version": "2022-11-28",
        },
    )
    with urllib.request.urlopen(req, timeout=20) as resp:
        return json.loads(resp.read())


def main():
    repo = os.environ["GITHUB_REPOSITORY"]
    token = os.environ.get("GH_TOKEN") or os.environ.get("GITHUB_TOKEN")
    if not token:
        print("::warning::no GH_TOKEN/GITHUB_TOKEN; skip star snapshot", file=sys.stderr)
        return

    data = fetch_repo(repo, token)
    row = {
        "date": datetime.datetime.now(datetime.UTC).strftime("%Y-%m-%d"),
        "stars": data["stargazers_count"],
        "watchers": data["subscribers_count"],
        "forks": data["forks_count"],
        "issues": data["open_issues_count"],
    }

    rows = []
    if os.path.exists(CSV_PATH):
        with open(CSV_PATH, newline="", encoding="utf-8") as f:
            rows = list(csv.DictReader(f))

    # Replace any same-day row, then keep the list date-ordered.
    rows = [r for r in rows if r["date"] != row["date"]]
    rows.append(row)
    rows.sort(key=lambda r: r["date"])

    with open(CSV_PATH, "w", newline="", encoding="utf-8") as f:
        writer = csv.DictWriter(f, fieldnames=FIELDS)
        writer.writeheader()
        writer.writerows(rows)

    # Regenerate the chart from the refreshed CSV.
    sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
    import gen_star_chart

    gen_star_chart.main()

    print(
        f"snapshot {row['date']}: stars={row['stars']} "
        f"watchers={row['watchers']} forks={row['forks']} issues={row['issues']}"
    )


if __name__ == "__main__":
    main()
