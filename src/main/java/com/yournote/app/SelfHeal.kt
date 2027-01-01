package com.yournote.app

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * One-time local data self-healing: repairs rows left in a stale state by an
 * earlier build or an interrupted sync. Each repair rule is versioned; once a
 * rule has run against this install its version is recorded in SharedPreferences
 * and it is not scanned again on every cold start.
 */
object SelfHeal {
    /** Bump when a new stale-state repair rule is added or an existing rule
     *  changes; the next cold start runs it once against the local database. */
    private const val HEAL_VERSION = 2

    private const val PREFS = "yournote_settings"
    private const val KEY = "self_heal_version"

    /**
     * Legacy losing copies left over from the removed two-version conflict
     * feature: local-only copies linked back to their winner via [Note.conflictOf].
     * They are cleaned up once on upgrade; the feature no longer produces them.
     */
    internal fun legacyLosers(local: List<Note>): List<Note> =
        local.filter { it.conflict && it.conflictOf.isNotBlank() }

    /**
     * Legacy winners that still carry the conflict marker after the losing
     * copies are gone. The marker must reset, otherwise it rides the mirror
     * back to the remote and the red badge sticks forever.
     */
    internal fun staleWinners(local: List<Note>): List<Note> =
        local.filter { it.conflict && it.conflictOf.isBlank() }

    /**
     * Run every repair rule that has not run against this install yet.
     * Returns the number of repaired rows. No-op while E2EE is locked, and
     * the heal version is not recorded, so it retries on a later unlocked start.
     */
    suspend fun runIfNeeded(context: Context, dao: NoteDao, encryptOn: Boolean): Int =
        withContext(Dispatchers.IO) {
            if (encryptOn && !E2eeManager.isUnlocked()) return@withContext 0
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            if (prefs.getInt(KEY, 0) >= HEAL_VERSION) return@withContext 0

            val local = dao.getAllNotesRaw().map {
                it.copy(
                    title = E2eeManager.decryptText(it.title),
                    content = E2eeManager.decryptText(it.content)
                )
            }
            val now = System.currentTimeMillis()
            var repaired = 0

            // Legacy losing copies: soft-delete the ones still active; copies
            // already in the trash are left for the user to purge.
            for (n in legacyLosers(local)) {
                if (n.deletedAt == null) {
                    dao.softDeleteNote(n.id, now)
                    repaired++
                }
            }
            // Legacy winners: drop the stale conflict marker.
            for (n in staleWinners(local)) {
                val fixed = n.copy(conflict = false, conflictOf = "")
                val stored = if (encryptOn) fixed.copy(
                    title = E2eeManager.encryptText(fixed.title),
                    content = E2eeManager.encryptText(fixed.content)
                ) else fixed
                dao.updateNote(stored)
                repaired++
            }

            prefs.edit().putInt(KEY, HEAL_VERSION).apply()
            if (repaired > 0) {
                DebugLog.event("self-heal", "legacy conflict rows cleared=$repaired")
            }
            repaired
        }
}
