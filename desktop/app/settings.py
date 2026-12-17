"""User preferences persisted as JSON next to the SQLite DB."""
from __future__ import annotations

import json
from pathlib import Path

from .db import _db_dir

SETTINGS_PATH = _db_dir() / "settings.json"

DEFAULTS = {
    "dark_mode": False,
    "editor_font_size": 14,
    "window_geometry": None,  # [x, y, w, h]
    # GitHub mirror session (same account model as the Android app).
    "gh_token": "",
    "gh_login": "",
    "gh_method": "token",  # "token" = pasted PAT; "oauth" = device flow (not yet on desktop)
    "gh_proxy": False,  # route GitHub through the Pages relay when direct route is blocked
    # Optional periodic two-way sync.
    "cloud_auto_sync": False,
    "cloud_sync_interval_min": 5,
}


def load() -> dict:
    if SETTINGS_PATH.exists():
        try:
            data = json.loads(SETTINGS_PATH.read_text(encoding="utf-8"))
            return {**DEFAULTS, **data}
        except Exception:
            return dict(DEFAULTS)
    return dict(DEFAULTS)


def save(prefs: dict) -> None:
    try:
        SETTINGS_PATH.write_text(
            json.dumps(prefs, ensure_ascii=False, indent=2),
            encoding="utf-8",
        )
    except Exception:
        pass
