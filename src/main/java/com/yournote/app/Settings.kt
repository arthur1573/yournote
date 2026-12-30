// yournote · 设置屏、设置行与上传链接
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
import androidx.compose.ui.text.input.VisualTransformation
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

// ─── Settings Screen ──────────────────────────────────────────
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onNavigateUp: () -> Unit,
    onOpenInbox: () -> Unit,
    onNavigate: (String) -> Unit,
    themeState: AppThemeState,
    settingsManager: SettingsManager,
    viewModel: NotesViewModel
) {
    val context = LocalContext.current
    var showClearDialog by remember { mutableStateOf(false) }
    // Import library (Settings → Import content).
    var showImportDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var importDialogOpenedAt by remember { mutableStateOf(0L) }
    var importingSourceId by remember { mutableStateOf<String?>(null) }
    // Live import progress (label + 0..1 fraction) shown inside the dialog.
    var importProgressLabel by remember { mutableStateOf<String?>(null) }
    var importProgressValue by remember { mutableStateOf(0f) }
    // Inbox (developer replies) + update check. The inbox is read from a
    // six-hour disk cache, so opening Settings repeatedly does not hit the
    // network each time.
    var inboxItems by remember { mutableStateOf<List<Inbox.Message>>(emptyList()) }
    var inboxLoaded by remember { mutableStateOf(false) }
    // The inbox itself is a separate page (route "inbox"); Settings only keeps
    // the cached snapshot around for the unread badge on its entry row.
    var updateBusy by remember { mutableStateOf(false) }
    var showUpdateDialog by remember { mutableStateOf(false) }
    var updateBody by remember { mutableStateOf("") }
    var updateHasNew by remember { mutableStateOf(false) }
    var updateNewLabel by remember { mutableStateOf("") }
    // In-app APK download (no browser hand-off): progress + finished file.
    var downloadBusy by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableStateOf(0f) }
    var downloadSizeText by remember { mutableStateOf("") }
    var downloadFailed by remember { mutableStateOf(false) }
    var downloadedApk by remember { mutableStateOf<java.io.File?>(null) }
    var downloadJob by remember { mutableStateOf<Job?>(null) }
    // Improvement program: the exact payload, shown on demand.
    var usagePreview by remember { mutableStateOf<String?>(null) }
    var usageRaw by remember { mutableStateOf("") }
    // The note count comes from the list this page already observes. Asking
    // Room for it on tap queued behind an in-flight sync's writes, which is
    // what made the dialog feel slow even after the query moved off the UI
    // thread; a count over the in-memory list cannot block on a writer.
    val settingsNotes by viewModel.notes.collectAsStateWithLifecycle()
    // Tools that used to be opened from the note list (tasks, command palette,
    // statistics) now render right here, over this page, so tapping a row no
    // longer leaves Settings just to show a sheet.
    var toolTasksOpen by remember { mutableStateOf(false) }
    var toolStatsOpen by remember { mutableStateOf(false) }

    // One download routine, reused by the first attempt and by "retry".
    val updateScope = rememberCoroutineScope()
    val startUpdateDownload: () -> Unit = {
        downloadBusy = true
        downloadFailed = false
        downloadProgress = 0f
        downloadSizeText = ""
        downloadJob = updateScope.launch {
            val file = UpdateCheck.downloadToCache(context) { read, total ->
                // Called on the IO thread; hop to main so the bar redraws
                // at the frame rate instead of racing the compositor.
                updateScope.launch {
                    if (total > 0) {
                        downloadProgress = (read.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                        downloadSizeText =
                            "${UpdateCheck.sizeText(read)} / ${UpdateCheck.sizeText(total)}"
                    } else {
                        downloadSizeText = UpdateCheck.sizeText(read)
                    }
                }
            }
            downloadBusy = false
            if (file != null) {
                downloadProgress = 1f
                downloadedApk = file
            } else {
                downloadFailed = true
            }
        }
    }
    var importMsg by remember { mutableStateOf<String?>(null) }
    var importMsgIsError by remember { mutableStateOf(false) }
    // Custom import (arbitrary GitHub repo / article URL).
    var showCustomImportDialog by remember { mutableStateOf(false) }
    var customUrl by remember { mutableStateOf("") }
    var customTitle by remember { mutableStateOf("") }
    var customImporting by remember { mutableStateOf(false) }
    // Import management: list + cascade delete.
    var importRecords by remember { mutableStateOf(ImportSources.getImportRecords(context)) }
    // Default on: the guide is the app's own content. The switch exists so a
    // user who does not want it can stop the launch bootstrap for good.
    var autoImportGuide by remember { mutableStateOf(ImportSources.isAutoImportEnabled(context)) }
    var confirmDeleteImportId by remember { mutableStateOf<String?>(null) }
    var deletingImport by remember { mutableStateOf(false) }
    // Gmail inbox feed: the relay holds the pre-seeded token; this switch only
    // toggles the local feed row. No credentials or interactive auth on-device.
    var gmailEnabled by remember { mutableStateOf(settingsManager.gmailEnabled) }
    var gmailBusy by remember { mutableStateOf(false) }
    var gmailMsg by remember { mutableStateOf<String?>(null) }
    // Import sync: which source is currently re-pulling its upstream content.
    var syncingSourceId by remember { mutableStateOf<String?>(null) }
    val feeds by viewModel.feeds.collectAsStateWithLifecycle()
    // Curated sources: re-read every time the dialog opens, so a source
    // removed from (or added to) the bundled library shows up immediately.
    var importSources by remember { mutableStateOf(ImportSources.load(context)) }
    // Backup / restore state (moved into Settings from the home overflow menu).
    var pendingExportUri by remember { mutableStateOf<Uri?>(null) }
    var pendingImportJson by remember { mutableStateOf<String?>(null) }
    var passwordInput by remember { mutableStateOf("") }
    var passwordDialogMode by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        // Paint from disk first: history() reads SharedPreferences only, never
        // the network, so the list is already populated the moment the user
        // expands it. The refresh then merges new messages in from behind.
        inboxItems = Inbox.history(context)
        inboxLoaded = true
        // A freshly installed build always re-reads the inbox, so the release
        // note that came with it shows up instead of the six-hour cache.
        inboxItems = withContext(Dispatchers.IO) { Inbox.refreshAfterUpgrade(context, force = true) }
    }
    // One-shot cleanup: the built-in "awesome" library entry was retired, so
    // also drop any note the user who imported it earlier still has.
    LaunchedEffect(Unit) {
        runCatching { ImportSources.purgeRetiredImports(context) }
        importRecords = ImportSources.getImportRecords(context)
    }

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
    val strings = resolveStrings(themeState.language)
    val primary = themeColorOf(themeState.themeColor).primary
    val textColor = if (themeState.darkMode) DarkText else LightText
    val subtextColor = if (themeState.darkMode) DarkSubtext else LightSubtext
    val cardBg = if (themeState.darkMode) DarkSurface else LightSurface

    // Import progress: the worker thread reports phases/totals, this
    // maps them to localized text + a progress fraction.
    val progressLabel: (ImportSources.ImportProgress) -> String = { p ->
        when (p.phase) {
            ImportSources.Phase.FETCH -> strings.importProgressFetch
            ImportSources.Phase.FORMAT -> strings.importProgressFormat
            ImportSources.Phase.WRITE -> strings.importProgressWrite
            ImportSources.Phase.CHAPTERS -> strings.importProgressChapters
                .replace("%1", (p.current + 1).toString())
                .replace("%2", p.total.toString())
            ImportSources.Phase.DONE -> strings.importProgressDone
        }
    }
    val progressFraction: (ImportSources.ImportProgress) -> Float = { p ->
        when (p.phase) {
            ImportSources.Phase.FETCH -> 0.05f
            ImportSources.Phase.FORMAT -> 0.12f
            ImportSources.Phase.CHAPTERS ->
                if (p.total <= 0) 0.5f
                else 0.12f + 0.78f * ((p.current + 1).toFloat() / p.total.toFloat())
            ImportSources.Phase.WRITE -> 0.92f
            ImportSources.Phase.DONE -> 1f
        }.coerceIn(0f, 1f)
    }
    val postProgress: (ImportSources.ImportProgress) -> Unit = { p ->
        // Called from Dispatchers.IO: snapshot state must be written on
        // the main thread, so hop back before touching it.
        Handler(Looper.getMainLooper()).post {
            importProgressLabel = progressLabel(p)
            importProgressValue = progressFraction(p)
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
        onResult = { uri ->
            uri?.let {
                try {
                    val displayName = queryDisplayName(context, it)
                    if (displayName != null && !displayName.endsWith(".yournote", ignoreCase = true)) {
                        Toast.makeText(context, strings.invalidFileFormat, Toast.LENGTH_SHORT).show()
                        return@let
                    }
                    val json = context.contentResolver.openInputStream(it)?.use { stream ->
                        BufferedReader(InputStreamReader(stream)).readText()
                    }
                    if (json.isNullOrBlank()) {
                        Toast.makeText(context, strings.importFailedEmpty, Toast.LENGTH_SHORT).show()
                    } else {
                        pendingImportJson = json
                        passwordInput = ""
                        passwordDialogMode = "import"
                    }
                } catch (e: Exception) {
                    Toast.makeText(context, strings.importFailedInvalid, Toast.LENGTH_SHORT).show()
                }
            }
        }
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.settings, color = Color.White, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onNavigateUp) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.back, tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = if (themeState.darkMode) DarkSurface else primary,
                    titleContentColor = Color.White
                )
            )
        },
        containerColor = if (themeState.darkMode) DarkBg else LightBg
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Inbox first: it is the one row whose content actually changes,
            // and it used to require scrolling past the whole Tools card.
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = cardBg),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(modifier = Modifier.padding(vertical = 8.dp)) {
                        // Note mirroring to the user's own GitHub repo.
                        // Observed, not remembered: a token pasted in this
                        // dialog has to clear the "not signed in" subtitle on
                        // every surface at once, and stay cleared after a
                        // restart.
                        val notesGhFlow = remember { GitHubAuth.observeSession(context) }
                        val notesGh by notesGhFlow.collectAsState()
                        var notesSyncBusy by remember { mutableStateOf(false) }
                        var notesSyncMsg by remember { mutableStateOf<String?>(null) }
                        var notesSyncCode by remember { mutableStateOf<String?>(null) }
                        // Live sync progress: stage label plus done/total counter.
                        var notesSyncStage by remember { mutableStateOf<NotesSync.Stage?>(null) }
                        var notesSyncDone by remember { mutableStateOf(0) }
                        var notesSyncTotal by remember { mutableStateOf(0) }
                        // Main mirror repo size in KB, read once per opened dialog.
                        var notesRepoKb by remember { mutableStateOf<Long?>(null) }
                        // Pasted personal access token: the fallback that survives
                        // GitHub revoking the OAuth login.
                        var notesPatText by remember { mutableStateOf("") }
                        var showNotesSyncDialog by remember { mutableStateOf(false) }
                        // Which of the two sign-in entries opened the dialog:
                        // "gh" is the browser device flow, "token" a pasted PAT.
                        var notesSyncMode by remember { mutableStateOf("gh") }
                        // Verification page of the current device-code request, so the
                        // dialog can offer "open again" when the browser never came up.
                        var notesSyncUrl by remember { mutableStateOf<String?>(null) }
                        val unread =
                            if (inboxLoaded) Inbox.unreadCount(context, inboxItems) else 0
                        SettingsRow(
                            title = strings.checkUpdate,
                            subtitle = if (updateBusy) strings.updateChecking else strings.checkUpdateDesc,
                            textColor = textColor,
                            subtextColor = subtextColor,
                            onClick = {
                                DebugLog.action("settings.check-update")
                                if (!updateBusy) {
                                    updateBusy = true
                                    scope.launch {
                                        val res = runCatching {
                                            val info = withContext(Dispatchers.IO) { UpdateCheck.fetch() }
                                            val installed = UpdateCheck.currentVersionCode(context)
                                            info to installed
                                        }
                                        updateBusy = false
                                        val info = res.getOrNull()?.first
                                        val installed = res.getOrNull()?.second ?: 0
                                        if (info == null || info.versionCode <= 0) {
                                            updateHasNew = false
                                            updateBody = strings.updateFailed
                                            showUpdateDialog = true
                                        } else if (info.versionCode > installed) {
                                            updateHasNew = true
                                            updateNewLabel = "${info.versionName} (${info.versionCode})"
                                            updateBody = strings.updateAvailable(updateNewLabel)
                                            showUpdateDialog = true
                                            downloadFailed = false
                                            downloadedApk = null
                                            startUpdateDownload()
                                        } else {
                                            updateHasNew = false
                                            updateBody = strings.updateLatest
                                            showUpdateDialog = true
                                        }
                                    }
                                }
                            }
                        ) {
                            Icon(Icons.Filled.KeyboardArrowRight, contentDescription = null, tint = subtextColor)
                        }
                        HorizontalDivider(color = subtextColor.copy(alpha = 0.2f))
                        SettingsRow(
                            title = strings.inbox,
                            subtitle = if (unread > 0) strings.inboxUnread(unread) else strings.inboxDesc,
                            textColor = textColor,
                            subtextColor = subtextColor,
                            onClick = {
                                // The history lives on its own page now; the row only
                                // carries the unread count as a shortcut into it.
                                DebugLog.action("settings.inbox")
                                onOpenInbox()
                            }
                        ) {
                            Icon(
                                Icons.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = if (unread > 0) primary else subtextColor
                            )
                        }
                        HorizontalDivider(color = subtextColor.copy(alpha = 0.2f))
                        // Notes live in the user's own GitHub repo; the row shows
                        // the linked account once approved.
                        val notesGhNow = notesGh
                        if (notesGhNow != null) {
                            // Signed in: one row carries the account; tapping it
                            // opens the credential dialog to replace the login.
                            SettingsRow(
                                title = strings.notesSync,
                                subtitle = "@${notesGhNow.login} · ${GitHubNotes.REPO_NAME}",
                                textColor = textColor,
                                subtextColor = subtextColor,
                                onClick = {
                                    DebugLog.action("settings.notes-sync")
                                    notesSyncMode = "gh"
                                    showNotesSyncDialog = true
                                }
                            ) {
                                Icon(
                                    Icons.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = primary
                                )
                            }
                        } else {
                            // Signed out: offer both ways to sign in.
                            SettingsRow(
                                title = strings.notesWebLoginTitle,
                                subtitle = strings.notesWebLoginDesc,
                                textColor = textColor,
                                subtextColor = subtextColor,
                                onClick = {
                                    DebugLog.action("settings.notes-gh-login")
                                    notesSyncMode = "gh"
                                    showNotesSyncDialog = true
                                }
                            ) {
                                Icon(
                                    Icons.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = subtextColor
                                )
                            }
                            HorizontalDivider(color = subtextColor.copy(alpha = 0.2f))
                            SettingsRow(
                                title = strings.notesTokenLoginTitle,
                                subtitle = strings.notesTokenSteps.lineSequence().first(),
                                textColor = textColor,
                                subtextColor = subtextColor,
                                onClick = {
                                    DebugLog.action("settings.notes-token-login")
                                    notesSyncMode = "token"
                                    showNotesSyncDialog = true
                                }
                            ) {
                                Icon(
                                    Icons.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = subtextColor
                                )
                            }
                        }
                        HorizontalDivider(color = subtextColor.copy(alpha = 0.2f))
                        // GitHub relay: sign-in and sync go through the Pages
                        // function when github.com itself is unreachable. Off by
                        // default because the token then passes Cloudflare.
                        SettingsRow(
                            title = strings.ghRelay,
                            subtitle = strings.ghRelayDesc,
                            textColor = textColor,
                            subtextColor = subtextColor
                        ) {
                            Switch(
                                checked = themeState.ghProxyEnabled,
                                onCheckedChange = { enable ->
                                    DebugLog.action("settings.gh-relay")
                                    themeState.ghProxyEnabled = enable
                                    settingsManager.ghProxyEnabled = enable
                                    Toast.makeText(
                                        context,
                                        if (enable) strings.ghRelayOnToast else strings.ghRelayOffToast,
                                        Toast.LENGTH_SHORT
                                    ).show()
                                },
                                modifier = Modifier.testTag("switch_gh_relay")
                            )
                        }
                        if (showNotesSyncDialog) {
                            val session = notesGh
                            // Every visible state of this dialog, not only the
                            // "sync now" outcome: code shown, account, method,
                            // busy and the message line all land in the log.
                            LaunchedEffect(
                                notesSyncMode, session?.login, session?.method,
                                session?.refreshToken, notesSyncCode, notesSyncBusy,
                                notesSyncMsg, themeState.ghProxyEnabled
                            ) {
                                DebugLog.dialog(
                                    "settings.sync",
                                    buildString {
                                        append("screen=")
                                        append(if (notesSyncMode == "token") "token" else "github")
                                        append(" account=")
                                        append(session?.login ?: "signed-out")
                                        append(" method=")
                                        append(
                                            if (session?.method == GitHubAuth.METHOD_TOKEN)
                                                "token" else "oauth"
                                        )
                                        append(" refresh=")
                                        append(session?.refreshToken != null)
                                        append(" tokenLen=")
                                        append(session?.token?.length ?: 0)
                                        append(" relay=")
                                        append(themeState.ghProxyEnabled)
                                        append(" busy=")
                                        append(notesSyncBusy)
                                        append(" code=")
                                        append(notesSyncCode ?: "-")
                                        append(" msg=")
                                        append(notesSyncMsg ?: "-")
                                    }
                                )
                                if (session != null) {
                                    notesRepoKb = withContext(Dispatchers.IO) {
                                        GitHubNotes.repoSizeKb(session.token, session.login)
                                    }
                                }
                            }
                            val clipboard = LocalClipboardManager.current
                            // One web-login routine for both cases: signing in
                            // from scratch, and replacing a token that GitHub
                            // stopped accepting.
                            val startWebLogin: () -> Unit = {
                                notesSyncBusy = true
                                notesSyncMsg = null
                                notesSyncCode = null
                                notesSyncUrl = null
                                scope.launch {
                                    // repo scope: this token must be able to create
                                    // and write the repository, unlike the feedback one.
                                    val device = withContext(Dispatchers.IO) {
                                        GitHubAuth.requestDeviceCode(GitHubAuth.SCOPE_REPO)
                                    }
                                    if (device == null) {
                                        notesSyncBusy = false
                                        notesSyncMsg = strings.notesLoginFailed
                                        return@launch
                                    }
                                    notesSyncCode = device.userCode
                                    notesSyncUrl = device.verifyUrl
                                    // The browser may refuse the intent; the dialog
                                    // then keeps the code and a tappable link up.
                                    GitHubAuth.openVerification(context, device.verifyUrl)
                                    val approved = withContext(Dispatchers.IO) {
                                        GitHubAuth.awaitSession(device)
                                    }
                                    notesSyncCode = null
                                    if (approved == null) {
                                        notesSyncBusy = false
                                        notesSyncMsg = strings.notesLoginFailed
                                        return@launch
                                    }
                                    GitHubAuth.saveNotesSession(context, approved)
                                    // Settings follow the account: pull the
                                    // snapshot it saved last time, apply only
                                    // the keys it actually has, then write the
                                    // merged result back so this phone becomes
                                    // the account's new reference.
                                    val settingsChanged = withContext(Dispatchers.IO) {
                                        RemoteConfig.refresh(context, approved.token, approved.login)
                                        val remote = GitHubNotes.readSettings(approved.token, approved.login)
                                        val changed = remote.second
                                            ?.let { SettingsSync.apply(settingsManager, it) } ?: 0
                                        GitHubNotes.writeSettings(
                                            approved.token,
                                            approved.login,
                                            SettingsSync.collect(settingsManager)
                                        )
                                        changed
                                    }
                                    if (settingsChanged > 0) applySettingsToTheme(themeState, settingsManager, context)
                                    // First sign-in creates the repo and uploads
                                    // everything, so the row is useful after one tap.
                                    val res = withContext(Dispatchers.IO) {
                                        val repo = GitHubNotes.ensureRepo(
                                            approved.token, approved.login
                                        )
                                        if (!repo.ok) return@withContext repo to 0
                                        val dao = AppDatabase.getDatabase(context).noteDao()
                                        val local = dao.getAllNotesRaw().map {
                                            it.copy(
                                                title = E2eeManager.decryptText(it.title),
                                                content = E2eeManager.decryptText(it.content)
                                            )
                                        }
                                        GitHubNotes.push(
                                            approved.token, approved.login, local
                                        ) to local.size
                                    }
                                    notesSyncBusy = false
                                    notesSyncMsg = res.first.message
                                }
                            }
                            AlertDialog(
                                onDismissRequest = { if (!notesSyncBusy) showNotesSyncDialog = false },
                                title = {
                                    Text(
                                        when {
                                            session != null -> strings.notesSync
                                            notesSyncMode == "token" -> strings.notesTokenLoginTitle
                                            else -> strings.notesWebLoginTitle
                                        }
                                    )
                                },
                                text = {
                                    Column(Modifier.verticalScroll(rememberScrollState())) {
                                        Text(
                                            strings.notesSyncHint,
                                            fontSize = 12.sp,
                                            color = textColor.copy(alpha = 0.75f)
                                        )
                                        if (session != null) {
                                            Spacer(Modifier.height(10.dp))
                                            Text("@${session.login}", fontSize = 13.sp, color = primary)
                                            Text(
                                                "github.com/${session.login}/${GitHubNotes.REPO_NAME}",
                                                fontSize = 11.sp,
                                                color = textColor.copy(alpha = 0.6f)
                                            )
                                            // Which sign-in is behind this token: a pasted
                                            // token and a browser approval behave differently
                                            // when GitHub starts rejecting it.
                                            Text(
                                                "${strings.notesAuthMethod}: " + (
                                                    if (session.method == GitHubAuth.METHOD_TOKEN)
                                                        strings.notesAuthToken
                                                    else strings.notesAuthOauth
                                                    ),
                                                fontSize = 11.sp,
                                                color = textColor.copy(alpha = 0.6f)
                                            )
                                            notesRepoKb?.let { kb ->
                                                Spacer(Modifier.height(4.dp))
                                                Text(
                                                    strings.notesRepoSize(kb),
                                                    fontSize = 11.sp,
                                                    color = subtextColor
                                                )
                                            }
                                            Spacer(Modifier.height(6.dp))
                                            Text(
                                                strings.notesMultiRepoTip,
                                                fontSize = 10.sp,
                                                lineHeight = 14.sp,
                                                color = subtextColor.copy(alpha = 0.85f)
                                            )
                                        }
                                        Spacer(Modifier.height(12.dp))
                                        HorizontalDivider(color = subtextColor.copy(alpha = 0.2f))
                                        Spacer(Modifier.height(10.dp))
                                        if (notesSyncMode == "token") {
                                            // ── Method 2: a pasted classic token. Kept while
                                            // signed in, because a revoked web token is
                                            // replaced here without dropping the account.
                                            Text(
                                                strings.notesTokenSteps,
                                                fontSize = 11.sp,
                                                lineHeight = 16.sp,
                                                color = subtextColor
                                            )
                                            // github.com can take a minute to open on
                                            // a slow network, so the link is shown and
                                            // copyable instead of only being a jump.
                                            Text(
                                                GitHubAuth.TOKEN_PAGE_URL,
                                                fontSize = 11.sp,
                                                color = primary,
                                                modifier = Modifier.clickable {
                                                    clipboard.setText(AnnotatedString(GitHubAuth.TOKEN_PAGE_URL))
                                                    Toast.makeText(context, strings.notesTokenCopied, Toast.LENGTH_SHORT).show()
                                                }
                                            )
                                            Row {
                                                TextButton(onClick = {
                                                    clipboard.setText(AnnotatedString(GitHubAuth.TOKEN_PAGE_URL))
                                                    Toast.makeText(context, strings.notesTokenCopied, Toast.LENGTH_SHORT).show()
                                                }) { Text(strings.notesTokenCopyLink, fontSize = 12.sp) }
                                                TextButton(
                                                    onClick = {
                                                        DebugLog.action("settings.notes-token-page")
                                                        GitHubAuth.openVerification(context, GitHubAuth.TOKEN_PAGE_URL)
                                                    }
                                                ) { Text(strings.notesOpenTokenPage, fontSize = 12.sp) }
                                            }
                                            Text(
                                                strings.notesTokenSlowTip,
                                                fontSize = 11.sp,
                                                lineHeight = 15.sp,
                                                color = subtextColor.copy(alpha = 0.85f)
                                            )
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                OutlinedTextField(
                                                    value = notesPatText,
                                                    onValueChange = { notesPatText = it },
                                                    label = { Text(strings.notesPat, fontSize = 11.sp) },
                                                    placeholder = {
                                                        Text(strings.notesTokenPlaceholder, fontSize = 11.sp)
                                                    },
                                                    singleLine = true,
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .testTag("field_gh_pat")
                                                )
                                                TextButton(
                                                    enabled = !notesSyncBusy && notesPatText.isNotBlank(),
                                                    onClick = {
                                                        notesSyncBusy = true
                                                        notesSyncMsg = null
                                                        val raw = notesPatText
                                                        scope.launch {
                                                            val r = withContext(Dispatchers.IO) {
                                                                GitHubAuth.patLogin(context, raw)
                                                            }
                                                            notesSyncBusy = false
                                                            if (r.session != null) {
                                                                // patLogin already saved the session;
                                                                // the shared flow carries it to every row.
                                                                notesPatText = ""
                                                                notesSyncMsg = strings.notesPatSaved
                                                            } else {
                                                                // Raw answer, not a guess: the dialog
                                                                // says exactly why GitHub turned it down.
                                                                notesSyncMsg =
                                                                    strings.notesPatRejected + ": " + (r.error ?: "")
                                                            }
                                                        }
                                                    }
                                                ) { Text(strings.notesPatLogin, fontSize = 12.sp) }
                                            }
                                        } else {
                                            // ── Method 1: the browser device flow.
                                            if (notesSyncCode == null) {
                                                if (session == null) {
                                                    Text(
                                                        strings.notesWebLoginDesc,
                                                        fontSize = 11.sp,
                                                        color = subtextColor
                                                    )
                                                    TextButton(
                                                        enabled = !notesSyncBusy,
                                                        onClick = startWebLogin
                                                    ) {
                                                        Text(strings.notesGithubLogin, fontSize = 12.sp)
                                                    }
                                                }
                                            } else {
                                                Text(
                                                    strings.notesCodeHint,
                                                    fontSize = 11.sp,
                                                    color = subtextColor
                                                )
                                                Spacer(Modifier.height(8.dp))
                                                Text(
                                                    notesSyncCode.orEmpty(),
                                                    fontSize = 22.sp,
                                                    color = primary,
                                                    fontWeight = FontWeight.Bold,
                                                    fontFamily = FontFamily.Monospace,
                                                    modifier = Modifier.clickable {
                                                        clipboard.setText(AnnotatedString(notesSyncCode.orEmpty()))
                                                    }
                                                )
                                                Spacer(Modifier.height(6.dp))
                                                Text(
                                                    "github.com/login/device",
                                                    fontSize = 12.sp,
                                                    color = primary,
                                                    modifier = Modifier.clickable {
                                                        notesSyncUrl?.let { GitHubAuth.openVerification(context, it) }
                                                    }
                                                )
                                                Row {
                                                    TextButton(onClick = {
                                                        clipboard.setText(AnnotatedString(notesSyncCode.orEmpty()))
                                                    }) { Text(strings.notesCopy, fontSize = 12.sp) }
                                                    TextButton(onClick = {
                                                        notesSyncUrl?.let { GitHubAuth.openVerification(context, it) }
                                                    }) { Text(strings.notesOpenPage, fontSize = 12.sp) }
                                                }
                                            }
                                            Spacer(Modifier.height(12.dp))
                                            HorizontalDivider(color = subtextColor.copy(alpha = 0.2f))
                                            Spacer(Modifier.height(10.dp))
                                        }
                                        notesSyncStage?.let { stage ->
                                            val stageLabel = when (stage) {
                                                NotesSync.Stage.CHECK_REPO -> strings.notesStageCheck
                                                NotesSync.Stage.PULL -> strings.notesStagePull
                                                NotesSync.Stage.MERGE -> strings.notesStageMerge
                                                NotesSync.Stage.PUSH -> strings.notesStagePush
                                                NotesSync.Stage.DONE -> strings.notesStageDone
                                            }
                                            Spacer(Modifier.height(8.dp))
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    stageLabel,
                                                    fontSize = 12.sp,
                                                    color = textColor.copy(alpha = 0.85f)
                                                )
                                                if (notesSyncTotal > 0) {
                                                    Spacer(Modifier.width(8.dp))
                                                    Text(
                                                        strings.notesSyncCount(notesSyncDone, notesSyncTotal),
                                                        fontSize = 12.sp,
                                                        color = subtextColor
                                                    )
                                                }
                                            }
                                            if (notesSyncTotal > 0) {
                                                LinearProgressIndicator(
                                                    progress = {
                                                        notesSyncDone.toFloat() / notesSyncTotal
                                                    },
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 2.dp),
                                                    color = primary
                                                )
                                            }
                                        }
                                        notesSyncMsg?.let {
                                            Spacer(Modifier.height(8.dp))
                                            Text(it, fontSize = 12.sp, color = textColor.copy(alpha = 0.85f))
                                        }
                                    }
                                },
                                confirmButton = {
                                    TextButton(
                                        onClick = { showNotesSyncDialog = false },
                                        enabled = !notesSyncBusy
                                    ) { Text(strings.done) }
                                },
                                dismissButton = {
                                    if (session != null) {
                                        Row {
                                            TextButton(
                                                enabled = !notesSyncBusy,
                                                onClick = {
                                                    notesSyncBusy = true
                                                    notesSyncMsg = null
                                                    notesSyncStage = null
                                                    notesSyncDone = 0
                                                    notesSyncTotal = 0
                                                    val syncStartedMs = System.currentTimeMillis()
                                                    // 同步挂在 ViewModel 作用域：离开设置页不会取消后台任务。
                                                    viewModel.viewModelScope.launch {
                                                        var outcome: NotesSync.Outcome? = null
                                                        var cancelled = false
                                                        try {
                                                            // Same hard cap as the home pull: a stalled
                                                            // request must never leave the button disabled.
                                                            withTimeout(90_000L) {
                                                                // runWithRenewal refreshes the stored
                                                                // session in place on a 401; the observed
                                                                // flow picks the new token up.
                                                                outcome = NotesSync.runWithRenewal(
                                                                    context, session, strings
                                                                ) { p ->
                                                                    notesSyncStage = p.stage
                                                                    notesSyncDone = p.done
                                                                    notesSyncTotal = p.total
                                                                }.first
                                                            }
                                                        } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
                                                            DebugLog.event("sync", "settings timeout (90s)")
                                                        } catch (e: kotlinx.coroutines.CancellationException) {
                                                            cancelled = true
                                                            DebugLog.event("sync", "settings cancelled: ${e.message}")
                                                        } catch (e: Throwable) {
                                                            val frame = e.stackTrace.firstOrNull()?.toString() ?: ""
                                                            DebugLog.event("sync", "settings error ${e.javaClass.name}: ${e.message} @ $frame")
                                                        } finally {
                                                            notesSyncBusy = false
                                                        }
                                                        // Auto-upload a private sanitized
                                                        // log after this manual sync, if
                                                        // the user opted in; silent on failure.
                                                        if (settingsManager.autoUploadLogs) {
                                                            DebugLog.event("auto-upload", "trigger enabled=true")
                                                            viewModel.viewModelScope.launch(Dispatchers.IO) {
                                                                val link = runCatching { DebugLog.autoUpload(context) }.getOrNull()
                                                                if (!link.isNullOrBlank()) settingsManager.lastAutoLogLink = link
                                                            }
                                                        }
                                                        val res = outcome
                                                        val kind = when {
                                                            cancelled -> "ok"
                                                            res == null -> "timeout"
                                                            res.ok -> "ok"
                                                            res.authExpired -> "auth"
                                                            res.httpCode == 403 -> "forbidden"
                                                            else -> "error"
                                                        }
                                                        notesSyncMsg = when (kind) {
                                                            "timeout" -> strings.notesSyncTimeout
                                                            "ok" -> res?.message ?: ""
                                                            "auth" -> {
                                                                // Keep the identity row: the token is
                                                                // rejected, but the account is still known.
                                                                // Re-signing in overwrites the token.
                                                                strings.notesSyncAuthExpired
                                                            }
                                                            "forbidden" -> strings.notesSyncForbidden
                                                            else -> res?.message ?: ""
                                                        }
                                                        // The dialog used to surface nothing but a
                                                        // sentence the user had to photograph: the log
                                                        // now records which outcome produced it.
                                                        DebugLog.event(
                                                            "sync",
                                                            "settings dialog=$kind" +
                                                                (if (res != null) " code=${res.httpCode}" else "") +
                                                                " ms=${System.currentTimeMillis() - syncStartedMs}"
                                                        )
                                                        if (kind != "ok") {
                                                            DebugLog.dialog("notes.sync-$kind")
                                                            // Whatever the dialog is showing right
                                                            // now, copied into the log: a screenshot
                                                            // of the phone is no longer needed.
                                                            val sess = GitHubAuth.notesSession(context)
                                                            DebugLog.event(
                                                                "sync",
                                                                "dialog content screen=" +
                                                                    (if (notesSyncMode == "token")
                                                                        "token" else "github") +
                                                                    " account=" + (sess?.login ?: "signed-out") +
                                                                    " method=" + (
                                                                        if (sess?.method == GitHubAuth.METHOD_TOKEN)
                                                                            "token" else "oauth"
                                                                        ) +
                                                                    " refresh=" + (sess?.refreshToken != null) +
                                                                    " tokenLen=" + (sess?.token?.length ?: 0) +
                                                                    " relay=" + themeState.ghProxyEnabled +
                                                                    " busy=" + notesSyncBusy +
                                                                    " msg=" + (notesSyncMsg ?: "null")
                                                                        .replace("\n", " / ")
                                                            )
                                                        }
                                                    }
                                                }
                                            ) {
                                                Text(
                                                    if (notesSyncBusy) strings.processing else strings.notesSyncNow,
                                                    fontSize = 12.sp
                                                )
                                            }
                                            TextButton(
                                                enabled = !notesSyncBusy,
                                                onClick = {
                                                    GitHubAuth.logoutNotes(context)
                                                    notesSyncMsg = null
                                                }
                                            ) { Text(strings.feedbackGithubLogout, fontSize = 12.sp) }
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }
            // Gmail inbox feed: the relay holds the pre-seeded token; this switch
            // only toggles the local feed row, no interactive auth on-device.
            item {
                SettingsSectionCard(title = strings.gmailSection, cardBg = cardBg, textColor = textColor) {
                    SettingsRow(
                        title = strings.gmailEnabled,
                        subtitle = strings.gmailDesc,
                        textColor = textColor,
                        subtextColor = subtextColor
                    ) {
                        Switch(
                            checked = gmailEnabled,
                            onCheckedChange = { enable ->
                                gmailBusy = true
                                gmailMsg = null
                                scope.launch {
                                    runCatching { viewModel.setGmailEnabled(enable) }
                                    gmailEnabled = enable
                                    gmailBusy = false
                                }
                            },
                            modifier = Modifier.testTag("switch_gmail")
                        )
                    }
                    HorizontalDivider(color = subtextColor.copy(alpha = 0.2f))
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(
                                enabled = !gmailBusy && gmailEnabled,
                                onClick = {
                                    gmailBusy = true
                                    gmailMsg = null
                                    scope.launch {
                                        viewModel.refreshAllFeeds()
                                        gmailBusy = false
                                        gmailMsg = strings.gmailSynced
                                    }
                                }
                            ) { Text(strings.gmailSyncNow, fontSize = 12.sp) }
                        }
                        gmailMsg?.let {
                            Text(it, fontSize = 11.sp, color = subtextColor)
                        }
                    }
                }
            }
            // Tools section: the entries that used to crowd the home three-dot
            // menu live here now. Tapping one leaves Settings and the list
            // screen opens the matching sheet (the request travels through the
            // view model because those sheets are owned by the list screen).
            item {
                SettingsSectionCard(title = strings.toolsSection, cardBg = cardBg, textColor = textColor) {
                    val quickNotePermLauncher = rememberLauncherForActivityResult(
                        ActivityResultContracts.RequestPermission()
                    ) { granted ->
                        if (granted) {
                            themeState.quickNoteEnabled = true
                            settingsManager.quickNoteEnabled = true
                            QuickNoteManager.sync(context, true)
                            Toast.makeText(context, strings.quickNoteOnToast, Toast.LENGTH_SHORT).show()
                        } else {
                            themeState.quickNoteEnabled = false
                            settingsManager.quickNoteEnabled = false
                            Toast.makeText(context, strings.quickNotePermDenied, Toast.LENGTH_SHORT).show()
                        }
                    }

                    // Daily note is an opt-in switch now. The setting already
                    // existed but nothing read it, so the dated-note command
                    // showed up for everyone. Off by default, and the palette
                    // entry disappears with it instead of merely doing nothing.
                    SettingsRow(
                        title = strings.dailyNote,
                        subtitle = strings.dailyNoteDesc,
                        textColor = textColor,
                        subtextColor = subtextColor
                    ) {
                        Switch(
                            checked = themeState.dailyNoteEnabled,
                            onCheckedChange = { enable ->
                                DebugLog.action("settings.daily-note")
                                themeState.dailyNoteEnabled = enable
                                settingsManager.dailyNoteEnabled = enable
                            },
                            modifier = Modifier.testTag("switch_daily_note")
                        )
                    }
                    HorizontalDivider(color = subtextColor.copy(alpha = 0.2f))
                    // Voice to text: opt-in. Off means a recording is saved as
                    // audio only, with no recogniser work behind it.
                    SettingsRow(
                        title = strings.voiceTranscribe,
                        subtitle = strings.voiceTranscribeDesc,
                        textColor = textColor,
                        subtextColor = subtextColor
                    ) {
                        Switch(
                            checked = themeState.voiceTranscribeEnabled,
                            onCheckedChange = { enable ->
                                DebugLog.action("settings.voice-transcribe")
                                themeState.voiceTranscribeEnabled = enable
                                settingsManager.voiceTranscribeEnabled = enable
                            },
                            modifier = Modifier.testTag("switch_voice_transcribe")
                        )
                    }
                    HorizontalDivider(color = subtextColor.copy(alpha = 0.2f))
                    // Quick note: a persistent notification you can jot into from
                    // anywhere, through remote input. Off by default.
                    SettingsRow(
                        title = strings.quickNote,
                        subtitle = strings.quickNoteDesc,
                        textColor = textColor,
                        subtextColor = subtextColor
                    ) {
                        Switch(
                            checked = themeState.quickNoteEnabled,
                            onCheckedChange = {
                                val enable = it
                                if (enable && Build.VERSION.SDK_INT >= 33 &&
                                    ContextCompat.checkSelfPermission(
                                        context, Manifest.permission.POST_NOTIFICATIONS
                                    ) != PackageManager.PERMISSION_GRANTED
                                ) {
                                    quickNotePermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    return@Switch
                                }
                                DebugLog.action("settings.quick-note")
                                themeState.quickNoteEnabled = enable
                                settingsManager.quickNoteEnabled = enable
                                QuickNoteManager.sync(context, enable)
                                Toast.makeText(
                                    context,
                                    if (enable) strings.quickNoteOnToast else strings.quickNoteOffToast,
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            modifier = Modifier.testTag("switch_quick_note")
                        )
                    }
                    HorizontalDivider(color = subtextColor.copy(alpha = 0.2f))
                    // Improvement program: opt-in, off by default. One
                    // anonymous summary a day (version, model, note count,
                    // which switches are on); never any note content.
                    SettingsRow(
                        title = strings.usageStats,
                        subtitle = strings.usageStatsDesc,
                        textColor = textColor,
                        subtextColor = subtextColor
                    ) {
                        Switch(
                            checked = themeState.usageStatsEnabled,
                            onCheckedChange = { enable ->
                                DebugLog.action("settings.usage-stats")
                                themeState.usageStatsEnabled = enable
                                settingsManager.usageStatsEnabled = enable
                                if (enable) {
                                    UsageStats.onLaunch(context)
                                } else {
                                    UsageStats.clear(context)
                                }
                                Toast.makeText(
                                    context,
                                    if (enable) strings.usageStatsOnToast else strings.usageStatsOffToast,
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            modifier = Modifier.testTag("switch_usage_stats")
                        )
                    }
                    HorizontalDivider(color = subtextColor.copy(alpha = 0.2f))
                    // Transparency for the improvement program: the user can
                    // read every field before choosing to keep it on.
                    SettingsRow(
                        title = strings.usageStatsView,
                        subtitle = strings.usageStatsViewDesc,
                        textColor = textColor,
                        subtextColor = subtextColor,
                        onClick = {
                            DebugLog.action("settings.usage-stats-view")
                            // Its own page now: a dialog could not hold the
                            // field list without scrolling inside a scrim.
                            onNavigate("tool/usage")
                        }
                    ) {
                        Icon(
                            Icons.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = subtextColor
                        )
                    }
                    HorizontalDivider(color = subtextColor.copy(alpha = 0.2f))
                    SettingsRow(
                        title = strings.tasks,
                        subtitle = strings.tasksDesc,
                        textColor = textColor,
                        subtextColor = subtextColor,
                        onClick = {
                            DebugLog.action("settings.tasks")
                            onNavigate("tool/tasks")
                        }
                    ) {
                        Icon(
                            Icons.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = subtextColor
                        )
                    }
                    HorizontalDivider(color = subtextColor.copy(alpha = 0.2f))
                    HorizontalDivider(color = subtextColor.copy(alpha = 0.2f))
                    SettingsRow(
                        title = strings.stats,
                        subtitle = strings.statsDesc,
                        textColor = textColor,
                        subtextColor = subtextColor,
                        onClick = {
                            DebugLog.action("settings.stats")
                            onNavigate("tool/stats")
                        }
                    ) {
                        Icon(
                            Icons.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = subtextColor
                        )
                    }
                    HorizontalDivider(color = subtextColor.copy(alpha = 0.2f))
                    SettingsRow(
                        title = strings.addRssFeed,
                        subtitle = strings.addFeedDesc,
                        textColor = textColor,
                        subtextColor = subtextColor,
                        onClick = {
                            DebugLog.action("settings.add-feed")
                            // Stays in Settings: cancel on that page just goes
                            // back here instead of dumping the user on the home
                            // list.
                            onNavigate("tool/addFeed")
                        }
                    ) {
                        Icon(
                            Icons.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = subtextColor
                        )
                    }
                    HorizontalDivider(color = subtextColor.copy(alpha = 0.2f))
                    SettingsRow(
                        title = strings.refreshFeeds,
                        subtitle = strings.refreshFeedsDesc,
                        textColor = textColor,
                        subtextColor = subtextColor,
                        onClick = {
                            DebugLog.action("settings.refresh-feeds")
                            onNavigate("tool/refreshFeeds")
                        }
                    ) {
                        Icon(
                            Icons.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = subtextColor
                        )
                    }
                    HorizontalDivider(color = subtextColor.copy(alpha = 0.2f))
                    // Subscribed feeds: visible list, each removable. The header
                    // and rows share the same 16dp gutter as every other row, and
                    // the last row skips its divider so the group does not end on
                    // a stray line.
                    Text(
                        strings.feedsTitle,
                        style = MaterialTheme.typography.labelLarge,
                        color = primary,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 2.dp)
                    )
                    if (feeds.isEmpty()) {
                        Text(
                            strings.feedsEmpty,
                            color = subtextColor,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    } else {
                        feeds.forEachIndexed { index, feed ->
                            SettingsRow(
                                title = feed.title,
                                subtitle = if (ShiyeFeed.matches(feed.url) || WylFeed.matches(feed.url)) "" else feed.url,
                                textColor = textColor,
                                subtextColor = subtextColor,
                                onClick = {}
                            ) {
                                TextButton(onClick = {
                                    scope.launch {
                                        viewModel.deleteFeed(feed)
                                        Toast.makeText(
                                            context,
                                            strings.feedDeleted,
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }) {
                                    Text(strings.importDelete, color = Color.Red)
                                }
                            }
                            if (index != feeds.lastIndex) {
                                HorizontalDivider(color = subtextColor.copy(alpha = 0.2f))
                            }
                        }
                    }
                }
            }
            // Note-page menu switches: every optional action of the editor ⋮
            // menu is listed here and off by default, so a fresh install sees
            // only search / mode / undo / redo / reminder / pin.
            item {
                SettingsSectionCard(title = strings.editorMenuSection, cardBg = cardBg, textColor = textColor) {
                    Text(
                        strings.editorMenuHint,
                        color = subtextColor,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                    HorizontalDivider(color = subtextColor.copy(alpha = 0.2f))
                    SettingsRow(
                        title = strings.saveAsPdf,
                        subtitle = "",
                        textColor = textColor,
                        subtextColor = subtextColor
                    ) {
                        Switch(
                            checked = themeState.editorTools[EditorTools.PDF] == true,
                            onCheckedChange = { enable ->
                                DebugLog.action("settings.editor-tool.pdf")
                                themeState.editorTools[EditorTools.PDF] = enable
                                settingsManager.setEditorToolEnabled(EditorTools.PDF, enable)
                            },
                            modifier = Modifier.testTag("switch_tool_pdf")
                        )
                    }
                    HorizontalDivider(color = subtextColor.copy(alpha = 0.2f))
                    SettingsRow(
                        title = strings.versionHistory,
                        subtitle = "",
                        textColor = textColor,
                        subtextColor = subtextColor
                    ) {
                        Switch(
                            checked = themeState.editorTools[EditorTools.HISTORY] == true,
                            onCheckedChange = { enable ->
                                DebugLog.action("settings.editor-tool.history")
                                themeState.editorTools[EditorTools.HISTORY] = enable
                                settingsManager.setEditorToolEnabled(EditorTools.HISTORY, enable)
                            },
                            modifier = Modifier.testTag("switch_tool_history")
                        )
                    }
                    HorizontalDivider(color = subtextColor.copy(alpha = 0.2f))
                    SettingsRow(
                        title = strings.relatedNotes,
                        subtitle = "",
                        textColor = textColor,
                        subtextColor = subtextColor
                    ) {
                        Switch(
                            checked = themeState.editorTools[EditorTools.RELATED] == true,
                            onCheckedChange = { enable ->
                                DebugLog.action("settings.editor-tool.related")
                                themeState.editorTools[EditorTools.RELATED] = enable
                                settingsManager.setEditorToolEnabled(EditorTools.RELATED, enable)
                            },
                            modifier = Modifier.testTag("switch_tool_related")
                        )
                    }
                    HorizontalDivider(color = subtextColor.copy(alpha = 0.2f))
                    SettingsRow(
                        title = strings.outline,
                        subtitle = "",
                        textColor = textColor,
                        subtextColor = subtextColor
                    ) {
                        Switch(
                            checked = themeState.editorTools[EditorTools.OUTLINE] == true,
                            onCheckedChange = { enable ->
                                DebugLog.action("settings.editor-tool.outline")
                                themeState.editorTools[EditorTools.OUTLINE] = enable
                                settingsManager.setEditorToolEnabled(EditorTools.OUTLINE, enable)
                            },
                            modifier = Modifier.testTag("switch_tool_outline")
                        )
                    }
                    HorizontalDivider(color = subtextColor.copy(alpha = 0.2f))
                    SettingsRow(
                        title = strings.editTags,
                        subtitle = "",
                        textColor = textColor,
                        subtextColor = subtextColor
                    ) {
                        Switch(
                            checked = themeState.editorTools[EditorTools.TAGS] == true,
                            onCheckedChange = { enable ->
                                DebugLog.action("settings.editor-tool.tags")
                                themeState.editorTools[EditorTools.TAGS] = enable
                                settingsManager.setEditorToolEnabled(EditorTools.TAGS, enable)
                            },
                            modifier = Modifier.testTag("switch_tool_tags")
                        )
                    }
                    HorizontalDivider(color = subtextColor.copy(alpha = 0.2f))
                    SettingsRow(
                        title = strings.readNote,
                        subtitle = "",
                        textColor = textColor,
                        subtextColor = subtextColor
                    ) {
                        Switch(
                            checked = themeState.editorTools[EditorTools.READ_ALOUD] == true,
                            onCheckedChange = { enable ->
                                DebugLog.action("settings.editor-tool.read_aloud")
                                themeState.editorTools[EditorTools.READ_ALOUD] = enable
                                settingsManager.setEditorToolEnabled(EditorTools.READ_ALOUD, enable)
                            },
                            modifier = Modifier.testTag("switch_tool_read_aloud")
                        )
                    }
                    HorizontalDivider(color = subtextColor.copy(alpha = 0.2f))
                    SettingsRow(
                        title = strings.backlinks,
                        subtitle = "",
                        textColor = textColor,
                        subtextColor = subtextColor
                    ) {
                        Switch(
                            checked = themeState.editorTools[EditorTools.BACKLINKS] == true,
                            onCheckedChange = { enable ->
                                DebugLog.action("settings.editor-tool.backlinks")
                                themeState.editorTools[EditorTools.BACKLINKS] = enable
                                settingsManager.setEditorToolEnabled(EditorTools.BACKLINKS, enable)
                            },
                            modifier = Modifier.testTag("switch_tool_backlinks")
                        )
                    }
                    HorizontalDivider(color = subtextColor.copy(alpha = 0.2f))
                    SettingsRow(
                        title = strings.exportNote,
                        subtitle = "",
                        textColor = textColor,
                        subtextColor = subtextColor
                    ) {
                        Switch(
                            checked = themeState.editorTools[EditorTools.EXPORT] == true,
                            onCheckedChange = { enable ->
                                DebugLog.action("settings.editor-tool.export")
                                themeState.editorTools[EditorTools.EXPORT] = enable
                                settingsManager.setEditorToolEnabled(EditorTools.EXPORT, enable)
                            },
                            modifier = Modifier.testTag("switch_tool_export")
                        )
                    }
                }
            }

            // Appearance section
            item {
                SettingsSectionCard(title = strings.appearance, cardBg = cardBg, textColor = textColor) {
                    // Dark mode toggle
                    SettingsRow(
                        title = strings.darkMode,
                        subtitle = strings.darkModeDesc,
                        textColor = textColor,
                        subtextColor = subtextColor
                    ) {
                        Switch(
                            checked = themeState.darkMode,
                            onCheckedChange = {
                                DebugLog.action("settings.dark-mode")
                                themeState.darkMode = it
                                settingsManager.darkMode = it
                            }
                        )
                    }
                    HorizontalDivider(color = subtextColor.copy(alpha = 0.2f))
                    // Font size
                    SettingsRow(
                        title = strings.fontSize,
                        subtitle = strings.fontSizeDesc,
                        textColor = textColor,
                        subtextColor = subtextColor
                    ) {
                        var expanded by remember { mutableStateOf(false) }
                        val fontOptions = listOf(
                            strings.fontSmall to 0.85f,
                            strings.fontMedium to 1.0f,
                            strings.fontLarge to 1.25f,
                            strings.fontXl to 1.5f
                        )
                        val currentLabel = fontOptions.firstOrNull { it.second == themeState.fontSize }?.first ?: strings.fontMedium
                        Box {
                            TextButton(onClick = { expanded = true }) {
                                Text(currentLabel, color = primary)
                            }
                            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                                fontOptions.forEach { (label, value) ->
                                    DropdownMenuItem(
                                        text = { Text(label) },
                                        onClick = {
                                            themeState.fontSize = value
                                            settingsManager.fontSize = value
                                            expanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = subtextColor.copy(alpha = 0.2f))
                    // Theme color
                    SettingsRow(
                        title = strings.themeColor,
                        subtitle = strings.themeColorDesc,
                        textColor = textColor,
                        subtextColor = subtextColor
                    ) {
                        var expanded by remember { mutableStateOf(false) }
                        Box {
                            TextButton(onClick = { expanded = true }) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(18.dp)
                                            .background(primary, CircleShape)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(colorLabel(strings, themeState.themeColor), color = primary)
                                }
                            }
                            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                                ThemeColorOptions.forEach { option ->
                                    DropdownMenuItem(
                                        text = { Text(colorLabel(strings, option.key)) },
                                        leadingIcon = {
                                            Box(
                                                modifier = Modifier
                                                    .size(18.dp)
                                                    .background(option.primary, CircleShape)
                                            )
                                        },
                                        trailingIcon = {
                                            if (themeState.themeColor == option.key) {
                                                Icon(
                                                    Icons.Default.Check,
                                                    contentDescription = null,
                                                    tint = option.primary
                                                )
                                            }
                                        },
                                        onClick = {
                                            themeState.themeColor = option.key
                                            settingsManager.themeColor = option.key
                                            expanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = subtextColor.copy(alpha = 0.2f))
                    // Language
                    SettingsRow(
                        title = strings.language,
                        subtitle = strings.languageDesc,
                        textColor = textColor,
                        subtextColor = subtextColor
                    ) {
                        var expanded by remember { mutableStateOf(false) }
                        val langOptions = listOf(
                            strings.languageSystem to "system",
                            strings.languageChinese to "zh",
                            strings.languageEnglish to "en"
                        )
                        val currentLabel = when (themeState.language) {
                            "zh" -> strings.languageChinese
                            "en" -> strings.languageEnglish
                            else -> strings.languageSystem
                        }
                        Box {
                            TextButton(onClick = { expanded = true }) {
                                Text(currentLabel, color = primary)
                            }
                            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                                langOptions.forEach { (label, value) ->
                                    DropdownMenuItem(
                                        text = { Text(label) },
                                        onClick = {
                                            themeState.language = value
                                            settingsManager.language = value
                                            expanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = subtextColor.copy(alpha = 0.2f))
                    // Note sorting
                    SettingsRow(
                        title = strings.noteSorting,
                        subtitle = strings.noteSortingDesc,
                        textColor = textColor,
                        subtextColor = subtextColor
                    ) {
                        var expanded by remember { mutableStateOf(false) }
                        val currentLabel = if (themeState.sortOrder == "updated") {
                            strings.sortByModified
                        } else {
                            strings.sortByCreated
                        }
                        Box {
                            TextButton(onClick = { expanded = true }) {
                                Text(currentLabel, color = primary)
                            }
                            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                                DropdownMenuItem(
                                    text = { Text(strings.sortByCreated) },
                                    onClick = {
                                        themeState.sortOrder = "created"
                                        settingsManager.sortOrder = "created"
                                        expanded = false
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(strings.sortByModified) },
                                    onClick = {
                                        themeState.sortOrder = "updated"
                                        settingsManager.sortOrder = "updated"
                                        expanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Data section
            item {
                SettingsSectionCard(title = strings.data, cardBg = cardBg, textColor = textColor) {
                    // Backup: encrypt all notes into a .yournote file.
                    SettingsRow(
                        title = strings.backupNotes,
                        subtitle = strings.backupNotesDesc,
                        textColor = textColor,
                        subtextColor = subtextColor,
                        onClick = {
                            val dateFormat = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault())
                            val fileName = "yournote_${dateFormat.format(Date())}.yournote"
                            exportLauncher.launch(fileName)
                        }
                    ) {
                        Icon(
                            Icons.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = subtextColor
                        )
                    }
                    HorizontalDivider(color = subtextColor.copy(alpha = 0.2f))
                    // Restore: pick a .yournote backup file and decrypt it back.
                    SettingsRow(
                        title = strings.restoreNotes,
                        subtitle = strings.restoreNotesDesc,
                        textColor = textColor,
                        subtextColor = subtextColor,
                        onClick = {
                            DebugLog.action("settings.restore")
                            importLauncher.launch("*/*")
                        }
                    ) {
                        Icon(
                            Icons.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = subtextColor
                        )
                    }
                    HorizontalDivider(color = subtextColor.copy(alpha = 0.2f))
                    // Import content library: user picks a curated source
                    // (life guide, other GitHub repos, articles) to import
                    // as a note. Nothing is imported automatically.
                    SettingsRow(
                        title = strings.importContent,
                        subtitle = strings.importContentDesc,
                        textColor = textColor,
                        subtextColor = subtextColor,
                        onClick = {
                            importMsg = null
                            importMsgIsError = false
                            // A confirmed-but-abandoned delete dialog would sit
                            // on top of the import dialog and swallow taps.
                            confirmDeleteImportId = null
                            deletingImport = false
                            importSources = ImportSources.load(context)
                            importRecords = ImportSources.getImportRecords(context)
                            // A previous run may have been cancelled mid-import;
                            // never leave a stuck spinner or bar behind.
                            importingSourceId = null
                            importProgressLabel = null
                            importProgressValue = 0f
                            importDialogOpenedAt = System.currentTimeMillis()
                            showImportDialog = true
                        }
                    ) {
                        Icon(
                            Icons.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = subtextColor
                        )
                    }
                    HorizontalDivider(color = subtextColor.copy(alpha = 0.2f))
                    SettingsRow(
                        title = strings.autoImportGuide,
                        subtitle = strings.autoImportGuideDesc,
                        textColor = textColor,
                        subtextColor = subtextColor
                    ) {
                        Switch(
                            checked = autoImportGuide,
                            onCheckedChange = { on ->
                                DebugLog.action("settings.auto-import-guide")
                                autoImportGuide = on
                                ImportSources.setAutoImportEnabled(context, on)
                                // Turning it back on while the guide is missing
                                // should deliver it now, not at some later launch.
                                if (on) {
                                    val src = ImportSources.load(context)
                                        .firstOrNull { it.id == "guide-full" }
                                    val en = ImportSources.isEnglishUi(
                                        SettingsManager(context).language
                                    )
                                    val key = if (en) src?.id + "-en" else src?.id
                                    if (src != null && !ImportSources.hasImportedOnce(context, key ?: src.id)) {
                                        importingSourceId = src.id
                                        importProgressLabel = strings.importProgressFetch
                                        importProgressValue = 0f
                                        scope.launch {
                                            val result = runCatching {
                                                ImportSources.importMultiChapters(
                                                    src, context, force = false, en = en,
                                                    onProgress = postProgress
                                                )
                                            }.getOrNull()
                                            importingSourceId = null
                                            importProgressLabel = null
                                            importProgressValue = 0f
                                            importRecords = ImportSources.getImportRecords(context)
                                            val msg = if (result is ImportSources.ImportResult.Ok) {
                                                strings.importDone
                                            } else {
                                                strings.importSourceFailed
                                            }
                                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                }
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = primary,
                                uncheckedThumbColor = subtextColor,
                                uncheckedTrackColor = subtextColor.copy(alpha = 0.2f)
                            )
                        )
                    }
                    HorizontalDivider(color = subtextColor.copy(alpha = 0.2f))
                    SettingsRow(
                        title = strings.clearAllNotes,
                        subtitle = strings.clearAllNotesDesc,
                        textColor = Color.Red,
                        subtextColor = subtextColor
                    ) {
                        TextButton(onClick = {
                            DebugLog.action("settings.clear-all")
                            showClearDialog = true
                        }) {
                            Text(strings.clear, color = Color.Red)
                        }
                    }
                }
            }

            // Security section: biometric app lock + E2EE
            item {
                SettingsSectionCard(title = strings.security, cardBg = cardBg, textColor = textColor) {
                    AppLockSettingRow(
                        themeState = themeState,
                        settingsManager = settingsManager,
                        textColor = textColor,
                        subtextColor = subtextColor,
                        primary = primary
                    )
                    E2eeSettingRow(
                        themeState = themeState,
                        viewModel = viewModel,
                        textColor = textColor,
                        subtextColor = subtextColor,
                        primary = primary
                    )
                }
            }

            // Debug section: record editor actions into a log file, optionally
            // upload it to Cloudflare R2 (through a Worker proxy).
            item {
                SettingsSectionCard(title = strings.debugSection, cardBg = cardBg, textColor = textColor) {
                    SettingsRow(
                        title = strings.debugMode,
                        subtitle = strings.debugModeDesc,
                        textColor = textColor,
                        subtextColor = subtextColor
                    ) {
                        Switch(
                            checked = themeState.debugMode,
                            onCheckedChange = {
                                DebugLog.action("settings.debug-mode")
                                themeState.debugMode = it
                                settingsManager.debugMode = it
                                if (it) {
                                    DebugLog.start(context)
                                    Toast.makeText(context, strings.debugOnToast, Toast.LENGTH_SHORT).show()
                                } else {
                                    DebugLog.stop()
                                    val n = DebugLog.lastSavedName
                                    Toast.makeText(
                                        context,
                                        strings.debugOffToast(n ?: strings.noLog),
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            }
                        )
                    }
                    // In-app browser for the private auto-uploaded logs. The list
                    // and entries are fetched with the existing notes session, so
                    // no private GitHub web link has to be opened in an external browser.
                    var autoLogs by remember { mutableStateOf<List<GitHubNotes.AutoLogEntry>>(emptyList()) }
                    var autoLogsLoading by remember { mutableStateOf(false) }
                    var autoLogListVisible by remember { mutableStateOf(false) }
                    var autoLogViewerVisible by remember { mutableStateOf(false) }
                    var autoLogContent by remember { mutableStateOf<String?>(null) }
                    var autoLogFileName by remember { mutableStateOf<String?>(null) }
                    var autoLogNotice by remember { mutableStateOf<String?>(null) }
                    val autoLogScope = rememberCoroutineScope()
                    suspend fun loadAutoLogs() {
                        val sess = GitHubAuth.notesSession(context)
                        if (sess == null) {
                            autoLogNotice = strings.autoLogLoadFailed
                            autoLogs = emptyList()
                            autoLogListVisible = true
                            return
                        }
                        autoLogsLoading = true
                        val install = InstallId.get(context)
                        val list = withContext(Dispatchers.IO) {
                            runCatching {
                                GitHubNotes.listAutoLogs(sess.token, sess.login, install)
                            }.getOrDefault(emptyList())
                        }
                        autoLogsLoading = false
                        autoLogs = list.sortedByDescending { it.name }
                        autoLogNotice = if (autoLogs.isEmpty()) strings.autoLogEmpty else null
                        autoLogListVisible = true
                    }
                    fun openAutoLog(entry: GitHubNotes.AutoLogEntry) {
                        val sess = GitHubAuth.notesSession(context) ?: return
                        autoLogScope.launch {
                            val content = withContext(Dispatchers.IO) {
                                GitHubNotes.readRemoteFile(sess.token, sess.login, entry.path).second
                            }
                            if (content != null) {
                                autoLogContent = content
                                autoLogFileName = entry.name
                                autoLogViewerVisible = true
                            } else {
                                Toast.makeText(context, strings.autoLogLoadFailed, Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                    HorizontalDivider(color = subtextColor.copy(alpha = 0.2f))
                    SettingsRow(
                        title = strings.autoUploadLogs,
                        subtitle = strings.autoUploadLogsDesc,
                        textColor = textColor,
                        subtextColor = subtextColor
                    ) {
                        Switch(
                            checked = themeState.autoUploadLogs,
                            onCheckedChange = {
                                DebugLog.action("settings.auto-upload-logs")
                                DebugLog.event("auto-upload", "switch on=$it")
                                themeState.autoUploadLogs = it
                                settingsManager.autoUploadLogs = it
                            }
                        )
                    }
                    HorizontalDivider(color = subtextColor.copy(alpha = 0.2f))
                    SettingsRow(
                        title = strings.autoUploadLastLink,
                        subtitle = strings.autoUploadLogsDesc,
                        textColor = textColor,
                        subtextColor = subtextColor
                    ) {
                        TextButton(
                            enabled = !autoLogsLoading,
                            onClick = {
                                DebugLog.action("settings.auto-log-view")
                                autoLogScope.launch { loadAutoLogs() }
                            }
                        ) {
                            Text(
                                if (autoLogsLoading) strings.processing else strings.viewLog,
                                color = primary
                            )
                        }
                    }
                    HorizontalDivider(color = subtextColor.copy(alpha = 0.2f))
                    var uploading by remember { mutableStateOf(false) }
                    var showUploadConfirm by remember { mutableStateOf(false) }
                    var uploadResultLink by remember { mutableStateOf<String?>(null) }
                    var uploadResultPath by remember { mutableStateOf<String?>(null) }
                    var lastLogInfo by remember { mutableStateOf<String?>(null) }
                    var showLogViewer by remember { mutableStateOf(false) }
                    var lastLogLinkState by remember { mutableStateOf(settingsManager.lastLogLink) }
                    // Feedback state (uploaded to R2; the link stays visible).
                    var showFeedbackDialog by remember { mutableStateOf(false) }
                    var feedbackText by remember { mutableStateOf("") }
                    var feedbackBusy by remember { mutableStateOf(false) }
                    // Public board opt-in: off by default, so a feedback stays
                    // developer-only unless the user explicitly shares it.
                    var feedbackPublic by remember { mutableStateOf(false) }
                    var lastFeedbackLinkState by remember { mutableStateOf(settingsManager.lastFeedbackLink) }
                    // Optional GitHub identity for feedback. Off by default;
                    // the report still submits anonymously if left alone.
                    var feedbackGithub by remember { mutableStateOf(GitHubAuth.login(context)) }
                    var feedbackGithubCode by remember { mutableStateOf<String?>(null) }
                    var feedbackGithubBusy by remember { mutableStateOf(false) }
                    // Storage permission for saving logs on Android 9 (API 28)
                    // and below; Android 10+ writes via MediaStore without it.
                    val storagePermLauncher = rememberLauncherForActivityResult(
                        ActivityResultContracts.RequestPermission()
                    ) { /* granted -> the next save writes to public Downloads */ }
                    fun needStoragePerm(): Boolean =
                        Build.VERSION.SDK_INT <= 28 &&
                        androidx.core.content.ContextCompat.checkSelfPermission(
                            context, android.Manifest.permission.WRITE_EXTERNAL_STORAGE
                        ) != android.content.pm.PackageManager.PERMISSION_GRANTED
                    // Auto-refresh the shown log file name while debug logging
                    // writes it in the background.
                    LaunchedEffect(Unit) {
                        while (true) {
                            lastLogInfo = lastLogInfo ?: DebugLog.lastSavedName
                            kotlinx.coroutines.delay(3000)
                        }
                    }
                    val scope = rememberCoroutineScope()
                    if (autoLogListVisible) {
                        AlertDialog(
                            onDismissRequest = { autoLogListVisible = false },
                            title = { Text(strings.autoUploadLastLink) },
                            text = {
                                Column(
                                    modifier = Modifier
                                        .heightIn(max = 420.dp)
                                        .verticalScroll(rememberScrollState())
                                ) {
                                    if (autoLogsLoading) {
                                        Text(
                                            strings.processing,
                                            color = subtextColor,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    } else if (autoLogs.isEmpty()) {
                                        Text(
                                            autoLogNotice ?: strings.noUploadYet,
                                            color = subtextColor,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    } else {
                                        autoLogs.forEach { entry ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable { openAutoLog(entry) }
                                                    .padding(vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    entry.name,
                                                    color = textColor,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Icon(
                                                    Icons.Filled.KeyboardArrowRight,
                                                    contentDescription = null,
                                                    tint = subtextColor
                                                )
                                            }
                                            HorizontalDivider(color = subtextColor.copy(alpha = 0.2f))
                                        }
                                    }
                                }
                            },
                            confirmButton = {
                                TextButton(onClick = { autoLogListVisible = false }) { Text(strings.close) }
                            }
                        )
                    }
                    if (autoLogViewerVisible) {
                        ReadOnlyLogDialog(
                            content = autoLogContent ?: "",
                            fileName = autoLogFileName,
                            onDismiss = { autoLogViewerVisible = false },
                            strings = strings,
                            textColor = textColor,
                            subtextColor = subtextColor,
                            cardBg = cardBg
                        )
                    }
                    // In-app read-only log viewer (note-style, never editable,
                    // never shown in the note list).
                    if (showLogViewer) {
                        ReadOnlyLogDialog(
                            content = DebugLog.textDescending(),
                            fileName = lastLogInfo ?: DebugLog.lastSavedName,
                            onDismiss = { showLogViewer = false },
                            strings = strings,
                            textColor = textColor,
                            subtextColor = subtextColor,
                            cardBg = cardBg
                        )
                    }
                    SettingsRow(
                        title = strings.logLocation,
                        subtitle = strings.logLocationDesc(lastLogInfo ?: DebugLog.lastSavedName ?: strings.logNotGenerated),
                        textColor = textColor,
                        subtextColor = subtextColor
                    ) {
                        TextButton(
                            onClick = {
                            DebugLog.action("settings.log-viewer")
                            showLogViewer = true
                        }
                        ) {
                            Text(strings.viewLog, color = primary)
                        }
                    }
                    HorizontalDivider(color = subtextColor.copy(alpha = 0.2f))
                    // Save log locally (no upload)
                    SettingsRow(
                        title = strings.saveLogLocally,
                        subtitle = strings.saveLogLocallyDesc,
                        textColor = textColor,
                        subtextColor = subtextColor
                    ) {
                        TextButton(
                            enabled = !uploading,
                            onClick = {
                                if (needStoragePerm()) {
                                    storagePermLauncher.launch(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
                                    return@TextButton
                                }
                                scope.launch {
                                    uploading = true
                                    val saved = DebugLog.save(context)
                                    lastLogInfo = saved.name
                                    Toast.makeText(
                                        context,
                                        strings.logSavedTo(saved.displayPath(strings)),
                                        Toast.LENGTH_LONG
                                    ).show()
                                    uploading = false
                                }
                            }
                        ) {
                            Text(strings.saveLog, color = primary)
                        }
                    }
                    HorizontalDivider(color = subtextColor.copy(alpha = 0.2f))
                    // Upload log to server (asks first; shows a copyable link)
                    SettingsRow(
                        title = strings.uploadToServer,
                        subtitle = strings.uploadToServerDesc,
                        textColor = textColor,
                        subtextColor = subtextColor
                    ) {
                        TextButton(
                            enabled = !uploading,
                            onClick = {
                                showUploadConfirm = true
                            }
                        ) {
                            Text(if (uploading) strings.processing else strings.uploadLog, color = primary)
                        }
                    }
                    // Last uploaded log link — always visible, persisted across restarts.
                    UploadLinkRow(
                        title = strings.lastUploadLink,
                        link = lastLogLinkState,
                        emptyText = strings.noUploadYet,
                        hint = strings.tapToCopy,
                        copyText = strings.copyLink,
                        textColor = textColor,
                        subtextColor = subtextColor,
                        primary = primary
                    )
                    HorizontalDivider(color = subtextColor.copy(alpha = 0.2f))
                    // Feedback: collect ratings/ideas/bugs, upload to R2, keep the link.
                    SettingsRow(
                        title = strings.feedback,
                        subtitle = strings.feedbackDesc,
                        textColor = textColor,
                        subtextColor = subtextColor
                    ) {
                        TextButton(
                            enabled = !feedbackBusy,
                            onClick = {
                            DebugLog.action("settings.feedback")
                            showFeedbackDialog = true
                        }
                        ) {
                            Text(if (feedbackBusy) strings.processing else strings.feedbackSubmit, color = primary)
                        }
                    }
                    HorizontalDivider(color = subtextColor.copy(alpha = 0.2f))
                    // Public board: read feedback other users chose to share.
                    SettingsRow(
                        title = strings.board,
                        subtitle = strings.boardDesc,
                        textColor = textColor,
                        subtextColor = subtextColor,
                        onClick = {
                            DebugLog.action("settings.board")
                            onNavigate("board")
                        }
                    ) {
                        Icon(Icons.Filled.KeyboardArrowRight, contentDescription = null, tint = subtextColor)
                    }
                    HorizontalDivider(color = subtextColor.copy(alpha = 0.2f))
                    // Auto update used to run unconditionally at every launch;
                    // this switch is the only way to stop the download.
                    var autoUpdateOn by remember { mutableStateOf(AutoUpdate.isEnabled(context)) }
                    SettingsRow(
                        title = strings.autoUpdate,
                        subtitle = strings.autoUpdateDesc,
                        textColor = textColor,
                        subtextColor = subtextColor
                    ) {
                        Switch(
                            checked = autoUpdateOn,
                            onCheckedChange = { on ->
                                DebugLog.action("settings.auto-update")
                                autoUpdateOn = on
                                AutoUpdate.setEnabled(context, on)
                            },
                            modifier = Modifier.testTag("switch_auto_update")
                        )
                    }
                    usagePreview?.let { body ->
                        DebugLog.dialog("settings.usage-stats")
                        AlertDialog(
                            onDismissRequest = { usagePreview = null },
                            title = { Text(strings.usageStatsView) },
                            text = {
                                Column(
                                    modifier = Modifier
                                        .heightIn(max = 420.dp)
                                        .verticalScroll(rememberScrollState())
                                ) {
                                    if (usageRaw.isNotBlank()) {
                                        Text(
                                            usageRaw,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = subtextColor
                                        )
                                        Spacer(Modifier.height(10.dp))
                                    }
                                    Text(
                                        body,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = textColor
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    Text(
                                        strings.usageStatsRawHint,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = subtextColor
                                    )
                                }
                            },
                            confirmButton = {
                                TextButton(onClick = { usagePreview = null }) {
                                    Text(strings.close)
                                }
                            }
                        )
                    }
                    if (showFeedbackDialog) {
                        DebugLog.dialog("settings.feedback")
                        AlertDialog(
                            onDismissRequest = { showFeedbackDialog = false },
                            title = { Text(strings.feedback) },
                            text = {
                                // The text slot lays out a single child. Several
                                // children placed side by side here overlap instead
                                // of flowing, which put the sign-in button on top of
                                // the input box; the column gives them real space.
                                Column {
                                OutlinedTextField(
                                    value = feedbackText,
                                    onValueChange = { feedbackText = it },
                                    placeholder = { Text(strings.feedbackHint) },
                                    minLines = 4,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height(8.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(strings.feedbackPublic, fontSize = 13.sp)
                                    Spacer(Modifier.weight(1f))
                                    Switch(
                                        checked = feedbackPublic,
                                        onCheckedChange = { feedbackPublic = it },
                                        modifier = Modifier.testTag("switch_feedback_public")
                                    )
                                }
                                Text(
                                    strings.feedbackPublicHint,
                                    fontSize = 11.sp,
                                    color = textColor.copy(alpha = 0.55f)
                                )
                                Spacer(Modifier.height(8.dp))
                                // Optional GitHub identity. Submitting works
                                // exactly as before when this is left alone;
                                // linking just replaces the throwaway installId
                                // with a name that survives a reinstall.
                                val linked = feedbackGithub
                                val code = feedbackGithubCode
                                if (linked != null) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            "@$linked",
                                            fontSize = 12.sp,
                                            color = textColor.copy(alpha = 0.75f)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        TextButton(onClick = {
                                            GitHubAuth.logout(context)
                                            feedbackGithub = null
                                        }) {
                                            Text(strings.feedbackGithubLogout, fontSize = 12.sp)
                                        }
                                    }
                                } else if (feedbackGithubBusy) {
                                    Text(
                                        if (code != null) "${strings.feedbackGithubCode} $code"
                                        else strings.feedbackGithubWaiting,
                                        fontSize = 12.sp,
                                        color = textColor.copy(alpha = 0.8f)
                                    )
                                } else {
                                    TextButton(onClick = {
                                        if (feedbackGithubBusy) return@TextButton
                                        feedbackGithubBusy = true
                                        scope.launch {
                                            val device = withContext(Dispatchers.IO) {
                                                GitHubAuth.requestDeviceCode()
                                            }
                                            if (device == null) {
                                                feedbackGithubBusy = false
                                                Toast.makeText(context, strings.uploadFailed(""), Toast.LENGTH_SHORT).show()
                                                return@launch
                                            }
                                            feedbackGithubCode = device.userCode
                                            GitHubAuth.openVerification(context, device.verifyUrl)
                                            val login = withContext(Dispatchers.IO) {
                                                GitHubAuth.awaitLogin(device)
                                            }
                                            feedbackGithubBusy = false
                                            feedbackGithubCode = null
                                            if (login != null) {
                                                GitHubAuth.save(context, login)
                                                feedbackGithub = login
                                            }
                                        }
                                    }, enabled = !feedbackGithubBusy) {
                                        Text(strings.feedbackGithubLogin, fontSize = 12.sp)
                                    }
                                    Text(
                                        strings.feedbackGithubHint,
                                        fontSize = 11.sp,
                                        color = textColor.copy(alpha = 0.55f)
                                    )
                                }
                                }
                            },
                            confirmButton = {
                                TextButton(onClick = {
                                    if (feedbackText.isBlank()) {
                                        Toast.makeText(context, strings.feedbackEmpty, Toast.LENGTH_SHORT).show()
                                        return@TextButton
                                    }
                                    val body = feedbackText.trim()
                                    feedbackText = ""
                                    showFeedbackDialog = false
                                    feedbackBusy = true
                                    scope.launch {
                                        val netOk = withContext(Dispatchers.IO) {
                                            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
                                            cm?.activeNetwork != null
                                        }
                                        val link: String? = try {
                                            if (netOk) {
                                                withContext(Dispatchers.IO) {
                                                    val fbTs = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
                                                    DebugLog.uploadText(
                                                        body,
                                                        "feedback-${DebugLog.appVersion(context).ifBlank { "unknown" }}-$fbTs.txt",
                                                        "feedback",
                                                        feedbackPublic
                                                    )
                                                }
                                            } else null
                                        } catch (e: Exception) { null }
                                        feedbackBusy = false
                                        if (link != null) {
                                            // Private channel: the link needs the admin token to open,
                                            // so do not surface it in the UI.
                                            val thanks = if (feedbackPublic) strings.feedbackThanks else strings.feedbackThanksPrivate
                                            Toast.makeText(
                                                context,
                                                thanks,
                                                Toast.LENGTH_LONG
                                            ).show()
                                        } else {
                                            Toast.makeText(
                                                context,
                                                strings.uploadFailed(if (netOk) "" else "no network"),
                                                Toast.LENGTH_LONG
                                            ).show()
                                        }
                                    }
                                }) {
                                    Text(strings.feedbackSubmit, color = primary)
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { showFeedbackDialog = false }) {
                                    Text(strings.done, color = textColor)
                                }
                            }
                        )
                    }
                    if (showUploadConfirm) {
                        DebugLog.dialog("settings.log-upload")
                        AlertDialog(
                            onDismissRequest = { showUploadConfirm = false },
                            title = { Text(strings.uploadTitle) },
                            text = {
                                Text(strings.uploadText)
                            },
                            confirmButton = {
                                TextButton(onClick = {
                                    showUploadConfirm = false
                                    if (needStoragePerm()) {
                                        storagePermLauncher.launch(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
                                        return@TextButton
                                    }
                                    uploading = true
                                    scope.launch {
                                        val saved = DebugLog.save(context)
                                        lastLogInfo = saved.name
                                        val netOk = withContext(Dispatchers.IO) {
                                            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
                                            cm?.activeNetwork != null
                                        }
                                        val result: String = try {
                                            if (netOk) {
                                                val r = withContext(Dispatchers.IO) {
                                                    DebugLog.upload(context, saved, strings)
                                                }
                                                strings.uploadedResult(r, saved.displayPath(strings))
                                            } else {
                                                strings.noNetwork(saved.displayPath(strings))
                                            }
                                        } catch (e: Exception) {
                                            strings.uploadFailed(e.message ?: "")
                                        }
                                        // Extract the download link (language-independent),
                                        // persist it so it always stays visible, and
                                        // show a copyable/tappable dialog on success.
                                        val link = Regex("https?://\\S+").find(result)?.value
                                        uploading = false
                                        if (link != null) {
                                            uploadResultLink = link
                                            uploadResultPath = saved.displayPath(strings)
                                            lastLogLinkState = link
                                            settingsManager.lastLogLink = link
                                        } else {
                                            val successPrefix = strings.uploadSuccessLink("").substringBefore("\n")
                                            val finalMsg = if (!result.startsWith(successPrefix)) {
                                                result + strings.uploadFailedHint
                                            } else {
                                                result
                                            }
                                            Toast.makeText(context, finalMsg, Toast.LENGTH_LONG).show()
                                        }
                                    }
                                }) {
                                    Text(strings.allowAndUpload, color = primary)
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = {
                                    showUploadConfirm = false
                                    scope.launch {
                                        uploading = true
                                        val saved = DebugLog.save(context)
                                        lastLogInfo = saved.name
                                        Toast.makeText(
                                            context,
                                            strings.canceledNetwork(saved.displayPath(strings)),
                                            Toast.LENGTH_LONG
                                        ).show()
                                        uploading = false
                                    }
                                }) {
                                    Text(strings.cancelLocalOnly, color = textColor)
                                }
                            }
                        )
                    }
                    // Upload success: show the shareable, copyable download link.
                    val shareLink = uploadResultLink
                    if (shareLink != null) {
                        val clipboard = LocalClipboardManager.current
                        DebugLog.dialog(
                            "settings.upload-result",
                            "path=${uploadResultPath ?: "-"} link=$shareLink" +
                                " share=${shareLink?.substringAfterLast("/") ?: "-"}"
                        )
                        AlertDialog(
                            onDismissRequest = { uploadResultLink = null },
                            title = { Text(strings.uploadSucceededTitle) },
                            text = {
                                Column {
                                    Text(strings.uploadedShareHint(uploadResultPath ?: ""))
                                    Spacer(modifier = Modifier.height(10.dp))
                                    // Tappable link (opens in browser)
                                    Text(
                                        text = shareLink,
                                        color = primary,
                                        textDecoration = TextDecoration.Underline,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.clickable {
                                            runCatching {
                                                val intent = Intent(
                                                    Intent.ACTION_VIEW,
                                                    Uri.parse(shareLink)
                                                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                context.startActivity(intent)
                                            }
                                        }
                                    )
                                }
                            },
                            confirmButton = {
                                TextButton(onClick = {
                                    clipboard.setText(AnnotatedString(shareLink))
                                    Toast.makeText(context, strings.linkCopied, Toast.LENGTH_SHORT).show()
                                }) {
                                    Text(strings.copyLink, color = primary)
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { uploadResultLink = null }) {
                                    Text(strings.done, color = textColor)
                                }
                            }
                        )
                    }
                }
            }

            // About section
            item {
                SettingsSectionCard(title = strings.about, cardBg = cardBg, textColor = textColor) {
                    val about = remember { AppInfo.read(context) }
                    SettingsRow(
                        title = strings.appName,
                        subtitle = strings.version("${about.versionName} (${about.versionCode})"),
                        textColor = textColor,
                        subtextColor = subtextColor,
                        onClick = {
                            DebugLog.action("settings.about")
                            showAboutDialog = true
                        }
                    ) {
                        Icon(
                            Icons.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = subtextColor
                        )
                    }
                    HorizontalDivider(color = subtextColor.copy(alpha = 0.2f))
                    SettingsRow(
                        title = strings.inspiredBy,
                        subtitle = strings.inspiredByDesc,
                        textColor = textColor,
                        subtextColor = subtextColor
                    ) {}
                }
            }
        }

        // About story: tapped from the app name row.
        if (showAboutDialog) {
            val about = remember { AppInfo.read(context) }
            val cm = context.getSystemService(android.content.ClipboardManager::class.java)
            DebugLog.dialog("settings.about-story")
            AlertDialog(
                onDismissRequest = { showAboutDialog = false },
                title = { Text(strings.aboutStoryTitle) },
                text = {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        Text(
                            strings.aboutStory,
                            color = textColor,
                            style = MaterialTheme.typography.bodyMedium,
                            lineHeight = 20.sp
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        HorizontalDivider(color = subtextColor.copy(alpha = 0.2f))
                        Spacer(modifier = Modifier.height(8.dp))
                        // The installed binary, not the app's story: what a
                        // user needs to confirm an overwrite install landed.
                        Text(
                            strings.installInfoTitle,
                            color = textColor,
                            style = MaterialTheme.typography.titleSmall
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        PackageInfoRow(strings.labelVersion, "${about.versionName} (${about.versionCode})", textColor, subtextColor) {
                            cm?.setPrimaryClip(android.content.ClipData.newPlainText("version", "${about.versionName} (${about.versionCode})"))
                            Toast.makeText(context, strings.copied, Toast.LENGTH_SHORT).show()
                        }
                        PackageInfoRow(strings.labelPackageName, about.packageName, textColor, subtextColor) {
                            cm?.setPrimaryClip(android.content.ClipData.newPlainText("package", about.packageName))
                            Toast.makeText(context, strings.copied, Toast.LENGTH_SHORT).show()
                        }
                        PackageInfoRow(strings.labelApkSize, AppInfo.sizeText(about.apkBytes), textColor, subtextColor)
                        PackageInfoRow(strings.labelFirstInstall, AppInfo.dateText(about.firstInstall), textColor, subtextColor)
                        PackageInfoRow(strings.labelLastUpdate, AppInfo.dateText(about.lastUpdate), textColor, subtextColor)
                        PackageInfoRow(
                            strings.labelInstaller,
                            about.installer?.ifBlank { strings.notAvailable } ?: strings.notAvailable,
                            textColor,
                            subtextColor
                        )
                        PackageInfoRow(
                            strings.labelSignature,
                            about.signature ?: strings.notAvailable,
                            textColor,
                            subtextColor
                        ) {
                            about.signature?.let {
                                cm?.setPrimaryClip(android.content.ClipData.newPlainText("signature", it))
                                Toast.makeText(context, strings.copied, Toast.LENGTH_SHORT).show()
                            }
                        }
                        PackageInfoRow(strings.labelAbi, about.abi, textColor, subtextColor)
                        PackageInfoRow(strings.labelSdk, "min ${about.minSdk} / target ${about.targetSdk}", textColor, subtextColor)
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showAboutDialog = false }) {
                        Text(strings.close, color = primary)
                    }
                }
            )
        }

        if (showClearDialog) {
            DebugLog.dialog("settings.clear-data")
            AlertDialog(
                onDismissRequest = { showClearDialog = false },
                title = { Text(strings.clearConfirmTitle) },
                text = { Text(strings.clearConfirmText) },
                confirmButton = {
                    TextButton(onClick = {
                        viewModel.clearAllNotes()
                        showClearDialog = false
                        Toast.makeText(context, strings.allNotesCleared, Toast.LENGTH_SHORT).show()
                    }) {
                        Text(strings.clearAll, color = Color.Red)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showClearDialog = false }) {
                        Text(strings.cancel)
                    }
                }
            )
        }

        // Import content library: user picks a curated source to import as a
        // note (built-in guide / GitHub README / Markdown URL).
        if (showImportDialog) {
            val sources = importSources
            val zh = resolveStrings(themeState.language) === ChineseStrings

            // One import action, shared by the row body and its trailing button:
            // the button used to be a no-op TextButton, so tapping the thing that
            // says "导入" did nothing at all.
            val startImport: (ImportSources.Source, Boolean) -> Unit = start@{ src, alreadyImported ->
                if (importingSourceId != null) return@start
                importingSourceId = src.id
                importMsg = null
                importProgressLabel = strings.importProgressFetch
                importProgressValue = 0f
                scope.launch {
                    val result = try {
                        ImportSources.import(
                            src, context, zh,
                            force = alreadyImported,
                            onProgress = postProgress
                        )
                    } catch (e: Exception) {
                        ImportSources.ImportResult.Failed
                    } finally {
                        importingSourceId = null
                    }
                    when (result) {
                        is ImportSources.ImportResult.Ok -> {
                            importMsg = strings.importDone + " " + src.localizedTitle(zh)
                            importMsgIsError = false
                            importRecords = ImportSources.getImportRecords(context)
                        }
                        ImportSources.ImportResult.Exists -> {
                            importMsg = strings.importExists
                            importMsgIsError = true
                        }
                        ImportSources.ImportResult.Failed -> {
                            importMsg = if (E2eeManager.isLocked(context)) {
                                strings.importLocked
                            } else {
                                strings.importSourceFailed
                            }
                            importMsgIsError = true
                        }
                    }
                    importMsg?.let {
                        Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
                    }
                    kotlinx.coroutines.delay(
                        if (result is ImportSources.ImportResult.Exists) 300L else 900L
                    )
                    importProgressLabel = null
                    importProgressValue = 0f
                }
            }

            DebugLog.dialog("settings.import-content")
            AlertDialog(
                onDismissRequest = {
                    // A tap whose finger is still down can land on the fresh
                    // scrim and close the dialog instantly, which reads as
                    // "nothing happened". Ignore dismissals for a moment.
                    val age = System.currentTimeMillis() - importDialogOpenedAt
                    if (age > 350L) showImportDialog = false
                },
                title = { Text(strings.importContent) },
                text = {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.verticalScroll(rememberScrollState())
                    ) {
                        val progressText = importProgressLabel
                        if (progressText != null) {
                            Text(
                                progressText + " · " +
                                    ((importProgressValue * 100).toInt().coerceIn(0, 100)) + "%",
                                color = primary,
                                style = MaterialTheme.typography.bodySmall
                            )
                            LinearProgressIndicator(
                                progress = { importProgressValue },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.dp),
                                color = primary
                            )
                        }
                        // Result of the last attempt, kept above the list so it is
                        // readable without scrolling (it used to sit at the very
                        // bottom, where a phone-sized dialog hides it entirely).
                        importMsg?.let {
                            Text(
                                it,
                                color = if (importMsgIsError) Color.Red else primary,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        if (progressText != null || importMsg != null) {
                            HorizontalDivider(color = subtextColor.copy(alpha = 0.2f))
                        }
                        if (sources.isEmpty()) {
                            Text(strings.importContentEmpty, color = subtextColor)
                        } else {
                            sources.forEachIndexed { index, src ->
                                val busy = importingSourceId == src.id
                                // Already imported once? Then this tap means
                                // "bring it up to date", not "add a second copy".
                                // The launch-time bundled seed counts too, otherwise
                                // the first tap only reports "already exists" and
                                // never shows progress.
                                val alreadyImported = importRecords.any { it.sourceId == src.id } ||
                                    ImportSources.hasImportedOnce(context, src.id)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = !busy && importingSourceId == null) {
                                            DebugLog.action("settings.import-source")
                                            startImport(src, alreadyImported)
                                        }
                                        .padding(end = 4.dp, top = 8.dp, bottom = 8.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            src.localizedTitle(zh),
                                            color = textColor,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Text(
                                            src.typeLabel(zh),
                                            color = primary,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                        // Show where the content actually comes
                                        // from, so the URL is visible before the
                                        // tap rather than only in the record.
                                        src.sourceUrl?.let { url ->
                                            Text(
                                                url,
                                                color = subtextColor,
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (src.localizedDesc(zh).isNotBlank()) {
                                            Text(
                                                src.localizedDesc(zh),
                                                color = subtextColor,
                                                style = MaterialTheme.typography.bodySmall,
                                                maxLines = 3,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    if (busy) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = primary
                                        )
                                    } else {
                                        TextButton(onClick = { startImport(src, alreadyImported) }) {
                                            Text(
                                                if (alreadyImported) strings.importReimport
                                                else strings.importContentSource,
                                                color = primary
                                            )
                                        }
                                    }
                                }
                                if (index != sources.lastIndex) {
                                    HorizontalDivider(color = subtextColor.copy(alpha = 0.2f))
                                }
                            }
                        }
                        // Custom import: paste any GitHub repo / article URL right here.
                        HorizontalDivider(color = subtextColor.copy(alpha = 0.2f))
                        Text(
                            strings.importCustom,
                            style = MaterialTheme.typography.labelLarge,
                            color = primary,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                        Text(
                            strings.importCustomDesc,
                            color = subtextColor,
                            style = MaterialTheme.typography.bodySmall
                        )
                        OutlinedTextField(
                            value = customUrl,
                            onValueChange = { customUrl = it },
                            singleLine = true,
                            placeholder = { Text(strings.importCustomUrlHint) },
                            enabled = !customImporting,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = customTitle,
                            onValueChange = { customTitle = it },
                            singleLine = true,
                            placeholder = { Text(strings.importCustomTitleHint) },
                            enabled = !customImporting,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                            TextButton(
                                onClick = {
                                    if (customImporting) return@TextButton
                                    val parsed = ImportSources.parseUserInput(customUrl)
                                    if (parsed == null) {
                                        importMsg = strings.importCustomInvalid
                                        importMsgIsError = true
                                        return@TextButton
                                    }
                                    importMsg = null
                                    customImporting = true
                                    importProgressLabel = strings.importProgressFetch
                                    importProgressValue = 0f
                                    scope.launch {
                                        val title = customTitle.trim()
                                            .ifBlank { parsed.defaultTitle }
                                        val result = try {
                                            ImportSources.importUrl(
                                                parsed.url, title, context,
                                                onProgress = postProgress
                                            )
                                        } catch (e: Exception) {
                                            ImportSources.ImportResult.Failed
                                        } finally {
                                            customImporting = false
                                            importProgressLabel = null
                                            importProgressValue = 0f
                                        }
                                        when (result) {
                                            is ImportSources.ImportResult.Ok -> {
                                                importMsg = strings.importDone + " " + result.title
                                                importMsgIsError = false
                                                importRecords = ImportSources.getImportRecords(context)
                                                customUrl = ""
                                                customTitle = ""
                                            }
                                            ImportSources.ImportResult.Exists -> {
                                                importMsg = strings.importExists
                                                importMsgIsError = true
                                            }
                                            ImportSources.ImportResult.Failed -> {
                                                importMsg = if (E2eeManager.isLocked(context)) {
                                                    strings.importLocked
                                                } else {
                                                    strings.importSourceFailed
                                                }
                                                importMsgIsError = true
                                            }
                                        }
                                    }
                                },
                                enabled = !customImporting
                            ) {
                                Text(
                                    if (customImporting) strings.importImporting else strings.importContentSource,
                                    color = primary
                                )
                            }
                        }
                        // Imported items: manage / cascade-delete.
                        if (importRecords.isNotEmpty()) {
                            HorizontalDivider(color = subtextColor.copy(alpha = 0.3f))
                            Text(
                                strings.importsSection,
                                style = MaterialTheme.typography.labelLarge,
                                color = primary,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                            importRecords.forEach { rec ->
                                val meta = ImportSources.readSyncMeta(context, rec.sourceId)
                                val subtitle = if (meta.lastSyncAt <= 0L) {
                                    strings.importSyncNever
                                } else {
                                    strings.importSyncLast.replace(
                                        "%s",
                                        ImportSources.formatTime(meta.lastSyncAt)
                                    )
                                }
                                val syncBusy = syncingSourceId == rec.sourceId
                                val synced = meta.lastSyncAt > 0L
                                val recTitle = importSources
                                    .firstOrNull { it.id == rec.sourceId }
                                    ?.localizedTitle(zh) ?: rec.displayTitle
                                val recUrl = importSources
                                    .firstOrNull { it.id == rec.sourceId }
                                    ?.sourceUrl
                                SettingsRow(
                                    title = recTitle,
                                    subtitle = (if (synced) "● $subtitle" else subtitle)
                                        .let { line -> recUrl?.let { "$it\n$line" } ?: line },
                                    textColor = textColor,
                                    subtextColor = subtextColor,
                                    subtitleColor = if (synced) primary else subtextColor,
                                    subtitleStyle = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (synced) FontWeight.Medium else FontWeight.Normal
                                    ),
                                    onClick = { confirmDeleteImportId = rec.sourceId }
                                ) {
                                    if (syncBusy) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = primary
                                        )
                                    } else {
                                        TextButton(onClick = {
                                            if (syncingSourceId != null) return@TextButton
                                            syncingSourceId = rec.sourceId
                                            importMsg = null
                                            scope.launch {
                                                val outcome = try {
                                                    ImportSources.syncImport(context, rec, zh)
                                                } catch (e: Exception) {
                                                    ImportSources.SyncOutcome.Failed
                                                } finally {
                                                    syncingSourceId = null
                                                }
                                                importMsg = when (outcome) {
                                                    is ImportSources.SyncOutcome.Done ->
                                                        if (outcome.added > 0) {
                                                            strings.importSyncAdded.format(outcome.added)
                                                        } else {
                                                            strings.importSyncDone.format(outcome.updated)
                                                        }
                                                    ImportSources.SyncOutcome.UpToDate ->
                                                        strings.importSyncUpToDate
                                                    ImportSources.SyncOutcome.Failed ->
                                                        strings.importSyncFailed
                                                    ImportSources.SyncOutcome.Locked ->
                                                        strings.importLocked
                                                    ImportSources.SyncOutcome.Unsupported ->
                                                        strings.importSyncFailed
                                                }
                                                importMsgIsError = outcome is ImportSources.SyncOutcome.Failed ||
                                                    outcome is ImportSources.SyncOutcome.Locked
                                                importRecords =
                                                    ImportSources.getImportRecords(context)
                                            }
                                        }) {
                                            Text(strings.importSync, color = primary)
                                        }
                                    }
                                    TextButton(onClick = { confirmDeleteImportId = rec.sourceId }) {
                                        Text(strings.importDelete, color = Color.Red)
                                    }
                                }
                            }
                        } else {
                            Text(
                                strings.importsEmpty,
                                color = subtextColor,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        showImportDialog = false
                        confirmDeleteImportId = null
                    }) {
                        Text(strings.close)
                    }
                }
            )
        }

        // Cascade-delete confirmation for an imported item.
        confirmDeleteImportId?.let { targetId ->
            val rec = importRecords.firstOrNull { it.sourceId == targetId }
            if (rec != null) {
                DebugLog.dialog("settings.import-delete")
                AlertDialog(
                    onDismissRequest = {
                        if (!deletingImport) confirmDeleteImportId = null
                    },
                    title = { Text(strings.importDeleteTitle) },
                    text = { Text(strings.importDeleteConfirm) },
                    confirmButton = {
                        TextButton(
                            enabled = !deletingImport,
                            onClick = {
                                deletingImport = true
                                scope.launch {
                                    val n = try {
                                        ImportSources.deleteImport(context, rec)
                                    } catch (e: Exception) {
                                        -1
                                    } finally {
                                        deletingImport = false
                                    }
                                    confirmDeleteImportId = null
                                    if (n >= 0) {
                                        importRecords = ImportSources.getImportRecords(context)
                                        importMsg = strings.importDeleted
                                        importMsgIsError = false
                                    } else {
                                        importMsg = strings.importLocked
                                        importMsgIsError = true
                                    }
                                    importMsg?.let {
                                        Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        ) {
                            Text(strings.importDelete, color = Color.Red)
                        }
                    },
                    dismissButton = {
                        TextButton(
                            enabled = !deletingImport,
                            onClick = { confirmDeleteImportId = null }
                        ) {
                            Text(strings.cancel)
                        }
                    }
                )
            } else {
                confirmDeleteImportId = null
            }
        }

        // Custom import: paste any GitHub repo link or article URL.
        if (showCustomImportDialog) {
            DebugLog.dialog("settings.import-custom")
            AlertDialog(
                onDismissRequest = {
                    if (!customImporting) {
                        showCustomImportDialog = false
                        customUrl = ""
                        customTitle = ""
                    }
                },
                title = { Text(strings.importCustom) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(strings.importCustomDesc, color = subtextColor, style = MaterialTheme.typography.bodySmall)
                        OutlinedTextField(
                            value = customUrl,
                            onValueChange = { customUrl = it },
                            singleLine = true,
                            placeholder = { Text(strings.importCustomUrlHint) },
                            enabled = !customImporting
                        )
                        OutlinedTextField(
                            value = customTitle,
                            onValueChange = { customTitle = it },
                            singleLine = true,
                            placeholder = { Text(strings.importCustomTitleHint) },
                            enabled = !customImporting
                        )
                        importMsg?.let {
                            Text(
                                it,
                                color = if (importMsgIsError) Color.Red else primary,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            if (customImporting) return@TextButton
                            val parsed = ImportSources.parseUserInput(customUrl)
                            if (parsed == null) {
                                importMsg = strings.importCustomInvalid
                                importMsgIsError = true
                                return@TextButton
                            }
                            importMsg = null
                            customImporting = true
                            importProgressLabel = strings.importProgressFetch
                            importProgressValue = 0f
                            scope.launch {
                                val title = customTitle.trim().ifBlank { parsed.defaultTitle }
                                val result = try {
                                    ImportSources.importUrl(
                                        parsed.url, title, context,
                                        onProgress = postProgress
                                    )
                                } catch (e: Exception) {
                                    ImportSources.ImportResult.Failed
                                } finally {
                                    customImporting = false
                                    importProgressLabel = null
                                    importProgressValue = 0f
                                }
                                when (result) {
                                    is ImportSources.ImportResult.Ok -> {
                                        importMsg = strings.importDone + " " + result.title
                                        importMsgIsError = false
                                        importRecords = ImportSources.getImportRecords(context)
                                        customUrl = ""
                                        customTitle = ""
                                    }
                                    ImportSources.ImportResult.Exists -> {
                                        importMsg = strings.importExists
                                        importMsgIsError = true
                                    }
                                    ImportSources.ImportResult.Failed -> {
                                        importMsg = if (E2eeManager.isLocked(context)) {
                                            strings.importLocked
                                        } else {
                                            strings.importSourceFailed
                                        }
                                        importMsgIsError = true
                                    }
                                }
                            }
                        },
                        enabled = !customImporting
                    ) {
                        Text(if (customImporting) strings.importImporting else strings.importContentSource)
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            if (!customImporting) {
                                showCustomImportDialog = false
                                customUrl = ""
                                customTitle = ""
                            }
                        },
                        enabled = !customImporting
                    ) {
                        Text(strings.cancel)
                    }
                }
            )
        }

        // ── Tool sheets, hosted here ──────────────────────────────
        // These used to live in the note list and were opened by navigating
        // back to it. They now render over Settings, which is where the rows
        // that start them are.
        val toolNotes by viewModel.notes.collectAsStateWithLifecycle()
        if (toolTasksOpen) {
            val taskList = remember(toolNotes) { findTasks(toolNotes) }
            TasksSheet(
                tasks = taskList,
                onDismiss = { toolTasksOpen = false },
                onOpen = { noteTitle ->
                    toolTasksOpen = false
                    scope.launch {
                        val id = viewModel.openOrCreateByTitle(noteTitle)
                        if (id != null) {
                            viewModel.setCurrentNoteId(id)
                            onNavigate("edit/$id")
                        }
                    }
                },
                strings = strings,
                themeState = themeState
            )
        }
        if (toolStatsOpen) {
            val stats = remember(toolNotes) { computeNoteStats(toolNotes) }
            StatsSheet(
                stats = stats,
                onDismiss = { toolStatsOpen = false },
                strings = strings,
                themeState = themeState
            )
        }

        // Backup / restore password dialog (same flow as the old home menu
        // entries): export asks for the backup password before writing the
        // file; import asks for it before decrypting the picked file.
        if (passwordDialogMode.isNotEmpty()) {
            val isExport = passwordDialogMode == "export"
            DebugLog.dialog("settings.backup-password")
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
    if (showUpdateDialog) {
        DebugLog.dialog(
            "settings.check-update",
            "hasNew=$updateHasNew body=$updateBody label=$updateNewLabel" +
                " downloadBusy=$downloadBusy apk=${downloadedApk?.name ?: "-"}"
        )
        AlertDialog(
            onDismissRequest = {
                if (downloadBusy) {
                    downloadJob?.cancel()
                    downloadBusy = false
                }
                showUpdateDialog = false
            },
            title = { Text(strings.checkUpdate) },
            text = {
                Column {
                    Text(updateBody, color = textColor)
                    if (downloadBusy || downloadedApk != null || downloadFailed) {
                        Spacer(Modifier.height(12.dp))
                    }
                    when {
                        downloadBusy -> {
                            LinearProgressIndicator(
                                progress = { downloadProgress },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                if (downloadSizeText.isEmpty()) strings.updateDownloading
                                else "${strings.updateDownloading} $downloadSizeText",
                                color = subtextColor,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        downloadFailed -> Text(
                            strings.updateFailed,
                            color = subtextColor,
                            style = MaterialTheme.typography.labelSmall
                        )
                        downloadedApk != null -> Text(
                            strings.updateDownloadDone,
                            color = subtextColor,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            },
            confirmButton = {
                when {
                    downloadBusy -> TextButton(onClick = {
                        downloadJob?.cancel()
                        downloadBusy = false
                        showUpdateDialog = false
                    }) { Text(strings.cancel, color = primary) }

                    downloadFailed -> TextButton(onClick = { startUpdateDownload() }) {
                        Text(strings.updateRetry, color = primary)
                    }

                    downloadedApk != null -> TextButton(onClick = {
                        val apk = downloadedApk ?: return@TextButton
                        DebugLog.action("settings.update-install")
                        if (!UpdateCheck.canInstall(context)) {
                            Toast.makeText(context, strings.updateInstallHint, Toast.LENGTH_LONG).show()
                            UpdateCheck.openInstallSettings(context)
                        } else if (!UpdateCheck.installApk(context, apk)) {
                            Toast.makeText(context, strings.updateFailed, Toast.LENGTH_SHORT).show()
                        }
                    }) { Text(strings.updateInstall, color = primary) }

                    updateHasNew -> TextButton(onClick = { startUpdateDownload() }) {
                        Text(strings.updateDownload, color = primary)
                    }

                    else -> TextButton(onClick = { showUpdateDialog = false }) {
                        Text(strings.close, color = primary)
                    }
                }
            }
        )
    }
}

// ─── Settings UI Helpers ──────────────────────────────────────
@Composable
fun SettingsSectionCard(
    title: String,
    cardBg: Color,
    textColor: Color,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(vertical = 8.dp)) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, fontWeight = FontWeight.Bold, color = textColor, style = MaterialTheme.typography.titleSmall)
            }
            content()
        }
    }
}

@Composable
fun SettingsRow(
    title: String,
    subtitle: String,
    textColor: Color,
    subtextColor: Color,
    subtitleColor: Color = subtextColor,
    subtitleStyle: androidx.compose.ui.text.TextStyle? = null,
    onClick: (() -> Unit)? = null,
    trailing: @Composable () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable { DebugLog.action("settings.row"); onClick() } else Modifier)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = textColor, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            if (subtitle.isNotBlank()) {
                Text(
                    subtitle,
                    color = subtitleColor,
                    style = subtitleStyle ?: MaterialTheme.typography.labelSmall
                )
            }
        }
        trailing()
    }
}

/** Persisted upload link row: shows the last uploaded URL (log or feedback)
 *  with a copy button; shows "not uploaded yet" when empty. */
@Composable
private fun UploadLinkRow(
    title: String,
    link: String?,
    emptyText: String,
    hint: String,
    copyText: String,
    textColor: Color,
    subtextColor: Color,
    primary: Color
) {
    val context = LocalContext.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = textColor, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            if (link != null) {
                Text(
                    text = link,
                    color = primary,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clickable {
                        runCatching {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(link))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            context.startActivity(intent)
                        }
                    }
                )
                Text(hint, color = subtextColor, style = MaterialTheme.typography.labelSmall)
            } else {
                Text(emptyText, color = subtextColor, style = MaterialTheme.typography.labelSmall)
            }
        }
        if (link != null) {
            val clipboard = LocalClipboardManager.current
            TextButton(onClick = {
                clipboard.setText(AnnotatedString(link))
                Toast.makeText(context, hint, Toast.LENGTH_SHORT).show()
            }) {
                Text(copyText, color = primary)
            }
        }
    }
}

internal fun queryDisplayName(context: Context, uri: Uri): String? {
    return try {
        context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    } catch (e: Exception) {
        null
    }
}
