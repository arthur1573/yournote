"""QSS themes for light/dark mode."""

LIGHT_QSS = """
QMainWindow, QWidget { background: #fafafa; color: #24292f; }
QLineEdit, QPlainTextEdit, QTextEdit, QListWidget, QComboBox {
    background: #ffffff; color: #24292f; border: 1px solid #d0d7de; border-radius: 6px;
    padding: 6px; selection-background-color: #0969da; selection-color: white;
}
QLineEdit:focus, QPlainTextEdit:focus, QTextEdit:focus { border: 1px solid #0969da; }
QListWidget { border: none; border-right: 1px solid #d0d7de; padding: 4px; }
QListWidget::item { padding: 8px; border-radius: 4px; }
QListWidget::item:selected { background: #ddf4ff; color: #0969da; }
QListWidget::item:hover { background: #f0f3f6; }
QPushButton {
    background: #f6f8fa; border: 1px solid #d0d7de; border-radius: 6px; padding: 6px 12px;
}
QPushButton:hover { background: #eef1f4; }
QPushButton#primary { background: #1f883d; color: white; border: none; }
QPushButton#primary:hover { background: #1a7f37; }
QMenuBar { background: #fafafa; }
QMenuBar::item:selected { background: #eef1f4; }
QMenu { background: #ffffff; border: 1px solid #d0d7de; }
QMenu::item:selected { background: #ddf4ff; }
QSplitter::handle { background: #d0d7de; }
QStatusBar { background: #f6f8fa; color: #57606a; }
QLabel#tag { color: #0969da; }
"""

DARK_QSS = """
QMainWindow, QWidget { background: #0d1117; color: #e6edf3; }
QLineEdit, QPlainTextEdit, QTextEdit, QListWidget, QComboBox {
    background: #161b22; color: #e6edf3; border: 1px solid #30363d; border-radius: 6px;
    padding: 6px; selection-background-color: #1f6feb; selection-color: white;
}
QLineEdit:focus, QPlainTextEdit:focus, QTextEdit:focus { border: 1px solid #1f6feb; }
QListWidget { border: none; border-right: 1px solid #30363d; padding: 4px; }
QListWidget::item { padding: 8px; border-radius: 4px; }
QListWidget::item:selected { background: #1f6feb33; color: #58a6ff; }
QListWidget::item:hover { background: #21262d; }
QPushButton {
    background: #21262d; border: 1px solid #30363d; border-radius: 6px; padding: 6px 12px; color: #e6edf3;
}
QPushButton:hover { background: #30363d; }
QPushButton#primary { background: #238636; color: white; border: none; }
QPushButton#primary:hover { background: #2ea043; }
QMenuBar { background: #0d1117; }
QMenuBar::item:selected { background: #21262d; }
QMenu { background: #161b22; border: 1px solid #30363d; }
QMenu::item:selected { background: #1f6feb33; }
QSplitter::handle { background: #30363d; }
QStatusBar { background: #161b22; color: #8b949e; }
"""


def apply(app, dark: bool) -> None:
    app.setStyleSheet(DARK_QSS if dark else LIGHT_QSS)
