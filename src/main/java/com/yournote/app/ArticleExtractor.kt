package com.yournote.app

import org.json.JSONObject
import java.net.URL

/**
 * Turns a fetched web page into note-ready text.
 *
 * Importing a raw page used to drop the whole HTML document into the note, so
 * articles arrived as a wall of tags. Two paths here:
 *
 *  - bilibili opus / column pages embed the article as JSON in
 *    `__INITIAL_STATE__`; reading that structure is both accurate and cheap.
 *  - everything else goes through a small tag stripper that keeps block
 *    boundaries, list markers, headings and image links.
 */
object ArticleExtractor {

    data class Article(val title: String?, val body: String)

    private val BLOCK_TAGS = setOf(
        "p", "div", "br", "section", "article", "header", "footer", "main",
        "blockquote", "tr", "table", "ul", "ol", "dl", "dd", "dt", "figure",
        "figcaption", "form", "hr"
    )
    private val SKIP_TAGS = setOf("script", "style", "head", "noscript", "svg", "iframe", "template")

    fun extract(raw: String, url: String): Article? {
        if (raw.isBlank()) return null
        val host = runCatching { URL(url).host.lowercase() }.getOrDefault("")
        if (host.endsWith("bilibili.com")) {
            biliFromState(raw)?.let { return it }
        }
        val looksLikeHtml = raw.contains("<html", true) ||
            raw.contains("<!doctype", true) ||
            raw.contains("<body", true)
        if (looksLikeHtml) {
            val title = metaContent(raw, "og:title") ?: firstTagText(raw, "title")
            val body = htmlToText(raw)
            return if (body.isBlank()) null else Article(title, body)
        }
        return Article(null, raw.trim())
    }

    // ─── bilibili ───────────────────────────────────────────────────

    /** Reads title/author/body straight out of the page's bootstrap JSON. */
    private fun biliFromState(html: String): Article? {
        val state = initialStateJson(html) ?: return null
        val detail = state.optJSONObject("detail") ?: return null
        val modules = detail.optJSONArray("modules") ?: return null
        var title: String? = null
        var authorLine: String? = null
        val sb = StringBuilder()
        for (i in 0 until modules.length()) {
            val m = modules.optJSONObject(i) ?: continue
            when (m.optString("module_type")) {
                "MODULE_TYPE_TITLE" ->
                    title = m.optJSONObject("module_title")?.optString("text")?.trim()
                        ?.takeIf { it.isNotEmpty() }
                "MODULE_TYPE_AUTHOR" -> {
                    val a = m.optJSONObject("module_author")
                    if (a != null) {
                        val name = a.optString("name").trim()
                        val time = a.optString("pub_time").trim()
                        if (name.isNotEmpty()) {
                            authorLine = if (time.isEmpty()) name else "$name · $time"
                        }
                    }
                }
                "MODULE_TYPE_CONTENT" -> appendParagraphs(m.optJSONObject("module_content"), sb)
            }
        }
        val body = sb.toString().trim()
        if (body.isEmpty()) return null
        val full = buildString {
            if (!authorLine.isNullOrBlank()) append(authorLine).append("\n\n")
            append(body)
        }
        return Article(title, tidy(full))
    }

    private fun appendParagraphs(content: JSONObject?, sb: StringBuilder) {
        val paragraphs = content?.optJSONArray("paragraphs") ?: return
        for (i in 0 until paragraphs.length()) {
            val p = paragraphs.optJSONObject(i) ?: continue
            val text = StringBuilder()
            p.optJSONObject("text")?.optJSONArray("nodes")?.let { nodes ->
                for (j in 0 until nodes.length()) {
                    val n = nodes.optJSONObject(j) ?: continue
                    n.optJSONObject("word")?.let { w -> text.append(w.optString("words")) }
                }
            }
            val line = text.toString().trim()
            if (line.isEmpty()) {
                sb.append('\n')
                continue
            }
            val heading = p.optJSONObject("heading")
            if (heading != null) {
                val level = heading.optInt("level", 2).coerceIn(1, 4)
                sb.append('\n').append("#".repeat(level + 1)).append(' ').append(line).append("\n\n")
            } else {
                val quote = p.optJSONObject("blockquote")
                if (quote != null) {
                    sb.append("> ").append(line).append("\n\n")
                } else {
                    sb.append(line).append("\n\n")
                }
            }
        }
    }

    /** Pulls the balanced JSON object that follows `__INITIAL_STATE__ =`. */
    private fun initialStateJson(html: String): JSONObject? {
        val at = html.indexOf("__INITIAL_STATE__")
        if (at < 0) return null
        val brace = html.indexOf('{', at)
        if (brace < 0) return null
        var depth = 0
        var inString = false
        var escaped = false
        var i = brace
        while (i < html.length) {
            val c = html[i]
            if (inString) {
                when {
                    escaped -> escaped = false
                    c == '\\' -> escaped = true
                    c == '"' -> inString = false
                }
            } else {
                when (c) {
                    '"' -> inString = true
                    '{' -> depth++
                    '}' -> {
                        depth--
                        if (depth == 0) {
                            val json = html.substring(brace, i + 1).replace("undefined", "null")
                            return runCatching { JSONObject(json) }.getOrNull()
                        }
                    }
                }
            }
            i++
        }
        return null
    }

    // ─── generic html ───────────────────────────────────────────────

    fun htmlToText(html: String): String {
        val sb = StringBuilder()
        var i = 0
        var skipTag: String? = null
        var pendingSpace = false
        while (i < html.length) {
            val c = html[i]
            if (c == '<') {
                // comment
                if (html.startsWith("<!--", i)) {
                    val end = html.indexOf("-->", i)
                    i = if (end < 0) html.length else end + 3
                    continue
                }
                val end = html.indexOf('>', i)
                if (end < 0) break
                val rawTag = html.substring(i + 1, end).trim()
                val name = rawTag.trimStart('/').substringBefore(' ').substringBefore('\t')
                    .substringBefore('>').lowercase()
                val closing = rawTag.startsWith("/")
                if (name in SKIP_TAGS) {
                    if (!closing && !rawTag.endsWith("/")) skipTag = name
                    else if (closing && skipTag == name) skipTag = null
                } else if (skipTag == null) {
                    when (name) {
                        "img" -> {
                            val src = attrValue(rawTag, "src")
                            if (!src.isNullOrBlank()) {
                                sb.append('\n').append("![](").append(src).append(')').append('\n')
                            }
                        }
                        "li" -> {
                            // Only the opening tag starts a bullet; </li> would
                            // otherwise emit a second, empty "- " line.
                            if (!closing) {
                                if (pendingSpace) { sb.append('\n'); pendingSpace = false }
                                sb.append('\n').append("- ")
                            }
                        }
                        "br" -> sb.append('\n')
                        else -> {
                            if (name in BLOCK_TAGS) {
                                sb.append('\n')
                                if (pendingSpace) pendingSpace = false
                            } else if (!closing && name.length == 2 && name[0] == 'h' && name[1] in '1'..'6') {
                                // Same for </h2>: the closing tag used to be
                                // rewritten into a stray "##" line of its own.
                                sb.append("\n\n").append("#".repeat(name[1] - '0')).append(' ')
                            }
                        }
                    }
                }
                i = end + 1
            } else {
                if (skipTag != null) { i++; continue }
                val next = html.indexOf('<', i).let { if (it < 0) html.length else it }
                val chunk = decodeEntities(html.substring(i, next))
                if (chunk.isNotBlank()) sb.append(chunk)
                else if (chunk.isNotEmpty() && sb.isNotEmpty() && !sb.last().isWhitespace()) {
                    sb.append(' ')
                }
                i = next
            }
        }
        return tidy(sb.toString())
    }

    /** Collapses runs of blank lines and trims trailing spaces per line. */
    private fun tidy(text: String): String {
        val sb = StringBuilder()
        var blank = 0
        text.lineSequence().forEach { rawLine ->
            val line = rawLine.trimEnd().replace('\u00A0', ' ')
            if (line.isBlank()) {
                blank++
            } else {
                if (sb.isNotEmpty()) {
                    repeat(if (blank >= 1) 2 else 1) { sb.append('\n') }
                }
                blank = 0
                sb.append(line.trimStart())
            }
        }
        return sb.toString().trim()
    }

    private fun attrValue(tag: String, name: String): String? {
        val re = Regex("""$name\s*=\s*(?:"([^"]*)"|'([^']*)')""", RegexOption.IGNORE_CASE)
        val m = re.find(tag) ?: return null
        return (m.groupValues[1].ifEmpty { m.groupValues[2] }).ifBlank { null }
    }

    private fun metaContent(html: String, property: String): String? {
        val re = Regex("""<meta[^>]+(?:property|name)\s*=\s*["']$property["'][^>]*>""", RegexOption.IGNORE_CASE)
        val tag = re.find(html)?.value ?: return null
        return attrValue(tag, "content")?.let { decodeEntities(it).trim() }?.ifBlank { null }
    }

    private fun firstTagText(html: String, tag: String): String? {
        val re = Regex("<$tag[^>]*>([\\s\\S]*?)</$tag>", RegexOption.IGNORE_CASE)
        return re.find(html)?.groupValues?.get(1)?.let { decodeEntities(it).trim() }?.ifBlank { null }
    }

    fun decodeEntities(text: String): String {
        if (!text.contains('&')) return text
        val sb = StringBuilder(text.length)
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (c == '&') {
                val semi = text.indexOf(';', i)
                if (semi in (i + 1)..(i + 12)) {
                    val name = text.substring(i + 1, semi)
                    val decoded = when {
                        name.startsWith("#x", true) || name.startsWith("#X") ->
                            name.substring(2).toIntOrNull(16)?.let { codePoint(it) }
                        name.startsWith("#") -> name.substring(1).toIntOrNull()?.let { codePoint(it) }
                        else -> ENTITIES[name.lowercase()]
                    }
                    if (decoded != null) {
                        sb.append(decoded)
                        i = semi + 1
                        continue
                    }
                }
            }
            sb.append(c)
            i++
        }
        return sb.toString()
    }

    private fun codePoint(value: Int): String? =
        runCatching { String(Character.toChars(value)) }.getOrNull()

    private val ENTITIES = mapOf(
        "nbsp" to " ", "amp" to "&", "lt" to "<", "gt" to ">", "quot" to "\"",
        "apos" to "'", "mdash" to "—", "ndash" to "–", "hellip" to "…",
        "middot" to "·", "ldquo" to "“", "rdquo" to "”", "lsquo" to "‘",
        "rsquo" to "’", "times" to "×", "divide" to "÷", "copy" to "©",
        "reg" to "®", "trade" to "™", "deg" to "°", "plusmn" to "±",
        "laquo" to "«", "raquo" to "»", "bull" to "•", "dagger" to "†",
        "sect" to "§", "para" to "¶", "euro" to "€", "pound" to "£",
        "yen" to "¥", "cent" to "¢", "ensp" to " ", "emsp" to " ",
        "thinsp" to " ", "zwnj" to "", "zwj" to "", "shy" to ""
    )
}
