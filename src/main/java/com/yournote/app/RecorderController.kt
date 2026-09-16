package com.yournote.app

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Voice-note recorder: records to an app-private temp .m4a via MediaRecorder,
 * reports elapsed seconds, and hands the finished file to AudioStore.
 *
 * Call [start] on the main thread; the timer runs on [scope]. [onTick] fires
 * every second with the elapsed seconds while recording.
 */
class RecorderController(
    private val context: Context
) {
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var timerJob: kotlinx.coroutines.Job? = null
    var isRecording: Boolean = false
        private set
    var seconds: Int = 0
        private set

    fun start(onTick: (Int) -> Unit): Boolean {
        if (isRecording) return true
        val file = File(context.cacheDir, "rec_${System.currentTimeMillis()}.m4a")
        return try {
            val r = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioEncodingBitRate(96_000)
            // NOTE: no setAudioSamplingRate — forcing 44.1 kHz made some
            // devices fail (or crash natively) at start(). The platform
            // default sampling rate is used instead for wider compatibility.
            r.setOutputFile(file.absolutePath)
            r.prepare()
            r.start()
            recorder = r
            outputFile = file
            isRecording = true
            seconds = 0
            timerJob = kotlinx.coroutines.CoroutineScope(Dispatchers.Main).launch {
                while (isActive && isRecording) {
                    delay(1000)
                    seconds += 1
                    onTick(seconds)
                }
            }
            true
        } catch (e: Exception) {
            runCatching { file.delete() }
            false
        }
    }

    /** Stop recording and return the temp file (null if nothing recorded). */
    suspend fun stop(): File? = withContext(Dispatchers.IO) {
        if (!isRecording) return@withContext null
        isRecording = false
        timerJob?.cancel()
        timerJob = null
        val rec = recorder
        recorder = null
        // MediaRecorder requires stop()/release() on the same thread that
        // started it (the main thread here). Calling stop() from a background
        // thread can crash the native layer in a way try/catch cannot catch,
        // so hop back to Main for the recorder calls; the file copy below
        // stays on IO.
        withContext(Dispatchers.Main) {
            try {
                rec?.stop()
            } catch (e: Exception) {
                // <1s recordings can throw on stop(); keep the partial file.
            }
            try {
                rec?.release()
            } catch (e: Exception) {
            }
        }
        outputFile?.takeIf { it.exists() && it.length() > 0 }
    }

    /** Discard the in-progress recording. */
    fun cancel() {
        if (!isRecording) return
        isRecording = false
        timerJob?.cancel()
        timerJob = null
        val rec = recorder
        recorder = null
        try { rec?.stop() } catch (e: Exception) { }
        try { rec?.release() } catch (e: Exception) { }
        outputFile?.delete()
        outputFile = null
        seconds = 0
    }

    fun release() {
        cancel()
    }
}
