package com.yournote.app

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.content.FileProvider
import java.io.File
import java.util.Locale

/**
 * Speech-to-text for voice notes.
 *
 * MediaRecorder saves an .m4a in cacheDir; on Android 13+ (API 33)
 * SpeechRecognizer can transcribe an audio *file* through
 * [RecognizerIntent.EXTRA_AUDIO_SOURCE] (a content Uri via FileProvider).
 * On older devices recognition is unsupported and the caller simply attaches
 * the voice note without a transcript.
 *
 * All callbacks arrive on a binder thread; [onResult] must hop to the main
 * thread before touching Compose state.
 */
object Transcriber {

    /** Whether on-device/system speech recognition can transcribe a file. */
    fun supported(context: Context): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            SpeechRecognizer.isRecognitionAvailable(context)

    /**
     * Transcribe [audioFile] (.m4a). [onResult] receives the best-match text,
     * or null when recognition is unavailable or fails. Never throws.
     */
    fun transcribe(context: Context, audioFile: File, onResult: (String?) -> Unit) {
        if (!supported(context)) {
            onResult(null)
            return
        }
        val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE,
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", audioFile))
        }
        var done = false
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onError(error: Int) {
                if (done) return
                done = true
                runCatching { recognizer.destroy() }
                onResult(null)
            }

            override fun onResults(results: Bundle?) {
                if (done) return
                done = true
                runCatching { recognizer.destroy() }
                val text = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                    ?.takeIf { it.isNotBlank() }
                onResult(text)
            }

            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        runCatching { recognizer.startListening(intent) }
            .onFailure {
                if (!done) {
                    done = true
                    runCatching { recognizer.destroy() }
                    onResult(null)
                }
            }
    }
}
