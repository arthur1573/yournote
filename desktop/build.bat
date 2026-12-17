@echo off
chcp 65001 >nul
setlocal enabledelayedexpansion
cd /d "%~dp0"

set LOG=build_log.txt
echo === yournote Windows build === > "%LOG%"
echo CWD: %CD% >> "%LOG%"
echo --- files in this folder --- >> "%LOG%"
dir /b >> "%LOG%"

set PY=
where py >nul 2>nul && set PY=py
if not defined PY (
  where python >nul 2>nul && set PY=python
)
if not defined PY (
  echo [ERROR] Python not found in PATH.
  echo [ERROR] Install Python from https://www.python.org, tick "Add python.exe to PATH", then reopen this window.
  echo [ERROR] Python not found. >> "%LOG%"
  pause
  exit /b 1
)

echo Using Python: !PY!
echo Using Python: !PY! >> "%LOG%"
!PY! --version >> "%LOG%" 2>&1

echo.
echo === upgrading pip ===
!PY! -m pip install --upgrade pip
if errorlevel 1 (
  echo [ERROR] pip upgrade failed. See build_log.txt
  echo [ERROR] pip upgrade failed. >> "%LOG%"
  pause
  exit /b 1
)

echo.
echo === installing requirements ===
!PY! -m pip install -r requirements.txt
if errorlevel 1 (
  echo [ERROR] pip install failed. See build_log.txt
  echo [ERROR] pip install failed. >> "%LOG%"
  pause
  exit /b 1
)

echo.
echo === running PyInstaller build ===
!PY! build.py
if errorlevel 1 (
  echo [ERROR] build.py failed. See build_log.txt
  echo [ERROR] build failed. >> "%LOG%"
  pause
  exit /b 1
)

echo.
echo === Done: dist\yournote\yournote.exe ===
pause
