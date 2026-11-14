package com.yournote.app

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * The in-app inbox list, shared by the home screen menu and Settings so both
 * entry points look and behave the same.
 *
 * Unread bookkeeping is the caller's job (mark all as read when opening), which
 * keeps this composable a pure renderer.
 */
@Composable
fun InboxDialog(
    messages: List<Inbox.Message>,
    strings: Strings,
    loaded: Boolean = true,
    onClose: () -> Unit,
) {
    val body = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val accent = MaterialTheme.colorScheme.primary
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(strings.inbox) },
        text = {
            when {
                !loaded -> Text(strings.updateChecking, color = muted)
                messages.isEmpty() -> Text(strings.inboxEmpty, color = muted)
                else -> Column(
                    modifier = Modifier
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    messages.forEach { msg ->
                        Text(
                            SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(msg.t)),
                            color = muted,
                            style = MaterialTheme.typography.labelSmall
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            msg.text,
                            color = body,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(Modifier.height(14.dp))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onClose) { Text(strings.close, color = accent) }
        }
    )
}
