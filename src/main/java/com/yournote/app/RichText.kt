package com.yournote.app

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle

/**
 * Lightweight markdown-style rich text for note bodies.
 *
 * The editor stores formatting as spans (true WYSIWYG, no visible markers);
 * on save the content is serialized to inline markdown markers so the note
 * stays a plain string in the database and in image/Pdf exports:
 *
 *   bold          -> **text**
 *   italic        -> *text*
 *   strikethrough -> ~~text~~
 *
 * Combined styles nest with strike outermost: bold+italic -> ***text***,
 * bold+strike -> ~~**text**~~, all three -> ~~***text***~~.
 * Unterminated markers are kept as literal text, so hand-typed asterisks
 * never crash or disappear.
 */
enum class FormatStyle { Bold, Italic, Strikethrough }

private data class RichSegment(
    val text: String,
    val bold: Boolean,
    val italic: Boolean,
    val strike: Boolean
)

private fun segStyle(bold: Boolean, italic: Boolean, strike: Boolean): SpanStyle = SpanStyle(
    fontWeight = if (bold) FontWeight.Bold else null,
    fontStyle = if (italic) FontStyle.Italic else null,
    textDecoration = if (strike) TextDecoration.LineThrough else null
)

private fun isWordChar(c: Char): Boolean = c.isLetterOrDigit() || c == '_'

/** Recursive single pass: `~~`, then `***`, then `**`, then `*`. */
private fun parseRichInto(
    s: String,
    bold: Boolean,
    italic: Boolean,
    strike: Boolean,
    out: MutableList<RichSegment>
) {
    var i = 0
    val n = s.length
    while (i < n) {
        val rest = s.substring(i)
        // Backslash escapes: \* \~ \\ become literal characters so plain text
        // like "2*3=6" or "C:\temp" round-trips unchanged; any other backslash
        // is kept literally (protects notes written before escaping existed).
        if (rest.startsWith("\\")) {
            if (rest.length >= 2 && (rest[1] == '*' || rest[1] == '~' || rest[1] == '\\')) {
                out.add(RichSegment(rest.substring(1, 2), bold, italic, strike))
                i += 2
                continue
            }
            out.add(RichSegment("\\", bold, italic, strike))
            i += 1
            continue
        }
        // Flanking guard (CommonMark-ish): a marker run is only an opener when
        // it is not glued to a word character on the left and is followed by a
        // non-space, non-marker character ("a * b" and "2*3" stay literal);
        // and only a closer when not glued to a word character on the right.
        // This keeps plain text from old notes (no escapes) round-tripping.
        val leftOk = i == 0 || !isWordChar(s[i - 1])
        fun closeOk(close: Int, len: Int): Boolean {
            val after = close + len
            return after >= rest.length || !isWordChar(rest[after])
        }
        if (leftOk && rest.startsWith("~~") && rest.length > 2 &&
            !rest[2].isWhitespace() && rest[2] != '~'
        ) {
            val close = rest.indexOf("~~", 2)
            if (close > 0 && closeOk(close, 2)) {
                parseRichInto(rest.substring(2, close), bold, italic, true, out)
                i += close + 2
                continue
            }
        } else if (leftOk && rest.startsWith("***") && rest.length > 3 &&
            !rest[3].isWhitespace() && rest[3] != '*'
        ) {
            val close = rest.indexOf("***", 3)
            if (close > 0 && closeOk(close, 3)) {
                parseRichInto(rest.substring(3, close), true, true, strike, out)
                i += close + 3
                continue
            }
        } else if (leftOk && rest.startsWith("**") && rest.length > 2 &&
            !rest[2].isWhitespace() && rest[2] != '*'
        ) {
            val close = rest.indexOf("**", 2)
            if (close > 0 && closeOk(close, 2)) {
                parseRichInto(rest.substring(2, close), true, italic, strike, out)
                i += close + 2
                continue
            }
        } else if (leftOk && rest.startsWith("*") && rest.length > 1 &&
            !rest[1].isWhitespace() && rest[1] != '*'
        ) {
            val close = rest.indexOf("*", 1)
            if (close > 0 && closeOk(close, 1)) {
                parseRichInto(rest.substring(1, close), bold, true, strike, out)
                i += close + 1
                continue
            }
        }
        // No valid marker at this position: emit a single character literally
        // and rescan (so "a**b" degrades to "a" + "*" + "*b" instead of
        // swallowing the run), or batch up to the next marker/escape.
        if (i < n && (s[i] == '*' || s[i] == '~' || s[i] == '\\')) {
            out.add(RichSegment(s[i].toString(), bold, italic, strike))
            i += 1
            continue
        }
        var next = n - i
        val si = rest.indexOf("~~"); if (si >= 0) next = minOf(next, si)
        val ti = rest.indexOf("***"); if (ti >= 0) next = minOf(next, ti)
        val bi = rest.indexOf("**"); if (bi >= 0) next = minOf(next, bi)
        val ii = rest.indexOf("*"); if (ii >= 0) next = minOf(next, ii)
        val ei = rest.indexOf("\\"); if (ei >= 0) next = minOf(next, ei)
        if (next > 0) {
            out.add(RichSegment(rest.substring(0, next), bold, italic, strike))
            i += next
        } else {
            out.add(RichSegment(rest, bold, italic, strike))
            i = n
        }
    }
}

/** Parses markdown markers into styled spans (markers removed). */
fun parseRichText(text: String): AnnotatedString {
    if (text.isEmpty()) return AnnotatedString("")
    val segs = mutableListOf<RichSegment>()
    parseRichInto(text, false, false, false, segs)
    return buildAnnotatedString {
        for (seg in segs) {
            if (seg.text.isEmpty()) continue
            val st = segStyle(seg.bold, seg.italic, seg.strike)
            if (st == SpanStyle()) append(seg.text) else withStyle(st) { append(seg.text) }
        }
    }
}

/** Removes all inline markdown markers, keeping everything else. */
fun stripInlineMarkdown(text: String): String = parseRichText(text).text

/** Escapes literal marker characters so plain text round-trips unchanged. */
private fun escapeMarkers(s: String): String =
    s.replace("\\", "\\\\").replace("*", "\\*").replace("~", "\\~")

/** Serializes styled spans back to inline markdown markers. */
fun serializeRichText(annotated: AnnotatedString): String {
    val text = annotated.text
    val n = text.length
    if (n == 0) return ""
    val bold = BooleanArray(n)
    val italic = BooleanArray(n)
    val strike = BooleanArray(n)
    for (span in annotated.spanStyles) {
        val s = span.start.coerceIn(0, n)
        val e = span.end.coerceIn(0, n)
        if (e <= s) continue
        val b = span.item.fontWeight == FontWeight.Bold
        val it = span.item.fontStyle == FontStyle.Italic
        val st = span.item.textDecoration == TextDecoration.LineThrough
        if (!b && !it && !st) continue
        for (k in s until e) {
            if (b) bold[k] = true
            if (it) italic[k] = true
            if (st) strike[k] = true
        }
    }
    val sb = StringBuilder()
    var i = 0
    while (i < n) {
        var j = i
        while (j < n && bold[j] == bold[i] && italic[j] == italic[i] && strike[j] == strike[i]) j++
        val seg = escapeMarkers(text.substring(i, j))
        val b = bold[i]; val it = italic[i]; val st = strike[i]
        if (!b && !it && !st) {
            sb.append(seg)
        } else {
            val open = buildString {
                if (st) append("~~")
                if (b) append("**")
                if (it) append("*")
            }
            val close = buildString {
                if (it) append("*")
                if (b) append("**")
                if (st) append("~~")
            }
            sb.append(open).append(seg).append(close)
        }
        i = j
    }
    return sb.toString()
}

private fun spanHasStyle(item: SpanStyle, style: FormatStyle): Boolean = when (style) {
    FormatStyle.Bold -> item.fontWeight == FontWeight.Bold
    FormatStyle.Italic -> item.fontStyle == FontStyle.Italic
    FormatStyle.Strikethrough -> item.textDecoration == TextDecoration.LineThrough
}

private fun styleSpan(style: FormatStyle): SpanStyle = when (style) {
    FormatStyle.Bold -> SpanStyle(fontWeight = FontWeight.Bold)
    FormatStyle.Italic -> SpanStyle(fontStyle = FontStyle.Italic)
    FormatStyle.Strikethrough -> SpanStyle(textDecoration = TextDecoration.LineThrough)
}

private fun stripFlag(item: SpanStyle, style: FormatStyle): SpanStyle = when (style) {
    FormatStyle.Bold -> item.copy(fontWeight = null)
    FormatStyle.Italic -> item.copy(fontStyle = null)
    FormatStyle.Strikethrough -> item.copy(textDecoration = null)
}

/** Returns true when every position in [start, end) carries the style. */
fun isStyleApplied(annotated: AnnotatedString, start: Int, end: Int, style: FormatStyle): Boolean {
    var covered = 0
    for (span in annotated.spanStyles) {
        val s = maxOf(span.start, start)
        val e = minOf(span.end, end)
        if (s >= e) continue
        if (spanHasStyle(span.item, style)) covered += (e - s)
    }
    return covered >= (end - start)
}

/**
 * Toggles a style over [start, end): adds it if the range is not fully
 * styled yet, otherwise removes it (preserving all other style properties).
 */
fun toggleStyleIn(annotated: AnnotatedString, start: Int, end: Int, style: FormatStyle): AnnotatedString {
    val s = start.coerceIn(0, annotated.length)
    val e = end.coerceIn(s, annotated.length)
    if (e <= s) return annotated
    return if (isStyleApplied(annotated, s, e, style)) {
        removeStyleFrom(annotated, s, e, style)
    } else {
        buildAnnotatedString {
            append(annotated)
            addStyle(styleSpan(style), s, e)
        }
    }
}

private fun removeStyleFrom(
    annotated: AnnotatedString,
    start: Int,
    end: Int,
    style: FormatStyle
): AnnotatedString {
    val b = AnnotatedString.Builder()
    b.append(annotated.text)
    for (span in annotated.spanStyles) {
        val s = span.start.coerceIn(0, annotated.length)
        val e = span.end.coerceIn(0, annotated.length)
        if (e <= s) continue
        val item = span.item
        if (e <= start || s >= end) {
            b.addStyle(item, s, e)
        } else {
            if (s < start) b.addStyle(item, s, start)
            if (e > end) b.addStyle(item, end, e)
            b.addStyle(stripFlag(item, style), maxOf(s, start), minOf(e, end))
        }
    }
    return b.toAnnotatedString()
}

/** Prepends plain text (e.g. "1. " or a tab) to an annotated string. */
fun prependToAnnotated(annotated: AnnotatedString, prefix: String): AnnotatedString =
    buildAnnotatedString {
        append(prefix)
        append(annotated)
    }

/** Removes the first [n] characters, shifting all spans back. */
fun removeFromStart(annotated: AnnotatedString, n: Int): AnnotatedString {
    if (n <= 0) return annotated
    val keep = (annotated.length - n).coerceAtLeast(0)
    if (keep == 0) return AnnotatedString("")
    val b = AnnotatedString.Builder()
    b.append(annotated.text.substring(n))
    for (span in annotated.spanStyles) {
        val s = span.start - n
        val e = span.end - n
        if (e <= 0 || s >= keep) continue
        b.addStyle(span.item, maxOf(s, 0), minOf(e, keep))
    }
    return b.toAnnotatedString()
}
