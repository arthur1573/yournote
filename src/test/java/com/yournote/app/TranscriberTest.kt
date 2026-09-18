package com.yournote.app

import android.content.Context
import android.os.Build
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Voice-note transcriber feature tests, run on the JVM via Robolectric.
 *
 * supported() must be conservative: below Android 13 there is no
 * file-audio transcription, so the feature must degrade to "attach only"
 * rather than crash or silently produce nothing.
 */
@RunWith(RobolectricTestRunner::class)
class TranscriberTest {

    private val context: Context = RuntimeEnvironment.getApplication()

    @Test
    @Config(sdk = [24])
    fun supported_isFalse_belowAndroid13() {
        assertFalse("API 24 must not claim file transcription", Transcriber.supported(context))
    }

    @Test
    @Config(sdk = [28])
    fun supported_isFalse_onAndroid9() {
        assertFalse("API 28 must not claim file transcription", Transcriber.supported(context))
    }

    @Test
    @Config(sdk = [32])
    fun supported_isFalse_onAndroid12L() {
        assertFalse("API 32 must not claim file transcription", Transcriber.supported(context))
    }

    @Test
    @Config(sdk = [34])
    fun supported_requiresRecognitionAvailable_onAndroid14() {
        // On Android 14 the API gate is open, so the result is exactly what
        // SpeechRecognizer.isRecognitionAvailable reports in this environment.
        val expected = Build.VERSION.SDK_INT >= 33 &&
            android.speech.SpeechRecognizer.isRecognitionAvailable(context)
        assertTrue(
            "supported() must equal (SDK>=33 && recognitionAvailable), expected=$expected",
            Transcriber.supported(context) == expected
        )
    }
}
