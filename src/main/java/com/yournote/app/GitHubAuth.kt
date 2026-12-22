package com.yournote.app

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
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
    // Note sync keeps the token, because it has to create and write a
    // repository. Feedback never does, so its token is thrown away on use.
    private const val KEY_NOTES_TOKEN = "github_notes_token"
    private const val KEY_NOTES_LOGIN = "github_notes_login"
    // Only present when the OAuth app issues expiring tokens; that is exactly
    // the case where a stored login would otherwise silently stop working.
    private const val KEY_NOTES_REFRESH = "github_notes_refresh"
    // Which sign-in produced the stored token, so the settings row can say so.
    private const val KEY_NOTES_METHOD = "github_notes_method"

    /** Token came from the browser (device flow) approval. */
    const val METHOD_OAUTH = "oauth"

    /** Token was pasted by the user: a classic PAT with no expiry. */
    const val METHOD_TOKEN = "token"

    /** Feedback: the profile name and nothing else. */
    const val SCOPE_PROFILE = "read:user"

    /** Note sync: create the user's repository and commit notes into it. */
    const val SCOPE_REPO = "repo"

    /**
     * Where a classic token is created, with the repo scope pre-ticked and a
     * note of what it is for. GitHub still has to be reachable to open it.
     */
    const val TOKEN_PAGE_URL = "https://github.com/settings/tokens/new?scopes=repo&description=YourNote"

    // Endpoints follow the same switch as the sync calls: with the relay on,
    // sign-in also stops depending on github.com being reachable directly.
    private val DEVICE_CODE_URL: String get() = GhNet.webBase() + "/login/device/code"
    private val TOKEN_URL: String get() = GhNet.webBase() + "/login/oauth/access_token"
    private val USER_URL: String get() = GhNet.apiBase() + "/user"

    data class DeviceCode(
        val deviceCode: String,
        val userCode: String,
        val verifyUrl: String,
        val intervalSeconds: Int,
    )

    /** An approved device-flow login plus the token it produced. */
    data class Session(
        val token: String,
        val login: String,
        /** Renews [token] without a new browser round-trip, when GitHub gave us one. */
        val refreshToken: String? = null,
        /** How this token was obtained: [METHOD_OAUTH] or [METHOD_TOKEN]. */
        val method: String = METHOD_OAUTH
    )

    /** The GitHub login already linked on this device, or null. */
    fun login(context: Context): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_LOGIN, null)
            ?.takeIf { it.isNotBlank() }

    /**
     * The stored note-sync login as an observable value.
     *
     * Screens used to hold their own `remember { notesSession(context) }`
     * snapshot: signing in from one dialog left every other surface reading
     * the value captured when it was first composed, so the account row kept
     * saying "not signed in" while syncing already worked. One flow, updated
     * on every save / refresh / logout, keeps them all honest.
     */
    private val liveSession = MutableStateFlow<Session?>(null)

    fun observeSession(context: Context): StateFlow<Session?> {
        // Seed once; never overwrite a session a sign-in just wrote.
        if (liveSession.value == null) {
            notesSession(context)?.let { liveSession.value = it }
        }
        return liveSession
    }

    fun save(context: Context, login: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_LOGIN, login).apply()
    }

    fun logout(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().remove(KEY_LOGIN).apply()
    }

    /** Read the session straight from preferences. Synchronous and IO-free:
     *  safe to call on the main thread. The vault file fallback lives in
     *  [restoreSessionFromVault], which runs off the main thread at startup. */
    fun notesSession(context: Context): Session? =
        sessionFromPrefs(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE))

    private fun sessionFromPrefs(p: SharedPreferences): Session? {
        val token = p.getString(KEY_NOTES_TOKEN, null)?.takeIf { it.isNotBlank() }
        val login = p.getString(KEY_NOTES_LOGIN, null)?.takeIf { it.isNotBlank() }
        if (token == null || login == null) return null
        val refresh = p.getString(KEY_NOTES_REFRESH, null)?.takeIf { it.isNotBlank() }
        val method = p.getString(KEY_NOTES_METHOD, null) ?: METHOD_OAUTH
        return Session(token, login, refresh, method)
    }

    /**
     * Startup-only fallback: if preferences are empty but the vault still
     * holds a session (interrupted install wiped the prefs file), restore it
     * off the main thread and write it back into preferences. Runs on IO;
     * callers on the main thread should read [notesSession] instead.
     */
    suspend fun restoreSessionFromVault(context: Context): Session? =
        withContext(Dispatchers.IO) {
            val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            sessionFromPrefs(p)?.let { return@withContext it }
            val saved = SessionVault.read(context) ?: return@withContext null
            val vToken = saved.optString("token")
            val vLogin = saved.optString("login")
            val vRefresh = saved.optString("refresh").takeIf { it.isNotBlank() }
            val vMethod = saved.optString("method").takeIf { it.isNotBlank() } ?: METHOD_OAUTH
            p.edit()
                .putString(KEY_NOTES_TOKEN, vToken)
                .putString(KEY_NOTES_LOGIN, vLogin)
                .putString(KEY_NOTES_REFRESH, vRefresh)
                .putString(KEY_NOTES_METHOD, vMethod)
                .commit()
            DebugLog.log("auth", "restored from vault login=$vLogin refresh=" + (vRefresh != null))
            val restored = Session(vToken, vLogin, vRefresh, vMethod)
            liveSession.value = restored
            restored
        }

    fun saveNotesSession(context: Context, session: Session) {
        // commit, not apply: installing an APK force-stops this process, and a
        // credential that is still queued for the disk write is simply lost.
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_NOTES_TOKEN, session.token)
            .putString(KEY_NOTES_LOGIN, session.login)
            .putString(KEY_NOTES_REFRESH, session.refreshToken)
            .putString(KEY_NOTES_METHOD, session.method)
            .commit()
        // Mirrored outside SharedPreferences so an interrupted install cannot
        // take the login with it.
        SessionVault.write(
            context,
            JSONObject()
                .put("token", session.token)
                .put("login", session.login)
                .put("refresh", session.refreshToken ?: "")
                .put("method", session.method)
                .toString()
        )
        liveSession.value = session
        DebugLog.log("auth", "saved login=${session.login} refresh=" + (session.refreshToken != null))
    }

    fun logoutNotes(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_NOTES_TOKEN).remove(KEY_NOTES_LOGIN).remove(KEY_NOTES_REFRESH)
            .remove(KEY_NOTES_METHOD)
            .commit()
        // The index outlives the credentials unless it is dropped here, which
        // left signed-out users still looking at the previous account's cloud
        // notes as "not downloaded".
        SyncIndex.clear(context)
        // Queued cloud deletions belong to the account being signed out; keeping
        // them would delete someone else's files after the next sign-in.
        PendingCloudDeletes.clear(context)
        SessionVault.clear(context)
        liveSession.value = null
        DebugLog.log("auth", "cleared (index dropped)")
    }

    /**
     * Trade a stored refresh token for a fresh access token, blocking; call
     * from IO. Returns null when GitHub gave us no refresh token at login, or
     * when the refresh itself is rejected — the caller then knows the login is
     * genuinely gone and can clear it.
     */
    fun refreshSession(context: Context, session: Session): Session? {
        val refresh = session.refreshToken ?: run {
            DebugLog.event("auth", "refresh skipped: no refresh token stored")
            return null
        }
        val body = postForm(
            TOKEN_URL, mapOf(
                "client_id" to CLIENT_ID,
                "grant_type" to "refresh_token",
                "refresh_token" to refresh,
            )
        ) ?: run {
            DebugLog.event("auth", "refresh failed: no response from GitHub")
            return null
        }
        val o = runCatching { JSONObject(body) }.getOrNull() ?: run {
            DebugLog.event("auth", "refresh failed: unparsable body $body")
            return null
        }
        val token = o.optString("access_token")
        if (token.isBlank()) {
            // GitHub answers the reason verbatim ("bad_refresh_token",
            // "incorrect_client_credentials", ...); keep it, a bare "refresh
            // failed" cannot be told apart from a revoked authorization.
            DebugLog.event("auth", "refresh rejected body=$body")
            return null
        }
        val next = Session(
            token,
            session.login,
            o.optString("refresh_token").takeIf { it.isNotBlank() } ?: refresh,
            session.method
        )
        saveNotesSession(context, next)
        return next
    }

    /** Result of a pasted-token sign-in: the saved session, or GitHub's raw refusal. */
    data class PatLogin(val session: Session?, val error: String?)

    /**
     * Sign in with a pasted personal access token, blocking; call from IO.
     *
     * The device flow ties the token to this OAuth app, and GitHub can expire
     * or revoke it without warning — which is exactly how a working mirror
     * turns into a 401 the next morning. A classic PAT created with
     * "No expiration" carries no expiry of its own, so a pasted one keeps the
     * note repository signed in until the user deletes it in GitHub settings.
     *
     * [error] is the raw answer from /user so the caller can put it in the
     * dialog and the log verbatim instead of guessing at a cause.
     */
    fun patLogin(context: Context, raw: String): PatLogin {
        val token = raw.trim()
        if (token.length < 20) return PatLogin(null, "token too short (${token.length})")
        val (code, body) = userCheck(token)
        if (code !in 200..299) {
            DebugLog.event("auth", "pat rejected code=$code $body")
            return PatLogin(null, "HTTP $code $body")
        }
        val login = runCatching { JSONObject(body).optString("login") }.getOrNull().orEmpty()
        if (login.isBlank()) {
            DebugLog.event("auth", "pat rejected: no login in /user body=$body")
            return PatLogin(null, "no login in /user: $body")
        }
        // A fine-grained token can pass /user and still be refused on the
        // repo, which used to look like "token login worked but sync 401s".
        // Ask the repo itself before declaring success.
        val repoCode = repoCheck(token, login)
        if (repoCode !in 200..299 && repoCode != 404) {
            DebugLog.event("auth", "pat repo check login=$login code=$repoCode")
            return PatLogin(
                null,
                "token works for /user but the notes repo answered HTTP $repoCode" +
                    " (scope must include repo)"
            )
        }
        val session = Session(token, login, null, METHOD_TOKEN)
        saveNotesSession(context, session)
        // The identity name is what the feedback dialog and log header show;
        // a token sign-in is still a sign-in, so record it there too.
        save(context, login)
        // A pasted PAT has no refresh token and needs none: logging the length
        // is enough to tell one login from another without writing the secret.
        // Read the value back: "saved but the next launch says signed out"
        // means the write, not the token, is what failed.
        val reread = notesSession(context)
        DebugLog.event(
            "auth",
            "pat saved login=$login len=${token.length} reread=" + (reread?.login ?: "absent")
        )
        return PatLogin(session, null)
    }

    /** Status of the notes repo for this token; 404 means "not created yet",
     *  which is fine because sync creates it on first push. */
    private fun repoCheck(token: String, login: String): Int = try {
        val conn = URL("https://api.github.com/repos/$login/${GitHubNotes.REPO_NAME}").openConnection() as HttpURLConnection
        conn.requestMethod = "GET"
        conn.connectTimeout = 15_000
        conn.readTimeout = 20_000
        conn.setRequestProperty("Accept", "application/vnd.github+json")
        conn.setRequestProperty("Authorization", "Bearer $token")
        conn.setRequestProperty("User-Agent", "yournote-android")
        conn.responseCode
    } catch (e: Exception) {
        -1
    }

    /** GET /user with a candidate token; returns the status and the body it came with. */
    private fun userCheck(token: String): Pair<Int, String> = try {
        val conn = URL(USER_URL).openConnection() as HttpURLConnection
        conn.requestMethod = "GET"
        conn.connectTimeout = 15_000
        conn.readTimeout = 25_000
        conn.setRequestProperty("Accept", "application/vnd.github+json")
        conn.setRequestProperty("Authorization", "Bearer $token")
        conn.setRequestProperty("User-Agent", "yournote-android")
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty().trim()
        code to text
    } catch (e: Exception) {
        -1 to (e.javaClass.simpleName + ": " + (e.message ?: ""))
    }

    /**
     * Step 1 — ask GitHub for a code pair. Blocking; call from IO.
     * Returns null when the network or the request shape fails.
     *
     * `scope` decides what the resulting token can do: feedback only needs the
     * profile (`read:user`), while note sync must create and write a repository
     * (`repo`). Asking for `repo` in the feedback dialog would hand a write
     * token to a feature that never needs one, so the two flows stay separate.
     */
    fun requestDeviceCode(scope: String = SCOPE_PROFILE): DeviceCode? {
        val body = postForm(DEVICE_CODE_URL, mapOf(
            "client_id" to CLIENT_ID,
            "scope" to scope,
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
     * call from IO. Keeps the access token, which the note-sync flow needs in
     * order to create the repository and push into it.
     */
    fun awaitSession(device: DeviceCode, timeoutMillis: Long = 15 * 60 * 1000L): Session? {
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
                if (login.isBlank()) return null
                return Session(
                    token, login,
                    o.optString("refresh_token").takeIf { it.isNotBlank() },
                    METHOD_OAUTH
                )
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

    /**
     * Feedback-only helper: the login name, token thrown away. Nothing that
     * files a bug report ever needs repository access.
     */
    fun awaitLogin(device: DeviceCode, timeoutMillis: Long = 15 * 60 * 1000L): String? =
        awaitSession(device, timeoutMillis)?.login

    /** Opens GitHub's verification page. False when no browser accepted it. */
    fun openVerification(context: Context, url: String): Boolean = try {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(url))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        true
    } catch (e: Exception) {
        false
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
