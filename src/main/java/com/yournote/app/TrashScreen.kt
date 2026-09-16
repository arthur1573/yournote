package com.yournote.app

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ─── Trash Screen ──────────────────────────────────────────────
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrashScreen(
    viewModel: NotesViewModel,
    themeState: AppThemeState,
    onNavigateUp: () -> Unit
) {
    val trashNotes by viewModel.trashNotes.collectAsStateWithLifecycle()
    val strings = resolveStrings(themeState.language)
    val textColor = if (themeState.darkMode) DarkText else LightText
    val subtextColor = if (themeState.darkMode) DarkSubtext else LightSubtext
    val cardBg = if (themeState.darkMode) DarkCard else LightCard
    val bgColor = if (themeState.darkMode) DarkBg else LightBg
    val context = LocalContext.current

    var noteToDelete by remember { mutableStateOf<Note?>(null) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showEmptyDialog by remember { mutableStateOf(false) }
    var selectionMode by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(setOf<Int>()) }

    fun toggleSelect(id: Int) {
        selected = if (id in selected) selected - id else selected + id
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.trashTitle, color = textColor) },
                navigationIcon = {
                    TextButton(onClick = {
                        if (selectionMode) {
                            selectionMode = false
                            selected = emptySet()
                        } else onNavigateUp()
                    }) {
                        Text(if (selectionMode) strings.cancel else strings.back, color = textColor)
                    }
                },
                actions = {
                    if (selectionMode) {
                        TextButton(onClick = {
                            selected = if (selected.size == trashNotes.size) emptySet<Int>()
                            else trashNotes.map { it.id }.toSet()
                        }) {
                            Text(strings.trashSelectAll, color = textColor)
                        }
                        TextButton(
                            onClick = {
                                val toRestore = trashNotes.filter { it.id in selected }
                                toRestore.forEach { viewModel.restoreNote(it) }
                                selectionMode = false
                                selected = emptySet<Int>()
                                Toast.makeText(context, strings.restoreSelected(toRestore.size), Toast.LENGTH_SHORT).show()
                            },
                            enabled = selected.isNotEmpty()
                        ) {
                            Text(strings.restoreSelected(selected.size), color = textColor)
                        }
                        TextButton(
                            onClick = {
                                val toDelete = trashNotes.filter { it.id in selected }
                                toDelete.forEach { viewModel.deleteForever(it) }
                                selectionMode = false
                                selected = emptySet<Int>()
                                Toast.makeText(context, strings.deleteSelected(toDelete.size), Toast.LENGTH_SHORT).show()
                            },
                            enabled = selected.isNotEmpty()
                        ) {
                            Text(strings.deleteSelected(selected.size), color = Color.Red)
                        }
                    } else if (trashNotes.isNotEmpty()) {
                        TextButton(onClick = { selectionMode = true }) {
                            Text(strings.trashSelect, color = textColor)
                        }
                        TextButton(onClick = { showEmptyDialog = true }) {
                            Text(strings.emptyTrash, color = textColor)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = bgColor)
            )
        },
        containerColor = bgColor
    ) { padding ->
        if (trashNotes.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = null,
                        modifier = Modifier.size(80.dp),
                        tint = subtextColor
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(strings.trashIsEmpty, color = subtextColor, style = MaterialTheme.typography.bodyLarge)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        strings.trashRetention,
                        color = subtextColor,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(trashNotes, key = { it.id }) { note ->
                    TrashCard(
                        note = note,
                        strings = strings,
                        textColor = textColor,
                        subtextColor = subtextColor,
                        cardBg = cardBg,
                        selectionMode = selectionMode,
                        selected = note.id in selected,
                        onToggleSelect = { toggleSelect(note.id) },
                        onRestore = {
                            if (selectionMode) toggleSelect(note.id)
                            else {
                                viewModel.restoreNote(note)
                                Toast.makeText(context, strings.noteRestored, Toast.LENGTH_SHORT).show()
                            }
                        },
                        onDeleteForever = {
                            noteToDelete = note
                            showDeleteDialog = true
                        }
                    )
                }
            }
        }
    }

    if (showDeleteDialog && noteToDelete != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(strings.deleteForeverTitle) },
            text = { Text(strings.deleteForeverText) },
            confirmButton = {
                TextButton(onClick = {
                    noteToDelete?.let { viewModel.deleteForever(it) }
                    showDeleteDialog = false
                    noteToDelete = null
                }) {
                    Text(strings.delete, color = Color.Red)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showDeleteDialog = false
                    noteToDelete = null
                }) {
                    Text(strings.cancel)
                }
            }
        )
    }

    if (showEmptyDialog) {
        AlertDialog(
            onDismissRequest = { showEmptyDialog = false },
            title = { Text(strings.emptyTrashTitle) },
            text = { Text(strings.emptyTrashText(trashNotes.size)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.emptyTrash()
                    showEmptyDialog = false
                    Toast.makeText(context, strings.trashEmptied, Toast.LENGTH_SHORT).show()
                }) {
                    Text(strings.emptyTrash, color = Color.Red)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEmptyDialog = false }) {
                    Text(strings.cancel)
                }
            }
        )
    }
}

// ─── Trash Card ────────────────────────────────────────────────
@Composable
fun TrashCard(
    note: Note,
    strings: Strings,
    textColor: Color,
    subtextColor: Color,
    cardBg: Color,
    selectionMode: Boolean = false,
    selected: Boolean = false,
    onToggleSelect: () -> Unit = {},
    onRestore: () -> Unit,
    onDeleteForever: () -> Unit
) {
    val dateFormat = remember(strings.datePattern) { SimpleDateFormat(strings.datePattern, Locale.getDefault()) }
    val deletedDate = note.deletedAt?.let { dateFormat.format(Date(it)) } ?: ""

    Card(
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) cardBg.copy(alpha = 0.5f) else cardBg
        ),
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = { if (selectionMode) onToggleSelect() },
                onLongClick = { if (!selectionMode) onToggleSelect() }
            )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (selectionMode) {
                    Icon(
                        if (selected) Icons.Default.Check else Icons.Default.Close,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = if (selected) Color(0xFF2E7D32) else subtextColor
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = note.title.ifBlank { strings.untitledNote },
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = textColor
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = strings.deletedAt(deletedDate),
                style = MaterialTheme.typography.labelSmall.copy(
                    color = subtextColor
                )
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = note.content.ifBlank { strings.noContent },
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = subtextColor
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onRestore) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.restore)
                }
                Spacer(modifier = Modifier.width(4.dp))
                TextButton(onClick = onDeleteForever) {
                    Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp), tint = Color.Red)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.delete, color = Color.Red)
                }
            }
        }
    }
}
