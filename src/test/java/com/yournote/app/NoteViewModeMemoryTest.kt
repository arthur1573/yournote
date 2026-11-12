package com.yournote.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The view/edit switch is remembered per note: a chapter opened rendered stays
 * rendered next time, but that choice must not follow the user to another note,
 * and a brand-new note (id 0) must not write anything.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NoteViewModeMemoryTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("yournote_settings", Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    @Test
    fun noChoiceIsUnknownSoTheJumpRuleStillApplies() {
        val settings = SettingsManager(context)
        assertNull(settings.storedReadMode(42))
    }

    @Test
    fun choiceIsStoredAndSurvivesANewSettingsInstance() {
        SettingsManager(context).storeReadMode(42, true)
        // A fresh instance = a fresh app start: the value must come back.
        assertEquals(true, SettingsManager(context).storedReadMode(42))
    }

    @Test
    fun choiceIsPerNote() {
        val settings = SettingsManager(context)
        settings.storeReadMode(42, true)
        assertNull(settings.storedReadMode(43))
        settings.storeReadMode(43, false)
        assertEquals(true, settings.storedReadMode(42))
        assertEquals(false, settings.storedReadMode(43))
    }

    @Test
    fun latestChoiceWins() {
        val settings = SettingsManager(context)
        settings.storeReadMode(42, true)
        settings.storeReadMode(42, false)
        assertEquals(false, settings.storedReadMode(42))
    }

    @Test
    fun newNoteWritesNothing() {
        val settings = SettingsManager(context)
        settings.storeReadMode(0, true)
        assertNull(settings.storedReadMode(0))
        settings.storeReadMode(-1, true)
        assertNull(settings.storedReadMode(-1))
    }
}
