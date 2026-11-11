package com.yournote.app

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.graphics.Color

/**
 * Quick-note capture sheet, opened straight from the persistent notification.
 *
 * The notification used to rely on an inline RemoteInput: the user had to tap
 * the little arrow first, and while the save ran Android kept the reply field
 * spinning. This activity replaces that path — one tap on the notification
 * opens a focused editor with the keyboard already up, and saving closes the
 * sheet immediately and lands on the new note in the main editor screen.
 */
class QuickNoteActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Show the keyboard as soon as the sheet appears: the whole point is
        // that the user starts typing without an extra tap.
        window.setSoftInputMode(
            WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE or
                WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        )
        val strings = resolveStrings(SettingsManager(this).language)
        val settings = SettingsManager(this)
        val theme = themeColorOf(settings.themeColor)

        setContent {
            val scheme = if (settings.darkMode) {
                darkColorScheme(
                    primary = theme.primary,
                    background = DarkBg,
                    surface = DarkSurface,
                    onBackground = DarkText,
                    onSurface = DarkText
                )
            } else {
                lightColorScheme(
                    primary = theme.primary,
                    background = LightBg,
                    surface = LightSurface,
                    onBackground = LightText,
                    onSurface = LightText
                )
            }
            MaterialTheme(colorScheme = scheme) {
                var text by remember { mutableStateOf("") }
                var saving by remember { mutableStateOf(false) }
                val focus = remember { FocusRequester() }
                val keyboard = LocalSoftwareKeyboardController.current

                fun submit() {
                    val body = text.trim()
                    if (body.isEmpty()) {
                        Toast.makeText(this@QuickNoteActivity, strings.quickNoteEmptyToast, Toast.LENGTH_SHORT).show()
                        return
                    }
                    if (saving) return
                    // With E2EE on and the vault locked the text cannot be
                    // encrypted, and writing it as plaintext would quietly
                    // break the "notes are encrypted" promise. Ask to unlock
                    // instead of degrading the store.
                    if (E2eeManager.isEnabled(this@QuickNoteActivity) && E2eeManager.isLocked(this@QuickNoteActivity)) {
                        Toast.makeText(this@QuickNoteActivity, strings.quickNoteNeedUnlock, Toast.LENGTH_SHORT).show()
                        openMain(noteId = 0)
                        return
                    }
                    saving = true
                    lifecycleScope.launch {
                        val id = withContext(Dispatchers.IO) {
                            runCatching { QuickNoteManager.saveNote(this@QuickNoteActivity, body) }.getOrDefault(0)
                        }
                        saving = false
                        if (id > 0) openMain(id)
                        else Toast.makeText(this@QuickNoteActivity, strings.quickNoteSaveFailed, Toast.LENGTH_SHORT).show()
                    }
                }

                Surface(
                    color = scheme.surface,
                    shape = RoundedCornerShape(20.dp),
                    tonalElevation = 4.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Column(Modifier.padding(20.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(strings.quickNoteSheetTitle, style = MaterialTheme.typography.titleLarge)
                        }
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = text,
                            onValueChange = { text = it },
                            placeholder = { Text(strings.quickNoteInputHint) },
                            minLines = 3,
                            maxLines = 6,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { submit() }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focus)
                        )
                        Spacer(Modifier.height(16.dp))
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = { finish() }) {
                                Text(strings.cancel, color = if (settings.darkMode) DarkSubtext else LightSubtext)
                            }
                            Spacer(Modifier.padding(horizontal = 4.dp))
                            Button(onClick = { submit() }, enabled = !saving) {
                                Text(strings.quickNoteSave)
                            }
                        }
                    }
                }

                LaunchedEffect(Unit) {
                    focus.requestFocus()
                    keyboard?.show()
                }
            }
        }
    }

    /** Close the sheet and open the saved note in the main editor. */
    private fun openMain(noteId: Int) {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
            if (noteId > 0) putExtra(NoteWidgetProvider.EXTRA_NOTE_ID, noteId)
        }
        startActivity(intent)
        finish()
    }
}
