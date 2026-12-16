package com.yournote.app

import java.net.URL

/**
 * Built-in HTML source for the 微视野 column on botanwang.com.
 *
 * The site publishes no RSS: the taxonomy list page links newest-first to
 * Drupal article pages, and the body lives in `.field-name-body`. This mirrors
 * the weekly manual crawl, and reuses the Feed / FeedImport dedupe ledger so a
 * refresh never writes the same article twice.
 */
object ShiyeFeed {

    const val TITLE = "微视野"
    const val URL = "https://botanwang.com/taxonomy/term/11834"

    private val LIST_LINK = Regex("""href="(/articles/[^"]+\.html)"""")
    private val BODY = Regex(
        """field-item even" property="content:encoded">([\s\S]*?)</div></div></div>"""
    )
    private val PARAGRAPH = Regex("""<p[^>]*>([\s\S]*?)</p>""")
    private val LEAD_NUM = Regex("""^\d+．""")
    private val TAG = Regex("<[^>]+>")

    /** True when [url] points at the 视野 taxonomy page. */
    fun matches(url: String): Boolean = runCatching {
        val u = URL(url)
        u.host.equals("botanwang.com", true) && u.path.startsWith("/taxonomy/term/11834")
    }.getOrDefault(false)

    fun fetch(): FeedFetcher.ParsedFeed {
        val listHtml = FeedFetcher.fetchText(URL)
        val href = LIST_LINK.find(listHtml)?.groupValues?.get(1)
            ?: throw FeedFetcher.FeedException("视野列表里没找到文章")
        val articleUrl = FeedFetcher.resolve(URL, href)
        val articleHtml = FeedFetcher.fetchText(articleUrl)

        val title = pageTitle(articleUrl, articleHtml)
        val body = extractBody(articleHtml)
        if (body.isBlank()) throw FeedFetcher.FeedException("视野正文为空")

        val article = FeedArticle(
            title = title,
            link = articleUrl,
            summary = body,
            contentHtml = ""
        )
        return FeedFetcher.ParsedFeed(TITLE, listOf(article))
    }

    private fun pageTitle(url: String, html: String): String {
        val m = Regex("<title[^>]*>([\\s\\S]*?)</title>", RegexOption.IGNORE_CASE)
            .find(html)
        val raw = m?.groupValues?.get(1)?.let { ArticleExtractor.decodeEntities(it).trim() }
        return raw?.substringBefore('|')?.trim().orEmpty().ifBlank { TITLE }
    }

    private fun extractBody(html: String): String {
        val body = BODY.find(html)?.groupValues?.get(1) ?: return ""
        val paras = mutableListOf<String>()
        for (m in PARAGRAPH.findAll(body)) {
            val p = m.groupValues[1]
            if (p.contains("<img", ignoreCase = true)) continue
            var t = TAG.replace(p, "")
            t = ArticleExtractor.decodeEntities(t).replace('\u00A0', ' ').trim()
            if (t.isEmpty()) continue
            if (t.startsWith("（所有图片均来自网络）")) continue
            t = LEAD_NUM.replace(t, "")
            paras.add(t)
        }
        return paras.joinToString("\n\n")
    }
}
