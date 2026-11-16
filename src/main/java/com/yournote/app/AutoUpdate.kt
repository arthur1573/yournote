package com.yournote.app

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Silent launch-time update check.
 *
 * Runs at most once every 24 h (a version-server hit on every cold start would
 * be wasteful), downloads the APK in the background, and hands the dialog a
 * ready file. Skipping a build is remembered so the same prompt cannot nag
 * twice.
 */
object AutoUpdate {

    private const val PREFS = "yournote_auto_update"
    private const val KEY_LAST_CHECK = "last_check_ms"
    private const val KEY_SKIP_CODE = "skip_version_code"
    /** Settings switch. On unless the user turns it off, which is how this
     *  behaved before there was a switch to find. */
    private const val KEY_ENABLED = "enabled"
    private const val INTERVAL_MS = 24L * 60 * 60 * 1000

    class Outcome(
        val file: File?,
        val versionCode: Int,
        val versionName: String,
        /** Install permission missing: the APK was not fetched. */
        val blocked: Boolean
    )

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_ENABLED, true)

    fun setEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    fun shouldCheck(context: Context): Boolean {
        if (!isEnabled(context)) return false
        val last = prefs(context).getLong(KEY_LAST_CHECK, 0L)
        return last <= 0L || System.currentTimeMillis() - last >= INTERVAL_MS
    }

    fun skipVersion(context: Context, versionCode: Int) {
        prefs(context).edit().putInt(KEY_SKIP_CODE, versionCode).apply()
    }

    /** Null means "nothing to do": up to date, offline, or a skipped build. */
    suspend fun run(
        context: Context,
        onProgress: (Long, Long) -> Unit = { _, _ -> }
    ): Outcome? = withContext(Dispatchers.IO) {
        val info = UpdateCheck.fetch() ?: return@withContext null
        prefs(context).edit().putLong(KEY_LAST_CHECK, System.currentTimeMillis()).apply()
        if (info.versionCode <= UpdateCheck.currentVersionCode(context)) return@withContext null
        if (prefs(context).getInt(KEY_SKIP_CODE, 0) == info.versionCode) return@withContext null
        if (!UpdateCheck.canInstall(context)) {
            // No install permission: don't burn bandwidth on a file we can't hand over.
            return@withContext Outcome(null, info.versionCode, info.versionName, true)
        }
        val file = UpdateCheck.downloadToCache(context, onProgress) ?: return@withContext null
        Outcome(file, info.versionCode, info.versionName, false)
    }
}
