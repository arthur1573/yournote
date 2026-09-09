# -*- coding: utf-8 -*-
import io

def patch(path, old, new, expect=1):
    with io.open(path, 'r', encoding='utf-8', newline='') as f:
        text = f.read()
    eol = '\r\n' if '\r\n' in text else '\n'
    norm = text.replace('\r\n', '\n')
    n = norm.count(old)
    assert n == expect, '{}: expected {} occurrence(s), found {}'.format(path, expect, n)
    norm = norm.replace(old, new)
    if eol == '\r\n':
        norm = norm.replace('\n', '\r\n')
    with io.open(path, 'w', encoding='utf-8', newline='') as f:
        f.write(norm)
    print('OK {}'.format(path))

m = r'<project-dir>\src\main\AndroidManifest.xml'
patch(m,
'''        <activity
            android:name="com.yournote.yournote.MainActivity"
            android:exported="true"
            android:label="@string/app_name"
            android:theme="@android:style/Theme.Material.Light.NoActionBar">''',
'''        <activity
            android:name="com.yournote.yournote.MainActivity"
            android:exported="true"
            android:label="@string/app_name"
            android:windowSoftInputMode="adjustResize"
            android:theme="@android:style/Theme.Material.Light.NoActionBar">''')

p = r'<project-dir>\src\main\java\com\yournote\yournote\MainActivity.kt'

# imports
patch(p,
'''import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape''',
'''import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll''')

patch(p,
'''import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler''',
'''import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.enableEdgeToEdge''')

# edge-to-edge in onCreate
patch(p,
'''    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settingsManager = SettingsManager(this)''',
'''    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        settingsManager = SettingsManager(this)''')

# NoteEntryScreen: add scroll + bring-into-view state
patch(p,
'''    val fontScale = themeState.fontSize

    LaunchedEffect(title, content) {
        onContentChange(title, content)
    }''',
'''    val fontScale = themeState.fontSize
    val contentScrollState = rememberScrollState()
    val contentBringIntoView = remember { BringIntoViewRequester() }
    val imeBottom = WindowInsets.ime.asPaddingValues().calculateBottomPadding()
    // When the keyboard opens, scroll the content caret into the visible area
    // right above the keyboard.
    LaunchedEffect(imeBottom) {
        if (imeBottom > 0.dp) {
            contentBringIntoView.bringIntoView()
        }
    }

    LaunchedEffect(title, content) {
        onContentChange(title, content)
    }''')

# Scaffold + content column: lift above keyboard
patch(p,
'''        containerColor = bgColor
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 20.dp, vertical = 10.dp)
        ) {''',
'''        modifier = Modifier.imePadding(),
        containerColor = bgColor
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 10.dp)
        ) {''')

# Content editor: scrollable container + bring-into-view on caret
patch(p,
'''            TextField(
                value = content,
                onValueChange = { content = it },
                placeholder = {
                    Text(
                        strings.contentPlaceholder,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            color = subtextColor,
                            fontSize = (16 * fontScale).sp
                        )
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .focusRequester(contentFocusRequester),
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
            )''',
'''            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(contentScrollState)
                ) {
                    TextField(
                        value = content,
                        onValueChange = { content = it },
                        placeholder = {
                            Text(
                                strings.contentPlaceholder,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    color = subtextColor,
                                    fontSize = (16 * fontScale).sp
                                )
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(contentFocusRequester)
                            .bringIntoViewRequester(contentBringIntoView),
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
                }
            }''')

print('DONE')
