"""Entry point: python -m app.main"""
from __future__ import annotations

import sys
from PySide6.QtWidgets import QApplication

from . import cloud_sync
from . import db
from .ui.main_window import MainWindow


def main() -> int:
    db.init_db()

    # Cloud sync: pull remote db if newer (before any local write)
    try:
        result = cloud_sync.pull_if_newer()
        if result == "downloaded":
            print("[cloud-sync] downloaded remote db")
        elif result == "up-to-date":
            print("[cloud-sync] up-to-date")
        elif result == "disabled":
            pass  # no worker configured
        else:
            print(f"[cloud-sync] pull: {result}")
    except Exception as e:
        print(f"[cloud-sync] pull error: {e}")

    db.ensure_welcome_note()
    app = QApplication(sys.argv)
    app.setApplicationName("yournote")

    # Push local db on quit
    def _on_quit():
        try:
            r = cloud_sync.push()
            if r != "disabled":
                print(f"[cloud-sync] push: {r}")
        except Exception as e:
            print(f"[cloud-sync] push error: {e}")

    app.aboutToQuit.connect(_on_quit)

    win = MainWindow(app)
    if win.prefs.get("maximize_on_start", False):
        win.showMaximized()
    else:
        win.show()
    return app.exec()


if __name__ == "__main__":
    sys.exit(main())
