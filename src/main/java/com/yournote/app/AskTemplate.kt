// yournote · 本地问答 Sheet 与模板 Sheet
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

/** Offline "ask my notes" bottom sheet: local retrieval-based Q&A with no
 *  network, no LLM, no model files. Typing a question ranks all notes by
 *  keyword hits (title-weighted, CJK bigram tokenization) and shows matched
 *  notes with snippets; tapping a hit opens the note. */
/** One message in the offline chat: a user question or the generated answer
 *  (local retrieval summary, or on-device LLM stream) with source note hits. */
private data class AskChatMsg(
    val isUser: Boolean,
    val text: String,
    val hits: List<LocalAnswerEngine.Hit> = emptyList(),
    val generating: Boolean = false
)

/** Offline "ask my notes" chat: fully local Q&A. When the on-device LLM is
 *  ready the question is answered by the local model with retrieved-note
 *  context (RAG, streamed token by token); otherwise it falls back to the
 *  rule-based retrieval summary. No network ever. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AskSheet(
    notes: List<Note>,
    onDismiss: () -> Unit,
    onOpenNote: (Int) -> Unit,
    strings: Strings,
    themeState: AppThemeState
) {
    val textColor = if (themeState.darkMode) DarkText else LightText
    val subtextColor = if (themeState.darkMode) DarkSubtext else LightSubtext
    val primary = themeColorOf(themeState.themeColor).primary
    val cardBg = if (themeState.darkMode) DarkCard else LightCard
    var messages by remember { mutableStateOf(listOf<AskChatMsg>()) }
    var input by remember { mutableStateOf("") }
    var generateJob by remember { mutableStateOf<Job?>(null) }
    val pickerCtx = LocalContext.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    /**
     * Collapses consecutive duplicate sentences from the streamed answer.
     * Small on-device models tend to repeat themselves; we keep the first
     * occurrence of any run of identical sentences so the reply reads clean.
     */
    fun dedupeRepeated(text: String): String {
        if (text.length < 12) return text
        val parts = text.split(Regex("(?<=[。！？!?；;\\n])"))
        if (parts.size < 3) return text
        val out = mutableListOf<String>()
        for (p in parts) {
            val trimmed = p.trim()
            if (trimmed.isBlank()) {
                out.add(p)
                continue
            }
            if (trimmed == out.lastOrNull()?.trim()) continue
            out.add(p)
        }
        return out.joinToString("")
    }

    fun updateLastBot(text: String, hits: List<LocalAnswerEngine.Hit> = emptyList(), generating: Boolean = false) {
        val msgs = messages
        if (msgs.isNotEmpty() && !msgs.last().isUser) {
            val display = dedupeRepeated(text)
            messages = msgs.dropLast(1) + AskChatMsg(isUser = false, text = display, hits = hits, generating = generating)
            if (generating || display.isNotBlank()) {
                // Keep the newest tokens in view while the answer streams.
                scope.launch {
                    runCatching { listState.scrollToItem(messages.lastIndex) }
                }
            }
        }
    }

    fun stopGeneration() {
        generateJob?.cancel()
        updateLastBot(messages.lastOrNull()?.text.orEmpty(), generating = false)
    }

    fun send() {
        val q = input.trim()
        if (q.isEmpty() || generateJob?.isActive == true) return
        input = ""
        messages = messages + AskChatMsg(isUser = true, text = q)
        messages = messages + AskChatMsg(isUser = false, text = "", generating = true)
        generateJob = scope.launch {
            // Fully offline: keyword retrieval over the local note index.
            val answer = LocalAnswerEngine.answer(q, notes)
            val body = if (answer.totalHits == 0) {
                strings.askNoMatch
            } else {
                buildString {
                    append(strings.askIntro(answer.totalHits, answer.notes.size))
                    if (answer.points.isNotEmpty()) {
                        append("\n\n")
                        answer.points.forEach { append("• ").append(it).append("\n") }
                    }
                }.trim()
            }
            updateLastBot(body, hits = answer.notes)
            scope.launch { listState.animateScrollToItem(messages.lastIndex) }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth()
                .widthIn(max = 760.dp)
                .background(cardBg)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(strings.askMyNotes, style = MaterialTheme.typography.titleMedium, color = textColor)
                Spacer(Modifier.weight(1f))
                val badge = strings.askOffline
                Text(
                    badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(primary.copy(alpha = 0.12f))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "✕",
                    style = MaterialTheme.typography.titleLarge,
                    color = subtextColor,
                    modifier = Modifier
                        .clip(RoundedCornerShape(24.dp))
                        .clickable { DebugLog.action("dialog.close"); onDismiss() }
                        .padding(horizontal = 12.dp, vertical = 2.dp)
                )
            }
            Spacer(Modifier.height(10.dp))

            Spacer(Modifier.height(10.dp))
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.width(8.dp))
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = { Text(strings.askHint, color = subtextColor) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { send() })
                )
                Spacer(Modifier.width(8.dp))
                val isGenerating = messages.lastOrNull()?.isUser == false &&
                    messages.lastOrNull()?.generating == true
                if (isGenerating) {
                    // Stop button while the answer is streaming.
                    Button(
                        onClick = { stopGeneration() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Text(strings.askStop)
                    }
                } else {
                    Button(
                        onClick = { send() },
                        enabled = input.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = primary)
                    ) {
                        Text(strings.askSend)
                    }
                }
                }
                Spacer(Modifier.height(10.dp))
            }

            LazyColumn(state = listState, modifier = Modifier.weight(1f)) {
                if (messages.isEmpty()) {
                    item {
                        Text(
                            strings.askWelcome,
                            color = subtextColor,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier
                                .padding(vertical = 24.dp)
                                .fillMaxWidth()
                        )
                    }
                }
                items(messages.size) { i ->
                    val m = messages[i]
                    if (m.isUser) {
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                            Text(
                                m.text,
                                color = Color.White,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(primary)
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(cardBg)
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Text(
                                if (m.generating && m.text.isBlank()) "…" else m.text,
                                color = textColor,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            if (m.hits.isNotEmpty()) {
                                Spacer(Modifier.height(10.dp))
                                Text(strings.askSource, color = primary, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.height(4.dp))
                                m.hits.take(4).forEach { hit ->
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(primary.copy(alpha = 0.08f))
                                            .clickable { DebugLog.action("ask.source-hit"); onOpenNote(hit.noteId) }
                                            .padding(horizontal = 10.dp, vertical = 8.dp)
                                    ) {
                                        Text(hit.title, color = primary, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        if (hit.snippet.isNotBlank()) {
                                            Spacer(Modifier.height(2.dp))
                                            Text(hit.snippet, color = subtextColor, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                    Spacer(Modifier.height(4.dp))
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
}

/** New-note template library sheet: "blank" plus built-in & user templates.
 *  Picking a template creates the note with its {{date}}/{{time}} variables
 *  already resolved. "Manage" opens the template management sheet. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TemplateSheet(
    templates: List<TemplateEntity>,
    onDismiss: () -> Unit,
    onPick: (TemplateEntity) -> Unit,
    onManage: () -> Unit,
    strings: Strings,
    themeState: AppThemeState
) {
    val textColor = if (themeState.darkMode) DarkText else LightText
    val subtextColor = if (themeState.darkMode) DarkSubtext else LightSubtext
    val primary = themeColorOf(themeState.themeColor).primary
    val cardBg = if (themeState.darkMode) DarkCard else LightCard

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
        ) {
            Text(strings.templateLibrary, style = MaterialTheme.typography.titleMedium, color = textColor)
            Spacer(Modifier.height(4.dp))
            Text(strings.templateHint, style = MaterialTheme.typography.bodySmall, color = subtextColor)
            Spacer(Modifier.height(12.dp))
            LazyColumn(modifier = Modifier.heightIn(max = 460.dp)) {
                items(templates.size) { i ->
                    val t = templates[i]
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(cardBg)
                            .clickable { DebugLog.action("template.pick"); onPick(t) }
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Text(t.name, color = textColor, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                        if (t.content.isNotBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                t.content.lineSequence().first().take(26),
                                color = subtextColor,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                }
            }
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onManage, modifier = Modifier.align(Alignment.End)) {
                Text(strings.templateManage, color = primary)
            }
        }
    }
}

/** Template management: list all templates, add a new one, edit or delete
 *  user templates (built-ins are editable but not deletable). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ManageTemplatesSheet(
    templates: List<TemplateEntity>,
    onDismiss: () -> Unit,
    onAdd: () -> Unit,
    onEdit: (TemplateEntity) -> Unit,
    onDelete: (TemplateEntity) -> Unit,
    strings: Strings,
    themeState: AppThemeState
) {
    val textColor = if (themeState.darkMode) DarkText else LightText
    val subtextColor = if (themeState.darkMode) DarkSubtext else LightSubtext
    val primary = themeColorOf(themeState.themeColor).primary
    val cardBg = if (themeState.darkMode) DarkCard else LightCard
    val danger = Color(0xFFD9534F)

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(strings.templateManage, style = MaterialTheme.typography.titleMedium, color = textColor, modifier = Modifier.weight(1f))
                TextButton(onClick = onAdd) {
                    Text(strings.templateNew, color = primary)
                }
            }
            Spacer(Modifier.height(4.dp))
            if (templates.isEmpty()) {
                Text(strings.templateEmpty, color = subtextColor, modifier = Modifier.padding(vertical = 20.dp))
            } else {
                LazyColumn(modifier = Modifier.heightIn(max = 460.dp)) {
                    items(templates.size) { i ->
                        val t = templates[i]
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(cardBg)
                                .clickable { DebugLog.action("template.edit"); onEdit(t) }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(t.name, color = textColor, style = MaterialTheme.typography.bodyLarge)
                                if (t.content.isNotBlank()) {
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        t.content.lineSequence().first().take(24),
                                        color = subtextColor,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (!t.isSystem) {
                                IconButton(onClick = { onDelete(t) }) {
                                    Icon(Icons.Default.Delete, contentDescription = strings.templateDelete, tint = danger)
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                }
            }
        }
    }
}

/** Template editor: name + multi-line content with a {{date}}/{{time}}
 *  placeholder hint. Used for both new and existing templates. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TemplateEditSheet(
    template: TemplateEntity?,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
    strings: Strings,
    themeState: AppThemeState
) {
    val textColor = if (themeState.darkMode) DarkText else LightText
    val subtextColor = if (themeState.darkMode) DarkSubtext else LightSubtext
    val primary = themeColorOf(themeState.themeColor).primary
    val isNew = template == null
    var name by remember { mutableStateOf(template?.name ?: "") }
    var content by remember { mutableStateOf(template?.content ?: "") }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                if (isNew) strings.templateNew else strings.templateEdit,
                style = MaterialTheme.typography.titleMedium,
                color = textColor
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(strings.templateName) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = content,
                onValueChange = { content = it },
                label = { Text(strings.templateContent) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 140.dp, max = 320.dp)
            )
            Spacer(Modifier.height(6.dp))
            Text(strings.templateVarHint, color = subtextColor, style = MaterialTheme.typography.labelSmall)
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = { onSave(name.trim(), content) },
                enabled = name.isNotBlank(),
                modifier = Modifier.align(Alignment.End),
                colors = ButtonDefaults.buttonColors(containerColor = primary)
            ) {
                Text(strings.templateSave)
            }
        }
    }
}

/** One row of the feedback board with its lazily fetched body. */

/**
 * Launch-time update prompt: the check and the download happen silently, and
 * this only appears once a verified APK is already on disk. Skipping is
 * remembered per build, so the same version cannot nag twice.
 */
@Composable
internal fun AutoUpdatePrompt(activity: MainActivity, strings: Strings) {
    var pending by remember { mutableStateOf<AutoUpdate.Outcome?>(null) }
    LaunchedEffect(Unit) {
        if (!AutoUpdate.shouldCheck(activity)) return@LaunchedEffect
        val res = AutoUpdate.run(activity)
        if (res?.file != null) {
            DebugLog.action("auto.update-ready")
            pending = res
        }
    }
    val ready = pending ?: return
    DebugLog.dialog(
        "update.prompt",
        strings.updateAvailable("${ready.versionName} (${ready.versionCode})")
    )
    AlertDialog(
        onDismissRequest = { pending = null },
        title = { Text(strings.checkUpdate) },
        text = {
            Text(
                strings.updateAvailable("${ready.versionName} (${ready.versionCode})") +
                    "\n" + strings.updateDownloadDone
            )
        },
        confirmButton = {
            TextButton(onClick = {
                val file = ready.file ?: return@TextButton
                pending = null
                DebugLog.action("auto.update-install")
                if (!UpdateCheck.canInstall(activity)) {
                    Toast.makeText(activity, strings.updateInstallHint, Toast.LENGTH_LONG).show()
                    UpdateCheck.openInstallSettings(activity)
                } else if (!UpdateCheck.installApk(activity, file)) {
                    Toast.makeText(activity, strings.updateFailed, Toast.LENGTH_SHORT).show()
                }
            }) { Text(strings.updateInstall, color = MaterialTheme.colorScheme.primary) }
        },
        dismissButton = {
            TextButton(onClick = { pending = null }) { Text(strings.close) }
        }
    )
}
