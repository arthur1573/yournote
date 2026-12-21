// yournote · 工具屏（用量 / 统计）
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

/**
 * One screen per Settings tool, reached from the row that names it.
 *
 * These used to open as modal sheets over the settings list. A sheet hid the
 * list behind a scrim, could not scroll for long task lists, and could not
 * explain what the feature does without pushing the content off screen; a
 * page has its own bar, its own scroll, and a back arrow that lands exactly
 * where the user came from.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolScreen(
    kind: String,
    themeState: AppThemeState,
    settingsManager: SettingsManager,
    viewModel: NotesViewModel,
    onBack: () -> Unit,
    onOpenNote: (Int) -> Unit
) {
    val strings = resolveStrings(themeState.language)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val textColor = if (themeState.darkMode) DarkText else LightText
    val subtextColor = if (themeState.darkMode) DarkSubtext else LightSubtext
    val cardBg = if (themeState.darkMode) DarkCard else LightCard
    val bgColor = if (themeState.darkMode) DarkBg else LightBg
    val primary = themeColorOf(themeState.themeColor).primary
    val notes by viewModel.notes.collectAsStateWithLifecycle()

    val title = when (kind) {
        "usage" -> strings.usageStatsView
        "tasks" -> strings.tasks
        "stats" -> strings.stats
        "addFeed" -> strings.addRssFeed
        "refreshFeeds" -> strings.refreshFeeds
        else -> strings.toolsSection
    }
    val intro = when (kind) {
        "usage" -> strings.usageStatsViewDesc
        "tasks" -> strings.tasksDesc
        "stats" -> strings.statsDesc
        "addFeed" -> strings.addFeedDesc
        "refreshFeeds" -> strings.refreshFeedsDesc
        else -> ""
    }

    // Feed pages keep their own state: the add page must not leave Settings
    // when the user backs out of a half-typed URL.
    var feedUrl by remember { mutableStateOf("") }
    var feedBusy by remember { mutableStateOf(false) }
    var feedMsg by remember { mutableStateOf<String?>(null) }
    var feedMsgIsError by remember { mutableStateOf(false) }
    var refreshed by remember { mutableStateOf(false) }
    var refreshBusy by remember { mutableStateOf(false) }
    var refreshMsg by remember { mutableStateOf<String?>(null) }
    var refreshMsgIsError by remember { mutableStateOf(false) }

    val runRefresh: () -> Unit = {
        if (!refreshBusy) {
            refreshBusy = true
            refreshMsg = null
            refreshMsgIsError = false
            scope.launch {
                val t0 = System.currentTimeMillis()
                val res = runCatching { viewModel.refreshAllFeeds() }.getOrNull()
                DebugLog.event(
                    "feed",
                    "refresh page done n=${res?.added ?: 0} failed=${res?.failed ?: 0} " +
                        "timedOut=${res?.timedOut ?: false} ms=${System.currentTimeMillis() - t0}"
                )
                refreshMsg = when {
                    res == null -> strings.feedRefreshError
                    res.timedOut -> strings.feedRefreshTimeout.format(res.added)
                    res.failed > 0 -> strings.feedRefreshPartial.format(res.added, res.failed)
                    else -> strings.feedRefreshDone.format(res.added)
                }
                refreshMsgIsError = res == null || res.timedOut || res.failed > 0
                refreshBusy = false
                refreshed = true
            }
        }
    }
    // Opening the refresh page *is* the request; waiting for a second tap
    // would just add a step to "refresh my feeds".
    LaunchedEffect(kind) { if (kind == "refreshFeeds") runRefresh() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title, color = Color.White, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = strings.back,
                            tint = Color.White
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = if (themeState.darkMode) DarkSurface else primary,
                    titleContentColor = Color.White
                )
            )
        },
        containerColor = bgColor
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(12.dp))
            if (intro.isNotBlank()) {
                Text(intro, color = subtextColor, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(12.dp))
            }
            when (kind) {
                "usage" -> UsageToolBody(
                    strings = strings,
                    settingsManager = settingsManager,
                    notes = notes,
                    textColor = textColor,
                    subtextColor = subtextColor,
                    cardBg = cardBg
                )

                "tasks" -> {
                    val taskList = remember(notes) { findTasks(notes) }
                    if (taskList.isEmpty()) {
                        Text(strings.tasksEmpty, color = subtextColor)
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            val open = taskList.filter { !it.done }
                            val done = taskList.filter { it.done }
                            if (open.isNotEmpty()) {
                                item {
                                    Text(
                                        strings.tasksOpen,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = textColor
                                    )
                                }
                                items(open.size) { i ->
                                    TaskRow(open[i], textColor, subtextColor, primary) { t ->
                                        val id = notes.firstOrNull { it.title == t }?.id
                                        if (id != null) onOpenNote(id)
                                    }
                                }
                            }
                            if (done.isNotEmpty()) {
                                item {
                                    Spacer(Modifier.height(10.dp))
                                    Text(
                                        strings.tasksDone,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = textColor
                                    )
                                }
                                items(done.size) { i ->
                                    TaskRow(done[i], textColor, subtextColor, primary) { t ->
                                        val id = notes.firstOrNull { it.title == t }?.id
                                        if (id != null) onOpenNote(id)
                                    }
                                }
                            }
                        }
                    }
                }

                "stats" -> StatsToolBody(
                    notes = notes,
                    strings = strings,
                    themeState = themeState
                )

                "addFeed" -> Column {
                    OutlinedTextField(
                        value = feedUrl,
                        onValueChange = { feedUrl = it },
                        singleLine = true,
                        label = { Text(strings.feedUrlHint) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                    Row {
                        Button(
                            enabled = !feedBusy,
                            onClick = {
                                val url = feedUrl.trim()
                                if (url.isEmpty()) {
                                    feedMsg = strings.feedUrlMissing
                                    feedMsgIsError = true
                                    return@Button
                                }
                                DebugLog.action("tool.add-feed-submit")
                                feedBusy = true
                                feedMsg = strings.feedAdding
                                feedMsgIsError = false
                                scope.launch {
                                    val result = viewModel.addFeedResult(url)
                                    feedBusy = false
                                    feedMsgIsError = result.title == null
                                    feedMsg = when {
                                        result.title == null ->
                                            strings.feedAddFailed.format(result.error ?: "")
                                        result.added < 0 ->
                                            strings.feedAddedImporting.format(result.title)
                                        result.existed ->
                                            strings.feedAddedExisting.format(result.title, result.added)
                                        else ->
                                            strings.feedAdded.format(result.title, result.added)
                                    }
                                    if (result.title != null) feedUrl = ""
                                }
                            }
                        ) {
                            Text(if (feedBusy) strings.processing else strings.addRssFeed)
                        }
                        Spacer(Modifier.width(8.dp))
                        // Cancel only clears the field and stays on this page;
                        // backing out returns to Settings, never to the home
                        // list.
                        TextButton(
                            enabled = !feedBusy,
                            onClick = {
                                feedUrl = ""
                                feedMsg = null
                                onBack()
                            }
                        ) { Text(strings.cancel) }
                    }
                    feedMsg?.let { msg ->
                        Spacer(Modifier.height(12.dp))
                        Text(
                            msg,
                            color = if (feedMsgIsError) Color.Red else textColor,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }

                "refreshFeeds" -> Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (refreshBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = primary
                            )
                            Spacer(Modifier.width(10.dp))
                        }
                        val line = if (refreshBusy) strings.processing
                            else (refreshMsg ?: strings.refreshFeedsDesc)
                        Text(
                            line,
                            color = if (refreshMsgIsError) Color.Red else textColor,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    if (!refreshBusy) {
                        TextButton(onClick = { runRefresh() }) { Text(strings.refreshFeeds) }
                    }
                }
            }
        }
    }
}

@Composable
private fun UsageToolBody(
    strings: Strings,
    settingsManager: SettingsManager,
    notes: List<Note>,
    textColor: Color,
    subtextColor: Color,
    cardBg: Color
) {
    val context = LocalContext.current
    val enabled = settingsManager.usageStatsEnabled
    val body = remember(enabled, notes.size) {
        if (!enabled) {
            strings.usageStatsNotJoined
        } else {
            val count = notes.count { it.deletedAt == null }.toLong()
            UsageStats.preview(context, settingsManager, count)
        }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(cardBg)
            .padding(14.dp)
    ) {
        Text(
            if (enabled) strings.usageStatsJoined else strings.usageStatsNotJoined,
            color = textColor,
            style = MaterialTheme.typography.bodyMedium
        )
        Spacer(Modifier.height(12.dp))
        Text(body, color = subtextColor, style = MaterialTheme.typography.bodySmall)
    }
    if (enabled) {
        Spacer(Modifier.height(14.dp))
        Text(strings.usageStatsRawHint, color = subtextColor, style = MaterialTheme.typography.labelSmall)
        Spacer(Modifier.height(6.dp))
        val raw = remember(notes.size) {
            val count = notes.count { it.deletedAt == null }.toLong()
            UsageStats.buildSummary(context, settingsManager, count)
        }
        Text(raw, color = textColor, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun StatsToolBody(
    notes: List<Note>,
    strings: Strings,
    themeState: AppThemeState
) {
    val stats = remember(notes) { computeNoteStats(notes) }
    val textColor = if (themeState.darkMode) DarkText else LightText
    val subtextColor = if (themeState.darkMode) DarkSubtext else LightSubtext
    val cardBg = if (themeState.darkMode) DarkCard else LightCard
    val primary = themeColorOf(themeState.themeColor).primary

    @Composable
    fun tile(value: Int, label: String, modifier: Modifier) {
        Column(
            modifier = modifier
                .clip(RoundedCornerShape(12.dp))
                .background(cardBg)
                .padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                if (value >= 10000) "%.1fw".format(value / 10000f) else "$value",
                style = MaterialTheme.typography.titleLarge.copy(
                    color = primary,
                    fontWeight = FontWeight.Bold
                )
            )
            Spacer(Modifier.height(4.dp))
            Text(label, color = subtextColor, style = MaterialTheme.typography.labelMedium)
        }
    }

    Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
        Row(Modifier.fillMaxWidth()) {
            tile(stats.notes, strings.statsNotes, Modifier.weight(1f))
            Spacer(Modifier.width(10.dp))
            tile(stats.chars, strings.statsChars, Modifier.weight(1f))
            Spacer(Modifier.width(10.dp))
            tile(stats.tags, strings.statsTags, Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth()) {
            tile(stats.todosOpen, strings.statsOpen, Modifier.weight(1f))
            Spacer(Modifier.width(10.dp))
            tile(stats.todosDone, strings.statsDone, Modifier.weight(1f))
            Spacer(Modifier.width(10.dp))
            tile(stats.links, strings.statsLinks, Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth()) {
            tile(stats.images, strings.statsImages, Modifier.weight(1f))
            Spacer(Modifier.width(10.dp))
            tile(stats.audios, strings.statsAudios, Modifier.weight(1f))
            Spacer(Modifier.width(10.dp))
            Spacer(Modifier.weight(1f))
        }
    }
}
