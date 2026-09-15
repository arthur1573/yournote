package com.yournote.app

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log
import android.view.View
import android.widget.RemoteViews

/**
 * Home-screen widget: the app header (tap to open, "+" to create a new
 * note) plus the most recently updated notes. Tapping a note opens its
 * editor via MainActivity with an extra note_id.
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
                val notes = AppDatabase.getDatabase(context)
                    .noteDao().getRecentNotesForWidget()
                Log.d(TAG, "loaded ${notes.size} notes")
                DebugLog.log("widget", "loaded ${notes.size} notes")
                val views = buildViews(context, notes)
                for (id in ids) {
                    mgr.updateAppWidget(id, views)
                }
                Log.d(TAG, "updated ${ids.size} widget(s)")
                DebugLog.log("widget", "updated ${ids.size} widget(s)")
            } catch (e: Exception) {
                Log.e(TAG, "widget refresh failed", e)
                DebugLog.log("widget", "refresh failed: ${e.javaClass.simpleName}: ${e.message}")
            }
        }.start()
    }

    private fun buildViews(context: Context, notes: List<Note>): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_notes)

        // Header: title opens the app, "+" creates a new note.
        views.setOnClickPendingIntent(R.id.widget_root, openApp(context, action = null))
        views.setOnClickPendingIntent(R.id.widget_add, openApp(context, action = ACTION_NEW))

        val rowIds = intArrayOf(
            R.id.widget_note_0, R.id.widget_note_1, R.id.widget_note_2
        )
        val total = notes.size.coerceAtMost(rowIds.size)
        for (i in rowIds.indices) {
            if (i < total) {
                val note = notes[i]
                views.setTextViewText(
                    rowIds[i],
                    note.title.ifBlank { context.getString(R.string.widget_untitled) }
                )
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

    private fun openApp(context: Context, action: String?): PendingIntent {
        val i = Intent(context, MainActivity::class.java).apply {
            if (action != null) putExtra(EXTRA_ACTION, action)
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val requestCode = if (action == ACTION_NEW) REQ_NEW else REQ_OPEN
        return PendingIntent.getActivity(
            context, requestCode, i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        private const val TAG = "YourNoteWidget"
        private const val REQ_OPEN = 9998
        private const val REQ_NEW = 9999
        const val EXTRA_NOTE_ID = "note_id"
        const val EXTRA_ACTION = "action"
        const val ACTION_NEW = "new"

        /** Ask every widget instance to refresh (data changed). */
        fun notifyChanged(context: Context) {
            val i = Intent(context, NoteWidgetProvider::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
            }
            context.sendBroadcast(i)
        }
    }
}
