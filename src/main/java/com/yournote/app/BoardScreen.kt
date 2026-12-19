package com.yournote.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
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
 * Mirrors the web board at /board: the list endpoint returns ids, timestamps,
 * and any author reply; each body is fetched separately, and a single body
 * failure only blanks that one card. The reply action is admin-only: it asks
 * for the admin token, which the server checks before storing anything.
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

    // Reply dialog state.
    var replyTarget by remember { mutableStateOf<PublicBoard.Item?>(null) }
    var replyText by remember { mutableStateOf("") }
    var adminToken by remember { mutableStateOf("") }
    var replyBusy by remember { mutableStateOf(false) }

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

                                if (entry.reply.isNotBlank()) {
                                    Spacer(Modifier.height(10.dp))
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(primary.copy(alpha = 0.08f))
                                            .padding(horizontal = 12.dp, vertical = 10.dp)
                                    ) {
                                        Text(
                                            strings.boardReply,
                                            color = primary,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            entry.reply,
                                            color = textColor,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        if (entry.replyT > 0) {
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                fmt.format(Date(entry.replyT)),
                                                color = subtextColor,
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(
                                        enabled = !replyBusy,
                                        onClick = {
                                            replyTarget = entry
                                            replyText = entry.reply
                                            adminToken = ""
                                            DebugLog.action("board.reply")
                                        }
                                    ) {
                                        Text(strings.boardReplyAction, color = primary)
                                    }
                                }
                            }
                            HorizontalDivider(color = subtextColor.copy(alpha = 0.15f))
                        }
                    }
                }
            }
        }
    }

    replyTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { if (!replyBusy) replyTarget = null },
            title = { Text(strings.boardReplyTitle) },
            text = {
                Column {
                    OutlinedTextField(
                        value = adminToken,
                        onValueChange = { adminToken = it },
                        placeholder = { Text(strings.boardAdminToken) },
                        visualTransformation = PasswordVisualTransformation(),
                        minLines = 1,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = replyText,
                        onValueChange = { replyText = it },
                        placeholder = { Text(strings.boardReplyHint) },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !replyBusy,
                    onClick = {
                        replyBusy = true
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) {
                                PublicBoard.reply(target.id, replyText, adminToken)
                            }
                            replyBusy = false
                            if (ok) {
                                replyTarget = null
                                load(true)
                            } else {
                                android.widget.Toast.makeText(
                                    context, strings.boardReplyFailed, android.widget.Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    }
                ) {
                    Text(strings.boardReplySubmit, color = primary)
                }
            },
            dismissButton = {
                TextButton(onClick = { replyTarget = null }) {
                    Text(strings.done, color = textColor)
                }
            }
        )
    }
}
