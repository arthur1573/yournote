// yournote · 编辑器内媒体块与刷新率请求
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

@Composable
internal fun InlineImageBlock(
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
internal fun InlineAudioBlock(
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
internal fun ReadOnlyLogDialog(
    content: String,
    fileName: String?,
    onDismiss: () -> Unit,
    strings: Strings,
    textColor: Color,
    subtextColor: Color,
    cardBg: Color
) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val onCopyAll: () -> Unit = {
        val text = content.trimEnd()
        if (text.isNotEmpty()) {
            clipboard.setText(AnnotatedString(text))
            Toast.makeText(context, strings.copyToast, Toast.LENGTH_SHORT).show()
        }
    }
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
                    Row(
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = onCopyAll) { Text(strings.copyAll, color = textColor) }
                        TextButton(onClick = onDismiss) { Text(strings.close, color = textColor) }
                    }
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
internal fun RequestHighRefreshRate() {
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
