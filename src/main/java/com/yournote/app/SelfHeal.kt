package com.yournote.app

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * One-time local data self-healing: repairs rows left in a stale state by an
 * earlier build or an interrupted sync. Each repair rule is versioned; once a
 * rule has run against this install its version is recorded in SharedPreferences
 * and it is not scanned again on every cold start.
 *
 * The sync path keeps a lightweight fallback for winners whose losing copy was
 * dropped on another device after this install's last heal — that state can
 * only appear once a sync sees the fresher mirror, so it cannot be covered by
 * the startup pass alone.
 */
object SelfHeal {
    /** Bump when a new stale-state repair rule is added or an existing rule
     *  changes; the next cold start runs it once against the local database. */
    private const val HEAL_VERSION = 1

    private const val PREFS = "yournote_settings"
    private const val KEY = "self_heal_version"

    /**
     * Winners whose losing copy is already gone. A winner keeps [Note.conflict]
     * while its review copy still exists; once every active (non-trashed) copy
     * linked by [Note.conflictOf] is gone, the winner's marker must reset,
     * otherwise it rides the mirror back to the remote and the red badge
     * sticks forever. Returns the winners that need resetting.
     */
    internal fun findStaleWinners(local: List<Note>): List<Note> {
        val activeCopyWinners = local
            .filter { it.conflict && it.conflictOf.isNotBlank() && it.deletedAt == null }
            .map { it.conflictOf }
            .toSet()
        return local.filter {
            it.conflict && it.conflictOf.isBlank() && it.uuid !in activeCopyWinners
        }
    }

    /**
     * Run every repair rule that has not run against this install yet.
     * Returns the number of winners resolved. No-op while E2EE is locked, and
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
            val stale = findStaleWinners(local)
            for (n in stale) {
                val fixed = n.copy(conflict = false, conflictOf = "")
                val stored = if (encryptOn) fixed.copy(
                    title = E2eeManager.encryptText(fixed.title),
                    content = E2eeManager.encryptText(fixed.content)
                ) else fixed
                dao.updateNote(stored)
            }
            prefs.edit().putInt(KEY, HEAL_VERSION).apply()
            if (stale.isNotEmpty()) {
                DebugLog.event("self-heal", "stale conflict winners resolved=${stale.size}")
            }
            stale.size
        }
}
