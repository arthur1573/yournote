"""Entry point: python -m app.main"""
from __future__ import annotations

import sys
from PySide6.QtWidgets import QApplication

from . import db
from .ui.main_window import MainWindow


def main() -> int:
    db.init_db()
    db.ensure_welcome_note()
    app = QApplication(sys.argv)
    app.setApplicationName("yournote")
    win = MainWindow(app)
    if win.prefs.get("maximize_on_start", False):
        win.showMaximized()
    else:
        win.show()
    return app.exec()


if __name__ == "__main__":
    sys.exit(main())
