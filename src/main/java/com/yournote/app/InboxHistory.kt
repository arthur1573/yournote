package com.yournote.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * The inbox rendered inline inside its settings card, not as a dialog.
 *
 * A dialog had two problems: it covered the screen (so a long list scrolled in
 * a 420dp box), and it could only ever show the one cached snapshot. Inline,
 * the history simply scrolls with the settings page.
 *
 * Unread entries keep full contrast plus a dot; read ones drop to the muted
 * colour so the newest still stands out without an extra divider.
 */
@Composable
fun InboxHistory(
    messages: List<Inbox.Message>,
    readIds: Set<String>,
    empty: String,
    textColor: Color,
    subtextColor: Color,
    accent: Color,
) {
    val fmt = SimpleDateFormat("MM-dd HH:mm", Locale.getDefault())
    Column(
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 6.dp)
    ) {
        if (messages.isEmpty()) {
            Text(empty, color = subtextColor, style = MaterialTheme.typography.bodySmall)
        } else {
            messages.forEach { msg ->
                val unread = msg.id !in readIds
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
                                .background(accent, CircleShape)
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    msg.text,
                    color = if (unread) textColor else subtextColor,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (unread) FontWeight.Medium else FontWeight.Normal
                )
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}
