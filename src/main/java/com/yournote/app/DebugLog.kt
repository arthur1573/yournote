package com.yournote.app

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.net.Uri
import java.io.File
import java.io.IOException
import java.io.PrintWriter
import java.io.StringWriter
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Lightweight in-app logger. When the user turns on "调试模式" in Settings,
 * important events (auto-save, backup/upload results) and crashes are
 * appended with a timestamp; a crash is always recorded and saved to a
 * separate file even when debug mode is off, via [installCrashHandler].
 * Logs are saved to the phone's Downloads folder; the user can open that
 * folder from Settings and optionally upload the file to Cloudflare R2
 * (through the Pages Function).
 */
object DebugLog {

    /** Current app version (versionName = git branch, e.g. "0.5"). */
    fun appVersion(context: Context): String = try {
        val pm = context.packageManager
        if (Build.VERSION.SDK_INT >= 33) {
            pm.getPackageInfo(
                context.packageName,
                android.content.pm.PackageManager.PackageInfoFlags.of(0)
            ).versionName ?: ""
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(context.packageName, 0).versionName ?: ""
        }
    } catch (e: Exception) {
        ""
    }

    private val buffer = StringBuilder(4096)
    private val lock = Any()
    var enabled = false
        private set

    /** Name of the most recently saved log file (shown in Settings). */
    var lastSavedName: String? = null
        private set

    /** Content uri of the most recently saved log file (for "open file"). */
    var lastSavedUri: String? = null
        private set

    // Auto-save: while debug mode is on, the log is flushed to the Downloads
    // file every couple of seconds so the user can open it at any time without
    // pressing "生成并上传".
    private var autoCtx: Context? = null
    @Volatile private var lastFlushAt = 0L
    private val flushLock = Any()

    /** Pages Function that receives the log and stores it into R2. Same origin
     * as the APK downloads, so it works in mainland-China networks. */
    private const val UPLOAD_URL =
        "https://yournote-4v0.pages.dev/api/upload"

    /** Public feedback board: lists all user-submitted feedback (id + time + version). */
    private const val FEEDBACK_LIST_URL =
        "https://yournote-4v0.pages.dev/api/feedback"

    /** Admin-only list of private feedback items (requires ?token=). */
    private const val FEEDBACK_PRIVATE_LIST_URL =
        "https://yournote-4v0.pages.dev/api/feedback/private"

    /** One entry of the public feedback board. */
    data class FeedbackItem(val id: String, val timeMillis: Long?, val version: String?) {
        fun bodyUrl(): String = "https://yournote-4v0.pages.dev/api/feedback/$id"
    }

    /** Result of saving a log file. uri (Android 10+ MediaStore content uri) or file (fallback). */
    data class SavedLog(val name: String, val uri: String? = null, val file: File? = null) {
        /** Human-readable location the user can actually reach. */
        fun displayPath(strings: Strings): String {
            if (uri != null) return "${strings.downloadsFolder}/$name"
            return file?.absolutePath ?: strings.unknownLocation
        }
    }

    fun start(context: Context) {
        synchronized(lock) {
            buffer.setLength(0)
            buffer.appendLine("== YourNote debug log ==")
            buffer.appendLine("time=${System.currentTimeMillis()} started=${Date().toString()}")
            enabled = true
            autoCtx = context.applicationContext
            lastFlushAt = 0L // force an immediate initial file
        }
        flushToDisk()
    }

    fun stop() {
        synchronized(lock) { enabled = false }
        flushToDisk()
    }

    fun log(tag: String, msg: String) {
        val e = enabled
        if (!e) return
        synchronized(lock) {
            if (!enabled) return
            appendLineInternal(tag, msg)
        }
        maybeAutoFlush()
    }

    private fun appendLineInternal(tag: String, msg: String) {
        buffer.appendLine("${System.currentTimeMillis()} [$tag] $msg")
        // Keep the buffer bounded so a long session cannot blow up memory.
        if (buffer.length > 300_000) {
            buffer.delete(0, 150_000)
            buffer.insert(0, "...(truncated)...\n")
        }
    }

    fun text(): String = synchronized(lock) { buffer.toString() }

    /** Flush the in-memory buffer to the auto-save file (throttled to ~2s). */
    private fun maybeAutoFlush() {
        val now = System.currentTimeMillis()
        if (now - lastFlushAt < 2000) return
        flushToDisk()
    }

    /** Write the whole buffer into the current Downloads log file, creating it
     * on first flush. Runs on a worker thread; never touches the caller. */
    private fun flushToDisk() {
        val ctx = autoCtx ?: return
        val body = text()
        if (body.isBlank()) return
        synchronized(flushLock) {
            lastFlushAt = System.currentTimeMillis()
        }
        Thread {
            try {
                if (Build.VERSION.SDK_INT >= 29) {
                    val resolver = ctx.contentResolver
                    val existing = lastSavedUri
                    if (existing != null) {
                        resolver.openOutputStream(Uri.parse(existing), "wt")?.use {
                            it.write(body.toByteArray())
                        }
                    } else {
                        val name = "yournote-debug-" +
                            SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date()) + ".log"
                        val values = ContentValues().apply {
                            put(MediaStore.Downloads.DISPLAY_NAME, name)
                            put(MediaStore.Downloads.MIME_TYPE, "text/plain")
                            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                        }
                        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                        if (uri != null) {
                            resolver.openOutputStream(uri)?.use { it.write(body.toByteArray()) }
                            lastSavedName = name
                            lastSavedUri = uri.toString()
                        }
                    }
                } else {
                    // API 24-28: try public Downloads (requires the
                    // WRITE_EXTERNAL_STORAGE runtime permission, requested from
                    // the settings screen); fall back to app-private storage so
                    // logging never fails silently.
                    var written = false
                    try {
                        val pub = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                        if (pub != null && pub.canWrite()) {
                            pub.mkdirs()
                            val name = lastSavedName ?: "yournote-debug-" +
                                SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date()) + ".log"
                            val f = File(pub, name)
                            f.writeText(body)
                            if (lastSavedName == null) {
                                lastSavedName = name
                                lastSavedUri = Uri.fromFile(f).toString()
                            }
                            written = true
                        }
                    } catch (_: Exception) { }
                    if (!written) {
                        val dir = File(ctx.filesDir, "logs").apply { mkdirs() }
                        val name = lastSavedName ?: "yournote-debug.log"
                        val f = File(dir, name)
                        f.writeText(body)
                        if (lastSavedName == null) lastSavedName = name
                        if (lastSavedUri == null) lastSavedUri = Uri.fromFile(f).toString()
                    }
                }
            } catch (_: Exception) { }
        }.start()
    }

    /** Install a crash handler that appends the crash to the log and saves a
     * crash file to Downloads. Safe: all IO is wrapped, the previous handler
     * still runs so the system crashes normally. Call once from Application /
     * Activity onCreate. */
    fun installCrashHandler(context: Context) {
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val sw = StringWriter()
                throwable.printStackTrace(PrintWriter(sw))
                val msg = "CRASH thread=${thread.name}\n${sw}"
                synchronized(lock) {
                    appendLineInternal("crash", msg)
                }
                saveCrash(context, "crash-" +
                    SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date()) + ".log", msg)
            } catch (_: Throwable) {
                // Never recurse in the crash handler.
            } finally {
                prev?.uncaughtException(thread, throwable)
            }
        }
    }

    /** Record an upload outcome (success or failure) into the buffer AND append
     * it to the already-saved log file if we know one. */
    fun recordUploadResult(context: Context, msg: String) {
        synchronized(lock) {
            appendLineInternal("upload", msg)
        }
        maybeAutoFlush()
        // Also append to the saved file so the upload failure survives a later
        // save/upload cycle.
        val name = lastSavedName
        if (name != null) {
            try {
                val appended = "\n${System.currentTimeMillis()} [upload] $msg\n"
                if (Build.VERSION.SDK_INT >= 29) {
                    val resolver = context.contentResolver
                    val uri = resolver.query(
                        MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                        arrayOf(MediaStore.Downloads._ID, MediaStore.Downloads.DISPLAY_NAME),
                        "${MediaStore.Downloads.DISPLAY_NAME}=?",
                        arrayOf(name), null
                    )?.use { c ->
                        if (c.moveToFirst()) {
                            MediaStore.Downloads.EXTERNAL_CONTENT_URI
                                .buildUpon()
                                .appendPath(c.getLong(0).toString())
                                .build()
                        } else null
                    }
                    if (uri != null) {
                        resolver.openOutputStream(uri, "wa")?.use { it.write(appended.toByteArray()) }
                    }
                } else {
                    File(context.filesDir, "logs/$name").appendText(appended)
                }
            } catch (_: Throwable) { }
        }
    }

    /**
     * Create an empty log file in Downloads and return its content uri, so the
     * "查看日志文件" button can open something even before any log was saved.
     */
    fun createEmptyLogFile(context: Context): String? {
        return try {
            if (Build.VERSION.SDK_INT >= 29) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME,
                        "yournote-debug-" + SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date()) + ".log")
                    put(MediaStore.Downloads.MIME_TYPE, "text/plain")
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                }
                val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                uri?.toString()
            } else {
                val dir = File(context.filesDir, "logs").apply { mkdirs() }
                val f = File(dir, "yournote-debug-empty.log")
                f.writeText("")
                Uri.fromFile(f).toString()
            }
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Save the log somewhere the user can actually find it:
     *  - Android 10+ (API 29+): MediaStore Downloads (no permission needed).
     *  - Older: app-private logs/ dir, since writing public Downloads needs a
     *    runtime permission there.
     *  The file name embeds the app version so upload links are version-tagged.
     */
    fun save(context: Context): SavedLog {
        val ver = appVersion(context)
        val name = (if (ver.isNotBlank()) "yournote-$ver-" else "yournote-") +
            "debug-" +
            SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date()) + ".log"
        val body = text()
        lastSavedName = name
        lastSavedUri = null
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
                    lastSavedUri = uri.toString()
                    SavedLog(name, uri = uri.toString())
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

    private fun saveCrash(context: Context, name: String, body: String): SavedLog {
        return try {
            if (Build.VERSION.SDK_INT >= 29) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, name)
                    put(MediaStore.Downloads.MIME_TYPE, "text/plain")
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                }
                val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(body.toByteArray()) }
                    SavedLog(name, uri = uri.toString())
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
            SavedLog(name, uri = "save_failed:${e.message}")
        }
    }

    /** Read the saved log back — from the MediaStore uri on API 29+, else the
     * private file — and POST it to the Pages Function (raw body + filename
     * header). Returns a human-readable result so the UI can tell the user
     * exactly what happened (success link or the precise failure). */
    fun upload(context: Context, saved: SavedLog, strings: Strings): String {
        return try {
            val content: String = when {
                Build.VERSION.SDK_INT >= 29 && saved.uri != null -> {
                    context.contentResolver.openInputStream(Uri.parse(saved.uri))
                        ?.bufferedReader()?.use { it.readText() }
                }
                saved.file != null -> saved.file.readText()
                else -> null
            } ?: return strings.uploadMissingFile(saved.displayPath(strings))
                .also { recordUploadResult(context, it) }

            if (content.isBlank()) {
                val r = strings.uploadEmptyContent
                recordUploadResult(context, r); return r
            }

            val conn = URL(UPLOAD_URL).openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.connectTimeout = 20_000
            conn.readTimeout = 40_000
            conn.setRequestProperty("Content-Type", "text/plain; charset=utf-8")
            conn.setRequestProperty("X-Filename", saved.name)
            conn.outputStream.use { output ->
                output.write(content.toByteArray(Charsets.UTF_8))
            }
            val code = conn.responseCode
            val body = runCatching {
                (if (code in 200..299) conn.inputStream else conn.errorStream)
                    ?.bufferedReader()?.use { it.readText() }.orEmpty()
            }.getOrDefault("")
            val result = if (code in 200..299 && body.isNotBlank()) {
                strings.uploadSuccessLink(body.trim())
            } else if (code in 200..299) {
                strings.uploadSuccessNoLink
            } else {
                strings.uploadHttpError(code, body.take(120))
            }
            recordUploadResult(context, result)
            result
        } catch (e: SocketTimeoutException) {
            val r = strings.uploadTimeout
            recordUploadResult(context, r); r
        } catch (e: IOException) {
            val r = strings.uploadNetError(e.message ?: "")
            recordUploadResult(context, r); r
        } catch (e: Exception) {
            val r = strings.uploadUnknownError(e.message ?: "")
            recordUploadResult(context, r); r
        }
    }

    /**
     * Upload arbitrary text to the R2-backed server and return the result URL,
     * or null on any failure. [kind] "log" (default) stays public (used for
     * debug logs the user shares for analysis); "feedback" goes to the public
     * board by default, or to the private channel when [public] is false
     * (hidden from the board; requires the admin token to read).
     */
    fun uploadText(text: String, filename: String, kind: String = "log", public: Boolean = true): String? {
        return try {
            val conn = URL(UPLOAD_URL).openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.connectTimeout = 20_000
            conn.readTimeout = 40_000
            conn.setRequestProperty("Content-Type", "text/plain; charset=utf-8")
            conn.setRequestProperty("X-Filename", filename)
            if (kind.isNotBlank()) conn.setRequestProperty("X-Kind", kind)
            if (kind == "feedback") {
                conn.setRequestProperty("X-Public", if (public) "true" else "false")
                val ctx = autoCtx
                if (ctx != null) conn.setRequestProperty("X-Version", appVersion(ctx))
            }
            conn.outputStream.use { out -> out.write(text.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            if (code in 200..299) {
                val body = (conn.inputStream ?: conn.errorStream)
                    ?.bufferedReader()?.use { it.readText() }.orEmpty()
                body.trim().takeIf { it.startsWith("http") }
            } else null
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Fetch the public feedback board (list of id + time + version, newest
     * first). Returns an empty list on any failure.
     */
    fun fetchFeedbackList(): List<FeedbackItem> {
        return try {
            val conn = URL(FEEDBACK_LIST_URL).openConnection() as HttpURLConnection
            conn.requestMethod = "GET"
            conn.connectTimeout = 20_000
            conn.readTimeout = 40_000
            val code = conn.responseCode
            if (code in 200..299) {
                val text = (conn.inputStream ?: conn.errorStream)
                    ?.bufferedReader()?.use { it.readText() }.orEmpty()
                parseFeedbackList(text)
            } else emptyList()
        } catch (e: Exception) {
            emptyList()
        }
    }

    /** Fetch the plain-text body of one feedback item, or null on failure.
     *  [token] is required for private items (admin only). */
    fun fetchFeedbackBody(item: FeedbackItem, token: String? = null): String? {
        return try {
            val url = if (token.isNullOrBlank()) item.bodyUrl() else "${item.bodyUrl()}?token=${android.net.Uri.encode(token)}"
            val conn = URL(url).openConnection() as HttpURLConnection
            conn.requestMethod = "GET"
            conn.connectTimeout = 20_000
            conn.readTimeout = 40_000
            val code = conn.responseCode
            if (code in 200..299) {
                (conn.inputStream ?: conn.errorStream)
                    ?.bufferedReader()?.use { it.readText() }.orEmpty()
            } else null
        } catch (e: Exception) {
            null
        }
    }

    /** Fetch the admin-only list of private feedback items.
     *  Returns null when the token is rejected (403 / network failure) so the
     *  UI can tell "wrong token" apart from "no private feedback yet". */
    fun fetchPrivateFeedbackList(token: String): List<FeedbackItem>? {
        return try {
            val url = "$FEEDBACK_PRIVATE_LIST_URL?token=${android.net.Uri.encode(token)}"
            val conn = URL(url).openConnection() as HttpURLConnection
            conn.requestMethod = "GET"
            conn.connectTimeout = 20_000
            conn.readTimeout = 40_000
            val code = conn.responseCode
            if (code in 200..299) {
                val text = (conn.inputStream ?: conn.errorStream)
                    ?.bufferedReader()?.use { it.readText() }.orEmpty()
                parseFeedbackList(text)
            } else null
        } catch (e: Exception) {
            null
        }
    }

    /** Parse the board JSON: [{"id","t","v"}, ...]. Malformed items are skipped. */
    private fun parseFeedbackList(text: String): List<FeedbackItem> {
        val items = mutableListOf<FeedbackItem>()
        try {
            val arr = org.json.JSONArray(text)
            for (i in 0 until arr.length()) {
                try {
                    val o = arr.getJSONObject(i)
                    val id = o.optString("id")
                    if (id.isBlank()) continue
                    val t = if (o.has("t") && !o.isNull("t")) o.optLong("t") else null
                    val v = if (o.has("v") && !o.isNull("v")) o.optString("v") else null
                    items.add(FeedbackItem(id, t, v))
                } catch (ignore: Exception) { }
            }
        } catch (e: Exception) { }
        return items
    }
}
