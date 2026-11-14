package com.yournote.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * GitHub identity for feedback, via the OAuth **device flow**.
 *
 * The device flow exists for exactly this situation: an app distributed as an
 * APK cannot keep a client secret, and GitHub's web flow needs one on the
 * server side. Instead the app asks GitHub for a short code, the user types it
 * into their own browser, and the app polls until the token appears. The only
 * thing shipped in the binary is the public client id.
 *
 * Scope is `read:user` — the profile name and nothing else. We keep the login
 * name so a feedback report can carry it, then discard the token: nothing here
 * can read repositories, and nothing survives beyond the name.
 */
object GitHubAuth {
    /** Public client id of the "YourNote" OAuth app. Safe to ship. */
    private const val CLIENT_ID = "Ov23liNLRVrtsqERDehi"

    private const val PREFS = "yournote_identity"
    private const val KEY_LOGIN = "github_login"

    private const val DEVICE_CODE_URL = "https://github.com/login/device/code"
    private const val TOKEN_URL = "https://github.com/login/oauth/access_token"
    private const val USER_URL = "https://api.github.com/user"

    data class DeviceCode(
        val deviceCode: String,
        val userCode: String,
        val verifyUrl: String,
        val intervalSeconds: Int,
    )

    /** The GitHub login already linked on this device, or null. */
    fun login(context: Context): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_LOGIN, null)
            ?.takeIf { it.isNotBlank() }

    fun save(context: Context, login: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_LOGIN, login).apply()
    }

    fun logout(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().remove(KEY_LOGIN).apply()
    }

    /**
     * Step 1 — ask GitHub for a code pair. Blocking; call from IO.
     * Returns null when the network or the request shape fails.
     */
    fun requestDeviceCode(): DeviceCode? {
        val body = postForm(DEVICE_CODE_URL, mapOf(
            "client_id" to CLIENT_ID,
            "scope" to "read:user",
        )) ?: return null
        return try {
            val o = JSONObject(body)
            val code = o.optString("device_code")
            val user = o.optString("user_code")
            val uri = o.optString("verification_uri")
            if (code.isBlank() || user.isBlank() || uri.isBlank()) return null
            DeviceCode(
                deviceCode = code,
                userCode = user,
                verifyUrl = uri,
                intervalSeconds = o.optInt("interval", 5),
            )
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Step 2 — poll until the user approves (or the code expires). Blocking;
     * call from IO. Returns the GitHub login, or null on denial/timeout.
     */
    fun awaitLogin(device: DeviceCode, timeoutMillis: Long = 15 * 60 * 1000L): String? {
        val deadline = System.currentTimeMillis() + timeoutMillis
        var interval = device.intervalSeconds.coerceAtLeast(5)
        while (System.currentTimeMillis() < deadline) {
            Thread.sleep(interval * 1000L)
            val body = postForm(TOKEN_URL, mapOf(
                "client_id" to CLIENT_ID,
                "device_code" to device.deviceCode,
                "grant_type" to "urn:ietf:params:oauth:grant-type:device_code",
            )) ?: continue
            val o = runCatching { JSONObject(body) }.getOrNull() ?: continue
            val token = o.optString("access_token")
            if (token.isNotBlank()) {
                val login = fetchLogin(token) ?: return null
                return login.ifBlank { null }
            }
            when (o.optString("error")) {
                "authorization_pending" -> Unit
                "slow_down" -> interval += 5
                "expired_token", "access_denied" -> return null
                else -> Unit
            }
        }
        return null
    }

    /** Opens GitHub's verification page in whatever browser the user has. */
    fun openVerification(context: Context, url: String) {
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(url))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    private fun fetchLogin(token: String): String? = try {
        val conn = URL(USER_URL).openConnection() as HttpURLConnection
        conn.requestMethod = "GET"
        conn.connectTimeout = 15_000
        conn.readTimeout = 25_000
        conn.setRequestProperty("Accept", "application/vnd.github+json")
        conn.setRequestProperty("Authorization", "Bearer $token")
        conn.setRequestProperty("User-Agent", "yournote-android")
        if (conn.responseCode !in 200..299) null
        else {
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            JSONObject(body).optString("login")
        }
    } catch (e: Exception) {
        null
    }

    private fun postForm(url: String, fields: Map<String, String>): String? = try {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.doOutput = true
        conn.connectTimeout = 15_000
        conn.readTimeout = 30_000
        conn.setRequestProperty("Accept", "application/json")
        conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
        val payload = fields.entries.joinToString("&") { (k, v) -> "$k=${Uri.encode(v)}" }
        conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
        val code = conn.responseCode
        val body = (conn.inputStream ?: conn.errorStream)
            ?.bufferedReader()?.use { it.readText() }.orEmpty()
        // GitHub signals "waiting for approval" with a 4xx body, so the body
        // matters even on a non-2xx status.
        if (body.isBlank()) null else body
    } catch (e: Exception) {
        null
    }
}
