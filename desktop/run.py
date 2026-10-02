"""Top-level entry for PyInstaller. Avoids relative-import errors when
PyInstaller treats app/main.py as a standalone script."""
import sys
from app.main import sys as _  # ensure app package is on path
from app.main import main

if __name__ == "__main__":
    sys.exit(main())
