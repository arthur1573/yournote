// yournote · 应用锁、E2EE、反向链接、任务/统计/历史/选笔记弹窗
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
internal fun RelatedNotesSheet(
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
internal fun TasksSheet(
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
internal fun TaskRow(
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

/** Vault statistics: note count, characters, tags, todos, links, media. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StatsSheet(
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
