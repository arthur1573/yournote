// yournote · 笔记块解析、统计与关联工具
@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
package com.yournote.app

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.positionInWindow
import kotlinx.coroutines.delay

import android.Manifest
import android.content.pm.PackageManager
import android.content.Context
import android.content.Intent
import android.provider.MediaStore
import android.content.SharedPreferences
import android.graphics.Rect
import android.net.Uri
import androidx.core.content.FileProvider
import android.media.MediaPlayer
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.view.ViewTreeObserver
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.core.content.ContextCompat
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
// Core material icons only. Icons that are not in the core set live in
// AppIcons.kt, so the ~37 MB material-icons-extended artifact stays out of
// the R8 input and every build gets faster.
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.unit.em
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.activity.ComponentActivity
import android.app.Activity
import android.app.KeyguardManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Calendar
import java.util.Date
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedTextField

// ─── Note content blocks (text + inline images + audio) ─────────
internal sealed interface Block {
    /** [todoDone] == null → plain paragraph; false → "☐ " open to-do;
     *  true → "☑ " checked to-do (rendered as a tappable checkbox).
     *  [heading] 0 = body, 1/2/3 = markdown # / ## / ### size.
     *  [bullet] true → markdown list item ("- " / "1. " shown as •). */
    data class Text(
        val value: TextFieldValue,
        val todoDone: Boolean? = null,
        val heading: Int = 0,
        val bullet: Boolean = false,
        val quote: Boolean = false,
        val divider: Boolean = false,
        /** Exact body substring this block was parsed from; null once edited. */
        val source: String? = null,
        /** Text the block held when parsed - a match means it was not edited. */
        val sourceText: String? = null,
        /** Separator that followed this block in the body (usually "\n"). */
        val trail: String = ""
    ) : Block
    data class Image(val fileName: String) : Block
    data class Audio(val fileName: String, val durationSec: Int) : Block
}

// Editor snapshot for undo/redo (title + content blocks).
internal data class EditorSnapshot(val title: String, val blocks: List<Block>, val indents: String)

/** How one editable line renders: markdown heading level, list item, quote.
 *  Derived from the text itself on every write, so a caret-only change cannot
 *  silently demote a heading to body text or drop a bullet. */
internal data class LineRole(val heading: Int, val bullet: Boolean, val quote: Boolean)

/**
 * Whether the "start typing" placeholder may stand in for the block at [index].
 * It only appears for a truly empty note: if any later block holds real text,
 * leading blank lines must not hide the paragraphs that follow them.
 */
internal fun showPlaceholder(blocks: List<Block>, index: Int): Boolean {
    if (index != 0) return false
    if (blocks.any { it is Block.Text && it.value.text.isNotBlank() }) return false
    val first = blocks.firstOrNull() as? Block.Text ?: return false
    return first.value.text.isBlank()
}

internal fun markdownLineRole(text: String): LineRole {
    if (text.indexOf('\n') >= 0) return LineRole(0, false, false)
    val heading = HEADING_LINE_REGEX.find(text)?.groupValues?.get(1)?.length ?: 0
    if (heading > 0) return LineRole(heading, false, false)
    return LineRole(
        heading = 0,
        bullet = BULLET_LINE_REGEX.containsMatchIn(text),
        quote = text.startsWith("> ")
    )
}

internal fun normalizeTextFieldValue(v: TextFieldValue): TextFieldValue {
    val fixed = normalizeLineBreaks(v.text)
    if (fixed === v.text) return v
    val start = v.selection.start.coerceIn(0, fixed.length)
    val end = v.selection.end.coerceIn(0, fixed.length)
    return TextFieldValue(fixed, selection = TextRange(start, end))
}

/** Identity of a save payload; equal keys mean nothing user-visible changed. */
internal fun saveKey(title: String, content: String, indents: String, tags: String): String =
    "$title\u0000$content\u0000$indents\u0000$tags"

/**
 * Builds the note body from blocks.
 *
 * A block remembers the exact substring it was parsed from. If its text is
 * still identical, that substring is written back verbatim - so moving the
 * caret (or focusing the field to open the keyboard) can never rewrite the
 * note. Only an actually edited block falls back to marker serialization.
 */
internal fun blocksToContent(blocks: List<Block>): String = blocks.joinToString("") { b ->
    when (b) {
        is Block.Text -> {
            val body = b.source?.takeIf { b.sourceText == b.value.text }
                ?: serializeRichText(b.value.annotatedString)
            val line = when (b.todoDone) {
                null -> body
                true -> TODO_DONE_PREFIX + body
                false -> TODO_OPEN_PREFIX + body
            }
            line + b.trail
        }
        is Block.Image -> "[img:${b.fileName}]"
        is Block.Audio -> "[aud:${b.fileName}|${b.durationSec}]"
    }
}

/** Plain-text serialization for copy-all / TXT / PDF export: each block is one
 *  entry, joined with "\n". Empty blocks are kept as empty strings, so blank
 *  lines and consecutive blanks survive instead of being collapsed away. */
internal fun plainTextContent(blocks: List<Block>): String = blocks.map { b ->
    when (b) {
        is Block.Text -> {
            val body = b.value.text
            when (b.todoDone) {
                null -> body
                true -> TODO_DONE_PREFIX + body
                false -> TODO_OPEN_PREFIX + body
            }
        }
        is Block.Image -> "[img:${b.fileName}]"
        is Block.Audio -> "[录音:${AudioStore.formatDuration(b.durationSec)}]"
    }
}.joinToString("\n")

internal fun parseBlocks(rawContent: String): List<Block> {
    // Guard: a malformed imported note must not crash the editor.
    // Raised to 2M chars for long-form imported books (32-chapter guide ~= 480k chars
    // was already near the old 500k cap).
    if (rawContent.length > 2_000_000) {
        return listOf(Block.Text(TextFieldValue(normalizeLineBreaks(rawContent).take(2_000_000))))
    }
    // Pasted / imported / desktop-synced text may carry \r, U+2028 or U+2029
    // instead of \n; without this the whole note renders as a single paragraph.
    val content = normalizeLineBreaks(rawContent)
    return runCatching {
    parseBlocksInner(content)
    }.getOrElse { listOf(Block.Text(TextFieldValue(content))) }
}

private fun parseBlocksInner(content: String): List<Block> {
    val imgRegex = ImageStore.MARK_REGEX
    val audRegex = AudioStore.MARK_REGEX
    // Combined matcher over both mark types, in content order.
    val marks = (imgRegex.findAll(content).map {
        Mark(index = it.range.first, length = it.value.length, text = it.value)
    } + audRegex.findAll(content).map {
        Mark(index = it.range.first, length = it.value.length, text = it.value)
    }).sortedBy { it.index }
    val out = mutableListOf<Block>()
    var last = 0
    for (m in marks) {
        if (m.index > last) {
            out.addAll(parseRichChunks(content.substring(last, m.index)))
        }
        when {
            m.text.startsWith("[img:") ->
                out.add(Block.Image(m.text.substring(5, m.text.length - 1)))
            m.text.startsWith("[aud:") -> {
                val inner = m.text.substring(5, m.text.length - 1)
                val pipe = inner.indexOf('|')
                val name = if (pipe > 0) inner.substring(0, pipe) else inner
                val secs = if (pipe > 0) inner.substring(pipe + 1).toIntOrNull() ?: 0 else 0
                out.add(Block.Audio(name, secs))
            }
        }
        last = m.index + m.length
    }
    if (last < content.length) {
        out.addAll(parseRichChunks(content.substring(last)))
    }
    if (out.isEmpty()) out.add(Block.Text(TextFieldValue("")))
    return out
}

/** Line-shape detectors used by [parseRichChunks]. Compiling a [Regex] on
 *  every line was a measurable cost on long imported chapters, so they are
 *  hoisted to file scope and reused. */
private val HEADING_LINE_REGEX = Regex("^(#{1,3})\\s")
private val BULLET_LINE_REGEX = Regex("^(?:[-*]\\s|\\d+\\.\\s)")
private val DIVIDER_LINE_REGEX = Regex("^(?:---|\\*\\*\\*|___)\\s*$")

/** Splits a plain-text run into text blocks, lifting leading to-do prefixes
 *  (☐ / ☑) out of the editable text into per-block [Block.Text.todoDone]. */
private fun parseRichChunks(text: String): List<Block> {
    if (text.isEmpty()) return emptyList()
    val lines = text.split('\n')
    val out = mutableListOf<Block>()
    val buf = StringBuilder()
    fun flush() {
        if (buf.isNotEmpty()) {
            val src = buf.toString()
            val parsed = parseRichText(src)
            out.add(Block.Text(TextFieldValue(parsed), source = src, sourceText = parsed.text))
            buf.setLength(0)
        }
    }
    for (line in lines) {
        val done = when {
            line.startsWith(TODO_DONE_PREFIX) -> true
            line.startsWith(TODO_OPEN_PREFIX) -> false
            else -> null
        }
        // Markdown headings (# / ## / ###) and list items (- / * / 1.) are
        // single-line blocks rendered larger / bulleted; stored text keeps
        // the literal markers.
        val headingLevel = HEADING_LINE_REGEX.find(line)?.groupValues?.get(1)?.length ?: 0
        val isBullet = headingLevel == 0 && BULLET_LINE_REGEX.containsMatchIn(line)
        val isQuote = headingLevel == 0 && line.startsWith("> ")
        val isDivider = headingLevel == 0 && DIVIDER_LINE_REGEX.matches(line)
        if (done != null) {
            flush()
            val src = line.substring(TODO_OPEN_PREFIX.length)
            val parsed = parseRichText(src)
            out.add(
                Block.Text(
                    TextFieldValue(parsed),
                    todoDone = done,
                    source = src,
                    sourceText = parsed.text
                )
            )
        } else if (isDivider) {
            flush()
            out.add(Block.Text(TextFieldValue(""), divider = true))
        } else if (headingLevel > 0 || isBullet || isQuote) {
            flush()
            val parsed = parseRichText(line)
            out.add(
                Block.Text(
                    TextFieldValue(parsed),
                    heading = headingLevel,
                    bullet = isBullet,
                    quote = isQuote,
                    source = line,
                    sourceText = parsed.text
                )
            )
        } else if (line.isEmpty()) {
            // 空行：先把累计的普通段落落块，再为这一空行补一个独立空块。
            // 否则列表/标题之间的空行、首尾空行在 split('\n') 后没有任何块
            // 承载，回填时块间只补一个换行，连续空行被压成单行。
            flush()
            out.add(Block.Text(TextFieldValue(""), source = "", sourceText = ""))
        } else {
            if (buf.isNotEmpty()) buf.append('\n')
            buf.append(line)
        }
    }
    flush()
    // The newlines between consecutive blocks of this run were consumed by
    // split('\n'); remember them so saving puts the line structure back.
    for (i in 0 until out.size - 1) {
        val blk = out[i]
        if (blk is Block.Text) out[i] = blk.copy(trail = "\n")
    }
    return out
}

/**
 * Manual tag editor for a note. Owns the working copy of the tag list, so the
 * surrounding screen only receives the final result. A tag typed into the field
 * but not committed with "+" still counts when Save is pressed — that is how
 * most people use the dialog.
 */
@Composable
fun EditTagsDialog(
    strings: Strings,
    initialTags: List<String>,
    primary: Color,
    subtextColor: Color,
    onDismiss: () -> Unit,
    onConfirm: (List<String>) -> Unit
) {
    var draft by remember(initialTags) { mutableStateOf(initialTags) }
    var input by remember { mutableStateOf("") }

    fun sanitize(raw: String): String = raw.trim().trimStart('#')

    fun commit(raw: String) {
        val tag = sanitize(raw)
        if (tag.isBlank() || tag.contains(Regex("[\\s#]")) || draft.contains(tag)) return
        draft = draft + tag
        input = ""
    }

    DebugLog.dialog("editor.tag-picker")
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.editTags) },
        text = {
            Column {
                if (draft.isEmpty()) {
                    Text(strings.noTags, color = subtextColor)
                    Spacer(Modifier.height(8.dp))
                } else {
                    draft.forEach { tag ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = primary.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(50),
                                contentColor = primary
                            ) {
                                Text(
                                    "#$tag",
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            Spacer(Modifier.weight(1f))
                            IconButton(onClick = { draft = draft - tag }) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = strings.delete,
                                    tint = subtextColor,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        modifier = Modifier.weight(1f),
                        placeholder = { Text(strings.tagNameHint, color = subtextColor) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { commit(input) })
                    )
                    Spacer(Modifier.width(8.dp))
                    IconButton(onClick = { commit(input) }) {
                        Icon(Icons.Filled.Add, contentDescription = strings.addTag, tint = primary)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val pending = sanitize(input)
                val finalTags = if (
                    pending.isNotBlank() && !pending.contains(Regex("[\\s#]")) &&
                    !draft.contains(pending)
                ) draft + pending else draft
                onConfirm(finalTags)
            }) {
                Text(strings.templateSave)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}

private data class Mark(val index: Int, val length: Int, val text: String)

/** Obsidian-style backlinks: notes whose content links to [title] via
 *  `[[title]]`. Returns (linking note title, snippet around the link). */
internal fun findBacklinks(title: String, notes: List<Note>): List<Pair<String, String>> {
    if (title.isBlank()) return emptyList()
    val out = mutableListOf<Pair<String, String>>()
    for (note in notes) {
        if (note.title == title) continue
        val content = note.content
        val regex = Regex("\\[\\[" + Regex.escape(title) + "\\]\\]")
        for (m in regex.findAll(content)) {
            val start = (m.range.first - 40).coerceAtLeast(0)
            val end = (m.range.last + 1 + 40).coerceAtMost(content.length)
            val snippet = content.substring(start, end)
                .replace('\n', ' ')
                .trim()
            out.add(note.title to snippet)
            break // one snippet per linking note is enough
        }
    }
    return out
}

/** Obsidian-style unlinked mentions: notes whose [title] appears as plain text
 *  in [currentContent] but is NOT wrapped in `[[...]]`. Already-linked titles are
 *  masked out first so they never show up here. Returns (note title, snippet). */
internal fun findUnlinkedMentions(
    currentTitle: String,
    currentContent: String,
    notes: List<Note>
): List<Pair<String, String>> {
    if (currentContent.isBlank()) return emptyList()
    // Mask every [[...]] span with spaces so already-linked titles are ignored.
    val masked = BACKLINK_REGEX.replace(currentContent) { " ".repeat(it.value.length) }
    val out = mutableListOf<Pair<String, String>>()
    val seen = HashSet<String>()
    for (note in notes) {
        val title = note.title
        if (title.isBlank() || title.length < 2) continue
        if (title == currentTitle) continue
        val idx = masked.indexOf(title)
        if (idx < 0) continue
        val start = (idx - 40).coerceAtLeast(0)
        val end = (idx + title.length + 40).coerceAtMost(masked.length)
        val snippet = masked.substring(start, end).replace('\n', ' ').trim()
        if (seen.add(title)) out.add(title to snippet)
    }
    return out
}

/** One related note: title + relevance score + human relation keys. */
internal data class RelatedNote(
    val title: String,
    val score: Float,
    val relations: List<String>
)

/** Obsidian graph, simplified to a ranked list. Direct relations are
 *  strong (link / backlink / mention in either direction); indirect ones
 *  come from shared links or shared mentions with a third note. */
internal fun findRelatedNotes(
    currentTitle: String,
    currentContent: String,
    notes: List<Note>
): List<RelatedNote> {
    if (currentTitle.isBlank()) return emptyList()
    val linkTargets = { content: String ->
        BACKLINK_REGEX.findAll(content).map { it.value.substring(2, it.value.length - 2) }.toSet()
    }
    val mentionsOf = { content: String, notes: List<Note>, self: String ->
        val masked = BACKLINK_REGEX.replace(content) { " ".repeat(it.value.length) }
        notes.filter { it.title != self && it.title.length >= 2 && masked.contains(it.title) }
            .map { it.title }.toSet()
    }
    val linksOfC = linkTargets(currentContent)
    val mentionsOfC = mentionsOf(currentContent, notes, currentTitle)
    val maskedC = BACKLINK_REGEX.replace(currentContent) { " ".repeat(it.value.length) }

    val out = mutableListOf<RelatedNote>()
    for (n in notes) {
        val nTitle = n.title
        if (nTitle.isBlank() || nTitle == currentTitle) continue
        val relations = mutableListOf<String>()
        var score = 0f

        val linksOfN = linkTargets(n.content)
        val maskedN = BACKLINK_REGEX.replace(n.content) { " ".repeat(it.value.length) }

        // 1. This note links to N.
        if (nTitle in linksOfC) { score += 3f; relations.add("linked") }
        // 2. N links back to this note.
        if (currentTitle in linksOfN) { score += 3f; relations.add("backlinked") }
        // 3. This note mentions N (plain text).
        if (nTitle in mentionsOfC) { score += 1.5f; relations.add("mentioned") }
        // 4. N mentions this note (plain text).
        if (maskedN.contains(currentTitle)) { score += 1.5f; relations.add("mentionedBy") }
        // 5. Shared third-party links.
        val sharedLinks = (linksOfC intersect linksOfN).count { it.isNotBlank() }
        if (sharedLinks > 0) { score += minOf(sharedLinks, 6) * 0.5f; relations.add("shared") }
        // 6. Shared third-party mentions.
        val sharedMentions = mentionsOfC.count { m -> m != nTitle && maskedN.contains(m) }
        if (sharedMentions > 0) { score += minOf(sharedMentions, 4) * 0.25f; relations.add("sharedMention") }

        if (relations.isNotEmpty()) out.add(RelatedNote(nTitle, score, relations))
    }
    return out.sortedByDescending { it.score }.take(30)
}
