"""Left panel: search box + note list + tag filter."""
from __future__ import annotations

import time
from PySide6.QtCore import Qt, Signal
from PySide6.QtGui import QColor
from PySide6.QtWidgets import (
    QWidget, QVBoxLayout, QHBoxLayout, QLineEdit, QListWidget,
    QListWidgetItem, QPushButton, QComboBox, QLabel,
)
from .. import db
from ..db import Note


class NoteListPanel(QWidget):
    note_selected = Signal(int)  # note_id
    new_note_requested = Signal()
    rename_requested = Signal(int)  # note_id

    def __init__(self, parent=None):
        super().__init__(parent)
        self._show_trashed = False
        self._sort = "updated"

        self._search = QLineEdit()
        self._search.setPlaceholderText("Search notes…")
        self._search.textChanged.connect(self.refresh)

        self._tag_filter = QComboBox()
        self._tag_filter.addItem("All tags", None)
        for t in db.all_tags():
            self._tag_filter.addItem(t, t)
        self._tag_filter.currentIndexChanged.connect(self.refresh)

        self._list = QListWidget()
        self._list.currentItemChanged.connect(self._on_current)
        self._list.itemDoubleClicked.connect(self._on_double)

        self._new_btn = QPushButton("+ New note")
        self._new_btn.setObjectName("primary")
        self._new_btn.clicked.connect(self.new_note_requested.emit)

        top = QHBoxLayout()
        top.addWidget(self._search, 1)
        top.addWidget(self._tag_filter, 1)

        layout = QVBoxLayout(self)
        layout.setContentsMargins(8, 8, 8, 8)
        layout.setSpacing(6)
        layout.addLayout(top)
        layout.addWidget(self._list, 1)
        layout.addWidget(self._new_btn)

        self.refresh()

    def set_show_trashed(self, on: bool) -> None:
        self._show_trashed = on
        self._new_btn.setVisible(not on)
        self.refresh()

    def is_showing_trashed(self) -> bool:
        return self._show_trashed

    def set_sort(self, mode: str) -> None:
        self._sort = mode
        self.refresh()

    def refresh(self) -> None:
        search = self._search.text().strip()
        tag = self._tag_filter.currentData() if not self._show_trashed else None
        current_id = self.current_note_id()
        self._list.blockSignals(True)
        self._list.clear()
        notes = db.list_notes(include_trashed=self._show_trashed, search=search, tag=tag, sort=self._sort)
        for n in notes:
            title = n.title.strip() or "(untitled)"
            ts = time.strftime("%m-%d %H:%M", time.localtime(n.updated_at))
            prefix = ""
            if n.trashed:
                prefix = "🗑 "
            elif n.pinned:
                prefix = "📌 "
            tags = ("  " + " ".join(f"#{t}" for t in n.tags)) if n.tags else ""
            color_dot = f"<span style='color:{n.color or 'transparent'}'>●</span> " if n.color else ""
            item = QListWidgetItem(f"{prefix}{color_dot}{title}\n  <span style='color:#8b949e;font-size:11px'>{ts}{tags}</span>")
            item.setData(Qt.UserRole, n.id)
            if n.color:
                item.setForeground(QColor(n.color))
            self._list.addItem(item)
            if current_id and n.id == current_id:
                self._list.setCurrentItem(item)
        self._list.blockSignals(False)

    def refresh_tags(self) -> None:
        current = self._tag_filter.currentData()
        self._tag_filter.blockSignals(True)
        self._tag_filter.clear()
        self._tag_filter.addItem("All tags", None)
        for t in db.all_tags():
            self._tag_filter.addItem(t, t)
        if current:
            idx = self._tag_filter.findData(current)
            if idx >= 0:
                self._tag_filter.setCurrentIndex(idx)
        self._tag_filter.blockSignals(False)

    def current_note_id(self) -> int | None:
        item = self._list.currentItem()
        return item.data(Qt.UserRole) if item else None

    def select_note(self, note_id: int) -> None:
        for i in range(self._list.count()):
            it = self._list.item(i)
            if it.data(Qt.UserRole) == note_id:
                self._list.setCurrentItem(it)
                return

    def _on_current(self, cur, _prev):
        if cur:
            self.note_selected.emit(cur.data(Qt.UserRole))

    def _on_double(self, item):
        if item:
            self.rename_requested.emit(item.data(Qt.UserRole))
