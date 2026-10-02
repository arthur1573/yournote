"""Build one-folder Windows exe with PyInstaller.

Usage:
    cd desktop
    python build.py
Output:
    dist\yournote\yournote.exe
"""
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).parent


def main() -> int:
    cmd = [
        sys.executable, "-m", "PyInstaller",
        "--noconfirm",
        "--clean",
        "--name", "yournote",
        "--windowed",
        "--add-data", f"app{';' if sys.platform=='win32' else ':'}app",
        "-m", "app.main",
    ]
    print(">", " ".join(cmd))
    return subprocess.call(cmd, cwd=ROOT)


if __name__ == "__main__":
    sys.exit(main())
