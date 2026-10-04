@echo off
REM Build yournote Windows exe on this machine.
REM Double-click this file, or run: build.bat
echo === yournote Windows build ===
where python >nul 2>nul || (echo Python not found in PATH & pause & exit /b 1)
python -m pip install --upgrade pip
python -m pip install -r requirements.txt
if errorlevel 1 (echo pip install failed & pause & exit /b 1)
python build.py
if errorlevel 1 (echo build failed & pause & exit /b 1)
echo.
echo === Done: dist\yournote\yournote.exe ===
pause
