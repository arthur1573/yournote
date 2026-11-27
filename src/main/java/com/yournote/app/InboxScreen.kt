package com.yournote.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Inbox as its own page, reached from Settings.
 *
 * It used to expand inline inside the settings card, which meant the history
 * competed for space with every other setting and the unread badge lived on a
 * row that also did other things. A dedicated page gives the list the whole
 * screen, a pull-to-refresh gesture, and its own back navigation.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InboxScreen(
    themeState: AppThemeState,
    onNavigateUp: () -> Unit
) {
    val strings = resolveStrings(themeState.language)
    val textColor = if (themeState.darkMode) DarkText else LightText
    val subtextColor = if (themeState.darkMode) DarkSubtext else LightSubtext
    val bgColor = if (themeState.darkMode) DarkBg else LightBg
    val cardBg = if (themeState.darkMode) DarkCard else LightCard
    val primary = themeColorOf(themeState.themeColor).primary
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var messages by remember { mutableStateOf(Inbox.history(context)) }
    // Snapshot of what was unread when the page opened: marking them read
    // immediately would erase the very thing the user came to see.
    var highlighted by remember { mutableStateOf(Inbox.readIds(context)) }
    var busy by remember { mutableStateOf(false) }

    fun markAllRead() {
        Inbox.markRead(context, messages.map { it.id })
    }

    LaunchedEffect(Unit) {
        // Consume the badge for next time, but keep this visit's highlight.
        markAllRead()
        // Opening the page is an explicit "show me what's new", so it always
        // hits the network instead of trusting whatever the cache holds.
        messages = withContext(Dispatchers.IO) { Inbox.refresh(context, force = true) }
    }

    // While the page stays open it keeps polling, so a note published after
    // the user opened it appears without a pull-down. Cancelled with the page.
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(60_000)
            val fresh = withContext(Dispatchers.IO) { Inbox.refresh(context, force = true) }
            if (fresh.map { it.id } != messages.map { it.id }) {
                messages = fresh
                highlighted = Inbox.readIds(context)
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.inbox, color = textColor) },
                navigationIcon = {
                    TextButton(onClick = onNavigateUp) {
                        Text(strings.back, color = textColor)
                    }
                },
                actions = {
                    TextButton(
                        enabled = !busy,
                        onClick = {
                            if (busy) return@TextButton
                            DebugLog.action("inbox.refresh")
                            busy = true
                            scope.launch {
                                messages = withContext(Dispatchers.IO) { Inbox.refresh(context, true) }
                                highlighted = Inbox.readIds(context)
                                busy = false
                            }
                        }
                    ) {
                        Text(strings.inboxRefresh, color = if (busy) subtextColor else primary)
                    }
                }
            )
        },
        containerColor = bgColor
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = busy,
            onRefresh = {
                if (!busy) {
                    busy = true
                    scope.launch {
                        messages = withContext(Dispatchers.IO) { Inbox.refresh(context, true) }
                        highlighted = Inbox.readIds(context)
                        busy = false
                    }
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (messages.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(strings.inboxEmpty, color = subtextColor, style = MaterialTheme.typography.bodyMedium)
                }
            } else {
                val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(messages, key = { it.id }) { msg ->
                        val unread = msg.id !in highlighted
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (unread) cardBg else Color.Transparent)
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    fmt.format(Date(msg.t)),
                                    color = subtextColor,
                                    style = MaterialTheme.typography.labelSmall
                                )
                                if (unread) {
                                    Spacer(Modifier.width(6.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .background(primary, CircleShape)
                                    )
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                inboxTextFor(msg, themeState.language == "en", strings),
                                color = if (unread) textColor else subtextColor,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (unread) FontWeight.Medium else FontWeight.Normal
                            )
                        }
                        HorizontalDivider(color = subtextColor.copy(alpha = 0.15f))
                    }
                }
            }
        }
    }
}

private val CJK = Regex("[\\u3400-\\u4dbf\\u4e00-\\u9fff]")
private val RELEASE_HEADER = Regex("^\\s*v([0-9.]+)\\s*[（(](\\d+)[）)]\\s*已发布.*$")

/**
 * The inbox is written by the developer in Chinese. With the UI in English a
 * Chinese body would be the only untranslated string in the app, so the
 * boilerplate of a release note is rebuilt in English: the version line,
 * the ASCII commit bullets, and a fixed footer. Anything with no English
 * equivalent falls back to a one-line English notice instead of leaking the
 * original text.
 */
private fun inboxTextFor(msg: Inbox.Message, english: Boolean, strings: Strings): String {
    if (!english) return msg.text
    if (!CJK.containsMatchIn(msg.text)) return msg.text

    val lines = msg.text.lines()
    val header = lines.firstOrNull()?.trim()?.let { RELEASE_HEADER.find(it) }
    if (header == null) return strings.inboxEnglishDevReply

    val sb = StringBuilder()
    sb.append("v").append(header.groupValues[1]).append(" (").append(header.groupValues[2]).append(") released")
    lines.drop(1).forEach { raw ->
        val line = raw.trim()
        if (line.startsWith("- ") && !CJK.containsMatchIn(line)) {
            sb.append("\n").append(line)
        }
    }
    sb.append("\n\n").append(strings.inboxEnglishFooter)
    return sb.toString()
}
