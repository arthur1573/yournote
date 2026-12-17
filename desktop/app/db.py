r"""SQLite data layer for yournote desktop.

DB file lives at %APPDATA%\yournote\notes.db on Windows.
Schema: notes / tags / note_tags (many-to-many).
"""
from __future__ import annotations

import os
import sqlite3
import time
import hashlib
import uuid as _uuid
from contextlib import contextmanager
from dataclasses import dataclass, field
from pathlib import Path
from typing import Iterator


def _db_dir() -> Path:
    base = os.environ.get("APPDATA") or str(Path.home() / "AppData" / "Roaming")
    p = Path(base) / "yournote"
    p.mkdir(parents=True, exist_ok=True)
    return p


DB_PATH = _db_dir() / "notes.db"


@dataclass
class Note:
    id: int | None
    title: str
    body: str
    created_at: int
    updated_at: int
    pinned: bool = False
    trashed: bool = False
    tags: list[str] = field(default_factory=list)
    color: str = ""
    locked: bool = False
    password: str = ""
    reminder_at: int = 0
    # Stable cross-device identifier, used to match notes when syncing to the
    # GitHub mirror. Existing local notes are back-filled in _migrate.
    uuid: str = ""


SCHEMA = """
CREATE TABLE IF NOT EXISTS notes (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    title TEXT NOT NULL DEFAULT '',
    body TEXT NOT NULL DEFAULT '',
    created_at INTEGER NOT NULL,
    updated_at INTEGER NOT NULL,
    pinned INTEGER NOT NULL DEFAULT 0,
    trashed INTEGER NOT NULL DEFAULT 0,
    color TEXT NOT NULL DEFAULT '',
    uuid TEXT NOT NULL DEFAULT ''
);
CREATE TABLE IF NOT EXISTS tags (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    name TEXT NOT NULL UNIQUE
);
CREATE TABLE IF NOT EXISTS note_tags (
    note_id INTEGER NOT NULL,
    tag_id INTEGER NOT NULL,
    PRIMARY KEY (note_id, tag_id),
    FOREIGN KEY (note_id) REFERENCES notes(id) ON DELETE CASCADE,
    FOREIGN KEY (tag_id) REFERENCES tags(id) ON DELETE CASCADE
);
CREATE INDEX IF NOT EXISTS idx_notes_updated ON notes(updated_at DESC);
CREATE INDEX IF NOT EXISTS idx_notes_trash ON notes(trashed);
CREATE TABLE IF NOT EXISTS feeds (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    url TEXT NOT NULL UNIQUE,
    title TEXT NOT NULL,
    last_fetched REAL DEFAULT 0
);
"""


@contextmanager
def connect() -> Iterator[sqlite3.Connection]:
    conn = sqlite3.connect(DB_PATH)
    conn.row_factory = sqlite3.Row
    conn.execute("PRAGMA foreign_keys = ON")
    try:
        yield conn
        conn.commit()
    except Exception:
        conn.rollback()
        raise
    finally:
        conn.close()


def _migrate(c: sqlite3.Connection) -> None:
    cols = {r["name"] for r in c.execute("PRAGMA table_info(notes)")}
    if "color" not in cols:
        c.execute("ALTER TABLE notes ADD COLUMN color TEXT NOT NULL DEFAULT ''")
    if "sort_order" not in cols:
        c.execute("ALTER TABLE notes ADD COLUMN sort_order INTEGER NOT NULL DEFAULT 0")
    if "locked" not in cols:
        c.execute("ALTER TABLE notes ADD COLUMN locked INTEGER NOT NULL DEFAULT 0")
    if "password" not in cols:
        c.execute("ALTER TABLE notes ADD COLUMN password TEXT NOT NULL DEFAULT ''")
    if "reminder_at" not in cols:
        c.execute("ALTER TABLE notes ADD COLUMN reminder_at INTEGER NOT NULL DEFAULT 0")
    if "uuid" not in cols:
        c.execute("ALTER TABLE notes ADD COLUMN uuid TEXT NOT NULL DEFAULT ''")
    # Back-fill a stable uuid for notes created before the uuid column existed.
    rows = c.execute("SELECT id, uuid FROM notes WHERE uuid = '' OR uuid IS NULL").fetchall()
    for r in rows:
        c.execute("UPDATE notes SET uuid=? WHERE id=?", (_new_uuid(), r["id"]))
    # v21: one-time migration — convert legacy plaintext passwords to SHA-256 hash.
    # Before v20, set_password stored the raw string. After v20, verify_password compares
    # against SHA-256(password), so legacy plaintext rows would fail to unlock.
    # A stored hash is exactly 64 hex chars; any non-empty value != 64 is legacy plaintext.
    rows = c.execute(
        "SELECT id, password FROM notes WHERE password != '' AND LENGTH(password) != 64"
    ).fetchall()
    for r in rows:
        legacy = r["password"]
        c.execute(
            "UPDATE notes SET password=? WHERE id=?",
            (hashlib.sha256(("yournote::" + legacy).encode("utf-8")).hexdigest(), r["id"]),
        )


def init_db() -> None:
    with connect() as c:
        c.executescript(SCHEMA)
        _migrate(c)


def close() -> None:
    """Compatibility no-op: connections are opened per-call, so there is no
    global handle to close. Kept because callers may invoke db.close()."""
    return None


def _new_uuid() -> str:
    return str(_uuid.uuid4())


def _row_to_note(row: sqlite3.Row, c: sqlite3.Connection) -> Note:
    tags = [
        r["name"]
        for r in c.execute(
            "SELECT t.name FROM tags t JOIN note_tags nt ON nt.tag_id=t.id WHERE nt.note_id=?",
            (row["id"],),
        )
    ]
    return Note(
        id=row["id"],
        title=row["title"],
        body=row["body"],
        created_at=row["created_at"],
        updated_at=row["updated_at"],
        pinned=bool(row["pinned"]),
        trashed=bool(row["trashed"]),
        tags=tags,
        color=row["color"] if "color" in row.keys() else "",
        locked=bool(row["locked"]) if "locked" in row.keys() else False,
        password=row["password"] if "password" in row.keys() else "",
        reminder_at=int(row["reminder_at"]) if "reminder_at" in row.keys() else 0,
        uuid=row["uuid"] if "uuid" in row.keys() and row["uuid"] else "",
    )


def list_notes(include_trashed: bool = False, search: str = "", tag: str | list[str] | None = None,
               sort: str = "updated",
               created_after: int | None = None, created_before: int | None = None,
               updated_after: int | None = None, updated_before: int | None = None) -> list[Note]:
    where: list[str] = []
    params: list = []
    if not include_trashed:
        where.append("trashed = 0")
    if search:
        where.append("(title LIKE ? OR body LIKE ?)")
        like = f"%{search}%"
        params.extend([like, like])
    if created_after is not None:
        where.append("created_at >= ?")
        params.append(int(created_after))
    if created_before is not None:
        where.append("created_at < ?")
        params.append(int(created_before))
    if updated_after is not None:
        where.append("updated_at >= ?")
        params.append(int(updated_after))
    if updated_before is not None:
        where.append("updated_at < ?")
        params.append(int(updated_before))
    sql = "SELECT DISTINCT n.* FROM notes n"
    # tag can be a single string or a list of tags (AND logic)
    tags_filter: list[str] = []
    if isinstance(tag, str) and tag:
        tags_filter = [tag]
    elif isinstance(tag, list) and tag:
        tags_filter = tag
    for i, t in enumerate(tags_filter):
        sql += f" JOIN note_tags nt{i} ON nt{i}.note_id=n.id JOIN tags t{i} ON t{i}.id=nt{i}.tag_id"
        where.append(f"t{i}.name = ?")
        params.append(t)
    if where:
        sql += " WHERE " + " AND ".join(where)
    order_map = {
        "updated": "pinned DESC, updated_at DESC",
        "created": "pinned DESC, created_at DESC",
        "title": "pinned DESC, title COLLATE NOCASE ASC",
    }
    sql += " ORDER BY " + order_map.get(sort, order_map["updated"])
    with connect() as c:
        return [_row_to_note(r, c) for r in c.execute(sql, params)]


def search_snippets(query: str, limit: int = 20, ctx: int = 40) -> list[dict]:
    """Return up to `limit` notes matching query, with a short body snippet around first hit."""
    like = f"%{query}%"
    out: list[dict] = []
    with connect() as c:
        rows = c.execute(
            "SELECT id, title, body, updated_at FROM notes WHERE trashed=0 AND (title LIKE ? OR body LIKE ?) "
            "ORDER BY updated_at DESC LIMIT ?",
            (like, like, limit),
        ).fetchall()
        tag_rows = c.execute(
            "SELECT nt.note_id, t.name FROM tags t JOIN note_tags nt ON nt.tag_id=t.id"
        ).fetchall()
    tag_map: dict[int, list[str]] = {}
    for tr in tag_rows:
        tag_map.setdefault(tr["note_id"], []).append(tr["name"])
    for r in rows:
        body = r["body"] or ""
        idx = body.lower().find(query.lower())
        if idx < 0:
            snippet = body[:ctx].replace("\n", " ").strip()
        else:
            start = max(0, idx - ctx // 2)
            end = min(len(body), idx + len(query) + ctx // 2)
            snippet = ("…" if start > 0 else "") + body[start:end].replace("\n", " ").strip() + ("…" if end < len(body) else "")
        out.append({"note_id": r["id"], "title": r["title"], "snippet": snippet, "updated_at": r["updated_at"],
                    "tags": tag_map.get(r["id"], [])})
    return out


def get_note(note_id: int) -> Note | None:
    with connect() as c:
        r = c.execute("SELECT * FROM notes WHERE id=?", (note_id,)).fetchone()
        return _row_to_note(r, c) if r else None


def create_note(title: str = "", body: str = "") -> Note:
    now = int(time.time())
    uid = _new_uuid()
    with connect() as c:
        cur = c.execute(
            "INSERT INTO notes (title, body, created_at, updated_at, pinned, trashed, uuid) VALUES (?,?,?,?,0,0,?)",
            (title, body, now, now, uid),
        )
        return Note(id=cur.lastrowid, title=title, body=body, created_at=now, updated_at=now, uuid=uid)


def update_note(note_id: int, title: str, body: str, pinned: bool | None = None) -> None:
    now = int(time.time())
    with connect() as c:
        if pinned is not None:
            c.execute(
                "UPDATE notes SET title=?, body=?, updated_at=?, pinned=? WHERE id=?",
                (title, body, now, 1 if pinned else 0, note_id),
            )
        else:
            c.execute(
                "UPDATE notes SET title=?, body=?, updated_at=? WHERE id=?",
                (title, body, now, note_id),
            )


def set_locked(note_id: int, locked: bool) -> None:
    with connect() as c:
        c.execute("UPDATE notes SET locked=? WHERE id=?", (1 if locked else 0, note_id))


def hash_password(password: str) -> str:
    """SHA-256 of password (v20: never store plaintext)."""
    return hashlib.sha256(("yournote::" + password).encode("utf-8")).hexdigest()


def set_password(note_id: int, password: str) -> None:
    """Store password as SHA-256 hash. Empty string means no password."""
    h = hash_password(password) if password else ""
    with connect() as c:
        c.execute("UPDATE notes SET password=? WHERE id=?", (h, note_id))


def verify_password(note_id: int, password: str) -> bool:
    """Verify a password against stored hash. Treats empty stored hash as no-lock."""
    with connect() as c:
        row = c.execute(
            "SELECT password FROM notes WHERE id=?", (note_id,)
        ).fetchone()
    if not row:
        return False
    stored = row["password"] if "password" in row.keys() else ""
    if not stored:
        return True  # legacy / no password set
    return stored == hash_password(password)


def trash_note(note_id: int) -> None:
    with connect() as c:
        c.execute("UPDATE notes SET trashed=1, updated_at=? WHERE id=?", (int(time.time()), note_id))


def restore_note(note_id: int) -> None:
    with connect() as c:
        c.execute("UPDATE notes SET trashed=0, updated_at=? WHERE id=?", (int(time.time()), note_id))


def delete_note_permanent(note_id: int) -> None:
    with connect() as c:
        c.execute("DELETE FROM notes WHERE id=?", (note_id,))


def set_color(note_id: int, color: str) -> None:
    with connect() as c:
        c.execute("UPDATE notes SET color=? WHERE id=?", (color, note_id))


def reorder_notes(ordered_ids: list[int]) -> None:
    """Persist manual drag-drop order: lower index = higher priority."""
    with connect() as c:
        for i, nid in enumerate(ordered_ids):
            c.execute("UPDATE notes SET sort_order=? WHERE id=?", (i, nid))


def set_tags(note_id: int, tag_names: list[str]) -> None:
    names = sorted({t.strip().lower() for t in tag_names if t.strip()})
    with connect() as c:
        c.execute("DELETE FROM note_tags WHERE note_id=?", (note_id,))
        for name in names:
            c.execute("INSERT OR IGNORE INTO tags (name) VALUES (?)", (name,))
            tag_id = c.execute("SELECT id FROM tags WHERE name=?", (name,)).fetchone()["id"]
            c.execute("INSERT OR IGNORE INTO note_tags (note_id, tag_id) VALUES (?,?)", (note_id, tag_id))


def all_tags() -> list[str]:
    with connect() as c:
        return [r["name"] for r in c.execute("SELECT name FROM tags ORDER BY name")]


def find_by_title(title: str) -> Note | None:
    """Find a non-trashed note by exact (case-insensitive) title."""
    with connect() as c:
        r = c.execute(
            "SELECT * FROM notes WHERE trashed=0 AND title=? COLLATE NOCASE LIMIT 1",
            (title.strip(),),
        ).fetchone()
        return _row_to_note(r, c) if r else None


def get_by_uuid(uuid: str) -> Note | None:
    if not uuid:
        return None
    with connect() as c:
        r = c.execute("SELECT * FROM notes WHERE uuid=? LIMIT 1", (uuid,)).fetchone()
        return _row_to_note(r, c) if r else None


def upsert_remote(
    uuid: str,
    title: str,
    body: str,
    created_at: int,
    updated_at: int,
    pinned: bool,
    tags: list[str],
    reminder_at: int = 0,
) -> Note:
    """Insert or update a note coming from the GitHub mirror.

    Matches by uuid. Existing local notes keep their local lock/password/color;
    only synced fields are overwritten. Tags are re-associated through the
    many-to-many table.
    """
    existing = get_by_uuid(uuid)
    now = int(time.time())
    with connect() as c:
        if existing is not None:
            c.execute(
                "UPDATE notes SET title=?, body=?, created_at=?, updated_at=?, pinned=?, reminder_at=? WHERE id=?",
                (title, body, created_at, updated_at, 1 if pinned else 0, int(reminder_at), existing.id),
            )
            note_id = existing.id
        else:
            cur = c.execute(
                "INSERT INTO notes (title, body, created_at, updated_at, pinned, trashed, reminder_at, uuid) "
                "VALUES (?,?,?,?,?,0,?,?)",
                (title, body, created_at, updated_at, 1 if pinned else 0, int(reminder_at), uuid),
            )
            note_id = cur.lastrowid
    if tags:
        set_tags(note_id, tags)
    return get_by_uuid(uuid) or Note(id=note_id, title=title, body=body,
                                      created_at=created_at, updated_at=updated_at,
                                      pinned=pinned, tags=tags, reminder_at=reminder_at, uuid=uuid)


def create_note_with_body(title: str, body: str) -> Note:
    now = int(time.time())
    uid = _new_uuid()
    with connect() as c:
        cur = c.execute(
            "INSERT INTO notes (title, body, created_at, updated_at, pinned, trashed, uuid) VALUES (?,?,?,?,0,0,?)",
            (title, body, now, now, uid),
        )
        return Note(id=cur.lastrowid, title=title, body=body, created_at=now, updated_at=now, uuid=uid)


def backlinks_to(title: str) -> list[Note]:
    """Find non-trashed notes whose body links to [[title]]."""
    if not title:
        return []
    needle = f"[[{title}]]"
    with connect() as c:
        rows = c.execute(
            "SELECT * FROM notes WHERE trashed=0 AND id != (SELECT id FROM notes WHERE title=? COLLATE NOCASE LIMIT 1) AND body LIKE ? ORDER BY updated_at DESC",
            (title, f"%{needle}%"),
        ).fetchall()
        return [_row_to_note(r, c) for r in rows]


def add_feed(url: str, title: str) -> None:
    now = time.time()
    with connect() as c:
        c.execute(
            "INSERT OR IGNORE INTO feeds (url, title, last_fetched) VALUES (?,?,?)",
            (url, title, now),
        )


def list_feeds() -> list[dict]:
    with connect() as c:
        rows = c.execute("SELECT * FROM feeds ORDER BY title").fetchall()
        return [dict(r) for r in rows]


def delete_feed(feed_id: int) -> None:
    with connect() as c:
        c.execute("DELETE FROM feeds WHERE id=?", (feed_id,))


def touch_feed(feed_id: int) -> None:
    with connect() as c:
        c.execute("UPDATE feeds SET last_fetched=? WHERE id=?", (time.time(), feed_id))


def compact_db() -> int:
    """Run VACUUM; returns db file size in bytes after vacuum."""
    import os
    with connect() as c:
        c.execute("VACUUM")
    return os.path.getsize(DB_PATH)


def set_all_locked(locked: bool, password: str = "") -> int:
    """Lock/unlock all non-trashed notes. Returns count updated."""
    h = hash_password(password) if (locked and password) else ""
    with connect() as c:
        cur = c.execute(
            "UPDATE notes SET locked=?, password=? WHERE trashed=0",
            (1 if locked else 0, h),
        )
        return cur.rowcount


README_TITLE = "📖 关于 yournote"

README_BODY = """# yournote · 你的笔记

> **中文** | [English](README_EN.md)  
> ![CI 状态](https://img.shields.io/endpoint?url=https%3A%2F%2Fpub-a307354ef46d491a977537361a335951.r2.dev%2Fci-status.json&style=flat&logo=github)

一款**本地优先**的 Android 笔记应用，Kotlin + Jetpack Compose + Room 构建。笔记默认只存在本机：不注册账号、不上传正文、不依赖云端服务。需要多设备时再手动接上自己的 GitHub 私有仓库，可选端到端加密，密钥不离开设备。

## 下载

- 下载页面：<https://yournote-apk.pages.dev/>
- Pages（直链，发版自动指向最新构建）：<https://yournote-apk.pages.dev/yournote-latest.apk>
- Cloudflare R2（备用）：<https://pub-a307354ef46d491a977537361a335951.r2.dev/yournote-latest.apk>

## 主要功能

- 查看 / 编辑双模式、自动保存、全文搜索与高亮跳转；富文本（加粗、斜体、待办、列表）、图片插入与录音笔记。
- 双向链接、反向链接、标签 `#tag`、待办汇总、相关笔记与命令面板。
- 导出 PDF / Markdown / TXT / HTML，口令加密备份与恢复。
- RSS 订阅去重入库，外部笔记按章节导入。
- 版本历史、回收站（30 天可恢复）、可选端到端加密。
- 可选 GitHub 私有仓同步，设置随账号在换机后恢复。
- 主题色、深色模式、字号调节、中英双语、主屏小组件、应用锁。

## 开源

MIT License，见 [LICENSE](LICENSE)。未启用加密时正文在本地数据库为明文存储；启用 E2EE 后标题、正文、图片全部加密，锁屏即不可读。
"""


def ensure_readme_note() -> None:
    """On first launch (empty db), seed the README note. No other built-in
    sample notes are created; if the README was already deleted, leave it out."""
    with connect() as c:
        n = c.execute("SELECT COUNT(*) FROM notes WHERE trashed=0").fetchone()[0]
        if n > 0:
            return
    if find_by_title(README_TITLE) is not None:
        return
    create_note_with_body(README_TITLE, README_BODY)


def set_reminder(note_id: int, ts: int) -> None:
    """Set or clear a reminder (ts=0 clears)."""
    with connect() as c:
        c.execute("UPDATE notes SET reminder_at=? WHERE id=?", (int(ts), note_id))


def list_due_reminders(now: int | None = None) -> list[Note]:
    """Return non-trashed notes whose reminder_at <= now (and >0)."""
    now = int(now if now is not None else time.time())
    with connect() as c:
        rows = c.execute(
            "SELECT * FROM notes WHERE trashed=0 AND reminder_at>0 AND reminder_at<=?",
            (now,),
        ).fetchall()
        return [_row_to_note(r, c) for r in rows]


def list_upcoming_reminders(now: int | None = None) -> list[Note]:
    """Return non-trashed notes with a future reminder_at, sorted ascending."""
    now = int(now if now is not None else time.time())
    with connect() as c:
        rows = c.execute(
            "SELECT * FROM notes WHERE trashed=0 AND reminder_at>? ORDER BY reminder_at ASC",
            (now,),
        ).fetchall()
        return [_row_to_note(r, c) for r in rows]
