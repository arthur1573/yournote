"""Settings dialog: general, GitHub sync, and customizable keyboard shortcuts."""
from __future__ import annotations

from PySide6.QtGui import QKeySequence
from PySide6.QtCore import Qt
from PySide6.QtWidgets import (
    QDialog, QVBoxLayout, QHBoxLayout, QLabel, QSpinBox,
    QCheckBox, QPushButton, QLineEdit, QTabWidget, QWidget,
    QFormLayout, QKeySequenceEdit, QScrollArea, QMessageBox,
)

from .. import cloud_sync


# Customizable actions: key -> (label, default shortcut)
CUSTOMIZABLE_SHORTCUTS = [
    # Only actions registered in MainWindow._named_actions can be re-bound;
    # keep this list in sync with that dict.
    ("new_note",         "新建笔记",          "Ctrl+N"),
    ("daily_note",       "新建每日笔记",      "Ctrl+Alt+N"),
    ("export_md",        "导出为 Markdown",   "Ctrl+E"),
    ("export_all_zip",   "导出全部笔记(.zip)", "Ctrl+Shift+E"),
    ("find_replace",     "查找替换",          "Ctrl+Shift+R"),
    ("global_search",    "全局搜索",          "Ctrl+Shift+F"),
    ("undo_delete",      "撤销删除",          "Ctrl+Shift+Z"),
    ("toggle_sidebar",   "显示/隐藏侧边栏",    "Ctrl+B"),
    ("print",            "打印",              "Ctrl+P"),
    ("settings",         "打开设置",          "Ctrl+,"),
]


class SettingsDialog(QDialog):
    def __init__(self, prefs: dict, parent=None):
        super().__init__(parent)
        self.setWindowTitle("设置")
        self.setModal(True)
        self.setMinimumWidth(480)
        self.setMinimumHeight(460)

        # Signed-in session kept in memory; the token is not echoed back into
        # the input box on open.
        self._gh_token = prefs.get("gh_token", "")
        self._gh_login = prefs.get("gh_login", "")

        tabs = QTabWidget(self)

        # ---------- General tab ----------
        gen = QWidget()
        gl = QVBoxLayout(gen)

        self._font_size = QSpinBox()
        self._font_size.setRange(10, 28)
        self._font_size.setValue(prefs.get("editor_font_size", 14))

        self._dark = QCheckBox("深色模式")
        self._dark.setChecked(prefs.get("dark_mode", False))

        self._maximize = QCheckBox("启动时最大化窗口")
        self._maximize.setChecked(prefs.get("maximize_on_start", False))

        row1 = QHBoxLayout(); row1.addWidget(QLabel("编辑器字号：")); row1.addStretch(); row1.addWidget(self._font_size)
        gl.addLayout(row1)
        gl.addWidget(self._dark)
        gl.addWidget(self._maximize)
        gl.addSpacing(12)

        # ---- GitHub sync ----
        gl.addWidget(QLabel("GitHub 同步"))

        self._status = QLabel()
        self._status.setWordWrap(True)
        self._refresh_status()

        self._pat = QLineEdit()
        self._pat.setPlaceholderText("粘贴 GitHub 个人访问令牌（需 repo 权限）")
        self._pat.setEchoMode(QLineEdit.Password)

        self._btn_signin = QPushButton("登录")
        self._btn_signin.clicked.connect(self._sign_in)
        self._btn_signout = QPushButton("退出登录")
        self._btn_signout.clicked.connect(self._sign_out)

        row_pat = QHBoxLayout(); row_pat.addWidget(self._pat); row_pat.addWidget(self._btn_signin)
        row_out = QHBoxLayout(); row_out.addWidget(self._btn_signout); row_out.addStretch()
        gl.addWidget(self._status)
        gl.addLayout(row_pat)
        gl.addLayout(row_out)

        self._proxy = QCheckBox("通过 Pages 中转访问 GitHub（github.com 不可达时使用）")
        self._proxy.setChecked(prefs.get("gh_proxy", False))
        gl.addWidget(self._proxy)

        self._auto_sync = QCheckBox("定时自动同步")
        self._auto_sync.setChecked(prefs.get("cloud_auto_sync", False))

        self._sync_interval = QSpinBox()
        self._sync_interval.setRange(1, 60)
        self._sync_interval.setSuffix(" 分钟")
        self._sync_interval.setValue(int(prefs.get("cloud_sync_interval_min", 5)))

        row_auto = QHBoxLayout(); row_auto.addWidget(self._auto_sync)
        row_int = QHBoxLayout(); row_int.addWidget(QLabel("间隔：")); row_int.addWidget(self._sync_interval); row_int.addStretch()
        gl.addLayout(row_auto)
        gl.addLayout(row_int)
        gl.addStretch()

        tabs.addTab(gen, "常规")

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
        hint = QLabel("点击输入框后按下快捷键组合；清空输入框即可恢复默认。")
        hint.setWordWrap(True)
        hint.setStyleSheet("color: gray; font-size: 11px;")
        sl.addWidget(hint)
        sl.addStretch()

        scroll = QScrollArea()
        scroll.setWidget(sc)
        scroll.setWidgetResizable(True)
        tabs.addTab(scroll, "快捷键")

        # ---------- Buttons ----------
        ok = QPushButton("保存")
        ok.setObjectName("primary")
        ok.clicked.connect(self.accept)
        cancel = QPushButton("取消")
        cancel.clicked.connect(self.reject)
        btns = QHBoxLayout(); btns.addStretch(); btns.addWidget(cancel); btns.addWidget(ok)

        layout = QVBoxLayout(self)
        layout.addWidget(tabs)
        layout.addLayout(btns)

    def _refresh_status(self) -> None:
        if self._gh_login:
            self._status.setText(f"已登录：@{self._gh_login}")
            self._status.setStyleSheet("color: #2a7;")
        else:
            self._status.setText("尚未登录。请粘贴带 repo 权限的令牌后同步。")
            self._status.setStyleSheet("color: gray;")

    def _sign_in(self) -> None:
        pat = self._pat.text().strip() or self._gh_token
        if not pat:
            QMessageBox.warning(self, "登录", "请先粘贴 GitHub 令牌。")
            return
        ok, login, error = cloud_sync.verify_token(pat, self._proxy.isChecked())
        if ok:
            self._gh_token = pat
            self._gh_login = login
            self._pat.clear()
            self._refresh_status()
        else:
            self._status.setText(f"登录失败：{error}")
            self._status.setStyleSheet("color: #c33;")

    def _sign_out(self) -> None:
        self._gh_token = ""
        self._gh_login = ""
        self._pat.clear()
        self._refresh_status()

    def values(self) -> dict:
        shortcuts = {}
        for key, _label, default in CUSTOMIZABLE_SHORTCUTS:
            seq = self._shortcut_editors[key].keySequence().toString().strip()
            shortcuts[key] = seq if seq else default
        return {
            "editor_font_size": self._font_size.value(),
            "dark_mode": self._dark.isChecked(),
            "maximize_on_start": self._maximize.isChecked(),
            "gh_token": self._gh_token,
            "gh_login": self._gh_login,
            "gh_method": "token",
            "gh_proxy": self._proxy.isChecked(),
            "cloud_auto_sync": self._auto_sync.isChecked(),
            "cloud_sync_interval_min": self._sync_interval.value(),
            "shortcuts": shortcuts,
        }
