package com.yournote.app

import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * "Join the improvement program" switch: opt in from Settings, off by default.
 *
 * Only while the switch is on, and at most once a day, this posts one small
 * anonymous summary to the same Pages Function the log upload uses
 * (X-Filename: yournote-usage-<yyyyMMdd>.json), so it lands in the R2 logs
 * bucket as a plain object. One object per day; a later run the same day
 * overwrites it, which keeps the bucket from growing.
 *
 * What is sent: version name/code, Android release, device model, UI
 * language, install age, cold-start count, the number of notes as a number,
 * and which opt-in switches are on.
 *
 * What is never sent: note titles or bodies, tag names, search terms, file
 * names, clipboard content, location, accounts, or any device identifier.
 */
object UsageStats {

    private const val PREFS = "yournote_usage"
    private const val KEY_FIRST_LAUNCH = "first_launch"
    private const val KEY_LAUNCHES = "launches"
    private const val KEY_LAST_REPORT = "last_report"
    private const val REPORT_INTERVAL_MS = 24L * 60 * 60 * 1000

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /**
     * Count a cold start. Called only when the switch is on, so a user who
     * never opts in leaves no trace at all.
     */
    fun onLaunch(context: Context) {
        val p = prefs(context)
        val now = System.currentTimeMillis()
        val first = p.getLong(KEY_FIRST_LAUNCH, 0L)
        p.edit()
            .putLong(KEY_FIRST_LAUNCH, if (first == 0L) now else first)
            .putLong(KEY_LAUNCHES, p.getLong(KEY_LAUNCHES, 0L) + 1L)
            .apply()
    }

    /** Forget the counters when the user turns the switch off. */
    fun clear(context: Context) {
        prefs(context).edit().clear().apply()
    }

    private fun versionCode(context: Context): Long = try {
        val pm = context.packageManager
        if (Build.VERSION.SDK_INT >= 33) {
            pm.getPackageInfo(
                context.packageName,
                PackageManager.PackageInfoFlags.of(0)
            ).longVersionCode
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(context.packageName, 0).versionCode.toLong()
        }
    } catch (_: Exception) {
        0L
    }

    private fun jsonEscape(value: String): String =
        value.replace("\\", "\\\\").replace("\"", "\\\"")
            .replace("\n", " ").replace("\r", " ")

    /**
     * The payload as ordered (key, JSON-value) pairs. Both the uploaded body
     * and the in-app preview are built from this list, so what the user reads
     * is literally what would be sent — they cannot drift apart.
     */
    private fun summaryFields(
        context: Context,
        settings: SettingsManager,
        noteCount: Long,
        now: Long
    ): List<Pair<String, String>> {
        val p = prefs(context)
        val first = p.getLong(KEY_FIRST_LAUNCH, 0L)
        val installDays = if (first == 0L) 0L else (now - first) / (24L * 60 * 60 * 1000)
        val stamp = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).format(Date(now))
        return listOf(
            "ts" to "\"$stamp\"",
            "v" to "\"${jsonEscape(DebugLog.appVersion(context))}\"",
            "vc" to "${versionCode(context)}",
            "android" to "\"${jsonEscape(Build.VERSION.RELEASE ?: "")}\"",
            "sdk" to "${Build.VERSION.SDK_INT}",
            "model" to "\"${jsonEscape(Build.MODEL ?: "")}\"",
            "lang" to "\"${jsonEscape(settings.language)}\"",
            "installDays" to "$installDays",
            "launches" to "${p.getLong(KEY_LAUNCHES, 0L)}",
            "notes" to "$noteCount",
            // Switch states explain which code paths get exercised; they are
            // booleans, never values the user typed.
            "dailyNote" to "${settings.dailyNoteEnabled}",
            "voiceTranscribe" to "${settings.voiceTranscribeEnabled}",
            "quickNote" to "${settings.quickNoteEnabled}",
            "debugMode" to "${settings.debugMode}"
        )
    }

    /** Build the payload. Numbers and short identifiers only — no user text. */
    fun buildSummary(
        context: Context,
        settings: SettingsManager,
        noteCount: Long,
        now: Long = System.currentTimeMillis()
    ): String {
        val fields = summaryFields(context, settings, noteCount, now)
        return "{\"kind\":\"usage\"," + fields.joinToString(", ") { "\"${it.first}\":${it.second}" } + "}"
    }

    /**
     * What the user sees when they tap "what gets sent": the same fields,
     * one per line, with the raw JSON underneath. Built from [summaryFields],
     * so it can never show less than the upload actually contains.
     */
    fun preview(
        context: Context,
        settings: SettingsManager,
        noteCount: Long,
        now: Long = System.currentTimeMillis()
    ): String {
        val fields = summaryFields(context, settings, noteCount, now)
        return fields.joinToString("\n") { (k, v) ->
            k.padEnd(16) + v.trim('"')
        }
    }

    /**
     * Post the summary if it is due (switch on, last report older than a day).
     * Runs off the main thread; every failure is silent — telemetry must never
     * surface an error dialog or slow down the app.
     */
    suspend fun reportIfDue(context: Context, settings: SettingsManager, noteCount: Long) {
        if (!settings.usageStatsEnabled) return
        val p = prefs(context)
        val last = p.getLong(KEY_LAST_REPORT, 0L)
        val now = System.currentTimeMillis()
        if (last != 0L && now - last < REPORT_INTERVAL_MS) return
        val body = buildSummary(context, settings, noteCount)
        val stamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(now))
        val url = DebugLog.uploadText(body, "yournote-usage-$stamp.json")
        if (url != null) {
            p.edit().putLong(KEY_LAST_REPORT, now).apply()
        }
    }
}
