"""Cloud sync against the GitHub mirror.

The desktop app shares the same account model as the Android app: a signed-in
GitHub token writes notes into the user's own private `yournote-notes`
repository (one Markdown file per note). This module wires that session to the
local SQLite database.

Sync model: per-uuid last-writer-wins. Each round-trip:
  1. ensure the private repo exists,
  2. fetch remote notes,
  3. merge with local (by uuid, newer updatedAt wins),
  4. write remote-only / newer notes back locally,
  5. push the merged local set back up.
"""
from __future__ import annotations

from . import db, settings
from . import github_notes as gh

TIMEOUT = 30


def session() -> dict:
    prefs = settings.load()
    return {
        "token": prefs.get("gh_token", "").strip(),
        "login": prefs.get("gh_login", "").strip(),
        "proxy": bool(prefs.get("gh_proxy", False)),
    }


def configured() -> bool:
    s = session()
    return bool(s["token"] and s["login"])


def verify_token(token: str, proxy: bool) -> tuple[bool, str, str]:
    """Check a PAT against GitHub. Returns (ok, login, error_message)."""
    token = token.strip()
    if len(token) < 20:
        return False, "", "令牌过短"
    api = gh._api_base(proxy)
    code, body = gh._request("GET", f"{api}/user", token)
    if code not in (200, 299):
        return False, "", f"HTTP {code} {body[:120]}"
    login = gh._json_loads(body).get("login", "")
    if not login:
        return False, "", "no login in /user response"
    return True, login, ""


def _load_local() -> list[db.Note]:
    return db.list_notes(include_trashed=True)


def _apply_remote(remote: list[gh.RemoteNote]) -> int:
    """Write merged remote notes back locally. Returns count applied."""
    count = 0
    for r in remote:
        db.upsert_remote(
            uuid=r.uuid,
            title=r.title,
            body=r.content,
            created_at=r.created_at,
            updated_at=r.updated_at,
            pinned=r.pinned,
            tags=r.tags,
            reminder_at=r.reminder_at,
        )
        count += 1
    return count


def sync_now() -> dict:
    """One manual / periodic two-way sync round-trip.

    Returns a dict:
        status: "uploaded" | "error" | "disabled"
        message: short human-readable text
        up: notes pushed up
        down: notes pulled down
        http_code: last HTTP status, -1 on network failure
    """
    s = session()
    if not s["token"] or not s["login"]:
        return {"status": "disabled", "message": "请先登录 GitHub（设置）",
                "up": 0, "down": 0, "http_code": 0}

    token, login, proxy = s["token"], s["login"], s["proxy"]

    ok, msg, code = gh.ensure_repo(token, login, proxy)
    if not ok:
        return {"status": "error", "message": f"仓库：{msg}", "up": 0, "down": 0,
                "http_code": code}

    local = _load_local()
    remote = gh.fetch(token, login, proxy, local)
    if remote is None:
        return {"status": "error", "message": "无法连接 GitHub",
                "up": 0, "down": 0, "http_code": -1}

    upload, to_local = gh.merge(local, remote)
    down = _apply_remote(to_local)

    ok, msg, _ = gh.push(token, login, proxy, upload)
    if not ok:
        return {"status": "error", "message": f"上传：{msg}", "up": 0, "down": down,
                "http_code": -1}

    up = len(upload)
    return {"status": "uploaded",
            "message": f"已同步：上传 {up} 篇，下载 {down} 篇",
            "up": up, "down": down, "http_code": 200}


def pull_if_newer() -> str:
    """Startup pull: fetch, merge, write remote notes locally.

    Returns a short status string for the startup log.
    """
    if not configured():
        return "disabled"
    try:
        s = session()
        ok, _, code = gh.ensure_repo(s["token"], s["login"], s["proxy"])
        if not ok:
            return f"error ({code})"
        local = _load_local()
        remote = gh.fetch(s["token"], s["login"], s["proxy"], local)
        if remote is None:
            return "error (fetch)"
        _, to_local = gh.merge(local, remote)
        _apply_remote(to_local)
        return "downloaded" if to_local else "up-to-date"
    except Exception as e:
        return f"error ({e})"


def push() -> str:
    """Quit-time push: upload the non-trashed local set.

    Returns ok/error/disabled.
    """
    if not configured():
        return "disabled"
    try:
        s = session()
        local = [n for n in _load_local() if not n.trashed]
        ok, msg, _ = gh.push(s["token"], s["login"], s["proxy"], local)
        return "ok" if ok else f"error: {msg}"
    except Exception as e:
        return f"error: {e}"
