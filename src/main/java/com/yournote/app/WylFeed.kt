package com.yournote.app

import org.json.JSONObject

/**
 * Built-in source for the wyl column (微语录).
 *
 * The newest post list and body are pulled on the Cloudflare edge by a Pages
 * function ([URL]); this object reads that relay and hands the article to the
 * existing Feed / FeedImport dedupe ledger, so a refresh never writes the same
 * article twice.
 *
 * The relay address is an internal routing/dedupe key only: it is never shown
 * in the subscription list or written into the imported note.
 */
object WylFeed {

    const val TITLE = "wyl"
    /** Relay endpoint the preset feed fetches through; also its internal routing key. */
    const val URL = "https://yournote-apk.pages.dev/api/wyl"

    /** True when [url] is the built-in preset feed. */
    fun matches(url: String): Boolean =
        url.trim().equals(URL, ignoreCase = true)

    fun fetch(): FeedFetcher.ParsedFeed {
        val text = FeedFetcher.fetchText(URL)
        val json = JSONObject(text)
        if (json.has("error")) {
            throw FeedFetcher.FeedException(json.optString("error", "中转抓取失败"))
        }
        val title = cleanTitle(json.optString("title"))
        val link = json.optString("url")
        val body = json.optString("body")
        if (body.isBlank()) throw FeedFetcher.FeedException("正文为空")

        val article = FeedArticle(
            title = title,
            link = link,
            summary = body,
            contentHtml = ""
        )
        return FeedFetcher.ParsedFeed(TITLE, listOf(article))
    }

    /** Keeps the source headline; strips any bracket wrapper and blank fallback. */
    private fun cleanTitle(raw: String): String {
        val t = Regex("^[〖【\\[][^〗】\\]]*[〗】\\]]").replace(raw.trim(), "").trim()
        return t.ifBlank { TITLE }
    }
}
