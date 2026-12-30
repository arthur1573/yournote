// yournote · 主题预设、设置持久化与界面状态层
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
internal object HomeAutoSync { @Volatile var done = false }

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

    // Auto-upload private sanitized logs after each sync. Off by default:
    // nothing is sent until the user turns this on, and the upload strips any
    // note title / body before it leaves the device.
    var autoUploadLogs: Boolean
        get() = prefs.getBoolean("auto_upload_logs", false)
        set(value) = prefs.edit().putBoolean("auto_upload_logs", value).apply()

    // Link of the most recent auto-uploaded log, kept so the Settings row can
    // show what was uploaded (and the user can open the same private link).
    var lastAutoLogLink: String?
        get() = prefs.getString("last_auto_log_link", null)
        set(value) = prefs.edit().putString("last_auto_log_link", value).apply()

    // Gmail inbox feed: the relay holds the pre-seeded refresh token; only this
    // on/off switch is stored locally. Off by default.
    var gmailEnabled: Boolean
        get() = prefs.getBoolean("gmail_enabled", false)
        set(value) = prefs.edit().putBoolean("gmail_enabled", value).apply()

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
    var autoUploadLogs by mutableStateOf(settings.autoUploadLogs)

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
internal fun applySettingsToTheme(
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
    themeState.autoUploadLogs = sm.autoUploadLogs
    EditorTools.ALL.forEach { themeState.editorTools[it] = sm.editorToolEnabled(it) }
    // The relay switch decides which host every GitHub call uses.
    GhNet.init(context)
}

