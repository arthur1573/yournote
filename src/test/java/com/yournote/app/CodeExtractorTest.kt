package com.yournote.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure regex behavior for one-time-code detection; mirrors the standalone
 * Gmail monitor script. No mailbox or network required.
 */
class CodeExtractorTest {

    @Test
    fun `verification code phrase matches digits`() {
        val hits = CodeExtractor.extractCodes("Your verification code is 483921. It expires in 10 minutes.")
        assertEquals(listOf("483921"), hits.map { it.code })
    }

    @Test
    fun `code colon pattern matches`() {
        val hits = CodeExtractor.extractCodes("Sign in code: 778210")
        assertTrue(hits.any { it.code == "778210" })
    }

    @Test
    fun `bracketed number needs code context`() {
        val withoutContext = CodeExtractor.extractCodes("Your order (123456) has been shipped.")
        assertTrue(withoutContext.none { it.code == "123456" })

        val withContext = CodeExtractor.extractCodes("Your code is (123456), enter it to continue.")
        assertTrue(withContext.any { it.code == "123456" })
    }

    @Test
    fun `duplicate code reported once`() {
        val text = "Verification code: 555111. Again, code: 555111."
        val hits = CodeExtractor.extractCodes(text)
        assertEquals(1, hits.count { it.code == "555111" })
    }

    @Test
    fun `otp phrase matches word groups`() {
        val hits = CodeExtractor.extractCodes("Your OTP: otp=cat-dog-sun-hat")
        assertTrue(hits.any { it.code == "cat-dog-sun-hat" })
    }

    @Test
    fun `plain text without a code yields nothing`() {
        val hits = CodeExtractor.extractCodes("Thanks for your purchase. See you next time.")
        assertTrue(hits.isEmpty())
    }
}
