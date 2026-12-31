package com.yournote.app

import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayInputStream
import java.io.StringReader
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.Charset
import java.util.zip.GZIPInputStream

/**
 * @param summary plain-text teaser (RSS `<description>`, Atom `<summary>`)
 * @param contentHtml raw HTML of the full entry (Atom `<content>`,
 *   RSS `<content:encoded>`, or an HTML `<description>`).
 *
 * Atom feeds commonly carry a one-line `<summary>` *and* the whole post in
 * `<content>`. Reading only the first non-empty slot left every imported note
 * with a single teaser line, which looks like "the sync brought in titles only".
 */
data class FeedArticle(
    val title: String,
    val link: String,
    val summary: String,
    val contentHtml: String = ""
)

/**
 * Fetches and parses RSS 2.0 / Atom feeds.
 *
 * A feed URL is often not what the user pastes: people copy a site address
 * (https://example.com), a scheme-less string (example.com/rss), or a URL that
 * redirects a couple of hops. Each of those used to fail here, so the entry
 * point now normalizes the URL, follows redirects by hand, decompresses gzip,
 * and — when the response turns out to be an HTML page — discovers the real
 * feed via <link rel="alternate"> or the usual well-known paths.
 */
object FeedFetcher {

    data class ParsedFeed(val title: String, val articles: List<FeedArticle>)

    /** A failure we can explain to the user; message is already human-readable. */
    class FeedException(message: String) : Exception(message)

    private const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/131.0.0.0 Mobile Safari/537.36"

    private const val ACCEPT =
        "application/rss+xml, application/atom+xml, application/xml;q=0.9, " +
            "text/xml;q=0.8, text/html;q=0.7, */*;q=0.5"

    private const val ACCEPT_LANGUAGE = "zh-CN,zh;q=0.9,en;q=0.8"

    /** Well-known feed locations, tried only after a site page yields no <link>. */
    private val COMMON_PATHS = listOf(
        "/feed", "/rss", "/rss.xml", "/atom.xml", "/feed.xml", "/index.xml",
        "/feeds/posts/default", "/feed/rss", "/blog/feed"
    )

    // ── URL handling ───────────────────────────────────────────────

    /** Accepts scheme-less input and feed:// pseudo-schemes; always returns http(s). */
    fun normalizeUrl(raw: String): String {
        var s = raw.trim().trim('"', '\'')
        if (s.isEmpty()) throw FeedException("请输入订阅地址")
        // Detect any existing scheme, not just "://" forms: "javascript:..." or
        // "ftp://..." must be rejected instead of being prefixed with https.
        val hasScheme = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*:").containsMatchIn(s)
        if (!hasScheme) {
            return "https://$s"
        }
        val scheme = s.substringBefore(":").lowercase()
        return when (scheme) {
            "feed", "webcal" -> "https://" + s.substringAfter(":").trimStart('/')
            "http", "https" -> s
            else -> throw FeedException("只支持 http/https 地址：$s")
        }
    }

    // ── Fetch ──────────────────────────────────────────────────────

    fun fetch(
        rawUrl: String,
        context: android.content.Context? = null,
        bearerToken: String? = null
    ): ParsedFeed {
        // Built-in pseudo-scheme sources (gmail://) must be routed before
        // normalization: normalizeUrl only accepts http/https and would reject
        // the gmail:// internal routing key before the Gmail branch is reached.
        if (GmailFeed.matches(rawUrl)) return GmailFeed.fetch(bearerToken)
        val normalized = normalizeUrl(rawUrl)
        // Built-in HTML columns (wsy, wyl) publish no RSS; route each to its
        // own relay scraper instead of the XML/RSS parser below.
        if (ShiyeFeed.matches(normalized)) return ShiyeFeed.fetch()
        if (WylFeed.matches(normalized)) return WylFeed.fetch()
        val body = request(normalized)

        val parsed = tryParse(body.text)
        if (parsed != null) return parsed

        // Not a feed. If it is a web page, look for the feed it advertises.
        if (looksLikeHtml(body.text)) {
            val discovered = discoverFeedUrl(body.text, body.finalUrl)
            if (discovered != null) {
                val viaLink = tryParse(request(discovered).text)
                if (viaLink != null) return viaLink
            }
            for (path in COMMON_PATHS) {
                val candidate = resolve(body.finalUrl, path)
                // A site page usually answers these with HTML too; only a
                // real feed parse is accepted.
                val candidateBody = try {
                    // These are guesses, not the user's URL: fail fast instead
                    // of stacking nine full-length timeouts on adding a feed.
                    request(candidate, timeoutMs = 6000).text
                } catch (_: Exception) {
                    continue
                }
                val fromPath = tryParse(candidateBody)
                if (fromPath != null) return fromPath
            }
            throw FeedException("该地址是网页，没找到它订阅源（RSS/Atom）。请填以 .xml 结尾的订阅地址")
        }

        throw FeedException("返回内容不是有效的 RSS/Atom 订阅源")
    }

    private data class HttpBody(val text: String, val finalUrl: String)

    private fun request(
        url: String,
        depth: Int = 0,
        method: String = "GET",
        timeoutMs: Int = RemoteConfig.numberInt("feedTimeoutMs", 1_000, 120_000, 15_000)
    ): HttpBody {
        if (depth > 5) throw FeedException("重定向次数过多")
        val conn = try {
            URL(url).openConnection() as HttpURLConnection
        } catch (e: Exception) {
            throw FeedException("地址格式不正确：$url")
        }
        conn.instanceFollowRedirects = false
        conn.connectTimeout = timeoutMs
        conn.readTimeout = timeoutMs
        conn.requestMethod = method
        conn.setRequestProperty("User-Agent", USER_AGENT)
        conn.setRequestProperty("Accept", ACCEPT)
        conn.setRequestProperty("Accept-Language", ACCEPT_LANGUAGE)
        conn.setRequestProperty("Accept-Encoding", "gzip")

        try {
            val code = conn.responseCode
            if (code in 300..399) {
                val location = conn.getHeaderField("Location")
                    ?: throw FeedException("服务器要求跳转但没有给出目标（HTTP $code）")
                val next = resolve(url, location)
                conn.disconnect()
                return request(next, depth + 1, timeoutMs = timeoutMs)
            }
            if (code >= 400) {
                throw FeedException(
                    when (code) {
                        401, 403 -> "服务器拒绝访问（HTTP $code）"
                        404 -> "地址不存在（HTTP 404），请检查是否输错"
                        429 -> "请求太频繁被限流（HTTP 429），稍后再试"
                        else -> "服务器返回 HTTP $code"
                    }
                )
            }

            val stream = if ((conn.contentEncoding ?: "").contains("gzip", ignoreCase = true)) {
                GZIPInputStream(conn.inputStream)
            } else {
                conn.inputStream
            }
            val bytes = stream.use { it.readBytes() }
            val text = decode(bytes, conn.contentType, url)
            return HttpBody(text, url)
        } catch (e: FeedException) {
            throw e
        } catch (e: java.net.SocketTimeoutException) {
            throw FeedException("请求超时，检查网络或换个源试试")
        } catch (e: java.net.UnknownHostException) {
            throw FeedException("域名解析失败：${e.message ?: url}")
        } catch (e: javax.net.ssl.SSLException) {
            throw FeedException("HTTPS 证书校验失败：${e.message ?: ""}")
        } catch (e: java.io.IOException) {
            throw FeedException("网络错误：${e.message ?: e.javaClass.simpleName}")
        } finally {
            conn.disconnect()
        }
    }

    /** Resolves a possibly-relative reference against the page URL. */
    internal fun resolve(base: String, ref: String): String = try {
        URL(URL(base), ref).toString()
    } catch (e: Exception) {
        ref
    }

    /** Plain GET returning the decoded body; reused by built-in HTML sources. */
    internal fun fetchText(
        url: String,
        timeoutMs: Int = RemoteConfig.numberInt("feedTimeoutMs", 1_000, 120_000, 15_000)
    ): String =
        request(url, timeoutMs = timeoutMs).text

    /** Honours the Content-Type charset, then the XML declaration, then UTF-8. */
    private fun decode(bytes: ByteArray, contentType: String?, url: String): String {
        val candidateCharsets = mutableListOf<String>()
        Regex("charset\\s*=\\s*\"?([^\";\\s]+)", RegexOption.IGNORE_CASE)
            .find(contentType ?: "")?.groupValues?.get(1)?.let { candidateCharsets.add(it) }
        Regex("<\\?xml[^>]*encoding\\s*=\\s*\"?'?([A-Za-z0-9_-]+)", RegexOption.IGNORE_CASE)
            .find(String(bytes.copyOf(minOf(bytes.size, 200)), Charsets.ISO_8859_1))
            ?.groupValues?.get(1)?.let { candidateCharsets.add(it) }
        candidateCharsets.add("UTF-8")
        // Legacy Chinese feeds are still declared GB2312/GBK and break on UTF-8.
        candidateCharsets.add("GB18030")

        for (name in candidateCharsets) {
            val charset = try {
                Charset.forName(name)
            } catch (_: Exception) {
                continue
            }
            val decoded = String(bytes, charset)
            // A successful GBK-as-UTF8 misread leaves replacement characters.
            if (!decoded.contains('\uFFFD')) return decoded
        }
        return String(bytes, Charsets.UTF_8)
    }

    private fun looksLikeHtml(text: String): Boolean {
        val head = text.trimStart().take(400).lowercase()
        if (!head.startsWith("<!doctype html") && !head.startsWith("<html")) return false
        return !text.contains("<rss", ignoreCase = true) && !text.contains("<feed", ignoreCase = true)
    }

    /** Finds the feed a web page advertises through <link rel="alternate">. */
    fun discoverFeedUrl(html: String, baseUrl: String): String? {
        val linkTags = Regex("<link\\b[^>]*>", RegexOption.IGNORE_CASE).findAll(html)
        for (match in linkTags) {
            val tag = match.value
            val rel = attr(tag, "rel")?.lowercase() ?: continue
            if (!rel.contains("alternate")) continue
            val type = attr(tag, "type")?.lowercase() ?: ""
            val isFeedType = type.contains("rss") || type.contains("atom") ||
                (type.contains("xml") && !type.contains("opml"))
            if (!isFeedType) continue
            val href = attr(tag, "href") ?: continue
            if (href.isBlank() || href.startsWith("data:")) continue
            return resolve(baseUrl, href)
        }
        return null
    }

    private fun attr(tag: String, name: String): String? {
        val m = Regex("$name\\s*=\\s*(\"([^\"]*)\"|'([^']*)')", RegexOption.IGNORE_CASE).find(tag)
            ?: return null
        return m.groupValues[2].ifEmpty { m.groupValues[3] }.trim().ifEmpty { null }
    }

    // ── Parse ──────────────────────────────────────────────────────

    /** Returns null when the payload is not RSS/Atom rather than throwing. */
    internal fun tryParse(xml: String): ParsedFeed? = try {
        val trimmed = xml.trimStart()
        if (!trimmed.contains("<rss") && !trimmed.contains("<feed") &&
            !trimmed.contains("<rdf:RDF", ignoreCase = true)
        ) {
            null
        } else {
            parse(xml).takeIf { it.title.isNotBlank() || it.articles.isNotEmpty() }
        }
    } catch (e: Exception) {
        null
    }

    internal fun parse(xml: String): ParsedFeed {
        val factory = XmlPullParserFactory.newInstance()
        factory.isNamespaceAware = false
        val parser = factory.newPullParser()
        parser.setInput(ByteArrayInputStream(xml.toByteArray(Charsets.UTF_8)), null)

        var feedTitle = ""
        val articles = mutableListOf<FeedArticle>()
        var inItem = false
        var itemTitle = ""
        var itemLink = ""
        var itemSummary = ""
        var itemHtml = ""
        // Which slot filled itemHtml: 3 = content/content:encoded, 2 = description,
        // 1 = summary. Kept so a later, richer element replaces a teaser.
        var htmlRank = 0

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val tag = parser.name.lowercase().substringAfter(':')
                    when (tag) {
                        "item", "entry" -> {
                            inItem = true
                            itemTitle = ""
                            itemLink = ""
                            itemSummary = ""
                            itemHtml = ""
                            htmlRank = 0
                        }
                        "title" -> {
                            val text = readElementText(parser)
                            if (inItem && itemTitle.isEmpty()) itemTitle = text
                            else if (!inItem && feedTitle.isEmpty()) feedTitle = text
                        }
                        "link" -> {
                            // RSS 2.0: <link>url</link>; Atom: <link href="url"/>
                            val href = parser.getAttributeValue(null, "href")
                            val rel = parser.getAttributeValue(null, "rel")
                            val text = if (href != null) {
                                // Atom may carry a self/alternate pair; prefer alternate.
                                if (rel == null || rel == "alternate") href else ""
                            } else {
                                readElementText(parser)
                            }
                            if (inItem && itemLink.isEmpty() && text.isNotBlank()) {
                                itemLink = text.trim()
                            }
                        }
                        "guid", "id" -> {
                            if (inItem && itemLink.isEmpty()) {
                                val id = readElementText(parser).trim()
                                if (id.startsWith("http")) itemLink = id
                            }
                        }
                        "summary" -> if (inItem) {
                            val text = readElementText(parser)
                            if (itemSummary.isEmpty()) itemSummary = text
                            if (htmlRank < 1) {
                                itemHtml = text
                                htmlRank = 1
                            }
                        }
                        "description" -> if (inItem) {
                            val text = readElementText(parser)
                            if (itemSummary.isEmpty()) itemSummary = text
                            if (htmlRank < 2) {
                                itemHtml = text
                                htmlRank = 2
                            }
                        }
                        "content", "encoded" -> if (inItem) {
                            // The full post. Always wins over a teaser.
                            val text = readElementText(parser)
                            if (htmlRank < 3) {
                                itemHtml = text
                                htmlRank = 3
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    val name = parser.name.lowercase().substringAfter(':')
                    if (name == "item" || name == "entry") {
                        if (inItem) {
                            articles.add(
                                FeedArticle(
                                    title = itemTitle.trim(),
                                    link = itemLink.trim(),
                                    summary = stripHtml(itemSummary),
                                    contentHtml = itemHtml.trim()
                                )
                            )
                        }
                        inItem = false
                    }
                }
            }
            event = parser.next()
        }
        if (feedTitle.isBlank()) feedTitle = "Untitled feed"
        return ParsedFeed(feedTitle, articles)
    }

    /**
     * Text of the element the parser is currently on.
     *
     * [XmlPullParser.nextText] throws as soon as the element contains child
     * markup, and Atom `<content type="xhtml">` does exactly that. Walking the
     * depth keeps the text and drops only the tags.
     */
    private fun readElementText(parser: XmlPullParser): String {
        val sb = StringBuilder()
        var depth = 1
        while (depth > 0) {
            when (parser.next()) {
                XmlPullParser.START_TAG -> depth++
                XmlPullParser.END_TAG -> depth--
                XmlPullParser.TEXT, XmlPullParser.CDSECT, XmlPullParser.ENTITY_REF ->
                    sb.append(parser.text ?: "")
                XmlPullParser.END_DOCUMENT -> return sb.toString()
                else -> Unit
            }
        }
        return sb.toString()
    }

    private fun stripHtml(html: String): String {
        return html.replace(Regex("<[^>]+>"), "")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
