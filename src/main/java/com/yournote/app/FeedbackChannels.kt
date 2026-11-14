package com.yournote.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.UUID

/**
 * A random id generated once per install.
 *
 * It exists for exactly one job: letting the server route a developer reply
 * back to the device that filed the feedback. It is a plain random UUID — no
 * hardware serial, no Android ID, no account — and clearing app data or
 * reinstalling produces a brand-new one, so it cannot follow a person across
 * installs.
 */
object InstallId {
    private const val PREFS = "yournote_identity"
    private const val KEY = "install_id"

    fun get(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val existing = prefs.getString(KEY, null)
        if (!existing.isNullOrBlank()) return existing
        val fresh = UUID.randomUUID().toString()
        prefs.edit().putString(KEY, fresh).apply()
        return fresh
    }
}

/** Developer replies delivered to this device ("站内信"). */
object Inbox {
    private const val BASE = "https://yournote-4v0.pages.dev/api/inbox"
    private const val PREFS = "yournote_inbox"
    private const val KEY_READ = "read_ids"
    private const val KEY_CACHE = "cache_json"
    private const val KEY_LAST = "last_check"

    /**
     * How long a fetched inbox stays good for. Opening the app and Settings
     * several times an hour should not turn into several requests to the
     * server; a developer reply being a few hours late is harmless.
     */
    private const val INTERVAL_MS = 6L * 60 * 60 * 1000

    data class Message(
        val id: String,
        val t: Long,
        val text: String,
        val feedbackId: String,
    )

    /**
     * Blocking network call — must run off the main thread. Returns an empty
     * list on any failure so the Settings screen never shows an error page
     * just because the network hiccuped.
     */
    fun fetch(context: Context): List<Message> = fetchRaw(context) ?: emptyList()

    /**
     * Inbox for display: served from disk unless the cache is older than
     * [INTERVAL_MS]. Call from a background dispatcher.
     *
     * A failed request never replaces the cache — otherwise a subway ride
     * would erase replies the user has not read yet.
     */
    fun cached(context: Context, force: Boolean = false): List<Message> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val last = prefs.getLong(KEY_LAST, 0L)
        val stored = decode(prefs.getString(KEY_CACHE, null))

        if (!force && stored != null && now - last < INTERVAL_MS) return stored

        val fresh = fetchRaw(context)
        if (fresh != null) {
            prefs.edit()
                .putString(KEY_CACHE, encode(fresh))
                .putLong(KEY_LAST, now)
                .apply()
            return fresh
        }
        return stored ?: emptyList()
    }

    /** Null means the request failed; an empty list means "no replies yet". */
    private fun fetchRaw(context: Context): List<Message>? {
        return try {
            val install = InstallId.get(context)
            val conn = URL("$BASE?install=$install").openConnection() as HttpURLConnection
            conn.requestMethod = "GET"
            conn.connectTimeout = 15_000
            conn.readTimeout = 25_000
            val code = conn.responseCode
            if (code !in 200..299) return null
            val body = (conn.inputStream ?: conn.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (body.isBlank()) return null
            val root = JSONObject(body)
            val items = root.optJSONArray("items") ?: return emptyList()
            val out = ArrayList<Message>(items.length())
            for (i in 0 until items.length()) {
                val o = items.optJSONObject(i) ?: continue
                out.add(
                    Message(
                        id = o.optString("id"),
                        t = o.optLong("t"),
                        text = o.optString("text"),
                        feedbackId = o.optString("feedbackId"),
                    )
                )
            }
            out
        } catch (e: Exception) {
            null
        }
    }

    private fun decode(json: String?): List<Message>? {
        if (json.isNullOrBlank()) return null
        return runCatching {
            val arr = JSONArray(json)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                Message(
                    id = o.optString("id"),
                    t = o.optLong("t"),
                    text = o.optString("text"),
                    feedbackId = o.optString("feedbackId"),
                )
            }
        }.getOrNull()
    }

    private fun encode(list: List<Message>): String {
        val arr = JSONArray()
        for (m in list) {
            arr.put(
                JSONObject()
                    .put("id", m.id)
                    .put("t", m.t)
                    .put("text", m.text)
                    .put("feedbackId", m.feedbackId)
            )
        }
        return arr.toString()
    }

    fun readIds(context: Context): Set<String> =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getStringSet(KEY_READ, emptySet())?.toSet() ?: emptySet()

    fun markRead(context: Context, ids: Collection<String>) {
        if (ids.isEmpty()) return
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val merged = prefs.getStringSet(KEY_READ, emptySet())?.toMutableSet() ?: mutableSetOf()
        merged.addAll(ids)
        prefs.edit().putStringSet(KEY_READ, merged).apply()
    }

    fun unreadCount(context: Context, messages: List<Message>): Int {
        val read = readIds(context)
        return messages.count { it.id !in read }
    }
}

/** Reads the build info the CI publishes next to the APK and compares versions. */
object UpdateCheck {
    private const val META_URL = "https://yournote-4v0.pages.dev/version.json"
    private const val APK_URL = "https://yournote-4v0.pages.dev/yournote-latest.apk"

    data class Info(val versionCode: Int, val versionName: String, val apk: String)

    fun downloadUrl(): String = "$APK_URL?v=${System.currentTimeMillis()}"

    /** Blocking — call from Dispatchers.IO. Null when the check cannot run. */
    fun fetch(): Info? {
        return try {
            val conn = URL(META_URL).openConnection() as HttpURLConnection
            conn.requestMethod = "GET"
            conn.connectTimeout = 12_000
            conn.readTimeout = 20_000
            conn.setRequestProperty("Cache-Control", "no-cache")
            val code = conn.responseCode
            if (code !in 200..299) return null
            val body = (conn.inputStream ?: conn.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (body.isBlank()) return null
            val o = JSONObject(body)
            Info(
                versionCode = o.optInt("versionCode", 0),
                versionName = o.optString("versionName"),
                apk = o.optString("apk"),
            )
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Download the APK into the app cache and report progress as it goes.
     *
     * Runs entirely in-app: no browser hand-off, no DownloadManager, no
     * notification to tap. Callers get (bytes, total) roughly every 512 KB;
     * total is -1 when the server sends no Content-Length.
     */
    suspend fun downloadToCache(
        context: Context,
        onProgress: (Long, Long) -> Unit
    ): File? = withContext(Dispatchers.IO) {
        try {
            val dir = File(context.cacheDir, "update").apply { mkdirs() }
            val target = File(dir, "yournote-update.apk")
            val conn = URL(downloadUrl()).openConnection() as HttpURLConnection
            conn.requestMethod = "GET"
            conn.connectTimeout = 15_000
            conn.readTimeout = 60_000
            conn.instanceFollowRedirects = true
            val code = conn.responseCode
            if (code !in 200..299) return@withContext null
            val total = conn.contentLengthLong
            conn.inputStream.use { input ->
                FileOutputStream(target).use { out ->
                    val buf = ByteArray(256 * 1024)
                    var read = 0L
                    var lastEmit = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        read += n
                        if (read - lastEmit >= 512 * 1024) {
                            lastEmit = read
                            onProgress(read, total)
                        }
                    }
                    out.flush()
                    onProgress(read, total)
                }
            }
            target
        } catch (e: Exception) {
            null
        }
    }

    /** Human-readable byte size for the progress line. */
    fun sizeText(bytes: Long): String {
        if (bytes <= 0) return "0 B"
        val kb = bytes / 1024.0
        return if (kb < 1024) {
            String.format(Locale.US, "%.0f KB", kb)
        } else {
            String.format(Locale.US, "%.1f MB", kb / 1024.0)
        }
    }

    /** Whether Android will let this app hand an APK to the installer. */
    fun canInstall(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return true
        return context.packageManager.canRequestPackageInstalls()
    }

    /** Opens the per-app "install unknown apps" switch. */
    fun openInstallSettings(context: Context) {
        runCatching {
            context.startActivity(
                Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    /** Hand the downloaded APK to the system installer. */
    fun installApk(context: Context, file: File): Boolean {
        return try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            context.startActivity(
                Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
            true
        } catch (e: Exception) {
            false
        }
    }

    /** The installed build's versionCode (the same number Gradle bakes in). */
    fun currentVersionCode(context: Context): Int {
        return try {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                info.longVersionCode.toInt()
            } else {
                @Suppress("DEPRECATION")
                info.versionCode
            }
        } catch (e: Exception) {
            0
        }
    }
}
