"""Settings dialog: editor font size, dark mode toggle."""
from __future__ import annotations

from PySide6.QtCore import Qt
from PySide6.QtWidgets import (
    QDialog, QVBoxLayout, QHBoxLayout, QLabel, QSpinBox,
    QCheckBox, QPushButton,
)


class SettingsDialog(QDialog):
    def __init__(self, prefs: dict, parent=None):
        super().__init__(parent)
        self.setWindowTitle("Settings")
        self.setModal(True)
        self.setMinimumWidth(360)

        self._font_size = QSpinBox()
        self._font_size.setRange(10, 28)
        self._font_size.setValue(prefs.get("editor_font_size", 14))

        self._dark = QCheckBox("Dark mode")
        self._dark.setChecked(prefs.get("dark_mode", False))

        ok = QPushButton("Save")
        ok.setObjectName("primary")
        ok.clicked.connect(self.accept)
        cancel = QPushButton("Cancel")
        cancel.clicked.connect(self.reject)

        row1 = QHBoxLayout(); row1.addWidget(QLabel("Editor font size:")); row1.addStretch(); row1.addWidget(self._font_size)
        btns = QHBoxLayout(); btns.addStretch(); btns.addWidget(cancel); btns.addWidget(ok)

        layout = QVBoxLayout(self)
        layout.addLayout(row1)
        layout.addWidget(self._dark)
        layout.addLayout(btns)

    def values(self) -> dict:
        return {
            "editor_font_size": self._font_size.value(),
            "dark_mode": self._dark.isChecked(),
        }
