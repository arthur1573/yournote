package com.yournote.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Snapshot of what the connected repository currently holds.
 *
 * The list screen needs to answer two questions without touching the network:
 * "is this note uploaded?" and "is there a note on the remote that this device
 * never downloaded?". Both are answered by comparing the local note paths with
 * the paths recorded here, so the index is refreshed on every successful sync
 * (and cleared when the account goes away).
 *
 * Keys are repository paths (`notes/<slug>-<uuid8>.md`), values their blob sha.
 */
object SyncIndex {

    private const val PREF = "yournote_sync_index"
    private const val KEY_FILES = "files"
    private const val KEY_TOMBSTONES = "tombstones"

    fun load(context: Context): Map<String, String> {
        val raw = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .getString(KEY_FILES, null) ?: return emptyMap()
        return runCatching {
            val o = JSONObject(raw)
            val out = LinkedHashMap<String, String>()
            for (key in o.keys()) {
                val sha = o.optString(key)
                if (key.isNotBlank() && sha.isNotBlank()) out[key] = sha
            }
            out
        }.getOrElse { emptyMap() }
    }

    fun save(context: Context, files: Map<String, String>) {
        val o = JSONObject()
        for ((path, sha) in files) o.put(path, sha)
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit().putString(KEY_FILES, o.toString()).apply()
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().clear().apply()
    }

    /**
     * Repository paths that currently carry a tombstone (soft-deleted note
     * kept on the mirror as a deletion marker). They must not show up as
     * downloadable "remote-only" rows; the list screen filters them here
     * without another network request.
     */
    fun loadTombstones(context: Context): Set<String> {
        val raw = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .getString(KEY_TOMBSTONES, null) ?: return emptySet()
        return runCatching {
            val arr = JSONArray(raw)
            val out = LinkedHashSet<String>()
            for (i in 0 until arr.length()) {
                val p = arr.optString(i)
                if (p.isNotBlank()) out += p
            }
            out
        }.getOrElse { emptySet() }
    }

    fun saveTombstones(context: Context, paths: Set<String>) {
        val arr = JSONArray()
        for (p in paths) arr.put(p)
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit().putString(KEY_TOMBSTONES, arr.toString()).apply()
    }

    /** Drop paths from both the file index and the tombstone set. */
    fun removePaths(context: Context, paths: Set<String>) {
        if (paths.isEmpty()) return
        save(context, load(context) - paths)
        saveTombstones(context, loadTombstones(context) - paths)
    }

    /** The uuid stem encoded at the end of a repository path
     *  (`<slug>-<uuid8>.md`). A note keeps the same stem when its title — and
     *  therefore its slug — changes, so identity has to come from this tail
     *  rather than from the whole path; otherwise a renamed note shows up
     *  twice: once locally and once as "not downloaded". */
    fun uuidOf(path: String): String {
        val name = path.substringAfterLast('/').removeSuffix(".md")
        val tail = name.substringAfterLast('-', "")
        return if (tail.length == 8) tail else ""
    }

    /** Title shown on a "not downloaded" row, recovered from the file name. */
    fun titleOf(path: String): String {
        val name = path.substringAfterLast('/').removeSuffix(".md")
        val head = name.substringBeforeLast('-', name)
        return head.replace('-', ' ').ifBlank { name }
    }
}
