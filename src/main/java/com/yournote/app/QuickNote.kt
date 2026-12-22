package com.yournote.app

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
import androidx.core.app.RemoteInput

/** Quick-note capture (OneNote Quick Note style): a persistent low-priority
 *  notification with a remote-input action, so the user can jot a note from
 *  anywhere without opening the app. Off by default (Settings toggle). */
object QuickNoteManager {
    // A new channel id: IMPORTANCE_LOW (the old one) makes some ROMs render
    // the quick note as a narrow silent strip. A normal-importance, silent
    // channel gives the full-width card without sound or vibration.
    const val CHANNEL_ID = "quick_note_v2"
    private const val OLD_CHANNEL_ID = "quick_note"
    const val NOTIFICATION_ID = 9988
    const val ACTION_SAVE = "com.yournote.app.QUICK_NOTE_SAVE"
    const val REMOTE_INPUT_KEY = "quick_note_input"

    fun ensureChannel(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val strings = resolveStrings(SettingsManager(context).language)
            val channel = NotificationChannel(
                CHANNEL_ID,
                strings.quickNote,
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = strings.quickNoteChannelDesc
                setShowBadge(false)
                setSound(null, null)
                enableVibration(false)
            }
            nm.createNotificationChannel(channel)
            // The old low-importance channel would otherwise linger in the
            // user's notification settings as a duplicate entry.
            runCatching { nm.deleteNotificationChannel(OLD_CHANNEL_ID) }
        }
    }

    /** Enabled -> post the persistent quick-note notification; disabled -> cancel it. */
    fun sync(context: Context, enabled: Boolean) {
        ensureChannel(context)
        if (enabled) post(context) else cancel(context)
    }

    private fun post(context: Context) {
        val nm = NotificationManagerCompat.from(context)
        if (!nm.areNotificationsEnabled()) return
        val strings = resolveStrings(SettingsManager(context).language)

        val openApp = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        // One tap on the notification itself opens the capture sheet with the
        // keyboard already up — no "tap the arrow first" step.
        val jot = PendingIntent.getActivity(
            context, 2,
            Intent(context, QuickNoteActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val jotAction = NotificationCompat.Action.Builder(
            android.R.drawable.ic_menu_edit, strings.quickNoteAction, jot
        ).build()
        val openAction = NotificationCompat.Action.Builder(
            android.R.drawable.ic_menu_view, strings.quickNoteOpen, openApp
        ).build()

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.app_icon)
            .setContentTitle(strings.quickNote)
            .setContentText(strings.quickNoteContent)
            // Big-text style + two actions fill the whole card instead of the
            // narrow one-line strip the old low-importance build produced.
            .setStyle(NotificationCompat.BigTextStyle().bigText(strings.quickNoteContent))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setOngoing(true) // persistent; controlled by the Settings toggle
            .setContentIntent(jot)
            .addAction(jotAction)
            .addAction(openAction)
            .build()
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            if (context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
                android.content.pm.PackageManager.PERMISSION_GRANTED) return
        }
        nm.notify(NOTIFICATION_ID, notification)
    }

    /** Insert a quick note (encrypted like every other write) and return its
     *  row id; shared by the capture sheet and the legacy receiver path. */
    suspend fun saveNote(context: Context, text: String): Int {
        val dao = AppDatabase.getDatabase(context).noteDao()
        val title = (text.lineSequence().firstOrNull { it.isNotBlank() } ?: text).take(50)
        val now = System.currentTimeMillis()
        return dao.insertNote(
            Note(
                title = E2eeManager.encryptText(title),
                content = E2eeManager.encryptText(text),
                timestamp = now,
                createdAt = now,
                updatedAt = now,
                pinned = false
            )
        ).toInt()
    }

    private fun cancel(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }
}

/** Receives quick-note text from older notifications that still carry an
 *  inline RemoteInput. Reposting the notification first clears Android's
 *  "sending…" spinner immediately, then the note is saved and opened in the
 *  main editor — no endless progress indicator. */
class QuickNoteReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != QuickNoteManager.ACTION_SAVE) return
        val text = RemoteInput.getResultsFromIntent(intent)
            ?.getCharSequence(QuickNoteManager.REMOTE_INPUT_KEY)
            ?.toString()?.trim()
        // Clear the reply spinner before the database write, otherwise the
        // shade keeps spinning until the whole save finishes.
        runCatching { QuickNoteManager.sync(context, true) }
        if (text.isNullOrBlank()) return
        val result = goAsync()
        Thread {
            try {
                val strings = resolveStrings(SettingsManager(context).language)
                if (E2eeManager.isEnabled(context) && E2eeManager.isLocked(context)) {
                    android.os.Handler(android.os.Looper.getMainLooper()).post {
                        Toast.makeText(context, strings.quickNoteNeedUnlock, Toast.LENGTH_SHORT).show()
                    }
                    result.finish()
                    return@Thread
                }
                val id = runCatching {
                    kotlinx.coroutines.runBlocking { QuickNoteManager.saveNote(context, text) }
                }.getOrNull()
                if (id == null) {
                    android.os.Handler(android.os.Looper.getMainLooper()).post {
                        Toast.makeText(context, strings.importFailed, Toast.LENGTH_SHORT).show()
                    }
                    return@Thread
                }
                // Land on the new note instead of leaving the user in the shade.
                android.os.Handler(android.os.Looper.getMainLooper()).post {
                    val open = Intent(context, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        putExtra(NoteWidgetProvider.EXTRA_NOTE_ID, id.toInt())
                    }
                    context.startActivity(open)
                }
            } finally {
                result.finish()
            }
        }.start()
    }
}
