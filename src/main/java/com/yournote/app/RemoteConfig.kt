package com.yournote.app

import android.content.Context
import org.json.JSONObject

/**
 * Developer-pushed runtime configuration: feature flags and tunable numbers
 * fetched from the private mirror (`config/<login>.json`). Read-only — the
 * app never writes this file back, so it cannot be clobbered by the per-user
 * settings snapshot (`settings/<login>.json`).
 *
 * Resolution order: built-in default < last cached remote snapshot < live
 * remote snapshot (once [refresh] succeeds). Missing keys, a missing file,
 * or a network failure all fall back to the defaults, so an unreachable or
 * uninstalled remote changes nothing about the current behaviour.
 *
 * Remote JSON shape:
 * ```json
 * {
 *   "v": 1,
 *   "numbers": { "syncFetchLanes": 12, "feedTimeoutMs": 15000, "feedPerFetch": 10 },
 *   "flags": { "enableThing": true },
 *   "strings": { "label": "text" }
 * }
 * ```
 */
object RemoteConfig {
    private const val PREFS = "yournote_settings"
    private const val CACHE_KEY = "remote_config_cache"
    private const val CONFIG_DIR = "config/"

    // Built-in defaults: keep these identical to the previous hard-coded
    // values so behaviour is unchanged when no remote config exists.
    private val DEFAULT_NUMBERS = mapOf(
        "syncFetchLanes" to 12L,
        "feedTimeoutMs" to 15_000L,
        "feedPerFetch" to 10L,
    )
    private val DEFAULT_FLAGS = emptyMap<String, Boolean>()
    private val DEFAULT_STRINGS = emptyMap<String, String>()

    internal data class Snapshot(
        val numbers: Map<String, Long>,
        val flags: Map<String, Boolean>,
        val strings: Map<String, String>,
    )

    private var current = Snapshot(DEFAULT_NUMBERS, DEFAULT_FLAGS, DEFAULT_STRINGS)
    private var loaded = false

    /** Load the last cached snapshot into memory. Call once at cold start. */
    fun init(context: Context) {
        if (loaded) return
        val cached = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(CACHE_KEY, null) ?: return
        current = parse(cached)
        loaded = true
    }

    /** Pull the live remote snapshot; keep the cache/defaults on any failure. */
    fun refresh(context: Context, token: String, login: String) {
        val (code, body) = GitHubNotes.readRemoteFile(token, login, "$CONFIG_DIR$login.json")
        if (code != 200 || body.isNullOrBlank()) return
        current = parse(body)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(CACHE_KEY, body).apply()
        loaded = true
    }

    /** Merge a remote JSON body onto the built-in defaults. A parse failure
     *  returns the defaults untouched. */
    internal fun parse(json: String): Snapshot = runCatching {
        val o = JSONObject(json)

        val n = DEFAULT_NUMBERS.toMutableMap()
        o.optJSONObject("numbers")?.let { src ->
            for (k in src.keys()) {
                n[k] = src.optLong(k, DEFAULT_NUMBERS[k] ?: 0L)
            }
        }
        val f = DEFAULT_FLAGS.toMutableMap()
        o.optJSONObject("flags")?.let { src ->
            for (k in src.keys()) f[k] = src.optBoolean(k, DEFAULT_FLAGS[k] ?: false)
        }
        val s = DEFAULT_STRINGS.toMutableMap()
        o.optJSONObject("strings")?.let { src ->
            for (k in src.keys()) s[k] = src.optString(k, DEFAULT_STRINGS[k] ?: "")
        }
        Snapshot(n, f, s)
    }.getOrDefault(current)

    /** Inject a snapshot for tests. */
    internal fun load(snapshot: Snapshot) {
        current = snapshot
    }

    /** Raw number for [key], falling back to the built-in default or [fallback]. */
    fun number(key: String, fallback: Long = DEFAULT_NUMBERS[key] ?: 0L): Long =
        current.numbers[key] ?: fallback

    /** Number for [key] clamped to [min]..[max], falling back to [fallback]. */
    fun numberInt(key: String, min: Int, max: Int, fallback: Long): Int =
        number(key, fallback).coerceIn(min.toLong(), max.toLong()).toInt()

    /** Boolean flag for [key], defaulting to [fallback]. */
    fun flag(key: String, fallback: Boolean = false): Boolean = current.flags[key] ?: fallback

    /** String value for [key], defaulting to [fallback]. */
    fun text(key: String, fallback: String = ""): String = current.strings[key] ?: fallback
}
