"""Settings dialog: general, cloud sync, and customizable keyboard shortcuts."""
from __future__ import annotations

from PySide6.QtGui import QKeySequence
from PySide6.QtCore import Qt
from PySide6.QtWidgets import (
    QDialog, QVBoxLayout, QHBoxLayout, QLabel, QSpinBox,
    QCheckBox, QPushButton, QLineEdit, QTabWidget, QWidget,
    QFormLayout, QKeySequenceEdit, QScrollArea,
)


# Customizable actions: key -> (label, default shortcut)
CUSTOMIZABLE_SHORTCUTS = [
    ("new_note",        "New note",                "Ctrl+N"),
    ("export_md",       "Export current as Markdown", "Ctrl+E"),
    ("export_zip",      "Export current as .zip",  "Ctrl+Shift+E"),
    ("find",            "Find in editor",          "Ctrl+F"),
    ("focus_mode",      "Focus mode",              "Ctrl+J"),
    ("daily_note",      "New daily note",          "Ctrl+Alt+N"),
    ("print",           "Print",                   "Ctrl+P"),
    ("undo_delete",     "Undo delete (restore)",   "Ctrl+Shift+Z"),
    ("new_from_tpl",    "New note from template",  "Ctrl+Shift+T"),
    ("settings",        "Open settings",           "Ctrl+,"),
]


class SettingsDialog(QDialog):
    def __init__(self, prefs: dict, parent=None):
        super().__init__(parent)
        self.setWindowTitle("Settings")
        self.setModal(True)
        self.setMinimumWidth(480)
        self.setMinimumHeight(420)

        tabs = QTabWidget(self)

        # ---------- General tab ----------
        gen = QWidget()
        gl = QVBoxLayout(gen)

        self._font_size = QSpinBox()
        self._font_size.setRange(10, 28)
        self._font_size.setValue(prefs.get("editor_font_size", 14))

        self._dark = QCheckBox("Dark mode")
        self._dark.setChecked(prefs.get("dark_mode", False))

        self._maximize = QCheckBox("Maximize window on start")
        self._maximize.setChecked(prefs.get("maximize_on_start", False))

        row1 = QHBoxLayout(); row1.addWidget(QLabel("Editor font size:")); row1.addStretch(); row1.addWidget(self._font_size)
        gl.addLayout(row1)
        gl.addWidget(self._dark)
        gl.addWidget(self._maximize)
        gl.addSpacing(12)

        self._worker_url = QLineEdit(prefs.get("cloud_worker_url", ""))
        self._worker_url.setPlaceholderText("https://yournote-sync.example.workers.dev")

        self._worker_token = QLineEdit(prefs.get("cloud_worker_token", ""))
        self._worker_token.setPlaceholderText("Bearer token")
        self._worker_token.setEchoMode(QLineEdit.Password)

        gl.addWidget(QLabel("Cloud sync (Cloudflare Worker -> R2)"))
        row2 = QHBoxLayout(); row2.addWidget(QLabel("Worker URL:")); row2.addWidget(self._worker_url)
        row3 = QHBoxLayout(); row3.addWidget(QLabel("Token:")); row3.addWidget(self._worker_token)
        gl.addLayout(row2)
        gl.addLayout(row3)
        gl.addStretch()

        tabs.addTab(gen, "General")

        # ---------- Shortcuts tab ----------
        sc = QWidget()
        sl = QVBoxLayout(sc)
        form = QFormLayout()
        self._shortcut_editors: dict[str, QKeySequenceEdit] = {}
        saved = prefs.get("shortcuts", {}) or {}
        for key, label, default in CUSTOMIZABLE_SHORTCUTS:
            ed = QKeySequenceEdit()
            seq = saved.get(key, default) or default
            ed.setKeySequence(QKeySequence(seq))
            form.addRow(QLabel(label), ed)
            self._shortcut_editors[key] = ed
        sl.addLayout(form)
        hint = QLabel("Click a field, then press the key combination. Clear a field to reset to default.")
        hint.setWordWrap(True)
        hint.setStyleSheet("color: gray; font-size: 11px;")
        sl.addWidget(hint)
        sl.addStretch()

        scroll = QScrollArea()
        scroll.setWidget(sc)
        scroll.setWidgetResizable(True)
        tabs.addTab(scroll, "Shortcuts")

        # ---------- Buttons ----------
        ok = QPushButton("Save")
        ok.setObjectName("primary")
        ok.clicked.connect(self.accept)
        cancel = QPushButton("Cancel")
        cancel.clicked.connect(self.reject)
        btns = QHBoxLayout(); btns.addStretch(); btns.addWidget(cancel); btns.addWidget(ok)

        layout = QVBoxLayout(self)
        layout.addWidget(tabs)
        layout.addLayout(btns)

    def values(self) -> dict:
        shortcuts = {}
        for key, _label, default in CUSTOMIZABLE_SHORTCUTS:
            seq = self._shortcut_editors[key].keySequence().toString().strip()
            shortcuts[key] = seq if seq else default
        return {
            "editor_font_size": self._font_size.value(),
            "dark_mode": self._dark.isChecked(),
            "maximize_on_start": self._maximize.isChecked(),
            "cloud_worker_url": self._worker_url.text().strip(),
            "cloud_worker_token": self._worker_token.text().strip(),
            "shortcuts": shortcuts,
        }
