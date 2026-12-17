@echo off
REM Build yournote Windows exe on this machine.
REM Double-click this file, or run: build.bat
echo === yournote Windows build ===
set PY=
where py >nul 2>nul && set PY=py
if not defined PY (
  where python >nul 2>nul && set PY=python
)
if not defined PY (
  echo Python not found in PATH (install Python or the py launcher)
  pause
  exit /b 1
)
%PY% -m pip install --upgrade pip
%PY% -m pip install -r requirements.txt
if errorlevel 1 (echo pip install failed & pause & exit /b 1)
%PY% build.py
if errorlevel 1 (echo build failed & pause & exit /b 1)
echo.
echo === Done: dist\yournote\yournote.exe ===
pause
