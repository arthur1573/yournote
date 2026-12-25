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
    /** Main (newest notes) repository. */
    const val REPO_NAME = "yournote-notes"

    /** Size in KB of the main mirror repo, or null when it could not be read. */
    fun repoSizeKb(token: String, login: String): Long? {
        val (code, body) = request("GET", "$API/repos/$login/$REPO_NAME", token, null)
        if (code != 200) return null
        return runCatching { JSONObject(body).optLong("size") }.getOrNull()
    }
    /** Prefix for rolled archive repositories: `yournote-notes-1`, `-2`, ...
     *  also matches the older per-year repos (`-2025`) kept for migration. */
    const val ARCHIVE_PREFIX = "yournote-notes-"
    /** Legacy single archive repo from the two-bucket build; kept only so a
     *  sync can still read and migrate its old files. */
    private const val REPO_ARCHIVE = "yournote-notes-archive"
    /** Soft cap on one repository's uploaded markdown payload before the next
     *  private repo is rolled out. Frontmatter bytes count toward the total. */
    private const val ARCHIVE_MAX_MB = 500L
    private val ARCHIVE_MAX_BYTES = ARCHIVE_MAX_MB * 1024 * 1024
    /** Folder holding one file per note, inside either repository. */
    private const val DIR = "notes"
    /** The single-file bundle this format replaced; kept only for migration. */
    private const val LEGACY = "notes.json"
    /** Folder holding private auto-uploaded debug logs, one subfolder per install. */
    const val AUTO_LOG_DIR = "logs/auto"
    // Resolved per call so the Settings switch can move every request onto
    // the Pages relay without restarting anything.
    private val API: String get() = GhNet.apiBase()

    /** One sync reads branch/head/tree in both directions; caching them for a
     *  minute turns four repository lookups into one. Cleared after a
     *  successful push so the next sync sees the new commit. Keyed per repo. */
    private val metaByRepo = HashMap<String, Meta>()
    private const val META_TTL_MS = 60_000L

    /** One sync lists the same tree twice (fetch, then push's change check).
     *  Keeping the last listing by tree sha makes the second one free. */
    private val treeCacheByRepo = HashMap<String, Pair<String, Map<String, String>>>()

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
        val files: Map<String, String>? = null,
        /** Notes actually written or removed on the mirror this sync. */
        val changed: Int = 0
    )

    /** Per-file completion callback for the fetch/push lanes. [done] / [total]
     *  are scoped to the current batch; total 0 means "count unknown yet". */
    typealias ProgressCallback = (done: Int, total: Int) -> Unit

    /** Everything a sync needs to change locally, plus the full set to upload.
     *  [drop] are duplicate copies this device holds locally (id != 0) that the
     *  caller should soft-delete; remote-only copies are listed only so they are
     *  not pushed back up. */
    data class Merge(
        val upload: List<Note>,
        val toLocal: List<Note>,
        val drop: List<Note> = emptyList(),
        /** Retained losing copies of two-device conflicts; local-only, never
         *  pushed to the mirror. The winner rides in [toLocal]/[upload]. */
        val conflicts: List<Note> = emptyList()
    )

    /**
     * Create `<login>/yournote-notes` as a private repo if it does not exist.
     * `auto_init` matters: the Contents API cannot create a file in an empty
     * repository, because the branch has no first commit to parent it.
     */
    fun ensureRepo(token: String, login: String): Result {
        val main = ensureOneRepo(token, login, REPO_NAME, "YourNote notes (synced from the Android app)")
        return main
    }

    private fun ensureOneRepo(
        token: String,
        login: String,
        name: String,
        description: String
    ): Result {
        val repo = "$login/$name"
        val recent = metaByRepo[repo]
        if (recent != null && System.currentTimeMillis() - recent.at < META_TTL_MS) {
            return Result(true, "exists", repo, 200)
        }
        val (code, _) = request("GET", "$API/repos/$repo", token, null)
        if (code == 200) return Result(true, "exists", repo, code)
        // 404 is the normal "no repository yet" answer; anything else is a
        // real failure, and 401/403 means the stored token is no longer accepted.
        if (code != 404) return Result(false, "lookup failed (HTTP $code)", repo, code)

        val body = JSONObject()
            .put("name", name)
            .put("private", true)
            .put("description", description)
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
    fun readSettings(token: String, login: String): Pair<Int, String?> =
        readRemoteFile(token, login, settingsPath(login))

    /** Read any markdown/JSON file off the main mirror at [path]. Decodes the
     *  base64 content; returns the HTTP code and null on a non-200 or parse
     *  failure. Shared by the settings snapshot and the remote config layer. */
    fun readRemoteFile(token: String, login: String, path: String): Pair<Int, String?> {
        val url = "$API/repos/$login/$REPO_NAME/contents/$path"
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

    /** One auto-uploaded log file held in the notes mirror. */
    data class AutoLogEntry(val path: String, val sha: String, val name: String)

    /**
     * List the auto logs held under `logs/auto/<install>/`. The Contents API
     * returns a JSON array of entries; a missing or unreadable folder yields
     * an empty list rather than throwing.
     */
    fun listAutoLogs(token: String, login: String, install: String): List<AutoLogEntry> {
        val dir = "$AUTO_LOG_DIR/$install"
        val url = "$API/repos/$login/$REPO_NAME/contents/$dir"
        val (code, body) = request("GET", url, token, null)
        if (code != 200) return emptyList()
        return runCatching {
            val arr = org.json.JSONArray(body)
            val out = ArrayList<AutoLogEntry>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val p = o.optString("path")
                val sha = o.optString("sha")
                if (p.isNotBlank() && sha.isNotBlank()) {
                    out += AutoLogEntry(p, sha, o.optString("name"))
                }
            }
            out
        }.getOrElse { emptyList() }
    }

    /**
     * Write one auto log file through the Contents API, keeping the previous
     * blob sha when the file already exists. Returns a [Result] carrying the
     * HTTP code so the caller can tell a dropped token apart from a real failure.
     */
    fun putAutoLog(token: String, login: String, relPath: String, text: String, message: String): Result {
        val url = "$API/repos/$login/$REPO_NAME/contents/$relPath"
        var sha: String? = null
        val (gCode, gText) = request("GET", url, token, null)
        if (gCode == 200) {
            sha = runCatching { JSONObject(gText).optString("sha").ifBlank { null } }.getOrNull()
        }
        val body = JSONObject()
            .put("message", message)
            .put("content", Base64.encodeToString(text.toByteArray(Charsets.UTF_8), Base64.NO_WRAP))
            .apply { sha?.let { put("sha", it) } }
            .toString()
        val (code, resp) = request("PUT", url, token, body)
        return if (code == 200 || code == 201) {
            Result(true, "log saved", "$login/$REPO_NAME", code)
        } else {
            Result(false, "log save failed (HTTP $code) ${resp.take(80)}", "$login/$REPO_NAME", code)
        }
    }

    /**
     * Delete stale auto log files by path. Each Contents-API delete is its own
     * commit; a missing sha (already gone) is skipped. Returns false if any
     * delete did not succeed.
     */
    fun deleteAutoLogs(token: String, login: String, paths: List<String>): Boolean {
        if (paths.isEmpty()) return true
        var ok = true
        for (p in paths) {
            val url = "$API/repos/$login/$REPO_NAME/contents/$p"
            var sha: String? = null
            val (gCode, gText) = request("GET", url, token, null)
            if (gCode == 200) {
                sha = runCatching { JSONObject(gText).optString("sha").ifBlank { null } }.getOrNull()
            }
            if (sha == null) continue
            val body = JSONObject()
                .put("message", "logs: prune stale auto log")
                .put("sha", sha)
                .toString()
            val (code, _) = request("DELETE", url, token, body)
            if (code !in 200..299) ok = false
        }
        return ok
    }

    /**
     * Write the whole note set, split by payload size across the main repo
     * and rolled archive repos. Blocking; call from IO.
     *
     * Notes are ordered oldest-first and packed into size-capped batches; the
     * newest batch goes to the main repo, older batches roll into
     * `yournote-notes-1`, `-2`, ... Unchanged files are skipped by comparing
     * their git blob hash with what the tree already holds.
     */
    fun push(
        token: String,
        login: String,
        notes: List<Note>,
        onProgress: ProgressCallback? = null
    ): Result {
        // Conflict copies stay local-only; tombstones (soft-deleted notes) ride
        // the mirror as deletion markers so other devices can follow the drop.
        val batches = bucketBySize(notes.filter { !isConflictCopy(it) })
        val files = LinkedHashMap<String, String>()
        var failure: Result? = null
        var changedTotal = 0
        val n = batches.size
        for ((idx, batch) in batches.withIndex()) {
            val slot = n - 1 - idx // 0 = newest (main), 1 = first archive, ...
            val repoName = if (slot == 0) REPO_NAME else "$ARCHIVE_PREFIX$slot"
            ensureOneRepo(token, login, repoName, "YourNote archived notes")
            val r = pushRepo(token, login, repoName, batch, dropLegacy = slot == 0, onProgress)
            if (!r.ok) { failure = r; break }
            r.files?.let { files.putAll(it) }
            changedTotal += r.changed
        }
        return failure ?: Result(true, "pushed", "$login/$REPO_NAME", 200, files, changedTotal)
    }

    /** Split notes into size-capped batches, oldest first. A single note over
     *  the cap still forms its own batch rather than being cut in half. */
    private fun bucketBySize(notes: List<Note>): List<List<Note>> {
        val ordered = notes.sortedBy { if (it.createdAt > 0) it.createdAt else it.timestamp }
        val buckets = mutableListOf<MutableList<Note>>()
        var cur = mutableListOf<Note>()
        var bytes = 0L
        for (n in ordered) {
            val b = render(n).toByteArray(Charsets.UTF_8).size
            if (bytes + b > ARCHIVE_MAX_BYTES && cur.isNotEmpty()) {
                buckets.add(cur)
                cur = mutableListOf()
                bytes = 0
            }
            cur.add(n)
            bytes += b
        }
        if (cur.isNotEmpty()) buckets.add(cur)
        return buckets
    }

    /**
     * Rebuild one repository's `notes/` directory from [notesForRepo]. Files
     * this app owns but the merged set no longer holds are removed (a deleted
     * note, a title rename, or a note that moved to the other bucket).
     */
    private fun pushRepo(
        token: String,
        login: String,
        repoName: String,
        notesForRepo: List<Note>,
        dropLegacy: Boolean,
        onProgress: ProgressCallback?
    ): Result {
        var once = pushRepoOnce(token, login, repoName, notesForRepo, dropLegacy, onProgress)
        // A non-fast-forward (409/422) means the cached head was stale: another
        // client advanced the branch between our listing and the ref update.
        // Drop the cached head/tree and replay once against the latest commit.
        if (!once.ok && (once.httpCode == 409 || once.httpCode == 422)) {
            metaByRepo.remove("$login/$repoName")
            treeCacheByRepo.remove("$login/$repoName")
            once = pushRepoOnce(token, login, repoName, notesForRepo, dropLegacy, onProgress)
        }
        return once
    }

    private fun pushRepoOnce(
        token: String,
        login: String,
        repoName: String,
        notesForRepo: List<Note>,
        dropLegacy: Boolean,
        onProgress: ProgressCallback?
    ): Result {
        val repo = "$login/$repoName"
        val m = metaFor(token, repo) ?: return Result(false, "repository lookup failed", repo)
        val branch = m.branch
        val head = m.head
        val tree = m.tree
        val existing = if (tree == null) emptyMap() else treeFiles(token, repo, tree)
        val after = LinkedHashMap(existing)

        // Tombstones are uploaded as deletion markers; conflict copies stay
        // local-only and are never written to the mirror.
        val desired = LinkedHashMap<String, String>()
        for (n in notesForRepo) {
            if (isConflictCopy(n)) continue
            desired[pathFor(n)] = render(n)
        }

        // Upload only the files whose blob hash changed, in parallel lanes.
        val changes = desired.filter { (path, text) -> existing[path] != blobSha(text) }
        val entries = JSONArray()
        var changed = 0
        if (changes.isNotEmpty()) {
            val pool = Executors.newFixedThreadPool(12)
            try {
                val tasks = changes.map { (path, text) ->
                    path to pool.submit(java.util.concurrent.Callable { createBlob(token, repo, text) })
                }
                var done = 0
                onProgress?.invoke(done, changes.size)
                for ((path, future) in tasks) {
                    val sha = runCatching { future.get() }.getOrNull()
                        ?: return Result(false, "blob upload failed for $path", repo)
                    entries.put(entry(path, sha))
                    after[path] = sha
                    changed++
                    done++
                    onProgress?.invoke(done, changes.size)
                }
            } finally {
                pool.shutdownNow()
                pool.awaitTermination(1, TimeUnit.SECONDS)
            }
        }
        // Files this app owns but the merged set no longer contains: a note
        // deleted on another device, a title rename, or a note that moved to the
        // other bucket. A null sha removes the path from the new tree.
        for (path in existing.keys) {
            if (!path.startsWith("$DIR/")) continue
            if (desired.containsKey(path)) continue
            entries.put(entry(path, null))
            after.remove(path)
            changed++
        }
        if (dropLegacy && existing.containsKey(LEGACY)) {
            entries.put(entry(LEGACY, null))
            after.remove(LEGACY)
            changed++
        }
        val noteFiles = after.filterKeys { it.startsWith("$DIR/") && it.endsWith(".md") }
        if (changed == 0) return Result(true, "up to date", repo, 200, noteFiles, 0)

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
            metaByRepo[repo] = Meta(repo, branch, newCommit, newTree, System.currentTimeMillis())
            treeCacheByRepo[repo] = newTree to after
            Result(true, "pushed", repo, refCode, noteFiles, changed)
        } else {
            metaByRepo.remove(repo)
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
        val repos = listNoteRepos(token, login)
        val metas = repos.mapNotNull { r ->
            val repo = "$login/$r"
            metaFor(token, repo)?.let { repo to it }
        }
        val filesByRepo = metas.associate { (repo, m) ->
            repo to (m.tree?.let { treeFiles(token, repo, it) }?.keys.orEmpty())
        }
        var ok = true
        for ((repo, repoPaths) in paths.groupBy { p ->
            filesByRepo.entries.firstOrNull { p in it.value }?.key
        }) {
            if (repo == null) continue
            val m = metas.firstOrNull { it.first == repo }?.second
            if (!deleteFromRepo(token, repo, m, repoPaths)) ok = false
        }
        return ok
    }

    private fun deleteFromRepo(
        token: String,
        repo: String,
        m: Meta?,
        paths: List<String>
    ): Boolean {
        if (paths.isEmpty()) return true
        val meta = m ?: return false
        val head = meta.head ?: return false
        val tree = meta.tree ?: return false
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
            "$API/repos/$repo/git/refs/heads/${meta.branch}",
            token,
            JSONObject().put("sha", newCommit).put("force", false).toString()
        )
        return if (code in 200..299) {
            metaByRepo[repo] = Meta(repo, meta.branch, newCommit, newTree, System.currentTimeMillis())
            true
        } else {
            metaByRepo.remove(repo)
            false
        }
    }

    /**
     * Fetch the remote note set, or null when the request itself failed.
     * An empty list means the repository holds no notes yet.
     */
    fun fetch(
        token: String,
        login: String,
        local: List<Note> = emptyList(),
        onProgress: ProgressCallback? = null
    ): List<Note>? {
        val repos = listNoteRepos(token, login)
        val metas = repos.mapNotNull { r ->
            metaFor(token, "$login/$r")?.let { "$login/$r" to it }
        }
        if (metas.isEmpty()) return null

        // path -> (repo it belongs to, blob sha)
        val files = LinkedHashMap<String, Pair<String, String>>()
        for ((repo, m) in metas) {
            if (m.tree == null) continue
            treeFiles(token, repo, m.tree).forEach { (p, sha) ->
                if (p.startsWith("$DIR/") && p.endsWith(".md")) files[p] = repo to sha
            }
        }
        if (files.isEmpty()) {
            // Migration path: a repository synced by the previous build still
            // only has the JSON bundle. Read it once; the next push replaces
            // it with per-note files.
            val mainRepo = "$login/$REPO_NAME"
            val mainBranch = metas.firstOrNull { it.first == mainRepo }?.second?.branch
            return if (mainBranch != null) fetchLegacy(token, mainRepo, mainBranch) ?: emptyList()
            else emptyList()
        }
        // A file whose blob sha equals the payload this device would upload is
        // already identical on both sides: reuse the local note instead of
        // spending a round-trip on its content.
        val localByPath = local.associateBy { pathFor(it) }
        val reused = ArrayList<Note>(files.size)
        val toRead = LinkedHashMap<String, Pair<String, String>>()
        for ((path, pair) in files) {
            val l = localByPath[path]
            if (l != null && pair.second == blobSha(render(l))) reused += l else toRead[path] = pair
        }
        if (toRead.isEmpty()) {
            DebugLog.event("sync", "blobs reused=${reused.size} downloaded=0")
            return reused
        }
        val downloaded = readAll(token, toRead, onProgress) ?: return null
        DebugLog.event("sync", "blobs reused=${reused.size} downloaded=${toRead.size}")
        return downloaded + reused
    }

    private fun readAll(
        token: String,
        files: Map<String, Pair<String, String>>,
        onProgress: ProgressCallback?
    ): List<Note>? {
        // One request per note is unavoidable with per-file storage. The lane
        // count is tunable from the remote config (`syncFetchLanes`).
        val pool = Executors.newFixedThreadPool(
            RemoteConfig.numberInt("syncFetchLanes", 1, 32, 12)
        )
        return try {
            val tasks = files.map { (path, pair) ->
                val (repo, sha) = pair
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
            var done = 0
            onProgress?.invoke(done, tasks.size)
            pool.invokeAll(tasks).forEach { f ->
                val n = runCatching { f.get() }.getOrNull()
                if (n == null) failed = true else notes += n
                done++
                onProgress?.invoke(done, tasks.size)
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
        treeCacheByRepo[repo]?.let { (sha, files) -> if (sha == treeSha) return files }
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
        if (files.isNotEmpty()) treeCacheByRepo[repo] = treeSha to files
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
        metaByRepo[repo]?.let { cached ->
            if (System.currentTimeMillis() - cached.at < META_TTL_MS) return cached
        }
        val (code, body) = request("GET", "$API/repos/$repo", token, null)
        if (code != 200) {
            metaByRepo.remove(repo)
            return null
        }
        val branch = runCatching { JSONObject(body).optString("default_branch") }
            .getOrNull()?.takeIf { it.isNotBlank() } ?: "main"
        // One call for both the head and its tree: GET /commits/{branch}
        // carries commit.sha and commit.tree.sha.
        val head = branchHead(token, repo, branch)
        val fresh = Meta(repo, branch, head?.first, head?.second, System.currentTimeMillis())
        metaByRepo[repo] = fresh
        return fresh
    }

    /**
     * Per-uuid last-writer-wins. Remote items missing locally come back in
     * `toLocal` (id = 0, so the caller inserts them); remote items that are
     * newer than the local copy come back with the local id so the caller
     * updates in place instead of creating a duplicate.
     *
     * A second pass matches by a content fingerprint: notes imported before the
     * stable-UUID change carry a random uuid, so the same guide chapter or RSS
     * article can live under two different uuids in the shared mirror. Titles
     * and normalized bodies must agree before the copies are folded together;
     * a same-titled note with a genuinely different body is left alone.
     */
    fun merge(local: List<Note>, remote: List<Note>): Merge {
        val remoteUuids = remote.map { it.uuid }.toSet()
        val localByUuid = local.associateBy { it.uuid }.toMutableMap()
        val toLocal = mutableListOf<Note>()
        val conflicts = mutableListOf<Note>()
        for (r in remote) {
            val l = localByUuid[r.uuid]
            val remoteTomb = r.deletedAt
            if (remoteTomb != null) {
                // Remote carries a deletion marker (tombstone).
                if (l == null) {
                    // No local copy: nothing to mark here; do not materialize an
                    // empty trash row from the marker alone.
                    continue
                }
                if (l.deletedAt == null) {
                    // Local still active. The tombstone wins only when it is not
                    // older than the local last edit; an edit after the drop
                    // revives the note instead of being buried.
                    if (remoteTomb >= l.updatedAt) {
                        val marked = l.copy(deletedAt = remoteTomb, conflict = false, conflictOf = "")
                        localByUuid[r.uuid] = marked
                        toLocal += marked
                    } else {
                        localByUuid[r.uuid] = l
                        toLocal += l
                    }
                } else {
                    // Both sides are tombstones: keep the newer deletion marker.
                    val winner = if ((l.deletedAt ?: 0L) >= remoteTomb) l else r.copy(id = l.id)
                    localByUuid[r.uuid] = winner
                    toLocal += winner
                }
                continue
            }
            if (l == null) {
                localByUuid[r.uuid] = r
                toLocal += r
            } else if (isConflict(l, r)) {
                // Diagnosis only: record whether each side still carries the
                // import header and whether the local body is a truncated subset
                // of the remote one, so a misjudged conflict can be read off.
                val lh = isImportedNote(l)
                val rh = isImportedNote(r)
                val lb = normBody(l.content)
                val rb = normBody(r.content)
                DebugLog.event(
                    "sync",
                    "conflict-judge uuid=${l.uuid.take(8)} " +
                        "lHead=$lh rHead=$rh lTitle=${l.title.length} rTitle=${r.title.length} " +
                        "lBody=${l.content.length} rBody=${r.content.length} " +
                        "lFirst=${l.content.lineSequence().firstOrNull().orEmpty().take(24)} " +
                        "rFirst=${r.content.lineSequence().firstOrNull().orEmpty().take(24)} " +
                        "lInR=${rb.contains(lb)} rInL=${lb.contains(rb)}"
                )
                // Both sides hold a non-empty genuinely different copy. Rather
                // than last-writer-wins overwriting one side silently, keep
                // the newer copy as the winner and retain the losing version
                // as a local-only conflict copy. The user reviews both, then
                // drops the copy; the winner still rides the normal sync lane.
                val winner: Note
                val loser: Note
                if (r.updatedAt > l.updatedAt || l.content.isBlank()) {
                    winner = r
                    loser = l
                } else {
                    winner = l
                    loser = r
                }
                val winnerRow = winner.copy(
                    id = l.id,
                    conflict = true,
                    conflictOf = ""
                )
                localByUuid[r.uuid] = winnerRow
                toLocal += winnerRow
                val copyUuid = StableIds.uuid("conflict:" + loser.uuid)
                conflicts += loser.copy(
                    id = 0,
                    uuid = copyUuid,
                    title = conflictCopyTitle(loser.title),
                    conflict = true,
                    conflictOf = winner.uuid
                )
            } else {
                val lb = normBody(l.content)
                val rb = normBody(r.content)
                val subset = isSubsetPair(lb, rb)
                val remoteWins = when {
                    l.content.isBlank() -> r.content.isNotBlank()
                    subset -> rb.length > lb.length
                    else -> r.updatedAt > l.updatedAt
                }
                if (remoteWins) {
                    // A local empty shell (body blank) must not mask a remote note
                    // that still has content: treat the remote body as the winner
                    // and restore it, even when the local row was stamped later.
                    localByUuid[r.uuid] = r
                    toLocal += r.copy(id = l.id)
                }
            }
        }

        val merged = localByUuid.values.toMutableList()
        val drop = mutableListOf<Note>()

        // Same fingerprint = same article, regardless of uuid. Conflict copies
        // are retained losing versions and must not be folded into the winner.
        val byFp = mutableMapOf<String, MutableList<Note>>()
        for (n in merged) {
            val fp = fingerprint(n)
            if (fp.isBlank() || isConflictCopy(n)) continue
            byFp.getOrPut(fp) { mutableListOf() }.add(n)
        }
        for (group in byFp.values) {
            if (group.size < 2) continue
            val keep = pickKeep(group)
            for (n in group) {
                if (n.uuid != keep.uuid && !keptWithoutRemoteBackup(n, keep, remoteUuids)) {
                    merged.remove(n)
                    drop += n
                }
            }
        }

        // Subset shells: a short guide stub whose body is fully contained in the
        // longer same-titled article is an outdated copy, not a separate note.
        val byTitle = merged.filterNot { isConflictCopy(it) }.groupBy { normTitle(it.title) }
        for (group in byTitle.values) {
            if (group.size < 2) continue
            val longest = group.maxByOrNull { normBody(it.content).length } ?: continue
            val lb = normBody(longest.content)
            if (lb.isBlank()) continue
            for (n in group) {
                if (n.uuid == longest.uuid) continue
                val nb = normBody(n.content)
                if (nb.isNotBlank() && nb.length < lb.length && lb.contains(nb) &&
                    !keptWithoutRemoteBackup(n, longest, remoteUuids)
                ) {
                    merged.remove(n)
                    drop += n
                }
            }
        }
        return Merge(merged, toLocal, drop, conflicts)
    }

    /**
     * A true two-device conflict: both sides hold a non-empty copy whose
     * title and normalized body genuinely differ. Identical copies, a local
     * empty shell, or a remote-only import are not conflicts and follow the
     * ordinary LWW / import path.
     *
     * A same-source refresh is also not a conflict: when both sides still
     * carry the import header, one device holds an earlier pull and the other a
     * later pull of the same RSS/guide article. Last-writer-wins covers it, so
     * no losing copy is retained. If either side lost the header the user
     * edited that copy by hand, and the real difference still counts as a
     * two-device conflict.
     *
     * A subset body is also not a conflict: with the same title, if one body
     * fully contains the other non-empty copy, it is an earlier/truncated
     * pull of the same article rather than a divergent edit; LWW keeps the
     * longer copy.
     */
    private fun isConflict(l: Note, r: Note): Boolean {
        if (l.content.isBlank() || r.content.isBlank()) return false
        if (isImportedNote(l) && isImportedNote(r)) return false
        if (normTitle(l.title) != normTitle(r.title)) return true
        val lb = normBody(l.content)
        val rb = normBody(r.content)
        if (lb == rb) return false
        if (isSubsetPair(lb, rb)) return false
        return true
    }

    /**
     * True when both normalized bodies are non-empty and one fully contains the
     * other: an earlier/truncated pull of the same article, not a divergent edit.
     */
    private fun isSubsetPair(lb: String, rb: String): Boolean =
        lb.isNotEmpty() && rb.isNotEmpty() && (lb.contains(rb) || rb.contains(lb))

    /**
     * A note still in its freshly imported shape: the body starts with the
     * `Source: ` header written by [FeedImport.articleBody]. A hand-edit usually
     * removes that header, the same signal the RSS backfill path uses to leave
     * a user-edited note alone.
     */
    internal fun isImportedNote(n: Note): Boolean = n.content.startsWith("Source: ")

    /** Suffix kept on the retained losing copy so it is recognizable in the list. */
    private fun conflictCopyTitle(title: String): String {
        val suffix = "（冲突副本）"
        val clean = title.removeSuffix(suffix)
        return if (clean.isBlank()) suffix else "$clean$suffix"
    }

    /** True for the retained losing copy (linked back to the winner). */
    private fun isConflictCopy(n: Note): Boolean = n.conflict && n.conflictOf.isNotBlank()

    /**
     * A local-held note that only folds into a locally kept copy is the sole
     * surviving copy on this device: the remote mirror holds no backup of the
     * article at all. Dropping it would soft-delete the note again even after
     * the user restored it from trash, so keep it. Folding still proceeds
     * when the surviving copy lives on the remote (its backup guarantees no
     * content is lost).
     */
    private fun keptWithoutRemoteBackup(n: Note, keep: Note, remoteUuids: Set<String>): Boolean =
        n.id != 0 && keep.uuid !in remoteUuids

    private fun pickKeep(group: List<Note>): Note = group.maxWith(
        compareBy({ normBody(it.content).length }, { it.updatedAt })
    )

    private fun normTitle(t: String): String =
        t.trim().replace(Regex("\\s+"), " ").lowercase()

    /** Image marks carry a per-import random local filename; strip it so two
     *  imports of the same article compare equal. */
    private fun normBody(b: String): String =
        b.replace(Regex("\\[img:[^\\]]+\\]"), "[img]")
            .replace(Regex("\\s+"), "")
            .lowercase()

    private fun fingerprint(n: Note): String =
        normTitle(n.title) + " " + normBody(n.content)

    // ---- file format -------------------------------------------------------

    /** All note repositories reachable for this account: main, rolled archive
     *  repos, the legacy single archive, and older per-year repos (read-only
     *  migration). */
    private fun listNoteRepos(token: String, login: String): List<String> {
        val out = LinkedHashSet<String>()
        out += REPO_NAME
        val (code, body) = request(
            "GET", "$API/user/repos?per_page=100&type=private&sort=full_name", token, null
        )
        if (code == 200) runCatching {
            val arr = JSONArray(body)
            for (i in 0 until arr.length()) {
                val name = arr.optJSONObject(i)?.optString("name") ?: continue
                if (name == REPO_ARCHIVE || name.startsWith(ARCHIVE_PREFIX)) out += name
            }
        }
        return out.toList()
    }

    /** `<title>-<uuid8>.md`: readable in the repository listing, still unique. */
    fun pathFor(n: Note): String = "$DIR/${slug(n.title, n.uuid)}.md"

    /**
     * Paths among [files] that carry a tombstone (a soft-deleted note kept on
     * the mirror as a deletion marker). A tombstone keeps its uuid stem but
     * its file slug may lag the current title, so match on the stem rather
     * than the rendered path.
     */
    fun tombstonePaths(files: Map<String, String>, notes: List<Note>): Set<String> {
        val stems = notes.asSequence()
            .filter { it.deletedAt != null }
            .map { it.uuid.replace("-", "").take(8) }
            .toSet()
        if (stems.isEmpty()) return emptySet()
        return files.keys.filter { SyncIndex.uuidOf(it) in stems }.toSet()
    }

    /** Content hash of the payload this note would upload. Callers compare it
     *  with the sha recorded in [SyncIndex] to spot notes edited after a sync.
     *  Only meaningful when E2EE is off: encrypted payloads carry random IVs,
     *  so their ciphertext can never be reproduced locally. */
    fun localSha(n: Note): String = blobSha(render(n))

    /** Path -> blob sha for every note file in both remote trees. */
    fun remoteFiles(token: String, login: String): Map<String, String>? {
        val out = LinkedHashMap<String, String>()
        var any = false
        for (r in listNoteRepos(token, login)) {
            val repo = "$login/$r"
            val m = metaFor(token, repo) ?: continue
            any = true
            val tree = m.tree ?: continue
            treeFiles(token, repo, tree).forEach { (p, sha) ->
                if (p.startsWith("$DIR/") && p.endsWith(".md")) out[p] = sha
            }
        }
        return if (any) out else null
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
        for (r in listNoteRepos(token, login)) {
            val repo = "$login/$r"
            val branch = metaFor(token, repo)?.branch ?: continue
            // Each segment is encoded on its own so the slashes stay intact;
            // note names carry spaces, emoji and quotes that break a raw URL.
            val encoded = path.split("/").joinToString("/") { seg ->
                java.net.URLEncoder.encode(seg, "UTF-8").replace("+", "%20")
            }
            val (code, text) = requestRaw("$API/repos/$repo/contents/$encoded?ref=$branch", token)
            if (code != 200 || text.isBlank()) continue
            val note = runCatching { parseFile(text) }.getOrNull() ?: continue
            return Download(note, 200)
        }
        DebugLog.log("dl", "path ($path) -> not found")
        return Download(null, 0)
    }

    fun downloadOne(token: String, login: String, path: String, sha: String): Download {
        for (r in listNoteRepos(token, login)) {
            val note = blobNote(token, "$login/$r", sha) ?: continue
            return Download(note, 200)
        }
        DebugLog.log("dl", "blob ${sha.take(7)} ($path) -> not found")
        return Download(null, 0)
    }

    /** Parse one git blob from [repo]; null when it is absent or unusable. */
    private fun blobNote(token: String, repo: String, sha: String): Note? {
        val (code, body) = request("GET", "$API/repos/$repo/git/blobs/$sha", token, null)
        if (code != 200) return null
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
        return text?.let { runCatching { parseFile(it) }.getOrNull() }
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
        head.append("conflict: ").append(n.conflict).append('\n')
        if (n.conflictOf.isNotBlank()) head.append("conflictOf: ").append(n.conflictOf).append('\n')
        if (n.deletedAt != null) head.append("deletedAt: ").append(n.deletedAt).append('\n')
        if (n.reminderAt != null) head.append("reminderAt: ").append(n.reminderAt).append('\n')
        head.append("---\n\n")
        // A tombstone (soft-deleted note synced as a marker) carries only the
        // deletion timestamp; the body is not mirrored back up, so a deleted
        // note's text never rides the mirror to another device.
        val body = if (n.deletedAt != null) "" else n.content
        return head.toString() + body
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
        var conflict = false
        var conflictOf = ""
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
                "conflict" -> conflict = value.toBoolean()
                "conflictOf" -> conflictOf = value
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
            conflict = conflict,
            conflictOf = conflictOf,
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
