package com.yournote.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
 * Public feedback board as its own page, reached from Settings.
 *
 * Mirrors the web board at /board: the list endpoint only returns ids and
 * timestamps, each body is fetched separately, and a single body failure only
 * blanks that one card.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BoardScreen(
    themeState: AppThemeState,
    onNavigateUp: () -> Unit
) {
    val strings = resolveStrings(themeState.language)
    val textColor = if (themeState.darkMode) DarkText else LightText
    val subtextColor = if (themeState.darkMode) DarkSubtext else LightSubtext
    val bgColor = if (themeState.darkMode) DarkBg else LightBg
    val primary = themeColorOf(themeState.themeColor).primary
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var items by remember { mutableStateOf<List<PublicBoard.Item>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }

    fun load(force: Boolean) {
        if (busy) return
        busy = true
        scope.launch {
            val fresh = withContext(Dispatchers.IO) { PublicBoard.fetch() }
            items = fresh
            failed = fresh.isEmpty()
            busy = false
        }
    }

    LaunchedEffect(Unit) { load(true) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.board, color = textColor) },
                navigationIcon = {
                    TextButton(onClick = onNavigateUp) {
                        Text(strings.back, color = textColor)
                    }
                },
                actions = {
                    TextButton(
                        enabled = !busy,
                        onClick = { DebugLog.action("board.refresh"); load(true) }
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
            onRefresh = { load(true) },
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when {
                failed -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(strings.boardLoadFailed, color = subtextColor, style = MaterialTheme.typography.bodyMedium)
                }
                items.isEmpty() -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(strings.boardEmpty, color = subtextColor, style = MaterialTheme.typography.bodyMedium)
                }
                else -> {
                    val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(items, key = { it.id }) { entry ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(bgColor)
                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                            ) {
                                Text(
                                    fmt.format(Date(entry.t)),
                                    color = subtextColor,
                                    style = MaterialTheme.typography.labelSmall
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    entry.text.ifBlank { strings.boardEmpty },
                                    color = textColor,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Normal
                                )
                            }
                            HorizontalDivider(color = subtextColor.copy(alpha = 0.15f))
                        }
                    }
                }
            }
        }
    }
}
