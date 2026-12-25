// yournote · 主页笔记列表、卡片与统计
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

// ─── Notes List Screen ────────────────────────────────────────

/** A single pill-style tag filter chip on the home screen. */
@Composable
private fun SyncProgressLine(
    stage: NotesSync.Stage?,
    done: Int,
    total: Int,
    strings: Strings,
    textColor: Color,
    subtextColor: Color,
    primary: Color,
    modifier: Modifier = Modifier
) {
    val stageLabel = when (stage) {
        NotesSync.Stage.CHECK_REPO -> strings.notesStageCheck
        NotesSync.Stage.PULL -> strings.notesStagePull
        NotesSync.Stage.MERGE -> strings.notesStageMerge
        NotesSync.Stage.PUSH -> strings.notesStagePush
        NotesSync.Stage.DONE -> strings.notesStageDone
        null -> strings.notesStageCheck
    }
    Column(modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stageLabel, fontSize = 12.sp, color = textColor.copy(alpha = 0.85f))
            if (total > 0) {
                Spacer(Modifier.width(8.dp))
                Text(strings.notesSyncCount(done, total), fontSize = 12.sp, color = subtextColor)
            }
        }
        Spacer(Modifier.height(4.dp))
        if (total > 0) {
            LinearProgressIndicator(
                progress = { done.toFloat() / total },
                modifier = Modifier.fillMaxWidth(),
                color = primary
            )
        } else {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = primary)
        }
    }
}

@Composable
private fun TagChip(
    label: String,
    selected: Boolean,
    primary: Color,
    cardBg: Color,
    textColor: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (selected) primary else cardBg
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            color = if (selected) Color.White else textColor,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

/** Horizontally scrollable row of #tag filter chips (with an "all" reset chip). */
@Composable
private fun TagChipsRow(
    allTags: List<Pair<String, Int>>,
    selectedTag: String?,
    primary: Color,
    cardBg: Color,
    textColor: Color,
    strings: Strings,
    onSelect: (String) -> Unit,
    onClear: () -> Unit
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            TagChip(
                label = strings.allTags,
                selected = selectedTag == null,
                primary = primary,
                cardBg = cardBg,
                textColor = textColor,
                onClick = onClear
            )
        }
        items(allTags) { (tag, count) ->
            TagChip(
                label = "#$tag  $count",
                selected = selectedTag == tag,
                primary = primary,
                cardBg = cardBg,
                textColor = textColor,
                onClick = { onSelect(tag) }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesScreen(
    viewModel: NotesViewModel,
    navController: NavController,
    themeState: AppThemeState,
    settingsManager: SettingsManager
) {
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    // Every uuid on this device, hidden chapters and trashed notes included.
    // The "not downloaded" rows are judged against this, not against [notes].
    val storedUuids by viewModel.localUuids.collectAsStateWithLifecycle()
    val templates by viewModel.templates.collectAsStateWithLifecycle()
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var isSearching by rememberSaveable { mutableStateOf(false) }
    var searchAutoFocusPending by rememberSaveable { mutableStateOf(false) }
    // Session snapshot: restore the list scroll position and persist it while
    // the user scrolls (Obsidian Workspace-style).
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = settingsManager.listScrollIndex,
        initialFirstVisibleItemScrollOffset = settingsManager.listScrollOffset
    )
    LaunchedEffect(listState) {
        snapshotFlow {
            listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
        }.collect { (index, offset) ->
            settingsManager.listScrollIndex = index
            settingsManager.listScrollOffset = offset
        }
    }
    // Deleting a character in the search field used to drop the IME. Nothing
    // on this screen calls hide() while the user is typing, so the field had
    // lost focus on its own -- and the autofocus effect below only fires when
    // search mode is entered, so the keyboard never came back. Re-take focus
    // when the loss follows an edit; a back press that dismisses the keyboard
    // or a tap that opens a result carries no edit and must not bounce it up.
    var lastSearchEditAt by remember { mutableStateOf(0L) }
    var searchRefocuses by remember { mutableIntStateOf(0) }
    var searchRefocusBlocked by remember { mutableStateOf(false) }

    BackHandler(enabled = isSearching || searchQuery.isNotBlank()) {
        searchRefocusBlocked = true
        isSearching = false
        searchQuery = ""
        searchAutoFocusPending = false
    }
    val searchFocusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    // Grab focus + show IME only when the user just entered search mode.
    // Recomposition after returning from a note must NOT steal focus again.
    LaunchedEffect(isSearching) {
        if (isSearching && searchAutoFocusPending) {
            searchFocusRequester.requestFocus()
            keyboardController?.show()
            searchAutoFocusPending = false
        }
    }
    var noteToDelete by remember { mutableStateOf<Note?>(null) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var tasksOpen by remember { mutableStateOf(false) }
    var statsOpen by remember { mutableStateOf(false) }
    var askOpen by remember { mutableStateOf(false) }
    var feedUrlInput by remember { mutableStateOf("") }
    var showAddFeedDialog by remember { mutableStateOf(false) }
    var feedMessage by remember { mutableStateOf<String?>(null) }
    var templateOpen by remember { mutableStateOf(false) }
    var manageTemplatesOpen by remember { mutableStateOf(false) }
    var editingTemplate by remember { mutableStateOf<TemplateEntity?>(null) }
    var editTemplateOpen by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Tool requests that still belong to this screen. Tasks, the command
    // palette and the statistics sheet moved into Settings and are rendered
    // there; only the ones that need the list or editor land here.
    LaunchedEffect(viewModel) {
        viewModel.toolRequestEvents.collect { tool ->
            when (tool) {
                "search" -> {
                    searchRefocusBlocked = false
                    searchRefocuses = 0
                    lastSearchEditAt = 0L
                    isSearching = true
                    searchAutoFocusPending = true
                }
                "template" -> templateOpen = true
                "ask" -> askOpen = true
                "addFeed" -> {
                    feedUrlInput = ""
                    showAddFeedDialog = true
                }
                "refreshFeeds" -> scope.launch {
                    val res = viewModel.refreshAllFeeds()
                    val s = resolveStrings(themeState.language)
                    feedMessage = when {
                        res.timedOut -> s.feedRefreshTimeout.format(res.added)
                        res.failed > 0 -> s.feedRefreshPartial.format(res.added, res.failed)
                        else -> s.feedRefreshDone.format(res.added)
                    }
                }
                "daily" -> {
                    val today = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
                    scope.launch {
                        val id = viewModel.openOrCreateByTitle(today)
                        if (id != null) {
                            viewModel.setCurrentNoteId(id)
                            navController.navigate("edit/$id")
                        }
                    }
                }
            }
        }
    }

    val cardBg = if (themeState.darkMode) DarkCard else LightCard
    val subtextColor = if (themeState.darkMode) DarkSubtext else LightSubtext
    val textColor = if (themeState.darkMode) DarkText else LightText
    val strings = resolveStrings(themeState.language)
    val theme = themeColorOf(themeState.themeColor)
    val primary = theme.primary

    // Search. The list flow only carries visible notes, so a query that hits
    // nothing but a hidden chapter body (the guide's chapters are hidden = 1)
    // used to return an empty screen. [deepResults] is the one-shot query over
    // the whole table; it is debounced and the fast in-memory filter keeps
    // results on screen until it lands.
    var deepResults by remember { mutableStateOf<List<Note>?>(null) }
    LaunchedEffect(searchQuery) {
        val q = searchQuery.trim()
        deepResults = null
        if (q.isEmpty()) return@LaunchedEffect
        delay(180)
        deepResults = try {
            viewModel.searchAllNotes(q)
        } catch (e: Exception) {
            null
        }
    }
    // Filter notes by search query. Memoised: this scans every note body, and
    // it used to re-run on every recomposition (not just on each keystroke),
    // which is measurable once the notebook has a few hundred notes.
    val filteredNotes = remember(notes, searchQuery, deepResults) {
        if (searchQuery.isBlank()) {
            notes
        } else {
            val q = searchQuery
            deepResults ?: notes.filter {
                it.title.contains(q, ignoreCase = true) ||
                it.content.contains(q, ignoreCase = true)
            }
        }
    }

    // All tags across notes with their note counts, most-used first.
    val allTags = remember(notes) {
        notes.flatMap { noteTags(it) }
            .groupingBy { it }.eachCount()
            .entries.sortedByDescending { it.value }
            .map { it.key to it.value }
    }
    var selectedTag by rememberSaveable { mutableStateOf<String?>(null) }

    // Tag filter (AND-combined with the search query above).
    val filteredByTag = if (selectedTag == null) {
        filteredNotes
    } else {
        filteredNotes.filter { noteTags(it).contains(selectedTag) }
    }

    // Sort by the user's preference: creation time (default) or modification time.
    val sortedNotes = remember(filteredByTag, themeState.sortOrder) {
        // Pinned notes always float to the top (OneNote-style pin); within each
        // group the chosen create/update time ordering still applies.
        val timeKey: (Note) -> Long = if (themeState.sortOrder == "updated") {
            { it.updatedAt }
        } else {
            { it.createdAt }
        }
        filteredByTag.sortedWith(
            compareByDescending<Note> { it.pinned }.thenByDescending(timeKey)
        )
    }

    var passwordDialogMode by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }
    var pendingExportUri by remember { mutableStateOf<Uri?>(null) }
    var pendingImportJson by remember { mutableStateOf<String?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream"),
        onResult = { uri ->
            uri?.let {
                pendingExportUri = it
                passwordInput = ""
                passwordDialogMode = "export"
            }
        }
    )

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
        onResult = { uri ->
            uri?.let {
                try {
                    // 1) Reject files that are not yournote backups.
                    val displayName = queryDisplayName(context, it)
                    if (displayName != null && !displayName.endsWith(".yournote", ignoreCase = true)) {
                        Toast.makeText(context, strings.invalidFileFormat, Toast.LENGTH_SHORT).show()
                        return@let
                    }
                    // 2) Read the encrypted payload.
                    val json = context.contentResolver.openInputStream(it)?.use { stream ->
                        val reader = BufferedReader(InputStreamReader(stream))
                        reader.readText()
                    }
                    if (json.isNullOrBlank()) {
                        Toast.makeText(context, strings.importFailedEmpty, Toast.LENGTH_SHORT).show()
                    } else {
                        // 3) Ask for the backup password, then decrypt + validate in the ViewModel.
                        pendingImportJson = json
                        passwordInput = ""
                        passwordDialogMode = "import"
                    }
                } catch (e: Exception) {
                    Toast.makeText(context, strings.importFailed, Toast.LENGTH_SHORT).show()
                }
            }
        }
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    if (isSearching) {
                        TextField(
                            value = searchQuery,
                            onValueChange = {
                                searchQuery = it
                                lastSearchEditAt = System.currentTimeMillis()
                            },
                            modifier = Modifier
                                .focusRequester(searchFocusRequester)
                                .onFocusChanged { state ->
                                    val justEdited = System.currentTimeMillis() - lastSearchEditAt < 600
                                    if (!state.isFocused && isSearching && !searchRefocusBlocked &&
                                        justEdited && searchRefocuses < 3
                                    ) {
                                        searchRefocuses++
                                        DebugLog.event(
                                            "search",
                                            "refocus n=$searchRefocuses qlen=${searchQuery.length}"
                                        )
                                        scope.launch {
                                            withFrameNanos { }
                                            runCatching { searchFocusRequester.requestFocus() }
                                            keyboardController?.show()
                                        }
                                    }
                                },
                            placeholder = { Text(strings.searchNotesPlaceholder, color = Color.White, fontWeight = FontWeight.Medium) },
                            singleLine = true,
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                                cursorColor = Color.White
                            ),
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = Color.White),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = {
                                focusManager.clearFocus()
                                keyboardController?.hide()
                            })
                        )
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                painter = painterResource(R.drawable.app_icon),
                                contentDescription = null,
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(percent = 22))
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                strings.appName,
                                fontWeight = FontWeight.Bold,
                                fontSize = 22.sp,
                                color = Color.White
                            )
                        }
                    }
                },
                navigationIcon = {
                    if (isSearching) {
                        TextButton(onClick = {
                            DebugLog.action("list.search-close")
                            searchRefocusBlocked = true
                            isSearching = false
                            searchQuery = ""
                        }) {
                            Text(strings.close, color = Color.White)
                        }
                    }
                },
                actions = {
                    if (!isSearching) {
                        IconButton(onClick = { DebugLog.action("list.more"); showMenu = !showMenu }) {
                            Icon(Icons.Default.MoreVert, contentDescription = strings.more, tint = Color.White)
                        }
                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false }
                        ) {
                            // Only the three everyday actions stay here. Tasks,
                            // command palette, graph, stats, ask-my-notes, RSS and
                            // the daily note all moved into Settings (Tools), so
                            // this menu no longer grows into a wall of items.
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                text = { Text(strings.searchNotes) },
                                onClick = {
                                    showMenu = false
                                    searchRefocusBlocked = false
                                    searchRefocuses = 0
                                    lastSearchEditAt = 0L
                                    isSearching = true
                                    searchAutoFocusPending = true
                                }
                            )
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Default.Settings, contentDescription = null) },
                                text = { Text(strings.settings) },
                                onClick = {
                                    showMenu = false
                                    navController.navigate("settings")
                                }
                            )
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null) },
                                text = { Text(strings.trash) },
                                onClick = {
                                    showMenu = false
                                    navController.navigate("trash")
                                }
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = if (themeState.darkMode) DarkSurface else primary,
                    titleContentColor = Color.White
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    scope.launch {
                        val newId = viewModel.createNoteFromTemplate("", "")
                        viewModel.setCurrentNoteId(newId)
                        navController.navigate("edit/$newId")
                    }
                },
                containerColor = if (themeState.darkMode) theme.accent else theme.primary,
                contentColor = if (themeState.darkMode) Color.Black else Color.White
            ) {
                Icon(Icons.Default.Add, contentDescription = strings.newNote)
            }
        },
        containerColor = if (themeState.darkMode) DarkBg else LightBg
    ) { padding ->
        // Long press on a card starts multi-select; taps then toggle instead of
        // opening the note, the same pattern the trash screen uses. Declared
        // outside the list column so the delete dialog below can see them.
        var selectionMode by remember { mutableStateOf(false) }
        var selectedIds by remember { mutableStateOf(setOf<Int>()) }
        // Lives in the outer scope so the delete dialog can refresh it; the
        // list lambda reads the same state for badges and remote-only rows.
        var remoteIndex by remember { mutableStateOf(SyncIndex.load(context)) }
        var showBatchDeleteDialog by remember { mutableStateOf(false) }
        // Remote-only row picked for deletion: repository path to its title.
        var pendingCloudDelete by remember { mutableStateOf<Pair<String, String>?>(null) }
        // "Download all" progress: (done, total) while the batch runs, null when
        // idle. A batch is the only sane way through 68 archived chapters.
        var batchDownload by remember { mutableStateOf<Pair<Int, Int>?>(null) }
        // Whole set of remote-only rows, waiting for the "delete all" confirm.
        var bulkRemoteDelete by remember { mutableStateOf<List<String>?>(null) }
        var bulkRemoteDeleting by remember { mutableStateOf(false) }
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            TagChipsRow(
                allTags = allTags,
                selectedTag = selectedTag,
                primary = primary,
                cardBg = cardBg,
                textColor = textColor,
                strings = strings,
                onSelect = { tag -> selectedTag = if (selectedTag == tag) null else tag },
                onClear = { selectedTag = null }
            )
        var syncBusy by remember { mutableStateOf(false) }
        // Whether the progress line / refresh spinner should be shown. Manual
        // sync shows it; the background cold-start sync keeps the list quiet.
        var progressVisible by remember { mutableStateOf(false) }
        var syncStage by remember { mutableStateOf<NotesSync.Stage?>(null) }
        var syncDone by remember { mutableStateOf(0) }
        var syncTotal by remember { mutableStateOf(0) }
        // Two-way sync shared by the pull-down gesture and the cold-start
        // auto-sync. showToast controls the post-run toast; showProgress controls
        // whether the progress line / spinner is shown. The manual pull shows
        // both; the background auto run stays silent on both counts.
        fun runHomeSync(showToast: Boolean, showProgress: Boolean) {
            val session = GitHubAuth.notesSession(context)
            if (session == null) {
                if (showToast) Toast.makeText(context, strings.notesSyncDesc, Toast.LENGTH_SHORT).show()
                return
            }
            if (syncBusy) return
            DebugLog.action("home.pull-sync")
            syncBusy = true
            if (showProgress) {
                progressVisible = true
                syncStage = null
                syncDone = 0
                syncTotal = 0
            }
            // 同步挂在 ViewModel 作用域：离开列表页（进入编辑等）不会取消后台任务，
            // 避免任务跑完却因 composition 销毁被记成 cancelled / 误判网络失败。
            viewModel.viewModelScope.launch {
                var outcome: NotesSync.Outcome? = null
                var cancelled = false
                try {
                    // Hard cap. A stalled GitHub request must never
                    // leave the wheel spinning forever: 90 seconds is
                    // several times a healthy full sync, and the reset
                    // in `finally` runs even when the cap fires.
                    withTimeout(90_000L) {
                        val (res, _) = NotesSync.runWithRenewal(context, session, strings) { p ->
                            if (showProgress) {
                                syncStage = p.stage
                                syncDone = p.done
                                syncTotal = p.total
                            }
                        }
                        outcome = res
                    }
                } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
                    // event(), not action(): the wheel stops, a toast
                    // appears, and with debug mode off the old line left
                    // no trace of why.
                    DebugLog.event("sync", "pull timeout (90s)")
                } catch (e: kotlinx.coroutines.CancellationException) {
                    // The refresh scope was cancelled (navigation, recomposition)
                    // after the sync had already finished; do not misread it
                    // as a network failure.
                    cancelled = true
                    DebugLog.event("sync", "sync cancelled: ${e.message}")
                } catch (e: Throwable) {
                    // Full class name + message + first frame: an obfuscated
                    // short name alone cannot be mapped back without the
                    // matching release mapping.
                    val frame = e.stackTrace.firstOrNull()?.toString() ?: ""
                    DebugLog.event("sync", "pull error ${e.javaClass.name}: ${e.message} @ $frame")
                }
                // 笔记同步结束即复位主进度条。RSS 订阅刷新不依赖登录态，
                // 也不属于笔记上传/下载，放到独立后台静默执行，不占用主进度。
                try {
                    viewModel.viewModelScope.launch(Dispatchers.IO) {
                        runCatching { viewModel.refreshAllFeeds() }
                            .onFailure { e ->
                                val frame = e.stackTrace.firstOrNull()?.toString() ?: ""
                                DebugLog.event("feed", "pull rss error ${e.javaClass.name}: ${e.message} @ $frame")
                            }
                    }
                } catch (e: Throwable) {
                    val frame = e.stackTrace.firstOrNull()?.toString() ?: ""
                    DebugLog.event("feed", "pull rss launch error ${e.javaClass.name}: ${e.message} @ $frame")
                } finally {
                    syncBusy = false
                    progressVisible = false
                    if (showProgress) {
                        syncStage = null
                        syncDone = 0
                        syncTotal = 0
                    }
                    remoteIndex = SyncIndex.load(context)
                }
                // Auto-upload a private sanitized log once the sync settles, if
                // the user opted in. Runs off the main thread; a failure stays
                // silent and never blocks the sync result.
                if (settingsManager.autoUploadLogs) {
                    DebugLog.event("auto-upload", "trigger enabled=true")
                    viewModel.viewModelScope.launch(Dispatchers.IO) {
                        val link = runCatching { DebugLog.autoUpload(context) }.getOrNull()
                        if (!link.isNullOrBlank()) settingsManager.lastAutoLogLink = link
                    }
                }
                if (!showToast) return@launch
                val res = outcome
                if (res == null) {
                    if (!cancelled) {
                        DebugLog.event("sync", "pull dialog=timeout")
                        DebugLog.dialog("notes.sync-timeout")
                        Toast.makeText(context, strings.notesSyncTimeout, Toast.LENGTH_LONG).show()
                    }
                } else {
                    // Neither 403 nor a 401 drops the stored login: a
                    // rejected token is shown as "needs re-auth" so the
                    // account stays put until the user actually signs in
                    // again. Clearing it here made every transient 401
                    // look like the app had logged the user out.
                    if (res.authExpired) DebugLog.action("notes.token-expired")
                    val pullMsg = when {
                        res.ok -> res.message
                        res.authExpired -> strings.notesSyncAuthExpired
                        res.httpCode == 403 -> strings.notesSyncForbidden
                        else -> res.message
                    }
                    // The home pull answers with a toast, not a dialog;
                    // log the exact sentence it showed plus the code.
                    DebugLog.event(
                        "sync",
                        "pull popup code=${res.httpCode} auth=${res.authExpired}" +
                            " msg=" + pullMsg.replace("\n", " / ")
                    )
                    Toast.makeText(context, pullMsg, Toast.LENGTH_LONG).show()
                }
            }
        }
        // Cold start: auto-run a sync once per process launch. Silent unless a
        // session exists; the progress line shows what is running. Returning to
        // the list from the editor recomposes this screen, so the flag keeps that
        // later entry from triggering another sync.
        LaunchedEffect(Unit) {
            if (HomeAutoSync.done) return@LaunchedEffect
            if (GitHubAuth.notesSession(context) == null) return@LaunchedEffect
            HomeAutoSync.done = true
            runHomeSync(showToast = false, showProgress = false)
        }
        // Mirror of the repository's file list: it drives the cloud badge on
        // local notes and the "not downloaded" rows for remote-only ones.
        // Entering the list reloads the index: a sync started from Settings
        // must not leave a stale cloud state behind.
        LaunchedEffect(Unit) { remoteIndex = SyncIndex.load(context) }
        // A note is unsynced when the repository doesn't have it, or when its
        // payload no longer matches the stored blob — editing a synced note
        // should put the cloud back. Hashing needs a reproducible payload, so
        // E2EE installs (random IV per encryption) keep the presence check.
        val contentComparable = remember { !E2eeManager.isEnabled(context) }
        // The repository is matched by the 8-character uuid in the file
        // name, not by the slug: any note whose title was edited (or long
        // enough to be truncated) recomputes a different path and used to
        // wear a "not synced" badge while its file was sitting in the repo.
        val remoteShaByUuid = remember(remoteIndex) {
            remoteIndex.entries.mapNotNull { e ->
                SyncIndex.uuidOf(e.key).takeIf { it.isNotEmpty() }?.let { it to e.value }
            }.toMap()
        }
        // localSha re-renders every note and hashes it; doing that on the main
        // thread during recomposition stalls the list as the note count grows.
        // Compute the set off the main thread and publish it as state.
        val unsyncedIdsState = remember { mutableStateOf<Set<Int>>(emptySet()) }
        LaunchedEffect(sortedNotes, remoteIndex, remoteShaByUuid, contentComparable) {
            unsyncedIdsState.value = withContext(Dispatchers.Default) {
                if (remoteIndex.isEmpty()) {
                    emptySet()
                } else {
                    sortedNotes.mapNotNull { n ->
                        val remote = remoteIndex[GitHubNotes.pathFor(n)]
                            ?: remoteShaByUuid[n.uuid.take(8)]
                        when {
                            remote == null -> n.id
                            !contentComparable -> null
                            else -> {
                                val local = GitHubNotes.localSha(n)
                                if (local != remote) {
                                    DebugLog.event(
                                        "sync",
                                        "sha-mismatch uuid=${n.uuid.take(8)} " +
                                            "local=${local.take(7)} remote=${remote.take(7)} " +
                                            "conflict=${n.conflict} pinned=${n.pinned} hidden=${n.hidden} " +
                                            "tagsLen=${n.tags.length} indentsLen=${n.indents.length} " +
                                            "bodyLen=${n.content.length} trailLf=${trailLf(n.content)} " +
                                            "updatedAt=${n.updatedAt % 100000}"
                                    )
                                    n.id
                                } else null
                            }
                        }
                    }.toSet()
                }
            }
        }
        val unsyncedIds = unsyncedIdsState.value
        // Pull down on the list to run the same two-way sync the Settings row uses.
        PullToRefreshBox(
            isRefreshing = progressVisible,
            onRefresh = { runHomeSync(showToast = true, showProgress = true) },
            modifier = Modifier.fillMaxSize()
        ) {
            if (sortedNotes.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    if (progressVisible) {
                        SyncProgressLine(
                            stage = syncStage,
                            done = syncDone,
                            total = syncTotal,
                            strings = strings,
                            textColor = textColor,
                            subtextColor = subtextColor,
                            primary = primary,
                            modifier = Modifier.align(Alignment.TopCenter)
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Image(
                            painter = painterResource(R.drawable.app_icon),
                            contentDescription = null,
                            modifier = Modifier
                                .size(80.dp)
                                .clip(RoundedCornerShape(percent = 22))
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            if (searchQuery.isNotBlank()) strings.noNotesMatch(searchQuery) else strings.noNotesYet,
                            color = subtextColor,
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    if (progressVisible) {
                        SyncProgressLine(
                            stage = syncStage,
                            done = syncDone,
                            total = syncTotal,
                            strings = strings,
                            textColor = textColor,
                            subtextColor = subtextColor,
                            primary = primary
                        )
                    }
                    if (selectionMode) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.selectedCount(selectedIds.size),
                                color = primary,
                                style = MaterialTheme.typography.titleSmall
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            TextButton(onClick = {
                                selectedIds = if (selectedIds.size == sortedNotes.size) {
                                    emptySet()
                                } else {
                                    sortedNotes.map { it.id }.toSet()
                                }
                            }) {
                                Text(strings.trashSelectAll, color = textColor)
                            }
                            TextButton(
                                onClick = { showBatchDeleteDialog = true },
                                enabled = selectedIds.isNotEmpty()
                            ) {
                                Text(strings.deleteSelected(selectedIds.size), color = Color.Red)
                            }
                            TextButton(onClick = {
                                selectionMode = false
                                selectedIds = emptySet()
                            }) {
                                Text(strings.cancel, color = textColor)
                            }
                        }
                        HorizontalDivider(color = subtextColor.copy(alpha = 0.2f))
                    }
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(sortedNotes) { note ->
                        if (searchQuery.isNotBlank() && !selectionMode) {
                            SearchResultCard(
                                note = note,
                                query = searchQuery,
                                strings = strings,
                                highlight = SearchMatchColor,
                                textColor = textColor,
                                subtextColor = subtextColor,
                                cardBg = cardBg,
                                onOpenMatch = { matchIndex ->
                                    searchRefocusBlocked = true
                                    focusManager.clearFocus()
                                    keyboardController?.hide()
                                    navController.navigate(
                                        "search-result/${note.id}?query=${Uri.encode(searchQuery)}&match=$matchIndex"
                                    )
                                }
                            )
                        } else {
                            val isSelected = note.id in selectedIds
                            NoteCard(
                                note = note,
                                strings = strings,
                                primary = primary,
                                cardBg = cardBg,
                                textColor = textColor,
                                subtextColor = subtextColor,
                                selected = isSelected,
                                unsynced = note.id in unsyncedIds,
                                onLongPress = {
                                    if (!selectionMode) {
                                        selectionMode = true
                                        selectedIds = setOf(note.id)
                                    } else {
                                        selectedIds = if (isSelected) selectedIds - note.id else selectedIds + note.id
                                        if (selectedIds.isEmpty()) selectionMode = false
                                    }
                                },
                                onClick = {
                                    if (selectionMode) {
                                        selectedIds = if (isSelected) selectedIds - note.id else selectedIds + note.id
                                        if (selectedIds.isEmpty()) selectionMode = false
                                    } else {
                                        navController.navigate("edit/${note.id}")
                                    }
                                },
                                onDelete = {
                                    noteToDelete = note
                                    showDeleteDialog = true
                                }
                            )
                        }
                    }
                    // Signed out means no cloud rows, even before the in-memory
                    // snapshot has been refreshed.
                    val hasNotesSession = GitHubAuth.notesSession(context) != null
                    if (hasNotesSession && remoteIndex.isNotEmpty() && searchQuery.isBlank() && !selectionMode) {
                        val localPaths = sortedNotes.map { GitHubNotes.pathFor(it) }.toSet()
                        // Renaming a note moves its file (the slug comes from the
                        // title), so the same note can sit on the remote under a
                        // path this device no longer writes. Match on the uuid
                        // stem instead: one local note hides its remote twin, and
                        // several remote copies of one uuid collapse into a single
                        // row.
                        val visibleUuids = sortedNotes.map { it.uuid.replace("-", "").take(8) }.toSet()
                        // Hidden chapters (the imported guide) and trashed notes
                        // are stored on this device but never listed, so [sortedNotes]
                        // alone made every archived file look like it had never been
                        // downloaded: the rows came back after each tap, and the
                        // download wrote a hidden note the list would not show.
                        val storedStems = storedUuids.map { it.replace("-", "").take(8) }.toSet()
                        // Tombstones are deletion markers, not downloadable notes.
                        val tombstonePaths = SyncIndex.loadTombstones(context)
                        val missing = remoteIndex.entries
                            .filter { e ->
                                val uuid = SyncIndex.uuidOf(e.key)
                                e.key !in localPaths && e.key !in tombstonePaths &&
                                    (uuid.isEmpty() || (uuid !in visibleUuids && uuid !in storedStems))
                            }
                            .distinctBy { SyncIndex.uuidOf(it.key).ifEmpty { it.key } }
                            .toList()
                        if (missing.isNotEmpty()) {
                            item(key = "cloud-missing-header") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${missing.size} × ${strings.notDownloaded}",
                                        style = MaterialTheme.typography.labelMedium.copy(color = subtextColor)
                                    )
                                    Spacer(Modifier.weight(1f))
                                    val busy = batchDownload
                                    TextButton(
                                        enabled = busy == null,
                                        onClick = {
                                            val session = GitHubAuth.notesSession(context)
                                            if (session == null) {
                                                Toast.makeText(
                                                    context,
                                                    strings.downloadNeedLogin,
                                                    Toast.LENGTH_LONG
                                                ).show()
                                            } else {
                                                // One request per file; the server
                                                // takes ~1 s each, so the batch is
                                                // the only workable path for a
                                                // whole imported guide.
                                                val todo = missing
                                                batchDownload = 0 to todo.size
                                                scope.launch {
                                                    var ok = 0
                                                    var done = 0
                                                    for (e in todo) {
                                                        val r = NotesSync.downloadOne(
                                                            context, session, e.key, e.value
                                                        )
                                                        if (r.ok) ok++
                                                        done++
                                                        batchDownload = done to todo.size
                                                    }
                                                    remoteIndex = SyncIndex.load(context)
                                                    batchDownload = null
                                                    DebugLog.event("dl", "batch ok=$ok/${todo.size}")
                                                    Toast.makeText(
                                                        context,
                                                        strings.downloadAllDone(ok, todo.size),
                                                        Toast.LENGTH_LONG
                                                    ).show()
                                                }
                                            }
                                        }
                                    ) {
                                        Text(
                                            text = busy?.let { (d, t) ->
                                                strings.downloadAllProgress(d, t)
                                            } ?: strings.downloadAll,
                                            color = if (busy == null) primary else subtextColor
                                        )
                                    }
                                    // The other half of the batch: files this
                                    // device does not want back, removed from
                                    // the mirror so they stop reappearing.
                                    TextButton(
                                        enabled = busy == null && bulkRemoteDeleting.not(),
                                        onClick = {
                                            DebugLog.action("home.remote-delete-all-ask")
                                            bulkRemoteDelete = missing.map { it.key }
                                        }
                                    ) {
                                        Text(
                                            strings.delete,
                                            color = if (busy == null) Color.Red else subtextColor
                                        )
                                    }
                                }
                            }
                        }
                        items(missing, key = { it.key }) { entry ->
                            RemoteOnlyCard(
                                title = SyncIndex.titleOf(entry.key),
                                label = strings.notDownloaded,
                                strings = strings,
                                cardBg = cardBg,
                                textColor = textColor,
                                subtextColor = subtextColor,
                                onLongClick = {
                                    DebugLog.action("home.remote-delete-ask")
                                    pendingCloudDelete = entry.key to SyncIndex.titleOf(entry.key)
                                },
                                onClick = {
                                    val session = GitHubAuth.notesSession(context)
                                    if (session == null) {
                                        // Not a sync explanation: without a
                                        // session the tap cannot do anything.
                                        DebugLog.log("dl", "no session, download blocked")
                                        Toast.makeText(context, strings.downloadNeedLogin, Toast.LENGTH_LONG).show()
                                    } else {
                                        scope.launch {
                                            val result = NotesSync.downloadOne(
                                                context, session, entry.key, entry.value
                                            )
                                            remoteIndex = SyncIndex.load(context)
                                            if (result.ok) {
                                                DebugLog.log("dl", "stored ${entry.key}")
                                            } else {
                                                // Structural, so it survives debug
                                                // mode being off: "tap did nothing"
                                                // needs a cause in the file.
                                                DebugLog.event(
                                                    "dl",
                                                    "failed code=${result.code} sha=${entry.value.take(7)}"
                                                )
                                            }
                                            val msg = when {
                                                // An imported chapter is stored with
                                                // hidden = 1, so it never shows up in
                                                // the list; without this line a
                                                // successful download reads as "nothing
                                                // happened".
                                                result.note?.hidden == true -> strings.downloadArchived
                                                result.ok -> strings.downloadDone
                                                result.code == 401 -> strings.notesSyncAuthExpired
                                                result.code == 403 -> strings.notesSyncForbidden
                                                result.code == 404 -> strings.downloadGone
                                                result.code == 0 -> strings.downloadBroken
                                                else -> strings.notesSyncHint
                                            }
                                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
                }
            }
        }
        }

        pendingCloudDelete?.let { (path, title) ->
            DebugLog.dialog("home.cloud-delete")
            AlertDialog(
                onDismissRequest = { pendingCloudDelete = null },
                title = { Text(strings.cloudDeleteTitle) },
                text = {
                    Text(strings.cloudDeleteConfirm(title.ifBlank { strings.untitledNote }))
                },
                confirmButton = {
                    TextButton(onClick = {
                        DebugLog.action("home.remote-delete")
                        val session = GitHubAuth.notesSession(context)
                        pendingCloudDelete = null
                        if (session == null) {
                            Toast.makeText(context, strings.notesSyncDesc, Toast.LENGTH_SHORT).show()
                        } else {
                            scope.launch {
                                val ok = withContext(Dispatchers.IO) {
                                    GitHubNotes.deleteRemote(
                                        session.token, session.login, listOf(path)
                                    )
                                }
                                if (ok) SyncIndex.removePaths(context, setOf(path))
                                remoteIndex = SyncIndex.load(context)
                                Toast.makeText(
                                    context,
                                    if (ok) strings.cloudDeleteDone else strings.notesSyncHint,
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    }) { Text(strings.delete, color = Color.Red) }
                },
                dismissButton = {
                    TextButton(onClick = { pendingCloudDelete = null }) { Text(strings.cancel) }
                }
            )
        }

        // "Delete" beside "Download all": every remote-only file goes, so the
        // guide rows cannot come back on the next sync.
        bulkRemoteDelete?.let { paths ->
            DebugLog.dialog("home.remote-delete-all", "${paths.size} files")
            AlertDialog(
                onDismissRequest = { if (!bulkRemoteDeleting) bulkRemoteDelete = null },
                title = { Text(strings.cloudDeleteTitle) },
                text = { Text(strings.cloudDeleteConfirm("${paths.size} × ${strings.notDownloaded}")) },
                confirmButton = {
                    TextButton(
                        enabled = !bulkRemoteDeleting,
                        onClick = {
                            DebugLog.action("home.remote-delete-all")
                            val session = GitHubAuth.notesSession(context)
                            if (session == null) {
                                bulkRemoteDelete = null
                                Toast.makeText(context, strings.notesSyncDesc, Toast.LENGTH_SHORT).show()
                            } else {
                                bulkRemoteDeleting = true
                                scope.launch {
                                    // deleteRemote does blocking HTTP; running it
                                    // straight from scope.launch put the network
                                    // on the main thread (NetworkOnMainThreadException).
                                    val ok = withContext(Dispatchers.IO) {
                                        runCatching {
                                            GitHubNotes.deleteRemote(session.token, session.login, paths)
                                        }.getOrElse {
                                            false
                                        }
                                    }
                                    if (ok) {
                                        SyncIndex.removePaths(context, paths.toSet())
                                        PendingCloudDeletes.remove(context, paths)
                                    } else {
                                        PendingCloudDeletes.add(context, paths)
                                    }
                                    bulkRemoteDeleting = false
                                    bulkRemoteDelete = null
                                    remoteIndex = SyncIndex.load(context)
                                    Toast.makeText(
                                        context,
                                        if (ok) strings.cloudDeleteDone else strings.notesSyncHint,
                                        Toast.LENGTH_LONG
                                    ).show()
                                    DebugLog.event("dl", "remote delete-all ok=$ok n=${paths.size}")
                                }
                            }
                        }
                    ) { Text(strings.delete, color = Color.Red) }
                },
                dismissButton = {
                    TextButton(
                        enabled = !bulkRemoteDeleting,
                        onClick = { bulkRemoteDelete = null }
                    ) { Text(strings.cancel) }
                }
            )
        }

        if (showBatchDeleteDialog) {
            DebugLog.dialog("home.trash-many")
            AlertDialog(
                onDismissRequest = { showBatchDeleteDialog = false },
                title = { Text(strings.moveToTrashTitle) },
                text = { Text(strings.moveToTrashText) },
                confirmButton = {
                    TextButton(onClick = {
                        DebugLog.action("home.batch-delete")
                        sortedNotes.filter { it.id in selectedIds }.forEach { viewModel.deleteNote(it) }
                        showBatchDeleteDialog = false
                        selectionMode = false
                        selectedIds = emptySet()
                    }) {
                        Text(strings.delete, color = Color.Red)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showBatchDeleteDialog = false }) {
                        Text(strings.cancel)
                    }
                }
            )
        }

        if (showDeleteDialog && noteToDelete != null) {
            DebugLog.dialog("home.trash-one")
            AlertDialog(
                onDismissRequest = { showDeleteDialog = false },
                title = { Text(strings.moveToTrashTitle) },
                text = { Text(strings.moveToTrashText) },
                confirmButton = {
                    TextButton(onClick = {
                        noteToDelete?.let { viewModel.deleteNote(it) }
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

        // Evernote-style tasks overview: all ☐/☑ across notes in one sheet.
        if (tasksOpen) {
            val taskList = remember(notes) { findTasks(notes) }
            TasksSheet(
                tasks = taskList,
                onDismiss = { tasksOpen = false },
                onOpen = { noteTitle ->
                    tasksOpen = false
                    scope.launch {
                        val id = viewModel.openOrCreateByTitle(noteTitle)
                        if (id != null) {
                            viewModel.setCurrentNoteId(id)
                            navController.navigate("edit/$id")
                        }
                    }
                },
                strings = strings,
                themeState = themeState
            )
        }


        // Vault statistics: counts across all notes.
        if (statsOpen) {
            val stats = remember(notes) { computeNoteStats(notes) }
            StatsSheet(
                stats = stats,
                onDismiss = { statsOpen = false },
                strings = strings,
                themeState = themeState
            )
        }

        // Offline "ask my notes": local retrieval-based Q&A (no network/LLM).
        if (askOpen) {
            AskSheet(
                notes = notes,
                onDismiss = { askOpen = false },
                onOpenNote = { id ->
                    askOpen = false
                    viewModel.setCurrentNoteId(id)
                    navController.navigate("edit/$id")
                },
                strings = strings,
                themeState = themeState
            )
        }

        // Add RSS feed dialog: input a URL, then fetch + save.
        if (showAddFeedDialog) {
            DebugLog.dialog("home.feed-url")
            AlertDialog(
                onDismissRequest = { showAddFeedDialog = false },
                confirmButton = {
                    TextButton(onClick = {
                        val url = feedUrlInput.trim()
                        if (url.isEmpty()) {
                            feedMessage = strings.feedUrlMissing
                            return@TextButton
                        }
                        showAddFeedDialog = false
                        // Immediate acknowledgement: the fetch can take a few
                        // seconds and the article import runs on afterwards.
                        feedMessage = strings.feedAdding
                        if (url.isNotEmpty()) {
                            scope.launch {
                                val result = viewModel.addFeedResult(url)
                                feedMessage = when {
                                    result.title == null ->
                                        strings.feedAddFailed.format(result.error ?: "")
                                    result.added < 0 ->
                                        strings.feedAddedImporting.format(result.title)
                                    result.existed ->
                                        strings.feedAddedExisting.format(result.title, result.added)
                                    else ->
                                        strings.feedAdded.format(result.title, result.added)
                                }
                            }
                        }
                    }) { Text(strings.ok) }
                    TextButton(onClick = { showAddFeedDialog = false }) { Text(strings.cancel) }
                },
                title = { Text(strings.addRssFeed) },
                text = {
                    OutlinedTextField(
                        value = feedUrlInput,
                        onValueChange = { feedUrlInput = it },
                        singleLine = true,
                        label = { Text(strings.feedUrlHint) }
                    )
                }
            )
        }

        // Snackbar-like message for feed results.
        feedMessage?.let { msg ->
            LaunchedEffect(msg) {
                kotlinx.coroutines.delay(3000)
                feedMessage = null
            }
            DebugLog.dialog("home.feed-result")
            AlertDialog(
                onDismissRequest = { feedMessage = null },
                confirmButton = { TextButton(onClick = { feedMessage = null }) { Text("OK") } },
                text = { Text(msg) }
            )
        }

        // New-note template library: FAB opens a picker (blank + built-ins).
        if (templateOpen) {
            TemplateSheet(
                templates = templates,
                onDismiss = { templateOpen = false },
                onPick = { t ->
                    templateOpen = false
                    scope.launch {
                        val newId = viewModel.createNoteFromTemplate(t.name, NoteTemplates.resolve(t.content))
                        viewModel.setCurrentNoteId(newId)
                        navController.navigate("edit/$newId")
                    }
                },
                onManage = {
                    templateOpen = false
                    manageTemplatesOpen = true
                },
                strings = strings,
                themeState = themeState
            )
        }

        // Template management: add / edit / delete user templates.
        if (manageTemplatesOpen) {
            ManageTemplatesSheet(
                templates = templates,
                onDismiss = { manageTemplatesOpen = false },
                onAdd = {
                    editingTemplate = null
                    manageTemplatesOpen = false
                    editTemplateOpen = true
                },
                onEdit = { t ->
                    editingTemplate = t
                    manageTemplatesOpen = false
                    editTemplateOpen = true
                },
                onDelete = { t ->
                    scope.launch { viewModel.deleteTemplate(t.id) }
                },
                strings = strings,
                themeState = themeState
            )
        }

        // Template editor: name + content with {{date}}/{{time}} variables.
        if (editTemplateOpen) {
            TemplateEditSheet(
                template = editingTemplate,
                onDismiss = { editTemplateOpen = false },
                onSave = { name, content ->
                    editTemplateOpen = false
                    scope.launch {
                        val t = editingTemplate
                        if (t == null) viewModel.addTemplate(name, content)
                        else viewModel.updateTemplate(t.copy(name = name, content = content))
                    }
                },
                strings = strings,
                themeState = themeState
            )
        }

        if (passwordDialogMode.isNotEmpty()) {
            val isExport = passwordDialogMode == "export"
            DebugLog.dialog("home.backup-password")
            AlertDialog(
                onDismissRequest = { passwordDialogMode = "" },
                title = {
                    Text(if (isExport) strings.backupPasswordTitle else strings.restorePasswordTitle)
                },
                text = {
                    OutlinedTextField(
                        value = passwordInput,
                        onValueChange = { passwordInput = it },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        placeholder = { Text(strings.backupPasswordHint) },
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        val pw = passwordInput
                        val mode = passwordDialogMode
                        passwordDialogMode = ""
                        passwordInput = ""
                        if (pw.isBlank()) return@TextButton
                        if (mode == "export") {
                            val uri = pendingExportUri
                            pendingExportUri = null
                            if (uri != null) {
                                try {
                                    val json = viewModel.exportNotesToJson(pw)
                                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                                        stream.write(json.toByteArray())
                                    }
                                    Toast.makeText(context, strings.backupSaved, Toast.LENGTH_SHORT).show()
                                } catch (e: Exception) {
                                    Toast.makeText(context, strings.exportFailed, Toast.LENGTH_SHORT).show()
                                }
                            }
                        } else {
                            val json = pendingImportJson
                            pendingImportJson = null
                            if (json != null) {
                                scope.launch {
                                    val ok = viewModel.importNotesFromJson(json, pw)
                                    Toast.makeText(
                                        context,
                                        if (ok) strings.notesRestored else strings.importFailedInvalid,
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        }
                    }) {
                        Text(strings.confirm)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { passwordDialogMode = "" }) {
                        Text(strings.cancel)
                    }
                }
            )
        }
    }
}

// ─── Note Card ────────────────────────────────────────────────
/** A note that is in the repository but was never downloaded to this device. */
@Composable
fun RemoteOnlyCard(
    title: String,
    label: String,
    strings: Strings,
    cardBg: Color,
    textColor: Color,
    subtextColor: Color,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    Card(
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg.copy(alpha = 0.6f)),
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onLongClick != null) Modifier.combinedClickable(
                    onClick = onClick,
                    onLongClickLabel = strings.cloudDeleteTitle,
                    onLongClick = onLongClick
                ) else Modifier.clickable { onClick() }
            )
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                AppIcons.CloudDownload,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = subtextColor
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = title.ifBlank { strings.untitledNote },
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium.copy(color = textColor),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(color = subtextColor)
            )
        }
    }
}

/** One label/value line inside the About dialog; tap copies the value. */
@Composable
fun PackageInfoRow(
    label: String,
    value: String,
    textColor: Color,
    subtextColor: Color,
    onClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) Modifier.clickable { onClick() }
                else Modifier
            )
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            modifier = Modifier.width(92.dp),
            style = MaterialTheme.typography.labelMedium.copy(color = subtextColor),
            maxLines = 2
        )
        Text(
            text = value,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.labelMedium.copy(color = textColor)
        )
    }
}

@Composable
fun NoteCard(
    note: Note,
    strings: Strings,
    primary: Color,
    cardBg: Color,
    textColor: Color,
    subtextColor: Color,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    selected: Boolean = false,
    unsynced: Boolean = false,
    onLongPress: (() -> Unit)? = null
) {
    val dateFormat = remember(strings.datePattern) { SimpleDateFormat(strings.datePattern, Locale.getDefault()) }
    val dateStr = dateFormat.format(Date(note.timestamp))
    // Parse the snippet once per note content; avoids re-running full markdown
    // stripping on every list recomposition while scrolling. The body is shown
    // as stored (its `#` characters are ordinary text).
    val snippet = remember(note.content) {
        runCatching {
            AudioStore.cleanContent(ImageStore.cleanContent(note.content))
        }.getOrDefault(note.content.take(200))
    }
    val cardTags = remember(note.id, note.tags, note.content) { noteTags(note).take(4) }

    Card(
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) primary.copy(alpha = 0.14f) else cardBg
        ),
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onLongPress != null) Modifier.combinedClickable(
                    onClick = { DebugLog.action("list.note-card"); onClick() },
                    onLongClick = { DebugLog.action("list.note-card-long"); onLongPress() }
                ) else Modifier.clickable {
                    DebugLog.action("list.note-card")
                    onClick()
                }
            )
    ) {
        Row(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(if (selected) 9.dp else 5.dp)
                    .background(primary)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = note.title.ifBlank { strings.untitledNote },
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = textColor
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (unsynced) {
                        Spacer(modifier = Modifier.width(6.dp))
                        // Icon plus the word: a bare cloud icon left the list
                        // reader guessing why it was there.
                        Surface(
                            color = subtextColor.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(50),
                            contentColor = subtextColor
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    AppIcons.Backup,
                                    contentDescription = null,
                                    modifier = Modifier.size(11.dp),
                                    tint = subtextColor.copy(alpha = 0.8f)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    strings.notSynced,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    if (note.conflict) {
                        Spacer(modifier = Modifier.width(6.dp))
                        val conflictColor = Color(0xFFC62828)
                        Surface(
                            color = conflictColor.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(50),
                            contentColor = conflictColor
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Filled.Warning,
                                    contentDescription = null,
                                    modifier = Modifier.size(11.dp),
                                    tint = conflictColor.copy(alpha = 0.85f)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    strings.notesConflict,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    if (selected) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            AppIcons.CheckBox,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = primary
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                if (cardTags.isNotEmpty()) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        cardTags.forEach { tag ->
                            Surface(
                                color = primary.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(50),
                                contentColor = primary
                            ) {
                                Text(
                                    "#$tag",
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1
                                )
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                }
                Text(
                    text = snippet.ifBlank { strings.noContent },
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = subtextColor
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (note.pinned) {
                        Icon(
                            AppIcons.PushPin,
                            contentDescription = strings.unpin,
                            modifier = Modifier.size(14.dp),
                            tint = primary
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    Icon(
                        AppIcons.Schedule,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = subtextColor
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = dateStr,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = subtextColor
                        )
                    )
                }
            }
            IconButton(
                onClick = { DebugLog.action("list.trash-item-delete"); onDelete() },
                modifier = Modifier.align(Alignment.CenterVertically)
            ) {
                Icon(
                    Icons.Filled.Delete,
                    contentDescription = strings.delete,
                    tint = subtextColor
                )
            }
        }
    }
}

/** One task row pulled out of a note: the text after the ☐/☑ prefix,
 *  the note it lives in, and its completion state. */
internal data class TaskItem(val text: String, val noteTitle: String, val done: Boolean)

/** One-line stats across the whole vault, computed from active notes. */
internal data class NoteStats(
    val notes: Int,
    val chars: Int,
    val tags: Int,
    val todosOpen: Int,
    val todosDone: Int,
    val links: Int,
    val images: Int,
    val audios: Int
)

internal fun computeNoteStats(notes: List<Note>): NoteStats {
    var chars = 0
    val tags = HashSet<String>()
    var todosOpen = 0
    var todosDone = 0
    var links = 0
    var images = 0
    var audios = 0
    for (n in notes) {
        chars += n.title.replace(Regex("\\s+"), "").length
        chars += n.content.replace(Regex("\\s+"), "").length
        tags.addAll(noteTags(n))
        links += BACKLINK_REGEX.findAll(n.content).count()
        images += Regex("\\[img:").findAll(n.content).count()
        audios += Regex("\\[aud:").findAll(n.content).count()
        for (line in n.content.split("\n")) {
            val t = line.trim()
            if (t.startsWith(TODO_OPEN_PREFIX)) todosOpen++
            else if (t.startsWith(TODO_DONE_PREFIX)) todosDone++
        }
    }
    return NoteStats(notes.size, chars, tags.size, todosOpen, todosDone, links, images, audios)
}

/** Evernote-style tasks overview: scan every note's lines for ☐ / ☑
 *  prefixes and collect them into one flat list (open first, then done). */
internal fun findTasks(notes: List<Note>): List<TaskItem> {
    val out = mutableListOf<TaskItem>()
    for (note in notes) {
        for (line in note.content.split("\n")) {
            val trimmed = line.trim()
            if (trimmed.startsWith(TODO_OPEN_PREFIX)) {
                out.add(TaskItem(trimmed.removePrefix(TODO_OPEN_PREFIX).trim(), note.title, false))
            } else if (trimmed.startsWith(TODO_DONE_PREFIX)) {
                out.add(TaskItem(trimmed.removePrefix(TODO_DONE_PREFIX).trim(), note.title, true))
            }
        }
    }
    return out.sortedWith(compareBy<TaskItem> { it.done }.thenBy { it.noteTitle.lowercase() })
}

/** Count trailing line breaks in a note body; used by the sync sha fingerprint. */
private fun trailLf(s: String): Int {
    var c = 0
    var i = s.length - 1
    while (i >= 0 && s[i] == '\n') { c++; i-- }
    return c
}
