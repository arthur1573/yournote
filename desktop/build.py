"""Build one-folder Windows exe with PyInstaller.

Usage:
    cd desktop
    python build.py
Output:
    dist/yournote/yournote.exe
"""
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).parent


def main() -> int:
    sep = ";" if sys.platform == "win32" else ":"
    cmd = [
        sys.executable, "-m", "PyInstaller",
        "--noconfirm",
        "--clean",
        "--name", "yournote",
        "--windowed",
        "--add-data", f"app{sep}app",
        "--hidden-import", "feedparser",
        "run.py",
    ]
    print(">", " ".join(cmd))
    return subprocess.call(cmd, cwd=ROOT)


if __name__ == "__main__":
    sys.exit(main())
