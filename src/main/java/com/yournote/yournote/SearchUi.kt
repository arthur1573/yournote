package com.yournote.yournote

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Returns all case-insensitive match ranges of [query] inside [text].
 */
fun findMatches(text: String, query: String): List<IntRange> {
    if (query.isBlank() || text.isBlank()) return emptyList()
    val t = text.lowercase()
    val q = query.lowercase()
    val matches = mutableListOf<IntRange>()
    var idx = 0
    while (idx <= t.length - q.length) {
        val found = t.indexOf(q, idx)
        if (found < 0) break
        matches.add(found until found + q.length)
        idx = found + q.length
    }
    return matches
}

/**
 * Returns [text] with every [query] match highlighted.
 */
fun buildHighlighted(text: String, query: String, highlightColors: List<Color>): AnnotatedString {
    if (query.isBlank()) return AnnotatedString(text)
    return buildAnnotatedString {
        append(text)
        findMatches(text, query).forEachIndexed { i, range ->
            addStyle(
                SpanStyle(background = highlightColors[i % highlightColors.size]),
                range.first,
                range.last + 1
            )
        }
    }
}

/**
 * Builds up to [max] snippet AnnotatedStrings, one per match in [text],
 * each showing the match with a little surrounding context.
 */
fun buildSnippets(
    text: String,
    query: String,
    highlightColors: List<Color>,
    max: Int = 2,
    startIndex: Int = 0
): List<AnnotatedString> {
    if (query.isBlank() || text.isBlank()) return emptyList()
    val matches = findMatches(text, query).take(max)
    return matches.mapIndexed { i, range ->
        val colorIndex = startIndex + i
        val contextBefore = 18
        val contextAfter = 70
        val start = maxOf(0, range.first - contextBefore)
        val end = minOf(text.length, range.last + 1 + contextAfter)
        val snippet = buildString {
            if (start > 0) append("…")
            append(text, start, end)
            if (end < text.length) append("…")
        }
        buildHighlighted(snippet, query, listOf(highlightColors[colorIndex % highlightColors.size]))
    }
}

// ─── Search result card (shown in the list while searching) ─────
@Composable
fun SearchResultCard(
    note: Note,
    query: String,
    highlightColors: List<Color>,
    textColor: Color,
    subtextColor: Color,
    cardBg: Color,
    onOpenMatch: (Int) -> Unit
) {
    val titleText = note.title.ifBlank { "Untitled Note" }
    val titleMatchCount = findMatches(titleText, query).size
    val snippets = buildSnippets(note.content, query, highlightColors, max = 2, startIndex = titleMatchCount)
    val dateFormat = remember { SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault()) }
    val dateStr = dateFormat.format(Date(note.timestamp))

    Card(
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onOpenMatch(0) }
                .padding(14.dp)
        ) {
            Text(
                text = buildHighlighted(titleText, query, highlightColors),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = textColor
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(6.dp))
            if (snippets.isEmpty()) {
                Text(
                    text = "No content",
                    style = MaterialTheme.typography.bodyMedium.copy(color = subtextColor)
                )
            } else {
                snippets.forEachIndexed { index, snippet ->
                    Text(
                        text = snippet,
                        style = MaterialTheme.typography.bodyMedium.copy(color = subtextColor),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .clickable { onOpenMatch(titleMatchCount + index) }
                            .padding(vertical = 3.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.Schedule,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = subtextColor
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = dateStr,
                    style = MaterialTheme.typography.labelSmall.copy(color = subtextColor)
                )
            }
        }
    }
}

// ─── Read-only preview with all matches highlighted & selectable ──
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchResultScreen(
    note: Note,
    query: String,
    initialMatch: Int,
    highlightColors: List<Color>,
    onBack: () -> Unit,
    onEdit: () -> Unit
) {
    val bgGradient = Brush.verticalGradient(NoteGradient)
    val textColor = Color.White

    val titleText = note.title.ifBlank { "Untitled Note" }
    val titleLen = titleText.length

    val allMatches = remember(note.id, query) {
        val titleMatches = findMatches(titleText, query)
        val contentMatches = findMatches(note.content, query)
        buildList {
            titleMatches.forEach { add(it) }
            contentMatches.forEach {
                add(it.first + titleLen + 2 until it.last + 1 + titleLen + 2)
            }
        }
    }
    val matchCount = allMatches.size

    var currentIndex by remember { mutableIntStateOf(initialMatch.coerceIn(0, (matchCount - 1).coerceAtLeast(0))) }
    val scrollState = rememberScrollState()
    var layoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }

    val full = remember(note.id, query) {
        val titleMatches = findMatches(titleText, query)
        buildAnnotatedString {
            append(buildHighlighted(titleText, query, highlightColors))
            addStyle(
                SpanStyle(fontWeight = FontWeight.Bold, fontSize = 20.sp, color = textColor),
                0,
                titleLen
            )
            append("\n\n")
            val contentBase = titleLen + 2
            append(note.content)
            findMatches(note.content, query).forEachIndexed { i, range ->
                val colorIndex = titleMatches.size + i
                addStyle(
                    SpanStyle(background = highlightColors[colorIndex % highlightColors.size]),
                    contentBase + range.first,
                    contentBase + range.last + 1
                )
            }
        }
    }

    LaunchedEffect(currentIndex, layoutResult) {
        val res = layoutResult ?: return@LaunchedEffect
        val target = allMatches.getOrNull(currentIndex)?.first ?: return@LaunchedEffect
        val top = res.getBoundingBox(target).top
        scrollState.animateScrollTo((top - 96).toInt().coerceAtLeast(0))
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(bgGradient),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (matchCount > 0) "Match ${currentIndex + 1} of $matchCount" else "No matches",
                        color = textColor
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = textColor)
                    }
                },
                actions = {
                    if (matchCount > 0) {
                        IconButton(onClick = {
                            currentIndex = (currentIndex - 1 + matchCount) % matchCount
                        }) {
                            Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Previous match", tint = textColor)
                        }
                        IconButton(onClick = {
                            currentIndex = (currentIndex + 1) % matchCount
                        }) {
                            Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Next match", tint = textColor)
                        }
                    }
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit note", tint = textColor)
                    }
                },
                colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent
                )
            )
        },
        containerColor = Color.Transparent
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Text(
                text = full,
                style = MaterialTheme.typography.bodyLarge.copy(
                    color = textColor,
                    lineHeight = 26.sp
                ),
                onTextLayout = { layoutResult = it }
            )
            Spacer(modifier = Modifier.height(120.dp))
        }
    }
}
