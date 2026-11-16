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

    suspend fun run(context: Context, session: GitHubAuth.Session, strings: Strings): Outcome =
        withContext(Dispatchers.IO) {
            // E2EE: the mirror is plain text, so it can only be built while the
            // data key is in memory.
            if (E2eeManager.isEnabled(context) && !E2eeManager.isUnlocked()) {
                return@withContext Outcome(false, strings.notesSyncHint)
            }
            val repo = GitHubNotes.ensureRepo(session.token, session.login)
            if (!repo.ok) return@withContext Outcome(false, repo.message, 0, repo.httpCode)

            val dao = AppDatabase.getDatabase(context).noteDao()
            val local = dao.getAllNotesRaw().map {
                it.copy(
                    title = E2eeManager.decryptText(it.title),
                    content = E2eeManager.decryptText(it.content)
                )
            }
            val remote = GitHubNotes.fetch(session.token, session.login) ?: emptyList()
            val merged = GitHubNotes.merge(local, remote)
            val encryptOn = E2eeManager.isEnabled(context)
            for (n in merged.toLocal) {
                val stored = if (encryptOn) n.copy(
                    title = E2eeManager.encryptText(n.title),
                    content = E2eeManager.encryptText(n.content)
                ) else n
                if (stored.id == 0) dao.insertNote(stored) else dao.updateNote(stored)
            }
            val pushed = GitHubNotes.push(session.token, session.login, merged.upload)
            if (!pushed.ok) {
                return@withContext Outcome(false, pushed.message, merged.toLocal.size, pushed.httpCode)
            }
            Outcome(
                true,
                strings.notesSyncDone(merged.upload.size, merged.toLocal.size),
                merged.toLocal.size
            )
        }

    /**
     * Run once; on 401 spend the refresh token and try again, so an expiring
     * token renews itself instead of kicking the user back to the sign-in row.
     * Returns the outcome plus the session that should now be shown.
     */
    suspend fun runWithRenewal(
        context: Context,
        session: GitHubAuth.Session,
        strings: Strings
    ): Pair<Outcome, GitHubAuth.Session> {
        val first = run(context, session, strings)
        if (!first.authExpired) return first to session
        val renewed = GitHubAuth.refreshSession(context, session) ?: return first to session
        return run(context, renewed, strings) to renewed
    }
}
