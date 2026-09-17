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
 * Home-screen widget: exactly one note — the most recently updated one.
 * Tapping anywhere opens the app; tapping the note opens its editor.
 *
 * The note text size scales with the widget height (read from the launcher's
 * resize options), so a small widget shows one big line and a taller one fills
 * the space with a single even bigger line. Resize keeps the chosen height.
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
        // Remember the widget height (dp) so later refreshes keep the text
        // size the user resized to.
        val hDp = heightFromOptions(newOptions, context.resources.displayMetrics.density)
        prefs(context).edit().putInt("widget_hdp_$appWidgetId", hDp).apply()
        Log.d(TAG, "optionsChanged id=$appWidgetId hdp=$hDp")
        DebugLog.log("widget", "options id=$appWidgetId hdp=$hDp")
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
                    // Remembered height in dp; brand-new widgets default to a
                    // single big line at the minimum size.
                    val hDp = sp.getInt("widget_hdp_$id", 0)
                    val views = buildViews(context, notes, hDp, locked)
                    mgr.updateAppWidget(id, views)
                    Log.d(TAG, "updated id=$id hdp=$hDp")
                }
                DebugLog.log("widget", "updated ${ids.size} widget(s)")
            } catch (e: Exception) {
                Log.e(TAG, "widget refresh failed", e)
                DebugLog.log("widget", "refresh failed: ${e.javaClass.simpleName}: ${e.message}")
            }
        }.start()
    }

    /** Widget height in dp from the resize options the launcher just delivered. */
    private fun heightFromOptions(opts: Bundle, density: Float): Int {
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
        return maxHeightDp
    }

    /**
     * One note always. The text size fills the available height: about half
     * the widget height in sp, clamped so it never overflows or disappears.
     * With no measured height (fresh widget) fall back to a solid 34sp.
     */
    private fun textSizeFor(heightDp: Int): Float {
        if (heightDp <= 0) return 34f
        return (heightDp * 0.5f).coerceIn(24f, 110f)
    }

    private fun buildViews(context: Context, notes: List<Note>, heightDp: Int, locked: Boolean = false): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_notes)
        val sizeSp = textSizeFor(heightDp)

        // Tapping anywhere on the widget opens the app.
        views.setOnClickPendingIntent(R.id.widget_root, openApp(context))

        if (locked) {
            views.setTextViewText(R.id.widget_note_0, context.getString(R.string.widget_locked))
            views.setTextViewTextSize(
                R.id.widget_note_0, android.util.TypedValue.COMPLEX_UNIT_SP, sizeSp
            )
            views.setViewVisibility(R.id.widget_note_0, View.VISIBLE)
            views.setOnClickPendingIntent(R.id.widget_note_0, openApp(context))
            return views
        }

        if (notes.isNotEmpty()) {
            val note = notes[0]
            views.setTextViewText(
                R.id.widget_note_0,
                note.title.ifBlank { context.getString(R.string.widget_untitled) }
            )
            views.setTextViewTextSize(
                R.id.widget_note_0, android.util.TypedValue.COMPLEX_UNIT_SP, sizeSp
            )
            views.setViewVisibility(R.id.widget_note_0, View.VISIBLE)
            views.setOnClickPendingIntent(R.id.widget_note_0, openNote(context, note.id))
        } else {
            views.setTextViewText(
                R.id.widget_note_0,
                context.getString(R.string.widget_untitled)
            )
            views.setTextViewTextSize(
                R.id.widget_note_0, android.util.TypedValue.COMPLEX_UNIT_SP, sizeSp
            )
            views.setViewVisibility(R.id.widget_note_0, View.VISIBLE)
            views.setOnClickPendingIntent(R.id.widget_note_0, openApp(context))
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

    /** Per-instance prefs: remembers the height (dp) each widget was resized to. */
    private fun prefs(context: Context) =
        context.getSharedPreferences("widget_prefs", Context.MODE_PRIVATE)

    companion object {
        private const val TAG = "YourNoteWidget"
        private const val REQ_OPEN = 9998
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
