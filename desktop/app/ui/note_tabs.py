"""Multi-note tab container.

Wraps EditorPanel instances in a QTabWidget so the user can keep several notes
open at once. The MainWindow keeps using `self.editor` as a read-only property
that always resolves to the currently active tab's EditorPanel, which lets us
reuse the rest of the codebase without touching every call site.
"""
from PySide6.QtWidgets import QTabWidget
from PySide6.QtCore import Signal

from .editor import EditorPanel


class NoteTabs(QTabWidget):
    # Unified signals forwarded from the current EditorPanel so MainWindow
    # can connect once at startup instead of re-binding on every tab switch.
    note_changed_on_current = Signal()
    dirty_on_current = Signal(bool)
    saved_on_current = Signal(str)
    body_text_changed = Signal()
    body_cursor_changed = Signal()
    wiki_link_clicked = Signal(str)
    backlink_clicked = Signal(str)
    current_editor_changed = Signal(object)  # EditorPanel | None

    def __init__(self, parent=None):
        super().__init__(parent)
        self._editors: dict[int, EditorPanel] = {}
        self.setTabsClosable(True)
        self.setMovable(True)
        self.setDocumentMode(True)
        self.tabCloseRequested.connect(self._close_tab)
        self.currentChanged.connect(self._on_current_changed)
        # Ctrl+Tab / Ctrl+Shift+Tab are QTabWidget defaults; we just rely on
        # them. We also expose a small helper for the menu.

    @property
    def current_editor(self) -> EditorPanel | None:
        w = self.currentWidget()
        return w if isinstance(w, EditorPanel) else None

    def open_note(self, note) -> None:
        if note is None:
            return
        nid = note.id
        if nid in self._editors:
            self.setCurrentWidget(self._editors[nid])
            return
        ed = EditorPanel()
        ed.load_note(note)
        self._editors[nid] = ed
        title = (note.title or "Untitled")[:24]
        self.addTab(ed, title)
        self.setCurrentWidget(ed)
        # Forward signals from this editor.
        ed.note_changed.connect(self.note_changed_on_current.emit)
        ed.dirty.connect(self.dirty_on_current.emit)
        ed.saved.connect(self.saved_on_current.emit)
        ed._body.textChanged.connect(self.body_text_changed.emit)
        ed._body.cursorPositionChanged.connect(self.body_cursor_changed.emit)
        ed.wiki_link_clicked.connect(self.wiki_link_clicked.emit)
        ed.backlink_clicked.connect(self.backlink_clicked.emit)
        # Keep tab title in sync when the user renames the note inline.
        ed._title.textChanged.connect(lambda _txt, e=ed: self._update_tab_title(e))

    def _update_tab_title(self, ed: EditorPanel) -> None:
        idx = self.indexOf(ed)
        if idx < 0:
            return
        t = ed._title.text().strip() or "Untitled"
        self.setTabText(idx, t[:24])

    def _close_tab(self, idx: int) -> None:
        ed = self.widget(idx)
        if not isinstance(ed, EditorPanel):
            return
        try:
            ed.flush()
        except Exception:
            pass
        nid = ed._note.id if ed._note else None
        self.removeTab(idx)
        ed.deleteLater()
        if nid in self._editors:
            del self._editors[nid]

    def _on_current_changed(self, idx: int) -> None:
        ed = self.widget(idx) if idx >= 0 else None
        self.current_editor_changed.emit(ed if isinstance(ed, EditorPanel) else None)

    def flush_all(self) -> None:
        for ed in list(self._editors.values()):
            try:
                ed.flush()
            except Exception:
                pass

    def note_closed_elsewhere(self, nid: int) -> None:
        """Remove the tab for a note that was deleted / emptied from elsewhere."""
        ed = self._editors.pop(nid, None)
        if ed is None:
            return
        idx = self.indexOf(ed)
        if idx >= 0:
            self.removeTab(idx)
        ed.deleteLater()

    def note_renamed(self, nid: int) -> None:
        ed = self._editors.get(nid)
        if ed is not None:
            self._update_tab_title(ed)
