"""Main window: left list + right editor + menu bar."""
from __future__ import annotations

import re
import shutil
import sys
import time
from pathlib import Path

from PySide6.QtCore import Qt, QThread, Signal
from PySide6.QtGui import QAction, QKeySequence, QTextDocument, QTextCursor, QActionGroup, QShortcut
from PySide6.QtPrintSupport import QPrinter
from PySide6.QtWidgets import (
    QMainWindow, QSplitter, QFileDialog, QMessageBox, QApplication,
)

from .. import db, settings, cloud_sync

def _esc(t: str) -> str:
    import html as _h
    return _h.escape(t or '')
from ..db import _db_dir
from .editor import EditorPanel
from .note_list import NoteListPanel
from .note_tabs import NoteTabs
from .preview import md_to_html
from .settings_dialog import SettingsDialog
from . import styles


def auto_backup() -> None:
    """Copy notes.db to backup/ with timestamp, keep newest 10."""
    try:
        src = db.DB_PATH
        if not src.exists():
            return
        bdir = _db_dir() / "backup"
        bdir.mkdir(exist_ok=True)
        ts = time.strftime("%Y%m%d-%H%M%S", time.localtime())
        dst = bdir / f"notes-{ts}.db"
        shutil.copy2(src, dst)
        backups = sorted(bdir.glob("notes-*.db"))
        for old in backups[:-10]:
            try:
                old.unlink()
            except OSError:
                pass
    except Exception:
        pass


class _SyncWorker(QThread):
    """Background thread for one cloud sync round-trip, so the UI never blocks."""
    done = Signal(dict)

    def run(self) -> None:
        try:
            self.done.emit(cloud_sync.sync_now())
        except Exception as e:  # pragma: no cover - defensive
            self.done.emit({"status": "error", "message": f"同步失败：{e}", "conflict_copy": ""})


class MainWindow(QMainWindow):
    def __init__(self, app: QApplication):
        super().__init__()
        self.app = self._app = app
        self.prefs = settings.load()

        auto_backup()

        self.setWindowTitle("yournote")
        self.resize(1200, 800)

        # system tray
        from PySide6.QtWidgets import QSystemTrayIcon, QMenu
        from PySide6.QtGui import QIcon, QAction as _QAction
        self._tray = QSystemTrayIcon(self)
        from PySide6.QtWidgets import QStyle
        self._tray.setIcon(self.style().standardIcon(QStyle.SP_ComputerIcon))
        tray_menu = QMenu()
        act_show = _QAction("显示", self, triggered=self.showNormal)
        act_quit = _QAction("退出", self, triggered=app.quit)
        tray_menu.addAction(act_show)
        tray_menu.addAction(act_quit)
        self._tray.setContextMenu(tray_menu)
        self._tray.activated.connect(lambda r: self.showNormal() if r == QSystemTrayIcon.DoubleClick else None)
        self._tray.show()

        self.list_panel = NoteListPanel()
        self.tabs = NoteTabs()

        self._split = QSplitter(Qt.Horizontal)
        self._split.addWidget(self.list_panel)
        self._split.addWidget(self.tabs)
        self._split.setStretchFactor(0, 0)
        self._split.setStretchFactor(1, 1)
        self._split.setSizes([320, 880])
        self.setCentralWidget(self._split)

        self.list_panel.note_selected.connect(self._on_note_selected)
        self.list_panel.new_note_requested.connect(self._new_note)
        self.list_panel.rename_requested.connect(self._rename_note)
        self.list_panel.delete_requested.connect(self._delete_note)
        self.list_panel.pin_requested.connect(self._toggle_pin)
        self.list_panel.move_top_requested.connect(self._move_to_top)
        self.list_panel.move_bottom_requested.connect(self._move_to_bottom)
        self.list_panel.duplicate_requested.connect(self._duplicate_note_by_id)
        self.list_panel.export_md_requested.connect(self._export_note_by_id_md)
        self.list_panel.copy_title_requested.connect(self._copy_title)
        self.list_panel.copy_content_requested.connect(self._copy_content)
        self.list_panel.copy_wikilink_requested.connect(self._copy_wikilink)
        self.list_panel.open_data_requested.connect(self._open_data_folder)
        self.list_panel.open_browser_requested.connect(self._open_note_in_browser)
        self.list_panel.sort_by_title_requested.connect(self._sort_by_title)
        self.list_panel.sort_by_created_requested.connect(self._sort_by_created)
        self.list_panel.sort_by_updated_requested.connect(self._sort_by_updated)
        self.list_panel.export_json_requested.connect(self._export_note_by_id_json)
        self.list_panel.export_html_requested.connect(self._export_note_by_id_html)
        self.list_panel.copy_created_requested.connect(self._copy_note_created)
        self.list_panel.copy_modified_requested.connect(self._copy_note_modified)
        self.list_panel.copy_wordcount_requested.connect(self._copy_note_wordcount)
        self.list_panel.copy_wikilink_requested.connect(self._copy_note_wikilink)
        self.list_panel.reminder_requested.connect(self._set_reminder_for_note)
        # v22: multi-select batch ops
        self.list_panel.batch_delete_requested.connect(self._batch_delete)
        self.list_panel.batch_add_tag_requested.connect(self._batch_add_tag)
        self.list_panel.batch_remove_tag_requested.connect(self._batch_remove_tag)
        self.list_panel._search.editTextChanged.connect(self._on_search_changed)
        self.tabs.note_changed_on_current.connect(self._on_data_changed)
        self.tabs.dirty_on_current.connect(self._on_dirty_changed)
        # Permanent save-status label (right-aligned in status bar)
        from PySide6.QtWidgets import QLabel as _QLabel
        self._save_label = _QLabel("")
        self._save_label.setStyleSheet("color:#888;padding:0 8px;")
        self.statusBar().addPermanentWidget(self._save_label)
        self.tabs.saved_on_current.connect(self._on_saved_ts)
        self._last_deleted_id: int | None = None
        self.tabs.body_text_changed.connect(self._update_statusbar)
        self.tabs.body_cursor_changed.connect(self._update_statusbar)
        self.tabs.wiki_link_clicked.connect(self._on_wiki_link)
        self.tabs.backlink_clicked.connect(self._on_backlink)
        self.tabs.current_editor_changed.connect(self._on_active_editor_changed)

        self._build_menu()
        self._apply_shortcuts()
        self._apply_theme(self.prefs.get("dark_mode", False))
        self._apply_font_size(self.prefs.get("editor_font_size", 14))

        # restore sort mode
        saved_sort = self.prefs.get("sort_mode", "updated")
        self.list_panel.set_sort(saved_sort)

        # zoom shortcuts
        QShortcut(QKeySequence("Ctrl+="), self, self._zoom_in)
        QShortcut(QKeySequence("Ctrl++"), self, self._zoom_in)
        QShortcut(QKeySequence("Ctrl+-"), self, self._zoom_out)
        QShortcut(QKeySequence("Ctrl+0"), self, lambda: (self._apply_font_size(14), self.prefs.update({"editor_font_size": 14}), settings.save(self.prefs)))
        QShortcut(QKeySequence("F2"), self, self._rename_selected)
        QShortcut(QKeySequence("Ctrl+Shift+Z"), self, self._undo_delete)
        QShortcut(QKeySequence("Ctrl+D"), self, self._new_daily_note)

        if geom := self.prefs.get("window_geometry"):
            try:
                self.setGeometry(*geom)
            except Exception:
                pass

        # restore last open note
        last_id = self.prefs.get("last_note_id")
        notes = db.list_notes()
        opened = False
        if last_id:
            n = db.get_note(last_id)
            if n and not n.trashed:
                self.list_panel.select_note(n.id)
                opened = True
        if not opened:
            if notes:
                self.list_panel.select_note(notes[0].id)
            else:
                self._show_welcome_guide()
        if self.editor is not None:
            self.editor.refresh_completions()
        self._update_statusbar()

        # v19: poll due reminders every 60s
        from PySide6.QtCore import QTimer as _QTimer
        self._reminder_timer = _QTimer(self)
        self._reminder_timer.setInterval(60_000)
        self._reminder_timer.timeout.connect(self._check_due_reminders)
        self._reminder_timer.start()
        # run once shortly after startup
        _QTimer.singleShot(3000, self._check_due_reminders)

        # Cloud sync: background worker + optional periodic timer
        self._syncing = False
        self._sync_worker: _SyncWorker | None = None
        self._sync_timer = _QTimer(self)
        self._sync_timer.timeout.connect(lambda: self._sync_now(auto=True))
        self._setup_auto_sync_timer()

    def _setup_auto_sync_timer(self) -> None:
        """Start/stop the periodic sync timer according to saved prefs."""
        self._sync_timer.stop()
        interval = max(1, int(self.prefs.get("cloud_sync_interval_min", 5))) * 60_000
        self._sync_timer.setInterval(interval)
        if self.prefs.get("cloud_auto_sync", False) and cloud_sync.configured():
            self._sync_timer.start()

    def _sync_now(self, auto: bool = False) -> None:
        if self._syncing:
            return
        if not cloud_sync.configured():
            if not auto:
                self.statusBar().showMessage("尚未配置同步（在设置中登录）", 3000)
            return
        self._syncing = True
        self.statusBar().showMessage("正在同步…", 0)
        self._sync_worker = _SyncWorker(self)
        self._sync_worker.done.connect(lambda r: self._on_sync_done(r, auto))
        self._sync_worker.start()

    def _on_sync_done(self, result: dict, auto: bool) -> None:
        self._syncing = False
        status = result.get("status", "error")

        if status == "uploaded":
            # Remote notes may have landed locally: flush editor, reload DB, refresh.
            try:
                if self.editor is not None:
                    self.editor.flush()
            except Exception:
                pass
            db.close()
            db.init_db()
            self.list_panel.refresh()
            self.list_panel.refresh_tags()
            msg = result.get("message", "已同步")
        elif status == "disabled":
            msg = "请先登录 GitHub（设置 → GitHub 同步）"
        else:
            msg = result.get("message", "") or "同步失败"

        self.statusBar().showMessage(msg, 4000)
        if status == "error":
            try:
                self._tray.showMessage("yournote", msg)
            except Exception:
                pass

    @property
    def editor(self):
        """Backward-compatible accessor: always points at the active tab's EditorPanel."""
        return self.tabs.current_editor

    def _on_active_editor_changed(self, ed) -> None:
        # When the user switches tabs, refresh window title / status bar to match.
        if ed is None or ed._note is None:
            total = len(db.list_notes())
            self.setWindowTitle(f"yournote ({total})")
        else:
            note = ed._note
            total = len(db.list_notes())
            wc = len(note.body.split()) if note.body else 0
            tags = " ".join(f"#{t}" for t in (note.tags or []))
            suffix = f"  [{tags}]" if tags else ""
            self.setWindowTitle(f"yournote ({total}) — {note.title or '无标题'}  ({wc} 词){suffix}")
        self._update_statusbar()

    def _build_menu(self) -> None:
        mb = self.menuBar()

        # ---------- 文件 ----------
        m_file = mb.addMenu("文件(&F)")
        act_new = QAction("新建笔记(&N)", self, shortcut=QKeySequence.New, triggered=self._new_note)
        act_new.setObjectName("act_new_note")
        self._named_actions = {"new_note": act_new}

        m_tpl = m_file.addMenu("从模板新建")
        for name, tpl in [
            ("📅 会议记录", "# Meeting - {date}\n\n## Attendees\n\n## Agenda\n\n## Notes\n\n## Action items\n- [ ] \n"),
            ("📖 日记", "# Diary - {date}\n\n\n## Mood\n\n\n## Today\n\n\n## Grateful for\n"),
            ("✅ 待办清单", "# Todo - {date}\n\n\n## Today\n- [ ] \n\n## This week\n- [ ] \n"),
            ("📝 日志", "# {date}\n\n\n\n"),
        ]:
            a = QAction(name, self, checked=False)
            a.triggered.connect(lambda checked=False, t=tpl: self._new_from_template(t))
            m_tpl.addAction(a)

        act_import = QAction("导入 .md/.txt…", self, triggered=self._import_files)
        act_md = QAction("导出 Markdown…", self, shortcut="Ctrl+E", triggered=self._export_md)
        act_md.setObjectName("act_export_md")
        self._named_actions["export_md"] = act_md
        act_txt = QAction("导出文本…", self, triggered=self._export_txt)
        act_html = QAction("导出 HTML…", self, triggered=self._export_html)
        act_pdf = QAction("导出 PDF…", self, triggered=self._export_pdf)
        act_all = QAction("📦 导出全部笔记（.zip）…", self, triggered=self._export_all_zip)
        act_all.setObjectName("act_export_all_zip")
        self._named_actions["export_all_zip"] = act_all
        act_print = QAction("打印(&P)…", self, shortcut=QKeySequence.Print, triggered=self._print_note)
        act_print.setObjectName("act_print")
        self._named_actions["print"] = act_print
        act_settings = QAction("设置(&S)…", self, shortcut="Ctrl+,", triggered=self._open_settings)
        act_settings.setObjectName("act_settings")
        self._named_actions["settings"] = act_settings
        act_sync = QAction("🔄 立即同步", self, shortcut="Ctrl+Shift+S", triggered=lambda: self._sync_now())
        act_sync.setObjectName("act_sync_now")
        act_quit = QAction("退出(&Q)", self, shortcut=QKeySequence.Quit, triggered=self.close)

        m_file.addAction(act_new)
        m_file.addAction(act_import)
        m_file.addSeparator()
        m_file.addAction(act_md); m_file.addAction(act_txt); m_file.addAction(act_html); m_file.addAction(act_pdf)
        m_file.addAction(act_all)
        m_file.addSeparator()
        m_file.addAction(QAction("从剪贴板新建", self, shortcut="Ctrl+Shift+N", triggered=self._new_from_clipboard))
        m_file.addAction(QAction("新建每日笔记", self, shortcut="Ctrl+Alt+N", triggered=self._new_daily_note))
        m_file.addSeparator()
        m_file.addAction(QAction("添加 RSS 订阅…", self, triggered=self._add_feed))
        m_file.addAction(QAction("刷新全部订阅", self, triggered=self._refresh_feeds))
        m_file.addAction(QAction("管理订阅…", self, triggered=self._manage_feeds))
        m_file.addSeparator()
        m_file.addAction(act_sync)
        m_file.addAction(act_settings)
        m_file.addSeparator()
        m_file.addAction(QAction("打开数据文件夹", self, triggered=self._open_data_folder))
        m_file.addAction(QAction("打开备份文件夹", self, triggered=self._open_backup_folder))
        m_file.addAction(QAction("立即备份", self, triggered=self._backup_now))
        m_recent = m_file.addMenu("最近打开")
        m_recent.aboutToShow.connect(self._populate_recent)
        m_file.addSeparator()
        m_file.addAction(act_quit)

        # ---------- 编辑 ----------
        m_edit = mb.addMenu("编辑(&E)")
        act_undo = QAction("撤销(&U)", self, shortcut=QKeySequence.Undo, triggered=lambda: self.editor._body.undo())
        act_redo = QAction("重做(&R)", self, shortcut=QKeySequence.Redo, triggered=lambda: self.editor._body.redo())
        m_edit.addAction(act_undo); m_edit.addAction(act_redo)
        m_edit.addSeparator()
        m_edit.addAction(QAction("复制为 Markdown", self, shortcut="Ctrl+Shift+Alt+M", triggered=self._copy_as_markdown))
        m_edit.addAction(QAction("查找替换…", self, shortcut="Ctrl+Shift+R", triggered=self._find_replace))
        m_edit.addAction(QAction("全选", self, shortcut="Ctrl+A", triggered=lambda: self.editor._body.selectAll()))
        m_edit.addAction(QAction("选中文本新建笔记", self, shortcut="Ctrl+Shift+J", triggered=self._new_from_selection))
        m_edit.addAction(QAction("插入日期", self, shortcut="Ctrl+Shift+T", triggered=self._insert_date))
        m_edit.addSeparator()
        m_edit.addAction(QAction("加粗", self, triggered=self._insert_bold))
        m_edit.addAction(QAction("斜体", self, triggered=self._insert_italic))
        m_edit.addAction(QAction("删除线", self, triggered=self._insert_strikethrough))
        m_edit.addAction(QAction("行内代码", self, triggered=lambda: self._insert_syntax("`text`")))
        m_edit.addAction(QAction("引用", self, triggered=self._insert_blockquote))
        m_edit.addAction(QAction("代码块", self, triggered=self._insert_code_block))
        m_edit.addAction(QAction("无序列表", self, triggered=self._insert_ul))
        m_edit.addAction(QAction("有序列表", self, triggered=self._insert_ol))
        m_edit.addAction(QAction("待办项", self, triggered=self._insert_task))
        m_edit.addAction(QAction("分割线", self, triggered=self._insert_divider))
        m_edit.addAction(QAction("链接", self, triggered=self._insert_link))
        m_edit.addAction(QAction("图片", self, triggered=self._insert_image))
        m_edit.addAction(QAction("表格", self, triggered=self._insert_table))
        m_edit.addSeparator()
        m_edit.addAction(QAction("上移一行", self, shortcut="Ctrl+Shift+Up", triggered=self._move_line_up))
        m_edit.addAction(QAction("下移一行", self, shortcut="Ctrl+Shift+Down", triggered=self._move_line_down))
        m_edit.addAction(QAction("删除行", self, shortcut="Ctrl+Shift+K", triggered=self._delete_line))
        m_edit.addAction(QAction("增加缩进", self, shortcut="Ctrl+]", triggered=self._indent_menu))
        m_edit.addAction(QAction("减少缩进", self, shortcut="Ctrl+[", triggered=self._outdent_menu))
        m_edit.addAction(QAction("切换注释", self, shortcut="Ctrl+/", triggered=self._toggle_comment_menu))
        m_edit.addAction(QAction("全局搜索…", self, shortcut="Ctrl+Shift+F", triggered=self._global_search))
        m_edit.addSeparator()
        m_edit.addAction(QAction("复制所选行", self, shortcut="Ctrl+Alt+Down", triggered=self._duplicate_line))
        m_edit.addAction(QAction("合并下一行", self, shortcut="Ctrl+J", triggered=self._join_lines))
        m_edit.addAction(QAction("大写所选", self, triggered=self._upper))
        m_edit.addAction(QAction("小写所选", self, triggered=self._lower))
        m_edit.addAction(QAction("排序所选行", self, triggered=self._sort_selected_lines))

        # ---------- 视图 ----------
        m_view = mb.addMenu("视图(&V)")
        self.act_dark = QAction("深色模式", self, checkable=True, triggered=self._toggle_theme)
        self.act_dark.setChecked(self.prefs.get("dark_mode", False))
        self.act_follow_system = QAction("跟随系统深色模式", self, checkable=True, triggered=self._toggle_follow_system)
        self.act_follow_system.setChecked(self.prefs.get("follow_system_dark", False))
        m_view.addAction(self.act_dark)
        m_view.addAction(self.act_follow_system)
        m_view.addAction(QAction("切换侧边栏", self, shortcut="Ctrl+B", triggered=self._toggle_sidebar))
        m_view.addSeparator()

        m_sort = m_view.addMenu("笔记排序方式")
        self._sort_group = QActionGroup(self)
        for label, key in [("更新时间", "updated"), ("创建时间", "created"), ("标题 A–Z", "title")]:
            a = QAction(label, self, checkable=True)
            a.setData(key)
            if key == self.prefs.get("sort_mode", "updated"):
                a.setChecked(True)
            a.triggered.connect(lambda checked, k=key: self._set_sort(k))
            self._sort_group.addAction(a)
            m_sort.addAction(a)
        m_view.addSeparator()
        self.act_trash = QAction("显示回收站", self, checkable=True, triggered=self._toggle_trash)
        self.act_lock = QAction("锁定 / 解锁笔记", self, shortcut="Ctrl+L", triggered=self._toggle_lock)
        act_search = QAction("聚焦搜索", self, shortcut="Ctrl+F", triggered=self._focus_search)
        act_focus = QAction("专注模式（隐藏侧边栏）", self, shortcut="Ctrl+J", checkable=True, triggered=self._toggle_focus)
        self.act_preview = QAction("显示预览面板", self, checkable=True, checked=True, triggered=self._toggle_preview)
        self.act_on_top = QAction("窗口置顶", self, checkable=True, triggered=self._toggle_on_top)
        m_view.addAction(self.act_trash)
        m_view.addAction(self.act_lock)
        m_view.addAction(act_search)
        m_view.addAction(act_focus)
        m_view.addAction(self.act_preview)
        m_view.addAction(self.act_on_top)
        m_view.addAction(QAction("显示字数", self, checkable=True, checked=True, triggered=self._toggle_word_count))
        m_view.addSeparator()
        m_view.addAction(QAction("放大", self, shortcut="Ctrl++", triggered=self._zoom_in))
        m_view.addAction(QAction("缩小", self, shortcut="Ctrl+-", triggered=self._zoom_out))
        m_view.addAction(QAction("重置缩放", self, shortcut="Ctrl+0", triggered=self._zoom_reset))
        m_view.addSeparator()
        m_view.addAction(QAction("全屏", self, shortcut="F11", triggered=self._toggle_fullscreen))
        m_view.addAction(QAction("上一篇笔记", self, shortcut="Alt+Up", triggered=self._goto_prev_note))
        m_view.addAction(QAction("下一篇笔记", self, shortcut="Alt+Down", triggered=self._goto_next_note))
        m_view.addAction(QAction("切换笔记列表", self, shortcut="Ctrl+\\", triggered=self._toggle_list))
        m_view.addAction(QAction("切换菜单栏", self, shortcut="Alt+T", triggered=lambda: self.menuBar().setVisible(not self.menuBar().isVisible())))
        m_font = m_view.addMenu("编辑器字号")
        for sz in (12, 13, 14, 16, 18):
            a = QAction(f"{sz} 号", self, triggered=lambda checked=False, s=sz: self.editor.set_font_size(s))
            m_font.addAction(a)
        self.act_line_numbers = QAction("显示行号", self, checkable=True, checked=True, triggered=self._toggle_line_numbers)
        m_view.addAction(self.act_line_numbers)

        # ---------- 帮助 ----------
        m_help = mb.addMenu("帮助(&H)")
        m_help.addAction(QAction("关于(&A)", self, triggered=self._about))
        m_help.addAction(QAction("统计…", self, triggered=self._show_statistics))
        m_help.addAction(QAction("打开日志文件夹", self, triggered=self._open_logs_folder))
        m_help.addAction(QAction("键盘快捷键", self, triggered=self._show_shortcuts))
        m_help.addAction(QAction("GitHub 仓库", self, triggered=self._open_github))
        m_help.addAction(QAction("使用文档", self, triggered=self._open_docs))
        m_help.addAction(QAction("检查更新", self, triggered=self._check_updates))
        m_help.addAction(QAction("版本说明", self, triggered=self._release_notes))
        m_help.addAction(QAction("关于 yournote 笔记", self, triggered=self._show_readme_note))
        m_help.addAction(QAction("反馈问题", self, triggered=self._report_issue))

        QShortcut(QKeySequence("Ctrl+K"), self, self._open_command_palette)
        QShortcut(QKeySequence("Ctrl+W"), self, self._close_current_note)
        QShortcut(QKeySequence("Ctrl+Shift+L"), self, lambda: self.editor and self.editor.delete_current_line())
        QShortcut(QKeySequence("Ctrl+Alt+F"), self, lambda: self.editor and self.editor.trim_trailing_whitespace())
        QShortcut(QKeySequence("Ctrl+Shift+U"), self, lambda: self.editor and self.editor.uppercase_selection())
        QShortcut(QKeySequence("F11"), self, self._toggle_fullscreen)
        QShortcut(QKeySequence("Ctrl+U"), self, lambda: self.editor and self.editor.lowercase_selection())

    def _close_current_note(self) -> None:
        if self.editor is None:
            return
        self.editor.flush()
        # Close the active tab instead of blanking the single editor.
        idx = self.tabs.currentIndex()
        if idx >= 0:
            self.tabs.tabCloseRequested.emit(idx)
        self._update_statusbar()

    def _rename_note(self, note_id: int) -> None:
        from PySide6.QtWidgets import QInputDialog
        note = db.get_note(note_id)
        if not note or note.trashed:
            return
        text, ok = QInputDialog.getText(self, "重命名笔记", "新标题：", text=note.title)
        if not ok:
            return
        text = text.strip()
        if not text:
            return
        db.update_note(note.id, text, note.body)
        self.list_panel.refresh()
        if self.editor is not None and self.editor._note and self.editor._note.id == note_id:
            self.editor._note.title = text
            self.editor._title.setText(text)
        self.tabs.note_renamed(note.id)
        self.statusBar().showMessage(f"已重命名为「{text}」", 2000)

    def _open_command_palette(self) -> None:
        from PySide6.QtWidgets import QDialog, QVBoxLayout, QLineEdit, QListWidget, QListWidgetItem
        dlg = QDialog(self)
        dlg.setWindowTitle("快速切换")
        dlg.setMinimumWidth(500)
        lay = QVBoxLayout(dlg)
        box = QLineEdit(); box.setPlaceholderText("输入以筛选笔记…（回车=打开，Esc=关闭）")
        lst = QListWidget()
        lay.addWidget(box); lay.addWidget(lst)

        all_notes = db.list_notes()
        actions = [
            ("📄 New note", "__new__"),
            ("🌙 Toggle dark mode", "__dark__"),
            ("🗑 Show trash", "__trash__"),
            ("📂 Open data folder", "__data__"),
        ]

        def refresh(text: str = "") -> None:
            lst.clear()
            t = text.lower().strip()
            for label, cmd in actions:
                if not t or t in label.lower():
                    lst.addItem(QListWidgetItem(label))
            for n in all_notes:
                if not t or t in n.title.lower():
                    lst.addItem(QListWidgetItem(f"📝 {n.title or '(untitled)'}"))
                    lst.item(lst.count() - 1).setData(Qt.UserRole, n.id)

        def pick():
            item = lst.currentItem()
            if not item:
                return
            dlg.accept()
            data = item.data(Qt.UserRole)
            label = item.text()
            if data is None:
                if "__new__" in label:
                    self._new_note()
                elif "__dark__" in label:
                    self.act_dark.toggle()
                elif "__trash__" in label:
                    self.act_trash.toggle()
                elif "__data__" in label:
                    self._open_data_folder()
            else:
                self.list_panel.select_note(data)
                self.editor.load_note(db.get_note(data))

        box.textChanged.connect(refresh)
        box.returnPressed.connect(lambda: (lst.item(0) and (lst.setCurrentRow(0), pick())))
        lst.itemActivated.connect(lambda _: pick())
        box.setFocus()
        refresh()
        dlg.exec()

    def _set_sort(self, key: str) -> None:
        self.prefs["sort_mode"] = key
        self.list_panel.set_sort(key)

    def _on_note_selected(self, note_id: int) -> None:
        note = db.get_note(note_id)
        if note and note.locked:
            from PySide6.QtWidgets import QInputDialog, QLineEdit
            attempts = 0
            while True:
                prompt = "请输入密码："
                if attempts >= 3:
                    prompt = "请输入密码（连续错误 3 次后限流）："
                pw, ok = QInputDialog.getText(self, "已锁定笔记",
                                              prompt, QLineEdit.Password)
                if not ok:
                    self.statusBar().showMessage("已取消", 2000)
                    return
                if db.verify_password(note_id, pw):
                    break
                attempts += 1
                if attempts >= 3:
                    import time as _t
                    _t.sleep(2)
                self.statusBar().showMessage("密码错误", 2000)
        self.tabs.open_note(note)
        # If the note was already in the active tab, current_editor_changed won't
        # fire, so refresh the window title explicitly.
        self._on_active_editor_changed(self.editor)
        self._update_statusbar()

    def _new_note(self) -> None:
        if self.list_panel.is_showing_trashed():
            return
        if self.editor is not None:
            self.editor.flush()
        import time as _t
        default_title = _t.strftime("%Y-%m-%d")
        note = db.create_note(title=default_title)
        self.list_panel.refresh()
        self.list_panel.select_note(note.id)
        self.tabs.open_note(db.get_note(note.id))
        if self.editor is not None:
            self.editor._body.setFocus()

    def _on_dirty_changed(self, dirty: bool) -> None:
        self.statusBar().showMessage("● 未保存…" if dirty else "", 1500)
        if dirty:
            self._save_label.setText("● 未保存…")
            self._save_label.setStyleSheet("color:#d97706;padding:0 8px;")
        else:
            import time as _t
            self._save_label.setText(f"✓ 已保存 {_t.strftime('%H:%M:%S')}")
            self._save_label.setStyleSheet("color:#16a34a;padding:0 8px;")
        # update window title prefix
        note = self.editor._note if self.editor is not None else None
        total = len(db.list_notes())
        if note:
            wc = len(note.body.split())
            prefix = "● " if dirty else ""
            self.setWindowTitle(f"{prefix}yournote ({total}) — {note.title or '无标题'}  ({wc} 词)")

    def _on_saved_ts(self, ts: str) -> None:
        self._save_label.setText(f"✓ 已保存 {ts}")
        self._save_label.setStyleSheet("color:#16a34a;padding:0 8px;")
        self.statusBar().showMessage(f"✓ 已保存 {ts}", 2000)

    def _undo_delete(self) -> None:
        nid = self._last_deleted_id
        if nid is None:
            self.statusBar().showMessage("无可撤销内容", 2000)
            return
        note = db.get_note(nid)
        if not note or not note.trashed:
            self.statusBar().showMessage("无可撤销内容", 2000)
            self._last_deleted_id = None
            return
        db.restore_note(nid)
        self._last_deleted_id = None
        self.list_panel.refresh()
        self.list_panel.select_note(nid)
        self.tabs.open_note(db.get_note(nid))
        self.statusBar().showMessage("已从回收站恢复", 2000)

    def _new_daily_note(self) -> None:
        import time as _t
        today = _t.strftime("%Y-%m-%d")
        existing = db.find_by_title(today)
        if existing:
            self.list_panel.select_note(existing.id)
            self.tabs.open_note(existing)
            self.statusBar().showMessage(f"已打开每日笔记：{today}", 2000)
            return
        body = f"# {today}\n\n## Today\n\n- \n\n## Done\n\n- \n"
        note = db.create_note_with_body(today, body)
        self.list_panel.refresh()
        self.list_panel.select_note(note.id)
        self.tabs.open_note(note)
        self.statusBar().showMessage(f"已新建每日笔记：{today}", 2000)

    def _show_welcome_guide(self) -> None:
        from PySide6.QtWidgets import QDialog, QVBoxLayout, QPushButton, QLabel
        dlg = QDialog(self)
        dlg.setWindowTitle("欢迎使用 yournote")
        dlg.setMinimumWidth(380)
        lay = QVBoxLayout(dlg)
        lay.addWidget(QLabel("笔记本是空的，可从模板开始："))
        templates = [
            ("每日笔记", "# Daily\n\n- "),
            ("会议纪要", "# Meeting\n\n## Attendees\n\n## Agenda\n\n## Notes\n"),
            ("待办清单", "# Todos\n\n- [ ] \n- [ ] \n"),
            ("空白笔记", ""),
        ]
        for label, body in templates:
            def make_clicked(b=body, t=label):
                def _clicked():
                    import time as _t
                    title = _t.strftime("%Y-%m-%d") if t == "每日笔记" else t
                    note = db.create_note_with_body(title, body)
                    self.list_panel.refresh()
                    self.list_panel.select_note(note.id)
                    self.tabs.open_note(note)
                    dlg.accept()
                return _clicked
            btn = QPushButton(label)
            btn.clicked.connect(make_clicked())
            lay.addWidget(btn)
        dlg.exec()

    def _on_data_changed(self) -> None:
        self.list_panel.refresh()
        self.list_panel.refresh_tags()

    def _toggle_theme(self) -> None:
        self._apply_theme(self.act_dark.isChecked())

    # v22: follow-system dark mode
    def _toggle_follow_system(self, on: bool) -> None:
        self.prefs["follow_system_dark"] = on
        settings.save(self.prefs)
        if on:
            # immediately apply current system scheme
            try:
                from PySide6.QtGui import QColorScheme
                scheme = QColorScheme()
                self.act_dark.setChecked(scheme.isDark())
                self._apply_theme(scheme.isDark())
            except Exception:
                pass
            # listen for future changes
            try:
                hints = self._app.styleHints()
                hints.colorSchemeChanged.connect(self._on_system_scheme_changed)
            except Exception:
                pass
        else:
            try:
                self._app.styleHints().colorSchemeChanged.disconnect(self._on_system_scheme_changed)
            except Exception:
                pass

    def _on_system_scheme_changed(self, scheme) -> None:
        if not self.prefs.get("follow_system_dark", False):
            return
        try:
            dark = bool(scheme.isDark())
        except Exception:
            return
        self.act_dark.setChecked(dark)
        self._apply_theme(dark)

    # v22: multi-select batch ops
    def _batch_delete(self, ids: list[int]) -> None:
        from PySide6.QtWidgets import QMessageBox
        if not ids:
            return
        ans = QMessageBox.question(self, "删除笔记",
                                    f"确定将 {len(ids)} 篇笔记移入回收站？",
                                    QMessageBox.Yes | QMessageBox.No)
        if ans != QMessageBox.Yes:
            return
        for nid in ids:
            try:
                db.trash_note(nid)
            except Exception:
                pass
        self.statusBar().showMessage(f"已将 {len(ids)} 篇笔记移入回收站（Ctrl+Shift+Z 撤销）", 4000)
        self._on_data_changed()

    def _batch_add_tag(self, ids: list[int], tag: str) -> None:
        if not ids or not tag:
            return
        for nid in ids:
            n = db.get_note(nid)
            if not n:
                continue
            tags = list(n.tags)
            if tag.lower() not in [t.lower() for t in tags]:
                tags.append(tag)
            db.set_tags(nid, tags)
        self.statusBar().showMessage(f"已为 {len(ids)} 篇笔记添加标签 #{tag}", 4000)
        self._on_data_changed()

    def _batch_remove_tag(self, ids: list[int], tag: str) -> None:
        if not ids or not tag:
            return
        for nid in ids:
            n = db.get_note(nid)
            if not n:
                continue
            tags = [t for t in n.tags if t.lower() != tag.lower()]
            db.set_tags(nid, tags)
        self.statusBar().showMessage(f"已从 {len(ids)} 篇笔记移除标签 #{tag}", 4000)
        self._on_data_changed()

    # v22: export currently-filtered search results as a zip
    def _export_search_zip(self) -> None:
        from PySide6.QtWidgets import QFileDialog
        import zipfile, re as _re
        q = self.list_panel.current_search_text()
        notes = db.list_notes(search=q) if q else db.list_notes()
        if not notes:
            self.statusBar().showMessage("当前搜索无匹配笔记", 3000)
            return
        default_name = "yournote-search.zip" if q else "yournote-export.zip"
        path, _ = QFileDialog.getSaveFileName(self, "导出搜索结果为 zip", default_name)
        if not path:
            return
        used: dict[str, int] = {}
        with zipfile.ZipFile(path, "w", zipfile.ZIP_DEFLATED) as z:
            for n in notes:
                safe = _re.sub(r'[\\/:*?"<>|]+', "_", n.title or f"note-{n.id}").strip() or f"note-{n.id}"
                used[safe] = used.get(safe, 0) + 1
                if used[safe] > 1:
                    safe = f"{safe}-{used[safe]}"
                body = n.body or ""
                if n.tags:
                    body = "Tags: " + ", ".join(n.tags) + "\n\n" + body
                z.writestr(f"{safe}.md", body)
        self.statusBar().showMessage(f"已导出 {len(notes)} 篇笔记 → {path}", 5000)

    def _apply_theme(self, dark: bool) -> None:
        styles.apply(self._app, dark)
        self.prefs["dark_mode"] = dark
        # Apply to every open tab so switching tabs doesn't lose the theme.
        for i in range(self.tabs.count()):
            ed = self.tabs.widget(i)
            if isinstance(ed, EditorPanel):
                ed.set_dark_mode(dark)

    def _toggle_trash(self, on: bool) -> None:
        self.list_panel.set_show_trashed(on)
        # Close all editor tabs while in trash view (notes are read-only here).
        while self.tabs.count() > 0:
            self.tabs.tabCloseRequested.emit(0)
        self.statusBar().showMessage("回收站视图：此处笔记为只读" if on else "", 4000)

    def _toggle_lock(self) -> None:
        if self.editor is None:
            return
        nid = self.editor.current_note_id()
        if not nid:
            return
        note = db.get_note(nid)
        if not note:
            return
        new_locked = not note.locked
        if new_locked:
            from PySide6.QtWidgets import QInputDialog, QLineEdit
            pw, ok = QInputDialog.getText(self, "设置密码",
                                          "设置锁定这篇笔记的密码：",
                                          QLineEdit.Password)
            if not ok:
                return
            db.set_password(nid, pw)
        else:
            db.set_password(nid, "")
        db.set_locked(nid, new_locked)
        self.list_panel.refresh()
        self.statusBar().showMessage(("笔记已锁定" if new_locked else "笔记已解锁"), 3000)

    # ---- v19: notes with reminders ----
    def _set_reminder_for_note(self, nid: int) -> None:
        from PySide6.QtWidgets import QInputDialog, QDialog, QVBoxLayout, QLabel, QLineEdit, QDialogButtonBox, QDateTimeEdit
        from PySide6.QtCore import QDateTime
        note = db.get_note(nid)
        if not note:
            return
        dlg = QDialog(self)
        dlg.setWindowTitle("设置提醒")
        lay = QVBoxLayout(dlg)
        lay.addWidget(QLabel(f"笔记：{note.title or '(无标题)'}"))
        dt = QDateTime.currentDateTime().addSecs(3600)
        if note.reminder_at:
            dt = QDateTime.fromSecsSinceEpoch(int(note.reminder_at))
        de = QDateTimeEdit(dt); de.setDisplayFormat("yyyy-MM-dd HH:mm"); de.setCalendarPopup(True)
        lay.addWidget(de)
        btns = QDialogButtonBox(QDialogButtonBox.Ok | QDialogButtonBox.Cancel | QDialogButtonBox.Reset)
        btns.button(QDialogButtonBox.Reset).setText("清除")
        lay.addWidget(btns)
        btns.accepted.connect(dlg.accept)
        btns.rejected.connect(dlg.reject)
        btns.button(QDialogButtonBox.Reset).clicked.connect(lambda: (db.set_reminder(nid, 0), self.list_panel.refresh(), self.statusBar().showMessage("提醒已清除", 3000), dlg.done(0)))
        if dlg.exec() != QDialog.Accepted:
            return
        ts = int(de.dateTime().toSecsSinceEpoch())
        db.set_reminder(nid, ts)
        self.list_panel.refresh()
        self.statusBar().showMessage(f"已设置提醒：{de.dateTime().toString('yyyy-MM-dd HH:mm')}", 4000)

    def _check_due_reminders(self) -> None:
        try:
            due = db.list_due_reminders()
        except Exception:
            return
        for n in due:
            try:
                self._tray.showMessage(
                    f"提醒：{n.title or '(无标题)'}",
                    n.body[:180].replace("\n", " ") or "提醒事项",
                    QSystemTrayIcon.Information, 6000,
                )
            except Exception:
                pass
            db.set_reminder(n.id, 0)  # fire once
        if due:
            self.list_panel.refresh()

    def _delete_note(self, nid: int) -> None:
        note = db.get_note(nid)
        if not note:
            return
        if self.list_panel.is_showing_trashed():
            db.delete_note_permanent(nid)
            self.statusBar().showMessage("已永久删除", 3000)
        else:
            db.trash_note(nid)
            self._last_deleted_id = nid
            self.statusBar().showMessage("已移入回收站（Ctrl+Shift+Z 撤销）", 3000)
        # Close the tab that was showing this note, if any.
        self.tabs.note_closed_elsewhere(nid)
        self.list_panel.refresh()

    def _toggle_pin(self, nid: int) -> None:
        note = db.get_note(nid)
        if not note:
            return
        db.update_note(nid, note.title, note.body, pinned=not note.pinned)
        self.list_panel.refresh()
        self.statusBar().showMessage(("已置顶" if not note.pinned else "已取消置顶"), 3000)

    def _move_to_top(self, nid: int) -> None:
        notes = db.list_notes()
        ids = [n.id for n in notes]
        if nid not in ids:
            return
        ids.remove(nid)
        ids.insert(0, nid)
        db.reorder_notes(ids)
        self.list_panel.refresh()
        self.statusBar().showMessage("已移到顶部", 3000)

    def _move_to_bottom(self, nid: int) -> None:
        notes = db.list_notes()
        ids = [n.id for n in notes]
        if nid not in ids:
            return
        ids.remove(nid)
        ids.append(nid)
        db.reorder_notes(ids)
        self.list_panel.refresh()
        self.statusBar().showMessage("已移到底部", 3000)

    def _set_reminder(self) -> None:
        from PySide6.QtWidgets import QInputDialog
        from PySide6.QtCore import QTimer
        nid = self.editor.current_note_id()
        note = db.get_note(nid) if nid else None
        if not note:
            return
        minutes, ok = QInputDialog.getInt(self, "设置提醒", "提醒时间（分钟）：", 15, 1, 1440)
        if not ok:
            return
        t = QTimer(self)
        t.setSingleShot(True)
        t.timeout.connect(lambda: self._tray.showMessage(
            "提醒", f"笔记：{note.title}",
            QSystemTrayIcon.Information, 5000))
        t.start(minutes * 60 * 1000)
        self.statusBar().showMessage(f"已设置 {minutes} 分钟后提醒", 3000)

    def _duplicate_note(self) -> None:
        nid = self.editor.current_note_id()
        note = db.get_note(nid) if nid else None
        if not note:
            return
        new = db.create_note_with_body(f"{note.title}（副本）", note.body)
        db.set_tags(new.id, note.tags)
        self.list_panel.refresh()
        self.list_panel.note_selected.emit(new.id)
        self.statusBar().showMessage("笔记已复制", 3000)

    def _clear_tags(self) -> None:
        nid = self.editor.current_note_id()
        if not nid:
            return
        db.set_tags(nid, [])
        self.list_panel.refresh()
        self.statusBar().showMessage("标签已清空", 3000)

    def _duplicate_note_by_id(self, nid: int) -> None:
        note = db.get_note(nid)
        if not note:
            return
        new = db.create_note_with_body(f"{note.title}（副本）", note.body)
        db.set_tags(new.id, note.tags)
        self.list_panel.refresh()
        self.list_panel.note_selected.emit(new.id)
        self.statusBar().showMessage("笔记已复制", 3000)

    def _export_note_by_id_md(self, nid: int) -> None:
        note = db.get_note(nid)
        if not note:
            return
        path, _ = QFileDialog.getSaveFileName(self, "导出 Markdown", f"{note.title or 'note'}.md", "Markdown (*.md)")
        if path:
            from pathlib import Path
            Path(path).write_text(note.body, encoding="utf-8")
            self.statusBar().showMessage(f"已导出到 {path}", 3000)

    def _copy_title(self, nid: int) -> None:
        note = db.get_note(nid)
        if not note:
            return
        from PySide6.QtWidgets import QApplication
        QApplication.clipboard().setText(note.title or "")
        self.statusBar().showMessage("标题已复制到剪贴板", 3000)

    def _copy_content(self, nid: int) -> None:
        note = db.get_note(nid)
        if not note:
            return
        from PySide6.QtWidgets import QApplication
        QApplication.clipboard().setText(note.body or "")
        self.statusBar().showMessage("内容已复制到剪贴板", 3000)

    def _copy_wikilink(self, nid: int) -> None:
        note = db.get_note(nid)
        if not note:
            return
        from PySide6.QtWidgets import QApplication
        title = note.title.strip() or f"无标题-{nid}"
        QApplication.clipboard().setText(f"[[{title}]]")
        self.statusBar().showMessage(f"[[{title}]] copied to clipboard", 3000)

    def _export_note_by_id_json(self, nid: int) -> None:
        note = db.get_note(nid)
        if not note:
            return
        import json
        path, _ = QFileDialog.getSaveFileName(self, "导出 JSON", f"{note.title or 'note'}.json", "JSON (*.json)")
        if path:
            data = {"title": note.title, "body": note.body, "tags": note.tags, "created": note.created_at, "modified": note.updated_at}
            from pathlib import Path
            Path(path).write_text(json.dumps(data, ensure_ascii=False, indent=2), encoding="utf-8")
            self.statusBar().showMessage(f"已导出到 {path}", 3000)

    def _export_note_by_id_html(self, nid: int) -> None:
        note = db.get_note(nid)
        if not note:
            return
        path, _ = QFileDialog.getSaveFileName(self, "导出 HTML", f"{note.title or 'note'}.html", "HTML (*.html)")
        if path:
            from pathlib import Path
            html = f"<html><head><meta charset='utf-8'><title>{note.title}</title></head><body>{md_to_html(note.body)}</body></html>"
            Path(path).write_text(html, encoding="utf-8")
            self.statusBar().showMessage(f"已导出到 {path}", 3000)

    def _open_note_in_browser(self, nid: int) -> None:
        import tempfile, webbrowser
        note = db.get_note(nid)
        if not note:
            return
        html = f"<html><head><meta charset='utf-8'><title>{note.title}</title></head><body>{md_to_html(note.body)}</body></html>"
        tmp = Path(tempfile.gettempdir()) / f"yournote-{nid}.html"
        tmp.write_text(html, encoding="utf-8")
        webbrowser.open(tmp.as_uri())
        self.statusBar().showMessage(f"已在浏览器打开：{tmp}", 3000)

    def _sort_by_title(self) -> None:
        notes = db.list_notes()
        notes_sorted = sorted(notes, key=lambda n: (n.title or "").lower())
        ids = [n.id for n in notes_sorted]
        db.reorder_notes(ids)
        self.list_panel.refresh()
        self.statusBar().showMessage("已按标题排序", 3000)

    def _sort_by_created(self) -> None:
        notes = db.list_notes()
        notes_sorted = sorted(notes, key=lambda n: n.created_at, reverse=True)
        ids = [n.id for n in notes_sorted]
        db.reorder_notes(ids)
        self.list_panel.refresh()
        self.statusBar().showMessage("已按创建时间排序", 3000)

    def _sort_by_updated(self) -> None:
        notes = db.list_notes()
        notes_sorted = sorted(notes, key=lambda n: n.updated_at, reverse=True)
        ids = [n.id for n in notes_sorted]
        db.reorder_notes(ids)
        self.list_panel.refresh()
        self.statusBar().showMessage("已按修改时间排序", 3000)

    def _copy_note_created(self, nid: int) -> None:
        note = db.get_note(nid)
        if not note:
            return
        from PySide6.QtWidgets import QApplication
        QApplication.clipboard().setText(str(note.created_at))
        self.statusBar().showMessage("已复制创建日期", 3000)

    def _copy_note_modified(self, nid: int) -> None:
        note = db.get_note(nid)
        if not note:
            return
        from PySide6.QtWidgets import QApplication
        QApplication.clipboard().setText(str(note.updated_at))
        self.statusBar().showMessage("已复制修改日期", 3000)

    def _copy_note_wordcount(self, nid: int) -> None:
        note = db.get_note(nid)
        if not note:
            return
        wc = len((note.body or "").split())
        from PySide6.QtWidgets import QApplication
        QApplication.clipboard().setText(str(wc))
        self.statusBar().showMessage(f"已复制字数：{wc}", 3000)

    def _toggle_fullscreen(self) -> None:
        if self.isFullScreen():
            self.showNormal()
        else:
            self.showFullScreen()

    def _populate_recent(self) -> None:
        self.sender().clear()
        try:
            from app import db
            notes = db.list_notes()[:10]
            if not notes:
                a = QAction("（暂无笔记）", self); a.setEnabled(False); self.sender().addAction(a); return
            for n in notes:
                title = n.title or "(无标题)"
                act = QAction(title[:60], self, triggered=lambda checked=False, nid=n.id: self._on_note_selected(nid))
                self.sender().addAction(act)
        except Exception as e:
            a = QAction(f"错误：{e}", self); a.setEnabled(False); self.sender().addAction(a)

    def _show_statistics(self) -> None:
        from app import db
        notes = db.list_notes()
        tags = db.all_tags()
        words = sum((len((n.body or "").split()) for n in notes))
        todos = sum(( (n.body or "").count("- [ ]") ) for n in notes)
        dones = sum(( (n.body or "").count("- [x]") ) for n in notes)
        QMessageBox.information(self, "统计",
            f"笔记：{len(notes)}\n"
            f"标签：{len(tags)}\n"
            f"字数：{words}\n"
            f"待办未完成：{todos}\n"
            f"待办已完成：{dones}")

    def _open_logs_folder(self) -> None:
        from app.db import _db_dir
        import os, sys
        d = _db_dir()
        try:
            if sys.platform == "win32": os.startfile(d)  # type: ignore
            elif sys.platform == "darwin": __import__("subprocess").run(["open", str(d)])
            else: __import__("subprocess").run(["xdg-open", str(d)])
        except Exception as e:
            QMessageBox.warning(self, "日志", f"无法打开文件夹：{e}")

    def _about(self) -> None:
        from PySide6.QtWidgets import QMessageBox
        QMessageBox.about(self, "关于 yournote",
                          "yournote v0.7（桌面版）\n\n"
                          "本地优先的 Markdown 笔记。\n"
                          "数据保存在本机。")

    def _copy_note_wikilink(self, nid: int) -> None:
        note = db.get_note(nid)
        if not note:
            return
        from PySide6.QtWidgets import QApplication
        QApplication.clipboard().setText(f"[[{note.title}]]")
        self.statusBar().showMessage(f"已复制 [[{note.title}]]", 3000)

    def _add_feed(self) -> None:
        from PySide6.QtWidgets import QInputDialog
        url, ok = QInputDialog.getText(self, "添加 RSS 订阅", "订阅地址：")
        if not ok or not url.strip():
            return
        url = url.strip()
        try:
            import feedparser
            d = feedparser.parse(url)
            title = d.feed.get("title", url) if d.feed else url
            db.add_feed(url, title)
            self.statusBar().showMessage(f"已添加订阅：{title}", 5000)
            self._refresh_feeds()
        except Exception as e:
            self.statusBar().showMessage(f"添加订阅失败：{e}", 5000)

    def _refresh_feeds(self) -> None:
        import feedparser
        feeds = db.list_feeds()
        added = 0
        for f in feeds:
            try:
                d = feedparser.parse(f["url"])
                for entry in d.entries[:5]:
                    entry_title = entry.get("title", "(无标题)")
                    body = entry.get("summary", "") or entry.get("description", "")
                    # strip HTML tags crudely
                    import re
                    body = re.sub(r"<[^>]+>", "", body)
                    body = body.strip()
                    link = entry.get("link", "")
                    md = f"来源：[{f['title']}]({link})\n\n{body}" if link else f"来源：{f['title']}\n\n{body}"
                    db.create_note(entry_title, md)
                    added += 1
                db.touch_feed(f["id"])
            except Exception:
                continue
        self._on_data_changed()
        self.statusBar().showMessage(f"已从 {len(feeds)} 个订阅抓取 {added} 篇新文章", 5000)

    def _manage_feeds(self) -> None:
        from PySide6.QtWidgets import QDialog, QVBoxLayout, QListWidget, QPushButton, QHBoxLayout, QMessageBox
        dlg = QDialog(self)
        dlg.setWindowTitle("管理订阅")
        lay = QVBoxLayout(dlg)
        lst = QListWidget()
        for f in db.list_feeds():
            lst.addItem(f"{f['title']}  ({f['url']})")
        lay.addWidget(lst)
        row = QHBoxLayout()
        del_btn = QPushButton("删除所选")
        close_btn = QPushButton("关闭")
        row.addWidget(del_btn); row.addWidget(close_btn)
        lay.addLayout(row)

        def _del():
            row_items = lst.selectedIndexes()
            if not row_items:
                return
            idx = row_items[0].row()
            feeds = db.list_feeds()
            if idx < len(feeds):
                db.delete_feed(feeds[idx]["id"])
                lst.takeItem(idx)

        del_btn.clicked.connect(_del)
        close_btn.clicked.connect(dlg.accept)
        dlg.exec()

    def _export_json(self) -> None:
        nid = self.editor.current_note_id()
        note = db.get_note(nid) if nid else None
        if not note:
            return
        import json
        path, _ = QFileDialog.getSaveFileName(self, "导出 JSON", f"{note.title or 'note'}.json", "JSON (*.json)")
        if path:
            data = {"title": note.title, "body": note.body, "tags": note.tags, "created": note.created_at, "modified": note.updated_at}
            from pathlib import Path
            Path(path).write_text(json.dumps(data, ensure_ascii=False, indent=2), encoding="utf-8")
            self.statusBar().showMessage(f"已导出到 {path}", 3000)

    def _export_all_json(self) -> None:
        import json
        path, _ = QFileDialog.getSaveFileName(self, "导出全部笔记为 JSON", "yournote-export.json", "JSON (*.json)")
        if path:
            notes = db.list_notes(include_trash=False)
            data = [{"title": n.title, "body": n.body, "tags": n.tags, "created": n.created_at, "modified": n.updated_at} for n in notes]
            from pathlib import Path
            Path(path).write_text(json.dumps(data, ensure_ascii=False, indent=2), encoding="utf-8")
            self.statusBar().showMessage(f"已导出 {len(data)} 篇笔记到 {path}", 3000)

    def _toggle_focus(self, on: bool) -> None:
        self.list_panel.setVisible(not on)

    def _focus_search(self) -> None:
        self.list_panel._search.lineEdit().setFocus()
        self.list_panel._search.lineEdit().selectAll()

    def _apply_font_size(self, size: int) -> None:
        # Apply to every open tab; also remember so newly opened tabs pick it up.
        for i in range(self.tabs.count()):
            ed = self.tabs.widget(i)
            if isinstance(ed, EditorPanel):
                f = ed._body.font()
                f.setPointSize(size)
                ed._body.setFont(f)

    def _zoom_in(self) -> None:
        cur = self.prefs.get("editor_font_size", 14)
        self._apply_font_size(min(28, cur + 1))
        self.prefs["editor_font_size"] = min(28, cur + 1)
        settings.save(self.prefs)

    def _zoom_out(self) -> None:
        cur = self.prefs.get("editor_font_size", 14)
        self._apply_font_size(max(8, cur - 1))
        self.prefs["editor_font_size"] = max(8, cur - 1)
        settings.save(self.prefs)

    def _update_statusbar(self) -> None:
        body = self.editor._body.toPlainText() if self.editor._note else ""
        chars = len(body)
        words = len(body.split()) if body.strip() else 0
        mins = max(1, round(words / 200)) if words else 0
        read = f" · 约 {mins} 分钟读完" if mins else ""
        total = len(db.list_notes())
        nid = self.editor._note.id if self.editor._note else None
        id_str = f" · #{nid}" if nid else ""
        tags = len(db.all_tags())
        tags_str = f" · {tags} 标签"
        # db size
        try:
            import os as _os
            sz = _os.path.getsize(db.DB_PATH)
            if sz >= 1024 * 1024:
                db_size = f" · {sz / 1024 / 1024:.1f} MB 数据库"
            else:
                db_size = f" · {sz / 1024:.0f} KB 数据库"
        except Exception:
            db_size = ""
        # cursor position
        try:
            cur = self.editor._body.textCursor()
            line = cur.blockNumber() + 1
            col = cur.positionInBlock() + 1
            caret = f" · L{line}:C{col}"
            sel_n = len(cur.selectedText())
            sel = f" · 已选 {sel_n} 字" if sel_n else ""
        except Exception:
            caret = ""
            sel = ""
        goal = int(self.prefs.get("word_goal", 0))
        autosave = " · 自动保存 0.5 秒"
        if goal > 0:
            pct = min(100, int(words * 100 / goal))
            bar = "█" * (pct // 10) + "░" * (10 - pct // 10)
            self.statusBar().showMessage(f"{words}/{goal} 词 [{bar}]{caret}{sel}{id_str} · {chars} 字符{read} · {total} 篇笔记{tags_str}{db_size}{autosave}")
        else:
            self.statusBar().showMessage(f"{chars} 字符{caret}{sel}{id_str} · {words} 词{read} · {total} 篇笔记{tags_str}{db_size}{autosave}")

    def _open_settings(self) -> None:
        dlg = SettingsDialog(self.prefs, self)
        if dlg.exec() == dlg.Accepted:
            vals = dlg.values()
            self.prefs["editor_font_size"] = vals["editor_font_size"]
            self._apply_font_size(vals["editor_font_size"])
            if vals["dark_mode"] != self.act_dark.isChecked():
                self.act_dark.setChecked(vals["dark_mode"])
                self._apply_theme(vals["dark_mode"])
            self.prefs["maximize_on_start"] = vals.get("maximize_on_start", False)
            self.prefs["gh_token"] = vals.get("gh_token", "")
            self.prefs["gh_login"] = vals.get("gh_login", "")
            self.prefs["gh_method"] = vals.get("gh_method", "token")
            self.prefs["gh_proxy"] = vals.get("gh_proxy", False)
            self.prefs["cloud_auto_sync"] = vals.get("cloud_auto_sync", False)
            self.prefs["cloud_sync_interval_min"] = vals.get("cloud_sync_interval_min", 5)
            self.prefs["shortcuts"] = vals.get("shortcuts", {})
            self._apply_shortcuts()
            self._setup_auto_sync_timer()
            settings.save(self.prefs)

    def _apply_shortcuts(self) -> None:
        """Apply user-customized shortcuts from prefs to registered QActions."""
        sc = self.prefs.get("shortcuts", {}) or {}
        targets = getattr(self, "_named_actions", {})
        for key, action in targets.items():
            seq = sc.get(key)
            if seq:
                action.setShortcut(QKeySequence(seq))

    def _export_md(self) -> None:
        nid = self.editor.current_note_id()
        if not nid:
            return
        note = db.get_note(nid)
        path, _ = QFileDialog.getSaveFileName(self, "导出 Markdown", f"{note.title or 'note'}.md", "Markdown (*.md)")
        if not path:
            return
        import time as _t
        title = (note.title or "").replace('"', "'")
        created = _t.strftime("%Y-%m-%d %H:%M", _t.localtime(note.created_at))
        updated = _t.strftime("%Y-%m-%d %H:%M", _t.localtime(note.updated_at))
        tags_yaml = "[" + ", ".join(t.replace('"', "'") for t in note.tags) + "]" if note.tags else "[]"
        fm = (
            "---\n"
            f'title: "{title}"\n'
            f"created: {created}\n"
            f"updated: {updated}\n"
            f"tags: {tags_yaml}\n"
            "---\n\n"
        )
        Path(path).write_text(fm + note.body, encoding="utf-8")
        self.statusBar().showMessage(f"已保存到 {path}", 3000)
        from PySide6.QtGui import QDesktopServices
        from PySide6.QtCore import QUrl
        QDesktopServices.openUrl(QUrl.fromLocalFile(str(Path(path).parent)))

    def _export_all_zip(self) -> None:
        import zipfile, re
        notes = db.list_notes()
        if not notes:
            self.statusBar().showMessage("没有可导出的笔记", 2000)
            return
        path, _ = QFileDialog.getSaveFileName(self, "导出全部笔记为 zip", "yournote-export.zip", "Zip (*.zip)")
        if not path:
            return
        used: dict[str, int] = {}
        def safe(name: str) -> str:
            base = re.sub(r'[\\/:*?"<>|]', "_", (name or "untitled")).strip() or "untitled"
            n = used.get(base, 0)
            used[base] = n + 1
            return f"{base}.md" if n == 0 else f"{base}-{n}.md"
        with zipfile.ZipFile(path, "w", zipfile.ZIP_DEFLATED) as z:
            for n in notes:
                fname = safe(n.title)
                body = f"# {n.title}\n\nTags: {', '.join(n.tags)}\n\n" + n.body
                z.writestr(fname, body)
        self.statusBar().showMessage(f"已导出 {len(notes)} 篇笔记到 {path}", 4000)

    def _export_txt(self) -> None:
        nid = self.editor.current_note_id()
        if not nid:
            return
        note = db.get_note(nid)
        path, _ = QFileDialog.getSaveFileName(self, "导出纯文本", f"{note.title or 'note'}.txt", "Text (*.txt)")
        if not path:
            return
        Path(path).write_text(note.body, encoding="utf-8")
        self.statusBar().showMessage(f"已保存到 {path}", 3000)

    def _export_html(self) -> None:
        nid = self.editor.current_note_id()
        if not nid:
            return
        note = db.get_note(nid)
        path, _ = QFileDialog.getSaveFileName(self, "导出 HTML", f"{note.title or 'note'}.html", "HTML (*.html)")
        if not path:
            return
        body_html = md_to_html(note.body)
        # build TOC from headings
        toc_items = []
        for line in note.body.splitlines():
            m = re.match(r'^(#{1,3})\s+(.*)', line)
            if m:
                level = len(m.group(1))
                title = m.group(2).strip()
                anchor = re.sub(r'[^a-z0-9]+', '-', title.lower()).strip('-')
                toc_items.append(f'<li style="margin-left:{(level-1)*18}px"><a href="#{anchor}">{title}</a></li>')
        toc = ""
        if toc_items:
            toc = '<h2>Contents</h2><ul style="list-style:none;padding-left:0">' + "".join(toc_items) + "</ul><hr>"
        html = f"""<!doctype html>
<html><head><meta charset="utf-8"><title>{note.title or 'note'}</title>
<style>
body{{max-width:760px;margin:40px auto;padding:0 20px;font-family:Segoe UI,sans-serif;line-height:1.6;color:#24292f}}
h1,h2,h3{{line-height:1.2;border-bottom:1px solid #eaecef;padding-bottom:.3em}}
pre{{background:#1e1e1e;color:#d4d4d4;padding:14px;border-radius:6px;overflow-x:auto;font-family:Consolas,monospace;font-size:13px;border-left:3px solid #0969da}}
code{{background:#f0f0f0;padding:2px 6px;border-radius:3px;font-family:Consolas,monospace}}
pre code{{background:transparent;padding:0;color:inherit}}
table{{border-collapse:collapse;margin:12px 0}}th,td{{border:1px solid #d0d7de;padding:6px 12px}}th{{background:#f6f8fa}}
blockquote{{border-left:3px solid #888;padding-left:12px;color:#666;margin:12px 0}}
img{{max-width:100%}}
</style>
</head><body><h1>{note.title or '(无标题)'}</h1>{toc}{body_html}</body></html>"""
        Path(path).write_text(html, encoding="utf-8")
        self.statusBar().showMessage(f"已保存到 {path}", 3000)

    def _export_pdf(self) -> None:
        nid = self.editor.current_note_id()
        if not nid:
            return
        note = db.get_note(nid)
        path, _ = QFileDialog.getSaveFileName(self, "导出 PDF", f"{note.title or 'note'}.pdf", "PDF (*.pdf)")
        if not path:
            return
        doc = QTextDocument()
        footer = f'<div style="text-align:center;color:#888;font-size:10px;margin-top:30px">yournote · 导出于 {time.strftime("%Y-%m-%d %H:%M")}</div>'
        doc.setHtml(md_to_html(note.body) + footer)
        printer = QPrinter(QPrinter.HighResolution)
        printer.setOutputFormat(QPrinter.PdfFormat)
        printer.setOutputFileName(path)
        doc.print_(printer)
        self.statusBar().showMessage(f"已保存到 {path}", 3000)

    def _on_backlink(self, title: str) -> None:
        self._on_wiki_link(title)

    def _new_from_template(self, template: str) -> None:
        import time as _t
        body = template.replace("{date}", _t.strftime("%Y-%m-%d"))
        first = body.lstrip().splitlines()[0].lstrip("# ").strip() if body.strip() else "新笔记"
        note = db.create_note_with_body(first, body)
        self.list_panel.refresh()
        self.list_panel.select_note(note.id)
        self.editor.load_note(db.get_note(note.id))

    def _on_search_changed(self, text: str) -> None:
        self.editor.highlight_search(text.strip())

    def _on_wiki_link(self, title: str) -> None:
        n = db.find_by_title(title)
        if n:
            self.list_panel.refresh()
            self.list_panel.select_note(n.id)
            self.editor.load_note(n)
            self.statusBar().showMessage(f"→ {n.title}", 2000)
        else:
            if QMessageBox.question(
                self, "创建笔记？",
                f"没有名为「{title}」的笔记，是否创建？",
                QMessageBox.Yes | QMessageBox.No,
            ) == QMessageBox.Yes:
                note = db.create_note_with_body(title, "")
                self.list_panel.refresh()
                self.list_panel.select_note(note.id)
                self.editor.load_note(db.get_note(note.id))

    def _import_files(self) -> None:
        paths, _ = QFileDialog.getOpenFileNames(
            self, "导入笔记", "", "Notes (*.md *.txt *.markdown);;All files (*)"
        )
        if not paths:
            return
        imported = 0
        for p in paths:
            try:
                txt = Path(p).read_text(encoding="utf-8", errors="replace")
            except Exception as e:
                self.statusBar().showMessage(f"读取失败 {p}：{e}", 4000)
                continue
            title = Path(p).stem
            # strip leading "# Title" if present
            body = txt
            lines = txt.split("\n", 1)
            if lines and lines[0].startswith("# "):
                title = lines[0][2:].strip()
                body = lines[1] if len(lines) > 1 else ""
            db.create_note_with_body(title, body)
            imported += 1
        self.list_panel.refresh()
        self.statusBar().showMessage(f"已导入 {imported} 篇笔记", 3000)

    def _print_note(self) -> None:
        from PySide6.QtPrintSupport import QPrintDialog
        nid = self.editor.current_note_id()
        if not nid:
            return
        note = db.get_note(nid)
        doc = QTextDocument()
        doc.setHtml(md_to_html(note.body))
        printer = QPrinter(QPrinter.HighResolution)
        dlg = QPrintDialog(printer, self)
        if dlg.exec() == QPrintDialog.Accepted:
            doc.print_(printer)

    def _print_preview(self) -> None:
        from PySide6.QtPrintSupport import QPrintPreviewDialog
        nid = self.editor.current_note_id()
        if not nid:
            return
        note = db.get_note(nid)
        doc = QTextDocument()
        doc.setHtml(md_to_html(note.body))
        printer = QPrinter(QPrinter.HighResolution)
        dlg = QPrintPreviewDialog(printer, self)
        dlg.paintRequested.connect(doc.print_)
        dlg.exec()

    def _open_data_folder(self) -> None:
        from ..db import _db_dir
        import os, subprocess
        path = str(_db_dir())
        try:
            if sys.platform.startswith("win"):
                os.startfile(path)  # type: ignore[attr-defined]
            elif sys.platform == "darwin":
                subprocess.Popen(["open", path])
            else:
                subprocess.Popen(["xdg-open", path])
            self.statusBar().showMessage(f"已打开 {path}", 3000)
        except Exception as e:
            self.statusBar().showMessage(f"无法打开文件夹：{e}", 3000)

    def _reload_from_disk(self) -> None:
        nid = self.editor.current_note_id()
        if not nid:
            return
        note = db.get_note(nid)
        if note:
            self.editor.set_content(note.body)
            self.statusBar().showMessage("已从磁盘重新加载", 3000)

    def _save_copy(self) -> None:
        nid = self.editor.current_note_id()
        if not nid:
            return
        note = db.get_note(nid)
        if not note:
            return
        new_title = (note.title or "无标题") + "（副本）"
        new_note = db.create_note_with_body(new_title, note.body)
        self.list_panel.refresh()
        self.list_panel.note_selected.emit(new_note.id)
        self.statusBar().showMessage("已保存副本", 3000)

    def _about(self) -> None:
        QMessageBox.information(
            self, "yournote",
            "yournote 桌面版 v28\nPython {}\nPySide6 {}\n系统：{}\n\n".format(
                __import__("sys").version.split()[0],
                __import__("PySide6.QtCore").QtCore.__version__,
                __import__("platform").system() + " " + __import__("platform").release(),
            ) +
            f"数据库：{db.DB_PATH}\n大小：{__import__('os').path.getsize(db.DB_PATH) // 1024} KB",
        )

    def _open_data_folder(self) -> None:
        import os, subprocess
        folder = os.path.dirname(db.DB_PATH)
        try:
            if sys.platform == "win32":
                os.startfile(folder)  # type: ignore[attr-defined]
            elif sys.platform == "darwin":
                subprocess.Popen(["open", folder])
            else:
                subprocess.Popen(["xdg-open", folder])
        except Exception as e:
            QMessageBox.warning(self, "错误", f"无法打开文件夹：{e}")

    def _backup_now(self) -> None:
        auto_backup()
        self.statusBar().showMessage("备份已创建", 3000)

    def _open_images_folder(self) -> None:
        import os, subprocess
        folder = os.path.join(os.path.dirname(db.DB_PATH), "images")
        os.makedirs(folder, exist_ok=True)
        try:
            if sys.platform == "win32":
                os.startfile(folder)  # type: ignore[attr-defined]
            elif sys.platform == "darwin":
                subprocess.Popen(["open", folder])
            else:
                subprocess.Popen(["xdg-open", folder])
        except Exception as e:
            self.statusBar().showMessage(f"无法打开文件夹：{e}", 4000)

    def _open_backup_folder(self) -> None:
        import os, subprocess
        folder = os.path.join(os.path.dirname(db.DB_PATH), "backups")
        os.makedirs(folder, exist_ok=True)
        try:
            if sys.platform == "win32":
                os.startfile(folder)  # type: ignore[attr-defined]
            elif sys.platform == "darwin":
                subprocess.Popen(["open", folder])
            else:
                subprocess.Popen(["xdg-open", folder])
        except Exception as e:
            QMessageBox.warning(self, "错误", f"无法打开文件夹：{e}")

    def _reload_db(self) -> None:
        self.editor.flush()
        db.close()
        db.init_db()
        self.list_panel.refresh()
        self.statusBar().showMessage("数据库已重新加载", 3000)

    def _new_from_clipboard(self) -> None:
        from PySide6.QtWidgets import QApplication
        text = QApplication.clipboard().text().strip()
        if not text:
            self.statusBar().showMessage("剪贴板为空", 3000)
            return
        title = text.split("\n")[0][:50] or "无标题"
        note = db.create_note_with_body(title, text)
        self.list_panel.refresh()
        self.list_panel.note_selected.emit(note.id)
        self.statusBar().showMessage("已从剪贴板新建笔记", 3000)

    def _toggle_line_numbers(self, on: bool) -> None:
        if self.editor is None:
            return
        self.editor._line_area.setVisible(on)
        self.editor.setViewportMargins(self.editor.line_number_area_width() if on else 0, 0, 0, 0)

    def _toggle_preview(self, on: bool) -> None:
        self.preview.setVisible(on)

    def _toggle_on_top(self, on: bool) -> None:
        from PySide6.QtCore import Qt
        flags = self.windowFlags()
        if on:
            flags |= Qt.WindowStaysOnTopHint
        else:
            flags &= ~Qt.WindowStaysOnTopHint
        self.setWindowFlags(flags)
        self.show()

    def _toggle_fullscreen(self) -> None:
        if self.isFullScreen():
            self.showNormal()
        else:
            self.showFullScreen()

    def _toggle_status_bar(self, on: bool) -> None:
        self.statusBar().setVisible(on)

    def _toggle_word_count(self, on: bool) -> None:
        self.statusBar().setVisible(on)

    def _copy_as_html(self) -> None:
        nid = self.editor.current_note_id()
        note = db.get_note(nid) if nid else None
        if not note:
            return
        from PySide6.QtWidgets import QApplication
        html = md_to_html(note.body)
        QApplication.clipboard().setText(html)
        self.statusBar().showMessage("已复制 HTML 到剪贴板", 2000)

    def _copy_as_markdown(self) -> None:
        nid = self.editor.current_note_id()
        note = db.get_note(nid) if nid else None
        if not note:
            return
        from PySide6.QtWidgets import QApplication
        QApplication.clipboard().setText(note.body)
        self.statusBar().showMessage("已复制 Markdown 到剪贴板", 2000)

    def _toggle_distraction_free(self, on: bool) -> None:
        self.list_panel.setVisible(not on)
        self.editor._outline.setVisible(not on)

    def _show_shortcuts(self) -> None:
        QMessageBox.information(self, "键盘快捷键",
            "Ctrl+N        新建笔记\n"
            "Ctrl+E        导出 Markdown\n"
            "Ctrl+F        编辑器内查找\n"
            "Ctrl+K        命令面板\n"
            "Ctrl+J        专注模式\n"
            "Ctrl+H        版本历史\n"
            "Ctrl+M        设置提醒\n"
            "Ctrl+B/I/`    加粗 / 斜体 / 行内代码\n"
            "Ctrl+P        打印\n"
            "Ctrl+Shift+D  插入时间戳\n"
            "Ctrl+L        锁定 / 解锁笔记")

    def _open_github(self) -> None:
        import webbrowser
        webbrowser.open("https://github.com/arthur1573/yournote")

    def _open_docs(self) -> None:
        import webbrowser
        webbrowser.open("https://github.com/arthur1573/yournote/wiki")

    def _check_updates(self) -> None:
        import webbrowser
        webbrowser.open("https://github.com/arthur1573/yournote/releases")
        QMessageBox.information(self, "检查更新", "正在打开发布页…\n当前版本：v28")

    def _release_notes(self) -> None:
        import webbrowser
        webbrowser.open("https://github.com/arthur1573/yournote/releases/latest")

    def _show_readme_note(self) -> None:
        from app import db
        for n in db.list_notes():
            title = n.title or ""
            if "关于 yournote" in title or "README" in title.upper():
                self._load_note(n.id)
                return
        self.statusBar().showMessage("未找到 README 笔记", 2000)

    def _duplicate_line(self) -> None:
        cursor = self.editor.textCursor()
        cursor.movePosition(cursor.StartOfBlock)
        cursor.movePosition(cursor.EndOfBlock, cursor.KeepAnchor)
        line = cursor.selectedText()
        cursor.movePosition(cursor.EndOfBlock)
        cursor.insertText("\n" + line)

    def _join_lines(self) -> None:
        cursor = self.editor.textCursor()
        cursor.movePosition(cursor.EndOfBlock)
        cursor.deleteChar()

    def _new_from_selection(self) -> None:
        text = self.editor.textCursor().selectedText().replace("\u2029", "\n")
        if not text.strip():
            self.statusBar().showMessage("未选中内容", 2000)
            return
        from app import db
        nid = db.create_note(title=text[:40], body=text)
        self._refresh_list()
        self._load_note(nid)
        self.statusBar().showMessage("已从选中文本新建笔记", 2000)

    def _select_line(self) -> None:
        cursor = self.editor.textCursor()
        cursor.movePosition(cursor.StartOfBlock)
        cursor.movePosition(cursor.EndOfBlock, cursor.KeepAnchor)
        self.editor.setTextCursor(cursor)

    def _transpose_chars(self) -> None:
        cursor = self.editor.textCursor()
        pos = cursor.position()
        if pos <= 0:
            return
        cursor.setPosition(pos - 1, cursor.KeepAnchor)
        left = cursor.selectedText()
        cursor.setPosition(pos)
        cursor.setPosition(pos + 1, cursor.KeepAnchor)
        right = cursor.selectedText()
        if not right:
            return
        cursor.setPosition(pos - 1, cursor.KeepAnchor)
        cursor.insertText(right + left)

    def _expand_to_word(self) -> None:
        cursor = self.editor.textCursor()
        cursor.select(cursor.WordUnderCursor)
        self.editor.setTextCursor(cursor)

    def _toggle_comment(self) -> None:
        cursor = self.editor.textCursor()
        cursor.movePosition(cursor.StartOfBlock)
        cursor.movePosition(cursor.EndOfBlock, cursor.KeepAnchor)
        line = cursor.selectedText()
        if line.startswith("# "):
            cursor.removeSelectedText()
            cursor.insertText(line[2:])
        else:
            cursor.removeSelectedText()
            cursor.insertText("# " + line)

    def _delete_line(self) -> None:
        cursor = self.editor.textCursor()
        cursor.movePosition(cursor.StartOfBlock)
        cursor.movePosition(cursor.EndOfBlock, cursor.KeepAnchor)
        cursor.removeSelectedText()
        cursor.deleteChar()

    def _move_line(self, delta: int) -> None:
        cursor = self.editor.textCursor()
        cursor.movePosition(cursor.StartOfBlock)
        cursor.movePosition(cursor.EndOfBlock, cursor.KeepAnchor)
        line = cursor.selectedText()
        cursor.removeSelectedText()
        cursor.deleteChar()
        cursor.movePosition(cursor.Up if delta < 0 else cursor.Down)
        cursor.movePosition(cursor.EndOfBlock)
        cursor.insertText(("\n" if delta > 0 else "") + line + ("" if delta > 0 else "\n"))

    def closeEvent(self, e) -> None:
        self.tabs.flush_all()
        self.prefs["window_geometry"] = list(self.geometry().getRect())
        if self.editor is not None and self.editor._note and self.editor._note.id is not None:
            self.prefs["last_note_id"] = self.editor._note.id
        settings.save(self.prefs)
        # minimize to tray instead of quitting
        e.ignore()
        self.hide()
        self._tray.showMessage("yournote", "已最小化到系统托盘，右键托盘图标可退出。",
                               QSystemTrayIcon.Information, 2000)

    # ---- v39 new features ----

    def _export_note_zip(self) -> None:
        import re, zipfile
        from pathlib import Path
        nid = self.editor.current_note_id()
        if not nid:
            self.statusBar().showMessage("未选中笔记", 2000)
            return
        note = db.get_note(nid)
        if not note:
            return
        from PySide6.QtWidgets import QFileDialog
        default_name = (note.title or "note").strip().replace("/", "_") + ".zip"
        path, _ = QFileDialog.getSaveFileName(self, "导出笔记为 .zip", default_name, "ZIP (*.zip)")
        if not path:
            return
        body = note.body or ""
        images_dir = db._db_dir() / "images"
        refs = re.findall(r'!\[[^\]]*\]\((images/[^)\s]+)\)', body)
        with zipfile.ZipFile(path, "w", zipfile.ZIP_DEFLATED) as z:
            z.writestr("note.md", f"# {note.title or ''}\n\n{body}")
            seen = set()
            for rel in refs:
                if rel in seen:
                    continue
                seen.add(rel)
                src = db._db_dir() / rel
                if src.exists():
                    z.write(src, arcname=rel)
        self.statusBar().showMessage(f"已导出 {path}（{len(seen)} 张图片）", 4000)

    def _compact_db(self) -> None:
        try:
            new_size = db.compact_db()
            kb = new_size / 1024
            self.statusBar().showMessage(f"数据库已整理：{kb:.0f} KB", 4000)
        except Exception as e:
            self.statusBar().showMessage(f"数据库整理失败：{e}", 4000)

    def _lock_all(self) -> None:
        from PySide6.QtWidgets import QInputDialog, QLineEdit
        pw, ok = QInputDialog.getText(self, "锁定全部笔记",
                                      "锁定全部笔记的密码：",
                                      QLineEdit.Password)
        if not ok or not pw:
            return
        n = db.set_all_locked(True, pw)
        self.list_panel.refresh()
        self.statusBar().showMessage(f"已锁定 {n} 篇笔记", 4000)

    def _unlock_all(self) -> None:
        n = db.set_all_locked(False, "")
        self.list_panel.refresh()
        self.statusBar().showMessage(f"已解锁 {n} 篇笔记", 4000)

    def _goto_next_note(self) -> None:
        self._goto_relative(1)

    def _goto_prev_note(self) -> None:
        self._goto_relative(-1)

    def _goto_relative(self, delta: int) -> None:
        cur = self.list_panel.current_note_id()
        ids = [self.list_panel._list.item(i).data(Qt.UserRole)
               for i in range(self.list_panel._list.count())]
        if not ids:
            return
        if cur is None:
            idx = 0 if delta > 0 else len(ids) - 1
        else:
            try:
                idx = ids.index(cur) + delta
            except ValueError:
                idx = 0
            idx = max(0, min(len(ids) - 1, idx))
        self.list_panel.select_note(ids[idx])

    # ---- v40 new features ----

    def _import_from_url(self) -> None:
        import urllib.request, re, html as ihtml
        from PySide6.QtWidgets import QInputDialog
        url, ok = QInputDialog.getText(self, "从链接导入", "文章链接：")
        if not ok or not url.strip():
            return
        url = url.strip()
        try:
            req = urllib.request.Request(url, headers={"User-Agent": "Mozilla/5.0 yournote"})
            with urllib.request.urlopen(req, timeout=20) as r:
                raw = r.read(1_000_000).decode("utf-8", errors="ignore")
        except Exception as e:
            self.statusBar().showMessage(f"抓取失败：{e}", 5000)
            return
        m = re.search(r"<title[^>]*>(.*?)</title>", raw, re.I | re.S)
        title = ihtml.unescape(m.group(1).strip()) if m else "已导入"
        # crude body extract: strip scripts/styles/tags
        body = re.sub(r"<script.*?</script>", "", raw, flags=re.I | re.S)
        body = re.sub(r"<style.*?</style>", "", body, flags=re.I | re.S)
        body = re.sub(r"<[^>]+>", "\n", body)
        body = ihtml.unescape(body)
        body = re.sub(r"\n{3,}", "\n\n", body).strip()
        note = db.create_note_with_body(title, f"Imported from {url}\n\n{body}")
        self.list_panel.refresh()
        self.list_panel.select_note(note.id)
        self.statusBar().showMessage(f"已导入「{title}」", 4000)

    def _export_all_html(self) -> None:
        from PySide6.QtWidgets import QFileDialog
        path, _ = QFileDialog.getSaveFileName(self, "导出全部笔记为单个 HTML",
                                              "yournote-all.html", "HTML (*.html)")
        if not path:
            return
        notes = [n for n in db.list_notes(include_trashed=False) if not n.trashed]
        parts = ["<html><head><meta charset='utf-8'><title>yournote export</title>",
                 "<style>body{font-family:sans-serif;max-width:800px;margin:2em auto;padding:0 1em;line-height:1.6}"
                 "h1{border-bottom:1px solid #ccc;padding-bottom:.3em}"
                 "nav{background:#f5f5f5;padding:1em;border-radius:4px;margin-bottom:2em}</style></head><body>"]
        parts.append("<nav><h2>All notes</h2><ol>")
        for n in notes:
            parts.append(f"<li><a href='#n{n.id}'>{_esc(n.title)}</a></li>")
        parts.append("</ol></nav>")
        for n in notes:
            parts.append(f"<h1 id='n{n.id}'>{_esc(n.title)}</h1>")
            parts.append(f"<pre style='white-space:pre-wrap'>{_esc(n.body or '')}</pre><hr>")
        parts.append("</body></html>")
        Path(path).write_text("\n".join(parts), encoding="utf-8")
        self.statusBar().showMessage(f"已导出 {len(notes)} 篇笔记到 {path}", 4000)

    # ---- v41 new features ----

    def _toggle_list(self) -> None:
        self.list_panel.setVisible(not self.list_panel.isVisible())

    def _new_from_clipboard(self) -> None:
        from PySide6.QtWidgets import QApplication
        text = QApplication.clipboard().text().strip()
        if not text:
            self.statusBar().showMessage("剪贴板为空", 2000)
            return
        first_line = text.splitlines()[0][:60] or "无标题"
        note = db.create_note_with_body(first_line, text)
        self.list_panel.refresh()
        self.list_panel.select_note(note.id)
        self.statusBar().showMessage(f"已从剪贴板新建笔记「{first_line}」", 3000)

    def _rename_selected(self) -> None:
        nid = self.list_panel.current_note_id()
        if nid:
            self._rename_note(nid)

    # ---- v42 new features ----

    def _insert_checkbox(self) -> None:
        self.editor._body.textCursor().insertText("- [ ] ")

    def _insert_divider(self) -> None:
        cur = self.editor._body.textCursor()
        cur.insertText("\n---\n")

    def _new_daily_note(self) -> None:
        import datetime
        today = datetime.date.today().isoformat()
        existing = db.find_by_title(today)
        if existing:
            self.list_panel.select_note(existing.id)
            self.statusBar().showMessage(f"每日笔记 {today} 已存在", 3000)
            return
        body = f"# {today}\n\n## Morning\n\n## Focus\n\n## Evening\n"
        note = db.create_note_with_body(today, body)
        self.list_panel.refresh()
        self.list_panel.select_note(note.id)

    def _show_shortcuts(self) -> None:
        from PySide6.QtWidgets import QDialog, QVBoxLayout, QTextEdit
        d = QDialog(self)
        d.setWindowTitle("键盘快捷键")
        d.resize(560, 600)
        te = QTextEdit(readOnly=True)
        te.setPlainText("""通用
  Ctrl+N            新建笔记
  Ctrl+Shift+N      从剪贴板新建笔记
  Ctrl+Alt+N        新建每日笔记
  Ctrl+S / Ctrl+E   导出笔记
  Ctrl+P            打印
  Ctrl+K            命令面板
  F2                重命名所选笔记
  F11               全屏
  Ctrl+\\            显示 / 隐藏笔记列表

编辑
  Ctrl+B / I / `    加粗 / 斜体 / 行内代码
  Ctrl+Shift+K      插入待办
  Ctrl+Shift+U      插入分割线
  Ctrl+Shift+D      插入时间戳
  Ctrl+F            笔记内查找
  Ctrl+/            切换注释
  Ctrl+D / Del      删除行
  Ctrl+Shift+上/下  上移 / 下移当前行
  Ctrl+G            跳转到行
  Ctrl+Z / Y        撤销 / 重做
  Tab               插入 4 个空格

导航
  Alt+下 / 上       下一篇 / 上一篇笔记
  Ctrl+J            专注模式
  Ctrl+H            版本历史
  Ctrl+L            锁定 / 解锁笔记

视图
  Ctrl+= / - / 0    放大 / 缩小 / 重置缩放
""")
        lay = QVBoxLayout(d)
        lay.addWidget(te)
        d.exec()

    # ---- v43 new features ----

    def _find_replace(self) -> None:
        from PySide6.QtWidgets import QInputDialog
        find, ok = QInputDialog.getText(self, "查找替换", "查找：")
        if not ok or not find:
            return
        repl, ok = QInputDialog.getText(self, "查找替换", f"将「{find}」替换为：")
        if not ok:
            return
        body = self.editor._body.toPlainText()
        count = body.count(find)
        new = body.replace(find, repl)
        self.editor._body.setPlainText(new)
        self.statusBar().showMessage(f"已替换 {count} 处", 4000)

    def _transform_selection(self, mode: str) -> None:
        cur = self.editor._body.textCursor()
        if not cur.hasSelection():
            return
        t = cur.selectedText()
        if mode == "upper":
            cur.insertText(t.upper())
        else:
            cur.insertText(t.lower())

    # ---- v44 new features ----

    def _new_from_selection(self) -> None:
        cur = self.editor._body.textCursor()
        text = cur.selectedText().strip() if cur.hasSelection() else ""
        if not text:
            self.statusBar().showMessage("未选中内容", 2000)
            return
        first = text.splitlines()[0][:60] or "无标题"
        note = db.create_note_with_body(first, text)
        self.list_panel.refresh()
        self.list_panel.select_note(note.id)
        self.statusBar().showMessage(f"已从选中文本新建笔记「{first}」", 3000)

    # ---- v45 new features ----

    def _open_data_folder(self) -> None:
        from PySide6.QtGui import QDesktopServices
        from PySide6.QtCore import QUrl
        QDesktopServices.openUrl(QUrl.fromLocalFile(str(db.DB_PATH.parent)))

    def _insert_date(self) -> None:
        import datetime
        self.editor._body.textCursor().insertText(datetime.date.today().isoformat())

    def _clear_note(self) -> None:
        from PySide6.QtWidgets import QMessageBox
        if QMessageBox.question(self, "清空笔记正文", "确定删除这篇笔记的全部内容？") == QMessageBox.Yes:
            self.editor._body.clear()

    # ---- v46 new features ----

    def _insert_syntax(self, text: str) -> None:
        self.editor._body.textCursor().insertText(text)

    # ---- v67 new features ----

    def _duplicate_line(self) -> None:
        cur = self.editor._body.textCursor()
        cur.movePosition(cur.StartOfBlock)
        cur.movePosition(cur.EndOfBlock, cur.KeepAnchor)
        line = cur.selectedText()
        cur.movePosition(cur.EndOfBlock)
        cur.insertText("\n" + line)
        self.editor._body.setTextCursor(cur)

    def _sort_selected_lines(self) -> None:
        cur = self.editor._body.textCursor()
        if not cur.hasSelection():
            self.statusBar().showMessage("请先选择要排序的行", 2000)
            return
        text = cur.selectedText()
        lines = sorted(text.splitlines(), key=str.lower)
        cur.insertText("\n".join(lines))

    def _trim_trailing_whitespace_menu(self) -> None:
        self.editor.trim_trailing_whitespace()
        self.statusBar().showMessage("已去除行尾空白", 2000)

    def _report_issue(self) -> None:
        from PySide6.QtGui import QDesktopServices
        from PySide6.QtCore import QUrl
        QDesktopServices.openUrl(QUrl("https://github.com/arthur1573/yournote/issues/new"))

    # ---- v68: global search & comment toggle ----

    def _toggle_comment_menu(self) -> None:
        self.editor._toggle_comment()

    def _global_search(self) -> None:
        from PySide6.QtWidgets import QDialog, QVBoxLayout, QLineEdit, QListWidget, QListWidgetItem, QLabel
        dlg = QDialog(self)
        dlg.setWindowTitle("全局搜索")
        dlg.resize(600, 400)
        lay = QVBoxLayout(dlg)
        box = QLineEdit(); box.setPlaceholderText("在全部笔记中搜索…（回车=搜索）")
        results = QListWidget()
        lay.addWidget(QLabel("输入关键词："))
        lay.addWidget(box)
        lay.addWidget(results)

        def do_search():
            q = box.text().strip()
            results.clear()
            if not q: return
            for h in db.search_snippets(q):
                item = QListWidgetItem(f"{h['title']}\n{h['snippet']}")
                item.setData(32, h["note_id"])
                results.addItem(item)

        def open_item(item):
            nid = item.data(32)
            if nid:
                self.list_panel.select_note(nid)
                dlg.accept()

        box.returnPressed.connect(do_search)
        results.itemActivated.connect(open_item)
        results.itemDoubleClicked.connect(open_item)
        dlg.exec()

    # ---- v69: line movement & indent menus ----

    def _move_line_up(self) -> None:
        self.editor._move_line(-1)

    def _move_line_down(self) -> None:
        self.editor._move_line(1)

    def _indent_menu(self) -> None:
        self.editor._indent_lines()

    def _outdent_menu(self) -> None:
        self.editor._outdent_lines()

    # ---- v70: goto line & word ops ----

    def _goto_line_menu(self) -> None:
        self.editor._goto_line()

    def _select_word(self) -> None:
        from PySide6.QtGui import QTextCursor
        cur = self.editor._body.textCursor()
        cur.select(QTextCursor.WordUnderCursor)
        self.editor._body.setTextCursor(cur)

    def _delete_word(self) -> None:
        from PySide6.QtGui import QTextCursor
        cur = self.editor._body.textCursor()
        cur.movePosition(QTextCursor.NextWord, QTextCursor.KeepAnchor)
        cur.removeSelectedText()

    # ---- v71: zoom & join lines ----

    def _zoom_in(self) -> None:
        self.editor.set_font_size(self.editor._body.font().pointSize() + 1)

    def _zoom_out(self) -> None:
        self.editor.set_font_size(self.editor._body.font().pointSize() - 1)

    def _zoom_reset(self) -> None:
        self.editor.set_font_size(14)

    def _join_lines(self) -> None:
        from PySide6.QtGui import QTextCursor
        cur = self.editor._body.textCursor()
        cur.movePosition(cur.EndOfBlock)
        cur.deleteChar()
        cur.insertText(" ")

    # ---- v72: time & line utils ----

    def _insert_time(self) -> None:
        import datetime
        self.editor._body.textCursor().insertText(datetime.datetime.now().strftime("%H:%M"))

    def _sort_lines_desc(self) -> None:
        cur = self.editor._body.textCursor()
        if not cur.hasSelection():
            return
        lines = sorted(cur.selectedText().splitlines(), key=str.lower, reverse=True)
        cur.insertText("\n".join(lines))

    def _remove_duplicate_lines(self) -> None:
        cur = self.editor._body.textCursor()
        text = cur.selectedText() if cur.hasSelection() else self.editor._body.toPlainText()
        seen = set()
        out = []
        for line in text.splitlines():
            if line not in seen:
                seen.add(line)
                out.append(line)
        if cur.hasSelection():
            cur.insertText("\n".join(out))
        else:
            self.editor._body.setPlainText("\n".join(out))

    # ---- v73: case & wrap ops ----

    def _swap_case(self) -> None:
        cur = self.editor._body.textCursor()
        if cur.hasSelection():
            cur.insertText(cur.selectedText().swapcase())

    def _wrap_quotes(self) -> None:
        cur = self.editor._body.textCursor()
        if cur.hasSelection():
            t = cur.selectedText()
            cur.insertText(f'"{t}"')

    def _wrap_parens(self) -> None:
        cur = self.editor._body.textCursor()
        if cur.hasSelection():
            t = cur.selectedText()
            cur.insertText(f"({t})")

    # ---- v74: line transforms ----

    def _tabs_to_spaces(self) -> None:
        cur = self.editor._body.textCursor()
        text = cur.selectedText() if cur.hasSelection() else self.editor._body.toPlainText()
        out = text.replace("\t", "    ")
        if cur.hasSelection():
            cur.insertText(out)
        else:
            self.editor._body.setPlainText(out)

    def _sort_lines_by_length(self) -> None:
        cur = self.editor._body.textCursor()
        if not cur.hasSelection():
            return
        lines = sorted(cur.selectedText().splitlines(), key=len)
        cur.insertText("\n".join(lines))

    def _reverse_lines(self) -> None:
        cur = self.editor._body.textCursor()
        if not cur.hasSelection():
            return
        lines = cur.selectedText().splitlines()
        cur.insertText("\n".join(reversed(lines)))

    # ---- v75: case transforms ----

    def _upper(self) -> None:
        cur = self.editor._body.textCursor()
        if cur.hasSelection():
            cur.insertText(cur.selectedText().upper())

    def _lower(self) -> None:
        cur = self.editor._body.textCursor()
        if cur.hasSelection():
            cur.insertText(cur.selectedText().lower())

    def _capitalize(self) -> None:
        cur = self.editor._body.textCursor()
        if cur.hasSelection():
            cur.insertText(cur.selectedText().title())

    # ---- v76: markdown inserts ----

    def _insert_link(self) -> None:
        cur = self.editor._body.textCursor()
        if cur.hasSelection():
            t = cur.selectedText()
            cur.insertText(f"[{t}](https://)")
        else:
            cur.insertText("[text](https://)")

    def _insert_image(self) -> None:
        self.editor._body.textCursor().insertText("![alt](path/to/image.png)")

    def _insert_table(self) -> None:
        self.editor._body.textCursor().insertText("\n| Col1 | Col2 | Col3 |\n|---|---|---|\n|  |  |  |\n")

    # ---- v77: markdown blocks ----

    def _insert_code_block(self) -> None:
        self.editor._body.textCursor().insertText("\n```\ncode\n```\n")

    def _insert_blockquote(self) -> None:
        self.editor._body.textCursor().insertText("\n> quote\n")

    def _insert_ul(self) -> None:
        self.editor._body.textCursor().insertText("\n- item 1\n- item 2\n- item 3\n")

    def _insert_ol(self) -> None:
        self.editor._body.textCursor().insertText("\n1. item 1\n2. item 2\n3. item 3\n")

    # ---- v78: inline styles ----

    def _strikethrough(self) -> None:
        cur = self.editor._body.textCursor()
        t = cur.selectedText() or "text"
        cur.insertText(f"~~{t}~~")

    def _highlight(self) -> None:
        cur = self.editor._body.textCursor()
        t = cur.selectedText() or "text"
        cur.insertText(f"=={t}==")

    def _underline(self) -> None:
        cur = self.editor._body.textCursor()
        t = cur.selectedText() or "text"
        cur.insertText(f"<u>{t}</u>")

    def _task_item(self) -> None:
        self.editor._body.textCursor().insertText("- [ ] task\n")

    # ---- v79: more inserts ----

    def _insert_divider(self) -> None:
        self.editor._body.textCursor().insertText("\n---\n")

    def _insert_footnote(self) -> None:
        cur = self.editor._body.textCursor()
        cur.insertText("[^1]")
        cur.insertText("\n\n[^1]: note\n")

    def _insert_superscript(self) -> None:
        cur = self.editor._body.textCursor()
        t = cur.selectedText() or "x"
        cur.insertText(f"<sup>{t}</sup>")

    def _insert_subscript(self) -> None:
        cur = self.editor._body.textCursor()
        t = cur.selectedText() or "x"
        cur.insertText(f"<sub>{t}</sub>")

    # ---- v80: date inserts ----

    def _insert_date(self) -> None:
        import datetime
        self.editor._body.textCursor().insertText(datetime.date.today().strftime("%Y-%m-%d"))

    def _insert_weekday(self) -> None:
        import datetime
        self.editor._body.textCursor().insertText(datetime.date.today().strftime("%A"))

    def _insert_year(self) -> None:
        import datetime
        self.editor._body.textCursor().insertText(datetime.date.today().strftime("%Y"))

    def _insert_month(self) -> None:
        import datetime
        self.editor._body.textCursor().insertText(datetime.date.today().strftime("%B"))

    # ---- v81: emoji & misc ----

    def _insert_emoji(self) -> None:
        self.editor._body.textCursor().insertText("😀")

    def _insert_emoji_picker(self) -> None:
        emojis = "😀 😁 😂 🤣 😃 😄 😅 😆 😉 😊 😋 😎 🥳 😍 🤩 😘 😗 😙 😚 😇 🤪 🤨 🧐 🤓 😕 😟 🙁 😮 😯 😲 😳 🥺 😦 😧 😨 😰 😥 😢 😭 😱 🤯 😤 😡 😠 🥶 🥵 😳 🥵 🥶"
        self.editor._body.textCursor().insertText(emojis)

    def _insert_today(self) -> None:
        import datetime
        self.editor._body.textCursor().insertText(datetime.date.today().strftime("%A, %B %d, %Y"))

    # ---- v82: callouts ----

    def _insert_checklist(self) -> None:
        self.editor._body.textCursor().insertText("\n- [ ] task 1\n- [ ] task 2\n- [x] done\n")

    def _insert_callout(self) -> None:
        self.editor._body.textCursor().insertText('\n> [!NOTE]\n> note text\n')

    def _insert_tip(self) -> None:
        self.editor._body.textCursor().insertText('\n> [!TIP]\n> tip text\n')

    def _insert_warning(self) -> None:
        self.editor._body.textCursor().insertText('\n> [!WARNING]\n> warning text\n')

    # ---- v83: inserts ----

    def _insert_blockquote(self) -> None:
        self.editor._body.textCursor().insertText("\n> quote\n")

    def _insert_code_block(self) -> None:
        self.editor._body.textCursor().insertText("\n```python\ndef hello():\n    print('hello')\n```\n")

    def _insert_table(self) -> None:
        self.editor._body.textCursor().insertText("\n| col1 | col2 |\n| --- | --- |\n| a | b |\n| c | d |\n")

    def _insert_link(self) -> None:
        cur = self.editor._body.textCursor()
        t = cur.selectedText() or "link"
        cur.insertText(f"[{t}](https://example.com)")

    # ---- v84: more inserts ----

    def _insert_image(self) -> None:
        self.editor._body.textCursor().insertText("![image](https://example.com/image.png)")

    def _insert_ul(self) -> None:
        self.editor._body.textCursor().insertText("\n- item 1\n- item 2\n- item 3\n")

    def _insert_ol(self) -> None:
        self.editor._body.textCursor().insertText("\n1. step 1\n2. step 2\n3. step 3\n")

    def _insert_hr(self) -> None:
        self.editor._body.textCursor().insertText("\n---\n")

    # ---- v85: math & footnote ----

    def _insert_footnote_ref(self) -> None:
        cur = self.editor._body.textCursor()
        cur.insertText("[^1]")
        cur.movePosition(cur.Right, cur.MoveAnchor, 3)
        cur.insertText("\n\n[^1]: footnote text\n")

    def _insert_math_inline(self) -> None:
        cur = self.editor._body.textCursor()
        t = cur.selectedText() or "E=mc^2"
        cur.insertText(f"${t}$")

    def _insert_math_block(self) -> None:
        self.editor._body.textCursor().insertText("\n$$\nE = mc^2\n$$\n")

    def _insert_strikethrough(self) -> None:
        cur = self.editor._body.textCursor()
        t = cur.selectedText() or "text"
        cur.insertText(f"~~{t}~~")

    # ---- v86: inline styles ----

    def _insert_highlight(self) -> None:
        cur = self.editor._body.textCursor()
        t = cur.selectedText() or "highlight"
        cur.insertText(f"=={t}==")

    def _insert_underline(self) -> None:
        cur = self.editor._body.textCursor()
        t = cur.selectedText() or "underline"
        cur.insertText(f"<u>{t}</u>")

    def _insert_bold(self) -> None:
        cur = self.editor._body.textCursor()
        t = cur.selectedText() or "bold"
        cur.insertText(f"**{t}**")

    def _insert_italic(self) -> None:
        cur = self.editor._body.textCursor()
        t = cur.selectedText() or "italic"
        cur.insertText(f"*{t}*")

    # ---- v87: more inserts ----

    def _insert_task(self) -> None:
        self.editor._body.textCursor().insertText("\n- [ ] task\n")

    def _insert_task_done(self) -> None:
        self.editor._body.textCursor().insertText("\n- [x] done\n")

    def _insert_superscript(self) -> None:
        cur = self.editor._body.textCursor()
        t = cur.selectedText() or "2"
        cur.insertText(f"^{t}^")

    def _insert_subscript(self) -> None:
        cur = self.editor._body.textCursor()
        t = cur.selectedText() or "2"
        cur.insertText(f"~{t}~")

    # ---- v88: date inserts ----

    def _insert_date(self) -> None:
        from datetime import datetime
        self.editor._body.textCursor().insertText(datetime.now().strftime("%Y-%m-%d"))

    def _insert_weekday(self) -> None:
        from datetime import datetime
        self.editor._body.textCursor().insertText(datetime.now().strftime("%A"))

    def _insert_year(self) -> None:
        from datetime import datetime
        self.editor._body.textCursor().insertText(datetime.now().strftime("%Y"))

    def _insert_month(self) -> None:
        from datetime import datetime
        self.editor._body.textCursor().insertText(datetime.now().strftime("%Y-%m"))

    # ---- v89: emoji ----

    def _insert_emoji(self) -> None:
        self.editor._body.textCursor().insertText("🎉")

    def _insert_emoji_picker(self) -> None:
        from PySide6.QtWidgets import QInputDialog
        emojis = "😀 😃 😄 😁 😆 😅 😂 🤣 😊 😇 🙂 🙃 😉 😌 😍 🥰 😘 😗 😙 😚 😋 😛 😝 😜 🤪 🤨 🧐 🤓 😎 🥳 🤩 😏 😒 😞 😔 😟 😕 🙁 😣 😖 😫 😩 🥺 😢 😭 😤 😠 😡 🤬 🤯 😳 🥵 🥶 😱 😨 😰 😥 😓 🤗 🤔 🤭 🤫 🤥 😶 😐 😑 😬 🙄 😯 😦 😧 😮 😲 🥱 😴 🤤 😪 😵 🤐 🥴 🤢 🤮 🤧 😷 🤒 🤡"
        e, ok = QInputDialog.getItem(self, "选择表情", "表情：", emojis.split(), 0, False)
        if ok and e:
            self.editor._body.textCursor().insertText(e.strip())

    def _insert_today_long(self) -> None:
        from datetime import datetime
        self.editor._body.textCursor().insertText(datetime.now().strftime("%B %d, %Y"))

    # ---- v90: callouts ----

    def _insert_callout_note(self) -> None:
        self.editor._body.textCursor().insertText('\n> [!NOTE]\n> note text\n')

    def _insert_callout_tip(self) -> None:
        self.editor._body.textCursor().insertText('\n> [!TIP]\n> tip text\n')

    def _insert_callout_warning(self) -> None:
        self.editor._body.textCursor().insertText('\n> [!WARNING]\n> warning text\n')

    def _insert_callout_caution(self) -> None:
        self.editor._body.textCursor().insertText('\n> [!CAUTION]\n> caution text\n')

    # ---- v91: more inserts ----

    def _insert_checklist(self) -> None:
        self.editor._body.textCursor().insertText("\n- [ ] task 1\n- [ ] task 2\n- [ ] task 3\n")

    def _insert_details(self) -> None:
        self.editor._body.textCursor().insertText("\n<details>\n<summary>Click to expand</summary>\n\nhidden content\n\n</details>\n")

    def _insert_hr(self) -> None:
        self.editor._body.textCursor().insertText("\n---\n")

    def _insert_blockquote(self) -> None:
        self.editor._body.textCursor().insertText("\n> quote\n")

    # ---- v92: more inserts ----

    def _insert_code_block(self) -> None:
        self.editor._body.textCursor().insertText("\n```python\ndef hello():\n    print('hello')\n```\n")

    def _insert_blockquote(self) -> None:
        self.editor._body.textCursor().insertText("\n> quote\n")

    def _insert_table(self) -> None:
        self.editor._body.textCursor().insertText("\n| col1 | col2 |\n| --- | --- |\n| a | b |\n| c | d |\n")

    def _insert_link(self) -> None:
        cur = self.editor._body.textCursor()
        t = cur.selectedText() or "link"
        cur.insertText(f"[{t}](https://example.com)")

    # ---- v93: sidebar toggle ----

    def _toggle_sidebar(self) -> None:
        self.note_list.setVisible(not self.note_list.isVisible())

    # ---- v94: lists & image ----

    def _insert_ul(self) -> None:
        self.editor._body.textCursor().insertText("\n- item 1\n- item 2\n- item 3\n")

    def _insert_ol(self) -> None:
        self.editor._body.textCursor().insertText("\n1. item 1\n2. item 2\n3. item 3\n")

    def _insert_image(self) -> None:
        self.editor._body.textCursor().insertText("![alt](https://example.com/image.png)")

    def _insert_hr(self) -> None:
        self.editor._body.textCursor().insertText("\n---\n")

    # ---- v95: footnote & math ----

    def _insert_footnote(self) -> None:
        cur = self.editor._body.textCursor()
        t = cur.selectedText() or "note"
        cur.insertText(f"[^{t}]")
        self.editor._body.textCursor().insertText(f"\n[^{t}]: footnote text\n")

    def _insert_math_inline(self) -> None:
        cur = self.editor._body.textCursor()
        t = cur.selectedText() or "E=mc^2"
        cur.insertText(f"${t}$")

    def _insert_math_block(self) -> None:
        self.editor._body.textCursor().insertText("\n$$\n\\int_0^\\infty e^{-x^2} dx = \\frac{\\sqrt{\\pi}}{2}\n$$\n")

    def _insert_strikethrough(self) -> None:
        cur = self.editor._body.textCursor()
        t = cur.selectedText() or "strike"
        cur.insertText(f"~~{t}~~")

    # ---- v96: more inserts ----

    def _insert_date_long(self) -> None:
        from datetime import datetime
        self.editor._body.textCursor().insertText(datetime.now().strftime("%B %d, %Y"))

    def _insert_time(self) -> None:
        from datetime import datetime
        self.editor._body.textCursor().insertText(datetime.now().strftime("%H:%M"))

    def _insert_datetime(self) -> None:
        from datetime import datetime
        self.editor._body.textCursor().insertText(datetime.now().strftime("%Y-%m-%d %H:%M"))

    def _insert_weekday_long(self) -> None:
        from datetime import datetime
        self.editor._body.textCursor().insertText(datetime.now().strftime("%A, %B %d, %Y"))

    # ---- v97: more inserts ----

    def _insert_note(self) -> None:
        self.editor._body.textCursor().insertText("\n> [!NOTE]\n> note text\n")

    def _insert_tip(self) -> None:
        self.editor._body.textCursor().insertText("\n> [!TIP]\n> tip text\n")

    def _insert_warning(self) -> None:
        self.editor._body.textCursor().insertText("\n> [!WARNING]\n> warning text\n")

    def _insert_caution(self) -> None:
        self.editor._body.textCursor().insertText("\n> [!CAUTION]\n> caution text\n")

    # ---- v98: more inserts ----

    def _insert_note(self) -> None:
        self.editor._body.textCursor().insertText("\n> [!NOTE]\n> note text\n")

    def _insert_tip(self) -> None:
        self.editor._body.textCursor().insertText("\n> [!TIP]\n> tip text\n")

    def _insert_warning(self) -> None:
        self.editor._body.textCursor().insertText("\n> [!WARNING]\n> warning text\n")

    def _insert_caution(self) -> None:
        self.editor._body.textCursor().insertText("\n> [!CAUTION]\n> caution text\n")

    # ---- v99: more inserts ----

    def _insert_ul(self) -> None:
        self.editor._body.textCursor().insertText("\n- item 1\n- item 2\n- item 3\n")

    def _insert_ol(self) -> None:
        self.editor._body.textCursor().insertText("\n1. item 1\n2. item 2\n3. item 3\n")

    def _insert_image(self) -> None:
        self.editor._body.textCursor().insertText("![alt](https://example.com/image.png)")

    def _insert_link(self) -> None:
        cur = self.editor._body.textCursor()
        t = cur.selectedText() or "link"
        cur.insertText(f"[{t}](https://example.com)")

    # ---- v100: more inserts ----

    def _insert_footnote(self) -> None:
        cur = self.editor._body.textCursor()
        t = cur.selectedText() or "note"
        cur.insertText(f"[^{t}]")
        self.editor._body.textCursor().insertText(f"\n[^{t}]: footnote text\n")

    def _insert_math_inline(self) -> None:
        cur = self.editor._body.textCursor()
        t = cur.selectedText() or "E=mc^2"
        cur.insertText(f"${t}$")

    def _insert_math_block(self) -> None:
        self.editor._body.textCursor().insertText("\n$$\n\\int_0^\\infty e^{-x^2} dx = \\frac{\\sqrt{\\pi}}{2}\n$$\n")

    def _insert_strikethrough(self) -> None:
        cur = self.editor._body.textCursor()
        t = cur.selectedText() or "strike"
        cur.insertText(f"~~{t}~~")

    # ---- v101: more inserts ----

    def _insert_date(self) -> None:
        from datetime import datetime
        self.editor._body.textCursor().insertText(datetime.now().strftime("%Y-%m-%d"))

    def _insert_weekday(self) -> None:
        from datetime import datetime
        self.editor._body.textCursor().insertText(datetime.now().strftime("%A"))

    def _insert_year(self) -> None:
        from datetime import datetime
        self.editor._body.textCursor().insertText(str(datetime.now().year))

    def _insert_month(self) -> None:
        from datetime import datetime
        self.editor._body.textCursor().insertText(datetime.now().strftime("%B"))

    # ---- v102: more inserts ----

    def _insert_note(self) -> None:
        self.editor._body.textCursor().insertText("\n> [!NOTE]\n> note text\n")

    def _insert_tip(self) -> None:
        self.editor._body.textCursor().insertText("\n> [!TIP]\n> tip text\n")

    def _insert_warning(self) -> None:
        self.editor._body.textCursor().insertText("\n> [!WARNING]\n> warning text\n")

    def _insert_caution(self) -> None:
        self.editor._body.textCursor().insertText("\n> [!CAUTION]\n> caution text\n")

    # ---- v103: more inserts ----

    def _insert_checklist(self) -> None:
        self.editor._body.textCursor().insertText("\n- [ ] task 1\n- [ ] task 2\n- [ ] task 3\n")

    def _insert_details(self) -> None:
        self.editor._body.textCursor().insertText("\n<details>\n<summary>Click to expand</summary>\n\nhidden content\n\n</details>\n")

    def _insert_code_block(self) -> None:
        self.editor._body.textCursor().insertText('\n```python\ndef hello():\n    print("Hello, world!")\n```\n')

    def _insert_table(self) -> None:
        self.editor._body.textCursor().insertText("\n| Column 1 | Column 2 |\n|----------|----------|\n| Cell 1   | Cell 2   |\n| Cell 3   | Cell 4   |\n")

    # ---- v104: more inserts ----

    def _insert_subscript(self) -> None:
        cur = self.editor._body.textCursor()
        t = cur.selectedText() or "sub"
        cur.insertText(f"H<sub>{t}</sub>O")

    def _insert_superscript(self) -> None:
        cur = self.editor._body.textCursor()
        t = cur.selectedText() or "2"
        cur.insertText(f"x<sup>{t}</sup>")

    def _insert_emoji(self) -> None:
        self.editor._body.textCursor().insertText("😀 🎉 ✨ 📝 ✅")

    def _insert_blockquote(self) -> None:
        self.editor._body.textCursor().insertText("\n> quote text\n> \n> second line\n")

    # ---- v105: more inserts ----

    def _insert_hr(self) -> None:
        self.editor._body.textCursor().insertText("\n---\n")

    def _insert_task_list(self) -> None:
        self.editor._body.textCursor().insertText("\n- [ ] task 1\n- [x] task 2\n- [ ] task 3\n")

    def _insert_def_list(self) -> None:
        self.editor._body.textCursor().insertText("\nTerm 1\n: definition 1\n\nTerm 2\n: definition 2\n")

    def _insert_footnote_ref(self) -> None:
        cur = self.editor._body.textCursor()
        t = cur.selectedText() or "note"
        cur.insertText(f"[^{t}]")

    # ---- v106: more inserts ----

    def _insert_task_list_done(self) -> None:
        self.editor._body.textCursor().insertText("\n- [x] task 1\n- [x] task 2\n- [ ] task 3\n")

    def _insert_nested_list(self) -> None:
        self.editor._body.textCursor().insertText("\n- item 1\n  - nested 1\n  - nested 2\n- item 2\n")

    def _insert_html_comment(self) -> None:
        self.editor._body.textCursor().insertText("<!-- comment -->")

    def _insert_image_alt(self) -> None:
        self.editor._body.textCursor().insertText("![alt text](https://example.com/image.png \"title\")")

    # ---- v107: more inserts ----

    def _insert_code_block_python(self) -> None:
        self.editor._body.textCursor().insertText('\n```python\ndef hello():\n    print("Hello")\n```\n')

    def _insert_code_block_js(self) -> None:
        self.editor._body.textCursor().insertText('\n```javascript\nconsole.log("Hello");\n```\n')

    def _insert_code_block_html(self) -> None:
        self.editor._body.textCursor().insertText('\n```html\n<p>Hello</p>\n```\n')

    def _insert_code_block_css(self) -> None:
        self.editor._body.textCursor().insertText('\n```css\nbody { margin: 0; }\n```\n')

    # ---- v108: more inserts ----

    def _insert_code_block_json(self) -> None:
        self.editor._body.textCursor().insertText('\n```json\n{\n  "key": "value"\n}\n```\n')

    def _insert_code_block_yaml(self) -> None:
        self.editor._body.textCursor().insertText('\n```yaml\nkey: value\nlist:\n  - item1\n  - item2\n```\n')

    def _insert_code_block_shell(self) -> None:
        self.editor._body.textCursor().insertText('\n```bash\n#!/bin/bash\necho "Hello"\n```\n')

    def _insert_code_block_sql(self) -> None:
        self.editor._body.textCursor().insertText('\n```sql\nSELECT * FROM notes WHERE id = 1;\n```\n')

    # ---- v109: more inserts ----

    def _insert_callout_note(self) -> None:
        self.editor._body.textCursor().insertText("\n> [!NOTE]\n> note text\n")

    def _insert_callout_tip(self) -> None:
        self.editor._body.textCursor().insertText("\n> [!TIP]\n> tip text\n")

    def _insert_callout_warning(self) -> None:
        self.editor._body.textCursor().insertText("\n> [!WARNING]\n> warning text\n")

    def _insert_callout_caution(self) -> None:
        self.editor._body.textCursor().insertText("\n> [!CAUTION]\n> caution text\n")

    # ---- v110: more inserts ----

    def _insert_date(self) -> None:
        from datetime import datetime
        self.editor._body.textCursor().insertText(datetime.now().strftime("%Y-%m-%d"))

    def _insert_weekday(self) -> None:
        from datetime import datetime
        days = ["Monday","Tuesday","Wednesday","Thursday","Friday","Saturday","Sunday"]
        self.editor._body.textCursor().insertText(days[datetime.now().weekday()])

    def _insert_year(self) -> None:
        from datetime import datetime
        self.editor._body.textCursor().insertText(str(datetime.now().year))

    def _insert_month(self) -> None:
        from datetime import datetime
        self.editor._body.textCursor().insertText(datetime.now().strftime("%Y-%m"))

    # ---- v111: more inserts ----

    def _insert_subscript(self) -> None:
        self.editor._body.textCursor().insertText("H₂O")

    def _insert_superscript(self) -> None:
        self.editor._body.textCursor().insertText("x²")

    def _insert_emoji(self) -> None:
        self.editor._body.textCursor().insertText("😀")

    def _insert_emoji_heart(self) -> None:
        self.editor._body.textCursor().insertText("❤️")
