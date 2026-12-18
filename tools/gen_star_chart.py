#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Generate docs/star-history.svg from docs/stars.csv.

Reads one snapshot row per day (date,stars,watchers,forks,issues) and draws a
static Star History line chart as an SVG, so it can be embedded in the README
without relying on any third-party service. Append a snapshot row on a schedule
and re-run this script to regenerate the chart.

Usage:
    python3 tools/gen_star_chart.py
"""

import csv
import os

REPO_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
CSV_PATH = os.path.join(REPO_ROOT, "docs", "stars.csv")
SVG_PATH = os.path.join(REPO_ROOT, "docs", "star-history.svg")

W, H = 720, 220
ML, MR, MT, MB = 52, 22, 34, 44
PL = W - ML - MR
PT = H - MT - MB

BLUE = "#2563eb"
GRID = "#8c959f"
TEXT = "#1f2328"
MUTED = "#656d76"
GRID_OPACITY = "0.25"
AREA_OPACITY = "0.12"


def load_rows():
    rows = []
    with open(CSV_PATH, newline="", encoding="utf-8") as f:
        for row in csv.DictReader(f):
            rows.append((row["date"].strip(), int(row["stars"])))
    rows.sort(key=lambda r: r[0])
    return rows


def main():
    rows = load_rows()
    dates = [r[0] for r in rows]
    stars = [r[1] for r in rows]
    n = len(rows)
    ymax = max(stars + [1])

    def px(i):
        if n == 1:
            return ML + PL / 2
        return ML + PL * i / (n - 1)

    def py(v):
        return MT + PT * (1 - v / ymax)

    parts = []
    parts.append(
        f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {W} {H}" '
        f'width="100%" role="img" aria-label="Star history chart">'
    )

    # Title
    parts.append(
        f'<text x="{ML}" y="22" font-size="14" font-weight="500" fill="{TEXT}">Star History</text>'
    )
    parts.append(
        f'<text x="{W - MR}" y="22" font-size="12" text-anchor="end" '
        f'fill="{MUTED}" style="font-variant-numeric: tabular-nums">current: {stars[-1] if stars else 0}</text>'
    )

    # Horizontal gridlines + y-axis labels
    ticks = min(4, ymax)
    for k in range(ticks + 1):
        v = round(ymax * k / ticks)
        yy = py(v)
        parts.append(
            f'<line x1="{ML}" y1="{yy:.1f}" x2="{W - MR}" y2="{yy:.1f}" '
            f'stroke="{GRID}" stroke-opacity="{GRID_OPACITY}" stroke-width="1"/>'
        )
        parts.append(
            f'<text x="{ML - 8}" y="{yy + 4:.1f}" font-size="11" text-anchor="end" '
            f'fill="{MUTED}" style="font-variant-numeric: tabular-nums">{v}</text>'
        )

    # Series
    points = [(px(i), py(v)) for i, v in enumerate(stars)]
    if n >= 2:
        # Area under the line
        area = (
            f'M {points[0][0]:.1f},{py(0):.1f} '
            + " ".join(f'L {x:.1f},{y:.1f}' for x, y in points)
            + f' L {points[-1][0]:.1f},{py(0):.1f} Z'
        )
        parts.append(f'<path d="{area}" fill="{BLUE}" fill-opacity="{AREA_OPACITY}"/>')
        line = " ".join(f'{x:.1f},{y:.1f}' for x, y in points)
        parts.append(
            f'<polyline points="{line}" fill="none" stroke="{BLUE}" stroke-width="2" '
            f'stroke-linejoin="round" stroke-linecap="round"/>'
        )

    # Points + value labels
    for i, ((x, y), v) in enumerate(zip(points, stars)):
        parts.append(f'<circle cx="{x:.1f}" cy="{y:.1f}" r="3.5" fill="{BLUE}"/>')
        # Label the latest point; skip crowded early labels on multi-point series
        if i == n - 1 or n == 1:
            parts.append(
                f'<text x="{x:.1f}" y="{y - 10:.1f}" font-size="11" text-anchor="middle" '
                f'fill="{TEXT}" style="font-variant-numeric: tabular-nums">{v}</text>'
            )

    # X-axis date labels
    if n == 1:
        labels = [(0, dates[0])]
    else:
        labels = [(0, dates[0]), (n - 1, dates[-1])]
    for i, d in labels:
        parts.append(
            f'<text x="{px(i):.1f}" y="{H - 14}" font-size="11" text-anchor="middle" '
            f'fill="{MUTED}">{d}</text>'
        )

    parts.append("</svg>")

    with open(SVG_PATH, "w", encoding="utf-8") as f:
        f.write("\n".join(parts) + "\n")

    print(f"Wrote {os.path.relpath(SVG_PATH, REPO_ROOT)} ({n} snapshot point(s), current {stars[-1] if stars else 0})")


if __name__ == "__main__":
    main()
