"""Left panel: search box + note list + tag chips multi-filter."""
from __future__ import annotations

import time
from PySide6.QtCore import Qt, Signal, QMimeData
from PySide6.QtGui import QColor, QDrag
from PySide6.QtWidgets import (
    QWidget, QVBoxLayout, QHBoxLayout, QLineEdit, QListWidget,
    QListWidgetItem, QPushButton, QComboBox, QLabel, QAbstractItemView,
    QScrollArea, QButtonGroup,
)
from .. import db
from ..db import Note


def _fmt_relative(ts: int) -> str:
    """Human-friendly relative time: just now / 5m ago / 2h ago / 3d ago, else date."""
    diff = max(0, int(time.time()) - int(ts))
    if diff < 60:
        return "just now"
    if diff < 3600:
        return f"{diff // 60}m ago"
    if diff < 86400:
        return f"{diff // 3600}h ago"
    if diff < 86400 * 30:
        return f"{diff // 86400}d ago"
    return time.strftime("%Y-%m-%d", time.localtime(ts))


class NoteListPanel(QWidget):
    note_selected = Signal(int)  # note_id
    new_note_requested = Signal()
    rename_requested = Signal(int)  # note_id
    delete_requested = Signal(int)
    pin_requested = Signal(int)
    move_top_requested = Signal(int)
    move_bottom_requested = Signal(int)
    lock_requested = Signal(int)
    duplicate_requested = Signal(int)
    export_md_requested = Signal(int)
    copy_title_requested = Signal(int)
    copy_content_requested = Signal(int)
    copy_wikilink_requested = Signal(int)
    open_data_requested = Signal()
    open_browser_requested = Signal(int)
    sort_by_title_requested = Signal()
    sort_by_created_requested = Signal()
    sort_by_updated_requested = Signal()
    copy_created_requested = Signal(int)
    copy_modified_requested = Signal(int)
    copy_wordcount_requested = Signal(int)
    copy_wikilink_requested = Signal(int)
    export_json_requested = Signal(int)
    export_html_requested = Signal(int)
    reminder_requested = Signal(int)
    # v22: multi-select batch ops
    batch_delete_requested = Signal(list)        # list[note_id]
    batch_add_tag_requested = Signal(list, str)  # list[note_id], tag
    batch_remove_tag_requested = Signal(list, str)

    def __init__(self, parent=None):
        super().__init__(parent)
        self._show_trashed = False
        self._sort = "updated"
        self._selected_tags: set[str] = set()

        from PySide6.QtWidgets import QComboBox
        self._search = QComboBox()
        self._search.setEditable(True)
        self._search.setPlaceholderText("Search…  tag:work  created:>2026-10-01  updated:<2026-09")
        self._search.setInsertPolicy(QComboBox.NoInsert)
        self._search.editTextChanged.connect(self.refresh)
        self._search.lineEdit().returnPressed.connect(self._save_search_history)
        from PySide6.QtGui import QShortcut, QKeySequence
        QShortcut(QKeySequence("Escape"), self._search.lineEdit(),
                  lambda: self._search.lineEdit().setText(""))
        self._search_history: list[str] = []

        # tag chips row (scrollable horizontal)
        self._chips_row = QWidget()
        self._chips_layout = QHBoxLayout(self._chips_row)
        self._chips_layout.setContentsMargins(0, 0, 0, 0)
        self._chips_layout.setSpacing(4)
        self._chips_group = QButtonGroup(self)
        self._chips_group.setExclusive(False)
        self._chips_group.buttonToggled.connect(self._on_chip_toggled)
        self._refresh_chips()

        self._list = QListWidget()
        self._list.currentItemChanged.connect(self._on_current)
        self._list.itemDoubleClicked.connect(self._on_double)
        self._list.setDragDropMode(QAbstractItemView.InternalMove)
        self._list.setDefaultDropAction(Qt.MoveAction)
        # v22: ExtendedSelection so Ctrl/Shift multi-select works for batch ops
        self._list.setSelectionMode(QAbstractItemView.ExtendedSelection)
        self._list.model().rowsMoved.connect(self._on_rows_moved)
        self._list.setContextMenuPolicy(Qt.CustomContextMenu)
        self._list.customContextMenuRequested.connect(self._show_context_menu)

        self._results = QListWidget()
        self._results.setMaximumHeight(140)
        self._results.itemActivated.connect(self._on_result_activated)
        self._results_label = QLabel("")
        self._results_label.setStyleSheet("color:#8b949e;font-size:11px;")
        self._results.setVisible(False)
        self._results_label.setVisible(False)

        self._new_btn = QPushButton("+ New note")
        self._new_btn.setObjectName("primary")
        self._new_btn.clicked.connect(self.new_note_requested.emit)

        layout = QVBoxLayout(self)
        layout.setContentsMargins(8, 8, 8, 8)
        layout.setSpacing(6)
        layout.addWidget(self._search)
        self._clear_btn = QPushButton("×")
        self._clear_btn.setFixedWidth(28)
        self._clear_btn.setToolTip("Clear search")
        self._clear_btn.clicked.connect(lambda: (self._search.setEditText(""), self._search.lineEdit().setFocus()))
        layout.addWidget(self._clear_btn)
        layout.addWidget(self._chips_row)
        layout.addWidget(self._list, 1)
        layout.addWidget(self._results_label)
        layout.addWidget(self._results)
        layout.addWidget(self._new_btn)

        self.refresh()

    def _refresh_chips(self) -> None:
        # clear old chips
        for b in self._chips_group.buttons():
            self._chips_group.removeButton(b)
            self._chips_layout.removeWidget(b)
            b.deleteLater()
        for t in db.all_tags():
            btn = QPushButton(f"#{t}")
            btn.setCheckable(True)
            btn.setMaximumHeight(22)
            btn.setStyleSheet("QPushButton{padding:2px 8px;font-size:11px;border-radius:9px;border:1px solid #444;}"
                              "QPushButton:checked{background:#0969da;color:white;border-color:#0969da;}")
            self._chips_group.addButton(btn)
            self._chips_layout.addWidget(btn)
        self._chips_layout.addStretch(1)

    def _save_search_history(self) -> None:
        text = self._search.currentText().strip()
        if not text:
            return
        if text in self._search_history:
            self._search_history.remove(text)
        self._search_history.insert(0, text)
        self._search_history = self._search_history[:20]
        self._search.clear()
        self._search.addItems(self._search_history)
        self._search.setEditText(text)

    def _on_chip_toggled(self, button: QPushButton, checked: bool) -> None:
        tag = button.text().lstrip("#")
        if checked:
            self._selected_tags.add(tag)
        else:
            self._selected_tags.discard(tag)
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
        raw = self._search.currentText().strip()
        # parse "tag:xxx" / "created:>YYYY-MM-DD" / "updated:<..." filters from search box
        inline_tags: list[str] = []
        parts: list[str] = []
        date_filters: dict[str, int] = {}
        import time as _time_mod
        def _parse_date(s: str) -> int | None:
            s = s.strip()
            for fmt in ("%Y-%m-%d", "%Y/%m/%d", "%Y%m%d"):
                try:
                    return int(_time_mod.mktime(_time_mod.strptime(s, fmt)))
                except ValueError:
                    continue
            return None
        for tok in raw.split():
            low = tok.lower()
            if low.startswith("tag:") and len(tok) > 4:
                inline_tags.append(tok[4:].lstrip("#"))
            elif low.startswith("created:") and len(tok) > 8:
                spec = tok[8:]
                if spec.startswith(">="):
                    date_filters["created_after"] = _parse_date(spec[2:])
                elif spec.startswith(">"):
                    d = _parse_date(spec[1:])
                    if d is not None:
                        date_filters["created_after"] = d
                elif spec.startswith("<="):
                    d = _parse_date(spec[2:])
                    if d is not None:
                        date_filters["created_before"] = d + 86400
                elif spec.startswith("<"):
                    date_filters["created_before"] = _parse_date(spec[1:])
                else:
                    d = _parse_date(spec)
                    if d is not None:
                        date_filters["created_after"] = d
                        date_filters["created_before"] = d + 86400
            elif low.startswith("updated:") and len(tok) > 8:
                spec = tok[8:]
                if spec.startswith(">="):
                    date_filters["updated_after"] = _parse_date(spec[2:])
                elif spec.startswith(">"):
                    d = _parse_date(spec[1:])
                    if d is not None:
                        date_filters["updated_after"] = d
                elif spec.startswith("<="):
                    d = _parse_date(spec[2:])
                    if d is not None:
                        date_filters["updated_before"] = d + 86400
                elif spec.startswith("<"):
                    date_filters["updated_before"] = _parse_date(spec[1:])
                else:
                    d = _parse_date(spec)
                    if d is not None:
                        date_filters["updated_after"] = d
                        date_filters["updated_before"] = d + 86400
            else:
                parts.append(tok)
        search = " ".join(parts).strip()
        tags = list(self._selected_tags) + inline_tags if not self._show_trashed else []
        current_id = self.current_note_id()
        self._list.blockSignals(True)
        self._list.clear()
        notes = db.list_notes(include_trashed=self._show_trashed, search=search, tag=tags, sort=self._sort,
                              **{k: v for k, v in date_filters.items() if v is not None})
        for n in notes:
            title = n.title.strip() or "(untitled)"
            ts = _fmt_relative(n.updated_at)
            prefix = ""
            if n.trashed:
                prefix = "🗑 "
            elif n.pinned:
                prefix = "📌 "
            tags = ("  " + " ".join(f"#{t}" for t in n.tags)) if n.tags else ""
            color_dot = f"<span style='color:{n.color or 'transparent'}'>●</span> " if n.color else ""
            lock_icon = "🔒 " if n.locked else ""
            rem_icon = "⏰ " if n.reminder_at else ""
            display_title = "(Locked)" if n.locked else title
            wc = len(n.body.split())
            rem_txt = ""
            if n.reminder_at:
                import time as _rt
                rem_txt = " · ⏰ " + _rt.strftime("%m-%d %H:%M", _rt.localtime(n.reminder_at))
            item = QListWidgetItem(f"{prefix}{lock_icon}{rem_icon}{color_dot}{display_title}\n  <span style='color:#8b949e;font-size:11px'>{ts} · {wc}w{tags}{rem_txt}</span>")
            item.setData(Qt.UserRole, n.id)
            import time as _t
            c_str = _t.strftime("%Y-%m-%d %H:%M", _t.localtime(n.created_at))
            u_str = _t.strftime("%Y-%m-%d %H:%M", _t.localtime(n.updated_at))
            item.setToolTip(f"Created: {c_str}\nModified: {u_str}\nTags: {', '.join(n.tags) or '(none)'}")
            if n.color:
                item.setForeground(QColor(n.color))
            self._list.addItem(item)
            if current_id and n.id == current_id:
                self._list.setCurrentItem(item)
        self._list.blockSignals(False)
        # fill global search results snippets
        self._results.clear()
        self._results.blockSignals(True)
        if search:
            snippets = db.search_snippets(search, limit=20)
            self._results_label.setText(f"Results in {len(snippets)} note(s):")
            for snip in snippets:
                title = snip['title'] or '(untitled)'
                snippet = snip['snippet'][:80].replace('\n', ' ')
                ts = _fmt_relative(snip.get('updated_at', 0))
                tags = "  ".join(f"#{t}" for t in snip.get('tags', []))
                tags_str = f"  <span style='color:#58a6ff'>{tags}</span>" if tags else ""
                text = f"<b>{title}</b>{tags_str}  <span style='color:#8b949e'>— {snippet}  ·  {ts}</span>"
                item = QListWidgetItem(text)
                item.setData(Qt.UserRole, snip["note_id"])
                self._results.addItem(item)
            self._results.setVisible(bool(snippets))
            self._results_label.setVisible(bool(snippets))
        else:
            self._results.setVisible(False)
            self._results_label.setVisible(False)
        self._results.blockSignals(False)

    def refresh_tags(self) -> None:
        self._refresh_chips()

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

    def _show_context_menu(self, pos) -> None:
        from PySide6.QtWidgets import QMenu, QInputDialog
        item = self._list.itemAt(pos)
        if not item:
            return
        # v22: collect all currently-selected rows (Ctrl/Shift multi-select)
        selected_ids = [i.data(Qt.UserRole) for i in self._list.selectedItems()
                        if i.data(Qt.UserRole)]
        if len(selected_ids) > 1:
            # Batch menu
            menu = QMenu(self)
            menu.addAction(f"Delete {len(selected_ids)} notes…",
                           lambda: self.batch_delete_requested.emit(selected_ids))
            tag_menu = menu.addMenu("Add tag to selected…")
            for t in db.all_tags() or []:
                tag_menu.addAction(f"#{t}", lambda _=False, tag=t:
                                   self.batch_add_tag_requested.emit(selected_ids, tag))
            tag_menu.addSeparator()
            tag_menu.addAction("New tag…", lambda: self._prompt_new_tag(selected_ids))
            rm_menu = menu.addMenu("Remove tag from selected…")
            any_tag = False
            for t in db.all_tags() or []:
                any_tag = True
                rm_menu.addAction(f"#{t}", lambda _=False, tag=t:
                                  self.batch_remove_tag_requested.emit(selected_ids, tag))
            if not any_tag:
                rm_menu.setEnabled(False)
            menu.exec(self._list.viewport().mapToGlobal(pos))
            return
        nid = item.data(Qt.UserRole)
        menu = QMenu(self)
        menu.addAction("Rename", lambda: self.rename_requested.emit(nid))
        menu.addAction("Pin / unpin", lambda: self.pin_requested.emit(nid))
        menu.addAction("Move to top", lambda: self.move_top_requested.emit(nid))
        menu.addAction("Move to bottom", lambda: self.move_bottom_requested.emit(nid))
        menu.addAction("Lock / unlock", lambda: self.lock_requested.emit(nid))
        menu.addAction("Reminder…", lambda: self.reminder_requested.emit(nid))
        menu.addAction("Duplicate", lambda: self.duplicate_requested.emit(nid))
        menu.addAction("Export as Markdown", lambda: self.export_md_requested.emit(nid))
        menu.addAction("Copy title", lambda: self.copy_title_requested.emit(nid))
        menu.addAction("Copy content", lambda: self.copy_content_requested.emit(nid))
        menu.addAction("Copy as [[wiki link]]", lambda: self.copy_wikilink_requested.emit(nid))
        menu.addAction("Copy created date", lambda: self.copy_created_requested.emit(nid))
        menu.addAction("Copy modified date", lambda: self.copy_modified_requested.emit(nid))
        menu.addAction("Copy word count", lambda: self.copy_wordcount_requested.emit(nid))
        menu.addAction("Export as JSON", lambda: self.export_json_requested.emit(nid))
        menu.addAction("Export as HTML", lambda: self.export_html_requested.emit(nid))
        menu.addAction("Open in browser", lambda: self.open_browser_requested.emit(nid))
        menu.addSeparator()
        menu.addAction("Sort by title A-Z", lambda: self.sort_by_title_requested.emit())
        menu.addAction("Sort by created (newest first)", lambda: self.sort_by_created_requested.emit())
        menu.addAction("Sort by updated (newest first)", lambda: self.sort_by_updated_requested.emit())
        menu.addAction("Open data folder", lambda: self.open_data_requested.emit())
        menu.addAction("Delete", lambda: self.delete_requested.emit(nid))
        menu.exec(self._list.viewport().mapToGlobal(pos))

    def _on_rows_moved(self, *_) -> None:
        """After internal drag-drop, persist new order to DB."""
        ids = []
        for i in range(self._list.count()):
            nid = self._list.item(i).data(Qt.UserRole)
            if nid:
                ids.append(nid)
        if ids:
            db.reorder_notes(ids)

    def _on_result_activated(self, item) -> None:
        nid = item.data(Qt.UserRole)
        if nid:
            self.select_note(nid)

    def _prompt_new_tag(self, ids: list[int]) -> None:
        from PySide6.QtWidgets import QInputDialog
        text, ok = QInputDialog.getText(self, "Add tag to selected", "Tag name:")
        if ok and text.strip():
            self.batch_add_tag_requested.emit(ids, text.strip().lstrip("#"))

    def current_search_text(self) -> str:
        """v22: used by File → Export search results as .zip."""
        return self._search.currentText().strip()
