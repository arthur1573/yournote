package com.yournote.app

import org.json.JSONObject
import java.net.URL

/**
 * Built-in source for the wsy column on botanwang.com.
 *
 * The site is DNS-poisoned / blocked on the device network, so the app does
 * not talk to it directly. A Pages function (/api/shiye) fetches the list and
 * the newest article on the Cloudflare edge and returns a plain JSON; this
 * object reads that relay and hands the article to the existing Feed /
 * FeedImport dedupe ledger, so a refresh never writes the same article twice.
 *
 * The source address is an internal routing/dedupe key only: it is never
 * shown in the subscription list or written into the imported note.
 */
object ShiyeFeed {

    const val TITLE = "wsy"
    /** Internal routing URL for the preset feed; not displayed anywhere. */
    const val URL = "https://botanwang.com/taxonomy/term/11834"
    private const val RELAY = "https://yournote-4v0.pages.dev/api/shiye"

    /** True when [url] points at this built-in column. */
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

    /** Strips the site's 〖微视野〗 wrapper, keeping only the headline. */
    private fun cleanTitle(raw: String): String {
        var t = raw.replace("微视野", TITLE).trim()
        t = Regex("^[〖【\\[][^〗】\\]]*[〗】\\]]").replace(t, "").trim()
        return t.ifBlank { TITLE }
    }
}
