// yournote · 本地优先的 Android 笔记应用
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
 * Character count above which a note opens in render (read) mode instead of
 * edit mode. Every paragraph in edit mode is its own BasicTextField, so a
 * 390-paragraph imported chapter spends most of the first frame creating
 * fields and text layouts; the identical paragraphs as plain Text are an order
 * of magnitude cheaper. 12k characters keeps ordinary notes fully editable on
 * open while long chapters appear instantly.
 */
private const val LONG_NOTE_RENDER_CHARS = 12_000

class MainActivity : ComponentActivity() {
    private val viewModel by viewModels<NotesViewModel>()
    private lateinit var settingsManager: SettingsManager
    private lateinit var themeState: AppThemeState

    /** Set when the NavHost first composes; used to route widget taps. */
    private var navController: androidx.navigation.NavHostController? = null

    /** Biometric lock state: false at launch; stays false until the user
     *  verifies with fingerprint / face (or the lock is disabled). */
    private var appUnlocked by mutableStateOf(false)

    /** Keyguard-based unlock result flags (set by onActivityResult, consumed by
     *  Compose effects). */
    private var pendingUnlock by mutableStateOf(false)
    private var pendingEnableLock by mutableStateOf(false)

    companion object {
        const val REQ_UNLOCK = 2001
        const val REQ_ENABLE_LOCK = 2002
    }

    /**
     * Settings are saved when the app leaves the foreground. That is the last
     * point where the session is still valid, and it keeps a repository write
     * off the hot path of every individual toggle. Signed-out users never
     * reach the network here.
     */
    override fun onStop() {
        super.onStop()
        val session = GitHubAuth.notesSession(this) ?: return
        val snapshot = SettingsSync.collect(settingsManager)
        Thread {
            GitHubNotes.writeSettings(session.token, session.login, snapshot)
        }.start()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        DebugLog.installCrashHandler(this)
        // Dialogs are recorded even with debug mode off, so the file target has
        // to exist from the first frame.
        DebugLog.attach(this)
        settingsManager = SettingsManager(this)
        // Load the last cached remote config before any tunable value is read.
        RemoteConfig.init(this)
        // Debug log is on by default: the app always records editor actions to
        // a Downloads log the user can view/upload anytime.
        if (settingsManager.debugMode) {
            DebugLog.start(this)
        }
        // Recorded on every cold start so an upgrade that drops the login can
        // be told apart from a token GitHub actually rejected.
        DebugLog.log("auth", "session=" + GitHubAuth.notesSession(this)?.let {
            "present login=${it.login} token=${it.token.length}b refresh=" + (it.refreshToken != null)
        }.orEmpty().ifBlank { "absent" })
        // Quick note: keep the persistent notification in sync with the toggle.
        QuickNoteManager.sync(this, settingsManager.quickNoteEnabled)
        // Improvement program (opt-in): count the cold start and post the
        // anonymous daily summary. Nothing happens while the switch is off.
        if (settingsManager.usageStatsEnabled) {
            UsageStats.onLaunch(this)
            lifecycleScope.launch(Dispatchers.IO) {
                val count = runCatching {
                    AppDatabase.getDatabase(this@MainActivity).noteDao().countActiveNotes()
                }.getOrDefault(0L)
                runCatching { UsageStats.reportIfDue(this@MainActivity, settingsManager, count) }
            }
        }
        // Vault session restore off the main thread: only reads the private
        // JSON file when preferences are empty, then writes it back.
        lifecycleScope.launch(Dispatchers.IO) {
            runCatching { GitHubAuth.restoreSessionFromVault(this@MainActivity) }
            // One-shot local self-heal: repairs stale rows left by an earlier
            // build, versioned so it does not rescan on every cold start.
            runCatching {
                val encryptOn = E2eeManager.isEnabled(this@MainActivity)
                SelfHeal.runIfNeeded(
                    this@MainActivity,
                    AppDatabase.getDatabase(this@MainActivity).noteDao(),
                    encryptOn
                )
            }
            // Refresh the remote config off the main thread; any failure
            // leaves the cached snapshot (or built-in defaults) in place.
            GitHubAuth.notesSession(this@MainActivity)?.let {
                runCatching { RemoteConfig.refresh(this@MainActivity, it.token, it.login) }
            }
        }
        // First run: seed the vault with the README note and the usage guide.
        // On later launches, refresh the seeded notes in place so existing
        // users see the latest README / guide text without reinstalling.
        lifecycleScope.launch {
            runCatching {
                SeedNotes.ensureSeeded(this@MainActivity)
                SeedNotes.sync(this@MainActivity)
                SeedNotes.ensureImportedRecord(this@MainActivity)
            }
        }
        themeState = AppThemeState(settingsManager)
        // Refresh any home-screen widgets on app start: widgets are not
        // re-rendered automatically after an app update, and this makes sure
        // an installed widget always shows the current notes.
        runCatching { NoteWidgetProvider.notifyChanged(this) }

        setContent {
            val theme = themeColorOf(themeState.themeColor)
            val colorScheme = if (themeState.darkMode) {
                darkColorScheme(
                    primary = theme.primary,
                    onPrimary = Color.White,
                    background = DarkBg,
                    surface = DarkSurface,
                    onBackground = DarkText,
                    onSurface = DarkText,
                    secondary = theme.accent
                )
            } else {
                lightColorScheme(
                    primary = theme.primary,
                    onPrimary = Color.White,
                    background = LightBg,
                    surface = LightSurface,
                    onBackground = LightText,
                    onSurface = LightText,
                    secondary = theme.accent
                )
            }

            MaterialTheme(colorScheme = colorScheme) {
                val navController = rememberNavController()
                this@MainActivity.navController = navController
                // Tapping an inbox notification carries this extra: go
                // straight to the inbox instead of making the user dig
                // through Settings for it.
                LaunchedEffect(Unit) {
                    val incoming = this@MainActivity.intent
                    if (incoming?.getBooleanExtra(InboxWatcher.EXTRA_OPEN_INBOX, false) == true) {
                        incoming.removeExtra(InboxWatcher.EXTRA_OPEN_INBOX)
                        navController.navigate("inbox")
                    }
                }
                // Silent: at most one check a day, download in the background,
                // prompt only once the APK is already verified on disk.
                AutoUpdatePrompt(this@MainActivity, resolveStrings(themeState.language))
                val bgColor = if (themeState.darkMode) DarkBg else LightBg
                // The DecorView keeps the color from the theme XML (#F5F5F0)
                // unless we set it. While the IME slides up the window can be
                // resized/revealed for a frame, and that stale light background
                // is what shows up as a "blank" flash in dark mode.
                LaunchedEffect(bgColor) {
                    this@MainActivity.window.setBackgroundDrawable(
                        android.graphics.drawable.ColorDrawable(bgColor.toArgb())
                    )
                }

                // Lock gate: biometric app lock and/or E2EE (master-password)
                // both keep the whole UI behind the unlock screen.
                val e2eeLocked = E2eeManager.isLocked(this@MainActivity)
                if ((themeState.appLockEnabled || E2eeManager.isEnabled(this@MainActivity)) && !appUnlocked) {
                    AppLockScreen(
                        activity = this@MainActivity,
                        themeState = themeState,
                        e2eeEnabled = E2eeManager.isEnabled(this@MainActivity),
                        onUnlocked = { appUnlocked = true }
                    )
                } else {
                    NavHost(
                        navController = navController,
                        startDestination = "list",
                        modifier = Modifier
                            .background(bgColor)
                            // Debug mode: log every tap with its page route and
                            // position. Observes only — never consumes — and
                            // never touches note text. See DebugTaps.kt.
                            .debugTapLog(themeState.debugMode) {
                                navController.currentDestination?.route ?: "unknown"
                            }
                    ) {
                    composable("list") {
                        NotesScreen(viewModel, navController, themeState, settingsManager)
                    }
                    composable("add") {
                        // The new-note page must never inherit another note's save
                        // identity: every time it becomes the current destination
                        // (first entry or returning from a backlink jump) reset to
                        // "brand new note" so autosave inserts instead of overwriting.
                        val currentBackStackEntry by navController.currentBackStackEntryAsState()
                        LaunchedEffect(currentBackStackEntry?.id) {
                            if (currentBackStackEntry?.destination?.route == "add") {
                                viewModel.setCurrentNoteId(0)
                            }
                        }
                        // First autosave of a brand-new note inserts a row; switch the
                        // route to edit/{id} so the editor keeps a stable identity and
                        // later backlink jumps return to the same saved note.
                        LaunchedEffect(Unit) {
                            viewModel.savedNoteEvents.collect { savedId ->
                                if (savedId > 0) {
                                    navController.navigate("edit/$savedId") {
                                        popUpTo("add") { inclusive = true }
                                    }
                                }
                            }
                        }
                        NoteEntryScreen(
                            onNavigateUp = {
                                settingsManager.lastNoteId = 0
                                navController.navigateUp()
                            },
                            onContentChange = { title, content, indents, tags ->
                                viewModel.autoSaveNote(title, content, indents, tags)
                            },
                            onOpenNoteById = { id ->
                                settingsManager.openNoteAtTop = true
                                if (id == 0) navController.navigate("add")
                                else navController.navigate("edit/$id")
                            },
                            viewModel = viewModel,
                            themeState = themeState,
                            autoFocusKeyboard = true
                        )
                    }
                    composable(
                        "edit/{noteId}",
                        arguments = listOf(navArgument("noteId") { type = NavType.IntType }),
                        // Opening a note is the most frequent navigation here;
                        // the default 220 ms fade reads as part of the load.
                        // Keep a short fade so the switch still looks animated
                        // but the content is on screen ~130 ms sooner.
                        enterTransition = { fadeIn(tween(90)) },
                        exitTransition = { fadeOut(tween(90)) }
                    ) { backStackEntry ->
                        val noteId = backStackEntry.arguments?.getInt("noteId") ?: 0
                        var note by remember { mutableStateOf<Note?>(null) }
                        // Guards the second effect below: entering the page
                        // fires both effects for the same id, which used to
                        // mean two Room reads plus two full decrypts on every
                        // open — the visible stall after tapping a [[link]].
                        var loadedId by remember { mutableStateOf(-1) }
                        LaunchedEffect(noteId) {
                            loadedId = noteId
                            val loaded = viewModel.getNoteForEdit(noteId)
                            note = loaded
                            if (loaded != null) viewModel.setCurrentNote(loaded)
                            else viewModel.setCurrentNoteId(0)
                            // Session snapshot: remember the last opened note so a
                            // cold start can restore it.
                            if (loaded != null) settingsManager.lastNoteId = noteId.toLong()
                        }
                        // Re-bind the save identity whenever this page becomes the
                        // current destination again (first entry, or returning from a
                        // backlink jump). A jump leaves the shared uuid pointing at the
                        // jumped-to note; without this the next autosave would update
                        // the wrong row.
                        val currentBackStackEntry by navController.currentBackStackEntryAsState()
                        LaunchedEffect(currentBackStackEntry?.id) {
                            if (currentBackStackEntry?.destination?.route == "edit/{noteId}") {
                                val id = currentBackStackEntry?.arguments?.getInt("noteId") ?: noteId
                                if (id != loadedId) {
                                    loadedId = id
                                    val loaded = viewModel.getNoteForEdit(id)
                                    if (loaded != null) viewModel.setCurrentNote(loaded)
                                    else viewModel.setCurrentNoteId(0)
                                }
                            }
                        }
                        // Restore the editor offset only when it belongs to this
                        // note (session resume); any jump lands at the top.
                        val initialScrollForNote = remember(noteId) {
                            if (settingsManager.openNoteAtTop) {
                                settingsManager.openNoteAtTop = false
                                0
                            } else if (settingsManager.editScrollNoteId == noteId.toLong()) {
                                settingsManager.editScroll
                            } else 0
                        }
                        // Consumed once per entry: a jump opens rendered, a
                        // normal open (list, restore) stays fully editable.
                        // Per-note memory wins; otherwise a link jump opens
                        // rendered and a normal open stays editable. The jump
                        // flag is always consumed so it can never leak.
                        note?.let { n ->
                            // A long body opens rendered: 390 editable fields
                            // cost most of the first frame, while the same
                            // paragraphs as plain Text paint far faster. The
                            // top-bar switch still flips it to editing.
                            val startInReadMode = remember(noteId, n.content.length) {
                                val fromLink = settingsManager.openNoteInReadMode.also {
                                    settingsManager.openNoteInReadMode = false
                                }
                                settingsManager.storedReadMode(noteId)
                                    ?: (fromLink || n.content.length >= LONG_NOTE_RENDER_CHARS)
                            }
                            val reminderContext = LocalContext.current
                            NoteEntryScreen(
                                noteId = noteId,
                                startInReadMode = startInReadMode,
                                initialTitle = n.title,
                                initialContent = n.content,
                                initialTimestamp = n.timestamp,
                                initialPinned = n.pinned,
                                initialIndents = n.indents,
                                initialReminderAt = n.reminderAt,
                                initialTags = n.tags,
                                onNavigateUp = {
                                    // Leaving the editor ends the session snapshot.
                                    settingsManager.lastNoteId = 0
                                    navController.navigateUp()
                                },
                                onContentChange = { title, content, indents, tags ->
                                    viewModel.autoSaveNote(title, content, indents, tags)
                                },
                                initialScroll = initialScrollForNote,
                                onReadModeChange = { read -> settingsManager.storeReadMode(noteId, read) },
                                onScrollChange = { v ->
                                    settingsManager.editScroll = v
                                    settingsManager.editScrollNoteId = noteId.toLong()
                                },
                                onTogglePin = {
                                    val current = note
                                    if (current != null) {
                                        viewModel.setPinned(current, !current.pinned)
                                    }
                                },
                                onReminderChange = { reminderAt ->
                                    val current = note
                                    if (current != null) {
                                        if (reminderAt != null) {
                                            ReminderScheduler.schedule(
                                                reminderContext, current.id, current.title, reminderAt
                                            )
                                        } else {
                                            ReminderScheduler.cancel(reminderContext, current.id)
                                        }
                                        viewModel.setReminder(current.id, reminderAt)
                                    }
                                },
                                onOpenNoteById = { id ->
                                    settingsManager.openNoteAtTop = true
                                    if (id == 0) {
                                        navController.navigate("add")
                                    } else {
                                        // Jumping from one note to another is a
                                        // reading move: open the target rendered
                                        // instead of composing hundreds of
                                        // editable fields before the first frame.
                                        settingsManager.openNoteInReadMode = true
                                        navController.navigate("edit/$id")
                                    }
                                },
                                viewModel = viewModel,
                                themeState = themeState
                            )
                        }
                    }
                    composable(
                        "search-result/{noteId}?query={query}&match={match}",
                        arguments = listOf(
                            navArgument("noteId") { type = NavType.IntType },
                            navArgument("query") { type = NavType.StringType; defaultValue = "" },
                            navArgument("match") { type = NavType.IntType; defaultValue = 0 }
                        )
                    ) { backStackEntry ->
                        val noteId = backStackEntry.arguments?.getInt("noteId") ?: 0
                        val query = backStackEntry.arguments?.getString("query") ?: ""
                        val match = backStackEntry.arguments?.getInt("match") ?: 0
                        var note by remember { mutableStateOf<Note?>(null) }
                        LaunchedEffect(noteId) {
                            note = viewModel.getNoteForEdit(noteId)
                        }
                        note?.let { n ->
                            SearchResultScreen(
                                note = n,
                                query = query,
                                initialMatch = match,
                                themeState = themeState,
                                onBack = { navController.navigateUp() },
                                onEdit = { navController.navigate("edit/$noteId") }
                            )
                        }
                    }
                    composable("trash") {
                        TrashScreen(
                            viewModel = viewModel,
                            themeState = themeState,
                            onNavigateUp = { navController.navigateUp() }
                        )
                    }
                    composable("settings") {
                        SettingsScreen(
                            onNavigateUp = { navController.navigateUp() },
                            onOpenInbox = { navController.navigate("inbox") },
                            onNavigate = { route -> navController.navigate(route) },
                            themeState = themeState,
                            settingsManager = settingsManager,
                            viewModel = viewModel
                        )
                    }
                    composable("inbox") {
                        InboxScreen(
                            themeState = themeState,
                            onNavigateUp = { navController.navigateUp() }
                        )
                    }
                    composable("board") {
                        BoardScreen(
                            themeState = themeState,
                            onNavigateUp = { navController.navigateUp() }
                        )
                    }
                    // One page per Settings tool. Each is a real screen (back
                    // arrow in its own bar), not a sheet over the list.
                    composable("tool/{kind}") { entry ->
                        ToolScreen(
                            kind = entry.arguments?.getString("kind") ?: "usage",
                            themeState = themeState,
                            settingsManager = settingsManager,
                            viewModel = viewModel,
                            onBack = { navController.navigateUp() },
                            onOpenNote = { id -> navController.navigate("edit/$id") }
                        )
                    }
                }
                }

                // Widget / reminder taps → open the requested note (or create a
                // new one) once the NavHost is ready. Deferred until after the
                // biometric unlock so the NavHost is actually composed; later
                // taps arrive via onNewIntent.
                LaunchedEffect(appUnlocked) {
                    if (appUnlocked) {
                        val widgetNote = intent?.getIntExtra(NoteWidgetProvider.EXTRA_NOTE_ID, -1) ?: -1
                        // A note id in the launch intent (widget tap, reminder,
                        // quick-note save) must open that note on cold start;
                        // previously it was skipped and only falls through to
                        // the last-opened snapshot.
                        if (widgetNote > 0) handleWidgetIntent(intent)
                        // Session snapshot: cold start restores the last opened
                        // note (unless a widget tap already opened one).
                        if (widgetNote <= 0) {
                            val snapshotNote = settingsManager.lastNoteId
                            if (snapshotNote > 0) {
                                navController.navigate("edit/$snapshotNote")
                            }
                        }
                    }
                }
                LaunchedEffect(pendingUnlock) {
                    if (pendingUnlock) {
                        pendingUnlock = false
                        appUnlocked = true
                    }
                }
                LaunchedEffect(pendingEnableLock) {
                    if (pendingEnableLock) {
                        pendingEnableLock = false
                        themeState.appLockEnabled = true
                        settingsManager.appLockEnabled = true
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        // Only route taps once the app is unlocked; a locked launch defers
        // routing to the LaunchedEffect above when the lock is lifted.
        if (appUnlocked) handleWidgetIntent(intent)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        when (requestCode) {
            REQ_UNLOCK -> if (resultCode == RESULT_OK) pendingUnlock = true
            REQ_ENABLE_LOCK -> if (resultCode == RESULT_OK) pendingEnableLock = true
        }
    }

    /** Routes home-screen widget taps: note_id → open editor. Safe to call
     * before the NavHost exists (no-op then). */
    private fun handleWidgetIntent(intent: Intent?) {
        if (intent == null) return
        val noteId = intent.getIntExtra(NoteWidgetProvider.EXTRA_NOTE_ID, -1)
        val nav = navController ?: return
        if (noteId > 0) nav.navigate("edit/$noteId")
    }
}
