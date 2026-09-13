package com.yournote.app

import android.content.Context
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Lightweight in-app debug logger. When the user turns on "调试模式" in
 * Settings, every relevant editor event (focus, keyboard insets, scroll,
 * taps) is appended with a timestamp. The user can then choose to upload the
 * generated log file to Cloudflare R2 (through the Worker proxy) or keep it
 * locally.
 */
object DebugLog {

    private val buffer = StringBuilder(4096)
    private val lock = Any()
    var enabled = false
        private set

    /** Pages Function that receives the log and stores it into R2. Same origin
     * as the APK downloads, so it works in mainland-China networks. */
    private const val UPLOAD_URL =
        "https://yournote-4v0.pages.dev/api/upload"

    fun start() {
        synchronized(lock) {
            buffer.setLength(0)
            buffer.appendLine("== YourNote debug log ==")
            buffer.appendLine("time=${System.currentTimeMillis()} started=${Date().toString()}")
            enabled = true
        }
    }

    fun stop() {
        synchronized(lock) { enabled = false }
    }

    fun log(tag: String, msg: String) {
        val e = enabled
        if (!e) return
        synchronized(lock) {
            if (!enabled) return
            buffer.appendLine("${System.currentTimeMillis()} [$tag] $msg")
            // Keep the buffer bounded so a long session cannot blow up memory.
            if (buffer.length > 200_000) {
                buffer.delete(0, 100_000)
                buffer.insert(0, "...(truncated)...\n")
            }
        }
    }

    fun text(): String = synchronized(lock) { buffer.toString() }

    /** Write the log to the app-private logs/ dir. Returns the file or null. */
    fun save(context: Context): File? {
        return try {
            val dir = File(context.filesDir, "logs").apply { mkdirs() }
            val name = "yournote-debug-" +
                SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date()) + ".log"
            val f = File(dir, name)
            f.writeText(text())
            f
        } catch (e: Exception) {
            null
        }
    }

    /** POST the file to the Worker proxy (raw body + filename header). */
    fun upload(context: Context, file: File): String? {
        return try {
            val conn = URL(UPLOAD_URL).openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.connectTimeout = 15_000
            conn.readTimeout = 30_000
            conn.setRequestProperty("Content-Type", "application/octet-stream")
            conn.setRequestProperty("X-Filename", file.name)
            file.inputStream().use { input ->
                conn.outputStream.use { output -> input.copyTo(output) }
            }
            val code = conn.responseCode
            val body = conn.inputStream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code in 200..299) {
                body.ifBlank { null }?.takeIf { it.startsWith("http") } ?: body
            } else {
                null
            }
        } catch (e: Exception) {
            null
        }
    }
}
