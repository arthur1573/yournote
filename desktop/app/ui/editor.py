"""Right panel: title + markdown body (split editor/preview) + tag editor."""
from __future__ import annotations

import time
import re
from pathlib import Path

from PySide6.QtCore import Qt, QTimer, Signal, QRect, QSize
from PySide6.QtGui import QTextCharFormat, QColor, QTextCursor, QKeySequence, QShortcut, QKeyEvent, QPainter, QFontMetrics
from PySide6.QtWidgets import (
    QWidget, QVBoxLayout, QHBoxLayout, QLineEdit, QPlainTextEdit,
    QLabel, QPushButton, QInputDialog, QMessageBox, QSplitter,
)
from .. import db
from ..db import Note, _db_dir
from .preview import PreviewPanel


class _LineNumberArea(QWidget):
    def __init__(self, editor: "_BodyEdit"):
        super().__init__(editor)
        self._editor = editor

    def sizeHint(self) -> QSize:
        return QSize(self._editor.line_number_area_width(), 0)

    def paintEvent(self, e) -> None:
        self._editor.line_number_area_paint(e)


class _BodyEdit(QPlainTextEdit):
    """QPlainTextEdit with image-paste support, line numbers, custom shortcuts."""
    image_pasted = Signal(str)  # emitted with relative markdown image path
    file_dropped = Signal(str)  # v21: absolute path of dropped .md/.txt file

    def __init__(self, parent=None):
        super().__init__(parent)
        self._line_area = _LineNumberArea(self)
        self.blockCountChanged.connect(self._update_line_area_width)
        self.updateRequest.connect(self._update_line_area)
        self._update_line_area_width(0)
        self.setAcceptDrops(True)
        from PySide6.QtWidgets import QCompleter
        self._completer = QCompleter([], self)
        self._completer.setWidget(self)
        self._completer.setCompletionMode(QCompleter.PopupCompletion)
        self._completer.activated.connect(self._insert_completion)

    def set_completion_words(self, words: list[str]) -> None:
        self._completer.model().setStringList(words)

    def line_number_area_width(self) -> int:
        digits = max(3, len(str(max(1, self.blockCount()))))
        return 12 + self.fontMetrics().horizontalAdvance("9") * digits

    def _update_line_area_width(self, _) -> None:
        self.setViewportMargins(self.line_number_area_width(), 0, 0, 0)

    def _update_line_area(self, rect, dy) -> None:
        if dy:
            self._line_area.scroll(0, dy)
        else:
            self._line_area.update(0, rect.y(), self._line_area.width(), rect.height())
        if rect.contains(self.viewport().rect()):
            self._update_line_area_width(0)

    def resizeEvent(self, e) -> None:
        super().resizeEvent(e)
        cr = self.viewport().geometry()
        self._line_area.setGeometry(QRect(cr.left() - self.line_number_area_width(), cr.top(),
                                          self.line_number_area_width(), cr.height()))

    def line_number_area_paint(self, event) -> None:
        painter = QPainter(self._line_area)
        painter.fillRect(event.rect(), QColor("#1f2428"))
        block = self.firstVisibleBlock()
        block_no = block.blockNumber()
        top = int(self.blockBoundingGeometry(block).translated(self.contentOffset()).top())
        bottom = top + int(self.blockBoundingRect(block).height())
        while block.isValid() and top <= event.rect().bottom():
            if block.isVisible() and bottom >= event.rect().top():
                painter.setPen(QColor("#8b949e"))
                painter.drawText(0, top, self._line_area.width() - 6,
                                 self.fontMetrics().height(),
                                 Qt.AlignRight, str(block_no + 1))
            block = block.next()
            top = bottom
            bottom = top + int(self.blockBoundingRect(block).height())
            block_no += 1

    def keyPressEvent(self, e: QKeyEvent) -> None:
        # smart backspace: delete empty pair () [] {} "" ''
        if e.key() == Qt.Key_Backspace and not e.modifiers():
            cur = self.textCursor()
            if not cur.hasSelection():
                p = cur.position()
                doc = self.document()
                ch_before = doc.characterAt(p - 1) if p > 0 else ""
                ch_after = doc.characterAt(p) if p < doc.characterCount() else ""
                pairs = {"(": ")", "[": "]", "{": "}", "\"": "\"", "'": "'"}
                if ch_before in pairs and pairs[ch_before] == ch_after:
                    # delete both chars
                    cur.deleteChar()
                    cur.deletePreviousChar()
                    return
        if e.key() == Qt.Key_Return or e.key() == Qt.Key_Enter:
            cur = self.textCursor()
            if not cur.hasSelection():
                line = cur.block().text()
                # auto-continue markdown list
                m = re.match(r'^(\s*)([-*]|\d+\.)(\s+\[[ xX]\])?\s+', line)
                if m:
                    indent = m.group(1)
                    bullet = m.group(2)
                    check = m.group(3) or ""
                    # if line is empty bullet (just "- " or "- [ ] "), remove it instead of continuing
                    stripped = line.strip()
                    if stripped in ("-", "*", "- [ ]", "* [ ]", "- [x]", "* [x]") or re.match(r'^\d+\.\s*$', stripped):
                        # delete the empty bullet line and let default Enter happen
                        cur.select(QTextCursor.BlockUnderCursor)
                        cur.removeSelectedText()
                        cur.deleteChar()
                        return
                    if bullet in ("-", "*"):
                        new_prefix = f"{indent}{bullet} {check} " if check else f"{indent}{bullet} "
                    else:
                        # numbered: increment
                        num = int(bullet.rstrip(".")) + 1
                        new_prefix = f"{indent}{num}. "
                    self.insertPlainText("\n" + new_prefix)
                    return
                # auto-close ```
                if line.strip() == "```":
                    self.insertPlainText("\n```\n\n")
                    # move cursor between fences
                    c = self.textCursor()
                    c.movePosition(QTextCursor.Up)
                    c.movePosition(QTextCursor.EndOfLine)
                    self.setTextCursor(c)
                    return
                # auto-continue blockquote
                qm = re.match(r'^(\s*)>\s?', line)
                if qm:
                    # if quote line is just ">", exit quote
                    if line.strip() == ">":
                        cur.select(QTextCursor.BlockUnderCursor)
                        cur.removeSelectedText()
                        cur.deleteChar()
                        return
                    self.insertPlainText("\n> ")
        if e.matches(QKeySequence.Paste):
            img = self._image_from_clipboard()
            if img is not None:
                self.image_pasted.emit(img)
                return
        if e.key() == Qt.Key_Tab:
            if self._completer.popup().isVisible():
                self._completer.applyCompletion()
                return
            cur = self.textCursor()
            if cur.hasSelection():
                # multi-line indent: indent all selected lines
                start = cur.selectionStart()
                end = cur.selectionEnd()
                doc = self.document()
                sb = doc.findBlock(start)
                eb = doc.findBlock(end)
                c = QTextCursor(sb)
                c.beginEditBlock()
                blk = sb
                while blk.isValid():
                    c.setPosition(blk.position())
                    if e.modifiers() & Qt.ShiftModifier:
                        t = blk.text()
                        if t.startswith("    "):
                            c.movePosition(QTextCursor.Right, QTextCursor.KeepAnchor, 4)
                            c.removeSelectedText()
                    else:
                        c.insertText("    ")
                    if blk == eb:
                        break
                    blk = blk.next()
                c.endEditBlock()
                return
            if e.modifiers() & Qt.ShiftModifier:
                # outdent current line
                cur = self.textCursor()
                line_start = cur.block().position()
                c = QTextCursor(cur)
                c.setPosition(line_start)
                t = cur.block().text()
                if t.startswith("    "):
                    c.movePosition(QTextCursor.Right, QTextCursor.KeepAnchor, 4)
                    c.removeSelectedText()
                return
            self.insertPlainText("    ")
            return
        if e.key() == Qt.Key_U and e.modifiers() & Qt.ControlModifier and e.modifiers() & Qt.ShiftModifier:
            cur = self.textCursor()
            if cur.hasSelection():
                cur.insertText(cur.selectedText().upper())
            return
        if e.key() == Qt.Key_L and e.modifiers() & Qt.ControlModifier and e.modifiers() & Qt.ShiftModifier:
            cur = self.textCursor()
            if cur.hasSelection():
                cur.insertText(cur.selectedText().lower())
            return
        if e.key() in (Qt.Key_Return, Qt.Key_Enter) and self._completer.popup().isVisible():
            self._completer.applyCompletion()
            return
        if e.key() in (Qt.Key_Return, Qt.Key_Enter) and not e.modifiers():
            cur = self.textCursor()
            line = cur.block().text()
            stripped = line.lstrip()
            indent = line[:len(line) - len(stripped)]
            for marker in ("- ", "* ", "+ "):
                if stripped.startswith(marker):
                    if stripped == marker:
                        self.insertPlainText("")
                        return
                    self.insertPlainText(f"\n{indent}{marker}")
                    return
            if len(stripped) > 2 and stripped[0].isdigit() and stripped[1:3] in (". ", ") "):
                self.insertPlainText(f"\n{indent}")
                return
        # auto-close brackets / quotes
        if not e.modifiers() and e.text() and not e.hasAcceptedText():
            ch = e.text()
            pairs = {"(": ")", "[": "]", "{": "}", "\"": "\"", "'": "'"}
            if ch in pairs:
                cur = self.textCursor()
                # skip closing if next char is the matching close
                next_ch = ""
                if not cur.atEnd():
                    p = QTextCursor(cur); p.movePosition(QTextCursor.Right)
                    next_ch = p.block().text()[p.positionInBlock():p.positionInBlock()+1] if p.positionInBlock() < len(p.block().text()) else ""
                if ch == "'" and next_ch.isalnum():
                    pass  # don't auto-close apostrophe inside words
                else:
                    self.insertPlainText(ch + pairs[ch])
                    cur = self.textCursor()
                    cur.movePosition(QTextCursor.Left, QTextCursor.MoveAnchor, 1)
                    self.setTextCursor(cur)
                    return
        super().keyPressEvent(e)
        # trigger [[ completion
        text = self.textCursor().block().text()
        cursor_pos = self.textCursor().positionInBlock()
        prefix = text[:cursor_pos]
        idx = prefix.rfind("[[")
        if idx >= 0:
            fragment = prefix[idx + 2:]
            if "]]" not in fragment:
                self._completer.setCompletionPrefix(fragment)
                cr = self.cursorRect()
                cr.setWidth(self._completer.popup().sizeHintForColumn(0) + 20)
                self._completer.complete(cr)
                return
        self._completer.popup().hide()

    def _insert_completion(self, completion: str) -> None:
        cursor = self.textCursor()
        text = cursor.block().text()
        cursor_pos = cursor.positionInBlock()
        prefix = text[:cursor_pos]
        idx = prefix.rfind("[[")
        if idx >= 0:
            cursor.movePosition(QTextCursor.Left, QTextCursor.KeepAnchor, len(prefix) - idx - 2)
            cursor.insertText(completion + "]]")

    def dragEnterEvent(self, e):
        if e.mimeData().hasUrls():
            e.acceptProposedAction()
        else:
            super().dragEnterEvent(e)

    def dropEvent(self, e):
        urls = e.mimeData().urls()
        if urls:
            import shutil
            for url in urls:
                f = url.toLocalFile()
                if f.lower().endswith((".png", ".jpg", ".jpeg", ".gif", ".webp", ".bmp")):
                    img_dir = _db_dir() / "images"
                    img_dir.mkdir(parents=True, exist_ok=True)
                    ts = time.strftime("%Y%m%d-%H%M%S")
                    ext = Path(f).suffix.lower()
                    dest = img_dir / f"screenshot-{ts}{ext}"
                    shutil.copy(f, str(dest))
                    self.insertPlainText(f"![](images/{dest.name})")
                elif f.lower().endswith((".md", ".txt", ".markdown")):
                    # v21: import text files as new notes
                    self.file_dropped.emit(f)
            e.acceptProposedAction()
            return
        super().dropEvent(e)

    def _image_from_clipboard(self) -> str | None:
        from PySide6.QtWidgets import QApplication
        cb = QApplication.clipboard()
        pix = cb.pixmap()
        if pix.isNull():
            return None
        img_dir = _db_dir() / "images"
        img_dir.mkdir(parents=True, exist_ok=True)
        ts = time.strftime("%Y%m%d-%H%M%S")
        p = img_dir / f"screenshot-{ts}.png"
        pix.save(str(p), "PNG")
        return f"images/{p.name}"


class EditorPanel(QWidget):
    note_changed = Signal()
    dirty = Signal(bool)
    wiki_link_clicked = Signal(str)
    backlink_clicked = Signal(str)
    saved = Signal(str)  # emits timestamp string

    def __init__(self, parent=None):
        super().__init__(parent)
        self._note: Note | None = None
        self._save_timer = QTimer(self)
        self._save_timer.setSingleShot(True)
        self._save_timer.setInterval(500)
        self._save_timer.timeout.connect(self._save)

        self._title = QLineEdit()
        self._title.setPlaceholderText("Title")
        f = self._title.font(); f.setPointSize(16); f.setBold(True)
        self._title.setFont(f)
        self._title.textChanged.connect(self._mark_dirty)

        self._body = _BodyEdit()
        self._body.setPlaceholderText("Start writing in Markdown…  try [[Note Title]] for a link")
        self._body.textChanged.connect(self._on_body_changed)
        self._body.image_pasted.connect(self._insert_image)
        self._body.file_dropped.connect(self._import_file)

        self._preview = PreviewPanel()
        self._dark = False
        self._preview.wiki_link_clicked.connect(self.wiki_link_clicked.emit)

        from PySide6.QtWidgets import QTreeWidget, QTreeWidgetItem
        self._outline = QTreeWidget()
        self._outline.setMaximumWidth(220)
        self._outline.setHeaderHidden(True)
        self._outline.itemClicked.connect(self._jump_to_heading)
        self._outline.setIndentation(12)
        self._outline.setVisible(False)

        self._split = QSplitter(Qt.Horizontal)
        self._split.addWidget(self._body)
        self._split.addWidget(self._preview)
        self._split.addWidget(self._outline)
        self._split.setStretchFactor(0, 1)
        self._split.setStretchFactor(1, 1)
        self._split.setStretchFactor(2, 0)

        self._tags_label = QLabel("")
        self._tags_label.setObjectName("tag")
        self._tags_btn = QPushButton("Edit tags")
        self._tags_btn.clicked.connect(self._edit_tags)

        self._info = QLabel("")
        self._info.setStyleSheet("color:#8b949e;font-size:11px;")

        self._backlinks = QLabel("")
        self._backlinks.setStyleSheet("color:#58a6ff;font-size:11px;")
        self._backlinks.setOpenExternalLinks(False)
        self._backlinks.linkActivated.connect(self.backlink_clicked.emit)

        # v19: attachments bar — list images embedded in current note
        self._attach_bar = QWidget()
        self._attach_lay = QHBoxLayout(self._attach_bar)
        self._attach_lay.setContentsMargins(0, 0, 0, 0)
        self._attach_lay.setSpacing(6)
        self._attach_lbl = QLabel("Images:")
        self._attach_lbl.setStyleSheet("color:#8b949e;font-size:11px;")
        self._attach_lay.addWidget(self._attach_lbl)
        self._attach_bar.setVisible(False)

        self._pin_btn = QPushButton("📌 Pin")
        self._pin_btn.clicked.connect(self._toggle_pin)
        self._trash_btn = QPushButton("🗑 Trash")
        self._trash_btn.clicked.connect(self._trash)
        self._restore_btn = QPushButton("♻ Restore")
        self._restore_btn.clicked.connect(self._restore)
        self._restore_btn.hide()
        self._delete_perm_btn = QPushButton("🗑 Delete forever")
        self._delete_perm_btn.clicked.connect(self._delete_permanent)
        self._delete_perm_btn.hide()
        self._preview_btn = QPushButton("👁 Preview")
        self._preview_btn.setCheckable(True)
        self._preview_btn.setChecked(True)
        self._preview_btn.toggled.connect(self._toggle_preview)
        self._color_btn = QPushButton("🎨 Color")
        self._color_btn.clicked.connect(self._pick_color)

        bar = QHBoxLayout()
        bar.addWidget(self._tags_label, 1)
        bar.addWidget(self._tags_btn)
        bar.addWidget(self._preview_btn)
        bar.addWidget(self._color_btn)
        bar.addWidget(self._pin_btn)
        bar.addWidget(self._restore_btn)
        bar.addWidget(self._delete_perm_btn)
        bar.addWidget(self._trash_btn)

        from PySide6.QtWidgets import QLineEdit as _QLineEdit
        self._find = _QLineEdit()
        self._find.setPlaceholderText("Find in note…  (Enter = next, Shift+Enter = prev, Esc = close)")
        self._find.setMaximumHeight(28)
        self._find.hide()
        self._find.textChanged.connect(self._do_find)
        self._find.returnPressed.connect(lambda: self._do_find(None, forward=True))
        from PySide6.QtGui import QShortcut as _QSC
        _QSC(QKeySequence.Find, self._body, self._open_find)
        _QSC(QKeySequence("Escape"), self._find, self._close_find)
        _QSC(QKeySequence("Ctrl+Shift+D"), self._body, self._insert_timestamp)
        _QSC(QKeySequence("F3"), self._body, lambda: self._do_find(None, forward=True))
        _QSC(QKeySequence("Shift+F3"), self._body, lambda: self._do_find(None, forward=False))
        _QSC(QKeySequence("Ctrl+G"), self._body, self._goto_line)
        _QSC(QKeySequence("Ctrl+D"), self._body, self._delete_line)
        _QSC(QKeySequence("Ctrl+L"), self._body, self._select_line)
        _QSC(QKeySequence("Ctrl+Shift+V"), self._body, self._paste_plain)
        _QSC(QKeySequence("Ctrl+Shift+Up"), self._body, lambda: self._move_line(-1))
        _QSC(QKeySequence("Ctrl+Shift+Down"), self._body, lambda: self._move_line(1))
        _QSC(QKeySequence("Ctrl+]"), self._body, self._indent_lines)
        _QSC(QKeySequence("Ctrl+["), self._body, self._outdent_lines)
        _QSC(QKeySequence("Ctrl+S"), self._body, self._save_now)
        _QSC(QKeySequence("Ctrl+S"), self._title, self._save_now)

        layout = QVBoxLayout(self)
        layout.setContentsMargins(12, 12, 12, 12)
        layout.setSpacing(8)
        layout.addWidget(self._title)
        layout.addWidget(self._info)
        layout.addLayout(bar)
        layout.addWidget(self._find)
        layout.addWidget(self._split, 1)
        layout.addWidget(self._attach_bar)
        layout.addWidget(self._backlinks)

        # text wrapping shortcuts
        for seq, open_, close_ in [
            ("Ctrl+B", "**", "**"),
            ("Ctrl+I", "*", "*"),
            ("Ctrl+`", "`", "`"),
        ]:
            QShortcut(QKeySequence(seq), self._body, lambda o=open_, c=close_: self._wrap_selection(o, c))

        # Ctrl+/ toggle line comment
        QShortcut(QKeySequence("Ctrl+/"), self._body, self._toggle_comment)
        # Ctrl+Shift+T toggle markdown todo checkbox on current/selected lines
        QShortcut(QKeySequence("Ctrl+Shift+T"), self._body, self._toggle_todo)

        self._set_note(None)

    def _insert_image(self, rel_path: str) -> None:
        md = f"![]({rel_path})"
        self._body.insertPlainText(md)

    def _import_file(self, path: str) -> None:
        """v21: drop a .md/.txt file into the editor → create a new note from its content."""
        try:
            content = Path(path).read_text(encoding="utf-8", errors="replace")
        except Exception as e:
            return
        title = Path(path).stem
        note = db.create_note_with_body(title=title, body=content)
        # let the main window refresh the list and select the new note
        self.note_changed.emit()

    def set_font_size(self, pt: int) -> None:
        from PySide6.QtGui import QFont
        self._body.setFont(QFont("Consolas", pt))

    def set_dark_mode(self, dark: bool) -> None:
        self._dark = dark
        md = self._body.toPlainText()
        self._preview.set_markdown(md, dark)

    def toggle_whitespace(self) -> None:
        from PySide6.QtWidgets import QTextEdit
        cur = self._body.textInteractionFlags()
        # QTextEdit setVisibleWhitespace is not a real property; use setTabChangesFocus-like hack via palette? Simpler: toggle whitespace mode on QTextEdit via document default
        self._body.setLineWrapMode(QTextEdit.WidgetWidth) if self._body.lineWrapMode() == QTextEdit.NoWrap else self._body.setLineWrapMode(QTextEdit.NoWrap)
        # real whitespace visibility: QTextEdit doesn't expose it directly; use option
        from PySide6.QtGui import QTextOption
        opt = self._body.document().defaultTextOption()
        flags = opt.flags()
        from PySide6.QtGui import QTextOption as _O
        if flags & _O.ShowTabsAndSpaces:
            opt.setFlags(flags & ~_O.ShowTabsAndSpaces)
        else:
            opt.setFlags(flags | _O.ShowTabsAndSpaces)
        self._body.document().setDefaultTextOption(opt)

    def _wrap_selection(self, open_: str, close_: str) -> None:
        cursor = self._body.textCursor()
        if cursor.hasSelection():
            selected = cursor.selectedText()
        else:
            # select word under cursor
            cursor.select(QTextCursor.WordUnderCursor)
            selected = cursor.selectedText()
        cursor.insertText(f"{open_}{selected}{close_}")
        self._body.setTextCursor(cursor)

    def _toggle_comment(self) -> None:
        cursor = self._body.textCursor()
        cursor.beginEditBlock()
        # get start and end block
        block = self._body.document().findBlock(cursor.selectionStart())
        end_block = self._body.document().findBlock(cursor.selectionEnd())
        # check if all selected lines start with "> "
        all_commented = True
        b = block
        while b.isValid() and b.blockNumber() <= end_block.blockNumber():
            if not b.text().lstrip().startswith("> "):
                all_commented = False
                break
            b = b.next()
        # toggle
        b = block
        while b.isValid() and b.blockNumber() <= end_block.blockNumber():
            text = b.text()
            if all_commented:
                new_text = text.replace("> ", "", 1)
            else:
                new_text = "> " + text
            # replace block text
            b_cursor = QTextCursor(b)
            b_cursor.select(QTextCursor.BlockUnderCursor)
            b_cursor.insertText(new_text)
            b = b.next()
        cursor.endEditBlock()

    def _toggle_todo(self) -> None:
        """Toggle markdown todo checkbox on current/selected lines.
        Cycle:  (no checkbox)  ->  '- [ ] '  ->  '- [x] '  ->  (no checkbox).
        Works on bullet, ordered, or plain lines.
        """
        cursor = self._body.textCursor()
        cursor.beginEditBlock()
        block = self._body.document().findBlock(cursor.selectionStart())
        end_block = self._body.document().findBlock(cursor.selectionEnd())
        b = block
        bullet_re = re.compile(r'^(\s*)([-*+]|\d+\.)(\s+)\[[ xX]\](\s?)')
        bare_re = re.compile(r'^(\s*)([-*+]|\d+\.)(\s+)(.*)$')
        while b.isValid() and b.blockNumber() <= end_block.blockNumber():
            text = b.text()
            m = bullet_re.match(text)
            if m:
                indent, bullet, sp1, sp2 = m.group(1), m.group(2), m.group(3), m.group(4)
                rest = bullet_re.sub('', text, count=1)
                # cycle: [ ] -> [x] -> remove checkbox entirely
                if re.match(r'^\s*[[ xX]\]', text):
                    # determine current state
                    cur = re.match(r'^(\s*)([-*+]|\d+\.)\s+\[([ xX])\]\s?', text)
                    mark = cur.group(3) if cur else ' '
                    if mark == ' ':
                        new_text = f"{indent}{bullet}{sp1}[x]{sp2}{rest}"
                    else:
                        # remove checkbox, keep the list bullet
                        new_text = f"{indent}{bullet}{sp1}{rest}"
            else:
                m2 = bare_re.match(text)
                if m2:
                    indent, bullet, sp1, rest = m2.group(1), m2.group(2), m2.group(3), m2.group(4)
                    new_text = f"{indent}{bullet}{sp1}[ ] {rest}"
                else:
                    new_text = f"- [ ] {text}" if text else text
            b_cursor = QTextCursor(b)
            b_cursor.select(QTextCursor.BlockUnderCursor)
            b_cursor.insertText(new_text)
            b = b.next()
        cursor.endEditBlock()

    def _goto_line(self) -> None:
        from PySide6.QtWidgets import QInputDialog
        total = self._body.document().blockCount()
        line, ok = QInputDialog.getInt(self, "Go to line", f"Line number (1-{total}):", 1, 1, total)
        if not ok:
            return
        block = self._body.document().findBlockByNumber(line - 1)
        cursor = QTextCursor(block)
        self._body.setTextCursor(cursor)
        self._body.centerCursor()

    def _delete_line(self) -> None:
        cursor = self._body.textCursor()
        if cursor.hasSelection():
            # delete all selected lines
            start = cursor.selectionStart()
            end = cursor.selectionEnd()
            doc = self.document()
            sb = doc.findBlock(start)
            eb = doc.findBlock(end)
            c = QTextCursor(sb)
            c.beginEditBlock()
            c.setPosition(sb.position())
            # move selection end to end of eb
            c.setPosition(eb.position() + eb.length() - 1, QTextCursor.KeepAnchor)
            c.removeSelectedText()
            c.deleteChar()
            c.endEditBlock()
            return
        cursor.select(QTextCursor.LineUnderCursor)
        cursor.removeSelectedText()
        cursor.deleteChar()

    def _select_line(self) -> None:
        cursor = self._body.textCursor()
        cursor.select(QTextCursor.LineUnderCursor)
        self._body.setTextCursor(cursor)

    def _paste_plain(self) -> None:
        from PySide6.QtWidgets import QApplication
        clipboard = QApplication.clipboard()
        self._body.insertPlainText(clipboard.text())

    def _move_line(self, delta: int) -> None:
        cursor = self._body.textCursor()
        block = cursor.block()
        doc = self._body.document()
        target_block = doc.findBlockByNumber(block.blockNumber() + delta)
        if not target_block.isValid():
            return
        # extract current line text
        current_text = block.text()
        # delete current line
        cursor.select(QTextCursor.LineUnderCursor)
        cursor.removeSelectedText()
        cursor.deleteChar()
        # insert at target position
        target_cursor = QTextCursor(target_block)
        if delta > 0:
            target_cursor.movePosition(QTextCursor.NextBlock)
        target_cursor.insertText(current_text + "\n")

    def _indent_lines(self) -> None:
        cur = self._body.textCursor()
        sel_start = cur.selectionStart()
        sel_end = cur.selectionEnd()
        doc = self._body.document()
        start_block = doc.findBlock(sel_start)
        end_block = doc.findBlock(sel_end)
        c = QTextCursor(start_block)
        c.beginEditBlock()
        block = start_block
        while block.isValid():
            c.setPosition(block.position())
            c.insertText("    ")
            if block == end_block:
                break
            block = block.next()
        c.endEditBlock()

    def _outdent_lines(self) -> None:
        cur = self._body.textCursor()
        sel_start = cur.selectionStart()
        sel_end = cur.selectionEnd()
        doc = self._body.document()
        start_block = doc.findBlock(sel_start)
        end_block = doc.findBlock(sel_end)
        c = QTextCursor(start_block)
        c.beginEditBlock()
        block = start_block
        while block.isValid():
            c.setPosition(block.position())
            txt = block.text()
            if txt.startswith("    "):
                c.movePosition(QTextCursor.Right, QTextCursor.KeepAnchor, 4)
                c.removeSelectedText()
            elif txt.startswith("\t"):
                c.movePosition(QTextCursor.Right, QTextCursor.KeepAnchor, 1)
                c.removeSelectedText()
            if block == end_block:
                break
            block = block.next()
        c.endEditBlock()

    def contextMenuEvent(self, e) -> None:
        menu = self._body.createStandardContextMenu(e.pos())
        menu.addSeparator()
        from PySide6.QtGui import QAction
        menu.addAction(QAction("Insert timestamp", self, triggered=self._insert_timestamp))
        menu.addAction(QAction("Insert date only", self, triggered=self._insert_date_only))
        menu.addAction(QAction("Toggle checkbox on current line", self, triggered=self._toggle_checkbox))
        menu.addAction(QAction("Toggle markdown todo (Ctrl+Shift+T)", self, triggered=self._toggle_todo))
        menu.addAction(QAction("Sort selected lines A-Z", self, triggered=self._sort_selected_lines))
        menu.addAction(QAction("Go to line…", self, triggered=self._goto_line))
        menu.addAction(QAction("Wrap in code block", self, triggered=self._wrap_code_block))
        menu.addSeparator()
        heading_menu = menu.addMenu("Convert to heading")
        for level, label in [(1, "H1"), (2, "H2"), (3, "H3")]:
            heading_menu.addAction(QAction(label, self, triggered=lambda l=level: self._convert_to_heading(l)))
        menu.addAction(QAction("Insert link…", self, triggered=self._insert_link))
        wrap_menu = menu.addMenu("Wrap selection")
        wrap_menu.addAction(QAction("Italic (*text*)", self, triggered=lambda: self._wrap_with_marker("*")))
        wrap_menu.addAction(QAction("Bold (**text**)", self, triggered=lambda: self._wrap_with_marker("**")))
        wrap_menu.addAction(QAction("Strikethrough (~~text~~)", self, triggered=lambda: self._wrap_with_marker("~~")))
        wrap_menu.addAction(QAction("Underline (<u>text</u>)", self, triggered=lambda: self._wrap_selection("<u>", "</u>")))
        wrap_menu.addAction(QAction("Highlight (==text==)", self, triggered=lambda: self._wrap_with_marker("==")))
        wrap_menu.addAction(QAction("Quote (> text)", self, triggered=self._wrap_as_quote))
        menu.addSeparator()
        menu.addAction(QAction("Copy as HTML", self, triggered=self._copy_selection_as_html))
        menu.addAction(QAction("Copy as Markdown", self, triggered=self._copy_selection_as_markdown))
        menu.addAction(QAction("Search web for selection", self, triggered=self._search_web))
        menu.exec(e.globalPos())

    def load_note(self, note: Note | None) -> None:
        self._save_timer.stop()
        self._set_note(note)

    def _set_note(self, note: Note | None) -> None:
        self._note = note
        self._title.blockSignals(True)
        self._body.blockSignals(True)
        if note is None:
            self._title.setText("")
            self._body.setPlainText("")
            self._preview.set_markdown("", self._dark)
            self._tags_label.setText("")
            self._info.setText("")
            self._backlinks.setText("")
            self.setEnabled(False)
        else:
            self._title.setText(note.title)
            self._body.setPlainText(note.body)
            self._preview.set_markdown(note.body, self._dark)
            self._render_tags(note.tags)
            self._pin_btn.setText("📌 Unpin" if note.pinned else "📌 Pin")
            ctime = time.strftime("%Y-%m-%d %H:%M", time.localtime(note.created_at))
            utime = time.strftime("%Y-%m-%d %H:%M", time.localtime(note.updated_at))
            self._info.setText(f"Created {ctime}   ·   Modified {utime}")
            self._refresh_backlinks(note.title)
            in_trash = note.trashed
            self._trash_btn.setVisible(not in_trash)
            self._restore_btn.setVisible(in_trash)
            self._delete_perm_btn.setVisible(in_trash)
            self._pin_btn.setEnabled(not in_trash)
            self._tags_btn.setEnabled(not in_trash)
            self._body.setReadOnly(in_trash)
            self._title.setReadOnly(in_trash)
            self.setEnabled(True)
        self._title.blockSignals(False)
        self._body.blockSignals(False)

    def _refresh_backlinks(self, title: str) -> None:
        links = db.backlinks_to(title)
        if not links:
            self._backlinks.setText("")
            return
        items = " · ".join(f'<a href="{n.title}">{n.title or "(untitled)"}</a>' for n in links)
        self._backlinks.setText(f"Linked from: {items}")

    def highlight_search(self, text: str) -> None:
        doc = self._body.document()
        extra = []
        if text:
            fmt = QTextCharFormat()
            fmt.setBackground(QColor("#fff3bf"))
            cursor = QTextCursor(doc)
            cursor.movePosition(QTextCursor.Start)
            while True:
                cursor = doc.find(text, cursor)
                if cursor.isNull():
                    break
                sel = QPlainTextEdit.ExtraSelection()
                sel.cursor = cursor
                sel.format = fmt
                extra.append(sel)
        self._body.setExtraSelections(extra)

    def _render_tags(self, tags: list[str]) -> None:
        self._tags_label.setText("  ".join(f"#{t}" for t in tags) if tags else "no tags")

    def _on_body_changed(self) -> None:
        md = self._body.toPlainText()
        self._preview.set_markdown(md, self._dark)
        self._refresh_outline(md)
        self._refresh_attachments(md)
        self._mark_dirty()

    def _refresh_attachments(self, md: str) -> None:
        import re as _re
        # clear old buttons
        while self._attach_lay.count() > 1:
            item = self._attach_lay.takeAt(1)
            w = item.widget()
            if w is not None:
                w.deleteLater()
        imgs = _re.findall(r"!\[[^\]]*\]\(([^)\s]+)\)", md)
        # de-dup preserve order
        seen = set(); uniq = []
        for u in imgs:
            if u not in seen:
                seen.add(u); uniq.append(u)
        if not uniq:
            self._attach_bar.setVisible(False)
            return
        self._attach_bar.setVisible(True)
        self._attach_lbl.setText(f"Images ({len(uniq)}):")
        for u in uniq[:12]:
            label = u.split("/")[-1]
            btn = QPushButton(f"🖼 {label}")
            btn.setStyleSheet("font-size:11px;color:#58a6ff;padding:2px 6px;")
            btn.setFlat(True)
            btn.clicked.connect(lambda checked=False, path=u: self._jump_to_image(path))
            self._attach_lay.addWidget(btn)

    def _jump_to_image(self, path: str) -> None:
        doc = self._body.document()
        found = doc.find(path)
        if not found.isNull():
            self._body.setTextCursor(found)
            self._body.ensureCursorVisible()

    def _refresh_outline(self, md: str) -> None:
        import re as _re
        self._outline.clear()
        stack: list[tuple[int, QTreeWidgetItem]] = []  # (level, item)
        for line in md.split("\n"):
            m = _re.match(r"^(#{1,3})\s+(.+)$", line)
            if not m:
                continue
            level = len(m.group(1))
            title = m.group(2).strip()
            item = QTreeWidgetItem([title])
            item.setData(0, Qt.UserRole, title)
            while stack and stack[-1][0] >= level:
                stack.pop()
            if not stack:
                self._outline.addTopLevelItem(item)
            else:
                stack[-1][1].addChild(item)
            stack.append((level, item))
        # expand top-level by default
        for i in range(self._outline.topLevelItemCount()):
            self._outline.topLevelItem(i).setExpanded(True)

    def _jump_to_heading(self, item) -> None:
        title = item.data(0, Qt.UserRole) or item.text(0)
        doc = self._body.document()
        from PySide6.QtGui import QTextDocument
        found = doc.find(title)
        if not found.isNull():
            self._body.setTextCursor(found)
            self._body.ensureCursorVisible()

    def _toggle_preview(self, on: bool) -> None:
        self._preview.setVisible(on)

    def _mark_dirty(self) -> None:
        self.dirty.emit(True)
        if self._note and not self._note.trashed:
            self._save_timer.start()

    def _save(self) -> None:
        if not self._note or self._note.id is None:
            return
        title = self._title.text().strip()
        body = self._body.toPlainText()
        db.update_note(self._note.id, title, body)
        self._note.title = title
        self._note.body = body
        self.note_changed.emit()
        self.dirty.emit(False)
        import time as _t
        self.saved.emit(_t.strftime("%H:%M:%S"))

    def _save_now(self) -> None:
        self._save_timer.stop()
        self._save()

    def _edit_tags(self) -> None:
        if not self._note or self._note.id is None:
            return
        current = ", ".join(self._note.tags)
        text, ok = QInputDialog.getText(self, "Edit tags", "Tags (comma separated):", text=current)
        if not ok:
            return
        tags = [t.strip() for t in text.split(",") if t.strip()]
        db.set_tags(self._note.id, tags)
        self._note.tags = sorted(set(t.lower() for t in tags))
        self._render_tags(self._note.tags)
        self.note_changed.emit()

    def _toggle_pin(self) -> None:
        if not self._note or self._note.id is None:
            return
        new_pinned = not self._note.pinned
        db.update_note(self._note.id, self._title.text().strip(), self._body.toPlainText(), pinned=new_pinned)
        self._note.pinned = new_pinned
        self._pin_btn.setText("📌 Unpin" if new_pinned else "📌 Pin")
        self.note_changed.emit()

    def _trash(self) -> None:
        if not self._note or self._note.id is None:
            return
        if QMessageBox.question(self, "Move to trash?", "Move this note to trash?",
                               QMessageBox.Yes | QMessageBox.No) != QMessageBox.Yes:
            return
        db.trash_note(self._note.id)
        self._set_note(None)
        self.note_changed.emit()

    def _restore(self) -> None:
        if not self._note or self._note.id is None:
            return
        db.restore_note(self._note.id)
        self._note.trashed = False
        self._set_note(self._note)
        self.note_changed.emit()

    def _open_find(self) -> None:
        self._find.show()
        self._find.setFocus()
        self._find.selectAll()

    def _close_find(self) -> None:
        self._find.hide()
        self._find.clear()
        self._body.setExtraSelections([])

    def _do_find(self, _=None, forward: bool = True) -> None:
        text = self._find.text()
        if not text:
            self._body.setExtraSelections([])
            return
        from PySide6.QtGui import QTextDocument
        flag = QTextDocument.FindFlags()
        if not forward:
            flag |= QTextDocument.FindBackward
        if not self._body.find(text, flag):
            # wrap around
            cur = self._body.textCursor()
            cur.movePosition(QTextCursor.Start)
            self._body.setTextCursor(cur)
            self._body.find(text, flag)

    def _copy_selection_as_markdown(self) -> None:
        cur = self._body.textCursor()
        selected = cur.selectedText()
        if not selected:
            return
        from PySide6.QtWidgets import QApplication
        QApplication.clipboard().setText(selected)
        self._body.setFocus()

    def _search_web(self) -> None:
        cur = self._body.textCursor()
        selected = cur.selectedText().strip()
        if not selected:
            return
        from PySide6.QtGui import QDesktopServices
        from PySide6.QtCore import QUrl
        from urllib.parse import quote_plus
        QDesktopServices.openUrl(QUrl("https://www.google.com/search?q=" + quote_plus(selected)))

    def delete_current_line(self) -> None:
        cur = self._body.textCursor()
        cur.select(QTextCursor.LineUnderCursor)
        cur.removeSelectedText()
        cur.deleteChar()

    def trim_trailing_whitespace(self) -> None:
        text = self._body.toPlainText()
        trimmed = "\n".join(line.rstrip() for line in text.splitlines())
        if trimmed != text:
            self._body.setPlainText(trimmed)

    def _copy_selection_as_html(self) -> None:
        cur = self._body.textCursor()
        selected = cur.selectedText()
        if not selected:
            return
        from ..ui.preview import md_to_html
        from PySide6.QtWidgets import QApplication
        html = md_to_html(selected)
        QApplication.clipboard().setText(html)
        self._body.setFocus()

    def _wrap_with_marker(self, marker: str) -> None:
        cur = self._body.textCursor()
        selected = cur.selectedText()
        if not selected:
            return
        cur.insertText(f"{marker}{selected}{marker}")

    def _wrap_as_quote(self) -> None:
        cur = self._body.textCursor()
        selected = cur.selectedText()
        if not selected:
            return
        quoted = "\n".join("> " + line for line in selected.splitlines())
        cur.insertText(quoted)

    def lowercase_selection(self) -> None:
        cur = self._body.textCursor()
        selected = cur.selectedText()
        if not selected:
            return
        cur.insertText(selected.lower())

    def uppercase_selection(self) -> None:
        cur = self._body.textCursor()
        selected = cur.selectedText()
        if not selected:
            return
        cur.insertText(selected.upper())

    def _insert_link(self) -> None:
        from PySide6.QtWidgets import QInputDialog, QLineEdit
        url, ok = QInputDialog.getText(self, "Insert link", "URL:", QLineEdit.Normal, "https://")
        if not ok or not url.strip():
            return
        cur = self._body.textCursor()
        text = cur.selectedText() or "link"
        cur.insertText(f"[{text}]({url.strip()})")

    def _convert_to_heading(self, level: int) -> None:
        cur = self._body.textCursor()
        # operate on current line (or all selected lines)
        if cur.hasSelection():
            start = cur.selectionStart()
            end = cur.selectionEnd()
            doc = self.document()
            sb = doc.findBlock(start)
            eb = doc.findBlock(end)
            c = QTextCursor(sb)
            c.beginEditBlock()
            b = sb
            while b.isValid() and b.blockNumber() <= eb.blockNumber():
                bc = QTextCursor(b)
                bc.select(QTextCursor.BlockUnderCursor)
                txt = b.text().lstrip()
                # strip existing heading prefix
                while txt.startswith("#"):
                    txt = txt[1:].lstrip()
                bc.insertText("#" * level + " " + txt)
                b = b.next()
            c.endEditBlock()
            return
        # single line
        cur.select(QTextCursor.BlockUnderCursor)
        txt = cur.selectedText().lstrip()
        while txt.startswith("#"):
            txt = txt[1:].lstrip()
        cur.insertText("#" * level + " " + txt)

    def _wrap_code_block(self) -> None:
        cur = self._body.textCursor()
        selected = cur.selectedText()
        if selected:
            cur.insertText(f"\n```\n{selected}\n```\n")
        else:
            cur.insertText("\n```\n\n```\n")
            c = self._body.textCursor()
            c.movePosition(QTextCursor.Up)
            c.movePosition(QTextCursor.EndOfLine)
            self._body.setTextCursor(c)
        self._body.setTextCursor(cur)

    def _insert_timestamp(self) -> None:
        ts = time.strftime("%Y-%m-%d %H:%M")
        self._body.insertPlainText(f"\n\n**{ts}**\n\n")

    def _insert_date_only(self) -> None:
        # v22: insert just YYYY-MM-DD at cursor, no surrounding newlines/markdown
        self._body.insertPlainText(time.strftime("%Y-%m-%d"))

    def _toggle_checkbox(self) -> None:
        cur = self._body.textCursor()
        cur.select(cur.BlockUnderCursor)
        line = cur.selectedText()
        if "☑" in line:
            new = line.replace("☑", "☐")
        elif "☐" in line:
            new = line.replace("☐", "☑")
        else:
            new = "- ☐ " + line.lstrip()
        cur.insertText(new)

    def _sort_selected_lines(self) -> None:
        cur = self._body.textCursor()
        if not cur.hasSelection():
            return
        text = cur.selectedText()
        lines = sorted(text.splitlines())
        cur.insertText("\n".join(lines))

    def _pick_color(self) -> None:
        if not self._note or self._note.id is None:
            return
        from PySide6.QtWidgets import QColorDialog
        from PySide6.QtGui import QColor
        cur = QColor(self._note.color) if self._note.color else QColor("#4a9eff")
        col = QColorDialog.getColor(cur, self, "Pick note color (Cancel = clear)")
        if not col.isValid():
            return
        if col == cur and self._note.color:
            chosen = ""
        else:
            chosen = col.name()
        db.set_color(self._note.id, chosen)
        self._note.color = chosen
        self.note_changed.emit()

    def _delete_permanent(self) -> None:
        if not self._note or self._note.id is None:
            return
        if QMessageBox.question(
            self, "Delete forever?",
            f"Permanently delete '{self._note.title}'? This cannot be undone.",
            QMessageBox.Yes | QMessageBox.No,
        ) != QMessageBox.Yes:
            return
        db.delete_note_permanent(self._note.id)
        self._set_note(None)
        self.note_changed.emit()

    def flush(self) -> None:
        if self._save_timer.isActive():
            self._save_timer.stop()
            self._save()

    def refresh_completions(self) -> None:
        titles = [n.title.strip() for n in db.list_notes() if n.title.strip()]
        self._body.set_completion_words(titles)

    def current_note_id(self) -> int | None:
        return self._note.id if self._note else None
