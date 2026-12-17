"""GitHub mirror: notes are synced into a private repo owned by the signed-in
user (`<login>/yournote-notes`), one Markdown file per note under `notes/`.

This is a Python port of the Android `GitHubNotes` module so the desktop app
talks to the same repository and the same file format as the phone app.
A sync is one commit over the Git tree API, so repository history still works
as an undo log.
"""
from __future__ import annotations

import base64
import hashlib
import json as _json
import re
import time
import urllib.error
import urllib.request
from concurrent.futures import ThreadPoolExecutor
from dataclasses import dataclass

REPO_NAME = "yournote-notes"
DIR = "notes"
UA = "yournote-desktop"
TIMEOUT_CONNECT = 20
TIMEOUT_READ = 60


@dataclass
class RemoteNote:
    uuid: str
    title: str
    content: str
    created_at: int
    updated_at: int
    pinned: bool
    tags: list[str]
    reminder_at: int


def _api_base(proxy: bool) -> str:
    return "https://yournote-apk.pages.dev/api/gh" if proxy else "https://api.github.com"


# ---- HTTP --------------------------------------------------------------


def _request(method: str, url: str, token: str, body: str | None = None,
             raw: bool = False) -> tuple[int, str]:
    req = urllib.request.Request(url, method=method)
    req.set_header("Authorization", f"Bearer {token}")
    req.set_header("User-Agent", UA)
    if raw:
        req.set_header("Accept", "application/vnd.github.raw")
    else:
        req.set_header("Accept", "application/vnd.github+json")
    if body is not None:
        req.data = body.encode("utf-8")
        req.set_header("Content-Type", "application/json; charset=utf-8")
    try:
        with urllib.request.urlopen(req, timeout=TIMEOUT_READ) as r:
            return r.status, r.read().decode("utf-8", errors="replace")
    except urllib.error.HTTPError as e:
        text = ""
        try:
            text = e.read().decode("utf-8", errors="replace")
        except Exception:
            pass
        return e.code, text
    except Exception as e:  # network error / DNS / timeout
        return -1, f"{type(e).__name__}: {e}"


def _post_json(token: str, url: str, body: str) -> str | None:
    code, text = _request("POST", url, token, body)
    if code not in (200, 201):
        return None
    try:
        return _json.loads(text).get("sha")
    except Exception:
        return None


def _json_loads(text: str) -> dict:
    try:
        return _json.loads(text)
    except Exception:
        return {}


# ---- repo metadata -----------------------------------------------------


def _default_branch(token: str, repo: str, api: str) -> str:
    code, body = _request("GET", f"{api}/repos/{repo}", token)
    if code != 200:
        return "main"
    return _json_loads(body).get("default_branch") or "main"


def _branch_head(token: str, repo: str, branch: str, api: str) -> tuple[str, str | None] | None:
    code, body = _request("GET", f"{api}/repos/{repo}/commits/{branch}", token)
    if code != 200:
        return None
    o = _json_loads(body)
    sha = o.get("sha")
    tree = (o.get("commit") or {}).get("tree", {}).get("sha")
    if not sha:
        return None
    return sha, tree


def _tree_files(token: str, repo: str, tree_sha: str, api: str) -> dict[str, str]:
    code, body = _request("GET", f"{api}/repos/{repo}/git/trees/{tree_sha}?recursive=1", token)
    if code != 200:
        return {}
    out: dict[str, str] = {}
    arr = _json_loads(body).get("tree") or []
    for o in arr:
        if o.get("type") != "blob":
            continue
        path = o.get("path")
        if path:
            out[path] = o.get("sha")
    return out


def ensure_repo(token: str, login: str, proxy: bool) -> tuple[bool, str, int]:
    """Create `<login>/yournote-notes` as a private repo if it does not exist."""
    api = _api_base(proxy)
    repo = f"{login}/{REPO_NAME}"
    code, _ = _request("GET", f"{api}/repos/{repo}", token)
    if code == 200:
        return True, "exists", 200
    if code != 404:
        return False, f"lookup failed (HTTP {code})", code

    body = _json.dumps({
        "name": REPO_NAME,
        "private": True,
        "description": "YourNote notes (synced from the desktop app)",
        "auto_init": True,
    })
    created, text = _request("POST", f"{api}/user/repos", token, body)
    if created == 201:
        return True, "created", created
    return False, f"create failed (HTTP {created}) {text[:120]}", created


# ---- file format -------------------------------------------------------


def slug(title: str, uuid: str) -> str:
    cleaned = title.strip()
    cleaned = re.sub(r'[\\/:*?"<>|]', " ", cleaned)
    cleaned = re.sub(r"[\r\n\t]+", " ", cleaned)
    cleaned = re.sub(r"\s+", "-", cleaned).strip(".- ")
    cleaned = cleaned[:40]
    tail = uuid.replace("-", "")[:8] or "note"
    return f"{cleaned or 'note'}-{tail}"


def path_for(uuid: str, title: str) -> str:
    return f"{DIR}/{slug(title, uuid)}.md"


def _quote(s: str) -> str:
    return '"' + s.replace("\\", "\\\\").replace('"', '\\"').replace("\n", "\\n") + '"'


def _unquote(s: str) -> str:
    if len(s) < 2 or not s.startswith('"') or not s.endswith('"'):
        return s
    return (s[1:-1]
            .replace("\\n", "\n")
            .replace('\\"', '"')
            .replace("\\\\", "\\"))


def render(uuid: str, title: str, content: str, created_at: int, updated_at: int,
           pinned: bool, tags: list[str], reminder_at: int) -> str:
    head = ["---"]
    head.append(f"uuid: {uuid}")
    head.append(f"title: {_quote(title)}")
    head.append(f"timestamp: {created_at}")
    head.append(f"createdAt: {created_at}")
    head.append(f"updatedAt: {updated_at}")
    head.append(f"pinned: {'true' if pinned else 'false'}")
    head.append("hidden: false")
    head.append(f"tags: {_quote(' '.join(tags))}")
    head.append('indents: ""')
    if reminder_at:
        head.append(f"reminderAt: {reminder_at}")
    head.append("---\n\n")
    return "\n".join(head) + content


def parse_file(text: str) -> RemoteNote | None:
    if not text.startswith("---"):
        return None
    end = text.find("\n---", 3)
    if end < 0:
        return None
    header = text[3:end]
    body = text[end + 4:].lstrip("\n")

    values: dict[str, str] = {}
    for line in header.splitlines():
        idx = line.find(":")
        if idx <= 0:
            continue
        key = line[:idx].strip()
        values[key] = _unquote(line[idx + 1:].strip())

    uuid = values.get("uuid", "")
    if not uuid:
        return None
    now = int(time.time() * 1000)
    stamp = int(values.get("timestamp") or 0) or now
    created = int(values.get("createdAt") or 0) or stamp
    updated = int(values.get("updatedAt") or 0) or stamp
    pinned = values.get("pinned", "false").lower() == "true"
    tags_raw = values.get("tags", "")
    tags = [t for t in tags_raw.split() if t]
    reminder = int(values.get("reminderAt") or 0)
    return RemoteNote(
        uuid=uuid, title=values.get("title", ""), content=body,
        created_at=created, updated_at=updated, pinned=pinned,
        tags=tags, reminder_at=reminder,
    )


def blob_sha(text: str) -> str:
    """Git addresses blobs by sha1("blob <len>\\0<bytes>")."""
    data = text.encode("utf-8")
    h = hashlib.sha1()
    h.update(f"blob {len(data)}\0".encode("ascii"))
    h.update(data)
    return h.hexdigest()


# ---- fetch -------------------------------------------------------------


def fetch(token: str, login: str, proxy: bool, local: list[object]) -> list[RemoteNote] | None:
    """Fetch the remote note set. None means the request itself failed."""
    api = _api_base(proxy)
    repo = f"{login}/{REPO_NAME}"
    branch = _default_branch(token, repo, api)
    head = _branch_head(token, repo, branch, api)
    if head is None:
        return None
    head_sha, tree = head
    if head_sha is None or tree is None:
        return []
    files = _tree_files(token, repo, tree, api)
    note_files = {p: s for p, s in files.items() if p.startswith(f"{DIR}/") and p.endswith(".md")}
    if not note_files:
        return []

    local_by_path: dict[str, object] = {}
    for n in local:
        local_by_path[path_for(n.uuid, n.title)] = n

    reused: list[RemoteNote] = []
    to_read: dict[str, str] = {}
    for path, sha in note_files.items():
        l = local_by_path.get(path)
        if l is not None and sha == blob_sha(
            render(l.uuid, l.title, l.body, l.created_at, l.updated_at,
                   l.pinned, l.tags, l.reminder_at)
        ):
            reused.append(RemoteNote(
                uuid=l.uuid, title=l.title, content=l.body,
                created_at=l.created_at, updated_at=l.updated_at,
                pinned=l.pinned, tags=list(l.tags), reminder_at=l.reminder_at,
            ))
        else:
            to_read[path] = sha

    if not to_read:
        return reused

    def read_one(path: str, sha: str) -> RemoteNote | None:
        code, body = _request("GET", f"{api}/repos/{repo}/git/blobs/{sha}", token)
        if code != 200:
            return None
        raw = _json_loads(body).get("content", "").replace("\n", "")
        if not raw:
            return None
        try:
            text = base64.b64decode(raw).decode("utf-8", errors="replace")
        except Exception:
            return None
        return parse_file(text)

    downloaded: list[RemoteNote] = []
    failed = False
    with ThreadPoolExecutor(max_workers=4) as pool:
        for note in pool.map(lambda kv: read_one(kv[0], kv[1]), to_read.items()):
            if note is None:
                failed = True
            else:
                downloaded.append(note)
    if failed and not downloaded:
        return None
    return downloaded + reused


# ---- push --------------------------------------------------------------


def push(token: str, login: str, proxy: bool,
         notes: list[object]) -> tuple[bool, str, dict[str, str] | None]:
    """Write the whole non-trashed note set as one commit.

    `notes` are local db.Note objects. Returns (ok, message, files).
    """
    api = _api_base(proxy)
    repo = f"{login}/{REPO_NAME}"
    branch = _default_branch(token, repo, api)
    head = _branch_head(token, repo, branch, api)
    if head is None:
        return False, "repository lookup failed", None
    head_sha, tree = head
    existing = _tree_files(token, repo, tree, api) if tree else {}
    after = dict(existing)

    desired: dict[str, str] = {}
    for n in notes:
        desired[path_for(n.uuid, n.title)] = render(
            n.uuid, n.title, n.body, n.created_at, n.updated_at,
            n.pinned, n.tags, n.reminder_at,
        )

    changes = {p: t for p, t in desired.items() if existing.get(p) != blob_sha(t)}
    entries = []
    changed = 0

    def create_blob(text: str) -> str | None:
        code, body = _request(
            "POST", f"{api}/repos/{repo}/git/blobs", token,
            _json.dumps({"content": text, "encoding": "utf-8"}),
        )
        if code not in (200, 201):
            return None
        return _json_loads(body).get("sha")

    if changes:
        with ThreadPoolExecutor(max_workers=4) as pool:
            blobs = list(pool.map(create_blob, changes.values()))
        for (path, _), sha in zip(changes.items(), blobs):
            if sha is None:
                return False, f"blob upload failed for {path}", None
            entries.append({"path": path, "mode": "100644", "type": "blob", "sha": sha})
            after[path] = sha
            changed += 1

    # Remove files this app owns that are no longer in the merged set.
    for path in list(existing.keys()):
        if not path.startswith(f"{DIR}/"):
            continue
        if path in desired:
            continue
        entries.append({"path": path, "mode": "100644", "type": "blob", "sha": None})
        after.pop(path)
        changed += 1

    if changed == 0:
        files = {p: s for p, s in after.items() if p.startswith(f"{DIR}/") and p.endswith(".md")}
        return True, "up to date", files

    tree_body = _json.dumps({
        "base_tree": tree,
        "tree": [
            {**e, "sha": None} if e["sha"] is None else e for e in entries
        ],
    })
    new_tree = _post_json(token, f"{api}/repos/{repo}/git/trees", tree_body)
    if new_tree is None:
        return False, "tree create failed", None

    commit_body: dict[str, object] = {
        "message": f"sync: {len(desired)} notes",
        "tree": new_tree,
    }
    if head_sha:
        commit_body["parents"] = [head_sha]
    new_commit = _post_json(token, f"{api}/repos/{repo}/git/commits",
                            _json.dumps(commit_body))
    if new_commit is None:
        return False, "commit failed", None

    if head_sha:
        ref_code, _ = _request(
            "PATCH", f"{api}/repos/{repo}/git/refs/heads/{branch}", token,
            _json.dumps({"sha": new_commit, "force": False}),
        )
    else:
        ref_code, _ = _request(
            "POST", f"{api}/repos/{repo}/git/refs", token,
            _json.dumps({"ref": f"refs/heads/{branch}", "sha": new_commit}),
        )

    if ref_code in (200, 201):
        files = {p: s for p, s in after.items() if p.startswith(f"{DIR}/") and p.endswith(".md")}
        return True, "pushed", files
    return False, f"ref update failed (HTTP {ref_code})", None


# ---- merge -------------------------------------------------------------


def merge(local: list[object], remote: list[RemoteNote]):
    """Per-uuid last-writer-wins.

    Returns `(upload, to_local)`:
      upload: local notes that should be pushed back up (non-trashed).
      to_local: remote notes missing locally or newer than the local copy.
    """
    local_by_uuid = {n.uuid: n for n in local}
    to_local: list[RemoteNote] = []
    for r in remote:
        l = local_by_uuid.get(r.uuid)
        if l is None:
            to_local.append(r)
        elif r.updated_at > l.updated_at:
            to_local.append(r)
    upload = [n for n in local if not getattr(n, "trashed", False)]
    return upload, to_local
