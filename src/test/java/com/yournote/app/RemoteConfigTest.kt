package com.yournote.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * RemoteConfig merge and fallback behaviour: built-in defaults win when a
 * key is absent, a remote body overrides only the keys it lists, out-of-range
 * numbers are clamped, and a malformed body leaves the defaults untouched.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RemoteConfigTest {

    @Before
    fun reset() {
        RemoteConfig.load(RemoteConfig.parse("{}"))
    }

    @Test
    fun defaultsAreKeptWhenNoRemoteConfig() {
        assertEquals(12, RemoteConfig.numberInt("syncFetchLanes", 1, 32, 12))
        assertEquals(15_000, RemoteConfig.numberInt("feedTimeoutMs", 1_000, 120_000, 15_000))
        assertEquals(10, RemoteConfig.numberInt("feedPerFetch", 1, 50, 10))
        assertFalse(RemoteConfig.flag("someFlag", false))
        assertEquals("", RemoteConfig.text("label"))
    }

    @Test
    fun remoteOverridesOnlyListedKeys() {
        RemoteConfig.load(
            RemoteConfig.parse(
                """
                {
                  "numbers": { "syncFetchLanes": 20 },
                  "flags": { "enableThing": true },
                  "strings": { "label": "hello" }
                }
                """.trimIndent()
            )
        )
        assertEquals(20, RemoteConfig.numberInt("syncFetchLanes", 1, 32, 12))
        // Unlisted numbers stay on the built-in default.
        assertEquals(15_000, RemoteConfig.numberInt("feedTimeoutMs", 1_000, 120_000, 15_000))
        assertTrue(RemoteConfig.flag("enableThing", false))
        assertEquals("hello", RemoteConfig.text("label"))
    }

    @Test
    fun numbersAreClampedToRange() {
        RemoteConfig.load(
            RemoteConfig.parse(
                """
                { "numbers": { "syncFetchLanes": 999, "feedPerFetch": 0 } }
                """.trimIndent()
            )
        )
        assertEquals(32, RemoteConfig.numberInt("syncFetchLanes", 1, 32, 12))
        assertEquals(1, RemoteConfig.numberInt("feedPerFetch", 1, 50, 10))
    }

    @Test
    fun malformedBodyFallsBackToDefaults() {
        RemoteConfig.load(RemoteConfig.parse("not-json"))
        assertEquals(12, RemoteConfig.numberInt("syncFetchLanes", 1, 32, 12))
        assertEquals(10, RemoteConfig.numberInt("feedPerFetch", 1, 50, 10))
    }
}
