package com.yournote.app

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Built-in source: the Gmail inbox, read through the Cloudflare relay.
 *
 * The device never holds a Google client secret, refresh token, or app password.
 * The edge function owns the pre-seeded OAuth refresh token and returns the
 * recent messages as feed articles. The virtual routing key [URL] is an internal
 * dedupe key only — it is never shown in the subscription list or written into
 * an imported note.
 */
object GmailFeed {

    const val TITLE = "Gmail"
    const val URL = "gmail://inbox"

    private const val BASE = "https://yournote-apk.pages.dev/api/gmail"
    private const val TIMEOUT_MS = 12_000

    /** True when [url] is the built-in Gmail source. */
    fun matches(url: String): Boolean =
        url.trim().equals(URL, ignoreCase = true)

    fun fetch(authToken: String? = null): FeedFetcher.ParsedFeed {
        val text = request("GET", "messages", null, authToken)
        val json = runCatching { JSONObject(text) }.getOrElse {
            throw FeedFetcher.FeedException("Gmail 返回内容无法解析")
        }
        json.optString("error").takeIf { it.isNotBlank() }?.let { err ->
            throw FeedFetcher.FeedException(describeError(err))
        }

        val arr = json.optJSONArray("articles") ?: JSONArray()
        val articles = buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val title = o.optString("title").trim().ifBlank { TITLE }
                val summary = o.optString("summary")
                // Verification codes are still detected on-device; the relay
                // returns only From/Date/snippet metadata.
                val codes = CodeExtractor.extractCodes("$title $summary")
                val finalSummary = if (codes.isNotEmpty()) {
                    "$summary\n\n验证码：${codes.joinToString(", ") { it.code }}"
                } else {
                    summary
                }
                add(
                    FeedArticle(
                        title = title,
                        link = o.optString("link"),
                        summary = finalSummary,
                        contentHtml = o.optString("contentHtml")
                    )
                )
            }
        }
        return FeedFetcher.ParsedFeed(TITLE, articles)
    }

    // ── HTTP plumbing ────────────────────────────────────────────────

    private fun request(method: String, path: String, body: String?, authToken: String? = null): String {
        val url = "$BASE/$path"
        val conn = try {
            URL(url).openConnection() as HttpURLConnection
        } catch (e: Exception) {
            throw FeedFetcher.FeedException("地址格式不正确：$url")
        }
        conn.connectTimeout = TIMEOUT_MS
        conn.readTimeout = TIMEOUT_MS
        conn.requestMethod = method
        conn.setRequestProperty("Accept", "application/json")
        // Relay gate: the existing note-sync GitHub session token, if present.
        // The relay rejects an unknown or missing token with 403.
        authToken?.takeIf { it.isNotBlank() }?.let {
            conn.setRequestProperty("Authorization", "Bearer $it")
        }
        if (body != null) {
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            conn.doOutput = true
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
        }
        try {
            val code = conn.responseCode
            val stream = if (code >= 400) conn.errorStream else conn.inputStream
            val text = stream.use { it?.readBytes()?.toString(Charsets.UTF_8) } ?: ""
            if (code >= 500 && text.isBlank()) {
                throw FeedFetcher.FeedException("Gmail 中转失败（HTTP $code）")
            }
            return text
        } catch (e: FeedFetcher.FeedException) {
            throw e
        } catch (e: java.net.SocketTimeoutException) {
            throw FeedFetcher.FeedException("请求超时，检查网络后重试")
        } catch (e: java.net.UnknownHostException) {
            throw FeedFetcher.FeedException("域名解析失败：$url")
        } catch (e: java.io.IOException) {
            throw FeedFetcher.FeedException("网络错误：${e.message ?: e.javaClass.simpleName}")
        } finally {
            conn.disconnect()
        }
    }

    private fun describeError(err: String): String = when (err) {
        "not-configured" -> "服务端未配置 Gmail 授权"
        "token-expired" -> "Gmail 授权已过期，请联系管理员刷新"
        "forbidden" -> "Gmail 源未授权，请先在本应用登录管理员账号"
        "relay failed" -> "Gmail 中转失败，请稍后重试"
        else -> "Gmail 中转失败：$err"
    }
}
