package com.yournote.app

import org.json.JSONObject

/**
 * Account-scoped settings snapshot.
 *
 * Nothing here runs until a GitHub account is signed in: a fresh install keeps
 * every default in [SettingsManager], and a snapshot only fills in keys the
 * account actually saved. That way an old or partial file can never reset a
 * choice the user has not made on this phone, and signing out leaves the
 * local settings exactly as they were.
 *
 * Machine-local state is deliberately left out: scroll positions, last upload
 * links, and the per-note read/edit choice belong to one device.
 */
object SettingsSync {

    private const val VERSION = 1

    /** Current settings, as they would follow the user to another phone. */
    fun collect(sm: SettingsManager): String {
        val tools = JSONObject()
        EditorTools.ALL.forEach { tools.put(it, sm.editorToolEnabled(it)) }
        return JSONObject()
            .put("v", VERSION)
            .put("darkMode", sm.darkMode)
            .put("fontSize", sm.fontSize.toDouble())
            .put("language", sm.language)
            .put("themeColor", sm.themeColor)
            .put("sortOrder", sm.sortOrder)
            .put("debugMode", sm.debugMode)
            .put("quickNote", sm.quickNoteEnabled)
            .put("dailyNote", sm.dailyNoteEnabled)
            .put("voiceTranscribe", sm.voiceTranscribeEnabled)
            .put("usageStats", sm.usageStatsEnabled)
            .put("ghProxy", sm.ghProxyEnabled)
            .put("appLock", sm.appLockEnabled)
            .put("editorTools", tools)
            .toString()
    }

    /**
     * Writes only the keys present in [json] and returns how many values
     * changed, so the caller can rebuild the UI state once instead of on
     * every field.
     */
    fun apply(sm: SettingsManager, json: String): Int {
        val o = try {
            JSONObject(json)
        } catch (e: Exception) {
            return 0
        }
        var changed = 0

        fun flag(key: String, current: Boolean, write: (Boolean) -> Unit) {
            if (!o.has(key)) return
            val v = o.optBoolean(key)
            if (v != current) {
                write(v)
                changed++
            }
        }

        flag("darkMode", sm.darkMode) { sm.darkMode = it }
        flag("debugMode", sm.debugMode) { sm.debugMode = it }
        flag("quickNote", sm.quickNoteEnabled) { sm.quickNoteEnabled = it }
        flag("dailyNote", sm.dailyNoteEnabled) { sm.dailyNoteEnabled = it }
        flag("voiceTranscribe", sm.voiceTranscribeEnabled) { sm.voiceTranscribeEnabled = it }
        flag("usageStats", sm.usageStatsEnabled) { sm.usageStatsEnabled = it }
        flag("ghProxy", sm.ghProxyEnabled) { sm.ghProxyEnabled = it }
        flag("appLock", sm.appLockEnabled) { sm.appLockEnabled = it }

        if (o.has("fontSize")) {
            val v = o.optDouble("fontSize", sm.fontSize.toDouble()).toFloat()
            if (v != sm.fontSize) {
                sm.fontSize = v
                changed++
            }
        }
        val language = o.optString("language")
        if (language.isNotBlank() && language != sm.language) {
            sm.language = language
            changed++
        }
        val themeColor = o.optString("themeColor")
        if (themeColor.isNotBlank() && themeColor != sm.themeColor) {
            sm.themeColor = themeColor
            changed++
        }
        val sortOrder = o.optString("sortOrder")
        if (sortOrder.isNotBlank() && sortOrder != sm.sortOrder) {
            sm.sortOrder = sortOrder
            changed++
        }

        val tools = o.optJSONObject("editorTools")
        if (tools != null) {
            EditorTools.ALL.forEach { id ->
                if (tools.has(id)) {
                    val v = tools.optBoolean(id)
                    if (v != sm.editorToolEnabled(id)) {
                        sm.setEditorToolEnabled(id, v)
                        changed++
                    }
                }
            }
        }
        return changed
    }
}
