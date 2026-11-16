package com.yournote.app

import android.app.Application
import android.content.Context
import android.util.Log
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Earliest crash-capture point: installs a default uncaught exception handler
 *  in attachBaseContext, so crashes before MainActivity.onCreate (theme inflate,
 *  edge-to-edge, etc.) are also captured. The crash is written to BOTH:
 *   1. app-private filesDir/crash-*.txt  (always writable, no permission)
 *   2. MediaStore.Downloads/crash-*.log  (existing DebugLog path)
 *
 *  Files in app-private dir are reachable via:
 *    Android/data/com.yournote.app/files/
 */
class YourNoteApp : Application() {
    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(base)
        installEarlyCrashHandler(base)
    }

    override fun onCreate() {
        super.onCreate()
        // The GitHub endpoint helpers need a process-wide context; they hold
        // the application context, never an Activity.
        GhNet.init(this)
        // Idempotent: one repeating alarm, refreshed on every cold start.
        InboxWatcher.schedule(this)
    }

    private fun installEarlyCrashHandler(ctx: Context) {
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val sw = StringWriter()
                throwable.printStackTrace(PrintWriter(sw))
                val msg = "EARLY-CRASH thread=${thread.name}\n$sw"
                Log.e("YourNoteApp", msg)

                // 1) app-private filesDir (always writable)
                try {
                    val dir = File(ctx.filesDir, "crashes")
                    dir.mkdirs()
                    val name = "crash-" + SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US)
                        .format(Date()) + ".txt"
                    File(dir, name).writeText(msg)
                } catch (_: Throwable) {}

                // 2) also try DebugLog's MediaStore path (best effort)
                try { DebugLog.installCrashHandler(ctx) } catch (_: Throwable) {}
            } catch (_: Throwable) {
            } finally {
                prev?.uncaughtException(thread, throwable)
            }
        }
    }
}
