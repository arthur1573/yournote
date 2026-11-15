package com.yournote.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Deciding whether a failed sync means "the login is dead" is what keeps users
 * signed in. GitHub answers 403 for missing scope, rate limits and SAML orgs,
 * so only 401 may clear the stored token.
 */
class NotesSyncAuthTest {

    private fun outcome(httpCode: Int, ok: Boolean = false) =
        NotesSync.Outcome(ok, "msg", 0, httpCode)

    @Test
    fun `401 is the only code that ends the login`() {
        assertTrue(outcome(401).authExpired)
    }

    @Test
    fun `403 keeps the session`() {
        assertFalse(outcome(403).authExpired)
    }

    @Test
    fun `rate limited 429 keeps the session`() {
        assertFalse(outcome(429).authExpired)
    }

    @Test
    fun `offline failure keeps the session`() {
        assertFalse(outcome(0).authExpired)
    }

    @Test
    fun `a successful sync is never expired`() {
        assertFalse(outcome(200, ok = true).authExpired)
    }
}
