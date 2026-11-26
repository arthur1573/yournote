package com.yournote.app

import android.content.Context

/**
 * Repository files this device deleted but could not remove from the mirror.
 *
 * Permanent delete has to take the cloud copy with it, or the file comes back
 * as a "not downloaded" row on the next sync and can be pulled in again —
 * which is exactly the "delete, delete again, it is still there" report. The
 * removal needs the network and a session, and neither is guaranteed at the
 * moment the user taps, so a failed attempt is parked here and flushed by
 * [NotesSync.run] the next time a sync does get through.
 */
object PendingCloudDeletes {

    private const val PREF = "yournote_pending_cloud_deletes"
    private const val KEY = "paths"

    fun load(context: Context): Set<String> =
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .getStringSet(KEY, emptySet())
            ?.filter { it.isNotBlank() }
            ?.toSet()
            ?: emptySet()

    fun add(context: Context, paths: Collection<String>) {
        if (paths.isEmpty()) return
        val merged = load(context) + paths
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit().putStringSet(KEY, merged).apply()
    }

    fun remove(context: Context, paths: Collection<String>) {
        if (paths.isEmpty()) return
        val left = load(context) - paths.toSet()
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit().putStringSet(KEY, left).apply()
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().clear().apply()
    }
}
