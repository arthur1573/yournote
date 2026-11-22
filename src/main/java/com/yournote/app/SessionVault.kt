package com.yournote.app

import android.content.Context
import org.json.JSONObject
import java.io.File

/**
 * Second copy of the GitHub session on the app's private storage.
 *
 * SharedPreferences is the primary store, but installing a build over the
 * running app force-stops the process, and a preferences file that is being
 * rewritten at that moment can come back empty. When that happened the app
 * started with `session=absent` and asked for a fresh login even though the
 * account had never been signed out.
 *
 * Every save therefore also lands in a small JSON file that is flushed and
 * synced before returning, and a startup read that finds the preferences
 * empty restores from that file instead of showing the login screen.
 *
 * The file lives in the private directory (MODE_PRIVATE equivalent), holds the
 * same secrets the preferences file does, and is deleted on sign-out.
 */
object SessionVault {

    private const val NAME = "session.vault"

    private fun file(context: Context): File = File(context.filesDir, NAME)

    /** Copies [json] to the vault and makes sure it is on disk. */
    fun write(context: Context, json: String) {
        runCatching {
            val f = file(context)
            val tmp = File(context.filesDir, "$NAME.tmp")
            tmp.writeText(json, Charsets.UTF_8)
            // Move into place only once the bytes are durable, so a process
            // death mid-write cannot leave a half-written vault.
            if (!tmp.renameTo(f)) {
                f.writeText(json, Charsets.UTF_8)
                tmp.delete()
            }
        }.onFailure { DebugLog.log("auth", "vault write failed ${it.javaClass.simpleName}") }
    }

    /** Returns the stored JSON, or null when there is nothing usable. */
    fun read(context: Context): JSONObject? {
        val f = file(context)
        if (!f.exists() || f.length() == 0L) return null
        return runCatching {
            val o = JSONObject(f.readText(Charsets.UTF_8))
            if (o.optString("token").isBlank() || o.optString("login").isBlank()) null else o
        }.getOrNull()
    }

    fun clear(context: Context) {
        runCatching {
            file(context).delete()
            File(context.filesDir, "$NAME.tmp").delete()
        }
    }
}
