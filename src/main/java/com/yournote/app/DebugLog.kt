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
import java.util.UUID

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

    /**
     * Build metadata stamped into every log header: versionName (git branch,
     * e.g. "0.9") and versionCode (version.txt number). The code maps back to
     * the exact APK / sha on the update page, so a shared log identifies the
     * build even when the user never quotes the version.
     */
    fun buildInfo(context: Context): String = try {
        val pm = context.packageManager
        val info = if (Build.VERSION.SDK_INT >= 33) {
            pm.getPackageInfo(
                context.packageName,
                android.content.pm.PackageManager.PackageInfoFlags.of(0)
            )
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(context.packageName, 0)
        }
        val code = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode
            else { @Suppress("DEPRECATION") info.versionCode.toLong() }
        "version=${info.versionName ?: ""} code=$code"
    } catch (e: Exception) {
        "version=unknown code=-1"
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

    /** Pages Function that receives manual debug logs and feedback, stored in R2.
     * Same origin as the APK downloads, so it works in mainland-China networks.
     * Auto logs are committed straight to the private notes mirror instead. */
    private const val UPLOAD_URL =
        "https://yournote-apk.pages.dev/api/upload"

    /** Result of saving a log file. uri (Android 10+ MediaStore content uri) or file (fallback). */
    data class SavedLog(val name: String, val uri: String? = null, val file: File? = null) {
        /** Human-readable location the user can actually reach. */
        fun displayPath(strings: Strings): String {
            if (uri != null) return "${strings.downloadsFolder}/$name"
            return file?.absolutePath ?: strings.unknownLocation
        }
    }

    /** Attach the log file target without starting a debug session, so
     *  always-on records (dialogs) reach Downloads even with debug mode off. */
    fun attach(context: Context) {
        if (autoCtx == null) autoCtx = context.applicationContext
    }

    fun start(context: Context) {
        synchronized(lock) {
            buffer.setLength(0)
            buffer.appendLine("== YourNote debug log ==")
            buffer.appendLine("time=${System.currentTimeMillis()} (${stamp()}) started=${Date().toString()}")
            buffer.appendLine(buildInfo(context))
            enabled = true
            autoCtx = context.applicationContext
            lastFlushAt = 0L // force an immediate initial file
            // A new session starts a new count, so "#N" in the log always
            // matches the taps of this run only.
            tapCount = 0
            actionCount = 0
            lastTapKey = ""
            lastTapAt = 0L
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

    /** Wall-clock stamp used on every log line: "2026-11-27 14:19:50.123".
     *  A bare epoch was unreadable when scrolling the file on a phone. */
    private val stampFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)

    private fun stamp(now: Long = System.currentTimeMillis()): String = stampFormat.format(Date(now))

    private fun appendLineInternal(tag: String, msg: String) {
        buffer.appendLine("${stamp()} [$tag] $msg")
        // Keep the buffer bounded so a long session cannot blow up memory.
        if (buffer.length > 300_000) {
            buffer.delete(0, 150_000)
            buffer.insert(0, "...(truncated)...\n")
        }
    }

    /** Number of taps recorded since [start]; handy for a quick sanity check. */
    @Volatile
    var tapCount: Int = 0
        private set

    private var lastTapKey = ""
    private var lastTapAt = 0L

    /**
     * Record one user tap. Only positional/gesture data is written — the
     * route name, dp coordinates, window size, press duration and max drift.
     * No text is ever taken from the UI, so note bodies, note titles, search
     * input and clipboard content cannot end up in the log.
     */
    fun tap(
        route: String,
        xDp: Int,
        yDp: Int,
        widthDp: Int,
        heightDp: Int,
        durationMs: Long,
        moveDp: Int
    ) {
        if (!enabled) return
        val key = "$route/$xDp/$yDp"
        synchronized(lock) {
            if (!enabled) return
            val now = System.currentTimeMillis()
            // Compose can report the same gesture twice on fast double-taps;
            // collapse exact repeats within the same 80ms window.
            if (key == lastTapKey && now - lastTapAt < 80) return
            lastTapKey = key
            lastTapAt = now
            tapCount += 1
            appendLineInternal(
                "tap",
                "route=$route x=${xDp}dp y=${yDp}dp size=${widthDp}x${heightDp}dp " +
                    "dur=${durationMs}ms move=${moveDp}dp #$tapCount"
            )
        }
        maybeAutoFlush()
    }

    /** Number of control activations recorded since [start]. */
    @Volatile
    var actionCount: Int = 0
        private set

    /**
     * Record one control activation: "the user pressed this button".
     *
     * Only a fixed, developer-assigned id (e.g. `editor.more`) is written —
     * never text taken from the screen. A tap log alone says "something at
     * x=120 y=640 was touched"; with this line the same tap reads as
     * "editor.cmd:bold was pressed", which is what makes a report like
     * "the keyboard misbehaves after I press X" traceable.
     */
    fun action(label: String) {
        if (!enabled || label.isEmpty()) return
        synchronized(lock) {
            if (!enabled) return
            actionCount += 1
            appendLineInternal("btn", "label=$label #$actionCount")
        }
        maybeAutoFlush()
    }

    private var lastDialogId = ""
    private var lastDialogAt = 0L

    /**
     * Record that a dialog was shown, by its developer-assigned id only — never
     * the title or body, which can carry a note title, a file name or an email.
     * Recorded regardless of debug mode: "a dialog appeared and nothing was
     * written down" is exactly the report this is meant to prevent.
     *
     * Recomposition runs the call site repeatedly, so one line per showing.
     */
    fun dialog(id: String) {
        dialog(id, null)
    }

    /** Records the dialog and, when given, everything it puts on screen.
     *  [content] is logged verbatim so a screenshot of the phone is no longer
     *  needed to report what a popup said. */
    fun dialog(id: String, content: String?) {
        if (id.isEmpty()) return
        val now = System.currentTimeMillis()
        val body = content?.trim()?.takeIf { it.isNotEmpty() }
        synchronized(lock) {
            if (body == null && id == lastDialogId && now - lastDialogAt < 3000L) return
            lastDialogId = id
            lastDialogAt = now
            appendLineInternal(
                "dlg",
                if (body == null) "show=$id" else "show=$id text=" + body.replace("\n", " / ")
            )
        }
        maybeAutoFlush()
    }

    private var lastEventKey = ""
    private var lastEventAt = 0L

    /**
     * A structural event that has to be recorded even when debug mode is off —
     * sync outcomes, network failures, deletes. "同步失败，但日志里什么都没有"
     * is the exact report this exists to prevent: the failure banner is the
     * only evidence the user has, and it cannot be replayed later.
     *
     * Only shapes and counts belong here (codes, sizes, exception class names),
     * never a title, a body or a token. Repeats of the same event within three
     * seconds collapse, so a retry loop cannot flood the file.
     */
    fun event(tag: String, msg: String) {
        if (tag.isEmpty() || msg.isEmpty()) return
        val key = "$tag|$msg"
        val now = System.currentTimeMillis()
        synchronized(lock) {
            if (key == lastEventKey && now - lastEventAt < 3000L) return
            lastEventKey = key
            lastEventAt = now
            appendLineInternal(tag, msg)
        }
        maybeAutoFlush()
    }

    fun text(): String = synchronized(lock) { buffer.toString() }

    /** Newest-first view of [text], for the in-app viewer: scanning the last
     *  run should not mean scrolling to the bottom of a long file. The saved
     *  file and the upload keep their original chronological order. */
    fun textDescending(): String = reverseChronological(text())

    /** Wall-clock stamp every logged line starts with, e.g. "2026-11-30 13:27:10.200". */
    private fun hasStamp(line: String): Boolean =
        line.length >= 19 &&
            line[4] == '-' && line[7] == '-' && line[10] == ' ' && line[13] == ':'

    /**
     * Puts stamped entries in newest-first order while keeping the file header
     * on top and leaving multi-line entries (stack traces) attached to the
     * entry they belong to.
     */
    internal fun reverseChronological(raw: String): String {
        if (raw.isBlank()) return raw
        val header = mutableListOf<String>()
        val entries = mutableListOf<MutableList<String>>()
        for (line in raw.split("\n")) {
            if (hasStamp(line)) {
                entries.add(mutableListOf(line))
            } else if (entries.isEmpty()) {
                header.add(line)
            } else {
                entries.last().add(line)
            }
        }
        if (entries.isEmpty()) return raw
        val parts = ArrayList<String>(header.size + entries.size * 2)
        header.forEach { if (it.isNotEmpty()) parts.add(it) }
        entries.asReversed().forEach { entry ->
            val text = entry.joinToString("\n").trimEnd('\n', ' ')
            if (text.isNotEmpty()) parts.add(text)
        }
        return parts.joinToString("\n")
    }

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
                    appendLineInternal("build", buildInfo(context))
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
                val appended = "\n${stamp()} [upload] $msg\n"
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
     * debug logs the user shares for analysis); "feedback" goes to the private
     * private developer channel by default; [public] must be false (feedback is never public)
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
                if (ctx != null) {
                    conn.setRequestProperty("X-Version", appVersion(ctx))
                    // Random per-install id: lets a reply find its way back to
                    // this device, and lets two reports be recognised as coming
                    // from the same device (see InstallId).
                    conn.setRequestProperty("X-Install", InstallId.get(ctx))
                    // Optional: the GitHub account linked from the feedback
                    // dialog. installId changes on reinstall, so this is what
                    // lets one person's reports be recognised after that.
                    GitHubAuth.login(ctx)?.let { conn.setRequestProperty("X-Github", it) }
                }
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

    // ─── Private auto-upload ────────────────────────────────────────

    /**
     * Redact anything that could carry a note title or body before a log leaves
     * the device. The logger already records mostly shapes/counts/booleans; the
     * few call sites that still embed free text are stripped here at the single
     * upload exit, so a missed call site cannot leak content.
     *
     * Kept fields: timestamps, tags, uuid8 stems, lengths, sizes, codes,
     * booleans, hash prefixes, exception class names.
     */
    internal fun sanitize(raw: String): String =
        raw.split("\n").joinToString("\n") { sanitizeLine(it) }

    private fun sanitizeLine(line: String): String {
        var out = line
        // Note path: notes/<slug>-<uuid8>.md -> keep only the uuid stem, the
        // slug is derived from the note title and must not travel up.
        out = out.replace(
            Regex("notes/[^/\\s]+?-([0-9a-f]{8})\\.md"),
            "notes/$1.md"
        )
        // Free-text fields that hold a body first line, API response, sync
        // message, or dialog on-screen text. body/msg/message/text run to the
        // end of the line (their value may contain spaces); lFirst/rFirst only
        // take the first token so the following structural fields survive.
        for (key in listOf("body", "msg", "message", "text")) {
            out = out.replace(Regex("$key=.*"), "$key=<redacted>")
        }
        for (key in listOf("lFirst", "rFirst")) {
            out = out.replace(Regex("$key=\\S+"), "$key=<redacted>")
        }
        // Inline JSON fragment (API response may hold email / name / repo).
        // Both braces are escaped: a bare closing brace is parsed as a
        // quantifier opener on the Android regex engine and throws
        // PatternSyntaxException, which would abort the whole sanitize.
        out = out.replace(Regex("\\{[^{}]*\\}"), "<json>")
        // URLs.
        out = out.replace(Regex("https?://\\S+"), "<url>")
        // Stack-trace frame: keep the class/method, drop the file:line path.
        out = out.replace(
            Regex("([\\w.$]+)\\([\\w.]+\\.(kt|java):\\d+\\)"),
            "$1"
        )
        return out
    }

    /** Keep at most this many auto logs per install, and drop anything older than this. */
    private const val AUTO_LOGS_MAX_KEEP = 10
    private const val AUTO_LOGS_MAX_AGE_MS = 30L * 24 * 60 * 60 * 1000
    private val AUTO_LOG_NAME_RE = Regex("""yournote-auto-(\d{8}-\d{6})-""")

    /**
     * Snapshot the current buffer, sanitize it, and commit it to the private
     * notes mirror under `logs/auto/<install>/`. Returns the readable GitHub
     * file URL on success, null on any failure. Never throws into the caller;
     * the sync hook calls this off the main thread and ignores a null result.
     */
    fun autoUpload(context: Context): String? {
        val ctx = context.applicationContext
        return try {
            val snapshot = text()
            if (snapshot.isBlank()) {
                event("auto-upload", "blank snapshot")
                return null
            }
            val session = GitHubAuth.notesSession(ctx)
            if (session == null) {
                event("auto-upload", "no notes session")
                return null
            }
            val install = InstallId.get(ctx)
            val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
            val rand = UUID.randomUUID().toString().replace("-", "").take(8)
            val filename = "yournote-auto-$stamp-$rand.log"
            val relPath = "${GitHubNotes.AUTO_LOG_DIR}/$install/$filename"
            val header = buildString {
                appendLine("== YourNote auto-uploaded log ==")
                appendLine("auto=true install=${install.take(8)} login=${session.login}")
                appendLine(buildInfo(ctx))
            }
            val body = header + sanitize(snapshot)
            // Step trace so a dropped upload can be read off the next log: the
            // previous build only logged the final outcome, so a failure before
            // the first network call left no evidence at all.
            event("auto-upload", "start install=${install.take(8)} login=${session.login}")

            val existing = runCatching {
                GitHubNotes.listAutoLogs(session.token, session.login, install)
            }.onFailure { e ->
                event("auto-upload", "list error ${e.javaClass.simpleName}: ${e.message}")
            }.getOrDefault(emptyList())
            val doomed = pruneCandidates(existing)

            val w = GitHubNotes.putAutoLog(
                session.token, session.login, relPath, body, "logs: auto-upload debug log"
            )
            if (!w.ok) {
                event("auto-upload", "save fail code=${w.httpCode}")
                return null
            }
            var delOk = true
            if (doomed.isNotEmpty()) {
                delOk = GitHubNotes.deleteAutoLogs(session.token, session.login, doomed)
            }
            event("auto-upload", "ok path=$relPath pruned=${doomed.size} delOk=$delOk")
            "https://github.com/${session.login}/${GitHubNotes.REPO_NAME}/blob/main/$relPath"
        } catch (e: Throwable) {
            event("auto-upload", "error ${e.javaClass.simpleName}: ${e.message}")
            null
        }
    }

    /**
     * Newest-first by filename stamp. Keep the newest [AUTO_LOGS_MAX_KEEP];
     * anything past the retention window is dropped even under the cap.
     */
    private fun pruneCandidates(entries: List<GitHubNotes.AutoLogEntry>): List<String> {
        val now = System.currentTimeMillis()
        val stamped: List<Pair<GitHubNotes.AutoLogEntry, Long>> = entries.mapNotNull { e ->
            val m = AUTO_LOG_NAME_RE.find(e.name) ?: return@mapNotNull null
            val ts = runCatching {
                SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).parse(m.groupValues[1])?.time
            }.getOrNull() ?: return@mapNotNull null
            e to ts
        }.sortedByDescending { it.second }
        val doomed = ArrayList<String>()
        for (idx in stamped.indices) {
            val (e, ts) = stamped[idx]
            if (idx >= AUTO_LOGS_MAX_KEEP || now - ts > AUTO_LOGS_MAX_AGE_MS) doomed += e.path
        }
        return doomed
    }

}
