package com.yournote.app

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * The quick-note entry used to require tapping a little arrow before an input
 * field appeared, and saving left the notification "sending" forever. These
 * assertions pin the replacement behaviour:
 *
 *  - tapping the notification goes straight to the capture sheet, and the
 *    posted notification carries no RemoteInput action (nothing to expand);
 *  - the save helper really writes a note and hands back its id, which is what
 *    the sheet uses to open the editor instead of staying in the shade.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class QuickNoteNotificationTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSystemService(NotificationManager::class.java).cancelAll()
        // Android 13+ gates posting on POST_NOTIFICATIONS; without granting it
        // here the manager silently drops the notification and the test would
        // "pass" against an empty shade.
        shadowOf(context as Application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
    }

    @Test
    fun notificationOpensCaptureSheetDirectlyWithoutRemoteInput() {
        QuickNoteManager.sync(context, true)
        val nm = context.getSystemService(NotificationManager::class.java)
        val posted: Notification = requireNotNull(shadowOf(nm).getNotification(QuickNoteManager.NOTIFICATION_ID))

        val intent = posted.contentIntent
        assertNotNull(intent)
        // The content tap must land on the sheet, not on the app's home.
        assertEquals(
            QuickNoteActivity::class.java.name,
            shadowOf(intent).savedIntent.component?.className
        )

        // No reply-arrow to expand: every action is a plain activity intent.
        val remoteInputs = posted.actions.orEmpty().count { it.remoteInputs?.isNotEmpty() == true }
        assertEquals(0, remoteInputs)
        assertTrue(posted.actions.orEmpty().size >= 2)
    }

    @Test
    fun savingReturnsTheNewNoteIdAndStoresTheTypedText() = runBlocking {
        val body = "买牛奶\n明天早上"
        val id = QuickNoteManager.saveNote(context, body)
        assertTrue("save must return a real row id", id > 0)

        val note = AppDatabase.getDatabase(context).noteDao().getNoteById(id)
        assertNotNull(note)
        assertEquals("买牛奶", note!!.title)
        assertTrue(note.content.contains("明天早上"))
        // Row ids are auto-increment and the Robolectric DB is shared across
        // test classes, so assert the round trip rather than a fixed id.
        assertEquals(id, note.id)
    }
}
