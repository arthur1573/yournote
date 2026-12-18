package com.yournote.app

import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Mirrors the note database into a private repository owned by the signed-in
 * GitHub user: `<login>/yournote-notes`.
 *
 * Why a repository and not "our cloud": the account already exists, the data
 * stays under the user's own control, and a plain git repo is a readable,
 * forkable, downloadable backup rather than a black box. If YourNote
 * disappears tomorrow the notes are still there, in a format anyone can read.
 *
 * Layout: one Markdown file per note under `notes/`, each with a small YAML
 * header carrying the fields the `.md` body cannot express (uuid, timestamps,
 * pin, tags, hidden flag). A single JSON bundle used to be simpler, but one
 * file per note means a note can be read, diffed, edited or linked straight
 * from the repository without unpacking an app-specific blob.
 *
 * Every sync is one commit over the Git tree API, so the history still works
 * as an undo log no matter how many notes changed.
 */
object GitHubNotes {
    const val REPO_NAME = "yournote-notes"
    /** Folder holding one file per note. */
    private const val DIR = "notes"
    /** The single-file bundle this format replaced; kept only for migration. */
    private const val LEGACY = "notes.json"
    // Resolved per call so the Settings switch can move every request onto
    // the Pages relay without restarting anything.
    private val API: String get() = GhNet.apiBase()

    /** One sync reads branch/head/tree in both directions; caching them for a
     *  minute turns four repository lookups into one. Cleared after a
     *  successful push so the next sync sees the new commit. */
    @Volatile private var meta: Meta? = null
    private const val META_TTL_MS = 60_000L

    /** One sync lists the same tree twice (fetch, then push's change check).
     *  Keeping the last listing by tree sha makes the second one free. */
    @Volatile private var treeCache: Pair<String, Map<String, String>>? = null

    private data class Meta(
        val repo: String,
        val branch: String,
        val head: String?,
        val tree: String?,
        val at: Long
    )

    /** [httpCode] lets callers tell "not signed in any more" from a real failure. */
    data class Result(
        val ok: Boolean,
        val message: String,
        val repo: String? = null,
        val httpCode: Int = 0,
        /** `path -> blob sha` of `notes/` right after this push, so the caller
         *  can refresh the local index without another tree request. */
        val files: Map<String, String>? = null
    )

    /** Everything a sync needs to change locally, plus the full set to upload. */
    data class Merge(val upload: List<Note>, val toLocal: List<Note>)

    /**
     * Create `<login>/yournote-notes` as a private repo if it does not exist.
     * `auto_init` matters: the Contents API cannot create a file in an empty
     * repository, because the branch has no first commit to parent it.
     */
    fun ensureRepo(token: String, login: String): Result {
        val repo = "$login/$REPO_NAME"
        // A sync that just talked to this repository does not need to prove it
        // exists again; the token is still exercised by the tree/blob calls.
        val recent = meta
        if (recent != null && recent.repo == repo &&
            System.currentTimeMillis() - recent.at < META_TTL_MS
        ) return Result(true, "exists", repo, 200)
        val (code, _) = request("GET", "$API/repos/$repo", token, null)
        if (code == 200) return Result(true, "exists", repo, code)
        // 404 is the normal "no repository yet" answer; anything else is a
        // real failure, and 401/403 means the stored token is no longer accepted.
        if (code != 404) return Result(false, "lookup failed (HTTP $code)", repo, code)

        val body = JSONObject()
            .put("name", REPO_NAME)
            .put("private", true)
            .put("description", "YourNote notes (synced from the Android app)")
            .put("auto_init", true)
            .toString()
        val (created, text) = request("POST", "$API/user/repos", token, body)
        return if (created == 201) {
            Result(true, "created", repo, created)
        } else {
            Result(false, "create failed (HTTP $created) ${text.take(120)}", repo, created)
        }
    }

    /**
     * Per-account settings snapshot, stored beside the notes folder
     * (`settings/<login>.json`) so it rides the same token and the same relay.
     * The notes sync never touches this path, so an old app build that does
     * not know about it simply leaves the file alone.
     */
    private fun settingsPath(login: String) = "settings/$login.json"

    /** The account's saved settings, or null when it never saved any. */
    fun readSettings(token: String, login: String): Pair<Int, String?> {
        val url = "$API/repos/$login/$REPO_NAME/contents/${settingsPath(login)}"
        val (code, text) = request("GET", url, token, null)
        if (code != 200) return code to null
        return try {
            val raw = JSONObject(text).optString("content")
            code to String(Base64.decode(raw, Base64.DEFAULT), Charsets.UTF_8)
        } catch (e: Exception) {
            code to null
        }
    }

    /** Writes the snapshot back, keeping the previous blob sha when one exists. */
    fun writeSettings(token: String, login: String, json: String): Result {
        val repo = "$login/$REPO_NAME"
        val url = "$API/repos/$repo/contents/${settingsPath(login)}"
        var sha: String? = null
        val (getCode, getText) = request("GET", url, token, null)
        if (getCode == 200) {
            sha = try {
                JSONObject(getText).optString("sha").ifBlank { null }
            } catch (e: Exception) {
                null
            }
        }
        val body = JSONObject()
            .put("message", "settings: sync app settings for $login")
            .put("content", Base64.encodeToString(json.toByteArray(Charsets.UTF_8), Base64.NO_WRAP))
            .apply { sha?.let { put("sha", it) } }
            .toString()
        val (code, text) = request("PUT", url, token, body)
        return if (code == 200 || code == 201) {
            Result(true, "settings saved", repo, code)
        } else {
            Result(false, "settings save failed (HTTP $code) ${text.take(80)}", repo, code)
        }
    }

    /**
     * Write the whole note set as one commit. Blocking; call from IO.
     *
     * Unchanged files are skipped by comparing their git blob hash with what
     * the tree already holds, so a sync that only edits one note uploads one
     * blob instead of the entire notebook.
     */
    fun push(token: String, login: String, notes: List<Note>): Result {
        val repo = "$login/$REPO_NAME"
        // Follow the repository's own default branch instead of assuming
        // `main`: accounts created before GitHub switched still get `master`,
        // and committing to a branch that does not exist fails with 422.
        val m = metaFor(token, repo)
            ?: return Result(false, "repository lookup failed", repo)
        val branch = m.branch
        // An emptied or freshly created repository has no commits at all:
        // default_branch answers "main" while /commits/main is a 404. That is
        // the normal first push, not a failure, so head/tree stay nullable and
        // the commit below is created without parents.
        val head = m.head
        val tree = m.tree
        val existing = if (tree == null) emptyMap() else treeFiles(token, repo, tree)
        val after = LinkedHashMap(existing)

        // Soft-deleted notes stay local-only: the repository is what other
        // readers see, and a tombstone file would just look like a note.
        val desired = LinkedHashMap<String, String>()
        for (n in notes) {
            if (n.deletedAt != null) continue
            desired[pathFor(n)] = render(n)
        }

        // Upload only the files whose blob hash changed, and do it in
        // parallel: on a first sync every note costs one round-trip, which
        // dwarfs the tree/commit calls around it. Eight lanes bring a
        // 60-note notebook down to roughly eight round-trips.
        val changes = desired.filter { (path, text) -> existing[path] != blobSha(text) }
        val entries = JSONArray()
        var changed = 0
        if (changes.isNotEmpty()) {
            val pool = Executors.newFixedThreadPool(8)
            try {
                val tasks = changes.map { (path, text) ->
                    path to pool.submit(java.util.concurrent.Callable { createBlob(token, repo, text) })
                }
                for ((path, future) in tasks) {
                    val sha = runCatching { future.get() }.getOrNull()
                        ?: return Result(false, "blob upload failed for $path", repo)
                    entries.put(entry(path, sha))
                    after[path] = sha
                    changed++
                }
            } finally {
                pool.shutdownNow()
                pool.awaitTermination(1, TimeUnit.SECONDS)
            }
        }
        // Files this app owns but the merged set no longer contains: a note
        // deleted on another device, or a title edit that renamed the file.
        // A null sha removes the path from the new tree.
        for (path in existing.keys) {
            if (!path.startsWith("$DIR/")) continue
            if (desired.containsKey(path)) continue
            entries.put(entry(path, null))
            after.remove(path)
            changed++
        }
        // One-time migration: leaving the old bundle behind would double
        // every note for anything that reads the repository.
        if (existing.containsKey(LEGACY)) {
            entries.put(entry(LEGACY, null))
            after.remove(LEGACY)
            changed++
        }
        val noteFiles = after.filterKeys { it.startsWith("$DIR/") && it.endsWith(".md") }
        if (changed == 0) return Result(true, "up to date", repo, 200, noteFiles)

        val newTree = post(
            token, "$API/repos/$repo/git/trees",
            JSONObject().apply {
                if (tree != null) put("base_tree", tree)
                put("tree", entries)
            }.toString()
        ) ?: return Result(false, "tree create failed", repo)

        val commitBody = JSONObject()
            .put("message", "sync: ${desired.size} notes")
            .put("tree", newTree)
        if (head != null) commitBody.put("parents", JSONArray().put(head))
        val newCommit = post(
            token, "$API/repos/$repo/git/commits", commitBody.toString()
        ) ?: return Result(false, "commit failed", repo)

        // Empty repository: the branch does not exist yet, so PATCH has
        // nothing to update — POST /git/refs creates it at the new commit.
        val (refCode, _) = if (head == null) {
            request(
                "POST",
                "$API/repos/$repo/git/refs",
                token,
                JSONObject().put("ref", "refs/heads/$branch").put("sha", newCommit).toString()
            )
        } else {
            request(
                "PATCH",
                "$API/repos/$repo/git/refs/heads/$branch",
                token,
                JSONObject().put("sha", newCommit).put("force", false).toString()
            )
        }
        return if (refCode in 200..299) {
            // Cache the commit we just created: the caller reads the remote file
            // list right after this and would otherwise pay three more calls.
            meta = Meta(repo, branch, newCommit, newTree, System.currentTimeMillis())
            treeCache = newTree to after
            Result(true, "pushed", repo, refCode, noteFiles)
        } else {
            meta = null
            Result(false, "ref update failed (HTTP $refCode)", repo, refCode)
        }
    }

    /**
     * Remove [paths] from the repository, leaving every other file alone.
     *
     * [push] rebuilds the whole `notes/` directory from this device's notes, so
     * using it to drop a remote-only file would also drop notes this device
     * never downloaded. A targeted tree edit is what the "not downloaded" rows
     * need.
     */
    fun deleteRemote(token: String, login: String, paths: List<String>): Boolean {
        if (paths.isEmpty()) return true
        val repo = "$login/$REPO_NAME"
        val m = metaFor(token, repo) ?: return false
        val head = m.head ?: return false
        val tree = m.tree ?: return false
        val entries = JSONArray()
        for (p in paths) entries.put(entry(p, null))
        val newTree = post(
            token,
            "$API/repos/$repo/git/trees",
            JSONObject().put("base_tree", tree).put("tree", entries).toString()
        ) ?: return false
        val newCommit = post(
            token,
            "$API/repos/$repo/git/commits",
            JSONObject()
                .put("message", "delete: ${paths.size} note(s)")
                .put("tree", newTree)
                .put("parents", JSONArray().put(head))
                .toString()
        ) ?: return false
        val (code, _) = request(
            "PATCH",
            "$API/repos/$repo/git/refs/heads/${m.branch}",
            token,
            JSONObject().put("sha", newCommit).put("force", false).toString()
        )
        return if (code in 200..299) {
            meta = Meta(repo, m.branch, newCommit, newTree, System.currentTimeMillis())
            true
        } else {
            meta = null
            false
        }
    }

    /**
     * Fetch the remote note set, or null when the request itself failed.
     * An empty list means the repository holds no notes yet.
     */
    fun fetch(token: String, login: String, local: List<Note> = emptyList()): List<Note>? {
        val repo = "$login/$REPO_NAME"
        val m = metaFor(token, repo) ?: return null
        val branch = m.branch
        val head = m.head ?: return emptyList()
        val tree = m.tree ?: return null
        val files = treeFiles(token, repo, tree)

        val noteFiles = files.filterKeys { it.startsWith("$DIR/") && it.endsWith(".md") }
        if (noteFiles.isEmpty()) {
            // Migration path: a repository synced by the previous build still
            // only has the JSON bundle. Read it once; the next push replaces
            // it with per-note files.
            return fetchLegacy(token, repo, branch) ?: emptyList()
        }
        // A file whose blob sha equals the payload this device would upload is
        // already identical on both sides: reuse the local note instead of
        // spending a round-trip on its content. On a routine sync of 70 notes
        // where one changed, this turns 70 downloads into zero.
        val localByPath = local.associateBy { pathFor(it) }
        val reused = ArrayList<Note>(noteFiles.size)
        val toRead = LinkedHashMap<String, String>()
        for ((path, sha) in noteFiles) {
            val l = localByPath[path]
            if (l != null && sha == blobSha(render(l))) reused += l else toRead[path] = sha
        }
        if (toRead.isEmpty()) {
            DebugLog.event("sync", "blobs reused=${reused.size} downloaded=0")
            return reused
        }
        val downloaded = readAll(token, repo, toRead) ?: return null
        DebugLog.event("sync", "blobs reused=${reused.size} downloaded=${toRead.size}")
        return downloaded + reused
    }

    private fun readAll(token: String, repo: String, files: Map<String, String>): List<Note>? {
        // One request per note is unavoidable with per-file storage. Eight
        // lanes keep a large notebook from turning a sync into a stall.
        val pool = Executors.newFixedThreadPool(8)
        return try {
            val tasks = files.map { (path, sha) ->
                java.util.concurrent.Callable {
                    val (code, body) = request("GET", "$API/repos/$repo/git/blobs/$sha", token, null)
                    if (code != 200) null
                    else runCatching {
                        val o = JSONObject(body)
                        val raw = o.optString("content").replace("\n", "")
                        if (raw.isBlank()) null
                        else parseFile(String(Base64.decode(raw, Base64.DEFAULT), Charsets.UTF_8))
                    }.getOrNull()
                }
            }
            val notes = ArrayList<Note>(tasks.size)
            var failed = false
            pool.invokeAll(tasks).forEach { f ->
                val n = runCatching { f.get() }.getOrNull()
                if (n == null) failed = true else notes += n
            }
            if (failed && notes.isEmpty()) null else notes
        } finally {
            pool.shutdownNow()
            pool.awaitTermination(1, TimeUnit.SECONDS)
        }
    }

    /** The pre-per-file layout: one JSON array of notes. */
    private fun fetchLegacy(token: String, repo: String, branch: String): List<Note>? {
        val path = "$API/repos/$repo/contents/$LEGACY?ref=$branch"
        val (code, body) = request("GET", path, token, null)
        if (code != 200) return null
        return runCatching {
            val o = JSONObject(body)
            val sha = o.optString("sha")
            var raw = o.optString("content").replace("\n", "")
            // Contents API stops inlining at 1 MB: past that it answers with
            // encoding="none" and an empty content field, which used to decode
            // to "" and fail the whole sync. The blob endpoint carries the same
            // base64 payload up to 100 MB, so fall back to it by sha.
            if (raw.isBlank() && sha.isNotBlank()) {
                val (bCode, bBody) = request("GET", "$API/repos/$repo/git/blobs/$sha", token, null)
                if (bCode != 200) error("blob read failed (HTTP $bCode)")
                raw = JSONObject(bBody).optString("content").replace("\n", "")
            }
            if (raw.isBlank()) error("empty content")
            val json = String(Base64.decode(raw, Base64.DEFAULT), Charsets.UTF_8)
            fromJson(json)
        }.getOrNull()
    }

    // ---- git plumbing ------------------------------------------------------

    /** Head commit sha plus its tree sha, in a single request. */
    private fun branchHead(token: String, repo: String, branch: String): Pair<String, String?>? {
        val (code, body) = request("GET", "$API/repos/$repo/commits/$branch", token, null)
        if (code != 200) return null
        return runCatching {
            val o = JSONObject(body)
            val sha = o.optString("sha").takeIf { it.isNotBlank() } ?: return null
            sha to o.optJSONObject("commit")?.optJSONObject("tree")?.optString("sha")
                ?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    private fun headCommit(token: String, repo: String, branch: String): String? {
        val (code, body) = request("GET", "$API/repos/$repo/git/ref/heads/$branch", token, null)
        if (code != 200) return null
        return runCatching { JSONObject(body).optJSONObject("object")?.optString("sha") }
            .getOrNull()?.takeIf { it.isNotBlank() }
    }

    private fun commitTree(token: String, repo: String, commitSha: String): String? {
        val (code, body) = request("GET", "$API/repos/$repo/git/commits/$commitSha", token, null)
        if (code != 200) return null
        return runCatching { JSONObject(body).optJSONObject("tree")?.optString("sha") }
            .getOrNull()?.takeIf { it.isNotBlank() }
    }

    /** path -> blob sha for every blob in the tree. */
    private fun treeFiles(token: String, repo: String, treeSha: String): Map<String, String> {
        treeCache?.let { (sha, files) -> if (sha == treeSha) return files }
        val (code, body) = request("GET", "$API/repos/$repo/git/trees/$treeSha?recursive=1", token, null)
        if (code != 200) return emptyMap()
        val files = runCatching {
            val out = LinkedHashMap<String, String>()
            val arr = JSONObject(body).optJSONArray("tree") ?: return@runCatching out
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                if (o.optString("type") != "blob") continue
                val path = o.optString("path")
                if (path.isNotBlank()) out[path] = o.optString("sha")
            }
            out
        }.getOrElse { emptyMap() }
        if (files.isNotEmpty()) treeCache = treeSha to files
        return files
    }

    private fun createBlob(token: String, repo: String, text: String): String? {
        val (code, body) = request(
            "POST", "$API/repos/$repo/git/blobs", token,
            JSONObject().put("content", text).put("encoding", "utf-8").toString()
        )
        if (code !in 200..299) return null
        return runCatching { JSONObject(body).optString("sha") }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    private fun post(token: String, url: String, body: String): String? {
        val (code, text) = request("POST", url, token, body)
        if (code !in 200..299) return null
        return runCatching { JSONObject(text).optString("sha") }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    /** A tree entry; a null [sha] is git's way of deleting the path. */
    private fun entry(path: String, sha: String?): JSONObject = JSONObject()
        .put("path", path)
        .put("mode", "100644")
        .put("type", "blob")
        .put("sha", if (sha == null) JSONObject.NULL else sha)

    /** Git addresses blobs by sha1("blob <len>\0<bytes>"); matching it locally
     *  is what lets an unchanged note skip its upload. */
    private fun blobSha(text: String): String {
        val bytes = text.toByteArray(Charsets.UTF_8)
        val md = MessageDigest.getInstance("SHA-1")
        md.update("blob ${bytes.size}\u0000".toByteArray(Charsets.US_ASCII))
        md.update(bytes)
        return md.digest().joinToString("") { String.format("%02x", it) }
    }

    private fun metaFor(token: String, repo: String): Meta? {
        val cached = meta
        if (cached != null && cached.repo == repo &&
            System.currentTimeMillis() - cached.at < META_TTL_MS
        ) return cached
        val branch = defaultBranch(token, repo)
        // One call for both the head and its tree: GET /commits/{branch}
        // carries commit.sha and commit.tree.sha, where the old path spent
        // three round-trips (repo, ref, commit).
        val head = branchHead(token, repo, branch)
        val tree = head?.second
        val headSha = head?.first
        val fresh = Meta(repo, branch, headSha, tree, System.currentTimeMillis())
        meta = fresh
        return fresh
    }

    private fun defaultBranch(token: String, repo: String): String {
        val (code, body) = request("GET", "$API/repos/$repo", token, null)
        if (code != 200) return "main"
        return runCatching { JSONObject(body).optString("default_branch") }
            .getOrNull()?.takeIf { it.isNotBlank() } ?: "main"
    }

    /**
     * Per-uuid last-writer-wins. Remote items missing locally come back in
     * `toLocal` (id = 0, so the caller inserts them); remote items that are
     * newer than the local copy come back with the local id so the caller
     * updates in place instead of creating a duplicate.
     */
    fun merge(local: List<Note>, remote: List<Note>): Merge {
        val localByUuid = local.associateBy { it.uuid }.toMutableMap()
        val toLocal = mutableListOf<Note>()
        for (r in remote) {
            val l = localByUuid[r.uuid]
            if (l == null) {
                localByUuid[r.uuid] = r
                toLocal += r
            } else if (r.updatedAt > l.updatedAt || (l.content.isBlank() && r.content.isNotBlank())) {
                // A local empty shell (body blank) must not mask a remote note
                // that still has content: treat the remote body as the winner
                // and restore it, even when the local row was stamped later.
                localByUuid[r.uuid] = r
                toLocal += r.copy(id = l.id)
            }
        }
        return Merge(localByUuid.values.toList(), toLocal)
    }

    // ---- file format -------------------------------------------------------

    /** `<title>-<uuid8>.md`: readable in the repository listing, still unique. */
    fun pathFor(n: Note): String = "$DIR/${slug(n.title, n.uuid)}.md"

    /** Content hash of the payload this note would upload. Callers compare it
     *  with the sha recorded in [SyncIndex] to spot notes edited after a sync.
     *  Only meaningful when E2EE is off: encrypted payloads carry random IVs,
     *  so their ciphertext can never be reproduced locally. */
    fun localSha(n: Note): String = blobSha(render(n))

    /** Path -> blob sha for every note file in the remote tree. */
    fun remoteFiles(token: String, login: String): Map<String, String>? {
        val repo = "$login/$REPO_NAME"
        val m = metaFor(token, repo) ?: return null
        val tree = m.tree ?: return emptyMap()
        return treeFiles(token, repo, tree)
            .filterKeys { it.startsWith("$DIR/") && it.endsWith(".md") }
    }

    /** Read one note file by path, for the "not downloaded" rows. */
    /** Outcome of pulling one remote file; [code] is the HTTP status, -1 when
     *  the request never reached GitHub, 0 when the body itself was unusable. */
    data class Download(val note: Note?, val code: Int) {
        val ok: Boolean get() = note != null
    }

    /**
     * Download through the file path instead of a blob sha.
     *
     * The index keeps the sha of the file as it looked at the last sync. Once
     * another device — or a rename — rewrites that file, the old sha answers
     * 404 and the note becomes undownloadable even though the path still
     * resolves. Asking for the path lets GitHub find the current file.
     */
    fun downloadByPath(token: String, login: String, path: String): Download {
        val repo = "$login/$REPO_NAME"
        val branch = metaFor(token, repo)?.branch ?: "main"
        // Each segment is encoded on its own so the slashes stay intact; note
        // names carry spaces, emoji and quotes that break a raw URL.
        val encoded = path.split("/").joinToString("/") { seg ->
            java.net.URLEncoder.encode(seg, "UTF-8").replace("+", "%20")
        }
        val (code, text) = requestRaw("$API/repos/$repo/contents/$encoded?ref=$branch", token)
        if (code != 200 || text.isBlank()) {
            DebugLog.log("dl", "path ($path) -> $code")
            return Download(null, if (code == 200) 0 else code)
        }
        val note = runCatching { parseFile(text) }.getOrNull()
        if (note == null) {
            DebugLog.log("dl", "path ($path) -> unparsable body")
            return Download(null, 0)
        }
        return Download(note, 200)
    }

    fun downloadOne(token: String, login: String, path: String, sha: String): Download {
        val repo = "$login/$REPO_NAME"
        val (code, body) = request("GET", "$API/repos/$repo/git/blobs/$sha", token, null)
        if (code != 200) {
            DebugLog.log("dl", "blob ${sha.take(7)} ($path) -> $code")
            return Download(null, code)
        }
        val json = runCatching { JSONObject(body) }.getOrNull()
        val b64 = json?.optString("content")?.replace("\n", "").orEmpty()
        val text = if (b64.isNotBlank()) {
            runCatching { String(Base64.decode(b64, Base64.DEFAULT), Charsets.UTF_8) }.getOrNull()
        } else {
            // GitHub answers encoding=none with an empty body for blobs over
            // 1 MB; the raw media type still hands over the file itself.
            val (rc, raw) = requestRaw("$API/repos/$repo/git/blobs/$sha", token)
            if (rc == 200 && raw.isNotBlank()) raw else null
        }
        val note = text?.let { runCatching { parseFile(it) }.getOrNull() }
        if (note == null) DebugLog.log("dl", "blob ${sha.take(7)} ($path) -> unparsable body")
        return Download(note, if (note == null) 0 else code)
    }

    private fun slug(title: String, uuid: String): String {
        val cleaned = title.trim()
            .replace(Regex("[\\\\/:*?\"<>|]"), " ")
            .replace(Regex("[\\r\\n\\t]+"), " ")
            .replace(Regex("\\s+"), "-")
            .trim('.', '-', ' ')
            .take(40)
        val tail = uuid.replace("-", "").take(8).ifBlank { "note" }
        return "${cleaned.ifBlank { "note" }}-$tail"
    }

    private fun render(n: Note): String {
        val head = StringBuilder("---\n")
        head.append("uuid: ").append(n.uuid).append('\n')
        head.append("title: ").append(quote(n.title)).append('\n')
        head.append("timestamp: ").append(n.timestamp).append('\n')
        head.append("createdAt: ").append(n.createdAt).append('\n')
        head.append("updatedAt: ").append(n.updatedAt).append('\n')
        head.append("pinned: ").append(n.pinned).append('\n')
        head.append("hidden: ").append(n.hidden).append('\n')
        head.append("tags: ").append(quote(n.tags)).append('\n')
        head.append("indents: ").append(quote(n.indents)).append('\n')
        if (n.deletedAt != null) head.append("deletedAt: ").append(n.deletedAt).append('\n')
        if (n.reminderAt != null) head.append("reminderAt: ").append(n.reminderAt).append('\n')
        head.append("---\n\n")
        return head.toString() + n.content
    }

    private fun quote(s: String): String =
        "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + "\""

    private fun unquote(s: String): String {
        if (s.length < 2 || !s.startsWith("\"") || !s.endsWith("\"")) return s
        return s.substring(1, s.length - 1)
            .replace("\\n", "\n")
            .replace("\\\"", "\"")
            .replace("\\\\", "\\")
    }

    private fun parseFile(text: String): Note? {
        if (!text.startsWith("---")) return null
        val end = text.indexOf("\n---", startIndex = 3)
        if (end < 0) return null
        val header = text.substring(3, end)
        val body = text.substring(end + 4).removePrefix("\n")
        var uuid = ""
        var title = ""
        var ts = 0L
        var created = 0L
        var updated = 0L
        var pinned = false
        var hidden = false
        var tags = ""
        var indents = ""
        var deletedAt: Long? = null
        var reminderAt: Long? = null
        for (line in header.lineSequence()) {
            val idx = line.indexOf(':')
            if (idx <= 0) continue
            val key = line.substring(0, idx).trim()
            val value = unquote(line.substring(idx + 1).trim())
            when (key) {
                "uuid" -> uuid = value
                "title" -> title = value
                "timestamp" -> ts = value.toLongOrNull() ?: 0L
                "createdAt" -> created = value.toLongOrNull() ?: 0L
                "updatedAt" -> updated = value.toLongOrNull() ?: 0L
                "pinned" -> pinned = value.toBoolean()
                "hidden" -> hidden = value.toBoolean()
                "tags" -> tags = value
                "indents" -> indents = value
                "deletedAt" -> deletedAt = value.toLongOrNull()
                "reminderAt" -> reminderAt = value.toLongOrNull()
            }
        }
        if (uuid.isBlank()) return null
        val now = System.currentTimeMillis()
        val stamp = ts.takeIf { it > 0 } ?: now
        return Note(
            uuid = uuid,
            title = title,
            content = body,
            timestamp = stamp,
            createdAt = created.takeIf { it > 0 } ?: stamp,
            updatedAt = updated.takeIf { it > 0 } ?: stamp,
            pinned = pinned,
            indents = indents,
            tags = tags,
            hidden = hidden,
            deletedAt = deletedAt,
            reminderAt = reminderAt,
        )
    }

    private fun fromJson(text: String): List<Note> {
        val root = JSONObject(text)
        val arr = root.optJSONArray("notes") ?: return emptyList()
        val out = ArrayList<Note>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val uuid = o.optString("uuid")
            if (uuid.isBlank()) continue
            val ts = o.optLong("timestamp", System.currentTimeMillis())
            out += Note(
                uuid = uuid,
                title = o.optString("title"),
                content = o.optString("content"),
                timestamp = ts,
                createdAt = o.optLong("createdAt", ts),
                updatedAt = o.optLong("updatedAt", ts),
                pinned = o.optBoolean("pinned", false),
                indents = o.optString("indents"),
                tags = o.optString("tags"),
                hidden = o.optBoolean("hidden", false),
                deletedAt = if (o.isNull("deletedAt")) null else o.optLong("deletedAt"),
                reminderAt = if (o.isNull("reminderAt")) null else o.optLong("reminderAt"),
            )
        }
        return out
    }

    // ---- http --------------------------------------------------------------

    /** Same GET, but asking GitHub for the file itself instead of the JSON
     *  envelope, which is what large blobs need. */
    private fun requestRaw(url: String, token: String): Pair<Int, String> = try {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.requestMethod = "GET"
        conn.connectTimeout = 20_000
        conn.readTimeout = 60_000
        conn.setRequestProperty("Accept", "application/vnd.github.raw")
        conn.setRequestProperty("Authorization", "Bearer $token")
        conn.setRequestProperty("User-Agent", "yournote-android")
        val code = conn.responseCode
        val text = (if (code in 200..299) conn.inputStream else conn.errorStream)
            ?.bufferedReader()?.use { it.readText() }.orEmpty()
        if (code !in 200..299) DebugLog.log("http", "raw blob -> $code")
        code to text
    } catch (e: Exception) {
        DebugLog.log("http", "raw blob -> ${e.javaClass.simpleName}")
        -1 to ""
    }

    private fun request(
        method: String,
        url: String,
        token: String,
        body: String?,
    ): Pair<Int, String> {
        return try {
            val conn = URL(url).openConnection() as HttpURLConnection
            conn.requestMethod = method
            conn.connectTimeout = 20_000
            conn.readTimeout = 60_000
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            conn.setRequestProperty("Authorization", "Bearer $token")
            conn.setRequestProperty("User-Agent", "yournote-android")
            if (body != null) {
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val code = conn.responseCode
            val text = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                // Without this line a failed sync leaves no evidence at all;
                // the token is never part of the url, so it stays out of the log.
                DebugLog.event("http", "$method ${url.substringAfter("/repos/")} -> $code")
            }
            code to text
        } catch (e: Exception) {
            DebugLog.event("http", "$method ${url.substringAfter("/repos/")} -> ${e.javaClass.simpleName}")
            -1 to (e.message ?: "network error")
        }
    }
}
