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
    )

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
            Outcome(true, "${merged.upload.size} / ${merged.toLocal.size}", merged.toLocal.size)
        }
}
