package com.yournote.app

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Lightweight in-app debug logger. When the user turns on "调试模式" in
 * Settings, every relevant editor event (focus, keyboard insets, scroll,
 * taps) is appended with a timestamp. The user can then choose to upload the
 * generated log file to Cloudflare R2 (through the Pages Function) or keep it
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

    /** Result of saving a log file. uri (Android 10+ MediaStore) or file (fallback). */
    data class SavedLog(val name: String, val uri: String? = null, val file: File? = null) {
        /** Human-readable location the user can actually reach. */
        fun displayPath(): String = uri ?: file?.absolutePath ?: "未知位置"
    }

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

    /**
     * Save the log somewhere the user can actually find it:
     *  - Android 10+ (API 29+): MediaStore Downloads (no permission needed).
     *  - Older: app-private logs/ dir, since writing public Downloads needs a
     *    runtime permission there.
     */
    fun save(context: Context): SavedLog {
        val name = "yournote-debug-" +
            SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date()) + ".log"
        val body = text()
        return try {
            if (Build.VERSION.SDK_INT >= 29) {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, name)
                    put(MediaStore.Downloads.MIME_TYPE, "text/plain")
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                }
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    resolver.openOutputStream(uri)?.use { it.write(body.toByteArray()) }
                    SavedLog(name, uri = "下载/$name")
                } else {
                    savePrivate(context, name, body)
                }
            } else {
                savePrivate(context, name, body)
            }
        } catch (e: Exception) {
            savePrivate(context, name, body)
        }
    }

    private fun savePrivate(context: Context, name: String, body: String): SavedLog {
        return try {
            val dir = File(context.filesDir, "logs").apply { mkdirs() }
            val f = File(dir, name)
            f.writeText(body)
            SavedLog(name, file = f)
        } catch (e: Exception) {
            SavedLog(name, uri = "保存失败: ${e.message}")
        }
    }

    /** POST the file to the Pages Function (raw body + filename header).
     * Returns a human-readable result, not null/boolean, so the UI can tell
     * the user exactly what happened. */
    fun upload(context: Context, file: File): String {
        return try {
            val conn = URL(UPLOAD_URL).openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.connectTimeout = 20_000
            conn.readTimeout = 40_000
            conn.setRequestProperty("Content-Type", "application/octet-stream")
            conn.setRequestProperty("X-Filename", file.name)
            file.inputStream().use { input ->
                conn.outputStream.use { output -> input.copyTo(output) }
            }
            val code = conn.responseCode
            val body = runCatching {
                (if (code in 200..299) conn.inputStream else conn.errorStream)
                    ?.bufferedReader()?.use { it.readText() }.orEmpty()
            }.getOrDefault("")
            if (code in 200..299 && body.isNotBlank()) {
                "已上传: $body"
            } else if (code in 200..299) {
                "已上传（服务端无返回链接）"
            } else {
                "上传失败(HTTP $code): ${body.take(120)}"
            }
        } catch (e: SocketTimeoutException) {
            "上传失败: 网络超时"
        } catch (e: IOException) {
            "上传失败: 网络错误 ${e.message}"
        } catch (e: Exception) {
            "上传失败: ${e.message}"
        }
    }
}
