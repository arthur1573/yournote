package com.yournote.app

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat

/**
 * Background inbox polling.
 *
 * The inbox has no push channel — messages are pulled from R2 — so without a
 * periodic check a release note is only seen when the user happens to open
 * Settings. This wakes every six hours, pulls the inbox, and raises a
 * notification for every id that was not already read.
 *
 * Six hours keeps the request count trivial (four calls a day, regardless of
 * how often the app is opened) while still landing the same day a build ships.
 */
object InboxWatcher {
    const val ACTION_CHECK = "com.yournote.app.ACTION_INBOX_CHECK"
    const val EXTRA_OPEN_INBOX = "open_inbox"
    private const val CHANNEL_ID = "inbox_updates"
    private const val INTERVAL_MS = 6L * 60 * 60 * 1000
    private const val REQ_SCHEDULE = 1001
    private const val REQ_NOTIFY = 1002

    /**
     * Idempotent: FLAG_UPDATE_CURRENT replaces the existing alarm, so calling
     * this on every cold start keeps one repeating alarm instead of a pile of
     * them.
     */
    fun schedule(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        try {
            am.setInexactRepeating(
                AlarmManager.RTC_WAKEUP,
                System.currentTimeMillis() + INTERVAL_MS,
                INTERVAL_MS,
                pendingIntent(context)
            )
        } catch (_: Throwable) {
            // No alarm permission: the page-open refresh still works.
        }
    }

    fun cancel(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        try {
            am.cancel(pendingIntent(context))
        } catch (_: Throwable) {
        }
    }

    private fun pendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, InboxCheckReceiver::class.java).apply {
            action = ACTION_CHECK
        }
        return PendingIntent.getBroadcast(
            context,
            REQ_SCHEDULE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val s = ReminderScheduler.stringsFor(context)
        val channel = NotificationChannel(
            CHANNEL_ID,
            s.inboxChannelName,
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = s.inboxChannelDesc
        }
        nm.createNotificationChannel(channel)
    }

    /** Pull the inbox once and notify about anything that was not read yet. */
    fun checkNow(context: Context) {
        val seen = Inbox.readIds(context)
        val fresh = Inbox.refresh(context, force = true)
        val unread = fresh.filter { it.id.isNotEmpty() && it.id !in seen }
        if (unread.isEmpty()) return
        notify(context, unread.size, unread.maxByOrNull { it.t }?.text.orEmpty())
    }

    private fun notify(context: Context, count: Int, latest: String) {
        ensureChannel(context)
        val s = ReminderScheduler.stringsFor(context)
        val open = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_INBOX, true)
        }
        val pi = PendingIntent.getActivity(
            context,
            REQ_NOTIFY,
            open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val summary = latest.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty()
            .trim()
            .take(60)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(s.inboxNotifyTitle)
            .setContentText(if (summary.isEmpty()) s.inboxNotifyBody(count) else summary)
            .setStyle(NotificationCompat.BigTextStyle().bigText(s.inboxNotifyBody(count) + "\n" + summary))
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(REQ_NOTIFY, notification)
        } catch (_: SecurityException) {
            // POST_NOTIFICATIONS not granted: the unread badge still shows.
        }
    }
}

/**
 * Alarm entry point. The network call happens on a throwaway thread and the
 * receiver stays alive until it finishes, so the process is not killed mid
 * request.
 */
class InboxCheckReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != InboxWatcher.ACTION_CHECK) return
        val pending = goAsync()
        Thread {
            try {
                InboxWatcher.checkNow(context.applicationContext)
            } catch (_: Throwable) {
            } finally {
                pending.finish()
            }
        }.start()
    }
}
