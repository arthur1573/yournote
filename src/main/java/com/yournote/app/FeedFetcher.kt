package com.yournote.app

import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.net.HttpURLConnection
import java.net.URL

data class FeedArticle(val title: String, val link: String, val summary: String)

object FeedFetcher {

    data class ParsedFeed(val title: String, val articles: List<FeedArticle>)

    fun fetch(url: String): ParsedFeed {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 15000
        conn.readTimeout = 15000
        conn.setRequestProperty("User-Agent", "yournote/1.0")
        try {
            val text = conn.inputStream.bufferedReader().readText()
            return parse(text)
        } finally {
            conn.disconnect()
        }
    }

    internal fun parse(xml: String): ParsedFeed {
        val factory = XmlPullParserFactory.newInstance()
        factory.isNamespaceAware = false
        val parser = factory.newPullParser()
        parser.setInput(StringReader(xml))

        var feedTitle = ""
        val articles = mutableListOf<FeedArticle>()
        var currentTag = ""
        var currentItemTitle = ""
        var currentItemLink = ""
        var currentItemSummary = ""
        var inItem = false

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    currentTag = parser.name.lowercase()
                    when (currentTag) {
                        "item", "entry" -> {
                            inItem = true
                            currentItemTitle = ""
                            currentItemLink = ""
                            currentItemSummary = ""
                        }
                        "title" -> {
                            val text = parser.nextText()
                            if (inItem) currentItemTitle = text
                            else if (feedTitle.isEmpty()) feedTitle = text
                        }
                        "link" -> {
                            // RSS 2.0: <link>url</link>; Atom: <link href="url"/>
                            val href = parser.getAttributeValue(null, "href")
                            val text = if (href != null) href else parser.nextText()
                            if (inItem && currentItemLink.isEmpty()) currentItemLink = text
                        }
                        "description", "summary", "content:encoded" -> {
                            if (inItem) currentItemSummary = parser.nextText()
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name.equals("item", true) || parser.name.equals("entry", true)) {
                        articles.add(FeedArticle(currentItemTitle, currentItemLink, stripHtml(currentItemSummary)))
                        inItem = false
                    }
                }
            }
            event = parser.next()
        }
        if (feedTitle.isEmpty()) feedTitle = "Untitled feed"
        return ParsedFeed(feedTitle, articles)
    }

    private fun stripHtml(html: String): String {
        return html.replace(Regex("<[^>]+>"), "")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .trim()
    }
}
