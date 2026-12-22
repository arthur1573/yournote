package com.yournote.app

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat

/**
 * Note reminders (Evernote-style): sets an exact alarm per note, fires a
 * notification at the chosen time, and the notification tap opens the note.
 *
 * The alarm id is derived from the note id so scheduling/cancelling is stable.
 */
object ReminderScheduler {

    // Same key as NoteWidgetProvider.EXTRA_NOTE_ID so MainActivity's existing
    // widget-tap intent handler routes reminder taps into the note editor.
    const val EXTRA_NOTE_ID = "note_id"
    const val EXTRA_NOTE_TITLE = "noteTitle"
    const val ACTION_REMIND = "com.yournote.app.ACTION_REMIND"
    const val CHANNEL_ID = "note_reminders"

    /** (Re)schedule the exact alarm for a note. Handles Doze via
     *  setExactAndAllowWhileIdle; on Android 12+ exact alarms additionally
     *  need SCHEDULE_EXACT_ALARM which is declared in the manifest. */
    fun schedule(context: Context, noteId: Int, title: String, whenMillis: Long) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = reminderPendingIntent(context, noteId, title)
        try {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, whenMillis, pi)
        } catch (e: SecurityException) {
            // Exact-alarm permission missing (user disabled it): fall back to
            // an inexact window so the reminder still fires approximately.
            am.setWindow(AlarmManager.RTC_WAKEUP, whenMillis, 10 * 60 * 1000L, pi)
        }
    }

    fun cancel(context: Context, noteId: Int) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.cancel(reminderPendingIntent(context, noteId, ""))
    }

    private fun reminderPendingIntent(context: Context, noteId: Int, title: String): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_REMIND
            putExtra(EXTRA_NOTE_ID, noteId)
            putExtra(EXTRA_NOTE_TITLE, title)
        }
        return PendingIntent.getBroadcast(
            context, noteId, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun ensureChannel(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val s = stringsFor(context)
            val channel = NotificationChannel(
                CHANNEL_ID,
                s.reminderChannelName,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = s.reminderChannelDesc
            }
            nm.createNotificationChannel(channel)
        }
    }

    /** Resolve the active Strings set from the saved language preference. */
    internal fun stringsFor(context: Context): Strings {
        val lang = context.getSharedPreferences("yournote_settings", Context.MODE_PRIVATE)
            .getString("language", "system") ?: "system"
        return resolveStrings(lang)
    }
}

/** Receives the alarm, posts the reminder notification (tap -> open note). */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ReminderScheduler.ACTION_REMIND) return
        runCatching {
            val s = ReminderScheduler.stringsFor(context)
            val noteId = intent.getIntExtra(ReminderScheduler.EXTRA_NOTE_ID, -1)
            val title = intent.getStringExtra(ReminderScheduler.EXTRA_NOTE_TITLE)
                ?.takeIf { it.isNotBlank() } ?: s.reminderFallbackTitle
            ReminderScheduler.ensureChannel(context)

            val openIntent = Intent(context, MainActivity::class.java).apply {
                action = Intent.ACTION_MAIN
                addCategory(Intent.CATEGORY_LAUNCHER)
                putExtra(ReminderScheduler.EXTRA_NOTE_ID, noteId)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            val contentPi = PendingIntent.getActivity(
                context, noteId, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notification = NotificationCompat.Builder(context, ReminderScheduler.CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(title)
                .setContentText(s.reminderContentTap)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(contentPi)
                .build()
            try {
                NotificationManagerCompat.from(context).notify(noteId, notification)
            } catch (e: SecurityException) {
                // POST_NOTIFICATIONS denied on Android 13+; inform the user once.
                Toast.makeText(context, s.toastNotificationPermDenied, Toast.LENGTH_LONG).show()
            }
        }
    }
}
