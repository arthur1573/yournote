@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
package com.yournote.app

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import kotlinx.coroutines.delay

import android.Manifest
import android.content.pm.PackageManager
import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.viewModels
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
// Core material icons only. Icons that are not in the core set live in
// AppIcons.kt, so the ~37 MB material-icons-extended artifact stays out of
// the R8 input and every build gets faster.
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ─── Theme Colors ───────────────────────────────────────────
val AppPrimary = Color(0xFF2E7D32)
val AppPrimaryDark = Color(0xFF1B5E20)
val AppAccent = Color(0xFFFFC107)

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

}

// ─── App Theme State ─────────────────────────────────────────
class AppThemeState(settings: SettingsManager) {
    var darkMode by mutableStateOf(settings.darkMode)
    var fontSize by mutableStateOf(settings.fontSize)
    var language by mutableStateOf(settings.language)
    var themeColor by mutableStateOf(settings.themeColor)
    var sortOrder by mutableStateOf(settings.sortOrder)
}

// ─── Main Activity ────────────────────────────────────────────
class MainActivity : ComponentActivity() {
    private val viewModel by viewModels<NotesViewModel>()
    private lateinit var settingsManager: SettingsManager
    private lateinit var themeState: AppThemeState

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settingsManager = SettingsManager(this)
        themeState = AppThemeState(settingsManager)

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
                val bgColor = if (themeState.darkMode) DarkBg else LightBg

                NavHost(
                    navController = navController,
                    startDestination = "list",
                    modifier = Modifier.background(bgColor)
                ) {
                    composable("list") {
                        NotesScreen(viewModel, navController, themeState, settingsManager)
                    }
                    composable("add") {
                        NoteEntryScreen(
                            onNavigateUp = { navController.navigateUp() },
                            onContentChange = { title, content ->
                                viewModel.autoSaveNote(title, content)
                            },
                            themeState = themeState,
                            autoFocusKeyboard = true
                        )
                    }
                    composable(
                        "edit/{noteId}",
                        arguments = listOf(navArgument("noteId") { type = NavType.IntType })
                    ) { backStackEntry ->
                        val noteId = backStackEntry.arguments?.getInt("noteId") ?: 0
                        var note by remember { mutableStateOf<Note?>(null) }
                        LaunchedEffect(noteId) {
                            val loaded = viewModel.getNoteForEdit(noteId)
                            note = loaded
                            if (loaded != null) viewModel.setCurrentNote(loaded)
                            else viewModel.setCurrentNoteId(0)
                        }
                        note?.let { n ->
                            NoteEntryScreen(
                                initialTitle = n.title,
                                initialContent = n.content,
                                initialTimestamp = n.timestamp,
                                onNavigateUp = { navController.navigateUp() },
                                onContentChange = { title, content ->
                                    viewModel.autoSaveNote(title, content)
                                },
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
                            themeState = themeState,
                            settingsManager = settingsManager,
                            viewModel = viewModel
                        )
                    }
                }
            }
        }
    }
}

// ─── Notes List Screen ────────────────────────────────────────
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesScreen(
    viewModel: NotesViewModel,
    navController: NavController,
    themeState: AppThemeState,
    settingsManager: SettingsManager
) {
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var isSearching by rememberSaveable { mutableStateOf(false) }
    var searchAutoFocusPending by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = isSearching || searchQuery.isNotBlank()) {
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
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val cardBg = if (themeState.darkMode) DarkCard else LightCard
    val subtextColor = if (themeState.darkMode) DarkSubtext else LightSubtext
    val textColor = if (themeState.darkMode) DarkText else LightText
    val strings = resolveStrings(themeState.language)
    val theme = themeColorOf(themeState.themeColor)
    val primary = theme.primary

    // Filter notes by search query
    val filteredNotes = if (searchQuery.isBlank()) {
        notes
    } else {
        notes.filter {
            it.title.contains(searchQuery, ignoreCase = true) ||
            it.content.contains(searchQuery, ignoreCase = true)
        }
    }

    // Sort by the user's preference: creation time (default) or modification time.
    val sortedNotes = remember(filteredNotes, themeState.sortOrder) {
        if (themeState.sortOrder == "updated") {
            filteredNotes.sortedByDescending { it.updatedAt }
        } else {
            filteredNotes.sortedByDescending { it.createdAt }
        }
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
                            onValueChange = { searchQuery = it },
                            modifier = Modifier.focusRequester(searchFocusRequester),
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
                        IconButton(onClick = {
                            isSearching = false
                            searchQuery = ""
                        }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.closeSearch, tint = Color.White)
                        }
                    }
                },
                actions = {
                    if (!isSearching) {
                        IconButton(onClick = { showMenu = !showMenu }) {
                            Icon(Icons.Default.MoreVert, contentDescription = strings.searchNotes, tint = Color.White)
                        }
                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(strings.searchNotes) },
                                onClick = {
                                    showMenu = false
                                    isSearching = true
                                    searchAutoFocusPending = true
                                },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) }
                            )
                            DropdownMenuItem(
                                text = { Text(strings.settings) },
                                onClick = {
                                    showMenu = false
                                    navController.navigate("settings")
                                },
                                leadingIcon = { Icon(Icons.Default.Settings, contentDescription = null) }
                            )
                            DropdownMenuItem(
                                text = { Text(strings.backupNotes) },
                                onClick = {
                                    showMenu = false
                                    val dateFormat = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault())
                                    val fileName = "yournote_${dateFormat.format(Date())}.yournote"
                                    exportLauncher.launch(fileName)
                                },
                                leadingIcon = { Icon(AppIcons.Backup, contentDescription = null) }
                            )
                            DropdownMenuItem(
                                text = { Text(strings.restoreNotes) },
                                onClick = {
                                    showMenu = false
                                    importLauncher.launch("*/*")
                                },
                                leadingIcon = { Icon(Icons.Default.Refresh, contentDescription = null) }
                            )
                            DropdownMenuItem(
                                text = { Text(strings.trash) },
                                onClick = {
                                    showMenu = false
                                    navController.navigate("trash")
                                },
                                leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null) }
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
                    viewModel.setCurrentNoteId(0)
                    navController.navigate("add")
                },
                containerColor = if (themeState.darkMode) theme.accent else theme.primary,
                contentColor = if (themeState.darkMode) Color.Black else Color.White
            ) {
                Icon(Icons.Default.Add, contentDescription = strings.newNote)
            }
        },
        containerColor = if (themeState.darkMode) DarkBg else LightBg
    ) { padding ->
        if (sortedNotes.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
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
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(sortedNotes) { note ->
                    if (searchQuery.isNotBlank()) {
                        SearchResultCard(
                            note = note,
                            query = searchQuery,
                            strings = strings,
                            highlight = SearchMatchColor,
                            textColor = textColor,
                            subtextColor = subtextColor,
                            cardBg = cardBg,
                            onOpenMatch = { matchIndex ->
                                focusManager.clearFocus()
                                keyboardController?.hide()
                                navController.navigate(
                                    "search-result/${note.id}?query=${Uri.encode(searchQuery)}&match=$matchIndex"
                                )
                            }
                        )
                    } else {
                        NoteCard(
                            note = note,
                            strings = strings,
                            primary = primary,
                            cardBg = cardBg,
                            textColor = textColor,
                            subtextColor = subtextColor,
                            onClick = { navController.navigate("edit/${note.id}") },
                            onDelete = {
                                noteToDelete = note
                                showDeleteDialog = true
                            }
                        )
                    }
                }
            }
        }

        if (showDeleteDialog && noteToDelete != null) {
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

        if (passwordDialogMode.isNotEmpty()) {
            val isExport = passwordDialogMode == "export"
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
                        placeholder = { Text(strings.backupPasswordHint) }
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
@Composable
fun NoteCard(
    note: Note,
    strings: Strings,
    primary: Color,
    cardBg: Color,
    textColor: Color,
    subtextColor: Color,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val dateFormat = remember(strings.datePattern) { SimpleDateFormat(strings.datePattern, Locale.getDefault()) }
    val dateStr = dateFormat.format(Date(note.timestamp))

    Card(
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(5.dp)
                    .background(primary)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(14.dp)
            ) {
                Text(
                    text = note.title.ifBlank { strings.untitledNote },
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = textColor
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = ImageStore.cleanContent(note.content).ifBlank { strings.noContent },
                    style = MaterialTheme.typography.bodyMedium.copy(color = subtextColor),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        AppIcons.Schedule,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = subtextColor
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = dateStr,
                        style = MaterialTheme.typography.labelSmall.copy(color = subtextColor)
                    )
                }
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.align(Alignment.CenterVertically)
            ) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = strings.delete,
                    tint = subtextColor
                )
            }
        }
    }
}

// ─── Note content blocks (text + inline images) ────────────────
private sealed interface Block {
    data class Text(val value: TextFieldValue) : Block
    data class Image(val fileName: String) : Block
}

// Editor snapshot for undo/redo (title + content blocks).
private data class EditorSnapshot(val title: String, val blocks: List<Block>)

private fun parseBlocks(content: String): List<Block> {
    val regex = ImageStore.MARK_REGEX
    val out = mutableListOf<Block>()
    var last = 0
    for (m in regex.findAll(content)) {
        if (m.range.first > last) {
            out.add(Block.Text(TextFieldValue(parseRichText(content.substring(last, m.range.first)))))
        }
        out.add(Block.Image(m.value.substring(5, m.value.length - 1)))
        last = m.range.last + 1
    }
    if (last < content.length) {
        out.add(Block.Text(TextFieldValue(parseRichText(content.substring(last)))))
    }
    if (out.isEmpty()) out.add(Block.Text(TextFieldValue("")))
    return out
}

@Composable
private fun InlineImageBlock(
    fileName: String,
    context: Context,
    contentDescription: String,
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
                    .clickable(onClick = onOpen)
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(24.dp)
                    .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                    .clickable(onClick = onDelete)
            ) {
                Icon(
                    Icons.Default.Close,
                    contentDescription = null,
                    modifier = Modifier.padding(4.dp),
                    tint = Color.White
                )
            }
        }
    }
}

// ─── Note Editor Screen ───────────────────────────────────────
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun NoteEntryScreen(
    initialTitle: String = "",
    initialContent: String = "",
    initialTimestamp: Long = System.currentTimeMillis(),
    onNavigateUp: () -> Unit,
    onContentChange: (String, String) -> Unit,
    themeState: AppThemeState,
    autoFocusKeyboard: Boolean = false
) {
    var title by remember { mutableStateOf(initialTitle) }
    var blocks by remember { mutableStateOf(parseBlocks(initialContent)) }
    var focusIndex by remember { mutableIntStateOf(0) }
    var viewerImage by remember { mutableStateOf<String?>(null) }
    var showImageGallery by remember { mutableStateOf(false) }
    var showEditorMenu by remember { mutableStateOf(false) }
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
    val keyboardController = LocalSoftwareKeyboardController.current
    // Content Y position of each inserted image, used to scroll it to the center.
    var imageYPositions by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    // Editor viewport height, used to center the inserted image.
    var viewportHeight by remember { mutableIntStateOf(0) }
    // Top Y of the scroll container (below the fixed title), in root coordinates.
    var scrollContainerTop by remember { mutableIntStateOf(0) }
    val scrollState = rememberScrollState()
    val context = LocalContext.current
    val strings = resolveStrings(themeState.language)
    val primary = themeColorOf(themeState.themeColor).primary
    val scope = rememberCoroutineScope()

    // Auto-open the keyboard only when creating a brand-new note.
    LaunchedEffect(autoFocusKeyboard) {
        if (autoFocusKeyboard) {
            titleFocusRequester.requestFocus()
            keyboardController?.show()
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

    fun buildContent(): String = blocks.joinToString("") { b ->
        when (b) {
            is Block.Text -> serializeRichText(b.value.annotatedString)
            is Block.Image -> "[img:${b.fileName}]"
        }
    }

    /** Plain text variant (formatting markers stripped) for PDF export. */
    fun buildPlainContent(): String = blocks.joinToString("") { b ->
        when (b) {
            is Block.Text -> b.value.text
            is Block.Image -> "[img:${b.fileName}]"
        }
    }

    fun pushHistory() {
        undoStack = (undoStack + EditorSnapshot(title, blocks)).takeLast(50)
        redoStack = emptyList()
    }

    fun undo() {
        if (undoStack.isEmpty()) return
        redoStack = redoStack + EditorSnapshot(title, blocks)
        val prev = undoStack.last()
        undoStack = undoStack.dropLast(1)
        title = prev.title
        blocks = prev.blocks
    }

    fun redo() {
        if (redoStack.isEmpty()) return
        undoStack = undoStack + EditorSnapshot(title, blocks)
        val next = redoStack.last()
        redoStack = redoStack.dropLast(1)
        title = next.title
        blocks = next.blocks
    }

    fun insertImageBlock(fileName: String) {
        pushHistory()
        val newBlocks = blocks.toMutableList()
        if (newBlocks.isEmpty()) newBlocks.add(Block.Text(TextFieldValue("")))
        val idx = if (newBlocks.getOrNull(focusIndex) is Block.Text) focusIndex else 0
        val t = (newBlocks[idx] as Block.Text).value
        val sel = t.selection
        val annotated = t.annotatedString
        val before = annotated.subSequence(0, sel.start)
        val after = annotated.subSequence(sel.end, annotated.length)
        newBlocks[idx] = Block.Text(TextFieldValue(before))
        newBlocks.add(idx + 1, Block.Image(fileName))
        newBlocks.add(idx + 2, Block.Text(TextFieldValue(after)))
        blocks = newBlocks
        focusIndex = idx + 2
        // Keep the caret in the text block right below the image (selection
        // starts at 0 of that block) so it never jumps back to the top of the
        // note. The keyboard stays as it was, and the image is centered in the
        // viewport so the user sees the result and can keep typing below it.
        pendingFocus = idx + 2
        scope.launch {
            delay(120)
            val y = imageYPositions[fileName]
            if (y != null) {
                val contentY = y - scrollContainerTop
                scrollState.animateScrollTo(
                    (contentY - viewportHeight / 2).coerceAtLeast(0)
                )
            }
        }
    }

    fun updateTextBlock(index: Int, value: TextFieldValue) {
        val old = (blocks.getOrNull(index) as? Block.Text)?.value
        if (value != old) pushHistory()
        blocks = blocks.toMutableList().apply { this[index] = Block.Text(value) }
        focusIndex = index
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

    // Formatting: operate on the focused text block's selection (WYSIWYG
    // spans; stored as markdown markers on save via serializeRichText).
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
            this[idx] = Block.Text(TextFieldValue(newAnn, selection = sel))
        }
    }

    fun toggleBlockPrefix(prefix: String) {
        val idx = focusIndex
        val block = blocks.getOrNull(idx) as? Block.Text ?: return
        val t = block.value
        val ann = t.annotatedString
        val sel = t.selection
        val has = ann.text.startsWith(prefix)
        val newAnn = if (has) removeFromStart(ann, prefix.length) else prependToAnnotated(ann, prefix)
        pushHistory()
        val shift = if (has) -prefix.length else prefix.length
        val newSel = TextRange(
            (sel.start + shift).coerceAtLeast(0),
            (sel.end + shift).coerceAtLeast(0)
        )
        blocks = blocks.toMutableList().apply {
            this[idx] = Block.Text(TextFieldValue(newAnn, selection = newSel))
        }
    }

    fun toggleNumberedList() = toggleBlockPrefix("1. ")

    fun toggleIndent() = toggleBlockPrefix("\t")

    // Image picker: save the picked image, then insert it into the content at
    // the focused text block's caret position.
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
                        return@launch
                    }
                    insertImageBlock(fileName)
                }
            }
        }
    )

    fun launchImagePicker() {
        imagePicker.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    fun hasImageAccess(): Boolean = when {
        Build.VERSION.SDK_INT >= 34 -> {
            context.checkSelfPermission(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) == PackageManager.PERMISSION_GRANTED ||
                context.checkSelfPermission(Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED
        }
        Build.VERSION.SDK_INT >= 33 -> {
            context.checkSelfPermission(Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED
        }
        else -> {
            context.checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
        }
    }

    val imagePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { _ ->
            // Do NOT trust the granted flag. Some OEMs (vivo/OriginOS) report
            // granted=false even when the user picked "select photos" (limited
            // access) and limited access was really granted. Re-check the real
            // permission state: limited access still counts as granted, and the
            // media store then lists exactly the picked photos.
            if (hasImageAccess()) {
                showImageGallery = true
            } else {
                Toast.makeText(context, strings.imagePermissionDenied, Toast.LENGTH_SHORT).show()
                // No permission: fall back to the system photo picker.
                launchImagePicker()
            }
        }
    )

    // Ask the system for photo access first. The system permission dialog is
    // the ask; the system photo picker opens afterwards in either case.
    fun requestImageAccess() {
        val hasAccess = hasImageAccess()
        if (hasAccess) {
            // Already granted (full or limited): open the in-app gallery.
            // The media store returns all photos for full access and only the
            // picked photos for limited access.
            showImageGallery = true
        } else {
            val permission = if (Build.VERSION.SDK_INT >= 33) {
                Manifest.permission.READ_MEDIA_IMAGES
            } else {
                Manifest.permission.READ_EXTERNAL_STORAGE
            }
            imagePermissionLauncher.launch(permission)
        }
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

    val textColor = if (themeState.darkMode) DarkText else LightText
    val subtextColor = if (themeState.darkMode) DarkSubtext else LightSubtext
    val bgColor = if (themeState.darkMode) DarkSurface else LightSurface

    val fontScale = themeState.fontSize

    LaunchedEffect(title, blocks) {
        onContentChange(title, buildContent())
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    IconButton(onClick = onNavigateUp) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.back, tint = Color.White)
                    }
                },
                actions = {
                    IconButton(onClick = { undo() }, enabled = undoStack.isNotEmpty()) {
                        Icon(
                            AppIcons.Undo,
                            contentDescription = strings.undo,
                            tint = if (undoStack.isNotEmpty()) Color.White else Color.White.copy(alpha = 0.4f)
                        )
                    }
                    IconButton(onClick = { redo() }, enabled = redoStack.isNotEmpty()) {
                        Icon(
                            AppIcons.Redo,
                            contentDescription = strings.redo,
                            tint = if (redoStack.isNotEmpty()) Color.White else Color.White.copy(alpha = 0.4f)
                        )
                    }
                    Box {
                        IconButton(onClick = { showEditorMenu = true }) {
                            Icon(
                                Icons.Default.MoreVert,
                                contentDescription = strings.moreOptions,
                                tint = Color.White
                            )
                        }
                        DropdownMenu(
                            expanded = showEditorMenu,
                            onDismissRequest = { showEditorMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(strings.saveAsPdf) },
                                onClick = {
                                    showEditorMenu = false
                                    val safeTitle = title.ifBlank { "note" }.replace(Regex("[\\/:*?\"<>|]"), "_")
                                    pdfLauncher.launch("yournote_$safeTitle.pdf")
                                },
                                leadingIcon = { Icon(AppIcons.PictureAsPdf, contentDescription = null) }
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
        containerColor = bgColor
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Fixed title area: stays visible while content scrolls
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
                        cursorColor = primary
                    ),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(
                        onNext = { firstContentFocusRequester.requestFocus() }
                    )
                )
                HorizontalDivider(color = subtextColor.copy(alpha = 0.3f))
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .weight(1f)
                    .verticalScroll(scrollState)
                    .onSizeChanged { viewportHeight = it.height }
                    .onGloballyPositioned { coords ->
                        scrollContainerTop = coords.localToRoot(Offset.Zero).y.toInt()
                    }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp)
                ) {
                blocks.forEachIndexed { index, block ->
                    key(index) {
                        when (block) {
                            is Block.Text -> TextField(
                                value = block.value,
                                onValueChange = { updateTextBlock(index, it) },
                                placeholder = {
                                    if (index == 0) {
                                        Text(
                                            strings.contentPlaceholder,
                                            style = MaterialTheme.typography.bodyLarge.copy(
                                                color = subtextColor,
                                                fontSize = (16 * fontScale).sp
                                            )
                                        )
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
                                    .onFocusChanged { if (it.isFocused) focusIndex = index },
                                textStyle = MaterialTheme.typography.bodyLarge.copy(
                                    color = textColor,
                                    fontSize = (16 * fontScale).sp,
                                    lineHeight = (24 * fontScale).sp
                                ),
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedContainerColor = Color.Transparent,
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent,
                                    cursorColor = primary
                                )
                            )
                            is Block.Image -> Box(
                                modifier = Modifier.onGloballyPositioned { coords ->
                                    imageYPositions = imageYPositions +
                                        (block.fileName to coords.localToRoot(Offset.Zero).y.toInt())
                                }
                            ) {
                                InlineImageBlock(
                                    fileName = block.fileName,
                                    context = context,
                                    contentDescription = strings.image,
                                    onOpen = { viewerImage = block.fileName },
                                    onDelete = { removeImageBlock(index, block.fileName) }
                                )
                            }
                        }
                    }
                }
            }
            }

            // In-app gallery after photo access is granted
            if (showImageGallery) {
                ImageGalleryDialog(
                    strings = strings,
                    onFallbackToSystemPicker = {
                        showImageGallery = false
                        launchImagePicker()
                    },
                    onPick = { uri ->
                        showImageGallery = false
                        scope.launch {
                            val fileName = withContext(Dispatchers.IO) {
                                ImageStore.saveImage(context, uri)
                            }
                            if (fileName == null) {
                                Toast.makeText(context, strings.imageAddFailed, Toast.LENGTH_SHORT).show()
                            } else {
                                insertImageBlock(fileName)
                            }
                        }
                    },
                    onDismiss = { showImageGallery = false }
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
                                .clickable { viewerImage = null },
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

            // Bottom status bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    strings.autoSaved,
                    style = MaterialTheme.typography.labelSmall.copy(color = primary),
                    fontWeight = FontWeight.Medium
                )
            }

            // Formatting toolbar: image entry + text formats. imePadding keeps
            // it directly above the soft keyboard while it is open.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding()
                    .background(bgColor)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                EditorToolbarButton(
                    label = strings.addImage,
                    onClick = { requestImageAccess() }
                ) {
                    Icon(AppIcons.AddPhotoAlternate, contentDescription = strings.addImage, tint = primary)
                }
                EditorToolbarButton(
                    label = strings.bold,
                    onClick = { applyFormat(FormatStyle.Bold) }
                ) {
                    Icon(AppIcons.FormatBold, contentDescription = strings.bold, tint = primary)
                }
                EditorToolbarButton(
                    label = strings.italic,
                    onClick = { applyFormat(FormatStyle.Italic) }
                ) {
                    Icon(AppIcons.FormatItalic, contentDescription = strings.italic, tint = primary)
                }
                EditorToolbarButton(
                    label = strings.strikethrough,
                    onClick = { applyFormat(FormatStyle.Strikethrough) }
                ) {
                    Icon(AppIcons.FormatStrikethrough, contentDescription = strings.strikethrough, tint = primary)
                }
                EditorToolbarButton(
                    label = strings.numberedList,
                    onClick = { toggleNumberedList() }
                ) {
                    Icon(AppIcons.FormatListNumbered, contentDescription = strings.numberedList, tint = primary)
                }
                EditorToolbarButton(
                    label = strings.indent,
                    onClick = { toggleIndent() }
                ) {
                    Icon(AppIcons.FormatIndentIncrease, contentDescription = strings.indent, tint = primary)
                }
            }
        }
    }
}

/** One tappable button of the editor's bottom formatting toolbar. */
@Composable
private fun EditorToolbarButton(
    label: String,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}
// ─── Settings Screen ──────────────────────────────────────────
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onNavigateUp: () -> Unit,
    themeState: AppThemeState,
    settingsManager: SettingsManager,
    viewModel: NotesViewModel
) {
    val context = LocalContext.current
    var showClearDialog by remember { mutableStateOf(false) }
    val strings = resolveStrings(themeState.language)
    val primary = themeColorOf(themeState.themeColor).primary
    val textColor = if (themeState.darkMode) DarkText else LightText
    val subtextColor = if (themeState.darkMode) DarkSubtext else LightSubtext
    val cardBg = if (themeState.darkMode) DarkSurface else LightSurface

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
            // Appearance section
            item {
                SettingsSectionCard(title = strings.appearance, icon = AppIcons.Palette, cardBg = cardBg, textColor = textColor) {
                    // Dark mode toggle
                    SettingsRow(
                        icon = AppIcons.DarkMode,
                        title = strings.darkMode,
                        subtitle = strings.darkModeDesc,
                        textColor = textColor,
                        subtextColor = subtextColor
                    ) {
                        Switch(
                            checked = themeState.darkMode,
                            onCheckedChange = {
                                themeState.darkMode = it
                                settingsManager.darkMode = it
                            }
                        )
                    }
                    HorizontalDivider(color = subtextColor.copy(alpha = 0.2f))
                    // Font size
                    SettingsRow(
                        icon = AppIcons.FormatSize,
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
                        icon = AppIcons.Colorize,
                        iconTint = primary,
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
                        icon = AppIcons.Language,
                        title = strings.language,
                        subtitle = strings.languageDesc,
                        textColor = textColor,
                        subtextColor = subtextColor
                    ) {
                        var expanded by remember { mutableStateOf(false) }
                        val langOptions = listOf(
                            strings.languageSystem to "system",
                            "中文" to "zh",
                            "English" to "en"
                        )
                        val currentLabel = when (themeState.language) {
                            "zh" -> "中文"
                            "en" -> "English"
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
                        icon = AppIcons.Sort,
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
                SettingsSectionCard(title = strings.data, icon = AppIcons.Storage, cardBg = cardBg, textColor = textColor) {
                    SettingsRow(
                        icon = Icons.Default.Delete,
                        title = strings.clearAllNotes,
                        subtitle = strings.clearAllNotesDesc,
                        textColor = Color.Red,
                        subtextColor = subtextColor
                    ) {
                        TextButton(onClick = { showClearDialog = true }) {
                            Text(strings.clear, color = Color.Red)
                        }
                    }
                }
            }

            // About section
            item {
                SettingsSectionCard(title = strings.about, icon = Icons.Default.Info, cardBg = cardBg, textColor = textColor) {
                    SettingsRow(
                        icon = Icons.Default.DateRange,
                        iconPainter = painterResource(R.drawable.app_icon),
                        title = strings.appName,
                        subtitle = strings.version("0.0.6"),
                        textColor = textColor,
                        subtextColor = subtextColor
                    ) {
                        // No action
                    }
                    HorizontalDivider(color = subtextColor.copy(alpha = 0.2f))
                    SettingsRow(
                        icon = AppIcons.Code,
                        title = strings.inspiredBy,
                        subtitle = strings.inspiredByDesc,
                        textColor = textColor,
                        subtextColor = subtextColor
                    ) {}
                }
            }
        }

        if (showClearDialog) {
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
    }
}

// ─── Settings UI Helpers ──────────────────────────────────────
@Composable
fun SettingsSectionCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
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
                Icon(icon, contentDescription = null, tint = textColor, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Text(title, fontWeight = FontWeight.Bold, color = textColor, style = MaterialTheme.typography.titleSmall)
            }
            content()
        }
    }
}

@Composable
fun SettingsRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color = AppPrimary,
    title: String,
    subtitle: String,
    textColor: Color,
    subtextColor: Color,
    iconPainter: Painter? = null,
    trailing: @Composable () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (iconPainter != null) {
            Image(
                iconPainter,
                contentDescription = null,
                modifier = Modifier
                    .size(22.dp)
                    .clip(RoundedCornerShape(percent = 22))
            )
        } else {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(22.dp))
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = textColor, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            if (subtitle.isNotBlank()) {
                Text(subtitle, color = subtextColor, style = MaterialTheme.typography.labelSmall)
            }
        }
        trailing()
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
