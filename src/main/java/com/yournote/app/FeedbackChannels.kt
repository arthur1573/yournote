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
    private const val BASE = "https://yournote-apk.pages.dev/api/inbox"
    private const val PREFS = "yournote_inbox"
    private const val KEY_READ = "read_ids"
    private const val KEY_CACHE = "cache_json"
    private const val KEY_LAST = "last_check"
    private const val KEY_VERSION = "seen_version"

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

    /** Cap on stored history. Older entries fall off; this is a message list, not an archive. */
    private const val MAX_HISTORY = 100

    /**
     * Local copy only, no network — returns in microseconds so the settings
     * list can paint before anything is fetched. This is what makes opening
     * the inbox instant instead of waiting on a request.
     */
    fun history(context: Context): List<Message> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return decode(prefs.getString(KEY_CACHE, null)) ?: emptyList()
    }

    /**
     * Fetch and *merge* into the stored history instead of replacing it.
     *
     * The server only serves what it still keeps; replacing the cache meant
     * any message it stopped returning disappeared from the phone too. Merging
     * by id turns the local copy into the archive, so history survives no
     * matter what the server prunes. Returns the merged list (the stored copy
     * unchanged when the request fails).
     */
    fun refresh(context: Context, force: Boolean = false): List<Message> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val stored = decode(prefs.getString(KEY_CACHE, null)) ?: emptyList()
        val last = prefs.getLong(KEY_LAST, 0L)
        // Same six-hour window as before: reopening the app several times an
        // hour must not turn into several requests. History is shown in the
        // meantime, so nothing looks stale while the window is open.
        if (!force && stored.isNotEmpty() && System.currentTimeMillis() - last < INTERVAL_MS) {
            return stored
        }
        val fresh = fetchRaw(context) ?: return stored
        val merged = (stored + fresh)
            .groupBy { it.id }
            .mapNotNull { (_, v) -> v.maxByOrNull { it.t } }
            .sortedByDescending { it.t }
            .take(MAX_HISTORY)
        prefs.edit()
            .putString(KEY_CACHE, encode(merged))
            .putLong(KEY_LAST, System.currentTimeMillis())
            .apply()
        return merged
    }

    /**
     * Refresh that ignores the six-hour window once after an upgrade.
     *
     * The release note for the new build lands after the app is already
     * installed, so a phone that fetched its inbox an hour ago would sit on the
     * old cache and never show it. Stamping the versionCode makes exactly the
     * first refresh after each install a forced one.
     */
    fun refreshAfterUpgrade(context: Context, force: Boolean = false): List<Message> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val code = UpdateCheck.currentVersionCode(context)
        val seen = prefs.getInt(KEY_VERSION, 0)
        // A page the user deliberately opened always fetches: the six-hour
        // window is there to keep background refreshes cheap, not to hide a
        // release note the user is looking for right now.
        if (!force && code > 0 && seen == code) return refresh(context)
        val before = prefs.getLong(KEY_LAST, 0L)
        val list = refresh(context, force = true)
        val after = prefs.getLong(KEY_LAST, 0L)
        // Stamp the version only when the request really landed. Recording it
        // after a failed fetch made the release note for this build invisible
        // until the next upgrade.
        if (code > 0 && after != before) prefs.edit().putInt(KEY_VERSION, code).apply()
        return list
    }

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

/** Public feedback board: items the user opted to share, anonymous on display. */
object PublicBoard {
    private const val BASE = "https://yournote-apk.pages.dev/api/feedback/public"
    private const val REPLY_URL = "https://yournote-apk.pages.dev/api/feedback/reply"

    data class Item(
        val id: String,
        val t: Long,
        val text: String,
        val reply: String = "",
        val replyT: Long = 0L,
    )

    /** Blocking network call — must run off the main thread. Empty on failure. */
    fun fetch(): List<Item> = runCatching { fetchRaw() }.getOrElse { emptyList() }

    private fun fetchRaw(): List<Item> {
        val list = try {
            val conn = URL(BASE).openConnection() as HttpURLConnection
            conn.requestMethod = "GET"
            conn.connectTimeout = 15_000
            conn.readTimeout = 25_000
            if (conn.responseCode !in 200..299) return emptyList()
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            if (body.isBlank()) return emptyList()
            JSONArray(body)
        } catch (e: Exception) {
            return emptyList()
        }

        val out = ArrayList<Item>(list.length())
        for (i in 0 until list.length()) {
            val o = list.optJSONObject(i) ?: continue
            val id = o.optString("id")
            if (id.isBlank()) continue
            // optString turns a JSON null into the literal "null"; treat it as
            // empty so a feedback with no author reply does not render a card.
            val reply = if (o.isNull("reply")) "" else o.optString("reply")
            val replyT = if (o.isNull("replyT")) 0L else o.optLong("replyT")
            out.add(
                Item(
                    id = id,
                    t = o.optLong("t"),
                    text = fetchBody(id),
                    reply = reply,
                    replyT = replyT,
                )
            )
        }
        return out.sortedByDescending { it.t }
    }

    /** Per-item body; a single failure only blanks that card, like the web board. */
    private fun fetchBody(id: String): String {
        return try {
            val conn = URL("$BASE/${java.net.URLEncoder.encode(id, "UTF-8")}")
                .openConnection() as HttpURLConnection
            conn.requestMethod = "GET"
            conn.connectTimeout = 12_000
            conn.readTimeout = 20_000
            if (conn.responseCode !in 200..299) return ""
            conn.inputStream.bufferedReader().use { it.readText().trim() }
        } catch (e: Exception) {
            ""
        }
    }

    /**
     * Admin-only: post (or clear, when [text] is blank) the developer reply
     * attached to a feedback item. Returns true on a 2xx. The admin token is
     * sent over TLS and is not persisted here.
     */
    fun reply(target: String, text: String, adminToken: String): Boolean {
        return try {
            val conn = URL(REPLY_URL).openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            if (adminToken.isNotBlank()) conn.setRequestProperty("X-Admin-Token", adminToken)
            conn.connectTimeout = 15_000
            conn.readTimeout = 25_000
            val payload = JSONObject()
                .put("target", target)
                .put("text", text.trim())
                .toString()
            conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
            conn.responseCode in 200..299
        } catch (e: Exception) {
            false
        }
    }
}

/** Reads the build info the CI publishes next to the APK and compares versions. */
object UpdateCheck {
    private const val META_URL = "https://yournote-apk.pages.dev/version.json"

    // Mirrors, tried in order. The first two live on the Pages deployment (a
    // direct static file, then a 302 into R2); the third skips Pages entirely.
    // When the Pages edge truncates the binary — the failure that made
    // "check for updates" stall — the R2 host is the one that still works.
    private const val APK_PAGES = "https://yournote-apk.pages.dev/yournote-latest.apk"
    private const val APK_PAGES_VIA_R2 = "https://yournote-apk.pages.dev/api/dl-r2"
    private const val R2_PUBLIC = "https://pub-a307354ef46d491a977537361a335951.r2.dev"

    data class Info(
        val versionCode: Int,
        val versionName: String,
        val apk: String,
        val size: Long,
        val sha256: String
    )

    /** Last successful check, so the downloader can pick the hashed R2 name. */
    @Volatile
    private var lastInfo: Info? = null

    fun downloadUrl(): String = downloadUrls(lastInfo).first()

    /** Ordered mirror list. The timestamp defeats any cached copy on the way. */
    fun downloadUrls(info: Info?): List<String> {
        val ts = System.currentTimeMillis()
        val out = ArrayList<String>(3)
        out.add("$APK_PAGES?v=$ts")
        out.add("$APK_PAGES_VIA_R2?v=$ts")
        val apk = info?.apk.orEmpty()
        if (apk.isNotBlank()) out.add("$R2_PUBLIC/$apk?v=$ts")
        return out
    }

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
            val info = Info(
                versionCode = o.optInt("versionCode", 0),
                versionName = o.optString("versionName"),
                apk = o.optString("apk"),
                size = o.optLong("size", -1),
                sha256 = o.optString("sha256")
            )
            lastInfo = info
            info
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Download the APK into the app cache and report progress as it goes.
     *
     * Segmented and resumable: four range requests in parallel, each keeping
     * its own part file, so a dead connection continues from what already
     * landed instead of restarting at zero. Mirrors rotate per attempt.
     * Callers get (bytes, total) roughly every 512 KB.
     */
    suspend fun downloadToCache(
        context: Context,
        onProgress: (Long, Long) -> Unit
    ): File? {
        val info = lastInfo
        return ApkDownloader.download(
            context = context,
            urls = downloadUrls(info),
            expectedSize = info?.size ?: -1L,
            expectedSha256 = info?.sha256.orEmpty(),
            onProgress = onProgress
        )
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
