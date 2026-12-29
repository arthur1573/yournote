// yournote · 笔记编辑器界面与编辑器辅助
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
@android.annotation.SuppressLint("NewApi")
fun NoteEntryScreen(
    noteId: Int = 0,
    initialTitle: String = "",
    initialContent: String = "",
    initialTimestamp: Long = System.currentTimeMillis(),
    initialPinned: Boolean = false,
    initialIndents: String = "",
    initialReminderAt: Long? = null,
    initialTags: String = "",
    onNavigateUp: () -> Unit,
    onContentChange: (String, String, String, String) -> Unit,
    onTogglePin: (() -> Unit)? = null,
    onReminderChange: (Long?) -> Unit = {},
    onOpenNoteById: (Int) -> Unit = {},
    viewModel: NotesViewModel,
    themeState: AppThemeState,
    autoFocusKeyboard: Boolean = false,
    startInReadMode: Boolean = false,
    initialScroll: Int = 0,
    onReadModeChange: (Boolean) -> Unit = {},
    onScrollChange: (Int) -> Unit = {}
) {
    var title by remember { mutableStateOf(initialTitle) }
    // One-time repair for TOC notes imported with the old template, where each
    // entry printed its number and title three times on a single line. Only
    // notes that really are a chapter index are rewritten.
    val repairedContent = remember(initialContent) {
        runCatching {
            // Two one-time repairs for notes produced by earlier imports: the
            // TOC template that repeated every entry, and chapter bodies whose
            // paragraphs were all wrapped in ** (rendered as solid bold).
            ImportSources.repairTocBody(initialContent)
                ?: ImportSources.repairGuideBold(initialContent)
        }.getOrNull()
    }
    var blocks by remember { mutableStateOf(parseBlocks(repairedContent ?: initialContent)) }
    LaunchedEffect(repairedContent) {
        if (repairedContent != null && repairedContent != initialContent) {
            onContentChange(initialTitle, repairedContent, initialIndents, initialTags)
        }
    }
    // Append raw text lines as new text blocks at the end (used by AI summarize).
    fun appendText(text: String) {
        val newBlocks = blocks.toMutableList()
        text.split("\n").forEach { line ->
            newBlocks.add(Block.Text(TextFieldValue(line)))
        }
        blocks = newBlocks
    }
    // Notes reached through a [[link]] open rendered: every paragraph is a
    // plain Text, so the first frame costs a fraction of what one editable
    // field per paragraph cost. The pencil in the top bar switches this note
    // back to full editing.
    var readMode by remember { mutableStateOf(startInReadMode) }
    // Open-latency probe: same debug log as the tap lines, so a slow open on a
    // device can be split into setup (parse + state) and first frame (layout).
    val openStartedAt = remember(noteId) { System.nanoTime() }
    var openFirstFrameAt by remember(noteId) { mutableLongStateOf(0L) }
    LaunchedEffect(noteId, blocks.size) {
        val nonEmpty = blocks.count { it is Block.Text && it.value.text.isNotBlank() }
        DebugLog.log(
            "open",
            "note=$noteId chars=${initialContent.length} trim=${initialContent.trim().length} " +
                "nonEmpty=$nonEmpty blocks=${blocks.size} " +
                "read=$readMode setupMs=${(System.nanoTime() - openStartedAt) / 1_000_000}"
        )
    }
    // Tags displayed under the title: tags still being edited in the content
    // win; otherwise the tags saved for this note show. Kept in state (not read
    // straight from initialTags) so removing a tag hides it immediately.
    var savedTags by remember {
        mutableStateOf(
            initialTags.split(' ').map { it.trim() }.filter { it.isNotBlank() }
        )
    }
    // Tags come from the column only. Body text is never scanned for `#tag`,
    // so typing "#1 结论" or "C#" in a note no longer mints a tag.
    val displayTags = savedTags
    // Per-paragraph render indentation ("spaces per paragraph", ';'-separated).
    // Applied as TextIndent at render time, so soft-wrapped continuation lines
    // stay aligned with their paragraph while the stored text keeps its
    // original auto-wrapping (no extra spaces/newlines are inserted).
    var indents by remember { mutableStateOf(initialIndents) }
    // Pin state, toggled from the top-bar overflow menu (next to Save as PDF).
    var pinned by remember { mutableStateOf(initialPinned) }
    // Reminder timestamp; null = none. Set from the overflow menu via
    // DatePicker + TimePicker; scheduling is delegated to ReminderScheduler.
    var reminderAt by remember { mutableStateOf(initialReminderAt) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var pickedDateUtc by remember { mutableStateOf<Long?>(null) }
    // Notification permission (Android 13+): needed for reminder notifications.
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }
    // Backlink picker state: typing `[[` opens a note list to pick a target.
    var linkPickerOpen by remember { mutableStateOf(false) }
    var backlinksOpen by remember { mutableStateOf(false) }
    var relatedNotesOpen by remember { mutableStateOf(false) }
    // Version history (OneNote-style): snapshot list + restore confirmation.
    var versionHistoryOpen by remember { mutableStateOf(false) }
    var versions by remember { mutableStateOf<List<NoteVersion>>(emptyList()) }
    var pendingRestore by remember { mutableStateOf<NoteVersion?>(null) }
    var showRestoreConfirm by remember { mutableStateOf(false) }
    LaunchedEffect(versionHistoryOpen, noteId) {
        if (versionHistoryOpen && noteId > 0) {
            versions = viewModel.getVersions(noteId)
        }
    }
    var linkPickerBlock by remember { mutableIntStateOf(0) }
    val allNotes by viewModel.notes.collectAsStateWithLifecycle()
    // Image pending deletion confirmation: (block index, file name).
    var pendingDeleteImage by remember { mutableStateOf<Pair<Int, String>?>(null) }
    var focusIndex by remember { mutableIntStateOf(-1) }
    // Last text block the user edited/focused — fallback for the format bar
    // when the focus is momentarily not on a text block (e.g. on the title).
    var lastTextIndex by remember { mutableIntStateOf(0) }
    var viewerImage by remember { mutableStateOf<String?>(null) }
    var showEditorMenu by remember { mutableStateOf(false) }
    // Manual tag editor: the dialog itself owns the working copy of the tags.
    var showEditTagsDialog by remember { mutableStateOf(false) }
    // Undo/redo stacks for the editor (title + content blocks).
    var undoStack by remember { mutableStateOf<List<EditorSnapshot>>(emptyList()) }
    var redoStack by remember { mutableStateOf<List<EditorSnapshot>>(emptyList()) }
    val firstContentFocusRequester = remember { FocusRequester() }
    val titleFocusRequester = remember { FocusRequester() }
    // One focus requester per content block; recreated only when the block count
    // changes (insert/remove image), so typing keeps focus stable.
    val blockFocusRequesters = remember(blocks.size) { List(blocks.size) { FocusRequester() } }
    // When set to a block index, that block gains focus after the next layout pass.
    var pendingFocus by remember { mutableIntStateOf(-1) }
    // In-note find. The list screen searches notes from the outside; a 90k-char
    // chapter body has to be searchable from the page the user is reading.
    // Hits are (block index, range inside that block), in reading order.
    var findOpen by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    // The field lives in the top bar now, so it must grab focus itself: an
    // unfocused TextField in a title slot never raises the IME, which made
    // the menu entry look dead.
    val findFocusRequester = remember { FocusRequester() }
    var findCursor by remember { mutableIntStateOf(0) }
    // Same IME drop as the list search, reported as "search then delete a
    // character and the keyboard closes". Only the open-only autofocus exists
    // here, so a lost focus was never recovered; re-take it when the loss
    // follows an edit.
    var lastFindEditAt by remember { mutableStateOf(0L) }
    var findRefocuses by remember { mutableIntStateOf(0) }
    val findHits = remember(blocks, findQuery) {
        if (findQuery.isBlank()) {
            emptyList()
        } else {
            buildList {
                blocks.forEachIndexed { index, block ->
                    val text = (block as? Block.Text)?.value?.text
                    if (text != null) {
                        findMatches(text, findQuery).forEach { add(index to it) }
                    }
                }
            }
        }
    }
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    // The search field lives in the top bar, so it must request focus itself
    // one frame after it composes, or the IME never comes up.
    LaunchedEffect(findOpen) {
        if (findOpen) {
            withFrameNanos { }
            runCatching { findFocusRequester.requestFocus() }
            keyboardController?.show()
        }
    }
    val scrollState = rememberScrollState()
    // Scrolling a long note should run at the panel's native rate; see
    // highRefreshRateMode() for why the window has to ask for it explicitly.
    RequestHighRefreshRate()
    // Long-form navigation (outline): record the y-offset of each heading block as it
    // lays out, so the "outline" menu can scroll to it. headingOffsets[blockIndex] = dy.
    val headingOffsets = remember { mutableStateMapOf<Int, Float>() }
    var showOutline by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val strings = resolveStrings(themeState.language)
    val primary = themeColorOf(themeState.themeColor).primary
    // #tag accent: a teal distinct from the theme primary, readable in both modes.
    val tagColor = if (themeState.darkMode) Color(0xFF4DB6AC) else Color(0xFF00796B)
    val scope = rememberCoroutineScope()

    // ─── Text-to-speech (read the note aloud, fully on-device / offline) ───
    var ttsReady by remember { mutableStateOf(false) }
    var readingNote by remember { mutableStateOf(false) }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val tts = remember {
        TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                mainHandler.post { ttsReady = true }
            }
        }
    }
    LaunchedEffect(ttsReady) {
        if (ttsReady) {
            tts.language = Locale.CHINA
            tts.setSpeechRate(1.0f)
            tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}
                override fun onDone(utteranceId: String?) {
                    mainHandler.post { readingNote = false }
                }
                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    mainHandler.post { readingNote = false }
                }
                override fun onError(utteranceId: String?, errorCode: Int) {
                    mainHandler.post { readingNote = false }
                }
            })
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            tts.stop()
            tts.shutdown()
        }
    }
    // Hide the fixed title area when scrolling down through the note body;
    // show it again when scrolling back near the top (with hysteresis).
    var titleHidden by remember { mutableStateOf(false) }
    var savedScroll by remember { mutableStateOf(-1) }
    // True while the reading/editing switch re-pins the top block. Pinning
    // nudges the scroll offset on purpose, so those frames must not collapse
    // the title area or be persisted as the user's position.
    var anchorPinning by remember { mutableStateOf(false) }
    // True while the keyboard is up. Read through derivedState so the editor
    // only recomposes when the flag flips, not on every animation frame.
    val imeDensityEarly = LocalDensity.current
    val imeInsetsNow = WindowInsets.ime
    val imeOpen by remember(imeInsetsNow) {
        derivedStateOf { imeInsetsNow.getBottom(imeDensityEarly) > 0 }
    }
    LaunchedEffect(scrollState) {
        snapshotFlow { scrollState.value }.collect { v ->
            if (anchorPinning) return@collect
            // Do not collapse/reveal the title while editing. The title flip
            // re-measures the whole note. When a block is focused, the caret
            // scroll runs BEFORE the IME inset reports > 0 (Compose brings the
            // field into view on focus), so keying only on imeOpen still let
            // the title collapse first and everything shift a second time when
            // the keyboard arrived — that was the "two-stage" keyboard. While
            // editing the header now stays put; it collapses again on normal
            // scroll after the keyboard is dismissed.
            if (imeOpen || focusIndex >= 0) {
                if (Math.abs(v - savedScroll) >= 24) {
                    savedScroll = v
                    onScrollChange(v)
                }
                return@collect
            }
            titleHidden = when {
                v > 120 -> true
                v < 20 -> false
                else -> titleHidden
            }
            // Persisting on every frame of a fling meant a prefs write per
            // pixel; save only after the offset actually moved a screenful.
            if (Math.abs(v - savedScroll) >= 24) {
                savedScroll = v
                onScrollChange(v)
            }
        }
    }
    // Session snapshot: restore the editor scroll position (Obsidian
    // Workspace-style) once the note body is laid out.
    LaunchedEffect(scrollState) {
        if (initialScroll > 0) scrollState.scrollTo(initialScroll)
    }

    // Copy/cut feedback: watch the system clipboard. When a change happens and
    // the new clip content is present in the focused block's text at trigger
    // time, it came from this note. Check again a moment later: if the text
    // still contains it -> copied; if it was removed -> cut. (The clipboard is
    // written before the text is deleted, so the trigger-time check succeeds
    // for both; clips from other apps / dialogs fail the initial check and are
    // ignored.)
    val composeClipboard = LocalClipboardManager.current
    val sysClipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
    DisposableEffect(sysClipboard) {
        val handler = android.os.Handler(android.os.Looper.getMainLooper())
        val listener = android.content.ClipboardManager.OnPrimaryClipChangedListener {
            val clip = composeClipboard.getText()?.text ?: return@OnPrimaryClipChangedListener
            if (clip.isBlank()) return@OnPrimaryClipChangedListener
            val t0 = (blocks.getOrNull(focusIndex) as? Block.Text)?.value?.text ?: return@OnPrimaryClipChangedListener
            if (!t0.contains(clip)) return@OnPrimaryClipChangedListener
            handler.postDelayed({
                val t1 = (blocks.getOrNull(focusIndex) as? Block.Text)?.value?.text ?: return@postDelayed
                Toast.makeText(
                    context,
                    if (t1.contains(clip)) strings.copyToast else strings.cutToast,
                    Toast.LENGTH_SHORT
                ).show()
            }, 200)
        }
        sysClipboard?.addPrimaryClipChangedListener(listener)
        onDispose {
            sysClipboard?.removePrimaryClipChangedListener(listener)
            handler.removeCallbacksAndMessages(null)
        }
    }

    val density = LocalDensity.current

    // Full window height in px (includes the area later covered by the soft
    // keyboard). scrollCaretIntoView subtracts the IME inset from this to find
    // where the visible area ends. Read from the configuration instead of a
    // hard-coded value: on screens whose height is not 2400px the old constant
    // computed the wrong scroll amount after the keyboard popped up, leaving
    // the caret line hidden under the keyboard (blank area above it).
    val screenHeight = with(density) { LocalConfiguration.current.screenHeightDp.dp.toPx().toInt() }
    // Exact editor window height, measured from layout. screenHeightDp comes
    // from the configuration and excludes (or mis-reports) system bars, so the
    // keyboard top derived from it could be a few dozen px off — the caret
    // scroll then overshot during the inset animation and got pulled back once
    // layout settled, which looked like the keyboard opening in two steps.
    var windowHeightPx by remember { mutableIntStateOf(0) }

    if (themeState.debugMode) {
        val rootView = LocalView.current
        DisposableEffect(rootView) {
            var lastShown = false
            val threshold = with(density) { 120.dp.toPx().toInt() }
            val listener = ViewTreeObserver.OnGlobalLayoutListener {
                val rect = Rect()
                rootView.getWindowVisibleDisplayFrame(rect)
                val diff = rootView.height - rect.bottom
                val shown = diff > threshold
                if (shown != lastShown) {
                    lastShown = shown
                    // This block used to compute the state and throw it away,
                    // so "keyboard shown/hidden" never reached the log. Record
                    // it: keyboard bugs are the reason this debug switch exists.
                    DebugLog.log(
                        "ime",
                        "shown=$shown diff=${diff}px height=${rootView.height}px threshold=${threshold}px"
                    )
                }
            }
            rootView.viewTreeObserver.addOnGlobalLayoutListener(listener)
            onDispose { rootView.viewTreeObserver.removeOnGlobalLayoutListener(listener) }
        }
    }

    // Per-block text layout + window position, used to scroll the *caret line*
    // above the keyboard. Block-level bringIntoView is not enough: a single
    // very long text block (your notes are one big block) fits its top into the
    // viewport while the caret line stays hidden under the keyboard.
    val blockLayouts = remember(blocks.size) { arrayOfNulls<androidx.compose.ui.text.TextLayoutResult>(blocks.size) }
    // Read mode draws a Text, not a BasicTextField, so it needs its own layout
    // cache. Most notes are a single giant block: without the line offset
    // inside it a hit always resolved to the same block top and the page never
    // moved.
    val readBlockLayouts = remember(blocks.size) { arrayOfNulls<androidx.compose.ui.text.TextLayoutResult>(blocks.size) }
    val blockWindowY = remember(blocks.size) { IntArray(blocks.size) }
    // Read mode has no caret and no text field to measure, so a hit is also
    // brought into view through the layout system rather than trusting a
    // window-offset subtraction alone.
    val findBlockIntoView = remember { mutableStateMapOf<Int, BringIntoViewRequester>() }
    // Top of the scrolling viewport in window coordinates (does not move while
    // scrolling), and an anchor job for keeping the text still across a
    // view/edit switch.
    var contentTopWindowY by remember { mutableStateOf(0f) }
    // Bottom edge of the scrolling viewport in window coordinates. This is the
    // real "visible line" — it already excludes the bottom bar and is above the
    // keyboard whether the window was resized (adjustResize, API < 35) or padded
    // by imePadding (edge-to-edge, API 35+). Measuring the caret against it
    // avoids deriving the keyboard top from insets, which mis-reported on some
    // devices and made the editor scroll too far and then bounce back.
    var viewportBottomWindowY by remember { mutableStateOf(0f) }
    // Keyboard height, tracked OUTSIDE composition. Reading WindowInsets.ime in
    // the composable body used to recompose the whole note screen on every
    // frame of the IME animation (each frame re-ran blocks processing and the
    // editor measure), which is what felt like a slow keyboard and produced a
    // short blank band. The value is only consumed by focus/scroll callbacks.
    var imeBottomPx by remember { mutableStateOf(0) }

    // Auto-open the keyboard only when creating a brand-new note.
    LaunchedEffect(autoFocusKeyboard) {
        if (autoFocusKeyboard) {
            titleFocusRequester.requestFocus()
            keyboardController?.show()
        }
    }

    // Keeps the caret line of the focused block just above the visible bottom
    // of the scroll viewport. Uses window coordinates (positionInWindow, which
    // already accounts for scrolling) + the caret's rect inside the text layout,
    // so the math holds for long single-block notes. Fully guarded: an
    // unexpected layout edge case must never crash the editor.
    // How far (px) the caret line still sits below the visible bottom of the
    // scrolling viewport. Pure measurement — it never scrolls, so callers can
    // move the text exactly once instead of nudging it frame by frame.
    // -1 = not measurable yet (layout/selection still settling).
    fun caretBelowViewport(index: Int): Int {
        try {
            val layout = blockLayouts.getOrNull(index) ?: return -1
            val tf = (blocks.getOrNull(index) as? Block.Text)?.value ?: return 0
            if (tf.selection.start != tf.selection.end) return 0 // selection, not caret
            // The cached layout may lag the latest text/selection for one frame
            // (onTextLayout is async); asking for a cursor outside the layout
            // throws, so report "not measurable" and let the retry loop take it.
            if (tf.selection.end > layout.layoutInput.text.length) return -1
            val caretRect = layout.getCursorRect(tf.selection.end)
            val caretWinY = blockWindowY[index] + caretRect.top.toInt()
            if (viewportBottomWindowY <= 0f) return -1
            // Keep a little air under the caret line. 24dp is roughly half a
            // body line: enough to read the line you are typing, small enough
            // that the correction stays under a line height and does not look
            // like the page jumped.
            val buffer = with(density) { 24.dp.toPx().toInt() }
            val below = caretWinY + caretRect.height.toInt() - (viewportBottomWindowY.toInt() - buffer)
            return below.coerceAtLeast(0)
        } catch (e: Exception) {
            DebugLog.log("caret", "err idx=$index ${e.javaClass.simpleName}: ${e.message}")
            return -1
        }
    }
    // Viewport settle detector: a plain holder written by one long-lived frame
    // loop. It is deliberately NOT a snapshot state — writing it every frame
    // would recompose the note, which is what made the keyboard feel slow before.
    val layoutTick = remember { object { var bottom = 0f; var stableFrames = 0 } }
    LaunchedEffect(Unit) {
        while (true) {
            withFrameNanos { }
            val b = viewportBottomWindowY
            if (kotlin.math.abs(b - layoutTick.bottom) < 1f) {
                if (layoutTick.stableFrames < 10) layoutTick.stableFrames++
            } else {
                layoutTick.bottom = b
                layoutTick.stableFrames = 0
            }
        }
    }

    // Tapping near the bottom of a long note used to leave the caret behind the
    // keyboard or make the page jump in two steps: the correction ran frame by
    // frame (dispatchRawDelta) while the IME was still resizing and the text
    // field was still running its own bring-into-view animation, so two scroll
    // owners fought each other. Now the correction waits for the viewport to
    // settle and moves the text once, with an absolute scroll.
    var caretEnsureJob by remember { mutableStateOf<Job?>(null) }
    fun ensureCaretIntoView(index: Int, frames: Int = 45) {
        if (index < 0) return
        // Cancelling the previous retry keeps exactly one scroll owner, even
        // when a key press and a selection change fire in the same frame.
        caretEnsureJob?.cancel()
        caretEnsureJob = scope.launch {
            var fixes = 0
            var waited = 0
            while (waited < frames) {
                waited++
                withFrameNanos { }
                // Do not touch the scroll while the viewport is still moving:
                // correcting mid-animation fought the IME resize and the
                // field's own bring-into-view, and the two motions were what
                // the user saw as the page jumping around.
                if (layoutTick.stableFrames < 2 && fixes == 0) continue
                val below = caretBelowViewport(index)
                if (below < 0) continue          // layout not ready
                if (below == 0) return@launch    // caret already visible
                if (fixes >= 2) return@launch
                fixes++
                // One absolute scroll instead of a per-frame delta: it also
                // cancels any scroll animation the text field started for the
                // tap, so there is a single motion, not two.
                val target = (scrollState.value + below).coerceAtMost(scrollState.maxValue)
                if (target > scrollState.value) scrollState.scrollTo(target)
            }
        }
    }
    // Scrolls the page so the k-th in-note hit sits just under the find bar.
    // In edit mode the hit is also selected -- a selection is the only highlight
    // a BasicTextField gives us without rewriting every block's AnnotatedString
    // (which would fight the IME). In read mode only the scroll moves.
    fun revealFindHit(k: Int) {
        val hit = findHits.getOrNull(k)
        if (hit == null) {
            DebugLog.log("find", "skip k=$k hits=${findHits.size}")
            return
        }
        val blockIndex = hit.first
        val range = hit.second
        if (blockIndex !in blocks.indices) return
        if (!readMode) {
            val block = blocks[blockIndex] as? Block.Text
            if (block != null) {
                val len = block.value.text.length
                if (range.first <= len) {
                    val sel = TextRange(range.first, (range.last + 1).coerceAtMost(len))
                    blocks = blocks.toMutableList().also {
                        it[blockIndex] = block.copy(value = block.value.copy(selection = sel))
                    }
                    focusIndex = blockIndex
                    pendingFocus = blockIndex
                }
            }
        }
        scope.launch {
            // Two frames: the block re-lays out with the new selection before
            // the caret rect means anything (onTextLayout is async).
            repeat(3) { withFrameNanos { } }
            var blockTop = blockWindowY.getOrNull(blockIndex) ?: 0
            // In read mode the paragraph containers are rebuilt when the mode
            // switches, so the first measured pass can still be zero. Wait for
            // a real offset instead of scrolling to the top of the page.
            if (readMode) {
                var wait = 0
                while (blockTop <= 0 && wait < 10) {
                    withFrameNanos { }
                    blockTop = blockWindowY.getOrNull(blockIndex) ?: 0
                    wait++
                }
            }
            val inside = try {
                val layout = if (readMode) {
                    readBlockLayouts.getOrNull(blockIndex)
                } else {
                    blockLayouts.getOrNull(blockIndex)
                }
                val len = (blocks.getOrNull(blockIndex) as? Block.Text)?.value?.text?.length ?: 0
                if (layout != null && range.first <= len) {
                    layout.getCursorRect(range.first.coerceIn(0, layout.layoutInput.text.length)).top.toInt()
                } else {
                    0
                }
            } catch (e: Exception) {
                0
            }
            val target = (scrollState.value + (blockTop + inside) - contentTopWindowY.toInt() - 96)
                .coerceIn(0, scrollState.maxValue)
            DebugLog.log(
                "find",
                "jump k=$k block=$blockIndex top=$blockTop inside=$inside " +
                    "from=${scrollState.value} to=$target read=$readMode"
            )
            if (readMode) {
                // Instant: a running animation gets cancelled by the relaunch
                // every keystroke, leaving the page where it started.
                scrollState.scrollTo(target)
                // Measured offsets can be stale right after a mode switch, so
                // let the layout system place the paragraph as well; whichever
                // lands first, the user sees the hit.
                runCatching { findBlockIntoView[blockIndex]?.bringIntoView() }
            } else {
                scrollState.animateScrollTo(target)
            }
        }
    }

    // Read mode has no caret, so a typed query would otherwise sit at "1/3"
    // with the page unmoved. Jump to the first hit as the user types; edit
    // mode is left alone because revealing there moves the caret and would
    // steal focus from the search field.
    LaunchedEffect(findOpen, findQuery, readMode, findHits.size) {
        // Diagnostic: proves whether the bar is open, which mode the body is
        // in, and how many hits the query produced. Without this a missing
        // jump in a log looks identical to "search never opened".
        DebugLog.log(
            "find",
            "state open=$findOpen read=$readMode hits=${findHits.size} qlen=${findQuery.length}"
        )
        if (findOpen && readMode && findHits.isNotEmpty()) {
            withFrameNanos { }
            revealFindHit(findCursor)
        }
    }

    // Switching between the rendered and the editable body rebuilds every
    // paragraph, which changes line heights (markers are hidden in the
    // rendered copy), so the same scroll offset lands on different text. Keep
    // the block that sits at the top of the viewport pinned where it was.
    var anchorJob by remember { mutableStateOf<Job?>(null) }
    fun captureTopAnchor(): Pair<Int, Float>? {
        if (blocks.isEmpty()) return null
        val top = contentTopWindowY
        var bestIndex = -1
        var bestOffset = Float.MAX_VALUE
        for (i in blockWindowY.indices) {
            val y = blockWindowY[i].toFloat()
            if (y <= 0f) continue // not laid out yet
            val offset = y - top
            if (offset < -4f) continue // above the viewport
            if (offset > (windowHeightPx.toFloat() * 0.8f)) continue
            if (offset < bestOffset) {
                bestOffset = offset
                bestIndex = i
            }
        }
        if (bestIndex >= 0) return bestIndex to bestOffset
        // Bottom of the note: every visible block starts above the viewport
        // top, so the loop above rejected them all and the switch ran with no
        // anchor. Fall back to the block closest to the top edge (the last one
        // that has been laid out) so the correction still runs down there.
        var lastIndex = -1
        var lastOffset = -Float.MAX_VALUE
        for (i in blockWindowY.indices) {
            val y = blockWindowY[i].toFloat()
            if (y <= 0f) continue
            val offset = y - top
            if (offset < -(windowHeightPx.toFloat() * 2f)) continue
            if (offset > lastOffset) {
                lastOffset = offset
                lastIndex = i
            }
        }
        return if (lastIndex >= 0) lastIndex to lastOffset else null
    }
    fun pinAnchor(index: Int, offset: Float) {
        anchorJob?.cancel()
        anchorJob = scope.launch {
            // The measurements in `blockWindowY` still hold the pre-switch
            // layout for the first frame(s), so "delta is already 0" there
            // does NOT mean the anchor is in place — the old loop returned on
            // that frame and never corrected the real re-layout. Only trust an
            // aligned reading once the new layout has been seen to move, then
            // wait for it to settle for two frames.
            anchorPinning = true
            try {
                var stableFrames = 0
                var sawNewLayout = false
                repeat(90) {
                    withFrameNanos { }
                    // A switch made right after a flick used to bail out here
                    // because the fling was still running, so the note jumped
                    // and the correction never happened. Skip the frame and keep
                    // waiting for a settled one instead.
                    if (scrollState.isScrollInProgress) return@repeat
                    val y = blockWindowY[index].toFloat()
                    if (y <= 0f) {
                        stableFrames = 0
                        return@repeat
                    }
                    val delta = (y - contentTopWindowY) - offset
                    if (delta > -1.5f && delta < 1.5f) {
                        stableFrames++
                        if (sawNewLayout && stableFrames >= 2) return@launch
                        // Layout never changed at all: nothing to correct.
                        if (!sawNewLayout && stableFrames >= 8) return@launch
                    } else {
                        sawNewLayout = true
                        stableFrames = 0
                        scrollState.dispatchRawDelta(delta)
                    }
                }
            } finally {
                anchorPinning = false
            }
        }
    }
    // One long-lived collector for the IME animation instead of a
    // LaunchedEffect keyed on the inset (that restarted, cancelled and re-launched
    // a scroll coroutine on every animation frame).
    LaunchedEffect(Unit) {
        snapshotFlow { imeInsetsNow.getBottom(density) }
            .distinctUntilChanged()
            .collect { px ->
                imeBottomPx = px
                if (px > 0 && focusIndex >= 0) {
                    ensureCaretIntoView(focusIndex)
                }
            }
    }
    // Geometry trigger, independent of the IME inset. Under adjustResize (API
    // < 35) the window is resized instead of padded, and some devices report an
    // IME inset of 0 — the old code then never scrolled and the caret stayed
    // behind the keyboard. The viewport bottom always moves when the keyboard
    // opens, so it is the signal that actually fires everywhere.
    LaunchedEffect(Unit) {
        snapshotFlow { viewportBottomWindowY }
            .distinctUntilChanged()
            .collect { b ->
                if (b > 0f && focusIndex >= 0) ensureCaretIntoView(focusIndex)
            }
    }
    // Also scroll as soon as the caret moves while the keyboard is open: both
    // focus switching to another block and tapping/dragging inside the same
    // block change the selection (snapshotFlow picks up either). Skipped while
    // a multi-char selection is active (scrollCaretIntoView guards that).
    LaunchedEffect(focusIndex) {
        if (focusIndex < 0) return@LaunchedEffect
        snapshotFlow {
            (blocks.getOrNull(focusIndex) as? Block.Text)?.value?.selection
        }
            .distinctUntilChanged()
            .collect {
                if (focusIndex >= 0) {
                    delay(20)
                    ensureCaretIntoView(focusIndex)
                }
            }
    }

    // After inserting/removing an image, move the caret to the block right below
    // the image instead of letting focus jump back to the top of the note.
    LaunchedEffect(pendingFocus) {
        val target = pendingFocus
        if (target >= 0 && target < blockFocusRequesters.size) {
            pendingFocus = -1
            blockFocusRequesters[target].requestFocus()
        }
    }

    fun buildContent(): String = blocksToContent(blocks)

    /** Plain text variant (formatting markers stripped) for PDF export. */
    fun buildPlainContent(): String = blocks.joinToString("") { b ->
        when (b) {
            is Block.Text -> {
                val body = b.value.text
                when (b.todoDone) {
                    null -> body
                    true -> TODO_DONE_PREFIX + body
                    false -> TODO_OPEN_PREFIX + body
                }
            }
            is Block.Image -> "[img:${b.fileName}]"
            is Block.Audio -> "[录音:${AudioStore.formatDuration(b.durationSec)}]"
        }
    }
    /** Spoken variant for text-to-speech: strips rich-text markers and turns
     *  image / audio blocks into short spoken placeholders. */
    fun plainTextForTts(strings: Strings): String {
        val raw = buildPlainContent()
        return raw
            .replace(Regex("\\[img:[^]]+\\]"), strings.ttsImage)
            .replace(Regex("\\[录音:[^]]+\\]"), strings.ttsAudio)
            .replace("☐", strings.ttsTodoOpen)
            .replace("☑", strings.ttsTodoDone)
            .replace(Regex("[#*`_|>~]"), "")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }

    /** Markdown file body: H1 title, serialized rich-text markers and image references. */
    fun buildMarkdownContent(): String {
        val sb = StringBuilder()
        if (title.isNotBlank()) {
            sb.append("# ").append(title).append("\n\n")
        }
        for (b in blocks) {
            when (b) {
                is Block.Text -> {
                    val body = serializeRichText(b.value.annotatedString)
                    val md = when (b.todoDone) {
                        null -> body
                        true -> TODO_DONE_PREFIX + body
                        false -> TODO_OPEN_PREFIX + body
                    }
                    sb.append(md)
                    if (md.isNotEmpty() && !md.endsWith("\n")) sb.append("\n")
                }
                is Block.Image -> sb.append("![${b.fileName}](${b.fileName})\n")
                is Block.Audio -> sb.append("[录音 ${AudioStore.formatDuration(b.durationSec)}](${b.fileName})\n")
            }
        }
        return sb.toString()
    }

    /** Plain TXT export body: title line + plain text (formatting stripped). */
    fun buildTxtContent(): String {
        val sb = StringBuilder()
        if (title.isNotBlank()) {
            sb.append(title).append("\n\n")
        }
        sb.append(buildPlainContent())
        return sb.toString()
    }

    /** Self-contained HTML export: title + paragraphs with basic rich text. */
    fun buildHtmlContent(): String {
        fun esc(s: String) = s
            .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        val sb = StringBuilder()
        sb.append("<!DOCTYPE html>\n<html lang=\"zh\">\n<head>\n<meta charset=\"utf-8\">\n")
        sb.append("<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">\n")
        sb.append("<title>").append(esc(title)).append("</title>\n")
        sb.append("<style>body{font-family:-apple-system,'PingFang SC','Microsoft YaHei',sans-serif;max-width:720px;margin:24px auto;padding:0 16px;line-height:1.75;color:#222;background:#fff}h1{font-size:1.6em;border-bottom:1px solid #eee;padding-bottom:8px}</style>\n")
        sb.append("</head>\n<body>\n")
        if (title.isNotBlank()) sb.append("<h1>").append(esc(title)).append("</h1>\n")
        for (b in blocks) {
            when (b) {
                is Block.Text -> {
                    val prefix = when (b.todoDone) {
                        null -> ""
                        true -> "☑ "
                        false -> "☐ "
                    }
                    var html = esc(serializeRichText(b.value.annotatedString))
                    html = html.replace(Regex("~~(.+?)~~"), "<s>$1</s>")
                    html = html.replace(Regex("\\*\\*(.+?)\\*\\*"), "<b>$1</b>")
                    html = html.replace(Regex("\\*(.+?)\\*"), "<i>$1</i>")
                    sb.append("<p>").append(esc(prefix)).append(html).append("</p>\n")
                }
                is Block.Image -> sb.append("<p>[图片 ").append(esc(b.fileName)).append("]</p>\n")
                is Block.Audio -> sb.append("<p>[录音 ").append(AudioStore.formatDuration(b.durationSec)).append("]</p>\n")
            }
        }
        sb.append("</body>\n</html>\n")
        return sb.toString()
    }

    fun pushHistory() {
        undoStack = (undoStack + EditorSnapshot(title, blocks, indents)).takeLast(50)
        redoStack = emptyList()
    }

    fun undo() {
        if (undoStack.isEmpty()) return
        redoStack = redoStack + EditorSnapshot(title, blocks, indents)
        val prev = undoStack.last()
        undoStack = undoStack.dropLast(1)
        title = prev.title
        blocks = prev.blocks
        indents = prev.indents
    }

    fun redo() {
        if (redoStack.isEmpty()) return
        undoStack = undoStack + EditorSnapshot(title, blocks, indents)
        val next = redoStack.last()
        redoStack = redoStack.dropLast(1)
        title = next.title
        blocks = next.blocks
        indents = next.indents
    }

    /**
     * Removes block [index] and merges its text into the previous text block,
     * placing the caret at the junction. Used when a split paragraph (heading /
     * bullet / to-do / divider) is emptied, or when Backspace is pressed at the
     * start of a non-first block — without this, an empty row could not be
     * deleted at all. Does nothing for the first block.
     */
    fun mergeBlockIntoPrevious(index: Int) {
        if (index <= 0) return
        val prevBlock = blocks.getOrNull(index - 1) as? Block.Text ?: return
        pushHistory()
        val curBlock = blocks.getOrNull(index)
        val curAnn = (curBlock as? Block.Text)?.value?.annotatedString ?: AnnotatedString("")
        val combined = buildAnnotatedString {
            append(prevBlock.value.annotatedString)
            append(curAnn)
        }
        val caret = prevBlock.value.text.length
        val newBlocks = blocks.toMutableList()
        newBlocks[index - 1] = Block.Text(
            TextFieldValue(combined, selection = TextRange(caret)),
            todoDone = prevBlock.todoDone,
            heading = prevBlock.heading,
            bullet = prevBlock.bullet,
            quote = prevBlock.quote,
            divider = prevBlock.divider
        )
        newBlocks.removeAt(index)
        blocks = newBlocks
        focusIndex = index - 1
        pendingFocus = index - 1
        ensureCaretIntoView(index - 1)
    }

    fun updateTextBlock(index: Int, rawValue: TextFieldValue) {
        // Path for clipboard paste: \r / U+2028 / U+2029 from other apps would
        // otherwise be invisible and glue every line into one paragraph.
        val value = normalizeTextFieldValue(rawValue)
        val old = (blocks.getOrNull(index) as? Block.Text)?.value
        // Python-style auto-indent: when the change is exactly one newline
        // inserted at the caret, copy the current line's leading whitespace to
        // the new line so code keeps its indentation when you press Enter.
        if (old != null && value.text.length == old.text.length + 1) {
            val pos = value.selection.min - 1
            if (pos in 0..old.text.length &&
                value.text.getOrNull(pos) == '\n' &&
                old.text.getOrNull(pos) != '\n'
            ) {
                val lineStart = old.text.lastIndexOf('\n', pos - 1) + 1
                val indent = old.text.substring(lineStart, pos).takeWhile { it == ' ' || it == '\t' }
                if (indent.isNotEmpty()) {
                    val newText = old.text.substring(0, pos) + "\n" + indent + old.text.substring(pos)
                    val newValue = TextFieldValue(newText, selection = TextRange(pos + 1 + indent.length))
                    if (newValue != old) pushHistory()
                    blocks = blocks.toMutableList().apply {
                        val prev = this[index] as? Block.Text
                        this[index] = Block.Text(
                            newValue,
                            todoDone = prev?.todoDone,
                            heading = prev?.heading ?: 0,
                            bullet = prev?.bullet == true,
                            quote = prev?.quote == true,
                            divider = false,
                            source = null,
                            sourceText = null
                        )
                    }
                    focusIndex = index
                    lastTextIndex = index
                    ensureCaretIntoView(index)
                    return
                }
            }
        }
        val prev = blocks.getOrNull(index) as? Block.Text
        // Keep the inline styles the field does not round-trip. Without this a
        // caret move returned a plain value, the bold/italic spans were lost,
        // and buildContent() re-serialized the line without ** / * markers -
        // i.e. tapping the body permanently rewrote the note.
        val merged = mergeTextFieldValue(prev?.value?.annotatedString, value)
        // A non-first paragraph that the user emptied merges back into the
        // previous block instead of sticking around as an undeletable row.
        // An already-empty block is a stored blank line: merely focusing it must
        // not count as an edit that deletes the blank row.
        val wasNonEmpty = old?.text?.isNotEmpty() == true
        if (merged.text.isEmpty() && wasNonEmpty && index > 0 && blocks.getOrNull(index - 1) is Block.Text) {
            mergeBlockIntoPrevious(index)
            return
        }
        // A caret-only change is not an edit: it must not enter undo history.
        if (merged.text != old?.text) pushHistory()
        // Re-derive the line role from the new text instead of dropping it to
        // the defaults. A tap only moves the caret, but writing the block back
        // with heading=0/bullet=false made a heading shrink to body text and a
        // "- " item lose its bullet right under the finger.
        val role = markdownLineRole(merged.text)
        // Untouched text keeps its parse-time source, so saving writes the very
        // same bytes back; only a real edit drops it and goes through markers.
        val edited = merged.text != prev?.value?.text
        blocks = blocks.toMutableList().apply {
            this[index] = Block.Text(
                merged,
                todoDone = prev?.todoDone,
                heading = role.heading,
                bullet = role.bullet,
                quote = role.quote,
                divider = prev?.divider == true && merged.text.isEmpty(),
                source = if (edited) null else prev?.source,
                sourceText = if (edited) null else prev?.sourceText,
                trail = prev?.trail ?: ""
            )
        }
        focusIndex = index
        lastTextIndex = index
        // While typing, keep the caret line above the keyboard (no-op when the
        // caret is already visible — the cheap check is inside).
        ensureCaretIntoView(index)
    }

    /** Replace the `[[` at the caret in block [index] with `[[title]]`. */
    fun insertLink(index: Int, title: String) {
        val block = (blocks.getOrNull(index) as? Block.Text) ?: return
        val caret = block.value.selection.min.coerceAtMost(block.value.selection.max)
        val text = block.value.text
        val before = text.substring(0, (caret - 2).coerceAtLeast(0))
        val after = text.substring(caret)
        val newText = before + "[[" + title + "]]" + after
        val newSel = TextRange(before.length + title.length + 2)
        pushHistory()
        blocks = blocks.toMutableList().apply {
            this[index] = Block.Text(
                TextFieldValue(newText, selection = newSel),
                todoDone = block.todoDone
            )
        }
        focusIndex = index
        lastTextIndex = index
        linkPickerOpen = false
        ensureCaretIntoView(index)
    }

    fun removeImageBlock(index: Int, fileName: String) {
        pushHistory()
        val newBlocks = blocks.toMutableList()
        newBlocks.removeAt(index)
        if (index > 0 && index < newBlocks.size &&
            newBlocks[index - 1] is Block.Text && newBlocks[index] is Block.Text
        ) {
            val a = (newBlocks[index - 1] as Block.Text).value.annotatedString
            val b = (newBlocks[index] as Block.Text).value.annotatedString
            val merged = buildAnnotatedString {
                append(a)
                append(b)
            }
            newBlocks[index - 1] = Block.Text(TextFieldValue(merged))
            newBlocks.removeAt(index)
        }
        if (newBlocks.isEmpty()) newBlocks.add(Block.Text(TextFieldValue("")))
        blocks = newBlocks
        val target = (index - 1).coerceAtLeast(0)
        focusIndex = target
        pendingFocus = target
        ImageStore.imageFile(context, fileName).delete()
    }

    // Insert an image at the focused text block's caret, splitting that block
    // into text-before / image / text-after (OneNote-style inline insertion).
    fun insertImageBlock(fileName: String) {
        pushHistory()
        val newBlocks = blocks.toMutableList()
        if (newBlocks.isEmpty()) newBlocks.add(Block.Text(TextFieldValue("")))
        var idx = if (newBlocks.getOrNull(focusIndex) is Block.Text) focusIndex else -1
        if (idx < 0) idx = newBlocks.indexOfFirst { it is Block.Text }
        if (idx < 0) {
            newBlocks.add(0, Block.Text(TextFieldValue("")))
            idx = 0
        }
        val t = (newBlocks[idx] as Block.Text).value
        val sel = t.selection
        val annotated = t.annotatedString
        val before = annotated.subSequence(0, sel.start)
        val after = annotated.subSequence(sel.end, annotated.length)
        // Explicit caret positions: a fresh TextFieldValue without a selection
        // can leave the IME's composing/candidate state dangling, which some
        // keyboards render as a blank suggestion strip above the keyboard.
        newBlocks[idx] = Block.Text(TextFieldValue(before, selection = TextRange(0, 0)))
        newBlocks.add(idx + 1, Block.Image(fileName))
        newBlocks.add(idx + 2, Block.Text(TextFieldValue(after, selection = TextRange(0, 0))))
        blocks = newBlocks
        // After inserting an image, drop the focus and close the keyboard:
        // no caret to show next to the image (avoids the intermittent blank
        // strip above the keyboard), and the note is left in a view state.
        // focusIndex=-1 alone is NOT enough: the TextField that still holds
        // real Compose focus re-fires onFocusChanged during the recomposition
        // caused by a large image, writing its index back and re-showing the
        // caret plus an auto-scroll. clearFocus() releases it for real.
        focusIndex = -1
        pendingFocus = -1
        focusManager.clearFocus()
        keyboardController?.hide()
    }

    // Resolve a tapped [[backlink]]: open the matching active note by exact
    // title, or report that it does not exist yet.
    fun openBacklink(name: String) {
        scope.launch {
            val target = withContext(Dispatchers.IO) {
                viewModel.findNoteByTitle(name)
            }
            if (target != null) {
                // Drop focus and the keyboard *before* the transition: doing it
                // after the jump made the IME animate while the new note laid
                // out, which read as a stall on long notes.
                focusManager.clearFocus()
                keyboardController?.hide()
                onOpenNoteById(target.id)
                // Navigating to the new note can let a TextField grab focus
                // and re-show the keyboard; suppress it once more.
                delay(150)
                focusManager.clearFocus()
                keyboardController?.hide()
            } else {
                Toast.makeText(context, strings.backlinkNotFound + name, Toast.LENGTH_SHORT).show()
            }
        }
    }

    // System photo picker (no runtime permission required): save the picked
    // image into app-private storage, then insert it at the caret.
    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            uri?.let {
                scope.launch {
                    val fileName = withContext(Dispatchers.IO) {
                        ImageStore.saveImage(context, it)
                    }
                    if (fileName == null) {
                        Toast.makeText(context, strings.imageAddFailed, Toast.LENGTH_SHORT).show()
                    } else {
                        insertImageBlock(fileName)
                    }
                }
            }
        }
    )

    fun launchImagePicker() {
        imagePicker.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    // ─── Camera capture (photo → note) ──────────────────────────
    // The system camera writes to an app-cache file via FileProvider; the
    // result is then imported into files/images like any picked image. No
    // storage or camera permission is needed — the camera app owns the flow.
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
        onResult = { ok ->
            val uri = pendingCameraUri
            pendingCameraUri = null
            if (ok && uri != null) {
                scope.launch {
                    val fileName = withContext(Dispatchers.IO) {
                        ImageStore.saveImage(context, uri)
                    }
                    if (fileName == null) {
                        Toast.makeText(context, strings.photoFailed, Toast.LENGTH_SHORT).show()
                    } else {
                        insertImageBlock(fileName)
                    }
                }
            }
        }
    )

    fun launchCamera() {
        // Check a camera app actually exists (Android 11+ package visibility
        // hides it unless declared in <queries>): on devices with no camera
        // app, launching TakePicture would fail — report it instead.
        val camIntent = Intent(MediaStore.ACTION_IMAGE_CAPTURE)
        val hasCamera = camIntent.resolveActivity(context.packageManager) != null
        if (!hasCamera) {
            Toast.makeText(context, strings.noCameraApp, Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val dir = File(context.cacheDir, "camera").apply { mkdirs() }
            val file = File(dir, "photo_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(
                context, context.packageName + ".fileprovider", file
            )
            pendingCameraUri = uri
            cameraLauncher.launch(uri)
        } catch (e: Exception) {
            Toast.makeText(context, strings.photoFailed, Toast.LENGTH_SHORT).show()
        }
    }

    // Bold / italic / strikethrough over the focused block's selection. The
    // WYSIWYG spans are serialized back to markdown markers on save.
    fun applyFormat(style: FormatStyle) {
        val idx = focusIndex
        val block = blocks.getOrNull(idx) as? Block.Text ?: return
        val t = block.value
        val sel = t.selection
        if (sel.collapsed) return
        val newAnn = toggleStyleIn(t.annotatedString, sel.start, sel.end, style)
        if (newAnn == t.annotatedString) return
        pushHistory()
        blocks = blocks.toMutableList().apply {
            this[idx] = Block.Text(TextFieldValue(newAnn, selection = sel), todoDone = block.todoDone)
        }
    }

    // To-do / bullet / numbered markers on the lines intersecting the caret or
    // selection of the focused text block.
    fun applyLinePrefix(mode: LinePrefix) {
        val idx = focusIndex
        val block = blocks.getOrNull(idx) as? Block.Text ?: return
        // To-do blocks render their checkbox separately from the text, so the
        // toolbar to-do button toggles the checkbox state, and bullet/number
        // markers go into the visible text (making the block plain again).
        if (block.todoDone != null) {
            when (mode) {
                LinePrefix.TODO -> {
                    pushHistory()
                    blocks = blocks.toMutableList().apply {
                        this[idx] = Block.Text(block.value, todoDone = null)
                    }
                }
                LinePrefix.BULLET, LinePrefix.NUMBER -> {
                    val t = block.value
                    val sel = t.selection
                    val (newAnn, newSel) = toggleLinePrefix(
                        t.annotatedString, sel.start, sel.end, mode
                    )
                    if (newAnn == t.annotatedString) return
                    pushHistory()
                    blocks = blocks.toMutableList().apply {
                        this[idx] = Block.Text(
                            TextFieldValue(newAnn, selection = TextRange(newSel.first, newSel.last)),
                            todoDone = null
                        )
                    }
                }
            }
            return
        }
        val t = block.value
        val sel = t.selection
        val (newAnn, newSel) = toggleLinePrefix(
            t.annotatedString, sel.start, sel.end, mode
        )
        if (newAnn == t.annotatedString) return
        pushHistory()
        blocks = blocks.toMutableList().apply {
            this[idx] = Block.Text(
                TextFieldValue(newAnn, selection = TextRange(newSel.first, newSel.last)),
                todoDone = block.todoDone
            )
        }
    }

    // Tap the checkbox of a to-do line: flip the stored ☐/☑ state and force
    // the whole line's strikethrough to match (checking → strikethrough).
    fun toggleTodo(index: Int, done: Boolean) {
        val block = blocks.getOrNull(index) as? Block.Text ?: return
        if (block.todoDone == null) return
        pushHistory()
        val ann = block.value.annotatedString
        val range = findLineRange(ann.text, 0, 0) ?: (0..ann.length)
        val newAnn = setStyleIn(ann, range.first, range.last + 1, FormatStyle.Strikethrough, done)
        blocks = blocks.toMutableList().apply {
            this[index] = Block.Text(
                TextFieldValue(newAnn, selection = block.value.selection),
                todoDone = done
            )
        }
    }

    // Indent / outdent the paragraph ("note block") containing the caret by 4
    // spaces (Python-style, PEP 8). Render-level: the stored text is untouched
    // (original auto-wrapping preserved) and a per-paragraph TextIndent is
    // applied, so every visible line of the paragraph — including soft-wrapped
    // continuation lines — shifts together.
    fun applyIndentNote(forward: Boolean) {
        var idx = focusIndex
        if (idx < 0 || idx >= blocks.size || blocks[idx] !is Block.Text) idx = lastTextIndex
        val block = blocks.getOrNull(idx) as? Block.Text ?: run {
            Toast.makeText(context, strings.indentNoTarget, Toast.LENGTH_SHORT).show()
            return
        }
        val text = block.value.annotatedString.text
        val sel = block.value.selection
        val range: IntRange = if (sel.start != sel.end) {
            findLineRange(text, sel.start, sel.end) ?: run {
                Toast.makeText(context, strings.indentNoTarget, Toast.LENGTH_SHORT).show()
                return
            }
        } else {
            findParagraphRange(text, sel.min) ?: run {
                Toast.makeText(context, strings.indentNoTarget, Toast.LENGTH_SHORT).show()
                return
            }
        }
        val ranges = paragraphRanges(text)
        if (ranges.isEmpty()) return
        val paraIndex = ranges.indexOfFirst { range.first in it.first..it.last }.let { if (it < 0) 0 else it }
        val levels = indents.split(';').mapNotNull { it.trim().toIntOrNull() }.toMutableList()
        while (levels.size <= paraIndex) levels.add(0)
        val newLevel = (levels[paraIndex] + (if (forward) INDENT_SPACES else -INDENT_SPACES)).coerceAtLeast(0)
        if (newLevel == levels[paraIndex]) return
        levels[paraIndex] = newLevel
        indents = levels.joinToString(";")
        pushHistory()
        // indents changed → recomposition applies the new TextIndent; the text
        // itself is untouched, so auto-wrapping and the caret stay as-is.
    }

    // ─── Voice notes ─────────────────────────────────────────────
    val recorder = remember { RecorderController(context) }
    var recordingSec by remember { mutableIntStateOf(0) }
    var showRecordingBar by remember { mutableStateOf(false) }
    var pendingDeleteAudio by remember { mutableStateOf<Pair<Int, String>?>(null) }

    // One shared MediaPlayer: tapping a voice note toggles play/pause.
    val audioPlayer = remember { MediaPlayer() }
    var playingAudio by remember { mutableStateOf<String?>(null) }

    // Recorder & player live only while this screen is open.
    DisposableEffect(Unit) {
        onDispose {
            recorder.release()
            runCatching { audioPlayer.release() }
        }
    }

    fun startRecording() {
        if (recorder.start({ sec -> recordingSec = sec })) {
            showRecordingBar = true
            keyboardController?.hide()
        } else {
            Toast.makeText(context, strings.recordFailed, Toast.LENGTH_SHORT).show()
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            if (granted) startRecording()
            else Toast.makeText(context, strings.micPermissionDenied, Toast.LENGTH_LONG).show()
        }
    )

    fun onRecordClick() {
        if (recorder.isRecording) return
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
            == PackageManager.PERMISSION_GRANTED
        ) {
            startRecording()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    // Insert a voice-note block at the focused text block's caret, splitting
    // that block into text-before / audio / text-after (mirrors insertImage).
    fun insertAudioBlock(fileName: String, durationSec: Int) {
        pushHistory()
        val newBlocks = blocks.toMutableList()
        if (newBlocks.isEmpty()) newBlocks.add(Block.Text(TextFieldValue("")))
        // The caret may sit on a non-text block (notes that start with an image
        // or audio have Block.Image/Block.Audio at index 0). Never cast blindly:
        // fall back to the first Text block, or prepend an empty one if none.
        var idx = if (newBlocks.getOrNull(focusIndex) is Block.Text) focusIndex else -1
        if (idx < 0) idx = newBlocks.indexOfFirst { it is Block.Text }
        if (idx < 0) {
            newBlocks.add(0, Block.Text(TextFieldValue("")))
            idx = 0
        }
        val t = (newBlocks[idx] as Block.Text).value
        val sel = t.selection
        val annotated = t.annotatedString
        val before = annotated.subSequence(0, sel.start)
        val after = annotated.subSequence(sel.end, annotated.length)
        newBlocks[idx] = Block.Text(TextFieldValue(before, selection = TextRange(0, 0)))
        newBlocks.add(idx + 1, Block.Audio(fileName, durationSec))
        newBlocks.add(idx + 2, Block.Text(TextFieldValue(after, selection = TextRange(0, 0))))
        blocks = newBlocks
        focusIndex = -1
        pendingFocus = -1
    }

    // Remove the voice note and merge the surrounding text back together.
    fun removeAudioBlock(index: Int, fileName: String) {
        pushHistory()
        val newBlocks = blocks.toMutableList()
        if (index > 0 && index + 1 < newBlocks.size &&
            newBlocks[index - 1] is Block.Text && newBlocks[index + 1] is Block.Text
        ) {
            val before = (newBlocks[index - 1] as Block.Text).value
            val after = (newBlocks[index + 1] as Block.Text).value
            val merged = TextFieldValue(before.annotatedString + after.annotatedString)
            newBlocks[index - 1] = Block.Text(merged)
            newBlocks.removeAt(index)
            newBlocks.removeAt(index)
            focusIndex = (index - 1).coerceAtLeast(0)
            pendingFocus = focusIndex
        } else {
            newBlocks.removeAt(index)
            if (newBlocks.isEmpty()) newBlocks.add(Block.Text(TextFieldValue("")))
            focusIndex = 0
            pendingFocus = 0
        }
        blocks = newBlocks
        if (playingAudio == fileName) {
            runCatching { audioPlayer.pause() }
            playingAudio = null
        }
        AudioStore.audioFile(context, fileName).delete()
    }

    fun toggleAudioPlay(fileName: String) {
        if (playingAudio == fileName) {
            runCatching { audioPlayer.pause() }
            playingAudio = null
            return
        }
        try {
            audioPlayer.reset()
            audioPlayer.setDataSource(AudioStore.audioFile(context, fileName).absolutePath)
            audioPlayer.prepare()
            audioPlayer.setOnCompletionListener { playingAudio = null }
            audioPlayer.start()
            playingAudio = fileName
        } catch (e: Exception) {
            Toast.makeText(context, strings.recordFailed, Toast.LENGTH_SHORT).show()
        }
    }

    fun stopRecordingAndInsert() {
        scope.launch {
            showRecordingBar = false
            val file = recorder.stop()
            if (file == null) {
                Toast.makeText(context, strings.recordFailed, Toast.LENGTH_SHORT).show()
                return@launch
            }
            val secs = recordingSec.coerceAtLeast(1)
            val name = AudioStore.saveRecording(context, file)
            if (name == null) {
                Toast.makeText(context, strings.recordFailed, Toast.LENGTH_SHORT).show()
                return@launch
            }
            insertAudioBlock(name, secs)
            // Transcribe the fresh recording (Android 13+): on success append the
            // transcript as a text block right after the audio block; on failure
            // keep the voice note alone (recording itself stays safe).
            // Opt-in only. With the switch off (the default) nothing here
            // touches SpeechRecognizer: no recogniser service is bound, no
            // recognition work runs after a recording.
            if (themeState.voiceTranscribeEnabled && Transcriber.supported(context)) {
                val audioFile = AudioStore.audioFile(context, name)
                Transcriber.transcribe(context, audioFile) { text ->
                    scope.launch {
                        if (!text.isNullOrBlank()) {
                            pushHistory()
                            val t = text.trim()
                            val newBlocks = blocks.toMutableList()
                            val audioIdx = newBlocks.indexOfFirst { b -> b is Block.Audio && b.fileName == name }
                            if (audioIdx >= 0) {
                                newBlocks.add(audioIdx + 1, Block.Text(TextFieldValue(t)))
                                blocks = newBlocks
                            } else {
                                blocks = parseBlocks(buildContent().trimEnd() + "\n\n" + t)
                            }
                        }
                        Toast.makeText(context, strings.recordingSaved, Toast.LENGTH_SHORT).show()
                    }
                }
            } else {
                Toast.makeText(context, strings.recordingSaved, Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun cancelRecording() {
        recorder.cancel()
        showRecordingBar = false
        recordingSec = 0
    }

    val pdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf"),
        onResult = { uri ->
            uri?.let {
                try {
                    context.contentResolver.openOutputStream(it)?.use { stream ->
                        PdfExporter.export(
                            title, buildPlainContent(), initialTimestamp,
                            stream, strings, ImageStore.imagesDir(context)
                        )
                    }
                    Toast.makeText(context, strings.pdfSaved, Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    Toast.makeText(context, strings.pdfExportFailed, Toast.LENGTH_SHORT).show()
                }
            }
        }
    )

    // Export the note as a portable Markdown file. Rich-text markers are
    // serialized back to **bold** / *italic* / ~~strike~~ and list / to-do
    // prefixes stay as plain text; images become standard markdown references
    // to the stored file name (the image files themselves stay in the app's
    // private storage).
    val markdownLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/markdown"),
        onResult = { uri ->
            uri?.let {
                try {
                    context.contentResolver.openOutputStream(it)?.use { stream ->
                        stream.write(buildMarkdownContent().toByteArray(Charsets.UTF_8))
                    }
                    Toast.makeText(context, strings.mdExported, Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    Toast.makeText(context, strings.mdExportFailed, Toast.LENGTH_SHORT).show()
                }
            }
        }
    )

    val txtLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain"),
        onResult = { uri ->
            uri?.let {
                try {
                    context.contentResolver.openOutputStream(it)?.use { stream ->
                        stream.write(buildTxtContent().toByteArray(Charsets.UTF_8))
                    }
                    Toast.makeText(context, strings.txtExported, Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    Toast.makeText(context, strings.txtExportFailed, Toast.LENGTH_SHORT).show()
                }
            }
        }
    )

    val htmlLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/html"),
        onResult = { uri ->
            uri?.let {
                try {
                    context.contentResolver.openOutputStream(it)?.use { stream ->
                        stream.write(buildHtmlContent().toByteArray(Charsets.UTF_8))
                    }
                    Toast.makeText(context, strings.htmlExported, Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    Toast.makeText(context, strings.htmlExportFailed, Toast.LENGTH_SHORT).show()
                }
            }
        }
    )

    val textColor = if (themeState.darkMode) DarkText else LightText
    val subtextColor = if (themeState.darkMode) DarkSubtext else LightSubtext
    val bgColor = if (themeState.darkMode) DarkSurface else LightSurface

    val fontScale = themeState.fontSize

    // Only push a save when something really changed. Focusing the body to
    // raise the keyboard rewrites the block objects (selection moved), and
    // saving on that path used to touch the note's content.
    var lastSaved by remember {
        mutableStateOf(saveKey(title, buildContent(), indents, savedTags.joinToString(" ")))
    }
    LaunchedEffect(title, blocks, indents, savedTags) {
        val content = buildContent()
        val tags = savedTags.joinToString(" ")
        val key = saveKey(title, content, indents, tags)
        if (key != lastSaved) {
            lastSaved = key
            onContentChange(title, content, indents, tags)
        }
    }

    // Leaving the editor finalizes a version-history checkpoint (if the note
    // changed), then navigates back. Covers the top-bar back button and the
    // Related-notes recommender (offline lexical overlap).
    var relatedOpen by remember { mutableStateOf(false) }
    var relatedList by remember { mutableStateOf<List<Pair<Note, Double>>>(emptyList()) }

    // system back gesture/button. Defined after buildContent() (local funs are
    // order-sensitive in Kotlin).
    val leaveEditor: () -> Unit = {
        // Persist the last keystroke before the screen goes away. The autosave
        // effect below is debounced by 500 ms, so a character typed right
        // before a back press (a trailing space is the typical case) could be
        // dropped: the editor was gone and nothing described it any more.
        val content = buildContent()
        val tags = savedTags.joinToString(" ")
        val key = saveKey(title, content, indents, tags)
        if (key != lastSaved) {
            lastSaved = key
            DebugLog.event("save", "exit n=${content.length} tailSpace=${content.endsWith(' ')}")
            onContentChange(title, content, indents, tags)
        }
        // Write immediately instead of waiting out the debounce window.
        viewModel.flushPendingSave()
        if (noteId > 0) {
            viewModel.finalizeVersion(noteId, title, content, indents)
        }
        onNavigateUp()
    }
    BackHandler { leaveEditor() }

    // Edge-to-edge: on Android 15+ (SDK 35) the system ignores
    // windowSoftInputMode, so the keyboard inset must be consumed manually.
    // On older versions the window is already resized by adjustResize and
    // adding imePadding again would double-pad the bottom, leaving a blank
    // band between the bottom command bar and the keyboard after the keyboard
    // reopens (e.g. right after inserting an image). So imePadding is applied
    // only where it is actually needed.
    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { windowHeightPx = it.height }
            .then(if (Build.VERSION.SDK_INT >= 35) Modifier.imePadding() else Modifier)
    ) {
    Scaffold(
        topBar = {
            TopAppBar(
                // Same shape as the list screen: while searching, the title
                // slot *is* the input and the bar's own buttons become the
                // close/counter controls. No second row under the bar.
                title = {
                    if (findOpen) {
                        TextField(
                            value = findQuery,
                            onValueChange = {
                                findQuery = it
                                findCursor = 0
                                lastFindEditAt = System.currentTimeMillis()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(findFocusRequester)
                                .onFocusChanged { state ->
                                    val justEdited = System.currentTimeMillis() - lastFindEditAt < 600
                                    if (!state.isFocused && findOpen && justEdited && findRefocuses < 3) {
                                        findRefocuses++
                                        DebugLog.event(
                                            "find",
                                            "refocus n=$findRefocuses qlen=${findQuery.length}"
                                        )
                                        scope.launch {
                                            withFrameNanos { }
                                            runCatching { findFocusRequester.requestFocus() }
                                            keyboardController?.show()
                                        }
                                    }
                                },
                            placeholder = {
                                Text(strings.findInNote, color = Color.White, fontWeight = FontWeight.Medium)
                            },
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
                    }
                },
                navigationIcon = {
                    if (findOpen) {
                        TextButton(onClick = {
                            DebugLog.action("editor.find-close")
                            findOpen = false
                            findQuery = ""
                            findCursor = 0
                        }) {
                            // Closing must also drop focus, or the IME stays
                            // up over the note with no field to type into.
                            focusManager.clearFocus()
                            keyboardController?.hide()
                            Text(strings.close, color = Color.White)
                        }
                    } else {
                        IconButton(onClick = { DebugLog.action("editor.back"); leaveEditor() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.back, tint = Color.White)
                        }
                    }
                },
                    actions = {
                        if (findOpen) {
                            Text(
                                "${if (findHits.isEmpty()) 0 else findCursor + 1}/${findHits.size}",
                                color = Color.White,
                                style = MaterialTheme.typography.labelMedium
                            )
                            IconButton(
                                enabled = findHits.isNotEmpty(),
                                onClick = {
                                    val n = findHits.size
                                    if (n > 0) {
                                        findCursor = (findCursor - 1 + n) % n
                                        revealFindHit(findCursor)
                                    }
                                }
                            ) {
                                Icon(
                                    Icons.Default.KeyboardArrowUp,
                                    contentDescription = strings.prev,
                                    tint = if (findHits.isEmpty()) Color.White.copy(alpha = 0.5f) else Color.White
                                )
                            }
                            IconButton(
                                enabled = findHits.isNotEmpty(),
                                onClick = {
                                    val n = findHits.size
                                    if (n > 0) {
                                        findCursor = (findCursor + 1) % n
                                        revealFindHit(findCursor)
                                    }
                                }
                            ) {
                                Icon(
                                    Icons.Default.KeyboardArrowDown,
                                    contentDescription = strings.next,
                                    tint = if (findHits.isEmpty()) Color.White.copy(alpha = 0.5f) else Color.White
                                )
                            }
                        } else {
                        Box {
                            IconButton(onClick = { DebugLog.action("editor.more"); showEditorMenu = true }) {
                                Icon(Icons.Default.MoreVert, contentDescription = strings.more, tint = Color.White)
                            }
                            DropdownMenu(
                                expanded = showEditorMenu,
                                onDismissRequest = { showEditorMenu = false }
                            ) {
                                // The bar used to carry search, the read/edit
                                // switch and undo/redo as four separate icons.
                                // They live at the top of this menu now, so the
                                // bar keeps only back, the note title and this.
                                DropdownMenuItem(
                                    leadingIcon = { Icon(if (readMode) AppIcons.Edit else AppIcons.Visibility, contentDescription = null) },
                                    text = {
                                        Text(
                                            if (readMode) strings.switchToEditMode
                                            else strings.switchToReadMode
                                        )
                                    },
                                    onClick = {
                                        DebugLog.action("editor.mode")
                                        showEditorMenu = false
                                        // Same anchor dance as the old switch:
                                        // the view must not jump to the top
                                        // when the body is rebuilt.
                                        val anchor = captureTopAnchor()
                                        readMode = !readMode
                                        anchor?.let { (index, offset) -> pinAnchor(index, offset) }
                                        onReadModeChange(readMode)
                                    }
                                )
                                DropdownMenuItem(
                                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                    text = { Text(strings.findInNote) },
                                    onClick = {
                                        DebugLog.action("editor.find")
                                        showEditorMenu = false
                                        findRefocuses = 0
                                        lastFindEditAt = 0L
                                        findOpen = true
                                    }
                                )
                                DropdownMenuItem(
                                    leadingIcon = { Icon(AppIcons.Copy, contentDescription = null) },
                                    text = { Text(strings.copyAll) },
                                    onClick = {
                                        DebugLog.action("editor.menu.copy-all")
                                        showEditorMenu = false
                                        val text = buildTxtContent()
                                        if (text.isNotBlank()) {
                                            composeClipboard.setText(AnnotatedString(text))
                                            Toast.makeText(context, strings.copyToast, Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                )
                                DropdownMenuItem(
                                    leadingIcon = { Icon(AppIcons.Undo, contentDescription = null) },
                                    text = { Text(strings.undo) },
                                    enabled = undoStack.isNotEmpty(),
                                    onClick = {
                                        DebugLog.action("editor.undo")
                                        showEditorMenu = false
                                        undo()
                                    }
                                )
                                DropdownMenuItem(
                                    leadingIcon = { Icon(AppIcons.Redo, contentDescription = null) },
                                    text = { Text(strings.redo) },
                                    enabled = redoStack.isNotEmpty(),
                                    onClick = {
                                        DebugLog.action("editor.redo")
                                        showEditorMenu = false
                                        redo()
                                    }
                                )
                                // Reminder (Evernote-style): pick date + time;
                                // the alarm posts a notification that opens the note.
                                DropdownMenuItem(
                                    leadingIcon = { Icon(AppIcons.Schedule, contentDescription = null) },
                                    text = {
                                        Column {
                                            Text(if (reminderAt != null) strings.updateReminder else strings.setReminder)
                                            if (reminderAt != null) {
                                                Text(
                                                    strings.reminderAtTime(formatReminderTime(reminderAt ?: 0L)),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.secondary
                                                )
                                            }
                                        }
                                    },
                                    onClick = {
                                        showEditorMenu = false
                                        // Android 13+ needs the notification permission
                                        // for the reminder notification.
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                                            != PackageManager.PERMISSION_GRANTED
                                        ) {
                                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                        showDatePicker = true
                                    }
                                )
                                if (reminderAt != null) {
                                    DropdownMenuItem(
                                        leadingIcon = { Icon(Icons.Default.Close, contentDescription = null) },
                                        text = { Text(strings.cancelReminder) },
                                        onClick = {
                                            DebugLog.action("editor.menu.reminder-cancel")
                                            showEditorMenu = false
                                            reminderAt = null
                                            onReminderChange(null)
                                        }
                                    )
                                }
                                // Pin to top / unpin (only meaningful once the note
                                // exists, i.e. when editing an existing note).
                                DropdownMenuItem(
                                    leadingIcon = { Icon(AppIcons.PushPin, contentDescription = null) },
                                    text = { Text(if (pinned) strings.unpin else strings.pin) },
                                    enabled = onTogglePin != null,
                                    onClick = {
                                        showEditorMenu = false
                                        pinned = !pinned
                                        onTogglePin?.invoke()
                                    }
                                )
                                if (themeState.editorTools[EditorTools.RELATED] == true) {
                                                                                                                                    DropdownMenuItem(
                                        leadingIcon = { Icon(AppIcons.Link, contentDescription = null) },
                                        text = { Text(strings.relatedNotes) },
                                        onClick = {
                                            DebugLog.action("editor.menu.related")
                                            showEditorMenu = false
                                            val cur = allNotes.firstOrNull { it.id == noteId }
                                            if (cur != null) {
                                                relatedList = RelatedNotes.suggest(cur, allNotes, 5)
                                                relatedOpen = true
                                            }
                                        }
                                    )
                                }
                                if (themeState.editorTools[EditorTools.OUTLINE] == true) {
                                    DropdownMenuItem(
                                        leadingIcon = { Icon(Icons.Default.List, contentDescription = null) },
                                        text = { Text(strings.outline) },
                                        onClick = {
                                            DebugLog.action("editor.menu.outline")
                                            showEditorMenu = false
                                            showOutline = true
                                        }
                                    )
                                }
                                if (themeState.editorTools[EditorTools.PDF] == true) {
                                    DropdownMenuItem(
                                        leadingIcon = { Icon(AppIcons.PictureAsPdf, contentDescription = null) },
                                        text = { Text(strings.saveAsPdf) },
                                        onClick = {
                                            DebugLog.action("editor.menu.pdf")
                                            showEditorMenu = false
                                            val safeTitle = title.ifBlank { "note" }.replace(Regex("[\\/:*?\"<>|]"), "_")
                                            pdfLauncher.launch("yournote_$safeTitle.pdf")
                                        }
                                    )
                                }
                                // Read the note aloud (on-device TTS, offline).
                                if (themeState.editorTools[EditorTools.READ_ALOUD] == true) {
                                    DropdownMenuItem(
                                        leadingIcon = { Icon(AppIcons.Play, contentDescription = null) },
                                        text = { Text(if (readingNote) strings.stopReading else strings.readNote) },
                                        enabled = ttsReady,
                                        onClick = {
                                            showEditorMenu = false
                                            if (readingNote) {
                                                tts.stop()
                                                readingNote = false
                                            } else {
                                                val text = plainTextForTts(strings)
                                                if (text.isNotBlank()) {
                                                    tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "yournote-read")
                                                    readingNote = true
                                                }
                                            }
                                        }
                                    )
                                }
                                // Manual tag editor: add / remove #tags on this
                                // note directly (independent of auto-tag).
                                if (themeState.editorTools[EditorTools.TAGS] == true) {
                                    DropdownMenuItem(
                                        leadingIcon = { Icon(AppIcons.Label, contentDescription = null) },
                                        text = { Text(strings.editTags) },
                                        onClick = {
                                            DebugLog.action("editor.menu.tags")
                                            showEditorMenu = false
                                            showEditTagsDialog = true
                                        }
                                    )
                                }
                                if (themeState.editorTools[EditorTools.HISTORY] == true) {
                                    DropdownMenuItem(
                                        leadingIcon = { Icon(AppIcons.History, contentDescription = null) },
                                        text = { Text(strings.versionHistory) },
                                        enabled = noteId > 0,
                                        onClick = {
                                            showEditorMenu = false
                                            versionHistoryOpen = true
                                        }
                                    )
                                }
                                if (themeState.editorTools[EditorTools.BACKLINKS] == true) {
                                    DropdownMenuItem(
                                        leadingIcon = { Icon(AppIcons.Link, contentDescription = null) },
                                        text = { Text(strings.backlinks) },
                                        onClick = {
                                            DebugLog.action("editor.menu.backlinks")
                                            showEditorMenu = false
                                            backlinksOpen = true
                                        }
                                    )
                                }
                                if (themeState.editorTools[EditorTools.RELATED] == true) {
                                    DropdownMenuItem(
                                        text = { Text(strings.relatedNotes) },
                                        onClick = {
                                            DebugLog.action("editor.menu.related")
                                            showEditorMenu = false
                                            relatedNotesOpen = true
                                        }
                                    )
                                }
                                if (themeState.editorTools[EditorTools.EXPORT] == true) {
                                    DropdownMenuItem(
                                        leadingIcon = { Icon(AppIcons.Code, contentDescription = null) },
                                        text = { Text(strings.exportMarkdown) },
                                        onClick = {
                                            DebugLog.action("editor.menu.export-md")
                                            showEditorMenu = false
                                            val safeTitle = title.ifBlank { "note" }.replace(Regex("[\\/:*?\"<>|]"), "_")
                                            markdownLauncher.launch("yournote_$safeTitle.md")
                                        }
                                    )
                                }
                                if (themeState.editorTools[EditorTools.EXPORT] == true) {
                                    DropdownMenuItem(
                                        leadingIcon = { Icon(AppIcons.Description, contentDescription = null) },
                                        text = { Text(strings.exportTxt) },
                                        onClick = {
                                            DebugLog.action("editor.menu.export-txt")
                                            showEditorMenu = false
                                            val safeTitle = title.ifBlank { "note" }.replace(Regex("[\\/:*?\"<>|]"), "_")
                                            txtLauncher.launch("yournote_$safeTitle.txt")
                                        }
                                    )
                                }
                                if (themeState.editorTools[EditorTools.EXPORT] == true) {
                                    DropdownMenuItem(
                                        leadingIcon = { Icon(AppIcons.Language, contentDescription = null) },
                                        text = { Text(strings.exportHtml) },
                                        onClick = {
                                            DebugLog.action("editor.menu.export-html")
                                            showEditorMenu = false
                                            val safeTitle = title.ifBlank { "note" }.replace(Regex("[\\/:*?\"<>|]"), "_")
                                            htmlLauncher.launch("yournote_$safeTitle.html")
                                        }
                                    )
                                }
                            }
                        }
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
        // Related notes: offline lexical-overlap suggestions; tap to open.
        if (relatedOpen) {
            DebugLog.dialog("editor.related")
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { relatedOpen = false },
                title = { Text(strings.relatedNotes) },
                text = {
                    if (relatedList.isEmpty()) {
                        Text(strings.relatedEmpty)
                    } else {
                        androidx.compose.foundation.lazy.LazyColumn {
                            items(relatedList.size) { i ->
                                val (n, score) = relatedList[i]
                                val t = runCatching { E2eeManager.decryptText(n.title) }.getOrDefault(n.title)
                        androidx.compose.foundation.layout.Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    DebugLog.action("editor.related-item")
                                    relatedOpen = false
                                    onOpenNoteById(n.id)
                                }
                                .padding(vertical = 8.dp)
                        ) {
                            Text(t.ifBlank { strings.untitledNote }, color = textColor)
                            Text(strings.relatedScore + " " + "%.0f".format(score * 100) + "%", fontSize = 12.sp, color = subtextColor)
                        }
                            }
                        }
                    }
                },
                confirmButton = {
                    androidx.compose.material3.TextButton(onClick = { relatedOpen = false }) {
                        Text(strings.close)
                    }
                }
            )
        }

        // Long-form outline: list every heading in the note; tap to scroll there.
        if (showOutline) {
            val headings = blocks.mapIndexedNotNull { i, b ->
                if (b is Block.Text && b.heading > 0) {
                    val txt = b.value.text.replace(Regex("^#{1,3}\\s+"), "").trim()
                    if (txt.isNotBlank()) Triple(i, b.heading, txt) else null
                } else null
            }
            DebugLog.dialog("editor.outline")
            AlertDialog(
                onDismissRequest = { showOutline = false },
                title = { Text(strings.outlineTitle.format(headings.size)) },
                text = {
                    if (headings.isEmpty()) {
                        Text(strings.outlineEmpty, color = subtextColor)
                    } else {
                        Column(
                            modifier = Modifier
                                .heightIn(max = 420.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            headings.forEach { (idx, lvl, txt) ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            DebugLog.action("editor.outline-item")
                                            showOutline = false
                                            val y = headingOffsets[idx]
                                            if (y != null) {
                                                scope.launch { scrollState.scrollTo(y.toInt()) }
                                            }
                                        }
                                        .padding(vertical = 10.dp, horizontal = 4.dp)
                                ) {
                                    Text(
                                        (if (lvl == 1) "■ " else if (lvl == 2) "▸ " else "· ") + txt,
                                        color = textColor,
                                        style = when (lvl) {
                                            1 -> MaterialTheme.typography.titleMedium
                                            2 -> MaterialTheme.typography.bodyLarge
                                            else -> MaterialTheme.typography.bodyMedium
                                        },
                                        modifier = Modifier.padding(start = ((lvl - 1) * 16).dp)
                                    )
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showOutline = false }) { Text(strings.close) }
                }
            )
        }
        // Reminder date picker (Material 3).
        if (showDatePicker) {
            val dateState = rememberDatePickerState(
                initialSelectedDateMillis = reminderAt?.let { localMillisToUtcDay(it) }
            )
            DatePickerDialog(
                onDismissRequest = { showDatePicker = false },
                confirmButton = {
                    TextButton(onClick = {
                        pickedDateUtc = dateState.selectedDateMillis
                            ?: localMillisToUtcDay(reminderAt ?: System.currentTimeMillis())
                        showDatePicker = false
                        showTimePicker = true
                    }) { Text(strings.reminderPickTime) }
                },
                dismissButton = {
                    TextButton(onClick = { showDatePicker = false }) { Text(strings.cancel) }
                }
            ) {
                DatePicker(state = dateState)
            }
        }
        // Reminder time picker (Material 3).
        if (showTimePicker && pickedDateUtc != null) {
            val timeState = rememberTimePickerState()
            TimePickerDialog(
                onDismissRequest = { showTimePicker = false; pickedDateUtc = null },
                title = { Text(strings.reminderPickTime) },
                confirmButton = {
                    TextButton(onClick = {
                        val utcDay = pickedDateUtc ?: return@TextButton
                        val localDate = LocalDate.ofEpochDay(utcDay / 86_400_000L)
                        val localTime = LocalTime.of(timeState.hour, timeState.minute)
                        val millis = ZonedDateTime.of(localDate, localTime, ZoneId.systemDefault())
                            .toInstant().toEpochMilli()
                        reminderAt = millis
                        onReminderChange(millis)
                        pickedDateUtc = null
                        showTimePicker = false
                    }) { Text(strings.reminderDone) }
                },
                dismissButton = {
                    TextButton(onClick = { showTimePicker = false; pickedDateUtc = null }) { Text(strings.cancel) }
                }
            ) {
                TimePicker(state = timeState)
            }
        }

        // Backlink picker: bottom sheet listing active notes to link to.
        if (linkPickerOpen) {
            LinkNotePicker(
                notes = allNotes,
                onDismiss = { linkPickerOpen = false },
                onSelect = { title -> insertLink(linkPickerBlock, title) },
                strings = strings,
                themeState = themeState
            )
        }

        // Obsidian-style backlinks: notes that link to this note.
        if (backlinksOpen) {
            val backlinkNotes = remember(title, allNotes) { findBacklinks(title, allNotes) }
            // Use the live (unsaved) editor text so mentions update as you type.
            val currentContent = buildContent()
            val unlinkedNotes = remember(title, allNotes, currentContent) {
                findUnlinkedMentions(title, currentContent, allNotes)
            }
            BacklinksSheet(
                backlinks = backlinkNotes,
                unlinked = unlinkedNotes,
                onDismiss = { backlinksOpen = false },
                onOpen = { name ->
                    backlinksOpen = false
                    scope.launch { openBacklink(name) }
                },
                strings = strings,
                themeState = themeState
            )
        }

        // Obsidian graph simplified: ranked list of related notes (direct
        // links/mentions first, then shared third-party links/mentions).
        if (relatedNotesOpen) {
            val currentContent = buildContent()
            val related = remember(title, allNotes, currentContent) {
                findRelatedNotes(title, currentContent, allNotes)
            }
            RelatedNotesSheet(
                related = related,
                onDismiss = { relatedNotesOpen = false },
                onOpen = { name ->
                    relatedNotesOpen = false
                    scope.launch { openBacklink(name) }
                },
                strings = strings,
                themeState = themeState
            )
        }


        // Manual tag editor: add / remove tags for this note. Tags are
        // metadata in their own column, so this never touches the body text.
        if (showEditTagsDialog) {
            EditTagsDialog(
                strings = strings,
                initialTags = displayTags,
                primary = primary,
                subtextColor = subtextColor,
                onDismiss = { showEditTagsDialog = false },
                onConfirm = { newTags ->
                    if (newTags != displayTags) {
                        savedTags = newTags
                        // Persist right away instead of waiting for the
                        // debounced auto-save, so the change survives leaving
                        // the editor immediately.
                        if (noteId > 0) viewModel.setNoteTags(noteId, newTags.joinToString(" "))
                        Toast.makeText(context, strings.autoTagApplied, Toast.LENGTH_SHORT).show()
                    }
                    showEditTagsDialog = false
                }
            )
        }

        // OneNote-style version history: automatic snapshots, tap to restore.
        if (versionHistoryOpen) {
            VersionHistorySheet(
                versions = versions,
                currentContent = blocksToContent(blocks),
                onDismiss = { versionHistoryOpen = false },
                onRestore = { v ->
                    versionHistoryOpen = false
                    pendingRestore = v
                    showRestoreConfirm = true
                },
                strings = strings,
                themeState = themeState
            )
        }
        if (showRestoreConfirm) {
            val v = pendingRestore
            if (v != null) {
                DebugLog.dialog("editor.version-restore")
                AlertDialog(
                    onDismissRequest = { showRestoreConfirm = false },
                    title = { Text(strings.versionRestoreConfirm) },
                    text = { Text(v.title.ifBlank { strings.untitledNote }) },
                    confirmButton = {
                        TextButton(onClick = {
                            showRestoreConfirm = false
                            pendingRestore = null
                            scope.launch {
                                val restored = viewModel.restoreVersion(v)
                                if (restored != null) {
                                    title = restored.title
                                    blocks = parseBlocks(restored.content)
                                    indents = restored.indents
                                    Toast.makeText(context, strings.restored, Toast.LENGTH_SHORT).show()
                                }
                            }
                        }) { Text(strings.versionRestore) }
                    },
                    dismissButton = {
                        TextButton(onClick = { showRestoreConfirm = false }) { Text(strings.cancel) }
                    }
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Title area: hidden while scrolling down through the note body,
            // revealed again when scrolling back near the top.
            AnimatedVisibility(visible = !titleHidden) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp)
                ) {
                    TextField(
                        value = title,
                        onValueChange = {
                            if (it != title) pushHistory()
                            title = it
                        },
                        placeholder = {
                            Text(
                                strings.titlePlaceholder,
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    color = subtextColor,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = (24 * fontScale).sp
                                )
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(titleFocusRequester)
                            .onFocusChanged { if (it.isFocused) focusIndex = -1 },
                        textStyle = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = FontWeight.Bold,
                            color = textColor,
                            fontSize = (24 * fontScale).sp
                        ),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            cursorColor = if (themeState.darkMode) Color.White else primary
                        ),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        keyboardActions = KeyboardActions(
                            onNext = { firstContentFocusRequester.requestFocus() }
                        )
                    )
                    HorizontalDivider(color = subtextColor.copy(alpha = 0.3f))
                    // Tags sit below the title divider, above the body.
                    if (displayTags.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            displayTags.forEach { tag ->
                                Surface(
                                    color = primary.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(50),
                                    contentColor = primary,
                                    modifier = Modifier.clickable {
                                        DebugLog.action("editor.tags")
                                        showEditTagsDialog = true
                                    }
                                ) {
                                    Text(
                                        "#$tag",
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                    }
                    // The guide index carries a sync state. It used to be a
                    // plain "同步状态：…" line inside the body, which looked
                    // like note content; render it as a chip under the tags.
                    if (title.trim() == ImportSources.GUIDE_TOC_TITLE ||
                        title.trim() == ImportSources.GUIDE_TOC_TITLE_EN
                    ) {
                        // State, not a one-shot read: the chip turns into
                        // "update available" once checkForUpdate sees a newer
                        // manifest, and a tap on it syncs right there.
                        var meta by remember(title) {
                            mutableStateOf(ImportSources.readSyncMeta(context, "guide-full"))
                        }
                        var guideBusy by remember(title) { mutableStateOf(false) }
                        val pendingUpdate = meta.state == ImportSources.STATE_NEEDS_UPDATE
                        val synced = meta.lastSyncAt > 0L
                        val highlight = synced || pendingUpdate
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            color = (if (highlight) primary else subtextColor).copy(alpha = 0.14f),
                            shape = RoundedCornerShape(50),
                            contentColor = if (highlight) primary else subtextColor,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                // Always tappable: a tap is "check now", not
                                // "sync only when I already toldyou there is an
                                // update". The old enabled=pendingUpdate guard
                                // made the chip dead in the common case.
                                .clickable(enabled = !guideBusy) {
                                    DebugLog.action("editor.toc-check")
                                    guideBusy = true
                                    scope.launch {
                                        var msg = ""
                                        try {
                                            val zh = resolveStrings(themeState.language) === ChineseStrings
                                            val rec = ImportSources.getImportRecords(context)
                                                .firstOrNull { it.sourceId == "guide-full" }
                                            DebugLog.log("guide", "toc-check stored=${meta.chapterHashes.size} rec=${rec != null}")
                                            // A stale TOC body can slip past the
                                            // hash-set check: meta already lists
                                            // every chapter while the TOC note
                                            // still links an older set.
                                            val tocStale = ImportSources.tocNeedsRebuild(
                                                context, "guide-full", en = !zh
                                            )
                                            // First tap on a never-synced install has
                                            // no chapter hashes to compare, so go
                                            // straight to the pull.
                                            val hasUpdate = if (meta.chapterHashes.isEmpty()) {
                                                true
                                            } else {
                                                // minGap = 0 forces a real manifest
                                                // hit; the default 24-hour
                                                // throttle would answer from cache
                                                // and look like nothing happened.
                                                tocStale || ImportSources.checkForUpdate(
                                                    context, "guide-full", minGapMs = 0L
                                                )
                                            }
                                            DebugLog.log("guide", "toc-check staleToc=$tocStale hasUpdate=$hasUpdate")
                                            msg = when {
                                                rec == null -> strings.importSyncFailed
                                                !hasUpdate -> strings.importSyncUpToDate
                                                else -> when (val out = ImportSources.syncImport(context, rec, zh)) {
                                                    is ImportSources.SyncOutcome.Done -> {
                                                        DebugLog.log("guide", "sync Done updated=${out.updated} added=${out.added} total=${out.total}")
                                                        if (out.added > 0) strings.importSyncAdded.format(out.added)
                                                        else strings.importSyncDone.format(out.updated)
                                                    }
                                                    ImportSources.SyncOutcome.UpToDate -> {
                                                        DebugLog.log("guide", "sync UpToDate")
                                                        strings.importSyncUpToDate
                                                    }
                                                    else -> {
                                                        DebugLog.log("guide", "sync Failed/Locked/Unsupported")
                                                        strings.importSyncFailed
                                                    }
                                                }
                                            }
                                        } catch (e: Exception) {
                                            msg = strings.importSyncFailed
                                        } finally {
                                            meta = ImportSources.readSyncMeta(context, "guide-full")
                                            guideBusy = false
                                            if (msg.isNotEmpty()) {
                                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    }
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(if (highlight) primary else subtextColor)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    when {
                                        guideBusy -> strings.importChecking
                                        pendingUpdate -> strings.importSyncPending
                                        synced -> strings.importSyncLast.format(
                                            ImportSources.formatTime(meta.lastSyncAt)
                                        )
                                        else -> strings.importSyncNever
                                    },
                                    style = MaterialTheme.typography.labelMedium
                                )
                                // Affordance: without a trailing chevron the chip
                                // reads as a status label, not a button.
                                if (!guideBusy) {
                                    Icon(
                                        Icons.Filled.KeyboardArrowRight,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                    // The bundled README / usage guide keeps an import record
                    // too; show the same tap-to-sync chip here, not only on the
                    // import screen. Sync refreshes the in-app bundled text.
                    if (SeedNotes.isSeedTitle(title.trim())) {
                        var readmeMeta by remember(title) {
                            mutableStateOf(
                                ImportSources.readSyncMeta(context, ImportSources.APP_README_ID)
                            )
                        }
                        var readmeBusy by remember(title) { mutableStateOf(false) }
                        val readmeSynced = readmeMeta.lastSyncAt > 0L
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            color = (if (readmeSynced) primary else subtextColor)
                                .copy(alpha = 0.14f),
                            shape = RoundedCornerShape(50),
                            contentColor = if (readmeSynced) primary else subtextColor,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable(enabled = !readmeBusy) {
                                    DebugLog.action("editor.readme-sync")
                                    readmeBusy = true
                                    scope.launch {
                                        var msg = ""
                                        try {
                                            val zh = resolveStrings(themeState.language) === ChineseStrings
                                            val rec = ImportSources.getImportRecords(context)
                                                .firstOrNull { it.sourceId == ImportSources.APP_README_ID }
                                                ?: ImportSources.ImportRecord(
                                                    ImportSources.APP_README_ID, title, title, 0L
                                                )
                                            msg = when (val out = ImportSources.syncImport(context, rec, zh)) {
                                                is ImportSources.SyncOutcome.Done ->
                                                    if (out.added > 0) strings.importSyncAdded.format(out.added)
                                                    else strings.importSyncDone.format(out.updated)
                                                ImportSources.SyncOutcome.UpToDate -> strings.importSyncUpToDate
                                                else -> strings.importSyncFailed
                                            }
                                        } catch (e: Exception) {
                                            msg = strings.importSyncFailed
                                        } finally {
                                            readmeMeta = ImportSources.readSyncMeta(
                                                context, ImportSources.APP_README_ID
                                            )
                                            readmeBusy = false
                                            if (msg.isNotEmpty()) {
                                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    }
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(if (readmeSynced) primary else subtextColor)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    when {
                                        readmeBusy -> strings.importChecking
                                        readmeSynced -> strings.importSyncLast.format(
                                            ImportSources.formatTime(readmeMeta.lastSyncAt)
                                        )
                                        else -> strings.importSyncNever
                                    },
                                    style = MaterialTheme.typography.labelMedium
                                )
                                if (!readmeBusy) {
                                    Icon(
                                        Icons.Filled.KeyboardArrowRight,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .weight(1f)
                    .onGloballyPositioned {
                        if (openFirstFrameAt == 0L) {
                            openFirstFrameAt = System.nanoTime()
                            DebugLog.log(
                                "open",
                                "note=$noteId blocks=${blocks.size} read=$readMode " +
                                    "firstFrameMs=${(openFirstFrameAt - openStartedAt) / 1_000_000}"
                            )
                        }
                        contentTopWindowY = it.positionInWindow().y
                        // Tracked here, not from insets: this is the edge the
                        // caret has to stay above.
                        viewportBottomWindowY = it.boundsInWindow().bottom
                    }
                    .verticalScroll(scrollState)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp)
                ) {
                blocks.forEachIndexed { index, block ->
                    key(index) {
                        when (block) {
                            is Block.Text -> {
                                // READ MODE: clean rendered view, raw markdown
                                // markers stripped, read-only. Long-press to
                                // enter edit mode.
                                if (readMode) {
                                    val raw = block.value.text
                                    // The rendered view now keeps the editor's
                                    // exact characters and metrics. Three things
                                    // used to differ and each one changed the total
                                    // height: markdown prefixes were DELETED here
                                    // (the editor only tints them transparent), TOC
                                    // link rows were shortened to bare titles, and
                                    // a divider was drawn where the editor shows the
                                    // literal "---" line. Any height change shows up
                                    // as the note sliding under the reader when the
                                    // switch flips, most visibly at the bottom of a
                                    // chapter index.
                                    val linkRow = if (block.heading == 0 && block.todoDone == null && !block.quote) {
                                        linkListLinks(raw)
                                    } else null
                                    val display: AnnotatedString = applyParagraphIndents(
                                        withMarkdownDisplay(
                                            withBacklinks(block.value.annotatedString, primary),
                                            primary
                                        ),
                                        indents
                                    )
                                    val currentFindRange = findHits.getOrNull(findCursor)
                                        ?.takeIf { it.first == index && findOpen }
                                        ?.second
                                    val shownText = remember(display, findQuery, findOpen, currentFindRange) {
                                        withSearchHighlight(
                                            display,
                                            if (findOpen) findQuery else "",
                                            primary.copy(alpha = 0.22f),
                                            currentFindRange,
                                            primary.copy(alpha = 0.5f)
                                        )
                                    }
                                    // Metrics are the editor's metrics, value for
                                    // value: heading sizes, bold weight, 16sp body
                                    // on a 28dp line box, and the same row padding.
                                    val readStyle = when (block.heading) {
                                        1 -> MaterialTheme.typography.headlineSmall.copy(
                                            color = textColor,
                                            fontWeight = FontWeight.Bold,
                                            lineHeight = (32 * fontScale).sp
                                        )
                                        2 -> MaterialTheme.typography.titleLarge.copy(
                                            color = textColor,
                                            fontWeight = FontWeight.Bold,
                                            lineHeight = (30 * fontScale).sp
                                        )
                                        3 -> MaterialTheme.typography.titleMedium.copy(
                                            color = textColor,
                                            fontWeight = FontWeight.Bold,
                                            lineHeight = (28 * fontScale).sp
                                        )
                                        else -> MaterialTheme.typography.bodyLarge.copy(
                                            color = textColor,
                                            fontSize = (16 * fontScale).sp,
                                            lineHeight = (28 * fontScale).sp
                                        )
                                    }
                                    var readLayout by remember { mutableStateOf<TextLayoutResult?>(null) }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .then(
                                                when {
                                                    block.heading > 0 ->
                                                        Modifier.padding(top = 10.dp, bottom = 4.dp)
                                                    block.bullet ->
                                                        Modifier.padding(start = 16.dp)
                                                    else -> Modifier
                                                }
                                            )
                                            .bringIntoViewRequester(
                                                findBlockIntoView.getOrPut(index) { BringIntoViewRequester() }
                                            )
                                            .onGloballyPositioned {
                                                blockWindowY[index] = it.positionInWindow().y.toInt()
                                            },
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        if (block.bullet && linkRow == null) {
                                            Text(
                                                "•",
                                                color = subtextColor,
                                                modifier = Modifier.padding(start = 4.dp, end = 6.dp, top = 4.dp)
                                            )
                                        }
                                        if (block.todoDone != null) {
                                            Box(
                                                modifier = Modifier.padding(top = 2.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Checkbox(
                                                    checked = block.todoDone ?: false,
                                                    onCheckedChange = { toggleTodo(index, it) },
                                                    colors = CheckboxDefaults.colors(
                                                        checkedColor = primary,
                                                        uncheckedColor = subtextColor
                                                    )
                                                )
                                            }
                                            Spacer(Modifier.width(2.dp))
                                        }
                                        Text(
                                            text = shownText,
                                            style = readStyle,
                                            onTextLayout = {
                                                readLayout = it
                                                readBlockLayouts[index] = it
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                // Quote tint is painted behind the
                                                // text: the editor has no such inset,
                                                // and any inset here is a height the
                                                // two modes disagree on.
                                                .then(
                                                    if (block.quote) {
                                                        Modifier.drawBehind {
                                                            drawRect(subtextColor.copy(alpha = 0.08f))
                                                        }
                                                    } else Modifier
                                                )
                                                .pointerInput(raw) {
                                                    detectTapGestures { pos ->
                                                        val layout = readLayout ?: return@detectTapGestures
                                                        val offset = layout.getOffsetForPosition(pos)
                                                        val name = backlinkAt(raw, offset)
                                                        if (name != null) {
                                                            scope.launch { openBacklink(name) }
                                                        }
                                                    }
                                                }
                                        )
                                    }
                                                                } else {
                                // To-do blocks: the ☐/☑ prefix is lifted out of
                                // the editable text into a tappable checkbox on
                                // the leading edge (OneNote-style checklist).
                                val todo = block.todoDone
                                val todoToggle: (@Composable (Boolean) -> Unit)? = if (todo != null) {
                                    { checked ->
                                        Checkbox(
                                            checked = checked,
                                            onCheckedChange = { toggleTodo(index, it) },
                                            colors = CheckboxDefaults.colors(
                                                checkedColor = primary,
                                                uncheckedColor = subtextColor
                                            )
                                        )
                                    }
                                } else null
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(
                                            when {
                                                block.heading > 0 ->
                                                    Modifier.padding(top = 10.dp, bottom = 4.dp)
                                                block.bullet ->
                                                    Modifier.padding(start = 16.dp)
                                                else -> Modifier
                                            }
                                        )
                                        .onGloballyPositioned { coords ->
                                            if (block.heading > 0) {
                                                headingOffsets[index] = coords.positionInParent().y
                                            }
                                        },
                                    verticalAlignment = Alignment.Top
                                ) {
                                    if (block.bullet && linkListLinks(block.value.text) == null) {
                                        Text(
                                            "•",
                                            color = subtextColor,
                                            modifier = Modifier.padding(start = 4.dp, end = 6.dp, top = 4.dp)
                                        )
                                    }
                                    if (todoToggle != null) {
                                        Box(
                                            modifier = Modifier.padding(top = 2.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            todoToggle(todo ?: false)
                                        }
                                        Spacer(Modifier.width(2.dp))
                                    }
                                    Box(modifier = Modifier.weight(1f)) {
                                // Display layer: backlink decoration ([[note]]
                                // renders as a tappable link) + render-level
                                // paragraph indent (wrapped lines align). Both
                                // only affect the displayed copy; the stored
                                // text keeps literal markers and line breaks;
                                // nothing is stripped from the typed body.
                                val styledValue = remember(block.value, indents) {
                                    val decorated = withMarkdownDisplay(
                                        withBacklinks(block.value.annotatedString, primary),
                                        primary
                                    )
                                    TextFieldValue(
                                        applyParagraphIndents(decorated, indents),
                                        selection = block.value.selection
                                    )
                                }
                                BasicTextField(
                                value = styledValue,
                                onValueChange = { updateTextBlock(index, it) },
                                onTextLayout = { layout ->
                                    try {
                                        blockLayouts[index] = layout
                                    } catch (e: Exception) {
                                        DebugLog.log("textlayout", "err idx=$index ${e.javaClass.simpleName}")
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(
                                        if (index == 0) {
                                            Modifier.focusRequester(firstContentFocusRequester)
                                        } else {
                                            Modifier.focusRequester(blockFocusRequesters[index])
                                        }
                                    )
                                    .onGloballyPositioned { blockWindowY[index] = it.positionInWindow().y.toInt() }
                                    .onFocusChanged {
                                        if (it.isFocused) {
                                            focusIndex = index
                                            lastTextIndex = index
                                        }
                                    }
                                    // Backspace at the very start of a non-first
                                    // block merges it into the previous one, so an
                                    // emptied paragraph / blank row can be deleted
                                    // instead of staying stuck.
                                    .onPreviewKeyEvent { event ->
                                        if (event.type == KeyEventType.KeyDown &&
                                            event.key == Key.Backspace && index > 0
                                        ) {
                                            val sel = block.value.selection
                                            if (sel.min == 0 && sel.max == 0) {
                                                mergeBlockIntoPrevious(index)
                                                return@onPreviewKeyEvent true
                                            }
                                        }
                                        false
                                    }
                                    // While the keyboard is up, a vertical drag on
                                    // the text field must scroll the note instead
                                    // of being swallowed by the field's caret
                                    // gesture. Taps are untouched (no down consume).
                                    .pointerInput(imeOpen) {
                                        if (imeOpen) {
                                            try {
                                                detectVerticalDragGestures { change, dragAmount ->
                                                    change.consume()
                                                    scrollState.dispatchRawDelta(-dragAmount)
                                                }
                                            } catch (e: Exception) {
                                                DebugLog.log("drag", "err idx=$index ${e.javaClass.simpleName}: ${e.message}")
                                            }
                                        }
                                    }
                                    // Tap on a [[backlink]]: jump to the linked
                                    // note instead of placing the caret. The
                                    // field's own caret gesture would swallow the
                                    // tap, so we observe the down even when
                                    // consumed (requireUnconsumed=false) and
                                    // consume it ourselves only when it lands on
                                    // a link.
                                    .pointerInput(block.value.text) {
                                        awaitEachGesture {
                                            val down = try {
                                                awaitFirstDown(requireUnconsumed = false)
                                            } catch (e: Exception) {
                                                return@awaitEachGesture
                                            }
                                            val layout = blockLayouts.getOrNull(index)
                                            val target = if (layout != null) {
                                                val textOffset = try {
                                                    layout.getOffsetForPosition(down.position)
                                                } catch (e: Exception) {
                                                    -1
                                                }
                                                if (textOffset >= 0) backlinkAt(block.value.text, textOffset) else null
                                            } else null
                                            if (target == null) return@awaitEachGesture

                                            // Navigation used to fire on the down event,
                                            // so any scroll that began on a link row
                                            // jumped away before the finger moved. Wait
                                            // for the lift instead: a pointer that
                                            // travels past touch slop is a scroll, and
                                            // the link must be dropped. Final pass is
                                            // used because the field consumes the down
                                            // and main pass with it.
                                            val slop = viewConfiguration.touchSlop
                                            val pressedAt = System.currentTimeMillis()
                                            var lifted = false
                                            while (true) {
                                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                                if (!change.pressed) {
                                                    lifted = true
                                                    // Consume the lift at the earliest pass so the
                                                    // text field never places a caret: doing it
                                                    // later let the field run its own tap gesture,
                                                    // which shifted the row and rewrote the block.
                                                    change.consume()
                                                    break
                                                }
                                                if ((change.position - down.position).getDistance() > slop) break
                                            }
                                            if (!lifted) return@awaitEachGesture
                                            // A finger held still for a while is the
                                            // start of a selection or a long press,
                                            // not a tap on the link.
                                            if (System.currentTimeMillis() - pressedAt > 600) {
                                                return@awaitEachGesture
                                            }
                                            focusManager.clearFocus()
                                            keyboardController?.hide()
                                            openBacklink(target)
                                        }
                                    }
                                    // Tab inserts 4 spaces at the caret instead of
                                    // moving focus — convenient for Python code.
                                    .onPreviewKeyEvent { event ->
                                        if (event.type == KeyEventType.KeyDown && event.key == Key.Tab) {
                                            val t = block.value
                                            val sel = t.selection
                                            val start = sel.min
                                            val end = sel.max
                                            val ann = t.annotatedString
                                            val padding = " ".repeat(INDENT_SPACES)
                                            val newAnn = buildAnnotatedString {
                                                append(ann.subSequence(0, start))
                                                append(padding)
                                                append(ann.subSequence(end, ann.length))
                                            }
                                            pushHistory()
                                            blocks = blocks.toMutableList().apply {
                                                this[index] = Block.Text(
                                                    TextFieldValue(newAnn, selection = TextRange(start + INDENT_SPACES)),
                                                    todoDone = block.todoDone,
                                                    heading = block.heading,
                                                    bullet = block.bullet,
                                                    quote = block.quote,
                                                    divider = block.divider
                                                )
                                            }
                                            true
                                        } else {
                                            false
                                        }
                                    }
                                    // NOTE: a second detectTapGestures handler used to
                                    // live here and resolved [[links]] again, so one
                                    // tap fired openBacklink twice (two DB lookups, two
                                    // navigations). The link tap is handled by the
                                    // awaitEachGesture above only.
                                    ,
                                textStyle = when (block.heading) {
                                    1 -> MaterialTheme.typography.headlineSmall.copy(
                                        color = textColor,
                                        fontWeight = FontWeight.Bold,
                                        lineHeight = (32 * fontScale).sp
                                    )
                                    2 -> MaterialTheme.typography.titleLarge.copy(
                                        color = textColor,
                                        fontWeight = FontWeight.Bold,
                                        lineHeight = (30 * fontScale).sp
                                    )
                                    3 -> MaterialTheme.typography.titleMedium.copy(
                                        color = textColor,
                                        fontWeight = FontWeight.Bold,
                                        lineHeight = (28 * fontScale).sp
                                    )
                                    else -> MaterialTheme.typography.bodyLarge.copy(
                                        color = textColor,
                                        fontSize = (16 * fontScale).sp,
                                        lineHeight = (28 * fontScale).sp
                                    )
                                },
                                cursorBrush = SolidColor(if (themeState.darkMode) Color.White else primary),
                                decorationBox = { innerTextField ->
                                    Box {
                                        if (showPlaceholder(blocks, index)) {
                                            Text(
                                                strings.contentPlaceholder,
                                                style = MaterialTheme.typography.bodyLarge.copy(
                                                    color = subtextColor,
                                                    fontSize = (16 * fontScale).sp
                                                )
                                            )
                                        }
                                        innerTextField()
                                    }
                                }
                            )
                                }
                                }
                                }
                            }
                            is Block.Image -> Box {
                                InlineImageBlock(
                                    fileName = block.fileName,
                                    context = context,
                                    contentDescription = strings.image,
                                    strings = strings,
                                    onOpen = { viewerImage = block.fileName },
                                    onDelete = { pendingDeleteImage = index to block.fileName }
                                )
                            }
                            is Block.Audio -> Box {
                                InlineAudioBlock(
                                    fileName = block.fileName,
                                    durationSec = block.durationSec,
                                    playing = playingAudio == block.fileName,
                                    strings = strings,
                                    textColor = textColor,
                                    subtextColor = subtextColor,
                                    primary = primary,
                                    onToggle = { toggleAudioPlay(block.fileName) },
                                    onDelete = { pendingDeleteAudio = index to block.fileName }
                                )
                            }
                        }
                    }
                }
            }
            }

            // Voice-note recording bar: shown while the recorder is running,
            // directly above the command bar / keyboard.
            if (showRecordingBar) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (themeState.darkMode) Color(0xFF3A2E2E) else Color(0xFFFFEDED))
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier
                            .size(10.dp)
                            .background(Color.Red, CircleShape)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        strings.recording,
                        color = if (themeState.darkMode) Color(0xFFFFB4B4) else Color(0xFFB3261E),
                        style = MaterialTheme.typography.labelLarge
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        AudioStore.formatDuration(recordingSec),
                        color = textColor,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { stopRecordingAndInsert() }) {
                        Text(strings.stop, color = Color.Red)
                    }
                    IconButton(onClick = { cancelRecording() }) {
                        Icon(Icons.Filled.Close, contentDescription = strings.cancel, tint = subtextColor)
                    }
                }
            }

            // OneNote-style bottom command bar: insert image, inline formats and
            // list / to-do markers. The outer Box consumes IME insets, so this
            // bar rests directly above the soft keyboard while it is open.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(bgColor)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // The mic hides together with the voice-to-text switch: with it
                // off, recording only produces an audio block nobody asked to
                // transcribe, so the button is not worth its slot. Keep it while
                // a recording is already running, otherwise it could not be stopped.
                if (themeState.voiceTranscribeEnabled || recorder.isRecording) {
                    EditorCommandButton(
                        icon = AppIcons.Mic,
                        description = strings.recordNote,
                        tint = if (recorder.isRecording) Color.Red else primary,
                        onClick = { if (recorder.isRecording) stopRecordingAndInsert() else onRecordClick() }
                    )
                }
                EditorCommandButton(
                    icon = AppIcons.Camera,
                    description = strings.takePhoto,
                    tint = primary,
                    onClick = { launchCamera() }
                )
                EditorCommandButton(
                    icon = AppIcons.Image,
                    description = strings.addImage,
                    tint = primary,
                    onClick = { launchImagePicker() }
                )
                Spacer(Modifier.width(6.dp))
                EditorCommandButton(
                    icon = AppIcons.Link,
                    description = strings.linkToNote,
                    tint = primary,
                    onClick = {
                        linkPickerBlock = lastTextIndex.coerceAtLeast(0)
                        linkPickerOpen = true
                    }
                )
                EditorCommandButton(
                    icon = AppIcons.FormatBold,
                    description = strings.bold,
                    tint = primary,
                    onClick = { applyFormat(FormatStyle.Bold) }
                )
                EditorCommandButton(
                    icon = AppIcons.FormatItalic,
                    description = strings.italic,
                    tint = primary,
                    onClick = { applyFormat(FormatStyle.Italic) }
                )
                EditorCommandButton(
                    icon = AppIcons.FormatStrikethrough,
                    description = strings.strikethrough,
                    tint = primary,
                    onClick = { applyFormat(FormatStyle.Strikethrough) }
                )
                Spacer(Modifier.width(6.dp))
                EditorCommandButton(
                    icon = AppIcons.CheckBox,
                    description = strings.todoList,
                    tint = primary,
                    onClick = { applyLinePrefix(LinePrefix.TODO) }
                )
                EditorCommandButton(
                    icon = AppIcons.FormatListBulleted,
                    description = strings.bulletList,
                    tint = primary,
                    onClick = { applyLinePrefix(LinePrefix.BULLET) }
                )
                EditorCommandButton(
                    icon = AppIcons.FormatListNumbered,
                    description = strings.numberedList,
                    tint = primary,
                    onClick = { applyLinePrefix(LinePrefix.NUMBER) }
                )
                EditorCommandButton(
                    icon = AppIcons.FormatIndentIncrease,
                    description = strings.indent,
                    tint = primary,
                    onClick = { applyIndentNote(true) }
                )
                EditorCommandButton(
                    icon = AppIcons.FormatIndentDecrease,
                    description = strings.indentDecrease,
                    tint = primary,
                    onClick = { applyIndentNote(false) }
                )
            }

            // Full-screen image viewer
            viewerImage?.let { name ->
                Dialog(
                    onDismissRequest = { viewerImage = null },
                    properties = DialogProperties(usePlatformDefaultWidth = false)
                ) {
                    val full = remember(name) { ImageStore.loadFull(ImageStore.imageFile(context, name)) }
                    if (full != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black)
                                .clickable { DebugLog.action("editor.image-viewer-close"); viewerImage = null },
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                bitmap = full.asImageBitmap(),
                                contentDescription = strings.image,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(8.dp)
                            )
                        }
                    }
                }
            }

            // Delete-image confirmation (the × icon on a picture asks first).
            pendingDeleteImage?.let { (deleteIdx, deleteName) ->
                DebugLog.dialog("editor.delete-image")
                AlertDialog(
                    onDismissRequest = { pendingDeleteImage = null },
                    title = { Text(strings.deleteImageTitle) },
                    text = { Text(strings.deleteImageConfirm) },
                    confirmButton = {
                        TextButton(onClick = {
                            pendingDeleteImage = null
                            removeImageBlock(deleteIdx, deleteName)
                        }) {
                            Text(strings.delete, color = Color.Red)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { pendingDeleteImage = null }) {
                            Text(strings.cancel)
                        }
                    }
                )
            }

            // Delete-recording confirmation.
            pendingDeleteAudio?.let { (deleteIdx, deleteName) ->
                DebugLog.dialog("editor.delete-audio")
                AlertDialog(
                    onDismissRequest = { pendingDeleteAudio = null },
                    title = { Text(strings.deleteAudioTitle) },
                    text = { Text(strings.deleteAudioConfirm) },
                    confirmButton = {
                        TextButton(onClick = {
                            pendingDeleteAudio = null
                            removeAudioBlock(deleteIdx, deleteName)
                        }) {
                            Text(strings.delete, color = Color.Red)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { pendingDeleteAudio = null }) {
                            Text(strings.cancel)
                        }
                    }
                )
            }

            // Bottom status bar: auto-save indicator removed (save happens
            // silently in the background).
        }
    }
    }
}

/**
 * Render-level paragraph indentation: returns an annotated string that is
 * textually identical to [ann] but carries a ParagraphStyle (TextIndent) per
 * paragraph, so soft-wrapped continuation lines stay aligned with their
 * paragraph. [indents] is a ';'-separated list of leading-space counts per
 * paragraph. The stored text keeps its original line breaks (auto-wrap is
 * preserved — nothing is hard-wrapped).
 */
private fun applyParagraphIndents(ann: AnnotatedString, indents: String): AnnotatedString {
    val text = ann.text
    if (text.isEmpty() || indents.isBlank()) return ann
    val levels = indents.split(';').mapNotNull { it.trim().toIntOrNull() }
    if (levels.isEmpty() || levels.all { it <= 0 }) return ann
    val ranges = paragraphRanges(text)
    if (ranges.isEmpty()) return ann
    return buildAnnotatedString {
        append(text)
        for (span in ann.spanStyles) addStyle(span.item, span.start, span.end)
        for ((idx, r) in ranges.withIndex()) {
            val n = levels.getOrElse(idx) { 0 }
            if (n > 0) {
                addStyle(
                    ParagraphStyle(textIndent = TextIndent(n.em, n.em)),
                    r.first, r.last
                )
            }
        }
    }
}


/** One compact icon button in the editor's bottom command bar. */
@Composable
private fun EditorCommandButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    tint: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable {
                // Fixed UI label of this button (record, bold, indent, ...),
                // never note content: see DebugLog.action.
                DebugLog.action("editor.cmd:$description")
                onClick()
            }
            .padding(horizontal = 9.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(23.dp))
    }
}



/** Paints every [query] match in a read-only annotated body; the hit the user
 *  is currently on gets a stronger tint. Search hits are computed on the
 *  displayed text, so indents and hidden markdown prefixes cannot shift them. */
internal fun withSearchHighlight(
    base: AnnotatedString,
    query: String,
    other: Color,
    currentRange: IntRange? = null,
    currentColor: Color? = null
): AnnotatedString {
    if (query.isBlank()) return base
    val matches = findMatches(base.text, query)
    if (matches.isEmpty()) return base
    return buildAnnotatedString {
        append(base)
        matches.forEach { r ->
            val isCurrent = currentRange != null && r.first == currentRange.first
            addStyle(
                SpanStyle(background = if (isCurrent && currentColor != null) currentColor else other),
                r.first,
                r.last + 1
            )
        }
    }
}
