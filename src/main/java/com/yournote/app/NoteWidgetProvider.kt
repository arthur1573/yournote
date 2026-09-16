package com.yournote.app

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.RemoteViews

/**
 * Home-screen widget: the app header plus the most recently updated notes.
 * Tapping anywhere opens the app; tapping a note opens its editor.
 *
 * Responsive rows: the number of note rows (1/2/3) follows the widget height
 * (AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, reported by the launcher in
 * px after the user resizes it), so a small widget shows one big row and a
 * taller one shows more rows.
 *
 * The widget auto-refreshes every 30 minutes (updatePeriodMillis); the app
 * also broadcasts APPWIDGET_UPDATE (via [notifyChanged]) whenever notes are
 * created / edited / trashed / restored so the list stays fresh.
 *
 * Note: onUpdate/onReceive run on the main thread and Room forbids blocking
 * queries there, so the data load happens on a worker thread. All failures
 * are logged (android.util.Log + DebugLog when debug mode is on) instead of
 * being swallowed, so a broken widget is diagnosable from the log file.
 */
class NoteWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        Log.d(TAG, "onUpdate ids=${appWidgetIds.contentToString()}")
        refresh(context, appWidgetManager, appWidgetIds)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        // The launcher only calls this when the user actually resizes the
        // widget, so this is our one reliable signal for "show more rows".
        // Compute rows from the fresh options and remember them, so later
        // refreshes (app start / data change) keep the chosen size.
        val rows = rowsFromOptions(newOptions, context.resources.displayMetrics.density)
        prefs(context).edit().putInt("widget_rows_$appWidgetId", rows).apply()
        Log.d(TAG, "optionsChanged id=$appWidgetId rows=$rows")
        DebugLog.log("widget", "options id=$appWidgetId rows=$rows")
        refresh(context, appWidgetManager, intArrayOf(appWidgetId))
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            AppWidgetManager.ACTION_APPWIDGET_UPDATE -> {
                // Refresh broadcast: either from the launcher (with ids) or
                // from the app (without ids → refresh every instance).
                val ids = intent.getIntArrayExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS)
                    ?: AppWidgetManager.getInstance(context)
                        .getAppWidgetIds(ComponentName(context, NoteWidgetProvider::class.java))
                if (ids.isNotEmpty()) {
                    Log.d(TAG, "onReceive update ids=${ids.contentToString()}")
                    refresh(context, AppWidgetManager.getInstance(context), ids)
                }
            }
            // ENABLED / DELETED / OPTIONS_CHANGED need no special handling.
        }
    }

    /** Loads notes off the main thread and applies the RemoteViews. */
    private fun refresh(context: Context, mgr: AppWidgetManager, ids: IntArray) {
        DebugLog.log("widget", "refresh started ids=${ids.contentToString()}")
        Thread {
            try {
                val raw = AppDatabase.getDatabase(context)
                    .noteDao().getRecentNotesForWidget()
                Log.d(TAG, "loaded ${raw.size} notes")
                DebugLog.log("widget", "loaded ${raw.size} notes")
                // E2EE: titles are encrypted at rest. While locked (fresh
                // process / no master password yet) the widget shows a locked
                // placeholder instead of ciphertext.
                val locked = E2eeManager.isLocked(context)
                val notes = if (locked) {
                    emptyList()
                } else {
                    raw.map { n -> n.copy(
                        title = E2eeManager.decryptText(n.title),
                        content = E2eeManager.decryptText(n.content)
                    ) }
                }
                val sp = prefs(context)
                for (id in ids) {
                    // Keep the row count chosen by the last resize; a brand-new
                    // widget defaults to a single big row (minimum size).
                    val rows = sp.getInt("widget_rows_$id", 1).coerceIn(1, MAX_ROWS)
                    val views = buildViews(context, notes, rows, locked)
                    mgr.updateAppWidget(id, views)
                    Log.d(TAG, "updated id=$id rows=$rows")
                }
                DebugLog.log("widget", "updated ${ids.size} widget(s)")
            } catch (e: Exception) {
                Log.e(TAG, "widget refresh failed", e)
                DebugLog.log("widget", "refresh failed: ${e.javaClass.simpleName}: ${e.message}")
            }
        }.start()
    }

    /** Rows for a resize event, from the options the launcher just delivered. */
    private fun rowsFromOptions(opts: Bundle, density: Float): Int {
        var maxHeightDp = 0
        // Android 12+: candidate sizes are SizeF values in *dp*.
        @Suppress("DEPRECATION")
        val sizes = if (Build.VERSION.SDK_INT >= 33) {
            opts.getParcelableArrayList(
                AppWidgetManager.OPTION_APPWIDGET_SIZES,
                android.util.SizeF::class.java
            )
        } else {
            opts.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES)
        }
        if (sizes != null) {
            for (s in sizes) {
                if (s.height > maxHeightDp) maxHeightDp = s.height.toInt()
            }
        }
        if (maxHeightDp == 0) {
            // OPTION_APPWIDGET_MIN_HEIGHT is in px → convert to dp.
            val minHpx = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
            maxHeightDp = (minHpx / density).toInt()
        }
        return rowCountFor(maxHeightDp)
    }

    private fun rowCountFor(minHeightDp: Int): Int = when {
        minHeightDp >= 190 -> 6
        minHeightDp >= 160 -> 5
        minHeightDp >= 135 -> 4
        minHeightDp >= 108 -> 3
        minHeightDp >= 75 -> 2
        // Unknown or tiny reported size → keep the minimum (one big row).
        else -> 1
    }

    /** Text size shrinks as more rows are shown so they all fit. */
    private fun textSizeFor(rows: Int): Float = when (rows) {
        1 -> 34f
        2 -> 30f
        3 -> 26f
        4 -> 23f
        5 -> 20f
        else -> 18f
    }

    /** Row vertical padding shrinks too, so every row still fills the widget. */
    private fun rowPaddingFor(rows: Int): Int = when (rows) {
        6 -> 1
        5 -> 2
        4 -> 3
        else -> 4
    }

    private fun buildViews(context: Context, notes: List<Note>, rows: Int, locked: Boolean = false): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_notes)

        // Tapping anywhere on the widget opens the app.
        views.setOnClickPendingIntent(R.id.widget_root, openApp(context))

        if (locked) {
            val rowIdsL = intArrayOf(
                R.id.widget_note_0, R.id.widget_note_1, R.id.widget_note_2,
                R.id.widget_note_3, R.id.widget_note_4, R.id.widget_note_5
            )
            views.setTextViewText(rowIdsL[0], context.getString(R.string.widget_locked))
            views.setTextViewTextSize(rowIdsL[0], android.util.TypedValue.COMPLEX_UNIT_SP, textSizeFor(rows))
            views.setViewPadding(rowIdsL[0], 0, rowPaddingFor(rows), 0, rowPaddingFor(rows))
            views.setViewVisibility(rowIdsL[0], View.VISIBLE)
            views.setOnClickPendingIntent(rowIdsL[0], openApp(context))
            for (i in 1 until rowIdsL.size) {
                views.setViewVisibility(rowIdsL[i], View.GONE)
            }
            return views
        }

        val rowIds = intArrayOf(
            R.id.widget_note_0, R.id.widget_note_1, R.id.widget_note_2,
            R.id.widget_note_3, R.id.widget_note_4, R.id.widget_note_5
        )
        val total = notes.size.coerceAtMost(rows)
        val pad = rowPaddingFor(rows)
        for (i in rowIds.indices) {
            if (i < total) {
                val note = notes[i]
                views.setTextViewText(
                    rowIds[i],
                    note.title.ifBlank { context.getString(R.string.widget_untitled) }
                )
                views.setTextViewTextSize(
                    rowIds[i], android.util.TypedValue.COMPLEX_UNIT_SP, textSizeFor(rows)
                )
                views.setViewPadding(rowIds[i], 0, pad, 0, pad)
                views.setViewVisibility(rowIds[i], View.VISIBLE)
                views.setOnClickPendingIntent(rowIds[i], openNote(context, note.id))
            } else {
                views.setViewVisibility(rowIds[i], View.GONE)
            }
        }
        return views
    }

    private fun openNote(context: Context, noteId: Int): PendingIntent {
        val i = Intent(context, MainActivity::class.java).apply {
            putExtra(EXTRA_NOTE_ID, noteId)
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return PendingIntent.getActivity(
            context, noteId, i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun openApp(context: Context): PendingIntent {
        val i = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return PendingIntent.getActivity(
            context, REQ_OPEN, i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /** Per-instance prefs: remembers how many rows each widget was resized to. */
    private fun prefs(context: Context) =
        context.getSharedPreferences("widget_prefs", Context.MODE_PRIVATE)

    companion object {
        private const val TAG = "YourNoteWidget"
        private const val REQ_OPEN = 9998
        private const val MAX_ROWS = 6
        const val EXTRA_NOTE_ID = "note_id"

        /** Ask every widget instance to refresh (data changed). */
        fun notifyChanged(context: Context) {
            val i = Intent(context, NoteWidgetProvider::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
            }
            context.sendBroadcast(i)
        }
    }
}
