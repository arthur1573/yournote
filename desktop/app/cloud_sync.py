"""Cloud sync via Cloudflare Worker relay to R2.

The Worker exposes GET / and PUT / on a fixed key (yournote.db),
with Bearer-token auth. R2 binding lives on the Worker side; this
client only needs the Worker URL and the shared token.
"""
from __future__ import annotations

import os
import shutil
import time
import urllib.request
import urllib.error

from . import db
from . import settings

TIMEOUT = 30


def _config() -> tuple[str, str]:
    prefs = settings.load()
    return prefs.get("cloud_worker_url", "").rstrip("/"), prefs.get("cloud_worker_token", "")


def _headers(token: str, extra: dict | None = None) -> dict:
    h = {"Authorization": f"Bearer {token}"}
    if extra:
        h.update(extra)
    return h


def remote_etag() -> str | None:
    """Return remote ETag, or None on any failure / 404."""
    url, token = _config()
    if not url or not token:
        return None
    req = urllib.request.Request(url, method="GET", headers=_headers(token))
    try:
        with urllib.request.urlopen(req, timeout=10) as r:
            return r.headers.get("ETag")
    except urllib.error.HTTPError as e:
        if e.code == 404:
            return None
        return None
    except Exception:
        return None


def pull_if_newer() -> str:
    """Download remote db if ETag differs from last_etag.

    Returns one of: "downloaded", "up-to-date", "disabled", "error".
    """
    url, token = _config()
    if not url or not token:
        return "disabled"
    prefs = settings.load()
    last_etag = prefs.get("cloud_last_etag", "")

    try:
        req = urllib.request.Request(url, headers=_headers(token))
        with urllib.request.urlopen(req, timeout=TIMEOUT) as r:
            data = r.read()
            etag = r.headers.get("ETag", "")
    except urllib.error.HTTPError as e:
        if e.code == 404:
            return "up-to-date"  # remote empty, nothing to pull
        return "error"
    except Exception:
        return "error"

    if not data:
        return "up-to-date"
    if etag and etag == last_etag:
        return "up-to-date"

    # Backup local before overwrite
    try:
        if os.path.exists(db.DB_PATH):
            backup = f"{db.DB_PATH}.bak-{int(time.time())}"
            shutil.copy2(db.DB_PATH, backup)
    except Exception:
        pass

    try:
        tmp = f"{db.DB_PATH}.tmp"
        with open(tmp, "wb") as f:
            f.write(data)
        os.replace(tmp, db.DB_PATH)
        prefs["cloud_last_etag"] = etag
        settings.save(prefs)
        return "downloaded"
    except Exception:
        return "error"


def push() -> str:
    """Upload local db to remote. Returns ok/error/disabled."""
    url, token = _config()
    if not url or not token:
        return "disabled"
    if not os.path.exists(db.DB_PATH):
        return "error"
    try:
        with open(db.DB_PATH, "rb") as f:
            data = f.read()
        req = urllib.request.Request(
            url,
            data=data,
            method="PUT",
            headers=_headers(token, {"Content-Type": "application/octet-stream"}),
        )
        with urllib.request.urlopen(req, timeout=TIMEOUT) as r:
            etag = r.headers.get("ETag", "")
            prefs = settings.load()
            prefs["cloud_last_etag"] = etag
            settings.save(prefs)
            return "ok"
    except Exception:
        return "error"
