package com.yournote.app

import org.json.JSONObject
import java.net.URL

/**
 * Built-in source for the 微视野 column on botanwang.com.
 *
 * The site is DNS-poisoned / blocked on the device network, so the app does
 * not talk to it directly. A Pages function (/api/shiye) fetches the list and
 * the newest article on the Cloudflare edge and returns a plain JSON; this
 * object reads that relay and hands the article to the existing Feed /
 * FeedImport dedupe ledger, so a refresh never writes the same article twice.
 */
object ShiyeFeed {

    const val TITLE = "微视野"
    /** Display URL for the preset feed row; the actual fetch goes through [RELAY]. */
    const val URL = "https://botanwang.com/taxonomy/term/11834"
    private const val RELAY = "https://yournote-4v0.pages.dev/api/shiye"

    /** True when [url] points at the 视野 taxonomy page. */
    fun matches(url: String): Boolean = runCatching {
        val u = URL(url)
        u.host.equals("botanwang.com", true) && u.path.startsWith("/taxonomy/term/11834")
    }.getOrDefault(false)

    fun fetch(): FeedFetcher.ParsedFeed {
        val text = FeedFetcher.fetchText(RELAY)
        val json = JSONObject(text)
        if (json.has("error")) {
            throw FeedFetcher.FeedException(json.optString("error", "中转抓取失败"))
        }
        val title = json.optString("title").ifBlank { TITLE }
        val link = json.optString("url")
        val body = json.optString("body")
        if (body.isBlank()) throw FeedFetcher.FeedException("视野正文为空")

        val article = FeedArticle(
            title = title,
            link = link,
            summary = body,
            contentHtml = ""
        )
        return FeedFetcher.ParsedFeed(TITLE, listOf(article))
    }
}
