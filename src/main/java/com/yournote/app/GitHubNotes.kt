package com.yournote.app

import android.content.Context
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Mirrors the note database into a private repository owned by the signed-in
 * GitHub user: `<login>/yournote-notes`.
 *
 * Why a repository and not "our cloud": the account already exists, the data
 * stays under the user's own control, and a plain git repo is a readable,
 * forkable, downloadable backup rather than a black box. If YourNote
 * disappears tomorrow the notes are still there, in a format anyone can read.
 *
 * Layout is a single `notes.json` — one commit per sync, so the repository's
 * history doubles as an undo log.
 */
object GitHubNotes {
    const val REPO_NAME = "yournote-notes"
    private const val FILE = "notes.json"
    // Resolved per call so the Settings switch can move every request onto
    // the Pages relay without restarting anything.
    private val API: String get() = GhNet.apiBase()

    /** [httpCode] lets callers tell "not signed in any more" from a real failure. */
    data class Result(
        val ok: Boolean,
        val message: String,
        val repo: String? = null,
        val httpCode: Int = 0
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

    /** Upload the whole note set as one commit. Blocking; call from IO. */
    fun push(token: String, login: String, notes: List<Note>): Result {
        val repo = "$login/$REPO_NAME"
        // Follow the repository's own default branch instead of assuming
        // `main`: accounts created before GitHub switched still get `master`,
        // and committing to a branch that does not exist fails with 422.
        val branch = defaultBranch(token, repo)
        val path = "$API/repos/$repo/contents/$FILE"
        // Existing file -> its blob sha must be supplied, otherwise GitHub
        // rejects the update with 422.
        val (code, body) = request("GET", "$path?ref=$branch", token, null)
        val sha = if (code == 200) {
            runCatching { JSONObject(body).optString("sha") }.getOrNull()?.takeIf { it.isNotBlank() }
        } else null

        val payload = JSONObject()
            .put("message", "sync: ${notes.size} notes")
            .put("content", Base64.encodeToString(toJson(notes).toByteArray(Charsets.UTF_8), Base64.NO_WRAP))
            .put("branch", branch)
            .apply { if (sha != null) put("sha", sha) }
            .toString()

        val (put, text) = request("PUT", path, token, payload)
        return if (put == 200 || put == 201) Result(true, "pushed", repo, put)
        else Result(false, "push failed (HTTP $put) ${text.take(120)}", repo, put)
    }

    /** Fetch the remote note set, or null when the file does not exist yet. */
    fun fetch(token: String, login: String): List<Note>? {
        // No ?ref: the Contents API then resolves the repository's default
        // branch on its own, whatever it is called.
        val path = "$API/repos/$login/$REPO_NAME/contents/$FILE"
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
                val (bCode, bBody) = request("GET", "$API/repos/$login/$REPO_NAME/git/blobs/$sha", token, null)
                if (bCode != 200) error("blob read failed (HTTP $bCode)")
                raw = JSONObject(bBody).optString("content").replace("\n", "")
            }
            if (raw.isBlank()) error("empty content")
            val json = String(Base64.decode(raw, Base64.DEFAULT), Charsets.UTF_8)
            fromJson(json)
        }.getOrNull()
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
            } else if (r.updatedAt > l.updatedAt) {
                localByUuid[r.uuid] = r
                toLocal += r.copy(id = l.id)
            }
        }
        return Merge(localByUuid.values.toList(), toLocal)
    }

    // ---- serialization -----------------------------------------------------

    private fun toJson(notes: List<Note>): String {
        val arr = JSONArray()
        for (n in notes) {
            arr.put(JSONObject().apply {
                put("uuid", n.uuid)
                put("title", n.title)
                put("content", n.content)
                put("timestamp", n.timestamp)
                put("createdAt", n.createdAt)
                put("updatedAt", n.updatedAt)
                put("pinned", n.pinned)
                put("indents", n.indents)
                put("tags", n.tags)
                put("hidden", n.hidden)
                if (n.deletedAt != null) put("deletedAt", n.deletedAt) else put("deletedAt", JSONObject.NULL)
                if (n.reminderAt != null) put("reminderAt", n.reminderAt) else put("reminderAt", JSONObject.NULL)
            })
        }
        return JSONObject()
            .put("app", "yournote")
            .put("version", 1)
            .put("syncedAt", System.currentTimeMillis())
            .put("notes", arr)
            .toString(2)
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
            code to text
        } catch (e: Exception) {
            -1 to (e.message ?: "network error")
        }
    }
}
