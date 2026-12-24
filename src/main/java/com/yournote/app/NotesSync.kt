package com.yournote.app

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * One manual two-way sync, shared by the Settings row and the home pull-to-refresh.
 *
 * Pull first so notes written on another device land locally before the union
 * goes back up; merge is per-uuid last-writer-wins inside [GitHubNotes.merge].
 */
object NotesSync {

    /** Visible stage of a two-way sync, so the UI can show where it is stuck. */
    enum class Stage { CHECK_REPO, PULL, MERGE, PUSH, DONE }

    /** Snapshot handed to the UI mid-sync. [done]/[total] are per stage;
     *  total 0 means the count is not known yet. */
    data class SyncProgress(val stage: Stage, val done: Int, val total: Int)

    class Outcome(
        val ok: Boolean,
        val message: String,
        val count: Int = 0,
        val httpCode: Int = 0
    ) {
        /**
         * Only 401 proves the stored token is dead. GitHub also answers 403 for
         * missing scope, rate limits and SAML-protected orgs, so treating 403
         * as "signed out" would drop a perfectly valid login.
         */
        val authExpired: Boolean get() = httpCode == 401
    }

    suspend fun run(
        context: Context,
        session: GitHubAuth.Session,
        strings: Strings,
        onProgress: (SyncProgress) -> Unit = {}
    ): Outcome =
        withContext(Dispatchers.IO) {
            // E2EE: the mirror is plain text, so it can only be built while the
            // data key is in memory.
            if (E2eeManager.isEnabled(context) && !E2eeManager.isUnlocked()) {
                DebugLog.event("sync", "blocked: e2ee locked")
                return@withContext Outcome(false, strings.notesSyncHint)
            }
            val started = System.currentTimeMillis()
            DebugLog.event("sync", "start")
            onProgress(SyncProgress(Stage.CHECK_REPO, 0, 0))
            val repo = GitHubNotes.ensureRepo(session.token, session.login)
            DebugLog.event("sync", "stage=repo ms=${System.currentTimeMillis() - started} ok=${repo.ok}")
            if (!repo.ok) {
                DebugLog.event("sync", "ensureRepo failed code=${repo.httpCode} msg=${repo.message}")
                val msg = if (repo.httpCode <= 0) strings.notesSyncNetwork else repo.message
                return@withContext Outcome(false, msg, 0, repo.httpCode)
            }

            // A permanent delete that could not reach the repository is parked
            // in PendingCloudDeletes; this is the retry point, now that the
            // session is known to work.
            val pending = PendingCloudDeletes.load(context)
            if (pending.isNotEmpty()) {
                val flushed = runCatching {
                    GitHubNotes.deleteRemote(session.token, session.login, pending.toList())
                }.getOrElse { false }
                if (flushed) {
                    PendingCloudDeletes.clear(context)
                    SyncIndex.removePaths(context, pending)
                    DebugLog.event("sync", "pending deletes flushed=${pending.size}")
                } else {
                    DebugLog.event("sync", "pending deletes still queued=${pending.size}")
                }
            }

            val dao = AppDatabase.getDatabase(context).noteDao()
            var local = dao.getAllNotesRaw().map {
                it.copy(
                    title = E2eeManager.decryptText(it.title),
                    content = E2eeManager.decryptText(it.content)
                )
            }
            // A failed fetch must not look like "the repository is empty":
            // merging against an empty remote would push this device's notes
            // over a perfectly good repository and report success.
            // Encrypted payloads carry random IVs, so their ciphertext can
            // never match the local rendering; only a plaintext mirror may
            // skip unchanged blobs.
            val encryptOn = E2eeManager.isEnabled(context)
            // Versioned one-time repair: runs stale-state rules once per install
            // (or once more when HEAL_VERSION is bumped), then records the
            // version. The sync fallback below still covers a losing copy that
            // another device dropped after this install's last heal.
            SelfHeal.runIfNeeded(context, dao, encryptOn)
            local = resolveStaleConflicts(dao, local, encryptOn)
            onProgress(SyncProgress(Stage.PULL, 0, 0))
            val fetched = GitHubNotes.fetch(
                session.token,
                session.login,
                if (encryptOn) emptyList() else local
            ) { done, total ->
                onProgress(SyncProgress(Stage.PULL, done, total))
            }
            if (fetched == null) {
                // -1: the tree lookup never came back, which is a connection
                // problem here, not the plain-text disclosure the old code
                // answered with.
                DebugLog.event("sync", "fetch failed (no tree)")
                return@withContext Outcome(false, strings.notesSyncNetwork, 0, -1)
            }
            DebugLog.event(
                "sync",
                "stage=fetch ms=${System.currentTimeMillis() - started} " +
                    "remote=${fetched.size} local=${local.size}"
            )
            val merged = GitHubNotes.merge(local, fetched)
            onProgress(SyncProgress(Stage.MERGE, 0, merged.toLocal.size))
            var storedDone = 0
            for (n in merged.toLocal) {
                val stored = if (encryptOn) n.copy(
                    title = E2eeManager.encryptText(n.title),
                    content = E2eeManager.encryptText(n.content)
                ) else n
                if (stored.id == 0) dao.insertNote(stored) else dao.updateNote(stored)
                storedDone++
                onProgress(SyncProgress(Stage.MERGE, storedDone, merged.toLocal.size))
            }
            // Retained losing copies of two-device conflicts are stored locally
            // only; the push lane filters them out so they never ride the mirror
            // back down. They stay visible in the list until the user drops the
            // copy after reviewing the winner.
            for (copy in merged.conflicts) {
                val stored = if (encryptOn) copy.copy(
                    title = E2eeManager.encryptText(copy.title),
                    content = E2eeManager.encryptText(copy.content)
                ) else copy
                runCatching { dao.insertNote(stored) }.onFailure {
                    DebugLog.log("sync", "conflict copy store failed: ${it.javaClass.simpleName}")
                }
            }
            if (merged.conflicts.isNotEmpty()) {
                DebugLog.event("sync", "conflict copies retained=${merged.conflicts.size}")
            }
            diagnoseLocalOnly(local, fetched, merged.conflicts)
            // Fold away duplicate copies this device already holds: the kept row
            // survives, the older random-uuid copy goes to the trash instead of
            // being pushed back to the mirror.
            val dropped = merged.drop.count { it.id != 0 }
            for (n in merged.drop) {
                if (n.id != 0) dao.softDeleteNote(n.id, System.currentTimeMillis())
            }
            if (dropped > 0) DebugLog.event("sync", "dedup dropped=$dropped")
            // Only report the push stage when there is actually a file to upload.
            // push itself reports per-file progress; an unchanged mirror has no
            // batch, so advertising an "uploading" stage would be a false signal.
            val pushed = GitHubNotes.push(session.token, session.login, merged.upload) { done, total ->
                onProgress(SyncProgress(Stage.PUSH, done, total))
            }
            DebugLog.event(
                "sync",
                "stage=push ms=${System.currentTimeMillis() - started} " +
                    "up=${merged.upload.size} ok=${pushed.ok}"
            )
            if (!pushed.ok) {
                DebugLog.event(
                    "sync",
                    "push failed code=${pushed.httpCode} up=${merged.upload.size} msg=${pushed.message}"
                )
                val msg = if (pushed.httpCode <= 0) strings.notesSyncNetwork else pushed.message
                return@withContext Outcome(false, msg, merged.toLocal.size, pushed.httpCode)
            }
            // Refresh the local mirror of the remote file list so the note list
            // can mark local-only and remote-only notes without a network call.
            // push already knows the resulting file list; asking GitHub for the
            // tree again would be one more round-trip for data in hand.
            val files = pushed.files ?: GitHubNotes.remoteFiles(session.token, session.login)
            if (files == null) {
                DebugLog.event("sync", "remoteFiles failed; index left as it was")
            } else {
                SyncIndex.save(context, files)
                val tombstones = GitHubNotes.tombstonePaths(
                    files, fetched + merged.toLocal + local
                )
                SyncIndex.saveTombstones(context, tombstones)
                DebugLog.event("sync", "index updated files=${files.size} tombstones=${tombstones.size}")
            }
            DebugLog.event(
                "sync",
                "done up=${merged.upload.size} down=${merged.toLocal.size} " +
                    "remote=${fetched.size} ms=${System.currentTimeMillis() - started}"
            )
            onProgress(SyncProgress(Stage.DONE, 0, 0))
            val doneMessage = strings.notesSyncDone(pushed.changed, merged.toLocal.size) +
                if (merged.conflicts.isEmpty()) "" else " · " + strings.notesConflictCopies(merged.conflicts.size)
            Outcome(
                true,
                doneMessage,
                merged.toLocal.size
            )
        }

    /**
     * Run once; on 401 spend the refresh token and try again, so an expiring
     * token renews itself instead of kicking the user back to the sign-in row.
     * Returns the outcome plus the session that should now be shown.
     */
    /** Pull one remote-only note into the database. Returns the stored note. */
    suspend fun downloadOne(
        context: Context,
        session: GitHubAuth.Session,
        path: String,
        sha: String
    ): GitHubNotes.Download = withContext(Dispatchers.IO) {
        // No unlock requirement and no re-encryption here. An encrypted mirror
        // stores ciphertext, and the local database stores ciphertext too, so
        // the downloaded file is written as it is. Encrypting it again — which
        // this used to do — wrapped it twice and left the note unreadable even
        // though the download had succeeded.
        var result = GitHubNotes.downloadOne(session.token, session.login, path, sha)
        if (!result.ok && result.code == 404 && sha.isNotBlank()) {
            // A stale index points at a blob that no longer exists; the path
            // itself usually still resolves, so retry through it.
            DebugLog.log("dl", "blob gone, retry by path ($path)")
            result = GitHubNotes.downloadByPath(session.token, session.login, path)
        }
        val note = result.note ?: return@withContext result
        // A tombstone marks a deletion; it is applied through the merge ruling,
        // not materialized here as a local note. Drop it from the index so it
        // does not keep showing up as a downloadable row.
        if (note.deletedAt != null) {
            SyncIndex.save(context, SyncIndex.load(context) - path)
            DebugLog.log("dl", "skip tombstone $path")
            return@withContext GitHubNotes.Download(null, 204)
        }
        val dao = AppDatabase.getDatabase(context).noteDao()
        runCatching { dao.insertNote(note) }.onFailure {
            DebugLog.log("dl", "store failed $path: ${it.javaClass.simpleName}")
            return@withContext GitHubNotes.Download(null, 0)
        }
        SyncIndex.save(
            context,
            SyncIndex.load(context) - path
        )
        DebugLog.log("dl", "stored $path")
        result
    }

    suspend fun runWithRenewal(
        context: Context,
        session: GitHubAuth.Session,
        strings: Strings,
        onProgress: (SyncProgress) -> Unit = {}
    ): Pair<Outcome, GitHubAuth.Session> {
        val first = run(context, session, strings, onProgress)
        if (!first.authExpired) return first to session
        val renewed = GitHubAuth.refreshSession(context, session) ?: return first to session
        return run(context, renewed, strings, onProgress) to renewed
    }

    /**
     * Clear stale conflict winners. A winner keeps [Note.conflict] = true only
     * while its losing copy is still under review; once every active copy is
     * gone (dropped or purged), the marker must reset, otherwise it rides the
     * mirror back to the remote and the red conflict badge sticks forever.
     * Trashed copies do not count: a copy already in the trash has been set
     * aside. Returns the local list with resolved winners replaced.
     *
     * This is the sync-time fallback: the startup pass in [SelfHeal] covers a
     * one-shot cleanup of rows left behind by an earlier build, while here a
     * winner whose copy was dropped on another device can only be detected once
     * this sync sees the fresher local state. The stale-winner rule itself lives
     * in [SelfHeal.findStaleWinners] so both paths cannot drift apart.
     */
    private suspend fun resolveStaleConflicts(
        dao: NoteDao,
        local: List<Note>,
        encryptOn: Boolean
    ): List<Note> {
        val stale = SelfHeal.findStaleWinners(local)
        var resolved = 0
        val out = local.map { n ->
            if (n in stale) {
                val fixed = n.copy(conflict = false, conflictOf = "")
                val stored = if (encryptOn) fixed.copy(
                    title = E2eeManager.encryptText(fixed.title),
                    content = E2eeManager.encryptText(fixed.content)
                ) else fixed
                dao.updateNote(stored)
                resolved++
                fixed
            } else n
        }
        if (resolved > 0) DebugLog.event("sync", "stale conflict winners resolved=$resolved")
        return out
    }

    /**
     * Diagnostic snapshot of rows that do not line up with the mirror. Writes
     * only the 8-char uuid stem, boolean flags and lengths — never the title,
     * body or token, so the log stays shareable without leaking note content.
     */
    private fun diagnoseLocalOnly(
        local: List<Note>,
        remote: List<Note>,
        conflicts: List<Note>
    ) {
        runCatching {
            val remoteByUuid = remote.associateBy { it.uuid }
            val localOnly = local.filter { it.uuid !in remoteByUuid.keys }
            val copies = localOnly.filter { it.conflict && it.conflictOf.isNotBlank() }
            val trashed = localOnly.filter { it.deletedAt != null }
            val hidden = localOnly.filter { it.hidden }
            DebugLog.event(
                "sync",
                "local-only=${localOnly.size} copies=${copies.size} " +
                    "trashed=${trashed.size} hidden=${hidden.size}"
            )
            for (n in localOnly) {
                DebugLog.event(
                    "sync",
                    "local-only uuid=${n.uuid.take(8)} conflict=${n.conflict} " +
                        "conflictOf=${n.conflictOf.takeIf { c -> c.isNotBlank() }?.take(8) ?: "-"} " +
                        "trashed=${n.deletedAt != null} hidden=${n.hidden} " +
                        "titleLen=${n.title.length} bodyLen=${n.content.length}"
                )
            }
            // Flag drift: same uuid but the conflict marker disagrees across sides.
            for (l in local) {
                val r = remoteByUuid[l.uuid] ?: continue
                if (l.conflict != r.conflict) {
                    DebugLog.event(
                        "sync",
                        "conflict-flag uuid=${l.uuid.take(8)} local=${l.conflict} remote=${r.conflict}"
                    )
                }
            }
            for (c in conflicts) {
                DebugLog.event(
                    "sync",
                    "conflict-copy uuid=${c.uuid.take(8)} winner=${c.conflictOf.take(8)} " +
                        "titleLen=${c.title.length}"
                )
            }
        }
    }
}
