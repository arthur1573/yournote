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
    const val CHANNEL_ID = "quick_note"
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
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = strings.quickNoteChannelDesc
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)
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
        val saveIntent = Intent(context, QuickNoteReceiver::class.java).apply {
            action = ACTION_SAVE
        }
        val savePi = PendingIntent.getBroadcast(
            context, 1, saveIntent,
            // RemoteInput actions REQUIRE a mutable PendingIntent (Android 15
            // enforces this); the intent is explicit to QuickNoteReceiver, so
            // mutation is limited to our own component.
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        )
        val remoteInput = RemoteInput.Builder(REMOTE_INPUT_KEY)
            .setLabel(strings.quickNoteInputHint)
            .build()
        val saveAction = NotificationCompat.Action.Builder(
            android.R.drawable.ic_menu_edit, strings.quickNoteAction, savePi
        ).addRemoteInput(remoteInput).build()

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.app_icon)
            .setContentTitle(strings.quickNote)
            .setContentText(strings.quickNoteContent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true) // persistent; controlled by the Settings toggle
            .setContentIntent(openApp)
            .addAction(saveAction)
            .build()
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            if (context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
                android.content.pm.PackageManager.PERMISSION_GRANTED) return
        }
        nm.notify(NOTIFICATION_ID, notification)
    }

    private fun cancel(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }
}

/** Receives the quick-note text and saves it as a new note. */
class QuickNoteReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != QuickNoteManager.ACTION_SAVE) return
        val text = RemoteInput.getResultsFromIntent(intent)
            ?.getCharSequence(QuickNoteManager.REMOTE_INPUT_KEY)
            ?.toString()?.trim()
        if (text.isNullOrBlank()) return
        val result = goAsync()
        Thread {
            try {
                val dao = AppDatabase.getDatabase(context).noteDao()
                val firstLine = text.lineSequence().firstOrNull { it.isNotBlank() }
                val title = firstLine?.take(50) ?: text.take(50)
                val now = System.currentTimeMillis()
                kotlinx.coroutines.runBlocking {
                    dao.insertNote(
                        Note(
                            title = title,
                            content = text,
                            timestamp = now,
                            createdAt = now,
                            updatedAt = now,
                            pinned = false
                        )
                    )
                }
                val strings = resolveStrings(SettingsManager(context).language)
                Toast.makeText(context, strings.quickNoteSavedToast, Toast.LENGTH_SHORT).show()
            } finally {
                result.finish()
            }
        }.start()
    }
}
