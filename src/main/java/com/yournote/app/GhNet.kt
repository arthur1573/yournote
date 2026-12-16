package com.yournote.app

import android.content.Context

/**
 * Where GitHub requests go: github.com directly, or through the Pages
 * function in this repo when the direct route is unreachable.
 *
 * The function is a fixed two-host relay — /api/gh to api.github.com and
 * /api/go to github.com's two OAuth endpoints — and refuses everything
 * else, so it is not an open proxy. Tokens still travel over TLS to
 * Cloudflare before reaching GitHub, which is why this stays opt-in and off
 * by default: with the switch off nothing leaves the device except to
 * github.com itself.
 */
object GhNet {
    private const val PREFS = "yournote_settings"
    private const val KEY = "gh_proxy_enabled"

    private const val ORIGIN_API = "https://api.github.com"
    private const val ORIGIN_WEB = "https://github.com"
    private const val MIRROR = "https://yournote-apk.pages.dev/api"

    // Application context only; holding it for the process lifetime is safe
    // and keeps the URL helpers callable from static code paths that never
    // see an Activity.
    @Volatile
    private var app: Context? = null

    fun init(context: Context) {
        app = context.applicationContext
    }

    fun enabled(): Boolean {
        val ctx = app ?: return false
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY, false)
    }

    /** Base for every api.github.com call. */
    fun apiBase(): String = if (enabled()) "$MIRROR/gh" else ORIGIN_API

    /** Base for github.com's device-code and token endpoints. */
    fun webBase(): String = if (enabled()) "$MIRROR/go" else ORIGIN_WEB
}
