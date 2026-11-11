package com.yournote.app

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.TextFieldValue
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

/** `[[note name]]` backlink marker, kept as literal plain text in storage. */
val BACKLINK_REGEX = Regex("\\[\\[([^\\[\\]\\n]+)\\]\\]")

/**
 * Styles every `[[note name]]` segment of [text] as a blue underlined note
 * name, with the `[[` / `]]` brackets rendered invisible (transparent
 * placeholders) so the stored text keeps its literal markers and
 * caret/selection positions stay aligned. No LinkAnnotation is attached —
 * tap handling lives in the editor's pointer layer (see `backlinkAt`) because
 * LinkAnnotation clicks proved unreliable in this TextField setup.
 * Existing spans (bold/italic/...) are preserved; the returned string is only
 * a display-layer decoration — callers must keep the original value in state.
 */
fun withBacklinks(
    text: AnnotatedString,
    linkColor: Color
): AnnotatedString {
    // Build from the plain text (not from `text` itself): the text-only
    // constructor carries no annotations, so previously-injected decorations
    // never accumulate across edits. Span styles are copied explicitly.
    val builder = AnnotatedString.Builder(text.text)
    for (span in text.spanStyles) builder.addStyle(span.item, span.start, span.end)
    for (m in BACKLINK_REGEX.findAll(text.text)) {
        val range = m.range
        val innerStart = range.first + 2
        val innerEnd = range.last - 1 // first char index of the closing `]]`
        // Invisible brackets: keep the width as an alignment placeholder so
        // stored text, caret and storage stay exactly aligned.
        builder.addStyle(SpanStyle(color = Color.Transparent), range.first, innerStart)
        builder.addStyle(SpanStyle(color = Color.Transparent), innerEnd, range.last + 1)
        // Blue underlined note name (pure style; tap handled in the editor).
        builder.addStyle(
            SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline),
            innerStart, innerEnd
        )
    }
    return builder.toAnnotatedString()
}

/**
 * `#tag` marker (Evernote/Obsidian-style tags). The `#` must NOT follow an ASCII
 * letter/digit/underscore (so `foo#bar` is ignored); the tag body starts with a
 * letter/number/underscore and may then contain letters, numbers, `_`, `-` or
 * `/`. CJK text glued to `#` still matches because `\p{L}` covers it.
 */
val TAG_REGEX = Regex("(?<![A-Za-z0-9_])#([\\p{L}\\p{N}_][\\p{L}\\p{N}_/-]*)")

/** Extracts tag names (without the leading `#`) from [content], keeping first
 *  occurrence order and de-duplicating. */
fun extractTags(content: String): List<String> {
    if (content.isEmpty()) return emptyList()
    val seen = LinkedHashSet<String>()
    for (m in TAG_REGEX.findAll(content)) seen.add(m.groupValues[1])
    return seen.toList()
}

/**
 * Styles every `#tag` segment of [text] in the tag color. Existing spans are
 * preserved; no LinkAnnotation is attached (tap handling lives in the
 * editor's pointer layer via [tagAt]). Call this AFTER [withBacklinks] so
 * both layers of decoration stay active.
 */
fun withTags(
    text: AnnotatedString,
    tagColor: Color
): AnnotatedString {
    val builder = AnnotatedString.Builder(text.text)
    for (span in text.spanStyles) builder.addStyle(span.item, span.start, span.end)
    for (m in TAG_REGEX.findAll(text.text)) {
        builder.addStyle(SpanStyle(color = tagColor), m.range.first, m.range.last + 1)
    }
    return builder.toAnnotatedString()
}

/**
 * If [rawLine] is nothing but one or more `[[links]]` (optionally prefixed by a
 * markdown bullet / number), returns those link tokens. Used to render a list
 * of links as plain link rows: no bullet dot, one link per line, blank line
 * between them — instead of "• [[A]] • [[B]]" stacked as list items.
 */
fun linkListLinks(rawLine: String): List<String>? {
    if (!rawLine.contains("[[")) return null
    val body = rawLine.trim().replace(Regex("^(?:[-*]\\s|\\d+\\.\\s)"), "").trim()
    if (body.isEmpty()) return null
    val links = BACKLINK_REGEX.findAll(body).toList()
    if (links.isEmpty()) return null
    // Anything that is not a link (text, punctuation) means this is a real
    // sentence that merely mentions links — keep normal list rendering.
    val residue = BACKLINK_REGEX.replace(body, "").replace(Regex("[\\s,;、·]"), "")
    if (residue.isNotEmpty()) return null
    return links.map { it.value }
}

/**
 * Display name for a link row: strips a long shared category prefix.
 *
 * Imported multi-chapter notes are titled "📚 高性价比人生指南·01 不要早死".
 * Printing that on all 34 rows of the TOC is what made it look like a wall of
 * repeated book titles; the row only needs "01 不要早死", while the link target
 * stays the full title. The prefix must be long and end with a separator, so
 * ordinary names containing "·" are left alone.
 */
fun shortLinkName(link: String): String {
    val sep = link.lastIndexOf('·')
    if (sep < 8 || sep >= link.length - 1) return link
    return link.substring(sep + 1).trim().ifEmpty { link }
}

/**
 * Drops markdown bold markers, keeping the text inside.
 *
 * Imported chapter bodies came wrapped in `**…**` paragraph by paragraph, so
 * the whole guide rendered bold. Notes are still plain markdown, so the markers
 * are removed at import/repair time instead of at render time.
 */
fun stripBoldMarkers(text: String): String {
    if (!text.contains("**")) return text
    var out = text
    repeat(3) {
        val next = out.replace(Regex("\\*\\*([^*]+)\\*\\*"), "$1")
        if (next == out) return out
        out = next
    }
    return out
}

/** If [offset] lands inside a `[[note name]]`, returns the note name; else null. */
fun backlinkAt(text: String, offset: Int): String? {
    // A tap on a long paragraph used to scan it for links every time; most
    // paragraphs contain no link at all, so bail out first.
    if (!text.contains("[[")) return null
    for (m in BACKLINK_REGEX.findAll(text)) {
        val innerStart = m.range.first + 2
        val innerEnd = m.range.last - 1
        if (offset in innerStart until innerEnd) return m.groupValues[1]
    }
    return null
}

/** If [offset] lands inside a `#tag`, returns the tag name (no `#`); else null. */
fun tagAt(text: String, offset: Int): String? {
    for (m in TAG_REGEX.findAll(text)) {
        if (offset in m.range) return m.groupValues[1]
    }
    return null
}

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

/**
 * Keeps the inline style spans of a block when the text field reports a change.
 *
 * [BasicTextField] hands back a plain [TextFieldValue] on every callback - caret
 * moves included - and its annotated string carries no spans. Storing that
 * value as-is dropped bold/italic/strike, and because the body is rebuilt with
 * [serializeRichText] (spans -> `**`/`*`/`~~`), the markers vanished from the
 * saved note too: tapping the text silently rewrote the content.
 *
 * Spans are carried over by a common prefix/suffix diff: text that did not
 * move keeps its span, text after the edit shifts by the length delta, and a
 * span spanning the edit is extended.
 */
internal fun mergeTextFieldValue(
    prev: AnnotatedString?,
    value: TextFieldValue
): TextFieldValue {
    val old = prev?.text ?: return value
    val new = value.text
    if (old == new) {
        return TextFieldValue(
            AnnotatedString(
                new,
                spanStyles = prev.spanStyles,
                paragraphStyles = prev.paragraphStyles
            ),
            selection = value.selection,
            composition = value.composition
        )
    }
    val maxPrefix = minOf(old.length, new.length)
    var prefix = 0
    while (prefix < maxPrefix && old[prefix] == new[prefix]) prefix++
    var suffix = 0
    val maxSuffix = minOf(old.length - prefix, new.length - prefix)
    while (suffix < maxSuffix && old[old.length - 1 - suffix] == new[new.length - 1 - suffix]) suffix++
    val delta = new.length - old.length
    val oldSuffixStart = old.length - suffix
    val spans = prev.spanStyles.mapNotNull { span ->
        val s = span.start.coerceIn(0, old.length)
        val e = span.end.coerceIn(0, old.length)
        if (e <= prefix) {
            span
        } else if (s >= oldSuffixStart) {
            // Entirely after the edit: shift by the delta.
            val ns = (s + delta).coerceIn(0, new.length)
            val ne = (e + delta).coerceIn(0, new.length)
            if (ne > ns) AnnotatedString.Range(span.item, ns, ne) else null
        } else {
            // Touches the edit: keep the part before, extend over the new text.
            val ne = (e + delta).coerceIn(0, new.length)
            if (ne > s) AnnotatedString.Range(span.item, s, ne) else null
        }
    }
    val paragraphs = prev.paragraphStyles.mapNotNull { style ->
        val s = style.start.coerceIn(0, old.length)
        val e = style.end.coerceIn(0, old.length)
        val ns = (s + if (s < prefix) 0 else delta).coerceIn(0, new.length)
        val ne = (e + if (e <= prefix) 0 else delta).coerceIn(0, new.length)
        if (ne > ns) AnnotatedString.Range(style.item, ns, ne) else null
    }
    return TextFieldValue(
        AnnotatedString(new, spanStyles = spans, paragraphStyles = paragraphs),
        selection = value.selection,
        composition = value.composition
    )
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

// ─── Selection-level style toggles (editor toolbar) ────────────

enum class FormatStyle { Bold, Italic, Strikethrough }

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

/** Force-adds a style over [start, end), keeping every existing span. */
fun addStyleTo(
    annotated: AnnotatedString,
    start: Int,
    end: Int,
    style: FormatStyle
): AnnotatedString = buildAnnotatedString {
    append(annotated)
    val s = start.coerceIn(0, annotated.length)
    val e = end.coerceIn(s, annotated.length)
    if (e > s) addStyle(styleSpan(style), s, e)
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

/**
 * Toggles a style over [start, end): adds it when the range is not fully
 * styled yet, otherwise removes it (preserving all other style properties).
 */
fun toggleStyleIn(annotated: AnnotatedString, start: Int, end: Int, style: FormatStyle): AnnotatedString {
    val s = start.coerceIn(0, annotated.length)
    val e = end.coerceIn(s, annotated.length)
    if (e <= s) return annotated
    return if (isStyleApplied(annotated, s, e, style)) {
        removeStyleFrom(annotated, s, e, style)
    } else {
        addStyleTo(annotated, s, e, style)
    }
}

/**
 * Forces a style on/off over [start, end) (not a toggle): when [on] is true
 * the style is guaranteed applied everywhere in the range, when false it is
 * guaranteed removed, while all other span properties are preserved.
 */
fun setStyleIn(annotated: AnnotatedString, start: Int, end: Int, style: FormatStyle, on: Boolean): AnnotatedString {
    val s = start.coerceIn(0, annotated.length)
    val e = end.coerceIn(s, annotated.length)
    if (e <= s) return annotated
    var out = removeStyleFrom(annotated, s, e, style)
    if (on) out = addStyleTo(out, s, e, style)
    return out
}

/** Prepends plain text (e.g. a list marker) to an annotated string. */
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

// ─── Line-level list / to-do prefixes (OneNote-style tags) ─────
//
// To-do and list state is stored as ordinary leading characters on a line so
// it survives the plain-string content model (database, search, PDF, backup):
//   open to-do  ->  "☐ buy milk"
//   done to-do  ->  "☑ buy milk"  (with a strikethrough span on the text)
//   bullet      ->  "• item"
//   numbered    ->  "1. item"

const val TODO_OPEN_PREFIX = "☐ "   // U+2610 ballot box
const val TODO_DONE_PREFIX = "☑ "   // U+2614 ballot box with check
const val BULLET_PREFIX = "• "

/** Python-style indentation width (PEP 8). */
const val INDENT_SPACES = 4

enum class LinePrefix { TODO, BULLET, NUMBER }

// Internal: what transformation toggleLinePrefix applies to each selected line.
private enum class LineEditAction { ADD_OPEN, ADD_DONE, ADD_BULLET, ADD_NUMBER, REMOVE }

private enum class ExistingPrefix { NONE, TODO_OPEN, TODO_DONE, BULLET, NUMBER }

private fun detectPrefix(line: String): Pair<ExistingPrefix, Int> {
    if (line.startsWith(TODO_DONE_PREFIX)) return ExistingPrefix.TODO_DONE to TODO_DONE_PREFIX.length
    if (line.startsWith(TODO_OPEN_PREFIX)) return ExistingPrefix.TODO_OPEN to TODO_OPEN_PREFIX.length
    if (line.startsWith(BULLET_PREFIX)) return ExistingPrefix.BULLET to BULLET_PREFIX.length
    // Numbered: one or more digits followed by ". "
    var k = 0
    while (k < line.length && line[k].isDigit()) k++
    if (k >= 1 && k + 1 < line.length && line[k] == '.' && line[k + 1] == ' ') {
        return ExistingPrefix.NUMBER to (k + 2)
    }
    return ExistingPrefix.NONE to 0
}

private data class LineRange(val start: Int, val end: Int)

/**
 * Toggles a to-do / bullet / numbered prefix on every line intersected by the
 * selection (or the caret's line when collapsed). Existing spans are preserved
 * and shifted; checking a to-do also (un)sets strikethrough on its text.
 *
 * Returns the new annotated string plus the adjusted selection.
 */
fun toggleLinePrefix(
    annotated: AnnotatedString,
    selStart: Int,
    selEnd: Int,
    mode: LinePrefix
): Pair<AnnotatedString, IntRange> {
    val text = annotated.text
    val n = text.length

    // Split into line ranges (newlines kept as separators, not in a range).
    val lines = mutableListOf<LineRange>()
    run {
        var i = 0
        while (i <= n) {
            var j = text.indexOf('\n', i)
            if (j < 0) j = n
            lines.add(LineRange(i, j))
            if (j == n) break
            i = j + 1
        }
    }
    if (lines.isEmpty()) lines.add(LineRange(0, 0))

    val s = minOf(selStart, selEnd).coerceIn(0, n)
    val e = maxOf(selStart, selEnd).coerceIn(0, n)
    val selected = lines.indices.filter { idx ->
        val l = lines[idx]
        l.start <= e && l.end >= s
    }.ifEmpty { listOf(0) }

    // Decide the action from the first selected line's current marker.
    val firstLineText = text.substring(lines[selected.first()].start, lines[selected.first()].end)
    val firstKind = detectPrefix(firstLineText).first
    // What each selected line should end up with.
    val action: LineEditAction = when (mode) {
        LinePrefix.TODO -> when (firstKind) {
            ExistingPrefix.TODO_DONE -> LineEditAction.REMOVE
            ExistingPrefix.TODO_OPEN -> LineEditAction.ADD_DONE
            else -> LineEditAction.ADD_OPEN
        }
        LinePrefix.BULLET -> if (firstKind == ExistingPrefix.BULLET) LineEditAction.REMOVE else LineEditAction.ADD_BULLET
        LinePrefix.NUMBER -> if (firstKind == ExistingPrefix.NUMBER) LineEditAction.REMOVE else LineEditAction.ADD_NUMBER
    }

    // oldToNew maps every original index to its index in the rebuilt text.
    val oldToNew = IntArray(n + 1)
    val newText = StringBuilder()
    // Per affected line: new content range (after the marker) and whether it is done.
    data class StrikeOp(val start: Int, val end: Int, val strike: Boolean)
    val strikeOps = mutableListOf<StrikeOp>()
    var numberCounter = 0

    fun appendMapped(origStart: Int, origEnd: Int, newStart: Int) {
        for (p in origStart until origEnd) oldToNew[p] = newStart + (p - origStart)
    }

    for ((idx, l) in lines.withIndex()) {
        val affected = idx in selected
        val lineText = text.substring(l.start, l.end)
        val markerLen = detectPrefix(lineText).second
        val contentOrigStart = l.start + markerLen
        val contentOrigEnd = l.end

        var newMarker = ""
        var markDone = false
        var forceUnstrike = false
        if (affected) {
            when (action) {
                LineEditAction.ADD_OPEN -> { newMarker = TODO_OPEN_PREFIX; forceUnstrike = true }
                LineEditAction.ADD_DONE -> { newMarker = TODO_DONE_PREFIX; markDone = true }
                LineEditAction.ADD_BULLET -> { newMarker = BULLET_PREFIX }
                LineEditAction.ADD_NUMBER -> {
                    numberCounter++
                    newMarker = "$numberCounter. "
                }
                LineEditAction.REMOVE -> { forceUnstrike = (mode == LinePrefix.TODO) }
            }
        } else {
            // Unaffected lines are copied verbatim (marker included).
            newMarker = ""
        }

        newText.append(newMarker)
        val contentNewStart = newText.length
        // Content text (original marker stripped for affected lines; kept otherwise).
        val keepOrigFrom = if (affected) contentOrigStart else l.start
        appendMapped(keepOrigFrom, contentOrigEnd, contentNewStart)
        newText.append(text.substring(keepOrigFrom, contentOrigEnd))
        val contentNewEnd = newText.length
        // Original marker characters (removed on affected lines) clamp to content start.
        if (affected && markerLen > 0) {
            for (p in l.start until contentOrigStart) oldToNew[p] = contentNewStart
        }
        if (affected) {
            strikeOps.add(StrikeOp(contentNewStart, contentNewEnd, markDone))
            if (forceUnstrike) strikeOps.add(StrikeOp(contentNewStart, contentNewEnd, false))
        }
        // Append the newline separator (original '\n' at index l.end) if present.
        if (l.end < n && text[l.end] == '\n') {
            oldToNew[l.end] = newText.length
            newText.append('\n')
        }
    }
    oldToNew[n] = newText.length

    // Replay original spans with mapped ranges.
    var result = buildAnnotatedString {
        append(newText.toString())
        for (span in annotated.spanStyles) {
            val ns = oldToNew[span.start.coerceIn(0, n)]
            val ne = oldToNew[span.end.coerceIn(0, n)]
            if (ne > ns) addStyle(span.item, ns, ne)
        }
    }
    // Apply / clear strikethrough for to-do lines.
    for (op in strikeOps) {
        if (op.end <= op.start) continue
        result = if (op.strike) {
            addStyleTo(result, op.start, op.end, FormatStyle.Strikethrough)
        } else {
            removeStyleFrom(result, op.start, op.end, FormatStyle.Strikethrough)
        }
    }

    val newSel = IntRange(oldToNew[s], oldToNew[e])
    return result to newSel
}

fun toggleTodo(ann: AnnotatedString, selStart: Int, selEnd: Int) =
    toggleLinePrefix(ann, selStart, selEnd, LinePrefix.TODO)

/**
 * Indent every line touched by the caret/selection to the right by [spaces]
 * spaces (default Python-style 4). Works like toggleLinePrefix: affected lines
 * are those the selection intersects (a collapsed caret still selects its own
 * line), spans are remapped, and the selection is shifted along with the
 * inserted spaces so the caret stays on the same logical position.
 *
 * [selection] can map a caret/selection that differs from the indented range
 * (e.g. a whole paragraph is indented while the caret should stay put).
 */
fun indentLines(
    annotated: AnnotatedString,
    selStart: Int,
    selEnd: Int,
    spaces: Int = INDENT_SPACES,
    selection: Pair<Int, Int>? = null
): Pair<AnnotatedString, IntRange> {
    val text = annotated.text
    val n = text.length
    if (spaces <= 0) {
        val s0 = minOf(selStart, selEnd).coerceIn(0, n)
        val e0 = maxOf(selStart, selEnd).coerceIn(0, n)
        return annotated to IntRange(s0, e0)
    }

    // Split into line ranges (newlines kept as separators, not in a range).
    val lines = mutableListOf<LineRange>()
    run {
        var i = 0
        while (i <= n) {
            var j = text.indexOf('\n', i)
            if (j < 0) j = n
            lines.add(LineRange(i, j))
            if (j == n) break
            i = j + 1
        }
    }
    if (lines.isEmpty()) lines.add(LineRange(0, 0))

    val s = minOf(selStart, selEnd).coerceIn(0, n)
    val e = maxOf(selStart, selEnd).coerceIn(0, n)
    val selected = lines.indices.filter { idx ->
        val l = lines[idx]
        l.start <= e && l.end >= s
    }.ifEmpty { listOf(0) }

    val padding = " ".repeat(spaces)

    // oldToNew maps every original index to its index in the rebuilt text.
    val oldToNew = IntArray(n + 1)
    val newText = StringBuilder()

    for ((idx, l) in lines.withIndex()) {
        if (idx in selected) {
            // Insert the indent right at the line start.
            newText.append(padding)
        }
        for (p in l.start until l.end) oldToNew[p] = newText.length + (p - l.start)
        newText.append(text.substring(l.start, l.end))
        // Append the original newline separator if present.
        if (l.end < n && text[l.end] == '\n') {
            oldToNew[l.end] = newText.length
            newText.append('\n')
        }
    }
    oldToNew[n] = newText.length

    // Replay original spans with mapped ranges.
    val result = buildAnnotatedString {
        append(newText.toString())
        for (span in annotated.spanStyles) {
            val ns = oldToNew[span.start.coerceIn(0, n)]
            val ne = oldToNew[span.end.coerceIn(0, n)]
            if (ne > ns) addStyle(span.item, ns, ne)
        }
    }
    val newSelStart = selection?.first ?: s
    val newSelEnd = selection?.second ?: e
    val newSel = IntRange(oldToNew[newSelStart], oldToNew[newSelEnd])
    return result to newSel
}

/**
 * Mirror of [indentLines]: remove up to [spaces] leading spaces from every
 * line touched by the caret/selection (Python-style outdent). Lines without
 * leading spaces are left untouched; if a line has fewer than [spaces]
 * leading spaces, all of them are removed. Spans and the selection are
 * remapped like in [indentLines]. [selection] behaves like in [indentLines].
 */
fun outdentLines(
    annotated: AnnotatedString,
    selStart: Int,
    selEnd: Int,
    spaces: Int = INDENT_SPACES,
    selection: Pair<Int, Int>? = null
): Pair<AnnotatedString, IntRange> {
    val text = annotated.text
    val n = text.length
    if (spaces <= 0) {
        val s0 = minOf(selStart, selEnd).coerceIn(0, n)
        val e0 = maxOf(selStart, selEnd).coerceIn(0, n)
        return annotated to IntRange(s0, e0)
    }

    // Split into line ranges (newlines kept as separators, not in a range).
    val lines = mutableListOf<LineRange>()
    run {
        var i = 0
        while (i <= n) {
            var j = text.indexOf('\n', i)
            if (j < 0) j = n
            lines.add(LineRange(i, j))
            if (j == n) break
            i = j + 1
        }
    }
    if (lines.isEmpty()) lines.add(LineRange(0, 0))

    val s = minOf(selStart, selEnd).coerceIn(0, n)
    val e = maxOf(selStart, selEnd).coerceIn(0, n)
    val selected = lines.indices.filter { idx ->
        val l = lines[idx]
        l.start <= e && l.end >= s
    }.ifEmpty { listOf(0) }

    // oldToNew maps every original index to its index in the rebuilt text.
    val oldToNew = IntArray(n + 1)
    val newText = StringBuilder()

    for ((idx, l) in lines.withIndex()) {
        if (idx in selected) {
            // Count leading spaces to remove (at most `spaces`).
            var removed = 0
            while (removed < spaces && l.start + removed < l.end && text[l.start + removed] == ' ') {
                removed++
            }
            // Removed spaces clamp to the new line start.
            for (p in l.start until l.start + removed) oldToNew[p] = newText.length
            // Remaining content shifts left.
            for (p in l.start + removed until l.end) {
                oldToNew[p] = newText.length + (p - (l.start + removed))
            }
            newText.append(text.substring(l.start + removed, l.end))
        } else {
            for (p in l.start until l.end) oldToNew[p] = newText.length + (p - l.start)
            newText.append(text.substring(l.start, l.end))
        }
        // Append the original newline separator if present.
        if (l.end < n && text[l.end] == '\n') {
            oldToNew[l.end] = newText.length
            newText.append('\n')
        }
    }
    oldToNew[n] = newText.length

    // Replay original spans with mapped ranges.
    val result = buildAnnotatedString {
        append(newText.toString())
        for (span in annotated.spanStyles) {
            val ns = oldToNew[span.start.coerceIn(0, n)]
            val ne = oldToNew[span.end.coerceIn(0, n)]
            if (ne > ns) addStyle(span.item, ns, ne)
        }
    }
    val newSelStart = selection?.first ?: s
    val newSelEnd = selection?.second ?: e
    val newSel = IntRange(oldToNew[newSelStart], oldToNew[newSelEnd])
    return result to newSel
}

/**
 * Paragraph ("note block") containing [caret]: the contiguous run of non-blank
 * lines from the line after the previous blank line up to the line before the
 * next blank line (a blank line is one that is empty or whitespace-only).
 * Returns the character range covering that whole paragraph, or null when the
 * caret sits on a blank line / the paragraph has nothing to indent.
 */
fun findParagraphRange(text: String, caret: Int): IntRange? {
    val n = text.length
    if (n == 0) return null

    // Split into line ranges (newlines kept as separators, not in a range).
    val lines = mutableListOf<LineRange>()
    run {
        var i = 0
        while (i <= n) {
            var j = text.indexOf('\n', i)
            if (j < 0) j = n
            lines.add(LineRange(i, j))
            if (j == n) break
            i = j + 1
        }
    }
    if (lines.isEmpty()) return null

    fun isBlankLine(l: LineRange) = text.substring(l.start, l.end).isBlank()

    // Line the caret is on (a caret right at a '\n' belongs to the line above;
    // a caret on an empty/whitespace-only line matches that blank line itself).
    var cur = lines.indexOfFirst { l -> caret in l.start..l.end }
    if (cur < 0) cur = lines.size - 1
    if (isBlankLine(lines[cur])) return null

    // Expand up / down over non-blank lines only.
    var s = cur
    while (s > 0 && !isBlankLine(lines[s - 1])) s--
    var e = cur
    while (e < lines.size - 1 && !isBlankLine(lines[e + 1])) e++

    return IntRange(lines[s].start, lines[e].end)
}

/**
 * Line range covering [start]..[end] (inclusive-ish): from the start of the
 * line containing [start] to the end of the line containing [end]. Used when
 * the user has an active selection — every selected line is indented together.
 */
fun findLineRange(text: String, start: Int, end: Int): IntRange? {
    val n = text.length
    val s0 = minOf(start, end).coerceIn(0, n)
    val e0 = maxOf(start, end).coerceIn(0, n)
    if (n == 0) return null

    val lines = mutableListOf<LineRange>()
    run {
        var i = 0
        while (i <= n) {
            var j = text.indexOf('\n', i)
            if (j < 0) j = n
            lines.add(LineRange(i, j))
            if (j == n) break
            i = j + 1
        }
    }
    if (lines.isEmpty()) return null

    var first = lines.indexOfFirst { l -> s0 in l.start..l.end }
    if (first < 0) first = lines.size - 1
    var last = lines.indexOfLast { l -> e0 in l.start..l.end }
    if (last < 0) last = lines.size - 1
    if (last < first) last = first

    return IntRange(lines[first].start, lines[last].end)
}

/**
 * Ranges of the blank-line-separated paragraphs of [text] (a paragraph is a
 * contiguous run of non-blank lines). Used to map per-paragraph indentation
 * levels to style ranges and to apply indents to exported plain text.
 */
fun paragraphRanges(text: String): List<IntRange> {
    val n = text.length
    if (n == 0) return emptyList()
    val starts = mutableListOf<Int>()
    var i = 0
    while (i <= n) {
        starts.add(i)
        val j = text.indexOf('\n', i)
        if (j < 0) break
        i = j + 1
    }
    fun end(k: Int) = if (k + 1 < starts.size) starts[k + 1] - 1 else n
    fun blank(k: Int) = text.substring(starts[k], end(k)).isBlank()

    val ranges = mutableListOf<IntRange>()
    var k = 0
    while (k < starts.size) {
        while (k < starts.size && blank(k)) k++
        if (k >= starts.size) break
        val paraStart = starts[k]
        while (k < starts.size && !blank(k)) k++
        ranges.add(IntRange(paraStart, end(k - 1)))
    }
    return ranges
}

fun toggleBullet(ann: AnnotatedString, selStart: Int, selEnd: Int) =
    toggleLinePrefix(ann, selStart, selEnd, LinePrefix.BULLET)

fun toggleNumbered(ann: AnnotatedString, selStart: Int, selEnd: Int) =
    toggleLinePrefix(ann, selStart, selEnd, LinePrefix.NUMBER)


private val HEADING_PREFIX_REGEX = Regex("(?m)^(#{1,3})(\\s+)")
private val LIST_PREFIX_REGEX = Regex("(?m)^(?:[-*]|\\d+\\.)(\\s+)")
private val QUOTE_PREFIX_REGEX = Regex("(?m)^(>\\s?)")

private val MD_LINK_REGEX = Regex("\\[([^\\[\\]\\n]+)\\]\\(([^\\)\\n]+)\\)")

fun withMarkdownDisplay(
    text: AnnotatedString,
    linkColor: Color
): AnnotatedString {
    // Guard: very long imported markdown can blow up regex matching.
    if (text.text.length > 200_000) return text
    return runCatching {
    val builder = AnnotatedString.Builder(text.text)
    for (span in text.spanStyles) builder.addStyle(span.item, span.start, span.end)
    for (m in HEADING_PREFIX_REGEX.findAll(text.text)) {
        builder.addStyle(
            SpanStyle(color = Color.Transparent),
            m.range.first, m.range.first + m.groupValues[1].length + m.groupValues[2].length
        )
    }
    for (m in LIST_PREFIX_REGEX.findAll(text.text)) {
        builder.addStyle(
            SpanStyle(color = Color.Transparent),
            m.range.first, m.range.first + m.value.length
        )
    }
    for (m in QUOTE_PREFIX_REGEX.findAll(text.text)) {
        builder.addStyle(
            SpanStyle(color = Color.Transparent),
            m.range.first, m.range.first + m.value.length
        )
    }
    for (m in MD_LINK_REGEX.findAll(text.text)) {
        val open = m.range.first
        val textStart = open + 1
        val textEnd = open + 1 + m.groupValues[1].length
        val closeBracket = textEnd
        val parenEnd = m.range.last
        builder.addStyle(SpanStyle(color = Color.Transparent), open, textStart)
        builder.addStyle(
            SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline),
            textStart, textEnd
        )
        builder.addStyle(SpanStyle(color = Color.Transparent), textEnd, parenEnd + 1)
    }
    builder.toAnnotatedString()
    }.getOrDefault(text)
}

/**
 * Normalises every line separator a clipboard / import / desktop-sync path can
 * produce into a plain '\n'.
 *
 * The editor splits blocks on '\n' and Compose only breaks lines on '\n'; a
 * note pasted from Word, a browser or the desktop build often carries '\r'
 * (old Mac / Windows clipboard), U+2028 LINE SEPARATOR or U+2029 PARAGRAPH
 * SEPARATOR instead. Those characters render as nothing, so a 32-line table of
 * contents collapses into one wall of text ("不要早死2. 不要慢慢死3. ...").
 */
fun normalizeLineBreaks(s: String): String {
    var i = 0
    while (i < s.length) {
        when (s[i]) {
            '\r', '\u2028', '\u2029', '\u0085', '\u000B', '\u000C' -> return buildNormalized(s)
            else -> i++
        }
    }
    return s
}

private fun buildNormalized(s: String): String {
    val sb = StringBuilder(s.length)
    var i = 0
    while (i < s.length) {
        when (val c = s[i]) {
            '\r' -> {
                if (i + 1 < s.length && s[i + 1] == '\n') i++
                sb.append('\n')
            }
            '\u2028', '\u2029', '\u0085', '\u000B', '\u000C' -> sb.append('\n')
            else -> sb.append(c)
        }
        i++
    }
    return sb.toString()
}