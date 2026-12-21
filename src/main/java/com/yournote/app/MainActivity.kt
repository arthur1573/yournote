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

// ─── Theme Colors ───────────────────────────────────────────
val AppPrimary = Color(0xFF2E7D32)
val AppPrimaryDark = Color(0xFF1B5E20)
val AppAccent = Color(0xFFFFC107)

// ─── Reminder helpers ────────────────────────────────────────
/** "2026-09-15 09:30" style display for a reminder timestamp. */
@android.annotation.SuppressLint("NewApi")
fun formatReminderTime(millis: Long): String =
    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
        .format(ZonedDateTime.ofInstant(Instant.ofEpochMilli(millis), ZoneId.systemDefault()))

/** Local-time epoch millis → UTC midnight millis of the same calendar day
 *  (what Material 3's DatePicker returns for a chosen date). */
@android.annotation.SuppressLint("NewApi")
fun localMillisToUtcDay(millis: Long): Long {
    val localDate = ZonedDateTime.ofInstant(Instant.ofEpochMilli(millis), ZoneId.systemDefault()).toLocalDate()
    return localDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
}

// ─── Theme color presets ──────────────────────────────────────
data class ThemeColorOption(
    val key: String,
    val primary: Color,
    val accent: Color
)

val ThemeColorOptions = listOf(
    ThemeColorOption("green", Color(0xFF2E7D32), Color(0xFFFFC107)),
    ThemeColorOption("blue", Color(0xFF1565C0), Color(0xFF4FC3F7)),
    ThemeColorOption("purple", Color(0xFF6A1B9A), Color(0xFFCE93D8)),
    ThemeColorOption("orange", Color(0xFFE65100), Color(0xFFFFB74D)),
    ThemeColorOption("red", Color(0xFFC62828), Color(0xFFEF9A9A)),
    ThemeColorOption("teal", Color(0xFF00695C), Color(0xFF80CBC4)),
    ThemeColorOption("pink", Color(0xFFAD1457), Color(0xFFF48FB1)),
    ThemeColorOption("indigo", Color(0xFF283593), Color(0xFF9FA8DA)),
)

fun themeColorOf(key: String): ThemeColorOption =
    ThemeColorOptions.firstOrNull { it.key == key } ?: ThemeColorOptions[0]

fun colorLabel(strings: Strings, key: String): String = when (key) {
    "blue" -> strings.colorBlue
    "purple" -> strings.colorPurple
    "orange" -> strings.colorOrange
    "red" -> strings.colorRed
    "teal" -> strings.colorTeal
    "pink" -> strings.colorPink
    "indigo" -> strings.colorIndigo
    else -> strings.colorGreen
}

// Light theme
val LightBg = Color(0xFFF5F5F0)
val LightSurface = Color(0xFFFFFFFF)
val LightCard = Color(0xFFFFFDE7)
val LightText = Color(0xFF212121)
val LightSubtext = Color(0xFF757575)

// Dark theme (inspired by OneNote dark + Jupyter terminal)
val DarkBg = Color(0xFF1A1A2E)
val DarkSurface = Color(0xFF16213E)
val DarkCard = Color(0xFF0F3460)
val DarkText = Color(0xFFE8E8E8)
val DarkSubtext = Color(0xFFA0A0A0)

// ─── Settings Manager ────────────────────────────────────────
/**
 * Secondary actions of the note page. Each one stays out of the editor's ⋮
 * menu until the matching switch in Settings is on, so the menu only carries
 * what the user actually uses.
 */
/** Process-scoped flag: the cold-start auto sync runs once per app launch, not
 *  every time the home destination is recomposed after returning from the editor. */
private object HomeAutoSync { @Volatile var done = false }

object EditorTools {
    const val PDF = "pdf"
    const val HISTORY = "history"
    const val RELATED = "related"
    const val OUTLINE = "outline"
    const val TAGS = "tags"
    const val READ_ALOUD = "read_aloud"
    const val BACKLINKS = "backlinks"
    const val PALETTE = "palette"
    const val EXPORT = "export"
    val ALL = listOf(PDF, HISTORY, RELATED, OUTLINE, TAGS, READ_ALOUD, BACKLINKS, PALETTE, EXPORT)
}

class SettingsManager(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("yournote_settings", Context.MODE_PRIVATE)

    var darkMode: Boolean
        get() = prefs.getBoolean("dark_mode", false)
        set(value) = prefs.edit().putBoolean("dark_mode", value).apply()

    var fontSize: Float
        get() = prefs.getFloat("font_size", 1.0f)
        set(value) = prefs.edit().putFloat("font_size", value).apply()

    var language: String
        get() = prefs.getString("language", "system") ?: "system"
        set(value) = prefs.edit().putString("language", value).apply()

    var themeColor: String
        get() = prefs.getString("theme_color", "green") ?: "green"
        set(value) = prefs.edit().putString("theme_color", value).apply()

    // Note list ordering: "created" (default) or "updated".
    var sortOrder: String
        get() = prefs.getString("sort_order", "created") ?: "created"
        set(value) = prefs.edit().putString("sort_order", value).apply()

    // Debug mode: record editor actions (focus/keyboard/scroll/taps) into a
    // log file in Downloads so the user can always view/upload it. On by
    // default — the log is a local file the user can delete anytime.
    var debugMode: Boolean
        get() = prefs.getBoolean("debug_mode", true)
        set(value) = prefs.edit().putBoolean("debug_mode", value).apply()

    // Quick note (OneNote Quick Note style): a persistent notification with a
    // remote-input action for jotting a note from anywhere. Off by default.
    var quickNoteEnabled: Boolean
        get() = prefs.getBoolean("quick_note_enabled", false)
        set(value) = prefs.edit().putBoolean("quick_note_enabled", value).apply()

    // Daily note (Obsidian-style dated note entry in the home menu). Off by
    // default — opt in from Settings; hidden from the home menu when off.
    var dailyNoteEnabled: Boolean
        get() = prefs.getBoolean("daily_note_enabled", false)
        set(value) = prefs.edit().putBoolean("daily_note_enabled", value).apply()

    // Note-page menu switches: one boolean per EditorTools id, all off by
    // default. Read and written through EditorTools.ALL so the settings rows
    // and the editor menu can never drift apart.
    fun editorToolEnabled(id: String): Boolean =
        prefs.getBoolean("editor_tool_$id", false)

    fun setEditorToolEnabled(id: String, enabled: Boolean) =
        prefs.edit().putBoolean("editor_tool_$id", enabled).apply()

    // Voice-to-text for recordings. Off by default: transcription binds the
    // system speech recognizer every time a recording stops, so it stays out
    // of the way unless the user asks for it.
    var voiceTranscribeEnabled: Boolean
        get() = prefs.getBoolean("voice_transcribe_enabled", false)
        set(value) = prefs.edit().putBoolean("voice_transcribe_enabled", value).apply()

    // Improvement program: opt-in anonymous usage summary, once a day. Off by
    // default — nothing is sent until the user turns this on, and turning it
    // off wipes the local counters.
    var usageStatsEnabled: Boolean
        get() = prefs.getBoolean("usage_stats_enabled", false)
        set(value) = prefs.edit().putBoolean("usage_stats_enabled", value).apply()

    // GitHub relay: when github.com is unreachable, every GitHub call goes
    // through the Pages function instead. Off by default — with it on, the
    // token passes Cloudflare on its way to GitHub.
    var ghProxyEnabled: Boolean
        get() = prefs.getBoolean("gh_proxy_enabled", false)
        set(value) = prefs.edit().putBoolean("gh_proxy_enabled", value).apply()

    // Last upload links, persisted so the Settings page keeps showing them.
    var lastLogLink: String?
        get() = prefs.getString("last_log_link", null)
        set(value) = prefs.edit().putString("last_log_link", value).apply()

    var lastFeedbackLink: String?
        get() = prefs.getString("last_feedback_link", null)
        set(value) = prefs.edit().putString("last_feedback_link", value).apply()

    // Optional biometric app lock: when enabled the app shows a fingerprint /
    // face unlock screen at launch (Settings -> App lock).
    var appLockEnabled: Boolean
        get() = prefs.getBoolean("app_lock_enabled", false)
        set(value) = prefs.edit().putBoolean("app_lock_enabled", value).apply()

    // Session snapshot (Obsidian Workspace-style): last opened note and the
    // scroll positions of the note list and the editor, so a cold start can
    // restore exactly where the user left off.
    var lastNoteId: Long
        get() = prefs.getLong("last_note_id", 0)
        set(value) = prefs.edit().putLong("last_note_id", value).apply()

    var listScrollIndex: Int
        get() = prefs.getInt("list_scroll_index", 0)
        set(value) = prefs.edit().putInt("list_scroll_index", value).apply()

    var listScrollOffset: Int
        get() = prefs.getInt("list_scroll_offset", 0)
        set(value) = prefs.edit().putInt("list_scroll_offset", value).apply()

    var editScroll: Int
        get() = prefs.getInt("edit_scroll", 0)
        set(value) = prefs.edit().putInt("edit_scroll", value).apply()

    /** Which note [editScroll] was recorded in. A global single offset made
     *  every jump land at the previous note's scroll position. */
    var editScrollNoteId: Long
        get() = prefs.getLong("edit_scroll_note", -1L)
        set(value) = prefs.edit().putLong("edit_scroll_note", value).apply()

    /** Set right before an in-app jump ([[link]] / note list) so the target
     *  note always opens at its first line, not at a remembered offset. */
    var openNoteAtTop: Boolean
        get() = prefs.getBoolean("open_note_at_top", false)
        set(value) = prefs.edit().putBoolean("open_note_at_top", value).apply()

    /** Set right before an in-note jump ([[link]]): the target note opens in
     *  the lightweight rendered view. Building one editable text field per
     *  paragraph (370+ on imported chapters) is what made link jumps stall. */
    var openNoteInReadMode: Boolean
        get() = prefs.getBoolean("open_note_read_mode", false)
        set(value) = prefs.edit().putBoolean("open_note_read_mode", value).apply()

    /** View/edit choice remembered per note; null when the user never chose. */
    fun storedReadMode(noteId: Int): Boolean? {
        if (noteId <= 0) return null
        val key = "note_read_mode_$noteId"
        return if (prefs.contains(key)) prefs.getBoolean(key, false) else null
    }

    fun storeReadMode(noteId: Int, readMode: Boolean) {
        if (noteId <= 0) return
        prefs.edit().putBoolean("note_read_mode_$noteId", readMode).apply()
    }

}

// ─── App Theme State ─────────────────────────────────────────
class AppThemeState(settings: SettingsManager) {
    var darkMode by mutableStateOf(settings.darkMode)
    var fontSize by mutableStateOf(settings.fontSize)
    var language by mutableStateOf(settings.language)
    var themeColor by mutableStateOf(settings.themeColor)
    var sortOrder by mutableStateOf(settings.sortOrder)
    var debugMode by mutableStateOf(settings.debugMode)
    var quickNoteEnabled by mutableStateOf(settings.quickNoteEnabled)
    var dailyNoteEnabled by mutableStateOf(settings.dailyNoteEnabled)
    var voiceTranscribeEnabled by mutableStateOf(settings.voiceTranscribeEnabled)
    var usageStatsEnabled by mutableStateOf(settings.usageStatsEnabled)
    var ghProxyEnabled by mutableStateOf(settings.ghProxyEnabled)
    var appLockEnabled by mutableStateOf(settings.appLockEnabled)

    // Nine switches behind one observable map: flipping any of them recomposes
    // both the settings row and the editor menu entry that read the same key.
    val editorTools = mutableStateMapOf<String, Boolean>().apply {
        EditorTools.ALL.forEach { put(it, settings.editorToolEnabled(it)) }
    }
}

/**
 * Copies persisted settings into the observable state. Used after an account
 * snapshot is applied, so restored settings take effect at once instead of
 * after the next cold start.
 */
private fun applySettingsToTheme(
    themeState: AppThemeState,
    sm: SettingsManager,
    context: Context,
) {
    themeState.darkMode = sm.darkMode
    themeState.fontSize = sm.fontSize
    themeState.language = sm.language
    themeState.themeColor = sm.themeColor
    themeState.sortOrder = sm.sortOrder
    themeState.debugMode = sm.debugMode
    themeState.quickNoteEnabled = sm.quickNoteEnabled
    themeState.dailyNoteEnabled = sm.dailyNoteEnabled
    themeState.voiceTranscribeEnabled = sm.voiceTranscribeEnabled
    themeState.usageStatsEnabled = sm.usageStatsEnabled
    themeState.ghProxyEnabled = sm.ghProxyEnabled
    themeState.appLockEnabled = sm.appLockEnabled
    EditorTools.ALL.forEach { themeState.editorTools[it] = sm.editorToolEnabled(it) }
    // The relay switch decides which host every GitHub call uses.
    GhNet.init(context)
}

// ─── Main Activity ────────────────────────────────────────────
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
        // First run: seed the vault with the README note and the usage guide.
        // On later launches, refresh the seeded notes in place so existing
        // users see the latest README / guide text without reinstalling.
        lifecycleScope.launch {
            SeedNotes.ensureSeeded(this@MainActivity)
            SeedNotes.sync(this@MainActivity)
            SeedNotes.ensureImportedRecord(this@MainActivity)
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
                            GitHubNotes.localSha(n) != remote -> n.id
                            else -> null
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
                        val missing = remoteIndex.entries
                            .filter { e ->
                                val uuid = SyncIndex.uuidOf(e.key)
                                e.key !in localPaths &&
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
                                if (ok) SyncIndex.save(context, SyncIndex.load(context) - path)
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
                                        SyncIndex.save(context, SyncIndex.load(context) - paths.toSet())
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

// ─── Note content blocks (text + inline images + audio) ─────────
internal sealed interface Block {
    /** [todoDone] == null → plain paragraph; false → "☐ " open to-do;
     *  true → "☑ " checked to-do (rendered as a tappable checkbox).
     *  [heading] 0 = body, 1/2/3 = markdown # / ## / ### size.
     *  [bullet] true → markdown list item ("- " / "1. " shown as •). */
    data class Text(
        val value: TextFieldValue,
        val todoDone: Boolean? = null,
        val heading: Int = 0,
        val bullet: Boolean = false,
        val quote: Boolean = false,
        val divider: Boolean = false,
        /** Exact body substring this block was parsed from; null once edited. */
        val source: String? = null,
        /** Text the block held when parsed - a match means it was not edited. */
        val sourceText: String? = null,
        /** Separator that followed this block in the body (usually "\n"). */
        val trail: String = ""
    ) : Block
    data class Image(val fileName: String) : Block
    data class Audio(val fileName: String, val durationSec: Int) : Block
}

// Editor snapshot for undo/redo (title + content blocks).
private data class EditorSnapshot(val title: String, val blocks: List<Block>, val indents: String)

/** How one editable line renders: markdown heading level, list item, quote.
 *  Derived from the text itself on every write, so a caret-only change cannot
 *  silently demote a heading to body text or drop a bullet. */
internal data class LineRole(val heading: Int, val bullet: Boolean, val quote: Boolean)

/**
 * Whether the "start typing" placeholder may stand in for the block at [index].
 * It only appears for a truly empty note: if any later block holds real text,
 * leading blank lines must not hide the paragraphs that follow them.
 */
internal fun showPlaceholder(blocks: List<Block>, index: Int): Boolean {
    if (index != 0) return false
    if (blocks.any { it is Block.Text && it.value.text.isNotBlank() }) return false
    val first = blocks.firstOrNull() as? Block.Text ?: return false
    return first.value.text.isBlank()
}

internal fun markdownLineRole(text: String): LineRole {
    if (text.indexOf('\n') >= 0) return LineRole(0, false, false)
    val heading = HEADING_LINE_REGEX.find(text)?.groupValues?.get(1)?.length ?: 0
    if (heading > 0) return LineRole(heading, false, false)
    return LineRole(
        heading = 0,
        bullet = BULLET_LINE_REGEX.containsMatchIn(text),
        quote = text.startsWith("> ")
    )
}

private fun normalizeTextFieldValue(v: TextFieldValue): TextFieldValue {
    val fixed = normalizeLineBreaks(v.text)
    if (fixed === v.text) return v
    val start = v.selection.start.coerceIn(0, fixed.length)
    val end = v.selection.end.coerceIn(0, fixed.length)
    return TextFieldValue(fixed, selection = TextRange(start, end))
}

/** Identity of a save payload; equal keys mean nothing user-visible changed. */
private fun saveKey(title: String, content: String, indents: String, tags: String): String =
    "$title\u0000$content\u0000$indents\u0000$tags"

/**
 * Builds the note body from blocks.
 *
 * A block remembers the exact substring it was parsed from. If its text is
 * still identical, that substring is written back verbatim - so moving the
 * caret (or focusing the field to open the keyboard) can never rewrite the
 * note. Only an actually edited block falls back to marker serialization.
 */
internal fun blocksToContent(blocks: List<Block>): String = blocks.joinToString("") { b ->
    when (b) {
        is Block.Text -> {
            val body = b.source?.takeIf { b.sourceText == b.value.text }
                ?: serializeRichText(b.value.annotatedString)
            val line = when (b.todoDone) {
                null -> body
                true -> TODO_DONE_PREFIX + body
                false -> TODO_OPEN_PREFIX + body
            }
            line + b.trail
        }
        is Block.Image -> "[img:${b.fileName}]"
        is Block.Audio -> "[aud:${b.fileName}|${b.durationSec}]"
    }
}

internal fun parseBlocks(rawContent: String): List<Block> {
    // Guard: a malformed imported note must not crash the editor.
    // Raised to 2M chars for long-form imported books (32-chapter guide ~= 480k chars
    // was already near the old 500k cap).
    if (rawContent.length > 2_000_000) {
        return listOf(Block.Text(TextFieldValue(normalizeLineBreaks(rawContent).take(2_000_000))))
    }
    // Pasted / imported / desktop-synced text may carry \r, U+2028 or U+2029
    // instead of \n; without this the whole note renders as a single paragraph.
    val content = normalizeLineBreaks(rawContent)
    return runCatching {
    parseBlocksInner(content)
    }.getOrElse { listOf(Block.Text(TextFieldValue(content))) }
}

private fun parseBlocksInner(content: String): List<Block> {
    val imgRegex = ImageStore.MARK_REGEX
    val audRegex = AudioStore.MARK_REGEX
    // Combined matcher over both mark types, in content order.
    val marks = (imgRegex.findAll(content).map {
        Mark(index = it.range.first, length = it.value.length, text = it.value)
    } + audRegex.findAll(content).map {
        Mark(index = it.range.first, length = it.value.length, text = it.value)
    }).sortedBy { it.index }
    val out = mutableListOf<Block>()
    var last = 0
    for (m in marks) {
        if (m.index > last) {
            out.addAll(parseRichChunks(content.substring(last, m.index)))
        }
        when {
            m.text.startsWith("[img:") ->
                out.add(Block.Image(m.text.substring(5, m.text.length - 1)))
            m.text.startsWith("[aud:") -> {
                val inner = m.text.substring(5, m.text.length - 1)
                val pipe = inner.indexOf('|')
                val name = if (pipe > 0) inner.substring(0, pipe) else inner
                val secs = if (pipe > 0) inner.substring(pipe + 1).toIntOrNull() ?: 0 else 0
                out.add(Block.Audio(name, secs))
            }
        }
        last = m.index + m.length
    }
    if (last < content.length) {
        out.addAll(parseRichChunks(content.substring(last)))
    }
    if (out.isEmpty()) out.add(Block.Text(TextFieldValue("")))
    return out
}

/** Line-shape detectors used by [parseRichChunks]. Compiling a [Regex] on
 *  every line was a measurable cost on long imported chapters, so they are
 *  hoisted to file scope and reused. */
private val HEADING_LINE_REGEX = Regex("^(#{1,3})\\s")
private val BULLET_LINE_REGEX = Regex("^(?:[-*]\\s|\\d+\\.\\s)")
private val DIVIDER_LINE_REGEX = Regex("^(?:---|\\*\\*\\*|___)\\s*$")

/** Splits a plain-text run into text blocks, lifting leading to-do prefixes
 *  (☐ / ☑) out of the editable text into per-block [Block.Text.todoDone]. */
private fun parseRichChunks(text: String): List<Block> {
    if (text.isEmpty()) return emptyList()
    val lines = text.split('\n')
    val out = mutableListOf<Block>()
    val buf = StringBuilder()
    fun flush() {
        if (buf.isNotEmpty()) {
            val src = buf.toString()
            val parsed = parseRichText(src)
            out.add(Block.Text(TextFieldValue(parsed), source = src, sourceText = parsed.text))
            buf.setLength(0)
        }
    }
    for (line in lines) {
        val done = when {
            line.startsWith(TODO_DONE_PREFIX) -> true
            line.startsWith(TODO_OPEN_PREFIX) -> false
            else -> null
        }
        // Markdown headings (# / ## / ###) and list items (- / * / 1.) are
        // single-line blocks rendered larger / bulleted; stored text keeps
        // the literal markers.
        val headingLevel = HEADING_LINE_REGEX.find(line)?.groupValues?.get(1)?.length ?: 0
        val isBullet = headingLevel == 0 && BULLET_LINE_REGEX.containsMatchIn(line)
        val isQuote = headingLevel == 0 && line.startsWith("> ")
        val isDivider = headingLevel == 0 && DIVIDER_LINE_REGEX.matches(line)
        if (done != null) {
            flush()
            val src = line.substring(TODO_OPEN_PREFIX.length)
            val parsed = parseRichText(src)
            out.add(
                Block.Text(
                    TextFieldValue(parsed),
                    todoDone = done,
                    source = src,
                    sourceText = parsed.text
                )
            )
        } else if (isDivider) {
            flush()
            out.add(Block.Text(TextFieldValue(""), divider = true))
        } else if (headingLevel > 0 || isBullet || isQuote) {
            flush()
            val parsed = parseRichText(line)
            out.add(
                Block.Text(
                    TextFieldValue(parsed),
                    heading = headingLevel,
                    bullet = isBullet,
                    quote = isQuote,
                    source = line,
                    sourceText = parsed.text
                )
            )
        } else if (line.isEmpty()) {
            // 空行：先把累计的普通段落落块，再为这一空行补一个独立空块。
            // 否则列表/标题之间的空行、首尾空行在 split('\n') 后没有任何块
            // 承载，回填时块间只补一个换行，连续空行被压成单行。
            flush()
            out.add(Block.Text(TextFieldValue(""), source = "", sourceText = ""))
        } else {
            if (buf.isNotEmpty()) buf.append('\n')
            buf.append(line)
        }
    }
    flush()
    // The newlines between consecutive blocks of this run were consumed by
    // split('\n'); remember them so saving puts the line structure back.
    for (i in 0 until out.size - 1) {
        val blk = out[i]
        if (blk is Block.Text) out[i] = blk.copy(trail = "\n")
    }
    return out
}

/**
 * Manual tag editor for a note. Owns the working copy of the tag list, so the
 * surrounding screen only receives the final result. A tag typed into the field
 * but not committed with "+" still counts when Save is pressed — that is how
 * most people use the dialog.
 */
@Composable
fun EditTagsDialog(
    strings: Strings,
    initialTags: List<String>,
    primary: Color,
    subtextColor: Color,
    onDismiss: () -> Unit,
    onConfirm: (List<String>) -> Unit
) {
    var draft by remember(initialTags) { mutableStateOf(initialTags) }
    var input by remember { mutableStateOf("") }

    fun sanitize(raw: String): String = raw.trim().trimStart('#')

    fun commit(raw: String) {
        val tag = sanitize(raw)
        if (tag.isBlank() || tag.contains(Regex("[\\s#]")) || draft.contains(tag)) return
        draft = draft + tag
        input = ""
    }

    DebugLog.dialog("editor.tag-picker")
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.editTags) },
        text = {
            Column {
                if (draft.isEmpty()) {
                    Text(strings.noTags, color = subtextColor)
                    Spacer(Modifier.height(8.dp))
                } else {
                    draft.forEach { tag ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = primary.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(50),
                                contentColor = primary
                            ) {
                                Text(
                                    "#$tag",
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            Spacer(Modifier.weight(1f))
                            IconButton(onClick = { draft = draft - tag }) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = strings.delete,
                                    tint = subtextColor,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        modifier = Modifier.weight(1f),
                        placeholder = { Text(strings.tagNameHint, color = subtextColor) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { commit(input) })
                    )
                    Spacer(Modifier.width(8.dp))
                    IconButton(onClick = { commit(input) }) {
                        Icon(Icons.Filled.Add, contentDescription = strings.addTag, tint = primary)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val pending = sanitize(input)
                val finalTags = if (
                    pending.isNotBlank() && !pending.contains(Regex("[\\s#]")) &&
                    !draft.contains(pending)
                ) draft + pending else draft
                onConfirm(finalTags)
            }) {
                Text(strings.templateSave)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}

private data class Mark(val index: Int, val length: Int, val text: String)

/** Obsidian-style backlinks: notes whose content links to [title] via
 *  `[[title]]`. Returns (linking note title, snippet around the link). */
private fun findBacklinks(title: String, notes: List<Note>): List<Pair<String, String>> {
    if (title.isBlank()) return emptyList()
    val out = mutableListOf<Pair<String, String>>()
    for (note in notes) {
        if (note.title == title) continue
        val content = note.content
        val regex = Regex("\\[\\[" + Regex.escape(title) + "\\]\\]")
        for (m in regex.findAll(content)) {
            val start = (m.range.first - 40).coerceAtLeast(0)
            val end = (m.range.last + 1 + 40).coerceAtMost(content.length)
            val snippet = content.substring(start, end)
                .replace('\n', ' ')
                .trim()
            out.add(note.title to snippet)
            break // one snippet per linking note is enough
        }
    }
    return out
}

/** Obsidian-style unlinked mentions: notes whose [title] appears as plain text
 *  in [currentContent] but is NOT wrapped in `[[...]]`. Already-linked titles are
 *  masked out first so they never show up here. Returns (note title, snippet). */
private fun findUnlinkedMentions(
    currentTitle: String,
    currentContent: String,
    notes: List<Note>
): List<Pair<String, String>> {
    if (currentContent.isBlank()) return emptyList()
    // Mask every [[...]] span with spaces so already-linked titles are ignored.
    val masked = BACKLINK_REGEX.replace(currentContent) { " ".repeat(it.value.length) }
    val out = mutableListOf<Pair<String, String>>()
    val seen = HashSet<String>()
    for (note in notes) {
        val title = note.title
        if (title.isBlank() || title.length < 2) continue
        if (title == currentTitle) continue
        val idx = masked.indexOf(title)
        if (idx < 0) continue
        val start = (idx - 40).coerceAtLeast(0)
        val end = (idx + title.length + 40).coerceAtMost(masked.length)
        val snippet = masked.substring(start, end).replace('\n', ' ').trim()
        if (seen.add(title)) out.add(title to snippet)
    }
    return out
}

/** One related note: title + relevance score + human relation keys. */
private data class RelatedNote(
    val title: String,
    val score: Float,
    val relations: List<String>
)

/** Obsidian graph, simplified to a ranked list. Direct relations are
 *  strong (link / backlink / mention in either direction); indirect ones
 *  come from shared links or shared mentions with a third note. */
private fun findRelatedNotes(
    currentTitle: String,
    currentContent: String,
    notes: List<Note>
): List<RelatedNote> {
    if (currentTitle.isBlank()) return emptyList()
    val linkTargets = { content: String ->
        BACKLINK_REGEX.findAll(content).map { it.value.substring(2, it.value.length - 2) }.toSet()
    }
    val mentionsOf = { content: String, notes: List<Note>, self: String ->
        val masked = BACKLINK_REGEX.replace(content) { " ".repeat(it.value.length) }
        notes.filter { it.title != self && it.title.length >= 2 && masked.contains(it.title) }
            .map { it.title }.toSet()
    }
    val linksOfC = linkTargets(currentContent)
    val mentionsOfC = mentionsOf(currentContent, notes, currentTitle)
    val maskedC = BACKLINK_REGEX.replace(currentContent) { " ".repeat(it.value.length) }

    val out = mutableListOf<RelatedNote>()
    for (n in notes) {
        val nTitle = n.title
        if (nTitle.isBlank() || nTitle == currentTitle) continue
        val relations = mutableListOf<String>()
        var score = 0f

        val linksOfN = linkTargets(n.content)
        val maskedN = BACKLINK_REGEX.replace(n.content) { " ".repeat(it.value.length) }

        // 1. This note links to N.
        if (nTitle in linksOfC) { score += 3f; relations.add("linked") }
        // 2. N links back to this note.
        if (currentTitle in linksOfN) { score += 3f; relations.add("backlinked") }
        // 3. This note mentions N (plain text).
        if (nTitle in mentionsOfC) { score += 1.5f; relations.add("mentioned") }
        // 4. N mentions this note (plain text).
        if (maskedN.contains(currentTitle)) { score += 1.5f; relations.add("mentionedBy") }
        // 5. Shared third-party links.
        val sharedLinks = (linksOfC intersect linksOfN).count { it.isNotBlank() }
        if (sharedLinks > 0) { score += minOf(sharedLinks, 6) * 0.5f; relations.add("shared") }
        // 6. Shared third-party mentions.
        val sharedMentions = mentionsOfC.count { m -> m != nTitle && maskedN.contains(m) }
        if (sharedMentions > 0) { score += minOf(sharedMentions, 4) * 0.25f; relations.add("sharedMention") }

        if (relations.isNotEmpty()) out.add(RelatedNote(nTitle, score, relations))
    }
    return out.sortedByDescending { it.score }.take(30)
}

/** One task row pulled out of a note: the text after the ☐/☑ prefix,
 *  the note it lives in, and its completion state. */
private data class TaskItem(val text: String, val noteTitle: String, val done: Boolean)

/** One-line stats across the whole vault, computed from active notes. */
private data class NoteStats(
    val notes: Int,
    val chars: Int,
    val tags: Int,
    val todosOpen: Int,
    val todosDone: Int,
    val links: Int,
    val images: Int,
    val audios: Int
)

private fun computeNoteStats(notes: List<Note>): NoteStats {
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
private fun findTasks(notes: List<Note>): List<TaskItem> {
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

@Composable
private fun InlineImageBlock(
    fileName: String,
    context: Context,
    contentDescription: String,
    strings: Strings,
    onOpen: () -> Unit,
    onDelete: () -> Unit
) {
    val file = ImageStore.imageFile(context, fileName)
    val bmp = remember(fileName) { ImageStore.loadFull(file) }
    if (bmp != null) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = contentDescription,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(bmp.width.toFloat() / bmp.height.toFloat())
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { DebugLog.action("editor.image-open"); onOpen() }
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.Black.copy(alpha = 0.6f))
                    .clickable { DebugLog.action("editor.image-delete"); onDelete() }
                    .padding(4.dp)
            ) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = strings.delete,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    } else {
        // Decode failed or file missing: keep a visible block instead of a
        // zero-height hole in the editor (a hole reads as "blank content"
        // around the keyboard while typing).
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color.Gray.copy(alpha = 0.15f))
                .clickable { DebugLog.action("editor.image-missing-delete"); onDelete() }
                .height(120.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                strings.image,
                color = Color.Gray,
                fontSize = 12.sp
            )
        }
    }
}

/** Inline voice-note block: play/pause toggle, length, delete. */
@Composable
private fun InlineAudioBlock(
    fileName: String,
    durationSec: Int,
    playing: Boolean,
    strings: Strings,
    textColor: Color,
    subtextColor: Color,
    primary: Color,
    onToggle: () -> Unit,
    onDelete: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(primary.copy(alpha = 0.10f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(primary)
                    .clickable { DebugLog.action("editor.audio-toggle"); onToggle() }
                    .size(40.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (playing) AppIcons.Pause else AppIcons.Play,
                    contentDescription = if (playing) strings.pause else strings.play,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    strings.voiceNote,
                    color = textColor,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    AudioStore.formatDuration(durationSec),
                    color = subtextColor,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { DebugLog.action("editor.audio-delete"); onDelete() }
                    .padding(6.dp)
            ) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = strings.delete,
                    tint = subtextColor,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

// ─── Note Editor Screen ───────────────────────────────────────
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun ReadOnlyLogDialog(
    content: String,
    fileName: String?,
    onDismiss: () -> Unit,
    strings: Strings,
    textColor: Color,
    subtextColor: Color,
    cardBg: Color
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = cardBg,
            modifier = Modifier.fillMaxWidth(0.95f).fillMaxHeight(0.85f).widthIn(max = 760.dp)
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        strings.debugLogTitle(fileName),
                        color = textColor,
                        style = MaterialTheme.typography.titleMedium
                    )
                    TextButton(onClick = onDismiss) { Text(strings.close, color = textColor) }
                }
                HorizontalDivider(color = subtextColor.copy(alpha = 0.3f))
                Spacer(modifier = Modifier.height(8.dp))
                // Read-only, note-style body: monospace for easy reading of
                // timestamps/log lines. Selection enabled (can copy), editing off.
                SelectionContainer {
                    Text(
                        text = content.ifBlank { strings.noLogContent },
                        color = textColor,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp
                        ),
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                    )
                }
            }
        }
    }
}

/** One display mode, reduced to what the refresh-rate choice needs. */
internal data class RefreshModeInfo(val id: Int, val width: Int, val height: Int, val rate: Float)

/**
 * Picks the fastest refresh mode that keeps the current resolution.
 *
 * Android does not hand out the panel's top rate on its own for plain scroll
 * gestures: the window keeps the mode it was created with (usually 60Hz) and
 * only switches under a fling or a game. Asking for the mode explicitly is what
 * makes a 120Hz panel actually deliver 120Hz to the editor.
 *
 * Modes that change resolution are ignored on purpose - switching to 1440p@120
 * would cost pixels and battery just to scroll text. Anything below 90Hz keeps
 * the platform decision (returns null).
 */
internal fun pickHighRefreshMode(
    modes: List<RefreshModeInfo>,
    currentWidth: Int,
    currentHeight: Int
): RefreshModeInfo? = modes
    .filter { it.rate >= 90f && it.id >= 0 }
    .filter { (it.width == currentWidth && it.height == currentHeight) }
    .maxByOrNull { it.rate }

/**
 * Requests the fastest same-resolution display mode for as long as this
 * composition is alive, and restores the default mode afterwards.
 */
@Composable
private fun RequestHighRefreshRate() {
    val view = LocalView.current
    val context = LocalContext.current
    DisposableEffect(view, context) {
        val window = (context as? android.app.Activity)?.window
        if (window == null) {
            return@DisposableEffect onDispose { }
        }
        // The mode can only be requested once the view has a display, which is
        // after attach; posting covers the case where composition happens first.
        var applied = false
        val apply = Runnable {
            if (view.isAttachedToWindow && !applied) {
                val display = window.windowManager.defaultDisplay
                @Suppress("DEPRECATION")
                val current = display.mode
                val picked = runCatching {
                    pickHighRefreshMode(
                        display.supportedModes.map {
                            RefreshModeInfo(it.modeId, it.physicalWidth, it.physicalHeight, it.refreshRate)
                        },
                        current.physicalWidth,
                        current.physicalHeight
                    )
                }.getOrNull()
                if (picked != null) {
                    val attrs = window.attributes
                    attrs.preferredDisplayModeId = picked.id
                    attrs.preferredRefreshRate = picked.rate
                    window.attributes = attrs
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        view.requestedFrameRate = picked.rate
                    }
                    applied = true
                }
            }
        }
        view.post(apply)
        onDispose {
            if (!applied) return@onDispose
            val attrs = window.attributes
            attrs.preferredDisplayModeId = 0
            attrs.preferredRefreshRate = 0f
            window.attributes = attrs
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                view.requestedFrameRate = 0f
            }
        }
    }
}

/**
 * Character count above which a note opens in render (read) mode instead of
 * edit mode. Every paragraph in edit mode is its own BasicTextField, so a
 * 390-paragraph imported chapter spends most of the first frame creating
 * fields and text layouts; the identical paragraphs as plain Text are an order
 * of magnitude cheaper. 12k characters keeps ordinary notes fully editable on
 * open while long chapters appear instantly.
 */
private const val LONG_NOTE_RENDER_CHARS = 12_000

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
                                                    strings.reminderAtTime(formatReminderTime(reminderAt!!)),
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
                                                    checked = block.todoDone!!,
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
                                            todoToggle(todo!!)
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

// ─── Biometric App Lock ──────────────────────────────────────
/** Full-screen lock shown at launch when the app lock is enabled. Verifies
 *  with fingerprint / face before the main UI is revealed. */
@Composable
fun AppLockScreen(
    activity: Activity,
    themeState: AppThemeState,
    e2eeEnabled: Boolean,
    onUnlocked: () -> Unit
) {
    val context = LocalContext.current
    val strings = resolveStrings(themeState.language)
    var errorMsg by remember { mutableStateOf<String?>(null) }
    val primary = themeColorOf(themeState.themeColor).primary
    val bgColor = if (themeState.darkMode) DarkBg else LightBg
    val textColor = if (themeState.darkMode) DarkText else LightText
    val subtextColor = if (themeState.darkMode) DarkSubtext else LightSubtext
    val onUnlockedState = rememberUpdatedState(onUnlocked)


    fun authenticate() {
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        if (km?.isKeyguardSecure == true) {
            errorMsg = null
            val intent = km.createConfirmDeviceCredentialIntent(strings.unlockApp, null)
            activity.startActivityForResult(intent, MainActivity.REQ_UNLOCK)
        } else {
            errorMsg = strings.biometricNotAvailable
        }
    }

    LaunchedEffect(Unit) {
        // E2EE needs the master password typed in; biometrics alone cannot
        // unwrap the data key.
        if (!e2eeEnabled) authenticate()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                Icons.Filled.Lock,
                contentDescription = strings.unlockApp,
                tint = primary,
                modifier = Modifier.size(72.dp)
            )
            Spacer(Modifier.height(16.dp))
            Text(
                if (e2eeEnabled) strings.e2eeLockedTitle else strings.appLockEnabledTitle,
                style = MaterialTheme.typography.titleLarge,
                color = textColor
            )
            Spacer(Modifier.height(28.dp))
            if (e2eeEnabled) {
                var password by remember { mutableStateOf("") }
                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        if (errorMsg != null) errorMsg = null
                    },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    keyboardActions = KeyboardActions(onDone = {
                        if (E2eeManager.unlock(context, password)) {
                            password = ""
                            onUnlockedState.value()
                        } else {
                            errorMsg = strings.e2eeWrongPassword
                        }
                    }),
                    placeholder = { Text(strings.e2eePassword, color = subtextColor) },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(20.dp))
                Button(onClick = {
                    if (E2eeManager.unlock(context, password)) {
                        password = ""
                        onUnlockedState.value()
                    } else {
                        errorMsg = strings.e2eeWrongPassword
                    }
                }) {
                    Text(strings.e2eeUnlock)
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    strings.e2eeForgot,
                    color = subtextColor,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 32.dp)
                )
            } else {
                Button(onClick = { authenticate() }) {
                    Text(strings.unlockApp)
                }
            }
            errorMsg?.let {
                Spacer(Modifier.height(12.dp))
                Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
            }
        }
    }
}

/** Settings row: enable/disable the biometric app lock. Turning it on first
 *  verifies once with fingerprint / face; only a successful verify enables it. */
@Composable
fun AppLockSettingRow(
    themeState: AppThemeState,
    settingsManager: SettingsManager,
    textColor: Color,
    subtextColor: Color,
    primary: Color
) {
    val context = LocalContext.current
    val strings = resolveStrings(themeState.language)
    val activity = context as? Activity


    SettingsRow(
        title = strings.appLock,
        subtitle = strings.appLockDesc,
        textColor = textColor,
        subtextColor = subtextColor
    ) {
        Switch(
            checked = themeState.appLockEnabled,
            onCheckedChange = { enabled ->
                if (enabled) {
                    val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
                    if (km?.isKeyguardSecure == true) {
                        val intent = km.createConfirmDeviceCredentialIntent(strings.appLock, null)
                        activity?.startActivityForResult(intent, MainActivity.REQ_ENABLE_LOCK)
                    } else {
                        Toast.makeText(context, strings.biometricNotAvailable, Toast.LENGTH_SHORT).show()
                    }
                } else {
                    themeState.appLockEnabled = false
                    settingsManager.appLockEnabled = false
                }
            }
        )
    }
}

// ─── End-to-End Encryption (E2EE) ─────────────────────────────
/** Settings row: enable / disable / change the E2EE master password.
 *  Enabling encrypts all existing notes + images in place; disabling
 *  decrypts them back (requires the master password). */
@Composable
fun E2eeSettingRow(
    themeState: AppThemeState,
    viewModel: NotesViewModel,
    textColor: Color,
    subtextColor: Color,
    primary: Color
) {
    val context = LocalContext.current
    val strings = resolveStrings(themeState.language)
    val scope = rememberCoroutineScope()
    var e2eeOn by remember { mutableStateOf(E2eeManager.isEnabled(context)) }
    var showEnableDialog by remember { mutableStateOf(false) }
    var showManageDialog by remember { mutableStateOf(false) }
    var e2eeBusy by remember { mutableStateOf(false) }
    var toastMsg by remember { mutableStateOf<String?>(null) }
    toastMsg?.let {
        LaunchedEffect(it) {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
            toastMsg = null
        }
    }

    SettingsRow(
        title = strings.e2ee,
        subtitle = strings.e2eeDesc,
        textColor = textColor,
        subtextColor = subtextColor
    ) {
        if (e2eeOn) {
            TextButton(
                enabled = !e2eeBusy,
                onClick = { showManageDialog = true }
            ) {
                Text(strings.e2eeLockNow, color = primary)
            }
        } else {
            TextButton(
                enabled = !e2eeBusy,
                onClick = { showEnableDialog = true }
            ) {
                Text(strings.e2eeEnable, color = primary)
            }
        }
    }

    // Enable dialog: set master password, then migrate existing data.
    if (showEnableDialog) {
        var pw by remember { mutableStateOf("") }
        var confirm by remember { mutableStateOf("") }
        var err by remember { mutableStateOf<String?>(null) }
        DebugLog.dialog("settings.e2ee")
        AlertDialog(
            onDismissRequest = { showEnableDialog = false },
            title = { Text(strings.e2ee) },
            text = {
                Column {
                    OutlinedTextField(
                        value = pw,
                        onValueChange = { pw = it; err = null },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        placeholder = { Text(strings.e2eePassword) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = confirm,
                        onValueChange = { confirm = it; err = null },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        placeholder = { Text(strings.e2eeConfirmPassword) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    err?.let {
                        Spacer(Modifier.height(8.dp))
                        Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(strings.e2eeForgot, color = subtextColor, fontSize = 12.sp)
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !e2eeBusy,
                    onClick = {
                        when {
                            pw.length < 6 -> err = strings.e2eeTooShort
                            pw != confirm -> err = strings.e2eeMismatch
                            else -> {
                                e2eeBusy = true
                                showEnableDialog = false
                                scope.launch {
                                    E2eeManager.enable(context, pw)
                                    viewModel.migrateToEncrypted()
                                    ImageStore.encryptAllImages(context)
                                    e2eeBusy = false
                                    e2eeOn = true
                                    toastMsg = strings.e2eeMigrated
                                }
                            }
                        }
                    }
                ) {
                    Text(if (e2eeBusy) strings.e2eeMigrating else strings.e2eeEnable, color = primary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEnableDialog = false }) { Text(strings.cancel) }
            }
        )
    }

    // Manage dialog: change password / disable encryption.
    if (showManageDialog) {
        var curPw by remember { mutableStateOf("") }
        var newPw by remember { mutableStateOf("") }
        var newConfirm by remember { mutableStateOf("") }
        var mode by remember { mutableStateOf("change") } // "change" | "disable"
        var err by remember { mutableStateOf<String?>(null) }
        DebugLog.dialog("settings.e2ee-password")
        AlertDialog(
            onDismissRequest = { showManageDialog = false },
            title = {
                Text(if (mode == "change") strings.e2eeChangePassword else strings.e2eeDisable)
            },
            text = {
                Column {
                    OutlinedTextField(
                        value = curPw,
                        onValueChange = { curPw = it; err = null },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        placeholder = { Text(strings.e2eePassword) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (mode == "change") {
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = newPw,
                            onValueChange = { newPw = it; err = null },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            placeholder = { Text(strings.e2eeNewPassword) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = newConfirm,
                            onValueChange = { newConfirm = it; err = null },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            placeholder = { Text(strings.e2eeConfirmPassword) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Spacer(Modifier.height(8.dp))
                        Text(strings.e2eeForgot, color = subtextColor, fontSize = 12.sp)
                    }
                    err?.let {
                        Spacer(Modifier.height(8.dp))
                        Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !e2eeBusy,
                    onClick = {
                        if (mode == "change") {
                            when {
                                newPw.length < 6 -> err = strings.e2eeTooShort
                                newPw != newConfirm -> err = strings.e2eeMismatch
                                !E2eeManager.changePassword(context, curPw, newPw) ->
                                    err = strings.e2eeWrongPassword
                                else -> {
                                    showManageDialog = false
                                    toastMsg = strings.e2eePasswordChanged
                                }
                            }
                        } else {
                            e2eeBusy = true
                            scope.launch {
                                if (!E2eeManager.unlock(context, curPw)) {
                                    e2eeBusy = false
                                    err = strings.e2eeWrongPassword
                                } else {
                                    viewModel.decryptAll()
                                    ImageStore.decryptAllImages(context)
                                    E2eeManager.disable(context, curPw)
                                    e2eeBusy = false
                                    e2eeOn = false
                                    showManageDialog = false
                                    toastMsg = strings.e2eeDisabled
                                }
                            }
                        }
                    }
                ) {
                    Text(
                        if (mode == "change") strings.e2eeChangePassword else strings.e2eeDisable,
                        color = primary
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showManageDialog = false }) { Text(strings.cancel) }
            }
        )
    }
}

// ─── Backlink Note Picker ────────────────────────────────────
/** Obsidian-style backlinks panel: every note whose content links to the
 *  current note via [[title]], with a snippet around each link. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BacklinksSheet(
    backlinks: List<Pair<String, String>>,
    onDismiss: () -> Unit,
    onOpen: (String) -> Unit,
    strings: Strings,
    themeState: AppThemeState,
    unlinked: List<Pair<String, String>> = emptyList()
) {
    val textColor = if (themeState.darkMode) DarkText else LightText
    val subtextColor = if (themeState.darkMode) DarkSubtext else LightSubtext
    val primary = themeColorOf(themeState.themeColor).primary

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(strings.backlinks, style = MaterialTheme.typography.titleMedium, color = textColor)
            Spacer(Modifier.height(4.dp))
            Text(strings.backlinksDesc, style = MaterialTheme.typography.bodySmall, color = subtextColor)
            Spacer(Modifier.height(8.dp))
            // Both sections live in one scrollable list so the sheet never overflows.
            LazyColumn(modifier = Modifier.heightIn(max = 480.dp)) {
                if (backlinks.isEmpty()) {
                    item {
                        Text(
                            strings.backlinksEmpty,
                            color = subtextColor,
                            modifier = Modifier.padding(vertical = 20.dp)
                        )
                    }
                } else {
                    items(backlinks.size) { i ->
                        val (name, snippet) = backlinks[i]
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { DebugLog.action("editor.backlink-item"); onOpen(name) }
                                .padding(vertical = 12.dp)
                        ) {
                            Text(name, color = textColor, style = MaterialTheme.typography.bodyLarge)
                            if (snippet.isNotEmpty()) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    snippet,
                                    color = subtextColor,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                if (unlinked.isNotEmpty()) {
                    item {
                        Column {
                            Spacer(Modifier.height(12.dp))
                            HorizontalDivider(color = subtextColor.copy(alpha = 0.3f))
                            Spacer(Modifier.height(12.dp))
                            Text(
                                strings.unlinkedMentions,
                                style = MaterialTheme.typography.titleSmall,
                                color = textColor
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                strings.unlinkedMentionsDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = subtextColor
                            )
                            Spacer(Modifier.height(4.dp))
                        }
                    }
                    items(unlinked.size) { i ->
                        val (name, snippet) = unlinked[i]
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { DebugLog.action("editor.backlink-item"); onOpen(name) }
                                .padding(vertical = 12.dp)
                        ) {
                            Text(name, color = textColor, style = MaterialTheme.typography.bodyLarge)
                            if (snippet.isNotEmpty()) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    snippet,
                                    color = subtextColor,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Obsidian graph simplified: ranked related-notes panel. Direct relations
 *  (linked / backlinked / mentioned) come first, then indirect ones found
 *  through shared third-party links or mentions. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RelatedNotesSheet(
    related: List<RelatedNote>,
    onDismiss: () -> Unit,
    onOpen: (String) -> Unit,
    strings: Strings,
    themeState: AppThemeState
) {
    val textColor = if (themeState.darkMode) DarkText else LightText
    val subtextColor = if (themeState.darkMode) DarkSubtext else LightSubtext
    val primary = themeColorOf(themeState.themeColor).primary
    val relationLabel: (String) -> String = { key ->
        when (key) {
            "linked" -> strings.relLinked
            "backlinked" -> strings.relBacklinked
            "mentioned" -> strings.relMentioned
            "mentionedBy" -> strings.relMentionedBy
            "shared" -> strings.relShared
            "sharedMention" -> strings.relSharedMention
            else -> key
        }
    }
    val direct = related.filter { r ->
        r.relations.any { it in setOf("linked", "backlinked", "mentioned", "mentionedBy") }
    }
    val indirect = related.filter { r ->
        r.relations.all { it in setOf("shared", "sharedMention") }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(strings.relatedNotes, style = MaterialTheme.typography.titleMedium, color = textColor)
            Spacer(Modifier.height(4.dp))
            Text(strings.relatedNotesDesc, style = MaterialTheme.typography.bodySmall, color = subtextColor)
            Spacer(Modifier.height(8.dp))
            if (related.isEmpty()) {
                Text(
                    strings.relatedEmpty,
                    color = subtextColor,
                    modifier = Modifier.padding(vertical = 20.dp)
                )
            } else {
                LazyColumn(modifier = Modifier.heightIn(max = 520.dp)) {
                    if (direct.isNotEmpty()) {
                        item {
                            Text(
                                strings.relatedDirect,
                                style = MaterialTheme.typography.titleSmall,
                                color = textColor,
                                modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                            )
                        }
                        items(direct.size) { i ->
                            val r = direct[i]
                            RelationRow(r, relationLabel, textColor, subtextColor, primary, onOpen)
                        }
                    }
                    if (indirect.isNotEmpty()) {
                        item {
                            Column {
                                Spacer(Modifier.height(10.dp))
                                HorizontalDivider(color = subtextColor.copy(alpha = 0.3f))
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    strings.relatedIndirect,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = textColor
                                )
                                Spacer(Modifier.height(2.dp))
                            }
                        }
                        items(indirect.size) { i ->
                            val r = indirect[i]
                            RelationRow(r, relationLabel, textColor, subtextColor, primary, onOpen)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RelationRow(
    r: RelatedNote,
    label: (String) -> String,
    textColor: Color,
    subtextColor: Color,
    primary: Color,
    onOpen: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpen(r.title) }
            .padding(vertical = 10.dp)
    ) {
        Text(r.title, color = textColor, style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(2.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            r.relations.take(3).forEach { key ->
                Text(
                    label(key),
                    color = primary,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(primary.copy(alpha = 0.10f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
                Spacer(Modifier.width(6.dp))
            }
        }
    }
}

/** Evernote-style tasks overview: every ☐/☑ line across all notes,
 *  grouped open-first then done, each row showing its source note. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TasksSheet(
    tasks: List<TaskItem>,
    onDismiss: () -> Unit,
    onOpen: (String) -> Unit,
    strings: Strings,
    themeState: AppThemeState
) {
    val textColor = if (themeState.darkMode) DarkText else LightText
    val subtextColor = if (themeState.darkMode) DarkSubtext else LightSubtext
    val primary = themeColorOf(themeState.themeColor).primary
    val open = tasks.filter { !it.done }
    val done = tasks.filter { it.done }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(strings.tasks, style = MaterialTheme.typography.titleMedium, color = textColor)
            Spacer(Modifier.height(4.dp))
            Text(strings.tasksDesc, style = MaterialTheme.typography.bodySmall, color = subtextColor)
            Spacer(Modifier.height(8.dp))
            if (tasks.isEmpty()) {
                Text(
                    strings.tasksEmpty,
                    color = subtextColor,
                    modifier = Modifier.padding(vertical = 20.dp)
                )
            } else {
                LazyColumn(modifier = Modifier.heightIn(max = 520.dp)) {
                    if (open.isNotEmpty()) {
                        item {
                            Text(
                                strings.tasksOpen,
                                style = MaterialTheme.typography.titleSmall,
                                color = textColor,
                                modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                            )
                        }
                        items(open.size) { i ->
                            TaskRow(open[i], textColor, subtextColor, primary, onOpen)
                        }
                    }
                    if (done.isNotEmpty()) {
                        item {
                            Column {
                                Spacer(Modifier.height(10.dp))
                                HorizontalDivider(color = subtextColor.copy(alpha = 0.3f))
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    strings.tasksDone,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = textColor
                                )
                                Spacer(Modifier.height(2.dp))
                            }
                        }
                        items(done.size) { i ->
                            TaskRow(done[i], textColor, subtextColor, primary, onOpen)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TaskRow(
    task: TaskItem,
    textColor: Color,
    subtextColor: Color,
    primary: Color,
    onOpen: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpen(task.noteTitle) }
            .padding(vertical = 10.dp)
    ) {
        Text(
            if (task.done) TODO_DONE_PREFIX else TODO_OPEN_PREFIX,
            color = if (task.done) primary else subtextColor,
            style = MaterialTheme.typography.bodyLarge
        )
        Spacer(Modifier.width(6.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                task.text,
                color = if (task.done) subtextColor else textColor,
                style = MaterialTheme.typography.bodyLarge,
                textDecoration = if (task.done) TextDecoration.LineThrough else null,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(task.noteTitle, color = primary, style = MaterialTheme.typography.labelSmall)
        }
    }
}


/** Paints every [query] match in a read-only annotated body; the hit the user
 *  is currently on gets a stronger tint. Search hits are computed on the
 *  displayed text, so indents and hidden markdown prefixes cannot shift them. */
private fun withSearchHighlight(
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

/** Vault statistics: note count, characters, tags, todos, links, media. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StatsSheet(
    stats: NoteStats,
    onDismiss: () -> Unit,
    strings: Strings,
    themeState: AppThemeState
) {
    val textColor = if (themeState.darkMode) DarkText else LightText
    val subtextColor = if (themeState.darkMode) DarkSubtext else LightSubtext
    val primary = themeColorOf(themeState.themeColor).primary

    @Composable
    fun androidx.compose.foundation.layout.RowScope.StatCell(value: Int, label: String) {
        Column(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(12.dp))
                .background(if (themeState.darkMode) DarkCard else LightCard)
                .padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                if (value >= 10000) "%.1fw".format(value / 10000f) else "$value",
                style = MaterialTheme.typography.titleLarge.copy(color = primary, fontWeight = FontWeight.Bold)
            )
            Spacer(Modifier.height(4.dp))
            Text(label, color = subtextColor, style = MaterialTheme.typography.labelMedium)
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(strings.stats, style = MaterialTheme.typography.titleMedium, color = textColor)
            Spacer(Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                StatCell(stats.notes, strings.statsNotes)
                Spacer(Modifier.width(10.dp))
                StatCell(stats.chars, strings.statsChars)
                Spacer(Modifier.width(10.dp))
                StatCell(stats.tags, strings.statsTags)
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                StatCell(stats.todosOpen, strings.statsOpen)
                Spacer(Modifier.width(10.dp))
                StatCell(stats.todosDone, strings.statsDone)
                Spacer(Modifier.width(10.dp))
                StatCell(stats.links, strings.statsLinks)
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                StatCell(stats.images, strings.statsImages)
                Spacer(Modifier.width(10.dp))
                StatCell(stats.audios, strings.statsAudios)
                Spacer(Modifier.width(10.dp))
                Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** OneNote-style version history sheet: automatic snapshots of the note,
 *  newest first. Tapping a version asks the caller to restore it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VersionHistorySheet(
    versions: List<NoteVersion>,
    currentContent: String,
    onDismiss: () -> Unit,
    onRestore: (NoteVersion) -> Unit,
    strings: Strings,
    themeState: AppThemeState
) {
    // Tapping a row opens the diff first: "what did the update change" is the
    // question a snapshot answers; restoring is one button inside that view.
    var compareWith by remember { mutableStateOf<NoteVersion?>(null) }
    val textColor = if (themeState.darkMode) DarkText else LightText
    val subtextColor = if (themeState.darkMode) DarkSubtext else LightSubtext
    val primary = themeColorOf(themeState.themeColor).primary

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(strings.versionHistory, style = MaterialTheme.typography.titleMedium, color = textColor)
            Spacer(Modifier.height(4.dp))
            Text(strings.versionHistoryDesc, style = MaterialTheme.typography.bodySmall, color = subtextColor)
            Spacer(Modifier.height(8.dp))
            if (versions.isEmpty()) {
                Text(
                    strings.versionEmpty,
                    color = subtextColor,
                    modifier = Modifier.padding(vertical = 20.dp)
                )
            } else {
                LazyColumn(modifier = Modifier.heightIn(max = 400.dp)) {
                    items(versions.size) { i ->
                        val v = versions[i]
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { DebugLog.action("dialog.version-compare"); compareWith = v }
                                .padding(vertical = 12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    v.title.ifBlank { strings.untitledNote },
                                    color = textColor,
                                    style = MaterialTheme.typography.bodyLarge,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    formatReminderTime(v.createdAt),
                                    color = subtextColor,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            if (v.content.isNotBlank()) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    v.content.lineSequence().firstOrNull { it.isNotBlank() }
                                        ?: "",
                                    color = subtextColor,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            compareWith?.let { v ->
                val rows = remember(v.id, currentContent) { TextDiff.diff(v.content, currentContent) }
                val counts = TextDiff.count(rows)
                DebugLog.dialog("editor.version-compare")
                AlertDialog(
                    onDismissRequest = { compareWith = null },
                    title = { Text(strings.versionCompare) },
                    text = {
                        Column(
                            modifier = Modifier
                                .heightIn(max = 420.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            Text(
                                strings.versionCompareDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = subtextColor
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "${counts.first} +  |  ${counts.second} -",
                                style = MaterialTheme.typography.labelSmall,
                                color = primary
                            )
                            Spacer(Modifier.height(6.dp))
                            rows.take(600).forEach { line ->
                                val prefix = when (line.kind) {
                                    TextDiff.Kind.ADDED -> "+ "
                                    TextDiff.Kind.REMOVED -> "- "
                                    else -> "  "
                                }
                                val color = when (line.kind) {
                                    TextDiff.Kind.ADDED -> Color(0xFF2E7D32)
                                    TextDiff.Kind.REMOVED -> Color(0xFFC62828)
                                    else -> textColor
                                }
                                Text(
                                    prefix + line.text,
                                    color = color,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            DebugLog.action("dialog.version-restore")
                            compareWith = null
                            onRestore(v)
                        }) { Text(strings.restore) }
                    },
                    dismissButton = {
                        TextButton(onClick = { compareWith = null }) { Text(strings.close) }
                    }
                )
            }
        }
    }
}

/** Bottom sheet shown when the user types `[[` in the editor: lists active
 *  notes (filterable) so a backlink target can be picked instead of being
 *  typed by hand. Selecting inserts `[[title]]` at the caret. */@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LinkNotePicker(
    notes: List<Note>,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
    strings: Strings,
    themeState: AppThemeState
) {
    var query by remember { mutableStateOf("") }
    val textColor = if (themeState.darkMode) DarkText else LightText
    val subtextColor = if (themeState.darkMode) DarkSubtext else LightSubtext
    val primary = themeColorOf(themeState.themeColor).primary
    val filtered = remember(notes, query) {
        val q = query.trim()
        if (q.isEmpty()) notes.filter { it.title.isNotBlank() }
        else notes.filter { it.title.isNotBlank() && it.title.contains(q, ignoreCase = true) }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(strings.linkToNote, style = MaterialTheme.typography.titleMedium, color = textColor)
            Spacer(Modifier.height(4.dp))
            Text(strings.linkToNoteDesc, style = MaterialTheme.typography.bodySmall, color = subtextColor)
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(strings.searchNotesPlaceholder, color = subtextColor) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            if (filtered.isEmpty()) {
                Text(
                    strings.linkNoNotes,
                    color = subtextColor,
                    modifier = Modifier.padding(vertical = 20.dp)
                )
            } else {
                LazyColumn(modifier = Modifier.heightIn(max = 340.dp)) {
                    items(filtered, key = { it.id }) { note ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { DebugLog.action("dialog.link-pick"); onSelect(note.title) }
                                .padding(vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                note.title,
                                color = textColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                Icons.Default.DateRange,
                                contentDescription = null,
                                tint = primary.copy(alpha = 0.7f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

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
                                                            "ok" -> res!!.message
                                                            "auth" -> {
                                                                // Keep the identity row: the token is
                                                                // rejected, but the account is still known.
                                                                // Re-signing in overwrites the token.
                                                                strings.notesSyncAuthExpired
                                                            }
                                                            "forbidden" -> strings.notesSyncForbidden
                                                            else -> res!!.message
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
                                    if (src != null && !ImportSources.hasImportedOnce(context, key!!)) {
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

private fun queryDisplayName(context: Context, uri: Uri): String? {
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
private fun AskSheet(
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
private fun TemplateSheet(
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
private fun ManageTemplatesSheet(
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
private fun TemplateEditSheet(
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
private fun AutoUpdatePrompt(activity: MainActivity, strings: Strings) {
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

// ─── Settings tool pages ─────────────────────────────────────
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
